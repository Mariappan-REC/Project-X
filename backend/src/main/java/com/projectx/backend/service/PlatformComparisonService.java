package com.projectx.backend.service;

import com.projectx.backend.dto.PlatformComparisonResponse;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.ActivityRecord;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.ActivityRecordRepository;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service comparing metrics across active developer platform accounts
 * with rating isolation and non-deduplicated solved sums.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class PlatformComparisonService {

    private final ObjectProvider<DailySnapshotRepository> snapshotRepoProvider;
    private final ObjectProvider<ActivityRecordRepository> activityRepoProvider;
    private final ObjectProvider<PlatformAccountRepository> accountRepoProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceProvider;
    private final DashboardService dashboardService;

    public PlatformComparisonService(
            ObjectProvider<DailySnapshotRepository> snapshotRepoProvider,
            ObjectProvider<ActivityRecordRepository> activityRepoProvider,
            ObjectProvider<PlatformAccountRepository> accountRepoProvider,
            ObjectProvider<PlatformPersistenceService> persistenceProvider,
            DashboardService dashboardService) {
        this.snapshotRepoProvider = snapshotRepoProvider;
        this.activityRepoProvider = activityRepoProvider;
        this.accountRepoProvider = accountRepoProvider;
        this.persistenceProvider = persistenceProvider;
        this.dashboardService = dashboardService;
    }

    private boolean isDatabaseAvailable() {
        PlatformPersistenceService persistence = persistenceProvider.getIfAvailable();
        return persistence != null && persistence.isPersistenceActive() && snapshotRepoProvider.getIfAvailable() != null;
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException("The 'from' date (" + from + ") cannot be after 'to' date (" + to + ")");
        }
    }

    public PlatformComparisonResponse comparePlatforms(LocalDate from, LocalDate to) {
        validateDateRange(from, to);

        if (!isDatabaseAvailable()) {
            return buildFallbackComparison(from, to);
        }

        List<PlatformAccount> activeAccounts = accountRepoProvider.getIfAvailable() != null
                ? accountRepoProvider.getIfAvailable().findByActiveTrue()
                : Collections.emptyList();

        if (activeAccounts.isEmpty()) {
            return buildFallbackComparison(from, to);
        }

        List<DailySnapshot> allSnapshots = snapshotRepoProvider.getIfAvailable().findActiveProgressSnapshots(null, from, to);
        List<ActivityRecord> allActivity = activityRepoProvider.getIfAvailable() != null
                ? activityRepoProvider.getIfAvailable().findActiveActivityRecords(null, null, from, to)
                : Collections.emptyList();

        // Total unified active calendar days across all active accounts
        long totalUnifiedActiveDays = allActivity.stream()
                .map(ActivityRecord::getActivityDate)
                .distinct()
                .count();

        // Group snapshots and activities by account
        Map<Long, List<DailySnapshot>> snapsByAccount = allSnapshots.stream()
                .collect(Collectors.groupingBy(s -> s.getAccount().getId()));
        Map<Long, List<ActivityRecord>> actsByAccount = allActivity.stream()
                .collect(Collectors.groupingBy(r -> r.getAccount().getId()));

        // Calculate latest solved per platform to compute combined solved
        Map<Long, Integer> latestSolvedByAccount = new HashMap<>();
        for (PlatformAccount acc : activeAccounts) {
            List<DailySnapshot> snaps = snapsByAccount.getOrDefault(acc.getId(), Collections.emptyList());
            if (!snaps.isEmpty()) {
                DailySnapshot latest = snaps.get(snaps.size() - 1);
                if (latest.getTotalSolved() != null) {
                    latestSolvedByAccount.put(acc.getId(), latest.getTotalSolved());
                }
            }
        }

        int combinedSolved = latestSolvedByAccount.values().stream().mapToInt(Integer::intValue).sum();

        List<PlatformComparisonResponse.PlatformComparisonItem> platformItems = new ArrayList<>();

        for (PlatformAccount acc : activeAccounts) {
            List<DailySnapshot> snaps = snapsByAccount.getOrDefault(acc.getId(), Collections.emptyList());
            List<ActivityRecord> acts = actsByAccount.getOrDefault(acc.getId(), Collections.emptyList());

            long distinctDays = acts.stream().map(ActivityRecord::getActivityDate).distinct().count();

            Integer latestSolved = latestSolvedByAccount.get(acc.getId());
            Integer firstSolved = !snaps.isEmpty() ? snaps.get(0).getTotalSolved() : null;
            Integer netProgress = (latestSolved != null && firstSolved != null) ? (latestSolved - firstSolved) : 0;

            Double contributionPct = (combinedSolved > 0 && latestSolved != null)
                    ? BigDecimal.valueOf((double) latestSolved / combinedSolved * 100.0).setScale(2, RoundingMode.HALF_UP).doubleValue()
                    : 0.0;

            DailySnapshot latestSnap = !snaps.isEmpty() ? snaps.get(snaps.size() - 1) : null;

            Map<String, Integer> difficultyBreakdown = new LinkedHashMap<>();
            Double contestRating = null;
            String ratingSystem = null;
            String stars = null;

            if (latestSnap != null) {
                if ("LEETCODE".equalsIgnoreCase(acc.getPlatform())) {
                    if (latestSnap.getEasySolved() != null) difficultyBreakdown.put("EASY", latestSnap.getEasySolved());
                    if (latestSnap.getMediumSolved() != null) difficultyBreakdown.put("MEDIUM", latestSnap.getMediumSolved());
                    if (latestSnap.getHardSolved() != null) difficultyBreakdown.put("HARD", latestSnap.getHardSolved());
                    contestRating = latestSnap.getContestRating();
                    ratingSystem = "LeetCode Contest Rating";
                } else if ("GEEKSFORGEEKS".equalsIgnoreCase(acc.getPlatform())) {
                    if (latestSnap.getSchoolSolved() != null) difficultyBreakdown.put("SCHOOL", latestSnap.getSchoolSolved());
                    if (latestSnap.getBasicSolved() != null) difficultyBreakdown.put("BASIC", latestSnap.getBasicSolved());
                    if (latestSnap.getEasySolved() != null) difficultyBreakdown.put("EASY", latestSnap.getEasySolved());
                    if (latestSnap.getMediumSolved() != null) difficultyBreakdown.put("MEDIUM", latestSnap.getMediumSolved());
                    if (latestSnap.getHardSolved() != null) difficultyBreakdown.put("HARD", latestSnap.getHardSolved());
                    ratingSystem = "GeeksforGeeks Coding Score";
                } else if ("CODECHEF".equalsIgnoreCase(acc.getPlatform())) {
                    if (latestSnap.getTotalSolved() != null) difficultyBreakdown.put("PRACTICE", latestSnap.getTotalSolved());
                    contestRating = latestSnap.getContestRating(); // null when unrated
                    stars = latestSnap.getStars(); // null when unrated
                    ratingSystem = "CodeChef Elo Rating" + (contestRating == null ? " (Unrated)" : "");
                }
            }

            PlatformComparisonResponse.ObservationCoverage coverage = PlatformComparisonResponse.ObservationCoverage.builder()
                    .firstObservedDate(!snaps.isEmpty() ? snaps.get(0).getSnapshotDate() : null)
                    .latestObservedDate(latestSnap != null ? latestSnap.getSnapshotDate() : null)
                    .snapshotCount(snaps.size())
                    .build();

            platformItems.add(PlatformComparisonResponse.PlatformComparisonItem.builder()
                    .platform(acc.getPlatform())
                    .username(acc.getUsername())
                    .latestObservedSolved(latestSolved)
                    .solvedContributionPercentage(contributionPct)
                    .netProgressInInterval(netProgress)
                    .distinctRecordedActiveDays(distinctDays)
                    .difficultyBreakdown(difficultyBreakdown)
                    .contestRating(contestRating)
                    .ratingSystem(ratingSystem)
                    .stars(stars)
                    .coverage(coverage)
                    .build());
        }

        return PlatformComparisonResponse.builder()
                .from(from)
                .to(to)
                .combinedSolved(combinedSolved)
                .totalUnifiedActiveDays(totalUnifiedActiveDays)
                .platforms(platformItems)
                .comparisonNote("Combined solved count is an arithmetic sum across connected profiles and not a deduplicated count. Ratings reflect distinct platform-native scoring systems and cannot be cross-ranked.")
                .build();
    }

    private PlatformComparisonResponse buildFallbackComparison(LocalDate from, LocalDate to) {
        var dash = dashboardService.getDashboardData();
        int combined = dash.getTotalSolved();

        List<PlatformComparisonResponse.PlatformComparisonItem> items = new ArrayList<>();

        if (dash.getLeetcode() != null) {
            var lc = dash.getLeetcode();
            double pct = combined > 0 ? BigDecimal.valueOf((double) lc.getSolved() / combined * 100.0).setScale(2, RoundingMode.HALF_UP).doubleValue() : 0.0;
            items.add(PlatformComparisonResponse.PlatformComparisonItem.builder()
                    .platform("LEETCODE")
                    .username(lc.getUsername())
                    .latestObservedSolved(lc.getSolved())
                    .solvedContributionPercentage(pct)
                    .netProgressInInterval(0)
                    .distinctRecordedActiveDays(lc.getTotalActiveDays() != null ? lc.getTotalActiveDays().longValue() : 0L)
                    .difficultyBreakdown(Map.of("EASY", lc.getEasySolved(), "MEDIUM", lc.getMediumSolved(), "HARD", lc.getHardSolved()))
                    .contestRating(lc.getContestRating())
                    .ratingSystem("LeetCode Contest Rating")
                    .stars(null)
                    .coverage(PlatformComparisonResponse.ObservationCoverage.builder().snapshotCount(1).build())
                    .build());
        }

        if (dash.getGeeksforgeeks() != null) {
            var gfg = dash.getGeeksforgeeks();
            double pct = combined > 0 ? BigDecimal.valueOf((double) gfg.getSolved() / combined * 100.0).setScale(2, RoundingMode.HALF_UP).doubleValue() : 0.0;
            items.add(PlatformComparisonResponse.PlatformComparisonItem.builder()
                    .platform("GEEKSFORGEEKS")
                    .username(gfg.getUsername())
                    .latestObservedSolved(gfg.getSolved())
                    .solvedContributionPercentage(pct)
                    .netProgressInInterval(0)
                    .distinctRecordedActiveDays(gfg.getTotalActiveDays() != null ? gfg.getTotalActiveDays().longValue() : 0L)
                    .difficultyBreakdown(Map.of("BASIC", gfg.getBasicSolved(), "EASY", gfg.getEasySolved()))
                    .contestRating(null)
                    .ratingSystem("GeeksforGeeks Coding Score")
                    .stars(null)
                    .coverage(PlatformComparisonResponse.ObservationCoverage.builder().snapshotCount(1).build())
                    .build());
        }

        if (dash.getCodechef() != null) {
            var cc = dash.getCodechef();
            double pct = combined > 0 ? BigDecimal.valueOf((double) cc.getSolved() / combined * 100.0).setScale(2, RoundingMode.HALF_UP).doubleValue() : 0.0;
            items.add(PlatformComparisonResponse.PlatformComparisonItem.builder()
                    .platform("CODECHEF")
                    .username(cc.getUsername())
                    .latestObservedSolved(cc.getSolved())
                    .solvedContributionPercentage(pct)
                    .netProgressInInterval(0)
                    .distinctRecordedActiveDays(cc.getTotalActiveDays() != null ? cc.getTotalActiveDays().longValue() : 0L)
                    .difficultyBreakdown(Map.of("PRACTICE", cc.getPracticeSolved()))
                    .contestRating(null)
                    .ratingSystem("CodeChef Elo Rating (Unrated)")
                    .stars(null)
                    .coverage(PlatformComparisonResponse.ObservationCoverage.builder().snapshotCount(1).build())
                    .build());
        }

        return PlatformComparisonResponse.builder()
                .from(from)
                .to(to)
                .combinedSolved(combined)
                .totalUnifiedActiveDays(dash.getLeetcode() != null && dash.getLeetcode().getTotalActiveDays() != null ? dash.getLeetcode().getTotalActiveDays().longValue() : 0L)
                .platforms(items)
                .comparisonNote("Standalone fallback mode: live statistics cache used.")
                .build();
    }
}
