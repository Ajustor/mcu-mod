"""The people of S.H.I.E.L.D., made like the suits and like HYDRA's soldiers (hydra_bodies.py).

The agent, the one whom the scepter holds and the one who was taken prisoner: a navy field suit, a vest of plates over it, one body and four heads on one
texture. The senior agent, who wears a field jacket over it, and Nick Fury have a face of their own.
Outputs: suit_models/<shape>.json (slot "all", without a head for those who have slots "face_0" to "face_3") and textures/entity/shield/<shape>.png with <shape>_glow.png.
Usage: python tools/shield_bodies.py            -> build/shield.png too: the faces of each from five sides, and an officer of HYDRA
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
from dormammu_bodies import locks  # noqa: E402
from gen_suit_models import Box, cloth, eagle, hexc, noise, pair, panel, rect, run, seam, sewn, shade  # noqa: E402
from hydra_bodies import BLACK, Kit, line, long_coat, officer, ring, save  # noqa: E402
from suit_finish import fine  # noqa: E402

OUT = g.ASSETS / "textures" / "entity" / "shield"
LAMP, EYE, HALO = hexc("#6FC4F2"), hexc("#A6ECFF"), hexc("#4FC0FF")       # a small light, and the eyes of whoever the scepter holds
GLOWS = (LAMP, EYE, HALO)
NAVY, PANEL, PLATE, WEB = hexc("#232D3E"), hexc("#303C50"), hexc("#545F70"), hexc("#171B23")
PALE, STEEL, DUST = hexc("#DDE3EA"), hexc("#8D97A5"), hexc("#8C8273")
# Only on one side: described for the right limb, like the others.
g.PIVOTS.update(right_arm=g.PIVOTS["arm"][:1], left_arm=g.PIVOTS["arm"][1:], right_leg=g.PIVOTS["leg"][:1], left_leg=g.PIVOTS["leg"][1:])


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


# ---------------------------------------------------------------------------------------------------------------- the four faces
class Face:
    """cut: "crop", "bun", "bob" or "shaved". temples: another colour for these, the brows and the beard."""

    def __init__(self, skin, hair, iris, cut, woman=False, lips=None, beard=False, temples=None):
        self.skin, self.hair, self.iris, self.cut = hexc(skin), hexc(hair), hexc(iris), cut
        self.woman, self.lips, self.beard = woman, hexc(lips) if lips else None, beard
        self.old, self.temples = temples is not None, hexc(temples) if temples else self.hair


FACES = [Face("#D9A67F", "#3A2A20", "#5B7A4A", "crop"), Face("#EFC9B0", "#8A4227", "#4F86A8", "bun", woman=True, lips="#B4685C"),
         Face("#8A5A3E", "#231A1B", "#4A2C1B", "bob", woman=True, lips="#7C3A36"), Face("#BC8459", "#1F1B1C", "#5A3B22", "shaved", beard=True)]
SENIOR = Face("#CF9C7C", "#5B5A5E", "#6B7F8C", "crop", beard=True, temples="#8F9194")


def drained(skin):
    """Of whoever the scepter holds."""
    grey = sum(skin[:3]) / 3
    return mix(skin, (grey * 0.86 + 28, grey * 0.90 + 30, grey * 0.94 + 36, 255), 0.66)


def visage(who, held=False):
    """28 x 32: the head itself. Held by the scepter: no white left in the eyes, and shadows around them."""
    skin, hair, brow = drained(who.skin) if held else who.skin, who.hair, shade(who.temples, 0.82)
    stubble, tuft, sides = mix(skin, hair, 0.55), cloth(hair, 7, 0.10), cloth(who.temples, 8, 0.10)
    soft = 0.88 if who.woman else 0.78

    def side_of(f, x, y, w, h):
        """f: from the face backwards."""
        if who.cut == "shaved":
            if y < 6 or y < 13 and f > 4 or y < 21 and f > 17 or 6 < f < 11 and y < 20:
                return stubble if y > 5 else run(tuft, "right", x, y, w, h)
            if y > 18 and f < 11 - max(0, y - 27):
                return run(tuft, "right", x, y, w, h)
        elif who.cut == "crop":
            if y < 11 or y < 19 and f > 17 or 7 < f < 11 and y < 16:
                return run(tuft if y < 5 else sides, "right", x, y, w, h)
            if who.beard and y > 20 and f < 10 or who.beard and 6 < f < 11 and y > 15:
                return run(sides, "right", x, y, w, h)
        elif y < 12 or f > 8 + max(0, 16 - y) or y < 17 and 5 < f < 8:
            return run(tuft, "right", x, y, w, h)
        if f < 7 and abs(y - 21 - f * 0.3) < 1.0 and not who.woman:
            return shade(skin, 0.86)                                     # under the cheekbone
        return shade(skin, 0.92)

    @fine
    def paint(side, x, y, w, h):
        if side == "top":
            return run(tuft, side, x, y, w, h)
        if side == "bottom":
            return shade(skin, 0.7)
        if side == "back":
            if y < 6 or who.cut != "shaved" and y < (30 if who.cut == "bob" else 22):
                return run(tuft, side, x, y, w, h)
            return stubble if y < 21 else shade(skin, 0.88)
        if side != "front":
            return side_of(x if side == "left" else w - 1 - x, x, y, w, h)
        a, m = x - 13.5, abs(x - 13.5)
        eye = 15.0 - 0.07 * (m - 6)
        if y < (4 if who.cut != "shaved" else 5) + (3 if m > 12 else 1 if m > 10 else 0):
            return run(tuft, side, x, y, w, h)
        if 3.4 < m < 9.2 and abs(y - eye) < 1.7 - (0.7 if m < 4.4 or m > 8 else 0):
            if held:
                return EYE if 4.6 < m < 8.0 else HALO
            return hexc("#15171B") if 5.6 < m < 6.9 and abs(y - eye) < 1.0 else who.iris if 4.6 < m < 7.8 else hexc("#EFEBE6")
        if who.woman and 3.2 < m < 10.2 and -2.8 < y - eye < 0 and m > 3.8 - (y - eye):
            return shade(brow, 0.7)                                      # lashes
        high, thick = (10.0, 0.7) if who.woman else (11.0, 1.05)
        if 2.8 < m < 10 and not (who.old and abs(a + 7.6 - (y - 9) * 0.25) < 0.7) and abs(y - high + max(0, 6 - m) * -0.25 + max(0, m - 8) * -0.5) < thick:
            return brow
        if ((m - 6.3) / 4.7) ** 2 + ((y - 15.4) / 3.4) ** 2 < 1:
            return mix(skin, hexc("#3A3550"), 0.5) if held else shade(skin, 0.84 if who.woman else 0.78)
        if who.old and (abs(a + 7.6 - (y - 9) * 0.25) < 0.7 and 5 < y < 14):
            return mix(skin, hexc("#9C4A42"), 0.6)                       # a scar across the brow
        if who.old and (abs(y - 7 + m * 0.06) < 0.6 and m < 7 or 9.2 < m < 11.5 and abs(y - 16.5 - (m - 9) * 0.5) < 0.5):
            return shade(skin, 0.84)
        if held and (abs(m - 11.2 + (y - 12) * 0.35) < 0.5 and 7 < y < 15 or abs(m - 10.2 - (y - 18) * 0.2) < 0.5 and 18 < y < 23):
            return mix(skin, hexc("#3C6E9A"), 0.5)                       # the veins
        if abs(y - 21) < 0.7 and 0.9 < m < 2.7:
            return shade(skin, 0.62)
        if 1.0 < m < 2.0 and 12.5 < y < 20.8:
            return shade(skin, 0.86 if a > 0 else 1.07)
        if who.beard:
            if abs(y - 25.4) < 0.7 and m < 3.6:
                return shade(skin, 0.52)
            if abs(y - 26.6) < 0.7 and m < 2.8:
                return shade(skin, 0.86)
            if y > 27.6 or y > 22.4 and m < 5.4 and y < 24.8 or 4.2 < m and y > (21.6 if not who.old else 23) + max(0, 11 - m) * 0.45:
                return run(sides, side, x, y, w, h)
        elif who.lips:
            lips = mix(skin, who.lips, 0.35 if held else 1)
            if abs(y - 25) < 0.6 and m < 3.6:
                return shade(lips, 0.62)
            if m < 3.2 and 23.6 < y < 27 and not (m < 0.8 and y < 24.4):
                return lips if y < 25 else shade(lips, 1.14)
        elif abs(y - 25.2) < 0.7 and m < 4.4:
            return shade(skin, 0.52)
        elif abs(y - 26.9) < 0.7 and m < 2.6:
            return shade(skin, 0.86)
        if m > (12.0 if who.woman else 13.0) - max(0, y - (24 if who.woman else 26)):
            return shade(skin, soft)
        if who.woman:
            if 8 < m < 12 and abs(y - 19.6 + (m - 8) * 0.3) < 1.1:
                return mix(skin, hexc("#C8584A"), 0.05 if held else 0.18)
        elif m > 7 and 19 < y < 27 and abs(m - 12.6 + (y - 19) * 0.55) < 1.2:
            return shade(skin, 0.86)
        return shade(skin, 1.05 if y < 10 or m < 1 else 0.99)
    return paint


@fine
def coil(side, x, y, w, h):
    """A wire wound on itself."""
    return shade(WEB, (1.0, 2.6, 1.7)[(max(x, y) if min(w, h) < 3 else x + y) % 3])


def head_of(who, held=False, wired=True):
    skin, hair = drained(who.skin) if held else who.skin, who.hair
    h, short, aside = locks(hair, 3), cloth(hair, 9, 0.12), -4.6 if who.cut == "bob" else -4.2
    out = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, visage(who, held)),
        Box("head", -0.5, -4.9, -4.0, 1, 2, 1, cloth(shade(skin, 1.03), 5, 0.02), rot=(-10, 0, 0)),
    ]
    if who.cut != "bob":
        out += pair("head", -4, -4.9, -0.6, 0.5, 2, 1.5, cloth(shade(skin, 0.95), 6, 0.03))
    if who.cut == "crop":
        out += [Box("head", -3.5, -8.7, -3.5, 7, 1, 7, short, grow=(0.2, 0, 0.2)), Box("head", -3, -9.1, -3.3, 6, 0.5, 5.5, short),
                Box("head", -3, -8.9, -4.1, 5.5, 1.5, 1, h, rot=(-14, 0, 3)), Box("head", -3.5, -8.2, 3.2, 7, 5, 0.5, short, grow=(0.15, 0, 0)),
                *pair("head", -3.9, -8.2, -1.5, 0.5, 2.5, 5, short if not who.old else cloth(who.temples, 9, 0.12))]
        if who.beard:
            grey = cloth(who.temples, 10, 0.10)
            out += [Box("head", -2.5, -1.4, -3.75, 5, 1.5, 0.5, grey), Box("head", -2, -2.65, -3.7, 4, 0.5, 0.5, grey), *pair("head", -3.65, -2, -3.6, 0.5, 2, 2.5, grey)]
    elif who.cut == "bun":
        out += [Box("head", -3.5, -8.6, -3.5, 7, 1, 7, h, grow=(0.2, 0, 0.2)), *pair("head", -3.85, -8.5, -4.0, 3.5, 1.5, 1, h, rot=(0, 0, -14)),
                *pair("head", -3.95, -8.2, -2.5, 0.5, 3, 6, h), Box("head", -3.5, -8.2, 3.2, 7, 6, 0.5, h, grow=(0.2, 0, 0)),
                Box("head", -1.5, -7.6, 3.5, 3, 3, 2, h), Box("head", -1, -8.1, 3.9, 2, 4, 1.5, h), Box("head", -2, -7.1, 3.9, 4, 2, 1.5, h),
                Box("head", 3.3, -6.2, -3.9, 0.5, 3.5, 0.5, h, rot=(0, 0, 4))]                     # the lock that came loose
    elif who.cut == "bob":
        out += [Box("head", -3.5, -8.7, -3.5, 7, 1, 7, h, grow=(0.35, 0, 0.35)), Box("head", -3, -9.1, -3, 6, 0.5, 6, h),
                Box("head", -4.1, -8.4, -4.1, 4.5, 2, 1, h, rot=(0, 0, -9)), Box("head", 0.3, -8.5, -4.05, 4, 1.5, 1, h, rot=(0, 0, 12)),
                *pair("head", -4.3, -8.2, -3.6, 1, 7, 7, h, rot=(0, 0, 2)), *pair("head", -4.4, -2.6, -3.9, 1, 1.5, 4, h, rot=(0, 0, -4)),
                Box("head", -4, -8.2, 3.1, 8, 7.5, 1, h), Box("head", -3.5, -1.6, 3.2, 7, 1, 1, h, rot=(-10, 0, 0))]
    else:
        out += [Box("head", -2.5, -8.9, -3.7, 5, 1, 7, h, grow=(0.25, 0, 0.1)), Box("head", -2.5, -9.2, -4, 5, 1, 6, h, rot=(-4, 0, 0)), Box("head", -2.5, -8.2, 3.2, 5, 2.5, 0.5, h),
                Box("head", -2.5, -1.4, -3.9, 5, 1.5, 1, short), Box("head", -2, -0.2, -3.6, 4, 0.5, 1.5, short), Box("head", -2, -2.65, -3.8, 4, 0.5, 0.5, short),
                *pair("head", -3.75, -2.8, -3.65, 1, 2.5, 3.5, short)]
    if wired:
        out += [Box("head", aside, -4.2, -0.4, 0.5, 1, 1, panel(BLACK, right=[("disc", STEEL, 0.5, 0.5, 0.22)])), Box("head", aside + 0.1, -3.3, 0.3, 0.5, 3.5, 0.5, coil)]
    return out


# ---------------------------------------------------------------------------------------------------------------- suit and vest
class Dress(Kit):
    def __init__(self):
        super().__init__("#232D3E", "#1B1E25", "#171D29", "#8D97A5", 151)
        self.p, self.e, self.dp = cloth(PANEL, 154, 0.05), shade(PANEL, 1.5), seam(PANEL)
        self.edge = shade(self.hide, 2.2)

    def hard(self, **faces):
        """A pad of moulded rubber."""
        return panel(PLATE, **faces)


def suit(k):
    """What all of them wear: torso, arms and legs."""
    s, p, l, st, e, ds, dp, d = k.s, k.p, k.l, k.k, k.e, k.ds, k.dp, seam(PLATE)
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(s, front=[rect(WEB, 3.7, 0, 4.3, 12), *line(STEEL, (4, 0), (4, 12)), *line(ds, (1.8, 0), (2.2, 12)), *line(ds, (6.2, 0), (5.8, 12))],
                                              back=line(ds, (4, 0), (4, 12)) + line(ds, (1.6, 0), (2.1, 12)) + line(ds, (6.4, 0), (5.9, 12)),
                                              sides=[rect(PANEL, 1, 0, 3, 12), *line(dp, (1, 0), (1, 12)), *line(dp, (3, 0), (3, 12))]), grow=0.3),
        Box("body", -3, -1.1, -2.7, 6, 1.5, 5.5, sewn(p, around=line(e, (0, 0.2), (6, 0.2), w=0.09), front=[rect(WEB, 2.7, 0, 3.3, 1.5)])),
        # The belt.
        Box("body", -4.5, 9.3, -2.5, 9, 1.5, 5, sewn(st, around=line(shade(WEB, 2.2), (0, 0.15), (9, 0.15), w=0.08) + line(shade(WEB, 2.2), (0, 1.35), (9, 1.35), w=0.08)), grow=0.04),
        Box("body", -1.25, 9.1, -3, 2.5, 2, 0.5, panel(STEEL, front=[rect(k.dz, 0.35, 0.35, 2.15, 1.65), rect(shade(STEEL, 1.25), 0.7, 0.7, 1.8, 1.3)])),
    ]
    grip = [rect(k.hide, 0, 8.3, 4, 12), *line(k.dl, (0, 8.4), (4, 8.4)), *line(k.dl, (0, 10.4), (4, 10.4))]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(s, right=[rect(PANEL, 1, 0, 3, 8.3), *line(dp, (1, 0), (1, 8.3)), *line(dp, (3, 0), (3, 8.3)), *grip], front=[*line(ds, (0, 3.2), (4, 3.6)), *line(ds, (0, 4.8), (4, 4.6)), *grip],
                                              back=[*line(ds, (0, 3), (4, 3.4)), *grip], left=grip, bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.3),
        # The cap of the shoulder, in two pieces, and the badge under it.
        Box("arm", -3.75, -2.75, -2.5, 4.5, 1.5, 5, k.hard(right=line(d, (0, 1.1), (5, 1.1)), top=line(d, (1.2, 0), (1.2, 5))), rot=(0, 0, -7)),
        Box("arm", -3.6, -1.5, -2.5, 4, 1, 5, sewn(p, around=line(e, (0, 0.8), (5, 0.8), w=0.08)), rot=(0, 0, -4)),
        Box("arm", -3.8, -0.4, -1.5, 0.5, 3, 3, eagle("right", PALE, shade(NAVY, 0.55))),
        # The elbow: its pad, and the two bands that hold it.
        Box("arm", -2.5, 3, 1.95, 3, 2.5, 1, k.hard(back=ring(d, 1.5, 1.25, 0.8))), Box("arm", -3.5, 3.1, -2.5, 5, 0.5, 5, st), Box("arm", -3.5, 4.9, -2.5, 5, 0.5, 5, st),
        # The forearm, and the glove.
        Box("arm", -3.5, 5.8, -2.5, 5, 2, 5, sewn(p, around=line(e, (0, 0.2), (5, 0.2), w=0.09) + line(dp, (0, 1.2), (5, 1.2)), right=[rect(PLATE, 1.2, 0.5, 3.8, 1.7)])),
        Box("arm", -3.5, 7.8, -2.5, 5, 1, 5, sewn(l, around=line(k.edge, (0, 0.15), (5, 0.15), w=0.08) + line(k.edge, (0, 0.85), (5, 0.85), w=0.08))),
        Box("arm", -3.75, 8.9, -1.5, 0.5, 1, 3, panel(shade(k.hide, 1.7), right=[t for z in (0.75, 1.5, 2.25) for t in line(k.dl, (z, 0), (z, 1))])),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(s, right=[rect(PANEL, 1, 0, 3, 6.5), *line(dp, (1, 0), (1, 6.5)), *line(dp, (3, 0), (3, 6.5))], front=line(ds, (0, 1.2), (1.6, 2.6)) + line(ds, (0, 3.6), (4, 3.9)),
                                             back=line(ds, (0, 3), (4, 3.4)) + line(ds, (0, 5), (4, 4.8))), grow=0.24),
        # The knee.
        Box("leg", -1.75, 4, -2.95, 3.5, 2.5, 1, k.hard(front=line(d, (0.5, 0.7), (1.75, 1.3), (3, 0.7)) + line(d, (0.5, 1.8), (3, 1.8)))), Box("leg", -1, 4.5, -3.25, 2, 1.5, 0.5, panel(shade(PLATE, 1.15))),
        Box("leg", -2.5, 4.4, -2.5, 5, 0.5, 5, st), Box("leg", -2.5, 5.8, -2.5, 5, 0.5, 5, st),
        *k.boots(6.5, 0.08)[:-2], Box("leg", -2, 10.4, 2.0, 4, 1.5, 0.5, sewn(l, back=line(k.edge, (0, 0.3), (4, 0.3), w=0.08)), grow=(0.3, 0, 0)),
        # The holster, on the right thigh alone; a pocket on the other.
        Box("right_leg", -3.25, 0.7, -1.4, 1, 3.5, 2.5, sewn(l, right=line(k.edge, (0, 0.9), (2.5, 0.9), w=0.08) + line(k.edge, (0.4, 0.9), (0.7, 3.5), w=0.08) + [("disc", STEEL, 1.25, 0.5, 0.22)], top=[rect(BLACK, 0.2, 0.3, 0.8, 2.2)])),
        Box("right_leg", -2.5, 1.2, -2.5, 5, 0.5, 5, st), Box("right_leg", -2.5, 3, -2.5, 5, 0.5, 5, st), Box("right_leg", -2.95, -0.8, -0.5, 0.5, 2, 1, st),
        Box("left_leg", -2.75, 0.9, -1.5, 0.5, 3, 3, sewn(p, right=line(e, (0, 0.9), (3, 0.9), w=0.08) + [("disc", STEEL, 1.5, 0.6, 0.2)])),
    ]
    return torso, arms, legs


def vest(k, held=False):
    """Plates before and behind, and everything that hangs from them. Held by the scepter: a strap undone, the lights out."""
    st, dp, web, lamp = k.k, seam(PLATE), shade(WEB, 1.7), shade(LAMP, 0.25) if held else LAMP

    def loops(w, *ys):
        return [t for y in ys for t in line(web, (0, y), (w, y), w=0.12)]
    strap = sewn(st, front=line(web, (0.15, 0), (0.15, 9), w=0.07) + line(web, (1.35, 0), (1.35, 9), w=0.07), top=line(web, (0.15, 0), (0.15, 6), w=0.07) + line(web, (1.35, 0), (1.35, 6), w=0.07))
    magazine = sewn(cloth(shade(WEB, 1.5), 161, 0.05), front=line(seam(WEB), (0, 1.1), (1.5, 1.1)) + [("disc", STEEL, 0.75, 0.8, 0.2)] + line(web, (0.75, 1.5), (0.75, 3), w=0.08), top=[rect(BLACK, 0.2, 0.2, 1.3, 0.8)])
    pec = line(dp, (0.2, 3.1), (1.2, 3.1), (1.7, 2.6), (3.5, 2.6))
    canvas = cloth(shade(WEB, 1.35), 162, 0.04)
    out = [
        Box("body", -3.5, 0.9, -2.9, 7, 8, 1, sewn(canvas, front=loops(7, 4.4, 5.4, 6.4, 7.4))),
        *pair("body", -3.6, 0.9, -3.55, 3.5, 4, 1, panel(PLATE, front=pec), rot=(4, 5, 0)),
        Box("body", -3, 4.9, -3.35, 6, 1, 1, panel(shade(PLATE, 0.88), front=line(dp, (3, 0), (3, 1)))), Box("body", -2.5, 7.9, -3.15, 5, 1, 1, panel(shade(PLATE, 0.8), front=line(dp, (0, 0.5), (5, 0.5)))),
        *(Box("body", x, 5.6, -4.05, 1.5, 3, 1.5, magazine, rot=(-3, 0, 0)) for x in (-3.4, -1.7)),
        # On the other side a flat pocket, with the small light that says all is well.
        Box("body", 0.4, 5.9, -3.7, 3, 2, 1, sewn(cloth(PANEL, 163, 0.04), front=line(k.e, (0, 0.5), (3, 0.5), w=0.08) + [rect(BLACK, 1.9, 0.8, 2.7, 1.5), ("disc", lamp, 2.3, 1.15, 0.22)])),
        Box("body", 0.2, 2.2, -4.15, 2.5, 2.5, 0.5, eagle("front", PALE, shade(NAVY, 0.55)), rot=(4, -5, 0)),
        *pair("body", -4.65, 3.6, -2.25, 0.5, 4.5, 4.5, sewn(canvas, sides=loops(4.5, 1, 2.2, 3.4))),
        # The back: a plate, the pack of the radio, a handle to pull them out by.
        Box("body", -3.5, 1, 2.2, 7, 7.5, 1, panel(shade(PLATE, 0.92), back=line(dp, (0.6, 0.5), (0.6, 7)) + line(dp, (6.4, 0.5), (6.4, 7)) + loops(7, 5.6, 6.6))), Box("body", -2.5, 0.3, 2.2, 5, 1, 1, panel(PLATE)),
        Box("body", -2, 2.4, 3, 4, 3.5, 1, sewn(cloth(PANEL, 165, 0.05), back=line(k.e, (0, 1), (4, 1), w=0.08) + line(dp, (2, 1), (2, 3.5)) + [("disc", STEEL, 1, 0.7, 0.2), ("disc", STEEL, 3, 0.7, 0.2)])),
        Box("body", -1.5, 0.3, 3.0, 3, 0.5, 0.5, st),
        *pair("body", -4.9, 9.1, -1.6, 1, 2.5, 3, sewn(cloth(shade(WEB, 1.5), 166, 0.05), sides=line(web, (0, 0.9), (3, 0.9)))),
        # The radio, and its wire over the shoulder and behind the neck.
        Box("body", 2.3, -0.2, -4.6, 1.5, 2.5, 1, panel(shade(k.hide, 1.35), front=[t for y in (1.2, 1.6, 2.0) for t in line(BLACK, (0.3, y), (1.2, y))] + [("disc", lamp, 0.45, 0.55, 0.22), ("disc", STEEL, 1.05, 0.55, 0.18)])),
        Box("body", 3.3, -1.1, -4.2, 0.5, 1, 0.5, panel(BLACK)),
        Box("body", 3.4, -0.85, -3.8, 0.5, 0.5, 7, coil), Box("body", -3.9, -0.2, 3.2, 7.5, 0.5, 0.5, coil), Box("body", -3.9, -0.5, 0.4, 0.5, 0.5, 3, coil),
        Box("body", 1.9, -0.55, -2.9, 1.5, 0.5, 6, strap), Box("body", 1.9, -0.4, -3.85, 1.5, 3, 0.5, strap, rot=(3, 0, 0)), Box("body", 1.9, -0.55, -3.7, 1.5, 0.5, 1, strap),
    ]
    if not held:
        return out + [Box("body", -3.4, -0.55, -2.9, 1.5, 0.5, 6, strap), Box("body", -3.4, -0.4, -3.85, 1.5, 3, 0.5, strap, rot=(3, 0, 0)), Box("body", -3.4, -0.55, -3.7, 1.5, 0.5, 1, strap), Box("body", -3.4, 1.4, -4.15, 1.5, 1, 0.5, k.buckle())]
    # Undone: one end hangs before, the other behind.
    return out + [Box("body", -3.7, 1.3, -4.1, 1.5, 5, 0.5, strap, rot=(-4, 0, 13)), Box("body", -4.3, 5.9, -4.4, 1.5, 1, 0.5, k.buckle(), rot=(-4, 0, 13)), Box("body", -3.6, 0.6, 3.1, 1.5, 4.5, 0.5, strap, rot=(6, 0, -9))]


def bare(k):
    """Without the vest: panels sewn on the chest, the collar open."""
    p, e, dp, light = k.p, k.e, k.dp, line(k.e, (0, 0.2), (3, 0.2), w=0.08)
    grey = hexc("#98A0AA")
    shirt = cloth(grey, 171, 0.05)
    return [
        *pair("body", -3.9, 0.6, -2.65, 3.5, 4, 0.5, sewn(p, front=line(e, (0, 0.15), (3.5, 0.15), w=0.08) + line(dp, (0.3, 2.6), (3.4, 3.2))), rot=(0, 3, 0)),
        *pair("body", -3.6, 5, -2.6, 3, 3.5, 0.5, sewn(cloth(NAVY, 172, 0.05), front=light + line(k.ds, (0, 1.6), (3, 2)))),
        Box("body", -1.5, -0.6, -2.85, 3, 2.5, 0.5, sewn(shirt, front=line(shade(grey, 0.6), (0, 0.9), (3, 0.9)))),
        *pair("body", -2.5, -0.6, -3.05, 1.5, 3, 0.5, sewn(p, front=line(e, (1.4, 0), (1.4, 3), w=0.1)), rot=(0, 0, -24)),
        Box("body", 0.6, 1.7, -3.1, 2.5, 2.5, 0.5, eagle("front", PALE, shade(NAVY, 0.55)), rot=(0, -3, 0)),
        Box("body", -3.5, 0.6, 2.05, 7, 4, 0.5, sewn(p, back=line(e, (0, 3.8), (7, 3.8), w=0.08) + line(dp, (3.5, 0), (3.5, 4)))), *pair("body", -3.4, 5.4, 2.05, 3, 3, 0.5, sewn(cloth(NAVY, 173, 0.05), back=light)),
    ]


def dusted(box, amount, seed):
    """The same painter, seen through what they crawled in: more of it towards the feet and on what lies flat."""
    clean, top = box.paint, box.pos[1] + g.PIVOTS[box.part][0][1]        # 0 at the neck, 24 on the ground

    @fine
    def paint(face, x, y, w, h):
        c = run(clean, face, x, y, w, h)
        if not c or c in GLOWS or face == "bottom":
            return c
        down = top + (y / 4 if face != "top" else 0)
        smear = math.sin(x * 0.21 + seed * 1.7 + 1.3 * math.sin(y * 0.17 + seed)) * math.cos(y * 0.23 + seed * 0.6)
        t = amount * (0.30 + 0.85 * max(0, down / 24) ** 2 + (0.3 if face == "top" else 0) + 0.22 * smear + 0.14 * noise(x, y, seed) + 0.10 * noise(x // 2, y // 2, seed))
        return mix(c, DUST, max(0, min(0.7, t)))
    paint.metal = getattr(clean, "metal", False)
    box.paint = paint
    return box


def agent():
    k = Dress()
    torso, arms, legs = suit(k)
    return torso + vest(k) + arms + legs, [head_of(who) for who in FACES]


def enthralled():
    k = Dress()
    torso, arms, legs = suit(k)
    return [dusted(b, 0.62, i) for i, b in enumerate(torso + vest(k, True) + arms + legs)], [head_of(who, True) for who in FACES]


def captive():
    k = Dress()
    torso, arms, legs = suit(k)
    return [dusted(b, 0.8, i + 60) for i, b in enumerate(torso + bare(k) + arms + legs)], [[dusted(b, 0.42, 7 * i + j) for j, b in enumerate(head_of(who, wired=False))] for i, who in enumerate(FACES)]


def senior():
    """The suit of the others under a field jacket worn open; what is pale on it tells the rank from afar."""
    k = Dress()
    own, arms, trousers = suit(k)
    k.worn = k.e
    s, p, st, e, ds, web = k.s, k.p, k.k, k.e, k.ds, shade(WEB, 1.7)
    d = seam(PLATE)
    torso, legs = long_coat(k, own[0].paint, trousers[0].paint, hexc("#4A5160"), 7, 4, 2.6)
    flap = sewn(cloth(NAVY, 181, 0.06), front=line(e, (1.85, 0), (1.85, 12), w=0.1) + line(ds, (0.2, 7.2), (1.8, 7.0)))
    collar = sewn(cloth(PANEL, 182, 0.05), around=line(e, (0, 0.2), (7, 0.2), w=0.1), front=line(e, (1.85, 0), (1.5, 5), w=0.1))
    magazine = sewn(cloth(shade(WEB, 1.5), 183, 0.05), front=line(seam(WEB), (0, 1.1), (1.5, 1.1)) + [("disc", STEEL, 0.75, 0.8, 0.2)])
    torso += [
        own[1], own[2], own[3],
        # A heavier vest, seen in the opening: three plates, one over the other.
        Box("body", -2.5, 0.6, -3.2, 5, 4, 1, panel(PLATE, front=line(d, (0, 3), (1.4, 3), (2.5, 3.5), (3.6, 3), (5, 3)) + line(d, (2.5, 0), (2.5, 3.4)))),
        Box("body", -2.5, 4.4, -3.35, 5, 1.5, 1, panel(shade(PLATE, 0.9), front=line(d, (0, 0.9), (5, 0.9)))), Box("body", -2.5, 5.8, -3.25, 5, 1.5, 1, panel(shade(PLATE, 0.8), front=line(d, (0, 0.9), (5, 0.9)))),
        *(Box("body", x, 6.2, -3.85, 1.5, 2.5, 1, magazine) for x in (-2.4, -0.75, 0.9)),
        *pair("body", -2.4, -0.4, -3.45, 1, 1.5, 0.5, sewn(st, front=line(web, (0.5, 0), (0.5, 1.5)))),
        # The jacket: its two sides, its lapels, a collar that stands, pockets.
        *pair("body", -4.3, 0.2, -3.05, 2, 11, 0.5, flap), *pair("body", -4.1, -0.4, -3.6, 2, 4.5, 0.5, collar, rot=(-3, 0, -6)),
        *pair("body", -4.1, -1.3, -2.5, 0.5, 2, 6, collar, rot=(0, 0, -8)), Box("body", -4, -1.3, 3.1, 8, 2, 0.5, collar, rot=(-8, 0, 0)), Box("body", -4, -0.25, 1.9, 8, 1, 1.5, sewn(s), rot=(10, 0, 0)),
        *pair("body", -4.2, 7.6, -3.35, 1.5, 2, 0.5, sewn(p, front=line(e, (0, 0.6), (1.5, 0.6), w=0.08))),
        Box("body", 2.2, 2.3, -4.05, 2, 2, 0.5, eagle("front", PALE, shade(NAVY, 0.55))),
        Box("body", 2.5, -0.2, -4.4, 1.5, 2.5, 1, panel(shade(k.hide, 1.35), front=[t for y in (1.2, 1.6, 2.0) for t in line(BLACK, (0.3, y), (1.2, y))] + [("disc", LAMP, 0.45, 0.55, 0.22), ("disc", STEEL, 1.05, 0.55, 0.18)])),
        Box("body", 3.4, -1.1, -4.1, 0.5, 1, 0.5, panel(BLACK)),
        # The eagle across the shoulders.
        Box("body", -3, 1.4, 2.2, 6, 6, 0.5, eagle("back", PALE, shade(NAVY, 0.55))), Box("body", -3.5, 8.6, 2.15, 7, 1, 0.5, sewn(p, back=line(e, (0, 0.15), (7, 0.15), w=0.08) + [("disc", STEEL, x, 0.5, 0.25) for x in (0.8, 6.2)])),
        Box("body", -3.9, -0.5, 0.4, 0.5, 0.5, 3, coil),
    ]
    stripe = [rect(PALE, 0, 0.55, 5, 0.95), rect(PALE, 0, 1.25, 5, 1.5)]
    arms = [b for b in arms if b.size not in ((3, 2.5, 1), (5, 0.5, 5))]                         # no pads over a jacket
    arms[1] = Box("arm", -3.75, -2.75, -2.5, 4.5, 1.5, 5, sewn(cloth(PANEL, 184, 0.05), around=[rect(PALE, 0, 0.45, 5, 1.05)], top=[rect(PALE, 0.5, 0, 1.1, 5), rect(PALE, 1.7, 0, 2.3, 5)]), rot=(0, 0, -7))
    arms += [Box("arm", -3.5, 5.6, -2.5, 5, 2.5, 5, sewn(cloth(PANEL, 185, 0.05), around=line(e, (0, 0.15), (5, 0.15), w=0.08) + stripe), grow=0.08)]
    return torso + arms + legs + k.boots(6.5, 0.08)[:-2], head_of(SENIOR)


SKIN = hexc("#674738")


@fine
def director(side, x, y, w, h):
    """28 x 32: bald and dark, a goatee, and three old scars that come out from under the patch over his left eye."""
    beard, deep = hexc("#2A2422"), shade(SKIN, 0.72)
    if side != "front":
        f = x if side == "left" else w - 1 - x                           # from the face backwards
        if side in ("right", "left") and (((f - 8) / 3.5) ** 2 + ((y - 11) / 3.5) ** 2 < 1 or f < 8 and abs(y - 21 - f * 0.3) < 1.0):
            return shade(SKIN, 0.86)
        if side == "back" and y > 25 and y % 3 == 0:
            return shade(SKIN, 0.82)
        return shade(SKIN, 0.68 if side == "bottom" else 1.08 if side == "top" else 0.95)
    a, m = x - 13.5, abs(x - 13.5)
    if a > 1.5 and 5 < y < 25 and any(abs(y - top - (a - 6) * slope) < 0.55 and low < a < high for top, slope, low, high in ((8.6, -0.5, 7, 12.5), (18.6, 0.55, 5, 12), (21.2, 0.7, 5, 10))):
        return shade(SKIN, 1.42)
    if a < 0 and 3.8 < m < 9 and abs(y - 15.1) < 1.4 - (0.6 if m > 8 else 0):
        return hexc("#0E0B0A") if 5.6 < m < 6.9 and abs(y - 15.1) < 0.9 else hexc("#4A2A18") if 4.9 < m < 7.6 else hexc("#E8E2DA")
    if 2.4 < m < 10 and abs(y - 11 - max(0, 7 - m) * 0.25) < 1.1:
        return hexc("#1D1715")
    if m < 0.8 and 9.5 < y < 13:
        return deep
    if ((m - 6.3) / 4.8) ** 2 + ((y - 15.4) / 3.5) ** 2 < 1:
        return shade(SKIN, 0.76)
    if m < 7 - abs(y - 6) and y in (4, 7):
        return shade(SKIN, 0.88)
    if abs(y - 21) < 0.7 and 0.9 < m < 2.9:
        return shade(SKIN, 0.55)
    if 1.0 < m < 2.2 and 13 < y < 20.8:
        return shade(SKIN, 0.82 if a > 0 else 1.12)
    if abs(y - 25.3) < 0.7 and m < 3.4:
        return shade(SKIN, 0.45)
    if m < 4.8 and (22.4 < y < 24.4 or y > 27.2) or 3.4 < m < 5 and y > 22.4:
        return shade(beard, 0.9 + 0.3 * noise(x, y, 5))
    if m < 2.6 and 26 < y < 27.2:
        return shade(SKIN, 1.1)
    if 7.4 < m and y > 18 and abs(m - 13 + (y - 18) * 0.5) < 1.4 or m > 13.2 - max(0, y - 25) * 0.9:
        return shade(SKIN, 0.78)
    return shade(SKIN, 1.12 if y < 10 and m < 8 or m < 1 else 1.0)


def fury():
    """Black on black: what tells one piece from the next is the light along the edges, a little blue on the leather."""
    k = Kit("#1C1F27", "#17181D", "#14151A", "#8D97A5", 191)
    glint, d, steel, black = hexc("#56627A"), k.ds, k.steel, hexc("#0C0D10")
    k.worn, k.edge = glint, shade(glint, 0.8)
    leather = lambda seed, light=1.0: cloth(shade(k.suit, light), seed, 0.10)  # noqa: E731
    skin, strap = cloth(shade(SKIN, 1.05), 5, 0.02), sewn(cloth(black, 6, 0.03), around=line(shade(glint, 0.6), (0, 0.1), (8, 0.1), w=0.07))
    head = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, director), Box("head", -3, -8.4, -3, 6, 1, 6, cloth(shade(SKIN, 1.1), 5, 0.02)),
        Box("head", -0.5, -5, -4.05, 1, 2, 1, skin, rot=(-10, 0, 0)), *pair("head", -3.95, -4.9, -0.6, 0.5, 2, 1.5, cloth(shade(SKIN, 0.92), 6, 0.03)),
        # The patch, swollen in the middle, and its strap all around.
        Box("head", 0.55, -5.4, -3.95, 2.5, 2.5, 0.5, sewn(cloth(black, 7, 0.04), front=line(glint, (0.2, 0.15), (2.3, 0.15), w=0.09) + line(shade(glint, 0.5), (0.2, 2.3), (2.3, 2.3), w=0.09))), Box("head", 1.05, -4.9, -4.15, 1.5, 1.5, 0.5, cloth(shade(black, 1.7), 8, 0.04)),
        Box("head", -3.75, -6.4, -3.8, 5, 0.5, 0.5, strap, rot=(0, 0, 22)), Box("head", 2.7, -5.1, -3.75, 1, 0.5, 0.5, strap),
        Box("head", 3.3, -5.3, -3.6, 0.5, 0.5, 7, strap, rot=(5, 0, 0)), Box("head", -3.8, -7.2, -3.6, 0.5, 0.5, 7, strap, rot=(-10, 0, 0)), Box("head", -3.6, -6.0, 3.25, 7.5, 0.5, 0.5, strap, rot=(0, 0, 2)),
        # The goatee.
        Box("head", -1.5, -1.25, -3.85, 3, 1.5, 0.5, cloth(hexc("#2A2422"), 9, 0.12)), Box("head", -1.5, -2.5, -3.75, 3, 0.5, 0.5, cloth(hexc("#2A2422"), 10, 0.12)),
    ]
    wool = hexc("#2B2E36")
    ribs = [t for x in range(1, 8) for t in line(shade(wool, 0.66), (x, 0), (x, 12), w=0.1)]
    torso, legs = long_coat(k, sewn(cloth(wool, 192, 0.03), front=ribs), sewn(cloth(hexc("#20232B"), 193, 0.05), around=line(black, (2, 0), (2, 6))), hexc("#262A34"), 10.5, 3, 1.9)
    flap = sewn(leather(194), front=line(glint, (2.35, 0), (2.35, 12), w=0.12) + line(d, (0.4, 6.6), (2, 6.2)))
    lapel = sewn(leather(195, 1.25), front=line(glint, (2.85, 0), (2.3, 6), w=0.12) + line(d, (0.2, 2.2), (1.6, 2.7), w=0.13) + line(glint, (0.2, 2.45), (1.5, 2.95), w=0.07))
    high = sewn(leather(196, 1.15), around=line(glint, (0, 0.2), (7, 0.2), w=0.11))
    harness = sewn(cloth(hexc("#3A2A20"), 197, 0.05), front=line(hexc("#1E1510"), (0.12, 0), (0.12, 9), w=0.07) + line(hexc("#1E1510"), (0.88, 0), (0.88, 9), w=0.07))
    torso += [
        Box("body", -2.5, -1.3, -2.8, 5, 2, 5, sewn(cloth(wool, 198, 0.03), around=[t for y in (0.6, 1.2) for t in line(shade(wool, 0.6), (0, y), (5, y), w=0.1)])),
        # The holster under his left arm, and what holds it.
        *pair("body", -2.4, 0.2, -2.6, 1, 6, 0.5, harness, rot=(0, 0, 6)), Box("body", 1, 4.4, -2.85, 1.5, 2.5, 0.5, sewn(harness, front=line(hexc("#1E1510"), (0, 0.8), (1.5, 0.8), w=0.09))), Box("body", 0.7, 3.9, -2.95, 1, 1, 0.5, panel(shade(steel, 0.45))),
        Box("body", -2, 8.7, -2.45, 4, 1.5, 0.5, sewn(k.k, front=line(glint, (0, 0.2), (4, 0.2), w=0.08) + line(glint, (0, 1.3), (4, 1.3), w=0.08))), Box("body", -0.75, 8.6, -2.7, 1.5, 1.5, 0.5, panel(steel, front=[rect(k.dz, 0.4, 0.4, 1.1, 1.1)])),
        *pair("body", -4.25, 0.2, -2.8, 2.5, 11.5, 0.5, flap), *pair("body", -4.1, -0.4, -3.15, 3, 6, 0.5, lapel, rot=(-3, 0, -9)),
        # The belt of the coat hangs untied, its buckle at the end.
        Box("body", -4.4, 7.4, -3.1, 2.5, 1, 0.5, sewn(leather(199, 1.2), front=line(glint, (0, 0.12), (2.5, 0.12), w=0.08))), Box("body", 1.9, 7.4, -3.1, 2.5, 1, 0.5, sewn(leather(199, 1.2), front=line(glint, (0, 0.12), (2.5, 0.12), w=0.08))),
        Box("body", 1.7, 7.7, -3.3, 1, 4, 0.5, sewn(leather(200, 1.2), front=line(glint, (0.12, 0), (0.12, 4), w=0.08)), rot=(0, 0, 7)), Box("body", 1.4, 11, -3.45, 1.5, 1, 0.5, panel(shade(steel, 0.8), front=[rect(black, 0.4, 0.3, 1.1, 0.7)]), rot=(0, 0, 7)),
        Box("body", -4.5, 7.4, 2.15, 9, 1, 0.5, sewn(leather(201, 1.2), back=line(glint, (0, 0.12), (9, 0.12), w=0.08) + [("disc", steel, x, 0.5, 0.22) for x in (2, 7)])), *pair("body", -4.75, 7.4, -2.6, 0.5, 1, 5, sewn(leather(202, 1.2), sides=line(glint, (0, 0.12), (5, 0.12), w=0.08))),
        *pair("body", -4.15, -1.5, -2.6, 0.5, 2.5, 6.5, high, rot=(0, 0, -7)), Box("body", -4, -1.55, 3.6, 8, 2.5, 0.5, high, rot=(-7, 0, 0)), Box("body", -4, -0.25, 1.9, 8, 1, 2, sewn(k.s), rot=(12, 0, 0)),
        Box("body", -4, 0.9, 2.25, 8, 2.5, 0.5, sewn(leather(203, 1.12), back=line(glint, (0, 2.35), (8, 2.35), w=0.09))),
    ]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(leather(204), around=[*k.glove(), *line(d, (0, 2.8), (4, 3.2), w=0.12), *line(glint, (0, 3.1), (4, 3.5), w=0.07), *line(d, (0, 4.5), (4, 4.3), w=0.12), *line(glint, (0, 4.8), (4, 4.6), w=0.07)], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.32),
        Box("arm", -3.6, -2.55, -2.45, 4.5, 1.5, 5, sewn(leather(205, 1.2), around=line(glint, (0, 1.3), (5, 1.3), w=0.09)), rot=(0, 0, -7)),
        Box("arm", -3.75, -1.6, -1, 0.5, 1, 2, sewn(leather(206, 1.3), right=line(glint, (0, 0.12), (2, 0.12), w=0.08) + [("disc", steel, 1, 0.55, 0.2)])),
        Box("arm", -3.5, 6, -2.5, 5, 2.5, 5, sewn(leather(207, 1.1), around=line(glint, (0, 0.2), (5, 0.2), w=0.1), right=line(glint, (3.4, 0.6), (3.4, 2.4), w=0.08) + [("disc", steel, 3.9, 1.2, 0.2)])),
        Box("arm", -3.45, 8.5, -2.45, 5, 0.5, 5, sewn(k.l, around=line(k.edge, (0, 0.4), (5, 0.4), w=0.08)), grow=0.05),
        Box("arm", -3.7, 9.3, -1.5, 0.5, 0.5, 3, cloth(shade(k.hide, 1.9), 208, 0.03)),
    ]
    return torso + arms + legs + k.boots(6, 0.08), head


ROGERS = Face("#E2B596", "#B08A52", "#4F7FA6", "crop", temples="#9C7842")
ROGERS.old = False


def rogers():
    """Steve Rogers in the dark suit he wears on a mission, without its helmet: nobody takes him for a player in the costume of the shield."""
    kept = dict(g.PAL["captain_suit"])
    g.PAL["captain_suit"].update(blue="#2B3A55", red="#6E7A8C", white="#D5DBE3", leather="#4A3426")
    try:
        slots = g.captain_america()
    finally:
        g.PAL["captain_suit"].clear()
        g.PAL["captain_suit"].update(kept)
    navy, light = hexc("#2B3A55"), hexc("#52658A")
    collar = sewn(cloth(shade(navy, 1.1), 221, 0.05), around=line(light, (0, 0.2), (7, 0.2), w=0.09))
    body = [b for slot in ("chest", "legs", "feet") for b in slots[slot]]
    body += [*pair("body", -3.2, -1.1, -2.7, 0.5, 1.5, 5.5, collar, rot=(0, 0, -6)), Box("body", -3, -1.1, 2.6, 6, 1.5, 0.5, collar, rot=(-6, 0, 0))]
    return body, head_of(ROGERS, wired=False)


CLINT = Face("#DFAF8E", "#6B4A2E", "#6E7F86", "crop", temples="#5E4128")
CLINT.old = False


def barton():
    """Clint Barton, as on a mission: a dark suit without sleeves, purple where it is sewn, a guard on the arm that holds the bow, and his quiver."""
    import gen_hawkeye
    k = Kit("#25242E", "#1B1A22", "#15141B", "#8D97A5", 231)
    purple, d, skin = hexc("#6C38A3"), k.ds, cloth(CLINT.skin, 232, 0.03)
    k.worn = light = shade(purple, 1.45)
    hide = cloth(hexc("#2F2A35"), 233, 0.06)
    pad = sewn(cloth(hexc("#34323F"), 234, 0.05), front=line(light, (0, 0.2), (3.5, 0.2), w=0.1) + line(d, (0.4, 2.6), (3.4, 3.1)))
    body = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(k.s, front=[rect(purple, 3.6, 0, 4.4, 12), *line(d, (1.8, 0), (2.2, 12)), *line(d, (6.2, 0), (5.8, 12))], back=line(d, (4, 0), (4, 12)) + line(light, (1.2, 0), (2, 12), w=0.12) + line(light, (6.8, 0), (6, 12), w=0.12),
                                              sides=[rect(purple, 1.4, 0, 2.6, 12), *line(d, (1.4, 0), (1.4, 12)), *line(d, (2.6, 0), (2.6, 12))]), grow=0.3),
        Box("body", -3, -1.1, -2.7, 6, 1.5, 5.5, sewn(k.s, around=line(light, (0, 0.2), (6, 0.2), w=0.1), front=[rect(CLINT.skin, 2.5, 0, 3.5, 1.5)])),
        *pair("body", -3.7, 0.7, -2.8, 3.5, 4, 0.5, pad, rot=(3, 4, 0)), *pair("body", -4.35, 0.1, -2.5, 1.5, 1.5, 5, sewn(hide, around=line(light, (0, 0.3), (5, 0.3), w=0.1))),
        Box("body", -4.5, 9.3, -2.5, 9, 1.5, 5, sewn(hide, around=line(shade(WEB, 2.4), (0, 0.15), (9, 0.15), w=0.08) + line(shade(WEB, 2.4), (0, 1.35), (9, 1.35), w=0.08)), grow=0.04),
        Box("body", -1.25, 9.1, -3, 2.5, 2, 0.5, panel(STEEL, front=[rect(purple, 0.5, 0.5, 2, 1.5)])), *pair("body", -4.6, 9.2, -1.5, 1, 2.5, 3, sewn(hide, sides=line(light, (0, 0.9), (3, 0.9), w=0.08))),
    ]
    tattoo = [*line(shade(CLINT.skin, 0.55), (0.6, 2.6), (1.6, 3.4), (2.6, 2.6), (3.4, 3.4), w=0.3)]
    grip = [rect(k.hide, 0, 9, 4, 12), *line(k.dl, (0, 9.1), (4, 9.1))]
    arm = lambda marks: sewn(skin, right=marks + grip, front=[*line(shade(CLINT.skin, 0.78), (0.4, 4.4), (3.6, 4.6), w=0.14), *grip], back=grip, left=grip, bottom=[rect(k.hide, 0, 0, 4, 4)])  # noqa: E731
    guard = sewn(hide, around=line(light, (0, 0.3), (5, 0.3), w=0.1) + line(light, (0, 3.2), (5, 3.2), w=0.1), right=[t for y in (1.1, 1.8, 2.5) for t in line(STEEL, (1, y), (4, y), w=0.12)])
    arms = [Box("right_arm", -3, -2, -2, 4, 12, 4, arm([])), Box("left_arm", -3, -2, -2, 4, 12, 4, arm(tattoo)), Box("arm", -3.4, -2.4, -2.5, 3.5, 1.5, 5, sewn(hide, around=line(light, (0, 1.2), (5, 1.2), w=0.1)), rot=(0, 0, -6)),
            Box("left_arm", -3.5, 4.4, -2.5, 5, 3.5, 5, guard), Box("right_arm", -3.5, 6, -2.5, 5, 1.5, 5, sewn(hide, around=line(light, (0, 0.2), (5, 0.2), w=0.1)))]
    legs = [Box("leg", -2, 0, -2, 4, 12, 4, sewn(k.s, right=[rect(purple, 1.5, 0, 2.5, 6.5), *line(d, (1.5, 0), (1.5, 6.5)), *line(d, (2.5, 0), (2.5, 6.5))], front=line(d, (0, 2), (4, 2.4)) + line(d, (0, 3.4), (4, 3.6))), grow=0.24),
            Box("leg", -1.75, 4, -2.8, 3.5, 2.5, 1, panel(hexc("#3A3846"), front=line(seam(PLATE), (0.5, 0.7), (1.75, 1.3), (3, 0.7)))), *k.boots(6.5, 0.08)[:-2],
            Box("right_leg", -2.9, 1, -1.5, 0.5, 3, 3, sewn(hide, right=line(light, (0, 0.8), (3, 0.8), w=0.08)))]
    return body + arms + legs + gen_hawkeye.quiver("body"), head_of(CLINT, wired=False)


BODIES = {"clint_barton": barton, "captain_rogers": rogers, "shield_agent": agent, "enthralled_agent": enthralled, "captive_agent": captive, "shield_senior_agent": senior, "nick_fury": fury}


def parts_of(boxes):
    """Those of one side alone join the others of that limb; the loader takes a left limb of its own when there is one."""
    parts = {}
    for b in boxes:
        if not b.part.startswith("left_"):
            parts.setdefault(b.part.removeprefix("right_"), []).append(b.to_json())
    for limb in ("arm", "leg"):
        if any(b.part in (f"right_{limb}", f"left_{limb}") for b in boxes):
            parts[f"left_{limb}"] = [b.to_json() for b in boxes if b.part in (limb, f"left_{limb}")]
    return parts


def turned(boxes):
    import preview_suits as view
    points, shades = view.cloud(boxes)
    return np.concatenate([view.view(points, shades, yaw) for yaw in (0, 40, -40, 90, 180)], 1)


def main():
    g.GLOWING.update(GLOWS)
    OUT.mkdir(parents=True, exist_ok=True)
    rows = []
    for name, make in BODIES.items():
        body, heads = make()
        alone = isinstance(heads[0], Box)
        if alone:
            body, heads = body + heads, []
        boxes = body + [b for head in heads for b in head]
        height = g.pack(boxes)
        g.paint_boxes(name, boxes)
        res = g.PX * g.SCALE
        art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
        for b in boxes:
            for side, area in b.faces().items():
                u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[side]
                art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
        save(art, OUT / f"{name}.png")
        glow = np.where(np.any([(art == c).all(-1) for c in GLOWS], 0)[..., None], art, 0).astype(np.uint8)
        if glow.any():
            save(glow, OUT / f"{name}_glow.png")
        slots = {"all": parts_of(body), **{f"face_{i}": parts_of(head) for i, head in enumerate(heads)}}
        (g.ASSETS / "suit_models" / f"{name}.json").write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "slots": slots}, indent=1) + "\n", encoding="utf-8", newline="\n")
        rows += [turned(body + head) for head in (heads if name == "shield_agent" else heads[:2] or [[]])]
        print(name, len(boxes), "boxes, atlas", g.ATLAS_W, "x", height)
    hydra = officer()["all"]
    g.paint_boxes("hydra_officer", hydra)
    rows.append(turned(hydra))
    (g.ROOT / "build").mkdir(exist_ok=True)
    Image.fromarray(np.concatenate(rows)).save(g.ROOT / "build" / "shield.png")


if __name__ == "__main__":
    main()
