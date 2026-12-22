"""
Device transfer tests.

A phone can change accounts: the current owner creates a short-lived transfer
code in the dashboard, then the person holding the phone (signed in to the new
account) enters the code on the phone. The phone must also present its device
key, so a leaked code alone cannot move a phone.
"""

import os
import sqlite3
import tempfile
from datetime import datetime, timedelta, timezone

import pytest
from fastapi.testclient import TestClient

# ── Test Environment Setup ───────────────────────────────────────────────────
_test_db_fd, test_db_path = tempfile.mkstemp(suffix=".db")
os.close(_test_db_fd)

os.environ["MT_API_KEY"] = "test-api-key-" + "a" * 32
os.environ["MT_JWT_SECRET"] = "test-jwt-secret-" + "b" * 64
os.environ["MT_ENCRYPTION_KEY"] = "e" * 64
os.environ["MT_DB_PATH"] = test_db_path

import config  # noqa: E402 (env set above)

config.settings.DB_PATH = test_db_path

import database  # noqa: E402

database.DB_PATH = test_db_path

from database import init_db  # noqa: E402

init_db(test_db_path)

from main import app  # noqa: E402
from tests.db_reset import reset_database  # noqa: E402

client = TestClient(app)

TEST_API_KEY = config.settings.API_KEY
PASSWORD = "StrongPass1"
DEVICE_ID = "mt-transfer01"
DEVICE_KEY = "devicekey-transfer01"


def register_user(email: str) -> str:
    resp = client.post(
        "/api/auth/register",
        json={"email": email, "password": PASSWORD, "display_name": "Transfer Test"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["token"]


def user_headers(token: str, device_key: str | None = None) -> dict:
    headers = {"Authorization": f"Bearer {token}"}
    if device_key:
        headers["x-device-key"] = device_key
    return headers


def register_device(owner_token: str) -> None:
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": DEVICE_ID,
            "fingerprint": f"fp-{DEVICE_ID}",
            "model": "Transfer Test Device",
            "os_version": "Android 14",
            "app_version": "1.0.0",
            "device_key": DEVICE_KEY,
        },
        headers={"x-api-key": TEST_API_KEY, "Authorization": f"Bearer {owner_token}"},
    )
    assert resp.status_code == 200, resp.text


def create_code(token: str, device_id: str = DEVICE_ID) -> str:
    resp = client.post(f"/api/dashboard/devices/{device_id}/transfer-code", headers=user_headers(token))
    assert resp.status_code == 200, resp.text
    return resp.json()["code"]


def redeem(token: str, code: str, device_key: str | None = DEVICE_KEY):
    headers = user_headers(token, device_key)
    return client.post(
        "/api/device/transfer",
        json={"device_id": DEVICE_ID, "code": code},
        headers=headers,
    )


def live_db_path() -> str:
    """The DB the running app uses.

    conftest.py may point the shared database module at another file during a
    full-suite run, so read the live attribute instead of the path this module
    set at import time.
    """
    return database.DB_PATH


def device_owner() -> str | None:
    conn = sqlite3.connect(live_db_path())
    conn.row_factory = sqlite3.Row
    try:
        row = conn.execute("SELECT owner_id FROM devices WHERE id=?", (DEVICE_ID,)).fetchone()
        return row["owner_id"] if row else None
    finally:
        conn.close()


def device_ids(token: str) -> list[str]:
    resp = client.get("/api/dashboard/devices", headers=user_headers(token))
    assert resp.status_code == 200, resp.text
    return [d["id"] for d in resp.json()["devices"]]


@pytest.fixture(autouse=True)
def reset_db_state():
    reset_database()
    import websocket_manager

    websocket_manager._device_owners.clear()
    websocket_manager._connection_owners.clear()
    websocket_manager._connection_device_ids.clear()
    yield


def teardown_module(module):
    try:
        os.remove(test_db_path)
    except OSError:
        pass


def test_owner_moves_device_to_new_account():
    owner = register_user("transfer-owner@example.com")
    new_owner = register_user("transfer-new@example.com")
    register_device(owner)
    assert DEVICE_ID in device_ids(owner)

    code = create_code(owner)
    assert len(code) == 6

    resp = redeem(new_owner, code)
    assert resp.status_code == 200, resp.text
    assert resp.json()["moved"] is True

    assert DEVICE_ID in device_ids(new_owner)
    assert DEVICE_ID not in device_ids(owner)


def test_wrong_code_keeps_owner():
    owner = register_user("transfer-owner2@example.com")
    new_owner = register_user("transfer-new2@example.com")
    register_device(owner)
    code = create_code(owner)
    wrong = "000000" if code != "000000" else "111111"

    resp = redeem(new_owner, wrong)
    assert resp.status_code == 400
    assert "Wrong transfer code" in resp.json()["detail"]
    assert device_owner() != new_owner


def test_code_is_single_use():
    owner = register_user("transfer-owner3@example.com")
    new_owner = register_user("transfer-new3@example.com")
    register_device(owner)
    code = create_code(owner)

    assert redeem(new_owner, code).status_code == 200
    second = redeem(new_owner, code)
    assert second.status_code == 400
    assert "No transfer code" in second.json()["detail"]


def test_device_key_is_required():
    owner = register_user("transfer-owner4@example.com")
    new_owner = register_user("transfer-new4@example.com")
    register_device(owner)
    code = create_code(owner)

    missing = redeem(new_owner, code, device_key=None)
    assert missing.status_code == 403

    wrong = redeem(new_owner, code, device_key="not-the-key")
    assert wrong.status_code == 403
    assert "does not match" in wrong.json()["detail"]
    assert device_owner() != new_owner


def test_expired_code_is_rejected():
    owner = register_user("transfer-owner5@example.com")
    new_owner = register_user("transfer-new5@example.com")
    register_device(owner)
    code = create_code(owner)

    past = (datetime.now(timezone.utc) - timedelta(minutes=1)).isoformat()
    conn = sqlite3.connect(live_db_path())
    try:
        conn.execute("UPDATE device_transfer_codes SET expires_at=? WHERE device_id=?", (past, DEVICE_ID))
        conn.commit()
    finally:
        conn.close()

    resp = redeem(new_owner, code)
    assert resp.status_code == 400
    assert "expired" in resp.json()["detail"].lower()


def test_stranger_cannot_create_code():
    owner = register_user("transfer-owner6@example.com")
    stranger = register_user("transfer-stranger@example.com")
    register_device(owner)

    resp = client.post(f"/api/dashboard/devices/{DEVICE_ID}/transfer-code", headers=user_headers(stranger))
    assert resp.status_code in (403, 404)


def test_transfer_requires_signed_in_account():
    owner = register_user("transfer-owner7@example.com")
    register_device(owner)
    code = create_code(owner)

    resp = client.post(
        "/api/device/transfer",
        json={"device_id": DEVICE_ID, "code": code},
        headers={"x-api-key": TEST_API_KEY, "x-device-key": DEVICE_KEY},
    )
    assert resp.status_code in (401, 403)
