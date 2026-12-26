/**
 * Dashboard session policy — pure, so it can be unit tested.
 *
 * The dashboard keeps its token in sessionStorage, which clears when the tab
 * closes. That does not help when the tab stays open and the owner walks away:
 * the next person at the keyboard would see devices, locations and evidence.
 * So the dashboard signs itself out after 15 minutes with no input, matching
 * the app's idle lock (android .../SessionManager.IDLE_TIMEOUT_MS).
 */

/** Idle time before the dashboard signs out: 15 minutes. */
export const DASHBOARD_IDLE_TIMEOUT_MS = 15 * 60 * 1000;

/**
 * True when no input arrived within the timeout.
 * A zero timestamp means "not measured yet" and never expires.
 */
export function isIdleExpired(
  lastActivityAt: number,
  now: number,
  timeoutMs: number = DASHBOARD_IDLE_TIMEOUT_MS,
): boolean {
  if (!lastActivityAt) return false;
  return now - lastActivityAt > timeoutMs;
}
