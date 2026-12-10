"""BLE mesh / offline recovery tests.

The sighting INSERT wrote hop_count/relayed columns that mesh_sightings did
not have (503/500 on every guardian report), the endpoint resolved beacons by
device id even though phones only send the token, the sightings query compared
the raw ``user:`` subject to an owner id (403 for owners), and
/api/device/recovery/beacon called a generator dependency directly (500 on
every broadcaster poll). These tests pin the repaired flow.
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


def register_user(email: str) -> dict:
    resp = client.post(
        "/api/auth/register",
        json={"email": email, "password": PASSWORD, "display_name": "Mesh User"},
    )
    assert resp.status_code == 200, resp.text
    token = resp.json()["token"]
    me = client.get("/api/auth/me", headers={"Authorization": f"Bearer {token}"})
    return {"token": token, "id": me.json()["id"]}


def register_device(device_id: str, user_token: str) -> str:
    device_key = f"devicekey-{device_id}"
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": device_id,
            "fingerprint": f"fp-{device_id}",
            "model": "Mesh Test Device",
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
    return device_key


def register_beacon(device_id: str, device_key: str, token: str = "abc123beacon") -> None:
    resp = client.post(
        "/api/mesh/beacon/register",
        json={"device_id": device_id, "beacon_token": token},
        headers={"x-device-key": device_key},
    )
    assert resp.status_code == 200, resp.text


class TestMeshSightings:
    def test_token_only_sighting_is_stored(self):
        owner = register_user("mesh-owner@example.com")
        register_device("mesh-stolen", owner["token"])
        stolen_key = "devicekey-mesh-stolen"
        finder_owner = register_user("mesh-finder@example.com")
        finder_key = register_device("mesh-finder", finder_owner["token"])
        register_beacon("mesh-stolen", stolen_key, "tok123")

        resp = client.post(
            "/api/mesh/sighting",
            json={"beacon_token": "tok123", "lat": 6.52, "lng": 3.37, "hop_count": 2, "relayed": True},
            headers={"x-device-key": finder_key},
        )
        assert resp.status_code == 200, resp.text
        assert resp.json()["message"] == "Sighting recorded"

        with get_db_context() as db:
            row = db.execute("SELECT * FROM mesh_sightings WHERE beacon_device_id='mesh-stolen'").fetchone()
            loc = db.execute(
                "SELECT provider FROM locations WHERE device_id='mesh-stolen' " "ORDER BY id DESC LIMIT 1"
            ).fetchone()
        assert row is not None
        assert row["hop_count"] == 2 and row["relayed"] == 1
        assert loc is not None and loc["provider"] == "BLE_MESH"

    def test_sighting_is_deduped_per_finder(self):
        owner = register_user("mesh-owner2@example.com")
        register_device("mesh-stolen2", owner["token"])
        register_beacon("mesh-stolen2", "devicekey-mesh-stolen2", "tok456")
        finder_owner = register_user("mesh-finder2@example.com")
        finder_key = register_device("mesh-finder2", finder_owner["token"])

        first = client.post(
            "/api/mesh/sighting",
            json={"beacon_token": "tok456", "lat": 6.52, "lng": 3.37},
            headers={"x-device-key": finder_key},
        )
        second = client.post(
            "/api/mesh/sighting",
            json={"beacon_token": "tok456", "lat": 6.53, "lng": 3.38},
            headers={"x-device-key": finder_key},
        )
        assert first.status_code == 200
        assert second.status_code == 200
        assert "already reported" in second.json()["message"]

    def test_wrong_token_is_rejected(self):
        owner = register_user("mesh-owner3@example.com")
        register_device("mesh-stolen3", owner["token"])
        register_beacon("mesh-stolen3", "devicekey-mesh-stolen3", "correct")
        finder_owner = register_user("mesh-finder3@example.com")
        finder_key = register_device("mesh-finder3", finder_owner["token"])

        resp = client.post(
            "/api/mesh/sighting",
            json={"beacon_token": "wrong", "lat": 6.52, "lng": 3.37},
            headers={"x-device-key": finder_key},
        )
        assert resp.status_code == 404

    def test_owner_can_query_sightings(self):
        owner = register_user("mesh-owner4@example.com")
        register_device("mesh-stolen4", owner["token"])
        register_beacon("mesh-stolen4", "devicekey-mesh-stolen4", "tok789")
        finder_owner = register_user("mesh-finder4@example.com")
        finder_key = register_device("mesh-finder4", finder_owner["token"])
        client.post(
            "/api/mesh/sighting",
            json={"beacon_token": "tok789", "lat": 6.52, "lng": 3.37},
            headers={"x-device-key": finder_key},
        )

        resp = client.get(
            "/api/mesh/sightings/mesh-stolen4",
            headers={"Authorization": f"Bearer {owner['token']}"},
        )
        assert resp.status_code == 200, resp.text
        assert len(resp.json()["sightings"]) == 1

        stranger = register_user("mesh-stranger@example.com")
        denied = client.get(
            "/api/mesh/sightings/mesh-stolen4",
            headers={"Authorization": f"Bearer {stranger['token']}"},
        )
        assert denied.status_code == 403

    def test_recovery_alias_accepts_user_auth(self):
        owner = register_user("mesh-owner5@example.com")
        register_device("mesh-stolen5", owner["token"])
        register_beacon("mesh-stolen5", "devicekey-mesh-stolen5", "tokrecovery")
        guardian = register_user("mesh-guardian@example.com")
        register_device("mesh-guardian-dev", guardian["token"])

        resp = client.post(
            "/api/recovery/sightings",
            json={"beacon_token": "tokrecovery", "lat": 7.48, "lng": 4.56},
            headers={"Authorization": f"Bearer {guardian['token']}"},
        )
        assert resp.status_code == 200, resp.text
        assert resp.json()["message"] == "Sighting recorded"

    def test_recovery_request_sighting_is_mirrored(self):
        owner = register_user("mesh-owner6@example.com")
        register_device("mesh-stolen6", owner["token"])
        register_beacon("mesh-stolen6", "devicekey-mesh-stolen6", "tokmirror")
        guardian = register_user("mesh-guardian6@example.com")
        register_device("mesh-guardian6", guardian["token"])

        with get_db_context() as db:
            db.execute(
                "INSERT INTO recovery_requests (id, device_id, owner_id, status, beacon_token) "
                "VALUES ('req-1', 'mesh-stolen6', ?, 'active', 'tokmirror')",
                (owner["id"],),
            )
            db.commit()

        resp = client.post(
            "/api/mesh/sighting",
            json={"beacon_token": "tokmirror", "lat": 7.48, "lng": 4.56},
            headers={"x-device-key": "devicekey-mesh-guardian6"},
        )
        assert resp.status_code == 200, resp.text

        with get_db_context() as db:
            row = db.execute("SELECT guardian_id FROM recovery_sightings WHERE request_id='req-1'").fetchone()
        assert row is not None and row["guardian_id"] == "mesh-guardian6"


class TestRecoveryBeacon:
    def test_beacon_token_is_returned_to_its_device(self):
        owner = register_user("beacon-owner@example.com")
        register_device("beacon-dev", owner["token"])
        register_beacon("beacon-dev", "devicekey-beacon-dev", "beacontok")

        resp = client.get("/api/device/recovery/beacon", headers={"x-device-key": "devicekey-beacon-dev"})
        assert resp.status_code == 200, resp.text
        assert resp.json()["beacon_token"] == "beacontok"

    def test_no_beacon_returns_null(self):
        owner = register_user("beacon-none@example.com")
        register_device("beacon-none", owner["token"])

        resp = client.get("/api/device/recovery/beacon", headers={"x-device-key": "devicekey-beacon-none"})
        assert resp.status_code == 200, resp.text
        assert resp.json()["beacon_token"] is None
