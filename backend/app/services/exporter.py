"""Full-account JSON export (GDPR-style portability)."""

from __future__ import annotations

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.models.coach import CoachMessage, WeeklySummary
from app.models.meal import Meal, MealItem
from app.models.product import ProductScan
from app.models.skinhair import CareRoutine, SkinHairEntry
from app.models.training import MovementObservation, SetLog
from app.models.training import Session as TrainingSession
from app.models.user import Consent, Preference, Profile, User


def export_user(db: Session, user_id: str) -> dict:
    """Every row the user owns. Photos are NOT embedded — only media metadata + a note."""
    user = db.execute(select(User).where(User.id == user_id)).scalar_one()
    profile = db.execute(select(Profile).where(Profile.user_id == user_id)).scalar_one_or_none()
    pref = db.execute(select(Preference).where(Preference.user_id == user_id)).scalar_one_or_none()
    consents = db.execute(select(Consent).where(Consent.user_id == user_id)).scalars().all()
    sessions = db.execute(select(TrainingSession).where(TrainingSession.user_id == user_id)).scalars().all()
    sets = db.execute(select(SetLog).where(SetLog.user_id == user_id)).scalars().all()
    obs = db.execute(select(MovementObservation).where(MovementObservation.user_id == user_id)).scalars().all()
    meals = db.execute(select(Meal).where(Meal.user_id == user_id)).scalars().all()
    items = db.execute(select(MealItem).where(MealItem.user_id == user_id)).scalars().all()
    scans = db.execute(select(ProductScan).where(ProductScan.user_id == user_id)).scalars().all()
    skin = db.execute(select(SkinHairEntry).where(SkinHairEntry.user_id == user_id)).scalars().all()
    routines = db.execute(select(CareRoutine).where(CareRoutine.user_id == user_id)).scalars().all()
    coach = db.execute(select(CoachMessage).where(CoachMessage.user_id == user_id)).scalars().all()
    weekly = db.execute(select(WeeklySummary).where(WeeklySummary.user_id == user_id)).scalars().all()

    def rows(rs, skip=()):
        out = []
        for r in rs:
            d = {c.name: getattr(r, c.name) for c in r.__table__.columns if c.name not in skip}
            for k, v in d.items():
                if hasattr(v, "isoformat"):
                    d[k] = v.isoformat()
            out.append(d)
        return out

    return {
        "export_version": 1,
        "exported_at": user.updated_at.isoformat(),
        "note": "Photo binaries are not embedded; their metadata rows are included. Use the app's per-photo download while signed in.",
        "user": {"email": user.email, "display_name": user.display_name, "created_at": user.created_at.isoformat()},
        "profile": rows([profile]) if profile else None,
        "preferences": rows([pref]) if pref else None,
        "consents": rows(consents, skip=("id",)),
        "sessions": rows(sessions, skip=("user_id",)),
        "set_logs": rows(sets, skip=("user_id",)),
        "movement_observations": rows(obs, skip=("user_id",)),
        "meals": rows(meals, skip=("user_id",)),
        "meal_items": rows(items, skip=("user_id",)),
        "product_scans": rows(scans, skip=("user_id",)),
        "skinhair_entries": rows(skin, skip=("user_id",)),
        "care_routines": rows(routines, skip=("user_id",)),
        "coach_messages": rows(coach, skip=("user_id",)),
        "weekly_summaries": rows(weekly, skip=("user_id",)),
    }
