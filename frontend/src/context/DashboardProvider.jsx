import React, { useState, useEffect, useCallback } from 'react';
import { DashboardContext } from './DashboardContext';
import { getDashboardStats } from '../services/api';

const DASHBOARD_CACHE_KEY = 'projectx_dashboard_cache';

function getInitialDashboardData() {
  try {
    const cached = localStorage.getItem(DASHBOARD_CACHE_KEY);
    if (cached) {
      const parsed = JSON.parse(cached);
      return { ...parsed, isStale: true, isOffline: true };
    }
  } catch {
    // Ignore storage parse issues
  }
  return null;
}

export function DashboardProvider({ children }) {
  const [data, setData] = useState(getInitialDashboardData);
  const [loading, setLoading] = useState(!data);
  const [error, setError] = useState(null);
  const [lastFetched, setLastFetched] = useState(null);
  const [connectionStatus, setConnectionStatus] = useState('connecting');
  const [refreshTrigger, setRefreshTrigger] = useState(0);

  const refresh = useCallback(() => {
    setLoading(true);
    setConnectionStatus('connecting');
    setError(null);
    setRefreshTrigger((prev) => prev + 1);
  }, []);

  useEffect(() => {
    let isCurrent = true;
    const controller = new AbortController();

    async function executeFetch() {
      try {
        const result = await getDashboardStats({ signal: controller.signal });

        if (isCurrent) {
          if (!result || typeof result !== 'object') {
            throw new Error('Invalid response structure received from backend.');
          }

          setData(result);
          setConnectionStatus('connected');
          setLastFetched(new Date());
          setError(null);
          setLoading(false);

          try {
            localStorage.setItem(DASHBOARD_CACHE_KEY, JSON.stringify(result));
          } catch {
            // Ignore storage write issues
          }
        }
      } catch (err) {
        if (isCurrent) {
          if (err.name === 'AbortError' || err.message === 'The user aborted a request.') {
            return;
          }
          setError(err.message || 'Failed to communicate with backend server.');
          setConnectionStatus('disconnected');
          setLoading(false);

          // Preserve existing personal data and mark as stale/offline instead of wiping
          setData((prev) => {
            if (prev) {
              return { ...prev, isStale: true, isOffline: true };
            }
            return null;
          });
        }
      }
    }

    executeFetch();

    return () => {
      isCurrent = false;
      controller.abort();
    };
  }, [refreshTrigger]);

  const value = {
    data,
    loading,
    error,
    lastFetched,
    connectionStatus,
    isOffline: connectionStatus === 'disconnected',
    refresh,
  };

  return (
    <DashboardContext.Provider value={value}>
      {children}
    </DashboardContext.Provider>
  );
}
