package com.projectx.backend.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Detailed report of data migration validation and execution.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationReport {

    private boolean dryRun;
    private boolean successful;
    private String statusMessage;
    private Instant executedAt;
    private long durationMs;

    @Builder.Default
    private List<AccountMigrationSummary> accountSummaries = new ArrayList<>();

    private int totalAccountsProcessed;
    private int totalAccountsInserted;
    private int totalAccountsUpdated;

    private int totalSnapshotsProcessed;
    private int totalSnapshotsInserted;
    private int totalSnapshotsUpdated;
    private int totalSnapshotsSkipped;

    private int totalActivityProcessed;
    private int totalActivityInserted;
    private int totalActivityUpdated;
    private int totalActivitySkipped;

    private int totalContestsProcessed;
    private int totalContestsInserted;
    private int totalContestsUpdated;
    private int totalContestsSkipped;

    @Builder.Default
    private List<String> skippedRecordsReasons = new ArrayList<>();

    @Builder.Default
    private List<String> validationErrors = new ArrayList<>();
}
