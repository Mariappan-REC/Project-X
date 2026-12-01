package com.projectx.backend.sync.service;

import com.projectx.backend.dto.CodeChefConfig;
import com.projectx.backend.dto.GeeksForGeeksConfig;
import com.projectx.backend.dto.LeetCodeConfig;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.config.DailySnapshotPolicy;
import com.projectx.backend.sync.config.PlatformScheduleSettings;
import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.dto.PlatformScheduleState;
import com.projectx.backend.sync.dto.SynchronizationResult;
import com.projectx.backend.sync.model.PlatformScheduleLifecycleState;
import com.projectx.backend.sync.model.SynchronizationStatus;
import com.projectx.backend.sync.model.SynchronizationTrigger;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Core engine managing automatic synchronization scheduling, eligibility evaluation,
 * bounded concurrent execution, and lifecycle state tracking.
 */
@Slf4j
@Service
public class SynchronizationScheduleService implements SyncCompletionListener, SynchronizationSettingsService.SettingsChangeListener, DisposableBean {

    private final SynchronizationSettingsService settingsService;
    private final SynchronizationCoordinator coordinator;
    private final LeetCodeService leetCodeService;
    private final GeeksForGeeksService geeksForGeeksService;
    private final CodeChefService codeChefService;
    private final Clock clock;

    private SynchronizationRuntimeStateService runtimeStateService;
    private SynchronizationRetryCoordinator retryCoordinator = new SynchronizationRetryCoordinator();
    private SynchronizationFailureClassifier failureClassifier = new SynchronizationFailureClassifier();
    private DailySnapshotCollectionService dailySnapshotCollectionService;

    private final ThreadPoolExecutor executor;
    private final ConcurrentHashMap<String, PlatformScheduleState> states = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> activeOrQueuedPlatforms = new ConcurrentHashMap<>();

    @Autowired
    public SynchronizationScheduleService(
            SynchronizationSettingsService settingsService,
            @org.springframework.context.annotation.Lazy SynchronizationCoordinator coordinator,
            LeetCodeService leetCodeService,
            GeeksForGeeksService geeksForGeeksService,
            CodeChefService codeChefService,
            Clock clock) {
        this.settingsService = settingsService;
        this.coordinator = coordinator;
        this.leetCodeService = leetCodeService;
        this.geeksForGeeksService = geeksForGeeksService;
        this.codeChefService = codeChefService;
        this.clock = clock;

        // Bounded executor: max 2 concurrent platform syncs, bounded queue capacity of 4
        AtomicInteger threadSeq = new AtomicInteger(1);
        this.executor = new ThreadPoolExecutor(
                2,
                2,
                60L,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(4),
                r -> {
                    Thread t = new Thread(r, "projectx-sync-worker-" + threadSeq.getAndIncrement());
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    @Autowired(required = false)
    public void setRuntimeStateService(SynchronizationRuntimeStateService runtimeStateService) {
        this.runtimeStateService = runtimeStateService;
    }

    @Autowired(required = false)
    public void setRetryCoordinator(SynchronizationRetryCoordinator retryCoordinator) {
        if (retryCoordinator != null) this.retryCoordinator = retryCoordinator;
    }

    @Autowired(required = false)
    public void setFailureClassifier(SynchronizationFailureClassifier failureClassifier) {
        if (failureClassifier != null) this.failureClassifier = failureClassifier;
    }

    @Autowired(required = false)
    public void setDailySnapshotCollectionService(DailySnapshotCollectionService dailySnapshotCollectionService) {
        this.dailySnapshotCollectionService = dailySnapshotCollectionService;
    }

    @PostConstruct
    public void init() {
        coordinator.addCompletionListener(this);
        settingsService.addChangeListener(this);
        initStates();
        log.info("Initialized SynchronizationScheduleService with bounded executor (core=2, max=2, queue=4).");
    }

    private void initStates() {
        for (String platform : SynchronizationSettingsService.SUPPORTED_PLATFORMS) {
            getOrCreateState(platform);
            refreshState(platform);
        }
    }

    /**
     * Periodic check called by AutomaticSynchronizationScheduler.
     * Evaluates global switch, platform enablement, configuration, and completion-based intervals.
     */
    public void checkAndTriggerDuePlatforms() {
        SynchronizationSettings settings = settingsService.getSettings();
        if (!settings.isGlobalEnabled()) {
            for (String platform : SynchronizationSettingsService.SUPPORTED_PLATFORMS) {
                PlatformScheduleState state = getOrCreateState(platform);
                if (!coordinator.isPlatformRunning(platform) && !activeOrQueuedPlatforms.containsKey(platform)) {
                    state.setState(PlatformScheduleLifecycleState.DISABLED);
                    state.setNextScheduledSync(null);
                }
            }
            return;
        }

        Instant now = Instant.now(clock);

        for (String platform : SynchronizationSettingsService.SUPPORTED_PLATFORMS) {
            PlatformScheduleSettings pSettings = settings.getPlatforms().get(platform);
            boolean platformEnabled = pSettings != null && pSettings.isEnabled();

            if (!platformEnabled) {
                PlatformScheduleState state = getOrCreateState(platform);
                state.setState(PlatformScheduleLifecycleState.DISABLED);
                state.setNextScheduledSync(null);
                continue;
            }

            if (!isPlatformConfigured(platform)) {
                PlatformScheduleState state = getOrCreateState(platform);
                state.setState(PlatformScheduleLifecycleState.NOT_CONFIGURED);
                state.setNextScheduledSync(null);
                continue;
            }

            if (coordinator.isPlatformRunning(platform) || activeOrQueuedPlatforms.containsKey(platform)) {
                // Platform is actively running or already queued in worker pool
                continue;
            }

            PlatformScheduleState state = getOrCreateState(platform);
            com.projectx.backend.sync.model.PlatformRetryState retryState = runtimeStateService != null
                    ? runtimeStateService.getPlatformRetryState(platform)
                    : null;

            // 1. Check provider cooldown
            if (retryState != null && retryState.isInCooldown(now)) {
                state.setState(PlatformScheduleLifecycleState.COOLDOWN);
                state.setCooldownExpiresAt(retryState.getCooldownExpiresAt());
                state.setNextScheduledSync(retryState.getCooldownExpiresAt());
                continue;
            }

            // 2. Check permanent / non-retryable failure (Client errors, account not found, parse errors)
            if (retryState != null && retryState.getLastFailureCategory() != null && !retryState.getLastFailureCategory().isRetryable()) {
                state.setState(PlatformScheduleLifecycleState.IDLE);
                state.setNextScheduledSync(null);
                continue;
            }

            // 3. Check pending retry
            if (retryState != null && retryState.getConsecutiveFailures() > 0
                    && retryState.getCurrentRetryAttempt() <= settings.getRetryPolicy().getMaxRetries()
                    && retryState.getNextRetryPermittedAt() != null) {
                state.setNextRetryPermittedAt(retryState.getNextRetryPermittedAt());
                if (now.isBefore(retryState.getNextRetryPermittedAt())) {
                    state.setState(PlatformScheduleLifecycleState.RETRY_WAITING);
                    state.setNextScheduledSync(retryState.getNextRetryPermittedAt());
                    continue;
                } else {
                    // Retry delay has elapsed! Dispatched as SCHEDULED sync
                    state.setNextScheduledSync(retryState.getNextRetryPermittedAt());
                    enqueuePlatformSync(platform, SynchronizationTrigger.SCHEDULED);
                    continue;
                }
            }

            // 4. Normal schedule interval or daily snapshot collection
            int interval = pSettings.getIntervalMinutes();
            Instant nextDue = calculateNextScheduledTime(platform, state, interval);
            state.setNextScheduledSync(nextDue);

            boolean isDue = nextDue == null || !now.isBefore(nextDue);
            boolean dailyDue = dailySnapshotCollectionService != null
                    && dailySnapshotCollectionService.isDailySnapshotDue(platform, settings, now);

            if (isDue || dailyDue) {
                log.info("Scheduling synchronization for {} (regularDue: {}, dailySnapshotDue: {})", platform, isDue, dailyDue);
                enqueuePlatformSync(platform, SynchronizationTrigger.SCHEDULED);
            } else {
                state.setState(PlatformScheduleLifecycleState.IDLE);
            }
        }
    }

    public void enqueuePlatformSync(String platform) {
        enqueuePlatformSync(platform, SynchronizationTrigger.SCHEDULED);
    }

    public void enqueuePlatformSync(String platform, SynchronizationTrigger trigger) {
        if (activeOrQueuedPlatforms.putIfAbsent(platform, true) != null) {
            // Already queued or running
            return;
        }

        PlatformScheduleState state = getOrCreateState(platform);
        state.setState(PlatformScheduleLifecycleState.QUEUED);

        try {
            executor.submit(() -> runScheduledTask(platform, trigger));
            log.info("Dispatched {} sync job to executor queue for platform {}", trigger, platform);
        } catch (RejectedExecutionException ree) {
            log.warn("Task rejected for platform {} (executor queue capacity reached). Reverting to IDLE.", platform);
            activeOrQueuedPlatforms.remove(platform);
            state.setState(PlatformScheduleLifecycleState.IDLE);
        }
    }

    private void runScheduledTask(String platform, SynchronizationTrigger trigger) {
        // Immediate eligibility re-check before execution
        SynchronizationSettings settings = settingsService.getSettings();
        PlatformScheduleSettings pSettings = settings.getPlatforms().get(platform);

        boolean eligible = settings.isGlobalEnabled()
                && pSettings != null && pSettings.isEnabled()
                && isPlatformConfigured(platform);

        if (!eligible) {
            log.info("Platform {} became ineligible while queued in executor. Aborting scheduled sync.", platform);
            activeOrQueuedPlatforms.remove(platform);
            refreshState(platform);
            return;
        }

        PlatformScheduleState state = getOrCreateState(platform);
        state.setState(PlatformScheduleLifecycleState.RUNNING);
        state.setLastScheduledAttempt(Instant.now(clock));

        try {
            coordinator.syncPlatform(platform, trigger != null ? trigger : SynchronizationTrigger.SCHEDULED, false);
        } catch (Exception e) {
            log.error("Unhandled error during {} sync execution for platform {}: {}", trigger, platform, e.getMessage(), e);
        } finally {
            activeOrQueuedPlatforms.remove(platform);
            refreshState(platform);
        }
    }

    @Override
    public void onSyncCompleted(SynchronizationResult result) {
        if (result == null || result.getPlatform() == null) return;
        String platform = result.getPlatform().trim().toUpperCase();

        PlatformScheduleState state = getOrCreateState(platform);
        state.setLastCompletedAttempt(result.getCompletedAt());
        state.setLastOutcome(result.getStatus());
        state.setLastError(result.getErrorDetails());
        state.setLastDurationMs(result.getDurationMs());
        state.setLastTrigger(result.getTrigger());

        if (result.getStatus() == SynchronizationStatus.SUCCESS) {
            state.setLastSuccessfulSync(result.getCompletedAt());
        }

        SynchronizationSettings settings = settingsService.getSettings();
        PlatformScheduleSettings pSettings = settings.getPlatforms().get(platform);
        com.projectx.backend.sync.model.PlatformRetryState rs = runtimeStateService != null
                ? runtimeStateService.getPlatformRetryState(platform)
                : null;

        if (rs != null) {
            state.setConsecutiveFailures(rs.getConsecutiveFailures());
            state.setCurrentRetryAttempt(rs.getCurrentRetryAttempt());
            state.setRemainingRetryBudget(rs.getRemainingBudget());
            state.setNextRetryPermittedAt(rs.getNextRetryPermittedAt());
            state.setCooldownExpiresAt(rs.getCooldownExpiresAt());
            state.setLastFailureCategory(rs.getLastFailureCategory());
        }

        if (settings.isGlobalEnabled() && pSettings != null && pSettings.isEnabled() && isPlatformConfigured(platform)) {
            if (rs != null && rs.isInCooldown(result.getCompletedAt())) {
                state.setNextScheduledSync(rs.getCooldownExpiresAt());
            } else if (rs != null && rs.getConsecutiveFailures() > 0 && rs.getNextRetryPermittedAt() != null) {
                state.setNextScheduledSync(rs.getNextRetryPermittedAt());
            } else {
                Instant nextDue = result.getCompletedAt().plus(Duration.ofMinutes(pSettings.getIntervalMinutes()));
                state.setNextScheduledSync(nextDue);
            }
        } else {
            state.setNextScheduledSync(null);
        }

        refreshState(platform);
    }

    @Override
    public void onSettingsChanged(SynchronizationSettings newSettings) {
        for (String platform : SynchronizationSettingsService.SUPPORTED_PLATFORMS) {
            refreshState(platform);
        }
    }

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void onApplicationReady() {
        triggerStartupSyncIfEligible();
    }

    public void triggerStartupSyncIfEligible() {
        SynchronizationSettings settings = settingsService.getSettings();
        if (!settings.isGlobalEnabled() || !settings.isStartupSyncEnabled()) {
            log.info("Startup synchronization skipped (globalEnabled: {}, startupSyncEnabled: {})",
                    settings.isGlobalEnabled(), settings.isStartupSyncEnabled());
            return;
        }

        Instant now = Instant.now(clock);
        for (String platform : SynchronizationSettingsService.SUPPORTED_PLATFORMS) {
            PlatformScheduleSettings pSettings = settings.getPlatforms().get(platform);
            if (pSettings == null || !pSettings.isEnabled() || !isPlatformConfigured(platform)) {
                continue;
            }

            if (runtimeStateService != null) {
                com.projectx.backend.sync.model.PlatformRetryState retryState = runtimeStateService.getPlatformRetryState(platform);
                if (retryState != null && retryState.isInCooldown(now)) {
                    log.info("Startup sync for {} skipped: platform in provider cooldown until {}", platform, retryState.getCooldownExpiresAt());
                    continue;
                }
                if (retryState != null && retryState.getNextRetryPermittedAt() != null && now.isBefore(retryState.getNextRetryPermittedAt())) {
                    log.info("Startup sync for {} skipped: pending retry waiting until {}", platform, retryState.getNextRetryPermittedAt());
                    continue;
                }
            }

            // Skip recently synchronized profiles (within configured interval)
            PlatformScheduleState state = getOrCreateState(platform);
            Instant lastCompleted = state.getLastCompletedAttempt();
            if (lastCompleted != null && Duration.between(lastCompleted, now).toMinutes() < pSettings.getIntervalMinutes()) {
                log.info("Startup sync for {} skipped: profile synchronized recently at {} (within {}m interval)",
                        platform, lastCompleted, pSettings.getIntervalMinutes());
                continue;
            }

            log.info("Dispatching catch-up startup synchronization for platform {}", platform);
            enqueuePlatformSync(platform, SynchronizationTrigger.STARTUP);
        }
    }

    public void refreshState(String platform) {
        PlatformScheduleState state = getOrCreateState(platform);
        SynchronizationSettings settings = settingsService.getSettings();
        PlatformScheduleSettings pSettings = settings.getPlatforms().get(platform);

        // Account switch detection
        String currentUsername = getPlatformUsername(platform);
        if (runtimeStateService != null) {
            com.projectx.backend.sync.model.PlatformRetryState rs = runtimeStateService.getPlatformRetryState(platform);
            if (rs != null && currentUsername != null && rs.getUsername() != null && !currentUsername.equalsIgnoreCase(rs.getUsername())) {
                log.info("Account switch detected for {} (was '{}', now '{}'). Inactivating pending retry state.", platform, rs.getUsername(), currentUsername);
                rs.invalidateOnAccountSwitch(currentUsername, settings.getRetryPolicy().getMaxRetries());
                runtimeStateService.saveStateAtomically();
            } else if (rs != null && rs.getUsername() == null && currentUsername != null) {
                rs.setUsername(currentUsername);
            }

            if (rs != null) {
                state.setConsecutiveFailures(rs.getConsecutiveFailures());
                state.setCurrentRetryAttempt(rs.getCurrentRetryAttempt());
                state.setRemainingRetryBudget(rs.getRemainingBudget());
                state.setNextRetryPermittedAt(rs.getNextRetryPermittedAt());
                state.setCooldownExpiresAt(rs.getCooldownExpiresAt());
                state.setLastFailureCategory(rs.getLastFailureCategory());
            }
        }

        if (activeOrQueuedPlatforms.containsKey(platform)) {
            state.setState(coordinator.isPlatformRunning(platform)
                    ? PlatformScheduleLifecycleState.RUNNING
                    : PlatformScheduleLifecycleState.QUEUED);
            return;
        }

        if (coordinator.isPlatformRunning(platform)) {
            state.setState(PlatformScheduleLifecycleState.RUNNING);
            return;
        }

        if (!settings.isGlobalEnabled() || pSettings == null || !pSettings.isEnabled()) {
            state.setState(PlatformScheduleLifecycleState.DISABLED);
            state.setNextScheduledSync(null);
            return;
        }

        if (!isPlatformConfigured(platform)) {
            state.setState(PlatformScheduleLifecycleState.NOT_CONFIGURED);
            state.setNextScheduledSync(null);
            return;
        }

        Instant now = Instant.now(clock);
        com.projectx.backend.sync.model.PlatformRetryState rs = runtimeStateService != null
                ? runtimeStateService.getPlatformRetryState(platform)
                : null;

        if (rs != null && rs.isInCooldown(now)) {
            state.setState(PlatformScheduleLifecycleState.COOLDOWN);
            state.setNextScheduledSync(rs.getCooldownExpiresAt());
            return;
        }

        if (rs != null && rs.getLastFailureCategory() != null && !rs.getLastFailureCategory().isRetryable()) {
            state.setState(PlatformScheduleLifecycleState.IDLE);
            state.setNextScheduledSync(null);
            return;
        }

        if (rs != null && rs.getConsecutiveFailures() > 0 && rs.getNextRetryPermittedAt() != null && now.isBefore(rs.getNextRetryPermittedAt())) {
            state.setState(PlatformScheduleLifecycleState.RETRY_WAITING);
            state.setNextScheduledSync(rs.getNextRetryPermittedAt());
            return;
        }

        state.setState(PlatformScheduleLifecycleState.IDLE);
        int interval = pSettings.getIntervalMinutes();
        state.setNextScheduledSync(calculateNextScheduledTime(platform, state, interval));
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

    private Instant calculateNextScheduledTime(String platform, PlatformScheduleState state, int intervalMinutes) {
        Instant regularDue;
        if (state.getLastCompletedAttempt() != null) {
            regularDue = state.getLastCompletedAttempt().plus(Duration.ofMinutes(intervalMinutes));
        } else if (state.getLastSuccessfulSync() != null) {
            regularDue = state.getLastSuccessfulSync().plus(Duration.ofMinutes(intervalMinutes));
        } else {
            Instant freshness = getPlatformDataFreshness(platform);
            if (freshness != null) {
                regularDue = freshness.plus(Duration.ofMinutes(intervalMinutes));
            } else {
                regularDue = Instant.now(clock); // Due immediately if never synced
            }
        }

        // If daily snapshot collection is enabled and today's snapshot is not yet captured,
        // preferred collection time may take precedence if it occurs before the regular due time.
        SynchronizationSettings settings = settingsService.getSettings();
        if (settings != null && settings.isGlobalEnabled()) {
            DailySnapshotPolicy policy = settings.getDailySnapshotPolicy();
            if (policy != null && policy.isEnabled() && dailySnapshotCollectionService != null
                    && !dailySnapshotCollectionService.isSnapshotCapturedToday(platform)) {
                ZoneId zone = policy.resolveZoneId();
                LocalDate today = LocalDate.now(clock.withZone(zone));
                Instant preferredInstant = today.atTime(policy.parsePreferredTime()).atZone(zone).toInstant();
                Instant now = Instant.now(clock);
                if (!now.isAfter(preferredInstant) && preferredInstant.isBefore(regularDue)) {
                    return preferredInstant;
                }
            }
        }

        return regularDue;
    }

    private Instant getPlatformDataFreshness(String platform) {
        try {
            switch (platform) {
                case "LEETCODE" -> {
                    LeetCodeConfig cfg = leetCodeService.getConfig();
                    if (cfg != null && cfg.getLastUpdated() != null) {
                        return Instant.parse(cfg.getLastUpdated());
                    }
                }
                case "GEEKSFORGEEKS" -> {
                    GeeksForGeeksConfig cfg = geeksForGeeksService.getConfig();
                    if (cfg != null && cfg.getLastUpdated() != null) {
                        return Instant.parse(cfg.getLastUpdated());
                    }
                }
                case "CODECHEF" -> {
                    CodeChefConfig cfg = codeChefService.getConfig();
                    if (cfg != null && cfg.getLastUpdated() != null) {
                        return Instant.parse(cfg.getLastUpdated());
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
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

    public PlatformScheduleState getOrCreateState(String platform) {
        return states.computeIfAbsent(platform.trim().toUpperCase(), p -> PlatformScheduleState.builder()
                .platform(p)
                .state(PlatformScheduleLifecycleState.IDLE)
                .build());
    }

    public PlatformScheduleState getPlatformScheduleState(String platform) {
        return getOrCreateState(platform);
    }

    public Map<String, PlatformScheduleState> getAllStates() {
        for (String platform : SynchronizationSettingsService.SUPPORTED_PLATFORMS) {
            refreshState(platform);
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(states));
    }

    public boolean isPlatformQueued(String platform) {
        PlatformScheduleState state = states.get(platform.trim().toUpperCase());
        return state != null && state.getState() == PlatformScheduleLifecycleState.QUEUED;
    }

    @Override
    public void destroy() {
        log.info("Shutting down SynchronizationScheduleService executor...");
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
