# ADR-0009: Policy-Compliant Foreground Tracking & Armed Capture

**Date:** 2026-12-29  
**Status:** Accepted  
**Deciders:** Oluwanifemi Tinubu  
**Technical Story:** Make remote capture policy-compliant on Android 14/15

## Context

Magneetar promises that a stolen phone keeps reporting its location and captures evidence.

Android 14/15 rules (targetSdk 34/35) block a camera/microphone foreground service from starting from the background. A remote capture that calls `startForegroundService()` while the screen is locked throws `ForegroundServiceStartNotAllowedException`.

A location foreground service does not exempt the app from this rule.

The working pattern (used by Prey/Cerberus) is an ARM WATCH:

1. The camera/microphone foreground service is started ONCE from a foreground context (the app being open) or from a notification-action tap.
2. While it is alive, remote triggers just command the already-running service.
3. If the armed service dies (OEM killer, reboot, force-stop), a "Tap to re-arm" notification is posted. Until then, capture stays unavailable and commands ack "failed".

## Decision

- Location tracking runs in `TrackingService`, a foreground service with type `location|dataSync`, using an adaptive cadence (3 s while moving, 30 s when stationary).
- Evidence capture runs in `MediaCaptureService`, a persistent armed foreground service with type `camera|microphone`.
- Arm the capture service from a foreground context. Remote triggers just command the already-running service while armed.
- Captures are policy-compliant. No stealth. No hidden capture. The "theft protection armed" notification is shown. Disarm leaves capture unavailable.
- Failed-unlock detection (`FailedUnlockMonitor`) arms capture automatically once the threshold is crossed. The server queues an automatic front-photo + audio evidence capture.

## Consequences

### Positive

- Remote capture works on Android 14/15.
- The app stays policy-compliant.
- The armed state is visible and honest.

### Negative

- A capture command while the device is locked fails until re-arm.
- The armed service must be restarted after an OEM kill or reboot.

## Related ADRs

- ADR-0000: Use Architecture Decision Records
- ADR-0006: Play Submission Gated on Real-World Validation
