"""LLM provider abstraction.

Contract for every provider:
- `generate_json(system, user, trace_id)` returns a parsed dict or None.
- Returning None is ALWAYS acceptable: callers must fall back to deterministic,
  rule-based flows. Model failure must degrade, never crash, never fabricate.
- Text-only calls never include photos. The explicit vision method sends image
  bytes to the configured provider only after the API consent gate.
- Timeouts and a single retry are enforced here, not by callers.
"""

from __future__ import annotations

import base64
import json
import logging
from typing import Protocol

import httpx

from app.core.config import get_settings

logger = logging.getLogger("tapovya.ai")


class LLMProvider(Protocol):
    name: str

    def generate_json(self, system: str, user: str, trace_id: str | None = None) -> dict | None: ...

    def generate_image_json(
        self, system: str, user: str, image_bytes: bytes, mime_type: str, trace_id: str | None = None
    ) -> dict | None: ...


class MockLLMProvider:
    """Deterministic, offline provider. Returns None so all agents use their rule-based paths.

    This is what runs by default and in every test: the app is fully usable
    with no API key, and all 'AI' output the user sees is clearly labeled
    rule-based/demo logic.
    """

    name = "demo-mock"

    def generate_json(self, system: str, user: str, trace_id: str | None = None) -> dict | None:
        return None

    def generate_image_json(
        self, system: str, user: str, image_bytes: bytes, mime_type: str, trace_id: str | None = None
    ) -> dict | None:
        return None


class OpenAICompatibleProvider:
    """Adapter for any OpenAI-style /v1/chat/completions endpoint (OpenAI, vLLM, Ollama gateways...).

    Configure via env:
      TAPOVYA_LLM_PROVIDER=openai_compatible
      TAPOVYA_LLM_BASE_URL=https://api.example.com/v1
      TAPOVYA_LLM_API_KEY=...
      TAPOVYA_LLM_MODEL=...
    """

    def __init__(self, base_url: str, api_key: str, model: str, timeout_s: float):
        self.name = f"llm:{model}"
        self._base_url = base_url.rstrip("/")
        self._api_key = api_key
        self._model = model
        self._timeout_s = timeout_s

    def generate_json(self, system: str, user: str, trace_id: str | None = None) -> dict | None:
        return self._request(
            [
                {"role": "system", "content": system},
                {"role": "user", "content": user},
            ],
            trace_id,
        )

    def generate_image_json(
        self, system: str, user: str, image_bytes: bytes, mime_type: str, trace_id: str | None = None
    ) -> dict | None:
        image_url = f"data:{mime_type};base64,{base64.b64encode(image_bytes).decode('ascii')}"
        return self._request(
            [
                {"role": "system", "content": system},
                {
                    "role": "user",
                    "content": [
                        {"type": "text", "text": user},
                        {"type": "image_url", "image_url": {"url": image_url, "detail": "low"}},
                    ],
                },
            ],
            trace_id,
        )

    def _request(self, messages: list[dict], trace_id: str | None) -> dict | None:
        payload = {
            "model": self._model,
            "temperature": 0.3,
            "response_format": {"type": "json_object"},
            "messages": messages,
        }
        headers = {"Authorization": f"Bearer {self._api_key}"}
        for attempt in (1, 2):
            try:
                resp = httpx.post(
                    f"{self._base_url}/chat/completions",
                    json=payload,
                    headers=headers,
                    timeout=self._timeout_s,
                )
                resp.raise_for_status()
                content = resp.json()["choices"][0]["message"]["content"]
                parsed = json.loads(content)
                if not isinstance(parsed, dict):
                    raise ValueError("completion was not a JSON object")
                return parsed
            except (httpx.HTTPError, KeyError, IndexError, ValueError) as exc:
                logger.warning(
                    "LLM call failed (attempt %s, trace_id=%s, error=%s)", attempt, trace_id, type(exc).__name__
                )
        return None  # caller falls back to rule-based path


_provider: LLMProvider | None = None


def get_llm_provider() -> LLMProvider:
    global _provider
    if _provider is None:
        s = get_settings()
        if s.llm_provider == "openai_compatible" and s.llm_base_url and s.llm_api_key and s.llm_model:
            _provider = OpenAICompatibleProvider(s.llm_base_url, s.llm_api_key, s.llm_model, s.llm_timeout_s)
        else:
            _provider = MockLLMProvider()
    return _provider


def reset_llm_provider() -> None:
    """Test hook."""
    global _provider
    _provider = None
