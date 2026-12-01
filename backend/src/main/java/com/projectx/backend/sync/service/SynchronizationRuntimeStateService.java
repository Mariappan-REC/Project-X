package com.projectx.backend.sync.service;

import com.projectx.backend.sync.model.PlatformRetryState;
import com.projectx.backend.sync.model.SynchronizationRuntimeState;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Persists and recovers platform retry state, provider cooldowns, and failure counts across restarts.
 * Uses atomic filesystem writes to guarantee durability without adding unnecessary database tables.
 */
@Slf4j
@Service
public class SynchronizationRuntimeStateService {

    public static final String[] SUPPORTED_PLATFORMS = {"LEETCODE", "GEEKSFORGEEKS", "CODECHEF"};

    private final Path statePath;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final ReentrantLock fileLock = new ReentrantLock();

    private final ConcurrentHashMap<String, PlatformRetryState> platformStates = new ConcurrentHashMap<>();

    @Autowired
    public SynchronizationRuntimeStateService(
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${projectx.sync.runtime-state-path:data/sync-runtime-state.json}") String statePathStr) {
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.statePath = Paths.get(statePathStr);
    }

    public SynchronizationRuntimeStateService(ObjectMapper objectMapper, Clock clock, Path statePath) {
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.statePath = statePath;
    }

    @PostConstruct
    public void init() {
        loadState();
    }

    public PlatformRetryState getPlatformRetryState(String platform) {
        if (platform == null) return null;
        String key = platform.trim().toUpperCase();
        return platformStates.computeIfAbsent(key, k -> PlatformRetryState.builder()
                .platform(k)
                .consecutiveFailures(0)
                .currentRetryAttempt(0)
                .remainingBudget(2)
                .build());
    }

    public void updatePlatformRetryState(String platform, java.util.function.Consumer<PlatformRetryState> updater) {
        if (platform == null) return;
        String key = platform.trim().toUpperCase();
        platformStates.compute(key, (k, existing) -> {
            PlatformRetryState state = existing != null ? existing : PlatformRetryState.builder().platform(k).build();
            updater.accept(state);
            return state;
        });
        saveStateAtomically();
    }

    public void saveStateAtomically() {
        fileLock.lock();
        try {
            Instant now = Instant.now(clock);
            SynchronizationRuntimeState snapshot = SynchronizationRuntimeState.builder()
                    .lastUpdated(now)
                    .build();

            for (String platform : SUPPORTED_PLATFORMS) {
                snapshot.getPlatforms().put(platform, getPlatformRetryState(platform));
            }

            Path tempFile = Path.of(statePath.toString() + "." + System.currentTimeMillis() + ".tmp");
            try {
                if (statePath.getParent() != null) {
                    Files.createDirectories(statePath.getParent());
                }
                objectMapper.writerWithDefaultPrettyPrinter().writeValue(tempFile.toFile(), snapshot);
                try {
                    Files.move(tempFile, statePath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tempFile, statePath, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (Exception ignored) {}
                log.error("Failed to write runtime state file {}: {}", statePath, e.getMessage());
            }
        } finally {
            fileLock.unlock();
        }
    }

    private void loadState() {
        fileLock.lock();
        try {
            if (Files.exists(statePath)) {
                try {
                    SynchronizationRuntimeState loaded = objectMapper.readValue(statePath.toFile(), SynchronizationRuntimeState.class);
                    if (loaded != null && loaded.getPlatforms() != null) {
                        for (String platform : SUPPORTED_PLATFORMS) {
                            PlatformRetryState ps = loaded.getPlatforms().get(platform);
                            if (ps != null) {
                                platformStates.put(platform, ps);
                            } else {
                                platformStates.put(platform, PlatformRetryState.builder()
                                        .platform(platform)
                                        .consecutiveFailures(0)
                                        .currentRetryAttempt(0)
                                        .remainingBudget(2)
                                        .build());
                            }
                        }
                        log.info("Loaded synchronization runtime state from {}. Cooldowns and retries active.", statePath);
                        return;
                    }
                } catch (Exception e) {
                    log.warn("Failed to parse synchronization runtime state from {}: {}. Preserving backup and maintaining active restrictions.", statePath, e.getMessage());
                    try {
                        Path backup = Path.of(statePath.toString() + ".corrupt." + System.currentTimeMillis() + ".bak");
                        Files.copy(statePath, backup, StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {}
                }
            }

            // Fallback / Default state: ensure all platforms are present while preserving existing active cooldowns
            for (String platform : SUPPORTED_PLATFORMS) {
                platformStates.compute(platform, (k, existing) -> {
                    Instant preservedCooldown = (existing != null && existing.isInCooldown(Instant.now(clock)))
                            ? existing.getCooldownExpiresAt() : null;
                    return PlatformRetryState.builder()
                            .platform(platform)
                            .username(existing != null ? existing.getUsername() : null)
                            .consecutiveFailures(0)
                            .currentRetryAttempt(0)
                            .remainingBudget(2)
                            .cooldownExpiresAt(preservedCooldown)
                            .build();
                });
            }
            saveStateAtomically();
        } finally {
            fileLock.unlock();
        }
    }
}
