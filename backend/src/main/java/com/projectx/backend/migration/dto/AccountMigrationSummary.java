package com.projectx.backend.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Migration summary per individual platform account.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountMigrationSummary {

    private String platform;
    private String username;
    private boolean valid;
    private boolean accountInserted;
    private boolean accountUpdated;

    private int snapshotsInserted;
    private int snapshotsUpdated;
    private int snapshotsSkipped;

    private int activityInserted;
    private int activityUpdated;
    private int activitySkipped;

    private int contestsInserted;
    private int contestsUpdated;
    private int contestsSkipped;

    @Builder.Default
    private List<String> notes = new ArrayList<>();
}
