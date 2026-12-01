package com.projectx.backend.sync.dto;

import com.projectx.backend.sync.model.SynchronizationStatus;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Read-only status summary for an individual coding platform,
 * combining synchronization state with scheduling interval and lifecycle metrics.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformSyncStatusDto {

    private String platform;

    private boolean configured;

    private String username;

    private boolean running;

    private boolean queued;

    /**
     * Explicit lifecycle state: DISABLED, NOT_CONFIGURED, IDLE, QUEUED, RUNNING.
     */
    private String state;

    /**
     * Whether automatic scheduling is enabled for this platform.
     */
    private boolean schedulingEnabled;

    /**
     * Configured interval in minutes.
     */
    private Integer intervalMinutes;

    private Instant lastAttempted;

    private Instant lastSuccessful;

    /**
     * Next scheduled due time. Strictly null if scheduling or platform is disabled.
     */
    private Instant nextScheduled;

    /**
     * Presentation timestamp in Asia/Kolkata timezone.
     */
    private String nextScheduledFormatted;

    private SynchronizationStatus lastStatus;

    private String lastMessage;

    private String lastError;

    private Long lastDurationMs;

    private SynchronizationTrigger lastTrigger;

    private String dataFreshness;

    // --- Phase 10.3 Retry and Cooldown Safe Operational Fields ---

    private Integer consecutiveFailures;

    private Integer currentRetryAttempt;

    private Integer maxRetries;

    private Integer remainingRetryBudget;

    private Instant nextRetryAt;

    private String nextRetryAtFormatted;

    private Instant cooldownExpiresAt;

    private String cooldownExpiresAtFormatted;

    private boolean inCooldown;

    private boolean retryable;

    private String lastFailureClassification;
}
