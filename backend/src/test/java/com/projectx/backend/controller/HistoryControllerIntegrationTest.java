package com.projectx.backend.controller;

import com.projectx.backend.dto.*;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class HistoryControllerIntegrationTest {

    @Autowired
    private HistoryController controller;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    private PlatformAccount lcAccount;

    @BeforeEach
    void setUp() {
        lcAccount = accountRepo.save(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("ctrl_test_user")
                .active(true)
                .build());

        snapshotRepo.save(DailySnapshot.builder()
                .account(lcAccount)
                .snapshotDate(LocalDate.of(2026, 11, 25))
                .totalSolved(335)
                .easySolved(220)
                .mediumSolved(105)
                .hardSolved(10)
                .provenance("LIVE")
                .observedAt(Instant.parse("2026-11-25T12:00:00Z"))
                .build());
    }

    @Test
    @DisplayName("GET /api/history/snapshots - Returns HTTP 200 with paginated snapshots")
    void testGetSnapshotsSuccess() {
        ResponseEntity<HistoryPageResponse<HistoricalSnapshotResponse>> response =
                controller.getSnapshots("LEETCODE", null, null, null, 0, 10);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        HistoryPageResponse<HistoricalSnapshotResponse> body = response.getBody();
        assertNotNull(body);
        assertEquals(0, body.getPage());
        assertEquals(10, body.getSize());
        assertFalse(body.getContent().isEmpty());
        assertEquals("LEETCODE", body.getContent().get(0).getPlatform());
        assertEquals("ctrl_test_user", body.getContent().get(0).getUsername());
        assertEquals(335, body.getContent().get(0).getTotalSolved());
    }

    @Test
    @DisplayName("GET /api/history/snapshots - Rejects invalid platform with ValidationException")
    void testGetSnapshotsInvalidPlatform() {
        assertThrows(ValidationException.class, () ->
                controller.getSnapshots("UNKNOWN_PLATFORM", null, null, null, 0, 20));
    }

    @Test
    @DisplayName("GET /api/history/progress - Returns HTTP 200 with progress trajectory")
    void testGetProgressSuccess() {
        ResponseEntity<HistoricalProgressResponse> response =
                controller.getProgress("LEETCODE", null, null);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        HistoricalProgressResponse body = response.getBody();
        assertNotNull(body);
        assertEquals("LEETCODE", body.getPlatformFilter());
        assertTrue(body.getAvailableObservations() >= 1);
        assertNotNull(body.getCombinedCalculationNote());
    }

    @Test
    @DisplayName("GET /api/history/activity - Returns HTTP 200 with unified active days")
    void testGetActivitySuccess() {
        ResponseEntity<HistoryPageResponse<HistoricalActivityResponse>> response =
                controller.getActivity(null, null, null, null, null, 0, 25);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        HistoryPageResponse<HistoricalActivityResponse> body = response.getBody();
        assertNotNull(body);
        assertNotNull(body.getUnifiedActiveDays());
        assertNotNull(body.getMetricSemanticsNote());
    }

    @Test
    @DisplayName("GET /api/history/contests - Returns HTTP 200 with empty list when no contests exist")
    void testGetContestsEmpty() {
        ResponseEntity<HistoryPageResponse<HistoricalContestResponse>> response =
                controller.getContests(null, null, null, null, 0, 20);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        HistoryPageResponse<HistoricalContestResponse> body = response.getBody();
        assertNotNull(body);
        assertEquals(0, body.getTotalElements());
        assertTrue(body.getContent().isEmpty());
    }

    @Test
    @DisplayName("GET /api/history/sync-logs - Returns HTTP 200 with audit logs")
    void testGetSyncLogsSuccess() {
        ResponseEntity<HistoryPageResponse<SyncHistoryResponse>> response =
                controller.getSyncLogs(null, null, null, null, null, 0, 20);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        HistoryPageResponse<SyncHistoryResponse> body = response.getBody();
        assertNotNull(body);
        assertEquals(0, body.getPage());
    }
}
