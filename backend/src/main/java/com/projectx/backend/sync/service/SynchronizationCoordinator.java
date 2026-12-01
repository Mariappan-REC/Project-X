package com.projectx.backend.sync.service;

import com.projectx.backend.dto.CodeChefConfig;
import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksConfig;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeConfig;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.persistence.service.NoOpPlatformPersistenceService;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.config.PlatformScheduleSettings;
import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.dto.PlatformScheduleState;
import com.projectx.backend.sync.dto.PlatformSyncStatusDto;
import com.projectx.backend.sync.dto.SynchronizationResult;
import com.projectx.backend.sync.dto.SynchronizationStatusResponse;
import com.projectx.backend.sync.model.PlatformScheduleLifecycleState;
import com.projectx.backend.sync.model.SynchronizationStatus;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Centralized Synchronization Coordinator for Project X.
 * Enforces single-flight concurrency locking per platform, isolates network calls
 * from database transactions, ensures safe trigger handling (MANUAL, SCHEDULED, STARTUP, RECOVERY),
 * and provides read-only synchronization status reporting with background scheduling integration.
 */
@Slf4j
@Service
public class SynchronizationCoordinator {

    public static final String PLATFORM_LEETCODE = "LEETCODE";
    public static final String PLATFORM_GEEKSFORGEEKS = "GEEKSFORGEEKS";
    public static final String PLATFORM_CODECHEF = "CODECHEF";

    private final LeetCodeService leetCodeService;
    private final GeeksForGeeksService geeksForGeeksService;
    private final CodeChefService codeChefService;
    private final PlatformPersistenceService persistenceService;

    private SynchronizationSettingsService settingsService;
    private SynchronizationScheduleService scheduleService;
    private SynchronizationRuntimeStateService runtimeStateService;
    private SynchronizationFailureClassifier failureClassifier = new SynchronizationFailureClassifier();
    private SynchronizationRetryCoordinator retryCoordinator = new SynchronizationRetryCoordinator();
    private java.time.Clock clock = java.time.Clock.systemUTC();

    private final ConcurrentHashMap<String, ReentrantLock> platformLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, PlatformSyncStatusDto> platformStatuses = new ConcurrentHashMap<>();
    private final List<SyncCompletionListener> completionListeners = new CopyOnWriteArrayList<>();

    private final ZoneId kolkataZone = ZoneId.of("Asia/Kolkata");
    private final DateTimeFormatter presentationFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z").withZone(kolkataZone);

    @Autowired
    public SynchronizationCoordinator(
            LeetCodeService leetCodeService,
            GeeksForGeeksService geeksForGeeksService,
            CodeChefService codeChefService,
            @Autowired(required = false) PlatformPersistenceService persistenceService) {
        this.leetCodeService = leetCodeService;
        this.geeksForGeeksService = geeksForGeeksService;
        this.codeChefService = codeChefService;
        this.persistenceService = persistenceService != null ? persistenceService : new NoOpPlatformPersistenceService();
    }

    @Autowired(required = false)
    public void setSettingsService(SynchronizationSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @Autowired(required = false)
    public void setScheduleService(@org.springframework.context.annotation.Lazy SynchronizationScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @Autowired(required = false)
    public void setRuntimeStateService(SynchronizationRuntimeStateService runtimeStateService) {
        this.runtimeStateService = runtimeStateService;
    }

    @Autowired(required = false)
    public void setFailureClassifier(SynchronizationFailureClassifier failureClassifier) {
        if (failureClassifier != null) this.failureClassifier = failureClassifier;
    }

    @Autowired(required = false)
    public void setRetryCoordinator(SynchronizationRetryCoordinator retryCoordinator) {
        if (retryCoordinator != null) this.retryCoordinator = retryCoordinator;
    }

    @Autowired(required = false)
    public void setClock(java.time.Clock clock) {
        if (clock != null) this.clock = clock;
    }

    public void addCompletionListener(SyncCompletionListener listener) {
        if (listener != null) {
            completionListeners.add(listener);
        }
    }

    @PostConstruct
    public void init() {
        platformLocks.put(PLATFORM_LEETCODE, new ReentrantLock());
        platformLocks.put(PLATFORM_GEEKSFORGEEKS, new ReentrantLock());
        platformLocks.put(PLATFORM_CODECHEF, new ReentrantLock());

        refreshPlatformMetadata(PLATFORM_LEETCODE);
        refreshPlatformMetadata(PLATFORM_GEEKSFORGEEKS);
        refreshPlatformMetadata(PLATFORM_CODECHEF);

        log.info("Initialized SynchronizationCoordinator with single-flight locks for [LEETCODE, GEEKSFORGEEKS, CODECHEF].");
    }

    /**
     * Synchronizes a single platform with single-flight concurrency protection.
     * If a synchronization is already running for the platform, immediately returns
     * ALREADY_RUNNING without blocking or initiating network calls.
     */
    public SynchronizationResult syncPlatform(String platformInput, SynchronizationTrigger trigger, boolean force) {
        if (platformInput == null || platformInput.trim().isEmpty()) {
            return SynchronizationResult.builder()
                    .platform("UNKNOWN")
                    .trigger(trigger != null ? trigger : SynchronizationTrigger.MANUAL)
                    .status(SynchronizationStatus.FAILED)
                    .startedAt(Instant.now())
                    .completedAt(Instant.now())
                    .durationMs(0)
                    .message("Target platform must not be blank")
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();
        }

        String platform = platformInput.trim().toUpperCase();
        SynchronizationTrigger effectiveTrigger = trigger != null ? trigger : SynchronizationTrigger.MANUAL;

        // Offline recovery trigger: strictly replay pending observations into MySQL without network fetch
        if (effectiveTrigger == SynchronizationTrigger.RECOVERY) {
            return executeRecoveryReplay(platform);
        }

        // Provider Cooldown Enforcement: neither manual nor automatic sync can bypass active cooldown
        Instant now = clock != null ? Instant.now(clock) : Instant.now();
        if (runtimeStateService != null) {
            com.projectx.backend.sync.model.PlatformRetryState retryState = runtimeStateService.getPlatformRetryState(platform);
            if (retryState != null && retryState.isInCooldown(now)) {
                long remainingSeconds = Math.max(1, java.time.Duration.between(now, retryState.getCooldownExpiresAt()).toSeconds());
                long remainingMinutes = (remainingSeconds + 59) / 60;
                String msg = String.format("Platform %s is in active provider cooldown until %s (%d min remaining). Request rejected to respect upstream rate limits.",
                        platform, presentationFormatter.format(retryState.getCooldownExpiresAt()), remainingMinutes);
                log.warn(msg);
                return SynchronizationResult.builder()
                        .platform(platform)
                        .trigger(effectiveTrigger)
                        .status(SynchronizationStatus.RATE_LIMITED)
                        .startedAt(now)
                        .completedAt(now)
                        .durationMs(0)
                        .message(msg)
                        .errorDetails(msg)
                        .providerFetchSuccess(false)
                        .persistenceSuccess(false)
                        .build();
            }
        }

        ReentrantLock lock = platformLocks.computeIfAbsent(platform, k -> new ReentrantLock());
        if (!lock.tryLock()) {
            log.warn("Synchronization for {} rejected: another synchronization is already in progress.", platform);
            return SynchronizationResult.builder()
                    .platform(platform)
                    .trigger(effectiveTrigger)
                    .status(SynchronizationStatus.ALREADY_RUNNING)
                    .startedAt(Instant.now())
                    .completedAt(Instant.now())
                    .durationMs(0)
                    .message("A synchronization is already running for " + platform)
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();
        }

        Instant start = Instant.now();
        markRunningState(platform, true, start, effectiveTrigger);

        try {
            // Re-verify cooldown eligibility after acquiring platform lock (Double-checked cooldown guard)
            Instant lockAcquiredNow = clock != null ? Instant.now(clock) : Instant.now();
            if (runtimeStateService != null) {
                com.projectx.backend.sync.model.PlatformRetryState retryState = runtimeStateService.getPlatformRetryState(platform);
                if (retryState != null && retryState.isInCooldown(lockAcquiredNow)) {
                    long remainingSeconds = Math.max(1, java.time.Duration.between(lockAcquiredNow, retryState.getCooldownExpiresAt()).toSeconds());
                    long remainingMinutes = (remainingSeconds + 59) / 60;
                    String msg = String.format("Platform %s is in active provider cooldown until %s (%d min remaining). Request rejected to respect upstream rate limits.",
                            platform, presentationFormatter.format(retryState.getCooldownExpiresAt()), remainingMinutes);
                    log.warn(msg);
                    return SynchronizationResult.builder()
                            .platform(platform)
                            .trigger(effectiveTrigger)
                            .status(SynchronizationStatus.RATE_LIMITED)
                            .startedAt(lockAcquiredNow)
                            .completedAt(lockAcquiredNow)
                            .durationMs(0)
                            .message(msg)
                            .errorDetails(msg)
                            .providerFetchSuccess(false)
                            .persistenceSuccess(false)
                            .build();
                }
            }
            return executePlatformSync(platform, effectiveTrigger, force, start);
        } finally {
            lock.unlock();
            markRunningState(platform, false, null, null);
        }
    }

    /**
     * Synchronizes all supported platforms sequentially under independent per-platform locks.
     */
    public Map<String, SynchronizationResult> syncAll(SynchronizationTrigger trigger, boolean force) {
        Map<String, SynchronizationResult> results = new LinkedHashMap<>();
        results.put(PLATFORM_LEETCODE, syncPlatform(PLATFORM_LEETCODE, trigger, force));
        results.put(PLATFORM_GEEKSFORGEEKS, syncPlatform(PLATFORM_GEEKSFORGEEKS, trigger, force));
        results.put(PLATFORM_CODECHEF, syncPlatform(PLATFORM_CODECHEF, trigger, force));
        return results;
    }

    /**
     * Read-only status summary of all platforms, active lock states, data freshness,
     * and scheduler status. Strictly non-mutating.
     */
    public SynchronizationStatusResponse getStatus() {
        List<String> activeLocks = new ArrayList<>();
        platformLocks.forEach((platform, lock) -> {
            if (lock.isLocked()) {
                activeLocks.add(platform);
            }
        });

        // Ensure platform metadata reflects current configuration
        refreshPlatformMetadata(PLATFORM_LEETCODE);
        refreshPlatformMetadata(PLATFORM_GEEKSFORGEEKS);
        refreshPlatformMetadata(PLATFORM_CODECHEF);

        SynchronizationSettings settings = settingsService != null ? settingsService.getSettings() : null;
        boolean globalEnabled = settings != null && settings.isGlobalEnabled();

        Map<String, PlatformScheduleState> scheduleStates = scheduleService != null
                ? scheduleService.getAllStates()
                : Map.of();

        List<String> queuedPlatforms = new ArrayList<>();
        Map<String, PlatformSyncStatusDto> copy = new LinkedHashMap<>();

        platformStatuses.forEach((p, dto) -> {
            PlatformSyncStatusDto enhanced = PlatformSyncStatusDto.builder()
                    .platform(dto.getPlatform())
                    .configured(dto.isConfigured())
                    .username(dto.getUsername())
                    .running(dto.isRunning())
                    .lastAttempted(dto.getLastAttempted())
                    .lastSuccessful(dto.getLastSuccessful())
                    .lastStatus(dto.getLastStatus())
                    .lastMessage(dto.getLastMessage())
                    .lastError(dto.getLastError())
                    .lastDurationMs(dto.getLastDurationMs())
                    .lastTrigger(dto.getLastTrigger())
                    .dataFreshness(dto.getDataFreshness())
                    .build();

            if (settings != null && settings.getPlatforms().containsKey(p)) {
                PlatformScheduleSettings ps = settings.getPlatforms().get(p);
                enhanced.setSchedulingEnabled(ps.isEnabled());
                enhanced.setIntervalMinutes(ps.getIntervalMinutes());
            } else {
                enhanced.setSchedulingEnabled(true);
                enhanced.setIntervalMinutes(PLATFORM_LEETCODE.equals(p) ? 60 : 120);
            }

            PlatformScheduleState ss = scheduleStates.get(p);
            if (ss != null) {
                enhanced.setState(ss.getState().name());
                boolean queued = ss.getState() == PlatformScheduleLifecycleState.QUEUED;
                enhanced.setQueued(queued);
                if (queued) {
                    queuedPlatforms.add(p);
                }

                if (globalEnabled && enhanced.isSchedulingEnabled() && enhanced.isConfigured()) {
                    enhanced.setNextScheduled(ss.getNextScheduledSync());
                    if (ss.getNextScheduledSync() != null) {
                        enhanced.setNextScheduledFormatted(presentationFormatter.format(ss.getNextScheduledSync()));
                    }
                } else {
                    enhanced.setNextScheduled(null);
                    enhanced.setNextScheduledFormatted(null);
                }
            } else {
                if (!enhanced.isConfigured()) {
                    enhanced.setState("NOT_CONFIGURED");
                } else if (!globalEnabled || !enhanced.isSchedulingEnabled()) {
                    enhanced.setState("DISABLED");
                } else {
                    enhanced.setState(dto.isRunning() ? "RUNNING" : "IDLE");
                }
                enhanced.setQueued(false);
                enhanced.setNextScheduled(null);
                enhanced.setNextScheduledFormatted(null);
            }

            if (runtimeStateService != null) {
                com.projectx.backend.sync.model.PlatformRetryState rs = runtimeStateService.getPlatformRetryState(p);
                if (rs != null) {
                    enhanced.setConsecutiveFailures(rs.getConsecutiveFailures());
                    enhanced.setCurrentRetryAttempt(rs.getCurrentRetryAttempt());
                    enhanced.setMaxRetries(settings != null ? settings.getRetryPolicy().getMaxRetries() : 2);
                    enhanced.setRemainingRetryBudget(rs.getRemainingBudget());
                    enhanced.setNextRetryAt(rs.getNextRetryPermittedAt());
                    if (rs.getNextRetryPermittedAt() != null) {
                        enhanced.setNextRetryAtFormatted(presentationFormatter.format(rs.getNextRetryPermittedAt()));
                    }
                    enhanced.setCooldownExpiresAt(rs.getCooldownExpiresAt());
                    if (rs.getCooldownExpiresAt() != null) {
                        enhanced.setCooldownExpiresAtFormatted(presentationFormatter.format(rs.getCooldownExpiresAt()));
                    }
                    Instant nowInstant = clock != null ? Instant.now(clock) : Instant.now();
                    enhanced.setInCooldown(rs.isInCooldown(nowInstant));
                    enhanced.setRetryable(rs.getLastFailureCategory() != null && rs.getLastFailureCategory().isRetryable());
                    enhanced.setLastFailureClassification(rs.getLastFailureCategory() != null ? rs.getLastFailureCategory().name() : null);

                    if (rs.isInCooldown(nowInstant)) {
                        enhanced.setState("COOLDOWN");
                    } else if (rs.getConsecutiveFailures() > 0 && rs.getNextRetryPermittedAt() != null && nowInstant.isBefore(rs.getNextRetryPermittedAt())) {
                        enhanced.setState("RETRY_WAITING");
                    }
                }
            }

            copy.put(p, enhanced);
        });

        Instant now = clock != null ? Instant.now(clock) : Instant.now();

        return SynchronizationStatusResponse.builder()
                .overallStatus(activeLocks.isEmpty() ? "IDLE" : "SYNCING")
                .globalSchedulingEnabled(globalEnabled)
                .schedulingEnabled(globalEnabled) // 10.1 backward-compatibility
                .startupSyncEnabled(settings != null && settings.isStartupSyncEnabled())
                .pendingRecoveryCount(persistenceService != null ? persistenceService.getPendingRecoveryCount() : 0)
                .generatedAt(now)
                .generatedAtFormatted(presentationFormatter.format(now))
                .activeLocks(activeLocks)
                .queuedPlatforms(queuedPlatforms)
                .platforms(copy)
                .build();
    }

    public boolean isPlatformRunning(String platform) {
        if (platform == null) return false;
        ReentrantLock lock = platformLocks.get(platform.trim().toUpperCase());
        return lock != null && lock.isLocked();
    }

    private SynchronizationResult executePlatformSync(String platform, SynchronizationTrigger trigger, boolean force, Instant start) {
        switch (platform) {
            case PLATFORM_LEETCODE -> {
                return executeLeetCodeSync(trigger, force, start);
            }
            case PLATFORM_GEEKSFORGEEKS -> {
                return executeGeeksForGeeksSync(trigger, force, start);
            }
            case PLATFORM_CODECHEF -> {
                return executeCodeChefSync(trigger, force, start);
            }
            default -> {
                return SynchronizationResult.builder()
                        .platform(platform)
                        .trigger(trigger)
                        .status(SynchronizationStatus.FAILED)
                        .startedAt(start)
                        .completedAt(Instant.now())
                        .durationMs(Duration.between(start, Instant.now()).toMillis())
                        .message("Unsupported platform: " + platform)
                        .providerFetchSuccess(false)
                        .persistenceSuccess(false)
                        .build();
            }
        }
    }

    private SynchronizationResult executeLeetCodeSync(SynchronizationTrigger trigger, boolean force, Instant start) {
        LeetCodeConfig cfg = leetCodeService.getConfig();
        String username = cfg != null ? cfg.getUsername() : null;
        boolean configured = cfg != null && cfg.isConfigured() && username != null && !username.isBlank();

        if (!configured) {
            log.info("LeetCode sync skipped: platform is not configured with an active user.");
            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_LEETCODE)
                    .username(username)
                    .trigger(trigger)
                    .status(SynchronizationStatus.NOT_CONFIGURED)
                    .startedAt(start)
                    .completedAt(Instant.now())
                    .durationMs(Duration.between(start, Instant.now()).toMillis())
                    .message("LeetCode is not configured with an active user account")
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();
            recordCompletion(res);
            return res;
        }

        try {
            LeetCodeStats stats = leetCodeService.refreshStats();
            Instant end = Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());

            boolean isLive = stats.getProvenance() == DataProvenance.LIVE;
            SynchronizationStatus status = isLive ? SynchronizationStatus.SUCCESS : classifyError(stats.getErrorMessage());
            String sanitizedError = sanitizeError(stats.getErrorMessage());

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_LEETCODE)
                    .username(stats.getUsername())
                    .trigger(trigger)
                    .status(status)
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message(isLive ? "Successfully synchronized LeetCode statistics" : "LeetCode synchronization failed: " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .dataFreshness(stats.getLastRetrieved())
                    .providerFetchSuccess(isLive)
                    .persistenceSuccess(isLive)
                    .build();

            recordCompletion(res);
            return res;
        } catch (com.projectx.backend.sync.exception.ProviderRateLimitException pre) {
            Instant end = clock != null ? Instant.now(clock) : Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());
            String sanitizedError = sanitizeError(pre.getMessage());

            if (runtimeStateService != null) {
                runtimeStateService.updatePlatformRetryState(PLATFORM_LEETCODE, s -> {
                    s.setCooldownExpiresAt(end.plus(pre.getRetryAfterDuration()));
                });
            }

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_LEETCODE)
                    .username(username)
                    .trigger(trigger)
                    .status(SynchronizationStatus.RATE_LIMITED)
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message("LeetCode rate limited (HTTP 429): " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();

            recordCompletion(res);
            return res;
        } catch (Exception e) {
            Instant end = Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());
            String sanitizedError = sanitizeError(e.getMessage());

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_LEETCODE)
                    .username(username)
                    .trigger(trigger)
                    .status(classifyError(e.getMessage()))
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message("LeetCode synchronization exception: " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();

            recordCompletion(res);
            return res;
        }
    }

    private SynchronizationResult executeGeeksForGeeksSync(SynchronizationTrigger trigger, boolean force, Instant start) {
        GeeksForGeeksConfig cfg = geeksForGeeksService.getConfig();
        String username = cfg != null ? cfg.getUsername() : null;
        boolean configured = cfg != null && cfg.isConfigured() && username != null && !username.isBlank();

        if (!configured) {
            log.info("GeeksforGeeks sync skipped: platform is not configured with an active user.");
            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_GEEKSFORGEEKS)
                    .username(username)
                    .trigger(trigger)
                    .status(SynchronizationStatus.NOT_CONFIGURED)
                    .startedAt(start)
                    .completedAt(Instant.now())
                    .durationMs(Duration.between(start, Instant.now()).toMillis())
                    .message("GeeksforGeeks is not configured with an active user account")
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();
            recordCompletion(res);
            return res;
        }

        try {
            GeeksForGeeksStats stats = geeksForGeeksService.refreshStats();
            Instant end = Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());

            boolean isLive = stats.getProvenance() == DataProvenance.LIVE;
            SynchronizationStatus status = isLive ? SynchronizationStatus.SUCCESS : classifyError(stats.getErrorMessage());
            String sanitizedError = sanitizeError(stats.getErrorMessage());

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_GEEKSFORGEEKS)
                    .username(stats.getUsername())
                    .trigger(trigger)
                    .status(status)
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message(isLive ? "Successfully synchronized GeeksforGeeks statistics" : "GeeksforGeeks synchronization failed: " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .dataFreshness(stats.getLastRetrieved())
                    .providerFetchSuccess(isLive)
                    .persistenceSuccess(isLive)
                    .build();

            recordCompletion(res);
            return res;
        } catch (com.projectx.backend.sync.exception.ProviderRateLimitException pre) {
            Instant end = clock != null ? Instant.now(clock) : Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());
            String sanitizedError = sanitizeError(pre.getMessage());

            if (runtimeStateService != null) {
                runtimeStateService.updatePlatformRetryState(PLATFORM_GEEKSFORGEEKS, s -> {
                    s.setCooldownExpiresAt(end.plus(pre.getRetryAfterDuration()));
                });
            }

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_GEEKSFORGEEKS)
                    .username(username)
                    .trigger(trigger)
                    .status(SynchronizationStatus.RATE_LIMITED)
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message("GeeksforGeeks rate limited (HTTP 429): " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();

            recordCompletion(res);
            return res;
        } catch (Exception e) {
            Instant end = Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());
            String sanitizedError = sanitizeError(e.getMessage());

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_GEEKSFORGEEKS)
                    .username(username)
                    .trigger(trigger)
                    .status(classifyError(e.getMessage()))
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message("GeeksforGeeks synchronization exception: " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();

            recordCompletion(res);
            return res;
        }
    }

    private SynchronizationResult executeCodeChefSync(SynchronizationTrigger trigger, boolean force, Instant start) {
        CodeChefConfig cfg = codeChefService.getConfig();
        String username = cfg != null ? cfg.getUsername() : null;
        boolean configured = cfg != null && cfg.isConfigured() && username != null && !username.isBlank();

        if (!configured) {
            log.info("CodeChef sync skipped: platform is not configured with an active user.");
            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_CODECHEF)
                    .username(username)
                    .trigger(trigger)
                    .status(SynchronizationStatus.NOT_CONFIGURED)
                    .startedAt(start)
                    .completedAt(Instant.now())
                    .durationMs(Duration.between(start, Instant.now()).toMillis())
                    .message("CodeChef is not configured with an active user account")
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();
            recordCompletion(res);
            return res;
        }

        try {
            CodeChefStats stats = codeChefService.refreshStats();
            Instant end = Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());

            boolean isLive = stats.getProvenance() == DataProvenance.LIVE;
            SynchronizationStatus status = isLive ? SynchronizationStatus.SUCCESS : classifyError(stats.getErrorMessage());
            String sanitizedError = sanitizeError(stats.getErrorMessage());

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_CODECHEF)
                    .username(stats.getUsername())
                    .trigger(trigger)
                    .status(status)
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message(isLive ? "Successfully synchronized CodeChef statistics" : "CodeChef synchronization failed: " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .dataFreshness(stats.getLastRetrieved())
                    .providerFetchSuccess(isLive)
                    .persistenceSuccess(isLive)
                    .build();

            recordCompletion(res);
            return res;
        } catch (com.projectx.backend.sync.exception.ProviderRateLimitException pre) {
            Instant end = clock != null ? Instant.now(clock) : Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());
            String sanitizedError = sanitizeError(pre.getMessage());

            if (runtimeStateService != null) {
                runtimeStateService.updatePlatformRetryState(PLATFORM_CODECHEF, s -> {
                    s.setCooldownExpiresAt(end.plus(pre.getRetryAfterDuration()));
                });
            }

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_CODECHEF)
                    .username(username)
                    .trigger(trigger)
                    .status(SynchronizationStatus.RATE_LIMITED)
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message("CodeChef rate limited (HTTP 429): " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();

            recordCompletion(res);
            return res;
        } catch (Exception e) {
            Instant end = Instant.now();
            long duration = Math.max(0, Duration.between(start, end).toMillis());
            String sanitizedError = sanitizeError(e.getMessage());

            SynchronizationResult res = SynchronizationResult.builder()
                    .platform(PLATFORM_CODECHEF)
                    .username(username)
                    .trigger(trigger)
                    .status(classifyError(e.getMessage()))
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(duration)
                    .message("CodeChef synchronization exception: " + sanitizedError)
                    .errorDetails(sanitizedError)
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();

            recordCompletion(res);
            return res;
        }
    }

    private SynchronizationResult executeRecoveryReplay(String platform) {
        Instant start = Instant.now();
        int recovered = 0;
        try {
            if (persistenceService != null) {
                recovered = persistenceService.retryPendingRecovery();
            }
            Instant end = Instant.now();
            return SynchronizationResult.builder()
                    .platform(platform)
                    .trigger(SynchronizationTrigger.RECOVERY)
                    .status(SynchronizationStatus.SUCCESS)
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(Duration.between(start, end).toMillis())
                    .message("Durable recovery replay completed. Replayed " + recovered + " pending observation(s).")
                    .providerFetchSuccess(false) // strictly database replay, no external HTTP network calls
                    .persistenceSuccess(true)
                    .build();
        } catch (Exception e) {
            Instant end = Instant.now();
            String sanitized = sanitizeError(e.getMessage());
            return SynchronizationResult.builder()
                    .platform(platform)
                    .trigger(SynchronizationTrigger.RECOVERY)
                    .status(SynchronizationStatus.FAILED)
                    .startedAt(start)
                    .completedAt(end)
                    .durationMs(Duration.between(start, end).toMillis())
                    .message("Durable recovery replay failed: " + sanitized)
                    .errorDetails(sanitized)
                    .providerFetchSuccess(false)
                    .persistenceSuccess(false)
                    .build();
        }
    }

    private void markRunningState(String platform, boolean running, Instant attemptedAt, SynchronizationTrigger trigger) {
        platformStatuses.compute(platform, (k, existing) -> {
            PlatformSyncStatusDto dto = existing != null ? existing : PlatformSyncStatusDto.builder().platform(platform).build();
            dto.setRunning(running);
            if (running) {
                if (attemptedAt != null) dto.setLastAttempted(attemptedAt);
                if (trigger != null) dto.setLastTrigger(trigger);
            }
            return dto;
        });
    }

    public void recordCompletion(SynchronizationResult res) {
        if (res == null || res.getPlatform() == null) return;
        String platform = res.getPlatform();

        platformStatuses.compute(platform, (k, existing) -> {
            PlatformSyncStatusDto dto = existing != null ? existing : PlatformSyncStatusDto.builder().platform(platform).build();
            dto.setPlatform(platform);
            dto.setRunning(false);
            dto.setLastStatus(res.getStatus());
            dto.setLastMessage(res.getMessage());
            dto.setLastError(res.getErrorDetails());
            dto.setLastDurationMs(res.getDurationMs());
            dto.setLastTrigger(res.getTrigger());
            if (res.getStatus() == SynchronizationStatus.SUCCESS) {
                dto.setLastSuccessful(res.getCompletedAt());
                if (res.getDataFreshness() != null) {
                    dto.setDataFreshness(res.getDataFreshness());
                }
            }
            return dto;
        });

        // Update persistent runtime state (consecutive failures, backoff delay, cooldowns)
        if (runtimeStateService != null) {
            Instant now = clock != null ? Instant.now(clock) : Instant.now();
            if (res.getStatus() == SynchronizationStatus.SUCCESS) {
                int maxRetries = settingsService != null ? settingsService.getSettings().getRetryPolicy().getMaxRetries() : 2;
                runtimeStateService.updatePlatformRetryState(platform, s -> s.resetSuccess(res.getCompletedAt(), maxRetries));
            } else if (res.getStatus() != SynchronizationStatus.ALREADY_RUNNING && res.getStatus() != SynchronizationStatus.NOT_CONFIGURED) {
                var policy = settingsService != null ? settingsService.getSettings().getRetryPolicy() : com.projectx.backend.sync.config.SynchronizationRetryPolicy.createDefault();
                var classification = failureClassifier.classify(
                        res.getErrorDetails(),
                        null,
                        res.getStatus() == SynchronizationStatus.RATE_LIMITED ? 429 : null,
                        null,
                        now,
                        java.time.Duration.ofMinutes(policy.getDefaultCooldownMinutes())
                );
                runtimeStateService.updatePlatformRetryState(platform, state -> {
                    retryCoordinator.evaluateFailure(
                            state,
                            policy,
                            classification.getCategory(),
                            classification.getCooldownDuration(),
                            now,
                            JitterStrategy.random()
                    );
                });
            }
        }

        // Notify registered completion listeners
        for (SyncCompletionListener listener : completionListeners) {
            try {
                listener.onSyncCompleted(res);
            } catch (Exception e) {
                log.warn("Error notifying SyncCompletionListener for platform {}: {}", platform, e.getMessage());
            }
        }
    }

    private void refreshPlatformMetadata(String platform) {
        platformStatuses.compute(platform, (k, existing) -> {
            PlatformSyncStatusDto dto = existing != null ? existing : PlatformSyncStatusDto.builder().platform(platform).build();
            ReentrantLock lock = platformLocks.get(platform);
            dto.setRunning(lock != null && lock.isLocked());

            switch (platform) {
                case PLATFORM_LEETCODE -> {
                    LeetCodeConfig cfg = leetCodeService.getConfig();
                    dto.setConfigured(cfg != null && cfg.isConfigured());
                    dto.setUsername(cfg != null ? cfg.getUsername() : null);
                    if (dto.getDataFreshness() == null && cfg != null && cfg.getLastUpdated() != null) {
                        dto.setDataFreshness(cfg.getLastUpdated());
                    }
                }
                case PLATFORM_GEEKSFORGEEKS -> {
                    GeeksForGeeksConfig cfg = geeksForGeeksService.getConfig();
                    dto.setConfigured(cfg != null && cfg.isConfigured());
                    dto.setUsername(cfg != null ? cfg.getUsername() : null);
                    if (dto.getDataFreshness() == null && cfg != null && cfg.getLastUpdated() != null) {
                        dto.setDataFreshness(cfg.getLastUpdated());
                    }
                }
                case PLATFORM_CODECHEF -> {
                    CodeChefConfig cfg = codeChefService.getConfig();
                    dto.setConfigured(cfg != null && cfg.isConfigured());
                    dto.setUsername(cfg != null ? cfg.getUsername() : null);
                    if (dto.getDataFreshness() == null && cfg != null && cfg.getLastUpdated() != null) {
                        dto.setDataFreshness(cfg.getLastUpdated());
                    }
                }
            }
            return dto;
        });
    }

    private SynchronizationStatus classifyError(String errorMessage) {
        if (errorMessage == null || errorMessage.trim().isEmpty()) {
            return SynchronizationStatus.FAILED;
        }
        var cat = failureClassifier.classify(errorMessage, null, null, null, null, null).getCategory();
        switch (cat) {
            case RATE_LIMITED -> {
                return SynchronizationStatus.RATE_LIMITED;
            }
            case CONNECTION_TIMEOUT, READ_TIMEOUT -> {
                return SynchronizationStatus.TIMEOUT;
            }
            case TEMPORARY_NETWORK_FAILURE -> {
                return SynchronizationStatus.UNAVAILABLE;
            }
            case UNCONFIGURED_ACCOUNT -> {
                return SynchronizationStatus.NOT_CONFIGURED;
            }
            case ALREADY_RUNNING -> {
                return SynchronizationStatus.ALREADY_RUNNING;
            }
            default -> {
                return SynchronizationStatus.FAILED;
            }
        }
    }

    private String sanitizeError(String err) {
        if (err == null || err.trim().isEmpty()) {
            return null;
        }
        String clean = err.trim();
        clean = clean.replaceAll("(?i)(password|token|secret|key|cookie)=[^&\\s]+", "$1=***");
        return clean.length() > 500 ? clean.substring(0, 500) + "... [truncated]" : clean;
    }
}
