package com.projectx.backend.service;

import com.projectx.backend.dto.GeeksForGeeksConfig;
import com.projectx.backend.dto.GeeksForGeeksImportRequest;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.provider.GeeksForGeeksCommunityApiProvider;
import com.projectx.backend.provider.GeeksForGeeksManualImportProvider;
import com.projectx.backend.provider.GeeksForGeeksSampleDataProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GeeksForGeeksServiceTest {

    @TempDir
    Path tempDir;

    private GeeksForGeeksService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        Path testConfig = tempDir.resolve("gfg-config.json");
        Path testImport = tempDir.resolve("gfg-import.json");

        GeeksForGeeksCommunityApiProvider communityProvider = new GeeksForGeeksCommunityApiProvider(objectMapper);
        GeeksForGeeksManualImportProvider importProvider = new GeeksForGeeksManualImportProvider(objectMapper, testImport);
        GeeksForGeeksSampleDataProvider sampleProvider = new GeeksForGeeksSampleDataProvider();

        service = new GeeksForGeeksService(communityProvider, importProvider, sampleProvider, objectMapper, testConfig);
    }

    @AfterEach
    void tearDown() {
        if (service != null) {
            service.resetToSample();
        }
    }

    @Test
    void testUsernameNormalization() {
        // Bare username
        assertEquals("coder_geek", GeeksForGeeksService.normalizeUsername("coder_geek"));
        // With leading @
        assertEquals("coder_geek", GeeksForGeeksService.normalizeUsername("@coder_geek"));
        // Full profile URL www user
        assertEquals("coder_gfg_alt", GeeksForGeeksService.normalizeUsername("https://www.geeksforgeeks.org/user/coder_gfg_alt/"));
        // Full profile URL profile endpoint
        assertEquals("coder_gfg", GeeksForGeeksService.normalizeUsername("https://www.geeksforgeeks.org/profile/coder_gfg"));
        assertEquals("coder_gfg", GeeksForGeeksService.normalizeUsername("https://geeksforgeeks.org/profile/coder_gfg/"));
        // Full profile URL auth
        assertEquals("test_coder", GeeksForGeeksService.normalizeUsername("https://auth.geeksforgeeks.org/user/test_coder"));
        // Practice domain
        assertEquals("student_geek", GeeksForGeeksService.normalizeUsername("practice.geeksforgeeks.org/user/student_geek/"));
        // With whitespace
        assertEquals("clean_user", GeeksForGeeksService.normalizeUsername("   clean_user/   "));

        // Invalid inputs
        assertThrows(ValidationException.class, () -> GeeksForGeeksService.normalizeUsername(""));
        assertThrows(ValidationException.class, () -> GeeksForGeeksService.normalizeUsername("   "));
        assertThrows(ValidationException.class, () -> GeeksForGeeksService.normalizeUsername("invalid user with spaces"));
        assertThrows(ValidationException.class, () -> GeeksForGeeksService.normalizeUsername("user*#$"));
    }

    @Test
    void testSampleDataDefaults() {
        GeeksForGeeksStats stats = service.getStats();
        assertNotNull(stats);
        assertEquals("user_projectx", stats.getUsername());
        assertEquals(320, stats.getSolved());
        assertEquals(1450, stats.getScore());
        assertEquals(85, stats.getMonthlyScore());
        assertEquals(DataProvenance.SAMPLE, stats.getProvenance());

        // Verify difficulty breakdown matches total (45 + 85 + 110 + 65 + 15 = 320)
        assertEquals(45, stats.getSchoolSolved());
        assertEquals(85, stats.getBasicSolved());
        assertEquals(110, stats.getEasySolved());
        assertEquals(65, stats.getMediumSolved());
        assertEquals(15, stats.getHardSolved());

        int difficultySum = stats.getSchoolSolved() + stats.getBasicSolved() + stats.getEasySolved()
                + stats.getMediumSolved() + stats.getHardSolved();
        assertEquals(stats.getSolved(), difficultySum);

        // Verify activity and badges
        assertNotNull(stats.getSubmissionCalendar());
        assertTrue(stats.getSubmissionCalendar().size() > 50);
        assertTrue(stats.getTotalActiveDays() > 0);
        assertNotNull(stats.getBadges());
        assertEquals(3, stats.getBadges().size());
    }

    @Test
    void testManualImportWithDifficultyCalculation() {
        // If solved is 0, service should calculate sum from difficulties: 10 + 20 + 30 + 15 + 5 = 80
        GeeksForGeeksImportRequest req = GeeksForGeeksImportRequest.builder()
                .username("imported_geek")
                .schoolSolved(10)
                .basicSolved(20)
                .easySolved(30)
                .mediumSolved(15)
                .hardSolved(5)
                .score(350)
                .monthlyScore(25)
                .instituteRank(5)
                .institution("National Institute of Technology")
                .build();

        GeeksForGeeksStats imported = service.importStats(req);
        assertNotNull(imported);
        assertEquals("imported_geek", imported.getUsername());
        assertEquals(80, imported.getSolved());
        assertEquals(350, imported.getScore());
        assertEquals(25, imported.getMonthlyScore());
        assertEquals(5, imported.getInstituteRank());
        assertEquals("National Institute of Technology", imported.getInstitution());
        assertEquals(DataProvenance.IMPORTED, imported.getProvenance());

        // Verify config reflects imported user
        GeeksForGeeksConfig config = service.getConfig();
        assertTrue(config.isConfigured());
        assertEquals("imported_geek", config.getUsername());
        assertEquals(DataProvenance.IMPORTED, config.getProvenance());
    }

    @Test
    void testStreakCalculationFromImportedTimestamps() {
        Map<String, Integer> calendar = new LinkedHashMap<>();
        long base = 1775088000L;
        // 4 consecutive days
        for (int i = 0; i < 4; i++) {
            calendar.put(String.valueOf(base + (i * 86400L)), 3);
        }

        GeeksForGeeksImportRequest req = GeeksForGeeksImportRequest.builder()
                .username("streak_geek")
                .solved(12)
                .submissionCalendar(calendar)
                .build();

        GeeksForGeeksStats stats = service.importStats(req);
        assertNotNull(stats);
        assertEquals(4, stats.getMaxStreak());
        assertEquals(4, stats.getTotalActiveDays());
    }

    @Test
    void testResetToSample() {
        GeeksForGeeksImportRequest req = GeeksForGeeksImportRequest.builder()
                .username("temp_geek")
                .solved(50)
                .build();

        service.importStats(req);
        assertEquals("temp_geek", service.getConfig().getUsername());

        service.resetToSample();
        GeeksForGeeksConfig config = service.getConfig();
        assertFalse(config.isConfigured());
        assertEquals("", config.getUsername());

        GeeksForGeeksStats stats = service.getStats();
        assertEquals(DataProvenance.SAMPLE, stats.getProvenance());
        assertEquals("user_projectx", stats.getUsername());
    }
}
