"""Stormbreaker, Uru and the Bifrost: ore, materials, 3D axe, icons, column of light and burnt runes.

Usage: python tools/gen_asgard_assets.py
"""
import colorsys
import math

from gen_hero_assets import ASSETS, TEX, THOR, Icon, dump, ingot, ores, raw, six, t, box
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import metal, noise, shade

EMBER, SLAG = "#FFB35C", "#5C4A4E"
BARK, STEEL, GLOW = "#6B4F33", "#5D6672", "#9FE4FF"


def materials():
    ores({"uru": (EMBER, SLAG)})
    write_png(TEX / "item" / "raw_uru.png", 16, 16, raw(EMBER, SLAG, 47))
    write_png(TEX / "item" / "uru_ingot.png", 16, 16, ingot("#C9B7A2", "#5A4C4C"))
    b = Icon("#000000").line(5, 28, 26, 5, 4.6, "#4A3522").line(5, 27, 25, 5, 2.6, "#8A6A44").line(14, 18, 9, 11, 2.6, "#5C4229") \
        .line(19, 12, 26, 15, 2.4, "#5C4229").poly([(9, 12), (3, 8), (5, 3), (10, 6)], "#6FA845").poly([(26, 15), (31, 13), (31, 20), (27, 20)], "#6FA845") \
        .poly([(24, 7), (24, 0), (30, 2), (29, 7)], "#8CC75A").line(4, 5, 9, 11, 0.8, "#3F6B2A")

    def px(x, y):
        for inside, colour in reversed(b.ops):
            if inside(x * 2 + 1, y * 2 + 1):
                return shade(colour, 1.0 + 0.12 * noise(x, y, 3))
        return CLEAR
    write_png(TEX / "item" / "groot_branch.png", 16, 16, px)


def stormbreaker():
    """Blade on the left, hammer on the right, and the arm of Groot wound around the whole."""
    steel = rgba(STEEL)

    def head(x, y):                                     # 32x32: left half blade, right half hammer
        c = metal(steel, x, y, 7, 0.08)
        if x < 16:
            if x < 3:
                return shade((226, 236, 242, 255), 1.0 - 0.06 * (y % 3))   # the edge
            if x in (5, 6) and 3 < y < 28 or y in (4, 27) and 6 <= x < 13:
                return shade(c, 0.6)
            if 8 <= x <= 12 and 9 <= y <= 22 and (abs(x - 10) + abs(y % 7 - 3)) in (2, 3):
                return shade(c, 0.62)                   # knots
            return shade(c, 1.25)
        u, v = x - 16, y
        if u in (0, 15) or v in (0, 31):
            return shade(c, 0.62)
        d = math.hypot(u - 7.5, v - 15.5)
        return shade(c, 0.66) if abs(d - 5) < 0.7 or abs(d - 2) < 0.7 else shade(c, 1.05)

    def rune(x, y):
        return shade(rgba(GLOW), 0.85 + 0.2 * noise(x, y, 5))

    def wood(x, y):
        grain = math.sin((x + 1.6 * math.sin(y * 0.45)) * 2.1)
        c = shade(rgba(BARK), 0.95 + 0.28 * grain + 0.12 * noise(x, y, 9))
        return shade(rgba("#5F8A3C"), 0.9 + 0.2 * noise(x, y, 2)) if (x * 5 + y * 3) % 61 == 0 else c

    write_png(TEX / "item" / "stormbreaker_head.png", 32, 32, head)
    write_png(TEX / "item" / "stormbreaker_rune.png", 16, 16, rune)
    write_png(TEX / "item" / "stormbreaker_wood.png", 16, 16, wood)

    def side(u1, v1, u2, v2, edge=(6, 1, 8, 3)):        # a slab: wide faces drawn, thin ones plain
        wide, thin = ((u1, v1, u2, v2), "#head"), (edge, "#head")
        return {"north": wide, "south": ((u2, v1, u1, v2), "#head"), "east": thin, "west": thin, "up": thin, "down": thin}

    ham = {"north": ((8, 0, 16, 16), "#head"), "south": ((8, 0, 16, 16), "#head"), "up": ((8, 0, 16, 16), "#head"),
           "down": ((8, 0, 16, 16), "#head"), "east": ((8, 0, 16, 16), "#head"), "west": ((8, 0, 16, 16), "#head")}
    bark = six((0, 0, 8, 16), "#wood")
    twig = six((2, 0, 6, 8), "#wood")
    glow = six((0, 0, 4, 4), "#rune")
    e = [
        # hammer
        box(9.5, 10.6, 5, 15, 16.8, 11, ham), box(15, 11.2, 5.6, 16.2, 16.2, 10.4, ham),
        box(6, 11.4, 6, 9.5, 16, 10, six((5, 5, 7, 7), "#head")),
        # blade, thinner and taller towards its edge
        box(3, 10.8, 6.6, 6, 16.4, 9.4, side(6, 4, 8, 12)), box(0.6, 9.2, 7, 3, 17.6, 9, side(4, 2, 6, 14)),
        box(-1.6, 7.4, 7.35, 0.6, 19, 8.65, side(2, 1, 4, 15)), box(-2.9, 6.4, 7.65, -1.6, 19.6, 8.35, side(0, 0, 1.4, 16)),
        box(-1.6, 5.4, 7.55, -0.2, 7.4, 8.45, side(0, 0, 1.4, 4)), box(-1.6, 19, 7.55, -0.4, 20.4, 8.45, side(0, 0, 1.4, 4)),
        # runes that burn on both cheeks
        box(10.6, 13.4, 4.9, 13.9, 13.9, 11.1, glow), box(3.6, 13.4, 6.5, 5.6, 13.9, 9.5, glow),
        # the arm of Groot
        box(6.9, -9, 6.9, 9.1, 11.4, 9.1, bark), box(6.4, -9.6, 6.4, 9.6, -7.6, 9.6, twig),
        box(6.3, -5, 7.3, 7, 0, 8.7, twig), box(9, -1, 7.2, 9.7, 5, 8.6, twig), box(7.3, 3, 6.3, 8.7, 8.6, 7, twig), box(7.2, -3.4, 9, 8.6, 2.4, 9.7, twig),
        box(6.5, 16, 5.6, 9.2, 17.3, 10.4, bark), box(6.6, 9, 5.3, 8, 16.6, 6.1, twig), box(7.8, 9.6, 9.9, 9.2, 16.6, 10.7, twig),
        box(7.4, 17.3, 7, 8.6, 18.4, 8.6, twig), box(4.2, 11.8, 6.2, 6.6, 12.6, 9.8, twig), box(9.2, 15.4, 4.7, 10.4, 17.2, 11.3, twig),
    ]
    for part in e:
        if part["faces"]["north"]["texture"] == "#rune":
            part["light_emission"] = 13
    display = {
        "thirdperson_righthand": t([0, -90, 0], [0, 7, 1], 1.0),
        "firstperson_righthand": t([4, -68, 6], [-0.6, 3.2, -1], 0.52),
        "gui": t([15, 25, -40], [-1.6, -1.8, 0], 0.66),
        "ground": t([0, 0, 0], [0, 3, 0], 0.55),
        "fixed": t([0, 180, 45], [1.5, -1.5, 0], 0.66),
        "head": t([0, 0, 0], [0, 14, 0], 1),
    }
    textures = {k: f"mcu:item/stormbreaker_{k}" for k in ("head", "wood", "rune")}
    dump(ASSETS / "models" / "item" / "stormbreaker.json", {"textures": {"particle": textures["head"], **textures}, "elements": e, "display": display})


RAINBOW = ["#FF4A4A", "#FF9A3C", "#FFE552", "#5CF07A", "#4FC8FF", "#5C74FF", "#C46BFF"]


def bifrost():
    n = 128

    def hue(u):
        r, g, b = colorsys.hsv_to_rgb(u % 1.0, 0.72, 1.0)
        return int(255 * r), int(255 * g), int(255 * b)

    def beam(x, y):                                     # tiles both ways: bands of colour crossed by streaks
        u, v = x / n, y / n
        flow = 0.5 + 0.5 * math.sin(2 * math.pi * (u * 5 + math.sin(2 * math.pi * v) * 0.35))
        streak = 0.5 + 0.5 * math.sin(2 * math.pi * (u * 17 + 0.5 * math.sin(2 * math.pi * (v * 2 + u))))
        r, g, b = hue(u + 0.04 * math.sin(2 * math.pi * v))
        k = 0.35 + 0.4 * flow + 0.35 * streak ** 3
        return min(255, int(r * k + 40 * streak ** 6)), min(255, int(g * k + 40 * streak ** 6)), min(255, int(b * k + 40 * streak ** 6)), 255
    write_png(TEX / "entity" / "bifrost_beam.png", n, n, beam)

    m = 256

    def runes(colour):
        def px(x, y):
            dx, dy = (x + 0.5) / m * 2 - 1, (y + 0.5) / m * 2 - 1
            r, a = math.hypot(dx, dy), math.atan2(dy, dx)
            if r > 1:
                return CLEAR
            v = 0.0
            for ring, w in ((0.97, 0.018), (0.80, 0.012), (0.56, 0.016), (0.24, 0.014)):
                v = max(v, 1 - abs(r - ring) / w)
            sector = (a / (2 * math.pi) % 1) * 24
            i, f = int(sector), sector % 1 - 0.5
            if 0.83 < r < 0.94:                         # a rune in each sector: a stem and slanted strokes
                h = (r - 0.83) / 0.11
                v = max(v, 1 - abs(f) / 0.07, 1 - abs(f - 0.28 * (h if i % 3 else 1 - h) * (1 if i % 2 else -1)) / 0.07)
            q = 8 * (a / (2 * math.pi) % 1)             # knots woven between the two inner rings
            wave = 0.40 + 0.13 * math.sin(2 * math.pi * q)
            v = max(v, 1 - abs(r - wave) / 0.014, 1 - abs(r - (0.80 - wave)) / 0.014)
            if 0.58 < r < 0.78:
                spoke = abs((8 * (a / (2 * math.pi)) + 0.5) % 1 - 0.5) * r
                v = max(v, 1 - spoke / 0.02)
            if r < 0.22:
                v = max(v, 1 - abs(max(abs(dx) + abs(dy), 0) - 0.16) / 0.014, 1 - min(abs(dx), abs(dy)) / 0.01)
            v = max(0.0, min(1.0, v * 1.6))
            if colour:
                hr, hg, hb = hue(a / (2 * math.pi))
                return (int(hr * v), int(hg * v), int(hb * v), 255) if v > 0.02 else (0, 0, 0, 0)
            soot = 0.30 * max(0, 1 - r) ** 0.6 * (0.7 + 0.3 * noise(x // 3, y // 3, 12))
            alpha = max(v * 0.85, soot)
            return (18, 14, 16, int(255 * alpha)) if alpha > 0.02 else CLEAR
        return px
    write_png(TEX / "entity" / "bifrost_burn.png", m, m, runes(False))
    write_png(TEX / "entity" / "bifrost_runes.png", m, m, runes(True))


def icons():
    sky = "#1B2340"
    i = Icon(sky)
    for k, colour in enumerate(RAINBOW):
        i.poly([(9 + 2 * k, 0), (11 + 2 * k, 0), (11 + 2 * k, 24), (9 + 2 * k, 24)], colour)
    i.disc(16, 25, 11, "#FFFFFF", 9.6).disc(16, 25, 6.5, "#FFFFFF", 5.2).line(16, 12, 16, 24, 2, "#FFFFFF").save("bifrost")


if __name__ == "__main__":
    materials()
    stormbreaker()
    bifrost()
    icons()
    print("Asgard assets written to", ASSETS)
