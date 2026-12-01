import React from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { 
  Menu, 
  RefreshCw, 
  Sun, 
  Moon, 
  Radio, 
  Database, 
  Layers, 
  CheckCircle2, 
  Clock,
  LogOut 
} from 'lucide-react';
import { useTheme } from '../context/ThemeContext';
import { useDashboard } from '../hooks/useDashboard';
import { useAuth } from '../context/AuthContext';

export function TopNavbar({ onOpenMobile }) {
  const location = useLocation();
  const navigate = useNavigate();
  const { theme, toggleTheme } = useTheme();
  const { connectionStatus, lastFetched, loading, refresh, data } = useDashboard();
  const { user, logout } = useAuth();

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  const isConnected = connectionStatus === 'connected';

  const routeTitles = {
    '/': 'Overview',
    '/overview': 'Overview',
    '/leetcode': 'LeetCode Analytics',
    '/geeksforgeeks': 'GeeksforGeeks Analytics',
    '/codechef': 'CodeChef Analytics',
    '/analytics': 'Platform Analytics',
    '/activity': 'Activity Log',
    '/goals': 'Coding Goals',
    '/settings': 'Workspace Settings',
  };

  const currentTitle = routeTitles[location.pathname] || 'Dashboard';

  const formatTime = (date) => {
    if (!date) return 'Not synced';
    return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  };

  // Determine accurate global data provenance indicator
  const lcProvenance = data?.leetcode?.provenance;
  const gfgProvenance = data?.geeksforgeeks?.provenance;
  const ccProvenance = data?.codechef?.provenance;

  const isVerifiedProv = (p) => p === 'LIVE' || p === 'IMPORTED' || p === 'STALE';
  const verifiedCount = [lcProvenance, gfgProvenance, ccProvenance].filter(isVerifiedProv).length;

  return (
    <header className="h-16 sticky top-0 z-30 flex items-center justify-between px-4 sm:px-6 bg-white/90 dark:bg-[#0c0e15]/90 backdrop-blur-md border-b border-slate-200 dark:border-white/[0.08] transition-colors">
      {/* Left side: Mobile Toggle & Breadcrumbs */}
      <div className="flex items-center gap-3">
        <button
          type="button"
          onClick={onOpenMobile}
          className="lg:hidden p-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800"
          aria-label="Open mobile menu"
        >
          <Menu className="w-5 h-5" />
        </button>

        <div className="flex items-center gap-2">
          <span className="text-xs font-medium text-slate-400 dark:text-slate-500 hidden sm:inline">
            Project X
          </span>
          <span className="text-xs text-slate-300 dark:text-slate-600 hidden sm:inline">/</span>
          <h1 className="text-sm font-semibold tracking-tight text-slate-900 dark:text-white">
            {currentTitle}
          </h1>
        </div>
      </div>

      {/* Right side: Status indicators & Controls */}
      <div className="flex items-center gap-2.5 sm:gap-3">
        {/* Dynamic Global Data Mode Indicator */}
        {verifiedCount === 3 ? (
          <div
            className="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-emerald-500/10 border border-emerald-500/25 text-emerald-700 dark:text-emerald-300"
            title="All 3 coding platforms connected with verified personal metrics"
          >
            <CheckCircle2 className="w-3 h-3 text-emerald-500" />
            <span>3/3 Live Synced</span>
          </div>
        ) : verifiedCount > 0 ? (
          <div
            className="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-purple-500/10 border border-purple-500/25 text-purple-700 dark:text-purple-300"
            title={`Connected platforms: ${verifiedCount} / 3 verified`}
          >
            <Layers className="w-3 h-3 text-purple-500" />
            <span>Mixed Mode ({verifiedCount}/3)</span>
          </div>
        ) : (
          <div
            className="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-amber-500/10 border border-amber-500/25 text-amber-700 dark:text-amber-300"
            title="All platform metrics originate from demonstration sample data"
          >
            <Database className="w-3 h-3 text-amber-500" />
            <span>Sample Mode</span>
          </div>
        )}

        {/* Backend Status Indicator */}
        <div
          title={isConnected ? 'Spring Boot Backend online at port 8080' : 'Backend connection unavailable'}
          className={`flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium transition-all ${
            isConnected
              ? 'bg-emerald-500/10 border border-emerald-500/25 text-emerald-700 dark:text-emerald-400'
              : 'bg-rose-500/10 border border-rose-500/25 text-rose-700 dark:text-rose-400'
          }`}
        >
          <Radio className={`w-3 h-3 ${isConnected ? 'animate-pulse' : ''}`} />
          <span className="hidden md:inline">{isConnected ? 'Backend Online' : 'Backend Offline'}</span>
        </div>

        {/* Last Sync Timestamp */}
        {lastFetched && (
          <div className="hidden xl:flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400 px-2 py-1">
            <Clock className="w-3 h-3 text-slate-400" />
            <span>{formatTime(lastFetched)}</span>
          </div>
        )}

        <div className="h-4 w-px bg-slate-200 dark:bg-white/[0.08] hidden sm:block" />

        {/* Functional Refresh Button */}
        <button
          type="button"
          onClick={refresh}
          disabled={loading}
          title="Synchronize metrics with backend"
          className={`p-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 border border-transparent hover:border-slate-200 dark:hover:border-white/[0.08] transition-all active:scale-95 ${
            loading ? 'opacity-60 cursor-not-allowed' : ''
          }`}
        >
          <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin text-purple-500' : ''}`} />
        </button>

        {/* Theme Toggle (Dark / Light) */}
        <button
          type="button"
          onClick={toggleTheme}
          title={`Switch to ${theme === 'dark' ? 'Light' : 'Dark'} Theme`}
          className="p-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 border border-transparent hover:border-slate-200 dark:hover:border-white/[0.08] transition-all active:scale-95"
        >
          {theme === 'dark' ? (
            <Sun className="w-4 h-4 text-amber-400" />
          ) : (
            <Moon className="w-4 h-4 text-slate-700" />
          )}
        </button>

        <div className="h-4 w-px bg-slate-200 dark:bg-white/[0.08]" />

        {/* Quick Sign Out Button */}
        <button
          type="button"
          onClick={handleLogout}
          title={`Sign out (${user?.email || 'Administrator'})`}
          aria-label="Sign out"
          className="p-2 rounded-lg text-slate-500 hover:text-rose-600 dark:text-slate-400 dark:hover:text-rose-400 hover:bg-slate-100 dark:hover:bg-slate-800 border border-transparent hover:border-slate-200 dark:hover:border-white/[0.08] transition-all active:scale-95"
        >
          <LogOut className="w-4 h-4" />
        </button>
      </div>
    </header>
  );
}
