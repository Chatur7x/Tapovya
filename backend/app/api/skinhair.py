"""Skin & hair journal endpoints (photo metadata only; binaries via /api/media)."""

from __future__ import annotations

import uuid as uuidlib

from fastapi import APIRouter, Depends, Query
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.agents import skinhair
from app.core.deps import get_current_user
from app.core.errors import NotFoundError
from app.db.base import utcnow
from app.db.session import get_db
from app.models.media import MediaObject
from app.models.skinhair import SkinHairEntry
from app.models.user import User
from app.schemas.common import CompareIn, CompareOut, SkinHairEntryIn, SkinHairEntryOut
from app.services.storage import get_storage

router = APIRouter(prefix="/api/skinhair", tags=["skinhair"])


def _own(db: Session, user: User, entry_id: str) -> SkinHairEntry:
    row = db.execute(
        select(SkinHairEntry).where(
            SkinHairEntry.id == entry_id, SkinHairEntry.user_id == user.id, SkinHairEntry.deleted_at.is_(None)
        )
    ).scalar_one_or_none()
    if row is None:
        raise NotFoundError("Entry not found.")
    return row


@router.post("/entries", response_model=SkinHairEntryOut, status_code=201)
def upsert_entry(payload: SkinHairEntryIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    eid = payload.id or str(uuidlib.uuid4())
    row = db.execute(
        select(SkinHairEntry).where(SkinHairEntry.id == eid, SkinHairEntry.user_id == user.id)
    ).scalar_one_or_none()
    if row is None:
        row = SkinHairEntry(id=eid, user_id=user.id)
        db.add(row)
    for k, v in payload.model_dump(exclude={"id"}).items():
        setattr(row, k, v)
    db.commit()
    db.refresh(row)
    return SkinHairEntryOut.model_validate(row)


@router.get("/entries", response_model=dict)
def list_entries(
    journal_type: str | None = None,
    limit: int = Query(default=100, ge=1, le=500),
    cursor: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    q = (
        select(SkinHairEntry)
        .where(SkinHairEntry.user_id == user.id, SkinHairEntry.deleted_at.is_(None))
        .order_by(SkinHairEntry.captured_at.desc())
    )
    if journal_type:
        q = q.where(SkinHairEntry.journal_type == journal_type)
    if cursor:
        q = q.where(SkinHairEntry.captured_at < cursor)
    rows = db.execute(q.limit(limit + 1)).scalars().all()
    next_cursor = rows[-1].captured_at.isoformat() if len(rows) > limit else None
    return {"items": [SkinHairEntryOut.model_validate(r) for r in rows[:limit]], "next_cursor": next_cursor}


@router.get("/entries/{entry_id}", response_model=SkinHairEntryOut)
def get_entry(entry_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return SkinHairEntryOut.model_validate(_own(db, user, entry_id))


@router.delete("/entries/{entry_id}", status_code=204)
def delete_entry(entry_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    row = _own(db, user, entry_id)
    row.deleted_at = utcnow()
    if row.photo_media_id:
        media = db.execute(
            select(MediaObject).where(MediaObject.id == row.photo_media_id, MediaObject.user_id == user.id)
        ).scalar_one_or_none()
        if media:
            get_storage().delete(user.id, media.id)
            media.deleted_at = utcnow()
    db.commit()


@router.post("/compare", response_model=CompareOut)
def compare(payload: CompareIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    q = select(SkinHairEntry).where(
        SkinHairEntry.user_id == user.id,
        SkinHairEntry.deleted_at.is_(None),
        SkinHairEntry.journal_type == payload.journal_type,
    )
    rows = db.execute(q).scalars().all()
    entries = [
        {
            "captured_at": r.captured_at,
            "zone": r.zone,
            "notes": r.notes,
            "concern_tags": r.concern_tags,
            "routine_steps": r.routine_steps,
        }
        for r in rows
    ]
    return skinhair.compare_entries(payload.journal_type, entries, payload.from_date, payload.to_date)


@router.get("/care-suggestions", response_model=list[str])
def care_suggestions(tags: str = Query(default=""), user: User = Depends(get_current_user)):
    return skinhair.routine_suggestions([t.strip() for t in tags.split(",") if t.strip()])
