package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * DTO representing dynamically calculated milestones across platforms
 * with genuine achievement detection.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MilestoneAnalyticsResponse {
    private String platform;
    private int currentSolved;
    private NextMilestoneInfo nextMilestone;
    private List<MilestoneItem> milestones;
    private String summaryNote;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NextMilestoneInfo {
        private int threshold;
        private int remainingProblems;
        private double completionPercentage;
        private String title;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MilestoneItem {
        private int threshold;
        private String title;
        private boolean achieved;
        private int remainingProblems;
        private double completionPercentage;
        private LocalDate observedAchievementDate;
        private String achievementNote;
    }
}
