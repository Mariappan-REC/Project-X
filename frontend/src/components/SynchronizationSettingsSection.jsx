import React from 'react';
import {
  RefreshCw,
  Clock,
  Calendar,
  CheckCircle2,
  AlertCircle,
  AlertTriangle,
  Code2,
  Terminal,
  Trophy,
  Save,
  RotateCcw,
  Sliders,
  Shield,
  ShieldAlert,
  Info,
  Check,
  ChevronDown
} from 'lucide-react';
import { useSyncSettings } from '../hooks/useSyncSettings';
import { SnapshotStatusBadge } from './SnapshotStatusBadge';

const PLATFORM_CONFIG = {
  LEETCODE: {
    displayName: 'LeetCode',
    icon: Code2,
    badgeClasses: 'bg-orange-500/10 text-orange-600 dark:text-orange-400 border-orange-500/25',
    accentColor: 'text-orange-500',
    btnBg: 'hover:bg-orange-600 text-orange-600 hover:text-white',
  },
  GEEKSFORGEEKS: {
    displayName: 'GeeksforGeeks',
    icon: Terminal,
    badgeClasses: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/25',
    accentColor: 'text-emerald-500',
    btnBg: 'hover:bg-emerald-600 text-emerald-600 hover:text-white',
  },
  CODECHEF: {
    displayName: 'CodeChef',
    icon: Trophy,
    badgeClasses: 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/25',
    accentColor: 'text-amber-500',
    btnBg: 'hover:bg-amber-600 text-amber-600 hover:text-white',
  },
};

const INTERVAL_OPTIONS = [
  { value: 30, label: 'Every 30 minutes' },
  { value: 60, label: 'Every 1 hour (60m)' },
  { value: 120, label: 'Every 2 hours (120m)' },
  { value: 240, label: 'Every 4 hours (240m)' },
  { value: 360, label: 'Every 6 hours (360m)' },
  { value: 720, label: 'Every 12 hours (720m)' },
  { value: 1440, label: 'Every 24 hours (1440m)' },
];

export function SynchronizationSettingsSection({ onSettingsSaved }) {
  const {
    formSettings,
    syncStatus,
    snapshotStatus,
    loading,
    saving,
    syncingMap,
    error,
    saveError,
    saveSuccess,
    syncFeedback,
    hasUnsavedChanges,
    setGlobalEnabled,
    updateDailySnapshotPolicy,
    updatePlatformSchedule,
    resetFormEdits,
    saveSettings,
    triggerManualSync,
    refreshTelemetry,
  } = useSyncSettings();

  const handleSave = async (e) => {
    e.preventDefault();
    const success = await saveSettings();
    if (success && onSettingsSaved) {
      onSettingsSaved();
    }
  };

  const isSyncingAll = Boolean(syncingMap['ALL']);
  const isOverallSyncing = syncStatus?.overallStatus === 'SYNCING';

  return (
    <div className="space-y-6">
      {/* 1. Header & Live Telemetry Bar */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-lg bg-purple-500/10 text-purple-600 dark:text-purple-400">
              <Sliders className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-base font-bold text-slate-900 dark:text-white">
                  Automatic Synchronization &amp; Historical Snapshots
                </h3>
                <span
                  className={`px-2.5 py-0.5 rounded-full text-[11px] font-semibold border ${
                    formSettings.globalEnabled
                      ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/25'
                      : 'bg-slate-500/10 text-slate-600 dark:text-slate-400 border-slate-500/25'
                  }`}
                >
                  {formSettings.globalEnabled ? 'Scheduler Active' : 'Scheduler Disabled'}
                </span>
              </div>
              <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                Centralized background synchronization, exponential backoff, rate-limit cooldowns, and daily snapshot automation
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => refreshTelemetry()}
              disabled={loading}
              title="Refresh live synchronization and snapshot telemetry"
              className="p-2 rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-300 text-xs font-medium transition-colors"
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin text-purple-500' : ''}`} />
            </button>

            <button
              type="button"
              onClick={() => triggerManualSync('ALL')}
              disabled={isSyncingAll || isOverallSyncing}
              className="px-3.5 py-2 rounded-lg bg-purple-600 hover:bg-purple-500 text-white font-semibold text-xs transition-colors shadow-xs flex items-center gap-2 disabled:opacity-60 cursor-pointer"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isSyncingAll || isOverallSyncing ? 'animate-spin' : ''}`} />
              <span>{isSyncingAll || isOverallSyncing ? 'Synchronizing All...' : 'Sync All Platforms'}</span>
            </button>
          </div>
        </div>

        {/* Live Telemetry Chips */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5 pt-3 border-t border-slate-200/80 dark:border-white/[0.04]">
          <div className="p-2.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/60 dark:border-white/[0.04]">
            <span className="text-[10px] text-slate-500 dark:text-slate-400 block font-medium">Coordinator Status</span>
            <div className="flex items-center gap-1.5 mt-0.5">
              <span
                className={`w-2 h-2 rounded-full ${
                  isOverallSyncing ? 'bg-purple-500 animate-pulse' : 'bg-emerald-500'
                }`}
              />
              <span className="text-xs font-semibold text-slate-900 dark:text-white font-mono">
                {syncStatus?.overallStatus || 'IDLE'}
              </span>
            </div>
          </div>

          <div className="p-2.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/60 dark:border-white/[0.04]">
            <span className="text-[10px] text-slate-500 dark:text-slate-400 block font-medium">Current IST Date</span>
            <span className="text-xs font-semibold text-slate-900 dark:text-white font-mono mt-0.5 block truncate">
              {snapshotStatus?.currentIstDate || '2026-11-29'} (IST)
            </span>
          </div>

          <div className="p-2.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/60 dark:border-white/[0.04]">
            <span className="text-[10px] text-slate-500 dark:text-slate-400 block font-medium">Single-Flight Locks</span>
            <span className="text-xs font-semibold text-slate-900 dark:text-white font-mono mt-0.5 block">
              {syncStatus?.activeLocks?.length > 0
                ? syncStatus.activeLocks.join(', ')
                : 'None Active (Safe)'}
            </span>
          </div>

          <div className="p-2.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/60 dark:border-white/[0.04]">
            <span className="text-[10px] text-slate-500 dark:text-slate-400 block font-medium">Durable Recovery Queue</span>
            <span className="text-xs font-semibold text-slate-900 dark:text-white font-mono mt-0.5 block">
              {syncStatus?.pendingRecoveryCount ?? 0} Pending
            </span>
          </div>
        </div>
      </div>

      {/* Global Alerts & Feedback */}
      {saveSuccess && (
        <div className="p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-700 dark:text-emerald-400 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{saveSuccess}</span>
        </div>
      )}

      {saveError && (
        <div className="p-3.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-700 dark:text-rose-400 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{saveError}</span>
        </div>
      )}

      {error && (
        <div className="p-3.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-700 dark:text-rose-400 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {syncFeedback['ALL'] && (
        <div
          className={`p-3.5 rounded-xl border text-xs flex items-center gap-2 ${
            syncFeedback['ALL'].type === 'success'
              ? 'bg-emerald-500/10 border-emerald-500/20 text-emerald-700 dark:text-emerald-400'
              : syncFeedback['ALL'].type === 'error'
              ? 'bg-rose-500/10 border-rose-500/20 text-rose-700 dark:text-rose-400'
              : 'bg-sky-500/10 border-sky-500/20 text-sky-700 dark:text-sky-400'
          }`}
        >
          <Info className="w-4 h-4 shrink-0" />
          <span>{syncFeedback['ALL'].message}</span>
        </div>
      )}

      {/* Section A: Global Automatic Synchronization Master Switch */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
        <div className="flex items-center justify-between gap-4">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <h4 className="text-sm font-semibold text-slate-900 dark:text-white">
                Global Automatic Synchronization
              </h4>
              <span
                className={`text-[10px] font-semibold px-2 py-0.5 rounded-md ${
                  formSettings.globalEnabled
                    ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300'
                    : 'bg-slate-200 dark:bg-slate-800 text-slate-600 dark:text-slate-400'
                }`}
              >
                {formSettings.globalEnabled ? 'AUTOMATION ENABLED' : 'AUTOMATION SUSPENDED'}
              </span>
            </div>
            <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed max-w-2xl">
              When enabled, Project X’s centralized background scheduler polls active platforms and executes interval synchronizations
              and daily snapshots. When disabled, all background scheduling is suspended, saving system resources and avoiding unnecessary upstream API queries. Manual synchronization remains fully available.
            </p>
          </div>

          <label className="relative inline-flex items-center cursor-pointer shrink-0">
            <input
              type="checkbox"
              checked={formSettings.globalEnabled}
              onChange={(e) => setGlobalEnabled(e.target.checked)}
              className="sr-only peer"
            />
            <div className="w-11 h-6 bg-slate-200 peer-focus:outline-hidden rounded-full peer dark:bg-slate-700 peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-purple-600"></div>
          </label>
        </div>
      </div>

      {/* Section B: Daily Historical Snapshot Settings & Live Coverage */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-lg bg-sky-500/10 text-sky-600 dark:text-sky-400">
              <Calendar className="w-5 h-5" />
            </div>
            <div>
              <h4 className="text-sm font-semibold text-slate-900 dark:text-white">
                Daily Historical Snapshot Collection
              </h4>
              <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                Automated daily record capture ensuring gap-free historical trajectory and analytics
              </p>
            </div>
          </div>

          <label className="relative inline-flex items-center cursor-pointer shrink-0">
            <input
              type="checkbox"
              checked={formSettings.dailySnapshotPolicy?.enabled || false}
              onChange={(e) => updateDailySnapshotPolicy({ enabled: e.target.checked })}
              className="sr-only peer"
            />
            <div className="w-11 h-6 bg-slate-200 peer-focus:outline-hidden rounded-full peer dark:bg-slate-700 peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-sky-600"></div>
          </label>
        </div>

        {/* Snapshot Time & Timezone Controls */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
          <div className="space-y-1.5">
            <label htmlFor="preferred-snapshot-time" className="text-xs font-semibold text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
              <Clock className="w-3.5 h-3.5 text-slate-400" />
              <span>Preferred Collection Time (HH:mm)</span>
            </label>
            <div className="flex items-center gap-2">
              <input
                id="preferred-snapshot-time"
                type="text"
                pattern="^([01]\d|2[0-3]):([0-5]\d)$"
                value={formSettings.dailySnapshotPolicy?.preferredTime || '20:00'}
                onChange={(e) => updateDailySnapshotPolicy({ preferredTime: e.target.value })}
                placeholder="20:00"
                className="w-32 px-3 py-2 text-xs font-mono rounded-lg bg-white dark:bg-black/30 border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white focus:outline-hidden focus:border-sky-500"
              />
              <div className="flex items-center gap-1">
                {['18:00', '20:00', '22:00', '23:30'].map((preset) => (
                  <button
                    key={preset}
                    type="button"
                    onClick={() => updateDailySnapshotPolicy({ preferredTime: preset })}
                    className={`px-2 py-1 text-[11px] rounded-md font-mono border transition-colors ${
                      formSettings.dailySnapshotPolicy?.preferredTime === preset
                        ? 'bg-sky-500/15 text-sky-600 dark:text-sky-300 border-sky-500/30 font-semibold'
                        : 'bg-white dark:bg-black/20 text-slate-600 dark:text-slate-400 border-slate-200/80 dark:border-white/[0.04] hover:bg-slate-100 dark:hover:bg-slate-800'
                    }`}
                  >
                    {preset}
                  </button>
                ))}
              </div>
            </div>
            <span className="text-[11px] text-slate-400 block">
              Scheduled execution window based on India Standard Time.
            </span>
          </div>

          <div className="space-y-1.5">
            <span className="text-xs font-semibold text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
              <Shield className="w-3.5 h-3.5 text-slate-400" />
              <span>Calendar Boundary Timezone</span>
            </span>
            <div className="px-3 py-2 text-xs font-mono rounded-lg bg-white dark:bg-black/30 border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white flex items-center justify-between">
              <span>{formSettings.dailySnapshotPolicy?.timezone || 'Asia/Kolkata'}</span>
              <span className="text-[10px] text-emerald-600 dark:text-emerald-400 font-semibold uppercase">Enforced (IST)</span>
            </div>
            <span className="text-[11px] text-slate-400 block">
              Snapshot unique constraints are strictly aligned to the IST calendar date.
            </span>
          </div>
        </div>

        {/* Explanatory Policy Callout */}
        <div className="p-3.5 rounded-lg bg-sky-500/5 border border-sky-500/15 text-xs text-slate-600 dark:text-slate-300 flex items-start gap-2.5">
          <Info className="w-4 h-4 text-sky-500 shrink-0 mt-0.5" />
          <div className="space-y-1 leading-relaxed">
            <p className="font-semibold text-slate-900 dark:text-white">
              Zero Redundant Network Requests Guarantee
            </p>
            <p className="text-[11px]">
              Daily snapshot collection uses the centralized scheduler. Preferred time is a target trigger window, not an unconstrained guarantee: actual execution respects platform locks, rate limits, and provider cooldowns. If today&apos;s snapshot has already been captured earlier, subsequent preferred-time triggers are completely skipped.
            </p>
          </div>
        </div>

        {/* Today's Snapshot Coverage Status Grid */}
        <div className="space-y-2.5 pt-2">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-800 dark:text-slate-200 flex items-center gap-1.5">
              <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500" />
              <span>Today&apos;s Snapshot Coverage Telemetry</span>
            </span>
            <span className="text-[11px] font-mono text-slate-400">
              Generated: {snapshotStatus?.generatedAtFormatted || 'Live'}
            </span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
            {['LEETCODE', 'GEEKSFORGEEKS', 'CODECHEF'].map((platformKey) => {
              const coverage = snapshotStatus?.platforms?.[platformKey];
              const cfg = PLATFORM_CONFIG[platformKey];
              const Icon = cfg.icon;

              return (
                <div
                  key={platformKey}
                  className="p-3.5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-2.5"
                >
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <Icon className={`w-4 h-4 ${cfg.accentColor}`} />
                      <span className="text-xs font-bold text-slate-900 dark:text-white">{cfg.displayName}</span>
                    </div>
                    <SnapshotStatusBadge status={coverage?.status} />
                  </div>

                  <div className="space-y-1 text-[11px] text-slate-500 dark:text-slate-400">
                    <div className="flex justify-between">
                      <span>Handle:</span>
                      <span className="font-mono text-slate-700 dark:text-slate-300 font-medium">
                        {coverage?.username || '—'}
                      </span>
                    </div>

                    <div className="flex justify-between">
                      <span>Captured Date:</span>
                      <span className="font-mono text-slate-700 dark:text-slate-300">
                        {coverage?.lastSnapshotDate || 'Not captured'}
                      </span>
                    </div>

                    <div className="flex justify-between">
                      <span>Total Solved:</span>
                      <span className="font-mono font-semibold text-slate-900 dark:text-white">
                        {coverage?.totalSolved !== null && coverage?.totalSolved !== undefined
                          ? coverage.totalSolved
                          : '—'}
                      </span>
                    </div>

                    {coverage?.lastObservedAtFormatted && (
                      <div className="flex justify-between">
                        <span>Observed At:</span>
                        <span className="font-mono text-[10px] text-slate-400 truncate">
                          {coverage.lastObservedAtFormatted}
                        </span>
                      </div>
                    )}
                  </div>

                  {coverage?.reason && (
                    <div className="pt-2 border-t border-slate-200/60 dark:border-white/[0.04] text-[10px] text-slate-400 leading-tight">
                      {coverage.reason}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      </div>

      {/* Section C: Platform-Specific Synchronization Settings Cards */}
      <div className="space-y-4">
        <div className="flex items-center justify-between">
          <h4 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
            <Sliders className="w-4 h-4 text-purple-500" />
            <span>Platform Synchronization Preferences &amp; Controls</span>
          </h4>
          <span className="text-xs text-slate-400">
            Configure independent polling intervals and trigger single-flight manual syncs
          </span>
        </div>

        <div className="grid grid-cols-1 gap-4">
          {['LEETCODE', 'GEEKSFORGEEKS', 'CODECHEF'].map((platformKey) => {
            const platformConfig = formSettings.platforms?.[platformKey] || {
              platform: platformKey,
              enabled: true,
              intervalMinutes: 120,
            };
            const livePlatform = syncStatus?.platforms?.[platformKey];
            const cfg = PLATFORM_CONFIG[platformKey];
            const Icon = cfg.icon;

            const isSyncing = Boolean(syncingMap[platformKey]);
            const isPlatformRunning = livePlatform?.running;
            const inCooldown = livePlatform?.inCooldown;
            const feedback = syncFeedback[platformKey];

            return (
              <div
                key={platformKey}
                className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4"
              >
                {/* Platform Card Header */}
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <div className={`p-2 rounded-lg border ${cfg.badgeClasses}`}>
                      <Icon className="w-4 h-4" />
                    </div>
                    <div>
                      <div className="flex items-center gap-2">
                        <h5 className="text-sm font-bold text-slate-900 dark:text-white">
                          {cfg.displayName}
                        </h5>
                        {livePlatform?.username && (
                          <span className="px-2 py-0.5 rounded-md text-[10px] font-mono bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300">
                            @{livePlatform.username}
                          </span>
                        )}
                        <span
                          className={`text-[10px] font-semibold px-2 py-0.5 rounded-full border ${
                            livePlatform?.state === 'RUNNING'
                              ? 'bg-purple-500/10 text-purple-600 border-purple-500/20 animate-pulse'
                              : livePlatform?.state === 'QUEUED'
                              ? 'bg-amber-500/10 text-amber-600 border-amber-500/20'
                              : inCooldown
                              ? 'bg-purple-500/10 text-purple-600 border-purple-500/20'
                              : livePlatform?.state === 'DISABLED'
                              ? 'bg-slate-500/10 text-slate-600 border-slate-500/20'
                              : 'bg-emerald-500/10 text-emerald-600 border-emerald-500/20'
                          }`}
                        >
                          {livePlatform?.state || 'READY'}
                        </span>
                      </div>
                      <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">
                        Interval: Every {platformConfig.intervalMinutes} minutes &bull; Status: {livePlatform?.state || 'IDLE'}
                      </p>
                    </div>
                  </div>

                  {/* Manual Sync Button & Toggle */}
                  <div className="flex items-center gap-3">
                    <button
                      type="button"
                      onClick={() => triggerManualSync(platformKey)}
                      disabled={isSyncing || isPlatformRunning || isSyncingAll}
                      className={`px-3 py-1.5 rounded-lg border text-xs font-semibold flex items-center gap-1.5 transition-colors cursor-pointer ${
                        inCooldown
                          ? 'border-purple-500/30 text-purple-600 bg-purple-500/10'
                          : 'border-slate-300 dark:border-white/[0.1] bg-slate-50 dark:bg-slate-800 text-slate-800 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-700'
                      }`}
                    >
                      <RefreshCw
                        className={`w-3.5 h-3.5 ${
                          isSyncing || isPlatformRunning ? 'animate-spin text-purple-500' : ''
                        }`}
                      />
                      <span>
                        {isSyncing || isPlatformRunning
                          ? 'Syncing...'
                          : inCooldown
                          ? 'Sync (Cooldown)'
                          : 'Sync Now'}
                      </span>
                    </button>

                    <label className="relative inline-flex items-center cursor-pointer shrink-0">
                      <input
                        type="checkbox"
                        checked={platformConfig.enabled}
                        onChange={(e) => updatePlatformSchedule(platformKey, { enabled: e.target.checked })}
                        className="sr-only peer"
                      />
                      <div className="w-9 h-5 bg-slate-200 peer-focus:outline-hidden rounded-full peer dark:bg-slate-700 peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-4 after:w-4 after:transition-all peer-checked:bg-purple-600"></div>
                    </label>
                  </div>
                </div>

                {/* Platform Feedback Message */}
                {feedback && (
                  <div
                    className={`p-2.5 rounded-lg text-xs flex items-center gap-2 ${
                      feedback.type === 'success'
                        ? 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border border-emerald-500/20'
                        : feedback.type === 'error'
                        ? 'bg-rose-500/10 text-rose-700 dark:text-rose-400 border border-rose-500/20'
                        : 'bg-sky-500/10 text-sky-700 dark:text-sky-400 border border-sky-500/20'
                    }`}
                  >
                    <Info className="w-3.5 h-3.5 shrink-0" />
                    <span>{feedback.message}</span>
                  </div>
                )}

                {/* Cooldown Alert Banner */}
                {inCooldown && (
                  <div className="p-3 rounded-lg bg-purple-500/10 border border-purple-500/20 text-xs text-purple-700 dark:text-purple-300 flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <ShieldAlert className="w-4 h-4 shrink-0 text-purple-500" />
                      <span>
                        Rate limit cooldown active. Automated synchronization suspended until {livePlatform.cooldownExpiresAtFormatted || 'cooldown expires'}.
                      </span>
                    </div>
                  </div>
                )}

                {/* Configuration Controls & Runtime Telemetry Row */}
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
                  {/* Interval Selector */}
                  <div className="space-y-1">
                    <label htmlFor={`sync-interval-${platformKey}`} className="text-[11px] font-semibold text-slate-600 dark:text-slate-400 block">
                      Synchronization Interval
                    </label>
                    <div className="relative">
                      <select
                        id={`sync-interval-${platformKey}`}
                        value={platformConfig.intervalMinutes}
                        onChange={(e) =>
                          updatePlatformSchedule(platformKey, { intervalMinutes: Number(e.target.value) })
                        }
                        className="w-full appearance-none pl-3 pr-8 py-1.5 text-xs rounded-lg bg-white dark:bg-black/30 border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white focus:outline-hidden focus:border-purple-500"
                      >
                        {INTERVAL_OPTIONS.map((opt) => (
                          <option key={opt.value} value={opt.value}>
                            {opt.label}
                          </option>
                        ))}
                      </select>
                      <ChevronDown className="w-3.5 h-3.5 absolute right-2.5 top-2.5 text-slate-400 pointer-events-none" />
                    </div>
                  </div>

                  {/* Next Scheduled Sync */}
                  <div className="space-y-1">
                    <span className="text-[11px] font-semibold text-slate-600 dark:text-slate-400 block">
                      Next Scheduled Run
                    </span>
                    <div className="px-3 py-1.5 rounded-lg bg-white dark:bg-black/30 border border-slate-200 dark:border-white/[0.1] text-xs font-mono text-slate-700 dark:text-slate-300 truncate">
                      {livePlatform?.nextScheduledFormatted || (formSettings.globalEnabled && platformConfig.enabled ? 'Pending schedule' : 'None (Disabled)')}
                    </div>
                  </div>

                  {/* Last Successful Sync */}
                  <div className="space-y-1">
                    <span className="text-[11px] font-semibold text-slate-600 dark:text-slate-400 block">
                      Last Successful Sync
                    </span>
                    <div className="px-3 py-1.5 rounded-lg bg-white dark:bg-black/30 border border-slate-200 dark:border-white/[0.1] text-xs font-mono text-slate-700 dark:text-slate-300 truncate">
                      {livePlatform?.lastSuccessful
                        ? new Date(livePlatform.lastSuccessful).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
                        : 'Awaiting sync'}
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Save Settings & Reset Action Footer */}
      <div className="p-4 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col sm:flex-row items-center justify-between gap-3">
        <div className="flex items-center gap-2 text-xs">
          {hasUnsavedChanges ? (
            <span className="flex items-center gap-1.5 text-amber-600 dark:text-amber-400 font-medium">
              <AlertTriangle className="w-4 h-4 shrink-0" />
              <span>You have unsaved synchronization settings.</span>
            </span>
          ) : (
            <span className="flex items-center gap-1.5 text-slate-500 dark:text-slate-400">
              <Check className="w-4 h-4 text-emerald-500 shrink-0" />
              <span>All synchronization preferences are synchronized with backend.</span>
            </span>
          )}
        </div>

        <div className="flex items-center gap-2">
          {hasUnsavedChanges && (
            <button
              type="button"
              onClick={resetFormEdits}
              disabled={saving}
              className="px-3 py-2 rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-300 font-medium text-xs flex items-center gap-1.5 transition-colors cursor-pointer"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              <span>Discard Changes</span>
            </button>
          )}

          <button
            type="button"
            onClick={handleSave}
            disabled={saving || !hasUnsavedChanges}
            className="px-4 py-2 rounded-lg bg-purple-600 hover:bg-purple-500 text-white font-semibold text-xs flex items-center gap-2 shadow-xs transition-colors disabled:opacity-50 cursor-pointer"
          >
            {saving ? (
              <>
                <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                <span>Saving Settings...</span>
              </>
            ) : (
              <>
                <Save className="w-3.5 h-3.5" />
                <span>Save Synchronization Settings</span>
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}
