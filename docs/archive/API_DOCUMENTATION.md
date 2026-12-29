# Magneetar API Reference

**Base URL (self-hosted):** `http://localhost:8000`
**Interactive docs:** `/docs` (Swagger UI), `/redoc`, `/openapi.json` — served
when `MT_ENVIRONMENT` is not `production` (production disables the schema).
**Version:** read `VERSION` at the repo root or `GET /health` → `version`

The OpenAPI schema is the source of truth for every request/response model.
This page documents authentication, conventions, and the endpoint catalogue by
feature area. If this page and `/openapi.json` disagree, the schema wins.

---

## Authentication

Four credentials exist, each scoped to a different class of caller.

| Credential | Used by | How | Lifetime |
|---|---|---|---|
| Account JWT | dashboard users, mobile app signed in | `POST /api/auth/user/login` | 24 h (refresh 90 d) |
| Operator JWT | the instance operator (master key) | `POST /api/auth/login` with `{"api_key": "..."}` | 24 h |
| Device key | the tracking app | `x-device-key: <key>` header | until revoked |
| Device JWT | the tracking app after `POST /api/device/register` | `Authorization: Bearer <token>` | 30 d |

All JWT responses use the same shape:

```json
{
  "token": "eyJ...",
  "refresh_token": "eyJ...",
  "token_type": "bearer",
  "expires_in": 86400
}
```

Notes:

- `POST /api/auth/register` creates an **account** (email/password) and returns tokens.
- `POST /api/auth/login` is the **operator** login (master API key), not email/password.
- Account sessions and operator sessions are deliberately not interchangeable:
  operator-only endpoints reject `user:` tokens and user-only endpoints reject
  `dashboard:` tokens.
- The APK embeds a low-privilege **device** key. It can never mint an operator
  or account credential.

### Refreshing

```http
POST /api/auth/user/refresh      {"refresh_token": "..."}   # account
POST /api/device/refresh         {"refresh_token": "..."}   # device
```

### Step-up authentication

Destructive actions (wiping a device, deleting media, clearing command
history) require the current account password in the request body (operator
sessions send the master API key instead). A stolen session alone cannot
factory-reset a phone.

---

## Conventions

### Versioning

Every unversioned `/api/...` path is v1. `/api/v1/...` is served as an alias
(the middleware rewrites it to the canonical route) and responses carry:

```http
X-API-Version: v1
X-API-Versions-Supported: v1
```

Unknown versions (`/api/v9/...`) are not rewritten and return 404. A deprecated
version returns 410 with a migration hint.

### Errors

Errors are FastAPI's standard shape:

```json
{ "detail": "Human-readable reason" }
```

Validation errors return 422 with a list of `{loc, msg, type}` objects.
Common status codes: 400 bad request, 401 missing/invalid credential,
403 authenticated but not allowed, 404 unknown resource, 409 conflict,
429 rate limit, 503 a required provider/gateway is not configured.

### Rate limits (defaults, all operator-configurable via `MT_RATE_*`)

| Action | Default |
|---|---|
| Account login | 10 / 15 min per IP |
| Registration | 10 / 10 min per IP |
| Location ping | 30 / min per device (in-memory) |
| Command issue | 20 / min per actor |
| Media upload | per-device bucket |
| Pairing code attempts | 10 / 10 min per account |

### Privacy

Location rows are encrypted at rest when `MT_ENCRYPTION_KEY` is set, and
opt-out/erase endpoints live under `/api/consent`. Accounts can export their
full data (`POST /api/consent/data-export`) or permanently delete it
(`DELETE /api/consent/data-deletion`).

---

## Endpoint catalogue

### Health & meta

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/health` | none | Liveness + version |
| GET | `/api/config` | none | Public client config (device key required for some fields) |
| GET | `/metrics` | operator | Prometheus metrics |
| GET | `/metrics/json` | operator | JSON metrics |
| GET | `/ab-event`, `/ab-summary` | — | Landing-page A/B experiment counters |

### Accounts & auth

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | none | Create account |
| POST | `/api/auth/user/login` | none | Account login |
| POST | `/api/auth/user/login/2fa` | 2FA challenge | Complete 2FA login |
| POST | `/api/auth/user/refresh` | refresh token | Rotate access token |
| GET | `/api/auth/me` | account/operator | Current profile + device allowance |
| POST | `/api/auth/change-password` | account | Change password (step-up) |
| POST | `/api/auth/forgot-password`, `/api/auth/reset-password` | none | Reset flow |
| POST | `/api/auth/verify-email`, `/api/auth/verify-email/resend` | account | Email verification |
| POST | `/api/auth/2fa/setup`, `/enable`, `/disable` | account | TOTP enrolment (step-up) |
| DELETE | `/api/auth/user/account` | account | Permanent account deletion |
| POST | `/api/auth/login` | none | Operator login (master API key) |
| POST | `/api/auth/refresh` | refresh token | Rotate operator token |

### Devices, telemetry, commands

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/api/device/register` | `x-api-key` (+ account bearer to link) | Register device |
| POST | `/api/device/claim` | account/device | Claim an ownerless device |
| POST | `/api/device/location`, `/location/simple` | device | Telemetry |
| POST | `/api/device/heartbeat` | device | Heartbeat + SIM/admin state |
| POST | `/api/device/media` | device | Photo/audio/video evidence upload |
| POST | `/api/device/fcm-token` | device | Register push token |
| GET | `/api/device/commands/{device_id}` | device | Poll pending commands |
| POST | `/api/device/commands/{command_id}/ack` | device | Acknowledge execution |
| POST | `/api/device/refresh` | refresh token | Rotate device token |
| POST | `/api/device/offline-queue` | device | Upload queued telemetry |
| POST | `/api/device/duress` | device | Silent duress beacon (always delivered) |
| GET | `/api/device/recovery/beacon` | device | Current BLE recovery token, or null |

### Web dashboard

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/api/dashboard/devices` | account/operator | Devices the caller can see |
| GET | `/api/dashboard/devices/{id}` | account/operator | Device detail |
| PATCH | `/api/dashboard/devices/{id}/alias` | account/operator | Rename |
| GET | `/api/dashboard/devices/archived` | account/operator | Archived devices |
| POST | `/api/dashboard/devices/claim-by-pairing` | account | Link via pairing code |
| POST | `/api/dashboard/devices/{id}/recover` | account/operator | Mark recovered |
| GET/POST/DELETE | `/api/dashboard/devices/{id}/shares[...]` | account | Sharing |
| PATCH/POST | `/api/dashboard/devices/{id}/alert-settings`, `/sms-settings` | account/operator | Alert policy |
| POST | `/api/dashboard/command` | account/operator | Issue command |
| GET | `/api/dashboard/commands/device/{id}` | account/operator | Command history |
| DELETE | `/api/dashboard/commands/{id}`, `/commands/device/{id}` | account/operator | Delete history (step-up) |
| GET | `/api/dashboard/locations/{id}`, `/live`, `/replay/{id}` | account/operator | History / live / replay |
| GET | `/api/dashboard/locations/{id}/export/csv` | account/operator | CSV export |
| POST | `/api/dashboard/cell-locate` | account/operator | Resolve cell fingerprint |
| GET | `/api/dashboard/alerts`, `/alerts/{id}` | account/operator | Alert feed (merged / per device) |
| GET/POST/DELETE | `/api/dashboard/geofence[...]`, `/geofences/{id}` | account/operator | Geofences |
| GET | `/api/dashboard/media/{id}`, `/media/file/{media_id}` | account/operator | Media list / bytes |
| POST | `/api/dashboard/media/{media_id}/delete` | account/operator | Delete media (step-up) |
| GET | `/api/dashboard/evidence/{id}` | account/operator | Evidence case summary |
| POST | `/api/dashboard/evidence/{id}/generate-pdf` | account/operator | Forensic dossier |
| GET | `/api/dashboard/stats`, `/analytics`, `/errors` | account/operator | Dashboard data |
| POST | `/api/dashboard/errors/{error_id}/resolve` | operator | Resolve an error |
| POST | `/api/dashboard/devices/{id}/waari-feedback` | account/operator | Theft label |
| GET | `/api/dashboard/waari/asks` | account/operator | Pending "was this you?" |
| GET | `/api/dashboard/devices/{id}/waari-baseline` | account/operator | Learned baseline |

### Operator console

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/admin/stats` | operator | Fleet overview |
| GET | `/admin/user-growth` | operator | Signup chart |
| GET | `/admin/health` | operator | Errors / DB size |
| GET | `/admin/users`, `/admin/devices` | operator | Support listings |
| GET/POST | `/admin/feature-flags` | operator | Toggle flags |
| POST | `/admin/maintenance` | operator | Maintenance mode |

There is no billing surface: Magneetar is free software (AGPL-3.0) and every
account has the same capabilities. `MT_MAX_DEVICES` is an operator-set
allowance, not a product tier.

### Sharing, circles, consent

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET/POST | `/api/circles` | account | List / create circle |
| POST | `/api/circles/join`, `/{id}/leave`, `/{id}/refresh-invite` | account | Membership |
| GET/DELETE | `/api/circles/{id}` | account | Details / delete |
| GET/PATCH/DELETE | `/api/circles/{id}/members/{user_id}` | account | Roles |
| POST/DELETE | `/api/circles/{id}/devices[...]` | account | Share a device |
| POST | `/api/consent/tracking/grant`, `/revoke` | account | Explicit consent |
| GET | `/api/consent/tracking/status/{id}`, `/visibility/{id}` | account/operator | Who can see it |
| POST | `/api/consent/report` | account | Abuse report |
| GET | `/api/consent/anti-stalking/{user_id}` | operator | Pattern check |
| POST | `/api/consent/privacy` | account | Record policy consent |
| POST | `/api/consent/data-export` | account | Full data export |
| DELETE | `/api/consent/data-deletion` | account | Right to erasure |

### Offline / low-connectivity channels

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/api/p2p/pair/initiate` | account | Mint a pairing code |
| POST | `/api/p2p/pair/confirm` | account | Complete pairing |
| GET | `/api/p2p/pair/status` | account | Completed pairings + secret |
| POST | `/ussd/callback` | `X-USSD-Secret` | USSD menu |
| GET/POST | `/whatsapp/webhook` | Meta verify token / signature | WhatsApp bot |
| POST | `/api/sms/inbound` | Twilio signature | SMS commands + YES/NO replies |
| POST | `/api/mesh/beacon/register`, `/deactivate` | device | BLE beacon lifecycle |
| POST | `/api/mesh/sighting` | device | Guardian sighting (token) |
| POST | `/api/recovery/sightings` | account | Same, from a signed-in guardian |
| GET | `/api/mesh/sightings/{device_id}` | account/operator | Sighting history |
| GET | `/api/guardian/profile` | account | Guardian opt-in state |

### APK distribution

| Method | Path | Purpose |
|---|---|---|
| GET | `/apk/version`, `/apk/checksum`, `/apk/download` | Release metadata + binary |
| POST | `/apk/ticket` | Short-lived download ticket |
| GET | `/apk/source`, `/apk/source/checksum` | Source archive |

---

## WebSockets

| Path | Auth | Messages |
|---|---|---|
| `/ws/dashboard?token=<JWT>` | account/operator | `location`, `alert`, `command_ack`, `heartbeat`, `waari`, `mesh_sighting` |
| `/ws/admin?token=<JWT>` | operator only | `stats_update` |

Clients send `ping` (or `{"type":"pong"}` for keepalive) and receive `pong`.
The dashboard socket accepts an account token scoped to that account's owned +
shared devices, or an operator token for the whole fleet.
