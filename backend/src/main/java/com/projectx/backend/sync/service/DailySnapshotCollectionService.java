package com.projectx.backend.sync.service;

import com.projectx.backend.dto.CodeChefConfig;
import com.projectx.backend.dto.GeeksForGeeksConfig;
import com.projectx.backend.dto.LeetCodeConfig;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.config.DailySnapshotPolicy;
import com.projectx.backend.sync.config.PlatformScheduleSettings;
import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.dto.DailySnapshotStatusResponse;
import com.projectx.backend.sync.dto.PlatformSnapshotCoverageDto;
import com.projectx.backend.sync.model.PlatformRetryState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Service managing daily historical snapshot eligibility, collection coordination,
 * and coverage status reporting.
 *
 * Invariants:
 * - Operates across Asia/Kolkata calendar day boundaries.
 * - Enforces zero duplicate network requests if a genuine snapshot already exists for today.
 * - Distinguishes CAPTURED, PENDING, RETRY_WAITING, COOLDOWN, PERSISTENCE_PENDING,
 *   DISABLED, NOT_CONFIGURED, and UNAVAILABLE.
 * - Strictly non-mutating on status introspection.
 */
@Slf4j
@Service
public class DailySnapshotCollectionService {

    public static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter PRESENTATION_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z").withZone(IST_ZONE);
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(IST_ZONE);

    private final SynchronizationSettingsService settingsService;
    private final SynchronizationRuntimeStateService runtimeStateService;
    private final LeetCodeService leetCodeService;
    private final GeeksForGeeksService geeksForGeeksService;
    private final CodeChefService codeChefService;
    private final Clock clock;

    private final DailySnapshotRepository snapshotRepository;
    private final PlatformAccountRepository accountRepository;
    private final PlatformPersistenceService persistenceService;

    @Autowired
    public DailySnapshotCollectionService(
            SynchronizationSettingsService settingsService,
            SynchronizationRuntimeStateService runtimeStateService,
            LeetCodeService leetCodeService,
            GeeksForGeeksService geeksForGeeksService,
            CodeChefService codeChefService,
            Clock clock,
            @Autowired(required = false) DailySnapshotRepository snapshotRepository,
            @Autowired(required = false) PlatformAccountRepository accountRepository,
            @Autowired(required = false) PlatformPersistenceService persistenceService) {
        this.settingsService = settingsService;
        this.runtimeStateService = runtimeStateService;
        this.leetCodeService = leetCodeService;
        this.geeksForGeeksService = geeksForGeeksService;
        this.codeChefService = codeChefService;
        this.clock = clock;
        this.snapshotRepository = snapshotRepository;
        this.accountRepository = accountRepository;
        this.persistenceService = persistenceService;
    }

    /**
     * Determines whether a genuine daily snapshot already exists for the given platform on today's IST date.
     */
    public boolean isSnapshotCapturedToday(String platform) {
        if (platform == null) return false;
        String key = platform.trim().toUpperCase();
        LocalDate todayIst = LocalDate.now(clock.withZone(IST_ZONE));

        if (snapshotRepository != null && accountRepository != null) {
            Optional<PlatformAccount> accountOpt = accountRepository.findByPlatformAndActiveTrue(key);
            if (accountOpt.isPresent()) {
                return snapshotRepository.existsByAccountIdAndSnapshotDate(accountOpt.get().getId(), todayIst);
            }
        }

        // Fallback / JSON-only mode check
        Instant lastSuccess = getPlatformLastSuccessfulSync(key);
        if (lastSuccess != null) {
            LocalDate lastSuccessDate = lastSuccess.atZone(IST_ZONE).toLocalDate();
            return todayIst.equals(lastSuccessDate);
        }

        return false;
    }

    /**
     * Checks if a platform is eligible for daily snapshot collection right now.
     */
    public boolean isDailySnapshotDue(String platform, SynchronizationSettings settings, Instant now) {
        if (platform == null || settings == null) return false;
        String key = platform.trim().toUpperCase();

        if (!settings.isGlobalEnabled()) return false;

        DailySnapshotPolicy policy = settings.getDailySnapshotPolicy();
        if (policy == null || !policy.isEnabled()) return false;

        PlatformScheduleSettings pSettings = settings.getPlatforms().get(key);
        if (pSettings == null || !pSettings.isEnabled()) return false;

        if (!isPlatformConfigured(key)) return false;

        // If today's snapshot is already captured, requirement is satisfied! Zero additional network requests.
        if (isSnapshotCapturedToday(key)) {
            return false;
        }

        // Check active cooldown or retry delays
        if (runtimeStateService != null) {
            PlatformRetryState retryState = runtimeStateService.getPlatformRetryState(key);
            if (retryState != null) {
                if (retryState.isInCooldown(now)) {
                    return false;
                }
                if (retryState.getNextRetryPermittedAt() != null && now.isBefore(retryState.getNextRetryPermittedAt())) {
                    return false;
                }
                if (retryState.getLastFailureCategory() != null && !retryState.getLastFailureCategory().isRetryable()) {
                    return false;
                }
            }
        }

        // Check preferred collection time
        ZoneId zone = policy.resolveZoneId();
        LocalTime preferredTime = policy.parsePreferredTime();
        LocalTime currentLocalTime = now.atZone(zone).toLocalTime();

        return !currentLocalTime.isBefore(preferredTime);
    }

    /**
     * Produces read-only status introspection for GET /api/sync/snapshot-status.
     * Strictly non-mutating: zero network requests and zero database writes.
     */
    public DailySnapshotStatusResponse getSnapshotStatus() {
        SynchronizationSettings settings = settingsService.getSettings();
        DailySnapshotPolicy policy = settings != null ? settings.getDailySnapshotPolicy() : DailySnapshotPolicy.createDefault();
        Instant now = Instant.now(clock);
        ZoneId zone = policy.resolveZoneId();
        LocalDate currentIstDate = LocalDate.now(clock.withZone(zone));

        Map<String, PlatformSnapshotCoverageDto> platformMap = new LinkedHashMap<>();
        for (String platform : SynchronizationSettingsService.SUPPORTED_PLATFORMS) {
            platformMap.put(platform, buildPlatformCoverage(platform, settings, policy, currentIstDate, now, zone));
        }

        int pendingRecovery = persistenceService != null ? persistenceService.getPendingRecoveryCount() : 0;

        return DailySnapshotStatusResponse.builder()
                .currentIstDate(currentIstDate)
                .currentIstDateFormatted(currentIstDate.toString() + " (" + zone.getId() + ")")
                .dailyCollectionEnabled(policy.isEnabled())
                .preferredCollectionTime(policy.getPreferredTime())
                .timezone(zone.getId())
                .globalSchedulingEnabled(settings != null && settings.isGlobalEnabled())
                .pendingRecoveryCount(pendingRecovery)
                .generatedAt(now.toString())
                .generatedAtFormatted(PRESENTATION_FORMATTER.format(now))
                .platforms(platformMap)
                .build();
    }

    private PlatformSnapshotCoverageDto buildPlatformCoverage(
            String platform,
            SynchronizationSettings settings,
            DailySnapshotPolicy policy,
            LocalDate currentIstDate,
            Instant now,
            ZoneId zone) {

        String username = getPlatformUsername(platform);
        boolean configured = isPlatformConfigured(platform);
        PlatformScheduleSettings pSettings = settings != null ? settings.getPlatforms().get(platform) : null;
        boolean platformEnabled = pSettings != null && pSettings.isEnabled();
        boolean globalEnabled = settings != null && settings.isGlobalEnabled();
        boolean dailyEnabled = policy != null && policy.isEnabled();

        // 1. NOT_CONFIGURED check
        if (!configured) {
            return PlatformSnapshotCoverageDto.builder()
                    .platform(platform)
                    .username(username)
                    .configured(false)
                    .platformEnabled(platformEnabled)
                    .status("NOT_CONFIGURED")
                    .capturedToday(false)
                    .reason("Platform is not configured with an active user account")
                    .build();
        }

        // Database lookup for today and latest snapshot
        DailySnapshot latestSnapshot = null;
        boolean capturedToday = false;
        if (snapshotRepository != null && accountRepository != null) {
            Optional<PlatformAccount> accountOpt = accountRepository.findByPlatformAndActiveTrue(platform);
            if (accountOpt.isPresent()) {
                Long accountId = accountOpt.get().getId();
                capturedToday = snapshotRepository.existsByAccountIdAndSnapshotDate(accountId, currentIstDate);
                latestSnapshot = snapshotRepository.findTopByAccountIdOrderBySnapshotDateDesc(accountId).orElse(null);
            }
        } else {
            // JSON-only mode fallback
            Instant lastSuccess = getPlatformLastSuccessfulSync(platform);
            if (lastSuccess != null) {
                LocalDate lastDate = lastSuccess.atZone(zone).toLocalDate();
                capturedToday = currentIstDate.equals(lastDate);
            }
        }

        LocalDate lastSnapDate = latestSnapshot != null ? latestSnapshot.getSnapshotDate() : null;
        Instant lastObservedAt = latestSnapshot != null ? latestSnapshot.getObservedAt() : getPlatformLastSuccessfulSync(platform);
        Integer totalSolved = latestSnapshot != null ? latestSnapshot.getTotalSolved() : getPlatformSolvedCount(platform);

        // 2. CAPTURED check
        if (capturedToday) {
            return PlatformSnapshotCoverageDto.builder()
                    .platform(platform)
                    .username(username)
                    .configured(true)
                    .platformEnabled(platformEnabled)
                    .status("CAPTURED")
                    .capturedToday(true)
                    .lastSnapshotDate(lastSnapDate != null ? lastSnapDate : currentIstDate)
                    .lastSnapshotDateFormatted(lastSnapDate != null ? lastSnapDate.toString() : currentIstDate.toString())
                    .lastObservedAt(lastObservedAt)
                    .lastObservedAtFormatted(lastObservedAt != null ? PRESENTATION_FORMATTER.format(lastObservedAt) : null)
                    .totalSolved(totalSolved)
                    .reason("Daily snapshot successfully captured for " + currentIstDate)
                    .build();
        }

        // 3. PERSISTENCE_PENDING check (Pending recovery observation queued for MySQL)
        if (hasPendingRecoveryFile(platform)) {
            return PlatformSnapshotCoverageDto.builder()
                    .platform(platform)
                    .username(username)
                    .configured(true)
                    .platformEnabled(platformEnabled)
                    .status("PERSISTENCE_PENDING")
                    .capturedToday(false)
                    .lastSnapshotDate(lastSnapDate)
                    .lastSnapshotDateFormatted(lastSnapDate != null ? lastSnapDate.toString() : null)
                    .lastObservedAt(lastObservedAt)
                    .lastObservedAtFormatted(lastObservedAt != null ? PRESENTATION_FORMATTER.format(lastObservedAt) : null)
                    .totalSolved(totalSolved)
                    .reason("Observation captured but queued in durable storage awaiting MySQL recovery")
                    .build();
        }

        // 4. Runtime state check (Cooldown, Retry Waiting, Permanent failure)
        PlatformRetryState rs = runtimeStateService != null ? runtimeStateService.getPlatformRetryState(platform) : null;
        if (rs != null) {
            if (rs.isInCooldown(now)) {
                return PlatformSnapshotCoverageDto.builder()
                        .platform(platform)
                        .username(username)
                        .configured(true)
                        .platformEnabled(platformEnabled)
                        .status("COOLDOWN")
                        .capturedToday(false)
                        .lastSnapshotDate(lastSnapDate)
                        .lastSnapshotDateFormatted(lastSnapDate != null ? lastSnapDate.toString() : null)
                        .lastObservedAt(lastObservedAt)
                        .lastObservedAtFormatted(lastObservedAt != null ? PRESENTATION_FORMATTER.format(lastObservedAt) : null)
                        .totalSolved(totalSolved)
                        .reason("Platform is in active provider cooldown until " + PRESENTATION_FORMATTER.format(rs.getCooldownExpiresAt()))
                        .nextEligibleCheckAt(rs.getCooldownExpiresAt())
                        .nextEligibleCheckAtFormatted(PRESENTATION_FORMATTER.format(rs.getCooldownExpiresAt()))
                        .build();
            }

            if (rs.getConsecutiveFailures() > 0 && rs.getNextRetryPermittedAt() != null && now.isBefore(rs.getNextRetryPermittedAt())) {
                return PlatformSnapshotCoverageDto.builder()
                        .platform(platform)
                        .username(username)
                        .configured(true)
                        .platformEnabled(platformEnabled)
                        .status("RETRY_WAITING")
                        .capturedToday(false)
                        .lastSnapshotDate(lastSnapDate)
                        .lastSnapshotDateFormatted(lastSnapDate != null ? lastSnapDate.toString() : null)
                        .lastObservedAt(lastObservedAt)
                        .lastObservedAtFormatted(lastObservedAt != null ? PRESENTATION_FORMATTER.format(lastObservedAt) : null)
                        .totalSolved(totalSolved)
                        .reason("Pending retry backoff until " + PRESENTATION_FORMATTER.format(rs.getNextRetryPermittedAt()))
                        .nextEligibleCheckAt(rs.getNextRetryPermittedAt())
                        .nextEligibleCheckAtFormatted(PRESENTATION_FORMATTER.format(rs.getNextRetryPermittedAt()))
                        .build();
            }

            if (rs.getLastFailureCategory() != null && !rs.getLastFailureCategory().isRetryable()) {
                return PlatformSnapshotCoverageDto.builder()
                        .platform(platform)
                        .username(username)
                        .configured(true)
                        .platformEnabled(platformEnabled)
                        .status("UNAVAILABLE")
                        .capturedToday(false)
                        .lastSnapshotDate(lastSnapDate)
                        .lastSnapshotDateFormatted(lastSnapDate != null ? lastSnapDate.toString() : null)
                        .lastObservedAt(lastObservedAt)
                        .lastObservedAtFormatted(lastObservedAt != null ? PRESENTATION_FORMATTER.format(lastObservedAt) : null)
                        .totalSolved(totalSolved)
                        .reason("Permanent failure (" + rs.getLastFailureCategory() + "): " +
                                (rs.getLastDiagnosticReason() != null ? rs.getLastDiagnosticReason() : "Automatic collection suspended"))
                        .build();
            }
        }

        // 5. DISABLED check
        if (!globalEnabled || !platformEnabled || !dailyEnabled) {
            String disabledReason;
            if (!globalEnabled) {
                disabledReason = "Global automatic synchronization is disabled";
            } else if (!platformEnabled) {
                disabledReason = "Synchronization schedule is disabled for " + platform;
            } else {
                disabledReason = "Daily historical snapshot automation is disabled";
            }
            return PlatformSnapshotCoverageDto.builder()
                    .platform(platform)
                    .username(username)
                    .configured(true)
                    .platformEnabled(platformEnabled)
                    .status("DISABLED")
                    .capturedToday(false)
                    .lastSnapshotDate(lastSnapDate)
                    .lastSnapshotDateFormatted(lastSnapDate != null ? lastSnapDate.toString() : null)
                    .lastObservedAt(lastObservedAt)
                    .lastObservedAtFormatted(lastObservedAt != null ? PRESENTATION_FORMATTER.format(lastObservedAt) : null)
                    .totalSolved(totalSolved)
                    .reason(disabledReason)
                    .build();
        }

        // 6. PENDING check (Awaiting preferred collection time or eligible for collection)
        LocalTime preferredTime = policy.parsePreferredTime();
        LocalTime currentLocalTime = now.atZone(zone).toLocalTime();

        if (currentLocalTime.isBefore(preferredTime)) {
            Instant preferredInstant = currentIstDate.atTime(preferredTime).atZone(zone).toInstant();
            return PlatformSnapshotCoverageDto.builder()
                    .platform(platform)
                    .username(username)
                    .configured(true)
                    .platformEnabled(platformEnabled)
                    .status("PENDING")
                    .capturedToday(false)
                    .lastSnapshotDate(lastSnapDate)
                    .lastSnapshotDateFormatted(lastSnapDate != null ? lastSnapDate.toString() : null)
                    .lastObservedAt(lastObservedAt)
                    .lastObservedAtFormatted(lastObservedAt != null ? PRESENTATION_FORMATTER.format(lastObservedAt) : null)
                    .totalSolved(totalSolved)
                    .reason("Awaiting preferred collection time (" + policy.getPreferredTime() + " IST)")
                    .nextEligibleCheckAt(preferredInstant)
                    .nextEligibleCheckAtFormatted(PRESENTATION_FORMATTER.format(preferredInstant))
                    .build();
        } else {
            return PlatformSnapshotCoverageDto.builder()
                    .platform(platform)
                    .username(username)
                    .configured(true)
                    .platformEnabled(platformEnabled)
                    .status("PENDING")
                    .capturedToday(false)
                    .lastSnapshotDate(lastSnapDate)
                    .lastSnapshotDateFormatted(lastSnapDate != null ? lastSnapDate.toString() : null)
                    .lastObservedAt(lastObservedAt)
                    .lastObservedAtFormatted(lastObservedAt != null ? PRESENTATION_FORMATTER.format(lastObservedAt) : null)
                    .totalSolved(totalSolved)
                    .reason("Preferred collection time reached (" + policy.getPreferredTime() + " IST); eligible for automatic collection")
                    .build();
        }
    }

    private boolean hasPendingRecoveryFile(String platform) {
        Path recDir = Path.of("data/recovery");
        if (!Files.exists(recDir)) return false;
        try (var stream = Files.list(recDir)) {
            return stream.anyMatch(p -> p.getFileName().toString().toUpperCase().contains(platform.toUpperCase())
                    && p.getFileName().toString().endsWith(".json"));
        } catch (Exception e) {
            return false;
        }
    }

    private Instant getPlatformLastSuccessfulSync(String platform) {
        if (runtimeStateService != null) {
            PlatformRetryState rs = runtimeStateService.getPlatformRetryState(platform);
            if (rs != null && rs.getLastSuccessfulSync() != null) {
                return rs.getLastSuccessfulSync();
            }
        }
        try {
            switch (platform) {
                case "LEETCODE" -> {
                    LeetCodeConfig cfg = leetCodeService.getConfig();
                    if (cfg != null && cfg.getLastUpdated() != null) return Instant.parse(cfg.getLastUpdated());
                }
                case "GEEKSFORGEEKS" -> {
                    GeeksForGeeksConfig cfg = geeksForGeeksService.getConfig();
                    if (cfg != null && cfg.getLastUpdated() != null) return Instant.parse(cfg.getLastUpdated());
                }
                case "CODECHEF" -> {
                    CodeChefConfig cfg = codeChefService.getConfig();
                    if (cfg != null && cfg.getLastUpdated() != null) return Instant.parse(cfg.getLastUpdated());
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private Integer getPlatformSolvedCount(String platform) {
        try {
            switch (platform) {
                case "LEETCODE" -> {
                    var stats = leetCodeService.getStats();
                    if (stats != null && stats.getProvenance() != DataProvenance.SAMPLE) return stats.getSolved();
                }
                case "GEEKSFORGEEKS" -> {
                    var stats = geeksForGeeksService.getStats();
                    if (stats != null && stats.getProvenance() != DataProvenance.SAMPLE) return stats.getSolved();
                }
                case "CODECHEF" -> {
                    var stats = codeChefService.getStats();
                    if (stats != null && stats.getProvenance() != DataProvenance.SAMPLE) return stats.getSolved();
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String getPlatformUsername(String platform) {
        switch (platform) {
            case "LEETCODE" -> {
                LeetCodeConfig cfg = leetCodeService.getConfig();
                return cfg != null ? cfg.getUsername() : null;
            }
            case "GEEKSFORGEEKS" -> {
                GeeksForGeeksConfig cfg = geeksForGeeksService.getConfig();
                return cfg != null ? cfg.getUsername() : null;
            }
            case "CODECHEF" -> {
                CodeChefConfig cfg = codeChefService.getConfig();
                return cfg != null ? cfg.getUsername() : null;
            }
            default -> {
                return null;
            }
        }
    }

    private boolean isPlatformConfigured(String platform) {
        switch (platform) {
            case "LEETCODE" -> {
                LeetCodeConfig cfg = leetCodeService.getConfig();
                return cfg != null && cfg.isConfigured() && cfg.getUsername() != null && !cfg.getUsername().isBlank();
            }
            case "GEEKSFORGEEKS" -> {
                GeeksForGeeksConfig cfg = geeksForGeeksService.getConfig();
                return cfg != null && cfg.isConfigured() && cfg.getUsername() != null && !cfg.getUsername().isBlank();
            }
            case "CODECHEF" -> {
                CodeChefConfig cfg = codeChefService.getConfig();
                return cfg != null && cfg.isConfigured() && cfg.getUsername() != null && !cfg.getUsername().isBlank();
            }
            default -> {
                return false;
            }
        }
    }
}
