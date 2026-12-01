package com.projectx.backend.service;

import com.projectx.backend.dto.CodeChefConfig;
import com.projectx.backend.dto.CodeChefImportRequest;
import com.projectx.backend.dto.CodeChefRatingHistory;
import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.provider.CodeChefCommunityApiProvider;
import com.projectx.backend.provider.CodeChefManualImportProvider;
import com.projectx.backend.provider.CodeChefSampleDataProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CodeChefServiceTest {

    @TempDir
    Path tempDir;

    private CodeChefService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        Path testConfig = tempDir.resolve("codechef-config.json");
        Path testImport = tempDir.resolve("codechef-import.json");

        CodeChefCommunityApiProvider communityProvider = new CodeChefCommunityApiProvider(objectMapper);
        CodeChefManualImportProvider importProvider = new CodeChefManualImportProvider(objectMapper, testImport);
        CodeChefSampleDataProvider sampleProvider = new CodeChefSampleDataProvider();

        service = new CodeChefService(communityProvider, importProvider, sampleProvider, objectMapper, testConfig);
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
        assertEquals("tourist", CodeChefService.normalizeUsername("tourist"));
        // With leading @
        assertEquals("tourist", CodeChefService.normalizeUsername("@tourist"));
        // Full profile URL
        assertEquals("coder_cc", CodeChefService.normalizeUsername("https://www.codechef.com/users/coder_cc"));
        assertEquals("coder_cc", CodeChefService.normalizeUsername("https://www.codechef.com/users/coder_cc/"));
        assertEquals("coder_cc", CodeChefService.normalizeUsername("codechef.com/users/coder_cc"));
        // With whitespace
        assertEquals("clean_user", CodeChefService.normalizeUsername("   clean_user/   "));

        // Invalid inputs
        assertThrows(ValidationException.class, () -> CodeChefService.normalizeUsername(""));
        assertThrows(ValidationException.class, () -> CodeChefService.normalizeUsername("   "));
        assertThrows(ValidationException.class, () -> CodeChefService.normalizeUsername("invalid user with spaces"));
        assertThrows(ValidationException.class, () -> CodeChefService.normalizeUsername("user*#$"));
    }

    @Test
    void testSampleDataDefaults() {
        CodeChefStats stats = service.getStats();
        assertNotNull(stats);
        assertEquals("user_projectx", stats.getUsername());
        assertEquals(180, stats.getSolved());
        assertEquals(1680, stats.getRating());
        assertEquals(1740, stats.getMaxRating());
        assertEquals("3★", stats.getStars());
        assertEquals("Div 2", stats.getDivision());
        assertEquals(9420, stats.getGlobalRank());
        assertEquals(2150, stats.getCountryRank());
        assertEquals(14, stats.getTotalContests());
        assertEquals(DataProvenance.SAMPLE, stats.getProvenance());

        // Verify difficulty breakdown
        assertNotNull(stats.getByDifficulty());
        assertEquals(35, stats.getByDifficulty().get("School"));
        assertEquals(65, stats.getByDifficulty().get("Easy"));
        assertEquals(55, stats.getByDifficulty().get("Medium"));
        assertEquals(25, stats.getByDifficulty().get("Hard"));

        // Verify rating history
        assertNotNull(stats.getRatingHistory());
        assertEquals(5, stats.getRatingHistory().size());
        assertEquals("Starters 125 Division 2", stats.getRatingHistory().get(4).getContestName());
        assertEquals(1680, stats.getRatingHistory().get(4).getRating());

        // Verify activity and badges
        assertNotNull(stats.getSubmissionCalendar());
        assertTrue(stats.getTotalActiveDays() > 0);
        assertNotNull(stats.getBadges());
        assertEquals(2, stats.getBadges().size());
    }

    @Test
    void testManualImport() {
        Map<String, Integer> diffMap = new LinkedHashMap<>();
        diffMap.put("500", 20);
        diffMap.put("1000", 40);
        diffMap.put("1500", 30);

        List<CodeChefRatingHistory> history = List.of(
                CodeChefRatingHistory.builder()
                        .contestName("Starters 99")
                        .rating(1550)
                        .rank(1200)
                        .date("2024-08-10")
                        .build()
        );

        CodeChefImportRequest req = CodeChefImportRequest.builder()
                .username("imported_chef")
                .displayName("Imported Master")
                .rating(1750)
                .maxRating(1820)
                .stars("3★")
                .division("Div 2")
                .globalRank(5400)
                .countryRank(1100)
                .totalContests(8)
                .solved(90)
                .practiceSolved(60)
                .contestSolved(30)
                .byDifficulty(diffMap)
                .ratingHistory(history)
                .institution("IIT Madras")
                .country("India")
                .build();

        CodeChefStats imported = service.importStats(req);
        assertNotNull(imported);
        assertEquals("imported_chef", imported.getUsername());
        assertEquals("Imported Master", imported.getDisplayName());
        assertEquals(1750, imported.getRating());
        assertEquals(1820, imported.getMaxRating());
        assertEquals("3★", imported.getStars());
        assertEquals("Div 2", imported.getDivision());
        assertEquals(5400, imported.getGlobalRank());
        assertEquals(90, imported.getSolved());
        assertEquals(8, imported.getTotalContests());
        assertEquals("IIT Madras", imported.getInstitution());
        assertEquals(DataProvenance.IMPORTED, imported.getProvenance());

        // Verify config reflects imported user
        CodeChefConfig config = service.getConfig();
        assertTrue(config.isConfigured());
        assertEquals("imported_chef", config.getUsername());
        assertEquals(DataProvenance.IMPORTED, config.getProvenance());
    }

    @Test
    void testResetToSample() {
        CodeChefImportRequest req = CodeChefImportRequest.builder()
                .username("temp_chef")
                .rating(1500)
                .solved(50)
                .build();

        service.importStats(req);
        assertEquals("temp_chef", service.getConfig().getUsername());

        service.resetToSample();
        CodeChefConfig config = service.getConfig();
        assertFalse(config.isConfigured());
        assertEquals("", config.getUsername());

        CodeChefStats stats = service.getStats();
        assertEquals(DataProvenance.SAMPLE, stats.getProvenance());
        assertEquals("user_projectx", stats.getUsername());
        assertEquals(180, stats.getSolved());
    }
}
