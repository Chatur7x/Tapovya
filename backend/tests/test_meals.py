"""Meal flow: estimates -> user confirmation; vision consent gate; determinism of mock analysis."""

import io

from tests.conftest import make_user


def _create_meal_with_items(client, h):
    r = client.post(
        "/api/meals",
        headers=h,
        json={"logged_at": "2026-11-07T13:00:00Z", "meal_type": "lunch", "status": "draft", "source": "photo"},
    )
    assert r.status_code == 201
    mid = r.json()["id"]
    r = client.post(
        f"/api/meals/{mid}/items",
        headers=h,
        json=[
            {
                "food_name": "Cooked white rice",
                "food_id": "cooked_rice",
                "portion_g": 200,
                "kcal": 260,
                "protein_g": 5.4,
                "carbs_g": 56,
                "fat_g": 0.6,
                "confidence": 0.62,
                "source": "vision_estimate",
            },
        ],
    )
    assert r.status_code == 200
    return mid


def test_meal_requires_confirmation_before_counts_as_confirmed(client):
    h = make_user(client)
    mid = _create_meal_with_items(client, h)

    meal = client.get(f"/api/meals/{mid}", headers=h).json()
    assert meal["status"] == "draft"  # vision-inferred data is NOT stored as confirmed
    assert meal["items"][0]["source"] == "vision_estimate"

    r = client.patch(f"/api/meals/{mid}", headers=h, json={"status": "confirmed"})
    assert r.status_code == 200
    assert r.json()["status"] == "confirmed"


def test_plausibility_check_rejects_inconsistent_macros(client):
    h = make_user(client)
    r = client.post("/api/meals", headers=h, json={"logged_at": "2026-11-07T13:00:00Z"})
    mid = r.json()["id"]
    r = client.post(
        f"/api/meals/{mid}/items",
        headers=h,
        json=[
            {"food_name": "Impossible item", "portion_g": 100, "kcal": 100, "protein_g": 50, "carbs_g": 50, "fat_g": 50}
        ],
    )  # macros say 850 kcal
    assert r.status_code == 422
    assert "inconsistent" in r.json()["error"]["message"].lower()


def test_photo_analysis_blocked_without_cloud_consent(client):
    h = make_user(client)
    r = client.post(
        "/api/ai/meal-photo/analyze?meal_type=lunch",
        files={"image": ("meal.jpg", io.BytesIO(b"fake-bytes"), "image/jpeg")},
        headers=h,
    )
    assert r.status_code == 403
    assert r.json()["error"]["code"] == "consent_required"


def test_photo_analysis_with_consent_is_labeled_demo_and_deterministic(client):
    h = make_user(client)
    client.patch("/api/preferences", headers=h, json={"cloud_image_consent": True})
    img = ("meal.jpg", io.BytesIO(b"deterministic-photo-bytes-001"), "image/jpeg")
    r1 = client.post("/api/ai/meal-photo/analyze?meal_type=lunch", files={"image": img}, headers=h)
    assert r1.status_code == 200
    body = r1.json()
    assert body["provider"] == "demo-mock"
    assert body["candidates"], "mock analysis should return candidates"
    assert "Simulated" in body["disclaimer"], "mock output must be labeled as simulated"
    assert all(0.0 <= c["confidence"] <= 1.0 for c in body["candidates"])
    assert all(c["portion_options_g"] for c in body["candidates"])

    img2 = ("meal.jpg", io.BytesIO(b"deterministic-photo-bytes-001"), "image/jpeg")
    r2 = client.post("/api/ai/meal-photo/analyze?meal_type=lunch", files={"image": img2}, headers=h)
    names1 = [c["food_name"] for c in body["candidates"]]
    names2 = [c["food_name"] for c in r2.json()["candidates"]]
    assert names1 == names2  # deterministic for the same input


def test_photo_analysis_rejects_oversized_and_wrong_type(client):
    h = make_user(client)
    client.patch("/api/preferences", headers=h, json={"cloud_image_consent": True})
    r = client.post(
        "/api/ai/meal-photo/analyze?meal_type=lunch",
        files={"image": ("x.txt", io.BytesIO(b"x" * 10), "text/plain")},
        headers=h,
    )
    assert r.status_code == 422
    from app.core.config import get_settings

    big = b"x" * (get_settings().max_upload_bytes + 1)
    r = client.post(
        "/api/ai/meal-photo/analyze?meal_type=lunch",
        files={"image": ("big.jpg", io.BytesIO(big), "image/jpeg")},
        headers=h,
    )
    assert r.status_code == 422


def test_meal_delete_hides_from_list(client):
    h = make_user(client)
    mid = _create_meal_with_items(client, h)
    assert client.delete(f"/api/meals/{mid}", headers=h).status_code == 204
    assert len(client.get("/api/meals", headers=h).json()["items"]) == 0
