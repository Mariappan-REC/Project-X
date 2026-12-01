import { fetchApi } from './api';

/**
 * Retrieve current synchronization scheduling settings from GET /api/sync/settings.
 * @param {Object} options - Fetch options (signal, timeout)
 * @returns {Promise<Object>} SynchronizationSettings
 */
export async function getSyncSettings(options = {}) {
  return fetchApi('/api/sync/settings', { timeout: 8000, ...options });
}

/**
 * Update global, platform, and daily snapshot scheduling settings via PUT /api/sync/settings.
 * @param {Object} payload - SynchronizationSettingsUpdateRequest
 * @param {Object} options - Fetch options (signal, timeout)
 * @returns {Promise<Object>} Updated SynchronizationSettings
 */
export async function updateSyncSettings(payload, options = {}) {
  return fetchApi('/api/sync/settings', {
    method: 'PUT',
    body: JSON.stringify(payload),
    timeout: 10000,
    ...options,
  });
}

/**
 * Retrieve current synchronization coordinator and scheduler telemetry from GET /api/sync/status.
 * @param {Object} options - Fetch options (signal, timeout)
 * @returns {Promise<Object>} SynchronizationStatusResponse
 */
export async function getSyncStatus(options = {}) {
  return fetchApi('/api/sync/status', { timeout: 8000, ...options });
}

/**
 * Retrieve real-time daily historical snapshot coverage status across platforms from GET /api/sync/snapshot-status.
 * @param {Object} options - Fetch options (signal, timeout)
 * @returns {Promise<Object>} DailySnapshotStatusResponse
 */
export async function getSnapshotStatus(options = {}) {
  return fetchApi('/api/sync/snapshot-status', { timeout: 8000, ...options });
}

/**
 * Trigger centralized manual platform synchronization with single-flight concurrency locking via POST /api/sync.
 * @param {string} platform - "LEETCODE" | "GEEKSFORGEEKS" | "CODECHEF" | "ALL"
 * @param {boolean} force - Force synchronization flag (defaults to false)
 * @param {Object} options - Fetch options (signal, timeout)
 * @returns {Promise<Object>} SynchronizationResult or Map<string, SynchronizationResult>
 */
export async function triggerSync(platform = 'ALL', force = false, options = {}) {
  return fetchApi('/api/sync', {
    method: 'POST',
    body: JSON.stringify({
      platform: platform.toUpperCase(),
      force: Boolean(force),
    }),
    timeout: 30000,
    ...options,
  });
}
