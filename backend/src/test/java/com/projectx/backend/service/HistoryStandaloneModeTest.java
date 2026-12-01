package com.projectx.backend.service;

import com.projectx.backend.dto.HistoricalProgressResponse;
import com.projectx.backend.dto.HistoricalSnapshotResponse;
import com.projectx.backend.dto.HistoryPageResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class HistoryStandaloneModeTest {

    @Autowired
    private HistoryService historyService;

    @Test
    @DisplayName("Standalone JSON-only mode: getSnapshots returns empty collection cleanly without error")
    void testGetSnapshotsInStandaloneMode() {
        HistoryPageResponse<HistoricalSnapshotResponse> page = historyService.getSnapshots(
                null, null, null, null, 0, 20);

        assertNotNull(page);
        assertEquals(0, page.getTotalElements());
        assertTrue(page.getContent().isEmpty());
    }

    @Test
    @DisplayName("Standalone JSON-only mode: getProgress returns empty progress trajectory cleanly")
    void testGetProgressInStandaloneMode() {
        HistoricalProgressResponse resp = historyService.getProgress(null, null, null);

        assertNotNull(resp);
        assertEquals(0, resp.getAvailableObservations());
        assertTrue(resp.getObservationPoints().isEmpty());
    }
}
