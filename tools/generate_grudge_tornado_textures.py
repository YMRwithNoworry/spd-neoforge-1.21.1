#!/usr/bin/env python3
"""Generate repeatable, pixel-art smoke and flame textures for the native tornado renderer."""
from __future__ import annotations

import math
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/spd/textures/entity/effects"


def png_rgba(width: int, height: int, pixels: list[tuple[int, int, int, int]]) -> bytes:
    def chunk(kind: bytes, data: bytes) -> bytes:
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    rows = bytearray()
    for y in range(height):
        rows.append(0)
        for pixel in pixels[y * width:(y + 1) * width]:
            rows.extend(pixel)
    header = struct.pack(">2I5B", width, height, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
            + chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + chunk(b"IEND", b""))


def smoke_texture() -> bytes:
    size = 32
    rng = random.Random(812734)
    noise = [[rng.random() for _ in range(size)] for _ in range(size)]
    pixels: list[tuple[int, int, int, int]] = []
    for y in range(size):
        for x in range(size):
            u = x / size
            v = y / size
            turbulence = (0.48 + 0.21 * math.sin(math.tau * (u + 0.13 * math.sin(math.tau * v)))
                          + 0.17 * math.cos(math.tau * (2 * u - 0.09 * math.sin(math.tau * v)))
                          + 0.12 * math.sin(math.tau * (v + 0.22 * math.sin(math.tau * u))))
            grain = (noise[y][x] - 0.5) * 0.34 + (noise[(y - 1) % size][x] - 0.5) * 0.11
            density = max(0.02, min(1.0, turbulence + grain))
            alpha = int(22 + 150 * density ** 1.35)
            cool = int((noise[y][x] - 0.5) * 14)
            pixels.append((max(0, min(255, 198 + cool)), max(0, min(255, 205 + cool)),
                           max(0, min(255, 212 + cool)), alpha))
    return png_rgba(size, size, pixels)


def fire_texture() -> bytes:
    width, height = 32, 64
    pixels: list[tuple[int, int, int, int]] = []
    for y in range(height):
        progress = y / (height - 1)
        drift = math.sin(y * 0.21) * 1.4 + math.sin(y * 0.48 + 1.1) * 0.75
        tongues = ((10.2, 3, 4.2), (16.0, 0, 5.7), (22.0, 7, 4.0))
        for x in range(width):
            edge = 0.0
            closest = 99.0
            for base, tip, width_at_base in tongues:
                if y < tip:
                    continue
                fraction = (y - tip) / (height - 1 - tip)
                local_width = 0.6 + width_at_base * fraction ** 0.77
                center = base + drift + 0.6 * math.sin(y * 0.3 + base)
                distance = abs(x - center)
                if distance <= local_width:
                    edge = max(edge, 1.0 - distance / local_width)
                    closest = min(closest, distance / local_width)
            if edge <= 0.0:
                pixels.append((0, 0, 0, 0))
            elif closest > 0.72:
                pixels.append((198, 30, 12, 220))
            elif closest > 0.43:
                pixels.append((255, 83, 17, 240))
            elif closest > 0.20:
                pixels.append((255, 179, 43, 255))
            else:
                pixels.append((255, 244, 157, 255))
    return png_rgba(width, height, pixels)


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "grudge_tornado_smoke.png").write_bytes(smoke_texture())
    (OUT / "grudge_tornado_fire.png").write_bytes(fire_texture())
    print("Generated pixel-art funnel smoke and flame textures.")


if __name__ == "__main__":
    main()
