package com.projectx.backend.service;

import com.projectx.backend.dto.*;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.persistence.entity.ActivityRecord;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.ActivityRecordRepository;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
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
class AnalyticsServiceTest {

    @Autowired
    private AdvancedAnalyticsService summaryService;

    @Autowired
    private CodingVelocityService velocityService;

    @Autowired
    private ProductivityAnalyticsService productivityService;

    @Autowired
    private DifficultyAnalyticsService difficultyService;

    @Autowired
    private PlatformComparisonService comparisonService;

    @Autowired
    private AnalyticsInsightService insightService;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    @Autowired
    private ActivityRecordRepository activityRepo;

    private PlatformAccount leetcodeAcc;
    private PlatformAccount gfgAcc;
    private PlatformAccount codechefAcc;
    private PlatformAccount inactiveAcc;

    @BeforeEach
    void setUp() {
        leetcodeAcc = accountRepo.save(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("test_lc_analyst")
                .active(true)
                .build());

        gfgAcc = accountRepo.save(PlatformAccount.builder()
                .platform("GEEKSFORGEEKS")
                .username("test_gfg_analyst")
                .active(true)
                .build());

        codechefAcc = accountRepo.save(PlatformAccount.builder()
                .platform("CODECHEF")
                .username("test_cc_analyst")
                .active(true)
                .build());

        inactiveAcc = accountRepo.save(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("old_inactive_user")
                .active(false)
                .build());

        // Inactive account snapshot (must be isolated and ignored)
        snapshotRepo.save(DailySnapshot.builder()
                .account(inactiveAcc)
                .snapshotDate(LocalDate.parse("2026-11-20"))
                .totalSolved(999)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.now())
                .build());
    }

    private void seedConsecutiveSnapshots() {
        LocalDate d1 = LocalDate.parse("2026-11-20");
        LocalDate d2 = LocalDate.parse("2026-11-28"); // 8 days elapsed

        // Date 1 snapshots
        snapshotRepo.save(DailySnapshot.builder()
                .account(leetcodeAcc)
                .snapshotDate(d1)
                .totalSolved(300)
                .easySolved(200).mediumSolved(90).hardSolved(10)
                .contestRating(1350.0)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.parse("2026-11-20T10:00:00Z"))
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(gfgAcc)
                .snapshotDate(d1)
                .totalSolved(2)
                .basicSolved(1).easySolved(1)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.parse("2026-11-20T10:00:00Z"))
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(codechefAcc)
                .snapshotDate(d1)
                .totalSolved(1)
                .contestRating(null) // Unrated
                .stars(null)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.parse("2026-11-20T10:00:00Z"))
                .build());

        // Date 2 snapshots (progression)
        snapshotRepo.save(DailySnapshot.builder()
                .account(leetcodeAcc)
                .snapshotDate(d2)
                .totalSolved(337)
                .easySolved(222).mediumSolved(106).hardSolved(9)
                .contestRating(1368.9)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.parse("2026-11-28T10:00:00Z"))
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(gfgAcc)
                .snapshotDate(d2)
                .totalSolved(3)
                .basicSolved(2).easySolved(1)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.parse("2026-11-28T10:00:00Z"))
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(codechefAcc)
                .snapshotDate(d2)
                .totalSolved(1)
                .contestRating(null)
                .stars(null)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.parse("2026-11-28T10:00:00Z"))
                .build());
    }

    private void seedActivityRecords() {
        // LeetCode: Nov 24, Nov 25, Nov 26, Nov 27, Nov 28 (5 consecutive days)
        LocalDate base = LocalDate.parse("2026-11-24");
        for (int i = 0; i < 5; i++) {
            activityRepo.save(ActivityRecord.builder()
                    .account(leetcodeAcc)
                    .activityDate(base.plusDays(i))
                    .activityCount(3)
                    .activityType("SUBMISSION")
                    .provenance(DataProvenance.LIVE.name())
                    .observedAt(Instant.now())
                    .build());
        }

        // GFG: Nov 24 (overlapping), Nov 25 (overlapping)
        activityRepo.save(ActivityRecord.builder()
                .account(gfgAcc)
                .activityDate(LocalDate.parse("2026-11-24"))
                .activityCount(1)
                .activityType("SUBMISSION")
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.now())
                .build());

        activityRepo.save(ActivityRecord.builder()
                .account(gfgAcc)
                .activityDate(LocalDate.parse("2026-11-25"))
                .activityCount(1)
                .activityType("SUBMISSION")
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.now())
                .build());

        // CodeChef: March 3, 2026 (isolated day)
        activityRepo.save(ActivityRecord.builder()
                .account(codechefAcc)
                .activityDate(LocalDate.parse("2026-03-03"))
                .activityCount(1)
                .activityType("SUBMISSION")
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.now())
                .build());
    }

    @Test
    @DisplayName("Coding velocity should calculate net change, daily average, and weekly progress over elapsed days")
    void testCodingVelocityCalculation() {
        seedConsecutiveSnapshots();

        CodingVelocityResponse res = velocityService.calculateVelocity(null, null, null);
        assertEquals("AVAILABLE", res.getAvailability());
        assertEquals(2, res.getObservationPointsCount());
        // Date 1 combined: 300 + 2 + 1 = 303; Date 2 combined: 337 + 3 + 1 = 341
        assertEquals(38, res.getNetSolvedChange());
        assertEquals(8, res.getElapsedDays());
        assertNotNull(res.getAverageProgressPerElapsedDay());
        assertEquals(4.75, res.getAverageProgressPerElapsedDay(), 0.01);

        // Weekly progress interval (span is 8 days >= 7)
        assertNotNull(res.getWeeklyProgress());
        assertEquals("AVAILABLE", res.getWeeklyProgress().getStatus());

        // Monthly progress interval (span is 8 days < 30) -> INSUFFICIENT_DATA
        assertNotNull(res.getMonthlyProgress());
        assertEquals("INSUFFICIENT_DATA", res.getMonthlyProgress().getStatus());

        // Most recent interval
        assertNotNull(res.getMostRecentInterval());
        assertEquals(38, res.getMostRecentInterval().getIntervalNetChange());
        assertEquals(8, res.getMostRecentInterval().getElapsedDays());
    }

    @Test
    @DisplayName("Coding velocity should gracefully handle negative count corrections from providers")
    void testCodingVelocityPreservesNegativeCorrections() {
        LocalDate d1 = LocalDate.parse("2026-11-20");
        LocalDate d2 = LocalDate.parse("2026-11-22");

        snapshotRepo.save(DailySnapshot.builder()
                .account(leetcodeAcc)
                .snapshotDate(d1)
                .totalSolved(100)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.now())
                .build());

        // Provider retracted 5 invalid problem submissions
        snapshotRepo.save(DailySnapshot.builder()
                .account(leetcodeAcc)
                .snapshotDate(d2)
                .totalSolved(95)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.now())
                .build());

        CodingVelocityResponse res = velocityService.calculateVelocity("LEETCODE", null, null);
        assertEquals("AVAILABLE", res.getAvailability());
        assertEquals(-5, res.getNetSolvedChange());
        assertEquals(-2.5, res.getAverageProgressPerElapsedDay(), 0.01);
        assertTrue(res.isPreservesProviderCorrections());
    }

    @Test
    @DisplayName("Coding velocity should return INSUFFICIENT_DATA when fewer than two observation dates exist")
    void testCodingVelocityInsufficientData() {
        snapshotRepo.save(DailySnapshot.builder()
                .account(leetcodeAcc)
                .snapshotDate(LocalDate.parse("2026-11-28"))
                .totalSolved(337)
                .provenance(DataProvenance.LIVE.name())
                .observedAt(Instant.now())
                .build());

        CodingVelocityResponse res = velocityService.calculateVelocity("LEETCODE", null, null);
        assertEquals("INSUFFICIENT_DATA", res.getAvailability());
        assertNull(res.getNetSolvedChange());
    }

    @Test
    @DisplayName("Productivity analytics should calculate distinct date unions, streaks, and weekday distribution")
    void testProductivityAnalytics() {
        seedActivityRecords();

        ProductivityAnalyticsResponse res = productivityService.calculateProductivity(null, null, null);
        // LeetCode 5 days (Nov 24-28) + GFG overlapping + CodeChef 1 day (Mar 3) = 6 distinct active days
        assertEquals(6, res.getDistinctRecordedActiveDays());

        // Longest streak: Nov 24, 25, 26, 27, 28 = 5 days
        assertEquals(5, res.getLongestRecordedStreakDays());

        // Weekday distribution must not be empty
        assertNotNull(res.getWeekdayDistribution());
        assertEquals(7, res.getWeekdayDistribution().size());
        assertTrue(res.getWeekdayDistribution().values().stream().mapToLong(Long::longValue).sum() >= 6);

        // Platform activity distribution
        assertNotNull(res.getPlatformActivityDistribution());
        assertEquals(5L, res.getPlatformActivityDistribution().get("LEETCODE"));
        assertEquals(2L, res.getPlatformActivityDistribution().get("GEEKSFORGEEKS"));
        assertEquals(1L, res.getPlatformActivityDistribution().get("CODECHEF"));

        // Recent activity events must be ordered newest first
        assertNotNull(res.getRecentActivityEvents());
        assertFalse(res.getRecentActivityEvents().isEmpty());
        assertEquals(LocalDate.parse("2026-11-28"), res.getRecentActivityEvents().get(0).getDate(),
                "Most recent activity event must be chronologically latest (Nov 28, not Dec 2025)");
    }

    @Test
    @DisplayName("Difficulty analytics should preserve platform-specific tiers and calculate progression without conflation")
    void testDifficultyAnalyticsProgression() {
        seedConsecutiveSnapshots();

        DifficultyAnalyticsResponse res = difficultyService.calculateDifficulty(null, null, null);
        assertNotNull(res.getLatestBreakdownByPlatform());
        assertTrue(res.getLatestBreakdownByPlatform().containsKey("LEETCODE"));
        assertTrue(res.getLatestBreakdownByPlatform().containsKey("GEEKSFORGEEKS"));

        var lcTiers = res.getLatestBreakdownByPlatform().get("LEETCODE");
        assertEquals(222, lcTiers.get("EASY"));
        assertEquals(106, lcTiers.get("MEDIUM"));
        assertEquals(9, lcTiers.get("HARD"));

        var gfgTiers = res.getLatestBreakdownByPlatform().get("GEEKSFORGEEKS");
        assertEquals(2, gfgTiers.get("BASIC"));
        assertEquals(1, gfgTiers.get("EASY"));

        // Verify percentages
        assertNotNull(res.getDifficultyPercentagesByPlatform());
        var lcPcts = res.getDifficultyPercentagesByPlatform().get("LEETCODE");
        assertEquals(65.88, lcPcts.get("EASY"), 0.05);

        // Verify progression
        assertNotNull(res.getDifficultyProgression());
        assertFalse(res.getDifficultyProgression().isEmpty());
    }

    @Test
    @DisplayName("Platform comparison should sum solved problems, isolate rating systems, and preserve CodeChef unrated nulls")
    void testPlatformComparison() {
        seedConsecutiveSnapshots();
        seedActivityRecords();

        PlatformComparisonResponse res = comparisonService.comparePlatforms(null, null);
        // Combined solved: 337 + 3 + 1 = 341
        assertEquals(341, res.getCombinedSolved());
        assertEquals(6, res.getTotalUnifiedActiveDays());
        assertEquals(3, res.getPlatforms().size());

        for (var p : res.getPlatforms()) {
            if ("LEETCODE".equals(p.getPlatform())) {
                assertEquals(337, p.getLatestObservedSolved());
                assertEquals(98.83, p.getSolvedContributionPercentage(), 0.05);
                assertNotNull(p.getContestRating());
                assertEquals(1368.9, p.getContestRating(), 0.1);
            } else if ("CODECHEF".equals(p.getPlatform())) {
                assertEquals(1, p.getLatestObservedSolved());
                assertNull(p.getContestRating(), "CodeChef unrated profile rating must be null");
                assertNull(p.getStars(), "CodeChef unrated profile stars must be null");
                assertTrue(p.getRatingSystem().contains("Unrated"));
            }
        }
    }

    @Test
    @DisplayName("Rule-based insights should generate concentration, difficulty, and milestone proximity deterministically")
    void testRuleBasedInsights() {
        seedConsecutiveSnapshots();
        seedActivityRecords();

        AnalyticsInsightResponse res = insightService.generateInsights(null, null, null);
        assertNotNull(res.getInsights());
        assertFalse(res.getInsights().isEmpty());

        List<String> categories = res.getInsights().stream()
                .map(AnalyticsInsightResponse.AnalyticsInsight::getCategory)
                .toList();

        // High concentration should be triggered (>80% LeetCode)
        assertTrue(categories.contains("PLATFORM_CONCENTRATION"));

        // Easy foundation should be triggered (>60% Easy)
        assertTrue(categories.contains("DIFFICULTY_DISTRIBUTION"));

        // Milestone proximity should be triggered (341 solved is 9 away from 350)
        assertTrue(categories.contains("MILESTONE_PROXIMITY"));

        // Progress trajectory should be present and describe stable baseline
        assertTrue(categories.contains("PROGRESS_TRAJECTORY"));
    }

    @Test
    @DisplayName("Advanced analytics summary should return comprehensive metrics and data completeness flags")
    void testAdvancedAnalyticsSummary() {
        seedConsecutiveSnapshots();
        seedActivityRecords();

        AnalyticsSummaryResponse res = summaryService.getSummary(null, null, null);
        assertEquals(341, res.getLatestRecordedSolved());
        assertEquals(303, res.getFirstObservedSolved());
        assertEquals(38, res.getNetSolvedChange());
        assertEquals(2, res.getObservationDatesCount());
        assertEquals("COMPLETE", res.getDataCompleteness());
        assertEquals("AVAILABLE", res.getAnalyticsAvailability());
        assertEquals(6, res.getRecordedActiveDays());
        assertNotNull(res.getSnapshotCoverageStart());
        assertNotNull(res.getSnapshotCoverageEnd());
        assertNotNull(res.getActivityCoverageStart());
        assertNotNull(res.getActivityCoverageEnd());
        assertEquals(LocalDate.parse("2026-11-20"), res.getSnapshotCoverageStart());
        assertEquals(LocalDate.parse("2026-11-28"), res.getSnapshotCoverageEnd());
        assertNotNull(res.getDataQualityNotes());
        assertFalse(res.getDataQualityNotes().isEmpty());
    }

    @Test
    @DisplayName("ValidationException should be thrown when 'from' date is after 'to' date")
    void testInvalidDateRangeValidation() {
        LocalDate from = LocalDate.parse("2026-12-01");
        LocalDate to = LocalDate.parse("2026-11-01");

        assertThrows(ValidationException.class, () -> summaryService.getSummary(null, from, to));
        assertThrows(ValidationException.class, () -> velocityService.calculateVelocity(null, from, to));
        assertThrows(ValidationException.class, () -> productivityService.calculateProductivity(null, from, to));
        assertThrows(ValidationException.class, () -> difficultyService.calculateDifficulty(null, from, to));
        assertThrows(ValidationException.class, () -> comparisonService.comparePlatforms(from, to));
        assertThrows(ValidationException.class, () -> insightService.generateInsights(null, from, to));
    }

    @Test
    @DisplayName("Analytics queries should be strictly read-only and cause zero database mutations")
    void testReadOnlyAnalyticsBehavior() {
        seedConsecutiveSnapshots();
        seedActivityRecords();

        long snapCountBefore = snapshotRepo.count();
        long actCountBefore = activityRepo.count();
        long accCountBefore = accountRepo.count();

        summaryService.getSummary(null, null, null);
        velocityService.calculateVelocity(null, null, null);
        productivityService.calculateProductivity(null, null, null);
        difficultyService.calculateDifficulty(null, null, null);
        comparisonService.comparePlatforms(null, null);
        insightService.generateInsights(null, null, null);

        assertEquals(snapCountBefore, snapshotRepo.count());
        assertEquals(actCountBefore, activityRepo.count());
        assertEquals(accCountBefore, accountRepo.count());
    }
}
