'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { Menu, X, ArrowRight, Download } from 'lucide-react';
import { cn } from '@/lib/utils';
import { ThemeToggle } from '@/components/ui/DarkMode';

const NAV_LINKS = [
  { href: '#features', label: 'Features' },
  { href: '#security', label: 'Security' },
  { href: '#open-source', label: 'Open source' },
];

export function LandingNav({ authed }: { authed: boolean }) {
  const [scrolled, setScrolled] = useState(false);
  const [open, setOpen] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 12);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  return (
    <header
      className={cn(
        'fixed inset-x-0 top-0 z-50 transition-all duration-300',
        scrolled
          ? 'border-b border-mag-border bg-mag-bg/90 backdrop-blur-xl'
          : 'border-b border-transparent bg-mag-bg/60 backdrop-blur-sm',
      )}
    >
      <nav className="mx-auto flex h-[68px] max-w-7xl items-center justify-between gap-4 px-5 sm:px-8">
        {/* Brand */}
        <Link href="/" className="group flex shrink-0 items-center gap-2.5">
          <img
            src="/brand/mark.svg"
            alt="Magneetar"
            className="h-9 w-9 rounded-lg transition-transform duration-300 group-hover:scale-105"
          />
          <div className="leading-none">
            <div className="text-sm font-bold tracking-[0.25em] text-mag-text">MAGNEETAR</div>
            <div className="mt-1 font-mono text-[11px] tracking-[0.3em] text-mag-text-muted">
              TRACK · PROTECT · RECOVER
            </div>
          </div>
        </Link>

        {/* Desktop links — one quiet pill group */}
        <div className="hidden items-center gap-0.5 rounded-full border border-mag-border bg-mag-surface p-1 md:flex">
          {NAV_LINKS.map((link) => (
            <a
              key={link.href}
              href={link.href}
              className="nav-link-hover rounded-full px-4 py-1.5 text-[12px] font-semibold text-mag-text-muted transition-colors hover:bg-mag-surface-raised hover:text-mag-text"
            >
              {link.label}
            </a>
          ))}
        </div>

        {/* Desktop CTAs */}
        <div className="hidden items-center gap-3 md:flex">
          <Link
            href="/download"
            className="inline-flex items-center gap-2 rounded-full border border-mag-border px-4 py-2 text-[12px] font-semibold text-mag-text-dim transition-colors hover:border-mag-border-light hover:bg-mag-surface"
          >
            <Download size={14} />
            Download APK
          </Link>
          {authed ? (
            <Link
              href="/dashboard"
              className="group inline-flex items-center gap-2 rounded-full bg-mag-primary px-5 py-2 text-[12px] font-bold tracking-wide text-white transition-colors hover:bg-mag-primary-dim"
            >
              Launch Dashboard
              <ArrowRight size={14} className="transition-transform group-hover:translate-x-0.5" />
            </Link>
          ) : (
            <>
              <Link
                href="/login"
                className="rounded-full px-4 py-2 text-[12px] font-semibold text-mag-text-dim transition-colors hover:bg-mag-surface"
              >
                Sign in
              </Link>
              <Link
                href="/signup"
                className="group inline-flex items-center gap-2 rounded-full bg-mag-primary px-5 py-2 text-[12px] font-bold tracking-wide text-white transition-colors hover:bg-mag-primary-dim"
              >
                Get Started
                <ArrowRight
                  size={14}
                  className="transition-transform group-hover:translate-x-0.5"
                />
              </Link>
            </>
          )}
        </div>

        {/* Theme toggle */}
        <ThemeToggle />

        {/* Mobile toggle */}
        <button
          onClick={() => setOpen(!open)}
          className="h-10 w-10 rounded-lg border border-mag-border bg-mag-surface text-mag-text-dim transition-colors hover:bg-mag-surface-raised md:hidden"
          aria-label="Toggle menu"
          aria-expanded={open}
          aria-controls="mobile-menu"
        >
          {open ? <X size={18} /> : <Menu size={18} />}
        </button>
      </nav>

      {/* Mobile menu */}
      <div
        id="mobile-menu"
        className={cn(
          'overflow-hidden border-b border-mag-border bg-mag-bg/95 backdrop-blur-xl transition-all duration-300 md:hidden',
          open ? 'max-h-[520px]' : 'max-h-0 border-b-0',
        )}
      >
        <div className="space-y-1 px-6 py-4">
          {NAV_LINKS.map((link) => (
            <a
              key={link.href}
              href={link.href}
              onClick={() => setOpen(false)}
              className="block rounded-lg px-3 py-2.5 text-sm font-semibold text-mag-text-dim transition-colors hover:bg-mag-surface-raised hover:text-mag-text"
            >
              {link.label}
            </a>
          ))}
          <div className="flex flex-col gap-2 pb-2 pt-3">
            <Link
              href="/download"
              onClick={() => setOpen(false)}
              className="inline-flex items-center justify-center gap-2 rounded-xl border border-mag-border px-5 py-3 text-[12px] font-bold uppercase tracking-wider text-mag-text-dim transition-colors hover:bg-mag-surface-raised"
            >
              <Download size={14} /> Download APK
            </Link>
            {authed ? (
              <Link
                href="/dashboard"
                onClick={() => setOpen(false)}
                className="inline-flex items-center justify-center gap-2 rounded-xl bg-mag-primary px-5 py-3 text-[12px] font-bold uppercase tracking-wider text-white"
              >
                Launch Dashboard <ArrowRight size={14} />
              </Link>
            ) : (
              <>
                <Link
                  href="/login"
                  onClick={() => setOpen(false)}
                  className="inline-flex items-center justify-center rounded-xl border border-mag-border px-5 py-3 text-[12px] font-bold uppercase tracking-wider text-mag-text-dim transition-colors hover:bg-mag-surface-raised"
                >
                  Sign in
                </Link>
                <Link
                  href="/signup"
                  onClick={() => setOpen(false)}
                  className="inline-flex items-center justify-center gap-2 rounded-xl bg-mag-primary px-5 py-3 text-[12px] font-bold uppercase tracking-wider text-white"
                >
                  Get Started <ArrowRight size={14} />
                </Link>
              </>
            )}
          </div>
        </div>
      </div>
    </header>
  );
}
