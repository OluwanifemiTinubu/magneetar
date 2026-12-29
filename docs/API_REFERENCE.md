# Magneetar API Reference

This is the single canonical API reference for Magneetar.
It consolidates the former `api.md`, `api-reference.md`, `API_DOCUMENTATION.md`,
`developer-api.md` and `API_VERSIONING.md` (all now in `docs/archive/`).

The OpenAPI schema (`/openapi.json`) is the source of truth for every
request and response model. If this page and the schema disagree, the
schema wins.

---

## Base URL

- **Production**: `https://api.magneetar.me`
- **Development**: `http://localhost:8000`

## Authentication

Magneetar supports multiple authentication methods:

### 1. API Key (Dashboard)

```bash
curl -H "Authorization: Bearer <api_key>" https://api.magneetar.me/api/dashboard/devices
```

### 2. Device Key

```bash
curl -H "x-device-key: <device_key>" https://api.magneetar.me/api/device/location
```

### 3. JWT Token

```bash
curl -H "Authorization: Bearer <jwt_token>" https://api.magneetar.me/api/device/location
```

## Endpoints

### Health Check

```
GET /health
```

**Response:**
```json
{
  "status": "online",
  "version": "1.0.0",
  "uptime": 12345.67,
  "server_time": "2026-08-09T12:00:00Z",
  "database": true
}
```

### Metrics

```
GET /metrics
```

**Response (Prometheus format):**
```
# HELP magneetar_uptime_seconds Server uptime in seconds

# TYPE magneetar_uptime_seconds gauge

magneetar_uptime_seconds 12345.67
# HELP magneetar_devices_total Total registered devices

# TYPE magneetar_devices_total gauge

magneetar_devices_total 42
```

```
GET /metrics/json
```

**Response (JSON):**
```json
{
  "timestamp": "2026-08-09T12:00:00Z",
  "uptime_seconds": 12345.67,
  "devices": {
    "total": 42,
    "active_1h": 15,
    "owned": 38
  },
  "users": {
    "total": 10,
    "active_24h": 5
  },
  "alerts": {
    "total_24h": 25,
    "delivered_24h": 23,
    "failed_24h": 2
  }
}
```

## Device Endpoints

### Register Device

```
POST /api/device/register
```

**Headers:**
- `Content-Type: application/json`
- `x-device-key: <device_key>` (optional, for device key auth)

**Body:**
```json
{
  "device_id": "device-uuid",
  "model": "Samsung Galaxy S24",
  "android_version": "14",
  "manufacturer": "Samsung"
}
```

**Response:**
```json
{
  "device_id": "device-uuid",
  "access_token": "eyJ...",
  "refresh_token": "eyJ..."
}
```

### Send Location

```
POST /api/device/location
```

**Headers:**
- `Authorization: Bearer <jwt_token>`
- `Content-Type: application/json`

**Body:**
```json
{
  "lat": 6.5244,
  "lng": 3.3792,
  "accuracy": 10.5,
  "battery": 85,
  "speed": 1.2,
  "heading": 180.0,
  "altitude": 50.0,
  "sim_id": "8901234567890",
  "signal_strength": -75,
  "network_type": "wifi",
  "timestamp": "2026-08-09T12:00:00Z"
}
```

**Response:**
```json
{
  "status": "ok",
  "sentinel_score": 0,
  "commands": []
}
```

### Send Heartbeat

```
POST /api/device/heartbeat
```

**Headers:**
- `Authorization: Bearer <jwt_token>`

**Body:**
```json
{
  "battery": 85,
  "storage_used_gb": 64.5,
  "storage_total_gb": 128.0,
  "ram_used_mb": 3200,
  "ram_total_mb": 8192,
  "uptime_seconds": 86400,
  "device_admin_active": true,
  "is_charging": false
}
```

### Poll Commands

```
POST /api/device/command/poll
```

**Headers:**
- `Authorization: Bearer <jwt_token>`

**Response:**
```json
{
  "commands": [
    {
      "id": "cmd-uuid",
      "type": "lock",
      "status": "pending",
      "created_at": "2026-08-09T12:00:00Z"
    }
  ]
}
```

### Acknowledge Command

```
POST /api/device/command/{command_id}/ack
```

**Headers:**
- `Authorization: Bearer <jwt_token>`

**Body:**
```json
{
  "status": "executed",
  "failure_reason": null
}
```

### Upload Media

```
POST /api/device/media
```

**Headers:**
- `Authorization: Bearer <jwt_token>`
- `Content-Type: multipart/form-data`

**Body:**
- `file`: Photo or audio file
- `media_type`: "photo" | "audio" | "video"
- `device_id`: Device UUID
- `latitude`: Location latitude
- `longitude`: Location longitude
- `timestamp`: Capture timestamp

### Register FCM Token

```
POST /api/device/fcm-token
```

**Headers:**
- `Content-Type: application/json`

**Body:**
```json
{
  "token": "fcm-device-token",
  "device_id": "device-uuid"
}
```

## Dashboard Endpoints

### Login

```
POST /api/auth/login
```

**Body:**
```json
{
  "api_key": "your-api-key"
}
```

**Response:**
```json
{
  "token": "eyJ...",
  "token_type": "bearer"
}
```

### Get Devices

```
GET /api/dashboard/devices
```

**Headers:**
- `Authorization: Bearer <dashboard_token>`

**Response:**
```json
{
  "devices": [
    {
      "id": "device-uuid",
      "model": "Samsung Galaxy S24",
      "last_seen": "2026-08-09T12:00:00Z",
      "owner_id": "user-uuid",
      "sentinel_score": 0,
      "battery": 85,
      "location": {
        "lat": 6.5244,
        "lng": 3.3792
      }
    }
  ]
}
```

### Send Command

```
POST /api/dashboard/command
```

**Headers:**
- `Authorization: Bearer <dashboard_token>`
- `Content-Type: application/json`

**Body:**
```json
{
  "device_id": "device-uuid",
  "command_type": "lock",
  "params": ""
}
```

**Command Types:**
- `lock` - Lock the device
- `wipe` - Factory reset (requires `params: "CONFIRMED_WIPE"` + step-up password). NOTE: executes only when the device has granted Device Admin; otherwise the app clears app-private data, engages Lost Mode, and acks `failed` with the reason — check the command outcome rather than assuming a reset
- `alarm` - Play siren alarm
- `capture_photo` - Take front camera photo
- `capture_audio` - Record 20s audio
- `burst` - 5 rapid location updates

### Get Stats

```
GET /api/dashboard/stats
```

**Response:**
```json
{
  "total_devices": 42,
  "active_devices": 15,
  "total_users": 10,
  "alerts_today": 25,
  "commands_today": 50
}
```

### Get Evidence

```
GET /api/dashboard/evidence/{case_id}
```

**Headers:**
- `Authorization: Bearer <dashboard_token>`

**Response:**
```json
{
  "case_id": "case-uuid",
  "device_id": "device-uuid",
  "photos": [...],
  "audio": [...],
  "chain_of_custody": [...]
}
```

### Generate Evidence PDF

```
GET /api/dashboard/evidence/{case_id}/pdf
```

**Headers:**
- `Authorization: Bearer <dashboard_token>`

**Response:** PDF file download

### Get Error Log

```
GET /api/dashboard/errors
```

**Headers:**
- `Authorization: Bearer <dashboard_token>`

**Query Parameters:**
- `limit`: Number of errors to return (default: 100)
- `level`: Filter by level (DEBUG, INFO, WARNING, ERROR, CRITICAL)

## User Endpoints

### Sign Up

```
POST /api/auth/user/signup
```

**Body:**
```json
{
  "email": "user@example.com",
  "password": "securepassword123",
  "display_name": "John Doe"
}
```

### Sign In

```
POST /api/auth/user/signin
```

**Body:**
```json
{
  "email": "user@example.com",
  "password": "securepassword123"
}
```

### Forgot Password

```
POST /api/auth/forgot-password
```

**Body:**
```json
{
  "email": "user@example.com"
}
```

### Reset Password

```
POST /api/auth/reset-password
```

**Body:**
```json
{
  "email": "user@example.com",
  "token": "reset-token",
  "new_password": "newsecurepassword123"
}
```

### Verify Email

```
POST /api/auth/verify-email
```

**Body:**
```json
{
  "token": "verification-token"
}
```

## Two-Factor Authentication

### Setup 2FA

```
POST /api/auth/2fa/setup
```

**Headers:**
- `Authorization: Bearer <user_token>`

**Response:**
```json
{
  "secret": "JBSWY3DPEHPK3PXP",
  "otpauth_uri": "otpauth://totp/Magneetar:user@example.com?secret=JBSWY3DPEHPK3PXP&issuer=Magneetar",
  "qr_svg_data_uri": "data:image/svg+xml;base64,..."
}
```

### Enable 2FA

```
POST /api/auth/2fa/enable
```

**Headers:**
- `Authorization: Bearer <user_token>`

**Body:**
```json
{
  "password": "currentpassword",
  "code": "123456"
}
```

### Disable 2FA

```
POST /api/auth/2fa/disable
```

**Headers:**
- `Authorization: Bearer <user_token>`

**Body:**
```json
{
  "password": "currentpassword"
}
```

## Guardian Network

### Opt-in to Guardian Network

```
POST /api/guardian/opt-in
```

**Headers:**
- `Authorization: Bearer <user_token>`

### Report Sighting

```
POST /api/guardian/sighting
```

**Headers:**
- `Authorization: Bearer <user_token>`

**Body:**
```json
{
  "device_id": "device-uuid",
  "latitude": 6.5244,
  "longitude": 3.3792,
  "notes": "Device found in abandoned building"
}
```

### Launch Recovery Request

```
POST /api/guardian/recovery
```

**Headers:**
- `Authorization: Bearer <user_token>`

**Body:**
```json
{
  "device_id": "device-uuid",
  "latitude": 6.5244,
  "longitude": 3.3792,
  "description": "Phone stolen from office"
}
```

## WebSocket

### Dashboard Connection

```
ws://api.magneetar.me/ws/dashboard?token=<jwt_token>
```

**Events:**
- `device_update` - Device location/status changed
- `alert` - New alert triggered
- `command_ack` - Command acknowledged by device
- `shutdown` - Server shutting down

**Keepalive:**
- Client sends: `{"type": "pong"}`
- Server sends: `{"type": "pong"}`

## Error Codes

| Code | Description |
|------|-------------|
| 400 | Bad Request |
| 401 | Unauthorized |
| 403 | Forbidden |
| 404 | Not Found |
| 429 | Rate Limit Exceeded |
| 500 | Internal Server Error |
| 504 | Request Timeout |

## Rate Limits

| Endpoint | Limit | Window |
|----------|-------|--------|
| `/api/device/register` | 10 | 10 min |
| `/api/device/location` | 20 | 1 min |
| `/api/device/heartbeat` | 10 | 1 min |
| `/api/device/command/poll` | 30 | 1 min |
| `/api/auth/login` | 10 | 15 min |
| `/api/dashboard/command` | 20 | 1 min |

## Changelog

### v1.4.0 (2026-08-06)
- Added device key authentication
- Added metrics endpoint
- Improved alert circuit breaker
- Added evidence chain of custody

### v1.3.0 (2026-08-01)
- Added uninstall protection
- Added background camera/audio capture
- Improved OEM compatibility

### v1.2.0 (2026-07-25)
- Added multi-user support
- Added Guardian Network
- Added per-device alert preferences

---

For interactive API documentation, visit:
- **Swagger UI**: `https://api.magneetar.me/docs` (non-production only)
- **ReDoc**: `https://api.magneetar.me/redoc` (non-production only)

---

## Third-Party Developer API — Scoped API Keys

**Status**: ✅ **implemented + deployed to production (v1.6, 2026-08-14)** —
backend + tests + dashboard UI live, rolling out on api.magneetar.me
**Owner**: core team
**Depends on**: v1.4.0 key split (master / device), existing RBAC + step-up infra

> Implementation status:
> - Backend: `server/routes/api_keys.py` (management + `/api/v1` data surface),
>   `auth.get_api_key_actor` + `require_api_key_scope`, `api_keys` table in
>   `database.py`/`database_postgres.py`, key cleanup on account deletion.
> - Tests: `server/tests/test_api_keys.py` (34 cases — creation, scope
>   enforcement, RBAC intersection, step-up, rotation, revocation, rate
>   limits, wipe rejection, readonly key type, usage metering).
> - Dashboard: Settings → Developer API Keys (create / copy-once / rotate /
>   revoke with password step-up, live vs read-only picker, usage meter).
> - Rollout order §10 items 1-3 are done; item 4 (Android) is intentionally
>   untouched. v1.7 added the **read-only key type** (`mtk_read_…`) and
>   **per-key usage metering** (`request_count`). Remaining future work:
>   billing on top of the meter.

---

## 1. Problem

Today the only programmatic credentials are the **device key** (embedded in
every APK, device-scope only) and the **master key** (server-side admin).
Neither is suitable for a third party:

- A reseller / integrator cannot read a customer's device data without the
  customer's password.
- Handing out `MT_API_KEY` grants **full admin** — a non-starter.
- The device key has no owner binding, no scopes, no per-account revocation.

Magneetar has no developer story. This spec adds **per-account, scoped,
revocable API keys** — the Stripe/Supabase/Linear model — so customers can
build integrations (dashboards, alerting scripts, IFTTT-style automations,
reseller tooling) against *their own* data only.

## 2. Goals / non-goals

### Goals
- Per-account API keys with **least privilege** (scopes) and **revocation**.
- The key actor is the owning account — all existing RBAC/share rules apply
  automatically (a viewer-shared device stays read-only for the key too).
- Keys are **auditable** (every request logged), **rate-limited**, and can
  expire.
- Zero impact on the existing device-key / JWT flows.

### Non-goals (v1)
- **OAuth2 / "log in with Magneetar"** for third-party *apps* acting on
  behalf of users — that is a separate authorization-code flow (see §9).
- Webhooks / push-based integrations.
- Billing metering of API usage.

## 3. Key format & storage

```
Format:   mtk_live_<32 random url-safe chars>      # live environment
          mtk_test_<32 random url-safe chars>      # sandbox environment
          mtk_read_<32 random url-safe chars>      # read-only (see §4)
Example:  mtk_live_7f3KpQ2xLm9zWvR4cTnB8yHd1gJ6sUa
```

The `mtk_read_` prefix is structural: `get_api_key_actor` strips write
scopes from ANY key carrying it (or whose stored `key_type` is
`readonly`) before the route sees them, independent of the stored scopes
column.

- The **full key is displayed exactly once** at creation (server never stores it).
- Stored as **SHA-256 hash** (reuse `auth.hash_device_key` pattern) + a
  short **prefix** for indexed lookup:

```sql
CREATE TABLE IF NOT EXISTS api_keys (
  id           TEXT PRIMARY KEY,
  user_id      TEXT NOT NULL,                     -- owning account
  name         TEXT NOT NULL,                     -- human label ("Reseller dash")
  key_prefix   TEXT NOT NULL UNIQUE,              -- 'mtk_live_7f3KpQ2x' (first 12)
  key_hash     TEXT NOT NULL,                     -- sha256(full key)
  scopes       TEXT NOT NULL DEFAULT 'devices:read',  -- comma-separated
  key_type     TEXT NOT NULL DEFAULT 'live',      -- 'live' | 'readonly' (v1.7)
  request_count INTEGER NOT NULL DEFAULT 0,       -- usage meter (v1.7)
  created_at   TEXT NOT NULL,
  last_used_at TEXT,
  expires_at   TEXT,                              -- NULL = never
  revoked_at   TEXT                               -- NULL = active
);
CREATE INDEX idx_api_keys_user   ON api_keys(user_id);
CREATE INDEX idx_api_keys_prefix ON api_keys(key_prefix);
```

Existing databases migrate forward idempotently (`ALTER TABLE … ADD COLUMN`
in `database.py` + Postgres parity).

- Lookup: find candidate row(s) by `key_prefix`, then compare
  `hmac.compare_digest(sha256(presented), key_hash)` — constant time.
- Every write goes through the existing `database.py` context + the column
  detection migration pattern (see `fix(db): migrate existing databases to
  device_shares`).

## 4. Scopes

v1 ships with a small scope set that maps 1:1 onto existing RBAC abilities:

| Scope | Grants |
|---|---|
| `devices:read` | List devices, read location history, device state (default) |
| `devices:write` | Issue remote commands (lock / alarm / lost mode / capture) — still subject to per-device share roles |
| `alerts:read` | Read alert history / incident list for owned+shared devices |
| `media:read` | Read evidence media metadata + download URLs (owner only, not viewers) |

Scopes are **always intersected** with the owner account's own rights: a key
can never exceed what the account could do in the dashboard, and sharing
rules still apply per device.

### Read-only key type (`mtk_read_…`, v1.7)

A second key type for integrations that only *observe* (alerting scripts,
read-only dashboards, backup tooling):

- **Creation**: `key_type: "readonly"` — `devices:write` is rejected with
  422 at creation (the model enforces it), and the UI locks the checkbox.
- **Auth time (defense in depth)**: `get_api_key_actor` strips any
  `:write` scope from a key whose stored `key_type` is `readonly` OR whose
  prefix is `mtk_read_` — even a tampered row can never turn a read-only
  key into a wipe/lock credential.
- **Rotate** preserves the type.

### Usage metering (v1.7)

Every key-authenticated request increments `request_count` (atomically,
best-effort alongside `last_used_at`). The count is exposed in the key list
and is the future billing basis (§9). A key that starts burning requests you
 didn't make is a leak you can see.

## 5. Auth flow

```
Integrator:  Authorization: Bearer mtk_live_<32 chars>
                    ↓
get_api_key_actor() → looks up prefix → hash-verify → checks
                      revoked_at / expires_at → returns (user_id, scopes)
                    ↓
Data routes treat the actor as that user, filtered by scopes
```

- New FastAPI dependency `get_api_key_actor` (mirrors `require_dashboard_auth`).
- **Never** accepted on: `/api/auth/*`, `/api/dashboard/errors`, metrics,
  account/key management, or token-minting endpoints. The key is a
  data-plane credential, exactly like the device key's relationship to
  dashboard routes (F-02 guarantee preserved).
- Audit: every key-authenticated request logs `actor="key:<prefix>"` to the
  existing audit/error log.

## 6. Endpoints

All under dashboard JWT auth with **step-up password** (consistent with
sensitive actions like device deletion and 2FA enable):

| Endpoint | Auth | Description |
|---|---|---|
| `POST /api/account/api-keys` | dashboard JWT + step-up | Create key `{name, scopes[], expires_at?}` → returns full key **once** |
| `GET /api/account/api-keys` | dashboard JWT | List own keys (prefix, name, scopes, last_used_at, revoked) |
| `DELETE /api/account/api-keys/{id}` | dashboard JWT + step-up | Revoke immediately (checked per request) |
| `POST /api/account/api-keys/{id}/rotate` | dashboard JWT + step-up | Revoke + mint a new key (old dies instantly) |

Rate limits: separate bucket per key (default 120 req/min), reusing the
existing rate-limiter helpers.

## 7. Dashboard UX

New **API keys** page: create (name + scope checkboxes), list with
last-used + revoke/rotate buttons, and a one-time "copy your key" reveal.
Step-up prompt on create/revoke/rotate. Reuses the existing password gate.

## 8. Test plan

- `tests/test_api_keys.py`, mirroring `test_device_key_separation.py`:
  - key works on data routes with its scopes;
  - key **rejected** on `/api/auth/*`, `/api/dashboard/errors`, metrics,
    key-management endpoints;
  - revoked key → 401 immediately; expired key → 401;
  - viewer-shared device stays read-only through the key (`devices:write` on
    a viewer-shared device → 403);
  - raw `mtk_...` value never appears in logs/DB (only prefix + hash);
  - step-up required for create/revoke (wrong password → 401);
  - rate limit hit → 429.

## 9. Future (v2, out of scope here)

- **OAuth2 authorization-code** for third-party apps ("connect your account").
- Webhooks (theft event → POST to integrator URL).
- Billing on top of the usage meter (`request_count` is already recorded).

## 10. Rollout order

1. Backend: migration + `auth.get_api_key_actor` + endpoints + tests.
2. Dashboard: API keys page with step-up.
3. Docs: developer quickstart with curl examples (link from README).
4. Android: untouched (device key flow unchanged).

---

## API Versioning

## Overview

Magneetar uses URL-based API versioning with backward-compatible routing. All new endpoints are added to the current version (v1), and breaking changes trigger a new version.

## Current Versions

| Version | Status | Released | Sunset | Description |
|---------|--------|----------|--------|-------------|
| v1 | **Current** | 2026-06-01 | — | Initial stable API |

## URL Structure

```
/api/v1/devices        → Versioned (preferred)
/api/devices           → Unversioned (legacy, same as v1)
```

Both paths work. New clients should use the versioned path.

## Authentication

All authenticated endpoints require a `Bearer` token in the `Authorization` header:

```
Authorization: Bearer <jwt_token>
```

### Token Types

| Type | Purpose | Issued By | Expires |
|------|---------|-----------|---------|
| `access` (`user:<id>`) | Account operations | `/api/auth/register`, `/api/auth/user/login` | 24 hours |
| `device` | Telemetry & commands | `/api/device/register` | 30 days |
| `dashboard` (`dashboard:<hash>`) | Operator operations | `/api/auth/login` (master API key) | 24 hours |
| `refresh` | Token rotation | login/register responses | 90 days |
| `2fa` | 2FA challenge | `/api/auth/user/login` (when 2FA enabled) | 5 minutes |

Device keys (`x-device-key`) do not expire; they are revoked by deleting the device.

## Version Headers

Every API response includes:

```http
X-API-Version: v1
X-API-Versions-Supported: v1
```

### Deprecated Versions

When a version is deprecated:

```http
Sunset: 2027-06-01
Deprecation: true
Link: </api/v2/endpoint>; rel="successor-version"
```

## Migration from Unversioned to v1

### Step 1: Update Base URL

```diff
- https://api.magneetar.me/api/devices
+ https://api.magneetar.me/api/v1/devices
```

The server rewrites `/api/v1/<path>` to the canonical `/api/<path>` route, so
both forms return the same payload. Versioned requests still receive the
`X-API-Version` header, which is what lets a future v2 coexist.

### Step 2: Update Headers

Add the version header to all requests:

```http
X-API-Version: v1
```

### Step 3: Handle Version Headers

Read version info from responses:

```javascript
const version = response.headers.get('X-API-Version');
const supported = response.headers.get('X-API-Versions-Supported');
```

## Breaking Changes Policy

A new version is created when:

1. **Response structure changes** (fields added/removed/renamed)
2. **Authentication method changes**
3. **Endpoint removal or renaming**
4. **Error response format changes**

### Non-Breaking Changes (Added to Current Version)

- New optional request fields
- New response fields
- New endpoints
- New optional query parameters

## Error Responses

All errors follow a consistent format:

```json
{ "detail": "Human-readable error message" }
```

Validation errors (422) return FastAPI's structured list instead:

```json
{ "detail": [ { "loc": ["body", "email"], "msg": "...", "type": "..." } ] }
```

### Common Status Codes

| HTTP Status | Meaning |
|-------------|---------|
| 400 | Request cannot be processed (e.g. self-pair, owner demotion) |
| 401 | Missing or invalid credential |
| 403 | Valid credential but not allowed for this resource |
| 404 | Unknown resource, invite code, or pairing code |
| 409 | Resource already exists (e.g. duplicate email) |
| 410 | API version no longer available |
| 422 | Request well-formed but semantically invalid |
| 429 | Rate limit exceeded |
| 500 | Unexpected server error |
| 503 | Required provider/gateway is not configured |

## Rate Limits

| Endpoint Category | Limit | Window | Scope |
|-------------------|-------|--------|-------|
| Registration | 10 | 10 min | Per IP |
| Login | 10 | 15 min | Per IP |
| Password Reset | 5 | 15 min | Per IP |
| 2FA Verification | 5 | 15 min | Per user |
| Location Ping | Configurable | Per device | Per device |
| Media Upload | Configurable | Per device | Per device |
| Command Poll | Configurable | Per device | Per device |
| APK Ticket | 20 | 10 min | Per IP |

## OpenAPI Documentation

Interactive API docs are available at:

- **Swagger UI**: `/docs`
- **ReDoc**: `/redoc`
- **OpenAPI JSON**: `/openapi.json`

They are disabled when `MT_ENVIRONMENT=production` (the app sets
`docs_url=None`), so a production deployment does not publish its schema.
Run the server with the default `development` environment, or generate the
schema offline, when you need the reference.

## Version Lifecycle

```
Current → Deprecated → Sunset → Removed
   ↓         ↓           ↓         ↓
Active   Warnings    410 Gone   Deleted
```

### Timeline

1. **Current**: Active development, no warnings
2. **Deprecated**: Sunset header added, warnings in docs
3. **Sunset**: Returns 410 Gone with migration guidance
4. **Removed**: Endpoints deleted (after 6 months of sunset)

## Client SDK Examples

### JavaScript/TypeScript

```typescript
const API_BASE = 'https://api.magneetar.me/api/v1';

const response = await fetch(`${API_BASE}/dashboard/devices`, {
  headers: {
    'Authorization': `Bearer ${token}`,
    'X-API-Version': 'v1',
  },
});

// Check version compatibility
const version = response.headers.get('X-API-Version');
if (version !== 'v1') {
  console.warn(`API version mismatch: expected v1, got ${version}`);
}
```

### Python

```python
import httpx

API_BASE = 'https://api.magneetar.me/api/v1'

response = httpx.get(
    f'{API_BASE}/dashboard/devices',
    headers={
        'Authorization': f'Bearer {token}',
        'X-API-Version': 'v1',
    },
)

# Check for deprecation warnings

if response.headers.get('Deprecation') == 'true':
    sunset = response.headers.get('Sunset')
    print(f'Warning: API version sunset on {sunset}')
```

### cURL

```bash
curl -X GET https://api.magneetar.me/api/v1/dashboard/devices \
  -H "Authorization: Bearer $TOKEN" \
  -H "X-API-Version: v1"
```

## Best Practices

1. **Always use versioned URLs** for new integrations
2. **Check version headers** in responses for compatibility
3. **Handle 410 Gone** gracefully with migration logic
4. **Test against multiple versions** before upgrading
5. **Monitor deprecation warnings** in logs

## Support

For migration assistance:
- Documentation: `/docs`
- Email: support@magneetar.me
- Status: status.magneetar.me

---

## Conventions and Endpoint Catalogue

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
