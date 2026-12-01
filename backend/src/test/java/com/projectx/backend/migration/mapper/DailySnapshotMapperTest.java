package com.projectx.backend.migration.mapper;

import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DailySnapshotMapperTest {

    private final DailySnapshotMapper mapper = new DailySnapshotMapper();

    @Test
    @DisplayName("Maps LeetCode stats and derives IST snapshot date")
    void testMapLeetCode() {
        PlatformAccount account = PlatformAccount.builder().platform("LEETCODE").username("coder_lc").build();
        LeetCodeStats stats = LeetCodeStats.builder()
                .username("coder_lc")
                .solved(337)
                .easySolved(222)
                .mediumSolved(106)
                .hardSolved(9)
                .acceptedSubmissions(551)
                .totalSubmissions(784)
                .acceptanceRate(70.28)
                .contestRating(1368.9)
                .contestGlobalRanking(801951)
                .streak(0)
                .maxStreak(104)
                .totalActiveDays(178)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved("2026-11-27T13:05:20.631661500Z")
                .build();

        DailySnapshot snapshot = mapper.mapLeetCode(account, stats);

        assertNotNull(snapshot);
        // 13:05:20 UTC + 5:30 = 18:35:20 IST -> still 2026-11-27
        assertEquals(LocalDate.of(2026, 11, 27), snapshot.getSnapshotDate());
        assertEquals(337, snapshot.getTotalSolved());
        assertEquals(222, snapshot.getEasySolved());
        assertEquals(106, snapshot.getMediumSolved());
        assertEquals(9, snapshot.getHardSolved());
        assertEquals(1368.9, snapshot.getContestRating());
        assertEquals(801951, snapshot.getGlobalRank());
        assertEquals("LIVE", snapshot.getProvenance());
        assertEquals("LEGACY_JSON_CACHE", snapshot.getMigrationOrigin());
    }

    @Test
    @DisplayName("Derives next calendar day when UTC timestamp crosses 18:30 UTC into IST next day")
    void testISTSnapshotDateBoundary() {
        PlatformAccount account = PlatformAccount.builder().platform("LEETCODE").username("coder_lc").build();
        LeetCodeStats stats = LeetCodeStats.builder()
                .username("coder_lc")
                .solved(337)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved("2026-11-27T19:00:00.000Z") // 19:00 UTC = 00:30 IST on Nov 28
                .build();

        DailySnapshot snapshot = mapper.mapLeetCode(account, stats);
        assertNotNull(snapshot);
        assertEquals(LocalDate.of(2026, 11, 28), snapshot.getSnapshotDate());
    }

    @Test
    @DisplayName("Maps CodeChef unrated metrics with preserved nulls")
    void testMapCodeChefUnrated() {
        PlatformAccount account = PlatformAccount.builder().platform("CODECHEF").username("coder_cc").build();
        CodeChefStats stats = CodeChefStats.builder()
                .username("coder_cc")
                .solved(1)
                .practiceSolved(1)
                .rating(null)
                .maxRating(null)
                .stars(null)
                .division(null)
                .globalRank(null)
                .countryRank(null)
                .currentStreak(0)
                .maxStreak(1)
                .totalActiveDays(1)
                .totalSubmissions(1)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved("2026-11-27T10:55:27.686924200Z")
                .build();

        DailySnapshot snapshot = mapper.mapCodeChef(account, stats);

        assertNotNull(snapshot);
        assertEquals(1, snapshot.getTotalSolved());
        assertEquals(1, snapshot.getCodingScore());
        assertNull(snapshot.getContestRating(), "Rating must remain null");
        assertNull(snapshot.getStars(), "Stars must remain null");
        assertNull(snapshot.getDivision(), "Division must remain null");
        assertNull(snapshot.getGlobalRank(), "Global rank must remain null");
        assertEquals(0, snapshot.getCurrentStreak());
    }

    @Test
    @DisplayName("Maps GeeksForGeeks stats preserving scores and difficulty breakdown")
    void testMapGeeksForGeeks() {
        PlatformAccount account = PlatformAccount.builder().platform("GEEKSFORGEEKS").username("coder_gfg").build();
        GeeksForGeeksStats stats = GeeksForGeeksStats.builder()
                .username("coder_gfg")
                .solved(3)
                .basicSolved(2)
                .easySolved(1)
                .mediumSolved(0)
                .hardSolved(0)
                .schoolSolved(0)
                .score(4)
                .practicePoints(4)
                .currentStreak(1)
                .maxStreak(2)
                .totalActiveDays(3)
                .totalSubmissions(3)
                .provenance(DataProvenance.LIVE)
                .lastRetrieved("2026-11-27T13:05:25.751456200Z")
                .build();

        DailySnapshot snapshot = mapper.mapGeeksForGeeks(account, stats);

        assertNotNull(snapshot);
        assertEquals(3, snapshot.getTotalSolved());
        assertEquals(2, snapshot.getBasicSolved());
        assertEquals(1, snapshot.getEasySolved());
        assertEquals(0, snapshot.getMediumSolved());
        assertEquals(4, snapshot.getCodingScore());
        assertNull(snapshot.getMonthlyScore(), "Unspecified monthly score must be null");
    }

    @Test
    @DisplayName("Returns null when observation timestamp is missing")
    void testMissingTimestampReturnsNull() {
        PlatformAccount account = PlatformAccount.builder().platform("LEETCODE").username("test").build();
        LeetCodeStats stats = LeetCodeStats.builder().username("test").lastRetrieved(null).build();
        assertNull(mapper.mapLeetCode(account, stats));
    }
}
