package com.projectx.backend.dto;

import com.projectx.backend.model.DataProvenance;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeeksForGeeksConfig {
    private String username;
    private boolean configured;
    private String profileUrl;
    private String lastUpdated;
    private DataProvenance provenance;
}
