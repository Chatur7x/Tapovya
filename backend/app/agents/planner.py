"""Planner/orchestrator: routes coach questions, assembles context, returns one grounded reply.

Every statement in a coach reply carries a grounding label:
- user_data      — derived from the user's own logged records
- general_guidance — general fitness/nutrition knowledge
- estimate       — a computed approximation (clearly bounded)

Deterministic intent routing (keyword-based) + rule-based answers by default.
LLM only when configured; failures degrade to rules.
"""

from __future__ import annotations

from datetime import UTC, datetime, timedelta

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.agents.safety import sanitize_agent_text
from app.agents.training import energy_range_kcal, progression_advice
from app.ai.provider import get_llm_provider
from app.models.coach import CoachMessage
from app.models.meal import Meal, MealItem
from app.models.training import Session as TrainingSession
from app.schemas.common import CoachAction, CoachReply, Grounding


def _now() -> datetime:
    return datetime.now(UTC)


def weekly_context(db: Session, user_id: str, days: int = 7) -> dict:
    """Deterministic aggregation of the user's own records. All numbers come from here, never an LLM."""
    since = _now() - timedelta(days=days)
    sessions = (
        db.execute(
            select(TrainingSession).where(
                TrainingSession.user_id == user_id,
                TrainingSession.deleted_at.is_(None),
                TrainingSession.started_at >= since,
            )
        )
        .scalars()
        .all()
    )
    meals = (
        db.execute(select(Meal).where(Meal.user_id == user_id, Meal.deleted_at.is_(None), Meal.logged_at >= since))
        .scalars()
        .all()
    )
    meal_ids = [m.id for m in meals]
    items: list[MealItem] = []
    if meal_ids:
        items = db.execute(select(MealItem).where(MealItem.meal_id.in_(meal_ids))).scalars().all()

    done = [s for s in sessions if s.status == "completed"]
    volume = sum(s.total_volume_kg for s in done)
    duration = sum(s.duration_min for s in done)
    kcal_by_day: dict[str, float] = {}
    item_by_meal = {}
    for it in items:
        item_by_meal.setdefault(it.meal_id, []).append(it)
    for m in meals:
        day = m.logged_at.date().isoformat()
        kcal_by_day[day] = kcal_by_day.get(day, 0.0) + sum(i.kcal for i in item_by_meal.get(m.id, []))
    days_logged = len(kcal_by_day)
    avg_kcal = round(sum(kcal_by_day.values()) / days_logged) if days_logged >= 2 else None
    return {
        "sessions_total": len(sessions),
        "sessions_completed": len(done),
        "volume_kg": round(volume, 1),
        "duration_min": round(duration, 1),
        "meals_logged": len(meals),
        "meals_days": days_logged,
        "avg_kcal_per_day": avg_kcal,
        "first_session": min((s.started_at for s in sessions), default=None),
    }


def _adherence_line(ctx: dict) -> Grounding:
    if ctx["sessions_completed"] == 0:
        return Grounding(
            statement="No completed workouts in the last 7 days — a short session today builds the streak back.",
            source="user_data",
        )
    return Grounding(
        statement=(
            f"You completed {ctx['sessions_completed']} workouts in the last 7 days "
            f"({ctx['duration_min']:.0f} min, {ctx['volume_kg']:.0f} kg total volume)."
        ),
        source="user_data",
    )


def _nutrition_line(ctx: dict) -> Grounding:
    if ctx["avg_kcal_per_day"] is None:
        return Grounding(
            statement="Not enough logged meals yet for a pattern read — logging 2+ days enables daily estimates.",
            source="user_data",
        )
    return Grounding(
        statement=f"Average intake across {ctx['meals_days']} logged days: ~{ctx['avg_kcal_per_day']} kcal/day (estimate from your confirmed items).",
        source="estimate",
    )


INTENTS = {
    "progress": ["progress", "how am i doing", "week", "review", "streak", "adherence"],
    "nutrition": ["eat", "food", "meal", "diet", "protein", "calorie", "kcal"],
    "training": ["workout", "train", "exercise", "plan", "routine", "sets", "reps", "rest"],
    "energy": ["calories burned", "burn", "energy", "kcal burn"],
    "skin": ["skin", "hair", "face", "routine", "scalp", "acne", "dandruff"],
    "help": ["help", "what can you", "features"],
}


def classify_intent(text: str) -> str:
    lowered = text.lower()
    for intent, keywords in INTENTS.items():
        if any(k in lowered for k in keywords):
            return intent
    return "general"


def answer(db: Session, user_id: str, text: str, profile: dict | None = None) -> CoachReply:
    """The single user-facing coach. Routes, aggregates, answers with grounding."""
    ctx = weekly_context(db, user_id)
    intent = classify_intent(text)
    grounds: list[Grounding] = []
    actions: list[CoachAction] = []

    if intent == "progress":
        grounds.append(_adherence_line(ctx))
        grounds.append(_nutrition_line(ctx))
        grounds.append(
            Grounding(
                statement="Want the visual trends? Progress shows volume, duration, and meal patterns from your records.",
                source="general_guidance",
            )
        )
        actions.append(CoachAction(label="Open progress", target="progress"))
    elif intent == "nutrition":
        grounds.append(_nutrition_line(ctx))
        grounds.append(
            Grounding(
                statement="For meal ideas, Food → Suggestions adapts to your goals, diet, and allergy list.",
                source="general_guidance",
            )
        )
        actions.append(CoachAction(label="See suggestions", target="food/suggestions"))
    elif intent == "training":
        grounds.append(_adherence_line(ctx))
        last = db.execute(
            select(TrainingSession)
            .where(
                TrainingSession.user_id == user_id,
                TrainingSession.status == "completed",
                TrainingSession.deleted_at.is_(None),
            )
            .order_by(TrainingSession.started_at.desc())
            .limit(1)
        ).scalar_one_or_none()
        if last:
            grounds.append(
                Grounding(
                    statement=f"Your latest session: “{last.title}” on {last.started_at.date().isoformat()} "
                    f"({last.duration_min:.0f} min).",
                    source="user_data",
                )
            )
        grounds.append(
            Grounding(
                statement=progression_advice([], (profile or {}).get("experience_level", "beginner")),
                source="general_guidance",
            )
        )
        actions.append(CoachAction(label="Start today's workout", target="train"))
    elif intent == "energy":
        weight = (profile or {}).get("weight_kg") or 70.0
        lo, hi = energy_range_kcal(6.0, weight, 45)
        grounds.append(
            Grounding(
                statement=f"A typical 45-minute mixed workout burns roughly {lo:.0f}–{hi:.0f} kcal for someone around {weight:.0f} kg (MET-based estimate, not a measurement).",
                source="estimate",
            )
        )
        grounds.append(
            Grounding(
                statement="Your logged sessions record duration; energy ranges are estimated with the MET formula in docs/calculations.md.",
                source="general_guidance",
            )
        )
    elif intent == "skin":
        grounds.append(
            Grounding(
                statement="Skin & hair journals store your photos locally and compare them side-by-side. Photos are affected by lighting and angle — comparisons don't prove change.",
                source="general_guidance",
            )
        )
        actions.append(CoachAction(label="Open skin & hair", target="skinhair"))
    elif intent == "help":
        grounds.extend(
            [
                Grounding(
                    statement="I can explain your training progress, meal patterns, product scans, and skin/hair journal — all from your own records.",
                    source="general_guidance",
                ),
                Grounding(
                    statement="Everything I say is labeled: your data, general guidance, or an estimate.",
                    source="general_guidance",
                ),
            ]
        )
    else:
        grounds.append(_adherence_line(ctx))
        grounds.append(
            Grounding(
                statement="Ask me about your training week, meals, products, or skin & hair journal.",
                source="general_guidance",
            )
        )

    text_out = "\n".join(g.statement for g in grounds)

    # Optional LLM polish — only rewrites, never recomputes; falls back silently on ANY failure.
    provider = get_llm_provider()
    trace_id = None
    if provider.name != "demo-mock":
        try:
            parsed = provider.generate_json(
                system=(
                    "You are the Tapovya Coach. Rewrite the given grounded statements into a warm, concise reply. "
                    'Return JSON: {"text": str}. Keep every number and label exactly. No medical advice, no '
                    "restriction encouragement, no 'verified/clinically proven' claims."
                ),
                user=f"Grounded statements:\n{text_out}\nUser question: {text}",
                trace_id=user_id[:8],
            )
            if parsed and isinstance(parsed.get("text"), str) and 0 < len(parsed["text"]) < 1200:
                text_out = sanitize_agent_text(parsed["text"])
        except Exception:  # noqa: BLE001 — model failure must degrade to the deterministic reply
            pass

    return CoachReply(text=sanitize_agent_text(text_out), grounding=grounds, actions=actions, trace_id=trace_id)


def persist(db: Session, user_id: str, reply: CoachReply) -> CoachMessage:
    msg = CoachMessage(
        user_id=user_id,
        role="coach",
        text=reply.text,
        grounding=[g.model_dump() for g in reply.grounding],
        actions=[a.model_dump() for a in reply.actions],
        trace_id=reply.trace_id,
    )
    db.add(msg)
    db.flush()
    return msg


def weekly_review(db: Session, user_id: str, week_start: datetime) -> dict:
    """Deterministic weekly review with citations into the user's own records."""
    week_end = week_start + timedelta(days=7)
    sessions = (
        db.execute(
            select(TrainingSession).where(
                TrainingSession.user_id == user_id,
                TrainingSession.deleted_at.is_(None),
                TrainingSession.started_at >= week_start,
                TrainingSession.started_at < week_end,
            )
        )
        .scalars()
        .all()
    )
    meals = (
        db.execute(
            select(Meal).where(
                Meal.user_id == user_id,
                Meal.deleted_at.is_(None),
                Meal.logged_at >= week_start,
                Meal.logged_at < week_end,
            )
        )
        .scalars()
        .all()
    )
    done = [s for s in sessions if s.status == "completed"]
    volume = sum(s.total_volume_kg for s in done)
    duration = sum(s.duration_min for s in done)
    kcal_days: dict[str, float] = {}
    for m in meals:
        kcal_days[m.logged_at.date().isoformat()] = kcal_days.get(m.logged_at.date().isoformat(), 0.0)
    item_rows = {}
    if meals:
        rows = db.execute(select(MealItem).where(MealItem.meal_id.in_([m.id for m in meals]))).scalars().all()
        for r in rows:
            item_rows.setdefault(r.meal_id, []).append(r)
    for m in meals:
        day = m.logged_at.date().isoformat()
        kcal_days[day] = kcal_days.get(day, 0.0) + sum(i.kcal for i in item_rows.get(m.id, []))
    logged_days = len(kcal_days)
    avg_kcal = round(sum(kcal_days.values()) / logged_days) if logged_days >= 2 else None

    metrics = {
        "week_start": week_start.date().isoformat(),
        "sessions_done": len(done),
        "sessions_planned": 3,
        "adherence_pct": round(100.0 * len(done) / 3) if done else 0.0,
        "volume_kg": round(volume, 1),
        "duration_min": round(duration, 1),
        "meals_logged_days": logged_days,
        "avg_kcal_per_day": avg_kcal,
        "photo_entries": 0,
    }

    review_lines: list[str] = []
    if done:
        review_lines.append(
            f"You trained {len(done)} of 3 planned sessions ({metrics['adherence_pct']:.0f}% adherence), "
            f"{duration:.0f} minutes and {volume:.0f} kg of total volume."
        )
        dates = ", ".join(s.started_at.strftime("%b %d") for s in sorted(done, key=lambda s: s.started_at))
        review_lines.append(f"Session dates: {dates}.")
    else:
        review_lines.append("No completed sessions this week — a fresh week starts now.")
    if avg_kcal is not None:
        review_lines.append(f"Meals were logged on {logged_days} days, averaging ~{avg_kcal} kcal/day (estimate).")
    else:
        review_lines.append("Fewer than 2 days of meals logged — daily nutrition estimates need more data.")

    citations = [
        {
            "ref_type": "session",
            "ref_id": s.id,
            "date": s.started_at.date().isoformat(),
            "detail": f"{s.title} — {s.duration_min:.0f} min, {s.total_volume_kg:.0f} kg volume",
        }
        for s in sorted(done, key=lambda s: s.started_at)
    ]

    return {"metrics": metrics, "review_text": " ".join(review_lines), "citations": citations}
