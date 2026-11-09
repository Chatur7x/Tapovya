"""Agent behavior: fallback paths, structured outputs, product analysis, coach grounding."""

import base64
from datetime import UTC, datetime

import httpx

from app.agents import product_analysis, skinhair, training
from app.ai.provider import MockLLMProvider, OpenAICompatibleProvider
from app.schemas.common import ProductAnalyzeIn
from tests.conftest import make_user


def test_mock_provider_returns_none_so_rules_win():
    p = MockLLMProvider()
    assert p.generate_json("s", "u") is None


def test_openai_provider_fails_closed(monkeypatch):
    """Network failure -> None -> callers fall back to rule-based output (never a 500)."""

    def boom(*a, **k):
        raise httpx.ConnectError("no network")

    p = OpenAICompatibleProvider("http://localhost:1/v1", "key", "m", timeout_s=0.1)
    monkeypatch.setattr(httpx, "post", boom)
    assert p.generate_json("s", "u") is None


def test_vision_provider_sends_image_only_when_called(monkeypatch):
    seen = {}

    def fake_post(url, json, headers, timeout):
        seen["url"] = url
        seen["messages"] = json["messages"]
        return httpx.Response(
            200,
            request=httpx.Request("POST", url),
            json={"choices": [{"message": {"content": '{"candidates": []}'}}]},
        )

    monkeypatch.setattr(httpx, "post", fake_post)
    p = OpenAICompatibleProvider("https://vision.example/v1", "test-key", "vision-model", timeout_s=2)
    assert p.generate_image_json("system", "identify", b"photo", "image/jpeg") == {"candidates": []}
    image = seen["messages"][1]["content"][1]["image_url"]["url"]
    assert seen["url"] == "https://vision.example/v1/chat/completions"
    assert base64.b64decode(image.split(",", 1)[1]) == b"photo"


def test_product_analysis_insufficient_data():
    result = product_analysis.analyze_product(ProductAnalyzeIn(barcode="1234567890"))
    assert result.status == "insufficient_data"
    assert result.ingredients == []
    assert "Not enough data" in result.disclaimer


def test_product_analysis_happy_path():
    result = product_analysis.analyze_product(
        ProductAnalyzeIn(ingredient_text="wheat flour (maida), sugar, glucose syrup, palm oil, milk solids, salt")
    )
    assert result.status == "analyzed"
    assert result.total_ingredients == 6
    assert "milk" in result.allergen_hits
    assert "Sugar" in result.added_sugars and "Glucose" in result.added_sugars
    assert result.unknown_count == 0
    assert result.alternatives  # >=3 added sugars + refined-grain-first both trigger
    assert "chemical" in result.disclaimer.lower()  # anti "chemical-free" disclaimer present


def test_product_analysis_unknowns_reported_not_guessed():
    result = product_analysis.analyze_product(
        ProductAnalyzeIn(ingredient_text="quinoa extract, dragonfruit concentrate, fairy dust")
    )
    assert result.status == "analyzed"
    assert result.unknown_count == 3
    assert all(not i.matched for i in result.ingredients)


def test_off_client_disabled_never_calls_network():
    c = product_analysis.OpenFoodFactsClient(enabled=False)
    assert c.fetch("123") is None


def test_off_client_parses_product(monkeypatch):
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(
            200,
            json={
                "status": 1,
                "product": {"product_name": "Demo Cereal", "ingredients_text": "oats, sugar, almonds"},
            },
        )

    c = product_analysis.OpenFoodFactsClient(enabled=True, transport=httpx.MockTransport(handler))
    data = c.fetch("999")
    assert data["product_name"] == "Demo Cereal"
    result = product_analysis.analyze_product(ProductAnalyzeIn(barcode="999"), off_client=c)
    assert result.source == "openfoodfacts"
    assert result.product_name == "Demo Cereal"
    assert "tree nuts" in result.allergen_hits


def test_coach_reply_is_grounded_and_labeled(client):
    h = make_user(client)
    r = client.post("/api/coach/ask", headers=h, json={"text": "How is my training week going?"})
    assert r.status_code == 201
    body = r.json()
    assert body["role"] == "coach"
    assert body["grounding"], "every reply must carry grounding"
    assert all(g["source"] in {"user_data", "general_guidance", "estimate"} for g in body["grounding"])
    # banned claims never appear
    lowered = body["text"].lower()
    for phrase in ["chemical free", "clinically proven", "verified", "guaranteed"]:
        assert phrase not in lowered


def test_coach_weekly_review_cites_real_records(client):
    h = make_user(client)
    for day in range(1, 4):
        client.post(
            "/api/sessions",
            headers=h,
            json={
                "mode": "home",
                "title": f"Session {day}",
                "started_at": f"2026-11-0{day}T10:00:00Z",
                "ended_at": "2026-11-01T10:45:00Z",
                "status": "completed",
                "duration_min": 45,
                "total_volume_kg": 1000 * day,
            },
        )
    r = client.get("/api/coach/weekly?week_start=2026-11-01", headers=h)
    assert r.status_code == 200
    body = r.json()
    assert body["metrics"]["sessions_done"] == 3
    assert len(body["citations"]) == 3
    assert all(c["ref_type"] == "session" for c in body["citations"])
    assert "Nov 0" in body["review_text"]  # cites dates from the user's own records


def test_training_agent_math():
    lo, hi = training.energy_range_kcal(6.0, 70.0, 45)
    # 6 * 3.5 * 70 / 200 * 45 = 330.75 -> [264.6, 396.9]
    assert abs(lo - 264.6) < 1 and abs(hi - 396.9) < 1
    assert training.energy_range_kcal(0, 70, 45) == (0.0, 0.0)


def test_progression_advice_rules():
    assert "Start with" in training.progression_advice([], "beginner")
    adv = training.progression_advice([{"reps": 12, "load_kg": 40.0}], "beginner")
    assert "40.0" in adv and "adding 2.5 kg" in adv
    adv = training.progression_advice([{"reps": 8, "load_kg": 40.0}], "beginner")
    assert "aim for 9" in adv


def test_skinhair_compare_conservative():
    out = skinhair.compare_entries("skin", [])
    assert out.entry_count == 0
    assert "lighting" in out.uncertainty_note.lower()

    entries = [
        {
            "captured_at": datetime(2026, 10, 1, tzinfo=UTC),
            "zone": "face",
            "notes": "dry",
            "concern_tags": ["dryness"],
            "routine_steps": [],
        },
        {
            "captured_at": datetime(2026, 10, 8, tzinfo=UTC),
            "zone": "face",
            "notes": "",
            "concern_tags": ["dryness"],
            "routine_steps": [],
        },
    ]
    out = skinhair.compare_entries("skin", entries)
    assert out.entry_count == 2 and out.span_days == 7
    assert "dermatologist" in out.summary  # professional signposting present
    assert "do not measure" in out.uncertainty_note.lower()


def test_skinhair_routine_suggestions():
    assert skinhair.routine_suggestions(["dryness"])
    assert skinhair.routine_suggestions([])  # default general advice


def test_llm_failure_degrades_to_rules(client, monkeypatch):
    """Provider raising hard errors still yields a rule-based coach reply."""
    from app.agents import planner as planner_mod
    from tests.conftest import make_user

    class ExplodingProvider:
        name = "llm:exploding"

        def generate_json(self, system, user, trace_id=None):
            raise RuntimeError("boom")

    monkeypatch.setattr(planner_mod, "get_llm_provider", lambda: ExplodingProvider())
    h = make_user(client)
    r = client.post("/api/coach/ask", headers=h, json={"text": "help"})
    assert r.status_code == 201
    assert r.json()["text"]  # deterministic fallback text
