import React from 'react';
import { 
  Code2, 
  Sparkles, 
  CheckCircle2, 
  Server, 
  Palette, 
  Layers, 
  BarChart3, 
  Compass,
  ArrowRight
} from 'lucide-react';
import { StatusCard } from '../components/StatusCard';
import { API_BASE_URL } from '../services/api';

export function WelcomePage() {
  const verificationChecks = [
    {
      icon: CheckCircle2,
      title: 'React 19 & Vite 8',
      description: 'Modern, high-performance frontend toolchain configured.',
      status: 'ready'
    },
    {
      icon: Palette,
      title: 'Tailwind CSS v4',
      description: 'Utility-first dark styling with zero configuration bloat.',
      status: 'ready'
    },
    {
      icon: Sparkles,
      title: 'Lucide React Icons',
      description: 'Clean vector icons installed and rendering smoothly.',
      status: 'ready'
    },
    {
      icon: Compass,
      title: 'React Router DOM',
      description: 'Client-side routing established for multi-view navigation.',
      status: 'ready'
    },
    {
      icon: BarChart3,
      title: 'Recharts Library',
      description: 'Chart engine installed and prepared for statistics visualization.',
      status: 'ready'
    },
    {
      icon: Server,
      title: 'Backend API Integration Target',
      description: `Configured to target ${API_BASE_URL} (CORS port 5173 enabled).`,
      status: 'ready'
    }
  ];

  const targetPlatforms = [
    { name: 'LeetCode', desc: 'Problems solved, difficulty breakdown, contest ranking' },
    { name: 'GeeksforGeeks', desc: 'Overall solved count, coding score, monthly score' },
    { name: 'CodeChef', desc: 'Solved count, star rating, global rank' }
  ];

  return (
    <div className="max-w-6xl mx-auto px-6 py-12">
      {/* Hero Welcome Card */}
      <div className="relative rounded-2xl bg-gradient-to-b from-slate-900 to-slate-950 border border-slate-800 p-8 sm:p-12 mb-12 shadow-2xl overflow-hidden">
        <div className="absolute top-0 right-0 -mt-12 -mr-12 w-96 h-96 bg-indigo-500/10 rounded-full blur-3xl pointer-events-none" />
        <div className="absolute bottom-0 left-0 -mb-12 -ml-12 w-96 h-96 bg-emerald-500/10 rounded-full blur-3xl pointer-events-none" />

        <div className="relative z-10 max-w-3xl">
          <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 text-xs font-medium mb-6">
            <Code2 className="w-4 h-4" />
            <span>Project X &bull; Phase 2 Initialized</span>
          </div>

          <h1 className="text-3xl sm:text-5xl font-bold tracking-tight text-white mb-4">
            Unified Coding Dashboard
          </h1>

          <p className="text-base sm:text-lg text-slate-300 leading-relaxed mb-8">
            Welcome to Project X. The frontend architecture has been initialized with React, 
            Tailwind CSS, Lucide icons, and modern tooling, ready to integrate with the 
            Spring Boot backend API.
          </p>

          <div className="flex flex-wrap items-center gap-4 text-xs font-mono text-slate-400">
            <span className="px-3 py-1.5 rounded-lg bg-slate-800/80 border border-slate-700">
              Vite Port: 5173 (strict)
            </span>
            <span className="px-3 py-1.5 rounded-lg bg-slate-800/80 border border-slate-700">
              Backend URL: {API_BASE_URL}
            </span>
          </div>
        </div>
      </div>

      {/* Verification Checklist */}
      <div className="mb-12">
        <div className="flex items-center gap-2 mb-6">
          <Layers className="w-5 h-5 text-indigo-400" />
          <h2 className="text-xl font-semibold text-white">Stack Verification Status</h2>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {verificationChecks.map((check, idx) => (
            <StatusCard
              key={idx}
              icon={check.icon}
              title={check.title}
              description={check.description}
              status={check.status}
            />
          ))}
        </div>
      </div>

      {/* Target Platforms Preview */}
      <div>
        <div className="flex items-center justify-between mb-6">
          <div className="flex items-center gap-2">
            <BarChart3 className="w-5 h-5 text-emerald-400" />
            <h2 className="text-xl font-semibold text-white">Monitored Coding Platforms</h2>
          </div>
          <span className="text-xs text-slate-500">Upcoming in Phase 3</span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {targetPlatforms.map((platform) => (
            <div 
              key={platform.name}
              className="p-6 rounded-xl bg-slate-900/40 border border-slate-800/70 hover:border-slate-700 transition-colors"
            >
              <h3 className="text-lg font-semibold text-slate-200 mb-2">{platform.name}</h3>
              <p className="text-sm text-slate-400 leading-relaxed">{platform.desc}</p>
              <div className="mt-4 flex items-center gap-1.5 text-xs text-indigo-400 font-medium">
                <span>Phase 3 Integration</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
