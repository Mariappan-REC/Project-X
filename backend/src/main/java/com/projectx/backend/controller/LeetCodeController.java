package com.projectx.backend.controller;

import com.projectx.backend.dto.LeetCodeConfig;
import com.projectx.backend.dto.LeetCodeImportRequest;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import com.projectx.backend.sync.service.SynchronizationCoordinator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/leetcode")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class LeetCodeController {

    private final LeetCodeService leetCodeService;
    private final SynchronizationCoordinator synchronizationCoordinator;

    public LeetCodeController(LeetCodeService leetCodeService) {
        this(leetCodeService, null);
    }

    @Autowired
    public LeetCodeController(LeetCodeService leetCodeService, @Autowired(required = false) SynchronizationCoordinator synchronizationCoordinator) {
        this.leetCodeService = leetCodeService;
        this.synchronizationCoordinator = synchronizationCoordinator;
    }

    @GetMapping("/stats")
    public ResponseEntity<LeetCodeStats> getStats() {
        return ResponseEntity.ok(leetCodeService.getStats());
    }

    @GetMapping("/config")
    public ResponseEntity<LeetCodeConfig> getConfig() {
        return ResponseEntity.ok(leetCodeService.getConfig());
    }

    @PostMapping("/config")
    public ResponseEntity<LeetCodeConfig> updateConfig(@RequestBody Map<String, String> body) {
        String username = body != null ? body.get("username") : null;
        return ResponseEntity.ok(leetCodeService.updateConfig(username));
    }

    @PostMapping("/import")
    public ResponseEntity<LeetCodeStats> importStats(@RequestBody LeetCodeImportRequest request) {
        return ResponseEntity.ok(leetCodeService.importStats(request));
    }

    @PostMapping({"/refresh", "/sync"})
    public ResponseEntity<LeetCodeStats> refreshStats() {
        if (synchronizationCoordinator != null) {
            synchronizationCoordinator.syncPlatform("LEETCODE", SynchronizationTrigger.MANUAL, false);
            return ResponseEntity.ok(leetCodeService.getStats());
        }
        return ResponseEntity.ok(leetCodeService.refreshStats());
    }

    @DeleteMapping("/config")
    public ResponseEntity<Map<String, String>> resetConfig() {
        leetCodeService.resetToSample();
        return ResponseEntity.ok(Map.of("message", "Reset to sample demonstration mode successfully"));
    }
}
