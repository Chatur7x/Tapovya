"""Shared fixtures: fresh Alembic-migrated SQLite DB per test, TestClient with lifespan."""

from __future__ import annotations

import os
import tempfile
from pathlib import Path

BACKEND_DIR = Path(__file__).resolve().parents[1]
os.chdir(BACKEND_DIR)

_tmp = tempfile.mkdtemp(prefix="tapovya-test-")
os.environ["TAPOVYA_DATABASE_URL"] = f"sqlite:///{_tmp}/test.db"
os.environ["TAPOVYA_MEDIA_DIR"] = f"{_tmp}/media"
os.environ["TAPOVYA_LLM_PROVIDER"] = "mock"
os.environ["TAPOVYA_OPENFOODFACTS_ENABLED"] = "false"

import pytest  # noqa: E402
from fastapi.testclient import TestClient  # noqa: E402
from sqlalchemy import text  # noqa: E402

from alembic import command  # noqa: E402
from alembic.config import Config  # noqa: E402
from app.ai.provider import reset_llm_provider  # noqa: E402
from app.db.base import Base  # noqa: E402
from app.db.session import engine  # noqa: E402
from app.main import app  # noqa: E402


@pytest.fixture()
def client():
    """Every test gets a schema created by the real Alembic migration (tests migrations for free)."""
    Base.metadata.drop_all(engine)
    with engine.connect() as conn:
        conn.execute(text("DROP TABLE IF EXISTS alembic_version"))
        conn.commit()
    cfg = Config(str(BACKEND_DIR / "alembic.ini"))
    command.upgrade(cfg, "head")
    reset_llm_provider()
    with TestClient(app) as c:
        yield c


def make_user(client: TestClient, email: str = "user@test.dev", password: str = "password123") -> dict:
    r = client.post("/api/auth/register", json={"email": email, "password": password})
    assert r.status_code == 201, r.text
    return {"Authorization": f"Bearer {r.json()['token']}", "user_id": r.json()["user_id"]}
