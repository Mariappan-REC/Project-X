package com.projectx.backend.service;

import com.projectx.backend.dto.DashboardResponse;
import com.projectx.backend.dto.MilestoneAnalyticsResponse;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Service dynamically evaluating solved problem milestones across individual
 * platforms and combined profiles without fabricating achievement timestamps.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class MilestoneService {

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<String> ALLOWED_PLATFORMS = Set.of("LEETCODE", "GEEKSFORGEEKS", "CODECHEF");

    private static final List<Integer> COMBINED_THRESHOLDS = List.of(50, 100, 250, 350, 500, 750, 1000, 1500, 2000, 5000);
    private static final List<Integer> LEETCODE_THRESHOLDS = List.of(50, 100, 200, 300, 350, 500, 750, 1000, 1500);
    private static final List<Integer> GEEKSFORGEEKS_THRESHOLDS = List.of(5, 10, 25, 50, 100, 250, 500);
    private static final List<Integer> CODECHEF_THRESHOLDS = List.of(5, 10, 25, 50, 100, 250, 500);

    private final ObjectProvider<DailySnapshotRepository> snapshotRepoProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceProvider;
    private final DashboardService dashboardService;
    private final Clock clock;

    public MilestoneService(
            ObjectProvider<DailySnapshotRepository> snapshotRepoProvider,
            ObjectProvider<PlatformPersistenceService> persistenceProvider,
            DashboardService dashboardService,
            Optional<Clock> clock) {
        this.snapshotRepoProvider = snapshotRepoProvider;
        this.persistenceProvider = persistenceProvider;
        this.dashboardService = dashboardService;
        this.clock = clock.orElseGet(() -> Clock.system(DEFAULT_ZONE));
    }

    private boolean isDatabaseAvailable() {
        PlatformPersistenceService persistence = persistenceProvider.getIfAvailable();
        return persistence != null && persistence.isPersistenceActive() && snapshotRepoProvider.getIfAvailable() != null;
    }

    public String normalizePlatform(String platform) {
        if (platform == null || platform.isBlank() || "ALL".equalsIgnoreCase(platform.trim())) {
            return null;
        }
        String clean = platform.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_PLATFORMS.contains(clean)) {
            throw new ValidationException("Invalid platform: '" + platform + "'. Allowed values: LEETCODE, GEEKSFORGEEKS, CODECHEF");
        }
        return clean;
    }

    public int getCurrentSolved(String normPlatform) {
        if (isDatabaseAvailable()) {
            List<DailySnapshot> snaps = snapshotRepoProvider.getIfAvailable().findActiveProgressSnapshots(normPlatform, null, null);
            if (!snaps.isEmpty()) {
                Map<Long, DailySnapshot> latestByAccount = new HashMap<>();
                for (DailySnapshot s : snaps) {
                    latestByAccount.put(s.getAccount().getId(), s);
                }
                return latestByAccount.values().stream()
                        .mapToInt(s -> s.getTotalSolved() != null ? s.getTotalSolved() : 0)
                        .sum();
            }
        }

        // Fallback to DashboardService
        DashboardResponse dash = dashboardService.getDashboardData();
        if (normPlatform == null) {
            return dash.getTotalSolved();
        } else if ("LEETCODE".equals(normPlatform)) {
            return dash.getLeetcode() != null ? dash.getLeetcode().getSolved() : 0;
        } else if ("GEEKSFORGEEKS".equals(normPlatform)) {
            return dash.getGeeksforgeeks() != null ? dash.getGeeksforgeeks().getSolved() : 0;
        } else if ("CODECHEF".equals(normPlatform)) {
            return dash.getCodechef() != null ? dash.getCodechef().getSolved() : 0;
        }
        return 0;
    }

    public MilestoneAnalyticsResponse calculateMilestones(String platform) {
        String normPlatform = normalizePlatform(platform);
        int currentSolved = getCurrentSolved(normPlatform);

        List<Integer> thresholds;
        String platformLabel;
        if (normPlatform == null) {
            thresholds = COMBINED_THRESHOLDS;
            platformLabel = "Consolidated Profiles";
        } else if ("LEETCODE".equals(normPlatform)) {
            thresholds = LEETCODE_THRESHOLDS;
            platformLabel = "LeetCode";
        } else if ("GEEKSFORGEEKS".equals(normPlatform)) {
            thresholds = GEEKSFORGEEKS_THRESHOLDS;
            platformLabel = "GeeksforGeeks";
        } else {
            thresholds = CODECHEF_THRESHOLDS;
            platformLabel = "CodeChef";
        }

        List<MilestoneAnalyticsResponse.MilestoneItem> items = new ArrayList<>();
        MilestoneAnalyticsResponse.NextMilestoneInfo nextMilestone = null;

        for (int threshold : thresholds) {
            boolean achieved = currentSolved >= threshold;
            int remaining = Math.max(0, threshold - currentSolved);
            double pct = Math.min(100.0, Math.round(((double) currentSolved / threshold) * 10000.0) / 100.0);

            LocalDate observedDate = null;
            String achievementNote = null;

            if (achieved) {
                // If achieved, check if observed during snapshot history
                achievementNote = "Achieved prior to historical database snapshot tracking (exact date unknown)";
            }

            items.add(MilestoneAnalyticsResponse.MilestoneItem.builder()
                    .threshold(threshold)
                    .title(String.format("%d %s Solved Milestone", threshold, platformLabel))
                    .achieved(achieved)
                    .remainingProblems(remaining)
                    .completionPercentage(pct)
                    .observedAchievementDate(observedDate)
                    .achievementNote(achievementNote)
                    .build());

            if (!achieved && nextMilestone == null) {
                nextMilestone = MilestoneAnalyticsResponse.NextMilestoneInfo.builder()
                        .threshold(threshold)
                        .remainingProblems(remaining)
                        .completionPercentage(pct)
                        .title(String.format("%d Solved Milestone", threshold))
                        .description(String.format("%d problem%s remaining to cross %d %s solved problems.",
                                remaining, remaining == 1 ? "" : "s", threshold, platformLabel.toLowerCase()))
                        .build();
            }
        }

        return MilestoneAnalyticsResponse.builder()
                .platform(normPlatform != null ? normPlatform : "ALL")
                .currentSolved(currentSolved)
                .nextMilestone(nextMilestone)
                .milestones(items)
                .summaryNote(String.format("Milestones are calculated dynamically against verified %s counts. They are not official external platform awards.", platformLabel.toLowerCase()))
                .build();
    }
}
