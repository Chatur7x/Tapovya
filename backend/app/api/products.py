"""Product scan + ingredient analysis endpoints."""

from __future__ import annotations

import uuid as uuidlib

from fastapi import APIRouter, Depends, Query
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.agents.product_analysis import OpenFoodFactsClient, analyze_product
from app.core.config import get_settings
from app.core.deps import get_current_user
from app.core.errors import NotFoundError
from app.db.base import utcnow
from app.db.session import get_db
from app.models.product import ProductScan
from app.models.user import User
from app.schemas.common import ProductAnalysis, ProductAnalyzeIn, ProductScanIn, ProductScanOut

router = APIRouter(prefix="/api", tags=["products"])


def _scan_out(r: ProductScan) -> ProductScanOut:
    return ProductScanOut.model_validate(r)


@router.post("/products/analyze", response_model=ProductAnalysis)
def analyze(payload: ProductAnalyzeIn, user: User = Depends(get_current_user)):
    settings = get_settings()
    off = OpenFoodFactsClient(enabled=settings.openfoodfacts_enabled)
    return analyze_product(payload, off_client=off)


@router.post("/product-scans", response_model=ProductScanOut, status_code=201)
def upsert_scan(payload: ProductScanIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    sid = payload.id or str(uuidlib.uuid4())
    row = db.execute(
        select(ProductScan).where(ProductScan.id == sid, ProductScan.user_id == user.id)
    ).scalar_one_or_none()
    if row is None:
        row = ProductScan(id=sid, user_id=user.id)
        db.add(row)
    for k, v in payload.model_dump(exclude={"id"}).items():
        setattr(row, k, v)
    db.commit()
    db.refresh(row)
    return _scan_out(row)


@router.get("/product-scans", response_model=dict)
def list_scans(
    limit: int = Query(default=50, ge=1, le=200),
    cursor: str | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    q = (
        select(ProductScan)
        .where(ProductScan.user_id == user.id, ProductScan.deleted_at.is_(None))
        .order_by(ProductScan.scanned_at.desc())
    )
    if cursor:
        q = q.where(ProductScan.scanned_at < cursor)
    rows = db.execute(q.limit(limit + 1)).scalars().all()
    next_cursor = rows[-1].scanned_at.isoformat() if len(rows) > limit else None
    return {"items": [_scan_out(r) for r in rows[:limit]], "next_cursor": next_cursor}


@router.get("/product-scans/{scan_id}", response_model=ProductScanOut)
def get_scan(scan_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    row = db.execute(
        select(ProductScan).where(ProductScan.id == scan_id, ProductScan.user_id == user.id)
    ).scalar_one_or_none()
    if row is None:
        raise NotFoundError("Scan not found.")
    return _scan_out(row)


@router.delete("/product-scans/{scan_id}", status_code=204)
def delete_scan(scan_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    row = db.execute(
        select(ProductScan).where(ProductScan.id == scan_id, ProductScan.user_id == user.id, ProductScan.deleted_at.is_(None))
    ).scalar_one_or_none()
    if row is None:
        raise NotFoundError("Scan not found.")
    row.deleted_at = utcnow()
    db.commit()
