import React from 'react';
import { Database, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useDashboard } from '../hooks/useDashboard';

export function SampleDataBanner() {
  const { data } = useDashboard();
  const lcProvenance = data?.leetcode?.provenance;
  const isVerified = lcProvenance === 'LIVE' || lcProvenance === 'IMPORTED' || lcProvenance === 'STALE';

  if (isVerified) {
    return (
      <div className="mb-6 p-4 rounded-xl bg-indigo-500/5 dark:bg-indigo-500/[0.08] border border-indigo-500/20 text-slate-800 dark:text-slate-200">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-start gap-3">
            <ShieldCheck className="w-4 h-4 text-indigo-600 dark:text-indigo-400 mt-0.5 shrink-0" />
            <div className="text-xs space-y-0.5">
              <span className="font-semibold text-indigo-700 dark:text-indigo-300 flex items-center gap-1.5">
                <span>Personal Data Connected</span>
                <span className="text-[10px] px-2 py-0.2 rounded-full bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 font-mono">
                  {lcProvenance}
                </span>
              </span>
              <p className="text-slate-600 dark:text-slate-400 leading-relaxed">
                LeetCode metrics reflect verified personal statistics ({data?.leetcode?.username}). GeeksforGeeks and CodeChef metrics are currently demonstration data.
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2 text-xs shrink-0 pl-7 sm:pl-0">
            <Link
              to="/settings"
              className="text-indigo-600 dark:text-indigo-400 hover:underline font-medium"
            >
              Account Settings &rarr;
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="mb-6 p-4 rounded-xl bg-amber-500/5 dark:bg-amber-500/[0.06] border border-amber-500/20 text-slate-800 dark:text-slate-200">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-start gap-3">
          <Database className="w-4 h-4 text-amber-600 dark:text-amber-400 mt-0.5 shrink-0" />
          <div className="text-xs space-y-0.5">
            <span className="font-semibold text-amber-700 dark:text-amber-300">
              Sample Data Demonstration Mode
            </span>
            <p className="text-slate-600 dark:text-slate-400 leading-relaxed">
              All displayed metrics originate from the live Spring Boot REST API (<code className="font-mono text-[11px] bg-amber-500/10 px-1 py-0.5 rounded">/api/dashboard</code>). Connect your personal LeetCode account in Settings to see verified statistics.
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2 text-xs shrink-0 pl-7 sm:pl-0">
          <Link
            to="/settings"
            className="text-amber-700 dark:text-amber-300 hover:underline font-medium"
          >
            Connect LeetCode &rarr;
          </Link>
        </div>
      </div>
    </div>
  );
}
