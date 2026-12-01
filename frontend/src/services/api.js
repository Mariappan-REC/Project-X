export const API_BASE_URL = typeof window !== 'undefined'
  ? `${window.location.protocol}//${window.location.hostname}:8080`
  : (import.meta.env.VITE_API_BASE_URL || 'http://127.0.0.1:8080');

/**
 * Base fetch client for Project X API with timeout support
 */
export async function fetchApi(endpoint, options = {}) {
  const { timeout = 8000, signal, ...customOptions } = options;
  const url = `${API_BASE_URL}${endpoint}`;

  let timeoutId;
  let requestSignal = signal;

  if (!requestSignal) {
    const controller = new AbortController();
    timeoutId = setTimeout(() => {
      controller.abort(new Error('Request timed out'));
    }, timeout);
    requestSignal = controller.signal;
  }

  try {
    const response = await fetch(url, {
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
        ...customOptions.headers,
      },
      signal: requestSignal,
      ...customOptions,
    });

    if (!response.ok) {
      const error = new Error(`Server returned HTTP ${response.status} (${response.statusText || 'Error'})`);
      error.status = response.status;
      try {
        const errorBody = await response.json();
        error.data = errorBody;
        if (errorBody.error || errorBody.message) {
          error.message = errorBody.error || errorBody.message;
        }
      } catch {
        // Ignored if response is not JSON
      }
      throw error;
    }

    const data = await response.json();
    return data;
  } catch (err) {
    if (err.name === 'AbortError') {
      throw new Error('Connection timed out while waiting for backend response.');
    }
    throw err;
  } finally {
    if (timeoutId) {
      clearTimeout(timeoutId);
    }
  }
}

/**
 * Retrieve unified dashboard statistics from GET /api/dashboard
 */
export async function getDashboardStats(options = {}) {
  return fetchApi('/api/dashboard', options);
}

/**
 * Retrieve current LeetCode statistics with provenance and extended metrics
 */
export async function getLeetCodeStats(options = {}) {
  return fetchApi('/api/leetcode/stats', options);
}

/**
 * Retrieve current LeetCode configuration status
 */
export async function getLeetCodeConfig(options = {}) {
  return fetchApi('/api/leetcode/config', options);
}

/**
 * Update configured LeetCode username
 */
export async function updateLeetCodeConfig(username, options = {}) {
  return fetchApi('/api/leetcode/config', {
    method: 'POST',
    body: JSON.stringify({ username }),
    ...options,
  });
}

/**
 * Import personal LeetCode statistics via structured JSON payload
 */
export async function importLeetCodeStats(payload, options = {}) {
  return fetchApi('/api/leetcode/import', {
    method: 'POST',
    body: JSON.stringify(payload),
    ...options,
  });
}

/**
 * Trigger immediate refresh/sync of LeetCode statistics
 */
export async function refreshLeetCodeStats(options = {}) {
  return fetchApi('/api/leetcode/refresh', {
    method: 'POST',
    ...options,
  });
}

export const syncLeetCodeStats = refreshLeetCodeStats;

/**
 * Reset LeetCode profile configuration back to sample demonstration mode
 */
export async function resetLeetCodeConfig(options = {}) {
  return fetchApi('/api/leetcode/config', {
    method: 'DELETE',
    ...options,
  });
}

/**
 * Retrieve current GeeksforGeeks statistics with provenance and difficulty metrics
 */
export async function getGeeksForGeeksStats(options = {}) {
  return fetchApi('/api/gfg/stats', options);
}

/**
 * Retrieve current GeeksforGeeks configuration status
 */
export async function getGeeksForGeeksConfig(options = {}) {
  return fetchApi('/api/gfg/config', options);
}

/**
 * Update configured GeeksforGeeks username or full profile URL
 */
export async function updateGeeksForGeeksConfig(usernameOrUrl, options = {}) {
  return fetchApi('/api/gfg/config', {
    method: 'POST',
    body: JSON.stringify({ username: usernameOrUrl }),
    ...options,
  });
}

/**
 * Import personal GeeksforGeeks statistics via structured JSON payload
 */
export async function importGeeksForGeeksStats(payload, options = {}) {
  return fetchApi('/api/gfg/import', {
    method: 'POST',
    body: JSON.stringify(payload),
    ...options,
  });
}

/**
 * Trigger immediate refresh/sync of GeeksforGeeks statistics
 */
export async function refreshGeeksForGeeksStats(options = {}) {
  return fetchApi('/api/gfg/refresh', {
    method: 'POST',
    ...options,
  });
}

export const syncGeeksForGeeksStats = refreshGeeksForGeeksStats;

/**
 * Reset GeeksforGeeks profile configuration back to sample demonstration mode
 */
export async function resetGeeksForGeeksConfig(options = {}) {
  return fetchApi('/api/gfg/config', {
    method: 'DELETE',
    ...options,
  });
}

/**
 * Retrieve current CodeChef statistics with provenance and rating history
 */
export async function getCodeChefStats(options = {}) {
  return fetchApi('/api/codechef/stats', options);
}

/**
 * Retrieve current CodeChef configuration status
 */
export async function getCodeChefConfig(options = {}) {
  return fetchApi('/api/codechef/config', options);
}

/**
 * Update configured CodeChef handle or full profile URL
 */
export async function updateCodeChefConfig(usernameOrUrl, options = {}) {
  return fetchApi('/api/codechef/config', {
    method: 'POST',
    body: JSON.stringify({ username: usernameOrUrl }),
    ...options,
  });
}

/**
 * Import personal CodeChef statistics via structured JSON payload
 */
export async function importCodeChefStats(payload, options = {}) {
  return fetchApi('/api/codechef/import', {
    method: 'POST',
    body: JSON.stringify(payload),
    ...options,
  });
}

/**
 * Trigger immediate refresh/sync of CodeChef statistics
 */
export async function refreshCodeChefStats(options = {}) {
  return fetchApi('/api/codechef/refresh', {
    method: 'POST',
    ...options,
  });
}

export const syncCodeChefStats = refreshCodeChefStats;

/**
 * Reset CodeChef profile configuration back to sample demonstration mode
 */
export async function resetCodeChefConfig(options = {}) {
  return fetchApi('/api/codechef/config', {
    method: 'DELETE',
    ...options,
  });
}

/**
 * Retrieve database connectivity, migration history, and storage telemetry
 */
export async function getDatabaseStatus(options = {}) {
  return fetchApi('/api/database/status', options);
}

