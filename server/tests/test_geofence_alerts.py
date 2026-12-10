"""Geofence direction/alert tests.

Only safe-zone EXITS ever alerted, so a restricted zone (``is_safe_zone=False``)
— whose whole purpose is "tell me when the device goes in" — could never
notify, and its ``alert`` auto_action was inert. Restricted-zone entries now
fire a geofence_enter alert; safe-zone exits keep firing geofence_exit.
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

# Inside the zone (Lagos).
LAT, LNG = 6.5244, 3.3792
# ~1.1 km north of the centre — outside a 200 m zone.
OUT_LAT, OUT_LNG = 6.5344, 3.3792


@pytest.fixture(autouse=True)
def reset_db_state():
    reset_database()
    yield


def register_user(email: str) -> str:
    resp = client.post(
        "/api/auth/register",
        json={"email": email, "password": PASSWORD, "display_name": "Geo User"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["token"]


def register_device(device_id: str, user_token: str) -> str:
    device_key = f"devicekey-{device_id}"
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": device_id,
            "fingerprint": f"fp-{device_id}",
            "model": "Geofence Test Device",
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


def add_zone(device_id: str, *, name: str, safe: bool, last_inside=None) -> None:
    with get_db_context() as db:
        db.execute(
            """INSERT INTO geofences
               (device_id, name, center_lat, center_lng, radius_meters,
                is_safe_zone, active, last_inside)
               VALUES (?, ?, ?, ?, 200, ?, 1, ?)""",
            (device_id, name, LAT, LNG, 1 if safe else 0, last_inside),
        )
        db.commit()


def ping(device_key: str, device_id: str, lat: float, lng: float) -> None:
    resp = client.post(
        "/api/device/location",
        json={
            "device_id": device_id,
            "lat": lat,
            "lng": lng,
            "accuracy_horizontal": 5.0,
            "provider": "GPS",
        },
        headers={"x-device-key": device_key},
    )
    assert resp.status_code == 200, resp.text


def alerts_of_type(device_id: str, alert_type: str) -> int:
    with get_db_context() as db:
        return db.execute(
            "SELECT COUNT(*) FROM alerts WHERE device_id=? AND alert_type=?",
            (device_id, alert_type),
        ).fetchone()[0]


class TestGeofenceAlerts:
    def test_restricted_zone_entry_alerts(self):
        user = register_user("geo-restricted@example.com")
        key = register_device("geo-res", user)
        add_zone("geo-res", name="No-go", safe=False, last_inside=0)

        ping(key, "geo-res", LAT, LNG)

        first_count = alerts_of_type("geo-res", "geofence_enter")
        assert first_count >= 1  # one row per delivery channel
        # The transition is persisted, so the next inside ping is not a re-entry.
        ping(key, "geo-res", LAT, LNG)
        assert alerts_of_type("geo-res", "geofence_enter") == first_count

    def test_safe_zone_exit_still_alerts(self):
        user = register_user("geo-safe@example.com")
        key = register_device("geo-safe", user)
        add_zone("geo-safe", name="Home", safe=True, last_inside=1)

        ping(key, "geo-safe", OUT_LAT, OUT_LNG)

        assert alerts_of_type("geo-safe", "geofence_exit") >= 1

    def test_safe_zone_entry_does_not_alert(self):
        user = register_user("geo-safe-in@example.com")
        key = register_device("geo-safe-in", user)
        add_zone("geo-safe-in", name="Home", safe=True, last_inside=0)

        ping(key, "geo-safe-in", LAT, LNG)

        assert alerts_of_type("geo-safe-in", "geofence_enter") == 0
        assert alerts_of_type("geo-safe-in", "geofence_exit") == 0
