import React, { useState, useMemo } from 'react';
import { 
  TrendingUp, 
  Calendar, 
  AlertCircle, 
  RefreshCw, 
  ArrowUpRight, 
  ArrowDownRight, 
  Minus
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

function ProgressTooltip({ active, payload, label, isDark }) {
  if (active && payload && payload.length) {
    const pt = payload[0]?.payload;
    const tooltipBg = isDark ? '#151924' : '#ffffff';
    const tooltipBorder = isDark ? 'rgba(255, 255, 255, 0.1)' : '#e2e8f0';
    const tooltipText = isDark ? '#f8fafc' : '#0f172a';

    return (
      <div 
        className="px-3 py-2.5 rounded-lg text-xs shadow-xl border space-y-1 font-sans"
        style={{
          backgroundColor: tooltipBg,
          borderColor: tooltipBorder,
          color: tooltipText,
        }}
      >
        <div className="font-semibold text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-white/10 pb-1">
          Date: <span className="text-slate-900 dark:text-white font-mono">{label}</span>
        </div>
        
        {pt?.combined !== undefined && pt?.combined !== null && (
          <div className="flex items-center justify-between gap-3 font-medium">
            <span className="flex items-center gap-1.5 text-purple-600 dark:text-purple-400">
              <span className="w-2 h-2 rounded-full bg-purple-500" />
              Combined Solved:
            </span>
            <span className="font-bold font-mono">{pt.combined}</span>
          </div>
        )}

        {pt?.leetcode !== undefined && (
          <div className="flex items-center justify-between gap-3 text-slate-500 dark:text-slate-400">
            <span className="flex items-center gap-1.5">
              <span className="w-2 h-2 rounded-full bg-amber-500" />
              LeetCode:
            </span>
            <span className="font-mono">{pt.leetcode ?? '—'}</span>
          </div>
        )}

        {pt?.gfg !== undefined && (
          <div className="flex items-center justify-between gap-3 text-slate-500 dark:text-slate-400">
            <span className="flex items-center gap-1.5">
              <span className="w-2 h-2 rounded-full bg-emerald-500" />
              GeeksforGeeks:
            </span>
            <span className="font-mono">{pt.gfg ?? '—'}</span>
          </div>
        )}

        {pt?.codechef !== undefined && (
          <div className="flex items-center justify-between gap-3 text-slate-500 dark:text-slate-400">
            <span className="flex items-center gap-1.5">
              <span className="w-2 h-2 rounded-full bg-amber-700" />
              CodeChef:
            </span>
            <span className="font-mono">{pt.codechef ?? '—'}</span>
          </div>
        )}

        {pt?.complete === false && (
          <div className="text-[10px] text-amber-500 dark:text-amber-400 pt-1 border-t border-slate-200 dark:border-white/10">
            {pt.note || 'Incomplete platform coverage on this date'}
          </div>
        )}
      </div>
    );
  }
  return null;
}

export function HistoricalProgressCard() {
  const { isDark } = useTheme();
  const [preset, setPreset] = useState('all'); // '7d', '30d', '90d', 'all', 'custom'
  const [customFrom, setCustomFrom] = useState('');
  const [customTo, setCustomTo] = useState('');

  const dateRange = useMemo(() => {
    if (preset === 'custom') {
      return { from: customFrom || null, to: customTo || null };
    }
    return getDatePresetRange(preset);
  }, [preset, customFrom, customTo]);

  const { data, loading, error, refresh, isEmpty } = useHistoricalProgress({
    from: dateRange.from,
    to: dateRange.to,
  });

  const chartData = useMemo(() => {
    if (!data?.observationPoints) return [];
    return data.observationPoints.map(p => ({
      date: p.date,
      combined: p.combinedSolved,
      leetcode: p.platformSolved?.LEETCODE,
      gfg: p.platformSolved?.GEEKSFORGEEKS,
      codechef: p.platformSolved?.CODECHEF,
      complete: p.coverageComplete,
      note: p.note,
    }));
  }, [data]);

  const gridStroke = isDark ? 'rgba(255, 255, 255, 0.05)' : '#f1f5f9';
  const axisColor = isDark ? '#64748b' : '#94a3b8';

  const netChange = data?.netSolvedChange;
  const isPositive = netChange > 0;
  const isNegative = netChange < 0;

  return (
    <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
      {/* Header with Title and Range Selectors */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <div className="p-2 rounded-lg bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <TrendingUp className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
                Historical Progress
              </h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-medium bg-purple-500/10 text-purple-600 dark:text-purple-400 border border-purple-500/20">
                Database Observations
              </span>
            </div>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Persistent solved count trajectory across recorded observation dates
            </p>
          </div>
        </div>

        {/* Date Range Preset Buttons */}
        <div className="flex flex-wrap items-center gap-1.5 self-start sm:self-auto">
          {[
            { id: '7d', label: '7D' },
            { id: '30d', label: '30D' },
            { id: '90d', label: '90D' },
            { id: 'all', label: 'All Time' },
            { id: 'custom', label: 'Custom' },
          ].map(p => (
            <button
              key={p.id}
              onClick={() => setPreset(p.id)}
              className={`px-2.5 py-1 rounded-md text-xs font-medium transition-colors ${
                preset === p.id
                  ? 'bg-purple-600 text-white shadow-xs'
                  : 'bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-400 hover:bg-slate-200 dark:hover:bg-white/[0.08]'
              }`}
            >
              {p.label}
            </button>
          ))}
          <button
            onClick={refresh}
            title="Refresh observations"
            className="p-1 rounded-md text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 transition-colors"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {/* Custom Date Inputs if selected */}
      {preset === 'custom' && (
        <div className="flex flex-wrap items-center gap-3 p-3 rounded-lg bg-slate-50 dark:bg-white/[0.02] border border-slate-200 dark:border-white/[0.05] text-xs">
          <span className="text-slate-500 font-medium">Custom Range:</span>
          <div className="flex items-center gap-1.5">
            <span className="text-slate-400">From:</span>
            <input
              type="date"
              value={customFrom}
              onChange={(e) => setCustomFrom(e.target.value)}
              className="px-2 py-1 rounded border border-slate-300 dark:border-white/10 bg-white dark:bg-[#141823] text-slate-900 dark:text-white"
            />
          </div>
          <div className="flex items-center gap-1.5">
            <span className="text-slate-400">To:</span>
            <input
              type="date"
              value={customTo}
              onChange={(e) => setCustomTo(e.target.value)}
              className="px-2 py-1 rounded border border-slate-300 dark:border-white/10 bg-white dark:bg-[#141823] text-slate-900 dark:text-white"
            />
          </div>
        </div>
      )}

      {/* Metric Summary Badges */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
          <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 block">
            Latest Recorded
          </span>
          <span className="text-base font-bold text-slate-900 dark:text-white font-mono mt-0.5 block">
            {data?.latestObservedSolved ?? (loading ? '...' : '—')}
          </span>
          <span className="text-[10px] text-slate-400 block truncate">
            {data?.coverageEndDate || 'Awaiting observations'}
          </span>
        </div>

        <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
          <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 block">
            First Recorded
          </span>
          <span className="text-base font-bold text-slate-900 dark:text-white font-mono mt-0.5 block">
            {data?.firstObservedSolved ?? (loading ? '...' : '—')}
          </span>
          <span className="text-[10px] text-slate-400 block truncate">
            {data?.coverageStartDate || 'Awaiting observations'}
          </span>
        </div>

        <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
          <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 block">
            Net Change
          </span>
          <div className="flex items-center gap-1 mt-0.5">
            {isPositive && <ArrowUpRight className="w-4 h-4 text-emerald-500" />}
            {isNegative && <ArrowDownRight className="w-4 h-4 text-rose-500" />}
            {!isPositive && !isNegative && <Minus className="w-3.5 h-3.5 text-slate-400" />}
            <span className={`text-base font-bold font-mono ${
              isPositive ? 'text-emerald-600 dark:text-emerald-400' :
              isNegative ? 'text-rose-600 dark:text-rose-400' :
              'text-slate-900 dark:text-white'
            }`}>
              {netChange != null ? (netChange > 0 ? `+${netChange}` : netChange) : (loading ? '...' : '0')}
            </span>
          </div>
          <span className="text-[10px] text-slate-400 block">
            Across active range
          </span>
        </div>

        <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
          <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 block">
            Observations
          </span>
          <span className="text-base font-bold text-slate-900 dark:text-white font-mono mt-0.5 block">
            {data?.availableObservations ?? (loading ? '...' : 0)}
          </span>
          <span className="text-[10px] text-slate-400 block truncate">
            {data?.coverageStartDate && data?.coverageEndDate 
              ? `${data.coverageStartDate} \u2192 ${data.coverageEndDate}` 
              : 'Zero snapshot dates'}
          </span>
        </div>
      </div>

      {/* Main Timeline Visualization */}
      <div className="h-60 w-full pt-2">
        {loading && !data ? (
          <div className="h-full flex items-center justify-center text-slate-400 text-xs gap-2">
            <RefreshCw className="w-4 h-4 animate-spin text-purple-500" />
            Loading historical observation trajectory...
          </div>
        ) : error ? (
          <div className="h-full flex flex-col items-center justify-center text-rose-500 text-xs gap-2">
            <AlertCircle className="w-5 h-5" />
            <span>{error}</span>
            <button
              onClick={refresh}
              className="mt-1 px-3 py-1 rounded bg-rose-500/10 hover:bg-rose-500/20 text-rose-600 dark:text-rose-400 font-medium"
            >
              Retry
            </button>
          </div>
        ) : isEmpty ? (
          <div className="h-full flex flex-col items-center justify-center text-slate-400 text-xs text-center p-4">
            <Calendar className="w-8 h-8 mb-2 opacity-40 text-purple-400" />
            <span className="font-semibold text-slate-700 dark:text-slate-300">
              No historical observations in selected date range.
            </span>
            <span className="text-[11px] text-slate-500 mt-0.5 max-w-sm">
              Daily snapshots are created automatically during live syncs. Select &quot;All Time&quot; or trigger a platform refresh.
            </span>
          </div>
        ) : (
          <ResponsiveContainer width="100%" height="100%">
            <LineChart data={chartData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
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
              <Tooltip content={<ProgressTooltip isDark={isDark} />} />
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
            </LineChart>
          </ResponsiveContainer>
        )}
      </div>

      {/* Incomplete Coverage Footnote if applicable */}
      {chartData.some(p => p.complete === false) && (
        <div className="p-2.5 rounded-lg bg-amber-500/10 border border-amber-500/20 text-amber-600 dark:text-amber-400 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>
            One or more observation dates contain incomplete platform coverage. Unverified missing dates are preserved without interpolation.
          </span>
        </div>
      )}
    </div>
  );
}
