'use client';

import {
  Smartphone,
  Battery,
  Wifi,
  MapPin,
  ShieldCheck,
  Camera,
  Lock,
  Volume2,
  Trash2,
  Brain,
} from 'lucide-react';
import { cn } from '@/lib/utils';

/**
 * ProductPreview — the made-for-web picture of the command center.
 *
 * The old landing page used four screenshots that showed the pre-wine
 * dashboard. They were removed. This component redraws the same four views
 * from the live design tokens (white, wine, black, one accent), so the
 * picture can never drift from the product again.
 *
 * It is an illustration, not a claim of live data. Copy around it says
 * "interface preview", never "real capture".
 */

export type PreviewVariant = 'command' | 'waari' | 'evidence' | 'commands';

const DEVICES = [
  { name: 'TECNO', meta: '82% · just now', active: true },
  { name: 'Redmi 13', meta: '64% · 4 min', active: false },
  { name: 'iPhone 13', meta: '91% · 1 h', active: false },
];

const VARIANTS: Record<PreviewVariant, { label: string; title: string }> = {
  command: { label: 'Command Center', title: 'Live map' },
  waari: { label: 'Theft Detection', title: 'Waari' },
  evidence: { label: 'Evidence Capture', title: 'Evidence' },
  commands: { label: 'Remote Commands', title: 'Commands' },
};

/** The shared map canvas: black field, wine roads, white pin, one accent trail. */
function MapCanvas() {
  return (
    <svg
      className="absolute inset-0 h-full w-full"
      viewBox="0 0 640 400"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
    >
      <rect width="640" height="400" fill="#0B0409" />

      {/* Fine grid — the same 24px rhythm as the dashboard map */}
      {Array.from({ length: 27 }).map((_, i) => (
        <line
          key={`v${i}`}
          x1={i * 24}
          y1="0"
          x2={i * 24}
          y2="400"
          stroke="#5A1C46"
          strokeOpacity="0.22"
          strokeWidth="1"
        />
      ))}
      {Array.from({ length: 17 }).map((_, i) => (
        <line
          key={`h${i}`}
          x1="0"
          y1={i * 24}
          x2="640"
          y2={i * 24}
          stroke="#5A1C46"
          strokeOpacity="0.22"
          strokeWidth="1"
        />
      ))}

      {/* Roads — wine, wide and quiet */}
      <path
        d="M-20 300 C 120 240, 200 320, 340 250 S 540 170, 680 210"
        fill="none"
        stroke="#3A0E2C"
        strokeWidth="16"
        strokeLinecap="round"
      />
      <path
        d="M150 -20 C 190 120, 130 260, 250 420"
        fill="none"
        stroke="#3A0E2C"
        strokeWidth="10"
        strokeLinecap="round"
      />
      <path
        d="M420 -20 C 400 120, 470 230, 430 420"
        fill="none"
        stroke="#26071C"
        strokeWidth="8"
        strokeLinecap="round"
      />
      <path
        d="M-20 130 C 140 110, 280 160, 420 120 S 600 90, 680 110"
        fill="none"
        stroke="#26071C"
        strokeWidth="7"
        strokeLinecap="round"
      />

      {/* Safe zone */}
      <circle
        cx="320"
        cy="210"
        r="86"
        fill="#A8327F"
        fillOpacity="0.06"
        stroke="#A8327F"
        strokeOpacity="0.45"
        strokeWidth="1.25"
        strokeDasharray="4 5"
      />

      {/* Route trail — the one bright accent */}
      <path
        d="M196 302 C 238 268, 248 238, 286 224 S 322 214, 336 196"
        fill="none"
        stroke="#E47CC0"
        strokeOpacity="0.25"
        strokeWidth="8"
        strokeLinecap="round"
      />
      <path
        d="M196 302 C 238 268, 248 238, 286 224 S 322 214, 336 196"
        fill="none"
        stroke="#E47CC0"
        strokeWidth="2.25"
        strokeLinecap="round"
        strokeDasharray="1 0"
      />

      {/* Past points */}
      <circle cx="238" cy="270" r="3" fill="#E47CC0" fillOpacity="0.55" />
      <circle cx="270" cy="236" r="3" fill="#E47CC0" fillOpacity="0.7" />
      <circle cx="302" cy="216" r="3" fill="#E47CC0" fillOpacity="0.85" />

      {/* Device pin — white core on a wine ring */}
      <circle cx="336" cy="196" r="22" fill="#E47CC0" fillOpacity="0.12" />
      <circle cx="336" cy="196" r="13" fill="#A8327F" />
      <circle cx="336" cy="196" r="13" fill="none" stroke="#E47CC0" strokeWidth="1.5" />
      <circle cx="336" cy="196" r="5.5" fill="#FFFFFF" />
    </svg>
  );
}

function Sidebar() {
  return (
    <aside className="hidden sm:flex flex-col border-r border-mag-ink-border/60 bg-mag-ink-raised/90 min-w-0">
      <div className="flex items-center gap-2 px-3 py-3 border-b border-mag-ink-border/50">
        <span className="flex h-5 w-5 items-center justify-center rounded-md bg-mag-primary text-[11px] font-black leading-none text-white">
          M
        </span>
        <span className="text-[11px] font-mono font-bold tracking-[0.18em] text-mag-ink-text-dim">
          MAGNEETAR
        </span>
      </div>

      <div className="px-3 py-3">
        <div className="text-[11px] font-mono font-bold uppercase tracking-[0.18em] text-mag-ink-text-muted">
          Devices
        </div>
        <div className="mt-2 space-y-1.5">
          {DEVICES.map((device) => (
            <div
              key={device.name}
              className={cn(
                'rounded-lg border px-2 py-2',
                device.active
                  ? 'border-mag-primary/40 bg-mag-primary/[0.12]'
                  : 'border-mag-ink-border/40 bg-mag-ink-surface/60',
              )}
            >
              <div className="flex items-center gap-1.5">
                <Smartphone
                  size={12}
                  className={`shrink-0 ${device.active ? 'text-mag-primary-bright' : 'text-mag-ink-text-muted'}`}
                />
                <span className="truncate text-[11px] font-semibold text-mag-ink-text">
                  {device.name}
                </span>
              </div>
              <div className="mt-0.5 pl-[18px] font-mono text-[11px] text-mag-ink-text-muted">
                {device.meta}
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="mt-auto border-t border-mag-ink-border/50 px-3 py-3">
        <div className="flex items-center gap-2 font-mono text-[11px] text-mag-ink-text-muted">
          <ShieldCheck size={12} className="shrink-0 text-emerald-400" />
          Protected
        </div>
      </div>
    </aside>
  );
}

function Panel({ variant }: { variant: PreviewVariant }) {
  if (variant === 'command') {
    return (
      <div className="absolute inset-x-2 bottom-2 sm:inset-x-3 sm:bottom-3 flex flex-wrap items-center gap-2">
        {[
          { icon: Battery, label: 'Battery', value: '82%' },
          { icon: Wifi, label: 'Signal', value: 'Strong' },
          { icon: MapPin, label: 'Accuracy', value: '4 m' },
        ].map((stat) => (
          <div
            key={stat.label}
            className="flex items-center gap-2 rounded-lg border border-mag-ink-border/50 bg-mag-ink/80 px-2.5 py-1.5 backdrop-blur-sm"
          >
            <stat.icon size={12} className="shrink-0 text-mag-ink-text-muted" />
            <div className="leading-tight">
              <div className="font-mono text-[11px] uppercase tracking-wider text-mag-ink-text-muted">
                {stat.label}
              </div>
              <div className="font-mono text-[11px] font-bold text-mag-ink-text">{stat.value}</div>
            </div>
          </div>
        ))}
      </div>
    );
  }

  if (variant === 'waari') {
    return (
      <div className="absolute right-2 top-2 sm:right-3 sm:top-3 w-[54%] max-w-[220px] rounded-xl border border-mag-ink-border/60 bg-mag-ink/90 p-3 backdrop-blur-sm">
        <div className="flex items-center gap-2">
          <Brain size={12} className="shrink-0 text-mag-primary-bright" />
          <span className="font-mono text-[11px] font-bold uppercase tracking-[0.18em] text-mag-ink-text-muted">
            Waari
          </span>
        </div>
        <div className="mt-2 flex items-end gap-2">
          <span className="font-mono text-2xl font-extrabold leading-none text-white">12</span>
          <span className="mb-0.5 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-1.5 py-0.5 font-mono text-[11px] font-bold text-emerald-400">
            SECURE
          </span>
        </div>
        <div className="mt-3 space-y-1.5">
          {[
            ['SIM', 'Unchanged', 'ok'],
            ['Movement', 'Normal', 'ok'],
            ['Unlocks', '1 failed', 'warn'],
          ].map(([label, value, tone]) => (
            <div key={label} className="flex items-center justify-between gap-2">
              <span className="font-mono text-[11px] text-mag-ink-text-muted">{label}</span>
              <span
                className={cn(
                  'font-mono text-[11px] font-bold',
                  tone === 'warn' ? 'text-amber-400' : 'text-mag-ink-text-dim',
                )}
              >
                {value}
              </span>
            </div>
          ))}
        </div>
      </div>
    );
  }

  if (variant === 'evidence') {
    return (
      <div className="absolute right-2 top-2 sm:right-3 sm:top-3 w-[56%] max-w-[230px] rounded-xl border border-mag-ink-border/60 bg-mag-ink/90 p-3 backdrop-blur-sm">
        <div className="flex items-center gap-2">
          <Camera size={12} className="shrink-0 text-mag-primary-bright" />
          <span className="font-mono text-[11px] font-bold uppercase tracking-[0.18em] text-mag-ink-text-muted">
            Evidence
          </span>
        </div>
        <div className="mt-2 font-mono text-[11px] text-mag-ink-text-dim">
          Case <span className="text-white">#4821</span>
        </div>
        <div className="mt-2 grid grid-cols-3 gap-1.5">
          {[0, 1, 2].map((i) => (
            <div
              key={i}
              className="flex aspect-[4/3] items-center justify-center rounded-md border border-mag-ink-border/50 bg-mag-ink-surface"
            >
              <Camera size={12} className="shrink-0 text-mag-ink-text-muted" />
            </div>
          ))}
        </div>
        <div className="mt-2 flex items-center gap-1.5">
          <span className="h-px flex-1 bg-emerald-500/40" />
          <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
          <span className="h-px flex-1 bg-emerald-500/40" />
        </div>
        <div className="mt-1.5 font-mono text-[11px] text-mag-ink-text-muted">
          6 items · chain verified
        </div>
      </div>
    );
  }

  return (
    <div className="absolute right-2 top-2 sm:right-3 sm:top-3 w-[58%] max-w-[235px] rounded-xl border border-mag-ink-border/60 bg-mag-ink/90 p-3 backdrop-blur-sm">
      <div className="flex items-center gap-2">
        <Lock size={12} className="shrink-0 text-mag-primary-bright" />
        <span className="font-mono text-[11px] font-bold uppercase tracking-[0.18em] text-mag-ink-text-muted">
          Commands
        </span>
      </div>
      <div className="mt-2.5 space-y-1.5">
        <div className="flex items-center gap-2 rounded-lg border border-mag-primary/35 bg-mag-primary/[0.14] px-2 py-1.5">
          <Lock size={12} className="shrink-0 text-mag-primary-bright" />
          <span className="font-mono text-[11px] font-bold text-mag-ink-text">Lock screen</span>
        </div>
        <div className="flex items-center gap-2 rounded-lg border border-mag-ink-border/50 bg-mag-ink-surface/60 px-2 py-1.5">
          <Volume2 size={12} className="shrink-0 text-mag-ink-text-muted" />
          <span className="font-mono text-[11px] font-semibold text-mag-ink-text-dim">
            Sound siren
          </span>
        </div>
        <div className="flex items-center gap-2 rounded-lg border border-red-500/25 bg-red-500/[0.08] px-2 py-1.5">
          <Trash2 size={12} className="shrink-0 text-red-400" />
          <span className="font-mono text-[11px] font-semibold text-red-400">Wipe data</span>
        </div>
      </div>
    </div>
  );
}

export function ProductPreview({
  variant = 'command',
  className,
}: {
  variant?: PreviewVariant;
  className?: string;
}) {
  const { label, title } = VARIANTS[variant];

  return (
    <div
      role="img"
      aria-label={`Interface preview: Magneetar ${label} — ${title}`}
      className={cn(
        'relative overflow-hidden rounded-xl border border-mag-ink-border/60 bg-mag-ink shadow-elevation-4',
        className,
      )}
    >
      {/* Window chrome */}
      <div className="flex items-center gap-2 border-b border-mag-ink-border/50 bg-mag-ink-raised px-3 py-2">
        <div className="flex gap-1.5" aria-hidden="true">
          <span className="h-2.5 w-2.5 rounded-full bg-mag-ink-text-muted/40" />
          <span className="h-2.5 w-2.5 rounded-full bg-mag-ink-text-muted/40" />
          <span className="h-2.5 w-2.5 rounded-full bg-mag-ink-text-muted/40" />
        </div>
        <span className="mx-auto rounded-md bg-mag-ink-surface px-3 py-0.5 font-mono text-[11px] text-mag-ink-text-dim">
          magneetar.me/dashboard
        </span>
        <span className="w-10" aria-hidden="true" />
      </div>

      {/* App body */}
      <div className="grid aspect-[16/10] grid-cols-1 sm:grid-cols-[27%_1fr]">
        <Sidebar />

        <div className="relative min-w-0 overflow-hidden">
          <MapCanvas />

          {/* Device chip — the one real status on screen */}
          <div className="absolute left-2 top-2 sm:left-3 sm:top-3 flex items-center gap-2 rounded-lg border border-mag-ink-border/50 bg-mag-ink/80 px-2.5 py-1.5 backdrop-blur-sm">
            <span className="relative flex h-1.5 w-1.5">
              <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-emerald-400 opacity-60" />
              <span className="relative inline-flex h-1.5 w-1.5 rounded-full bg-emerald-400" />
            </span>
            <span className="font-mono text-[11px] font-bold uppercase tracking-wider text-mag-ink-text-dim">
              Live · 3s ago
            </span>
          </div>

          <Panel variant={variant} />

          {/* Coordinates — hidden on the command view, where the stat row owns
              the bottom edge and the two would overlap. */}
          {variant !== 'command' && (
            <div className="absolute bottom-2 left-2 sm:bottom-3 sm:left-3 hidden sm:flex items-center gap-1.5 rounded-md border border-mag-ink-border/40 bg-mag-ink/80 px-2 py-1 font-mono text-[11px] text-mag-ink-text-muted backdrop-blur-sm">
              <MapPin size={12} className="shrink-0 text-mag-primary-bright" />
              6.5244° N, 3.3792° E
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
