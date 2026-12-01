# Project X — Advanced Analytics Architecture & Specification

**Phase:** Phase 9 (Advanced Developer Coding Analytics & Trajectory Forecasting)  
**Version:** 1.0.0  
**Last Updated:** November 28, 2026  
**Status:** **Production-Ready & Fully Verified**

---

## 1. Overview and Core Philosophy

Project X Advanced Analytics delivers multi-platform developer intelligence across connected coding platforms (LeetCode, GeeksforGeeks, CodeChef). The core architecture is founded upon five non-negotiable principles:

1. **Ground-Truth Persistence:** All historical analyses, trends, and progress metrics are derived directly from immutable MySQL daily snapshots (`daily_snapshots`) and timestamped submission activity logs (`activity_records`).
2. **Zero Synthetic Interpolation:** Missing calendar days between historical sync dates are never synthesized or fabricated with linear smoothing. Unobserved periods remain unobserved.
3. **Strict Separation of Empirical vs. Planned Models:** Historical linear velocity extrapolation is strictly guarded and differentiated from hypothetical user-driven goal planning pace models.
4. **Platform Semantic Integrity:** Native terminology and grading criteria are preserved across platforms. GeeksforGeeks "Basic" problems are never conflated with "Easy" tiers, and unrated practice on CodeChef is never given an arbitrary contest rating.
5. **Strict Read-Only Invariance:** All analytics (`/api/analytics/*`) and historical (`/api/history/*`) GET endpoints are 100% read-only. Analytical queries never trigger live upstream synchronization, network connections, or database mutations.

---

## 2. System Architecture & Component Hierarchy

```mermaid
flowchart TD
    subgraph Frontend["React 19 + Tailwind CSS v4 Client"]
        Dashboard["DashboardPage (Overview)"]
        Analytics["AnalyticsPage (Deep Insights)"]
        Goals["GoalsPage (Goal Vault & Projections)"]
        OverviewCard["OverviewMilestoneCard"]
        GoalPlanner["GoalPlanner & ProjectionCard"]
        MilestoneTimeline["MilestoneTimeline"]
    end

    subgraph REST_Controllers["Spring Boot REST API"]
        AC["AnalyticsController (/api/analytics)"]
        HC["HistoryController (/api/history)"]
    end

    subgraph Service_Layer["Analytical Services"]
        AAS["AdvancedAnalyticsService"]
        CVS["CodingVelocityService"]
        PAS["ProductivityAnalyticsService"]
        DAS["DifficultyAnalyticsService"]
        PCS["PlatformComparisonService"]
        AIS["AnalyticsInsightService"]
        GPS["GoalProjectionService"]
        MS["MilestoneService"]
    end

    subgraph Persistence_Layer["MySQL 8.0 Persistence"]
        DSR[("daily_snapshots")]
        ARR[("activity_records")]
        PAR[("platform_accounts")]
        SLR[("sync_logs")]
    end

    Dashboard --> OverviewCard
    Analytics --> AC
    Goals --> GoalPlanner
    Goals --> MilestoneTimeline
    OverviewCard --> AC
    GoalPlanner --> AC
    MilestoneTimeline --> AC

    AC --> AAS
    AC --> CVS
    AC --> PAS
    AC --> DAS
    AC --> PCS
    AC --> AIS
    AC --> GPS
    AC --> MS

    AAS --> DSR
    AAS --> ARR
    CVS --> DSR
    PAS --> ARR
    PAS --> DSR
    DAS --> DSR
    PCS --> DSR
    AIS --> DSR
    AIS --> ARR
    GPS --> MS
    GPS --> CVS
    GPS --> DSR
    MS --> DSR
```

---

## 3. Mathematical Models & Analytical Formulations

### 3.1 Coding Velocity & Trajectory

Velocity quantifies problem-solving throughput across discrete observation intervals:

$$\Delta \text{Solved} = \text{Solved}(t_2) - \text{Solved}(t_1)$$

$$\text{Elapsed Days} = t_2 - t_1$$

$$\text{Average Velocity} = \frac{\Delta \text{Solved}}{\text{Elapsed Days}} \quad (\text{problems / elapsed day})$$

- **Rolling Intervals:** Calculates 7-day and 30-day velocity only when observation points span the required calendar windows.
- **Provider Corrections:** If a platform audit retroactively reduces a solved count, $\Delta \text{Solved}$ safely captures negative deltas without crashing, flagging `preservesProviderCorrections = true`.

### 3.2 Productivity & Activity Distributions

- **Distinct Active Days:** Evaluates the mathematical union of distinct calendar dates across all accounts:
  $$\text{ActiveDays}_{\text{unified}} = \left| \bigcup_{p \in \text{Platforms}} \text{Dates}(p) \right|$$
- **Weekday Distribution:** Aggregates distinct active days grouped by ISO day-of-week ($\text{MONDAY} \dots \text{SUNDAY}$).
- **Streaks:**
  - `currentStreak`: Count of consecutive active days ending on today or yesterday (IST timezone).
  - `longestStreak`: Maximum consecutive sequence of active days in recorded history.

### 3.3 Difficulty Classification & Contribution

- **LeetCode:** `EASY`, `MEDIUM`, `HARD`
- **GeeksforGeeks:** `SCHOOL`, `BASIC`, `EASY`, `MEDIUM`, `HARD` (Preserves Basic separately; does not merge into Easy).
- **CodeChef:** `PRACTICE`, `CONTEST`
- **Tiers Percentage Calculation:**
  $$\% \text{Tier}_i = \frac{\text{Solved}_{\text{Tier}_i}}{\text{Total Solved}_{\text{Platform}}} \times 100\%$$

### 3.4 Multi-Platform Comparative Metrics

- **Combined Solved Count:** Arithmetic sum of solved problems across active accounts:
  $$\text{Total Solved} = \sum_{a \in \text{ActiveAccounts}} \text{Solved}(a)$$
- **Contribution Share:**
  $$\text{Share}(a) = \frac{\text{Solved}(a)}{\text{Total Solved}} \times 100\%$$
- **Platform Rating Non-Equivalence:** Explicitly disclaims that ratings (LeetCode contest rating vs. CodeChef stars) reflect heterogeneous scoring systems and cannot be cross-ranked.

### 3.5 Rule-Based Performance Insights

Deterministic, rule-based algorithms generate qualitative insights without subjective ML hallucination:
- **Platform Concentration:** Triggers when a single platform represents $\ge 80\%$ of total solved problems.
- **Foundation Ratio:** Evaluates ratio of Easy to Medium/Hard; recommends expansion when Easy $> 60\%$.
- **Milestone Proximity:** Detects when solved count is within 15 problems of the next threshold.
- **Coverage Qualification:** Assesses whether observation dates span sufficient time for long-term regression.

### 3.6 Goal Projections & Safeguards

- **Planned Pace Model:**
  $$\text{Remaining} = \max(0, \text{Target} - \text{Current Solved})$$
  $$\text{Projected Days} = \left\lceil \frac{\text{Remaining}}{\text{Daily Pace}} \right\rceil$$
  $$\text{Completion Date} = \text{Today} + \text{Projected Days}$$
- **Deadline Pacing Model:**
  $$\text{Required Pace} = \frac{\text{Remaining}}{\text{Deadline} - \text{Today}}$$
- **Scientific Qualification Safeguard:**
  Empirical velocity extrapolation requires:
  1. Minimum observation span: $\ge 14\text{ calendar days}$
  2. Minimum observation points: $\ge 8\text{ snapshot dates}$
  If criteria are unmet, the system returns `status: "INSUFFICIENT_DATA"` with explanatory notes, safeguarding users from premature extrapolations.

### 3.7 Dynamic Milestones

Pre-configured threshold ladders:
- **Combined:** `[50, 100, 250, 350, 500, 750, 1000, 1500, 2000, 5000]`
- **LeetCode:** `[50, 100, 200, 300, 350, 500, 750, 1000]`
- **GeeksforGeeks:** `[5, 10, 25, 50, 100, 250, 500]`
- **CodeChef:** `[5, 10, 25, 50, 100, 250, 500]`
- **Pre-tracking Semantics:** Milestones achieved prior to platform registration are labeled *"Achieved prior to tracking"* without fabricated timestamps.

---

## 4. Complete REST API Specifications

All endpoints are mapped under `/api/analytics` and `/api/history`.

### 4.1 Analytics Endpoints

| Endpoint | Method | Key Parameters | Description |
| :--- | :---: | :--- | :--- |
| `/api/analytics/summary` | `GET` | `platform`, `from`, `to` | High-level solved counts, coverage dates, data completeness. |
| `/api/analytics/velocity` | `GET` | `platform`, `from`, `to` | Progress trajectory, elapsed days, rolling intervals. |
| `/api/analytics/productivity` | `GET` | `platform`, `from`, `to` | Weekday distributions, distinct active days, streaks. |
| `/api/analytics/difficulty` | `GET` | `platform`, `from`, `to` | Native difficulty tiers, counts, and percentage shares. |
| `/api/analytics/platform-comparison` | `GET` | `from`, `to` | Side-by-side platform metrics and contribution percentages. |
| `/api/analytics/insights` | `GET` | `platform`, `from`, `to` | Rule-based performance insights and constructive recommendations. |
| `/api/analytics/goal-projection` | `GET` | `platform`, `targetSolved`, `dailyPace`, `targetDate` | Planned pace projections, deadline pacing, empirical safeguard. |
| `/api/analytics/milestones` | `GET` | `platform` | Next milestone, threshold ladders, progress percentage. |

### 4.2 Historical Endpoints

| Endpoint | Method | Key Parameters | Description |
| :--- | :---: | :--- | :--- |
| `/api/history/snapshots` | `GET` | `platform`, `accountId`, `from`, `to`, `page`, `size` | Paginated chronological daily snapshots. |
| `/api/history/progress` | `GET` | `platform`, `from`, `to` | Timeline progression series for trajectory charting. |
| `/api/history/activity` | `GET` | `platform`, `accountId`, `activityType`, `from`, `to`, `page`, `size` | Paginated historical activity logs. |
| `/api/history/contests` | `GET` | `platform`, `accountId`, `from`, `to`, `page`, `size` | Paginated contest rating history records. |
| `/api/history/sync-logs` | `GET` | `platform`, `syncStatus`, `eventType`, `from`, `to`, `page`, `size` | Paginated synchronization audit log entries. |

---

## 5. Resilience & Read-Only Invariance Guarantees

1. **Decoupled Architecture:** Analytical services check `snapshotRepoProvider` and `activityRepoProvider` directly against MySQL before ever consulting legacy in-memory caches.
2. **Elimination of Incidental Syncs:** GET endpoints never call `refreshStats()` or trigger live web-scraping queries.
3. **Forensic Synchronization Log Classification:**
   - **Simulated Test Failures:** Sub-120ms executions generated during unit/integration tests with mocked clients.
   - **Genuine Network Timeouts:** Exactly 6,000ms–8,000ms connect timeouts when upstream community services are unreachable.
4. **Zero Mutation Invariance:** Verified by automated end-to-end integration tests that record table counts before and after all 13 REST queries; delta is guaranteed zero.

---

## 6. Current Limitations & Architectural Roadmap

1. **Empirical Velocity Activation:** Requires at least 14 days and 8 distinct snapshot points. Currently, 2 calendar dates (2026-11-27 and 2026-11-28) are tracked; empirical linear modeling correctly stays in `INSUFFICIENT_DATA` mode until data accumulates.
2. **Client-Side Goal Storage:** Custom goal planning is maintained in browser `localStorage` (`projectx-user-goals`). A dedicated MySQL-backed goal entity and Flyway migration script is scheduled for a future release.
3. **Contest History:** Contest history is currently 0 because CodeChef is Unrated and LeetCode contest rating is tracked without historical contest list.
