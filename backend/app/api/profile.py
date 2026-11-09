"""Profile, preferences, consents."""

from __future__ import annotations

from fastapi import APIRouter, Depends
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.deps import get_current_user
from app.db.session import get_db
from app.models.user import Consent, Preference, Profile, User
from app.schemas.common import ConsentIn, ConsentOut, PreferencesIn, PreferencesOut, ProfileIn, ProfileOut

router = APIRouter(prefix="/api", tags=["profile"])


def _get_or_create(db: Session, model, user_id: str):
    row = db.execute(select(model).where(model.user_id == user_id)).scalar_one_or_none()
    if row is None:
        row = model(user_id=user_id)
        db.add(row)
        db.flush()
    return row


@router.get("/profile", response_model=ProfileOut)
def get_profile(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    p = _get_or_create(db, Profile, user.id)
    return ProfileOut(
        display_name=user.display_name,
        sex=p.sex,
        birth_year=p.birth_year,
        height_cm=p.height_cm,
        weight_kg=p.weight_kg,
        experience_level=p.experience_level,
        units=p.units,
    )


@router.patch("/profile", response_model=ProfileOut)
def patch_profile(payload: ProfileIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    p = _get_or_create(db, Profile, user.id)
    data = payload.model_dump(exclude_unset=True)
    if "display_name" in data:
        user.display_name = data.pop("display_name")
    for k, v in data.items():
        setattr(p, k, v)
    db.commit()
    return get_profile(user, db)


@router.get("/preferences", response_model=PreferencesOut)
def get_prefs(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    pref = _get_or_create(db, Preference, user.id)
    return PreferencesOut.model_validate(pref, from_attributes=True)


@router.patch("/preferences", response_model=PreferencesOut)
def patch_prefs(payload: PreferencesIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    pref = _get_or_create(db, Preference, user.id)
    for k, v in payload.model_dump(exclude_unset=True).items():
        setattr(pref, k, v)
    db.commit()
    return get_prefs(user, db)


@router.get("/consents", response_model=list[ConsentOut])
def get_consents(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    rows = db.execute(select(Consent).where(Consent.user_id == user.id)).scalars().all()
    return [ConsentOut.model_validate(c) for c in rows]


@router.put("/consents", response_model=ConsentOut)
def put_consent(payload: ConsentIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    row = db.execute(
        select(Consent).where(Consent.user_id == user.id, Consent.kind == payload.kind)
    ).scalar_one_or_none()
    if row is None:
        row = Consent(user_id=user.id, kind=payload.kind, granted=payload.granted)
        db.add(row)
    else:
        row.granted = payload.granted
    db.commit()
    return ConsentOut.model_validate(row)
