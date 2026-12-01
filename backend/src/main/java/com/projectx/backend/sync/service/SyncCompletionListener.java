package com.projectx.backend.sync.service;

import com.projectx.backend.sync.dto.SynchronizationResult;

/**
 * Observer listener notified whenever any synchronization operation completes in the coordinator.
 */
@FunctionalInterface
public interface SyncCompletionListener {

    void onSyncCompleted(SynchronizationResult result);
}
