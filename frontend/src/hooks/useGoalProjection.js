import { useState, useEffect, useCallback, useRef } from 'react';
import { getGoalProjection } from '../services/analyticsApi';

/**
 * Reusable hook for goal projection and pacing analytics
 * @param {Object} params - { platform, targetSolved, dailyPace, targetDate }
 * @param {number} debounceMs - Optional debounce delay in ms (defaults to 250ms)
 */
export function useGoalProjection(params = {}, debounceMs = 250) {
  const { platform, targetSolved, dailyPace, targetDate } = params;
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [retryKey, setRetryKey] = useState(0);
  const latestReqId = useRef(0);

  const refresh = useCallback(() => {
    setRetryKey(k => k + 1);
  }, []);

  const isValidTarget = targetSolved !== undefined && targetSolved !== null && !isNaN(Number(targetSolved));

  useEffect(() => {
    if (!isValidTarget) {
      return;
    }

    const abortController = new AbortController();
    const reqId = ++latestReqId.current;

    const timer = setTimeout(async () => {
      setLoading(true);
      setError(null);

      try {
        const result = await getGoalProjection(
          { platform, targetSolved, dailyPace, targetDate },
          { signal: abortController.signal }
        );

        if (reqId === latestReqId.current) {
          setData(result);
          setError(null);
        }
      } catch (err) {
        if (err.name === 'AbortError') return;
        if (reqId === latestReqId.current) {
          setError(err.message || 'Failed to calculate goal projection.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }, debounceMs);

    return () => {
      clearTimeout(timer);
      abortController.abort();
    };
  }, [platform, targetSolved, dailyPace, targetDate, retryKey, debounceMs, isValidTarget]);

  return {
    data: isValidTarget ? data : null,
    loading: isValidTarget ? loading : false,
    error,
    refresh,
  };
}
