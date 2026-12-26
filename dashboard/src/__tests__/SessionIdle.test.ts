import { describe, it, expect } from '@jest/globals';
import { DASHBOARD_IDLE_TIMEOUT_MS, isIdleExpired } from '@/lib/session';

describe('isIdleExpired', () => {
  const now = 1_000_000_000;

  it('never expires when activity was never recorded', () => {
    expect(isIdleExpired(0, now)).toBe(false);
  });

  it('stays signed in just under the limit', () => {
    expect(isIdleExpired(now - (DASHBOARD_IDLE_TIMEOUT_MS - 1), now)).toBe(false);
  });

  it('signs out after the limit', () => {
    expect(isIdleExpired(now - (DASHBOARD_IDLE_TIMEOUT_MS + 1), now)).toBe(true);
  });

  it('uses 15 minutes by default', () => {
    expect(DASHBOARD_IDLE_TIMEOUT_MS).toBe(15 * 60 * 1000);
  });
});
