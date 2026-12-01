package com.projectx.backend.sync.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Detailed daily snapshot coverage status for a single coding platform.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformSnapshotCoverageDto {

    private String platform;
    private String username;
    private boolean configured;
    private boolean platformEnabled;

    /**
     * Coverage status: CAPTURED, PENDING, RETRY_WAITING, COOLDOWN, PERSISTENCE_PENDING, DISABLED, NOT_CONFIGURED, UNAVAILABLE
     */
    private String status;

    private boolean capturedToday;
    private LocalDate lastSnapshotDate;
    private String lastSnapshotDateFormatted;
    private Instant lastObservedAt;
    private String lastObservedAtFormatted;
    private Integer totalSolved;

    private String reason;
    private Instant nextEligibleCheckAt;
    private String nextEligibleCheckAtFormatted;
}
