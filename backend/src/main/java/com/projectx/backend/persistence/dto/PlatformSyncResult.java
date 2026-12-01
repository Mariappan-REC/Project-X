package com.projectx.backend.persistence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Audit record of an end-to-end platform synchronization attempt.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformSyncResult {

    private String platform;
    private String username;
    private String status;
    private String eventType;
    private String providerUsed;
    private Instant startedAt;
    private Instant completedAt;
    private long durationMs;
    private PersistenceResult persistenceResult;
    private String message;
    private String errorMessage;
}
