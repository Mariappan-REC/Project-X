package com.projectx.backend.dto;

import com.projectx.backend.model.DataProvenance;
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
public class GeeksForGeeksStats {
    // Basic Profile
    private String username;
    private String displayName;
    private String profileUrl;
    private String avatarUrl;
    private String institution;
    private Integer instituteRank;
    private Integer globalRank;

    // Coding Metrics
    private int solved;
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
    private Integer totalSubmissions;
    private Integer currentStreak;
    private Integer streak; // alias for currentStreak
    private Integer maxStreak;
    private Integer potdStreak;
    private String firstActiveDate;
    private String lastActiveDate;
    private List<Integer> activeYears;
    private Map<String, Integer> submissionCalendar;

    // Additional Categorization
    private Integer badgesCount;
    private List<BadgeDTO> badges;
    private List<LanguageStat> languages;
    private List<TopicStat> topicStats;
    private List<RecentSubmission> recentSubmissions;

    // Metadata
    private DataProvenance provenance;
    private String lastRetrieved;
    private String errorMessage;

    /**
     * Backward-compatible 4-arg constructor matching Phase 1 DTO signature
     */
    public GeeksForGeeksStats(String username, int solved, int score, int monthlyScore) {
        this.username = username;
        this.solved = solved;
        this.score = score;
        this.monthlyScore = monthlyScore;
        this.provenance = DataProvenance.SAMPLE;
    }
}
