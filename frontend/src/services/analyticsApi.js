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
 * Retrieve high-level analytics summary KPIs
 * @param {Object} params - { platform, from, to }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getSummary(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/analytics/summary${qs}`, { timeout: 30000, ...options });
}

/**
 * Retrieve coding velocity, pacing, and windowed progress metrics
 * @param {Object} params - { platform, from, to }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getVelocity(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/analytics/velocity${qs}`, { timeout: 30000, ...options });
}

/**
 * Retrieve productivity metrics, active days, weekday distribution, and streaks
 * @param {Object} params - { platform, from, to }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getProductivity(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/analytics/productivity${qs}`, { timeout: 30000, ...options });
}

/**
 * Retrieve difficulty distribution and breakdown percentages
 * @param {Object} params - { platform, from, to }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getDifficulty(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/analytics/difficulty${qs}`, { timeout: 30000, ...options });
}

/**
 * Retrieve cross-platform side-by-side comparison metrics
 * @param {Object} params - { from, to }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getPlatformComparison(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/analytics/platform-comparison${qs}`, { timeout: 30000, ...options });
}

/**
 * Retrieve automated analytical insights and recommendations
 * @param {Object} params - { platform, from, to }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getInsights(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/analytics/insights${qs}`, { timeout: 30000, ...options });
}

/**
 * Retrieve deterministic goal projections and required pacing
 * @param {Object} params - { platform, targetSolved, dailyPace, targetDate }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getGoalProjection(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/analytics/goal-projection${qs}`, { timeout: 30000, ...options });
}

/**
 * Retrieve dynamic platform milestones and next target
 * @param {Object} params - { platform }
 * @param {Object} options - fetch options (signal, timeout)
 */
export async function getMilestones(params = {}, options = {}) {
  const qs = buildQueryString(params);
  return fetchApi(`/api/analytics/milestones${qs}`, { timeout: 30000, ...options });
}

export default {
  getSummary,
  getVelocity,
  getProductivity,
  getDifficulty,
  getPlatformComparison,
  getInsights,
  getGoalProjection,
  getMilestones,
};
