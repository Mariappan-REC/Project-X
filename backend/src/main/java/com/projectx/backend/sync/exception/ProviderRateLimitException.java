package com.projectx.backend.sync.exception;

import lombok.Getter;

import java.time.Duration;

/**
 * Exception thrown when an upstream coding platform responds with HTTP 429 Too Many Requests.
 * Carries parsed or fallback Retry-After cooldown duration.
 */
@Getter
public class ProviderRateLimitException extends RuntimeException {

    private final String platform;
    private final Duration retryAfterDuration;
    private final String rawRetryAfterHeader;

    public ProviderRateLimitException(String platform, String message, Duration retryAfterDuration, String rawRetryAfterHeader) {
        super(message);
        this.platform = platform;
        this.retryAfterDuration = retryAfterDuration;
        this.rawRetryAfterHeader = rawRetryAfterHeader;
    }

    public ProviderRateLimitException(String platform, String message, Duration retryAfterDuration) {
        this(platform, message, retryAfterDuration, null);
    }
}
