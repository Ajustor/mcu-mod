"""HYDRA's soldiers, the Red Skull, Baron Strucker and Baron Zemo, made like the suits (gen_suit_models.py): leather over cloth, steel over leather, blue light in the glass.

Outputs: suit_models/<shape>.json (slot "all") and textures/entity/hydra/<shape>.png with <shape>_glow.png.
Usage: python tools/hydra_bodies.py            -> build/hydra.png too, all of them from four sides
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
from gen_suit_models import Box, cloth, hexc, pair, panel, rect, seam, sewn, shade  # noqa: E402
from suit_finish import fine  # noqa: E402

BLUE, AMBER = hexc("#7FD4FF"), hexc("#FF7A4A")          # what shines: the cells of the Tesseract, the visor of the heavy ones
RED, BONE, BLACK = hexc("#B3202A"), hexc("#D9D2C4"), hexc("#121316")
OUT = g.ASSETS / "textures" / "entity" / "hydra"


def line(colour, *points, w=0.1):
    return [("line", colour, *a, *b, w) for a, b in zip(points, points[1:])]


def ring(colour, x, y, r, w=0.1, n=14):
    at = [(x + r * math.cos(2 * math.pi * k / n), y + r * math.sin(2 * math.pi * k / n)) for k in range(n + 1)]
    return line(colour, *at, w=w)


def emblem(face, back=BLACK, ink=RED):
    """A skull over six arms that curl, in a ring."""
    @fine
    def paint(at, x, y, w, h):
        if at != face:
            return shade(back, 0.8)
        u, v = ((x + 0.5) / w - 0.5) * 2, ((y + 0.5) / h - 0.5) * 2
        r = math.hypot(u, v)
        if r > 1.02:
            return None
        if r > 0.84:
            return ink
        m = abs(u)
        if m < 0.30 and -0.62 < v < 0.02:
            return back if 0.06 < m < 0.22 and -0.34 < v < -0.14 else ink
        if m < 0.18 and 0.0 <= v < 0.16:
            return ink
        for reach, low in ((0.62, -0.02), (0.52, 0.34), (0.24, 0.66)):
            if abs(math.hypot(m - reach * 0.55, (v - low + 0.12) * 1.3) - reach * 0.42) < 0.085 and v > low - 0.16:
                return ink
        return back
    return paint


def features(skin, hair, eyes, brow, scar=False):
    """28 x 32: a hard face, shaven, the hair cropped at the temples."""
    @fine
    def paint(side, x, y, w, h):
        if side != "front":
            crop = side in ("right", "left") and (y < 13 or y < 18 and (x < 10 if side == "right" else x > w - 11))
            return shade(hair, 0.85 + 0.12 * ((x + y) % 3 == 0)) if side in ("top", "back") and y < 24 or crop else shade(skin, 0.9 if side != "bottom" else 0.7)
        a, m = x - 13.5, abs(x - 13.5)
        eye = 15.0 - 0.06 * (m - 6)
        if y < 5 + (2 if m > 11.5 else 0):
            return hair
        if 3.6 < m < 9 and abs(y - eye) < 1.4 - (0.6 if m < 4.4 or m > 8 else 0):
            return hexc("#16181C") if 5.6 < m < 6.9 and abs(y - eye) < 0.8 else eyes if 4.9 < m < 7.6 else hexc("#ECE8E2")
        if 2.6 < m < 10 and abs(y - 11.6 + max(0, 6 - m) * -0.3) < 1.0:
            return brow
        if scar and abs(a - 8.6 - (y - 15) * -0.12) < 0.7 and 8 < y < 23 and not 13 < y < 17:
            return shade(skin, 0.70)
        if ((m - 6.3) / 4.6) ** 2 + ((y - 15.4) / 3.2) ** 2 < 1:
            return shade(skin, 0.78)
        if abs(y - 21) < 0.7 and 0.9 < m < 2.8:
            return shade(skin, 0.6)
        if 1.0 < m < 2.0 and 12.5 < y < 20.8:
            return shade(skin, 0.82 if a > 0 else 1.08)
        if abs(y - 25.2) < 0.7 and m < 4.6:
            return shade(skin, 0.5)
        if abs(y - 26.8) < 0.7 and m < 2.6:
            return shade(skin, 0.84)
        if 6.8 < m and y > 18 and abs(m - 13 + (y - 18) * 0.5) < 1.5 or m > 13.2 - max(0, y - 25) * 0.9:
            return shade(skin, 0.78)
        return shade(skin, 1.05 if y < 11 or m < 1 else 0.98)
    return paint


def skull(side, x, y, w, h):
    """28 x 32: red skin with nothing under it but bone."""
    red, dark, deep, pale = hexc("#B4242B"), hexc("#7C151C"), hexc("#23060A"), hexc("#D64A47")
    if side != "front":
        if side in ("right", "left"):
            f = x if side == "left" else w - 1 - x                       # from the face backwards
            if ((f - 9) / 5) ** 2 + ((y - 11.5) / 4) ** 2 < 1 or f < 10 and abs(y - 22 + f * 0.25) < 1.6:
                return dark                                              # the temple, and under the cheekbone
            if f < 12 and abs(y - 18.5 + f * 0.2) < 1.2:
                return pale
        return shade(red, 0.92 if side != "bottom" else 0.6)
    m = abs(x - 13.5)
    if ((m - 6.3) / 1.5) ** 2 + ((y - 14.8) / 1.0) ** 2 < 1:
        return hexc("#1A1012") if m > 6.1 and m < 6.9 else hexc("#F1E3B6")
    if ((m - 6.4) / 4.4) ** 2 + ((y - 14.4) / 3.8) ** 2 < 1:
        return deep
    if ((m - 6.4) / 5.5) ** 2 + ((y - 14.2) / 4.9) ** 2 < 1:
        return pale if y < 10.6 else dark
    if m < 0.6 + (y - 17) * 0.55 and 17 < y < 21.6 and m > 0.4 - (21.6 - y) * 0.1:
        return deep                                                      # no nose
    if m < 5.6 and abs(y - 25.6) < 1.7:
        return deep if abs(y - 25.6) < 0.5 else hexc("#E3C9A8") if int(m + 0.5) % 2 else shade(hexc("#E3C9A8"), 0.72)
    if m < 6.4 and abs(y - 25.6) < 2.6:
        return dark
    if m > 7.4 and abs(y - 19.6 + (m - 8) * 0.25) < 1.3:
        return pale                                                      # cheekbones
    if m > 6.6 and 21 < y < 29 and m > 7.4 + abs(y - 24.6) * 0.5:
        return dark
    if m > 13 - max(0, y - 25) * 0.9:
        return dark
    if y < 9 and (abs(m - 3 - y * 0.35) < 0.6 or m < 0.7 and y > 5):
        return shade(red, 0.84)
    return shade(red, 1.10 if y < 8 and m < 8 else 1.0)


skull.fine = True


def goggles(steel, hide):
    """28 x 28: two round glasses that shine, sunk in rubber."""
    @fine
    def paint(side, x, y, w, h):
        if side != "front":
            return shade(hide, 0.8)
        m = abs(x - 13.5)
        d = math.hypot(m - 6.4, y - 11.4)
        if d < 3.1:
            return shade(BLUE, 1.35) if math.hypot(m - 5.4, y - 10.2) < 0.9 else BLUE
        if d < 3.9:
            return shade(BLUE, 0.35)
        if d < 5.4:
            return shade(steel, 1.15 if y < 11 else 0.8)
        if m < 2.4 and abs(y - 11) < 1.1:
            return steel
        if y > 17 and (y - 17) % 4 == 3:
            return shade(hide, 0.6)
        return shade(hide, 1.05 - 0.02 * m)
    return paint


def slit(steel):
    """28 x 32: a wall of steel, one line of light."""
    d = seam(steel)

    @fine
    def paint(side, x, y, w, h):
        if side != "front":
            return shade(steel, 0.8)
        m = abs(x - 13.5)
        if m < 9.6 and abs(y - 12.6 - m * 0.10) < 1.1:
            return AMBER
        if m < 11 and abs(y - 12.6 - m * 0.10) < 2.8:
            return BLACK
        if abs(m - 5.2 - (y - 16) * 0.12) < 0.5 and y > 16 or abs(y - 8.2 + m * 0.15) < 0.5:
            return d
        if y > 19 and m < 4 and (y - 19) % 3 == 0 or 7.5 < m < 11 and 19 < y < 27 and (y + int(m)) % 3 == 0:
            return BLACK
        if m > 11.6 and y % 8 == 4:
            return shade(steel, 1.5)
        return shade(steel, 1.12 if y < 8 else 1.0)
    paint.metal = True
    return paint


class Kit:
    """The materials of one of them, and the pieces they all wear."""

    def __init__(self, suit, hide, strap, steel, seed):
        self.suit, self.hide, self.strap, self.steel = (hexc(c) for c in (suit, hide, strap, steel))
        self.s, self.l, self.k = cloth(self.suit, seed, 0.07), cloth(self.hide, seed + 1, 0.05), cloth(self.strap, seed + 2, 0.04)
        self.ds, self.dl, self.dk, self.dz = seam(self.suit), seam(self.hide), seam(self.strap), seam(self.steel)
        self.edge, self.worn = shade(self.hide, 1.9), shade(self.suit, 1.45)

    def buckle(self):
        return panel(self.steel, front=[rect(self.dz, 0.4, 0.4, 1.1, 0.7)])

    def pouch(self, w=2, h=2):
        return sewn(self.k, front=line(self.dk, (0, h * 0.45), (w, h * 0.45)) + [("disc", self.steel, w / 2, h * 0.45, 0.2)], top=line(self.dk, (0, 0.4), (w, 0.4)))

    def boots(self, top=6.4, lip=0):
        l, dl, e = self.l, self.dl, self.edge
        return [
            Box("leg", -2, top, -2, 4, 11.5 - top if (11.5 - top) * 2 % 1 == 0 else 5, 4, sewn(l, around=line(dl, (0, 0.5), (4, 0.5)) + line(dl, (0, 3), (4, 3.3))), grow=(0.42, 0.3, 0.42)),
            Box("leg", -2.5, top - 0.6, -2.5, 5, 1, 5, sewn(l, around=line(e, (0, 0.15), (5, 0.15), w=0.08))),
            Box("leg", -1, top + 0.6, -2.85, 2, 3.5, 0.5, sewn(l, front=[s for k in range(4) for s in line(e, (0.2, 0.4 + k * 0.8), (1.8, 0.8 + k * 0.8), w=0.09)])),
            Box("leg", -2, 10.2, -3.4, 4, 1.5, 1.5, sewn(l, front=line(e, (0, 0.5), (4, 0.5), w=0.08)), grow=(0.3, 0, 0)),
            Box("leg", -2.5, 11.4, -3.4 - lip, 5, 0.5, 6, cloth(BLACK, 5, 0.02)),
            Box("leg", -2.5, 8.8, -2.55, 5, 0.5, 5, self.k, grow=0.06), Box("leg", -2.95, 8.5, -0.5, 0.5, 1, 1, panel(self.steel)),
        ]

    def belt(self, y=9.4):
        plain = sewn(self.k, around=line(self.dk, (0, 0.15), (9, 0.15), w=0.08) + line(self.dk, (0, 1.35), (9, 1.35), w=0.08))
        return [Box("body", -4.5, y, -2.5, 9, 1.5, 5, plain, grow=0.04),
                Box("body", -1.25, y - 0.25, -2.95, 2.5, 2, 0.5, panel(self.steel, front=[rect(self.dz, 0.3, 0.3, 2.2, 1.7), ("disc", RED, 1.25, 1, 0.6), ("disc", BLACK, 1.25, 1, 0.25)]))]

    def glove(self):
        """Down from the middle of the forearm."""
        return [rect(self.hide, 0, 8.4, 4, 12), *line(self.dl, (0, 8.5), (4, 8.5)), *line(self.dl, (0, 10.3), (4, 10.3))]


def cell(steel, w, h, tubes):
    """A block of steel with glass in it, full of blue."""
    d, marks = seam(steel), []
    for x in tubes:
        marks += [rect(BLACK, x - 0.55, 0.8, x + 0.55, h - 0.8), rect(shade(BLUE, 0.6), x - 0.35, 1, x + 0.35, h - 1), ("line", BLUE, x, 1.4, x, h - 1.4, 0.2)]
        marks += [("line", steel, x - 0.5, h / 2, x + 0.5, h / 2, 0.12)]
    return panel(steel, back=marks + line(d, (0, 0.4), (w, 0.4)) + line(d, (0, h - 0.4), (w, h - 0.4)), sides=line(d, (0, h / 2), (3, h / 2)))


# ---------------------------------------------------------------------------------------------------------------- the three soldiers
def rifleman():
    k = Kit("#343A44", "#1E2025", "#5A4632", "#6E7782", 41)
    s, l, st, steel, dz, ds = k.s, k.l, k.k, k.steel, k.dz, k.ds
    dome = shade(steel, 0.62)
    dd = seam(dome)
    p = panel(dome)

    head = [
        Box("head", -3.5, -7.5, -3.3, 7, 7.5, 6.5, cloth(BLACK, 3, 0.05)),
        Box("head", -3.5, -7, -4, 7, 7, 1, goggles(steel, k.hide)),
        # The helmet: a dome of steel, its rim turned out over the eyes and the neck.
        Box("head", -4.5, -8.7, -4.4, 9, 3, 9, panel(dome, front=line(dd, (0, 2.4), (9, 2.4)) + [("disc", steel, 1, 1.4, 0.3), ("disc", steel, 8, 1.4, 0.3)], sides=line(dd, (0, 2.4), (9, 2.4)) + [("disc", steel, 4.5, 1.2, 0.35)], back=line(dd, (0, 2.4), (9, 2.4)))),
        Box("head", -4, -9.4, -3.8, 8, 1, 8, panel(dome, top=line(dd, (4, 0), (4, 8)))), Box("head", -2.5, -9.9, -2.8, 5, 1, 6, p),
        Box("head", -4.5, -6.6, -5.4, 9, 0.5, 1.5, panel(shade(dome, 1.2)), rot=(14, 0, 0)),
        Box("head", -4.5, -6, 3.5, 9, 3.5, 1, panel(dome, back=line(dd, (0, 1.2), (9, 1.2)) + line(dd, (0, 2.8), (9, 2.8))), rot=(14, 0, 0)),
        Box("head", -1, -8.8, -4.85, 2, 2, 0.5, emblem("front", shade(BLACK, 1.2))),
        # What he breathes through.
        Box("head", -1.5, -3.2, -5.1, 3, 2.5, 1.5, panel(shade(k.hide, 1.5), front=[rect(BLACK, 0.4, 0.5, 2.6, 2)] + [("line", steel, 0.4, y, 2.6, y, 0.12) for y in (0.8, 1.25, 1.7)])),
    ]
    head += pair("head", -5, -6.4, -3.6, 1, 3.5, 7.5, panel(dome, sides=line(dd, (0, 0.8), (7.5, 0.8))), rot=(0, 0, 6))
    head += pair("head", -5.4, -4.6, -1.2, 1, 2.5, 2.5, panel(steel, sides=ring(dz, 1.25, 1.25, 0.9) + [("disc", dz, 1.25, 1.25, 0.35)]))
    head += pair("head", -3.7, -2.9, -4.8, 1.5, 2, 1.5, panel(steel, front=ring(dz, 0.75, 1, 0.5), sides=line(dz, (0, 0.6), (1.5, 0.6)) + line(dz, (0, 1.4), (1.5, 1.4))), rot=(0, 32, 0))

    flap = [("poly", shade(k.hide, 1.35), [(2.3, 0), (6.6, 0), (6.1, 9.4), (2.8, 9.4)]), *line(k.edge, (2.3, 0), (2.8, 9.4)), *line(k.edge, (6.6, 0), (6.1, 9.4))]
    flap += [("disc", steel, x, y, 0.26) for y in (1.4, 3.4, 5.4, 7.4) for x in (3.2, 5.8)]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(s, front=flap, back=line(ds, (4, 0), (4, 12)) + line(ds, (1.6, 0), (2.1, 12)) + line(ds, (6.4, 0), (5.9, 12)), sides=line(ds, (2, 0), (2, 12))), grow=0.34),
        Box("body", -3, -1.2, -2.6, 6, 1.5, 5.5, sewn(l, around=line(k.edge, (0, 0.2), (6, 0.2), w=0.08))),
        *k.belt(),
        # Straps, and the clasp they meet in.
        *pair("body", -3.7, -0.2, -2.8, 1, 9.5, 0.5, sewn(st, front=line(k.dk, (0.12, 0), (0.12, 9.5), w=0.07) + line(k.dk, (0.88, 0), (0.88, 9.5), w=0.07)), rot=(0, 0, -6)),
        Box("body", -4.4, 3.9, -2.85, 9, 1, 0.5, st), Box("body", -1.5, 3, -3.2, 3, 3, 0.5, emblem("front")),
        *pair("body", -3.85, 1.6, -3.1, 1, 1, 0.5, k.buckle()),
        *pair("body", -4.3, 6.4, -3.4, 2, 2.5, 1, k.pouch(2, 2.5)), *pair("body", -2.3, 9.2, -3.2, 1, 2, 0.5, k.pouch(1, 2)),
        *pair("body", -4.95, 9.2, -1.6, 1, 2.5, 3, k.pouch(1, 2.5)),
        *pair("body", -4.6, -0.6, -2.5, 2, 1, 5, sewn(l, top=line(k.edge, (0.3, 0), (0.3, 5), w=0.08))),
        # The cell on his back feeds the rifle.
        Box("body", -3, 1, 2.3, 6, 7, 1.5, cell(shade(steel, 0.75), 6, 7, (1.4, 3, 4.6))), Box("body", -3.5, 0.4, 2.2, 7, 1, 2, panel(steel)), Box("body", -3.5, 7.6, 2.2, 7, 1, 2, panel(steel)),
        *pair("body", -3.4, -0.9, 1.6, 0.5, 2, 1.5, panel(shade(steel, 0.5)), rot=(-20, 0, 0)),
    ]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(s, around=[*k.glove(), *line(ds, (0, 3), (4, 3.4)), *line(ds, (0, 4.2), (4, 4.4))], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.32),
        Box("arm", -3.6, -2.6, -2.5, 4.5, 2, 5, sewn(l, around=line(k.edge, (0, 1.7), (5, 1.7), w=0.08)), rot=(0, 0, -6)),
        Box("arm", -3.8, -0.3, -1.5, 0.5, 3, 3, emblem("right")),
        Box("arm", -2.5, 3, 2.05, 3, 2, 0.5, sewn(l, back=line(k.edge, (0.4, 1), (2.6, 1), w=0.08))),
        Box("arm", -3.5, 5.6, -2.5, 5, 2.5, 5, sewn(l, around=line(k.edge, (0, 0.2), (5, 0.2), w=0.08) + line(k.edge, (0, 2.3), (5, 2.3), w=0.08))),
        Box("arm", -3.8, 5.4, -1.5, 0.5, 3, 3, panel(steel, right=line(dz, (0.6, 0.3), (0.6, 2.7)) + line(dz, (2.4, 0.3), (2.4, 2.7)))),
        Box("arm", -3.5, 6.6, -2.6, 5, 0.5, 5, st, grow=0.1),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(s, around=line(ds, (2, 0), (2, 6)) + line(ds, (0, 4.4), (4, 4.8))), grow=0.28),
        Box("leg", -2.45, -0.6, -2.85, 4, 3.5, 0.5, sewn(s, front=line(k.edge, (0, 3.2), (4, 3.2), w=0.09)), rot=(-4, 0, 2)),
        Box("leg", -2.4, -0.6, 2.35, 4, 4, 0.5, sewn(s, back=line(k.edge, (0, 3.7), (4, 3.7), w=0.09)), rot=(4, 0, 0)),
        Box("leg", -2.85, -0.6, -2.4, 0.5, 3.5, 5, sewn(s, right=line(k.edge, (0, 3.2), (5, 3.2), w=0.09)), rot=(0, 0, 4)),
        Box("leg", -2.5, 3.4, -2.5, 5, 0.5, 5, st), Box("leg", -3.2, 2.6, -1.25, 1, 2.5, 2.5, k.pouch(1, 2.5)),
        Box("leg", -1.5, 4.6, -2.9, 3, 2, 1, panel(shade(steel, 0.8), front=line(dz, (0.4, 0.5), (1.5, 1.2), (2.6, 0.5)))),
        *k.boots(),
    ]
    return {"all": head + torso + arms + legs}


def heavy():
    k = Kit("#2B2F36", "#1B1C20", "#3E3A36", "#717A86", 61)
    s, l, st, steel, dz, ds = k.s, k.l, k.k, k.steel, k.dz, k.ds
    low = shade(steel, 0.62)
    dw = seam(low)
    q = panel(low)

    head = [
        Box("head", -3.5, -7.5, -3.3, 7, 7.5, 6.5, cloth(BLACK, 3, 0.05)),
        Box("head", -3.5, -7.8, -4.4, 7, 8, 1, slit(steel)),
        Box("head", -4.5, -9, -4, 9, 4, 8.5, panel(steel, sides=line(dz, (0, 2.6), (8.5, 3.2)) + line(dz, (4.4, 0), (4.4, 2.8)), back=line(dz, (4.5, 0), (4.5, 4)), top=line(dz, (2.4, 0), (2.4, 8.5)) + line(dz, (6.6, 0), (6.6, 8.5)))),
        Box("head", -1, -10, -4.4, 2, 1.5, 8.5, panel(low, top=line(dw, (1, 0), (1, 8.5)), front=[("disc", RED, 1, 0.75, 0.5)])),
        Box("head", -4, -5.4, 3.2, 8, 5, 1.5, panel(low, back=[s_ for y in (1.2, 2.4, 3.6) for s_ in line(dw, (0, y), (8, y))])),
        Box("head", -4, -8.4, -4.9, 8, 1, 1, panel(steel), rot=(10, 0, 0)),
        Box("head", -1.5, -1.4, -5, 3, 1.5, 1.5, panel(low, front=[rect(BLACK, 0.5, 0.4, 2.5, 1.1)])),
    ]
    head += pair("head", -4.9, -5.4, -4.1, 1, 5.5, 7.5, panel(steel, sides=line(dz, (0, 1.4), (4, 1.4), (7.5, 2.4)) + ring(dz, 4.6, 3.4, 1.0) + [("disc", low, 4.6, 3.4, 0.6)]), rot=(0, 0, 3))

    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(s, sides=line(ds, (0, 7), (4, 7)) + line(ds, (0, 8.4), (4, 8.4)), front=[t for y in (7, 8.2) for t in line(ds, (0, y), (8, y))], back=line(ds, (4, 0), (4, 12))), grow=0.36),
        # Gorget, breastplate in two halves, the light between them.
        Box("body", -3.5, -1.6, -3.2, 7, 2, 6.5, panel(low, around=line(dw, (0, 0.5), (7, 0.5)))),
        *pair("body", -4.5, 0.2, -3.7, 4.5, 6, 2, panel(steel, front=line(dz, (0.5, 0.5), (3.4, 0.9), (3.9, 3), (2.6, 5.6)) + line(dz, (0, 3.4), (2.4, 3.8)) + [("disc", shade(steel, 1.4), 0.7, 5.2, 0.22), ("disc", shade(steel, 1.4), 0.7, 1.4, 0.22)], sides=line(dz, (0, 3), (2, 3))), rot=(5, 7, 0)),
        Box("body", -1.5, 1.4, -4.3, 3, 3, 1, panel(low, front=ring(steel, 1.5, 1.5, 1.2, 0.2) + [("disc", BLUE, 1.5, 1.5, 0.75), ("disc", shade(BLUE, 1.35), 1.5, 1.5, 0.3)])),
        *pair("body", -3.9, 6, -3.1, 3.5, 1.5, 1, panel(low, front=line(dw, (0, 0.75), (3.5, 0.75))), rot=(0, 5, 3)),
        *pair("body", -3.6, 7.5, -3, 3.5, 1.5, 1, panel(low, front=line(dw, (0, 0.75), (3.5, 0.75))), rot=(0, 5, 3)),
        *pair("body", -5, 1.2, -2.2, 1, 6.5, 4.5, panel(low, sides=line(dw, (0, 2.2), (4.5, 2.2)) + line(dw, (0, 4.4), (4.5, 4.4)))),
        *k.belt(9.2), *pair("body", -4.4, 9, -3.2, 2, 2.5, 1, k.pouch(2, 2.5)),
        # Two tanks and the pipes that leave them.
        Box("body", -4, 0.4, 2.2, 8, 8, 2, panel(low, back=line(dw, (4, 0), (4, 8)) + line(dw, (0, 7), (8, 7)))),
        *pair("body", -3.9, -0.8, 3.6, 3, 9, 2.5, cell(steel, 3, 9, (1.5,))), *pair("body", -3.4, -1.8, 3.9, 2, 1, 2, panel(low, around=line(dw, (0, 0.5), (2, 0.5)))),
        Box("body", -1, 2, 4, 2, 2, 1, panel(low, back=ring(steel, 1, 1, 0.7) + line(RED, (1, 1), (1.4, 0.6)))),
        *pair("body", -4.6, -1.6, 0.6, 1, 1, 4, panel(shade(steel, 0.45), top=[t for z in (0.8, 1.6, 2.4, 3.2) for t in line(BLACK, (0, z), (1, z))])),
    ]
    big = panel(steel, around=line(dz, (0, 2.6), (6, 2.6)), right=[("disc", shade(steel, 1.4), 0.6, 0.6, 0.22), ("disc", shade(steel, 1.4), 5.4, 0.6, 0.22)], top=line(dz, (1.2, 0), (1.2, 6)))
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(s, around=[*k.glove(), *line(ds, (0, 3.4), (4, 3.4))], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.34),
        Box("arm", -4.4, -3.4, -3, 5.5, 3, 6, big, rot=(0, 0, -10)),
        Box("arm", -4.5, -0.9, -2.75, 2, 2, 5.5, panel(low, around=line(dw, (0, 1.6), (5.5, 1.6))), rot=(0, 0, -5)),
        Box("arm", -4.4, 0.8, -2.5, 1.5, 1.5, 5, panel(low, around=line(dw, (0, 1.1), (5, 1.1)))),
        Box("arm", -4.95, -2.7, -1.5, 0.5, 3, 3, emblem("right"), rot=(0, 0, -10)),
        Box("arm", -3.6, 4.4, -2.6, 5, 4.5, 5, panel(steel, around=line(dz, (0, 0.6), (5, 0.6)) + line(dz, (0, 3.9), (5, 3.9)), right=[rect(BLACK, 1.6, 1.2, 3.4, 3.3), rect(BLUE, 2.2, 1.5, 2.8, 3)]), grow=(0.12, 0, 0.12)),
        Box("arm", -2.5, 2.6, 2.1, 3, 2, 1, q),
        Box("arm", -3.4, 9, -2.5, 0.5, 2, 5, q),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(s, around=line(ds, (0, 5), (4, 5))), grow=0.3),
        Box("leg", -2.4, -0.4, -3.1, 4, 4.5, 1, panel(steel, front=line(dz, (0.4, 0.8), (2, 1.6), (3.6, 0.8)) + line(dz, (0.6, 3.8), (3.4, 3.8))), rot=(-4, 0, 1)),
        Box("leg", -3.1, -0.4, -2.2, 1, 5, 4.5, panel(low, right=line(dw, (0, 1.6), (4.5, 1.6)) + line(dw, (0, 3.2), (4.5, 3.2))), rot=(0, 0, 3)),
        Box("leg", -2.4, -0.4, 2.2, 4, 4, 0.5, sewn(l, back=line(k.edge, (0, 3.7), (4, 3.7), w=0.08)), rot=(4, 0, 0)),
        Box("leg", -1.75, 4.5, -3.2, 3.5, 2.5, 1.5, panel(steel, front=ring(dz, 1.75, 1.25, 0.8))),
        *k.boots(7),
        Box("leg", -2, 7.2, -3, 4, 3.5, 1, panel(steel, front=line(dz, (1.2, 0), (1.4, 3.5)) + line(dz, (2.8, 0), (2.6, 3.5))), grow=(0.1, 0, 0)),
        Box("leg", -2, 10.3, -3.7, 4, 1.5, 2, panel(low, front=line(dw, (0, 0.5), (4, 0.5))), grow=(0.36, 0, 0)),
    ]
    return {"all": head + torso + arms + legs}


def greatcoat(k, lining, tail, lapel):
    """What an officer and his chief share: a long coat open over the legs, its lapels, a wide belt. Returns torso and legs."""
    o, e, d = k.s, k.worn, k.ds
    fold = [t for x in (1.6, 6.4) for t in line(d, (x, 0), (x + (0.4 if x < 4 else -0.4), 12))]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(o, front=line(d, (4.4, 3), (4.4, 12), w=0.12) + line(e, (4.7, 3), (4.7, 12), w=0.08), back=fold + line(d, (4, 5), (4, 12)), sides=line(d, (2, 0), (2, 12))), grow=0.4),
        *pair("body", -3.6, -0.1, -2.95, 2.5, 5, 0.5, sewn(cloth(lapel, 7, 0.05), front=line(e, (2.4, 0), (1.9, 5), w=0.09) + line(seam(lapel), (0, 2.2), (1.2, 2.8), (0.2, 3.4), w=0.09)), rot=(-3, 0, -9)),
        *pair("body", -3.5, -1.4, -2.4, 1, 2, 4.5, sewn(cloth(lapel, 8, 0.05), around=line(e, (0, 0.2), (5, 0.2), w=0.09)), rot=(0, 0, -12)), Box("body", -3, -1.6, 1.6, 6, 2.5, 1, sewn(cloth(lapel, 9, 0.05), back=line(e, (0, 0.2), (6, 0.2), w=0.09)), rot=(-10, 0, 0)),
        *k.belt(7.6), *pair("body", -4.7, -0.6, -2.6, 3, 1, 5, sewn(o, top=line(d, (1.4, 0), (1.4, 5)), around=line(e, (0, 0.8), (5, 0.8), w=0.08)), rot=(0, 0, -7)),
        *pair("body", -4.95, 9.4, -1.8, 0.5, 2, 3.5, sewn(o, sides=line(e, (0, 0.3), (3.5, 0.3), w=0.09))),
        *pair("body", -1.4, 5.4, -2.75, 0.5, 0.5, 0.5, panel(k.steel)), *pair("body", -1.4, 9.8, -2.85, 0.5, 0.5, 0.5, panel(k.steel)), *pair("body", -1.4, 11.2, -2.85, 0.5, 0.5, 0.5, panel(k.steel)),
    ]

    def skirt(wide, open_=False):
        inner = cloth(lining, 21, 0.06)

        @fine
        def paint(face, x, y, w, h):
            if face == ("back" if open_ else "none"):
                return g.run(inner, face, x, y, w, h)
            return g.run(body, face, x, y, w, h)
        body = sewn(cloth(k.suit, 22, 0.12), around=line(e, (0, tail - 0.35), (wide, tail - 0.35), w=0.1) + line(d, (wide * 0.45, 0), (wide * 0.5, tail - 0.8), w=0.1))
        return paint
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(cloth(shade(k.hide, 1.25), 23, 0.05), around=line(k.dl, (2, 0), (2, 6))), grow=0.24),
        Box("leg", -2.8, -0.6, -2.95, 3.5, tail, 0.5, skirt(3.5, True), rot=(-6, 0, 5)),
        Box("leg", -2.95, -0.6, -2.5, 0.5, tail, 5, skirt(5), rot=(0, 0, 5)),
        Box("leg", -2.5, -0.6, 2.4, 4.5, tail + 0.5, 0.5, skirt(4.5), rot=(6, 0, 0)),
        *k.boots(6),
    ]
    return torso, legs


def officer():
    k = Kit("#4C5347", "#1C1C1E", "#2A211B", "#C2C8CE", 81)
    skin, blond, gold = hexc("#D9B092"), hexc("#B89A5E"), hexc("#D8B65A")
    o, d, e, steel = k.s, k.ds, k.worn, k.steel
    head = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, features(skin, blond, hexc("#7FA6C0"), shade(blond, 0.6), scar=True)),
        Box("head", -0.5, -4.9, -4.0, 1, 2, 1, cloth(shade(skin, 1.03), 5, 0.02), rot=(-10, 0, 0)),
        *pair("head", -4, -4.9, -0.6, 0.5, 2, 1.5, cloth(shade(skin, 0.95), 6, 0.03)),
        # The cap: a band, a crown that rises in front, a visor of patent leather.
        Box("head", -4, -8.6, -4, 8, 1.5, 8, sewn(cloth(RED, 9, 0.04), around=line(seam(RED), (0, 1.3), (8, 1.3)) + line(gold, (0, 0.15), (8, 0.15), w=0.08))),
        Box("head", -5, -10, -4.8, 10, 1.5, 10, sewn(o, around=line(e, (0, 0.15), (10, 0.15), w=0.09), top=line(d, (5, 0), (5, 10)) + line(d, (0, 5), (10, 5))), rot=(-9, 0, 0)),
        Box("head", -4, -11.2, -4.9, 8, 1.5, 3, sewn(o, front=line(e, (0, 0.15), (8, 0.15), w=0.09)), rot=(-14, 0, 0)),
        Box("head", -3.5, -7.4, -6.1, 7, 0.5, 2.5, panel(BLACK, top=line(shade(BLACK, 4), (0.6, 0.6), (6.4, 0.6))), rot=(16, 0, 0)),
        Box("head", -3.5, -8.0, -4.4, 7, 0.5, 0.5, panel(gold)),
        Box("head", -1.5, -10.9, -5.45, 3, 3, 0.5, emblem("front", BLACK, hexc("#E6E9EE")), rot=(-10, 0, 0)),
    ]
    torso, legs = greatcoat(k, RED, 9, shade(k.suit, 0.75))
    ribbons = panel(BLACK, front=[rect(c, x, y, x + 0.6, y + 0.4) for (x, y, c) in ((0.1, 0.1, RED), (0.75, 0.1, gold), (1.4, 0.1, hexc("#5B7FA0")), (0.1, 0.55, gold), (0.75, 0.55, BONE), (1.4, 0.55, RED))])
    torso += [
        Box("body", -1.25, -0.3, -2.75, 2.5, 5, 0.5, sewn(cloth(hexc("#D8D4C8"), 12, 0.03), front=[("poly", BLACK, [(0.9, 0), (1.6, 0), (1.8, 4.4), (0.7, 4.4)])])),
        Box("body", 1.7, 3.4, -3.25, 2, 1, 0.5, ribbons), Box("body", 2.2, 4.8, -3.2, 1, 1.5, 0.5, panel(gold, front=[("disc", RED, 0.5, 1, 0.3)])),
        *pair("body", -3.3, -0.6, -3.1, 1, 1, 0.5, panel(RED, front=line(gold, (0.2, 0.5), (0.8, 0.5)))),
        Box("body", -4.3, 3.6, -3.05, 9.5, 1, 0.5, k.k, rot=(0, 0, -42)), Box("body", -4.5, 3.4, 2.35, 9.5, 1, 0.5, k.k, rot=(0, 0, 42)),
        *pair("body", -4.6, -1.05, -1.6, 3, 0.5, 3, panel(gold, top=line(seam(gold), (0, 1.5), (3, 1.5)) + [("disc", RED, 0.8, 1.5, 0.4)]), rot=(0, 0, -7)),
        *pair("body", -4.95, -0.6, -1.75, 0.5, 1.5, 3.5, panel(gold, sides=[t for z in (0.6, 1.2, 1.8, 2.4, 3.0) for t in line(seam(gold), (z, 0), (z, 1.5))])),
        Box("body", 3.4, 8.8, -3, 1.5, 3, 1.5, sewn(k.l, front=line(k.edge, (0, 0.9), (1.5, 0.9), w=0.08))),
    ]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(o, around=[*k.glove(), *line(d, (0, 3), (4, 3.3))], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.32),
        Box("arm", -3.75, -0.1, -1.5, 0.5, 3, 3, emblem("right")),
        Box("arm", -3.5, 6.2, -2.5, 5, 2.5, 5, sewn(o, around=line(e, (0, 0.2), (5, 0.2), w=0.1) + line(gold, (0, 0.8), (5, 0.8), w=0.1))),
        Box("arm", -3.4, 8.4, -2.4, 5, 0.5, 5, k.l, grow=0.1), Box("arm", -3.6, -2.5, -2.4, 4.5, 1.5, 5, o, rot=(0, 0, -6)),
    ]
    return {"all": head + torso + arms + legs}


def red_skull():
    k = Kit("#24252B", "#161619", "#38302A", "#AEB6BF", 91)
    o, d, e, steel = k.s, k.ds, shade(k.suit, 2.3), k.steel
    k.worn = e
    red = hexc("#B4242B")
    bone = cloth(red, 4, 0.03)
    head = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, skull),
        Box("head", -3, -8.6, -2.8, 6, 1, 6, cloth(shade(red, 1.06), 5, 0.03)),
        *pair("head", -3.4, -5.9, -4, 2.5, 0.5, 0.5, cloth(shade(red, 1.2), 6, 0.02), rot=(0, 0, 12)),        # the brow
        *pair("head", -3.7, -3.9, -3.9, 1.5, 1, 1.5, cloth(shade(red, 1.15), 7, 0.02), rot=(0, 14, -10)),      # cheekbones
        Box("head", -2, -0.9, -4, 4, 1, 1, cloth(shade(red, 1.05), 8, 0.02)),
        *pair("head", -3.8, -4.8, -0.4, 0.5, 1.5, 1, bone),
    ]
    torso, legs = greatcoat(k, hexc("#5E141A"), 10.5, shade(k.hide, 1.5))
    torso += [
        Box("body", -1.5, -0.5, -2.75, 3, 5.5, 0.5, sewn(cloth(hexc("#3A3D45"), 12, 0.04), front=line(steel, (1.5, 0.6), (1.5, 5.5), w=0.09) + [("disc", steel, 1.5, y, 0.24) for y in (1, 2.4, 3.8)])),
        Box("body", -2.5, -1.7, -2.5, 5, 1.5, 4.5, sewn(cloth(hexc("#3A3D45"), 13, 0.04), front=[rect(RED, 0.5, 0.4, 1.6, 1.1), rect(RED, 3.4, 0.4, 4.5, 1.1)])),
        Box("body", 1.6, 2.4, -3.35, 2, 2, 0.5, emblem("front")),
        Box("body", -4.4, 3.6, -3.1, 9.5, 1, 0.5, k.k, rot=(0, 0, -42)), Box("body", -4.6, 3.4, 2.4, 9.5, 1, 0.5, k.k, rot=(0, 0, 42)),
        *pair("body", -4.8, -1.1, -1.6, 3, 0.5, 3, panel(steel, top=line(k.dz, (0, 1), (3, 1)) + line(k.dz, (0, 2), (3, 2))), rot=(0, 0, -7)),
        Box("body", 3.3, 8.8, -3, 1.5, 3.5, 1.5, sewn(k.l, front=line(k.edge, (0, 0.9), (1.5, 0.9), w=0.08))),
        # A cell at his belt: what his pistol drinks from.
        Box("body", -4.4, 8.8, -3.1, 1.5, 2.5, 1, panel(shade(steel, 0.6), front=[rect(BLACK, 0.3, 0.4, 1.2, 2.1), rect(BLUE, 0.5, 0.6, 1.0, 1.9)])),
    ]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(o, around=[*k.glove(), *line(d, (0, 3), (4, 3.3)), *line(d, (0, 4.4), (4, 4.6))], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.32),
        Box("arm", -3.6, -2.5, -2.4, 4.5, 1.5, 5, sewn(o, around=line(e, (0, 1.2), (5, 1.2), w=0.08)), rot=(0, 0, -6)),
        Box("arm", -3.75, -0.2, -1.5, 0.5, 3, 3, emblem("right")),
        Box("arm", -3.5, 6, -2.5, 5, 3, 5, sewn(o, around=line(e, (0, 0.2), (5, 0.2), w=0.09) + line(RED, (0, 0.8), (5, 0.8), w=0.1))),
        Box("arm", -3.45, 8.6, -2.45, 5, 1, 5, sewn(k.l, around=line(k.edge, (0, 0.8), (5, 0.8), w=0.08)), grow=0.06),
        Box("arm", -3.8, 7, -0.5, 0.5, 1, 1, panel(steel)),
    ]
    return {"all": head + torso + arms + legs}


def elder(skin):
    """28 x 32: an old man without a hair left, pale, his brow drawn down over his eyes."""
    brow, iris = hexc("#8D857C"), hexc("#8FA3AD")

    @fine
    def paint(side, x, y, w, h):
        if side != "front":
            f = x if side == "left" else w - 1 - x                       # from the face backwards
            if side in ("right", "left") and (((f - 7) / 3.5) ** 2 + ((y - 11) / 3.5) ** 2 < 1 or f < 9 and abs(y - 21 - f * 0.3) < 1.2):
                return shade(skin, 0.87)                                 # the temple, and the hollow of the cheek
            return shade(skin, 0.7 if side == "bottom" else 0.86 if side == "back" and y > 25 and y % 3 == 0 else 0.94)
        a, m = x - 13.5, abs(x - 13.5)
        if 3.8 < m < 8.8 and abs(y - 15.2) < 1.3 - (0.6 if m > 7.8 else 0):
            return hexc("#17181B") if 5.6 < m < 6.9 and abs(y - 15.2) < 0.8 else iris if 4.9 < m < 7.6 else hexc("#E6E3DC")
        if 2.0 < m < 9.8 and abs(y - 10.4 - max(0, 7.4 - m) * 0.42) < 1.0:
            return brow
        if m < 0.8 and 9.5 < y < 13:
            return shade(skin, 0.66)                                     # the frown
        if ((m - 6.3) / 4.8) ** 2 + ((y - 15.4) / 3.6) ** 2 < 1:
            return shade(skin, 0.74)
        if m < 7.5 - (y - 4) * 0.5 and y in (4, 7):
            return shade(skin, 0.86)
        if abs(y - 21) < 0.7 and 0.9 < m < 2.8:
            return shade(skin, 0.58)
        if 1.0 < m < 2.0 and 13 < y < 20.8:
            return shade(skin, 0.80 if a > 0 else 1.06)
        if 20.5 < y < 27 and abs(m - 3.4 - (y - 20.5) * 0.42) < 0.55:
            return shade(skin, 0.70)                                     # from the nose down to the jaw
        if abs(y - 25.2 + m * -0.12) < 0.6 and m < 4.2:
            return hexc("#7A5148")
        if 7.6 < m and 19 < y < 28 and m > 8.6 + abs(y - 22.5) * 0.45 or m > 13.2 - max(0, y - 25) * 0.9:
            return shade(skin, 0.78)
        return shade(skin, 1.06 if y < 9 or m < 1 else 0.98)
    return paint


def monocle(steel):
    """12 x 12: a rim of metal, the glass left open but for the light that crosses it."""
    @fine
    def paint(side, x, y, w, h):
        if side not in ("front", "back"):
            return None
        u, v = x - 5.5, y - 5.5
        r = math.hypot(u, v)
        if 4.6 < r < 5.7:
            return shade(steel, 1.45) if u + v < -5 else steel if u + v < 4 else shade(steel, 0.7)
        return hexc("#F4F8FA") if side == "front" and r < 4.4 and u < 0 and v < 0 and abs(u + v + 5) < 0.6 else None
    return paint


def hood(cotton):
    """28 x 32: a mask drawn tight over the whole head, two openings for the eyes."""
    dark, deep, skin = shade(cotton, 0.62), shade(cotton, 0.42), hexc("#C99F84")

    @fine
    def paint(side, x, y, w, h):
        if side != "front":
            if side in ("right", "left"):
                f = x if side == "left" else w - 1 - x                   # from the face backwards
                if abs(f - 12 - math.sin(y / 32 * math.pi) * 3) < 0.6:
                    return dark                                          # the seam goes over the ear
            if side in ("top", "back") and abs(x - 13.5) < 0.9 or side != "top" and y > 25 and (y - 26) % 3 == 0:
                return dark
            return shade(cotton, 0.6 if side == "bottom" else 0.94)
        m = abs(x - 13.5)
        lid = 13.0 + max(0, 7 - m) * 0.35                                # both openings fall towards the nose: he scowls
        if 3.2 < m < 10 and lid < y < 17.4 - max(0, m - 7.5) * 0.7:
            if 4.9 < m < 7.6 and y > 13.6:
                return hexc("#120E10") if 5.6 < m < 6.9 and 14.4 < y < 16.4 else hexc("#6B4A2C")
            return hexc("#E9E4DC") if 4.0 < m < 8.6 and 13.8 < y < 16.8 else shade(skin, 0.86)
        if 2.2 < m < 11 and lid - 1.3 < y < 18.7 - max(0, m - 7.5) * 0.7:
            return deep                                                  # the hem of the openings
        if m < 0.9 and (y < 11 or y > 27):
            return dark
        if abs(m - 6.5 - (y - 20) * 0.35) < 0.6 and y > 20:
            return dark                                                  # a seam along each cheek
        if 1.6 < m < 2.8 and 15 < y < 21 or abs(y - 21.5) < 0.6 and m < 2.6:
            return shade(cotton, 0.76)
        if abs(y - 25) < 0.7 and m < 4:
            return shade(cotton, 0.66)                                   # the mouth, felt more than seen
        if y > 28 and (y - 29) % 2 == 0:
            return dark
        return shade(cotton, 1.16 if y < 8 and m > 3 or m < 1.6 or 7 < m < 10 and 18.5 < y < 21 else 1.0)
    return paint


def fur(colour, seed):
    """Tufts of a coat of fur that has seen winters, its lower edge ragged."""
    @fine
    def paint(side, x, y, w, h):
        lock = (x + (y // 4) * 2 + seed) % 5
        if side == "bottom" or side != "top" and y >= h - (1 + (x * 7 + seed) % 3):
            return None
        c = shade(colour, 0.88 + 0.22 * g.noise(x // 2, y // 3, seed) - 0.02 * lock)
        if lock == 0 and (y + x * 3) % 7 > 1:
            return shade(c, 0.66)
        return shade(c, 1.2) if lock == 2 and (y * 5 + x) % 9 < 5 else c
    return paint


def long_coat(k, under, trousers, lining, tail, flare, opening):
    """A coat worn open: its front is a hole over the clothes, its skirts hang from the legs. Returns torso and legs."""
    o, d, e = k.s, k.ds, k.worn
    hem = line(e, (4 - opening, 0), (4 - opening, 12), w=0.1) + line(e, (4 + opening, 0), (4 + opening, 12), w=0.1)
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, under, grow=0.14),
        Box("body", -4, 0, -2, 8, 12, 4, sewn(o, front=[*hem, rect(None, 4 - opening, 0, 4 + opening, 12)], sides=line(d, (2, 0), (2, 12)),
                                              back=line(d, (4, 0), (4, 12)) + line(d, (1.6, 0), (2, 12)) + line(d, (6.4, 0), (6, 12))), grow=0.4),
    ]

    def skirt(wide, inside, seed, **vent):
        body = sewn(cloth(k.suit, seed, 0.12), around=line(e, (0, tail - 0.35), (wide, tail - 0.35), w=0.1) + line(d, (wide * 0.45, 0), (wide * 0.5, tail - 0.8), w=0.1), **vent)
        inner = cloth(lining, 21, 0.06)

        @fine
        def paint(face, x, y, w, h):
            return g.run(inner if face == inside else body, face, x, y, w, h)
        return paint
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, trousers, grow=0.24),
        Box("leg", -2.75, -0.6, -2.95, 3, tail, 0.5, skirt(3, "back", 22), rot=(-flare, 0, flare)),
        Box("leg", -2.95, -0.6, -2.5, 0.5, tail, 5, skirt(5, "left", 23), rot=(0, 0, flare)),
        # Each leg carries its half of the back, open in the middle from the waist down.
        Box("leg", -2.65, -0.6, 2.4, 4.5, tail + 0.5, 0.5, skirt(4.5, "front", 24, back=line(d, (0.12, 0), (0.12, tail + 0.5), w=0.14)), rot=(flare + 1, 0, 0)),
    ]
    return torso, legs


def strucker():
    k = Kit("#353D39", "#17181A", "#1F1D1C", "#8E918C", 111)
    skin, wool, steel, dz = hexc("#E6CDBB"), hexc("#23262C"), k.steel, k.dz
    d, e = k.ds, k.worn
    bald = cloth(shade(skin, 1.03), 5, 0.02)
    head = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, elder(skin)),
        Box("head", -3, -8.5, -2.9, 6, 1, 6, bald),
        Box("head", -0.5, -5, -4.1, 1, 2.5, 1, bald, rot=(-10, 0, 0)),
        *pair("head", -3.9, -5, -0.6, 0.5, 2, 1.5, cloth(shade(skin, 0.92), 6, 0.03)),
        Box("head", -3.1, -5.7, -3.85, 3, 3, 0.5, monocle(hexc("#A3ABB3"))),
    ]
    tunic = sewn(cloth(wool, 112, 0.05), front=line(seam(wool), (4, 0), (4, 12), w=0.12) + [("disc", steel, 4.5, y, 0.2) for y in (1.2, 2.8, 4.4, 6, 7.6)])
    torso, legs = long_coat(k, tunic, sewn(cloth(wool, 113, 0.05), around=line(seam(wool), (2, 0), (2, 6))), hexc("#1E2221"), 10.5, 3, 1.4)
    # The buttons stand on the flaps, one row on each side of the opening.
    flap = sewn(cloth(k.suit, 114, 0.06), front=line(e, (2.35, 0), (2.35, 7.5), w=0.1))
    lapel = sewn(cloth(shade(k.suit, 0.82), 115, 0.05), front=line(e, (2.85, 0), (2.4, 6), w=0.1) + line(seam(k.suit), (0.2, 2.2), (1.5, 2.6), w=0.13))
    high = sewn(cloth(shade(k.suit, 0.82), 116, 0.05), around=line(e, (0, 0.2), (7, 0.2), w=0.1))
    torso += [
        # The belt is the uniform's; the coat only has its half-belt, behind.
        Box("body", -2, 8.7, -2.35, 4, 1.5, 0.5, sewn(k.k, front=line(k.dk, (0, 0.2), (4, 0.2), w=0.08) + line(k.dk, (0, 1.3), (4, 1.3), w=0.08))),
        Box("body", -0.75, 8.6, -2.6, 1.5, 1.5, 0.5, panel(steel, front=[rect(dz, 0.4, 0.4, 1.1, 1.1)])),
        Box("body", -3, 7.9, 2.2, 6, 1.5, 0.5, sewn(k.s, back=line(e, (0, 0.15), (6, 0.15), w=0.08) + line(e, (0, 1.35), (6, 1.35), w=0.08) + [("disc", steel, x, 0.75, 0.28) for x in (0.8, 5.2)])),
        *pair("body", -4.2, 4.4, -2.75, 2.5, 7.5, 0.5, flap),
        *pair("body", -4.05, -0.3, -3.05, 3, 6, 0.5, lapel, rot=(-3, 0, -8)),
        *[b for y in (5.9, 7.7, 9.5, 11) for b in pair("body", -3.2, y, -3, 0.5, 0.5, 0.5, panel(steel))],
        # The collar stands around the neck; its red is all he shows of the house he serves.
        *pair("body", -4.15, -1.6, -2.6, 0.5, 2.5, 6.5, high, rot=(0, 0, -7)), Box("body", -4, -1.65, 3.6, 8, 2.5, 0.5, high, rot=(-7, 0, 0)),
        Box("body", -4, -0.25, 1.9, 8, 1, 2, sewn(k.s), rot=(12, 0, 0)),                # what the back of the collar stands on
        *pair("body", -3.45, 0.15, -3.35, 1, 1.5, 0.5, sewn(high, front=[rect(RED, 0.2, 0.2, 0.8, 1.3)]), rot=(-3, 0, -8)),
        *pair("body", -4.45, -0.45, -2.45, 2, 1, 5, sewn(k.s, around=line(e, (0, 0.8), (5, 0.8), w=0.08)), rot=(0, 0, -9)),
        Box("body", -1.5, -0.6, -2.5, 3, 1.5, 4.5, cloth(wool, 117, 0.04)),
    ]
    arms = [
        # An arm narrower than the others have: he is all height.
        Box("arm", -2, -2, -2, 3, 12, 4, sewn(k.s, around=[*k.glove(), *line(d, (0, 3), (4, 3.3)), *line(d, (0, 4.6), (4, 4.8))], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.3),
        Box("arm", -2.4, -2.45, -2.45, 3.5, 1, 5, k.s, rot=(0, 0, -7)),
        Box("arm", -2.5, 5.4, -2.5, 4, 2.5, 5, sewn(cloth(k.suit, 118, 0.05), around=line(e, (0, 0.2), (5, 0.2), w=0.1) + line(RED, (0, 2.1), (5, 2.1), w=0.16))),
        Box("arm", -2.5, 8, -2.5, 4, 0.5, 5, sewn(k.l, around=line(k.edge, (0, 0.4), (5, 0.4), w=0.08))),
    ]
    return {"all": head + torso + arms + legs + k.boots(6, 0.08)}


def zemo():
    k = Kit("#2C231F", "#231D1A", "#43301F", "#8A7B62", 131)
    hands = Kit("#2C231F", "#553A27", "#4A3222", "#8A7B62", 135)
    purple, wool, pelt = hexc("#43265E"), hexc("#26262B"), hexc("#B3A281")
    d, e = k.ds, k.worn
    head = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, hood(purple)),
        Box("head", -3, -8.4, -3, 6, 1, 6, sewn(cloth(purple, 5, 0.03), top=line(shade(purple, 0.6), (3, 0), (3, 6), w=0.14))),
        Box("head", -0.5, -4.8, -4, 1, 2, 1, cloth(shade(purple, 1.12), 6, 0.02), rot=(-10, 0, 0)),
        *pair("head", -3.75, -4.8, -0.6, 0.5, 2, 1.5, cloth(purple, 7, 0.03)),
    ]
    knit = shade(purple, 0.86)
    ribs = [t for x in range(1, 8) for t in line(shade(knit, 0.72), (x, 0), (x, 12), w=0.1)]
    torso, legs = long_coat(k, sewn(cloth(knit, 132, 0.03), front=ribs), sewn(cloth(wool, 133, 0.05), around=line(seam(wool), (2, 0), (2, 6))), hexc("#4A3A2E"), 7, 6, 1.7)
    front = sewn(cloth(k.suit, 134, 0.06), front=line(e, (2.0, 0), (2.0, 7), w=0.1))
    torso += [
        Box("body", -2.5, -1.3, -2.9, 5, 2, 5, sewn(cloth(purple, 136, 0.03), around=[t for y in (0.7, 1.3) for t in line(shade(purple, 0.62), (0, y), (5, y), w=0.1)])),
        Box("body", -2, 9.4, -2.45, 4, 1.5, 0.5, sewn(k.k, front=line(k.dk, (0, 0.2), (4, 0.2), w=0.08) + line(k.dk, (0, 1.3), (4, 1.3), w=0.08))),
        Box("body", -0.75, 9.3, -2.7, 1.5, 1.5, 0.5, k.buckle()),
        *pair("body", -4.1, 5, -2.75, 2.5, 7, 0.5, front),
        *pair("body", -4.15, 8.4, -3, 2, 0.5, 0.5, sewn(k.s, front=line(e, (0, 0.1), (2, 0.1), w=0.1)), rot=(0, 0, 8)),
        # The fur: over the shoulders, down both sides of the chest, across the back.
        *pair("body", -7, -1.6, -3.1, 4.5, 2.5, 6, fur(pelt, 1), rot=(0, 0, -14)),
        *pair("body", -4.4, -1.2, -3.75, 2.5, 7, 1.5, fur(pelt, 2), rot=(-4, 0, -9)),
        *pair("body", -5, -0.8, -3.55, 2, 4.5, 1.5, fur(shade(pelt, 0.86), 3), rot=(-4, 0, 4)),
        Box("body", -4.5, -1.2, 2.1, 9, 4.5, 1.5, fur(pelt, 4), rot=(9, 0, 0)),
        Box("body", -4, -2.2, 3.1, 8, 3.5, 1, fur(shade(pelt, 1.06), 5), rot=(-8, 0, 0)),
    ]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(k.s, around=[*hands.glove(), *line(d, (0, 3.6), (4, 3.9)), *line(d, (0, 4.8), (4, 5))], bottom=[rect(hands.hide, 0, 0, 4, 4)]), grow=0.34),
        Box("arm", -3.5, 5.9, -2.5, 5, 2, 5, sewn(cloth(k.suit, 137, 0.05), around=line(e, (0, 0.2), (5, 0.2), w=0.1) + line(e, (0, 1.8), (5, 1.8), w=0.08))),
        Box("arm", -3.5, 7.9, -2.5, 5, 1, 5, sewn(hands.l, around=line(shade(hands.hide, 1.35), (0, 0.8), (5, 0.8), w=0.08))),
        Box("arm", -3.75, 8.1, -0.5, 0.5, 0.5, 1, panel(k.steel)),
    ]
    return {"all": head + torso + arms + legs + k.boots(6, 0.08)}


BODIES = {"hydra_rifleman": rifleman, "hydra_heavy": heavy, "hydra_officer": officer, "red_skull": red_skull, "strucker": strucker, "zemo": zemo}


def save(art, path):
    """Leaves a file alone when it already shows this: the same pixels may be written as other bytes on another machine."""
    if not path.exists() or not np.array_equal(np.array(Image.open(path).convert("RGBA")), art):
        Image.fromarray(art).save(path, optimize=True)


def main():
    import preview_suits as view
    g.GLOWING.update((BLUE, AMBER))
    OUT.mkdir(parents=True, exist_ok=True)
    rows = []
    for name, make in BODIES.items():
        boxes = make()["all"]
        height = g.pack(boxes)
        g.paint_boxes(name, boxes)
        res = g.PX * g.SCALE
        art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
        for b in boxes:
            for side, area in b.faces().items():
                u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[side]
                art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
        save(art, OUT / f"{name}.png")
        save(np.where(np.any([(art == c).all(-1) for c in (BLUE, AMBER)], 0)[..., None], art, 0).astype(np.uint8), OUT / f"{name}_glow.png")
        parts = {}
        for b in boxes:
            parts.setdefault(b.part, []).append(b.to_json())
        (g.ASSETS / "suit_models" / f"{name}.json").write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "slots": {"all": parts}}, indent=1) + "\n", encoding="utf-8", newline="\n")
        points, shades = view.cloud(boxes)
        rows.append(np.concatenate([view.view(points, shades, yaw) for yaw in (0, 40, 90, 180)], 1))
        print(name, len(boxes), "boxes, atlas", g.ATLAS_W, "x", height)
    (g.ROOT / "build").mkdir(exist_ok=True)
    Image.fromarray(np.concatenate(rows)).save(g.ROOT / "build" / "hydra.png")


if __name__ == "__main__":
    main()
