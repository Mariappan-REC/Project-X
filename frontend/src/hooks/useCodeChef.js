import { useState, useEffect, useCallback } from 'react';
import {
  getCodeChefStats,
  getCodeChefConfig,
  updateCodeChefConfig,
  importCodeChefStats,
  refreshCodeChefStats,
  resetCodeChefConfig,
} from '../services/api';

const CODECHEF_CACHE_KEY = 'projectx_codechef_cache';
const CODECHEF_CONFIG_KEY = 'projectx_codechef_config';

function getInitialCodeChefStats() {
  try {
    const cached = localStorage.getItem(CODECHEF_CACHE_KEY);
    if (cached) {
      const parsed = JSON.parse(cached);
      return { ...parsed, provenance: 'STALE', isOffline: true, isStale: true };
    }
  } catch {
    // Ignore cache parse error
  }
  return null;
}

function getInitialCodeChefConfig() {
  try {
    const cached = localStorage.getItem(CODECHEF_CONFIG_KEY);
    if (cached) {
      return JSON.parse(cached);
    }
  } catch {
    // Ignore cache parse error
  }
  return { username: '', configured: false };
}

export function useCodeChef() {
  const [stats, setStats] = useState(getInitialCodeChefStats);
  const [config, setConfig] = useState(getInitialCodeChefConfig);
  const [loading, setLoading] = useState(!stats);
  const [syncing, setSyncing] = useState(false);
  const [error, setError] = useState(null);
  const [actionSuccess, setActionSuccess] = useState(null);

  const loadData = useCallback(async (signal) => {
    try {
      setLoading(true);
      setError(null);
      const [statsData, configData] = await Promise.all([
        getCodeChefStats({ signal }),
        getCodeChefConfig({ signal }),
      ]);
      setStats(statsData);
      setConfig(configData);
      try {
        localStorage.setItem(CODECHEF_CACHE_KEY, JSON.stringify(statsData));
        localStorage.setItem(CODECHEF_CONFIG_KEY, JSON.stringify(configData));
      } catch {
        // Ignore storage write issues
      }
    } catch (err) {
      if (err.name !== 'AbortError') {
        setError(err.message || 'Failed to load CodeChef profile data');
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
          getCodeChefStats({ signal: controller.signal }),
          getCodeChefConfig({ signal: controller.signal }),
        ]);
        if (isCurrent) {
          setStats(statsData);
          setConfig(configData);
          setError(null);
          try {
            localStorage.setItem(CODECHEF_CACHE_KEY, JSON.stringify(statsData));
            localStorage.setItem(CODECHEF_CONFIG_KEY, JSON.stringify(configData));
          } catch {
            // Ignore storage write issues
          }
        }
      } catch (err) {
        if (isCurrent && err.name !== 'AbortError') {
          setError(err.message || 'Failed to load CodeChef profile data');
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
      const updatedConfig = await updateCodeChefConfig(usernameOrUrl);
      setConfig(updatedConfig);
      const latestStats = await getCodeChefStats();
      setStats(latestStats);
      setActionSuccess(`CodeChef handle '${updatedConfig.username}' configured successfully.`);
      return true;
    } catch (err) {
      setError(err.message || 'Failed to update CodeChef handle.');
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
      const imported = await importCodeChefStats(payload);
      setStats(imported);
      const latestConfig = await getCodeChefConfig();
      setConfig(latestConfig);
      setActionSuccess('Personal CodeChef statistics imported successfully.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to import CodeChef statistics.');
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
      const refreshed = await refreshCodeChefStats();
      setStats(refreshed);
      const latestConfig = await getCodeChefConfig();
      setConfig(latestConfig);
      setActionSuccess('Synchronized CodeChef profile.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to sync CodeChef stats.');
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
      await resetCodeChefConfig();
      await loadData();
      setActionSuccess('Reset CodeChef to sample demonstration mode.');
      return true;
    } catch (err) {
      setError(err.message || 'Failed to reset CodeChef configuration.');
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
