'use client';

import { Smartphone, BellRing, BatteryCharging, FileCheck2, TrendingDown } from 'lucide-react';

const AFRICA_STATS = [
  {
    value: '25M+',
    label: 'phones stolen in Nigeria',
    detail: 'Recorded across a single 12-month period',
  },
  {
    value: '₦45,000+',
    label: 'to attempt recovery',
    detail: 'And even then, there are no guarantees',
  },
  {
    value: '11.7%',
    label: 'recovery rate',
    detail: 'Fewer than 1 in 8 thefts end in recovery',
  },
];

const AFRICA_POINTS = [
  {
    icon: BellRing,
    title: 'Alerts that reach you',
    description:
      'Multi-channel alerts tuned for Nigerian networks — push, email, and SMS — so you know the moment something is wrong. WhatsApp alerting is in development.',
  },
  {
    icon: BatteryCharging,
    title: 'Survives the phones people use',
    description:
      'Survives battery-saving modes on Huawei, Xiaomi, Oppo, Vivo, and Realme — phones that kill most tracking apps.',
  },
  {
    icon: FileCheck2,
    title: 'Evidence that holds up',
    description:
      'Tamper-evident photo, audio, and location evidence, packaged into PDF reports you can take to the police.',
  },
];

export function Africa() {
  return (
    <section id="africa" className="relative scroll-mt-20 overflow-hidden bg-mag-bg py-20 sm:py-28">
      <div className="relative mx-auto max-w-7xl px-5 sm:px-8">
        <div className="mx-auto mb-14 max-w-3xl text-center">
          <div className="badge-dark mb-5">
            <TrendingDown size={12} className="text-red-600" />
            <span>THE PROBLEM</span>
          </div>
          <h2 className="text-3xl font-extrabold leading-tight tracking-tight text-mag-text sm:text-4xl">
            Built for <span className="text-mag-primary">Africa.</span>
          </h2>
          <p className="mt-5 leading-relaxed text-mag-text-muted">
            Phone theft is the most common crime in Nigeria — and fewer than 1 in 8 reported thefts
            ever end in recovery. Magneetar was designed to change that number.
          </p>
        </div>

        {/* Stats */}
        <div className="mx-auto grid max-w-5xl gap-5 sm:grid-cols-3">
          {AFRICA_STATS.map((stat) => (
            <div
              key={stat.label}
              className="group relative rounded-2xl border border-mag-border bg-mag-surface p-7 text-center shadow-elevation-1 transition-all duration-300 hover:border-mag-primary/35 hover:shadow-elevation-3"
            >
              {/* Wine accent line at top */}
              <div className="absolute left-10 right-10 top-0 h-px bg-gradient-to-r from-transparent via-mag-primary/35 to-transparent transition-all duration-500 group-hover:via-mag-primary/70" />

              <div className="font-mono text-4xl font-extrabold tabular-nums text-mag-text sm:text-5xl">
                {stat.value}
              </div>
              <div className="mt-3 text-sm font-semibold leading-snug text-mag-text-dim">
                {stat.label}
              </div>
              <div className="mt-2 text-[12px] leading-relaxed text-mag-text-muted">
                {stat.detail}
              </div>
            </div>
          ))}
        </div>

        {/* Points */}
        <div className="mx-auto mt-14 grid max-w-5xl gap-4 md:grid-cols-3">
          {AFRICA_POINTS.map((point) => (
            <div
              key={point.title}
              className="group flex items-start gap-4 rounded-2xl border border-mag-border bg-mag-surface p-6 transition-all duration-300 hover:border-mag-primary/35"
            >
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-mag-primary/25 bg-mag-primary/[0.07] transition-all group-hover:bg-mag-primary/[0.12]">
                <point.icon size={16} className="text-mag-primary" />
              </div>
              <div>
                <div className="text-sm font-semibold text-mag-text">{point.title}</div>
                <div className="mt-1 text-[12.5px] leading-relaxed text-mag-text-muted">
                  {point.description}
                </div>
              </div>
            </div>
          ))}
        </div>

        <div className="mt-10 flex items-center justify-center gap-2 font-mono text-[11px] text-mag-text-muted">
          <Smartphone size={12} />
          <span>
            Source: National Bureau of Statistics — Crime Experience &amp; Security Perception
            Survey, 2024
          </span>
        </div>
      </div>
    </section>
  );
}
