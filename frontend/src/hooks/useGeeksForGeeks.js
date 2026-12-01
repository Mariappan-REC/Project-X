import { useState, useEffect, useCallback } from 'react';
import {
  getGeeksForGeeksStats,
  getGeeksForGeeksConfig,
  updateGeeksForGeeksConfig,
  importGeeksForGeeksStats,
  refreshGeeksForGeeksStats,
  resetGeeksForGeeksConfig,
} from '../services/api';

const GFG_CACHE_KEY = 'projectx_gfg_cache';
const GFG_CONFIG_KEY = 'projectx_gfg_config';

function getInitialGeeksForGeeksStats() {
  try {
    const cached = localStorage.getItem(GFG_CACHE_KEY);
    if (cached) {
      const parsed = JSON.parse(cached);
      return { ...parsed, provenance: 'STALE', isOffline: true, isStale: true };
    }
  } catch {
    // Ignore cache parse error
  }
  return null;
}

function getInitialGeeksForGeeksConfig() {
  try {
    const cached = localStorage.getItem(GFG_CONFIG_KEY);
    if (cached) {
      return JSON.parse(cached);
    }
  } catch {
    // Ignore cache parse error
  }
  return { username: 'user_projectx' };
}

export function useGeeksForGeeks() {
  const [stats, setStats] = useState(getInitialGeeksForGeeksStats);
  const [config, setConfig] = useState(getInitialGeeksForGeeksConfig);
  const [loading, setLoading] = useState(!stats);
  const [syncing, setSyncing] = useState(false);
  const [error, setError] = useState(null);
  const [actionSuccess, setActionSuccess] = useState(null);

  const loadData = useCallback(async (signal) => {
    try {
      setLoading(true);
      setError(null);
      const [statsData, configData] = await Promise.all([
        getGeeksForGeeksStats({ signal }),
        getGeeksForGeeksConfig({ signal }),
      ]);
      setStats(statsData);
      setConfig(configData);
      try {
        localStorage.setItem(GFG_CACHE_KEY, JSON.stringify(statsData));
        localStorage.setItem(GFG_CONFIG_KEY, JSON.stringify(configData));
      } catch {
        // Ignore storage write issues
      }
    } catch (err) {
      if (err.name !== 'AbortError') {
        setError(err.message || 'Failed to load GeeksforGeeks profile data');
        setStats((prev) => {
          if (prev) {
            return {
              ...prev,
              provenance: 'STALE',
              isOffline: true,
              isStale: true,
              errorMessage: 'Backend is offline. Displaying last verified statistics.',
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
          getGeeksForGeeksStats({ signal: controller.signal }),
          getGeeksForGeeksConfig({ signal: controller.signal }),
        ]);
        if (isCurrent) {
          setStats(statsData);
          setConfig(configData);
          setError(null);
          try {
            localStorage.setItem(GFG_CACHE_KEY, JSON.stringify(statsData));
            localStorage.setItem(GFG_CONFIG_KEY, JSON.stringify(configData));
          } catch {
            // Ignore storage write issues
          }
        }
      } catch (err) {
        if (isCurrent && err.name !== 'AbortError') {
          setError(err.message || 'Failed to load GeeksforGeeks profile data');
          setStats((prev) => {
            if (prev) {
              return {
                ...prev,
                provenance: 'STALE',
                isOffline: true,
                isStale: true,
                errorMessage: 'Backend is offline. Displaying last verified statistics.',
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

  const updateHandle = async (usernameOrUrl) => {
    try {
      setSyncing(true);
      setError(null);
      setActionSuccess(null);
      const updatedConfig = await updateGeeksForGeeksConfig(usernameOrUrl);
      setConfig(updatedConfig);
      const latestStats = await getGeeksForGeeksStats();
      setStats(latestStats);
      setActionSuccess(`GeeksforGeeks handle '${updatedConfig.username}' configured successfully.`);
      return true;
    } catch (err) {
      setError(err.message || 'Failed to update GeeksforGeeks handle.');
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
      const imported = await importGeeksForGeeksStats(payload);
      setStats(imported);
      const latestConfig = await getGeeksForGeeksConfig();
      setConfig(latestConfig);
      setActionSuccess('Personal GeeksforGeeks statistics imported successfully.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to import GeeksforGeeks statistics.');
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
      const refreshed = await refreshGeeksForGeeksStats();
      setStats(refreshed);
      const latestConfig = await getGeeksForGeeksConfig();
      setConfig(latestConfig);
      setActionSuccess('Synchronized GeeksforGeeks profile.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to sync GeeksforGeeks stats.');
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
      await resetGeeksForGeeksConfig();
      await loadData();
      setActionSuccess('Reset GeeksforGeeks to sample demonstration mode.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to reset GeeksforGeeks configuration.');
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
