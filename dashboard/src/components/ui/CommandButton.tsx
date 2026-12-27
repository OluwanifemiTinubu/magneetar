'use client';

import { cn } from '@/lib/utils';
import type { LucideIcon } from 'lucide-react';

export type CommandTone = 'primary' | 'accent' | 'warning' | 'danger';

interface CommandButtonProps {
  command: string;
  label: string;
  icon: LucideIcon;
  tone?: CommandTone;
  loading?: boolean;
  disabled?: boolean;
  onSend: () => void;
  title?: string;
}

// Premium dark theme — bigger targets, smoother hover, stronger micro-interactions
const TONE_STYLES: Record<CommandTone, string> = {
  primary:
    'border-mag-primary/25 text-mag-primary-bright hover:bg-mag-primary/12 hover:text-mag-text hover:border-mag-primary/45 hover:shadow-[0_0_20px_rgba(168,50,127,0.12)]',
  accent:
    'border-mag-border/60 text-mag-text-muted hover:bg-mag-surface-raised hover:text-mag-text-dim hover:border-mag-border-light/60',
  warning:
    'border-amber-500/15 text-amber-400 hover:bg-amber-500/12 hover:text-amber-300 hover:border-amber-500/30 hover:shadow-[0_0_20px_rgba(245,158,11,0.1)]',
  danger:
    'border-red-500/15 text-red-400 hover:bg-red-500/12 hover:text-red-300 hover:border-red-500/30 hover:shadow-[0_0_20px_rgba(239,68,68,0.1)]',
};

const TONE_ICON_BG: Record<CommandTone, string> = {
  primary: 'bg-mag-primary/10 group-hover:bg-mag-primary/20',
  accent: 'bg-mag-surface group-hover:bg-mag-surface-raised',
  warning: 'bg-amber-500/10 group-hover:bg-amber-500/20',
  danger: 'bg-red-500/10 group-hover:bg-red-500/20',
};

export function CommandButton({
  command,
  label,
  icon: Icon,
  tone = 'primary',
  loading,
  disabled,
  onSend,
  title,
}: CommandButtonProps) {
  return (
    <button
      onClick={onSend}
      disabled={loading || disabled}
      title={title}
      aria-label={label}
      className={cn(
        'group relative flex flex-col items-center justify-center gap-2.5 py-5 px-3 rounded-xl border transition-all duration-200',
        'active:scale-[0.95]',
        'disabled:opacity-40 disabled:cursor-not-allowed',
        TONE_STYLES[tone],
      )}
    >
      {loading ? (
        <div className="w-8 h-8 rounded-full border-2 border-current border-t-transparent animate-spin" />
      ) : (
        <div
          className={cn(
            'w-9 h-9 rounded-xl flex items-center justify-center transition-all duration-200',
            'group-hover:scale-110 group-hover:rotate-3',
            TONE_ICON_BG[tone],
          )}
        >
          <Icon size={18} />
        </div>
      )}
      <span className="text-[11px] font-mono font-bold uppercase tracking-widest leading-none">
        {label}
      </span>
    </button>
  );
}
