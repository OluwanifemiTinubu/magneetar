# Magneetar — Manual Phone Test Checklist (Pre-Play Gate)

**Version:** 1.1 · **Prepared:** 2026-08-11
**Scope:** Full real-device test of the **v1.0.0 device-key build** against the **live production stack**
(`magneetar.me` download page, `api.magneetar.me`, `app.magneetar.me` dashboard).
**Gate:** this checklist must pass **before** the Play Store submission is uploaded.

> Companion to `docs/TEST_PLAN.md` (older, dev-server focused). This checklist is
> the production/live run, and it is the one that gates the Play upload.

---

## 0. Test Environment

| Requirement | Value |
|---|---|
| Android Device | Physical phone, **Android 8.0 (API 26) – Android 16 (API 36)** (targetSdk 36) |
| Sideload APK | Download from **https://magneetar.me/download** (ticket-gated flow) |
| Served build | **Play-clean flavor** (no SMS/phone-state permissions — the hard block is still possible because device-admin remains; see §1 note for the install path; offline SMS relay unavailable on it) |
| Served SHA-256 | `dbd1b0e62d680e70c99a3f5716bbcd878d0134f97d373f6ae49f7143fe71e9f5` |
| Server API | `https://api.magneetar.me` (health: `{"status":"online","version":"1.0.0","database":true}`) |
| Dashboard | `https://app.magneetar.me` |
| A tester | One physical phone + one browser (laptop/desktop or a second phone) |
| Test SIM | Any active SIM (a second SIM useful for the SIM-swap test) |

**Verify before starting** — run these checks in a browser / terminal:

```bash
# Landing + download page
curl -s -o /dev/null -w '%{http_code}\n' https://magneetar.me          # 200
curl -s -o /dev/null -w '%{http_code}\n' https://magneetar.me/download  # 200

# APK checksum (must match the table above)
curl -s https://api.magneetar.me/apk/checksum
#   expect sha256 dbd1b0e6…e9f5 (Play-clean build — no SMS/phone permissions)

# Server health
curl -s https://api.magneetar.me/health
```

---

## 1. Install & Authenticity

| # | Action | Expected Result | Pass/Fail |
|---|--------|-----------------|-----------|
| 1.1 | Open `magneetar.me/download` in a mobile browser | Download button, version **1.0.0**, and the SHA-256 checksum displayed | ☐ |
| 1.2 | Tap **Download APK** | A signed download URL is minted (`api.magneetar.me/apk/download?expires=…&sig=…`) and the APK downloads | ☐ |
| 1.3 | If Play Protect shows **"App blocked to protect your device"** (expected for any sideload of an anti-theft app) | The old "More details → Install anyway" flow no longer exists — see the note below; verify the checksum against the page's SHA-256 first | ☐ |
| 1.4 | Install the APK | App installs with the **Magneetar** icon | ☐ |
| 1.5 | Open the app | Onboarding / Welcome screen appears (no crash) | ☐ |

> **Expected warning, not a bug:** Play Protect hard-blocks unknown sideload apps that
> declare sensitive permissions (SMS, **device admin**, background location) — with only
> an OK button and **no "Install anyway" on current Android**. The served Play-clean
> build still declares device-admin, so it can be blocked too; **no permission profile
> that keeps Magneetar's anti-theft features can be sideloaded today.**
> **(The download page no longer documents this — removed 2026-08-11 because it read
> like a scam warning to new installers; the workaround lives here.)**
> The reliable install path is to
> **temporarily pause Play Protect scanning** (Settings → Security & privacy → App
> security → Google Play Protect → ⚙️ → off), install, then re-enable it. The Play
> Store listing is the only friction-free channel for end users.

---

## 2. Account & Permissions

| # | Action | Expected Result | Pass/Fail |
|---|--------|-----------------|-----------|
| 2.1 | Tap **GET STARTED** (or **SIGN IN** if you already have an account) | Create-account / Sign-in screen | ☐ |
| 2.2 | Server URL | `https://api.magneetar.me` (default) | ☐ |
| 2.3 | Register with a **real email** + password ≥ 8 chars (verify email if prompted) | Account created; navigate to Permissions screen | ☐ |
| 2.4 | **Prominent disclosure dialog** for background location appears | Dialog explains location is used in the background for theft protection and how to stop it — **screenshot this for the Play declaration** | ☐ |
| 2.5 | Grant **Location** ("Allow all the time" + precise) | Granted | ☐ |
| 2.6 | Grant **Camera**, **Microphone** | Granted | ☐ |
| 2.7 | **Device Admin** → Activate | Activated (enables lock/wipe + uninstall resistance) | ☐ |
| 2.8 | **Battery optimization** → Don't optimize | Excluded (required for background persistence) | ☐ |
| 2.9 | Tap **CONTINUE** | Home screen shows **Device Protected** + "Connected — your@email.com" | ☐ |

---

## 3. Live Tracking & Device Visibility

| # | Action | Expected Result | Pass/Fail |
|---|--------|-----------------|-----------|
| 3.1 | Log in to `app.magneetar.me` with the same account | Device appears in the device list within ~1 minute | ☐ |
| 3.2 | Rename the device from the dashboard | New name persists on the map + panel | ☐ |
| 3.3 | Walk 20–50 m with the phone | Map pin moves and settles (Kalman-filtered, no teleporting); accuracy + battery shown | ☐ |
| 3.4 | Trigger **LOCATION BURST** from the dashboard | 5 fresh fixes reported; map converges on the current position | ☐ |
| 3.5 | Check **Waari** panel | Waari score ~0 at rest (no anomalies) | ☐ |

---

## 4. Remote Commands

| # | Command | Expected Result | Pass/Fail |
|---|---------|-----------------|-----------|
| 4.1 | **PING** | Phone notification: "Ping received"; command acks `executed` on the dashboard | ☐ |
| 4.2 | **PHOTO** (rear) | Photo lands in the dashboard Media gallery (evidence case) | ☐ |
| 4.3 | **FRONT** (selfie) | Front-camera photo in the gallery | ☐ |
| 4.4 | **AUDIO** | ~30 s audio clip in the gallery | ☐ |
| 4.5 | **SIREN** | Max-volume dual-tone alarm on the phone (5 s) even in silent/DND mode | ☐ |
| 4.6 | **LOCK** | Phone locks instantly | ☐ |
| 4.7 | **WIPE** (factory reset) | Requires password confirmation in the dashboard; device admin active → phone wipes **— only run on a disposable test phone** | ☐ |

**Capture-armed behavior (Android 14+):** if a capture command acks `failed` with a
"Re-arm" note, the armed capture service was not running — tap **Re-arm** in the app's
notification, then retry. The dashboard honestly shows "Unarmed" when capture is off.

### Formal arming of remote capture

Arming means starting the capture watches as foreground services.

The Home screen has an **Arm remote capture** button. The button checks Camera and Microphone permissions first. Missing permissions open the permission screen.

With both permissions granted, the button starts the `MediaCaptureService` (camera and microphone) and the `ArmedAudioService` (microphone). Both services post a "Theft protection armed" notification.

After a reboot, an OEM kill, or a force-stop, a "Tap to re-arm" notification opens the app. The Dashboard screen also arms the same services from the visible screen. Failed-unlock detection arms capture by itself once the threshold is crossed.

Until the watches are armed, capture commands fail with a re-arm note. See ADR-0009 for the full decision.

---

## 5. Background Persistence (the anti-theft core)

| # | Action | Expected Result | Pass/Fail |
|---|--------|-----------------|-----------|
| 5.1 | Swipe the app away from Recents | App restarts via the watchdog within **5 minutes**; two notifications (Security + Protection) return | ☐ |
| 5.2 | Force-stop via Settings → Apps → Magneetar → Force stop | Recovers within 5 minutes | ☐ |
| 5.3 | **Reboot** the phone | App auto-starts within ~2 minutes (10 s delay on Chinese OEMs); dashboard shows online again | ☐ |
| 5.4 | Leave the phone idle (screen off, Doze) for 30+ min | Dashboard still shows the device online with recent heartbeat | ☐ |
| 5.5 | Charge state / network type | Dashboard reflects battery %, charging, WiFi/cellular | ☐ |

---

## 6. Theft Mode & Waari

> ⚠️ **Do this on a disposable phone or a phone you can recover** — SIM-swap arming is
> a live theft response.

| # | Action | Expected Result | Pass/Fail |
|---|--------|-----------------|-----------|
| 6.1 | **SIM-swap test:** power off, swap the SIM for a different one, power on | SIM-change alert fires (push/email/WhatsApp per your alert settings); **theft mode arms** | ☐ |
| 6.2 | Dashboard **Waari** panel | Waari score rises; theft detected state shown; evidence case auto-created | ☐ |
| 6.3 | While armed, issue **PHOTO / FRONT / AUDIO** | Capture runs even with screen locked (armed MediaCaptureService) | ☐ |
| 6.4 | Evidence panel | Photos/audio + location trail present with **SHA-256 chain-of-custody** hashes | ☐ |
| 6.5 | Guardian network panel | Device marked lost; nearby guardians (if any) can submit sightings | ☐ |
| 6.6 | **Failed-unlock "theftie":** with the device locked, enter the wrong PIN/pattern ≥ 5 times across screen-on/off cycles, then check the dashboard | `failed_unlock_attempts` alert fires + `capture_photo_front`/`capture_audio` queued (evidence lands in the gallery). On device-owner installs (provisioned via `scripts/enable-uninstall-protection.sh`) the DPC's exact count is used; otherwise the keyguard heuristic counts locked screen-on sessions (one per screen-on/off cycle). A correct unlock resets the counter | ☐ |
| 6.7 | End the response (mark recovered / disarm) | Theft mode clears; device returns to normal tracking | ☐ |

---

## 7. Offline Resilience & Alerts

| # | Action | Expected Result | Pass/Fail |
|---|--------|-----------------|-----------|
| 7.1 | Airplane mode ON for 5 min, then OFF | No crash; queued locations + acks flush when connectivity returns (offline outbox) | ☐ |
| 7.2 | With airplane mode ON, trigger a **SIREN** from the dashboard | Command sits pending; on reconnect the device picks it up and executes + acks | ☐ |
| 7.3 | ~~Sideload build only~~ — the served build is now the SMS-free Play flavor, so the offline SMS relay is **not** available on the installed APK (network/FCM commands + offline queue still work) | N/A for this build | ☐ |
| 7.4 | Alert settings: verify push/email/WhatsApp alert channels (non-emergency test) | Alert arrives | ☐ |
| 7.5 | Remove SIM **without** pre-authorization in settings | SIM-change alert (emergency alerts are always on) | ☐ |

---

## 8. Play-Flavor Differences (know before publishing)

The **Play build** (`magneetar-v1.0.0-play.aab`, versionCode 17) deliberately strips the SMS/phone
permissions. After you test the sideload build, confirm you understand:

- **No offline SMS relay** in the Play build (offline queue + FCM commands still work).
- **No SMS/phone-state permissions** → Play Protect and Play review see a clean
  permission profile (this is the point of the split).
- Everything else (tracking, commands, Waari, guardian, wipe, lock, capture) is
  identical — same codebase, same signing key, same `targetSdk 36`.

---

## 9. Test Results Summary

| Test Section | Description | Status | Notes |
|--------------|-------------|--------|-------|
| §1 | Install & authenticity | ☐ | |
| §2 | Account & permissions | ☐ | |
| §3 | Live tracking | ☐ | |
| §4 | Remote commands | ☐ | |
| §5 | Background persistence | ☐ | |
| §6 | Theft mode & Waari | ☐ | |
| §7 | Offline & alerts | ☐ | |
| §8 | Play-flavor understanding | ☐ | |
| §10 | Real-world test issue log | ☐ | |

**Overall verdict:** ☐ PASS / ☐ FAIL with notes

---

## 10. Real-World Test Issue Log (2026-12-30)

Issues found during the phone test, with the cause and the fix.

| Issue | Cause | Fix | Status |
|---|---|---|---|
| Dashboard top-right showed "offline" and polling stopped | A failed device list fetch set the dashboard connection flag to false | Removed the `setConnected(false)` call from the catch in `dashboard/src/hooks/useDevices.ts` | Fixed |
| App login failed on the phone, but the server received no login request | The app had a stale certificate pin for `api.magneetar.me`. The live Cloudflare certificate chain did not match it | Removed the pin block from `network_security_config.xml`. HTTPS is still enforced. The app no longer pins because Cloudflare rotates the certificate | Fixed |
| Phone showed online in the server, but the dashboard and app home showed no location, no battery, and "Awaiting location fix" | The tracking service started during sign-in, before location was granted. It saved that answer once and never started location updates after the grant. Battery and network values were only read by the location start code | Added `startLocationIfPermitted()` in `TrackingService.kt`. The service retries on start, on `onStartCommand`, and on each heartbeat. The heartbeat now also refreshes battery and network state | Fixed |
| Remote capture did not work | Capture watches were not armed as foreground services | Added the "Formal arming of remote capture" section above. Armed captures now upload a photo from the phone | Fixed |
| Phone showed as two devices on the account after reinstall | The new install registered a new device row and the old row stayed under the same account | Not changed. Use Device transfer or delete the old row from the dashboard. Check the cause later | Open |
| Remote audio capture kept running after the dashboard said "executed" and returned several photos and clips | `capture_audio` opened a 5-minute EVIDENCE window in `ArmedAudioService` and started a front-photo burst every 60 seconds. The command was acked before the capture ended. A stale `inEvidence` flag also opened one extra segment after the window closed | A capture command now records one 30-second clip, with no photo burst. The service acks the command after the clip uploads and frees the in-flight guard. Fixed the stale flag. The poll skips active audio captures | Fixed |
| Landing page, dashboard and media took a long time to load | Nginx served screenshots, icons and fonts from `location /` with `no-store`, so Cloudflare bypassed its cache and every visit fetched them from the origin. The media viewer also downloaded base64 inside JSON | Added a 30-day cache rule in `dashboard/nginx.conf` and `dashboard/public/_headers` for public images and fonts. Added a raw-bytes media endpoint `/api/dashboard/media/raw/{id}` with a private cache header, and the viewer now uses a blob URL. Images use async decode and lazy load where below the fold | Fixed in code |
| "My phone is lost or stolen" button had red text on a magenta background and the text did not fit | The layout was a Material button, so `android:background` was ignored and the magenta primary tint showed under red text. The fixed 48dp height clipped the two-line label | Changed the button to a MaterialButton with solid critical-red fill, white bold text and `wrap_content` height with padding, so the two-line label fits | Fixed in code |
| The "ME" avatar in the top right corner of the app home screen was not visible | The avatar disc is white (`circle_avatar`), but the text color was `md_theme_onPrimary`, which is also white (0xFFFFFF), so the letters had no contrast | Changed the "ME" text color to `text_primary` (dark) | Fixed in code |
| The media viewer stayed on "Loading..." and a photo took tens of seconds to open | Measured on 2026-12-30: the server sends 121 KB in 0.03 s locally, but the same file takes 1.7-2.3 s (about 50-70 KB/s) through the PC tunnel, and the tunnel dropped at 15:30 UTC. The viewer also kept "Loading..." visible because it checked `!itemData` even after the blob loaded | Added `/api/dashboard/media/link/{id}`: it returns a 10-minute R2 presigned URL when R2 holds the file, or a signed `/view/{id}` URL for old disk files. The viewer now loads the URL directly, caches the link, and shows a real loading, error and retry state. `media-src` CSP now allows HTTPS. To finish: set the four `MT_R2_*` variables and run `scripts/migrate-media-to-r2.py` | Fixed in code; R2 setup pending |

---

## 11. Sign-Off

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Tester | | | |
| Engineer | | | |
| Product | | | |

---

## Appendix: Useful ADB Commands

```bash
# Install the downloaded APK over USB
adb install -r /tmp/downloaded.apk

# Simulate the OS killing the app (watchdog recovery test)
adb shell am force-stop com.magneetar.app

# Grant/revoke permissions silently
adb shell pm grant com.magneetar.app android.permission.ACCESS_FINE_LOCATION
adb shell pm revoke com.magneetar.app android.permission.CAMERA

# Check services are running
adb shell dumpsys activity services | grep -E 'TrackingService|PersistenceService|MediaCaptureService'

# Watch app logs
adb logcat -s Magneetar TrackingService MagneetarWatchdog MagneetarFCM
```
