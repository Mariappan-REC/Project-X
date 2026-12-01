package com.projectx.backend.sync.service;

import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.sync.config.PlatformScheduleSettings;
import com.projectx.backend.sync.config.PlatformScheduleSettingsUpdate;
import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.config.SynchronizationSettingsUpdateRequest;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Service managing global and per-platform synchronization scheduling configuration.
 * Persists settings atomically to local JSON storage and safely recovers from missing or corrupt files.
 */
@Slf4j
@Service
public class SynchronizationSettingsService {

    public static final int MIN_INTERVAL_MINUTES = 30;
    public static final int MAX_INTERVAL_MINUTES = 1440;
    public static final Set<String> SUPPORTED_PLATFORMS = Set.of("LEETCODE", "GEEKSFORGEEKS", "CODECHEF");

    private final Path settingsPath;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final ReentrantLock fileLock = new ReentrantLock();
    private final List<SettingsChangeListener> changeListeners = new CopyOnWriteArrayList<>();

    private volatile SynchronizationSettings cachedSettings;

    @Autowired
    public SynchronizationSettingsService(
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${projectx.sync.settings-path:data/sync-settings.json}") String settingsPathStr) {
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.settingsPath = Paths.get(settingsPathStr);
    }

    public SynchronizationSettingsService(ObjectMapper objectMapper, Clock clock, Path settingsPath) {
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.settingsPath = settingsPath;
    }

    public interface SettingsChangeListener {
        void onSettingsChanged(SynchronizationSettings newSettings);
    }

    public void addChangeListener(SettingsChangeListener listener) {
        if (listener != null) {
            changeListeners.add(listener);
        }
    }

    @PostConstruct
    public void init() {
        loadSettings();
    }

    public SynchronizationSettings getSettings() {
        if (cachedSettings == null) {
            loadSettings();
        }
        return cachedSettings;
    }

    public SynchronizationSettings updateSettings(SynchronizationSettingsUpdateRequest request) {
        if (request == null) {
            throw new ValidationException("Synchronization settings update payload must not be null");
        }

        validateUpdateRequest(request);

        fileLock.lock();
        try {
            SynchronizationSettings current = getSettings();
            Instant now = Instant.now(clock);

            boolean newGlobalEnabled = request.getGlobalEnabled() != null
                    ? request.getGlobalEnabled()
                    : current.isGlobalEnabled();

            boolean newStartupSyncEnabled = request.getStartupSyncEnabled() != null
                    ? request.getStartupSyncEnabled()
                    : current.isStartupSyncEnabled();

            com.projectx.backend.sync.config.SynchronizationRetryPolicy newRetryPolicy = request.getRetryPolicy() != null
                    ? request.getRetryPolicy()
                    : current.getRetryPolicy();

            com.projectx.backend.sync.config.DailySnapshotPolicy newDailySnapshotPolicy = request.getDailySnapshotPolicy() != null
                    ? request.getDailySnapshotPolicy()
                    : current.getDailySnapshotPolicy();

            Map<String, PlatformScheduleSettings> platformMap = current.getPlatforms();
            if (request.getPlatforms() != null) {
                for (Map.Entry<String, PlatformScheduleSettingsUpdate> entry : request.getPlatforms().entrySet()) {
                    String platformKey = entry.getKey().trim().toUpperCase();
                    PlatformScheduleSettingsUpdate update = entry.getValue();
                    if (update == null) continue;

                    PlatformScheduleSettings existing = platformMap.get(platformKey);
                    if (existing == null) {
                        existing = PlatformScheduleSettings.builder()
                                .platform(platformKey)
                                .enabled(true)
                                .intervalMinutes(60)
                                .build();
                        platformMap.put(platformKey, existing);
                    }

                    if (update.getEnabled() != null) {
                        existing.setEnabled(update.getEnabled());
                    }
                    if (update.getIntervalMinutes() != null) {
                        existing.setIntervalMinutes(update.getIntervalMinutes());
                    }
                    existing.setLastUpdated(now);
                }
            }

            SynchronizationSettings updated = SynchronizationSettings.builder()
                    .globalEnabled(newGlobalEnabled)
                    .startupSyncEnabled(newStartupSyncEnabled)
                    .retryPolicy(newRetryPolicy)
                    .dailySnapshotPolicy(newDailySnapshotPolicy)
                    .lastUpdated(now)
                    .diagnosticMessage(null) // Cleared upon valid update
                    .platforms(platformMap)
                    .build();

            saveSettingsAtomically(updated);
            this.cachedSettings = updated;

            notifyListeners(updated);
            log.info("Updated synchronization settings. GlobalEnabled: {}, Platforms: {}", newGlobalEnabled, platformMap.keySet());
            return updated;
        } finally {
            fileLock.unlock();
        }
    }

    private void validateUpdateRequest(SynchronizationSettingsUpdateRequest request) {
        if (request.getRetryPolicy() != null) {
            request.getRetryPolicy().validate();
        }
        if (request.getDailySnapshotPolicy() != null) {
            request.getDailySnapshotPolicy().validate();
        }
        if (request.getDailySnapshotPolicy() != null) {
            request.getDailySnapshotPolicy().validate();
        }
        if (request.getPlatforms() != null) {
            for (Map.Entry<String, PlatformScheduleSettingsUpdate> entry : request.getPlatforms().entrySet()) {
                String platform = entry.getKey() != null ? entry.getKey().trim().toUpperCase() : "";
                if (!SUPPORTED_PLATFORMS.contains(platform)) {
                    throw new ValidationException("Unsupported platform: '" + entry.getKey() + "'. Supported platforms are: " + SUPPORTED_PLATFORMS);
                }

                PlatformScheduleSettingsUpdate update = entry.getValue();
                if (update != null && update.getIntervalMinutes() != null) {
                    int interval = update.getIntervalMinutes();
                    if (interval < MIN_INTERVAL_MINUTES || interval > MAX_INTERVAL_MINUTES) {
                        throw new ValidationException("Interval for " + platform + " must be between " +
                                MIN_INTERVAL_MINUTES + " and " + MAX_INTERVAL_MINUTES + " minutes. Provided: " + interval);
                    }
                }
            }
        }
    }

    private void loadSettings() {
        fileLock.lock();
        try {
            if (Files.exists(settingsPath)) {
                try {
                    SynchronizationSettings loaded = objectMapper.readValue(settingsPath.toFile(), SynchronizationSettings.class);
                    if (loaded != null && loaded.getPlatforms() != null && !loaded.getPlatforms().isEmpty()) {
                        // Ensure all supported platforms exist in the loaded configuration
                        for (String platform : SUPPORTED_PLATFORMS) {
                            if (!loaded.getPlatforms().containsKey(platform)) {
                                int defaultInterval = "LEETCODE".equals(platform) ? 60 : 120;
                                loaded.getPlatforms().put(platform, PlatformScheduleSettings.builder()
                                        .platform(platform)
                                        .enabled(true)
                                        .intervalMinutes(defaultInterval)
                                        .lastUpdated(Instant.now(clock))
                                        .build());
                            }
                        }
                        if (loaded.getRetryPolicy() == null) {
                            loaded.setRetryPolicy(com.projectx.backend.sync.config.SynchronizationRetryPolicy.createDefault());
                        }
                        if (loaded.getDailySnapshotPolicy() == null) {
                            loaded.setDailySnapshotPolicy(com.projectx.backend.sync.config.DailySnapshotPolicy.createDefault());
                        }
                        if (loaded.getDailySnapshotPolicy() == null) {
                            loaded.setDailySnapshotPolicy(com.projectx.backend.sync.config.DailySnapshotPolicy.createDefault());
                        }
                        this.cachedSettings = loaded;
                        log.info("Loaded synchronization settings from {}. Global enabled: {}", settingsPath, loaded.isGlobalEnabled());
                        return;
                    }
                } catch (Exception e) {
                    log.warn("Failed to parse synchronization settings from {}: {}. Falling back to safe defaults with scheduling disabled.",
                            settingsPath, e.getMessage());
                    Instant now = Instant.now(clock);
                    SynchronizationSettings fallback = SynchronizationSettings.createDefault(now);
                    fallback.setDiagnosticMessage("Synchronization settings file was corrupt or unreadable (" + e.getMessage() +
                            "). Reverted to safe defaults with scheduling disabled.");
                    this.cachedSettings = fallback;
                    return;
                }
            }

            // File does not exist yet: create and persist defaults
            Instant now = Instant.now(clock);
            SynchronizationSettings defaults = SynchronizationSettings.createDefault(now);
            saveSettingsAtomically(defaults);
            this.cachedSettings = defaults;
            log.info("Initialized default synchronization settings at {}", settingsPath);
        } finally {
            fileLock.unlock();
        }
    }

    private void saveSettingsAtomically(SynchronizationSettings settings) {
        Path tempFile = settingsPath.resolveSibling(settingsPath.getFileName().toString() + "." + System.currentTimeMillis() + ".tmp");
        try {
            if (settingsPath.getParent() != null) {
                Files.createDirectories(settingsPath.getParent());
            }

            objectMapper.writerWithDefaultPrettyPrinter().writeValue(tempFile.toFile(), settings);

            try {
                Files.move(tempFile, settingsPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                // Fallback for filesystems that do not support ATOMIC_MOVE across partitions
                Files.move(tempFile, settingsPath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            try {
                Files.deleteIfExists(tempFile);
            } catch (Exception ignored) {}
            log.error("Failed to persist synchronization settings to {}: {}", settingsPath, e.getMessage(), e);
            throw new RuntimeException("Could not persist synchronization settings: " + e.getMessage(), e);
        }
    }

    private void notifyListeners(SynchronizationSettings settings) {
        for (SettingsChangeListener listener : changeListeners) {
            try {
                listener.onSettingsChanged(settings);
            } catch (Exception e) {
                log.warn("Error notifying SettingsChangeListener: {}", e.getMessage());
            }
        }
    }
}
