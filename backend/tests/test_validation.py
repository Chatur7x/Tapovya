"""Input validation: bad enums/values produce structured 422s, never 500s."""


def test_register_bad_email(client):
    r = client.post("/api/auth/register", json={"email": "not-an-email", "password": "password123"})
    assert r.status_code == 422
    assert r.json()["error"]["code"] == "validation_error"


def test_register_short_password(client):
    r = client.post("/api/auth/register", json={"email": "a@x.dev", "password": "short"})
    assert r.status_code == 422


def test_session_bad_mode(client):
    from tests.conftest import make_user

    h = make_user(client)
    r = client.post("/api/sessions", headers=h, json={"mode": "swimming", "started_at": "2026-11-01T10:00:00Z"})
    assert r.status_code == 422


def test_set_negative_reps_rejected(client):
    from tests.conftest import make_user

    h = make_user(client)
    r = client.post(
        "/api/sessions", headers=h, json={"mode": "gym", "started_at": "2026-11-01T10:00:00Z", "status": "active"}
    )
    sid = r.json()["id"]
    r = client.post(
        "/api/sets", headers=h, json=[{"session_id": sid, "exercise_id": "back_squat", "set_index": 0, "reps": -3}]
    )
    assert r.status_code == 422


def test_session_bad_uuid_rejected(client):
    from tests.conftest import make_user

    h = make_user(client)
    r = client.post(
        "/api/sessions", headers=h, json={"id": "not-a-uuid", "mode": "gym", "started_at": "2026-11-01T10:00:00Z"}
    )
    assert r.status_code == 422


def test_meal_item_portion_bounds(client):
    from tests.conftest import make_user

    h = make_user(client)
    r = client.post("/api/meals", headers=h, json={"logged_at": "2026-11-07T13:00:00Z"})
    mid = r.json()["id"]
    r = client.post(f"/api/meals/{mid}/items", headers=h, json=[{"food_name": "X", "portion_g": 99999, "kcal": 100}])
    assert r.status_code == 422


def test_media_upload_size_and_type_guards(client):
    from tests.conftest import make_user

    h = make_user(client)
    client.patch("/api/preferences", headers=h, json={"cloud_image_consent": True})
    r = client.post(
        "/api/media/uploads",
        headers=h,
        json={"content_type": "image/jpeg", "size_bytes": 999_999_999, "purpose": "meal"},
    )
    assert r.status_code == 422
    r = client.post(
        "/api/media/uploads", headers=h, json={"content_type": "video/mp4", "size_bytes": 1000, "purpose": "meal"}
    )
    assert r.status_code == 422
    r = client.post(
        "/api/media/uploads", headers=h, json={"content_type": "image/jpeg", "size_bytes": 5000, "purpose": "meal"}
    )
    assert r.status_code == 201


def test_skindhair_bad_journal_type(client):
    from tests.conftest import make_user

    h = make_user(client)
    r = client.post(
        "/api/skinhair/entries", headers=h, json={"journal_type": "teeth", "captured_at": "2026-11-01T09:00:00Z"}
    )
    assert r.status_code == 422


def test_pagination_bounds(client):
    from tests.conftest import make_user

    h = make_user(client)
    r = client.get("/api/sessions?limit=0", headers=h)
    assert r.status_code == 422
    r = client.get("/api/sessions?limit=99999", headers=h)
    assert r.status_code == 422
