# Engineering Decisions & Trade-offs

This page consolidates the failures, experiments, and rejected designs that
were recorded across the research and audit docs. The audit docs now live
under `docs/archive/`. Use this table to see the whole set in one place.

| Area | What was tried | Result / experiment | Why it was chosen or rejected | Source |
|---|---|---|---|---|
| Location cadence | GPS update interval was fixed at 3 s for the fused + raw GPS + raw network streams | Measured ~21.6%/day drain on a 24/7 armed device, over the 15%/day budget | Adopted an adaptive cadence: moving = 3 s, stationary (60 s debounce) = 30 s, battery saver (≤15%) = 60 s. Projected ~13%/day. | `battery-drain-analysis.md` |
| Kalman anchoring | The filter was anchored on a cached first fix | Pin jumped ~55 km | Added an init guard plus a re-anchor escape hatch. | `location-accuracy-research.md` |
| Filter accuracy | The accuracy value was unbounded in the filter | Accuracy blew up to ±152,000 km | Added accuracy clamping (G1-4). | `location-accuracy-research.md` |
| Location mode | Only `isLocationEnabled()` existed, so battery-saving mode silently degraded | Degraded fixes were accepted all day | Added `LocationModeReader` (high_accuracy / battery_saving / gps_only / off) plus a once-per-24 h nudge. | `location-accuracy-research.md` |
| Stale fixes | A cached last-known value was delivered mid-stream | Stale/poison fixes fed the filter | Added an elapsedRealtimeNanos staleness gate (G1-13). | `location-accuracy-research.md` |
| GMS stream death | The dashboard froze at the last fix in the background | The GMS fused subscription silently died | Kept the stream alive plus stationary-silence refresh (G1-16). | `location-accuracy-research.md` |
| Location accuracy ceiling | The test device is a budget Samsung (~83 m MEDIUM) | 10–30 m outdoors and 100–500 m indoors is the honest ceiling; the filter cannot invent precision the receiver does not deliver | Treated as a hardware limit, not a code defect. | `location-accuracy-research.md` |
| Indoor fixes | Cell/WiFi fingerprint fixes are all a parked phone gets indoors | LOW confidence with a 999 m coast clamp; network fallback gated on fused silence | A filter of truth; even AirTag needs UWB within ~10 m to beat it. | `location-accuracy-research.md` |
| Wi-Fi RTT | Ranging to RTT-capable access points when GPS is dead | 1–2 m fixes possible on Android 10+ (API 29) with FTM + LCI/LCR, location + Wi-Fi scanning on, and the `NEARBY_WIFI_DEVICES` (API 33+) permission | Adopted as the indoor fix we can ship (`WifiRttLocator` + `RttTrilateration`); every failure is a silent no-op. | `location-accuracy-research.md` |
| Device Admin vs Device Owner | Device Owner mode can lock/wipe and block uninstall, but requires factory-reset provisioning | Device Owner is impractical for consumer apps | Chose Device Admin (lock + wipe policies), with deactivation detected by polling. | `archive/DEEP_FEATURE_ANALYSIS.md` |
| Device Admin activation | The activation flow used the deprecated API, and Samsung One UI returned before the activation was committed | Activation failed on Samsung; `isAdminActive()` returned false | Made Device Admin optional (enabled in Settings), used polling in `onResume()`, and made the skip flow educational. | `archive/PERMISSIONS_AND_ONBOARDING_ANALYSIS.md` |
| Permission timing | All permissions were requested at once on a permissions screen | Users saw 8 permission items and got stuck | Request in phases: location at the map, camera/microphone when the user taps Capture, notifications at the first alert, Device Admin optional in Settings. | `archive/PERMISSIONS_AND_ONBOARDING_ANALYSIS.md` |
| Background camera | Camera snap from the background | Android blocks background camera access on most devices | Accepted the limitation; capture runs in the foreground via the UI hook, and background commands open the app. | `archive/DEEP_FEATURE_ANALYSIS.md` |
| Screenshot / icon-hiding stealth | Capture screenshots and hide the app icon to look like spyware | mSpy-class surveillance optics, Play review risk, stalking liability | Explicitly rejected by the brand guardrails. | `archive/COMPETITOR_AUDIT.md` |
| Failed-unlock capture | Auto front-camera capture on N failed unlocks | Implemented (`FailedUnlockMonitor`, Sentinel scoring, always-deliver alert with 10-min dedup) | Real theft signal; closed the gap where the signal existed but was never used. | `archive/COMPETITOR_AUDIT.md` |
| Recovery Dossier | One-click police/insurer PDF | Implemented as an export with command timeline and every photo | Server-side feature; ownership gated. | `archive/COMPETITOR_AUDIT.md` |
| Location history export | 30-day persistence plus CSV export | Implemented (ownership-gated CSV export, up to 10k rows) | Useful for insurers; closed. | `archive/COMPETITOR_AUDIT.md` |
| A/B testing | An A/B test framework and `lib/abTest.ts` | Unused; removed | No real user needed it; dead code. | `archive/PROJECT_AUDIT.md` |
| Dead code | A set of features existed with no real user need | ~3,430 lines of dead code removed | Cut to reduce cognitive load and maintenance burden. | `archive/MVP_SCOPE_REDUCTION.md` |
| Capacity | More than 1,000 dashboard connections | New connections were rejected | Need more workers or Postgres. | `archive/capacity-report.md` |
| Test suite | The suite had 6 failing tests and 11 errors | Fixed (auth + API test stabilization) | The suite must measure the system that exists. | `archive/PRODUCTION_READINESS_AUDIT.md` |
| Failed unlock monitoring | The code existed but was untested | Marked untested in the feature audit | Later closed through the FailedUnlockMonitor work above. | `archive/FEATURE_AUDIT.md` |
| Competitor Cerberus | Cerberus competed and was listed for Play | Removed from Play Store due to policy violations; now distributed as an APK from their website | Policy compliance first; the APK path stays open. | `archive/DEEP_FEATURE_ANALYSIS.md` |
| Uninstall protection | Magneetar wanted a custom uninstall password | Android provides no public API for one | Layers 1–2 (Device Admin + `setUninstallBlocked`) are the maximum a non-root app can get; every protection call is fail-open, never fail-closed. | `archive/security.md` |
