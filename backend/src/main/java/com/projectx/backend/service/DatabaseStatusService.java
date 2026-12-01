package com.projectx.backend.service;

import com.projectx.backend.dto.DatabaseStatusResponse;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Service to inspect and report database connectivity, migration history, and domain table counts.
 * Resiliently handles both JSON-only mode (DataSource absent) and MySQL mode (DataSource active).
 */
@Slf4j
@Service
public class DatabaseStatusService {

    private static final String[] DOMAIN_TABLES = {
            "platform_accounts",
            "daily_snapshots",
            "activity_records",
            "contest_history",
            "sync_logs"
    };

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<Flyway> flywayProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceServiceProvider;
    private final Environment environment;

    public DatabaseStatusService(ObjectProvider<DataSource> dataSourceProvider,
                                 ObjectProvider<Flyway> flywayProvider,
                                 ObjectProvider<PlatformPersistenceService> persistenceServiceProvider,
                                 Environment environment) {
        this.dataSourceProvider = dataSourceProvider;
        this.flywayProvider = flywayProvider;
        this.persistenceServiceProvider = persistenceServiceProvider;
        this.environment = environment;
    }

    public DatabaseStatusResponse getDatabaseStatus() {
        String[] activeProfiles = environment.getActiveProfiles();
        String currentProfile = activeProfiles.length > 0 ? String.join(",", activeProfiles) : "default";

        PlatformPersistenceService persistence = persistenceServiceProvider.getIfAvailable();
        boolean persistenceActive = persistence != null && persistence.isPersistenceActive();
        int pendingRecovery = persistence != null ? persistence.getPendingRecoveryCount() : 0;

        DataSource dataSource = dataSourceProvider.getIfAvailable();

        if (dataSource == null) {
            return DatabaseStatusResponse.builder()
                    .enabled(false)
                    .connected(false)
                    .status("STANDBY")
                    .mode("JSON_FILE_STORAGE")
                    .activeProfile(currentProfile)
                    .databaseProduct("None (File-based JSON Storage)")
                    .databaseName(null)
                    .migrationStatus("NOT_CONFIGURED")
                    .schemaVersion(null)
                    .domainTablesAvailable(false)
                    .tableCounts(Map.of())
                    .persistenceActive(persistenceActive)
                    .pendingRecoveryCount(pendingRecovery)
                    .lastSuccessfulWrite(null)
                    .latestSnapshotDate(null)
                    .message("Running in standalone JSON file storage mode; MySQL profile is not active.")
                    .timestamp(Instant.now())
                    .build();
        }

        String dbName = environment.getProperty("DB_NAME", "projectx_db");

        try (Connection conn = dataSource.getConnection()) {
            boolean valid = conn.isValid(2);
            DatabaseMetaData metaData = conn.getMetaData();
            String productName = metaData.getDatabaseProductName();
            String productVersion = metaData.getDatabaseProductVersion();

            // Check Flyway migration status
            String migrationStatus = "UNKNOWN";
            String schemaVersion = null;
            Flyway flyway = flywayProvider.getIfAvailable();
            if (flyway != null) {
                try {
                    MigrationInfo current = flyway.info().current();
                    if (current != null) {
                        migrationStatus = current.getState().name();
                        schemaVersion = current.getVersion() != null ? current.getVersion().getVersion() : null;
                    }
                } catch (Exception ex) {
                    log.warn("Flyway migration inspection exception: {}", ex.getMessage());
                }
            }

            // Inspect domain tables and counts
            Map<String, Long> tableCounts = new LinkedHashMap<>();
            int existingTablesCount = 0;
            try (Statement stmt = conn.createStatement()) {
                for (String table : DOMAIN_TABLES) {
                    try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + table)) {
                        if (rs.next()) {
                            tableCounts.put(table, rs.getLong(1));
                            existingTablesCount++;
                        }
                    } catch (Exception tableEx) {
                        tableCounts.put(table, -1L);
                    }
                }
            }

            boolean domainTablesAvailable = (existingTablesCount == DOMAIN_TABLES.length);

            // Inspect latest snapshot date and last successful write timestamp
            LocalDate latestSnapshotDate = null;
            Instant lastSuccessfulWrite = null;
            if (domainTablesAvailable) {
                try (Statement queryStmt = conn.createStatement()) {
                    try (ResultSet rs = queryStmt.executeQuery("SELECT MAX(snapshot_date) FROM daily_snapshots")) {
                        if (rs.next()) {
                            java.sql.Date d = rs.getDate(1);
                            if (d != null) {
                                latestSnapshotDate = d.toLocalDate();
                            }
                        }
                    } catch (Exception e) {
                        log.debug("Could not query max snapshot_date: {}", e.getMessage());
                    }

                    try (ResultSet rs = queryStmt.executeQuery("SELECT MAX(completed_at) FROM sync_logs WHERE sync_status = 'SUCCESS'")) {
                        if (rs.next()) {
                            java.sql.Timestamp ts = rs.getTimestamp(1);
                            if (ts != null) {
                                lastSuccessfulWrite = ts.toInstant();
                            }
                        }
                    } catch (Exception e) {
                        log.debug("Could not query max completed_at: {}", e.getMessage());
                    }
                } catch (Exception e) {
                    log.debug("Could not query persistence timestamps: {}", e.getMessage());
                }
            }

            if (valid && persistence != null && pendingRecovery > 0) {
                try {
                    int recovered = persistence.retryPendingRecovery();
                    if (recovered > 0) {
                        pendingRecovery = persistence.getPendingRecoveryCount();
                        log.info("Auto-recovered {} pending observation(s) during database status inspection", recovered);
                    }
                } catch (Exception e) {
                    log.debug("Auto-recovery attempt during status inspection skipped: {}", e.getMessage());
                }
            }

            return DatabaseStatusResponse.builder()
                    .enabled(true)
                    .connected(valid)
                    .status(valid ? "UP" : "DOWN")
                    .mode("MYSQL_DATABASE")
                    .activeProfile(currentProfile)
                    .databaseProduct(productName + " " + productVersion)
                    .databaseName(dbName)
                    .migrationStatus(migrationStatus)
                    .schemaVersion(schemaVersion)
                    .domainTablesAvailable(domainTablesAvailable)
                    .tableCounts(tableCounts)
                    .persistenceActive(persistenceActive)
                    .pendingRecoveryCount(pendingRecovery)
                    .lastSuccessfulWrite(lastSuccessfulWrite)
                    .latestSnapshotDate(latestSnapshotDate)
                    .message(valid
                            ? "Connected to MySQL database '" + dbName + "' successfully."
                            : "Database connection validation check failed.")
                    .timestamp(Instant.now())
                    .build();

        } catch (Exception e) {
            log.warn("Failed to connect to MySQL database '{}': {}", dbName, e.getMessage());
            return DatabaseStatusResponse.builder()
                    .enabled(true)
                    .connected(false)
                    .status("DOWN")
                    .mode("MYSQL_DATABASE")
                    .activeProfile(currentProfile)
                    .databaseProduct("MySQL (Unreachable)")
                    .databaseName(dbName)
                    .migrationStatus("FAILED")
                    .schemaVersion(null)
                    .domainTablesAvailable(false)
                    .tableCounts(Map.of())
                    .persistenceActive(persistenceActive)
                    .pendingRecoveryCount(pendingRecovery)
                    .lastSuccessfulWrite(null)
                    .latestSnapshotDate(null)
                    .message("Connection failed: " + e.getMessage())
                    .timestamp(Instant.now())
                    .build();
        }
    }
}
