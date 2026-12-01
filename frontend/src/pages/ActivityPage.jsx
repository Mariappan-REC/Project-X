import React, { useState } from 'react';
import { 
  Activity as ActivityIcon, 
  Clock, 
  Calendar, 
  CheckCircle, 
  ExternalLink, 
  Code2, 
  Terminal, 
  Trophy, 
  Layers 
} from 'lucide-react';
import { useDashboard } from '../hooks/useDashboard';
import { SubmissionHeatmap } from '../components/SubmissionHeatmap';
import { HistoricalActivitySection } from '../components/HistoricalActivitySection';

function formatDays(count) {
  if (count === null || count === undefined) return 'N/A';
  const n = Number(count) || 0;
  return `${n} ${n === 1 ? 'day' : 'days'}`;
}

export function ActivityPage() {
  const { data, loading, lastFetched, connectionStatus } = useDashboard();
  const [activePlatform, setActivePlatform] = useState('all'); // 'all', 'leetcode', 'gfg', 'codechef'

  const lc = data?.leetcode;
  const gfg = data?.geeksforgeeks;
  const cc = data?.codechef;

  const lcStreak = lc?.streak ?? 0;
  const lcMaxStreak = lc?.maxStreak ?? 0;
  const lcActiveDays = lc?.totalActiveDays ?? 0;

  const gfgStreak = gfg?.streak ?? gfg?.currentStreak ?? 0;
  const gfgMaxStreak = gfg?.maxStreak ?? 0;
  const gfgActiveDays = gfg?.totalActiveDays ?? 0;

  const ccStreak = cc?.streak ?? cc?.currentStreak ?? 0;
  const ccMaxStreak = cc?.maxStreak ?? 0;
  const ccActiveDays = cc?.totalActiveDays ?? 0;

  // Recent submissions with platform attribution
  const lcSubmissions = (lc?.recentSubmissions || []).map((s) => ({
    ...s,
    platform: 'leetcode',
    platformName: 'LeetCode',
    link: s.titleSlug ? `https://leetcode.com/problems/${s.titleSlug}/` : null,
  }));

  const gfgSubmissions = (gfg?.recentSubmissions || []).map((s) => ({
    ...s,
    platform: 'gfg',
    platformName: 'GeeksforGeeks',
    link: s.titleSlug ? `https://practice.geeksforgeeks.org/problems/${s.titleSlug}/` : null,
  }));

  let displayedSubmissions = [];
  if (activePlatform === 'all') {
    displayedSubmissions = [...lcSubmissions, ...gfgSubmissions];
  } else if (activePlatform === 'leetcode') {
    displayedSubmissions = lcSubmissions;
  } else if (activePlatform === 'gfg') {
    displayedSubmissions = gfgSubmissions;
  } else {
    displayedSubmissions = [];
  }

  return (
    <div className="space-y-6">
      {/* Header Banner & Platform Filter Bar */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <ActivityIcon className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-base font-bold text-slate-900 dark:text-white">Activity Log & Contribution Heatmap</h2>
            <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
              Comprehensive audit trail of daily problem solving intensity, streaks and recent submissions across all platforms
            </p>
          </div>
        </div>

        {/* Platform Filter Tabs */}
        <div className="flex items-center gap-1.5 p-1 rounded-xl bg-slate-100 dark:bg-white/[0.04] border border-slate-200/80 dark:border-white/[0.06] self-start md:self-center flex-wrap">
          <button
            type="button"
            onClick={() => setActivePlatform('all')}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-all ${
              activePlatform === 'all'
                ? 'bg-purple-600 text-white shadow-xs'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            <Layers className="w-3.5 h-3.5" />
            <span>All Platforms</span>
          </button>

          <button
            type="button"
            onClick={() => setActivePlatform('leetcode')}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-all ${
              activePlatform === 'leetcode'
                ? 'bg-orange-600 text-white shadow-xs'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            <Code2 className="w-3.5 h-3.5" />
            <span>LeetCode</span>
          </button>

          <button
            type="button"
            onClick={() => setActivePlatform('gfg')}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-all ${
              activePlatform === 'gfg'
                ? 'bg-emerald-600 text-white shadow-xs'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            <Terminal className="w-3.5 h-3.5" />
            <span>GeeksforGeeks</span>
          </button>

          <button
            type="button"
            onClick={() => setActivePlatform('codechef')}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-all ${
              activePlatform === 'codechef'
                ? 'bg-amber-700 text-white shadow-xs'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            <Trophy className="w-3.5 h-3.5" />
            <span>CodeChef</span>
          </button>
        </div>
      </div>

      {/* Summary KPI Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {/* LeetCode Activity */}
        {(activePlatform === 'all' || activePlatform === 'leetcode') && (
          <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
            <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-2">
              <span className="text-xs uppercase tracking-wider font-semibold">LeetCode Active Days</span>
              <Calendar className="w-4 h-4 text-orange-500" />
            </div>
            <span className="text-2xl font-extrabold text-orange-600 dark:text-orange-400 font-mono block">
              {loading ? '...' : formatDays(lcActiveDays)}
            </span>
            <span className="text-[11px] text-slate-500 mt-1 block">
              Streak: {formatDays(lcStreak)} &bull; Max: {formatDays(lcMaxStreak)}
            </span>
          </div>
        )}

        {/* GFG Activity */}
        {(activePlatform === 'all' || activePlatform === 'gfg') && (
          <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
            <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-2">
              <span className="text-xs uppercase tracking-wider font-semibold">GFG Active Days</span>
              <Calendar className="w-4 h-4 text-emerald-500" />
            </div>
            <span className="text-2xl font-extrabold text-emerald-600 dark:text-emerald-400 font-mono block">
              {loading ? '...' : formatDays(gfgActiveDays)}
            </span>
            <span className="text-[11px] text-slate-500 mt-1 block">
              Streak: {formatDays(gfgStreak)} &bull; Max: {formatDays(gfgMaxStreak)}
            </span>
          </div>
        )}

        {/* CodeChef Activity */}
        {(activePlatform === 'all' || activePlatform === 'codechef') && (
          <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
            <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-2">
              <span className="text-xs uppercase tracking-wider font-semibold">CodeChef Active Days</span>
              <Calendar className="w-4 h-4 text-amber-600 dark:text-amber-400" />
            </div>
            <span className="text-2xl font-extrabold text-amber-700 dark:text-amber-500 font-mono block">
              {loading ? '...' : formatDays(ccActiveDays)}
            </span>
            <span className="text-[11px] text-slate-500 mt-1 block">
              Streak: {formatDays(ccStreak)} &bull; Max: {formatDays(ccMaxStreak)}
            </span>
          </div>
        )}
      </div>

      {/* Synchronized Platform Heatmaps */}
      {(activePlatform === 'all' || activePlatform === 'leetcode') && (
        <div className="space-y-2">
          {activePlatform === 'all' && (
            <div className="flex items-center gap-2 pl-1 text-xs font-semibold text-slate-700 dark:text-slate-300">
              <Code2 className="w-4 h-4 text-orange-500" />
              <span>LeetCode Activity Timeline</span>
            </div>
          )}
          <SubmissionHeatmap
            title="LeetCode Submission Activity"
            calendar={lc?.submissionCalendar}
            activeYears={lc?.activeYears}
            totalActiveDays={lc?.totalActiveDays}
            streak={lc?.streak}
            maxStreak={lc?.maxStreak}
            username={lc?.username}
            loading={loading}
          />
        </div>
      )}

      {(activePlatform === 'all' || activePlatform === 'gfg') && (
        <div className="space-y-2">
          {activePlatform === 'all' && (
            <div className="flex items-center gap-2 pl-1 text-xs font-semibold text-slate-700 dark:text-slate-300">
              <Terminal className="w-4 h-4 text-emerald-500" />
              <span>GeeksforGeeks Activity Timeline</span>
            </div>
          )}
          <SubmissionHeatmap
            title="GeeksforGeeks Activity Heatmap"
            calendar={gfg?.submissionCalendar}
            activeYears={gfg?.activeYears}
            totalActiveDays={gfg?.totalActiveDays}
            streak={gfg?.streak ?? gfg?.currentStreak}
            maxStreak={gfg?.maxStreak}
            username={gfg?.username}
            loading={loading}
          />
        </div>
      )}

      {(activePlatform === 'all' || activePlatform === 'codechef') && (
        <div className="space-y-2">
          {activePlatform === 'all' && (
            <div className="flex items-center gap-2 pl-1 text-xs font-semibold text-slate-700 dark:text-slate-300">
              <Trophy className="w-4 h-4 text-amber-600 dark:text-amber-400" />
              <span>CodeChef Activity Timeline</span>
            </div>
          )}
          <SubmissionHeatmap
            title="CodeChef Activity Heatmap"
            calendar={cc?.submissionCalendar}
            activeYears={cc?.activeYears}
            totalActiveDays={ccActiveDays}
            streak={ccStreak}
            maxStreak={ccMaxStreak}
            username={cc?.username}
            loading={loading}
          />
        </div>
      )}

      {/* Recent Submissions Feed */}
      {displayedSubmissions.length > 0 && (
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <CheckCircle className="w-4 h-4 text-emerald-500" />
              <span>Recent Problem Activity Stream</span>
            </h3>
            <span className="text-xs text-slate-500 font-mono">
              {displayedSubmissions.length} submissions shown
            </span>
          </div>

          <div className="space-y-2.5">
            {displayedSubmissions.map((sub, idx) => (
              <div
                key={idx}
                className="p-3.5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs hover:border-purple-500/30 transition-all"
              >
                <div className="flex items-center gap-3">
                  <span className={`w-2 h-2 rounded-full shrink-0 ${sub.platform === 'gfg' ? 'bg-emerald-500' : 'bg-orange-500'}`} />
                  <div>
                    <div className="flex items-center gap-2">
                      {sub.link ? (
                        <a
                          href={sub.link}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="font-medium text-slate-900 dark:text-white hover:text-purple-600 dark:hover:text-purple-400 transition-colors inline-flex items-center gap-1.5"
                        >
                          <span>{sub.title}</span>
                          <ExternalLink className="w-3 h-3 text-slate-400" />
                        </a>
                      ) : (
                        <span className="font-medium text-slate-900 dark:text-white">{sub.title}</span>
                      )}
                      <span className={`text-[10px] px-2 py-0.5 rounded-full font-medium ${
                        sub.platform === 'gfg'
                          ? 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 border border-emerald-500/20'
                          : 'bg-orange-500/10 text-orange-700 dark:text-orange-300 border border-orange-500/20'
                      }`}>
                        {sub.platformName}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-3 text-slate-500 font-mono text-[11px] pl-5 sm:pl-0">
                  <span className="px-2 py-0.5 rounded bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 font-sans font-medium">
                    {sub.statusDisplay || 'Accepted'}
                  </span>
                  {sub.lang && <span>{sub.lang}</span>}
                  <span>&bull;</span>
                  <span className="text-slate-400">{sub.timestamp || 'Recently'}</span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Stored Relational Historical Activity Section */}
      <HistoricalActivitySection />

      {/* Sync Diagnostic Footer */}
      <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
        <div className="flex items-center gap-2">
          <Clock className="w-4 h-4 text-purple-500" />
          <span>Last Backend Telemetry Sync: <strong>{lastFetched ? lastFetched.toLocaleString() : 'Pending'}</strong></span>
        </div>
        <span className="capitalize text-emerald-600 dark:text-emerald-400 font-medium">
          {connectionStatus}
        </span>
      </div>
    </div>
  );
}
