package com.projectx.backend.controller;

import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.repository.SyncLogRepository;
import com.projectx.backend.sync.dto.SynchronizationRequest;
import com.projectx.backend.sync.dto.SynchronizationResult;
import com.projectx.backend.sync.dto.SynchronizationStatusResponse;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class SynchronizationControllerIntegrationTest {

    @Autowired
    private SynchronizationController synchronizationController;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    @Autowired
    private SyncLogRepository syncLogRepo;

    @Autowired
    private com.projectx.backend.sync.service.SynchronizationSettingsService settingsService;

    @org.junit.jupiter.api.BeforeEach
    void resetSettings() {
        if (settingsService != null) {
            settingsService.updateSettings(com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest.builder()
                    .globalEnabled(false)
                    .build());
        }
    }

    @org.junit.jupiter.api.AfterAll
    static void restoreSettingsFile() {
        java.nio.file.Path p = java.nio.file.Path.of("data/sync-settings.json");
        try {
            java.nio.file.Files.deleteIfExists(p);
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("GET /api/sync/status is strictly read-only and returns valid coordination state")
    void testGetStatusIsReadOnly() {
        long initialAccounts = accountRepo.count();
        long initialSnapshots = snapshotRepo.count();
        long initialLogs = syncLogRepo.count();

        ResponseEntity<SynchronizationStatusResponse> response = synchronizationController.getStatus();

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        SynchronizationStatusResponse body = response.getBody();
        assertNotNull(body);
        assertEquals("IDLE", body.getOverallStatus());
        assertFalse(body.isSchedulingEnabled(), "Scheduling must be strictly disabled during Phase 10.1");
        assertNotNull(body.getActiveLocks());
        assertTrue(body.getActiveLocks().isEmpty(), "No locks should be active when idle");
        assertNotNull(body.getPlatforms());
        assertTrue(body.getPlatforms().containsKey("LEETCODE"));
        assertTrue(body.getPlatforms().containsKey("GEEKSFORGEEKS"));
        assertTrue(body.getPlatforms().containsKey("CODECHEF"));

        // Strictly verify zero database modifications
        assertEquals(initialAccounts, accountRepo.count(), "Account records must remain immutable on status check");
        assertEquals(initialSnapshots, snapshotRepo.count(), "Snapshot records must remain immutable on status check");
        assertEquals(initialLogs, syncLogRepo.count(), "Sync logs must remain immutable on status check");
    }

    @Test
    @DisplayName("POST /api/sync with platform=ALL triggers coordinated multi-platform sync")
    void testPostSyncAll() {
        SynchronizationRequest req = SynchronizationRequest.builder()
                .platform("ALL")
                .trigger(SynchronizationTrigger.MANUAL)
                .build();

        ResponseEntity<?> response = synchronizationController.triggerSync(req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        assertTrue(response.getBody() instanceof Map);
        @SuppressWarnings("unchecked")
        Map<String, SynchronizationResult> results = (Map<String, SynchronizationResult>) response.getBody();

        assertEquals(3, results.size());
        assertTrue(results.containsKey("LEETCODE"));
        assertTrue(results.containsKey("GEEKSFORGEEKS"));
        assertTrue(results.containsKey("CODECHEF"));
    }

    @Test
    @DisplayName("POST /api/sync with single platform returns valid SynchronizationResult")
    void testPostSyncSinglePlatform() {
        SynchronizationRequest req = SynchronizationRequest.builder()
                .platform("LEETCODE")
                .trigger(SynchronizationTrigger.MANUAL)
                .build();

        ResponseEntity<?> response = synchronizationController.triggerSync(req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        assertTrue(response.getBody() instanceof SynchronizationResult);
        SynchronizationResult result = (SynchronizationResult) response.getBody();
        assertEquals("LEETCODE", result.getPlatform());
        assertEquals(SynchronizationTrigger.MANUAL, result.getTrigger());
        assertNotNull(result.getStatus());
    }
}
