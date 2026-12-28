'use client';

import { Check } from 'lucide-react';

const WHY_MAGNEETAR = [
  {
    title: 'It works when your phone is off',
    description:
      'Most tracking apps die when the phone goes offline. Magneetar queues location data and uploads it the moment the phone reconnects.',
  },
  {
    title: 'Built for the phones Nigerians actually use',
    description:
      'Huawei, Xiaomi, Oppo, Vivo, Realme — these phones kill most tracking apps to save battery. Magneetar survives because it was designed for them.',
  },
  {
    title: 'Evidence you can take to the police',
    description:
      'Not just a location pin. Photos of whoever has your phone, audio recordings, and a timeline of everything that happened.',
  },
  {
    title: 'Alerts that reach you on any network',
    description:
      'Push, email, and SMS alerts tuned for MTN, Airtel, Glo, and 9mobile — you know the moment something is wrong. WhatsApp alerting is in development.',
  },
  {
    title: 'Lock it remotely, one tap',
    description:
      'See your phone on the map? Lock the screen, trigger a siren, or wipe your data — all from your dashboard in one click.',
  },
  {
    title: 'Free software, not free-to-start',
    description:
      'No credit card, no paid tiers, no feature locked behind a plan. The whole product is open source under AGPL-3.0 — audit it, self-host it, or use the hosted instance.',
  },
];

export function ComparisonTable() {
  return (
    <section className="relative overflow-hidden bg-mag-bg py-20 sm:py-28">
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        <div className="mb-16 text-center">
          <div className="badge-dark mb-5">
            <Check size={12} className="text-mag-primary" />
            <span>WHY MAGNEETAR</span>
          </div>
          <h2 className="mb-4 text-3xl font-extrabold tracking-tight text-mag-text sm:text-4xl">
            Not just another tracker.
          </h2>
          <p className="mx-auto max-w-lg text-base text-mag-text-muted">
            Google Find My Device doesn&apos;t work on most budget phones. Samsung only works on
            Samsung. Magneetar was built for everyone else.
          </p>
        </div>

        <div className="mx-auto grid max-w-5xl gap-5 md:grid-cols-2 lg:grid-cols-3">
          {WHY_MAGNEETAR.map((item) => (
            <div
              key={item.title}
              className="group flex flex-col rounded-2xl border border-mag-border bg-mag-surface p-6 shadow-elevation-1 transition-all duration-300 hover:border-mag-primary/35 hover:shadow-elevation-3"
            >
              <div className="mb-4 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-mag-primary/25 bg-mag-primary/[0.07] transition-all group-hover:bg-mag-primary/[0.12]">
                <Check size={16} className="text-mag-primary" />
              </div>
              <div className="text-sm font-semibold text-mag-text transition-colors group-hover:text-mag-primary-dim">
                {item.title}
              </div>
              <div className="mt-2 text-[12.5px] leading-relaxed text-mag-text-muted">
                {item.description}
              </div>
            </div>
          ))}
        </div>
        <p className="mt-8 text-center font-mono text-[11px] text-mag-text-muted">
          Built in Lagos, Nigeria. Designed for the 25M+ phones stolen every year.
        </p>
      </div>
    </section>
  );
}
