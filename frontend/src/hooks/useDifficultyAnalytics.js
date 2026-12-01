import { useState, useEffect, useCallback, useRef } from 'react';
import { getDifficulty } from '../services/analyticsApi';

/**
 * Reusable hook for platform-specific difficulty distributions and progression
 * @param {Object} filters - { platform, from, to }
 */
export function useDifficultyAnalytics(filters = {}) {
  const { platform, from, to } = filters;
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [retryKey, setRetryKey] = useState(0);
  const latestReqId = useRef(0);

  const refresh = useCallback(() => {
    setRetryKey(k => k + 1);
  }, []);

  useEffect(() => {
    const abortController = new AbortController();
    const reqId = ++latestReqId.current;

    async function loadDifficulty() {
      setLoading(true);
      setError(null);

      try {
        const result = await getDifficulty(
          { platform, from, to },
          { signal: abortController.signal }
        );

        if (reqId === latestReqId.current) {
          setData(result);
          setError(null);
        }
      } catch (err) {
        if (err.name === 'AbortError') return;
        if (reqId === latestReqId.current) {
          setError(err.message || 'Failed to load difficulty analytics.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadDifficulty();

    return () => {
      abortController.abort();
    };
  }, [platform, from, to, retryKey]);

  const isEmpty = !data || !data.latestBreakdownByPlatform || Object.keys(data.latestBreakdownByPlatform).length === 0;
  const isUnavailable = !loading && !error && isEmpty;

  return {
    data,
    loading,
    error,
    refresh,
    isEmpty,
    isUnavailable,
  };
}
