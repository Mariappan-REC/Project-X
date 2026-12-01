package com.projectx.backend.persistence.service;

import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.entity.SyncLog;
import com.projectx.backend.persistence.repository.SyncLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Service managing audit logging of platform synchronization and persistence events.
 * Distinguishes success informational summaries from sanitized error messages.
 */
@Slf4j
@Service
@Profile({"mysql", "test-jpa"})
@RequiredArgsConstructor
public class SyncAuditService {

    private final SyncLogRepository syncLogRepo;

    @Transactional
    public SyncLog logSync(PlatformAccount account, String platform, String syncStatus, String eventType,
                           String providerUsed, Instant startedAt, Instant completedAt,
                           String message, String errorMessage) {
        if (platform == null || platform.trim().isEmpty()) {
            return null;
        }

        Instant effectiveStart = startedAt != null ? startedAt : Instant.now();
        Instant effectiveEnd = completedAt != null ? completedAt : Instant.now();
        long durationMs = Math.max(0, effectiveEnd.toEpochMilli() - effectiveStart.toEpochMilli());

        String sanitizedError = sanitizeError(errorMessage);

        SyncLog logEntry = SyncLog.builder()
                .account(account)
                .platform(platform.trim().toUpperCase())
                .syncStatus(syncStatus != null ? syncStatus.trim().toUpperCase() : "SUCCESS")
                .eventType(eventType != null ? eventType.trim().toUpperCase() : "LIVE_SYNC")
                .providerUsed(providerUsed != null ? providerUsed.trim() : "COMMUNITY_PROVIDER")
                .startedAt(effectiveStart)
                .completedAt(effectiveEnd)
                .durationMs(durationMs)
                .message(message != null ? message.trim() : null)
                .errorMessage(sanitizedError)
                .build();

        try {
            return syncLogRepo.save(logEntry);
        } catch (Exception e) {
            log.warn("Failed to persist sync audit log for platform {}: {}", platform, e.getMessage());
            return logEntry;
        }
    }

    private String sanitizeError(String err) {
        if (err == null || err.trim().isEmpty()) {
            return null;
        }
        String clean = err.trim();
        // Redact any accidental tokens or passwords
        clean = clean.replaceAll("(?i)(password|token|secret|key|cookie)=[^&\\s]+", "$1=***");
        return clean.length() > 2000 ? clean.substring(0, 2000) + "... [truncated]" : clean;
    }
}
