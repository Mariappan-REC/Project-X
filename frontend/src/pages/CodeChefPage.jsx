import React, { useState } from 'react';
import { 
  Trophy, 
  ExternalLink, 
  User, 
  Star, 
  RefreshCw, 
  Upload, 
  Flame, 
  Award, 
  TrendingUp, 
  AlertCircle,
  Building,
  Flag,
  RotateCcw
} from 'lucide-react';
import {
  ResponsiveContainer,
  LineChart,
  Line,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
} from 'recharts';
import { useCodeChef } from '../hooks/useCodeChef';
import { useDashboard } from '../hooks/useDashboard';
import { ProvenanceBadge } from '../components/ProvenanceBadge';
import { SubmissionHeatmap } from '../components/SubmissionHeatmap';
import { HistoricalContestTable } from '../components/HistoricalContestTable';
import { CodeChefImportModal } from '../components/CodeChefImportModal';

function formatDays(count) {
  if (count === null || count === undefined) return 'N/A';
  const n = Number(count) || 0;
  return `${n} ${n === 1 ? 'day' : 'days'}`;
}

export function CodeChefPage() {
  const { 
    stats: cc, 
    loading: ccLoading, 
    syncing, 
    error: ccError, 
    refresh, 
    importData, 
    resetToSample 
  } = useCodeChef();
  const { refresh: refreshDashboard } = useDashboard();
  const [isImportModalOpen, setIsImportModalOpen] = useState(false);

  const solved = cc?.solved ?? 0;
  const isRated = Boolean(cc?.rating && cc.rating > 0);
  const rating = isRated ? cc.rating : null;
  const maxRating = cc?.maxRating && cc.maxRating > 0 ? cc.maxRating : rating;
  const rank = cc?.globalRank && cc.globalRank > 0 ? cc.globalRank : null;
  const countryRank = cc?.countryRank ?? null;
  const stars = cc?.stars || (isRated ? '1★' : null);
  const division = cc?.division || (isRated ? 'Div 4' : null);
  const totalContests = cc?.totalContests ?? (cc?.ratingHistory ? cc.ratingHistory.length : 0);
  const activeDays = cc?.totalActiveDays ?? 0;
  const currentStreak = cc?.currentStreak ?? cc?.streak ?? 0;
  const maxStreak = cc?.maxStreak ?? currentStreak;

  // Rating ladder computation
  let nextStarTarget = 1400;
  let targetLabel = '2★';
  if (isRated && rating) {
    if (rating >= 2500) {
      nextStarTarget = 3000;
      targetLabel = '7★ (Peak)';
    } else if (rating >= 2200) {
      nextStarTarget = 2500;
      targetLabel = '7★';
    } else if (rating >= 2000) {
      nextStarTarget = 2200;
      targetLabel = '6★';
    } else if (rating >= 1800) {
      nextStarTarget = 2000;
      targetLabel = '5★';
    } else if (rating >= 1600) {
      nextStarTarget = 1800;
      targetLabel = '4★';
    } else if (rating >= 1400) {
      nextStarTarget = 1600;
      targetLabel = '3★';
    }
  }

  const ladderProgress = isRated && rating ? Math.min(100, Math.max(0, (rating / nextStarTarget) * 100)) : 0;

  // Prepare chart data
  const historyData = (cc?.ratingHistory || []).map((h, idx) => ({
    name: h.contestCode || `C${idx + 1}`,
    contestName: h.contestName,
    rating: h.rating,
    rank: h.rank,
    date: h.date || (h.timestamp ? new Date(h.timestamp * 1000).toLocaleDateString() : `Contest ${idx + 1}`),
    change: h.ratingChange,
  }));

  const handleSyncNow = async () => {
    const success = await refresh();
    if (success) {
      refreshDashboard();
    }
  };

  const handleImportSuccess = async (payload) => {
    const success = await importData(payload);
    if (success) {
      refreshDashboard();
    }
    return success;
  };

  const handleResetToSample = async () => {
    if (window.confirm('Reset CodeChef profile back to sample demonstration mode?')) {
      const success = await resetToSample();
      if (success) {
        refreshDashboard();
      }
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex items-center gap-3.5">
          <div className="w-12 h-12 rounded-xl bg-amber-600/10 border border-amber-600/25 flex items-center justify-center text-amber-700 dark:text-amber-500 shrink-0">
            <Trophy className="w-6 h-6" />
          </div>
          <div>
            <div className="flex items-center gap-2 flex-wrap">
              <h2 className="text-lg font-bold text-slate-900 dark:text-white">
                {cc?.displayName || 'CodeChef Profile'}
              </h2>
              <ProvenanceBadge provenance={cc?.provenance} />
              {stars ? (
                <span className="text-xs px-2.5 py-0.5 rounded-full bg-amber-600/10 text-amber-700 dark:text-amber-400 border border-amber-600/20 font-mono flex items-center gap-1 font-semibold">
                  <Star className="w-3 h-3 fill-amber-500 text-amber-500" />
                  <span>{stars}</span>
                </span>
              ) : (
                <span className="text-xs px-2.5 py-0.5 rounded-full bg-slate-100 dark:bg-white/[0.06] text-slate-500 dark:text-slate-400 font-mono">
                  Unrated
                </span>
              )}
              {division ? (
                <span className="text-xs px-2.5 py-0.5 rounded-full bg-slate-100 dark:bg-white/[0.06] text-slate-700 dark:text-slate-300 font-mono">
                  {division}
                </span>
              ) : (
                <span className="text-xs px-2.5 py-0.5 rounded-full bg-slate-100 dark:bg-white/[0.06] text-slate-400 dark:text-slate-500 font-mono text-[11px]">
                  Unassigned
                </span>
              )}
            </div>
            <div className="flex items-center gap-3 text-xs text-slate-500 dark:text-slate-400 mt-1 flex-wrap">
              <span className="flex items-center gap-1">
                <User className="w-3.5 h-3.5" />
                <span>Handle: <strong className="text-slate-700 dark:text-slate-300">{cc?.username || 'user_projectx'}</strong></span>
              </span>
              {cc?.country && (
                <span className="flex items-center gap-1">
                  <Flag className="w-3 h-3 text-amber-600 dark:text-amber-400" />
                  <span>{cc.country}</span>
                </span>
              )}
              {cc?.institution && (
                <span className="flex items-center gap-1">
                  <Building className="w-3 h-3 text-slate-400" />
                  <span className="truncate max-w-[200px]">{cc.institution}</span>
                </span>
              )}
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2 shrink-0 self-start md:self-center">
          <button
            type="button"
            onClick={handleSyncNow}
            disabled={syncing}
            className="px-3.5 py-2 rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-xs font-medium transition-colors flex items-center gap-1.5"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${syncing ? 'animate-spin text-amber-600' : ''}`} />
            <span>{syncing ? 'Syncing...' : 'Sync'}</span>
          </button>

          <button
            type="button"
            onClick={() => setIsImportModalOpen(true)}
            className="px-3.5 py-2 rounded-lg bg-amber-600/10 hover:bg-amber-600/20 border border-amber-600/25 text-amber-700 dark:text-amber-400 text-xs font-medium transition-colors flex items-center gap-1.5"
          >
            <Upload className="w-3.5 h-3.5" />
            <span>Import / Edit</span>
          </button>

          <a
            href={cc?.profileUrl || `https://www.codechef.com/users/${cc?.username || ''}`}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg bg-amber-700 hover:bg-amber-600 text-white text-xs font-medium transition-colors shadow-xs"
          >
            <span>Open Profile</span>
            <ExternalLink className="w-3.5 h-3.5" />
          </a>
        </div>
      </div>

      {/* Offline / Error Notification with Retry */}
      {(ccError || cc?.errorMessage) && (
        <div className="p-4 rounded-xl bg-amber-500/10 border border-amber-500/20 text-amber-800 dark:text-amber-300 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <AlertCircle className="w-4 h-4 text-amber-600 dark:text-amber-400 mt-0.5 shrink-0" />
            <div>
              <span className="font-semibold block">Live Telemetry Notification</span>
              <p className="text-[11px] text-amber-700 dark:text-amber-400 mt-0.5">
                {ccError || cc?.errorMessage}
              </p>
            </div>
          </div>
          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={handleSyncNow}
              disabled={syncing}
              className="px-3 py-1.5 rounded-lg bg-amber-600 text-white text-xs font-semibold hover:bg-amber-500 transition-colors"
            >
              Retry Sync
            </button>
            <button
              type="button"
              onClick={handleResetToSample}
              className="px-3 py-1.5 rounded-lg bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300 text-xs hover:text-rose-500 transition-colors flex items-center gap-1"
            >
              <RotateCcw className="w-3 h-3" />
              <span>Reset</span>
            </button>
          </div>
        </div>
      )}

      {/* Primary Metrics Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Contest Rating */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs uppercase tracking-wider font-semibold">Current Rating</span>
            <Trophy className="w-4 h-4 text-amber-600 dark:text-amber-400" />
          </div>
          <span className="text-3xl font-extrabold text-amber-700 dark:text-amber-500 font-mono block">
            {ccLoading ? '...' : (isRated ? rating : 'Unrated')}
          </span>
          <div className="flex items-center justify-between text-xs text-slate-500 mt-1">
            <span>Peak: <strong className="font-mono text-slate-700 dark:text-slate-300">{isRated ? maxRating : 'Unrated'}</strong></span>
            <span>{isRated ? `${stars} • ${division}` : 'Unassigned'}</span>
          </div>
        </div>

        {/* Global & Country Rank */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs uppercase tracking-wider font-semibold">Global Standing</span>
            <TrendingUp className="w-4 h-4 text-purple-500" />
          </div>
          <span className="text-3xl font-extrabold text-slate-900 dark:text-white font-mono block">
            {ccLoading ? '...' : (rank ? `#${rank.toLocaleString()}` : 'Unranked')}
          </span>
          <span className="text-xs text-slate-500 mt-1 block">
            {countryRank ? `Country Rank: #${countryRank.toLocaleString()}` : (isRated ? 'Worldwide rated coder' : 'Contest activity required to rank')}
          </span>
        </div>

        {/* Total Problems Solved */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs uppercase tracking-wider font-semibold">Problems Solved</span>
            <Award className="w-4 h-4 text-emerald-500" />
          </div>
          <span className="text-3xl font-extrabold text-emerald-600 dark:text-emerald-400 font-mono block">
            {ccLoading ? '...' : solved}
          </span>
          <span className="text-xs text-slate-500 mt-1 block">
            Practice: {cc?.practiceSolved ?? solved} &bull; Contest: {cc?.contestSolved ?? 0}
          </span>
        </div>

        {/* Consistency & Contests */}
        <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs uppercase tracking-wider font-semibold">Contests & Streak</span>
            <Flame className="w-4 h-4 text-orange-500" />
          </div>
          <span className="text-3xl font-extrabold text-orange-600 dark:text-orange-400 font-mono block">
            {ccLoading ? '...' : `${totalContests} Contests`}
          </span>
          <span className="text-xs text-slate-500 mt-1 block">
            Streak: {formatDays(currentStreak)} (Max: {formatDays(maxStreak)})
          </span>
        </div>
      </div>

      {/* Rating Tier Ladder */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center justify-between mb-2">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-white">Star Division Ladder & Progression</h3>
          <span className="text-xs font-mono text-amber-600 dark:text-amber-400 font-semibold">
            {isRated ? `Target: ${nextStarTarget} rating (${targetLabel})` : 'Target: 1400 rating (2★)'}
          </span>
        </div>
        <p className="text-xs text-slate-500 dark:text-slate-400 mb-4">
          {isRated ? (
            <>Current: <strong className="text-amber-600 dark:text-amber-400 font-mono">{rating}</strong> rating ({stars}). Progression toward next competitive star tier.</>
          ) : (
            <>Profile is currently <strong className="text-amber-600 dark:text-amber-400">Unrated</strong> (no official contest rating established). Participate in official rated contests to earn stars and division placement.</>
          )}
        </p>
        <div className="h-2.5 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
          <div
            className="h-full bg-linear-to-r from-amber-600 to-amber-500 transition-all duration-500"
            style={{ width: `${ladderProgress}%` }}
          />
        </div>
        <div className="flex justify-between text-[11px] text-slate-400 font-mono mt-2">
          <span>0 (1★)</span>
          <span>1400 (2★)</span>
          <span>1600 (3★)</span>
          <span>1800 (4★)</span>
          <span>2000 (5★)</span>
          <span>2200 (6★)</span>
          <span>2500+ (7★)</span>
        </div>
      </div>

      {/* Contest Rating History Interactive Chart */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center justify-between mb-4">
          <div>
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <TrendingUp className="w-4 h-4 text-amber-600 dark:text-amber-400" />
              <span>Contest Rating Progression Curve</span>
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
              Chronological rating changes across official CodeChef rated contests
            </p>
          </div>
          {historyData.length > 0 && (
            <span className="text-xs px-2.5 py-1 rounded-full bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 font-mono">
              {historyData.length} rated contests recorded
            </span>
          )}
        </div>

        {historyData.length > 0 ? (
          <div className="h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={historyData} margin={{ top: 10, right: 20, left: 0, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#88888820" />
                <XAxis 
                  dataKey="name" 
                  tick={{ fontSize: 11, fill: '#888' }} 
                  stroke="#88888830"
                />
                <YAxis 
                  domain={['dataMin - 100', 'dataMax + 100']} 
                  tick={{ fontSize: 11, fill: '#888' }} 
                  stroke="#88888830"
                />
                <Tooltip
                  content={({ active, payload }) => {
                    if (active && payload && payload.length) {
                      const data = payload[0].payload;
                      return (
                        <div className="p-3 rounded-lg bg-slate-900 border border-slate-800 text-white text-xs shadow-lg space-y-1">
                          <p className="font-bold text-amber-400">{data.contestName || data.name}</p>
                          <p className="text-slate-400 text-[11px]">{data.date}</p>
                          <p className="font-mono">Rating: <strong className="text-white">{data.rating}</strong></p>
                          {data.rank && <p className="font-mono text-slate-300">Rank: #{data.rank.toLocaleString()}</p>}
                          {data.change !== null && data.change !== undefined && (
                            <p className={`font-mono text-xs ${data.change >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                              Change: {data.change >= 0 ? `+${data.change}` : data.change}
                            </p>
                          )}
                        </div>
                      );
                    }
                    return null;
                  }}
                />
                <Line
                  type="monotone"
                  dataKey="rating"
                  stroke="#d97706"
                  strokeWidth={2.5}
                  dot={{ r: 4, fill: '#d97706', stroke: '#fff', strokeWidth: 1.5 }}
                  activeDot={{ r: 6, fill: '#b45309' }}
                />
              </LineChart>
            </ResponsiveContainer>
          </div>
        ) : (
          <div className="p-8 text-center text-slate-500 text-xs">
            No rated contest history recorded yet. Enter your handle in Settings or import your contest track.
          </div>
        )}
      </div>

      {/* Recent Contests Table */}
      {historyData.length > 0 && (
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-white mb-3">
            Recent Contest Performance Table
          </h3>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="text-[11px] uppercase tracking-wider text-slate-500 border-b border-slate-100 dark:border-white/[0.06]">
                <tr>
                  <th className="pb-2.5 font-semibold">Contest</th>
                  <th className="pb-2.5 font-semibold">Date</th>
                  <th className="pb-2.5 font-semibold text-right">Rating</th>
                  <th className="pb-2.5 font-semibold text-right">Change</th>
                  <th className="pb-2.5 font-semibold text-right">Contest Rank</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-white/[0.04] font-mono">
                {historyData.slice().reverse().slice(0, 5).map((row, i) => (
                  <tr key={i} className="hover:bg-slate-50 dark:hover:bg-white/[0.02]">
                    <td className="py-2.5 font-sans font-medium text-slate-900 dark:text-white">
                      {row.contestName || row.name}
                    </td>
                    <td className="py-2.5 text-slate-500">{row.date}</td>
                    <td className="py-2.5 text-right font-bold text-amber-600 dark:text-amber-400">
                      {row.rating}
                    </td>
                    <td className="py-2.5 text-right">
                      {row.change !== null && row.change !== undefined ? (
                        <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                          row.change >= 0 
                            ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400' 
                            : 'bg-rose-500/10 text-rose-600 dark:text-rose-400'
                        }`}>
                          {row.change >= 0 ? `+${row.change}` : row.change}
                        </span>
                      ) : (
                        <span className="text-slate-400">&mdash;</span>
                      )}
                    </td>
                    <td className="py-2.5 text-right text-slate-700 dark:text-slate-300">
                      {row.rank ? `#${row.rank.toLocaleString()}` : '&mdash;'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* CodeChef Activity Heatmap */}
      <SubmissionHeatmap
        title="CodeChef Submission & Contest Activity"
        calendar={cc?.submissionCalendar}
        activeYears={cc?.activeYears}
        totalActiveDays={activeDays}
        streak={currentStreak}
        maxStreak={maxStreak}
        username={cc?.username}
        loading={ccLoading}
      />

      {/* Badges Section */}
      {cc?.badges && cc.badges.length > 0 && (
        <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-white mb-3 flex items-center gap-2">
            <Star className="w-4 h-4 text-amber-500 fill-amber-500" />
            <span>Earned Achievements & Badges ({cc.badges.length})</span>
          </h3>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {cc.badges.map((b, idx) => (
              <div
                key={idx}
                className="p-3.5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] flex items-center gap-3"
              >
                <div className="w-10 h-10 rounded-lg bg-amber-500/10 border border-amber-500/20 flex items-center justify-center text-amber-600 shrink-0">
                  <Award className="w-5 h-5" />
                </div>
                <div>
                  <h4 className="font-semibold text-slate-900 dark:text-white text-xs">{b.displayName || b.name}</h4>
                  <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">{b.name || 'CodeChef Badge'}</p>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Historical Detailed Contest Records */}
      <HistoricalContestTable platform="CODECHEF" title="CodeChef Detailed Contest History" />

      {/* Import Modal */}
      <CodeChefImportModal
        isOpen={isImportModalOpen}
        onClose={() => setIsImportModalOpen(false)}
        onImport={handleImportSuccess}
        currentStats={cc}
      />
    </div>
  );
}
