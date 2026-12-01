import React, { useState } from 'react';
import { 
  History, 
  CheckCircle2, 
  XCircle, 
  RefreshCw, 
  Filter, 
  ChevronLeft, 
  ChevronRight, 
  ShieldCheck,
  AlertTriangle
} from 'lucide-react';
import { useSyncHistory } from '../hooks/useSyncHistory';

const PLATFORM_OPTIONS = [
  { value: 'ALL', label: 'All Platforms' },
  { value: 'LEETCODE', label: 'LeetCode' },
  { value: 'GEEKSFORGEEKS', label: 'GeeksforGeeks' },
  { value: 'CODECHEF', label: 'CodeChef' },
];

const STATUS_OPTIONS = [
  { value: 'ALL', label: 'All Outcomes' },
  { value: 'SUCCESS', label: 'Success Only' },
  { value: 'FAILED', label: 'Failed Only' },
];

const EVENT_TYPE_OPTIONS = [
  { value: 'ALL', label: 'All Event Types' },
  { value: 'LIVE_SYNC', label: 'Live Sync' },
  { value: 'MANUAL_IMPORT', label: 'Manual Import' },
  { value: 'MIGRATION', label: 'Migration' },
  { value: 'RECOVERY', label: 'Recovery' },
];

function formatDuration(ms) {
  if (ms === null || ms === undefined) return '—';
  if (ms < 1000) return `${ms}ms`;
  return `${(ms / 1000).toFixed(2)}s`;
}

function formatTimestamp(isoStr) {
  if (!isoStr) return '—';
  try {
    const d = new Date(isoStr);
    return d.toLocaleString();
  } catch {
    return isoStr;
  }
}

export function SyncHistoryViewer() {
  const [platform, setPlatform] = useState('ALL');
  const [syncStatus, setSyncStatus] = useState('ALL');
  const [eventType, setEventType] = useState('ALL');
  const [page, setPage] = useState(0);

  const {
    logs,
    totalElements,
    totalPages,
    loading,
    error,
    refresh,
    isEmpty
  } = useSyncHistory({
    platform,
    syncStatus,
    eventType,
    page,
    size: 10,
  });

  const handlePlatformChange = (e) => {
    setPlatform(e.target.value);
    setPage(0);
  };

  const handleStatusChange = (e) => {
    setSyncStatus(e.target.value);
    setPage(0);
  };

  const handleEventTypeChange = (e) => {
    setEventType(e.target.value);
    setPage(0);
  };

  return (
    <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
      {/* Header and Filter Bar */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <div className="p-2 rounded-lg bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <History className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
                Synchronization &amp; Audit History
              </h3>
              <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-purple-500/10 text-purple-600 dark:text-purple-400 border border-purple-500/20">
                MySQL sync_logs
              </span>
            </div>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Audit trail of platform synchronizations, manual imports, migrations, and durability recovery events
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2 self-start sm:self-auto">
          <span className="text-xs text-slate-500 dark:text-slate-400 font-mono">
            {totalElements} Events Logged
          </span>
          <button
            onClick={refresh}
            title="Refresh sync audit logs"
            className="p-1.5 rounded-md text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 transition-colors"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {/* Filters Strip */}
      <div className="flex flex-wrap items-center gap-2 p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] text-xs">
        <div className="flex items-center gap-1.5 text-slate-500 dark:text-slate-400 font-medium">
          <Filter className="w-3.5 h-3.5 text-purple-500" />
          <span>Filters:</span>
        </div>

        {/* Platform Selector */}
        <select
          value={platform}
          onChange={handlePlatformChange}
          className="px-2.5 py-1 rounded border border-slate-200 dark:border-white/10 bg-white dark:bg-[#0f1219] text-slate-800 dark:text-slate-200"
        >
          {PLATFORM_OPTIONS.map(opt => (
            <option key={opt.value} value={opt.value}>{opt.label}</option>
          ))}
        </select>

        {/* Outcome Selector */}
        <select
          value={syncStatus}
          onChange={handleStatusChange}
          className="px-2.5 py-1 rounded border border-slate-200 dark:border-white/10 bg-white dark:bg-[#0f1219] text-slate-800 dark:text-slate-200"
        >
          {STATUS_OPTIONS.map(opt => (
            <option key={opt.value} value={opt.value}>{opt.label}</option>
          ))}
        </select>

        {/* Event Type Selector */}
        <select
          value={eventType}
          onChange={handleEventTypeChange}
          className="px-2.5 py-1 rounded border border-slate-200 dark:border-white/10 bg-white dark:bg-[#0f1219] text-slate-800 dark:text-slate-200"
        >
          {EVENT_TYPE_OPTIONS.map(opt => (
            <option key={opt.value} value={opt.value}>{opt.label}</option>
          ))}
        </select>

        {(platform !== 'ALL' || syncStatus !== 'ALL' || eventType !== 'ALL') && (
          <button
            onClick={() => {
              setPlatform('ALL');
              setSyncStatus('ALL');
              setEventType('ALL');
              setPage(0);
            }}
            className="text-[11px] text-purple-600 dark:text-purple-400 hover:underline ml-auto"
          >
            Reset Filters
          </button>
        )}
      </div>

      {/* Sync Logs Table */}
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs border-collapse">
          <thead>
            <tr className="border-b border-slate-200 dark:border-white/[0.08] text-slate-400 dark:text-slate-500">
              <th className="py-2.5 px-3 font-semibold">Timestamp</th>
              <th className="py-2.5 px-3 font-semibold">Platform</th>
              <th className="py-2.5 px-3 font-semibold">Event Type</th>
              <th className="py-2.5 px-3 font-semibold">Status</th>
              <th className="py-2.5 px-3 font-semibold">Provider Used</th>
              <th className="py-2.5 px-3 font-semibold text-right">Duration</th>
              <th className="py-2.5 px-3 font-semibold">Telemetry &amp; Audit Message</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-white/[0.04]">
            {loading && logs.length === 0 ? (
              <tr>
                <td colSpan={7} className="py-8 text-center text-slate-400 text-xs">
                  <RefreshCw className="w-4 h-4 animate-spin inline-block mr-2 text-purple-500" />
                  Loading sync logs...
                </td>
              </tr>
            ) : error ? (
              <tr>
                <td colSpan={7} className="py-8 text-center text-rose-500 text-xs">
                  <AlertTriangle className="w-4 h-4 inline-block mr-2" />
                  {error}
                </td>
              </tr>
            ) : isEmpty ? (
              <tr>
                <td colSpan={7} className="py-8 text-center text-slate-400 text-xs">
                  No synchronization logs recorded for the selected filter criteria.
                </td>
              </tr>
            ) : (
              logs.map((log) => {
                const isSuccess = log.syncStatus === 'SUCCESS';
                const isFailed = log.syncStatus === 'FAILED';

                return (
                  <tr key={log.id} className="hover:bg-slate-50 dark:hover:bg-white/[0.02] transition-colors">
                    <td className="py-2.5 px-3 font-mono text-slate-600 dark:text-slate-300 whitespace-nowrap">
                      {formatTimestamp(log.startedAt || log.createdAt)}
                    </td>
                    <td className="py-2.5 px-3 whitespace-nowrap">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                        log.platform === 'LEETCODE' ? 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20' :
                        log.platform === 'GEEKSFORGEEKS' ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20' :
                        log.platform === 'CODECHEF' ? 'bg-amber-700/10 text-amber-700 dark:text-amber-500 border border-amber-700/20' :
                        'bg-slate-100 dark:bg-white/[0.05] text-slate-500'
                      }`}>
                        {log.platform || 'SYSTEM'}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 whitespace-nowrap">
                      <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-slate-100 dark:bg-white/[0.04] text-slate-700 dark:text-slate-300 border border-slate-200/60 dark:border-white/[0.05]">
                        {log.eventType || 'UNKNOWN'}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 whitespace-nowrap">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold inline-flex items-center gap-1 ${
                        isSuccess ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20' :
                        isFailed ? 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20' :
                        'bg-amber-500/10 text-amber-600 dark:text-amber-400'
                      }`}>
                        {isSuccess && <CheckCircle2 className="w-3 h-3" />}
                        {isFailed && <XCircle className="w-3 h-3" />}
                        {log.syncStatus}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 font-mono text-[11px] text-slate-500 dark:text-slate-400 max-w-[140px] truncate">
                      {log.providerUsed || '—'}
                    </td>
                    <td className="py-2.5 px-3 text-right font-mono text-slate-600 dark:text-slate-300">
                      {formatDuration(log.durationMs)}
                    </td>
                    <td className="py-2.5 px-3 text-slate-600 dark:text-slate-300 max-w-xs break-words">
                      {log.message && <div className="text-[11px]">{log.message}</div>}
                      {log.errorMessage && (
                        <div className="text-[11px] text-rose-600 dark:text-rose-400 font-mono mt-0.5 bg-rose-500/10 p-1.5 rounded border border-rose-500/20">
                          {log.errorMessage}
                        </div>
                      )}
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>

      {/* Pagination Bar */}
      {totalPages > 1 && (
        <div className="flex items-center justify-between pt-2 border-t border-slate-100 dark:border-white/[0.04] text-xs">
          <span className="text-slate-500 dark:text-slate-400">
            Page <span className="font-semibold text-slate-900 dark:text-white font-mono">{page + 1}</span> of <span className="font-semibold font-mono">{totalPages}</span>
          </span>
          <div className="flex items-center gap-2">
            <button
              onClick={() => setPage(page - 1)}
              disabled={page <= 0 || loading}
              className="px-2.5 py-1 rounded border border-slate-200 dark:border-white/10 bg-white dark:bg-[#141823] text-slate-600 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-white/[0.05] disabled:opacity-40 disabled:pointer-events-none flex items-center gap-1"
            >
              <ChevronLeft className="w-3.5 h-3.5" /> Previous
            </button>
            <button
              onClick={() => setPage(page + 1)}
              disabled={page >= totalPages - 1 || loading}
              className="px-2.5 py-1 rounded border border-slate-200 dark:border-white/10 bg-white dark:bg-[#141823] text-slate-600 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-white/[0.05] disabled:opacity-40 disabled:pointer-events-none flex items-center gap-1"
            >
              Next <ChevronRight className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      )}

      {/* Security Footnote */}
      <div className="flex items-center gap-2 text-[11px] text-slate-500 dark:text-slate-400 pt-1">
        <ShieldCheck className="w-3.5 h-3.5 text-emerald-500 shrink-0" />
        <span>
          Data sanitization active: API tokens, cookies, passwords, and internal connection strings are masked from audit logs.
        </span>
      </div>
    </div>
  );
}
