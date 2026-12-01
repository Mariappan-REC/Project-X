import React from 'react';
import { CheckCircle2, Database, AlertTriangle, Clock, HelpCircle } from 'lucide-react';

export function ProvenanceBadge({ provenance, className = '' }) {
  const prov = (provenance || 'SAMPLE').toUpperCase();

  switch (prov) {
    case 'LIVE':
      return (
        <span
          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20 ${className}`}
          title="Direct live synchronization with LeetCode GraphQL API"
        >
          <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse" />
          <span>Live Sync</span>
        </span>
      );

    case 'IMPORTED':
      return (
        <span
          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 border border-indigo-500/20 ${className}`}
          title="Personal statistics verified and imported by user"
        >
          <CheckCircle2 className="w-3 h-3 text-indigo-500" />
          <span>Verified Import</span>
        </span>
      );

    case 'STALE':
      return (
        <span
          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-amber-500/10 text-amber-700 dark:text-amber-400 border border-amber-500/25 ${className}`}
          title="Cached or stale statistics from previous synchronization"
        >
          <Clock className="w-3 h-3 text-amber-500" />
          <span>Cached / Stale</span>
        </span>
      );

    case 'UNAVAILABLE':
      return (
        <span
          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20 ${className}`}
          title="Live endpoint unavailable or rate limited"
        >
          <AlertTriangle className="w-3 h-3 text-rose-500" />
          <span>Unavailable</span>
        </span>
      );

    case 'NOT_CONFIGURED':
      return (
        <span
          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-slate-500/10 text-slate-600 dark:text-slate-400 border border-slate-500/20 ${className}`}
          title="No profile configured"
        >
          <HelpCircle className="w-3 h-3 text-slate-400" />
          <span>Not Configured</span>
        </span>
      );

    case 'SAMPLE':
    default:
      return (
        <span
          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-amber-500/10 text-amber-700 dark:text-amber-400 border border-amber-500/20 ${className}`}
          title="Demonstration sample data"
        >
          <Database className="w-3 h-3 text-amber-500" />
          <span>Sample Mode</span>
        </span>
      );
  }
}
