#!/usr/bin/env python3
"""Render the NotifX pixel-art logo at 32x32 and upscale it nearest-neighbour.

The design is hand-built on a 32x32 pixel grid so every edge stays crisp:
an amber notification bell with a bold info-blue X on its face, sitting on
the mod's near-black tile with a blue-to-amber rim and tiny sparkles.
The palette uses only the mod's own colors: background #05070B, info blue
#4FC3F7, warning amber #FFB020 and critical red #FF4D4D.
"""
from __future__ import annotations

import struct
import zlib
from pathlib import Path

W = H = 32

# Palette ---------------------------------------------------------------------
CLEAR = (0, 0, 0, 0)

TILE_BASE = "#080C14"
TILE_GLOW = "#0F1E30"
TILE_MID = "#0B1421"
TILE_DARK = "#04060A"

# Mod palette only: info blue -> deep blue -> warning amber -> critical red.
RIM_STOPS = [
    (0.00, "#8FE1FF"),
    (0.14, "#4FC3F7"),
    (0.30, "#2F9AD6"),
    (0.44, "#236A9A"),
    (0.54, "#2A3B50"),
    (0.64, "#C78312"),
    (0.78, "#FFB020"),
    (0.91, "#FF8A2A"),
    (1.00, "#FF4D4D"),
]

OUTLINE = "#2A1906"
BELL_GLINT = "#FFF3C4"
BELL_HI = "#FFE07A"
BELL_LIGHT = "#FFC94A"
BELL_BASE = "#FFB020"
BELL_SHADE = "#DD8A12"
BELL_DEEP = "#B2660C"

RIM_TOP = "#FFE07A"
RIM_LIGHT = "#FFC94A"
RIM_BASE = "#FFB020"
RIM_SHADE = "#DD8A12"
RIM_DEEP = "#B2660C"

X_GLINT = "#C7F2FF"
X_EDGE = "#4FC3F7"
X_MAIN = "#1A6FAE"
X_DEEP = "#0B3355"

SPARK_CYAN = "#4FC3F7"
SPARK_CYAN_HI = "#C7F2FF"
SPARK_AMBER = "#FFB020"
SPARK_AMBER_HI = "#FFE9A8"
SPARK_RED = "#FF4D4D"


def rgba(hex_color: str, alpha: int = 255) -> tuple[int, int, int, int]:
    h = hex_color.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), alpha)


def mix(c1: str, c2: str, t: float) -> str:
    a = rgba(c1)
    b = rgba(c2)
    r = round(a[0] + (b[0] - a[0]) * t)
    g = round(a[1] + (b[1] - a[1]) * t)
    bl = round(a[2] + (b[2] - a[2]) * t)
    return f"#{r:02X}{g:02X}{bl:02X}"


def rim_color(t: float) -> tuple[int, int, int, int]:
    t = max(0.0, min(1.0, t))
    for i in range(len(RIM_STOPS) - 1):
        t0, c0 = RIM_STOPS[i]
        t1, c1 = RIM_STOPS[i + 1]
        if t <= t1:
            return rgba(mix(c0, c1, (t - t0) / (t1 - t0)))
    return rgba(RIM_STOPS[-1][1])


# Canvas ----------------------------------------------------------------------
grid = [[CLEAR for _ in range(W)] for _ in range(H)]


def put(x: int, y: int, color: str | tuple[int, int, int, int], alpha: int = 255) -> None:
    if 0 <= x < W and 0 <= y < H:
        grid[y][x] = rgba(color, alpha) if isinstance(color, str) else color


def get(x: int, y: int) -> tuple[int, int, int, int]:
    if 0 <= x < W and 0 <= y < H:
        return grid[y][x]
    return CLEAR


# 1. Pixel-rounded tile silhouette --------------------------------------------
tile_spans = {
    1: (5, 26),
    2: (3, 28),
    3: (2, 29),
    4: (1, 30),
    **{y: (1, 30) for y in range(5, 27)},
    27: (1, 30),
    28: (2, 29),
    29: (3, 28),
    30: (5, 26),
}


def in_tile(x: int, y: int) -> bool:
    span = tile_spans.get(y)
    return span is not None and span[0] <= x <= span[1]


# 2. Tile fill: deep navy with a soft dithered glow and darker corners --------
for y in range(H):
    span = tile_spans.get(y)
    if not span:
        continue
    for x in range(span[0], span[1] + 1):
        dx = x - 15.5
        dy = y - 15.5
        dist = (dx * dx + dy * dy) ** 0.5
        checker = (x + y) % 2 == 0
        if dist < 9.5:
            col = TILE_GLOW
        elif dist < 12.5:
            col = TILE_GLOW if checker else TILE_MID
        elif dist < 15.0:
            col = TILE_MID if checker else TILE_BASE
        else:
            col = TILE_BASE
        # Darken the outer corners slightly.
        corner = min(x - 1, 30 - x, y - 1, 30 - y)
        if corner <= 1 and not checker:
            col = TILE_DARK if corner == 0 else TILE_MID
        put(x, y, col)

# 3. 1px pixel gradient rim around the tile -----------------------------------
for y in range(H):
    span = tile_spans.get(y)
    if not span:
        continue
    for x in range(span[0], span[1] + 1):
        if in_tile(x - 1, y) and in_tile(x + 1, y) and in_tile(x, y - 1) and in_tile(x, y + 1):
            continue  # interior pixel
        t = ((x - 1) + (y - 1)) / 58.0
        put(x, y, rim_color(t))

# 4. Bell silhouette (full mask, outline colour) ------------------------------
bell_spans = {
    4: (15, 16),
    5: (14, 17),
    6: (14, 17),
    7: (13, 18),
    8: (12, 19),
    9: (11, 20),
    10: (10, 21),
    11: (10, 21),
    12: (9, 22),
    13: (9, 22),
    14: (8, 23),
    15: (8, 23),
    16: (7, 24),
    17: (7, 24),
    18: (7, 24),
    19: (6, 25),
    20: (6, 25),
    21: (4, 27),
    22: (3, 28),
    23: (3, 28),
    24: (5, 26),
    # Clapper
    25: (14, 17),
    26: (13, 18),
    27: (13, 18),
    28: (14, 17),
}


def in_bell_mask(x: int, y: int) -> bool:
    span = bell_spans.get(y)
    return span is not None and span[0] <= x <= span[1]


for y, (x0, x1) in bell_spans.items():
    for x in range(x0, x1 + 1):
        put(x, y, OUTLINE)


def in_bell(x: int, y: int) -> bool:
    if not in_bell_mask(x, y):
        return False
    return (
        in_bell_mask(x - 1, y)
        and in_bell_mask(x + 1, y)
        and in_bell_mask(x, y - 1)
        and in_bell_mask(x, y + 1)
    )


# 5. Bell gold shading --------------------------------------------------------
for y in range(H):
    row = [x for x in range(W) if in_bell(x, y)]
    if not row:
        continue
    in_l, in_r = row[0], row[-1]
    width = max(1, in_r - in_l)
    for x in row:
        t = (x - in_l) / width
        if y <= 6:
            # Top knob: tiny bright cap.
            if y <= 5:
                col = BELL_GLINT if x <= 15 else BELL_HI
            else:
                col = BELL_HI if x <= 15 else BELL_LIGHT
        elif y >= 25:
            # Clapper: warm orange-gold with a bright left pixel.
            if x <= 14:
                col = BELL_HI
            elif x <= 15:
                col = BELL_LIGHT
            elif x <= 16:
                col = BELL_SHADE
            else:
                col = BELL_DEEP
        elif y == 21:
            # Top of the flared rim: catches the light.
            col = BELL_HI if x <= 11 else RIM_TOP if x <= 20 else BELL_HI
        elif y == 22:
            col = BELL_GLINT if x <= 7 else RIM_LIGHT if x <= 19 else RIM_BASE
        elif y == 23:
            col = RIM_LIGHT if x <= 8 else RIM_BASE if x <= 17 else RIM_SHADE
        elif y == 24:
            col = RIM_BASE if x <= 10 else RIM_SHADE if x <= 19 else RIM_DEEP
        elif y == 20:
            # Shadow tucked under the dome just above the rim.
            col = BELL_SHADE if t < 0.70 else BELL_DEEP
        else:
            if t < 0.20:
                col = BELL_HI
            elif t < 0.52:
                col = BELL_LIGHT
            elif t < 0.80:
                col = BELL_BASE
            elif t < 0.94:
                col = BELL_SHADE
            else:
                col = BELL_DEEP
            # Soft checker dithering on the two shading transitions.
            checker = (x + y) % 2 == 0
            if 0.46 <= t < 0.52 and checker:
                col = BELL_BASE
            if 0.74 <= t < 0.80 and checker:
                col = BELL_SHADE
        put(x, y, col)

# Bright dome highlights (light from the upper-left).
for x, y, col in [
    (11, 9, BELL_GLINT),
    (12, 9, BELL_GLINT),
    (11, 10, BELL_GLINT),
    (12, 10, BELL_HI),
    (10, 11, BELL_HI),
    (11, 11, BELL_GLINT),
    (10, 12, BELL_HI),
    (10, 13, BELL_HI),
    (9, 14, BELL_HI),
    (9, 15, BELL_LIGHT),
]:
    if in_bell(x, y):
        put(x, y, col)

# Right-side dome rim shade strip for depth.
for x, y, col in [
    (20, 10, BELL_DEEP),
    (21, 11, BELL_DEEP),
    (21, 12, BELL_DEEP),
    (22, 13, BELL_DEEP),
    (22, 14, BELL_DEEP),
    (23, 15, BELL_DEEP),
    (23, 16, BELL_DEEP),
    (24, 17, BELL_DEEP),
    (24, 18, BELL_DEEP),
    (25, 19, BELL_DEEP),
    (25, 20, BELL_DEEP),
]:
    if in_bell(x, y):
        put(x, y, col)

# 6. Bold enchanted X on the bell face ----------------------------------------
x_rows = {
    0: "XX....XX",
    1: ".XX..XX.",
    2: "..XXXX..",
    3: "...XX...",
    4: "...XX...",
    5: "..XXXX..",
    6: ".XX..XX.",
    7: "XX....XX",
}
X_LEFT = 12
X_TOP = 11

x_pixels: set[tuple[int, int]] = set()
for dy, row in x_rows.items():
    for dx, ch in enumerate(row):
        if ch == "X":
            x_pixels.add((X_LEFT + dx, X_TOP + dy))

for (x, y) in x_pixels:
    # Top/left facing pixels catch violet light; inner pixels stay deep plum.
    is_edge = (x - 1, y) not in x_pixels or (x, y - 1) not in x_pixels
    col = X_EDGE if is_edge else X_MAIN
    put(x, y, col)

# A few bright glint pixels on the upper-left tips of the X.
for x, y, col in [
    (12, 11, X_GLINT),
    (13, 11, X_GLINT),
    (13, 12, X_GLINT),
    (18, 18, X_GLINT),
    (19, 18, X_GLINT),
    (18, 17, X_EDGE),
]:
    if (x, y) in x_pixels:
        put(x, y, col)

# Deep shadow under the lower-right arm sides for crispness.
for (x, y) in list(x_pixels):
    if (x + 1, y + 1) not in x_pixels and (x, y) not in [(12, 11), (13, 11)]:
        # keep the main X readable; only darken the extreme tips
        pass
for x, y in [(19, 18), (12, 18), (19, 11)]:
    if (x, y) in x_pixels:
        put(x, y, X_DEEP)

# 7. Sparkles around the bell --------------------------------------------------
def plus_sparkle(cx: int, cy: int, arm: str, highlight: str) -> None:
    put(cx, cy, highlight)
    put(cx - 1, cy, arm)
    put(cx + 1, cy, arm)
    put(cx, cy - 1, arm)
    put(cx, cy + 1, arm)


# Small cyan sparkle top-left and amber sparkle top-right.
plus_sparkle(5, 6, SPARK_CYAN, SPARK_CYAN_HI)
put(3, 4, SPARK_CYAN, 190)
put(8, 3, SPARK_CYAN, 150)
plus_sparkle(26, 6, SPARK_AMBER, SPARK_AMBER_HI)
put(28, 4, SPARK_AMBER, 190)
put(23, 3, SPARK_AMBER, 150)
# Tiny blue and red accents near the bottom corners.
put(5, 26, SPARK_CYAN)
put(6, 27, SPARK_CYAN, 170)
put(26, 26, SPARK_RED)
put(25, 27, SPARK_RED, 170)


# PNG output ------------------------------------------------------------------
def chunk(tag: bytes, data: bytes) -> bytes:
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)


def write_png(path: Path, pixels: list[list[tuple[int, int, int, int]]]) -> None:
    height = len(pixels)
    width = len(pixels[0])
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))
    png = bytearray(b"\x89PNG\r\n\x1a\n")
    png.extend(chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)))
    png.extend(chunk(b"IDAT", zlib.compress(bytes(raw), 9)))
    png.extend(chunk(b"IEND", b""))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def upscale(pixels: list[list[tuple[int, int, int, int]]], factor: int) -> list[list[tuple[int, int, int, int]]]:
    out: list[list[tuple[int, int, int, int]]] = []
    for row in pixels:
        stretched = []
        for px in row:
            stretched.extend([px] * factor)
        out.extend([list(stretched) for _ in range(factor)])
    return out


def main() -> None:
    here = Path(__file__).resolve().parent
    write_png(here / "notifx-logo-pixel-32.png", grid)
    write_png(here / "notifx-logo.png", upscale(grid, 16))          # 512x512
    write_png(here / "notifx-logo-1024.png", upscale(grid, 32))     # 1024x1024
    write_png(here.parent / "src/main/resources/assets/notifx/icon.png", upscale(grid, 4))  # 128x128
    print("Wrote pixel logo + 128/512/1024 PNGs")


if __name__ == "__main__":
    main()
