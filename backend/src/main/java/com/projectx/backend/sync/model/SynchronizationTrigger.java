package com.projectx.backend.sync.model;

/**
 * Triggers that initiate synchronization.
 */
public enum SynchronizationTrigger {
    MANUAL,
    SCHEDULED,
    STARTUP,
    RECOVERY
}
