import React, { useState, useEffect, useCallback } from 'react';
import { 
  Settings as SettingsIcon, 
  Sun, 
  Moon, 
  Radio, 
  RefreshCw, 
  Code2, 
  Terminal,
  Trophy,
  ExternalLink, 
  Upload, 
  RotateCcw, 
  Check, 
  AlertCircle,
  CheckCircle2,
  Info,
  Database,
  HardDrive,
  Sliders,
  LayoutGrid
} from 'lucide-react';
import { useTheme } from '../context/ThemeContext';
import { useDashboard } from '../hooks/useDashboard';
import { useLeetCode } from '../hooks/useLeetCode';
import { useGeeksForGeeks } from '../hooks/useGeeksForGeeks';
import { useCodeChef } from '../hooks/useCodeChef';
import { ProvenanceBadge } from '../components/ProvenanceBadge';
import { LeetCodeImportModal } from '../components/LeetCodeImportModal';
import { GeeksForGeeksImportModal } from '../components/GeeksForGeeksImportModal';
import { CodeChefImportModal } from '../components/CodeChefImportModal';
import { SyncHistoryViewer } from '../components/SyncHistoryViewer';
import { SynchronizationSettingsSection } from '../components/SynchronizationSettingsSection';
import { API_BASE_URL, getDatabaseStatus } from '../services/api';

const SETTINGS_TABS = [
  { id: 'all', label: 'All Settings', icon: LayoutGrid },
  { id: 'sync', label: 'Auto-Sync & Snapshots', icon: Sliders },
  { id: 'accounts', label: 'Platform Accounts', icon: Code2 },
  { id: 'database', label: 'Database & Storage', icon: Database },
  { id: 'audit', label: 'Audit Trail', icon: RefreshCw },
];

export function SettingsPage() {
  const { theme, toggleTheme } = useTheme();
  const [activeSettingsTab, setActiveSettingsTab] = useState('all');
  const { connectionStatus, refresh: refreshDashboard, loading: dashLoading, lastFetched } = useDashboard();
  
  // 1. LeetCode Integration State
  const { 
    config: lcConfig, 
    stats: lcStats, 
    syncing: lcSyncing, 
    error: lcError, 
    actionSuccess: lcActionSuccess, 
    updateHandle: updateLcHandle, 
    importData: importLcData, 
    refresh: refreshLeetCode, 
    resetToSample: resetLcToSample,
    clearMessages: clearLcMessages 
  } = useLeetCode();

  const [lcUsernameInput, setLcUsernameInput] = useState('');
  const [prevLcConfigUser, setPrevLcConfigUser] = useState('');
  const [isLcImportModalOpen, setIsLcImportModalOpen] = useState(false);
  const [lcLocalFeedback, setLcLocalFeedback] = useState(null);

  if (lcConfig?.username && lcConfig.username !== prevLcConfigUser) {
    setPrevLcConfigUser(lcConfig.username);
    setLcUsernameInput(lcConfig.username);
  }

  // 2. GeeksforGeeks Integration State
  const {
    config: gfgConfig,
    stats: gfgStats,
    syncing: gfgSyncing,
    error: gfgError,
    actionSuccess: gfgActionSuccess,
    updateHandle: updateGfgHandle,
    importData: importGfgData,
    refresh: refreshGfg,
    resetToSample: resetGfgToSample,
    clearMessages: clearGfgMessages
  } = useGeeksForGeeks();

  const [gfgUsernameInput, setGfgUsernameInput] = useState('');
  const [prevGfgConfigUser, setPrevGfgConfigUser] = useState('');
  const [isGfgImportModalOpen, setIsGfgImportModalOpen] = useState(false);
  const [gfgLocalFeedback, setGfgLocalFeedback] = useState(null);

  if (gfgConfig?.username && gfgConfig.username !== prevGfgConfigUser) {
    setPrevGfgConfigUser(gfgConfig.username);
    setGfgUsernameInput(gfgConfig.username);
  }

  // 3. CodeChef Integration State
  const {
    config: ccConfig,
    stats: ccStats,
    syncing: ccSyncing,
    error: ccError,
    actionSuccess: ccActionSuccess,
    updateHandle: updateCcHandle,
    importData: importCcData,
    refresh: refreshCodeChef,
    resetToSample: resetCcToSample,
    clearMessages: clearCcMessages
  } = useCodeChef();

  const [ccUsernameInput, setCcUsernameInput] = useState('');
  const [prevCcConfigUser, setPrevCcConfigUser] = useState('');
  const [isCcImportModalOpen, setIsCcImportModalOpen] = useState(false);
  const [ccLocalFeedback, setCcLocalFeedback] = useState(null);

  if (ccConfig?.username && ccConfig.username !== prevCcConfigUser) {
    setPrevCcConfigUser(ccConfig.username);
    setCcUsernameInput(ccConfig.username);
  }

  // Database Telemetry State
  const [dbStatus, setDbStatus] = useState(null);
  const [dbLoading, setDbLoading] = useState(true);
  const [dbError, setDbError] = useState(null);

  const fetchDbTelemetry = useCallback(async () => {
    setDbLoading(true);
    setDbError(null);
    try {
      const data = await getDatabaseStatus();
      setDbStatus(data);
    } catch (err) {
      setDbError(err.message || 'Failed to inspect database');
    } finally {
      setDbLoading(false);
    }
  }, []);

  useEffect(() => {
    let ignore = false;
    getDatabaseStatus()
      .then((data) => {
        if (!ignore) {
          setDbStatus(data);
          setDbLoading(false);
        }
      })
      .catch((err) => {
        if (!ignore) {
          setDbError(err.message || 'Failed to inspect database');
          setDbLoading(false);
        }
      });
    return () => {
      ignore = true;
    };
  }, []);

  // LeetCode Actions
  const handleSaveLcHandle = async (e) => {
    e.preventDefault();
    clearLcMessages();
    setLcLocalFeedback(null);

    const clean = lcUsernameInput.trim();
    if (!clean) {
      setLcLocalFeedback({ type: 'error', message: 'Please enter a valid LeetCode handle.' });
      return;
    }

    const success = await updateLcHandle(clean);
    if (success) {
      refreshDashboard();
      setLcLocalFeedback({ type: 'success', message: `LeetCode handle '${clean}' saved and synced.` });
    }
  };

  const handleLcSyncNow = async () => {
    clearLcMessages();
    setLcLocalFeedback(null);
    const success = await refreshLeetCode();
    if (success) {
      refreshDashboard();
      setLcLocalFeedback({ type: 'success', message: 'LeetCode profile synchronized successfully.' });
    }
  };

  const handleLcReset = async () => {
    if (window.confirm('Reset LeetCode integration back to sample demonstration mode? This will clear imported data.')) {
      clearLcMessages();
      setLcLocalFeedback(null);
      const success = await resetLcToSample();
      if (success) {
        setLcUsernameInput('');
        refreshDashboard();
        setLcLocalFeedback({ type: 'success', message: 'Reset to sample demonstration mode.' });
      }
    }
  };

  const handleLcImportSuccess = async (payload) => {
    const success = await importLcData(payload);
    if (success) {
      refreshDashboard();
      setLcLocalFeedback({ type: 'success', message: 'Personal statistics verified and imported.' });
    }
    return success;
  };

  // GeeksforGeeks Actions
  const handleSaveGfgHandle = async (e) => {
    e.preventDefault();
    clearGfgMessages();
    setGfgLocalFeedback(null);

    const clean = gfgUsernameInput.trim();
    if (!clean) {
      setGfgLocalFeedback({ type: 'error', message: 'Please enter a valid GeeksforGeeks username or profile URL.' });
      return;
    }

    const success = await updateGfgHandle(clean);
    if (success) {
      refreshDashboard();
      setGfgLocalFeedback({ type: 'success', message: `GeeksforGeeks handle saved and synchronized.` });
    }
  };

  const handleGfgSyncNow = async () => {
    clearGfgMessages();
    setGfgLocalFeedback(null);
    const success = await refreshGfg();
    if (success) {
      refreshDashboard();
      setGfgLocalFeedback({ type: 'success', message: 'GeeksforGeeks profile synchronized successfully.' });
    }
  };

  const handleGfgReset = async () => {
    if (window.confirm('Reset GeeksforGeeks integration back to sample demonstration mode? This will clear imported data.')) {
      clearGfgMessages();
      setGfgLocalFeedback(null);
      const success = await resetGfgToSample();
      if (success) {
        setGfgUsernameInput('');
        refreshDashboard();
        setGfgLocalFeedback({ type: 'success', message: 'Reset GeeksforGeeks to sample demonstration mode.' });
      }
    }
  };

  const handleGfgImportSuccess = async (payload) => {
    const success = await importGfgData(payload);
    if (success) {
      refreshDashboard();
      setGfgLocalFeedback({ type: 'success', message: 'Personal GeeksforGeeks statistics verified and applied.' });
    }
    return success;
  };

  // CodeChef Actions
  const handleSaveCcHandle = async (e) => {
    e.preventDefault();
    clearCcMessages();
    setCcLocalFeedback(null);

    const clean = ccUsernameInput.trim();
    if (!clean) {
      setCcLocalFeedback({ type: 'error', message: 'Please enter a valid CodeChef handle or profile URL.' });
      return;
    }

    const success = await updateCcHandle(clean);
    if (success) {
      refreshDashboard();
      setCcLocalFeedback({ type: 'success', message: `CodeChef handle saved and synchronized.` });
    }
  };

  const handleCcSyncNow = async () => {
    clearCcMessages();
    setCcLocalFeedback(null);
    const success = await refreshCodeChef();
    if (success) {
      refreshDashboard();
      setCcLocalFeedback({ type: 'success', message: 'CodeChef profile synchronized successfully.' });
    }
  };

  const handleCcReset = async () => {
    if (window.confirm('Reset CodeChef integration back to sample demonstration mode? This will clear imported data.')) {
      clearCcMessages();
      setCcLocalFeedback(null);
      const success = await resetCcToSample();
      if (success) {
        setCcUsernameInput('');
        refreshDashboard();
        setCcLocalFeedback({ type: 'success', message: 'Reset CodeChef to sample demonstration mode.' });
      }
    }
  };

  const handleCcImportSuccess = async (payload) => {
    const success = await importCcData(payload);
    if (success) {
      refreshDashboard();
      setCcLocalFeedback({ type: 'success', message: 'Personal CodeChef statistics verified and applied.' });
    }
    return success;
  };

  return (
    <div className="space-y-6 max-w-4xl">
      {/* Page Header */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-lg bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <SettingsIcon className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-base font-bold text-slate-900 dark:text-white">Workspace Settings</h2>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Personalize interface appearance and manage three-platform coding integrations
            </p>
          </div>
        </div>
      </div>

      {/* Settings Navigation Tabs */}
      <div className="flex items-center gap-1.5 overflow-x-auto pb-1 scrollbar-none">
        {SETTINGS_TABS.map((tab) => {
          const Icon = tab.icon;
          const isActive = activeSettingsTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveSettingsTab(tab.id)}
              className={`px-3.5 py-2 rounded-xl text-xs font-semibold flex items-center gap-2 transition-all shrink-0 cursor-pointer ${
                isActive
                  ? 'bg-purple-600 text-white shadow-xs'
                  : 'bg-white dark:bg-[#0f1219] text-slate-600 dark:text-slate-400 border border-slate-200 dark:border-white/[0.08] hover:bg-slate-50 dark:hover:bg-slate-800'
              }`}
            >
              <Icon className="w-3.5 h-3.5" />
              <span>{tab.label}</span>
            </button>
          );
        })}
      </div>

      {/* Platform Accounts Group (LeetCode, GeeksforGeeks, CodeChef) */}
      {(activeSettingsTab === 'all' || activeSettingsTab === 'accounts') && (
        <>
      {(lcActionSuccess || lcLocalFeedback?.type === 'success') && (
        <div className="p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-700 dark:text-emerald-400 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{lcLocalFeedback?.message || lcActionSuccess}</span>
        </div>
      )}

      {(lcError || lcLocalFeedback?.type === 'error') && (
        <div className="p-3.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-700 dark:text-rose-400 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{lcLocalFeedback?.message || lcError}</span>
        </div>
      )}

      {/* Global Alerts for GeeksforGeeks */}
      {(gfgActionSuccess || gfgLocalFeedback?.type === 'success') && (
        <div className="p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-700 dark:text-emerald-400 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{gfgLocalFeedback?.message || gfgActionSuccess}</span>
        </div>
      )}

      {(gfgError || gfgLocalFeedback?.type === 'error') && (
        <div className="p-3.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-700 dark:text-rose-400 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{gfgLocalFeedback?.message || gfgError}</span>
        </div>
      )}

      {/* Global Alerts for CodeChef */}
      {(ccActionSuccess || ccLocalFeedback?.type === 'success') && (
        <div className="p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-700 dark:text-emerald-400 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{ccLocalFeedback?.message || ccActionSuccess}</span>
        </div>
      )}

      {(ccError || ccLocalFeedback?.type === 'error') && (
        <div className="p-3.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-700 dark:text-rose-400 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{ccLocalFeedback?.message || ccError}</span>
        </div>
      )}

      {/* 1. LeetCode Integration Section */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-lg bg-orange-500/10 text-orange-600 dark:text-orange-400">
              <Code2 className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
                  LeetCode Account Integration
                </h3>
                <ProvenanceBadge provenance={lcConfig?.provenance || lcStats?.provenance} />
              </div>
              <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                Configure your personal handle for public GraphQL queries and submission activity tracking
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleLcSyncNow}
              disabled={lcSyncing}
              className="px-3 py-1.5 rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-xs font-medium transition-colors flex items-center gap-1.5"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${lcSyncing ? 'animate-spin text-orange-500' : ''}`} />
              <span>{lcSyncing ? 'Syncing...' : 'Sync Now'}</span>
            </button>

            <button
              type="button"
              onClick={() => setIsLcImportModalOpen(true)}
              className="px-3 py-1.5 rounded-lg bg-orange-600/10 hover:bg-orange-600/20 border border-orange-500/25 text-orange-700 dark:text-orange-300 text-xs font-medium transition-colors flex items-center gap-1.5"
            >
              <Upload className="w-3.5 h-3.5" />
              <span>Import JSON</span>
            </button>
          </div>
        </div>

        {/* Handle Configuration Form */}
        <form onSubmit={handleSaveLcHandle} className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-4">
          <div className="space-y-1.5">
            <label htmlFor="leetcode-handle" className="text-xs font-semibold text-slate-700 dark:text-slate-300 block">
              LeetCode Username / Handle
            </label>
            <div className="flex flex-col sm:flex-row items-stretch sm:items-center gap-2">
              <div className="relative flex-1">
                <span className="absolute left-3 top-2.5 text-xs text-slate-400 select-none">@</span>
                <input
                  id="leetcode-handle"
                  type="text"
                  value={lcUsernameInput}
                  onChange={(e) => setLcUsernameInput(e.target.value)}
                  placeholder="e.g. demo_user, neetcode"
                  className="w-full pl-7 pr-3 py-2 text-xs rounded-lg bg-white dark:bg-black/30 border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white focus:outline-hidden focus:border-purple-500"
                />
              </div>

              <button
                type="submit"
                disabled={lcSyncing}
                className="px-4 py-2 rounded-lg bg-orange-600 hover:bg-orange-500 text-white font-semibold text-xs transition-colors shadow-xs flex items-center justify-center gap-1.5 shrink-0"
              >
                {lcSyncing ? (
                  <span>Saving...</span>
                ) : (
                  <>
                    <Check className="w-3.5 h-3.5" />
                    <span>Save Handle</span>
                  </>
                )}
              </button>
            </div>
          </div>

          {lcUsernameInput && (
            <div className="flex items-center justify-between text-xs text-slate-500 pt-1 border-t border-slate-200/60 dark:border-white/[0.04]">
              <span className="flex items-center gap-1">
                <span>Profile URL:</span>
                <a
                  href={`https://leetcode.com/u/${lcUsernameInput.trim()}/`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-orange-600 dark:text-orange-400 hover:underline font-mono font-medium inline-flex items-center gap-1"
                >
                  <span>leetcode.com/u/{lcUsernameInput.trim()}/</span>
                  <ExternalLink className="w-3 h-3" />
                </a>
              </span>

              <button
                type="button"
                onClick={handleLcReset}
                className="text-slate-400 hover:text-rose-500 transition-colors flex items-center gap-1 text-[11px]"
              >
                <RotateCcw className="w-3 h-3" />
                <span>Reset to Sample Mode</span>
              </button>
            </div>
          )}
        </form>

        <div className="p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] text-[11px] text-slate-500 space-y-1">
          <div className="flex items-center gap-1.5 font-medium text-slate-700 dark:text-slate-300">
            <Info className="w-3.5 h-3.5 text-purple-500" />
            <span>Data Access & Privacy Notice</span>
          </div>
          <p>
            LeetCode profile metrics are fetched via community-supported public GraphQL queries. LeetCode does not provide an official public REST API or developer API keys. If automated queries are blocked by anti-bot measures, the system retains your last verified data and supports full manual JSON import.
          </p>
        </div>
      </div>

      {/* 2. GeeksforGeeks Integration Section */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-lg bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
              <Terminal className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
                  GeeksforGeeks Account Integration
                </h3>
                <ProvenanceBadge provenance={gfgConfig?.provenance || gfgStats?.provenance} />
              </div>
              <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                Configure your handle or profile URL for problem breakdown and streak monitoring
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleGfgSyncNow}
              disabled={gfgSyncing}
              className="px-3 py-1.5 rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-xs font-medium transition-colors flex items-center gap-1.5"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${gfgSyncing ? 'animate-spin text-emerald-500' : ''}`} />
              <span>{gfgSyncing ? 'Syncing...' : 'Sync Now'}</span>
            </button>

            <button
              type="button"
              onClick={() => setIsGfgImportModalOpen(true)}
              className="px-3 py-1.5 rounded-lg bg-emerald-600/10 hover:bg-emerald-600/20 border border-emerald-500/25 text-emerald-700 dark:text-emerald-300 text-xs font-medium transition-colors flex items-center gap-1.5"
            >
              <Upload className="w-3.5 h-3.5" />
              <span>Import / Edit Stats</span>
            </button>
          </div>
        </div>

        {/* Handle Configuration Form */}
        <form onSubmit={handleSaveGfgHandle} className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-4">
          <div className="space-y-1.5">
            <label htmlFor="gfg-handle" className="text-xs font-semibold text-slate-700 dark:text-slate-300 block">
              GeeksforGeeks Handle or Profile URL
            </label>
            <div className="flex flex-col sm:flex-row items-stretch sm:items-center gap-2">
              <div className="relative flex-1">
                <span className="absolute left-3 top-2.5 text-xs text-slate-400 select-none">@</span>
                <input
                  id="gfg-handle"
                  type="text"
                  value={gfgUsernameInput}
                  onChange={(e) => setGfgUsernameInput(e.target.value)}
                  placeholder="e.g. demo_user or https://www.geeksforgeeks.org/user/demo_user/"
                  className="w-full pl-7 pr-3 py-2 text-xs rounded-lg bg-white dark:bg-black/30 border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white focus:outline-hidden focus:border-emerald-500"
                />
              </div>

              <button
                type="submit"
                disabled={gfgSyncing}
                className="px-4 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white font-semibold text-xs transition-colors shadow-xs flex items-center justify-center gap-1.5 shrink-0"
              >
                {gfgSyncing ? (
                  <span>Saving...</span>
                ) : (
                  <>
                    <Check className="w-3.5 h-3.5" />
                    <span>Save Handle</span>
                  </>
                )}
              </button>
            </div>
            <p className="text-[11px] text-slate-500 dark:text-slate-400">
              Full profile URLs (e.g. <code>https://www.geeksforgeeks.org/profile/username</code>) are automatically normalized to handle.
            </p>
          </div>

          {gfgUsernameInput && (
            <div className="flex items-center justify-between text-xs text-slate-500 pt-1 border-t border-slate-200/60 dark:border-white/[0.04]">
              <span className="flex items-center gap-1">
                <span>Profile URL:</span>
                <a
                  href={`https://www.geeksforgeeks.org/profile/${gfgUsernameInput.replace(/^https?:\/\/(?:www\.)?geeksforgeeks\.org\/(?:user|profile)\/([^/?#]+).*$/i, '$1').trim()}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-emerald-600 dark:text-emerald-400 hover:underline font-mono font-medium inline-flex items-center gap-1"
                >
                  <span>geeksforgeeks.org/profile/{gfgUsernameInput.replace(/^https?:\/\/(?:www\.)?geeksforgeeks\.org\/(?:user|profile)\/([^/?#]+).*$/i, '$1').trim()}</span>
                  <ExternalLink className="w-3 h-3" />
                </a>
              </span>

              <button
                type="button"
                onClick={handleGfgReset}
                className="text-slate-400 hover:text-rose-500 transition-colors flex items-center gap-1 text-[11px]"
              >
                <RotateCcw className="w-3 h-3" />
                <span>Reset to Sample Mode</span>
              </button>
            </div>
          )}
        </form>

        <div className="p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] text-[11px] text-slate-500 space-y-1">
          <div className="flex items-center gap-1.5 font-medium text-slate-700 dark:text-slate-300">
            <Info className="w-3.5 h-3.5 text-emerald-500" />
            <span>GeeksforGeeks Terms of Service & Data Access Notice</span>
          </div>
          <p>
            GeeksforGeeks does not provide an official public REST API. Project X retrieves statistics via verified direct manual imports and non-scraping community endpoints. You can calibrate all complexity tiers, streaks, and scoring metrics anytime using the beginner-friendly manual import modal.
          </p>
        </div>
      </div>

      {/* 3. CodeChef Integration Section */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-lg bg-amber-600/10 text-amber-700 dark:text-amber-500">
              <Trophy className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
                  CodeChef Account Integration
                </h3>
                <ProvenanceBadge provenance={ccConfig?.provenance || ccStats?.provenance} />
              </div>
              <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                Configure your CodeChef handle for live contest rating progression, stars, and activity tracking
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleCcSyncNow}
              disabled={ccSyncing}
              className="px-3 py-1.5 rounded-lg bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-xs font-medium transition-colors flex items-center gap-1.5"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${ccSyncing ? 'animate-spin text-amber-600' : ''}`} />
              <span>{ccSyncing ? 'Syncing...' : 'Sync Now'}</span>
            </button>

            <button
              type="button"
              onClick={() => setIsCcImportModalOpen(true)}
              className="px-3 py-1.5 rounded-lg bg-amber-600/10 hover:bg-amber-600/20 border border-amber-600/25 text-amber-700 dark:text-amber-400 text-xs font-medium transition-colors flex items-center gap-1.5"
            >
              <Upload className="w-3.5 h-3.5" />
              <span>Import / Edit Stats</span>
            </button>
          </div>
        </div>

        {/* Handle Configuration Form */}
        <form onSubmit={handleSaveCcHandle} className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-4">
          <div className="space-y-1.5">
            <label htmlFor="codechef-handle" className="text-xs font-semibold text-slate-700 dark:text-slate-300 block">
              CodeChef Username or Profile URL
            </label>
            <div className="flex flex-col sm:flex-row items-stretch sm:items-center gap-2">
              <div className="relative flex-1">
                <span className="absolute left-3 top-2.5 text-xs text-slate-400 select-none">@</span>
                <input
                  id="codechef-handle"
                  type="text"
                  value={ccUsernameInput}
                  onChange={(e) => setCcUsernameInput(e.target.value)}
                  placeholder="e.g. tourist or https://www.codechef.com/users/tourist"
                  className="w-full pl-7 pr-3 py-2 text-xs rounded-lg bg-white dark:bg-black/30 border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white focus:outline-hidden focus:border-amber-600"
                />
              </div>

              <button
                type="submit"
                disabled={ccSyncing}
                className="px-4 py-2 rounded-lg bg-amber-700 hover:bg-amber-600 text-white font-semibold text-xs transition-colors shadow-xs flex items-center justify-center gap-1.5 shrink-0"
              >
                {ccSyncing ? (
                  <span>Saving...</span>
                ) : (
                  <>
                    <Check className="w-3.5 h-3.5" />
                    <span>Save Handle</span>
                  </>
                )}
              </button>
            </div>
            <p className="text-[11px] text-slate-500 dark:text-slate-400">
              Full profile URLs (e.g. <code>https://www.codechef.com/users/username</code>) are automatically normalized to handle.
            </p>
          </div>

          {ccUsernameInput && (
            <div className="flex items-center justify-between text-xs text-slate-500 pt-1 border-t border-slate-200/60 dark:border-white/[0.04]">
              <span className="flex items-center gap-1">
                <span>Profile URL:</span>
                <a
                  href={`https://www.codechef.com/users/${ccUsernameInput.replace(/^https?:\/\/(?:www\.)?codechef\.com\/users\/([^/?#]+).*$/i, '$1').trim()}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-amber-700 dark:text-amber-500 hover:underline font-mono font-medium inline-flex items-center gap-1"
                >
                  <span>codechef.com/users/{ccUsernameInput.replace(/^https?:\/\/(?:www\.)?codechef\.com\/users\/([^/?#]+).*$/i, '$1').trim()}</span>
                  <ExternalLink className="w-3 h-3" />
                </a>
              </span>

              <button
                type="button"
                onClick={handleCcReset}
                className="text-slate-400 hover:text-rose-500 transition-colors flex items-center gap-1 text-[11px]"
              >
                <RotateCcw className="w-3 h-3" />
                <span>Reset to Sample Mode</span>
              </button>
            </div>
          )}
        </form>

        <div className="p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] text-[11px] text-slate-500 space-y-1">
          <div className="flex items-center gap-1.5 font-medium text-slate-700 dark:text-slate-300">
            <Info className="w-3.5 h-3.5 text-amber-600" />
            <span>CodeChef Data Access & Compliance Notice</span>
          </div>
          <p>
            CodeChef statistics are retrieved through high-reliability community microservices and verified local imports. Official CodeChef APIs require OAuth client registration; Project X uses zero-credential public endpoints to deliver real-time star tiers, contest rating history, and activity heatmaps without storing passwords.
          </p>
        </div>
      </div>

      {/* Appearance Settings */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white mb-1">Appearance Theme</h3>
        <p className="text-xs text-slate-500 dark:text-slate-400 mb-4">
          Choose your interface preference. The setting persists locally in browser storage.
        </p>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <button
            type="button"
            onClick={() => { if (theme !== 'dark') toggleTheme(); }}
            className={`flex items-center gap-3 p-3.5 rounded-xl border text-left transition-all ${
              theme === 'dark'
                ? 'bg-purple-600/10 border-purple-500/40 text-purple-600 dark:text-purple-400 shadow-xs'
                : 'bg-slate-50 dark:bg-slate-900/40 border-slate-200 dark:border-white/[0.08] text-slate-600 dark:text-slate-400'
            }`}
          >
            <Moon className="w-5 h-5 text-purple-500" />
            <div>
              <span className="text-xs font-semibold block text-slate-900 dark:text-white">Dark Theme (Default)</span>
              <span className="text-[11px] text-slate-500">Refined near-black canvas with purple accents</span>
            </div>
          </button>

          <button
            type="button"
            onClick={() => { if (theme !== 'light') toggleTheme(); }}
            className={`flex items-center gap-3 p-3.5 rounded-xl border text-left transition-all ${
              theme === 'light'
                ? 'bg-purple-600/10 border-purple-500/40 text-purple-600 shadow-xs'
                : 'bg-slate-50 dark:bg-slate-900/40 border-slate-200 dark:border-white/[0.08] text-slate-600 dark:text-slate-400'
            }`}
          >
            <Sun className="w-5 h-5 text-amber-500" />
            <div>
              <span className="text-xs font-semibold block text-slate-900 dark:text-white">Light Theme</span>
              <span className="text-[11px] text-slate-500">Clean slate canvas with high contrast</span>
            </div>
          </button>
        </div>
      </div>

      {/* Backend API Connection Diagnostic */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white mb-1">Backend Connection</h3>
        <p className="text-xs text-slate-500 dark:text-slate-400 mb-4">
          Telemetry status for the Java Spring Boot 4.2.0 REST backend.
        </p>

        <div className="space-y-3">
          <div className="p-3.5 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs">
            <div>
              <span className="text-slate-500 block font-medium">REST API Endpoint</span>
              <code className="font-mono text-purple-600 dark:text-purple-400 font-semibold">
                {API_BASE_URL}/api/dashboard
              </code>
            </div>

            <div className="flex items-center gap-2">
              <span
                className={`px-2.5 py-1 rounded-full text-xs font-medium flex items-center gap-1.5 ${
                  connectionStatus === 'connected'
                    ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20'
                    : 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20'
                }`}
              >
                <Radio className="w-3 h-3" />
                <span className="capitalize">{connectionStatus}</span>
              </span>

              <button
                type="button"
                onClick={refreshDashboard}
                disabled={dashLoading}
                className="px-3 py-1 rounded-lg bg-purple-600 hover:bg-purple-500 text-white font-medium text-xs flex items-center gap-1 transition-colors"
              >
                <RefreshCw className={`w-3 h-3 ${dashLoading ? 'animate-spin' : ''}`} />
                <span>Test Sync</span>
              </button>
            </div>
          </div>

          <div className="text-[11px] text-slate-500 space-y-1">
            <p>&bull; Last Synchronization: {lastFetched ? lastFetched.toLocaleString() : 'Never'}</p>
            <p>&bull; Target Server: Spring Boot on port 8080 (CORS preflight confirmed for port 5173)</p>
          </div>
        </div>
      </div>
      </>
      )}

      {/* 2. Synchronization Settings & Live Controls */}
      {(activeSettingsTab === 'all' || activeSettingsTab === 'sync') && (
        <SynchronizationSettingsSection onSettingsSaved={refreshDashboard} />
      )}

      {/* 3. Database & Storage Diagnostic */}
      {(activeSettingsTab === 'all' || activeSettingsTab === 'database') && (
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
          <div className="flex items-center gap-2.5">
            <div className="p-2 rounded-lg bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
              <Database className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-sm font-semibold text-slate-900 dark:text-white">Database &amp; Persistence Storage</h3>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Relational MySQL engine, Flyway schema, real-time persistence telemetry and recovery queue.
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <span
              className={`px-2.5 py-1 rounded-full text-xs font-medium flex items-center gap-1.5 ${
                dbLoading
                  ? 'bg-slate-500/10 text-slate-600 dark:text-slate-400 border border-slate-500/20'
                  : dbError
                  ? 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20'
                  : dbStatus?.connected && (dbStatus?.pendingRecoveryCount > 0)
                  ? 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20'
                  : dbStatus?.connected && dbStatus?.persistenceActive
                  ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20'
                  : dbStatus?.connected
                  ? 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20'
                  : !dbStatus?.enabled
                  ? 'bg-sky-500/10 text-sky-600 dark:text-sky-400 border border-sky-500/20'
                  : 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20'
              }`}
            >
              <HardDrive className="w-3 h-3" />
              <span>
                {dbLoading
                  ? 'Checking Storage...'
                  : dbError
                  ? 'Diagnostic Request Failed'
                  : dbStatus?.connected && (dbStatus?.pendingRecoveryCount > 0)
                  ? `Persistence Pending (${dbStatus.pendingRecoveryCount} Queued)`
                  : dbStatus?.connected && dbStatus?.persistenceActive
                  ? 'Database Connected & Persisting'
                  : dbStatus?.connected
                  ? 'Database Connected (Standby)'
                  : !dbStatus?.enabled
                  ? 'JSON File Storage (Fallback)'
                  : 'Database Unavailable'}
              </span>
            </span>

            <button
              type="button"
              onClick={() => {
                setDbLoading(true);
                fetchDbTelemetry();
              }}
              disabled={dbLoading}
              className="px-3 py-1 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white font-medium text-xs flex items-center gap-1 transition-colors disabled:opacity-60"
            >
              <RefreshCw className={`w-3 h-3 ${dbLoading ? 'animate-spin' : ''}`} />
              <span>{dbLoading ? 'Checking...' : 'Refresh'}</span>
            </button>
          </div>
        </div>

        {dbError && (
          <div className="mb-4 p-3 rounded-lg bg-rose-500/10 border border-rose-500/20 text-xs text-rose-600 dark:text-rose-400 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" />
              <span>{dbError}</span>
            </div>
            <button
              type="button"
              onClick={() => {
                setDbLoading(true);
                fetchDbTelemetry();
              }}
              className="underline hover:no-underline font-medium text-xs ml-2 cursor-pointer"
            >
              Retry
            </button>
          </div>
        )}

        {dbStatus && !dbStatus.connected && dbStatus.enabled && !dbError && (
          <div className="mb-4 p-3 rounded-lg bg-amber-500/10 border border-amber-500/20 text-xs text-amber-700 dark:text-amber-300 flex items-center gap-2">
            <AlertCircle className="w-4 h-4 shrink-0 text-amber-500" />
            <span>
              Database connection currently unavailable. Serving from offline JSON cache; updates will be queued for durable recovery.
            </span>
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 mb-4">
          <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
            <span className="text-[11px] text-slate-500 block">Storage Mode &amp; Engine</span>
            <span className="font-semibold text-xs text-slate-900 dark:text-white block mt-0.5 truncate">
              {dbStatus?.databaseProduct || (!dbStatus?.enabled ? 'JSON File Storage' : 'Unavailable')}
            </span>
            <span className="text-[10px] text-slate-400 font-mono">
              Mode: {dbStatus?.mode || (!dbStatus?.enabled ? 'JSON_FILE' : 'MYSQL_DATABASE')} &bull; Profile: {dbStatus?.activeProfile || 'default'}
            </span>
          </div>

          <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
            <span className="text-[11px] text-slate-500 block">Flyway Schema Version</span>
            <span className="font-semibold text-xs text-slate-900 dark:text-white block mt-0.5">
              {dbStatus?.schemaVersion ? `Version ${dbStatus.schemaVersion}` : 'Not Applied'}
            </span>
            <span className="text-[10px] text-emerald-600 dark:text-emerald-400 font-medium">
              Migration: {dbStatus?.migrationStatus || 'N/A'}
            </span>
          </div>

          <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
            <span className="text-[11px] text-slate-500 block">Continuous Persistence</span>
            <span className="font-semibold text-xs text-slate-900 dark:text-white block mt-0.5">
              {dbStatus?.persistenceActive ? 'Active (Live Sync Hooked)' : 'Inactive'}
            </span>
            <span className="text-[10px] text-slate-400">
              Pending Recovery: {dbStatus?.pendingRecoveryCount ?? 0}
            </span>
          </div>

          <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
            <span className="text-[11px] text-slate-500 block">Latest Snapshot &amp; Write</span>
            <span className="font-semibold text-xs text-slate-900 dark:text-white block mt-0.5">
              {dbStatus?.latestSnapshotDate || 'No snapshots'}
            </span>
            <span className="text-[10px] text-slate-400 truncate block">
              {dbStatus?.lastSuccessfulWrite ? new Date(dbStatus.lastSuccessfulWrite).toLocaleTimeString() : 'Awaiting sync'}
            </span>
          </div>
        </div>

        {/* Relational Domain Table Record Counts */}
        <div className="p-3 rounded-lg bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] mb-3">
          <span className="text-[11px] font-medium text-slate-700 dark:text-slate-300 block mb-2">
            Relational Domain Table Record Counts
          </span>
          <div className="grid grid-cols-2 sm:grid-cols-5 gap-2 text-center">
            {[
              { key: 'platform_accounts', label: 'Platform Accounts' },
              { key: 'daily_snapshots', label: 'Daily Snapshots' },
              { key: 'activity_records', label: 'Activity Records' },
              { key: 'contest_history', label: 'Contest Records' },
              { key: 'sync_logs', label: 'Sync Logs' }
            ].map(({ key, label }) => {
              const count = dbStatus?.tableCounts?.[key];
              return (
                <div key={key} className="p-2 rounded-md bg-white dark:bg-black/20 border border-slate-200/60 dark:border-white/[0.04]">
                  <span className="text-[10px] text-slate-500 dark:text-slate-400 block truncate font-medium">{label}</span>
                  <span className="text-xs font-semibold text-slate-900 dark:text-white font-mono mt-0.5 block">
                    {count !== undefined && count >= 0 ? count : (dbStatus?.connected ? 0 : '—')}
                  </span>
                </div>
              );
            })}
          </div>
        </div>

        <div className="text-[11px] text-slate-500 dark:text-slate-400 space-y-1">
          <p>&bull; Target Database: {dbStatus?.databaseName || 'projectx_db'} (Connection credentials securely isolated in backend/.env)</p>
          <p>&bull; Fault Tolerance: If MySQL is unavailable, queries seamlessly fallback to local JSON file cache.</p>
        </div>
      </div>
      )}

      {/* 4. Synchronization & Persistence Audit Trail */}
      {(activeSettingsTab === 'all' || activeSettingsTab === 'audit') && (
        <SyncHistoryViewer />
      )}

      {/* About Project X */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs text-xs text-slate-500 dark:text-slate-400">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-white mb-1">About Project X</h3>
        <p className="mb-2">
          Personal Unified Coding Dashboard designed for tracking LeetCode, GeeksforGeeks, and CodeChef metrics.
        </p>
        <p className="font-mono text-[11px] text-purple-600 dark:text-purple-400">
          Architecture: Phase 7 &bull; Unified Three-Platform Integration &bull; Java Spring Boot 4.2.0 + React 19
        </p>
      </div>

      {/* LeetCode Import Modal */}
      <LeetCodeImportModal
        isOpen={isLcImportModalOpen}
        onClose={() => setIsLcImportModalOpen(false)}
        onImport={handleLcImportSuccess}
        currentStats={lcStats}
      />

      {/* GeeksforGeeks Import Modal */}
      <GeeksForGeeksImportModal
        isOpen={isGfgImportModalOpen}
        onClose={() => setIsGfgImportModalOpen(false)}
        onImport={handleGfgImportSuccess}
        currentStats={gfgStats}
      />

      {/* CodeChef Import Modal */}
      <CodeChefImportModal
        isOpen={isCcImportModalOpen}
        onClose={() => setIsCcImportModalOpen(false)}
        onImport={handleCcImportSuccess}
        currentStats={ccStats}
      />
    </div>
  );
}
