package com.projectx.backend.controller;

import com.projectx.backend.dto.*;
import com.projectx.backend.service.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * REST controller exposing advanced analytics, coding velocity, productivity patterns,
 * difficulty breakdowns, cross-platform comparisons, and rule-based performance insights.
 * All operations are strictly read-only and backed by genuine stored historical data.
 */
@RestController
@RequestMapping("/api/analytics")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class AnalyticsController {

    private final AdvancedAnalyticsService summaryService;
    private final CodingVelocityService velocityService;
    private final ProductivityAnalyticsService productivityService;
    private final DifficultyAnalyticsService difficultyService;
    private final PlatformComparisonService comparisonService;
    private final AnalyticsInsightService insightService;
    private final GoalProjectionService goalProjectionService;
    private final MilestoneService milestoneService;

    public AnalyticsController(
            AdvancedAnalyticsService summaryService,
            CodingVelocityService velocityService,
            ProductivityAnalyticsService productivityService,
            DifficultyAnalyticsService difficultyService,
            PlatformComparisonService comparisonService,
            AnalyticsInsightService insightService,
            GoalProjectionService goalProjectionService,
            MilestoneService milestoneService) {
        this.summaryService = summaryService;
        this.velocityService = velocityService;
        this.productivityService = productivityService;
        this.difficultyService = difficultyService;
        this.comparisonService = comparisonService;
        this.insightService = insightService;
        this.goalProjectionService = goalProjectionService;
        this.milestoneService = milestoneService;
    }

    /**
     * GET /api/analytics/summary
     * High-level analytics summary, solved counts, observation coverage, and data completeness.
     */
    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummaryResponse> getSummary(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(summaryService.getSummary(platform, from, to));
    }

    /**
     * GET /api/analytics/velocity
     * Coding velocity, elapsed observation intervals, rolling and pacing progress.
     */
    @GetMapping("/velocity")
    public ResponseEntity<CodingVelocityResponse> getVelocity(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(velocityService.calculateVelocity(platform, from, to));
    }

    /**
     * GET /api/analytics/productivity
     * Calendar productivity, weekday distribution, streaks, and platform activity volume.
     */
    @GetMapping("/productivity")
    public ResponseEntity<ProductivityAnalyticsResponse> getProductivity(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(productivityService.calculateProductivity(platform, from, to));
    }

    /**
     * GET /api/analytics/difficulty
     * Problem difficulty tiers, platform-specific breakdowns, contribution percentages, and progression.
     */
    @GetMapping("/difficulty")
    public ResponseEntity<DifficultyAnalyticsResponse> getDifficulty(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(difficultyService.calculateDifficulty(platform, from, to));
    }

    /**
     * GET /api/analytics/platform-comparison
     * Multi-platform side-by-side comparison, contribution shares, and isolated rating evaluations.
     */
    @GetMapping("/platform-comparison")
    public ResponseEntity<PlatformComparisonResponse> getPlatformComparison(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(comparisonService.comparePlatforms(from, to));
    }

    /**
     * GET /api/analytics/insights
     * Rule-based performance insights, milestone proximity, and constructive recommendations.
     */
    @GetMapping("/insights")
    public ResponseEntity<AnalyticsInsightResponse> getInsights(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(insightService.generateInsights(platform, from, to));
    }

    /**
     * GET /api/analytics/goal-projection
     * Deterministic goal progress projection, deadline-based required pace, and historical projections.
     */
    @GetMapping("/goal-projection")
    public ResponseEntity<GoalProjectionResponse> getGoalProjection(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) Integer targetSolved,
            @RequestParam(required = false) Double dailyPace,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate targetDate) {
        return ResponseEntity.ok(goalProjectionService.calculateGoalProjection(platform, targetSolved, dailyPace, targetDate));
    }

    /**
     * GET /api/analytics/milestones
     * Dynamic milestone evaluations across platforms and next milestone identification.
     */
    @GetMapping("/milestones")
    public ResponseEntity<MilestoneAnalyticsResponse> getMilestones(
            @RequestParam(required = false) String platform) {
        return ResponseEntity.ok(milestoneService.calculateMilestones(platform));
    }
}
