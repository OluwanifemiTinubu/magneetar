"""Magneetar Operator Console API

Self-hosted instances are run by one operator — the account behind the master
key. These endpoints give that operator the fleet-wide view the per-account
dashboard deliberately withholds:

- User and device totals, growth, and activity
- Alert volume and system health
- User and device listings (for support)
- Feature-flag and maintenance-mode control

There is no billing surface here: Magneetar is free software (AGPL-3.0) and
every account has the same capabilities. Only the device allowance is an
operator decision (``MT_MAX_DEVICES``).

Access control: operator endpoints accept dashboard JWTs (subject
``dashboard:<hash>``) and reject ordinary ``user:`` accounts, mirroring
``routes/metrics.py``.
"""

import logging
from datetime import datetime, timedelta, timezone
from typing import Optional

from auth import require_dashboard_auth, user_id_from_subject
from database import get_db_context, log_audit
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel

logger = logging.getLogger(__name__)
router = APIRouter(prefix="/admin", tags=["admin"])


def _require_operator(auth: str = Depends(require_dashboard_auth)) -> str:
    """Only the instance operator (dashboard JWT) may use the console.

    A dashboard JWT's subject is ``dashboard:<hash>``; a regular account's is
    ``user:<id>``. Anything that resolves to a real user id is refused, so a
    shared dashboard link or a user session cannot read fleet-wide data.
    """
    if user_id_from_subject(auth) is not None:
        raise HTTPException(status_code=403, detail="Operator access required")
    return auth


# ─── Overview Stats ─────────────────────────────────────────────────────────


def build_admin_stats() -> dict:
    """Collect the console's overview payload from the current database.

    Plain function (no FastAPI dependency) so the admin WebSocket can reuse the
    exact same numbers instead of duplicating the queries.
    """
    now = datetime.now(timezone.utc)
    today = now.date().isoformat()
    week_ago = (now - timedelta(days=7)).isoformat()
    day_ago = (now - timedelta(hours=24)).isoformat()
    hour_ago = (now - timedelta(hours=1)).isoformat()

    with get_db_context() as db:
        total_users = db.execute("SELECT COUNT(*) FROM users").fetchone()[0]
        new_users_today = db.execute("SELECT COUNT(*) FROM users WHERE created_at >= ?", (today,)).fetchone()[0]
        new_users_week = db.execute("SELECT COUNT(*) FROM users WHERE created_at >= ?", (week_ago,)).fetchone()[0]
        active_users = db.execute(
            "SELECT COUNT(DISTINCT owner_id) FROM devices WHERE last_seen >= ?",
            (day_ago,),
        ).fetchone()[0]

        total_devices = db.execute("SELECT COUNT(*) FROM devices").fetchone()[0]
        active_devices = db.execute("SELECT COUNT(*) FROM devices WHERE last_seen >= ?", (hour_ago,)).fetchone()[0]
        stolen_devices = db.execute("SELECT COUNT(*) FROM devices WHERE is_stolen = 1").fetchone()[0]

        alerts_today = db.execute("SELECT COUNT(*) FROM alerts WHERE sent_at >= ?", (today,)).fetchone()[0]
        alerts_week = db.execute("SELECT COUNT(*) FROM alerts WHERE sent_at >= ?", (week_ago,)).fetchone()[0]

    return {
        "users": {
            "total": total_users,
            "new_today": new_users_today,
            "new_this_week": new_users_week,
            "active_24h": active_users,
        },
        "devices": {
            "total": total_devices,
            "active_1h": active_devices,
            "stolen": stolen_devices,
        },
        "alerts": {
            "today": alerts_today,
            "this_week": alerts_week,
        },
    }


@router.get("/stats")
async def get_admin_stats(_: str = Depends(_require_operator)):
    """High-level fleet statistics for the operator console."""
    return build_admin_stats()


# ─── User Growth Chart ──────────────────────────────────────────────────────


@router.get("/user-growth")
async def get_user_growth(
    days: int = 30,
    _: str = Depends(_require_operator),
):
    """Daily signup counts for charting (``days`` is clamped to 1–365)."""
    days = max(1, min(days, 365))
    cutoff = (datetime.now(timezone.utc) - timedelta(days=days)).isoformat()

    with get_db_context() as db:
        rows = db.execute(
            """SELECT DATE(created_at) as day, COUNT(*) as count
               FROM users
               WHERE created_at >= ?
               GROUP BY day
               ORDER BY day""",
            (cutoff,),
        ).fetchall()

    return {
        "data": [{"date": r[0], "signups": r[1]} for r in rows],
        "period_days": days,
    }


# ─── System Health ──────────────────────────────────────────────────────────


@router.get("/health")
async def get_system_health(_: str = Depends(_require_operator)):
    """Operational health snapshot for the operator console."""
    cutoff = (datetime.now(timezone.utc) - timedelta(hours=24)).isoformat()

    with get_db_context() as db:
        errors_24h = db.execute("SELECT COUNT(*) FROM error_log WHERE timestamp >= ?", (cutoff,)).fetchone()[0]
        alerts_1h = db.execute(
            "SELECT COUNT(*) FROM alerts WHERE sent_at >= ?",
            ((datetime.now(timezone.utc) - timedelta(hours=1)).isoformat(),),
        ).fetchone()[0]
        try:
            row = db.execute("SELECT page_count * page_size FROM pragma_page_count(), pragma_page_size()").fetchone()
            db_size = row[0] or 0
        except Exception:
            # Postgres has no PRAGMA; use the built-in database size function.
            db_size = db.execute("SELECT pg_database_size(current_database())").fetchone()[0] or 0

    return {
        "errors_24h": errors_24h,
        "alerts_1h": alerts_1h,
        "database_size_mb": round(db_size / 1024 / 1024, 2),
        "status": "healthy" if errors_24h < 100 else "degraded",
    }


# ─── User List ──────────────────────────────────────────────────────────────


@router.get("/users")
async def list_users(
    page: int = 1,
    limit: int = 50,
    search: Optional[str] = None,
    _: str = Depends(_require_operator),
):
    """Paginated user listing with optional email/display-name search."""
    page = max(1, page)
    limit = max(1, min(limit, 200))
    offset = (page - 1) * limit

    with get_db_context() as db:
        if search:
            pattern = f"%{search}%"
            users = db.execute(
                """SELECT id, email, display_name, tier, created_at, last_login
                   FROM users
                   WHERE email LIKE ? OR display_name LIKE ?
                   ORDER BY created_at DESC
                   LIMIT ? OFFSET ?""",
                (pattern, pattern, limit, offset),
            ).fetchall()
            total = db.execute(
                "SELECT COUNT(*) FROM users WHERE email LIKE ? OR display_name LIKE ?",
                (pattern, pattern),
            ).fetchone()[0]
        else:
            users = db.execute(
                """SELECT id, email, display_name, tier, created_at, last_login
                   FROM users
                   ORDER BY created_at DESC
                   LIMIT ? OFFSET ?""",
                (limit, offset),
            ).fetchall()
            total = db.execute("SELECT COUNT(*) FROM users").fetchone()[0]

    return {
        "users": [
            {
                "id": r[0],
                "email": r[1],
                "display_name": r[2],
                "tier": r[3] or "free",
                "created_at": r[4],
                "last_login": r[5],
            }
            for r in users
        ],
        "total": total,
        "page": page,
        "limit": limit,
    }


# ─── Device List ────────────────────────────────────────────────────────────


@router.get("/devices")
async def list_devices(
    page: int = 1,
    limit: int = 50,
    status: Optional[str] = None,
    _: str = Depends(_require_operator),
):
    """Paginated device listing, optionally filtered to stolen devices."""
    page = max(1, page)
    limit = max(1, min(limit, 200))
    offset = (page - 1) * limit

    select = """SELECT d.id, d.alias, d.owner_id, d.is_stolen, d.waari_score,
                       d.last_seen, d.registered, u.email as owner_email
                FROM devices d
                LEFT JOIN users u ON d.owner_id = u.id"""

    with get_db_context() as db:
        if status == "stolen":
            devices = db.execute(
                select + " WHERE d.is_stolen = 1 ORDER BY d.last_seen DESC LIMIT ? OFFSET ?",
                (limit, offset),
            ).fetchall()
            total = db.execute("SELECT COUNT(*) FROM devices WHERE is_stolen = 1").fetchone()[0]
        else:
            devices = db.execute(
                select + " ORDER BY d.last_seen DESC LIMIT ? OFFSET ?",
                (limit, offset),
            ).fetchall()
            total = db.execute("SELECT COUNT(*) FROM devices").fetchone()[0]

    return {
        "devices": [
            {
                "id": r[0],
                "name": r[1],
                "owner_id": r[2],
                "is_stolen": bool(r[3]),
                "waari_score": r[4],
                "last_seen": r[5],
                "registered": r[6],
                "owner_email": r[7],
            }
            for r in devices
        ],
        "total": total,
        "page": page,
        "limit": limit,
    }


# ─── Feature Flags Management ──────────────────────────────────────────────


class FeatureFlagUpdate(BaseModel):
    """Request to toggle a feature flag."""

    flag_name: str
    enabled: bool


@router.get("/feature-flags")
async def get_feature_flags(_: str = Depends(_require_operator)):
    """Get all feature flags and their current state."""
    from feature_flags import flags

    return {"flags": flags.get_all()}


@router.post("/feature-flags")
async def update_feature_flag(
    req: FeatureFlagUpdate,
    auth: str = Depends(_require_operator),
):
    """Toggle a feature flag. Changes take effect within 5 seconds."""
    from feature_flags import flags

    flags.set_flag(req.flag_name, req.enabled)
    log_audit(
        action="feature_flag_toggled",
        actor=auth,
        details=f"{req.flag_name}={req.enabled}",
    )

    return {
        "status": "ok",
        "flag_name": req.flag_name,
        "enabled": req.enabled,
        "flags": flags.get_all(),
    }


@router.post("/maintenance")
async def toggle_maintenance_mode(auth: str = Depends(_require_operator)):
    """Toggle maintenance mode and return the new state."""
    from feature_flags import flags

    new_state = not flags.is_enabled("maintenance_mode")
    flags.set_flag("maintenance_mode", new_state)
    log_audit(
        action="maintenance_mode_toggled",
        actor=auth,
        details=f"maintenance_mode={new_state}",
    )

    return {
        "status": "ok",
        "maintenance_mode": new_state,
        "message": "Maintenance mode is now " + ("ON" if new_state else "OFF"),
    }
