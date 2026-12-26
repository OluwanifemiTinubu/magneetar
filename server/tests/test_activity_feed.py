"""Activity feed — one merged timeline for the app's Activity tab.

The tab used to read the alerts feed only. A healthy account has almost no
alert rows, so the tab looked empty and told the owner nothing. The merged
feed now answers one question: what happened to my phone? It joins alerts,
the commands the owner sent (with the honest result) and the evidence the
device uploaded, newest first.
"""

import base64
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
# Smallest valid PNG header + payload: the media store sniffs real bytes.
TINY_PNG = base64.b64encode(
    bytes.fromhex(
        "89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c4" "890000000a49444154789c6300010000050001"
    )
).decode("ascii")


@pytest.fixture(autouse=True)
def reset_db_state():
    reset_database()
    with get_db_context() as db:
        db.execute("DELETE FROM rate_limits")
        db.commit()
    yield


def register_user(email: str) -> str:
    resp = client.post(
        "/api/auth/register",
        json={"email": email, "password": PASSWORD, "display_name": "Activity User"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["token"]


def register_device(device_id: str, user_token: str) -> None:
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": device_id,
            "fingerprint": f"fp-{device_id}",
            "model": "Activity Test Device",
            "os_version": "Android 14",
            "app_version": "1.0.0",
            "device_key": f"devicekey-{device_id}",
        },
        headers={
            "Authorization": f"Bearer {user_token}",
            "x-api-key": config.settings.API_KEY,
        },
    )
    assert resp.status_code == 200, resp.text


def send_alert(device_id: str) -> None:
    """Duress beacon: a real alert row through the device path."""
    resp = client.post(
        "/api/device/duress",
        json={
            "device_id": device_id,
            "lat": 7.4844,
            "lng": 4.5612,
            "battery_percent": 42,
            "model": "Activity Test Device",
            "message": "DURESS: duress PIN entered",
        },
        headers={"x-device-key": f"devicekey-{device_id}"},
    )
    assert resp.status_code == 200, resp.text


def send_command(device_id: str, user_token: str, command: str = "lock") -> int:
    resp = client.post(
        "/api/dashboard/command",
        json={"device_id": device_id, "command": command, "params": ""},
        headers={"Authorization": f"Bearer {user_token}"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["command_id"]


def upload_photo(device_id: str) -> None:
    resp = client.post(
        "/api/device/media",
        json={
            "device_id": device_id,
            "type": "photo",
            "data_b64": TINY_PNG,
            "lat": 7.4844,
            "lng": 4.5612,
        },
        headers={"x-device-key": f"devicekey-{device_id}"},
    )
    assert resp.status_code == 200, resp.text


def activity(user_token: str, **params) -> list:
    resp = client.get(
        "/api/dashboard/activity",
        params=params,
        headers={"Authorization": f"Bearer {user_token}"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["activity"]


class TestActivityFeed:
    def test_merges_alerts_commands_and_evidence(self):
        token = register_user("feed-one@example.com")
        register_device("act-1", token)

        send_alert("act-1")
        send_command("act-1", token, "lock")
        upload_photo("act-1")

        events = activity(token)
        kinds = {e["kind"] for e in events}
        assert kinds == {"alert", "command", "capture"}, kinds

        # Newest first: every timestamp is ISO and never increases.
        stamps = [e["at"] for e in events]
        assert stamps == sorted(stamps, reverse=True)

        # Every event names its device, so the app can label it with no extra
        # lookup. alias is null until the owner names the device — the app
        # falls back to the device id then.
        for event in events:
            assert event["device_id"] == "act-1"
            assert "device_alias" in event

        command = next(e for e in events if e["kind"] == "command")
        assert command["event"] == "lock"
        assert command["status"] == "pending"

    def test_failed_command_carries_its_reason(self):
        """The owner must see why a command did not happen, not just that it
        was sent."""
        token = register_user("feed-two@example.com")
        register_device("act-2", token)
        command_id = send_command("act-2", token, "lock")

        with get_db_context() as db:
            db.execute(
                "UPDATE commands SET status='failed', failure_reason=? WHERE id=?",
                ("Screen lock NOT applied — Device Admin is not enabled.", command_id),
            )
            db.commit()

        command = next(e for e in activity(token) if e["kind"] == "command")
        assert command["status"] == "failed"
        assert "Device Admin" in command["message"]

    def test_other_accounts_do_not_see_the_events(self):
        owner = register_user("feed-owner@example.com")
        other = register_user("feed-other@example.com")
        register_device("act-3", owner)
        send_alert("act-3")

        assert activity(other) == []

    def test_limit_is_clamped(self):
        token = register_user("feed-limit@example.com")
        resp = client.get(
            "/api/dashboard/activity",
            params={"limit": 9999},
            headers={"Authorization": f"Bearer {token}"},
        )
        assert resp.status_code == 422
