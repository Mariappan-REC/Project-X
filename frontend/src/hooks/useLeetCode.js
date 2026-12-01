import { useState, useEffect, useCallback } from 'react';
import {
  getLeetCodeStats,
  getLeetCodeConfig,
  updateLeetCodeConfig,
  importLeetCodeStats,
  refreshLeetCodeStats,
  resetLeetCodeConfig,
} from '../services/api';

const LC_CACHE_KEY = 'projectx_leetcode_cache';
const LC_CONFIG_KEY = 'projectx_leetcode_config';

function getInitialLeetCodeStats() {
  try {
    const cached = localStorage.getItem(LC_CACHE_KEY);
    if (cached) {
      const parsed = JSON.parse(cached);
      return { ...parsed, provenance: 'STALE', isOffline: true, isStale: true };
    }
  } catch {
    // Ignore cache parse error
  }
  return null;
}

function getInitialLeetCodeConfig() {
  try {
    const cached = localStorage.getItem(LC_CONFIG_KEY);
    if (cached) {
      return JSON.parse(cached);
    }
  } catch {
    // Ignore cache parse error
  }
  return { username: 'user_projectx' };
}

export function useLeetCode() {
  const [stats, setStats] = useState(getInitialLeetCodeStats);
  const [config, setConfig] = useState(getInitialLeetCodeConfig);
  const [loading, setLoading] = useState(!stats);
  const [syncing, setSyncing] = useState(false);
  const [error, setError] = useState(null);
  const [actionSuccess, setActionSuccess] = useState(null);

  const loadData = useCallback(async (signal) => {
    try {
      setLoading(true);
      setError(null);
      const [statsData, configData] = await Promise.all([
        getLeetCodeStats({ signal }),
        getLeetCodeConfig({ signal }),
      ]);
      setStats(statsData);
      setConfig(configData);
      try {
        localStorage.setItem(LC_CACHE_KEY, JSON.stringify(statsData));
        localStorage.setItem(LC_CONFIG_KEY, JSON.stringify(configData));
      } catch {
        // Ignore storage write issues
      }
    } catch (err) {
      if (err.name !== 'AbortError') {
        setError(err.message || 'Failed to load LeetCode profile data');
        setStats((prev) => {
          if (prev) {
            return {
              ...prev,
              provenance: 'STALE',
              isOffline: true,
              isStale: true,
              errorMessage: 'Backend is offline. Displaying last verified personal statistics.',
            };
          }
          return null;
        });
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let isCurrent = true;
    const controller = new AbortController();

    async function execute() {
      try {
        setLoading(true);
        const [statsData, configData] = await Promise.all([
          getLeetCodeStats({ signal: controller.signal }),
          getLeetCodeConfig({ signal: controller.signal }),
        ]);
        if (isCurrent) {
          setStats(statsData);
          setConfig(configData);
          setError(null);
          try {
            localStorage.setItem(LC_CACHE_KEY, JSON.stringify(statsData));
            localStorage.setItem(LC_CONFIG_KEY, JSON.stringify(configData));
          } catch {
            // Ignore storage write issues
          }
        }
      } catch (err) {
        if (isCurrent && err.name !== 'AbortError') {
          setError(err.message || 'Failed to load LeetCode profile data');
          setStats((prev) => {
            if (prev) {
              return {
                ...prev,
                provenance: 'STALE',
                isOffline: true,
                isStale: true,
                errorMessage: 'Backend is offline. Displaying last verified personal statistics.',
              };
            }
            return null;
          });
        }
      } finally {
        if (isCurrent) {
          setLoading(false);
        }
      }
    }

    execute();
    return () => {
      isCurrent = false;
      controller.abort();
    };
  }, []);

  const updateHandle = async (username) => {
    try {
      setSyncing(true);
      setError(null);
      setActionSuccess(null);
      const updatedConfig = await updateLeetCodeConfig(username);
      setConfig(updatedConfig);
      // Fetch latest stats after updating handle
      const latestStats = await getLeetCodeStats();
      setStats(latestStats);
      setActionSuccess(`LeetCode handle '${username}' configured successfully.`);
      return true;
    } catch (err) {
      setError(err.message || 'Failed to update LeetCode handle.');
      return false;
    } finally {
      setSyncing(false);
    }
  };

  const importData = async (payload) => {
    try {
      setSyncing(true);
      setError(null);
      setActionSuccess(null);
      const imported = await importLeetCodeStats(payload);
      setStats(imported);
      const latestConfig = await getLeetCodeConfig();
      setConfig(latestConfig);
      setActionSuccess('Personal LeetCode statistics imported successfully.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to import statistics.');
      return false;
    } finally {
      setSyncing(false);
    }
  };

  const refresh = async () => {
    try {
      setSyncing(true);
      setError(null);
      setActionSuccess(null);
      const refreshed = await refreshLeetCodeStats();
      setStats(refreshed);
      const latestConfig = await getLeetCodeConfig();
      setConfig(latestConfig);
      setActionSuccess('Synchronized LeetCode profile.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to sync LeetCode stats.');
      return false;
    } finally {
      setSyncing(false);
    }
  };

  const resetToSample = async () => {
    try {
      setSyncing(true);
      setError(null);
      setActionSuccess(null);
      await resetLeetCodeConfig();
      await loadData();
      setActionSuccess('Reset to sample demonstration mode.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to reset LeetCode configuration.');
      return false;
    } finally {
      setSyncing(false);
    }
  };

  return {
    stats,
    config,
    loading,
    syncing,
    error,
    actionSuccess,
    clearMessages: () => {
      setError(null);
      setActionSuccess(null);
    },
    updateHandle,
    importData,
    refresh,
    resetToSample,
  };
}
