"""Meal endpoints: idempotent meals/items, photo analysis (consent-gated), suggestions."""

from __future__ import annotations

import uuid as uuidlib

from fastapi import APIRouter, Depends, File, Query, UploadFile
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.agents import meal_vision
from app.agents.safety import check_nutrition_plausibility
from app.core.config import get_settings
from app.core.deps import get_current_user
from app.core.errors import ForbiddenError, NotFoundError, ValidationError
from app.db.base import utcnow
from app.db.session import get_db
from app.models.meal import FoodCatalogEntry, Meal, MealItem
from app.models.user import Preference, User
from app.schemas.common import (
    MealIn,
    MealItemIn,
    MealItemOut,
    MealOut,
    MealPatch,
    MealPhotoAnalysis,
    SuggestionsOut,
)

router = APIRouter(prefix="/api", tags=["meals"])


def _prefs(db: Session, user: User) -> Preference:
    pref = db.execute(select(Preference).where(Preference.user_id == user.id)).scalar_one_or_none()
    if pref is None:
        pref = Preference(user_id=user.id)
        db.add(pref)
        db.flush()
    return pref


def _own_meal(db: Session, user: User, meal_id: str) -> Meal:
    m = db.execute(
        select(Meal).where(Meal.id == meal_id, Meal.user_id == user.id, Meal.deleted_at.is_(None))
    ).scalar_one_or_none()
    if m is None:
        raise NotFoundError("Meal not found.")
    return m


@router.post("/meals", response_model=MealOut, status_code=201)
def upsert_meal(payload: MealIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    mid = payload.id or str(uuidlib.uuid4())
    m = db.execute(select(Meal).where(Meal.id == mid, Meal.user_id == user.id)).scalar_one_or_none()
    if m is None:
        m = Meal(id=mid, user_id=user.id)
        db.add(m)
    for k, v in payload.model_dump(exclude={"id"}).items():
        setattr(m, k, v)
    db.commit()
    db.refresh(m)
    return _meal_out(m, db)


def _meal_out(m: Meal, db: Session) -> MealOut:
    items = db.execute(select(MealItem).where(MealItem.meal_id == m.id)).scalars().all()
    out = MealOut.model_validate(m)
    out.items = [MealItemOut.model_validate(i) for i in items]
    return out


@router.get("/meals", response_model=dict)
def list_meals(
    limit: int = Query(default=50, ge=1, le=200),
    cursor: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    q = select(Meal).where(Meal.user_id == user.id, Meal.deleted_at.is_(None)).order_by(Meal.logged_at.desc())
    if cursor:
        q = q.where(Meal.logged_at < cursor)
    rows = db.execute(q.limit(limit + 1)).scalars().all()
    next_cursor = rows[-1].logged_at.isoformat() if len(rows) > limit else None
    return {"items": [_meal_out(m, db) for m in rows[:limit]], "next_cursor": next_cursor}


@router.get("/meals/suggestions", response_model=SuggestionsOut)
def suggestions(
    meal_type: str = Query(default="lunch"), user: User = Depends(get_current_user), db: Session = Depends(get_db)
):
    pref = _prefs(db, user)
    return meal_vision.suggest_meals(meal_type, pref.goals, pref.dietary_prefs, pref.allergies, pref.region)


@router.get("/meals/{meal_id}", response_model=MealOut)
def get_meal(meal_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return _meal_out(_own_meal(db, user, meal_id), db)


@router.patch("/meals/{meal_id}", response_model=MealOut)
def patch_meal(meal_id: str, payload: MealPatch, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    m = _own_meal(db, user, meal_id)
    for k, v in payload.model_dump(exclude_unset=True).items():
        setattr(m, k, v)
    db.commit()
    db.refresh(m)
    return _meal_out(m, db)


@router.post("/meals/{meal_id}/items", response_model=list[MealItemOut])
def upsert_items(
    meal_id: str, payload: list[MealItemIn], user: User = Depends(get_current_user), db: Session = Depends(get_db)
):
    _own_meal(db, user, meal_id)
    out = []
    for item in payload:
        warnings = check_nutrition_plausibility(item.kcal, item.protein_g, item.carbs_g, item.fat_g)
        if warnings:
            raise ValidationError("Nutrition values look inconsistent.", details={"warnings": warnings})
        iid = item.id or str(uuidlib.uuid4())
        row = db.execute(select(MealItem).where(MealItem.id == iid, MealItem.user_id == user.id)).scalar_one_or_none()
        if row is None:
            row = MealItem(id=iid, user_id=user.id, meal_id=meal_id)
            db.add(row)
        for k, v in item.model_dump(exclude={"id"}).items():
            setattr(row, k, v)
        out.append(row)
    db.commit()
    for r in out:
        db.refresh(r)
    return [MealItemOut.model_validate(r) for r in out]


@router.delete("/meals/{meal_id}/items/{item_id}", status_code=204)
def delete_item(meal_id: str, item_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    _own_meal(db, user, meal_id)
    row = db.execute(select(MealItem).where(MealItem.id == item_id, MealItem.user_id == user.id)).scalar_one_or_none()
    if row is None:
        raise NotFoundError("Item not found.")
    db.delete(row)
    db.commit()


@router.delete("/meals/{meal_id}", status_code=204)
def delete_meal(meal_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    m = _own_meal(db, user, meal_id)
    m.deleted_at = utcnow()
    db.commit()


@router.post("/ai/meal-photo/analyze", response_model=MealPhotoAnalysis)
async def analyze_meal_photo(
    image: UploadFile = File(...),
    meal_type: str = Query(default="lunch"),
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Consent-gated: cloud analysis requires cloud_image_consent=true.

    With the default mock provider the image bytes never leave the process and the
    result is labeled demo-mock (simulated candidates). With a real provider,
    the photo is sent to the configured model after explicit consent.
    """
    pref = _prefs(db, user)
    if not pref.cloud_image_consent:
        raise ForbiddenError(
            "consent_required",
            "Cloud image analysis is off. Photos stay on your device; turn on cloud analysis in Settings to enable this.",
        )
    settings = get_settings()
    data = await image.read(settings.max_upload_bytes + 1)
    if len(data) > settings.max_upload_bytes:
        raise ValidationError(f"Image exceeds the {settings.max_upload_bytes // (1024 * 1024)} MB limit.")
    if image.content_type not in settings.allowed_image_types:
        raise ValidationError("Unsupported image type. Use JPEG, PNG, or WebP.")

    result = meal_vision.analyze_meal_photo(
        data,
        meal_type,
        pref.dietary_prefs,
        pref.allergies,
        pref.region,
        trace_id=user.id[:8],
    )
    return result


@router.get("/food-catalog", response_model=list[dict])
def food_catalog(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    rows = db.execute(select(FoodCatalogEntry)).scalars().all()
    return [
        {
            "id": r.id,
            "name": r.name,
            "kcal_100g": r.kcal_100g,
            "protein_g_100g": r.protein_g_100g,
            "carbs_g_100g": r.carbs_g_100g,
            "fat_g_100g": r.fat_g_100g,
            "typical_portion_g": r.typical_portion_g,
            "portion_label": r.portion_label,
            "tags": r.tags,
            "meal_types": r.meal_types,
            "region": r.region,
        }
        for r in rows
    ]
