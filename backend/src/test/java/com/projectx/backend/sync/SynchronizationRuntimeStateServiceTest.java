package com.projectx.backend.sync;

import tools.jackson.databind.ObjectMapper;
import com.projectx.backend.sync.model.PlatformRetryState;
import com.projectx.backend.sync.model.SynchronizationFailureCategory;
import com.projectx.backend.sync.service.SynchronizationRuntimeStateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class SynchronizationRuntimeStateServiceTest {

    private ObjectMapper objectMapper;
    private Clock fixedClock;
    private Instant fixedNow;

    @TempDir
    Path tempDir;

    private Path stateFile;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        fixedNow = Instant.parse("2026-11-29T11:00:00Z");
        fixedClock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        stateFile = tempDir.resolve("sync-runtime-state.json");
    }

    @Test
    @DisplayName("Saves platform retry state atomically and reloads it cleanly")
    void testSaveAndLoadRuntimeState() {
        SynchronizationRuntimeStateService service1 = new SynchronizationRuntimeStateService(objectMapper, fixedClock, stateFile);
        service1.init();

        service1.updatePlatformRetryState("LEETCODE", state -> {
            state.setUsername("coder_lc");
            state.setConsecutiveFailures(1);
            state.setCurrentRetryAttempt(1);
            state.setRemainingBudget(1);
            state.setLastFailureCategory(SynchronizationFailureCategory.READ_TIMEOUT);
            state.setNextRetryPermittedAt(fixedNow.plusSeconds(300));
        });

        assertTrue(Files.exists(stateFile), "Runtime state file must be written to disk");

        // Simulate backend restart by creating a second service instance pointing to same file
        SynchronizationRuntimeStateService service2 = new SynchronizationRuntimeStateService(objectMapper, fixedClock, stateFile);
        service2.init();

        PlatformRetryState reloaded = service2.getPlatformRetryState("LEETCODE");
        assertNotNull(reloaded);
        assertEquals("coder_lc", reloaded.getUsername());
        assertEquals(1, reloaded.getConsecutiveFailures());
        assertEquals(1, reloaded.getCurrentRetryAttempt());
        assertEquals(1, reloaded.getRemainingBudget());
        assertEquals(SynchronizationFailureCategory.READ_TIMEOUT, reloaded.getLastFailureCategory());
        assertEquals(fixedNow.plusSeconds(300), reloaded.getNextRetryPermittedAt());
    }

    @Test
    @DisplayName("Restart cannot reset an active provider cooldown restriction")
    void testCooldownSurvivesRestart() {
        SynchronizationRuntimeStateService service1 = new SynchronizationRuntimeStateService(objectMapper, fixedClock, stateFile);
        service1.init();

        Instant cooldownUntil = fixedNow.plusSeconds(1800); // 30 minutes in future
        service1.updatePlatformRetryState("GEEKSFORGEEKS", state -> {
            state.setUsername("coder_gfg");
            state.setCooldownExpiresAt(cooldownUntil);
            state.setLastFailureCategory(SynchronizationFailureCategory.RATE_LIMITED);
        });

        // Restart simulation
        SynchronizationRuntimeStateService service2 = new SynchronizationRuntimeStateService(objectMapper, fixedClock, stateFile);
        service2.init();

        PlatformRetryState reloaded = service2.getPlatformRetryState("GEEKSFORGEEKS");
        assertNotNull(reloaded);
        assertEquals(cooldownUntil, reloaded.getCooldownExpiresAt());
        assertTrue(reloaded.isInCooldown(fixedNow), "Active cooldown must remain in effect after restart");
        assertTrue(reloaded.isInCooldown(fixedNow.plusSeconds(900)));
        assertFalse(reloaded.isInCooldown(fixedNow.plusSeconds(1801)), "Cooldown should expire after reaching target timestamp");
    }

    @Test
    @DisplayName("Account switching invalidates pending retry state")
    void testAccountSwitchInvalidation() {
        SynchronizationRuntimeStateService service = new SynchronizationRuntimeStateService(objectMapper, fixedClock, stateFile);
        service.init();

        service.updatePlatformRetryState("CODECHEF", state -> {
            state.setUsername("old_user");
            state.setConsecutiveFailures(2);
            state.setCurrentRetryAttempt(2);
            state.setRemainingBudget(0);
            state.setNextRetryPermittedAt(fixedNow.plusSeconds(600));
            state.setCooldownExpiresAt(fixedNow.plusSeconds(1200));
        });

        PlatformRetryState state = service.getPlatformRetryState("CODECHEF");
        assertEquals("old_user", state.getUsername());
        assertEquals(2, state.getConsecutiveFailures());

        // Simulate account switch to new username
        service.updatePlatformRetryState("CODECHEF", s -> s.invalidateOnAccountSwitch("new_user", 2));

        PlatformRetryState updated = service.getPlatformRetryState("CODECHEF");
        assertEquals("new_user", updated.getUsername());
        assertEquals(0, updated.getConsecutiveFailures());
        assertEquals(0, updated.getCurrentRetryAttempt());
        assertEquals(2, updated.getRemainingBudget());
        assertNull(updated.getNextRetryPermittedAt());
        // Provider-wide cooldown must be preserved across account switches
        assertEquals(fixedNow.plusSeconds(1200), updated.getCooldownExpiresAt());
    }

    @Test
    @DisplayName("Corrupt runtime state file falls back conservatively to clean defaults")
    void testCorruptStateFileFallback() throws IOException {
        Files.createDirectories(tempDir);
        Files.writeString(stateFile, "{ invalid json content !!!");

        SynchronizationRuntimeStateService service = new SynchronizationRuntimeStateService(objectMapper, fixedClock, stateFile);
        service.init(); // Must not throw exception

        for (String platform : SynchronizationRuntimeStateService.SUPPORTED_PLATFORMS) {
            PlatformRetryState state = service.getPlatformRetryState(platform);
            assertNotNull(state);
            assertEquals(0, state.getConsecutiveFailures());
            assertNull(state.getCooldownExpiresAt());
        }
    }
}
