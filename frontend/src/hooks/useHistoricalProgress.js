import { useState, useEffect, useCallback, useRef } from 'react';
import { getProgress } from '../services/historyApi';

/**
 * Reusable hook for historical progress trajectory
 * @param {Object} filters - { platform, from, to }
 */
export function useHistoricalProgress(filters = {}) {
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

    async function loadProgress() {
      setLoading(true);
      setError(null);

      try {
        const result = await getProgress(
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
          setError(err.message || 'Failed to load historical progress.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadProgress();

    return () => {
      abortController.abort();
    };
  }, [platform, from, to, retryKey]);

  const isEmpty = !data || data.availableObservations === 0;

  return {
    data,
    loading,
    error,
    refresh,
    isEmpty,
  };
}
