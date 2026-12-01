import React, { useState } from 'react';
import { 
  X, 
  Upload, 
  FileCode, 
  Download, 
  Check, 
  AlertCircle, 
  Edit3, 
  FileText, 
  Calculator
} from 'lucide-react';

const SAMPLE_GFG_TEMPLATE = {
  username: "user_projectx",
  profileUrl: "https://www.geeksforgeeks.org/user/user_projectx/",
  score: 1450,
  monthlyScore: 85,
  instituteRank: 12,
  schoolSolved: 45,
  basicSolved: 85,
  easySolved: 110,
  mediumSolved: 65,
  hardSolved: 15,
  school: 45,
  basic: 85,
  easy: 110,
  medium: 65,
  hard: 15,
  solved: 320,
  currentStreak: 5,
  maxStreak: 42,
  totalActiveDays: 98,
  potdStreak: 14,
  longestPotdStreak: 30,
  badgesCount: 2,
  badges: [
    {
      id: "gfg-potd-streak",
      name: "POTD Streak",
      displayName: "POTD Explorer",
      icon: "https://media.geeksforgeeks.org/img-practice/potd-badge.png"
    },
    {
      id: "gfg-100-club",
      name: "Problem Solver",
      displayName: "100+ Problems Club",
      icon: "https://media.geeksforgeeks.org/img-practice/solver-badge.png"
    }
  ],
  languages: [
    { languageName: "Java", solvedCount: 180 },
    { languageName: "C++", solvedCount: 95 },
    { languageName: "Python", solvedCount: 45 }
  ],
  topicStats: [
    { topicName: "Data Structures", solvedCount: 160 },
    { topicName: "Algorithms", solvedCount: 110 },
    { topicName: "Dynamic Programming", solvedCount: 50 }
  ],
  recentSubmissions: [
    {
      title: "Subarray with given sum",
      titleSlug: "subarray-with-given-sum",
      timestamp: "2 hours ago",
      statusDisplay: "Accepted",
      lang: "Java"
    },
    {
      title: "Kadane's Algorithm",
      titleSlug: "kadanes-algorithm",
      timestamp: "1 day ago",
      statusDisplay: "Accepted",
      lang: "Java"
    }
  ]
};

function GeeksForGeeksModalContent({ onClose, onImport, currentStats }) {
  const [activeTab, setActiveTab] = useState('manual'); // 'manual' or 'json'
  const [submitting, setSubmitting] = useState(false);
  const [parseError, setParseError] = useState(null);

  const initialStats = currentStats || SAMPLE_GFG_TEMPLATE;

  // Manual Form States initialized directly
  const [formHandle, setFormHandle] = useState(initialStats.username || '');
  const [formProfileUrl, setFormProfileUrl] = useState(
    initialStats.profileUrl || (initialStats.username ? `https://www.geeksforgeeks.org/user/${initialStats.username}/` : '')
  );
  const [formScore, setFormScore] = useState(initialStats.score || 0);
  const [formMonthlyScore, setFormMonthlyScore] = useState(initialStats.monthlyScore || 0);
  const [formInstituteRank, setFormInstituteRank] = useState(
    initialStats.instituteRank !== undefined && initialStats.instituteRank !== null ? String(initialStats.instituteRank) : ''
  );
  
  // Complexity Breakdown
  const [formSchool, setFormSchool] = useState(initialStats.schoolSolved ?? initialStats.school ?? 0);
  const [formBasic, setFormBasic] = useState(initialStats.basicSolved ?? initialStats.basic ?? 0);
  const [formEasy, setFormEasy] = useState(initialStats.easySolved ?? initialStats.easy ?? 0);
  const [formMedium, setFormMedium] = useState(initialStats.mediumSolved ?? initialStats.medium ?? 0);
  const [formHard, setFormHard] = useState(initialStats.hardSolved ?? initialStats.hard ?? 0);

  // Activity & Streaks
  const [formStreak, setFormStreak] = useState(initialStats.streak ?? initialStats.currentStreak ?? 0);
  const [formMaxStreak, setFormMaxStreak] = useState(initialStats.maxStreak || 0);
  const [formActiveDays, setFormActiveDays] = useState(initialStats.totalActiveDays || 0);
  const [formPotdStreak, setFormPotdStreak] = useState(initialStats.potdStreak || 0);

  // JSON Tab State initialized directly
  const [jsonText, setJsonText] = useState(() => JSON.stringify(initialStats, null, 2));

  // Real-time calculated solved sum
  const calculatedTotal =
    (Number(formSchool) || 0) +
    (Number(formBasic) || 0) +
    (Number(formEasy) || 0) +
    (Number(formMedium) || 0) +
    (Number(formHard) || 0);

  const handleManualSubmit = async (e) => {
    e.preventDefault();
    setParseError(null);

    const cleanHandle = formHandle.trim();
    if (!cleanHandle) {
      setParseError('Please enter a valid GeeksforGeeks username or handle.');
      return;
    }

    const payload = {
      username: cleanHandle,
      profileUrl: formProfileUrl.trim() || `https://www.geeksforgeeks.org/user/${cleanHandle}/`,
      score: Number(formScore) || 0,
      monthlyScore: Number(formMonthlyScore) || 0,
      instituteRank: formInstituteRank.trim() ? Number(formInstituteRank) : null,
      schoolSolved: Number(formSchool) || 0,
      basicSolved: Number(formBasic) || 0,
      easySolved: Number(formEasy) || 0,
      mediumSolved: Number(formMedium) || 0,
      hardSolved: Number(formHard) || 0,
      school: Number(formSchool) || 0,
      basic: Number(formBasic) || 0,
      easy: Number(formEasy) || 0,
      medium: Number(formMedium) || 0,
      hard: Number(formHard) || 0,
      solved: calculatedTotal,
      currentStreak: Number(formStreak) || 0,
      streak: Number(formStreak) || 0,
      maxStreak: Number(formMaxStreak) || 0,
      totalActiveDays: Number(formActiveDays) || 0,
      potdStreak: Number(formPotdStreak) || 0,
      badgesCount: currentStats?.badgesCount || 0,
      badges: currentStats?.badges || [],
      languages: currentStats?.languages || [],
      topicStats: currentStats?.topicStats || [],
      recentSubmissions: currentStats?.recentSubmissions || [],
      submissionCalendar: currentStats?.submissionCalendar || {},
    };

    setSubmitting(true);
    try {
      const ok = await onImport(payload);
      if (ok) {
        onClose();
      } else {
        setParseError('Import failed. Please check the backend connection.');
      }
    } catch (err) {
      setParseError(err.message || 'Failed to submit manual statistics.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleJsonSubmit = async (e) => {
    e.preventDefault();
    setParseError(null);

    let parsed;
    try {
      parsed = JSON.parse(jsonText);
    } catch {
      setParseError('Invalid JSON format. Please verify syntax, brackets and quotation marks.');
      return;
    }

    if (!parsed || typeof parsed !== 'object') {
      setParseError('JSON payload must be an object.');
      return;
    }

    if (!parsed.username || typeof parsed.username !== 'string') {
      setParseError("JSON payload must contain a 'username' string property.");
      return;
    }

    setSubmitting(true);
    try {
      const ok = await onImport(parsed);
      if (ok) {
        onClose();
      } else {
        setParseError('Import failed. Please verify the JSON schema.');
      }
    } catch (err) {
      setParseError(err.message || 'Failed to import JSON data.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleFileUpload = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;

    const reader = new FileReader();
    reader.onload = (event) => {
      try {
        const text = event.target?.result;
        JSON.parse(text); // validate parse
        setJsonText(text);
        setParseError(null);
      } catch {
        setParseError('Selected file is not valid JSON.');
      }
    };
    reader.readAsText(file);
  };

  const handleDownloadTemplate = () => {
    const dataToExport = currentStats || SAMPLE_GFG_TEMPLATE;
    const blob = new Blob([JSON.stringify(dataToExport, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `geeksforgeeks-stats-${dataToExport.username || 'export'}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in">
      <div className="relative w-full max-w-2xl max-h-[90vh] flex flex-col rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] shadow-2xl overflow-hidden">
        {/* Modal Header */}
        <div className="px-6 py-4 border-b border-slate-100 dark:border-white/[0.08] flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-lg bg-emerald-500/10 border border-emerald-500/25 flex items-center justify-center text-emerald-600 dark:text-emerald-400">
              <FileCode className="w-4 h-4" />
            </div>
            <div>
              <h3 className="font-bold text-slate-900 dark:text-white text-base">
                GeeksforGeeks Statistics Sync & Import
              </h3>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Update or import your verified personal coding metrics
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/[0.05] transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Tab Switcher */}
        <div className="px-6 pt-3 pb-2 border-b border-slate-100 dark:border-white/[0.06] flex items-center gap-2">
          <button
            type="button"
            onClick={() => setActiveTab('manual')}
            className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-all ${
              activeTab === 'manual'
                ? 'bg-emerald-600 text-white shadow-xs'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-white/[0.05]'
            }`}
          >
            <Edit3 className="w-3.5 h-3.5" />
            <span>Manual Entry Form (Beginner-Friendly)</span>
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('json')}
            className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-all ${
              activeTab === 'json'
                ? 'bg-emerald-600 text-white shadow-xs'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-white/[0.05]'
            }`}
          >
            <FileText className="w-3.5 h-3.5" />
            <span>Structured JSON Import</span>
          </button>
        </div>

        {/* Modal Body */}
        <div className="p-6 overflow-y-auto space-y-4 text-xs">
          {/* Error Banner */}
          {parseError && (
            <div className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/25 text-rose-700 dark:text-rose-400 flex items-start gap-2">
              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
              <span>{parseError}</span>
            </div>
          )}

          {activeTab === 'manual' ? (
            /* MANUAL FORM TAB */
            <form id="gfg-manual-form" onSubmit={handleManualSubmit} className="space-y-4">
              {/* Account Credentials */}
              <div className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-3">
                <span className="font-semibold text-slate-800 dark:text-slate-200 block text-xs">
                  Account Details
                </span>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Handle / Username <span className="text-rose-500">*</span>
                    </label>
                    <input
                      type="text"
                      value={formHandle}
                      onChange={(e) => setFormHandle(e.target.value)}
                      placeholder="e.g. user_projectx"
                      required
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Profile URL (Optional)
                    </label>
                    <input
                      type="url"
                      value={formProfileUrl}
                      onChange={(e) => setFormProfileUrl(e.target.value)}
                      placeholder="https://www.geeksforgeeks.org/user/..."
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white text-xs focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                </div>
              </div>

              {/* Coding Scores & Ranking */}
              <div className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-3">
                <span className="font-semibold text-slate-800 dark:text-slate-200 block text-xs">
                  Scores & Ranking
                </span>
                <div className="grid grid-cols-3 gap-3">
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Coding Score
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formScore}
                      onChange={(e) => setFormScore(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Monthly Score
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formMonthlyScore}
                      onChange={(e) => setFormMonthlyScore(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Institute Rank
                    </label>
                    <input
                      type="number"
                      min="1"
                      value={formInstituteRank}
                      onChange={(e) => setFormInstituteRank(e.target.value)}
                      placeholder="e.g. 12"
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                </div>
              </div>

              {/* Difficulty Breakdown with Auto-Sum */}
              <div className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-3">
                <div className="flex items-center justify-between">
                  <span className="font-semibold text-slate-800 dark:text-slate-200 text-xs">
                    Difficulty Breakdown (Auto-Calculates Total)
                  </span>
                  <div className="flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 font-mono font-bold border border-emerald-500/30">
                    <Calculator className="w-3.5 h-3.5" />
                    <span>Total Solved: {calculatedTotal}</span>
                  </div>
                </div>

                <div className="grid grid-cols-2 sm:grid-cols-5 gap-2.5">
                  <div className="p-2.5 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08]">
                    <span className="text-[10px] text-sky-600 dark:text-sky-400 font-semibold block mb-1">School</span>
                    <input
                      type="number"
                      min="0"
                      value={formSchool}
                      onChange={(e) => setFormSchool(e.target.value)}
                      className="w-full px-2 py-1.5 rounded-md bg-slate-50 dark:bg-[#141823] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono text-center focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>

                  <div className="p-2.5 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08]">
                    <span className="text-[10px] text-teal-600 dark:text-teal-400 font-semibold block mb-1">Basic</span>
                    <input
                      type="number"
                      min="0"
                      value={formBasic}
                      onChange={(e) => setFormBasic(e.target.value)}
                      className="w-full px-2 py-1.5 rounded-md bg-slate-50 dark:bg-[#141823] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono text-center focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>

                  <div className="p-2.5 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08]">
                    <span className="text-[10px] text-emerald-600 dark:text-emerald-400 font-semibold block mb-1">Easy</span>
                    <input
                      type="number"
                      min="0"
                      value={formEasy}
                      onChange={(e) => setFormEasy(e.target.value)}
                      className="w-full px-2 py-1.5 rounded-md bg-slate-50 dark:bg-[#141823] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono text-center focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>

                  <div className="p-2.5 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08]">
                    <span className="text-[10px] text-amber-600 dark:text-amber-400 font-semibold block mb-1">Medium</span>
                    <input
                      type="number"
                      min="0"
                      value={formMedium}
                      onChange={(e) => setFormMedium(e.target.value)}
                      className="w-full px-2 py-1.5 rounded-md bg-slate-50 dark:bg-[#141823] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono text-center focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>

                  <div className="p-2.5 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.08]">
                    <span className="text-[10px] text-rose-600 dark:text-rose-400 font-semibold block mb-1">Hard</span>
                    <input
                      type="number"
                      min="0"
                      value={formHard}
                      onChange={(e) => setFormHard(e.target.value)}
                      className="w-full px-2 py-1.5 rounded-md bg-slate-50 dark:bg-[#141823] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono text-center focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                </div>
              </div>

              {/* Streaks & Activity */}
              <div className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-3">
                <span className="font-semibold text-slate-800 dark:text-slate-200 block text-xs">
                  Consistency & Streaks
                </span>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Current Streak
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formStreak}
                      onChange={(e) => setFormStreak(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Max Streak
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formMaxStreak}
                      onChange={(e) => setFormMaxStreak(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Active Days
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formActiveDays}
                      onChange={(e) => setFormActiveDays(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      POTD Streak
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formPotdStreak}
                      onChange={(e) => setFormPotdStreak(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-emerald-500"
                    />
                  </div>
                </div>
              </div>
            </form>
          ) : (
            /* JSON IMPORT TAB */
            <form id="gfg-json-form" onSubmit={handleJsonSubmit} className="space-y-3">
              <div className="flex items-center justify-between text-xs">
                <span className="text-slate-500 dark:text-slate-400 font-medium">
                  Paste or edit your GeeksforGeeks JSON payload below:
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setJsonText(JSON.stringify(SAMPLE_GFG_TEMPLATE, null, 2))}
                    className="text-emerald-600 dark:text-emerald-400 hover:underline"
                  >
                    Load Sample
                  </button>
                  <label className="cursor-pointer text-slate-600 dark:text-slate-300 hover:text-emerald-500 flex items-center gap-1">
                    <Upload className="w-3.5 h-3.5" />
                    <span>Upload File</span>
                    <input
                      type="file"
                      accept=".json,application/json"
                      onChange={handleFileUpload}
                      className="hidden"
                    />
                  </label>
                </div>
              </div>

              <textarea
                value={jsonText}
                onChange={(e) => setJsonText(e.target.value)}
                rows={12}
                className="w-full p-3 font-mono text-[11px] rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white focus:outline-hidden focus:border-emerald-500"
                spellCheck="false"
              />
            </form>
          )}
        </div>

        {/* Modal Footer */}
        <div className="px-6 py-4 bg-slate-50 dark:bg-[#141823] border-t border-slate-100 dark:border-white/[0.06] flex items-center justify-between">
          <button
            type="button"
            onClick={handleDownloadTemplate}
            className="inline-flex items-center gap-1.5 text-xs text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white transition-colors"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Export Template JSON</span>
          </button>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-4 py-2 rounded-xl text-xs font-medium text-slate-600 dark:text-slate-400 hover:bg-slate-200 dark:hover:bg-white/[0.05] transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              form={activeTab === 'manual' ? 'gfg-manual-form' : 'gfg-json-form'}
              disabled={submitting}
              className="px-5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-semibold shadow-xs flex items-center gap-2 transition-all disabled:opacity-50"
            >
              {submitting ? (
                <>
                  <span className="w-3.5 h-3.5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                  <span>Importing...</span>
                </>
              ) : (
                <>
                  <Check className="w-3.5 h-3.5" />
                  <span>Save & Apply Statistics</span>
                </>
              )}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

export function GeeksForGeeksImportModal({ isOpen, onClose, onImport, currentStats }) {
  if (!isOpen) return null;
  return (
    <GeeksForGeeksModalContent
      onClose={onClose}
      onImport={onImport}
      currentStats={currentStats}
    />
  );
}
