'use client';

import { ArrowRight, ShieldCheck, Check } from 'lucide-react';
import { VersionBadge } from './VersionBadge';
import { MagneticButton } from '@/components/ui/MagneticButton';
import { AnimatedCounter } from '@/components/ui/AnimatedCounter';
import { ProductPreview } from './ProductPreview';

const HERO_STATS: { value: number; label: string; prefix?: string; suffix?: string }[] = [
  { value: 3, label: 'second GPS updates', suffix: 's' },
  { value: 25, label: 'M+ phones stolen yearly in Nigeria' },
  { value: 11, label: 'recovery rate without Magneetar', suffix: '%' },
  { value: 100, label: 'open source, AGPL-3.0', suffix: '%' },
];

export function Hero({ authed }: { authed: boolean }) {
  return (
    <section className="relative overflow-hidden bg-mag-bg pt-28 pb-20 sm:pt-36 sm:pb-28">
      {/* One soft wine wash behind the copy — no second background */}
      <div className="pointer-events-none absolute -top-40 left-1/2 h-[520px] w-[900px] -translate-x-1/2 rounded-full bg-mag-primary/[0.06] blur-[120px]" />

      <div className="relative mx-auto max-w-7xl px-5 sm:px-8">
        <div className="grid items-center gap-12 lg:grid-cols-2 lg:gap-16">
          {/* ─── Left: Copy ─────────────────────────────────────────────── */}
          <div className="relative z-10">
            <VersionBadge />

            <h1 className="mt-8 text-balance text-4xl font-extrabold leading-[1.05] tracking-[-0.035em] text-mag-text sm:text-5xl lg:text-[3.5rem]">
              Protect what you own.
              <br />
              <span className="text-mag-primary">Stay close to</span>
              <br />
              <span className="text-mag-primary">who you love.</span>
            </h1>

            <p className="mt-6 max-w-xl text-lg leading-relaxed text-mag-text-muted">
              Anti-theft tracking for Android — when your phone is stolen, it keeps reporting its
              location, captures evidence, and lets you lock it remotely. Built for Africa.
            </p>

            {/* CTAs */}
            <div className="mt-9 flex flex-wrap items-center gap-3">
              {authed ? (
                <MagneticButton as="a" href="/dashboard" className="btn-mag-primary !px-7 !py-3.5">
                  <ShieldCheck size={16} />
                  Open Command Center
                  <ArrowRight size={16} />
                </MagneticButton>
              ) : (
                <>
                  <MagneticButton as="a" href="/signup" className="btn-mag-primary !px-7 !py-3.5">
                    Get Started
                    <ArrowRight size={16} />
                  </MagneticButton>
                  <MagneticButton as="a" href="/login" className="btn-mag-ghost !px-6 !py-3.5">
                    Sign In
                  </MagneticButton>
                </>
              )}
            </div>

            <div className="mt-4 flex items-center gap-2">
              <Check size={14} className="text-mag-primary" />
              <span className="font-mono text-[12px] text-mag-text-muted">
                Free software · AGPL-3.0 · No paid tiers
              </span>
            </div>

            {/* Stats — black numbers on paper, one hairline above */}
            <div className="mt-12 grid max-w-xl grid-cols-2 gap-6 border-t border-mag-border pt-7 sm:grid-cols-4">
              {HERO_STATS.map((stat) => (
                <div key={stat.label}>
                  <div className="font-mono text-xl font-bold tabular-nums text-mag-text">
                    <AnimatedCounter
                      value={stat.value}
                      prefix={stat.prefix}
                      suffix={stat.suffix}
                      className="text-xl"
                    />
                  </div>
                  <div className="mt-1 font-mono text-[11px] font-semibold uppercase tracking-wider text-mag-text-muted">
                    {stat.label}
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* ─── Right: the command center, redrawn from live tokens ────── */}
          <div className="relative z-10">
            <figure className="relative">
              <div className="absolute -inset-6 -z-10 rounded-[32px] bg-mag-primary/[0.06] blur-[50px]" />
              <ProductPreview variant="command" />
              <figcaption className="mt-3 flex items-center justify-center gap-2 font-mono text-[11px] text-mag-text-muted">
                <span className="h-1.5 w-1.5 rounded-full bg-mag-primary" />
                Interface preview · no live account data shown
              </figcaption>
            </figure>
          </div>
        </div>
      </div>
    </section>
  );
}
