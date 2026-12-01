import React, { useState, useMemo } from 'react';
import { 
  PieChart as PieChartIcon, 
  TrendingUp, 
  AlertCircle, 
  RefreshCw, 
  Info,
  Minus,
  ArrowUpRight,
  ArrowDownRight
} from 'lucide-react';
import {
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  Tooltip
} from 'recharts';
import { useTheme } from '../context/ThemeContext';
import { PLATFORM_COLORS } from '../utils/constants';

const PLATFORM_CONFIG = {
  LEETCODE: {
    label: 'LeetCode',
    color: PLATFORM_COLORS.LEETCODE,
    border: 'border-amber-500/30',
    bg: 'bg-amber-500/10',
    tiers: [
      { key: 'EASY', label: 'Easy', color: '#10b981' },
      { key: 'MEDIUM', label: 'Medium', color: '#f59e0b' },
      { key: 'HARD', label: 'Hard', color: '#ef4444' },
    ],
  },
  GEEKSFORGEEKS: {
    label: 'GeeksforGeeks',
    color: PLATFORM_COLORS.GEEKSFORGEEKS,
    border: 'border-emerald-500/30',
    bg: 'bg-emerald-500/10',
    tiers: [
      { key: 'SCHOOL', label: 'School', color: '#06b6d4' },
      { key: 'BASIC', label: 'Basic', color: '#3b82f6' },
      { key: 'EASY', label: 'Easy', color: '#10b981' },
      { key: 'MEDIUM', label: 'Medium', color: '#f59e0b' },
      { key: 'HARD', label: 'Hard', color: '#ef4444' },
    ],
  },
  CODECHEF: {
    label: 'CodeChef',
    color: PLATFORM_COLORS.CODECHEF,
    border: 'border-blue-500/30',
    bg: 'bg-blue-500/10',
    tiers: [
      { key: 'PRACTICE', label: 'Practice', color: '#8b5cf6' },
      { key: 'CONTEST', label: 'Contest', color: '#d97706' },
    ],
  },
};

function DifficultyTooltip({ active, payload, isDark }) {
  if (active && payload && payload.length) {
    const item = payload[0];
    const bg = isDark ? '#151924' : '#ffffff';
    const border = isDark ? 'rgba(255, 255, 255, 0.1)' : '#e2e8f0';
    const text = isDark ? '#f8fafc' : '#0f172a';

    return (
      <div 
        className="px-3 py-2 rounded-lg text-xs shadow-xl border space-y-1 font-sans"
        style={{ backgroundColor: bg, borderColor: border, color: text }}
      >
        <div className="font-semibold text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-white/10 pb-1 flex items-center justify-between gap-4">
          <span className="flex items-center gap-1.5">
            <span className="w-2 h-2 rounded-full" style={{ backgroundColor: item.payload?.color }} />
            {item.name}
          </span>
          <span className="font-mono text-slate-900 dark:text-white font-bold">{item.value} solved</span>
        </div>
        <div className="flex items-center justify-between gap-4 pt-0.5 text-[11px]">
          <span className="text-slate-500 dark:text-slate-400">Share:</span>
          <span className="font-mono font-bold text-purple-600 dark:text-purple-400">
            {item.payload?.pct?.toFixed(1)}%
          </span>
        </div>
      </div>
    );
  }
  return null;
}

export function DifficultyAnalyticsSection({ data, loading, error, onRefresh, activePlatformFilter }) {
  const { isDark } = useTheme();
  
  // Default selected platform tab, synced with filter if valid
  const [selectedPlatform, setSelectedPlatform] = useState(() => {
    if (activePlatformFilter && activePlatformFilter !== 'ALL') {
      return activePlatformFilter;
    }
    return 'LEETCODE';
  });

  // Keep synced if user changed platform filter on page
  const platformKey = (activePlatformFilter && activePlatformFilter !== 'ALL')
    ? activePlatformFilter
    : selectedPlatform;

  const currentConfig = PLATFORM_CONFIG[platformKey] || PLATFORM_CONFIG.LEETCODE;

  // Breakdown & percentages for selected platform
  const platformBreakdown = useMemo(() => {
    return data?.latestBreakdownByPlatform?.[platformKey] || {};
  }, [data, platformKey]);

  const platformPercentages = useMemo(() => {
    return data?.difficultyPercentagesByPlatform?.[platformKey] || {};
  }, [data, platformKey]);

  const totalSolved = useMemo(() => {
    return platformBreakdown.TOTAL ?? Object.values(platformBreakdown).reduce((a, b) => a + b, 0);
  }, [platformBreakdown]);

  // Donut chart slices
  const chartData = useMemo(() => {
    return currentConfig.tiers
      .map(tier => {
        const count = platformBreakdown[tier.key];
        const pct = platformPercentages[tier.key];
        if (count === undefined || count === null || count === 0) return null;
        return {
          name: tier.label,
          key: tier.key,
          value: count,
          pct: pct ?? (totalSolved > 0 ? (count / totalSolved) * 100 : 0),
          color: tier.color,
        };
      })
      .filter(Boolean);
  }, [currentConfig, platformBreakdown, platformPercentages, totalSolved]);

  // Progression items for this platform
  const progressionItems = useMemo(() => {
    return (data?.difficultyProgression || []).filter(item => item.platform === platformKey);
  }, [data, platformKey]);

  if (loading && !data) {
    return (
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4 animate-pulse">
        <div className="h-6 bg-slate-200 dark:bg-white/10 rounded w-1/3" />
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div className="h-32 bg-slate-100 dark:bg-white/5 rounded-lg" />
          <div className="h-32 bg-slate-100 dark:bg-white/5 rounded-lg" />
          <div className="h-32 bg-slate-100 dark:bg-white/5 rounded-lg" />
        </div>
      </div>
    );
  }

  if (error && !data) {
    return (
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center justify-between text-xs text-rose-500">
          <span className="flex items-center gap-2">
            <AlertCircle className="w-4 h-4" />
            {error}
          </span>
          {onRefresh && (
            <button onClick={onRefresh} className="hover:underline flex items-center gap-1 cursor-pointer">
              <RefreshCw className="w-3.5 h-3.5" /> Retry
            </button>
          )}
        </div>
      </div>
    );
  }

  return (
    <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-slate-200 dark:border-white/[0.06]">
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-lg bg-indigo-500/10 text-indigo-600 dark:text-indigo-400">
            <PieChartIcon className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-bold text-slate-900 dark:text-white flex items-center gap-2">
              Difficulty Distribution & Progression
              <span className="text-xs font-normal px-2 py-0.5 rounded-full bg-slate-100 dark:bg-white/[0.06] text-slate-600 dark:text-slate-300">
                Native Tiers
              </span>
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Platform-native problem complexity breakdown without cross-platform difficulty conflation
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          {/* Platform Tab Selector */}
          <div className="flex items-center rounded-lg bg-slate-100 dark:bg-white/[0.04] p-1 border border-slate-200 dark:border-white/[0.06] text-xs">
            {Object.keys(PLATFORM_CONFIG).map((pKey) => {
              const active = platformKey === pKey;
              return (
                <button
                  key={pKey}
                  onClick={() => setSelectedPlatform(pKey)}
                  className={`px-3 py-1 rounded-md transition-colors cursor-pointer ${
                    active
                      ? 'bg-white dark:bg-[#1a2030] text-purple-600 dark:text-purple-400 font-semibold shadow-xs'
                      : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
                  }`}
                >
                  {PLATFORM_CONFIG[pKey].label}
                </button>
              );
            })}
          </div>

          {onRefresh && (
            <button
              onClick={onRefresh}
              disabled={loading}
              className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
              title="Refresh difficulty metrics"
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
            </button>
          )}
        </div>
      </div>

      {/* Main Breakdown Row */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-center">
        {/* Left: Donut Chart */}
        <div className="lg:col-span-5 flex flex-col items-center justify-center p-4 rounded-xl border border-slate-200 dark:border-white/[0.08] bg-slate-50/50 dark:bg-white/[0.01]">
          <div className="w-full h-48 relative">
            {chartData.length === 0 ? (
              <div className="w-full h-full flex flex-col items-center justify-center text-xs text-slate-400">
                <span>No tier records for {currentConfig.label}</span>
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Tooltip content={<DifficultyTooltip isDark={isDark} />} />
                  <Pie
                    data={chartData}
                    cx="50%"
                    cy="50%"
                    innerRadius={50}
                    outerRadius={75}
                    paddingAngle={3}
                    dataKey="value"
                  >
                    {chartData.map((entry) => (
                      <Cell key={`cell-${entry.key}`} fill={entry.color} />
                    ))}
                  </Pie>
                </PieChart>
              </ResponsiveContainer>
            )}
            {/* Center Total Overlay */}
            {chartData.length > 0 && (
              <div className="absolute inset-0 flex flex-col items-center justify-center pointer-events-none">
                <span className="text-xl font-bold font-mono text-slate-900 dark:text-white">
                  {totalSolved}
                </span>
                <span className="text-[10px] uppercase font-semibold text-slate-400 tracking-wider">
                  Solved
                </span>
              </div>
            )}
          </div>

          <div className="text-center mt-2">
            <span className="text-xs font-semibold text-slate-800 dark:text-slate-200">
              {currentConfig.label} Difficulty Allocation
            </span>
            <p className="text-[11px] text-slate-400">
              {platformKey === 'CODECHEF' 
                ? 'Practice problem category breakdown' 
                : 'Native complexity tiers (preserves distinct Basic vs Easy)'}
            </p>
          </div>
        </div>

        {/* Right: Tier Progress Bars & Cards */}
        <div className="lg:col-span-7 space-y-3">
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
            {currentConfig.tiers.map((tier) => {
              const count = platformBreakdown[tier.key] ?? null;
              const pct = platformPercentages[tier.key] ?? 0.0;
              return (
                <div
                  key={tier.key}
                  className="p-3.5 rounded-xl border border-slate-200 dark:border-white/[0.08] bg-white dark:bg-[#121620] space-y-1.5"
                >
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-slate-600 dark:text-slate-400 flex items-center gap-1.5">
                      <span className="w-2 h-2 rounded-full" style={{ backgroundColor: tier.color }} />
                      {tier.label}
                    </span>
                    <span className="text-[11px] font-mono font-bold text-slate-500 dark:text-slate-400">
                      {count !== null ? `${pct.toFixed(1)}%` : '—'}
                    </span>
                  </div>
                  <div className="flex items-baseline gap-1">
                    <span className="text-xl font-bold font-mono text-slate-900 dark:text-white">
                      {count !== null ? count : '—'}
                    </span>
                    <span className="text-[11px] text-slate-400">problems</span>
                  </div>
                  {/* Visual Bar */}
                  <div className="w-full h-1.5 rounded-full bg-slate-100 dark:bg-white/10 overflow-hidden">
                    <div
                      className="h-full rounded-full transition-all duration-500"
                      style={{ width: `${Math.min(100, pct)}%`, backgroundColor: tier.color }}
                    />
                  </div>
                </div>
              );
            })}
          </div>

          {/* Semantic Integrity Callout */}
          <div className="p-3 rounded-lg bg-indigo-500/5 border border-indigo-500/20 flex items-start gap-2.5 text-xs text-indigo-900 dark:text-indigo-300">
            <Info className="w-4 h-4 shrink-0 text-indigo-500 mt-0.5" />
            <p className="leading-relaxed">
              <strong>Native Taxonomy Guaranteed:</strong> {data?.semanticNote || 'Difficulty classifications are native to each platform. GeeksforGeeks "Basic" is preserved separately from "Easy" and not conflated. Solved counts represent genuine problem records, not subjective proficiency ratings.'}
            </p>
          </div>
        </div>
      </div>

      {/* Historical Difficulty Progression Table */}
      <div className="space-y-3 pt-2">
        <div className="flex items-center justify-between">
          <h4 className="text-xs font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wider flex items-center gap-2">
            <TrendingUp className="w-4 h-4 text-purple-500" />
            <span>Historical Difficulty Progression ({currentConfig.label})</span>
          </h4>
          <span className="text-[11px] text-slate-400 font-mono">
            {progressionItems.length} tiers tracked
          </span>
        </div>

        {progressionItems.length === 0 ? (
          <div className="p-4 rounded-xl border border-dashed border-slate-200 dark:border-white/10 text-center text-xs text-slate-500">
            No historical difficulty progression recorded for {currentConfig.label}.
          </div>
        ) : (
          <div className="overflow-x-auto rounded-xl border border-slate-200 dark:border-white/[0.08]">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50 dark:bg-white/[0.02] border-b border-slate-200 dark:border-white/[0.06] text-slate-500 dark:text-slate-400 font-medium">
                <tr>
                  <th className="py-2.5 px-4">Tier</th>
                  <th className="py-2.5 px-4">First Observed</th>
                  <th className="py-2.5 px-4">Latest Observed</th>
                  <th className="py-2.5 px-4 text-right">Net Change</th>
                  <th className="py-2.5 px-4 text-right">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 dark:divide-white/[0.06] font-mono">
                {progressionItems.map((item, idx) => {
                  const net = item.netChange ?? 0;
                  return (
                    <tr key={`${item.platform}-${item.difficultyTier}-${idx}`} className="hover:bg-slate-50/50 dark:hover:bg-white/[0.01]">
                      <td className="py-2.5 px-4 font-sans font-semibold text-slate-800 dark:text-slate-200 flex items-center gap-2">
                        <span className="w-2 h-2 rounded-full bg-purple-500" />
                        {item.difficultyTier}
                      </td>
                      <td className="py-2.5 px-4 text-slate-600 dark:text-slate-400">
                        {item.firstObserved ?? '—'}
                      </td>
                      <td className="py-2.5 px-4 text-slate-900 dark:text-white font-bold">
                        {item.latestObserved ?? '—'}
                      </td>
                      <td className="py-2.5 px-4 text-right font-bold">
                        {net > 0 ? (
                          <span className="text-emerald-600 dark:text-emerald-400 flex items-center justify-end gap-1">
                            <ArrowUpRight className="w-3.5 h-3.5" /> +{net}
                          </span>
                        ) : net < 0 ? (
                          <span className="text-rose-600 dark:text-rose-400 flex items-center justify-end gap-1">
                            <ArrowDownRight className="w-3.5 h-3.5" /> {net}
                          </span>
                        ) : (
                          <span className="text-slate-400 flex items-center justify-end gap-1">
                            <Minus className="w-3.5 h-3.5" /> 0
                          </span>
                        )}
                      </td>
                      <td className="py-2.5 px-4 text-right font-sans">
                        <span className="px-2 py-0.5 rounded text-[10px] font-semibold bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
                          Stable
                        </span>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

export default DifficultyAnalyticsSection;
