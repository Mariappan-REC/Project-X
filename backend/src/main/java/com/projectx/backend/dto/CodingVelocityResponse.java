package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Coding velocity response calculating progress trajectory and pacing metrics
 * between genuine historical observations without fabricating synthetic days.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CodingVelocityResponse {
    private String platformFilter;
    private LocalDate from;
    private LocalDate to;
    private int observationPointsCount;
    private Integer netSolvedChange;
    private Long elapsedDays;
    private Double averageProgressPerElapsedDay;
    private ProgressInterval weeklyProgress;
    private ProgressInterval monthlyProgress;
    private ProgressInterval rollingSevenDayProgress;
    private RecentInterval mostRecentInterval;
    private String availability; // AVAILABLE, INSUFFICIENT_DATA, PARTIAL_COVERAGE
    private String velocityNote;
    private boolean preservesProviderCorrections;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProgressInterval {
        private Integer netChange;
        private Double dailyAverage;
        private Long elapsedDays;
        private String status; // AVAILABLE, INSUFFICIENT_DATA
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentInterval {
        private LocalDate previousDate;
        private LocalDate currentDate;
        private Integer previousSolved;
        private Integer currentSolved;
        private Integer intervalNetChange;
        private Long elapsedDays;
    }
}
