"""Skin & hair journal agent — deliberately conservative.

This agent does NOT analyze skin/hair condition from photos (no clinical claims, no
before/after improvement claims). What it does:
- aggregates the user's own journal metadata (entry counts, dates, self-reported notes/tags)
- surfaces self-reported routine adherence and notes
- offers general care suggestions keyed to self-reported concerns
- always pairs output with lighting/angle uncertainty language and professional signposting
"""

from __future__ import annotations

from app.ai.provider import get_llm_provider
from app.schemas.common import CompareOut

UNCERTAINTY = (
    "Photos are affected by lighting, angle, and camera differences. Side-by-side comparisons here "
    "organize your own records — they do not measure or prove any change in skin or hair. "
    "For diagnosis or treatment, see a dermatologist."
)

CARE_SUGGESTIONS: dict[str, list[str]] = {
    "dryness": [
        "Consider a gentle, fragrance-free cleanser and follow with moisturizer while skin is still damp.",
        "Shorter, cooler showers and a humidifier in dry seasons help many people.",
    ],
    "oiliness": [
        "Cleansing twice a day with a mild cleanser is usually enough; over-washing can backfire.",
        "A lightweight, non-comedogenic moisturizer keeps barrier function supported.",
    ],
    "acne": [
        "Consistent, non-comedogenic routines beat frequent product switching.",
        "If breakouts are painful, persistent, or scarring, a dermatologist has effective options — that's their job, not an app's.",
    ],
    "hair_fall": [
        "Track shedding context (stress, diet, season, tight hairstyles) alongside photos — context helps a professional.",
        "If shedding is sudden or patchy, see a dermatologist rather than waiting.",
    ],
    "dandruff": [
        "Anti-dandruff shampoos with zinc pyrithione or ketoconazole are standard first-line options; consistency matters.",
    ],
    "sensitivity": [
        "Patch-test new products on the forearm for a few days before facial use.",
        "Fragrance and essential oils are common irritation sources for reactive skin.",
    ],
}

_SIGNPOST = "For diagnosis or treatment, see a dermatologist — app guidance is general care only."


def compare_entries(journal_type: str, entries: list[dict], from_date=None, to_date=None) -> CompareOut:
    """entries: [{captured_at, zone, notes, concern_tags, routine_steps}] sorted or not."""
    if from_date:
        entries = [e for e in entries if e["captured_at"] >= from_date]
    if to_date:
        entries = [e for e in entries if e["captured_at"] <= to_date]
    entries = sorted(entries, key=lambda e: e["captured_at"])
    if not entries:
        return CompareOut(
            summary=f"No {journal_type} journal entries in this range yet. Add one to start tracking.",
            entry_count=0,
            span_days=None,
            uncertainty_note=UNCERTAINTY,
        )
    span = (entries[-1]["captured_at"] - entries[0]["captured_at"]).days if len(entries) > 1 else 0
    with_notes = [e for e in entries if (e.get("notes") or "").strip()]
    tag_counts: dict[str, int] = {}
    for e in entries:
        for t in e.get("concern_tags") or []:
            tag_counts[t] = tag_counts.get(t, 0) + 1
    top_tag = max(tag_counts.items(), key=lambda kv: kv[1])[0] if tag_counts else None

    lines = [
        f"You logged {len(entries)} {journal_type} entries over {span} days.",
    ]
    if with_notes:
        lines.append(f"{len(with_notes)} entries include notes — your own words are the richest data here.")
    if top_tag:
        lines.append(f'Most frequent self-reported concern: "{top_tag}" ({tag_counts[top_tag]} entries).')
    lines.append(_SIGNPOST)

    return CompareOut(
        summary=" ".join(lines),
        entry_count=len(entries),
        span_days=span,
        uncertainty_note=UNCERTAINTY,
    )


def routine_suggestions(concern_tags: list[str]) -> list[str]:
    out: list[str] = []
    for tag in concern_tags:
        out.extend(CARE_SUGGESTIONS.get(tag, []))
    if not out:
        out = ["A simple routine — gentle cleanser, moisturizer, and daily sunscreen — covers most general-care needs."]
    return out


def explain_notes(notes: str, trace_id: str | None = None) -> str:
    """Optional LLM layer over the user's OWN notes. Defaults to a deterministic summary."""
    if not notes.strip():
        return "No notes recorded for this entry."
    provider = get_llm_provider()
    if provider.name != "demo-mock":
        parsed = provider.generate_json(
            system="Summarize the user's own skin/hair journal note in 1-2 supportive sentences. "
            'Return JSON: {"text": str}. No diagnosis, no product recommendations.',
            user=notes[:1500],
            trace_id=trace_id,
        )
        if parsed and isinstance(parsed.get("text"), str):
            return parsed["text"]
    first = notes.strip().splitlines()[0]
    return f'You noted: "{first[:160]}"' + (
        f" (+{len(notes.strip().splitlines()) - 1} more lines)" if len(notes.strip().splitlines()) > 1 else ""
    )
