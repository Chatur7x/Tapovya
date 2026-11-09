"""Auth correctness and per-user ownership enforcement."""

from datetime import timedelta

from sqlalchemy import select

from app.core.security import token_hash
from app.db.base import utcnow
from app.db.session import SessionLocal
from app.models.user import AuthAttempt, AuthSession
from tests.conftest import make_user


def test_register_login_me(client):
    r = client.post("/api/auth/register", json={"email": "a@x.dev", "password": "password123", "display_name": "Alpha"})
    assert r.status_code == 201
    tok = r.json()["token"]
    assert len(tok) > 20

    r = client.post("/api/auth/login", json={"email": "a@x.dev", "password": "password123"})
    assert r.status_code == 200
    tok2 = r.json()["token"]
    r = client.get("/api/auth/me", headers={"Authorization": f"Bearer {tok2}"})
    assert r.status_code == 200
    assert r.json()["display_name"] == "Alpha"


def test_multiple_logins_remain_valid_and_logout_revokes_one(client):
    client.post("/api/auth/register", json={"email": "a@x.dev", "password": "password123"})
    r1 = client.post("/api/auth/login", json={"email": "a@x.dev", "password": "password123"})
    r2 = client.post("/api/auth/login", json={"email": "a@x.dev", "password": "password123"})
    assert r1.json()["token"] != r2.json()["token"]
    h1 = {"Authorization": f"Bearer {r1.json()['token']}"}
    h2 = {"Authorization": f"Bearer {r2.json()['token']}"}
    assert client.get("/api/auth/me", headers=h1).status_code == 200
    assert client.get("/api/auth/me", headers=h2).status_code == 200
    assert client.post("/api/auth/logout", headers=h1).status_code == 204
    assert client.get("/api/auth/me", headers=h1).status_code == 401
    assert client.get("/api/auth/me", headers=h2).status_code == 200


def test_expired_token_is_rejected(client):
    token = client.post("/api/auth/register", json={"email": "expired@x.dev", "password": "password123"}).json()["token"]
    with SessionLocal() as db:
        session = db.execute(select(AuthSession).where(AuthSession.token_hash == token_hash(token))).scalar_one()
        session.expires_at = utcnow() - timedelta(seconds=1)
        db.commit()
    assert client.get("/api/auth/me", headers={"Authorization": f"Bearer {token}"}).status_code == 401


def test_wrong_password(client):
    client.post("/api/auth/register", json={"email": "a@x.dev", "password": "password123"})
    r = client.post("/api/auth/login", json={"email": "a@x.dev", "password": "wrong-password"})
    assert r.status_code == 401
    assert r.json()["error"]["code"] == "invalid_credentials"


def test_login_attempt_limit_and_recovery(client):
    client.post("/api/auth/register", json={"email": "limited@x.dev", "password": "password123"})
    for _ in range(5):
        assert client.post("/api/auth/login", json={"email": "limited@x.dev", "password": "wrong-password"}).status_code == 401
    good = {"email": "limited@x.dev", "password": "password123"}
    assert client.post("/api/auth/login", json=good).status_code == 429
    with SessionLocal() as db:
        for attempt in db.query(AuthAttempt).all():
            attempt.blocked_until = utcnow() - timedelta(seconds=1)
            attempt.window_started_at = utcnow() - timedelta(minutes=16)
        db.commit()
    assert client.post("/api/auth/login", json=good).status_code == 200


def test_duplicate_email(client):
    client.post("/api/auth/register", json={"email": "a@x.dev", "password": "password123"})
    r = client.post("/api/auth/register", json={"email": "a@x.dev", "password": "password456"})
    assert r.status_code == 409


def test_missing_token_is_structured_401(client):
    r = client.get("/api/profile")
    assert r.status_code == 401
    body = r.json()
    assert body["error"]["code"] == "auth_required"
    assert "trace_id" in body["error"]


def test_ownership_isolation_between_users(client):
    ha = make_user(client, "a@x.dev")
    hb = make_user(client, "b@x.dev")

    # A creates a session
    r = client.post(
        "/api/sessions",
        headers=ha,
        json={
            "mode": "home",
            "title": "A's workout",
            "started_at": "2026-11-01T10:00:00Z",
            "status": "completed",
            "duration_min": 40,
            "total_volume_kg": 1200,
        },
    )
    assert r.status_code == 201
    sid = r.json()["id"]

    # B cannot read, patch, or write into it
    assert client.get(f"/api/sessions/{sid}", headers=hb).status_code == 404
    assert client.patch(f"/api/sessions/{sid}", headers=hb, json={"status": "abandoned"}).status_code == 404
    r = client.post(
        "/api/sets", headers=hb, json=[{"session_id": sid, "exercise_id": "push_up", "set_index": 0, "reps": 10}]
    )
    assert r.status_code == 404

    # B cannot read A's meals or skinhair entries
    r = client.post("/api/meals", headers=ha, json={"logged_at": "2026-11-01T13:00:00Z"})
    mid = r.json()["id"]
    assert client.get(f"/api/meals/{mid}", headers=hb).status_code == 404
    r = client.post(
        "/api/skinhair/entries", headers=ha, json={"journal_type": "skin", "captured_at": "2026-11-01T09:00:00Z"}
    )
    eid = r.json()["id"]
    assert client.delete(f"/api/skinhair/entries/{eid}", headers=hb).status_code == 404
