package com.projectx.backend.migration.service;

import com.projectx.backend.dto.CodeChefRatingHistory;
import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.dto.GeeksForGeeksStats;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.migration.dto.AccountMigrationSummary;
import com.projectx.backend.migration.dto.MigrationReport;
import com.projectx.backend.migration.mapper.ActivityRecordMapper;
import com.projectx.backend.migration.mapper.ContestHistoryMapper;
import com.projectx.backend.migration.mapper.DailySnapshotMapper;
import com.projectx.backend.migration.mapper.PlatformAccountMapper;
import com.projectx.backend.persistence.entity.*;
import com.projectx.backend.persistence.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;

/**
 * Service for migrating legacy personal JSON configuration, statistics, activity,
 * and contest records into the MySQL relational database.
 * Supports transactional execution, dry-run mode, and idempotent repeated runs.
 */
@Slf4j
@Service
@org.springframework.context.annotation.Profile({"mysql", "test-jpa"})
public class LegacyJsonMigrationService {

    private final PlatformAccountRepository accountRepo;
    private final DailySnapshotRepository snapshotRepo;
    private final ActivityRecordRepository activityRepo;
    private final ContestHistoryRepository contestRepo;
    private final SyncLogRepository syncLogRepo;

    private final PlatformAccountMapper accountMapper;
    private final DailySnapshotMapper snapshotMapper;
    private final ActivityRecordMapper activityMapper;
    private final ContestHistoryMapper contestMapper;
    private final MigrationValidationService validationService;
    private final ObjectMapper objectMapper;

    private final Path dataDirPath;

    @Autowired
    public LegacyJsonMigrationService(
            PlatformAccountRepository accountRepo,
            DailySnapshotRepository snapshotRepo,
            ActivityRecordRepository activityRepo,
            ContestHistoryRepository contestRepo,
            SyncLogRepository syncLogRepo,
            PlatformAccountMapper accountMapper,
            DailySnapshotMapper snapshotMapper,
            ActivityRecordMapper activityMapper,
            ContestHistoryMapper contestMapper,
            MigrationValidationService validationService,
            ObjectMapper objectMapper,
            @Value("${projectx.data.dir:data}") String dataDirStr) {
        this.accountRepo = accountRepo;
        this.snapshotRepo = snapshotRepo;
        this.activityRepo = activityRepo;
        this.contestRepo = contestRepo;
        this.syncLogRepo = syncLogRepo;
        this.accountMapper = accountMapper;
        this.snapshotMapper = snapshotMapper;
        this.activityMapper = activityMapper;
        this.contestMapper = contestMapper;
        this.validationService = validationService;
        this.objectMapper = objectMapper;
        this.dataDirPath = Paths.get(dataDirStr);
    }

    /**
     * Executes the data migration either in dry-run mode or apply mode.
     */
    @Transactional
    public MigrationReport executeMigration(boolean dryRun) {
        long startTimeMs = System.currentTimeMillis();
        Instant executedAt = Instant.now();
        log.info("Starting legacy JSON data migration (dryRun={}) from directory: {}", dryRun, dataDirPath.toAbsolutePath());

        MigrationReport report = MigrationReport.builder()
                .dryRun(dryRun)
                .successful(true)
                .executedAt(executedAt)
                .build();

        List<String> platforms = List.of("LEETCODE", "GEEKSFORGEEKS", "CODECHEF");

        for (String platform : platforms) {
            AccountMigrationSummary summary = processPlatform(platform, dryRun, report);
            report.getAccountSummaries().add(summary);
            report.setTotalAccountsProcessed(report.getTotalAccountsProcessed() + 1);

            report.setTotalAccountsInserted(report.getTotalAccountsInserted() + (summary.isAccountInserted() ? 1 : 0));
            report.setTotalAccountsUpdated(report.getTotalAccountsUpdated() + (summary.isAccountUpdated() ? 1 : 0));

            report.setTotalSnapshotsProcessed(report.getTotalSnapshotsProcessed() + summary.getSnapshotsInserted() + summary.getSnapshotsUpdated() + summary.getSnapshotsSkipped());
            report.setTotalSnapshotsInserted(report.getTotalSnapshotsInserted() + summary.getSnapshotsInserted());
            report.setTotalSnapshotsUpdated(report.getTotalSnapshotsUpdated() + summary.getSnapshotsUpdated());
            report.setTotalSnapshotsSkipped(report.getTotalSnapshotsSkipped() + summary.getSnapshotsSkipped());

            report.setTotalActivityProcessed(report.getTotalActivityProcessed() + summary.getActivityInserted() + summary.getActivityUpdated() + summary.getActivitySkipped());
            report.setTotalActivityInserted(report.getTotalActivityInserted() + summary.getActivityInserted());
            report.setTotalActivityUpdated(report.getTotalActivityUpdated() + summary.getActivityUpdated());
            report.setTotalActivitySkipped(report.getTotalActivitySkipped() + summary.getActivitySkipped());

            report.setTotalContestsProcessed(report.getTotalContestsProcessed() + summary.getContestsInserted() + summary.getContestsUpdated() + summary.getContestsSkipped());
            report.setTotalContestsInserted(report.getTotalContestsInserted() + summary.getContestsInserted());
            report.setTotalContestsUpdated(report.getTotalContestsUpdated() + summary.getContestsUpdated());
            report.setTotalContestsSkipped(report.getTotalContestsSkipped() + summary.getContestsSkipped());
        }

        long durationMs = System.currentTimeMillis() - startTimeMs;
        report.setDurationMs(durationMs);

        String modeStr = dryRun ? "Dry-run validation" : "Database migration";
        report.setStatusMessage(String.format("%s completed in %d ms with %d accounts, %d snapshots, %d activity records.",
                modeStr, durationMs,
                report.getTotalAccountsInserted() + report.getTotalAccountsUpdated(),
                report.getTotalSnapshotsInserted() + report.getTotalSnapshotsUpdated(),
                report.getTotalActivityInserted() + report.getTotalActivityUpdated()));

        // Log audit event if in apply mode
        if (!dryRun) {
            recordAuditLog(executedAt, durationMs, report.getStatusMessage());
        }

        log.info("Migration completed: {}", report.getStatusMessage());
        return report;
    }

    private AccountMigrationSummary processPlatform(String platform, boolean dryRun, MigrationReport report) {
        File configFile = resolveConfigFile(platform);
        File cacheFile = resolveCacheFile(platform);

        AccountMigrationSummary summary = AccountMigrationSummary.builder()
                .platform(platform)
                .build();

        if (!configFile.exists()) {
            summary.getNotes().add("Configuration file " + configFile.getName() + " does not exist. Skipped.");
            return summary;
        }

        String configuredUsername = readConfiguredUsername(configFile);
        summary.setUsername(configuredUsername);

        if (configuredUsername == null || configuredUsername.trim().isEmpty()) {
            summary.getNotes().add("No configured username found in " + configFile.getName());
            return summary;
        }

        if (!cacheFile.exists()) {
            summary.getNotes().add("Cache file " + cacheFile.getName() + " does not exist. Profile skipped.");
            return summary;
        }

        try {
            switch (platform) {
                case "LEETCODE" -> processLeetCode(configFile, cacheFile, configuredUsername, dryRun, summary, report);
                case "GEEKSFORGEEKS" -> processGeeksForGeeks(configFile, cacheFile, configuredUsername, dryRun, summary, report);
                case "CODECHEF" -> processCodeChef(configFile, cacheFile, configuredUsername, dryRun, summary, report);
            }
        } catch (Exception e) {
            log.error("Error migrating platform {}: {}", platform, e.getMessage(), e);
            summary.setValid(false);
            summary.getNotes().add("Error during processing: " + e.getMessage());
            report.getValidationErrors().add(platform + ": " + e.getMessage());
            report.setSuccessful(false);
        }

        return summary;
    }

    private void processLeetCode(File configFile, File cacheFile, String configuredUsername,
                                 boolean dryRun, AccountMigrationSummary summary, MigrationReport report) throws IOException {
        LeetCodeStats stats = objectMapper.readValue(cacheFile, LeetCodeStats.class);

        if (!validationService.isValidPersonalAccount("LEETCODE", configuredUsername, stats.getUsername())) {
            summary.getNotes().add("Username validation rejected: " + configuredUsername);
            return;
        }

        if (!validationService.isValidObservation(stats.getLastRetrieved(), stats.getProvenance())) {
            summary.getNotes().add("Observation rejected: invalid timestamp or provenance for " + configuredUsername);
            return;
        }

        summary.setValid(true);
        PlatformAccount candidateAccount = accountMapper.toEntity("LEETCODE", configuredUsername,
                configuredUsername, stats.getProfileUrl(), stats.getAvatarUrl(), null, null);

        PlatformAccount account = syncAccount(candidateAccount, dryRun, summary);

        // Daily Snapshot
        DailySnapshot snapshot = snapshotMapper.mapLeetCode(account, stats);
        if (snapshot != null) {
            syncSnapshot(snapshot, dryRun, summary);
        } else {
            summary.getNotes().add("Could not derive daily snapshot from LeetCode cache");
        }

        // Activity Calendar
        if (stats.getSubmissionCalendar() != null && !stats.getSubmissionCalendar().isEmpty()) {
            Instant obsAt = snapshot != null ? snapshot.getObservedAt() : Instant.now();
            List<ActivityRecord> records = activityMapper.mapSubmissionCalendar(account, stats.getSubmissionCalendar(), obsAt, "LEETCODE");
            syncActivity(records, dryRun, summary);
        }
    }

    private void processGeeksForGeeks(File configFile, File cacheFile, String configuredUsername,
                                      boolean dryRun, AccountMigrationSummary summary, MigrationReport report) throws IOException {
        GeeksForGeeksStats stats = objectMapper.readValue(cacheFile, GeeksForGeeksStats.class);

        if (!validationService.isValidPersonalAccount("GEEKSFORGEEKS", configuredUsername, stats.getUsername())) {
            summary.getNotes().add("Username validation rejected: " + configuredUsername);
            return;
        }

        if (!validationService.isValidObservation(stats.getLastRetrieved(), stats.getProvenance())) {
            summary.getNotes().add("Observation rejected: invalid timestamp or provenance for " + configuredUsername);
            return;
        }

        summary.setValid(true);
        PlatformAccount candidateAccount = accountMapper.toEntity("GEEKSFORGEEKS", configuredUsername,
                stats.getDisplayName(), stats.getProfileUrl(), stats.getAvatarUrl(), null, stats.getInstitution());

        PlatformAccount account = syncAccount(candidateAccount, dryRun, summary);

        // Daily Snapshot
        DailySnapshot snapshot = snapshotMapper.mapGeeksForGeeks(account, stats);
        if (snapshot != null) {
            syncSnapshot(snapshot, dryRun, summary);
        }

        // Activity Calendar
        if (stats.getSubmissionCalendar() != null && !stats.getSubmissionCalendar().isEmpty()) {
            Instant obsAt = snapshot != null ? snapshot.getObservedAt() : Instant.now();
            List<ActivityRecord> records = activityMapper.mapSubmissionCalendar(account, stats.getSubmissionCalendar(), obsAt, "GEEKSFORGEEKS");
            syncActivity(records, dryRun, summary);
        }
    }

    private void processCodeChef(File configFile, File cacheFile, String configuredUsername,
                                 boolean dryRun, AccountMigrationSummary summary, MigrationReport report) throws IOException {
        CodeChefStats stats = objectMapper.readValue(cacheFile, CodeChefStats.class);

        if (!validationService.isValidPersonalAccount("CODECHEF", configuredUsername, stats.getUsername())) {
            summary.getNotes().add("Username validation rejected: " + configuredUsername);
            return;
        }

        if (!validationService.isValidObservation(stats.getLastRetrieved(), stats.getProvenance())) {
            summary.getNotes().add("Observation rejected: invalid timestamp or provenance for " + configuredUsername);
            return;
        }

        summary.setValid(true);
        PlatformAccount candidateAccount = accountMapper.toEntity("CODECHEF", configuredUsername,
                stats.getDisplayName(), stats.getProfileUrl(), stats.getAvatarUrl(), stats.getCountry(), stats.getInstitution());

        PlatformAccount account = syncAccount(candidateAccount, dryRun, summary);

        // Daily Snapshot
        DailySnapshot snapshot = snapshotMapper.mapCodeChef(account, stats);
        if (snapshot != null) {
            syncSnapshot(snapshot, dryRun, summary);
        }

        // Activity Calendar
        if (stats.getSubmissionCalendar() != null && !stats.getSubmissionCalendar().isEmpty()) {
            Instant obsAt = snapshot != null ? snapshot.getObservedAt() : Instant.now();
            List<ActivityRecord> records = activityMapper.mapSubmissionCalendar(account, stats.getSubmissionCalendar(), obsAt, "CODECHEF");
            syncActivity(records, dryRun, summary);
        }

        // Contest Participation History
        if (stats.getRatingHistory() != null && !stats.getRatingHistory().isEmpty()) {
            Instant obsAt = snapshot != null ? snapshot.getObservedAt() : Instant.now();
            for (CodeChefRatingHistory rh : stats.getRatingHistory()) {
                ContestHistory ch = contestMapper.mapCodeChefRatingHistory(account, rh, obsAt);
                if (ch != null) {
                    syncContest(ch, dryRun, summary);
                }
            }
        }
    }

    private PlatformAccount syncAccount(PlatformAccount candidate, boolean dryRun, AccountMigrationSummary summary) {
        Optional<PlatformAccount> existingOpt = accountRepo.findByPlatformAndUsername(candidate.getPlatform(), candidate.getUsername());

        if (existingOpt.isPresent()) {
            PlatformAccount existing = existingOpt.get();
            boolean changed = false;

            if (candidate.getDisplayName() != null && !candidate.getDisplayName().equals(existing.getDisplayName())) {
                existing.setDisplayName(candidate.getDisplayName());
                changed = true;
            }
            if (candidate.getAvatarUrl() != null && !candidate.getAvatarUrl().equals(existing.getAvatarUrl())) {
                existing.setAvatarUrl(candidate.getAvatarUrl());
                changed = true;
            }
            if (candidate.getProfileUrl() != null && !candidate.getProfileUrl().equals(existing.getProfileUrl())) {
                existing.setProfileUrl(candidate.getProfileUrl());
                changed = true;
            }
            if (candidate.getCountry() != null && !candidate.getCountry().equals(existing.getCountry())) {
                existing.setCountry(candidate.getCountry());
                changed = true;
            }
            if (candidate.getInstitution() != null && !candidate.getInstitution().equals(existing.getInstitution())) {
                existing.setInstitution(candidate.getInstitution());
                changed = true;
            }

            if (!existing.isActive()) {
                existing.setActive(true);
                changed = true;
            }

            summary.setAccountUpdated(changed);
            if (changed && !dryRun) {
                return accountRepo.save(existing);
            }
            return existing;
        } else {
            summary.setAccountInserted(true);
            if (!dryRun) {
                return accountRepo.save(candidate);
            }
            return candidate;
        }
    }

    private void syncSnapshot(DailySnapshot candidate, boolean dryRun, AccountMigrationSummary summary) {
        Optional<DailySnapshot> existingOpt = (candidate.getAccount() != null && candidate.getAccount().getId() != null)
                ? snapshotRepo.findByAccountAndSnapshotDate(candidate.getAccount(), candidate.getSnapshotDate())
                : Optional.empty();

        if (existingOpt.isPresent()) {
            DailySnapshot existing = existingOpt.get();
            // Deterministic latest-valid-observation policy (second-precision comparison prevents nanosecond rounding mismatches)
            Instant candidateSec = candidate.getObservedAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
            Instant existingSec = existing.getObservedAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);

            if (candidateSec.isAfter(existingSec)) {
                copySnapshotMetrics(candidate, existing);
                summary.setSnapshotsUpdated(summary.getSnapshotsUpdated() + 1);
                if (!dryRun) {
                    snapshotRepo.save(existing);
                }
            } else {
                summary.setSnapshotsSkipped(summary.getSnapshotsSkipped() + 1);
                summary.getNotes().add("Snapshot for " + candidate.getSnapshotDate() + " skipped (existing is newer or equal)");
            }
        } else {
            summary.setSnapshotsInserted(summary.getSnapshotsInserted() + 1);
            if (!dryRun) {
                snapshotRepo.save(candidate);
            }
        }
    }

    private void copySnapshotMetrics(DailySnapshot src, DailySnapshot dest) {
        dest.setTotalSolved(src.getTotalSolved());
        dest.setEasySolved(src.getEasySolved());
        dest.setMediumSolved(src.getMediumSolved());
        dest.setHardSolved(src.getHardSolved());
        dest.setBasicSolved(src.getBasicSolved());
        dest.setSchoolSolved(src.getSchoolSolved());
        dest.setCodingScore(src.getCodingScore());
        dest.setMonthlyScore(src.getMonthlyScore());
        dest.setContestRating(src.getContestRating());
        dest.setHighestRating(src.getHighestRating());
        dest.setGlobalRank(src.getGlobalRank());
        dest.setCountryRank(src.getCountryRank());
        dest.setInstituteRank(src.getInstituteRank());
        dest.setStars(src.getStars());
        dest.setDivision(src.getDivision());
        dest.setAcceptedSubmissions(src.getAcceptedSubmissions());
        dest.setTotalSubmissions(src.getTotalSubmissions());
        dest.setAcceptanceRate(src.getAcceptanceRate());
        dest.setCurrentStreak(src.getCurrentStreak());
        dest.setMaxStreak(src.getMaxStreak());
        dest.setTotalActiveDays(src.getTotalActiveDays());
        dest.setProvenance(src.getProvenance());
        dest.setMigrationOrigin(src.getMigrationOrigin());
        dest.setObservedAt(src.getObservedAt());
    }

    private void syncActivity(List<ActivityRecord> candidates, boolean dryRun, AccountMigrationSummary summary) {
        for (ActivityRecord cand : candidates) {
            Optional<ActivityRecord> existingOpt = (cand.getAccount() != null && cand.getAccount().getId() != null)
                    ? activityRepo.findByAccountAndActivityDateAndActivityType(cand.getAccount(), cand.getActivityDate(), cand.getActivityType())
                    : Optional.empty();

            if (existingOpt.isPresent()) {
                ActivityRecord existing = existingOpt.get();
                if (existing.getActivityCount() != cand.getActivityCount()) {
                    existing.setActivityCount(cand.getActivityCount());
                    existing.setObservedAt(cand.getObservedAt());
                    summary.setActivityUpdated(summary.getActivityUpdated() + 1);
                    if (!dryRun) {
                        activityRepo.save(existing);
                    }
                } else {
                    summary.setActivitySkipped(summary.getActivitySkipped() + 1);
                }
            } else {
                summary.setActivityInserted(summary.getActivityInserted() + 1);
                if (!dryRun) {
                    activityRepo.save(cand);
                }
            }
        }
    }

    private void syncContest(ContestHistory candidate, boolean dryRun, AccountMigrationSummary summary) {
        Optional<ContestHistory> existingOpt = (candidate.getAccount() != null && candidate.getAccount().getId() != null)
                ? contestRepo.findByAccountAndContestCode(candidate.getAccount(), candidate.getContestCode())
                : Optional.empty();

        if (existingOpt.isPresent()) {
            summary.setContestsSkipped(summary.getContestsSkipped() + 1);
        } else {
            summary.setContestsInserted(summary.getContestsInserted() + 1);
            if (!dryRun) {
                contestRepo.save(candidate);
            }
        }
    }

    private void recordAuditLog(Instant startedAt, long durationMs, String message) {
        try {
            SyncLog auditLog = SyncLog.builder()
                    .platform("ALL")
                    .syncStatus("SUCCESS")
                    .eventType("MIGRATION")
                    .providerUsed("LEGACY_JSON_MIGRATION")
                    .startedAt(startedAt)
                    .completedAt(Instant.now())
                    .durationMs(durationMs)
                    .message(message)
                    .errorMessage(null)
                    .build();
            syncLogRepo.save(auditLog);
        } catch (Exception e) {
            log.warn("Failed to record migration audit log: {}", e.getMessage());
        }
    }

    private File resolveConfigFile(String platform) {
        if ("GEEKSFORGEEKS".equalsIgnoreCase(platform)) {
            File f = dataDirPath.resolve("gfg-config.json").toFile();
            if (f.exists()) return f;
            return dataDirPath.resolve("geeksforgeeks-config.json").toFile();
        }
        return dataDirPath.resolve(platform.toLowerCase() + "-config.json").toFile();
    }

    private File resolveCacheFile(String platform) {
        if ("GEEKSFORGEEKS".equalsIgnoreCase(platform)) {
            File f = dataDirPath.resolve("gfg-cache.json").toFile();
            if (f.exists()) return f;
            return dataDirPath.resolve("geeksforgeeks-cache.json").toFile();
        }
        return dataDirPath.resolve(platform.toLowerCase() + "-cache.json").toFile();
    }

    private String readConfiguredUsername(File configFile) {
        try {
            JsonNode node = objectMapper.readTree(configFile);
            if (node.hasNonNull("username")) {
                return node.get("username").asText().trim();
            }
        } catch (Exception e) {
            log.warn("Failed to read configured username from {}: {}", configFile.getName(), e.getMessage());
        }
        return null;
    }
}
