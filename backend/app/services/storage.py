"""Object-storage adapter. LocalFileStorage by default; S3-style interface documented for swap-in.

Binary media NEVER sits in the database; only metadata rows (MediaObject) + files here.
Files are stored under <media_dir>/<user_id>/<media_id>.<ext>, unreadable by other users'
URLs because downloads are served through an authenticated endpoint.
"""

from __future__ import annotations

import uuid
from pathlib import Path

from app.core.config import get_settings
from app.core.errors import ApiError


class Storage:
    def save(self, user_id: str, media_id: str, content_type: str, data: bytes) -> str: ...
    def delete(self, user_id: str, media_id: str) -> None: ...
    def path_for(self, user_id: str, media_id: str, content_type: str) -> Path: ...
    def read(self, user_id: str, media_id: str, content_type: str) -> bytes: ...


class LocalFileStorage(Storage):
    def __init__(self, root: str | None = None):
        self.root = Path(root or get_settings().media_dir)
        self.root.mkdir(parents=True, exist_ok=True)

    def path_for(self, user_id: str, media_id: str, content_type: str) -> Path:
        # media_id is server-generated UUID; sanitize defensively anyway
        safe_id = str(uuid.UUID(media_id))
        ext = {"image/jpeg": "jpg", "image/png": "png", "image/webp": "webp"}.get(content_type, "bin")
        return self.root / user_id / f"{safe_id}.{ext}"

    def save(self, user_id: str, media_id: str, content_type: str, data: bytes) -> str:
        path = self.path_for(user_id, media_id, content_type)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return str(path)

    def read(self, user_id: str, media_id: str, content_type: str) -> bytes:
        path = self.path_for(user_id, media_id, content_type)
        if not path.is_file():
            raise ApiError("not_found", "Media not found.", status_code=404)
        return path.read_bytes()

    def delete(self, user_id: str, media_id: str) -> None:
        # remove any extension variant
        folder = self.root / user_id
        if not folder.is_dir():
            return
        for f in folder.glob(f"{media_id}.*"):
            f.unlink(missing_ok=True)


class S3Storage(Storage):
    """Interface stub for the documented S3-compatible adapter (see docs/limitations.md).

    Wire-up steps: pip install boto3 (or any S3 client), implement save/delete/read with
    presigned URLs, set TAPOVYA_MEDIA_DIR to a bucket marker. Deliberately not included
    to keep the default dependency set free of cloud SDKs.
    """

    def __init__(self, *args, **kwargs):
        raise NotImplementedError(
            "S3 adapter is an interface stub by design. Use LocalFileStorage (default) or implement per docs/limitations.md."
        )


def get_storage() -> Storage:
    return LocalFileStorage()
