# Magneetar API Versioning Guide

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
