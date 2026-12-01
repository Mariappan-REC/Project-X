import React from 'react';
import { 
  ResponsiveContainer, 
  PieChart, 
  Pie, 
  Cell, 
  Tooltip, 
  Legend, 
  BarChart, 
  Bar, 
  XAxis, 
  YAxis, 
  CartesianGrid 
} from 'recharts';
import { useTheme } from '../context/ThemeContext';
import { PLATFORM_COLORS } from '../utils/constants';

function ChartTooltip({ active, payload, isDark }) {
  if (active && payload && payload.length) {
    const item = payload[0];
    const tooltipBg = isDark ? '#151924' : '#ffffff';
    const tooltipBorder = isDark ? 'rgba(255, 255, 255, 0.1)' : '#e2e8f0';
    const tooltipText = isDark ? '#f8fafc' : '#0f172a';

    return (
      <div 
        className="px-3 py-2 rounded-lg text-xs shadow-xl font-medium border"
        style={{
          backgroundColor: tooltipBg,
          borderColor: tooltipBorder,
          color: tooltipText,
        }}
      >
        <div className="flex items-center gap-2">
          <span 
            className="w-2.5 h-2.5 rounded-full" 
            style={{ backgroundColor: item.payload?.color || item.payload?.fill || item.color }} 
          />
          <span>{item.name || item.payload?.platform}:</span>
          <span className="font-bold font-mono">{item.value}</span>
        </div>
      </div>
    );
  }
  return null;
}

export function OverviewCharts({ data }) {
  const { isDark } = useTheme();

  if (!data) return null;

  const platformDistribution = [
    { name: 'LeetCode', value: data.leetcode?.solved || 0, color: PLATFORM_COLORS.LEETCODE },
    { name: 'GeeksforGeeks', value: data.geeksforgeeks?.solved || 0, color: PLATFORM_COLORS.GEEKSFORGEEKS },
    { name: 'CodeChef', value: data.codechef?.solved || 0, color: PLATFORM_COLORS.CODECHEF },
  ];

  const difficultyData = [
    { name: 'Easy', count: data.leetcode?.easySolved || 0, fill: '#10b981' },
    { name: 'Medium', count: data.leetcode?.mediumSolved || 0, fill: '#f59e0b' },
    { name: 'Hard', count: data.leetcode?.hardSolved || 0, fill: '#ef4444' },
  ];

  const leetcodeDifficultyTotal = difficultyData.reduce((sum, item) => sum + (item.count || 0), 0);

  const comparisonData = [
    { platform: 'LeetCode', solved: data.leetcode?.solved || 0, fill: PLATFORM_COLORS.LEETCODE },
    { platform: 'GeeksforGeeks', solved: data.geeksforgeeks?.solved || 0, fill: PLATFORM_COLORS.GEEKSFORGEEKS },
    { platform: 'CodeChef', solved: data.codechef?.solved || 0, fill: PLATFORM_COLORS.CODECHEF },
  ];

  const gridStroke = isDark ? 'rgba(255, 255, 255, 0.05)' : '#f1f5f9';
  const axisColor = isDark ? '#64748b' : '#94a3b8';

  return (
    <div className="grid grid-cols-1 lg:grid-cols-3 gap-6 mb-8">
      {/* 1. Platform Distribution Doughnut Chart */}
      <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col justify-between">
        <div>
          <div className="flex items-center justify-between mb-1">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
              Platform Distribution
            </h3>
            <span className="text-[11px] text-slate-500 font-mono">
              Total {data.totalSolved}
            </span>
          </div>
          <p className="text-xs text-slate-500 dark:text-slate-400 mb-4">
            Percentage contribution by coding platform
          </p>
        </div>

        <div className="h-64 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <PieChart>
              <Pie
                data={platformDistribution}
                cx="50%"
                cy="50%"
                innerRadius={60}
                outerRadius={85}
                paddingAngle={4}
                dataKey="value"
              >
                {platformDistribution.map((entry, index) => (
                  <Cell key={`cell-${index}`} fill={entry.color} stroke={isDark ? '#0f1219' : '#ffffff'} strokeWidth={2} />
                ))}
              </Pie>
              <Tooltip content={<ChartTooltip isDark={isDark} />} />
              <Legend 
                verticalAlign="bottom" 
                height={36} 
                iconType="circle"
                wrapperStyle={{ fontSize: '11px', paddingTop: '10px' }}
              />
            </PieChart>
          </ResponsiveContainer>
        </div>
      </div>

      {/* 2. LeetCode Difficulty Breakdown Bar Chart */}
      <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col justify-between">
        <div>
          <div className="flex items-center justify-between mb-1">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
              LeetCode Difficulty
            </h3>
            <span className="text-[11px] text-orange-500 font-mono font-medium">
              {leetcodeDifficultyTotal} Solved
            </span>
          </div>
          <p className="text-xs text-slate-500 dark:text-slate-400 mb-4">
            Categorized by problem complexity level
          </p>
        </div>

        <div className="h-64 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={difficultyData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
              <CartesianGrid strokeDasharray="3 3" stroke={gridStroke} vertical={false} />
              <XAxis dataKey="name" tick={{ fontSize: 11, fill: axisColor }} axisLine={false} tickLine={false} />
              <YAxis tick={{ fontSize: 11, fill: axisColor }} axisLine={false} tickLine={false} />
              <Tooltip content={<ChartTooltip isDark={isDark} />} />
              <Bar dataKey="count" radius={[4, 4, 0, 0]}>
                {difficultyData.map((entry, index) => (
                  <Cell key={`diff-cell-${index}`} fill={entry.fill} />
                ))}
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>

      {/* 3. Platform Comparison Bar Chart */}
      <div className="p-5 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs flex flex-col justify-between">
        <div>
          <div className="flex items-center justify-between mb-1">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
              Cross-Platform Volume
            </h3>
            <span className="text-[11px] text-purple-500 font-mono font-medium">
              3 Platforms
            </span>
          </div>
          <p className="text-xs text-slate-500 dark:text-slate-400 mb-4">
            Comparison of solved counts across sources
          </p>
        </div>

        <div className="h-64 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={comparisonData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
              <CartesianGrid strokeDasharray="3 3" stroke={gridStroke} vertical={false} />
              <XAxis dataKey="platform" tick={{ fontSize: 11, fill: axisColor }} axisLine={false} tickLine={false} />
              <YAxis tick={{ fontSize: 11, fill: axisColor }} axisLine={false} tickLine={false} />
              <Tooltip content={<ChartTooltip isDark={isDark} />} />
              <Bar dataKey="solved" radius={[4, 4, 0, 0]}>
                {comparisonData.map((entry, index) => (
                  <Cell key={`comp-cell-${index}`} fill={entry.fill} />
                ))}
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  );
}
