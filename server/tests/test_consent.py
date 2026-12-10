"""Consent & privacy API tests.

Every route in routes/consent.py previously imported a nonexistent
``decode_access_token`` and read a ``user_id`` JWT claim that does not exist,
so the entire privacy surface 500'd. These tests pin the repaired contract:
account sessions only, real consent rows, working export/erasure, and
operator-only anti-stalking checks.
"""

import os
import tempfile

import pytest
from fastapi.testclient import TestClient

_test_db_fd, test_db_path = tempfile.mkstemp(suffix=".db")
os.close(_test_db_fd)

os.environ["MT_API_KEY"] = "test-api-key-" + "a" * 32
os.environ["MT_JWT_SECRET"] = "test-jwt-secret-" + "b" * 64
os.environ["MT_ENCRYPTION_KEY"] = "e" * 64
os.environ["MT_DB_PATH"] = test_db_path

import config  # noqa: E402

config.settings.DB_PATH = test_db_path

import database  # noqa: E402

database.DB_PATH = test_db_path

from auth import create_dashboard_tokens  # noqa: E402
from database import get_db_context, init_db  # noqa: E402

init_db(test_db_path)

from main import app  # noqa: E402
from tests.db_reset import reset_database  # noqa: E402

client = TestClient(app)
PASSWORD = "StrongPass1"


@pytest.fixture(autouse=True)
def reset_db_state():
    reset_database()
    yield


def register_user(email: str) -> dict:
    resp = client.post(
        "/api/auth/register",
        json={"email": email, "password": PASSWORD, "display_name": "Consent User"},
    )
    assert resp.status_code == 200, resp.text
    token = resp.json()["token"]
    me = client.get("/api/auth/me", headers={"Authorization": f"Bearer {token}"})
    assert me.status_code == 200, me.text
    return {"token": token, "id": me.json()["id"], "email": email}


def register_device(device_id: str, user_token: str) -> None:
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": device_id,
            "fingerprint": f"fp-{device_id}",
            "model": "Consent Test Device",
            "os_version": "Android 14",
            "app_version": "1.1.0",
            "device_key": f"devicekey-{device_id}",
        },
        headers={
            "Authorization": f"Bearer {user_token}",
            "x-api-key": config.settings.API_KEY,
        },
    )
    assert resp.status_code == 200, resp.text


def auth(token: str) -> dict:
    return {"Authorization": f"Bearer {token}"}


def operator_headers() -> dict:
    tokens = create_dashboard_tokens(config.settings.API_KEY)
    return {"Authorization": f"Bearer {tokens['token']}"}


class TestTrackingConsent:
    def test_grant_revoke_and_status(self):
        owner = register_user("consent-owner@example.com")
        viewer = register_user("consent-viewer@example.com")
        register_device("consent-dev", owner["token"])

        grant = client.post(
            "/api/consent/tracking/grant",
            json={"device_id": "consent-dev", "grantee_user_id": viewer["id"]},
            headers=auth(owner["token"]),
        )
        assert grant.status_code == 200, grant.text
        assert grant.json()["status"] == "consent_granted"

        status = client.get("/api/consent/tracking/status/consent-dev", headers=auth(owner["token"]))
        assert status.status_code == 200, status.text
        body = status.json()
        assert viewer["id"] in body["consented_viewers"]
        assert body["is_being_tracked"] is True

        revoke = client.post(
            "/api/consent/tracking/revoke",
            json={"device_id": "consent-dev"},
            headers=auth(owner["token"]),
        )
        assert revoke.status_code == 200, revoke.text
        assert revoke.json()["consents_revoked"] == 1

        status = client.get("/api/consent/tracking/status/consent-dev", headers=auth(owner["token"]))
        assert status.json()["consented_viewers"] == []

    def test_grant_requires_own_device(self):
        owner = register_user("own-a@example.com")
        other = register_user("own-b@example.com")
        register_device("own-dev", owner["token"])

        resp = client.post(
            "/api/consent/tracking/grant",
            json={"device_id": "own-dev", "grantee_user_id": other["id"]},
            headers=auth(other["token"]),
        )
        assert resp.status_code == 403

    def test_unknown_grantee_is_404(self):
        owner = register_user("grantee-404@example.com")
        register_device("grantee-dev", owner["token"])
        resp = client.post(
            "/api/consent/tracking/grant",
            json={"device_id": "grantee-dev", "grantee_user_id": "no-such-user"},
            headers=auth(owner["token"]),
        )
        assert resp.status_code == 404

    def test_operator_session_is_rejected(self):
        resp = client.post(
            "/api/consent/tracking/revoke",
            json={"device_id": "anything"},
            headers=operator_headers(),
        )
        assert resp.status_code == 403


class TestPrivacyEndpoints:
    def test_privacy_consent_is_recorded(self):
        user = register_user("privacy@example.com")
        resp = client.post(
            "/api/consent/privacy",
            json={"consent_type": "location_tracking", "consent_given": True},
            headers=auth(user["token"]),
        )
        assert resp.status_code == 200, resp.text
        assert resp.json()["status"] == "recorded"

        with get_db_context() as db:
            row = db.execute(
                "SELECT consent_given FROM privacy_consents WHERE user_id=?",
                (user["id"],),
            ).fetchone()
        assert row is not None and row["consent_given"] == 1

    def test_privacy_consent_rejects_unknown_type(self):
        user = register_user("privacy-bad@example.com")
        resp = client.post(
            "/api/consent/privacy",
            json={"consent_type": "everything", "consent_given": True},
            headers=auth(user["token"]),
        )
        assert resp.status_code == 400

    def test_data_export_returns_the_account_data(self):
        user = register_user("export@example.com")
        register_device("export-dev", user["token"])

        resp = client.post("/api/consent/data-export", headers=auth(user["token"]))
        assert resp.status_code == 200, resp.text
        body = resp.json()
        assert body["status"] == "ready"
        assert body["export"]["user"]["email"] == "export@example.com"
        assert [d["id"] for d in body["export"]["devices"]] == ["export-dev"]

    def test_data_deletion_removes_the_account(self):
        user = register_user("erase@example.com")
        register_device("erase-dev", user["token"])

        resp = client.delete("/api/consent/data-deletion", headers=auth(user["token"]))
        assert resp.status_code == 200, resp.text
        assert resp.json()["status"] == "deleted"

        with get_db_context() as db:
            assert db.execute("SELECT 1 FROM users WHERE id=?", (user["id"],)).fetchone() is None
            assert db.execute("SELECT 1 FROM devices WHERE id='erase-dev'").fetchone() is None

    def test_data_deletion_also_purges_circles_and_consents(self):
        user = register_user("erase-full@example.com")
        viewer = register_user("erase-viewer@example.com")
        register_device("erase-full-dev", user["token"])

        with get_db_context() as db:
            db.execute(
                "INSERT INTO circles (id, name, owner_id, invite_code) VALUES ('c1','Family',?, 'CODE01')",
                (user["id"],),
            )
            db.execute(
                "INSERT INTO circle_members (id, circle_id, user_id, role) "
                "VALUES ('m1','c1',?, 'admin'), ('m2','c1',?, 'member')",
                (user["id"], viewer["id"]),
            )
            db.execute(
                "INSERT INTO tracking_consents (device_id, grantee_user_id, grantor_user_id) "
                "VALUES ('erase-full-dev', ?, ?)",
                (viewer["id"], user["id"]),
            )
            db.execute(
                "INSERT INTO privacy_consents (user_id, consent_type, consent_given) "
                "VALUES (?, 'privacy_policy', 1)",
                (user["id"],),
            )
            db.commit()

        resp = client.delete("/api/consent/data-deletion", headers=auth(user["token"]))
        assert resp.status_code == 200, resp.text

        with get_db_context() as db:
            assert db.execute("SELECT 1 FROM circles WHERE id='c1'").fetchone() is None
            assert db.execute("SELECT 1 FROM circle_members WHERE user_id=?", (viewer["id"],)).fetchone() is None
            assert (
                db.execute("SELECT 1 FROM tracking_consents WHERE grantor_user_id=?", (user["id"],)).fetchone() is None
            )
            assert db.execute("SELECT 1 FROM privacy_consents WHERE user_id=?", (user["id"],)).fetchone() is None


class TestAbuseReporting:
    def test_report_records_and_auto_revokes_high_severity(self):
        reporter = register_user("reporter@example.com")
        reported = register_user("reported@example.com")
        register_device("report-dev", reported["token"])

        resp = client.post(
            "/api/consent/report",
            json={"reported_user_id": reported["id"], "reason": "stalking"},
            headers=auth(reporter["token"]),
        )
        assert resp.status_code == 200, resp.text
        assert resp.json()["action_taken"] == "immediate_revoke"

        with get_db_context() as db:
            row = db.execute(
                "SELECT status FROM abuse_reports WHERE reported_user_id=?",
                (reported["id"],),
            ).fetchone()
        assert row is not None and row["status"] == "pending"

    def test_cannot_report_yourself(self):
        user = register_user("self-report@example.com")
        resp = client.post(
            "/api/consent/report",
            json={"reported_user_id": user["id"], "reason": "stalking"},
            headers=auth(user["token"]),
        )
        assert resp.status_code == 400

    def test_anti_stalking_is_operator_only(self):
        user = register_user("stalk-check@example.com")

        assert client.get(f"/api/consent/anti-stalking/{user['id']}", headers=auth(user["token"])).status_code == 403
        resp = client.get(f"/api/consent/anti-stalking/{user['id']}", headers=operator_headers())
        assert resp.status_code == 200, resp.text
        assert resp.json()["user_id"] == user["id"]
