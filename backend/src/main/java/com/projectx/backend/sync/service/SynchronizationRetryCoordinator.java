package com.projectx.backend.sync.service;

import com.projectx.backend.sync.config.SynchronizationRetryPolicy;
import com.projectx.backend.sync.model.PlatformRetryState;
import com.projectx.backend.sync.model.RetryDecision;
import com.projectx.backend.sync.model.SynchronizationFailureCategory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Calculates exponential backoff, jitter, and cooldown decisions according to configured retry policies.
 */
@Slf4j
@Component
public class SynchronizationRetryCoordinator {

    /**
     * Evaluates a synchronization failure and computes the next retry or cooldown decision.
     */
    public RetryDecision evaluateFailure(
            PlatformRetryState state,
            SynchronizationRetryPolicy policy,
            SynchronizationFailureCategory category,
            Duration providerMandatedCooldown,
            Instant now,
            JitterStrategy jitterStrategy) {

        if (state == null) {
            throw new IllegalArgumentException("PlatformRetryState cannot be null");
        }
        if (policy == null) {
            policy = SynchronizationRetryPolicy.createDefault();
        }
        if (jitterStrategy == null) {
            jitterStrategy = JitterStrategy.random();
        }
        if (now == null) {
            now = Instant.now();
        }

        state.setLastAttemptAt(now);
        state.setLastFailureCategory(category);

        // 1. Concurrency conflict / ALREADY_RUNNING does not consume retry budget
        if (category == SynchronizationFailureCategory.ALREADY_RUNNING) {
            return RetryDecision.builder()
                    .shouldRetry(false)
                    .category(category)
                    .consecutiveFailures(state.getConsecutiveFailures())
                    .attemptNumber(state.getCurrentRetryAttempt())
                    .remainingBudget(state.getRemainingBudget())
                    .backoffDelay(Duration.ZERO)
                    .nextAttemptPermittedAt(state.getNextRetryPermittedAt())
                    .cooldownExpiresAt(state.getCooldownExpiresAt())
                    .reason("Synchronization already active; retry budget not consumed")
                    .build();
        }

        // 2. Database persistence failures are handled by offline durable recovery, not network retries
        if (category == SynchronizationFailureCategory.DATABASE_PERSISTENCE_FAILURE) {
            return RetryDecision.builder()
                    .shouldRetry(false)
                    .category(category)
                    .consecutiveFailures(state.getConsecutiveFailures())
                    .attemptNumber(state.getCurrentRetryAttempt())
                    .remainingBudget(state.getRemainingBudget())
                    .backoffDelay(Duration.ZERO)
                    .reason("Persistence failure queued for offline durable database recovery; upstream fetch not retried")
                    .build();
        }

        // 3. Permanent / Non-retryable failures (Access restrictions, authentication, invalid profile, etc.)
        if (!category.isRetryable()) {
            state.setConsecutiveFailures(state.getConsecutiveFailures() + 1);
            state.setRemainingBudget(0);
            state.setNextRetryPermittedAt(null);
            String reason = "Failure category " + category + " is permanent or access-restricted; retries blocked";
            state.setLastDiagnosticReason(reason);
            return RetryDecision.noRetry(category, state.getConsecutiveFailures(), reason);
        }

        // 4. Rate-limiting with Provider Cooldown
        Instant cooldownExpiration = null;
        if (category == SynchronizationFailureCategory.RATE_LIMITED) {
            Duration cooldown = (providerMandatedCooldown != null && !providerMandatedCooldown.isNegative())
                    ? providerMandatedCooldown
                    : Duration.ofMinutes(policy.getDefaultCooldownMinutes());

            cooldownExpiration = now.plus(cooldown);

            // A valid Retry-After period must take precedence over shorter configured retry intervals
            // and must NOT be truncated to the local backoff maximum.
            if (state.getCooldownExpiresAt() == null || cooldownExpiration.isAfter(state.getCooldownExpiresAt())) {
                state.setCooldownExpiresAt(cooldownExpiration);
            } else {
                cooldownExpiration = state.getCooldownExpiresAt();
            }
        }

        // 5. Check remaining retry budget
        int currentAttempts = state.getCurrentRetryAttempt();
        if (currentAttempts >= policy.getMaxRetries()) {
            state.setConsecutiveFailures(state.getConsecutiveFailures() + 1);
            state.setRemainingBudget(0);
            state.setNextRetryPermittedAt(null);
            String reason = "Retry budget exhausted (" + policy.getMaxRetries() + " retries reached)";
            state.setLastDiagnosticReason(reason);
            return RetryDecision.builder()
                    .shouldRetry(false)
                    .category(category)
                    .consecutiveFailures(state.getConsecutiveFailures())
                    .attemptNumber(currentAttempts)
                    .remainingBudget(0)
                    .backoffDelay(Duration.ZERO)
                    .cooldownExpiresAt(state.getCooldownExpiresAt())
                    .reason(reason)
                    .build();
        }

        // 6. Calculate Exponential Backoff with Jitter
        int nextAttempt = currentAttempts + 1;
        state.setConsecutiveFailures(state.getConsecutiveFailures() + 1);
        state.setCurrentRetryAttempt(nextAttempt);
        state.setRemainingBudget(Math.max(0, policy.getMaxRetries() - nextAttempt));

        long initialSeconds = (long) policy.getInitialRetryDelayMinutes() * 60;
        double multiplier = Math.pow(policy.getBackoffMultiplier(), nextAttempt - 1);
        long rawBackoffSeconds = Math.round(initialSeconds * multiplier);
        long maxBackoffSeconds = (long) policy.getMaxBackoffMinutes() * 60;
        long cappedBackoffSeconds = Math.min(rawBackoffSeconds, maxBackoffSeconds);

        long jitteredBackoffSeconds = jitterStrategy.applyJitter(cappedBackoffSeconds, policy.getJitterRatio());
        jitteredBackoffSeconds = Math.min(jitteredBackoffSeconds, maxBackoffSeconds);
        jitteredBackoffSeconds = Math.max(1, jitteredBackoffSeconds);
        Duration backoffDuration = Duration.ofSeconds(jitteredBackoffSeconds);

        Instant nextPermitted = now.plus(backoffDuration);

        // If in cooldown, cooldown takes precedence over shorter configured retry interval
        if (state.getCooldownExpiresAt() != null && state.getCooldownExpiresAt().isAfter(nextPermitted)) {
            nextPermitted = state.getCooldownExpiresAt();
        }

        state.setNextRetryPermittedAt(nextPermitted);
        String reason = String.format("Retry #%d scheduled after %ds delay (jittered backoff)", nextAttempt, jitteredBackoffSeconds);
        state.setLastDiagnosticReason(reason);

        return RetryDecision.builder()
                .shouldRetry(true)
                .category(category)
                .consecutiveFailures(state.getConsecutiveFailures())
                .attemptNumber(nextAttempt)
                .remainingBudget(state.getRemainingBudget())
                .backoffDelay(backoffDuration)
                .nextAttemptPermittedAt(nextPermitted)
                .cooldownExpiresAt(state.getCooldownExpiresAt())
                .reason(reason)
                .build();
    }
}
