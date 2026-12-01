import React from 'react';
import { 
  TrendingUp, 
  Calendar, 
  CheckCircle2, 
  AlertTriangle, 
  Clock, 
  Flame, 
  Compass, 
  Info,
  ShieldCheck,
  Sparkles
} from 'lucide-react';

export function GoalProjectionCard({ projection, loading, error }) {
  if (loading && !projection) {
    return (
      <div className="p-6 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] animate-pulse">
        <div className="h-5 w-48 bg-slate-200 dark:bg-white/[0.06] rounded-md mb-4" />
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="h-32 bg-slate-100 dark:bg-white/[0.03] rounded-xl" />
          <div className="h-32 bg-slate-100 dark:bg-white/[0.03] rounded-xl" />
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-5 rounded-2xl bg-rose-500/10 border border-rose-500/20 text-rose-700 dark:text-rose-400 text-xs flex items-center gap-2">
        <AlertTriangle className="w-4 h-4 shrink-0" />
        <span>{error}</span>
      </div>
    );
  }

  if (!projection) return null;

  const status = projection.goalStatus || projection.status;
  const currentSolved = projection.currentSolved || 0;
  const targetSolved = projection.targetSolved || 0;
  const remainingProblems = projection.remainingProblems !== undefined ? projection.remainingProblems : Math.max(0, targetSolved - currentSolved);
  const completionPercentage = projection.completionPercentage || 0;
  const planned = projection.plannedProjection;
  const historical = projection.historicalProjection;
  const semanticNote = projection.semanticNote || projection.statusMessage;

  const isAchieved = status === 'ACHIEVED' || remainingProblems === 0;

  // Feasibility styling helper
  const getFeasibilityBadge = (feasibilityKey) => {
    switch (feasibilityKey) {
      case 'ON_TRACK':
      case 'FEASIBLE':
      case 'REALISTIC':
        return {
          bg: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20',
          label: 'Realistic / Feasible',
        };
      case 'CHALLENGING':
        return {
          bg: 'bg-sky-500/10 text-sky-600 dark:text-sky-400 border-sky-500/20',
          label: 'Challenging',
        };
      case 'AGGRESSIVE':
      case 'HIGH_EFFORT':
        return {
          bg: 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/20',
          label: 'Aggressive / High Effort',
        };
      case 'PAST_DEADLINE':
        return {
          bg: 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border-rose-500/20',
          label: 'Deadline Passed',
        };
      case 'ALREADY_ACHIEVED':
        return {
          bg: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20',
          label: 'Already Achieved',
        };
      default:
        return {
          bg: 'bg-slate-500/10 text-slate-600 dark:text-slate-400 border-slate-500/20',
          label: feasibilityKey || 'Standard Pacing',
        };
    }
  };

  const hasDeadline = planned?.targetDeadline || planned?.targetDate;
  const deadlineDate = planned?.targetDeadline || planned?.targetDate;
  const deadlineDays = planned?.daysToTargetDate !== undefined ? planned.daysToTargetDate : planned?.targetDaysRemaining;
  const requiredPace = planned?.requiredDailyPace;
  const feasibilityStyle = getFeasibilityBadge(planned?.paceFeasibility);

  return (
    <div className="space-y-6">
      {/* Top Banner & Progress Bar */}
      <div className="p-6 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-4 mb-4">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-xl bg-purple-500/10 text-purple-600 dark:text-purple-400">
              <TrendingUp className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-base font-bold text-slate-900 dark:text-white">
                  Goal Progress & Projection Analysis
                </h3>
                <span className={`text-[11px] font-semibold px-2 py-0.5 rounded-full border ${
                  isAchieved 
                    ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20'
                    : 'bg-purple-500/10 text-purple-600 dark:text-purple-400 border-purple-500/20'
                }`}>
                  {isAchieved ? 'Goal Achieved' : `${completionPercentage.toFixed(1)}% Completed`}
                </span>
              </div>
              <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                {semanticNote || (isAchieved ? 'Goal reached' : `Calculated progress toward ${targetSolved} problems`)}
              </p>
            </div>
          </div>

          <div className="text-right font-mono">
            <div className="text-2xl font-bold text-slate-900 dark:text-white">
              {currentSolved} <span className="text-slate-400 text-sm font-normal">/ {targetSolved}</span>
            </div>
            <div className="text-xs text-slate-500">
              {remainingProblems > 0 ? `${remainingProblems} problems remaining` : 'Target reached'}
            </div>
          </div>
        </div>

        {/* Progress Bar */}
        <div className="h-3 rounded-full bg-slate-100 dark:bg-white/[0.06] overflow-hidden mb-2">
          <div
            className={`h-full transition-all duration-700 ${
              isAchieved 
                ? 'bg-emerald-500' 
                : 'bg-linear-to-r from-purple-500 to-indigo-500'
            }`}
            style={{ width: `${Math.min(100, completionPercentage)}%` }}
          />
        </div>

        <div className="flex justify-between items-center text-[11px] font-mono text-slate-400">
          <span>Current: {currentSolved}</span>
          <span>Target: {targetSolved}</span>
        </div>
      </div>

      {/* Dual Projections Grid: Planned vs Historical */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Card A: Planned Pace Projection */}
        <div className="p-6 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-3 mb-4 border-b border-slate-100 dark:border-white/[0.06]">
              <div className="flex items-center gap-2">
                <Flame className="w-4 h-4 text-amber-500" />
                <h4 className="text-sm font-bold text-slate-900 dark:text-white">
                  Planned Pace Model
                </h4>
              </div>
              <span className="text-[11px] font-mono font-medium px-2 py-0.5 rounded-md bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20">
                {planned?.dailyPace?.toFixed(1) || '1.0'} / day
              </span>
            </div>

            {isAchieved ? (
              <div className="py-8 text-center space-y-2">
                <CheckCircle2 className="w-10 h-10 text-emerald-500 mx-auto" />
                <p className="text-sm font-semibold text-slate-900 dark:text-white">Target Already Achieved!</p>
                <p className="text-xs text-slate-500">You have already met or exceeded this problem milestone.</p>
              </div>
            ) : (
              <div className="space-y-4">
                <div className="grid grid-cols-2 gap-3">
                  <div className="p-3.5 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-100 dark:border-white/[0.04]">
                    <span className="text-[11px] text-slate-500 flex items-center gap-1 mb-1">
                      <Clock className="w-3.5 h-3.5 text-purple-500" />
                      Estimated Duration
                    </span>
                    <div className="text-lg font-bold font-mono text-slate-900 dark:text-white">
                      {planned?.estimatedDaysRemaining || planned?.estimatedCalendarDays || 0} <span className="text-xs font-normal text-slate-400">days</span>
                    </div>
                  </div>

                  <div className="p-3.5 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-100 dark:border-white/[0.04]">
                    <span className="text-[11px] text-slate-500 flex items-center gap-1 mb-1">
                      <Calendar className="w-3.5 h-3.5 text-indigo-500" />
                      Estimated Date
                    </span>
                    <div className="text-sm font-bold font-mono text-slate-900 dark:text-white mt-1">
                      {planned?.estimatedCompletionDate || '—'}
                    </div>
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3 text-xs">
                  <div className="p-3 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-100 dark:border-white/[0.04] flex items-center justify-between">
                    <span className="text-slate-500">Weekly Cadence</span>
                    <span className="font-mono font-semibold text-slate-800 dark:text-slate-200">
                      +{(planned?.plannedWeeklyProgress || planned?.weeklyProgress || 0).toFixed(1)} / wk
                    </span>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-100 dark:border-white/[0.04] flex items-center justify-between">
                    <span className="text-slate-500">Monthly Cadence</span>
                    <span className="font-mono font-semibold text-slate-800 dark:text-slate-200">
                      +{(planned?.plannedMonthlyProgress || planned?.monthlyProgress || 0).toFixed(1)} / mo
                    </span>
                  </div>
                </div>

                {/* Deadline Evaluation if specified */}
                {hasDeadline && (
                  <div className="mt-4 p-4 rounded-xl bg-sky-500/5 dark:bg-sky-500/[0.03] border border-sky-500/20 space-y-2">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold text-slate-800 dark:text-slate-200 flex items-center gap-1.5">
                        <Sparkles className="w-3.5 h-3.5 text-sky-500" />
                        Deadline Pace Analysis
                      </span>
                      <span className={`text-[10px] font-semibold px-2 py-0.5 rounded-md border ${feasibilityStyle.bg}`}>
                        {feasibilityStyle.label}
                      </span>
                    </div>

                    <div className="grid grid-cols-2 gap-2 text-xs pt-1">
                      <div>
                        <span className="text-slate-500 text-[11px]">Selected Deadline:</span>
                        <div className="font-mono font-medium text-slate-700 dark:text-slate-300">
                          {deadlineDate} {deadlineDays !== undefined ? `(${deadlineDays} days)` : ''}
                        </div>
                      </div>
                      <div>
                        <span className="text-slate-500 text-[11px]">Required Daily Pace:</span>
                        <div className="font-mono font-bold text-sky-600 dark:text-sky-400">
                          {requiredPace !== undefined && requiredPace !== null
                            ? `${requiredPace.toFixed(2)} / day`
                            : 'N/A'}
                        </div>
                      </div>
                    </div>
                    {planned?.note && (
                      <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-1 leading-relaxed">
                        {planned.note}
                      </p>
                    )}
                  </div>
                )}
              </div>
            )}
          </div>

          <div className="mt-4 pt-3 border-t border-slate-100 dark:border-white/[0.06] flex items-center gap-1.5 text-[11px] text-slate-400">
            <Compass className="w-3.5 h-3.5 text-slate-400 shrink-0" />
            <span>Mathematical pacing model based on constant velocity and Asia/Kolkata dates.</span>
          </div>
        </div>

        {/* Card B: Historical Pace Projection (Honest & Conservative) */}
        <div className="p-6 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-3 mb-4 border-b border-slate-100 dark:border-white/[0.06]">
              <div className="flex items-center gap-2">
                <ShieldCheck className="w-4 h-4 text-emerald-500" />
                <h4 className="text-sm font-bold text-slate-900 dark:text-white">
                  Historical Velocity Model
                </h4>
              </div>
              <span className={`text-[11px] font-mono font-semibold px-2 py-0.5 rounded-md border ${
                historical?.status === 'INSUFFICIENT_DATA'
                  ? 'bg-amber-500/10 text-amber-700 dark:text-amber-400 border-amber-500/20'
                  : 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border-emerald-500/20'
              }`}>
                {historical?.status === 'INSUFFICIENT_DATA' ? 'Insufficient History' : 'Empirical Pace'}
              </span>
            </div>

            {historical?.status === 'INSUFFICIENT_DATA' ? (
              <div className="space-y-4">
                <div className="p-4 rounded-xl bg-amber-500/10 dark:bg-amber-500/[0.05] border border-amber-500/20 text-slate-700 dark:text-slate-300 space-y-2">
                  <div className="flex items-center gap-2 text-xs font-semibold text-amber-700 dark:text-amber-400">
                    <Info className="w-4 h-4 shrink-0" />
                    <span>Scientific Qualification Safeguard</span>
                  </div>
                  <p className="text-xs leading-relaxed text-slate-600 dark:text-slate-400">
                    {historical.eligibilityReason || historical.eligibilityNote || 'At least 14 elapsed days and 8 observation points required for empirical regression.'}
                  </p>
                </div>

                {/* Qualification Checklist */}
                <div className="space-y-2 text-xs">
                  <div className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
                    Eligibility Thresholds
                  </div>

                  <div className="p-3 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-100 dark:border-white/[0.04] flex items-center justify-between">
                    <span className="text-slate-600 dark:text-slate-400">Observation Dates Recorded:</span>
                    <span className="font-mono font-semibold text-amber-600 dark:text-amber-400">
                      {historical.observationPointsCount || 0} / 8 dates
                    </span>
                  </div>

                  <div className="p-3 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-100 dark:border-white/[0.04] flex items-center justify-between">
                    <span className="text-slate-600 dark:text-slate-400">Elapsed Snapshot Window:</span>
                    <span className="font-mono font-semibold text-amber-600 dark:text-amber-400">
                      {historical.elapsedObservationDays || 0} / 14 days
                    </span>
                  </div>
                </div>

                <p className="text-[11px] text-slate-400 leading-relaxed italic">
                  Project X adheres strictly to verified telemetry and never synthesizes fictional historical velocity. Projections will automatically activate as daily syncs accumulate.
                </p>
              </div>
            ) : (
              <div className="space-y-4">
                <div className="grid grid-cols-2 gap-3">
                  <div className="p-3.5 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-100 dark:border-white/[0.04]">
                    <span className="text-[11px] text-slate-500">Historical Pace</span>
                    <div className="text-lg font-bold font-mono text-emerald-600 dark:text-emerald-400">
                      {(historical?.observedDailyVelocity || historical?.historicalDailyPace || 0).toFixed(2)} / day
                    </div>
                  </div>

                  <div className="p-3.5 rounded-xl bg-slate-50 dark:bg-white/[0.02] border border-slate-100 dark:border-white/[0.04]">
                    <span className="text-[11px] text-slate-500">Estimated Completion</span>
                    <div className="text-sm font-bold font-mono text-slate-900 dark:text-white mt-1">
                      {historical?.estimatedCompletionDate || '—'}
                    </div>
                  </div>
                </div>
              </div>
            )}
          </div>

          <div className="mt-4 pt-3 border-t border-slate-100 dark:border-white/[0.06] flex items-center gap-1.5 text-[11px] text-slate-400">
            <ShieldCheck className="w-3.5 h-3.5 text-emerald-500 shrink-0" />
            <span>Telemetry integrity guarantee: zero fabricated rates or synthetic dates.</span>
          </div>
        </div>
      </div>
    </div>
  );
}
