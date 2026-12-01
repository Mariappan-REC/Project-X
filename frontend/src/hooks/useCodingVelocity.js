import { useState, useEffect, useCallback, useRef } from 'react';
import { getVelocity } from '../services/analyticsApi';

/**
 * Reusable hook for coding velocity and pacing metrics
 * @param {Object} filters - { platform, from, to }
 */
export function useCodingVelocity(filters = {}) {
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

    async function loadVelocity() {
      setLoading(true);
      setError(null);

      try {
        const result = await getVelocity(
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
          setError(err.message || 'Failed to load coding velocity.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadVelocity();

    return () => {
      abortController.abort();
    };
  }, [platform, from, to, retryKey]);

  const isEmpty = !data || (data.observationPointsCount === 0);
  const isInsufficientData = data?.weeklyProgress?.status === 'INSUFFICIENT_DATA';

  return {
    data,
    loading,
    error,
    refresh,
    isEmpty,
    isInsufficientData,
  };
}
