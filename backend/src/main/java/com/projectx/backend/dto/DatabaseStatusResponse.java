package com.projectx.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/**
 * Diagnostic status response for database connectivity and schema migrations.
 * Sanitized to never expose passwords, credentials, private hostnames or raw error traces.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DatabaseStatusResponse {
    private boolean enabled;
    private boolean connected;
    private String status;           // "UP", "DOWN", "STANDBY"
    private String mode;             // "MYSQL_DATABASE", "JSON_FILE_STORAGE"
    private String activeProfile;    // e.g. "mysql", "default"
    private String databaseProduct;  // e.g. "MySQL 8.0.46" or "None (File-based JSON Storage)"
    private String databaseName;     // e.g. "projectx_db" (sanitized)
    private String migrationStatus;  // e.g. "SUCCESS", "APPLIED", "NOT_CONFIGURED"
    private String schemaVersion;    // e.g. "1"
    private boolean domainTablesAvailable;
    private Map<String, Long> tableCounts;
    private boolean persistenceActive;
    private int pendingRecoveryCount;
    private Instant lastSuccessfulWrite;
    private LocalDate latestSnapshotDate;
    private String message;
    private Instant timestamp;

    // Retained for backward-compatibility if referenced in tests; omitted from JSON if null
    private String host;
    private Integer port;
    private String username;
}
