"""Out in space: the blocks of the asteroids, the oxygen compressor and its bottles.

Usage: python tools/gen_space.py
"""
import math

from gen_asgard_world import cube
from gen_hero_assets import TEX, dump
from gen_nidavellir import part
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade


def rock(x, y):                                     # dark, pitted
    c = shade(rgba("#4B4A4E"), 0.82 + 0.22 * noise(x // 3, y // 3, 201) + 0.14 * noise(x, y, 202))
    for cx, cy, r in ((4, 4, 2.4), (11, 9, 3.1), (4, 12, 1.7), (13, 2, 1.4)):
        d = math.hypot(x - cx, y - cy)
        if d < r:
            return shade(c, 0.66 if x + y < cx + cy + 1 else 0.88)
        if d < r + 0.9 and x + y > cx + cy:
            return shade(c, 1.28)
    return c


def crust(x, y):                                    # dust that the sun has browned
    c = shade(rgba("#6E6157"), 0.86 + 0.16 * noise(x // 2, y // 2, 203) + 0.10 * noise(x, y, 204))
    return shade(c, 0.76) if noise(x, y, 205) > 0.86 else c


def ore(spots, dark, plain, bright):
    def paint(x, y):
        for cx, cy, r in spots:
            d = abs(x - cx) * 0.9 + abs(y - cy)
            if d < r:
                return rgba(bright) if x < cx and y <= cy else rgba(plain)
            if d < r + 1.1:
                return rgba(dark)
        return rock(x, y)
    return paint


def steel(x, y):
    c = shade(rgba("#8D959E"), 0.94 + 0.06 * noise(x // 4, y, 206))
    if x in (0, 15) or y in (0, 15):
        return shade(c, 1.22 if y == 0 or x == 0 else 0.68)
    if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        return shade(c, 0.5)
    if 5 <= x <= 10 and 9 <= y <= 13:
        return shade(c, 0.42 if y % 2 else 0.8)     # grille
    return c


def dark(x, y):
    return shade(rgba("#2B3038"), 0.9 + 0.16 * noise(x, y, 207)) if y % 4 else rgba("#191C21")


def bottle(x, y):                                   # side of a bottle, on the block
    c = rgba("#D8DDE3") if y not in (5, 6) else rgba("#C9552B")
    return shade(c, 1.08 if x % 8 in (2, 3) else 0.95 if x % 8 in (1, 4, 5) else 0.74)


def lamp(colour):
    return lambda x, y: shade(rgba(colour), 1.1 - 0.05 * math.hypot(x - 7.5, y - 7.5))


def tank_icon(x, y):
    """A bottle seen from the front, leaning a little: 32 x 32."""
    a = math.radians(24)
    u, v = (x - 15.5) * math.cos(a) + (y - 16.5) * math.sin(a), -(x - 15.5) * math.sin(a) + (y - 16.5) * math.cos(a)

    def body(grow):
        w = 5.4 + grow
        if -7 <= v <= 11.5 + grow and abs(u) <= w and (v < 9 or abs(u) < w - (v - 9) * 0.9):
            return "body"
        if -9.5 - grow <= v < -7 and abs(u) <= w - (-7 - v) * 1.1:
            return "body"
        if -12 - grow <= v < -8 and abs(u) <= 1.6 + grow:
            return "neck"
        if -14 - grow <= v <= -11.5 + grow and abs(u) <= 3.6 + grow:
            return "tap"
    what = body(0)
    if not what:
        return rgba("#1D2026") if body(1.1) else CLEAR
    light = 1.12 if -3.4 < u < -1.4 else 1.0 if u < 1.5 else 0.82 if u < 3.6 else 0.66
    if what != "body":
        return shade(rgba("#9AA2AB" if what == "neck" else "#C9552B"), light)
    if -4.5 < v < -1.5:
        return shade(rgba("#C9552B"), light)
    if 1.5 < v < 6.5 and abs(u) < 2.6:              # O2
        return rgba("#5FCBF2") if abs(abs(u) - 1.4) < 0.8 or v < 2.6 or v > 5.4 else shade(rgba("#D8DDE3"), light)
    return shade(rgba("#D8DDE3"), light)


def main():
    for name, paint in (("asteroid_rock", rock), ("asteroid_crust", crust),
                        ("asteroid_palladium_ore", ore([(4, 4, 2.4), (11, 6, 2.6), (6, 11, 2.2), (13, 13, 1.6)], "#3A3432", "#C9B7A4", "#F3E9DC")),
                        ("asteroid_vibranium_ore", ore([(4, 5, 2.8), (11, 3, 2), (10, 11, 3), (3, 13, 1.6)], "#23264A", "#5B6CF0", "#C5D2FF"))):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
        cube(name)
    for name, paint in (("oxygen_compressor", steel), ("oxygen_compressor_dark", dark), ("oxygen_bottle", bottle), ("oxygen_compressor_on", lamp("#6FE3FF")), ("oxygen_compressor_off", lamp("#3B4650"))):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
    for bottles in range(3):
        for on in (False, True):
            boxes = [((1, 0, 1), (15, 4, 15), "steel"), ((1, 4, 9), (15, 14, 15), "steel"), ((2, 14, 10), (14, 15, 14), "dark"), ((2, 4, 3), (14, 5, 9), "dark"),
                     ((5, 11, 8.6), (11, 13, 9), "light"), ((7.2, 5, 7), (8.8, 12, 9), "dark"), ((6, 1.2, 0.7), (10, 2.8, 1), "light")]
            for i in range(bottles):
                x = 2.5 + i * 7
                boxes += [((x, 5, 4), (x + 4, 12, 8), "bottle"), ((x + 1.2, 12, 5.2), (x + 2.8, 13.2, 6.8), "dark"), ((x + 1.6, 12.4, 6.8), (x + 2.4, 13, 9), "dark")]
            part("oxygen_compressor_" + str(bottles) + ("_on" if on else ""), boxes, {"steel": "mcu:block/oxygen_compressor", "dark": "mcu:block/oxygen_compressor_dark",
                 "bottle": "mcu:block/oxygen_bottle", "light": "mcu:block/oxygen_compressor_" + ("on" if on else "off")}, 13 if on else 0, only="light")
    write_png(TEX / "item" / "oxygen_tank.png", 32, 32, tank_icon)


if __name__ == "__main__":
    main()
