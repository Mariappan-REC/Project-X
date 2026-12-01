package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CodeChefRatingHistory {
    private String contestCode;
    private String contestName;
    private Integer rating;
    private Integer rank;
    private String date;
    private Long timestamp;
    private Integer ratingChange;
}
