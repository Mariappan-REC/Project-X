package com.projectx.backend.controller;

import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest;
import com.projectx.backend.sync.service.SynchronizationSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for managing automatic synchronization configuration.
 * Exposes GET /api/sync/settings and PUT /api/sync/settings with strict validation.
 */
@RestController
@RequestMapping("/api/sync/settings")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
@RequiredArgsConstructor
public class SynchronizationSettingsController {

    private final SynchronizationSettingsService settingsService;

    /**
     * Retrieve current synchronization scheduling settings.
     */
    @GetMapping
    public ResponseEntity<SynchronizationSettings> getSettings() {
        return ResponseEntity.ok(settingsService.getSettings());
    }

    /**
     * Update global and per-platform automatic synchronization settings.
     * Validates interval ranges (30-1440 mins) and supported platforms.
     */
    @PutMapping
    public ResponseEntity<SynchronizationSettings> updateSettings(@RequestBody SynchronizationSettingsUpdateRequest request) {
        SynchronizationSettings updated = settingsService.updateSettings(request);
        return ResponseEntity.ok(updated);
    }
}
