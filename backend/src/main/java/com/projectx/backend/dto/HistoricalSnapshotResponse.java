package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Public response DTO representing a historical platform daily snapshot.
 * Preserves nullable metrics to distinguish unrated/missing values from zero.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistoricalSnapshotResponse {

    private Long id;
    private Long accountId;
    private String platform;
    private String username;
    private String displayName;
    private LocalDate snapshotDate;
    private Instant observedAt;

    private Integer totalSolved;
    private Integer easySolved;
    private Integer mediumSolved;
    private Integer hardSolved;
    private Integer basicSolved;
    private Integer schoolSolved;

    private Integer codingScore;
    private Integer monthlyScore;
    private Double contestRating;
    private Double highestRating;

    private Integer globalRank;
    private Integer countryRank;
    private Integer instituteRank;

    private String stars;
    private String division;

    private Integer acceptedSubmissions;
    private Integer totalSubmissions;
    private Double acceptanceRate;

    private Integer currentStreak;
    private Integer maxStreak;
    private Integer totalActiveDays;

    private String provenance;
    private String migrationOrigin;
}
