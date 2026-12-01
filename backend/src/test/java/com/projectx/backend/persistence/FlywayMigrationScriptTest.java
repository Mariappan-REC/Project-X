package com.projectx.backend.persistence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FlywayMigrationScriptTest {

    @Test
    @DisplayName("Verify V1__initial_schema.sql contains all required tables, constraints and indexes")
    void testMigrationScriptIntegrity() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V1__initial_schema.sql");
        assertTrue(resource.exists(), "Migration script V1__initial_schema.sql must exist");

        String sql;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            sql = reader.lines().collect(Collectors.joining("\n"));
        }

        // Verify all 5 domain tables
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS platform_accounts"));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS daily_snapshots"));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS activity_records"));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS contest_history"));
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS sync_logs"));

        // Verify foreign key constraints with ON DELETE RESTRICT (prevent destructive cascading deletes)
        assertTrue(sql.contains("CONSTRAINT fk_daily_snapshots_account"));
        assertTrue(sql.contains("CONSTRAINT fk_activity_records_account"));
        assertTrue(sql.contains("CONSTRAINT fk_contest_history_account"));
        assertTrue(sql.contains("CONSTRAINT fk_sync_logs_account"));
        assertTrue(sql.contains("ON DELETE RESTRICT"));

        // Verify unique constraints
        assertTrue(sql.contains("CONSTRAINT uk_platform_account_username UNIQUE (platform, username)"));
        assertTrue(sql.contains("CONSTRAINT uk_daily_snapshots_account_date UNIQUE (account_id, snapshot_date)"));
        assertTrue(sql.contains("CONSTRAINT uk_activity_account_date_type UNIQUE (account_id, activity_date, activity_type)"));
        assertTrue(sql.contains("CONSTRAINT uk_contest_account_code UNIQUE (account_id, contest_code)"));

        // Verify engine and character set
        assertTrue(sql.contains("ENGINE=InnoDB"));
        assertTrue(sql.contains("CHARSET=utf8mb4"));
        assertTrue(sql.contains("COLLATE=utf8mb4_unicode_ci"));
    }

    @Test
    @DisplayName("Verify V2__refine_metric_integrity.sql contains required column alterations and integrity constraints")
    void testV2MigrationScriptIntegrity() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V2__refine_metric_integrity.sql");
        assertTrue(resource.exists(), "Migration script V2__refine_metric_integrity.sql must exist");

        String sql;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            sql = reader.lines().collect(Collectors.joining("\n"));
        }

        // Verify nullability refinement on contest_history
        assertTrue(sql.contains("ALTER TABLE contest_history"));
        assertTrue(sql.contains("MODIFY COLUMN is_rated BOOLEAN NULL DEFAULT NULL"));

        // Verify migration_origin column additions
        assertTrue(sql.contains("ALTER TABLE daily_snapshots"));
        assertTrue(sql.contains("ADD COLUMN migration_origin"));
        assertTrue(sql.contains("ALTER TABLE activity_records"));
        assertTrue(sql.contains("ADD COLUMN migration_origin"));

        // Verify single active profile constraint
        assertTrue(sql.contains("ALTER TABLE platform_accounts"));
        assertTrue(sql.contains("ADD COLUMN active_platform VARCHAR(32) GENERATED ALWAYS AS"));
        assertTrue(sql.contains("CREATE UNIQUE INDEX uk_platform_single_active ON platform_accounts (active_platform)"));
    }

    @Test
    @DisplayName("Verify V3__sync_log_and_persistence_refinements.sql contains sync log message and event_type additions")
    void testV3MigrationScriptIntegrity() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V3__sync_log_and_persistence_refinements.sql");
        assertTrue(resource.exists(), "Migration script V3__sync_log_and_persistence_refinements.sql must exist");

        String sql;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            sql = reader.lines().collect(Collectors.joining("\n"));
        }

        assertTrue(sql.contains("ALTER TABLE sync_logs"));
        assertTrue(sql.contains("ADD COLUMN event_type VARCHAR(32) NOT NULL DEFAULT 'LIVE_SYNC'"));
        assertTrue(sql.contains("ADD COLUMN message TEXT NULL"));
        assertTrue(sql.contains("CREATE INDEX idx_sync_logs_event_type ON sync_logs (event_type)"));
    }

    @Test
    @DisplayName("Verify V4__create_users_table.sql contains users table with constraints and indexes")
    void testV4MigrationScriptIntegrity() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V4__create_users_table.sql");
        assertTrue(resource.exists(), "Migration script V4__create_users_table.sql must exist");

        String sql;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            sql = reader.lines().collect(Collectors.joining("\n"));
        }

        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS users"));
        assertTrue(sql.contains("id BIGINT AUTO_INCREMENT PRIMARY KEY"));
        assertTrue(sql.contains("email VARCHAR(255) NOT NULL"));
        assertTrue(sql.contains("password_hash VARCHAR(255) NOT NULL"));
        assertTrue(sql.contains("created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"));
        assertTrue(sql.contains("updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"));
        assertTrue(sql.contains("last_login_at TIMESTAMP NULL"));
        assertTrue(sql.contains("CONSTRAINT uk_users_email UNIQUE (email)"));
        assertTrue(sql.contains("CREATE INDEX idx_users_email ON users (email)"));
        assertTrue(sql.contains("ENGINE=InnoDB"));
        assertTrue(sql.contains("CHARSET=utf8mb4"));
        assertTrue(sql.contains("COLLATE=utf8mb4_unicode_ci"));
    }
}
