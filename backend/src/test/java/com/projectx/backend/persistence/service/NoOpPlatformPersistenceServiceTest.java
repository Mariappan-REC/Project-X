package com.projectx.backend.persistence.service;

import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.persistence.dto.PersistenceResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class NoOpPlatformPersistenceServiceTest {

    private final NoOpPlatformPersistenceService service = new NoOpPlatformPersistenceService();

    @Test
    @DisplayName("JSON-only fallback mode should return non-active status and 0 pending recovery")
    void testJsonOnlyFallbackBehavior() {
        assertFalse(service.isPersistenceActive());
        assertEquals(0, service.getPendingRecoveryCount());
        assertEquals(0, service.retryPendingRecovery());

        assertDoesNotThrow(() -> service.recordDeactivation("LEETCODE", "some_user"));
        assertDoesNotThrow(() -> service.recordSyncFailure("LEETCODE", "some_user", "PROVIDER", Instant.now(), "Error", false));
    }

    @Test
    @DisplayName("All persist methods in NoOp service should return jsonOnlyFallback PersistenceResult")
    void testPersistMethodsReturnFallback() {
        PersistenceResult lc = service.persistLeetCode(LeetCodeStats.builder().username("u").build(), Instant.now(), "PROV", false);
        assertTrue(lc.isSuccess());
        assertEquals("JSON-only mode active: persistence skipped by design", lc.getMessage());

        PersistenceResult gfg = service.persistGeeksForGeeks(GeeksForGeeksStats.builder().username("u").build(), Instant.now(), "PROV", false);
        assertTrue(gfg.isSuccess());
        assertEquals("JSON-only mode active: persistence skipped by design", gfg.getMessage());

        PersistenceResult cc = service.persistCodeChef(CodeChefStats.builder().username("u").build(), Instant.now(), "PROV", false);
        assertTrue(cc.isSuccess());
        assertEquals("JSON-only mode active: persistence skipped by design", cc.getMessage());
    }
}
