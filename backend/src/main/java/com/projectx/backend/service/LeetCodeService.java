package com.projectx.backend.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import com.projectx.backend.dto.LeetCodeConfig;
import com.projectx.backend.dto.LeetCodeImportRequest;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.provider.LeetCodeManualImportProvider;
import com.projectx.backend.provider.LeetCodePublicGraphQLProvider;
import com.projectx.backend.provider.LeetCodeSampleDataProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

@Slf4j
@Service
public class LeetCodeService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{2,32}$");
    private static final Duration CACHE_DURATION = Duration.ofMinutes(10);

    private final Path configPath;
    private final Path cachePath;
    private final LeetCodePublicGraphQLProvider liveProvider;
    private final LeetCodeManualImportProvider importProvider;
    private final LeetCodeSampleDataProvider sampleProvider;
    private final ObjectMapper objectMapper;
    private final com.projectx.backend.persistence.service.PlatformPersistenceService persistenceService;

    private String configuredUsername;
    private LeetCodeStats cachedStats;
    private Instant cacheExpiry = Instant.MIN;

    @org.springframework.beans.factory.annotation.Autowired
    public LeetCodeService(
            LeetCodePublicGraphQLProvider liveProvider,
            LeetCodeManualImportProvider importProvider,
            LeetCodeSampleDataProvider sampleProvider,
            ObjectMapper objectMapper,
            @org.springframework.beans.factory.annotation.Value("${projectx.leetcode.config-path:data/leetcode-config.json}") String configPathStr,
            @org.springframework.beans.factory.annotation.Autowired(required = false) com.projectx.backend.persistence.service.PlatformPersistenceService persistenceService) {
        this.liveProvider = liveProvider;
        this.importProvider = importProvider;
        this.sampleProvider = sampleProvider;
        this.objectMapper = objectMapper;
        this.configPath = Paths.get(configPathStr);
        this.cachePath = this.configPath.resolveSibling(this.configPath.getFileName().toString().replace("-config.json", "-cache.json"));
        this.persistenceService = persistenceService != null ? persistenceService : new com.projectx.backend.persistence.service.NoOpPlatformPersistenceService();

        loadConfiguration();
    }

    public LeetCodeService(
            LeetCodePublicGraphQLProvider liveProvider,
            LeetCodeManualImportProvider importProvider,
            LeetCodeSampleDataProvider sampleProvider,
            ObjectMapper objectMapper) {
        this(liveProvider, importProvider, sampleProvider, objectMapper, "data/leetcode-config.json", null);
    }

    public LeetCodeService(
            LeetCodePublicGraphQLProvider liveProvider,
            LeetCodeManualImportProvider importProvider,
            LeetCodeSampleDataProvider sampleProvider,
            ObjectMapper objectMapper,
            Path configPath) {
        this.liveProvider = liveProvider;
        this.importProvider = importProvider;
        this.sampleProvider = sampleProvider;
        this.objectMapper = objectMapper;
        this.configPath = configPath;
        this.cachePath = this.configPath.resolveSibling(this.configPath.getFileName().toString().replace("-config.json", "-cache.json"));
        this.persistenceService = new com.projectx.backend.persistence.service.NoOpPlatformPersistenceService();

        loadConfiguration();
    }

    private void saveCache(LeetCodeStats stats) {
        if (stats == null || stats.getProvenance() == DataProvenance.SAMPLE) {
            return;
        }
        try {
            if (cachePath.getParent() != null) {
                Files.createDirectories(cachePath.getParent());
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(cachePath.toFile(), stats);
            log.info("Saved LeetCode stats cache for user '{}' to {}", stats.getUsername(), cachePath);
        } catch (Exception e) {
            log.warn("Failed to save LeetCode stats cache: {}", e.getMessage());
        }
    }

    private LeetCodeStats loadCache() {
        try {
            if (Files.exists(cachePath)) {
                LeetCodeStats cached = objectMapper.readValue(cachePath.toFile(), LeetCodeStats.class);
                if (cached != null && configuredUsername != null && configuredUsername.equalsIgnoreCase(cached.getUsername())) {
                    log.info("Loaded persisted LeetCode stats cache for user '{}'", configuredUsername);
                    return cached;
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load LeetCode stats cache from {}: {}", cachePath, e.getMessage());
        }
        return null;
    }

    private void loadConfiguration() {
        try {
            if (Files.exists(configPath)) {
                JsonNode root = objectMapper.readTree(configPath.toFile());
                if (root.has("username")) {
                    String user = root.get("username").asText(null);
                    if (user != null && !user.isBlank()) {
                        this.configuredUsername = user.trim();
                        log.info("Loaded configured LeetCode username: {}", this.configuredUsername);

                        // Load persisted cache if available
                        LeetCodeStats diskCached = loadCache();
                        if (diskCached != null) {
                            diskCached.setProvenance(DataProvenance.LIVE);
                            this.cachedStats = diskCached;
                            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to read LeetCode configuration from {}: {}", configPath, e.getMessage());
        }
    }

    private synchronized void saveConfiguration(String username) {
        try {
            if (configPath.getParent() != null) {
                Files.createDirectories(configPath.getParent());
            }
            ObjectNode root = objectMapper.createObjectNode();
            root.put("username", username);
            root.put("lastUpdated", Instant.now().toString());
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(configPath.toFile(), root);
            this.configuredUsername = username;
            log.info("Persisted LeetCode configuration for user '{}' to {}", username, configPath);
        } catch (IOException e) {
            log.error("Failed to write LeetCode configuration: {}", e.getMessage());
        }
    }

    public synchronized LeetCodeStats getStats() {
        if (cachedStats != null && Instant.now().isBefore(cacheExpiry)) {
            return cachedStats;
        }

        return refreshStats();
    }

    public synchronized LeetCodeStats refreshStats() {
        // 1. If username is configured, attempt live retrieval
        if (configuredUsername != null && !configuredUsername.isBlank()) {
            Instant syncStart = Instant.now();
            try {
                log.info("Attempting live LeetCode stats fetch for user '{}'", configuredUsername);
                LeetCodeStats live = liveProvider.fetchStats(configuredUsername);
                this.cachedStats = live;
                this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
                saveCache(live);
                if (persistenceService != null) {
                    persistenceService.persistLeetCode(live, syncStart, "LEETCODE_PUBLIC_GRAPHQL", false);
                }
                return live;
            } catch (Exception ex) {
                log.warn("Live LeetCode fetch failed for user '{}': {}. Attempting fallback.", configuredUsername, ex.getMessage());
                if (persistenceService != null) {
                    persistenceService.recordSyncFailure("LEETCODE", configuredUsername, "LEETCODE_PUBLIC_GRAPHQL", syncStart, ex.getMessage(), false);
                }

                // 1. Preserve existing memory cache if it has verified stats for this user
                if (this.cachedStats != null
                        && configuredUsername.equalsIgnoreCase(this.cachedStats.getUsername())
                        && this.cachedStats.getSolved() > 0
                        && this.cachedStats.getProvenance() != DataProvenance.SAMPLE) {
                    this.cachedStats.setProvenance(DataProvenance.STALE);
                    this.cachedStats.setErrorMessage("Live sync temporarily unavailable (" + ex.getMessage() + "). Displaying last verified personal statistics.");
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(5));
                    return this.cachedStats;
                }

                // 2. Try disk cache if present
                LeetCodeStats diskCached = loadCache();
                if (diskCached != null && diskCached.getSolved() > 0) {
                    diskCached.setProvenance(DataProvenance.STALE);
                    diskCached.setErrorMessage("Live sync temporarily unavailable (" + ex.getMessage() + "). Displaying last saved personal statistics.");
                    this.cachedStats = diskCached;
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(5));
                    return diskCached;
                }

                // 3. Fallback to imported data if available
                LeetCodeStats imported = importProvider.fetchStats(configuredUsername);
                if (imported != null) {
                    imported.setProvenance(DataProvenance.STALE);
                    imported.setErrorMessage("Live sync failed (" + ex.getMessage() + "). Displaying last imported statistics.");
                    this.cachedStats = imported;
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(2));
                    return imported;
                }

                // 4. If no imported data and no cached data, construct unavailable status
                LeetCodeStats unavailable = LeetCodeStats.builder()
                        .username(configuredUsername)
                        .solved(0)
                        .easySolved(0)
                        .mediumSolved(0)
                        .hardSolved(0)
                        .ranking(0)
                        .profileUrl("https://leetcode.com/" + configuredUsername)
                        .provenance(DataProvenance.UNAVAILABLE)
                        .lastRetrieved(Instant.now().toString())
                        .errorMessage("Could not connect to LeetCode API: " + ex.getMessage())
                        .build();

                this.cachedStats = unavailable;
                this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(1));
                return unavailable;
            }
        }

        // 2. If not configured with a username, check if user has manually imported data
        LeetCodeStats imported = importProvider.fetchStats(null);
        if (imported != null) {
            this.cachedStats = imported;
            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
            return imported;
        }

        // 3. Fallback to sample data for demonstration
        LeetCodeStats sample = sampleProvider.fetchStats("user_projectx");
        this.cachedStats = sample;
        this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
        return sample;
    }

    public synchronized LeetCodeStats importStats(LeetCodeImportRequest request) {
        if (request == null) {
            throw new ValidationException("Import payload cannot be null");
        }

        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw new ValidationException("Username is required for LeetCode statistics import");
        }

        String username = request.getUsername().trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new ValidationException("Invalid LeetCode username format. Use alphanumeric characters, underscores, and hyphens (2-32 chars).");
        }

        Instant importStart = Instant.now();
        try {
            LeetCodeStats imported = importProvider.saveImport(request);
            this.configuredUsername = username;
            saveConfiguration(username);
            this.cachedStats = imported;
            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
            if (persistenceService != null) {
                persistenceService.persistLeetCode(imported, importStart, "MANUAL_IMPORT", true);
            }
            return imported;
        } catch (IOException e) {
            log.error("Failed to save imported LeetCode statistics: {}", e.getMessage());
            throw new RuntimeException("Could not persist imported statistics: " + e.getMessage());
        }
    }

    public LeetCodeConfig getConfig() {
        boolean configured = configuredUsername != null && !configuredUsername.isBlank();
        DataProvenance provenance = (cachedStats != null) ? cachedStats.getProvenance() : (configured ? DataProvenance.LIVE : DataProvenance.NOT_CONFIGURED);

        return LeetCodeConfig.builder()
                .username(configured ? configuredUsername : "")
                .configured(configured)
                .profileUrl(configured ? "https://leetcode.com/" + configuredUsername : "")
                .lastUpdated(cachedStats != null ? cachedStats.getLastRetrieved() : null)
                .provenance(provenance)
                .build();
    }

    public synchronized LeetCodeConfig updateConfig(String username) {
        if (username == null || username.isBlank()) {
            throw new ValidationException("Username cannot be empty");
        }

        String clean = username.trim();
        if (!USERNAME_PATTERN.matcher(clean).matches()) {
            throw new ValidationException("Invalid LeetCode username. Must be 2-32 alphanumeric characters, underscores, or hyphens.");
        }

        saveConfiguration(clean);
        this.cacheExpiry = Instant.MIN; // Invalidate cache
        LeetCodeStats stats = refreshStats();

        return LeetCodeConfig.builder()
                .username(clean)
                .configured(true)
                .profileUrl("https://leetcode.com/" + clean)
                .lastUpdated(stats.getLastRetrieved())
                .provenance(stats.getProvenance())
                .build();
    }

    public synchronized void resetToSample() {
        if (persistenceService != null && configuredUsername != null) {
            persistenceService.recordDeactivation("LEETCODE", configuredUsername);
        }
        this.configuredUsername = null;
        try {
            Files.deleteIfExists(configPath);
            importProvider.clearImportedData();
        } catch (IOException e) {
            log.warn("Error deleting configuration from {}: {}", configPath, e.getMessage());
        }
        this.cacheExpiry = Instant.MIN;
        this.cachedStats = null;
    }
}
