package com.projectx.backend.service;

import com.projectx.backend.dto.DifficultyAnalyticsResponse;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Service evaluating platform-specific difficulty distributions, percentages,
 * and historical progression without cross-platform difficulty conflation.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class DifficultyAnalyticsService {

    private static final Set<String> ALLOWED_PLATFORMS = Set.of("LEETCODE", "GEEKSFORGEEKS", "CODECHEF");

    private final ObjectProvider<DailySnapshotRepository> snapshotRepoProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceProvider;
    private final DashboardService dashboardService;

    public DifficultyAnalyticsService(
            ObjectProvider<DailySnapshotRepository> snapshotRepoProvider,
            ObjectProvider<PlatformPersistenceService> persistenceProvider,
            DashboardService dashboardService) {
        this.snapshotRepoProvider = snapshotRepoProvider;
        this.persistenceProvider = persistenceProvider;
        this.dashboardService = dashboardService;
    }

    private boolean isDatabaseAvailable() {
        PlatformPersistenceService persistence = persistenceProvider.getIfAvailable();
        return persistence != null && persistence.isPersistenceActive() && snapshotRepoProvider.getIfAvailable() != null;
    }

    private String normalizePlatform(String platform) {
        if (platform == null || platform.isBlank() || "ALL".equalsIgnoreCase(platform.trim())) {
            return null;
        }
        String clean = platform.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_PLATFORMS.contains(clean)) {
            throw new ValidationException("Invalid platform: '" + platform + "'. Allowed values: LEETCODE, GEEKSFORGEEKS, CODECHEF");
        }
        return clean;
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException("The 'from' date (" + from + ") cannot be after 'to' date (" + to + ")");
        }
    }

    public DifficultyAnalyticsResponse calculateDifficulty(String platform, LocalDate from, LocalDate to) {
        String normPlatform = normalizePlatform(platform);
        validateDateRange(from, to);

        if (!isDatabaseAvailable()) {
            return buildFallbackDifficulty(normPlatform, from, to);
        }

        List<DailySnapshot> snapshots = snapshotRepoProvider.getIfAvailable().findActiveProgressSnapshots(normPlatform, from, to);
        if (snapshots.isEmpty()) {
            return buildFallbackDifficulty(normPlatform, from, to);
        }

        // Group snapshots by platform in chronological order
        Map<String, List<DailySnapshot>> platformSnapshots = new LinkedHashMap<>();
        for (DailySnapshot s : snapshots) {
            String p = s.getAccount().getPlatform().toUpperCase(Locale.ROOT);
            platformSnapshots.computeIfAbsent(p, k -> new ArrayList<>()).add(s);
        }

        Map<String, Map<String, Integer>> latestBreakdown = new LinkedHashMap<>();
        Map<String, Map<String, Double>> difficultyPercentages = new LinkedHashMap<>();
        List<DifficultyAnalyticsResponse.DifficultyProgressionItem> progression = new ArrayList<>();
        Map<String, Object> coverage = new LinkedHashMap<>();

        for (Map.Entry<String, List<DailySnapshot>> entry : platformSnapshots.entrySet()) {
            String p = entry.getKey();
            List<DailySnapshot> snaps = entry.getValue();
            DailySnapshot earliest = snaps.get(0);
            DailySnapshot latest = snaps.get(snaps.size() - 1);

            Map<String, Integer> tiers = new LinkedHashMap<>();
            if ("LEETCODE".equals(p)) {
                if (latest.getEasySolved() != null) tiers.put("EASY", latest.getEasySolved());
                if (latest.getMediumSolved() != null) tiers.put("MEDIUM", latest.getMediumSolved());
                if (latest.getHardSolved() != null) tiers.put("HARD", latest.getHardSolved());
                if (latest.getTotalSolved() != null) tiers.put("TOTAL", latest.getTotalSolved());
                coverage.put("LEETCODE_TIERS_SUPPORTED", List.of("EASY", "MEDIUM", "HARD"));

                // Progression
                addProgressionItem(progression, p, "EASY", earliest.getEasySolved(), latest.getEasySolved());
                addProgressionItem(progression, p, "MEDIUM", earliest.getMediumSolved(), latest.getMediumSolved());
                addProgressionItem(progression, p, "HARD", earliest.getHardSolved(), latest.getHardSolved());
            } else if ("GEEKSFORGEEKS".equals(p)) {
                if (latest.getSchoolSolved() != null) tiers.put("SCHOOL", latest.getSchoolSolved());
                if (latest.getBasicSolved() != null) tiers.put("BASIC", latest.getBasicSolved());
                if (latest.getEasySolved() != null) tiers.put("EASY", latest.getEasySolved());
                if (latest.getMediumSolved() != null) tiers.put("MEDIUM", latest.getMediumSolved());
                if (latest.getHardSolved() != null) tiers.put("HARD", latest.getHardSolved());
                if (latest.getTotalSolved() != null) tiers.put("TOTAL", latest.getTotalSolved());
                coverage.put("GEEKSFORGEEKS_TIERS_SUPPORTED", List.of("SCHOOL", "BASIC", "EASY", "MEDIUM", "HARD"));

                // Progression
                addProgressionItem(progression, p, "SCHOOL", earliest.getSchoolSolved(), latest.getSchoolSolved());
                addProgressionItem(progression, p, "BASIC", earliest.getBasicSolved(), latest.getBasicSolved());
                addProgressionItem(progression, p, "EASY", earliest.getEasySolved(), latest.getEasySolved());
                addProgressionItem(progression, p, "MEDIUM", earliest.getMediumSolved(), latest.getMediumSolved());
                addProgressionItem(progression, p, "HARD", earliest.getHardSolved(), latest.getHardSolved());
            } else if ("CODECHEF".equals(p)) {
                if (latest.getTotalSolved() != null) tiers.put("PRACTICE", latest.getTotalSolved());
                if (latest.getTotalSolved() != null) tiers.put("TOTAL", latest.getTotalSolved());
                coverage.put("CODECHEF_TIERS_SUPPORTED", List.of("PRACTICE", "CONTEST"));
                addProgressionItem(progression, p, "TOTAL", earliest.getTotalSolved(), latest.getTotalSolved());
            }

            latestBreakdown.put(p, tiers);

            // Calculate percentage share of total solved within this platform
            Integer totalSolved = tiers.get("TOTAL");
            if (totalSolved != null && totalSolved > 0) {
                Map<String, Double> pcts = new LinkedHashMap<>();
                for (Map.Entry<String, Integer> t : tiers.entrySet()) {
                    if (!"TOTAL".equals(t.getKey())) {
                        double pct = round((double) t.getValue() / totalSolved * 100.0, 2);
                        pcts.put(t.getKey(), pct);
                    }
                }
                difficultyPercentages.put(p, pcts);
            }
        }

        return DifficultyAnalyticsResponse.builder()
                .platformFilter(normPlatform != null ? normPlatform : "ALL")
                .from(from)
                .to(to)
                .latestBreakdownByPlatform(latestBreakdown)
                .difficultyPercentagesByPlatform(difficultyPercentages)
                .difficultyProgression(progression)
                .coverage(coverage)
                .semanticNote("Difficulty classifications are native to each platform. GeeksforGeeks 'Basic' is preserved separately from 'Easy' and not conflated. CodeChef unrated practice tiers are tracked natively.")
                .build();
    }

    private void addProgressionItem(
            List<DifficultyAnalyticsResponse.DifficultyProgressionItem> progression,
            String platform, String tier, Integer earliest, Integer latest) {
        if (earliest != null || latest != null) {
            int netChange = (latest != null ? latest : 0) - (earliest != null ? earliest : 0);
            progression.add(DifficultyAnalyticsResponse.DifficultyProgressionItem.builder()
                    .platform(platform)
                    .difficultyTier(tier)
                    .firstObserved(earliest)
                    .latestObserved(latest)
                    .netChange(netChange)
                    .build());
        }
    }

    private double round(double value, int places) {
        return BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP).doubleValue();
    }

    private DifficultyAnalyticsResponse buildFallbackDifficulty(String platform, LocalDate from, LocalDate to) {
        var dash = dashboardService.getDashboardData();
        Map<String, Map<String, Integer>> breakdown = new LinkedHashMap<>();
        Map<String, Map<String, Double>> percentages = new LinkedHashMap<>();

        if ((platform == null || "LEETCODE".equalsIgnoreCase(platform)) && dash.getLeetcode() != null) {
            var lc = dash.getLeetcode();
            Map<String, Integer> tiers = new LinkedHashMap<>();
            tiers.put("EASY", lc.getEasySolved());
            tiers.put("MEDIUM", lc.getMediumSolved());
            tiers.put("HARD", lc.getHardSolved());
            tiers.put("TOTAL", lc.getSolved());
            breakdown.put("LEETCODE", tiers);

            if (lc.getSolved() > 0) {
                Map<String, Double> pcts = new LinkedHashMap<>();
                pcts.put("EASY", round((double) lc.getEasySolved() / lc.getSolved() * 100.0, 2));
                pcts.put("MEDIUM", round((double) lc.getMediumSolved() / lc.getSolved() * 100.0, 2));
                pcts.put("HARD", round((double) lc.getHardSolved() / lc.getSolved() * 100.0, 2));
                percentages.put("LEETCODE", pcts);
            }
        }

        if ((platform == null || "GEEKSFORGEEKS".equalsIgnoreCase(platform)) && dash.getGeeksforgeeks() != null) {
            var gfg = dash.getGeeksforgeeks();
            Map<String, Integer> tiers = new LinkedHashMap<>();
            tiers.put("SCHOOL", gfg.getSchoolSolved());
            tiers.put("BASIC", gfg.getBasicSolved());
            tiers.put("EASY", gfg.getEasySolved());
            tiers.put("MEDIUM", gfg.getMediumSolved());
            tiers.put("HARD", gfg.getHardSolved());
            tiers.put("TOTAL", gfg.getSolved());
            breakdown.put("GEEKSFORGEEKS", tiers);

            if (gfg.getSolved() > 0) {
                Map<String, Double> pcts = new LinkedHashMap<>();
                pcts.put("SCHOOL", round((double) gfg.getSchoolSolved() / gfg.getSolved() * 100.0, 2));
                pcts.put("BASIC", round((double) gfg.getBasicSolved() / gfg.getSolved() * 100.0, 2));
                pcts.put("EASY", round((double) gfg.getEasySolved() / gfg.getSolved() * 100.0, 2));
                pcts.put("MEDIUM", round((double) gfg.getMediumSolved() / gfg.getSolved() * 100.0, 2));
                pcts.put("HARD", round((double) gfg.getHardSolved() / gfg.getSolved() * 100.0, 2));
                percentages.put("GEEKSFORGEEKS", pcts);
            }
        }

        if ((platform == null || "CODECHEF".equalsIgnoreCase(platform)) && dash.getCodechef() != null) {
            var cc = dash.getCodechef();
            Map<String, Integer> tiers = new LinkedHashMap<>();
            tiers.put("PRACTICE", cc.getPracticeSolved());
            tiers.put("TOTAL", cc.getSolved());
            breakdown.put("CODECHEF", tiers);
            percentages.put("CODECHEF", Map.of("PRACTICE", 100.0));
        }

        return DifficultyAnalyticsResponse.builder()
                .platformFilter(platform != null ? platform : "ALL")
                .from(from)
                .to(to)
                .latestBreakdownByPlatform(breakdown)
                .difficultyPercentagesByPlatform(percentages)
                .difficultyProgression(Collections.emptyList())
                .coverage(Map.of("MODE", "STANDALONE_FALLBACK"))
                .semanticNote("Standalone fallback: live statistics cache used.")
                .build();
    }
}
