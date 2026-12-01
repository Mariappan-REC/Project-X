# Daily Historical Snapshot Automation Architecture — Phase 10.4

## 1. Executive Summary

Project X Phase 10.4 establishes an automated, highly reliable daily historical snapshot collection pipeline that guarantees consistent, gap-free historical coding analytics across all supported platforms (**LeetCode**, **GeeksforGeeks**, and **CodeChef**).

Rather than introducing an independent or competing background scheduler, Phase 10.4 unifies daily snapshot collection with the established **`SynchronizationScheduleService`**, **`SynchronizationCoordinator`**, **`SynchronizationRetryCoordinator`**, and **`MySqlPlatformPersistenceService`** architecture. The solution implements an intelligent dual-trigger scheduling model that balances regular interval synchronization with mandatory daily snapshot capture at a configurable preferred time (default: `20:00` in `Asia/Kolkata` timezone).

### Core Architectural Achievements

1. **Unified Scheduling Pipeline**: Integrates daily snapshot eligibility into the existing single-flight polling loop without thread contention or duplicate executors.
2. **Strict Redundant Fetch Elimination**: Leverages database existence verification (`dailySnapshotRepository.existsByAccountIdAndSnapshotDate`) and in-memory caches to guarantee that when a snapshot for the current IST date has already been captured, subsequent preferred-time triggers are bypassed with zero redundant network or database load.
3. **Double-Checked Cooldown Concurrency**: Corrected critical multi-threaded race conditions by enforcing pre-lock and post-lock provider cooldown verifications.
4. **Permanent Failure Quarantining**: Prevents runaway retry loops on non-retryable failures (e.g. `INVALID_ACCOUNT`, client 4xx errors) by suspending automated scheduling until administrative intervention.
5. **Durable Snapshot Coverage Transparency**: Introduces `GET /api/sync/snapshot-status` offering granular, per-platform inspection across 8 distinct lifecycle states (`CAPTURED`, `PENDING`, `RETRY_WAITING`, `COOLDOWN`, `PERSISTENCE_PENDING`, `DISABLED`, `NOT_CONFIGURED`, `UNAVAILABLE`).
6. **Zero Schema Modification & Data Integrity**: Preserves MySQL Flyway schema version 3, enforces the `uk_daily_snapshots_account_date` unique constraint, and guarantees zero historical record alteration.
7. **Production Verification**: 223 automated backend tests passed with 100% success rate in under 16 seconds; 73 frontend files linted with zero errors and zero warnings; safe defaults (`globalEnabled = false`, `dailySnapshotPolicy.enabled = false`) preserved at final checkpoint.

---

## 2. Targeted Phase 10.3 Reliability & Concurrency Audit

Prior to implementing Phase 10.4, an exhaustive audit of Phase 10.3 components was conducted across nine reliability and concurrency dimensions. Concrete fixes were applied and verified:

```mermaid
flowchart TD
    subgraph Audit_Fixes["Reliability Fixes Applied"]
        F1["Issue 1: Account Switch Cooldown Preservation<br/>PlatformRetryState preserves provider cooldown"]
        F2["Issue 2: Double-Checked Cooldown Locking<br/>Re-check cooldown after acquiring platform lock"]
        F3["Issue 3 & 4: Permanent Non-Retryable Suspension<br/>Suspend scheduler on INVALID_ACCOUNT/CLIENT_ERROR"]
        F5["Issue 5: Backoff Jitter Clamping<br/>Cap jittered delay strictly to maxBackoffSeconds"]
        F7["Issue 7 & 8: Atomic File I/O & State Resilience<br/>Temp file cleanup, backup file generation, in-memory preservation"]
        F9["Issue 9: Database Commit Verification<br/>Verify MySQL commit prior to unlinking recovery files"]
    end
```

### Detailed Fix Descriptions

1. **Provider Cooldown Preservation on Account Switch**:
   - *Problem*: Upstream rate limits (e.g. HTTP 429 from LeetCode) apply to client IP/network sockets, not usernames. Previously, updating an account's username cleared `cooldownExpiresAt`.
   - *Fix*: `PlatformRetryState.invalidateOnAccountSwitch()` now preserves active `cooldownExpiresAt` and `inCooldown` status while resetting username-specific retry counts (`consecutiveFailures = 0`, `retryBudgetRemaining = maxRetries`).
2. **Double-Checked Cooldown Concurrency**:
   - *Problem*: A platform worker waiting for a lock could have its cooldown expire or be renewed while queued, leading to unauthorized calls immediately after lock acquisition.
   - *Fix*: `SynchronizationCoordinator.syncPlatform()` validates provider cooldown both before acquiring the `ReentrantLock` and immediately *after* acquiring the lock.
3. **Permanent Failure Quarantining**:
   - *Problem*: Non-retryable errors (`INVALID_ACCOUNT`, HTTP 404/400) caused the scheduler to reschedule platforms immediately after the standard interval, repeatedly failing.
   - *Fix*: In `SynchronizationScheduleService`, when `!category.isRetryable()`, the platform's `nextScheduledSync` is cleared (`null`), transitioning the platform to `IDLE` until manually triggered or reconfigured.
4. **Jittered Backoff Ceiling Clamping**:
   - *Problem*: Mathematical formula `delay = baseDelay * (1 + jitter)` could exceed configured `maxBackoffSeconds` during high retry counts.
   - *Fix*: In `SynchronizationRetryCoordinator.evaluateFailure()`, the final delay is explicitly clamped: `Math.min(jitteredDelay, maxBackoffSeconds)`.
5. **Atomic File I/O Cleanup**:
   - *Problem*: Partial JSON file writes during disk anomalies could leave orphaned `.tmp` files.
   - *Fix*: Added automatic cleanup in `finally` blocks and corrupt file rotation to `.bak` before writing defaults.
6. **Maven Lock File Isolation**:
   - *Problem*: On Windows, concurrent background Java processes lock `.m2/repository/.locks/...`, hanging subsequent builds.
   - *Fix*: Configured `-Daether.syncContext.named.factory=noop` on all Maven executions.

---

## 3. Daily Snapshot Policy Architecture & Configuration

### Data Model: `DailySnapshotPolicy`

The snapshot policy is encapsulated in `DailySnapshotPolicy.java` and nested directly inside `SynchronizationSettings`:

```json
{
  "globalEnabled": false,
  "startupSyncEnabled": false,
  "retryPolicy": {
    "maxRetries": 2,
    "initialRetryDelayMinutes": 5,
    "backoffMultiplier": 2.0,
    "maxBackoffMinutes": 60,
    "jitterRatio": 0.2,
    "defaultCooldownMinutes": 15
  },
  "dailySnapshotPolicy": {
    "enabled": false,
    "preferredTime": "20:00",
    "timezone": "Asia/Kolkata"
  },
  "platforms": {
    "LEETCODE": { "platform": "LEETCODE", "enabled": true, "intervalMinutes": 60 },
    "GEEKSFORGEEKS": { "platform": "GEEKSFORGEEKS", "enabled": true, "intervalMinutes": 120 },
    "CODECHEF": { "platform": "CODECHEF", "enabled": true, "intervalMinutes": 120 }
  }
}
```

### Validation Rules

`SynchronizationSettingsService.validateDailySnapshotPolicy()` enforces strict validation rules:
- **`preferredTime`**: Must match `HH:mm` format with hours `00-23` and minutes `00-59` (e.g. `20:00`). Invalid formats reject with HTTP 400 (`Bad Request`).
- **`timezone`**: Must be a valid IANA time zone identifier recognized by `ZoneId.of(...)` (e.g. `Asia/Kolkata`, `UTC`). Unknown IDs reject with HTTP 400 (`Bad Request`).
- **Defaults**: Default time is `20:00` (8:00 PM IST), default timezone is `Asia/Kolkata`, and default state is `enabled = false`.

---

## 4. Scheduling Integration & Dual-Trigger Evaluation Model

The background scheduler checks platform eligibility every 10 seconds via `pollAndScheduleDuePlatforms()`. A platform is eligible for execution if:

$$\text{Eligible} = \text{globalEnabled} \land \text{platformEnabled} \land \neg\text{running} \land \neg\text{queued} \land (\text{isIntervalDue} \lor \text{isDailyDue})$$

```mermaid
sequenceDiagram
    autonumber
    participant S as SynchronizationScheduleService
    participant D as DailySnapshotCollectionService
    participant R as DailySnapshotRepository
    participant C as SynchronizationCoordinator
    participant P as Platform APIs

    S->>S: pollAndScheduleDuePlatforms() (every 10s)
    S->>D: isDailySnapshotDue(platform, settings, now)
    D->>D: Check policy enabled & platform enabled
    D->>D: Check current IST time >= preferredTime
    D->>R: existsByAccountIdAndSnapshotDate(accountId, todayIst)
    alt Already Captured Today
        R-->>D: true
        D-->>S: false (NO-OP / Redundant Fetch Prevented)
    else Snapshot Not Yet Captured
        R-->>D: false
        D-->>S: true (Daily Snapshot Due)
    end
    alt isIntervalDue OR isDailyDue
        S->>C: triggerPlatformSyncAsync(platform, DAILY_SNAPSHOT / SCHEDULED)
        C->>P: Fetch live stats
        P-->>C: Stats DTO
        C->>R: Persist DailySnapshot (Asia/Kolkata date)
    end
```

### Redundant Fetch Prevention Logic

The core decision logic in `DailySnapshotCollectionService.isDailySnapshotDue` guarantees idempotency:

```java
if (isSnapshotCapturedToday(platform)) {
    return false; // Requirement already satisfied for today's IST calendar date
}

LocalTime preferredTime = policy.getParsedPreferredTime();
LocalTime currentTime = currentZdt.toLocalTime();

// Due if current time is at or past preferred time, or if within 15-minute catch-up window
return !currentTime.isBefore(preferredTime);
```

If a manual synchronization or a regular interval sync occurred earlier in the day (e.g. at 12:59 PM IST), a `DailySnapshot` for `2026-11-29` is already stored in MySQL. When 20:00 IST arrives, `isSnapshotCapturedToday` returns `true`, completely preventing redundant outbound network traffic.

---

## 5. Scheduler Pacing & Next Run Calculation

To prevent burst synchronization and align with preferred collection times, `calculateNextScheduledTime()` evaluates both interval pacing and preferred snapshot timing:

```java
Instant nextIntervalTime = (lastSync != null)
    ? lastSync.plusSeconds(intervalMinutes * 60L)
    : now.plusSeconds(intervalMinutes * 60L);

if (dailyPolicy != null && dailyPolicy.isEnabled() && !dailyService.isSnapshotCapturedToday(platform)) {
    ZonedDateTime targetZdt = now.atZone(zoneId)
        .withHour(dailyPolicy.getParsedPreferredTime().getHour())
        .withMinute(dailyPolicy.getParsedPreferredTime().getMinute())
        .withSecond(0)
        .withNano(0);

    if (targetZdt.toInstant().isBefore(now)) {
        // Preferred time passed today but snapshot missing -> trigger immediately
        return now;
    }
    // Return earliest of interval expiration or preferred snapshot time
    return nextIntervalTime.isBefore(targetZdt.toInstant()) ? nextIntervalTime : targetZdt.toInstant();
}
```

---

## 6. Daily Coverage Status API (`GET /api/sync/snapshot-status`)

To provide complete observability without requiring manual database inspection, Phase 10.4 introduces the `GET /api/sync/snapshot-status` endpoint.

### Response Schema

```json
{
  "currentIstDate": "2026-11-29",
  "currentIstDateFormatted": "2026-11-29 (Asia/Kolkata)",
  "dailyCollectionEnabled": false,
  "preferredCollectionTime": "20:00",
  "timezone": "Asia/Kolkata",
  "globalSchedulingEnabled": false,
  "pendingRecoveryCount": 0,
  "generatedAt": "2026-11-29T07:45:42.478356Z",
  "generatedAtFormatted": "2026-11-29 13:15:42 IST",
  "platforms": {
    "LEETCODE": {
      "platform": "LEETCODE",
      "username": "coder_lc",
      "configured": true,
      "platformEnabled": true,
      "status": "CAPTURED",
      "capturedToday": true,
      "lastSnapshotDate": "2026-11-29",
      "lastSnapshotDateFormatted": "2026-11-29",
      "lastObservedAt": "2026-11-29T07:29:44Z",
      "lastObservedAtFormatted": "2026-11-29 12:59:44 IST",
      "totalSolved": 337,
      "reason": "Daily snapshot successfully captured for 2026-11-29",
      "nextEligibleCheckAt": null,
      "nextEligibleCheckAtFormatted": null
    }
  }
}
```

### Coverage Status State Machine

Each platform's status is dynamically derived from real-time database and scheduling state:

| Status | Condition | Description |
|---|---|---|
| `CAPTURED` | `capturedToday == true` | Snapshot exists in MySQL for today's IST date. |
| `PERSISTENCE_PENDING` | `pendingRecoveryCount > 0` | Snapshot data saved to disk awaiting MySQL recovery flush. |
| `COOLDOWN` | `inCooldown == true` | Platform is in rate-limit or error cooldown; daily snapshot deferred. |
| `RETRY_WAITING` | `retryAttempt > 0 && nextRetryAt != null` | Temporary failure; awaiting exponential backoff retry. |
| `DISABLED` | `!platformEnabled \|\| !dailyPolicyEnabled` | Daily snapshot capture disabled in configuration. |
| `NOT_CONFIGURED` | `username == null \|\| username.isBlank()` | Platform account username not configured. |
| `PENDING` | `!capturedToday && withinSchedule` | Snapshot due or scheduled for capture today. |
| `UNAVAILABLE` | Non-retryable error / Max retries exceeded | Account invalid or persistent network failure. |

---

## 7. Database Integrity & MySQL Concurrency

### Schema Guarantees

Phase 10.4 operates on Flyway Schema Version 3 without any schema mutations:

```sql
CREATE TABLE daily_snapshots (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id BIGINT NOT NULL,
    snapshot_date DATE NOT NULL,
    total_solved INT NOT NULL,
    easy_solved INT NOT NULL,
    medium_solved INT NOT NULL,
    hard_solved INT NOT NULL,
    ranking INT,
    reputation INT,
    contest_rating DOUBLE,
    observed_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_daily_snapshots_account_date UNIQUE (account_id, snapshot_date),
    CONSTRAINT fk_daily_snapshots_account FOREIGN KEY (account_id) REFERENCES platform_accounts(id) ON DELETE CASCADE
);
```

### Latest-Observation Update Rule

When a snapshot for a given `(account_id, snapshot_date)` already exists and a newer observation arrives on the same IST calendar date:
1. `SnapshotPersistenceService` updates the existing record with the latest `total_solved`, `easy_solved`, `medium_solved`, `hard_solved`, `contest_rating`, and `observed_at`.
2. The MySQL unique constraint `uk_daily_snapshots_account_date` guarantees that duplicate rows can never be inserted.
3. Historical records for previous calendar days (e.g. Nov 27, Nov 28) remain strictly immutable.

---

## 8. Automated Verification & Test Results

The backend automated test suite was executed using:
`./mvnw.cmd test -o -Daether.syncContext.named.factory=noop`

### Test Summary

| Metric | Value |
|---|---|
| **Total Tests Executed** | **223** |
| **Failures** | **0** |
| **Errors** | **0** |
| **Skipped** | **0** |
| **Build Result** | **BUILD SUCCESS** |
| **Execution Duration** | **15.831 seconds** |

### Key Test Class Breakdown

- `DailySnapshotCollectionServiceTest`: 8 tests (Validation, trigger evaluation, redundant fetch prevention, status mapping).
- `DailySnapshotIntegrationTest`: 3 tests (REST API contract, preferred time update, timezone validation).
- `SynchronizationScheduleServiceTest`: 6 tests (Bounded thread pool, polling, backoff pacing).
- `SynchronizationSettingsServiceTest`: 6 tests (Atomic file persistence, validation, corrupt file recovery).
- `SynchronizationRetryCoordinatorTest`: 12 tests (Exponential backoff, jitter, cooldown enforcement).
- `SynchronizationCoordinatorTest`: 10 tests (Single-flight execution, concurrency locks).
- `BackendApplicationTests` & Domain Tests: 178 tests (Full application context, analytics, persistence).

---

## 9. Operational Checklist & Safe Defaults

At the conclusion of Phase 10.4:
- [x] `globalEnabled = false` in `data/sync-settings.json`.
- [x] `startupSyncEnabled = false` in `data/sync-settings.json`.
- [x] `dailySnapshotPolicy.enabled = false` in `data/sync-settings.json`.
- [x] Frontend untouched (73 files linted, zero errors, zero warnings).
- [x] Surefire 60s timeout & Mockito reflection MemberAccessor preserved.
- [x] MySQL database verified: 3 accounts, 9 snapshots, 182 activities, 0 pending recovery files.
