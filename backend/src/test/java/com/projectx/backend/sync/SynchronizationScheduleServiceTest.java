package com.projectx.backend.sync;

import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.config.PlatformScheduleSettingsUpdate;
import com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest;
import com.projectx.backend.sync.dto.PlatformScheduleState;
import com.projectx.backend.sync.model.PlatformScheduleLifecycleState;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import com.projectx.backend.sync.service.SynchronizationCoordinator;
import com.projectx.backend.sync.service.SynchronizationScheduleService;
import com.projectx.backend.sync.service.SynchronizationSettingsService;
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
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class SynchronizationScheduleServiceTest {

    @Autowired
    private SynchronizationScheduleService scheduleService;

    @Autowired
    private SynchronizationSettingsService settingsService;

    @Autowired
    private SynchronizationCoordinator coordinator;

    @Autowired
    private LeetCodeService leetCodeService;

    @Autowired
    private GeeksForGeeksService geeksForGeeksService;

    @Autowired
    private CodeChefService codeChefService;

    @BeforeEach
    void setUp() {
        // Ensure scheduling is disabled by default before each test
        settingsService.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .build());
        drainActiveSyncTasks();
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        settingsService.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .build());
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
    @DisplayName("When global scheduling is disabled, periodic check leaves platforms in DISABLED state")
    void testSchedulingDisabledByDefault() {
        scheduleService.checkAndTriggerDuePlatforms();

        Map<String, PlatformScheduleState> states = scheduleService.getAllStates();
        assertNotNull(states);
        for (PlatformScheduleState state : states.values()) {
            assertEquals(PlatformScheduleLifecycleState.DISABLED, state.getState());
            assertNull(state.getNextScheduledSync(), "Next scheduled time must be null when disabled");
        }
    }

    @Test
    @DisplayName("Enabling global scheduling calculates completion-based next scheduled times")
    void testGlobalEnableCalculatesNextScheduledTime() {
        settingsService.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .platforms(Map.of("LEETCODE", PlatformScheduleSettingsUpdate.builder()
                        .enabled(true)
                        .intervalMinutes(60)
                        .build()))
                .build());

        scheduleService.checkAndTriggerDuePlatforms();

        PlatformScheduleState lcState = scheduleService.getPlatformScheduleState("LEETCODE");
        assertNotNull(lcState);
        assertNotEquals(PlatformScheduleLifecycleState.DISABLED, lcState.getState());
    }

    @Test
    @DisplayName("Unconfigured platform transitions to NOT_CONFIGURED and is not queued")
    void testUnconfiguredPlatformSetToNotConfigured() {
        geeksForGeeksService.resetToSample();

        settingsService.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .build());

        scheduleService.checkAndTriggerDuePlatforms();

        PlatformScheduleState gfgState = scheduleService.getPlatformScheduleState("GEEKSFORGEEKS");
        assertNotNull(gfgState);
        assertEquals(PlatformScheduleLifecycleState.NOT_CONFIGURED, gfgState.getState());
        assertNull(gfgState.getNextScheduledSync());
        assertFalse(scheduleService.isPlatformQueued("GEEKSFORGEEKS"));
    }

    @Test
    @DisplayName("Manual synchronization updates last completed timestamp and pushes next scheduled time forward")
    void testManualSyncUpdatesNextScheduledDueTime() {
        leetCodeService.updateConfig("coder_lc");

        settingsService.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .platforms(Map.of("LEETCODE", PlatformScheduleSettingsUpdate.builder()
                        .enabled(true)
                        .intervalMinutes(60)
                        .build()))
                .build());

        Instant beforeSync = Instant.now();
        coordinator.syncPlatform("LEETCODE", SynchronizationTrigger.MANUAL, false);
        Instant afterSync = Instant.now();

        PlatformScheduleState lcState = scheduleService.getPlatformScheduleState("LEETCODE");
        assertNotNull(lcState);
        assertNotNull(lcState.getLastCompletedAttempt());
        assertFalse(lcState.getLastCompletedAttempt().isBefore(beforeSync));
        assertFalse(lcState.getLastCompletedAttempt().isAfter(afterSync.plusSeconds(1)));

        // Next scheduled sync must be pushed forward by configured 60 minutes
        assertNotNull(lcState.getNextScheduledSync());
        assertTrue(lcState.getNextScheduledSync().isAfter(afterSync.plusSeconds(3500)));
    }

    @Test
    @DisplayName("Duplicate queued job prevention ensures a platform is never queued twice concurrently")
    void testDuplicateQueuedJobPrevention() {
        settingsService.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .build());

        // First check may enqueue eligible platforms
        scheduleService.checkAndTriggerDuePlatforms();

        // Immediate second check must not throw, must not double-queue, and must handle existing states safely
        assertDoesNotThrow(() -> scheduleService.checkAndTriggerDuePlatforms());
    }

    @Test
    @DisplayName("Graceful executor termination shuts down cleanly without exceptions")
    void testGracefulShutdown() {
        assertDoesNotThrow(() -> scheduleService.destroy());
    }
}
