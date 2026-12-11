# Magneetar — Project Status

**Date:** December 11, 2026
**Version:** 1.0.0
**Status:** First public release — open source (AGPL-3.0), free for everyone

---

## What happened

The project started as a feature-heavy anti-theft platform with 25 route modules, a Guardian Network, P2P device pairing, USSD payments, WhatsApp bots, digital inheritance, community watch maps, recovery bounties, referral programs, NPS surveys, trust scores, and "AI-powered smart geofences."

That was too much for one person.

On August 27, the project was stripped to its core: **tracking, theft detection, alerts, and remote commands.** 19 route modules deleted. 8 dashboard pages removed. 7 component directories cleaned out.

It has since been open-sourced and renumbered as the first public release, **1.0.0** — the same version across the server, dashboard, Android (and iOS) apps, deployment manifests and download artifacts. The repo `VERSION` file is the single source; the server reads it at import, Android at build time.

## Current state

| Component | Status | Tests |
|-----------|--------|-------|
| **Server (FastAPI)** | 16 route modules, 121 endpoints | 817 passing, 4 skipped |
| **Dashboard (Next.js)** | 10 pages | 241 passing (28 suites) |
| **Android app** | Signed release APK, 8.8 MB (versionCode 17 / 1.0.0) | — |
| **TypeScript** | Clean | 0 errors |
| **Server** | `/health` green, reports `1.0.0` | — |

Measured on December 11, 2026: `server` 27,304 Python lines (excluding tests), `dashboard/src` 21,554 lines.

## Access model

There are no paid tiers and no billing code. Every account resolves to the `free` tier with the full feature set; the operator account is `admin`. All accounts share a single device allowance (`MT_MAX_DEVICES`). Payments, referrals and monetisation surfaces were removed with the open-source move.

## Release artifacts

| Artifact | Path |
|----------|------|
| Download-page APK (play flavor) | `server/static/apk/magneetar-v1.0.0-release.apk` |
| Sideload APK (SMS relay included) | `server/static/apk/magneetar-v1.0.0-sideload-release.apk` |
| Play AAB | `server/static/apk/magneetar-v1.0.0-play.aab` |
| Source tarball + SHA-256 | `server/static/apk/magneetar-v1.0.0-source.tar.gz` |

Each has a matching `.sha256`. `/apk/download` serves the play-flavor APK with a short-lived signed ticket, `/apk/checksum` reports the hash and size of those exact bytes, and `/apk/source` serves the tarball. Version checks offer the update to any install reporting a version other than `1.0.0` (a numeric comparison would strand testers on the older 1.5.x/1.4.x builds, since 1.0.0 is numerically lower).

`versionCode` stays at 17 rather than being reset to 1: Play rejects a code lower than one already uploaded, so the renumber applies to `versionName` only.

## What remains

- Device registration + JWT auth
- Real-time GPS tracking (3s intervals)
- Sentinel theft detection + auto-evidence capture
- SOS / duress flow (`PanicService` → `/api/device/duress` with `kind=sos`)
- Remote commands (lock, siren, alarm, wipe, capture)
- Geofencing with auto-actions
- Device sharing with RBAC (owner/admin/viewer/device_only)
- Push/SMS/WhatsApp alerts
- Evidence PDF export
- Location CSV export
- 2FA (TOTP)
- Developer API keys (scoped `mtk_` keys)

## Brand

The traced bitmap logo was replaced by a single monoline geometric **M** on a brand-magenta squircle, generated from one master SVG into every launcher icon, mask, splash, web favicon and store asset. Geometry and the asset map live in `docs/BRAND.md`.

## What's next

1. Real-device validation of the 1.0.0 APK (install, permissions, tracking, SOS).
2. Play closed testing with the 1.0.0 AAB.
3. A signed 1.0.0 release build produced through the release keystore flow in CI.

## Numbers

- **16 route modules, 121 HTTP endpoints**
- **817 backend tests + 241 dashboard tests**, all green
- **10 dashboard pages**
- Zero TypeScript errors
