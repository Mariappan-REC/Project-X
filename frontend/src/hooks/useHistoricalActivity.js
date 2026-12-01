import { useState, useEffect, useCallback, useMemo, useRef } from 'react';
import { getActivity } from '../services/historyApi';

/**
 * Reusable hook for historical activity records and calendar aggregation
 * @param {Object} initialFilters - { platform, accountId, activityType, from, to, page, size }
 */
export function useHistoricalActivity(initialFilters = {}) {
  const [filters, setFilters] = useState(initialFilters);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [retryKey, setRetryKey] = useState(0);
  const latestReqId = useRef(0);

  const { platform, accountId, activityType, from, to, page = 0, size = 100 } = filters;

  const refresh = useCallback(() => {
    setRetryKey(k => k + 1);
  }, []);

  const setPage = useCallback((newPage) => {
    setFilters(f => ({ ...f, page: newPage }));
  }, []);

  const updateFilters = useCallback((newFilters) => {
    setFilters(f => ({ ...f, ...newFilters, page: 0 }));
  }, []);

  useEffect(() => {
    const abortController = new AbortController();
    const reqId = ++latestReqId.current;

    async function loadActivity() {
      setLoading(true);
      setError(null);

      try {
        const result = await getActivity(
          { platform, accountId, activityType, from, to, page, size },
          { signal: abortController.signal }
        );

        if (reqId === latestReqId.current) {
          setData(result);
          setError(null);
        }
      } catch (err) {
        if (err.name === 'AbortError') return;
        if (reqId === latestReqId.current) {
          setError(err.message || 'Failed to load historical activity records.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadActivity();

    return () => {
      abortController.abort();
    };
  }, [platform, accountId, activityType, from, to, page, size, retryKey]);

  // Aggregates activity records into { [date]: totalCount } calendar format for SubmissionHeatmap
  const calendarMap = useMemo(() => {
    const map = {};
    if (!data?.content) return map;
    for (const record of data.content) {
      if (record.activityDate) {
        const count = Number(record.activityCount) || 1;
        map[record.activityDate] = (map[record.activityDate] || 0) + count;
      }
    }
    return map;
  }, [data]);

  return {
    data,
    records: data?.content || [],
    calendarMap,
    unifiedActiveDays: data?.unifiedActiveDays ?? 0,
    semanticsNote: data?.metricSemanticsNote || null,
    totalElements: data?.totalElements || 0,
    totalPages: data?.totalPages || 0,
    page: data?.page ?? page,
    setPage,
    updateFilters,
    loading,
    error,
    refresh,
    isEmpty: !data || data.totalElements === 0,
  };
}
