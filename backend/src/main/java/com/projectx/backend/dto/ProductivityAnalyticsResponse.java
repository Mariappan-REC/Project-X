package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Productivity analytics response evaluating active day distributions,
 * weekday patterns, streaks, and platform activity volumes.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductivityAnalyticsResponse {
    private String platformFilter;
    private LocalDate from;
    private LocalDate to;
    private long distinctRecordedActiveDays;
    private Map<String, Long> weekdayDistribution;
    private List<String> mostFrequentlyActiveWeekdays;
    private List<WeeklyActiveBucket> weeklyActiveDayDistribution;
    private List<MonthlyActiveBucket> monthlyActiveDayDistribution;
    private int longestRecordedStreakDays;
    private int currentRecordedStreakDays;
    private Map<String, Integer> providerReportedStreaks;
    private Map<String, Long> platformActivityDistribution;
    private List<RecentActivityEvent> recentActivityEvents;
    private String metricSemanticsNote;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WeeklyActiveBucket {
        private LocalDate weekStart;
        private LocalDate weekEnd;
        private long activeDays;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyActiveBucket {
        private String yearMonth;
        private long activeDays;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentActivityEvent {
        private LocalDate date;
        private String platform;
        private int count;
        private String activityType;
    }
}
