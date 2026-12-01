import React from 'react';
import { Layers, Globe, Code2, Trophy, Terminal, CheckCircle2 } from 'lucide-react';

export function OverviewMetrics({ data }) {
  if (!data) return null;

  const total = data.totalSolved || 0;
  const verifiedSolved = data.totalVerifiedSolved || 0;
  const sampleSolved = data.totalSampleSolved || 0;
  const hasVerified = Boolean(data.hasVerifiedData);

  const lc = data.leetcode;
  const gfg = data.geeksforgeeks;
  const cc = data.codechef;

  const lcSolved = lc?.solved || 0;
  const gfgSolved = gfg?.solved || 0;
  const ccSolved = cc?.solved || 0;

  const lcProv = lc?.provenance || 'SAMPLE';
  const gfgProv = gfg?.provenance || 'SAMPLE';
  const ccProv = cc?.provenance || 'SAMPLE';

  const isVerifiedProv = (p) => p === 'LIVE' || p === 'IMPORTED' || p === 'STALE';

  // Compute connected platform count accurately
  let connectedCount = 0;
  if (isVerifiedProv(lcProv)) connectedCount++;
  if (isVerifiedProv(gfgProv)) connectedCount++;
  if (isVerifiedProv(ccProv)) connectedCount++;

  // Top platform share: among verified if available, else overall
  let topPlatformName = 'LeetCode';
  let topPlatformSolved = lcSolved;
  let topPlatformTotal = total;
  let topPlatformIcon = <Code2 className="w-4 h-4" />;
  let topPlatformColor = 'text-orange-500';

  if (hasVerified) {
    topPlatformTotal = verifiedSolved;
    if (isVerifiedProv(lcProv) && (!isVerifiedProv(gfgProv) || lcSolved >= gfgSolved) && (!isVerifiedProv(ccProv) || lcSolved >= ccSolved)) {
      topPlatformName = 'LeetCode';
      topPlatformSolved = lcSolved;
      topPlatformColor = 'text-orange-500';
      topPlatformIcon = <Code2 className="w-4 h-4" />;
    } else if (isVerifiedProv(gfgProv) && (!isVerifiedProv(ccProv) || gfgSolved >= ccSolved)) {
      topPlatformName = 'GeeksforGeeks';
      topPlatformSolved = gfgSolved;
      topPlatformColor = 'text-emerald-500';
      topPlatformIcon = <Terminal className="w-4 h-4" />;
    } else if (isVerifiedProv(ccProv)) {
      topPlatformName = 'CodeChef';
      topPlatformSolved = ccSolved;
      topPlatformColor = 'text-amber-500';
      topPlatformIcon = <Trophy className="w-4 h-4" />;
    }
  }

  const topPercent = topPlatformTotal > 0 ? ((topPlatformSolved / topPlatformTotal) * 100).toFixed(1) : 0;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-6">
      {/* 1. Total Solved Card */}
      <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-3">
          <span className="text-xs font-semibold uppercase tracking-wider">
            {hasVerified ? 'Verified Solved' : 'Total Solved'}
          </span>
          <div className={`p-1.5 rounded-lg ${hasVerified ? 'bg-indigo-500/10 text-indigo-600 dark:text-indigo-400' : 'bg-purple-500/10 text-purple-600 dark:text-purple-400'}`}>
            {hasVerified ? <CheckCircle2 className="w-4 h-4" /> : <Layers className="w-4 h-4" />}
          </div>
        </div>
        <div className="flex items-baseline gap-2">
          <span className="text-3xl font-extrabold text-slate-900 dark:text-white font-mono tracking-tight">
            {(hasVerified ? verifiedSolved : total).toLocaleString()}
          </span>
          <span className="text-xs text-slate-500">
            {hasVerified ? 'verified' : 'problems'}
          </span>
        </div>
        <div className="mt-3 flex items-center gap-1.5 text-[11px] text-slate-500 dark:text-slate-400 flex-wrap">
          {hasVerified ? (
            <>
              {isVerifiedProv(lcProv) && <span className="text-orange-500 font-medium">{lcSolved} LC</span>}
              {isVerifiedProv(gfgProv) && (
                <>
                  <span>&bull;</span>
                  <span className="text-emerald-500 font-medium">{gfgSolved} GFG</span>
                </>
              )}
              {isVerifiedProv(ccProv) && (
                <>
                  <span>&bull;</span>
                  <span className="text-amber-600 dark:text-amber-500 font-medium">{ccSolved} CC</span>
                </>
              )}
              {sampleSolved > 0 && (
                <>
                  <span>&bull;</span>
                  <span className="text-slate-400">{sampleSolved} Sample</span>
                </>
              )}
            </>
          ) : (
            <>
              <span className="text-orange-500 font-medium">{lcSolved} LC</span>
              <span>&bull;</span>
              <span className="text-emerald-500 font-medium">{gfgSolved} GFG</span>
              <span>&bull;</span>
              <span className="text-amber-600 dark:text-amber-500 font-medium">{ccSolved} CC</span>
            </>
          )}
        </div>
      </div>

      {/* 2. Connected Platforms Card */}
      <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-3">
          <span className="text-xs font-semibold uppercase tracking-wider">Connected Platforms</span>
          <div className="p-1.5 rounded-lg bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
            <Globe className="w-4 h-4" />
          </div>
        </div>
        <div className="flex items-baseline gap-2">
          <span className="text-3xl font-extrabold text-slate-900 dark:text-white font-mono tracking-tight">
            {connectedCount} / 3
          </span>
          <span className="text-xs text-emerald-600 dark:text-emerald-400 font-medium">
            {connectedCount === 3 ? 'Fully Synced' : `${connectedCount} Connected`}
          </span>
        </div>
        <p className="mt-3 text-[11px] text-slate-500 dark:text-slate-400 truncate">
          LC: <strong className="text-slate-700 dark:text-slate-300 font-mono">{lcProv}</strong> &bull; GFG: <strong className="text-slate-700 dark:text-slate-300 font-mono">{gfgProv}</strong> &bull; CC: <strong className="text-slate-700 dark:text-slate-300 font-mono">{ccProv}</strong>
        </p>
      </div>

      {/* 3. Primary Volume Leader */}
      <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-3">
          <span className="text-xs font-semibold uppercase tracking-wider">Top Share Platform</span>
          <div className="p-1.5 rounded-lg bg-orange-500/10 text-orange-600 dark:text-orange-400">
            {topPlatformIcon}
          </div>
        </div>
        <div className="flex items-baseline gap-2">
          <span className="text-2xl font-bold text-slate-900 dark:text-white tracking-tight">
            {topPlatformName}
          </span>
          <span className={`text-xs ${topPlatformColor} font-mono font-medium`}>
            {topPercent}%
          </span>
        </div>
        <p className="mt-3 text-[11px] text-slate-500 dark:text-slate-400">
          {topPlatformSolved} of {topPlatformTotal} {hasVerified ? 'verified' : 'total'} solved
        </p>
      </div>

      {/* 4. Competitive Standing */}
      <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center justify-between text-slate-500 dark:text-slate-400 mb-3">
          <span className="text-xs font-semibold uppercase tracking-wider">Contest Rating</span>
          <div className="p-1.5 rounded-lg bg-amber-500/10 text-amber-600 dark:text-amber-400">
            <Trophy className="w-4 h-4" />
          </div>
        </div>
        <div className="flex items-baseline gap-2">
          <span className="text-3xl font-extrabold text-amber-600 dark:text-amber-400 font-mono tracking-tight">
            {cc?.rating && cc.rating > 0 ? cc.rating : 'Unrated'}
          </span>
          <span className="text-xs px-1.5 py-0.5 rounded bg-amber-500/15 text-amber-700 dark:text-amber-300 font-medium">
            {cc?.stars || (cc?.rating && cc.rating > 0 ? '1★' : 'No Stars')}
          </span>
        </div>
        <p className="mt-3 text-[11px] text-slate-500 dark:text-slate-400">
          CodeChef {cc?.division || (cc?.rating && cc.rating > 0 ? 'Div 4' : 'Unassigned')} &bull; {cc?.globalRank ? `#${cc.globalRank.toLocaleString()}` : 'Unranked'}
        </p>
      </div>
    </div>
  );
}
