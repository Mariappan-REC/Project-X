# Frontend Synchronization Settings & Live Controls Architecture — Phase 10.5

## 1. Executive Summary

Phase 10.5 of Project X implements a comprehensive, responsive, and robust frontend synchronization settings interface. Built within the existing **React 19**, **Vite 8.3.8**, and **Tailwind CSS v4** architecture, this interface seamlessly connects client-side controls to the centralized backend infrastructure established in Phases 10.1–10.4.

Users can now configure global automatic background scheduling, manage individual platform intervals and toggles, schedule daily historical snapshot collection with India Standard Time (IST) calendar boundary alignment, monitor live coordinator and platform telemetry in real time, and trigger single-flight manual synchronizations directly from the dashboard.

### Core Architectural Principles

1. **Backend as the Single Source of Truth**: The browser never runs background sync timers or competing schedulers. All scheduling eligibility, cooldown enforcement, and retry evaluations remain strictly within `SynchronizationScheduleService` and `SynchronizationCoordinator`.
2. **Safe Defaults Maintained**: The interface boots with safety switches respected (`globalEnabled = false`, `dailySnapshotPolicy.enabled = false`). Automation is never enabled silently or without explicit user intent.
3. **Bounded Real-Time Telemetry**: Real-time updates during active synchronization use bounded polling (2000ms intervals, max 10 cycles), automatically terminating once the coordinator returns to `IDLE`.
4. **Transparent Historical Snapshot Coverage**: Renders full diagnostic details across all **eight** backend-reported coverage states (`CAPTURED`, `PENDING`, `RETRY_WAITING`, `COOLDOWN`, `PERSISTENCE_PENDING`, `DISABLED`, `NOT_CONFIGURED`, `UNAVAILABLE`).
5. **Zero Mutation to Existing Foundations**: Preserves MySQL Flyway schema version 3, maintains 100% compatibility across all 9 application routes, passes 223 automated backend tests, and maintains zero lint errors/warnings across 78 frontend files.

---

## 2. Component Hierarchy & Architecture

The frontend synchronization settings interface is designed with strict modular separation of concerns:

```mermaid
graph TD
    A[SettingsPage.jsx] --> B[Settings Navigation Tabs]
    B -->|all / accounts| C[Platform Account Integrations<br/>LeetCode, GfG, CodeChef]
    B -->|all / sync| D[SynchronizationSettingsSection.jsx]
    B -->|all / database| E[Database & Persistence Storage Card]
    B -->|all / audit| F[SyncHistoryViewer.jsx]
    
    subgraph D_Content[SynchronizationSettingsSection Architecture]
        D --> D1[Header & Telemetry Bar<br/>Live status, locks, date, Sync All]
        D --> D2[Section A: Global Auto-Sync Switch<br/>Master toggle with explanatory copy]
        D --> D3[Section B: Daily Historical Snapshots<br/>Time picker, presets, timezone & Coverage Grid]
        D3 --> D31[SnapshotStatusBadge.jsx<br/>8-state coverage badges]
        D --> D4[Section C: Platform Sync Cards<br/>Interval selector, next scheduled, manual sync]
        D --> D5[Save Settings & Reset Action Footer<br/>Dirty detection, validation & persistence]
    end

    D --> G[useSyncSettings.js Hook]
    G --> H[syncApi.js Client]
    H --> I[Backend REST Endpoints<br/>/api/sync/*]
```

### File Locations

| Component / Module | Path | Description |
|---|---|---|
| **API Client** | `frontend/src/services/syncApi.js` | REST client encapsulating `/api/sync/settings`, `/api/sync/status`, `/api/sync/snapshot-status`, `/api/sync` |
| **API Re-export** | `frontend/src/api/syncApi.js` | Standardized API re-export following project conventions |
| **State Hook** | `frontend/src/hooks/useSyncSettings.js` | Custom hook for form editing, dirty tracking, validation, bounded polling, and sync actions |
| **Status Badge** | `frontend/src/components/SnapshotStatusBadge.jsx` | Accessible visual badge component supporting all 8 snapshot coverage states |
| **Settings Section** | `frontend/src/components/SynchronizationSettingsSection.jsx` | Complete synchronization settings and live controls container |
| **Settings Page** | `frontend/src/pages/SettingsPage.jsx` | Workspace Settings page enhanced with top-level navigation tabs and sectional routing |

---

## 3. API Contracts & Data Flow

The frontend consumes four primary backend endpoints under `/api/sync`:

```mermaid
sequenceDiagram
    autonumber
    participant UI as SynchronizationSettingsSection
    participant Hook as useSyncSettings Hook
    participant API as syncApi Client
    participant Back as Spring Boot Backend

    Note over UI,Back: 1. Initial Page Mount & Telemetry Hydration
    UI->>Hook: Mount useSyncSettings()
    Hook->>API: getSyncSettings(), getSyncStatus(), getSnapshotStatus()
    API->>Back: GET /api/sync/settings<br/>GET /api/sync/status<br/>GET /api/sync/snapshot-status
    Back-->>API: Persisted Settings & Live State DTOs
    API-->>Hook: Return authoritative data
    Hook-->>UI: Render saved settings, live telemetry, coverage badges

    Note over UI,Back: 2. Form Editing & Dirty State Detection
    UI->>Hook: setGlobalEnabled(true), updateDailySnapshotPolicy(...)
    Hook->>Hook: Compare formSettings vs settings -> hasUnsavedChanges = true
    Hook-->>UI: Display unsaved changes indicator, enable Save button

    Note over UI,Back: 3. Persistence with Strict Validation
    UI->>Hook: saveSettings()
    Hook->>Hook: Validate HH:mm time format & intervals (30-1440m)
    Hook->>API: updateSyncSettings(payload)
    API->>Back: PUT /api/sync/settings
    Back-->>API: 200 OK (Updated SynchronizationSettings)
    API-->>Hook: Resolve updated settings
    Hook->>API: Refresh status & snapshots
    API->>Back: GET /api/sync/status, GET /api/sync/snapshot-status
    Back-->>API: 200 OK
    Hook-->>UI: Display success alert, clear dirty state

    Note over UI,Back: 4. Single-Flight Manual Synchronization
    UI->>Hook: triggerManualSync("LEETCODE")
    Hook->>API: triggerSync("LEETCODE", false)
    API->>Back: POST /api/sync {"platform":"LEETCODE","force":false}
    Back-->>API: SynchronizationResult (status, totalSolved, deltaSolved, message)
    Hook-->>UI: Display delta result or cooldown notice
    Hook->>Hook: Start Bounded Polling (every 2s, max 10x) until IDLE
```

---

## 4. State Management & Bounded Polling Strategy

### Bounded Polling Algorithm (`useSyncSettings.js`)

To guarantee real-time UI synchronization without saturating the server or generating unbounded HTTP requests, `useSyncSettings` implements a bounded polling machine:

```javascript
const startBoundedPolling = useCallback(() => {
  if (pollingTimerRef.current) {
    clearInterval(pollingTimerRef.current);
  }
  pollCountRef.current = 0;

  pollingTimerRef.current = setInterval(async () => {
    pollCountRef.current += 1;
    const latest = await refreshTelemetry();

    const isStillSyncing =
      latest?.overallStatus === 'SYNCING' ||
      latest?.activeLocks?.length > 0 ||
      latest?.queuedPlatforms?.length > 0;

    // Terminate immediately when idle, or at hard limit of 10 cycles (20 seconds)
    if (!isStillSyncing || pollCountRef.current >= 10) {
      if (pollingTimerRef.current) {
        clearInterval(pollingTimerRef.current);
        pollingTimerRef.current = null;
      }
    }
  }, 2000);
}, [refreshTelemetry]);
```

### Lifecycle Guarantees

1. **Unmount Protection**: `isMountedRef.current` guards all asynchronous dispatches. On unmount, in-flight `AbortController` signals are aborted and any active polling interval is destroyed.
2. **Tab Visibility Sync**: Window focus listeners (`window.addEventListener('focus', ...)`) refresh telemetry if the browser tab was backgrounded, ensuring fresh data when the user returns.
3. **Dirty Edit Isolation**: Telemetry polling only refreshes `syncStatus` and `snapshotStatus`. It never overwrites unpersisted `formSettings`, preventing user edits from being clobbered during live synchronization.

---

## 5. Daily Snapshot Coverage Status Mapping

The `SnapshotStatusBadge` component renders all **eight** status values defined in `PlatformSnapshotCoverageDto.java`:

| Backend Status | Badge Color & Theme | Lucide Icon | User-Facing Explanation |
|---|---|---|---|
| `CAPTURED` | Emerald (`bg-emerald-500/10 text-emerald-400 border-emerald-500/25`) | `CheckCircle2` | Today's historical snapshot has been captured and persisted in MySQL. |
| `PENDING` | Sky (`bg-sky-500/10 text-sky-400 border-sky-500/25`) | `Clock` | Today's snapshot is scheduled and awaiting collection at preferred time or interval. |
| `RETRY_WAITING` | Amber (`bg-amber-500/10 text-amber-400 border-amber-500/25`) | `AlertTriangle` | Transient failure. Currently awaiting scheduled exponential backoff retry. |
| `COOLDOWN` | Purple (`bg-purple-500/10 text-purple-400 border-purple-500/25`) | `ShieldAlert` | Upstream rate limit (HTTP 429) active. Automated sync deferred until cooldown expires. |
| `PERSISTENCE_PENDING` | Orange (`bg-orange-500/10 text-orange-400 border-orange-500/25`) | `HardDrive` | Snapshot recorded in durable offline recovery queue, awaiting MySQL commit. |
| `DISABLED` | Slate (`bg-slate-500/10 text-slate-400 border-slate-500/25`) | `MinusCircle` | Daily historical snapshot collection or platform scheduling is disabled in settings. |
| `NOT_CONFIGURED` | Zinc (`bg-zinc-500/10 text-zinc-400 border-zinc-500/25`) | `UserX` | Platform username or profile handle has not been configured in workspace settings. |
| `UNAVAILABLE` | Rose (`bg-rose-500/10 text-rose-400 border-rose-500/25`) | `XCircle` | Platform is unavailable due to an invalid handle, auth error, or exhausted retries. |

---

## 6. Manual Synchronization Controls & Safeguards

The manual synchronization buttons on each platform card and the global "Sync All Platforms" button adhere to strict backend safeguards:

1. **Anti-Spam & Debounce**: When a sync request is submitted, the button immediately transitions to a disabled spinning state, preventing rapid repeated clicks.
2. **Single-Flight Respect**: If another request is active, the backend coordinator returns status `DEFERRED` with message `"Single-flight lock active"`. The UI displays this information cleanly without claiming error or false success.
3. **Provider Cooldown Visibility**: If a platform is in rate-limit cooldown, the button displays `"Sync (Cooldown)"` and clicking it reports the remaining cooldown duration without spamming upstream services.
4. **Delta Feedback**: Upon successful manual synchronization, the UI displays both the latest total solved count and the exact delta (e.g. `LeetCode synchronized successfully. Total solved: 337 (+0).`).

---

## 7. Quality, Verification & Performance Metrics

### Frontend Linter (`oxlint`)
- Files evaluated: **78 files**
- Rules checked: **104 rules**
- Warnings: **0**
- Errors: **0**
- Execution duration: **140 ms**

### Production Build (`vite build`)
- Transformed modules: **2,810 modules**
- Output chunk: `dist/assets/SettingsPage-CMrUZ6Hk.js` (80.12 kB │ gzip: 15.82 kB)
- Total build duration: **1.85 seconds**

### Backend Regression Test Suite
- Total tests executed: **223 tests**
- Failures: **0**
- Errors: **0**
- Execution duration: **55.625 seconds**
- Test isolation: Verified with background executor task draining.

---

## 8. Operational Baseline & Safety Checklist

- [x] `globalEnabled = false` in `backend/data/sync-settings.json`.
- [x] `startupSyncEnabled = false` in `backend/data/sync-settings.json`.
- [x] `dailySnapshotPolicy.enabled = false` in `backend/data/sync-settings.json`.
- [x] MySQL database intact: 3 accounts, 9 snapshots, 182 activities, 95 sync logs, 0 pending recovery files.
- [x] Tomcat listening on `http://127.0.0.1:8080`.
- [x] Vite dev server listening on `http://127.0.0.1:5173`.
- [x] 100% responsive layout across Desktop (Dark/Light) and Mobile viewports.
