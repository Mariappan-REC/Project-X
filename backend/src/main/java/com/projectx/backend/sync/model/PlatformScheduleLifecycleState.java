package com.projectx.backend.sync.model;

/**
 * Lifecycle and execution states for platform synchronization scheduling.
 */
public enum PlatformScheduleLifecycleState {
    DISABLED,
    NOT_CONFIGURED,
    IDLE,
    RETRY_WAITING,
    COOLDOWN,
    QUEUED,
    RUNNING
}
