import { useState, useEffect, useCallback, useRef } from 'react';
import { getSummary } from '../services/analyticsApi';

/**
 * Reusable hook for analytics summary KPIs
 * @param {Object} filters - { platform, from, to }
 */
export function useAnalyticsSummary(filters = {}) {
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

    async function loadSummary() {
      setLoading(true);
      setError(null);

      try {
        const result = await getSummary(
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
          setError(err.message || 'Failed to load analytics summary.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadSummary();

    return () => {
      abortController.abort();
    };
  }, [platform, from, to, retryKey]);

  const isEmpty = !data || data.latestRecordedSolved === 0;

  return {
    data,
    loading,
    error,
    refresh,
    isEmpty,
  };
}
