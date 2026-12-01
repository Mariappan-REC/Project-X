import React, { useState, useMemo } from 'react';
import { 
  TrendingUp, 
  Calendar, 
  Table as TableIcon, 
  AlertCircle, 
  RefreshCw, 
  ArrowUpRight, 
  ArrowDownRight, 
  Minus,
  ChevronLeft,
  ChevronRight
} from 'lucide-react';
import {
  ResponsiveContainer,
  LineChart,
  Line,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
} from 'recharts';
import { useTheme } from '../context/ThemeContext';
import { useHistoricalProgress } from '../hooks/useHistoricalProgress';
import { useHistoricalSnapshots } from '../hooks/useHistoricalSnapshots';
import { PLATFORM_COLORS } from '../utils/constants';

const PLATFORMS = [
  { id: 'ALL', label: 'All Platforms', color: '#8b5cf6' },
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

function AnalyticsChartTooltip({ active, payload, label, isDark, selectedPlatform }) {
  if (active && payload && payload.length) {
    const pt = payload[0]?.payload;
    const tooltipBg = isDark ? '#151924' : '#ffffff';
    const tooltipBorder = isDark ? 'rgba(255, 255, 255, 0.1)' : '#e2e8f0';
    const tooltipText = isDark ? '#f8fafc' : '#0f172a';

    return (
      <div 
        className="px-3.5 py-2.5 rounded-lg text-xs shadow-xl border space-y-1.5 font-sans"
        style={{
          backgroundColor: tooltipBg,
          borderColor: tooltipBorder,
          color: tooltipText,
        }}
      >
        <div className="font-semibold text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-white/10 pb-1 flex justify-between gap-4">
          <span>Date:</span>
          <span className="text-slate-900 dark:text-white font-mono">{label}</span>
        </div>

        {selectedPlatform === 'ALL' ? (
          <>
            <div className="flex items-center justify-between gap-4 font-semibold text-purple-600 dark:text-purple-400">
              <span className="flex items-center gap-1.5">
                <span className="w-2 h-2 rounded-full bg-purple-500" />
                Combined Solved:
              </span>
              <span className="font-mono">{pt?.combined ?? 'Incomplete'}</span>
            </div>
            <div className="flex items-center justify-between gap-4 text-slate-500 dark:text-slate-400 text-[11px]">
              <span className="flex items-center gap-1.5">
                <span className="w-1.5 h-1.5 rounded-full bg-amber-500" />
                LeetCode:
              </span>
              <span className="font-mono">{pt?.leetcode ?? '—'}</span>
            </div>
            <div className="flex items-center justify-between gap-4 text-slate-500 dark:text-slate-400 text-[11px]">
              <span className="flex items-center gap-1.5">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
                GeeksforGeeks:
              </span>
              <span className="font-mono">{pt?.gfg ?? '—'}</span>
            </div>
            <div className="flex items-center justify-between gap-4 text-slate-500 dark:text-slate-400 text-[11px]">
              <span className="flex items-center gap-1.5">
                <span className="w-1.5 h-1.5 rounded-full bg-amber-700" />
                CodeChef:
              </span>
              <span className="font-mono">{pt?.codechef ?? '—'}</span>
            </div>
          </>
        ) : (
          <div className="flex items-center justify-between gap-4 font-semibold">
            <span>{selectedPlatform} Solved:</span>
            <span className="font-mono font-bold">
              {selectedPlatform === 'LEETCODE' ? pt?.leetcode :
               selectedPlatform === 'GEEKSFORGEEKS' ? pt?.gfg : pt?.codechef}
            </span>
          </div>
        )}

        {pt?.complete === false && (
          <div className="text-[10px] text-amber-500 dark:text-amber-400 pt-1 border-t border-slate-200 dark:border-white/10">
            {pt.note || 'Missing platform observations on this date'}
          </div>
        )}
      </div>
    );
  }
  return null;
}

export function HistoricalAnalyticsSection() {
  const { isDark } = useTheme();
  const [platform, setPlatform] = useState('ALL');
  const [preset, setPreset] = useState('all');

  const dateRange = useMemo(() => getDatePresetRange(preset), [preset]);

  // Hook for trajectory
  const { 
    data: progressData, 
    loading: progressLoading, 
    error: progressError, 
    refresh: refreshProgress,
    isEmpty: progressEmpty 
  } = useHistoricalProgress({
    platform,
    from: dateRange.from,
    to: dateRange.to,
  });

  // Hook for snapshots table
  const {
    snapshots,
    totalElements,
    totalPages,
    page,
    setPage,
    loading: tableLoading,
    refresh: refreshTable
  } = useHistoricalSnapshots({
    platform,
    from: dateRange.from,
    to: dateRange.to,
    size: 10,
  });

  const chartData = useMemo(() => {
    if (!progressData?.observationPoints) return [];
    return progressData.observationPoints.map(p => ({
      date: p.date,
      combined: p.combinedSolved,
      leetcode: p.platformSolved?.LEETCODE,
      gfg: p.platformSolved?.GEEKSFORGEEKS,
      codechef: p.platformSolved?.CODECHEF,
      complete: p.coverageComplete,
      note: p.note,
    }));
  }, [progressData]);

  const gridStroke = isDark ? 'rgba(255, 255, 255, 0.05)' : '#f1f5f9';
  const axisColor = isDark ? '#64748b' : '#94a3b8';

  const netChange = progressData?.netSolvedChange;
  const isPositive = netChange > 0;
  const isNegative = netChange < 0;

  const currentPlatformColor = PLATFORMS.find(p => p.id === platform)?.color || '#8b5cf6';

  const refreshAll = () => {
    refreshProgress();
    refreshTable();
  };

  return (
    <div className="space-y-6">
      {/* Historical Progress Trajectory Card */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-5">
        {/* Header and Platform / Range Filter Bar */}
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-lg bg-purple-500/10 text-purple-600 dark:text-purple-400">
              <TrendingUp className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-base font-bold text-slate-900 dark:text-white">
                  Historical Trajectory &amp; Growth Analysis
                </h3>
                <span className="px-2 py-0.5 rounded-full text-[10px] font-medium bg-purple-500/10 text-purple-600 dark:text-purple-400 border border-purple-500/20">
                  Relational Observations
                </span>
              </div>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Track cumulative problems solved over time with platform isolation and coverage indicators
              </p>
            </div>
          </div>

          {/* Controls: Platform selector and Range selector */}
          <div className="flex flex-wrap items-center gap-2">
            {/* Platform Filter Buttons */}
            <div className="flex items-center p-1 rounded-lg bg-slate-100 dark:bg-white/[0.04] border border-slate-200/80 dark:border-white/[0.04]">
              {PLATFORMS.map(p => (
                <button
                  key={p.id}
                  onClick={() => setPlatform(p.id)}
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
                  onClick={() => setPreset(r.id)}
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
                onClick={refreshAll}
                title="Refresh historical data"
                className="p-1.5 rounded-md text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 transition-colors ml-1"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${progressLoading || tableLoading ? 'animate-spin' : ''}`} />
              </button>
            </div>
          </div>
        </div>

        {/* Metric Cards Summary */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          <div className="p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
            <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 block">
              Latest Observation
            </span>
            <span className="text-lg font-bold text-slate-900 dark:text-white font-mono mt-0.5 block">
              {progressData?.latestObservedSolved ?? (progressLoading ? '...' : '—')}
            </span>
            <span className="text-[10px] text-slate-400 block truncate">
              {progressData?.coverageEndDate || 'No snapshots'}
            </span>
          </div>

          <div className="p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
            <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 block">
              First Observation
            </span>
            <span className="text-lg font-bold text-slate-900 dark:text-white font-mono mt-0.5 block">
              {progressData?.firstObservedSolved ?? (progressLoading ? '...' : '—')}
            </span>
            <span className="text-[10px] text-slate-400 block truncate">
              {progressData?.coverageStartDate || 'No snapshots'}
            </span>
          </div>

          <div className="p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
            <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 block">
              Observed Net Improvement
            </span>
            <div className="flex items-center gap-1 mt-0.5">
              {isPositive && <ArrowUpRight className="w-4 h-4 text-emerald-500" />}
              {isNegative && <ArrowDownRight className="w-4 h-4 text-rose-500" />}
              {!isPositive && !isNegative && <Minus className="w-3.5 h-3.5 text-slate-400" />}
              <span className={`text-lg font-bold font-mono ${
                isPositive ? 'text-emerald-600 dark:text-emerald-400' :
                isNegative ? 'text-rose-600 dark:text-rose-400' :
                'text-slate-900 dark:text-white'
              }`}>
                {netChange != null ? (netChange > 0 ? `+${netChange}` : netChange) : (progressLoading ? '...' : '0')}
              </span>
            </div>
            <span className="text-[10px] text-slate-400 block">
              Verified count delta
            </span>
          </div>

          <div className="p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
            <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 block">
              Observation Data Points
            </span>
            <span className="text-lg font-bold text-slate-900 dark:text-white font-mono mt-0.5 block">
              {progressData?.availableObservations ?? (progressLoading ? '...' : 0)}
            </span>
            <span className="text-[10px] text-slate-400 block truncate">
              {platform === 'ALL' ? 'Cross-platform sum' : `${platform} profile`}
            </span>
          </div>
        </div>

        {/* Incomplete Coverage Alert Banner */}
        {chartData.some(p => p.complete === false) && (
          <div className="p-3 rounded-lg bg-amber-500/10 border border-amber-500/20 text-amber-700 dark:text-amber-400 text-xs flex items-start gap-2.5">
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
            <div>
              <span className="font-semibold block">Incomplete Historical Observation Points Detected</span>
              <span className="text-[11px] opacity-90">
                Certain calendar dates lack observations from all three connected accounts. Project X does not fabricate missing data or interpolate false growth. Incomplete points are marked with missing sum flags.
              </span>
            </div>
          </div>
        )}

        {/* Trajectory Recharts View */}
        <div className="h-72 w-full pt-2">
          {progressLoading && !progressData ? (
            <div className="h-full flex items-center justify-center text-slate-400 text-xs gap-2">
              <RefreshCw className="w-4 h-4 animate-spin text-purple-500" />
              Loading historical observations...
            </div>
          ) : progressError ? (
            <div className="h-full flex flex-col items-center justify-center text-rose-500 text-xs gap-2">
              <AlertCircle className="w-5 h-5" />
              <span>{progressError}</span>
              <button
                onClick={refreshProgress}
                className="mt-1 px-3 py-1 rounded bg-rose-500/10 hover:bg-rose-500/20 text-rose-600 dark:text-rose-400 font-medium"
              >
                Retry
              </button>
            </div>
          ) : progressEmpty ? (
            <div className="h-full flex flex-col items-center justify-center text-slate-400 text-xs text-center p-4">
              <Calendar className="w-8 h-8 mb-2 opacity-40 text-purple-400" />
              <span className="font-semibold text-slate-700 dark:text-slate-300">
                No historical observations found for this filter.
              </span>
              <span className="text-[11px] text-slate-500 mt-0.5 max-w-sm">
                Snapshots are captured automatically upon live syncs. Select &quot;All Time&quot; or switch platforms.
              </span>
            </div>
          ) : (
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={chartData} margin={{ top: 10, right: 20, left: -10, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke={gridStroke} />
                <XAxis 
                  dataKey="date" 
                  stroke={axisColor} 
                  fontSize={11} 
                  tickLine={false}
                  axisLine={{ stroke: gridStroke }}
                />
                <YAxis 
                  stroke={axisColor} 
                  fontSize={11} 
                  tickLine={false}
                  axisLine={{ stroke: gridStroke }}
                  domain={['auto', 'auto']}
                />
                <Tooltip content={<AnalyticsChartTooltip isDark={isDark} selectedPlatform={platform} />} />
                
                {platform === 'ALL' ? (
                  <Line
                    type="monotone"
                    dataKey="combined"
                    name="Combined Solved"
                    stroke="#8b5cf6"
                    strokeWidth={2.5}
                    dot={{ r: 4, fill: '#8b5cf6', strokeWidth: 1, stroke: '#ffffff' }}
                    activeDot={{ r: 6, fill: '#7c3aed' }}
                    connectNulls={false}
                  />
                ) : (
                  <Line
                    type="monotone"
                    dataKey={
                      platform === 'LEETCODE' ? 'leetcode' :
                      platform === 'GEEKSFORGEEKS' ? 'gfg' : 'codechef'
                    }
                    name={`${platform} Solved`}
                    stroke={currentPlatformColor}
                    strokeWidth={2.5}
                    dot={{ r: 4, fill: currentPlatformColor, strokeWidth: 1, stroke: '#ffffff' }}
                    activeDot={{ r: 6, fill: currentPlatformColor }}
                    connectNulls={false}
                  />
                )}
              </LineChart>
            </ResponsiveContainer>
          )}
        </div>
      </div>

      {/* Daily Snapshots Relational Table Card */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="p-2 rounded-lg bg-blue-500/10 text-blue-600 dark:text-blue-400">
              <TableIcon className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
                Daily Snapshot Records
              </h3>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Audited relational snapshot records stored in MySQL daily_snapshots table
              </p>
            </div>
          </div>
          <span className="text-xs text-slate-500 dark:text-slate-400 font-mono self-start sm:self-auto">
            {totalElements} Total Recorded Snapshots
          </span>
        </div>

        {/* Snapshots Table */}
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-slate-200 dark:border-white/[0.08] text-slate-400 dark:text-slate-500">
                <th className="py-2.5 px-3 font-semibold">Snapshot Date</th>
                <th className="py-2.5 px-3 font-semibold">Platform</th>
                <th className="py-2.5 px-3 font-semibold">Account</th>
                <th className="py-2.5 px-3 font-semibold text-right">Total Solved</th>
                <th className="py-2.5 px-3 font-semibold text-right">Easy</th>
                <th className="py-2.5 px-3 font-semibold text-right">Medium</th>
                <th className="py-2.5 px-3 font-semibold text-right">Hard / Basic</th>
                <th className="py-2.5 px-3 font-semibold text-right">Contest Rating</th>
                <th className="py-2.5 px-3 font-semibold text-right">Active Days</th>
                <th className="py-2.5 px-3 font-semibold text-right">Observed At</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-white/[0.04]">
              {tableLoading && snapshots.length === 0 ? (
                <tr>
                  <td colSpan={10} className="py-8 text-center text-slate-400 text-xs">
                    <RefreshCw className="w-4 h-4 animate-spin inline-block mr-2 text-purple-500" />
                    Loading daily snapshot records...
                  </td>
                </tr>
              ) : snapshots.length === 0 ? (
                <tr>
                  <td colSpan={10} className="py-8 text-center text-slate-400 text-xs">
                    No daily snapshots available for the selected filters.
                  </td>
                </tr>
              ) : (
                snapshots.map((s) => (
                  <tr key={s.id} className="hover:bg-slate-50 dark:hover:bg-white/[0.02] transition-colors">
                    <td className="py-2.5 px-3 font-mono font-medium text-slate-900 dark:text-white">
                      {s.snapshotDate}
                    </td>
                    <td className="py-2.5 px-3">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                        s.platform === 'LEETCODE' ? 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20' :
                        s.platform === 'GEEKSFORGEEKS' ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20' :
                        'bg-amber-700/10 text-amber-700 dark:text-amber-500 border border-amber-700/20'
                      }`}>
                        {s.platform}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 text-slate-600 dark:text-slate-300 font-mono">
                      {s.username}
                    </td>
                    <td className="py-2.5 px-3 text-right font-mono font-bold text-slate-900 dark:text-white">
                      {s.totalSolved ?? '—'}
                    </td>
                    <td className="py-2.5 px-3 text-right font-mono text-emerald-600 dark:text-emerald-400">
                      {s.easySolved ?? '—'}
                    </td>
                    <td className="py-2.5 px-3 text-right font-mono text-amber-600 dark:text-amber-400">
                      {s.mediumSolved ?? '—'}
                    </td>
                    <td className="py-2.5 px-3 text-right font-mono text-slate-600 dark:text-slate-400">
                      {s.hardSolved != null ? s.hardSolved : (s.basicSolved != null ? `${s.basicSolved} (basic)` : '—')}
                    </td>
                    <td className="py-2.5 px-3 text-right font-mono">
                      {s.contestRating != null ? s.contestRating.toFixed(1) : (
                        s.platform === 'CODECHEF' ? <span className="text-slate-400 italic">Unrated</span> : <span className="text-slate-400">N/A</span>
                      )}
                    </td>
                    <td className="py-2.5 px-3 text-right font-mono text-slate-600 dark:text-slate-300">
                      {s.totalActiveDays ?? '—'}
                    </td>
                    <td className="py-2.5 px-3 text-right font-mono text-[11px] text-slate-400">
                      {s.observedAt ? new Date(s.observedAt).toLocaleTimeString() : '—'}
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
