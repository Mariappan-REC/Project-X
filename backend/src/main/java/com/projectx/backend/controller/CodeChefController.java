package com.projectx.backend.controller;

import com.projectx.backend.dto.CodeChefConfig;
import com.projectx.backend.dto.CodeChefImportRequest;
import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import com.projectx.backend.sync.service.SynchronizationCoordinator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/codechef")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class CodeChefController {

    private final CodeChefService codeChefService;
    private final SynchronizationCoordinator synchronizationCoordinator;

    public CodeChefController(CodeChefService codeChefService) {
        this(codeChefService, null);
    }

    @Autowired
    public CodeChefController(CodeChefService codeChefService, @Autowired(required = false) SynchronizationCoordinator synchronizationCoordinator) {
        this.codeChefService = codeChefService;
        this.synchronizationCoordinator = synchronizationCoordinator;
    }

    @GetMapping("/stats")
    public ResponseEntity<CodeChefStats> getStats() {
        return ResponseEntity.ok(codeChefService.getStats());
    }

    @GetMapping("/config")
    public ResponseEntity<CodeChefConfig> getConfig() {
        return ResponseEntity.ok(codeChefService.getConfig());
    }

    @PostMapping("/config")
    public ResponseEntity<CodeChefConfig> updateConfig(@RequestBody Map<String, String> body) {
        String input = body != null ? (body.containsKey("username") ? body.get("username") : (body.containsKey("handle") ? body.get("handle") : body.get("url"))) : null;
        return ResponseEntity.ok(codeChefService.updateConfig(input));
    }

    @PostMapping("/import")
    public ResponseEntity<CodeChefStats> importStats(@RequestBody CodeChefImportRequest request) {
        return ResponseEntity.ok(codeChefService.importStats(request));
    }

    @PostMapping({"/refresh", "/sync"})
    public ResponseEntity<CodeChefStats> refreshStats() {
        if (synchronizationCoordinator != null) {
            synchronizationCoordinator.syncPlatform("CODECHEF", SynchronizationTrigger.MANUAL, false);
            return ResponseEntity.ok(codeChefService.getStats());
        }
        return ResponseEntity.ok(codeChefService.refreshStats());
    }

    @DeleteMapping("/config")
    public ResponseEntity<Map<String, String>> resetConfig() {
        codeChefService.resetToSample();
        return ResponseEntity.ok(Map.of("message", "CodeChef integration reset to sample demonstration mode successfully"));
    }
}
