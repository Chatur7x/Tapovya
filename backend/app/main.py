"""FastAPI application factory."""

from __future__ import annotations

import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from app.api import auth, coach, export_sync, meals, media, products, profile, skinhair, training
from app.core.errors import ApiError, new_trace_id

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s %(message)s")
logger = logging.getLogger("tapovya")


@asynccontextmanager
async def lifespan(app: FastAPI):
    from app.core.config import get_settings
    from app.services.seed import ensure_reference_data

    ensure_reference_data()
    if get_settings().seed_demo:
        from app.services.seed import seed

        info = seed()
        logger.info("Demo seed: %s", info.get("status"))
    yield


def create_app() -> FastAPI:
    from app.core.config import get_settings

    s = get_settings()
    app = FastAPI(
        title=s.app_name,
        version="1.0.0",
        description=(
            "Tapovya backend. Deterministic calculations live in code; AI providers are pluggable "
            "and default to an offline mock. All estimates are labeled."
        ),
        lifespan=lifespan,
    )

    @app.middleware("http")
    async def trace_middleware(request: Request, call_next):
        request.state.trace_id = new_trace_id()
        response = await call_next(request)
        response.headers["X-Trace-Id"] = request.state.trace_id
        return response

    @app.exception_handler(ApiError)
    async def api_error_handler(request: Request, exc: ApiError):
        trace = getattr(request.state, "trace_id", None) or new_trace_id()
        return JSONResponse(status_code=exc.status_code, content=exc.body(trace))

    @app.exception_handler(RequestValidationError)
    async def validation_handler(request: Request, exc: RequestValidationError):
        trace = getattr(request.state, "trace_id", None) or new_trace_id()
        return JSONResponse(
            status_code=422,
            content={
                "error": {
                    "code": "validation_error",
                    "message": "Request payload failed validation.",
                    "trace_id": trace,
                    "details": {
                        "errors": [
                            {"loc": [str(x) for x in e.get("loc", [])], "msg": e.get("msg", "")} for e in exc.errors()
                        ]
                    },
                }
            },
        )

    @app.get("/healthz", tags=["meta"])
    def healthz():
        return {"status": "ok"}

    app.include_router(auth.router)
    app.include_router(profile.router)
    app.include_router(training.router)
    app.include_router(meals.router)
    app.include_router(products.router)
    app.include_router(skinhair.router)
    app.include_router(coach.router)
    app.include_router(media.router)
    app.include_router(export_sync.router)
    return app


app = create_app()
