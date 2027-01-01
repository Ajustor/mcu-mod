"""The Hexarch, sculpted like the suits: porcelain plates over an indigo frame, inlaid with brass, six settings for the stones. And the two outfits of
our own for a synthezoid, Ivory and Dusk: the same frame, other plates, a face with two eyes, one setting.

Outputs: suit_models/{hexarch,ivory,dusk}.json, textures/entity/synth/<name>{,_light,_gem_0..5,_edge_0..5}.png. What the stones bring (petals on the shoulders,
blades along the forearms, the broken ring) are moving parts, which the game shows or not.
Usage: python tools/hexarch_body.py            -> build/hexarch.png too, each stage from four sides
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import moving_bodies as m  # noqa: E402
from gen_suit_models import Box, hexc, pair, panel, rect, seam, shade  # noqa: E402
from hydra_bodies import line, save  # noqa: E402
from shield_bodies import parts_of  # noqa: E402
from suit_finish import fine  # noqa: E402

EDGE = hexc("#F4F0FF")
GEMS = [hexc(c) for c in ("#3A86FF", "#FFD23F", "#E0243C", "#A64DFF", "#38E8B0", "#FF8A1F")]        # in the order of InfinityStone
FACETS = [tuple(min(255, int(v + (255 - v) * 0.55)) for v in c[:3]) + (255,) for c in GEMS]
OUT = g.ASSETS / "textures" / "entity" / "synth"
#         plates     lower      frame      cells      inlay      light
LOOKS = {
    "hexarch": ("#CFD0E0", "#514D78", "#1B1730", "#443C6E", "#B08D4E", "#8CF5DC"),
    "ivory": ("#EFE9DA", "#B9AE97", "#2A2723", "#5B5347", "#C9CED8", "#BFEFFF"),
    "dusk": ("#4A4F78", "#2F3354", "#141420", "#3A2F55", "#E08A5A", "#FFC46B"),
}


def wear(name):
    """Everything below is painted in the colours of that one from now on."""
    global PEARL, LOW, FRAME, WIRE, BRASS, LIGHT, D, DL
    PEARL, LOW, FRAME, WIRE, BRASS, LIGHT = (hexc(c) for c in LOOKS[name])
    D, DL = seam(PEARL), seam(LOW)


def hexagon(colour, x, y, r, flat=False):
    return "poly", colour, [(x + r * math.cos(math.radians(60 * k + (0 if flat else 30))), y + r * math.sin(math.radians(60 * k + (0 if flat else 30)))) for k in range(6)]


def inlaid(*points, w=0.13):
    """A thread of brass in a groove."""
    return line(D, *points, w=w + 0.1) + line(BRASS, *points, w=w)


def frame(step=1.0):
    """What is under the plates: small cells, one in three of them lighter."""
    @fine
    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return FRAME
        size = int(4 * step)
        row = y // size
        u = (x + (row % 2) * size // 2) % size
        if u == 0 or y % size == 0:
            return shade(FRAME, 0.6)
        return WIRE if (x // size * 7 + row * 5) % 3 == 0 else FRAME
    paint.metal = True
    return paint


def setting(i, size=2.0):
    """A stone in six claws."""
    c = size / 2
    return panel(BRASS, front=[hexagon(FRAME, c, c, c * 0.95), hexagon(GEMS[i], c, c, c * 0.72), ("poly", FACETS[i], [(c - c * .5, c - c * .3), (c, c - c * .62), (c + c * .15, c - c * .1)])])


def mask():
    """28 x 30: an oval with no mouth and no nose, a keel of brass, one slit from temple to temple."""
    @fine
    def paint(face, x, y, w, h):
        if face != "front":
            return shade(PEARL, 0.82)
        k = abs(x - (w - 1) / 2)
        slit = 12.5 + k * 0.16
        if k < 12 and slit <= y < slit + 2.2:
            return LIGHT
        if k < 13 and slit - 1.3 <= y < slit + 3.5:
            return FRAME
        if k < 0.9 and y > 17:
            return BRASS
        if k < 1.9 and y > 17:
            return D
        if abs(k - 11 + max(0, y - 18) * 0.62) < 0.6 and y > 17:
            return BRASS
        if k > 11.6 - max(0, y - 18) * 0.62 and y > 17:
            return shade(LOW, 0.9)
        if y < slit - 1.3:
            if abs(k - 5.5 - y * 0.42) < 0.6:
                return BRASS
            return shade(PEARL, 1.08 if k < 5.5 + y * 0.42 else 0.94)
        return shade(PEARL, 1.04)
    paint.metal = True
    return paint


def visage():
    """28 x 30: smooth as well, with two eyes set deep, the mouth a mere line."""
    @fine
    def paint(face, x, y, w, h):
        if face != "front":
            return shade(PEARL, 0.82)
        k = abs(x - (w - 1) / 2)
        if 2.6 < k < 8.6 and 13 + (k - 5.5) ** 2 * 0.07 <= y < 15.6:
            return LIGHT if 3.6 < k < 7.6 else FRAME
        if 2 < k < 9.4 and 12 <= y < 16.8:
            return shade(LOW, 0.55)
        if abs(k - 9.5 + abs(y - 16) * 0.30) < 0.55 and y > 3:
            return BRASS
        if k < 3.4 and y == 24:
            return D
        if k < 1 and 16 < y < 21:
            return shade(PEARL, 1.14)
        if k > 9.5 - abs(y - 16) * 0.30:
            return LOW if y > 16 else shade(PEARL, 0.9)
        return shade(PEARL, 1.06 if y < 11 else 1.0)
    paint.metal = True
    return paint


def countenance():
    """28 x 30: what is behind the mask. Dark skin of small cells, a hard brow, eyes of light, seams where the jaw opens."""
    skin, lit, deep = hexc("#3B3566"), hexc("#5A5290"), hexc("#16122A")

    @fine
    def paint(face, x, y, w, h):
        if face != "front":
            return skin
        k = abs(x - (w - 1) / 2)
        brow = 12.2 - k * 0.22
        if 2.4 < k < 9 and brow + 1.4 <= y < brow + 3.4 - max(0, k - 7) * 0.6:
            return LIGHT
        if 1.6 < k < 10 and brow <= y < brow + 4.6:
            return deep
        if y < brow and y > brow - 2.4 and k < 11:
            return lit
        if k < 1.3 and 13 < y < 20:                                  # nose
            return lit
        if k < 2.2 and y == 20:
            return deep
        if k < 4.6 and y == 24:                                      # mouth
            return deep
        if k < 3.4 and y == 26:
            return lit
        if abs(k - 6.4 - (y - 20) * 0.1) < 0.5 and y > 17:             # the seams of the jaw
            return BRASS if y % 4 else deep
        if 6.9 < k < 11 and 17 < y < 19 + (k - 7) * 0.5:               # cheekbone
            return lit
        if k > 12 - max(0, y - 20) * 0.5:
            return deep
        cell = (x + (y // 3 % 2) * 2) % 4 == 0 or y % 3 == 0
        return shade(skin, 0.86) if cell and y < 9 else skin
    paint.metal = True
    return paint


def body(sixfold):
    low = panel(LOW)
    head = [
        Box("head", -3.5, -7.5, -3.5, 7, 7.5, 7, panel(PEARL, top=inlaid((3.5, 0), (3.5, 7)) + line(D, (1.2, 0), (1.9, 7)) + line(D, (5.8, 0), (5.1, 7)), sides=inlaid((0, 2.4), (3, 2), (5, 4.6), (7, 4.6)) + [hexagon(FRAME, 3.4, 5, 1.3), hexagon(BRASS, 3.4, 5, 0.8), hexagon(FRAME, 3.4, 5, 0.45)],
                                                          back=inlaid((3.5, 0), (3.5, 4)) + [("poly", FRAME, [(2, 4), (5, 4), (4.4, 7.5), (2.6, 7.5)])] + [x for y in (4.9, 5.8, 6.7) for x in line(WIRE, (2.3, y), (4.7, y))])),
        Box("head", -3.5, -7.8, -4.0 if sixfold else -4.3, 7, 7.5, 1, countenance() if sixfold else visage()),
        Box("head", -2.5, -8.3, -3.6, 5, 1, 6.5, panel(PEARL, top=inlaid((2.5, 0), (2.5, 6.5)), front=inlaid((0, 0.8), (2.5, 0.2), (5, 0.8)))),
        Box("head", -1.5, -0.9, -3.9, 3, 1, 1.5, panel(LOW, front=line(BRASS, (0, 0.3), (3, 0.3)))),
        Box("head", -2, -1, -2.5, 4, 1.5, 4.5, frame(0.5)),
        Box("head", -1, -7.6, -4.4 if sixfold else -5, 2, 2, 1, setting(1)),
    ]
    head += pair("head", -4.1, -5.4, -2.6, 1, 4, 3.5, panel(PEARL, right=inlaid((0.4, 0), (1.2, 2), (0.4, 4)) + [("poly", LOW, [(1.8, 0.8), (3, 0.8), (3, 3.2), (1.8, 3.2)])]), rot=(8, 0, 4))
    head += pair("head", -3.9, -7.6, 0.4, 0.5, 2, 4, panel(LOW, sides=line(DL, (0, 1), (4, 1))), rot=(-14, 6, 0))

    chest = [
        Box("body", -3.5, 0, -1.75, 7, 7, 3.5, frame()),
        Box("body", -2.5, 6.5, -1.5, 5, 4, 3, frame(0.5)),
        # The cell in the middle, and what comes out of it.
        Box("body", -2, 1.8, -3.5, 4, 4, 1.5, panel(BRASS, front=[hexagon(FRAME, 2, 2, 1.9), hexagon(PEARL, 2, 2, 1.55), hexagon(FRAME, 2, 2, 1.25)])),
        *([Box("body", -1, 2.8, -4.1, 2, 2, 1, setting(3))] if sixfold else []),
        Box("body", -1, 6, -2.6, 2, 3.5, 1, panel(LOW, front=[s for y in (0.8, 1.7, 2.6) for s in line(DL, (0, y), (2, y))] + line(BRASS, (1, 0), (1, 3.5), w=0.16))),
        Box("body", -0.5, 0, 2, 1, 10, 1, panel(BRASS, back=[s for y in range(1, 10) for s in line(shade(BRASS, 0.5), (0, y), (1, y))])),
        Box("body", -3.5, 9.4, -2.2, 7, 1.5, 4.5, panel(PEARL, around=inlaid((0, 0.75), (7, 0.75)))),
        Box("body", -1.5, 9.1, -2.8, 3, 2, 1, panel(BRASS, front=[hexagon(FRAME, 1.5, 1, 0.85), hexagon(LIGHT, 1.5, 1, 0.35)])),
        Box("body", -1.5, 10.8, -2.3, 3, 2, 4.5, panel(LOW, front=line(DL, (1.5, 0), (1.5, 2)))), Box("body", -3, 10.8, -1.5, 6, 1.5, 3, frame()),
    ]
    breast = panel(PEARL, front=inlaid((0, 0.9), (2.2, 0.9), (3.2, 2.2), (3.2, 4)) + line(D, (0, 3.2), (1.6, 3.2), (2.5, 4.8)) + [hexagon(LOW, 1.1, 2, 0.62)], sides=line(D, (0, 2.6), (2, 2.6)))
    chest += pair("body", -4.4, 0.4, -3.1, 4, 5, 2, breast, rot=(4, 10, 3))
    chest += pair("body", -4, 5, -2.5, 2.5, 1.5, 1.5, panel(LOW, front=line(DL, (0, 0.8), (2.5, 0.8))), rot=(0, 8, 20))
    chest += pair("body", -4.0, -0.7, -2.4, 3, 1, 5, panel(PEARL, top=inlaid((1, 0), (1, 5)), around=line(BRASS, (0, 0.8), (5, 0.8))), rot=(0, 0, -11))
    chest += pair("body", -4.3, 4.2, -1.7, 1, 4, 3.5, panel(PEARL, right=[hexagon(FRAME, 1.75, 1.4, 0.95), hexagon(WIRE, 1.75, 1.4, 0.5)] + inlaid((0, 3), (1.75, 2.6), (3.5, 3))), rot=(0, 0, -13))
    chest += pair("body", -3.1, 7, -2.1, 1, 3, 4, panel(LOW, sides=line(DL, (1.3, 0), (1.3, 3)) + line(DL, (2.7, 0), (2.7, 3))), rot=(0, 0, -4))
    chest += pair("body", -4.2, 0.3, 1.2, 3.5, 5, 1.5, panel(PEARL, back=inlaid((0.5, 0), (1.6, 2.4), (0.8, 5)) + [hexagon(FRAME, 2.4, 1.8, 0.8), hexagon(WIRE, 2.4, 1.8, 0.45)]), rot=(4, 0, 3))
    chest += pair("body", -3.5, 5.2, 1.1, 2.5, 3.5, 1, panel(LOW, back=line(DL, (0, 1.1), (2.5, 1.6)) + line(DL, (0, 2.3), (2.5, 2.7))), rot=(-5, 0, -7))

    if sixfold:                                                       # broader than the two others
        chest += pair("body", -4.9, -1.6, -2.9, 3.5, 1.5, 6, panel(PEARL, top=inlaid((1.2, 0), (1.2, 6)), around=inlaid((0, 1), (6, 1))), rot=(0, 0, -20))
        chest += pair("body", -2.3, -2.0, 1.2, 2, 2.5, 1, panel(LOW, back=line(BRASS, (0, 0.4), (2, 0.4)), front=line(BRASS, (0, 0.4), (2, 0.4))), rot=(-16, 0, 8))
    arms = [
        Box("arm", -2.5, -1, -1.5, 3, 11, 3, frame()),
        Box("arm", -3.6, -2.4, -2.25, 4, 3, 4.5, panel(PEARL, around=inlaid((0, 2.2), (4.5, 2.2)), top=inlaid((1, 0), (1, 4.5))), rot=(0, 0, -7)),
        Box("arm", -3.2, 0.8, -1.9, 1, 3.5, 4, panel(PEARL, right=[hexagon(FRAME, 2, 1.7, 1.15), hexagon(LOW, 2, 1.7, 0.7)], around=line(BRASS, (0, 0.3), (4, 0.3)))),
        Box("arm", -2.3, 1, -2.1, 2.5, 3, 1, panel(LOW, front=line(DL, (0.8, 0), (0.8, 3)) + line(DL, (1.7, 0), (1.7, 3)))),
        Box("arm", -2.3, 1, 1.1, 2.5, 3, 1, panel(LOW, back=line(DL, (1.25, 0), (1.25, 3)))),
        Box("arm", -3, 4.5, -2, 4, 1, 4, panel(BRASS, around=line(shade(BRASS, 0.5), (0, 0.5), (4, 0.5)))),
        Box("arm", -2.9, 5.4, -1.9, 4, 3.5, 4, panel(PEARL, around=inlaid((0, 3), (4, 3)), right=[("poly", LOW, [(1, 0.4), (3, 0.4), (2.6, 2.4), (1.4, 2.4)])], back=line(D, (2, 0), (2, 3)))),
        Box("arm", -2.5, 8.7, -1.5, 3, 1.5, 3, panel(LOW, bottom=[hexagon(FRAME, 1.5, 1.5, 1.2), hexagon(LIGHT, 1.5, 1.5, 0.6)], around=line(DL, (0, 0.6), (3, 0.6)))),
        *([] if not sixfold else [Box("right_arm", -2.6, -2, -3.2, 2, 2, 1, setting(0)), Box("left_arm", -2.6, -2, -3.2, 2, 2, 1, setting(2)),
        Box("right_arm", -1.9, 5.9, -2.6, 2, 2, 1, setting(4)), Box("left_arm", -1.9, 5.9, -2.6, 2, 2, 1, setting(5))]),
    ]
    finger = panel(PEARL, around=line(D, (0, 0.9), (1, 0.9)))
    arms += [Box("arm", -2.4, 9.8, -1.6 + i * 0.9, 0.5, 2, 0.5, finger, rot=((1 - i) * 3, 0, -8)) for i in range(4)] + [Box("arm", 0, 9.2, -1.5, 0.5, 1.5, 0.5, finger, rot=(-10, 0, 14))]

    legs = [
        Box("leg", -1.5, 0, -1.5, 3, 11, 3, frame()),
        Box("leg", -1.9, 0.5, -2.2, 3.5, 5, 1.5, panel(PEARL, front=inlaid((0.5, 0), (1.75, 2.2), (1.75, 5)) + line(D, (3, 0), (1.75, 2.2)), sides=line(D, (0, 2), (1.5, 2.6)))),
        Box("leg", -2.4, 0.2, -1.6, 1, 5, 3.5, panel(PEARL, right=[hexagon(FRAME, 1.75, 1.6, 0.95), hexagon(WIRE, 1.75, 1.6, 0.5)] + inlaid((0.5, 5), (1.75, 3.4), (3, 5)))),
        Box("leg", -1.5, 0.8, 1, 3, 4, 1, panel(LOW, back=line(DL, (1.5, 0), (1.5, 4)) + line(DL, (0, 2), (3, 2)))),
        Box("leg", -1.5, 5, -2.8, 3, 2, 1.5, panel(BRASS, front=[hexagon(FRAME, 1.5, 1, 0.85), hexagon(PEARL, 1.5, 1, 0.5)])),
        Box("leg", -2, 6.6, -2.4, 4, 4, 2, panel(PEARL, front=inlaid((2, 0), (2, 2.4), (0.6, 4)) + line(D, (2, 2.4), (3.4, 4)), sides=line(D, (0, 1.4), (2, 0.8)))),
        Box("leg", -1.75, 6, 0.4, 3.5, 4, 1.5, panel(PEARL, back=[("poly", LOW, [(1, 0.6), (2.5, 0.6), (2.1, 3), (1.4, 3)])] + line(BRASS, (0, 3.6), (3.5, 3.6))), rot=(5, 0, 0)),
        Box("leg", -2.1, 10.3, -1.9, 4, 1, 4, panel(BRASS, around=line(shade(BRASS, 0.5), (0, 0.5), (4, 0.5)))),
        Box("leg", -1.9, 10.7, -3.2, 3.5, 1.5, 5, panel(PEARL, top=inlaid((1.75, 0), (1.75, 3)), around=line(D, (0, 0.9), (5, 0.9)), bottom=[hexagon(FRAME, 1.75, 2.5, 1.3), hexagon(LIGHT, 1.75, 2.5, 0.6)])),
    ]
    return head + chest + arms + legs


def moving():
    petal = panel(PEARL, top=inlaid((0.7, 0), (0.7, 5)), around=line(BRASS, (0, 0.3), (6, 0.3)), right=inlaid((0, 0.9), (2.5, 0.5), (5, 0.9)))
    petals = [Box("_", -4, -1, -2.75, 4.5, 1, 5.5, petal, rot=(0, 0, -20)), Box("_", -4.9, 0.1, -2.25, 3.5, 1, 4.5, petal, rot=(0, 0, -44)), Box("_", -4.9, 1.6, -1.75, 2.5, 1, 3.5, panel(LOW, around=line(BRASS, (0, 0.3), (4, 0.3))), rot=(0, 0, -66))]
    fin = panel(WIRE, sides=line(BRASS, (0, 0.4), (2.5, 0.9)) + line(FRAME, (1.2, 1), (1.2, 7)))
    keen = panel(EDGE)
    blades = [Box("_", -0.25, -3, -1, 0.5, 7, 2.5, fin), Box("_", -0.25, -5, 0.6, 0.5, 9, 0.5, keen, rot=(-9, 0, 0)), Box("_", -0.5, 1, -1.6, 1, 2, 1.5, panel(BRASS, around=line(shade(BRASS, 0.5), (0, 1), (2, 1))))]
    # Five sides of a hexagon: the one below is missing.
    ring, r = [], 7.0
    bar = panel(BRASS, around=line(shade(BRASS, 0.5), (0, 0.5), (7, 0.5)), front=[rect(FRAME, 1, 0.3, 6, 0.7)])
    for k in range(5):
        a = math.radians(-90 + 60 * (k - 2))
        ring.append(Box("_", r * 0.88 * math.cos(a) - 3.5, r * 0.88 * math.sin(a) - 0.5, -0.5, 7, 1, 1, bar, rot=(0, 0, math.degrees(a) + 90)))
    for k in range(6):
        a = math.radians(-90 + 60 * k + 30)
        if k not in (2, 3):
            ring.append(Box("_", r * math.cos(a) - 0.75, r * math.sin(a) - 0.75, -0.75, 1.5, 1.5, 1.5, panel(PEARL, front=[hexagon(EDGE, 0.75, 0.75, 0.5)], back=[hexagon(EDGE, 0.75, 0.75, 0.5)]), rot=(0, 0, math.degrees(a))))
    visor = [Box("_", -3.5, -0.3, -4.0, 7, 7.5, 1, mask()), Box("_", -1, -0.1, -4.6, 2, 2, 1, setting(1))]
    for side in (-1, 1):
        visor.append(Box("_", 3.3 * side - 0.25, 2.2, -3.6, 0.5, 3.5, 2, panel(PEARL, sides=inlaid((0, 0.5), (2, 1.2)) + line(D, (0, 2.6), (2, 2.2)))))
    # A mantle in four tails hung from the waist, each weighted by a plate.
    def tail(wide, long):
        cloth = shade(FRAME, 1.25)
        ink = shade(cloth, 0.6)
        weave = [s for y in range(1, int(long)) for x in range(int(wide) + 1) for s in line(ink, (x + 0.5 * (y % 2), y), (x + 0.5 * (y % 2), y + 0.5), w=0.07)]
        drawn = weave + line(BRASS, (0.35, 0), (0.35, long), w=0.12) + line(BRASS, (wide - 0.35, 0), (wide - 0.35, long), w=0.12) + [hexagon(BRASS, wide / 2, long - 1.3, 0.85), hexagon(FRAME, wide / 2, long - 1.3, 0.5)]
        return Box("_", -wide / 2, 0, -0.25, wide, long, 0.5, panel(cloth, front=drawn, back=drawn))
    tails = m.both("tail", "body", (-2.05, 10, 2.5), [tail(3.5, 11)]) + m.both("flap", "body", (-4.2, 10.2, 0.6), [tail(3, 8)])
    return [m.Moving("mask", "head", (0, -7.5, -0.3), visor)] + tails + m.both("petals", "arm", (0, -2, 0), petals) + m.both("blade", "arm", (-3.6, 6, 1), blades) + [m.Moving("ring", "head", (0, -4.5, 5), ring)]


def publish(name):
    wear(name)
    g.GLOWING.update((LIGHT, EDGE, *GEMS, *FACETS))
    sixfold = name == "hexarch"
    boxes, more = body(sixfold), moving() if sixfold else []
    every = boxes + m.flatten(more)
    height = g.pack(every)
    (g.ASSETS / "suit_models" / f"{name}.json").write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "slots": {"all": parts_of(boxes)}, "moving": [x.to_json() for x in more]}, indent=1) + "\n", encoding="utf-8", newline="\n")
    lit = m.painted(name, every, height)

    def where(*colours):
        return np.any([(lit == c).all(-1) for c in colours], 0)

    def only(end, mask, colour=None):
        save(np.where(mask[..., None], lit if colour is None else np.array(colour, np.uint8), 0).astype(np.uint8), OUT / f"{name}{end}.png")
    base = lit.copy()
    for i, (gem, facet) in enumerate(zip(GEMS, FACETS)):
        if sixfold or i == 1:
            only(f"_gem_{i}", where(gem, facet))
        if sixfold:
            only(f"_edge_{i}", where(EDGE), gem)
        base[where(gem)] = shade(FRAME, 1.5)                     # an empty setting
        base[where(facet)] = shade(WIRE, 1.1)
    only("_light", where(LIGHT))
    base[where(LIGHT)] = shade(LIGHT, 0.3)
    save(base, OUT / f"{name}.png")
    print(name, len(every), "boxes, atlas", g.ATLAS_W, "x", height)
    flap = {"right_flap": (0, np.radians(80), 0), "left_flap": (0, np.radians(-80), 0)} if sixfold else {}
    closed = m.shown(m.stood(boxes, more, flap), (25, 0, 90, 205), scale=14)
    return closed if not sixfold else np.concatenate([closed, m.shown(m.stood(boxes, more, {**flap, "mask": (np.radians(-82), 0, 0)}), (25, 0, 90, 205), scale=14)])


def main():
    m.sheet(Path("build") / "hexarch.png", *[publish(name) for name in LOOKS if name != "hexarch"])        # not in the game for now: that form keeps the body it is in


if __name__ == "__main__":
    main()
