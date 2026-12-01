package com.projectx.backend.service;

import com.projectx.backend.dto.CodingVelocityResponse;
import com.projectx.backend.dto.GoalProjectionResponse;
import com.projectx.backend.exception.ValidationException;
import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Service evaluating deterministic problem-solving goal projections,
 * required pacing, deadline feasibility, and transparent historical projections.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class GoalProjectionService {

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Kolkata");
    private static final int MIN_HISTORICAL_ELAPSED_DAYS = 14;
    private static final int MIN_HISTORICAL_OBSERVATION_POINTS = 8;

    private final MilestoneService milestoneService;
    private final CodingVelocityService velocityService;
    private final ObjectProvider<DailySnapshotRepository> snapshotRepoProvider;
    private final ObjectProvider<PlatformPersistenceService> persistenceProvider;
    private final Clock clock;

    public GoalProjectionService(
            MilestoneService milestoneService,
            CodingVelocityService velocityService,
            ObjectProvider<DailySnapshotRepository> snapshotRepoProvider,
            ObjectProvider<PlatformPersistenceService> persistenceProvider,
            Optional<Clock> clock) {
        this.milestoneService = milestoneService;
        this.velocityService = velocityService;
        this.snapshotRepoProvider = snapshotRepoProvider;
        this.persistenceProvider = persistenceProvider;
        this.clock = clock.orElseGet(() -> Clock.system(DEFAULT_ZONE));
    }

    private boolean isDatabaseAvailable() {
        PlatformPersistenceService persistence = persistenceProvider.getIfAvailable();
        return persistence != null && persistence.isPersistenceActive() && snapshotRepoProvider.getIfAvailable() != null;
    }

    public GoalProjectionResponse calculateGoalProjection(
            String platform,
            Integer targetSolved,
            Double dailyPace,
            LocalDate targetDate) {

        String normPlatform = milestoneService.normalizePlatform(platform);
        LocalDate today = LocalDate.now(clock);

        int currentSolved = milestoneService.getCurrentSolved(normPlatform);

        // Input validation
        if (targetSolved != null) {
            if (targetSolved <= 0 || targetSolved > 100000) {
                throw new ValidationException("Target solved count must be a positive integer between 1 and 100,000.");
            }
        } else {
            // Default target: next milestone threshold or current + 50
            targetSolved = ((currentSolved / 50) + 1) * 50;
        }

        double pace = (dailyPace != null) ? dailyPace : 1.0;
        if (pace <= 0.0 || pace > 100.0) {
            throw new ValidationException("Planned daily pace must be positive and between 0.01 and 100.0 problems per day.");
        }

        if (targetDate != null && !targetDate.isAfter(today)) {
            throw new ValidationException("Target deadline must be in the future (after today, " + today + ").");
        }

        int remaining = Math.max(0, targetSolved - currentSolved);
        double completionPct = Math.min(100.0, Math.round(((double) currentSolved / targetSolved) * 10000.0) / 100.0);
        String goalStatus = (currentSolved >= targetSolved) ? "ACHIEVED" : "IN_PROGRESS";

        // 1. Planned Projection Calculation
        GoalProjectionResponse.PlannedProjection planned;
        if ("ACHIEVED".equals(goalStatus)) {
            planned = GoalProjectionResponse.PlannedProjection.builder()
                    .dailyPace(pace)
                    .estimatedDaysRemaining(0L)
                    .estimatedCompletionDate(today)
                    .targetDeadline(targetDate)
                    .requiredDailyPace(0.0)
                    .plannedWeeklyProgress(Math.round(pace * 7.0 * 10.0) / 10.0)
                    .plannedMonthlyProgress(Math.round(pace * 30.0 * 10.0) / 10.0)
                    .paceFeasibility("ALREADY_ACHIEVED")
                    .note("Goal already achieved! Current solved count meets or exceeds the target.")
                    .build();
        } else {
            long estDays = (long) Math.ceil((double) remaining / pace);
            LocalDate estDate = today.plusDays(estDays);

            Double reqPace = null;
            String feasibility = "NO_DEADLINE";

            if (targetDate != null) {
                long daysUntil = ChronoUnit.DAYS.between(today, targetDate);
                reqPace = daysUntil > 0 ? Math.round(((double) remaining / daysUntil) * 100.0) / 100.0 : 0.0;

                if (pace >= reqPace) {
                    feasibility = "ON_TRACK";
                } else if (reqPace <= 3.0) {
                    feasibility = "REALISTIC";
                } else if (reqPace <= 7.0) {
                    feasibility = "CHALLENGING";
                } else {
                    feasibility = "AGGRESSIVE";
                }
            }

            planned = GoalProjectionResponse.PlannedProjection.builder()
                    .dailyPace(pace)
                    .estimatedDaysRemaining(estDays)
                    .estimatedCompletionDate(estDate)
                    .targetDeadline(targetDate)
                    .requiredDailyPace(reqPace)
                    .plannedWeeklyProgress(Math.round(pace * 7.0 * 10.0) / 10.0)
                    .plannedMonthlyProgress(Math.round(pace * 30.0 * 10.0) / 10.0)
                    .paceFeasibility(feasibility)
                    .note("Estimated duration counts calendar days assuming a consistent daily problem-solving cadence.")
                    .build();
        }

        // 2. Historical Pace Projection Calculation
        GoalProjectionResponse.HistoricalProjection historical = buildHistoricalProjection(normPlatform, remaining, today);

        String entityLabel = (normPlatform == null) ? "Consolidated Profiles" : normPlatform;

        return GoalProjectionResponse.builder()
                .platform(normPlatform != null ? normPlatform : "ALL")
                .targetEntity(entityLabel)
                .currentSolved(currentSolved)
                .targetSolved(targetSolved)
                .remainingProblems(remaining)
                .completionPercentage(completionPct)
                .goalStatus(goalStatus)
                .plannedProjection(planned)
                .historicalProjection(historical)
                .calculationDate(today)
                .timezone(DEFAULT_ZONE.getId())
                .dataSource(isDatabaseAvailable() ? "PERSISTED_DATABASE" : "LOCAL_CACHE")
                .semanticNote("Projections represent conditional planning models based on user assumptions and recorded observation checkpoints. They do not constitute performance guarantees.")
                .build();
    }

    private GoalProjectionResponse.HistoricalProjection buildHistoricalProjection(
            String normPlatform,
            int remainingProblems,
            LocalDate today) {

        if (!isDatabaseAvailable()) {
            return GoalProjectionResponse.HistoricalProjection.builder()
                    .status("INSUFFICIENT_DATA")
                    .eligibilityReason("Database is unavailable; cannot evaluate longitudinal historical pace.")
                    .build();
        }

        List<DailySnapshot> snapshots = snapshotRepoProvider.getIfAvailable().findActiveProgressSnapshots(normPlatform, null, null);
        if (snapshots.isEmpty()) {
            return GoalProjectionResponse.HistoricalProjection.builder()
                    .status("INSUFFICIENT_DATA")
                    .eligibilityReason("No historical snapshots recorded for the selected platform.")
                    .build();
        }

        Set<LocalDate> dates = new TreeSet<>();
        for (DailySnapshot s : snapshots) {
            dates.add(s.getSnapshotDate());
        }

        int obsCount = dates.size();
        List<LocalDate> sortedDates = new ArrayList<>(dates);
        long elapsedDays = sortedDates.size() >= 2
                ? ChronoUnit.DAYS.between(sortedDates.get(0), sortedDates.get(sortedDates.size() - 1))
                : 0;

        if (obsCount < MIN_HISTORICAL_OBSERVATION_POINTS || elapsedDays < MIN_HISTORICAL_ELAPSED_DAYS) {
            return GoalProjectionResponse.HistoricalProjection.builder()
                    .status("INSUFFICIENT_DATA")
                    .observationPointsCount(obsCount)
                    .elapsedObservationDays(elapsedDays)
                    .eligibilityReason(String.format("Historical pace projection requires at least %d observation dates across at least %d elapsed days (currently %d observation dates across %d elapsed day(s)).",
                            MIN_HISTORICAL_OBSERVATION_POINTS, MIN_HISTORICAL_ELAPSED_DAYS, obsCount, elapsedDays))
                    .build();
        }

        CodingVelocityResponse vel = velocityService.calculateVelocity(normPlatform, null, null);
        Double dailyRate = vel.getAverageProgressPerElapsedDay();

        if (dailyRate == null || dailyRate <= 0.0) {
            return GoalProjectionResponse.HistoricalProjection.builder()
                    .status("ZERO_GROWTH")
                    .observedDailyVelocity(dailyRate)
                    .observationPointsCount(obsCount)
                    .elapsedObservationDays(elapsedDays)
                    .eligibilityReason("Historical net velocity is zero or negative across the observation window; projection suspended to prevent invalid zero-division.")
                    .build();
        }

        long estDays = (long) Math.ceil((double) remainingProblems / dailyRate);
        LocalDate estDate = today.plusDays(estDays);

        return GoalProjectionResponse.HistoricalProjection.builder()
                .status("AVAILABLE")
                .observedDailyVelocity(dailyRate)
                .observationPointsCount(obsCount)
                .elapsedObservationDays(elapsedDays)
                .estimatedDaysRemaining(estDays)
                .estimatedCompletionDate(estDate)
                .eligibilityReason("Historical pace projection evaluated from confirmed snapshot observations.")
                .build();
    }
}
