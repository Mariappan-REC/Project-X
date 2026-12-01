package com.projectx.backend.sync;

import tools.jackson.databind.ObjectMapper;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.config.PlatformScheduleSettings;
import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.dto.PlatformScheduleState;
import com.projectx.backend.sync.dto.SynchronizationResult;
import com.projectx.backend.sync.model.PlatformScheduleLifecycleState;
import com.projectx.backend.sync.model.PlatformRetryState;
import com.projectx.backend.sync.model.SynchronizationStatus;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import com.projectx.backend.sync.service.SynchronizationCoordinator;
import com.projectx.backend.sync.service.SynchronizationRuntimeStateService;
import com.projectx.backend.sync.service.SynchronizationScheduleService;
import com.projectx.backend.sync.service.SynchronizationSettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class StartupSynchronizationTest {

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

    @Autowired
    private ObjectMapper objectMapper;

    @TempDir
    Path tempDir;

    private Clock fixedClock;
    private Instant fixedNow;
    private SynchronizationRuntimeStateService runtimeStateService;
    private SynchronizationScheduleService scheduleService;

    @BeforeEach
    void setUp() {
        fixedNow = Instant.parse("2026-11-29T12:00:00Z");
        fixedClock = Clock.fixed(fixedNow, ZoneOffset.UTC);

        Path runtimeFile = tempDir.resolve("sync-runtime-state.json");
        runtimeStateService = new SynchronizationRuntimeStateService(objectMapper, fixedClock, runtimeFile);
        runtimeStateService.init();

        scheduleService = new SynchronizationScheduleService(
                settingsService,
                coordinator,
                leetCodeService,
                geeksForGeeksService,
                codeChefService,
                fixedClock
        );
        scheduleService.setRuntimeStateService(runtimeStateService);
        scheduleService.init();

        leetCodeService.updateConfig("coder_lc");
    }

    @Test
    @DisplayName("Startup sync is skipped when globalEnabled is false")
    void testStartupSyncSkippedWhenGlobalDisabled() {
        settingsService.updateSettings(com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .startupSyncEnabled(true)
                .build());

        scheduleService.triggerStartupSyncIfEligible();

        assertFalse(scheduleService.isPlatformQueued("LEETCODE"), "Must not queue sync when global scheduling is disabled");
    }

    @Test
    @DisplayName("Startup sync is skipped when startupSyncEnabled is false")
    void testStartupSyncSkippedWhenStartupSyncDisabled() {
        settingsService.updateSettings(com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .startupSyncEnabled(false)
                .build());

        scheduleService.triggerStartupSyncIfEligible();

        assertFalse(scheduleService.isPlatformQueued("LEETCODE"), "Must not queue sync when startup sync is disabled");
    }

    @Test
    @DisplayName("Startup sync skips platforms currently in active provider cooldown")
    void testStartupSyncSkipsPlatformInCooldown() {
        settingsService.updateSettings(com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .startupSyncEnabled(true)
                .build());

        // Put LEETCODE in cooldown
        runtimeStateService.updatePlatformRetryState("LEETCODE", s -> {
            s.setUsername("coder_lc");
            s.setCooldownExpiresAt(fixedNow.plus(Duration.ofMinutes(30)));
        });

        scheduleService.triggerStartupSyncIfEligible();

        assertFalse(scheduleService.isPlatformQueued("LEETCODE"), "Must skip platforms in active provider cooldown");
    }

    @Test
    @DisplayName("Startup sync skips platforms with pending retry delay")
    void testStartupSyncSkipsPendingRetry() {
        settingsService.updateSettings(com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .startupSyncEnabled(true)
                .build());

        // Put LEETCODE in pending retry waiting state
        runtimeStateService.updatePlatformRetryState("LEETCODE", s -> {
            s.setUsername("coder_lc");
            s.setConsecutiveFailures(1);
            s.setCurrentRetryAttempt(1);
            s.setNextRetryPermittedAt(fixedNow.plus(Duration.ofMinutes(10)));
        });

        scheduleService.triggerStartupSyncIfEligible();

        assertFalse(scheduleService.isPlatformQueued("LEETCODE"), "Must skip platforms awaiting backoff delay");
    }

    @Test
    @DisplayName("Startup sync skips recently synchronized profiles within configured interval")
    void testStartupSyncSkipsRecentlySynchronizedProfiles() {
        settingsService.updateSettings(com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .startupSyncEnabled(true)
                .build());

        // Last synchronized 10 minutes ago (interval is 60 minutes)
        PlatformScheduleState state = scheduleService.getOrCreateState("LEETCODE");
        state.setLastCompletedAttempt(fixedNow.minus(Duration.ofMinutes(10)));

        scheduleService.triggerStartupSyncIfEligible();

        assertFalse(scheduleService.isPlatformQueued("LEETCODE"), "Must skip profiles synchronized recently");
    }
}
