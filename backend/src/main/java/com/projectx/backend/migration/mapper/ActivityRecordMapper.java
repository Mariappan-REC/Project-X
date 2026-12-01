package com.projectx.backend.migration.mapper;

import com.projectx.backend.persistence.entity.ActivityRecord;
import com.projectx.backend.persistence.entity.PlatformAccount;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Mapper for creating ActivityRecord entities from platform submission calendars.
 * Handles both UNIX epoch timestamp seconds (LeetCode) and ISO date strings (GFG, CodeChef).
 */
@Component
public class ActivityRecordMapper {

    public List<ActivityRecord> mapSubmissionCalendar(PlatformAccount account, 
                                                      Map<String, Integer> submissionCalendar, 
                                                      Instant observedAt, 
                                                      String platform) {
        if (account == null || submissionCalendar == null || submissionCalendar.isEmpty()) {
            return Collections.emptyList();
        }

        Instant effectiveObservedAt = observedAt != null ? observedAt : Instant.now();
        String sourceName = platform != null ? platform.toUpperCase() + "_CALENDAR" : "CALENDAR";
        List<ActivityRecord> records = new ArrayList<>();

        for (Map.Entry<String, Integer> entry : submissionCalendar.entrySet()) {
            String key = entry.getKey();
            Integer count = entry.getValue();

            if (key == null || count == null || count <= 0) {
                continue;
            }

            LocalDate activityDate = parseActivityDate(key.trim());
            if (activityDate == null) {
                continue;
            }

            records.add(ActivityRecord.builder()
                    .account(account)
                    .activityDate(activityDate)
                    .activityCount(count)
                    .activityType("SUBMISSIONS")
                    .source(sourceName)
                    .provenance("LIVE")
                    .migrationOrigin(DailySnapshotMapper.DEFAULT_MIGRATION_ORIGIN)
                    .observedAt(effectiveObservedAt)
                    .build());
        }

        return records;
    }

    private LocalDate parseActivityDate(String key) {
        // Try parsing as UNIX epoch seconds (e.g. LeetCode "1769817600")
        if (key.matches("^\\d{9,12}$")) {
            try {
                long epochSeconds = Long.parseLong(key);
                return Instant.ofEpochSecond(epochSeconds)
                        .atZone(DailySnapshotMapper.IST_ZONE)
                        .toLocalDate();
            } catch (Exception ignored) {
            }
        }

        // Try parsing as ISO-8601 LocalDate (e.g. "2026-11-24")
        try {
            return LocalDate.parse(key);
        } catch (DateTimeParseException ignored) {
        }

        return null;
    }
}
