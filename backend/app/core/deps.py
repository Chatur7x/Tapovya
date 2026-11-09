"""Request-scoped auth dependency: resolves the Bearer token to a User row."""

from __future__ import annotations

from datetime import UTC

from fastapi import Depends, Request
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.errors import AuthRequiredError
from app.core.security import token_hash
from app.db.base import utcnow
from app.db.session import get_db
from app.models.user import AuthSession, User


def get_current_user(request: Request, db: Session = Depends(get_db)) -> User:
    auth = request.headers.get("authorization", "")
    if not auth.lower().startswith("bearer "):
        raise AuthRequiredError()
    token = auth[7:].strip()
    if not token:
        raise AuthRequiredError()
    digest = token_hash(token)
    session = db.execute(select(AuthSession).where(AuthSession.token_hash == digest)).scalar_one_or_none()
    if session is not None:
        user = db.get(User, session.user_id)
        expires_at = session.expires_at
        if session.revoked_at is not None:
            raise AuthRequiredError("Invalid or expired token.")
    else:
        # Accept legacy single-token logins until their normal expiry.
        user = db.execute(select(User).where(User.token_hash == digest)).scalar_one_or_none()
        expires_at = user.token_expires_at if user is not None else None
    if user is None or user.deleted_at is not None:
        raise AuthRequiredError("Invalid or expired token.")
    if expires_at is None or expires_at.replace(tzinfo=expires_at.tzinfo or UTC) <= utcnow():
        raise AuthRequiredError("Invalid or expired token.")
    request.state.trace_id = getattr(request.state, "trace_id", None) or user.id[:8]
    return user
