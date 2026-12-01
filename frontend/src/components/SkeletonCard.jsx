import React from 'react';

export function SkeletonCard() {
  return (
    <div className="p-6 rounded-2xl bg-slate-900/60 border border-slate-800/80 backdrop-blur animate-pulse">
      <div className="flex items-center justify-between mb-6">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-xl bg-slate-800" />
          <div className="space-y-1.5">
            <div className="w-24 h-4 bg-slate-800 rounded" />
            <div className="w-16 h-3 bg-slate-800/60 rounded" />
          </div>
        </div>
        <div className="w-20 h-6 bg-slate-800/70 rounded-full" />
      </div>

      <div className="mb-6 p-4 rounded-xl bg-slate-950/40 border border-slate-800/40">
        <div className="w-20 h-3 bg-slate-800/60 rounded mb-2" />
        <div className="w-16 h-7 bg-slate-800 rounded" />
      </div>

      <div className="grid grid-cols-2 gap-3 pt-2">
        <div className="p-3 rounded-lg bg-slate-800/30 border border-slate-800/40 space-y-2">
          <div className="w-14 h-3 bg-slate-800/60 rounded" />
          <div className="w-10 h-5 bg-slate-800 rounded" />
        </div>
        <div className="p-3 rounded-lg bg-slate-800/30 border border-slate-800/40 space-y-2">
          <div className="w-14 h-3 bg-slate-800/60 rounded" />
          <div className="w-10 h-5 bg-slate-800 rounded" />
        </div>
      </div>
    </div>
  );
}
