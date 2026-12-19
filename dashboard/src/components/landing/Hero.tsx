'use client';

import { ArrowRight, ShieldCheck, Check } from 'lucide-react';
import { VersionBadge } from './VersionBadge';
import { AuroraBackground } from '@/components/ui/AuroraBackground';
import { MagneticButton } from '@/components/ui/MagneticButton';
import { AnimatedCounter } from '@/components/ui/AnimatedCounter';

const HERO_STATS: { value: number; label: string; prefix?: string; suffix?: string }[] = [
  { value: 3, label: 'second GPS updates', suffix: 's' },
  { value: 25, label: 'M+ phones stolen yearly in Nigeria' },
  { value: 11, label: 'recovery rate without Magneetar', suffix: '%' },
  { value: 100, label: 'open source, AGPL-3.0', suffix: '%' },
];

export function Hero({ authed }: { authed: boolean }) {
  return (
    <AuroraBackground className="relative pt-28 pb-20 sm:pt-36 sm:pb-28 overflow-hidden bg-gray-950">
      <div className="relative max-w-7xl mx-auto px-5 sm:px-8">
        {/* Top glow accent */}
        <div className="absolute top-0 left-1/2 -translate-x-1/2 w-[800px] h-[400px] bg-mag-primary/[0.06] rounded-full blur-[120px] pointer-events-none" />

        <div className="grid lg:grid-cols-2 gap-12 lg:gap-16 items-center">
          {/* ─── Left: Copy ─────────────────────────────────────────────── */}
          <div className="relative z-10">
            <VersionBadge />

            {/* Main headline — large, bold, clean */}
            <h1 className="mt-8 text-4xl sm:text-5xl lg:text-[3.25rem] font-extrabold tracking-[-0.03em] text-white leading-[1.08] text-balance">
              Protect what you own.
              <br />
              <span className="text-mag-text-muted">
                Stay close to
                <br />
                who you love.
              </span>
            </h1>

            <p className="mt-6 text-lg text-mag-text-muted leading-relaxed max-w-xl">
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
              <Check size={14} className="text-emerald-400" />
              <span className="text-[12px] font-mono text-mag-text-muted">
                Free software · AGPL-3.0 · No paid tiers
              </span>
            </div>

            {/* Stats */}
            <div className="mt-12 grid grid-cols-2 sm:grid-cols-4 gap-6 max-w-xl">
              {HERO_STATS.map((stat) => (
                <div key={stat.label}>
                  <div className="text-white text-lg font-bold font-mono tabular-nums">
                    <AnimatedCounter
                      value={stat.value}
                      prefix={stat.prefix}
                      suffix={stat.suffix}
                      className="text-lg"
                    />
                  </div>
                  <div className="text-[11px] font-mono text-mag-text-muted uppercase tracking-wider mt-1 font-semibold">
                    {stat.label}
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* ─── Right: real product capture ────────────────────────────── */}
          <div className="relative z-10">
            <div className="absolute -inset-8 bg-mag-primary/[0.06] rounded-[32px] blur-[60px] pointer-events-none" />

            <figure className="relative rounded-xl overflow-hidden border border-mag-border/50 bg-mag-landing shadow-elevation-4">
              {/* Window chrome — plain and honest */}
              <div className="flex items-center gap-2 px-3 py-2 bg-mag-landing-chrome border-b border-mag-border/50">
                <div className="flex gap-1.5" aria-hidden="true">
                  <div className="w-2.5 h-2.5 rounded-full bg-mag-text-muted/40" />
                  <div className="w-2.5 h-2.5 rounded-full bg-mag-text-muted/40" />
                  <div className="w-2.5 h-2.5 rounded-full bg-mag-text-muted/40" />
                </div>
                <span className="mx-auto px-3 py-0.5 rounded-md bg-mag-surface text-[11px] font-mono text-mag-text-dim">
                  magneetar.me/dashboard
                </span>
                <div className="w-10" aria-hidden="true" />
              </div>

              <img
                src="/screenshots/command-center.webp"
                alt="The Magneetar command center: a dark live map with the device sidebar and tracked device trail"
                width={1440}
                height={810}
                loading="eager"
                fetchPriority="high"
                decoding="async"
                className="block w-full h-auto"
              />
            </figure>

            <div className="mt-3 flex items-center justify-center gap-2 text-[11px] font-mono text-mag-text-muted">
              <span className="w-1.5 h-1.5 rounded-full bg-emerald-400" />
              Real capture from the shipped dashboard — not a mockup
            </div>
          </div>
        </div>
      </div>
    </AuroraBackground>
  );
}
