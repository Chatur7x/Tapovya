"""Coach chat + weekly review endpoints."""

from __future__ import annotations

from datetime import UTC, datetime, timedelta

from fastapi import APIRouter, Depends, Query
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.agents import planner
from app.core.deps import get_current_user
from app.core.errors import ValidationError
from app.db.session import get_db
from app.models.coach import CoachMessage
from app.models.user import Profile, User
from app.schemas.common import CoachAskIn, CoachMessageOut, WeeklyOut

router = APIRouter(prefix="/api/coach", tags=["coach"])


@router.get("/messages", response_model=dict)
def messages(
    limit: int = Query(default=100, ge=1, le=500),
    cursor: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    q = select(CoachMessage).where(CoachMessage.user_id == user.id).order_by(CoachMessage.created_at.desc())
    if cursor:
        q = q.where(CoachMessage.created_at < cursor)
    rows = db.execute(q.limit(limit + 1)).scalars().all()
    next_cursor = rows[-1].created_at.isoformat() if len(rows) > limit else None
    items = [CoachMessageOut.model_validate(r) for r in rows[:limit]]
    return {"items": items, "next_cursor": next_cursor}


@router.post("/ask", response_model=CoachMessageOut, status_code=201)
def ask(payload: CoachAskIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    user_msg = CoachMessage(user_id=user.id, role="user", text=payload.text)
    db.add(user_msg)

    profile = db.execute(select(Profile).where(Profile.user_id == user.id)).scalar_one_or_none()
    profile_ctx = {"experience_level": profile.experience_level, "weight_kg": profile.weight_kg} if profile else {}
    reply = planner.answer(db, user.id, payload.text, profile_ctx)
    coach_msg = planner.persist(db, user.id, reply)
    db.commit()
    db.refresh(coach_msg)
    return CoachMessageOut.model_validate(coach_msg)


@router.get("/weekly", response_model=WeeklyOut)
def weekly(week_start: str | None = None, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    if week_start:
        try:
            start = datetime.fromisoformat(week_start)
        except ValueError:
            raise ValidationError("week_start must be an ISO date string (YYYY-MM-DD).") from None
    else:
        today = datetime.now(UTC).date()
        start = datetime(today.year, today.month, today.day, tzinfo=UTC) - timedelta(days=today.weekday())
    result = planner.weekly_review(db, user.id, start)
    return WeeklyOut(**result)


@router.get("/context", response_model=dict)
def context(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    """Debug-friendly aggregation of what the coach can see (all user-owned data)."""
    ctx = planner.weekly_context(db, user.id)
    return ctx
