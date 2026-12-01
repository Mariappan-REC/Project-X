package com.projectx.backend.migration.controller;

import com.projectx.backend.migration.dto.MigrationReport;
import com.projectx.backend.migration.service.LegacyJsonMigrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controller exposing controlled migration operations.
 * Activated strictly under the 'mysql' profile.
 */
@Slf4j
@RestController
@RequestMapping("/api/migration")
@RequiredArgsConstructor
@Profile("mysql")
public class MigrationController {

    private final LegacyJsonMigrationService migrationService;

    /**
     * Executes a dry-run migration: validates JSON files, calculates proposed record changes,
     * but performs zero writes to the database.
     */
    @PostMapping("/dry-run")
    public ResponseEntity<MigrationReport> executeDryRun() {
        log.info("Received request for migration dry-run validation");
        MigrationReport report = migrationService.executeMigration(true);
        return ResponseEntity.ok(report);
    }

    /**
     * Executes the actual transactional migration into MySQL projectx_db.
     */
    @PostMapping("/apply")
    public ResponseEntity<MigrationReport> executeApply() {
        log.info("Received request to apply legacy JSON migration to database");
        MigrationReport report = migrationService.executeMigration(false);
        return ResponseEntity.ok(report);
    }
}
