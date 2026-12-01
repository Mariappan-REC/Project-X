import React from 'react';

export function StatusCard({ icon: Icon, title, description, status = 'ready' }) {
  const statusColors = {
    ready: 'text-emerald-400 bg-emerald-500/10 border-emerald-500/20',
    pending: 'text-amber-400 bg-amber-500/10 border-amber-500/20',
  };

  return (
    <div className="flex items-start gap-4 p-4 rounded-xl bg-slate-900/60 border border-slate-800 backdrop-blur transition-all hover:border-slate-700">
      <div className={`p-2.5 rounded-lg border ${statusColors[status] || statusColors.ready}`}>
        <Icon className="w-5 h-5" />
      </div>
      <div>
        <h4 className="font-medium text-slate-200">{title}</h4>
        <p className="text-sm text-slate-400 mt-0.5">{description}</p>
      </div>
    </div>
  );
}
