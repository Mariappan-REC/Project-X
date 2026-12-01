package com.projectx.backend.controller;

import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.repository.SyncLogRepository;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest;
import com.projectx.backend.sync.dto.PlatformSyncStatusDto;
import com.projectx.backend.sync.dto.SynchronizationRequest;
import com.projectx.backend.sync.dto.SynchronizationResult;
import com.projectx.backend.sync.dto.SynchronizationStatusResponse;
import com.projectx.backend.sync.model.SynchronizationStatus;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import com.projectx.backend.sync.service.SynchronizationCoordinator;
import com.projectx.backend.sync.service.SynchronizationRuntimeStateService;
import com.projectx.backend.sync.service.SynchronizationSettingsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class ProviderCooldownIntegrationTest {

    @Autowired
    private SynchronizationController syncController;

    @Autowired
    private SynchronizationSettingsController settingsController;

    @Autowired
    private SynchronizationCoordinator coordinator;

    @Autowired
    private SynchronizationRuntimeStateService runtimeStateService;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    @Autowired
    private SyncLogRepository syncLogRepo;

    @Autowired
    private Clock clock;

    @Autowired
    private LeetCodeService leetCodeService;

    private String activeUsername() {
        String configured = leetCodeService.getConfig() != null ? leetCodeService.getConfig().getUsername() : null;
        return (configured != null && !configured.isBlank()) ? configured : "coder_lc";
    }

    @BeforeEach
    void setUp() {
        // Reset settings
        settingsController.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .startupSyncEnabled(false)
                .build());
    }

    @AfterEach
    void tearDown() {
        // Clean up cooldowns
        runtimeStateService.updatePlatformRetryState("LEETCODE", s -> {
            s.setCooldownExpiresAt(null);
            s.setNextRetryPermittedAt(null);
            s.setConsecutiveFailures(0);
        });
        settingsController.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .startupSyncEnabled(false)
                .build());
    }

    @Test
    @DisplayName("Manual POST /api/sync cannot bypass active provider cooldown")
    void testManualSyncBlockedDuringActiveCooldown() {
        Instant now = Instant.now(clock);
        Instant cooldownUntil = now.plus(Duration.ofMinutes(25));

        // Enforce active cooldown on LEETCODE
        String username = activeUsername();
        runtimeStateService.updatePlatformRetryState("LEETCODE", s -> {
            s.setUsername(username);
            s.setCooldownExpiresAt(cooldownUntil);
        });

        SynchronizationRequest req = SynchronizationRequest.builder()
                .platform("LEETCODE")
                .trigger(SynchronizationTrigger.MANUAL)
                .build();

        ResponseEntity<?> response = syncController.triggerSync(req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        assertTrue(response.getBody() instanceof SynchronizationResult);
        SynchronizationResult res = (SynchronizationResult) response.getBody();

        assertEquals(SynchronizationStatus.RATE_LIMITED, res.getStatus());
        assertTrue(res.getMessage().contains("active provider cooldown"),
                "Response message must explicitly indicate active provider cooldown rejection");
        assertFalse(res.isProviderFetchSuccess(), "Must not make upstream provider network requests during cooldown");
    }

    @Test
    @DisplayName("GET /api/sync/status exposes operational retry and cooldown fields in read-only mode")
    void testExtendedStatusExposesRetryAndCooldownFields() {
        Instant now = Instant.now(clock);
        Instant cooldownUntil = now.plus(Duration.ofMinutes(15));
        Instant retryUntil = now.plus(Duration.ofMinutes(5));

        String username = activeUsername();
        runtimeStateService.updatePlatformRetryState("LEETCODE", s -> {
            s.setUsername(username);
            s.setConsecutiveFailures(1);
            s.setCurrentRetryAttempt(1);
            s.setRemainingBudget(1);
            s.setNextRetryPermittedAt(retryUntil);
            s.setCooldownExpiresAt(cooldownUntil);
            s.setLastFailureCategory(com.projectx.backend.sync.model.SynchronizationFailureCategory.RATE_LIMITED);
        });

        long initialAccounts = accountRepo.count();
        long initialSnapshots = snapshotRepo.count();
        long initialLogs = syncLogRepo.count();

        ResponseEntity<SynchronizationStatusResponse> response = syncController.getStatus();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        SynchronizationStatusResponse body = response.getBody();
        assertNotNull(body);
        assertNotNull(body.getGeneratedAtFormatted());
        assertFalse(body.isStartupSyncEnabled());
        assertTrue(body.getPendingRecoveryCount() >= 0);

        PlatformSyncStatusDto lc = body.getPlatforms().get("LEETCODE");
        assertNotNull(lc);
        assertEquals(1, lc.getConsecutiveFailures());
        assertEquals(1, lc.getCurrentRetryAttempt());
        assertEquals(2, lc.getMaxRetries());
        assertEquals(1, lc.getRemainingRetryBudget());
        assertTrue(lc.isInCooldown());
        assertNotNull(lc.getCooldownExpiresAt());
        assertNotNull(lc.getCooldownExpiresAtFormatted());
        assertNotNull(lc.getNextRetryAtFormatted());
        assertTrue(lc.isRetryable());
        assertEquals("RATE_LIMITED", lc.getLastFailureClassification());
        assertEquals("COOLDOWN", lc.getState());

        // Zero mutations verified
        assertEquals(initialAccounts, accountRepo.count());
        assertEquals(initialSnapshots, snapshotRepo.count());
        assertEquals(initialLogs, syncLogRepo.count());
    }

    @Test
    @DisplayName("Successful synchronization completely resets consecutive failures and cooldowns")
    void testSuccessfulSyncResetsFailureState() {
        // First set failure state
        String username = activeUsername();
        runtimeStateService.updatePlatformRetryState("LEETCODE", s -> {
            s.setUsername(username);
            s.setConsecutiveFailures(2);
            s.setCurrentRetryAttempt(2);
            s.setRemainingBudget(0);
            s.setCooldownExpiresAt(null); // Clear cooldown so sync is allowed
            s.setNextRetryPermittedAt(null);
        });

        // Simulate successful synchronization completion through coordinator
        Instant completedTime = Instant.now(clock);
        SynchronizationResult successResult = SynchronizationResult.builder()
                .platform("LEETCODE")
                .username(username)
                .trigger(SynchronizationTrigger.MANUAL)
                .status(SynchronizationStatus.SUCCESS)
                .startedAt(completedTime.minusSeconds(1))
                .completedAt(completedTime)
                .durationMs(120)
                .message("Successfully synchronized LeetCode statistics")
                .providerFetchSuccess(true)
                .persistenceSuccess(true)
                .build();

        coordinator.recordCompletion(successResult);

        // After success, consecutive failures must be reset
        com.projectx.backend.sync.model.PlatformRetryState state = runtimeStateService.getPlatformRetryState("LEETCODE");
        assertNotNull(state);
        // After success, consecutive failures is 0
        assertEquals(0, state.getConsecutiveFailures());
        assertEquals(2, state.getRemainingBudget());
        assertNull(state.getCooldownExpiresAt());
        assertNull(state.getNextRetryPermittedAt());
        assertEquals(0, state.getCurrentRetryAttempt());
    }
}
