#!/usr/bin/env python3
"""
Generate docs/icon-192.png and docs/icon-512.png for the CFP desk PWA
using only the Python standard library (struct + zlib).
"""

from __future__ import annotations

import struct
import zlib
from pathlib import Path

INDIGO = (0x1D, 0x2B, 0x6B, 255)
INDIGO_DARK = (0x15, 0x20, 0x52, 255)
PAPER = (0xFA, 0xF8, 0xF4, 255)
PAPER_SHADOW = (0xD9, 0xD4, 0xC9, 255)
INK = (0x2D, 0x3A, 0x73, 255)
VERMILION = (0xE4, 0x57, 0x2E, 255)


def _chunk(chunk_type: bytes, data: bytes) -> bytes:
    crc = zlib.crc32(chunk_type + data) & 0xFFFFFFFF
    return struct.pack("!I", len(data)) + chunk_type + data + struct.pack("!I", crc)


def write_png(path: Path, width: int, height: int, rgba_rows: list[bytes]) -> None:
    raw = b"".join(b"\x00" + row for row in rgba_rows)
    ihdr = struct.pack("!IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + _chunk(b"IHDR", ihdr)
        + _chunk(b"IDAT", zlib.compress(raw, level=9))
        + _chunk(b"IEND", b"")
    )
    path.write_bytes(png)


def render_icon(size: int) -> list[bytes]:
    rows: list[bytes] = []
    for y in range(size):
        ny = y / size
        row = bytearray()
        for x in range(size):
            nx = x / size
            # Subtle vertical indigo gradient background
            t = max(0.0, min(1.0, ny))
            bg = (
                int(INDIGO[0] * (1 - t) + INDIGO_DARK[0] * t),
                int(INDIGO[1] * (1 - t) + INDIGO_DARK[1] * t),
                int(INDIGO[2] * (1 - t) + INDIGO_DARK[2] * t),
                255,
            )
            px = bg

            # Outer crisp manuscript card
            in_card = 0.21 <= nx <= 0.79 and 0.17 <= ny <= 0.83
            # Folded subtle shadow strip on right/bottom of card
            in_shadow = (
                (0.79 < nx <= 0.815 and 0.20 <= ny <= 0.85)
                or (0.24 <= nx <= 0.815 and 0.83 < ny <= 0.855)
            )
            if in_shadow:
                px = INDIGO_DARK
            if in_card:
                px = PAPER
                # Subtle page margin border
                if nx < 0.23 or nx > 0.77 or ny < 0.19 or ny > 0.81:
                    px = PAPER_SHADOW

                # Vermilion top calendar bar across card header
                if 0.21 <= nx <= 0.79 and 0.17 <= ny <= 0.28:
                    px = VERMILION

                # Editorial text lines inside the paper
                if 0.29 <= nx <= 0.67 and 0.36 <= ny <= 0.405:
                    px = INK
                elif 0.29 <= nx <= 0.71 and 0.46 <= ny <= 0.495:
                    px = INK
                elif 0.29 <= nx <= 0.63 and 0.55 <= ny <= 0.585:
                    px = INK
                elif 0.29 <= nx <= 0.56 and 0.64 <= ny <= 0.675:
                    px = INK

                # Vermilion deadline ribbon/dot on bottom right of page
                dx = nx - 0.67
                dy = ny - 0.71
                if dx * dx + dy * dy <= 0.068 * 0.068:
                    px = VERMILION

            row.extend(px)
        rows.append(bytes(row))
    return rows


def main() -> None:
    docs_dir = Path(__file__).resolve().parent.parent / "docs"
    docs_dir.mkdir(parents=True, exist_ok=True)
    for size in (192, 512):
        out = docs_dir / f"icon-{size}.png"
        write_png(out, size, size, render_icon(size))
        print(f"Wrote {out} ({out.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
