import React, { useState } from 'react';
import { 
  X, 
  Upload, 
  Download, 
  Check, 
  AlertCircle, 
  Edit3, 
  FileText, 
  Trophy 
} from 'lucide-react';

const SAMPLE_CODECHEF_TEMPLATE = {
  username: "user_projectx",
  displayName: "Demo Chef",
  profileUrl: "https://www.codechef.com/users/user_projectx",
  rating: 1680,
  maxRating: 1740,
  stars: "3★",
  division: "Div 2",
  globalRank: 9420,
  countryRank: 2150,
  country: "India",
  institution: "National Institute of Technology",
  totalContests: 14,
  solved: 180,
  practiceSolved: 125,
  contestSolved: 55,
  byDifficulty: {
    "School": 35,
    "Easy": 65,
    "Medium": 55,
    "Hard": 25
  },
  totalActiveDays: 112,
  totalSubmissions: 320,
  currentStreak: 6,
  maxStreak: 28,
  ratingHistory: [
    {
      contestCode: "START105",
      contestName: "Starters 105 Division 3",
      rating: 1420,
      rank: 3412,
      date: "2024-10-18",
      timestamp: 1729276800,
      ratingChange: null
    },
    {
      contestCode: "START110",
      contestName: "Starters 110 Division 3",
      rating: 1485,
      rank: 2190,
      date: "2024-11-22",
      timestamp: 1732300800,
      ratingChange: 65
    },
    {
      contestCode: "START115",
      contestName: "Starters 115 Division 3",
      rating: 1560,
      rank: 1840,
      date: "2024-12-27",
      timestamp: 1735324800,
      ratingChange: 75
    },
    {
      contestCode: "START120",
      contestName: "Starters 120 Division 2",
      rating: 1630,
      rank: 1240,
      date: "2025-01-31",
      timestamp: 1738348800,
      ratingChange: 70
    },
    {
      contestCode: "START125",
      contestName: "Starters 125 Division 2",
      rating: 1680,
      rank: 980,
      date: "2025-02-28",
      timestamp: 1740768000,
      ratingChange: 50
    }
  ]
};

function CodeChefModalContent({ onClose, onImport, currentStats }) {
  const [activeTab, setActiveTab] = useState('manual');
  const [submitting, setSubmitting] = useState(false);
  const [parseError, setParseError] = useState(null);

  const initialStats = currentStats || SAMPLE_CODECHEF_TEMPLATE;

  // Manual Form States
  const [formHandle, setFormHandle] = useState(initialStats.username || '');
  const [formDisplayName, setFormDisplayName] = useState(initialStats.displayName || '');
  const [formProfileUrl, _setFormProfileUrl] = useState(
    initialStats.profileUrl || (initialStats.username ? `https://www.codechef.com/users/${initialStats.username}` : '')
  );
  const [formCountry, setFormCountry] = useState(initialStats.country || '');
  const [formInstitution, setFormInstitution] = useState(initialStats.institution || '');

  // Competitive Programming
  const [formRating, setFormRating] = useState(initialStats.rating || 0);
  const [formMaxRating, setFormMaxRating] = useState(initialStats.maxRating || 0);
  const [formStars, setFormStars] = useState(initialStats.stars || '1★');
  const [formDivision, setFormDivision] = useState(initialStats.division || 'Div 3');
  const [formGlobalRank, setFormGlobalRank] = useState(initialStats.globalRank || '');
  const [formCountryRank, setFormCountryRank] = useState(initialStats.countryRank || '');
  const [formTotalContests, setFormTotalContests] = useState(initialStats.totalContests || 0);

  // Problem Solving
  const [formSolved, setFormSolved] = useState(initialStats.solved || 0);
  const [formPracticeSolved, setFormPracticeSolved] = useState(initialStats.practiceSolved || 0);
  const [formContestSolved, setFormContestSolved] = useState(initialStats.contestSolved || 0);

  // Activity & Streaks
  const [formActiveDays, setFormActiveDays] = useState(initialStats.totalActiveDays || 0);
  const [formCurrentStreak, setFormCurrentStreak] = useState(initialStats.currentStreak ?? initialStats.streak ?? 0);
  const [formMaxStreak, setFormMaxStreak] = useState(initialStats.maxStreak || 0);

  // JSON Tab State
  const [jsonText, setJsonText] = useState(() => JSON.stringify(initialStats, null, 2));

  const handleManualSubmit = async (e) => {
    e.preventDefault();
    setParseError(null);

    const cleanHandle = formHandle.trim();
    if (!cleanHandle) {
      setParseError('Please enter a valid CodeChef username or handle.');
      return;
    }

    const payload = {
      username: cleanHandle,
      displayName: formDisplayName.trim() || cleanHandle,
      profileUrl: formProfileUrl.trim() || `https://www.codechef.com/users/${cleanHandle}`,
      country: formCountry.trim() || null,
      institution: formInstitution.trim() || null,
      rating: Number(formRating) || 0,
      maxRating: Number(formMaxRating) || Number(formRating) || 0,
      stars: formStars.trim() || '1★',
      division: formDivision.trim() || 'Div 3',
      globalRank: formGlobalRank !== '' ? Number(formGlobalRank) : null,
      countryRank: formCountryRank !== '' ? Number(formCountryRank) : null,
      totalContests: Number(formTotalContests) || 0,
      solved: Number(formSolved) || 0,
      practiceSolved: Number(formPracticeSolved) || Number(formSolved) || 0,
      contestSolved: Number(formContestSolved) || 0,
      totalActiveDays: Number(formActiveDays) || 0,
      currentStreak: Number(formCurrentStreak) || 0,
      streak: Number(formCurrentStreak) || 0,
      maxStreak: Number(formMaxStreak) || 0,
      ratingHistory: currentStats?.ratingHistory || initialStats.ratingHistory || [],
      byDifficulty: currentStats?.byDifficulty || initialStats.byDifficulty || null,
      submissionCalendar: currentStats?.submissionCalendar || {},
      badges: currentStats?.badges || [],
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
      setParseError('Invalid JSON format. Please verify syntax and structure.');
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
        JSON.parse(text);
        setJsonText(text);
        setParseError(null);
      } catch {
        setParseError('Selected file is not valid JSON.');
      }
    };
    reader.readAsText(file);
  };

  const handleDownloadTemplate = () => {
    const dataToExport = currentStats || SAMPLE_CODECHEF_TEMPLATE;
    const blob = new Blob([JSON.stringify(dataToExport, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `codechef-stats-${dataToExport.username || 'export'}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in">
      <div className="relative w-full max-w-2xl max-h-[90vh] flex flex-col rounded-2xl bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] shadow-2xl overflow-hidden">
        {/* Modal Header */}
        <div className="px-6 py-4 border-b border-slate-100 dark:border-white/[0.08] flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-lg bg-amber-600/10 border border-amber-600/25 flex items-center justify-center text-amber-700 dark:text-amber-500">
              <Trophy className="w-4 h-4" />
            </div>
            <div>
              <h3 className="font-bold text-slate-900 dark:text-white text-base">
                CodeChef Statistics Sync & Import
              </h3>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Update or import your verified competitive programming metrics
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
                ? 'bg-amber-700 text-white shadow-xs'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-white/[0.05]'
            }`}
          >
            <Edit3 className="w-3.5 h-3.5" />
            <span>Manual Form</span>
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('json')}
            className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-all ${
              activeTab === 'json'
                ? 'bg-amber-700 text-white shadow-xs'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-white/[0.05]'
            }`}
          >
            <FileText className="w-3.5 h-3.5" />
            <span>Structured JSON</span>
          </button>
        </div>

        {/* Modal Body */}
        <div className="p-6 overflow-y-auto space-y-4 text-xs">
          {parseError && (
            <div className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/25 text-rose-700 dark:text-rose-400 flex items-start gap-2">
              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
              <span>{parseError}</span>
            </div>
          )}

          {activeTab === 'manual' ? (
            <form id="codechef-manual-form" onSubmit={handleManualSubmit} className="space-y-4">
              {/* Account Details */}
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
                      placeholder="e.g. tourist"
                      required
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Display Name
                    </label>
                    <input
                      type="text"
                      value={formDisplayName}
                      onChange={(e) => setFormDisplayName(e.target.value)}
                      placeholder="e.g. Gennady Korotkevich"
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white text-xs focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Country
                    </label>
                    <input
                      type="text"
                      value={formCountry}
                      onChange={(e) => setFormCountry(e.target.value)}
                      placeholder="e.g. India"
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white text-xs focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Institution / College
                    </label>
                    <input
                      type="text"
                      value={formInstitution}
                      onChange={(e) => setFormInstitution(e.target.value)}
                      placeholder="e.g. IIT Madras"
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white text-xs focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                </div>
              </div>

              {/* Contest Standing */}
              <div className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-3">
                <span className="font-semibold text-slate-800 dark:text-slate-200 block text-xs">
                  Contest Ratings & Standing
                </span>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Current Rating
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formRating}
                      onChange={(e) => setFormRating(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Peak Rating
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formMaxRating}
                      onChange={(e) => setFormMaxRating(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Stars
                    </label>
                    <select
                      value={formStars}
                      onChange={(e) => setFormStars(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white text-xs focus:outline-hidden focus:border-amber-600"
                    >
                      <option value="1★">1★ (Rating &lt; 1400)</option>
                      <option value="2★">2★ (Rating 1400-1599)</option>
                      <option value="3★">3★ (Rating 1600-1799)</option>
                      <option value="4★">4★ (Rating 1800-1999)</option>
                      <option value="5★">5★ (Rating 2000-2199)</option>
                      <option value="6★">6★ (Rating 2200-2499)</option>
                      <option value="7★">7★ (Rating 2500+)</option>
                    </select>
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Division
                    </label>
                    <input
                      type="text"
                      value={formDivision}
                      onChange={(e) => setFormDivision(e.target.value)}
                      placeholder="e.g. Div 2"
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white text-xs focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                </div>

                <div className="grid grid-cols-3 gap-3">
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Global Rank
                    </label>
                    <input
                      type="number"
                      min="1"
                      value={formGlobalRank}
                      onChange={(e) => setFormGlobalRank(e.target.value)}
                      placeholder="e.g. 9420"
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Country Rank
                    </label>
                    <input
                      type="number"
                      min="1"
                      value={formCountryRank}
                      onChange={(e) => setFormCountryRank(e.target.value)}
                      placeholder="e.g. 2150"
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Total Contests
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formTotalContests}
                      onChange={(e) => setFormTotalContests(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                </div>
              </div>

              {/* Problem Solving & Streaks */}
              <div className="p-4 rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200/80 dark:border-white/[0.04] space-y-3">
                <span className="font-semibold text-slate-800 dark:text-slate-200 block text-xs">
                  Problems & Consistency
                </span>
                <div className="grid grid-cols-3 gap-3">
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Total Solved
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formSolved}
                      onChange={(e) => setFormSolved(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Practice Solved
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formPracticeSolved}
                      onChange={(e) => setFormPracticeSolved(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Contest Solved
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formContestSolved}
                      onChange={(e) => setFormContestSolved(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                </div>

                <div className="grid grid-cols-3 gap-3">
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Active Days
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formActiveDays}
                      onChange={(e) => setFormActiveDays(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                  <div>
                    <label className="text-[11px] text-slate-500 dark:text-slate-400 block mb-1">
                      Current Streak
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={formCurrentStreak}
                      onChange={(e) => setFormCurrentStreak(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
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
                      className="w-full px-3 py-2 rounded-lg bg-white dark:bg-[#0f1219] border border-slate-200 dark:border-white/[0.1] text-slate-900 dark:text-white font-mono focus:outline-hidden focus:border-amber-600"
                    />
                  </div>
                </div>
              </div>
            </form>
          ) : (
            <form id="codechef-json-form" onSubmit={handleJsonSubmit} className="space-y-3">
              <div className="flex items-center justify-between text-xs">
                <span className="text-slate-500 dark:text-slate-400 font-medium">
                  Paste or edit your CodeChef JSON payload below:
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setJsonText(JSON.stringify(SAMPLE_CODECHEF_TEMPLATE, null, 2))}
                    className="text-amber-600 dark:text-amber-400 hover:underline"
                  >
                    Load Sample
                  </button>
                  <label className="cursor-pointer text-slate-600 dark:text-slate-300 hover:text-amber-500 flex items-center gap-1">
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
                className="w-full p-3 font-mono text-[11px] rounded-xl bg-slate-50 dark:bg-[#141823] border border-slate-200 dark:border-white/[0.08] text-slate-900 dark:text-white focus:outline-hidden focus:border-amber-600"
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
              form={activeTab === 'manual' ? 'codechef-manual-form' : 'codechef-json-form'}
              disabled={submitting}
              className="px-5 py-2 rounded-xl bg-amber-700 hover:bg-amber-600 text-white text-xs font-semibold shadow-xs flex items-center gap-2 transition-all disabled:opacity-50"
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

export function CodeChefImportModal({ isOpen, onClose, onImport, currentStats }) {
  if (!isOpen) return null;
  return (
    <CodeChefModalContent
      onClose={onClose}
      onImport={onImport}
      currentStats={currentStats}
    />
  );
}
