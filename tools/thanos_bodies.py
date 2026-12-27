"""The body of Thanos, his gauntlet, his double blade and the pieces of moon he calls down, with the painters of the suits, of Hela's
army and of the Outriders.

Outputs: mob_models/<body>.json (joints, read by client JointedModel) and textures/entity/thanos/<body>.png with <body>_glow.png.
Usage: python tools/thanos_bodies.py [body...]     -> build/thanos.png, each of them from four sides
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import hela_bodies as h  # noqa: E402
import outrider_bodies as o  # noqa: E402
from gen_suit_models import Box, hexc, noise, pair, seam, shade  # noqa: E402
from hela_bodies import Joint, both, hide  # noqa: E402
from outrider_bodies import blend, curve, forged, rivets  # noqa: E402
from suit_finish import fine, near  # noqa: E402
from ultron_bodies import lines  # noqa: E402

UNIT = h.UNIT
SKIN, GOLD, PALE, NAVY, WEAVE, IRON = hexc("#85699A"), hexc("#B4893A"), hexc("#F0CE7C"), hexc("#2C416B"), hexc("#23252F"), hexc("#4B505C")
STEEL, EDGE = hexc("#8D949E"), hexc("#DCE3E8")
# The stones of his gauntlet are only reflections: power, space, reality, soul, time, mind. The same order as in ThanosModel.
GEMS = {"power": hexc("#B65CFF"), "space": hexc("#3FA4FF"), "reality": hexc("#FF3B36"), "soul": hexc("#FF9A2E"), "time": hexc("#4CFF7A"), "mind": hexc("#FFE45C")}


def skin(seed=0, light=1.0, **faces):
    """Thick skin over a great deal of muscle: smooth, lit in the middle, a few folds, no grain."""
    drawn = g.drawings(faces)

    @fine
    def paint(face, x, y, w, hh):
        c = drawn(face, x, y, w, hh)
        if c is not g.BARE:
            return c
        if face == "bottom":
            return shade(SKIN, 0.6 * light)
        u, v = (x + 0.5) / w, (y + 0.5) / hh
        tone = light * (0.84 + 0.26 * math.sin(u * math.pi) - 0.10 * v + 0.05 * noise(x // 4, y // 4, seed) + 0.025 * noise(x, y, seed + 1))
        c = shade(SKIN, tone)
        # The blood under it: bluer at the edges, warmer where it is stretched.
        return blend(c, hexc("#4C4A7C"), 0.16 * abs(u - 0.5) * 2) if noise(x // 5, y // 5, seed + 2) < 0.4 else blend(c, hexc("#A8748F"), 0.12)
    return paint


def gold(seed=0, **faces):
    return forged(GOLD, seed, PALE, **faces)


def navy(seed=0, **faces):
    return forged(NAVY, seed, hexc("#7189BE"), **faces)


def mail(seed=0, colour=WEAVE, **faces):
    """Small overlapping plates between the great ones."""
    drawn = g.drawings(faces)

    @fine
    def paint(face, x, y, w, hh):
        c = drawn(face, x, y, w, hh)
        if c is not g.BARE:
            return c
        if face == "bottom":
            return shade(colour, 0.6)
        row = y // 3
        a, b = (x + (row % 2) * 2) % 4, y % 3
        c = shade(colour, 1.0 + 0.10 * noise((x + (row % 2) * 2) // 4, row, seed))
        return shade(c, 1.45) if b == 0 and a in (1, 2) else shade(c, 0.66) if a == 3 or b == 2 and a in (0,) else c
    return paint


@fine
def titan(face, x, y, w, hh):
    """24 x 28: a heavy brow, small eyes far back, a jaw furrowed from the lips down."""
    base = skin(11, 1.06)
    m, dy = abs(x - (w - 1) / 2), y
    if face == "front":
        eye = 11.6 - 0.10 * (m - 5)
        if 2.8 < m < 7.2 and abs(dy - eye) < 1.25:
            if 4.0 < m < 5.7:
                return hexc("#15131C") if 4.4 < m < 5.3 else hexc("#4E86B8")
            return hexc("#C9C3CF") if m < 6.6 else shade(SKIN, 0.42)
        if 2.2 < m < 8.2 and -3.0 < dy - eye < 0 or 2.6 < m < 7.6 and 1.2 <= dy - eye < 2.2:
            return shade(SKIN, 0.44 if dy < eye else 0.62)                    # under the brow, and the bags below
        if m < 1.4 and 6.5 < dy < 9.5:
            return shade(SKIN, 0.68)                                          # the frown
        if m < 0.9 and 9.5 < dy < 16:
            return shade(SKIN, 1.22)
        if 1.2 < m < 2.9 and 15.5 < dy < 17.5:
            return shade(SKIN, 0.52)
        if near(m, dy, 3.4, 15.5, 5.6, 20.5) < 0.75:
            return shade(SKIN, 0.66)
        if abs(dy - 19.4 - 0.05 * m) < 0.65 and m < 4.9:
            return hexc("#2B1D33")
        if abs(dy - 20.6) < 0.7 and m < 3.8:
            return shade(SKIN, 1.2)
        if dy > 21.4 - 0.12 * m and m < 9.5:                                  # the furrows of the chin
            groove = min(abs(m - k - 0.06 * k * (dy - 21)) for k in (0.0, 2.1, 4.2, 6.4, 8.6))
            return shade(SKIN, 0.58 if groove < 0.55 else 1.16 if groove < 1.35 else 0.98)
        if dy < 5 and abs((dy - 1.8) % 2.6 - 1.3) < 0.35 and m < 6:
            return shade(SKIN, 0.86)
        if m > 10.4 - max(0, dy - 20) * 0.25:
            return shade(SKIN, 0.74)
    if face in ("right", "left"):
        back = x if face == "right" else w - 1 - x                           # 0 behind
        front = w - 1 - back
        if front < 7 and dy > 20.5 + 0.25 * front:
            groove = min(abs(front - k) for k in (1.4, 3.6, 5.8))
            return shade(SKIN, 0.62 if groove < 0.55 else 1.10)
        if ((front - 13.5) / 2.0) ** 2 + ((dy - 13.5) / 3.0) ** 2 < 1:        # the ear
            return shade(SKIN, 0.62 if ((front - 13.2) / 1.0) ** 2 + ((dy - 13.5) / 1.8) ** 2 < 1 else 1.20)
    return base(face, x, y, w, hh)


def blade(part="blade"):
    """A long grip bound in leather, and at each end a broad blade that leans forward: two swords grown out of one another. Along z, the hand at the origin."""
    grip = hide(hexc("#2A2430"), 60, around=[c for k in range(5) for c in lines(GOLD, (0, 0.8 + 1.5 * k), (1.5, 0.4 + 1.5 * k), width=0.12)])

    def steel(edge_down, seed):
        """Bright along the cutting edge, a groove, runs of hammered steel towards the back."""
        @fine
        def paint(face, x, y, w, hh):
            if face not in ("right", "left"):
                return EDGE if face == ("bottom" if edge_down else "top") else shade(STEEL, 0.72)
            at = (hh - 1 - y if edge_down else y) / UNIT
            if at < 0.55:
                return EDGE if at < 0.3 else blend(EDGE, STEEL, 0.4)
            if abs(at - 1.5) < 0.14:
                return shade(STEEL, 0.55)
            return shade(STEEL, 0.94 + (0.12 if (x + 2 * y + seed) % 11 < 2 else 0) + 0.05 * noise(x // 4, y // 2, seed) - 0.12 * (at > 2.4))
        paint.metal = True
        return paint
    out = [Box(part, -0.75, -0.75, -4, 1.5, 1.5, 8, grip), *[Box(part, -1, -1, z, 2, 2, 1, gold(61 + k)) for k, z in enumerate((-4.6, 3.6))], Box(part, -1, -1, -0.4, 2, 2, 0.5, gold(63))]
    for end in (-1, 1):                                                       # ahead the edge is below, behind it is above: it cuts whichever way it turns
        down = end < 0
        z = lambda near_, long: end * near_ - (long if end < 0 else 0)
        y = lambda low, tall: low if down else -low - tall
        out.append(Box(part, -1.25, y(-1.75, 3.5), z(4.6, 1.5), 2.5, 3.5, 1.5, gold(64, sides=[("disc", seam(GOLD), 0.75, 1.75, 0.55), ("disc", hexc("#6E4FA0"), 0.75, 1.75, 0.36)])))
        # The blade follows a bow: broad in the middle, drawn out to a point that leans ahead.
        for k, tall in enumerate((3, 3.5, 4, 4, 4, 3.5, 3, 2, 1)):
            far = 6.0 + 2.0 * k
            low, lean = 0.016 * (far - 4) ** 2, math.degrees(math.atan(0.032 * (far - 4)))
            out.append(Box(part, -0.5 if k < 5 else -0.25, y(low - tall * 0.45, tall), z(far, 2.5), 1 if k < 5 else 0.5, tall, 2.5, steel(down, 65 + k), rot=(lean, 0, 0)))
        # The back of it: a spine of gold and two teeth.
        out += [Box(part, -0.75, y(-1.9, 1), z(6.0, 5), 1.5, 1, 5, gold(75), rot=(6, 0, 0)), *[Box(part, -0.25, y(-2.9 + 0.5 * k, 2), z(8.5 + 3.6 * k, 1), 0.5, 2, 1, steel(not down, 76 + k), rot=(-38, 0, 0)) for k in range(2)]]
    return out


def gem(part, x, y, z, w, hh, d, colour, rot=(0, 0, 0)):
    return Box(part, x, y, z, w, hh, d, lambda *a: colour, rot=rot)


def thanos():
    ln = lambda *p, w=0.14: lines(PALE, *p, width=w)
    dark, dn = shade(GOLD, 0.48), shade(NAVY, 0.5)
    # ---- hips: a belt, and plates that hang
    hips = [
        Box("hips", -4, -2.5, -2.5, 8, 4.5, 5, mail(1)), Box("hips", -4.5, -3.0, -3, 9, 1.5, 6, gold(2, around=lines(dark, (0, 0.75), (9, 0.75), width=0.18))),
        Box("hips", -1.75, -3.5, -3.7, 3.5, 2.5, 1, gold(3, front=[("poly", dark, [(0.5, 0.5), (3.0, 0.5), (1.75, 2.2)]), ("poly", NAVY, [(0.9, 0.7), (2.6, 0.7), (1.75, 1.8)])])),
    ]
    apron = [Box("apron", -1.75, 0, -0.5, 3.5, 3, 1, navy(4, front=ln((0.4, 0), (0.4, 3)) + ln((3.1, 0), (3.1, 3)) + [("poly", GOLD, [(1.75, 0.5), (2.5, 1.5), (1.75, 2.5), (1.0, 1.5)])])),
             Box("apron", -1.5, 2.8, -0.35, 3, 3, 0.5, navy(5, front=ln((0.35, 0), (0.35, 3)) + ln((2.65, 0), (2.65, 3)))), Box("apron", -1, 5.4, -0.25, 2, 2, 0.5, gold(6, front=[("poly", dark, [(0.4, 0), (1.6, 0), (1.0, 1.5)])]))]
    skirt = [Box("skirt", -2.5, -1.2, 2.3, 5, 4.5, 1, navy(7, back=ln((0.4, 0), (0.4, 4.5)) + ln((4.6, 0), (4.6, 4.5)) + ln((0.4, 3.9), (4.6, 3.9)))), Box("skirt", -2, 3.0, 2.5, 4, 3.5, 0.5, navy(8, back=ln((0.4, 0), (1.2, 3.3), (2.8, 3.3), (3.6, 0))))]
    for k in range(3):
        skirt += pair("skirt", -4.9 - 0.2 * k, -1.6 + 1.9 * k, -2.75, 1, 2.5, 5.5, (navy if k % 2 else gold)(10 + k, right=lines(dark if k % 2 == 0 else GOLD, (0.2, 2.0), (5.3, 2.0), width=0.16) + rivets(GOLD, (0.8, 1.0), (4.7, 1.0), r=0.22)), rot=(0, 0, 9 + 3 * k))
        skirt += pair("skirt", -4.4, -1.4 + 1.9 * k, -3.2 - 0.15 * k, 2.5, 2.5, 1, (navy if k % 2 == 0 else gold)(14 + k, front=lines(dark if k % 2 else GOLD, (0.2, 2.0), (2.3, 2.0), width=0.16)), rot=(-8 - 2 * k, 14, 7))
    # ---- torso, from the neck down
    chest = [
        Box("chest", -5, 0.4, -2.75, 10, 7.5, 5.5, mail(20)), Box("chest", -3.75, 7, -2.5, 7.5, 4, 5, mail(21)),
        *pair("chest", -4.9, 1.0, -4.0, 5, 4.5, 2, gold(22, front=lines(dark, (0.6, 0.9), (4.2, 0.6), (4.6, 2.9), (2.6, 3.9), (0.8, 3.2), (0.6, 0.9), width=0.16) + [("poly", NAVY, [(1.1, 1.3), (3.8, 1.1), (4.1, 2.7), (2.6, 3.4), (1.2, 2.9)])] + lines(shade(NAVY, 1.7), (1.4, 1.6), (3.6, 1.4), width=0.12)), rot=(5, 10, -4)),
        Box("chest", -1, 1.2, -4.5, 2, 4.5, 1, gold(24, front=[("poly", dark, [(0.4, 0.3), (1.6, 0.3), (1.0, 4.0)])] + lines(PALE, (1, 0.6), (1, 3.2), width=0.1))),
        Box("chest", -3, -0.9, -2.2, 6, 2.5, 4.5, skin(25, 0.98)),                                # neck, as wide as the head
        # A collar of gold that stands around the neck.
        *pair("chest", -4.0, -1.3, -2.7, 1, 2, 5, gold(26, sides=lines(dark, (0.3, 1.4), (4.7, 1.4), width=0.16)), rot=(0, 0, -22)), Box("chest", -3, -1.2, 2.0, 6, 2.5, 1, gold(27, back=lines(dark, (0.4, 1.6), (5.6, 1.6), width=0.16)), rot=(-14, 0, 0)),
        *pair("chest", -3.6, 0.0, -3.4, 3.5, 1.5, 1, gold(28, front=lines(dark, (0.2, 1.0), (3.4, 1.0), width=0.14)), rot=(-10, 6, 16)),
        # Back: two slabs and a spine.
        *pair("chest", -4.6, 0.8, 1.9, 4.5, 5.5, 1.5, navy(30, back=ln((0.5, 0.6), (4.0, 1.0), (3.6, 4.6), (1.4, 5.0), (0.5, 0.6)) + lines(dn, (1.0, 2.6), (3.6, 2.8), width=0.2)), rot=(4, -6, 3)),
        *[Box("chest", -1, 0.8 + 2.4 * k, 2.8 - 0.25 * k, 2, 2, 1.5, gold(32 + k, back=[("poly", dark, [(0.4, 0.4), (1.6, 0.4), (1.0, 1.6)])]), rot=(8, 0, 0)) for k in range(4)],
    ]
    for k, (y, wide) in enumerate(((5.6, 3.5), (7.2, 3.5), (8.7, 3.0))):                          # three rows close on the waist
        chest += pair("chest", -wide - 0.35, y, -3.2 + 0.12 * k, 3.5 if k < 2 else 3, 1.5, 1.5, (navy if k % 2 == 0 else gold)(36 + k, front=lines(GOLD if k % 2 == 0 else dark, (0.1, 1.15), (3.4, 1.15), width=0.16)), rot=(0, 8, 9 - 2 * k))
        chest += pair("chest", -4.9 + 0.35 * k, y - 0.4, -2.2, 1, 2, 4.5, (gold if k % 2 == 0 else navy)(40 + k, right=lines(dark if k % 2 == 0 else GOLD, (0.2, 1.5), (4.3, 1.5), width=0.16)), rot=(0, 0, -6))
    # ---- head
    head = [
        Box("head", -3, -7, -3, 6, 7, 6, titan), Box("head", -2.5, -7.5, -2.4, 5, 1, 5, skin(50, 1.12)),
        *pair("head", -2.85, -5.1, -3.5, 2.5, 1, 1, skin(51, 1.16), rot=(10, 8, 12)), Box("head", -0.5, -4.5, -3.55, 1, 1.5, 1, skin(52, 1.16), rot=(-10, 0, 0)),
        Box("head", -2.75, -1.6, -3.4, 5.5, 2, 1.5, lambda face, x, y, w, hh: titan(face, x + 1, y + 21, 24, 28) if face == "front" else skin(53, 0.95)(face, x, y, w, hh)), Box("head", -2.75, -3.4, 1.9, 5.5, 4, 1.5, skin(54, 0.95, back=lines(shade(SKIN, 0.6), (0.4, 1.8), (5.1, 1.8), width=0.16) + lines(shade(SKIN, 0.6), (0.6, 3.0), (4.9, 3.0), width=0.16))),
    ]
    head[-2].paint.fine = True
    # The helmet: navy, a brow of gold with a tall middle, guards down the cheeks. He takes it off when he has had enough.
    helmet = [
        Box("helmet", -3.5, -8, -3, 7, 3.5, 7, navy(80, sides=ln((0.4, 2.6), (6.6, 1.6)), back=ln((0.4, 2.6), (6.6, 2.6)))), Box("helmet", -2.75, -8.75, -2.4, 5.5, 1, 5.5, navy(81)),
        Box("helmet", -3.5, -4.6, 1.0, 7, 4, 3, navy(82, back=ln((0.6, 0.4), (3.5, 3.0), (6.4, 0.4)), sides=ln((0.4, 0.2), (0.4, 3.8)))),
        *pair("helmet", -3.75, -7.1, -3.9, 4, 1.5, 1, gold(83, front=lines(dark, (0.2, 1.0), (3.9, 1.0), width=0.16)), rot=(0, 8, 14)),
        Box("helmet", -0.75, -9.6, -4.0, 1.5, 4, 1, gold(85, front=[("poly", dark, [(0.75, 0.4), (1.1, 2.0), (0.75, 3.4), (0.4, 2.0)])])), Box("helmet", -0.5, -9.8, -3.2, 1, 1.5, 7, gold(86), rot=(5, 0, 0)),
        *pair("helmet", -4.0, -6.2, -3.4, 1, 4.5, 2.5, gold(87, right=[("poly", NAVY, [(0.4, 0.5), (2.0, 0.5), (1.6, 3.4), (0.8, 3.4)])]), rot=(0, 0, 0)), *pair("helmet", -3.9, -2.6, -3.6, 1, 2.5, 1.5, gold(89, right=lines(dark, (0.75, 0.2), (0.75, 1.8), width=0.16)), rot=(-14, 0, -8)),
        *pair("helmet", -3.95, -4.0, -0.9, 1, 3.5, 2.5, navy(91, right=ln((0.4, 0.4), (1.25, 2.8), (2.1, 0.4)))),
    ]
    for side in (1, -1):
        helmet += curve("helmet", [(-3.6, -7.0, -2.2), (-4.4, -8.2, -1.0), (-4.5, -9.6, 0.8)], (1.3, 0.4), gold(93), steps=2, side=side)
    # ---- arms
    upper = [
        Box("arm", -2.25, -1.8, -2.25, 4.5, 4, 4.5, mail(100)), Box("arm", -2, 1.6, -2, 4, 4.5, 4, skin(101)), Box("arm", -1.75, 1.8, -2.7, 3.5, 3.5, 1.5, skin(102, 1.14), rot=(5, 0, 0)), Box("arm", -1.5, 1.6, 1.2, 3, 3.5, 1.5, skin(103, 1.05), rot=(-4, 0, 0)),
        Box("arm", -2.25, 4.8, -2.25, 4.5, 1, 4.5, gold(104, around=lines(dark, (0, 0.5), (4.5, 0.5), width=0.16)), grow=0.05),
        # The shoulder: three plates that ride over one another, the last one drawn up to a ridge.
        Box("arm", -3.0, -2.9, -3, 5.5, 3, 6, gold(105, right=lines(dark, (0.4, 2.3), (5.6, 2.3), width=0.18) + [("poly", NAVY, [(1.4, 0.4), (4.6, 0.4), (3.9, 1.8), (2.1, 1.8)])], front=lines(dark, (0, 2.3), (5.5, 2.3), width=0.18), back=lines(dark, (0, 2.3), (5.5, 2.3), width=0.18)), rot=(0, 0, -10)),
        Box("arm", -3.1, -0.6, -2.75, 2.5, 2.5, 5.5, navy(106, right=ln((0.3, 1.9), (5.2, 1.9)), front=ln((0, 1.9), (2.5, 1.9)), back=ln((0, 1.9), (2.5, 1.9))), rot=(0, 0, -4)), Box("arm", -3.0, 1.3, -2.25, 1.5, 2, 4.5, gold(107, right=lines(dark, (0.3, 1.4), (4.2, 1.4), width=0.16)), rot=(0, 0, 3)),
        Box("arm", -3.6, -3.7, -2, 1.5, 1.5, 4, gold(108), rot=(0, 0, -24)),
    ]
    hand = lambda s: [Box("fore", -1.75, 5.2, -1.75, 3.5, 2.5, 3.5, skin(s, 1.0))] + [Box("fore", -1.8, 6.6, -1.75 + 0.9 * k, 1.5, 2, 1, skin(s + 1 + k, 1.12), rot=(0, 0, -10)) for k in range(4)] + [Box("fore", 0.8, 5.5, -2.3, 1.5, 2.5, 1.5, skin(s + 6, 1.1), rot=(-18, 0, 14))]
    lower = [Box("fore", -1.75, -0.6, -1.75, 3.5, 6, 3.5, skin(110)), Box("fore", -2, -0.2, -2.3, 4, 3, 1.5, skin(111, 1.1))]
    bracer = [
        Box("fore", -2.25, 1.0, -2.25, 4.5, 4.5, 4.5, navy(120, around=ln((0, 0.5), (4.5, 0.5)) + ln((0, 4.0), (4.5, 4.0)))), Box("fore", -2.75, 0.6, -1.75, 1, 5, 3.5, gold(121, right=[("poly", dark, [(0.6, 0.6), (2.9, 0.6), (2.2, 4.2), (1.3, 4.2)]), ("poly", NAVY, [(1.0, 0.9), (2.5, 0.9), (2.0, 3.4), (1.5, 3.4)])])),
        Box("fore", -1.5, 1.6, -2.75, 3, 3, 1, gold(122, front=lines(dark, (0.4, 0.4), (1.5, 2.4), (2.6, 0.4), width=0.16))), Box("fore", -1, -0.9, 1.4, 2, 3, 1.5, gold(123), rot=(-12, 0, 0)),
    ]
    # The gauntlet covers bracer and hand: rings on the forearm, six stones, plates over each finger.
    glove = [
        Box("glove", -2.5, -0.2, -2.5, 5, 2, 5, gold(130, around=lines(dark, (0, 1.4), (5, 1.4), width=0.18) + lines(dark, (0, 0.5), (5, 0.5), width=0.12))), Box("glove", -2.75, -0.7, -2.75, 5.5, 1, 5.5, gold(131, around=[("line", dark, 0.7 + 1.0 * k, 0.1, 0.7 + 1.0 * k, 0.9, 0.16) for k in range(5)])),
        Box("glove", -2.25, 1.6, -2.25, 4.5, 3.5, 4.5, gold(132, around=lines(dark, (0.5, 0.2), (1.2, 3.3), width=0.14) + lines(dark, (4.0, 0.2), (3.3, 3.3), width=0.14) + lines(dark, (2.25, 0.2), (2.25, 3.3), width=0.14))),
        Box("glove", -2.5, 4.6, -2.5, 5, 1, 5, gold(133, around=lines(dark, (0, 0.5), (5, 0.5), width=0.2))), Box("glove", -2.25, 5.4, -2.25, 4, 2.5, 4.5, gold(134, right=[("disc", dark, 2.25, 1.25, 1.1)])),
    ]
    for k in range(4):
        z = -2.2 + 1.1 * k
        glove += [Box("glove", -2.4, 7.2, z, 1.5, 1.5, 1, gold(136 + k, right=lines(dark, (0, 0.9), (1, 0.9), width=0.16))), Box("glove", -2.0, 8.4, z, 1.5, 1.5, 1, gold(140 + k), rot=(0, 0, -16))]
    glove += [Box("glove", 0.6, 6.0, -2.9, 1.5, 2.5, 1.5, gold(145), rot=(-18, 0, 14))]
    gems = []
    for k, name in enumerate(("power", "space", "reality", "soul")):                              # one on each knuckle
        z = -1.7 + 1.1 * k
        gems.append(Joint("gem_" + name, "gauntlet", (-2.45, 7.0, z), [gem("gem", -0.5, -0.5, -0.25, 1, 1, 0.5, GEMS[name], rot=(0, 0, 20))]))
    gems += [Joint("gem_time", "gauntlet", (-0.2, 6.5, -2.45), [gem("gem", -0.5, -0.5, -0.25, 1, 1, 0.5, GEMS["time"], rot=(0, 0, 45))]), Joint("gem_mind", "gauntlet", (-2.45, 5.9, 0), [gem("gem", -0.25, -0.5, -0.75, 0.5, 1, 1.5, GEMS["mind"])])]
    # ---- legs
    leg = [
        Box("leg", -2.25, -0.5, -2.25, 4.5, 7, 4.5, mail(150)), Box("leg", -2, 0.4, -2.9, 4, 5, 1.5, navy(151, front=ln((0.4, 0), (1.0, 4.6), (3.0, 4.6), (3.6, 0)) + [("poly", GOLD, [(2, 0.8), (2.6, 2.2), (2, 3.6), (1.4, 2.2)])]), rot=(-2, 0, 0)),
        Box("leg", -2.8, 0.6, -2, 1, 5, 4, gold(152, right=lines(dark, (0.5, 0.4), (1.1, 4.4), (2.9, 4.4), (3.5, 0.4), width=0.16))), Box("leg", -1.75, 0.6, 1.5, 3.5, 4.5, 1, navy(153, back=ln((0.4, 0.6), (1.75, 2.0), (3.1, 0.6)) + ln((0.4, 2.6), (1.75, 4.0), (3.1, 2.6)))),
    ]
    shin = [
        Box("shin", -1.75, -0.4, -1.75, 3.5, 6, 3.5, mail(160)), Box("shin", -1.75, -1.4, -2.9, 3.5, 3, 1.5, gold(161, front=[("poly", dark, [(1.75, 0.3), (3.0, 1.4), (1.75, 2.7), (0.5, 1.4)]), ("poly", NAVY, [(1.75, 0.8), (2.4, 1.4), (1.75, 2.1), (1.1, 1.4)])]), rot=(-6, 0, 0)),
        Box("shin", -2, 1.2, -2.5, 4, 4, 1.5, gold(162, front=lines(dark, (0.5, 0.2), (1.2, 3.8), width=0.16) + lines(dark, (3.5, 0.2), (2.8, 3.8), width=0.16) + lines(PALE, (2, 0.3), (2, 3.6), width=0.12))), Box("shin", -2.35, 1.0, -1.5, 1, 4, 3.5, navy(163, right=ln((0.4, 0.4), (1.75, 1.8), (3.1, 0.4)) + ln((0.4, 3.4), (3.1, 3.4)))),
        Box("shin", -1.5, 0.4, 1.1, 3, 4, 1.5, navy(164, back=ln((0.3, 0.6), (1.5, 2.4), (2.7, 0.6))), rot=(4, 0, 0)), Box("shin", -2.25, 4.4, -2.1, 4.5, 1, 4.5, gold(165, around=lines(dark, (0, 0.5), (4.5, 0.5), width=0.16))),
        Box("shin", -2, 5, -3.8, 4, 1, 6, hide(hexc("#1E1C26"), 166)), Box("shin", -1.75, 4.4, -3.4, 3.5, 1.5, 2.5, navy(167, top=ln((0.4, 1.8), (3.1, 1.8)), front=ln((0, 1.0), (3.5, 1.0))), rot=(8, 0, 0)), Box("shin", -1.5, 4.8, -4.2, 3, 1, 1, gold(168)),
    ]
    joints = [
        Joint("hips", None, (0, 12, 0), hips), Joint("chest", "hips", (0, -2.4, 0), chest, whole=(0, 10.4, 0)), Joint("head", "chest", (0, -10.5, -1.2), head), Joint("helmet", "head", (0, 0, 0), helmet),
        Joint("apron", "hips", (0, -1.2, -3.1), apron), Joint("skirt", "hips", (0, 0, 0), skirt), *both("arm", "chest", (-7.0, -8.4, 0), upper, other=False), *both("fore", "arm", (-0.2, 5.8, 0), lower + hand(170)),
        *both("bracer", "fore", (0, 0, 0), bracer), *both("leg", "hips", (-2.6, 0, 0), leg, other=False), *both("shin", "leg", (0, 6.0, 0), shin),
        Joint("gauntlet", "left_fore", (0, 0, 0), glove), *gems, Joint("blade", "right_fore", (-0.2, 6.6, -0.2), blade()),
    ]
    for j in joints:
        if j.name == "gauntlet" or j.name.startswith("gem_"):
            j.mirror = True                                                   # drawn for a right hand, worn on the left
            if j.name.startswith("gem_"):
                j.at = (-j.at[0], j.at[1], j.at[2])
    return joints


def moon():
    """A piece torn out of a dead moon: grey rock in slabs of all sizes, pits, dust, one face still raw and glowing with the heat of the fall."""
    grey, pit = hexc("#8C857C"), hexc("#4A443F")

    def rock(seed, light=1.0):
        @fine
        def paint(face, x, y, w, hh):
            n, big = noise(x // 2, y // 2, seed), noise(x // 6, y // 6, seed + 1)
            for k in range(4):
                a, b, r = (0.5 + 0.5 * noise(k, 3, seed)) * w, (0.5 + 0.5 * noise(k, 7, seed)) * hh, 1.5 + 2.2 * (0.5 + 0.5 * noise(k, 9, seed))
                far = math.hypot(x - a, y - b)
                if far < r:
                    return shade(pit, 1.0 + 0.12 * n) if x - a + y - b < r * 0.4 else shade(grey, 1.2)
                if far < r + 1:
                    return shade(grey, 1.32)
            crack = abs(math.sin(x * 0.30 + 2.2 * noise(x // 4, y // 5, seed + 2) + y * 0.16 + seed))
            return shade(pit, 0.8) if crack < 0.05 else shade(grey, light * (0.98 + 0.13 * big + 0.08 * n) * (0.62 if face == "bottom" else 1.12 if face == "top" else 1))
        paint.raw = True
        return paint
    out = [Box("moon", -8, -8, -8, 16, 16, 16, rock(1), rot=(18, 24, 12))]
    for k in range(22):
        turn, up = k * 2.399963, 1 - 2 * (k + 0.5) / 22
        flat = math.sqrt(1 - up * up)
        size = 5 + 5 * (0.5 + 0.5 * noise(k, 1, 77))
        a, b, c = (round(size * (1 + 0.35 * noise(k, n, 78)) * 2) / 2 for n in (2, 4, 6))
        at = (math.cos(turn) * flat * 9.5, up * 9.5, math.sin(turn) * flat * 9.5)
        out.append(Box("moon", at[0] - a / 2, at[1] - b / 2, at[2] - c / 2, a, b, c, rock(10 + k, 0.92 + 0.16 * (k % 3) / 2), rot=(noise(k, 5, 79) * 40, noise(k, 6, 80) * 60, noise(k, 8, 81) * 40)))
    return [Joint("moon", None, (0, 0, 0), out)]


BODIES = {"thanos": thanos, "falling_moon": moon}
# What each picture shows: how he stands, what is left out.
POSES = {
    "thanos": ({"right_arm": (-14, 0, 16), "left_arm": (4, 0, -12), "right_fore": (-34, 0, 0), "left_fore": (-16, 0, 0), "blade": (50, 0, 0)}, ("gauntlet", "gem")),
    "thanos_bare": ({"right_arm": (8, 0, 14), "left_arm": (-62, 0, -10), "right_fore": (-20, 0, 0), "left_fore": (-40, 0, 0)}, ("helmet", "blade", "left_bracer")),
    "falling_moon": ({}, ()),
}
FRAMES = {"thanos": {"w": 46, "h": 46, "top": -14}, "falling_moon": {"w": 40, "h": 40, "top": -20}}


def main():
    h.OUT = g.ASSETS / "textures" / "entity" / "thanos"
    g.GLOWING.clear()
    g.GLOWING.update(GEMS.values())
    asked = [a for a in sys.argv[1:] if a in BODIES] or list(BODIES)
    rows = []
    for name in asked:
        joints = BODIES[name]()
        h.write(name, joints)
        art = np.array(Image.open(h.OUT / f"{name}.png"))                      # what stays alight in the dark: the stones
        lit = np.zeros(art.shape[:2], bool)
        for c in GEMS.values():
            lit |= (art == c).all(-1)
        glow = h.OUT / f"{name}_glow.png"
        glow.unlink()
        if lit.any():
            Image.fromarray(np.where(lit[..., None], art, 0).astype(np.uint8)).save(glow, optimize=True)
        print(name, sum(len(j.boxes) for j in joints), "boxes")
        for look, (pose, hidden) in POSES.items():
            if look == name or look.startswith(name + "_"):
                p, c = h.cloud(joints, pose, [j.name for j in joints if any(j.name == n or n == "gem" and j.name.startswith("gem_") for n in hidden)])
                rows.append(np.concatenate([h.shot(p, c, yaw, pitch, **FRAMES[name]) for yaw, pitch in ((0, 0), (40, 12), (90, 0), (180, 0))], 1))
    wide = max(r.shape[1] for r in rows)
    rows = [np.pad(r, ((0, 0), (0, wide - r.shape[1]), (0, 0)), constant_values=122) for r in rows]
    Image.fromarray(np.concatenate(rows)).save(g.ROOT / "build" / "thanos.png")


if __name__ == "__main__":
    main()
