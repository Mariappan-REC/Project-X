package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO representing deterministic goal planning, pacing requirements,
 * and transparent progress projections.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GoalProjectionResponse {
    private String platform;
    private String targetEntity;
    private int currentSolved;
    private int targetSolved;
    private int remainingProblems;
    private double completionPercentage;
    private String goalStatus; // IN_PROGRESS, ACHIEVED, INVALID_TARGET

    private PlannedProjection plannedProjection;
    private HistoricalProjection historicalProjection;

    private LocalDate calculationDate;
    private String timezone; // Asia/Kolkata
    private String dataSource; // PERSISTED_DATABASE or LOCAL_CACHE
    private String semanticNote;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlannedProjection {
        private double dailyPace;
        private Long estimatedDaysRemaining;
        private LocalDate estimatedCompletionDate;
        private LocalDate targetDeadline;
        private Double requiredDailyPace;
        private double plannedWeeklyProgress;
        private double plannedMonthlyProgress;
        private String paceFeasibility; // ON_TRACK, REALISTIC, CHALLENGING, AGGRESSIVE, ALREADY_ACHIEVED, NO_DEADLINE
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HistoricalProjection {
        private String status; // AVAILABLE, INSUFFICIENT_DATA, ZERO_GROWTH, NEGATIVE_GROWTH
        private Double observedDailyVelocity;
        private Long elapsedObservationDays;
        private Integer observationPointsCount;
        private Long estimatedDaysRemaining;
        private LocalDate estimatedCompletionDate;
        private String eligibilityReason;
    }
}
