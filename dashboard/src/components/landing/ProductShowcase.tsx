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
    description: 'Black map, white pin, wine trail — the live device, at a glance',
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
    <section className="section-darker relative overflow-hidden py-20 sm:py-28">
      <div className="relative mx-auto max-w-6xl px-5 sm:px-8">
        {/* Section header */}
        <div className="mb-12 text-center">
          <div className="badge-dark mb-5">
            <Monitor size={12} className="text-mag-primary" />
            <span>The product</span>
          </div>
          <h2 className="mb-4 text-3xl font-extrabold tracking-tight text-mag-text sm:text-4xl">
            What you actually get.
          </h2>
          <p className="mx-auto max-w-lg text-base text-mag-text-muted">
            Four views of the command center. Every view is drawn from the same design tokens the
            dashboard ships with — white, black and wine.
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
                      ? 'border-mag-primary/40 bg-mag-surface shadow-elevation-3'
                      : 'border-mag-border/70 bg-transparent hover:border-mag-border-light hover:bg-mag-surface/70')
                  }
                >
                  <div className="flex items-center gap-3">
                    <div
                      className={`flex h-9 w-9 items-center justify-center rounded-lg border transition-all ${
                        selected
                          ? 'border-mag-primary/30 bg-mag-primary/[0.08]'
                          : 'border-mag-border bg-mag-surface'
                      }`}
                    >
                      <Icon
                        size={16}
                        className={selected ? 'text-mag-primary' : 'text-mag-text-muted'}
                      />
                    </div>
                    <div className="min-w-0 flex-1">
                      <span
                        className={`text-sm font-bold transition-colors ${
                          selected ? 'text-mag-text' : 'text-mag-text-dim'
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
                    {selected && <ChevronRight size={14} className="shrink-0 text-mag-primary" />}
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
