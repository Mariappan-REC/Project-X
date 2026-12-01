package com.projectx.backend.service;

import com.projectx.backend.dto.GoalProjectionResponse;
import com.projectx.backend.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class GoalProjectionServiceTest {

    @Autowired
    private GoalProjectionService goalProjectionService;

    @Autowired
    private MilestoneService milestoneService;

    private int currentTotal;

    @BeforeEach
    void setUp() {
        currentTotal = milestoneService.getCurrentSolved(null);
    }

    @Test
    @DisplayName("Calculates planned goal projection correctly for a future target")
    void testCalculateGoalProjectionNormal() {
        int target = currentTotal + 50;
        double pace = 2.0;
        LocalDate deadline = LocalDate.now(MilestoneService.DEFAULT_ZONE).plusDays(60);

        GoalProjectionResponse res = goalProjectionService.calculateGoalProjection("ALL", target, pace, deadline);

        assertNotNull(res);
        assertEquals("ALL", res.getPlatform());
        assertEquals(currentTotal, res.getCurrentSolved());
        assertEquals(target, res.getTargetSolved());
        assertEquals(50, res.getRemainingProblems());
        assertEquals("IN_PROGRESS", res.getGoalStatus());
        assertNotNull(res.getPlannedProjection());
        assertEquals(25L, res.getPlannedProjection().getEstimatedDaysRemaining());
        assertEquals(14.0, res.getPlannedProjection().getPlannedWeeklyProgress());
        assertEquals(60.0, res.getPlannedProjection().getPlannedMonthlyProgress());
        assertNotNull(res.getPlannedProjection().getRequiredDailyPace());
        assertTrue(res.getPlannedProjection().getRequiredDailyPace() > 0.0);
    }

    @Test
    @DisplayName("Returns ACHIEVED status when target is less than or equal to current solved")
    void testCalculateGoalProjectionAchieved() {
        int target = currentTotal - 10;
        GoalProjectionResponse res = goalProjectionService.calculateGoalProjection("ALL", target, 1.0, null);

        assertNotNull(res);
        assertEquals("ACHIEVED", res.getGoalStatus());
        assertEquals(0, res.getRemainingProblems());
        assertEquals(100.0, res.getCompletionPercentage());
        assertEquals(0L, res.getPlannedProjection().getEstimatedDaysRemaining());
        assertEquals("ALREADY_ACHIEVED", res.getPlannedProjection().getPaceFeasibility());
    }

    @Test
    @DisplayName("Historical pace projection returns INSUFFICIENT_DATA when snapshot criteria not met")
    void testHistoricalPaceInsufficientData() {
        GoalProjectionResponse res = goalProjectionService.calculateGoalProjection("ALL", currentTotal + 100, 1.0, null);

        assertNotNull(res.getHistoricalProjection());
        assertEquals("INSUFFICIENT_DATA", res.getHistoricalProjection().getStatus());
        assertNotNull(res.getHistoricalProjection().getEligibilityReason());
        assertNull(res.getHistoricalProjection().getEstimatedDaysRemaining());
    }

    @Test
    @DisplayName("Throws ValidationException on negative or zero target solved")
    void testInvalidTarget() {
        assertThrows(ValidationException.class, () ->
                goalProjectionService.calculateGoalProjection("ALL", 0, 1.0, null));
        assertThrows(ValidationException.class, () ->
                goalProjectionService.calculateGoalProjection("ALL", -50, 1.0, null));
    }

    @Test
    @DisplayName("Throws ValidationException on non-positive daily pace")
    void testInvalidPace() {
        assertThrows(ValidationException.class, () ->
                goalProjectionService.calculateGoalProjection("ALL", 500, 0.0, null));
        assertThrows(ValidationException.class, () ->
                goalProjectionService.calculateGoalProjection("ALL", 500, -1.5, null));
    }

    @Test
    @DisplayName("Throws ValidationException on past or today target deadline")
    void testInvalidTargetDate() {
        LocalDate today = LocalDate.now(MilestoneService.DEFAULT_ZONE);
        assertThrows(ValidationException.class, () ->
                goalProjectionService.calculateGoalProjection("ALL", 500, 1.0, today));
        assertThrows(ValidationException.class, () ->
                goalProjectionService.calculateGoalProjection("ALL", 500, 1.0, today.minusDays(1)));
    }
}
