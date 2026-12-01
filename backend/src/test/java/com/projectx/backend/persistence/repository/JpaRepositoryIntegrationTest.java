package com.projectx.backend.persistence.repository;

import com.projectx.backend.persistence.entity.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class JpaRepositoryIntegrationTest {

    @Autowired
    private PlatformAccountRepository platformAccountRepository;

    @Autowired
    private DailySnapshotRepository dailySnapshotRepository;

    @Autowired
    private ActivityRecordRepository activityRecordRepository;

    @Autowired
    private ContestHistoryRepository contestHistoryRepository;

    @Autowired
    private SyncLogRepository syncLogRepository;

    @Test
    @DisplayName("CRUD, constraints and queries for PlatformAccountRepository")
    void testPlatformAccountRepository() {
        PlatformAccount lc = PlatformAccount.builder()
                .platform("LEETCODE")
                .username("test_user_lc")
                .displayName("Test LeetCode")
                .active(true)
                .build();
        PlatformAccount saved = platformAccountRepository.saveAndFlush(lc);
        assertNotNull(saved.getId(), "Primary key must be generated via IDENTITY");

        Optional<PlatformAccount> found = platformAccountRepository.findByPlatformAndUsername("LEETCODE", "test_user_lc");
        assertTrue(found.isPresent());
        assertEquals("Test LeetCode", found.get().getDisplayName());

        Optional<PlatformAccount> active = platformAccountRepository.findByPlatformAndActiveTrue("LEETCODE");
        assertTrue(active.isPresent());
        assertEquals("test_user_lc", active.get().getUsername());

        assertTrue(platformAccountRepository.existsByPlatformAndUsername("LEETCODE", "test_user_lc"));
        assertFalse(platformAccountRepository.existsByPlatformAndUsername("LEETCODE", "non_existent"));

        // Enforce unique constraint on (platform, username)
        PlatformAccount duplicate = PlatformAccount.builder()
                .platform("LEETCODE")
                .username("test_user_lc")
                .build();
        assertThrows(DataIntegrityViolationException.class, () -> {
            platformAccountRepository.saveAndFlush(duplicate);
        });
    }

    @Test
    @DisplayName("Snapshot date-range queries, unrated fields and unique date constraint")
    void testDailySnapshotRepository() {
        PlatformAccount chef = platformAccountRepository.saveAndFlush(PlatformAccount.builder()
                .platform("CODECHEF")
                .username("test_chef_unrated")
                .active(true)
                .build());

        DailySnapshot snap1 = dailySnapshotRepository.saveAndFlush(DailySnapshot.builder()
                .account(chef)
                .snapshotDate(LocalDate.of(2026, 3, 1))
                .totalSolved(1)
                .contestRating(null) // Unrated
                .stars(null)         // No stars
                .division(null)      // Unassigned
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build());

        DailySnapshot snap2 = dailySnapshotRepository.saveAndFlush(DailySnapshot.builder()
                .account(chef)
                .snapshotDate(LocalDate.of(2026, 3, 2))
                .totalSolved(2)
                .contestRating(null)
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build());

        Optional<DailySnapshot> latest = dailySnapshotRepository.findTopByAccountIdOrderBySnapshotDateDesc(chef.getId());
        assertTrue(latest.isPresent());
        assertEquals(LocalDate.of(2026, 3, 2), latest.get().getSnapshotDate());
        assertEquals(2, latest.get().getTotalSolved());
        assertNull(latest.get().getContestRating(), "Unrated metric must be preserved as null");

        List<DailySnapshot> range = dailySnapshotRepository.findByAccountIdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
                chef.getId(), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 2));
        assertEquals(2, range.size());
        assertEquals(LocalDate.of(2026, 3, 1), range.get(0).getSnapshotDate());

        assertEquals(2, dailySnapshotRepository.countByAccountId(chef.getId()));

        // Enforce uniqueness across (account, snapshot_date)
        DailySnapshot duplicateDate = DailySnapshot.builder()
                .account(chef)
                .snapshotDate(LocalDate.of(2026, 3, 1))
                .totalSolved(10)
                .observedAt(Instant.now())
                .build();
        assertThrows(DataIntegrityViolationException.class, () -> {
            dailySnapshotRepository.saveAndFlush(duplicateDate);
        });
    }

    @Test
    @DisplayName("Activity record deduplication and type distinction")
    void testActivityRecordRepository() {
        PlatformAccount gfg = platformAccountRepository.saveAndFlush(PlatformAccount.builder()
                .platform("GEEKSFORGEEKS")
                .username("test_gfg_activity")
                .active(true)
                .build());

        LocalDate date = LocalDate.of(2026, 11, 27);

        activityRecordRepository.saveAndFlush(ActivityRecord.builder()
                .account(gfg)
                .activityDate(date)
                .activityCount(5)
                .activityType("SUBMISSIONS")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build());

        activityRecordRepository.saveAndFlush(ActivityRecord.builder()
                .account(gfg)
                .activityDate(date)
                .activityCount(2)
                .activityType("PROBLEMS_SOLVED")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build());

        List<ActivityRecord> byType = activityRecordRepository.findByAccountIdAndActivityTypeOrderByActivityDateAsc(
                gfg.getId(), "SUBMISSIONS");
        assertEquals(1, byType.size());
        assertEquals(5, byType.get(0).getActivityCount());

        // Enforce uniqueness across (account, date, type)
        ActivityRecord duplicateActivity = ActivityRecord.builder()
                .account(gfg)
                .activityDate(date)
                .activityCount(99)
                .activityType("SUBMISSIONS")
                .observedAt(Instant.now())
                .build();
        assertThrows(DataIntegrityViolationException.class, () -> {
            activityRecordRepository.saveAndFlush(duplicateActivity);
        });
    }

    @Test
    @DisplayName("Contest history chronological ordering and deduplication")
    void testContestHistoryRepository() {
        PlatformAccount lc = platformAccountRepository.saveAndFlush(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("test_lc_contests")
                .active(true)
                .build());

        contestHistoryRepository.saveAndFlush(ContestHistory.builder()
                .account(lc)
                .contestCode("weekly-contest-380")
                .contestName("Weekly Contest 380")
                .contestDate(LocalDate.of(2026, 1, 14))
                .contestTimestamp(Instant.ofEpochSecond(1768400000L))
                .contestRank(500)
                .ratingBefore(1400.0)
                .ratingAfter(1425.0)
                .ratingChange(25.0)
                .rated(true)
                .observedAt(Instant.now())
                .build());

        contestHistoryRepository.saveAndFlush(ContestHistory.builder()
                .account(lc)
                .contestCode("weekly-contest-381")
                .contestName("Weekly Contest 381")
                .contestDate(LocalDate.of(2026, 1, 21))
                .contestTimestamp(Instant.ofEpochSecond(1769000000L))
                .contestRank(300)
                .ratingBefore(1425.0)
                .ratingAfter(1460.0)
                .ratingChange(35.0)
                .rated(true)
                .observedAt(Instant.now())
                .build());

        List<ContestHistory> contests = contestHistoryRepository.findByAccountIdOrderByContestDateAscContestTimestampAsc(lc.getId());
        assertEquals(2, contests.size());
        assertEquals("weekly-contest-380", contests.get(0).getContestCode());
        assertEquals("weekly-contest-381", contests.get(1).getContestCode());

        Optional<ContestHistory> latest = contestHistoryRepository.findTopByAccountIdOrderByContestDateDescContestTimestampDesc(lc.getId());
        assertTrue(latest.isPresent());
        assertEquals("weekly-contest-381", latest.get().getContestCode());

        // Duplicate contest code for same account should throw
        ContestHistory duplicateContest = ContestHistory.builder()
                .account(lc)
                .contestCode("weekly-contest-380")
                .contestName("Duplicate")
                .observedAt(Instant.now())
                .build();
        assertThrows(DataIntegrityViolationException.class, () -> {
            contestHistoryRepository.saveAndFlush(duplicateContest);
        });
    }

    @Test
    @DisplayName("SyncLog audit logging with pagination and nullable account")
    void testSyncLogRepository() {
        PlatformAccount lc = platformAccountRepository.saveAndFlush(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("test_sync_user")
                .active(true)
                .build());

        syncLogRepository.saveAndFlush(SyncLog.builder()
                .account(lc)
                .platform("LEETCODE")
                .syncStatus("SUCCESS")
                .providerUsed("OFFICIAL_GRAPHQL")
                .startedAt(Instant.now().minusSeconds(2))
                .completedAt(Instant.now())
                .durationMs(2000L)
                .build());

        syncLogRepository.saveAndFlush(SyncLog.builder()
                .account(null) // Failed registration attempt before account creation
                .platform("CODECHEF")
                .syncStatus("FAILED")
                .providerUsed("COMMUNITY_API")
                .startedAt(Instant.now().minusSeconds(5))
                .completedAt(Instant.now())
                .durationMs(5000L)
                .errorMessage("User not found on CodeChef")
                .build());

        List<SyncLog> lcLogs = syncLogRepository.findByPlatformOrderByStartedAtDesc("LEETCODE", PageRequest.of(0, 10));
        assertEquals(1, lcLogs.size());
        assertNotNull(lcLogs.get(0).getAccount());

        List<SyncLog> failedLogs = syncLogRepository.findBySyncStatusOrderByStartedAtDesc("FAILED", PageRequest.of(0, 10));
        assertEquals(1, failedLogs.size());
        assertNull(failedLogs.get(0).getAccount(), "Initial sync failures must allow null account");

        assertEquals(1, syncLogRepository.countByPlatform("LEETCODE"));
        assertEquals(1, syncLogRepository.countByPlatform("CODECHEF"));
        assertEquals(1, syncLogRepository.countBySyncStatus("SUCCESS"));
        assertEquals(1, syncLogRepository.countBySyncStatus("FAILED"));
    }

    @Test
    @DisplayName("Account isolation: Account A queries never return Account B records")
    void testAccountIsolation() {
        PlatformAccount accA = platformAccountRepository.saveAndFlush(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("user_alpha")
                .build());
        PlatformAccount accB = platformAccountRepository.saveAndFlush(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("user_beta")
                .build());

        dailySnapshotRepository.saveAndFlush(DailySnapshot.builder()
                .account(accA)
                .snapshotDate(LocalDate.of(2026, 1, 1))
                .totalSolved(100)
                .observedAt(Instant.now())
                .build());

        dailySnapshotRepository.saveAndFlush(DailySnapshot.builder()
                .account(accB)
                .snapshotDate(LocalDate.of(2026, 1, 1))
                .totalSolved(200)
                .observedAt(Instant.now())
                .build());

        Optional<DailySnapshot> snapA = dailySnapshotRepository.findByAccountIdAndSnapshotDate(accA.getId(), LocalDate.of(2026, 1, 1));
        Optional<DailySnapshot> snapB = dailySnapshotRepository.findByAccountIdAndSnapshotDate(accB.getId(), LocalDate.of(2026, 1, 1));

        assertTrue(snapA.isPresent());
        assertTrue(snapB.isPresent());
        assertEquals(100, snapA.get().getTotalSolved());
        assertEquals(200, snapB.get().getTotalSolved());

        assertEquals(1, dailySnapshotRepository.countByAccountId(accA.getId()));
        assertEquals(1, dailySnapshotRepository.countByAccountId(accB.getId()));
    }
}
