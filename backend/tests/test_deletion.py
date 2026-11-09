"""Deletion: full account wipe and per-item/per-photo deletion."""

from sqlalchemy import text

from app.db.session import engine
from tests.conftest import make_user


def test_account_delete_removes_everything(client):
    h = make_user(client, "gone@x.dev")
    client.post(
        "/api/sessions", headers=h, json={"mode": "home", "started_at": "2026-11-01T10:00:00Z", "status": "completed"}
    )
    client.post("/api/meals", headers=h, json={"logged_at": "2026-11-01T13:00:00Z"})
    client.post(
        "/api/skinhair/entries", headers=h, json={"journal_type": "skin", "captured_at": "2026-11-01T09:00:00Z"}
    )

    assert client.delete("/api/account", headers=h).status_code == 204

    with engine.connect() as conn:
        assert conn.execute(text("PRAGMA foreign_keys")).scalar() == 1
        for table in ("sessions", "meals", "skinhair_entries", "profiles", "preferences", "auth_sessions"):
            assert conn.execute(text(f"SELECT COUNT(*) FROM {table} WHERE user_id = :user_id"), {"user_id": h["user_id"]}).scalar() == 0

    # token no longer works
    assert client.get("/api/auth/me", headers=h).status_code == 401
    # login impossible; fresh registration with same email works (rows gone)
    r = client.post("/api/auth/login", json={"email": "gone@x.dev", "password": "password123"})
    assert r.status_code == 401
    r = client.post("/api/auth/register", json={"email": "gone@x.dev", "password": "password456"})
    assert r.status_code == 201
    h2 = {"Authorization": f"Bearer {r.json()['token']}"}
    assert client.get("/api/meals", headers=h2).json()["items"] == []
    assert client.get("/api/sessions", headers=h2).json()["items"] == []


def test_skindhair_entry_delete_removes_media_file(client):
    h = make_user(client)
    client.patch("/api/preferences", headers=h, json={"cloud_image_consent": True})

    up = client.post(
        "/api/media/uploads", headers=h, json={"content_type": "image/jpeg", "size_bytes": 4, "purpose": "skinhair"}
    ).json()
    r = client.put(f"/api/media/uploads/{up['media_id']}", headers=h, content=b"abcd")
    assert r.status_code == 204

    entry = client.post(
        "/api/skinhair/entries",
        headers=h,
        json={"journal_type": "skin", "captured_at": "2026-11-01T09:00:00Z", "photo_media_id": up["media_id"]},
    ).json()

    assert client.delete(f"/api/skinhair/entries/{entry['id']}", headers=h).status_code == 204
    assert client.get(f"/api/skinhair/entries/{entry['id']}", headers=h).status_code == 404
    assert client.get(f"/api/media/{up['media_id']}", headers=h).status_code == 404


def test_media_requires_consent(client):
    h = make_user(client)
    r = client.post(
        "/api/media/uploads", headers=h, json={"content_type": "image/jpeg", "size_bytes": 100, "purpose": "meal"}
    )
    assert r.status_code == 403
    assert r.json()["error"]["code"] == "consent_required"


def test_media_upload_rejects_size_mismatch(client):
    h = make_user(client)
    client.patch("/api/preferences", headers=h, json={"cloud_image_consent": True})
    slot = client.post("/api/media/uploads", headers=h, json={"content_type": "image/jpeg", "size_bytes": 4, "purpose": "meal"}).json()
    assert client.put(f"/api/media/uploads/{slot['media_id']}", headers=h, content=b"ab").status_code == 422
    assert client.get(f"/api/media/{slot['media_id']}", headers=h).status_code == 404


def test_deleted_rows_remain_in_pull_as_tombstones(client):
    h = make_user(client)
    meal = client.post("/api/meals", headers=h, json={"logged_at": "2026-11-01T13:00:00Z"}).json()
    scan = client.post("/api/product-scans", headers=h, json={"scanned_at": "2026-11-01T13:00:00Z"}).json()
    assert client.delete(f"/api/meals/{meal['id']}", headers=h).status_code == 204
    assert client.delete(f"/api/product-scans/{scan['id']}", headers=h).status_code == 204
    out = client.get("/api/sync/pull", headers=h).json()
    assert next(m for m in out["meals"] if m["id"] == meal["id"])["deleted_at"] is not None
    assert next(s for s in out["product_scans"] if s["id"] == scan["id"])["deleted_at"] is not None
