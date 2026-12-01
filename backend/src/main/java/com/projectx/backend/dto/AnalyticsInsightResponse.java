package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Rule-based performance insights response generated deterministically
 * from genuine stored statistical data.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsInsightResponse {
    private Instant generatedAt;
    private String platformFilter;
    private int insightsCount;
    private List<AnalyticsInsight> insights;
    private String safeguardNote;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyticsInsight {
        private String category; // PLATFORM_CONCENTRATION, DIFFICULTY_DISTRIBUTION, CODING_CONSISTENCY, PROGRESS_TRAJECTORY, RECENT_ACTIVITY, MILESTONE_PROXIMITY, DATA_MATURITY
        private String title;
        private String explanation;
        private Map<String, Object> supportingMetrics;
        private String observationCoverage;
        private String confidenceRationale;
        private String actionableRecommendation;
    }
}
