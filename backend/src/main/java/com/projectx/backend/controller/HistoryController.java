package com.projectx.backend.controller;

import com.projectx.backend.dto.*;
import com.projectx.backend.service.HistoryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;

/**
 * REST controller exposing read-only historical metrics, progress trends,
 * platform activity, contest history, and synchronization audit logs.
 */
@RestController
@RequestMapping("/api/history")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class HistoryController {

    private final HistoryService historyService;

    public HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    /**
     * GET /api/history/snapshots
     * Retrieves paginated daily snapshots in deterministic chronological order.
     */
    @GetMapping("/snapshots")
    public ResponseEntity<HistoryPageResponse<HistoricalSnapshotResponse>> getSnapshots(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(historyService.getSnapshots(platform, accountId, from, to, page, size));
    }

    /**
     * GET /api/history/progress
     * Retrieves chronological progress trajectory with platform-specific and combined solved counts.
     */
    @GetMapping("/progress")
    public ResponseEntity<HistoricalProgressResponse> getProgress(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(historyService.getProgress(platform, from, to));
    }

    /**
     * GET /api/history/activity
     * Retrieves paginated historical activity records and calculates unified active days.
     */
    @GetMapping("/activity")
    public ResponseEntity<HistoryPageResponse<HistoricalActivityResponse>> getActivity(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) String activityType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(historyService.getActivity(platform, accountId, activityType, from, to, page, size));
    }

    /**
     * GET /api/history/contests
     * Retrieves paginated historical contest records or empty collection if no detailed records exist.
     */
    @GetMapping("/contests")
    public ResponseEntity<HistoryPageResponse<HistoricalContestResponse>> getContests(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(historyService.getContests(platform, accountId, from, to, page, size));
    }

    /**
     * GET /api/history/sync-logs
     * Retrieves paginated synchronization audit logs with sanitized error messages.
     */
    @GetMapping("/sync-logs")
    public ResponseEntity<HistoryPageResponse<SyncHistoryResponse>> getSyncLogs(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String syncStatus,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(historyService.getSyncLogs(platform, syncStatus, eventType, from, to, page, size));
    }
}
