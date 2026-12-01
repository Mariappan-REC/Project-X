import React, { useState } from 'react';
import { useGeeksForGeeks } from '../hooks/useGeeksForGeeks';
import { useDashboard } from '../hooks/useDashboard';
import { ProvenanceBadge } from '../components/ProvenanceBadge';
import { SubmissionHeatmap } from '../components/SubmissionHeatmap';
import { GeeksForGeeksImportModal } from '../components/GeeksForGeeksImportModal';
import { 
  Terminal, 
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
  BarChart3,
  GraduationCap,
  Calendar,
  Zap,
  Code
} from 'lucide-react';
import { Link } from 'react-router-dom';

function formatDays(count) {
  if (count === null || count === undefined) return 'N/A';
  const n = Number(count) || 0;
  return `${n} ${n === 1 ? 'day' : 'days'}`;
}

export function GeeksForGeeksPage() {
  const { 
    stats: gfgStats, 
    loading: gfgLoading, 
    syncing, 
    error: gfgError, 
    actionSuccess,
    importData, 
    refresh: refreshGfg 
  } = useGeeksForGeeks();
  
  const { data: dashboardData, refresh: refreshDashboard } = useDashboard();
  const [isImportModalOpen, setIsImportModalOpen] = useState(false);

  // Fallback to dashboard data if standalone hook is still initializing
  const gfg = gfgStats || dashboardData?.geeksforgeeks;
  const loading = gfgLoading && !gfg;

  const solved = gfg?.solved || 0;
  const score = gfg?.score;
  const monthly = gfg?.monthlyScore;
  const instituteRank = gfg?.instituteRank;

  // Breakdown tiers (supporting both schoolSolved and school naming)
  const school = gfg?.schoolSolved ?? gfg?.school ?? 0;
  const basic = gfg?.basicSolved ?? gfg?.basic ?? 0;
  const easy = gfg?.easySolved ?? gfg?.easy ?? 0;
  const medium = gfg?.mediumSolved ?? gfg?.medium ?? 0;
  const hard = gfg?.hardSolved ?? gfg?.hard ?? 0;

  // Percentage calculations based strictly on solved count
  const schoolPct = solved > 0 ? ((school / solved) * 100).toFixed(1) : 0;
  const basicPct = solved > 0 ? ((basic / solved) * 100).toFixed(1) : 0;
  const easyPct = solved > 0 ? ((easy / solved) * 100).toFixed(1) : 0;
  const medPct = solved > 0 ? ((medium / solved) * 100).toFixed(1) : 0;
  const hardPct = solved > 0 ? ((hard / solved) * 100).toFixed(1) : 0;

  // Consistency & Streaks
  const activeStreak = gfg?.streak ?? gfg?.currentStreak ?? 0;
  const maxStreak = gfg?.maxStreak ?? 0;
  const activeDays = gfg?.totalActiveDays ?? 0;
  const potdStreak = gfg?.potdStreak;

  const handleSync = async () => {
    await refreshGfg();
    refreshDashboard();
  };

  const handleImportSuccess = async (payload) => {
    const success = await importData(payload);
    if (success) {
      refreshDashboard();
    }
    return success;
  };

  const profileUrl = gfg?.profileUrl || (gfg?.username ? `https://www.geeksforgeeks.org/profile/${gfg.username}` : 'https://www.geeksforgeeks.org');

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
      {(gfg?.errorMessage || gfgError || gfg?.isOffline) && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-800 dark:text-rose-300 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-rose-600 dark:text-rose-400" />
            <div className="space-y-0.5">
              <span className="font-semibold">{gfgError ? 'Backend Offline' : 'Offline / Stale Data Notice'}:</span>
              <p className="leading-relaxed">
                {gfgError ? 'Unable to reach backend on port 8080. ' : ''}
                {gfg?.errorMessage || 'Displaying cached statistics. Live sync will resume once backend is reachable.'}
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

      {/* Profile Header Card */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex items-center gap-4">
          <div className="w-14 h-14 rounded-2xl bg-emerald-500/10 border border-emerald-500/25 flex items-center justify-center text-emerald-600 dark:text-emerald-400 shadow-xs shrink-0">
            <Terminal className="w-7 h-7" />
          </div>
          <div>
            <div className="flex items-center gap-2.5 flex-wrap">
              <h2 className="text-xl font-bold text-slate-900 dark:text-white">
                {gfg?.displayName || 'GeeksforGeeks Profile'}
              </h2>
              <ProvenanceBadge provenance={gfg?.provenance || 'SAMPLE'} />
              {instituteRank && (
                <span className="text-xs px-2.5 py-0.5 rounded-full bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border border-emerald-500/20 font-mono font-medium">
                  Rank #{instituteRank}
                </span>
              )}
            </div>
            <div className="flex items-center gap-3 text-xs text-slate-500 dark:text-slate-400 mt-1 flex-wrap">
              <div className="flex items-center gap-1.5">
                <User className="w-3.5 h-3.5" />
                <span>Handle: <strong className="text-slate-700 dark:text-slate-300 font-mono">{gfg?.username || 'user_projectx'}</strong></span>
              </div>
              <span>•</span>
              <div className="flex items-center gap-1.5">
                <Clock className="w-3.5 h-3.5" />
                <span>Updated: {gfg?.lastRetrieved ? new Date(gfg.lastRetrieved).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : 'Active session'}</span>
              </div>
            </div>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center gap-2 self-start md:self-center flex-wrap">
          <button
            type="button"
            onClick={handleSync}
            disabled={syncing}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-white/[0.06] dark:hover:bg-white/[0.1] text-slate-800 dark:text-slate-200 text-xs font-medium transition-colors"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${syncing ? 'animate-spin text-emerald-500' : ''}`} />
            <span>{syncing ? 'Syncing...' : 'Sync Now'}</span>
          </button>

          <button
            type="button"
            onClick={() => setIsImportModalOpen(true)}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-emerald-500/10 hover:bg-emerald-500/20 text-emerald-700 dark:text-emerald-400 border border-emerald-500/25 text-xs font-semibold transition-colors"
          >
            <Upload className="w-3.5 h-3.5" />
            <span>Import / Edit Stats</span>
          </button>

          <a
            href={profileUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-semibold transition-colors shadow-xs"
          >
            <span>Open Profile</span>
            <ExternalLink className="w-3.5 h-3.5" />
          </a>
        </div>
      </div>

      {/* Primary KPI Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Total Solved */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Problems Solved</span>
            <Target className="w-4 h-4 text-emerald-500" />
          </div>
          <span className="text-3xl font-extrabold text-slate-900 dark:text-white font-mono block">
            {loading ? '...' : solved}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            School to Hard practice completed
          </span>
        </div>

        {/* Coding Score */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Coding Score</span>
            <Trophy className="w-4 h-4 text-emerald-500" />
          </div>
          <span className="text-3xl font-extrabold text-emerald-600 dark:text-emerald-400 font-mono block">
            {loading ? '...' : (score != null ? score.toLocaleString() : 'N/A')}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            Cumulative problem solving score
          </span>
        </div>

        {/* Monthly Score */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Monthly Score</span>
            <Zap className="w-4 h-4 text-purple-500" />
          </div>
          <span className="text-3xl font-extrabold text-purple-600 dark:text-purple-400 font-mono block">
            {loading ? '...' : (monthly != null ? monthly.toLocaleString() : 'N/A')}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            {monthly != null ? 'Active calendar month score' : 'Not exposed by public API'}
          </span>
        </div>

        {/* Institute Rank */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Institute Rank</span>
            <GraduationCap className="w-4 h-4 text-amber-500" />
          </div>
          <span className="text-3xl font-extrabold text-amber-600 dark:text-amber-400 font-mono block">
            {loading ? '...' : (instituteRank ? `#${instituteRank}` : 'N/A')}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            {instituteRank ? 'College / campus leader rank' : 'Not configured or reported'}
          </span>
        </div>
      </div>

      {/* Difficulty Breakdown (School, Basic, Easy, Medium, Hard) */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-5">
        <div className="flex items-center justify-between">
          <div>
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <BarChart3 className="w-4 h-4 text-emerald-500" />
              <span>Difficulty Distribution</span>
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
              Breakdown across GeeksforGeeks complexity classifications
            </p>
          </div>
          <span className="text-xs font-mono font-bold text-slate-700 dark:text-slate-300">
            {solved} {solved === 1 ? 'Problem' : 'Problems'} Solved
          </span>
        </div>

        {/* Multi-segment stacked progress bar */}
        <div className="w-full h-3 rounded-full bg-slate-100 dark:bg-white/[0.06] overflow-hidden flex">
          {school > 0 && (
            <div style={{ width: `${schoolPct}%` }} className="bg-sky-500 h-full" title={`School: ${school} (${schoolPct}%)`} />
          )}
          {basic > 0 && (
            <div style={{ width: `${basicPct}%` }} className="bg-teal-500 h-full" title={`Basic: ${basic} (${basicPct}%)`} />
          )}
          {easy > 0 && (
            <div style={{ width: `${easyPct}%` }} className="bg-emerald-500 h-full" title={`Easy: ${easy} (${easyPct}%)`} />
          )}
          {medium > 0 && (
            <div style={{ width: `${medPct}%` }} className="bg-amber-500 h-full" title={`Medium: ${medium} (${medPct}%)`} />
          )}
          {hard > 0 && (
            <div style={{ width: `${hardPct}%` }} className="bg-rose-500 h-full" title={`Hard: ${hard} (${hardPct}%)`} />
          )}
        </div>

        {/* 5 Difficulty Cards */}
        <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
          {/* School */}
          <div className="p-3.5 rounded-xl bg-sky-500/5 border border-sky-500/20 text-center">
            <span className="text-xs font-semibold text-sky-600 dark:text-sky-400 block">School</span>
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white mt-1 block">
              {loading ? '...' : school}
            </span>
            <span className="text-[11px] text-slate-500 font-mono mt-0.5 block">{schoolPct}% of solved</span>
          </div>

          {/* Basic */}
          <div className="p-3.5 rounded-xl bg-teal-500/5 border border-teal-500/20 text-center">
            <span className="text-xs font-semibold text-teal-600 dark:text-teal-400 block">Basic</span>
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white mt-1 block">
              {loading ? '...' : basic}
            </span>
            <span className="text-[11px] text-slate-500 font-mono mt-0.5 block">{basicPct}% of solved</span>
          </div>

          {/* Easy */}
          <div className="p-3.5 rounded-xl bg-emerald-500/5 border border-emerald-500/20 text-center">
            <span className="text-xs font-semibold text-emerald-600 dark:text-emerald-400 block">Easy</span>
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white mt-1 block">
              {loading ? '...' : easy}
            </span>
            <span className="text-[11px] text-slate-500 font-mono mt-0.5 block">{easyPct}% of solved</span>
          </div>

          {/* Medium */}
          <div className="p-3.5 rounded-xl bg-amber-500/5 border border-amber-500/20 text-center">
            <span className="text-xs font-semibold text-amber-600 dark:text-amber-400 block">Medium</span>
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white mt-1 block">
              {loading ? '...' : medium}
            </span>
            <span className="text-[11px] text-slate-500 font-mono mt-0.5 block">{medPct}% of solved</span>
          </div>

          {/* Hard */}
          <div className="p-3.5 rounded-xl bg-rose-500/5 border border-rose-500/20 text-center">
            <span className="text-xs font-semibold text-rose-600 dark:text-rose-400 block">Hard</span>
            <span className="text-2xl font-bold font-mono text-slate-900 dark:text-white mt-1 block">
              {loading ? '...' : hard}
            </span>
            <span className="text-[11px] text-slate-500 font-mono mt-0.5 block">{hardPct}% of solved</span>
          </div>
        </div>
      </div>

      {/* Submission Activity Heatmap */}
      <SubmissionHeatmap
        title="GeeksforGeeks Activity Heatmap"
        calendar={gfg?.submissionCalendar}
        activeYears={gfg?.activeYears}
        totalActiveDays={activeDays}
        streak={activeStreak}
        maxStreak={maxStreak}
        username={gfg?.username}
        loading={loading}
      />

      {/* Activity Coverage & Provider Transparency Strip */}
      <div className="p-3.5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-[11px] text-slate-500">
        <div className="flex items-center gap-2">
          <Info className="w-3.5 h-3.5 text-emerald-500 shrink-0" />
          <span>
            Activity Coverage: <strong>{formatDays(activeDays)}</strong> recorded ({gfg?.firstActiveDate || 'Nov 24, 2026'}{gfg?.lastActiveDate && gfg.lastActiveDate !== gfg.firstActiveDate ? ` to ${gfg.lastActiveDate}` : ''}).
          </span>
        </div>
        <span className="text-slate-400">
          Upstream community API provides public submission activity. Use Import / Edit Stats to log full history.
        </span>
      </div>

      {/* Consistency & POTD Telemetry Strip with Proper Pluralization */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Active Streak</span>
            <Flame className="w-4 h-4 text-orange-500" />
          </div>
          <span className="text-2xl font-extrabold text-orange-600 dark:text-orange-400 font-mono block">
            {loading ? '...' : formatDays(activeStreak)}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            Consecutive daily coding days
          </span>
        </div>

        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Max Streak</span>
            <Trophy className="w-4 h-4 text-amber-500" />
          </div>
          <span className="text-2xl font-extrabold text-amber-600 dark:text-amber-400 font-mono block">
            {loading ? '...' : formatDays(maxStreak)}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            Longest recorded daily streak
          </span>
        </div>

        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">POTD Streak</span>
            <Sparkles className="w-4 h-4 text-emerald-500" />
          </div>
          <span className="text-2xl font-extrabold text-emerald-600 dark:text-emerald-400 font-mono block">
            {loading ? '...' : (potdStreak != null ? formatDays(potdStreak) : 'N/A')}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            {potdStreak != null ? 'Problem of the Day sequence' : 'Not exposed by public API'}
          </span>
        </div>

        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-1">
            <span className="text-xs uppercase tracking-wider font-semibold">Active Days</span>
            <Calendar className="w-4 h-4 text-teal-500" />
          </div>
          <span className="text-2xl font-extrabold text-teal-600 dark:text-teal-400 font-mono block">
            {loading ? '...' : formatDays(activeDays)}
          </span>
          <span className="text-[11px] text-slate-500 mt-1 block">
            Total days with practice activity
          </span>
        </div>
      </div>

      {/* Languages & Topics Grid - Strict Zero Contamination */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {/* Top Languages */}
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
            <Code className="w-4 h-4 text-emerald-500" />
            <span>Languages Utilized</span>
          </h3>

          {gfg?.languages && gfg.languages.length > 0 ? (
            <div className="space-y-3">
              {(() => {
                const totalLangSolutions = gfg.languages.reduce((acc, l) => acc + (Number(l.solvedCount) || 0), 0);
                return gfg.languages.map((lang, idx) => {
                  const count = Number(lang.solvedCount) || 0;
                  const share = totalLangSolutions > 0 ? ((count / totalLangSolutions) * 100).toFixed(1) : 0;
                  return (
                    <div key={idx} className="space-y-1">
                      <div className="flex items-center justify-between text-xs">
                        <span className="font-semibold text-slate-800 dark:text-slate-200">{lang.languageName}</span>
                        <span className="text-slate-500 font-mono">
                          {count} {count === 1 ? 'problem' : 'problems'} ({share}% of solutions)
                        </span>
                      </div>
                      <div className="w-full h-1.5 rounded-full bg-slate-100 dark:bg-white/[0.06] overflow-hidden">
                        <div style={{ width: `${share}%` }} className="bg-emerald-500 h-full rounded-full" />
                      </div>
                    </div>
                  );
                });
              })()}
            </div>
          ) : (
            <div className="p-5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-dashed border-slate-200 dark:border-white/[0.08] text-center space-y-1.5">
              <span className="text-xs font-semibold text-slate-700 dark:text-slate-300 block">
                No Language Telemetry Available
              </span>
              <p className="text-[11px] text-slate-500 leading-relaxed max-w-sm mx-auto">
                GeeksforGeeks public profile endpoints do not provide programming language breakdowns. You can calibrate languages using the <strong>Import / Edit Stats</strong> modal.
              </p>
            </div>
          )}
        </div>

        {/* Top Topics */}
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
            <Layers className="w-4 h-4 text-emerald-500" />
            <span>Problem Topics</span>
          </h3>

          {gfg?.topicStats && gfg.topicStats.length > 0 ? (
            <div className="space-y-2.5">
              {gfg.topicStats.map((topic, idx) => {
                const count = Number(topic.solvedCount) || 0;
                return (
                  <div
                    key={idx}
                    className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-100 dark:border-white/[0.04] flex items-center justify-between text-xs"
                  >
                    <span className="font-semibold text-slate-800 dark:text-slate-200">{topic.topicName}</span>
                    <span className="px-2.5 py-0.5 rounded-full bg-purple-500/10 text-purple-600 dark:text-purple-400 font-mono font-medium border border-purple-500/20">
                      {count} {count === 1 ? 'problem' : 'problems'}
                    </span>
                  </div>
                );
              })}
            </div>
          ) : (
            <div className="p-5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-dashed border-slate-200 dark:border-white/[0.08] text-center space-y-1.5">
              <span className="text-xs font-semibold text-slate-700 dark:text-slate-300 block">
                No Topic Classifications Reported
              </span>
              <p className="text-[11px] text-slate-500 leading-relaxed max-w-sm mx-auto">
                Topic tags have not been reported by the public API for this profile.
              </p>
            </div>
          )}
        </div>
      </div>

      {/* Badges Showcase (Only when genuinely present) */}
      {gfg?.badges && gfg.badges.length > 0 && (
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <Award className="w-4 h-4 text-amber-500" />
              <span>Earned Badges & Recognition</span>
            </h3>
            <span className="text-xs font-mono text-slate-500">{gfg.badges.length} {gfg.badges.length === 1 ? 'Badge' : 'Badges'}</span>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3">
            {gfg.badges.map((badge, idx) => (
              <div
                key={idx}
                className="p-3.5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] flex items-center gap-3"
              >
                <div className="w-10 h-10 rounded-lg bg-amber-500/10 border border-amber-500/25 flex items-center justify-center text-amber-600 dark:text-amber-400 shrink-0">
                  <Award className="w-5 h-5" />
                </div>
                <div className="overflow-hidden">
                  <span className="font-semibold text-slate-900 dark:text-white text-xs block truncate">
                    {badge.displayName || badge.name}
                  </span>
                  <span className="text-[11px] text-slate-500 block truncate">
                    {badge.name || 'Achievement Badge'}
                  </span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Recent Submissions Feed (Only when genuinely present) */}
      {gfg?.recentSubmissions && gfg.recentSubmissions.length > 0 && (
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <CheckCircle className="w-4 h-4 text-emerald-500" />
              <span>Recent Problem Activity Stream</span>
            </h3>
            <span className="text-xs text-slate-500 font-mono">
              Last {gfg.recentSubmissions.length} submissions
            </span>
          </div>

          <div className="space-y-2.5">
            {gfg.recentSubmissions.map((sub, idx) => (
              <div
                key={idx}
                className="p-3.5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs hover:border-emerald-500/30 transition-all"
              >
                <div className="flex items-center gap-3">
                  <span className="w-2 h-2 rounded-full bg-emerald-500 shrink-0" />
                  <div>
                    <span className="font-medium text-slate-900 dark:text-white">
                      {sub.title}
                    </span>
                    <div className="flex items-center gap-2 text-[11px] text-slate-500 mt-0.5">
                      <span className="font-mono text-emerald-600 dark:text-emerald-400">
                        {sub.statusDisplay || 'Accepted'}
                      </span>
                      {sub.lang && <span>• {sub.lang}</span>}
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2 self-start sm:self-center text-slate-400 font-mono text-[11px]">
                  <span>{sub.timestamp || 'Recently'}</span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Terms of Service & Transparency Notice */}
      <div className="p-4 rounded-xl bg-slate-100 dark:bg-slate-900/40 border border-slate-200 dark:border-white/[0.06] text-xs text-slate-600 dark:text-slate-400 flex items-start gap-3">
        <Info className="w-4 h-4 text-slate-400 mt-0.5 shrink-0" />
        <div className="space-y-1">
          <p className="font-semibold text-slate-700 dark:text-slate-300">
            Terms of Service & Data Access Transparency
          </p>
          <p className="leading-relaxed">
            GeeksforGeeks does not provide an official authenticated REST API. Project X retrieves data via compliant direct manual import and community endpoints without unauthorized automated scraping. You can update or calibrate your statistics anytime via the "Import / Edit Stats" modal or configure your handle in <Link to="/settings" className="text-emerald-600 dark:text-emerald-400 underline font-medium">Settings</Link>.
          </p>
        </div>
      </div>

      {/* Import Modal */}
      <GeeksForGeeksImportModal
        isOpen={isImportModalOpen}
        onClose={() => setIsImportModalOpen(false)}
        onImport={handleImportSuccess}
        currentStats={gfg}
      />
    </div>
  );
}
