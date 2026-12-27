"""The bodies of Hela, of the dead who march for her and of Fenris, plate by plate with the painters of the suits (gen_suit_models.py).

Unlike a suit these have joints of their own: elbows and knees, a jaw, hair that folds back, antlers that unfold.
Outputs: mob_models/<body>.json (joints, read by client JointedModel) and textures/entity/hela/<body>.png with <body>_glow.png.
Usage: python tools/hela_bodies.py [body...]     -> build/hela.png, all of them from four sides, next to Ultron and a suit
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
from gen_suit_models import CLEAR, Box, flip, hexc, noise, pair, panel, rect, seam, shade  # noqa: E402
from suit_finish import fine, near  # noqa: E402
from ultron_bodies import lines  # noqa: E402

OUT = g.ASSETS / "textures" / "entity" / "hela"
LINE = hexc("#2A8F64")          # the thin green lines of her suit: they light up when her antlers are out
GREEN = hexc("#7DFFC0")         # what burns in the dead: eyes, ribs
UNIT = g.PX * g.SCALE           # pixels per unit


class Joint:
    """`at` is counted from the pivot of the parent; the boxes from this one's, or from the origin of the body with `whole`."""

    def __init__(self, name, parent, at, boxes, whole=None):
        self.name, self.parent, self.at, self.boxes = name, parent, at, boxes
        if whole:
            for b in boxes:
                b.pos = tuple(p - q for p, q in zip(b.pos, whole))


def both(name, parent, at, boxes, other=None):
    """A limb and its mirror image, with the same pixels."""
    right = Joint("right_" + name, parent and "right_" + parent if other is None else parent, at, boxes)
    left = Joint("left_" + name, parent and "left_" + parent if other is None else parent, (-at[0], at[1], at[2]), boxes)
    left.mirror = True
    return [right, left]


# ---------------------------------------------------------------------------------------------------------------- painters
def hide(colour, seed=0, **faces):
    """Fitted leather, of small scales, with drawings on it."""
    drawn = g.drawings(faces)
    dim, lit = shade(colour, 0.78), shade(colour, 1.22)

    @fine
    def paint(face, x, y, w, h):
        c = drawn(face, x, y, w, h)
        if c is not g.BARE:
            return c
        c = dim if (x + (y // 2 % 2)) % 3 == 0 and y % 2 else lit if (x + (y // 2 % 2)) % 3 == 1 and y % 2 == 0 and noise(x, y, seed) > 0.1 else colour
        return shade(c, 0.6) if face == "bottom" else c
    return paint


def bone(colour, seed=0, **faces):
    """Old bone: stained, cracked."""
    drawn = g.drawings(faces)

    @fine
    def paint(face, x, y, w, h):
        c = drawn(face, x, y, w, h)
        if c is not g.BARE:
            return c
        stain = 1 + 0.10 * noise(x // 2, y // 2, seed) + 0.05 * noise(x, y, seed + 3)
        if noise(x // 3, y // 2, seed + 9) > 0.86:
            stain *= 0.66
        return shade(colour, stain * (0.7 if face == "bottom" else 1))
    return paint


def rusted(colour, green, seed=0, **faces):
    """Armour out of a grave: bronze gone green, pitted."""
    plain = panel(colour, **faces)

    @fine
    def paint(face, x, y, w, h):
        c = plain(face, x, y, w, h)
        if c != colour:
            return c
        n = noise(x // 3, y // 3, seed) * 0.6 + noise(x // 2, y // 5, seed + 1) * 0.5
        if n > 0.55:
            return green
        return shade(colour, 0.62) if noise(x, y, seed + 2) > 0.93 else shade(colour, 1 + 0.07 * noise(x // 2, y, seed + 4))
    paint.metal = True
    return paint


def rag(colour, seed=0, ragged=1.5, holes=0.0, **faces):
    """Cloth in tatters: its lower edge is torn, there are holes in it."""
    drawn = g.drawings(faces)

    @fine
    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return shade(colour, 0.7) if face == "top" else CLEAR
        cut = (0.5 + 0.5 * noise(x // 2, 0, seed + 11)) * 0.7 + (0.5 + 0.5 * noise(x // 5, 1, seed + 12)) * 0.5
        if y > h - 1 - cut * ragged * UNIT:
            return CLEAR
        if holes and noise(x // 3, y // 4, seed + 13) > 1 - holes and y > h * 0.3:
            return CLEAR
        c = drawn(face, x, y, w, h)
        if c is not g.BARE:
            return c
        fold = math.sin((x + 0.12 * y) * 0.75 + seed) * 0.16 + 0.06 * noise(x, y // 3, seed)
        return shade(colour, (1 + fold) * (1.05 - 0.25 * y / h))
    return paint


def fur(dark, mid, pale, seed=0, ragged=0.0, light=1.0, **faces):
    """Strands that run down a face (backwards on the top ones), darker at the root, the last ones apart."""
    drawn = g.drawings(faces)

    @fine
    def paint(face, x, y, w, h):
        if ragged and face not in ("top", "bottom"):
            tuft = (0.5 + 0.5 * math.sin(x * 1.05 + seed * 1.7)) * 0.6 + (0.5 + 0.5 * noise(x, 2, seed)) * 0.5
            if y > h - 1 - tuft * ragged * UNIT:
                return CLEAR
        if ragged and face == "bottom":
            return CLEAR
        c = drawn(face, x, y, w, h)
        if c is not g.BARE:
            return c
        # Locks two or three pixels wide and a dozen long, each lit at its end and dark where the next one covers it.
        lock = (x + int(1.4 * math.sin(y * 0.21 + seed) + 0.5) + seed) // 2
        long = 11 + int(3 * noise(lock, 11, seed))
        at = (y + int(9 * noise(lock, 7, seed)) + 40) % long
        c = dark if at < 2 - x % 2 else pale if at > long - 8 + 2 * (x % 2) and (x + lock) % 2 and noise(lock, (y + 40) // long, seed) > -0.2 else mid
        c = shade(c, light * (0.90 + 0.22 * at / long + 0.06 * noise(x, 0, seed + 5)))
        return shade(c, 1.10) if face == "top" else shade(c, 0.6) if face == "bottom" else c
    return paint


# ---------------------------------------------------------------------------------------------------------------- Hela
SKIN, SHADOW, LIPS = hexc("#EBDDD6"), hexc("#2B2C33"), hexc("#5B2A33")
LEATHER, PLATE, DEEP = hexc("#1B1F22"), hexc("#1D2725"), hexc("#17382C")
HAIR, SHINE = hexc("#141518"), hexc("#2C3036")


def lady(side, x, y, w, h):
    """28 x 32: pale, long, the eyes lost in black."""
    if side == "top":
        return HAIR
    if side != "front":
        return shade(SKIN, 0.9) if side != "back" else HAIR
    a, m = x - 13.5, abs(x - 13.5)
    if y < 3 + 0.05 * m * m:                                             # parted in the middle
        return HAIR
    eye = 16.0 - 0.16 * (m - 6)
    if 3.2 < m < 9.2 and abs(y - eye) < 1.5 - (0.5 if m < 4.2 or m > 8.2 else 0):
        if 4.8 < m < 7.6:
            return hexc("#0B0D0C") if 5.6 < m < 6.8 and abs(y - eye) < 0.8 else hexc("#5FB899")
        return hexc("#C6CFCB")
    if 2.6 < m < 12.4 and -3.0 < y - eye + max(0, m - 8) * 0.35 < -1.0 or 8.6 < m < 13 - abs(y - eye) * 0.8 and abs(y - eye + (m - 8) * 0.35) < 1.6 or 3.2 < m < 9.4 and 0 < y - eye < 2.6:
        return SHADOW                                                    # paint round the eyes, drawn out to the temples
    if ((m - 6.6) / 5.4) ** 2 + ((y - 17.0) / 4.4) ** 2 < 1:
        return hexc("#9A9096")
    if 2.6 < m < 10.4 and abs(y - 11.0 + (m - 3) * 0.20 - max(0, m - 8) * 0.6) < 0.8:
        return HAIR                                                      # brows
    if abs(y - 21.4) < 0.7 and 1.0 < m < 2.4:
        return shade(SKIN, 0.62)                                         # nostrils
    if 0.8 < m < 1.8 and 14 < y < 21:
        return shade(SKIN, 0.84 if a > 0 else 1.0)
    if abs(y - 25.2) < 1.6 and m < 4.0 - abs(y - 25.0) * 1.0 and not (m < 0.6 and y < 24.2):
        return shade(LIPS, 0.55) if abs(y - 25.0) < 0.5 else LIPS if y < 25 else shade(LIPS, 1.25)
    if 6.5 < m and y > 20 and abs(m - 13.5 + (y - 20) * 0.62) < 1.5:
        return shade(SKIN, 0.80)                                         # hollow of the cheek
    if m > 13.2 - max(0, y - 25) * 0.9:
        return shade(SKIN, 0.72)
    return shade(SKIN, 1.03 if y < 12 or m < 1 else 0.97)


lady.fine = True


def hair(seed=0, ragged=0.0):
    paint = fur(shade(HAIR, 0.6), HAIR, SHINE, seed, ragged)
    return paint


def blade_art(length_faces=("sides",), core=LINE):
    """The metal of her blades: black, its edge paler, one green line down the middle."""
    metal, edge = hexc("#22272B"), hexc("#69757C")

    @fine
    def paint(face, x, y, w, h):
        long_h = h >= w
        a, b = (x, w) if long_h else (y, h)
        if min(w, h) <= 2:
            return edge
        if a in (0, b - 1):
            return edge
        if abs(a - (b - 1) / 2) < 0.6 and core is not None:
            return core
        return metal if (x * 2 + y) % 9 else shade(metal, 1.5)
    paint.metal = True
    return paint


def necrosword(at, forward=True):
    """In her hand: a long black blade, notched, that grows from the grip. Along -z."""
    art, grip = blade_art(), hide(hexc("#17191B"), 3)
    x, y, z = at
    return [
        Box("sword", x - 0.5, y - 0.5, z - 1.5, 1, 1, 3.5, grip), Box("sword", x - 0.5, y - 0.75, z + 1.8, 1, 1.5, 1, art),
        Box("sword", x - 0.5, y - 1.5, z - 2.4, 1, 3, 1, art), Box("sword", x - 0.5, y - 2.5, z - 2.9, 0.5, 1.5, 1.5, art, rot=(35, 0, 0)), Box("sword", x - 0.5, y + 1.0, z - 2.9, 0.5, 1.5, 1.5, art, rot=(-35, 0, 0)),
        Box("sword", x - 0.25, y - 1, z - 9.4, 0.5, 2, 7, art), Box("sword", x - 0.25, y - 1.6, z - 6.0, 0.5, 1, 2, art, rot=(24, 0, 0)), Box("sword", x - 0.25, y + 0.6, z - 6.0, 0.5, 1, 2, art, rot=(-24, 0, 0)),
        Box("sword", x - 0.25, y - 0.75, z - 15.3, 0.5, 1.5, 6, art), Box("sword", x - 0.25, y - 1.3, z - 11.4, 0.5, 1, 1.5, art, rot=(24, 0, 0)),
        Box("sword", x - 0.25, y - 0.5, z - 18.7, 0.5, 1, 3.5, art), Box("sword", x - 0.25, y - 0.35, z - 20.6, 0.5, 0.5, 2.5, art, rot=(4, 0, 0)),
    ]


def hela():
    ln, dp, dg = LINE, DEEP, seam(DEEP)
    skin = bone(SKIN, 4)
    # ---- hips, and what hangs from them
    hips = [
        Box("hips", -3, -2.4, -1.75, 6, 3, 3.5, hide(LEATHER, 1, front_m=lines(ln, (0.6, 0), (2.2, 3), width=0.13), back_m=lines(ln, (0.8, 0), (2.4, 2.6), width=0.13))),
        Box("hips", -1.25, -2.2, -2.4, 2.5, 3.5, 1, panel(PLATE, front=[("poly", dp, [(0.4, 0), (2.1, 0), (1.25, 2.6)])] + lines(ln, (0.35, 0), (1.25, 2.9), (2.15, 0), width=0.12) + lines(ln, (1.25, 0), (1.25, 1.5), width=0.1))),
        Box("hips", -1, 0.4, -1.25, 2, 1.5, 2.5, hide(LEATHER, 2)),
        Box("hips", -1.5, -2, 1.2, 3, 2.5, 1, panel(PLATE, back=lines(ln, (0.3, 0), (1.5, 2.2), (2.7, 0), width=0.12))),
    ]
    hips += pair("hips", -3.9, -2.7, -2.2, 1.5, 4, 4.5, panel(PLATE, right=[("poly", dp, [(0.7, 0.4), (3.8, 0.4), (2.9, 3.4), (1.7, 3.4)])] + lines(ln, (0.7, 0.4), (1.7, 3.5), (2.9, 3.5), (3.8, 0.4), width=0.12) + lines(ln, (2.2, 0), (2.2, 3), width=0.1),
                                                              front=lines(ln, (0.3, 0), (0.9, 4), width=0.12)), rot=(0, 0, 9))
    hips += pair("hips", -3.4, -2.9, -2.45, 2, 1, 1, panel(dp, front=lines(ln, (0, 0.5), (2, 0.5), width=0.1)), rot=(0, 6, 18))

    # ---- torso: from the waist up, written from the neck down
    v = lambda c, *p, w=0.12: lines(c, *p, width=w)
    chest = [
        Box("chest", -3.25, 0, -1.75, 6.5, 6, 3.5, hide(LEATHER, 5, front_m=v(ln, (0.4, 0), (1.6, 2.2)))),
        Box("chest", -2.5, 5.5, -1.5, 5, 4.5, 3, hide(LEATHER, 6, front_m=v(ln, (0.5, 0.6), (1.9, 4.5)) + v(ln, (1.6, 0), (2.2, 4.5), w=0.1), sides=v(DEEP, (0, 1), (3, 1.8), w=0.2) + v(DEEP, (0, 2.6), (3, 3.4), w=0.2))),
        # The lines that come together on the breastbone and go down to the belt.
        Box("chest", -1, 0.4, -2.75, 2, 5.5, 1, panel(PLATE, front=[("poly", dp, [(0.1, 0), (1.9, 0), (1.35, 2.6), (1.7, 5.5), (0.3, 5.5), (0.65, 2.6)])] + v(ln, (0.1, 0), (0.65, 2.6), (0.3, 5.5)) + v(ln, (1.9, 0), (1.35, 2.6), (1.7, 5.5)) + v(ln, (1, 0.6), (1, 4.6), w=0.1))),
        Box("chest", -0.75, 5.7, -2.35, 1.5, 4, 1, panel(PLATE, front=v(ln, (0.15, 0), (0.55, 4)) + v(ln, (1.35, 0), (0.95, 4)))),
        # Collar, up to the chin.
        Box("chest", -1.75, -1.9, -1.75, 3.5, 2.5, 3.5, panel(LEATHER, front_m=v(ln, (0.5, 0), (0.9, 2.5)) + v(ln, (1.75, 0), (1.75, 2.5), w=0.09), sides=v(ln, (0.8, 0), (0.6, 2.5)) + v(ln, (2.4, 0), (2.6, 2.5)), back=v(ln, (1.75, 0), (1.75, 2.5)))),
        Box("chest", -2.25, -0.2, -2.1, 4.5, 1, 4, panel(PLATE, around=v(ln, (0, 0.5), (5, 0.5), w=0.1))),
        Box("chest", -0.5, 0.6, 1.7, 1, 9, 0.5, panel(dp, back=[("line", ln, 0.1, k + 0.6, 0.9, k + 0.6, 0.1) for k in range(0, 9, 1)])),
    ]
    bust = panel(PLATE, front=[("poly", LEATHER, [(0, 1.0), (2.2, 0.4), (3, 1.6), (2.4, 3), (0, 3)])] + v(ln, (0, 0.9), (2.1, 0.3), (3, 1.5)) + v(ln, (0, 1.9), (1.8, 1.4), (2.6, 2.8)) + v(dp, (0.2, 2.6), (1.6, 2.3), w=0.2),
                 right=v(ln, (0.4, 1.0), (2, 1.4)), top=v(ln, (0.6, 0), (0.2, 2)))
    chest += pair("chest", -3.35, 1.3, -3.0, 3, 3, 2, bust, rot=(10, 13, 5))
    chest += pair("chest", -3.2, -0.05, -2.2, 2.5, 1.5, 1.5, panel(LEATHER, front=v(ln, (0, 0.7), (2.5, 0.2)) + v(ln, (0.6, 1.5), (2.5, 0.9), w=0.1)), rot=(-8, 6, -8))
    for k, (y, wide) in enumerate(((4.6, 3.0), (6.0, 2.5), (7.4, 2.5), (8.7, 2.5))):       # ribs of the corset, closing on the waist
        chest += pair("chest", -wide - 0.15 + 0.1 * k, y, -2.15, 2.5, 1, 1.5, panel(PLATE if k % 2 else dp, front=v(ln, (0, 0.25), (2.5, 0.75), w=0.11) if k % 2 else [], right=v(ln, (0, 0.5), (1.5, 0.4), w=0.1) if k % 2 else []), rot=(0, 10, 20 - 4 * k))
    chest += pair("chest", -4.0, 0.05, -1.4, 1.5, 1.5, 2.5, skin, rot=(0, 0, -10))                    # bare shoulders
    chest += pair("chest", -3.55, 1.2, -1.6, 1, 4, 3, panel(PLATE, right=[("poly", dp, [(0.4, 0.3), (2.6, 0.3), (2.1, 3.4), (0.9, 3.4)])] + v(ln, (0.4, 0.3), (0.9, 3.5), (2.1, 3.5), (2.6, 0.3))), rot=(0, 0, -7))
    chest += pair("chest", -3.3, 0.5, 1.1, 3, 4.5, 1, panel(PLATE, back=[("poly", dp, [(0.4, 0.4), (2.4, 0.8), (2.6, 2.4), (1.4, 3.8)])] + v(ln, (0.3, 0.3), (2.5, 0.8), (2.7, 2.4), (1.4, 4.0), (0.3, 0.3))), rot=(4, 0, 4))
    chest += pair("chest", -2.8, 5.0, 1.0, 2.5, 3.5, 1, panel(LEATHER, back=v(ln, (0, 0.6), (2.4, 1.8)) + v(ln, (0.2, 1.9), (2.4, 3.0))), rot=(-4, 0, -6))

    # ---- arms: bare at the shoulder, then the sleeve
    upper = [
        Box("arm", -1.75, -1.2, -1.25, 2.5, 3, 2.5, skin),
        Box("arm", -1.75, 1.3, -1.25, 2.5, 4, 2.5, hide(LEATHER, 8, around=v(ln, (0, 0.4), (2.5, 0.4), w=0.12)), grow=0.12),
        Box("arm", -2.25, 1.0, -1.5, 1, 3.5, 3, panel(PLATE, right=[("poly", dp, [(0.3, 0.2), (2.7, 0.2), (2.0, 2.6), (1.0, 2.6)])] + v(ln, (0.3, 0.2), (1.0, 2.7), (2.0, 2.7), (2.7, 0.2)) + v(ln, (1.5, 0.2), (1.5, 1.8), w=0.1)), rot=(0, 0, 4)),
        Box("arm", -1.6, 2.2, -1.75, 2, 1.5, 1, panel(PLATE, front=v(ln, (0, 0.3), (2, 1.1)))),
        Box("arm", -1.6, 2.4, 0.8, 2, 1.5, 1, panel(PLATE, back=v(ln, (0, 1.0), (2, 0.2)))),
    ]
    fore = [
        Box("fore", -1.25, -0.5, -1.25, 2.5, 5, 2.5, hide(LEATHER, 9), grow=0.05),
        Box("fore", -1.6, -0.6, -1.6, 3, 1, 3, panel(dp, around=v(ln, (0, 0.5), (3, 0.5), w=0.1))),
        Box("fore", -0.75, -1.2, 0.8, 1.5, 2, 1, panel(PLATE, back=v(ln, (0.1, 0), (0.75, 1.8), (1.4, 0))), rot=(-14, 0, 0)),
        Box("fore", -1.9, 0.5, -1.5, 1, 3.5, 3, panel(PLATE, right=[("poly", dp, [(0.4, 0.2), (2.6, 0.2), (1.9, 3.0), (1.1, 3.0)])] + v(ln, (0.4, 0.2), (1.1, 3.1), (1.9, 3.1), (2.6, 0.2)) + [("line", ln, 0.9 + 0.1 * k, 0.9 + k * 0.7, 2.1 - 0.1 * k, 0.9 + k * 0.7, 0.08) for k in range(3)])),
        Box("fore", -1.1, 0.5, -1.9, 2, 3, 1, panel(PLATE, front=v(ln, (0.2, 0), (1, 2.6), (1.8, 0)) + v(ln, (1, 0), (1, 1.6), w=0.1))),
        Box("fore", -1.1, 0.7, 0.9, 2, 2.5, 1, panel(LEATHER, back=v(ln, (0.2, 0.4), (1.8, 1.2)) + v(ln, (0.2, 1.4), (1.8, 2.2)))),
        Box("fore", -2.3, 0.1, 0.3, 0.5, 2.5, 1, panel(hexc("#1B1F23"), sides=v(ln, (0.5, 0.2), (0.5, 2.3), w=0.08)), rot=(-24, 0, -8)),          # a point behind the elbow
        Box("fore", -1.5, 3.8, -1.5, 3, 1, 3, panel(dp, around=v(ln, (0, 0.3), (3, 0.3), w=0.08) + v(ln, (0, 0.75), (3, 0.75), w=0.08))),
        Box("fore", -1.1, 4.5, -1, 1.5, 1.5, 2, skin),
    ]
    finger = lambda s: bone(SKIN, s, around=[rect(hexc("#15161A"), 0, 1.0, 1, 1.5)])
    fore += [Box("fore", -1.05, 5.8, -1.0 + 0.5 * k, 0.5, 1.5, 0.5, finger(k), rot=((1.5 - k) * 3, 0, -6)) for k in range(4)] + [Box("fore", 0.15, 5.0, -1.2, 0.5, 1.5, 0.5, finger(7), rot=(-12, 0, 16))]

    # ---- legs
    thigh = [
        Box("leg", -1.5, 0, -1.5, 3, 6, 3, hide(LEATHER, 12, front=v(ln, (2.5, 0), (2.2, 3), (2.7, 6), w=0.1), back=v(ln, (1.5, 0), (1.5, 6), w=0.1))),
        Box("leg", -1.35, 0.9, -2.0, 2.5, 4, 1, panel(PLATE, front=[("poly", LEATHER, [(0.6, 0.6), (1.9, 0.4), (1.6, 3.4), (1.0, 3.4)])] + v(ln, (0.2, 0), (0.9, 3.6), (1.7, 3.6), (2.3, 0)) + v(ln, (1.25, 0.4), (1.25, 2.6), w=0.09)), rot=(-2, 0, 0)),
        Box("leg", -2.0, 0.6, -1.5, 1, 5, 3, panel(PLATE, right=[("poly", dp, [(0.3, 0), (2.7, 0), (2.2, 2.4), (2.5, 4.6), (0.5, 4.6), (0.9, 2.4)])] + v(ln, (0.3, 0), (0.9, 2.4), (0.5, 4.8)) + v(ln, (2.7, 0), (2.2, 2.4), (2.5, 4.8)))),
        Box("leg", -1.25, 1, 0.9, 2.5, 4, 1, panel(LEATHER, back=v(ln, (0.2, 0.4), (1.25, 1.6), (2.3, 0.4)) + v(ln, (0.2, 2.2), (1.25, 3.4), (2.3, 2.2)))),
    ]
    shin = [
        Box("shin", -1.25, -0.3, -1.25, 2.5, 6, 2.5, hide(LEATHER, 13)),
        Box("shin", -1, -1.2, -2.2, 2, 2.5, 1, panel(PLATE, front=[("poly", dp, [(1, 0.2), (1.8, 1.1), (1, 2.3), (0.2, 1.1)])] + v(ln, (0.2, 1.0), (1, 2.3), (1.8, 1.0)))),
        Box("shin", -1.25, 0.9, -1.8, 2.5, 4, 1, panel(PLATE, front=[("poly", dp, [(0.3, 0), (2.2, 0), (1.25, 2.8)])] + v(ln, (0.2, 0), (1.25, 3.2), (2.3, 0)) + v(ln, (1.25, 0), (1.25, 1.9), w=0.09), sides=v(ln, (0.5, 0.4), (0.5, 3.6), w=0.09))),
        Box("shin", -1.7, 0.6, -1.25, 1, 4, 2.5, panel(PLATE, right=v(ln, (0.3, 0.4), (1.25, 1.5), (2.2, 0.4)) + v(ln, (1.25, 1.6), (1.25, 4)))),
        Box("shin", -1.1, 0.3, 0.8, 2, 3, 1, panel(LEATHER, back=v(ln, (0.2, 0.2), (1, 1.8), (1.8, 0.2))), rot=(4, 0, 0)),
        Box("shin", -1.4, 4.4, -1.4, 2.5, 1, 3, panel(dp, around=v(ln, (0, 0.4), (3, 0.4), w=0.09))),
        Box("shin", -1.15, 5.0, -2.9, 2, 1, 3, panel(LEATHER, top=v(ln, (0.3, 0), (1, 2.2), (1.7, 0)), front=v(ln, (0, 0.6), (2, 0.6), w=0.08)), rot=(4, 0, 0)),
        Box("shin", -0.75, 5.0, 0.5, 1.5, 1, 1, panel(PLATE)),
    ]

    # ---- the cape, from the shoulders to the heels
    out, inner = hexc("#141D1A"), hexc("#17443A")

    def cape(lower, seed):
        @fine
        def paint(face, x, y, w, h):
            if face in ("top", "bottom"):
                return CLEAR if lower and face == "bottom" else shade(out, 0.7)
            if lower and y > h - 1 - (1.4 + 1.2 * math.sin(x * 0.42 + seed)):
                return CLEAR
            fold = math.sin(x * 0.62 + seed + (y if lower else 0) * 0.02)
            c = inner if face == "front" else out
            if face == "back" and abs(x - w / 2) > w / 2 - 2.2:
                return shade(inner, 0.9)
            return shade(c, 1 + 0.30 * fold + 0.05 * noise(x, y // 4, seed))
        return paint
    clasp = panel(PLATE, front=[("poly", dp, [(0.3, 0.2), (2, 0.2), (1.2, 1.4)])] + v(ln, (0.2, 0.1), (1.2, 1.5), (2.3, 0.1)), top=v(ln, (0, 0.6), (2.5, 0.6)) + v(ln, (0, 2.8), (2.5, 2.8)))
    chest += pair("chest", -4.3, -0.5, -1.7, 2.5, 1.5, 3.5, clasp, rot=(0, 0, -12)) + pair("chest", -4.9, -0.1, -1.2, 1, 1.5, 2.5, panel(dp, right=v(ln, (0.2, 0.2), (1.25, 1.3), (2.3, 0.2))), rot=(0, 0, -24))
    cape_top = [Box("cape", -3.5, 0, 0, 7, 10, 0.5, cape(False, 1))] + pair("cape", -5.2, 0.2, -0.45, 2.5, 10, 0.5, cape(False, 4), rot=(0, -24, 3))
    cape_low = [Box("cape_low", -4, -0.2, 0, 8, 11.5, 0.5, cape(True, 1))] + pair("cape_low", -6.0, -0.1, -0.5, 3, 11.5, 0.5, cape(True, 4), rot=(0, -20, 4))

    # ---- head, hair, headdress
    head = [Box("head", -3.5, -8, -3.5, 7, 8, 7, lady), Box("head", -0.5, -3.9, -4.0, 1, 1.5, 0.5, bone(shade(SKIN, 1.03), 5)), Box("head", -1.5, -0.6, -3.7, 3, 0.5, 1, bone(shade(SKIN, 0.96), 5))]
    loose = [
        Box("hair", -3.5, -8.3, -2.9, 7, 3.5, 7, hair(1), grow=(0.35, 0.3, 0.45)),
        Box("hair", -2.5, -9.0, -2.4, 5, 1, 5.5, hair(2)),
        Box("hair", -3.5, -5.4, 1.2, 7, 6, 2.5, hair(3), grow=(0.45, 0.2, 0.5)),
    ]
    # Two wings of it over the forehead, then down along the cheeks.
    loose += pair("hair", -3.9, -8.6, -4.0, 4, 1, 1, hair(4), rot=(0, 0, -7)) + pair("hair", -3.95, -8.0, -3.95, 2, 1.5, 1, hair(12), rot=(0, 0, -24)) + pair("hair", -4.05, -7.6, -3.85, 1, 3, 1, hair(16), rot=(0, 0, 8))
    loose += pair("hair", -4.15, -7.2, -3.6, 1, 8, 2, hair(5, 0.6), rot=(0, 0, 2)) + pair("hair", -4.3, -7.4, -1.9, 1, 8.5, 4, hair(6, 0.8), rot=(3, 0, 3))
    locks = [Box("locks", -1.1, -0.6, -0.75, 1.5, 6, 1, hair(7, 0.6), rot=(2, 0, 5)), Box("locks", -0.4, 0, -0.4, 1, 8, 1, hair(8, 1.6), rot=(0, 0, 1)), Box("locks", -1.3, 4.2, -0.6, 1, 4.5, 1, hair(13, 1.6), rot=(0, 0, -4))]
    mane = [
        Box("mane", -3.25, -0.4, -0.5, 6.5, 6, 1.5, hair(9, 0.8)), Box("mane", -2.75, 0.4, 0.5, 5.5, 8, 1, hair(10, 1.8), rot=(4, 0, 0)), Box("mane", -1.5, 5.0, 0.2, 3, 6.5, 1, hair(14, 2.2), rot=(1, 0, 0)),
        *pair("mane", -4.2, -0.2, -1.4, 1.5, 7, 2, hair(11, 1.8), rot=(0, 0, 5)), *pair("mane", -3.2, 4.0, -0.2, 1.5, 6, 1, hair(15, 2.0), rot=(2, 0, 6)),
    ]
    crown = g.hela(7)["head"]
    joints = [
        Joint("hips", None, (0, 12, 0), hips), Joint("chest", "hips", (0, -2, 0), chest, whole=(0, 10, 0)),
        Joint("head", "chest", (0, -10, 0), head), Joint("hair", "head", (0, 0, 0), loose),
        *both("lock", "hair", (-3.2, -0.6, -2.4), locks, other=False), Joint("mane", "hair", (0, -0.2, 3.4), mane),
        Joint("cowl", "head", (0, 0, 0), [b for b in crown if not b.horn]),
        *both("arm", "chest", (-4.2, -8, 0), upper, other=False), *both("fore", "arm", (-0.5, 5.0, 0), fore),
        *both("leg", "hips", (-1.75, 0, 0), thigh, other=False), *both("shin", "leg", (0, 6, 0), shin),
        Joint("cape", "chest", (0, -9.9, 2.0), cape_top), Joint("cape_low", "cape", (0, 9.9, 0), cape_low),
        Joint("sword", "right_fore", (-0.4, 5.9, -0.2), necrosword((0, 0, 0))),
    ]
    for name, stretches in g.ANTLERS.items():
        for side, word in ((1, "right"), (-1, "left")):
            x, y, z = stretches[0][0]
            joints.append(Joint(f"{word}_{name}", "cowl", ((x + 0.5) * side, y, z), [b for b in crown if b.horn == (name, side)], whole=((x + 0.5) * side, y, z)))
    return joints


# ---------------------------------------------------------------------------------------------------------------- the dead
BONE, HOLLOW = hexc("#A79F86"), hexc("#15171A")
BRONZE, VERDIGRIS, IRON, STRAP = hexc("#4E4530"), hexc("#33564A"), hexc("#474B4C"), hexc("#33281F")


def skull_face(side, x, y, w, h):
    """24 x 28, over the green that burns inside."""
    if side != "front":
        return shade(BONE, (0.86 if side != "bottom" else 0.5) * (1 + 0.1 * noise(x // 2, y // 2, 31)))
    m = abs(x - 11.5)
    if ((m - 5.6) / 3.5) ** 2 + ((y - 11.6 + (m - 5.6) * 0.18) / 2.9) ** 2 < 1:                 # sockets
        return GREEN if ((m - 5.4) / 1.5) ** 2 + ((y - 11.8) / 1.2) ** 2 < 1 else HOLLOW
    if m < 1.9 - abs(y - 17) * 0.45 and 14.5 < y < 19:
        return HOLLOW
    if y > 20 and m < 7.5 and int(x) % 3 == 0:
        return shade(HOLLOW, 1.6)
    if 21.4 < y < 22.4 and m < 7.5:
        return HOLLOW
    if m > 10.5 - max(0, y - 16) * 0.35:
        return shade(BONE, 0.6)
    if 7 < m and 16 < y < 20:
        return shade(BONE, 0.62)
    crack = near(x, y, 4, 0, 7, 5) < 0.6 or near(x, y, 7, 5, 5.5, 8.5) < 0.6
    return shade(BONE, 0.45) if crack else shade(BONE, (1.12 if 7 < y < 9 else 1.0) + 0.07 * noise(x // 2, y // 2, 32))


skull_face.fine = True


def ribs(burning=True):
    """What is left under the breastplate: ribs, and a green fire behind them."""
    @fine
    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return HOLLOW
        a = min(x, w - 1 - x)
        if a > w / 2 - 2.4 and face in ("front", "back"):
            return shade(BONE, 0.9 if y % 4 else 0.5)
        if (y + a // 3) % 5 < 2.4:
            return shade(BONE, 0.95 - 0.25 * ((y + a // 3) % 5 == 2))
        return GREEN if burning and face == "front" and 4 < y < h - 4 and a > 3 and noise(x // 2, y // 5, 33) > -0.1 else HOLLOW
    return paint


def limb(seed=0):
    """Two bones with darkness between them."""
    @fine
    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return shade(BONE, 0.7)
        a = min(x, w - 1 - x)
        if a < 1:
            return CLEAR
        if y < 5 or y > h - 6:
            return shade(BONE, 0.95 + 0.08 * noise(x // 2, y, seed))
        return HOLLOW if a >= w / 2 - 1.2 else shade(BONE, (0.9 if a > 2 else 0.68) + 0.08 * noise(x, y // 2, seed))
    return paint


def raw_horn(colour):
    @fine
    def paint(face, x, y, w, h):
        light = {"front": 1.0, "left": 0.9, "right": 1.05, "back": 0.8, "top": 1.0, "bottom": 0.7}[face]
        return shade(colour, light * (0.82 if (y + x // 2) % 5 == 0 else 1.05) + 0.08 * noise(x, y, 17))
    paint.raw = True
    return paint


def runes(colour, across, down, count, seed=0, vertical=False):
    """Marks cut in the metal, straight strokes only."""
    out, letters = [], (((0, 0, 0, 1), (0, 0, 0.6, 0.35), (0.6, 0.35, 0, 0.6)), ((0, 0, 0, 1), (0, 0.3, 0.6, 0), (0, 0.65, 0.6, 0.35)), ((0, 1, 0.3, 0), (0.3, 0, 0.6, 1)), ((0, 0, 0.6, 1), (0.6, 0, 0, 1)), ((0.3, 0, 0.3, 1), (0, 0.4, 0.3, 0), (0.3, 0, 0.6, 0.4)))
    for k in range(count):
        ox, oy = across + (0 if vertical else k * 0.95), down + (k * 1.25 if vertical else 0)
        out += [("line", colour, ox + x1 * 0.9, oy + y1 * 0.9, ox + x2 * 0.9, oy + y2 * 0.9, 0.1) for x1, y1, x2, y2 in letters[(k * 3 + seed) % len(letters)]]
    return out


def dead(archer=False):
    db, di = seam(BRONZE), seam(IRON)
    plate = lambda seed, **f: rusted(BRONZE, VERDIGRIS, seed, **f)
    iron = lambda seed, **f: rusted(IRON, hexc("#5C4433"), seed, **f)
    leather = hide(STRAP, 21)
    cloth = hexc("#26362F") if not archer else hexc("#2B2F33")
    # ---- torso
    chest = [
        Box("chest", -3, 0.4, -1.5, 6, 6, 3, ribs()),
        Box("chest", -1, 6, -1, 2, 5, 2, bone(shade(BONE, 0.85), 41, around=[("line", HOLLOW, 0, k + 0.9, 2, k + 0.9, 0.16) for k in range(5)])),
        Box("chest", -0.75, -1.2, -0.75, 1.5, 2, 1.5, bone(shade(BONE, 0.8), 42, around=[("line", HOLLOW, 0, 0.9, 2, 0.9, 0.14)])),
        Box("chest", -2.5, 9.0, -1.4, 5, 2, 3, bone(shade(BONE, 0.9), 43, front=[("disc", HOLLOW, 1.4, 1.0, 0.55), ("disc", HOLLOW, 3.6, 1.0, 0.55)])),
        Box("chest", -3.25, 8.6, -1.9, 6.5, 1.5, 4, leather), Box("chest", -1, 8.4, -2.4, 2, 2, 1, plate(44, front=[("disc", db, 1, 1, 0.75), ("disc", VERDIGRIS, 1, 1, 0.5)])),
    ]
    if not archer:
        # Half a breastplate: the other half has rusted away, the fire shows through it.
        chest += [
            Box("chest", -3.6, 0.6, -2.6, 4, 5, 1.5, plate(45, front=lines(db, (0.4, 0.5), (3.4, 0.9), width=0.14) + lines(db, (0.6, 2.2), (2.2, 3.4), (3.6, 3.0), width=0.14) + lines(db, (0.4, 3.8), (2.4, 4.6), width=0.14) + [("poly", CLEAR, [(3.4, 1.6), (4.1, 1.2), (4.1, 5.1), (2.7, 5.1), (3.2, 3.6)])], right=lines(db, (0, 2.4), (1.5, 2.8))), rot=(4, 6, 3)),
            Box("chest", 0.6, 0.6, -2.5, 3, 2.5, 1.5, plate(46, front=lines(db, (0, 0.9), (2.7, 0.5), width=0.14) + [("poly", CLEAR, [(0, 1.8), (0.9, 1.4), (1.5, 2.6), (0, 2.6)]), ("poly", CLEAR, [(2.0, 2.6), (2.5, 1.9), (3.1, 2.6)])]), rot=(4, -8, -3)),
            Box("chest", -3.4, 0.5, 1.2, 6.5, 5.5, 1, plate(47, back=lines(db, (3.25, 0), (3.25, 5.5), width=0.2) + lines(db, (0.5, 1), (3.2, 2.6), (6, 1)) + [("poly", CLEAR, [(4.4, 5.6), (5.2, 3.9), (6.6, 4.4), (6.6, 5.6)])])),
        ]
        chest += pair("chest", -3.6, 5.6, -1.9, 2.5, 1, 4, iron(48, front=lines(di, (0, 0.5), (2.5, 0.5), width=0.1)), rot=(0, 0, 10)) + pair("chest", -3.3, 6.9, -1.7, 2, 1, 3.5, iron(49, front=lines(di, (0, 0.5), (2, 0.5), width=0.1)), rot=(0, 0, 8))
        chest += [Box("chest", -4.0, 0.2, 2.0, 7.5, 1.5, 0.5, rag(cloth, 50, 0.4))]
    else:
        chest += [
            Box("chest", -3.4, 0.5, -2.0, 6.5, 6.5, 4, rag(cloth, 51, 1.4, 0.18, front=lines(shade(cloth, 1.7), (0.4, 0), (4.6, 6.4), width=0.10))),
            Box("chest", -0.4, 3.4, -2.5, 1, 7.5, 0.5, leather, rot=(0, 0, 38)),
            # The quiver, with what he shoots.
            Box("chest", -0.9, 0.2, 2.1, 2.5, 7.5, 2, hide(shade(STRAP, 1.3), 52, back=lines(BRONZE, (0, 0.6), (2.5, 0.6), width=0.22) + lines(BRONZE, (0, 6.6), (2.5, 6.6), width=0.22) + runes(BRONZE, 0.95, 1.6, 4, vertical=True)), rot=(0, 0, 24)),
        ]
        for k, (x, z) in enumerate(((1.6, 2.4), (2.3, 2.9), (2.9, 2.5), (2.0, 3.3))):
            chest += [Box("chest", x, -2.6 - 0.4 * (k % 2), z, 0.5, 3, 0.5, bone(hexc("#5D4A33"), 53), rot=(0, 0, 24)), Box("chest", x + 0.45, -4.2 - 0.4 * (k % 2), z - 0.25, 0.5, 1.5, 1, rag(hexc("#39433F"), 54 + k, 0.4), rot=(0, 0, 24))]
        chest += pair("chest", -3.7, -0.2, -2.0, 3, 1.5, 4, rag(shade(cloth, 1.15), 58, 0.8), rot=(0, 0, -14))
    # Tatters hanging from the belt.
    skirt = [Box("skirt", -1.75, 0, -2.0, 3.5, 6, 0.5, rag(cloth, 61, 2.2, front=[("line", BRONZE, 0.3, 0, 0.3, 4, 0.1), ("line", BRONZE, 3.2, 0, 3.2, 4, 0.1)])), Box("skirt", -2.5, 0, 1.7, 5, 7, 0.5, rag(cloth, 62, 2.6, 0.1))]
    tassets = pair("skirt", -3.8, -0.4, -1.8, 1, 4, 3.5, plate(63, right=lines(db, (0.3, 1.2), (3.2, 1.2)) + lines(db, (0.3, 2.4), (3.2, 2.4)) + lines(db, (1.75, 0), (1.75, 4))), rot=(0, 0, 8)) if not archer else pair("skirt", -3.4, -0.3, -1.7, 0.5, 5, 3.5, rag(shade(cloth, 1.2), 64, 2), rot=(0, 0, 6))
    # ---- arms
    upper = [Box("arm", -1.5, -1, -1, 2, 6.5, 2, limb(71))]
    if not archer:
        upper += [
            Box("arm", -3.0, -2.2, -2.25, 3.5, 2.5, 4.5, plate(72, around=lines(db, (0, 1.7), (4.5, 1.7), width=0.14), top=lines(db, (1.75, 0), (1.75, 4.5))), rot=(0, 0, -14)),
            Box("arm", -3.1, 0.0, -1.9, 1.5, 2, 4, iron(73, around=lines(di, (0, 0.7), (4, 0.7)) + lines(di, (0, 1.4), (4, 1.4))), rot=(0, 0, -6)),
            Box("arm", -3.4, -3.4, -0.4, 0.5, 2, 1, plate(74), rot=(0, 0, -30)),
        ]
    else:
        upper += [Box("arm", -2.1, -1.4, -1.6, 3, 4, 3, rag(cloth, 75, 1.4, 0.12))]
    fore = [
        Box("fore", -1, -0.6, -1, 2, 5.5, 2, limb(76)),
        Box("fore", -1.6, 0.8, -1.5, 3, 3, 3, (plate(77, around=lines(db, (0, 0.6), (3, 0.6)) + lines(db, (0, 2.4), (3, 2.4)), right=runes(VERDIGRIS, 0.4, 1.05, 2)) if not archer else hide(shade(STRAP, 1.2), 77, around=lines(shade(STRAP, 0.5), (0, 0.6), (3, 1.4), width=0.12) + lines(shade(STRAP, 0.5), (0, 1.6), (3, 2.4), width=0.12)))),
        Box("fore", -1.2, 4.6, -1, 1.5, 1.5, 2, bone(shade(BONE, 0.9), 78, around=[("line", HOLLOW, 0.55 + 0.5 * k, 0.4, 0.55 + 0.5 * k, 1.5, 0.07) for k in range(3)])),
    ] + [Box("fore", -1.15, 5.8, -0.95 + 0.5 * k, 0.5, 1.5, 0.5, bone(BONE, 79 + k, around=[("line", HOLLOW, 0, 0.8, 0.5, 0.8, 0.09)]), rot=((1.5 - k) * 4, 0, -10)) for k in range(4)] + [Box("fore", 0.1, 5.0, -1.1, 0.5, 1.5, 0.5, bone(BONE, 84), rot=(-12, 0, 18))]
    # ---- legs
    thigh = [Box("leg", -1, -0.4, -1, 2, 6.5, 2, limb(85)), Box("leg", -1.6, 0.4, -1.8, 3, 4, 1, plate(86, front=lines(db, (0.3, 0.6), (1.5, 1.4), (2.7, 0.6)) + lines(db, (1.5, 1.4), (1.5, 4)) + [("poly", CLEAR, [(2.2, 4.1), (2.6, 2.9), (3.1, 4.1)])], sides=lines(db, (0, 2), (1, 2.3)))) if not archer else Box("leg", -1.6, 0.0, -1.5, 3, 5.5, 3, rag(shade(cloth, 0.85), 87, 1.6, 0.14))]
    shin = [
        Box("shin", -1, -0.3, -1, 2, 6, 2, limb(88)),
        Box("shin", -1, -0.9, -1.8, 2, 2, 1, plate(89, front=[("disc", db, 1, 1, 0.7), ("disc", BRONZE, 1, 1, 0.45)]) if not archer else bone(BONE, 89)),
        Box("shin", -1.4, 1.2, -1.7, 3, 3.5, 1, plate(90, front=lines(db, (1.5, 0), (1.5, 3.5)) + lines(db, (0.3, 0.7), (2.7, 0.7)) + lines(db, (0.3, 2.8), (2.7, 2.8)))) if not archer else Box("shin", -1.4, 1.6, -1.4, 3, 3, 3, hide(shade(STRAP, 1.2), 90, around=lines(shade(STRAP, 0.5), (0, 0.5), (3, 1.5)) + lines(shade(STRAP, 0.5), (0, 1.7), (3, 2.7)))),
        Box("shin", -1.25, 4.8, -3.0, 2.5, 1, 4, iron(91, top=lines(di, (0, 1), (2.5, 1)) + lines(di, (0, 2), (2.5, 2)))) if not archer else Box("shin", -1.0, 5.1, -2.8, 2, 1, 3.5, bone(BONE, 91, top=[("line", HOLLOW, 0.5 * k, 0, 0.5 * k, 1.8, 0.08) for k in range(1, 4)])),
    ]
    # ---- head
    head = [Box("head", -3, -7, -3, 6, 7, 6, skull_face), Box("head", -2.25, -1.0, -3.3, 4.5, 1, 3, bone(shade(BONE, 0.95), 92, front=[("line", HOLLOW, 0.4 + 0.55 * k, 0, 0.4 + 0.55 * k, 0.5, 0.08) for k in range(8)])), *pair("head", -3.3, -3.6, -3.3, 1, 1, 2.5, bone(BONE, 93), rot=(0, 0, 10))]
    if not archer:
        @fine
        def dome(face, x, y, w, h):
            a, b, across = (x + 0.5) / UNIT, (y + 0.5) / UNIT, w / UNIT
            if face == "bottom":
                return CLEAR
            if face == "front":
                m = abs(a - across / 2)
                if m < 0.55 and b < 5.2:
                    return db if m > 0.32 else BRONZE
                if b > 3.2 - 0.35 * m and m < 2.9:
                    return CLEAR
                if m >= 2.9 and b > 6.6:
                    return CLEAR
            elif face in ("right", "left"):
                front = across - a if face == "right" else a
                if b > (6.6 if front < 2 else 4.8):
                    return CLEAR
                if abs(b - 4.4) < 0.14:
                    return db
            elif b > 5.8:
                return CLEAR
            elif face == "back" and noise(x // 4, y // 4, 97) > 0.8:
                return CLEAR
            if abs(b - 2.4) < 0.16 and face != "top" or face == "top" and abs(a - across / 2) < 0.16:
                return db
            n = noise(x // 3, y // 3, 98) * 0.6 + noise(x // 2, y // 5, 99) * 0.5
            return VERDIGRIS if n > 0.5 else shade(BRONZE, 1 + 0.07 * noise(x // 2, y, 100))
        dome.metal = True
        horn = raw_horn(shade(BONE, 0.62))
        head += [Box("head", -3, -7.4, -3, 6, 7, 6, dome, grow=0.55), Box("head", -0.5, -8.6, -3.6, 1, 1.5, 7, plate(102, sides=[("line", db, k, 0, k, 1.5, 0.1) for k in range(1, 7)])), Box("head", -3.5, -5.4, -3.9, 7, 1, 0.5, iron(103, front=runes(VERDIGRIS, 0.6, 0.1, 6, 1)))]
        # One horn whole, the other broken.
        head += g.horn_line("head", [(-3.2, -5.2, -0.6), (-5.4, -6.4, -1.0), (-6.6, -9.0, -1.6), (-6.2, -11.4, -1.8)], (1.8, 0.3), (1.8, 0.3), horn) + g.horn_line("head", [(-3.2, -5.2, -0.6), (-5.4, -6.4, -1.0), (-6.1, -7.6, -1.2)], (1.8, 1.1), (1.8, 1.1), horn, -1)
    else:
        def hood(ragged):
            inner = rag(cloth, 104, ragged)

            @fine
            def paint(face, x, y, w, h):
                if face == "top":
                    return shade(cloth, 1.05 + 0.1 * noise(x // 2, y, 105))
                if face == "front":
                    u = min(x, w - 1 - x)
                    if y > 6 - 0.02 * (x - w / 2) ** 2 and u > 4:
                        return CLEAR
                return inner(face, x, y, w, h)
            return paint
        head += [Box("head", -3, -7.4, -3, 6, 8.5, 6, hood(1.0), grow=0.6), Box("head", -2.5, -8.4, -1.5, 5, 1.5, 5.5, rag(shade(cloth, 1.1), 106, 0.3), rot=(-10, 0, 0)), Box("head", -1.5, -6.6, 3.4, 3, 4, 1.5, rag(cloth, 107, 0.9), rot=(16, 0, 0)), Box("head", -3.6, -5.2, -4.0, 7, 1, 0.5, iron(108, front=runes(GREEN, 0.6, 0.1, 6, 2)))]
    joints = [
        Joint("hips", None, (0, 12, 0), []), Joint("chest", "hips", (0, -2, 0), chest, whole=(0, 10, 0)), Joint("head", "chest", (0, -10.6, 0), head), Joint("skirt", "hips", (0, -2.4, 0), skirt + tassets),
        *both("arm", "chest", (-3.9, -8.2, 0), upper, other=False), *both("fore", "arm", (-0.5, 5.0, 0), fore),
        *both("leg", "hips", (-1.7, 0, 0), thigh, other=False), *both("shin", "leg", (0, 6, 0), shin),
    ]
    if not archer:
        steel = rusted(hexc("#6B7072"), hexc("#6A4A35"), 111, sides=lines(hexc("#33373A"), (0, 1), (20, 1), width=0.2))
        joints.append(Joint("sword", "right_fore", (-0.4, 5.6, 0), [
            Box("sword", -0.5, -0.5, -1.5, 1, 1, 4, leather), Box("sword", -0.75, -0.75, 2.3, 1.5, 1.5, 1.5, plate(112)), Box("sword", -0.75, -2.5, -2.4, 1.5, 5, 1, plate(113, front=lines(db, (0.75, 0), (0.75, 5)))),
            Box("sword", -0.25, -1, -9.3, 0.5, 2, 7, steel), Box("sword", -0.25, -0.75, -13.7, 0.5, 1.5, 4.5, steel), Box("sword", -0.25, -0.35, -15.6, 0.5, 1, 2, steel, rot=(14, 0, 0)), Box("sword", -0.25, -1.4, -7.2, 0.5, 0.5, 1, steel, rot=(40, 0, 0)),
        ]))
        wood = hexc("#4A3A2A")

        @fine
        def round_shield(face, x, y, w, h):
            if face not in ("right", "left"):
                return CLEAR
            u, r = x - w / 2 + 0.5, math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5)
            if r > w / 2 or r > w / 2 - 3 and noise(int(math.atan2(y - h / 2, u) * 3), 1, 121) > 0.72:
                return CLEAR
            if face == "right":
                return shade(wood, (0.5 if x % 6 == 0 else 0.85) + 0.08 * noise(x, y // 4, 122))
            if r > w / 2 - 2.6:
                return db if r < w / 2 - 1.9 else shade(BRONZE, 1 + 0.12 * noise(x // 2, y // 2, 123))
            if r < 6.4:
                return db if r > 5.4 else VERDIGRIS if r < 2 else shade(BRONZE, 1.1)
            for k in range(4):
                a = math.radians(45 + 90 * k)
                if near(u, y - h / 2 + 0.5, 5 * math.cos(a), 5 * math.sin(a), 24 * math.cos(a), 24 * math.sin(a)) < 1.1:
                    return shade(IRON, 1.1)
            if abs(r - 13.5) < 0.6:
                return VERDIGRIS
            return shade(wood, (0.5 if x % 6 == 0 else 1.0) + 0.10 * noise(x // 2, y // 5, 124))
        joints.append(Joint("shield", "left_fore", (1.1, 2.0, 0), [Box("shield", 0.6, -5.5, -5.5, 0.5, 11, 11, round_shield), Box("shield", 0.9, -1.5, -1.5, 1, 3, 3, plate(125, left=[("disc", db, 1.5, 1.5, 1.1), ("disc", BRONZE, 1.5, 1.5, 0.8)])), Box("shield", -0.3, -2, -0.5, 1, 4, 1, leather)]))
    else:
        horn = raw_horn(hexc("#4B4238"))
        # Across the arm: upright once it is raised. The string is drawn by two halves that pivot at the tips, and pulled with the arrow.
        bow = [Box("bow", -0.5, -0.5, -1.5, 1, 1, 3, leather)]
        for up in (-1, 1):
            bow += g.horn_line("bow", [(0, 0.2, 1.2 * up), (0, 1.3, 4.2 * up), (0, 0.7, 7.0 * up), (0, -1.2, 9.4 * up), (0, -0.8, 10.6 * up)], (1.0, 0.5), (1.3, 0.4), horn)
            bow.append(Box("bow", -0.75, 0.6, 3.6 if up > 0 else -4.6, 1.5, 1.5, 1, plate(132)))
        string = lambda up: [Box("string", -0.25, -0.25, 0 if up < 0 else -10.5, 0.5, 0.5, 10.5, lambda *a: GREEN, grow=(-0.14, -0.14, 0.05))]
        shaft = [Box("arrow", -0.25, 0, -0.25, 0.5, 12, 0.5, bone(hexc("#5D4A33"), 133), grow=(-0.05, 0, -0.05)), Box("arrow", -0.5, 11.6, -0.25, 1, 2, 0.5, lambda *a: GREEN), Box("arrow", -0.25, 0.2, -0.75, 0.5, 2, 1.5, rag(hexc("#39433F"), 134, 0.3))]
        joints += [Joint("bow", "left_fore", (0.4, 5.6, 0), bow), Joint("string_top", "bow", (0, -0.8, -10.5), string(-1)), Joint("string_low", "bow", (0, -0.8, 10.5), string(1)), Joint("arrow", "bow", (0, -0.8, 0), shaft)]
    return joints


# ---------------------------------------------------------------------------------------------------------------- Fenris
DARK, COAT, PALE = hexc("#1A1B1F"), hexc("#2D2E34"), hexc("#4C4D54")
GUM, FANG, FLESH = hexc("#3A1B1E"), hexc("#D8D0B4"), hexc("#1E2A26")


def fenris():
    """At half its size (the renderer doubles it): 21 units at the shoulder. Locks of fur over the hide, a flank torn open where the green fire shows."""
    f = lambda seed, ragged=0.0, light=1.0, **k: fur(DARK, COAT, PALE, seed, ragged, light, **k)
    nose, claw = panel(hexc("#0E0F11")), bone(hexc("#8D8676"), 201)

    def tufts(part, spots, size, seed, lean, light=1.0, spread=0.0):
        """Locks standing out of the coat, a pair for each spot."""
        out = []
        for k, (x, y, z) in enumerate(spots):
            out += pair(part, x, y, z, *size, f(seed + k, 1.4, light), rot=(lean, spread, 8 + 5 * (k % 3)))
        return out

    # ---- chest and shoulders
    chest = [
        Box("chest", -4.5, -4.5, -5.5, 9, 10, 10, f(1)), Box("chest", -5, -3.5, -4.8, 10, 7, 7.5, f(2, 1.2)), Box("chest", -4, 4.6, -5.2, 8, 3, 8, f(3, 1.6, 0.8)),
        Box("chest", -3, -6.2, -4.6, 6, 3, 9, f(4, 0, 0.85)),
        Box("chest", -3.5, -3.0, -7.2, 7, 9, 3, f(5, 2.0, 1.15), rot=(-10, 0, 0)), Box("chest", -2.5, -1.0, -8.2, 5, 8.5, 2, f(6, 2.4, 1.3), rot=(-14, 0, 0)),
    ]
    chest += tufts("chest", [(-5.6, -3.4, -5.6), (-5.7, -1.6, -3.0), (-5.6, -3.8, -0.4)], (1, 6.5, 3.5), 10, 10)
    # The mane along the spine, standing up when he bristles.
    ridge = []
    for k in range(6):
        ridge += [Box("ridge", -1.5 + 0.25 * (k % 2), -3.4 + 0.15 * k, -4.8 + 2.4 * k, 2.5, 4, 2, f(20 + k, 0.0, 0.7), rot=(-68, 0, 5 * (-1) ** k))]
        ridge += pair("ridge", -2.8, -2.2 + 0.15 * k, -4.4 + 2.4 * k, 1.5, 3.5, 2, f(30 + k, 0.0, 0.85), rot=(-72, 0, -20))
    # ---- belly and hindquarters
    wound = [("poly", FLESH, [(1.6, 1.2), (4.0, 0.6), (6.8, 1.8), (7.4, 4.0), (5.0, 6.2), (2.2, 5.4)])] + [("line", BONE, 2.0 + 1.35 * k, 1.5 + 0.1 * k, 2.6 + 1.3 * k, 5.4, 0.30) for k in range(4)] + [("line", GREEN, 2.7 + 1.35 * k, 2.2, 3.1 + 1.3 * k, 4.8, 0.17) for k in range(3)]
    rump = [
        Box("rump", -3.75, -4.4, -1.5, 7.5, 8.5, 8, f(40, right=wound, left=[("poly", FLESH, [(2, 2), (4.4, 1.6), (4.8, 3.4), (2.8, 4)]), ("line", GREEN, 2.6, 2.6, 4.2, 2.8, 0.14)])),
        Box("rump", -3.5, 3.4, -1.2, 7, 2.5, 7.5, f(41, 1.8, 0.8)), Box("rump", -3.25, -5.2, 0, 6.5, 2, 9, f(42, 0, 0.85)),
        Box("rump", -4, -4.6, 5.0, 8, 8, 5.5, f(43)), Box("rump", -2.5, -3.6, 9.6, 5, 6, 1.5, f(44, 1.2)),
    ]
    rump += tufts("rump", [(-4.6, -3.2, 5.2), (-4.5, -2.6, 8.0)], (1, 6, 3), 45, 12)
    # ---- neck and head
    neck = [Box("neck", -3.25, -4, -6.0, 6.5, 8, 8, f(50)), Box("neck", -2.5, -4.9, -5.4, 5, 2, 8, f(51, 0, 0.8)), Box("neck", -2.75, 3.0, -5.6, 5.5, 4, 6, f(52, 2.0, 1.25))]
    neck += tufts("neck", [(-4.4, -4.2, -4.8), (-4.6, -3.2, -2.0)], (1.5, 8, 3), 53, 14, 1.05) + tufts("neck", [(-3.6, 1.6, -5.6)], (1.5, 5, 3), 57, 8, 1.2)

    @fine
    def brow(face, x, y, w, h):
        base = f(60)
        if face in ("right", "left"):                         # the corner of the eye goes round
            m = w - 1 - x if face == "right" else x
            if m < 3.4 and 8.0 + m * 0.3 <= y < 11.2 - m * 0.5:
                return GREEN
            if m < 6 and 6.4 <= y < 13.0 - m * 0.5:
                return shade(DARK, 0.6)
        if face != "front":
            return base(face, x, y, w, h)
        m = abs(x - w / 2 + 0.5)
        lid = 8.0 + (12 - m) * 0.40
        if 7.0 < m and lid <= y < lid + 3.2:
            return GREEN
        if 5.6 < m and lid - 1.8 <= y < lid + 5.0:
            return shade(DARK, 0.6)
        return base(face, x, y, w, h)
    scar = lines(hexc("#7C6A66"), (0.8, 0.2), (1.6, 2.2), width=0.12)
    head = [
        Box("head", -3.25, -4.0, -4.5, 6.5, 6, 5.5, brow), Box("head", -2.5, -4.7, -4.0, 5, 1.5, 5, f(61, 0, 0.85)),
        *pair("head", -3.6, -3.7, -5.0, 3, 1.5, 1.5, f(62, 0, 0.75), rot=(14, 0, 15)),
        # The muzzle, longer than high, creased where he snarls.
        Box("head", -2, -1.7, -10.0, 4, 2.5, 6, f(64, 0, 1.1, sides=[("line", DARK, 1.0 + k * 0.8, 0.2, 1.6 + k * 0.8, 1.6, 0.13) for k in range(4)] + scar, front=lines(DARK, (2, 0), (2, 2.5), width=0.12)), rot=(3, 0, 0)),
        Box("head", -1.5, -2.3, -9.2, 3, 1, 5.5, f(65, 0, 0.8, top=[("line", DARK, 0.4, 2.6 + 0.8 * k, 2.6, 2.6 + 0.8 * k, 0.12) for k in range(3)]), rot=(7, 0, 0)),
        Box("head", -1, -2.0, -10.6, 2, 1.5, 1.5, panel(hexc("#101113"), front=[("disc", hexc("#030303"), 0.5, 0.8, 0.28), ("disc", hexc("#030303"), 1.5, 0.8, 0.28)])),
        Box("head", -2.2, 0.4, -9.7, 4.5, 0.5, 6, panel(GUM), grow=(-0.05, 0, 0)),
    ]
    head += pair("head", -2.2, 0.6, -9.9, 0.5, 2, 1, bone(FANG, 202), rot=(-6, 0, 3)) + pair("head", -2.15, 0.7, -7.9, 0.5, 1, 0.5, bone(FANG, 203)) + pair("head", -2.15, 0.7, -6.7, 0.5, 1.5, 1, bone(FANG, 204)) + pair("head", -2.15, 0.7, -5.4, 0.5, 1, 0.5, bone(FANG, 205))
    head += [Box("head", -1.4 + 0.65 * k, 0.7, -10.0, 0.5, 1, 0.5, bone(shade(FANG, 0.7), 206 + k), grow=(-0.05, -0.2, 0)) for k in range(5)]
    head += pair("head", -2.45, -0.2, -9.6, 0.5, 1.5, 6, f(72, 0.5, 1.2), rot=(0, 0, 4)) + [Box("head", -1.75, -0.3, -10.25, 3.5, 1, 0.5, f(73, 0.4, 1.2))]
    head += pair("head", -4.2, -2.6, -3.6, 1.5, 5, 2, f(66, 1.2, 1.15), rot=(6, 14, 8)) + pair("head", -4.0, -1.0, -1.8, 1.5, 5.5, 2.5, f(67, 1.6), rot=(10, 8, 12))
    ears = [Box("ear", -1.25, -1.5, -0.5, 2.5, 2, 1, f(68, 0, 0.8, front=[("poly", GUM, [(0.6, 2), (0.9, 0), (1.7, 0), (2.0, 2)])])), Box("ear", -0.9, -3.2, -0.45, 2, 2, 1, f(69, 0, 0.8, front=[("poly", GUM, [(0.5, 2), (0.9, 0), (1.2, 0), (1.5, 2)])]), rot=(0, 0, 4)), Box("ear", -0.5, -4.4, -0.3, 1, 1.5, 0.5, f(74, 0, 0.7), rot=(0, 0, 10)), Box("ear", 0.6, -1.4, -0.3, 1, 2.5, 1, f(75, 0.6, 1.1), rot=(0, 0, 14))]
    jaw = [Box("jaw", -1.75, 0, -5.4, 3.5, 1.5, 5.5, f(70, 0.6, 1.2)), Box("jaw", -1.5, -0.3, -5.2, 3, 0.5, 5, panel(GUM)), Box("jaw", -0.75, -0.6, -4.8, 1.5, 0.5, 4, panel(hexc("#6A2A30")), rot=(4, 0, 0)), Box("jaw", -2.5, 0, -1.5, 5, 2.5, 2.5, f(71, 1.4))]
    jaw += pair("jaw", -1.7, -1.6, -5.3, 0.5, 2, 0.5, bone(FANG, 210), rot=(8, 0, -3)) + [b for k in range(3) for b in pair("jaw", -1.65, -0.9, -4.0 + 1.1 * k, 0.5, 1, 0.5, bone(FANG, 211 + k))] + [Box("jaw", -0.95 + 0.5 * k, -0.7, -5.4, 0.5, 1, 0.5, bone(shade(FANG, 0.7), 215 + k), grow=(-0.05, -0.15, 0)) for k in range(4)]

    # ---- legs
    def paw(part, y):
        toes = []
        for k in range(4):
            toes += [Box(part, -1.85 + 0.93 * k, y - 0.1, -3.0, 1, 1.5, 2, f(80 + k, 0, 1.05), rot=(0, 0, 0)), Box(part, -1.6 + 0.93 * k, y + 0.5, -4.0, 0.5, 1, 1.5, claw, rot=(20, 0, 0))]
        return [Box(part, -1.75, y - 0.5, -1.6, 3.5, 2, 3.5, f(84))] + toes
    shoulder = [Box("arm", -1.75, -2.5, -2.25, 3.5, 7.5, 4.5, f(85)), Box("arm", -2.4, -2.8, -2.0, 1.5, 6.5, 4, f(86, 1.6, 1.1), rot=(0, 0, 5)), Box("arm", -1.5, 2.6, -1.75, 3, 4, 3.5, f(87)), Box("arm", -1.0, 3.4, 1.0, 2, 3.5, 1.5, f(88, 1.4), rot=(10, 0, 0))]
    wrist = [Box("fore", -1.25, -0.5, -1.25, 2.5, 6.5, 2.5, f(89, right=[("line", GREEN, 0.6, 1.0, 1.5, 2.4, 0.1), ("line", GREEN, 1.5, 2.4, 1.1, 3.8, 0.1)])), Box("fore", -0.75, 0, 0.7, 1.5, 4.5, 1.5, f(90, 1.6), rot=(6, 0, 0)), Box("fore", -1.5, 3.6, -1.5, 3, 2, 3, f(91, 0.8, 1.1))] + paw("fore", 5.5)
    thigh = [Box("leg", -1.75, -3, -2.5, 3.5, 8, 6, f(92), rot=(-8, 0, 0)), Box("leg", -2.4, -2.6, -2.0, 1.5, 7, 5, f(93, 1.8, 1.1), rot=(-8, 0, 4)), Box("leg", -1.5, 3.2, -2.6, 3, 4, 3.5, f(94), rot=(-14, 0, 0))]
    hock = [Box("shin", -1.25, -0.8, -1.2, 2.5, 5, 2.5, f(95), rot=(34, 0, 0)), Box("shin", -1, 2.4, 0.9, 2, 4.5, 2, f(96), rot=(-6, 0, 0)), Box("shin", -0.75, 1.0, 2.0, 1.5, 3, 1.5, f(97, 1.2), rot=(12, 0, 0)), *[b for b in paw("shin", 5.5)]]
    # ---- tail
    tail = [Box("tail", -1.25, -1.25, 0, 2.5, 2.5, 6, f(98)), *pair("tail", -1.9, -1.2, 1.0, 1, 3.5, 5, f(99, 1.4), rot=(0, 0, 14))]
    middle = [Box("tail_2", -1.75, -1.5, -0.5, 3.5, 3.5, 6, f(100)), Box("tail_2", -1.25, 0.6, 0, 2.5, 3.5, 5.5, f(101, 2.0)), *pair("tail_2", -2.4, -1.3, 0.2, 1, 4, 5, f(102, 1.6), rot=(0, 0, 12))]
    end = [Box("tail_3", -1.25, -1.25, -0.4, 2.5, 3, 5, f(103)), Box("tail_3", -0.75, -0.75, 3.8, 1.5, 2, 3, f(104, 0.6, 0.8)), Box("tail_3", -1, 0.8, 0, 2, 2.5, 4.5, f(105, 1.6))]
    return [
        Joint("body", None, (0, 9.5, 0), []), Joint("chest", "body", (0, 0, -4), chest), Joint("ridge", "body", (0, -4.6, -2), ridge), Joint("rump", "body", (0, 0.4, 2), rump),
        Joint("neck", "chest", (0, -2.6, -5.0), neck), Joint("head", "neck", (0, -2.2, -5.6), head), *both("ear", "head", (-2.2, -4.0, -1.0), ears, other=False), Joint("jaw", "head", (0, 0.9, -4.2), jaw),
        *both("arm", "chest", (-3.6, 1.6, -2.0), shoulder, other=False), *both("fore", "arm", (0, 6.4, 0.2), wrist),
        *both("leg", "rump", (-2.9, 1.2, 7.2), thigh, other=False), *both("shin", "leg", (0, 6.4, -1.2), hock),
        Joint("tail", "rump", (0, -2.6, 10.2), tail), Joint("tail_2", "tail", (0, 0, 5.6), middle), Joint("tail_3", "tail_2", (0, 0.3, 5.2), end),
    ]


# ---------------------------------------------------------------------------------------------------------------- her blades
def blades():
    """Those that come out of the ground (feet at y 24, like a body), and the one she throws, along -z."""
    def edged(core):
        """Two pale edges, a dark ridge; the great one has its green line."""
        dark, pale = hexc("#22282C"), hexc("#6B7880")

        @fine
        def paint(face, x, y, w, h):
            if face in ("top", "bottom"):
                return dark
            if face in ("right", "left"):
                return shade(pale, 0.85)
            a = min(x, w - 1 - x)
            if core and abs(x - (w - 1) / 2) < (1.1 if w > 5 else 0.6) and w > 2:
                return LINE
            return pale if a == 0 else shade(dark, 1.25 if x < w / 2 else 0.8)
        paint.raw = True
        return paint

    def shard(part, height, wide, core, seed):
        """One long blade: straight, keeps its width, then the point; notches that point up along both edges."""
        lean, thick = 0.02 * height * (-1) ** seed, max(0.7, wide * 0.36)
        out = g.horn_line(part, [(0, 0.8, 0), (lean, -height * 0.58, 0)], (wide, wide * 0.80), (thick, thick * 0.8), edged(core), steps=3, bend=False)
        out += g.horn_line(part, [(lean, -height * 0.58, 0), (0, -height, 0)], (wide * 0.74, 0.12), (thick * 0.75, 0.12), edged(core), steps=6, bend=False)
        for up, side, long in ((0.16, 1, 1.0), (0.30, -1, 1.25), (0.47, 1, 1.1), (0.60, -1, 0.8)):
            x = (lean * up / 0.58 if up < 0.58 else lean * (1 - up) / 0.42) + side * wide * (0.40 if up < 0.55 else 0.26)
            out += g.horn_line(part, [(x, -height * up + 1, 0), (x + side * wide * 0.42 * long, -height * up - wide * 0.75 * long, 0)], (wide * 0.42, 0.12), (thick * 0.6, 0.12), edged(False), steps=3, bend=False)
        return out
    joints = [Joint("ground", None, (0, 24, 0), [])]
    for k, (x, z, height, wide, lean, turn) in enumerate(((0, 0, 32, 3.6, 2, 10), (-3.0, 1.4, 21, 2.6, -13, 34), (3.2, -0.8, 24, 2.8, 14, -24), (1.4, 3.2, 14, 2.0, 7, 80), (-1.8, -3.0, 12, 1.8, -8, -70))):
        j = Joint(f"shard_{k}", "ground", (x, 0, z), shard("shard", height, wide, k == 0, k))
        j.turn = (0, turn, lean)
        joints.append(j)
    stone = panel(hexc("#1C2023"), top=lines(LINE, (0, 1), (2, 1), width=0.1))
    joints[0].boxes = pair("ground", -3.4, -1, -1.6, 2, 1.5, 2.5, stone, rot=(0, 20, -18)) + [Box("ground", -1, -0.8, -3.6, 2.5, 1.5, 1.5, stone, rot=(16, -12, 0)), Box("ground", -0.6, -0.8, 2.4, 2, 1.5, 1.5, stone, rot=(-18, 9, 0))]
    thrown = Joint("thrown", None, (0, 0, 0), [b for b in necrosword((0, 0, 0))])
    for b in thrown.boxes:                                        # its middle at the origin
        b.pos = (b.pos[0], b.pos[1], b.pos[2] + 9)
    return joints + [thrown]


# ---------------------------------------------------------------------------------------------------------------- output
BODIES = {"hela": hela, "dead_warrior": dead, "dead_archer": lambda: dead(True), "fenris": fenris, "hela_blades": blades}
RELAXED = {"right_arm": (0, 0, 6), "left_arm": (0, 0, -6), "right_fore": (-14, 0, 0), "left_fore": (-14, 0, 0)}
FOLDED = [f"{side}_{name}" for name in g.ANTLERS for side in ("right", "left")] + ["cowl"]
POSES = {
    "hela": (RELAXED, FOLDED),
    "hela_crowned": ({**RELAXED, "right_arm": (-62, -14, 10), "right_fore": (-22, 0, 0), "left_arm": (-20, 0, -28), "right_leg": (8, 0, 3), "left_leg": (-8, 0, -3), "cape": (8, 0, 0)}, ["hair", "right_lock", "left_lock", "mane"]),
    "dead_warrior": ({"right_arm": (-30, 0, 8), "right_fore": (-40, 0, 0), "left_arm": (-38, 28, 0), "left_fore": (-52, 0, 40), "right_leg": (14, 0, 2), "left_leg": (-14, 0, -2), "head": (4, 0, 0)}, []),
    "dead_archer": ({"left_arm": (-86, 4, 0), "left_fore": (0, 0, 0), "right_arm": (-88, -34, 0), "right_fore": (0, 0, 60), "right_leg": (10, 0, 2), "left_leg": (-10, 0, -2)}, []),
    "fenris": ({"neck": (-16, 0, 0), "head": (18, 0, 0), "jaw": (22, 0, 0), "tail": (-34, 0, 0), "tail_2": (-8, 0, 0), "right_arm": (10, 0, 0), "left_arm": (-10, 0, 0), "right_leg": (-8, 0, 0), "left_leg": (8, 0, 0)}, []),
    "hela_blades": ({}, ["thrown"]),
}


def matrix(degrees):
    a, b, c = np.radians(degrees)
    rx = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
    ry = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
    rz = np.array([[np.cos(c), -np.sin(c), 0], [np.sin(c), np.cos(c), 0], [0, 0, 1]])
    return rz @ ry @ rx


def cloud(joints, pose=None, hidden=()):
    """Every pixel of the body in that pose, as points in space."""
    import preview_suits as view
    world, points, colours, gone = {}, [], [], set(hidden)
    g.PIVOTS["_"] = [(0, 0, 1)]
    for j in joints:
        up, at = world.get(j.parent, (np.eye(3), np.zeros(3)))
        turn = matrix((pose or {}).get(j.name, getattr(j, "turn", (0, 0, 0))))
        world[j.name] = up @ turn, at + up @ np.array(j.at, float)
        if j.parent in gone:
            gone.add(j.name)
        if j.name in gone or not j.boxes:
            continue
        parts = [b.part for b in j.boxes]
        for b in j.boxes:
            b.part = "_"
        p, c = view.cloud(j.boxes)
        for b, part in zip(j.boxes, parts):
            b.part = part
        if getattr(j, "mirror", False):
            p = p * (-1, 1, 1)
        m, at = world[j.name]
        points.append(p @ m.T + at)
        colours.append(c)
    return np.concatenate(points), np.concatenate(colours)


def shot(points, colours, yaw, pitch=0.0, scale=11, w=30, h=40, top=-14):
    p = points @ matrix((pitch, 0, 0)).dot(matrix((0, yaw, 0))).T
    x, y = ((p[:, 0] + w / 2) * scale).astype(int), ((p[:, 1] - top) * scale).astype(int)
    ok = (x >= 0) & (x < w * scale) & (y >= 0) & (y < h * scale)
    order = np.argsort(-p[ok, 2], kind="stable")
    img = np.full((int(h * scale), int(w * scale), 3), 122, np.uint8)
    img[y[ok][order], x[ok][order]] = np.clip(colours[ok][order], 0, 255)
    return img


def neighbours():
    """Ultron and a suit, to stand beside."""
    import preview_suits as view
    import ultron_bodies as u
    g.GLOWING.add(u.RED)
    out = []
    for boxes, name in ((u.body(*u.LOOKS["ultron"])["all"], "ultron"), ([b for bs in g.SUITS["mark7"]().values() for b in bs] + view.wearer(), "mark7")):
        g.paint_boxes(name, boxes)
        out.append(view.cloud(boxes))
    return out


def write(name, joints):
    seen, boxes = set(), []
    for j in joints:
        for b in j.boxes:
            if id(b) not in seen:
                seen.add(id(b))
                boxes.append(b)
    height = g.pack(boxes)
    g.paint_boxes("body", boxes)
    art = np.zeros((height * UNIT, g.ATLAS_W * UNIT, 4), np.uint8)
    for b in boxes:
        for side, area in b.faces().items():
            u, v, tex = int((area[0] + b.uv[0]) * UNIT), int((area[1] + b.uv[1]) * UNIT), b.tex[side]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    OUT.mkdir(parents=True, exist_ok=True)
    Image.fromarray(art).save(OUT / f"{name}.png", optimize=True)
    lit = np.zeros(art.shape[:2], bool)
    for c in (LINE, GREEN):
        lit |= (art == c).all(-1)
    Image.fromarray(np.where(lit[..., None], art, 0).astype(np.uint8)).save(OUT / f"{name}_glow.png", optimize=True)
    out = {"texture_size": [g.ATLAS_W, height], "joints": []}
    for j in joints:
        entry = {"name": j.name, "at": [round(v, 3) for v in j.at], "boxes": [{k: ([round(n, 3) for n in v]) for k, v in b.to_json().items()} for b in j.boxes]}
        if j.parent:
            entry["parent"] = j.parent
        if getattr(j, "mirror", False):
            entry["mirror"] = True
        if getattr(j, "turn", None):
            entry["turn"] = list(j.turn)
        out["joints"].append(entry)
    path = g.ASSETS / "mob_models" / f"{name}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(out) + "\n", encoding="utf-8", newline="\n")
    print(name, len(boxes), "boxes, atlas", g.ATLAS_W, "x", height)


def main():
    g.GLOWING.update((LINE, GREEN))
    asked = [a for a in sys.argv[1:] if a in BODIES] or list(BODIES)
    rows = []
    for name in asked:
        joints = BODIES[name]()
        write(name, joints)
        for look, (pose, hidden) in POSES.items():
            if look != name and look != name + "_crowned":
                continue
            p, c = cloud(joints, pose, hidden)
            wolf = name == "fenris"
            rows.append(np.concatenate([shot(p, c, yaw, scale=11 if not wolf else 7, w=36 if not wolf else 56, h=44 if not wolf else 36, top=-19 if not wolf else -10) for yaw in (0, 40, 90, 180)], 1))
    wide = max(r.shape[1] for r in rows)
    rows = [np.pad(r, ((0, 0), (0, wide - r.shape[1]), (0, 0)), constant_values=122) for r in rows]
    out = g.ROOT / "build" / "hela.png"
    Image.fromarray(np.concatenate(rows)).save(out)
    print(out)


if __name__ == "__main__":
    main()
