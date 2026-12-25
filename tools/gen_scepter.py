"""Loki's scepter, with its stone and without: models/item/loki_scepter{,_empty}.json and their textures.

Usage: python tools/gen_scepter.py
"""
import math

from gen_hero_assets import ASSETS, TEX, box, dump, six, t
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade

GOLD, STEEL, DARK = "#C9983A", "#AEB6C2", "#2A2622"


def main():
    def gold(x, y):                                     # engraved bands
        c = shade(rgba(GOLD), 0.95 + 0.25 * math.cos((x - 5) * 0.35) + 0.08 * noise(x, y, 4))
        return shade(c, 0.6) if y % 8 == 0 or (x + y * 2) % 13 == 0 else shade(c, 1.2) if y % 8 == 1 else c

    def steel(x, y):                                    # a bright edge, a dark groove
        c = shade(rgba(STEEL), 0.92 + 0.10 * noise(x, y, 6) + 0.12 * math.cos((x + y) * 0.4))
        return shade((236, 242, 250, 255), 1.0) if x < 3 else shade(c, 0.55) if x in (9, 10) else c

    def grip(x, y):
        return shade(rgba(DARK), 1.0 + 0.5 * ((x + y) % 5 == 0) + 0.15 * noise(x, y, 3))

    def gem(rgb):
        def px(x, y):
            d = math.hypot(x - 7.5, y - 7.5) / 8
            return shade(rgba(rgb), 1.5 - 0.8 * d + 0.1 * noise(x, y, 8))
        return px

    for name, draw in (("gold", gold), ("steel", steel), ("grip", grip), ("gem", gem("#58C4FF")), ("socket", gem("#1C2026"))):
        write_png(TEX / "item" / f"loki_scepter_{name}.png", 16, 16, draw)

    g, s, k, stone = six((0, 0, 8, 16), "#gold"), six((0, 0, 16, 16), "#steel"), six((0, 0, 8, 16), "#grip"), six((0, 0, 16, 16), "#gem")
    e = [
        # the shaft, its grip and its pommel
        box(7.3, -10, 7.3, 8.7, 11, 8.7, g), box(7.1, -4, 7.1, 8.9, 3, 8.9, k), box(7, -4.6, 7, 9, -3.9, 9, g), box(7, 3, 7, 9, 3.7, 9, g),
        box(6.9, -11.4, 6.9, 9.1, -10, 9.1, g),
        # the setting and what it holds
        box(6.4, 10.6, 6.7, 9.6, 12, 9.3, g), box(6.7, 12, 6.8, 9.2, 14.6, 9.2, stone), box(9.2, 11.4, 7.2, 10.4, 16.4, 8.8, g), box(5.7, 11.4, 7.2, 6.7, 13.4, 8.8, g),
        # the long blade, curving forward, and the short one under it
        box(7.6, 14.6, 7.4, 10.2, 18, 8.6, s), box(6.4, 17.4, 7.5, 9.4, 20.2, 8.5, s), box(4.6, 19.6, 7.6, 7.8, 21.8, 8.4, s),
        box(2.4, 21.2, 7.7, 5.8, 22.9, 8.3, s), box(0, 22.4, 7.8, 3.2, 23.5, 8.2, s), box(-1.8, 23.1, 7.85, 0.6, 23.8, 8.15, s),
        box(4.4, 12.6, 7.5, 5.9, 14.4, 8.5, s), box(2.6, 13.8, 7.6, 4.8, 15.2, 8.4, s), box(1, 14.8, 7.75, 3, 15.7, 8.25, s),
    ]
    for part in e:
        if part["faces"]["north"]["texture"] == "#gem":
            part["light_emission"] = 14
    display = {
        "thirdperson_righthand": t([0, -90, 0], [0, 5, 1], 0.95),
        "firstperson_righthand": t([4, -68, 6], [-0.6, 2.6, -1], 0.52),
        "gui": t([10, 20, -42], [-2.2, -1.6, 0], 0.58),
        "ground": t([0, 0, 0], [0, 3, 0], 0.5),
        "fixed": t([0, 180, 45], [1.5, -1.5, 0], 0.62),
        "head": t([0, 0, 0], [0, 14, 0], 1),
    }
    for name, held in (("loki_scepter", "gem"), ("loki_scepter_empty", "socket")):
        parts = [{**p, "light_emission": 0} if held == "socket" and "light_emission" in p else p for p in e]
        textures = {"gold": "gold", "steel": "steel", "grip": "grip", "gem": held}
        dump(ASSETS / "models" / "item" / f"{name}.json", {"textures": {"particle": "mcu:item/loki_scepter_gold", **{k: f"mcu:item/loki_scepter_{v}" for k, v in textures.items()}},
                                                          "elements": parts, "display": display})


if __name__ == "__main__":
    main()
    print("scepter written to", ASSETS)
