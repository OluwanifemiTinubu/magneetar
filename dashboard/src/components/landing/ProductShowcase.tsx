'use client';

import { Monitor } from 'lucide-react';

/**
 * ProductShowcase — the real screenshots of the command center.
 *
 * The pictures are the captures in `docs/screenshots/`, copied into
 * `public/screenshots/`. They show the demo account's real data, so the
 * section cannot drift from the product again.
 */

const SHOTS = [
  {
    src: '/screenshots/dashboard-waari.jpg',
    label: 'Waari',
    description: 'Threat score and open questions for one device',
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
            Real captures of the dashboard, from the demo account. Each one shows live data, not a
            mockup.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {SHOTS.map((shot) => (
            <figure key={shot.src} className="rounded-xl border border-mag-border bg-mag-surface">
              <img
                src={shot.src}
                alt={`Command Center screenshot: ${shot.label}`}
                className="w-full h-auto"
              />
              <figcaption className="border-t border-mag-border px-4 py-3">
                <div className="font-mono text-xs font-bold uppercase tracking-wider text-mag-text">
                  {shot.label}
                </div>
                <div className="mt-1 text-xs leading-relaxed text-mag-text-muted">
                  {shot.description}
                </div>
              </figcaption>
            </figure>
          ))}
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
