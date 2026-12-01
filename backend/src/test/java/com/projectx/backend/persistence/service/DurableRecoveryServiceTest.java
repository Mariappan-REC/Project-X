package com.projectx.backend.persistence.service;

import tools.jackson.databind.ObjectMapper;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.persistence.dto.PendingObservationRecovery;
import com.projectx.backend.persistence.dto.PersistenceResult;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class DurableRecoveryServiceTest {

    @Autowired
    private MySqlPlatformPersistenceService persistenceService;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private ObjectMapper objectMapper;

    @TempDir
    Path tempRecoveryDir;

    @BeforeEach
    void setUp() {
        persistenceService.setRecoveryDirectory(tempRecoveryDir);
    }

    @Test
    @DisplayName("Durable recovery should persist unpersisted observations to disk and survive simulated restarts")
    void testDurableRecoveryLifecycleAndRestartSurvival() throws IOException {
        Instant originalSyncStart = Instant.parse("2026-11-28T04:00:00Z");
        Instant originalObservedAt = Instant.parse("2026-11-28T04:00:05Z");

        LeetCodeStats stats = LeetCodeStats.builder()
                .username("recovery_user")
                .solved(342)
                .easySolved(223)
                .mediumSolved(110)
                .hardSolved(9)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(originalObservedAt.toString())
                .submissionCalendar(Map.of("1769817600", 5))
                .build();

        // 1. Manually write a pending recovery file to simulate a DB failure that happened in a previous session
        String payloadJson = objectMapper.writeValueAsString(stats);
        PendingObservationRecovery pending = PendingObservationRecovery.builder()
                .id("1764300000_leetcode_recovery_user")
                .platform("LEETCODE")
                .username("recovery_user")
                .providerUsed("LEETCODE_GRAPHQL")
                .syncStart(originalSyncStart)
                .manualImport(false)
                .enqueuedAt(Instant.now())
                .payloadJson(payloadJson)
                .build();

        Path recoveryFile = tempRecoveryDir.resolve("pending_test.json");
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(recoveryFile.toFile(), pending);

        // 2. Verify file is on disk and getPendingRecoveryCount reads it
        assertTrue(Files.exists(recoveryFile));
        assertEquals(1, persistenceService.getPendingRecoveryCount());

        // 3. Retry recovery against DB
        int processed = persistenceService.retryPendingRecovery();
        assertEquals(1, processed, "Must process 1 pending recovery");

        // 4. Verify recovery file was deleted on success
        assertFalse(Files.exists(recoveryFile), "Recovery file must be removed after successful persistence");
        assertEquals(0, persistenceService.getPendingRecoveryCount());

        // 5. Verify account and snapshot exist in DB
        PlatformAccount acc = accountRepo.findByPlatformAndUsername("LEETCODE", "recovery_user").orElseThrow();
        assertTrue(acc.isActive());
        assertEquals("recovery_user", acc.getUsername());
    }

    @Test
    @DisplayName("Pending observations should recover automatically on subsequent live write without requiring restart")
    void testPendingRecoveryDrainsAutomaticallyOnSubsequentWriteWithoutRestart() throws IOException {
        LeetCodeStats pendingStats = LeetCodeStats.builder()
                .username("auto_recover_user")
                .solved(100)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(Instant.now().toString())
                .build();

        PendingObservationRecovery pending = PendingObservationRecovery.builder()
                .id("auto_recover_test")
                .platform("LEETCODE")
                .username("auto_recover_user")
                .providerUsed("LEETCODE_GRAPHQL")
                .syncStart(Instant.now())
                .manualImport(false)
                .enqueuedAt(Instant.now())
                .payloadJson(objectMapper.writeValueAsString(pendingStats))
                .build();

        Path recoveryFile = tempRecoveryDir.resolve("auto_recover.json");
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(recoveryFile.toFile(), pending);
        assertEquals(1, persistenceService.getPendingRecoveryCount());

        // Now trigger a new write for another user; the auto-drain should process the pending observation without application restart
        LeetCodeStats freshStats = LeetCodeStats.builder()
                .username("fresh_trigger_user")
                .solved(50)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(Instant.now().toString())
                .build();

        PersistenceResult res = persistenceService.persistLeetCode(freshStats, Instant.now(), "LEETCODE_GRAPHQL", false);
        assertTrue(res.isSuccess());

        // Verify pending queue was drained automatically
        assertEquals(0, persistenceService.getPendingRecoveryCount());
        assertFalse(Files.exists(recoveryFile));

        // Both accounts exist in DB
        assertTrue(accountRepo.findByPlatformAndUsername("LEETCODE", "auto_recover_user").isPresent());
        assertTrue(accountRepo.findByPlatformAndUsername("LEETCODE", "fresh_trigger_user").isPresent());
    }
}
