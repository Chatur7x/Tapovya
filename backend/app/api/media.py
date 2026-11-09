"""Media upload/delete. Metadata in DB, binaries in the storage adapter.

Flow: POST /api/media/uploads -> {media_id, upload_url} then PUT the raw bytes.
Consent-gated: cloud photo storage requires cloud_image_consent.
"""

from __future__ import annotations

from fastapi import APIRouter, Depends, Request
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.config import get_settings
from app.core.deps import get_current_user
from app.core.errors import ForbiddenError, NotFoundError, ValidationError
from app.db.base import utcnow
from app.db.session import get_db
from app.models.media import MediaObject
from app.models.user import Preference, User
from app.schemas.common import MediaUploadIn, MediaUploadOut
from app.services.storage import get_storage

router = APIRouter(prefix="/api/media", tags=["media"])


@router.post("/uploads", response_model=MediaUploadOut, status_code=201)
def create_upload(payload: MediaUploadIn, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    pref = db.execute(select(Preference).where(Preference.user_id == user.id)).scalar_one_or_none()
    if pref is None or not pref.cloud_image_consent:
        raise ForbiddenError(
            "consent_required",
            "Cloud photo storage is off. Photos stay on your device. Enable cloud storage in Settings to upload.",
        )
    settings = get_settings()
    if payload.size_bytes > settings.max_upload_bytes:
        raise ValidationError(f"File exceeds the {settings.max_upload_bytes // (1024 * 1024)} MB limit.")
    if payload.content_type not in settings.allowed_image_types:
        raise ValidationError("Unsupported image type. Use JPEG, PNG, or WebP.")
    media = MediaObject(
        user_id=user.id, content_type=payload.content_type, size_bytes=payload.size_bytes, purpose=payload.purpose
    )
    db.add(media)
    db.commit()
    return MediaUploadOut(
        media_id=media.id,
        upload_url=f"/api/media/uploads/{media.id}",
        max_size_bytes=settings.max_upload_bytes,
    )


@router.put("/uploads/{media_id}", status_code=204)
async def put_bytes(
    media_id: str, request: Request, user: User = Depends(get_current_user), db: Session = Depends(get_db)
):
    media = db.execute(
        select(MediaObject).where(MediaObject.id == media_id, MediaObject.user_id == user.id)
    ).scalar_one_or_none()
    if media is None:
        raise NotFoundError("Upload slot not found.")
    settings = get_settings()
    if media.uploaded:
        raise ValidationError("This media slot was already uploaded.")
    chunks = []
    size = 0
    async for chunk in request.stream():
        size += len(chunk)
        if size > settings.max_upload_bytes:
            raise ValidationError(f"Body exceeds the {settings.max_upload_bytes // (1024 * 1024)} MB limit.")
        chunks.append(chunk)
    if size != media.size_bytes:
        raise ValidationError("Upload size does not match the reserved slot.")
    data = b"".join(chunks)
    key = get_storage().save(user.id, media.id, media.content_type, data)
    media.uploaded = True
    media.storage_key = key
    db.commit()


@router.get("/{media_id}")
def get_bytes(media_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    from fastapi.responses import Response

    media = db.execute(
        select(MediaObject).where(MediaObject.id == media_id, MediaObject.user_id == user.id)
    ).scalar_one_or_none()
    if media is None or not media.uploaded:
        raise NotFoundError("Media not found.")
    data = get_storage().read(user.id, media.id, media.content_type)
    return Response(content=data, media_type=media.content_type)


@router.delete("/{media_id}", status_code=204)
def delete_media(media_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    media = db.execute(
        select(MediaObject).where(MediaObject.id == media_id, MediaObject.user_id == user.id)
    ).scalar_one_or_none()
    if media is None:
        raise NotFoundError("Media not found.")
    get_storage().delete(user.id, media.id)
    media.deleted_at = utcnow()
    db.commit()
