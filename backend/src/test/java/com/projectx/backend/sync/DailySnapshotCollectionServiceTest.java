package com.projectx.backend.sync;

import com.projectx.backend.dto.LeetCodeConfig;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.entity.PlatformAccount;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.repository.PlatformAccountRepository;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import com.projectx.backend.service.CodeChefService;
import com.projectx.backend.service.GeeksForGeeksService;
import com.projectx.backend.service.LeetCodeService;
import com.projectx.backend.sync.config.DailySnapshotPolicy;
import com.projectx.backend.sync.config.PlatformScheduleSettings;
import com.projectx.backend.sync.config.SynchronizationSettings;
import com.projectx.backend.sync.dto.DailySnapshotStatusResponse;
import com.projectx.backend.sync.dto.PlatformSnapshotCoverageDto;
import com.projectx.backend.sync.model.PlatformRetryState;
import com.projectx.backend.sync.model.SynchronizationFailureCategory;
import com.projectx.backend.sync.service.DailySnapshotCollectionService;
import com.projectx.backend.sync.service.SynchronizationRuntimeStateService;
import com.projectx.backend.sync.service.SynchronizationSettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DailySnapshotCollectionServiceTest {

    private SynchronizationSettingsService settingsService;
    private SynchronizationRuntimeStateService runtimeStateService;
    private LeetCodeService leetCodeService;
    private GeeksForGeeksService geeksForGeeksService;
    private CodeChefService codeChefService;
    private DailySnapshotRepository snapshotRepository;
    private PlatformAccountRepository accountRepository;
    private PlatformPersistenceService persistenceService;

    private ZoneId istZone;
    private Clock fixedClock;
    private Instant baseInstant; // 2026-11-29 20:30:00 IST (15:00:00 UTC)

    private DailySnapshotCollectionService service;

    @BeforeEach
    void setUp() {
        settingsService = mock(SynchronizationSettingsService.class);
        runtimeStateService = mock(SynchronizationRuntimeStateService.class);
        leetCodeService = mock(LeetCodeService.class);
        geeksForGeeksService = mock(GeeksForGeeksService.class);
        codeChefService = mock(CodeChefService.class);
        snapshotRepository = mock(DailySnapshotRepository.class);
        accountRepository = mock(PlatformAccountRepository.class);
        persistenceService = mock(PlatformPersistenceService.class);

        istZone = ZoneId.of("Asia/Kolkata");
        // 2026-11-29 20:30:00 IST = 2026-11-29 15:00:00 UTC
        baseInstant = Instant.parse("2026-11-29T15:00:00Z");
        fixedClock = Clock.fixed(baseInstant, ZoneOffset.UTC);

        service = new DailySnapshotCollectionService(
                settingsService,
                runtimeStateService,
                leetCodeService,
                geeksForGeeksService,
                codeChefService,
                fixedClock,
                snapshotRepository,
                accountRepository,
                persistenceService
        );

        // Standard LeetCode configured mock
        LeetCodeConfig lcCfg = new LeetCodeConfig();
        lcCfg.setUsername("coder_lc");
        lcCfg.setConfigured(true);
        when(leetCodeService.getConfig()).thenReturn(lcCfg);
    }

    @Test
    @DisplayName("isSnapshotCapturedToday detects existing snapshot on current IST date")
    void testIsSnapshotCapturedTodayWhenExists() {
        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        LocalDate todayIst = LocalDate.of(2026, 11, 29);

        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, todayIst)).thenReturn(true);

        boolean captured = service.isSnapshotCapturedToday("LEETCODE");
        assertTrue(captured, "Must return true when database snapshot exists for today's IST date");
    }

    @Test
    @DisplayName("isSnapshotCapturedToday returns false when snapshot is missing for today's IST date")
    void testIsSnapshotCapturedTodayWhenMissing() {
        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        LocalDate todayIst = LocalDate.of(2026, 11, 29);

        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, todayIst)).thenReturn(false);

        boolean captured = service.isSnapshotCapturedToday("LEETCODE");
        assertFalse(captured, "Must return false when database snapshot does not exist for today's IST date");
    }

    @Test
    @DisplayName("isDailySnapshotDue returns false if already captured today (prevents redundant requests)")
    void testIsDailySnapshotDueWhenAlreadyCaptured() {
        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        LocalDate todayIst = LocalDate.of(2026, 11, 29);
        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, todayIst)).thenReturn(true);

        SynchronizationSettings settings = SynchronizationSettings.builder()
                .globalEnabled(true)
                .dailySnapshotPolicy(DailySnapshotPolicy.builder().enabled(true).preferredTime("20:00").build())
                .build();
        settings.getPlatforms().put("LEETCODE", PlatformScheduleSettings.builder().enabled(true).intervalMinutes(60).build());

        boolean due = service.isDailySnapshotDue("LEETCODE", settings, baseInstant);
        assertFalse(due, "Must NOT be due if snapshot is already captured today");
    }

    @Test
    @DisplayName("isDailySnapshotDue returns true after preferred time when snapshot is not yet captured")
    void testIsDailySnapshotDueAfterPreferredTime() {
        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        LocalDate todayIst = LocalDate.of(2026, 11, 29);
        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, todayIst)).thenReturn(false);

        SynchronizationSettings settings = SynchronizationSettings.builder()
                .globalEnabled(true)
                .dailySnapshotPolicy(DailySnapshotPolicy.builder().enabled(true).preferredTime("20:00").build())
                .build();
        settings.getPlatforms().put("LEETCODE", PlatformScheduleSettings.builder().enabled(true).intervalMinutes(60).build());

        // baseInstant is 20:30 IST, which is after 20:00 preferred time
        boolean due = service.isDailySnapshotDue("LEETCODE", settings, baseInstant);
        assertTrue(due, "Must be due when past preferred collection time and snapshot not yet captured");
    }

    @Test
    @DisplayName("isDailySnapshotDue returns false before preferred collection time")
    void testIsDailySnapshotDueBeforePreferredTime() {
        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        LocalDate todayIst = LocalDate.of(2026, 11, 29);
        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, todayIst)).thenReturn(false);

        SynchronizationSettings settings = SynchronizationSettings.builder()
                .globalEnabled(true)
                .dailySnapshotPolicy(DailySnapshotPolicy.builder().enabled(true).preferredTime("21:00").build())
                .build();
        settings.getPlatforms().put("LEETCODE", PlatformScheduleSettings.builder().enabled(true).intervalMinutes(60).build());

        // baseInstant is 20:30 IST, which is before 21:00 preferred time
        boolean due = service.isDailySnapshotDue("LEETCODE", settings, baseInstant);
        assertFalse(due, "Must NOT be due before preferred collection time arrives");
    }

    @Test
    @DisplayName("isDailySnapshotDue respects active provider cooldown and retry restrictions")
    void testIsDailySnapshotDueBlockedByCooldown() {
        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        LocalDate todayIst = LocalDate.of(2026, 11, 29);
        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, todayIst)).thenReturn(false);

        PlatformRetryState retryState = PlatformRetryState.builder()
                .platform("LEETCODE")
                .cooldownExpiresAt(baseInstant.plus(Duration.ofMinutes(15)))
                .build();
        when(runtimeStateService.getPlatformRetryState("LEETCODE")).thenReturn(retryState);

        SynchronizationSettings settings = SynchronizationSettings.builder()
                .globalEnabled(true)
                .dailySnapshotPolicy(DailySnapshotPolicy.builder().enabled(true).preferredTime("20:00").build())
                .build();
        settings.getPlatforms().put("LEETCODE", PlatformScheduleSettings.builder().enabled(true).intervalMinutes(60).build());

        boolean due = service.isDailySnapshotDue("LEETCODE", settings, baseInstant);
        assertFalse(due, "Must NOT be due while platform is in active provider cooldown");
    }

    @Test
    @DisplayName("IST midnight boundary rollover transitions to next calendar date without gap backfilling")
    void testMidnightBoundaryRollover() {
        // Test time at 23:59:50 IST (18:29:50 UTC) on Nov 29
        Instant beforeMidnight = Instant.parse("2026-11-29T18:29:50Z");
        Clock clock1 = Clock.fixed(beforeMidnight, ZoneOffset.UTC);
        DailySnapshotCollectionService svc1 = new DailySnapshotCollectionService(
                settingsService, runtimeStateService, leetCodeService, geeksForGeeksService, codeChefService,
                clock1, snapshotRepository, accountRepository, persistenceService);

        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, LocalDate.of(2026, 11, 29))).thenReturn(true);
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, LocalDate.of(2026, 11, 30))).thenReturn(false);

        assertTrue(svc1.isSnapshotCapturedToday("LEETCODE"));

        // Roll over midnight: 00:00:10 IST (18:30:10 UTC) on Nov 30
        Instant afterMidnight = Instant.parse("2026-11-29T18:30:10Z");
        Clock clock2 = Clock.fixed(afterMidnight, ZoneOffset.UTC);
        DailySnapshotCollectionService svc2 = new DailySnapshotCollectionService(
                settingsService, runtimeStateService, leetCodeService, geeksForGeeksService, codeChefService,
                clock2, snapshotRepository, accountRepository, persistenceService);

        assertFalse(svc2.isSnapshotCapturedToday("LEETCODE"),
                "On Nov 30 IST, snapshot is not yet captured for the new day");
    }

    @Test
    @DisplayName("getSnapshotStatus produces comprehensive read-only status report")
    void testGetSnapshotStatus() {
        SynchronizationSettings settings = SynchronizationSettings.builder()
                .globalEnabled(true)
                .dailySnapshotPolicy(DailySnapshotPolicy.builder().enabled(true).preferredTime("20:00").build())
                .build();
        settings.getPlatforms().put("LEETCODE", PlatformScheduleSettings.builder().enabled(true).intervalMinutes(60).build());
        settings.getPlatforms().put("GEEKSFORGEEKS", PlatformScheduleSettings.builder().enabled(true).intervalMinutes(120).build());
        settings.getPlatforms().put("CODECHEF", PlatformScheduleSettings.builder().enabled(true).intervalMinutes(120).build());
        when(settingsService.getSettings()).thenReturn(settings);

        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, LocalDate.of(2026, 11, 29))).thenReturn(true);

        DailySnapshot snap = DailySnapshot.builder()
                .snapshotDate(LocalDate.of(2026, 11, 29))
                .observedAt(baseInstant)
                .totalSolved(337)
                .build();
        when(snapshotRepository.findTopByAccountIdOrderBySnapshotDateDesc(1L)).thenReturn(Optional.of(snap));

        DailySnapshotStatusResponse response = service.getSnapshotStatus();
        assertNotNull(response);
        assertEquals(LocalDate.of(2026, 11, 29), response.getCurrentIstDate());
        assertTrue(response.isDailyCollectionEnabled());
        assertEquals("20:00", response.getPreferredCollectionTime());
        assertEquals("Asia/Kolkata", response.getTimezone());

        PlatformSnapshotCoverageDto lc = response.getPlatforms().get("LEETCODE");
        assertNotNull(lc);
        assertEquals("CAPTURED", lc.getStatus());
        assertTrue(lc.isCapturedToday());
        assertEquals(337, lc.getTotalSolved());
        assertEquals(LocalDate.of(2026, 11, 29), lc.getLastSnapshotDate());
    }

    @Test
    @DisplayName("Status correctly reports UNAVAILABLE when permanent failure occurs")
    void testStatusReportsUnavailableOnPermanentFailure() {
        SynchronizationSettings settings = SynchronizationSettings.builder()
                .globalEnabled(true)
                .dailySnapshotPolicy(DailySnapshotPolicy.builder().enabled(true).preferredTime("20:00").build())
                .build();
        settings.getPlatforms().put("LEETCODE", PlatformScheduleSettings.builder().enabled(true).intervalMinutes(60).build());
        when(settingsService.getSettings()).thenReturn(settings);

        PlatformAccount account = PlatformAccount.builder().id(1L).platform("LEETCODE").username("coder_lc").build();
        when(accountRepository.findByPlatformAndActiveTrue("LEETCODE")).thenReturn(Optional.of(account));
        when(snapshotRepository.existsByAccountIdAndSnapshotDate(1L, LocalDate.of(2026, 11, 29))).thenReturn(false);

        PlatformRetryState retryState = PlatformRetryState.builder()
                .platform("LEETCODE")
                .lastFailureCategory(SynchronizationFailureCategory.INVALID_ACCOUNT)
                .lastDiagnosticReason("User profile does not exist")
                .build();
        when(runtimeStateService.getPlatformRetryState("LEETCODE")).thenReturn(retryState);

        DailySnapshotStatusResponse response = service.getSnapshotStatus();
        PlatformSnapshotCoverageDto lc = response.getPlatforms().get("LEETCODE");
        assertNotNull(lc);
        assertEquals("UNAVAILABLE", lc.getStatus());
        assertFalse(lc.isCapturedToday());
        assertTrue(lc.getReason().contains("INVALID_ACCOUNT"));
    }
}
