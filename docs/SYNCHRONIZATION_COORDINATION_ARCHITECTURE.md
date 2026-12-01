# Centralized Synchronization Coordination Architecture (Phase 10.1)

## 1. Overview & Architectural Principles

The Centralized Synchronization Coordination Architecture establishes a thread-safe, resilient, and non-blocking coordination layer for Project X. It eliminates uncoordinated network calls, prevents duplicate snapshot creation, isolates network scrapers from database transactions, and provides unified operational status introspection.

### Core Tenets:
1. **Single-Flight Concurrency Protection:** Synchronizations are mutually exclusive per platform (`LEETCODE`, `GEEKSFORGEEKS`, `CODECHEF`). Duplicate concurrent requests fail fast with `ALREADY_RUNNING` without blocking caller threads or issuing upstream network calls.
2. **Transaction & Network Isolation:** External HTTP/GraphQL fetches are strictly executed outside database transactions. Database transactions are reserved exclusively for persisting verified entities.
3. **Cache & Verified Data Preservation:** Failures or rate limits never overwrite verified personal statistics with sample or empty data; valid caches are marked `STALE` with sanitized diagnostics.
4. **Offline Resilience & Pure Replay:** The `RECOVERY` trigger executes database replays of previously failed observations from durable disk storage (`data/recovery/`), completely bypassing external HTTP scrapers.
5. **Read-Only Status Introspection:** `GET /api/sync/status` inspects in-memory coordination locks, configuration, and data freshness with strictly zero database modifications.
6. **Scheduling Disabled:** Background scheduling is strictly disabled during Phase 10.1 (`schedulingEnabled = false`).

---

## 2. Component Hierarchy & Flow Diagram

```mermaid
flowchart TD
    Client["Client / Frontend / Cron Trigger"] --> SyncController["SynchronizationController (/api/sync)"]
    Client --> PlatformControllers["Platform Controllers (/api/{platform}/sync)"]

    PlatformControllers --> SyncCoordinator["SynchronizationCoordinator"]
    SyncController --> SyncCoordinator

    subgraph SynchronizationCoordinator ["SynchronizationCoordinator (Single-Flight Core)"]
        LockCheck{"ReentrantLock.tryLock()"}
        LockFail["Return ALREADY_RUNNING (No Network/DB)"]
        ConfigCheck{"Is Platform Configured?"}
        ConfigFail["Return NOT_CONFIGURED"]
        ExecSync["Execute Platform Sync Outside DB Tx"]
        Classify["Classify Result & Update Status"]
        Unlock["lock.unlock() in finally block"]
    end

    SyncCoordinator --> LockCheck
    LockCheck -- "Lock Busy" --> LockFail
    LockCheck -- "Lock Acquired" --> ConfigCheck
    ConfigCheck -- "Not Configured" --> ConfigFail
    ConfigCheck -- "Configured" --> ExecSync
    ExecSync --> PlatformServices["Platform Services (LeetCodeService, etc.)"]
    PlatformServices --> Upstream["Upstream Providers (GraphQL, Community APIs)"]
    PlatformServices --> PersistenceService["MySqlPlatformPersistenceService"]
    PersistenceService --> MySQL[("MySQL 8.0 / projectx_db")]
    ExecSync --> Classify
    Classify --> Unlock
```

---

## 3. Concurrency Protection & Locking Semantics

- **Lock Mechanism:** `ConcurrentHashMap<String, ReentrantLock>` maintained per platform key (`LEETCODE`, `GEEKSFORGEEKS`, `CODECHEF`).
- **Acquisition Strategy:** `lock.tryLock()` ensures non-blocking single-flight behavior:
  - If acquired: marks platform status as `running = true`, records start timestamp and trigger.
  - If held by another thread: immediately constructs a `SynchronizationResult` with status `ALREADY_RUNNING`, duration `0ms`, `providerFetchSuccess = false`, `persistenceSuccess = false`.
- **Lock Release:** Guaranteed via `try ... finally { lock.unlock(); markRunningState(platform, false, ...); }`.
- **Platform Isolation:** Locks are independent across platforms; synchronizing `LEETCODE` never stalls or blocks a concurrent `GEEKSFORGEEKS` or `CODECHEF` synchronization.

---

## 4. Synchronization Domain Models & Outcomes

### 4.1 Enums

#### `SynchronizationTrigger`
- `MANUAL`: Explicit user or UI button trigger.
- `SCHEDULED`: Background timer trigger (disabled in Phase 10.1).
- `STARTUP`: Recovery or warmup on application boot.
- `RECOVERY`: Offline durable disk replay trigger.

#### `SynchronizationStatus`
- `SUCCESS`: Provider fetch and MySQL persistence completed successfully.
- `FAILED`: Unhandled error or operational exception.
- `ALREADY_RUNNING`: Rejected because a synchronization is actively executing on the same platform.
- `NOT_CONFIGURED`: Rejected because the platform has no active username configured.
- `RATE_LIMITED`: Upstream returned HTTP 429 or rate limit throttling message.
- `TIMEOUT`: Network connection, read, or socket timeout.
- `UNAVAILABLE`: Upstream provider unreachable or connection refused.

### 4.2 Data Transfer Objects

| DTO | Description | Key Attributes |
|---|---|---|
| `SynchronizationRequest` | Trigger payload for `POST /api/sync` | `platform`, `trigger`, `username`, `force` |
| `SynchronizationResult` | Detailed outcome of sync operation | `platform`, `username`, `trigger`, `status`, `durationMs`, `message`, `errorDetails`, `providerFetchSuccess`, `persistenceSuccess` |
| `PlatformSyncStatusDto` | In-memory status summary per platform | `platform`, `configured`, `username`, `running`, `lastAttempted`, `lastSuccessful`, `lastStatus`, `dataFreshness` |
| `SynchronizationStatusResponse` | Response model for `GET /api/sync/status` | `overallStatus`, `schedulingEnabled` (false), `generatedAt`, `activeLocks`, `platforms` map |

---

## 5. REST API Endpoints

### 1. `GET /api/sync/status`
- **Method:** `GET`
- **Mutability:** Strictly read-only (zero database modifications).
- **Sample Output:**
```json
{
  "overallStatus": "IDLE",
  "schedulingEnabled": false,
  "generatedAt": "2026-11-28T17:55:51.390864300Z",
  "activeLocks": [],
  "platforms": {
    "LEETCODE": {
      "platform": "LEETCODE",
      "configured": true,
      "username": "coder_lc",
      "running": false,
      "lastAttempted": null,
      "lastSuccessful": null,
      "lastStatus": null,
      "lastMessage": null,
      "lastError": null,
      "lastDurationMs": null,
      "lastTrigger": null,
      "dataFreshness": "2026-11-28T17:30:45.823860Z"
    },
    "GEEKSFORGEEKS": {
      "platform": "GEEKSFORGEEKS",
      "configured": true,
      "username": "coder_gfg",
      "running": false,
      "lastAttempted": null,
      "lastSuccessful": null,
      "lastStatus": null,
      "lastMessage": null,
      "lastError": null,
      "lastDurationMs": null,
      "lastTrigger": null,
      "dataFreshness": "2026-11-28T17:30:38.523197400Z"
    },
    "CODECHEF": {
      "platform": "CODECHEF",
      "configured": true,
      "username": "coder_cc",
      "running": false,
      "lastAttempted": null,
      "lastSuccessful": null,
      "lastStatus": null,
      "lastMessage": null,
      "lastError": null,
      "lastDurationMs": null,
      "lastTrigger": null,
      "dataFreshness": "2026-11-28T11:07:43.922456900Z"
    }
  }
}
```

### 2. `POST /api/sync`
- **Method:** `POST`
- **Body:** `{ "platform": "ALL", "trigger": "MANUAL", "force": false }`
- **Behavior:** Synchronizes all platforms sequentially under independent locks and returns mapped results.

### 3. Existing Compatible Endpoints
- `POST /api/leetcode/sync` (and `/refresh`)
- `POST /api/gfg/sync` (and `/refresh`)
- `POST /api/codechef/sync` (and `/refresh`)
- **Compatibility:** Delegated through `SynchronizationCoordinator`, maintaining full contract compatibility with the frontend React UI.
