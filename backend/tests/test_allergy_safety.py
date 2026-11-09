"""Allergy filtering in suggestions + safety gate behavior."""

from app.agents import meal_vision, safety
from tests.conftest import make_user


def test_suggestions_exclude_allergens(client):
    h = make_user(client)
    client.patch(
        "/api/preferences", headers=h, json={"allergies": ["milk", "peanuts"], "dietary_prefs": ["vegetarian"]}
    )
    r = client.get("/api/meals/suggestions?meal_type=lunch", headers=h)
    assert r.status_code == 200
    body = r.json()
    assert body["filtered_for_allergies"] == ["milk", "peanuts"]
    # No suggested food may carry a milk/peanut tag
    for s in body["suggestions"]:
        for f in s["foods"]:
            assert "milk" not in f["name"].lower()
            assert "peanut" not in f["name"].lower()
    assert body["suggestions"], "vegetarian non-dairy suggestions must exist"


def test_suggestions_adapt_to_vegan(client):
    h = make_user(client)
    client.patch("/api/preferences", headers=h, json={"dietary_prefs": ["vegan"]})
    body = client.get("/api/meals/suggestions?meal_type=breakfast", headers=h).json()
    for s in body["suggestions"]:
        for f in s["foods"]:
            assert "yogurt" not in f["name"].lower()
            assert "milk" not in f["name"].lower()


def test_safety_banned_phrases():
    text = "This bar is chemical free and clinically proven to work!"
    hits = safety.find_banned_phrases(text)
    assert "chemical free" in hits and "clinically proven" in hits
    cleaned = safety.sanitize_agent_text(text)
    assert "chemical free" not in cleaned.lower()
    assert "clinically proven" not in cleaned.lower()


def test_safety_allergy_conflict_detection():
    from app.schemas.common import FoodCandidate

    cands = [
        FoodCandidate(
            food_id="curd",
            food_name="Curd / plain yogurt",
            portion_options_g=[150],
            selected_portion_g=150,
            kcal=92,
            protein_g=5.2,
            carbs_g=7,
            fat_g=5,
            confidence=0.6,
            rationale="",
        ),
        FoodCandidate(
            food_id="cooked_rice",
            food_name="Cooked white rice",
            portion_options_g=[200],
            selected_portion_g=200,
            kcal=260,
            protein_g=5.4,
            carbs_g=56,
            fat_g=0.6,
            confidence=0.5,
            rationale="",
        ),
    ]
    tags = {"curd": ["vegetarian", "milk"], "cooked_rice": ["vegetarian", "vegan"]}
    assert safety.allergy_conflicts(["milk"], cands, tags) == ["milk"]
    assert safety.allergy_conflicts(["soy"], cands, tags) == []


def test_safety_plausibility():
    assert safety.check_nutrition_plausibility(100, 50, 50, 50)  # macro mismatch flagged
    assert not safety.check_nutrition_plausibility(260, 5.4, 56, 0.6)  # rice: consistent
    assert safety.check_daily_kcal(500)  # very low flagged
    assert safety.check_daily_kcal(6000)  # very high flagged


def test_mock_candidates_respect_allergies():
    from app.data.food_catalog import FOOD_CATALOG

    cands = meal_vision._mock_candidates(b"photo-bytes", "lunch", ["vegetarian"], ["milk"], "indian")
    tags = {f["id"]: f["tags"] for f in FOOD_CATALOG}
    for c in cands:
        assert "milk" not in tags.get(c.food_id or "", [])
        assert all(a not in tags.get(c.food_id or "", []) for a in ["milk"])


def test_medical_claim_detector():
    assert safety.check_medical_claim("this will cure your acne")
    assert not safety.check_medical_claim("a gentle cleanser can help with dryness")
