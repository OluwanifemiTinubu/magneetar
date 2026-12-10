"""Duress beacon + aggregate alert history.

The app's duress PIN posted to a nonexistent dashboard endpoint, so the silent
emergency signal was silently dropped. The beacon is now device-authenticated
(it must work while locked), always-delivered, deduped, and visible in the
owner's merged alert feed.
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


def register_user(email: str) -> str:
    resp = client.post(
        "/api/auth/register",
        json={"email": email, "password": PASSWORD, "display_name": "Duress User"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["token"]


def register_device(device_id: str, user_token: str, device_key: str) -> None:
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": device_id,
            "fingerprint": f"fp-{device_id}",
            "model": "Duress Test Device",
            "os_version": "Android 14",
            "app_version": "1.1.0",
            "device_key": device_key,
        },
        headers={
            "Authorization": f"Bearer {user_token}",
            "x-api-key": config.settings.API_KEY,
        },
    )
    assert resp.status_code == 200, resp.text


def send_beacon(device_id: str, device_key: str, **overrides):
    body = {
        "device_id": device_id,
        "lat": 7.4844,
        "lng": 4.5612,
        "battery_percent": 42,
        "model": "Duress Test Device",
        "message": "DURESS: duress PIN entered",
    }
    body.update(overrides)
    return client.post("/api/device/duress", json=body, headers={"x-device-key": device_key})


class TestDuressBeacon:
    def test_beacon_records_a_critical_alert(self):
        token = register_user("duress@example.com")
        register_device("dur-1", token, "devicekey-dur-1")

        resp = send_beacon("dur-1", "devicekey-dur-1")
        assert resp.status_code == 200, resp.text
        assert resp.json()["duplicate"] is False

        with get_db_context() as db:
            row = db.execute(
                "SELECT alert_type, channel, delivered FROM alerts "
                "WHERE device_id='dur-1' AND alert_type='duress' AND channel='dashboard'"
            ).fetchone()
        assert row is not None
        assert row["delivered"] == 1

    def test_sos_kind_is_recorded_as_sos_not_duress(self):
        """The panic button and the duress PIN share one endpoint; the owner
        must see which one actually happened."""
        token = register_user("sos@example.com")
        register_device("sos-1", token, "devicekey-sos-1")

        resp = send_beacon("sos-1", "devicekey-sos-1", kind="sos", message=None)
        assert resp.status_code == 200, resp.text
        assert resp.json()["duplicate"] is False

        with get_db_context() as db:
            sos = db.execute(
                "SELECT message FROM alerts WHERE device_id='sos-1' " "AND alert_type='sos' AND channel='dashboard'"
            ).fetchone()
            duress = db.execute(
                "SELECT COUNT(*) FROM alerts WHERE device_id='sos-1' AND alert_type='duress'"
            ).fetchone()[0]
        assert sos is not None
        assert sos["message"].startswith("SOS:")
        assert duress == 0

    def test_unknown_kind_is_rejected(self):
        token = register_user("badkind@example.com")
        register_device("sos-2", token, "devicekey-sos-2")

        resp = send_beacon("sos-2", "devicekey-sos-2", kind="panic")
        assert resp.status_code == 422

    def test_beacon_is_deduped_within_a_minute(self):
        token = register_user("dedupe@example.com")
        register_device("dur-2", token, "devicekey-dur-2")

        first = send_beacon("dur-2", "devicekey-dur-2")
        second = send_beacon("dur-2", "devicekey-dur-2")
        assert first.json()["duplicate"] is False
        assert second.status_code == 200
        assert second.json()["duplicate"] is True

        with get_db_context() as db:
            count = db.execute(
                "SELECT COUNT(*) FROM alerts WHERE device_id='dur-2' " "AND alert_type='duress' AND channel='dashboard'"
            ).fetchone()[0]
        assert count == 1

    def test_beacon_works_without_coordinates(self):
        token = register_user("noloc@example.com")
        register_device("dur-3", token, "devicekey-dur-3")

        resp = send_beacon("dur-3", "devicekey-dur-3", lat=None, lng=None)
        assert resp.status_code == 200, resp.text

    def test_beacon_requires_device_auth(self):
        resp = client.post("/api/device/duress", json={"device_id": "dur-x"})
        assert resp.status_code == 401

    def test_beacon_rejects_device_id_mismatch(self):
        token = register_user("mismatch@example.com")
        register_device("dur-4", token, "devicekey-dur-4")
        register_device("dur-5", token, "devicekey-dur-5")

        resp = send_beacon("dur-5", "devicekey-dur-4")
        assert resp.status_code == 403

    def test_unknown_device_key_is_rejected(self):
        resp = send_beacon("dur-6", "not-a-real-device-key")
        assert resp.status_code == 401


class TestAggregateAlertFeed:
    def test_owner_sees_merged_alerts(self):
        token = register_user("feed@example.com")
        register_device("feed-1", token, "devicekey-feed-1")
        register_device("feed-2", token, "devicekey-feed-2")

        assert send_beacon("feed-1", "devicekey-feed-1").status_code == 200
        assert send_beacon("feed-2", "devicekey-feed-2").status_code == 200

        resp = client.get("/api/dashboard/alerts", headers={"Authorization": f"Bearer {token}"})
        assert resp.status_code == 200, resp.text
        ids = {a["device_id"] for a in resp.json()["alerts"]}
        assert {"feed-1", "feed-2"} <= ids

    def test_one_incident_appears_once_not_once_per_channel(self):
        """send_all() writes a row per channel; the feed must show one incident."""
        token = register_user("feed-dedupe@example.com")
        register_device("feed-4", token, "devicekey-feed-4")
        assert send_beacon("feed-4", "devicekey-feed-4").status_code == 200

        resp = client.get("/api/dashboard/alerts", headers={"Authorization": f"Bearer {token}"})
        assert resp.status_code == 200, resp.text
        duress = [a for a in resp.json()["alerts"] if a["device_id"] == "feed-4" and a["alert_type"] == "duress"]
        assert len(duress) == 1, f"expected one incident, got {len(duress)}"

    def test_other_accounts_do_not_see_the_alerts(self):
        owner = register_user("feed-owner@example.com")
        other = register_user("feed-other@example.com")
        register_device("feed-3", owner, "devicekey-feed-3")
        assert send_beacon("feed-3", "devicekey-feed-3").status_code == 200

        resp = client.get("/api/dashboard/alerts", headers={"Authorization": f"Bearer {other}"})
        assert resp.status_code == 200
        assert resp.json()["alerts"] == []

    def test_limit_is_clamped(self):
        token = register_user("clamp@example.com")
        resp = client.get(
            "/api/dashboard/alerts",
            params={"limit": 9999},
            headers={"Authorization": f"Bearer {token}"},
        )
        assert resp.status_code == 422
