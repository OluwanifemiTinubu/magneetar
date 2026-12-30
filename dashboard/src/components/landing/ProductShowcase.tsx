'use client';

import { useState } from 'react';
import { Monitor, ChevronRight } from 'lucide-react';

/**
 * ProductShowcase — the real screenshots of the command center.
 *
 * The pictures are the captures in `public/screenshots/`. They show the
 * demo account's real data, so the section cannot drift from the product
 * again.
 *
 * One screenshot is shown at a time. The tabs on the left choose which
 * feature you look at, so the page is not flooded with all the shots.
 * The frame has a fixed height, so a tall phone capture never makes the
 * page jump or run past the edge of its column.
 */

const SHOTS = [
  {
    src: '/screenshots/dashboard-waari.jpg',
    label: 'Waari',
    description: 'Threat score, signals and open questions for one device',
  },
  {
    src: '/screenshots/dashboard-commands.jpg',
    label: 'Commands',
    description: 'Remote commands sent to a linked device',
  },
  {
    src: '/screenshots/dashboard-evidence.jpg',
    label: 'Evidence',
    description: 'Evidence collected for a theft case',
  },
  {
    src: '/screenshots/dashboard-zones.jpg',
    label: 'Zones',
    description: 'Safe and restricted places per device',
  },
  {
    src: '/screenshots/dashboard-mobile.jpg',
    label: 'Mobile',
    description: 'The dashboard on a phone',
  },
];

export function ProductShowcase() {
  const [activeTab, setActiveTab] = useState(0);
  const active = SHOTS[activeTab];

  return (
    <section
      aria-label="Product screenshots"
      className="section-darker relative overflow-hidden py-20 sm:py-28"
    >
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
            Real captures of the dashboard, from the demo account. Each one shows live data, not a
            mockup.
          </p>
        </div>

        <div className="grid items-start gap-6 lg:grid-cols-5">
          {/* Tab selector — takes 2 columns */}
          <div className="space-y-2 lg:col-span-2">
            {SHOTS.map((shot, i) => {
              const selected = i === activeTab;
              return (
                <button
                  key={shot.src}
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
                      <Monitor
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
                        {shot.label}
                      </span>
                      <p className="mt-0.5 text-xs leading-relaxed text-mag-text-muted">
                        {shot.description}
                      </p>
                    </div>
                    {selected && <ChevronRight size={14} className="shrink-0 text-mag-primary" />}
                  </div>
                </button>
              );
            })}
          </div>

          {/* Preview — takes 3 columns. One real capture at a time, in a
              fixed-height frame so every capture fits the same space. */}
          <div className="lg:col-span-3">
            <div className="overflow-hidden rounded-xl border border-mag-border bg-mag-surface">
              <div className="flex items-center gap-2 border-b border-mag-border bg-mag-surface-raised px-3 py-2">
                <span className="flex gap-1.5" aria-hidden="true">
                  <span className="h-2 w-2 rounded-full bg-mag-border-light" />
                  <span className="h-2 w-2 rounded-full bg-mag-border-light" />
                  <span className="h-2 w-2 rounded-full bg-mag-border-light" />
                </span>
                <span className="ml-1 truncate font-mono text-[11px] text-mag-text-muted">
                  app.magneetar.me — {active.label}
                </span>
              </div>
              <div className="flex h-[260px] items-center justify-center bg-mag-bg p-2 sm:h-[360px] lg:h-[440px]">
                <img
                  src={active.src}
                  alt={`Command Center screenshot: ${active.label}`}
                  loading="lazy"
                  decoding="async"
                  className="h-full w-full rounded-md object-contain object-top"
                />
              </div>
            </div>
            <p className="mt-3 text-center text-xs text-mag-text-muted">
              {active.description} · demo account, real data
            </p>
          </div>
        </div>

        {/* Trust badges */}
        <div className="mt-6 flex flex-wrap items-center justify-center gap-4 border-t border-mag-border pt-4">
          {['Uninstall-resistant', 'Encrypted', 'Source-available'].map((label) => (
            <span key={label} className="font-mono text-xs text-mag-text-muted">
              {label}
            </span>
          ))}
        </div>
      </div>
    </section>
  );
}
