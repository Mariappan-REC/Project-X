import React from 'react';
import { Trophy, RefreshCw, ChevronLeft, ChevronRight } from 'lucide-react';
import { useHistoricalContests } from '../hooks/useHistoricalContests';

export function HistoricalContestTable({ platform = 'LEETCODE', title }) {
  const {
    contests,
    totalPages,
    page,
    setPage,
    loading,
    refresh,
    isEmpty
  } = useHistoricalContests({
    platform,
    size: 10,
  });

  const displayTitle = title || `${platform === 'LEETCODE' ? 'LeetCode' : platform === 'CODECHEF' ? 'CodeChef' : platform} Historical Contest Records`;

  return (
    <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <div className="p-2 rounded-lg bg-amber-500/10 text-amber-600 dark:text-amber-400">
            <Trophy className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
                {displayTitle}
              </h3>
              <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-slate-100 dark:bg-white/[0.04] text-slate-500 border border-slate-200/80 dark:border-white/[0.04]">
                Relational Archival
              </span>
            </div>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Audited round-by-round contest standings and rating adjustments from contest_history table
            </p>
          </div>
        </div>

        <button
          onClick={refresh}
          title="Refresh contest records"
          className="self-start sm:self-auto p-1.5 rounded-md text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 transition-colors"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
        </button>
      </div>

      {loading && contests.length === 0 ? (
        <div className="py-10 text-center text-slate-400 text-xs flex items-center justify-center gap-2">
          <RefreshCw className="w-4 h-4 animate-spin text-amber-500" />
          Loading historical contest records...
        </div>
      ) : isEmpty ? (
        <div className="p-8 rounded-lg bg-slate-50 dark:bg-[#141823] border border-dashed border-slate-200 dark:border-white/[0.08] text-center space-y-2">
          <div className="w-10 h-10 rounded-full bg-amber-500/10 text-amber-500 flex items-center justify-center mx-auto">
            <Trophy className="w-5 h-5 opacity-70" />
          </div>
          <h4 className="text-sm font-semibold text-slate-800 dark:text-slate-200">
            No detailed contest history has been recorded yet.
          </h4>
          <p className="text-xs text-slate-500 dark:text-slate-400 max-w-md mx-auto leading-relaxed">
            Detailed round-by-round contest records and rating differentials will be archived here once individual contest events are imported or recorded. Live summary metrics above reflect provider profile data.
          </p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-slate-200 dark:border-white/[0.08] text-slate-400 dark:text-slate-500">
                <th className="py-2 px-3 font-semibold">Contest Name</th>
                <th className="py-2 px-3 font-semibold">Date</th>
                <th className="py-2 px-3 font-semibold text-right">Rank</th>
                <th className="py-2 px-3 font-semibold text-right">Rating Before</th>
                <th className="py-2 px-3 font-semibold text-right">Rating After</th>
                <th className="py-2 px-3 font-semibold text-right">Rating Delta</th>
                <th className="py-2 px-3 font-semibold text-center">Rated</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-white/[0.04]">
              {contests.map((c) => (
                <tr key={c.id} className="hover:bg-slate-50 dark:hover:bg-white/[0.02]">
                  <td className="py-2 px-3 font-medium text-slate-900 dark:text-white">
                    {c.contestName || c.contestCode || 'Contest'}
                  </td>
                  <td className="py-2 px-3 font-mono text-slate-500">
                    {c.contestDate || '—'}
                  </td>
                  <td className="py-2 px-3 text-right font-mono font-semibold text-slate-900 dark:text-white">
                    {c.contestRank ? `#${c.contestRank.toLocaleString()}` : '—'}
                  </td>
                  <td className="py-2 px-3 text-right font-mono text-slate-500">
                    {c.ratingBefore != null ? c.ratingBefore.toFixed(1) : '—'}
                  </td>
                  <td className="py-2 px-3 text-right font-mono font-semibold text-slate-900 dark:text-white">
                    {c.ratingAfter != null ? c.ratingAfter.toFixed(1) : '—'}
                  </td>
                  <td className="py-2 px-3 text-right font-mono">
                    {c.ratingChange != null ? (
                      <span className={c.ratingChange >= 0 ? 'text-emerald-600 font-bold' : 'text-rose-600 font-bold'}>
                        {c.ratingChange > 0 ? `+${c.ratingChange.toFixed(1)}` : c.ratingChange.toFixed(1)}
                      </span>
                    ) : '—'}
                  </td>
                  <td className="py-2 px-3 text-center">
                    <span className={`px-1.5 py-0.5 rounded text-[10px] ${
                      c.rated ? 'bg-emerald-500/10 text-emerald-600' : 'bg-slate-100 dark:bg-white/[0.05] text-slate-400'
                    }`}>
                      {c.rated ? 'Yes' : 'No'}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          {totalPages > 1 && (
            <div className="flex items-center justify-between pt-3 border-t border-slate-100 dark:border-white/[0.04] text-xs">
              <span className="text-slate-500">
                Page {page + 1} of {totalPages}
              </span>
              <div className="flex items-center gap-2">
                <button
                  onClick={() => setPage(page - 1)}
                  disabled={page <= 0}
                  className="px-2 py-1 rounded border border-slate-200 dark:border-white/10 disabled:opacity-40"
                >
                  <ChevronLeft className="w-3.5 h-3.5" />
                </button>
                <button
                  onClick={() => setPage(page + 1)}
                  disabled={page >= totalPages - 1}
                  className="px-2 py-1 rounded border border-slate-200 dark:border-white/10 disabled:opacity-40"
                >
                  <ChevronRight className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
