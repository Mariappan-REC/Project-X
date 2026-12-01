package com.projectx.backend.controller;

import com.projectx.backend.dto.DatabaseStatusResponse;
import com.projectx.backend.service.DatabaseStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DatabaseStatusControllerTest {

    @Autowired
    private DatabaseStatusController databaseStatusController;

    @Autowired
    private DatabaseStatusService databaseStatusService;

    @Test
    void testGetDatabaseStatusInDefaultStandaloneMode() {
        ResponseEntity<DatabaseStatusResponse> response = databaseStatusController.getDatabaseStatus();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        DatabaseStatusResponse body = response.getBody();
        assertNotNull(body);
        assertFalse(body.isEnabled());
        assertFalse(body.isConnected());
        assertEquals("STANDBY", body.getStatus());
        assertEquals("JSON_FILE_STORAGE", body.getMode());
        assertNotNull(body.getMessage());
        assertNotNull(body.getTimestamp());
        assertNull(body.getHost());
        assertNull(body.getPort());
        assertNull(body.getUsername());
    }

    @Test
    void testDatabaseStatusServiceDirectCall() {
        DatabaseStatusResponse status = databaseStatusService.getDatabaseStatus();
        assertNotNull(status);
        assertNotNull(status.getTimestamp());
        assertEquals("JSON_FILE_STORAGE", status.getMode());
    }
}
