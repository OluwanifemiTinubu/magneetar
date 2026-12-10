"""Family/group circle tests.

Circles had no test coverage at all. These tests cover the happy path plus the
role rules the UI depends on: owner is admin, members can't manage each other,
devices can only be shared by an owner/admin, and the owner can't leave.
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

from database import init_db  # noqa: E402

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
        json={"email": email, "password": PASSWORD, "display_name": "Circle User"},
    )
    assert resp.status_code == 200, resp.text
    token = resp.json()["token"]
    me = client.get("/api/auth/me", headers={"Authorization": f"Bearer {token}"})
    return {"token": token, "id": me.json()["id"], "email": email}


def register_device(device_id: str, user_token: str) -> None:
    resp = client.post(
        "/api/device/register",
        json={
            "device_id": device_id,
            "fingerprint": f"fp-{device_id}",
            "model": "Circle Test Device",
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


def create_circle(token: str, name: str = "Family") -> dict:
    resp = client.post("/api/circles", json={"name": name}, headers=auth(token))
    assert resp.status_code == 200, resp.text
    return resp.json()


class TestCircles:
    def test_create_join_and_list(self):
        owner = register_user("circle-owner@example.com")
        member = register_user("circle-member@example.com")

        circle = create_circle(owner["token"])
        assert circle["role"] == "admin"
        assert len(circle["invite_code"]) == 6

        joined = client.post(
            "/api/circles/join",
            json={"invite_code": circle["invite_code"].lower()},
            headers=auth(member["token"]),
        )
        assert joined.status_code == 200, joined.text
        assert joined.json()["role"] == "member"

        # Re-joining is idempotent and reports the REAL role.
        again = client.post(
            "/api/circles/join",
            json={"invite_code": circle["invite_code"]},
            headers=auth(owner["token"]),
        )
        assert again.status_code == 200
        assert again.json()["role"] == "admin"

        listed = client.get("/api/circles", headers=auth(member["token"]))
        assert listed.status_code == 200
        assert [c["id"] for c in listed.json()["circles"]] == [circle["circle_id"]]

        detail = client.get(f"/api/circles/{circle['circle_id']}", headers=auth(member["token"]))
        assert detail.status_code == 200
        assert len(detail.json()["members"]) == 2

    def test_empty_name_is_rejected(self):
        owner = register_user("circle-empty@example.com")
        resp = client.post("/api/circles", json={"name": "   "}, headers=auth(owner["token"]))
        assert resp.status_code == 400

    def test_join_with_bad_code_is_404(self):
        user = register_user("circle-bad@example.com")
        resp = client.post("/api/circles/join", json={"invite_code": "ZZZZZZ"}, headers=auth(user["token"]))
        assert resp.status_code == 404

    def test_device_share_and_remove(self):
        owner = register_user("share-owner@example.com")
        member = register_user("share-member@example.com")
        register_device("circle-dev", owner["token"])
        circle = create_circle(owner["token"])
        client.post(
            "/api/circles/join",
            json={"invite_code": circle["invite_code"]},
            headers=auth(member["token"]),
        )

        shared = client.post(
            f"/api/circles/{circle['circle_id']}/devices",
            json={"device_id": "circle-dev"},
            headers=auth(owner["token"]),
        )
        assert shared.status_code == 200, shared.text

        # A plain member who doesn't own the device cannot share it.
        denied = client.post(
            f"/api/circles/{circle['circle_id']}/devices",
            json={"device_id": "circle-dev"},
            headers=auth(member["token"]),
        )
        assert denied.status_code == 403

        # Members cannot remove the owner's device.
        denied_remove = client.delete(
            f"/api/circles/{circle['circle_id']}/devices/circle-dev",
            headers=auth(member["token"]),
        )
        assert denied_remove.status_code == 403

        removed = client.delete(
            f"/api/circles/{circle['circle_id']}/devices/circle-dev",
            headers=auth(owner["token"]),
        )
        assert removed.status_code == 200

    def test_role_management_and_leave_rules(self):
        owner = register_user("role-owner@example.com")
        member = register_user("role-member@example.com")
        circle = create_circle(owner["token"])
        client.post(
            "/api/circles/join",
            json={"invite_code": circle["invite_code"]},
            headers=auth(member["token"]),
        )

        promoted = client.patch(
            f"/api/circles/{circle['circle_id']}/members/{member['id']}",
            json={"role": "admin"},
            headers=auth(owner["token"]),
        )
        assert promoted.status_code == 200, promoted.text
        assert promoted.json()["role"] == "admin"

        # The owner cannot be demoted.
        demote_owner = client.patch(
            f"/api/circles/{circle['circle_id']}/members/{owner['id']}",
            json={"role": "member"},
            headers=auth(owner["token"]),
        )
        assert demote_owner.status_code == 400

        # The owner cannot leave.
        leave_owner = client.post(f"/api/circles/{circle['circle_id']}/leave", headers=auth(owner["token"]))
        assert leave_owner.status_code == 400

        left = client.post(f"/api/circles/{circle['circle_id']}/leave", headers=auth(member["token"]))
        assert left.status_code == 200

        # Leaving twice is a clean 404, not a silent no-op.
        again = client.post(f"/api/circles/{circle['circle_id']}/leave", headers=auth(member["token"]))
        assert again.status_code == 404

    def test_only_owner_deletes_circle(self):
        owner = register_user("delete-owner@example.com")
        member = register_user("delete-member@example.com")
        circle = create_circle(owner["token"])
        client.post(
            "/api/circles/join",
            json={"invite_code": circle["invite_code"]},
            headers=auth(member["token"]),
        )

        assert client.delete(f"/api/circles/{circle['circle_id']}", headers=auth(member["token"])).status_code == 403
        assert client.delete(f"/api/circles/{circle['circle_id']}", headers=auth(owner["token"])).status_code == 200

    def test_refresh_invite_is_admin_only(self):
        owner = register_user("invite-owner@example.com")
        member = register_user("invite-member@example.com")
        circle = create_circle(owner["token"])
        client.post(
            "/api/circles/join",
            json={"invite_code": circle["invite_code"]},
            headers=auth(member["token"]),
        )

        denied = client.post(f"/api/circles/{circle['circle_id']}/refresh-invite", headers=auth(member["token"]))
        assert denied.status_code == 403

        refreshed = client.post(f"/api/circles/{circle['circle_id']}/refresh-invite", headers=auth(owner["token"]))
        assert refreshed.status_code == 200
        assert refreshed.json()["invite_code"] != circle["invite_code"]
