package com.projectx.backend.sync.config;

import com.projectx.backend.exception.ValidationException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Configuration parameters governing exponential backoff, jitter, and cooldown limits.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SynchronizationRetryPolicy {

    /**
     * Maximum automatic retries per synchronization failure cycle. Defaults to 2.
     */
    @Builder.Default
    private int maxRetries = 2;

    /**
     * Initial retry delay in minutes. Defaults to 5 minutes.
     */
    @Builder.Default
    private int initialRetryDelayMinutes = 5;

    /**
     * Exponential multiplier for successive retries. Defaults to 2.0.
     */
    @Builder.Default
    private double backoffMultiplier = 2.0;

    /**
     * Maximum capped backoff in minutes. Defaults to 60 minutes.
     */
    @Builder.Default
    private int maxBackoffMinutes = 60;

    /**
     * Jitter ratio bounded between 0.0 and 0.5. Defaults to 0.2 (+/- 20%).
     */
    @Builder.Default
    private double jitterRatio = 0.2;

    /**
     * Default cooldown period in minutes when upstream returns HTTP 429 without Retry-After. Defaults to 15.
     */
    @Builder.Default
    private int defaultCooldownMinutes = 15;

    public static SynchronizationRetryPolicy createDefault() {
        return SynchronizationRetryPolicy.builder()
                .maxRetries(2)
                .initialRetryDelayMinutes(5)
                .backoffMultiplier(2.0)
                .maxBackoffMinutes(60)
                .jitterRatio(0.2)
                .defaultCooldownMinutes(15)
                .build();
    }

    public void validate() {
        if (maxRetries < 0 || maxRetries > 5) {
            throw new ValidationException("maxRetries must be between 0 and 5. Provided: " + maxRetries);
        }
        if (initialRetryDelayMinutes < 1 || initialRetryDelayMinutes > 60) {
            throw new ValidationException("initialRetryDelayMinutes must be between 1 and 60. Provided: " + initialRetryDelayMinutes);
        }
        if (backoffMultiplier < 1.0 || backoffMultiplier > 5.0) {
            throw new ValidationException("backoffMultiplier must be between 1.0 and 5.0. Provided: " + backoffMultiplier);
        }
        if (maxBackoffMinutes < initialRetryDelayMinutes || maxBackoffMinutes > 1440) {
            throw new ValidationException("maxBackoffMinutes must be between " + initialRetryDelayMinutes + " and 1440. Provided: " + maxBackoffMinutes);
        }
        if (jitterRatio < 0.0 || jitterRatio > 0.5) {
            throw new ValidationException("jitterRatio must be between 0.0 and 0.5. Provided: " + jitterRatio);
        }
        if (defaultCooldownMinutes < 1 || defaultCooldownMinutes > 1440) {
            throw new ValidationException("defaultCooldownMinutes must be between 1 and 1440. Provided: " + defaultCooldownMinutes);
        }
    }
}
