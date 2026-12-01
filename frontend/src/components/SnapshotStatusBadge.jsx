import React from 'react';
import {
  CheckCircle2,
  Clock,
  AlertTriangle,
  ShieldAlert,
  HardDrive,
  MinusCircle,
  UserX,
  XCircle,
  HelpCircle,
} from 'lucide-react';

const STATUS_CONFIGS = {
  CAPTURED: {
    label: 'Captured',
    icon: CheckCircle2,
    badgeClasses: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border-emerald-500/25',
    iconClasses: 'text-emerald-500',
    description: "Today's daily historical snapshot has been captured and persisted to MySQL.",
  },
  PENDING: {
    label: 'Pending Capture',
    icon: Clock,
    badgeClasses: 'bg-sky-500/10 text-sky-700 dark:text-sky-400 border-sky-500/25',
    iconClasses: 'text-sky-500',
    description: "Today's snapshot is scheduled and awaiting collection at preferred time or interval.",
  },
  RETRY_WAITING: {
    label: 'Retry Waiting',
    icon: AlertTriangle,
    badgeClasses: 'bg-amber-500/10 text-amber-700 dark:text-amber-400 border-amber-500/25',
    iconClasses: 'text-amber-500',
    description: 'Transient sync failure. Currently awaiting scheduled exponential backoff retry.',
  },
  COOLDOWN: {
    label: 'Rate-Limit Cooldown',
    icon: ShieldAlert,
    badgeClasses: 'bg-purple-500/10 text-purple-700 dark:text-purple-400 border-purple-500/25',
    iconClasses: 'text-purple-500',
    description: 'Platform provider is in rate-limit cooldown (HTTP 429). Automated requests deferred.',
  },
  PERSISTENCE_PENDING: {
    label: 'Persistence Pending',
    icon: HardDrive,
    badgeClasses: 'bg-orange-500/10 text-orange-700 dark:text-orange-400 border-orange-500/25',
    iconClasses: 'text-orange-500',
    description: 'Snapshot observation recorded in durable recovery queue, awaiting MySQL commit.',
  },
  DISABLED: {
    label: 'Disabled',
    icon: MinusCircle,
    badgeClasses: 'bg-slate-500/10 text-slate-600 dark:text-slate-400 border-slate-500/25',
    iconClasses: 'text-slate-400',
    description: 'Daily historical snapshot collection or platform scheduling is disabled in settings.',
  },
  NOT_CONFIGURED: {
    label: 'Not Configured',
    icon: UserX,
    badgeClasses: 'bg-zinc-500/10 text-zinc-600 dark:text-zinc-400 border-zinc-500/25',
    iconClasses: 'text-zinc-400',
    description: 'Platform username or profile handle has not been configured in workspace settings.',
  },
  UNAVAILABLE: {
    label: 'Unavailable',
    icon: XCircle,
    badgeClasses: 'bg-rose-500/10 text-rose-700 dark:text-rose-400 border-rose-500/25',
    iconClasses: 'text-rose-500',
    description: 'Platform is unavailable due to an invalid handle, auth error, or exhausted retries.',
  },
};

/**
 * Renders an accessible, status-aware badge for all 8 backend snapshot coverage states.
 * @param {string} status - One of the 8 status states
 * @param {string} [customLabel] - Optional custom label override
 * @param {string} [className] - Optional extra class names
 */
export function SnapshotStatusBadge({ status, customLabel, className = '' }) {
  const normStatus = (status || '').toUpperCase();
  const config = STATUS_CONFIGS[normStatus] || {
    label: normStatus || 'Unknown',
    icon: HelpCircle,
    badgeClasses: 'bg-slate-500/10 text-slate-600 dark:text-slate-400 border-slate-500/25',
    iconClasses: 'text-slate-400',
    description: 'Status unavailable or unclassified.',
  };

  const Icon = config.icon;

  return (
    <span
      title={config.description}
      className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium border transition-colors ${config.badgeClasses} ${className}`}
    >
      <Icon className={`w-3.5 h-3.5 shrink-0 ${config.iconClasses}`} />
      <span>{customLabel || config.label}</span>
    </span>
  );
}
