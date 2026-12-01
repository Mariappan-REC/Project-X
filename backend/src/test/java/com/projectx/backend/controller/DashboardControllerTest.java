package com.projectx.backend.controller;

import com.projectx.backend.dto.DashboardResponse;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.DashboardService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
class DashboardControllerTest {

    @Autowired
    private DashboardController dashboardController;

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private LeetCodeService leetCodeService;

    @Autowired
    private GeeksForGeeksService geeksForGeeksService;

    @Autowired
    private CodeChefService codeChefService;

    @BeforeEach
    @AfterEach
    void resetCleanState() {
        if (leetCodeService != null) {
            leetCodeService.resetToSample();
        }
        if (geeksForGeeksService != null) {
            geeksForGeeksService.resetToSample();
        }
        if (codeChefService != null) {
            codeChefService.resetToSample();
        }
    }

    @Test
    void testGetDashboardDataDirectly() {
        DashboardController controller = new DashboardController(dashboardService);
        DashboardResponse response = controller.getDashboardData();

        assertNotNull(response);
        assertNotNull(response.getLeetcode());
        assertNotNull(response.getGeeksforgeeks());
        assertNotNull(response.getCodechef());

        assertEquals(450, response.getLeetcode().getSolved());
        assertEquals(320, response.getGeeksforgeeks().getSolved());
        assertEquals(180, response.getCodechef().getSolved());

        int expectedTotal = response.getLeetcode().getSolved()
                + response.getGeeksforgeeks().getSolved()
                + response.getCodechef().getSolved();

        assertEquals(expectedTotal, response.getTotalSolved());
        assertEquals(950, response.getTotalSolved());
        assertEquals(0, response.getConnectedPlatformsCount());
    }

    @Test
    void testSpringContextLoadsController() {
        assertNotNull(dashboardController);
        DashboardResponse response = dashboardController.getDashboardData();
        assertNotNull(response);
        assertEquals(950, response.getTotalSolved());
        assertEquals(0, response.getConnectedPlatformsCount());
    }
}
