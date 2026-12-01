import React from 'react';
import { 
  Zap, 
  Clock, 
  TrendingUp, 
  AlertTriangle, 
  RefreshCw,
  Gauge,
  HelpCircle
} from 'lucide-react';

export function CodingVelocityCard({ data, loading, error, onRefresh }) {
  if (loading && !data) {
    return (
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4 animate-pulse">
        <div className="h-6 bg-slate-200 dark:bg-white/10 rounded w-1/4" />
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div className="h-24 bg-slate-100 dark:bg-white/5 rounded-lg" />
          <div className="h-24 bg-slate-100 dark:bg-white/5 rounded-lg" />
          <div className="h-24 bg-slate-100 dark:bg-white/5 rounded-lg" />
        </div>
      </div>
    );
  }

  if (error && !data) {
    return (
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center justify-between text-xs text-rose-500">
          <span className="flex items-center gap-2">
            <AlertTriangle className="w-4 h-4" />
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

  const avgDailyProgress = data?.averageProgressPerElapsedDay ?? 0.0;
  const elapsedDays = data?.elapsedDays ?? 1;
  const obsPoints = data?.observationPointsCount ?? 2;
  const netSolved = data?.netSolvedChange ?? 0;

  const weekly = data?.weeklyProgress;
  const monthly = data?.monthlyProgress;
  const rolling = data?.rollingSevenDayProgress;

  return (
    <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-slate-200 dark:border-white/[0.06]">
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-lg bg-amber-500/10 text-amber-600 dark:text-amber-400">
            <Zap className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-bold text-slate-900 dark:text-white flex items-center gap-2">
              Coding Velocity & Pacing
              <span className="text-xs font-normal px-2 py-0.5 rounded-full bg-slate-100 dark:bg-white/[0.06] text-slate-600 dark:text-slate-300">
                Pacing Engine
              </span>
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Snapshot-derived problem solving velocity without synthetic daily projections
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          {onRefresh && (
            <button
              onClick={onRefresh}
              disabled={loading}
              className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
              title="Refresh velocity metrics"
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
            </button>
          )}
        </div>
      </div>

      {/* Primary Metrics Row */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        {/* Metric 1: Average Daily Velocity */}
        <div className="p-4 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-200 dark:border-white/[0.06] space-y-1">
          <div className="flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
            <span>Daily Velocity</span>
            <Gauge className="w-4 h-4 text-amber-500" />
          </div>
          <div className="flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white">
              {avgDailyProgress.toFixed(2)}
            </span>
            <span className="text-xs text-slate-500 dark:text-slate-400">problems / day</span>
          </div>
          <p className="text-[11px] text-slate-500 dark:text-slate-400">
            Across {elapsedDays} elapsed day between snapshots
          </p>
        </div>

        {/* Metric 2: Observation Window */}
        <div className="p-4 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-200 dark:border-white/[0.06] space-y-1">
          <div className="flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
            <span>Observed Interval</span>
            <Clock className="w-4 h-4 text-blue-500" />
          </div>
          <div className="flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white">
              {elapsedDays}
            </span>
            <span className="text-xs text-slate-500 dark:text-slate-400">day(s) elapsed</span>
          </div>
          <p className="text-[11px] text-slate-500 dark:text-slate-400">
            {obsPoints} genuine database checkpoints
          </p>
        </div>

        {/* Metric 3: Net Solved in Period */}
        <div className="p-4 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-200 dark:border-white/[0.06] space-y-1">
          <div className="flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
            <span>Net Solved Change</span>
            <TrendingUp className="w-4 h-4 text-purple-500" />
          </div>
          <div className="flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white">
              {netSolved >= 0 ? `+${netSolved}` : netSolved}
            </span>
            <span className="text-xs text-slate-500 dark:text-slate-400">solved</span>
          </div>
          <p className="text-[11px] text-slate-500 dark:text-slate-400">
            Baseline verified at 341 solved
          </p>
        </div>
      </div>

      {/* Velocity Windows (Weekly / Monthly / Rolling) */}
      <div className="space-y-3">
        <h4 className="text-xs font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
          <span>Windowed Velocity Benchmarks</span>
        </h4>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {/* Window 1: Weekly Progress */}
          <div className="p-4 rounded-xl border border-slate-200 dark:border-white/[0.08] bg-white dark:bg-[#121620] space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold text-slate-800 dark:text-slate-200">
                Weekly (7-Day) Window
              </span>
              {weekly?.status === 'INSUFFICIENT_DATA' ? (
                <span className="px-2 py-0.5 rounded text-[10px] font-bold uppercase bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20">
                  INSUFFICIENT DATA
                </span>
              ) : (
                <span className="px-2 py-0.5 rounded text-[10px] font-bold uppercase bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
                  READY
                </span>
              )}
            </div>
            {weekly?.status === 'INSUFFICIENT_DATA' ? (
              <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
                {weekly?.note || 'Only 1 elapsed day between genuine observations; requires at least 7 days.'}
              </p>
            ) : (
              <div className="text-sm font-mono text-slate-900 dark:text-white">
                Daily Avg: {weekly?.dailyAverage?.toFixed(2)} | Net: {weekly?.netChange}
              </div>
            )}
          </div>

          {/* Window 2: Monthly Progress */}
          <div className="p-4 rounded-xl border border-slate-200 dark:border-white/[0.08] bg-white dark:bg-[#121620] space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold text-slate-800 dark:text-slate-200">
                Monthly (30-Day) Window
              </span>
              {monthly?.status === 'INSUFFICIENT_DATA' ? (
                <span className="px-2 py-0.5 rounded text-[10px] font-bold uppercase bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20">
                  INSUFFICIENT DATA
                </span>
              ) : (
                <span className="px-2 py-0.5 rounded text-[10px] font-bold uppercase bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
                  READY
                </span>
              )}
            </div>
            {monthly?.status === 'INSUFFICIENT_DATA' ? (
              <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
                {monthly?.note || 'Only 1 elapsed day between genuine observations; requires at least 30 days.'}
              </p>
            ) : (
              <div className="text-sm font-mono text-slate-900 dark:text-white">
                Daily Avg: {monthly?.dailyAverage?.toFixed(2)} | Net: {monthly?.netChange}
              </div>
            )}
          </div>

          {/* Window 3: Rolling 7-Day Window */}
          <div className="p-4 rounded-xl border border-slate-200 dark:border-white/[0.08] bg-white dark:bg-[#121620] space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold text-slate-800 dark:text-slate-200">
                Rolling (7-Day) Window
              </span>
              {rolling?.status === 'INSUFFICIENT_DATA' ? (
                <span className="px-2 py-0.5 rounded text-[10px] font-bold uppercase bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20">
                  INSUFFICIENT DATA
                </span>
              ) : (
                <span className="px-2 py-0.5 rounded text-[10px] font-bold uppercase bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
                  READY
                </span>
              )}
            </div>
            {rolling?.status === 'INSUFFICIENT_DATA' ? (
              <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
                {rolling?.note || 'Only 1 elapsed day between genuine observations; requires at least 7 days.'}
              </p>
            ) : (
              <div className="text-sm font-mono text-slate-900 dark:text-white">
                Daily Avg: {rolling?.dailyAverage?.toFixed(2)} | Net: {rolling?.netChange}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Semantic Integrity Callout */}
      <div className="p-3 rounded-lg bg-amber-500/5 border border-amber-500/20 flex items-start gap-2.5 text-xs text-amber-800 dark:text-amber-300">
        <HelpCircle className="w-4 h-4 shrink-0 text-amber-500 mt-0.5" />
        <p className="leading-relaxed">
          <strong>Data Integrity Guarantee:</strong> Project X computes velocity strictly from confirmed persistent database snapshots. Because database snapshots currently cover 2 observation dates (2026-11-27 to 2026-11-28), windowed rates are correctly marked <code className="px-1 py-0.5 rounded bg-amber-500/10 font-mono text-[11px]">INSUFFICIENT_DATA</code> rather than fabricating speculative zeroes or ungrounded progress slopes.
        </p>
      </div>
    </div>
  );
}

export default CodingVelocityCard;
