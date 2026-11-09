"""Regenerate the OpenAPI contract: python -m app.gen_openapi [out.json]."""

import json
import sys
from pathlib import Path

from app.main import app


def main(out: str = "../docs/openapi.json") -> None:
    spec = app.openapi()
    path = Path(out)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(spec, indent=2, ensure_ascii=False))
    print(f"wrote {path} ({path.stat().st_size} bytes, {len(spec.get('paths', {}))} paths)")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "../docs/openapi.json")
