"""Coach domain: chat messages with grounding labels, weekly summaries with citations."""

from __future__ import annotations

import uuid
from datetime import datetime

from sqlalchemy import JSON, DateTime, ForeignKey, Index, String, Text
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base, TimestampMixin


def _uuid() -> str:
    return str(uuid.uuid4())


class CoachMessage(Base, TimestampMixin):
    __tablename__ = "coach_messages"
    __table_args__ = (Index("ix_coach_messages_user_created", "user_id", "created_at"),)

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    role: Mapped[str] = mapped_column(String(10), nullable=False)  # user | coach
    text: Mapped[str] = mapped_column(Text, nullable=False)
    # [{statement, source}] with source in: user_data | general_guidance | estimate
    grounding: Mapped[list] = mapped_column(JSON, default=list)
    actions: Mapped[list] = mapped_column(JSON, default=list)  # [{label, target}]
    trace_id: Mapped[str | None] = mapped_column(String(32))


class WeeklySummary(Base, TimestampMixin):
    __tablename__ = "weekly_summaries"
    __table_args__ = (Index("uq_weekly_user_week", "user_id", "week_start", unique=True),)

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    week_start: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    # Code-computed metrics (deterministic):
    metrics: Mapped[dict] = mapped_column(JSON, default=dict)
    # Agent-written review text, every claim sourced from metrics:
    review_text: Mapped[str] = mapped_column(Text, default="")
    # [{ref_type, ref_id, date, detail}] — citations into the user's own records
    citations: Mapped[list] = mapped_column(JSON, default=list)
