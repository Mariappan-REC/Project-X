import React, { lazy, Suspense } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { ThemeProvider } from './context/ThemeProvider';
import { AuthProvider } from './context/AuthProvider';
import { DashboardProvider } from './context/DashboardProvider';
import { ProtectedRoute } from './components/ProtectedRoute';
import { AppShell } from './layouts/AppShell';

import { LoginPage } from './pages/LoginPage';
import { DashboardPage } from './pages/DashboardPage';

const LeetCodePage = lazy(() => import('./pages/LeetCodePage').then(m => ({ default: m.LeetCodePage })));
const GeeksForGeeksPage = lazy(() => import('./pages/GeeksForGeeksPage').then(m => ({ default: m.GeeksForGeeksPage })));
const CodeChefPage = lazy(() => import('./pages/CodeChefPage').then(m => ({ default: m.CodeChefPage })));
const AnalyticsPage = lazy(() => import('./pages/AnalyticsPage').then(m => ({ default: m.AnalyticsPage })));
const ActivityPage = lazy(() => import('./pages/ActivityPage').then(m => ({ default: m.ActivityPage })));
const GoalsPage = lazy(() => import('./pages/GoalsPage').then(m => ({ default: m.GoalsPage })));
const SettingsPage = lazy(() => import('./pages/SettingsPage').then(m => ({ default: m.SettingsPage })));
const WelcomePage = lazy(() => import('./pages/WelcomePage').then(m => ({ default: m.WelcomePage })));

function RouteFallback() {
  return (
    <div className="p-8 flex items-center justify-center min-h-[40vh]">
      <div className="w-6 h-6 border-2 border-purple-500 border-t-transparent rounded-full animate-spin" />
    </div>
  );
}

export default function App() {
  return (
    <ThemeProvider>
      <AuthProvider>
        <BrowserRouter>
          <Suspense fallback={<RouteFallback />}>
            <Routes>
              {/* Public Authentication Gateway */}
              <Route path="/login" element={<LoginPage />} />

              {/* Authenticated Workspace with Route Guard & Shell */}
              <Route
                element={
                  <ProtectedRoute>
                    <DashboardProvider>
                      <AppShell />
                    </DashboardProvider>
                  </ProtectedRoute>
                }
              >
                {/* Core Overview Route */}
                <Route path="/" element={<DashboardPage />} />
                <Route path="/overview" element={<Navigate to="/" replace />} />

                {/* Platform Deep-Dive Routes */}
                <Route path="/leetcode" element={<LeetCodePage />} />
                <Route path="/geeksforgeeks" element={<GeeksForGeeksPage />} />
                <Route path="/codechef" element={<CodeChefPage />} />

                {/* Workspace Routes */}
                <Route path="/analytics" element={<AnalyticsPage />} />
                <Route path="/activity" element={<ActivityPage />} />
                <Route path="/goals" element={<GoalsPage />} />
                <Route path="/settings" element={<SettingsPage />} />

                {/* Architectural Welcome Route */}
                <Route path="/welcome" element={<WelcomePage />} />

                {/* Catch-all fallback */}
                <Route path="*" element={<Navigate to="/" replace />} />
              </Route>
            </Routes>
          </Suspense>
        </BrowserRouter>
      </AuthProvider>
    </ThemeProvider>
  );
}
