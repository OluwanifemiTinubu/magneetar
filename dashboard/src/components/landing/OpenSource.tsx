'use client';

import { Code2, Github, Server, Lock, HeartHandshake, ArrowUpRight, Terminal } from 'lucide-react';

const REPO_URL = 'https://github.com/Oluwanifemi-engineer/magneetar';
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
      className="relative py-28 sm:py-36 scroll-mt-20 overflow-hidden bg-gradient-to-b from-gray-950 via-[#060a10] to-gray-950"
    >
      <div className="relative max-w-7xl mx-auto px-5 sm:px-8">
        <div className="max-w-2xl mx-auto text-center mb-14">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full border border-emerald-500/20 bg-emerald-500/5 mb-5">
            <Code2 size={12} className="text-emerald-400" />
            <span className="text-[11px] font-mono font-bold tracking-[0.2em] text-emerald-400">
              OPEN SOURCE
            </span>
          </div>
          <h2 className="text-3xl sm:text-4xl font-extrabold tracking-tight text-white leading-tight">
            Free software.
            <br />
            <span className="bg-gradient-to-r from-gray-400 to-gray-500 bg-clip-text text-transparent">
              Not free-to-start.
            </span>
          </h2>
          <p className="mt-5 text-mag-text-muted leading-relaxed">
            Magneetar is not a business with a free tier. There is no paid tier. The code is public,
            the license is AGPL-3.0, and the same build runs on our server and yours.
          </p>
        </div>

        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-5">
          {PILLARS.map((pillar) => (
            <div
              key={pillar.title}
              className="flex flex-col rounded-2xl border border-mag-border bg-gradient-to-b from-mag-surface to-mag-bg p-7 transition-all duration-400 hover:-translate-y-1 hover:border-mag-border/50"
            >
              <div className="w-10 h-10 rounded-lg border border-mag-border bg-mag-surface flex items-center justify-center mb-5">
                <pillar.icon size={18} className="text-emerald-400" />
              </div>
              <div className="font-bold text-sm tracking-wide text-white">{pillar.title}</div>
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
              className="group inline-flex items-center justify-center gap-2 px-6 py-3.5 rounded-xl text-[11px] font-bold uppercase tracking-wider bg-mag-primary text-white hover:bg-mag-primary-dim shadow-glow-md hover:shadow-glow-lg transition-all duration-300"
            >
              <Github size={14} />
              Source on GitHub
              <ArrowUpRight
                size={12}
                className="opacity-70 transition-transform group-hover:translate-x-0.5 group-hover:-translate-y-0.5"
              />
            </a>
            <a
              href={SELF_HOST_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="group inline-flex items-center justify-center gap-2 px-6 py-3.5 rounded-xl text-[11px] font-bold uppercase tracking-wider border-mag-border/50 text-mag-text-muted hover:bg-mag-surface hover:border-mag-border hover:text-mag-text transition-all duration-300"
            >
              <Terminal size={14} />
              Self-host guide
            </a>
            {!authed && (
              <a
                href="/signup"
                className="group inline-flex items-center justify-center gap-2 px-6 py-3.5 rounded-xl text-[11px] font-bold uppercase tracking-wider border-mag-border/50 text-mag-text-muted hover:bg-mag-surface hover:border-mag-border hover:text-mag-text transition-all duration-300"
              >
                Use the hosted instance
              </a>
            )}
          </div>
          <p className="text-[11px] font-mono text-mag-text-muted text-center max-w-xl">
            Licensed AGPL-3.0 · No commercial edition · Contributions welcome
          </p>
        </div>
      </div>
    </section>
  );
}
