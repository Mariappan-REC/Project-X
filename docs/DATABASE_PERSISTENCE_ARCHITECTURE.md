# Project X — Database & Persistence Architecture

## 1. Executive Summary & Architecture Overview

Project X is a personal unified coding dashboard that integrates metrics across LeetCode, GeeksforGeeks, and CodeChef. Phase 8 transitions Project X from a purely local file-based JSON caching architecture to a hybrid, enterprise-grade dual-tier persistence system combining MySQL 8.0 relational persistence with automatic local file fallback.

### Key Architectural Principles
- **Strict Read-Write Decoupling:** Historical analytical queries are strictly read-only (`@Transactional(readOnly = true)`) and never trigger external network requests or database writes.
- **Continuous Background Persistence:** Realtime platform synchronizations persist accounts, daily performance snapshots, submission activity heatmaps, contest histories, and audit logs.
- **Durable Disk-Based Resilience:** Database write failures or network drops automatically serialize unpersisted observations into `data/recovery/*.json` disk queues, surviving application restarts and auto-draining once the database recovers.
- **Zero-Mutation Guarantees:** Historical REST API requests trigger zero database mutations, zero sync log entries, and zero config modifications.
- **Dual-Mode Portability:** The application runs seamlessly in full relational mode (`SPRING_PROFILES_ACTIVE=mysql`) or standalone JSON cache mode (`SPRING_PROFILES_ACTIVE=default`), verified by Spring Boot's dynamic `ObjectProvider` dependency injection.

---

## 2. Entity-Relationship (ER) Diagram

```mermaid
erDiagram
    platform_accounts ||--o{ daily_snapshots : "has many (1:N)"
    platform_accounts ||--o{ activity_records : "has many (1:N)"
    platform_accounts ||--o{ contest_history : "has many (1:N)"
    platform_accounts ||--o{ sync_logs : "audits (1:N)"

    platform_accounts {
        bigint id PK "AUTO_INCREMENT"
        varchar(32) platform "NOT NULL (LEETCODE, GEEKSFORGEEKS, CODECHEF)"
        varchar(100) username "NOT NULL"
        varchar(150) display_name "NULL"
        varchar(500) profile_url "NULL"
        varchar(500) avatar_url "NULL"
        varchar(100) country "NULL"
        varchar(255) institution "NULL"
        boolean is_active "NOT NULL DEFAULT TRUE"
        varchar(32) active_platform "VIRTUAL GENERATED (CASE WHEN is_active=1 THEN platform ELSE NULL END)"
        timestamp created_at "NOT NULL DEFAULT CURRENT_TIMESTAMP"
        timestamp updated_at "NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
    }

    daily_snapshots {
        bigint id PK "AUTO_INCREMENT"
        bigint account_id FK "NOT NULL REFERENCES platform_accounts(id)"
        date snapshot_date "NOT NULL (Asia/Kolkata date boundary)"
        int total_solved "NULL"
        int easy_solved "NULL"
        int medium_solved "NULL"
        int hard_solved "NULL"
        int basic_solved "NULL"
        int school_solved "NULL"
        int coding_score "NULL"
        int monthly_score "NULL"
        double contest_rating "NULL"
        double highest_rating "NULL"
        int global_rank "NULL"
        int country_rank "NULL"
        int institute_rank "NULL"
        varchar(20) stars "NULL"
        varchar(20) division "NULL"
        int accepted_submissions "NULL"
        int total_submissions "NULL"
        double acceptance_rate "NULL"
        int current_streak "NULL"
        int max_streak "NULL"
        int total_active_days "NULL"
        date metric_coverage_start "NULL"
        date metric_coverage_end "NULL"
        varchar(32) provenance "NOT NULL DEFAULT 'LIVE'"
        varchar(64) migration_origin "NULL"
        timestamp observed_at "NOT NULL (UTC)"
        timestamp created_at "NOT NULL DEFAULT CURRENT_TIMESTAMP"
        timestamp updated_at "NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
    }

    activity_records {
        bigint id PK "AUTO_INCREMENT"
        bigint account_id FK "NOT NULL REFERENCES platform_accounts(id)"
        date activity_date "NOT NULL"
        int activity_count "NOT NULL"
        varchar(32) activity_type "NOT NULL"
        varchar(50) source "NULL"
        varchar(32) provenance "NOT NULL DEFAULT 'LIVE'"
        varchar(64) migration_origin "NULL"
        timestamp observed_at "NOT NULL (UTC)"
        timestamp created_at "NOT NULL DEFAULT CURRENT_TIMESTAMP"
        timestamp updated_at "NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
    }

    contest_history {
        bigint id PK "AUTO_INCREMENT"
        bigint account_id FK "NOT NULL REFERENCES platform_accounts(id)"
        varchar(100) contest_code "NOT NULL"
        varchar(255) contest_name "NOT NULL"
        date contest_date "NULL"
        timestamp contest_timestamp "NULL"
        int contest_rank "NULL"
        double rating_before "NULL"
        double rating_after "NULL"
        double rating_change "NULL"
        boolean is_rated "NULL DEFAULT NULL"
        varchar(32) provenance "NOT NULL DEFAULT 'LIVE'"
        varchar(64) migration_origin "NULL"
        timestamp observed_at "NOT NULL (UTC)"
        timestamp created_at "NOT NULL DEFAULT CURRENT_TIMESTAMP"
        timestamp updated_at "NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
    }

    sync_logs {
        bigint id PK "AUTO_INCREMENT"
        bigint account_id FK "NULL REFERENCES platform_accounts(id)"
        varchar(32) platform "NOT NULL"
        varchar(32) sync_status "NOT NULL (SUCCESS, FAILED, PERSISTENCE_FAILED)"
        varchar(32) event_type "NOT NULL DEFAULT 'LIVE_SYNC' (LIVE_SYNC, MANUAL_IMPORT, MIGRATION)"
        varchar(100) provider_used "NULL"
        timestamp started_at "NOT NULL (UTC)"
        timestamp completed_at "NOT NULL (UTC)"
        bigint duration_ms "NULL"
        text error_message "NULL"
        text message "NULL"
        timestamp created_at "NOT NULL DEFAULT CURRENT_TIMESTAMP"
    }
```

---

## 3. Relational Schema & Table Specifications

The relational schema is implemented in InnoDB with `utf8mb4` character set and `utf8mb4_unicode_ci` collation.

### Constraints & Integrity Rules
1. **Foreign Key Integrity:** All domain tables (`daily_snapshots`, `activity_records`, `contest_history`, `sync_logs`) reference `platform_accounts(id)` with `ON DELETE RESTRICT`, strictly preventing accidental cascading loss of historical metric data.
2. **Deterministic Active Platform Uniqueness (`uk_platform_single_active`):** Enforced via a virtual generated column `active_platform = (CASE WHEN is_active = TRUE THEN platform ELSE NULL END)` indexed with a `UNIQUE` constraint. Because standard SQL unique indexes allow multiple `NULL` values, the database allows unlimited inactive historical accounts per platform while preventing more than one active account.
3. **Daily Snapshot Uniqueness (`uk_daily_snapshots_account_date`):** Unique constraint on `(account_id, snapshot_date)` guarantees at most one snapshot per account per calendar date.
4. **Daily Activity Uniqueness (`uk_activity_account_date_type`):** Unique constraint on `(account_id, activity_date, activity_type)` guarantees idempotent activity heatmap ingestion.
5. **Contest History Uniqueness (`uk_contest_account_code`):** Unique constraint on `(account_id, contest_code)` prevents duplicate contest registrations.
6. **Nullability of Unsupported Platform Metrics:** Metrics not universally provided across platforms (e.g. CodeChef rating/stars when unrated, GeeksforGeeks contest ranks, school/basic solved counts) are strictly `NULLABLE` rather than defaulted to `0`, accurately distinguishing "unsupported / unrated" from "zero".

---

## 4. Flyway Database Migrations

Database schema versioning is managed strictly through Flyway (`spring.flyway.enabled=true`, `spring.flyway.baseline-on-migrate=false`).

| Version | Script Name | Description | Checksum | Status |
| :--- | :--- | :--- | :--- | :--- |
| **V1** | `V1__initial_schema.sql` | Initial schema: 5 domain tables, foreign keys, base indices | `1578797986` | SUCCESS |
| **V2** | `V2__refine_metric_integrity.sql` | Decoupled data provenance from migration origins; made `contest_history.is_rated` nullable; enforced `uk_platform_single_active` virtual column | `-2124540264` | SUCCESS |
| **V3** | `V3__sync_log_and_persistence_refinements.sql` | Added `event_type` and `message` to `sync_logs`; cleaned historical migration logs; added `idx_sync_logs_event_type` | `1214192270` | SUCCESS |

---

## 5. Continuous Persistence Architecture

The persistence layer coordinates account synchronization, snapshots, activity records, and sync audits.

```
       [External Platform Sync / Manual Import]
                         │
                         ▼
           PlatformPersistenceService
                         │
         ┌───────────────┴───────────────┐
         ▼                               ▼
MySqlPlatformPersistenceService   NoOpPlatformPersistenceService
   (Profile: mysql, test-jpa)            (Profile: default)
         │                               │
  ┌──────┴───────────────────┐      [JSON File Cache Only]
  │ Platform Account Lock    │
  │ (Thread-Safe per Account)│
  └──────┬───────────────────┘
         │
    Try DB Write ──► [Success] ──► Audit Log ('SUCCESS')
         │                              ▲
         ▼                              │
    [DB Failure]                        │ (on next write or restart)
         │                              │
         ├───────────────────────► Auto-Drain Recovery Queue
         ▼
   enqueueRecovery()
         │
         ▼
Write to data/recovery/*.json
Audit Log ('PERSISTENCE_FAILED')
```

### Concurrency & Thread Safety
- **Per-Account Granular Locks:** `platformLocks.computeIfAbsent(platform + ":" + username.toLowerCase(), k -> new Object())` synchronizes persistence operations per account, preventing race conditions or deadlocks during concurrent multi-platform synchronizations.
- **Transaction Rollback:** Persistence methods run within atomic transactions. In the event of a database constraint error, the transaction rolls back cleanly without dirtying the database state.

---

## 6. Durable Disk-Based Recovery System

When MySQL connectivity is lost or a transient deadlock occurs, Project X guarantees zero data loss through its durable recovery subsystem.

1. **Failure Interception:** Any failure inside `persistLeetCodeDirect`, `persistGeeksForGeeksDirect`, or `persistCodeChefDirect` is caught by `MySqlPlatformPersistenceService`.
2. **Durable Disk Queuing:** The observation payload is serialized into a JSON document in `data/recovery/<timestamp>_<platform>_<username>.json` with full metadata (`syncStart`, `providerUsed`, `manualImport`, `enqueuedAt`).
3. **Audit Log Recording:** An audit entry is recorded in `sync_logs` with status `PERSISTENCE_FAILED`.
4. **Auto-Recovery on Restart:** During Spring Boot startup (`@PostConstruct initDurableRecovery`), the service checks `data/recovery/` and replays pending observations.
5. **Runtime Auto-Drain:** After any successful persistence operation, `drainPendingRecoveryIfAny()` automatically attempts to flush all pending files in chronological order.
6. **Commit-Bound File Deletion:** A recovery file is removed from disk (`Files.deleteIfExists(file)`) only after successful transactional persistence to MySQL.

---

## 7. Historical REST APIs

The backend exposes five dedicated historical endpoints under `/api/history`. All endpoints are strictly read-only and enforce active-account isolation unless an explicit `accountId` is supplied.

### Endpoint Catalog

| Method | Endpoint | Description | Query Parameters |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/history/snapshots` | Chronological paginated daily snapshots | `platform`, `accountId`, `from`, `to`, `page`, `size` |
| `GET` | `/api/history/progress` | Solved trajectory with platform & combined counts | `platform`, `from`, `to` |
| `GET` | `/api/history/activity` | Heatmap activity records & unified active days | `platform`, `accountId`, `activityType`, `from`, `to`, `page`, `size` |
| `GET` | `/api/history/contests` | Historical contest participation & rating history | `platform`, `accountId`, `from`, `to`, `page`, `size` |
| `GET` | `/api/history/sync-logs` | Synchronization audit logs & execution durations | `platform`, `syncStatus`, `eventType`, `from`, `to`, `page`, `size` |

### Key API Guarantees
- **Active Account Isolation:** Unless `accountId` is specified, repository JPQL queries apply `WHERE (:accountId IS NOT NULL OR a.active = true)` so inactive accounts do not skew active calculations.
- **Mathematical Union of Active Days:** Active calendar days are calculated via `COUNT(DISTINCT r.activityDate)`, collapsing overlapping activity across LeetCode, GeeksforGeeks, and CodeChef into unified distinct calendar days.
- **Combined Solved Aggregation:** Sum of solved problems across active platforms without deduplication (problem identifiers are platform-specific).
- **Incomplete Observation Flagging:** If an observation date does not have observations for all active platforms, `coverageComplete = false` and `combinedSolved = null`, instructing frontend charts to render a clean gap (`connectNulls={false}`).

---

## 8. Frontend Integration Architecture

Frontend integration is powered by custom React hooks with route-level code splitting:

- `useHistoricalProgress`: Consumes `/api/history/progress` for trajectory analytics.
- `useHistoricalSnapshots`: Consumes `/api/history/snapshots` for tabular snapshot audits.
- `useHistoricalActivity`: Consumes `/api/history/activity` with bounded concurrency batching (batches of 2) and partial calendar failure detection.
- `useHistoricalContests`: Consumes `/api/history/contests` with friendly empty-state handling.
- `useSyncHistory`: Consumes `/api/history/sync-logs` for realtime audit monitoring in Settings.

### Bundle Optimization
Route-level lazy loading (`React.lazy` + `Suspense`) in `App.jsx` reduced initial JavaScript bundle size from 1.04 MB to 797.78 kB, ensuring fast sub-second initial load.

---

## 9. Backup and Disaster Recovery Runbook

### Creating a Timestamped Database Backup
Use `mysqldump` with `--no-tablespaces` to avoid requiring global administrative privileges, and source database credentials from `backend/.env` without echoing secrets:

```bash
# Windows PowerShell (Non-Destructive Backup)
$envContent = Get-Content -Path "backend\.env" -Encoding utf8
$dbUser = ""; $dbPass = ""; $dbName = ""
foreach ($l in $envContent) {
    if ($l -match "^DB_USERNAME=(.*)$") { $dbUser = $matches[1].Trim() }
    if ($l -match "^DB_PASSWORD=(.*)$") { $dbPass = $matches[1].Trim() }
    if ($l -match "^DB_NAME=(.*)$") { $dbName = $matches[1].Trim() }
}
$env:MYSQL_PWD = $dbPass
$backupFile = "backend\data\backups\projectx_db_backup_$(Get-Date -Format 'yyyyMMdd_HHmmss').sql"

& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" `
    -h 127.0.0.1 -P 3306 -u $dbUser --no-tablespaces `
    --single-transaction --quick --routines --triggers `
    --result-file=$backupFile $dbName
```

### Safe Verification & Restore Procedure (Non-Destructive)
Never restore directly into active `projectx_db`. Always verify backups in a temporary validation database first:

```sql
-- Step 1: Create a disposable test database
CREATE DATABASE projectx_verify_restore CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Step 2: Restore the dump into the verification database
-- mysql -h 127.0.0.1 -P 3306 -u your_mysql_username projectx_verify_restore < projectx_db_backup_YYYYMMDD_HHMMSS.sql

-- Step 3: Verify table counts in the restored database
SELECT 'platform_accounts', count(*) FROM projectx_verify_restore.platform_accounts
UNION ALL SELECT 'daily_snapshots', count(*) FROM projectx_verify_restore.daily_snapshots
UNION ALL SELECT 'activity_records', count(*) FROM projectx_verify_restore.activity_records
UNION ALL SELECT 'contest_history', count(*) FROM projectx_verify_restore.contest_history
UNION ALL SELECT 'sync_logs', count(*) FROM projectx_verify_restore.sync_logs;

-- Step 4: Drop the disposable verification database
DROP DATABASE projectx_verify_restore;
```

---

## 10. Local Environment & Startup Instructions

### Prerequisites
- **Java JDK:** 26.0.1 (targeting Java 21 bytecode)
- **Spring Boot:** 4.2.0
- **Node.js:** v22+
- **MySQL Server:** 8.0.46 running as Windows service `MySQL80` on port 3306

### Starting the Application

#### 1. Backend Startup (MySQL Mode)
```bash
cd backend
# Ensure .env is present with DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD
set JAVA_HOME=C:\Program Files\Java\jdk-26.0.1
set PATH=C:\Program Files\Java\jdk-26.0.1\bin;%PATH%
mvnw.cmd -Daether.syncContext.named.factory=noop spring-boot:run
```

#### 2. Backend Startup (Standalone JSON Mode — Zero Database Dependency)
```bash
cd backend
set JAVA_HOME=C:\Program Files\Java\jdk-26.0.1
set PATH=C:\Program Files\Java\jdk-26.0.1\bin;%PATH%
mvnw.cmd -Daether.syncContext.named.factory=noop spring-boot:run -Dspring-boot.run.profiles=default
```

#### 3. Frontend Startup
```bash
cd frontend
npm install
npm run dev -- --host 127.0.0.1 --port 5173
```

---

## 11. Security, Isolation & Known Limitations

1. **Network Binding:** Backend binds strictly to `127.0.0.1:8080`, frontend binds to `127.0.0.1:5173`, and MySQL is bound to `127.0.0.1:3306`.
2. **CORS Restrictions:** Restricts origins to `http://localhost:5173` and `http://127.0.0.1:5173`.
3. **Credential Protection:**
   - `.env` and `*.sql` backups are excluded by `.gitignore`.
   - `.env.example` contains placeholders only (`DB_PASSWORD=your_secure_password_here`).
   - `sync_logs` explicitly logs sanitized messages without tokens, cookies, or secrets.
4. **Least Privilege Database User:** `your_mysql_username@localhost` possesses `GRANT USAGE ON *.*` and `GRANT ALL PRIVILEGES ON projectx_db.*`, strictly isolated to localhost without administrative privileges.
5. **Year 2038 Boundary:** The schema utilizes `TIMESTAMP` for observation times, which has an upper boundary of `2038-01-19 03:14:07 UTC`. If support beyond 2038 is required in future releases, a migration to `DATETIME(6)` should be executed.
