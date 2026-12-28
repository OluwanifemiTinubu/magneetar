'use client';

import { FileArchive } from 'lucide-react';
import { useLiveServerInfo, statusDotClass } from './VersionBadge';
import { SOURCE_TARBALL_URL } from '@/lib/utils';

const FOOTER_LINKS = [
  {
    title: 'Product',
    links: [
      { label: 'Features', href: '#features' },
      { label: 'How it works', href: '#features' },
      { label: 'Why Africa', href: '#africa' },
      { label: 'Our story', href: '#our-story' },
      { label: 'Security', href: '#security' },
      { label: 'Open source', href: '#open-source' },
    ],
  },
  {
    title: 'Resources',
    links: [
      { label: 'Download APK', href: '/download' },
      {
        label: 'Source code (GitHub)',
        href: 'https://github.com/OluwanifemiTinubu/magneetar',
      },
      {
        label: 'Self-hosting guide',
        href: 'https://github.com/OluwanifemiTinubu/magneetar#self-hosting',
      },
      { label: 'System Status', href: 'https://api.magneetar.me/health' },
      { label: 'Responsible Disclosure', href: '/.well-known/security.txt' },
    ],
  },
  {
    title: 'Legal',
    links: [
      { label: 'Privacy Policy', href: '/privacy' },
      { label: 'Terms of Service', href: '/terms' },
    ],
  },
];

export function Footer() {
  const { version, status } = useLiveServerInfo();
  return (
    <footer className="relative border-t border-mag-ink-border bg-mag-ink">
      <div className="mx-auto max-w-7xl px-5 py-14 sm:px-8">
        <div className="grid gap-10 md:grid-cols-[1.4fr_1fr_1fr_1fr]">
          <div>
            <div className="flex items-center gap-2.5">
              <img src="/brand/mark.svg" alt="Magneetar" className="h-9 w-9 rounded-lg" />
              <div className="leading-none">
                <div className="text-sm font-bold tracking-[0.25em] text-mag-ink-text">
                  MAGNEETAR
                </div>
                <div className="mt-1 font-mono text-[11px] tracking-[0.3em] text-mag-ink-text-muted">
                  TRACK · PROTECT · RECOVER
                </div>
              </div>
            </div>
            <p className="mt-5 max-w-sm text-[13px] leading-relaxed text-mag-ink-text-muted">
              Anti-theft tracking for Android. When your phone is stolen, it keeps reporting its
              location, captures evidence, and lets you lock it remotely. Built for Africa.
            </p>
            <div className="mt-6 flex items-center gap-3">
              <a
                href={SOURCE_TARBALL_URL}
                target="_blank"
                rel="noopener noreferrer"
                className="flex h-9 w-9 items-center justify-center rounded-lg border border-mag-ink-border bg-mag-ink-raised text-mag-ink-text-muted transition-all hover:border-mag-ink-border-bright hover:text-mag-ink-text"
                aria-label="Source code"
              >
                <FileArchive size={16} />
              </a>{' '}
              <a
                href="https://api.magneetar.me/health"
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex h-9 items-center gap-2 rounded-lg border border-mag-ink-border bg-mag-ink-raised px-3.5 font-mono text-[11px] font-bold tracking-wider text-mag-ink-text-muted transition-all hover:border-mag-ink-border-bright hover:text-mag-ink-text"
                title={`Live: api.magneetar.me reports ${status}`}
              >
                <span className="relative flex h-1.5 w-1.5">
                  <span
                    className={`absolute inline-flex h-full w-full animate-ping rounded-full opacity-60 ${statusDotClass(status)}`}
                  />
                  <span
                    className={`relative inline-flex h-1.5 w-1.5 rounded-full ${statusDotClass(status)}`}
                  />
                </span>
                ALL SYSTEMS OPERATIONAL
              </a>
            </div>
          </div>

          {FOOTER_LINKS.map((col) => (
            <div key={col.title}>
              <div className="mb-4 font-mono text-[11px] font-bold uppercase tracking-[0.25em] text-mag-ink-text-muted">
                {col.title}
              </div>
              <ul className="space-y-2.5">
                {col.links.map((link) => (
                  <li key={link.label}>
                    <a
                      href={link.href}
                      target={link.href.startsWith('http') ? '_blank' : undefined}
                      rel={link.href.startsWith('http') ? 'noopener noreferrer' : undefined}
                      className="text-[13px] text-mag-ink-text-muted transition-colors hover:text-mag-ink-text"
                    >
                      {link.label}
                    </a>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>

        <div className="mt-12 flex flex-col items-center justify-between gap-3 border-t border-mag-ink-border pt-6 sm:flex-row">
          <span className="font-mono text-[11px] text-mag-ink-text-muted">
            © {new Date().getFullYear()} Magneetar · Made in Lagos, Nigeria
          </span>
          <span className="font-mono text-[11px] tracking-wider text-mag-ink-text-muted">
            v{version} · BUILT FOR RECOVERY &amp; CONNECTION
          </span>
        </div>
      </div>
    </footer>
  );
}
