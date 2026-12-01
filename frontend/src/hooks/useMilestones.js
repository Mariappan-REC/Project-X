import { useState, useEffect, useCallback, useRef } from 'react';
import { getMilestones } from '../services/analyticsApi';

/**
 * Reusable hook for dynamically calculated milestone intelligence
 * @param {Object} filters - { platform }
 */
export function useMilestones(filters = {}) {
  const { platform } = filters;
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

    async function loadMilestones() {
      setLoading(true);
      setError(null);

      try {
        const result = await getMilestones(
          { platform },
          { signal: abortController.signal }
        );

        if (reqId === latestReqId.current) {
          setData(result);
          setError(null);
        }
      } catch (err) {
        if (err.name === 'AbortError') return;
        if (reqId === latestReqId.current) {
          setError(err.message || 'Failed to load milestone intelligence.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadMilestones();

    return () => {
      abortController.abort();
    };
  }, [platform, retryKey]);

  return {
    data,
    loading,
    error,
    refresh,
  };
}
