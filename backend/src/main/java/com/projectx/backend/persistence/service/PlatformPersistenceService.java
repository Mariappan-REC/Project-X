package com.projectx.backend.persistence.service;

import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.persistence.dto.PersistenceResult;

import java.time.Instant;

/**
 * Shared interface for persisting verified live platform statistics and manual imports into MySQL.
 */
public interface PlatformPersistenceService {

    PersistenceResult persistLeetCode(LeetCodeStats stats, Instant syncStart, String providerUsed, boolean isManualImport);

    PersistenceResult persistGeeksForGeeks(GeeksForGeeksStats stats, Instant syncStart, String providerUsed, boolean isManualImport);

    PersistenceResult persistCodeChef(CodeChefStats stats, Instant syncStart, String providerUsed, boolean isManualImport);

    void recordDeactivation(String platform, String username);

    void recordSyncFailure(String platform, String username, String providerUsed, Instant syncStart, String errorMessage, boolean isManualImport);

    boolean isPersistenceActive();

    int getPendingRecoveryCount();

    int retryPendingRecovery();
}
