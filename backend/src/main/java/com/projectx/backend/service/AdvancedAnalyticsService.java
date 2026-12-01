package com.projectx.backend.service;

import com.projectx.backend.dto.AnalyticsSummaryResponse;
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

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service aggregating comprehensive analytics summaries, observation coverage,
 * and data completeness assessments from genuine stored historical data.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class AdvancedAnalyticsService {

    private static final Set<String> ALLOWED_PLATFORMS = Set.of("LEETCODE", "GEEKSFORGEEKS", "CODECHEF");

    private final ObjectProvider<DailySnapshotRepository> snapshotRepoProvider;
    private final ObjectProvider<ActivityRecordRepository> activityRepoProvider;
    private final ObjectProvider<PlatformAccountRepository> accountRepoProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceProvider;
    private final DashboardService dashboardService;

    public AdvancedAnalyticsService(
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

    public AnalyticsSummaryResponse getSummary(String platform, LocalDate from, LocalDate to) {
        String normPlatform = normalizePlatform(platform);
        validateDateRange(from, to);

        Map<String, List<String>> availableDifficulty = new LinkedHashMap<>();
        availableDifficulty.put("LEETCODE", List.of("EASY", "MEDIUM", "HARD"));
        availableDifficulty.put("GEEKSFORGEEKS", List.of("SCHOOL", "BASIC", "EASY", "MEDIUM", "HARD"));
        availableDifficulty.put("CODECHEF", List.of("PRACTICE", "CONTEST"));

        if (!isDatabaseAvailable()) {
            var dash = dashboardService.getDashboardData();
            int currentLiveSolved = (normPlatform == null)
                    ? dash.getTotalSolved()
                    : ("LEETCODE".equalsIgnoreCase(normPlatform) && dash.getLeetcode() != null ? dash.getLeetcode().getSolved()
                    : ("GEEKSFORGEEKS".equalsIgnoreCase(normPlatform) && dash.getGeeksforgeeks() != null ? dash.getGeeksforgeeks().getSolved()
                    : ("CODECHEF".equalsIgnoreCase(normPlatform) && dash.getCodechef() != null ? dash.getCodechef().getSolved() : 0)));
            return buildFallbackSummary(normPlatform, from, to, currentLiveSolved, availableDifficulty);
        }

        List<DailySnapshot> snapshots = snapshotRepoProvider.getIfAvailable().findActiveProgressSnapshots(normPlatform, from, to);
        int currentLiveSolved;
        if (!snapshots.isEmpty()) {
            Map<Long, DailySnapshot> latestByAccount = new HashMap<>();
            for (DailySnapshot s : snapshots) {
                latestByAccount.put(s.getAccount().getId(), s);
            }
            currentLiveSolved = latestByAccount.values().stream()
                    .mapToInt(s -> s.getTotalSolved() != null ? s.getTotalSolved() : 0)
                    .sum();
        } else {
            var dash = dashboardService.getDashboardData();
            currentLiveSolved = (normPlatform == null)
                    ? dash.getTotalSolved()
                    : ("LEETCODE".equalsIgnoreCase(normPlatform) && dash.getLeetcode() != null ? dash.getLeetcode().getSolved()
                    : ("GEEKSFORGEEKS".equalsIgnoreCase(normPlatform) && dash.getGeeksforgeeks() != null ? dash.getGeeksforgeeks().getSolved()
                    : ("CODECHEF".equalsIgnoreCase(normPlatform) && dash.getCodechef() != null ? dash.getCodechef().getSolved() : 0)));
        }
        List<ActivityRecord> activityRecords = activityRepoProvider.getIfAvailable() != null
                ? activityRepoProvider.getIfAvailable().findActiveActivityRecords(normPlatform, null, from, to)
                : Collections.emptyList();

        long recordedActiveDays = activityRecords.stream()
                .map(ActivityRecord::getActivityDate)
                .distinct()
                .count();

        List<LocalDate> sortedActivityDates = activityRecords.stream()
                .map(ActivityRecord::getActivityDate)
                .distinct()
                .sorted()
                .toList();

        LocalDate actCoverageStart = !sortedActivityDates.isEmpty() ? sortedActivityDates.get(0) : null;
        LocalDate actCoverageEnd = !sortedActivityDates.isEmpty() ? sortedActivityDates.get(sortedActivityDates.size() - 1) : null;

        if (snapshots.isEmpty()) {
            return AnalyticsSummaryResponse.builder()
                    .platformFilter(normPlatform != null ? normPlatform : "ALL")
                    .from(from)
                    .to(to)
                    .latestRecordedSolved(null)
                    .firstObservedSolved(null)
                    .netSolvedChange(null)
                    .observationDatesCount(0)
                    .effectiveCoverageStart(null)
                    .effectiveCoverageEnd(null)
                    .snapshotCoverageStart(null)
                    .snapshotCoverageEnd(null)
                    .activityCoverageStart(actCoverageStart)
                    .activityCoverageEnd(actCoverageEnd)
                    .recordedActiveDays(recordedActiveDays)
                    .dataCompleteness("INSUFFICIENT_DATA")
                    .currentLiveSolved(currentLiveSolved)
                    .availableDifficultyMetrics(availableDifficulty)
                    .analyticsAvailability("INSUFFICIENT_DATA")
                    .dataQualityNotes(List.of("No daily snapshot records found matching specified criteria. Live solved count is " + currentLiveSolved + "."))
                    .build();
        }

        List<PlatformAccount> activeAccounts = accountRepoProvider.getIfAvailable() != null
                ? accountRepoProvider.getIfAvailable().findByActiveTrue()
                : Collections.emptyList();
        Set<String> activePlatforms = activeAccounts.stream()
                .map(PlatformAccount::getPlatform)
                .collect(Collectors.toSet());

        // Group snapshots chronologically by date
        Map<LocalDate, List<DailySnapshot>> byDate = new TreeMap<>();
        for (DailySnapshot s : snapshots) {
            byDate.computeIfAbsent(s.getSnapshotDate(), k -> new ArrayList<>()).add(s);
        }

        List<Map.Entry<LocalDate, Integer>> solvedByDate = new ArrayList<>();
        int incompleteDatesCount = 0;

        for (Map.Entry<LocalDate, List<DailySnapshot>> entry : byDate.entrySet()) {
            LocalDate date = entry.getKey();
            List<DailySnapshot> daySnaps = entry.getValue();

            if (normPlatform != null) {
                daySnaps.stream()
                        .filter(s -> normPlatform.equalsIgnoreCase(s.getAccount().getPlatform()) && s.getTotalSolved() != null)
                        .findFirst()
                        .ifPresent(s -> solvedByDate.add(Map.entry(date, s.getTotalSolved())));
            } else {
                Map<String, Integer> platformMap = new HashMap<>();
                for (DailySnapshot s : daySnaps) {
                    if (s.getTotalSolved() != null) {
                        platformMap.put(s.getAccount().getPlatform(), s.getTotalSolved());
                    }
                }
                boolean complete = activePlatforms.stream().allMatch(platformMap::containsKey);
                if (complete && !platformMap.isEmpty()) {
                    int sum = platformMap.values().stream().mapToInt(Integer::intValue).sum();
                    solvedByDate.add(Map.entry(date, sum));
                } else {
                    incompleteDatesCount++;
                }
            }
        }

        Integer firstSolved = !solvedByDate.isEmpty() ? solvedByDate.get(0).getValue() : null;
        Integer latestSolved = !solvedByDate.isEmpty() ? solvedByDate.get(solvedByDate.size() - 1).getValue() : null;
        Integer netChange = (firstSolved != null && latestSolved != null) ? (latestSolved - firstSolved) : null;

        List<LocalDate> sortedObsDates = new ArrayList<>(byDate.keySet());
        LocalDate coverageStart = sortedObsDates.get(0);
        LocalDate coverageEnd = sortedObsDates.get(sortedObsDates.size() - 1);
        int obsDatesCount = sortedObsDates.size();

        String completeness = (incompleteDatesCount == 0 && obsDatesCount >= 2) ? "COMPLETE"
                : (obsDatesCount > 0 ? "PARTIAL" : "INSUFFICIENT_DATA");

        String availability = obsDatesCount >= 2 ? "AVAILABLE" : "PARTIAL_COVERAGE";

        List<String> qualityNotes = new ArrayList<>();
        qualityNotes.add(String.format("Historical snapshots span from %s to %s across %d observation date(s).",
                coverageStart, coverageEnd, obsDatesCount));
        qualityNotes.add(String.format("Latest recorded historical solved count is %s (current live statistics show %d).",
                latestSolved != null ? latestSolved : "unrecorded", currentLiveSolved));
        if (recordedActiveDays > 0) {
            qualityNotes.add(String.format("Unified activity records document %d distinct active calendar days.", recordedActiveDays));
        }
        if (incompleteDatesCount > 0) {
            qualityNotes.add(String.format("%d observation date(s) had partial platform coverage and were excluded from combined velocity totals.", incompleteDatesCount));
        }

        return AnalyticsSummaryResponse.builder()
                .platformFilter(normPlatform != null ? normPlatform : "ALL")
                .from(from != null ? from : coverageStart)
                .to(to != null ? to : coverageEnd)
                .latestRecordedSolved(latestSolved)
                .firstObservedSolved(firstSolved)
                .netSolvedChange(netChange)
                .observationDatesCount(obsDatesCount)
                .effectiveCoverageStart(coverageStart)
                .effectiveCoverageEnd(coverageEnd)
                .snapshotCoverageStart(coverageStart)
                .snapshotCoverageEnd(coverageEnd)
                .activityCoverageStart(actCoverageStart)
                .activityCoverageEnd(actCoverageEnd)
                .recordedActiveDays(recordedActiveDays)
                .dataCompleteness(completeness)
                .currentLiveSolved(currentLiveSolved)
                .availableDifficultyMetrics(availableDifficulty)
                .analyticsAvailability(availability)
                .dataQualityNotes(qualityNotes)
                .build();
    }

    private AnalyticsSummaryResponse buildFallbackSummary(
            String platform, LocalDate from, LocalDate to, int currentLiveSolved, Map<String, List<String>> difficulty) {
        return AnalyticsSummaryResponse.builder()
                .platformFilter(platform != null ? platform : "ALL")
                .from(from)
                .to(to)
                .latestRecordedSolved(currentLiveSolved)
                .firstObservedSolved(currentLiveSolved)
                .netSolvedChange(0)
                .observationDatesCount(1)
                .effectiveCoverageStart(LocalDate.now())
                .effectiveCoverageEnd(LocalDate.now())
                .recordedActiveDays(0)
                .dataCompleteness("PARTIAL")
                .currentLiveSolved(currentLiveSolved)
                .availableDifficultyMetrics(difficulty)
                .analyticsAvailability("PARTIAL_COVERAGE")
                .dataQualityNotes(List.of("Standalone JSON cache mode active. Detailed historical snapshot analytics require MySQL persistence."))
                .build();
    }
}
