"""
Magneetar Dashboard-Facing API Routes

Remaining endpoints after extraction:
- Auth (login, refresh)
- Locations (history, live, export, replay)
- Media (list, file, delete)
- Evidence (case, generate PDF)
- Alerts (history)
- Geofences (CRUD)
- Stats, Errors, Analytics

Extracted to separate modules:
- Device CRUD + Sharing → routes/dashboard_devices.py
- Commands → routes/dashboard_commands.py
- Shared helpers (RBAC, constants) → routes/dashboard_helpers.py
"""

import base64
import hashlib
import hmac
import sqlite3
import time
from datetime import datetime, timezone
from typing import Optional

from analytics import track
from auth import (
    check_login_rate_limit,
    create_dashboard_tokens,
    refresh_access_token,
    require_dashboard_auth,
)
from config import settings
from database import get_db, log_audit
from encryption import decrypt_location_row
from evidence import evidence_builder

# Imported at MODULE level (not inside the route): under full-suite collection
# test_e2e evicts modules from sys.modules; a function-local `from evidence_pdf
# import ...` would resolve the post-eviction module at request time, whose
# evidence_builder binds a different database module than this router's — the
# PDF then compiles from a different DB than create_case wrote to (404
# 'No evidence data found' / FK failures). Same pattern as the FCM tests.
from evidence_pdf import generate_evidence_pdf as _generate_evidence_pdf_doc
from fastapi import APIRouter, Depends, HTTPException, Query, Request, Response
from logging_config import get_logger
from models import (
    GeofenceRequest,
    LoginRequest,
    RefreshRequest,
    TokenResponse,
)
from routes.dashboard_helpers import (
    LIVE_FIX_ORDER_SQL,
    _assert_device_access,
    _resolve_user_id,
    _verify_stepup_password,
)

logger = get_logger("magneetar")

router = APIRouter()

# ─── Include Extracted Route Modules ─────────────────────────────────────────
# These routers register their own endpoints on the same /api/dashboard path.
# They are included HERE (not in main.py) because dashboard.py is the
# canonical owner of the /api/dashboard/* namespace.

from routes.dashboard_commands import router as commands_router  # noqa: E402
from routes.dashboard_devices import router as devices_router  # noqa: E402

router.include_router(devices_router)
router.include_router(commands_router)


# ─── Dashboard Auth ──────────────────────────────────────────────────────────


@router.post("/api/auth/login", response_model=TokenResponse)
async def dashboard_login(req: LoginRequest, request: Request):
    """Dashboard login with API key. Rate-limited by real client IP."""
    forwarded = request.headers.get("X-Forwarded-For", "")
    cf_ip = request.headers.get("CF-Connecting-IP", "")
    if cf_ip:
        client_ip = cf_ip
    elif forwarded:
        client_ip = forwarded.split(",")[0].strip()
    else:
        client_ip = request.client.host if request.client else "unknown"

    if not check_login_rate_limit(client_ip):
        log_audit("login_rate_limited", details=f"IP: {client_ip}")
        raise HTTPException(status_code=429, detail="Too many login attempts")

    if req.api_key != settings.API_KEY:
        log_audit("login_failed", details=f"Invalid API key from IP: {client_ip}")
        raise HTTPException(status_code=401, detail="Invalid credentials")

    log_audit("dashboard_login", actor="dashboard")
    return create_dashboard_tokens(req.api_key)


@router.post("/api/auth/refresh", response_model=TokenResponse)
async def dashboard_refresh(req: RefreshRequest):
    """Refresh dashboard tokens."""
    return refresh_access_token(req.refresh_token)


# ─── Locations ───────────────────────────────────────────────────────────────


@router.get("/api/dashboard/locations/{device_id}")
async def get_locations(
    device_id: str,
    limit: int = Query(200, ge=1, le=1000),
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get location history for a device."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    rows = db.execute(
        "SELECT * FROM locations WHERE device_id=? " "ORDER BY server_timestamp DESC LIMIT ?",
        (device_id, limit),
    ).fetchall()

    locations = []
    for r in rows:
        loc = dict(r)
        loc["lat"], loc["lng"] = decrypt_location_row(loc)
        loc.pop("location_data", None)
        locations.append(loc)
    return {"locations": locations}


@router.get("/api/dashboard/locations/{device_id}/export/csv")
async def export_locations_csv(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
    limit: int = Query(10000, ge=1, le=50000),
):
    """Export a device's location history as CSV."""
    import csv as _csv
    import io as _io

    from fastapi.responses import Response

    _assert_device_access(db, device_id, auth, min_role="viewer")
    rows = db.execute(
        "SELECT device_id, server_timestamp, device_timestamp, lat, lng, "
        "location_encrypted, location_data, accuracy_horizontal, altitude, "
        "speed, bearing, provider, battery_percent, threat_level, "
        "waari_score, was_queued FROM locations "
        "WHERE device_id=? ORDER BY server_timestamp ASC LIMIT ?",
        (device_id, limit),
    ).fetchall()

    buf = _io.StringIO()
    writer = _csv.writer(buf)
    writer.writerow(
        [
            "server_timestamp",
            "device_timestamp",
            "lat",
            "lng",
            "accuracy_m",
            "altitude_m",
            "speed_ms",
            "bearing_deg",
            "provider",
            "battery_percent",
            "threat_level",
            "waari_score",
            "was_queued",
        ]
    )
    for r in rows:
        row = dict(r)
        lat, lng = decrypt_location_row(row)
        writer.writerow(
            [
                row["server_timestamp"],
                row.get("device_timestamp"),
                lat,
                lng,
                row.get("accuracy_horizontal"),
                row.get("altitude"),
                row.get("speed"),
                row.get("bearing"),
                row.get("provider"),
                row.get("battery_percent"),
                row.get("threat_level"),
                row.get("waari_score"),
                row.get("was_queued"),
            ]
        )

    csv_text = "\ufeff" + buf.getvalue()  # UTF-8 BOM for Excel
    return Response(
        content=csv_text,
        media_type="text/csv; charset=utf-8",
        headers={
            "Content-Disposition": (f'attachment; filename="magneetar-locations-{device_id}.csv"'),
        },
    )


@router.get("/api/dashboard/locations/{device_id}/live")
async def get_live_location(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get latest location for a device."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    row = db.execute(
        f"SELECT * FROM locations WHERE device_id=? " f"ORDER BY {LIVE_FIX_ORDER_SQL} LIMIT 1",
        (device_id,),
    ).fetchone()

    if not row:
        return {"location": None}
    loc = dict(row)
    loc["lat"], loc["lng"] = decrypt_location_row(loc)
    loc.pop("location_data", None)
    return {"location": loc}


@router.get("/api/dashboard/replay/{device_id}")
async def get_replay_data(
    device_id: str,
    from_time: Optional[str] = Query(None),
    to_time: Optional[str] = Query(None),
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get location data for trail replay."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    query = "SELECT * FROM locations WHERE device_id=?"
    params = [device_id]

    if from_time:
        query += " AND server_timestamp >= ?"
        params.append(from_time)
    if to_time:
        query += " AND server_timestamp <= ?"
        params.append(to_time)

    query += " ORDER BY server_timestamp ASC"

    rows = db.execute(query, params).fetchall()
    locations = []
    for r in rows:
        loc = dict(r)
        loc["lat"], loc["lng"] = decrypt_location_row(loc)
        loc.pop("location_data", None)
        locations.append(loc)
    return {"locations": locations}


# ─── Media ───────────────────────────────────────────────────────────────────


@router.get("/api/dashboard/media/{device_id}")
async def get_media_list(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get media list (thumbnails) for a device."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    rows = db.execute(
        "SELECT id, device_id, type, timestamp, lat, lng " "FROM media WHERE device_id=? ORDER BY timestamp DESC",
        (device_id,),
    ).fetchall()

    return {"media": [dict(r) for r in rows]}


@router.get("/api/dashboard/media/file/{media_id}")
async def get_media_file(
    media_id: int,
    response: Response,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get full media file with data."""
    row = db.execute("SELECT * FROM media WHERE id=?", (media_id,)).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="Media not found")
    _assert_device_access(db, row["device_id"], auth, min_role="viewer")

    from media_store import media_bytes_for_row

    try:
        data_b64 = base64.b64encode(media_bytes_for_row(row)).decode("ascii")
    except (FileNotFoundError, ValueError):
        raise HTTPException(status_code=404, detail="Media file missing on server")

    # Evidence media is immutable: let the browser reuse it for repeats.
    response.headers["Cache-Control"] = "private, max-age=86400"
    return {
        "id": row["id"],
        "type": row["type"],
        "data_b64": data_b64,
        "timestamp": row["timestamp"],
        "lat": row["lat"],
        "lng": row["lng"],
        "sha256_hash": row["sha256_hash"],
        "file_size": row["file_size"] if "file_size" in row.keys() else None,
    }


@router.get("/api/dashboard/media/raw/{media_id}")
async def get_media_raw(
    media_id: int,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get the raw media bytes (no base64/JSON wrapper).

    This is the fast path for the dashboard viewer: ~25% fewer bytes and no
    JSON parse plus base64 decode on the browser. The old /file/ endpoint
    stays for API compatibility.
    """
    row = db.execute("SELECT * FROM media WHERE id=?", (media_id,)).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="Media not found")
    _assert_device_access(db, row["device_id"], auth, min_role="viewer")

    from media_store import content_type_for_row, media_bytes_for_row

    try:
        data = media_bytes_for_row(row)
    except (FileNotFoundError, ValueError):
        raise HTTPException(status_code=404, detail="Media file missing on server")

    return Response(
        content=data,
        media_type=content_type_for_row(row, data),
        headers={"Cache-Control": "private, max-age=86400"},
    )


MEDIA_LINK_TTL_SECONDS = 600


def _media_link_signature(media_id: int, exp: int) -> str:
    """HMAC for a short-lived media view URL (no dashboard token in the URL)."""
    msg = f"{media_id}:{exp}".encode("ascii")
    return hmac.new(settings.JWT_SECRET.encode("utf-8"), msg, hashlib.sha256).hexdigest()


@router.get("/api/dashboard/media/link/{media_id}")
async def get_media_link(
    media_id: int,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Return a short-lived URL that a browser media tag can load directly.

    With R2 configured, the URL points straight at R2 (Cloudflare's edge),
    so photo/audio bytes never cross the API tunnel. Legacy disk rows get a
    signed API URL instead.
    """
    row = db.execute("SELECT * FROM media WHERE id=?", (media_id,)).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="Media not found")
    _assert_device_access(db, row["device_id"], auth, min_role="viewer")

    from media_store import presigned_media_url_for_row

    direct_url = presigned_media_url_for_row(row, expires_in=MEDIA_LINK_TTL_SECONDS)
    if direct_url:
        return {"url": direct_url, "kind": "r2", "expires_in": MEDIA_LINK_TTL_SECONDS}

    exp = int(time.time()) + MEDIA_LINK_TTL_SECONDS
    sig = _media_link_signature(media_id, exp)
    return {
        "url": f"/api/dashboard/media/view/{media_id}?exp={exp}&sig={sig}",
        "kind": "proxy",
        "expires_in": MEDIA_LINK_TTL_SECONDS,
    }


@router.get("/api/dashboard/media/view/{media_id}")
async def get_media_view(
    media_id: int,
    exp: int = Query(...),
    sig: str = Query(...),
    db: sqlite3.Connection = Depends(get_db),
):
    """Serve media bytes for a signed link (fallback when R2 is not active)."""
    if exp < int(time.time()) or not hmac.compare_digest(sig, _media_link_signature(media_id, exp)):
        raise HTTPException(status_code=401, detail="Invalid or expired media link")

    row = db.execute("SELECT * FROM media WHERE id=?", (media_id,)).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="Media not found")

    from media_store import content_type_for_row, media_bytes_for_row

    try:
        data = media_bytes_for_row(row)
    except (FileNotFoundError, ValueError):
        raise HTTPException(status_code=404, detail="Media file missing on server")

    return Response(
        content=data,
        media_type=content_type_for_row(row, data),
        headers={"Cache-Control": "private, max-age=86400"},
    )


@router.post("/api/dashboard/media/{media_id}/delete")
async def delete_media(
    media_id: int,
    body: dict,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Delete a media item, gated by a step-up password."""
    row = db.execute("SELECT * FROM media WHERE id=?", (media_id,)).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="Media not found")
    _assert_device_access(db, row["device_id"], auth, min_role="admin")

    _verify_stepup_password(db, auth, body.get("password"))

    from media_store import delete_media_file

    file_path = row["file_path"] if "file_path" in row.keys() else None

    if row["evidence_case_id"]:
        photo_delta = 1 if row["type"] == "photo" else 0
        audio_delta = 1 if row["type"] == "audio" else 0
        db.execute(
            """UPDATE evidence_cases
               SET photo_count = CASE WHEN photo_count > ? THEN photo_count - ? ELSE 0 END,
                   audio_count = CASE WHEN audio_count > ? THEN audio_count - ? ELSE 0 END
               WHERE id=?""",
            (
                photo_delta,
                photo_delta,
                audio_delta,
                audio_delta,
                row["evidence_case_id"],
            ),
        )
    db.execute("DELETE FROM media WHERE id=?", (media_id,))
    db.commit()

    # Unlink AFTER the row is durably deleted: if the DB step fails the media
    # row still resolves to a real file. The old order removed the bytes first
    # and could leave a "missing on server" row. A failed unlink now leaves an
    # orphan file (harmless, reclaimable) instead of dangling evidence.
    try:
        delete_media_file(file_path)
    except Exception as exc:  # best effort — the row is already gone
        logger.warning("Media row %s deleted but file cleanup failed: %s", media_id, exc)

    log_audit(
        "media_deleted",
        actor=auth,
        details=(f"Media: {media_id}, device: {row['device_id']}, " f"type: {row['type']}"),
    )

    return {"status": "ok", "deleted_id": media_id}


# ─── Evidence ────────────────────────────────────────────────────────────────


@router.get("/api/dashboard/evidence/{device_id}")
async def get_evidence(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get evidence case for a device."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    case = db.execute(
        "SELECT * FROM evidence_cases WHERE device_id=? " "ORDER BY created_at DESC LIMIT 1",
        (device_id,),
    ).fetchone()

    if not case:
        return {"case_id": None, "status": "none"}

    return {
        "case_id": case["id"],
        "status": case["status"],
        "item_counts": {
            "locations": case["location_count"],
            "photos": case["photo_count"],
            "audio": case["audio_count"],
        },
        "sha256_chain": case["sha256_chain"],
        "created_at": case["created_at"],
        "theft_time": case["theft_time"],
    }


@router.post("/api/dashboard/evidence/{device_id}/generate-pdf")
async def generate_evidence_pdf(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Generate a forensic PDF evidence report for a device."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    from fastapi.responses import Response

    case = db.execute(
        "SELECT id FROM evidence_cases WHERE device_id=? AND status='active' " "ORDER BY created_at DESC LIMIT 1",
        (device_id,),
    ).fetchone()

    if not case:
        case_id = evidence_builder.create_case(device_id)
    else:
        case_id = case["id"]

    pdf_bytes = _generate_evidence_pdf_doc(case_id)
    if not pdf_bytes:
        raise HTTPException(status_code=404, detail="No evidence data found")

    db.execute("UPDATE evidence_cases SET pdf_generated=1 WHERE id=?", (case_id,))
    db.commit()

    log_audit(
        "evidence_pdf_generated",
        actor=auth,
        details=f"Case: {case_id}, Device: {device_id}",
    )
    track("evidence_exported", device_id=device_id, case_id=case_id)

    return Response(
        content=pdf_bytes,
        media_type="application/pdf",
        headers={
            "Content-Disposition": (f'attachment; filename="Magneetar-Evidence-{case_id}.pdf"'),
        },
    )


# ─── Alerts ──────────────────────────────────────────────────────────────────


@router.get("/api/dashboard/alerts")
async def get_all_alerts(
    limit: int = Query(50, ge=1, le=200),
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Alert history across every device the caller can see.

    The per-device route below needs a device id up front; the mobile app's
    Home/Activity screens show one merged feed and have no selected device at
    startup, so this is their endpoint. Access mirrors the device list: owned
    devices plus devices shared with the caller.
    """
    user_id = _resolve_user_id(auth)
    if user_id:
        rows = db.execute(
            """SELECT a.*, d.alias AS device_alias
               FROM alerts a
               JOIN devices d ON d.id = a.device_id
               LEFT JOIN device_shares ds
                      ON ds.device_id = d.id AND ds.grantee_user_id = ?
               -- Parenthesised: AND binds tighter than OR, so without this the
               -- ownership branch short-circuited and the incident filter
               -- never applied.
               WHERE (d.owner_id = ? OR ds.grantee_user_id IS NOT NULL)
               -- One row per incident: send_all() records one alerts row per
               -- delivery channel (email/sms/push/whatsapp), each with that
               -- channel's own message body, so grouping on message would not
               -- collapse them. Channel rows for one incident share device,
               -- type and the instant they were written — bucket that instant
               -- into 10-second windows and keep the first (dashboard) row.
               AND a.id IN (
                   SELECT MIN(b.id) FROM alerts b
                   GROUP BY b.device_id, b.alert_type,
                            substr(CAST(b.sent_at AS TEXT), 1, 16)
               )
               ORDER BY a.sent_at DESC
               LIMIT ?""",
            (user_id, user_id, limit),
        ).fetchall()
    else:
        rows = db.execute(
            """SELECT a.*, d.alias AS device_alias
               FROM alerts a
               JOIN devices d ON d.id = a.device_id
               WHERE a.id IN (
                   SELECT MIN(b.id) FROM alerts b
                   GROUP BY b.device_id, b.alert_type,
                            substr(CAST(b.sent_at AS TEXT), 1, 16)
               )
               ORDER BY a.sent_at DESC
               LIMIT ?""",
            (limit,),
        ).fetchall()

    return {"alerts": [dict(r) for r in rows]}


def _activity_time(value) -> datetime:
    """Parse the timestamp shapes used by the tables into an aware UTC time.

    alerts.sent_at is a SQLite timestamp ("YYYY-MM-DD HH:MM:SS", UTC),
    commands.issued_at is ISO with a +00:00 offset and media.timestamp is ISO
    with a trailing Z. The mixed shapes are why a merged feed must parse them
    before it can sort or print a time.
    """
    if value is None:
        return datetime.min.replace(tzinfo=timezone.utc)
    text = str(value).strip().replace("Z", "+00:00")
    try:
        parsed = datetime.fromisoformat(text)
    except ValueError:
        try:
            parsed = datetime.strptime(text, "%Y-%m-%d %H:%M:%S")
        except ValueError:
            return datetime.min.replace(tzinfo=timezone.utc)
    if parsed.tzinfo is None:
        parsed = parsed.replace(tzinfo=timezone.utc)
    return parsed.astimezone(timezone.utc)


@router.get("/api/dashboard/activity")
async def get_activity_timeline(
    limit: int = Query(60, ge=1, le=200),
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """One merged timeline for the app's Activity tab.

    The tab used to show alerts only. A healthy account has almost no alert
    rows, so the tab looked empty and told the owner nothing about the phone.
    This feed merges what actually happened: alerts, the commands the owner
    sent (with the result), and the photos and audio the device uploaded.

    Access mirrors the alerts feed: owned devices plus devices shared with
    the caller.
    """
    user_id = _resolve_user_id(auth)
    if user_id:
        device_rows = db.execute(
            """SELECT d.id AS id, d.alias AS alias, d.model AS model
               FROM devices d
               LEFT JOIN device_shares ds
                      ON ds.device_id = d.id AND ds.grantee_user_id = ?
               WHERE d.owner_id = ? OR ds.grantee_user_id IS NOT NULL""",
            (user_id, user_id),
        ).fetchall()
    else:
        device_rows = db.execute("SELECT id, alias, model FROM devices").fetchall()
    # A device with no alias used to send null, and the app printed "null"
    # under every row. Fall back to the model name, then to nothing.
    alias = {r["id"]: (r["alias"] or r["model"] or None) for r in device_rows}
    if not alias:
        return {"activity": []}

    ids = tuple(alias.keys())
    marks = ",".join("?" for _ in ids)
    events = []

    # Alerts, deduped per incident with the same rule as the alerts feed.
    for r in db.execute(
        f"""SELECT a.device_id AS device_id, a.alert_type AS event,
                   a.message AS message, a.sent_at AS at
            FROM alerts a
            WHERE a.device_id IN ({marks})
              AND a.id IN (
                  SELECT MIN(b.id) FROM alerts b
                  GROUP BY b.device_id, b.alert_type,
                           substr(CAST(b.sent_at AS TEXT), 1, 16)
              )
            ORDER BY a.sent_at DESC LIMIT ?""",
        (*ids, limit),
    ).fetchall():
        events.append(
            {
                "kind": "alert",
                "event": r["event"],
                "message": r["message"],
                "status": None,
                "device_id": r["device_id"],
                "device_alias": alias.get(r["device_id"]),
                "at": r["at"],
            }
        )

    # Commands the owner sent, with the honest result (failed ones carry why).
    for r in db.execute(
        f"""SELECT device_id, command AS event, status,
                   failure_reason AS message, issued_at AS at
            FROM commands
            WHERE device_id IN ({marks})
            ORDER BY issued_at DESC LIMIT ?""",
        (*ids, limit),
    ).fetchall():
        events.append(
            {
                "kind": "command",
                "event": r["event"],
                "message": r["message"],
                "status": r["status"],
                "device_id": r["device_id"],
                "device_alias": alias.get(r["device_id"]),
                "at": r["at"],
            }
        )

    # Evidence the device uploaded (photos and audio).
    for r in db.execute(
        f"""SELECT device_id, type AS event, timestamp AS at
            FROM media
            WHERE device_id IN ({marks})
            ORDER BY timestamp DESC LIMIT ?""",
        (*ids, limit),
    ).fetchall():
        events.append(
            {
                "kind": "capture",
                "event": r["event"],
                "message": None,
                "status": None,
                "device_id": r["device_id"],
                "device_alias": alias.get(r["device_id"]),
                "at": r["at"],
            }
        )

    # Fixed-width millisecond stamps: the app sorts and groups these strings,
    # and a mixed "…:36Z" / "…:36.903136Z" pair sorts wrong as text.
    for event in events:
        event["at"] = _activity_time(event["at"]).strftime("%Y-%m-%dT%H:%M:%S.%f")[:-3] + "Z"
    events.sort(key=lambda e: _activity_time(e["at"]), reverse=True)
    return {"activity": events[:limit]}


@router.get("/api/dashboard/alerts/{device_id}")
async def get_alerts(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get alert history for a device."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    # Collapsed per incident, not per channel — same reason as the merged
    # feed above (one incident writes an alert row for every channel it used).
    rows = db.execute(
        "SELECT * FROM alerts WHERE device_id=? "
        "AND id IN (SELECT MIN(b.id) FROM alerts b WHERE b.device_id=? "
        "           GROUP BY b.alert_type, "
        "                    substr(CAST(b.sent_at AS TEXT), 1, 16)) "
        "ORDER BY sent_at DESC LIMIT 50",
        (device_id, device_id),
    ).fetchall()

    return {"alerts": [dict(r) for r in rows]}


# ─── Geofences ───────────────────────────────────────────────────────────────


@router.post("/api/dashboard/geofence")
async def create_geofence(
    fence: GeofenceRequest,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Create a geofence for a device."""
    _assert_device_access(db, fence.device_id, auth, min_role="admin")
    cur = db.execute(
        "INSERT INTO geofences "
        "(device_id, name, center_lat, center_lng, radius_meters, "
        "is_safe_zone, auto_action) VALUES (?, ?, ?, ?, ?, ?, ?)",
        (
            fence.device_id,
            fence.name,
            fence.center_lat,
            fence.center_lng,
            fence.radius_meters,
            fence.is_safe_zone,
            fence.auto_action,
        ),
    )
    db.commit()

    return {
        "status": "ok",
        "geofence_id": cur.lastrowid,
        "auto_action": fence.auto_action,
    }


@router.delete("/api/dashboard/geofence/{geofence_id}")
async def delete_geofence(
    geofence_id: int,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Delete a geofence."""
    fence = db.execute("SELECT device_id FROM geofences WHERE id=?", (geofence_id,)).fetchone()
    if fence:
        _assert_device_access(db, fence["device_id"], auth, min_role="admin")
    db.execute("DELETE FROM geofences WHERE id=?", (geofence_id,))
    db.commit()
    return {"status": "ok"}


@router.get("/api/dashboard/geofences/{device_id}")
async def list_geofences(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """List geofences for a device."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    rows = db.execute(
        "SELECT * FROM geofences WHERE device_id=? AND active=1",
        (device_id,),
    ).fetchall()

    return {"geofences": [dict(r) for r in rows]}


# ─── Stats ───────────────────────────────────────────────────────────────────


@router.get("/api/dashboard/stats")
async def get_stats(
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Get dashboard statistics. Users see stats scoped to their own devices."""
    user_id = _resolve_user_id(auth)

    if user_id:
        total_devices = db.execute("SELECT COUNT(*) FROM devices WHERE owner_id=?", (user_id,)).fetchone()[0]
        active_devices = db.execute(
            "SELECT COUNT(*) FROM devices WHERE owner_id=? AND " "datetime(last_seen) > datetime('now', '-5 minutes')",
            (user_id,),
        ).fetchone()[0]
        stolen_devices = db.execute(
            "SELECT COUNT(*) FROM devices WHERE is_stolen=1 AND owner_id=?",
            (user_id,),
        ).fetchone()[0]
        total_locations = db.execute(
            "SELECT COUNT(*) FROM locations l " "JOIN devices d ON l.device_id=d.id WHERE d.owner_id=?",
            (user_id,),
        ).fetchone()[0]
        total_media = db.execute(
            "SELECT COUNT(*) FROM media m " "JOIN devices d ON m.device_id=d.id WHERE d.owner_id=?",
            (user_id,),
        ).fetchone()[0]
        today = datetime.now(timezone.utc).date().isoformat()
        alerts_today = db.execute(
            "SELECT COUNT(*) FROM alerts a "
            "JOIN devices d ON a.device_id=d.id "
            "WHERE d.owner_id=? AND a.sent_at > ?",
            (user_id, today),
        ).fetchone()[0]
    else:
        total_devices = db.execute("SELECT COUNT(*) FROM devices").fetchone()[0]
        active_devices = db.execute(
            "SELECT COUNT(*) FROM devices WHERE " "datetime(last_seen) > datetime('now', '-5 minutes')"
        ).fetchone()[0]
        stolen_devices = db.execute("SELECT COUNT(*) FROM devices WHERE is_stolen=1").fetchone()[0]
        total_locations = db.execute("SELECT COUNT(*) FROM locations").fetchone()[0]
        total_media = db.execute("SELECT COUNT(*) FROM media").fetchone()[0]
        today = datetime.now(timezone.utc).date().isoformat()
        alerts_today = db.execute("SELECT COUNT(*) FROM alerts WHERE sent_at > ?", (today,)).fetchone()[0]

    return {
        "total_devices": total_devices,
        "active_devices": active_devices,
        "stolen_devices": stolen_devices,
        "recovered_devices": 0,
        "total_locations": total_locations,
        "total_media": total_media,
        "alerts_today": alerts_today,
    }


# ─── Error Log ──────────────────────────────────────────────────────────────


@router.get("/api/dashboard/errors")
async def list_errors(
    limit: int = Query(50, ge=1, le=500),
    unresolved_only: bool = Query(False),
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """List server errors with optional filter for unresolved only. Admin-only."""
    if _resolve_user_id(auth) is not None:
        raise HTTPException(status_code=403, detail="Admin access required")
    if unresolved_only:
        rows = db.execute(
            "SELECT * FROM error_log WHERE resolved=0 " "ORDER BY timestamp DESC LIMIT ?",
            (limit,),
        ).fetchall()
    else:
        rows = db.execute(
            "SELECT * FROM error_log ORDER BY timestamp DESC LIMIT ?",
            (limit,),
        ).fetchall()

    count_row = db.execute("SELECT COUNT(*) as cnt FROM error_log WHERE resolved=0").fetchone()

    return {
        "errors": [dict(r) for r in rows],
        "unresolved_count": count_row["cnt"] if count_row else 0,
        "total_count": db.execute("SELECT COUNT(*) FROM error_log").fetchone()[0],
    }


@router.patch("/api/dashboard/errors/{error_id}/resolve")
async def resolve_error(
    error_id: int,
    body: dict,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Mark an error as resolved. Admin-only."""
    if _resolve_user_id(auth) is not None:
        raise HTTPException(status_code=403, detail="Admin access required")
    now = datetime.now(timezone.utc).isoformat()
    notes = body.get("notes", "")

    db.execute(
        "UPDATE error_log SET resolved=1, resolved_at=?, " "resolved_by=?, notes=? WHERE id=?",
        (now, auth, notes, error_id),
    )
    db.commit()

    log_audit("error_resolved", actor=auth, details=f"Error #{error_id}: {notes}")

    return {
        "status": "ok",
        "message": f"Error #{error_id} marked as resolved",
    }


# ─── Analytics (MVP Metrics) ─────────────────────────────────────────────────


@router.get("/api/dashboard/analytics")
async def get_analytics(
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """MVP analytics for the dashboard."""
    active_devices = db.execute(
        """SELECT date(server_timestamp) as day,
                  COUNT(DISTINCT device_id) as count
           FROM locations
           WHERE server_timestamp > datetime('now', '-7 days')
           GROUP BY date(server_timestamp) ORDER BY day"""
    ).fetchall()

    command_stats = db.execute("SELECT status, COUNT(*) as count FROM commands GROUP BY status").fetchall()

    total_devices = db.execute("SELECT COUNT(*) as cnt FROM devices").fetchone()["cnt"]

    total_locations = db.execute("SELECT COUNT(*) as cnt FROM locations").fetchone()["cnt"]

    return {
        "active_devices_7d": [dict(r) for r in active_devices],
        "command_stats": {r["status"]: r["count"] for r in command_stats},
        "total_devices": total_devices,
        "total_locations": total_locations,
    }
