"""Structured API errors: {"error": {"code", "message", "trace_id", "details"?}}."""

from __future__ import annotations

import uuid


class ApiError(Exception):
    status_code = 400

    def __init__(self, code: str, message: str, details: dict | None = None, status_code: int | None = None):
        self.code = code
        self.message = message
        self.details = details
        if status_code is not None:
            self.status_code = status_code
        super().__init__(message)

    def body(self, trace_id: str) -> dict:
        err = {"code": self.code, "message": self.message, "trace_id": trace_id}
        if self.details:
            err["details"] = self.details
        return {"error": err}


class AuthRequiredError(ApiError):
    status_code = 401

    def __init__(self, message: str = "Authentication required."):
        super().__init__("auth_required", message)


class ForbiddenError(ApiError):
    status_code = 403

    def __init__(self, code: str, message: str, details: dict | None = None):
        super().__init__(code, message, details)


class NotFoundError(ApiError):
    status_code = 404

    def __init__(self, message: str = "Resource not found."):
        super().__init__("not_found", message)


class ValidationError(ApiError):
    status_code = 422

    def __init__(self, message: str, details: dict | None = None):
        super().__init__("validation_error", message, details)


def new_trace_id() -> str:
    return uuid.uuid4().hex[:16]
