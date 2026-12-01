package com.projectx.backend.sync;

import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.sync.config.DailySnapshotPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

class DailySnapshotPolicyTest {

    @Test
    @DisplayName("Default daily snapshot policy initializes with safe defaults")
    void testDefaultPolicyDefaults() {
        DailySnapshotPolicy policy = DailySnapshotPolicy.createDefault();
        assertNotNull(policy);
        assertFalse(policy.isEnabled(), "Daily snapshot collection must be disabled by default for safety");
        assertEquals("20:00", policy.getPreferredTime());
        assertEquals("Asia/Kolkata", policy.getTimezone());

        assertEquals(LocalTime.of(20, 0), policy.parsePreferredTime());
        assertEquals(ZoneId.of("Asia/Kolkata"), policy.resolveZoneId());
    }

    @Test
    @DisplayName("Validation succeeds for valid preferred times and timezones")
    void testValidPolicyValidation() {
        DailySnapshotPolicy policy = DailySnapshotPolicy.builder()
                .enabled(true)
                .preferredTime("23:30")
                .timezone("Asia/Kolkata")
                .build();

        assertDoesNotThrow(policy::validate);
        assertEquals(LocalTime.of(23, 30), policy.parsePreferredTime());
        assertEquals(ZoneId.of("Asia/Kolkata"), policy.resolveZoneId());
    }

    @Test
    @DisplayName("Validation rejects malformed preferred times")
    void testInvalidPreferredTimeThrows() {
        DailySnapshotPolicy policy = DailySnapshotPolicy.builder()
                .preferredTime("25:00")
                .timezone("Asia/Kolkata")
                .build();

        assertThrows(ValidationException.class, policy::validate);

        DailySnapshotPolicy malformed = DailySnapshotPolicy.builder()
                .preferredTime("invalid_time")
                .build();

        assertThrows(ValidationException.class, malformed::validate);
    }

    @Test
    @DisplayName("Validation rejects invalid IANA timezones")
    void testInvalidTimezoneThrows() {
        DailySnapshotPolicy policy = DailySnapshotPolicy.builder()
                .preferredTime("20:00")
                .timezone("NonExistent/Zone")
                .build();

        assertThrows(ValidationException.class, policy::validate);
    }
}
