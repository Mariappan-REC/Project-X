import React from 'react';
import { Terminal, Shield, BarChart2, Info } from 'lucide-react';
import { Link, useLocation } from 'react-router-dom';
import { APP_CONFIG } from '../utils/constants';

export function MainLayout({ children }) {
  const location = useLocation();

  return (
    <div className="min-h-screen flex flex-col bg-[#090d16] text-slate-100">
      <header className="border-b border-slate-800/80 bg-slate-950/70 backdrop-blur-md sticky top-0 z-50">
        <div className="max-w-6xl mx-auto px-6 h-16 flex items-center justify-between">
          <Link to="/" className="flex items-center gap-3 group">
            <div className="w-9 h-9 rounded-lg bg-indigo-600/20 border border-indigo-500/30 flex items-center justify-center text-indigo-400 group-hover:border-indigo-500/50 transition-colors">
              <Terminal className="w-5 h-5" />
            </div>
            <div>
              <span className="font-semibold tracking-tight text-white group-hover:text-indigo-300 transition-colors">
                {APP_CONFIG.name}
              </span>
              <span className="text-xs text-slate-400 block -mt-0.5">Coding Dashboard</span>
            </div>
          </Link>

          <nav className="flex items-center gap-2">
            <Link
              to="/"
              className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium transition-all ${
                location.pathname === '/'
                  ? 'bg-indigo-600 text-white shadow-sm'
                  : 'text-slate-400 hover:text-slate-200 hover:bg-slate-900'
              }`}
            >
              <BarChart2 className="w-3.5 h-3.5" />
              <span>Dashboard</span>
            </Link>

            <Link
              to="/welcome"
              className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium transition-all ${
                location.pathname === '/welcome'
                  ? 'bg-indigo-600 text-white shadow-sm'
                  : 'text-slate-400 hover:text-slate-200 hover:bg-slate-900'
              }`}
            >
              <Info className="w-3.5 h-3.5" />
              <span>Stack Info</span>
            </Link>

            <div className="hidden sm:flex items-center gap-1.5 ml-2 px-2.5 py-1 rounded-full bg-emerald-500/10 border border-emerald-500/20 text-emerald-400 text-xs font-medium">
              <Shield className="w-3.5 h-3.5" />
              <span>Phase 3 Integrated</span>
            </div>
          </nav>
        </div>
      </header>

      <main className="flex-1">
        {children}
      </main>

      <footer className="border-t border-slate-900 bg-slate-950/40 py-6 text-center text-xs text-slate-500">
        <p>{APP_CONFIG.name} &bull; Spring Boot 4.2.0 Backend + React 19 Frontend</p>
      </footer>
    </div>
  );
}
