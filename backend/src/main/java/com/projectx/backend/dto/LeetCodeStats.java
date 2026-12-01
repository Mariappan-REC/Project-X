package com.projectx.backend.dto;

import com.projectx.backend.model.DataProvenance;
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
public class LeetCodeStats {
    private String username;
    private int solved; // Unique problems solved
    private int easySolved;
    private int mediumSolved;
    private int hardSolved;
    private int ranking;

    private String avatarUrl;
    private String profileUrl;

    // Submissions and Acceptance Rate (Strictly distinguishing unique solved vs submissions)
    private Integer acceptedSubmissions;     // Total accepted submissions (e.g. 551)
    private Integer totalSubmissions;        // Total submissions (e.g. 784)
    private Integer pastYearSubmissions;     // Submissions in past one year
    private Double acceptanceRate;           // acceptedSubmissions / totalSubmissions * 100 (e.g. 70.28%)

    private Integer easyAcceptedSubmissions;
    private Integer easyTotalSubmissions;
    private Double easyAcceptanceRate;

    private Integer mediumAcceptedSubmissions;
    private Integer mediumTotalSubmissions;
    private Double mediumAcceptanceRate;

    private Integer hardAcceptedSubmissions;
    private Integer hardTotalSubmissions;
    private Double hardAcceptanceRate;

    // Total available questions on platform (for difficulty completion % vs distribution)
    private Integer totalAvailableQuestions;
    private Integer easyAvailableQuestions;
    private Integer mediumAvailableQuestions;
    private Integer hardAvailableQuestions;

    // Contest metrics
    private Double contestRating;
    private Integer contestGlobalRanking;
    private Integer contestParticipationCount;

    // Activity & Heatmap metrics
    private Integer streak;                  // Current active streak
    private Integer maxStreak;               // Maximum historical streak (e.g. 104)
    private Integer totalActiveDays;         // Total active submission days (e.g. 178)
    private List<Integer> activeYears;       // List of active years (e.g. [2026, 2025])
    private Map<String, Integer> submissionCalendar; // Timestamp/date string -> submission count

    // Badges, Languages, Topics, and Submissions
    private Integer badgesCount;
    private List<BadgeDTO> badges;
    private List<LanguageStat> languages;
    private List<TopicStat> topicStats;
    private List<RecentSubmission> recentSubmissions;

    @Builder.Default
    private DataProvenance provenance = DataProvenance.SAMPLE;
    private String lastRetrieved;
    private String errorMessage;

    public LeetCodeStats(String username, int solved, int easySolved, int mediumSolved, int hardSolved, int ranking) {
        this.username = username;
        this.solved = solved;
        this.easySolved = easySolved;
        this.mediumSolved = mediumSolved;
        this.hardSolved = hardSolved;
        this.ranking = ranking;
        this.provenance = DataProvenance.SAMPLE;
        this.profileUrl = "https://leetcode.com/" + username;
    }
}
