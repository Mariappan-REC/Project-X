package com.projectx.backend.sync;

import com.projectx.backend.sync.model.SynchronizationFailureCategory;
import com.projectx.backend.sync.service.SynchronizationFailureClassifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SynchronizationFailureClassifierTest {

    private SynchronizationFailureClassifier classifier;
    private Instant fixedNow;

    @BeforeEach
    void setUp() {
        classifier = new SynchronizationFailureClassifier();
        fixedNow = Instant.parse("2026-11-29T10:00:00Z");
    }

    @Test
    @DisplayName("Classifies HTTP 429 and rate limit messages as RATE_LIMITED")
    void testRateLimitClassification() {
        var res1 = classifier.classify("Too Many Requests", null, 429, "120", fixedNow, Duration.ofMinutes(15));
        assertEquals(SynchronizationFailureCategory.RATE_LIMITED, res1.getCategory());
        assertTrue(res1.isRetryable());
        assertEquals(Duration.ofSeconds(120), res1.getCooldownDuration());

        var res2 = classifier.classify("rate limit exceeded for user", null, null, null, fixedNow, Duration.ofMinutes(15));
        assertEquals(SynchronizationFailureCategory.RATE_LIMITED, res2.getCategory());
        assertEquals(Duration.ofMinutes(15), res2.getCooldownDuration());
    }

    @Test
    @DisplayName("Parses Retry-After in delta-seconds format")
    void testRetryAfterDeltaSeconds() {
        Duration d = classifier.parseRetryAfter("300", fixedNow, Duration.ofMinutes(15));
        assertEquals(Duration.ofSeconds(300), d);

        Duration d2 = classifier.parseRetryAfter("60", fixedNow, Duration.ofMinutes(15));
        assertEquals(Duration.ofSeconds(60), d2);
    }

    @Test
    @DisplayName("Parses Retry-After in standard HTTP-date format (RFC 1123)")
    void testRetryAfterHttpDate() {
        // fixedNow is 2026-11-29T10:00:00Z. Target is 10:15:00 GMT (15 minutes later)
        String httpDate = "Sun, 29 Nov 2026 10:15:00 GMT";
        Duration d = classifier.parseRetryAfter(httpDate, fixedNow, Duration.ofMinutes(5));
        assertEquals(Duration.ofMinutes(15), d);
    }

    @Test
    @DisplayName("Falls back gracefully on missing, malformed, or past Retry-After values")
    void testRetryAfterMalformedFallback() {
        Duration fallback = Duration.ofMinutes(20);

        assertEquals(fallback, classifier.parseRetryAfter(null, fixedNow, fallback));
        assertEquals(fallback, classifier.parseRetryAfter("", fixedNow, fallback));
        assertEquals(fallback, classifier.parseRetryAfter("not-a-number-or-date", fixedNow, fallback));
        assertEquals(fallback, classifier.parseRetryAfter("-10", fixedNow, fallback));

        // Date in the past
        String pastDate = "Sun, 29 Nov 2026 09:00:00 GMT";
        assertEquals(fallback, classifier.parseRetryAfter(pastDate, fixedNow, fallback));
    }

    @Test
    @DisplayName("Classifies connection and read timeouts as retryable timeout categories")
    void testTimeoutClassification() {
        var res1 = classifier.classify(null, new HttpConnectTimeoutException("connect timed out"), null, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.CONNECTION_TIMEOUT, res1.getCategory());
        assertTrue(res1.isRetryable());

        var res2 = classifier.classify(null, new HttpTimeoutException("request timed out"), null, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.READ_TIMEOUT, res2.getCategory());
        assertTrue(res2.isRetryable());

        var res3 = classifier.classify("HTTP connect timed out after 6000ms", null, null, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.CONNECTION_TIMEOUT, res3.getCategory());
    }

    @Test
    @DisplayName("Classifies temporary network exceptions as TEMPORARY_NETWORK_FAILURE")
    void testTemporaryNetworkClassification() {
        var res1 = classifier.classify(null, new ConnectException("Connection refused: connect"), null, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.TEMPORARY_NETWORK_FAILURE, res1.getCategory());
        assertTrue(res1.isRetryable());

        var res2 = classifier.classify("Network is unreachable", null, null, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.TEMPORARY_NETWORK_FAILURE, res2.getCategory());
        assertTrue(res2.isRetryable());
    }

    @Test
    @DisplayName("Classifies upstream 5xx errors as retryable PROVIDER_5XX_FAILURE")
    void testProvider5xxClassification() {
        var res1 = classifier.classify("Internal Server Error", null, 500, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.PROVIDER_5XX_FAILURE, res1.getCategory());
        assertTrue(res1.isRetryable());

        var res2 = classifier.classify("502 Bad Gateway", null, 502, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.PROVIDER_5XX_FAILURE, res2.getCategory());

        var res3 = classifier.classify("503 Service Unavailable", null, 503, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.PROVIDER_5XX_FAILURE, res3.getCategory());
    }

    @Test
    @DisplayName("Classifies access restrictions (Cloudflare, 403, CAPTCHA) as non-retryable")
    void testAccessRestrictionClassification() {
        var res1 = classifier.classify("Cloudflare challenge encountered", null, 403, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.PROVIDER_ACCESS_RESTRICTION, res1.getCategory());
        assertFalse(res1.isRetryable());

        var res2 = classifier.classify("Bot detection triggered: CAPTCHA required", null, null, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.PROVIDER_ACCESS_RESTRICTION, res2.getCategory());
        assertFalse(res2.isRetryable());
    }

    @Test
    @DisplayName("Classifies authentication and invalid account as non-retryable")
    void testAuthAndAccountClassification() {
        var res1 = classifier.classify("User 'unknown_user' not found on platform", null, 404, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.INVALID_ACCOUNT, res1.getCategory());
        assertFalse(res1.isRetryable());

        var res2 = classifier.classify("Unauthorized request: invalid API token", null, 401, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.AUTHENTICATION_FAILURE, res2.getCategory());
        assertFalse(res2.isRetryable());
    }

    @Test
    @DisplayName("Classifies database persistence failures as DATABASE_PERSISTENCE_FAILURE")
    void testDatabasePersistenceClassification() {
        var res = classifier.classify("Database persistence failed: Deadlock found when trying to get lock", null, null, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.DATABASE_PERSISTENCE_FAILURE, res.getCategory());
        assertFalse(res.isRetryable(), "Database persistence must not produce upstream HTTP retries");
    }

    @Test
    @DisplayName("Classifies concurrency conflicts as ALREADY_RUNNING")
    void testAlreadyRunningClassification() {
        var res = classifier.classify("A synchronization is already running for LEETCODE", null, null, null, fixedNow, null);
        assertEquals(SynchronizationFailureCategory.ALREADY_RUNNING, res.getCategory());
        assertFalse(res.isRetryable());
    }
}
