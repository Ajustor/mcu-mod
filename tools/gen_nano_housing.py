"""Item icon of the housing the nanites of the Mark 50 are kept in.
Usage: python tools/gen_nano_housing.py
"""
import math

from gen_placeholder_textures import CLEAR, ROOT, write_png
from gen_suit_textures import metal, shade

GOLD, RED, LIGHT = (211, 161, 63, 255), (143, 20, 32, 255), (190, 248, 255, 255)


def icon(x, y):
    dx, dy = x - 15.5, y - 15.0
    side = max(abs(dx) * 0.88 + abs(dy) * 0.5, abs(dy))     # hexagon
    if side > 14:
        return CLEAR
    if side > 12.6:
        return (24, 20, 24, 255)
    if side > 10.4:
        return shade(metal(GOLD, x, y, 3, 0.06), 1.2 if y < 12 else 0.85)
    down = max(abs(dx) * 0.87 - (dy - 1) * 0.5, dy - 1)     # triangle, point upwards
    if down < 2.6:
        return (255, 255, 255, 255)
    if down < 4.4:
        return LIGHT
    if down < 5.4:
        return shade(LIGHT, 0.5)
    return shade(metal(RED, x, y, 4, 0.08), 0.8 if (x + y) % 5 == 0 else 1)


write_png(ROOT / "src" / "main" / "resources" / "assets" / "mcu" / "textures" / "item" / "nano_housing.png", 32, 32, icon)
