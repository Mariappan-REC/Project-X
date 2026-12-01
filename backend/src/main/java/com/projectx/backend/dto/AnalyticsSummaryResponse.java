package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Summary analytics response aggregating high-level observation coverage,
 * solved metrics, active days, and data quality notes.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsSummaryResponse {
    private String platformFilter;
    private LocalDate from;
    private LocalDate to;
    private Integer latestRecordedSolved;
    private Integer firstObservedSolved;
    private Integer netSolvedChange;
    private int observationDatesCount;
    private LocalDate effectiveCoverageStart;
    private LocalDate effectiveCoverageEnd;
    private LocalDate snapshotCoverageStart;
    private LocalDate snapshotCoverageEnd;
    private LocalDate activityCoverageStart;
    private LocalDate activityCoverageEnd;
    private long recordedActiveDays;
    private String dataCompleteness; // COMPLETE, PARTIAL, INSUFFICIENT_DATA
    private int currentLiveSolved;
    private Map<String, List<String>> availableDifficultyMetrics;
    private String analyticsAvailability; // AVAILABLE, PARTIAL_COVERAGE, INSUFFICIENT_DATA
    private List<String> dataQualityNotes;
}
