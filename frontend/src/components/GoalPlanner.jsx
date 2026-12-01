import React from 'react';
import { Target, Zap, Calendar as CalendarIcon, RotateCcw, Compass } from 'lucide-react';

const PLATFORMS = [
  { id: 'ALL', label: 'All Platforms' },
  { id: 'LEETCODE', label: 'LeetCode' },
  { id: 'GEEKSFORGEEKS', label: 'GeeksforGeeks' },
  { id: 'CODECHEF', label: 'CodeChef' },
];

export function GoalPlanner({
  platform,
  setPlatform,
  targetSolved,
  setTargetSolved,
  dailyPace,
  setDailyPace,
  targetDate,
  setTargetDate,
  currentSolved = 0,
  nextMilestone = 350,
  onReset,
}) {
  const handlePresetTarget = (increment) => {
    const base = targetSolved > currentSolved ? targetSolved : currentSolved;
    setTargetSolved(base + increment);
  };

  const handleNextMilestonePreset = () => {
    if (nextMilestone > currentSolved) {
      setTargetSolved(nextMilestone);
    } else {
      setTargetSolved(currentSolved + 50);
    }
  };

  const handleDatePreset = (days) => {
    const d = new Date();
    d.setDate(d.getDate() + days);
    setTargetDate(d.toISOString().split('T')[0]);
  };

  const handleEndOfYearPreset = () => {
    const currentYear = new Date().getFullYear();
    setTargetDate(`${currentYear}-12-31`);
  };

  const remaining = Math.max(0, (targetSolved || 0) - currentSolved);

  return (
    <div className="p-6 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
      <div className="flex flex-wrap items-center justify-between gap-4 mb-6 pb-4 border-b border-slate-100 dark:border-white/[0.06]">
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <Compass className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-base font-bold text-slate-900 dark:text-white">
              Intelligent Goal Planner
            </h2>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Configure target problem counts, planned daily pace, or target deadlines
            </p>
          </div>
        </div>

        {/* Platform Selector Tabs */}
        <div className="flex flex-wrap items-center gap-1.5 p-1 rounded-xl bg-slate-100 dark:bg-white/[0.04] border border-slate-200/60 dark:border-white/[0.06]">
          {PLATFORMS.map((p) => {
            const active = platform === p.id;
            return (
              <button
                key={p.id}
                type="button"
                onClick={() => setPlatform(p.id)}
                className={`px-3 py-1.5 text-xs font-medium rounded-lg transition-all duration-150 ${
                  active
                    ? 'bg-white dark:bg-[#1a1f2e] text-purple-600 dark:text-purple-400 shadow-xs font-semibold'
                    : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
                }`}
              >
                {p.label}
              </button>
            );
          })}
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        {/* 1. Target Solved Input & Presets */}
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <label htmlFor="goal-target-solved" className="text-xs font-semibold text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
              <Target className="w-3.5 h-3.5 text-purple-600 dark:text-purple-400" />
              Target Problems Solved
            </label>
            <span className="text-[11px] font-mono text-slate-400">
              Current: <strong className="text-slate-700 dark:text-slate-200">{currentSolved}</strong>
            </span>
          </div>

          <div className="relative">
            <input
              id="goal-target-solved"
              type="number"
              min="1"
              max="10000"
              value={targetSolved}
              onChange={(e) => setTargetSolved(Math.max(0, parseInt(e.target.value, 10) || 0))}
              className="w-full px-3.5 py-2.5 rounded-xl text-sm font-mono font-semibold bg-slate-50 dark:bg-white/[0.03] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-purple-500/20 focus:border-purple-500"
              placeholder="e.g. 350"
            />
            <div className="absolute right-3 top-1/2 -translate-y-1/2 text-xs font-mono text-slate-400">
              {remaining > 0 ? `+${remaining} left` : 'Achieved'}
            </div>
          </div>

          {/* Quick Target Presets */}
          <div className="flex flex-wrap items-center gap-1.5 pt-1">
            <button
              type="button"
              onClick={handleNextMilestonePreset}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-purple-500/10 text-purple-700 dark:text-purple-300 hover:bg-purple-500/20 border border-purple-500/20 transition-colors"
            >
              Next Milestone ({nextMilestone})
            </button>
            <button
              type="button"
              onClick={() => handlePresetTarget(10)}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              +10
            </button>
            <button
              type="button"
              onClick={() => handlePresetTarget(25)}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              +25
            </button>
            <button
              type="button"
              onClick={() => handlePresetTarget(50)}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              +50
            </button>
            <button
              type="button"
              onClick={() => handlePresetTarget(100)}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              +100
            </button>
          </div>
        </div>

        {/* 2. Planned Daily Pace Slider & Input */}
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <label htmlFor="goal-daily-pace-input" className="text-xs font-semibold text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
              <Zap className="w-3.5 h-3.5 text-amber-500" />
              Planned Daily Pace
            </label>
            <span className="text-xs font-mono font-bold text-amber-600 dark:text-amber-400">
              {dailyPace.toFixed(1)} / day
            </span>
          </div>

          <div className="flex items-center gap-3">
            <input
              id="goal-daily-pace-slider"
              type="range"
              min="0.5"
              max="10.0"
              step="0.5"
              value={dailyPace}
              onChange={(e) => setDailyPace(parseFloat(e.target.value))}
              aria-label="Planned daily pace slider"
              className="flex-1 accent-amber-500 cursor-pointer"
            />
            <input
              id="goal-daily-pace-input"
              type="number"
              min="0.1"
              max="20.0"
              step="0.5"
              value={dailyPace}
              onChange={(e) => setDailyPace(Math.max(0.1, parseFloat(e.target.value) || 0.1))}
              className="w-18 px-2 py-1 text-center text-xs font-mono font-semibold rounded-lg bg-slate-50 dark:bg-white/[0.03] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white"
            />
          </div>

          <div className="flex items-center justify-between text-[11px] text-slate-500 dark:text-slate-400 pt-1">
            <span>Steady (1.0/d)</span>
            <span>Balanced (2.0/d)</span>
            <span>Sprint (4.0/d)</span>
          </div>
        </div>

        {/* 3. Optional Target Deadline Date */}
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <label htmlFor="goal-target-date" className="text-xs font-semibold text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
              <CalendarIcon className="w-3.5 h-3.5 text-sky-500" />
              Optional Target Deadline
            </label>
            {targetDate && (
              <button
                type="button"
                onClick={() => setTargetDate('')}
                className="text-[10px] text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 transition-colors"
              >
                Clear
              </button>
            )}
          </div>

          <input
            id="goal-target-date"
            type="date"
            value={targetDate}
            onChange={(e) => setTargetDate(e.target.value)}
            className="w-full px-3.5 py-2.5 rounded-xl text-xs font-mono bg-slate-50 dark:bg-white/[0.03] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-sky-500/20 focus:border-sky-500"
          />

          {/* Quick Date Presets */}
          <div className="flex flex-wrap items-center gap-1.5 pt-1">
            <button
              type="button"
              onClick={() => handleDatePreset(30)}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              +30 Days
            </button>
            <button
              type="button"
              onClick={() => handleDatePreset(60)}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              +60 Days
            </button>
            <button
              type="button"
              onClick={() => handleDatePreset(90)}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              +90 Days
            </button>
            <button
              type="button"
              onClick={handleEndOfYearPreset}
              className="px-2 py-1 text-[11px] font-medium rounded-md bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              End of Year
            </button>
          </div>
        </div>
      </div>

      {onReset && (
        <div className="mt-5 pt-4 border-t border-slate-100 dark:border-white/[0.06] flex justify-end">
          <button
            type="button"
            onClick={onReset}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs text-slate-500 hover:text-slate-700 dark:hover:text-slate-300 font-medium transition-colors"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            Reset to Default Target (350)
          </button>
        </div>
      )}
    </div>
  );
}
