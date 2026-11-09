"""Training endpoints: catalog, templates, sessions (idempotent upsert), sets, observations."""

from __future__ import annotations

import uuid as uuidlib

from fastapi import APIRouter, Depends, Query
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.deps import get_current_user
from app.core.errors import NotFoundError, ValidationError
from app.db.session import get_db
from app.models.training import Exercise, MovementObservation, SetLog, WorkoutTemplate
from app.models.training import Session as SessionModel
from app.models.user import User
from app.schemas.common import (
    ExerciseOut,
    MovementObservationIn,
    MovementObservationOut,
    SessionIn,
    SessionOut,
    SessionPatch,
    SetIn,
    SetOut,
    TemplateOut,
)

router = APIRouter(prefix="/api", tags=["training"])


@router.get("/exercises", response_model=list[ExerciseOut])
def list_exercises(mode: str | None = None, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    """Reference catalog (seeded) + this user's custom entries."""
    rows = db.execute(select(Exercise).where(Exercise.owner_user_id.is_(None))).scalars().all()
    rows += db.execute(select(Exercise).where(Exercise.owner_user_id == user.id)).scalars().all()
    out = [ExerciseOut.model_validate(r) for r in rows]
    if mode:
        out = [e for e in out if mode in e.modes]
    return out


@router.get("/workout-templates", response_model=list[TemplateOut])
def list_templates(
    mode: str | None = None,
    goal: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = db.execute(select(WorkoutTemplate).where(WorkoutTemplate.owner_user_id.is_(None))).scalars().all()
    out = [TemplateOut.model_validate(r) for r in rows]
    if mode:
        out = [t for t in out if t.mode == mode]
    if goal:
        out.sort(key=lambda t: 0 if t.goal == goal else 1)
    return out


def _own_session(db: Session, user: User, session_id: str) -> SessionModel:
    s = db.execute(
        select(SessionModel).where(
            SessionModel.id == session_id, SessionModel.user_id == user.id, SessionModel.deleted_at.is_(None)
        )
    ).scalar_one_or_none()
    if s is None:
        raise NotFoundError("Session not found.")
    return s


@router.post("/sessions", response_model=SessionOut, status_code=201)
def upsert_session(payload: SessionIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    """Idempotent create/update: the client-generated UUID is the key. Replays update, never duplicate."""
    sid = payload.id or str(uuidlib.uuid4())
    try:
        uuidlib.UUID(sid)
    except (ValueError, AttributeError, TypeError):
        raise ValidationError("session.id must be a UUID string.") from None
    s = db.execute(
        select(SessionModel).where(SessionModel.id == sid, SessionModel.user_id == user.id)
    ).scalar_one_or_none()
    if s is None:
        s = SessionModel(id=sid, user_id=user.id)
        db.add(s)
    data = payload.model_dump(exclude={"id"})
    for k, v in data.items():
        setattr(s, k, v)
    db.commit()
    db.refresh(s)
    return SessionOut.model_validate(s)


@router.get("/sessions", response_model=dict)
def list_sessions(
    limit: int = Query(default=50, ge=1, le=200),
    cursor: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    q = (
        select(SessionModel)
        .where(SessionModel.user_id == user.id, SessionModel.deleted_at.is_(None))
        .order_by(SessionModel.started_at.desc())
    )
    if cursor:
        q = q.where(SessionModel.started_at < cursor)
    rows = db.execute(q.limit(limit + 1)).scalars().all()
    next_cursor = rows[-1].started_at.isoformat() if len(rows) > limit else None
    return {"items": [SessionOut.model_validate(r) for r in rows[:limit]], "next_cursor": next_cursor}


@router.get("/sessions/{session_id}", response_model=SessionOut)
def get_session(session_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return SessionOut.model_validate(_own_session(db, user, session_id))


@router.patch("/sessions/{session_id}", response_model=SessionOut)
def patch_session(
    session_id: str, payload: SessionPatch, user: User = Depends(get_current_user), db: Session = Depends(get_db)
):
    s = _own_session(db, user, session_id)
    for k, v in payload.model_dump(exclude_unset=True).items():
        setattr(s, k, v)
    db.commit()
    db.refresh(s)
    return SessionOut.model_validate(s)


@router.post("/sets", response_model=list[SetOut])
def upsert_sets(payload: list[SetIn], user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    _own_session(db, user, payload[0].session_id) if payload else None
    out = []
    for item in payload:
        _own_session(db, user, item.session_id)
        set_id = item.id or str(uuidlib.uuid4())
        row = db.execute(select(SetLog).where(SetLog.id == set_id, SetLog.user_id == user.id)).scalar_one_or_none()
        if row is None:
            row = SetLog(id=set_id, user_id=user.id, session_id=item.session_id)
            db.add(row)
        for k, v in item.model_dump(exclude={"id"}).items():
            setattr(row, k, v)
        out.append(row)
    db.commit()
    for r in out:
        db.refresh(r)
    return [SetOut.model_validate(r) for r in out]


@router.post("/movement-observations", response_model=MovementObservationOut, status_code=201)
def upsert_observation(
    payload: MovementObservationIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)
):
    _own_session(db, user, payload.session_id)
    oid = payload.id or str(uuidlib.uuid4())
    row = db.execute(
        select(MovementObservation).where(MovementObservation.id == oid, MovementObservation.user_id == user.id)
    ).scalar_one_or_none()
    if row is None:
        row = MovementObservation(id=oid, user_id=user.id)
        db.add(row)
    for k, v in payload.model_dump(exclude={"id"}).items():
        setattr(row, k, v)
    db.commit()
    db.refresh(row)
    return MovementObservationOut.model_validate(row)
