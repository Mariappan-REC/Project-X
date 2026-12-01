package com.projectx.backend.sync.service;

import com.projectx.backend.sync.model.SynchronizationFailureCategory;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Intelligent classifier for synchronization failures, error diagnostics, and HTTP 429 Retry-After headers.
 */
@Slf4j
@Component
public class SynchronizationFailureClassifier {

    private static final DateTimeFormatter HTTP_DATE_FORMATTER =
            DateTimeFormatter.RFC_1123_DATE_TIME.withLocale(Locale.US);

    @Data
    @Builder
    public static class ClassificationResult {
        private SynchronizationFailureCategory category;
        private boolean retryable;
        private Duration cooldownDuration;
        private String diagnosticMessage;
    }

    /**
     * Classifies a failure based on error message, exception type, HTTP status code, and Retry-After header.
     */
    public ClassificationResult classify(String errorMessage, Throwable throwable, Integer httpStatusCode, String retryAfterHeader, Instant now, Duration defaultCooldown) {
        String combinedMessage = buildCombinedMessage(errorMessage, throwable);
        SynchronizationFailureCategory category = determineCategory(combinedMessage, throwable, httpStatusCode);
        Duration cooldown = null;

        if (category == SynchronizationFailureCategory.RATE_LIMITED) {
            cooldown = parseRetryAfter(retryAfterHeader, now, defaultCooldown);
        }

        return ClassificationResult.builder()
                .category(category)
                .retryable(category.isRetryable())
                .cooldownDuration(cooldown)
                .diagnosticMessage(category.name() + ": " + (errorMessage != null ? errorMessage : (throwable != null ? throwable.getMessage() : "Unknown failure")))
                .build();
    }

    private SynchronizationFailureCategory determineCategory(String message, Throwable t, Integer statusCode) {
        if (statusCode != null) {
            if (statusCode == 429) {
                return SynchronizationFailureCategory.RATE_LIMITED;
            }
            if (statusCode == 404) {
                return SynchronizationFailureCategory.INVALID_ACCOUNT;
            }
            if (statusCode == 401) {
                return SynchronizationFailureCategory.AUTHENTICATION_FAILURE;
            }
            if (statusCode == 403) {
                return SynchronizationFailureCategory.PROVIDER_ACCESS_RESTRICTION;
            }
            if (statusCode >= 500 && statusCode <= 599) {
                return SynchronizationFailureCategory.PROVIDER_5XX_FAILURE;
            }
        }

        if (t != null) {
            String exName = t.getClass().getName();
            if (exName.contains("HttpConnectTimeoutException") || exName.contains("ConnectTimeoutException")) {
                return SynchronizationFailureCategory.CONNECTION_TIMEOUT;
            }
            if (exName.contains("HttpTimeoutException") || exName.contains("SocketTimeoutException")) {
                return SynchronizationFailureCategory.READ_TIMEOUT;
            }
            if (exName.contains("ConnectException") || exName.contains("UnknownHostException") || exName.contains("NoRouteToHostException")) {
                return SynchronizationFailureCategory.TEMPORARY_NETWORK_FAILURE;
            }
            if (exName.contains("InterruptedException") || exName.contains("CancellationException")) {
                return SynchronizationFailureCategory.CANCELLED_OPERATION;
            }
            if (exName.contains("JsonParseException") || exName.contains("JsonMappingException") || exName.contains("JacksonException")) {
                return SynchronizationFailureCategory.MALFORMED_PROVIDER_RESPONSE;
            }
            if (exName.contains("DataAccessException") || exName.contains("SQLException") || exName.contains("HibernateException")) {
                return SynchronizationFailureCategory.DATABASE_PERSISTENCE_FAILURE;
            }
        }

        if (message == null || message.isBlank()) {
            return SynchronizationFailureCategory.UNKNOWN_FAILURE;
        }

        String lower = message.toLowerCase(Locale.ROOT);

        // Already running
        if (lower.contains("already running") || lower.contains("already in progress") || lower.contains("single-flight")) {
            return SynchronizationFailureCategory.ALREADY_RUNNING;
        }

        // Unconfigured
        if (lower.contains("not configured") || lower.contains("blank username") || lower.contains("no active user")) {
            return SynchronizationFailureCategory.UNCONFIGURED_ACCOUNT;
        }

        // Cancelled
        if (lower.contains("interrupted") || lower.contains("cancelled") || lower.contains("canceled")) {
            return SynchronizationFailureCategory.CANCELLED_OPERATION;
        }

        // Rate limiting
        if (lower.contains("429") || lower.contains("rate limit") || lower.contains("too many requests")) {
            return SynchronizationFailureCategory.RATE_LIMITED;
        }

        // Access restrictions (Cloudflare, CAPTCHA, bot detection, forbidden)
        if (lower.contains("cloudflare") || lower.contains("captcha") || lower.contains("challenge") ||
                lower.contains("bot detection") || lower.contains("access denied") || lower.contains("forbidden") || lower.contains("403")) {
            return SynchronizationFailureCategory.PROVIDER_ACCESS_RESTRICTION;
        }

        // Authentication failure
        if (lower.contains("unauthorized") || lower.contains("authentication") || lower.contains("401") || lower.contains("invalid token") || lower.contains("bad credentials")) {
            return SynchronizationFailureCategory.AUTHENTICATION_FAILURE;
        }

        // Invalid account / 404
        if (lower.contains("user not found") || lower.contains("not found") || lower.contains("does not exist") || lower.contains("404")) {
            return SynchronizationFailureCategory.INVALID_ACCOUNT;
        }

        // Provider 5xx
        if (lower.contains("502 bad gateway") || lower.contains("503 service unavailable") || lower.contains("504 gateway timeout") ||
                lower.contains("500 internal server error") || lower.contains("http 5") || lower.contains("5xx")) {
            return SynchronizationFailureCategory.PROVIDER_5XX_FAILURE;
        }

        // Timeouts
        if (lower.contains("connect timed out") || lower.contains("connection timeout") || lower.contains("connect timeout")) {
            return SynchronizationFailureCategory.CONNECTION_TIMEOUT;
        }
        if (lower.contains("read timed out") || lower.contains("read timeout") || lower.contains("socket timeout") || lower.contains("timed out")) {
            return SynchronizationFailureCategory.READ_TIMEOUT;
        }

        // Network
        if (lower.contains("connection refused") || lower.contains("unreachable") || lower.contains("network") ||
                lower.contains("reset by peer") || lower.contains("broken pipe") || lower.contains("failed to connect")) {
            return SynchronizationFailureCategory.TEMPORARY_NETWORK_FAILURE;
        }

        // Malformed payload
        if (lower.contains("json parse") || lower.contains("unexpected character") || lower.contains("malformed") || lower.contains("unrecognized token")) {
            return SynchronizationFailureCategory.MALFORMED_PROVIDER_RESPONSE;
        }

        // Database persistence
        if (lower.contains("persistence failed") || lower.contains("database") || lower.contains("sql") || lower.contains("deadlock")) {
            return SynchronizationFailureCategory.DATABASE_PERSISTENCE_FAILURE;
        }

        return SynchronizationFailureCategory.UNKNOWN_FAILURE;
    }

    /**
     * Parses standard HTTP Retry-After headers in delta-seconds or HTTP-date format.
     */
    public Duration parseRetryAfter(String retryAfterHeader, Instant now, Duration fallback) {
        if (retryAfterHeader == null || retryAfterHeader.isBlank()) {
            return fallback != null ? fallback : Duration.ofMinutes(15);
        }

        String trimmed = retryAfterHeader.trim();

        // 1. Try delta-seconds format (e.g. "120")
        try {
            long seconds = Long.parseLong(trimmed);
            if (seconds > 0) {
                return Duration.ofSeconds(seconds);
            } else {
                log.warn("Non-positive delta-seconds in Retry-After: '{}'. Using fallback.", trimmed);
                return fallback != null ? fallback : Duration.ofMinutes(15);
            }
        } catch (NumberFormatException ignored) {
            // Not delta-seconds, attempt HTTP-date parsing
        }

        // 2. Try HTTP-date format (e.g. "Wed, 21 Oct 2026 07:28:00 GMT")
        try {
            Instant targetTime = Instant.from(HTTP_DATE_FORMATTER.parse(trimmed));
            Instant referenceNow = now != null ? now : Instant.now();
            Duration duration = Duration.between(referenceNow, targetTime);
            if (!duration.isNegative() && !duration.isZero()) {
                return duration;
            } else {
                log.warn("HTTP-date in Retry-After is in the past: '{}'. Using fallback.", trimmed);
                return fallback != null ? fallback : Duration.ofMinutes(15);
            }
        } catch (DateTimeParseException e) {
            log.warn("Unparseable Retry-After header: '{}'. Using fallback: {}", trimmed, e.getMessage());
            return fallback != null ? fallback : Duration.ofMinutes(15);
        }
    }

    private String buildCombinedMessage(String message, Throwable t) {
        StringBuilder sb = new StringBuilder();
        if (message != null && !message.isBlank()) {
            sb.append(message);
        }
        if (t != null) {
            if (sb.length() > 0) sb.append(" | ");
            sb.append(t.getClass().getSimpleName()).append(": ").append(t.getMessage());
            if (t.getCause() != null) {
                sb.append(" -> ").append(t.getCause().getClass().getSimpleName()).append(": ").append(t.getCause().getMessage());
            }
        }
        return sb.toString();
    }
}
