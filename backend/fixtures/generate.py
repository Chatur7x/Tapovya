"""Generate original fixture images (no third-party assets): simple deterministic gradient PNGs.

Run: python fixtures/generate.py
"""
import struct
import zlib
from pathlib import Path


def _chunk(tag: bytes, data: bytes) -> bytes:
    return (struct.pack(">I", len(data)) + tag + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))


def write_png(path: Path, w: int, h: int, pixel) -> None:
    raw = b""
    for y in range(h):
        raw += b"\x00"  # filter: none
        for x in range(w):
            raw += bytes(pixel(x, y, w, h))
    png = (b"\x89PNG\r\n\x1a\n"
           + _chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
           + _chunk(b"IDAT", zlib.compress(raw, 9))
           + _chunk(b"IEND", b""))
    path.write_bytes(png)


def main() -> None:
    out = Path(__file__).parent
    # "Meal photo" fixture: warm plate-like gradient with a lighter center
    write_png(out / "meal_plate.png", 64, 48,
              lambda x, y, w, h: (
                  int(120 + 90 * (x / w)),
                  int(80 + 60 * (y / h)),
                  int(60 + 40 * (1 - x / w)),
              ))
    # "Label photo" fixture: light background with dark bands (simulates text lines)
    write_png(out / "product_label.png", 64, 48,
              lambda x, y, w, h: (240, 238, 232) if (y // 6) % 2 == 0 else (40, 42, 44))
    # "Skin photo" fixture: soft skin-tone gradient
    write_png(out / "skin_patch.png", 48, 48,
              lambda x, y, w, h: (
                  int(214 + 18 * (1 - x / w)),
                  int(172 + 14 * (y / h)),
                  int(152 + 10 * (x / w)),
              ))
    for f in ("meal_plate.png", "product_label.png", "skin_patch.png"):
        print(f, (out / f).stat().st_size, "bytes")


if __name__ == "__main__":
    main()
