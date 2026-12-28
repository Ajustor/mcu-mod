"""Draws the wall of light Captain America raises: a honeycomb with a star in the middle, brighter towards its edges.

Usage: python tools/gen_hold_the_line.py
"""
import math

from gen_placeholder_textures import ROOT, write_png

W, H, CELL = 160, 96, 9.0
OUT = ROOT / "src" / "main" / "resources" / "assets" / "mcu" / "textures" / "entity" / "hold_the_line.png"


def from_edge(x, y):
    """Distance from the nearest side of the hexagon the point is in."""
    best = []
    row = round(y / (CELL * 1.5))
    for r in range(row - 1, row + 2):
        wide = CELL * math.sqrt(3)
        off = wide / 2 if r % 2 else 0
        col = round((x - off) / wide)
        for c in range(col - 1, col + 2):
            best.append(math.dist((x, y), (c * wide + off, r * CELL * 1.5)))
    best.sort()
    return (best[1] - best[0]) / 2


def in_star(x, y, r):
    d, a = math.hypot(x, y), math.atan2(x, -y) % (2 * math.pi / 5)
    a = min(a, 2 * math.pi / 5 - a)
    inner = r * .382
    # On the side from a tip to a hollow.
    tx, ty, hx, hy = r, 0, inner * math.cos(math.pi / 5), inner * math.sin(math.pi / 5)
    px, py = d * math.cos(a), d * math.sin(a)
    return (hx - tx) * (py - ty) - (hy - ty) * (px - tx) >= 0


def pixel(x, y):
    dx, dy = x - W / 2 + .5, y - H / 2 + .5
    rim = min(x, y, W - 1 - x, H - 1 - y)
    if rim < 2:
        return 235, 248, 255, 255
    if in_star(dx, dy, 27):
        return 255, 255, 255, 215
    if abs(math.hypot(dx, dy) - 33) < 1.6:
        return 255, 255, 255, 200
    line = from_edge(x, y) < 1
    alpha = (170 if line else 60) + int(70 * max(0, 1 - rim / 14))
    return (150, 215, 255, min(alpha, 240)) if line else (60, 130, 230, min(alpha, 200))


if __name__ == "__main__":
    write_png(OUT, W, H, pixel)
    print(OUT)
