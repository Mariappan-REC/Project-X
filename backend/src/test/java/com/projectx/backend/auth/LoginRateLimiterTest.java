package com.projectx.backend.auth;

import com.projectx.backend.auth.service.LoginRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LoginRateLimiterTest {

    private LoginRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new LoginRateLimiter();
    }

    @Test
    @DisplayName("Initial state permits login attempts with full budget of 5")
    void testInitialStateNotBlocked() {
        assertFalse(rateLimiter.isBlocked("192.168.1.1"));
        assertEquals(5, rateLimiter.getRemainingAttempts("192.168.1.1"));
    }

    @Test
    @DisplayName("Consecutive failures decrement remaining attempts and lock after 5 attempts")
    void testRateLimiterLocksAfterFiveFailures() {
        String key = "test@example.com";
        for (int i = 1; i <= 4; i++) {
            rateLimiter.recordFailure(key);
            assertFalse(rateLimiter.isBlocked(key), "Attempt " + i + " should not be blocked");
            assertEquals(5 - i, rateLimiter.getRemainingAttempts(key));
        }

        // 5th failure triggers block
        rateLimiter.recordFailure(key);
        assertTrue(rateLimiter.isBlocked(key));
        assertEquals(0, rateLimiter.getRemainingAttempts(key));
        assertTrue(rateLimiter.getBlockedRemainingSeconds(key) > 0);
    }

    @Test
    @DisplayName("Successful login resets failure counter")
    void testRecordSuccessClearsFailures() {
        String key = "admin@projectx.com";
        rateLimiter.recordFailure(key);
        rateLimiter.recordFailure(key);
        assertEquals(3, rateLimiter.getRemainingAttempts(key));

        rateLimiter.recordSuccess(key);
        assertEquals(5, rateLimiter.getRemainingAttempts(key));
        assertFalse(rateLimiter.isBlocked(key));
    }
}
