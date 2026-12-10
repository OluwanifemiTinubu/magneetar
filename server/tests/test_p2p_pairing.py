"""P2P device pairing tests.

The Android pairing screen has always called /api/p2p/pair/*; before these
routes existed the screen could not succeed. These tests pin the contract the
client expects: 8-char single-use code, 15-minute expiry, same-owner devices
only, and a 64-hex shared secret returned to both devices.
"""

import os
import tempfile
from datetime import datetime, timedelta, timezone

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
        json={"email": email, "password": PASSWORD, "display_name": "P2P User"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["token"]


def register_device(device_id: str, user_token: str) -> None:
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": device_id,
            "fingerprint": f"fp-{device_id}",
            "model": "P2P Test Device",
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


def initiate(token: str, device_id: str) -> dict:
    resp = client.post("/api/p2p/pair/initiate", json={"device_id": device_id}, headers=auth(token))
    assert resp.status_code == 200, resp.text
    return resp.json()


class TestP2PPairing:
    def test_two_owned_devices_pair_and_share_a_secret(self):
        token = register_user("pair@example.com")
        register_device("p2p-a", token)
        register_device("p2p-b", token)

        started = initiate(token, "p2p-a")
        assert len(started["pair_code"]) == 8
        assert started["expires_in_s"] == 15 * 60

        confirmed = client.post(
            "/api/p2p/pair/confirm",
            json={"device_id": "p2p-b", "pair_code": started["pair_code"].lower()},
            headers=auth(token),
        )
        assert confirmed.status_code == 200, confirmed.text
        body = confirmed.json()
        assert body["pair_id"] == started["pair_id"]
        assert body["device_a"] == "p2p-a"
        assert body["device_b"] == "p2p-b"
        assert len(body["pair_secret"]) == 64

        for device in ("p2p-a", "p2p-b"):
            status = client.get("/api/p2p/pair/status", params={"device_id": device}, headers=auth(token))
            assert status.status_code == 200, status.text
            pairings = status.json()["pairings"]
            assert len(pairings) == 1
            assert pairings[0]["pair_id"] == started["pair_id"]
            assert pairings[0]["pair_secret"] == body["pair_secret"]

    def test_code_is_single_use(self):
        token = register_user("single-use@example.com")
        register_device("p2p-a", token)
        register_device("p2p-b", token)
        register_device("p2p-c", token)

        started = initiate(token, "p2p-a")
        first = client.post(
            "/api/p2p/pair/confirm",
            json={"device_id": "p2p-b", "pair_code": started["pair_code"]},
            headers=auth(token),
        )
        assert first.status_code == 200

        second = client.post(
            "/api/p2p/pair/confirm",
            json={"device_id": "p2p-c", "pair_code": started["pair_code"]},
            headers=auth(token),
        )
        assert second.status_code == 403

    def test_cannot_pair_a_device_with_itself(self):
        token = register_user("self@example.com")
        register_device("p2p-a", token)
        started = initiate(token, "p2p-a")

        resp = client.post(
            "/api/p2p/pair/confirm",
            json={"device_id": "p2p-a", "pair_code": started["pair_code"]},
            headers=auth(token),
        )
        assert resp.status_code == 400

    def test_code_cannot_be_used_by_another_account(self):
        owner = register_user("owner@example.com")
        attacker = register_user("attacker@example.com")
        register_device("p2p-a", owner)
        register_device("p2p-b", owner)
        register_device("p2p-x", attacker)

        started = initiate(owner, "p2p-a")
        resp = client.post(
            "/api/p2p/pair/confirm",
            json={"device_id": "p2p-x", "pair_code": started["pair_code"]},
            headers=auth(attacker),
        )
        assert resp.status_code == 403

    def test_input_files_must_be_owned(self):
        owner = register_user("owner2@example.com")
        other = register_user("other2@example.com")
        register_device("p2p-owned", owner)
        register_device("p2p-other", other)

        resp = client.post("/api/p2p/pair/initiate", json={"device_id": "p2p-owned"}, headers=auth(other))
        assert resp.status_code == 403

    def test_expired_code_is_rejected(self):
        token = register_user("expired@example.com")
        register_device("p2p-a", token)
        register_device("p2p-b", token)
        started = initiate(token, "p2p-a")

        past = (datetime.now(timezone.utc) - timedelta(minutes=1)).isoformat()
        with get_db_context() as db:
            db.execute("UPDATE p2p_pairings SET pair_code_expires=? WHERE id=?", (past, started["pair_id"]))
            db.commit()

        resp = client.post(
            "/api/p2p/pair/confirm",
            json={"device_id": "p2p-b", "pair_code": started["pair_code"]},
            headers=auth(token),
        )
        assert resp.status_code == 403

    def test_requires_a_user_session(self):
        assert client.post("/api/p2p/pair/initiate", json={"device_id": "p2p-a"}).status_code == 401
