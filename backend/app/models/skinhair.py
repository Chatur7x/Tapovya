"""Skin & hair journal: photo metadata (binaries live in the media store), notes, routines."""

from __future__ import annotations

import uuid
from datetime import datetime

from sqlalchemy import JSON, DateTime, ForeignKey, String, Text
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base, SoftDeleteMixin, TimestampMixin


def _uuid() -> str:
    return str(uuid.uuid4())


class SkinHairEntry(Base, TimestampMixin, SoftDeleteMixin):
    __tablename__ = "skinhair_entries"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    journal_type: Mapped[str] = mapped_column(String(10), nullable=False)  # skin | hair
    captured_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    # face | scalp | beard | arm | back | other
    zone: Mapped[str] = mapped_column(String(20), default="face")
    photo_media_id: Mapped[str | None] = mapped_column(String(36))  # optional; metadata only here
    lighting_note: Mapped[str | None] = mapped_column(String(160))  # user-recorded conditions
    angle_note: Mapped[str | None] = mapped_column(String(160))
    notes: Mapped[str | None] = mapped_column(Text)
    routine_steps: Mapped[list] = mapped_column(JSON, default=list)  # ["cleanser", "moisturizer", "spf"]
    concern_tags: Mapped[list] = mapped_column(JSON, default=list)  # e.g. ["dryness"] — self-reported


class CareRoutine(Base, TimestampMixin):
    __tablename__ = "care_routines"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    journal_type: Mapped[str] = mapped_column(String(10), nullable=False)
    name: Mapped[str] = mapped_column(String(120), default="Daily routine")
    steps: Mapped[list] = mapped_column(JSON, default=list)  # [{order, product_note, ingredient_notes}]
    notes: Mapped[str | None] = mapped_column(Text)
