package com.projectx.backend.persistence.service;

import com.projectx.backend.persistence.entity.ActivityRecord;
import com.projectx.backend.persistence.entity.ContestHistory;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.ActivityRecordRepository;
import com.projectx.backend.persistence.repository.ContestHistoryRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test-jpa")
@Transactional
class ActivityAndContestPersistenceTest {

    @Autowired
    private ActivityPersistenceService activityService;

    @Autowired
    private ContestPersistenceService contestService;

    @Autowired
    private PlatformAccountRepository accountRepo;

    @Autowired
    private ActivityRecordRepository activityRepo;

    @Autowired
    private ContestHistoryRepository contestRepo;

    private PlatformAccount account;

    @BeforeEach
    void setUp() {
        account = accountRepo.save(PlatformAccount.builder()
                .platform("LEETCODE")
                .username("activity_tester")
                .displayName("Activity Tester")
                .active(true)
                .build());
    }

    @Test
    @DisplayName("Should insert new activity records and update changed ones without deleting historical records")
    void testActivityPersistenceAndNonDeletion() {
        LocalDate day1 = LocalDate.of(2026, 11, 20);
        LocalDate day2 = LocalDate.of(2026, 11, 21);

        ActivityRecord r1 = ActivityRecord.builder()
                .account(account)
                .activityDate(day1)
                .activityCount(3)
                .activityType("SUBMISSIONS")
                .source("TEST_CALENDAR")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        ActivityRecord r2 = ActivityRecord.builder()
                .account(account)
                .activityDate(day2)
                .activityCount(5)
                .activityType("SUBMISSIONS")
                .source("TEST_CALENDAR")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        ActivityPersistenceService.ActivityResult initial = activityService.persistActivityRecords(List.of(r1, r2));
        assertEquals(2, initial.inserted());
        assertEquals(0, initial.updated());
        assertEquals(0, initial.skipped());

        // Now incoming observation has an update for day2 (5 -> 7) and a new day3 (2), but omits day1
        LocalDate day3 = LocalDate.of(2026, 11, 22);
        ActivityRecord r2Updated = ActivityRecord.builder()
                .account(account)
                .activityDate(day2)
                .activityCount(7)
                .activityType("SUBMISSIONS")
                .source("TEST_CALENDAR")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        ActivityRecord r3New = ActivityRecord.builder()
                .account(account)
                .activityDate(day3)
                .activityCount(2)
                .activityType("SUBMISSIONS")
                .source("TEST_CALENDAR")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        ActivityPersistenceService.ActivityResult second = activityService.persistActivityRecords(List.of(r2Updated, r3New));
        assertEquals(1, second.inserted(), "day3 must be inserted");
        assertEquals(1, second.updated(), "day2 must be updated");
        assertEquals(0, second.skipped());

        // Verify day1 is NOT deleted
        assertTrue(activityRepo.findByAccountAndActivityDateAndActivityType(account, day1, "SUBMISSIONS").isPresent());
        assertEquals(3, activityRepo.findByAccountAndActivityDateAndActivityType(account, day1, "SUBMISSIONS").get().getActivityCount());

        // Verify day2 count is updated
        assertEquals(7, activityRepo.findByAccountAndActivityDateAndActivityType(account, day2, "SUBMISSIONS").get().getActivityCount());

        // Total records for account must be 3
        List<ActivityRecord> all = activityRepo.findByAccountOrderByActivityDateAsc(account);
        assertEquals(3, all.size());
    }

    @Test
    @DisplayName("Should skip unchanged activity records (deduplication)")
    void testActivityDeduplicationSkip() {
        LocalDate day = LocalDate.of(2026, 11, 25);
        ActivityRecord r = ActivityRecord.builder()
                .account(account)
                .activityDate(day)
                .activityCount(4)
                .activityType("SUBMISSIONS")
                .source("TEST_CALENDAR")
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        activityService.persistActivityRecords(List.of(r));

        // Re-send identical record
        ActivityPersistenceService.ActivityResult dup = activityService.persistActivityRecords(List.of(r));
        assertEquals(0, dup.inserted());
        assertEquals(0, dup.updated());
        assertEquals(1, dup.skipped());
    }

    @Test
    @DisplayName("Should upsert and deduplicate contest history records")
    void testContestHistoryUpsertAndDeduplication() {
        ContestHistory c1 = ContestHistory.builder()
                .account(account)
                .contestCode("START100")
                .contestName("Starters 100")
                .contestDate(LocalDate.of(2026, 10, 15))
                .contestRank(450)
                .ratingAfter(1550.0)
                .ratingChange(25.0)
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        ContestPersistenceService.ContestResult res1 = contestService.persistContests(List.of(c1));
        assertEquals(1, res1.inserted());
        assertEquals(0, res1.updated());
        assertEquals(0, res1.skipped());

        // Re-send identical contest
        ContestPersistenceService.ContestResult resDup = contestService.persistContests(List.of(c1));
        assertEquals(0, resDup.inserted());
        assertEquals(0, resDup.updated());
        assertEquals(1, resDup.skipped());

        // Re-send updated rank and rating
        ContestHistory c1Updated = ContestHistory.builder()
                .account(account)
                .contestCode("START100")
                .contestRank(440)
                .ratingAfter(1560.0)
                .ratingChange(35.0)
                .provenance("LIVE")
                .observedAt(Instant.now())
                .build();

        ContestPersistenceService.ContestResult resUpdate = contestService.persistContests(List.of(c1Updated));
        assertEquals(0, resUpdate.inserted());
        assertEquals(1, resUpdate.updated());
        assertEquals(0, resUpdate.skipped());

        ContestHistory saved = contestRepo.findByAccountAndContestCode(account, "START100").orElseThrow();
        assertEquals(440, saved.getContestRank());
        assertEquals(1560.0, saved.getRatingAfter());
    }
}
