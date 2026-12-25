"""
Device release tests.

A phone still linked to an old account asks its owner to release it. The owner
answers from an emailed link, and the phone releases itself after the deadline
if nobody answers. The device key proves possession, exactly like transfer.
"""

import hashlib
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
DEVICE_ID = "mt-release01"
DEVICE_KEY = "devicekey-release01"


def register_user(email: str) -> str:
    resp = client.post(
        "/api/auth/register",
        json={"email": email, "password": PASSWORD, "display_name": "Release Test"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["token"]


def headers(token: str | None = None, device_key: str | None = None) -> dict:
    out = {}
    if token:
        out["Authorization"] = f"Bearer {token}"
    if device_key:
        out["x-device-key"] = device_key
    return out


def register_device(owner_token: str) -> None:
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": DEVICE_ID,
            "fingerprint": f"fp-{DEVICE_ID}",
            "model": "Release Test Device",
            "os_version": "Android 14",
            "app_version": "1.0.0",
            "device_key": DEVICE_KEY,
        },
        headers={"x-api-key": TEST_API_KEY, "Authorization": f"Bearer {owner_token}"},
    )
    assert resp.status_code == 200, resp.text


def live_db_path() -> str:
    return database.DB_PATH


def device_owner() -> str | None:
    conn = sqlite3.connect(live_db_path())
    conn.row_factory = sqlite3.Row
    try:
        row = conn.execute("SELECT owner_id FROM devices WHERE id=?", (DEVICE_ID,)).fetchone()
        return row["owner_id"] if row else None
    finally:
        conn.close()


def request_release(token: str, device_key: str | None = DEVICE_KEY):
    return client.post(
        "/api/device/release-request",
        json={"device_id": DEVICE_ID},
        headers=headers(token, device_key),
    )


def status_of(device_key: str | None = DEVICE_KEY):
    return client.get(
        f"/api/device/release-status?device_id={DEVICE_ID}",
        headers=headers(None, device_key),
    )


def request_row() -> dict:
    conn = sqlite3.connect(live_db_path())
    conn.row_factory = sqlite3.Row
    try:
        row = conn.execute("SELECT * FROM device_release_requests WHERE device_id=?", (DEVICE_ID,)).fetchone()
        return dict(row) if row else {}
    finally:
        conn.close()


def set_token(token: str) -> None:
    """Point the pending request at a token the test knows."""
    conn = sqlite3.connect(live_db_path())
    try:
        conn.execute(
            "UPDATE device_release_requests SET token_hash=? WHERE device_id=?",
            (hashlib.sha256(token.encode()).hexdigest(), DEVICE_ID),
        )
        conn.commit()
    finally:
        conn.close()


def expire_request(minutes_ago: int = 1) -> None:
    past = (datetime.now(timezone.utc) - timedelta(minutes=minutes_ago)).isoformat()
    conn = sqlite3.connect(live_db_path())
    try:
        conn.execute(
            "UPDATE device_release_requests SET expires_at=? WHERE device_id=?",
            (past, DEVICE_ID),
        )
        conn.commit()
    finally:
        conn.close()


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


def setup_phone_owned_by_old_account():
    old_token = register_user("release-old@example.com")
    new_token = register_user("release-new@example.com")
    register_device(old_token)
    return old_token, new_token


def test_request_moves_phone_to_signed_in_account():
    old_token, new_token = setup_phone_owned_by_old_account()
    token = "tok-approve-1"

    resp = request_release(new_token)
    assert resp.status_code == 200, resp.text
    body = resp.json()
    assert body["status"] == "pending"
    assert body["owner_email"] == "r•••@example.com"
    assert device_owner() != "usr-from-new"
    assert device_owner() is not None  # still the old owner until approval

    set_token(token)
    page = client.get(f"/api/device/release/{token}")
    assert page.status_code == 200
    assert "Approve release" in page.text

    decided = client.post(f"/api/device/release/{token}", data={"action": "approve"})
    assert decided.status_code == 200
    assert "Released" in decided.text

    new_owner = device_owner()
    conn = sqlite3.connect(live_db_path())
    conn.row_factory = sqlite3.Row
    try:
        row = conn.execute("SELECT id FROM users WHERE email=?", ("release-new@example.com",)).fetchone()
    finally:
        conn.close()
    assert new_owner == row["id"]
    assert request_row()["status"] == "released_owner"

    status = status_of()
    assert status.status_code == 200
    assert status.json()["status"] == "released_owner"


def test_denial_keeps_the_phone_linked():
    old_token, new_token = setup_phone_owned_by_old_account()
    original_owner = device_owner()
    token = "tok-deny-1"

    assert request_release(new_token).status_code == 200
    set_token(token)

    decided = client.post(f"/api/device/release/{token}", data={"action": "deny"})
    assert decided.status_code == 200
    assert "Denied" in decided.text
    assert device_owner() == original_owner
    assert request_row()["status"] == "denied"
    assert status_of().json()["status"] == "denied"


def test_timed_release_when_owner_never_answers():
    old_token, new_token = setup_phone_owned_by_old_account()
    assert request_release(new_token).status_code == 200
    assert request_row()["status"] == "pending"

    expire_request()

    status = status_of()
    assert status.status_code == 200
    assert status.json()["status"] == "released_auto"

    conn = sqlite3.connect(live_db_path())
    conn.row_factory = sqlite3.Row
    try:
        new_id = conn.execute("SELECT id FROM users WHERE email=?", ("release-new@example.com",)).fetchone()["id"]
    finally:
        conn.close()
    assert device_owner() == new_id


def test_request_requires_the_device_key():
    old_token, new_token = setup_phone_owned_by_old_account()
    resp = request_release(new_token, device_key=None)
    assert resp.status_code == 403


def test_request_on_unowned_phone_says_unowned():
    token = register_user("release-third@example.com")
    # Register with no account token: the phone exists but has no owner.
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": DEVICE_ID,
            "fingerprint": f"fp-{DEVICE_ID}",
            "model": "Release Test Device",
            "os_version": "Android 14",
            "app_version": "1.0.0",
            "device_key": DEVICE_KEY,
        },
        headers={"x-api-key": TEST_API_KEY},
    )
    assert resp.status_code == 200, resp.text
    assert device_owner() is None

    resp = request_release(token)
    assert resp.status_code == 200
    assert resp.json()["status"] == "unowned"


def test_second_request_reuses_the_pending_one():
    old_token, new_token = setup_phone_owned_by_old_account()
    first = request_release(new_token).json()
    second = request_release(new_token).json()
    assert second["status"] == "pending"
    assert second.get("reused") is True
    assert second["expires_at"] == first["expires_at"]


def test_used_link_is_not_valid_twice():
    old_token, new_token = setup_phone_owned_by_old_account()
    token = "tok-once-1"
    assert request_release(new_token).status_code == 200
    set_token(token)
    assert client.post(f"/api/device/release/{token}", data={"action": "approve"}).status_code == 200
    again = client.get(f"/api/device/release/{token}")
    assert again.status_code == 200
    assert "no longer linked" in again.text


def test_owner_can_still_transfer_with_code_after_denial():
    """The old code path stays available next to the new one."""
    old_token, new_token = setup_phone_owned_by_old_account()
    token = "tok-denied-2"
    assert request_release(new_token).status_code == 200
    set_token(token)
    client.post(f"/api/device/release/{token}", data={"action": "deny"})

    code = client.post(f"/api/dashboard/devices/{DEVICE_ID}/transfer-code", headers=headers(old_token))
    assert code.status_code == 200
    moved = client.post(
        "/api/device/transfer",
        json={"device_id": DEVICE_ID, "code": code.json()["code"]},
        headers=headers(new_token, DEVICE_KEY),
    )
    assert moved.status_code == 200, moved.text
    assert moved.json()["moved"] is True


def test_owner_can_approve_from_the_dashboard():
    """Email delivery is optional: the owner can approve without the link."""
    old_token, new_token = setup_phone_owned_by_old_account()
    assert request_release(new_token).status_code == 200

    seen = client.get(f"/api/dashboard/devices/{DEVICE_ID}/release-request", headers=headers(old_token))
    assert seen.status_code == 200
    assert seen.json()["status"] == "pending"
    assert seen.json()["requester_email"] == "release-new@example.com"

    approved = client.post(
        f"/api/dashboard/devices/{DEVICE_ID}/release-request",
        json={"action": "approve"},
        headers=headers(old_token),
    )
    assert approved.status_code == 200
    assert approved.json()["status"] == "released_owner"
    assert status_of().json()["status"] == "released_owner"

    again = client.post(
        f"/api/dashboard/devices/{DEVICE_ID}/release-request",
        json={"action": "deny"},
        headers=headers(old_token),
    )
    assert again.status_code in (400, 403, 404)
