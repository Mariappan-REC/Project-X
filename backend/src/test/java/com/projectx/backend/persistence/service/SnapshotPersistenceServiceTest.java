package com.projectx.backend.persistence.service;

import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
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
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class SnapshotPersistenceServiceTest {

    @Autowired
    private SnapshotPersistenceService snapshotService;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    private PlatformAccount testAccount;

    @BeforeEach
    void setUp() {
        testAccount = accountRepo.save(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("snapshot_tester")
                .displayName("Snapshot Tester")
                .active(true)
                .build());
    }

    @Test
    @DisplayName("Should insert a new daily snapshot when none exists for the date")
    void testInsertNewSnapshot() {
        LocalDate today = LocalDate.of(2026, 11, 28);
        Instant now = Instant.now();

        DailySnapshot snapshot = DailySnapshot.builder()
                .account(testAccount)
                .snapshotDate(today)
                .totalSolved(340)
                .easySolved(220)
                .mediumSolved(110)
                .hardSolved(10)
                .provenance("LIVE")
                .migrationOrigin("REALTIME_SYNC")
                .observedAt(now)
                .build();

        SnapshotPersistenceService.SnapshotResult res = snapshotService.persistSnapshot(snapshot);

        assertTrue(res.inserted(), "Must register as inserted");
        assertFalse(res.updated());
        assertFalse(res.skipped());

        Optional<DailySnapshot> saved = snapshotRepo.findByAccountAndSnapshotDate(testAccount, today);
        assertTrue(saved.isPresent());
        assertEquals(340, saved.get().getTotalSolved());
    }

    @Test
    @DisplayName("Should update existing same-day snapshot when incoming observation is newer")
    void testSameDayUpdateWhenNewer() {
        LocalDate today = LocalDate.of(2026, 11, 28);
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Instant t2 = Instant.parse("2026-11-28T12:00:00Z");

        DailySnapshot initial = DailySnapshot.builder()
                .account(testAccount)
                .snapshotDate(today)
                .totalSolved(340)
                .easySolved(220)
                .mediumSolved(110)
                .hardSolved(10)
                .provenance("LIVE")
                .observedAt(t1)
                .build();
        snapshotService.persistSnapshot(initial);

        // Candidate with higher solved count and later timestamp
        DailySnapshot candidate = DailySnapshot.builder()
                .account(testAccount)
                .snapshotDate(today)
                .totalSolved(341)
                .easySolved(220)
                .mediumSolved(111)
                .hardSolved(10)
                .provenance("LIVE")
                .observedAt(t2)
                .build();

        SnapshotPersistenceService.SnapshotResult res = snapshotService.persistSnapshot(candidate);

        assertFalse(res.inserted());
        assertTrue(res.updated(), "Must register as updated");
        assertFalse(res.skipped());

        DailySnapshot saved = snapshotRepo.findByAccountAndSnapshotDate(testAccount, today).orElseThrow();
        assertEquals(341, saved.getTotalSolved());
        assertEquals(111, saved.getMediumSolved());
        assertEquals(t2.truncatedTo(ChronoUnit.SECONDS), saved.getObservedAt().truncatedTo(ChronoUnit.SECONDS));
    }

    @Test
    @DisplayName("Should skip rewrite when incoming observation is older or equal (duplicate prevention)")
    void testSameDaySkipWhenOlderOrEqual() {
        LocalDate today = LocalDate.of(2026, 11, 28);
        Instant t2 = Instant.parse("2026-11-28T12:00:00Z");
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");

        DailySnapshot initial = DailySnapshot.builder()
                .account(testAccount)
                .snapshotDate(today)
                .totalSolved(341)
                .provenance("LIVE")
                .observedAt(t2)
                .build();
        snapshotService.persistSnapshot(initial);

        // Candidate with older timestamp
        DailySnapshot olderCandidate = DailySnapshot.builder()
                .account(testAccount)
                .snapshotDate(today)
                .totalSolved(335)
                .provenance("LIVE")
                .observedAt(t1)
                .build();

        SnapshotPersistenceService.SnapshotResult resOlder = snapshotService.persistSnapshot(olderCandidate);
        assertTrue(resOlder.skipped());
        assertFalse(resOlder.updated());

        // Candidate with identical timestamp (duplicate)
        DailySnapshot duplicateCandidate = DailySnapshot.builder()
                .account(testAccount)
                .snapshotDate(today)
                .totalSolved(341)
                .provenance("LIVE")
                .observedAt(t2)
                .build();

        SnapshotPersistenceService.SnapshotResult resDup = snapshotService.persistSnapshot(duplicateCandidate);
        assertTrue(resDup.skipped());
        assertFalse(resDup.updated());

        // Solved count must remain at the newer value (341)
        DailySnapshot saved = snapshotRepo.findByAccountAndSnapshotDate(testAccount, today).orElseThrow();
        assertEquals(341, saved.getTotalSolved());
    }

    @Test
    @DisplayName("Should preserve nullable metrics accurately for unrated accounts")
    void testNullableMetricsForUnratedAccount() {
        PlatformAccount ccAccount = accountRepo.save(PlatformAccount.builder()
                .platform("CODECHEF")
                .username("unrated_chef")
                .displayName("Unrated Chef")
                .active(true)
                .build());

        LocalDate today = LocalDate.of(2026, 11, 28);
        DailySnapshot unratedSnapshot = DailySnapshot.builder()
                .account(ccAccount)
                .snapshotDate(today)
                .totalSolved(1)
                .contestRating(null)
                .highestRating(null)
                .stars(null)
                .division(null)
                .globalRank(null)
                .countryRank(null)
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        SnapshotPersistenceService.SnapshotResult res = snapshotService.persistSnapshot(unratedSnapshot);
        assertTrue(res.inserted());

        DailySnapshot saved = snapshotRepo.findByAccountAndSnapshotDate(ccAccount, today).orElseThrow();
        assertEquals(1, saved.getTotalSolved());
        assertNull(saved.getContestRating());
        assertNull(saved.getStars());
        assertNull(saved.getDivision());
    }
}
