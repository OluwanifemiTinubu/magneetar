"""Magneetar Consent & Privacy API Routes.

- Tracking consent grant / revoke / status (NDPR/GDPR)
- Abuse reporting + anti-stalking checks
- Privacy consent recording
- Data export (right to portability) and deletion (right to erasure)
- Per-device visibility ("who can see this device")

Every endpoint requires a real account session; operator (master-key) sessions
may only use the admin anti-stalking check. This module previously imported a
non-existent ``decode_access_token`` and read a ``user_id`` claim that JWTs do
not carry, so every route 500'd — auth now goes through the same
``require_dashboard_auth`` + ``user_id_from_subject`` contract as the rest of
the API.
"""

import sqlite3
import uuid
from datetime import datetime, timedelta, timezone
from typing import Optional

from abuse_prevention import AbusePreventionEngine
from auth import require_dashboard_auth, user_id_from_subject
from data_export import data_export_service
from database import get_db, get_db_context, log_audit
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel
from routes.dashboard_helpers import _assert_device_access

router = APIRouter(tags=["consent"])

VALID_REPORT_REASONS = ("stalking", "threat", "harassment", "unauthorized_tracking")
VALID_PRIVACY_TYPES = (
    "location_tracking",
    "evidence_capture",
    "data_processing",
    "privacy_policy",
    "terms_of_service",
)


class ConsentGrantRequest(BaseModel):
    device_id: str
    grantee_user_id: str
    consent_method: str = "explicit_grant"


class ConsentRevokeRequest(BaseModel):
    device_id: str


class AbuseReportRequest(BaseModel):
    reported_user_id: str
    reason: str  # "stalking", "threat", "harassment", "unauthorized_tracking"
    evidence: Optional[dict] = None


class PrivacyConsentRequest(BaseModel):
    consent_type: str
    consent_given: bool


# ── Auth helpers ───────────────────────────────────────────────────────────


def _require_user(auth: str = Depends(require_dashboard_auth)) -> str:
    """Consent belongs to a real account; operator sessions are rejected."""
    user_id = user_id_from_subject(auth)
    if user_id is None:
        raise HTTPException(status_code=403, detail="User account required")
    return user_id


def _require_operator(auth: str = Depends(require_dashboard_auth)) -> str:
    if user_id_from_subject(auth) is not None:
        raise HTTPException(status_code=403, detail="Operator access required")
    return auth


def _require_owned_device(db: sqlite3.Connection, device_id: str, user_id: str) -> None:
    row = db.execute("SELECT owner_id FROM devices WHERE id=?", (device_id,)).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="Device not found")
    if row["owner_id"] != user_id:
        raise HTTPException(status_code=403, detail="You can only manage your own devices")


# ── Tracking Consent Endpoints ─────────────────────────────────────────────


@router.post("/api/consent/tracking/grant")
async def grant_tracking_consent(
    body: ConsentGrantRequest,
    db: sqlite3.Connection = Depends(get_db),
    user_id: str = Depends(_require_user),
):
    """Grant a specific account consent to see this device."""
    _require_owned_device(db, body.device_id, user_id)

    if body.grantee_user_id == user_id:
        raise HTTPException(status_code=400, detail="You already own this device")

    grantee = db.execute("SELECT id FROM users WHERE id=?", (body.grantee_user_id,)).fetchone()
    if not grantee:
        raise HTTPException(status_code=404, detail="Grantee account not found")

    engine = AbusePreventionEngine()
    consent = engine.verify_tracking_consent(
        db,
        device_id=body.device_id,
        grantee_user_id=body.grantee_user_id,
        grantor_user_id=user_id,
        consent_method=body.consent_method,
    )
    db.commit()
    log_audit(
        "tracking_consent_granted",
        actor=user_id,
        details=f"Device: {body.device_id}, grantee: {body.grantee_user_id}",
    )

    return {
        "status": "consent_granted",
        "device_id": body.device_id,
        "grantee_user_id": body.grantee_user_id,
        "consent_timestamp": consent.consent_timestamp.isoformat(),
        "message": "Location sharing is now active. You can revoke this at any time.",
    }


@router.post("/api/consent/tracking/revoke")
async def revoke_tracking_consent(
    body: ConsentRevokeRequest,
    db: sqlite3.Connection = Depends(get_db),
    user_id: str = Depends(_require_user),
):
    """Revoke all location-sharing consent for this device (one-tap opt-out)."""
    _require_owned_device(db, body.device_id, user_id)

    engine = AbusePreventionEngine()
    revoked = engine.revoke_tracking_consent(db, body.device_id, revocation_method="user_action")
    db.commit()
    log_audit(
        "tracking_consent_revoked",
        actor=user_id,
        details=f"Device: {body.device_id}, consents revoked: {revoked}",
    )

    return {
        "status": "consent_revoked",
        "device_id": body.device_id,
        "consents_revoked": revoked,
        "message": "Location sharing has been stopped for this device.",
    }


@router.get("/api/consent/tracking/status/{device_id}")
async def get_tracking_consent_status(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Who can see this device, as shown to its owner or a viewer."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    return AbusePreventionEngine().generate_visibility_indicator(db, device_id)


# ── Abuse Reporting Endpoints ──────────────────────────────────────────────


@router.post("/api/consent/report")
async def report_abuse(
    body: AbuseReportRequest,
    db: sqlite3.Connection = Depends(get_db),
    reporter_user_id: str = Depends(_require_user),
):
    """Report suspected unauthorized tracking or abuse."""
    if reporter_user_id == body.reported_user_id:
        raise HTTPException(status_code=400, detail="Cannot report yourself")
    if body.reason not in VALID_REPORT_REASONS:
        raise HTTPException(
            status_code=400,
            detail=f"Invalid report reason. Must be one of: {list(VALID_REPORT_REASONS)}",
        )

    reported = db.execute("SELECT id FROM users WHERE id=?", (body.reported_user_id,)).fetchone()
    if not reported:
        raise HTTPException(status_code=404, detail="Reported account not found")

    result = AbusePreventionEngine().report_unauthorized_tracking(
        db,
        reporter_user_id=reporter_user_id,
        reported_user_id=body.reported_user_id,
        reason=body.reason,
        evidence=body.evidence,
    )
    db.commit()
    log_audit(
        "abuse_report_filed",
        actor=reporter_user_id,
        details=f"Report {result['report_id']} against {body.reported_user_id}: {body.reason}",
    )
    return result


@router.get("/api/consent/anti-stalking/{user_id}")
async def check_stalking_patterns(
    user_id: str,
    db: sqlite3.Connection = Depends(get_db),
    _: str = Depends(_require_operator),
):
    """Operator-only: inspect one account's tracking patterns."""
    patterns = AbusePreventionEngine().detect_stalking_patterns(db, user_id)
    return {
        "user_id": user_id,
        "patterns_detected": len(patterns),
        "patterns": [
            {
                "type": p.pattern_type,
                "severity": p.severity,
                "description": p.description,
                "detected_at": p.detected_at.isoformat(),
            }
            for p in patterns
        ],
    }


# ── Privacy Compliance Endpoints ──────────────────────────────────────────


@router.post("/api/consent/privacy")
async def record_privacy_consent(
    body: PrivacyConsentRequest,
    db: sqlite3.Connection = Depends(get_db),
    user_id: str = Depends(_require_user),
):
    """Record privacy consent (NDPR/GDPR compliance)."""
    if body.consent_type not in VALID_PRIVACY_TYPES:
        raise HTTPException(
            status_code=400,
            detail=f"Invalid consent type. Must be one of: {list(VALID_PRIVACY_TYPES)}",
        )

    now = datetime.now(timezone.utc).isoformat()
    db.execute(
        """INSERT INTO privacy_consents
           (user_id, consent_type, consent_given, consent_timestamp)
           VALUES (?, ?, ?, ?)""",
        (user_id, body.consent_type, body.consent_given, now),
    )
    db.commit()

    return {
        "status": "recorded",
        "consent_type": body.consent_type,
        "consent_given": body.consent_given,
        "timestamp": now,
        "message": "Consent recorded" if body.consent_given else "Consent withdrawn",
    }


@router.post("/api/consent/data-export")
async def request_data_export(user_id: str = Depends(_require_user)):
    """Return the account's complete data export (GDPR portability).

    Generated synchronously: the previous implementation only queued a
    ``pending`` row that no worker ever processed, so the promised download
    never existed. The export itself is the same payload the
    ``DataExportService`` builds (user, devices, decrypted locations,
    commands, alerts, ...).
    """
    export = data_export_service.export_user_data(user_id, "json")
    if export.get("error"):
        raise HTTPException(status_code=404, detail=export["error"])

    with get_db_context() as db:
        db.execute(
            """INSERT INTO data_export_requests (user_id, status, completed_at)
               VALUES (?, 'ready', ?)""",
            (user_id, datetime.now(timezone.utc).isoformat()),
        )
        db.commit()

    log_audit("data_export_generated", actor=user_id, details="GDPR export")

    return {
        "status": "ready",
        "export_id": uuid.uuid4().hex,
        "generated_at": datetime.now(timezone.utc).isoformat(),
        "export": export,
    }


@router.delete("/api/consent/data-deletion")
async def request_data_deletion(user_id: str = Depends(_require_user)):
    """Permanently delete the account and every owned device (right to erasure)."""
    result = data_export_service.delete_user_data(user_id, confirm=True)
    if result.get("error"):
        raise HTTPException(status_code=400, detail=result["error"])

    log_audit("data_deletion_requested", actor=user_id, details="GDPR erasure")

    return {
        "status": "deleted",
        "message": "Your account and all associated data have been permanently deleted.",
        "deletion_date": (datetime.now(timezone.utc) + timedelta(days=0)).isoformat(),
        "deleted": result.get("deleted", {}),
    }


@router.get("/api/consent/visibility/{device_id}")
async def get_device_visibility(
    device_id: str,
    db: sqlite3.Connection = Depends(get_db),
    auth: str = Depends(require_dashboard_auth),
):
    """Visibility information for a tracked device (shown to its viewers)."""
    _assert_device_access(db, device_id, auth, min_role="viewer")
    return AbusePreventionEngine().generate_visibility_indicator(db, device_id)
