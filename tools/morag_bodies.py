"""Those who come for the Orb on Morag: Korath, half of whose skull is metal, and the soldiers he brings, who look like insects. Made like the suits.

Outputs: suit_models/<body>.json and textures/entity/morag/<body>.png with <body>_glow.png.
Usage: python tools/morag_bodies.py            -> build/morag.png too: each of them from all sides, aiming and striking, next to Fury
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
from gen_suit_models import Box, cloth, hexc, horn_line, pair, panel, rect, seam, sewn, shade  # noqa: E402
from hydra_bodies import BLACK, Kit, line, ring  # noqa: E402
from moving_bodies import Moving, both, fist, flatten, hand, matrix, plated, publish, reach, sheet, shown, stood  # noqa: E402
from outrider_bodies import chitin  # noqa: E402
from shield_bodies import fury, mix  # noqa: E402
from suit_finish import fine  # noqa: E402

COLD, IRIS = hexc("#9BE8FF"), hexc("#57C6F2")       # what shines: the lights of his skull, of their weapons; and his eyes
GLOWS = (COLD, IRIS)
FOLDER = "morag"
# Where the rifle is held, in the hand; and where the other hand goes, from there.
GRIP, FORE = (-1, 9, -0.4), (0, -1.6, -7.5)
SLUNG, ACROSS = (-3.4, 9.4, 4.3), (0, -math.pi / 2, -0.72)             # across his back, the barrel over the left shoulder


# ---------------------------------------------------------------------------------------------------------------- Korath
SKIN, IRON, BRONZE = hexc("#4C3328"), hexc("#565D68"), hexc("#A06E3A")


@fine
def hunter(side, x, y, w, h):
    """28 x 32: a long dark face, the mouth shut tight, metal let into the brow and down the left cheek."""
    deep, dz = shade(SKIN, 0.66), seam(IRON)
    if side == "bottom":
        return shade(SKIN, 0.6)
    if side == "top":
        return shade(SKIN, 1.12)
    if side == "back":
        return deep if y > 24 and y % 3 == 0 else shade(SKIN, 0.95)
    if side != "front":
        f = x if side == "left" else w - 1 - x                           # from the face backwards
        if f < 9 and abs(y - 21 - f * 0.35) < 1.1:
            return shade(SKIN, 0.78)
        if f < 9 and abs(y - 18.4 - f * 0.35) < 0.8:
            return shade(SKIN, 1.16)
        return shade(SKIN, 0.92)
    a, m = x - 13.5, abs(x - 13.5)
    # The metal: a band under the brow plates, and a strip that goes down the left cheek to the jaw.
    if a > 0 and abs(a - 10.4 + (y - 18) * 0.16) < 1.5 and y > 16:
        return dz if abs(abs(a - 10.4 + (y - 18) * 0.16) - 1.2) < 0.35 else shade(IRON, 1.15 if y % 5 else 0.6)
    eye = 15.4 - 0.10 * (m - 6)
    if 3.4 < m < 9.0 and abs(y - eye) < 1.1 - (0.5 if m < 4.3 or m > 8 else 0):
        return IRIS if 5.0 < m < 7.6 else hexc("#A9A6A0")
    if 2.8 < m < 10 and -2.6 < y - eye < 0:
        return shade(SKIN, 0.42)                                         # what the brow plates hide from the light
    if m < 0.8 and 9 < y < 14:
        return deep
    if ((m - 6.2) / 4.8) ** 2 + ((y - 16.0) / 3.6) ** 2 < 1:
        return shade(SKIN, 0.70)
    if abs(y - 21.4) < 0.7 and 0.9 < m < 3.0:
        return shade(SKIN, 0.48)
    if 1.0 < m < 2.3 and 13 < y < 21:
        return shade(SKIN, 0.78 if a > 0 else 1.18)
    if abs(y - 25.0 + m * 0.10) < 0.6 and m < 4.6:
        return shade(SKIN, 0.38)
    if 25.4 < y < 27.2 and m < 3.0:
        return shade(SKIN, 1.16)
    if 23 < y < 24.6 and m < 3.4:
        return shade(SKIN, 0.86)
    if y > 28.6 and m < 1.0:
        return deep
    if m > 7 and abs(y - 19.4 + (m - 7) * 0.4) < 0.9:
        return shade(SKIN, 1.24)                                         # the cheekbones
    if m > 6.4 and 20 < y < 28 and m > 6.8 + abs(y - 23.5) * 0.5 or m > 13 - max(0, y - 25) * 0.9:
        return shade(SKIN, 0.72)
    if a < 0 and abs(a + 5.4 - (y - 24) * 0.45) < 0.6 and 20 < y < 28:
        return mix(SKIN, hexc("#A8705E"), 0.6)                           # an old cut across the right cheek
    return shade(SKIN, 1.12 if y < 11 and m < 8 or m < 1 else 1.0)


def korath_head():
    iron, d, lamp = IRON, seam(IRON), COLD
    steel = lambda light=1.0, **k: panel(shade(iron, light), **k)  # noqa: E731
    bronze, db = shade(BRONZE, 1.05), seam(BRONZE)
    skin = lambda light, seed: cloth(shade(SKIN, light), seed, 0.02)  # noqa: E731
    out = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, hunter), Box("head", -3, -8.4, -3, 6, 1, 6, skin(1.12, 5)),
        Box("head", -0.5, -5.2, -4.05, 1, 2.5, 1, skin(1.1, 6), rot=(-10, 0, 0)), Box("head", -1.5, -0.9, -3.8, 3, 1, 1, skin(1.06, 7)),
        # The band over the skull, from between the eyes to the neck, its three lights.
        Box("head", -1, -8.95, -3.9, 2, 1, 7.5, steel(1.1, top=line(d, (0.35, 0), (0.35, 7.5)) + line(d, (1.65, 0), (1.65, 7.5)) + [t for z in (1.5, 3.7, 5.9) for t in (("disc", d, 1, z, 0.5), ("disc", lamp, 1, z, 0.28))])),
        Box("head", -1, -9.0, -4.35, 2, 2.5, 0.5, steel(1.15, front=line(d, (0.3, 0), (1, 2.2), (1.7, 0)) + [rect(lamp, 0.8, 0.4, 1.2, 1.3)])),
        Box("head", -0.5, -6.9, -4.3, 1, 1.5, 0.5, steel(1.3)),
        # What serves him for a brow: two plates that fall towards the nose, edged with bronze.
        *pair("head", -3.9, -6.9, -4.25, 3.5, 1.5, 0.5, steel(1.05, front=line(bronze, (0, 1.35), (3.5, 1.35), w=0.16) + line(d, (0, 0.95), (3.5, 0.95), w=0.09) + [("disc", d, 0.6, 0.45, 0.24)]), rot=(0, 0, 11)),
        # The sides: a plate over the temple, a hinge, and what he hears with.
        *pair("head", -4.05, -8.1, -3.4, 0.5, 2.5, 6, steel(0.95, sides=line(d, (0, 1.7), (2.2, 1.7), (3, 2.5)) + line(d, (3.4, 0), (3.4, 2.5)) + [rect(lamp, 4.0, 0.7, 5.3, 1.05), rect(d, 4.0, 1.4, 5.3, 1.6), ("disc", d, 0.7, 0.7, 0.22)])),
        *pair("head", -4.35, -5.7, -1.3, 1, 2.5, 2.5, steel(1.0, sides=ring(d, 1.25, 1.25, 0.95, 0.12) + ring(bronze, 1.25, 1.25, 0.62, 0.13) + [("disc", BLACK, 1.25, 1.25, 0.45), ("disc", lamp, 1.25, 1.25, 0.26)])),
        *pair("head", -3.95, -3.3, -2.2, 0.5, 2, 4, steel(0.8, sides=line(d, (0, 0.9), (4, 0.9)) + line(bronze, (0, 1.85), (4, 1.85), w=0.13))),
        # The nape: ribs, and the two pipes that run into the collar.
        Box("head", -3, -7.9, 3.3, 6, 3.5, 0.5, steel(0.85, back=line(d, (3, 0), (3, 3.5)) + line(d, (0, 1.7), (6, 1.7)) + [("disc", bronze, x, 0.8, 0.25) for x in (0.7, 5.3)])),
        Box("head", -2, -4.6, 3.3, 4, 3.5, 0.5, steel(0.7, back=[t for y in (0.6, 1.3, 2.0, 2.7) for t in line(BLACK, (0.4, y), (3.6, y), w=0.14)])),
    ]
    pipe = panel(shade(BLACK, 2.2), around=[t for y in (0.4, 1.0, 1.6) for t in line(shade(iron, 1.2), (0, y), (1, y), w=0.08)])
    for side in (1, -1):
        out += horn_line("head", [(-3.8, -3.9, 1.2), (-3.9, -2.6, 2.6), (-3.2, -1.2, 3.5), (-2.4, 0.2, 3.6)], (0.7, 0.7), (0.7, 0.7), pipe, side, steps=2)
    return out


def korath_rifle():
    """As long as his leg: a cell across it, two rails around the bore, a heel of bronze. Along -z, held at the origin."""
    dark, d = hexc("#33373F"), seam(hexc("#33373F"))
    k = lambda light=1.0, **f: panel(shade(dark, light), **f)  # noqa: E731
    b, db = lambda light=1.0, **f: panel(shade(BRONZE, light), **f), seam(BRONZE)  # noqa: E731
    slits = [rect(BLACK, 0.4, 0.3, 3.6, 1.7), *[rect(COLD, x, 0.5, x + 0.55, 1.5) for x in (0.65, 1.75, 2.8)]]
    r = "rifle"
    return [
        Box(r, -0.5, -1.7, -0.8, 1, 3.5, 1.5, sewn(cloth(hexc("#221D1C"), 3, 0.05), around=[t for y in (0.8, 1.5, 2.2, 2.9) for t in line(BLACK, (0, y), (1.5, y), w=0.09)]), rot=(14, 0, 0)),
        Box(r, -1.5, -4.9, -5, 3, 3, 8, k(1.15, sides=line(d, (0, 2.1), (3, 2.1), (4, 1.2), (8, 1.2)) + line(BRONZE, (0, 2.75), (8, 2.75), w=0.13) + [("disc", shade(dark, 1.9), 7.3, 0.6, 0.22), ("disc", shade(dark, 1.9), 0.7, 0.6, 0.22)], top=line(d, (0.6, 0), (0.6, 8)) + line(d, (2.4, 0), (2.4, 8)))),
        Box(r, -2, -4.4, -3.4, 4, 2, 4, k(0.9, sides=slits, top=line(d, (0, 2), (4, 2)))),                                                      # the cell
        Box(r, -0.5, -5.9, -4.4, 1, 1, 7, k(0.8, top=[t for z in range(1, 7) for t in line(BLACK, (0, z), (1, z), w=0.13)])), Box(r, -0.5, -6.7, 0.6, 1, 1, 1.5, b(1.05, back=[("disc", COLD, 0.5, 0.5, 0.26)])),
        # The bore, open between its two rails.
        Box(r, -1, -4.6, -13, 2, 1, 8, k(1.05, top=line(BRONZE, (1, 0), (1, 8), w=0.12), sides=line(d, (0, 0.5), (8, 0.5), w=0.1))), Box(r, -1, -2.7, -11.5, 2, 1, 6.5, k(0.95, sides=line(d, (0, 0.5), (6.5, 0.5), w=0.1))),
        Box(r, -0.5, -3.8, -12.5, 1, 1.5, 8, panel(shade(BLACK, 1.5), sides=[rect(COLD, z, 0.5, z + 0.9, 0.95) for z in (0.6, 2.2, 3.8, 5.4)])),
        *[Box(r, -1.5, -4.9, z, 3, 3.5, 1, b(light, around=line(db, (0, 0.6), (3, 0.6)) + line(db, (0, 2.9), (3, 2.9)))) for z, light in ((-6.1, 0.9), (-9.6, 1.0))],
        Box(r, -1.5, -5.2, -15.4, 3, 3.5, 2.5, k(1.1, front=[("disc", BLACK, 1.5, 1.7, 1.05), ("disc", shade(COLD, 0.6), 1.5, 1.7, 0.8), ("disc", COLD, 1.5, 1.7, 0.5)], around=line(BRONZE, (0, 0.15), (3, 0.15), w=0.12), sides=[rect(BLACK, 0.5, 0.9, 2, 1.3), rect(BLACK, 0.5, 1.9, 2, 2.3)])),
        Box(r, -0.5, -2.1, -15, 1, 2, 4, b(1.05, sides=line(db, (0.6, 1.5), (3.8, 0.5))), rot=(-9, 0, 0)),                                          # a tooth under the mouth
        Box(r, -1, -2.0, -9, 2, 1.5, 3, sewn(cloth(hexc("#221D1C"), 4, 0.05), around=[t for z in (0.7, 1.5, 2.3) for t in line(BLACK, (z, 0), (z, 1.5), w=0.09)])),    # where the left hand goes
        Box(r, -1, -4.4, 2.8, 2, 2, 4, k(0.95, sides=line(d, (0, 1), (4, 1)))), Box(r, -1, -4.6, 6.2, 2, 4, 1.5, b(0.95, back=line(db, (0, 1.3), (2, 1.3)) + line(db, (0, 2.7), (2, 2.7)), sides=line(db, (0.7, 0), (0.7, 4)))),
        Box(r, -0.5, -2.7, 3.4, 1, 0.5, 3.5, k(0.8), rot=(-16, 0, 0)), Box(r, -0.5, -0.4, -3.2, 1, 0.5, 2.5, k(0.8)),
        *horn_line(r, [(-1.7, -3.0, 1.6), (-2.2, -2.2, -1.5), (-1.9, -1.9, -4.4), (-1.3, -2.6, -6.2)], (0.6, 0.6), (0.6, 0.6), panel(shade(BLACK, 2)), steps=2),
    ]


def short_blade(part):
    """In the hand: broad, black, its edge ground bright. Along -z."""
    dark, bright = hexc("#3A3F48"), hexc("#C3CBD4")

    @fine
    def steel(face, x, y, w, h):
        if face in ("right", "left"):
            low = h - 1 - y
            return bright if low < 2 else hexc("#8E97A2") if low == 2 else BRONZE if y == 1 and x % 6 < 3 else dark
        return bright if face == "bottom" else dark
    steel.metal = True
    return [Box(part, -0.5, -0.75, -1.8, 1, 1.5, 4, sewn(cloth(hexc("#2A211D"), 5, 0.05), around=[t for z in (0.8, 1.6, 2.4, 3.2) for t in line(BLACK, (z, 0), (z, 1.5), w=0.1)])),
            Box(part, -1, -1.25, -2.3, 2, 2.5, 0.5, panel(BRONZE)), Box(part, -0.5, -1, 2.2, 1, 2, 0.5, panel(BRONZE)),
            Box(part, -0.25, -1, -7.8, 0.5, 2, 5.5, steel), Box(part, -0.25, -1.05, -11.2, 0.5, 1.5, 3.5, steel, rot=(-7, 0, 0)), Box(part, -0.25, -1.25, -12.8, 0.5, 1, 2, steel, rot=(-14, 0, 0))]


def korath():
    k = Kit("#2A2C33", "#1E1B1B", "#352A22", "#B07A3E", 311)
    dark, low = hexc("#32363F"), hexc("#272A31")
    e, d, lit = BRONZE, seam(dark), shade(dark, 1.7)
    p = lambda light=1.0, *cuts, **f: plated(shade(dark, light), e, *cuts, **f)  # noqa: E731
    q = lambda light=1.0, *cuts, **f: plated(shade(dark, light), shade(dark, 1.75 * light), *cuts, topped=False, **f)  # noqa: E731    # those that do not need to be seen from afar
    plain = lambda light=1.0, **f: panel(shade(low, light), **f)  # noqa: E731
    b, db = lambda light=1.0, **f: panel(shade(BRONZE, light), **f), seam(BRONZE)  # noqa: E731
    weave = hexc("#33353E")
    quilt = [t for y in range(0, 12, 2) for t in line(shade(weave, 0.6), (0, y), (2, y + 1), (4, y), w=0.09)]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(k.s, sides=[t for y in (1.5, 3.5, 5.5, 7.5) for t in line(k.worn, (0, y), (4, y + 0.7), w=0.08)], back=line(k.ds, (4, 0), (4, 12))), grow=0.3),
        # The gorget, in two rings, and the collar that stands behind it.
        Box("body", -3, -1.3, -3.1, 6, 1.5, 6, p(0.95, ((3, 0), (3, 1.1)))), Box("body", -3.5, -0.1, -3.4, 7, 1, 6.5, plain(1.1, around=line(seam(low), (0, 0.6), (7, 0.6)))),
        *pair("body", -4.0, -1.6, -2.4, 0.5, 2, 6, q(0.95), rot=(0, 0, -14)), Box("body", -3.5, -1.7, 3.0, 7, 2.5, 0.5, p(0.9, ((3.5, 0), (3.5, 2))), rot=(-9, 0, 0)),
        # The breast: two plates over two others, and between them what keeps him going.
        *pair("body", -4.5, 0.9, -3.6, 4, 5, 1.5, p(1.0, ((0.6, 4.2), (2.6, 3.4), (3.4, 1.2)), ((0.3, 1.9), (2.2, 1.7)), sides=line(d, (0, 2.5), (1.5, 2.5))), rot=(4, 8, 0)),
        *pair("body", -4.4, 0.3, -4.0, 3.5, 2, 1, p(1.18, ((0.5, 0.6), (3.0, 0.9)), front=[("disc", db, 0.7, 1.0, 0.28), ("disc", e, 0.7, 1.0, 0.17)]), rot=(9, 8, 6)),
        Box("body", -1, 0.7, -4.3, 2, 5.5, 1, plain(1.25, front=[rect(BLACK, 0.45, 0.5, 1.55, 4.9), rect(shade(COLD, 0.45), 0.65, 0.7, 1.35, 4.7), *[rect(COLD, 0.75, y, 1.25, y + 0.8) for y in (0.9, 2.0, 3.1, 4.0)], *line(e, (0.12, 0), (0.12, 5.5), w=0.09), *line(e, (1.88, 0), (1.88, 5.5), w=0.09)])),
        # Down to the belt, each under the one before.
        *[Box("body", -3.75 + n * 0.25, 5.4 + n * 1.35, -3.15 + n * 0.12, 7.5 - n * 0.5, 1.5, 1, q(1.1 - n * 0.08, ((3.0 - n * 0.25, 0.2), (3.75 - n * 0.25, 0.9), (4.5 - n * 0.25, 0.2)))) for n in range(3)],
        *[x for n in range(4) for x in pair("body", -4.75, 2.2 + n * 1.8, -1.9, 0.5, 2, 4, q(1.0 - n * 0.06), rot=(0, 0, 5))],
        Box("body", -4.5, 9.3, -2.5, 9, 1.5, 5, sewn(k.k, around=line(e, (0, 0.12), (9, 0.12), w=0.09) + line(e, (0, 1.38), (9, 1.38), w=0.09)), grow=0.06),
        Box("body", -1.5, 9.0, -3.2, 3, 2, 0.5, b(1.1, front=line(db, (0.4, 0.4), (1.5, 1.6), (2.6, 0.4)) + [("disc", db, 1.5, 0.6, 0.35), ("disc", COLD, 1.5, 0.6, 0.18)])),
        *pair("body", -3.7, 9.1, -3.1, 1.5, 2, 0.5, k.pouch(1.5, 2)),
        # Behind: two plates like wings, a spine of bronze, and the pack his arms are fed from.
        *pair("body", -4.1, 0.8, 2.1, 4, 5.5, 1, p(1.0, ((0.4, 0.6), (3.0, 4.6)), ((0.4, 2.2), (2.2, 4.8))), rot=(-3, -5, 0)),
        *pair("body", -3.7, 6.2, 2.05, 3.5, 2.5, 0.5, q(0.88, ((0.3, 0.7), (3.2, 1.4)))),
        *[Box("body", -0.75, 0.2 + n * 1.5, 2.9 - max(0, n - 3) * 0.25, 1.5, 1.5, 1, b(1.05 - 0.06 * n, back=line(db, (0, 1.2), (1.5, 1.2)) + [("disc", BLACK, 0.75, 0.6, 0.33), ("disc", COLD, 0.75, 0.6, 0.2)])) for n in range(6)],
        *pair("body", -3.3, 1.4, 2.8, 1.5, 4, 1, plain(1.2, back=[rect(BLACK, 0.35, 0.5, 1.15, 3.5), *[t for y in (1.0, 1.7, 2.4, 3.1) for t in line(shade(IRON, 1.1), (0.35, y), (1.15, y), w=0.1)]])),
    ]
    sleeve = sewn(cloth(weave, 312, 0.05), **fist(k.hide, quilt))
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.3),
        # Four plates down the shoulder, wide enough to be known from afar.
        Box("arm", -4.4, -3.6, -3, 5.5, 2, 6, p(1.15, right=line(d, (0.6, 0.6), (3, 1.2), (5.4, 0.6)) + [("disc", db, 3, 0.6, 0.34), ("disc", e, 3, 0.6, 0.2)], top=[*line(d, (1.6, 0), (1.6, 6)), *line(d, (4.0, 0), (4.0, 6)), *line(d, (1.6, 1.1), (4.0, 1.1)), *line(d, (1.6, 4.9), (4.0, 4.9)), *[t for z in (2.0, 2.7, 3.4, 4.1) for t in line(BLACK, (2.0, z), (3.6, z), w=0.14)], *[("disc", e, 0.8, z, 0.28) for z in (1, 3, 5)]]), rot=(0, 0, -13)),
        Box("arm", -4.6, -1.9, -2.75, 3, 1.5, 5.5, q(1.05), rot=(0, 0, -9)), Box("arm", -4.35, -0.6, -2.6, 2.5, 1.5, 5, q(0.95), rot=(0, 0, -6)), Box("arm", -4.0, 0.6, -2.4, 2, 2, 5, p(0.88), rot=(0, 0, -3)),
        Box("arm", -3.45, 2.9, -2.45, 5, 1, 5, sewn(k.k, around=line(e, (0, 0.15), (5, 0.15), w=0.08) + line(e, (0, 0.85), (5, 0.85), w=0.08))), Box("arm", -2.5, 2.4, 1.9, 3, 2, 1, q(1.0)),
        # The forearm: a shell in two lengths, a cell of light on its outer side.
        Box("arm", -3.6, 4.6, -2.6, 5, 2.5, 5, q(1.05, ((0.6, 0.4), (2.5, 1.6), (4.4, 0.4))), grow=(0.1, 0, 0.1)), Box("arm", -3.5, 6.9, -2.5, 5, 2, 5, p(0.88, ((0.6, 0.4), (2.5, 1.3), (4.4, 0.4)))),
        Box("arm", -4.1, 4.9, -1.5, 1, 3.5, 3, plain(1.3, right=[rect(BLACK, 0.6, 0.5, 2.4, 3.0), rect(COLD, 1.0, 0.8, 1.35, 2.7), rect(COLD, 1.7, 0.8, 2.05, 2.7)])),
        Box("arm", -2.5, 8.6, -2.75, 3, 1.5, 0.5, q(1.1, ((1, 0), (1, 1.2)), ((2, 0), (2, 1.2)))),
        Box("arm", -3.7, 9, -1.5, 0.5, 1, 3, b(0.9, right=[t for z in (0.75, 1.5, 2.25) for t in line(db, (z, 0), (z, 1))])),
        # On the right shoulder alone a crest; on the left what looks at whom he aims at.
        Box("right_arm", -3.4, -5.2, -2, 0.5, 2.5, 4.5, b(1.0, sides=line(db, (0.4, 2), (4.1, 0.8)) + line(db, (0.4, 1.2), (3.2, 0.3))), rot=(-10, 0, -16)),
        Box("left_arm", -3.3, -4.7, -1.5, 2, 1.5, 3, plain(1.35, front=[("disc", BLACK, 1, 0.75, 0.6), ("disc", COLD, 1, 0.75, 0.36)], sides=line(e, (0, 1.3), (3, 1.3), w=0.1), back=[rect(BLACK, x, 0.4, x + 0.35, 1.1) for x in (0.4, 0.95, 1.5)],
                                                                   top=[*[t for z in (0.6, 1.2, 1.8, 2.4) for t in line(d, (0.3, z), (1.7, z), w=0.12)], rect(COLD, 0.85, 2.6, 1.15, 2.85)]), rot=(0, 0, -13)),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(cloth(weave, 313, 0.05), around=quilt), grow=0.24),
        # Tassets, two lengths before and two on the side.
        Box("leg", -2.6, -0.9, -3.0, 3.5, 3.5, 0.5, p(1.05, ((0.4, 0.6), (1.75, 1.6), (3.1, 0.6))), rot=(-5, 0, 3)), Box("leg", -2.55, 2.2, -2.95, 3.5, 2.5, 0.5, q(0.9, ((0.4, 0.4), (1.75, 1.3), (3.1, 0.4))), rot=(-4, 0, 2)),
        Box("leg", -2.95, -0.9, -2.3, 0.5, 4, 4.5, q(1.0, sides=line(d, (0, 1.6), (4.5, 1.6))), rot=(0, 0, 5)), Box("leg", -2.85, 2.8, -2.1, 0.5, 2.5, 4, q(0.88), rot=(0, 0, 3)),
        Box("leg", -1.75, 4.6, -3.1, 3.5, 2.5, 1.5, q(1.15, front=ring(e, 1.75, 1.0, 0.62, 0.14) + [("disc", db, 1.75, 1.0, 0.4)])), Box("leg", -2.5, 5.0, -2.5, 5, 1, 5, k.k),
        *k.boots(6.8, 0.1)[:2], *k.boots(6.8, 0.1)[3:5],
        Box("leg", -1.5, 6.9, -2.95, 3, 3.5, 0.5, q(1.1, ((1.5, 0), (1.5, 3)), ((0.3, 0.6), (1.1, 2.6)), ((2.7, 0.6), (1.9, 2.6)))), Box("leg", -2.95, 7.2, -1.5, 0.5, 3, 3, q(0.95)),
        Box("leg", -2, 10.0, -3.7, 4, 1, 2, p(1.0), grow=(0.34, 0, 0)), Box("leg", -2.5, 9.6, -2.6, 5, 0.5, 5, k.k, grow=0.06),
    ]
    # The two blades, strapped to the thighs: gone from there once they are in his hands.
    sheath = panel(hexc("#2B2422"), sides=line(e, (0.12, 0), (0.12, 7), w=0.09) + line(e, (1.88, 0), (1.88, 7), w=0.09) + [t for y in (1.6, 4.2) for t in line(e, (0, y), (2, y), w=0.16)])
    legs += [Box("leg", -3.6, 0.9, -1.7, 0.5, 7, 2, sheath, rot=(16, 0, 2)), Box("leg", -3.7, 7.2, -0.4, 1, 1, 1.5, b(0.95), rot=(16, 0, 2)), Box("leg", -3.4, 1.4, -2.4, 1, 0.5, 4.5, k.k)]
    hilts = both("hilt", "leg", (0, 0, 0), [Box("hilt", -3.85, -2.4, -3.05, 1, 3, 1, sewn(cloth(hexc("#2A211D"), 5, 0.05), around=[t for y in (0.6, 1.2, 1.8, 2.4) for t in line(BLACK, (0, y), (1, y), w=0.1)]), rot=(16, 0, 2)),
                                            Box("hilt", -4.1, 0.4, -2.95, 1.5, 0.5, 2, b(1.05), rot=(16, 0, 2)), Box("hilt", -3.95, -2.9, -3.5, 1, 0.5, 1.5, b(1.05), rot=(16, 0, 2))])
    # The coat: only its back is left, in two panels of leather over two shorter ones.
    hide = hexc("#26201F")
    fold = lambda x: line(shade(hide, 0.5), (x, 0), (x, 11), w=0.12) + line(shade(hide, 1.8), (x + 0.3, 0), (x + 0.3, 11), w=0.07)  # noqa: E731
    trim = [*line(e, (0.14, 0), (0.14, 11), w=0.13), *line(e, (4.36, 0), (4.36, 11), w=0.13), *line(e, (0, 10.8), (4.5, 10.8), w=0.2)]
    long_ = sewn(cloth(hide, 314, 0.10), back=[*fold(1.3), *fold(3.0), *trim, *[("disc", e, 0.75, y, 0.2) for y in (3.6, 5.6, 7.6, 9.6)]], front=[rect(hexc("#4A2A20"), 0, 0, 4.5, 11), *trim], sides=line(e, (0.25, 0), (0.25, 11), w=0.3))
    coat = both("coat", "body", (-2.3, 10.2, 2.6), [Box("coat", -2.4, 0, 0, 4.5, 11, 0.5, long_, rot=(0, 0, 3)),
                                                    Box("coat", -2.3, -0.4, 0.35, 4.5, 3, 0.5, p(0.95, ((0.4, 0.5), (2.25, 1.9), (4.1, 0.5))), rot=(0, 0, 3)), Box("coat", -2.1, 2.3, 0.3, 4, 2.5, 0.5, q(0.85, ((0.4, 0.5), (2, 1.6), (3.6, 0.5))), rot=(0, 0, 3))])
    body = korath_head() + torso + arms + legs
    gun = korath_rifle()
    slung = Moving("slung", "body", SLUNG, gun)                          # the same one, when his hands are full
    return body, [slung, Moving("rifle", "root", hand((0, 0, 0), GRIP), gun), *hilts, *both("blade", "arm", GRIP, short_blade("blade")), *coat]


# ---------------------------------------------------------------------------------------------------------------- the Sakaarans
SHELL, RIM, FLESH, GLASS = hexc("#4B443C"), hexc("#83765F"), hexc("#262526"), hexc("#0D1115")
LOOKS = 3


def visor(colour, split):
    """24 x 16: dark glass in small facets, a light that slides along its upper edge. `split`: in two eyes, a bridge of shell between them."""
    @fine
    def paint(side, x, y, w, h):
        if side != "front":
            return shade(colour, 0.6)
        m = abs(x - (w - 1) / 2)
        low = h - 2 - m * (0.55 if split else 0.18)
        if m > w / 2 - 1.2 or y < 1 or y > low + 0.8 or split and m < 1.6 + max(0, y - 6) * 0.4:
            return shade(colour, 0.75 if y > 1 else 1.1)
        if y > low - 0.4:
            return shade(RIM, 0.7)
        if 1 <= y - m * 0.12 < 2.6 and 2 < m < 8:
            return hexc("#52636F")
        if abs(y - 5 + m * 0.4) < 0.7 and 4 < m < 9:
            return hexc("#2C3942")
        facet = (x + (y // 3 % 2) * 2) % 4 == 0 or y % 3 == 0
        return shade(GLASS, 1.9) if facet else GLASS
    paint.metal = True
    return paint


def sakaaran_head(look):
    """Closed and drawn out behind; what tells one from another is what stands on it."""
    coat, rim = ((SHELL, RIM), (hexc("#454A43"), hexc("#7F8A76")), (hexc("#3A3431"), hexc("#95683E")))[look]
    c = lambda seed, light=1.0, **k: chitin(coat, seed + 40 * look, rim, light=light, **k)  # noqa: E731
    d, lamp = seam(coat), COLD
    out = [
        Box("head", -3, -7.5, -3, 6, 7.5, 6, cloth(FLESH, 3, 0.05)), Box("head", -3, -6.9, -4.1, 6, 4, 1.5, visor(coat, look == 1)),
        # The skull: a dome, then two lengths that go back and down.
        Box("head", -3.5, -8.7, -3.7, 7, 2.5, 7, c(1, 1.05)), Box("head", -2.5, -9.3, -3.0, 5, 1, 7, c(2, 1.15), rot=(-5, 0, 0)),
        Box("head", -3, -8.4, 2.2, 6, 4, 3.5, c(3), rot=(-20, 0, 0)), Box("head", -2, -7.8, 4.7, 4, 3, 3, c(4, 0.92), rot=(-32, 0, 0)), Box("head", -1, -6.7, 6.8, 2, 2, 2, c(5, 0.85), rot=(-42, 0, 0)),
        Box("head", -2.5, -4.6, 2.6, 5, 4, 1, chitin(shade(coat, 0.7), 6, shade(rim, 0.8), back=[t for y in (1, 2, 3) for t in line(BLACK, (0.5, y), (4.5, y), w=0.12)])),
        # A brow that frowns, cheeks, the jaws.
        *pair("head", -3.9, -7.6, -4.8, 4, 1, 1.5, c(7, 1.1), rot=(10, -6, 13)), *pair("head", -3.95, -6.4, -4.0, 1, 4, 6.5, c(8, 0.95), rot=(0, 0, 3)), *pair("head", -3.75, -3.2, -4.4, 1.5, 2.5, 4.5, c(9, 0.88), rot=(6, 0, -6)),
        Box("head", -1.5, -3.1, -4.9, 3, 2.5, 1.5, panel(shade(FLESH, 1.5), front=[rect(BLACK, 0.4, 0.4, 2.6, 2.1), *[t for x in (0.8, 1.5, 2.2) for t in line(shade(rim, 0.8), (x, 0.4), (x, 2.1), w=0.12)]])),
        *pair("head", -2.6, -2.7, -4.95, 1, 1, 1, panel(shade(FLESH, 1.8), front=[("disc", BLACK, 0.5, 0.5, 0.4), ("disc", lamp, 0.5, 0.5, 0.24)])),
        *pair("head", -4.35, -5.2, -0.6, 0.5, 2, 2, panel(shade(FLESH, 1.7), sides=ring(rim, 1, 1, 0.75, 0.12) + [("disc", BLACK, 1, 1, 0.45)])),
    ]
    jaw = chitin(shade(rim, 0.85), 11, rim, ridge=False)
    for side in (1, -1):
        out += horn_line("head", [(-3.3, -1.9, -4.0), (-3.0, -0.8, -5.3), (-2.0, -0.1, -6.2), (-0.9, -0.5, -6.6)], (1.3, 0.45), (1.3, 0.45), jaw, side, steps=1)
    if look == 0:                                                        # a fin along the middle
        out += [Box("head", -0.5, -10.4, -3.2, 1, 1.5, 5, c(12, 1.2), rot=(-9, 0, 0)), Box("head", -0.5, -10.4, 1.4, 1, 2, 4, c(13, 1.1), rot=(-26, 0, 0)), Box("head", -0.5, -8.7, 4.9, 1, 1.5, 3.5, c(14), rot=(-38, 0, 0))]
    elif look == 1:                                                      # two feelers swept back
        feeler = panel(shade(rim, 0.8), around=[t for y in (0.5, 1.3, 2.1) for t in line(d, (0, y), (2, y), w=0.09)])
        for side in (1, -1):
            out += horn_line("head", [(-2.8, -8.4, -2.8), (-3.8, -10.4, -1.8), (-4.4, -11.8, 1.4), (-4.4, -11.4, 5.4), (-4.0, -9.8, 8.8)], (1.1, 0.3), (1.1, 0.3), feeler, side, steps=2)
    else:                                                                # a hood of shell, wide over the neck, a mark of rank painted on the brow
        mark = hexc("#B9763A")
        out += [Box("head", -2, -9.7, -3.4, 4, 0.5, 5.5, c(15, 1.1, top=[("poly", mark, [(0.4, 5.5), (1.4, 5.5), (2, 1.2), (2.6, 5.5), (3.6, 5.5), (2, 0)])])), Box("head", -4.5, -5.0, 3.0, 9, 1.5, 3.5, c(16, 1.05), rot=(-30, 0, 0)),
                *pair("head", -5.0, -6.2, 0.2, 1, 3.5, 5, c(17, 1.0), rot=(-18, 10, 10)), *pair("head", -4.4, -8.3, -2.6, 0.5, 1.5, 4.5, c(18, 1.1, sides=[rect(mark, 0.5, 0.4, 4, 0.9)]), rot=(0, 0, 8))]
    return out


def light_rifle():
    dark, shell = hexc("#34332F"), hexc("#6A5C4A")
    k, d = lambda light=1.0, **f: panel(shade(dark, light), **f), seam(dark)  # noqa: E731
    c = lambda seed, light=1.0, **f: chitin(shell, seed, RIM, light=light, **f)  # noqa: E731
    r = "rifle"
    return [
        Box(r, -0.5, -1.7, -0.7, 1, 3, 1.5, k(0.8, around=[t for y in (0.8, 1.5, 2.2) for t in line(BLACK, (0, y), (1.5, y), w=0.09)]), rot=(14, 0, 0)),
        Box(r, -1, -4.1, -4, 2, 2.5, 6, k(1.15, sides=line(d, (0, 1.6), (2.4, 1.6), (3.2, 0.8), (6, 0.8)) + [rect(BLACK, 0.6, 0.5, 2.6, 1.3), rect(COLD, 0.8, 0.7, 1.3, 1.1), rect(COLD, 1.7, 0.7, 2.2, 1.1)])),
        Box(r, -1, -4.9, -5.5, 2, 1, 6.5, c(1, 1.1), rot=(4, 0, 0)), Box(r, -0.5, -5.4, -1.6, 1, 1, 2, k(1.2, back=[("disc", COLD, 0.5, 0.5, 0.22)])),
        Box(r, -0.5, -3.6, -12, 1, 1, 8, k(1.3, sides=[rect(BLACK, z, 0.3, z + 0.8, 0.7) for z in (1.4, 2.8, 4.2)])), Box(r, -1, -4.4, -8.6, 2, 2, 3.5, c(2, 1.0, sides=line(d, (0, 1), (3.5, 1)))),
        Box(r, -1, -4.1, -13.2, 2, 2, 1.5, k(1.0, front=[("disc", BLACK, 1, 1, 0.75), ("disc", COLD, 1, 1, 0.4)])), *horn_line(r, [(0, -2.4, -9), (0, -1.4, -11), (0, -1.5, -13.4)], (0.8, 0.3), (0.8, 0.3), c(3), steps=1),
        Box(r, -0.5, -2.6, -8.2, 1, 1.5, 2.5, k(0.9)), Box(r, -0.5, -1.9, -4.2, 1, 2.5, 1.5, k(1.0, around=[rect(COLD, 0.35, 0.6, 0.65, 1.9)]), rot=(-14, 0, 0)),
        Box(r, -0.5, -3.7, 1.7, 1, 1.5, 3.5, c(4, 0.95), rot=(-10, 0, 0)), Box(r, -0.5, -3.4, 4.8, 1, 3, 1.5, c(5, 1.05), rot=(-10, 0, 0)),
    ]


def sakaaran():
    k = Kit("#2F2E30", "#352D27", "#3A3128", "#8F826C", 341)
    c = lambda seed, light=1.0, **f: chitin(SHELL, seed, RIM, light=light, **f)  # noqa: E731
    d, hollow, sinew = seam(SHELL), shade(FLESH, 0.42), shade(FLESH, 1.65)
    # Under the shell, rings: each sags in the middle, and catches the light.
    bands = [t for y in range(-1, 12) for t in [*line(hollow, (0, y + 0.3), (2, y + 0.7), (4, y + 0.3), w=0.2), *line(sinew, (0, y + 0.75), (2, y + 1.1), (4, y + 0.75), w=0.09)]]
    under = sewn(cloth(FLESH, 342, 0.06), around=bands)
    torso = [
        # Deep at the breast, thin at the waist.
        Box("body", -3.5, 0, -2, 7, 6, 4, under, grow=0.2), Box("body", -3, 5.5, -1.75, 6, 6.5, 3.5, under, grow=0.1),
        Box("body", -2.5, -1.2, -2.6, 5, 1.5, 5, sewn(cloth(FLESH, 343, 0.05), around=[t for y in (0.4, 0.9) for t in line(shade(FLESH, 1.9), (0, y), (5, y), w=0.09)])),
        *pair("body", -4.1, 0.2, -3.5, 4, 4, 1.5, c(1, 1.05, front=line(d, (0.4, 2.8), (2.4, 2.2), (3.6, 0.6))), rot=(8, 12, 5)), *pair("body", -3.8, 3.4, -3.0, 3.5, 2, 1, c(2, 0.92), rot=(-6, 10, 8)),
        Box("body", -0.75, 0.3, -4.1, 1.5, 5, 1, chitin(shade(RIM, 0.75), 3, RIM, front=[t for y in (1.2, 2.4, 3.6) for t in line(d, (0, y), (1.5, y), w=0.11)]), rot=(-3, 0, 0)),
        *[Box("body", -2.75 + n * 0.25, 5.2 + n * 1.25, -2.75 + n * 0.1, 5.5 - n * 0.5, 1.5, 1, c(4 + n, 1.0 - 0.06 * n), rot=(-8, 0, 0)) for n in range(4)],
        *[x for n in range(3) for x in pair("body", -4.0 + n * 0.25, 1.6 + n * 1.6, -1.8, 0.5, 2, 3.5, c(9 + n, 0.95 - 0.05 * n), rot=(0, 0, 8))], *[x for n in range(2) for x in pair("body", -3.35, 6.6 + n * 1.5, -1.5, 0.5, 1.5, 3, c(12 + n, 0.82), rot=(0, 0, 6))],
        Box("body", -3.5, 10, -2.2, 7, 1.5, 4.5, sewn(k.k, around=line(shade(k.strap, 1.8), (0, 0.15), (7, 0.15), w=0.08) + line(shade(k.strap, 1.8), (0, 1.35), (7, 1.35), w=0.08))), Box("body", -1, 9.8, -2.7, 2, 2, 0.5, chitin(shade(RIM, 0.8), 14, RIM)),
        *pair("body", -3.3, 9.9, -2.8, 1.5, 2, 0.5, k.pouch(1.5, 2)), Box("body", -1, 11.4, -2.3, 2, 4, 0.5, c(15, 0.85, front=line(d, (1, 0.4), (1, 3.4))), rot=(-4, 0, 0)),
        # The back of a beetle: plates over plates, a hook at the end of each.
        *[Box("body", -3 + n * 0.25, -0.2 + n * 1.9, 2.1 - n * 0.12, 6 - n * 0.5, 2.5, 1, c(16 + n, 1.05 - 0.05 * n), rot=(-13, 0, 0)) for n in range(5)], *[Box("body", -0.5, 1.3 + n * 1.9, 3.1 - n * 0.1, 1, 1, 1, chitin(shade(RIM, 0.8), 21 + n, RIM), rot=(-40, 0, 0)) for n in range(5)],
    ]
    shoulder = shade(RIM, 0.85)
    arms = [
        Box("arm", -2, -2, -1.75, 3, 12, 3.5, sewn(cloth(FLESH, 344, 0.06), **fist(k.hide, bands)), grow=0.22),
        Box("arm", -3.6, -3.3, -2.5, 4.5, 1.5, 5, c(31, 1.12), rot=(0, 0, -20)), Box("arm", -3.7, -2.2, -2.25, 2.5, 1.5, 4.5, c(32, 1.0), rot=(0, 0, -15)), Box("arm", -3.2, -0.9, -2.0, 1.5, 1.5, 4, c(33, 0.9), rot=(0, 0, -9)),
        *horn_line("arm", [(-2.4, -3.2, 0.2), (-3.8, -4.3, 0.8), (-4.6, -5.8, 1.8)], (1.2, 0.4), (1.2, 0.4), chitin(shoulder, 34, RIM), steps=1),
        # Forearms thicker than the arms, and a spur at the elbow.
        *[Box("arm", -2.5 - 0.12 * n, 3.6 + n * 1.5, -2.25 - 0.1 * n, 4, 1.5, 4.5, c(35 + n, 1.05 - 0.07 * n), grow=(0.12 * n, 0.05, 0.1 * n)) for n in range(3)],
        *horn_line("arm", [(-0.6, 3.6, 1.8), (-0.8, 3.2, 3.4), (-0.9, 2.0, 4.8)], (1.3, 0.4), (1.3, 0.4), chitin(shoulder, 38, RIM), steps=1), Box("arm", -2.95, 4.4, -1, 0.5, 3.5, 2, chitin(shoulder, 39, RIM)), Box("arm", -2.0, 8.3, -2.4, 3, 1.5, 0.5, c(40, 0.9)), Box("arm", -2.6, 8.3, -1.25, 0.5, 1.5, 2.5, c(54, 0.9)),
    ]
    legs = [
        Box("leg", -1.5, 0, -1.5, 3, 12, 3, under, grow=0.2),
        Box("leg", -2.1, -0.6, -2.5, 3, 4.5, 1, c(41, 1.02, front=line(d, (0.5, 1), (1.5, 3.2), (2.5, 1))), rot=(-5, 6, 2)), Box("leg", -2.6, -0.8, -1.9, 0.5, 5, 4, c(42, 0.95), rot=(0, 0, 4)), Box("leg", -1.75, 0.2, 1.7, 3, 4, 0.5, c(43, 0.8), rot=(4, 0, 0)),
        # A knee that ends in a point, a shin like a blade, a calf with a spur.
        Box("leg", -1.25, 4.2, -2.7, 2.5, 2.5, 1.5, chitin(shoulder, 44, RIM)), *horn_line("leg", [(0, 5.0, -2.6), (0, 3.8, -3.6), (0, 2.6, -3.8)], (1.2, 0.4), (1.0, 0.4), chitin(shoulder, 45, RIM), steps=1),
        Box("leg", -1.25, 6.4, -2.6, 2.5, 4, 1, c(46, 1.0, front=line(shade(RIM, 0.8), (1.25, 0.2), (1.25, 3.6)))), *pair("leg", -1.95, 6.6, -1.8, 0.5, 3.5, 3.5, c(47, 0.88), rot=(0, -8, 0)), Box("leg", -1.25, 5.8, 1.3, 2.5, 3.5, 1, c(48, 0.85), rot=(8, 0, 0)),
        *horn_line("leg", [(0, 8.8, 1.8), (0, 8.8, 3.2), (0, 7.8, 4.2)], (1.1, 0.4), (1.1, 0.4), chitin(shoulder, 49, RIM), steps=1), Box("leg", -1.75, 9.9, -2.0, 3.5, 1, 4, k.k),
        Box("leg", -1.5, 10.5, -2.2, 3, 1.5, 4, c(50, 0.8)), *pair("leg", -1.8, 10.9, -4.3, 1.5, 1, 3, c(51, 0.95), rot=(5, 11, 0)),
    ]
    strap = sewn(k.k, front=line(shade(k.strap, 1.8), (0, 0.12), (9, 0.12), w=0.08) + line(shade(k.strap, 1.8), (0, 0.88), (9, 0.88), w=0.08))
    cell = panel(hexc("#45423C"), back=[rect(BLACK, 0.5, 0.5, 2.5, 3), *[rect(COLD, x, 0.8, x + 0.4, 2.7) for x in (0.8, 1.8)]], sides=line(BLACK, (0, 1.7), (1.5, 1.7)))
    gear = [
        [Box("gear", -4.2, 3.6, -4.0, 8.5, 1, 0.5, strap, rot=(0, 0, -40)), *[Box("gear", x, y, -4.5, 1, 1.5, 1, chitin(shoulder, 52, RIM), rot=(0, 0, -40)) for x, y in ((-2.7, 4.6), (-1.5, 3.6))]],
        [Box("gear", -1.5, 1.6, 3.4, 3, 3.5, 1.5, cell), *horn_line("gear", [(1.2, 2.0, 4.4), (1.6, -2.0, 4.8), (2.0, -6.6, 5.6)], (0.5, 0.25), (0.5, 0.25), panel(shade(BLACK, 2.4)), steps=2), Box("gear", 1.7, -7.4, 5.4, 0.5, 1, 0.5, panel(BLACK, around=[("disc", COLD, 0.25, 0.4, 0.25)]))],
        [Box("gear", -8.75, -1.5, -2.8, 1.5, 5.5, 5.5, c(53, 1.1, right=line(hexc("#B9763A"), (0.8, 4.4), (2.75, 1.2), (4.7, 4.4), w=0.35)), rot=(0, 0, 9))],
    ]
    moving = [Moving("rifle", "root", hand((0, 0, 0), GRIP), light_rifle())]
    for i in range(LOOKS):
        moving += [Moving(f"face_{i}", "head", (0, 0, 0), sakaaran_head(i)), Moving(f"gear_{i}", "right_arm" if i == 2 else "body", (5, -2, 0) if i == 2 else (0, 0, 0), gear[i])]
    return torso + arms + legs, moving


# ---------------------------------------------------------------------------------------------------------------- how they stand, for the pictures of this tool
def armed(gun, right, left=None, fore=FORE, blades=True):
    """The rifle turned that way in the right hand, and the other under it."""
    at = hand(right, GRIP)
    other = reach(np.array(at) + matrix(*gun) @ np.array(fore)) if left is None else left
    return {"rifle": (gun, at), "right_arm": right, "left_arm": other}


READY = armed((0.72, -0.75, 0.10), (-0.52, -0.30, 0.10))
AIMS = armed((0, 0, 0), (-math.pi / 2, -0.42, 0))
RESTS = {"right_coat": (0.10, 0, 0), "left_coat": (0.10, 0, 0)}


def main():
    g.GLOWING.update(GLOWS)
    publish(FOLDER, "korath", {"": korath()}, GLOWS)
    publish(FOLDER, "sakaaran", {"": sakaaran()}, GLOWS)
    turns, rows = (0, 40, -40, 90, 180), []
    hunter_, soldier, (other, head) = korath(), sakaaran(), fury()
    for name, boxes in (("korath", hunter_[0] + flatten(hunter_[1])), ("sakaaran", soldier[0] + flatten(soldier[1])), ("fury", other + head)):
        g.paint_boxes(name, boxes)
    strikes = {"right_arm": (-2.5, 0.2, 0.5), "left_arm": (-0.8, 0.7, 0), "slung": ACROSS}
    only = lambda i, *more: [f"{part}_{j}" for j in range(LOOKS) for part in ("face", "gear") if j != i] + list(more)  # noqa: E731
    if "sakaaran" not in sys.argv:
        for pose, gone in ((READY, ("right_blade", "left_blade", "slung")), (AIMS, ("right_blade", "left_blade", "slung")), (strikes, ("right_hilt", "left_hilt", "rifle"))):
            rows.append(shown(stood(*hunter_, {**pose, **RESTS}, gone), turns))
    if "korath" not in sys.argv:
        rows += [shown(stood(*soldier, pose, only(i)), turns) for i, pose in enumerate((READY, AIMS, READY))]
    sheet(g.ROOT / "build" / "morag.png", *rows, shown(stood(other + head, []), turns))


if __name__ == "__main__":
    main()
