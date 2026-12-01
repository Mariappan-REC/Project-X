package com.projectx.backend.service;

import com.projectx.backend.dto.MilestoneAnalyticsResponse;
import com.projectx.backend.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class MilestoneServiceTest {

    @Autowired
    private MilestoneService milestoneService;

    @Test
    @DisplayName("Combined milestones contains standard thresholds and identifies next milestone")
    void testCalculateCombinedMilestones() {
        MilestoneAnalyticsResponse res = milestoneService.calculateMilestones("ALL");

        assertNotNull(res);
        assertEquals("ALL", res.getPlatform());
        assertTrue(res.getCurrentSolved() >= 0);
        assertNotNull(res.getMilestones());
        assertEquals(10, res.getMilestones().size());

        // Verify thresholds order
        assertEquals(50, res.getMilestones().get(0).getThreshold());
        assertEquals(100, res.getMilestones().get(1).getThreshold());
        assertEquals(250, res.getMilestones().get(2).getThreshold());
        assertEquals(350, res.getMilestones().get(3).getThreshold());
        assertEquals(500, res.getMilestones().get(4).getThreshold());

        // Next milestone should be identified if current < 5000
        if (res.getCurrentSolved() < 5000) {
            assertNotNull(res.getNextMilestone());
            assertTrue(res.getNextMilestone().getThreshold() > res.getCurrentSolved());
            assertEquals(res.getNextMilestone().getThreshold() - res.getCurrentSolved(),
                    res.getNextMilestone().getRemainingProblems());
        }
    }

    @Test
    @DisplayName("LeetCode milestones evaluates LeetCode-specific thresholds")
    void testLeetCodeMilestones() {
        MilestoneAnalyticsResponse res = milestoneService.calculateMilestones("LEETCODE");

        assertNotNull(res);
        assertEquals("LEETCODE", res.getPlatform());
        assertNotNull(res.getMilestones());
        assertFalse(res.getMilestones().isEmpty());
        assertEquals(50, res.getMilestones().get(0).getThreshold());
    }

    @Test
    @DisplayName("GeeksforGeeks milestones evaluates GFG-specific thresholds")
    void testGeeksForGeeksMilestones() {
        MilestoneAnalyticsResponse res = milestoneService.calculateMilestones("GEEKSFORGEEKS");

        assertNotNull(res);
        assertEquals("GEEKSFORGEEKS", res.getPlatform());
        assertEquals(5, res.getMilestones().get(0).getThreshold());
    }

    @Test
    @DisplayName("CodeChef milestones evaluates CodeChef-specific thresholds")
    void testCodeChefMilestones() {
        MilestoneAnalyticsResponse res = milestoneService.calculateMilestones("CODECHEF");

        assertNotNull(res);
        assertEquals("CODECHEF", res.getPlatform());
        assertEquals(5, res.getMilestones().get(0).getThreshold());
    }

    @Test
    @DisplayName("Throws ValidationException on unknown platform")
    void testInvalidPlatform() {
        assertThrows(ValidationException.class, () ->
                milestoneService.calculateMilestones("HACKERRANK"));
    }
}
