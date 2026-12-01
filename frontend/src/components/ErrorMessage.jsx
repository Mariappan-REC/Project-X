import React from 'react';
import { RefreshCcw, ServerOff } from 'lucide-react';
import { API_BASE_URL } from '../services/api';

export function ErrorMessage({ message, onRetry }) {
  return (
    <div className="p-6 rounded-2xl bg-rose-950/20 border border-rose-900/40 text-slate-200 mb-8 backdrop-blur">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-start gap-4">
          <div className="p-2.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-400 mt-0.5">
            <ServerOff className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="font-semibold text-rose-300">Backend Communication Error</h3>
              <span className="text-xs px-2 py-0.5 rounded bg-rose-500/20 text-rose-300 font-mono">
                Port 8080
              </span>
            </div>
            <p className="text-sm text-slate-300 mt-1 leading-relaxed">
              {message || 'Unable to reach the Spring Boot backend server.'}
            </p>
            <p className="text-xs text-slate-400 mt-2">
              Target endpoint: <code className="bg-slate-900/60 px-1.5 py-0.5 rounded border border-slate-800 text-slate-300">{API_BASE_URL}/api/dashboard</code>
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={onRetry}
          className="inline-flex items-center justify-center gap-2 px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-500 text-white text-sm font-medium transition-all shadow-sm active:scale-95 shrink-0"
        >
          <RefreshCcw className="w-4 h-4" />
          <span>Retry Connection</span>
        </button>
      </div>
    </div>
  );
}
