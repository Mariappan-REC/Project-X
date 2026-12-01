package com.projectx.backend.migration.mapper;

import com.projectx.backend.dto.CodeChefRatingHistory;
import com.projectx.backend.persistence.entity.ContestHistory;
import com.projectx.backend.persistence.entity.PlatformAccount;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ContestHistoryMapperTest {

    private final ContestHistoryMapper mapper = new ContestHistoryMapper();

    @Test
    @DisplayName("Maps CodeChef contest participation with rating deltas and seconds timestamp")
    void testMapContestHistorySeconds() {
        PlatformAccount account = PlatformAccount.builder().platform("CODECHEF").username("user").build();
        CodeChefRatingHistory rh = CodeChefRatingHistory.builder()
                .contestCode("START100")
                .contestName("Starters 100")
                .rating(1450)
                .ratingChange(50)
                .rank(120)
                .timestamp(1700000000L) // epoch seconds
                .build();

        ContestHistory ch = mapper.mapCodeChefRatingHistory(account, rh, Instant.now());

        assertNotNull(ch);
        assertEquals("START100", ch.getContestCode());
        assertEquals("Starters 100", ch.getContestName());
        assertEquals(1450.0, ch.getRatingAfter());
        assertEquals(50.0, ch.getRatingChange());
        assertEquals(1400.0, ch.getRatingBefore(), "1450 - 50 = 1400");
        assertTrue(ch.isRated());
        assertEquals("LEGACY_JSON_CACHE", ch.getMigrationOrigin());
    }

    @Test
    @DisplayName("Detects epoch milliseconds when timestamp exceeds 10 billion")
    void testMapContestHistoryMilliseconds() {
        PlatformAccount account = PlatformAccount.builder().platform("CODECHEF").username("user").build();
        CodeChefRatingHistory rh = CodeChefRatingHistory.builder()
                .contestCode("START101")
                .contestName("Starters 101")
                .timestamp(1700000000000L) // epoch ms
                .build();

        ContestHistory ch = mapper.mapCodeChefRatingHistory(account, rh, Instant.now());

        assertNotNull(ch);
        assertNotNull(ch.getContestDate());
        assertNotNull(ch.getContestTimestamp());
    }
}
