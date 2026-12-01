import React from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { 
  LayoutDashboard, 
  Code2, 
  Terminal, 
  Trophy, 
  BarChart3, 
  Activity, 
  Target, 
  Settings, 
  ChevronLeft, 
  ChevronRight,
  LogOut,
  X as CloseIcon
} from 'lucide-react';
import { ProjectXLogo } from './ProjectXLogo';
import { useAuth } from '../context/AuthContext';

export function Sidebar({ collapsed, onToggleCollapse, mobileOpen, onCloseMobile }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  const mainNavItems = [
    { name: 'Overview', to: '/', icon: LayoutDashboard },
  ];

  const platformNavItems = [
    { name: 'LeetCode', to: '/leetcode', icon: Code2, color: 'text-orange-500 dark:text-orange-400', badge: 'Active' },
    { name: 'GeeksforGeeks', to: '/geeksforgeeks', icon: Terminal, color: 'text-emerald-500 dark:text-emerald-400', badge: 'Active' },
    { name: 'CodeChef', to: '/codechef', icon: Trophy, color: 'text-blue-500 dark:text-blue-400', badge: 'Active' },
  ];

  const workspaceNavItems = [
    { name: 'Analytics', to: '/analytics', icon: BarChart3 },
    { name: 'Activity', to: '/activity', icon: Activity },
    { name: 'Goals', to: '/goals', icon: Target },
  ];

  const systemNavItems = [
    { name: 'Settings', to: '/settings', icon: Settings },
  ];

  const renderNavLink = (item) => (
    <NavLink
      key={item.to}
      to={item.to}
      end={item.to === '/'}
      onClick={onCloseMobile}
      title={collapsed ? item.name : undefined}
      className={({ isActive }) => `
        group relative flex items-center gap-3 px-3 py-2 rounded-lg text-sm font-medium transition-all
        ${isActive
          ? 'bg-purple-600/10 text-purple-700 dark:bg-purple-500/15 dark:text-purple-300 font-semibold border border-purple-500/20'
          : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100 dark:text-slate-400 dark:hover:text-slate-200 dark:hover:bg-slate-800/60 border border-transparent'
        }
        ${collapsed ? 'justify-center px-2' : ''}
      `}
    >
      <item.icon className={`w-4 h-4 shrink-0 transition-colors ${item.color || ''}`} />
      {!collapsed && (
        <span className="truncate flex-1 tracking-tight">{item.name}</span>
      )}
      {!collapsed && item.badge && (
        <span className="text-[10px] px-1.5 py-0.5 rounded-full bg-slate-200/80 dark:bg-slate-800 text-slate-600 dark:text-slate-400 font-mono">
          {item.badge}
        </span>
      )}
    </NavLink>
  );

  return (
    <>
      {/* Mobile Backdrop */}
      {mobileOpen && (
        <div
          className="fixed inset-0 z-40 bg-black/60 backdrop-blur-sm lg:hidden"
          onClick={onCloseMobile}
        />
      )}

      {/* Sidebar Container */}
      <aside
        className={`
          fixed top-0 bottom-0 left-0 z-50 flex flex-col transition-all duration-300 ease-in-out
          bg-white dark:bg-[#0c0e15] border-r border-slate-200 dark:border-white/[0.08]
          ${collapsed ? 'w-16' : 'w-60'}
          ${mobileOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'}
        `}
      >
        {/* Brand Header */}
        <div className="h-16 flex items-center justify-between px-4 border-b border-slate-200 dark:border-white/[0.08]">
          <div className="flex items-center gap-3 overflow-hidden">
            <ProjectXLogo size={28} />
            {!collapsed && (
              <div className="flex flex-col truncate">
                <span className="font-bold tracking-tight text-slate-900 dark:text-white text-base">
                  Project X
                </span>
                <span className="text-[11px] font-medium text-slate-500 dark:text-slate-400 uppercase tracking-widest -mt-0.5">
                  Workspace
                </span>
              </div>
            )}
          </div>

          {/* Mobile Close Button */}
          <button
            type="button"
            onClick={onCloseMobile}
            className="lg:hidden p-1.5 rounded-lg text-slate-500 hover:text-slate-800 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            <CloseIcon className="w-5 h-5" />
          </button>
        </div>

        {/* Navigation Sections */}
        <div className="flex-1 overflow-y-auto px-3 py-4 space-y-6">
          {/* Main section */}
          <div className="space-y-1">
            {mainNavItems.map(renderNavLink)}
          </div>

          {/* Platforms section */}
          <div>
            {!collapsed && (
              <div className="px-3 mb-2 text-[10px] font-semibold text-slate-400 dark:text-slate-500 uppercase tracking-wider">
                Platforms
              </div>
            )}
            <div className="space-y-1">
              {platformNavItems.map(renderNavLink)}
            </div>
          </div>

          {/* Workspace section */}
          <div>
            {!collapsed && (
              <div className="px-3 mb-2 text-[10px] font-semibold text-slate-400 dark:text-slate-500 uppercase tracking-wider">
                Analytics & Goals
              </div>
            )}
            <div className="space-y-1">
              {workspaceNavItems.map(renderNavLink)}
            </div>
          </div>

          {/* Settings section */}
          <div>
            {!collapsed && (
              <div className="px-3 mb-2 text-[10px] font-semibold text-slate-400 dark:text-slate-500 uppercase tracking-wider">
                System
              </div>
            )}
            <div className="space-y-1">
              {systemNavItems.map(renderNavLink)}
            </div>
          </div>
        </div>

        {/* User Account & Logout */}
        <div className="p-3 border-t border-slate-200 dark:border-white/[0.08]">
          {!collapsed ? (
            <div className="flex items-center justify-between p-2 rounded-xl bg-slate-100 dark:bg-white/[0.03] border border-slate-200/60 dark:border-white/[0.05]">
              <div className="flex items-center gap-2.5 min-w-0 pr-1">
                <div className="w-7 h-7 rounded-lg bg-gradient-to-tr from-purple-600 to-indigo-600 text-white flex items-center justify-center shrink-0 text-xs font-bold font-mono shadow-sm shadow-purple-500/20">
                  {user?.email ? user.email.charAt(0).toUpperCase() : 'A'}
                </div>
                <div className="flex flex-col min-w-0">
                  <span className="text-xs font-semibold text-slate-800 dark:text-slate-200 truncate" title={user?.email || 'Administrator'}>
                    {user?.email ? user.email.split('@')[0] : 'Administrator'}
                  </span>
                  <span className="text-[10px] text-purple-600 dark:text-purple-400 font-medium">
                    Admin
                  </span>
                </div>
              </div>
              <button
                type="button"
                onClick={handleLogout}
                title="Sign out of Project X"
                className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-500/10 transition-colors shrink-0"
                aria-label="Sign out"
              >
                <LogOut className="w-4 h-4" />
              </button>
            </div>
          ) : (
            <div className="flex justify-center">
              <button
                type="button"
                onClick={handleLogout}
                title={`Sign out (${user?.email || 'Admin'})`}
                className="p-2 rounded-lg text-slate-400 hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-500/10 transition-colors"
                aria-label="Sign out"
              >
                <LogOut className="w-4 h-4" />
              </button>
            </div>
          )}
        </div>

        {/* Desktop Collapse Toggle Footer */}
        <div className="hidden lg:flex p-3 border-t border-slate-200 dark:border-white/[0.08]">
          <button
            type="button"
            onClick={onToggleCollapse}
            className="w-full flex items-center justify-center gap-2 p-2 rounded-lg text-xs font-medium text-slate-500 hover:text-slate-800 dark:text-slate-400 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800/60 transition-colors"
            title={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          >
            {collapsed ? (
              <ChevronRight className="w-4 h-4" />
            ) : (
              <>
                <ChevronLeft className="w-4 h-4" />
                <span>Collapse Sidebar</span>
              </>
            )}
          </button>
        </div>
      </aside>
    </>
  );
}
