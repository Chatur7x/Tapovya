"""Auth endpoints with independent, revocable device sessions."""

from __future__ import annotations

import hashlib
from datetime import UTC, timedelta

from fastapi import APIRouter, Depends, Request
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.config import get_settings
from app.core.deps import get_current_user
from app.core.errors import ApiError
from app.core.security import hash_password, new_api_token, token_hash, verify_password
from app.db.base import utcnow
from app.db.session import get_db
from app.models.user import AuthAttempt, AuthSession, Profile, User
from app.schemas.common import LoginIn, MeOut, RegisterIn, TokenOut

router = APIRouter(prefix="/api/auth", tags=["auth"])


def _issue_token(db: Session, user: User) -> TokenOut:
    token = new_api_token()
    expires_at = utcnow() + timedelta(days=get_settings().token_ttl_days)
    db.add(AuthSession(user_id=user.id, token_hash=token_hash(token), expires_at=expires_at))
    db.flush()
    return TokenOut(token=token, token_expires_at=expires_at, user_id=user.id, email=user.email)


@router.post("/register", response_model=TokenOut, status_code=201)
def register(payload: RegisterIn, db: Session = Depends(get_db)):
    exists = db.execute(select(User).where(User.email == payload.email.lower())).scalar_one_or_none()
    if exists:
        raise ApiError("email_taken", "An account with this email already exists.", status_code=409)
    user = User(
        email=payload.email.lower(),
        display_name=payload.display_name or "Athlete",
        password_hash=hash_password(payload.password),
    )
    db.add(user)
    db.flush()
    db.add(Profile(user_id=user.id))
    out = _issue_token(db, user)
    db.commit()
    return out


@router.post("/login", response_model=TokenOut)
def login(payload: LoginIn, request: Request, db: Session = Depends(get_db)):
    peer = request.client.host if request.client else "unknown"
    key = hashlib.sha256(f"{peer}:{payload.email.lower()}".encode()).hexdigest()
    attempt = db.get(AuthAttempt, key)
    now = utcnow()
    if attempt and attempt.blocked_until and attempt.blocked_until.replace(
        tzinfo=attempt.blocked_until.tzinfo or UTC
    ) > now:
        raise ApiError("too_many_attempts", "Try signing in again later.", status_code=429)
    user = db.execute(select(User).where(User.email == payload.email.lower())).scalar_one_or_none()
    if user is None or not verify_password(payload.password, user.password_hash):
        if attempt is None:
            attempt = AuthAttempt(key=key, failures=0, window_started_at=now)
            db.add(attempt)
        elif attempt.window_started_at.replace(tzinfo=attempt.window_started_at.tzinfo or UTC) < now - timedelta(minutes=15):
            attempt.failures = 0
            attempt.window_started_at = now
        attempt.failures += 1
        if attempt.failures >= 5:
            attempt.blocked_until = now + timedelta(minutes=15)
        db.commit()
        raise ApiError("invalid_credentials", "Email or password is incorrect.", status_code=401)
    if attempt is not None:
        db.delete(attempt)
    out = _issue_token(db, user)
    db.commit()
    return out


@router.get("/me", response_model=MeOut)
def me(user: User = Depends(get_current_user)):
    return MeOut(user_id=user.id, email=user.email, display_name=user.display_name)


@router.post("/logout", status_code=204)
def logout(request: Request, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    digest = token_hash(request.headers["authorization"][7:].strip())
    session = db.execute(select(AuthSession).where(AuthSession.token_hash == digest, AuthSession.user_id == user.id)).scalar_one_or_none()
    if session is not None:
        session.revoked_at = utcnow()
    elif user.token_hash == digest:  # Tokens issued before the session migration.
        user.token_hash = None
    db.commit()
