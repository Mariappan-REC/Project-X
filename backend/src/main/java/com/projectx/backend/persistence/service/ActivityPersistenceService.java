package com.projectx.backend.persistence.service;

import com.projectx.backend.persistence.entity.ActivityRecord;
import com.projectx.backend.persistence.repository.ActivityRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Service managing persistence and deduplication of ActivityRecord entries.
 * Upserts by (account, activityDate, activityType) without deleting historical dates.
 */
@Slf4j
@Service
@Profile({"mysql", "test-jpa"})
@RequiredArgsConstructor
public class ActivityPersistenceService {

    private final ActivityRecordRepository activityRepo;

    public record ActivityResult(int inserted, int updated, int skipped) {}

    @Transactional
    public ActivityResult persistActivityRecords(List<ActivityRecord> records) {
        if (records == null || records.isEmpty()) {
            return new ActivityResult(0, 0, 0);
        }

        int inserted = 0;
        int updated = 0;
        int skipped = 0;

        for (ActivityRecord cand : records) {
            if (cand == null || cand.getAccount() == null || cand.getActivityDate() == null) {
                continue;
            }

            Optional<ActivityRecord> existingOpt = activityRepo.findByAccountAndActivityDateAndActivityType(
                    cand.getAccount(), cand.getActivityDate(), cand.getActivityType());

            if (existingOpt.isPresent()) {
                ActivityRecord existing = existingOpt.get();
                if (existing.getActivityCount() != cand.getActivityCount()) {
                    existing.setActivityCount(cand.getActivityCount());
                    existing.setObservedAt(cand.getObservedAt());
                    activityRepo.save(existing);
                    updated++;
                } else {
                    skipped++;
                }
            } else {
                activityRepo.save(cand);
                inserted++;
            }
        }

        return new ActivityResult(inserted, updated, skipped);
    }
}
