package com.projectx.backend.migration.mapper;

import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * Mapper for creating DailySnapshot entities from cached platform statistics.
 * Derives snapshotDate in Asia/Kolkata while storing observedAt in UTC.
 * Preserves nullable metrics to distinguish unrated/unsupported metrics from zero.
 */
@Component
public class DailySnapshotMapper {

    public static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");
    public static final String DEFAULT_MIGRATION_ORIGIN = "LEGACY_JSON_CACHE";

    public DailySnapshot mapLeetCode(PlatformAccount account, LeetCodeStats stats) {
        if (stats == null) return null;
        Instant observedAt = parseInstant(stats.getLastRetrieved());
        if (observedAt == null) return null;

        LocalDate snapshotDate = observedAt.atZone(IST_ZONE).toLocalDate();
        String prov = stats.getProvenance() != null ? stats.getProvenance().name() : "LIVE";

        Integer globalRank = stats.getContestGlobalRanking() != null 
                ? stats.getContestGlobalRanking() 
                : (stats.getRanking() > 0 ? stats.getRanking() : null);

        Integer currentStreak = stats.getStreak();

        return DailySnapshot.builder()
                .account(account)
                .snapshotDate(snapshotDate)
                .totalSolved(stats.getSolved())
                .easySolved(stats.getEasySolved())
                .mediumSolved(stats.getMediumSolved())
                .hardSolved(stats.getHardSolved())
                .acceptedSubmissions(stats.getAcceptedSubmissions())
                .totalSubmissions(stats.getTotalSubmissions())
                .acceptanceRate(stats.getAcceptanceRate())
                .contestRating(stats.getContestRating())
                .globalRank(globalRank)
                .currentStreak(currentStreak)
                .maxStreak(stats.getMaxStreak())
                .totalActiveDays(stats.getTotalActiveDays())
                .provenance(prov)
                .migrationOrigin(DEFAULT_MIGRATION_ORIGIN)
                .observedAt(observedAt)
                .build();
    }

    public DailySnapshot mapGeeksForGeeks(PlatformAccount account, GeeksForGeeksStats stats) {
        if (stats == null) return null;
        Instant observedAt = parseInstant(stats.getLastRetrieved());
        if (observedAt == null) return null;

        LocalDate snapshotDate = observedAt.atZone(IST_ZONE).toLocalDate();
        String prov = stats.getProvenance() != null ? stats.getProvenance().name() : "LIVE";

        Integer codingScore = stats.getScore() != null ? stats.getScore() : stats.getPracticePoints();
        Integer currentStreak = stats.getCurrentStreak() != null ? stats.getCurrentStreak() : stats.getStreak();

        return DailySnapshot.builder()
                .account(account)
                .snapshotDate(snapshotDate)
                .totalSolved(stats.getSolved())
                .basicSolved(stats.getBasicSolved())
                .easySolved(stats.getEasySolved())
                .mediumSolved(stats.getMediumSolved())
                .hardSolved(stats.getHardSolved())
                .schoolSolved(stats.getSchoolSolved())
                .codingScore(codingScore)
                .monthlyScore(stats.getMonthlyScore())
                .instituteRank(stats.getInstituteRank())
                .globalRank(stats.getGlobalRank())
                .currentStreak(currentStreak)
                .maxStreak(stats.getMaxStreak())
                .totalActiveDays(stats.getTotalActiveDays())
                .totalSubmissions(stats.getTotalSubmissions())
                .provenance(prov)
                .migrationOrigin(DEFAULT_MIGRATION_ORIGIN)
                .observedAt(observedAt)
                .build();
    }

    public DailySnapshot mapCodeChef(PlatformAccount account, CodeChefStats stats) {
        if (stats == null) return null;
        Instant observedAt = parseInstant(stats.getLastRetrieved());
        if (observedAt == null) return null;

        LocalDate snapshotDate = observedAt.atZone(IST_ZONE).toLocalDate();
        String prov = stats.getProvenance() != null ? stats.getProvenance().name() : "LIVE";

        Double rating = stats.getRating() != null ? stats.getRating().doubleValue() : null;
        Double highestRating = stats.getMaxRating() != null ? stats.getMaxRating().doubleValue() : null;
        Integer currentStreak = stats.getCurrentStreak() != null ? stats.getCurrentStreak() : stats.getStreak();

        return DailySnapshot.builder()
                .account(account)
                .snapshotDate(snapshotDate)
                .totalSolved(stats.getSolved())
                .codingScore(stats.getPracticeSolved())
                .contestRating(rating)
                .highestRating(highestRating)
                .stars(stats.getStars())
                .division(stats.getDivision())
                .globalRank(stats.getGlobalRank())
                .countryRank(stats.getCountryRank())
                .currentStreak(currentStreak)
                .maxStreak(stats.getMaxStreak())
                .totalActiveDays(stats.getTotalActiveDays())
                .totalSubmissions(stats.getTotalSubmissions())
                .provenance(prov)
                .migrationOrigin(DEFAULT_MIGRATION_ORIGIN)
                .observedAt(observedAt)
                .build();
    }

    private Instant parseInstant(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return Instant.parse(text.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
