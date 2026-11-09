"""Demo seed: a demo user with three weeks of realistic, synthetic history.

Run: python -m app.seed   (idempotent: skips if demo user exists)
"""

from __future__ import annotations

import random
from datetime import UTC, datetime, timedelta

from sqlalchemy import func, select

from app.core.security import hash_password
from app.data.exercise_catalog import TEMPLATE_ROWS, exercise_rows
from app.data.food_catalog import catalog_rows
from app.data.ingredient_kb import INGREDIENT_KB
from app.db.session import SessionLocal
from app.models.coach import CoachMessage
from app.models.meal import FoodCatalogEntry, Meal, MealItem
from app.models.product import IngredientKBRow, ProductScan
from app.models.skinhair import SkinHairEntry
from app.models.training import Exercise, Session, SetLog, WorkoutTemplate
from app.models.user import Consent, Preference, Profile, User

DEMO_EMAIL = "demo@tapovya.app"
DEMO_PASSWORD = "demo-tapovya-2026"


def ensure_reference_data() -> None:
    """Idempotently load global reference data (catalogs) — safe on every startup."""
    db = SessionLocal()
    try:
        if db.execute(select(func.count()).select_from(Exercise)).scalar() == 0:
            db.add_all([Exercise(**r) for r in exercise_rows()])
        if db.execute(select(func.count()).select_from(FoodCatalogEntry)).scalar() == 0:
            db.add_all([FoodCatalogEntry(**r) for r in catalog_rows()])
        if db.execute(select(func.count()).select_from(WorkoutTemplate)).scalar() == 0:
            db.add_all([WorkoutTemplate(**t) for t in TEMPLATE_ROWS])
        if db.execute(select(func.count()).select_from(IngredientKBRow)).scalar() == 0:
            db.add_all(
                [
                    IngredientKBRow(
                        id=slug,
                        name=e["name"],
                        aliases=e.get("aliases", []),
                        category=e.get("category", "other"),
                        allergen_group=e.get("allergen"),
                        is_added_sugar=bool(e.get("added_sugar")),
                        irritant_note=e.get("note") if e.get("irritant") else None,
                        note=e.get("note"),
                    )
                    for slug, e in INGREDIENT_KB.items()
                ]
            )
        db.commit()
    finally:
        db.close()


def _now() -> datetime:
    return datetime.now(UTC)


def seed() -> dict:
    db = SessionLocal()
    try:
        existing = db.execute(select(User).where(User.email == DEMO_EMAIL)).scalar_one_or_none()
        if existing:
            return {"status": "skipped", "reason": "demo user exists", "email": DEMO_EMAIL}

        user = User(
            email=DEMO_EMAIL, display_name="Demo Athlete", password_hash=hash_password(DEMO_PASSWORD), is_demo=True
        )
        db.add(user)
        db.flush()

        db.add(
            Profile(
                user_id=user.id,
                sex="undisclosed",
                birth_year=1996,
                height_cm=172.0,
                weight_kg=68.0,
                experience_level="intermediate",
                units="metric",
            )
        )
        db.add(
            Preference(
                user_id=user.id,
                goals=["strength", "conditioning"],
                activity_level="active",
                dietary_prefs=["vegetarian"],
                allergies=["peanuts"],
                equipment=["bodyweight", "dumbbells", "pull_up_bar"],
                region="indian",
            )
        )
        for kind, granted in [
            ("camera_use", True),
            ("media_storage_local", True),
            ("cloud_image_analysis", False),
            ("notifications", True),
        ]:
            db.add(Consent(user_id=user.id, kind=kind, granted=granted))

        rng = random.Random(42)
        now = _now()

        # --- 3 weeks of training history (12 sessions, some skipped)
        tpl = {t["id"]: t for t in TEMPLATE_ROWS}
        plan = ["gym_strength_full_body_a", "home_full_body_bw", "conditioning_intervals"] * 3
        exercise_by_id = {e["id"]: e for e in exercise_rows()}
        for week in range(3):
            for day_off in range(3):
                day = now - timedelta(days=(2 - week) * 7 + day_off * 2 + 1)
                if rng.random() < 0.15:
                    continue  # missed session — realistic adherence
                t = tpl[plan[(week * 3 + day_off) % len(plan)]]
                duration = rng.uniform(38, 62)
                started = day.replace(hour=rng.choice([7, 8, 18, 19]), minute=15, second=0, microsecond=0)
                vol = 0.0
                s = Session(
                    user_id=user.id,
                    template_id=t["id"],
                    mode=t["mode"],
                    title=t["name"],
                    started_at=started,
                    ended_at=started + timedelta(minutes=duration),
                    status="completed",
                    duration_min=round(duration, 1),
                    avg_rpe=round(rng.uniform(6.0, 8.5), 1),
                )
                s.title = t["name"]
                db.add(s)
                db.flush()
                for bi, b in enumerate(t["blocks"]):
                    ex = exercise_by_id[b["exercise_id"]]
                    base_load = 8.0 if ex["equipment"] == "bodyweight" else rng.uniform(20, 60)
                    for si in range(b["sets"]):
                        reps = int(str(b["reps"]).split("-")[0]) if "s" not in b["reps"] else 0
                        load = round(base_load + week * 2.5 + rng.uniform(-2, 2), 1)
                        vol += reps * load
                        db.add(
                            SetLog(
                                user_id=user.id,
                                session_id=s.id,
                                exercise_id=b["exercise_id"],
                                set_index=si,
                                reps=reps,
                                load_kg=load,
                                rpe=round(rng.uniform(5.5, 8.5), 1),
                                rest_sec=b["rest_sec"],
                                completed_at=started + timedelta(minutes=5 + bi * 8 + si * 2),
                                source="manual",
                            )
                        )
                s.total_volume_kg = round(vol, 1)
                s.energy_kcal_low, s.energy_kcal_high = (
                    round(duration * 6 * 3.5 * 68 / 200 * 0.8),
                    round(duration * 6 * 3.5 * 68 / 200 * 1.2),
                )

        # --- meal history (last 10 days)
        foods = catalog_rows()
        by_meal = {
            "breakfast": ["idli", "oats_dry", "poha", "boiled_egg"],
            "lunch": ["cooked_rice", "toor_dal", "curd", "roti", "paneer_raw", "sambar"],
            "dinner": ["roti", "mixed_veg_curry", "soya_chunks_cooked", "khichdi"],
            "snack": ["banana", "sprout_salad", "almonds", "greek_yogurt"],
        }
        for d in range(10):
            day = now - timedelta(days=d)
            for meal_type, ids in by_meal.items():
                if meal_type in ("lunch", "dinner") and rng.random() < 0.1:
                    continue
                if meal_type == "snack" and rng.random() < 0.5:
                    continue
                m = Meal(
                    user_id=user.id,
                    logged_at=day.replace(
                        hour={"breakfast": 8, "lunch": 13, "dinner": 20, "snack": 17}[meal_type],
                        minute=0,
                        second=0,
                        microsecond=0,
                    ),
                    meal_type=meal_type,
                    status="confirmed",
                    source="manual" if rng.random() < 0.6 else "photo",
                )
                db.add(m)
                db.flush()
                for fid in rng.sample(ids, k=min(len(ids), rng.choice([2, 3]))):
                    f = next(x for x in foods if x["id"] == fid)
                    portion = f["typical_portion_g"] * rng.uniform(0.8, 1.2)
                    scale = portion / 100
                    db.add(
                        MealItem(
                            user_id=user.id,
                            meal_id=m.id,
                            food_name=f["name"],
                            food_id=fid,
                            portion_g=round(portion),
                            kcal=round(f["kcal_100g"] * scale),
                            protein_g=round(f["protein_g_100g"] * scale, 1),
                            carbs_g=round(f["carbs_g_100g"] * scale, 1),
                            fat_g=round(f["fat_g_100g"] * scale, 1),
                            confidence=None if m.source == "manual" else 0.55,
                            source="user_confirmed",
                        )
                    )

        # --- skin & hair journal
        for d in [0, 3, 7, 10, 14]:
            db.add(
                SkinHairEntry(
                    user_id=user.id,
                    journal_type="skin",
                    captured_at=now - timedelta(days=d),
                    zone="face",
                    lighting_note=rng.choice(["evening lamp, left side", "morning window light", "bathroom light"]),
                    notes=[
                        "Skin feels less dry after switching moisturizer.",
                        "Small breakout on forehead.",
                        "Noticed dullness this week.",
                        "",
                        "Post-run flush.",
                    ][d % 5],
                    routine_steps=["cleanser", "moisturizer", "spf"][: rng.choice([2, 3])],
                    concern_tags=["dryness"] if d % 2 == 0 else [],
                )
            )
        for d in [1, 8, 15]:
            db.add(
                SkinHairEntry(
                    user_id=user.id,
                    journal_type="hair",
                    captured_at=now - timedelta(days=d),
                    zone="scalp",
                    notes="Shedding seems seasonal.",
                    routine_steps=["shampoo"],
                    concern_tags=["hair_fall"],
                )
            )

        # --- one product scan
        db.add(
            ProductScan(
                user_id=user.id,
                scanned_at=now - timedelta(days=2),
                product_name="Demo muesli bar",
                source="user_entry",
                status="analyzed",
                input_text="oats, glucose syrup, almonds, palm oil, honey, salt",
                result={
                    "ingredients": [
                        {"name": "Rolled oats (dry)", "matched": True, "category": "grain"},
                        {"name": "Glucose", "matched": True, "category": "sweetener", "is_added_sugar": True},
                        {"name": "Almonds", "matched": True, "category": "nut", "allergen_group": "tree_nuts"},
                        {"name": "Palm oil", "matched": True, "category": "fat"},
                        {"name": "Honey", "matched": True, "category": "sweetener", "is_added_sugar": True},
                        {"name": "Salt", "matched": True, "category": "mineral"},
                    ],
                    "allergen_hits": ["tree nuts"],
                    "added_sugars": ["Glucose", "Honey"],
                    "alternatives": [
                        {
                            "title": "Compare with a lower-sugar version",
                            "why": "Multiple added-sugar entries appear in this label.",
                        }
                    ],
                },
            )
        )

        db.add(
            CoachMessage(
                user_id=user.id,
                role="coach",
                created_at=now,
                text="Welcome to your demo history — 3 weeks of synthetic training, meals, and journal entries.",
                grounding=[],
                actions=[],
            )
        )
        db.commit()
        return {"status": "seeded", "email": DEMO_EMAIL, "password": DEMO_PASSWORD}
    finally:
        db.close()


if __name__ == "__main__":
    print(seed())
