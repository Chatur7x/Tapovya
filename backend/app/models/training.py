"""Training domain: exercise catalog, templates, sessions, sets, movement observations."""

from __future__ import annotations

import uuid
from datetime import datetime

from sqlalchemy import JSON, Boolean, DateTime, Float, ForeignKey, Index, Integer, String, Text
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base, SoftDeleteMixin, TimestampMixin


def _uuid() -> str:
    return str(uuid.uuid4())


class Exercise(Base, TimestampMixin):
    """Catalog row. Seeded from app/data/exercise_catalog.py; users may add custom entries."""

    __tablename__ = "exercises"

    id: Mapped[str] = mapped_column(String(40), primary_key=True)  # stable slug, e.g. "back_squat"
    name: Mapped[str] = mapped_column(String(120), nullable=False)
    # gym | home | calisthenics | martial_arts (JSON list allows multi-mode)
    modes: Mapped[list] = mapped_column(JSON, default=list)
    equipment: Mapped[str] = mapped_column(String(40), default="bodyweight")
    muscle_groups: Mapped[list] = mapped_column(JSON, default=list)
    met: Mapped[float] = mapped_column(Float, default=5.0)  # metabolic equivalent for energy estimates
    instructions: Mapped[str] = mapped_column(Text, default="")
    pose_supported: Mapped[bool] = mapped_column(Boolean, default=False)
    owner_user_id: Mapped[str | None] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)


class WorkoutTemplate(Base, TimestampMixin):
    __tablename__ = "workout_templates"

    id: Mapped[str] = mapped_column(String(40), primary_key=True)  # stable slug
    name: Mapped[str] = mapped_column(String(120), nullable=False)
    mode: Mapped[str] = mapped_column(String(30), nullable=False)
    goal: Mapped[str] = mapped_column(String(30), default="general_wellness")
    days_per_week: Mapped[int] = mapped_column(Integer, default=3)
    blocks: Mapped[list] = mapped_column(JSON, default=list)  # [{exercise_id, sets, reps, rest_sec, rpe_target}]
    owner_user_id: Mapped[str | None] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)


class Session(Base, TimestampMixin, SoftDeleteMixin):
    __tablename__ = "sessions"
    __table_args__ = (Index("ix_sessions_user_started", "user_id", "started_at"),)

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    template_id: Mapped[str | None] = mapped_column(String(40))
    mode: Mapped[str] = mapped_column(String(30), nullable=False)  # gym|home|calisthenics|martial_arts
    title: Mapped[str] = mapped_column(String(120), default="Workout")
    started_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    ended_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # planned | active | completed | abandoned
    status: Mapped[str] = mapped_column(String(20), default="active")
    notes: Mapped[str | None] = mapped_column(Text)
    # Deterministic code-computed totals (not LLM output):
    total_volume_kg: Mapped[float] = mapped_column(Float, default=0.0)
    duration_min: Mapped[float] = mapped_column(Float, default=0.0)
    energy_kcal_low: Mapped[float | None] = mapped_column(Float)
    energy_kcal_high: Mapped[float | None] = mapped_column(Float)
    avg_rpe: Mapped[float | None] = mapped_column(Float)


class SetLog(Base, TimestampMixin):
    __tablename__ = "set_logs"
    __table_args__ = (Index("ix_set_logs_session", "session_id", "set_index"),)

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    session_id: Mapped[str] = mapped_column(ForeignKey("sessions.id", ondelete="CASCADE"), index=True)
    exercise_id: Mapped[str] = mapped_column(String(40), nullable=False)
    set_index: Mapped[int] = mapped_column(Integer, nullable=False)
    reps: Mapped[int] = mapped_column(Integer, default=0)
    load_kg: Mapped[float] = mapped_column(Float, default=0.0)
    rpe: Mapped[float | None] = mapped_column(Float)
    rest_sec: Mapped[int] = mapped_column(Integer, default=90)
    completed_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # manual | camera_observed
    source: Mapped[str] = mapped_column(String(20), default="manual")


class MovementObservation(Base, TimestampMixin):
    """Output of the on-device pose-based rep counter (never called 'verification')."""

    __tablename__ = "movement_observations"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    session_id: Mapped[str] = mapped_column(ForeignKey("sessions.id", ondelete="CASCADE"), index=True)
    exercise_id: Mapped[str] = mapped_column(String(40), nullable=False)
    rep_count: Mapped[int] = mapped_column(Integer, default=0)
    confidence: Mapped[float] = mapped_column(Float, default=0.0)  # 0..1, from landmark visibility
    method: Mapped[str] = mapped_column(String(30), default="pose_angle")  # pose_angle|manual
    duration_s: Mapped[float | None] = mapped_column(Float)
    notes: Mapped[str | None] = mapped_column(Text)
