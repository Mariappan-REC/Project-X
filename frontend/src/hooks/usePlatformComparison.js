import { useState, useEffect, useCallback, useRef } from 'react';
import { getPlatformComparison } from '../services/analyticsApi';

/**
 * Reusable hook for cross-platform side-by-side performance comparison
 * @param {Object} filters - { from, to }
 */
export function usePlatformComparison(filters = {}) {
  const { from, to } = filters;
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

    async function loadComparison() {
      setLoading(true);
      setError(null);

      try {
        const result = await getPlatformComparison(
          { from, to },
          { signal: abortController.signal }
        );

        if (reqId === latestReqId.current) {
          setData(result);
          setError(null);
        }
      } catch (err) {
        if (err.name === 'AbortError') return;
        if (reqId === latestReqId.current) {
          setError(err.message || 'Failed to load platform comparison.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadComparison();

    return () => {
      abortController.abort();
    };
  }, [from, to, retryKey]);

  const isEmpty = !data || !data.platforms || data.platforms.length === 0;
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
