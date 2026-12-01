package com.projectx.backend.migration.service;

import com.projectx.backend.model.DataProvenance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationValidationServiceTest {

    private final MigrationValidationService service = new MigrationValidationService();

    @Test
    @DisplayName("Validates personal account matching configured and cached usernames")
    void testValidPersonalAccount() {
        assertTrue(service.isValidPersonalAccount("LEETCODE", "coder_lc", "coder_lc"));
        assertTrue(service.isValidPersonalAccount("GEEKSFORGEEKS", "coder_gfg", "coder_gfg"));
        assertTrue(service.isValidPersonalAccount("CODECHEF", "coder_cc", "coder_cc"));
    }

    @Test
    @DisplayName("Rejects sample data usernames")
    void testRejectsSampleUsernames() {
        assertFalse(service.isValidPersonalAccount("LEETCODE", "user_projectx", "user_projectx"));
        assertFalse(service.isValidPersonalAccount("LEETCODE", "sample", "sample"));
        assertFalse(service.isValidPersonalAccount("LEETCODE", "test_user", "test_user"));
    }

    @Test
    @DisplayName("Rejects username mismatches between configuration and cache")
    void testRejectsUsernameMismatch() {
        assertFalse(service.isValidPersonalAccount("LEETCODE", "coder_lc", "different_user"));
    }

    @Test
    @DisplayName("Validates observation timestamp and non-sample provenance")
    void testObservationValidation() {
        assertTrue(service.isValidObservation("2026-11-27T13:05:20.631661500Z", DataProvenance.LIVE));
        assertTrue(service.isValidObservation("2026-11-27T10:55:27.686924200Z", DataProvenance.IMPORTED));

        // Rejects SAMPLE provenance
        assertFalse(service.isValidObservation("2026-11-27T13:05:20.631661500Z", DataProvenance.SAMPLE));

        // Rejects missing or invalid timestamp
        assertFalse(service.isValidObservation(null, DataProvenance.LIVE));
        assertFalse(service.isValidObservation("invalid-date-format", DataProvenance.LIVE));
    }
}
