package com.projectx.backend.sync.config;

import com.projectx.backend.exception.ValidationException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * Configuration policy governing automatic daily historical snapshot collection.
 * Defaults:
 * - enabled: false (safety default)
 * - preferredTime: "20:00" IST
 * - timezone: "Asia/Kolkata"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailySnapshotPolicy {

    public static final String DEFAULT_TIMEZONE = "Asia/Kolkata";
    public static final String DEFAULT_PREFERRED_TIME = "20:00";

    @Builder.Default
    private boolean enabled = false;

    @Builder.Default
    private String preferredTime = DEFAULT_PREFERRED_TIME;

    @Builder.Default
    private String timezone = DEFAULT_TIMEZONE;

    public static DailySnapshotPolicy createDefault() {
        return DailySnapshotPolicy.builder()
                .enabled(false)
                .preferredTime(DEFAULT_PREFERRED_TIME)
                .timezone(DEFAULT_TIMEZONE)
                .build();
    }

    public ZoneId resolveZoneId() {
        try {
            return timezone != null && !timezone.isBlank() ? ZoneId.of(timezone.trim()) : ZoneId.of(DEFAULT_TIMEZONE);
        } catch (Exception e) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    public LocalTime parsePreferredTime() {
        try {
            return preferredTime != null && !preferredTime.isBlank() ? LocalTime.parse(preferredTime.trim()) : LocalTime.of(20, 0);
        } catch (DateTimeParseException e) {
            return LocalTime.of(20, 0);
        }
    }

    public void validate() {
        if (preferredTime != null && !preferredTime.isBlank()) {
            try {
                LocalTime.parse(preferredTime.trim());
            } catch (DateTimeParseException e) {
                throw new ValidationException(
                        "Invalid preferred daily collection time format: '" + preferredTime + "'. Expected HH:mm (e.g. 20:00).");
            }
        }
        if (timezone != null && !timezone.isBlank()) {
            try {
                ZoneId.of(timezone.trim());
            } catch (Exception e) {
                throw new ValidationException(
                        "Invalid timezone: '" + timezone + "'. Expected a valid IANA time zone identifier (e.g. Asia/Kolkata).");
            }
        }
    }
}
