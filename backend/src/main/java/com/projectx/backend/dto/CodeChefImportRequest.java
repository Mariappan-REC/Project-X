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
public class CodeChefImportRequest {
    private String username;
    private String displayName;
    private String profileUrl;
    private String avatarUrl;
    private String country;
    private String countryFlag;
    private String institution;

    // Rating & Rank
    private Integer rating;
    private Integer maxRating;
    private String stars;
    private Integer globalRank;
    private Integer countryRank;
    private String division;
    private Integer totalContests;

    // Solved Metrics
    private Integer solved;
    private Integer practiceSolved;
    private Integer contestSolved;
    private Map<String, Integer> byDifficulty;

    // Activity & Streaks
    private Integer totalActiveDays;
    private Integer totalSubmissions;
    private Integer currentStreak;
    private Integer streak;
    private Integer maxStreak;
    private List<Integer> activeYears;
    private Map<String, Integer> submissionCalendar;

    // Rating history & badges
    private List<CodeChefRatingHistory> ratingHistory;
    private List<BadgeDTO> badges;
}
