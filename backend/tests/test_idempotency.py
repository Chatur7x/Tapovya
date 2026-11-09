"""Idempotent create: client-UUID upserts never duplicate rows (safe retries / offline sync)."""

from tests.conftest import make_user


def test_session_upsert_is_idempotent(client):
    h = make_user(client)
    payload = {
        "mode": "home",
        "title": "W",
        "started_at": "2026-11-01T10:00:00Z",
        "status": "completed",
        "duration_min": 30,
        "total_volume_kg": 900,
    }
    r1 = client.post("/api/sessions", headers=h, json={"id": "11111111-1111-1111-1111-111111111111", **payload})
    r2 = client.post("/api/sessions", headers=h, json={"id": "11111111-1111-1111-1111-111111111111", **payload})
    assert r1.status_code == 201 and r2.status_code == 201
    items = client.get("/api/sessions", headers=h).json()["items"]
    assert len(items) == 1
    assert items[0]["id"] == "11111111-1111-1111-1111-111111111111"


def test_meal_upsert_is_idempotent(client):
    h = make_user(client)
    payload = {"logged_at": "2026-11-01T13:00:00Z", "meal_type": "lunch", "source": "manual"}
    mid = "22222222-2222-2222-2222-222222222222"
    client.post("/api/meals", headers=h, json={"id": mid, **payload})
    client.post("/api/meals", headers=h, json={"id": mid, **payload})
    assert len(client.get("/api/meals", headers=h).json()["items"]) == 1


def test_set_upsert_is_idempotent(client):
    h = make_user(client)
    r = client.post(
        "/api/sessions", headers=h, json={"mode": "gym", "started_at": "2026-11-01T10:00:00Z", "status": "active"}
    )
    sid = r.json()["id"]
    set_id = "33333333-3333-3333-3333-333333333333"
    item = {"id": set_id, "session_id": sid, "exercise_id": "back_squat", "set_index": 0, "reps": 5, "load_kg": 60}
    client.post("/api/sets", headers=h, json=[item])
    client.post("/api/sets", headers=h, json=[dict(item, reps=6)])
    r = client.get("/api/sync/pull", headers=h).json()
    assert len(r["sets"]) == 1
    assert r["sets"][0]["reps"] == 6  # last write wins


def test_product_scan_upsert_is_idempotent(client):
    h = make_user(client)
    payload = {
        "scanned_at": "2026-11-01T12:00:00Z",
        "product_name": "Bar",
        "input_text": "oats, sugar",
        "status": "analyzed",
        "result": {},
    }
    pid = "44444444-4444-4444-4444-444444444444"
    client.post("/api/product-scans", headers=h, json={"id": pid, **payload})
    client.post("/api/product-scans", headers=h, json={"id": pid, **payload})
    assert len(client.get("/api/product-scans", headers=h).json()["items"]) == 1
