package com.projectx.backend.sync.service;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Strategy interface for calculating retry backoff jitter.
 * Enables deterministic testing without non-repeatable random jitter.
 */
@FunctionalInterface
public interface JitterStrategy {

    /**
     * Computes the adjustment in seconds to apply to the base backoff delay.
     *
     * @param baseDelaySeconds the computed exponential delay in seconds
     * @param jitterRatio the configured jitter ratio (e.g. 0.2 for +/-20%)
     * @return the adjusted total delay in seconds (must be >= 0)
     */
    long applyJitter(long baseDelaySeconds, double jitterRatio);

    /**
     * Default randomized jitter bounded between [-jitterRatio, +jitterRatio].
     */
    static JitterStrategy random() {
        return (baseSeconds, ratio) -> {
            if (ratio <= 0.0 || baseSeconds <= 0) return baseSeconds;
            double factor = 1.0 + ThreadLocalRandom.current().nextDouble(-ratio, ratio);
            return Math.max(1, Math.round(baseSeconds * factor));
        };
    }

    /**
     * Deterministic zero-jitter strategy for testing exact exponential backoff values.
     */
    static JitterStrategy none() {
        return (baseSeconds, ratio) -> baseSeconds;
    }

    /**
     * Deterministic fixed-factor jitter strategy for testing jittered calculations.
     */
    static JitterStrategy fixed(double fixedFactor) {
        return (baseSeconds, ratio) -> {
            double effective = 1.0 + Math.max(-ratio, Math.min(ratio, fixedFactor));
            return Math.max(1, Math.round(baseSeconds * effective));
        };
    }
}
