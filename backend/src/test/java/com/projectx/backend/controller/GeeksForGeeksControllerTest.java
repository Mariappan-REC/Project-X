package com.projectx.backend.controller;

import com.projectx.backend.dto.GeeksForGeeksConfig;
import com.projectx.backend.dto.GeeksForGeeksImportRequest;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.service.GeeksForGeeksService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class GeeksForGeeksControllerTest {

    @Autowired
    private GeeksForGeeksController controller;

    @Autowired
    private GeeksForGeeksService geeksForGeeksService;

    @BeforeEach
    void cleanState() {
        geeksForGeeksService.resetToSample();
    }

    @org.junit.jupiter.api.AfterAll
    static void restoreConfig() {
        java.nio.file.Path configPath = java.nio.file.Path.of("data", "gfg-config.json");
        java.nio.file.Path recovery = java.nio.file.Path.of("data", "gfg-config.json.recovery.bak");
        if (java.nio.file.Files.exists(recovery)) {
            try {
                java.nio.file.Files.copy(recovery, configPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {}
        }
    }

    @Test
    void testGetStatsReturnsSampleByDefault() {
        ResponseEntity<GeeksForGeeksStats> response = controller.getStats();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(DataProvenance.SAMPLE, response.getBody().getProvenance());
        assertEquals("user_projectx", response.getBody().getUsername());
        assertEquals(320, response.getBody().getSolved());
    }

    @Test
    void testGetConfigReturnsNotConfiguredByDefault() {
        ResponseEntity<GeeksForGeeksConfig> response = controller.getConfig();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isConfigured());
    }

    @Test
    void testImportStatsEndpoint() {
        GeeksForGeeksImportRequest req = GeeksForGeeksImportRequest.builder()
                .username("controller_test_geek")
                .solved(150)
                .score(600)
                .monthlyScore(40)
                .schoolSolved(20)
                .basicSolved(40)
                .easySolved(50)
                .mediumSolved(30)
                .hardSolved(10)
                .institution("IIT Delhi")
                .instituteRank(8)
                .build();

        ResponseEntity<GeeksForGeeksStats> response = controller.importStats(req);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("controller_test_geek", response.getBody().getUsername());
        assertEquals(150, response.getBody().getSolved());
        assertEquals(DataProvenance.IMPORTED, response.getBody().getProvenance());
        assertEquals("IIT Delhi", response.getBody().getInstitution());
        assertEquals(8, response.getBody().getInstituteRank());
    }

    @Test
    void testRefreshAndSyncEndpoints() {
        ResponseEntity<GeeksForGeeksStats> refreshRes = controller.refreshStats();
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
