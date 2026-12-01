package com.projectx.backend.controller;

import com.projectx.backend.dto.DatabaseStatusResponse;
import com.projectx.backend.service.DatabaseStatusService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Diagnostic REST endpoint for inspecting database connectivity.
 */
@RestController
@RequestMapping("/api/database")
@CrossOrigin(origins = "http://127.0.0.1:5173")
public class DatabaseStatusController {

    private final DatabaseStatusService databaseStatusService;

    public DatabaseStatusController(DatabaseStatusService databaseStatusService) {
        this.databaseStatusService = databaseStatusService;
    }

    @GetMapping("/status")
    public ResponseEntity<DatabaseStatusResponse> getDatabaseStatus() {
        return ResponseEntity.ok(databaseStatusService.getDatabaseStatus());
    }
}
