package com.projectx.backend.sync.model;

/**
 * Execution outcome and operational status for platform synchronization.
 */
public enum SynchronizationStatus {
    SUCCESS,
    FAILED,
    ALREADY_RUNNING,
    NOT_CONFIGURED,
    RATE_LIMITED,
    TIMEOUT,
    UNAVAILABLE
}
