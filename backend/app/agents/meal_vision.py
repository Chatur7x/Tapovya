"""Meal vision & nutrition agent.

Two layers, strictly separated:
1. DETERMINISTIC nutrition arithmetic (portion scaling, macro cross-checks) — plain code.
2. Interpretation (what foods might be in a photo, why a suggestion fits) — provider call,
   mocked by default. Mock output is ALWAYS labeled "demo-mock".

With the default mock provider, "photo analysis" is an explicitly labeled simulation:
candidates are chosen deterministically from the reference catalog (seeded by image bytes)
so the full review/confirm flow can be exercised without any API key. The app UI marks
these results as "Demo analysis (simulated)" whenever provider == "demo-mock".
"""

from __future__ import annotations

import hashlib
import random
from datetime import UTC, datetime

from app.agents.safety import allergy_conflicts
from app.ai.provider import get_llm_provider
from app.data.food_catalog import FOOD_CATALOG
from app.schemas.common import FoodCandidate, MealPhotoAnalysis, MealSuggestion, SuggestionsOut

DISCLAIMER = (
    "Estimates only. Portion sizes and nutrition are approximations, not measurements. "
    "Review and edit before saving — you confirm what goes in your log."
)
SUGGESTION_NOTE = (
    "Suggestions adapt to your goals, preferences, and allergy list. They are general guidance, not a prescription."
)


def _now() -> datetime:
    return datetime.now(UTC)


def _catalog_index() -> dict[str, dict]:
    return {f["id"]: f for f in FOOD_CATALOG}


def _diet_ok(food: dict, dietary_prefs: list[str], allergies: list[str]) -> bool:
    tags = set(food["tags"])
    for a in allergies:
        if a in tags:
            return False
    if "vegan" in dietary_prefs and not {"vegan"} <= tags:
        return False
    if "vegetarian" in dietary_prefs and "vegetarian" not in tags:
        return False
    if "pescatarian" in dietary_prefs and "pescatarian" not in tags:
        return False
    if "eggetarian" in dietary_prefs and not tags & {"vegetarian", "eggetarian"}:
        return False
    if "high_protein" in dietary_prefs and "high_protein" not in tags:
        # soft preference, do not hard-filter
        pass
    return True


def analyze_meal_photo(
    image_bytes: bytes,
    meal_type: str,
    dietary_prefs: list[str],
    allergies: list[str],
    region: str = "global",
    trace_id: str | None = None,
) -> MealPhotoAnalysis:
    """Return labeled candidates for the review/confirm flow.

    Provider "demo-mock": deterministic simulated analysis (no image recognition).
    Provider "llm:*": sends the photo to the configured multimodal endpoint only
    after the API's cloud-image consent gate.
    """
    provider = get_llm_provider()
    catalog = _catalog_index()

    llm_candidates: list[FoodCandidate] | None = None
    if provider.name != "demo-mock":
        catalog_text = "\n".join(
            f"{f['id']}: {f['name']} ({f['kcal']} kcal/100g, tags={f['tags']})" for f in FOOD_CATALOG
        )
        mime_type = (
            "image/png" if image_bytes.startswith(b"\x89PNG\r\n\x1a\n")
            else "image/webp" if image_bytes.startswith(b"RIFF") and image_bytes[8:12] == b"WEBP"
            else "image/jpeg"
        )
        parsed = provider.generate_image_json(
            system=(
                "You are a food photo assistant. Given a meal photo description context, return JSON: "
                '{"candidates": [{"food_id": str, "food_name": str, "portion_g": number, "confidence": 0..1}]}. '
                "Choose 2-4 plausible foods ONLY from this catalog:\n"
                + catalog_text
                + f"\nRespect allergies: {allergies}. Meal type: {meal_type}."
            ),
            user=(
                f"Identify visible foods in this {meal_type} photo. Return only foods you can actually see; "
                "do not guess hidden ingredients. Give a rough portion estimate in grams and confidence. "
                "Return an empty candidates list if the image is not a meal."
            ),
            image_bytes=image_bytes,
            mime_type=mime_type,
            trace_id=trace_id,
        )
        if parsed and isinstance(parsed.get("candidates"), list):
            llm_candidates = []
            for c in parsed["candidates"][:4]:
                if not isinstance(c, dict):
                    continue
                food = catalog.get(str(c.get("food_id", "")))
                if not food:
                    continue
                try:
                    portion = max(20.0, min(800.0, float(c.get("portion_g", food["portion"]))))
                    conf = max(0.05, min(0.95, float(c.get("confidence", 0.5))))
                except (TypeError, ValueError):
                    continue
                llm_candidates.append(_candidate_from_food(food, portion, conf))

    if llm_candidates is not None:
        candidates = llm_candidates
        provider_name = provider.name
    else:
        candidates = _mock_candidates(image_bytes, meal_type, dietary_prefs, allergies, region)
        provider_name = "demo-mock"

    conflicts = allergy_conflicts(allergies, candidates, {f["id"]: f["tags"] for f in FOOD_CATALOG})
    if conflicts:
        candidates = [c for c in candidates if not _hits_allergy(c, catalog, allergies)]

    for c in candidates:
        c.rationale = f"Matched from the reference catalog for a {meal_type} meal. {c.rationale}"

    return MealPhotoAnalysis(
        provider=provider_name,
        candidates=candidates,
        disclaimer=DISCLAIMER
        + (" Simulated demo analysis — not real image recognition." if provider_name == "demo-mock" else ""),
        trace_id=trace_id,
    )


def _hits_allergy(cand: FoodCandidate, catalog: dict[str, dict], allergies: list[str]) -> bool:
    tags = set(catalog.get(cand.food_id or "", {}).get("tags", []))
    return any(a in tags or a.replace("_", " ") in cand.food_name.lower() for a in allergies)


def _candidate_from_food(food: dict, portion_g: float, confidence: float) -> FoodCandidate:
    scale = portion_g / 100.0
    return FoodCandidate(
        food_id=food["id"],
        food_name=food["name"],
        portion_options_g=sorted({round(food["portion"] * f) for f in (0.5, 1.0, 1.5)} | {round(portion_g)}),
        selected_portion_g=portion_g,
        kcal=round(food["kcal"] * scale, 1),
        protein_g=round(food["protein"] * scale, 1),
        carbs_g=round(food["carbs"] * scale, 1),
        fat_g=round(food["fat"] * scale, 1),
        confidence=round(confidence, 2),
        rationale=f"Reference values: {food['kcal']} kcal per 100 g.",
    )


def _mock_candidates(
    image_bytes: bytes, meal_type: str, dietary_prefs: list[str], allergies: list[str], region: str
) -> list[FoodCandidate]:
    """Deterministic simulated analysis: same photo bytes -> same candidates, always labeled demo."""
    seed = int.from_bytes(hashlib.sha256(image_bytes).digest()[:8], "big")
    rng = random.Random(seed)
    pool = [f for f in FOOD_CATALOG if meal_type in f["meal_types"] and _diet_ok(f, dietary_prefs, allergies)] or [
        f for f in FOOD_CATALOG if _diet_ok(f, dietary_prefs, allergies)
    ]
    # Region bias, not exclusion: local foods first, always some global options
    pool.sort(key=lambda f: (f["region"] != region, -f["kcal"]))
    picks = pool[: max(6, len(pool))]
    chosen = rng.sample(picks, k=min(3 if meal_type != "snack" else 2, len(picks)))
    return [
        _candidate_from_food(f, round(f["portion"] * rng.uniform(0.85, 1.15), 0), rng.uniform(0.35, 0.7))
        for f in chosen
    ]


def suggest_meals(
    meal_type: str,
    goals: list[str],
    dietary_prefs: list[str],
    allergies: list[str],
    region: str = "global",
) -> SuggestionsOut:
    """Rule-based meal suggestions with reasons. No LLM needed; every 'why' is derived from data."""
    catalog = _catalog_index()
    want_protein = "body_composition" in goals or "strength" in goals
    out: list[MealSuggestion] = []

    def is_ok(f: dict) -> bool:
        return _diet_ok(f, dietary_prefs, allergies) and (meal_type in f["meal_types"] or not f["meal_types"])

    combos: list[tuple[str, list[str]]] = [
        ("balanced plate", ["cooked_rice", "toor_dal", "mixed_veg_curry", "curd"]),
        ("protein-forward meal", ["roti", "paneer_raw", "spinach_cooked"]),
        ("light breakfast", ["oats_dry", "milk_whole", "banana"]),
        ("egg breakfast", ["boiled_egg", "wheat_bread", "coffee_black"]),
        ("post-training snack", ["greek_yogurt", "banana"]),
        ("high-protein veg dinner", ["soya_chunks_cooked", "brown_rice", "sambar"]),
    ]
    for title, ids in combos:
        foods = [catalog[i] for i in ids if i in catalog]
        if not foods or not all(is_ok(f) for f in foods):
            continue
        kcal = sum(f["kcal"] * f["portion"] / 100 for f in foods)
        whys = []
        if want_protein and sum(f["protein"] * f["portion"] / 100 for f in foods) >= 25:
            whys.append(
                f"~{sum(f['protein'] * f['portion'] / 100 for f in foods):.0f} g protein for your {goals[0] if goals else 'fitness'} goal"
            )
        if "low_sugar" in dietary_prefs:
            whys.append("no added-sugar items")
        whys.append("matches your dietary preferences" if dietary_prefs else "balanced macros")
        out.append(
            MealSuggestion(
                title=title.title(),
                why="; ".join(whys) + ".",
                foods=[
                    {
                        "name": f["name"],
                        "portion_label": f["portion_label"],
                        "kcal": round(f["kcal"] * f["portion"] / 100),
                    }
                    for f in foods
                ],
                kcal_estimate=round(kcal),
            )
        )

    if not out:  # extremely restricted prefs: show what remains
        any_foods = [f for f in FOOD_CATALOG if _diet_ok(f, dietary_prefs, allergies)][:4]
        if any_foods:
            kcal = sum(f["kcal"] * f["portion"] / 100 for f in any_foods)
            out.append(
                MealSuggestion(
                    title="Simple options that fit",
                    why="These match your current preferences and allergy list.",
                    foods=[
                        {
                            "name": f["name"],
                            "portion_label": f["portion_label"],
                            "kcal": round(f["kcal"] * f["portion"] / 100),
                        }
                        for f in any_foods
                    ],
                    kcal_estimate=round(kcal),
                )
            )

    return SuggestionsOut(
        suggestions=out[:6],
        filtered_for_allergies=allergies,
        note=SUGGESTION_NOTE,
    )
