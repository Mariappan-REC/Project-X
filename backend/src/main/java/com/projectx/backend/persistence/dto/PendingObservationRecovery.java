package com.projectx.backend.persistence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Model representing an unpersisted observation queued for durable recovery.
 * Survives process restarts by serializing to disk in data/recovery/.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PendingObservationRecovery {
    private String id;
    private String platform;
    private String username;
    private String providerUsed;
    private Instant syncStart;
    private boolean manualImport;
    private Instant enqueuedAt;
    private String payloadJson;
}
