"""Application configuration. Every value is overridable via TAPOVYA_* env vars."""

from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="TAPOVYA_", env_file=".env", extra="ignore")

    app_name: str = "Tapovya API"
    env: str = "dev"
    database_url: str = "sqlite:///./tapovya.db"
    media_dir: str = "./data/media"
    max_upload_bytes: int = 10 * 1024 * 1024
    allowed_image_types: set[str] = {"image/jpeg", "image/png", "image/webp"}

    # AI provider: "mock" (default, deterministic, no network) | "openai_compatible"
    llm_provider: str = "mock"
    llm_base_url: str | None = None
    llm_api_key: str | None = None
    llm_model: str | None = None
    llm_timeout_s: float = 20.0

    # Optional outbound product lookup (Open Food Facts). Off by default.
    openfoodfacts_enabled: bool = False

    token_ttl_days: int = 30
    seed_demo: bool = False


@lru_cache
def get_settings() -> Settings:
    return Settings()
