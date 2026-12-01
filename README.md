# Project X — Unified Personal Coding Analytics Dashboard

Project X is a full-stack, self-hosted competitive programming and problem-solving analytics dashboard. It unifies solved metrics, difficulty breakdowns, activity heatmaps, historical growth trajectories, goal pacing, and synchronization telemetry across **LeetCode**, **GeeksforGeeks**, and **CodeChef** inside a single-user private workspace.

---

## Key Features

- **Multi-Platform Telemetry Aggregation**
  - **LeetCode**: GraphQL integration for solved counts (Easy, Medium, Hard), acceptance rate, contest rating, global ranking, and annual submission calendar heatmaps.
  - **GeeksforGeeks**: Community endpoint integration and verified manual import support for School, Basic, Easy, Medium, and Hard tiers, coding score, and streaks.
  - **CodeChef**: Community provider integration for solved problems, contest rating, global/country ranking, stars, and manual import calibration.
  - **Strict Data Provenance**: Every metric carries an explicit provenance indicator (`LIVE`, `IMPORTED`, `STALE`, `SAMPLE`, `UNAVAILABLE`) so cached or synthetic demonstration values are never confused with verified live observations.

- **Advanced Analytics & Goal Pacing Engine**
  - Eight dedicated analytics APIs covering coding velocity (daily, 7-day, 30-day windows), productivity & weekday habit rhythm, native platform difficulty distributions, cross-platform comparison, deterministic rule-based insights, milestone tracking, and deadline goal projections.
  - Historical observation tracking across snapshots, daily progress curves, activity records, contest history, and synchronization audit logs.

- **Centralized Synchronization & Resilience**
  - **Single-Flight Concurrency Locks**: Per-platform `ReentrantLock` coordination in `SynchronizationCoordinator` prevents overlapping sync runs and rejects duplicate triggers safely.
  - **Configurable Background Scheduling**: Bounded 2-thread scheduler (`SynchronizationScheduleService`) disabled by default (`globalEnabled: false`) with atomic `sync-settings.json` persistence.
  - **Intelligent Retries & Quarantine**: Failure classifier (`NETWORK_TEMPORARY`, `RATE_LIMIT_COOLDOWN`, `AUTH_CREDENTIAL`, `INVALID_ACCOUNT`, `PARSING_ERROR`, `FATAL_UNKNOWN`) with exponential backoff + jitter, rate-limit cooldowns, and quarantine protection for misconfigured handles.
  - **Daily Snapshot Automation**: Timezone-aware daily snapshot collection with redundant-fetch elimination (at most one snapshot per account per calendar day).
  - **Durable Disk Recovery**: Automatic write-through fallback to local recovery files if MySQL is unreachable, followed by idempotent replay upon database reconnection.

- **Private Single-User Authentication**
  - Dedicated `/login` gateway with dark/light themes, password visibility toggle, protected routes (`ProtectedRoute`), and one-click session sign-out.
  - Server-side Spring Security session management with BCrypt password hashing, HttpOnly `PROJECTX_SESSION` cookies, CSRF protection, session fixation migration, and brute-force rate limiting.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21 (JDK 26.0.1 compatible), Spring Boot 4.2.0, Spring Security, Spring Data JPA / Hibernate 7, Flyway Migrations, Lombok |
| **Database** | MySQL 8.0 (production persistence), H2 In-Memory in MySQL compatibility mode (isolated JPA test profile) |
| **Frontend** | React 19, Vite 8.3.8, Tailwind CSS v4, React Router DOM, Recharts, Lucide React |
| **Quality & Tooling** | Maven Wrapper (`mvnw` / `mvnw.cmd`), JUnit 5, MockMvc, Mockito, Oxlint |

---

## System Architecture

```mermaid
flowchart TD
    subgraph Frontend ["Frontend (React 19 + Vite 8 + Tailwind CSS v4)"]
        Login["/login Gateway & Theme Switcher"]
        Guard["ProtectedRoute Guard"]
        Pages["9 Application Routes\n(Overview, LeetCode, GFG, CodeChef, Analytics, Activity, Goals, Settings, Welcome)"]
        Client["API Client\n(credentials: include, Same-Site Origin)"]
    end

    subgraph Backend ["Backend (Spring Boot 4.2.0 + Spring Security)"]
        Sec["SecurityFilterChain\n(HttpOnly Cookie Session, CSRF, Session Fixation)"]
        Auth["AuthController & LoginRateLimiter\n(/api/auth/*, 5 attempts / 15 min)"]
        Prov["AdminUserProvisioningService\n(Env-Driven BCrypt Bootstrap)"]
        API["REST Controllers\n(/api/dashboard, /api/analytics/*, /api/history/*, /api/sync/*)"]
        Coord["SynchronizationCoordinator\n(Per-Platform Single-Flight Locks)"]
        Sched["SynchronizationScheduleService\n(Bounded 2-Thread Pool)"]
        Retry["Retry Coordinator & Failure Classifier"]
        Snap["DailySnapshotCollectionService"]
        Adapters["Platform Providers\n(LeetCode, GeeksforGeeks, CodeChef)"]
    end

    subgraph Storage ["Persistence & Recovery Layer"]
        MySQL[("MySQL 8.0\n(Flyway Schema v4)")]
        Disk["Offline Recovery Queue & Cache\n(gitignored backend/data/)"]
    end

    Login --> Client
    Guard --> Pages
    Pages --> Client
    Client --> Sec
    Sec --> Auth
    Sec --> API
    Auth --> MySQL
    Prov --> MySQL
    API --> Coord
    API --> Sched
    Sched --> Coord
    Coord --> Adapters
    Adapters --> Retry
    Coord --> Snap
    Snap --> MySQL
    Coord --> MySQL
    Coord -.->|DB Offline| Disk
    Disk -.->|Reconnect Replay| MySQL
```

---

## Database Design (Flyway v1–v4)

Database schema evolution is strictly managed via Flyway (`spring.jpa.hibernate.ddl-auto=validate`, `baseline-on-migrate=false`):

| Migration | Purpose |
|---|---|
| `V1__initial_schema.sql` | Creates core domain tables (`platform_accounts`, `daily_snapshots`, `activity_records`, `contest_history`, `sync_logs`) with foreign keys (`ON DELETE RESTRICT`) and uniqueness constraints. |
| `V2__refine_metric_integrity.sql` | Refines `is_rated` nullability, adds `migration_origin` provenance tracking, and enforces single active account uniqueness per platform. |
| `V3__sync_log_and_persistence_refinements.sql` | Adds `event_type`, `message`, and indexing to `sync_logs` for auditable telemetry. |
| `V4__create_users_table.sql` | Adds the `users` table (`email`, `password_hash`, `created_at`, `updated_at`, `last_login_at`) for single-administrator authentication. |

A starter MySQL database/user provisioning script template is provided at [backend/src/main/resources/db/setup_projectx_db.sql](backend/src/main/resources/db/setup_projectx_db.sql).

---

## Privacy & Security Architecture

- **Environment-Driven Secrets**: Database credentials (`DB_USERNAME`, `DB_PASSWORD`) and administrator bootstrap credentials (`PROJECTX_ADMIN_EMAIL`, `PROJECTX_ADMIN_PASSWORD`) are injected exclusively through environment variables or an untracked local `.env` file.
- **BCrypt Credential Storage**: `AdminUserProvisioningService` hashes `PROJECTX_ADMIN_PASSWORD` using BCrypt on first startup and never overwrites an existing account hash on restart. Plaintext passwords are never stored in the database or logged.
- **Session & Cookie Hardening**:
  - Server-side sessions stored behind an HttpOnly, `SameSite=Lax` cookie (`PROJECTX_SESSION`, 1-hour idle timeout).
  - Session fixation mitigation (`changeSessionId()`) triggered on authentication.
  - Cookie-based CSRF token support (`CookieCsrfTokenRepository`).
- **Brute-Force Protection**: `LoginRateLimiter` enforces a 15-minute window of up to 5 failed attempts per client IP or email address before issuing an HTTP `429 Too Many Requests` lockout for 15 minutes.
- **Endpoint Authorization**: All `/api/**` routes except `/api/auth/**` require `ROLE_ADMIN`; unauthenticated requests receive structured HTTP `401 Unauthorized` JSON responses.
- **CORS & Local Binding**: Backend binds to `127.0.0.1:8080` with CORS restricted to local origins (`http://localhost:5173`, `http://127.0.0.1:5173`).
- **Sanitized Audit Logs**: Synchronization logs scrub internal strings, tokens, cookies, and passwords before persistence.

---

## Local Installation & Setup

### Prerequisites
- **Java**: JDK 21 or higher (bytecode target: Java 21)
- **Database**: MySQL Server 8.0+
- **Node.js**: Node.js 18+ and npm 9+

### 1. Provision MySQL Database
1. Edit [backend/src/main/resources/db/setup_projectx_db.sql](backend/src/main/resources/db/setup_projectx_db.sql) locally (or run equivalent SQL in MySQL Workbench) substituting `your_mysql_username` and `YOUR_SECURE_PASSWORD_HERE` with strong local credentials.
2. Verify MySQL 8.0 is listening on `127.0.0.1:3306`.

### 2. Configure Backend Environment
Create `backend/.env` from the sanitized template [backend/.env.example](backend/.env.example):

```bash
cp backend/.env.example backend/.env
```

Set your local values in `backend/.env` (never commit `.env`):
```properties
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=projectx_db
DB_USERNAME=your_mysql_username
DB_PASSWORD=your_secure_mysql_password
SPRING_PROFILES_ACTIVE=mysql
PROJECTX_ADMIN_EMAIL=admin@example.com
PROJECTX_ADMIN_PASSWORD=your_strong_unique_admin_password
```

### 3. Configure Frontend Environment
Create `frontend/.env` from [frontend/.env.example](frontend/.env.example):

```bash
cp frontend/.env.example frontend/.env
```

Install frontend packages:
```bash
cd frontend
npm install
```

### 4. Authentication Setup & Running Locally
1. **Start the Spring Boot backend (`127.0.0.1:8080`)**:
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```
   On first startup with `SPRING_PROFILES_ACTIVE=mysql`, Flyway validates and applies migrations `V1`–`V4`, and `AdminUserProvisioningService` provisions your `PROJECTX_ADMIN_EMAIL` user with a BCrypt hash of `PROJECTX_ADMIN_PASSWORD`.
   *(Note: Once provisioned, changing `PROJECTX_ADMIN_PASSWORD` in `.env` will not automatically overwrite the existing `users.password_hash` row on restart; rotate the stored BCrypt hash explicitly in MySQL when rotating credentials.)*

2. **Start the React Vite frontend (`127.0.0.1:5173`)**:
   ```bash
   cd frontend
   npm run dev
   ```

3. **Access the Workspace**:
   Open `http://127.0.0.1:5173/`. Unauthenticated visitors are redirected to `/login`. Sign in with the administrator email and password you configured in `backend/.env`, then configure your LeetCode, GeeksforGeeks, or CodeChef handles in **Settings**.

---

## Automated Testing & Verification

### Backend Unit & Integration Tests
All JPA and integration tests run against an isolated in-memory H2 database (`test-jpa` profile) without touching local MySQL data:
```bash
cd backend
./mvnw test -o
```

### Frontend Linting & Production Build
```bash
cd frontend
npx oxlint
npm run build
```

---

## Repository Hygiene

Runtime state (`backend/data/`), `.env` credential files, SQL dumps/backups, offline `.recovery` files, local logs, debug screenshots, and build outputs (`target/`, `dist/`, `node_modules/`) are excluded via `.gitignore` so personal telemetry and local secrets remain strictly on your machine.
