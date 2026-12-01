import React from 'react';
import { 
  Code2, 
  Terminal, 
  Trophy, 
  Star, 
  User, 
  ExternalLink, 
  ArrowUpRight
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { ProvenanceBadge } from './ProvenanceBadge';

export function LeetCodeCard({ data }) {
  if (!data) return null;

  return (
    <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs hover:border-orange-500/40 transition-all flex flex-col justify-between group">
      <div>
        {/* Header */}
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-lg bg-orange-500/10 border border-orange-500/25 flex items-center justify-center text-orange-600 dark:text-orange-400">
              <Code2 className="w-4 h-4" />
            </div>
            <div>
              <h3 className="font-semibold text-slate-900 dark:text-white text-sm">LeetCode</h3>
              <div className="flex items-center gap-1 text-[11px] text-slate-500 dark:text-slate-400">
                <User className="w-3 h-3" />
                <span>{data.username}</span>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-1.5 flex-wrap justify-end">
            <ProvenanceBadge provenance={data.provenance} />
            <span className="text-[11px] px-2 py-0.5 rounded-full bg-orange-500/10 text-orange-700 dark:text-orange-400 font-mono font-medium border border-orange-500/20">
              #{data.ranking?.toLocaleString() || 'N/A'}
            </span>
          </div>
        </div>

        {/* Big Number */}
        <div className="mb-4 p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-100 dark:border-white/[0.04] flex items-center justify-between">
          <div>
            <span className="text-[10px] text-slate-400 uppercase tracking-wider block font-semibold">
              Problems Solved
            </span>
            <span className="text-3xl font-extrabold text-slate-900 dark:text-white font-mono mt-0.5 block tracking-tight">
              {data.solved ?? 0}
            </span>
          </div>
          {data.acceptanceRate != null && (
            <div className="text-right">
              <span className="text-[10px] text-slate-400 uppercase tracking-wider block font-semibold">
                Acceptance Rate
              </span>
              <span className="text-xl font-bold text-purple-600 dark:text-purple-400 font-mono mt-0.5 block">
                {data.acceptanceRate.toFixed(2)}%
              </span>
            </div>
          )}
        </div>

        {/* Breakdown */}
        <div className="space-y-1.5 mb-4">
          <span className="text-[10px] text-slate-400 uppercase tracking-wider font-semibold block">
            Complexity Tiers
          </span>
          <div className="grid grid-cols-3 gap-2">
            <div className="p-2 rounded-lg bg-emerald-500/5 dark:bg-emerald-500/[0.08] border border-emerald-500/20 text-center">
              <span className="text-[10px] text-emerald-600 dark:text-emerald-400 font-medium block">Easy</span>
              <span className="text-sm font-bold text-slate-800 dark:text-slate-100 font-mono mt-0.5 block">
                {data.easySolved ?? 0}
              </span>
            </div>
            <div className="p-2 rounded-lg bg-amber-500/5 dark:bg-amber-500/[0.08] border border-amber-500/20 text-center">
              <span className="text-[10px] text-amber-600 dark:text-amber-400 font-medium block">Medium</span>
              <span className="text-sm font-bold text-slate-800 dark:text-slate-100 font-mono mt-0.5 block">
                {data.mediumSolved ?? 0}
              </span>
            </div>
            <div className="p-2 rounded-lg bg-rose-500/5 dark:bg-rose-500/[0.08] border border-rose-500/20 text-center">
              <span className="text-[10px] text-rose-600 dark:text-rose-400 font-medium block">Hard</span>
              <span className="text-sm font-bold text-slate-800 dark:text-slate-100 font-mono mt-0.5 block">
                {data.hardSolved ?? 0}
              </span>
            </div>
          </div>
        </div>
      </div>

      {/* Action Footer */}
      <div className="pt-3 border-t border-slate-100 dark:border-white/[0.06] flex items-center justify-between text-xs">
        <Link
          to="/leetcode"
          className="text-purple-600 dark:text-purple-400 hover:text-purple-700 dark:hover:text-purple-300 font-medium flex items-center gap-1"
        >
          <span>Deep Dive</span>
          <ArrowUpRight className="w-3.5 h-3.5" />
        </Link>

        <a
          href="https://leetcode.com"
          target="_blank"
          rel="noopener noreferrer"
          className="text-slate-500 hover:text-slate-800 dark:hover:text-slate-300 flex items-center gap-1 transition-colors"
        >
          <span>leetcode.com</span>
          <ExternalLink className="w-3 h-3" />
        </a>
      </div>
    </div>
  );
}

export function GeeksForGeeksCard({ data }) {
  if (!data) return null;

  return (
    <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs hover:border-emerald-500/40 transition-all flex flex-col justify-between group">
      <div>
        {/* Header */}
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-lg bg-emerald-500/10 border border-emerald-500/25 flex items-center justify-center text-emerald-600 dark:text-emerald-400">
              <Terminal className="w-4 h-4" />
            </div>
            <div>
              <h3 className="font-semibold text-slate-900 dark:text-white text-sm">GeeksforGeeks</h3>
              <div className="flex items-center gap-1 text-[11px] text-slate-500 dark:text-slate-400">
                <User className="w-3 h-3" />
                <span>{data.username}</span>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-1.5 flex-wrap justify-end">
            <ProvenanceBadge provenance={data.provenance} />
            {data.instituteRank && (
              <span className="text-[11px] px-2 py-0.5 rounded-full bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 font-mono font-medium border border-emerald-500/20">
                #{data.instituteRank}
              </span>
            )}
          </div>
        </div>

        {/* Big Number */}
        <div className="mb-4 p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-100 dark:border-white/[0.04] flex items-center justify-between">
          <div>
            <span className="text-[10px] text-slate-400 uppercase tracking-wider block font-semibold">
              Problems Solved
            </span>
            <span className="text-3xl font-extrabold text-slate-900 dark:text-white font-mono mt-0.5 block tracking-tight">
              {data.solved ?? 0}
            </span>
          </div>
          <div className="text-right">
            <span className="text-[10px] text-slate-400 uppercase tracking-wider block font-semibold">
              Coding Score
            </span>
            <span className="text-xl font-bold text-emerald-600 dark:text-emerald-400 font-mono mt-0.5 block">
              {data.score != null ? data.score.toLocaleString() : 'N/A'}
            </span>
          </div>
        </div>

        {/* Breakdown / Tiers */}
        <div className="space-y-1.5 mb-4">
          <span className="text-[10px] text-slate-400 uppercase tracking-wider font-semibold block">
            Complexity Tiers
          </span>
          <div className="grid grid-cols-5 gap-1.5 text-center">
            <div className="p-1.5 rounded-lg bg-sky-500/5 border border-sky-500/20">
              <span className="text-[9px] text-sky-600 dark:text-sky-400 font-medium block">School</span>
              <span className="text-xs font-bold text-slate-800 dark:text-slate-100 font-mono block">
                {data.schoolSolved ?? data.school ?? 0}
              </span>
            </div>
            <div className="p-1.5 rounded-lg bg-teal-500/5 border border-teal-500/20">
              <span className="text-[9px] text-teal-600 dark:text-teal-400 font-medium block">Basic</span>
              <span className="text-xs font-bold text-slate-800 dark:text-slate-100 font-mono block">
                {data.basicSolved ?? data.basic ?? 0}
              </span>
            </div>
            <div className="p-1.5 rounded-lg bg-emerald-500/5 border border-emerald-500/20">
              <span className="text-[9px] text-emerald-600 dark:text-emerald-400 font-medium block">Easy</span>
              <span className="text-xs font-bold text-slate-800 dark:text-slate-100 font-mono block">
                {data.easySolved ?? data.easy ?? 0}
              </span>
            </div>
            <div className="p-1.5 rounded-lg bg-amber-500/5 border border-amber-500/20">
              <span className="text-[9px] text-amber-600 dark:text-amber-400 font-medium block">Med</span>
              <span className="text-xs font-bold text-slate-800 dark:text-slate-100 font-mono block">
                {data.mediumSolved ?? data.medium ?? 0}
              </span>
            </div>
            <div className="p-1.5 rounded-lg bg-rose-500/5 border border-rose-500/20">
              <span className="text-[9px] text-rose-600 dark:text-rose-400 font-medium block">Hard</span>
              <span className="text-xs font-bold text-slate-800 dark:text-slate-100 font-mono block">
                {data.hardSolved ?? data.hard ?? 0}
              </span>
            </div>
          </div>
        </div>
      </div>

      {/* Action Footer */}
      <div className="pt-3 border-t border-slate-100 dark:border-white/[0.06] flex items-center justify-between text-xs">
        <Link
          to="/geeksforgeeks"
          className="text-purple-600 dark:text-purple-400 hover:text-purple-700 dark:hover:text-purple-300 font-medium flex items-center gap-1"
        >
          <span>Deep Dive</span>
          <ArrowUpRight className="w-3.5 h-3.5" />
        </Link>

        <a
          href={data.profileUrl || `https://www.geeksforgeeks.org/user/${data.username || ''}/`}
          target="_blank"
          rel="noopener noreferrer"
          className="text-slate-500 hover:text-slate-800 dark:hover:text-slate-300 flex items-center gap-1 transition-colors"
        >
          <span>geeksforgeeks.org</span>
          <ExternalLink className="w-3 h-3" />
        </a>
      </div>
    </div>
  );
}

export function CodeChefCard({ data }) {
  if (!data) return null;

  return (
    <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs hover:border-amber-600/40 transition-all flex flex-col justify-between group">
      <div>
        {/* Header */}
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-lg bg-amber-600/10 border border-amber-600/25 flex items-center justify-center text-amber-700 dark:text-amber-500">
              <Trophy className="w-4 h-4" />
            </div>
            <div>
              <h3 className="font-semibold text-slate-900 dark:text-white text-sm">CodeChef</h3>
              <div className="flex items-center gap-1 text-[11px] text-slate-500 dark:text-slate-400">
                <User className="w-3 h-3" />
                <span>{data.username}</span>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-1.5 flex-wrap justify-end">
            <ProvenanceBadge provenance={data.provenance} />
            {data.stars ? (
              <span className="text-[11px] px-2 py-0.5 rounded-full bg-amber-600/10 text-amber-700 dark:text-amber-400 font-mono font-medium border border-amber-600/20 flex items-center gap-1">
                <Star className="w-3 h-3 fill-amber-500 text-amber-500" />
                <span>{data.stars}</span>
              </span>
            ) : (
              <span className="text-[11px] px-2 py-0.5 rounded-full bg-slate-100 dark:bg-white/[0.06] text-slate-500 dark:text-slate-400 font-mono font-medium">
                Unrated
              </span>
            )}
          </div>
        </div>

        {/* Big Number */}
        <div className="mb-4 p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-100 dark:border-white/[0.04] flex items-center justify-between">
          <div>
            <span className="text-[10px] text-slate-400 uppercase tracking-wider block font-semibold">
              Problems Solved
            </span>
            <span className="text-3xl font-extrabold text-slate-900 dark:text-white font-mono mt-0.5 block tracking-tight">
              {data.solved ?? 0}
            </span>
          </div>
          <div className="text-right">
            <span className="text-[10px] text-slate-400 uppercase tracking-wider block font-semibold">
              Division & Tier
            </span>
            <span className="text-xl font-bold text-amber-700 dark:text-amber-500 font-mono mt-0.5 block">
              {data.division || (data.rating && data.rating > 0 ? 'Div 4' : 'Unassigned')}
            </span>
          </div>
        </div>

        {/* Metrics Grid */}
        <div className="space-y-1.5 mb-4">
          <span className="text-[10px] text-slate-400 uppercase tracking-wider font-semibold block">
            Competitive Standing
          </span>
          <div className="grid grid-cols-2 gap-2">
            <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-100 dark:border-white/[0.04]">
              <span className="text-[10px] text-slate-400 block font-medium">Contest Rating</span>
              <span className="text-base font-bold text-amber-700 dark:text-amber-500 font-mono mt-0.5 block">
                {data.rating && data.rating > 0 ? data.rating : 'Unrated'}
              </span>
            </div>
            <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-100 dark:border-white/[0.04]">
              <span className="text-[10px] text-slate-400 block font-medium">Global Rank</span>
              <span className="text-base font-bold text-slate-800 dark:text-slate-100 font-mono mt-0.5 block">
                {data.globalRank ? `#${data.globalRank.toLocaleString()}` : 'Unranked'}
              </span>
            </div>
          </div>
        </div>
      </div>

      {/* Action Footer */}
      <div className="pt-3 border-t border-slate-100 dark:border-white/[0.06] flex items-center justify-between text-xs">
        <Link
          to="/codechef"
          className="text-purple-600 dark:text-purple-400 hover:text-purple-700 dark:hover:text-purple-300 font-medium flex items-center gap-1"
        >
          <span>Deep Dive</span>
          <ArrowUpRight className="w-3.5 h-3.5" />
        </Link>

        <a
          href={data.profileUrl || `https://www.codechef.com/users/${data.username || ''}`}
          target="_blank"
          rel="noopener noreferrer"
          className="text-slate-500 hover:text-slate-800 dark:hover:text-slate-300 flex items-center gap-1 transition-colors"
        >
          <span>codechef.com</span>
          <ExternalLink className="w-3 h-3" />
        </a>
      </div>
    </div>
  );
}
