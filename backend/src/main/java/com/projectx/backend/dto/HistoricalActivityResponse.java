package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Public response DTO representing an activity record observation.
 * Preserves platform calendar semantics and activity types distinctly.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistoricalActivityResponse {

    private Long id;
    private Long accountId;
    private String platform;
    private String username;
    private LocalDate activityDate;
    private int activityCount;
    private String activityType;
    private String source;
    private String provenance;
    private Instant observedAt;
}
