package com.projectx.backend.service;

import com.projectx.backend.dto.*;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.provider.GeeksForGeeksCommunityApiProvider;
import com.projectx.backend.provider.GeeksForGeeksManualImportProvider;
import com.projectx.backend.provider.GeeksForGeeksSampleDataProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class GeeksForGeeksService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{1,64}$");
    private static final Pattern URL_PATTERN = Pattern.compile("(?:https?://)?(?:www\\.|auth\\.|practice\\.)?geeksforgeeks\\.org/(?:user|profile)/([^/?#]+)/?", Pattern.CASE_INSENSITIVE);
    private static final Duration CACHE_DURATION = Duration.ofMinutes(10);

    private final Path configPath;
    private final Path cachePath;
    private final GeeksForGeeksCommunityApiProvider communityProvider;
    private final GeeksForGeeksManualImportProvider importProvider;
    private final GeeksForGeeksSampleDataProvider sampleProvider;
    private final ObjectMapper objectMapper;
    private final com.projectx.backend.persistence.service.PlatformPersistenceService persistenceService;

    private String configuredUsername;
    private GeeksForGeeksStats cachedStats;
    private Instant cacheExpiry = Instant.MIN;

    @Autowired
    public GeeksForGeeksService(
            GeeksForGeeksCommunityApiProvider communityProvider,
            GeeksForGeeksManualImportProvider importProvider,
            GeeksForGeeksSampleDataProvider sampleProvider,
            ObjectMapper objectMapper,
            @Value("${projectx.gfg.config-path:data/gfg-config.json}") String configPathStr,
            @Autowired(required = false) com.projectx.backend.persistence.service.PlatformPersistenceService persistenceService) {
        this.communityProvider = communityProvider;
        this.importProvider = importProvider;
        this.sampleProvider = sampleProvider;
        this.objectMapper = objectMapper;
        this.configPath = Paths.get(configPathStr);
        this.cachePath = this.configPath.resolveSibling(this.configPath.getFileName().toString().replace("-config.json", "-cache.json"));
        this.persistenceService = persistenceService != null ? persistenceService : new com.projectx.backend.persistence.service.NoOpPlatformPersistenceService();

        loadConfiguration();
    }

    public GeeksForGeeksService(
            GeeksForGeeksCommunityApiProvider communityProvider,
            GeeksForGeeksManualImportProvider importProvider,
            GeeksForGeeksSampleDataProvider sampleProvider,
            ObjectMapper objectMapper) {
        this(communityProvider, importProvider, sampleProvider, objectMapper, "data/gfg-config.json", null);
    }

    public GeeksForGeeksService(
            GeeksForGeeksCommunityApiProvider communityProvider,
            GeeksForGeeksManualImportProvider importProvider,
            GeeksForGeeksSampleDataProvider sampleProvider,
            ObjectMapper objectMapper,
            Path configPath) {
        this.communityProvider = communityProvider;
        this.importProvider = importProvider;
        this.sampleProvider = sampleProvider;
        this.objectMapper = objectMapper;
        this.configPath = configPath;
        this.cachePath = this.configPath.resolveSibling(this.configPath.getFileName().toString().replace("-config.json", "-cache.json"));
        this.persistenceService = new com.projectx.backend.persistence.service.NoOpPlatformPersistenceService();

        loadConfiguration();
    }

    public static String normalizeUsername(String input) {
        if (input == null || input.isBlank()) {
            throw new ValidationException("GeeksforGeeks handle cannot be empty");
        }

        String trimmed = input.trim();

        // Check if full GeeksforGeeks profile URL was supplied
        Matcher urlMatcher = URL_PATTERN.matcher(trimmed);
        if (urlMatcher.find()) {
            trimmed = urlMatcher.group(1);
        }

        // Strip leading '@' or extra slashes
        if (trimmed.startsWith("@")) {
            trimmed = trimmed.substring(1).trim();
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }

        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Invalid GeeksforGeeks username or profile URL. Handle must contain 1-64 alphanumeric characters, underscores, hyphens, or periods.");
        }

        return trimmed;
    }

    private void saveCache(GeeksForGeeksStats stats) {
        if (stats == null || stats.getProvenance() == DataProvenance.SAMPLE) {
            return;
        }
        try {
            if (cachePath.getParent() != null) {
                Files.createDirectories(cachePath.getParent());
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(cachePath.toFile(), stats);
            log.info("Saved GeeksforGeeks stats cache for user '{}' to {}", stats.getUsername(), cachePath);
        } catch (Exception e) {
            log.warn("Failed to save GeeksforGeeks stats cache: {}", e.getMessage());
        }
    }

    private GeeksForGeeksStats loadCache() {
        try {
            if (Files.exists(cachePath)) {
                GeeksForGeeksStats cached = objectMapper.readValue(cachePath.toFile(), GeeksForGeeksStats.class);
                if (cached != null && configuredUsername != null && configuredUsername.equalsIgnoreCase(cached.getUsername())) {
                    log.info("Loaded persisted GeeksforGeeks stats cache for user '{}'", configuredUsername);
                    return cached;
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load GeeksforGeeks stats cache from {}: {}", cachePath, e.getMessage());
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
                        log.info("Loaded configured GeeksforGeeks username: {}", this.configuredUsername);

                        // Load persisted cache if available
                        GeeksForGeeksStats diskCached = loadCache();
                        if (diskCached != null) {
                            diskCached.setProvenance(DataProvenance.LIVE);
                            this.cachedStats = diskCached;
                            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to read GeeksforGeeks configuration from {}: {}", configPath, e.getMessage());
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
            log.info("Persisted GeeksforGeeks configuration for user '{}' to {}", username, configPath);
        } catch (IOException e) {
            log.error("Failed to write GeeksforGeeks configuration: {}", e.getMessage());
        }
    }

    public synchronized GeeksForGeeksStats getStats() {
        if (cachedStats != null && Instant.now().isBefore(cacheExpiry)) {
            // Verify cache belongs to current configured username
            if (configuredUsername != null && configuredUsername.equalsIgnoreCase(cachedStats.getUsername())) {
                return cachedStats;
            }
            if (configuredUsername == null && "user_projectx".equalsIgnoreCase(cachedStats.getUsername())) {
                return cachedStats;
            }
        }
        return refreshStats();
    }

    public synchronized GeeksForGeeksStats refreshStats() {
        // 1. If username configured, attempt live community/upstream query
        if (configuredUsername != null && !configuredUsername.isBlank()) {
            Instant syncStart = Instant.now();
            try {
                log.info("Attempting live GeeksforGeeks stats fetch for user '{}'", configuredUsername);
                GeeksForGeeksStats live = communityProvider.fetchStats(configuredUsername);
                this.cachedStats = live;
                this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
                saveCache(live);
                if (persistenceService != null) {
                    persistenceService.persistGeeksForGeeks(live, syncStart, "GEEKSFORGEEKS_COMMUNITY_API", false);
                }
                return live;
            } catch (Exception ex) {
                log.warn("Live GeeksforGeeks fetch failed for user '{}': {}. Checking fallback.", configuredUsername, ex.getMessage());
                if (persistenceService != null) {
                    persistenceService.recordSyncFailure("GEEKSFORGEEKS", configuredUsername, "GEEKSFORGEEKS_COMMUNITY_API", syncStart, ex.getMessage(), false);
                }

                // 1. Preserve existing memory cache if it has verified stats for this user
                if (this.cachedStats != null
                        && configuredUsername.equalsIgnoreCase(this.cachedStats.getUsername())
                        && this.cachedStats.getProvenance() != DataProvenance.SAMPLE) {
                    this.cachedStats.setProvenance(DataProvenance.STALE);
                    this.cachedStats.setErrorMessage("Live sync temporarily unavailable (" + ex.getMessage() + "). Displaying last verified statistics.");
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(5));
                    return this.cachedStats;
                }

                // 2. Try disk cache if present
                GeeksForGeeksStats diskCached = loadCache();
                if (diskCached != null) {
                    diskCached.setProvenance(DataProvenance.STALE);
                    diskCached.setErrorMessage("Live sync temporarily unavailable (" + ex.getMessage() + "). Displaying last saved statistics.");
                    this.cachedStats = diskCached;
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(5));
                    return diskCached;
                }

                // 3. Fallback to imported data if available
                GeeksForGeeksStats imported = importProvider.fetchStats(configuredUsername);
                if (imported != null) {
                    imported.setProvenance(DataProvenance.STALE);
                    imported.setErrorMessage("Live sync unavailable (" + ex.getMessage() + "). Displaying last verified imported statistics.");
                    this.cachedStats = imported;
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(2));
                    return imported;
                }

                // 4. If no imported data exists, provide explicit UNAVAILABLE state
                GeeksForGeeksStats unavailable = GeeksForGeeksStats.builder()
                        .username(configuredUsername)
                        .displayName(configuredUsername)
                        .profileUrl("https://www.geeksforgeeks.org/user/" + configuredUsername + "/")
                        .avatarUrl("https://media.geeksforgeeks.org/auth/profile/default.png")
                        .solved(0)
                        .score(0)
                        .monthlyScore(0)
                        .provenance(DataProvenance.UNAVAILABLE)
                        .lastRetrieved(Instant.now().toString())
                        .errorMessage("Could not connect to GeeksforGeeks API: " + ex.getMessage())
                        .build();

                this.cachedStats = unavailable;
                this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(1));
                return unavailable;
            }
        }

        // 2. If not configured with a username, check if user has manually imported data
        GeeksForGeeksStats imported = importProvider.fetchStats(null);
        if (imported != null) {
            this.cachedStats = imported;
            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
            return imported;
        }

        // 3. Fallback to sample demonstration statistics
        GeeksForGeeksStats sample = sampleProvider.fetchStats("user_projectx");
        this.cachedStats = sample;
        this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
        return sample;
    }

    public synchronized GeeksForGeeksStats importStats(GeeksForGeeksImportRequest request) {
        if (request == null) {
            throw new ValidationException("Import payload cannot be null");
        }

        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw new ValidationException("Username is required for GeeksforGeeks statistics import");
        }

        String username = normalizeUsername(request.getUsername());
        request.setUsername(username);

        Instant importStart = Instant.now();
        try {
            GeeksForGeeksStats imported = importProvider.saveImport(request);
            this.configuredUsername = username;
            saveConfiguration(username);
            this.cachedStats = imported;
            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
            if (persistenceService != null) {
                persistenceService.persistGeeksForGeeks(imported, importStart, "MANUAL_IMPORT", true);
            }
            return imported;
        } catch (IOException e) {
            log.error("Failed to save imported GeeksforGeeks statistics: {}", e.getMessage());
            throw new RuntimeException("Could not persist imported GeeksforGeeks statistics: " + e.getMessage(), e);
        }
    }

    public GeeksForGeeksConfig getConfig() {
        boolean configured = configuredUsername != null && !configuredUsername.isBlank();
        DataProvenance provenance = (cachedStats != null) ? cachedStats.getProvenance() : (configured ? DataProvenance.LIVE : DataProvenance.NOT_CONFIGURED);

        return GeeksForGeeksConfig.builder()
                .username(configured ? configuredUsername : "")
                .configured(configured)
                .profileUrl(configured ? "https://www.geeksforgeeks.org/user/" + configuredUsername + "/" : "")
                .lastUpdated(cachedStats != null ? cachedStats.getLastRetrieved() : null)
                .provenance(provenance)
                .build();
    }

    public synchronized GeeksForGeeksConfig updateConfig(String usernameOrUrl) {
        String clean = normalizeUsername(usernameOrUrl);
        saveConfiguration(clean);
        this.cacheExpiry = Instant.MIN; // Invalidate cache
        GeeksForGeeksStats stats = refreshStats();

        return GeeksForGeeksConfig.builder()
                .username(clean)
                .configured(true)
                .profileUrl("https://www.geeksforgeeks.org/user/" + clean + "/")
                .lastUpdated(stats.getLastRetrieved())
                .provenance(stats.getProvenance())
                .build();
    }

    public synchronized void resetToSample() {
        if (persistenceService != null && configuredUsername != null) {
            persistenceService.recordDeactivation("GEEKSFORGEEKS", configuredUsername);
        }
        this.configuredUsername = null;
        try {
            Files.deleteIfExists(configPath);
            importProvider.clearImportedData();
        } catch (IOException e) {
            log.warn("Error deleting GeeksforGeeks configuration: {}", e.getMessage());
        }
        this.cacheExpiry = Instant.MIN;
        this.cachedStats = null;
    }
}
