'use client';

import { useStore } from '@/store/useStore';
import { cn } from '@/lib/utils';
import { LogOut } from 'lucide-react';
import { ThemeToggle } from '@/components/ui/DarkMode';

export function Header() {
  const { isConnected, logout, userProfile } = useStore();
  const isAdmin = userProfile?.tier === 'admin';

  return (
    <header className="h-12 bg-mag-bg/90 backdrop-blur-md border-b mag-hairline flex items-center px-4 gap-3 z-50 relative">
      {/* Connection Status */}
      <div className="flex items-center gap-2">
        <div
          className={cn(
            'w-1.5 h-1.5 rounded-full transition-colors',
            isConnected ? 'bg-emerald-500' : 'bg-mag-surface-raised',
          )}
        />
        <span
          className={cn(
            'text-[11px] font-mono uppercase tracking-widest font-bold transition-colors',
            isConnected ? 'text-emerald-700' : 'text-mag-text-muted',
          )}
        >
          {isConnected ? 'LIVE' : 'OFFLINE'}
        </span>
      </div>

      <div className="h-4 w-px bg-mag-border" aria-hidden="true" />

      {/* Admin Badge */}
      {isAdmin && (
        <div className="flex items-center gap-1.5 px-2 py-0.5 rounded-md bg-amber-500/[0.06] border border-amber-500/15">
          <span className="text-[11px] font-mono text-amber-700 uppercase tracking-wider font-bold">
            ADMIN
          </span>
        </div>
      )}

      <div className="flex-1" />

      {/* Theme toggle */}
      <ThemeToggle />

      {/* Disconnect — Minimal */}
      <button
        onClick={logout}
        className="flex items-center gap-1.5 px-2 py-1 rounded-lg text-[11px] font-mono font-bold text-mag-text-muted hover:text-red-600 hover:bg-red-500/[0.06] border border-transparent hover:border-red-500/15 transition-all duration-200 active:scale-95"
      >
        <LogOut size={12} />
        EXIT
      </button>
    </header>
  );
}
