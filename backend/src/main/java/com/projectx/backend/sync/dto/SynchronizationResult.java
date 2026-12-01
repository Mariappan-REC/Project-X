package com.projectx.backend.sync.dto;

import com.projectx.backend.sync.model.SynchronizationStatus;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Result model representing the outcome of a synchronization operation.
 * Distinguishes upstream provider fetch success from local database persistence success.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SynchronizationResult {

    private String platform;
    private String username;
    private SynchronizationTrigger trigger;
    private SynchronizationStatus status;
    private Instant startedAt;
    private Instant completedAt;
    private long durationMs;
    private String message;
    private String errorDetails;
    private String dataFreshness;
    private boolean providerFetchSuccess;
    private boolean persistenceSuccess;
}
