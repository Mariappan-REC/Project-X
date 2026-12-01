import React, { useState, useMemo } from 'react';
import { useDashboard } from '../hooks/useDashboard';
import { useAnalyticsSummary } from '../hooks/useAnalyticsSummary';
import { useCodingVelocity } from '../hooks/useCodingVelocity';
import { useProductivityAnalytics } from '../hooks/useProductivityAnalytics';
import { useDifficultyAnalytics } from '../hooks/useDifficultyAnalytics';
import { usePlatformComparison } from '../hooks/usePlatformComparison';
import { useAnalyticsInsights } from '../hooks/useAnalyticsInsights';

import { PerformanceAnalyticsSummary } from '../components/PerformanceAnalyticsSummary';
import { CodingVelocityCard } from '../components/CodingVelocityCard';
import { ProductivityAnalyticsSection } from '../components/ProductivityAnalyticsSection';
import { DifficultyAnalyticsSection } from '../components/DifficultyAnalyticsSection';
import { PlatformComparisonSection } from '../components/PlatformComparisonSection';
import { PerformanceInsightsSection } from '../components/PerformanceInsightsSection';
import { OverviewCharts } from '../components/OverviewCharts';
import { HistoricalAnalyticsSection } from '../components/HistoricalAnalyticsSection';

import { 
  BarChart3, 
  RotateCcw, 
  RefreshCw, 
  Calendar,
  Layers,
  Zap,
  CalendarCheck,
  PieChart,
  Scale,
  Lightbulb,
  TrendingUp,
  LayoutGrid
} from 'lucide-react';

const PLATFORMS = [
  { id: 'ALL', label: 'All Platforms', color: 'border-purple-500/30 text-purple-600 dark:text-purple-400 bg-purple-500/10' },
  { id: 'LEETCODE', label: 'LeetCode', color: 'border-amber-500/30 text-amber-600 dark:text-amber-400 bg-amber-500/10' },
  { id: 'GEEKSFORGEEKS', label: 'GeeksforGeeks', color: 'border-emerald-500/30 text-emerald-600 dark:text-emerald-400 bg-emerald-500/10' },
  { id: 'CODECHEF', label: 'CodeChef', color: 'border-amber-600/30 text-amber-700 dark:text-amber-300 bg-amber-600/10' },
];

const PRESETS = [
  { id: 'all', label: 'All History' },
  { id: '90d', label: 'Last 90d' },
  { id: '30d', label: 'Last 30d' },
  { id: '7d', label: 'Last 7d' },
  { id: 'custom', label: 'Custom' },
];

const VIEW_TABS = [
  { id: 'all', label: 'Comprehensive View', icon: LayoutGrid },
  { id: 'velocity', label: 'Velocity & Pacing', icon: Zap },
  { id: 'productivity', label: 'Habits & Rhythm', icon: CalendarCheck },
  { id: 'difficulty', label: 'Difficulty & Tiers', icon: PieChart },
  { id: 'comparison', label: 'Platform Comparison', icon: Scale },
  { id: 'insights', label: 'Performance Insights', icon: Lightbulb },
  { id: 'historical', label: 'Historical Growth', icon: TrendingUp },
];

function calculateDateRange(preset, customFrom, customTo) {
  if (preset === 'custom') {
    return { from: customFrom || null, to: customTo || null };
  }
  const today = new Date();
  const format = (d) => d.toISOString().split('T')[0];
  const to = format(today);

  if (preset === '7d') {
    const d = new Date(today);
    d.setDate(d.getDate() - 7);
    return { from: format(d), to };
  }
  if (preset === '30d') {
    const d = new Date(today);
    d.setDate(d.getDate() - 30);
    return { from: format(d), to };
  }
  if (preset === '90d') {
    const d = new Date(today);
    d.setDate(d.getDate() - 90);
    return { from: format(d), to };
  }
  return { from: null, to: null };
}

export function AnalyticsPage() {
  const { data: dashboardData } = useDashboard();
  const [selectedPlatform, setSelectedPlatform] = useState('ALL');
  const [datePreset, setDatePreset] = useState('all');
  const [customFrom, setCustomFrom] = useState('');
  const [customTo, setCustomTo] = useState('');
  const [activeTab, setActiveTab] = useState('all');

  // Calculate dynamic date filters
  const { from, to } = useMemo(
    () => calculateDateRange(datePreset, customFrom, customTo),
    [datePreset, customFrom, customTo]
  );

  const filters = useMemo(
    () => ({ platform: selectedPlatform, from, to }),
    [selectedPlatform, from, to]
  );

  const comparisonFilters = useMemo(
    () => ({ from, to }),
    [from, to]
  );

  // Analytics hooks
  const { 
    data: summaryData, 
    loading: summaryLoading, 
    error: summaryError, 
    refresh: refreshSummary 
  } = useAnalyticsSummary(filters);

  const { 
    data: velocityData, 
    loading: velocityLoading, 
    error: velocityError, 
    refresh: refreshVelocity 
  } = useCodingVelocity(filters);

  const { 
    data: productivityData, 
    loading: productivityLoading, 
    error: productivityError, 
    refresh: refreshProductivity 
  } = useProductivityAnalytics(filters);

  const {
    data: difficultyData,
    loading: difficultyLoading,
    error: difficultyError,
    refresh: refreshDifficulty
  } = useDifficultyAnalytics(filters);

  const {
    data: comparisonData,
    loading: comparisonLoading,
    error: comparisonError,
    refresh: refreshComparison
  } = usePlatformComparison(comparisonFilters);

  const {
    data: insightsData,
    loading: insightsLoading,
    error: insightsError,
    refresh: refreshInsights
  } = useAnalyticsInsights(filters);

  const isAnyLoading = summaryLoading || velocityLoading || productivityLoading || difficultyLoading || comparisonLoading || insightsLoading;

  const handleRefreshAll = () => {
    refreshSummary();
    refreshVelocity();
    refreshProductivity();
    refreshDifficulty();
    refreshComparison();
    refreshInsights();
  };

  const handleResetFilters = () => {
    setSelectedPlatform('ALL');
    setDatePreset('all');
    setCustomFrom('');
    setCustomTo('');
  };

  const isFiltered = selectedPlatform !== 'ALL' || datePreset !== 'all' || customFrom || customTo;

  return (
    <div className="space-y-6">
      {/* Page Header */}
      <div className="p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-lg bg-purple-500/10 text-purple-600 dark:text-purple-400">
            <BarChart3 className="w-6 h-6" />
          </div>
          <div>
            <h2 className="text-lg font-bold text-slate-900 dark:text-white flex items-center gap-2">
              Performance & Comparative Analytics
              <span className="text-xs font-semibold px-2.5 py-0.5 rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
                Phase 9.3 Unified
              </span>
            </h2>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Coding velocity, habit rhythm, native difficulty tiers, cross-platform comparison, and rule-based insights
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          {isFiltered && (
            <button
              onClick={handleResetFilters}
              className="px-3 py-1.5 rounded-lg text-xs font-medium text-slate-600 dark:text-slate-300 bg-slate-100 dark:bg-white/[0.05] hover:bg-slate-200 dark:hover:bg-white/[0.1] transition-colors flex items-center gap-1.5 cursor-pointer"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset Filters
            </button>
          )}
          <button
            onClick={handleRefreshAll}
            disabled={isAnyLoading}
            className="px-3.5 py-1.5 rounded-lg text-xs font-semibold text-white bg-purple-600 hover:bg-purple-700 active:bg-purple-800 transition-colors shadow-xs flex items-center gap-1.5 cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isAnyLoading ? 'animate-spin' : ''}`} />
            Refresh All
          </button>
        </div>
      </div>

      {/* Unified Filter Toolbar */}
      <div className="p-4 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          {/* Platform Filters */}
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="text-xs font-semibold text-slate-500 dark:text-slate-400 mr-1 flex items-center gap-1">
              <Layers className="w-3.5 h-3.5" /> Platform:
            </span>
            {PLATFORMS.map((p) => {
              const active = selectedPlatform === p.id;
              return (
                <button
                  key={p.id}
                  onClick={() => setSelectedPlatform(p.id)}
                  className={`px-3 py-1 rounded-lg text-xs font-medium transition-all cursor-pointer border ${
                    active
                      ? p.color + ' shadow-xs font-semibold'
                      : 'border-slate-200 dark:border-white/[0.06] text-slate-600 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-white/[0.03]'
                  }`}
                >
                  {p.label}
                </button>
              );
            })}
          </div>

          {/* Date Range Presets */}
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="text-xs font-semibold text-slate-500 dark:text-slate-400 mr-1 flex items-center gap-1">
              <Calendar className="w-3.5 h-3.5" /> Window:
            </span>
            <div className="flex items-center rounded-lg bg-slate-100 dark:bg-white/[0.04] p-1 border border-slate-200 dark:border-white/[0.06] text-xs">
              {PRESETS.map((pr) => {
                const active = datePreset === pr.id;
                return (
                  <button
                    key={pr.id}
                    onClick={() => setDatePreset(pr.id)}
                    className={`px-2.5 py-1 rounded-md transition-colors cursor-pointer ${
                      active
                        ? 'bg-white dark:bg-[#1a2030] text-purple-600 dark:text-purple-400 font-semibold shadow-xs'
                        : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
                    }`}
                  >
                    {pr.label}
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        {/* Custom Date Inputs if selected */}
        {datePreset === 'custom' && (
          <div className="pt-3 border-t border-slate-200 dark:border-white/[0.06] flex flex-wrap items-center gap-4 text-xs">
            <div className="flex items-center gap-2">
              <span className="text-slate-500 dark:text-slate-400">From:</span>
              <input
                type="date"
                value={customFrom}
                onChange={(e) => setCustomFrom(e.target.value)}
                className="px-2.5 py-1 rounded-lg border border-slate-200 dark:border-white/10 bg-white dark:bg-slate-900 text-slate-900 dark:text-white font-mono text-xs focus:outline-hidden focus:ring-1 focus:ring-purple-500"
              />
            </div>
            <div className="flex items-center gap-2">
              <span className="text-slate-500 dark:text-slate-400">To:</span>
              <input
                type="date"
                value={customTo}
                onChange={(e) => setCustomTo(e.target.value)}
                className="px-2.5 py-1 rounded-lg border border-slate-200 dark:border-white/10 bg-white dark:bg-slate-900 text-slate-900 dark:text-white font-mono text-xs focus:outline-hidden focus:ring-1 focus:ring-purple-500"
              />
            </div>
            {(customFrom || customTo) && (
              <span className="text-slate-400 text-[11px]">
                Showing filtered observations between {customFrom || 'origin'} and {customTo || 'now'}
              </span>
            )}
          </div>
        )}
      </div>

      {/* Accessible View Switcher Tabs */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1 text-xs">
        {VIEW_TABS.map((tab) => {
          const active = activeTab === tab.id;
          const TabIcon = tab.icon;
          return (
            <button
              key={tab.id}
              onClick={() => setActiveTab(tab.id)}
              className={`px-3.5 py-2 rounded-xl border flex items-center gap-2 shrink-0 transition-all cursor-pointer ${
                active
                  ? 'bg-purple-600 text-white font-semibold border-purple-600 shadow-xs'
                  : 'bg-white dark:bg-[#0f1219] text-slate-600 dark:text-slate-400 border-slate-200 dark:border-white/[0.08] hover:bg-slate-50 dark:hover:bg-white/[0.03]'
              }`}
            >
              <TabIcon className="w-4 h-4" />
              <span>{tab.label}</span>
            </button>
          );
        })}
      </div>

      {/* Performance Analytics Summary Section (Always visible on all or velocity tab) */}
      {(activeTab === 'all' || activeTab === 'velocity') && (
        <PerformanceAnalyticsSummary
          data={summaryData}
          loading={summaryLoading}
          error={summaryError}
          onRefresh={refreshSummary}
          liveSolved={dashboardData?.totalSolved || 341}
        />
      )}

      {/* Coding Velocity Card */}
      {(activeTab === 'all' || activeTab === 'velocity') && (
        <CodingVelocityCard
          data={velocityData}
          loading={velocityLoading}
          error={velocityError}
          onRefresh={refreshVelocity}
        />
      )}

      {/* Productivity & Activity Rhythm Section */}
      {(activeTab === 'all' || activeTab === 'productivity') && (
        <ProductivityAnalyticsSection
          data={productivityData}
          loading={productivityLoading}
          error={productivityError}
          onRefresh={refreshProductivity}
        />
      )}

      {/* Difficulty Distribution & Progression Section */}
      {(activeTab === 'all' || activeTab === 'difficulty') && (
        <DifficultyAnalyticsSection
          data={difficultyData}
          loading={difficultyLoading}
          error={difficultyError}
          onRefresh={refreshDifficulty}
          activePlatformFilter={selectedPlatform}
        />
      )}

      {/* Cross-Platform Performance Comparison Section */}
      {(activeTab === 'all' || activeTab === 'comparison') && (
        <PlatformComparisonSection
          data={comparisonData}
          loading={comparisonLoading}
          error={comparisonError}
          onRefresh={refreshComparison}
        />
      )}

      {/* Rule-Based Performance Insights Section */}
      {(activeTab === 'all' || activeTab === 'insights') && (
        <PerformanceInsightsSection
          data={insightsData}
          loading={insightsLoading}
          error={insightsError}
          onRefresh={refreshInsights}
        />
      )}

      {/* Cross-Platform Overview Charts (Legacy charts) */}
      {(activeTab === 'all' || activeTab === 'difficulty' || activeTab === 'comparison') && dashboardData && (
        <OverviewCharts data={dashboardData} />
      )}

      {/* Historical Growth & Snapshots Section */}
      {(activeTab === 'all' || activeTab === 'historical') && (
        <HistoricalAnalyticsSection />
      )}
    </div>
  );
}

export default AnalyticsPage;
