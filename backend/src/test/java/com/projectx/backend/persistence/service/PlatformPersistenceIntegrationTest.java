package com.projectx.backend.persistence.service;

import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.persistence.dto.PersistenceResult;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.entity.SyncLog;
import com.projectx.backend.persistence.repository.ActivityRecordRepository;
import com.projectx.backend.persistence.repository.ContestHistoryRepository;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.repository.SyncLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
class PlatformPersistenceIntegrationTest {

    @Autowired
    private PlatformPersistenceService persistenceService;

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

    @org.junit.jupiter.api.BeforeEach
    void cleanUp() {
        syncLogRepo.deleteAll();
        activityRepo.deleteAll();
        contestRepo.deleteAll();
        snapshotRepo.deleteAll();
        accountRepo.deleteAll();
    }

    @Test
    @DisplayName("Should persist verified live LeetCode statistics and create audit log")
    void testPersistLeetCodeSuccess() {
        LeetCodeStats stats = LeetCodeStats.builder()
                .username("integ_lc_user")
                .solved(337)
                .easySolved(222)
                .mediumSolved(106)
                .hardSolved(9)
                .acceptanceRate(70.28)
                .contestRating(1368.9)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(Instant.now().toString())
                .submissionCalendar(Map.of("1769817600", 5, "1769904000", 8))
                .build();

        Instant start = Instant.now().minusMillis(150);
        PersistenceResult res = persistenceService.persistLeetCode(stats, start, "LEETCODE_PUBLIC_GRAPHQL", false);

        assertTrue(res.isSuccess());
        assertTrue(res.isSnapshotCreated());
        assertEquals(2, res.getActivityInserted());
        assertNotNull(res.getPersistedAt());

        // Verify account created
        PlatformAccount acc = accountRepo.findByPlatformAndUsername("LEETCODE", "integ_lc_user").orElseThrow();
        assertTrue(acc.isActive());

        // Verify snapshot
        List<DailySnapshot> snapshots = snapshotRepo.findLatestByPlatform("LEETCODE");
        assertFalse(snapshots.isEmpty());
        DailySnapshot snap = snapshots.get(0);
        assertEquals(337, snap.getTotalSolved());
        assertEquals(1368.9, snap.getContestRating());
        assertEquals("REALTIME_SYNC", snap.getMigrationOrigin());

        // Verify sync log
        List<SyncLog> logs = syncLogRepo.findByPlatformOrderByStartedAtDesc("LEETCODE", PageRequest.of(0, 5));
        assertFalse(logs.isEmpty());
        SyncLog logEntry = logs.get(0);
        assertEquals("SUCCESS", logEntry.getSyncStatus());
        assertEquals("LIVE_SYNC", logEntry.getEventType());
        assertNotNull(logEntry.getMessage());
        assertNull(logEntry.getErrorMessage(), "Success audit logs must have null error_message");
    }

    @Test
    @DisplayName("Should persist unrated CodeChef account with null ratings and 0 contest rows")
    void testPersistCodeChefUnratedSuccess() {
        CodeChefStats stats = CodeChefStats.builder()
                .username("unrated_chef_integ")
                .displayName("Unrated Chef")
                .solved(1)
                .practiceSolved(1)
                .rating(null)
                .stars(null)
                .division(null)
                .ratingHistory(null)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(Instant.now().toString())
                .submissionCalendar(Map.of("2026-03-03", 1))
                .build();

        PersistenceResult res = persistenceService.persistCodeChef(stats, Instant.now().minusMillis(200), "CODECHEF_COMMUNITY_API", false);

        assertTrue(res.isSuccess());
        assertEquals(0, res.getContestsInserted(), "Unrated accounts must have 0 contest records");
        assertEquals(1, res.getActivityInserted());

        PlatformAccount acc = accountRepo.findByPlatformAndUsername("CODECHEF", "unrated_chef_integ").orElseThrow();
        DailySnapshot snap = snapshotRepo.findTopByAccountIdOrderBySnapshotDateDesc(acc.getId()).orElseThrow();

        assertEquals(1, snap.getTotalSolved());
        assertNull(snap.getContestRating());
        assertNull(snap.getStars());
        assertNull(snap.getDivision());
    }

    @Test
    @DisplayName("Should persist manual import with event_type MANUAL_IMPORT")
    void testManualImportPersistence() {
        GeeksForGeeksStats stats = GeeksForGeeksStats.builder()
                .username("gfg_import_user")
                .displayName("GFG Importer")
                .solved(15)
                .score(30)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(Instant.now().toString())
                .submissionCalendar(Map.of("2026-11-20", 2))
                .build();

        PersistenceResult res = persistenceService.persistGeeksForGeeks(stats, Instant.now().minusMillis(100), "MANUAL_IMPORT", true);
        assertTrue(res.isSuccess());

        PlatformAccount acc = accountRepo.findByPlatformAndUsername("GEEKSFORGEEKS", "gfg_import_user").orElseThrow();
        DailySnapshot snap = snapshotRepo.findTopByAccountIdOrderBySnapshotDateDesc(acc.getId()).orElseThrow();
        assertEquals("MANUAL_IMPORT", snap.getMigrationOrigin());

        List<SyncLog> logs = syncLogRepo.findByPlatformOrderByStartedAtDesc("GEEKSFORGEEKS", PageRequest.of(0, 5));
        assertEquals("MANUAL_IMPORT", logs.get(0).getEventType());
    }

    @Test
    @DisplayName("Should exclude SAMPLE, STALE, and UNAVAILABLE data from persistence")
    void testSampleAndStaleDataExclusion() {
        LeetCodeStats sampleStats = LeetCodeStats.builder()
                .username("user_projectx")
                .solved(100)
                .provenance(DataProvenance.SAMPLE)
                .build();

        PersistenceResult resSample = persistenceService.persistLeetCode(sampleStats, Instant.now(), "SAMPLE_PROVIDER", false);
        assertTrue(resSample.isSuccess());
        assertFalse(resSample.isSnapshotCreated());
        assertEquals("Excluded non-eligible LeetCode observation", resSample.getMessage());

        LeetCodeStats staleStats = LeetCodeStats.builder()
                .username("stale_user")
                .solved(50)
                .provenance(DataProvenance.STALE)
                .build();

        PersistenceResult resStale = persistenceService.persistLeetCode(staleStats, Instant.now(), "CACHE", false);
        assertEquals("Excluded non-eligible LeetCode observation", resStale.getMessage());
    }

    @Test
    @DisplayName("Should record sync failure audit log and sanitize credentials in error message")
    void testSyncAuditSanitization() {
        String rawError = "Connection refused to https://api.leetcode.com?token=secret123&password=superSecretPassword!";
        persistenceService.recordSyncFailure("LEETCODE", "fail_user", "LEETCODE_GRAPHQL", Instant.now().minusMillis(300), rawError, false);

        List<SyncLog> logs = syncLogRepo.findByPlatformOrderByStartedAtDesc("LEETCODE", PageRequest.of(0, 5));
        assertFalse(logs.isEmpty());
        SyncLog failureLog = logs.get(0);

        assertEquals("FAILED", failureLog.getSyncStatus());
        assertFalse(failureLog.getErrorMessage().contains("secret123"));
        assertFalse(failureLog.getErrorMessage().contains("superSecretPassword"));
        assertTrue(failureLog.getErrorMessage().contains("***"));
    }

    @Test
    @DisplayName("Should handle concurrent synchronizations safely via platform lock")
    void testConcurrentSynchronization() throws InterruptedException {
        int threads = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            final int count = i;
            executor.submit(() -> {
                try {
                    LeetCodeStats stats = LeetCodeStats.builder()
                            .username("concurrency_user")
                            .solved(300 + count)
                            .provenance(DataProvenance.LIVE)
                            .lastRetrieved(Instant.now().toString())
                            .build();

                    PersistenceResult res = persistenceService.persistLeetCode(stats, Instant.now(), "LEETCODE_GRAPHQL", false);
                    if (res.isSuccess()) {
                        successCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        assertEquals(threads, successCount.get(), "All concurrent sync requests must complete safely without deadlocks");
        Optional<PlatformAccount> acc = accountRepo.findByPlatformAndUsername("LEETCODE", "concurrency_user");
        assertTrue(acc.isPresent());
    }
}
