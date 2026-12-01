package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeetCodeImportRequest {
    private String username;
    private Integer solved;
    private Integer easySolved;
    private Integer mediumSolved;
    private Integer hardSolved;
    private Integer ranking;
    private String avatarUrl;

    // Submissions
    private Integer acceptedSubmissions;
    private Integer totalSubmissions;
    private Integer pastYearSubmissions;
    private Double acceptanceRate;

    // Available questions
    private Integer totalAvailableQuestions;
    private Integer easyAvailableQuestions;
    private Integer mediumAvailableQuestions;
    private Integer hardAvailableQuestions;

    // Contest
    private Double contestRating;
    private Integer contestGlobalRanking;
    private Integer contestParticipationCount;

    // Activity & Heatmap
    private Integer streak;
    private Integer maxStreak;
    private Integer totalActiveDays;
    private List<Integer> activeYears;
    private Map<String, Integer> submissionCalendar;

    // Badges, Languages, Topics, Submissions
    private Integer badgesCount;
    private List<BadgeDTO> badges;
    private List<LanguageStat> languages;
    private List<TopicStat> topicStats;
    private List<RecentSubmission> recentSubmissions;
}
