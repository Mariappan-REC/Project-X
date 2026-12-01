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
public class CodeChefStats {
    // Basic Profile
    private String username;
    private String displayName;
    private String profileUrl;
    private String avatarUrl;
    private String country;
    private String countryFlag;
    private String institution;

    // Competitive Standings
    private Integer rating;
    private Integer maxRating;
    private String stars;
    private String division;
    private Integer globalRank;
    private Integer countryRank;
    private Integer totalContests;

    // Problem-Solving Metrics
    private int solved;
    private Integer practiceSolved;
    private Integer contestSolved;
    private Map<String, Integer> byDifficulty;

    // Activity & Heatmap
    private Integer totalActiveDays;
    private Integer totalSubmissions;
    private Integer currentStreak;
    private Integer streak; // alias for currentStreak
    private Integer maxStreak;
    private String firstActiveDate;
    private String lastActiveDate;
    private List<Integer> activeYears;
    private Map<String, Integer> submissionCalendar;

    // Contest Performance History
    private List<CodeChefRatingHistory> ratingHistory;

    // Badges
    private Integer badgesCount;
    private List<BadgeDTO> badges;

    // Metadata
    private DataProvenance provenance;
    private String lastRetrieved;
    private String errorMessage;

    /**
     * Backward-compatible 5-arg constructor matching initial Phase 1 signature
     */
    public CodeChefStats(String username, int solved, Integer rating, String stars, Integer globalRank) {
        this.username = username;
        this.solved = solved;
        this.rating = rating;
        this.stars = stars;
        this.globalRank = globalRank;
        this.provenance = DataProvenance.SAMPLE;
    }
}
