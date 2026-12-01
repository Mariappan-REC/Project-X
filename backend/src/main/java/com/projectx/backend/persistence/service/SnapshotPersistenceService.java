package com.projectx.backend.persistence.service;

import com.projectx.backend.persistence.entity.DailySnapshot;
import com.projectx.backend.persistence.repository.DailySnapshotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Service managing persistence and updates of DailySnapshot records.
 * Enforces one snapshot per account per date and a deterministic latest-valid-observation policy.
 */
@Slf4j
@Service
@Profile({"mysql", "test-jpa"})
@RequiredArgsConstructor
public class SnapshotPersistenceService {

    private final DailySnapshotRepository snapshotRepo;

    public record SnapshotResult(boolean inserted, boolean updated, boolean skipped) {}

    @Transactional
    public SnapshotResult persistSnapshot(DailySnapshot candidate) {
        if (candidate == null || candidate.getAccount() == null || candidate.getSnapshotDate() == null) {
            return new SnapshotResult(false, false, true);
        }

        Optional<DailySnapshot> existingOpt = snapshotRepo.findByAccountAndSnapshotDate(
                candidate.getAccount(), candidate.getSnapshotDate());

        if (existingOpt.isPresent()) {
            DailySnapshot existing = existingOpt.get();

            // Truncate to seconds to prevent nanosecond vs microsecond false-positive diffs
            Instant candidateSec = candidate.getObservedAt() != null 
                    ? candidate.getObservedAt().truncatedTo(ChronoUnit.SECONDS) 
                    : Instant.EPOCH;
            Instant existingSec = existing.getObservedAt() != null 
                    ? existing.getObservedAt().truncatedTo(ChronoUnit.SECONDS) 
                    : Instant.EPOCH;

            if (candidateSec.isAfter(existingSec)) {
                log.info("Updating existing snapshot for account '{}:{}' on {} (incoming observation is newer)",
                        candidate.getAccount().getPlatform(), candidate.getAccount().getUsername(), candidate.getSnapshotDate());
                copyMetrics(candidate, existing);
                snapshotRepo.save(existing);
                return new SnapshotResult(false, true, false);
            } else {
                log.debug("Skipping snapshot rewrite for account '{}:{}' on {} (existing is newer or identical)",
                        candidate.getAccount().getPlatform(), candidate.getAccount().getUsername(), candidate.getSnapshotDate());
                return new SnapshotResult(false, false, true);
            }
        } else {
            log.info("Creating new daily snapshot for account '{}:{}' on {}",
                    candidate.getAccount().getPlatform(), candidate.getAccount().getUsername(), candidate.getSnapshotDate());
            snapshotRepo.save(candidate);
            return new SnapshotResult(true, false, false);
        }
    }

    private void copyMetrics(DailySnapshot src, DailySnapshot dest) {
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
}
