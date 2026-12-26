'use client';

/**
 * Signs the dashboard out after a period with no input.
 *
 * Mounted once by the dashboard layout. Any mouse, key, touch or scroll event
 * counts as activity. On timeout the stored token is removed, the store is
 * cleared, and the browser goes to /login with a reason, so the next person
 * sees the sign-in screen instead of the owner's devices.
 */

import { useEffect, useRef } from 'react';
import { useStore } from '@/store/useStore';
import { DASHBOARD_IDLE_TIMEOUT_MS, isIdleExpired } from '@/lib/session';

const ACTIVITY_EVENTS = ['mousedown', 'keydown', 'touchstart', 'scroll', 'mousemove'] as const;

/** How often the idle clock is checked. */
const CHECK_INTERVAL_MS = 15_000;

export function useIdleLogout(timeoutMs: number = DASHBOARD_IDLE_TIMEOUT_MS) {
  const lastActivityAt = useRef(Date.now());

  useEffect(() => {
    const markActive = () => {
      lastActivityAt.current = Date.now();
    };

    ACTIVITY_EVENTS.forEach((name) => window.addEventListener(name, markActive, { passive: true }));

    const timer = window.setInterval(() => {
      if (!isIdleExpired(lastActivityAt.current, Date.now(), timeoutMs)) return;
      window.clearInterval(timer);
      sessionStorage.removeItem('mt_api_key');
      sessionStorage.removeItem('mt_server_url');
      useStore.getState().logout();
      window.location.href = '/login?reason=idle';
    }, CHECK_INTERVAL_MS);

    return () => {
      ACTIVITY_EVENTS.forEach((name) => window.removeEventListener(name, markActive));
      window.clearInterval(timer);
    };
  }, [timeoutMs]);
}
