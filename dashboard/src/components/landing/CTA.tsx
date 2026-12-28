'use client';

import { ArrowRight, ShieldCheck, Download, Check } from 'lucide-react';
import { MagneticButton } from '@/components/ui/MagneticButton';

export function CTA({ authed }: { authed: boolean }) {
  return (
    <section className="section-ink relative overflow-hidden py-20 sm:py-28">
      {/* One wine glow, no second background */}
      <div className="pointer-events-none absolute inset-0">
        <div className="absolute left-1/2 top-1/2 h-[400px] w-[700px] -translate-x-1/2 -translate-y-1/2 rounded-full bg-mag-primary/[0.16] blur-[140px]" />
      </div>

      <div className="relative mx-auto max-w-5xl px-5 text-center sm:px-8">
        <h2 className="text-4xl font-extrabold leading-[1.05] tracking-tight text-mag-ink-text sm:text-5xl lg:text-6xl">
          Never lose track of
          <br />
          <span className="text-mag-primary-bright">what — or who — matters.</span>
        </h2>
        <p className="mx-auto mt-6 max-w-xl text-lg leading-relaxed text-mag-ink-text-muted">
          Create your account, install the app, protect every device you own, and keep your people
          close — all within minutes.
        </p>

        <div className="mt-10 flex flex-wrap items-center justify-center gap-3">
          {authed ? (
            <MagneticButton as="a" href="/dashboard" className="btn-mag-primary !px-8 !py-4">
              <ShieldCheck size={16} />
              Open Command Center
              <ArrowRight size={16} />
            </MagneticButton>
          ) : (
            <MagneticButton as="a" href="/signup" className="btn-mag-primary !px-8 !py-4">
              Get Started
              <ArrowRight size={16} />
            </MagneticButton>
          )}
          <MagneticButton
            as="a"
            href="/login"
            className="inline-flex items-center justify-center gap-2 rounded-lg border border-mag-ink-border px-6 py-4 text-sm font-bold tracking-wide text-mag-ink-text-dim transition-colors hover:border-mag-ink-border-bright hover:bg-mag-ink-raised hover:text-mag-ink-text"
          >
            I have an account
          </MagneticButton>
          <MagneticButton
            as="a"
            href="/download"
            className="inline-flex items-center justify-center gap-2 rounded-lg border border-mag-ink-border px-6 py-4 text-sm font-bold tracking-wide text-mag-ink-text-dim transition-colors hover:border-mag-ink-border-bright hover:bg-mag-ink-raised hover:text-mag-ink-text"
          >
            <Download size={16} />
            Download APK
          </MagneticButton>
        </div>

        <div className="mt-6 flex items-center justify-center gap-2">
          <Check size={14} className="text-mag-primary-bright" />
          <span className="font-mono text-[12px] text-mag-ink-text-muted">
            Free software · No credit card · No paid tiers
          </span>
        </div>
      </div>
    </section>
  );
}
