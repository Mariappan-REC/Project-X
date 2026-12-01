package com.projectx.backend.controller;

import com.projectx.backend.dto.*;
import com.projectx.backend.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class AnalyticsControllerIntegrationTest {

    @Autowired
    private AnalyticsController controller;

    @Test
    @DisplayName("GET /api/analytics/summary returns 200 OK and valid summary response")
    void testGetSummary() {
        ResponseEntity<AnalyticsSummaryResponse> res = controller.getSummary(null, null, null);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals("ALL", res.getBody().getPlatformFilter());
        assertNotNull(res.getBody().getAvailableDifficultyMetrics());
        assertNotNull(res.getBody().getDataQualityNotes());
    }

    @Test
    @DisplayName("GET /api/analytics/velocity returns 200 OK and velocity metadata")
    void testGetVelocity() {
        ResponseEntity<CodingVelocityResponse> res = controller.getVelocity(null, null, null);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals("ALL", res.getBody().getPlatformFilter());
        assertNotNull(res.getBody().getAvailability());
        assertTrue(res.getBody().isPreservesProviderCorrections());
    }

    @Test
    @DisplayName("GET /api/analytics/productivity returns 200 OK and productivity metadata")
    void testGetProductivity() {
        ResponseEntity<ProductivityAnalyticsResponse> res = controller.getProductivity(null, null, null);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals("ALL", res.getBody().getPlatformFilter());
        assertNotNull(res.getBody().getMetricSemanticsNote());
    }

    @Test
    @DisplayName("GET /api/analytics/difficulty returns 200 OK and difficulty breakdowns")
    void testGetDifficulty() {
        ResponseEntity<DifficultyAnalyticsResponse> res = controller.getDifficulty(null, null, null);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals("ALL", res.getBody().getPlatformFilter());
        assertNotNull(res.getBody().getSemanticNote());
    }

    @Test
    @DisplayName("GET /api/analytics/platform-comparison returns 200 OK and comparison data")
    void testGetPlatformComparison() {
        ResponseEntity<PlatformComparisonResponse> res = controller.getPlatformComparison(null, null);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertNotNull(res.getBody().getPlatforms());
        assertNotNull(res.getBody().getComparisonNote());
    }

    @Test
    @DisplayName("GET /api/analytics/insights returns 200 OK and deterministic insights")
    void testGetInsights() {
        ResponseEntity<AnalyticsInsightResponse> res = controller.getInsights(null, null, null);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals("ALL", res.getBody().getPlatformFilter());
        assertNotNull(res.getBody().getInsights());
        assertNotNull(res.getBody().getSafeguardNote());
    }

    @Test
    @DisplayName("GET /api/analytics/goal-projection returns 200 OK and projection metadata")
    void testGetGoalProjection() {
        ResponseEntity<GoalProjectionResponse> res = controller.getGoalProjection(null, 400, 2.0, null);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(400, res.getBody().getTargetSolved());
        assertNotNull(res.getBody().getPlannedProjection());
        assertNotNull(res.getBody().getHistoricalProjection());
    }

    @Test
    @DisplayName("GET /api/analytics/milestones returns 200 OK and milestone array")
    void testGetMilestones() {
        ResponseEntity<MilestoneAnalyticsResponse> res = controller.getMilestones("ALL");
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals("ALL", res.getBody().getPlatform());
        assertNotNull(res.getBody().getMilestones());
        assertFalse(res.getBody().getMilestones().isEmpty());
    }

    @Test
    @DisplayName("Invalid platform filter throws ValidationException")
    void testInvalidPlatformThrowsValidationException() {
        assertThrows(ValidationException.class, () -> controller.getSummary("HACKERRANK", null, null));
        assertThrows(ValidationException.class, () -> controller.getVelocity("HACKERRANK", null, null));
        assertThrows(ValidationException.class, () -> controller.getProductivity("HACKERRANK", null, null));
        assertThrows(ValidationException.class, () -> controller.getDifficulty("HACKERRANK", null, null));
        assertThrows(ValidationException.class, () -> controller.getInsights("HACKERRANK", null, null));
    }

    @Test
    @DisplayName("Invalid date range throws ValidationException")
    void testInvalidDateRangeThrowsValidationException() {
        LocalDate from = LocalDate.parse("2026-12-01");
        LocalDate to = LocalDate.parse("2026-11-01");

        assertThrows(ValidationException.class, () -> controller.getSummary(null, from, to));
        assertThrows(ValidationException.class, () -> controller.getVelocity(null, from, to));
        assertThrows(ValidationException.class, () -> controller.getProductivity(null, from, to));
        assertThrows(ValidationException.class, () -> controller.getDifficulty(null, from, to));
        assertThrows(ValidationException.class, () -> controller.getPlatformComparison(from, to));
        assertThrows(ValidationException.class, () -> controller.getInsights(null, from, to));
    }
}
