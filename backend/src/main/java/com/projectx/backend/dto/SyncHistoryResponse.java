package com.projectx.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Public response DTO representing a synchronization audit log entry.
 * Strictly sanitizes error messages and excludes passwords, tokens, or credentials.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SyncHistoryResponse {

    private Long id;
    private Long accountId;
    private String platform;
    private String syncStatus;
    private String eventType;
    private String providerUsed;
    private Instant startedAt;
    private Instant completedAt;
    private Long durationMs;
    private String errorMessage;
    private String message;
    private Instant createdAt;
}
