package com.projectx.backend.service;

import com.projectx.backend.dto.*;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.*;
import com.projectx.backend.persistence.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class HistoryServiceTest {

    @Autowired
    private HistoryService historyService;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    @Autowired
    private ActivityRecordRepository activityRepo;

    @Autowired
    private ContestHistoryRepository contestRepo;

    @Autowired
    private SyncLogRepository syncLogRepo;

    private PlatformAccount lcAccount;
    private PlatformAccount gfgAccount;
    private PlatformAccount ccAccount;

    @BeforeEach
    void setUp() {
        lcAccount = accountRepo.save(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("test_lc_user")
                .displayName("Test LC User")
                .active(true)
                .build());

        gfgAccount = accountRepo.save(PlatformAccount.builder()
                .platform("GEEKSFORGEEKS")
                .username("test_gfg_user")
                .displayName("Test GFG User")
                .active(true)
                .build());

        ccAccount = accountRepo.save(PlatformAccount.builder()
                .platform("CODECHEF")
                .username("test_cc_user")
                .displayName("Test CC User")
                .active(true)
                .build());

        // Snapshot Day 1: 2026-11-20 (All 3 platforms)
        snapshotRepo.save(DailySnapshot.builder()
                .account(lcAccount)
                .snapshotDate(LocalDate.of(2026, 11, 20))
                .totalSolved(300)
                .easySolved(200)
                .mediumSolved(90)
                .hardSolved(10)
                .contestRating(1350.0)
                .provenance("LIVE")
                .observedAt(Instant.parse("2026-11-20T10:00:00Z"))
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(gfgAccount)
                .snapshotDate(LocalDate.of(2026, 11, 20))
                .totalSolved(2)
                .easySolved(1)
                .basicSolved(1)
                .codingScore(2)
                .provenance("LIVE")
                .observedAt(Instant.parse("2026-11-20T10:00:00Z"))
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(ccAccount)
                .snapshotDate(LocalDate.of(2026, 11, 20))
                .totalSolved(1)
                .codingScore(1)
                .stars(null) // Unrated
                .division(null)
                .contestRating(null)
                .provenance("LIVE")
                .observedAt(Instant.parse("2026-11-20T10:00:00Z"))
                .build());

        // Snapshot Day 2: 2026-11-21 (Only LeetCode observed; GFG and CodeChef missing)
        snapshotRepo.save(DailySnapshot.builder()
                .account(lcAccount)
                .snapshotDate(LocalDate.of(2026, 11, 21))
                .totalSolved(305)
                .provenance("LIVE")
                .observedAt(Instant.parse("2026-11-21T10:00:00Z"))
                .build());

        // Snapshot Day 3: 2026-11-22 (All 3 platforms)
        snapshotRepo.save(DailySnapshot.builder()
                .account(lcAccount)
                .snapshotDate(LocalDate.of(2026, 11, 22))
                .totalSolved(310)
                .provenance("LIVE")
                .observedAt(Instant.parse("2026-11-22T10:00:00Z"))
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(gfgAccount)
                .snapshotDate(LocalDate.of(2026, 11, 22))
                .totalSolved(3)
                .provenance("LIVE")
                .observedAt(Instant.parse("2026-11-22T10:00:00Z"))
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(ccAccount)
                .snapshotDate(LocalDate.of(2026, 11, 22))
                .totalSolved(1)
                .stars(null)
                .provenance("LIVE")
                .observedAt(Instant.parse("2026-11-22T10:00:00Z"))
                .build());

        // Activity records
        activityRepo.save(ActivityRecord.builder()
                .account(lcAccount)
                .activityDate(LocalDate.of(2026, 11, 20))
                .activityCount(5)
                .activityType("SUBMISSIONS")
                .source("LEETCODE_CALENDAR")
                .observedAt(Instant.now())
                .build());

        // Overlapping date for GFG (Same date 2026-11-20 to test unified active day union)
        activityRepo.save(ActivityRecord.builder()
                .account(gfgAccount)
                .activityDate(LocalDate.of(2026, 11, 20))
                .activityCount(2)
                .activityType("SUBMISSIONS")
                .source("GFG_CALENDAR")
                .observedAt(Instant.now())
                .build());

        // Distinct date for CodeChef (2026-11-21)
        activityRepo.save(ActivityRecord.builder()
                .account(ccAccount)
                .activityDate(LocalDate.of(2026, 11, 21))
                .activityCount(1)
                .activityType("SUBMISSIONS")
                .source("CODECHEF_CALENDAR")
                .observedAt(Instant.now())
                .build());

        // Sync logs
        syncLogRepo.save(SyncLog.builder()
                .account(lcAccount)
                .platform("LEETCODE")
                .syncStatus("SUCCESS")
                .eventType("LIVE_SYNC")
                .providerUsed("LEETCODE_GRAPHQL")
                .startedAt(Instant.parse("2026-11-20T10:00:00Z"))
                .completedAt(Instant.parse("2026-11-20T10:00:02Z"))
                .durationMs(2000L)
                .message("Sync successful")
                .build());

        syncLogRepo.save(SyncLog.builder()
                .account(gfgAccount)
                .platform("GEEKSFORGEEKS")
                .syncStatus("FAILED")
                .eventType("LIVE_SYNC")
                .providerUsed("GFG_API")
                .startedAt(Instant.parse("2026-11-21T10:00:00Z"))
                .completedAt(Instant.parse("2026-11-21T10:00:06Z"))
                .durationMs(6000L)
                .errorMessage("HTTP connect timed out with token=secret123")
                .build());
    }

    @Test
    @DisplayName("Snapshots: Retrieve all snapshots with deterministic chronological ordering")
    void testGetSnapshotsAll() {
        HistoryPageResponse<HistoricalSnapshotResponse> page = historyService.getSnapshots(
                null, null, null, null, 0, 20);

        assertNotNull(page);
        assertEquals(7, page.getTotalElements());
        assertEquals(7, page.getContent().size());

        // Verify chronological ordering
        for (int i = 0; i < page.getContent().size() - 1; i++) {
            LocalDate d1 = page.getContent().get(i).getSnapshotDate();
            LocalDate d2 = page.getContent().get(i + 1).getSnapshotDate();
            assertTrue(d1.isBefore(d2) || d1.isEqual(d2));
        }
    }

    @Test
    @DisplayName("Snapshots: Platform filter should isolate LeetCode observations")
    void testGetSnapshotsPlatformFilter() {
        HistoryPageResponse<HistoricalSnapshotResponse> page = historyService.getSnapshots(
                "LEETCODE", null, null, null, 0, 20);

        assertNotNull(page);
        assertEquals(3, page.getTotalElements());
        assertTrue(page.getContent().stream().allMatch(s -> "LEETCODE".equals(s.getPlatform())));
        assertTrue(page.getContent().stream().allMatch(s -> "test_lc_user".equals(s.getUsername())));
    }

    @Test
    @DisplayName("Snapshots: Date-range filter should restrict snapshots within range")
    void testGetSnapshotsDateRange() {
        HistoryPageResponse<HistoricalSnapshotResponse> page = historyService.getSnapshots(
                null, null, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 20), 0, 20);

        assertNotNull(page);
        assertEquals(3, page.getTotalElements());
        assertTrue(page.getContent().stream().allMatch(s -> s.getSnapshotDate().equals(LocalDate.of(2026, 11, 20))));
    }

    @Test
    @DisplayName("Snapshots: CodeChef unrated metrics must preserve null without defaulting to zero")
    void testGetSnapshotsPreservesNullableMetrics() {
        HistoryPageResponse<HistoricalSnapshotResponse> page = historyService.getSnapshots(
                "CODECHEF", ccAccount.getId(), null, null, 0, 20);

        assertEquals(2, page.getTotalElements());
        HistoricalSnapshotResponse snap = page.getContent().get(0);
        assertEquals(1, snap.getTotalSolved());
        assertEquals(1, snap.getCodingScore());
        assertNull(snap.getStars(), "CodeChef unrated stars must be null");
        assertNull(snap.getDivision(), "CodeChef unrated division must be null");
        assertNull(snap.getContestRating(), "CodeChef unrated contest rating must be null");
    }

    @Test
    @DisplayName("Snapshots: Validation rejects invalid platform identifier")
    void testGetSnapshotsInvalidPlatform() {
        assertThrows(ValidationException.class, () ->
                historyService.getSnapshots("INVALID_PLATFORM", null, null, null, 0, 20));
    }

    @Test
    @DisplayName("Snapshots: Validation rejects mismatched account and platform")
    void testGetSnapshotsAccountPlatformMismatch() {
        assertThrows(ValidationException.class, () ->
                historyService.getSnapshots("CODECHEF", lcAccount.getId(), null, null, 0, 20));
    }

    @Test
    @DisplayName("Snapshots: Validation rejects from date after to date")
    void testGetSnapshotsInvalidDateRange() {
        assertThrows(ValidationException.class, () ->
                historyService.getSnapshots(null, null, LocalDate.of(2026, 11, 25), LocalDate.of(2026, 11, 20), 0, 20));
    }

    @Test
    @DisplayName("Progress: Single platform progress trajectory calculation")
    void testGetProgressSinglePlatform() {
        HistoricalProgressResponse resp = historyService.getProgress("LEETCODE", null, null);

        assertNotNull(resp);
        assertEquals("LEETCODE", resp.getPlatformFilter());
        assertEquals(3, resp.getAvailableObservations());
        assertEquals(LocalDate.of(2026, 11, 20), resp.getCoverageStartDate());
        assertEquals(LocalDate.of(2026, 11, 22), resp.getCoverageEndDate());
        assertEquals(300, resp.getFirstObservedSolved());
        assertEquals(310, resp.getLatestObservedSolved());
        assertEquals(10, resp.getNetSolvedChange());
    }

    @Test
    @DisplayName("Progress: All-platform progress with complete and incomplete observations")
    void testGetProgressAllPlatforms() {
        HistoricalProgressResponse resp = historyService.getProgress(null, null, null);

        assertNotNull(resp);
        assertEquals("ALL", resp.getPlatformFilter());
        assertEquals(3, resp.getAvailableObservations());

        List<HistoricalProgressResponse.ProgressPoint> points = resp.getObservationPoints();
        assertEquals(3, points.size());

        // Day 1 (2026-11-20): Complete (300 + 2 + 1 = 303)
        HistoricalProgressResponse.ProgressPoint p1 = points.get(0);
        assertTrue(p1.isCoverageComplete());
        assertEquals(303, p1.getCombinedSolved());
        assertNull(p1.getNote());

        // Day 2 (2026-11-21): Incomplete (Only LeetCode observed; missing GFG and CodeChef)
        HistoricalProgressResponse.ProgressPoint p2 = points.get(1);
        assertFalse(p2.isCoverageComplete());
        assertNull(p2.getCombinedSolved(), "Must not fabricate combined count or convert missing platforms to zero");
        assertNotNull(p2.getNote());
        assertTrue(p2.getNote().contains("missing data for active platform(s)"));

        // Day 3 (2026-11-22): Complete (310 + 3 + 1 = 314)
        HistoricalProgressResponse.ProgressPoint p3 = points.get(2);
        assertTrue(p3.isCoverageComplete());
        assertEquals(314, p3.getCombinedSolved());

        assertEquals(303, resp.getFirstObservedSolved());
        assertEquals(314, resp.getLatestObservedSolved());
        assertEquals(11, resp.getNetSolvedChange());
    }

    @Test
    @DisplayName("Activity: Calculate unified active days as mathematical set union")
    void testGetActivityUnifiedActiveDays() {
        // Date 2026-11-20 has activity for both LC and GFG; 2026-11-21 has activity for CodeChef.
        // Union of distinct dates: {2026-11-20, 2026-11-21} = exactly 2 unified active days.
        HistoryPageResponse<HistoricalActivityResponse> page = historyService.getActivity(
                null, null, "SUBMISSIONS", null, null, 0, 50);

        assertNotNull(page);
        assertEquals(3, page.getTotalElements());
        assertEquals(2L, page.getUnifiedActiveDays(), "Unified active days must be 2 (distinct union), not 3");
        assertNotNull(page.getMetricSemanticsNote());
    }

    @Test
    @DisplayName("Contests: Return clean empty result when no detailed contest records exist")
    void testGetContestsEmptyCollection() {
        HistoryPageResponse<HistoricalContestResponse> page = historyService.getContests(
                null, null, null, null, 0, 20);

        assertNotNull(page);
        assertEquals(0, page.getTotalElements());
        assertTrue(page.getContent().isEmpty());
    }

    @Test
    @DisplayName("SyncLogs: Filter logs by platform and verify error message sanitization")
    void testGetSyncLogsSanitization() {
        HistoryPageResponse<SyncHistoryResponse> page = historyService.getSyncLogs(
                "GEEKSFORGEEKS", null, null, null, null, 0, 20);

        assertNotNull(page);
        assertEquals(1, page.getTotalElements());
        SyncHistoryResponse log = page.getContent().get(0);
        assertEquals("FAILED", log.getSyncStatus());
        assertNotNull(log.getErrorMessage());
        assertFalse(log.getErrorMessage().contains("secret123"), "Passwords and tokens must be masked");
        assertTrue(log.getErrorMessage().contains("token=***"));
    }

    @Test
    @DisplayName("Read-only verification: Historical API calls must not mutate domain tables")
    void testReadOnlyNoSideEffects() {
        long snapsBefore = snapshotRepo.count();
        long actsBefore = activityRepo.count();
        long logsBefore = syncLogRepo.count();

        historyService.getSnapshots(null, null, null, null, 0, 20);
        historyService.getProgress(null, null, null);
        historyService.getActivity(null, null, null, null, null, 0, 50);
        historyService.getContests(null, null, null, null, 0, 20);
        historyService.getSyncLogs(null, null, null, null, null, 0, 20);

        assertEquals(snapsBefore, snapshotRepo.count());
        assertEquals(actsBefore, activityRepo.count());
        assertEquals(logsBefore, syncLogRepo.count());
    }

    @Test
    @DisplayName("Active account isolation: Inactive accounts excluded from generic queries")
    void testActiveAccountIsolation() {
        PlatformAccount inactiveAccount = accountRepo.save(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("inactive_old_user")
                .active(false)
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(inactiveAccount)
                .snapshotDate(LocalDate.of(2026, 1, 1))
                .totalSolved(50)
                .observedAt(Instant.now())
                .build());

        activityRepo.save(ActivityRecord.builder()
                .account(inactiveAccount)
                .activityDate(LocalDate.of(2026, 1, 1))
                .activityCount(1)
                .activityType("SUBMISSIONS")
                .observedAt(Instant.now())
                .build());

        // Generic query without accountId must NOT include inactive account
        HistoryPageResponse<HistoricalSnapshotResponse> genericSnaps = historyService.getSnapshots(
                "LEETCODE", null, null, null, 0, 20);
        assertTrue(genericSnaps.getContent().stream().noneMatch(s -> "inactive_old_user".equals(s.getUsername())));

        HistoryPageResponse<HistoricalActivityResponse> genericActs = historyService.getActivity(
                "LEETCODE", null, null, null, null, 0, 20);
        assertTrue(genericActs.getContent().stream().noneMatch(a -> "inactive_old_user".equals(a.getUsername())));

        // Explicit query WITH accountId includes it
        HistoryPageResponse<HistoricalSnapshotResponse> specificSnaps = historyService.getSnapshots(
                "LEETCODE", inactiveAccount.getId(), null, null, 0, 20);
        assertEquals(1, specificSnaps.getTotalElements());
        assertEquals("inactive_old_user", specificSnaps.getContent().get(0).getUsername());
    }
}
