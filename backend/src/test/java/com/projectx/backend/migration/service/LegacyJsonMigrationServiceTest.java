package com.projectx.backend.migration.service;

import com.projectx.backend.migration.dto.MigrationReport;
import com.projectx.backend.migration.mapper.ActivityRecordMapper;
import com.projectx.backend.migration.mapper.ContestHistoryMapper;
import com.projectx.backend.migration.mapper.DailySnapshotMapper;
import com.projectx.backend.migration.mapper.PlatformAccountMapper;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class LegacyJsonMigrationServiceTest {

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private DailySnapshotRepository snapshotRepo;

    @Autowired
    private ActivityRecordRepository activityRepo;

    @Autowired
    private ContestHistoryRepository contestRepo;

    @Autowired
    private SyncLogRepository syncLogRepo;

    @Autowired
    private PlatformAccountMapper accountMapper;

    @Autowired
    private DailySnapshotMapper snapshotMapper;

    @Autowired
    private ActivityRecordMapper activityMapper;

    @Autowired
    private ContestHistoryMapper contestMapper;

    @Autowired
    private MigrationValidationService validationService;

    @Autowired
    private ObjectMapper objectMapper;

    @TempDir
    Path tempDir;

    private LegacyJsonMigrationService migrationService;

    @BeforeEach
    void setUp() throws IOException {
        createSampleJsonFixtures(tempDir);
        migrationService = new LegacyJsonMigrationService(
                accountRepo, snapshotRepo, activityRepo, contestRepo, syncLogRepo,
                accountMapper, snapshotMapper, activityMapper, contestMapper,
                validationService, objectMapper, tempDir.toString()
        );
    }

    @Test
    @DisplayName("Dry-run calculates proposed records but writes 0 rows to database")
    void testDryRunDoesNotWrite() {
        MigrationReport report = migrationService.executeMigration(true);

        assertTrue(report.isDryRun());
        assertTrue(report.isSuccessful());
        assertEquals(3, report.getTotalAccountsProcessed());
        assertEquals(3, report.getTotalAccountsInserted());
        assertEquals(3, report.getTotalSnapshotsInserted());
        assertTrue(report.getTotalActivityInserted() > 0);

        // Verify zero records were written
        assertEquals(0, accountRepo.count(), "Dry-run must not insert accounts");
        assertEquals(0, snapshotRepo.count(), "Dry-run must not insert snapshots");
        assertEquals(0, activityRepo.count(), "Dry-run must not insert activity");
        assertEquals(0, syncLogRepo.count(), "Dry-run must not insert audit logs");
    }

    @Test
    @DisplayName("Apply migration safely inserts accounts, snapshots, and activity")
    void testApplyMigration() {
        MigrationReport report = migrationService.executeMigration(false);

        assertFalse(report.isDryRun());
        assertTrue(report.isSuccessful());
        assertEquals(3, accountRepo.count());
        assertEquals(3, snapshotRepo.count());
        assertTrue(activityRepo.count() >= 5);
        assertEquals(1, syncLogRepo.count(), "One audit record must be logged");

        // Verify accounts
        Optional<PlatformAccount> lcAcc = accountRepo.findByPlatformAndUsername("LEETCODE", "coder_lc");
        assertTrue(lcAcc.isPresent());
        assertTrue(lcAcc.get().isActive());

        Optional<PlatformAccount> gfgAcc = accountRepo.findByPlatformAndUsername("GEEKSFORGEEKS", "coder_gfg");
        assertTrue(gfgAcc.isPresent());

        Optional<PlatformAccount> chefAcc = accountRepo.findByPlatformAndUsername("CODECHEF", "coder_cc");
        assertTrue(chefAcc.isPresent());

        // Verify LeetCode snapshot
        Optional<DailySnapshot> lcSnap = snapshotRepo.findByAccountAndSnapshotDate(lcAcc.get(), LocalDate.of(2026, 11, 27));
        assertTrue(lcSnap.isPresent());
        assertEquals(337, lcSnap.get().getTotalSolved());
        assertEquals(222, lcSnap.get().getEasySolved());
        assertEquals(1368.9, lcSnap.get().getContestRating());

        // Verify CodeChef unrated snapshot preserves nulls
        Optional<DailySnapshot> chefSnap = snapshotRepo.findByAccountAndSnapshotDate(chefAcc.get(), LocalDate.of(2026, 11, 27));
        assertTrue(chefSnap.isPresent());
        assertEquals(1, chefSnap.get().getTotalSolved());
        assertNull(chefSnap.get().getContestRating(), "Rating must remain null");
        assertNull(chefSnap.get().getStars(), "Stars must remain null");
        assertNull(chefSnap.get().getDivision(), "Division must remain null");
    }

    @Test
    @DisplayName("Repeated migration is strictly idempotent with zero duplicates")
    void testRepeatedMigrationIdempotence() {
        // Run 1: initial migration
        MigrationReport run1 = migrationService.executeMigration(false);
        assertTrue(run1.isSuccessful());
        long accounts1 = accountRepo.count();
        long snapshots1 = snapshotRepo.count();
        long activity1 = activityRepo.count();

        // Run 2: repeated migration
        MigrationReport run2 = migrationService.executeMigration(false);
        assertTrue(run2.isSuccessful());
        assertEquals(0, run2.getTotalAccountsInserted(), "No new accounts should be inserted");
        assertEquals(0, run2.getTotalSnapshotsInserted(), "No new snapshots should be inserted");
        assertEquals(0, run2.getTotalActivityInserted(), "No new activity should be inserted");

        // Verify database counts remain identical
        assertEquals(accounts1, accountRepo.count(), "Account count must not change");
        assertEquals(snapshots1, snapshotRepo.count(), "Snapshot count must not change");
        assertEquals(activity1, activityRepo.count(), "Activity count must not change");
    }

    private void createSampleJsonFixtures(Path dir) throws IOException {
        // LeetCode config & cache
        Files.writeString(dir.resolve("leetcode-config.json"),
                "{\"username\": \"coder_lc\", \"lastUpdated\": \"2026-11-25T03:47:29.061966700Z\"}");
        Files.writeString(dir.resolve("leetcode-cache.json"),
                "{\"username\": \"coder_lc\", \"solved\": 337, \"easySolved\": 222, \"mediumSolved\": 106, \"hardSolved\": 9, " +
                        "\"acceptedSubmissions\": 551, \"totalSubmissions\": 784, \"acceptanceRate\": 70.28, " +
                        "\"contestRating\": 1368.9, \"contestGlobalRanking\": 801951, \"streak\": 0, \"maxStreak\": 104, \"totalActiveDays\": 178, " +
                        "\"profileUrl\": \"https://leetcode.com/coder_lc\", \"provenance\": \"LIVE\", " +
                        "\"lastRetrieved\": \"2026-11-27T13:05:20.631661500Z\", " +
                        "\"submissionCalendar\": {\"1769817600\": 5, \"1769904000\": 8}}");

        // GFG config & cache
        Files.writeString(dir.resolve("geeksforgeeks-config.json"),
                "{\"username\": \"coder_gfg\", \"lastUpdated\": \"2026-11-25T03:50:33.966759200Z\"}");
        Files.writeString(dir.resolve("geeksforgeeks-cache.json"),
                "{\"username\": \"coder_gfg\", \"displayName\": \"Sample Coder\", \"solved\": 3, \"basicSolved\": 2, \"easySolved\": 1, " +
                        "\"score\": 4, \"practicePoints\": 4, \"currentStreak\": 1, \"maxStreak\": 2, \"totalActiveDays\": 3, \"totalSubmissions\": 3, " +
                        "\"profileUrl\": \"https://www.geeksforgeeks.org/user/coder_gfg/\", \"provenance\": \"LIVE\", " +
                        "\"lastRetrieved\": \"2026-11-27T13:05:25.751456200Z\", " +
                        "\"submissionCalendar\": {\"2026-11-24\": 1, \"2026-11-25\": 1, \"2026-11-27\": 1}}");

        // CodeChef config & cache
        Files.writeString(dir.resolve("codechef-config.json"),
                "{\"username\": \"coder_cc\", \"lastUpdated\": \"2026-11-27T08:37:51.489649700Z\"}");
        Files.writeString(dir.resolve("codechef-cache.json"),
                "{\"username\": \"coder_cc\", \"displayName\": \"Coder CC\", \"country\": \"India\", \"solved\": 1, \"practiceSolved\": 1, " +
                        "\"rating\": null, \"stars\": null, \"division\": null, \"currentStreak\": 0, \"maxStreak\": 1, \"totalActiveDays\": 1, \"totalSubmissions\": 1, " +
                        "\"profileUrl\": \"https://www.codechef.com/users/coder_cc\", \"provenance\": \"LIVE\", " +
                        "\"lastRetrieved\": \"2026-11-27T10:55:27.686924200Z\", " +
                        "\"submissionCalendar\": {\"2026-03-03\": 1}}");
    }
}
