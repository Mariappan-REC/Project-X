package com.projectx.backend.migration.service;

import com.projectx.backend.model.DataProvenance;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Set;

/**
 * Service for validating legacy JSON configuration and cache data prior to database migration.
 * Enforces strict sample data exclusion, username consistency, and observation timestamp requirements.
 */
@Slf4j
@Service
public class MigrationValidationService {

    private static final Set<String> SAMPLE_USERNAMES = Set.of(
            "user_projectx", "sample", "test_user", "demo_user", "sample_user"
    );

    /**
     * Validates whether an account is a valid candidate for personal data migration.
     */
    public boolean isValidPersonalAccount(String platform, String configuredUsername, String cachedUsername) {
        if (platform == null || platform.trim().isEmpty()) {
            log.warn("Account validation failed: platform is blank");
            return false;
        }

        if (configuredUsername == null || configuredUsername.trim().isEmpty()) {
            log.warn("Account validation failed for platform {}: configured username is blank", platform);
            return false;
        }

        String normalizedConfigured = configuredUsername.trim();

        // Reject sample data accounts
        if (SAMPLE_USERNAMES.contains(normalizedConfigured.toLowerCase())) {
            log.warn("Account validation failed: {} is a known sample username", normalizedConfigured);
            return false;
        }

        // Verify username match between config and cache
        if (cachedUsername != null && !cachedUsername.trim().isEmpty()) {
            String normalizedCached = cachedUsername.trim();
            if (!normalizedConfigured.equalsIgnoreCase(normalizedCached)) {
                log.warn("Account validation mismatch for {}: configured '{}' != cached '{}'",
                        platform, normalizedConfigured, normalizedCached);
                return false;
            }
        }

        return true;
    }

    /**
     * Validates whether cached statistics have a valid non-null observation timestamp and non-sample provenance.
     */
    public boolean isValidObservation(String lastRetrieved, DataProvenance provenance) {
        if (provenance == DataProvenance.SAMPLE) {
            log.warn("Observation validation rejected: provenance is SAMPLE");
            return false;
        }

        if (lastRetrieved == null || lastRetrieved.trim().isEmpty()) {
            log.warn("Observation validation rejected: lastRetrieved timestamp is missing");
            return false;
        }

        try {
            Instant.parse(lastRetrieved.trim());
            return true;
        } catch (DateTimeParseException e) {
            log.warn("Observation validation rejected: invalid ISO timestamp '{}'", lastRetrieved);
            return false;
        }
    }
}
