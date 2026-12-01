package com.projectx.backend.sync.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Partial update payload for an individual platform's schedule settings.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformScheduleSettingsUpdate {

    private Boolean enabled;

    private Integer intervalMinutes;
}
