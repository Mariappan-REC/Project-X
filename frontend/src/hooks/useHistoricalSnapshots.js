import { useState, useEffect, useCallback, useRef } from 'react';
import { getSnapshots } from '../services/historyApi';

/**
 * Reusable hook for paginated historical daily snapshots
 * @param {Object} initialFilters - { platform, accountId, from, to, page, size }
 */
export function useHistoricalSnapshots(initialFilters = {}) {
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

  const setSize = useCallback((newSize) => {
    setFilters(f => ({ ...f, size: newSize, page: 0 }));
  }, []);

  const updateFilters = useCallback((newFilters) => {
    setFilters(f => ({ ...f, ...newFilters, page: 0 }));
  }, []);

  useEffect(() => {
    const abortController = new AbortController();
    const reqId = ++latestReqId.current;

    async function loadSnapshots() {
      setLoading(true);
      setError(null);

      try {
        const result = await getSnapshots(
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
          setError(err.message || 'Failed to load historical snapshots.');
        }
      } finally {
        if (reqId === latestReqId.current) {
          setLoading(false);
        }
      }
    }

    loadSnapshots();

    return () => {
      abortController.abort();
    };
  }, [platform, accountId, from, to, page, size, retryKey]);

  return {
    data,
    snapshots: data?.content || [],
    totalElements: data?.totalElements || 0,
    totalPages: data?.totalPages || 0,
    page: data?.page ?? page,
    size: data?.size ?? size,
    setPage,
    setSize,
    updateFilters,
    loading,
    error,
    refresh,
    isEmpty: !data || data.totalElements === 0,
  };
}
