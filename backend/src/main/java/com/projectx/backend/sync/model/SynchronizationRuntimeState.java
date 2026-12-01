package com.projectx.backend.sync.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persisted snapshot of operational runtime state (retries, backoff, and cooldowns).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SynchronizationRuntimeState {

    private Instant lastUpdated;

    @Builder.Default
    private Map<String, PlatformRetryState> platforms = new LinkedHashMap<>();

    public static SynchronizationRuntimeState createDefault(Instant now) {
        SynchronizationRuntimeState state = SynchronizationRuntimeState.builder()
                .lastUpdated(now)
                .platforms(new LinkedHashMap<>())
                .build();

        for (String platform : new String[]{"LEETCODE", "GEEKSFORGEEKS", "CODECHEF"}) {
            state.getPlatforms().put(platform, PlatformRetryState.builder()
                    .platform(platform)
                    .consecutiveFailures(0)
                    .currentRetryAttempt(0)
                    .remainingBudget(2)
                    .build());
        }
        return state;
    }
}
