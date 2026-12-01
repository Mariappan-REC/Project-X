package com.projectx.backend.sync.dto;

import com.projectx.backend.sync.model.SynchronizationTrigger;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for initiating centralized platform synchronization.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SynchronizationRequest {

    /**
     * Target platform: "LEETCODE", "GEEKSFORGEEKS", "CODECHEF", or "ALL".
     */
    private String platform;

    /**
     * Trigger initiating the sync. Defaults to MANUAL.
     */
    @Builder.Default
    private SynchronizationTrigger trigger = SynchronizationTrigger.MANUAL;

    /**
     * Optional target username or override.
     */
    private String username;

    /**
     * Whether to force synchronization even if cache is warm.
     */
    @Builder.Default
    private Boolean force = false;

    public boolean isForce() {
        return Boolean.TRUE.equals(force);
    }
}
