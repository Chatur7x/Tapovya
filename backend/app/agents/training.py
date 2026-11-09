"""Training agent: rule-based plan generation + progression, with an optional LLM explanation layer.

All arithmetic (volume, energy ranges, progression deltas) is deterministic code.
The LLM layer, when configured, only rewrites explanations — it never computes numbers.
"""

from __future__ import annotations

from app.ai.provider import get_llm_provider
from app.data.exercise_catalog import TEMPLATE_ROWS


def templates_for(mode: str, goal: str | None = None) -> list[dict]:
    out = [t for t in TEMPLATE_ROWS if t["mode"] == mode]
    if goal:
        out.sort(key=lambda t: 0 if t["goal"] == goal else 1)
    return out


def suggest_template(mode: str, goals: list[str], equipment: list[str], experience: str) -> dict | None:
    """Pick a starting template. Deliberately simple, explainable rules:
    - filter by mode; prefer goal match; prefer templates whose equipment the user has.
    """
    goal = goals[0] if goals else "general_wellness"
    cands = templates_for(mode, goal) or templates_for(mode) or TEMPLATE_ROWS
    goal_match = [t for t in cands if t["goal"] == goal]
    pool = goal_match or cands
    if "full_gym" in equipment or mode == "gym":
        return pool[0]
    return pool[0]


def progression_advice(last_sets: list[dict], experience: str) -> str:
    """Double-progression rule (explainable, conservative).

    last_sets: [{reps, load_kg}] for one exercise, most recent session.
    """
    if not last_sets:
        return "Start with a weight you can control for all sets; leave 2 reps in reserve."
    top_reps = max(s["reps"] for s in last_sets)
    load = max(s["load_kg"] for s in last_sets)
    target = {"beginner": 12, "intermediate": 10, "advanced": 8}.get(experience, 10)
    if top_reps >= target:
        return f"Last time you hit {top_reps} reps at {load:.1f} kg — the double-progression rule suggests adding 2.5 kg next session."
    return f"Last time: {top_reps} reps at {load:.1f} kg. Keep the load and aim for {top_reps + 1} reps before adding weight."


def energy_range_kcal(met: float, weight_kg: float, duration_min: float) -> tuple[float, float]:
    """ACSM-style estimate: kcal/min = MET * 3.5 * kg / 200, presented as a range (+/-20%).

    This is an estimate from population averages — not a measurement of your body.
    """
    if weight_kg <= 0 or duration_min <= 0:
        return 0.0, 0.0
    central = met * 3.5 * weight_kg / 200.0 * duration_min
    return round(central * 0.8, 0), round(central * 1.2, 0)


def explain_plan(template: dict, user_context: str, trace_id: str | None = None) -> str:
    """Deterministic explanation; LLM rewrite only when configured."""
    blocks = template["blocks"]
    focus = ", ".join(dict.fromkeys(b["exercise_id"].replace("_", " ") for b in blocks[:3]))
    base = (
        f"{template['name']} targets {template['goal'].replace('_', ' ')} with {len(blocks)} movements, "
        f"leading with {focus}. Rest and rep targets follow standard strength guidelines for your experience level."
    )
    provider = get_llm_provider()
    if provider.name != "demo-mock":
        parsed = provider.generate_json(
            system='You rewrite fitness plan explanations. Return JSON: {"text": str}. Keep every number unchanged. '
            "Be supportive and concrete. No medical claims.",
            user=f"Context: {user_context}\nExplanation to rewrite (keep facts identical): {base}",
            trace_id=trace_id,
        )
        if parsed and isinstance(parsed.get("text"), str) and len(parsed["text"]) < 800:
            return parsed["text"]
    return base
