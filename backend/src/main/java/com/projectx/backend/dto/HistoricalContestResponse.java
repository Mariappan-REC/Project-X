package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Public response DTO representing historical contest participation.
 * Returns empty collections when detailed contest entries do not exist.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistoricalContestResponse {

    private Long id;
    private Long accountId;
    private String platform;
    private String username;
    private String contestCode;
    private String contestName;
    private LocalDate contestDate;
    private Instant contestTimestamp;
    private Integer contestRank;
    private Double ratingBefore;
    private Double ratingAfter;
    private Double ratingChange;
    private Boolean rated;
    private String provenance;
    private Instant observedAt;
}
