package com.projectx.backend.sync.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global and per-platform automatic synchronization settings.
 * Persisted as local JSON file.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SynchronizationSettings {

    /**
     * Global automatic synchronization master switch. Defaults to false.
     */
    @Builder.Default
    private boolean globalEnabled = false;

    /**
     * Startup synchronization preference. Defaults to false.
     */
    @Builder.Default
    private boolean startupSyncEnabled = false;

    /**
     * Intelligent retry and exponential backoff policy.
     */
    @Builder.Default
    private SynchronizationRetryPolicy retryPolicy = SynchronizationRetryPolicy.createDefault();

    /**
     * Daily historical snapshot collection policy.
     */
    @Builder.Default
    private DailySnapshotPolicy dailySnapshotPolicy = DailySnapshotPolicy.createDefault();

    private Instant lastUpdated;

    private String diagnosticMessage;

    @Builder.Default
    private Map<String, PlatformScheduleSettings> platforms = new LinkedHashMap<>();

    public SynchronizationRetryPolicy getRetryPolicy() {
        if (retryPolicy == null) {
            retryPolicy = SynchronizationRetryPolicy.createDefault();
        }
        return retryPolicy;
    }

    public DailySnapshotPolicy getDailySnapshotPolicy() {
        if (dailySnapshotPolicy == null) {
            dailySnapshotPolicy = DailySnapshotPolicy.createDefault();
        }
        return dailySnapshotPolicy;
    }

    public static SynchronizationSettings createDefault(Instant now) {
        SynchronizationSettings settings = SynchronizationSettings.builder()
                .globalEnabled(false)
                .startupSyncEnabled(false)
                .retryPolicy(SynchronizationRetryPolicy.createDefault())
                .dailySnapshotPolicy(DailySnapshotPolicy.createDefault())
                .lastUpdated(now)
                .platforms(new LinkedHashMap<>())
                .build();

        settings.getPlatforms().put("LEETCODE", PlatformScheduleSettings.builder()
                .platform("LEETCODE")
                .enabled(true)
                .intervalMinutes(60)
                .lastUpdated(now)
                .build());

        settings.getPlatforms().put("GEEKSFORGEEKS", PlatformScheduleSettings.builder()
                .platform("GEEKSFORGEEKS")
                .enabled(true)
                .intervalMinutes(120)
                .lastUpdated(now)
                .build());

        settings.getPlatforms().put("CODECHEF", PlatformScheduleSettings.builder()
                .platform("CODECHEF")
                .enabled(true)
                .intervalMinutes(120)
                .lastUpdated(now)
                .build());

        return settings;
    }
}
