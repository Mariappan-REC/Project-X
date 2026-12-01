package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecentSubmission {
    private String title;
    private String titleSlug;
    private String timestamp;
    private String statusDisplay;
    private String lang;
}
