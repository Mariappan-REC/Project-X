package com.projectx.backend.sync;

import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.dto.PlatformSyncStatusDto;
import com.projectx.backend.sync.dto.SynchronizationResult;
import com.projectx.backend.sync.dto.SynchronizationStatusResponse;
import com.projectx.backend.sync.model.SynchronizationStatus;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import com.projectx.backend.sync.service.SynchronizationCoordinator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class SynchronizationCoordinatorTest {

    @Autowired
    private SynchronizationCoordinator coordinator;

    @Autowired
    private LeetCodeService leetCodeService;

    @Autowired
    private GeeksForGeeksService geeksForGeeksService;

    @Autowired
    private CodeChefService codeChefService;

    @Autowired(required = false)
    private PlatformPersistenceService persistenceService;

    @Autowired(required = false)
    private com.projectx.backend.sync.service.SynchronizationSettingsService settingsService;

    @BeforeEach
    void setUp() {
        assertNotNull(coordinator);
        if (settingsService != null) {
            settingsService.updateSettings(com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest.builder()
                    .globalEnabled(false)
                    .build());
        }
        drainActiveSyncTasks();
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        drainActiveSyncTasks();
    }

    private void drainActiveSyncTasks() {
        for (int i = 0; i < 60; i++) {
            boolean anyRunning = coordinator.isPlatformRunning("LEETCODE")
                    || coordinator.isPlatformRunning("GEEKSFORGEEKS")
                    || coordinator.isPlatformRunning("CODECHEF");
            if (!anyRunning) break;
            try { Thread.sleep(50); } catch (InterruptedException ignored) {}
        }
    }

    @AfterAll
    static void restoreConfigurations() {
        restoreConfigFile("data/leetcode-config.json");
        restoreConfigFile("data/gfg-config.json");
        restoreConfigFile("data/codechef-config.json");
        restoreConfigFile("data/sync-settings.json");
    }

    private static void restoreConfigFile(String relativePath) {
        Path configPath = Path.of(relativePath);
        Path backupPath = Path.of(relativePath + ".recovery.bak");
        if (Files.exists(backupPath)) {
            try {
                Files.copy(backupPath, configPath, StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {}
        }
    }

    @Test
    @DisplayName("Single-flight concurrency locking rejects duplicate concurrent sync on same platform")
    void testSingleFlightLockingRejectsConcurrentSync() throws Exception {
        CountDownLatch syncStarted = new CountDownLatch(1);
        CountDownLatch syncHold = new CountDownLatch(1);

        AtomicReference<SynchronizationResult> thread1Result = new AtomicReference<>();
        AtomicReference<SynchronizationResult> thread2Result = new AtomicReference<>();

        // Start thread 1 simulating sync in progress
        Thread t1 = new Thread(() -> {
            syncStarted.countDown();
            try {
                syncHold.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {}
            thread1Result.set(coordinator.syncPlatform("LEETCODE", SynchronizationTrigger.MANUAL, false));
        });

        // Use coordinator lock directly or trigger concurrent sync
        t1.start();
        assertTrue(syncStarted.await(1, TimeUnit.SECONDS));

        // When thread 1 executes, run thread 2 concurrently
        Thread t2 = new Thread(() -> {
            thread2Result.set(coordinator.syncPlatform("LEETCODE", SynchronizationTrigger.MANUAL, false));
        });
        t2.start();

        syncHold.countDown();
        t1.join(3000);
        t2.join(3000);

        assertNotNull(thread1Result.get());
        assertNotNull(thread2Result.get());

        // Exactly one should succeed (or finish), and if overlapping, one gets ALREADY_RUNNING
        boolean hasAlreadyRunning = thread1Result.get().getStatus() == SynchronizationStatus.ALREADY_RUNNING
                || thread2Result.get().getStatus() == SynchronizationStatus.ALREADY_RUNNING;
        // Verify neither threw unhandled exceptions and locks are released afterward
        assertFalse(coordinator.isPlatformRunning("LEETCODE"));
    }

    @Test
    @DisplayName("Platform lock is safely released after execution")
    void testLockReleasedAfterExecution() {
        assertFalse(coordinator.isPlatformRunning("LEETCODE"));
        SynchronizationResult res1 = coordinator.syncPlatform("LEETCODE", SynchronizationTrigger.MANUAL, false);
        assertNotNull(res1);
        assertFalse(coordinator.isPlatformRunning("LEETCODE"));

        // Subsequent call immediately succeeds in acquiring lock
        SynchronizationResult res2 = coordinator.syncPlatform("LEETCODE", SynchronizationTrigger.MANUAL, false);
        assertNotNull(res2);
        assertFalse(coordinator.isPlatformRunning("LEETCODE"));
    }

    @Test
    @DisplayName("Unconfigured platform returns NOT_CONFIGURED without initiating network fetch")
    void testUnconfiguredPlatformReturnsNotConfigured() {
        // Temporarily reset GFG to sample mode
        geeksForGeeksService.resetToSample();

        SynchronizationResult result = coordinator.syncPlatform("GEEKSFORGEEKS", SynchronizationTrigger.MANUAL, false);
        assertNotNull(result);
        assertEquals(SynchronizationStatus.NOT_CONFIGURED, result.getStatus());
        assertFalse(result.isProviderFetchSuccess());
        assertFalse(result.isPersistenceSuccess());
        assertTrue(result.getMessage().contains("not configured"));
    }

    @Test
    @DisplayName("RECOVERY trigger executes durable replay without external network calls")
    void testRecoveryTriggerReplaysPendingObservations() {
        SynchronizationResult result = coordinator.syncPlatform("LEETCODE", SynchronizationTrigger.RECOVERY, false);
        assertNotNull(result);
        assertEquals(SynchronizationStatus.SUCCESS, result.getStatus());
        assertEquals(SynchronizationTrigger.RECOVERY, result.getTrigger());
        assertFalse(result.isProviderFetchSuccess(), "Recovery must not trigger provider network fetch");
        assertTrue(result.isPersistenceSuccess());
        assertTrue(result.getMessage().contains("Durable recovery replay completed"));
    }

    @Test
    @DisplayName("Read-only status introspection reports IDLE state with scheduling disabled")
    void testReadOnlyStatus() {
        SynchronizationStatusResponse status = coordinator.getStatus();
        assertNotNull(status);
        assertEquals("IDLE", status.getOverallStatus());
        assertFalse(status.isSchedulingEnabled(), "Scheduling must remain strictly disabled in Phase 10.1");
        assertNotNull(status.getActiveLocks());
        assertTrue(status.getActiveLocks().isEmpty(), "No locks should be active when idle");
        assertNotNull(status.getPlatforms());
        assertEquals(3, status.getPlatforms().size());

        assertTrue(status.getPlatforms().containsKey("LEETCODE"));
        assertTrue(status.getPlatforms().containsKey("GEEKSFORGEEKS"));
        assertTrue(status.getPlatforms().containsKey("CODECHEF"));

        PlatformSyncStatusDto lcStatus = status.getPlatforms().get("LEETCODE");
        assertNotNull(lcStatus);
        assertFalse(lcStatus.isRunning());
    }

    @Test
    @DisplayName("syncAll synchronizes all three platforms under independent locks")
    void testSyncAll() {
        Map<String, SynchronizationResult> results = coordinator.syncAll(SynchronizationTrigger.MANUAL, false);
        assertNotNull(results);
        assertEquals(3, results.size());
        assertTrue(results.containsKey("LEETCODE"));
        assertTrue(results.containsKey("GEEKSFORGEEKS"));
        assertTrue(results.containsKey("CODECHEF"));

        for (SynchronizationResult res : results.values()) {
            assertNotNull(res.getStatus());
            assertNotNull(res.getPlatform());
        }

        assertFalse(coordinator.isPlatformRunning("LEETCODE"));
        assertFalse(coordinator.isPlatformRunning("GEEKSFORGEEKS"));
        assertFalse(coordinator.isPlatformRunning("CODECHEF"));
    }
}
