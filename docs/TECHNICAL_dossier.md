# Technical Dossier — Magneetar Research Summary

This page condenses the research and audit notes into one view. It covers the
problems, the research, the limits, and what was implemented. Use the
canonical notes for details. The audit docs live under `archive/`.

## 1. The core problem

The product promise is simple: a stolen Android phone keeps reporting its
location and captures evidence, and the owner can see it and lock or wipe
the phone.

The docs showed four classes of problem:

1. **Location errors remained.** The pipeline was `TrackingService.kt` →
   `LocationFilter.kt` → server validators, and several real bugs (pin jumps,
   accuracy blow-ups, stale fixes, background freezes) were found and fixed
   across the G1 program.
2. **Battery drain was over budget.** The GPS update interval was constant at
   3 s, so a 24/7 armed device drained ~21.6%/day, over the 15%/day budget.
3. **Capabilities existed without wiring.** Several modules and features
   had no real user need and were cut (~3,430 lines of dead code removed).
4. **The docs were a sprawl.** 70+ overlapping docs (api.md / api-reference.md /
   API_DOCUMENTATION.md, deployment.md / DEPLOYMENT.md / DEPLOYMENT_GUIDE.md /
   DEPLOYMENT_INSTRUCTIONS.md, privacy-policy.md / PRIVACY_POLICY.md, plus
   multiple audits and readiness reports) made it hard to tell which
   verdict was current.

## 2. Research made

### Location accuracy

- The test device is a budget Samsung (~83 m MEDIUM accuracy). A Kalman
  filter can only be as good as the fixes it is fed. The honest ceiling is
  10–30 m outdoors and 100–500 m indoors.
- GPS-denied environments (indoor, urban canyon) only give cell/WiFi
  fingerprint fixes. A parked phone sits at "last known ± ~1 km".
- Wi-Fi RTT (802.11mc) gives real indoor fixes of 1–2 m on Android 10+ with
  FTM + LCI/LCR, location + Wi-Fi scanning on, and `NEARBY_WIFI_DEVICES`
  (API 33+). It is the indoor fix we can ship. Every failure is a silent
  no-op.
- The GMS fused subscription dies in the background. Keeping the stream
  alive plus stationary-silence refresh fixed the dashboard freeze.

### Battery

- Root cause: constant 3 s GPS interval. At 30 s intervals the GPS wakeups
  drop 10×.
- Fix: adaptive cadence (moving = 3 s, stationary after 60 s debounce = 30 s,
  battery saver ≤15% = 60 s). Projected ~13%/day, under the 15%/day budget.

### Permissions and onboarding

- Request permissions in phases: location at the map, camera/microphone when
  the user taps Capture, notifications at the first alert, Device Admin
  optional in Settings.
- Device Admin is the right choice for consumer anti-theft apps. Device
  Owner requires factory-reset provisioning and is impractical.
- Device Admin activation fails on Samsung One UI. Fix: make it optional,
  use polling in `onResume()`, and show clear status.

### Competitors

- Top-tier apps (Life360, Google Find Hub, Cerberus, Prey) have in-app maps,
  circles, commands, geofences, and stronger anti-tamper.
- Cerberus was removed from Play Store due to policy violations; it is
  distributed as an APK from their website.
- Features that closed: failed-unlock auto front-camera capture, Recovery
  Dossier PDF export, location history CSV export.
- Features explicitly rejected: screenshot capture / icon-hiding stealth
  (mSpy-class, Play review risk, stalking liability).

### Security

- Android has no API for a custom uninstall password.
- Layers: Active Device Admin (Android refuses uninstall until deactivated)
  and Device Owner `setUninstallBlocked(true)`. Protection calls are
  fail-open, never fail-closed.

## 3. Limitations (honest)

- No sub-meter accuracy on budget hardware.
- Background camera capture is blocked by Android on most devices.
- iOS v1 has hard OS limits (no background mic/camera).
- The 48 h battery field measurement on a real device was still open at the
  time of writing.

## 4. What was implemented

- Adaptive location cadence (`TrackingService.resolveLocationInterval`,
  `AdaptiveCadenceTest`, 15 JVM tests).
- Location mode detection (`LocationModeReader`, `LocationModePolicy`) plus a
  once-per-24 h nudge.
- Wi-Fi RTT locator + trilateration (`WifiRttLocator`, `RttTrilateration`).
- Kalman init guard, accuracy clamping, staleness gate, GMS stream
  keep-alive.
- Failed-unlock monitoring (`FailedUnlockMonitor`) with Sentinel scoring.
- Recovery Dossier PDF export and location history CSV export.
- Uninstall protection layers (see `SECURITY.md`).
- The doc set was pruned to five canonical buckets. See `INDEX.md`.
