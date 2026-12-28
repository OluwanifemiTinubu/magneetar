'use client';

import { KeyRound, Lock, FileCheck2, Fingerprint, Globe, ShieldCheck } from 'lucide-react';

const SECURITY_POINTS = [
  {
    icon: KeyRound,
    title: 'Your phone has its own lock',
    description:
      'Every phone gets a unique key when you install the app — even if someone copies the app, they cannot access your data.',
  },
  {
    icon: Lock,
    title: 'Your password is protected',
    description:
      'We never store your actual password. Even if our servers were hacked, your credentials would be safe.',
  },
  {
    icon: FileCheck2,
    title: 'Evidence that holds up',
    description:
      'Every photo and recording is sealed so it cannot be altered — evidence you can take to the police.',
  },
  {
    icon: Fingerprint,
    title: 'Lost your login? Kill it instantly',
    description:
      'If someone gets into your account, you can shut them out immediately from any device.',
  },
  {
    icon: Globe,
    title: 'Everything is encrypted',
    description:
      'Your location, commands, and evidence are all encrypted — scrambled so only you can read them.',
  },
];

export function Security() {
  return (
    <section
      id="security"
      className="section-ink relative scroll-mt-20 overflow-hidden py-20 sm:py-28"
    >
      <div className="relative mx-auto grid max-w-7xl items-center gap-14 px-5 sm:px-8 lg:grid-cols-2">
        {/* Copy */}
        <div>
          <div className="mb-5 inline-flex items-center gap-2 rounded-full border border-mag-ink-border bg-mag-ink-raised px-3 py-1">
            <Lock size={12} className="text-mag-primary-bright" />
            <span className="font-mono text-[11px] font-bold tracking-[0.2em] text-mag-ink-text-muted">
              SECURITY
            </span>
          </div>
          <h2 className="text-3xl font-extrabold leading-tight tracking-tight text-mag-ink-text sm:text-4xl">
            Your phone. Your data.
            <br />
            <span className="text-mag-primary-bright">Protected at every step.</span>
          </h2>
          <p className="mt-5 max-w-lg leading-relaxed text-mag-ink-text-muted">
            Magneetar protects your location, evidence, and account with multiple layers of security
            — so even if something goes wrong, your data stays safe.
          </p>

          <div className="mt-8 space-y-4">
            {SECURITY_POINTS.map((point) => (
              <div key={point.title} className="group flex items-start gap-4">
                <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-mag-ink-border bg-mag-ink-raised transition-all group-hover:border-mag-primary/50">
                  <point.icon
                    size={16}
                    className="text-mag-ink-text-muted transition-colors group-hover:text-mag-primary-bright"
                  />
                </div>
                <div>
                  <div className="text-sm font-semibold text-mag-ink-text">{point.title}</div>
                  <div className="mt-1 text-[12.5px] leading-relaxed text-mag-ink-text-muted">
                    {point.description}
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Shield visual */}
        <div className="relative flex items-center justify-center py-10">
          <div className="relative h-72 w-72 sm:h-80 sm:w-80">
            {/* Rotating rings */}
            <div className="absolute inset-0 animate-slow-spin rounded-full border border-mag-primary/30">
              <div className="absolute left-1/2 top-0 h-2.5 w-2.5 -translate-x-1/2 rounded-full bg-mag-primary-bright shadow-glow-sm" />
            </div>
            <div
              className="absolute inset-6 animate-slow-spin rounded-full border border-dashed border-mag-ink-border"
              style={{ animationDirection: 'reverse', animationDuration: '18s' }}
            >
              <div className="absolute bottom-0 left-1/2 h-2 w-2 -translate-x-1/2 rounded-full bg-mag-ink-text-muted" />
            </div>

            {/* Core shield */}
            <div className="absolute inset-16 flex items-center justify-center rounded-full border border-mag-primary/30 bg-gradient-to-b from-mag-primary/[0.16] to-transparent">
              {/* Hero illustration: renders a deliberately thin stroke, which is
                  the one documented exception to the icon stroke rule (see
                  STROKE_ALLOWLIST in legibility.test.ts). */}
              <ShieldCheck
                size={64}
                className="text-mag-primary-bright"
                strokeWidth={1.2}
                aria-hidden="true"
              />
            </div>

            {/* Status chips */}
            <div className="absolute -top-2 left-1/2 -translate-x-1/2 rounded-full border border-mag-primary/40 bg-mag-ink-raised px-3 py-1.5 font-mono text-[11px] font-bold text-mag-primary-bright shadow-elevation-2">
              2FA PROTECTED
            </div>
            <div className="absolute bottom-0 left-1/2 -translate-x-1/2 rounded-full border border-mag-ink-border bg-mag-ink-raised px-3 py-1.5 font-mono text-[11px] font-bold text-mag-ink-text-dim shadow-elevation-2">
              ENCRYPTED
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
