package com.projectx.backend.service;

import com.projectx.backend.dto.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that all advanced analytics services function smoothly
 * in standalone JSON-only mode (default profile) without database dependency.
 */
@SpringBootTest
class AnalyticsStandaloneModeTest {

    @Autowired
    private AdvancedAnalyticsService summaryService;

    @Autowired
    private CodingVelocityService velocityService;

    @Autowired
    private ProductivityAnalyticsService productivityService;

    @Autowired
    private DifficultyAnalyticsService difficultyService;

    @Autowired
    private PlatformComparisonService comparisonService;

    @Autowired
    private AnalyticsInsightService insightService;

    @Test
    @DisplayName("Analytics services should execute without throwing exceptions when database is inactive")
    void testAnalyticsServicesInStandaloneMode() {
        AnalyticsSummaryResponse summary = summaryService.getSummary(null, null, null);
        assertNotNull(summary);
        assertTrue(summary.getCurrentLiveSolved() > 0);

        CodingVelocityResponse velocity = velocityService.calculateVelocity(null, null, null);
        assertNotNull(velocity);
        assertEquals("INSUFFICIENT_DATA", velocity.getAvailability());

        ProductivityAnalyticsResponse productivity = productivityService.calculateProductivity(null, null, null);
        assertNotNull(productivity);
        assertNotNull(productivity.getProviderReportedStreaks());

        DifficultyAnalyticsResponse difficulty = difficultyService.calculateDifficulty(null, null, null);
        assertNotNull(difficulty);
        assertNotNull(difficulty.getLatestBreakdownByPlatform());

        PlatformComparisonResponse comparison = comparisonService.comparePlatforms(null, null);
        assertNotNull(comparison);
        assertTrue(comparison.getCombinedSolved() > 0);

        AnalyticsInsightResponse insights = insightService.generateInsights(null, null, null);
        assertNotNull(insights);
        assertNotNull(insights.getInsights());
    }
}
