package com.projectx.backend.sync.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.Instant;

/**
 * Immutable decision object produced when evaluating synchronization retry policies.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetryDecision {

    /**
     * Whether the platform is permitted to retry.
     */
    private boolean shouldRetry;

    /**
     * Classification of the triggering failure.
     */
    private SynchronizationFailureCategory category;

    /**
     * Consecutive failure count so far.
     */
    private int consecutiveFailures;

    /**
     * The retry attempt number (1 for first retry, etc.).
     */
    private int attemptNumber;

    /**
     * Remaining retries permitted for this cycle.
     */
    private int remainingBudget;

    /**
     * Calculated backoff delay with jitter.
     */
    private Duration backoffDelay;

    /**
     * Timestamp at which the next retry attempt is permitted.
     */
    private Instant nextAttemptPermittedAt;

    /**
     * Provider cooldown expiration timestamp (if rate limited or cooldown required).
     */
    private Instant cooldownExpiresAt;

    /**
     * Diagnostic reason explaining the policy decision.
     */
    private String reason;

    public static RetryDecision noRetry(SynchronizationFailureCategory category, int failures, String reason) {
        return RetryDecision.builder()
                .shouldRetry(false)
                .category(category)
                .consecutiveFailures(failures)
                .attemptNumber(failures)
                .remainingBudget(0)
                .backoffDelay(Duration.ZERO)
                .reason(reason)
                .build();
    }
}
