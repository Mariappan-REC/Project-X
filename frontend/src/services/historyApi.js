import { fetchApi } from './api';

/**
 * Builds safe URL query string from parameters, omitting undefined, null, or empty values.
 * Automatically normalizes 'ALL' platform filter to omit parameter as expected by backend.
 */
function buildQueryString(params = {}) {
  const searchParams = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      if (key === 'platform' && String(value).toUpperCase() === 'ALL') {
        continue;
      }
      searchParams.append(key, String(value));
    }
  }
  const qs = searchParams.toString();
  return qs ? `?${qs}` : '';
}

/**
 * Retrieve paginated historical daily snapshots
 * @param {Object} params - { platform, accountId, from, to, page, size }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getSnapshots(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/history/snapshots${qs}`, { timeout: 10000, ...options });
}

/**
 * Retrieve historical progress trajectory and observations
 * @param {Object} params - { platform, from, to }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getProgress(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/history/progress${qs}`, { timeout: 10000, ...options });
}

/**
 * Retrieve historical activity records and unified active day count
 * @param {Object} params - { platform, accountId, activityType, from, to, page, size }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getActivity(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/history/activity${qs}`, { timeout: 10000, ...options });
}

/**
 * Retrieve historical contest participation records
 * @param {Object} params - { platform, accountId, from, to, page, size }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getContests(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/history/contests${qs}`, { timeout: 10000, ...options });
}

/**
 * Retrieve historical synchronization logs
 * @param {Object} params - { platform, syncStatus, eventType, from, to, page, size }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getSyncLogs(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/history/sync-logs${qs}`, { timeout: 10000, ...options });
}

export default {
  getSnapshots,
  getProgress,
  getActivity,
  getContests,
  getSyncLogs,
};
