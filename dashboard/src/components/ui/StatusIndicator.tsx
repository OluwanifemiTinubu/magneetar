'use client';

import { cn, SignalLevel } from '@/lib/utils';

interface StatusIndicatorProps {
  isOnline: boolean;
  signal: SignalLevel;
  lastSeen?: string;
  className?: string;
}

export function StatusIndicator({ isOnline, signal, lastSeen, className }: StatusIndicatorProps) {
  const signalBars = {
    strong: 4,
    medium: 3,
    weak: 2,
    none: 0,
  };

  const signalColors = {
    strong: 'bg-emerald-500',
    medium: 'bg-emerald-500',
    weak: 'bg-amber-500',
    none: 'bg-mag-text-muted',
  };

  const bars = signalBars[signal];

  return (
    <div className={cn('flex items-center gap-1.5', className)}>
      {/* Signal bars */}
      <div className="flex items-end gap-px h-3">
        {[1, 2, 3, 4].map((level) => (
          <div
            key={level}
            className={cn(
              'w-[3px] rounded-sm transition-colors duration-300',
              level <= bars ? signalColors[signal] : 'bg-mag-border/50',
              level <= bars && signal === 'strong' && 'shadow-[0_0_4px_rgba(16,185,129,0.3)]',
            )}
            style={{ height: `${level * 20}%` }}
          />
        ))}
      </div>

      {/* Status dot */}
      <div
        className={cn(
          'w-1.5 h-1.5 rounded-full transition-colors duration-300',
          isOnline ? 'bg-emerald-500 shadow-[0_0_6px_rgba(16,185,129,0.4)]' : 'bg-mag-text-muted',
        )}
      />

      {/* Status text */}
      <span
        className={cn(
          'text-[11px] font-mono font-bold uppercase tracking-wider',
          isOnline ? 'text-emerald-400' : 'text-mag-text-dim',
        )}
      >
        {isOnline ? 'ONLINE' : 'OFFLINE'}
      </span>
    </div>
  );
}
