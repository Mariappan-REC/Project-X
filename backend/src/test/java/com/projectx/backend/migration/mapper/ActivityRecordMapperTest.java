package com.projectx.backend.migration.mapper;

import com.projectx.backend.persistence.entity.ActivityRecord;
import com.projectx.backend.persistence.entity.PlatformAccount;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ActivityRecordMapperTest {

    private final ActivityRecordMapper mapper = new ActivityRecordMapper();

    @Test
    @DisplayName("Parses UNIX epoch seconds from LeetCode calendar into IST LocalDate")
    void testMapLeetCodeEpochCalendar() {
        PlatformAccount account = PlatformAccount.builder().platform("LEETCODE").username("coder_lc").build();
        // 1769817600 = 2026-01-31 00:00:00 UTC
        Map<String, Integer> calendar = Map.of(
                "1769817600", 5,
                "1769904000", 8
        );

        List<ActivityRecord> records = mapper.mapSubmissionCalendar(account, calendar, Instant.now(), "LEETCODE");

        assertEquals(2, records.size());
        ActivityRecord r1 = records.stream()
                .filter(r -> r.getActivityCount() == 5)
                .findFirst()
                .orElseThrow();

        assertEquals(LocalDate.of(2026, 1, 31), r1.getActivityDate());
        assertEquals("SUBMISSIONS", r1.getActivityType());
        assertEquals("LEETCODE_CALENDAR", r1.getSource());
        assertEquals("LIVE", r1.getProvenance());
        assertEquals("LEGACY_JSON_CACHE", r1.getMigrationOrigin());
    }

    @Test
    @DisplayName("Parses ISO date strings from GFG/CodeChef calendar")
    void testMapIsoDateCalendar() {
        PlatformAccount account = PlatformAccount.builder().platform("GEEKSFORGEEKS").username("coder_gfg").build();
        Map<String, Integer> calendar = Map.of(
                "2026-11-24", 1,
                "2026-11-25", 1,
                "2026-11-27", 1
        );

        List<ActivityRecord> records = mapper.mapSubmissionCalendar(account, calendar, Instant.now(), "GEEKSFORGEEKS");

        assertEquals(3, records.size());
        assertTrue(records.stream().anyMatch(r -> r.getActivityDate().equals(LocalDate.of(2026, 11, 27))));
        assertEquals("GEEKSFORGEEKS_CALENDAR", records.get(0).getSource());
    }

    @Test
    @DisplayName("Skips zero or negative count activity entries")
    void testSkipsZeroOrNegativeCounts() {
        PlatformAccount account = PlatformAccount.builder().platform("CODECHEF").username("coder_cc").build();
        Map<String, Integer> calendar = Map.of(
                "2026-03-03", 1,
                "2026-03-04", 0,
                "2026-03-05", -2
        );

        List<ActivityRecord> records = mapper.mapSubmissionCalendar(account, calendar, Instant.now(), "CODECHEF");
        assertEquals(1, records.size());
        assertEquals(LocalDate.of(2026, 3, 3), records.get(0).getActivityDate());
    }
}
