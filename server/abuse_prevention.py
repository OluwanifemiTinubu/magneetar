"""Magneetar Abuse Prevention System.

Prevents misuse of tracking features for stalking/surveillance:

- Consent verification: a tracked device's owner explicitly approves sharing
- Anti-stalking detection: flags suspicious tracking patterns
- Visibility indicators: what the device owner is told about sharing
- Easy opt-out: revoke consent / leave a circle in one call
- Reporting mechanism: report unauthorized tracking

All functions take the caller's open SQLite connection (the rest of the
server uses ``database.get_db_context``; there is no async DB layer) and do
NOT commit — the route handler owns the transaction.

Compliance: NDPR, GDPR, anti-stalking best practices.
"""

import time
from dataclasses import dataclass, field
from datetime import datetime, timezone
from typing import Optional


def _now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()


@dataclass
class TrackingConsent:
    """Records explicit consent for location tracking."""

    device_id: str
    grantee_user_id: str  # Who is allowed to see the location
    grantor_user_id: str  # Device owner granting it
    consent_given: bool
    consent_timestamp: datetime
    consent_method: str  # "circle_join", "explicit_grant", "device_link"
    revoked: bool = False
    revocation_timestamp: Optional[datetime] = None
    revocation_method: Optional[str] = None  # "user_action", "auto_timeout", "report"


@dataclass
class StalkingPattern:
    """Detected suspicious tracking pattern."""

    pattern_type: str  # "one_to_many", "rapid_circle_join", "geofence_stalk"
    severity: str  # "low", "medium", "high", "critical"
    description: str
    involved_users: list[str] = field(default_factory=list)
    involved_devices: list[str] = field(default_factory=list)
    detected_at: datetime = field(default_factory=lambda: datetime.now(timezone.utc))
    evidence: dict = field(default_factory=dict)


class AbusePreventionEngine:
    """Detects and prevents tracking abuse patterns."""

    # Thresholds for anti-stalking detection
    MAX_TRACKED_DEVICES_PER_USER = 10  # Max devices one user can track
    MAX_TRACKERS_PER_DEVICE = 5  # Max users tracking one device
    RAPID_CIRCLE_JOIN_THRESHOLD = 5  # Circles joined in 1 hour
    GEOFENCE_STALK_THRESHOLD = 3  # Geofences near same location
    SUSPICIOUS_TRACKING_HOURS = 168  # 7 days of continuous tracking

    def verify_tracking_consent(
        self,
        db,
        device_id: str,
        grantee_user_id: str,
        grantor_user_id: str,
        consent_method: str = "explicit_grant",
    ) -> TrackingConsent:
        """Record explicit consent for tracking.

        One live consent row per (device, grantee): a re-grant after a revoke
        flips the existing row back on instead of stacking duplicates.
        """
        now = datetime.now(timezone.utc)
        existing = db.execute(
            """SELECT id FROM tracking_consents
               WHERE device_id=? AND grantee_user_id=?
               ORDER BY id DESC LIMIT 1""",
            (device_id, grantee_user_id),
        ).fetchone()

        if existing:
            db.execute(
                """UPDATE tracking_consents
                   SET consent_given=1, revoked=0, consent_timestamp=?,
                       consent_method=?, revocation_timestamp=NULL,
                       revocation_method=NULL, grantor_user_id=?
                   WHERE id=?""",
                (now.isoformat(), consent_method, grantor_user_id, existing["id"]),
            )
        else:
            db.execute(
                """INSERT INTO tracking_consents
                   (device_id, grantee_user_id, grantor_user_id,
                    consent_given, consent_timestamp, consent_method)
                   VALUES (?, ?, ?, 1, ?, ?)""",
                (device_id, grantee_user_id, grantor_user_id, now.isoformat(), consent_method),
            )

        return TrackingConsent(
            device_id=device_id,
            grantee_user_id=grantee_user_id,
            grantor_user_id=grantor_user_id,
            consent_given=True,
            consent_timestamp=now,
            consent_method=consent_method,
        )

    def revoke_tracking_consent(
        self,
        db,
        device_id: str,
        grantee_user_id: Optional[str] = None,
        revocation_method: str = "user_action",
    ) -> int:
        """Revoke consent for a device (all grantees when omitted).

        Also drops the device from any circle shared by the owner, so a naive
        client can't keep reading locations through a circle after an opt-out.
        Returns the number of consent rows revoked.
        """
        params: list = [_now_iso(), revocation_method, device_id]
        sql = (
            "UPDATE tracking_consents SET revoked=1, revocation_timestamp=?, "
            "revocation_method=? WHERE device_id=? AND revoked=0"
        )
        if grantee_user_id:
            sql += " AND grantee_user_id=?"
            params.append(grantee_user_id)
        cur = db.execute(sql, tuple(params))

        device = db.execute("SELECT owner_id FROM devices WHERE id=?", (device_id,)).fetchone()
        if device and device["owner_id"]:
            db.execute(
                "DELETE FROM circle_devices WHERE device_id=? AND shared_by=?",
                (device_id, device["owner_id"]),
            )

        return cur.rowcount if cur.rowcount and cur.rowcount > 0 else 0

    def check_tracking_allowed(self, db, device_id: str, requestor_user_id: str) -> bool:
        """True only when a live, unrevoked consent row exists for this pair."""
        row = db.execute(
            """SELECT consent_given, revoked FROM tracking_consents
               WHERE device_id=? AND grantee_user_id=?
               ORDER BY consent_timestamp DESC LIMIT 1""",
            (device_id, requestor_user_id),
        ).fetchone()
        if not row:
            return False
        return bool(row["consent_given"]) and not bool(row["revoked"])

    def detect_stalking_patterns(self, db, user_id: str) -> list[StalkingPattern]:
        """Analyze one user's tracking behavior for suspicious patterns."""
        patterns: list[StalkingPattern] = []

        tracked = db.execute(
            """SELECT COUNT(DISTINCT cd.device_id) AS cnt
               FROM circle_devices cd
               JOIN circles c ON cd.circle_id = c.id
               WHERE c.owner_id = ?""",
            (user_id,),
        ).fetchone()
        if tracked and tracked["cnt"] > self.MAX_TRACKED_DEVICES_PER_USER:
            patterns.append(
                StalkingPattern(
                    pattern_type="one_to_many",
                    severity="high",
                    description=(
                        f"User tracking {tracked['cnt']} devices " f"(limit: {self.MAX_TRACKED_DEVICES_PER_USER})"
                    ),
                    involved_users=[user_id],
                    evidence={"device_count": tracked["cnt"]},
                )
            )

        recent = db.execute(
            """SELECT COUNT(*) AS cnt FROM circle_members
               WHERE user_id=? AND joined_at > datetime('now', '-1 hour')""",
            (user_id,),
        ).fetchone()
        if recent and recent["cnt"] > self.RAPID_CIRCLE_JOIN_THRESHOLD:
            patterns.append(
                StalkingPattern(
                    pattern_type="rapid_circle_join",
                    severity="medium",
                    description=f"User joined {recent['cnt']} circles in 1 hour",
                    involved_users=[user_id],
                    evidence={"joins_in_hour": recent["cnt"]},
                )
            )

        long_tracking = db.execute(
            """SELECT COUNT(DISTINCT cd.device_id) AS cnt
               FROM circle_devices cd
               JOIN circles c ON cd.circle_id = c.id
               WHERE c.owner_id = ?
                 AND cd.created_at < datetime('now', '-7 days')""",
            (user_id,),
        ).fetchone()
        if long_tracking and long_tracking["cnt"] > 0:
            patterns.append(
                StalkingPattern(
                    pattern_type="long_term_tracking",
                    severity="low",
                    description=f"Tracking {long_tracking['cnt']} devices for >7 days without refresh",
                    involved_users=[user_id],
                    evidence={"devices_tracked_days": long_tracking["cnt"]},
                )
            )

        return patterns

    def generate_visibility_indicator(self, db, device_id: str) -> dict:
        """What the device owner is told about who can currently see it."""
        trackers = db.execute(
            """SELECT DISTINCT c.owner_id, c.name AS circle_name
               FROM circle_devices cd
               JOIN circles c ON cd.circle_id = c.id
               WHERE cd.device_id = ?""",
            (device_id,),
        ).fetchall()

        grantees = db.execute(
            """SELECT DISTINCT grantee_user_id
               FROM tracking_consents
               WHERE device_id=? AND revoked=0""",
            (device_id,),
        ).fetchall()

        count = len(trackers) + len(grantees)
        return {
            "device_id": device_id,
            "is_being_tracked": count > 0,
            "tracker_count": count,
            "trackers": [{"user_id": t["owner_id"], "circle_name": t["circle_name"]} for t in trackers],
            "consented_viewers": [g["grantee_user_id"] for g in grantees],
            "notification_message": (
                f"Magneetar is sharing your location with {count} viewer(s)"
                if count
                else "Your location is not being shared"
            ),
            "opt_out_available": True,
            "opt_out_url": "/api/consent/tracking/revoke",
        }

    def report_unauthorized_tracking(
        self,
        db,
        reporter_user_id: str,
        reported_user_id: str,
        reason: str,
        evidence: Optional[dict] = None,
    ) -> dict:
        """File an abuse report and act on high-severity ones immediately."""
        report_id = f"report_{int(time.time())}_{reporter_user_id[:8]}"
        auto_revoke = reason in ("stalking", "threat", "harassment")

        db.execute(
            """INSERT INTO abuse_reports
               (id, reporter_user_id, reported_user_id, reason,
                evidence, status, created_at)
               VALUES (?, ?, ?, ?, ?, 'pending', ?)""",
            (
                report_id,
                reporter_user_id,
                reported_user_id,
                reason,
                str(evidence or {}),
                _now_iso(),
            ),
        )

        if auto_revoke:
            # The reported user loses every consent they granted and their
            # circle memberships while the report is reviewed.
            db.execute(
                """UPDATE tracking_consents
                   SET revoked=1, revocation_timestamp=?, revocation_method='abuse_report'
                   WHERE grantor_user_id=? AND revoked=0""",
                (_now_iso(), reported_user_id),
            )
            db.execute("DELETE FROM circle_members WHERE user_id=?", (reported_user_id,))

        return {
            "report_id": report_id,
            "status": "submitted",
            "action_taken": "immediate_revoke" if auto_revoke else "under_review",
            "message": "Your report has been submitted. We take unauthorized tracking very seriously.",
        }
