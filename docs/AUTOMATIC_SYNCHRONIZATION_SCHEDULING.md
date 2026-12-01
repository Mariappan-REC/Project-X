# Automatic Synchronization Scheduling Architecture

## 1. Architectural Overview

Project X Phase 10.2 establishes configurable, background automatic synchronization scheduling built directly on top of the centralized `SynchronizationCoordinator` (introduced in Phase 10.1). 

The scheduling architecture coordinates automated data refreshes across LeetCode, GeeksforGeeks, and CodeChef while strictly upholding single-flight locking, bounded thread resource consumption, completion-based interval pacing, and immutable read safeguards.

```
                      +-----------------------------------+
                      |   AutomaticSynchronization        |
                      |   Scheduler (@Scheduled 60s)     |
                      +-----------------+-----------------+
                                        | (Polls eligibility)
                                        v
+------------------------+    +---------------------------+    +--------------------------+
| SynchronizationSettings|--->| SynchronizationSchedule   |<---| Injectable Clock         |
| Service (Atomic JSON)  |    | Service (Bounded Pool)    |    | (SyncClockConfig)        |
+------------------------+    +-------------+-------------+    +--------------------------+
                                            | (Submits Runnable)
                                            v
                              +---------------------------+
                              | SynchronizationCoordinator|
                              | (Platform Locks & Sync)   |
                              +-------------+-------------+
                                            | (Observer Notification)
                                            v
                              +---------------------------+
                              | SyncCompletionListener    |
                              | (Updates lastCompleted &  |
                              |  reschedules next due)    |
                              +---------------------------+
```

---

## 2. Configuration Management & Atomic Persistence

### 2.1 File Location & Defaults
Scheduling configuration is persisted on the local filesystem at `data/sync-settings.json`.

```json
{
  "globalEnabled": false,
  "startupSyncEnabled": false,
  "lastUpdated": "2026-11-29T02:37:48.114584500Z",
  "diagnosticMessage": null,
  "platforms": {
    "LEETCODE": {
      "platform": "LEETCODE",
      "enabled": true,
      "intervalMinutes": 60,
      "lastUpdated": "2026-11-29T02:37:48.114584500Z"
    },
    "GEEKSFORGEEKS": {
      "platform": "GEEKSFORGEEKS",
      "enabled": true,
      "intervalMinutes": 120,
      "lastUpdated": "2026-11-29T02:37:48.114584500Z"
    },
    "CODECHEF": {
      "platform": "CODECHEF",
      "enabled": true,
      "intervalMinutes": 120,
      "lastUpdated": "2026-11-29T02:37:48.114584500Z"
    }
  }
}
```

### 2.2 Atomic Write Protocol
To prevent corrupt files from partial process termination or concurrent writes, `SynchronizationSettingsService` writes updates to an adjacent temporary file (`sync-settings.json.<timestamp>.tmp`) before executing an atomic move (`StandardCopyOption.ATOMIC_MOVE`, falling back to `REPLACE_EXISTING`).

### 2.3 Corruption Handling & Safe Defaults
If `data/sync-settings.json` is missing, unreadable, or malformed JSON:
1. The service intercepts the parsing exception.
2. It logs a warning without terminating application startup.
3. It initializes in-memory default settings with `globalEnabled = false`.
4. It sets `diagnosticMessage = "Settings reset to defaults due to unreadable configuration"`.

### 2.4 Validation Rules
- `intervalMinutes` must be between **30** and **1440** (24 hours). Submissions outside this range throw `ValidationException` (HTTP 400 Bad Request).
- Unrecognized platform keys are rejected or ignored.

---

## 3. Platform Schedule Lifecycle State Machine

Each connected platform transitions across five deterministic states tracked in `PlatformScheduleState`:

```
                 +-----------------------+
                 |     NOT_CONFIGURED    | (No username bound)
                 +-----------+-----------+
                             | Configured
                             v
+------------------+    +-----------+    +---------------+
|     DISABLED     |<-->|   IDLE    |--->|    QUEUED     |
| (global/platform |    +-----+-----+    +-------+-------+
|  switch off)     |          ^                  |
+------------------+          |                  v
                              |          +---------------+
                              +----------|    RUNNING    |
                                Complete +---------------+
```

1. **`NOT_CONFIGURED`**: Platform has no configured personal username.
2. **`DISABLED`**: Platform scheduling is disabled (`globalEnabled = false` or `platform.enabled = false`). Next scheduled due time is `null`.
3. **`IDLE`**: Platform is waiting for its scheduled interval to elapse. Next scheduled time is active.
4. **`QUEUED`**: Scheduled interval elapsed; task was submitted to bounded executor queue.
5. **`RUNNING`**: Worker thread is actively executing `coordinator.syncPlatform(platform, SCHEDULED, false)`.

---

## 4. Completion-Based Interval Calculation

To prevent aggressive retries or scheduling drift:
1. **Next Due Formula**: 
   $$\text{nextScheduledSync} = \text{lastCompletedAttempt} + \text{intervalMinutes}$$
2. **Failure Protection**: If a synchronization attempt fails, `lastCompletedAttempt` is still recorded as the failure timestamp. This guarantees the scheduler does not immediately retry on the next 60-second cycle, honoring the configured interval.
3. **Manual Trigger Alignment**: When a user or system initiates a manual sync (`trigger = MANUAL`), the completion listener updates `lastCompletedAttempt` to the manual sync time, automatically pushing forward the next scheduled due time.

---

## 5. Concurrency & Thread Pool Architecture

### 5.1 Bounded Thread Pool
Automatic scheduled executions do not run on arbitrary threads. `SynchronizationScheduleService` manages a dedicated, bounded `ThreadPoolExecutor`:
- **Core Pool Size**: 2
- **Maximum Pool Size**: 2
- **Work Queue**: `LinkedBlockingQueue` bounded to capacity 4
- **Thread Factory**: Custom daemon threads named `sync-worker-%d`
- **Rejection Policy**: `ThreadPoolExecutor.AbortPolicy` (catches and logs rejections safely)

### 5.2 Single Task per Platform Rule
The schedule service enforces that at most **one** task per platform can be queued or running at any time. If `PlatformScheduleState.isQueuedOrRunning()` is true, additional submissions are blocked.

### 5.3 Double-Check Eligibility
Before an executor worker executes the submitted task, it verifies eligibility a second time inside the worker thread:
- Is `globalEnabled` still true?
- Is platform scheduling still enabled?
- Is platform not already running?
If invalid, the execution aborts cleanly without contacting remote platform APIs.

### 5.4 Graceful Teardown
`SynchronizationScheduleService` implements `@PreDestroy public void destroy()`. It drains the work queue, initiates `shutdown()`, awaits termination up to 5 seconds, and invokes `shutdownNow()` if tasks remain pending.

---

## 6. Background Polling Engine

`AutomaticSynchronizationScheduler` executes every 60 seconds (`@Scheduled(fixedDelay = 60000)`).
- When `globalEnabled = false`, the scheduler performs an instantaneous exit with zero thread overhead and zero remote requests.
- When `globalEnabled = true`, it iterates through connected platforms and delegates submission of due platforms to `SynchronizationScheduleService.triggerDuePlatform(platform)`.

---

## 7. REST Endpoints & Security Enforcement

### 7.1 `GET /api/sync/settings`
- **Path**: `GET /api/sync/settings`
- **Access**: Read-only
- **Behavior**: Returns current global and per-platform scheduling settings.

### 7.2 `PUT /api/sync/settings`
- **Path**: `PUT /api/sync/settings`
- **Body**: `SynchronizationSettingsUpdateRequest`
- **Behavior**: Atomically updates scheduling settings and notifies listeners. **Guaranteed to never trigger network sync or create database snapshots.**

### 7.3 `GET /api/sync/status`
- **Path**: `GET /api/sync/status`
- **Access**: Read-only
- **Behavior**: Exposes extended synchronization state:
  - `globalSchedulingEnabled`
  - `activeLocks`
  - `queuedPlatforms`
  - `generatedAtFormatted` (`Asia/Kolkata` timezone formatted)
  - Per-platform `state`, `schedulingEnabled`, `intervalMinutes`, `nextScheduled`, `nextScheduledFormatted`.

### 7.4 `POST /api/sync` (Security Spoofing Prevention)
- **Path**: `POST /api/sync`
- **Security Rule**: Never trust client-supplied internal trigger types. Public requests unconditionally force `trigger = SynchronizationTrigger.MANUAL`, even if a client supplies `SCHEDULED`, `STARTUP`, or `RECOVERY`.

---

## 8. Timezone Representation

- **Internal Canonical Standard**: UTC (`Instant`).
- **Presentation Standard**: `Asia/Kolkata` (`yyyy-MM-dd HH:mm:ss z`), rendered via `DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z").withZone(ZoneId.of("Asia/Kolkata"))`.
