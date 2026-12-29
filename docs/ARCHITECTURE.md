# Magneetar — Architecture

**Authority:** this document defines the system's intended shape. It supersedes every prior
architecture, hosting and deployment document in this repo (listed in §7).

**Decided:** 2026-09-20 · **Owner:** Oluwanifemi · **Status:** accepted, execution in stages (§6)

> **Superseded in part (2026-12-10):** Magneetar is AGPL-3.0 with no paid plans.
> Every passage below that treats payments or the Guardian tier as future work is
> now history, not a plan: `routes/payments.py` and the payments tables are
> deleted, `plans.py` resolves every account to `free`, and the devices allowance
> is a single `MT_MAX_DEVICES` limit. The architectural shape in §1–§5 still
> stands.

---

## 1. The core promise — the only test anything must pass

> **A stolen Android phone keeps reporting its location and captures evidence, and the owner
> can see it and lock or wipe the phone.**

Every component in this system is justified by that sentence or it is deleted. "We might need
it later" is not a justification; it is how the repo accumulated 175 route decorators, five
notification channels, five deploy targets and 1.4k lines of code nothing imports.

Diagnostic that produced this rewrite: the surface did not grow *because the product needed
it* — it grew because each capability was added as a **file** and never as a **decision**.
`e2e_encryption.py` (201 lines) exists and nothing imports it, so the product appears
encrypted and is not. That gap between appearance and reality is the defect being fixed here.

---

## 2. Target shape

```
        Android app (Kotlin)                        Owner's browser (Next.js static)
   tracking · evidence · lock/wipe                        map · evidence · commands
              │                                                    │
              │  device key                          session cookie (httpOnly)
              └────────────────┬───────────────────────────────────┘
                               ▼
                    ┌─────────────────────┐
                    │   API — FastAPI     │   1 service, 1 deploy path
                    │   (Railway)         │
                    └──────┬───────┬──────┘
                           │       │
        ┌──────────────────┘       └───────────────────┐
        ▼                                              ▼
  Postgres (1)                          Object storage (Cloudflare R2)
  identity · devices · telemetry        evidence bytes, owner-only
  media keys · commands                 via presigned URLs
        ▲
        │  FCM push — the ONLY command and alert channel
        └────────────────── Android app
```

**Law of the system:** telemetry and evidence must survive a redeploy. Today they do not
(§3.1).

---

## 3. The faults this shape fixes

| # | Fault | Evidence |
|---|---|---|
| 3.1 | **Evidence has no durable storage in production.** `MT_MEDIA_DIR=/app/media`, written by `media_store.save_media()`, and **no volume is attached to the API service** — `railway volume list` shows volumes only for Redis and the two Postgres services. Every redeploy destroys every piece of user evidence. | `docker-compose.yml:66` mounts `magneetar-media:/app/media`; Railway has no equivalent |
| 3.2 | **No schema authority.** Four mechanisms create tables: raw `CREATE TABLE` in `database.py` (41) and `database_postgres.py` (34), `migrations.py` (482 lines, never imported), and an `alembic/` tree that is never invoked and whose `versions/` holds a `.sql` file rather than a revision. Schema changes in production are ad-hoc and unrepeatable. | `grep include_router` / alembic inspection |
| 3.3 | **Three auth identities** for two kinds of principal: owner JWT in `localStorage`, owner API keys (`mtk_`), device keys. | `lib/api.ts`, `server/user_auth.py`, `domains/identity/` |
| 3.4 | **Five channels for zero users** — WhatsApp, USSD, SMS, email, push — each with its own secret and test, none proven. Email is not merely unconfigured; `email_service.py` (408 lines) is imported by nothing. | Railway variables; dead-module scan |
| 3.5 | **Five deploy targets** — local compose, Kubernetes, Oracle-free, Railway, rolling — and six deploy scripts, with CI `deploy.yml` silently skipping because `PRODUCTION_HOST` is unset. | `.github/workflows/deploy.yml` |
| 3.6 | **Capability without wiring:** 7 modules, ~1.9k lines, imported by nothing. | dead-module scan (§4.3) |

---

## 4. Decisions

### A1 — One platform, one deploy path
**Railway** hosts the API, Postgres and (later) the object store. The static dashboard is
served by Cloudflare Pages. Two targets is the floor for two genuinely different artifacts;
five is not a strategy.
**Deletes:** `kubernetes/`, `scripts/deploy-kubernetes.sh`, `scripts/deploy-oracle-free.sh`,
`scripts/deploy-rolling.sh`, `scripts/deploy-mvp.sh`, `scripts/deploy-railway.sh`;
`docker-compose.yml` survives as a local-development file only, never as a production path.
CI becomes the single deploy trigger, replacing the dead `deploy.yml`.

### A2 — Evidence bytes live in object storage, never on container disk
**Cloudflare R2** (S3-compatible, zero egress, already the intended provider in the orphaned
`cdn_storage.py`). Postgres holds media *keys and metadata*; R2 holds the bytes; the owner
receives **presigned URLs**, so evidence is reachable by the owner and nobody else.
**Deletes:** filesystem-backed `media_store` writes, the `MT_MEDIA_DIR` container path.
**Requires:** `CLOUDFLARE_ACCOUNT_ID`, `CLOUDFLARE_R2_ACCESS_KEY_ID`,
`CLOUDFLARE_R2_SECRET_ACCESS_KEY`, `R2_BUCKET_NAME`.

### A3 — One schema authority: Alembic with real revisions
Migrations are the single way the schema changes, and they run as a deploy step, not on
import.
**Deletes:** `CREATE TABLE` blocks in `database.py`/`database_postgres.py`, `migrations.py`,
`migrations/add_family_circles.py`, and the decorative `alembic/versions/001_base_schema.sql`.

### A4 — Two identities, not three
- **Owner:** a session established by the API and carried in an **httpOnly, Secure, SameSite
  cookie**. No token in `localStorage` — a security product may not lose a session to one XSS.
- **Device:** the device key (`domains/identity`), unchanged.
**Deletes:** owner API keys (`mtk_`, including the login page's API KEY tab), the 2FA surface,
and client-side token persistence.

### A5 — One channel: FCM push
Remote commands and alerts travel over the app's own push connection, with an HTTP poll as
the only fallback.
**Deletes:** `routes/whatsapp.py`, `routes/ussd.py`, `routes/sms.py`, `email_service.py`, the
WhatsApp/USSD/SMS secrets, and the marketing claims that depend on them.

### A6 — The dashboard stays a static export — deliberately
It is an authenticated app with no SEO need, and static export is genuinely the right answer.
The thing that changes is **auth**, which moves to A4. Marketing and app stay in one build
until splitting them earns its keep.
**Deletes:** nothing yet; recorded so the choice is a choice.

### A7 — One database engine: Postgres
**Deletes:** SQLite code paths in `database.py`, `database_adapter.py`, and the
`test_postgres_adapter_parity.py` parity suite that exists only to police a migration that
already finished.

### A8 — Delete unwired capability
**Deletes:** `cdn_storage.py`, `database_adapter.py`, `db_pool.py`, `device_attestation.py`,
`e2e_encryption.py`, `email_service.py`, `hardware_tags.py`, `migrations.py`.

### A9 — Documentation becomes small enough to be true
**Deletes:** ~96 of 104 documents (see §7). Target: eight documents, each one current.

### A10 — Optional surface leaves the codebase, not just the UI
Deleting a router is how a feature becomes absent. "Disabled" is how it becomes a lie.

---

## 5. The strip — measured

### 5.1 Routers: 14 mounted → 7 kept

Mounted in `infrastructure/router_registry.py`.

| Router | Keep | Delete |
|---|---|---|
| `user_auth` (6) | ✅ login/session | |
| `user_security` (8) | ✅ password, verification | |
| `devices` (12) | ✅ device register + telemetry | |
| `dashboard` (19) | ✅ owner auth + profile | |
| `dashboard_devices` (13) | ✅ device list + detail | |
| `dashboard_commands` (4) | ✅ lock / wipe / locate | |
| `apk` | ✅ sideload distribution | |
| `circles` (10) | | ❌ family sharing — post-launch |
| `consent` (9) | | ❌ no consumer surface uses it |
| `admin` (9) | | ❌ no admin UI exists |
| `mesh` (6) | | ❌ guardian network — no opt-in flow |
| `payments` (5) | | ❌ dormant until one real transaction is possible |
| `metrics` (4) | | ❌ observability belongs in the platform |
| `whatsapp` (2) | | ❌ replaced by FCM (A5) |
| `ussd` (1) | | ❌ replaced by FCM (A5) |
| `sms` (1) | | ❌ replaced by FCM (A5) |

**Keep 62 route decorators, delete 47.** Deleted routers are removed with their tests, so the
suite measures the system that exists.

### 5.2 Deferred by decision — grow back only with an ADR

Payments and the Guardian tier · family circles · guardian mesh · WhatsApp/USSD/SMS · iOS app
· Kubernetes. Each returns when a written decision justifies it, not before.

---

## 6. Execution stages

The system stays runnable at the end of every stage, and each stage is its own commit range.

| Stage | Work | Exit criterion |
|---|---|---|
| **S0** | Evidence durability (A2) — R2 store, presigned URLs, upload on the device path | Evidence uploaded, survives an API redeploy, downloadable only by its owner |
| **S1** | One deploy path (A1) — CI deploys both halves; delete five deploy targets | A push to `main` ships site and API with no manual step |
| **S2** | One schema authority (A3) — Alembic with a real baseline revision | A fresh database is built entirely by migrations |
| **S3** | Two identities (A4) — cookie sessions; delete API keys + 2FA | Login sets an httpOnly cookie; no token in `localStorage` |
| **S4** | Delete the optional surface (A10, §5.1) + unwired modules (A8) | 7 routers mounted; dead-module scan reports zero |
| **S5** | Documentation prune (A9) | ≤ 8 documents, every claim current or marked UNVERIFIED |
| **S6** | One channel (A5) | Commands arrive by push on a real device; no WhatsApp/USSD/SMS code path exists |

**Order is deliberate.** S0 protects user data and must come first. S1 makes every later stage
verifiable. S3 and S4 shrink what S2 then has to migrate. S5 last, so the docs describe the
system that is actually left.

---

## 7. Documents this replaces

Superseded — keep for history, do not cite, do not update. They now live
under `archive/`:

`docs/architecture.md` · `docs/ARCHITECTURE_REDESIGN.md` ·
`docs/two-flavor-architecture.md` (folded into this doc) ·
`docs/SECURE_AUTH_ARCHITECTURE.md` (folded into this doc) ·
`docs/MOBILE_APP_ARCHITECTURE.md` (folded into this doc) ·
`docs/postgres-migration.md` · `docs/SQLITE_SCALING_PLAN.md` ·
`docs/HOSTING_COMPARISON.md` · `docs/DEPLOYMENT.md` · `docs/DEPLOYMENT_GUIDE.md` ·
`docs/DEPLOYMENT_INSTRUCTIONS.md` · `docs/deployment.md` · `docs/NEON_POSTGRES_SETUP.md` ·
`docs/backend-architecture.md` (empty)

The current document set is listed in `docs/INDEX.md` (five canonical
buckets).

---

## 8. Open decisions

| ID | Decision | Blocks |
|---|---|---|
| OA-1 | R2 credentials provisioned, and bucket naming/retention policy | S0 |
| OA-2 | Whether the sideload APK router stays or distribution moves fully off-platform | S4 |
| OA-3 | Payments: delete now and rebuild when the Guardian tier is real, or keep dormant | S4 |

## 9. Change log

| Date | Change |
|---|---|
| 2026-09-20 | Created. Shape chosen deliberately from the core promise in §1, with the surface measured (§5) rather than assumed. |
| 2026-12-29 | Doc set pruned to five canonical buckets; superseded docs moved to `docs/archive/`. See `docs/INDEX.md`. |

---

## Folded architecture analyses

## Mobile App — Architecture Analysis

## Research Sources

- Life360 (4.6★, 23M+ downloads) — Family location sharing
- Google Find Hub (4.2★, 1.6B+ downloads) — Device location/lock/wipe
- Cerberus (4.3★) — Anti-theft with in-app controls
- Prey (3.3★, 62K reviews) — Device tracking and security

---

## What Top-Tier Apps Have (In-App)

### Life360 — Full In-App Dashboard
| Screen | Features |
|--------|----------|
| **Map View** | Real-time location of all circle members, device markers, battery status |
| **Circle Feed** | Activity timeline — arrivals, departures, speed alerts |
| **Member Details** | Individual device status, battery, last seen, location history |
| **Places** | Geofenced safe zones (home, school, work) with enter/exit alerts |
| **Commands** | Ring device, send location request |
| **Settings** | Notification preferences, location sharing toggles, account management |
| **Profile** | Account info, subscription, device management |

### Google Find Hub — Minimal but Complete
| Screen | Features |
|--------|----------|
| **Device List** | All registered devices with status (online/offline/battery) |
| **Map View** | Device location with accuracy circle |
| **Device Details** | Battery %, last seen, network, storage |
| **Actions** | Play Sound, Secure Device, Erase Device |
| **Settings** | Account, notifications |

### Cerberus — Feature-Rich In-App
| Screen | Features |
|--------|----------|
| **Device List** | All devices with status indicators |
| **Map View** | Real-time tracking with history |
| **Commands** | Lock, Wipe, Siren, Camera, Audio, Location |
| **Geofences** | Create/edit safe zones |
| **Alerts** | Theft detection, SIM change, low battery |
| **Settings** | Command preferences, notification channels |

---

## What Magneetar Currently Has (In-App)

| Screen | Features | Status |
|--------|----------|--------|
| **Onboarding** | Permissions setup | ✅ Working |
| **Home** | Nothing — just minimizes | ❌ Empty |
| **Map** | None in app | ❌ Missing |
| **Devices** | None in app | ❌ Missing |
| **Commands** | None in app | ❌ Missing |
| **Settings** | None in app | ❌ Missing |
| **Profile** | None in app | ❌ Missing |

**The app is 95% background service, 5% permissions screen.**

---

## What Magneetar Should Have (In-App)

### Architecture: Shared Core + Platform UI

```
┌─────────────────────────────────────────────────────────────┐
│                    SHARED CORE (KMM)                         │
│  ┌─────────────┐ ┌──────────────┐ ┌──────────────────────┐  │
│  │ API Client   │ │ Auth Manager │ │ Data Models          │  │
│  │ (Retrofit)   │ │ (JWT/Refresh)│ │ (Kotlinx Serial)     │  │
│  └─────────────┘ └──────────────┘ └──────────────────────┘  │
│  ┌─────────────┐ ┌──────────────┐ ┌──────────────────────┐  │
│  │ Location     │ │ Command      │ │ Notification         │  │
│  │ Repository   │ │ Executor     │ │ Manager              │  │
│  └─────────────┘ └──────────────┘ └──────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
         │                    │                    │
    ┌────▼────┐         ┌────▼────┐         ┌────▼────┐
    │ Android │         │   iOS   │         │   Web   │
    │   UI    │         │   UI    │         │   UI    │
    └─────────┘         └─────────┘         └─────────┘
```

### Required Screens (Android)

#### 1. Auth Screen (Login/Signup)
- Email/password input
- No server URL field (hardcoded)
- Biometric login option
- "Forgot password" link
- Clean, professional design

#### 2. Home Dashboard (Main Screen)
- **Map view** — all devices on map with markers
- **Device cards** — bottom sheet showing:
  - Device name/model
  - Battery percentage
  - Online/offline status
  - Last seen timestamp
  - Quick actions (ring, lock, locate)
- **Circle members** — if in a circle, show all members
- **Alerts feed** — recent alerts (theft, SIM change, offline)

#### 3. Device Details Screen
- **Full-screen map** centered on device
- **Device info** — model, OS, app version, battery, network
- **Location history** — trail on map
- **Commands** — lock, siren, wipe, capture
- **Evidence** — photos, audio recordings
- **Settings** — alert preferences, notification channels

#### 4. Commands Screen
- **Quick actions** — one-tap buttons:
  - 🔊 Play Sound (siren)
  - 🔒 Lock Device
  - 📍 Locate (force location update)
  - 📸 Capture Photo
  - 🎤 Record Audio
  - ⚠️ Mark as Stolen
  - 🗑️ Erase Data (with confirmation)
- **Command history** — log of all commands sent
- **Delivery status** — sent, delivered, executed, failed

#### 5. Circles Screen
- **My Circles** — list of circles I'm in
- **Circle Details** — members, shared devices, invite code
- **Create Circle** — name, invite members
- **Join Circle** — enter invite code
- **Member Management** — remove members, change roles

#### 6. Alerts Screen
- **Alert Feed** — chronological list of all alerts:
  - Theft detected
  - SIM changed
  - Device offline
  - Geofence exit
  - Low battery
  - Command executed
- **Alert Settings** — configure which alerts to receive
- **Notification Channels** — SMS, push, email preferences

#### 7. Settings Screen
- **Account** — email, password, 2FA
- **Subscription** — plan details, upgrade
- **Devices** — manage registered devices
- **Notifications** — alert preferences per channel
- **Privacy** — data sharing, location history retention
- **About** — version, support, legal

#### 8. Profile Screen
- **User Info** — name, email, avatar
- **Device Count** — devices registered
- **Circle Count** — circles joined
- **Storage** — evidence storage used
- **Logout**

---

## Technical Implementation

### Android Architecture (MVVM + Compose)

```
app/
├── ui/
│   ├── auth/
│   │   ├── LoginScreen.kt
│   │   ├── SignupScreen.kt
│   │   └── AuthViewModel.kt
│   ├── home/
│   │   ├── HomeScreen.kt (map + device cards)
│   │   └── HomeViewModel.kt
│   ├── device/
│   │   ├── DeviceDetailScreen.kt
│   │   ├── DeviceCommandsScreen.kt
│   │   └── DeviceViewModel.kt
│   ├── circles/
│   │   ├── CirclesScreen.kt
│   │   ├── CircleDetailScreen.kt
│   │   └── CirclesViewModel.kt
│   ├── alerts/
│   │   ├── AlertsScreen.kt
│   │   └── AlertsViewModel.kt
│   ├── settings/
│   │   ├── SettingsScreen.kt
│   │   └── SettingsViewModel.kt
│   └── components/
│       ├── DeviceCard.kt
│       ├── AlertItem.kt
│       ├── CommandButton.kt
│       └── MapView.kt
├── data/
│   ├── api/
│   │   ├── MagneetarApi.kt (Retrofit)
│   │   ├── AuthInterceptor.kt
│   │   └── ApiResponse.kt
│   ├── repository/
│   │   ├── AuthRepository.kt
│   │   ├── DeviceRepository.kt
│   │   ├── CommandRepository.kt
│   │   └── CircleRepository.kt
│   └── model/
│       ├── User.kt
│       ├── Device.kt
│       ├── Command.kt
│       ├── Circle.kt
│       └── Alert.kt
├── service/
│   ├── TrackingService.kt (background)
│   ├── PersistenceService.kt (redundancy)
│   └── HealthCheckWorker.kt (WorkManager)
└── util/
    ├── TokenManager.kt
    ├── LocationHelper.kt
    └── NotificationHelper.kt
```

### Key Dependencies

```kotlin
// UI
implementation("androidx.compose.material3:material3:1.2.0")
implementation("androidx.navigation:navigation-compose:2.7.0")
implementation("com.google.android.gms:play-services-maps:18.2.0")
implementation("com.google.maps.android:maps-compose:4.3.0")

// Networking
implementation("com.squareup.retrofit2:retrofit:2.9.0")
implementation("com.squareup.okhttp3:okhttp:4.12.0")
implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")

// Dependency Injection
implementation("io.insert-koin:koin-android:3.5.0")

// Background
implementation("androidx.work:work-runtime-ktx:2.9.0")
implementation("com.google.android.gms:play-services-location:21.3.0")

// Storage
implementation("androidx.datastore:datastore-preferences:1.0.0")
```

---

## Security: Mobile vs Web

### Web Dashboard
- Full access to all features
- Session-based auth (JWT in httpOnly cookies)
- No biometric required
- Trusted environment (user's own computer)

### Mobile App
- Biometric authentication required for sensitive actions
- Device-specific encryption for local storage
- Token rotation on app backgrounding
- Screenshot prevention on sensitive screens
- No sensitive data in notifications

### What Makes Magneetar Better Than Life360
| Feature | Life360 | Magneetar |
|---------|---------|-----------|
| Password to access dashboard | ❌ No | ✅ Yes (biometric + PIN) |
| Remote lock/wipe | ❌ No | ✅ Yes |
| Evidence capture | ❌ No | ✅ Yes (photo + audio) |
| Theft detection | ❌ No | ✅ Yes (Sentinel AI) |
| Offline commands | ❌ No | ✅ Yes (SMS relay) |
| Device Admin protection | ❌ No | ✅ Yes |
| Family circles | ✅ Yes | ✅ Yes |
| Real-time tracking | ✅ Yes | ✅ Yes |

---

## Implementation Priority

### Phase 1: Core Screens (Week 1)
1. Auth screen (login/signup)
2. Home screen with map
3. Device list with status cards
4. Basic commands (ring, lock, locate)

### Phase 2: Full Dashboard (Week 2)
5. Device details with history
6. Commands screen with all actions
7. Alerts feed
8. Settings screen

### Phase 3: Social Features (Week 3)
9. Circles screen
10. Circle details and management
11. Member location sharing
12. Invite/join flow

### Phase 4: Polish (Week 4)
13. Biometric authentication
14. Offline support
15. Push notifications
16. Performance optimization

---

## Conclusion

The current Magneetar Android app is a background service masquerading as a product. Top-tier apps like Life360 and Google Find Hub provide full in-app dashboards where users can:

1. **See all devices on a map** — not just in the web dashboard
2. **Send commands** — one-tap lock, siren, locate
3. **Manage circles** — create, join, invite
4. **View alerts** — theft detection, SIM change, offline
5. **Access settings** — notifications, privacy, account

The mobile app should be the PRIMARY interface, with the web dashboard as a SECONDARY option for detailed management. This is how Life360, Find My Device, and Cerberus all work.

**The app needs to go from "background service with permissions" to "full-featured mobile dashboard."**

## Secure Authentication Architecture

## Executive Summary

Based on deep research of banking apps (Opay, Piggyvest, Kuda), OWASP MASVS V4, and Android security best practices, here is the authentication architecture Magneetar implements.

---

## How Banking Apps Work (Research Findings)

### Session Lifecycle (Opay/Piggyvest/Kuda Pattern)
1. **Initial Authentication**: Email + password → server validates → returns JWT access token (24h) + refresh token (90d)
2. **Token Storage**: Access token + refresh token stored in AndroidKeyStore-backed AES-256-GCM vault (hardware-backed on modern phones)
3. **Token Refresh**: Before access token expires, app silently uses refresh token to get new access token
4. **Session Timeout**: After 15 minutes of inactivity → require biometric re-authentication (presence check)
5. **Hard Timeout**: After 24 hours → require full re-login (email + password)
6. **Background Timeout**: After 5 minutes in background → require biometric on return

### Opay "Double Diamond" Approach
- **Tier 1 (Quick Check)**: 0-2 min background → no re-auth needed
- **Tier 2 (Active Use)**: 2-5 min background → biometric prompt
- **Tier 3 (Idle)**: 5-15 min background → force re-login
- **Tier 4 (Extended)**: 15+ min → clear session, full re-login

### Security Layers
1. **Transport**: All API calls over HTTPS (Cloudflare Tunnel)
2. **Storage**: Tokens encrypted in AndroidKeyStore (hardware-backed)
3. **Validation**: Token validated against server on every app launch
4. **Biometric**: Used as PRESENCE ASSERTION (confirms device owner is present), NOT as authentication itself
5. **Session Timeout**: 15-minute idle timeout, 24-hour hard timeout

---

## What Magneetar Implements

### Layer 1: Token Security ✅
- **Access Token**: 24 hours — used for API calls
- **Refresh Token**: 90 days — used to get new access tokens
- **Storage**: Custom AES-256-GCM vault under AndroidKeyStore (`TokenVault.kt`)
- **On App Launch**: Check for stored tokens → if present, go to dashboard; if absent, show sign-in
- **Token Refresh**: `TrackingService.kt` silently refreshes tokens before expiry

### Layer 2: Session Management ✅
- **Idle Timeout**: 15 minutes of no interaction → require biometric re-authentication
- **Hard Timeout**: 24 hours → require full re-login (clears all tokens)
- **Background Timeout**: 5 minutes in background → require biometric on return
- **Implementation**: `TokenVault.kt` tracks `session_last_interaction` and `session_start_time`
- **Check Point**: `DashboardActivity.onResume()` calls `checkSessionTimeout()`

### Layer 3: Biometric Authentication ✅
- **NOT authentication** — it's a presence assertion (confirms device owner is present)
- **When to use**: After session timeout (15min idle or 5min background)
- **Fallback**: "Sign out" button if biometric fails or user cancels
- **Library**: AndroidX Biometric (`BiometricPrompt`)
- **Implementation**: `DashboardActivity.showBiometricPrompt()`

### Layer 4: Secure Communication ✅
- **HTTPS**: All API calls over TLS via Cloudflare Tunnel
- **Token in Header**: `Authorization: Bearer <token>` (never in URL)
- **No certificate pinning**: Cloudflare handles MITM protection

---

## Implementation Details

### TokenVault (`TokenVault.kt`)
```
┌─────────────────────────────────────────────────────┐
│ TokenVault                                          │
├─────────────────────────────────────────────────────┤
│ save(context, accessToken, refreshToken)            │
│   → AES-256-GCM encrypt under AndroidKeyStore key  │
│                                                     │
│ load(context) → Pair<String, String>                │
│   → Decrypt tokens, return (access, refresh)        │
│                                                     │
│ clear(context)                                      │
│   → Remove all tokens + session state               │
│   → Keystore key preserved (survives data clears)   │
│                                                     │
│ recordInteraction(context)                          │
│   → Update session_last_interaction timestamp       │
│                                                     │
│ isSessionExpired(context) → Boolean                 │
│   → True if idle > 15 minutes                       │
│                                                     │
│ isHardTimeout(context) → Boolean                    │
│   → True if session > 24 hours                      │
│                                                     │
│ startSession(context)                               │
│   → Record session start time (after login)         │
│                                                     │
│ markBioAuthenticated(context)                       │
│   → Record biometric verification                   │
└─────────────────────────────────────────────────────┘
```

### Session Flow
```
App Launch (MainActivity)
    ↓
Has tokens? → Yes → Dashboard
                   ↓
              onResume()
                   ↓
              checkSessionTimeout()
                   ↓
              ┌─ Hard timeout (24h)? → Yes → clear() → Sign In
              │
              └─ No → Idle timeout (15min)? → Yes → Biometric Prompt
                                                      ↓
                                              ┌─ Success → Continue
                                              │
                                              └─ Fail/Cancel → clear() → Sign In
```

### Server JWT Settings
- Access token: 24 hours (matches app hard timeout)
- Refresh token: 90 days
- Token type: "dashboard" for user sessions, "device" for device sessions
- 2FA challenge: 5 minutes (single-use)

---

## What's NOT Implemented (Future)

1. **Certificate Pinning**: Cloudflare handles this at the edge
2. **EncryptedSharedPreferences**: Custom AES-GCM vault is equivalent
3. **PIN fallback**: Biometric "Sign out" is the only fallback (simpler)
4. **Concurrent session control**: Single-device session model
5. **Server-side session invalidation**: JWT is stateless; refresh token rotation handles revocation

---

## References

1. Opay Digital Banking App — Session Time-out UX (Medium, 2022)
2. Secure Session Management in Mobile Banking Apps (Simpa Labs, 2025)
3. OWASP MASVS V4 — Authentication and Session Management
4. Android Developer Documentation — Secure user authentication (2026)
5. JWT Security Best Practices (Curity, 2024)
6. Session Timeout Best Practices (Descope, 2025)

## Two-Flavor Architecture: Play Store vs Sideload

## Overview

Magneetar ships two Android build flavors from a single codebase:

| Flavor | Distribution | SMS Commands | Play Protect |
|--------|--------------|--------------|--------------|
| **play** | Google Play Store **+ the download page** (since 2026-08-11) | ❌ Removed | ✅ No blocking (Play channel); sideloads of the same binary still get flagged (see `docs/PLAY_POLICY_ANALYSIS.md`) |
| **sideload** | Direct APK download (archived artifact only) | ✅ Full relay | ⚠️ Requires bypass — `RECEIVE_SMS` is the deterministic Play Protect hard-block trigger |

Both flavors share:
- Same server, same account, same encryption
- Same core features (GPS tracking, remote lock/wipe, evidence capture, Waari)
- Same UI and user experience
- Same APK signing key

## Why Two Flavors?

Google Play's SMS permission policy (Answer 10208820) explicitly bans:

> **Invalid use cases for SMS permissions include:**
> - Family or device locator
> - Remote control of user phone or other devices

Magneetar's offline SMS command relay falls into both categories. Rather than removing this feature entirely, we maintain it in the sideload flavor for power users who want maximum protection.

## Build Commands

```bash
# Play Store flavor (for Google Play submission)

./gradlew assemblePlayRelease

# Sideload flavor (for direct download)

./gradlew assembleSideloadRelease

# Both flavors

./gradlew assembleRelease
```

## Technical Implementation

### Android Manifest Overlay

The `src/play/AndroidManifest.xml` overlay removes SMS permissions:

```xml
<uses-permission
    android:name="android.permission.RECEIVE_SMS"
    tools:node="remove" />
<uses-permission
    android:name="android.permission.SEND_SMS"
    tools:node="remove" />
<uses-permission
    android:name="android.permission.READ_PHONE_STATE"
    tools:node="remove" />
```

### Code Handling

The app treats SMS as optional everywhere:

```kotlin
// PermissionsActivity.kt
private fun hasSmsPermissions(): Boolean {
    return ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) ==
        PackageManager.PERMISSION_GRANTED
}

// Denial never blocks onboarding
if (!hasSmsPermissions()) {
    // Show "Optional" badge, continue setup
}
```

```kotlin
// TrackingService.kt
private fun hasSmsSendPermission(): Boolean =
    ContextCompat.checkSelfPermission(
        this, android.Manifest.permission.SEND_SMS
    ) == PackageManager.PERMISSION_GRANTED

// SMS reply falls back to network outbox
if (hasSmsSendPermission()) {
    replyViaSms(...)
} else {
    // Queue in OfflineOutbox for next connectivity
}
```

## Feature Comparison

| Feature | Play Store | Sideload |
|---------|------------|----------|
| GPS tracking | ✅ | ✅ |
| Remote lock | ✅ (FCM) | ✅ (FCM + SMS) |
| Remote wipe | ✅ (FCM) | ✅ (FCM + SMS) |
| Alarm trigger | ✅ (FCM) | ✅ (FCM + SMS) |
| Evidence capture | ✅ (FCM) | ✅ (FCM + SMS) |
| Waari detection | ✅ | ✅ |
| Guardian Network | ✅ | ✅ |
| Geofencing | ✅ | ✅ |
| Offline commands | ❌ (requires internet) | ✅ (SMS relay) |
| SIM swap detection | ✅ | ✅ |
| Battery monitoring | ✅ | ✅ |

## Server-Side Handling

The server detects the flavor via the `X-App-Flavor` header:

```python
# In device registration/polling

flavor = request.headers.get("X-App-Flavor", "unknown")
# Server logs flavor for analytics, no behavior difference

```

The SMS relay is only triggered when:
1. Device is offline (no FCM connection)
2. Owner enabled SMS commands for the device
3. SMS relay number is configured

If the Play Store version is used, the server simply waits for FCM reconnection.

## User Experience

### Play Store Version
- Install from Google Play like any app
- No Play Protect warnings
- Automatic updates
- Commands work when device has internet

### Sideload Version
- **2026-08-11+: the download page serves the `play`-flavor build** (no SMS
  relay) because current Android hard-blocks any internet-sideloaded APK
  with Magneetar's anti-theft permission profile (see
  `docs/play-store-checklist.md` / `docs/PLAY_POLICY_ANALYSIS.md`). The
  SMS-capable sideload build is still produced
  (`assembleSideloadRelease` → `magneetar-v1.0.0-sideload-release.apk`) for
  power users who install via adb or pause Play Protect scanning.
- Manual updates (or use ADB)
- Commands work without internet only in the SMS-capable sideload build (SMS relay)

## Migration Between Flavors

Users can switch between flavors at any time:

1. **Play Store → Sideload:** Uninstall Play Store version, install sideload APK
2. **Sideload → Play Store:** Uninstall sideload version, install from Play Store

No data is lost — all data is stored server-side, tied to the user account.

## Build Configuration

### build.gradle.kts

```kotlin
flavorDimensions += "dist"
productFlavors {
    create("sideload") {
        dimension = "dist"
    }
    create("play") {
        dimension = "dist"
    }
}
```

### APK Naming

- Play Store: `Magneetar-v{version}-play-release.apk`
- Sideload: `Magneetar-v{version}-sideload-release.apk`

## Google Play Submission Checklist

1. ✅ Remove SMS permissions (done via manifest overlay)
2. ✅ Data Safety form declares location collection
3. ✅ Prominent disclosure for background location
4. ✅ Privacy policy link in Play Console
5. ✅ App description explains anti-theft functionality
6. ✅ No hidden/stealth features
7. ✅ Persistent notification when tracking active
8. ⬜ Submit for review (requires Play Console developer account)

## iOS — Capability Map (v1.0)

The Android app is the full anti-theft product. iOS is a different platform
with hard OS-level limits that no app can cross on stock (non-MDM) devices.
This map records, feature by feature, what the iOS port ships, what it
deliberately cannot do, and the honest replacement where one exists.

Scope decision (2026-08-16): **iOS-honest scope** — a real product, not a
1:1 port that lies about its capabilities. Both roles ship (owner dashboard +
protected iPhone).

## Feature matrix

| Feature | Android | iOS v1 | Notes / honest replacement |
|---|---|---|---|
| Owner dashboard (device list, map) | ✅ | ✅ | Same endpoints, same data |
| Live dashboard updates (WS) | ✅ | ✅ | `/ws/dashboard?token=` with reconnect |
| Login / register / 2FA | ✅ | ✅ | Full 2FA challenge flow |
| Issue commands (ping, locate, siren, photo, audio, lost mode) | ✅ | ✅ | Role-gated (viewer can't control) |
| Geofences (create/list/delete, auto-action) | ✅ | ✅ | Server-side alert engine shared |
| **Geofence monitoring on the tracked device** | ✅ | ✅ | CLRegion monitoring; exit → server alert |
| Background location | ✅ (FGS + GPS) | ✅ (significant-change + visits) | iOS keeps it working after termination, near-zero battery; coarser fix |
| Heartbeat + location reporting | ✅ | ✅ | 60s cadence while app alive |
| Remote siren | ✅ | ✅ | Bundled dual-tone WAV, plays locked |
| Remote photo / audio capture (background) | ✅ (FGS) | ⛔ | iOS forbids background mic/camera. Foreground capture via UI hook; background commands → "open the app" notification |
| Audio evidence (armed watch, pre-roll, VAD) | ✅ | ⛔ | Requires continuous background mic — impossible on iOS |
| SMS command relay (offline) | ✅ | ⛔ | No SMS API for third-party apps. iOS covers this with push + poll |
| Anti-uninstall guard (accessibility) | ✅ (sideload flavor) | ⛔ | Impossible without MDM |
| Device admin / overlay / boot-time stealth | ✅ | ⛔ | Not available to App Store apps |
| Remote lock | ✅ (device admin) | ⛔ (honest ack) | iOS has no MDM-less lock; command acks with explanation |
| Remote wipe / factory reset | ✅ (device admin) | ⛔ (failed ack) | Requires MDM enrollment; ack carries the reason |
| Lost mode | ✅ | ✅ (notification) | iOS cannot lock the screen, so lost mode = loud notification |
| FCM push delivery | ✅ | ✅ | Server already routes FCM v1 → APNs (platform=ios); needs Firebase project + plist |
| Offline media queue + evidence chain | ✅ | ⛔ | No background capture to queue; media view is read-only |

## Key security parity

- Tokens live in the **Keychain** (never UserDefaults) — mirrors Android's
  Keystore-backed vault.
- Device routes use the **per-device secret key** (`x-device-key`), stored in
  the Keychain; the embedded shared key only unlocks registration.
- Pairing code = `sha256(device_key)[:8]` — byte-identical to the server's
  derivation, so linking works cross-platform.
- WS auth: token mandatory, anonymous → close 4408 (server-enforced, F-01).
- Viewers/device_only shares see stripped data — enforced server-side, the
  iOS UI just reflects `access_role`.

## Battery & privacy posture

- Significant-change + visit monitoring: no green indicator, near-zero
  battery — a deliberate improvement over the Android GPS stream.
- No always-on microphone (impossible on iOS; the green dot problem from the
  Android side simply doesn't exist here).
- Location is encrypted at rest server-side; iOS never caches coordinates
  beyond the last fix in memory.

## Rollout path

1. Mac + Xcode + Apple Developer account ($99/yr) required to build/sign.
2. `xcodegen generate` → open project → set Config.xcconfig → build.
3. Add Firebase (`GoogleService-Info.plist`) for push.
4. TestFlight for the beta cohort (same G1 testers as Android).

## Non-goals (v1)

- 1:1 feature parity with the Android app (impossible on stock iOS).
- Jailbreak/enterprise-MDM tiers (L5 in the Android research) — separate
  product decision, requires MDM infrastructure.
