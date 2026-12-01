package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Public response DTO representing historical progress trajectory.
 * Discloses observation dates, individual and combined solved progress,
 * and explicit data coverage intervals without fabricating missing dates.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistoricalProgressResponse {

    /**
     * Filter applied: specific platform or "ALL".
     */
    private String platformFilter;

    /**
     * Total number of distinct observation points available.
     */
    private int availableObservations;

    /**
     * Earliest observed snapshot date in scope.
     */
    private LocalDate coverageStartDate;

    /**
     * Latest observed snapshot date in scope.
     */
    private LocalDate coverageEndDate;

    /**
     * First observed solved count (single platform or combined sum if all active platforms observed).
     */
    private Integer firstObservedSolved;

    /**
     * Latest observed solved count (single platform or combined sum if all active platforms observed).
     */
    private Integer latestObservedSolved;

    /**
     * Net change in solved count across coverage window.
     */
    private Integer netSolvedChange;

    /**
     * Chronological observation points.
     */
    private List<ProgressPoint> observationPoints;

    /**
     * Explanation of combined solved calculation.
     */
    @Builder.Default
    private String combinedCalculationNote = "Combined solved count represents the sum of platform-specific solved counts across active personal profiles, not globally deduplicated problems.";

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProgressPoint {
        private LocalDate date;
        private Instant observedAt;
        private Map<String, Integer> platformSolved;
        private Integer combinedSolved;
        private boolean coverageComplete;
        private String note;
    }
}
