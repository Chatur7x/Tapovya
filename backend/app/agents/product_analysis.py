"""Product / ingredient analysis agent.

Pipeline (deterministic core, optional external data):
1. Acquire label data: user-entered ingredient text, or optional Open Food Facts lookup by barcode.
2. Parse the ingredient list (split, normalize, strip percentage annotations).
3. Match against the local ingredient KB -> allergens, added sugars, irritants, unknowns.
4. Suggest rule-based alternatives; never product-specific health claims.
5. If nothing analyzable: return status="insufficient_data" honestly.
"""

from __future__ import annotations

import re
from datetime import UTC, datetime

import httpx

from app.agents.safety import sanitize_agent_text
from app.data.ingredient_kb import ALLERGEN_LABELS, INGREDIENT_KB
from app.schemas.common import IngredientFinding, ProductAlternative, ProductAnalysis, ProductAnalyzeIn

DISCLAIMER = (
    "Ingredient analysis is informational, based on the label text provided and a fixed reference "
    "knowledge base. It is not a safety verdict — all substances are chemicals; what matters is "
    "concentration, your allergies, and your skin's tolerance. Check with a professional for medical decisions."
)

# Alias lookup built once: alias -> slug
_ALIAS_INDEX: dict[str, str] = {}
for _slug, _entry in INGREDIENT_KB.items():
    for _alias in [_entry["name"].lower()] + [a.lower() for a in _entry.get("aliases", [])]:
        _ALIAS_INDEX[_alias] = _slug

_PAREN = re.compile(r"\((\d+(?:\.\d+)?%?)\)")
_SPLIT = re.compile(r"[,;•·]| and (?=[a-z])", re.IGNORECASE)


def parse_ingredient_list(text: str) -> list[str]:
    """Split a label's ingredient statement into normalized names."""
    cleaned = _PAREN.sub(" ", text)
    cleaned = cleaned.replace("contains:", " ").replace("ingredients:", " ")
    parts = [p.strip(" .-\t") for p in _SPLIT.split(cleaned)]
    return [p for p in parts if len(p) > 1][:80]


def match_ingredient(name: str) -> IngredientFinding:
    lowered = name.lower().strip()
    slug = _ALIAS_INDEX.get(lowered)
    if slug is None:
        # substring match for entries like "roasted peanuts" -> peanuts
        for alias, s in _ALIAS_INDEX.items():
            if len(alias) > 4 and alias in lowered:
                slug = s
                break
    if slug is None:
        return IngredientFinding(name=name, matched=False, note="Not in the reference knowledge base — no guess made.")
    entry = INGREDIENT_KB[slug]
    return IngredientFinding(
        name=entry["name"],
        matched=True,
        category=entry.get("category", "other"),
        allergen_group=entry.get("allergen"),
        is_added_sugar=bool(entry.get("added_sugar")),
        irritant=bool(entry.get("irritant")),
        note=entry.get("note"),
    )


def _alternatives_for(findings: list[IngredientFinding], first_is_refined_grain: bool) -> list[ProductAlternative]:
    out: list[ProductAlternative] = []
    added = [f for f in findings if f.is_added_sugar]
    if len(added) >= 3:
        out.append(
            ProductAlternative(
                title="Compare with a lower-sugar version",
                why=f"{len(added)} added-sugar entries appear in this label ({', '.join(f.name for f in added[:3])}...). "
                "A version with fewer sweeteners lowers added-sugar intake.",
            )
        )
    if any("hydrogenated" in (f.name or "").lower() for f in findings):
        out.append(
            ProductAlternative(
                title="Look for non-hydrogenated fat versions",
                why="Partially hydrogenated oils can contain trans fats; many similar products use regular oils instead.",
            )
        )
    if first_is_refined_grain:
        out.append(
            ProductAlternative(
                title="Try a whole-grain version",
                why="The first ingredient is a refined grain, so it is the largest component. Whole-grain versions retain fiber.",
            )
        )
    if any(f.name == "Sodium metabisulphite" for f in findings):
        out.append(
            ProductAlternative(
                title="Consider fresh or frozen versions",
                why="Sulphite preservatives bother sensitive individuals; fresh or frozen versions of the same food usually omit them.",
            )
        )
    if any(f.category == "flavouring" and f.name == "Fragrance/parfum" for f in findings):
        out.append(
            ProductAlternative(
                title="Fragrance-free variants",
                why="Fragrance is a common irritation source; fragrance-free variants exist for most categories.",
            )
        )
    return out


def analyze_product(payload: ProductAnalyzeIn, off_client: OpenFoodFactsClient | None = None) -> ProductAnalysis:
    now = datetime.now(UTC)

    ingredient_text = (payload.ingredient_text or "").strip()
    source = "user_entry"
    product_name = payload.product_name
    barcode = payload.barcode

    if not ingredient_text and barcode and off_client is not None:
        off = off_client.fetch(barcode)
        if off:
            ingredient_text = off.get("ingredients_text") or ""
            product_name = product_name or off.get("product_name")
            source = "openfoodfacts"

    if not ingredient_text:
        return ProductAnalysis(
            status="insufficient_data",
            source=source,
            analyzed_at=now,
            product_name=product_name,
            barcode=barcode,
            ingredients=[],
            disclaimer="Not enough data to analyze this product. No barcode match was used and no ingredient text was provided. "
            "You can type the ingredient list from the label to get an analysis.",
        )

    names = parse_ingredient_list(ingredient_text)
    findings = [match_ingredient(n) for n in names]
    matched = [f for f in findings if f.matched]
    allergen_hits = sorted(
        {ALLERGEN_LABELS.get(f.allergen_group or "", f.allergen_group or "") for f in matched if f.allergen_group}
    )
    added_sugars = [f.name for f in matched if f.is_added_sugar]
    first_is_refined = (
        bool(matched) and matched[0].category == "grain" and "whole" not in (findings[0].name or "").lower()
    )
    alternatives = _alternatives_for(matched, first_is_refined)

    return ProductAnalysis(
        status="analyzed",
        source=source,
        analyzed_at=now,
        product_name=product_name,
        barcode=barcode,
        ingredients=findings,
        allergen_hits=allergen_hits,
        added_sugars=added_sugars,
        unknown_count=sum(1 for f in findings if not f.matched),
        total_ingredients=len(findings),
        alternatives=alternatives,
        data_freshness=f"Analyzed at {now.strftime('%Y-%m-%d %H:%M UTC')} from {'Open Food Facts' if source == 'openfoodfacts' else 'user-entered label text'}.",
        disclaimer=sanitize_agent_text(DISCLAIMER),
    )


class OpenFoodFactsClient:
    """Optional barcode lookup against the public Open Food Facts database.

    Disabled unless TAPOVYA_OPENFOODFACTS_ENABLED=true. Failures degrade to
    user-entry analysis — never an error for the user.
    """

    def __init__(self, enabled: bool = False, timeout_s: float = 5.0, transport=None):
        self.enabled = enabled
        self._timeout_s = timeout_s
        self._transport = transport  # httpx.MockTransport for tests

    def fetch(self, barcode: str) -> dict | None:
        if not self.enabled:
            return None
        try:
            with httpx.Client(transport=self._transport, timeout=self._timeout_s) as client:
                resp = client.get(
                    f"https://world.openfoodfacts.org/api/v2/product/{barcode}.json",
                    headers={"User-Agent": "Tapovya/1.0 (prototype)"},
                )
                resp.raise_for_status()
                data = resp.json()
                if data.get("status") == 1:
                    p = data.get("product", {})
                    return {
                        "product_name": p.get("product_name") or None,
                        "ingredients_text": p.get("ingredients_text") or "",
                    }
        except httpx.HTTPError:
            return None
        return None
