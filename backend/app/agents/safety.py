"""Safety & quality gate. Runs on every agent output before it reaches a user.

Checks:
- allergy conflicts between user's stored allergies and meal/product content
- implausible nutrition numbers (calorie/macro cross-checks, daily bounds)
- banned marketing/claim phrases ("chemical free", "clinically proven", "verified", ...)
- missing evidence markers
"""

from __future__ import annotations

import re

from app.core.errors import ApiError
from app.schemas.common import FoodCandidate, IngredientFinding

# Never shown as a factual classification. Everything is chemicals.
BANNED_PHRASES = [
    "chemical free",
    "chemical-free",
    "toxin free",
    "toxin-free",
    "toxins",
    "clean beauty",
    "clinically proven",
    "guaranteed results",
    "miracle",
    "cure",
    "detox",
    "proven to",
    "100% safe",
    "completely safe",
    "verified workout",
    "certified healthy",
]

_MEDICAL_ADVICE = re.compile(r"\b(diagnos|prescri|medication for|treat your|cure[sd]?)\b", re.IGNORECASE)


def find_banned_phrases(text: str) -> list[str]:
    lowered = text.lower()
    return [p for p in BANNED_PHRASES if p in lowered]


def sanitize_agent_text(text: str) -> str:
    """Strip banned claim language; return cleaned text."""
    cleaned = text
    for phrase in find_banned_phrases(text):
        cleaned = re.sub(re.escape(phrase), "check measurable attributes instead", cleaned, flags=re.IGNORECASE)
    return cleaned


def check_medical_claim(text: str) -> bool:
    return bool(_MEDICAL_ADVICE.search(text))


def allergy_conflicts(
    allergies: list[str], candidates: list[FoodCandidate], catalog_tags: dict[str, list[str]]
) -> list[str]:
    """Return allergen labels present in the user's allergy list that conflict with candidate foods.

    catalog_tags: food_id -> tags (e.g. ["vegetarian","milk"]).
    """
    hits: set[str] = set()
    for cand in candidates:
        tags = catalog_tags.get(cand.food_id or "", [])
        for tag in tags:
            if tag in allergies:
                hits.add(tag)
        # Name-level fallback for custom foods
        name = cand.food_name.lower()
        for a in allergies:
            if a.replace("_", " ") in name:
                hits.add(a)
    return sorted(hits)


def check_nutrition_plausibility(kcal: float, protein_g: float, carbs_g: float, fat_g: float) -> list[str]:
    """Cross-check macro energy vs stated kcal (4/4/9 kcal per g). Returns warning strings."""
    warnings: list[str] = []
    from_macros = protein_g * 4 + carbs_g * 4 + fat_g * 9
    if from_macros > 0:
        diff = abs(from_macros - kcal) / max(from_macros, kcal)
        if diff > 0.35:
            warnings.append(f"Stated kcal ({kcal:.0f}) differs from macro-derived ({from_macros:.0f}) by {diff:.0%}.")
    if kcal < 0 or protein_g < 0 or carbs_g < 0 or fat_g < 0:
        warnings.append("Negative nutrition values found.")
    if kcal > 5000:
        warnings.append("Single-item kcal above 5000 — please double-check the portion.")
    return warnings


def check_daily_kcal(total_kcal: float) -> list[str]:
    """Supportive bounds — never judgemental, never encouraging restriction."""
    warnings: list[str] = []
    if total_kcal < 800:
        warnings.append("Logged intake is very low today. Consider whether anything is missing.")
    if total_kcal > 5000:
        warnings.append("Logged intake is very high today — a portion may need review.")
    return warnings


def guard_product_result(ingredients: list[IngredientFinding]) -> None:
    """Hard fail on internally inconsistent analysis (claims 'analyzed' with nothing analyzed)."""
    if not ingredients:
        raise ApiError(
            "insufficient_data",
            "No ingredients could be analyzed. Enter the label text manually or try again with a clearer photo.",
            status_code=422,
        )
