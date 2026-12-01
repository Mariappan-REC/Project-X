import React, { useState } from 'react';
import { X, Upload, FileCode, Download, Check, AlertCircle } from 'lucide-react';

const SAMPLE_TEMPLATE = {
  username: "user_projectx",
  solved: 337,
  easySolved: 222,
  mediumSolved: 106,
  hardSolved: 9,
  ranking: 440514,
  avatarUrl: "https://assets.leetcode.com/users/default_avatar.png",
  acceptedSubmissions: 551,
  totalSubmissions: 784,
  pastYearSubmissions: 784,
  acceptanceRate: 70.28,
  totalAvailableQuestions: 4123,
  easyAvailableQuestions: 978,
  mediumAvailableQuestions: 2152,
  hardAvailableQuestions: 993,
  contestRating: 1368.90,
  contestGlobalRanking: 801268,
  contestParticipationCount: 3,
  totalActiveDays: 178,
  streak: 0,
  maxStreak: 104,
  activeYears: [2026],
  submissionCalendar: {
    "1775088000": 1,
    "1775174400": 1,
    "1775260800": 1,
    "1775347200": 3,
    "1775433600": 7,
    "1775520000": 3,
    "1775606400": 2,
    "1775692800": 1,
    "1775779200": 2
  },
  badgesCount: 2,
  badges: [
    {
      id: "10318080",
      name: "Annual Badge",
      displayName: "100 Days Badge 2026",
      icon: "https://assets.leetcode.com/static_assets/others/100_1080_1080.png"
    },
    {
      id: "9839685",
      name: "Annual Badge",
      displayName: "50 Days Badge 2026",
      icon: "https://assets.leetcode.com/static_assets/others/50_1080_1080.png"
    }
  ],
  languages: [
    { languageName: "Python", solvedCount: 184 },
    { languageName: "Java", solvedCount: 96 },
    { languageName: "MySQL", solvedCount: 35 },
    { languageName: "C", solvedCount: 16 },
    { languageName: "Pandas", solvedCount: 13 }
  ],
  topicStats: [
    { topicName: "Array", solvedCount: 145 },
    { topicName: "Dynamic Programming", solvedCount: 82 },
    { topicName: "String", solvedCount: 76 }
  ],
  recentSubmissions: [
    {
      title: "Climbing Stairs",
      titleSlug: "climbing-stairs",
      timestamp: "1 hour ago",
      statusDisplay: "Accepted",
      lang: "Java"
    }
  ]
};

export function LeetCodeImportModal({ isOpen, onClose, onImport, currentStats }) {
  const [jsonText, setJsonText] = useState(
    currentStats
      ? JSON.stringify(currentStats, null, 2)
      : JSON.stringify(SAMPLE_TEMPLATE, null, 2)
  );
  const [parseError, setParseError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (!isOpen) return null;

  const handlePreFill = () => {
    setJsonText(JSON.stringify(SAMPLE_TEMPLATE, null, 2));
    setParseError(null);
  };

  const handleDownload = () => {
    const dataToExport = currentStats || SAMPLE_TEMPLATE;
    const blob = new Blob([JSON.stringify(dataToExport, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `leetcode-stats-${dataToExport.username || 'export'}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setParseError(null);

    let parsed;
    try {
      parsed = JSON.parse(jsonText);
    } catch (err) {
      setParseError('Invalid JSON format: ' + err.message);
      return;
    }

    if (!parsed.username || typeof parsed.username !== 'string' || parsed.username.trim() === '') {
      setParseError("The JSON payload must include a valid 'username' property.");
      return;
    }

    if (parsed.solved === undefined && parsed.easySolved === undefined) {
      setParseError("The JSON payload must include problem counts ('solved' or 'easySolved').");
      return;
    }

    try {
      setSubmitting(true);
      const success = await onImport(parsed);
      if (success) {
        onClose();
      }
    } catch (err) {
      setParseError(err.message || 'Import failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs">
      <div className="w-full max-w-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08] rounded-2xl shadow-2xl overflow-hidden flex flex-col max-h-[90vh]">
        {/* Header */}
        <div className="p-5 border-b border-slate-200 dark:border-white/[0.08] flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-lg bg-orange-500/10 text-orange-600 dark:text-orange-400">
              <Upload className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-slate-900 dark:text-white">
                Import Personal LeetCode Statistics
              </h3>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Paste structured JSON statistics including submission calendar and badges to establish verified personal data provenance
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <form onSubmit={handleSubmit} className="p-5 overflow-y-auto flex-1 space-y-4">
          <div className="flex items-center justify-between text-xs">
            <span className="font-semibold text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
              <FileCode className="w-4 h-4 text-purple-500" />
              <span>Statistics JSON Payload</span>
            </span>

            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={handlePreFill}
                className="px-2.5 py-1 rounded-md bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-300 font-medium transition-colors"
              >
                Load Template
              </button>

              <button
                type="button"
                onClick={handleDownload}
                className="px-2.5 py-1 rounded-md bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-300 font-medium transition-colors flex items-center gap-1"
              >
                <Download className="w-3 h-3" />
                <span>Export Current</span>
              </button>
            </div>
          </div>

          <textarea
            value={jsonText}
            onChange={(e) => {
              setJsonText(e.target.value);
              setParseError(null);
            }}
            rows={14}
            className="w-full p-3 font-mono text-xs rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-slate-100 focus:outline-hidden focus:border-purple-500"
            placeholder="Paste LeetCode statistics JSON..."
          />

          {parseError && (
            <div className="p-3 rounded-lg bg-rose-500/10 border border-rose-500/20 text-rose-600 dark:text-rose-400 text-xs flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" />
              <span>{parseError}</span>
            </div>
          )}

          <div className="text-[11px] text-slate-500 dark:text-slate-400 space-y-1 bg-slate-50 dark:bg-[#141823] p-3 rounded-lg border border-slate-200/60 dark:border-white/[0.04]">
            <p>&bull; <strong>Acceptance Rate:</strong> Automatically calculated as accepted submissions / total submissions (e.g. 551 / 784 = 70.28%).</p>
            <p>&bull; <strong>Submission Calendar:</strong> Supports timestamp-to-count mapping (e.g. <code className="font-mono text-purple-600 dark:text-purple-400">"1775088000": 3</code>) to generate contribution heatmaps.</p>
            <p>&bull; <strong>Local Persistence:</strong> Safely saved to <code className="font-mono text-purple-600 dark:text-purple-400">backend/data/leetcode-import.json</code> and excluded from git.</p>
          </div>

          {/* Footer Actions */}
          <div className="pt-2 flex items-center justify-end gap-3">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-4 py-2 rounded-xl text-xs font-medium text-slate-600 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
            >
              Cancel
            </button>

            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 rounded-xl text-xs font-semibold bg-orange-600 hover:bg-orange-500 text-white shadow-xs transition-colors flex items-center gap-1.5"
            >
              {submitting ? (
                <span>Validating...</span>
              ) : (
                <>
                  <Check className="w-4 h-4" />
                  <span>Import & Verify</span>
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
