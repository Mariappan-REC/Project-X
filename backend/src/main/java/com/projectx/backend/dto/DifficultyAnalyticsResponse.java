package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Difficulty analytics response analyzing problem difficulty tiers,
 * platform-specific breakdowns, contribution percentages, and progression.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DifficultyAnalyticsResponse {
    private String platformFilter;
    private LocalDate from;
    private LocalDate to;
    private Map<String, Map<String, Integer>> latestBreakdownByPlatform;
    private Map<String, Map<String, Double>> difficultyPercentagesByPlatform;
    private List<DifficultyProgressionItem> difficultyProgression;
    private Map<String, Object> coverage;
    private String semanticNote;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DifficultyProgressionItem {
        private String platform;
        private String difficultyTier;
        private Integer firstObserved;
        private Integer latestObserved;
        private Integer netChange;
    }
}
