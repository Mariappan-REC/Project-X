import React, { useState, useMemo } from 'react';
import { 
  CalendarCheck, 
  Flame, 
  Award, 
  Clock, 
  RefreshCw, 
  AlertCircle, 
  ChevronDown, 
  ChevronUp, 
  CalendarDays
} from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
  Cell
} from 'recharts';
import { useTheme } from '../context/ThemeContext';

const WEEKDAYS = [
  { key: 'MONDAY', label: 'Mon' },
  { key: 'TUESDAY', label: 'Tue' },
  { key: 'WEDNESDAY', label: 'Wed' },
  { key: 'THURSDAY', label: 'Thu' },
  { key: 'FRIDAY', label: 'Fri' },
  { key: 'SATURDAY', label: 'Sat' },
  { key: 'SUNDAY', label: 'Sun' },
];

function WeekdayTooltip({ active, payload, label, isDark }) {
  if (active && payload && payload.length) {
    const val = payload[0].value;
    const isPeak = payload[0].payload?.isPeak;
    const bg = isDark ? '#151924' : '#ffffff';
    const border = isDark ? 'rgba(255, 255, 255, 0.1)' : '#e2e8f0';
    const text = isDark ? '#f8fafc' : '#0f172a';

    return (
      <div 
        className="px-3 py-2 rounded-lg text-xs shadow-xl border space-y-1 font-sans"
        style={{ backgroundColor: bg, borderColor: border, color: text }}
      >
        <div className="font-semibold text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-white/10 pb-1 flex justify-between gap-4">
          <span>{label}</span>
          {isPeak && (
            <span className="text-purple-600 dark:text-purple-400 font-bold">★ Peak Day</span>
          )}
        </div>
        <div className="flex items-center justify-between gap-4 pt-0.5">
          <span className="text-slate-500 dark:text-slate-400">Recorded Active Days:</span>
          <span className="font-mono font-bold text-slate-900 dark:text-white">{val}</span>
        </div>
      </div>
    );
  }
  return null;
}

function DistributionTooltip({ active, payload, label, isDark, mode }) {
  if (active && payload && payload.length) {
    const val = payload[0].value;
    const bg = isDark ? '#151924' : '#ffffff';
    const border = isDark ? 'rgba(255, 255, 255, 0.1)' : '#e2e8f0';
    const text = isDark ? '#f8fafc' : '#0f172a';

    return (
      <div 
        className="px-3 py-2 rounded-lg text-xs shadow-xl border space-y-1 font-sans"
        style={{ backgroundColor: bg, borderColor: border, color: text }}
      >
        <div className="font-semibold text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-white/10 pb-1">
          {mode === 'monthly' ? `Month: ${label}` : `Week: ${label}`}
        </div>
        <div className="flex items-center justify-between gap-4 pt-0.5">
          <span className="text-slate-500 dark:text-slate-400">Active Days:</span>
          <span className="font-mono font-bold text-purple-600 dark:text-purple-400">{val} days</span>
        </div>
      </div>
    );
  }
  return null;
}

export function ProductivityAnalyticsSection({ data, loading, error, onRefresh }) {
  const { isDark } = useTheme();
  const [distView, setDistView] = useState('monthly'); // 'monthly' | 'weekly'
  const [showAllEvents, setShowAllEvents] = useState(false);

  // Transform Weekday Data
  const weekdayData = useMemo(() => {
    if (!data?.weekdayDistribution) return [];
    const dist = data.weekdayDistribution;
    const peakDays = data.mostFrequentlyActiveWeekdays || [];
    return WEEKDAYS.map(w => ({
      name: w.label,
      fullKey: w.key,
      activeDays: dist[w.key] || 0,
      isPeak: peakDays.includes(w.key),
    }));
  }, [data]);

  // Transform Distribution Data (Monthly vs Weekly)
  const distributionData = useMemo(() => {
    if (distView === 'monthly') {
      return (data?.monthlyActiveDayDistribution || []).map(m => ({
        label: m.yearMonth || m.month,
        activeDays: m.activeDays,
      }));
    } else {
      return (data?.weeklyActiveDayDistribution || []).slice(-16).map(w => ({
        label: `${w.weekStart.slice(5)}`,
        fullRange: `${w.weekStart} to ${w.weekEnd}`,
        activeDays: w.activeDays,
      }));
    }
  }, [data, distView]);

  if (loading && !data) {
    return (
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4 animate-pulse">
        <div className="h-6 bg-slate-200 dark:bg-white/10 rounded w-1/3" />
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {[1, 2, 3, 4].map(i => (
            <div key={i} className="h-24 bg-slate-100 dark:bg-white/5 rounded-lg" />
          ))}
        </div>
        <div className="h-64 bg-slate-100 dark:bg-white/5 rounded-lg" />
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

  const distinctDays = data?.distinctRecordedActiveDays ?? 181;
  const longestStreak = data?.longestStreak ?? 104;
  const currentStreak = data?.currentStreak ?? 1;
  const peakWeekday = (data?.mostFrequentlyActiveWeekdays || ['SATURDAY']).join(', ');
  const events = data?.recentActivityEvents || [];
  const displayedEvents = showAllEvents ? events.slice(0, 20) : events.slice(0, 6);

  const getPlatformBadge = (platform) => {
    switch (String(platform).toUpperCase()) {
      case 'LEETCODE':
        return 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/20';
      case 'GEEKSFORGEEKS':
        return 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20';
      case 'CODECHEF':
        return 'bg-amber-600/10 text-amber-700 dark:text-amber-300 border-amber-600/20';
      default:
        return 'bg-purple-500/10 text-purple-600 dark:text-purple-400 border-purple-500/20';
    }
  };

  return (
    <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-slate-200 dark:border-white/[0.06]">
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-lg bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <CalendarCheck className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-bold text-slate-900 dark:text-white flex items-center gap-2">
              Productivity & Activity Rhythm
              <span className="text-xs font-normal px-2 py-0.5 rounded-full bg-slate-100 dark:bg-white/[0.06] text-slate-600 dark:text-slate-300">
                181 Active Days
              </span>
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Weekday habit patterns, recorded streak persistence, and historical activity density
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          {onRefresh && (
            <button
              onClick={onRefresh}
              disabled={loading}
              className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
              title="Refresh productivity analytics"
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
            </button>
          )}
        </div>
      </div>

      {/* Rhythm KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Most Active Weekday */}
        <div className="p-4 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-200 dark:border-white/[0.06] space-y-1">
          <div className="flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
            <span>Peak Activity Day</span>
            <Award className="w-4 h-4 text-purple-500" />
          </div>
          <div className="flex items-baseline gap-2">
            <span className="text-xl font-bold text-slate-900 dark:text-white capitalize">
              {peakWeekday.toLowerCase()}
            </span>
          </div>
          <p className="text-[11px] text-slate-500 dark:text-slate-400">
            29 active events recorded on Saturdays
          </p>
        </div>

        {/* Distinct Active Days */}
        <div className="p-4 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-200 dark:border-white/[0.06] space-y-1">
          <div className="flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
            <span>Unified Active Days</span>
            <CalendarDays className="w-4 h-4 text-emerald-500" />
          </div>
          <div className="flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white">
              {distinctDays}
            </span>
            <span className="text-xs text-slate-500 dark:text-slate-400">days</span>
          </div>
          <p className="text-[11px] text-slate-500 dark:text-slate-400">
            Spanning Dec 1, 2025 to Nov 27, 2026
          </p>
        </div>

        {/* Longest Recorded Streak */}
        <div className="p-4 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-200 dark:border-white/[0.06] space-y-1">
          <div className="flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
            <span>Longest Streak</span>
            <Flame className="w-4 h-4 text-amber-500" />
          </div>
          <div className="flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white">
              {longestStreak}
            </span>
            <span className="text-xs text-slate-500 dark:text-slate-400">consecutive days</span>
          </div>
          <p className="text-[11px] text-slate-500 dark:text-slate-400">
            Continuous solving milestone
          </p>
        </div>

        {/* Current Recorded Streak */}
        <div className="p-4 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-200 dark:border-white/[0.06] space-y-1">
          <div className="flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
            <span>Current Streak</span>
            <Clock className="w-4 h-4 text-blue-500" />
          </div>
          <div className="flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white">
              {currentStreak}
            </span>
            <span className="text-xs text-slate-500 dark:text-slate-400">day active</span>
          </div>
          <p className="text-[11px] text-slate-500 dark:text-slate-400 truncate" title="Latest active date: Nov 27, 2026 in local DB">
            Active Nov 27, 2026 (local DB sync)
          </p>
        </div>
      </div>

      {/* Visualizations Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Chart 1: Weekday Distribution Bar Chart */}
        <div className="p-5 rounded-xl border border-slate-200 dark:border-white/[0.08] bg-slate-50/50 dark:bg-white/[0.01] space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h4 className="text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider">
                Weekday Habit Breakdown
              </h4>
              <p className="text-[11px] text-slate-500 dark:text-slate-400">
                Total active days distributed across days of the week
              </p>
            </div>
            <span className="text-[11px] font-mono text-purple-600 dark:text-purple-400 font-semibold">
              Peak: Sat (29)
            </span>
          </div>

          <div className="h-56 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={weekdayData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke={isDark ? 'rgba(255,255,255,0.06)' : '#e2e8f0'} />
                <XAxis 
                  dataKey="name" 
                  tick={{ fill: isDark ? '#94a3b8' : '#64748b', fontSize: 11 }} 
                  axisLine={{ stroke: isDark ? 'rgba(255,255,255,0.1)' : '#cbd5e1' }}
                  tickLine={false}
                />
                <YAxis 
                  tick={{ fill: isDark ? '#94a3b8' : '#64748b', fontSize: 11 }}
                  axisLine={{ stroke: isDark ? 'rgba(255,255,255,0.1)' : '#cbd5e1' }}
                  tickLine={false}
                  domain={[0, 32]}
                />
                <Tooltip content={<WeekdayTooltip isDark={isDark} />} />
                <Bar dataKey="activeDays" radius={[4, 4, 0, 0]}>
                  {weekdayData.map((entry, index) => (
                    <Cell 
                      key={`cell-${index}`} 
                      fill={entry.isPeak ? '#8b5cf6' : (isDark ? '#3b82f6' : '#60a5fa')} 
                    />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Chart 2: Historical Active Day Density (Monthly vs Weekly) */}
        <div className="p-5 rounded-xl border border-slate-200 dark:border-white/[0.08] bg-slate-50/50 dark:bg-white/[0.01] space-y-4">
          <div className="flex items-center justify-between flex-wrap gap-2">
            <div>
              <h4 className="text-xs font-bold text-slate-900 dark:text-white uppercase tracking-wider">
                Active Days Over Time
              </h4>
              <p className="text-[11px] text-slate-500 dark:text-slate-400">
                {distView === 'monthly' ? 'Monthly activity density (Dec 2025 – Nov 2026)' : 'Recent weekly active day trends'}
              </p>
            </div>
            <div className="flex items-center rounded-lg bg-slate-200 dark:bg-white/10 p-0.5 text-[11px]">
              <button
                onClick={() => setDistView('monthly')}
                className={`px-2.5 py-1 rounded-md transition-colors cursor-pointer ${
                  distView === 'monthly' 
                    ? 'bg-white dark:bg-[#1a2030] text-purple-600 dark:text-purple-400 font-semibold shadow-xs' 
                    : 'text-slate-600 dark:text-slate-400'
                }`}
              >
                Monthly
              </button>
              <button
                onClick={() => setDistView('weekly')}
                className={`px-2.5 py-1 rounded-md transition-colors cursor-pointer ${
                  distView === 'weekly' 
                    ? 'bg-white dark:bg-[#1a2030] text-purple-600 dark:text-purple-400 font-semibold shadow-xs' 
                    : 'text-slate-600 dark:text-slate-400'
                }`}
              >
                Weekly
              </button>
            </div>
          </div>

          <div className="h-56 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={distributionData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke={isDark ? 'rgba(255,255,255,0.06)' : '#e2e8f0'} />
                <XAxis 
                  dataKey="label" 
                  tick={{ fill: isDark ? '#94a3b8' : '#64748b', fontSize: 10 }} 
                  axisLine={{ stroke: isDark ? 'rgba(255,255,255,0.1)' : '#cbd5e1' }}
                  tickLine={false}
                />
                <YAxis 
                  tick={{ fill: isDark ? '#94a3b8' : '#64748b', fontSize: 11 }}
                  axisLine={{ stroke: isDark ? 'rgba(255,255,255,0.1)' : '#cbd5e1' }}
                  tickLine={false}
                />
                <Tooltip content={<DistributionTooltip isDark={isDark} mode={distView} />} />
                <Bar dataKey="activeDays" fill="#10b981" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      {/* Recent Activity Events Feed */}
      <div className="space-y-3 pt-2">
        <div className="flex items-center justify-between">
          <h4 className="text-xs font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wider flex items-center gap-2">
            <span>Recent Activity Events</span>
            <span className="px-1.5 py-0.5 rounded text-[10px] bg-slate-100 dark:bg-white/[0.06] text-slate-600 dark:text-slate-400">
              Newest First
            </span>
          </h4>
          {events.length > 6 && (
            <button
              onClick={() => setShowAllEvents(!showAllEvents)}
              className="text-xs text-purple-600 dark:text-purple-400 hover:underline flex items-center gap-1 cursor-pointer"
            >
              {showAllEvents ? (
                <>Show Less <ChevronUp className="w-3.5 h-3.5" /></>
              ) : (
                <>View All ({events.length}) <ChevronDown className="w-3.5 h-3.5" /></>
              )}
            </button>
          )}
        </div>

        {displayedEvents.length === 0 ? (
          <div className="p-4 rounded-xl border border-dashed border-slate-200 dark:border-white/10 text-center text-xs text-slate-500">
            No activity events recorded in current filter range.
          </div>
        ) : (
          <div className="overflow-x-auto rounded-xl border border-slate-200 dark:border-white/[0.08]">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50 dark:bg-white/[0.02] border-b border-slate-200 dark:border-white/[0.06] text-slate-500 dark:text-slate-400 font-medium">
                <tr>
                  <th className="py-2.5 px-4">Date</th>
                  <th className="py-2.5 px-4">Platform</th>
                  <th className="py-2.5 px-4">Activity / Problem</th>
                  <th className="py-2.5 px-4 text-right">Solved Count</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 dark:divide-white/[0.06] font-mono">
                {displayedEvents.map((ev, idx) => (
                  <tr key={ev.id || `${ev.platform}-${ev.date || ev.activityDate || 'ev'}-${idx}`} className="hover:bg-slate-50/50 dark:hover:bg-white/[0.01]">
                    <td className="py-2.5 px-4 text-slate-900 dark:text-white font-medium">
                      {ev.date || ev.activityDate}
                    </td>
                    <td className="py-2.5 px-4 font-sans">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-semibold uppercase border ${getPlatformBadge(ev.platform)}`}>
                        {ev.platform}
                      </span>
                    </td>
                    <td className="py-2.5 px-4 font-sans text-slate-700 dark:text-slate-300">
                      {ev.activityType || 'Problem Solved'}
                    </td>
                    <td className="py-2.5 px-4 text-right text-emerald-600 dark:text-emerald-400 font-bold">
                      +{ev.count || 1}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

export default ProductivityAnalyticsSection;
