"""Product scan + analysis results with provenance."""

from __future__ import annotations

import uuid
from datetime import datetime

from sqlalchemy import JSON, Boolean, DateTime, ForeignKey, String, Text
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base, SoftDeleteMixin, TimestampMixin


def _uuid() -> str:
    return str(uuid.uuid4())


class ProductScan(Base, TimestampMixin, SoftDeleteMixin):
    __tablename__ = "product_scans"

    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=_uuid)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    scanned_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    barcode: Mapped[str | None] = mapped_column(String(40), index=True)
    product_name: Mapped[str | None] = mapped_column(String(160))
    brand: Mapped[str | None] = mapped_column(String(160))
    # user_entry | openfoodfacts
    source: Mapped[str] = mapped_column(String(30), default="user_entry")
    # analyzed | insufficient_data
    status: Mapped[str] = mapped_column(String(20), default="analyzed")
    # Full typed analysis payload (see agents/product_analysis.py):
    # {ingredients: [...], allergen_hits: [...], added_sugars: [...], alternatives: [...], ...}
    result: Mapped[dict] = mapped_column(JSON, default=dict)
    input_text: Mapped[str | None] = mapped_column(Text)
    note: Mapped[str | None] = mapped_column(Text)


class IngredientKBRow(Base, TimestampMixin):
    """Server-side copy of the ingredient knowledge base (seeded; editable in future versions)."""

    __tablename__ = "ingredient_kb"

    id: Mapped[str] = mapped_column(String(60), primary_key=True)  # slug
    name: Mapped[str] = mapped_column(String(120), nullable=False)
    aliases: Mapped[list] = mapped_column(JSON, default=list)
    category: Mapped[str] = mapped_column(String(60), default="other")
    allergen_group: Mapped[str | None] = mapped_column(String(40))
    is_added_sugar: Mapped[bool] = mapped_column(Boolean, default=False)
    irritant_note: Mapped[str | None] = mapped_column(Text)
    note: Mapped[str | None] = mapped_column(Text)
