package com.projectx.backend.sync.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Request payload for PUT /api/sync/settings.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SynchronizationSettingsUpdateRequest {

    private Boolean globalEnabled;

    private Boolean startupSyncEnabled;

    private SynchronizationRetryPolicy retryPolicy;

    private DailySnapshotPolicy dailySnapshotPolicy;

    private Map<String, PlatformScheduleSettingsUpdate> platforms;
}
