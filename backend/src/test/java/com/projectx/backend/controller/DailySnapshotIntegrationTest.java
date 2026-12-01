package com.projectx.backend.controller;

import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.repository.SyncLogRepository;
import com.projectx.backend.persistence.service.SnapshotPersistenceService;
import com.projectx.backend.sync.config.DailySnapshotPolicy;
import com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest;
import com.projectx.backend.sync.dto.DailySnapshotStatusResponse;
import com.projectx.backend.sync.dto.PlatformSnapshotCoverageDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class DailySnapshotIntegrationTest {

    @Autowired
    private SynchronizationController syncController;

    @Autowired
    private SynchronizationSettingsController settingsController;

    @Autowired
    private SnapshotPersistenceService snapshotService;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private SyncLogRepository syncLogRepo;

    @BeforeEach
    void setUp() {
        // Reset settings with daily snapshot automation disabled
        settingsController.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .startupSyncEnabled(false)
                .dailySnapshotPolicy(DailySnapshotPolicy.builder()
                        .enabled(false)
                        .preferredTime("20:00")
                        .timezone("Asia/Kolkata")
                        .build())
                .build());
    }

    @AfterEach
    void tearDown() {
        settingsController.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .startupSyncEnabled(false)
                .dailySnapshotPolicy(DailySnapshotPolicy.createDefault())
                .build());
    }

    @Test
    @DisplayName("GET /api/sync/snapshot-status returns read-only coverage with zero database mutations")
    void testGetSnapshotStatusReadOnly() {
        long initialAccounts = accountRepo.count();
        long initialSnapshots = snapshotRepo.count();
        long initialLogs = syncLogRepo.count();

        ResponseEntity<DailySnapshotStatusResponse> response = syncController.getSnapshotStatus();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        DailySnapshotStatusResponse body = response.getBody();
        assertNotNull(body);
        assertNotNull(body.getCurrentIstDate());
        assertFalse(body.isDailyCollectionEnabled(), "Daily snapshot collection must be disabled by default");
        assertEquals("20:00", body.getPreferredCollectionTime());
        assertEquals("Asia/Kolkata", body.getTimezone());
        assertNotNull(body.getPlatforms());
        assertEquals(3, body.getPlatforms().size());

        for (String platform : new String[]{"LEETCODE", "GEEKSFORGEEKS", "CODECHEF"}) {
            PlatformSnapshotCoverageDto cov = body.getPlatforms().get(platform);
            assertNotNull(cov);
            assertNotNull(cov.getStatus());
            assertNotNull(cov.getReason());
        }

        // Strict zero mutations verification
        assertEquals(initialAccounts, accountRepo.count(), "Platform accounts must remain unmodified on status check");
        assertEquals(initialSnapshots, snapshotRepo.count(), "Snapshots must remain unmodified on status check");
        assertEquals(initialLogs, syncLogRepo.count(), "Sync logs must remain unmodified on status check");
    }

    @Test
    @DisplayName("PUT /api/sync/settings updates and validates dailySnapshotPolicy")
    void testUpdateDailySnapshotPolicy() {
        // Valid update
        SynchronizationSettingsUpdateRequest validReq = SynchronizationSettingsUpdateRequest.builder()
                .dailySnapshotPolicy(DailySnapshotPolicy.builder()
                        .enabled(true)
                        .preferredTime("21:30")
                        .timezone("Asia/Kolkata")
                        .build())
                .build();

        var res = settingsController.updateSettings(validReq);
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());
        assertNotNull(res.getBody());
        assertTrue(res.getBody().getDailySnapshotPolicy().isEnabled());
        assertEquals("21:30", res.getBody().getDailySnapshotPolicy().getPreferredTime());

        // Snapshot-status endpoint immediately reflects updated policy
        ResponseEntity<DailySnapshotStatusResponse> statusRes = syncController.getSnapshotStatus();
        assertNotNull(statusRes.getBody());
        assertTrue(statusRes.getBody().isDailyCollectionEnabled());
        assertEquals("21:30", statusRes.getBody().getPreferredCollectionTime());

        // Invalid update: preferred time format invalid
        SynchronizationSettingsUpdateRequest invalidReq = SynchronizationSettingsUpdateRequest.builder()
                .dailySnapshotPolicy(DailySnapshotPolicy.builder()
                        .preferredTime("25:00") // Invalid hour
                        .build())
                .build();

        assertThrows(Exception.class, () -> settingsController.updateSettings(invalidReq));
    }

    @Test
    @DisplayName("Snapshot deduplication updates existing row only when incoming observation is newer")
    void testSnapshotDeduplicationLatestWins() {
        PlatformAccount account = accountRepo.findByPlatformAndActiveTrue("LEETCODE")
                .orElseGet(() -> accountRepo.save(PlatformAccount.builder()
                        .platform("LEETCODE")
                        .username("test_dedup_user")
                        .active(true)
                        .build()));

        LocalDate testDate = LocalDate.of(2026, 11, 29);
        Instant time1 = Instant.parse("2026-11-29T10:00:00Z");
        Instant time2 = Instant.parse("2026-11-29T12:00:00Z"); // Newer
        Instant time0 = Instant.parse("2026-11-29T08:00:00Z"); // Older

        // 1. Initial snapshot insert
        DailySnapshot snap1 = DailySnapshot.builder()
                .account(account)
                .snapshotDate(testDate)
                .totalSolved(100)
                .easySolved(50)
                .mediumSolved(40)
                .hardSolved(10)
                .observedAt(time1)
                .provenance("LIVE")
                .build();

        var res1 = snapshotService.persistSnapshot(snap1);
        assertTrue(res1.inserted(), "First snapshot must be inserted");

        DailySnapshot saved1 = snapshotRepo.findByAccountAndSnapshotDate(account, testDate).orElseThrow();
        assertEquals(100, saved1.getTotalSolved());
        assertEquals(time1, saved1.getObservedAt());

        // 2. Older observation arrives (time0 < time1) -> Must be SKIPPED
        DailySnapshot olderSnap = DailySnapshot.builder()
                .account(account)
                .snapshotDate(testDate)
                .totalSolved(95)
                .observedAt(time0)
                .provenance("LIVE")
                .build();

        var resOlder = snapshotService.persistSnapshot(olderSnap);
        assertTrue(resOlder.skipped(), "Older observation must be skipped");
        assertFalse(resOlder.updated(), "Older observation must not update existing newer row");

        DailySnapshot verifySkipped = snapshotRepo.findByAccountAndSnapshotDate(account, testDate).orElseThrow();
        assertEquals(100, verifySkipped.getTotalSolved(), "Total solved must not be overwritten by older observation");
        assertEquals(time1, verifySkipped.getObservedAt());

        // 3. Newer observation arrives (time2 > time1) -> Must UPDATE existing row
        DailySnapshot newerSnap = DailySnapshot.builder()
                .account(account)
                .snapshotDate(testDate)
                .totalSolved(105)
                .easySolved(52)
                .mediumSolved(42)
                .hardSolved(11)
                .observedAt(time2)
                .provenance("LIVE")
                .build();

        var resNewer = snapshotService.persistSnapshot(newerSnap);
        assertTrue(resNewer.updated(), "Newer observation must update existing row");
        assertFalse(resNewer.inserted(), "Newer observation must not insert a duplicate row");

        DailySnapshot verifyUpdated = snapshotRepo.findByAccountAndSnapshotDate(account, testDate).orElseThrow();
        assertEquals(105, verifyUpdated.getTotalSolved());
        assertEquals(time2, verifyUpdated.getObservedAt());
        assertEquals(52, verifyUpdated.getEasySolved());
    }

    @Test
    @DisplayName("Account switching isolates snapshot history without cross-account contamination")
    void testAccountSwitchingIsolatesSnapshots() {
        PlatformAccount accountA = accountRepo.save(PlatformAccount.builder()
                .platform("CODECHEF")
                .username("user_alpha")
                .active(false)
                .build());

        PlatformAccount accountB = accountRepo.save(PlatformAccount.builder()
                .platform("CODECHEF")
                .username("user_beta")
                .active(true)
                .build());

        LocalDate date = LocalDate.of(2026, 11, 29);
        Instant now = Instant.parse("2026-11-29T14:00:00Z");

        snapshotService.persistSnapshot(DailySnapshot.builder()
                .account(accountA)
                .snapshotDate(date)
                .totalSolved(50)
                .observedAt(now)
                .provenance("LIVE")
                .build());

        snapshotService.persistSnapshot(DailySnapshot.builder()
                .account(accountB)
                .snapshotDate(date)
                .totalSolved(12)
                .observedAt(now)
                .provenance("LIVE")
                .build());

        DailySnapshot snapA = snapshotRepo.findByAccountAndSnapshotDate(accountA, date).orElseThrow();
        DailySnapshot snapB = snapshotRepo.findByAccountAndSnapshotDate(accountB, date).orElseThrow();

        assertEquals(50, snapA.getTotalSolved());
        assertEquals(12, snapB.getTotalSolved());
        assertNotEquals(snapA.getAccount().getId(), snapB.getAccount().getId(), "Snapshots must remain strictly account-isolated");
    }
}
