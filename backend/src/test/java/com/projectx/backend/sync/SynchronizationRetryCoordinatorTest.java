package com.projectx.backend.sync;

import com.projectx.backend.sync.config.SynchronizationRetryPolicy;
import com.projectx.backend.sync.model.PlatformRetryState;
import com.projectx.backend.sync.model.RetryDecision;
import com.projectx.backend.sync.model.SynchronizationFailureCategory;
import com.projectx.backend.sync.service.JitterStrategy;
import com.projectx.backend.sync.service.SynchronizationRetryCoordinator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SynchronizationRetryCoordinatorTest {

    private SynchronizationRetryCoordinator coordinator;
    private SynchronizationRetryPolicy defaultPolicy;
    private Instant now;

    @BeforeEach
    void setUp() {
        coordinator = new SynchronizationRetryCoordinator();
        defaultPolicy = SynchronizationRetryPolicy.builder()
                .maxRetries(2)
                .initialRetryDelayMinutes(5)
                .backoffMultiplier(2.0)
                .maxBackoffMinutes(60)
                .jitterRatio(0.2)
                .defaultCooldownMinutes(15)
                .build();
        now = Instant.parse("2026-11-29T10:00:00Z");
    }

    @Test
    @DisplayName("Calculates exact exponential backoff progression with zero jitter")
    void testExponentialBackoffCalculation() {
        PlatformRetryState state = PlatformRetryState.builder()
                .platform("LEETCODE")
                .username("coder_lc")
                .consecutiveFailures(0)
                .currentRetryAttempt(0)
                .remainingBudget(2)
                .build();

        // 1st retry attempt: initial delay = 5 minutes (300 seconds)
        RetryDecision decision1 = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.READ_TIMEOUT, null, now, JitterStrategy.none());

        assertTrue(decision1.isShouldRetry());
        assertEquals(1, decision1.getAttemptNumber());
        assertEquals(1, decision1.getRemainingBudget());
        assertEquals(Duration.ofMinutes(5), decision1.getBackoffDelay());
        assertEquals(now.plus(Duration.ofMinutes(5)), decision1.getNextAttemptPermittedAt());

        // 2nd retry attempt: delay = 5 * (2.0)^1 = 10 minutes (600 seconds)
        Instant attempt2Now = now.plus(Duration.ofMinutes(5));
        RetryDecision decision2 = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.READ_TIMEOUT, null, attempt2Now, JitterStrategy.none());

        assertTrue(decision2.isShouldRetry());
        assertEquals(2, decision2.getAttemptNumber());
        assertEquals(0, decision2.getRemainingBudget());
        assertEquals(Duration.ofMinutes(10), decision2.getBackoffDelay());
        assertEquals(attempt2Now.plus(Duration.ofMinutes(10)), decision2.getNextAttemptPermittedAt());

        // 3rd failure: retry budget exhausted
        Instant attempt3Now = attempt2Now.plus(Duration.ofMinutes(10));
        RetryDecision decision3 = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.READ_TIMEOUT, null, attempt3Now, JitterStrategy.none());

        assertFalse(decision3.isShouldRetry(), "Must not retry once maxRetries limit is reached");
        assertEquals(0, decision3.getRemainingBudget());
        assertEquals(3, decision3.getConsecutiveFailures());
        assertNull(state.getNextRetryPermittedAt());
    }

    @Test
    @DisplayName("Caps generated backoff to maxBackoffMinutes")
    void testBackoffCappedAtMaximum() {
        SynchronizationRetryPolicy aggressivePolicy = SynchronizationRetryPolicy.builder()
                .maxRetries(5)
                .initialRetryDelayMinutes(30)
                .backoffMultiplier(3.0) // 30, 90, 270...
                .maxBackoffMinutes(45)  // Capped at 45
                .jitterRatio(0.0)
                .build();

        PlatformRetryState state = PlatformRetryState.builder()
                .platform("GEEKSFORGEEKS")
                .username("coder_gfg")
                .consecutiveFailures(1)
                .currentRetryAttempt(1)
                .remainingBudget(4)
                .build();

        // 2nd retry: 30 * 3.0 = 90 min, but capped to 45 min
        RetryDecision decision = coordinator.evaluateFailure(
                state, aggressivePolicy, SynchronizationFailureCategory.TEMPORARY_NETWORK_FAILURE, null, now, JitterStrategy.none());

        assertTrue(decision.isShouldRetry());
        assertEquals(Duration.ofMinutes(45), decision.getBackoffDelay(), "Delay must be capped at maxBackoffMinutes (45)");
    }

    @Test
    @DisplayName("Applies bounded jitter deterministically")
    void testJitterBounds() {
        PlatformRetryState state = PlatformRetryState.builder()
                .platform("CODECHEF")
                .username("coder_cc")
                .consecutiveFailures(0)
                .currentRetryAttempt(0)
                .remainingBudget(2)
                .build();

        // Base is 300 seconds. With +20% jitter (+0.2) -> 360 seconds (6 minutes)
        RetryDecision decisionMaxJitter = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.CONNECTION_TIMEOUT, null, now, JitterStrategy.fixed(0.2));
        assertEquals(Duration.ofSeconds(360), decisionMaxJitter.getBackoffDelay());

        // Reset state
        state.setCurrentRetryAttempt(0);
        state.setConsecutiveFailures(0);

        // With -20% jitter (-0.2) -> 240 seconds (4 minutes)
        RetryDecision decisionMinJitter = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.CONNECTION_TIMEOUT, null, now, JitterStrategy.fixed(-0.2));
        assertEquals(Duration.ofSeconds(240), decisionMinJitter.getBackoffDelay());
    }

    @Test
    @DisplayName("Provider-mandated Retry-After takes precedence over shorter configured backoff")
    void testProviderCooldownPrecedence() {
        PlatformRetryState state = PlatformRetryState.builder()
                .platform("LEETCODE")
                .username("coder_lc")
                .consecutiveFailures(0)
                .currentRetryAttempt(0)
                .remainingBudget(2)
                .build();

        // Provider mandates 45 minutes cooldown, which is greater than initial 5-minute backoff
        Duration providerCooldown = Duration.ofMinutes(45);
        RetryDecision decision = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.RATE_LIMITED, providerCooldown, now, JitterStrategy.none());

        assertTrue(decision.isShouldRetry());
        assertEquals(now.plus(providerCooldown), decision.getCooldownExpiresAt());
        assertEquals(now.plus(providerCooldown), decision.getNextAttemptPermittedAt(),
                "Next retry must be postponed until provider cooldown expires");
    }

    @Test
    @DisplayName("Provider-mandated cooldown is not truncated to local maxBackoffMinutes")
    void testProviderCooldownNotTruncatedToMaxBackoff() {
        PlatformRetryState state = PlatformRetryState.builder()
                .platform("LEETCODE")
                .username("coder_lc")
                .consecutiveFailures(0)
                .currentRetryAttempt(0)
                .remainingBudget(2)
                .build();

        // Provider mandates 3 hours (180 mins) cooldown. Local max is 60 mins.
        Duration providerCooldown = Duration.ofMinutes(180);
        RetryDecision decision = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.RATE_LIMITED, providerCooldown, now, JitterStrategy.none());

        assertTrue(decision.isShouldRetry());
        assertEquals(now.plus(providerCooldown), decision.getCooldownExpiresAt());
        assertEquals(now.plus(providerCooldown), decision.getNextAttemptPermittedAt(),
                "Provider cooldown must never be truncated to local maxBackoffMinutes");
    }

    @Test
    @DisplayName("Permanent access restrictions and authentication errors immediately reject retries")
    void testNonRetryableFailuresImmediatelyStopRetries() {
        PlatformRetryState state = PlatformRetryState.builder()
                .platform("LEETCODE")
                .username("coder_lc")
                .consecutiveFailures(0)
                .currentRetryAttempt(0)
                .remainingBudget(2)
                .build();

        RetryDecision decision = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.PROVIDER_ACCESS_RESTRICTION, null, now, JitterStrategy.none());

        assertFalse(decision.isShouldRetry());
        assertEquals(0, decision.getRemainingBudget());
        assertEquals(0, state.getRemainingBudget());
        assertNull(state.getNextRetryPermittedAt());
    }

    @Test
    @DisplayName("Concurrency conflict (ALREADY_RUNNING) does not consume retry budget")
    void testAlreadyRunningPreservesBudget() {
        PlatformRetryState state = PlatformRetryState.builder()
                .platform("LEETCODE")
                .username("coder_lc")
                .consecutiveFailures(1)
                .currentRetryAttempt(1)
                .remainingBudget(1)
                .build();

        RetryDecision decision = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.ALREADY_RUNNING, null, now, JitterStrategy.none());

        assertFalse(decision.isShouldRetry());
        assertEquals(1, decision.getConsecutiveFailures());
        assertEquals(1, decision.getRemainingBudget(), "Retry budget must not be consumed by concurrency locks");
    }

    @Test
    @DisplayName("Database persistence failure is not retried against remote provider")
    void testDatabasePersistenceFailureNotRetried() {
        PlatformRetryState state = PlatformRetryState.builder()
                .platform("LEETCODE")
                .username("coder_lc")
                .consecutiveFailures(0)
                .currentRetryAttempt(0)
                .remainingBudget(2)
                .build();

        RetryDecision decision = coordinator.evaluateFailure(
                state, defaultPolicy, SynchronizationFailureCategory.DATABASE_PERSISTENCE_FAILURE, null, now, JitterStrategy.none());

        assertFalse(decision.isShouldRetry(), "Database persistence failure must not trigger network retry");
    }
}
