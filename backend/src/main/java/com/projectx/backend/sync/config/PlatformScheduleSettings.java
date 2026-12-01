package com.projectx.backend.sync.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Configuration settings for an individual platform's automatic synchronization.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformScheduleSettings {

    private String platform;

    @Builder.Default
    private boolean enabled = true;

    @Builder.Default
    private int intervalMinutes = 60;

    private Instant lastUpdated;
}
