"""Account export (portability) and deletion (right to erasure), plus pull-sync."""

from __future__ import annotations

from datetime import datetime

from fastapi import APIRouter, Depends, Query
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.deps import get_current_user
from app.db.base import utcnow
from app.db.session import get_db
from app.models.coach import CoachMessage
from app.models.meal import Meal, MealItem
from app.models.media import MediaObject
from app.models.product import ProductScan
from app.models.skinhair import SkinHairEntry
from app.models.training import MovementObservation, SetLog
from app.models.training import Session as SessionModel
from app.models.user import AuthSession, Preference, Profile, User
from app.schemas.common import (
    CoachMessageOut,
    MealItemOut,
    MealOut,
    MovementObservationOut,
    PreferencesOut,
    ProductScanOut,
    SessionOut,
    SetOut,
    SkinHairEntryOut,
    SyncPullOut,
)
from app.services import exporter
from app.services.storage import get_storage

router = APIRouter(prefix="/api", tags=["export-sync"])


@router.get("/export")
def export(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return exporter.export_user(db, user.id)


@router.delete("/account", status_code=204)
def delete_account(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    """Hard delete: every owned row (FK CASCADE) + every stored file."""
    media_rows = db.execute(select(MediaObject).where(MediaObject.user_id == user.id)).scalars().all()
    for m in media_rows:
        get_storage().delete(user.id, m.id)
    for session in db.execute(select(AuthSession).where(AuthSession.user_id == user.id)).scalars().all():
        db.delete(session)
    db.delete(user)  # FK ON DELETE CASCADE removes owned content rows
    db.commit()


@router.get("/sync/pull", response_model=SyncPullOut)
def sync_pull(
    since: datetime | None = Query(default=None), user: User = Depends(get_current_user), db: Session = Depends(get_db)
):
    """Pull changed rows since a timestamp (client stores the returned server_time as its cursor).

    Conflict policy: last-write-wins on updated_at (documented in docs/api-contract.md).
    """

    def changed(model, since_val):
        q = select(model).where(model.user_id == user.id)
        if since_val is not None:
            q = q.where(model.updated_at > since_val)
        return db.execute(q).scalars().all()

    sessions = [SessionOut.model_validate(r) for r in changed(SessionModel, since)]
    sets = [SetOut.model_validate(r) for r in changed(SetLog, since)]
    obs = [MovementObservationOut.model_validate(r) for r in changed(MovementObservation, since)]

    meals = []
    for m in changed(Meal, since):
        out = MealOut.model_validate(m)
        items = db.execute(select(MealItem).where(MealItem.meal_id == m.id)).scalars().all()
        out.items = [MealItemOut.model_validate(i) for i in items]
        meals.append(out)

    scans = [ProductScanOut.model_validate(r) for r in changed(ProductScan, since)]
    skin = [SkinHairEntryOut.model_validate(r) for r in changed(SkinHairEntry, since)]
    coach = [CoachMessageOut.model_validate(r) for r in changed(CoachMessage, since)]

    profile = db.execute(select(Profile).where(Profile.user_id == user.id)).scalar_one_or_none()
    pref = db.execute(select(Preference).where(Preference.user_id == user.id)).scalar_one_or_none()

    from app.schemas.common import ProfileOut

    profile_out = None
    if profile is not None:
        profile_out = ProfileOut(
            display_name=user.display_name,
            sex=profile.sex,
            birth_year=profile.birth_year,
            height_cm=profile.height_cm,
            weight_kg=profile.weight_kg,
            experience_level=profile.experience_level,
            units=profile.units,
        )

    return SyncPullOut(
        server_time=utcnow(),
        sessions=sessions,
        sets=sets,
        movement_observations=obs,
        meals=meals,
        product_scans=scans,
        skinhair_entries=skin,
        coach_messages=coach,
        preferences=PreferencesOut.model_validate(pref) if pref else None,
        profile=profile_out,
    )
