"""The universe breacher: an enamelled foot, three copper teeth of three heights, one for each universe, and a core of coral between them.

Usage: python tools/gen_breacher.py
"""
import math

from gen_hero_assets import TEX
from gen_nidavellir import part
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade


def enamel(x, y):                                   # dark teal, a copper thread around
    c = shade(rgba("#17505A"), 0.92 + 0.14 * noise(x // 3, y // 3, 311))
    if x in (0, 15) or y in (0, 15):
        return shade(c, 1.35 if x == 0 or y == 0 else 0.6)
    if x in (2, 13) and 2 <= y <= 13 or y in (2, 13) and 2 <= x <= 13:
        return shade(rgba("#C77B4A"), 1.1 if x == 2 or y == 2 else 0.85)
    return c


def copper(x, y):                                   # turned, a groove every four rows
    c = shade(rgba("#C77B4A"), 1.2 - 0.045 * abs(x - 5))
    return shade(c, 0.62) if y % 4 == 3 else shade(c, 0.95 + 0.1 * noise(x, y, 312))


def core(bright, plain):
    def paint(x, y):                                # facets
        d = abs(x - 7.5) + abs(y - 7.5)
        c = rgba(bright) if d < 4 else rgba(plain)
        return shade(c, 1.15 if x < y else 0.9) if int(d) % 5 else shade(c, 1.3)
    return paint


def lines(lit):
    return lambda x, y: rgba("#FFC9A8" if lit else "#5E3A35") if y % 4 == 1 else shade(rgba("#FF7A5C" if lit else "#3B2A2E"), 1.05 - 0.04 * math.hypot(x - 7.5, y - 7.5))


def main():
    for name, paint in (("breacher_enamel", enamel), ("breacher_copper", copper), ("breacher_core", core("#8A4A44", "#5E3338")), ("breacher_core_on", core("#FFD9C2", "#FF7A5C")),
                        ("breacher_light", lines(False)), ("breacher_light_on", lines(True))):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
    for on in (False, True):
        boxes = [((1, 0, 1), (15, 3, 15), "enamel"), ((3, 3, 3), (13, 4.5, 13), "enamel"), ((4, 0.9, 0.7), (12, 2.1, 1), "light")]
        # Three teeth, each higher than the one before, leaning on the foot.
        for x, z, high in ((3, 3, 8), (11, 3, 10.5), (7, 11, 13.5)):
            boxes += [((x, 4.5, z), (x + 2, high, z + 2), "copper"), ((x - 0.5, 4.5, z - 0.5), (x + 2.5, 5.6, z + 2.5), "enamel"), ((x + 0.4, high, z + 0.4), (x + 1.6, high + 0.7, z + 1.6), "light")]
        lift = 1.5 if on else 0
        boxes += [((6.3, 6 + lift, 5.8), (9.7, 9.4 + lift, 9.2), "core"), ((7, 5.2 + lift, 6.5), (9, 10.2 + lift, 8.5), "core")]
        end = "_on" if on else ""
        part("universe_breacher" + end, boxes, {"enamel": "mcu:block/breacher_enamel", "copper": "mcu:block/breacher_copper", "core": "mcu:block/breacher_core" + end,
             "light": "mcu:block/breacher_light" + end}, 14 if on else 0, only="core" if not on else None)


if __name__ == "__main__":
    main()
