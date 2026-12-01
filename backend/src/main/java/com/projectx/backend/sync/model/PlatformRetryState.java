package com.projectx.backend.sync.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Mutable operational state tracking retries, backoff, and cooldowns per platform.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformRetryState {

    private String platform;
    private String username;

    @Builder.Default
    private int consecutiveFailures = 0;

    @Builder.Default
    private int currentRetryAttempt = 0;

    @Builder.Default
    private int remainingBudget = 2;

    private Instant lastAttemptAt;
    private Instant lastSuccessfulSync;
    private Instant nextRetryPermittedAt;
    private Instant cooldownExpiresAt;

    private SynchronizationFailureCategory lastFailureCategory;
    private String lastDiagnosticReason;

    public boolean isInCooldown(Instant now) {
        return cooldownExpiresAt != null && now.isBefore(cooldownExpiresAt);
    }

    public boolean isRetryEligible(Instant now) {
        if (consecutiveFailures <= 0 || remainingBudget <= 0) {
            return false;
        }
        if (isInCooldown(now)) {
            return false;
        }
        return nextRetryPermittedAt == null || !now.isBefore(nextRetryPermittedAt);
    }

    public void resetSuccess(Instant successTime, int maxRetries) {
        this.consecutiveFailures = 0;
        this.currentRetryAttempt = 0;
        this.remainingBudget = maxRetries;
        this.nextRetryPermittedAt = null;
        this.cooldownExpiresAt = null;
        this.lastFailureCategory = null;
        this.lastDiagnosticReason = null;
        this.lastSuccessfulSync = successTime;
    }

    public void invalidateOnAccountSwitch(String newUsername, int maxRetries) {
        this.username = newUsername;
        this.consecutiveFailures = 0;
        this.currentRetryAttempt = 0;
        this.remainingBudget = maxRetries;
        this.nextRetryPermittedAt = null;
        // Provider-wide rate-limit cooldown must NOT be cleared on account switch; upstream IP/client limits persist
        this.lastFailureCategory = null;
        this.lastDiagnosticReason = null;
    }
}
