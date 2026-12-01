import React from 'react';
import { RefreshCw, Radio, Database, Clock } from 'lucide-react';

export function TotalSolvedBanner({
  totalSolved,
  lastFetched,
  connectionStatus,
  loading,
  onRefresh,
}) {
  const isConnected = connectionStatus === 'connected';

  const formatTime = (date) => {
    if (!date) return 'Never';
    return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  };

  return (
    <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-slate-900 via-slate-900/95 to-slate-950 border border-slate-800 p-6 sm:p-8 shadow-2xl mb-8">
      <div className="absolute top-0 right-0 -mt-10 -mr-10 w-80 h-80 bg-indigo-500/10 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute bottom-0 left-0 -mb-10 -ml-10 w-80 h-80 bg-emerald-500/10 rounded-full blur-3xl pointer-events-none" />

      <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-6">
        <div>
          <div className="flex flex-wrap items-center gap-2.5 mb-3">
            <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-amber-500/10 border border-amber-500/30 text-amber-300">
              <Database className="w-3.5 h-3.5" />
              Sample Data Mode
            </span>

            <span
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium ${
                isConnected
                  ? 'bg-emerald-500/10 border border-emerald-500/30 text-emerald-400'
                  : 'bg-rose-500/10 border border-rose-500/30 text-rose-400'
              }`}
            >
              <Radio className={`w-3.5 h-3.5 ${isConnected ? 'animate-pulse' : ''}`} />
              {isConnected ? 'Backend Connected' : 'Disconnected'}
            </span>

            {lastFetched && (
              <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs text-slate-400 bg-slate-800/60 border border-slate-700/50">
                <Clock className="w-3.5 h-3.5 text-slate-400" />
                Updated: {formatTime(lastFetched)}
              </span>
            )}
          </div>

          <h2 className="text-sm font-medium text-slate-400 uppercase tracking-wider">
            Consolidated Platform Progress
          </h2>
          <div className="flex items-baseline gap-3 mt-1">
            <span className="text-4xl sm:text-5xl font-extrabold tracking-tight text-white font-mono">
              {loading && totalSolved === undefined ? '...' : (totalSolved ?? 0)}
            </span>
            <span className="text-sm text-slate-400">Total Problems Solved</span>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={onRefresh}
            disabled={loading}
            className={`inline-flex items-center gap-2 px-4 py-2.5 rounded-xl text-sm font-medium transition-all shadow-sm ${
              loading
                ? 'bg-slate-800/60 text-slate-400 cursor-not-allowed border border-slate-800'
                : 'bg-indigo-600 hover:bg-indigo-500 text-white shadow-indigo-500/20 hover:shadow-indigo-500/30 border border-indigo-500 active:scale-95'
            }`}
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
            <span>{loading ? 'Refreshing...' : 'Refresh Data'}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
