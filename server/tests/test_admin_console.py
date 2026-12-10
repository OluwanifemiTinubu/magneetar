"""Operator console tests.

The console used to be dead code: its router was never registered and its
queries referenced billing columns (subscription_plan/status) and tables
(theft_reports/bounties) that no longer exist, so ``/ws/admin`` crashed after
connecting. These tests pin the de-monetized, schema-correct contract:

- only the master-key (``dashboard:``) session may read it
- the overview reports users/devices/alerts, never revenue
- user and device listings work against the live schema (``devices.alias``)
- the admin router is actually registered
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

from auth import create_dashboard_tokens  # noqa: E402
from main import app  # noqa: E402
from tests.db_reset import reset_database  # noqa: E402

client = TestClient(app)

TEST_API_KEY = config.settings.API_KEY


@pytest.fixture(autouse=True)
def reset_db_state():
    reset_database()
    yield


def operator_headers() -> dict:
    tokens = create_dashboard_tokens(TEST_API_KEY)
    return {"Authorization": f"Bearer {tokens['token']}"}


def register_user(email: str = "operator-target@example.com") -> str:
    resp = client.post(
        "/api/auth/register",
        json={"email": email, "password": "StrongPass1", "display_name": "Console User"},
    )
    assert resp.status_code == 200, resp.text
    return resp.json()["token"]


class TestOperatorConsole:
    def test_router_is_registered(self):
        paths = app.openapi()["paths"]
        assert "/admin/stats" in paths
        assert "/admin/health" in paths
        assert "/admin/users" in paths

    def test_stats_reports_fleet_without_revenue(self):
        resp = client.get("/admin/stats", headers=operator_headers())
        assert resp.status_code == 200, resp.text
        body = resp.json()
        assert set(body) == {"users", "devices", "alerts"}
        assert "revenue" not in body
        for group in body.values():
            assert all(isinstance(value, int) for value in group.values())

    def test_user_token_is_refused(self):
        token = register_user()
        resp = client.get("/admin/stats", headers={"Authorization": f"Bearer {token}"})
        assert resp.status_code == 403

    def test_missing_token_is_refused(self):
        assert client.get("/admin/stats").status_code == 401

    def test_user_list_uses_current_schema(self):
        register_user("listed@example.com")

        resp = client.get("/admin/users", headers=operator_headers())
        assert resp.status_code == 200, resp.text
        body = resp.json()
        assert body["total"] == 1
        assert body["users"][0]["email"] == "listed@example.com"
        assert body["users"][0]["tier"] == "free"
        assert "subscription_plan" not in body["users"][0]

    def test_user_search_and_pagination_clamp(self):
        register_user("findme@example.com")
        register_user("other@example.com")

        resp = client.get("/admin/users", params={"search": "findme"}, headers=operator_headers())
        assert resp.status_code == 200
        assert [u["email"] for u in resp.json()["users"]] == ["findme@example.com"]

        # A hostile page size must not be able to dump the whole table.
        resp = client.get("/admin/users", params={"limit": 100000}, headers=operator_headers())
        assert resp.status_code == 200
        assert resp.json()["limit"] == 200

    def test_device_list_reads_alias(self):
        with get_db_context() as db:
            db.execute(
                "INSERT INTO devices (id, alias, owner_id, is_stolen, waari_score) " "VALUES (?, ?, ?, ?, ?)",
                ("dev-console-1", "Console Phone", None, 1, 42),
            )
            db.commit()

        resp = client.get("/admin/devices", headers=operator_headers())
        assert resp.status_code == 200, resp.text
        devices = resp.json()["devices"]
        assert devices[0]["name"] == "Console Phone"
        assert devices[0]["is_stolen"] is True

        stolen = client.get("/admin/devices", params={"status": "stolen"}, headers=operator_headers())
        assert stolen.status_code == 200
        assert stolen.json()["total"] == 1

    def test_health_uses_error_log_timestamp_column(self):
        with get_db_context() as db:
            db.execute("INSERT INTO error_log (level, message) VALUES ('ERROR', 'boom')")
            db.commit()

        resp = client.get("/admin/health", headers=operator_headers())
        assert resp.status_code == 200, resp.text
        body = resp.json()
        assert body["errors_24h"] == 1
        assert body["status"] == "healthy"
        assert "database_size_mb" in body

    def test_operator_only_for_growth_and_flags(self):
        token = register_user()
        user_headers = {"Authorization": f"Bearer {token}"}
        assert client.get("/admin/user-growth", headers=user_headers).status_code == 403
        assert client.get("/admin/feature-flags", headers=user_headers).status_code == 403
        assert client.post("/admin/maintenance", headers=user_headers).status_code == 403
