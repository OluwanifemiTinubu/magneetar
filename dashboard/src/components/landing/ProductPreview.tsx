'use client';

import {
  BarChart3,
  Camera,
  ClipboardList,
  Link2,
  Lock,
  MapPin,
  ShieldCheck,
  Smartphone,
  Trash2,
  Volume2,
} from 'lucide-react';
import { cn } from '@/lib/utils';

/**
 * ProductPreview — the made-for-web picture of the command center.
 *
 * The picture follows the real shell: a white sidebar, a dark map and a white
 * side panel with tabs. Every panel below is drawn from the same tokens the
 * product uses, so the image cannot drift from the product again.
 *
 * It is an illustration, not a claim of live data. Copy around it says
 * "interface preview", never "real capture".
 */

export type PreviewVariant = 'command' | 'waari' | 'evidence' | 'commands';

const PANEL_LABEL: Record<PreviewVariant, string> = {
  command: 'Waari',
  waari: 'Waari',
  evidence: 'Evidence',
  commands: 'Commands',
};

/** Named views behind the showcase and the auth panels. */
const VIEW_LABEL: Record<PreviewVariant, string> = {
  command: 'Command Center',
  waari: 'Theft Detection',
  evidence: 'Evidence Capture',
  commands: 'Remote Commands',
};

const PANEL_TABS: Record<PreviewVariant, string[]> = {
  command: ['Waari', 'Commands', 'Location'],
  waari: ['Waari', 'Commands', 'Location'],
  commands: ['Waari', 'Commands', 'Location'],
  evidence: ['Waari', 'Commands', 'Evidence'],
};

/** Dark map canvas: charcoal field, quiet roads, one wine trail and pin. */
function MapCanvas() {
  return (
    <svg
      className="absolute inset-0 h-full w-full"
      viewBox="0 0 640 420"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
    >
      <rect width="640" height="420" fill="#171118" />

      {/* Street grid — same quiet rhythm as the real map */}
      {Array.from({ length: 27 }).map((_, i) => (
        <line
          key={`v${i}`}
          x1={i * 24}
          y1="0"
          x2={i * 24}
          y2="420"
          stroke="#2E2530"
          strokeOpacity="0.55"
          strokeWidth="1"
        />
      ))}
      {Array.from({ length: 18 }).map((_, i) => (
        <line
          key={`h${i}`}
          x1="0"
          y1={i * 24}
          x2="640"
          y2={i * 24}
          stroke="#2E2530"
          strokeOpacity="0.55"
          strokeWidth="1"
        />
      ))}

      {/* Roads */}
      <path
        d="M-20 320 C 120 250, 210 330, 350 255 S 550 175, 680 215"
        fill="none"
        stroke="#3B313C"
        strokeWidth="14"
        strokeLinecap="round"
      />
      <path
        d="M150 -20 C 190 120, 130 270, 255 440"
        fill="none"
        stroke="#3B313C"
        strokeWidth="9"
        strokeLinecap="round"
      />
      <path
        d="M430 -20 C 405 120, 475 240, 435 440"
        fill="none"
        stroke="#302631"
        strokeWidth="7"
        strokeLinecap="round"
      />
      <path
        d="M-20 140 C 150 120, 300 170, 440 125 S 610 95, 680 115"
        fill="none"
        stroke="#302631"
        strokeWidth="6"
        strokeLinecap="round"
      />

      {/* Safe zone */}
      <circle
        cx="330"
        cy="220"
        r="82"
        fill="#A8327F"
        fillOpacity="0.07"
        stroke="#A8327F"
        strokeOpacity="0.5"
        strokeWidth="1.25"
        strokeDasharray="4 5"
      />

      {/* Route trail */}
      <path
        d="M205 310 C 246 276, 254 246, 292 230 S 328 218, 344 200"
        fill="none"
        stroke="#E47CC0"
        strokeOpacity="0.28"
        strokeWidth="8"
        strokeLinecap="round"
      />
      <path
        d="M205 310 C 246 276, 254 246, 292 230 S 328 218, 344 200"
        fill="none"
        stroke="#E47CC0"
        strokeWidth="2"
        strokeLinecap="round"
      />
      <circle cx="246" cy="278" r="3" fill="#E47CC0" fillOpacity="0.6" />
      <circle cx="278" cy="242" r="3" fill="#E47CC0" fillOpacity="0.75" />
      <circle cx="310" cy="222" r="3" fill="#E47CC0" fillOpacity="0.9" />

      {/* Device pin */}
      <circle cx="344" cy="200" r="20" fill="#E47CC0" fillOpacity="0.14" />
      <circle cx="344" cy="200" r="11" fill="#A8327F" />
      <circle cx="344" cy="200" r="11" fill="none" stroke="#E47CC0" strokeWidth="1.5" />
      <circle cx="344" cy="200" r="4.5" fill="#FFFFFF" />
    </svg>
  );
}

/** Left rail — the same sections the real sidebar shows, in the same order. */
function Sidebar() {
  return (
    <aside className="hidden min-w-0 flex-col border-r border-mag-border bg-mag-surface sm:flex">
      <div className="flex items-center gap-1.5 border-b border-mag-border px-2.5 py-2">
        <span className="flex h-5 w-5 shrink-0 items-center justify-center rounded bg-mag-primary text-[11px] font-black leading-none text-white">
          M
        </span>
        <span className="truncate font-mono text-[11px] font-bold tracking-[0.16em] text-mag-text">
          MAGNEETAR
        </span>
      </div>

      <div className="border-b border-mag-border px-2.5 py-1.5">
        <span className="inline-flex items-center gap-1 rounded border border-emerald-600/25 bg-emerald-500/[0.08] px-1.5 py-0.5 font-mono text-[11px] font-bold uppercase tracking-wider text-emerald-700">
          <span className="h-1 w-1 rounded-full bg-emerald-500" />
          Live
        </span>
      </div>

      <div className="border-b border-mag-border px-2.5 py-2">
        <div className="flex items-center gap-1">
          <BarChart3 size={12} className="text-mag-text-muted" aria-hidden="true" />
          <span className="font-mono text-[11px] font-bold uppercase tracking-[0.14em] text-mag-text-muted">
            Overview
          </span>
        </div>
        <div className="mt-1.5 rounded-lg border border-mag-border bg-mag-surface-raised px-2 py-1.5">
          <div className="flex items-end justify-between">
            <div>
              <div className="font-mono text-lg font-bold leading-none text-mag-text tabular-nums">
                1
              </div>
              <div className="mt-0.5 font-mono text-[11px] font-bold uppercase tracking-wider text-mag-text-muted">
                Linked
              </div>
            </div>
            <div className="text-right">
              <div className="font-mono text-[11px] font-bold leading-none text-mag-text-muted tabular-nums">
                0
              </div>
              <div className="mt-0.5 font-mono text-[11px] font-bold uppercase tracking-wider text-mag-text-muted">
                Stolen
              </div>
            </div>
          </div>
        </div>
      </div>

      <div className="flex items-center gap-1 border-b border-mag-border px-2.5 py-1.5">
        <Smartphone size={12} className="text-mag-text-muted" aria-hidden="true" />
        <span className="font-mono text-[11px] font-bold uppercase tracking-[0.16em] text-mag-text-dim">
          Devices
        </span>
        <span className="ml-auto inline-flex items-center gap-0.5 rounded border border-mag-primary/30 px-1 py-0.5 font-mono text-[11px] font-bold uppercase tracking-wider text-mag-primary">
          <Link2 size={12} aria-hidden="true" />
          Link
        </span>
      </div>

      <div className="border-b border-mag-border border-l-2 border-l-mag-primary bg-mag-surface-raised px-2.5 py-2">
        <div className="flex items-center justify-between gap-1">
          <span className="truncate text-[11px] font-bold text-mag-text">Samsung SM-A037F</span>
          <ShieldCheck size={12} className="shrink-0 text-mag-text-muted" aria-hidden="true" />
        </div>
        <div className="mt-0.5 font-mono text-[11px] text-mag-text-muted">16h ago</div>
        <div className="mt-1 flex items-center gap-1">
          <span className="rounded border border-emerald-600/25 bg-emerald-500/[0.08] px-1 py-0.5 font-mono text-[11px] font-bold uppercase text-emerald-700">
            Safe
          </span>
          <span className="font-mono text-[11px] font-bold text-mag-text-dim tabular-nums">0</span>
        </div>
      </div>

      <div className="mt-auto flex items-center gap-1.5 whitespace-nowrap border-t border-mag-border px-2.5 py-1.5 font-mono text-[11px] font-bold text-mag-text-muted">
        <span>1 offline</span>
      </div>
    </aside>
  );
}

function WaariTab() {
  return (
    <div className="space-y-2 p-2.5">
      <div className="rounded-lg border border-mag-border bg-mag-surface-raised p-2">
        <div className="flex items-center justify-between">
          <span className="truncate text-[11px] font-bold text-mag-text">Samsung SM-A037F</span>
          <span className="rounded border border-emerald-600/25 bg-emerald-500/[0.08] px-1 py-0.5 font-mono text-[11px] font-bold uppercase text-emerald-700">
            Safe
          </span>
        </div>
        <div className="mt-1 font-mono text-[11px] text-mag-text-muted">16h ago · last known</div>
        <div className="mt-1.5 flex items-center gap-1.5">
          <span className="font-mono text-[11px] text-mag-text-muted">Waari</span>
          <span className="font-mono text-[11px] font-bold text-mag-text tabular-nums">0</span>
          <span className="h-1 flex-1 overflow-hidden rounded-full bg-mag-border">
            <span className="block h-full w-0 rounded-full bg-emerald-500" />
          </span>
        </div>
      </div>

      <div className="space-y-1">
        {[
          ['SIM', 'Unchanged', 'ok'],
          ['Movement', 'Normal', 'ok'],
          ['Unlocks', '1 failed', 'warn'],
        ].map(([label, value, tone]) => (
          <div
            key={label}
            className="flex items-center justify-between gap-1 rounded border border-mag-border px-1.5 py-1"
          >
            <span className="font-mono text-[11px] text-mag-text-muted">{label}</span>
            <span
              className={cn(
                'font-mono text-[11px] font-bold',
                tone === 'warn' ? 'text-amber-700' : 'text-mag-text-dim',
              )}
            >
              {value}
            </span>
          </div>
        ))}
      </div>

      <p className="font-mono text-[11px] leading-relaxed text-mag-text-muted">
        Scored from on-device signals.
      </p>
    </div>
  );
}

function CommandsTab() {
  return (
    <div className="space-y-1.5 p-2.5">
      <div className="flex items-center gap-1.5 rounded border border-mag-primary/30 bg-mag-primary/[0.06] px-1.5 py-1.5">
        <Lock size={12} className="shrink-0 text-mag-primary" aria-hidden="true" />
        <span className="font-mono text-[11px] font-bold text-mag-primary-dim">Lock screen</span>
      </div>
      <div className="flex items-center gap-1.5 rounded border border-mag-border px-1.5 py-1.5">
        <Volume2 size={12} className="shrink-0 text-mag-text-muted" aria-hidden="true" />
        <span className="font-mono text-[11px] font-semibold text-mag-text-dim">Sound siren</span>
      </div>
      <div className="flex items-center gap-1.5 rounded border border-red-600/20 bg-red-500/[0.05] px-1.5 py-1.5">
        <Trash2 size={12} className="shrink-0 text-red-600" aria-hidden="true" />
        <span className="font-mono text-[11px] font-semibold text-red-600">Wipe data</span>
      </div>
      <p className="font-mono text-[11px] leading-relaxed text-mag-text-muted">
        Signed commands. Expire after 24h.
      </p>
    </div>
  );
}

function EvidenceTab() {
  return (
    <div className="p-2.5">
      <div className="rounded-lg border border-mag-border bg-mag-surface-raised p-2.5 text-center">
        <ClipboardList size={16} className="mx-auto text-mag-text-muted" aria-hidden="true" />
        <div className="mt-1.5 text-[11px] font-bold text-mag-text">No active case</div>
        <p className="mt-0.5 font-mono text-[11px] leading-relaxed text-mag-text-muted">
          Evidence is created when theft is detected.
        </p>
      </div>
      <div className="mt-1.5 flex items-center justify-center gap-1 rounded bg-mag-primary px-1.5 py-1.5 font-mono text-[11px] font-bold uppercase tracking-wider text-white">
        <Camera size={12} aria-hidden="true" />
        Export dossier
      </div>
    </div>
  );
}

const MAP_CONTROLS = ['Pin', 'Follow', 'Trail', 'Sat', 'Replay'] as const;

export function ProductPreview({
  variant = 'command',
  className,
}: {
  variant?: PreviewVariant;
  className?: string;
}) {
  const activeTab = PANEL_LABEL[variant];
  const tabs = PANEL_TABS[variant];

  return (
    <div
      role="img"
      aria-label={`Interface preview: Magneetar ${VIEW_LABEL[variant]}`}
      className={cn(
        'relative overflow-hidden rounded-xl border border-mag-border bg-mag-bg shadow-elevation-4',
        className,
      )}
    >
      {/* Window chrome */}
      <div className="flex items-center gap-2 border-b border-mag-border bg-mag-bg px-3 py-2">
        <div className="flex gap-1.5" aria-hidden="true">
          <span className="h-2.5 w-2.5 rounded-full border border-mag-border bg-mag-surface" />
          <span className="h-2.5 w-2.5 rounded-full border border-mag-border bg-mag-surface" />
          <span className="h-2.5 w-2.5 rounded-full border border-mag-border bg-mag-surface" />
        </div>
        <span className="mx-auto rounded-md border border-mag-border bg-mag-surface px-3 py-0.5 font-mono text-[11px] text-mag-text-dim">
          magneetar.me/dashboard
        </span>
        <span className="w-10" aria-hidden="true" />
      </div>

      {/* App body — same three columns as the desktop shell */}
      <div className="grid aspect-[16/10] grid-cols-1 sm:grid-cols-[24%_1fr_34%]">
        <Sidebar />

        <div className="relative min-w-0 overflow-hidden">
          <MapCanvas />

          {/* Live chip */}
          <div className="absolute left-2 top-2 flex items-center gap-1.5 rounded-lg border border-mag-ink-border/80 bg-mag-ink/90 px-2 py-1 backdrop-blur-sm">
            <span className="relative flex h-1.5 w-1.5">
              <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-emerald-400 opacity-60" />
              <span className="relative inline-flex h-1.5 w-1.5 rounded-full bg-emerald-400" />
            </span>
            <span className="font-mono text-[11px] font-bold uppercase tracking-wider text-mag-ink-text">
              Live · 3s ago
            </span>
          </div>

          {/* Map controls — the same set as the real map */}
          <div className="absolute bottom-2 right-2 grid grid-cols-2 gap-1">
            {MAP_CONTROLS.map((label) => (
              <span
                key={label}
                className={cn(
                  'rounded border border-mag-ink-border/80 bg-mag-ink/90 px-1.5 py-1 font-mono text-[11px] font-bold uppercase tracking-wider backdrop-blur-sm',
                  label === 'Pin' ? 'text-mag-primary-bright' : 'text-mag-ink-text-dim',
                )}
              >
                {label}
              </span>
            ))}
          </div>

          {/* Coordinates, bottom left */}
          <div className="absolute bottom-2 left-2 hidden items-center gap-1 rounded border border-mag-ink-border/70 bg-mag-ink/90 px-1.5 py-1 font-mono text-[11px] text-mag-ink-text-muted backdrop-blur-sm md:flex">
            <MapPin size={12} className="shrink-0 text-mag-primary-bright" aria-hidden="true" />
            6.5244° N, 3.3792° E
          </div>
        </div>

        {/* Right panel — white, with the same header and tabs as the product */}
        <div className="hidden min-w-0 flex-col border-l border-mag-border bg-mag-surface sm:flex">
          <div className="flex items-center justify-between gap-1 border-b border-mag-border px-2.5 py-2">
            <div className="min-w-0">
              <div className="font-mono text-[11px] font-bold uppercase tracking-[0.18em] text-mag-text-muted">
                Panel
              </div>
              <div className="truncate text-[11px] font-bold text-mag-text">{activeTab}</div>
            </div>
            <span className="inline-flex shrink-0 items-center gap-1 font-mono text-[11px] font-bold uppercase tracking-wider text-emerald-700">
              <span className="h-1 w-1 rounded-full bg-emerald-500" />
              Live
            </span>
          </div>

          <div className="flex gap-0.5 overflow-hidden border-b border-mag-border px-1 py-1.5">
            {tabs.map((tab) => (
              <span
                key={tab}
                className={cn(
                  'shrink-0 rounded px-1 py-0.5 font-mono text-[11px] font-bold uppercase tracking-normal',
                  tab === activeTab
                    ? 'border border-mag-primary/30 bg-mag-primary/[0.08] text-mag-primary'
                    : 'border border-transparent text-mag-text-muted',
                )}
              >
                {tab}
              </span>
            ))}
          </div>

          <div className="flex-1 overflow-hidden">
            {activeTab === 'Commands' ? (
              <CommandsTab />
            ) : activeTab === 'Evidence' ? (
              <EvidenceTab />
            ) : (
              <WaariTab />
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
