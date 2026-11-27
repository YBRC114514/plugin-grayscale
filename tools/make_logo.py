"""Generates a 512x512 plugin logo (grayscale toggle motif) without extra dependencies."""

import math
import os
import struct
import zlib

SIZE = 512
CX = CY = SIZE / 2.0
OUTER = 232.0
INNER = 132.0
RING = 146.0


def clamp(value):
    return max(0, min(255, int(round(value))))


def pixel(x, y):
    dx = x - CX
    dy = y - CY
    dist = math.hypot(dx, dy)
    if dist > OUTER:
        return (0, 0, 0, 0)
    alpha = clamp((OUTER - dist) * 255.0 / 3.0)

    # Soft diagonal background gradient.
    t = (x + y) / (SIZE * 2.0)
    base = 26 + int(t * 46)
    red = green = blue = base

    if dist <= RING:
        # White half keeps the original colors, gray half is desaturated.
        if dx < 0:
            v = 245
        else:
            v = 235 - int(min(1.0, dist / RING) * 105)
        red = green = blue = v

    if RING < dist <= RING + 10:
        red = green = blue = 236

    return (red, green, blue, alpha)


def chunk(tag, payload):
    return (
        struct.pack(">I", len(payload))
        + tag
        + payload
        + struct.pack(">I", zlib.crc32(tag + payload) & 0xFFFFFFFF)
    )


def main():
    raw = bytearray()
    for y in range(SIZE):
        raw.append(0)
        for x in range(SIZE):
            raw.extend(pixel(x, y))

    header = struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", header)
        + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + chunk(b"IEND", b"")
    )

    target = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "logo.png")
    target = os.path.abspath(target)
    with open(target, "wb") as handle:
        handle.write(png)
    print("written", target, len(png), "bytes")


if __name__ == "__main__":
    main()
