package com.projectx.backend.service;

import com.projectx.backend.dto.LeetCodeConfig;
import com.projectx.backend.dto.LeetCodeImportRequest;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.provider.LeetCodeManualImportProvider;
import com.projectx.backend.provider.LeetCodePublicGraphQLProvider;
import com.projectx.backend.provider.LeetCodeSampleDataProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LeetCodeServiceTest {

    @TempDir
    Path tempDir;

    private LeetCodeService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        Path testConfig = tempDir.resolve("leetcode-config.json");
        Path testImport = tempDir.resolve("leetcode-import.json");

        LeetCodePublicGraphQLProvider liveProvider = new LeetCodePublicGraphQLProvider(objectMapper);
        LeetCodeManualImportProvider importProvider = new LeetCodeManualImportProvider(objectMapper, testImport);
        LeetCodeSampleDataProvider sampleProvider = new LeetCodeSampleDataProvider();

        service = new LeetCodeService(liveProvider, importProvider, sampleProvider, objectMapper, testConfig);
    }

    @AfterEach
    void tearDown() {
        if (service != null) {
            service.resetToSample();
        }
    }

    @Test
    void testInitialSampleStats() {
        LeetCodeStats stats = service.getStats();
        assertNotNull(stats);
        assertEquals("user_projectx", stats.getUsername());
        assertEquals(450, stats.getSolved());
        assertEquals(DataProvenance.SAMPLE, stats.getProvenance());
        assertNotNull(stats.getProfileUrl());

        // Verify acceptance rate and calendar in sample mode
        assertNotNull(stats.getAcceptanceRate());
        assertEquals(67.07, stats.getAcceptanceRate(), 0.01);
        assertNotNull(stats.getSubmissionCalendar());
        assertTrue(stats.getSubmissionCalendar().size() > 50);
        assertNotNull(stats.getTotalActiveDays());
    }

    @Test
    void testAcceptanceRateCalculatedFromSubmissionsNotUniqueSolved() {
        // Test case: 337 unique solved, but 551 accepted submissions out of 784 total submissions
        // Expected: 551 / 784 * 100 = 70.28% (NOT 337 / 784 = 42.98%)
        LeetCodeImportRequest req = LeetCodeImportRequest.builder()
                .username("test_acc_rate")
                .solved(337)
                .acceptedSubmissions(551)
                .totalSubmissions(784)
                .build();

        LeetCodeStats imported = service.importStats(req);
        assertNotNull(imported.getAcceptanceRate());
        assertEquals(70.28, imported.getAcceptanceRate(), 0.01);
        assertEquals(551, imported.getAcceptedSubmissions());
        assertEquals(784, imported.getTotalSubmissions());
        assertEquals(337, imported.getSolved());
    }

    @Test
    void testZeroOrMissingSubmissionsHandledGracefully() {
        LeetCodeImportRequest req = LeetCodeImportRequest.builder()
                .username("test_zero_sub")
                .solved(0)
                .totalSubmissions(0)
                .build();

        LeetCodeStats imported = service.importStats(req);
        assertNull(imported.getAcceptanceRate());
    }

    @Test
    void testStreakCalculationFromCalendarTimestamps() {
        // Build 5 consecutive active days (86400 seconds apart)
        Map<String, Integer> calendar = new LinkedHashMap<>();
        long baseTs = 1775088000L;
        for (int i = 0; i < 5; i++) {
            calendar.put(String.valueOf(baseTs + (i * 86400L)), 2);
        }
        // Skip 2 days, then 3 consecutive days
        long gapTs = baseTs + (7 * 86400L);
        for (int i = 0; i < 3; i++) {
            calendar.put(String.valueOf(gapTs + (i * 86400L)), 1);
        }

        int maxStreak = LeetCodePublicGraphQLProvider.calculateMaxStreakFromTimestamps(calendar);
        assertEquals(5, maxStreak);
    }

    @Test
    void testConfigValidationRejectsInvalidUsername() {
        assertThrows(ValidationException.class, () -> service.updateConfig(""));
        assertThrows(ValidationException.class, () -> service.updateConfig("a")); // too short
        assertThrows(ValidationException.class, () -> service.updateConfig("user@with$ymbols!"));
    }

    @Test
    void testManualImport() {
        LeetCodeImportRequest importReq = LeetCodeImportRequest.builder()
                .username("test_coder")
                .solved(350)
                .easySolved(150)
                .mediumSolved(150)
                .hardSolved(50)
                .ranking(12000)
                .contestRating(1720.5)
                .acceptedSubmissions(420)
                .totalSubmissions(600)
                .build();

        LeetCodeStats imported = service.importStats(importReq);

        assertNotNull(imported);
        assertEquals("test_coder", imported.getUsername());
        assertEquals(350, imported.getSolved());
        assertEquals(70.0, imported.getAcceptanceRate(), 0.01);
        assertEquals(DataProvenance.IMPORTED, imported.getProvenance());

        // Verify config reflects imported user
        LeetCodeConfig config = service.getConfig();
        assertTrue(config.isConfigured());
        assertEquals("test_coder", config.getUsername());
    }

    @Test
    void testResetToSample() {
        LeetCodeImportRequest importReq = LeetCodeImportRequest.builder()
                .username("temp_user")
                .solved(100)
                .build();
        service.importStats(importReq);

        service.resetToSample();
        LeetCodeStats stats = service.getStats();
        assertEquals(DataProvenance.SAMPLE, stats.getProvenance());
        assertEquals("user_projectx", stats.getUsername());
    }
}
