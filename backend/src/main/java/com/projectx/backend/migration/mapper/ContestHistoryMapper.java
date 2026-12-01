package com.projectx.backend.migration.mapper;

import com.projectx.backend.dto.CodeChefRatingHistory;
import com.projectx.backend.persistence.entity.ContestHistory;
import com.projectx.backend.persistence.entity.PlatformAccount;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Mapper for creating ContestHistory entities from platform contest participations.
 * Differentiates epoch seconds vs epoch milliseconds and preserves rating shift metrics.
 */
@Component
public class ContestHistoryMapper {

    public ContestHistory mapCodeChefRatingHistory(PlatformAccount account, 
                                                   CodeChefRatingHistory history, 
                                                   Instant observedAt) {
        if (account == null || history == null || history.getContestCode() == null) {
            return null;
        }

        Instant contestTimestamp = null;
        LocalDate contestDate = null;

        if (history.getTimestamp() != null && history.getTimestamp() > 0) {
            long ts = history.getTimestamp();
            if (ts > 10_000_000_000L) { // Milliseconds
                contestTimestamp = Instant.ofEpochMilli(ts);
            } else { // Seconds
                contestTimestamp = Instant.ofEpochSecond(ts);
            }
            contestDate = contestTimestamp.atZone(DailySnapshotMapper.IST_ZONE).toLocalDate();
        } else if (history.getDate() != null && !history.getDate().trim().isEmpty()) {
            try {
                contestDate = LocalDate.parse(history.getDate().trim());
                contestTimestamp = contestDate.atStartOfDay(DailySnapshotMapper.IST_ZONE).toInstant();
            } catch (DateTimeParseException ignored) {
            }
        }

        Double ratingAfter = history.getRating() != null ? history.getRating().doubleValue() : null;
        Double ratingChange = history.getRatingChange() != null ? history.getRatingChange().doubleValue() : null;
        Double ratingBefore = (ratingAfter != null && ratingChange != null) ? (ratingAfter - ratingChange) : null;

        String contestName = history.getContestName() != null && !history.getContestName().trim().isEmpty()
                ? history.getContestName().trim()
                : history.getContestCode().trim();

        return ContestHistory.builder()
                .account(account)
                .contestCode(history.getContestCode().trim())
                .contestName(contestName)
                .contestDate(contestDate)
                .contestTimestamp(contestTimestamp)
                .contestRank(history.getRank())
                .ratingBefore(ratingBefore)
                .ratingAfter(ratingAfter)
                .ratingChange(ratingChange)
                .rated(true)
                .provenance("LIVE")
                .migrationOrigin(DailySnapshotMapper.DEFAULT_MIGRATION_ORIGIN)
                .observedAt(observedAt != null ? observedAt : Instant.now())
                .build();
    }
}
