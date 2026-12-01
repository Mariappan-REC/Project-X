package com.projectx.backend.sync;

import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.sync.config.PlatformScheduleSettings;
import com.projectx.backend.sync.config.PlatformScheduleSettingsUpdate;
import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest;
import com.projectx.backend.sync.service.SynchronizationSettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class SynchronizationSettingsServiceTest {

    @TempDir
    Path tempDir;

    private Path settingsPath;
    private ObjectMapper objectMapper;
    private Clock fixedClock;
    private SynchronizationSettingsService service;

    @BeforeEach
    void setUp() {
        settingsPath = tempDir.resolve("sync-settings.json");
        objectMapper = new ObjectMapper();
        fixedClock = Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC);
        service = new SynchronizationSettingsService(objectMapper, fixedClock, settingsPath);
        service.init();
    }

    @Test
    @DisplayName("Default settings have global scheduling disabled and valid platform intervals")
    void testDefaultSettings() {
        SynchronizationSettings settings = service.getSettings();
        assertNotNull(settings);
        assertFalse(settings.isGlobalEnabled(), "Global scheduling must be disabled by default");
        assertFalse(settings.isStartupSyncEnabled(), "Startup sync must be disabled by default");
        assertNull(settings.getDiagnosticMessage());

        Map<String, PlatformScheduleSettings> platforms = settings.getPlatforms();
        assertEquals(3, platforms.size());

        PlatformScheduleSettings lc = platforms.get("LEETCODE");
        assertNotNull(lc);
        assertTrue(lc.isEnabled());
        assertEquals(60, lc.getIntervalMinutes());

        PlatformScheduleSettings gfg = platforms.get("GEEKSFORGEEKS");
        assertNotNull(gfg);
        assertTrue(gfg.isEnabled());
        assertEquals(120, gfg.getIntervalMinutes());

        PlatformScheduleSettings cc = platforms.get("CODECHEF");
        assertNotNull(cc);
        assertTrue(cc.isEnabled());
        assertEquals(120, cc.getIntervalMinutes());
    }

    @Test
    @DisplayName("Updating settings validates interval range (30-1440 minutes)")
    void testIntervalValidation() {
        // Interval below minimum (29 minutes)
        SynchronizationSettingsUpdateRequest tooLow = SynchronizationSettingsUpdateRequest.builder()
                .platforms(Map.of("LEETCODE", PlatformScheduleSettingsUpdate.builder().intervalMinutes(29).build()))
                .build();
        ValidationException exLow = assertThrows(ValidationException.class, () -> service.updateSettings(tooLow));
        assertTrue(exLow.getMessage().contains("between 30 and 1440 minutes"));

        // Interval above maximum (1441 minutes)
        SynchronizationSettingsUpdateRequest tooHigh = SynchronizationSettingsUpdateRequest.builder()
                .platforms(Map.of("CODECHEF", PlatformScheduleSettingsUpdate.builder().intervalMinutes(1441).build()))
                .build();
        ValidationException exHigh = assertThrows(ValidationException.class, () -> service.updateSettings(tooHigh));
        assertTrue(exHigh.getMessage().contains("between 30 and 1440 minutes"));
    }

    @Test
    @DisplayName("Updating settings rejects unsupported platforms")
    void testUnsupportedPlatformValidation() {
        SynchronizationSettingsUpdateRequest invalid = SynchronizationSettingsUpdateRequest.builder()
                .platforms(Map.of("HACKERRANK", PlatformScheduleSettingsUpdate.builder().intervalMinutes(60).build()))
                .build();
        ValidationException ex = assertThrows(ValidationException.class, () -> service.updateSettings(invalid));
        assertTrue(ex.getMessage().contains("Unsupported platform"));
    }

    @Test
    @DisplayName("Valid update is atomically persisted and reloaded across restarts")
    void testAtomicPersistenceAndReload() {
        SynchronizationSettingsUpdateRequest update = SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(true)
                .platforms(Map.of("LEETCODE", PlatformScheduleSettingsUpdate.builder()
                        .enabled(true)
                        .intervalMinutes(45)
                        .build()))
                .build();

        SynchronizationSettings updated = service.updateSettings(update);
        assertTrue(updated.isGlobalEnabled());
        assertEquals(45, updated.getPlatforms().get("LEETCODE").getIntervalMinutes());

        // Verify fresh service instance reads updated configuration
        SynchronizationSettingsService newInstance = new SynchronizationSettingsService(objectMapper, fixedClock, settingsPath);
        newInstance.init();
        SynchronizationSettings reloaded = newInstance.getSettings();

        assertTrue(reloaded.isGlobalEnabled());
        assertEquals(45, reloaded.getPlatforms().get("LEETCODE").getIntervalMinutes());
        assertEquals(120, reloaded.getPlatforms().get("GEEKSFORGEEKS").getIntervalMinutes());
    }

    @Test
    @DisplayName("Corrupt configuration falls back safely with scheduling disabled and diagnostic message")
    void testCorruptConfigurationFallback() throws IOException {
        // Overwrite file with malformed JSON
        Files.writeString(settingsPath, "{ corrupt json ... invalid content }");

        SynchronizationSettingsService fallbackService = new SynchronizationSettingsService(objectMapper, fixedClock, settingsPath);
        fallbackService.init();

        SynchronizationSettings fallback = fallbackService.getSettings();
        assertNotNull(fallback);
        assertFalse(fallback.isGlobalEnabled(), "Scheduling must remain disabled on corrupt config");
        assertNotNull(fallback.getDiagnosticMessage());
        assertTrue(fallback.getDiagnosticMessage().contains("corrupt or unreadable"));
        assertEquals(3, fallback.getPlatforms().size());
    }

    @Test
    @DisplayName("Settings update notifies registered change listeners")
    void testChangeListenerNotification() {
        AtomicBoolean notified = new AtomicBoolean(false);
        service.addChangeListener(settings -> notified.set(true));

        SynchronizationSettingsUpdateRequest update = SynchronizationSettingsUpdateRequest.builder()
                .globalEnabled(false)
                .build();
        service.updateSettings(update);

        assertTrue(notified.get());
    }
}
