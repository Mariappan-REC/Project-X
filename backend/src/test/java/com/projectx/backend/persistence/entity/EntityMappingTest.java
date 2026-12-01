package com.projectx.backend.persistence.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class EntityMappingTest {

    @Test
    @DisplayName("PlatformAccount entity mappings and business key equality")
    void testPlatformAccountMapping() {
        PlatformAccount acc1 = PlatformAccount.builder()
                .platform("LEETCODE")
                .username("coder_lc")
                .displayName("Sample Coder")
                .profileUrl("https://leetcode.com/coder_lc")
                .avatarUrl("https://assets.leetcode.com/avatar.png")
                .country("India")
                .institution("College")
                .active(true)
                .build();

        PlatformAccount acc2 = PlatformAccount.builder()
                .platform("LEETCODE")
                .username("coder_lc")
                .build();

        assertEquals(acc1, acc2);
        assertEquals(acc1.hashCode(), acc2.hashCode());
        assertTrue(acc1.isActive());
        assertEquals("LEETCODE", acc1.getPlatform());
        assertEquals("coder_lc", acc1.getUsername());
    }

    @Test
    @DisplayName("DailySnapshot preserves null vs zero metrics for unrated CodeChef accounts")
    void testDailySnapshotUnratedCodeChef() {
        PlatformAccount chefAccount = PlatformAccount.builder()
                .id(1L)
                .platform("CODECHEF")
                .username("coder_cc")
                .build();

        DailySnapshot snapshot = DailySnapshot.builder()
                .account(chefAccount)
                .snapshotDate(LocalDate.of(2026, 3, 3))
                .totalSolved(1)
                .easySolved(0)
                .mediumSolved(0)
                .hardSolved(0)
                .contestRating(null)       // Unrated: null, not 0
                .highestRating(null)       // Unrated: null, not 0
                .stars(null)               // Unrated: null, not 1
                .division(null)            // Unrated: null, not Div 4
                .globalRank(null)
                .countryRank(null)
                .currentStreak(0)          // Differentiates 0 streak from unknown
                .maxStreak(1)
                .totalActiveDays(1)
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        assertNotNull(snapshot);
        assertEquals(1, snapshot.getTotalSolved());
        assertEquals(0, snapshot.getEasySolved());
        assertNull(snapshot.getContestRating(), "Unrated contest rating must be null");
        assertNull(snapshot.getStars(), "Unrated stars must be null");
        assertNull(snapshot.getDivision(), "Unrated division must be null");
        assertEquals("CODECHEF", snapshot.getAccount().getPlatform());
    }

    @Test
    @DisplayName("ActivityRecord entity mappings and distinct activity types")
    void testActivityRecordMapping() {
        PlatformAccount gfgAccount = PlatformAccount.builder()
                .id(2L)
                .platform("GEEKSFORGEEKS")
                .username("coder_gfg")
                .build();

        ActivityRecord submissions = ActivityRecord.builder()
                .account(gfgAccount)
                .activityDate(LocalDate.of(2026, 11, 27))
                .activityCount(3)
                .activityType("SUBMISSIONS")
                .source("COMMUNITY_API")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        ActivityRecord solved = ActivityRecord.builder()
                .account(gfgAccount)
                .activityDate(LocalDate.of(2026, 11, 27))
                .activityCount(1)
                .activityType("PROBLEMS_SOLVED")
                .source("COMMUNITY_API")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        assertNotEquals(submissions, solved);
        assertEquals("SUBMISSIONS", submissions.getActivityType());
        assertEquals("PROBLEMS_SOLVED", solved.getActivityType());
        assertEquals(3, submissions.getActivityCount());
        assertEquals(1, solved.getActivityCount());
    }

    @Test
    @DisplayName("ContestHistory entity mappings with rated and unrated participation")
    void testContestHistoryMapping() {
        PlatformAccount lcAccount = PlatformAccount.builder()
                .id(3L)
                .platform("LEETCODE")
                .username("coder_lc")
                .build();

        ContestHistory contest = ContestHistory.builder()
                .account(lcAccount)
                .contestCode("weekly-contest-380")
                .contestName("Weekly Contest 380")
                .contestDate(LocalDate.of(2026, 1, 14))
                .contestRank(801951)
                .ratingBefore(1350.0)
                .ratingAfter(1368.9)
                .ratingChange(18.9)
                .rated(true)
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        assertEquals("weekly-contest-380", contest.getContestCode());
        assertTrue(contest.isRated());
        assertEquals(18.9, contest.getRatingChange(), 0.001);
    }

    @Test
    @DisplayName("SyncLog supports initial failures before account registration")
    void testSyncLogMapping() {
        SyncLog failureLog = SyncLog.builder()
                .account(null) // Null account before account creation
                .platform("CODECHEF")
                .syncStatus("FAILED")
                .providerUsed("COMMUNITY_API")
                .startedAt(Instant.now().minusSeconds(5))
                .completedAt(Instant.now())
                .durationMs(5000L)
                .errorMessage("Connection timed out to community API")
                .build();

        assertNull(failureLog.getAccount());
        assertEquals("FAILED", failureLog.getSyncStatus());
        assertEquals("LIVE_SYNC", failureLog.getEventType());
        assertEquals(5000L, failureLog.getDurationMs());
        assertFalse(failureLog.getErrorMessage().contains("password"), "Errors must never store passwords");

        SyncLog successLog = SyncLog.builder()
                .platform("LEETCODE")
                .syncStatus("SUCCESS")
                .eventType("LIVE_SYNC")
                .providerUsed("PUBLIC_GRAPHQL")
                .startedAt(Instant.now().minusSeconds(1))
                .completedAt(Instant.now())
                .durationMs(1000L)
                .message("Synchronized 337 problems and 178 activity entries")
                .errorMessage(null)
                .build();
        assertNull(successLog.getErrorMessage(), "Success log must have null error message");
        assertNotNull(successLog.getMessage());
    }
}
