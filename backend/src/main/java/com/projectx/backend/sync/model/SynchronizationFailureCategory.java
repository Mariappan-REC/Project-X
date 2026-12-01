package com.projectx.backend.sync.model;

/**
 * Structured taxonomy for synchronization failure classification.
 * Distinguishes retryable transient failures from permanent or access-restricted conditions.
 */
public enum SynchronizationFailureCategory {

    /**
     * Transient network failures (connection refused, DNS resolution, socket reset).
     */
    TEMPORARY_NETWORK_FAILURE(true),

    /**
     * Network connection establishment timeout.
     */
    CONNECTION_TIMEOUT(true),

    /**
     * Upstream server read/response timeout.
     */
    READ_TIMEOUT(true),

    /**
     * HTTP 429 Too Many Requests / Rate limiting from upstream provider.
     * Subject to provider-mandated cooldown or Retry-After backoff.
     */
    RATE_LIMITED(true),

    /**
     * Upstream provider 5xx server errors (500, 502 Bad Gateway, 503 Service Unavailable, 504).
     */
    PROVIDER_5XX_FAILURE(true),

    /**
     * Requested profile or handle does not exist on platform (HTTP 404). Non-retryable.
     */
    INVALID_ACCOUNT(false),

    /**
     * Authentication or authorization failed (HTTP 401, invalid credentials). Non-retryable.
     */
    AUTHENTICATION_FAILURE(false),

    /**
     * Cloudflare challenge, bot protection, CAPTCHA, or IP access ban (HTTP 403 Forbidden).
     * Non-retryable: must not attempt bypass or hammering.
     */
    PROVIDER_ACCESS_RESTRICTION(false),

    /**
     * Upstream returned unparseable or schema-violating payload (JSON parse error). Non-retryable.
     */
    MALFORMED_PROVIDER_RESPONSE(false),

    /**
     * Local MySQL or Flyway persistence error. Non-retryable for network calls;
     * handled through offline durable disk recovery.
     */
    DATABASE_PERSISTENCE_FAILURE(false),

    /**
     * Concurrency conflict: another synchronization for this platform is actively in flight.
     * Does not consume retry budget. Non-retryable.
     */
    ALREADY_RUNNING(false),

    /**
     * Platform has no personal account configured. Non-retryable.
     */
    UNCONFIGURED_ACCOUNT(false),

    /**
     * Execution cancelled via thread interruption or shutdown. Non-retryable.
     */
    CANCELLED_OPERATION(false),

    /**
     * Unclassified generic error. Conservative default: non-retryable.
     */
    UNKNOWN_FAILURE(false);

    private final boolean retryable;

    SynchronizationFailureCategory(boolean retryable) {
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public boolean isCooldownRequired() {
        return this == RATE_LIMITED;
    }
}
