package com.projectx.backend.persistence.service;

import com.projectx.backend.persistence.entity.ContestHistory;
import com.projectx.backend.persistence.repository.ContestHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Service managing persistence of ContestHistory entries.
 * Upserts by (account, contestCode).
 */
@Slf4j
@Service
@Profile({"mysql", "test-jpa"})
@RequiredArgsConstructor
public class ContestPersistenceService {

    private final ContestHistoryRepository contestRepo;

    public record ContestResult(int inserted, int updated, int skipped) {}

    @Transactional
    public ContestResult persistContests(List<ContestHistory> contests) {
        if (contests == null || contests.isEmpty()) {
            return new ContestResult(0, 0, 0);
        }

        int inserted = 0;
        int updated = 0;
        int skipped = 0;

        for (ContestHistory cand : contests) {
            if (cand == null || cand.getAccount() == null || cand.getContestCode() == null) {
                continue;
            }

            Optional<ContestHistory> existingOpt = contestRepo.findByAccountAndContestCode(
                    cand.getAccount(), cand.getContestCode());

            if (existingOpt.isPresent()) {
                ContestHistory existing = existingOpt.get();
                boolean changed = false;
                if (cand.getContestRank() != null && !cand.getContestRank().equals(existing.getContestRank())) {
                    existing.setContestRank(cand.getContestRank());
                    changed = true;
                }
                if (cand.getRatingAfter() != null && !cand.getRatingAfter().equals(existing.getRatingAfter())) {
                    existing.setRatingAfter(cand.getRatingAfter());
                    existing.setRatingChange(cand.getRatingChange());
                    existing.setRatingBefore(cand.getRatingBefore());
                    changed = true;
                }
                if (changed) {
                    existing.setObservedAt(cand.getObservedAt());
                    contestRepo.save(existing);
                    updated++;
                } else {
                    skipped++;
                }
            } else {
                contestRepo.save(cand);
                inserted++;
            }
        }

        return new ContestResult(inserted, updated, skipped);
    }
}
