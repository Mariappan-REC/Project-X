import React, { useState } from 'react';
import { useLeetCode } from '../hooks/useLeetCode';
import { useDashboard } from '../hooks/useDashboard';
import { ProvenanceBadge } from '../components/ProvenanceBadge';
import { SubmissionHeatmap } from '../components/SubmissionHeatmap';
import { HistoricalContestTable } from '../components/HistoricalContestTable';
import { LeetCodeImportModal } from '../components/LeetCodeImportModal';
import { 
  Code2, 
  ExternalLink, 
  User, 
  RefreshCw, 
  Upload, 
  Trophy, 
  Target, 
  Flame, 
  Award,
  AlertCircle, 
  CheckCircle2, 
  Clock,
  Layers,
  Sparkles,
  Info,
  CheckCircle,
  BarChart3
} from 'lucide-react';

export function LeetCodePage() {
  const { 
    stats: lcStats, 
    loading: lcLoading, 
    syncing, 
    error: lcError, 
    actionSuccess,
    importData, 
    refresh: refreshLeetCode 
  } = useLeetCode();
  
  const { data: dashboardData, refresh: refreshDashboard } = useDashboard();
  const [isImportModalOpen, setIsImportModalOpen] = useState(false);
  const [showTooltip, setShowTooltip] = useState(false);

  // Fallback to dashboard data if standalone hook is still initializing
  const lc = lcStats || dashboardData?.leetcode;
  const loading = lcLoading && !lc;

  const easy = lc?.easySolved || 0;
  const medium = lc?.mediumSolved || 0;
  const hard = lc?.hardSolved || 0;
  const total = lc?.solved || 0;

  // Difficulty Distribution of Solved Problems
  const easyPct = total > 0 ? ((easy / total) * 100).toFixed(1) : 0;
  const medPct = total > 0 ? ((medium / total) * 100).toFixed(1) : 0;
  const hardPct = total > 0 ? ((hard / total) * 100).toFixed(1) : 0;

  // Platform Completion of Total Available Problems
  const easyAvail = lc?.easyAvailableQuestions || 0;
  const medAvail = lc?.mediumAvailableQuestions || 0;
  const hardAvail = lc?.hardAvailableQuestions || 0;
  const totalAvail = lc?.totalAvailableQuestions || 0;

  const easyCompPct = easyAvail > 0 ? ((easy / easyAvail) * 100).toFixed(1) : null;
  const medCompPct = medAvail > 0 ? ((medium / medAvail) * 100).toFixed(1) : null;
  const hardCompPct = hardAvail > 0 ? ((hard / hardAvail) * 100).toFixed(1) : null;
  const totalCompPct = totalAvail > 0 ? ((total / totalAvail) * 100).toFixed(1) : null;

  const handleSync = async () => {
    await refreshLeetCode();
    refreshDashboard();
  };

  const handleImportSuccess = async (payload) => {
    const success = await importData(payload);
    if (success) {
      refreshDashboard();
    }
    return success;
  };

  return (
    <div className="space-y-6">
      {/* Action Notification Banner */}
      {actionSuccess && (
        <div className="p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-700 dark:text-emerald-400 text-xs flex items-center justify-between gap-3 animate-fade-in">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 shrink-0" />
            <span>{actionSuccess}</span>
          </div>
        </div>
      )}

      {/* Backend Offline / Sync Warning Banner */}
      {(lc?.errorMessage || lcError || lc?.isOffline) && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-800 dark:text-rose-300 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-rose-600 dark:text-rose-400" />
            <div className="space-y-0.5">
              <span className="font-semibold">{lcError ? 'Backend Offline' : 'Offline / Stale Data Notice'}:</span>
              <p className="leading-relaxed">
                {lcError ? 'Unable to reach backend on port 8080. ' : ''}
                {lc?.errorMessage || 'Displaying cached personal statistics. Live sync will resume once backend is reachable.'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={handleSync}
            disabled={syncing}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-rose-600 hover:bg-rose-500 text-white text-xs font-medium transition-colors shrink-0 self-start sm:self-auto cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${syncing ? 'animate-spin' : ''}`} />
            <span>Retry Connection</span>
          </button>
        </div>
      )}

      {/* Header Profile Banner */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3.5">
          {lc?.avatarUrl ? (
            <img
              src={lc.avatarUrl}
              alt={lc.username}
              className="w-12 h-12 rounded-xl object-cover border border-orange-500/25 shadow-xs"
              onError={(e) => {
                e.currentTarget.style.display = 'none';
              }}
            />
          ) : (
            <div className="w-12 h-12 rounded-xl bg-orange-500/10 border border-orange-500/25 flex items-center justify-center text-orange-600 dark:text-orange-400 shrink-0">
              <Code2 className="w-6 h-6" />
            </div>
          )}

          <div>
            <div className="flex items-center gap-2.5 flex-wrap">
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                LeetCode Profile
              </h2>
              <ProvenanceBadge provenance={lc?.provenance} />
              <span className="text-xs px-2 py-0.5 rounded-full bg-orange-500/10 text-orange-700 dark:text-orange-400 border border-orange-500/20 font-mono">
                #{lc?.ranking ? lc.ranking.toLocaleString() : 'N/A'}
              </span>
            </div>

            <div className="flex items-center gap-3 text-xs text-slate-500 dark:text-slate-400 mt-1 flex-wrap">
              <span className="flex items-center gap-1">
                <User className="w-3.5 h-3.5" />
                <span>Handle: <strong className="text-slate-700 dark:text-slate-300">{lc?.username || 'user_projectx'}</strong></span>
              </span>

              {lc?.lastRetrieved && (
                <span className="flex items-center gap-1 text-[11px] text-slate-400">
                  <Clock className="w-3 h-3" />
                  <span>Synced: {new Date(lc.lastRetrieved).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span>
                </span>
              )}
            </div>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center gap-2 shrink-0 self-start sm:self-center flex-wrap">
          <button
            type="button"
            onClick={handleSync}
            disabled={syncing}
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-xs font-medium transition-colors"
            title="Attempt live sync with LeetCode"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${syncing ? 'animate-spin text-orange-500' : ''}`} />
            <span>{syncing ? 'Syncing...' : 'Sync Now'}</span>
          </button>

          <button
            type="button"
            onClick={() => setIsImportModalOpen(true)}
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg bg-purple-600/10 hover:bg-purple-600/20 border border-purple-500/25 text-purple-700 dark:text-purple-300 text-xs font-medium transition-colors"
            title="Import personal statistics from JSON"
          >
            <Upload className="w-3.5 h-3.5" />
            <span>Import JSON</span>
          </button>

          <a
            href={lc?.profileUrl || `https://leetcode.com/${lc?.username || ''}`}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-orange-600 hover:bg-orange-500 text-white text-xs font-semibold transition-colors shadow-xs"
          >
            <span>Open LeetCode</span>
            <ExternalLink className="w-3.5 h-3.5" />
          </a>
        </div>
      </div>

      {/* Primary Metrics Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Total Solved */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-2">
            <span className="text-xs uppercase tracking-wider font-semibold">Total Solved</span>
            <Code2 className="w-4 h-4 text-orange-500" />
          </div>
          <span className="text-3xl font-extrabold text-slate-900 dark:text-white font-mono block">
            {loading ? '...' : (total || 0)}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            {totalCompPct ? `${totalCompPct}% of ${totalAvail} questions on LeetCode` : 'Unique algorithm & data structure problems'}
          </span>
        </div>

        {/* Global Ranking */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-2">
            <span className="text-xs uppercase tracking-wider font-semibold">Global Ranking</span>
            <Target className="w-4 h-4 text-orange-500" />
          </div>
          <span className="text-3xl font-extrabold text-orange-600 dark:text-orange-400 font-mono block">
            #{loading ? '...' : (lc?.ranking ? lc.ranking.toLocaleString() : 'N/A')}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">Worldwide problem-solving standing</span>
        </div>

        {/* Contest Rating */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-2">
            <span className="text-xs uppercase tracking-wider font-semibold">Contest Rating</span>
            <Trophy className="w-4 h-4 text-amber-500" />
          </div>
          <div className="flex items-baseline gap-2">
            <span className="text-3xl font-extrabold text-amber-600 dark:text-amber-400 font-mono block">
              {lc?.contestRating ? lc.contestRating.toFixed(1) : 'Unrated'}
            </span>
          </div>
          <span className="text-[11px] text-slate-500 mt-1 block">
            {lc?.contestGlobalRanking 
              ? `Rank #${lc.contestGlobalRanking.toLocaleString()} (${lc.contestParticipationCount || 0} contests)` 
              : `${lc?.contestParticipationCount ? `${lc.contestParticipationCount} contests attended` : 'No contest rating available'}`}
          </span>
        </div>

        {/* Correct Acceptance Rate with Explanatory Tooltip */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs relative">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-2">
            <div className="flex items-center gap-1.5">
              <span className="text-xs uppercase tracking-wider font-semibold">Acceptance Rate</span>
              <button
                type="button"
                onMouseEnter={() => setShowTooltip(true)}
                onMouseLeave={() => setShowTooltip(false)}
                onClick={() => setShowTooltip(!showTooltip)}
                className="text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 transition-colors"
                aria-label="Acceptance rate explanation"
              >
                <Info className="w-3.5 h-3.5" />
              </button>
            </div>
            <Flame className="w-4 h-4 text-rose-500" />
          </div>
          <span className="text-3xl font-extrabold text-purple-600 dark:text-purple-400 font-mono block">
            {lc?.acceptanceRate != null ? `${lc.acceptanceRate.toFixed(2)}%` : 'N/A'}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            {lc?.acceptedSubmissions && lc?.totalSubmissions 
              ? `${lc.acceptedSubmissions} accepted / ${lc.totalSubmissions} submissions` 
              : (lc?.totalSubmissions ? `${lc.totalSubmissions} submissions submitted` : 'Submission consistency')}
          </span>

          {/* Explanatory Tooltip Popover */}
          {showTooltip && (
            <div className="absolute right-3 top-12 z-40 w-72 p-3 rounded-xl bg-slate-900 dark:bg-slate-800 text-white text-[11px] leading-relaxed shadow-xl border border-slate-700/80 animate-fade-in">
              <p className="font-semibold text-purple-400 mb-1">How Acceptance Rate is Calculated</p>
              <p>
                Calculated as <strong>accepted submissions</strong> divided by <strong>total submissions</strong> ({lc?.acceptedSubmissions || '—'} / {lc?.totalSubmissions || '—'} = {lc?.acceptanceRate != null ? `${lc.acceptanceRate.toFixed(2)}%` : 'N/A'}).
              </p>
              <p className="mt-1.5 text-slate-400 text-[10px]">
                Unique solved problems ({total}) is distinct from accepted submissions, as multiple accepted attempts on the same problem do not increase unique solved count.
              </p>
            </div>
          )}
        </div>
      </div>

      {/* Submission Activity Heatmap (Issue 2 & 3) */}
      <SubmissionHeatmap
        calendar={lc?.submissionCalendar}
        activeYears={lc?.activeYears}
        totalActiveDays={lc?.totalActiveDays}
        streak={lc?.streak}
        maxStreak={lc?.maxStreak}
        username={lc?.username}
        loading={loading}
      />

      {/* Badges Showcase (Issue 4) */}
      {lc?.badges?.length > 0 && (
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <Award className="w-4 h-4 text-amber-500" />
              <span>Badges & Achievements</span>
            </h3>
            <span className="text-xs px-2 py-0.5 rounded-full bg-amber-500/10 text-amber-700 dark:text-amber-400 font-mono font-medium border border-amber-500/20">
              {lc.badges.length} {lc.badges.length === 1 ? 'Badge' : 'Badges'}
            </span>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3">
            {lc.badges.map((badge, idx) => (
              <div
                key={badge.id || idx}
                className="p-3 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] flex items-center gap-3 hover:border-amber-500/30 transition-all"
              >
                {badge.icon ? (
                  <img
                    src={badge.icon}
                    alt={badge.displayName}
                    className="w-10 h-10 object-contain shrink-0"
                    onError={(e) => { e.currentTarget.style.display = 'none'; }}
                  />
                ) : (
                  <div className="w-10 h-10 rounded-lg bg-amber-500/10 text-amber-600 dark:text-amber-400 flex items-center justify-center shrink-0">
                    <Award className="w-5 h-5" />
                  </div>
                )}
                <div className="min-w-0">
                  <h4 className="text-xs font-semibold text-slate-900 dark:text-white truncate">
                    {badge.displayName}
                  </h4>
                  <span className="text-[10px] text-slate-500 block truncate">
                    {badge.name || 'Annual Badge'}
                  </span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Problem Difficulty Breakdown & Platform Completion Deep Dive */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Left: Difficulty Distribution of User Solved Problems */}
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <BarChart3 className="w-4 h-4 text-purple-500" />
              <span>Solved Difficulty Distribution</span>
            </h3>
            <span className="text-xs text-slate-500 font-mono">{total} Solved</span>
          </div>
          <p className="text-xs text-slate-500">
            Proportion of your solved problems across complexity levels
          </p>

          <div className="space-y-4 pt-1">
            <div>
              <div className="flex justify-between text-xs mb-1.5 font-medium">
                <span className="text-emerald-600 dark:text-emerald-400">Easy ({easy} problems)</span>
                <span className="text-slate-500 font-mono">{easyPct}%</span>
              </div>
              <div className="h-2 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                <div className="h-full bg-emerald-500 transition-all duration-500" style={{ width: `${easyPct}%` }} />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-xs mb-1.5 font-medium">
                <span className="text-amber-600 dark:text-amber-400">Medium ({medium} problems)</span>
                <span className="text-slate-500 font-mono">{medPct}%</span>
              </div>
              <div className="h-2 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                <div className="h-full bg-amber-500 transition-all duration-500" style={{ width: `${medPct}%` }} />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-xs mb-1.5 font-medium">
                <span className="text-rose-600 dark:text-rose-400">Hard ({hard} problems)</span>
                <span className="text-slate-500 font-mono">{hardPct}%</span>
              </div>
              <div className="h-2 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                <div className="h-full bg-rose-500 transition-all duration-500" style={{ width: `${hardPct}%` }} />
              </div>
            </div>
          </div>
        </div>

        {/* Right: Platform Completion Percentage */}
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <CheckCircle className="w-4 h-4 text-emerald-500" />
              <span>Platform Completion Rate</span>
            </h3>
            <span className="text-xs text-slate-500 font-mono">
              {totalAvail > 0 ? `${totalCompPct}% Completed` : 'N/A'}
            </span>
          </div>
          <p className="text-xs text-slate-500">
            Progress against the full catalog of available LeetCode problems
          </p>

          <div className="space-y-4 pt-1">
            <div>
              <div className="flex justify-between text-xs mb-1.5 font-medium">
                <span className="text-emerald-600 dark:text-emerald-400">
                  Easy: {easy} / {easyAvail || '—'}
                </span>
                <span className="text-slate-500 font-mono">{easyCompPct ? `${easyCompPct}%` : 'N/A'}</span>
              </div>
              <div className="h-2 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                <div className="h-full bg-emerald-500 transition-all duration-500" style={{ width: `${easyCompPct || 0}%` }} />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-xs mb-1.5 font-medium">
                <span className="text-amber-600 dark:text-amber-400">
                  Medium: {medium} / {medAvail || '—'}
                </span>
                <span className="text-slate-500 font-mono">{medCompPct ? `${medCompPct}%` : 'N/A'}</span>
              </div>
              <div className="h-2 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                <div className="h-full bg-amber-500 transition-all duration-500" style={{ width: `${medCompPct || 0}%` }} />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-xs mb-1.5 font-medium">
                <span className="text-rose-600 dark:text-rose-400">
                  Hard: {hard} / {hardAvail || '—'}
                </span>
                <span className="text-slate-500 font-mono">{hardCompPct ? `${hardCompPct}%` : 'N/A'}</span>
              </div>
              <div className="h-2 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                <div className="h-full bg-rose-500 transition-all duration-500" style={{ width: `${hardCompPct || 0}%` }} />
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Language Breakdown & Topic Distribution */}
      {(lc?.languages?.length > 0 || lc?.topicStats?.length > 0) && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          {/* Languages */}
          {lc?.languages?.length > 0 && (
            <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
              <h3 className="text-sm font-semibold text-slate-900 dark:text-white mb-3 flex items-center gap-2">
                <Code2 className="w-4 h-4 text-purple-500" />
                <span>Languages Used</span>
              </h3>
              <div className="space-y-2.5">
                {lc.languages.map((lang, idx) => (
                  <div key={idx} className="flex items-center justify-between text-xs p-2.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-100 dark:border-white/[0.04]">
                    <span className="font-medium text-slate-800 dark:text-slate-200">{lang.languageName}</span>
                    <span className="font-mono text-purple-600 dark:text-purple-400 font-semibold">{lang.solvedCount} problems</span>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Topic Distribution */}
          {lc?.topicStats?.length > 0 && (
            <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
              <h3 className="text-sm font-semibold text-slate-900 dark:text-white mb-3 flex items-center gap-2">
                <Layers className="w-4 h-4 text-orange-500" />
                <span>Topic Proficiency</span>
              </h3>
              <div className="flex flex-wrap gap-2 max-h-[220px] overflow-y-auto pr-1">
                {lc.topicStats.map((topic, idx) => (
                  <span
                    key={idx}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.06] text-xs font-medium text-slate-700 dark:text-slate-300"
                  >
                    <span>{topic.topicName}</span>
                    <span className="px-1.5 py-0.5 rounded-md bg-orange-500/10 text-orange-600 dark:text-orange-400 font-mono text-[11px] font-semibold">
                      {topic.solvedCount}
                    </span>
                  </span>
                ))}
              </div>
            </div>
          )}
        </div>
      )}

      {/* Recent Submissions */}
      {lc?.recentSubmissions?.length > 0 && (
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-white mb-4">
            Recent Accepted Submissions
          </h3>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-100 dark:border-white/[0.06] text-slate-400 uppercase tracking-wider font-semibold">
                  <th className="pb-3">Problem Title</th>
                  <th className="pb-3">Status</th>
                  <th className="pb-3">Language</th>
                  <th className="pb-3 text-right">Time</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-white/[0.04]">
                {lc.recentSubmissions.map((sub, idx) => (
                  <tr key={idx} className="hover:bg-slate-50/50 dark:hover:bg-white/[0.02]">
                    <td className="py-2.5 font-medium text-slate-900 dark:text-white">
                      <a
                        href={`https://leetcode.com/problems/${sub.titleSlug}/`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="hover:text-orange-500 transition-colors inline-flex items-center gap-1.5"
                      >
                        <span>{sub.title}</span>
                        <ExternalLink className="w-3 h-3 text-slate-400" />
                      </a>
                    </td>
                    <td className="py-2.5">
                      <span className={`px-2 py-0.5 rounded-full text-[11px] font-medium ${
                        sub.statusDisplay === 'Accepted'
                          ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20'
                          : 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20'
                      }`}>
                        {sub.statusDisplay}
                      </span>
                    </td>
                    <td className="py-2.5 text-slate-500 font-mono">
                      {sub.lang || 'Java'}
                    </td>
                    <td className="py-2.5 text-right text-slate-400">
                      {sub.timestamp}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Historical Detailed Contest Records */}
      <HistoricalContestTable platform="LEETCODE" title="LeetCode Detailed Contest History" />

      {/* Provenance & Architecture Info Box */}
      <div className="p-4 rounded-xl bg-slate-100 dark:bg-slate-900/40 border border-slate-200 dark:border-white/[0.06] text-xs text-slate-600 dark:text-slate-400 flex items-start gap-3">
        <Sparkles className="w-4 h-4 text-purple-500 mt-0.5 shrink-0" />
        <div className="space-y-1">
          <p className="font-semibold text-slate-800 dark:text-slate-200">
            Phase 5.1 LeetCode Integration & Activity Architecture
          </p>
          <p className="leading-relaxed">
            Project X retrieves community-accessible public profile GraphQL metrics and accepts structured personal JSON imports. Acceptance rate accurately computes accepted submissions divided by total submissions. Submission heatmaps and streaks are rendered directly from daily submission activity.
          </p>
        </div>
      </div>

      {/* Import Modal */}
      <LeetCodeImportModal
        isOpen={isImportModalOpen}
        onClose={() => setIsImportModalOpen(false)}
        onImport={handleImportSuccess}
        currentStats={lc}
      />
    </div>
  );
}
