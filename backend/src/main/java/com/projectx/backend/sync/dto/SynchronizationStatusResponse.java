package com.projectx.backend.sync.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Read-only response model for GET /api/sync/status.
 * Exposes current coordination state, active locks, platform statuses, and scheduling status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SynchronizationStatusResponse {

    /**
     * Overall coordinator status: "IDLE" or "SYNCING".
     */
    private String overallStatus;

    /**
     * Global automatic scheduling status.
     */
    private boolean globalSchedulingEnabled;

    /**
     * Backward-compatible scheduling enabled flag (mirrors globalSchedulingEnabled).
     */
    private boolean schedulingEnabled;

    /**
     * Whether startup synchronization is enabled.
     */
    private boolean startupSyncEnabled;

    /**
     * Total pending unpersisted observations in the offline durable recovery queue.
     */
    private int pendingRecoveryCount;

    /**
     * Timestamp of status generation (UTC).
     */
    private Instant generatedAt;

    /**
     * Presentation timestamp in Asia/Kolkata timezone.
     */
    private String generatedAtFormatted;

    /**
     * Currently active platform lock names.
     */
    private List<String> activeLocks;

    /**
     * Currently queued platform names awaiting executor execution.
     */
    private List<String> queuedPlatforms;

    /**
     * Statuses mapped by platform name ("LEETCODE", "GEEKSFORGEEKS", "CODECHEF").
     */
    private Map<String, PlatformSyncStatusDto> platforms;
}
