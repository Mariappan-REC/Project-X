package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeeksForGeeksImportRequest {
    // Profile
    private String username;
    private String displayName;
    private String profileUrl;
    private String avatarUrl;
    private String institution;
    private Integer instituteRank;
    private Integer globalRank;

    // Coding Metrics
    private Integer solved;
    private Integer score;
    private Integer monthlyScore;
    private Integer practicePoints;

    // Difficulty Breakdown
    private Integer schoolSolved;
    private Integer basicSolved;
    private Integer easySolved;
    private Integer mediumSolved;
    private Integer hardSolved;

    // Activity & Heatmap
    private Integer totalActiveDays;
    private Integer currentStreak;
    private Integer streak; // alias for currentStreak
    private Integer maxStreak;
    private Integer potdStreak;
    private List<Integer> activeYears;
    private Map<String, Integer> submissionCalendar;

    // Additional Stats
    private List<BadgeDTO> badges;
    private List<LanguageStat> languages;
    private List<TopicStat> topicStats;
    private List<RecentSubmission> recentSubmissions;
}
