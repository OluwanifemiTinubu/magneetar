'use client';

import { Heart, Shield, GraduationCap } from 'lucide-react';

export function OurStory() {
  return (
    <section className="relative overflow-hidden bg-mag-bg py-20 sm:py-28">
      <div className="relative mx-auto max-w-4xl px-5 text-center sm:px-8">
        <div className="badge-dark mb-8">
          <Heart size={12} className="text-mag-primary" />
          <span>OUR STORY</span>
        </div>

        <h2 className="text-3xl font-extrabold leading-tight tracking-tight text-mag-text sm:text-4xl lg:text-5xl">
          We built this because
          <br />
          <span className="text-mag-primary">existing solutions failed us.</span>
        </h2>

        <div className="mx-auto mt-10 max-w-2xl space-y-5 text-left">
          <p className="text-[15px] leading-relaxed text-mag-text-muted">
            At universities across Nigeria and Africa, your phone is how you stay connected to
            family. When it gets stolen, you learn fast that Google Find My Device does not work
            reliably on most Android phones. Recovery agents charge tens of thousands of naira with
            no guarantee.
          </p>

          <p className="text-[15px] leading-relaxed text-mag-text-muted">
            We built Magneetar to fix that. A phone tracker that works on the phones students
            actually use, on the networks we actually have, and survives the real-world conditions
            where other trackers fail.
          </p>

          <p className="text-[15px] font-medium leading-relaxed text-mag-text">
            Free for your first device. Because everyone deserves to stay connected.
          </p>
        </div>

        <div className="mx-auto mt-14 grid max-w-3xl gap-6 sm:grid-cols-3">
          <div className="flex flex-col items-center text-center">
            <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-xl border border-mag-primary/25 bg-mag-primary/[0.07]">
              <GraduationCap size={20} className="text-mag-primary" />
            </div>
            <div className="text-sm font-semibold text-mag-text">Built by students</div>
            <div className="mt-1 text-[12px] leading-relaxed text-mag-text-muted">
              We live the problem. We built the solution.
            </div>
          </div>

          <div className="flex flex-col items-center text-center">
            <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-xl border border-mag-primary/25 bg-mag-primary/[0.07]">
              <Shield size={20} className="text-mag-primary" />
            </div>
            <div className="text-sm font-semibold text-mag-text">Built for real failure</div>
            <div className="mt-1 text-[12px] leading-relaxed text-mag-text-muted">
              Offline, battery saving, SIM change — designed to keep working where others do not.
            </div>
          </div>

          <div className="flex flex-col items-center text-center">
            <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-xl border border-mag-primary/25 bg-mag-primary/[0.07]">
              <Heart size={20} className="text-mag-primary" />
            </div>
            <div className="text-sm font-semibold text-mag-text">Free, forever</div>
            <div className="mt-1 text-[12px] leading-relaxed text-mag-text-muted">
              Every feature is open source. No paywall, no tiers, no catch.
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
