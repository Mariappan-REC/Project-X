import React from 'react';
import { Link } from 'react-router-dom';
import { Trophy, ArrowRight, Sparkles, CheckCircle2 } from 'lucide-react';
import { useMilestones } from '../hooks/useMilestones';

export function OverviewMilestoneCard({ platform = 'ALL' }) {
  const { data, loading, error } = useMilestones({ platform });

  if (loading && !data) {
    return (
      <div className="p-5 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs animate-pulse">
        <div className="h-4 w-32 bg-slate-200 dark:bg-white/[0.06] rounded-md mb-3" />
        <div className="h-8 bg-slate-100 dark:bg-white/[0.03] rounded-lg" />
      </div>
    );
  }

  if (error || !data || !data.nextMilestone) {
    return null;
  }

  const { nextMilestone, currentSolved = 0 } = data;
  const target = nextMilestone.threshold || nextMilestone.targetSolved || 350;
  const remaining = nextMilestone.remainingProblems !== undefined ? nextMilestone.remainingProblems : Math.max(0, target - currentSolved);
  const progressPct = nextMilestone.completionPercentage || nextMilestone.progressPercentage || 0;
  const title = nextMilestone.title || `${target} Solved Milestone`;

  return (
    <div className="p-5 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs hover:border-purple-300 dark:hover:border-purple-500/30 transition-all duration-200">
      <div className="flex flex-wrap items-center justify-between gap-3 mb-3">
        <div className="flex items-center gap-2.5">
          <div className="p-2 rounded-xl bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <Trophy className="w-4 h-4" />
          </div>
          <div>
            <div className="flex items-center gap-1.5">
              <span className="text-xs font-bold uppercase tracking-wider text-purple-600 dark:text-purple-400">
                Next Milestone Target
              </span>
              <Sparkles className="w-3.5 h-3.5 text-amber-500" />
            </div>
            <h3 className="text-sm font-bold text-slate-900 dark:text-white">
              {title} ({target} Solved)
            </h3>
          </div>
        </div>

        <Link
          to="/goals"
          className="inline-flex items-center gap-1 text-xs font-semibold text-purple-600 dark:text-purple-400 hover:text-purple-700 dark:hover:text-purple-300 transition-colors"
        >
          <span>Goal Planner</span>
          <ArrowRight className="w-3.5 h-3.5" />
        </Link>
      </div>

      {/* Progress Bar & Solved Details */}
      <div className="space-y-1.5 my-3">
        <div className="flex justify-between items-center text-xs font-mono">
          <span className="text-slate-600 dark:text-slate-400">
            Progress: <strong className="text-slate-900 dark:text-white font-bold">{currentSolved}</strong> / {target}
          </span>
          <span className="font-bold text-purple-600 dark:text-purple-400">
            {progressPct.toFixed(1)}%
          </span>
        </div>

        <div className="h-2 rounded-full bg-slate-100 dark:bg-white/[0.06] overflow-hidden">
          <div
            className="h-full bg-linear-to-r from-purple-500 to-indigo-500 transition-all duration-500"
            style={{ width: `${Math.min(100, progressPct)}%` }}
          />
        </div>
      </div>

      <div className="flex items-center justify-between text-[11px] text-slate-500 dark:text-slate-400 pt-2 border-t border-slate-100 dark:border-white/[0.06]">
        <div className="flex items-center gap-1">
          <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500" />
          <span>
            Only <strong className="text-slate-800 dark:text-slate-200 font-mono">{remaining}</strong> problem{remaining === 1 ? '' : 's'} remaining
          </span>
        </div>
        <span className="text-[10px] text-slate-400 font-mono">
          ~{(remaining / 1.0).toFixed(0)} days at 1.0/day
        </span>
      </div>
    </div>
  );
}
