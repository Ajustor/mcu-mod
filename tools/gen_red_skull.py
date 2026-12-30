"""Everything drawn for a super-soldier of the flawed serum, and nothing else. Run from tools/: python gen_red_skull.py
    textures/gui/ability/skull_*.png        the icons, in the look of drawn_icons/heroes.py, on a dark red
    textures/item/flawed_serum.png          the vial
    textures/gui/blueprint/red_skull.png    the plan behind the skill screen
    textures/entity/skull_mark.png          the circle on the ground before a burst
The face is that of the Red Skull himself (hydra_bodies.py)."""
import math

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import gen_blueprints
import gen_drawn_icons as sheets
from drawn_icons.heroes import Drawing

RED, DARK, DEEP, PALE = "#D8303A", "#8A1A22", "#2A0609", "#F27A70"
BLUE, NAVY, LIGHT = "#3FA9FF", "#1C5FA8", "#DDF3FF"
STEEL, GUN, BLACK, GOLD = "#A9B4C2", "#59616E", "#23262D", "#E3C9A8"
sheets.PATHS["skull"] = "#34101A"


def head(d, x, y, s, colour=RED):
    """His face, seen from the front, with s for its size: 1 fills a third of the icon."""
    at = lambda *points: [(x + a * s, y + b * s) for a, b in points]
    d.poly(at((-6, -6), (-3, -9.4), (3, -9.4), (6, -6), (6.4, -1), (4.8, 2.6), (3.8, 8), (0, 9.4), (-3.8, 8), (-4.8, 2.6), (-6.4, -1)), colour, round_=1.6)
    for m in (-1, 1):
        d.poly(at((m * 1, -.6), (m * 4.8, -2.6), (m * 5.2, .8), (m * 2.4, 1.8)), DEEP, flat=True, outline=0)
        d.oval(x + m * 3.1 * s, y - .2 * s, .9 * s, .7 * s, BLUE, flat=True, outline=0)
        d.path(at((m * 5.2, 3), (m * 3.4, 4.4)), .9 * s, DARK, flat=True, outline=0)
    d.poly(at((0, 1.8), (-1.2, 4), (1.2, 4)), DEEP, flat=True, outline=0)
    return d.path(at((-2.6, 6.2), (2.6, 6.2)), 1.5 * s, GOLD, flat=True, outline=0)


def pistol(d, x, y, s, turn=0.0):
    """Barrel to the right, the cell of the Tesseract in its back."""
    a = math.radians(turn)
    at = lambda *points: [(x + s * (u * math.cos(a) - v * math.sin(a)), y + s * (u * math.sin(a) + v * math.cos(a))) for u, v in points]
    d.poly(at((-7, 1), (-2, 1), (-4, 10), (-9, 9)), BLACK, round_=1)
    d.poly(at((-9, -3.4), (4, -3.4), (4, 2), (-9, 2)), GUN, round_=1)
    d.path(at((3, -1), (12, -1)), 3 * s, STEEL, round_=1)
    d.path(at((-6, -.8), (1, -.8)), 2.2 * s, BLUE, round_=.5, outline=.3)
    return d.path(at((-5, -.8), (0, -.8)), .8 * s, LIGHT, flat=True, outline=0)


def someone(d, x, y, s, colour):
    d.poly([(x - 5 * s, y + 9 * s), (x - 4.4 * s, y + 1.6 * s), (x + 4.4 * s, y + 1.6 * s), (x + 5 * s, y + 9 * s)], colour, round_=1.2)
    return d.oval(x, y - 2.4 * s, 2.9 * s, 3.3 * s, colour, round_=1.2)


def shot(d, x0, y0, x1, y1, w):
    d.path([(x0, y0), (x1, y1)], w, NAVY, round_=1).path([(x0 + .3 * (x1 - x0), y0 + .3 * (y1 - y0)), (x1, y1)], w * .72, BLUE, round_=.8, outline=0)
    return d.oval(x1, y1, w * .42, w * .42, LIGHT, flat=True, outline=0)


def fork(d, points, w=1.7):
    return d.path(points, w * 1.9, NAVY, round_=.6).path(points, w, BLUE, round_=.5, outline=0).path(points, w * .4, LIGHT, flat=True, outline=0)


def icons():
    out = {}

    def new(name):
        out["skull_" + name] = d = Drawing()
        return d

    d = new("volley")
    pistol(d, 9.6, 21, .92, -24)
    for x0, y0, x1, y1 in ((17, 9.4, 23.4, 5), (21.6, 13.4, 29.4, 9.4), (20.6, 19.4, 27.4, 18)):
        shot(d, x0, y0, x1, y1, 3.6)
    d = new("steady_hand")
    d.oval(18.6, 13.4, 11.6, 11.6, DARK, round_=1).oval(18.6, 13.4, 9, 9, "#0A0305", flat=True, outline=0)
    for x0, y0, x1, y1 in ((18.6, 0, 18.6, 7), (18.6, 20, 18.6, 27), (5.4, 13.4, 12, 13.4), (25, 13.4, 32, 13.4)):
        d.path([(x0, y0), (x1, y1)], 1.8, PALE, flat=True, outline=0)
    d.oval(18.6, 13.4, 3.2, 3.2, BLUE, round_=.8, outline=0).oval(18.6, 13.4, 1.4, 1.4, LIGHT, flat=True, outline=0)
    pistol(d, 9.4, 26, .66, -40)
    d = new("marks")
    for x, y, s in ((8.4, 20.6, .8), (23.6, 20.6, .8), (16, 25.4, 1.05)):
        d.oval(x, y, 8.4 * s, 4 * s, NAVY, round_=.8).oval(x, y, 7 * s, 3 * s, BLUE, flat=True, outline=0).oval(x, y, 5 * s, 2 * s, DEEP, flat=True, outline=0)
        d.poly([(x - 2.4 * s, y), (x - 3.4 * s, y - 9 * s), (x - .9 * s, y - 6 * s), (x, y - 16 * s), (x + 1.2 * s, y - 7 * s), (x + 3.2 * s, y - 11 * s), (x + 2.4 * s, y)], BLUE, round_=.9)
        d.poly([(x - 1 * s, y), (x, y - 9 * s), (x + 1 * s, y)], LIGHT, flat=True, outline=0)
    d = new("burnt")
    d.poly([(16, 1), (20.4, 7.6), (24.6, 5.4), (27.4, 14), (26, 23), (20, 30), (12, 30), (6, 23), (4.6, 14), (8, 6.6), (11.4, 9.4)], "#E8742A", round_=1.8)
    d.poly([(16, 6), (21.6, 12), (24, 18), (21, 27), (11, 27), (8, 18), (10.6, 12)], "#FFC24A", round_=1.4, outline=0)
    head(d, 16, 19.4, .92)
    d = new("charge")  # for the soldier_charge of both serums, that has the shield of Captain America
    for y, x0, x1, w in ((9, 5, 14, 2.2), (17, 0, 13, 3.4), (25, 4, 14, 2.6)):
        d.path([(x0, y), (x1, y)], w * 1.8, NAVY, round_=.8).path([(x0, y), (x1, y)], w, BLUE, round_=.6, outline=0)
    d.poly([(9, 31), (10.4, 21), (15, 17.6), (24, 18.4), (30.6, 23), (29, 27.4), (24, 26), (22.6, 31)], BLACK, round_=1.4)
    head(d, 20.4, 12.4, 1.06)
    d = new("beam")
    d.path([(9, 23), (30, 2)], 8.6, NAVY, round_=1.2).path([(9, 23), (30, 2)], 6, BLUE, round_=1, outline=0).path([(9, 23), (30, 2)], 2.4, LIGHT, flat=True, outline=0)
    d.rays(10.4, 21.6, 3, 8.6, 10, 2.2, BLUE, 12).oval(10.4, 21.6, 3, 3, LIGHT, flat=True, outline=0)
    pistol(d, 6.4, 26, .62, -45)

    d = new("commander")
    d.poly([(4, 31), (6, 25), (12, 23), (20, 23), (26, 25), (28, 31)], BLACK, round_=1.3)
    head(d, 16, 18, 1)
    d.poly([(5.6, 10.6), (7, 4), (16, 1), (25, 4), (26.4, 10.6), (16, 8.4)], BLACK, round_=1.4).path([(7, 10.4), (16, 8.6), (25, 10.4)], 1.7, DARK, round_=.5, outline=.3)
    d.poly([(16, 3), (18, 5), (16, 7), (14, 5)], BLUE, round_=.6, outline=.3)
    d = new("order")
    someone(d, 7.4, 21, .92, DARK), someone(d, 16, 21, .92, DARK)
    d.path([(4, 9), (22, 9)], 3.6, STEEL, round_=.8).poly([(20, 2.4), (30.4, 9), (20, 15.6)], RED, round_=1)
    d.arc(25.4, 24, 5, 0, 360, 1.7, BLUE, flat=False, outline=.4).oval(25.4, 24, 1.7, 1.7, LIGHT, flat=True, outline=0)
    d = new("voice")
    head(d, 9.4, 16, 1.02)
    for r, w in ((7, 2.2), (12, 2.4), (17, 2.6)):
        d.arc(12.4, 21, r, -52, 34, w, RED if r != 12 else BLUE, flat=False, outline=.5)
    d = new("spoils")
    d.poly([(8, 3), (24, 3), (23, 14), (18.4, 18.6), (18.4, 24), (23, 27), (23, 30), (9, 30), (9, 27), (13.6, 24), (13.6, 18.6), (9, 14)], RED, round_=1.6)
    for m in (-1, 1):
        d.arc(16 + m * 8, 9, 4.6, -90 if m > 0 else 90, 90 if m > 0 else 270, 2, RED, flat=False, outline=.5)
    fork(d, [(18.4, 4.6), (13.4, 11), (17.6, 11), (13.8, 17.6)], 1.8)

    d = new("living_weapon")
    d.oval(16, 16, 14.6, 14.6, NAVY, round_=1.4).oval(16, 16, 12.6, 12.6, DEEP, flat=True, outline=0)
    head(d, 16, 16, 1.22)
    for points in ([(3, 7), (7.6, 9.4), (6.4, 13), (10.4, 15.6)], [(29, 8), (24.6, 11), (26, 15), (21.6, 17.4)], [(9, 29), (11.4, 24.4), (14, 25.4), (15.4, 21)]):
        fork(d, points, 1.3)
    d = new("overflow")
    d.rays(16, 16, 5, 16, 14, 3.4, NAVY, 4).rays(16, 16, 5, 13.6, 14, 2.4, BLUE, 4)
    someone(d, 16, 14.4, 1.25, RED)
    d.oval(16, 19.4, 2.4, 2.4, LIGHT, round_=.6, outline=.3)
    d = new("reserve")
    d.poly([(9, 6), (23, 6), (25, 9), (25, 27), (23, 30), (9, 30), (7, 27), (7, 9)], GUN, round_=1.4).poly([(12, 2), (20, 2), (20, 6), (12, 6)], STEEL, round_=1)
    d.poly([(10, 10), (22, 10), (22, 27), (10, 27)], "#08131F", flat=True, outline=0)
    for i, colour in enumerate((BLUE, BLUE, BLUE)):
        d.poly([(11, 25.8 - i * 5.4), (21, 25.8 - i * 5.4), (21, 21.8 - i * 5.4), (11, 21.8 - i * 5.4)], colour, round_=.9, outline=0)
        d.path([(12.4, 23 - i * 5.4), (19.6, 23 - i * 5.4)], .8, LIGHT, flat=True, outline=0)
    d = new("conduit")
    someone(d, 11, 16.4, 1, DARK), someone(d, 21.6, 16.4, 1, DARK)
    d.path([(0, 17), (30, 17)], 6, NAVY, round_=1).path([(0, 17), (30, 17)], 4, BLUE, round_=.8, outline=0).path([(0, 17), (30, 17)], 1.5, LIGHT, flat=True, outline=0)
    d.poly([(25, 11), (32, 17), (25, 23)], BLUE, round_=1)
    return out


def vial():
    """The bottle of Erskine, as far as it goes: of another colour, cracked, and shut with the wax of HYDRA."""
    d = Drawing("#FF00FF")
    d.poly([(10, 11), (22, 11), (25, 15), (25, 27), (23, 30), (9, 30), (7, 27), (7, 15)], "#B9CBD8", round_=1.4)
    d.poly([(9, 17), (23, 17), (23, 26.6), (21.6, 28.4), (10.4, 28.4), (9, 26.6)], "#B01A28", round_=1.6, outline=.2)
    d.poly([(9, 17), (23, 17), (23, 19), (16, 20.4), (9, 19)], "#F0575A", flat=True, outline=0)
    d.poly([(12.4, 5), (19.6, 5), (19.6, 11.6), (12.4, 11.6)], "#CBD9E3", round_=1)
    d.poly([(11, 1.6), (21, 1.6), (20.4, 6.4), (11.6, 6.4)], "#5B1218", round_=1)
    fork(d, [(14, 20.6), (17.4, 22.6), (14.8, 24.4), (18, 27)], 1)
    d.path([(9.4, 15.6), (9.4, 24)], 1.1, "#F4FBFF", flat=True, outline=0)
    return d.path([(22.6, 13), (20.8, 15), (22.4, 16.4)], .7, "#42505C", flat=True, outline=0)


def plan(p):
    """His pistol, and the cell it drinks from."""
    p.line((4, 22), (12, 16), (60, 16), (60, 34), (12, 34), (4, 30), (4, 22))
    p.line((60, 19), (90, 19), (90, 31), (60, 31)), p.line((86, 16), (93, 16), (93, 34), (86, 34), (86, 16))
    for x in (66, 72, 78):
        p.line((x, 19), (x, 31))
    p.line((18, 20), (52, 20), (52, 30), (18, 30), (18, 20)), p.arc(35, 25, 13, ry=3)
    for x in (24, 46):
        p.line((x, 20), (x, 30))
    p.line((14, 34), (4, 72), (20, 76), (30, 34)), p.line((11, 46), (26, 50)), p.line((8, 58), (23, 62))
    p.arc(38, 40, 8, -20, 190), p.line((34, 34), (37, 42))
    p.line((56, 48), (84, 48), (84, 74), (56, 74), (56, 48)), p.line((60, 44), (80, 44), (80, 48)), p.line((60, 44), (60, 48))
    p.polygon(70, 61, 10, 4), p.polygon(70, 61, 6, 4), p.line((60, 34), (70, 44))


def mark():
    """In light, on black: added to what is behind."""
    n, k = 256, 4
    c = n * k / 2

    def at(r, a):
        return c + r * k * math.cos(math.radians(a)), c + r * k * math.sin(math.radians(a))

    def ring(r, w):
        return lambda d: d.ellipse([c - r * k, c - r * k, c + r * k, c + r * k], outline=255, width=round(w * k))

    def teeth(d):
        for i in range(24):
            a = i * 15
            d.polygon([at(106, a - 2), at(96 if i % 2 else 88, a), at(106, a + 2)], fill=255)

    def cube(d):
        """The Tesseract: one cube in another, seen on a corner."""
        outer, inner = [at(58, i * 60 - 90) for i in range(6)], [at(28, i * 60 - 90) for i in range(6)]
        for shape in (outer, inner):
            d.line(shape + shape[:2], fill=255, width=round(2.6 * k), joint="curve")
            for i in (1, 3, 5):
                d.line([(c, c), shape[i]], fill=255, width=round(1.8 * k))
        for o, i in zip(outer, inner):
            d.line([o, i], fill=255, width=round(1.4 * k))
    total = np.zeros((n, n, 3))
    for colour, soft, paint in (((87, 184, 255), 4, ring(112, 3)), ((87, 184, 255), 3, teeth), ((87, 184, 255), 4, cube), ((214, 240, 255), 2, ring(80, 1.4)), ((208, 48, 58), 3, ring(122, 2.4))):
        mask = Image.new("L", (n * k, n * k))
        paint(ImageDraw.Draw(mask))
        for blur, share in ((0, 1), (soft, .8)):
            m = mask.filter(ImageFilter.GaussianBlur(blur * k)) if blur else mask
            total = np.maximum(total, np.asarray(m.resize((n, n), Image.Resampling.BOX), float)[..., None] / 255 * share * np.array(colour))
    alpha = np.clip(total.max(axis=2) * 1.35, 0, 255)
    return Image.fromarray(np.dstack([np.clip(total, 0, 255), alpha]).astype("uint8"))


if __name__ == "__main__":
    for name, d in icons().items():
        drawing = Image.fromarray(np.clip(d.art, 0, 255).astype("uint8"))
        sheets.ability(drawing, "skull").save(sheets.TEX / "gui/ability" / f"{name}.png")
    sheets.item(Image.fromarray(np.clip(vial().art, 0, 255).astype("uint8")), True).save(sheets.TEX / "item/flawed_serum.png")
    sheet = gen_blueprints.Plan()
    plan(sheet)
    sheet.im.save(gen_blueprints.OUT / "red_skull.png", optimize=True)
    mark().save(sheets.TEX / "entity/skull_mark.png", optimize=True)
