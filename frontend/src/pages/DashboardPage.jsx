import React from 'react';
import { useDashboard } from '../hooks/useDashboard';
import { SampleDataBanner } from '../components/SampleDataBanner';
import { OverviewMetrics } from '../components/OverviewMetrics';
import { OverviewCharts } from '../components/OverviewCharts';
import { OverviewMilestoneCard } from '../components/OverviewMilestoneCard';
import { HistoricalProgressCard } from '../components/HistoricalProgressCard';
import { LeetCodeCard, GeeksForGeeksCard, CodeChefCard } from '../components/PlatformCards';
import { SkeletonCard } from '../components/SkeletonCard';
import { ErrorMessage } from '../components/ErrorMessage';
import { LayoutGrid } from 'lucide-react';

export function DashboardPage() {
  const { data, loading, error, refresh } = useDashboard();

  return (
    <div className="space-y-6">
      {/* Sample Data Notice */}
      <SampleDataBanner />

      {/* Backend Communication Error Banner */}
      {error && (
        <ErrorMessage
          message={error}
          onRetry={refresh}
        />
      )}

      {/* Overview Top Metric Cards */}
      <OverviewMetrics data={data} />

      {/* Interactive Visualizations */}
      {data && <OverviewCharts data={data} />}

      {/* Next Milestone Card */}
      <OverviewMilestoneCard platform="ALL" />

      {/* Historical Progress Section */}
      <HistoricalProgressCard />

      {/* Platform Cards Section */}
      <div>
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2">
            <LayoutGrid className="w-4 h-4 text-purple-600 dark:text-purple-400" />
            <h2 className="text-sm font-semibold tracking-tight text-slate-900 dark:text-white">
              Platform Breakdown
            </h2>
          </div>
          <span className="text-xs text-slate-500 dark:text-slate-400 font-mono">
            {data ? `${data.totalSolved} Problems Total` : 'Loading...'}
          </span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {loading && !data ? (
            <>
              <SkeletonCard />
              <SkeletonCard />
              <SkeletonCard />
            </>
          ) : (
            <>
              <LeetCodeCard data={data?.leetcode} />
              <GeeksForGeeksCard data={data?.geeksforgeeks} />
              <CodeChefCard data={data?.codechef} />
            </>
          )}
        </div>
      </div>
    </div>
  );
}
