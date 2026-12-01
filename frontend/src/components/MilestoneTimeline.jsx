import React from 'react';
import { 
  Trophy, 
  CheckCircle2, 
  CircleDot, 
  Lock, 
  Sparkles, 
  Calendar,
  AlertCircle
} from 'lucide-react';

export function MilestoneTimeline({ milestonesData, loading, error }) {
  if (loading && !milestonesData) {
    return (
      <div className="p-6 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] animate-pulse">
        <div className="h-5 w-48 bg-slate-200 dark:bg-white/[0.06] rounded-md mb-4" />
        <div className="space-y-3">
          <div className="h-16 bg-slate-100 dark:bg-white/[0.03] rounded-xl" />
          <div className="h-16 bg-slate-100 dark:bg-white/[0.03] rounded-xl" />
          <div className="h-16 bg-slate-100 dark:bg-white/[0.03] rounded-xl" />
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-5 rounded-2xl bg-rose-500/10 border border-rose-500/20 text-rose-700 dark:text-rose-400 text-xs flex items-center gap-2">
        <AlertCircle className="w-4 h-4 shrink-0" />
        <span>{error}</span>
      </div>
    );
  }

  if (!milestonesData) return null;

  const currentSolved = milestonesData.currentSolved || 0;
  const milestones = milestonesData.milestones || [];
  const nextMilestone = milestonesData.nextMilestone;
  const nextTarget = nextMilestone ? (nextMilestone.threshold || nextMilestone.targetSolved) : null;
  const completedCount = milestones.filter(m => m.achieved || m.isAchieved).length;
  const totalCount = milestones.length;

  return (
    <div className="p-6 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4 mb-6 pb-4 border-b border-slate-100 dark:border-white/[0.06]">
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <Trophy className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-bold text-slate-900 dark:text-white">
              Dynamic Milestone Roadmap
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Verified problem thresholds tracked against historical telemetry
            </p>
          </div>
        </div>

        <div className="flex items-center gap-3 font-mono">
          <div className="text-xs text-slate-500">
            Completed: <strong className="text-purple-600 dark:text-purple-400 font-bold">{completedCount}</strong> / {totalCount}
          </div>
          <span className="px-2.5 py-1 text-xs font-semibold rounded-full bg-purple-500/10 text-purple-700 dark:text-purple-300 border border-purple-500/20">
            Current: {currentSolved}
          </span>
        </div>
      </div>

      {/* Next Milestone Spotlight if present */}
      {nextMilestone && (
        <div className="mb-6 p-5 rounded-xl bg-linear-to-r from-purple-500/10 via-indigo-500/5 to-transparent border border-purple-500/20">
          <div className="flex flex-wrap items-center justify-between gap-3 mb-3">
            <div className="flex items-center gap-2">
              <Sparkles className="w-4 h-4 text-purple-600 dark:text-purple-400" />
              <span className="text-xs font-bold uppercase tracking-wider text-purple-700 dark:text-purple-300">
                Immediate Target
              </span>
              <span className="text-xs font-mono font-bold px-2 py-0.5 rounded-md bg-purple-500/20 text-purple-800 dark:text-purple-200">
                {nextTarget} Solved
              </span>
            </div>

            <div className="text-xs font-mono font-semibold text-purple-700 dark:text-purple-300">
              {nextMilestone.remainingProblems} problems to go ({(nextMilestone.completionPercentage || nextMilestone.progressPercentage || 0).toFixed(1)}%)
            </div>
          </div>

          <div className="h-2.5 rounded-full bg-purple-500/20 overflow-hidden mb-2">
            <div
              className="h-full bg-purple-600 transition-all duration-700"
              style={{ width: `${Math.min(100, nextMilestone.completionPercentage || nextMilestone.progressPercentage || 0)}%` }}
            />
          </div>

          <div className="flex justify-between items-center text-[11px] text-slate-500 dark:text-slate-400">
            <span>{nextMilestone.title}: {nextMilestone.description}</span>
            <span className="font-mono">{currentSolved} / {nextTarget}</span>
          </div>
        </div>
      )}

      {/* Milestones List */}
      <div className="space-y-3">
        {milestones.map((m) => {
          const threshold = m.threshold || m.targetSolved;
          const isNext = nextTarget && nextTarget === threshold;
          const isAchieved = m.achieved || m.isAchieved;
          const achievementDate = m.observedAchievementDate || m.achievedDate;
          const note = m.achievementNote || (m.isAchievedPriorToTracking ? 'Achieved prior to tracking' : (achievementDate ? `Achieved on ${achievementDate}` : 'Achieved'));

          return (
            <div
              key={threshold}
              className={`p-4 rounded-xl border transition-all duration-150 flex flex-wrap items-center justify-between gap-4 ${
                isAchieved
                  ? 'bg-slate-50/50 dark:bg-white/[0.02] border-slate-200/80 dark:border-white/[0.05]'
                  : isNext
                  ? 'bg-purple-50/50 dark:bg-purple-950/10 border-purple-300 dark:border-purple-500/30 shadow-xs'
                  : 'bg-white dark:bg-white/[0.01] border-slate-100 dark:border-white/[0.03] opacity-75'
              }`}
            >
              <div className="flex items-center gap-3.5 min-w-[240px]">
                <div className={`p-2 rounded-lg shrink-0 ${
                  isAchieved
                    ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                    : isNext
                    ? 'bg-purple-500/10 text-purple-600 dark:text-purple-400 animate-pulse'
                    : 'bg-slate-100 dark:bg-white/[0.05] text-slate-400'
                }`}>
                  {isAchieved ? (
                    <CheckCircle2 className="w-4 h-4" />
                  ) : isNext ? (
                    <CircleDot className="w-4 h-4" />
                  ) : (
                    <Lock className="w-4 h-4" />
                  )}
                </div>

                <div>
                  <div className="flex items-center gap-2">
                    <h4 className="text-xs font-bold text-slate-900 dark:text-white">
                      {m.title}
                    </h4>
                    <span className="text-[11px] font-mono font-semibold px-2 py-0.5 rounded-md bg-slate-100 dark:bg-white/[0.05] text-slate-700 dark:text-slate-300">
                      {threshold}
                    </span>
                  </div>
                  <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">
                    {note}
                  </p>
                </div>
              </div>

              {/* Status & Timing */}
              <div className="text-right">
                {isAchieved ? (
                  <div className="flex items-center gap-1.5 text-xs font-semibold text-emerald-600 dark:text-emerald-400">
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    <span>
                      {note}
                    </span>
                  </div>
                ) : isNext ? (
                  <div className="text-right">
                    <span className="text-xs font-mono font-bold text-purple-600 dark:text-purple-400">
                      {m.remainingProblems} to go
                    </span>
                    <div className="text-[10px] text-slate-400 font-mono">
                      {(m.completionPercentage || m.progressPercentage || 0).toFixed(1)}% done
                    </div>
                  </div>
                ) : (
                  <div className="text-right">
                    <span className="text-xs font-mono text-slate-400">
                      {m.remainingProblems} to go
                    </span>
                    <div className="text-[10px] text-slate-400">
                      Upcoming
                    </div>
                  </div>
                )}
              </div>
            </div>
          );
        })}
      </div>

      {/* Footer Info */}
      <div className="mt-5 pt-4 border-t border-slate-100 dark:border-white/[0.06] flex items-center justify-between text-[11px] text-slate-400">
        <span className="flex items-center gap-1">
          <Calendar className="w-3.5 h-3.5" />
          Achievement dates verified against snapshot timestamps (Asia/Kolkata).
        </span>
        <span className="font-mono">
          Phase 9.4 Milestone Intelligence
        </span>
      </div>
    </div>
  );
}
