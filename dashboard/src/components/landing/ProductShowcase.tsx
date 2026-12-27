'use client';

import { useState } from 'react';
import { Shield, Camera, Lock, ChevronRight, Monitor } from 'lucide-react';
import { ProductPreview, type PreviewVariant } from './ProductPreview';

/**
 * ProductShowcase — the four faces of the command center.
 *
 * The pictures are drawn by ProductPreview from the same tokens as the
 * shipped dashboard, so this section cannot show a stale palette again.
 */

const SCREENSHOTS: Array<{
  id: PreviewVariant;
  label: string;
  description: string;
}> = [
  {
    id: 'command',
    label: 'Command Center',
    description: 'Black map, wine panels, one white pin — the live device, at a glance',
  },
  {
    id: 'waari',
    label: 'Theft Detection',
    description: 'A single threat score across SIM, movement and unlock signals',
  },
  {
    id: 'evidence',
    label: 'Evidence Capture',
    description: 'A case file with a tamper-evident integrity chain',
  },
  {
    id: 'commands',
    label: 'Remote Commands',
    description: 'Lock, siren and wipe — one click each',
  },
];

const TAB_ICONS = [Monitor, Shield, Camera, Lock];

export function ProductShowcase() {
  const [activeTab, setActiveTab] = useState(0);
  const active = SCREENSHOTS[activeTab];

  return (
    <section className="relative overflow-hidden bg-mag-bg py-28 sm:py-36">
      {/* One wine glow, no second background */}
      <div className="pointer-events-none absolute left-1/2 top-0 h-[380px] w-[720px] -translate-x-1/2 rounded-full bg-mag-primary/[0.07] blur-[120px]" />

      <div className="relative mx-auto max-w-6xl px-5 sm:px-8">
        {/* Section header */}
        <div className="mb-12 text-center">
          <div className="mb-5 inline-flex items-center gap-2 rounded-full border border-mag-border/50 bg-mag-surface px-3 py-1">
            <Monitor size={12} className="text-mag-primary-bright" />
            <span className="font-mono text-[11px] font-bold uppercase tracking-[0.2em] text-mag-text-muted">
              The product
            </span>
          </div>
          <h2 className="mb-4 text-3xl font-extrabold tracking-tight text-white sm:text-4xl">
            What you actually get.
          </h2>
          <p className="mx-auto max-w-lg text-base text-mag-text-muted">
            Four views of the command center. Every view is drawn from the same design tokens the
            dashboard ships with — white, wine, black, one accent.
          </p>
        </div>

        <div className="grid items-start gap-6 lg:grid-cols-5">
          {/* Preview — takes 3 columns */}
          <div className="lg:col-span-3">
            <div className="transition-all duration-500">
              <ProductPreview variant={active.id} />
              <p className="mt-3 text-center font-mono text-[11px] text-mag-text-muted">
                Interface preview · no live account data shown
              </p>
            </div>
          </div>

          {/* Tab selector — takes 2 columns */}
          <div className="space-y-2 lg:col-span-2">
            {SCREENSHOTS.map((s, i) => {
              const Icon = TAB_ICONS[i];
              const selected = i === activeTab;
              return (
                <button
                  key={s.id}
                  onClick={() => setActiveTab(i)}
                  aria-pressed={selected}
                  className={
                    'w-full rounded-xl border p-3.5 text-left transition-all duration-300 ' +
                    (selected
                      ? 'border-mag-primary/40 bg-mag-surface-raised shadow-glow-sm'
                      : 'border-mag-border/25 hover:border-mag-border/50 hover:bg-mag-surface')
                  }
                >
                  <div className="flex items-center gap-3">
                    <div
                      className={`flex h-9 w-9 items-center justify-center rounded-lg border transition-all ${
                        selected
                          ? 'border-mag-primary/40 bg-mag-primary/[0.14]'
                          : 'border-mag-border bg-mag-surface'
                      }`}
                    >
                      <Icon
                        size={16}
                        className={selected ? 'text-mag-primary-bright' : 'text-mag-text-muted'}
                      />
                    </div>
                    <div className="min-w-0 flex-1">
                      <span
                        className={`text-sm font-bold transition-colors ${
                          selected ? 'text-white' : 'text-mag-text-muted'
                        }`}
                      >
                        {s.label}
                      </span>
                      {selected && (
                        <p className="mt-0.5 text-xs leading-relaxed text-mag-text-muted">
                          {s.description}
                        </p>
                      )}
                    </div>
                    {selected && (
                      <ChevronRight size={14} className="shrink-0 text-mag-primary-bright" />
                    )}
                  </div>
                </button>
              );
            })}

            {/* Trust badges */}
            <div className="mt-3 flex items-center gap-4 border-t border-mag-border pt-4">
              {['Uninstall-resistant', 'Encrypted', 'Source-available'].map((label) => (
                <span key={label} className="font-mono text-xs text-mag-text-muted">
                  {label}
                </span>
              ))}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
