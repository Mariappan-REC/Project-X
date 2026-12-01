import { useState, useEffect, useCallback, useRef } from 'react';
import { getContests } from '../services/historyApi';

/**
 * Reusable hook for historical contest records
 * @param {Object} initialFilters - { platform, accountId, from, to, page, size }
 */
export function useHistoricalContests(initialFilters = {}) {
  const [filters, setFilters] = useState(initialFilters);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [retryKey, setRetryKey] = useState(0);
  const latestReqId = useRef(0);

  const { platform, accountId, from, to, page = 0, size = 20 } = filters;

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

    async function loadContests() {
      setLoading(true);
      setError(null);

      try {
        const result = await getContests(
          { platform, accountId, from, to, page, size },
          { signal: abortController.signal }
        );

        if (reqId === latestReqId.current) {
          setData(result);
          setError(null);
        }
      } catch (err) {
        if (err.name === 'AbortError') return;
        if (reqId === latestReqId.current) {
          setError(err.message || 'Failed to load historical contests.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadContests();

    return () => {
      abortController.abort();
    };
  }, [platform, accountId, from, to, page, size, retryKey]);

  return {
    data,
    contests: data?.content || [],
    totalElements: data?.totalElements || 0,
    totalPages: data?.totalPages || 0,
    page: data?.page ?? page,
    size: data?.size ?? size,
    setPage,
    updateFilters,
    loading,
    error,
    refresh,
    isEmpty: !data || data.totalElements === 0,
  };
}
