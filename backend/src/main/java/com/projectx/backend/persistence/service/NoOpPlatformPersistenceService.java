package com.projectx.backend.persistence.service;

import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.persistence.dto.PersistenceResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Fallback implementation for JSON-only or default profiles where MySQL persistence is disabled.
 */
@Slf4j
@Service
@ConditionalOnMissingBean(MySqlPlatformPersistenceService.class)
public class NoOpPlatformPersistenceService implements PlatformPersistenceService {

    @Override
    public PersistenceResult persistLeetCode(LeetCodeStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        return PersistenceResult.jsonOnlyFallback();
    }

    @Override
    public PersistenceResult persistGeeksForGeeks(GeeksForGeeksStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        return PersistenceResult.jsonOnlyFallback();
    }

    @Override
    public PersistenceResult persistCodeChef(CodeChefStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        return PersistenceResult.jsonOnlyFallback();
    }

    @Override
    public void recordDeactivation(String platform, String username) {
        // No-op in JSON-only mode
    }

    @Override
    public void recordSyncFailure(String platform, String username, String providerUsed, Instant syncStart, String errorMessage, boolean isManualImport) {
        // No-op in JSON-only mode
    }

    @Override
    public boolean isPersistenceActive() {
        return false;
    }

    @Override
    public int getPendingRecoveryCount() {
        return 0;
    }

    @Override
    public int retryPendingRecovery() {
        return 0;
    }
}
