package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Platform comparison response providing side-by-side metric evaluations
 * across connected developer accounts.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformComparisonResponse {
    private LocalDate from;
    private LocalDate to;
    private int combinedSolved;
    private long totalUnifiedActiveDays;
    private List<PlatformComparisonItem> platforms;
    private String comparisonNote;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlatformComparisonItem {
        private String platform;
        private String username;
        private Integer latestObservedSolved;
        private Double solvedContributionPercentage;
        private Integer netProgressInInterval;
        private Long distinctRecordedActiveDays;
        private Map<String, Integer> difficultyBreakdown;
        private Double contestRating;
        private String ratingSystem;
        private String stars;
        private ObservationCoverage coverage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ObservationCoverage {
        private LocalDate firstObservedDate;
        private LocalDate latestObservedDate;
        private int snapshotCount;
    }
}
