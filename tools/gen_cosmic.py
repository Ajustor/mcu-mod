"""The light-speed engine: three states, from a faint glow to about to burst.

Usage: python tools/gen_cosmic.py
"""
import math

from gen_hero_assets import TEX
from gen_nidavellir import part
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade


def engine():
    def steel(x, y):                                # dark plates, riveted, with a violet sheen
        c = shade(rgba("#3B3D57"), 0.86 + 0.16 * noise(x // 4, y // 4, 301) + 0.05 * noise(x, y, 302))
        if x in (0, 15) or y in (0, 15) or y == 8:
            return shade(c, 0.6)
        return shade(c, 1.5) if x in (2, 13) and y in (2, 6, 10, 13) else c

    def ring(x, y):                                 # uru, with grooves of amber
        c = shade(rgba("#8D93A8"), 0.84 + 0.2 * noise(x // 3, y, 303))
        return rgba("#FFAE42") if y % 8 == 4 and x % 4 else shade(c, 0.62) if y % 8 in (0, 7) else c

    def core(heat):
        tones = [("#FFB24A", "#8A4A12"), ("#FFD68A", "#D9791C"), ("#FFFBEE", "#FFC25A")][heat]

        def paint(x, y):                            # threads of light that meet in the middle
            d = math.hypot(x - 7.5, y - 7.5) / 10.6
            a = math.atan2(y - 7.5, x - 7.5)
            lit = 1 - d + 0.35 * math.cos(a * 8 + 3 * noise(x, y, 304 + heat)) * d
            return rgba(tones[0]) if lit > 0.5 - 0.1 * heat else shade(rgba(tones[1]), 0.8 + 0.5 * lit)
        return paint
    write_png(TEX / "block" / "light_engine.png", 16, 16, steel)
    write_png(TEX / "block" / "light_engine_ring.png", 16, 16, ring)
    for heat in range(3):
        write_png(TEX / "block" / f"light_engine_core_{heat}.png", 16, 16, core(heat))
        r = (2, 2.5, 3.2)[heat]
        boxes = [((8 - r, 8 - r, 8 - r), (8 + r, 8 + r, 8 + r), "core"), ((7.3, 2.5, 7.3), (8.7, 13.5, 8.7), "core"),
                 ((2.5, 0, 2.5), (13.5, 2.5, 13.5), "steel"), ((4, 2.5, 4), (12, 3.5, 12), "ring"),
                 ((4, 13.5, 4), (12, 16, 12), "steel"), ((5, 12.5, 5), (11, 13.5, 11), "ring"),
                 ((1, 7, 1), (15, 9, 2.5), "ring"), ((1, 7, 13.5), (15, 9, 15), "ring"), ((1, 7, 2.5), (2.5, 9, 13.5), "ring"), ((13.5, 7, 2.5), (15, 9, 13.5), "ring")]
        for x in (2.5, 12):
            for z in (2.5, 12):
                boxes += [((x, 2.5, z), (x + 1.5, 7, z + 1.5), "steel"), ((x, 9, z), (x + 1.5, 13.5, z + 1.5), "steel")]
                boxes += [((x if x < 8 else 11, 12.5, z if z < 8 else 11), ((5 if x < 8 else x + 1.5), 13.5, (5 if z < 8 else z + 1.5)), "steel")]
        part(f"light_engine_{heat}", boxes, {"steel": "mcu:block/light_engine", "ring": "mcu:block/light_engine_ring", "core": f"mcu:block/light_engine_core_{heat}"}, (7, 11, 15)[heat], only="core")


if __name__ == "__main__":
    engine()
