'use client';

import { Code2, Github, Server, Lock, HeartHandshake, ArrowUpRight, Terminal } from 'lucide-react';

const REPO_URL = 'https://github.com/OluwanifemiTinubu/magneetar';
const SELF_HOST_URL = `${REPO_URL}#self-hosting`;

const PILLARS = [
  {
    icon: HeartHandshake,
    title: 'Free, forever',
    body: 'No paid plans, no device tiers, no credit card. Every feature in the dashboard and the app is included for everyone.',
  },
  {
    icon: Server,
    title: 'Runs on your hardware',
    body: 'One Docker command starts the API, dashboard, Postgres, and Redis. Your location history never has to leave your server.',
  },
  {
    icon: Lock,
    title: 'Auditable end to end',
    body: 'Server, dashboard, and Android client are all in the same repository. Verify the encryption and the telemetry yourself.',
  },
  {
    icon: Code2,
    title: 'AGPL-3.0',
    body: 'Use it, change it, host it. If you run a modified version as a service, publish your changes so everyone benefits.',
  },
];

export function OpenSource({ authed }: { authed: boolean }) {
  return (
    <section
      id="open-source"
      className="section-ink relative scroll-mt-20 overflow-hidden py-28 sm:py-36"
    >
      <div className="relative mx-auto max-w-7xl px-5 sm:px-8">
        <div className="mx-auto mb-14 max-w-2xl text-center">
          <div className="mb-5 inline-flex items-center gap-2 rounded-full border border-mag-border/60 bg-mag-surface px-3 py-1">
            <Code2 size={12} className="text-mag-primary-bright" />
            <span className="font-mono text-[11px] font-bold tracking-[0.2em] text-mag-text-muted">
              OPEN SOURCE
            </span>
          </div>
          <h2 className="text-3xl font-extrabold leading-tight tracking-tight text-white sm:text-4xl">
            Free software.
            <br />
            <span className="text-mag-text-muted">Not free-to-start.</span>
          </h2>
          <p className="mt-5 leading-relaxed text-mag-text-muted">
            Magneetar is not a business with a free tier. There is no paid tier. The code is public,
            the license is AGPL-3.0, and the same build runs on our server and yours.
          </p>
        </div>

        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {PILLARS.map((pillar) => (
            <div
              key={pillar.title}
              className="flex flex-col rounded-2xl border border-mag-border bg-gradient-to-b from-mag-surface to-mag-bg p-7 transition-all duration-300 hover:-translate-y-1 hover:border-mag-primary/35"
            >
              <div className="mb-5 flex h-10 w-10 items-center justify-center rounded-lg border border-mag-border bg-mag-surface">
                <pillar.icon size={18} className="text-mag-primary-bright" />
              </div>
              <div className="text-sm font-bold tracking-wide text-white">{pillar.title}</div>
              <p className="mt-3 text-[12.5px] leading-relaxed text-mag-text-muted">
                {pillar.body}
              </p>
            </div>
          ))}
        </div>

        <div className="mt-10 flex flex-col items-center gap-4">
          <div className="flex flex-wrap items-center justify-center gap-3">
            <a
              href={REPO_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="group inline-flex items-center justify-center gap-2 rounded-xl bg-mag-primary px-6 py-3.5 text-[11px] font-bold uppercase tracking-wider text-white shadow-glow-md transition-all duration-300 hover:bg-mag-primary-dim hover:shadow-glow-lg"
            >
              <Github size={14} />
              Source on GitHub
              <ArrowUpRight
                size={12}
                className="opacity-70 transition-transform group-hover:-translate-y-0.5 group-hover:translate-x-0.5"
              />
            </a>
            <a
              href={SELF_HOST_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="group inline-flex items-center justify-center gap-2 rounded-xl border border-mag-border/50 px-6 py-3.5 text-[11px] font-bold uppercase tracking-wider text-mag-text-muted transition-all duration-300 hover:border-mag-border hover:bg-mag-surface hover:text-mag-text"
            >
              <Terminal size={14} />
              Self-host guide
            </a>
            {!authed && (
              <a
                href="/signup"
                className="group inline-flex items-center justify-center gap-2 rounded-xl border border-mag-border/50 px-6 py-3.5 text-[11px] font-bold uppercase tracking-wider text-mag-text-muted transition-all duration-300 hover:border-mag-border hover:bg-mag-surface hover:text-mag-text"
              >
                Use the hosted instance
              </a>
            )}
          </div>
          <p className="max-w-xl text-center font-mono text-[11px] text-mag-text-muted">
            Licensed AGPL-3.0 · No commercial edition · Contributions welcome
          </p>
        </div>
      </div>
    </section>
  );
}
