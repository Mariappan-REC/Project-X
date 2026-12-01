# Intelligent Retry, Exponential Backoff, Provider Cooldowns, and Startup Recovery Architecture

## 1. Architectural Overview

Project X Phase 10.3 introduces resilience, fault tolerance, and rate-limit safety into the centralized synchronization subsystem. Building upon the Phase 10.1 `SynchronizationCoordinator` and Phase 10.2 `SynchronizationScheduleService`, this phase implements a deterministic failure classification taxonomy, truncated exponential backoff with full/equal jitter, dynamic provider cooldowns respecting upstream `Retry-After` headers, atomic runtime state persistence, account switch invalidation, and non-blocking startup synchronization.

```
                      +-----------------------------------+
                      |   Scheduled / Manual Trigger     |
                      +-----------------+-----------------+
                                        |
                                        v
                      +-----------------------------------+
                      |   Cooldown & Backoff Verification |
                      |   (isInCooldown / isRetryWaiting) |
                      +--------+-----------------+--------+
                               |                 |
                [In Cooldown]  |                 | [Permitted]
                               v                 v
                 +-------------------+  +--------------------+
                 | Rejection (HTTP   |  | Single-Flight Lock |
                 | 200 RATE_LIMITED) |  | Execution          |
                 +-------------------+  +---------+----------+
                                                  |
                                                  v
                                        +--------------------+
                                        | Platform Provider  |
                                        | (HTTP Fetch)       |
                                        +----+----------+----+
                                             |          |
                                   [Success] |          | [Failure / 429]
                                             v          v
                        +----------------------+      +----------------------+
                        | resetSuccess()       |      | FailureClassifier    |
                        | (consecutiveFail=0,  |      | -> evaluateFailure() |
                        |  budget restored)    |      | -> backoff + jitter  |
                        +----------+-----------+      +----------+-----------+
                                   |                             |
                                   +--------------+--------------+
                                                  |
                                                  v
                                      +-----------------------+
                                      | Atomic Runtime State  |
                                      | (sync-runtime-state)  |
                                      +-----------------------+
```

---

## 2. Failure Classification Taxonomy

Project X classifies all synchronization errors into fine-grained categories to determine whether a failure is retryable or permanent:

```java
public enum SynchronizationFailureCategory {
    RATE_LIMITED(true),       // HTTP 429, Retry-After header present
    CONNECT_TIMEOUT(true),    // Socket timeout, TCP connect timeout
    READ_TIMEOUT(true),       // Socket read timeout, HTTP timeout
    NETWORK_IO(true),         // Connection reset, broken pipe, DNS lookup failure
    SERVER_ERROR(true),       // HTTP 500, 502, 503, 504
    CLIENT_ERROR(false),      // HTTP 400, 401, 403, 404, invalid query syntax
    PARSE_ERROR(false),       // JSON malformed, unparseable schema change
    ACCOUNT_NOT_FOUND(false), // User profile does not exist on target platform
    UNKNOWN_FAILURE(false);   // Unclassified permanent exceptions
}
```

### Classification Rules (`SynchronizationFailureClassifier`)
1. **HTTP Status Code Mapping**:
   - `429` &rarr; `RATE_LIMITED`
   - `500, 502, 503, 504` &rarr; `SERVER_ERROR`
   - `400, 401, 403, 404, 422` &rarr; `CLIENT_ERROR`
2. **Exception & Message Pattern Matching**:
   - Matches keywords: `rate limit`, `too many requests`, `timed out`, `connection reset`, `unknown host`, `connection refused`, `user not found`, `profile not found`.
3. **HTTP `Retry-After` Header Parsing**:
   - **Delta-seconds**: Integer duration in seconds (e.g., `Retry-After: 120` &rarr; 2 minutes).
   - **RFC 1123 HTTP-Date**: Absolute timestamp (e.g., `Retry-After: Sun, 29 Nov 2026 09:30:00 GMT`).
   - If invalid or past, gracefully falls back to the configured `defaultCooldownMinutes`.

---

## 3. Configurable Retry Policy

The retry policy is persisted within `data/sync-settings.json` under `retryPolicy` and is dynamically configurable via `PUT /api/sync/settings`:

```json
{
  "maxRetries": 2,
  "initialRetryDelayMinutes": 5,
  "backoffMultiplier": 2.0,
  "maxBackoffMinutes": 60,
  "jitterRatio": 0.2,
  "defaultCooldownMinutes": 15
}
```

### Validation Constraints
| Parameter | Range | Default | Description |
|---|---|---|---|
| `maxRetries` | 1 &ndash; 5 | 2 | Maximum retry attempts before exhausting retry budget |
| `initialRetryDelayMinutes` | 1 &ndash; 60 | 5 | Base delay for the first retry attempt |
| `backoffMultiplier` | 1.5 &ndash; 4.0 | 2.0 | Exponential progression factor |
| `maxBackoffMinutes` | 5 &ndash; 240 | 60 | Upper bound for exponential backoff delay |
| `jitterRatio` | 0.0 &ndash; 0.5 | 0.2 | Random uniform spread factor (+/- ratio) |
| `defaultCooldownMinutes` | 1 &ndash; 120 | 15 | Cooldown duration applied on rate limits lacking `Retry-After` |

---

## 4. Exponential Backoff and Jitter Formulation

### Backoff Progression
For attempt $k \in \{1, \dots, \text{maxRetries}\}$:
$$\text{nominalDelay}(k) = \min\left(\text{initialDelay} \times \text{multiplier}^{k-1}, \, \text{maxBackoff}\right)$$

### Uniform Jitter Application
To eliminate the "thundering herd" problem across concurrent tasks:
$$\text{jitterRange} = \text{nominalDelay} \times \text{jitterRatio}$$
$$\text{actualDelay} = \text{nominalDelay} + \text{Uniform}(-\text{jitterRange}, \, +\text{jitterRange})$$
$$\text{actualDelay} = \max(\text{actualDelay}, \, 1\text{ second})$$

### Cooldown Precedence Rule
If an upstream provider enforces a rate-limit cooldown:
$$\text{effectiveDelay} = \max(\text{backoffWithJitter}, \, \text{cooldownDuration})$$
The upstream provider's explicit `Retry-After` **always takes precedence** over shorter configured backoff intervals and is never truncated to `maxBackoffMinutes`.

---

## 5. Provider Rate Limiting and Strict Upstream Protection

1. **Client Header Inspection**:
   - `LeetCodePublicGraphQLProvider`, `GeeksForGeeksCommunityApiProvider`, and `CodeChefCommunityApiProvider` capture HTTP 429 status codes and extract `Retry-After` headers.
   - Upon encountering HTTP 429, providers throw `ProviderRateLimitException(message, retryAfterDuration)`.
2. **Coordinator Lock & Cooldown Gate**:
   - Both automatic scheduled tasks and manual user requests (`POST /api/sync`) check `retryState.isInCooldown(now)`.
   - If in cooldown, requests are immediately rejected with HTTP 200 and status `RATE_LIMITED` without dispatching upstream HTTP requests.
   - The diagnostic message returns the exact formatted timestamp when the cooldown expires and the remaining minutes.

---

## 6. Atomic Runtime State Persistence

### Storage Location & Structure
Runtime retry counters, backoff timers, failure classifications, and cooldowns are isolated from static settings and persisted at `data/sync-runtime-state.json`:

```json
{
  "lastUpdated": "2026-11-29T03:22:00.000000Z",
  "platforms": {
    "LEETCODE": {
      "platform": "LEETCODE",
      "username": "coder_lc",
      "consecutiveFailures": 0,
      "currentRetryAttempt": 0,
      "remainingBudget": 2,
      "lastAttemptAt": null,
      "lastSuccessfulSync": null,
      "nextRetryPermittedAt": null,
      "cooldownExpiresAt": null,
      "lastFailureCategory": null,
      "lastDiagnosticReason": null
    }
  }
}
```

### Atomic File Write Protocol
To guard against partial writes or crashes:
1. `SynchronizationRuntimeStateService` serializes state to `data/sync-runtime-state.json.<timestamp>.tmp`.
2. Flushes and forces disk synchronization.
3. Performs an atomic move (`StandardCopyOption.ATOMIC_MOVE`, falling back to `REPLACE_EXISTING`).

### Account Switch Invalidation
When `SynchronizationScheduleService.refreshState()` detects that the configured username for a platform has changed:
1. It invalidates the previous user's retry budget, pending retry timers, and cooldowns.
2. It resets `consecutiveFailures` to 0 and restores `remainingBudget` to `maxRetries`.
3. This guarantees that switching accounts or correcting an invalid username never penalizes the newly bound account.

---

## 7. Safe Startup Synchronization

### ApplicationReadyEvent Listener
Project X integrates safe startup synchronization via `@EventListener(ApplicationReadyEvent.class)`:

```java
@EventListener(ApplicationReadyEvent.class)
public void onApplicationReady() {
    SynchronizationSettings settings = settingsService.getSettings();
    if (!settings.isGlobalEnabled() || !settings.isStartupSyncEnabled()) {
        log.info("Startup synchronization skipped (globalEnabled: {}, startupSyncEnabled: {})",
                settings.isGlobalEnabled(), settings.isStartupSyncEnabled());
        return;
    }
    // Asynchronously dispatches eligible platforms without blocking main thread
}
```

### Safety Guarantees
- **Disabled by Default**: Requires explicit activation (`globalEnabled: true` AND `startupSyncEnabled: true`).
- **Non-Blocking**: Dispatched through the bounded 2-thread scheduler executor pool; never stalls Spring Boot startup or HTTP listener binding.
- **Provider-Safe**: Checks active cooldowns and retry delays prior to dispatching requests.

---

## 8. Offline Durable Database Replay

Database persistence errors do not consume network retry budgets. When `trigger = RECOVERY`:
1. `SynchronizationCoordinator.executeRecoveryReplay()` replays observations queued in `data/recovery/` directly into MySQL.
2. Zero external HTTP calls are dispatched to LeetCode, GeeksforGeeks, or CodeChef.
3. Durable disk replay is decoupled from upstream provider network health.

---

## 9. Verification & Quality Assurance

- **Backend Automated Tests**: **206 passed** (0 failures, 0 errors, 0 skipped) in 21.93 seconds.
- **Frontend Code Quality**: **73 files linted** with 0 errors and 0 warnings using `oxlint`.
- **Frontend Production Build**: Built cleanly with Vite in 1.74s.
- **MySQL Database Verification**:
  - `platform_accounts`: 3
  - `daily_snapshots`: 9
  - `activity_records`: 182
  - `contest_history`: 0
  - `sync_logs`: 77
  - `pendingRecoveryCount`: 0
  - Zero mutations to legitimate historical records.
- **Default Safeguards**: Global automatic scheduling and startup synchronization remain strictly disabled (`globalEnabled = false`, `startupSyncEnabled = false`).
