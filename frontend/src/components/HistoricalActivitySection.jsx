import React, { useState, useEffect, useMemo, useRef } from 'react';
import { 
  Activity as ActivityIcon, 
  Calendar, 
  Layers, 
  Info, 
  RefreshCw, 
  ChevronLeft, 
  ChevronRight, 
  CheckCircle2,
  AlertCircle
} from 'lucide-react';
import { SubmissionHeatmap } from './SubmissionHeatmap';
import { getActivity } from '../services/historyApi';
import { useHistoricalActivity } from '../hooks/useHistoricalActivity';
import { PLATFORM_COLORS } from '../utils/constants';

const PLATFORM_FILTERS = [
  { id: 'ALL', label: 'All Platforms (Unified)', color: '#8b5cf6' },
  { id: 'LEETCODE', label: 'LeetCode', color: PLATFORM_COLORS.LEETCODE },
  { id: 'GEEKSFORGEEKS', label: 'GeeksforGeeks', color: PLATFORM_COLORS.GEEKSFORGEEKS },
  { id: 'CODECHEF', label: 'CodeChef', color: PLATFORM_COLORS.CODECHEF },
];

function getDatePresetRange(preset) {
  const today = new Date();
  const format = (d) => d.toISOString().split('T')[0];
  const to = format(today);

  if (preset === '7d') {
    const d = new Date(today);
    d.setDate(d.getDate() - 7);
    return { from: format(d), to };
  }
  if (preset === '30d') {
    const d = new Date(today);
    d.setDate(d.getDate() - 30);
    return { from: format(d), to };
  }
  if (preset === '90d') {
    const d = new Date(today);
    d.setDate(d.getDate() - 90);
    return { from: format(d), to };
  }
  return { from: null, to: null };
}

export function HistoricalActivitySection() {
  const [platform, setPlatform] = useState('ALL');
  const [preset, setPreset] = useState('all');
  const [page, setPage] = useState(0);

  const dateRange = useMemo(() => getDatePresetRange(preset), [preset]);

  // Hook for paginated records table and unified active days
  const {
    records,
    unifiedActiveDays,
    semanticsNote,
    totalElements,
    totalPages,
    loading: tableLoading,
    error: tableError,
    refresh: refreshTable
  } = useHistoricalActivity({
    platform,
    from: dateRange.from,
    to: dateRange.to,
    page,
    size: 20,
  });

  // State for complete historical calendar map across all pages
  const [fullCalendarMap, setFullCalendarMap] = useState({});
  const [calendarLoading, setCalendarLoading] = useState(true);
  const [isCalendarIncomplete, setIsCalendarIncomplete] = useState(false);
  const [calendarError, setCalendarError] = useState(null);
  const calendarReqId = useRef(0);
  const [calendarRetryKey, setCalendarRetryKey] = useState(0);

  // Fetch all pages of activity records with controlled concurrency and incomplete detection
  useEffect(() => {
    let active = true;
    const reqId = ++calendarReqId.current;

    async function loadAllActivity() {
      setIsCalendarIncomplete(false);
      setCalendarError(null);

      try {
        const firstPage = await getActivity({
          platform: platform === 'ALL' ? null : platform,
          from: dateRange.from,
          to: dateRange.to,
          page: 0,
          size: 100,
        });

        if (!active || reqId !== calendarReqId.current) return;

        let allContent = [...(firstPage.content || [])];
        const remainingPages = firstPage.totalPages || 1;

        // Controlled bounded pagination: fetch in small batches of at most 2 concurrent requests
        if (remainingPages > 1) {
          for (let p = 1; p < remainingPages && p < 10; p += 2) {
            const batchPromises = [
              getActivity({
                platform: platform === 'ALL' ? null : platform,
                from: dateRange.from,
                to: dateRange.to,
                page: p,
                size: 100,
              }),
            ];

            if (p + 1 < remainingPages && p + 1 < 10) {
              batchPromises.push(
                getActivity({
                  platform: platform === 'ALL' ? null : platform,
                  from: dateRange.from,
                  to: dateRange.to,
                  page: p + 1,
                  size: 100,
                })
              );
            }

            try {
              const batchResults = await Promise.all(batchPromises);
              if (!active || reqId !== calendarReqId.current) return;

              for (const res of batchResults) {
                if (res?.content) {
                  allContent = allContent.concat(res.content);
                }
              }
            } catch (batchErr) {
              console.warn('Partial calendar fetch failure on batch:', batchErr);
              if (active && reqId === calendarReqId.current) {
                setIsCalendarIncomplete(true);
                setCalendarError('Some historical activity pages could not be retrieved.');
              }
              break;
            }
          }
        }

        const map = {};
        for (const item of allContent) {
          if (item.activityDate) {
            map[item.activityDate] = (map[item.activityDate] || 0) + (Number(item.activityCount) || 1);
          }
        }

        setFullCalendarMap(map);
      } catch (err) {
        console.error('Failed to load activity calendar:', err);
        if (active && reqId === calendarReqId.current) {
          setIsCalendarIncomplete(true);
          setCalendarError('Failed to load historical activity calendar.');
        }
      } finally {
        if (active && reqId === calendarReqId.current) {
          setCalendarLoading(false);
        }
      }
    }

    loadAllActivity();

    return () => {
      active = false;
    };
  }, [platform, dateRange.from, dateRange.to, calendarRetryKey]);

  const activeYears = useMemo(() => {
    const years = new Set();
    for (const dateStr of Object.keys(fullCalendarMap)) {
      const yr = Number(dateStr.split('-')[0]);
      if (!Number.isNaN(yr)) years.add(yr);
    }
    return Array.from(years).sort((a, b) => b - a);
  }, [fullCalendarMap]);

  return (
    <div className="space-y-6 pt-6 border-t border-slate-200 dark:border-white/[0.08]">
      {/* Section Header */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col lg:flex-row lg:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <ActivityIcon className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-base font-bold text-slate-900 dark:text-white">
                Stored Relational Activity &amp; Historical Heatmap
              </h2>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-purple-500/10 text-purple-600 dark:text-purple-400 border border-purple-500/20">
                MySQL Archival Records
              </span>
            </div>
            <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
              Audited persistent submission logs stored in MySQL with distinct calendar day set-union aggregation
            </p>
          </div>
        </div>

        {/* Filter Controls */}
        <div className="flex flex-wrap items-center gap-2">
          {/* Platform Filter Buttons */}
          <div className="flex items-center p-1 rounded-lg bg-slate-100 dark:bg-white/[0.04] border border-slate-200/80 dark:border-white/[0.04]">
            {PLATFORM_FILTERS.map(p => (
              <button
                key={p.id}
                onClick={() => {
                  setPlatform(p.id);
                  setPage(0);
                }}
                className={`px-3 py-1 rounded-md text-xs font-medium transition-all ${
                  platform === p.id
                    ? 'bg-white dark:bg-[#141823] text-slate-900 dark:text-white shadow-xs font-semibold'
                    : 'text-slate-500 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
                }`}
              >
                {p.label}
              </button>
            ))}
          </div>

          {/* Date Range Presets */}
          <div className="flex items-center gap-1">
            {[
              { id: 'all', label: 'All Time' },
              { id: '90d', label: '90D' },
              { id: '30d', label: '30D' },
              { id: '7d', label: '7D' },
            ].map(r => (
              <button
                key={r.id}
                onClick={() => {
                  setPreset(r.id);
                  setPage(0);
                }}
                className={`px-2.5 py-1 rounded-md text-xs font-medium transition-colors ${
                  preset === r.id
                    ? 'bg-purple-600 text-white shadow-xs'
                    : 'bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-400 hover:bg-slate-200 dark:hover:bg-white/[0.08]'
                }`}
              >
                {r.label}
              </button>
            ))}

            <button
              onClick={() => {
                refreshTable();
                setCalendarRetryKey(k => k + 1);
              }}
              title="Refresh relational activity"
              className="p-1.5 rounded-md text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 transition-colors ml-1"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${tableLoading || calendarLoading ? 'animate-spin' : ''}`} />
            </button>
          </div>
        </div>
      </div>

      {/* Metric Cards Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="p-4 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Unified Active Days</span>
            <Calendar className="w-4 h-4 text-purple-500" />
          </div>
          <span className="text-2xl font-extrabold text-purple-600 dark:text-purple-400 font-mono block">
            {tableLoading ? '...' : tableError ? 'Unavailable' : `${unifiedActiveDays} days`}
          </span>
          <span className="text-[11px] text-slate-400 mt-1 block">
            Mathematical set union of active dates
          </span>
        </div>

        <div className="p-4 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Total Stored Records</span>
            <Layers className="w-4 h-4 text-blue-500" />
          </div>
          <span className="text-2xl font-extrabold text-slate-900 dark:text-white font-mono block">
            {tableLoading ? '...' : totalElements}
          </span>
          <span className="text-[11px] text-slate-400 mt-1 block">
            Individual database activity rows
          </span>
        </div>

        <div className="p-4 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Platform Scope</span>
            <CheckCircle2 className="w-4 h-4 text-emerald-500" />
          </div>
          <span className="text-base font-bold text-slate-900 dark:text-white block truncate">
            {platform === 'ALL' ? '3 Connected Accounts' : platform}
          </span>
          <span className="text-[11px] text-slate-400 mt-1 block truncate">
            {preset === 'all' ? 'All historical records' : `Filtered: ${preset}`}
          </span>
        </div>
      </div>

      {/* Incomplete Calendar Alert Banner */}
      {isCalendarIncomplete && (
        <div className="p-3 rounded-lg bg-amber-500/10 border border-amber-500/20 text-amber-700 dark:text-amber-400 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>
            {calendarError || 'Partial calendar data: Some activity pages could not be retrieved. Displaying partial records.'}
          </span>
        </div>
      )}

      {/* Historical Submission Heatmap (Reusing SubmissionHeatmap with full dataset) */}
      <div className="space-y-2">
        <div className="flex items-center justify-between px-1">
          <span className="text-xs font-semibold text-slate-700 dark:text-slate-300 flex items-center gap-2">
            <Calendar className="w-4 h-4 text-purple-500" />
            Complete Historical Activity Heatmap ({platform === 'ALL' ? 'Unified Set Union' : platform})
          </span>
          <span className="text-[11px] text-slate-400 font-mono">
            {Object.keys(fullCalendarMap).length} Active Dates Recorded
          </span>
        </div>

        <SubmissionHeatmap
          title={platform === 'ALL' ? 'Unified Historical Activity Heatmap' : `${platform} Historical Activity Heatmap`}
          calendar={fullCalendarMap}
          activeYears={activeYears}
          totalActiveDays={unifiedActiveDays}
          loading={calendarLoading}
        />
      </div>

      {/* Activity Semantics & Limitation Disclaimer */}
      <div className="p-4 rounded-xl bg-slate-50 dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] text-xs space-y-1.5 text-slate-500 dark:text-slate-400">
        <div className="flex items-center gap-2 text-slate-700 dark:text-slate-300 font-semibold text-xs">
          <Info className="w-4 h-4 text-purple-500 shrink-0" />
          <span>Activity Metric Semantics &amp; Coverage Definitions</span>
        </div>
        <p className="text-[11px] leading-relaxed">
          {semanticsNote || 
            'Activity counts represent distinct raw submission events recorded per provider calendar. Unified active days calculate the mathematical set union of active calendar dates across platforms.'}
        </p>
        <p className="text-[11px] leading-relaxed opacity-90">
          Calendar values differ between providers: LeetCode provides raw submission attempts per Unix timestamp; GeeksforGeeks and CodeChef track daily problem completion events. Missing calendar dates are treated as unknown or inactive without interpolation.
        </p>
      </div>

      {/* Detailed Paginated Historical Records Table */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
              Historical Activity Record Log
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Paginated audit records from activity_records table
            </p>
          </div>
          <span className="text-xs text-slate-400 font-mono">
            {totalElements} Total Rows
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-slate-200 dark:border-white/[0.08] text-slate-400 dark:text-slate-500">
                <th className="py-2.5 px-3 font-semibold">Activity Date</th>
                <th className="py-2.5 px-3 font-semibold">Platform</th>
                <th className="py-2.5 px-3 font-semibold">Account</th>
                <th className="py-2.5 px-3 font-semibold text-right">Count</th>
                <th className="py-2.5 px-3 font-semibold">Activity Type</th>
                <th className="py-2.5 px-3 font-semibold">Source</th>
                <th className="py-2.5 px-3 font-semibold">Provenance</th>
                <th className="py-2.5 px-3 font-semibold text-right">Recorded At</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-white/[0.04]">
              {tableLoading && records.length === 0 ? (
                <tr>
                  <td colSpan={8} className="py-8 text-center text-slate-400 text-xs">
                    <RefreshCw className="w-4 h-4 animate-spin inline-block mr-2 text-purple-500" />
                    Loading activity records...
                  </td>
                </tr>
              ) : records.length === 0 ? (
                <tr>
                  <td colSpan={8} className="py-8 text-center text-slate-400 text-xs">
                    No activity records found for the selected platform and date range.
                  </td>
                </tr>
              ) : (
                records.map((r) => (
                  <tr key={r.id} className="hover:bg-slate-50 dark:hover:bg-white/[0.02] transition-colors">
                    <td className="py-2 px-3 font-mono font-medium text-slate-900 dark:text-white">
                      {r.activityDate}
                    </td>
                    <td className="py-2 px-3">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                        r.platform === 'LEETCODE' ? 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20' :
                        r.platform === 'GEEKSFORGEEKS' ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20' :
                        'bg-amber-700/10 text-amber-700 dark:text-amber-500 border border-amber-700/20'
                      }`}>
                        {r.platform}
                      </span>
                    </td>
                    <td className="py-2 px-3 text-slate-600 dark:text-slate-300 font-mono">
                      {r.username}
                    </td>
                    <td className="py-2 px-3 text-right font-mono font-bold text-slate-900 dark:text-white">
                      {r.activityCount}
                    </td>
                    <td className="py-2 px-3 text-slate-500 font-mono text-[11px]">
                      {r.activityType}
                    </td>
                    <td className="py-2 px-3 text-slate-500 text-[11px]">
                      {r.source || 'PROVIDER'}
                    </td>
                    <td className="py-2 px-3">
                      <span className="px-1.5 py-0.5 rounded text-[10px] bg-slate-100 dark:bg-white/[0.05] text-slate-500">
                        {r.provenance || 'LIVE'}
                      </span>
                    </td>
                    <td className="py-2 px-3 text-right font-mono text-[11px] text-slate-400">
                      {r.observedAt ? new Date(r.observedAt).toLocaleTimeString() : '—'}
                    </td>
                  </tr>
                ))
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
                disabled={page <= 0 || tableLoading}
                className="px-2.5 py-1 rounded border border-slate-200 dark:border-white/10 bg-white dark:bg-[#141823] text-slate-600 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-white/[0.05] disabled:opacity-40 disabled:pointer-events-none flex items-center gap-1"
              >
                <ChevronLeft className="w-3.5 h-3.5" /> Previous
              </button>
              <button
                onClick={() => setPage(page + 1)}
                disabled={page >= totalPages - 1 || tableLoading}
                className="px-2.5 py-1 rounded border border-slate-200 dark:border-white/10 bg-white dark:bg-[#141823] text-slate-600 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-white/[0.05] disabled:opacity-40 disabled:pointer-events-none flex items-center gap-1"
              >
                Next <ChevronRight className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
