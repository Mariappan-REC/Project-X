import React, { useState, useMemo } from 'react';
import { 
  Target, 
  CheckCircle2, 
  Plus, 
  Trash2, 
  Bookmark, 
  Sparkles
} from 'lucide-react';
import { useDashboard } from '../hooks/useDashboard';
import { useMilestones } from '../hooks/useMilestones';
import { useGoalProjection } from '../hooks/useGoalProjection';
import { GoalPlanner } from '../components/GoalPlanner';
import { GoalProjectionCard } from '../components/GoalProjectionCard';
import { MilestoneTimeline } from '../components/MilestoneTimeline';

const STORAGE_KEY = 'projectx-user-goals';

const INITIAL_DEFAULT_GOALS = [
  {
    id: 'default-1',
    title: '1,000 Total Problems Milestone',
    platform: 'ALL',
    metricType: 'solved',
    target: 1000,
    unit: 'problems',
    description: 'Cross 1k consolidated solved problems across all platforms.',
    badge: 'Major Milestone',
  },
  {
    id: 'default-2',
    title: '500 LeetCode Problems',
    platform: 'LEETCODE',
    metricType: 'solved',
    target: 500,
    unit: 'problems',
    description: 'Reach 500 solved questions on LeetCode algorithm track.',
    badge: 'LeetCode Target',
  },
  {
    id: 'default-3',
    title: '4-Star CodeChef (1800 Rating)',
    platform: 'CODECHEF',
    metricType: 'rating',
    target: 1800,
    unit: 'rating',
    description: 'Promote to 4-Star division in CodeChef competitive contests.',
    badge: 'Rating Goal',
  },
];

export function GoalsPage() {
  const { data: dashboardData } = useDashboard();

  // Planner state
  const [platform, setPlatform] = useState('ALL');
  const [dailyPace, setDailyPace] = useState(1.0);
  const [targetDate, setTargetDate] = useState('');

  // Fetch dynamic milestone intelligence for selected platform
  const { 
    data: milestonesData, 
    loading: milestonesLoading, 
    error: milestonesError,
    refresh: refreshMilestones
  } = useMilestones({ platform });

  // Calculate current solved for active platform
  const currentSolved = useMemo(() => {
    if (milestonesData?.currentSolved !== undefined) {
      return milestonesData.currentSolved;
    }
    if (!dashboardData) return 0;
    if (platform === 'LEETCODE') return dashboardData.leetcode?.solved || 0;
    if (platform === 'GEEKSFORGEEKS') return dashboardData.geeksforgeeks?.solved || 0;
    if (platform === 'CODECHEF') return dashboardData.codechef?.solved || 0;
    return dashboardData.totalSolved || 0;
  }, [milestonesData, dashboardData, platform]);

  const nextMilestoneTarget = milestonesData?.nextMilestone?.threshold 
    || milestonesData?.nextMilestone?.targetSolved 
    || (currentSolved > 0 ? currentSolved + 50 : 350);

  // Custom target solved state, defaults to null so nextMilestoneTarget is used naturally
  const [customTargetSolved, setCustomTargetSolved] = useState(null);
  const targetSolved = customTargetSolved ?? nextMilestoneTarget;

  const handlePlatformChange = (newPlatform) => {
    setPlatform(newPlatform);
    setCustomTargetSolved(null); // Reset custom target so new platform's next milestone takes over
  };

  // Fetch projection
  const {
    data: projectionData,
    loading: projectionLoading,
    error: projectionError,
    refresh: refreshProjection,
  } = useGoalProjection({
    platform,
    targetSolved,
    dailyPace,
    targetDate: targetDate || undefined,
  });

  // User Custom Goals from localStorage
  const [customGoals, setCustomGoals] = useState(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      if (saved) {
        const parsed = JSON.parse(saved);
        if (Array.isArray(parsed) && parsed.length > 0) return parsed;
      }
    } catch {
      // ignore JSON parse error
    }
    return INITIAL_DEFAULT_GOALS;
  });

  // Goal creation form state
  const [showAddForm, setShowAddForm] = useState(false);
  const [newGoalTitle, setNewGoalTitle] = useState('');
  const [newGoalTarget, setNewGoalTarget] = useState('');
  const [newGoalPlatform, setNewGoalPlatform] = useState('ALL');
  const [newGoalDescription, setNewGoalDescription] = useState('');

  // Persist custom goals
  const handleSaveGoals = (goalsList) => {
    setCustomGoals(goalsList);
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(goalsList));
    } catch {
      // storage quota or error
    }
  };

  const handleAddGoal = (e) => {
    e.preventDefault();
    if (!newGoalTitle.trim() || !newGoalTarget || Number(newGoalTarget) <= 0) return;

    const newGoal = {
      id: `goal-${Date.now()}`,
      title: newGoalTitle.trim(),
      platform: newGoalPlatform,
      metricType: 'solved',
      target: parseInt(newGoalTarget, 10),
      unit: 'problems',
      description: newGoalDescription.trim() || `Target ${newGoalTarget} problems on ${newGoalPlatform}.`,
      badge: `${newGoalPlatform} Target`,
    };

    const updated = [...customGoals, newGoal];
    handleSaveGoals(updated);

    // Reset form
    setNewGoalTitle('');
    setNewGoalTarget('');
    setNewGoalDescription('');
    setShowAddForm(false);
  };

  const handleDeleteGoal = (goalId) => {
    const updated = customGoals.filter((g) => g.id !== goalId);
    handleSaveGoals(updated);
  };

  const handleResetPlanner = () => {
    setCustomTargetSolved(null);
    setDailyPace(1.0);
    setTargetDate('');
  };

  return (
    <div className="space-y-8">
      {/* 1. Header Banner */}
      <div className="p-6 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-xl bg-purple-500/10 text-purple-600 dark:text-purple-400">
              <Target className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-base font-bold text-slate-900 dark:text-white">
                Intelligent Goal Planning & Milestones
              </h2>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Pacing projections, deadline calculations and dynamic milestone intelligence
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => {
                refreshMilestones();
                refreshProjection();
              }}
              className="px-3 py-1.5 text-xs font-semibold rounded-lg bg-slate-100 dark:bg-white/[0.04] text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/[0.08] transition-colors"
            >
              Recalculate
            </button>
          </div>
        </div>
      </div>

      {/* 2. Interactive Goal Planner */}
      <GoalPlanner
        platform={platform}
        setPlatform={handlePlatformChange}
        targetSolved={targetSolved}
        setTargetSolved={setCustomTargetSolved}
        dailyPace={dailyPace}
        setDailyPace={setDailyPace}
        targetDate={targetDate}
        setTargetDate={setTargetDate}
        currentSolved={currentSolved}
        nextMilestone={nextMilestoneTarget}
        onReset={handleResetPlanner}
      />

      {/* 3. Goal Projection Results (Planned Model vs Historical Model) */}
      <GoalProjectionCard
        projection={projectionData}
        loading={projectionLoading}
        error={projectionError}
      />

      {/* 4. Dynamic Milestone Roadmap */}
      <MilestoneTimeline
        milestonesData={milestonesData}
        loading={milestonesLoading}
        error={milestonesError}
      />

      {/* 5. Custom Goals Storage & Tracker */}
      <div className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Bookmark className="w-4 h-4 text-purple-600 dark:text-purple-400" />
            <h3 className="text-sm font-bold text-slate-900 dark:text-white">
              Personal Goal Vault
            </h3>
            <span className="text-xs text-slate-400 font-mono">
              ({customGoals.length} Tracked)
            </span>
          </div>

          <button
            type="button"
            onClick={() => setShowAddForm(!showAddForm)}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold rounded-lg bg-purple-600 hover:bg-purple-700 text-white shadow-xs transition-colors"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>{showAddForm ? 'Cancel' : 'Create Custom Goal'}</span>
          </button>
        </div>

        {/* Add Goal Form */}
        {showAddForm && (
          <form
            onSubmit={handleAddGoal}
            className="p-5 rounded-2xl bg-white dark:bg-[#0f1219] border border-purple-200 dark:border-purple-500/20 shadow-xs space-y-4"
          >
            <div className="flex items-center gap-2 text-xs font-bold text-slate-900 dark:text-white">
              <Sparkles className="w-4 h-4 text-purple-500" />
              <span>Define New Custom Target</span>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
              <div>
                <label className="block text-[11px] font-semibold text-slate-600 dark:text-slate-400 mb-1">
                  Goal Title
                </label>
                <input
                  type="text"
                  required
                  value={newGoalTitle}
                  onChange={(e) => setNewGoalTitle(e.target.value)}
                  placeholder="e.g. 400 Total Solved"
                  className="w-full px-3 py-2 text-xs rounded-xl bg-slate-50 dark:bg-white/[0.03] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white"
                />
              </div>

              <div>
                <label className="block text-[11px] font-semibold text-slate-600 dark:text-slate-400 mb-1">
                  Platform
                </label>
                <select
                  value={newGoalPlatform}
                  onChange={(e) => setNewGoalPlatform(e.target.value)}
                  className="w-full px-3 py-2 text-xs rounded-xl bg-slate-50 dark:bg-white/[0.03] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white"
                >
                  <option value="ALL">All Platforms</option>
                  <option value="LEETCODE">LeetCode</option>
                  <option value="GEEKSFORGEEKS">GeeksforGeeks</option>
                  <option value="CODECHEF">CodeChef</option>
                </select>
              </div>

              <div>
                <label className="block text-[11px] font-semibold text-slate-600 dark:text-slate-400 mb-1">
                  Target Number
                </label>
                <input
                  type="number"
                  required
                  min="1"
                  value={newGoalTarget}
                  onChange={(e) => setNewGoalTarget(e.target.value)}
                  placeholder="e.g. 400"
                  className="w-full px-3 py-2 text-xs rounded-xl bg-slate-50 dark:bg-white/[0.03] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white"
                />
              </div>
            </div>

            <div>
              <label className="block text-[11px] font-semibold text-slate-600 dark:text-slate-400 mb-1">
                Description (Optional)
              </label>
              <input
                type="text"
                value={newGoalDescription}
                onChange={(e) => setNewGoalDescription(e.target.value)}
                placeholder="Brief rationale or milestone context..."
                className="w-full px-3 py-2 text-xs rounded-xl bg-slate-50 dark:bg-white/[0.03] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white"
              />
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowAddForm(false)}
                className="px-3 py-1.5 text-xs text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-4 py-1.5 text-xs font-semibold rounded-lg bg-purple-600 hover:bg-purple-700 text-white transition-colors"
              >
                Save Goal to Vault
              </button>
            </div>
          </form>
        )}

        {/* Goals Grid */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {customGoals.map((m) => {
            // Determine current metric value
            let val = dashboardData?.totalSolved || 0;
            if (m.metricType === 'rating' && m.platform === 'CODECHEF') {
              val = dashboardData?.codechef?.rating || 0;
            } else if (m.platform === 'LEETCODE') {
              val = dashboardData?.leetcode?.solved || 0;
            } else if (m.platform === 'GEEKSFORGEEKS') {
              val = dashboardData?.geeksforgeeks?.solved || 0;
            } else if (m.platform === 'CODECHEF') {
              val = dashboardData?.codechef?.solved || 0;
            }

            const pct = Math.min(100, (val / m.target) * 100).toFixed(1);
            const remaining = Math.max(0, m.target - val);
            const isFinished = remaining === 0;

            return (
              <div
                key={m.id}
                className="p-5 rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col justify-between group hover:border-slate-300 dark:hover:border-white/[0.15] transition-all"
              >
                <div>
                  <div className="flex items-center justify-between mb-3">
                    <span className="text-[11px] px-2 py-0.5 rounded-full bg-purple-500/10 text-purple-700 dark:text-purple-400 border border-purple-500/20 font-medium">
                      {m.badge}
                    </span>
                    <div className="flex items-center gap-1.5">
                      <span className="text-xs font-mono font-bold text-purple-600 dark:text-purple-400">
                        {pct}%
                      </span>
                      {customGoals.length > 1 && (
                        <button
                          type="button"
                          onClick={() => handleDeleteGoal(m.id)}
                          className="opacity-0 group-hover:opacity-100 p-1 rounded-md text-slate-400 hover:text-rose-500 hover:bg-rose-500/10 transition-all"
                          title="Remove custom goal"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      )}
                    </div>
                  </div>

                  <h4 className="text-sm font-semibold text-slate-900 dark:text-white mb-1">
                    {m.title}
                  </h4>
                  <p className="text-xs text-slate-500 dark:text-slate-400 mb-4 leading-relaxed line-clamp-2">
                    {m.description}
                  </p>

                  {/* Progress bar */}
                  <div className="h-2 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden mb-2">
                    <div
                      className={`h-full transition-all duration-500 ${
                        isFinished ? 'bg-emerald-500' : 'bg-purple-600'
                      }`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>

                  <div className="flex items-center justify-between text-[11px] text-slate-500 font-mono">
                    <span>{val} {m.unit}</span>
                    <span>Target: {m.target}</span>
                  </div>
                </div>

                <div className="mt-4 pt-3 border-t border-slate-100 dark:border-white/[0.06] text-[11px] text-slate-500">
                  {isFinished ? (
                    <span className="text-emerald-600 dark:text-emerald-400 font-medium flex items-center gap-1">
                      <CheckCircle2 className="w-3.5 h-3.5" />
                      Goal Accomplished!
                    </span>
                  ) : (
                    <span>
                      <strong className="text-slate-700 dark:text-slate-300 font-mono">{remaining}</strong> {m.unit} needed to reach target
                    </span>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
