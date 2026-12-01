package com.projectx.backend.service;

import com.projectx.backend.dto.*;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.provider.CodeChefCommunityApiProvider;
import com.projectx.backend.provider.CodeChefManualImportProvider;
import com.projectx.backend.provider.CodeChefSampleDataProvider;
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
public class CodeChefService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{1,64}$");
    private static final Pattern URL_PATTERN = Pattern.compile("(?:https?://)?(?:www\\.)?codechef\\.com/users/([^/?#]+)/?", Pattern.CASE_INSENSITIVE);
    private static final Duration CACHE_DURATION = Duration.ofMinutes(10);

    private final Path configPath;
    private final Path cachePath;
    private final CodeChefCommunityApiProvider communityProvider;
    private final CodeChefManualImportProvider importProvider;
    private final CodeChefSampleDataProvider sampleProvider;
    private final ObjectMapper objectMapper;
    private final com.projectx.backend.persistence.service.PlatformPersistenceService persistenceService;

    private String configuredUsername;
    private CodeChefStats cachedStats;
    private Instant cacheExpiry = Instant.MIN;

    @Autowired
    public CodeChefService(
            CodeChefCommunityApiProvider communityProvider,
            CodeChefManualImportProvider importProvider,
            CodeChefSampleDataProvider sampleProvider,
            ObjectMapper objectMapper,
            @Value("${projectx.codechef.config-path:data/codechef-config.json}") String configPathStr,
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

    public CodeChefService(
            CodeChefCommunityApiProvider communityProvider,
            CodeChefManualImportProvider importProvider,
            CodeChefSampleDataProvider sampleProvider,
            ObjectMapper objectMapper) {
        this(communityProvider, importProvider, sampleProvider, objectMapper, "data/codechef-config.json", null);
    }

    public CodeChefService(
            CodeChefCommunityApiProvider communityProvider,
            CodeChefManualImportProvider importProvider,
            CodeChefSampleDataProvider sampleProvider,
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
            throw new ValidationException("CodeChef handle cannot be empty");
        }

        String trimmed = input.trim();

        // Check if full CodeChef profile URL was supplied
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
            throw new ValidationException("Invalid CodeChef username or profile URL. Handle must contain 1-64 alphanumeric characters, underscores, hyphens, or periods.");
        }

        return trimmed;
    }

    private void saveCache(CodeChefStats stats) {
        if (stats == null || stats.getProvenance() == DataProvenance.SAMPLE) {
            return;
        }
        try {
            if (cachePath.getParent() != null) {
                Files.createDirectories(cachePath.getParent());
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(cachePath.toFile(), stats);
            log.info("Saved CodeChef stats cache for user '{}' to {}", stats.getUsername(), cachePath);
        } catch (Exception e) {
            log.warn("Failed to save CodeChef stats cache: {}", e.getMessage());
        }
    }

    private CodeChefStats sanitizeUnrated(CodeChefStats stats) {
        if (stats == null) {
            return null;
        }
        if (stats.getRating() == null || stats.getRating() <= 0) {
            stats.setRating(null);
            if (stats.getRatingHistory() == null || stats.getRatingHistory().isEmpty()) {
                stats.setStars(null);
                stats.setDivision(null);
            }
        }
        return stats;
    }

    private CodeChefStats loadCache() {
        try {
            if (Files.exists(cachePath)) {
                CodeChefStats cached = objectMapper.readValue(cachePath.toFile(), CodeChefStats.class);
                if (cached != null && configuredUsername != null && configuredUsername.equalsIgnoreCase(cached.getUsername())) {
                    log.info("Loaded persisted CodeChef stats cache for user '{}'", configuredUsername);
                    return sanitizeUnrated(cached);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load CodeChef stats cache from {}: {}", cachePath, e.getMessage());
        }
        return null;
    }

    private void loadConfiguration() {
        try {
            if (!Files.exists(configPath)) {
                Path recovery = configPath.resolveSibling("codechef-config.json.recovery.bak");
                if (Files.exists(recovery)) {
                    Files.copy(recovery, configPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    log.info("Restored CodeChef configuration from recovery backup");
                }
            }
            if (Files.exists(configPath)) {
                JsonNode root = objectMapper.readTree(configPath.toFile());
                if (root.has("username")) {
                    String user = root.get("username").asText(null);
                    if (user != null && !user.isBlank()) {
                        this.configuredUsername = user.trim();
                        log.info("Loaded configured CodeChef username: {}", this.configuredUsername);

                        // Load persisted cache if available
                        CodeChefStats diskCached = loadCache();
                        if (diskCached != null) {
                            diskCached.setProvenance(DataProvenance.LIVE);
                            this.cachedStats = diskCached;
                            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to read CodeChef configuration from {}: {}", configPath, e.getMessage());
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
            log.info("Persisted CodeChef configuration for user '{}' to {}", username, configPath);
        } catch (IOException e) {
            log.error("Failed to write CodeChef configuration: {}", e.getMessage());
        }
    }

    public synchronized CodeChefStats getStats() {
        if (cachedStats != null && Instant.now().isBefore(cacheExpiry)) {
            if (configuredUsername != null && configuredUsername.equalsIgnoreCase(cachedStats.getUsername())) {
                return cachedStats;
            }
            if (configuredUsername == null && "user_projectx".equalsIgnoreCase(cachedStats.getUsername())) {
                return cachedStats;
            }
        }
        return refreshStats();
    }

    public synchronized CodeChefStats refreshStats() {
        // 1. If username configured, attempt live community API query
        if (configuredUsername != null && !configuredUsername.isBlank()) {
            Instant syncStart = Instant.now();
            try {
                log.info("Attempting live CodeChef stats fetch for user '{}'", configuredUsername);
                CodeChefStats live = sanitizeUnrated(communityProvider.fetchStats(configuredUsername));
                this.cachedStats = live;
                this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
                saveCache(live);
                if (persistenceService != null) {
                    persistenceService.persistCodeChef(live, syncStart, "CODECHEF_COMMUNITY_API", false);
                }
                return live;
            } catch (Exception ex) {
                log.warn("Live CodeChef fetch failed for user '{}': {}. Checking fallback.", configuredUsername, ex.getMessage());
                if (persistenceService != null) {
                    persistenceService.recordSyncFailure("CODECHEF", configuredUsername, "CODECHEF_COMMUNITY_API", syncStart, ex.getMessage(), false);
                }

                // Fallback 1: Memory cache
                if (this.cachedStats != null
                        && configuredUsername.equalsIgnoreCase(this.cachedStats.getUsername())
                        && this.cachedStats.getProvenance() != DataProvenance.SAMPLE) {
                    this.cachedStats.setProvenance(DataProvenance.STALE);
                    this.cachedStats.setErrorMessage("Live sync temporarily unavailable (" + ex.getMessage() + "). Displaying last verified statistics.");
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(5));
                    return this.cachedStats;
                }

                // Fallback 2: Disk cache
                CodeChefStats diskCached = loadCache();
                if (diskCached != null) {
                    diskCached.setProvenance(DataProvenance.STALE);
                    diskCached.setErrorMessage("Live sync temporarily unavailable (" + ex.getMessage() + "). Displaying last saved statistics.");
                    this.cachedStats = diskCached;
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(5));
                    return diskCached;
                }

                // Fallback 3: Imported data
                CodeChefStats imported = importProvider.fetchStats(configuredUsername);
                if (imported != null) {
                    imported.setProvenance(DataProvenance.STALE);
                    imported.setErrorMessage("Live sync unavailable (" + ex.getMessage() + "). Displaying last verified imported statistics.");
                    this.cachedStats = imported;
                    this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(2));
                    return imported;
                }

                // Fallback 4: Unavailable state
                CodeChefStats unavailable = CodeChefStats.builder()
                        .username(configuredUsername)
                        .displayName(configuredUsername)
                        .profileUrl("https://www.codechef.com/users/" + configuredUsername)
                        .avatarUrl("https://cdn.codechef.com/sites/all/themes/abessive/images/user_default_thumb.jpg")
                        .rating(0)
                        .maxRating(0)
                        .stars("1★")
                        .division("Div 4")
                        .globalRank(0)
                        .solved(0)
                        .provenance(DataProvenance.UNAVAILABLE)
                        .lastRetrieved(Instant.now().toString())
                        .errorMessage("Could not connect to CodeChef API: " + ex.getMessage())
                        .build();

                this.cachedStats = unavailable;
                this.cacheExpiry = Instant.now().plus(Duration.ofMinutes(1));
                return unavailable;
            }
        }

        // 2. Check if user manually imported data
        CodeChefStats imported = importProvider.fetchStats(null);
        if (imported != null) {
            this.cachedStats = imported;
            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
            return imported;
        }

        // 3. Fallback to sample demonstration statistics
        CodeChefStats sample = sampleProvider.fetchStats("user_projectx");
        this.cachedStats = sample;
        this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
        return sample;
    }

    public synchronized CodeChefStats importStats(CodeChefImportRequest request) {
        if (request == null) {
            throw new ValidationException("Import payload cannot be null");
        }

        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw new ValidationException("Username is required for CodeChef statistics import");
        }

        String username = normalizeUsername(request.getUsername());
        request.setUsername(username);

        Instant importStart = Instant.now();
        try {
            CodeChefStats imported = importProvider.saveImport(request);
            this.configuredUsername = username;
            saveConfiguration(username);
            this.cachedStats = imported;
            this.cacheExpiry = Instant.now().plus(CACHE_DURATION);
            if (persistenceService != null) {
                persistenceService.persistCodeChef(imported, importStart, "MANUAL_IMPORT", true);
            }
            return imported;
        } catch (IOException e) {
            log.error("Failed to save imported CodeChef statistics: {}", e.getMessage());
            throw new RuntimeException("Could not persist imported CodeChef statistics: " + e.getMessage(), e);
        }
    }

    public CodeChefConfig getConfig() {
        boolean configured = configuredUsername != null && !configuredUsername.isBlank();
        DataProvenance provenance = (cachedStats != null) ? cachedStats.getProvenance() : (configured ? DataProvenance.LIVE : DataProvenance.NOT_CONFIGURED);

        return CodeChefConfig.builder()
                .username(configured ? configuredUsername : "")
                .configured(configured)
                .profileUrl(configured ? "https://www.codechef.com/users/" + configuredUsername : "")
                .lastUpdated(cachedStats != null ? cachedStats.getLastRetrieved() : null)
                .provenance(provenance)
                .build();
    }

    public synchronized CodeChefConfig updateConfig(String usernameOrUrl) {
        String clean = normalizeUsername(usernameOrUrl);
        saveConfiguration(clean);
        this.cacheExpiry = Instant.MIN; // Invalidate cache
        CodeChefStats stats = refreshStats();

        return CodeChefConfig.builder()
                .username(clean)
                .configured(true)
                .profileUrl("https://www.codechef.com/users/" + clean)
                .lastUpdated(stats.getLastRetrieved())
                .provenance(stats.getProvenance())
                .build();
    }

    public synchronized void resetToSample() {
        if (persistenceService != null && configuredUsername != null) {
            persistenceService.recordDeactivation("CODECHEF", configuredUsername);
        }
        this.configuredUsername = null;
        try {
            Files.deleteIfExists(configPath);
            importProvider.clearImportedData();
        } catch (IOException e) {
            log.warn("Error deleting CodeChef configuration: {}", e.getMessage());
        }
        this.cacheExpiry = Instant.MIN;
        this.cachedStats = null;
    }
}
