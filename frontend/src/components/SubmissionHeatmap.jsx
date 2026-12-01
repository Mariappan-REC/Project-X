import React, { useState, useMemo } from 'react';
import { Calendar, Flame, Trophy, Info } from 'lucide-react';

/**
 * Normalizes input calendar data into a Map<YYYY-MM-DD, count>
 * Handles both Unix timestamp (seconds) keys and YYYY-MM-DD keys.
 */
function normalizeCalendar(calendarData) {
  const map = new Map();
  if (!calendarData) return map;

  for (const [key, count] of Object.entries(calendarData)) {
    const numCount = Number(count) || 0;
    if (numCount <= 0) continue;

    // Check if key is Unix timestamp (seconds or milliseconds)
    const asNum = Number(key);
    if (!Number.isNaN(asNum) && asNum > 100000000) {
      const epochMs = asNum > 9999999999 ? asNum : asNum * 1000;
      const date = new Date(epochMs);
      const iso = date.toISOString().split('T')[0];
      map.set(iso, (map.get(iso) || 0) + numCount);
    } else {
      // Key is already a date string (e.g. "2026-04-02")
      map.set(key, (map.get(key) || 0) + numCount);
    }
  }

  return map;
}

function getIntensityLevel(count) {
  if (!count || count <= 0) return 0;
  if (count <= 2) return 1;
  if (count <= 5) return 2;
  if (count <= 9) return 3;
  return 4;
}

export function SubmissionHeatmap({
  title = 'Submission Activity Heatmap',
  calendar,
  activeYears,
  totalActiveDays,
  streak,
  maxStreak,
  loading = false,
  username,
  className = '',
}) {
  const normalizedData = useMemo(() => normalizeCalendar(calendar), [calendar]);

  // Determine available years from data or activeYears prop
  const availableYears = useMemo(() => {
    const yearsSet = new Set(activeYears || []);
    for (const dateStr of normalizedData.keys()) {
      const yr = Number(dateStr.split('-')[0]);
      if (!Number.isNaN(yr)) yearsSet.add(yr);
    }
    const list = Array.from(yearsSet).sort((a, b) => b - a);
    return list;
  }, [activeYears, normalizedData]);

  const [selectedYear, setSelectedYear] = useState('LAST_12_MONTHS');
  const [hoveredCell, setHoveredCell] = useState(null);
  const [todayDate] = useState(() => new Date());

  // Generate date grid for either the past 365 days (ending today) or a full calendar year
  const { weeks, monthLabels, periodSubmissions, periodActiveDays, periodMaxStreak, periodCurrentStreak } = useMemo(() => {
    let startDate;
    let endDate;
    const now = todayDate;

    if (selectedYear === 'LAST_12_MONTHS') {
      endDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate()));
      startDate = new Date(endDate);
      startDate.setUTCDate(startDate.getUTCDate() - 364);
    } else {
      const yr = Number(selectedYear);
      startDate = new Date(Date.UTC(yr, 0, 1));
      // If it's current year, end today; else Dec 31
      if (yr === now.getUTCFullYear()) {
        endDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate()));
      } else {
        endDate = new Date(Date.UTC(yr, 11, 31));
      }
    }

    // Align start date to previous Sunday
    const gridStart = new Date(startDate);
    gridStart.setUTCDate(gridStart.getUTCDate() - gridStart.getUTCDay());

    // Align end date to next Saturday
    const gridEnd = new Date(endDate);
    gridEnd.setUTCDate(gridEnd.getUTCDate() + (6 - gridEnd.getUTCDay()));

    const weeksList = [];
    let currentWeek = [];
    const months = [];
    let lastMonth = -1;

    let totalSubs = 0;
    let activeDaysCount = 0;
    let currentStreakCount = 0;
    let longestStreak = 0;
    let tempStreak = 0;

    const cursor = new Date(gridStart);
    let colIndex = 0;

    while (cursor <= gridEnd) {
      const iso = cursor.toISOString().split('T')[0];
      const isWithinPeriod = cursor >= startDate && cursor <= endDate;
      const count = isWithinPeriod ? (normalizedData.get(iso) || 0) : 0;

      if (isWithinPeriod) {
        totalSubs += count;
        if (count > 0) {
          activeDaysCount++;
          tempStreak++;
          longestStreak = Math.max(longestStreak, tempStreak);
        } else {
          tempStreak = 0;
        }
      }

      const dayOfWeek = cursor.getUTCDay(); // 0 is Sunday, 6 is Saturday
      const currentMonth = cursor.getUTCMonth();

      if (dayOfWeek === 0 && currentMonth !== lastMonth && isWithinPeriod) {
        const monthName = cursor.toLocaleString('en-US', { month: 'short', timeZone: 'UTC' });
        months.push({ colIndex, name: monthName });
        lastMonth = currentMonth;
      }

      currentWeek.push({
        date: iso,
        dateObj: new Date(cursor),
        count,
        level: isWithinPeriod ? getIntensityLevel(count) : 0,
        isWithinPeriod,
        dayOfWeek,
      });

      if (currentWeek.length === 7) {
        weeksList.push(currentWeek);
        currentWeek = [];
        colIndex++;
      }

      cursor.setUTCDate(cursor.getUTCDate() + 1);
    }

    if (currentWeek.length > 0) {
      weeksList.push(currentWeek);
    }

    currentStreakCount = tempStreak;

    return {
      weeks: weeksList,
      monthLabels: months,
      periodSubmissions: totalSubs,
      periodActiveDays: activeDaysCount,
      periodMaxStreak: longestStreak,
      periodCurrentStreak: currentStreakCount,
    };
  }, [selectedYear, normalizedData, todayDate]);

  const displayMaxStreak = maxStreak || periodMaxStreak;
  const displayCurrentStreak = streak !== null && streak !== undefined ? streak : periodCurrentStreak;
  const displayActiveDays = totalActiveDays || periodActiveDays;

  return (
    <div className={`p-6 rounded-xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] shadow-xs space-y-5 ${className}`}>
      {/* Header bar */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-white flex items-center gap-2">
              <Calendar className="w-4 h-4 text-emerald-500" />
              <span>{title}</span>
            </h3>
            <span className="text-[11px] px-2 py-0.5 rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 font-mono font-medium border border-emerald-500/20">
              {username ? `@${username}` : 'Activity'}
            </span>
          </div>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
            Daily problem solving intensity and consistency tracking
          </p>
        </div>

        {/* Year Filter Controls */}
        <div className="flex items-center gap-1.5 self-start sm:self-center">
          <button
            type="button"
            onClick={() => setSelectedYear('LAST_12_MONTHS')}
            className={`px-3 py-1 rounded-lg text-xs font-medium transition-all ${
              selectedYear === 'LAST_12_MONTHS'
                ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border border-emerald-500/30'
                : 'text-slate-500 hover:text-slate-800 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800'
            }`}
          >
            Last 12 Months
          </button>

          {availableYears.map((yr) => (
            <button
              key={yr}
              type="button"
              onClick={() => setSelectedYear(String(yr))}
              className={`px-2.5 py-1 rounded-lg text-xs font-medium transition-all font-mono ${
                selectedYear === String(yr)
                  ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border border-emerald-500/30'
                  : 'text-slate-500 hover:text-slate-800 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800'
              }`}
            >
              {yr}
            </button>
          ))}
        </div>
      </div>

      {/* Summary KPI Strip */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 p-3.5 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04]">
        <div className="space-y-0.5">
          <span className="text-[10px] text-slate-400 uppercase tracking-wider font-semibold block">
            Submissions in Period
          </span>
          <span className="text-xl font-extrabold text-slate-900 dark:text-white font-mono">
            {loading ? '...' : periodSubmissions.toLocaleString()}
          </span>
        </div>

        <div className="space-y-0.5">
          <span className="text-[10px] text-slate-400 uppercase tracking-wider font-semibold block">
            Active Days
          </span>
          <span className="text-xl font-extrabold text-emerald-600 dark:text-emerald-400 font-mono">
            {loading ? '...' : displayActiveDays.toLocaleString()}
          </span>
        </div>

        <div className="space-y-0.5">
          <span className="text-[10px] text-slate-400 uppercase tracking-wider font-semibold block flex items-center gap-1">
            <Flame className="w-3 h-3 text-orange-500" />
            <span>Current Streak</span>
          </span>
          <span className="text-xl font-extrabold text-orange-600 dark:text-orange-400 font-mono">
            {loading ? '...' : (displayCurrentStreak === 1 ? '1 day' : `${displayCurrentStreak} days`)}
          </span>
        </div>

        <div className="space-y-0.5">
          <span className="text-[10px] text-slate-400 uppercase tracking-wider font-semibold block flex items-center gap-1">
            <Trophy className="w-3 h-3 text-amber-500" />
            <span>Max Streak</span>
          </span>
          <span className="text-xl font-extrabold text-amber-600 dark:text-amber-400 font-mono">
            {loading ? '...' : (displayMaxStreak === 1 ? '1 day' : `${displayMaxStreak} days`)}
          </span>
        </div>
      </div>

      {/* Heatmap Grid Visual */}
      <div className="overflow-x-auto pb-2 focus:outline-hidden">
        <div className="min-w-[760px] select-none">
          {/* Months Header */}
          <div className="flex text-[11px] text-slate-400 dark:text-slate-500 pl-8 mb-1.5 h-4 relative">
            {monthLabels.map((m, idx) => (
              <span
                key={idx}
                className="absolute"
                style={{ left: `${m.colIndex * 14 + 32}px` }}
              >
                {m.name}
              </span>
            ))}
          </div>

          {/* Days & Week Columns */}
          <div className="flex gap-1" role="grid" aria-label="Submission Activity Heatmap">
            {/* Weekday labels column */}
            <div className="flex flex-col gap-1 pr-2 text-[10px] text-slate-400 dark:text-slate-500 w-6 justify-between pt-0.5 pb-0.5 font-medium">
              <span className="h-2.5 leading-none">Sun</span>
              <span className="h-2.5 leading-none">Tue</span>
              <span className="h-2.5 leading-none">Thu</span>
              <span className="h-2.5 leading-none">Sat</span>
            </div>

            {/* Weeks Columns */}
            {weeks.map((week, wIdx) => (
              <div key={wIdx} className="flex flex-col gap-1" role="row">
                {week.map((cell, dIdx) => {
                  let colorClass = 'bg-slate-100 dark:bg-white/[0.04] border border-transparent';
                  if (cell.level === 1) {
                    colorClass = 'bg-emerald-300 dark:bg-[#0e4429] border border-emerald-400/40 dark:border-emerald-700/50';
                  } else if (cell.level === 2) {
                    colorClass = 'bg-emerald-400 dark:bg-[#006d32] border border-emerald-500/40 dark:border-emerald-600/50';
                  } else if (cell.level === 3) {
                    colorClass = 'bg-emerald-500 dark:bg-[#26a641] border border-emerald-600/50 dark:border-emerald-500/50';
                  } else if (cell.level === 4) {
                    colorClass = 'bg-emerald-600 dark:bg-[#39d353] border border-emerald-700/60 dark:border-emerald-400/60';
                  }

                  if (!cell.isWithinPeriod) {
                    colorClass = 'opacity-0 pointer-events-none';
                  }

                  return (
                    <button
                      key={dIdx}
                      type="button"
                      role="gridcell"
                      aria-label={`${cell.date}: ${cell.count} submissions`}
                      tabIndex={cell.isWithinPeriod ? 0 : -1}
                      onMouseEnter={(e) => {
                        if (!cell.isWithinPeriod) return;
                        const rect = e.currentTarget.getBoundingClientRect();
                        setHoveredCell({
                          date: cell.date,
                          count: cell.count,
                          x: rect.left + rect.width / 2,
                          y: rect.top - 8,
                        });
                      }}
                      onMouseLeave={() => setHoveredCell(null)}
                      onFocus={(e) => {
                        if (!cell.isWithinPeriod) return;
                        const rect = e.currentTarget.getBoundingClientRect();
                        setHoveredCell({
                          date: cell.date,
                          count: cell.count,
                          x: rect.left + rect.width / 2,
                          y: rect.top - 8,
                        });
                      }}
                      onBlur={() => setHoveredCell(null)}
                      className={`w-2.5 h-2.5 rounded-[2px] transition-transform hover:scale-125 focus:scale-125 focus:outline-hidden focus:ring-1 focus:ring-emerald-400 ${colorClass}`}
                    />
                  );
                })}
              </div>
            ))}
          </div>

          {/* Footer Legend */}
          <div className="flex items-center justify-between text-xs text-slate-500 dark:text-slate-400 pt-3 mt-2 border-t border-slate-100 dark:border-white/[0.04]">
            <div className="flex items-center gap-1.5 text-[11px]">
              <Info className="w-3.5 h-3.5 text-slate-400" />
              <span>Hover or focus cells to inspect exact daily submission timestamps</span>
            </div>

            <div className="flex items-center gap-1.5 text-[11px]">
              <span>Less</span>
              <div className="w-2.5 h-2.5 rounded-[2px] bg-slate-100 dark:bg-white/[0.04]" />
              <div className="w-2.5 h-2.5 rounded-[2px] bg-emerald-300 dark:bg-[#0e4429]" />
              <div className="w-2.5 h-2.5 rounded-[2px] bg-emerald-400 dark:bg-[#006d32]" />
              <div className="w-2.5 h-2.5 rounded-[2px] bg-emerald-500 dark:bg-[#26a641]" />
              <div className="w-2.5 h-2.5 rounded-[2px] bg-emerald-600 dark:bg-[#39d353]" />
              <span>More</span>
            </div>
          </div>
        </div>
      </div>

      {/* Floating Tooltip Portal */}
      {hoveredCell && (
        <div
          className="fixed z-50 pointer-events-none transform -translate-x-1/2 -translate-y-full px-2.5 py-1.5 rounded-lg bg-slate-900 dark:bg-slate-800 text-white text-[11px] font-medium shadow-xl border border-slate-700/80 whitespace-nowrap animate-fade-in"
          style={{ left: `${hoveredCell.x}px`, top: `${hoveredCell.y}px` }}
        >
          <div className="font-semibold text-emerald-400">
            {hoveredCell.count === 0 ? 'No submissions' : `${hoveredCell.count} ${hoveredCell.count === 1 ? 'submission' : 'submissions'}`}
          </div>
          <div className="text-slate-300 text-[10px]">
            {new Date(hoveredCell.date).toLocaleDateString('en-US', {
              weekday: 'short',
              month: 'short',
              day: 'numeric',
              year: 'numeric',
              timeZone: 'UTC',
            })}
          </div>
        </div>
      )}
    </div>
  );
}
