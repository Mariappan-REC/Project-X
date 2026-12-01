import React from 'react';

/**
 * Original Project X geometric brand logo.
 * Features an architected dual-slash intersection in purple and neutral tones.
 */
export function ProjectXLogo({ size = 24, className = '' }) {
  return (
    <div
      className={`relative flex items-center justify-center shrink-0 ${className}`}
      style={{ width: size, height: size }}
    >
      <svg
        viewBox="0 0 32 32"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className="w-full h-full"
      >
        <rect
          width="32"
          height="32"
          rx="7"
          className="fill-indigo-600/15 dark:fill-purple-500/20"
        />
        {/* Forward stroke with gradient */}
        <path
          d="M8 8L24 24"
          stroke="currentColor"
          strokeWidth="3.2"
          strokeLinecap="round"
          className="text-purple-600 dark:text-purple-400"
        />
        {/* Backward stroke */}
        <path
          d="M24 8L8 24"
          stroke="currentColor"
          strokeWidth="3.2"
          strokeLinecap="round"
          className="text-slate-700 dark:text-slate-200"
        />
        {/* Center intersection glow dot */}
        <circle
          cx="16"
          cy="16"
          r="2"
          className="fill-purple-500 dark:fill-purple-300"
        />
      </svg>
    </div>
  );
}
