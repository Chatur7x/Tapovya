"""Meal domain: meals, items, food catalog."""

from __future__ import annotations

import uuid
from datetime import datetime

from sqlalchemy import JSON, DateTime, Float, ForeignKey, Index, String, Text
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base, SoftDeleteMixin, TimestampMixin


def _uuid() -> str:
    return str(uuid.uuid4())


class FoodCatalogEntry(Base, TimestampMixin):
    """Reference foods with per-100 g nutrition (approximate reference values, shown as estimates)."""

    __tablename__ = "food_catalog"

    id: Mapped[str] = mapped_column(String(40), primary_key=True)  # slug
    name: Mapped[str] = mapped_column(String(120), nullable=False)
    kcal_100g: Mapped[float] = mapped_column(Float, default=0.0)
    protein_g_100g: Mapped[float] = mapped_column(Float, default=0.0)
    carbs_g_100g: Mapped[float] = mapped_column(Float, default=0.0)
    fat_g_100g: Mapped[float] = mapped_column(Float, default=0.0)
    typical_portion_g: Mapped[float] = mapped_column(Float, default=100.0)
    portion_label: Mapped[str] = mapped_column(String(60), default="1 serving")
    tags: Mapped[list] = mapped_column(JSON, default=list)  # vegetarian|vegan|gluten|high_protein|indian...
    meal_types: Mapped[list] = mapped_column(JSON, default=list)
    region: Mapped[str] = mapped_column(String(40), default="global")


class Meal(Base, TimestampMixin, SoftDeleteMixin):
    __tablename__ = "meals"
    __table_args__ = (Index("ix_meals_user_logged", "user_id", "logged_at"),)

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    logged_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    meal_type: Mapped[str] = mapped_column(String(20), default="lunch")  # breakfast|lunch|dinner|snack
    # draft (estimates not yet confirmed) | confirmed (user reviewed)
    status: Mapped[str] = mapped_column(String(20), default="draft")
    source: Mapped[str] = mapped_column(String(20), default="manual")  # manual|photo
    photo_media_id: Mapped[str | None] = mapped_column(String(36))
    notes: Mapped[str | None] = mapped_column(Text)


class MealItem(Base, TimestampMixin):
    __tablename__ = "meal_items"
    __table_args__ = (Index("ix_meal_items_meal", "meal_id"),)

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    meal_id: Mapped[str] = mapped_column(ForeignKey("meals.id", ondelete="CASCADE"), index=True)
    food_name: Mapped[str] = mapped_column(String(120), nullable=False)
    food_id: Mapped[str | None] = mapped_column(String(40))
    portion_g: Mapped[float] = mapped_column(Float, default=0.0)
    kcal: Mapped[float] = mapped_column(Float, default=0.0)
    protein_g: Mapped[float] = mapped_column(Float, default=0.0)
    carbs_g: Mapped[float] = mapped_column(Float, default=0.0)
    fat_g: Mapped[float] = mapped_column(Float, default=0.0)
    confidence: Mapped[float | None] = mapped_column(Float)  # 0..1 for vision-derived estimates
    # user_confirmed | vision_estimate
    source: Mapped[str] = mapped_column(String(20), default="user_confirmed")
