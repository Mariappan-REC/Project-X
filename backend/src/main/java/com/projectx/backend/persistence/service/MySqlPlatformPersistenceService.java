package com.projectx.backend.persistence.service;

import com.projectx.backend.dto.CodeChefRatingHistory;
import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.migration.mapper.ActivityRecordMapper;
import com.projectx.backend.migration.mapper.ContestHistoryMapper;
import com.projectx.backend.migration.mapper.DailySnapshotMapper;
import com.projectx.backend.migration.mapper.PlatformAccountMapper;
import com.projectx.backend.migration.service.MigrationValidationService;
import com.projectx.backend.model.DataProvenance;
import com.projectx.backend.persistence.dto.PendingObservationRecovery;
import com.projectx.backend.persistence.dto.PersistenceResult;
import com.projectx.backend.persistence.entity.ActivityRecord;
import com.projectx.backend.persistence.entity.ContestHistory;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Production MySQL implementation of PlatformPersistenceService.
 * Coordinates account lifecycle, daily snapshots, activity heatmaps, contest history,
 * and sync audit logs with thread-safe concurrency locking and durable offline resilience.
 */
@Slf4j
@Service
@Profile({"mysql", "test-jpa"})
@RequiredArgsConstructor
public class MySqlPlatformPersistenceService implements PlatformPersistenceService {

    private final PlatformAccountService accountService;
    private final SnapshotPersistenceService snapshotService;
    private final ActivityPersistenceService activityService;
    private final ContestPersistenceService contestService;
    private final SyncAuditService auditService;

    private final PlatformAccountMapper accountMapper;
    private final DailySnapshotMapper snapshotMapper;
    private final ActivityRecordMapper activityMapper;
    private final ContestHistoryMapper contestMapper;
    private final MigrationValidationService validationService;
    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<String, Object> platformLocks = new ConcurrentHashMap<>();
    private Path recoveryDirectory = Path.of("data/recovery");

    public void setRecoveryDirectory(Path recoveryDirectory) {
        this.recoveryDirectory = recoveryDirectory;
    }

    @PostConstruct
    public void initDurableRecovery() {
        int pending = getPendingRecoveryCount();
        if (pending > 0) {
            log.info("Discovered {} durable pending recovery observation(s) from prior session. Attempting recovery...", pending);
            retryPendingRecovery();
        }
    }

    @Override
    public boolean isPersistenceActive() {
        return true;
    }

    @Override
    public int getPendingRecoveryCount() {
        if (!Files.exists(recoveryDirectory)) {
            return 0;
        }
        try (var stream = Files.list(recoveryDirectory)) {
            return (int) stream.filter(p -> p.getFileName().toString().endsWith(".json")).count();
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public int retryPendingRecovery() {
        if (!Files.exists(recoveryDirectory)) {
            return 0;
        }
        int processed = 0;
        try (var stream = Files.list(recoveryDirectory)) {
            List<Path> files = stream.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList();

            for (Path file : files) {
                try {
                    PendingObservationRecovery rec = objectMapper.readValue(file.toFile(), PendingObservationRecovery.class);
                    boolean success = false;
                    if ("LEETCODE".equalsIgnoreCase(rec.getPlatform())) {
                        LeetCodeStats stats = objectMapper.readValue(rec.getPayloadJson(), LeetCodeStats.class);
                        PersistenceResult res = persistLeetCodeDirect(stats, rec.getSyncStart(), rec.getProviderUsed(), rec.isManualImport());
                        success = res.isSuccess();
                    } else if ("GEEKSFORGEEKS".equalsIgnoreCase(rec.getPlatform())) {
                        GeeksForGeeksStats stats = objectMapper.readValue(rec.getPayloadJson(), GeeksForGeeksStats.class);
                        PersistenceResult res = persistGeeksForGeeksDirect(stats, rec.getSyncStart(), rec.getProviderUsed(), rec.isManualImport());
                        success = res.isSuccess();
                    } else if ("CODECHEF".equalsIgnoreCase(rec.getPlatform())) {
                        CodeChefStats stats = objectMapper.readValue(rec.getPayloadJson(), CodeChefStats.class);
                        PersistenceResult res = persistCodeChefDirect(stats, rec.getSyncStart(), rec.getProviderUsed(), rec.isManualImport());
                        success = res.isSuccess();
                    }

                    if (success) {
                        Files.deleteIfExists(file);
                        processed++;
                        log.info("Successfully recovered durable pending observation from {}", file.getFileName());
                    } else {
                        log.warn("Retry of pending observation from {} unsuccessful; retaining for future retry", file.getFileName());
                        break;
                    }
                } catch (Exception e) {
                    log.warn("Failed to process durable recovery file {}: {}. Stopping retry.", file.getFileName(), e.getMessage());
                    break;
                }
            }
        } catch (Exception e) {
            log.warn("Error listing recovery files in {}: {}", recoveryDirectory, e.getMessage());
        }
        return processed;
    }

    private void drainPendingRecoveryIfAny() {
        if (getPendingRecoveryCount() > 0) {
            try {
                int recovered = retryPendingRecovery();
                if (recovered > 0) {
                    log.info("Drained {} durable pending recovery observation(s) after successful write", recovered);
                }
            } catch (Exception e) {
                log.debug("Auto-drain pending recovery skipped: {}", e.getMessage());
            }
        }
    }

    @Override
    public PersistenceResult persistLeetCode(LeetCodeStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        if (!isEligible(stats != null ? stats.getUsername() : null, stats != null ? stats.getProvenance() : null)) {
            return PersistenceResult.builder().success(true).message("Excluded non-eligible LeetCode observation").build();
        }

        String platform = "LEETCODE";
        Object lock = platformLocks.computeIfAbsent(platform + ":" + stats.getUsername().toLowerCase(), k -> new Object());

        synchronized (lock) {
            try {
                PersistenceResult res = persistLeetCodeDirect(stats, syncStart, providerUsed, isManualImport);
                drainPendingRecoveryIfAny();
                return res;
            } catch (Exception e) {
                log.warn("Database persistence failed for LeetCode user '{}': {}. Enqueuing durable recovery.", stats.getUsername(), e.getMessage());
                enqueueRecovery(platform, stats.getUsername(), providerUsed, syncStart, isManualImport, stats);
                auditService.logSync(null, platform, "PERSISTENCE_FAILED", isManualImport ? "MANUAL_IMPORT" : "LIVE_SYNC",
                        providerUsed, syncStart, Instant.now(), null, "Persistence failed: " + e.getMessage());
                return PersistenceResult.failure(e.getMessage(), true);
            }
        }
    }

    private PersistenceResult persistLeetCodeDirect(LeetCodeStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        String platform = "LEETCODE";
        String eventType = isManualImport ? "MANUAL_IMPORT" : "LIVE_SYNC";
        String origin = isManualImport ? "MANUAL_IMPORT" : "REALTIME_SYNC";

        PlatformAccount account = accountService.syncActiveAccount(
                platform, stats.getUsername(), stats.getUsername(),
                stats.getProfileUrl(), stats.getAvatarUrl(), null, null);

        // Map snapshot
        DailySnapshot snapshot = snapshotMapper.mapLeetCode(account, stats);
        if (snapshot != null) {
            snapshot.setMigrationOrigin(origin);
        }
        SnapshotPersistenceService.SnapshotResult snapRes = snapshotService.persistSnapshot(snapshot);

        // Map activity
        int actInserted = 0;
        int actUpdated = 0;
        int actSkipped = 0;
        if (stats.getSubmissionCalendar() != null && !stats.getSubmissionCalendar().isEmpty()) {
            Instant obsAt = snapshot != null ? snapshot.getObservedAt() : Instant.now();
            List<ActivityRecord> records = activityMapper.mapSubmissionCalendar(account, stats.getSubmissionCalendar(), obsAt, platform);
            for (ActivityRecord r : records) {
                r.setMigrationOrigin(origin);
            }
            ActivityPersistenceService.ActivityResult actRes = activityService.persistActivityRecords(records);
            actInserted = actRes.inserted();
            actUpdated = actRes.updated();
            actSkipped = actRes.skipped();
        }

        String summaryMsg = String.format("Persisted %s for '%s' (solved: %d, snapshot: %s, activity: +%d/u%d/s%d)",
                eventType, stats.getUsername(), stats.getSolved(),
                snapRes.inserted() ? "inserted" : (snapRes.updated() ? "updated" : "skipped"),
                actInserted, actUpdated, actSkipped);

        auditService.logSync(account, platform, "SUCCESS", eventType, providerUsed, syncStart, Instant.now(), summaryMsg, null);

        return PersistenceResult.builder()
                .success(true)
                .snapshotCreated(snapRes.inserted())
                .snapshotUpdated(snapRes.updated())
                .snapshotSkipped(snapRes.skipped())
                .activityInserted(actInserted)
                .activityUpdated(actUpdated)
                .activitySkipped(actSkipped)
                .message(summaryMsg)
                .persistedAt(Instant.now())
                .build();
    }

    @Override
    public PersistenceResult persistGeeksForGeeks(GeeksForGeeksStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        if (!isEligible(stats != null ? stats.getUsername() : null, stats != null ? stats.getProvenance() : null)) {
            return PersistenceResult.builder().success(true).message("Excluded non-eligible GFG observation").build();
        }

        String platform = "GEEKSFORGEEKS";
        Object lock = platformLocks.computeIfAbsent(platform + ":" + stats.getUsername().toLowerCase(), k -> new Object());

        synchronized (lock) {
            try {
                PersistenceResult res = persistGeeksForGeeksDirect(stats, syncStart, providerUsed, isManualImport);
                drainPendingRecoveryIfAny();
                return res;
            } catch (Exception e) {
                log.warn("Database persistence failed for GeeksforGeeks user '{}': {}. Enqueuing durable recovery.", stats.getUsername(), e.getMessage());
                enqueueRecovery(platform, stats.getUsername(), providerUsed, syncStart, isManualImport, stats);
                auditService.logSync(null, platform, "PERSISTENCE_FAILED", isManualImport ? "MANUAL_IMPORT" : "LIVE_SYNC",
                        providerUsed, syncStart, Instant.now(), null, "Persistence failed: " + e.getMessage());
                return PersistenceResult.failure(e.getMessage(), true);
            }
        }
    }

    private PersistenceResult persistGeeksForGeeksDirect(GeeksForGeeksStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        String platform = "GEEKSFORGEEKS";
        String eventType = isManualImport ? "MANUAL_IMPORT" : "LIVE_SYNC";
        String origin = isManualImport ? "MANUAL_IMPORT" : "REALTIME_SYNC";

        PlatformAccount account = accountService.syncActiveAccount(
                platform, stats.getUsername(), stats.getDisplayName(),
                stats.getProfileUrl(), stats.getAvatarUrl(), null, stats.getInstitution());

        // Map snapshot
        DailySnapshot snapshot = snapshotMapper.mapGeeksForGeeks(account, stats);
        if (snapshot != null) {
            snapshot.setMigrationOrigin(origin);
        }
        SnapshotPersistenceService.SnapshotResult snapRes = snapshotService.persistSnapshot(snapshot);

        // Map activity
        int actInserted = 0;
        int actUpdated = 0;
        int actSkipped = 0;
        if (stats.getSubmissionCalendar() != null && !stats.getSubmissionCalendar().isEmpty()) {
            Instant obsAt = snapshot != null ? snapshot.getObservedAt() : Instant.now();
            List<ActivityRecord> records = activityMapper.mapSubmissionCalendar(account, stats.getSubmissionCalendar(), obsAt, platform);
            for (ActivityRecord r : records) {
                r.setMigrationOrigin(origin);
            }
            ActivityPersistenceService.ActivityResult actRes = activityService.persistActivityRecords(records);
            actInserted = actRes.inserted();
            actUpdated = actRes.updated();
            actSkipped = actRes.skipped();
        }

        String summaryMsg = String.format("Persisted %s for '%s' (solved: %d, snapshot: %s, activity: +%d/u%d/s%d)",
                eventType, stats.getUsername(), stats.getSolved(),
                snapRes.inserted() ? "inserted" : (snapRes.updated() ? "updated" : "skipped"),
                actInserted, actUpdated, actSkipped);

        auditService.logSync(account, platform, "SUCCESS", eventType, providerUsed, syncStart, Instant.now(), summaryMsg, null);

        return PersistenceResult.builder()
                .success(true)
                .snapshotCreated(snapRes.inserted())
                .snapshotUpdated(snapRes.updated())
                .snapshotSkipped(snapRes.skipped())
                .activityInserted(actInserted)
                .activityUpdated(actUpdated)
                .activitySkipped(actSkipped)
                .message(summaryMsg)
                .persistedAt(Instant.now())
                .build();
    }

    @Override
    public PersistenceResult persistCodeChef(CodeChefStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        if (!isEligible(stats != null ? stats.getUsername() : null, stats != null ? stats.getProvenance() : null)) {
            return PersistenceResult.builder().success(true).message("Excluded non-eligible CodeChef observation").build();
        }

        String platform = "CODECHEF";
        Object lock = platformLocks.computeIfAbsent(platform + ":" + stats.getUsername().toLowerCase(), k -> new Object());

        synchronized (lock) {
            try {
                PersistenceResult res = persistCodeChefDirect(stats, syncStart, providerUsed, isManualImport);
                drainPendingRecoveryIfAny();
                return res;
            } catch (Exception e) {
                log.warn("Database persistence failed for CodeChef user '{}': {}. Enqueuing durable recovery.", stats.getUsername(), e.getMessage());
                enqueueRecovery(platform, stats.getUsername(), providerUsed, syncStart, isManualImport, stats);
                auditService.logSync(null, platform, "PERSISTENCE_FAILED", isManualImport ? "MANUAL_IMPORT" : "LIVE_SYNC",
                        providerUsed, syncStart, Instant.now(), null, "Persistence failed: " + e.getMessage());
                return PersistenceResult.failure(e.getMessage(), true);
            }
        }
    }

    private PersistenceResult persistCodeChefDirect(CodeChefStats stats, Instant syncStart, String providerUsed, boolean isManualImport) {
        String platform = "CODECHEF";
        String eventType = isManualImport ? "MANUAL_IMPORT" : "LIVE_SYNC";
        String origin = isManualImport ? "MANUAL_IMPORT" : "REALTIME_SYNC";

        PlatformAccount account = accountService.syncActiveAccount(
                platform, stats.getUsername(), stats.getDisplayName(),
                stats.getProfileUrl(), stats.getAvatarUrl(), stats.getCountry(), stats.getInstitution());

        // Map snapshot (unrated nulls preserved)
        DailySnapshot snapshot = snapshotMapper.mapCodeChef(account, stats);
        if (snapshot != null) {
            snapshot.setMigrationOrigin(origin);
        }
        SnapshotPersistenceService.SnapshotResult snapRes = snapshotService.persistSnapshot(snapshot);

        // Map activity
        int actInserted = 0;
        int actUpdated = 0;
        int actSkipped = 0;
        if (stats.getSubmissionCalendar() != null && !stats.getSubmissionCalendar().isEmpty()) {
            Instant obsAt = snapshot != null ? snapshot.getObservedAt() : Instant.now();
            List<ActivityRecord> records = activityMapper.mapSubmissionCalendar(account, stats.getSubmissionCalendar(), obsAt, platform);
            for (ActivityRecord r : records) {
                r.setMigrationOrigin(origin);
            }
            ActivityPersistenceService.ActivityResult actRes = activityService.persistActivityRecords(records);
            actInserted = actRes.inserted();
            actUpdated = actRes.updated();
            actSkipped = actRes.skipped();
        }

        // Map contest history if present (unrated accounts with no ratingHistory will have 0)
        int conInserted = 0;
        int conUpdated = 0;
        int conSkipped = 0;
        if (stats.getRatingHistory() != null && !stats.getRatingHistory().isEmpty()) {
            Instant obsAt = snapshot != null ? snapshot.getObservedAt() : Instant.now();
            List<ContestHistory> contests = new ArrayList<>();
            for (CodeChefRatingHistory rh : stats.getRatingHistory()) {
                ContestHistory ch = contestMapper.mapCodeChefRatingHistory(account, rh, obsAt);
                if (ch != null) {
                    ch.setMigrationOrigin(origin);
                    contests.add(ch);
                }
            }
            ContestPersistenceService.ContestResult conRes = contestService.persistContests(contests);
            conInserted = conRes.inserted();
            conUpdated = conRes.updated();
            conSkipped = conRes.skipped();
        }

        String summaryMsg = String.format("Persisted %s for '%s' (solved: %d, snapshot: %s, activity: +%d/u%d/s%d, contests: +%d)",
                eventType, stats.getUsername(), stats.getSolved(),
                snapRes.inserted() ? "inserted" : (snapRes.updated() ? "updated" : "skipped"),
                actInserted, actUpdated, actSkipped, conInserted);

        auditService.logSync(account, platform, "SUCCESS", eventType, providerUsed, syncStart, Instant.now(), summaryMsg, null);

        return PersistenceResult.builder()
                .success(true)
                .snapshotCreated(snapRes.inserted())
                .snapshotUpdated(snapRes.updated())
                .snapshotSkipped(snapRes.skipped())
                .activityInserted(actInserted)
                .activityUpdated(actUpdated)
                .activitySkipped(actSkipped)
                .contestsInserted(conInserted)
                .contestsUpdated(conUpdated)
                .contestsSkipped(conSkipped)
                .message(summaryMsg)
                .persistedAt(Instant.now())
                .build();
    }

    private void enqueueRecovery(String platform, String username, String providerUsed, Instant syncStart, boolean isManualImport, Object statsPayload) {
        try {
            if (!Files.exists(recoveryDirectory)) {
                Files.createDirectories(recoveryDirectory);
            }
            String payloadJson = objectMapper.writeValueAsString(statsPayload);
            String id = System.currentTimeMillis() + "_" + platform.toLowerCase() + "_" + username.replaceAll("[^a-zA-Z0-9_.-]", "_");
            PendingObservationRecovery recovery = PendingObservationRecovery.builder()
                    .id(id)
                    .platform(platform)
                    .username(username)
                    .providerUsed(providerUsed)
                    .syncStart(syncStart)
                    .manualImport(isManualImport)
                    .enqueuedAt(Instant.now())
                    .payloadJson(payloadJson)
                    .build();

            Path file = recoveryDirectory.resolve(id + ".json");
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), recovery);
            log.warn("Durable recovery queued for {} user '{}' in {}", platform, username, file);
        } catch (Exception e) {
            log.error("Failed to write durable recovery file for {} user '{}': {}", platform, username, e.getMessage());
        }
    }

    @Override
    public void recordDeactivation(String platform, String username) {
        try {
            accountService.deactivateAccount(platform, username);
        } catch (Exception e) {
            log.warn("Failed to deactivate account '{}:{}': {}", platform, username, e.getMessage());
        }
    }

    @Override
    public void recordSyncFailure(String platform, String username, String providerUsed, Instant syncStart, String errorMessage, boolean isManualImport) {
        try {
            String eventType = isManualImport ? "MANUAL_IMPORT" : "LIVE_SYNC";
            auditService.logSync(null, platform, "FAILED", eventType, providerUsed, syncStart, Instant.now(), null, errorMessage);
        } catch (Exception e) {
            log.warn("Failed to record sync failure audit log for platform {}: {}", platform, e.getMessage());
        }
    }

    private boolean isEligible(String username, DataProvenance provenance) {
        if (username == null || username.trim().isEmpty()) return false;
        if (provenance == null || provenance == DataProvenance.SAMPLE || provenance == DataProvenance.UNAVAILABLE || provenance == DataProvenance.STALE) {
            return false;
        }
        return validationService.isValidPersonalAccount("GENERIC", username, username);
    }
}
