package com.projectx.backend.auth.service;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory login rate limiter.
 * Restricts failed login attempts to prevent brute-force attacks on the single administrator account.
 * Default policy: 5 maximum failed attempts per 15-minute window.
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_DURATION_SECONDS = 15 * 60; // 15 minutes

    private static class AttemptMetadata {
        int failedAttempts;
        Instant firstFailedAt;
        Instant lockedUntil;

        AttemptMetadata(Instant now) {
            this.failedAttempts = 1;
            this.firstFailedAt = now;
            this.lockedUntil = null;
        }
    }

    private final Map<String, AttemptMetadata> attempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String key) {
        if (key == null || key.isBlank()) return false;
        String normalizedKey = key.trim().toLowerCase();
        AttemptMetadata meta = attempts.get(normalizedKey);
        if (meta == null) return false;

        Instant now = Instant.now();
        if (meta.lockedUntil != null) {
            if (now.isBefore(meta.lockedUntil)) {
                return true;
            } else {
                // Lockout expired, reset
                attempts.remove(normalizedKey);
                return false;
            }
        }

        // Reset if window expired
        if (meta.firstFailedAt.plusSeconds(LOCKOUT_DURATION_SECONDS).isBefore(now)) {
            attempts.remove(normalizedKey);
            return false;
        }

        return false;
    }

    public void recordFailure(String key) {
        if (key == null || key.isBlank()) return;
        String normalizedKey = key.trim().toLowerCase();
        Instant now = Instant.now();

        attempts.compute(normalizedKey, (k, meta) -> {
            if (meta == null || meta.firstFailedAt.plusSeconds(LOCKOUT_DURATION_SECONDS).isBefore(now)) {
                return new AttemptMetadata(now);
            }
            meta.failedAttempts++;
            if (meta.failedAttempts >= MAX_FAILED_ATTEMPTS) {
                meta.lockedUntil = now.plusSeconds(LOCKOUT_DURATION_SECONDS);
            }
            return meta;
        });
    }

    public void recordSuccess(String key) {
        if (key == null || key.isBlank()) return;
        attempts.remove(key.trim().toLowerCase());
    }

    public int getRemainingAttempts(String key) {
        if (key == null || key.isBlank()) return MAX_FAILED_ATTEMPTS;
        AttemptMetadata meta = attempts.get(key.trim().toLowerCase());
        if (meta == null) return MAX_FAILED_ATTEMPTS;
        return Math.max(0, MAX_FAILED_ATTEMPTS - meta.failedAttempts);
    }

    public long getBlockedRemainingSeconds(String key) {
        if (key == null || key.isBlank()) return 0;
        AttemptMetadata meta = attempts.get(key.trim().toLowerCase());
        if (meta == null || meta.lockedUntil == null) return 0;
        Instant now = Instant.now();
        if (now.isAfter(meta.lockedUntil)) return 0;
        return java.time.Duration.between(now, meta.lockedUntil).toSeconds();
    }

    public void resetAll() {
        attempts.clear();
    }
}
