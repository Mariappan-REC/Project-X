import { useState, useEffect, useCallback, useRef } from 'react';
import { getSyncLogs } from '../services/historyApi';

/**
 * Reusable hook for historical sync logs and audit trail
 * @param {Object} initialFilters - { platform, syncStatus, eventType, from, to, page, size }
 */
export function useSyncHistory(initialFilters = {}) {
  const [filters, setFilters] = useState(initialFilters);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [retryKey, setRetryKey] = useState(0);
  const latestReqId = useRef(0);

  const { platform, syncStatus, eventType, from, to, page = 0, size = 10 } = filters;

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

    async function loadLogs() {
      setLoading(true);
      setError(null);

      try {
        const result = await getSyncLogs(
          { platform, syncStatus, eventType, from, to, page, size },
          { signal: abortController.signal }
        );

        if (reqId === latestReqId.current) {
          setData(result);
          setError(null);
        }
      } catch (err) {
        if (err.name === 'AbortError') return;
        if (reqId === latestReqId.current) {
          setError(err.message || 'Failed to load sync history.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadLogs();

    return () => {
      abortController.abort();
    };
  }, [platform, syncStatus, eventType, from, to, page, size, retryKey]);

  return {
    data,
    logs: data?.content || [],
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
