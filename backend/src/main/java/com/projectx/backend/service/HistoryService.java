package com.projectx.backend.service;

import com.projectx.backend.dto.*;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.*;
import com.projectx.backend.persistence.repository.*;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service providing read-only historical metrics and synchronization audits.
 * Strictly read-only: does not trigger external queries or database writes.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class HistoryService {

    private static final Set<String> ALLOWED_PLATFORMS = Set.of("LEETCODE", "GEEKSFORGEEKS", "CODECHEF");

    private final ObjectProvider<PlatformAccountRepository> accountRepoProvider;
    private final ObjectProvider<DailySnapshotRepository> snapshotRepoProvider;
    private final ObjectProvider<ActivityRecordRepository> activityRepoProvider;
    private final ObjectProvider<ContestHistoryRepository> contestRepoProvider;
    private final ObjectProvider<SyncLogRepository> syncLogRepoProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceProvider;

    public HistoryService(
            ObjectProvider<PlatformAccountRepository> accountRepoProvider,
            ObjectProvider<DailySnapshotRepository> snapshotRepoProvider,
            ObjectProvider<ActivityRecordRepository> activityRepoProvider,
            ObjectProvider<ContestHistoryRepository> contestRepoProvider,
            ObjectProvider<SyncLogRepository> syncLogRepoProvider,
            ObjectProvider<PlatformPersistenceService> persistenceProvider) {
        this.accountRepoProvider = accountRepoProvider;
        this.snapshotRepoProvider = snapshotRepoProvider;
        this.activityRepoProvider = activityRepoProvider;
        this.contestRepoProvider = contestRepoProvider;
        this.syncLogRepoProvider = syncLogRepoProvider;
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

    private void validateAccountAndPlatform(Long accountId, String normPlatform) {
        if (accountId != null) {
            PlatformAccountRepository accountRepo = accountRepoProvider.getIfAvailable();
            if (accountRepo == null || !isDatabaseAvailable()) {
                throw new ValidationException("Platform account not found with ID: " + accountId);
            }
            PlatformAccount account = accountRepo.findById(accountId)
                    .orElseThrow(() -> new ValidationException("Platform account not found with ID: " + accountId));
            if (normPlatform != null && !account.getPlatform().equalsIgnoreCase(normPlatform)) {
                throw new ValidationException("Account ID " + accountId + " belongs to platform " + account.getPlatform()
                        + ", which does not match requested platform " + normPlatform);
            }
        }
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException("The 'from' date (" + from + ") cannot be after 'to' date (" + to + ")");
        }
    }

    private Pageable createPageable(int page, int size) {
        if (page < 0) {
            throw new ValidationException("Page index cannot be negative");
        }
        if (size < 1 || size > 100) {
            throw new ValidationException("Page size must be between 1 and 100");
        }
        return PageRequest.of(page, size);
    }

    public HistoryPageResponse<HistoricalSnapshotResponse> getSnapshots(
            String platform, Long accountId, LocalDate from, LocalDate to, int page, int size) {
        String normPlatform = normalizePlatform(platform);
        validateAccountAndPlatform(accountId, normPlatform);
        validateDateRange(from, to);
        Pageable pageable = createPageable(page, size);

        if (!isDatabaseAvailable()) {
            return HistoryPageResponse.of(Collections.emptyList(), page, size, 0);
        }

        Page<DailySnapshot> resultPage = snapshotRepoProvider.getIfAvailable().findFilteredSnapshots(normPlatform, accountId, from, to, pageable);
        List<HistoricalSnapshotResponse> content = resultPage.getContent().stream()
                .map(this::mapSnapshot)
                .toList();

        return HistoryPageResponse.of(content, page, size, resultPage.getTotalElements());
    }

    public HistoricalProgressResponse getProgress(String platform, LocalDate from, LocalDate to) {
        String normPlatform = normalizePlatform(platform);
        validateDateRange(from, to);

        if (!isDatabaseAvailable()) {
            return HistoricalProgressResponse.builder()
                    .platformFilter(normPlatform != null ? normPlatform : "ALL")
                    .availableObservations(0)
                    .observationPoints(Collections.emptyList())
                    .build();
        }

        List<DailySnapshot> snapshots = snapshotRepoProvider.getIfAvailable().findActiveProgressSnapshots(normPlatform, from, to);
        if (snapshots.isEmpty()) {
            return HistoricalProgressResponse.builder()
                    .platformFilter(normPlatform != null ? normPlatform : "ALL")
                    .availableObservations(0)
                    .observationPoints(Collections.emptyList())
                    .build();
        }

        // Distinct active accounts
        List<PlatformAccount> activeAccounts = accountRepoProvider.getIfAvailable() != null
                ? accountRepoProvider.getIfAvailable().findByActiveTrue()
                : Collections.emptyList();
        Set<String> activePlatforms = activeAccounts.stream()
                .map(PlatformAccount::getPlatform)
                .collect(Collectors.toSet());

        // Group snapshots chronologically by snapshot date
        Map<LocalDate, List<DailySnapshot>> byDate = new LinkedHashMap<>();
        for (DailySnapshot s : snapshots) {
            byDate.computeIfAbsent(s.getSnapshotDate(), k -> new ArrayList<>()).add(s);
        }

        List<HistoricalProgressResponse.ProgressPoint> points = new ArrayList<>();
        LocalDate coverageStart = null;
        LocalDate coverageEnd = null;

        for (Map.Entry<LocalDate, List<DailySnapshot>> entry : byDate.entrySet()) {
            LocalDate date = entry.getKey();
            List<DailySnapshot> daySnaps = entry.getValue();

            if (coverageStart == null || date.isBefore(coverageStart)) coverageStart = date;
            if (coverageEnd == null || date.isAfter(coverageEnd)) coverageEnd = date;

            Map<String, Integer> platformSolved = new LinkedHashMap<>();
            Instant maxObservedAt = null;

            for (DailySnapshot s : daySnaps) {
                if (s.getTotalSolved() != null) {
                    platformSolved.put(s.getAccount().getPlatform(), s.getTotalSolved());
                }
                if (maxObservedAt == null || (s.getObservedAt() != null && s.getObservedAt().isAfter(maxObservedAt))) {
                    maxObservedAt = s.getObservedAt();
                }
            }

            Integer combinedSolved = null;
            boolean coverageComplete = true;
            String note = null;

            if (normPlatform != null) {
                combinedSolved = platformSolved.get(normPlatform);
            } else {
                // Check if all active platforms are present
                boolean allPresent = true;
                List<String> missing = new ArrayList<>();
                for (String reqPlatform : activePlatforms) {
                    if (!platformSolved.containsKey(reqPlatform)) {
                        allPresent = false;
                        missing.add(reqPlatform);
                    }
                }

                if (allPresent && !platformSolved.isEmpty()) {
                    combinedSolved = platformSolved.values().stream().mapToInt(Integer::intValue).sum();
                } else {
                    coverageComplete = false;
                    note = "Incomplete observation point: missing data for active platform(s): " + String.join(", ", missing);
                }
            }

            points.add(HistoricalProgressResponse.ProgressPoint.builder()
                    .date(date)
                    .observedAt(maxObservedAt)
                    .platformSolved(platformSolved)
                    .combinedSolved(combinedSolved)
                    .coverageComplete(coverageComplete)
                    .note(note)
                    .build());
        }

        Integer firstSolved = null;
        Integer latestSolved = null;
        Integer netChange = null;

        if (!points.isEmpty()) {
            HistoricalProgressResponse.ProgressPoint first = points.get(0);
            HistoricalProgressResponse.ProgressPoint last = points.get(points.size() - 1);

            if (normPlatform != null) {
                firstSolved = first.getPlatformSolved().get(normPlatform);
                latestSolved = last.getPlatformSolved().get(normPlatform);
            } else {
                firstSolved = first.getCombinedSolved();
                latestSolved = last.getCombinedSolved();
            }

            if (firstSolved != null && latestSolved != null) {
                netChange = latestSolved - firstSolved;
            }
        }

        return HistoricalProgressResponse.builder()
                .platformFilter(normPlatform != null ? normPlatform : "ALL")
                .availableObservations(points.size())
                .coverageStartDate(coverageStart)
                .coverageEndDate(coverageEnd)
                .firstObservedSolved(firstSolved)
                .latestObservedSolved(latestSolved)
                .netSolvedChange(netChange)
                .observationPoints(points)
                .build();
    }

    public HistoryPageResponse<HistoricalActivityResponse> getActivity(
            String platform, Long accountId, String activityType, LocalDate from, LocalDate to, int page, int size) {
        String normPlatform = normalizePlatform(platform);
        validateAccountAndPlatform(accountId, normPlatform);
        validateDateRange(from, to);
        Pageable pageable = createPageable(page, size);

        String cleanType = activityType != null && !activityType.isBlank() ? activityType.trim().toUpperCase(Locale.ROOT) : null;

        if (!isDatabaseAvailable()) {
            HistoryPageResponse<HistoricalActivityResponse> empty = HistoryPageResponse.of(Collections.emptyList(), page, size, 0);
            empty.setUnifiedActiveDays(0L);
            empty.setMetricSemanticsNote("Database unavailable or JSON-only mode active.");
            return empty;
        }

        Page<ActivityRecord> resultPage = activityRepoProvider.getIfAvailable().findFilteredActivity(normPlatform, accountId, cleanType, from, to, pageable);
        long unifiedActiveDays = activityRepoProvider.getIfAvailable().countUnifiedActiveDays(normPlatform, accountId, cleanType, from, to);

        List<HistoricalActivityResponse> content = resultPage.getContent().stream()
                .map(this::mapActivity)
                .toList();

        HistoryPageResponse<HistoricalActivityResponse> response = HistoryPageResponse.of(content, page, size, resultPage.getTotalElements());
        response.setUnifiedActiveDays(unifiedActiveDays);
        response.setMetricSemanticsNote("Activity counts represent distinct raw submission events recorded per provider calendar. "
                + "Unified active days calculate the mathematical set union of active calendar dates across platforms.");
        return response;
    }

    public HistoryPageResponse<HistoricalContestResponse> getContests(
            String platform, Long accountId, LocalDate from, LocalDate to, int page, int size) {
        String normPlatform = normalizePlatform(platform);
        validateAccountAndPlatform(accountId, normPlatform);
        validateDateRange(from, to);
        Pageable pageable = createPageable(page, size);

        if (!isDatabaseAvailable()) {
            return HistoryPageResponse.of(Collections.emptyList(), page, size, 0);
        }

        Page<ContestHistory> resultPage = contestRepoProvider.getIfAvailable().findFilteredContests(normPlatform, accountId, from, to, pageable);
        List<HistoricalContestResponse> content = resultPage.getContent().stream()
                .map(this::mapContest)
                .toList();

        return HistoryPageResponse.of(content, page, size, resultPage.getTotalElements());
    }

    public HistoryPageResponse<SyncHistoryResponse> getSyncLogs(
            String platform, String syncStatus, String eventType, Instant from, Instant to, int page, int size) {
        String normPlatform = normalizePlatform(platform);
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException("The 'from' timestamp (" + from + ") cannot be after 'to' timestamp (" + to + ")");
        }
        Pageable pageable = createPageable(page, size);

        String normStatus = syncStatus != null && !syncStatus.isBlank() ? syncStatus.trim().toUpperCase(Locale.ROOT) : null;
        String normEventType = eventType != null && !eventType.isBlank() ? eventType.trim().toUpperCase(Locale.ROOT) : null;

        if (!isDatabaseAvailable()) {
            return HistoryPageResponse.of(Collections.emptyList(), page, size, 0);
        }

        Page<SyncLog> resultPage = syncLogRepoProvider.getIfAvailable().findFilteredSyncLogs(normPlatform, normStatus, normEventType, from, to, pageable);
        List<SyncHistoryResponse> content = resultPage.getContent().stream()
                .map(this::mapSyncLog)
                .toList();

        return HistoryPageResponse.of(content, page, size, resultPage.getTotalElements());
    }

    private HistoricalSnapshotResponse mapSnapshot(DailySnapshot s) {
        return HistoricalSnapshotResponse.builder()
                .id(s.getId())
                .accountId(s.getAccount() != null ? s.getAccount().getId() : null)
                .platform(s.getAccount() != null ? s.getAccount().getPlatform() : null)
                .username(s.getAccount() != null ? s.getAccount().getUsername() : null)
                .displayName(s.getAccount() != null ? s.getAccount().getDisplayName() : null)
                .snapshotDate(s.getSnapshotDate())
                .observedAt(s.getObservedAt())
                .totalSolved(s.getTotalSolved())
                .easySolved(s.getEasySolved())
                .mediumSolved(s.getMediumSolved())
                .hardSolved(s.getHardSolved())
                .basicSolved(s.getBasicSolved())
                .schoolSolved(s.getSchoolSolved())
                .codingScore(s.getCodingScore())
                .monthlyScore(s.getMonthlyScore())
                .contestRating(s.getContestRating())
                .highestRating(s.getHighestRating())
                .globalRank(s.getGlobalRank())
                .countryRank(s.getCountryRank())
                .instituteRank(s.getInstituteRank())
                .stars(s.getStars())
                .division(s.getDivision())
                .acceptedSubmissions(s.getAcceptedSubmissions())
                .totalSubmissions(s.getTotalSubmissions())
                .acceptanceRate(s.getAcceptanceRate())
                .currentStreak(s.getCurrentStreak())
                .maxStreak(s.getMaxStreak())
                .totalActiveDays(s.getTotalActiveDays())
                .provenance(s.getProvenance())
                .migrationOrigin(s.getMigrationOrigin())
                .build();
    }

    private HistoricalActivityResponse mapActivity(ActivityRecord r) {
        return HistoricalActivityResponse.builder()
                .id(r.getId())
                .accountId(r.getAccount() != null ? r.getAccount().getId() : null)
                .platform(r.getAccount() != null ? r.getAccount().getPlatform() : null)
                .username(r.getAccount() != null ? r.getAccount().getUsername() : null)
                .activityDate(r.getActivityDate())
                .activityCount(r.getActivityCount())
                .activityType(r.getActivityType())
                .source(r.getSource())
                .provenance(r.getProvenance())
                .observedAt(r.getObservedAt())
                .build();
    }

    private HistoricalContestResponse mapContest(ContestHistory c) {
        return HistoricalContestResponse.builder()
                .id(c.getId())
                .accountId(c.getAccount() != null ? c.getAccount().getId() : null)
                .platform(c.getAccount() != null ? c.getAccount().getPlatform() : null)
                .username(c.getAccount() != null ? c.getAccount().getUsername() : null)
                .contestCode(c.getContestCode())
                .contestName(c.getContestName())
                .contestDate(c.getContestDate())
                .contestTimestamp(c.getContestTimestamp())
                .contestRank(c.getContestRank())
                .ratingBefore(c.getRatingBefore())
                .ratingAfter(c.getRatingAfter())
                .ratingChange(c.getRatingChange())
                .rated(c.isRated())
                .provenance(c.getProvenance())
                .observedAt(c.getObservedAt())
                .build();
    }

    private SyncHistoryResponse mapSyncLog(SyncLog l) {
        // Sanitize error message to ensure no passwords/tokens/cookies are returned
        String sanitizedError = sanitizeSensitiveData(l.getErrorMessage());
        String sanitizedMessage = sanitizeSensitiveData(l.getMessage());

        return SyncHistoryResponse.builder()
                .id(l.getId())
                .accountId(l.getAccount() != null ? l.getAccount().getId() : null)
                .platform(l.getPlatform())
                .syncStatus(l.getSyncStatus())
                .eventType(l.getEventType())
                .providerUsed(l.getProviderUsed())
                .startedAt(l.getStartedAt())
                .completedAt(l.getCompletedAt())
                .durationMs(l.getDurationMs())
                .errorMessage(sanitizedError)
                .message(sanitizedMessage)
                .createdAt(l.getCreatedAt())
                .build();
    }

    private String sanitizeSensitiveData(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        return text.replaceAll("(?i)(password|secret|token|bearer|key)=[^&\\s]+", "$1=***");
    }
}
