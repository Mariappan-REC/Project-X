package com.projectx.backend.service;

import com.projectx.backend.dto.ProductivityAnalyticsResponse;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.ActivityRecord;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.repository.ActivityRecordRepository;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service evaluating productivity, weekday activity distributions,
 * streaks, and calendar patterns from stored activity records.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class ProductivityAnalyticsService {

    public static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<String> ALLOWED_PLATFORMS = Set.of("LEETCODE", "GEEKSFORGEEKS", "CODECHEF");

    private final ObjectProvider<ActivityRecordRepository> activityRepoProvider;
    private final ObjectProvider<DailySnapshotRepository> snapshotRepoProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceProvider;
    private final DashboardService dashboardService;

    public ProductivityAnalyticsService(
            ObjectProvider<ActivityRecordRepository> activityRepoProvider,
            ObjectProvider<DailySnapshotRepository> snapshotRepoProvider,
            ObjectProvider<PlatformPersistenceService> persistenceProvider,
            DashboardService dashboardService) {
        this.activityRepoProvider = activityRepoProvider;
        this.snapshotRepoProvider = snapshotRepoProvider;
        this.persistenceProvider = persistenceProvider;
        this.dashboardService = dashboardService;
    }

    private boolean isDatabaseAvailable() {
        PlatformPersistenceService persistence = persistenceProvider.getIfAvailable();
        return persistence != null && persistence.isPersistenceActive() && activityRepoProvider.getIfAvailable() != null;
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

    public ProductivityAnalyticsResponse calculateProductivity(String platform, LocalDate from, LocalDate to) {
        String normPlatform = normalizePlatform(platform);
        validateDateRange(from, to);

        if (!isDatabaseAvailable()) {
            return buildFallbackProductivity(normPlatform, from, to);
        }

        List<ActivityRecord> records = activityRepoProvider.getIfAvailable().findActiveActivityRecords(normPlatform, null, from, to);
        if (records.isEmpty()) {
            return buildEmptyProductivity(normPlatform, from, to);
        }

        // Distinct calendar dates across active platforms (mathematical union)
        Set<LocalDate> distinctDates = records.stream()
                .map(ActivityRecord::getActivityDate)
                .collect(Collectors.toCollection(TreeSet::new));

        long distinctActiveDays = distinctDates.size();

        // Weekday distribution (MONDAY -> count, TUESDAY -> count, ...)
        Map<String, Long> weekdayDist = new LinkedHashMap<>();
        for (DayOfWeek dow : DayOfWeek.values()) {
            weekdayDist.put(dow.name(), 0L);
        }
        for (LocalDate d : distinctDates) {
            String dayName = d.getDayOfWeek().name();
            weekdayDist.put(dayName, weekdayDist.get(dayName) + 1L);
        }

        // Most frequently active weekdays
        long maxWeekdayCount = weekdayDist.values().stream().mapToLong(Long::longValue).max().orElse(0L);
        List<String> topWeekdays = maxWeekdayCount > 0
                ? weekdayDist.entrySet().stream()
                        .filter(e -> e.getValue() == maxWeekdayCount)
                        .map(Map.Entry::getKey)
                        .toList()
                : Collections.emptyList();

        // Weekly active-day distribution (Monday to Sunday calendar weeks)
        List<ProductivityAnalyticsResponse.WeeklyActiveBucket> weeklyDist = calculateWeeklyDistribution(distinctDates);

        // Monthly active-day distribution (e.g. "2026-03", "2026-11")
        List<ProductivityAnalyticsResponse.MonthlyActiveBucket> monthlyDist = calculateMonthlyDistribution(distinctDates);

        // Streaks calculation from distinct dates
        List<LocalDate> sortedDates = new ArrayList<>(distinctDates);
        int longestStreak = calculateLongestStreak(sortedDates);
        int currentStreak = calculateCurrentStreak(sortedDates);

        // Provider-reported streaks from snapshots or fallback
        Map<String, Integer> providerStreaks = extractProviderStreaks();

        // Platform activity distribution (volume of records per platform)
        Map<String, Long> platformActivity = records.stream()
                .collect(Collectors.groupingBy(r -> r.getAccount().getPlatform(), Collectors.counting()));

        // Recent activity events (latest 10)
        List<ProductivityAnalyticsResponse.RecentActivityEvent> recentEvents = records.stream()
                .sorted(Comparator.comparing(ActivityRecord::getActivityDate, Comparator.reverseOrder())
                        .thenComparing(ActivityRecord::getId, Comparator.reverseOrder()))
                .limit(10)
                .map(r -> ProductivityAnalyticsResponse.RecentActivityEvent.builder()
                        .date(r.getActivityDate())
                        .platform(r.getAccount().getPlatform())
                        .count(r.getActivityCount())
                        .activityType(r.getActivityType())
                        .build())
                .toList();

        return ProductivityAnalyticsResponse.builder()
                .platformFilter(normPlatform != null ? normPlatform : "ALL")
                .from(from != null ? from : sortedDates.get(0))
                .to(to != null ? to : sortedDates.get(sortedDates.size() - 1))
                .distinctRecordedActiveDays(distinctActiveDays)
                .weekdayDistribution(weekdayDist)
                .mostFrequentlyActiveWeekdays(topWeekdays)
                .weeklyActiveDayDistribution(weeklyDist)
                .monthlyActiveDayDistribution(monthlyDist)
                .longestRecordedStreakDays(longestStreak)
                .currentRecordedStreakDays(currentStreak)
                .providerReportedStreaks(providerStreaks)
                .platformActivityDistribution(platformActivity)
                .recentActivityEvents(recentEvents)
                .metricSemanticsNote("Active days represent distinct calendar dates with recorded activity in Project X (Asia/Kolkata). The absence of an activity record on a date indicates that no activity was synced or imported for that date, rather than confirmed zero practice. Activity counts reflect provider-reported events; submission attempts, accepted solutions, and problems solved are distinct platform concepts.")
                .build();
    }

    private List<ProductivityAnalyticsResponse.WeeklyActiveBucket> calculateWeeklyDistribution(Set<LocalDate> dates) {
        if (dates.isEmpty()) return Collections.emptyList();

        Map<LocalDate, Long> weekStartCounts = new TreeMap<>();
        for (LocalDate d : dates) {
            LocalDate monday = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            weekStartCounts.put(monday, weekStartCounts.getOrDefault(monday, 0L) + 1L);
        }

        List<ProductivityAnalyticsResponse.WeeklyActiveBucket> result = new ArrayList<>();
        for (Map.Entry<LocalDate, Long> e : weekStartCounts.entrySet()) {
            LocalDate start = e.getKey();
            LocalDate end = start.plusDays(6);
            result.add(ProductivityAnalyticsResponse.WeeklyActiveBucket.builder()
                    .weekStart(start)
                    .weekEnd(end)
                    .activeDays(e.getValue())
                    .build());
        }
        return result;
    }

    private List<ProductivityAnalyticsResponse.MonthlyActiveBucket> calculateMonthlyDistribution(Set<LocalDate> dates) {
        if (dates.isEmpty()) return Collections.emptyList();

        DateTimeFormatter ymFmt = DateTimeFormatter.ofPattern("yyyy-MM");
        Map<String, Long> monthCounts = new TreeMap<>();
        for (LocalDate d : dates) {
            String ym = d.format(ymFmt);
            monthCounts.put(ym, monthCounts.getOrDefault(ym, 0L) + 1L);
        }

        List<ProductivityAnalyticsResponse.MonthlyActiveBucket> result = new ArrayList<>();
        for (Map.Entry<String, Long> e : monthCounts.entrySet()) {
            result.add(ProductivityAnalyticsResponse.MonthlyActiveBucket.builder()
                    .yearMonth(e.getKey())
                    .activeDays(e.getValue())
                    .build());
        }
        return result;
    }

    private int calculateLongestStreak(List<LocalDate> sortedDates) {
        if (sortedDates.isEmpty()) return 0;
        int maxStreak = 1;
        int currentStreak = 1;

        for (int i = 1; i < sortedDates.size(); i++) {
            long diff = ChronoUnit.DAYS.between(sortedDates.get(i - 1), sortedDates.get(i));
            if (diff == 1) {
                currentStreak++;
                if (currentStreak > maxStreak) {
                    maxStreak = currentStreak;
                }
            } else if (diff > 1) {
                currentStreak = 1;
            }
        }
        return maxStreak;
    }

    private int calculateCurrentStreak(List<LocalDate> sortedDates) {
        if (sortedDates.isEmpty()) return 0;
        LocalDate latest = sortedDates.get(sortedDates.size() - 1);
        LocalDate todayIst = LocalDate.now(IST_ZONE);

        // Current streak is active if latest active day was today or yesterday
        long daysFromLatest = ChronoUnit.DAYS.between(latest, todayIst);
        if (daysFromLatest > 1) {
            return 0; // Streak broken
        }

        int streak = 1;
        for (int i = sortedDates.size() - 1; i > 0; i--) {
            long diff = ChronoUnit.DAYS.between(sortedDates.get(i - 1), sortedDates.get(i));
            if (diff == 1) {
                streak++;
            } else {
                break;
            }
        }
        return streak;
    }

    private Map<String, Integer> extractProviderStreaks() {
        Map<String, Integer> streaks = new LinkedHashMap<>();
        if (snapshotRepoProvider != null && snapshotRepoProvider.getIfAvailable() != null) {
            try {
                List<DailySnapshot> snaps = snapshotRepoProvider.getIfAvailable().findActiveProgressSnapshots(null, null, null);
                if (snaps != null && !snaps.isEmpty()) {
                    for (DailySnapshot s : snaps) {
                        if (s.getAccount() != null && s.getAccount().getPlatform() != null) {
                            String plat = s.getAccount().getPlatform().toUpperCase(Locale.ROOT);
                            if (s.getCurrentStreak() != null && !streaks.containsKey(plat + "_CURRENT_STREAK")) {
                                streaks.put(plat + "_CURRENT_STREAK", s.getCurrentStreak());
                            }
                            if (s.getMaxStreak() != null && !streaks.containsKey(plat + "_MAX_STREAK")) {
                                streaks.put(plat + "_MAX_STREAK", s.getMaxStreak());
                            }
                        }
                    }
                    if (!streaks.isEmpty()) {
                        return streaks;
                    }
                }
            } catch (Exception e) {
                log.debug("Could not extract streaks from snapshots: {}", e.getMessage());
            }
        }
        try {
            var dash = dashboardService.getDashboardData();
            if (dash.getLeetcode() != null) {
                streaks.put("LEETCODE_CURRENT_STREAK", dash.getLeetcode().getStreak());
                streaks.put("LEETCODE_MAX_STREAK", dash.getLeetcode().getMaxStreak());
            }
            if (dash.getGeeksforgeeks() != null) {
                streaks.put("GEEKSFORGEEKS_CURRENT_STREAK", dash.getGeeksforgeeks().getStreak());
                streaks.put("GEEKSFORGEEKS_MAX_STREAK", dash.getGeeksforgeeks().getMaxStreak());
            }
            if (dash.getCodechef() != null) {
                streaks.put("CODECHEF_CURRENT_STREAK", dash.getCodechef().getStreak());
                streaks.put("CODECHEF_MAX_STREAK", dash.getCodechef().getMaxStreak());
            }
        } catch (Exception e) {
            log.debug("Could not extract provider streaks: {}", e.getMessage());
        }
        return streaks;
    }

    private ProductivityAnalyticsResponse buildFallbackProductivity(String platform, LocalDate from, LocalDate to) {
        // Fallback using live stats dashboard data in standalone JSON mode
        var dash = dashboardService.getDashboardData();
        long activeDays = 0;
        if ("LEETCODE".equalsIgnoreCase(platform) && dash.getLeetcode() != null) {
            activeDays = dash.getLeetcode().getTotalActiveDays();
        } else if ("GEEKSFORGEEKS".equalsIgnoreCase(platform) && dash.getGeeksforgeeks() != null) {
            activeDays = dash.getGeeksforgeeks().getTotalActiveDays();
        } else if ("CODECHEF".equalsIgnoreCase(platform) && dash.getCodechef() != null) {
            activeDays = dash.getCodechef().getTotalActiveDays();
        } else {
            // Aggregate from all
            activeDays = (dash.getLeetcode() != null ? dash.getLeetcode().getTotalActiveDays() : 0)
                    + (dash.getGeeksforgeeks() != null ? dash.getGeeksforgeeks().getTotalActiveDays() : 0)
                    + (dash.getCodechef() != null ? dash.getCodechef().getTotalActiveDays() : 0);
        }

        return ProductivityAnalyticsResponse.builder()
                .platformFilter(platform != null ? platform : "ALL")
                .from(from)
                .to(to)
                .distinctRecordedActiveDays(activeDays)
                .weekdayDistribution(Collections.emptyMap())
                .mostFrequentlyActiveWeekdays(Collections.emptyList())
                .weeklyActiveDayDistribution(Collections.emptyList())
                .monthlyActiveDayDistribution(Collections.emptyList())
                .longestRecordedStreakDays(0)
                .currentRecordedStreakDays(0)
                .providerReportedStreaks(extractProviderStreaks())
                .platformActivityDistribution(Collections.emptyMap())
                .recentActivityEvents(Collections.emptyList())
                .metricSemanticsNote("Standalone mode fallback: detailed activity heatmaps require MySQL persistence.")
                .build();
    }

    private ProductivityAnalyticsResponse buildEmptyProductivity(String platform, LocalDate from, LocalDate to) {
        return ProductivityAnalyticsResponse.builder()
                .platformFilter(platform != null ? platform : "ALL")
                .from(from)
                .to(to)
                .distinctRecordedActiveDays(0)
                .weekdayDistribution(Collections.emptyMap())
                .mostFrequentlyActiveWeekdays(Collections.emptyList())
                .weeklyActiveDayDistribution(Collections.emptyList())
                .monthlyActiveDayDistribution(Collections.emptyList())
                .longestRecordedStreakDays(0)
                .currentRecordedStreakDays(0)
                .providerReportedStreaks(extractProviderStreaks())
                .platformActivityDistribution(Collections.emptyMap())
                .recentActivityEvents(Collections.emptyList())
                .metricSemanticsNote("No recorded activity matching specified criteria.")
                .build();
    }
}
