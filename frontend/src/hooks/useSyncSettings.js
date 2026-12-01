import { useState, useEffect, useCallback, useRef } from 'react';
import {
  getSyncSettings,
  updateSyncSettings,
  getSyncStatus,
  getSnapshotStatus,
  triggerSync,
} from '../services/syncApi';

const DEFAULT_SETTINGS = {
  globalEnabled: false,
  startupSyncEnabled: false,
  dailySnapshotPolicy: {
    enabled: false,
    preferredTime: '20:00',
    timezone: 'Asia/Kolkata',
  },
  platforms: {
    LEETCODE: { platform: 'LEETCODE', enabled: true, intervalMinutes: 60 },
    GEEKSFORGEEKS: { platform: 'GEEKSFORGEEKS', enabled: true, intervalMinutes: 120 },
    CODECHEF: { platform: 'CODECHEF', enabled: true, intervalMinutes: 120 },
  },
};

/**
 * Custom hook for managing synchronization settings, real-time scheduler state,
 * daily snapshot coverage telemetry, and bounded execution polling.
 */
export function useSyncSettings() {
  const [settings, setSettings] = useState(DEFAULT_SETTINGS);
  const [formSettings, setFormSettings] = useState(DEFAULT_SETTINGS);
  const [syncStatus, setSyncStatus] = useState(null);
  const [snapshotStatus, setSnapshotStatus] = useState(null);

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [syncingMap, setSyncingMap] = useState({});
  const [error, setError] = useState(null);
  const [saveError, setSaveError] = useState(null);
  const [saveSuccess, setSaveSuccess] = useState(null);
  const [syncFeedback, setSyncFeedback] = useState({});

  const isMountedRef = useRef(true);
  const pollingTimerRef = useRef(null);
  const pollCountRef = useRef(0);
  const latestReqIdRef = useRef(0);

  // Check if form has unsaved modifications
  const hasUnsavedChanges = JSON.stringify(settings) !== JSON.stringify(formSettings);

  /**
   * Fetch all authoritative telemetry from the backend
   */
  const loadAllData = useCallback(async (signal) => {
    const reqId = ++latestReqIdRef.current;
    try {
      setError(null);
      const [fetchedSettings, fetchedSyncStatus, fetchedSnapshotStatus] = await Promise.all([
        getSyncSettings({ signal }),
        getSyncStatus({ signal }),
        getSnapshotStatus({ signal }),
      ]);

      if (reqId === latestReqIdRef.current && isMountedRef.current) {
        setSettings(fetchedSettings);
        setFormSettings(fetchedSettings);
        setSyncStatus(fetchedSyncStatus);
        setSnapshotStatus(fetchedSnapshotStatus);
        setLoading(false);
      }
    } catch (err) {
      if (err.name === 'AbortError') return;
      if (reqId === latestReqIdRef.current && isMountedRef.current) {
        setError(err.message || 'Failed to load synchronization settings.');
        setLoading(false);
      }
    }
  }, []);

  /**
   * Refresh telemetry (status & snapshots) without resetting form edits
   */
  const refreshTelemetry = useCallback(async (signal) => {
    try {
      const [fetchedSyncStatus, fetchedSnapshotStatus] = await Promise.all([
        getSyncStatus({ signal }),
        getSnapshotStatus({ signal }),
      ]);
      if (isMountedRef.current) {
        setSyncStatus(fetchedSyncStatus);
        setSnapshotStatus(fetchedSnapshotStatus);
      }
      return fetchedSyncStatus;
    } catch (err) {
      if (err.name !== 'AbortError') {
        console.warn('Telemetry refresh warning:', err.message);
      }
      return null;
    }
  }, []);

  /**
   * Bounded polling loop: Polls status every 2 seconds for at most 10 cycles (20s)
   * Stops automatically when overallStatus returns to 'IDLE'.
   */
  const startBoundedPolling = useCallback(() => {
    if (pollingTimerRef.current) {
      clearInterval(pollingTimerRef.current);
    }
    pollCountRef.current = 0;

    pollingTimerRef.current = setInterval(async () => {
      pollCountRef.current += 1;
      const latest = await refreshTelemetry();

      const isStillSyncing =
        latest?.overallStatus === 'SYNCING' ||
        latest?.activeLocks?.length > 0 ||
        latest?.queuedPlatforms?.length > 0;

      if (!isStillSyncing || pollCountRef.current >= 10) {
        if (pollingTimerRef.current) {
          clearInterval(pollingTimerRef.current);
          pollingTimerRef.current = null;
        }
      }
    }, 2000);
  }, [refreshTelemetry]);

  // Initial load and unmount cleanup
  useEffect(() => {
    isMountedRef.current = true;
    const controller = new AbortController();
    loadAllData(controller.signal);

    const handleFocus = () => {
      if (document.visibilityState === 'visible' && !pollingTimerRef.current) {
        refreshTelemetry();
      }
    };
    window.addEventListener('focus', handleFocus);

    return () => {
      isMountedRef.current = false;
      controller.abort();
      window.removeEventListener('focus', handleFocus);
      if (pollingTimerRef.current) {
        clearInterval(pollingTimerRef.current);
        pollingTimerRef.current = null;
      }
    };
  }, [loadAllData, refreshTelemetry]);

  /**
   * Update local form state for global automatic scheduling toggle
   */
  const setGlobalEnabled = useCallback((enabled) => {
    setFormSettings((prev) => ({ ...prev, globalEnabled: Boolean(enabled) }));
    setSaveSuccess(null);
    setSaveError(null);
  }, []);

  /**
   * Update local form state for daily snapshot policy
   */
  const updateDailySnapshotPolicy = useCallback((patch) => {
    setFormSettings((prev) => ({
      ...prev,
      dailySnapshotPolicy: {
        ...prev.dailySnapshotPolicy,
        ...patch,
      },
    }));
    setSaveSuccess(null);
    setSaveError(null);
  }, []);

  /**
   * Update local form state for an individual platform schedule
   */
  const updatePlatformSchedule = useCallback((platform, patch) => {
    setFormSettings((prev) => {
      const key = platform.toUpperCase();
      const current = prev.platforms?.[key] || { platform: key, enabled: true, intervalMinutes: 120 };
      return {
        ...prev,
        platforms: {
          ...prev.platforms,
          [key]: {
            ...current,
            ...patch,
          },
        },
      };
    });
    setSaveSuccess(null);
    setSaveError(null);
  }, []);

  /**
   * Revert all local form edits back to the last saved backend settings
   */
  const resetFormEdits = useCallback(() => {
    setFormSettings(settings);
    setSaveError(null);
    setSaveSuccess(null);
  }, [settings]);

  /**
   * Save settings to backend with validation
   */
  const saveSettings = useCallback(async () => {
    setSaving(true);
    setSaveError(null);
    setSaveSuccess(null);

    // Validate preferredTime format
    const timeRegex = /^([01]\d|2[0-3]):([0-5]\d)$/;
    const preferredTime = formSettings.dailySnapshotPolicy?.preferredTime?.trim() || '20:00';
    if (!timeRegex.test(preferredTime)) {
      setSaveError(`Invalid preferred collection time format: '${preferredTime}'. Expected HH:mm (e.g. 20:00).`);
      setSaving(false);
      return false;
    }

    // Validate platform interval bounds (30 - 1440 mins)
    for (const [pKey, pConfig] of Object.entries(formSettings.platforms || {})) {
      const interval = Number(pConfig.intervalMinutes);
      if (isNaN(interval) || interval < 30 || interval > 1440) {
        setSaveError(`Invalid synchronization interval for ${pKey}: ${pConfig.intervalMinutes}m. Must be between 30 and 1440 minutes.`);
        setSaving(false);
        return false;
      }
    }

    const payload = {
      globalEnabled: formSettings.globalEnabled,
      startupSyncEnabled: formSettings.startupSyncEnabled,
      dailySnapshotPolicy: {
        enabled: formSettings.dailySnapshotPolicy.enabled,
        preferredTime: preferredTime,
        timezone: formSettings.dailySnapshotPolicy.timezone || 'Asia/Kolkata',
      },
      platforms: {},
    };

    for (const [pKey, pConfig] of Object.entries(formSettings.platforms || {})) {
      payload.platforms[pKey] = {
        enabled: Boolean(pConfig.enabled),
        intervalMinutes: Number(pConfig.intervalMinutes),
      };
    }

    try {
      const updated = await updateSyncSettings(payload);
      if (isMountedRef.current) {
        setSettings(updated);
        setFormSettings(updated);
        setSaveSuccess('Synchronization settings saved and persisted successfully.');
        // Refresh live coordinator and snapshot telemetry after updating settings
        await refreshTelemetry();
      }
      return true;
    } catch (err) {
      if (isMountedRef.current) {
        setSaveError(err.message || 'Failed to update synchronization settings.');
      }
      return false;
    } finally {
      if (isMountedRef.current) {
        setSaving(false);
      }
    }
  }, [formSettings, refreshTelemetry]);

  /**
   * Trigger manual platform synchronization via POST /api/sync
   * @param {string} platform - "LEETCODE" | "GEEKSFORGEEKS" | "CODECHEF" | "ALL"
   */
  const triggerManualSync = useCallback(
    async (platform = 'ALL') => {
      const pKey = platform.toUpperCase();
      setSyncingMap((prev) => ({ ...prev, [pKey]: true }));
      setSyncFeedback((prev) => ({
        ...prev,
        [pKey]: { type: 'info', message: `Submitting synchronization request for ${pKey}...` },
      }));

      try {
        const result = await triggerSync(pKey, false);

        if (isMountedRef.current) {
          if (pKey === 'ALL') {
            // result is Map<string, SynchronizationResult>
            const results = Object.values(result || {});
            const successCount = results.filter((r) => r.status === 'SUCCESS').length;
            const cooldownCount = results.filter((r) => r.status === 'COOLDOWN_ACTIVE').length;
            const deferredCount = results.filter((r) => r.status === 'DEFERRED').length;
            const failedCount = results.filter((r) => r.status === 'FAILED').length;

            let msg = `Synchronized ${successCount} platform(s).`;
            let fType = 'success';
            if (cooldownCount > 0) msg += ` ${cooldownCount} in cooldown.`;
            if (deferredCount > 0) msg += ` ${deferredCount} deferred.`;
            if (failedCount > 0) {
              msg += ` ${failedCount} failed.`;
              fType = successCount > 0 ? 'info' : 'error';
            }

            setSyncFeedback((prev) => ({
              ...prev,
              [pKey]: { type: fType, message: msg },
            }));
          } else {
            // result is SynchronizationResult
            const status = result.status;
            let fType = 'success';
            let msg = result.message || `Synchronized ${pKey}.`;

            if (status === 'COOLDOWN_ACTIVE') {
              fType = 'info';
              msg = `[Cooldown Active] ${result.message || 'Platform is in provider cooldown.'}`;
            } else if (status === 'DEFERRED') {
              fType = 'info';
              msg = `[Deferred] ${result.message || 'Single-flight lock active.'}`;
            } else if (status === 'FAILED') {
              fType = 'error';
              msg = result.errorMessage || result.message || 'Synchronization failed.';
            } else if (status === 'SUCCESS') {
              const delta = result.deltaSolved !== null && result.deltaSolved !== undefined ? result.deltaSolved : 0;
              const total = result.totalSolved !== null && result.totalSolved !== undefined ? result.totalSolved : '—';
              msg = `${pKey} synchronized successfully. Total solved: ${total} (${delta >= 0 ? `+${delta}` : delta}).`;
            }

            setSyncFeedback((prev) => ({
              ...prev,
              [pKey]: { type: fType, message: msg },
            }));
          }

          // Start bounded status polling until coordinator returns to IDLE
          startBoundedPolling();
        }
        return true;
      } catch (err) {
        if (isMountedRef.current) {
          setSyncFeedback((prev) => ({
            ...prev,
            [pKey]: { type: 'error', message: err.message || `Failed to trigger sync for ${pKey}.` },
          }));
        }
        return false;
      } finally {
        if (isMountedRef.current) {
          setSyncingMap((prev) => ({ ...prev, [pKey]: false }));
        }
      }
    },
    [startBoundedPolling]
  );

  return {
    settings,
    formSettings,
    syncStatus,
    snapshotStatus,
    loading,
    saving,
    syncingMap,
    error,
    saveError,
    saveSuccess,
    syncFeedback,
    hasUnsavedChanges,
    setGlobalEnabled,
    updateDailySnapshotPolicy,
    updatePlatformSchedule,
    resetFormEdits,
    saveSettings,
    triggerManualSync,
    refreshTelemetry,
  };
}
