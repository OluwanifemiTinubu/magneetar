# Magneetar v1.0.0

**The first public release. Free software, forever.**

Magneetar is anti-theft tracking for Android. When a phone is stolen, it keeps
reporting its location, captures evidence, and lets you lock or alarm it
remotely — no root, no jailbreak, on stock Android.

Magneetar is licensed **AGPL-3.0**. There are no paid plans, no device limits,
no subscription tiers and no commercial edition: every feature in this release
is in this repository, and every account is a full-featured account.

---

## What 1.0.0 means

1.0.0 is the point where the project stops being a private pre-release and
becomes something you can actually run, audit and build on:

- **Free and open source in fact, not just in the README.** The pricing model,
  the tier gates and the payment path are gone. Accounts are `free`, there is a
  single device limit, and no endpoint charges money or refuses a feature
  because of a plan.
- **One version number everywhere.** `VERSION` at the repo root is the single
  source of truth. The Android `versionName`, the server's `/health` and
  `/api/config`, the dashboard badge, the APK filename, the Docker tags and the
  Kubernetes manifests all report `1.0.0` from that one file.
- **A brand mark that survives Android.** The old traced bitmap logo is replaced
  by one geometric **M**, drawn once as a master SVG and rendered into every
  surface — launcher icon (inside the adaptive-icon safe zone, so no launcher
  mask clips it), adaptive icon layers, splash, dashboard favicon, social card.

> **Heads-up on version numbers.** This release renumbers the stack **down**
> from 1.5.x. The update check no longer compares versions numerically: any
> install whose version differs from the server's `APP_VERSION` is offered the
> new build, so existing 1.4.x/1.5.x installs update normally. The Android
> `versionCode` stays at 17 (it only ever increases; Play rejects a lower code).

## Highlights

- **Real SOS.** The panic button now actually calls for help — it starts
  `PanicService` and posts to `/api/device/duress`, instead of the previous
  no-op path.
- **Waari theft scoring** — SIM change, failed unlocks, location disabled,
  airplane mode, device admin disabled, velocity and geofence exits feed a
  weighted score; crossing the threshold escalates the device automatically.
- **Evidence cases** — front-camera photo bursts and VAD-gated ambient audio
  land in one case with a SHA-256 chain of custody.
- **Always-deliver alerts** — theft, SIM change and geofence exit alerts retry
  until delivered, to push, WhatsApp and SMS.
- **Geofencing** — safe zones with exit alerts and automatic actions, including
  edge cases around accuracy and dwell time.
- **Remote commands** — lock, siren, camera, audio and wipe, with the dashboard
  reporting the true outcome (a wipe that cannot run because Device Admin is
  off says so instead of claiming success).
- **Command mesh** — USSD and WhatsApp channels work when the device is
  offline, authenticated against a gateway secret and bound to the device's
  registered owner phone, and failing closed when unconfigured.
- **Security** — TOTP 2FA, AES-256-GCM location encryption at rest, role-based
  device sharing, step-up password verification for destructive actions, and a
  checksum-verified self-updater.

## Install

- **Sideload (works today):** download `magneetar-v1.0.0-release.apk` from the
  product site's `/apk/download`, or the SMS-capable
  `magneetar-v1.0.0-sideload-release.apk` if you want the relay channel.
  Verify the SHA-256 before installing.
- **Google Play:** `magneetar-v1.0.0-play.aab` (`versionCode` 17) is the build
  for internal testing.
- **Self-host the server:**

  ```bash
  git clone https://github.com/OluwanifemiTinubu/magneetar.git
  cd magneetar
  cp server/.env.example server/.env   # set your own secrets
  docker compose up -d
  curl localhost:8002/health           # {"version": "1.0.0", ...}
  ```

## Source

This release's source ships as a tarball with no git history, no secrets and no
build artifacts — `magneetar-1.0.0-source.tar.gz` — served at `/apk/source` and
attached here. The full history is of course in this repository.

## Checksums

```
APK (play-clean):  dbd1b0e62d680e70c99a3f5716bbcd878d0134f97d373f6ae49f7143fe71e9f5  (magneetar-v1.0.0-release.apk — what /apk/download serves)
Sideload APK:      18bd3fa06a54bf87ed0f8805f6fed034208c90d5d475b03453523c248f1962d0  (magneetar-v1.0.0-sideload-release.apk — SMS-capable)
Play AAB (vc17):   315c6b30cd3c4327cda355119412613b9e7c0e542ca57ddc059b36b1874818d0  (magneetar-v1.0.0-play.aab — internal-testing upload)
Source:            d58eb1c66e27fb35a0c189951fd634601ee2c7a11e6fbbc1eebbab2c21046819  (magneetar-1.0.0-source.tar.gz)
```

The APKs are signed with the same certificate as earlier builds, SHA-256
fingerprint `024cbb34…0a7f`, so they upgrade in place.

## Known limitations

- **Not yet run on physical hardware for this build.** The APK and AAB build,
  sign and verify, and the whole backend and dashboard suites pass, but the
  `docs/PHONE_TEST_CHECKLIST.md` pass on a real device is still outstanding.
- **Family/guardian circles and the IMEI vault** are designed but not live in
  this release.
- **Remote wipe** needs Device Admin enabled on the device; without it the app
  clears its own data and enters Lost Mode.

## Licence

GNU Affero General Public License v3.0 — see [LICENSE](../LICENSE). Run it for
yourself, your family, your school, or as a service for others. If you run a
modified version as a network service, publish your changes.
