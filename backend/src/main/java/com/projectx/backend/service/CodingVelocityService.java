package com.projectx.backend.service;

import com.projectx.backend.dto.CodingVelocityResponse;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service calculating coding velocity, observation intervals, and pacing metrics
 * from genuine stored historical data without synthetic interpolation.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class CodingVelocityService {

    private static final Set<String> ALLOWED_PLATFORMS = Set.of("LEETCODE", "GEEKSFORGEEKS", "CODECHEF");

    private final ObjectProvider<DailySnapshotRepository> snapshotRepoProvider;
    private final ObjectProvider<PlatformAccountRepository> accountRepoProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceProvider;

    public CodingVelocityService(
            ObjectProvider<DailySnapshotRepository> snapshotRepoProvider,
            ObjectProvider<PlatformAccountRepository> accountRepoProvider,
            ObjectProvider<PlatformPersistenceService> persistenceProvider) {
        this.snapshotRepoProvider = snapshotRepoProvider;
        this.accountRepoProvider = accountRepoProvider;
        this.persistenceProvider = persistenceProvider;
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

    public CodingVelocityResponse calculateVelocity(String platform, LocalDate from, LocalDate to) {
        String normPlatform = normalizePlatform(platform);
        validateDateRange(from, to);

        if (!isDatabaseAvailable()) {
            return buildInsufficientDataResponse(normPlatform, from, to, "Database is not active or available.");
        }

        List<DailySnapshot> snapshots = snapshotRepoProvider.getIfAvailable().findActiveProgressSnapshots(normPlatform, from, to);
        if (snapshots.isEmpty()) {
            return buildInsufficientDataResponse(normPlatform, from, to, "No historical observations found for the specified criteria.");
        }

        // Active platforms
        List<PlatformAccount> activeAccounts = accountRepoProvider.getIfAvailable() != null
                ? accountRepoProvider.getIfAvailable().findByActiveTrue()
                : Collections.emptyList();
        Set<String> activePlatforms = activeAccounts.stream()
                .map(PlatformAccount::getPlatform)
                .collect(Collectors.toSet());

        // Group snapshots chronologically by snapshotDate
        Map<LocalDate, List<DailySnapshot>> byDate = new TreeMap<>();
        for (DailySnapshot s : snapshots) {
            byDate.computeIfAbsent(s.getSnapshotDate(), k -> new ArrayList<>()).add(s);
        }

        // Filter dates to genuine complete observations
        List<Map.Entry<LocalDate, Integer>> validObservations = new ArrayList<>();
        for (Map.Entry<LocalDate, List<DailySnapshot>> entry : byDate.entrySet()) {
            LocalDate date = entry.getKey();
            List<DailySnapshot> daySnaps = entry.getValue();

            if (normPlatform != null) {
                daySnaps.stream()
                        .filter(s -> normPlatform.equalsIgnoreCase(s.getAccount().getPlatform()) && s.getTotalSolved() != null)
                        .findFirst()
                        .ifPresent(s -> validObservations.add(Map.entry(date, s.getTotalSolved())));
            } else {
                Map<String, Integer> platformSolved = new HashMap<>();
                for (DailySnapshot s : daySnaps) {
                    if (s.getTotalSolved() != null) {
                        platformSolved.put(s.getAccount().getPlatform(), s.getTotalSolved());
                    }
                }
                boolean allPresent = activePlatforms.stream().allMatch(platformSolved::containsKey);
                if (allPresent && !platformSolved.isEmpty()) {
                    int combined = platformSolved.values().stream().mapToInt(Integer::intValue).sum();
                    validObservations.add(Map.entry(date, combined));
                }
            }
        }

        int obsCount = validObservations.size();
        if (obsCount < 2) {
            return buildInsufficientDataResponse(normPlatform, from, to,
                    "Velocity calculation requires at least 2 distinct observation dates (found " + obsCount + ").");
        }

        Map.Entry<LocalDate, Integer> firstEntry = validObservations.get(0);
        Map.Entry<LocalDate, Integer> lastEntry = validObservations.get(obsCount - 1);

        LocalDate firstDate = firstEntry.getKey();
        LocalDate lastDate = lastEntry.getKey();
        int firstSolved = firstEntry.getValue();
        int lastSolved = lastEntry.getValue();

        int netSolvedChange = lastSolved - firstSolved;
        long elapsedDays = ChronoUnit.DAYS.between(firstDate, lastDate);
        Double avgDailyProgress = elapsedDays > 0 ? (double) netSolvedChange / elapsedDays : null;

        // Progress intervals: weekly, monthly, rolling 7-day
        CodingVelocityResponse.ProgressInterval weekly = calculateIntervalProgress(validObservations, 7, "Weekly (7-day)");
        CodingVelocityResponse.ProgressInterval monthly = calculateIntervalProgress(validObservations, 30, "Monthly (30-day)");
        CodingVelocityResponse.ProgressInterval rollingSevenDay = calculateIntervalProgress(validObservations, 7, "Rolling 7-day");

        // Most recent interval
        Map.Entry<LocalDate, Integer> prevRecent = validObservations.get(obsCount - 2);
        long recentElapsed = ChronoUnit.DAYS.between(prevRecent.getKey(), lastDate);
        int recentNet = lastSolved - prevRecent.getValue();

        CodingVelocityResponse.RecentInterval recentInterval = CodingVelocityResponse.RecentInterval.builder()
                .previousDate(prevRecent.getKey())
                .currentDate(lastDate)
                .previousSolved(prevRecent.getValue())
                .currentSolved(lastSolved)
                .intervalNetChange(recentNet)
                .elapsedDays(recentElapsed)
                .build();

        return CodingVelocityResponse.builder()
                .platformFilter(normPlatform != null ? normPlatform : "ALL")
                .from(from != null ? from : firstDate)
                .to(to != null ? to : lastDate)
                .observationPointsCount(obsCount)
                .netSolvedChange(netSolvedChange)
                .elapsedDays(elapsedDays)
                .averageProgressPerElapsedDay(avgDailyProgress)
                .weeklyProgress(weekly)
                .monthlyProgress(monthly)
                .rollingSevenDayProgress(rollingSevenDay)
                .mostRecentInterval(recentInterval)
                .availability("AVAILABLE")
                .velocityNote("Net solved change represents the difference between genuine platform observations across elapsed calendar time. It does not imply uniform daily problem solving and accounts for legitimate provider retro-corrections.")
                .preservesProviderCorrections(true)
                .build();
    }

    private CodingVelocityResponse.ProgressInterval calculateIntervalProgress(
            List<Map.Entry<LocalDate, Integer>> observations, int targetDays, String label) {
        if (observations.size() < 2) {
            return CodingVelocityResponse.ProgressInterval.builder()
                    .status("INSUFFICIENT_DATA")
                    .note(label + " progress requires at least 2 observations.")
                    .build();
        }

        Map.Entry<LocalDate, Integer> latest = observations.get(observations.size() - 1);
        LocalDate latestDate = latest.getKey();
        LocalDate targetStart = latestDate.minusDays(targetDays);

        // Find observation on or closest before targetStart
        Map.Entry<LocalDate, Integer> baseline = null;
        for (Map.Entry<LocalDate, Integer> obs : observations) {
            if (!obs.getKey().isAfter(targetStart)) {
                baseline = obs;
            } else if (baseline == null) {
                // Earliest observation if all are after targetStart
                baseline = obs;
                break;
            }
        }

        if (baseline == null || baseline.getKey().isEqual(latestDate)) {
            return CodingVelocityResponse.ProgressInterval.builder()
                    .status("INSUFFICIENT_DATA")
                    .note(label + " interval requires at least " + targetDays + " elapsed days of observation coverage.")
                    .build();
        }

        long actualElapsed = ChronoUnit.DAYS.between(baseline.getKey(), latestDate);
        if (actualElapsed < targetDays) {
            return CodingVelocityResponse.ProgressInterval.builder()
                    .status("INSUFFICIENT_DATA")
                    .elapsedDays(actualElapsed)
                    .note(label + " window has only " + actualElapsed + " elapsed day(s) between genuine observations; requires at least " + targetDays + " days.")
                    .build();
        }

        int netChange = latest.getValue() - baseline.getValue();
        double avg = actualElapsed > 0 ? (double) netChange / actualElapsed : 0.0;

        return CodingVelocityResponse.ProgressInterval.builder()
                .netChange(netChange)
                .dailyAverage(avg)
                .elapsedDays(actualElapsed)
                .status("AVAILABLE")
                .note(label + " progress calculated across " + actualElapsed + " elapsed days.")
                .build();
    }

    private CodingVelocityResponse buildInsufficientDataResponse(String platform, LocalDate from, LocalDate to, String reason) {
        return CodingVelocityResponse.builder()
                .platformFilter(platform != null ? platform : "ALL")
                .from(from)
                .to(to)
                .observationPointsCount(0)
                .availability("INSUFFICIENT_DATA")
                .velocityNote(reason)
                .preservesProviderCorrections(true)
                .build();
    }
}
