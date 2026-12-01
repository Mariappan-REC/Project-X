package com.projectx.backend.persistence.service;

import tools.jackson.databind.ObjectMapper;
import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.provider.*;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PlatformServicePersistenceWiringTest {

    @TempDir
    Path tempDir;

    private PlatformPersistenceService mockPersistence;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockPersistence = mock(PlatformPersistenceService.class);
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("LeetCode: Live fetch calls persistence, but cache hit does NOT call persistence")
    void testLeetCodePersistenceWiring() throws Exception {
        LeetCodePublicGraphQLProvider live = mock(LeetCodePublicGraphQLProvider.class);
        LeetCodeManualImportProvider manual = mock(LeetCodeManualImportProvider.class);
        LeetCodeSampleDataProvider sample = mock(LeetCodeSampleDataProvider.class);

        Path configPath = tempDir.resolve("leetcode-config.json");
        LeetCodeService service = new LeetCodeService(live, manual, sample, objectMapper, configPath.toString(), mockPersistence);

        LeetCodeStats liveStats = LeetCodeStats.builder()
                .username("test_user")
                .solved(100)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(Instant.now().toString())
                .build();
        when(live.fetchStats("test_user")).thenReturn(liveStats);

        // 1. Update config triggers refresh
        service.updateConfig("test_user");
        verify(mockPersistence, times(1)).persistLeetCode(eq(liveStats), any(Instant.class), eq("LEETCODE_PUBLIC_GRAPHQL"), eq(false));

        // 2. Cache hit: calling getStats() within cache duration must NOT call persistence again
        LeetCodeStats cached = service.getStats();
        assertNotNull(cached);
        verify(mockPersistence, times(1)).persistLeetCode(any(), any(), any(), anyBoolean()); // Count remains 1!

        // 3. Reset to sample triggers recordDeactivation
        service.resetToSample();
        verify(mockPersistence, times(1)).recordDeactivation("LEETCODE", "test_user");
    }

    @Test
    @DisplayName("GeeksforGeeks: Live fetch failure calls recordSyncFailure")
    void testGeeksForGeeksPersistenceWiring() throws Exception {
        GeeksForGeeksCommunityApiProvider comm = mock(GeeksForGeeksCommunityApiProvider.class);
        GeeksForGeeksManualImportProvider manual = mock(GeeksForGeeksManualImportProvider.class);
        GeeksForGeeksSampleDataProvider sample = mock(GeeksForGeeksSampleDataProvider.class);

        Path configPath = tempDir.resolve("gfg-config.json");
        GeeksForGeeksService service = new GeeksForGeeksService(comm, manual, sample, objectMapper, configPath.toString(), mockPersistence);

        when(comm.fetchStats("fail_user")).thenThrow(new RuntimeException("Simulated GFG network timeout"));

        service.updateConfig("fail_user");

        verify(mockPersistence, times(1)).recordSyncFailure(
                eq("GEEKSFORGEEKS"), eq("fail_user"), eq("GEEKSFORGEEKS_COMMUNITY_API"), any(Instant.class), contains("network timeout"), eq(false));
    }

    @Test
    @DisplayName("CodeChef: Live fetch calls persistCodeChef, reset calls recordDeactivation")
    void testCodeChefPersistenceWiring() throws Exception {
        CodeChefCommunityApiProvider comm = mock(CodeChefCommunityApiProvider.class);
        CodeChefManualImportProvider manual = mock(CodeChefManualImportProvider.class);
        CodeChefSampleDataProvider sample = mock(CodeChefSampleDataProvider.class);

        Path configPath = tempDir.resolve("codechef-config.json");
        CodeChefService service = new CodeChefService(comm, manual, sample, objectMapper, configPath.toString(), mockPersistence);

        CodeChefStats stats = CodeChefStats.builder()
                .username("chef_user")
                .solved(1)
                .rating(null) // Unrated
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(Instant.now().toString())
                .build();
        when(comm.fetchStats("chef_user")).thenReturn(stats);

        service.updateConfig("chef_user");
        verify(mockPersistence, times(1)).persistCodeChef(any(CodeChefStats.class), any(Instant.class), eq("CODECHEF_COMMUNITY_API"), eq(false));

        // Calling getStats() within cache duration does NOT invoke persistence
        service.getStats();
        verify(mockPersistence, times(1)).persistCodeChef(any(), any(), any(), anyBoolean());

        service.resetToSample();
        verify(mockPersistence, times(1)).recordDeactivation("CODECHEF", "chef_user");
    }
}
