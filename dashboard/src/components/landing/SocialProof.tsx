'use client';

import { ShieldCheck, Lock, EyeOff, Users, Zap, Globe } from 'lucide-react';

/**
 * SocialProof — replaces fictional testimonials with verifiable metrics.
 * No made-up names, no fake quotes. Just honest, auditable claims.
 */

const VERIFIABLE_CLAIMS = [
  {
    metric: '3s',
    label: 'location updates',
    detail: 'Accurate, street-level GPS coordinates',
    icon: Zap,
  },
  {
    metric: 'Tamper-evident',
    label: 'evidence for police',
    detail: 'Photos, audio, and location records that cannot be altered',
    icon: Lock,
  },
  {
    metric: 'Works',
    label: 'offline',
    detail: 'Location pings queue when offline and sync when reconnected',
    icon: ShieldCheck,
  },
  {
    metric: 'Zero',
    label: 'data sold',
    detail: 'We never sell, share, or monetize your location data',
    icon: EyeOff,
  },
];

const ARCHITECTURE_FACTS = [
  {
    icon: Globe,
    title: 'Built for Africa',
    description:
      'Designed for Nigerian networks — works on MTN, Airtel, Glo, and 9mobile. Tuned for the phones people actually use.',
  },
  {
    icon: Users,
    title: 'Share with family',
    description:
      'Protect your spouse, kids, or teammates from one account. See everyone on a single dashboard.',
  },
  {
    icon: EyeOff,
    title: 'Your data stays yours',
    description:
      "We don't sell, share, or monetize your location data. Your information stays on secure servers.",
  },
];

export function SocialProof() {
  return (
    <section className="section-darker relative overflow-hidden py-20 sm:py-28">
      <div className="relative mx-auto max-w-6xl px-5 sm:px-8">
        {/* Section header */}
        <div className="mb-14 text-center">
          <div className="badge-dark mb-5">
            <ShieldCheck size={12} className="text-mag-primary" />
            <span>WHY MAGNEETAR</span>
          </div>
          <h2 className="mb-4 text-3xl font-extrabold tracking-tight text-mag-text sm:text-4xl">
            Why people trust Magneetar.
          </h2>
          <p className="mx-auto max-w-lg text-base text-mag-text-muted">
            Built for the moment your phone disappears. Here's what makes Magneetar different.
          </p>
        </div>

        {/* Verifiable metrics */}
        <div className="mb-14 grid grid-cols-2 gap-4 sm:grid-cols-4">
          {VERIFIABLE_CLAIMS.map((item) => (
            <div
              key={item.label}
              className="group rounded-xl border border-mag-border bg-mag-surface py-6 text-center transition-all duration-300 hover:border-mag-primary/35"
            >
              <item.icon
                size={18}
                className="mx-auto mb-3 text-mag-text-muted transition-colors group-hover:text-mag-primary"
              />
              <div className="px-2 font-mono text-xl font-extrabold tabular-nums text-mag-text sm:text-2xl">
                {item.metric}
              </div>
              <div className="mt-1.5 font-mono text-[11px] font-semibold uppercase tracking-wider text-mag-text-muted">
                {item.label}
              </div>
              <div className="mt-1.5 px-2 text-[11px] leading-relaxed text-mag-text-muted">
                {item.detail}
              </div>
            </div>
          ))}
        </div>

        {/* Architecture facts */}
        <div className="mx-auto grid max-w-5xl gap-5 md:grid-cols-3">
          {ARCHITECTURE_FACTS.map((fact) => (
            <div
              key={fact.title}
              className="group flex items-start gap-4 rounded-2xl border border-mag-border bg-mag-surface p-6 transition-all duration-300 hover:border-mag-primary/35"
            >
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-mag-primary/25 bg-mag-primary/[0.07] transition-all group-hover:bg-mag-primary/[0.12]">
                <fact.icon size={16} className="text-mag-primary" />
              </div>
              <div>
                <div className="text-sm font-semibold text-mag-text">{fact.title}</div>
                <div className="mt-1 text-[12.5px] leading-relaxed text-mag-text-muted">
                  {fact.description}
                </div>
              </div>
            </div>
          ))}
        </div>

        {/* Trust note */}
        <div className="mt-10 flex flex-col items-center justify-center gap-3 font-mono text-[11px] text-mag-text-muted sm:flex-row">
          <span>BUILT IN NIGERIA · FOR NIGERIA</span>
          <span className="h-1 w-1 rounded-full bg-mag-primary/50" />
          <span className="text-mag-primary-dim">FREE TO START · NO CREDIT CARD</span>
        </div>
      </div>
    </section>
  );
}
