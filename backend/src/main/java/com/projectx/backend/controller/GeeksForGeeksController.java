package com.projectx.backend.controller;

import com.projectx.backend.dto.GeeksForGeeksConfig;
import com.projectx.backend.dto.GeeksForGeeksImportRequest;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import com.projectx.backend.sync.service.SynchronizationCoordinator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/gfg")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class GeeksForGeeksController {

    private final GeeksForGeeksService geeksForGeeksService;
    private final SynchronizationCoordinator synchronizationCoordinator;

    public GeeksForGeeksController(GeeksForGeeksService geeksForGeeksService) {
        this(geeksForGeeksService, null);
    }

    @Autowired
    public GeeksForGeeksController(GeeksForGeeksService geeksForGeeksService, @Autowired(required = false) SynchronizationCoordinator synchronizationCoordinator) {
        this.geeksForGeeksService = geeksForGeeksService;
        this.synchronizationCoordinator = synchronizationCoordinator;
    }

    @GetMapping("/stats")
    public ResponseEntity<GeeksForGeeksStats> getStats() {
        return ResponseEntity.ok(geeksForGeeksService.getStats());
    }

    @GetMapping("/config")
    public ResponseEntity<GeeksForGeeksConfig> getConfig() {
        return ResponseEntity.ok(geeksForGeeksService.getConfig());
    }

    @PostMapping("/config")
    public ResponseEntity<GeeksForGeeksConfig> updateConfig(@RequestBody Map<String, String> body) {
        String input = body != null ? (body.containsKey("username") ? body.get("username") : body.get("url")) : null;
        return ResponseEntity.ok(geeksForGeeksService.updateConfig(input));
    }

    @PostMapping("/import")
    public ResponseEntity<GeeksForGeeksStats> importStats(@RequestBody GeeksForGeeksImportRequest request) {
        return ResponseEntity.ok(geeksForGeeksService.importStats(request));
    }

    @PostMapping({"/refresh", "/sync"})
    public ResponseEntity<GeeksForGeeksStats> refreshStats() {
        if (synchronizationCoordinator != null) {
            synchronizationCoordinator.syncPlatform("GEEKSFORGEEKS", SynchronizationTrigger.MANUAL, false);
            return ResponseEntity.ok(geeksForGeeksService.getStats());
        }
        return ResponseEntity.ok(geeksForGeeksService.refreshStats());
    }

    @DeleteMapping("/config")
    public ResponseEntity<Map<String, String>> resetConfig() {
        geeksForGeeksService.resetToSample();
        return ResponseEntity.ok(Map.of("message", "GeeksforGeeks integration reset to sample demonstration mode successfully"));
    }
}
