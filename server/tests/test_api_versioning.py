"""API versioning tests.

The versioning guide documents /api/v1/... as the preferred, equivalent path,
but no versioned routes exist and the middleware only added response headers —
every /api/v1 URL 404'd. The middleware now rewrites a supported versioned path
to its canonical route.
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


@pytest.fixture(autouse=True)
def reset_db_state():
    reset_database()
    yield


class TestApiVersioning:
    def test_versioned_path_serves_the_canonical_route(self):
        canonical = client.get("/api/config")
        versioned = client.get("/api/v1/config")
        assert canonical.status_code == 200, canonical.text
        assert versioned.status_code == 200, versioned.text
        assert versioned.json() == canonical.json()

    def test_version_header_is_injected(self):
        resp = client.get("/api/v1/config")
        assert resp.headers.get("X-API-Version") == "v1"
        assert "v1" in resp.headers.get("X-API-Versions-Supported", "")

    def test_unversioned_paths_still_work(self):
        resp = client.get("/api/config")
        assert resp.status_code == 200
        assert resp.headers.get("X-API-Version") == "v1"

    def test_unknown_version_is_not_rewritten(self):
        resp = client.get("/api/v9/config")
        assert resp.status_code == 404

    def test_health_is_not_touched(self):
        resp = client.get("/health")
        assert resp.status_code == 200
