package com.projectx.backend.controller;

import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.repository.SyncLogRepository;
import com.projectx.backend.sync.config.PlatformScheduleSettingsUpdate;
import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest;
import com.projectx.backend.sync.dto.PlatformSyncStatusDto;
import com.projectx.backend.sync.dto.SynchronizationRequest;
import com.projectx.backend.sync.dto.SynchronizationResult;
import com.projectx.backend.sync.dto.SynchronizationStatusResponse;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class SynchronizationSettingsIntegrationTest {

    @Autowired
    private SynchronizationSettingsController settingsController;

    @Autowired
    private SynchronizationController syncController;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    @Autowired
    private SyncLogRepository syncLogRepo;

    @BeforeEach
    void setUp() {
        // Reset settings to disabled default
        settingsController.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .build());
    }

    @AfterEach
    void tearDown() {
        // Guarantee settings remain disabled after tests
        settingsController.updateSettings(SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .build());
    }

    @AfterAll
    static void restoreConfigurations() {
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
    @DisplayName("GET /api/sync/settings returns valid default scheduling configuration")
    void testGetSettings() {
        ResponseEntity<SynchronizationSettings> res = settingsController.getSettings();
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());

        SynchronizationSettings settings = res.getBody();
        assertNotNull(settings);
        assertFalse(settings.isGlobalEnabled(), "Scheduling must be disabled by default");
        assertNotNull(settings.getPlatforms());
        assertTrue(settings.getPlatforms().containsKey("LEETCODE"));
        assertTrue(settings.getPlatforms().containsKey("GEEKSFORGEEKS"));
        assertTrue(settings.getPlatforms().containsKey("CODECHEF"));
    }

    @Test
    @DisplayName("PUT /api/sync/settings updates configuration without triggering live synchronization")
    void testPutSettingsDoesNotPerformSync() {
        long initialLogs = syncLogRepo.count();
        long initialSnapshots = snapshotRepo.count();

        SynchronizationSettingsUpdateRequest update = SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .platforms(Map.of("LEETCODE", PlatformScheduleSettingsUpdate.builder()
                        .enabled(true)
                        .intervalMinutes(45)
                        .build()))
                .build();

        ResponseEntity<SynchronizationSettings> res = settingsController.updateSettings(update);
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());
        assertTrue(res.getBody().isGlobalEnabled());
        assertEquals(45, res.getBody().getPlatforms().get("LEETCODE").getIntervalMinutes());

        // Strictly verify zero live network synchronization occurred during settings update
        assertEquals(initialLogs, syncLogRepo.count(), "Settings update must not write to sync_logs");
        assertEquals(initialSnapshots, snapshotRepo.count(), "Settings update must not create new snapshots");
    }

    @Test
    @DisplayName("PUT /api/sync/settings rejects invalid interval with ValidationException")
    void testPutSettingsRejectsInvalidInterval() {
        SynchronizationSettingsUpdateRequest invalid = SynchronizationSettingsUpdateRequest.builder()
                .platforms(Map.of("LEETCODE", PlatformScheduleSettingsUpdate.builder()
                        .intervalMinutes(15) // below 30
                        .build()))
                .build();

        assertThrows(ValidationException.class, () -> settingsController.updateSettings(invalid));
    }

    @Test
    @DisplayName("GET /api/sync/status exposes enhanced scheduling fields while remaining strictly read-only")
    void testEnhancedStatusIsReadOnly() {
        long initialAccounts = accountRepo.count();
        long initialSnapshots = snapshotRepo.count();
        long initialLogs = syncLogRepo.count();

        ResponseEntity<SynchronizationStatusResponse> res = syncController.getStatus();
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());

        SynchronizationStatusResponse body = res.getBody();
        assertNotNull(body);
        assertNotNull(body.getGeneratedAtFormatted(), "Asia/Kolkata presentation timestamp must be populated");
        assertNotNull(body.getQueuedPlatforms());

        PlatformSyncStatusDto lc = body.getPlatforms().get("LEETCODE");
        assertNotNull(lc);
        assertNotNull(lc.getState());
        assertEquals(60, lc.getIntervalMinutes());
        assertTrue(lc.isSchedulingEnabled());

        // Zero mutations verified
        assertEquals(initialAccounts, accountRepo.count());
        assertEquals(initialSnapshots, snapshotRepo.count());
        assertEquals(initialLogs, syncLogRepo.count());
    }

    @Test
    @DisplayName("Public POST /api/sync strictly forces trigger to MANUAL even if client supplies SCHEDULED")
    void testPublicPostSyncForcesManualTrigger() {
        SynchronizationRequest req = SynchronizationRequest.builder()
                .platform("LEETCODE")
                .trigger(SynchronizationTrigger.SCHEDULED) // Client attempts internal trigger spoofing
                .build();

        ResponseEntity<?> res = syncController.triggerSync(req);
        assertNotNull(res);
        assertEquals(200, res.getStatusCode().value());

        assertTrue(res.getBody() instanceof SynchronizationResult);
        SynchronizationResult result = (SynchronizationResult) res.getBody();
        assertEquals(SynchronizationTrigger.MANUAL, result.getTrigger(), "Public endpoint must strictly enforce MANUAL trigger");
    }
}
