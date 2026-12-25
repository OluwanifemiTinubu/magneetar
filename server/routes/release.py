"""
Device release requests — "this phone belongs to me now".

A phone that is still linked to an old account (a reinstall under a new
account, a second-hand phone, a test account) can ask its current owner to
release it. The flow needs nothing from the owner but one tap:

1. The phone calls POST /api/device/release-request with its device key and
   the signed-in account's token.
2. The server emails the owner a link to a small page with Approve / Deny.
3. If the owner does not answer before the deadline, the phone releases
   itself (so a dead account can never brick a phone). A denial alerts the
   owner and keeps the phone linked.

The phone polls GET /api/device/release-status and re-registers as soon as
the request is released.
"""

import hashlib
import hmac
import html
import logging
import os
import secrets
import sqlite3
import uuid
from datetime import datetime, timedelta, timezone
from typing import Optional

from auth import hash_device_key, security
from database import get_db, log_audit
from fastapi import APIRouter, Depends, Form, Header, HTTPException
from fastapi.responses import HTMLResponse, RedirectResponse
from fastapi.security import HTTPAuthorizationCredentials
from models import DeviceReleaseRequest
from routes.devices import (
    _enforce_device_limit,
    _user_exists,
    _user_id_from_credentials,
    update_device_owner,
)
from user_security import send_transactional_email

logger = logging.getLogger("magneetar")

router = APIRouter()

# How long the owner has to answer before the phone releases itself.
RELEASE_WINDOW_HOURS = 72

# One open request per device per window; a phone asking again inside this
# period gets the existing request back instead of a second email.
RESEND_INTERVAL_MINUTES = 15


def _api_base_url() -> str:
    return os.environ.get("MT_API_BASE_URL", "https://api.magneetar.me").rstrip("/")


def _parse_ts(value) -> Optional[datetime]:
    if value is None:
        return None
    if isinstance(value, datetime):
        return value if value.tzinfo else value.replace(tzinfo=timezone.utc)
    try:
        parsed = datetime.fromisoformat(str(value).replace("Z", "+00:00"))
    except ValueError:
        return None
    return parsed if parsed.tzinfo else parsed.replace(tzinfo=timezone.utc)


def _mask_email(email: str) -> str:
    """q•••@example.com — enough to recognise, not enough to harvest."""
    if "@" not in email:
        return "•••"
    local, domain = email.split("@", 1)
    return f"{local[:1]}•••@{domain}"


def _verify_device_key(db: sqlite3.Connection, device_id: str, x_device_key: Optional[str]):
    device = db.execute("SELECT id, owner_id, device_key_hash FROM devices WHERE id=?", (device_id,)).fetchone()
    if device is None:
        raise HTTPException(status_code=404, detail="Device not found")
    stored = device["device_key_hash"]
    if not x_device_key or not stored or not hmac.compare_digest(hash_device_key(x_device_key), stored):
        raise HTTPException(status_code=403, detail="Device key required")
    return device


def _release_device(
    db: sqlite3.Connection,
    device_id: str,
    new_owner_id: Optional[str],
    status: str,
) -> Optional[str]:
    """Hand the device to new_owner_id (or detach it when that is not possible).

    Returns the previous owner id. Respects the per-account device limit: if
    the target account is full, the device is detached instead so the phone
    can still sign in and show the limit message itself, rather than the
    release failing silently.
    """
    row = db.execute("SELECT owner_id FROM devices WHERE id=?", (device_id,)).fetchone()
    previous_owner = row["owner_id"] if row else None

    target = new_owner_id if new_owner_id and _user_exists(db, new_owner_id) else None
    if target and target != previous_owner:
        try:
            _enforce_device_limit(db, target)
        except HTTPException:
            target = None

    if target:
        db.execute("UPDATE devices SET owner_id=? WHERE id=?", (target, device_id))
    else:
        db.execute("UPDATE devices SET owner_id=NULL WHERE id=?", (device_id,))
    db.execute("DELETE FROM device_transfer_codes WHERE device_id=?", (device_id,))
    db.execute(
        "UPDATE device_release_requests SET status=?, decided_at=CURRENT_TIMESTAMP "
        "WHERE device_id=? AND status='pending'",
        (status, device_id),
    )
    db.commit()
    update_device_owner(device_id, target)
    log_audit(
        "device_released",
        actor=target or "system",
        details=f"Device: {device_id} from {previous_owner or 'unowned'} to {target or 'unowned'} ({status})",
    )
    return previous_owner


def _settle_expired(db: sqlite3.Connection, device_id: str) -> Optional[dict]:
    """Apply the timed fallback when the owner did not answer in time."""
    row = db.execute("SELECT * FROM device_release_requests WHERE device_id=?", (device_id,)).fetchone()
    if row is None:
        return None
    expires_at = _parse_ts(row["expires_at"])
    if row["status"] == "pending" and expires_at is not None and expires_at <= datetime.now(timezone.utc):
        _release_device(db, device_id, row["requester_user_id"], "released_auto")
        row = db.execute("SELECT * FROM device_release_requests WHERE device_id=?", (device_id,)).fetchone()
    return dict(row)


@router.post("/api/device/release-request")
async def create_release_request(
    req: DeviceReleaseRequest,
    db: sqlite3.Connection = Depends(get_db),
    x_device_key: Optional[str] = Header(None),
    credentials: Optional[HTTPAuthorizationCredentials] = Depends(security),
):
    """Phone-initiated: ask the current owner to release this phone.

    The phone proves possession with x-device-key. The signed-in account in
    the Authorization header (optional) becomes the new owner when the
    release happens.
    """
    device = _verify_device_key(db, req.device_id, x_device_key)
    if not device["owner_id"]:
        return {"status": "unowned", "device_id": req.device_id}

    requester_user_id = _user_id_from_credentials(credentials)
    if requester_user_id and not _user_exists(db, requester_user_id):
        raise HTTPException(status_code=401, detail="Account no longer exists")

    owner = db.execute("SELECT email FROM users WHERE id=?", (device["owner_id"],)).fetchone()
    owner_email = owner["email"] if owner else None

    existing = _settle_expired(db, req.device_id)
    if existing is not None and existing["status"] == "pending":
        row = db.execute("SELECT email FROM users WHERE id=?", (existing["owner_id"],)).fetchone()
        return {
            "status": "pending",
            "device_id": req.device_id,
            "owner_email": _mask_email(row["email"]) if row else "•••",
            "expires_at": str(existing["expires_at"]),
            "reused": True,
        }

    token = secrets.token_urlsafe(32)
    token_hash = hashlib.sha256(token.encode()).hexdigest()
    expires_at = datetime.now(timezone.utc) + timedelta(hours=RELEASE_WINDOW_HOURS)

    db.execute(
        "INSERT INTO device_release_requests "
        "(id, device_id, owner_id, requester_user_id, token_hash, status, expires_at) "
        "VALUES (?,?,?,?,?,?,?) "
        "ON CONFLICT(device_id) DO UPDATE SET "
        "owner_id=excluded.owner_id, requester_user_id=excluded.requester_user_id, "
        "token_hash=excluded.token_hash, status='pending', "
        "created_at=CURRENT_TIMESTAMP, expires_at=excluded.expires_at, decided_at=NULL",
        (
            f"rr-{uuid.uuid4().hex[:12]}",
            req.device_id,
            device["owner_id"],
            requester_user_id,
            token_hash,
            "pending",
            expires_at.isoformat(),
        ),
    )
    db.commit()
    log_audit("device_release_requested", actor=requester_user_id or "device", details=f"Device: {req.device_id}")

    email_sent = False
    if owner_email:
        link = f"{_api_base_url()}/api/device/release/{token}"
        alias_row = db.execute("SELECT alias, model FROM devices WHERE id=?", (req.device_id,)).fetchone()
        alias = (
            (alias_row["alias"] if alias_row else None) or (alias_row["model"] if alias_row else None) or req.device_id
        )
        email_sent = await send_transactional_email(
            owner_email,
            f"Release {alias} from your Magneetar account?",
            "Someone signed in on a phone linked to your Magneetar account and "
            "asked to move it to their own account.\n\n"
            f"Phone: {alias} ({req.device_id})\n\n"
            "If this is you (for example after a reinstall), approve here:\n"
            f"{link}\n\n"
            "If you did not expect this, deny it. There is nothing else you need "
            "to do — the phone stays linked to your account.\n\n"
            f"If nobody answers, the phone releases itself in {RELEASE_WINDOW_HOURS} hours.\n",
        )

    return {
        "status": "pending",
        "device_id": req.device_id,
        "owner_email": _mask_email(owner_email) if owner_email else "•••",
        "expires_at": expires_at.isoformat(),
        "email_sent": email_sent,
    }


@router.get("/api/device/release-status")
async def release_status(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    x_device_key: Optional[str] = Header(None),
):
    """Phone polls this. Applies the timed fallback when the deadline passed."""
    _verify_device_key(db, device_id, x_device_key)
    row = _settle_expired(db, device_id)
    if row is None:
        return {"status": "none", "device_id": device_id}
    return {
        "status": row["status"],
        "device_id": device_id,
        "expires_at": str(row["expires_at"]),
    }


def _page(title: str, body: str) -> HTMLResponse:
    return HTMLResponse(
        "<!doctype html><html><head><meta charset='utf-8'>"
        "<meta name='viewport' content='width=device-width,initial-scale=1'>"
        f"<title>{html.escape(title)}</title>"
        "<style>body{font-family:system-ui,sans-serif;margin:0;padding:32px 20px;"
        "background:#0f172a;color:#e2e8f0;}main{max-width:440px;margin:0 auto;}"
        "h1{font-size:22px;margin:0 0 12px;}p{line-height:1.5;color:#cbd5e1;}"
        "button{font-size:16px;padding:12px 20px;border-radius:8px;border:0;"
        "cursor:pointer;margin:8px 8px 0 0;}button.go{background:#16a34a;color:#fff;}"
        "button.no{background:#334155;color:#e2e8f0;}</style></head>"
        f"<body><main>{body}</main></body></html>",
        status_code=200,
    )


def _request_by_token(db: sqlite3.Connection, token: str):
    token_hash = hashlib.sha256(token.encode()).hexdigest()
    rows = db.execute("SELECT * FROM device_release_requests WHERE token_hash=?", (token_hash,)).fetchall()
    for row in rows:
        if hmac.compare_digest(row["token_hash"], token_hash):
            return row
    return None


@router.get("/api/device/release/{token}", response_class=HTMLResponse)
async def release_page(token: str, db: sqlite3.Connection = Depends(get_db)):
    """Owner-facing page opened from the email link."""
    row = _request_by_token(db, token)
    if row is None:
        return _page(
            "Link not valid", "<h1>Link not valid</h1><p>This release link is not valid or was already used.</p>"
        )
    device = db.execute("SELECT alias, model FROM devices WHERE id=?", (row["device_id"],)).fetchone()
    alias = (device["alias"] if device else None) or (device["model"] if device else None) or row["device_id"]
    status = row["status"]
    if status in ("released_owner", "released_auto"):
        return _page(
            "Already released", f"<h1>Released</h1><p>{html.escape(alias)} is no longer linked to your account.</p>"
        )
    if status == "denied":
        return _page("Already denied", f"<h1>Denied</h1><p>{html.escape(alias)} stays linked to your account.</p>")
    expires_at = _parse_ts(row["expires_at"])
    deadline = expires_at.strftime("%d %b %Y, %H:%M UTC") if expires_at else "in 72 hours"
    body = (
        f"<h1>Release {html.escape(alias)}?</h1>"
        f"<p>Phone: {html.escape(alias)} ({html.escape(row['device_id'])})</p>"
        "<p>Someone signed in on this phone and asked to move it to their own "
        "account. If that was you, approve. If not, deny — the phone stays "
        "linked to you.</p>"
        f"<p>If nobody answers, the phone releases itself on {html.escape(deadline)}.</p>"
        f"<form method='post' action='/api/device/release/{html.escape(token)}'>"
        "<button class='go' name='action' value='approve'>Approve release</button>"
        "<button class='no' name='action' value='deny'>Deny</button>"
        "</form>"
    )
    return _page(f"Release {alias}?", body)


@router.post("/api/device/release/{token}", response_class=HTMLResponse)
async def release_decision(
    token: str,
    action: str = Form(...),
    db: sqlite3.Connection = Depends(get_db),
):
    """Owner's Approve / Deny tap from the emailed page."""
    row = _request_by_token(db, token)
    if row is None:
        return _page(
            "Link not valid", "<h1>Link not valid</h1><p>This release link is not valid or was already used.</p>"
        )
    if row["status"] != "pending":
        return RedirectResponse(url=f"/api/device/release/{token}", status_code=303)

    device = db.execute("SELECT alias, model FROM devices WHERE id=?", (row["device_id"],)).fetchone()
    alias = (device["alias"] if device else None) or (device["model"] if device else None) or row["device_id"]

    if action == "approve":
        _release_device(db, row["device_id"], row["requester_user_id"], "released_owner")
        return _page("Released", f"<h1>Released</h1><p>{html.escape(alias)} is no longer linked to your account.</p>")

    db.execute(
        "UPDATE device_release_requests SET status='denied', decided_at=CURRENT_TIMESTAMP WHERE device_id=?",
        (row["device_id"],),
    )
    db.commit()
    log_audit("device_release_denied", actor=row["owner_id"] or "owner", details=f"Device: {row['device_id']}")
    return _page("Denied", f"<h1>Denied</h1><p>{html.escape(alias)} stays linked to your account.</p>")
