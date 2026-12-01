package com.projectx.backend.controller;

import tools.jackson.databind.ObjectMapper;
import com.projectx.backend.dto.LeetCodeImportRequest;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.service.LeetCodeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class LeetCodeControllerTest {

    @Autowired
    private LeetCodeController controller;

    @Autowired
    private LeetCodeService leetCodeService;

    @BeforeEach
    void cleanState() {
        leetCodeService.resetToSample();
    }

    @org.junit.jupiter.api.AfterAll
    static void restoreConfig() {
        java.nio.file.Path configPath = java.nio.file.Path.of("data", "leetcode-config.json");
        java.nio.file.Path recovery = java.nio.file.Path.of("data", "leetcode-config.json.recovery.bak");
        if (java.nio.file.Files.exists(recovery)) {
            try {
                java.nio.file.Files.copy(recovery, configPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {}
        }
    }

    @Test
    void testGetStatsReturnsSampleByDefault() {
        ResponseEntity<LeetCodeStats> response = controller.getStats();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(DataProvenance.SAMPLE, response.getBody().getProvenance());
    }

    @Test
    void testImportStatsEndpoint() {
        LeetCodeImportRequest req = LeetCodeImportRequest.builder()
                .username("personal_handle")
                .solved(520)
                .easySolved(200)
                .mediumSolved(250)
                .hardSolved(70)
                .ranking(8500)
                .build();

        ResponseEntity<LeetCodeStats> response = controller.importStats(req);
        assertNotNull(response.getBody());
        assertEquals("personal_handle", response.getBody().getUsername());
        assertEquals(520, response.getBody().getSolved());
        assertEquals(DataProvenance.IMPORTED, response.getBody().getProvenance());
    }

    @Test
    void testResetEndpoint() {
        ResponseEntity<Map<String, String>> res = controller.resetConfig();
        assertEquals(200, res.getStatusCode().value());
        assertTrue(res.getBody().containsKey("message"));
    }
}
