package com.projectx.backend.sync.dto;

import com.projectx.backend.sync.model.PlatformScheduleLifecycleState;
import com.projectx.backend.sync.model.SynchronizationStatus;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Runtime schedule tracking state for an individual platform.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformScheduleState {

    private String platform;

    @Builder.Default
    private PlatformScheduleLifecycleState state = PlatformScheduleLifecycleState.IDLE;

    private Instant lastScheduledAttempt;

    private Instant lastCompletedAttempt;

    private Instant lastSuccessfulSync;

    private Instant nextScheduledSync;

    private SynchronizationStatus lastOutcome;

    private SynchronizationTrigger lastTrigger;

    private String lastError;

    private Long lastDurationMs;

    private Instant nextRetryPermittedAt;

    private Instant cooldownExpiresAt;

    private Integer consecutiveFailures;

    private Integer currentRetryAttempt;

    private Integer remainingRetryBudget;

    private com.projectx.backend.sync.model.SynchronizationFailureCategory lastFailureCategory;
}
