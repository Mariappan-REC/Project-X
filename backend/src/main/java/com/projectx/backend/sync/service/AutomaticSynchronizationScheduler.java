package com.projectx.backend.sync.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background scheduler with bounded 60-second eligibility checks.
 * Completely inert unless global automatic synchronization is enabled in settings.
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "projectx.sync.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class AutomaticSynchronizationScheduler {

    private final SynchronizationScheduleService scheduleService;

    @Scheduled(fixedDelayString = "${projectx.sync.scheduler.check-interval-ms:60000}", initialDelay = 30000)
    public void runScheduledCheck() {
        try {
            scheduleService.checkAndTriggerDuePlatforms();
        } catch (Exception e) {
            log.error("Unhandled exception during automatic synchronization check: {}", e.getMessage(), e);
        }
    }
}
