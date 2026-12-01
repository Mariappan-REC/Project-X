package com.projectx.backend.sync.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.Map;

/**
 * Read-only status response for GET /api/sync/snapshot-status.
 * Conveys daily historical snapshot coverage, eligibility, and explanations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailySnapshotStatusResponse {

    private LocalDate currentIstDate;
    private String currentIstDateFormatted;
    private boolean dailyCollectionEnabled;
    private String preferredCollectionTime;
    private String timezone;
    private boolean globalSchedulingEnabled;
    private int pendingRecoveryCount;
    private String generatedAt;
    private String generatedAtFormatted;
    private Map<String, PlatformSnapshotCoverageDto> platforms;
}
