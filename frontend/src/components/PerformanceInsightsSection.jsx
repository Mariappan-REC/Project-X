import React from 'react';
import { 
  Lightbulb, 
  Layers, 
  PieChart, 
  Flame, 
  TrendingUp, 
  Target, 
  AlertTriangle, 
  Clock, 
  ShieldCheck, 
  RefreshCw, 
  AlertCircle,
  Compass,
  CheckCircle2
} from 'lucide-react';

const CATEGORY_CONFIG = {
  PLATFORM_CONCENTRATION: {
    label: 'Platform Concentration',
    icon: Layers,
    color: '#8b5cf6',
    badgeClass: 'bg-purple-500/10 text-purple-600 dark:text-purple-400 border-purple-500/20',
  },
  DIFFICULTY_DISTRIBUTION: {
    label: 'Difficulty Allocation',
    icon: PieChart,
    color: '#6366f1',
    badgeClass: 'bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 border-indigo-500/20',
  },
  CODING_CONSISTENCY: {
    label: 'Coding Consistency',
    icon: Flame,
    color: '#f97316',
    badgeClass: 'bg-orange-500/10 text-orange-600 dark:text-orange-400 border-orange-500/20',
  },
  PROGRESS_TRAJECTORY: {
    label: 'Progress Trajectory',
    icon: TrendingUp,
    color: '#10b981',
    badgeClass: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20',
  },
  MILESTONE_PROXIMITY: {
    label: 'Milestone Proximity',
    icon: Target,
    color: '#3b82f6',
    badgeClass: 'bg-blue-500/10 text-blue-600 dark:text-blue-400 border-blue-500/20',
  },
  INSUFFICIENT_HISTORICAL_DATA: {
    label: 'Longitudinal Coverage',
    icon: AlertTriangle,
    color: '#f59e0b',
    badgeClass: 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/20',
  },
  RECENT_ACTIVITY: {
    label: 'Recent Activity',
    icon: Clock,
    color: '#06b6d4',
    badgeClass: 'bg-cyan-500/10 text-cyan-600 dark:text-cyan-400 border-cyan-500/20',
  },
};

export function PerformanceInsightsSection({ data, loading, error, onRefresh }) {
  if (loading && !data) {
    return (
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4 animate-pulse">
        <div className="h-6 bg-slate-200 dark:bg-white/10 rounded w-1/3" />
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {[1, 2, 3, 4].map((i) => (
            <div key={i} className="h-44 bg-slate-100 dark:bg-white/5 rounded-lg" />
          ))}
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

  const insights = data?.insights || [];

  return (
    <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-slate-200 dark:border-white/[0.06]">
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-lg bg-amber-500/10 text-amber-600 dark:text-amber-400">
            <Lightbulb className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-bold text-slate-900 dark:text-white flex items-center gap-2">
              Rule-Based Performance Insights
              <span className="text-xs font-normal px-2 py-0.5 rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
                Deterministic
              </span>
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Evaluated strictly from persistent database snapshots and verified activity records
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <span className="text-xs font-mono text-slate-400">
            {insights.length} active insights
          </span>
          {onRefresh && (
            <button
              onClick={onRefresh}
              disabled={loading}
              className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
              title="Refresh insights"
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
            </button>
          )}
        </div>
      </div>

      {/* Insights Grid */}
      {insights.length === 0 ? (
        <div className="p-6 rounded-xl border border-dashed border-slate-200 dark:border-white/10 text-center text-xs text-slate-500">
          No rule-based insights currently triggered for the selected filter range.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {insights.map((insight, idx) => {
            const config = CATEGORY_CONFIG[insight.category] || {
              label: insight.category,
              icon: Lightbulb,
              badgeClass: 'bg-slate-100 dark:bg-white/10 text-slate-600 dark:text-slate-300 border-slate-200',
            };
            const IconComponent = config.icon;
            const metrics = insight.supportingMetrics || {};

            return (
              <div
                key={`${insight.category}-${idx}`}
                className="p-5 rounded-xl border border-slate-200 dark:border-white/[0.08] bg-white dark:bg-[#121620] space-y-3.5 shadow-xs flex flex-col justify-between"
              >
                <div className="space-y-2.5">
                  {/* Category Pill & Title */}
                  <div className="flex items-center justify-between gap-2">
                    <span className={`px-2 py-0.5 rounded text-[10px] font-bold uppercase tracking-wider flex items-center gap-1.5 border ${config.badgeClass}`}>
                      <IconComponent className="w-3 h-3" />
                      {config.label}
                    </span>
                    <span className="text-[11px] font-mono text-slate-400 dark:text-slate-500">
                      Rule-Based
                    </span>
                  </div>

                  <h4 className="text-sm font-bold text-slate-900 dark:text-white leading-snug">
                    {insight.title}
                  </h4>

                  <p className="text-xs text-slate-600 dark:text-slate-300 leading-relaxed">
                    {insight.explanation}
                  </p>

                  {/* Supporting Metrics Badges */}
                  {Object.keys(metrics).length > 0 && (
                    <div className="flex flex-wrap gap-1.5 pt-1">
                      {Object.entries(metrics).map(([k, v]) => (
                        <span
                          key={k}
                          className="px-2 py-0.5 rounded text-[10px] font-mono bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-400 border border-slate-200 dark:border-white/[0.06]"
                        >
                          {k}: <strong className="text-slate-900 dark:text-white">{String(v)}</strong>
                        </span>
                      ))}
                    </div>
                  )}
                </div>

                <div className="space-y-2.5 pt-2 border-t border-slate-200 dark:border-white/[0.06]">
                  {/* Actionable Recommendation */}
                  {insight.actionableRecommendation && (
                    <div className="p-2.5 rounded-lg bg-emerald-500/5 dark:bg-emerald-500/[0.03] border border-emerald-500/20 flex items-start gap-2 text-xs text-emerald-900 dark:text-emerald-300">
                      <Compass className="w-4 h-4 text-emerald-500 shrink-0 mt-0.5" />
                      <p className="leading-relaxed">
                        <strong className="text-emerald-700 dark:text-emerald-400">Recommendation:</strong> {insight.actionableRecommendation}
                      </p>
                    </div>
                  )}

                  {/* Observation Coverage / Confidence Rationale */}
                  <div className="flex items-center justify-between text-[11px] text-slate-400">
                    <span className="truncate max-w-[55%]">
                      Coverage: {insight.observationCoverage}
                    </span>
                    <span className="flex items-center gap-1 text-slate-500 dark:text-slate-400">
                      <CheckCircle2 className="w-3 h-3 text-emerald-500" /> Grounded
                    </span>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Zero AI Hallucination Guarantee Banner */}
      <div className="p-3 rounded-lg bg-amber-500/5 border border-amber-500/20 flex items-center justify-between flex-wrap gap-2 text-xs text-amber-800 dark:text-amber-300">
        <div className="flex items-center gap-2">
          <ShieldCheck className="w-4 h-4 text-amber-500 shrink-0" />
          <span>
            {data?.safeguardNote || 'Rule-based deterministic insights derived from verified historical records. No generative models or probabilistic guessing used.'}
          </span>
        </div>
        <span className="text-[10px] uppercase font-bold tracking-wider px-2 py-0.5 rounded bg-amber-500/10 border border-amber-500/20">
          Deterministic Safeguard
        </span>
      </div>
    </div>
  );
}

export default PerformanceInsightsSection;
