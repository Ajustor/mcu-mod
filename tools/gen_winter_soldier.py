"""Everything drawn on a screen for a super-soldier of the winter serum; his body and his arm are in winter_soldier.py. Run from tools/: python gen_winter_soldier.py
    textures/gui/ability/winter_*.png            the icons, in the look of drawn_icons/heroes.py, on a cold grey
    textures/item/winter_serum.png               the vial
    textures/gui/blueprint/winter_soldier.png    the plan behind the skill screen"""
import math

import numpy as np
from PIL import Image

import gen_blueprints
import gen_drawn_icons as sheets
from drawn_icons.heroes import Drawing

METAL, SHADE, LIGHT, DEEP = "#B4BFCC", "#6C7887", "#EEF4FA", "#2A313B"
RED, BLACK, SMOKE, PALE, ICE = "#C9303A", "#1C2026", "#7C848F", "#C4CBD4", "#8FD8F5"
sheets.PATHS["winter"] = "#1E262F"


def star(d, x, y, r, colour=RED):
    points = [(x + (r if i % 2 == 0 else r * .42) * math.sin(i * math.pi / 5), y - (r if i % 2 == 0 else r * .42) * math.cos(i * math.pi / 5)) for i in range(10)]
    return d.poly(points, colour, round_=.7, outline=.4)


def turned(x, y, s, turn):
    a = math.radians(turn)
    return lambda *points: [(x + s * (u * math.cos(a) - v * math.sin(a)), y + s * (u * math.sin(a) + v * math.cos(a))) for u, v in points]


def fist(d, x, y, s, turn=0.0):
    """Knuckles to the right, the forearm in plates behind."""
    at = turned(x, y, s, turn)
    for i, tint in enumerate((SHADE, METAL, SHADE)):
        d.poly(at((-15 + i * 4, -4.4 - i * .3), (-10.6 + i * 4, -4.7 - i * .3), (-10.6 + i * 4, 4.7 + i * .3), (-15 + i * 4, 4.4 + i * .3)), tint, round_=.8)
    d.poly(at((-3, -6), (5, -6.4), (8, -4.4), (8, 5), (4, 6.6), (-3, 6)), METAL, round_=1.6)
    for v in (-3, 0, 3):
        d.path(at((2, v), (7.4, v)), .9 * s, DEEP, flat=True, outline=0)
    return d.path(at((-2, 2), (3.4, 5)), 2.6 * s, PALE, round_=.8, outline=.5)


def someone(d, x, y, s, colour):
    d.poly([(x - 5 * s, y + 9 * s), (x - 4.4 * s, y + 1.6 * s), (x + 4.4 * s, y + 1.6 * s), (x + 5 * s, y + 9 * s)], colour, round_=1.2)
    return d.oval(x, y - 2.4 * s, 2.9 * s, 3.3 * s, colour, round_=1.2)


def masked(d, x, y, s):
    """His face: long hair, black around the eyes, the mask."""
    at = turned(x, y, s, 0)
    d.poly(at((-7, -5), (-4, -9.4), (4, -9.4), (7, -5), (8, 8), (4.6, 9.4), (-4.6, 9.4), (-8, 8)), "#4A3226", round_=1.6)
    d.poly(at((-4.6, -5), (4.6, -5), (4.8, 2), (0, 4), (-4.8, 2)), "#E2B99B", round_=1, outline=.3)
    d.poly(at((-4.8, -2.6), (4.8, -2.6), (4.2, .6), (-4.2, .6)), BLACK, flat=True, outline=0)
    for m in (-1, 1):
        d.oval(x + m * 2.4 * s, y - 1 * s, 1.1 * s, .8 * s, ICE, flat=True, outline=0)
    d.poly(at((-5, 1.4), (5, 1.4), (4, 7.4), (0, 9), (-4, 7.4)), BLACK, round_=1)
    for v in (3.6, 5.2):
        d.path(at((-2, v), (2, v)), .7 * s, SMOKE, flat=True, outline=0)
    return d


def cloud(d, x, y, s, colour=SMOKE):
    for u, v, r in ((-7, 3, 5), (7, 3, 5), (0, 4, 6), (-3.4, -2, 5.4), (4, -2.4, 5)):
        d.oval(x + u * s, y + v * s, r * s, r * s * .86, colour, round_=1.4, outline=.5)
    return d


def knife(d, x, y, s, turn):
    at = turned(x, y, s, turn)
    d.poly(at((0, -2.4), (11, -2.2), (15.4, 1), (11, 2), (0, 2)), LIGHT, round_=.9)
    d.path(at((1, 1), (12, 1)), .8 * s, SHADE, flat=True, outline=0)
    d.poly(at((-1.4, -4), (.6, -4), (.6, 3.6), (-1.4, 3.6)), SHADE, round_=.5)
    return d.poly(at((-9, -1.8), (-1.2, -1.8), (-1.2, 2), (-9, 2.2)), BLACK, round_=.8)


def icons():
    out = {}

    def new(name):
        out["winter_" + name] = d = Drawing()
        return d

    d = new("fist")
    d.rays(23.6, 14, 4, 8.6, 12, 2.6, RED, 10)
    fist(d, 15.6, 17.6, 1.02, -18)
    d = new("hard_fist")
    fist(d, 15.6, 11, .92, 0), fist(d, 15.6, 23.4, .92, 0)
    star(d, 25.4, 17, 4.4)
    d = new("catch")
    d.oval(20.6, 11.6, 10.4, 10.4, RED, round_=1.2).oval(20.6, 11.6, 7.8, 7.8, PALE, round_=.8, outline=.2).oval(20.6, 11.6, 5, 5, RED, round_=.7, outline=.2)
    star(d, 20.6, 11.6, 3.2, LIGHT)
    d.poly([(1, 31), (6, 20), (13, 15.6), (17, 18), (16, 26), (9, 31)], METAL, round_=1.4)
    for x0, y0, x1, y1 in ((9, 18, 11.4, 8.6), (12.6, 17, 17, 9.6), (15.4, 19, 21.6, 13.6), (15, 23.6, 22.6, 20)):
        d.path([(x0, y0), (x1, y1)], 3, METAL, round_=.9)
    d = new("hurl")
    someone(d, 9.4, 20, 1.02, DEEP)
    d.path([(11, 21), (20, 15)], 4, METAL, round_=1)
    d.poly([(18, 6), (26, 3), (30, 8), (24, 14), (19, 13)], "#9B5A3A", round_=1.4).oval(29, 12.4, 2.6, 2.8, "#E2B99B", round_=.9)
    for x, y in ((21, 21), (25, 23), (28, 19)):
        d.path([(x, y), (x + 3, y - 3.4)], 1.2, PALE, flat=True, outline=0)
    d = new("cold")
    for a in range(6):
        t = math.radians(a * 60)
        d.path([(16, 16), (16 + 14 * math.sin(t), 16 - 14 * math.cos(t))], 2.4, ICE, round_=.6, outline=.5)
        for m in (-1, 1):
            u = t + m * .42
            d.path([(16 + 8 * math.sin(t), 16 - 8 * math.cos(t)), (16 + 12 * math.sin(u), 16 - 12 * math.cos(u))], 1.8, ICE, round_=.5, outline=.4)
    star(d, 16, 16, 4.6)
    d = new("charge")  # for the soldier_charge of all serums, that has the shield of Captain America
    for y, x0, x1, w in ((8, 2, 13, 2), (16, 0, 10, 2.8), (25, 2, 12, 2.2)):
        d.path([(x0, y), (x1, y)], w, SMOKE, round_=.6, outline=.4)
    masked(d, 14, 13, .92)
    knife(d, 18, 24.6, .92, -20)

    d = new("ghost")
    cloud(d, 16, 21, 1.2, DEEP)
    masked(d, 16, 13.6, 1.12)
    d = new("smoke")
    d.path([(16, 3), (20, 1)], 1.4, METAL, round_=.4)
    d.poly([(12, 4), (18, 4), (19, 8), (19, 15), (11, 15), (11, 8)], SHADE, round_=1).path([(11.4, 10), (18.6, 10)], 1.6, RED, flat=True, outline=0)
    cloud(d, 16, 21, 1.3)
    d = new("thick_smoke")
    cloud(d, 16, 10, 1.05, SHADE), cloud(d, 10, 21, .95), cloud(d, 22, 22, .95, PALE)
    d = new("first_blade")
    someone(d, 11, 13, 1.25, DEEP)
    knife(d, 23, 22, 1.02, 214)
    d.rays(13.4, 15.4, 1.6, 5, 8, 1.6, RED, 0)

    d = new("fury")
    d.arc(16, 18, 12, 180, 360, 5, DEEP, flat=False, outline=.6)
    for a0, a1, c in ((184, 236, SHADE), (240, 296, "#D98A3A"), (300, 356, RED)):
        d.arc(16, 18, 12, a0, a1, 3, c, flat=True, outline=0)
    d.path([(16, 18), (25, 10)], 2.2, LIGHT, round_=.6)
    d.oval(16, 18, 3, 3, METAL, round_=.8)
    fist(d, 17, 26.4, .5, 0)
    d = new("quake")
    d.poly([(0, 24), (8, 22), (12, 25), (16, 22), (20, 25), (24, 22), (32, 24), (32, 32), (0, 32)], SHADE, round_=1)
    for points in ([(16, 23), (13, 27), (15, 31)], [(18, 24), (22, 27), (21, 31)], [(10, 24), (6, 28), (7, 31)]):
        d.path(points, 1.3, BLACK, flat=True, outline=0)
    fist(d, 16, 13.6, .96, 90)
    for m in (-1, 1):
        d.poly([(16 + m * 9, 21), (16 + m * 13, 12), (16 + m * 14, 21)], RED, round_=.8)
    d = new("wide_quake")
    for r, c in ((15, DEEP), (11, SHADE), (7, METAL)):
        d.oval(16, 20, r, r * .6, c, round_=1).oval(16, 20, r - 1.8, (r - 1.8) * .58, BLACK, flat=True, outline=0)
    fist(d, 16, 10, .72, 90)
    d = new("unstoppable")
    d.poly([(13, 2), (28, 5), (28, 18), (20.6, 27), (13, 21)], SHADE, round_=1.4)
    d.path([(20, 4), (17, 11), (22, 15), (18, 25)], 1.8, BLACK, flat=True, outline=0)
    d.rays(19, 15, 3, 9, 10, 2.4, RED, 8)
    fist(d, 11.6, 18, .92, -12)
    return out


def vial():
    d = Drawing("#FF00FF")
    d.poly([(10, 11), (22, 11), (25, 15), (25, 27), (23, 30), (9, 30), (7, 27), (7, 15)], "#B9CBD8", round_=1.4)
    d.poly([(9, 16), (23, 16), (23, 26.6), (21.6, 28.4), (10.4, 28.4), (9, 26.6)], "#3D7FA6", round_=1.6, outline=.2)
    d.poly([(9, 16), (23, 16), (23, 18.4), (16, 19.8), (9, 18.4)], "#A9E4F7", flat=True, outline=0)
    d.poly([(12.4, 5), (19.6, 5), (19.6, 11.6), (12.4, 11.6)], "#CBD9E3", round_=1)
    d.poly([(11, 1.6), (21, 1.6), (20.4, 6.4), (11.6, 6.4)], "#4A525D", round_=1)
    star(d, 16, 23.6, 4)
    return d.path([(9.4, 15.6), (9.4, 24)], 1.1, "#F4FBFF", flat=True, outline=0)


if __name__ == "__main__":
    for name, d in icons().items():
        sheets.ability(Image.fromarray(np.clip(d.art, 0, 255).astype("uint8")), "winter").save(sheets.TEX / "gui/ability" / f"{name}.png")
    sheets.item(Image.fromarray(np.clip(vial().art, 0, 255).astype("uint8")), True).save(sheets.TEX / "item/winter_serum.png")
    for name in ("winter_soldier", "falcon"):
        sheet = gen_blueprints.Plan()
        getattr(gen_blueprints, name)(sheet)
        sheet.im.save(gen_blueprints.OUT / f"{name}.png", optimize=True)
