package com.projectx.backend.persistence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Result model representing the outcome of a database persistence operation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PersistenceResult {

    private boolean success;
    private boolean accountCreated;
    private boolean accountUpdated;
    private boolean snapshotCreated;
    private boolean snapshotUpdated;
    private boolean snapshotSkipped;

    private int activityInserted;
    private int activityUpdated;
    private int activitySkipped;

    private int contestsInserted;
    private int contestsUpdated;
    private int contestsSkipped;

    private String message;
    private String errorMessage;
    private boolean persistencePending;
    private Instant persistedAt;

    public static PersistenceResult success(String message) {
        return PersistenceResult.builder()
                .success(true)
                .message(message)
                .persistedAt(Instant.now())
                .build();
    }

    public static PersistenceResult failure(String errorMessage, boolean pending) {
        return PersistenceResult.builder()
                .success(false)
                .errorMessage(errorMessage)
                .persistencePending(pending)
                .build();
    }

    public static PersistenceResult jsonOnlyFallback() {
        return PersistenceResult.builder()
                .success(true)
                .message("JSON-only mode active: persistence skipped by design")
                .persistedAt(Instant.now())
                .build();
    }
}
