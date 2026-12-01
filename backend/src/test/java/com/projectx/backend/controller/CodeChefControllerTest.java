package com.projectx.backend.controller;

import com.projectx.backend.dto.CodeChefConfig;
import com.projectx.backend.dto.CodeChefImportRequest;
import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.service.CodeChefService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CodeChefControllerTest {

    @Autowired
    private CodeChefController controller;

    @Autowired
    private CodeChefService codeChefService;

    @BeforeEach
    void cleanState() {
        codeChefService.resetToSample();
    }

    @org.junit.jupiter.api.AfterAll
    static void restoreConfig() {
        java.nio.file.Path configPath = java.nio.file.Path.of("data", "codechef-config.json");
        java.nio.file.Path recovery = java.nio.file.Path.of("data", "codechef-config.json.recovery.bak");
        if (java.nio.file.Files.exists(recovery)) {
            try {
                java.nio.file.Files.copy(recovery, configPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {}
        }
    }

    @Test
    void testGetStatsReturnsSampleByDefault() {
        ResponseEntity<CodeChefStats> response = controller.getStats();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(DataProvenance.SAMPLE, response.getBody().getProvenance());
        assertEquals("user_projectx", response.getBody().getUsername());
        assertEquals(180, response.getBody().getSolved());
        assertEquals(1680, response.getBody().getRating());
        assertEquals("3★", response.getBody().getStars());
    }

    @Test
    void testGetConfigReturnsNotConfiguredByDefault() {
        ResponseEntity<CodeChefConfig> response = controller.getConfig();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isConfigured());
    }

    @Test
    void testImportStatsEndpoint() {
        CodeChefImportRequest req = CodeChefImportRequest.builder()
                .username("controller_test_chef")
                .solved(110)
                .rating(1550)
                .maxRating(1620)
                .stars("2★")
                .division("Div 3")
                .globalRank(12400)
                .institution("NIT Trichy")
                .build();

        ResponseEntity<CodeChefStats> response = controller.importStats(req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("controller_test_chef", response.getBody().getUsername());
        assertEquals(110, response.getBody().getSolved());
        assertEquals(1550, response.getBody().getRating());
        assertEquals(DataProvenance.IMPORTED, response.getBody().getProvenance());
        assertEquals("NIT Trichy", response.getBody().getInstitution());
    }

    @Test
    void testRefreshAndSyncEndpoints() {
        ResponseEntity<CodeChefStats> refreshRes = controller.refreshStats();
        assertNotNull(refreshRes);
        assertEquals(200, refreshRes.getStatusCode().value());
    }

    @Test
    void testResetEndpoint() {
        ResponseEntity<Map<String, String>> res = controller.resetConfig();
        assertEquals(200, res.getStatusCode().value());
        assertTrue(res.getBody().containsKey("message"));
    }
}
