"""What is added to an arc reactor: a storage cell, a charging coil, a micro-generator.

Usage: python tools/gen_reactor_cells.py
"""
import math

from gen_hero_assets import TEX
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade

STEEL, DARK, COPPER, GLOW, GOLD = (rgba(c) for c in ("#8D97A1", "#2A3038", "#B4683A", "#8FE8FF", "#C9A24A"))


def outlined(inside):
    """Dark all around whatever is drawn."""
    def paint(x, y):
        c = inside(x, y)
        if c is not None:
            return c
        return DARK if any(inside(x + i, y + j) is not None for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))) else CLEAR
    return paint


def store(x, y):                                    # a battery in its frame, three bars of light
    if 11 <= x <= 20 and 2 <= y <= 4:
        return shade(STEEL, 1.15 if y == 2 else 0.8)
    if not (7 <= x <= 24 and 5 <= y <= 29):
        return None
    if y in (5, 6, 28, 29) or x in (7, 24):
        return shade(STEEL, 1.2 if y == 5 or x == 7 else 0.75)
    bar = (y - 8) % 7
    if 10 <= x <= 21 and bar < 5 and y < 28:
        edge = min(x - 10, 21 - x, bar, 4 - bar)
        return shade(GLOW, 0.62 + 0.2 * min(edge, 2))
    return shade(DARK, 1.2)


def coil(x, y):                                     # copper wound around a ring
    d, a = math.hypot(x - 15.5, y - 15.5), math.atan2(y - 15.5, x - 15.5)
    if d < 3.4:
        return shade(GLOW, 1.05 if d < 2 else 0.75)
    if d < 5:
        return shade(DARK, 1.4)
    if d > 13.6 or d < 7:
        return None
    turn = (a / (2 * math.pi) * 18 + d * 0.06) % 1
    lit = 1.25 - 0.12 * abs(d - 9.5) - (0.1 if x + y > 31 else 0)
    return shade(COPPER, lit) if turn < 0.68 else shade(GOLD if d > 12.6 else DARK, 0.9)


def trickle(x, y):                                  # a turbine in a capsule
    u, v = (x + y - 31) / math.sqrt(2), (y - x) / math.sqrt(2)
    if abs(v) > 17:
        return None
    if abs(v) > 12.5:
        return shade(GOLD, 1.15 - 0.09 * (u + 4)) if abs(u) < 4.5 else None
    if abs(u) > 7:
        return None
    if abs(v) > 9:
        return shade(STEEL, 1.1 - 0.05 * u)
    blade = (v + u * 0.7) % 4.5
    if abs(u) < 5:
        return shade(GLOW, 0.95 - 0.06 * abs(u)) if blade < 1.6 else shade(STEEL, 0.75 + 0.05 * noise(x, y, 7))
    return shade(DARK, 1.6)


if __name__ == "__main__":
    for name, paint in (("reactor_store", store), ("reactor_coil", coil), ("reactor_trickle", trickle)):
        write_png(TEX / "item" / f"{name}.png", 32, 32, outlined(paint))
