"""Migration correctness: CLI applies cleanly on a fresh DB; seed data loads."""

import os
import subprocess
import sys
import tempfile
from pathlib import Path

BACKEND = Path(__file__).resolve().parents[1]


def test_alembic_upgrade_head_on_fresh_db():
    with tempfile.TemporaryDirectory() as tmp:
        db = Path(tmp) / "fresh.db"
        env = os.environ.copy()
        env["TAPOVYA_DATABASE_URL"] = f"sqlite:///{db}"
        result = subprocess.run(
            [sys.executable, "-m", "alembic", "upgrade", "head"],
            cwd=BACKEND,
            env=env,
            capture_output=True,
            text=True,
            timeout=120,
        )
        assert result.returncode == 0, result.stderr
        assert db.exists()
        import sqlite3

        con = sqlite3.connect(db)
        try:
            tables = {r[0] for r in con.execute("SELECT name FROM sqlite_master WHERE type='table'")}
        finally:
            con.close()
        for expected in [
            "users",
            "sessions",
            "set_logs",
            "meals",
            "meal_items",
            "product_scans",
            "skinhair_entries",
            "coach_messages",
            "media_objects",
            "audit_events",
        ]:
            assert expected in tables, f"missing table {expected}"


def test_demo_seed_end_to_end(client):
    from app.services.seed import DEMO_EMAIL, DEMO_PASSWORD, seed

    info = seed()
    assert info["status"] == "seeded"
    assert seed()["status"] == "skipped"  # idempotent

    r = client.post("/api/auth/login", json={"email": DEMO_EMAIL, "password": DEMO_PASSWORD})
    assert r.status_code == 200
    h = {"Authorization": f"Bearer {r.json()['token']}"}

    sessions = client.get("/api/sessions", headers=h).json()["items"]
    meals = client.get("/api/meals", headers=h).json()["items"]
    skin = client.get("/api/skinhair/entries", headers=h).json()["items"]
    assert 5 <= len(sessions) <= 9  # 9 slots, ~15% misses
    assert len(meals) >= 20
    assert len(skin) == 8

    weekly = client.get("/api/coach/weekly", headers=h).json()
    completed = [s for s in sessions if s["status"] == "completed"]
    this_week = [s for s in completed if s["started_at"][:10] >= weekly["metrics"]["week_start"]]
    assert weekly["metrics"]["sessions_done"] == len(this_week)
    assert weekly["citations"], "review must cite the demo user's own sessions"
    assert len(weekly["citations"]) == weekly["metrics"]["sessions_done"]
