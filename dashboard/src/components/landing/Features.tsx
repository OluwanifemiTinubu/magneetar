'use client';

import {
  Brain,
  MapPin,
  Camera,
  Radar,
  Zap,
  ShieldCheck,
  Smartphone,
  Lock,
  Eye,
  FileText,
  BellRing,
} from 'lucide-react';
import { TiltCard } from '@/components/ui/TiltCard';

const FEATURES = [
  {
    icon: Brain,
    title: 'Theft Detection',
    description:
      'Knows the difference between you and a thief. Spots SIM changes, failed unlocks, and suspicious movement — and alerts you instantly.',
    accent: true,
  },
  {
    icon: MapPin,
    title: 'Live Tracking',
    description:
      'Watch your phone move on the map in real time. Updates every 3 seconds with accurate, street-level coordinates.',
    accent: false,
  },
  {
    icon: Camera,
    title: 'Photo & Audio Evidence',
    description:
      'Remotely trigger the camera and microphone to capture who has your phone — photos and recordings that cannot be altered.',
    accent: false,
  },
  {
    icon: Radar,
    title: 'Safe Zone Alerts',
    description:
      'Set a safe zone around your home or office. Get alerted the moment your phone leaves — and set auto-actions like triggering the siren.',
    accent: false,
  },
  {
    icon: Zap,
    title: 'One-Tap Remote Control',
    description:
      'Lock the screen, blast the siren, capture evidence, or wipe your data — all from the dashboard with one tap.',
    accent: true,
  },
  {
    icon: BellRing,
    title: 'Alerts on Every Channel',
    description:
      'Push, email, and SMS alerts — so you know the moment something happens, even on slow networks. WhatsApp alerting is in development.',
    accent: false,
  },
  {
    icon: Lock,
    title: 'Remote Lock & Wipe',
    description:
      'Lock your phone remotely with a custom message. If it is gone for good, wipe your data to protect your privacy.',
    accent: false,
  },
  {
    icon: Smartphone,
    title: 'Works Offline',
    description:
      'When your phone has no internet, it saves location data and uploads it the moment it reconnects — nothing is lost.',
    accent: false,
  },
  {
    icon: Eye,
    title: 'Works on Any Android',
    description:
      'Huawei, Xiaomi, Oppo, Vivo, Realme — phones that kill most tracking apps. Magneetar was built to survive them.',
    accent: false,
  },
  {
    icon: FileText,
    title: 'Police-Ready Reports',
    description:
      'Generate a PDF with location history, photos, and timeline — evidence you can hand to the police.',
    accent: false,
  },
];

function FeatureCard({ feature }: { feature: (typeof FEATURES)[0] }) {
  return (
    <TiltCard className="group rounded-2xl border-mag-border bg-gradient-to-b from-mag-surface to-mag-bg transition-colors duration-300 hover:border-mag-primary/40">
      <div className="relative overflow-hidden p-6">
        {/* Top accent line on hover — wine, never a status colour */}
        <div className="absolute left-0 right-0 top-0 h-px bg-gradient-to-r from-transparent via-mag-primary/0 to-transparent transition-all duration-500 group-hover:via-mag-primary/60" />

        <div
          className={`mb-4 flex h-11 w-11 items-center justify-center rounded-xl border transition-colors duration-300 ${
            feature.accent
              ? 'border-mag-primary/40 bg-mag-primary/[0.14]'
              : 'border-mag-border bg-mag-surface group-hover:border-mag-primary/30 group-hover:bg-mag-primary/[0.08]'
          }`}
        >
          <feature.icon
            size={20}
            className={`${
              feature.accent
                ? 'text-mag-primary-bright'
                : 'text-mag-text-muted group-hover:text-mag-primary-bright'
            } transition-colors duration-300`}
          />
        </div>

        <h3 className="text-sm font-bold tracking-tight text-mag-text transition-colors duration-300 group-hover:text-white">
          {feature.title}
        </h3>
        <p className="mt-2 text-[13px] leading-relaxed text-mag-text-muted transition-colors duration-300 group-hover:text-mag-text-dim">
          {feature.description}
        </p>
      </div>
    </TiltCard>
  );
}

export function Features() {
  return (
    <section id="features" className="section-ink relative scroll-mt-20 py-28 sm:py-36">
      {/* Fine white grid — quiet texture on black */}
      <div
        className="pointer-events-none absolute inset-0 opacity-[0.35]"
        style={{
          backgroundImage:
            'linear-gradient(rgba(255,255,255,0.035) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,0.035) 1px, transparent 1px)',
          backgroundSize: '24px 24px',
        }}
      />

      <div className="relative mx-auto max-w-7xl px-5 sm:px-8">
        <div className="mx-auto mb-14 max-w-2xl text-center">
          <div className="badge-dark mx-auto mb-5 w-fit">
            <span>CAPABILITIES</span>
          </div>
          <h2 className="text-3xl font-extrabold tracking-tight text-white sm:text-4xl">
            Everything you need to{' '}
            <span className="bg-gradient-to-r from-mag-primary-bright to-mag-text-dim bg-clip-text text-transparent">
              protect your phone
            </span>
          </h2>
          <p className="mx-auto mt-4 max-w-lg leading-relaxed text-mag-text-muted">
            From the moment it&apos;s stolen to the moment you recover it — Magneetar has your back.
          </p>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {FEATURES.map((feature) => (
            <FeatureCard key={feature.title} feature={feature} />
          ))}
        </div>
      </div>
    </section>
  );
}
