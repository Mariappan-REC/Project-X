package com.projectx.backend.controller;

import com.projectx.backend.sync.dto.DailySnapshotStatusResponse;
import com.projectx.backend.sync.dto.SynchronizationRequest;
import com.projectx.backend.sync.dto.SynchronizationResult;
import com.projectx.backend.sync.dto.SynchronizationStatusResponse;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import com.projectx.backend.sync.service.DailySnapshotCollectionService;
import com.projectx.backend.sync.service.SynchronizationCoordinator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller exposing the centralized synchronization architecture.
 * Provides read-only status introspection and safe manual synchronization triggers.
 */
@RestController
@RequestMapping("/api/sync")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
@RequiredArgsConstructor
public class SynchronizationController {

    private final SynchronizationCoordinator coordinator;
    private final DailySnapshotCollectionService dailySnapshotCollectionService;

    /**
     * Read-only synchronization state query.
     * Strictly non-mutating: does not trigger network scraping or database writes.
     */
    @GetMapping("/status")
    public ResponseEntity<SynchronizationStatusResponse> getStatus() {
        return ResponseEntity.ok(coordinator.getStatus());
    }

    /**
     * Read-only daily historical snapshot coverage query.
     * Strictly non-mutating: zero network requests and zero database writes.
     */
    @GetMapping("/snapshot-status")
    public ResponseEntity<DailySnapshotStatusResponse> getSnapshotStatus() {
        return ResponseEntity.ok(dailySnapshotCollectionService.getSnapshotStatus());
    }

    /**
     * Triggers centralized platform synchronization with single-flight concurrency locking.
     * Security Rule: Never trust client-supplied internal trigger types. Public requests
     * strictly execute as MANUAL, while SCHEDULED, STARTUP, and RECOVERY remain controlled
     * exclusively by internal application logic.
     */
    @PostMapping
    public ResponseEntity<?> triggerSync(@RequestBody(required = false) SynchronizationRequest request) {
        String platform = (request != null && request.getPlatform() != null && !request.getPlatform().isBlank())
                ? request.getPlatform().trim()
                : "ALL";
        // Public synchronization requests are strictly forced to MANUAL trigger
        SynchronizationTrigger trigger = SynchronizationTrigger.MANUAL;
        boolean force = request != null && request.isForce();

        if ("ALL".equalsIgnoreCase(platform)) {
            Map<String, SynchronizationResult> results = coordinator.syncAll(trigger, force);
            return ResponseEntity.ok(results);
        } else {
            SynchronizationResult result = coordinator.syncPlatform(platform, trigger, force);
            return ResponseEntity.ok(result);
        }
    }
}
