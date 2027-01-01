"""3D suit models: geometry AND texture of the worn armour, from one description.

Each suit is a list of boxes attached to the vanilla humanoid parts (right limbs only: left ones are mirrored).
Outputs, per suit:
    assets/mcu/suit_models/<suit>.json                 boxes by slot and part, read by client SuitModelLoader
    assets/mcu/textures/entity/suit/<suit>.png         packed texture, 4 texels per model unit (see suit_finish.py)
    assets/mcu/textures/entity/suit/<suit>_emissive.png  what glows in the dark (eyes, repulsors)
    assets/mcu/textures/entity/suit/<suit>_mask.png, _swarm.png, _holes.png, _rim.png, _circuits.png, _circuits_lit.png  for those made of nanites,
                                                       see nanites(), holes() and circuits()

Units are model pixels (1/16 block), relative to the part's pivot: -y is up, -z is the front, -x the wearer's right.
Base boxes keep the vanilla limb sizes and reuse the painters of gen_suit_textures.py.
Usage: python tools/gen_suit_models.py [suit...]
"""
import json
import math
import sys

import numpy as np
from PIL import Image

from gen_placeholder_textures import CLEAR, ROOT, write_png
from gen_suit_textures import ARC, BLACK, CYAN, EYE, PAL, TI, TI_DARK, hexc, metal, noise, shade
from suit_finish import SCALE, coarse, fine, finish, inside, near

ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu"
PX = 2                      # painted texels per unit, doubled by suit_finish; box sizes must be multiples of 1/PX
ATLAS_W = 128               # units
METAL = ("mark", "prototype", "nano")     # suits of metal all over: sheen on every box
EYE_RED = hexc("#FF4A32")     # lenses of the mask of the Guardians
EYE_STAR = hexc("#FFC766")    # the light of the star
GLOWING = {EYE, ARC, CYAN, EYE_RED, EYE_STAR}  # exact colours copied to the emissive texture
VEIN = hexc(PAL["black_panther"]["vein"])
REACTOR_OFF = shade(CYAN, 0.35)     # the light itself is ArcReactorLayer; icons show it lit
GLOWS_AS = {VEIN: hexc(PAL["black_panther"]["glow"])}   # dull by day, another colour once charged


class Box:
    """paint(face, x, y, w, h) -> colour, in texels; faces are named from the wearer's point of view."""

    def __init__(self, part, x, y, z, w, h, d, paint, grow=0.0, rot=None):
        for v in (w, h, d):
            assert v * PX == int(v * PX), f"size {v} is off the texel grid"
        self.part, self.pos, self.size, self.paint = part, (x, y, z), (w, h, d), paint
        self.grow = grow if isinstance(grow, tuple) else (grow,) * 3
        self.rot = rot      # (xDeg, yDeg, zDeg) around the box centre

    def faces(self):
        """Vanilla box-UV layout: face -> (u, v, width, height) relative to the box's origin, in units."""
        w, h, d = self.size
        return {"top": (d, 0, w, d), "bottom": (d + w, 0, w, d), "right": (0, d, d, h), "front": (d, d, w, h),
                "left": (d + w, d, d, h), "back": (2 * d + w, d, w, h)}

    def to_json(self):
        out = {"uv": list(self.uv), "from": list(self.pos), "size": list(self.size)}
        if any(self.grow):
            out["grow"] = list(self.grow)
        if self.rot:
            out["rotation"] = list(self.rot)
        return out


def plate(colour, seed=0, face_light=True):
    """Metal plate: lit upper edge, dark lower edge, brushed grain; top faces brighter, undersides darker."""
    def paint(face, x, y, w, h):
        c = metal(colour, x, y, seed, 0.05)
        if face == "top":
            return shade(c, 1.12)
        if face == "bottom":
            return shade(c, 0.6)
        if y == 0 and h > 2:
            return shade(c, 1.2)
        if (y == h - 1 and h > 2) or (w > 3 and x in (0, w - 1)):
            return shade(c, 0.74)
        return c
    paint.metal = True
    return paint


def within(points, x, y):
    """Whether (x, y) is in a polygon of any shape."""
    odd = False
    for (x1, y1), (x2, y2) in zip(points, points[1:] + points[:1]):
        if (y1 > y) != (y2 > y) and x < x1 + (y - y1) * (x2 - x1) / (y2 - y1):
            odd = not odd
    return odd


def panel(colour, **faces):
    """Metal plate with drawings on its faces, in units from the top left corner of the face; the last one drawn wins.

    ("line", colour, x1, y1, x2, y2[, half width])   ("poly", colour, points)   ("disc", colour, x, y, radius)
    A name ending in _m mirrors its drawings: x is then the distance to the nearest side.
    """
    drawn, under = drawings(faces), colour if {"bottom", "bottom_m"} & set(faces) else shade(colour, 0.6)

    @fine
    def paint(face, x, y, w, h):
        c = drawn(face, x, y, w, h)
        return c if c is not BARE else under if face == "bottom" else colour
    paint.metal = True
    return paint


BARE = object()     # nothing drawn there; None is a hole


def drawings(faces):
    """What panel and sewn draw: the colour under a pixel, or BARE where the plate itself shows."""
    marks = {}
    for name, shapes in faces.items():
        for face in SIDES.get(name.removesuffix("_m"), (name.removesuffix("_m"),)):
            marks.setdefault(face, []).extend((name.endswith("_m"), s) for s in shapes)

    def drawn(face, x, y, w, h):
        a, b = (x + 0.5) / (PX * SCALE), (y + 0.5) / (PX * SCALE)
        for mirrored, (kind, c, *how) in reversed(marks.get(face, ())):
            u = min(a, w / (PX * SCALE) - a) if mirrored else a
            if kind == "line":
                hit = near(u, b, *how[:4]) <= (how[4] if len(how) > 4 else 0.16)
            elif kind == "poly":
                hit = within(how[0], u, b)
            else:
                hit = math.hypot(u - how[0], b - how[1]) <= how[2]
            if hit:
                return c
        return BARE
    return drawn


SIDES = {"sides": ("right", "left"), "around": ("front", "right", "left", "back")}


def rect(colour, x0, y0, x1, y1):
    return "poly", colour, [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]


def seam(colour):
    return shade(colour, 0.42)


class Colours:
    def __init__(self, main, trim):
        self.main, self.trim = main, trim


# ------------------------------------------------------------------------------------------------ Mark II, Mark III
def mark3():
    p = PAL["mark3"]
    return classic(Colours(hexc(p["red"]), hexc(p["gold"])))


def mark2():
    """Same silhouette as the Mark III it became, in bare brushed metal."""
    silver = hexc(PAL["mark2"]["silver"])
    return classic(Colours(shade(silver, 0.92), shade(silver, 1.14)))


def helmet(s, chin=None, notch=None, ridge=True):
    """The faceplate covers the whole forehead, up to a notch on the crown; two thin level eyes, cheeks closing on the jaw."""
    red, gold = s.main, s.trim
    r, d, dark = panel(red), seam(red), seam(gold)
    notch, chin = notch or red, chin or red

    @fine
    def mask(face, x, y, w, h):
        """28 x 30."""
        if face != "front":
            return shade(gold, 0.85)
        m = min(x, w - 1 - x) + 0.5
        jaw = 0 if y < 16 else (y - 16) * 0.42
        if m < jaw or m < 2.5 - y:
            return red
        if m < jaw + 1 and y > 16:
            return dark
        if m > 10 and y < 6:
            return notch if m > 11 and y < 5 else dark
        eye = y - 14
        if 2.5 <= m <= 9.5 and 0 <= eye < 2:
            return EYE
        if eye == -1 or m < 2.5 and 0 <= eye < 2:
            return shade(gold, 0.26)
        if abs(m - 7 + y * 0.35) < 0.55 and 3 < y < 11:
            return shade(gold, 0.72)                                        # temples
        if m > 9.5 and 0 <= eye < 2:
            return shade(gold, 0.42)                                        # bridge of the nose
        return shade(gold, 1.12) if 9 < y < 13 else shade(gold, 0.86) if eye == 2 else gold
    mask.metal = True

    crown = panel(red, back=[("line", d, 4, 0.4, 4, 5.6), ("line", d, 0.6, 5.6, 7.4, 5.6)], top=[("line", d, 2.4, 0, 2.4, 8), ("line", d, 5.6, 0, 5.6, 8)],
                  sides=[("line", d, 0, 5.8, 8, 5.8), ("line", d, 2.4, 0, 2.4, 5.8)])
    ear = panel(red, sides=[("disc", d, 1.5, 1.5, 1.3), ("disc", red, 1.5, 1.5, 0.85), ("disc", d, 1.5, 1.5, 0.3)])
    return [
        Box("head", -4, -8, -4, 8, 8, 8, crown, grow=(0.45, 0.45, 0.5)),
        Box("head", -3.5, -8.3, -5.1, 7, 7.5, 1, mask),
        Box("head", -4.7, -4.8, -4.9, 1, 4.5, 2, r), Box("head", 3.7, -4.8, -4.9, 1, 4.5, 2, r),        # jaw
        Box("head", -2, -1.3, -5.3, 4, 1.5, 1, panel(gold, front_m=[("line", dark, 0, 0.1, 2, 0.1), ("line", dark, 0.7, 0.3, 0.7, 1.5, 0.1)])),
        Box("head", -3, -0.2, -4.9, 6, 1, 1.5, panel(chin, front_m=[("line", seam(chin), 1.6, 0, 1.6, 1)])),
        Box("head", -4.9, -5.6, -1.2, 1, 3, 3, ear), Box("head", 3.9, -5.6, -1.2, 1, 3, 3, ear),
        Box("head", -3, -2.4, 3.9, 6, 2.5, 1, panel(shade(red, 0.75), back=[("line", d, 0, 0.8, 6, 0.8), ("line", d, 0, 1.6, 6, 1.6)])),
    ] + ([Box("head", -1.5, -8.75, -3.5, 3, 0.5, 7, r)] if ridge else [])


def palm(plain, *marks):
    """Lower face of the arm: the repulsor. `marks` as in panel, on all four sides."""
    sides = panel(plain, around=marks)

    @fine
    def paint(face, x, y, w, h):
        if face != "bottom":
            return sides(face, x, y, w, h)
        r = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return ARC if r < 2.8 else CYAN if r < 4.6 else TI if r < 6.6 else TI_DARK
    paint.metal = True
    return paint


def sole(plain, top, *marks):
    """Boot sleeve, painted below `top` only; the thruster is under the foot."""
    sides = panel(plain, around=marks)

    @fine
    def paint(face, x, y, w, h):
        if face == "bottom":
            r = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
            return ARC if r < 2.8 else CYAN if r < 4.6 else BLACK
        return None if face == "top" or y < top * 4 else sides(face, x, y, w, h)
    paint.metal = True
    return paint


def waist(colour, belt=None):
    """Hips, painted below the ninth unit of the torso."""
    @fine
    def paint(face, x, y, w, h):
        if face == "top" or face != "bottom" and y < 36:
            return None
        return belt or seam(colour) if y < 38 else colour
    paint.metal = True
    return paint


def ringed(colour, trim=TI, **more):
    """Middle of a breastplate 5 units wide: the round housing of the reactor, whose light is ArcReactorLayer."""
    d = seam(colour)
    return panel(colour, front=more.get("front", []) + [("disc", d, 2.5, 2.9, 2.2), ("disc", trim, 2.5, 2.9, 1.95), ("disc", REACTOR_OFF, 2.5, 2.9, 1.55)])


FLIPPED = {"right": "left", "left": "right"}


def flip(paint):
    """The same plate for the other side of the body."""
    def other(face, x, y, w, h):
        return paint(FLIPPED.get(face, face), w - 1 - x, y, w, h)
    other.fine, other.metal = getattr(paint, "fine", False), getattr(paint, "metal", False)
    return other


def pair(part, x, y, z, w, h, d, paint, rot=(0, 0, 0), grow=0.0):
    """A plate on the wearer's right (negative x), and its mirror image."""
    return [Box(part, x, y, z, w, h, d, paint, grow, rot if any(rot) else None),
            Box(part, -x - w, y, z, w, h, d, flip(paint), grow, (rot[0], -rot[1], -rot[2]) if any(rot) else None)]


def colours(name, *which):
    return [hexc(PAL[name][c]) for c in which]


def light(plain, trim=TI):
    """Small round lamp in a plate of 1.5 x 1.5."""
    return panel(plain, front=[("disc", trim, 0.75, 0.75, 0.68), ("disc", CYAN, 0.75, 0.75, 0.42)])


def triangle(colour, trim):
    """Housing of the new element, for a middle plate."""
    d = seam(colour)
    return panel(colour, front=[("poly", d, [(-0.1, 0.7), (5.1, 0.7), (2.5, 5.5)]), ("poly", trim, [(0.2, 0.9), (4.8, 0.9), (2.5, 5.2)]),
                                ("poly", REACTOR_OFF, [(0.9, 1.3), (4.1, 1.3), (2.5, 4.3)])])


def hexagon(colour, trim):
    """Flat housing of the nanotech reactor."""
    d = seam(colour)
    shape = lambda g: [(1.4 - g, 0.9 - g), (3.6 + g, 0.9 - g), (4.4 + g, 2.6), (3.1 + g, 4.7 + g), (1.9 - g, 4.7 + g), (0.6 - g, 2.6)]
    return panel(colour, front=[("poly", d, shape(0.35)), ("poly", trim, shape(0.1)), ("poly", REACTOR_OFF, shape(-0.35))])


def classic(s, **own):
    """Body of the Mark II and III, after the suit on display: one smooth breastplate, a plain red belly, round shoulders with a
    pivot in front, bare gold upper arms and thighs. No gold anywhere else.

    `own` replaces the painter of a plate, by name; None leaves the plate out."""
    red, gold = s.main, s.trim
    d, dg, steel = seam(red), seam(gold), shade(TI, 1.5)
    r = panel(red)
    asked = set(own)

    def look(name, usual):
        asked.discard(name)
        return own.get(name, usual)

    def some(boxes):
        return [b for b in boxes if b.paint is not None]

    def both(name, usual, *at, rot=(0, 0, 0)):
        paint = look(name, usual)
        return pair("body", *at, paint, rot) if paint else []

    ribs = [("line", d, 2, 0, 2, 12, 0.1), ("line", d, 0.6, 7, 3.4, 6.2), ("line", d, 0.6, 9, 3.4, 8.2)]
    belly = look("belly", panel(red,
        front_m=[("line", d, 1.2, 6.6, 1.9, 10.6), ("line", d, 1.7, 8, 4, 8.3), ("line", d, 1.9, 9.6, 4, 9.9), ("line", d, 0, 11.2, 4, 11.2)], sides=ribs,
        back_m=[("line", d, 4, 0, 4, 12, 0.3), ("line", d, 0.4, 6.4, 4, 7.6), ("line", d, 0.8, 9.2, 4, 10)]))
    chest = some([
        Box("body", -4, 0, -2, 8, 12, 4, belly, grow=(0.45, 0.3, 0.5)),
        Box("body", -2.5, 0.6, -3.0, 5, 5.5, 1, look("middle", ringed(red, front=[("line", d, 1.7, 0, 2.2, 1.2), ("line", d, 3.3, 0, 2.8, 1.2), ("line", d, 2.5, 5, 2.5, 5.5)]))),
        Box("body", -3.5, 5.7, -2.8, 7, 1.5, 1, look("under", panel(red, front_m=[("line", d, 0.8, 0, 2, 1.5)])), rot=(6, 0, 0)),
        Box("body", -0.5, 0.4, 2.4, 1, 9.5, 0.5, look("spine", panel(shade(red, 0.7), back=[("line", d, 0, y, 1, y, 0.1) for y in (1, 2.5, 4, 5.5, 7, 8.5)]))),
    ])
    chest += both("breast", panel(red, front=[("line", d, 0, 2.2, 2.1, 2.9), ("line", d, 0.9, 5, 2.4, 4.4), ("disc", steel, 1.1, 0.8, 0.42), ("disc", d, 1.1, 0.8, 0.15)]),
                  -4.6, 0.5, -3.25, 2.5, 5.5, 1.5, rot=(0, 7, 0))
    chest += both("neck", r, -4.2, -1.1, -2.3, 2.5, 1.5, 4.5, rot=(0, 0, -17)) + both("clip", panel(steel), -2, 0.1, -3.1, 1.5, 0.5, 0.5, rot=(0, 0, 32))
    chest += both("flank", r, -4.7, 6.6, -1.5, 0.5, 3.5, 3)
    chest += both("blade", panel(red, back_m=[("line", d, 0.6, 0.7, 0.6, 3.6), ("line", d, 0.6, 3.6, 1.5, 4.2)]), -4, 0.9, 2.1, 3.5, 5, 1, rot=(5, 0, 3))
    chest += both("loin", r, -3, 7, 1.9, 2.5, 2.5, 1)
    arms = some([
        Box("arm", -3, -2, -2, 4, 12, 4, look("sleeve", palm(red, rect(gold, 0, 2, 4, 5.6), ("line", dg, 0.4, 3.4, 3.6, 3.4), ("line", dg, 0.4, 4.6, 3.6, 4.6),
            rect(d, 0, 5.6, 4, 6.3), ("line", d, 0, 10.6, 4, 10.6))), grow=0.35),
        Box("arm", -4, -2.9, -2.75, 4.5, 3, 5.5, look("shoulder", panel(red, around=[("line", d, 0, 2.3, 5.5, 2.3)])), rot=(0, 0, -7)),
        Box("arm", -3.5, -3.6, -2, 3.5, 1, 4, look("cap", r), rot=(0, 0, -7)),
        Box("arm", -1.1, -1.3, -3.2, 1.5, 1.5, 0.5, look("pivot", panel(red, front=[("disc", d, 0.75, 0.75, 0.62), ("disc", TI, 0.75, 0.75, 0.3)]))),
        Box("arm", -2.5, 3.8, -2.7, 3, 1, 0.5, look("elbow", panel(gold, front_m=[("line", dg, 0, 0.9, 1.5, 0.9)]))),
        Box("arm", -3.6, 4.4, -2.5, 5, 4, 5, look("forearm", panel(red, around=[("line", d, 1.2, 0.4, 1.7, 3.8, 0.1)], back=[("line", d, 1, 1, 4, 1)])), grow=0.05),
        Box("arm", -4.2, 4.9, -1.5, 1, 4, 3, look("flare", panel(red, right=[("line", d, 0.7, 0.7, 0.7, 3.4), ("line", d, 2.3, 0.7, 2.3, 3.4)]))),
        Box("arm", -3.6, 8.7, -2.6, 0.5, 1.5, 5, look("hand", r)),
    ])
    legs = some([
        Box("body", -4, 0, -2, 8, 12, 4, look("waist", waist(red)), grow=0.3),
        Box("body", -1.5, 9.8, -2.8, 3, 2.5, 1, look("belt", panel(red, front=[("line", d, 0, 0.9, 3, 0.9, 0.1)]))),
        Box("leg", -2, 0, -2, 4, 12, 4, look("thigh", panel(red, around=[rect(gold, 0, 1.9, 4, 6.4), ("line", d, 0, 1.8, 4, 1.8), ("line", d, 0, 0.8, 4, 0.8, 0.1)], back=[("line", dg, 2, 2, 2, 6.4)])), grow=0.25),
        Box("leg", -1.5, 2, -2.7, 3, 3.5, 0.5, look("thigh_plate", panel(gold, front=[("line", dg, 0, 1.9, 3, 1.9, 0.1), rect(dg, 1.25, 1.1, 1.75, 1.9)]))),
        Box("leg", -2.7, 0.2, -1.6, 0.5, 5.5, 3, look("thigh_side", r)),
        Box("leg", -1.5, 5.4, -2.9, 3, 1.5, 1, look("knee", panel(red, front_m=[("line", d, 0.6, 0, 1, 1.5)]))),
    ]) + both("hip", r, -4, 9.7, -2.6, 2, 1.5, 0.5, rot=(0, 0, 14))
    boots = some([
        Box("leg", -2, 0, -2, 4, 12, 4, look("boot", sole(red, 6.5, ("line", d, 0, 10, 4, 10))), grow=(0.4, 0.02, 0.4)),
        Box("leg", -2, 6.7, -2.8, 4, 1, 1, look("cuff", r), grow=(0.2, 0, 0)),
        Box("leg", -1.5, 7.3, -2.9, 3, 3, 1, look("shin", panel(red, front_m=[("line", d, 0.5, 0, 0.9, 3)]))),
        Box("leg", -1.5, 7, 1.9, 3, 3, 1, look("calf", panel(red, back=[("line", d, 0.4, 0.8, 2.6, 0.8), ("line", d, 0.4, 1.8, 2.6, 1.8)])), rot=(-6, 0, 0)),
        Box("leg", -2.9, 8.2, -1, 0.5, 2, 2, look("ankle", panel(red, right=[("disc", d, 1, 1, 0.7), ("disc", TI, 1, 1, 0.35)]))),
        Box("leg", -2, 10, -3.6, 4, 2, 2, look("toe", panel(red, front_m=[("line", d, 0, 0.9, 2, 0.9)], top=[("line", d, 0, 1, 4, 1)])), grow=(0.25, 0, 0)),
    ])
    head = look("head", None) or helmet(s)
    assert not asked, f"no such plate: {asked}"
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


# ------------------------------------------------------------------------------------------------ Mark IV to VII
def mark4():
    """The Mark III polished: a cleaner breast, gold ribs, gold down the forearms, a red blade in front of the thighs."""
    red, gold = colours("mark4", "red", "gold")
    d, dg = seam(red), seam(gold)
    return classic(Colours(red, gold),
        belly=panel(red, front_m=[("line", d, 1.4, 6, 1.4, 11), ("line", d, 1.4, 7.8, 4, 7.8), ("line", d, 1.4, 9.4, 4, 9.4), ("line", d, 0, 11.2, 4, 11.2), rect(gold, 0, 7, 0.9, 9.8)],
            sides=[rect(gold, 0.4, 7, 3.6, 9.8), ("line", dg, 0.4, 7.9, 3.6, 7.9), ("line", dg, 0.4, 8.9, 3.6, 8.9), ("line", d, 2, 0, 2, 6, 0.1)],
            back_m=[("line", d, 4, 0, 4, 12, 0.3), ("line", d, 0.4, 7, 4, 7.8), ("line", d, 0.8, 9.4, 4, 10)]),
        breast=panel(red, front=[("line", d, 0.3, 1.2, 0.8, 4.4), ("line", d, 0.8, 4.4, 2.5, 5)]), clip=panel(gold), flank=None, pivot=None,
        sleeve=palm(red, rect(gold, 0, 2, 4, 5.4), ("line", dg, 2, 2, 2, 5.2), rect(TI_DARK, 0, 5.4, 4, 6.2), ("line", d, 0, 10.6, 4, 10.6)),
        forearm=panel(red, front=[rect(gold, 1.9, 0, 3.1, 4), ("line", dg, 1.8, 0, 1.8, 4), ("line", dg, 3.2, 0, 3.2, 4)], back=[("line", d, 1, 1, 4, 1)], right=[("line", d, 1, 0.4, 1, 3.6)]),
        thigh_plate=panel(gold, front=[("poly", red, [(0.9, 0), (2.1, 0), (1.9, 2.6), (1.5, 3.2), (1.1, 2.6)]), ("line", dg, 0.7, 0, 1.1, 2.9, 0.1), ("line", dg, 2.3, 0, 1.9, 2.9, 0.1)]),
        thigh_side=panel(gold, right=[rect(red, 0, 0, 3, 1.4), ("line", dg, 1.5, 1.6, 1.5, 5.5)]))


def mark5():
    """The suitcase suit, after the panel shown beside the case: silver face, breast and belly, silver arms and thighs; red over the
    shoulders, on the flanks, the forearms and the boots. Thin plates that fold: no pauldrons."""
    red, silver = colours("mark5", "red", "silver")
    d, ds, steel = seam(red), seam(silver), shade(silver, 0.6)
    ribs = [("line", ds, 1.5, y, 4, y + 0.2, 0.12) for y in (6.6, 7.6, 8.6, 9.6, 10.6)]
    suit = classic(Colours(red, silver),
        belly=panel(silver, front_m=ribs + [("poly", red, [(0, 0), (0.9, 0), (1.5, 6), (1.1, 9), (1.8, 12), (0, 12)]), ("line", d, 1.0, 5, 1.2, 9, 0.12)],
            sides=[rect(red, 0, 0, 4, 12), ("line", d, 0.5, 7, 3.5, 7), ("line", d, 0.5, 9, 3.5, 9)],
            back_m=[rect(steel, 3.2, 0, 4, 12), ("poly", red, [(0, 0), (3.1, 0), (3.1, 6), (1.6, 9), (0, 9)]), *(("line", ds, 1.5, y, 3.1, y, 0.1) for y in (8.4, 9.4, 10.4))]),
        middle=ringed(silver, shade(silver, 0.75), front=[("line", ds, 1, 0, 1.4, 1.2), ("line", ds, 4, 0, 3.6, 1.2), ("line", ds, 0, 5, 5, 5, 0.1)]),
        breast=panel(silver, front=[("poly", red, [(0, 0), (1.4, 0), (0.9, 2.4), (1.5, 5.5), (0, 5.5)]), ("line", ds, 1.3, 3.2, 2.5, 3.5, 0.1)]),
        under=panel(silver, front_m=[("line", ds, 1, 0, 1.6, 1.5), ("line", ds, 1.6, 0.8, 3.5, 0.8, 0.1)]), spine=panel(steel, back=[("line", ds, 0, y, 1, y, 0.1) for y in (1, 2, 3, 4, 5, 6, 7, 8)]),
        shoulder=None, cap=None, pivot=None, elbow=None, flank=panel(red, sides=[("line", d, 0, 1.6, 3, 1.6)]), clip=panel(steel),
        sleeve=palm(red, rect(red, 0, 0, 4, 1.6), rect(silver, 0, 1.6, 4, 5.8), *(("line", ds, 0, y, 4, y, 0.1) for y in (1.6, 3, 4.4)), rect(steel, 0, 5.4, 4, 6.2)),
        forearm=panel(red, around=[("line", d, 0.8, 0, 0.8, 4, 0.1), ("line", d, 4.2, 0, 4.2, 4, 0.1), ("line", steel, 0, 0.3, 5, 0.3, 0.25)]),
        flare=panel(red, right=[rect(steel, 0.8, 0.6, 2.2, 2.6)]),
        thigh=panel(silver, front=[("line", ds, 0, 1.4, 4, 1.4)], right=[("poly", red, [(0, 0), (4, 0), (2.6, 6.4), (1.2, 6.4)])], back=[rect(red, 1.2, 0, 2.8, 6.4), ("line", ds, 0, 3, 1.2, 3)]),
        thigh_plate=panel(silver, front=[("line", ds, 0.5, 0, 0.8, 3.5, 0.1), ("line", ds, 2.5, 0, 2.2, 3.5, 0.1), ("line", ds, 0.6, 1.8, 2.4, 1.8, 0.1)]),
        thigh_side=panel(red, right=[("line", d, 0, 2.6, 3, 2.6)]), knee=panel(red, front=[rect(steel, 0.9, 0.4, 2.1, 1.1)]))
    suit["chest"] += [
        Box("arm", -3.6, -2.7, -2.4, 4.5, 2, 5, panel(red, around=[("line", d, 0, 1.3, 5, 1.3)]), rot=(0, 0, -4)),
        Box("arm", -3.9, -1, -1.5, 0.5, 2, 3, panel(red, right=[("line", d, 0, 1, 3, 1)])),
    ]
    return suit


def mark6():
    """New element, new reactor: a triangle, which the light layer follows (ArcReactorLayer). Gold stripes on the flanks and round
    the thighs, red upper arms cut with gold."""
    red, gold = colours("mark6", "red", "gold")
    d, dg = seam(red), seam(gold)
    return classic(Colours(red, gold),
        belly=panel(red, front_m=[("poly", d, [(0, 6.2), (1.5, 7.2), (1.1, 9.8), (0, 10.4)]), ("poly", gold, [(0, 6.6), (1.2, 7.4), (0.9, 9.5), (0, 10)]),
                                  ("line", d, 1.7, 8, 4, 8.5), ("line", d, 1.5, 9.7, 4, 10.2), ("line", d, 0, 11.3, 4, 11.3)],
            sides=[rect(gold, 0, 6.8, 2.6, 9.9), ("line", dg, 0, 7.8, 2.6, 7.8), ("line", dg, 0, 8.8, 2.6, 8.8), ("line", d, 2.8, 0, 2.8, 12, 0.1)],
            back_m=[("line", d, 4, 0, 4, 12, 0.3), ("line", d, 0.4, 6.4, 4, 7.6), ("line", d, 0.8, 9.2, 4, 10)]),
        middle=triangle(red, shade(TI, 1.3)),
        breast=panel(red, front=[("line", d, 0.2, 0.9, 2.5, 1.6), ("line", d, 0.6, 3.6, 2.5, 5.3), ("line", d, 0, 3.4, 0.6, 3.6)]), clip=panel(red),
        flank=None, pivot=None, shoulder=panel(red, around=[("line", d, 0, 1.9, 5.5, 1.9), ("line", d, 2.7, 1.9, 2.7, 3, 0.1)]),
        sleeve=palm(red, rect(gold, 0, 2, 4, 5.4), ("poly", red, [(1, 2), (3, 2), (2.6, 4.2), (1.4, 4.2)]), ("line", dg, 0.9, 2, 1.3, 4.3, 0.1), ("line", dg, 3.1, 2, 2.7, 4.3, 0.1),
            ("line", dg, 1.3, 4.3, 2.7, 4.3, 0.1), rect(TI_DARK, 0, 5.4, 4, 6.2), ("line", d, 0, 10.6, 4, 10.6)),
        forearm=panel(red, around=[("line", d, 1, 0, 1.7, 4, 0.1), ("line", d, 4, 0, 3.3, 4, 0.1)]),
        flare=panel(red, right=[rect(gold, 0.9, 0.7, 2.1, 1.4), ("line", d, 1.5, 1.6, 1.5, 3.6)]),
        thigh_plate=panel(gold, front=[("poly", red, [(0, 0), (1.1, 0), (0.7, 1.9), (0, 2.5)]), ("poly", red, [(1.9, 0), (3, 0), (3, 2.5), (2.3, 1.9)]), ("line", dg, 1.1, 0, 0.7, 2, 0.1), ("line", dg, 1.9, 0, 2.3, 2, 0.1), ("line", dg, 0, 2.9, 3, 2.9, 0.1)]),
        thigh_side=panel(red, right=[rect(gold, 0.8, 3.4, 2.2, 5.5), ("line", d, 0, 3.2, 3, 3.2)]), shin=panel(red, front=[("poly", gold, [(1.1, 0), (1.9, 0), (1.5, 1.2)]), ("line", d, 0.4, 0, 1.1, 3), ("line", d, 2.6, 0, 1.9, 3)]))


def mark7():
    """Built to be delivered. After the suit on display: belly in bands, gold slashes under the breast, silver on the collar and on
    the thighs, angular shoulders, gold knees; thrusters on the back, racks on the shoulders and thighs."""
    p = PAL["mark7"]
    red, gold, silver = hexc(p["red"]), hexc(p["gold"]), hexc(p["silver"])
    d, dg, ds = seam(red), seam(gold), seam(silver)
    r, g, s, k = panel(red), panel(gold), panel(silver), panel(TI_DARK)

    def rack(face, x, y, w, h):
        return (BLACK if x % 2 and y % 2 else TI) if face in ("front", "top") else TI

    def nozzle(face, x, y, w, h):
        return CYAN if face == "bottom" else TI_DARK

    suit = classic(Colours(red, gold))
    suit["head"] = helmet(Colours(red, gold), notch=gold)
    belly = panel(red,
        front_m=[("line", d, 1.3, 6, 1.8, 10.8), ("line", d, 1.4, 7.4, 4, 7.7), ("line", d, 1.6, 8.8, 4, 9.1), ("line", d, 1.7, 10.2, 4, 10.5), ("line", d, 0, 11.3, 4, 11.3),
                 rect(gold, 0, 7.3, 1, 7.8), rect(gold, 0, 8.7, 1.1, 9.2)],
        sides=[("line", gold, 0, 7.6, 2.6, 7, 0.3), ("line", gold, 0, 9, 2.6, 8.4, 0.3), ("line", d, 2.8, 0, 2.8, 12, 0.1)],
        back_m=[("line", d, 4, 0, 4, 12, 0.3), ("line", d, 0.4, 7.6, 4, 8.4), ("line", d, 0.8, 9.6, 4, 10.4)])
    # Two gold slashes run from the flanks to the middle of the breastplate.
    slash = panel(red, front=[("poly", d, [(0, 2.9), (0.4, 2.9), (2.5, 5.1), (2.5, 5.5), (0.9, 5.5), (0, 4.6)]),
                              ("poly", gold, [(0.1, 3.1), (0.4, 3.1), (2.3, 5.1), (2.2, 5.4), (1.1, 5.4), (0.1, 4.4)]), ("line", d, 0.3, 1.8, 2.5, 2.9)])
    slash_left = panel(red, front=[("poly", d, [(2.1, 2.9), (2.5, 2.9), (2.5, 4.6), (1.6, 5.5), (0, 5.5), (0, 5.1)]),
                                   ("poly", gold, [(2.1, 3.1), (2.4, 3.1), (2.4, 4.4), (1.4, 5.4), (0.3, 5.4), (0.2, 5.1)]), ("line", d, 2.2, 1.8, 0, 2.9)])
    pad = panel(silver, top=[rect(ds, 0.9, 0.6, 1.6, 2)], front=[rect(ds, 0.9, 0, 1.6, 0.8)])
    sleeve = palm(red, rect(gold, 0, 2, 4, 5.4), ("line", dg, 1, 2, 1.3, 5), ("line", dg, 3, 2, 2.7, 5), ("line", dg, 1.3, 5, 2.7, 5),
                  *(("line", d, 0, y, 4, y, 0.1) for y in (5.6, 6, 6.4)), ("line", d, 0, 10.6, 4, 10.6))
    suit["chest"] = [
        Box("body", -4, 0, -2, 8, 12, 4, belly, grow=(0.45, 0.3, 0.5)),
        Box("body", -2.5, 0.6, -3.0, 5, 5.5, 1, ringed(red, shade(silver, 0.9), front=[("line", d, 0.6, 5.5, 1.3, 4.8), ("line", d, 4.4, 5.5, 3.7, 4.8), ("line", d, 1.3, 4.9, 3.7, 4.9)])),
        Box("body", -4.6, 0.5, -3.25, 2.5, 5.5, 1.5, slash, rot=(0, 7, 0)), Box("body", 2.1, 0.5, -3.25, 2.5, 5.5, 1.5, slash_left, rot=(0, -7, 0)),
        Box("body", -2.5, 6.1, -2.9, 5, 4.5, 1, panel(red, front_m=[("line", d, 0, y, 2.5, y + 0.25) for y in (1.2, 2.4, 3.5)])),               # bands of the belly
        Box("body", -4, -1, -2.6, 2.5, 1.5, 3, pad, rot=(0, 0, -14)), Box("body", 1.5, -1, -2.6, 2.5, 1.5, 3, pad, rot=(0, 0, 14)),
        Box("body", -2.4, 0.2, -3.2, 2, 0.5, 0.5, s, rot=(0, 0, 24)), Box("body", 0.4, 0.2, -3.2, 2, 0.5, 0.5, s, rot=(0, 0, -24)),
        Box("body", -4.7, 6.6, -1.5, 0.5, 3.5, 3, r), Box("body", 4.2, 6.6, -1.5, 0.5, 3.5, 3, r),
        # the pack that flew it here
        Box("body", -4, 0.5, 2.7, 3.5, 6, 2, panel(red, back=[("line", d, 0.6, 1, 0.6, 5), ("line", d, 0.6, 5, 2.8, 5), rect(TI_DARK, 1.3, 1.2, 2.6, 1.8)]), rot=(5, 0, 6)),
        Box("body", 0.5, 0.5, 2.7, 3.5, 6, 2, panel(red, back=[("line", d, 2.9, 1, 2.9, 5), ("line", d, 0.7, 5, 2.9, 5), rect(TI_DARK, 0.9, 1.2, 2.2, 1.8)]), rot=(5, 0, -6)),
        Box("body", -3.6, 6.6, 2.9, 2, 1, 1.5, nozzle), Box("body", 1.6, 6.6, 2.9, 2, 1, 1.5, nozzle),
        Box("body", -3, 7.4, 1.9, 2.5, 2.5, 1, r), Box("body", 0.5, 7.4, 1.9, 2.5, 2.5, 1, r),
        Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.35),
        Box("arm", -4.3, -3.2, -2.75, 5, 2.5, 5.5, panel(red, front=[("line", d, 1.4, 0, 0.6, 2.5), ("line", d, 3, 1, 4.6, 0.6)], right=[("line", d, 0, 1.6, 5.5, 1.6)]), rot=(0, 0, -12)),
        Box("arm", -4.5, -1.2, -2.5, 1.5, 2, 5, panel(red, right=[("line", d, 0, 1.2, 5, 1.2)]), rot=(0, 0, -4)),
        Box("arm", -3.6, -3.9, -1.5, 3, 1, 3, rack, rot=(0, 0, -12)),
        Box("arm", -3.5, 4.1, -2.5, 5, 0.5, 5, g, grow=0.15),                                                             # cuff of the elbow
        Box("arm", -3.6, 4.6, -2.5, 5, 4, 5, panel(red, around=[("line", d, 1.4, 0, 1.6, 4, 0.1), ("line", d, 3.6, 0, 3.4, 4, 0.1)]), grow=0.05),
        Box("arm", -4.4, 4, -1.5, 1, 5, 3, panel(red, right=[("line", d, 0.6, 1, 2.4, 1), ("line", d, 1.5, 1, 1.5, 4.4)])),
        Box("arm", -3.6, 8.9, -2.5, 0.5, 1.5, 4.5, r),
    ]
    # Red hips, gold thighs, and a long silver plate in front.
    long_plate = panel(silver, front=[("line", ds, 1.5, 0, 1.5, 3), ("disc", ds, 1.5, 3.4, 0.55), ("disc", silver, 1.5, 3.4, 0.3), ("poly", gold, [(0, 3.4), (0.9, 4.5), (0, 4.5)]), ("poly", gold, [(3, 3.4), (3, 4.5), (2.1, 4.5)])])
    suit["legs"] = [b for b in suit["legs"] if b.part == "body"] + [
        Box("leg", -2, 0, -2, 4, 12, 4, panel(red, around=[rect(gold, 0, 1.6, 4, 6.2), ("line", d, 0, 1.5, 4, 1.5), ("line", d, 0, 0.8, 4, 0.8, 0.1)], back=[rect(red, 0.8, 1.6, 3.2, 6.2)]), grow=0.25),
        Box("leg", -1.5, 1.2, -2.8, 3, 4.5, 1, long_plate),
        Box("leg", -3, 1.2, -1.5, 1, 3.5, 3, rack),
        Box("leg", -1, 5.2, -3, 2, 1, 1, g), Box("leg", -1.5, 6, -2.9, 3, 1, 1, r),
    ]
    suit["feet"] += [Box("leg", -2.9, 6.8, 0.8, 1, 3, 1.5, k)]
    return suit


def mark8():
    """A slimmer Mark VII: silver arms under red shoulders, silver bands across the belly, two short fins on the back."""
    red, gold, silver = colours("mark8", "red", "gold", "silver")
    d, dg, ds = seam(red), seam(gold), seam(silver)
    s = panel(silver)
    suit = classic(Colours(red, gold),
        belly=panel(red, front_m=[rect(silver, 1.6, 7.4, 4, 8.3), rect(silver, 1.6, 9.3, 4, 10.2), ("line", ds, 1.6, 8.4, 4, 8.4), ("line", ds, 1.6, 10.3, 4, 10.3), ("line", d, 1.4, 6, 1.4, 11), ("line", gold, 0, 7.2, 1, 7.6, 0.25), ("line", gold, 0, 8.8, 1, 9.2, 0.25)],
            sides=[("line", gold, 0, 7.6, 2.6, 7, 0.25), ("line", gold, 0, 9.2, 2.6, 8.6, 0.25), ("line", d, 2.8, 0, 2.8, 12, 0.1)],
            back_m=[("line", d, 4, 0, 4, 12, 0.3), rect(silver, 0.8, 7.4, 3.4, 8), ("line", d, 0.8, 9.6, 4, 10.2)]),
        middle=ringed(red, shade(silver, 0.9), front=[("line", d, 0.6, 5.5, 1.3, 4.8), ("line", d, 4.4, 5.5, 3.7, 4.8)]),
        breast=panel(red, front=[("line", d, 0.2, 2, 2.5, 2.9), ("poly", gold, [(0, 3.6), (1.6, 5.1), (1.2, 5.5), (0, 4.7)]), ("line", d, 0, 3.4, 1.9, 5.2, 0.1)]),
        neck=s, clip=s, flank=None, pivot=None, cap=panel(gold, top=[("line", dg, 0, 2, 3.5, 2)]), loin=None,
        shoulder=panel(red, around=[("line", silver, 0, 2.6, 5.5, 2.6, 0.3)], front=[("line", d, 1.4, 0, 0.8, 2.2)]),
        sleeve=palm(silver, ("line", ds, 1, 2, 1.3, 5), ("line", ds, 3, 2, 2.7, 5), ("line", ds, 1.3, 5, 2.7, 5), rect(TI_DARK, 0, 5.5, 4, 6.2), ("line", ds, 0, 10.6, 4, 10.6)),
        elbow=panel(red), forearm=panel(silver, around=[("line", ds, 1.4, 0, 1.6, 4, 0.1), ("line", ds, 3.6, 0, 3.4, 4, 0.1), rect(red, 0, 3.2, 5, 4)]),
        flare=panel(red, right=[("line", d, 0.7, 0.7, 0.7, 3.4), ("line", d, 2.3, 0.7, 2.3, 3.4)]),
        thigh_plate=panel(silver, front=[("line", ds, 1.5, 0, 1.5, 2.4), ("poly", gold, [(0, 2.4), (1.5, 3.1), (3, 2.4), (3, 3.5), (0, 3.5)]), ("line", dg, 0, 2.3, 1.5, 3, 0.1), ("line", dg, 3, 2.3, 1.5, 3, 0.1)]),
        shin=panel(red, front=[rect(silver, 1.1, 0.6, 1.9, 2.4), ("line", d, 0.8, 0, 0.8, 3), ("line", d, 2.2, 0, 2.2, 3)]))
    suit["chest"] += pair("body", -3.4, 0.6, 3, 1, 5.5, 2, panel(silver, sides=[("line", ds, 0.4, 0.8, 0.4, 5)]), (12, 0, 4))
    return suit


def mark9():
    """Gold from the waist down and across the breast; the red stays on the head, the back and the arms."""
    red, gold = colours("mark9", "red", "gold")
    d, dg = seam(red), seam(gold)
    g = panel(gold)
    suit = classic(Colours(red, gold),
        belly=panel(gold, front_m=[("poly", red, [(0, 0), (1, 0), (1.5, 7), (0.9, 12), (0, 12)]), ("line", dg, 1.6, 7.7, 4, 7.4), ("line", dg, 1.5, 9.1, 4, 8.8), ("line", dg, 1.4, 10.5, 4, 10.2), ("line", dg, 4, 6, 4, 11, 0.12)],
            sides=[rect(red, 0, 0, 4, 12), ("line", d, 0.6, 7.6, 3.4, 7), ("line", d, 0.6, 9.4, 3.4, 8.8)],
            back_m=[rect(red, 0, 0, 4, 12), ("line", d, 4, 0, 4, 12, 0.3), ("line", d, 0.4, 7, 4, 8), ("line", d, 0.8, 9.6, 4, 10.2)]),
        middle=ringed(red, gold, front=[("line", gold, 0, 0.5, 5, 0.5, 0.35)]),
        breast=panel(red, front=[("poly", gold, [(0, 0), (2.5, 0), (2.5, 1.6), (1.2, 2), (0.6, 3.6), (0, 3.6)]), ("line", dg, 2.5, 1.7, 1.2, 2.1, 0.1), ("line", dg, 1.2, 2.1, 0.7, 3.7, 0.1)]),
        under=g, neck=g, clip=panel(red), flank=None, pivot=None,
        shoulder=panel(red, right=[rect(gold, 2, 0, 3.5, 3), ("line", dg, 1.9, 0, 1.9, 3, 0.1), ("line", dg, 3.6, 0, 3.6, 3, 0.1)], front=[("line", d, 0, 2.2, 4.5, 2.2)], back=[("line", d, 0, 2.2, 4.5, 2.2)]),
        sleeve=palm(red, ("line", d, 0, 3.4, 4, 3.4, 0.1), ("line", d, 0, 4.6, 4, 4.6, 0.1), rect(TI_DARK, 0, 5.6, 4, 6.2), ("line", d, 0, 10.6, 4, 10.6)),
        forearm=panel(red, around=[rect(gold, 0, 0, 5, 1.2), ("line", dg, 0, 1.3, 5, 1.3, 0.1), ("line", d, 2.5, 1.4, 2.5, 4, 0.1)]), flare=panel(gold, right=[("line", dg, 1.5, 0.5, 1.5, 3.5)]),
        waist=waist(gold), belt=panel(red, front=[("line", d, 0, 0.9, 3, 0.9, 0.1)]), hip=g,
        thigh=panel(gold, around=[("line", dg, 0, 1.4, 4, 1.4, 0.1)], back=[("line", dg, 2, 1.4, 2, 6.4, 0.1)]), thigh_side=panel(gold, right=[("line", dg, 0, 2.6, 3, 2.6), rect(red, 1, 3.2, 2, 5)]),
        knee=panel(red, front_m=[("line", d, 0.6, 0, 1, 1.5)]),
        boot=sole(gold, 6.5, ("line", dg, 0, 10, 4, 10)), cuff=g, shin=panel(gold, front=[("poly", red, [(1, 0), (2, 0), (1.5, 2.6)]), ("line", dg, 0.4, 0, 1.2, 3, 0.1), ("line", dg, 2.6, 0, 1.8, 3, 0.1)]),
        calf=panel(gold, back=[("line", dg, 0.4, 0.8, 2.6, 0.8), ("line", dg, 0.4, 1.8, 2.6, 1.8)]), ankle=panel(red), toe=panel(red, front_m=[("line", d, 0, 0.9, 2, 0.9)], top=[rect(gold, 0, 1.2, 4, 2)]))
    return suit


def mark10():
    """Wine red and bright silver, all edges: blades on the shoulders, the forearms and the calves."""
    red, gold, silver = colours("mark10", "red", "gold", "silver")
    d, ds = seam(red), seam(silver)
    s = panel(silver)
    suit = classic(Colours(red, silver), head=helmet(Colours(red, gold), notch=silver),
        belly=panel(red, front_m=[("poly", silver, [(2.6, 6), (4, 6), (4, 11), (3.2, 11)]), ("line", ds, 2.5, 6, 3.1, 11, 0.12), ("line", ds, 3, 8.4, 4, 8.4, 0.1), ("line", d, 0, 8, 2.6, 7.4), ("line", d, 0, 9.8, 2.8, 9.2)],
            sides=[("line", silver, 0.4, 7.4, 3.6, 6.4, 0.25), ("line", silver, 0.4, 9.2, 3.6, 8.2, 0.25)], back_m=[("line", d, 0.4, 7.4, 4, 8), ("line", d, 0.8, 9.6, 4, 10.2)]),
        middle=ringed(red, silver, front=[("line", ds, 2.5, 5, 2.5, 5.5)]), under=panel(red, front=[("poly", silver, [(2.4, 0), (4.6, 0), (4.1, 1.5), (2.9, 1.5)])]),
        breast=panel(red, front=[("poly", ds, [(0, 0), (0.9, 0), (2, 5.5), (0.9, 5.5)]), ("poly", silver, [(0, 0), (0.6, 0), (1.7, 5.5), (1.1, 5.5)])]),
        neck=panel(red), clip=s, flank=None, pivot=None, spine=panel(silver, back=[("line", ds, 0, y, 1, y, 0.1) for y in (1, 2.5, 4, 5.5, 7, 8.5)]), cap=s,
        shoulder=panel(red, around=[("line", d, 0, 2.3, 5.5, 2.3)]),
        sleeve=palm(red, rect(silver, 0, 2, 4, 5.4), ("line", ds, 0, 3.2, 4, 3.2, 0.1), ("line", ds, 0, 4.4, 4, 4.4, 0.1), rect(TI_DARK, 0, 5.4, 4, 6.2), ("line", d, 0, 10.6, 4, 10.6)),
        thigh_plate=panel(silver, front=[("poly", red, [(1, 0), (2, 0), (1.5, 2.4)]), ("line", ds, 0.9, 0, 1.5, 2.5, 0.1), ("line", ds, 2.1, 0, 1.5, 2.5, 0.1)]),
        shin=panel(red, front=[("poly", silver, [(1.2, 0), (1.8, 0), (1.6, 3), (1.4, 3)]), ("line", d, 0.6, 0, 0.9, 3), ("line", d, 2.4, 0, 2.1, 3)]))
    blade = panel(silver, sides=[("line", ds, 0.6, 0.6, 0.6, 4)])
    suit["chest"] += [Box("arm", -4.9, -4.8, -1.5, 0.5, 4, 3.5, blade, rot=(0, 0, -20)), Box("arm", -4.6, 3.4, 0.6, 0.5, 5.5, 2, blade, rot=(-10, 0, 0))]
    suit["head"] += [Box("head", -0.5, -9.4, -3.5, 1, 1, 8, s)]
    suit["feet"] += [Box("leg", -0.5, 6.6, 2.4, 1, 4, 1.5, blade, rot=(-8, 0, 0))]
    return suit


# ------------------------------------------------------------------------------------------------ Phase 2
def mark44():
    """Hulkbuster, worn at a bigger scale. After a suit built for the stage: a barrel of two breast plates over a round belly,
    shoulders above the ears with a gold stripe, gold upper arms, huge riveted forearms, gold knees with a white disc, bells of shins."""
    red, gold, steel = colours("mark44", "red", "gold", "steel")
    d, dg, ds = seam(red), seam(gold), seam(steel)
    g, t, k = panel(gold), panel(steel), panel(TI_DARK)

    def riveted(w, h, **faces):
        """Heavy red plate: a welt all around with rivets on it."""
        def edge(a, b):
            n = max(2, round(a / 1.5))
            return [("line", d, 0.7, 0.7, a - 0.7, 0.7, 0.1), ("line", d, 0.7, b - 0.7, a - 0.7, b - 0.7, 0.1), ("line", d, 0.7, 0.7, 0.7, b - 0.7, 0.1), ("line", d, a - 0.7, 0.7, a - 0.7, b - 0.7, 0.1),
                    *(("disc", shade(red, 1.45), 0.35 + (a - 0.7) * i / (n - 1), y, 0.17) for i in range(n) for y in (0.35, b - 0.35))]
        return panel(red, front=edge(w, h) + faces.pop("front", []), back=edge(w, h) + faces.pop("back", []), **faces)

    def disc(face, x, y, w, h):
        if face != "bottom":
            return TI_DARK
        r = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return ARC if r < 2 else CYAN if r < 3.6 else TI if r < 4.8 else TI_DARK

    breast = panel(red, front=[("line", d, 0.6, 0.8, 5, 0.8, 0.1), ("line", d, 0.6, 0.8, 0.6, 5, 0.1), ("line", d, 0.6, 5, 2.2, 6.4, 0.12), ("line", d, 2.2, 6.4, 5, 5.2, 0.12), ("line", d, 0, 3.4, 5, 2.6, 0.1),
                               *(("disc", shade(red, 1.45), x, 0.4, 0.17) for x in (1, 2.2, 3.4, 4.6)), *(("disc", shade(red, 1.45), 0.3, y, 0.17) for y in (1.6, 3, 4.4))])
    socket = panel(gold, front=[("disc", dg, 3, 3, 2.75), ("disc", steel, 3, 3, 2.6), ("disc", REACTOR_OFF, 3, 3, 2.3)])
    chest = [
        Box("body", -7, -1, -5, 14, 7.5, 9.5, riveted(14, 7.5, sides=[("line", d, 1, 2, 8.5, 2), ("line", d, 1, 5, 8.5, 5)])),
        *pair("body", -7.7, -0.9, -6.4, 5, 7, 1.5, breast, (0, 10, 3)),
        Box("body", -3, 0.5, -6.5, 6, 6, 1, socket),                                                                      # lit by ArcReactorLayer
        *pair("body", -3.2, -1.7, -6.2, 3.5, 1, 1, panel(gold, front=[("line", dg, 0, 0.5, 3.5, 0.5, 0.1)]), (0, 0, 28)),     # V of the collar
        *pair("body", -5.4, -1.5, -6.4, 1.5, 2.5, 0.5, panel(gold, front=[("line", dg, 0.75, 0.4, 0.75, 2.1)])),              # clasps
        Box("body", -5, 6, -4, 10, 4, 7.5, k),
        Box("body", -4, 6.3, -5, 8, 3.5, 1.5, panel(red, front_m=[("line", d, 0.8, 0, 1.5, 3.5), ("line", d, 1.5, 2, 4, 2.3)])),    # round belly
        *pair("body", -5.4, 6.6, -4.6, 1.5, 1, 1.5, g), *pair("body", -5.4, 8, -4.6, 1.5, 1, 1.5, panel(steel)),
        Box("body", -6, -4.5, 4.3, 12, 9.5, 3, riveted(12, 9.5, back=[("line", d, 6, 0.7, 6, 8.8), rect(TI_DARK, 1.6, 2, 4.6, 4), rect(TI_DARK, 7.4, 2, 10.4, 4), *(("line", ds, 1.6, y, 4.6, y, 0.1) for y in (2.5, 3, 3.5)), *(("line", ds, 7.4, y, 10.4, y, 0.1) for y in (2.5, 3, 3.5))])),
        *pair("body", -5, 4.5, 4.3, 3, 2.5, 3, disc),
        *pair("body", -4.6, -3.2, -3, 2, 2.5, 5, panel(red, front=[rect(gold, 0.5, 0.5, 1.5, 2)])),                           # beside the neck
    ]
    arms = [
        Box("arm", -8.5, -6, -4.5, 9, 6.5, 9, riveted(9, 6.5, front=[("line", dg, 1.2, 4, 7.8, 3.4, 0.5), ("line", gold, 1.2, 4, 7.8, 3.4, 0.36)], back=[("line", gold, 1.2, 3.4, 7.8, 4, 0.36)],
            right=[("line", dg, 1, 3.8, 8, 3.8, 0.5), ("line", gold, 1, 3.8, 8, 3.8, 0.36), ("line", d, 0.7, 0.7, 8.3, 0.7, 0.1), ("line", d, 0.7, 5.8, 8.3, 5.8, 0.1)]), rot=(0, 0, -8)),
        Box("arm", -7.2, -7, -3.2, 6.5, 1.5, 6.5, panel(red, top=[("line", d, 0, 3.2, 6.5, 3.2)]), rot=(0, 0, -8)),
        Box("arm", -6.4, 0.2, -3, 6, 4.5, 6, panel(gold, around=[("line", dg, 0, 1.6, 6, 1.6), ("line", dg, 3, 1.6, 3, 4.5, 0.1), rect(TI_DARK, 0, 3.6, 6, 4.5)])),
        Box("arm", -8, 4, -4.5, 9, 6, 9, riveted(9, 6, front=[("line", steel, 2.6, 1.6, 2.6, 4.4, 0.2), ("line", steel, 2.6, 4.4, 4.6, 4.8, 0.2), ("line", steel, 4.6, 4.8, 5.6, 3.4, 0.2)], sides=[("line", d, 0.7, 3, 8.3, 3)])),
        Box("arm", -8.2, 9.4, -4.7, 9.5, 1, 9.5, panel(gold, around=[("line", dg, 0, 0.5, 9.5, 0.5, 0.1)])),
        Box("arm", -9.2, 3.6, -3.5, 1, 6.5, 7, panel(gold, right=[("line", dg, 1, 0.8, 6, 0.8), ("line", dg, 1, 5.7, 6, 5.7), ("line", dg, 3.5, 0.8, 3.5, 5.7, 0.1)])),                       # shield plate
        Box("arm", -7, 10, -3.5, 7, 4, 7, lambda face, x, y, w, h: disc(face, x, y, w, h) if face == "bottom" else shade(red, 0.8) if x % 4 else d),                                          # fist
        Box("arm", -7.2, 11, -4.2, 7.5, 2, 1.5, panel(red, front=[("line", d, x, 0, x, 2, 0.1) for x in (1.9, 3.7, 5.6)])),
    ]
    thigh = riveted(6, 5.5, front=[("poly", gold, [(0, 4.4), (6, 3.6), (6, 5.5), (0, 5.5)]), ("line", dg, 0, 4.3, 6, 3.5, 0.12)], sides=[rect(gold, 0, 4, 6.5, 5.5), ("line", dg, 0, 3.9, 6.5, 3.9, 0.1)])
    legs = [
        Box("body", -5, 9.5, -3.5, 10, 3, 7, k), Box("body", -5.2, 9.4, -4, 10.5, 1.5, 8, panel(red, front=[("line", d, x, 0, x, 1.5, 0.1) for x in (2, 8.5)])),
        Box("body", -2, 9.6, -4.8, 4, 3, 1.5, panel(red, front_m=[rect(gold, 1.2, 0.5, 2, 1.2), ("line", d, 0.4, 0, 1, 3)])),
        Box("leg", -4, 0.5, -3.2, 6, 5.5, 6.5, thigh), Box("leg", -4.9, 1, -1.5, 1, 4, 3, panel(red, right=[rect(steel, 0.5, 0.5, 1.1, 3.4), rect(steel, 1.9, 0.5, 2.5, 3.4)])),
        Box("leg", -3.4, 5.2, -3.9, 5, 2, 1.5, g),
    ]
    feet = [
        Box("leg", -4.6, 6.5, -3.8, 6.5, 4.5, 7.5, riveted(6.5, 4.5, front=[("disc", dg, 1.3, 3.3, 0.6), ("disc", steel, 1.3, 3.3, 0.45)])),
        Box("leg", -4.8, 6.3, -4.1, 6.5, 1.5, 8, panel(red, around=[("line", d, 0, 1.2, 8, 1.2)])),
        Box("leg", -2.6, 6, -4.9, 2.5, 3, 1, panel(gold, front=[("disc", dg, 1.25, 1.2, 1.1), ("disc", (236, 240, 240, 255), 1.25, 1.2, 0.85), ("line", dg, 0.6, 2.6, 1.9, 2.6)])),                       # knee disc
        Box("leg", -4.4, 10.5, -5.5, 6, 1.5, 9, lambda face, x, y, w, h: disc(face, x, y, w, h) if face == "bottom" else gold if face != "top" and y >= h - 1 else red),
        Box("leg", -3.6, 9.9, -5, 4.5, 1, 2.5, panel(red, top=[("line", d, 0, 1.2, 4.5, 1.2)])),
        Box("leg", -5.2, 8.6, -1, 1, 2.5, 2.5, panel(gold, right=[("disc", dg, 1.25, 1.2, 0.95), ("disc", gold, 1.25, 1.2, 0.6)])),
    ]
    return {"head": helmet(Colours(red, gold), notch=gold), "chest": chest + arms, "legs": legs, "feet": feet}


def mark42():
    """The "prodigal son". After the suit on display: gold skin, a dark red frame around breast and belly, silver shoulders and
    elbows, red forearms and knees, a red diamond on each thigh."""
    p = PAL["mark42"]
    gold, red, silver = (hexc(p[c]) for c in ("gold", "red", "silver"))
    d, dg, ds = seam(red), seam(gold), seam(silver)
    r, g, s = panel(red), panel(gold), panel(silver)
    belly = panel(gold,
        front_m=[("poly", red, [(0, 6), (1.2, 6), (2.3, 7.2), (1.5, 8), (2.2, 9), (1.5, 9.8), (2, 11), (0, 11)]),
                 ("line", red, 1.6, 7.1, 4, 7.5, 0.2), ("line", red, 1.6, 9, 4, 9.3, 0.2), ("line", red, 1.6, 10.9, 4, 10.9, 0.2),
                 ("line", silver, 0.3, 8, 1.4, 8.4, 0.25), ("line", silver, 0.3, 9.8, 1.4, 10.2, 0.25)],
        sides=[("poly", red, [(0, 1), (4, 1), (4, 11), (0, 11)]), ("poly", gold, [(0.8, 2), (3.2, 2), (3.2, 4.6), (2, 5.8), (0.8, 4.6)]),
               ("line", silver, 0.5, 7.4, 3.5, 6.8, 0.25), ("line", silver, 0.5, 9.2, 3.5, 8.6, 0.25)],
        back_m=[("line", red, 4, 0, 4, 12, 0.5), ("poly", red, [(0, 5.8), (4, 7), (4, 7.8), (0, 6.8)]), ("line", dg, 0.6, 9.4, 4, 10)])
    # The red frame goes down along the breast and closes under it.
    frame = [("line", red, 0.35, 1.6, 0.35, 4, 0.35), ("line", red, 0.35, 4, 2.4, 5.4, 0.35), ("line", dg, 0.9, 1.4, 2.4, 2.2)]
    breast = panel(gold, front=frame)
    breast_left = panel(gold, front=[(kind, c, 2.5 - x1, y1, 2.5 - x2, *more) for kind, c, x1, y1, x2, *more in frame])
    blade = panel(gold, back_m=[("line", red, 0.3, 0, 0.3, 5, 0.3), ("line", dg, 0.6, 3.4, 1.7, 3.9)])
    chest = [
        Box("body", -4, 0, -2, 8, 12, 4, belly, grow=(0.45, 0.3, 0.5)),
        Box("body", -2.5, 0.6, -3.0, 5, 5.5, 1, ringed(gold, shade(silver, 0.95), front=[("line", red, 0, 5.3, 5, 5.3, 0.3), ("line", dg, 0.5, 0, 1.2, 1.3), ("line", dg, 4.5, 0, 3.8, 1.3)])),
        Box("body", -4.6, 0.5, -3.25, 2.5, 5.5, 1.5, breast, rot=(0, 7, 0)), Box("body", 2.1, 0.5, -3.25, 2.5, 5.5, 1.5, breast_left, rot=(0, -7, 0)),
        Box("body", -2, 6.6, -2.9, 4, 1.5, 1, g), Box("body", -2, 8.3, -2.9, 4, 1.5, 1, g),
        Box("body", -4.2, -1, -2.3, 2.5, 1.5, 4.5, g, rot=(0, 0, -16)), Box("body", 1.7, -1, -2.3, 2.5, 1.5, 4.5, g, rot=(0, 0, 16)),
        Box("body", -1.5, -0.2, -3.0, 3, 1, 0.5, r),
        Box("body", -4, 0.9, 2.1, 3.5, 5, 1, blade, rot=(5, 0, 3)), Box("body", 0.5, 0.9, 2.1, 3.5, 5, 1, blade, rot=(5, 0, -3)),
        Box("body", -3, 7.8, 1.9, 2.5, 2.5, 1, g), Box("body", 0.5, 7.8, 1.9, 2.5, 2.5, 1, g),
    ]
    # Shoulder to elbow in gold, silver rings at the elbow, then red. Cut at the wrist line by SuitParts.
    sleeve = palm(red, rect(gold, 0, 0, 4, 5), rect(silver, 0, 5, 4, 6), ("line", ds, 0, 5.3, 4, 5.3, 0.1), ("line", ds, 0, 5.7, 4, 5.7, 0.1), ("line", dg, 0.6, 2.6, 0.6, 5, 0.1),
                  rect(gold, 0, 11, 4, 12))
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.35),
        Box("arm", -4.1, -3, -2.75, 4.5, 2.5, 5.5, panel(silver, right=[("poly", gold, [(0, 1.2), (5.5, 1.2), (5.5, 2.5), (0, 2.5)]), ("line", ds, 0, 1.2, 5.5, 1.2, 0.1)],
            front=[("poly", red, [(2.8, 0), (4.5, 0), (4.5, 1.4), (3.6, 1.4)]), ("line", ds, 0, 1.5, 3.4, 1.5, 0.1)], back=[("line", ds, 0, 1.5, 4.5, 1.5, 0.1)]), rot=(0, 0, -9)),
        Box("arm", -4.2, -0.8, -2, 1, 2, 4, g, rot=(0, 0, -4)),
        Box("arm", -3.6, 4.4, -2.5, 5, 4, 5, panel(red, around=[("poly", gold, [(0, 2.2), (5, 1.2), (5, 2.2), (0, 3.2)]), ("line", d, 0, 3.6, 5, 3.6)]), grow=0.05),
        Box("arm", -4.2, 4.8, -1.5, 1, 3.5, 3, panel(red, right=[("line", silver, 0.6, 0.5, 0.6, 3), ("line", silver, 2.4, 0.5, 2.4, 3)])),
        Box("arm", -3.6, 8.6, -2.5, 0.5, 1.5, 5, g),
    ]
    diamond = ("poly", red, [(1.5, 0.9), (2.7, 1.9), (2.7, 3.4), (1.5, 4.4), (0.4, 3.4), (0.4, 1.9)])
    legs = [
        Box("body", -4, 0, -2, 8, 12, 4, waist(gold, red), grow=0.3),
        Box("body", -1.5, 9.8, -2.8, 3, 2.5, 1, panel(gold, front_m=[("line", dg, 0.2, 0, 1, 2.5)])),
        Box("body", -4, 9.7, -2.6, 2, 1.5, 0.5, s, rot=(0, 0, 14)), Box("body", 2, 9.7, -2.6, 2, 1.5, 0.5, s, rot=(0, 0, -14)),
        Box("leg", -2, 0, -2, 4, 12, 4, panel(gold, around=[rect(red, 0, 5.4, 4, 7), ("line", dg, 0, 5.3, 4, 5.3)], back=[("line", red, 2, 0, 2, 5.4, 0.5)]), grow=0.25),
        Box("leg", -1.5, 1.2, -2.7, 3, 4, 0.5, panel(gold, front=[("line", dg, 0.6, 0, 0.6, 3.2), ("line", dg, 0.6, 3.2, 3, 3.6)])),
        Box("leg", -2.8, 0.6, -1.5, 0.5, 5, 3, panel(gold, right=[diamond, ("line", silver, 0.6, 4.7, 2.4, 4.7, 0.2)])),
        Box("leg", -1.5, 5.3, -3, 3, 1.5, 1, panel(red, front=[rect(gold, 1.5, 0, 2.6, 1.5)])),
    ]
    boots = [
        Box("leg", -2, 0, -2, 4, 12, 4, sole(gold, 6.5, rect(red, 0, 6.5, 4, 7), rect(red, 0, 11, 4, 12)), grow=(0.4, 0.02, 0.4)),
        Box("leg", -1, 6.6, -3.1, 2, 0.5, 1, s),
        Box("leg", -1.5, 7.1, -2.9, 3, 3.5, 1, panel(gold, front_m=[("line", dg, 0.4, 0, 0.9, 3.5)])),
        Box("leg", -1.5, 7, 1.9, 3, 3, 1, panel(red, back=[("line", d, 0.4, 0.8, 2.6, 0.8), ("line", d, 0.4, 1.8, 2.6, 1.8)]), rot=(-6, 0, 0)),
        Box("leg", -2.9, 7.6, -1, 0.5, 2.5, 2, panel(red, right=[("line", silver, 1, 0.3, 1, 2.2)])),
        Box("leg", -2, 10, -3.6, 4, 2, 2, panel(red, top=[("line", gold, 0, 1.7, 4, 1.7, 0.4)], front_m=[("line", d, 0, 1, 2, 1)]), grow=(0.25, 0, 0)),
    ]
    return {"head": helmet(Colours(red, gold), chin=gold, ridge=False), "chest": chest + arms, "legs": legs, "feet": boots}


def mark43():
    """The lines of the Mark 42 back in red: gold upper arms and thighs, gold and silver round the belly."""
    red, gold = colours("mark43", "red", "gold")
    silver = colours("mark42", "silver")[0]
    d, dg, ds = seam(red), seam(gold), seam(silver)
    suit = classic(Colours(red, gold),
        belly=panel(red,
            front_m=[("poly", gold, [(0, 6), (1.3, 6), (2.2, 7.2), (1.4, 8), (2.1, 9), (1.4, 9.8), (1.8, 11), (0, 11)]), ("line", dg, 1.3, 6, 2.2, 7.2, 0.12), ("line", dg, 2.2, 7.2, 1.4, 8, 0.12), ("line", dg, 1.4, 8, 2.1, 9, 0.12),
                     ("line", dg, 2.1, 9, 1.4, 9.8, 0.12), ("line", dg, 1.4, 9.8, 1.8, 11, 0.12), ("line", silver, 0.2, 8, 1.2, 8.4, 0.25), ("line", silver, 0.2, 9.8, 1.2, 10.2, 0.25), ("line", d, 2.3, 8.2, 4, 8.4), ("line", d, 2.2, 9.8, 4, 10)],
            sides=[("poly", d, [(0.6, 1.8), (3.4, 1.8), (3.4, 4.8), (2, 6), (0.6, 4.8)]), ("poly", red, [(0.9, 2.1), (3.1, 2.1), (3.1, 4.6), (2, 5.6), (0.9, 4.6)]), ("line", silver, 0.5, 7.6, 3.5, 7, 0.25), ("line", gold, 0.5, 9.4, 3.5, 8.8, 0.3)],
            back_m=[("line", d, 4, 0, 4, 12, 0.4), ("line", gold, 0, 6.6, 4, 7.6, 0.25), ("line", d, 0.6, 9.4, 4, 10)]),
        middle=ringed(red, shade(silver, 0.95), front=[("line", gold, 0.6, 5.3, 4.4, 5.3, 0.22), ("line", d, 0.5, 0, 1.2, 1.3), ("line", d, 4.5, 0, 3.8, 1.3)]),
        breast=panel(red, front=[("line", d, 0.4, 1.6, 0.4, 4, 0.3), ("line", gold, 0.4, 4.2, 2.5, 5.3, 0.25), ("line", d, 0.9, 1.4, 2.4, 2.2)]),
        neck=panel(red), clip=panel(gold), flank=None, pivot=None, cap=None,
        shoulder=panel(red, right=[rect(silver, 1.2, 0, 4.3, 1.3), ("line", ds, 1.2, 1.4, 4.3, 1.4, 0.1), ("line", d, 0, 2.3, 5.5, 2.3)], front=[("poly", silver, [(0, 0), (2, 0), (1.2, 1.3), (0, 1.3)]), ("line", d, 0, 2.3, 4.5, 2.3)], back=[("line", d, 0, 2.3, 4.5, 2.3)]),
        sleeve=palm(red, rect(gold, 0, 2, 4, 5), ("line", dg, 0.7, 2, 0.7, 5, 0.1), rect(silver, 0, 5, 4, 6), ("line", ds, 0, 5.3, 4, 5.3, 0.1), ("line", ds, 0, 5.7, 4, 5.7, 0.1), ("line", d, 0, 10.6, 4, 10.6)), elbow=None,
        forearm=panel(red, around=[("poly", gold, [(0, 2.2), (5, 1.2), (5, 1.9), (0, 2.9)]), ("line", d, 0, 3.6, 5, 3.6)]), flare=panel(red, right=[("line", silver, 0.7, 0.6, 0.7, 3.4), ("line", silver, 2.3, 0.6, 2.3, 3.4)]),
        belt=panel(red, front_m=[("line", d, 0.2, 0, 1, 2.5)]), hip=panel(silver),
        thigh_side=panel(gold, right=[("poly", red, [(1.5, 0.9), (2.7, 1.9), (2.7, 3.4), (1.5, 4.4), (0.4, 3.4), (0.4, 1.9)]), ("line", silver, 0.6, 5, 2.4, 5, 0.2)]),
        thigh_plate=panel(gold, front=[("line", dg, 0.6, 0, 0.6, 2.7), ("line", dg, 0.6, 2.7, 3, 3.1)]), knee=panel(red, front=[rect(gold, 1.7, 0, 2.6, 1.5)]),
        shin=panel(red, front=[("line", d, 0.4, 0, 0.9, 3), ("line", d, 2.6, 0, 2.1, 3), rect(silver, 1, 0, 2, 0.5)]), toe=panel(red, top=[("line", gold, 0, 1.7, 4, 1.7, 0.35)], front_m=[("line", d, 0, 0.9, 2, 0.9)]))
    return suit


def mark46():
    """Bleeding edge before its time: dark red and silver, gold kept for the face, small lights all over."""
    red, gold, silver = colours("mark46", "red", "gold", "silver")
    d, ds, steel = seam(red), seam(silver), shade(silver, 0.62)
    s = panel(silver)
    suit = classic(Colours(red, silver), head=helmet(Colours(red, gold), ridge=False),
        belly=panel(red, front_m=[("poly", steel, [(0, 5.6), (1.5, 6.4), (1.1, 8.4), (1.6, 10.6), (0, 11.2)]), ("line", silver, 1.5, 6.4, 1.1, 8.4, 0.15), ("line", silver, 1.1, 8.4, 1.6, 10.6, 0.15), ("line", d, 1.7, 7.6, 4, 7.9), ("line", d, 1.5, 9, 4, 9.3), ("line", d, 1.8, 10.4, 4, 10.7)],
            sides=[rect(steel, 0, 5.8, 4, 11), ("line", ds, 0, 7.4, 4, 7.4, 0.1), ("line", ds, 0, 9, 4, 9, 0.1), ("line", d, 2, 0, 2, 5.6, 0.1)],
            back_m=[("line", steel, 4, 0, 4, 12, 0.45), ("line", d, 0.4, 6.4, 3.5, 7.4), ("line", d, 0.8, 9.2, 3.5, 10)]),
        middle=ringed(red, silver, front=[("line", d, 0.8, 5.5, 1.5, 4.7), ("line", d, 4.2, 5.5, 3.5, 4.7)]),
        breast=panel(red, front=[("poly", silver, [(0, 0), (1.5, 0), (0.7, 1.3), (0, 1.5)]), ("line", ds, 1.6, 0, 0.7, 1.4, 0.1), ("line", d, 0.3, 3.8, 2.5, 5), ("line", d, 1.2, 1.4, 2.5, 2)]), under=panel(red, front_m=[rect(steel, 0, 0, 1.2, 1.5)]),
        neck=s, clip=panel(red), flank=None, pivot=light(red, silver), cap=None, shoulder=panel(red, around=[("line", silver, 0, 2.7, 5.5, 2.7, 0.22), ("line", d, 0, 1.4, 5.5, 1.4, 0.1)]),
        sleeve=palm(red, rect(silver, 0, 2, 4, 5.4), ("poly", red, [(1.2, 2), (2.8, 2), (2.4, 4.6), (1.6, 4.6)]), ("line", ds, 1.1, 2, 1.5, 4.7, 0.1), ("line", ds, 2.9, 2, 2.5, 4.7, 0.1), rect(steel, 0, 5.4, 4, 6.3), ("line", d, 0, 10.6, 4, 10.6)), elbow=None,
        forearm=panel(red, around=[("poly", silver, [(0, 0), (5, 0), (4.2, 0.9), (0.8, 0.9)]), ("line", d, 1.4, 1, 1.7, 4, 0.1), ("line", d, 3.6, 1, 3.3, 4, 0.1)]), flare=panel(silver, right=[rect(red, 0.8, 0.7, 2.2, 3.3), ("disc", CYAN, 1.5, 1.3, 0.35)]),
        thigh=panel(silver, around=[rect(red, 0, 0, 4, 1.7), ("line", d, 0, 1.8, 4, 1.8)], back=[rect(red, 0.8, 1.7, 3.2, 6.4), ("line", ds, 0.7, 1.8, 0.7, 6.4, 0.1), ("line", ds, 3.3, 1.8, 3.3, 6.4, 0.1)]),
        thigh_plate=panel(silver, front=[("poly", red, [(0, 0), (3, 0), (2.4, 1.4), (0.6, 1.4)]), ("line", ds, 0.6, 1.5, 2.4, 1.5, 0.1), ("line", ds, 1.5, 1.6, 1.5, 3.5, 0.1), ("line", ds, 0.5, 2.6, 2.5, 2.6, 0.1)]),
        thigh_side=panel(red, right=[("disc", silver, 1.5, 1.2, 0.68), ("disc", CYAN, 1.5, 1.2, 0.42), ("line", d, 0, 2.6, 3, 2.6), ("line", silver, 1.5, 3.2, 1.5, 5, 0.3)]), knee=panel(red, front=[rect(silver, 1, 0, 2, 1.5)]),
        shin=panel(red, front=[("disc", silver, 1.5, 0.8, 0.68), ("disc", CYAN, 1.5, 0.8, 0.42), ("line", d, 0.5, 0, 0.9, 3), ("line", d, 2.5, 0, 2.1, 3)]), ankle=panel(silver), toe=panel(red, top=[("line", silver, 0, 1.7, 4, 1.7, 0.3)], front_m=[("line", d, 0, 0.9, 2, 0.9)]))
    suit["chest"] += pair("body", -3.6, 9.2, -2.9, 1.5, 1.5, 0.5, light(red, silver))
    return suit


def mark47():
    """Red breast and shoulders over a gold and silver body: gold upper arms and belly bands, silver flanks, gold thighs, red boots."""
    red, gold, silver = colours("mark47", "red", "gold", "silver")
    d, dg, ds = seam(red), seam(gold), seam(silver)
    s, g = panel(silver), panel(gold)
    suit = classic(Colours(red, gold), head=helmet(Colours(red, gold), notch=gold, ridge=False),
        belly=panel(silver, front_m=[("poly", gold, [(1.6, 6), (4, 6), (4, 11.2), (2.2, 11.2), (1.4, 8.6)]), ("line", dg, 1.6, 6, 1.4, 8.6, 0.12), ("line", dg, 1.4, 8.6, 2.2, 11.2, 0.12), ("line", dg, 1.6, 7.6, 4, 7.9), ("line", dg, 1.6, 9.2, 4, 9.5), ("line", ds, 0, 7.8, 1.4, 7.5, 0.1), ("line", ds, 0, 9.4, 1.6, 9.1, 0.1)],
            sides=[rect(red, 0, 0, 4, 5.8), ("line", ds, 0, 7.4, 4, 7.4, 0.1), ("line", ds, 0, 9, 4, 9, 0.1), ("line", d, 0, 5.8, 4, 5.8)],
            back_m=[rect(red, 0, 0, 4, 6.4), ("line", d, 0.4, 6.4, 4, 7), ("line", ds, 0, 8.2, 4, 8.6, 0.1), ("line", ds, 0, 9.8, 4, 10.2, 0.1)]),
        middle=ringed(red, silver, front=[("line", d, 0.6, 5.5, 1.3, 4.8), ("line", d, 4.4, 5.5, 3.7, 4.8), ("line", silver, 2.5, 0, 2.5, 0.7, 0.5)]),
        breast=panel(red, front=[("line", d, 0.3, 0.6, 0.9, 4), ("line", d, 0.9, 4, 2.5, 5), ("poly", silver, [(0, 4.2), (0.7, 4.4), (1.8, 5.5), (0, 5.5)])]), under=panel(gold, front_m=[rect(silver, 0, 0, 1.3, 1.5), ("line", ds, 1.4, 0, 1.6, 1.5, 0.1)]),
        neck=panel(red), clip=s, flank=None, pivot=None, cap=panel(red, top=[("line", gold, 0, 2, 3.5, 2, 0.3)]), loin=s,
        shoulder=panel(red, around=[("line", gold, 0, 2.7, 5.5, 2.7, 0.22), ("line", d, 0, 1.6, 5.5, 1.6, 0.1)]),
        sleeve=palm(red, rect(gold, 0, 2, 4, 4.8), ("line", dg, 0.4, 3.3, 3.6, 3.3, 0.1), ("line", dg, 2, 3.4, 2, 4.8, 0.1), rect(silver, 0, 4.8, 4, 6.3), ("line", ds, 0, 5.3, 4, 5.3, 0.1), ("line", ds, 0, 5.8, 4, 5.8, 0.1), ("line", d, 0, 10.6, 4, 10.6)), elbow=None,
        forearm=panel(red, around=[("poly", gold, [(1.4, 0), (3.6, 0), (2.9, 2.6), (2.1, 2.6)]), ("line", dg, 1.3, 0, 2.1, 2.7, 0.1), ("line", dg, 3.7, 0, 2.9, 2.7, 0.1), rect(silver, 0, 3.5, 5, 4)]), flare=panel(red, right=[("line", gold, 1.5, 0.6, 1.5, 3.4, 0.25)]),
        belt=panel(red, front=[("line", d, 0, 0.9, 3, 0.9, 0.1)]), hip=s, thigh_side=panel(red, right=[("line", d, 0, 2.6, 3, 2.6), rect(silver, 0.9, 3.2, 2.1, 5)]),
        thigh_plate=panel(gold, front=[("line", dg, 0.5, 0, 0.9, 3.5, 0.1), ("line", dg, 2.5, 0, 2.1, 3.5, 0.1), rect(silver, 1.1, 2.7, 1.9, 3.5)]), knee=panel(red, front=[rect(gold, 1, 0, 2, 0.7)]),
        shin=panel(red, front=[("poly", silver, [(1.1, 0.4), (1.9, 0.4), (1.7, 2.6), (1.3, 2.6)]), ("line", d, 0.5, 0, 0.9, 3), ("line", d, 2.5, 0, 2.1, 3)]), ankle=panel(silver))
    return suit


def mark50():
    """Nanotech: one skin without joints, dark red with thin gold lines, grey on the flanks and inside the limbs, a flat six-sided
    housing on the chest. Nothing is bolted on."""
    red, gold, silver = colours("mark50", "red", "gold", "silver")
    d, grey = seam(red), shade(silver, 0.62)
    thin = 0.14
    r = panel(red)
    return classic(Colours(red, gold), head=helmet(Colours(red, gold), notch=gold, ridge=False),
        belly=panel(red, front_m=[("poly", grey, [(0, 5.4), (1.6, 6.6), (1.1, 9.4), (1.9, 12), (0, 12)]), ("line", gold, 1.6, 6.6, 1.1, 9.4, thin), ("line", gold, 1.1, 9.4, 1.9, 12, thin), ("line", gold, 0, 5.4, 1.6, 6.6, thin),
                                  ("line", d, 1.9, 7.8, 4, 8.4), ("line", d, 1.6, 9.6, 4, 10.2), ("line", gold, 3.2, 11.4, 4, 10.9, thin)],
            sides=[rect(grey, 0, 5.4, 4, 12), ("line", gold, 0, 5.3, 4, 4.4, thin), ("line", d, 1, 7, 3, 11, 0.1)],
            back_m=[("line", d, 4, 0, 4, 12, 0.2), ("line", gold, 0.3, 0.6, 2.4, 5.6, thin), ("line", gold, 2.4, 5.6, 2.4, 11, thin), ("poly", grey, [(0, 6), (1.7, 7.6), (1.7, 12), (0, 12)])]),
        middle=hexagon(red, shade(gold, 1.1)), under=panel(red, front_m=[("line", gold, 1.2, 0, 2.6, 1.5, thin)]),
        breast=panel(red, front=[("line", gold, 0.2, 1, 1.2, 3.2, thin), ("line", gold, 1.2, 3.2, 1.2, 5.5, thin), ("line", d, 1.2, 3.2, 2.5, 2.9)]),
        neck=panel(red, front=[("line", gold, 0, 0.7, 2.5, 0.7, thin)]), clip=None, flank=None, blade=None, loin=None, spine=None, pivot=None, cap=None,
        shoulder=panel(red, around=[("line", gold, 0, 2.6, 5.5, 2.6, thin)], front=[("line", d, 0.8, 0, 1.6, 2.4)], back=[("line", d, 0.8, 0, 1.6, 2.4)]),
        sleeve=palm(red, rect(grey, 0, 3, 4, 6.4), ("poly", red, [(0.9, 3), (3.1, 3), (2.4, 6.4), (1.6, 6.4)]), ("line", gold, 0.9, 3, 1.6, 6.4, thin), ("line", gold, 3.1, 3, 2.4, 6.4, thin), ("line", d, 0, 10.6, 4, 10.6)), elbow=None,
        forearm=panel(red, around=[("line", gold, 0.6, 0, 1.6, 2, thin), ("line", gold, 1.6, 2, 1.6, 4, thin), ("line", d, 3.6, 0.6, 3.2, 4, 0.1)]), flare=None,
        belt=panel(red, front_m=[("line", gold, 0.3, 0, 1.2, 2.5, thin)]), hip=None,
        thigh=panel(red, around=[("line", gold, 0.5, 0.6, 1.2, 6.4, thin)], left=[rect(grey, 0, 0, 4, 6.8)], back=[("poly", grey, [(1, 1.4), (3, 1.4), (2.6, 6.8), (1.4, 6.8)])]),
        thigh_plate=panel(red, front=[("line", gold, 0.4, 0, 1.1, 2.6, thin), ("line", gold, 2.6, 0, 1.9, 2.6, thin), ("line", gold, 1.1, 2.6, 1.9, 2.6, thin)]), thigh_side=None, knee=panel(red, front_m=[("line", d, 0.6, 0, 1, 1.5)]),
        boot=sole(red, 6.5, ("line", gold, 0, 9.8, 4, 9.8, thin)), cuff=None, shin=panel(red, front=[("line", gold, 0.6, 0, 1.2, 3, thin), ("line", gold, 2.4, 0, 1.8, 3, thin)]), ankle=None)


def nano_thrusters(suit):
    """What a suit of nanites makes when it is pushed: two engines out of the back, and both boots in one bell. Each leg wears its half of
    it, up to the middle of the body."""
    red, gold, silver = (hexc(PAL[suit][k]) for k in ("red", "gold", "silver"))
    r, g, s, k = plate(red, 93), plate(gold, 94), plate(silver, 95), plate(TI_DARK, 96)

    def ring(face, x, y, w, h):
        return CYAN if face != "top" else k(face, x, y, w, h)

    def bell(face, x, y, w, h):
        """From below, half of a round light: its middle is at the inner edge."""
        if face != "bottom":
            return k(face, x, y, w, h)
        d = math.hypot(w - 1 - x, y - (h - 1) / 2)
        return ARC if d < h * 0.24 else CYAN if d < h * 0.42 else TI_DARK

    def nozzle(face, x, y, w, h):
        if face != "bottom":
            return k(face, x, y, w, h)
        d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return ARC if d < w * 0.28 else CYAN if d < w * 0.45 else TI_DARK

    jets = [Box("leg", -2.6, 5, -2.5, 4.5, 3, 5, r, grow=(0.1, 0, 0.1)), Box("leg", -3.1, 8, -3, 5, 2.5, 6, r), Box("leg", -3.6, 10.5, -3.5, 5.5, 0.5, 7, ring),
            Box("leg", -3.6, 11, -3.5, 5.5, 1.5, 7, g), Box("leg", -3.1, 12.5, -3, 5, 2, 6, bell),
            Box("leg", -4.6, 6, -0.5, 1.5, 6, 1, s), Box("leg", -5.1, 9, -0.5, 1, 5, 1, g),
            Box("leg", -1.1, 6, 2.6, 1, 6, 1.5, s), Box("leg", -1.1, 6.5, -3.6, 2, 3, 1, g)]
    booster = [Box("body", -1.5, 1, 2.2, 3, 9, 2, k), Box("body", -0.5, 2, 4.2, 1, 6, 0.5, ring), *(b for x in (-1, 1) for b in (
        Box("body", x * 4 - 2, 0, 3.5, 4, 8, 4, r), Box("body", x * 4 - 1.5, -2, 4, 3, 2, 3, s), Box("body", x * 4 - 2, 3, 3.5, 4, 0.5, 4, ring, grow=0.08),
        Box("body", x * 4 - 2, 8, 3.5, 4, 1, 4, g, grow=0.1), Box("body", x * 4 - 1.5, 9, 4, 3, 2.5, 3, nozzle),
        Box("body", x * 6.75 - 0.5, 1, 5, 1, 9, 3, g), Box("body", x * 7.75 - 0.5, 4, 5.5, 1, 8, 2, r), Box("body", x * 4 - 0.5, 1, 7.5, 1, 6, 1, s)))]
    return {"nano_jets": jets} if suit == "mark50" else {f"{suit}_jets": jets, f"{suit}_booster": booster}


def nano_tools():
    """What the right arm of the Mark 50 turns into. -y is the shoulder, +y goes past the fist."""
    p = PAL["mark50"]
    red, gold, silver = (hexc(p[k]) for k in ("red", "gold", "silver"))
    r, g, s, k = plate(red, 93), plate(gold, 94), plate(silver, 95), plate(TI_DARK, 96)

    def edge(face, x, y, w, h):
        return CYAN if face in ("front", "back") else s(face, x, y, w, h)

    def muzzle(face, x, y, w, h):
        if face != "bottom":
            return k(face, x, y, w, h)
        d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return ARC if d < 1.6 else CYAN if d < 3 else TI_DARK

    def field(face, x, y, w, h):
        """Outside of the shield: a lamp, a silver ring around it, seams running out to a gold rim."""
        if face not in ("right", "left"):
            return g(face, x, y, w, h)
        d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        dx, dy = abs(x - (w - 1) / 2), abs(y - (h - 1) / 2)
        if d < 2.2:
            return CYAN
        if d < 3.8:
            return s(face, x, y, w, h)
        if y in (0, h - 1) or (w > h and x in (0, w - 1)):
            return shade(gold, 1.05)
        if abs(dx - dy) < 0.6 or 6.6 < d < 7.4:
            return shade(red, 0.55)
        return metal(shade(red, 1.15 if d < 6.6 else 0.95), x, y, 97, 0.06)

    cuff = Box("arm", -3.5, 4.5, -2.5, 5, 4, 5, r, grow=0.15)
    return {
        "nano_blade": [cuff, Box("arm", -1.5, 8, -1.5, 1, 3, 3, g), Box("arm", -1.5, 10.5, -1.5, 1, 12, 2.5, s),
                       Box("arm", -1.5, 10.5, 1, 1, 12, 0.5, edge, grow=0.05), Box("arm", -1.5, 22.5, -0.5, 1, 2, 1.5, s)],
        "nano_shield": [cuff, Box("arm", -5, -1, -4, 1, 13, 8, field), Box("arm", -4.9, 1, -6, 1, 9, 12, field, grow=-0.05),
                        Box("arm", -4.8, -2.5, -2.5, 0.5, 16, 5, g), Box("arm", -4, 4, -1, 1, 3, 2, k)],
        "nano_cannon": [Box("arm", -4, 2.5, -3, 6, 7, 6, r), Box("arm", -4.5, 3.5, -1.5, 7, 4, 3, g), Box("arm", -3.5, 9.5, -2.5, 5, 5, 5, k),
                        Box("arm", -4, 13.5, -3, 6, 2, 6, muzzle), Box("arm", -4, 10.5, -3, 6, 0.5, 6, edge)],
        "nano_hammer": [cuff, Box("arm", -2, 8, -1, 2, 7, 2, k), Box("arm", -4, 14, -4.5, 6, 6, 9, r),
                        Box("arm", -4.5, 13.5, -5.5, 7, 7, 2, s), Box("arm", -4.5, 13.5, 3.5, 7, 7, 2, s), Box("arm", -4.2, 16.5, -3, 6.5, 1, 6, edge)],
        # Two jaws hinged on the wrist, a lamp between them.
        "nano_clamps": [cuff, Box("arm", -2.5, 8, -2, 3, 2, 4, k), Box("arm", -2, 10, -4, 2, 2, 8, g),
                        Box("arm", -2.5, 11, -5, 3, 5, 2, r), Box("arm", -2.5, 11, 3, 3, 5, 2, r),
                        Box("arm", -2, 15.5, -4, 2, 2, 2, s), Box("arm", -2, 15.5, 2, 2, 2, 2, s), Box("arm", -1.5, 10.5, -0.5, 1, 1.5, 1, edge)],
        # Four little cannons that float around the shoulders; the arm only wears the bracelet that guides them.
        "nano_sentries": [cuff, *(b for x in (-1, 1) for up, out in ((-7, 11), (1.5, 13.5)) for b in (
            Box("body", x * out - 1.5, up, -1, 3, 3, 6, r), Box("body", x * out - 1, up + 0.5, -4, 2, 2, 3, k),
            Box("body", x * out - 1.5, up + 0.5, -4.8, 3, 2, 1, edge), Box("body", x * out - 2, up + 1, 1, 4, 1, 3, g)))],
        # Out of the back: two long engines, fins, and the light inside the nozzles.
        "nano_booster": [Box("body", -2, 1.5, 2.2, 4, 7, 2.5, k), *(b for x in (-1, 1) for b in (
            Box("body", x * 4.5 - 2, -1, 3, 4, 9, 4, r), Box("body", x * 4.5 - 1.5, -2.5, 3.5, 3, 2, 3, g),
            Box("body", x * 4.5 - 1.5, 8, 3.5, 3, 2.5, 3, k), Box("body", x * 4.5 - 1, 10.5, 4, 2, 0.5, 2, muzzle),
            Box("body", x * 7 - 0.5, 2, 4, 1, 8, 4, s), Box("body", x * 4.5 - 0.5, 0, 6.5, 1, 7, 1, g)))],
    }


def cloak():
    """Cloak of Levitation: a stiff collar standing around the head, two brooches, and long folds to a pointed hem, woven with gold."""
    cloth_, lining, trim = colours("cloak_of_levitation", "cloth", "lining", "trim")
    deep, dt, c = shade(cloth_, 0.6), seam(trim), cloth(cloth_, 33, 0.05)

    def weave(u, v):
        """Checks of the border."""
        return trim if (int(u * 2) + int(v * 2)) % 2 else shade(trim, 0.45)

    def back(face, x, y):
        side, m = min(x, 10 - x), abs(x - 5)
        if face == "front":
            return shade(lining, 1.35) if (int(x * 2) + int(y * 2)) % 6 == 0 else shade(lining, 1 + 0.05 * noise(int(x * 2), int(y * 2), 31))
        if y > 21.4 - 0.32 * m or side < 0.6:
            return weave(x, y)
        if abs(y - 20.6 + 0.32 * m) < 0.14 or 0.9 < side < 1.15:
            return trim
        for centre, r in ((6.6, 2.2), (15.6, 2.8)):                         # two lozenges and the stem between them
            far = m + abs(y - centre)
            if abs(far - r) < 0.2 or abs(far - r * 0.55) < 0.16 or far < 0.4:
                return trim
        if m < 0.14 and 9.4 < y < 12.2 or abs(m - (y - 1) * 0.55) < 0.16 and 1 < y < 4.4:
            return trim
        return shade(cloth_, 1 + 0.13 * math.sin(x * 2.2) + 0.05 * noise(int(x * 2), int(y * 2), 32))

    @fine
    def collar(face, x, y, w, h):
        u, v = (x + 0.5) / 4, (y + 0.5) / 4
        if face == "top" or v < 0.5:
            return weave(u, v)
        if 0.75 < v < 1:
            return trim
        inwards = face in ("front", "left")
        return shade(lining if inwards else cloth_, 1 + 0.05 * noise(x // 2, y // 2, 33)) if h < 8 or inwards or (x + y) % 16 not in (0, 1) and (x - y) % 16 not in (0, 1) else deep

    yoke = sewn(c, top=[("line", trim, 0.4, 0, 0.4, 6, 0.14)], front=[("line", trim, 0, 0.8, 4, 0.8, 0.14)], sides=[("line", trim, 0, 0.8, 6, 0.8, 0.14)], back=[("line", trim, 0, 0.8, 4, 0.8, 0.14)])
    tail = sewn(c, front=[rect(trim, 0, 0, 0.3, 7), rect(trim, 1.7, 0, 2, 7), *(rect(dt, a, y + 0.5 * (a > 1), a + 0.3, y + 0.25 + 0.5 * (a > 1)) for a in (0, 1.7) for y in range(7)),
                          ("poly", trim, [(1, 3.2), (1.5, 4.2), (1, 5.2), (0.5, 4.2)]), rect(trim, 0, 6.2, 2, 6.5)])
    rings = [(0.35, dt), (0.65, shade(trim, 1.25)), (0.9, dt), (1.5, trim)]
    return {"chest": [
        *hanging(-5, 0.2, 2.8, 2, 5, 23, back, 7, 1.7),
        *pair("body", -5.6, -0.8, -2.8, 4, 1, 6.5, yoke, rot=(0, 0, -7)), Box("body", -5, -0.5, 2.7, 10, 1.5, 2, c),
        Box("body", -5, -4.8, 4.7, 10, 5.5, 0.5, collar, rot=(-13, 0, 0)),
        *pair("body", -5.7, -4.3, 0.6, 0.5, 5, 4.5, collar, rot=(0, -6, -12)), *pair("body", -5.3, -3.2, -2.3, 0.5, 3, 3, collar, rot=(10, 14, -16)),
        *pair("body", -4.6, 0.6, -3.15, 2, 7, 0.5, tail, rot=(0, 0, 5)), *pair("body", -4.2, -0.2, -3.2, 2.5, 1.5, 0.5, c, rot=(0, 0, 12)),
        *boss("body", "front", -3, 0.9, -3.75, 1.5, rings), *boss("body", "front", 3, 0.9, -3.75, 1.5, rings),
    ]}


# ------------------------------------------------------------------------------------------------ Mark I
def mark1():
    """Cave-built scrap iron, after the suit on display: a riveted dome with two black slits, overlapping plates bolted round the
    reactor, a bent plate under it, pads beside the neck, a flamethrower on the forearm."""
    iron, rust = colours("mark1", "steel", "rust")
    d, dark, bolt = seam(iron), shade(iron, 0.55), shade(iron, 1.4)
    brass, hose = hexc("#7E6238"), hexc("#4A3A2C")

    def scrap(seed, tone=1.0, **faces):
        """Beaten steel: uneven, stained, scratched, over whatever is drawn on it."""
        plain = panel(shade(iron, tone), **faces)

        @fine
        def paint(face, x, y, w, h):
            c = plain(face, x, y, w, h)
            if c in (None, BLACK, REACTOR_OFF, CYAN, ARC):
                return c
            stain, dent = noise(x // 4, y // 5, seed), noise(x // 6, y // 3, seed + 9)
            if stain > 0.93 and noise(x // 2, y // 2, seed + 5) > -0.4:
                return shade(rust, 1.35)
            return shade(c, 0.88 if dent < -0.7 else 1.07 if dent > 0.75 else 1.0)
        paint.metal = True
        return paint

    def bolts(*spots):
        return [s for x, y in spots for s in (("disc", shade(iron, 0.7), x, y, 0.3), ("disc", shade(iron, 1.25), x, y, 0.16))]

    def welt(w, h):
        return bolts((0.6, 0.6), (w - 0.6, 0.6), (0.6, h - 0.6), (w - 0.6, h - 0.6))

    slits = [rect(d, 0.9, 2.5, 3.5, 3.9), rect(BLACK, 1.2, 2.8, 3.2, 3.6), ("line", d, 0, 4.7, 4.5, 4.7, 0.14), *(rect(BLACK, x, 5.9, x + 0.5, 6.3) for x in (1.3, 2.4, 3.5)), ("line", d, 0, 7.6, 4.5, 7.6, 0.12)]
    head = [
        Box("head", -4, -8, -4, 8, 8, 8, scrap(6, back=[("line", d, 4, 0, 4, 8), *bolts((1, 1), (7, 1), (1, 7), (7, 7))], sides=[("line", d, 0, 3.4, 8, 3.4), *bolts((1.2, 2.4), (4, 2.4), (6.8, 2.4))]), grow=(0.6, 0.5, 0.6)),
        Box("head", -4.5, -7.8, -5.3, 9, 8, 1, scrap(5, front_m=slits + bolts((0.5, 0.7), (0.5, 7)))),
        Box("head", -4, -8.9, -4.6, 8, 1, 8.5, scrap(12, 1.05)), Box("head", -3, -9.3, -3.5, 6, 0.5, 6.5, scrap(13, 1.08)),        # the dome
        *pair("head", -5.2, -5.6, -2, 0.5, 3.5, 4, scrap(14, 0.8, sides=bolts((0.7, 0.7), (3.3, 0.7), (0.7, 2.8), (3.3, 2.8)))),
        Box("head", -4.6, -0.7, -4.9, 9, 1, 9.5, scrap(15, 0.7)),
    ]
    bracket = panel(dark, front=[("disc", iron, 2.5, 2.9, 2.3), ("disc", d, 2.5, 2.9, 1.95), ("disc", brass, 2.5, 2.9, 1.75), ("disc", REACTOR_OFF, 2.5, 2.9, 1.5),
                                 *(("line", bolt, 2.5 + 2 * a, 2.9 + 2 * b, 2.5 + 2.7 * a, 2.9 + 2.7 * b, 0.2) for a, b in ((0.9, 0.5), (-0.9, 0.5), (0.7, -0.75), (-0.7, -0.75)))])
    chest = [
        Box("body", -4, 0, -2, 8, 12, 4, scrap(7, 0.7, front_m=[("line", d, 0, y, 4, y) for y in (8, 9.5, 11)], sides=[("line", d, 0, y, 4, y) for y in (6, 8, 10)]), grow=(0.7, 0.3, 0.7)),
        Box("body", -2.5, 0.6, -3.05, 5, 5.5, 1, bracket),
        *pair("body", -5, 0, -3.8, 3, 3, 1.5, scrap(1, 1.05, front=[("line", d, 0, 2.4, 3, 2), *bolts((0.6, 0.6), (2.3, 0.6))]), (0, 6, 5)),
        *pair("body", -4.8, 2.8, -3.6, 2.5, 3, 1.5, scrap(3, 0.95, front=welt(2.5, 3)), (0, 6, -8)),
        *pair("body", -3.9, 5.4, -4, 4, 2, 1, scrap(2, 1.1, front=bolts((0.6, 0.6), (0.6, 1.4), (3.2, 1.1))), (0, 0, 20)),                      # bent plate under the reactor
        Box("body", -3.5, 7.8, -3.5, 7, 3, 1, scrap(8, 1.0, front_m=[("line", d, 0, 1.5, 3.5, 1.9), *bolts((0.6, 0.7), (0.6, 2.4))])),
        *pair("body", -4.4, -1.5, -2.8, 2, 1.5, 4.5, scrap(9, 0.9, front=[rect(d, 0.5, 0.4, 1.5, 1.1)], top=[("line", d, 0, 1, 2, 1), ("line", d, 0, 3, 2, 3)]), (0, 0, -8)),     # pads
        Box("body", -4, 1, 2.6, 8, 8, 2, scrap(10, 0.85, back=welt(8, 8) + [("line", d, 4, 0, 4, 8), rect(TI_DARK, 1.2, 1.6, 3, 3), rect(TI_DARK, 5, 1.6, 6.8, 3)])),                      # fuel pack
        *pair("body", -3.8, 0, 3.4, 2, 9, 2, scrap(11, 0.75, back=[rect(brass, 0, 1.4, 2, 1.9), rect(brass, 0, 6.6, 2, 7.1)])),
        *pair("body", -5.2, 5.5, -2, 0.5, 4.5, 1, panel(hose, around=[("line", dark, 0, y, 1, y, 0.12) for y in (0.5, 1.2, 1.9, 2.6, 3.3, 4)])),
    ]

    def nozzle(face, x, y, w, h):
        return BLACK if face == "bottom" else brass if y < 3 or y % 8 < 2 else dark

    sleeve = scrap(16, 0.75, around=[rect(TI_DARK, 0, 5.6, 4, 6.6), ("line", d, 0, 3.2, 4, 3.2), rect(hose, 0, 10.4, 4, 12)], bottom=[rect(BLACK, 1, 1, 3, 3)])
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.55),
        Box("arm", -4.8, -3.6, -3, 5.5, 3.5, 6, scrap(17, 1.05, front=[("line", d, 0, 2.7, 5.5, 2.5), *bolts((0.7, 0.7), (4.7, 0.7))], right=[("line", d, 0, 2.7, 6, 2.7), *bolts((0.8, 0.8), (3, 0.8), (5.2, 0.8))]), rot=(0, 0, -5)),
        Box("arm", -4.2, -4.3, -2, 4, 1, 4, scrap(18, 0.95), rot=(0, 0, -5)),
        Box("arm", -4.6, -0.2, -2.5, 1, 2.5, 5, scrap(19, 0.85, right=bolts((0.7, 1.2), (4.3, 1.2)))),
        Box("arm", -4.2, 4, -3, 6, 5, 6, scrap(20, 1.0, around=[("line", d, 0, 3.6, 6, 3.6), *bolts((0.7, 0.7), (5.3, 0.7), (0.7, 4.4), (5.3, 4.4))])),                                     # oversized forearm
        Box("arm", -4.8, 3.5, -1, 1, 6, 2, scrap(21, 0.7, right=[rect(brass, 0.4, 0.8, 1.6, 1.4), rect(brass, 0.4, 4.6, 1.6, 5.2)])),
        Box("arm", -2, 5, -4.2, 2, 6, 1.5, nozzle),                         # flamethrower barrel
        Box("arm", -3.6, 9, -2.7, 5, 1, 5.5, scrap(22, 0.8)),
    ]

    def low(painter, top):
        @fine
        def paint(face, x, y, w, h):
            return None if face == "top" or face != "bottom" and y < top * 4 else BLACK if face == "bottom" else painter(face, x, y, w, h)
        paint.metal = True
        return paint

    legs = [
        Box("body", -4, 0, -2, 8, 12, 4, low(scrap(23, 0.7), 9), grow=0.5),
        Box("body", -2.5, 9.4, -3.3, 5, 3, 1, scrap(24, 0.95, front_m=[("poly", d, [(0, 2), (1, 3), (0, 3)]), *bolts((0.6, 0.6))])),
        Box("leg", -2, 0, -2, 4, 12, 4, scrap(25, 0.8, around=[rect(TI_DARK, 0, 5, 4, 6.2)]), grow=0.4),
        Box("leg", -2.2, 0.6, -3.1, 4, 4, 1, scrap(26, 1.05, front=welt(4, 4) + [("line", d, 0, 3, 4, 2.6)])),
        Box("leg", -3.2, 0, -2, 1, 5, 4, scrap(27, 0.9, right=[("line", d, 0, 2.5, 4, 2.5), *bolts((0.7, 0.8), (3.3, 0.8), (0.7, 4.2), (3.3, 4.2))])),
        Box("leg", -2, 4.9, -3.4, 4, 2, 1.5, scrap(28, 0.9, front=[("disc", d, 2, 1, 0.85), ("disc", bolt, 2, 1, 0.55)])),
    ]
    boots = [
        Box("leg", -2, 0, -2, 4, 12, 4, low(scrap(29, 0.8), 6.5), grow=(0.55, 0.02, 0.55)),
        Box("leg", -2.4, 6.8, -3.2, 4.5, 3, 1, scrap(30, 1.05, front=welt(4.5, 3) + [("line", d, 2.25, 0, 2.25, 3)])),
        Box("leg", -2.8, 9.6, -3.9, 5.5, 2.5, 3, scrap(31, 0.95, front=[("line", d, 0, 1.3, 5.5, 1.3), *bolts((0.7, 0.6), (4.8, 0.6))])),
        Box("leg", -3.4, 6.6, -1, 1, 4.5, 2, scrap(32, 0.7, right=[rect(brass, 0.6, 0.5, 1.4, 4)])),
        Box("leg", -1, 7, 2.2, 2, 4, 1.5, scrap(33, 0.7, back=[rect(TI_DARK, 0.4, 0.6, 1.6, 3.4)])),
    ]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


# ------------------------------------------------------------------------------------------------ Prototype rig
def prototype_rig():
    """Flight test rig: no armour at all, only a harness, wires, gauntlets with bare repulsors and boot jets."""
    p = PAL["prototype_rig"]
    frame, copper = hexc(p["frame"]), hexc(p["copper"])
    f, k, cu = plate(shade(frame, 1.15), 1), plate(hexc(p["frame_shade"]), 2), plate(copper, 3)
    strap = plate(hexc("#2B2D31"), 4)

    def wire(face, x, y, w, h):
        return shade(copper, 1.2 if y % 2 else 0.8)

    def disc(face, x, y, w, h):
        if face != "bottom":
            return shade(frame, 1.0 if y == 0 else 0.7)
        dd = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return ARC if dd < 1.6 else CYAN if dd < 2.7 else TI if dd < 3.9 else TI_DARK

    chest = [
        Box("body", -3.6, -0.3, -2.6, 1.5, 12, 0.5, strap), Box("body", 2.1, -0.3, -2.6, 1.5, 12, 0.5, strap),
        Box("body", -3.6, -0.3, 2.1, 1.5, 12, 0.5, strap), Box("body", 2.1, -0.3, 2.1, 1.5, 12, 0.5, strap),
        Box("body", -3.6, -0.5, -2.5, 1.5, 0.5, 5, strap), Box("body", 2.1, -0.5, -2.5, 1.5, 0.5, 5, strap),
        Box("body", -4.5, 8.4, -2.6, 9, 1.5, 5, strap),
        Box("body", -1.5, 7.9, -3.2, 3, 2.5, 1, k),                         # buckle
        Box("body", -2.5, 2, 2.4, 5, 6, 2, f), Box("body", -1.5, 3, 4.1, 3, 4, 0.5, cu),            # battery pack
        Box("body", -3, 1.2, 2.6, 1, 2, 1, wire), Box("body", 2, 1.2, 2.6, 1, 2, 1, wire),
    ]
    arms = [
        Box("arm", -3.4, -0.5, -2.4, 5, 1, 5, strap),
        Box("arm", -3.6, 0.4, -0.5, 0.5, 4.5, 1, wire),
        Box("arm", -3.6, 4.6, -2.5, 5, 1, 5, f),                            # forearm rings
        Box("arm", -3.6, 7.6, -2.5, 5, 1, 5, f),
        Box("arm", -3.9, 4.6, -1, 1, 4.5, 2, k), Box("arm", 0.8, 4.6, -1, 1, 4.5, 2, k),
        Box("arm", -2, 4.6, -2.9, 2, 4, 0.5, cu),
        Box("arm", -3.0, 9.4, -2, 4, 1, 4, disc),                           # bare repulsor in the palm
    ]
    boots = [
        Box("leg", -2.5, 5.6, -2.5, 5, 1, 5, f), Box("leg", -2.5, 8.4, -2.5, 5, 1, 5, f),
        Box("leg", -2.8, 5.6, -1, 0.5, 6, 2, k), Box("leg", 2.3, 5.6, -1, 0.5, 6, 2, k),
        Box("leg", -1, 5.6, 2.2, 2, 5, 1.5, cu),
        Box("leg", -2.5, 10, -3.2, 5, 1.5, 6, f),
        Box("leg", -2, 11.2, -2, 4, 1, 4, disc),
        Box("leg", -0.5, 6.4, -2.9, 1, 2.5, 0.5, wire),
    ]
    return {"chest": chest + arms, "feet": boots}


# ------------------------------------------------------------------------------------------------ Costumes
def cloth(colour, seed=0, fold=0.10):
    """Fabric or leather: soft vertical folds, darker towards the edges, no metal shine."""
    def paint(face, x, y, w, h):
        c = shade(colour, 1 + fold * math.sin(x * 0.9 + seed) + 0.06 * noise(x, y, seed))
        return shade(c, 1.1) if face == "top" else shade(c, 0.65) if face == "bottom" else shade(c, 0.82) if h > 4 and y == h - 1 else c
    return paint


def in_star(x, y, r):
    """Five-pointed star around the origin, one point up."""
    a = (math.atan2(x, -y) + math.pi / 5) % (2 * math.pi / 5) - math.pi / 5
    d = math.hypot(x, y)
    inner = 0.42 * r
    ax, ay, bx, by = r, 0.0, inner * math.cos(math.pi / 5), inner * math.sin(math.pi / 5)
    px, py = d * math.cos(a), abs(d * math.sin(a))
    return (bx - ax) * (py - ay) - (by - ay) * (px - ax) >= 0


def full_body(chest, sleeve, leg, boot, hips, thick=0.36):
    """The four fitted layers every costume starts from."""
    return ([Box("body", -4, 0, -2, 8, 12, 4, chest, grow=thick)], [Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=thick)],
            [Box("body", -4, 0, -2, 8, 12, 4, hips, grow=thick - 0.04), Box("leg", -2, 0, -2, 4, 12, 4, leg, grow=thick - 0.06)],
            [Box("leg", -2, 0, -2, 4, 12, 4, boot, grow=(thick + 0.1, 0.02, thick + 0.1))])


def run(paint, face, x, y, w, h):
    """Any painter, asked for a pixel at 4 per unit."""
    return paint(face, x, y, w, h) if getattr(paint, "fine", False) else coarse(paint, face, x, y, w, h)


def sewn(base, **faces):
    """Fabric or leather with drawings on it, as in panel; `base` is a usual painter."""
    drawn = drawings(faces)

    @fine
    def paint(face, x, y, w, h):
        c = drawn(face, x, y, w, h)
        return run(base, face, x, y, w, h) if c is BARE else c
    return paint


def below(base, top, sole=None):
    """Only what is under `top`, in units: hips, boots."""
    @fine
    def paint(face, x, y, w, h):
        if face == "top" or face != "bottom" and y < top * PX * SCALE:
            return None
        return sole if sole and (face == "bottom" or y >= h - 3) else run(base, face, x, y, w, h)
    return paint


def boss(part, face, a, b, at, r, rings, cut=1, depth=0.5):
    """Round plate, that is two crossed boxes: centre (a, b) on that face, its front at `at`. rings: (radius, colour) from the inside."""
    edge = shade(rings[-1][1], 0.7)

    @fine
    def art(side, x, y, w, h):
        if side != face:
            return edge
        d = math.hypot((x + 0.5) / (PX * SCALE) - w / (PX * SCALE) / 2, (y + 0.5) / (PX * SCALE) - h / (PX * SCALE) / 2)
        return next((c for radius, c in rings if d <= radius), rings[-1][1])
    art.metal = True
    out = []
    for i, (w, h) in enumerate(((2 * r, 2 * r - cut), (2 * r - cut, 2 * r))):
        near_ = at + 0.03 * i if face in ("front", "right") else at - depth - 0.03 * i
        out.append(Box(part, near_, b - h / 2, a - w / 2, depth, h, w, art) if face in ("right", "left") else
                   Box(part, a - w / 2, b - h / 2, near_, w, h, depth, art))
    return out


def nape(paint):
    """Behind an open face: no front, which icons would show through the opening."""
    @fine
    def other(face, x, y, w, h):
        return None if face == "front" else run(paint, face, x, y, w, h)
    other.metal = getattr(paint, "metal", False)
    return other


def hanging(x, y, z, strip, count, h, art, tilt, flare):
    """Cape in real folds: strips turned one way and the other, spreading towards the hem. (x, y, z) is where it
    hangs from; art(face, x, y) in units of the whole."""
    width, out = strip * count, []
    z += math.sin(math.radians(tilt)) * h / 2
    for i in range(count):
        @fine
        def paint(face, px, py, w, h_, left=i * strip):
            u = (px + 0.5) / (PX * SCALE)
            return art(face, left + (u if face == "front" else strip - u) if face in ("front", "back") else -1 if face == "right" else width + 1, (py + 0.5) / (PX * SCALE))
        out.append(Box("body", x + i * strip, y, z + 0.3 * (i % 2), strip, h, 0.5, paint, grow=(0.26, 0, 0),
                       rot=(tilt, 9 if i % 2 else -9, -flare * (i - (count - 1) / 2))))
    return out


def fan(x, y, z, side, feathers, width, paint):
    """Wing on the side of a helmet: (angle towards the back, length) of each feather, from one root."""
    out = []
    for i, (angle, length) in enumerate(feathers):
        a = math.radians(angle)
        cy, cz = y - math.cos(a) * length / 2, z + math.sin(a) * length / 2
        out.append(Box("head", (x if side < 0 else -x - 0.5) - side * 0.12 * i, cy - length / 2, cz - width / 2, 0.5, length, width, paint, rot=(-angle, 0, side * 5)))
    return out


def captain_america():
    """2015: silver star on a breastplate, white and red ribs under it, a leather harness that carries the shield, red gauntlets."""
    blue, red, white, leather = colours("captain_suit", "blue", "red", "white", "leather")
    b, r, l = cloth(blue, 71, 0.04), cloth(red, 72, 0.04), cloth(leather, 74, 0.05)
    navy, d, dr, dl, steel = shade(blue, 0.66), seam(blue), seam(red), seam(leather), shade(white, 0.8)
    n = cloth(navy, 75, 0.04)

    shell = sewn(b, top=[("line", d, 2.4, 0, 2.4, 8), ("line", d, 5.6, 0, 5.6, 8)], back=[("line", d, 2.4, 0, 2.4, 8), ("line", d, 5.6, 0, 5.6, 8), ("line", d, 0, 5.6, 8, 5.6)],
                 sides=[("line", d, 0, 5.8, 8, 5.8)], left=[("line", d, 1.2, 0, 1.2, 8)], right=[("line", d, 6.8, 0, 6.8, 8)])

    @fine
    def cowl(face, x, y, w, h):
        """32 x 32; open on the eyes and from the nose down."""
        if face == "bottom":
            return None
        if face == "front":
            m = min(x, w - 1 - x) + 0.5
            hole = inside([(4, 15.4), (9.5, 15.4), (12.4, 17.4), (11.6, 20), (5, 20)], m, y + 0.5)
            if hole < 0 or y >= 23 and m > 4.5:
                return None
            if hole < 1.4 or y == 22 and m > 4 or y >= 22 and m > 3.5:
                return d
        return shell(face, x, y, w, h)

    def letter(face, x, y, w, h):
        if face != "front":
            return navy
        m, y = min(x, w - 1 - x) + 0.5, y + 0.5
        return white if near(m, y, 2.4, 11, 7.6, 1.6) < 1.15 or abs(y - 8) < 0.9 and m > 4.4 else blue
    feather = panel(white, sides=[("line", shade(white, 0.6), 0, 0.85, 5, 0.85, 0.12)])
    head = [
        Box("head", -4, -8, -4, 8, 8, 8, cowl, grow=0.5),
        Box("head", -2, -8.2, -4.95, 4, 3, 0.5, fine(letter)),
        Box("head", -0.5, -4.8, -4.95, 1, 1.5, 0.5, b),                                                      # nose
        Box("head", -2.5, -0.1, -4.7, 5, 0.5, 2, l), Box("head", -4, -2.2, 4.1, 8, 2, 0.5, nape(n)),              # chin strap, nape
        *pair("head", -4, -5.2, -5, 3.5, 0.5, 0.5, b, rot=(0, 0, 7)),                                        # brow
        *pair("head", -4.75, -2.6, -4.75, 1, 3, 1.5, l), *pair("head", -4.8, -3.6, -1.6, 0.5, 2.5, 2.5, n),
        *boss("head", "right", -0.35, -2.4, -5.05, 1, [(0.4, dl), (1, leather)], cut=0.5), *boss("head", "left", -0.35, -2.4, 5.05, 1, [(0.4, dl), (1, leather)], cut=0.5),
    ]
    for i, length in enumerate((4.5, 3.5, 2.5)):
        head += pair("head", -4.95, -6.9 + i * 0.95, -2.9 + 0.2 * i, 0.5, 1, length, feather, rot=(13, 0, 0))

    torso = sewn(n, sides=[("line", d, 0, y, 4, y + 0.5, 0.1) for y in (2, 4, 6.4, 8.4)],
                 back_m=[("line", d, 4, 0, 4, 12, 0.2), ("line", d, 0.6, 7.2, 4, 8.4), ("line", d, 0.6, 9, 4, 10)])

    @fine
    def starred(face, x, y, w, h):
        """26 x 24 on a breastplate."""
        if face == "front":
            u, v = x - (w - 1) / 2, y - (h - 1) / 2 - 0.7
            if in_star(u, v, 11.2):
                return shade(white, 1.12) if u * v > 0 and abs(u) > 1 else white
            if in_star(u, v, 13.6) or y in (7, 15):
                return d
        return coarse(b, face, x, y, w, h)

    strap = sewn(l, around=[("line", dl, 0.12, 0, 0.12, 14, 0.1), ("line", dl, 0.88, 0, 0.88, 14, 0.1)])
    buckle = panel(steel, front=[rect(dl, 0.4, 0.4, 1.1, 0.7)], back=[rect(dl, 0.4, 0.4, 1.1, 0.7)])
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.36),
             Box("body", -3, 0.6, -3, 6, 6, 1, starred), Box("body", -2.5, -0.5, -2.7, 5, 1, 5, n),
             *pair("body", -4.5, 0.6, -2.85, 2, 5.5, 1, sewn(b, front=[("line", d, 0, 2, 2, 2.6), ("line", d, 0, 4, 2, 3.6)]), rot=(0, 9, 0)),
             *pair("body", -4.3, -1, -2.4, 2.5, 1.5, 5, sewn(b, top=[("line", steel, 0.4, 0, 0.4, 5, 0.12)]), rot=(0, 0, -15)),
             *pair("body", -4.7, 6.4, -1.8, 0.5, 3.5, 3.5, sewn(b, sides=[("line", d, 0, 1.2, 3.5, 1.2), ("line", d, 0, 2.4, 3.5, 2.4)])),
             *pair("body", -4.05, 0.2, -3.35, 1, 7.5, 0.5, strap, rot=(0, 0, -4)), *pair("body", -4.5, 2.6, -3.6, 1.5, 1, 0.5, buckle, rot=(0, 0, -4)),
             *pair("body", -3.9, 0.9, 1.95, 3.5, 5.5, 1, sewn(b, back=[("line", d, 0.5, 1.2, 3, 1.8), ("line", d, 0.5, 3.4, 3, 3.8)]), rot=(4, 0, 0)),
             *pair("body", -0.5, -0.6, 2.75, 1, 10.5, 0.5, strap, rot=(0, 0, 38)),
             *boss("body", "back", 0, 4.6, 3.75, 1.5, [(0.45, steel), (0.95, navy), (1.5, steel)])]                  # what the shield clings to
    for i in range(7):                                                                                     # ribs
        chest.append(Box("body", -3.5 + i, 6.8, -2.95 if i % 2 else -2.8, 1, 3, 0.5, cloth(white, 73, 0.02) if i % 2 else r))

    band = [rect(white, 0, 3.0, 4, 3.4), rect(red, 0, 3.4, 4, 3.8), rect(white, 0, 3.8, 4, 4.2)]
    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sewn(b, around=[*band, rect(red, 0, 4.6, 4, 9.9), rect(dl, 0, 9.9, 4, 12), ("line", d, 0, 2.6, 4, 2.6, 0.1)],
                                                     back=[("line", dr, 2, 4.6, 2, 9.6, 0.1)], bottom=[rect(shade(leather, 0.6), 0, 0, 4, 4)]), grow=0.36),
            Box("arm", -4, -2.9, -2.7, 4.5, 2, 5.5, sewn(b, around=[("line", white, 0, 1.6, 5.5, 1.6, 0.14)], top=[("line", d, 2.2, 0, 2.2, 5.5)]), rot=(0, 0, -7)),
            Box("arm", -3.8, -1.2, -2.5, 3, 1.5, 5, sewn(n, around=[("line", d, 0, 1.1, 5, 1.1, 0.1)]), rot=(0, 0, -5)),
            Box("arm", -3.7, 3.6, -2.7, 5, 1, 5.5, r, grow=0.09),
            Box("arm", -3.5, 4.6, -2.6, 5, 3.5, 5, sewn(r, around=[("line", dr, 1.2, 0, 1.6, 3.5, 0.1), ("line", dr, 3.8, 0, 3.4, 3.5, 0.1)]), grow=0.05),
            Box("arm", -3.9, 4.75, -1.5, 0.5, 3, 3, sewn(r, right=[("line", dr, 0.7, 0, 0.7, 3, 0.1), ("line", dr, 2.3, 0, 2.3, 3, 0.1)])),
            Box("arm", -3.6, 5.4, -2.7, 5, 0.5, 5.5, l, grow=0.1), Box("arm", -3.6, 7.2, -2.7, 5, 0.5, 5.5, l, grow=0.1),
            Box("arm", -3.65, 8.5, -1.5, 0.5, 1.5, 3, l)]

    pouch = sewn(l, front=[("line", dl, 0, 0.9, 1.5, 0.9), ("disc", steel, 0.75, 0.9, 0.24)])
    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(n, 9), grow=0.32),
            Box("body", -4.5, 9.8, -2.5, 9, 1.5, 5, sewn(l, around=[("line", dl, 0, 0.2, 9, 0.2, 0.08), ("line", dl, 0, 1.3, 9, 1.3, 0.08)])),
            Box("body", -1, 9.6, -3.1, 2, 2, 0.5, panel(steel, front=[rect(d, 0.5, 0.5, 1.5, 1.5)])),
            *(Box("body", x, 9.9, -3.3, 1.5, 2, 1, pouch) for x in (-4.4, -2.7, 1.2, 2.9)), *pair("body", -5, 9.9, -0.9, 1, 2, 2, l),
            *pair("body", -3.8, 9.9, 2.3, 2, 2, 0.5, sewn(l, back=[("line", dl, 0, 0.9, 2, 0.9)])),
            Box("leg", -2, 0, -2, 4, 12, 4, sewn(b, right=[rect(navy, 1, 0, 3, 7), ("line", d, 1, 0, 1, 7, 0.1), ("line", d, 3, 0, 3, 7, 0.1)], front=[("line", d, 0, 3.6, 4, 2.8, 0.12)],
                                                     back=[("line", d, 0.4, 5.2, 3.6, 5.2)]), grow=0.3),
            Box("leg", -2, 0.8, -2.7, 3, 2.5, 0.5, sewn(b, front=[("line", d, 0.4, 0, 0.4, 2.5, 0.1)]), rot=(0, 0, 6)),
            Box("leg", -1.5, 4.3, -2.9, 3, 2, 1, sewn(n, front=[("line", d, 0, 1, 3, 1), ("line", steel, 0.3, 0.3, 2.7, 0.3, 0.1)]))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(r, 6.5, shade(leather, 0.4)), grow=(0.42, 0.02, 0.42)),
             Box("leg", -2.5, 6, -2.6, 5, 1, 5, r, grow=(0.12, 0, 0.12)),
             Box("leg", -1.5, 6.8, -2.95, 3, 3.5, 1, sewn(r, front_m=[("line", dr, 0.6, 0, 0.9, 3.5, 0.12)])),
             Box("leg", -2.5, 7.8, -2.55, 5, 0.5, 5, l, grow=0.1), Box("leg", -2.5, 9.3, -2.55, 5, 0.5, 5, l, grow=0.1),
             Box("leg", -2.85, 7.6, -0.8, 0.5, 1, 1.5, panel(steel)), Box("leg", -2.85, 9.1, -0.8, 0.5, 1, 1.5, panel(steel)),
             Box("leg", -2, 10.2, -3.4, 4, 1.5, 1.5, sewn(r, front=[("line", dr, 0, 0.6, 4, 0.6)]), grow=(0.32, 0, 0)),
             Box("leg", -2, 10.2, 2.1, 4, 1.5, 0.5, l, grow=(0.3, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def asgardian():
    """Thor in 2011: feathered wings on the helmet, six discs on black leather, scales down the sleeves, engraved vambraces, and
    the red cape hung from two discs on the shoulders."""
    leather, silver, mail, cape, gold = colours("asgardian", "leather", "silver", "mail", "cape", "gold")
    l, ds, dg, steel = cloth(leather, 81, 0.05), seam(silver), seam(gold), shade(silver, 0.55)
    s, g, bright = panel(silver), panel(gold), shade(silver, 1.2)
    k = cloth(shade(leather, 1.5), 82, 0.05)

    shell = panel(silver, back_m=[("line", ds, 4, 0, 4, 8), ("line", ds, 0.8, 0, 0.8, 8)], sides=[("line", ds, 0, 2.4, 8, 2.4), ("line", gold, 0, 2.9, 8, 2.9, 0.3), ("line", ds, 0, 3.4, 8, 3.4)],
                  back=[("line", ds, 0, 2.4, 8, 2.4), ("line", gold, 0, 2.9, 8, 2.9, 0.3), ("line", ds, 0, 3.4, 8, 3.4)], top_m=[("line", ds, 2.2, 0, 2.6, 8)])

    @fine
    def helm(face, x, y, w, h):
        if face == "bottom":
            return None
        if face == "front":
            m = min(x, w - 1 - x) + 0.5
            if y > 13 - 0.25 * m and m > 3:
                return None                                                 # the face
        return shell(face, x, y, w, h)
    helm.metal = True
    quill = panel(silver, sides=[("line", bright, 1, 0, 1, 9, 0.2), ("line", ds, 0.05, 0, 0.05, 9, 0.12), *(("line", shade(silver, 0.74), 0.2, y, 0.8, y + 0.5, 0.1) for y in range(1, 8))])
    cheek = panel(silver, front=[("line", ds, 0.3, 0.4, 0.3, 4)], sides=[("line", gold, 0.4, 0.3, 0.4, 4.2, 0.14), ("line", ds, 1.6, 0.6, 1.6, 4, 0.1)])
    head = [Box("head", -4, -8, -4, 8, 8, 8, helm, grow=0.55),
            Box("head", -1, -8.9, -4.9, 2, 1, 9.5, panel(silver, top=[rect(gold, 0.6, 0, 1.4, 9.5)], back=[rect(gold, 0.6, 0, 1.4, 1)])),
            Box("head", -1, -8.75, -5.3, 2, 3.5, 1, panel(silver, front=[("poly", gold, [(0.5, 0), (1.5, 0), (1, 2.8)]), ("line", ds, 0.4, 0, 1, 3.1, 0.1), ("line", ds, 1.6, 0, 1, 3.1, 0.1)]), grow=(0.03, 0, 0)),
            Box("head", -0.5, -5.4, -5.15, 1, 1.5, 0.5, s),
            *pair("head", -4.3, -6.1, -5.05, 3.5, 1, 0.5, panel(silver, front=[("line", ds, 0, 0.8, 3.5, 0.8, 0.12)]), rot=(0, 0, 9)),
            *pair("head", -4.9, -5.2, -5, 1.5, 5, 2, cheek), *pair("head", -4.3, -1.2, -5.1, 1.5, 1.5, 1, s, rot=(0, 0, -20)),
            Box("head", -4, -2.2, 4, 8, 2.5, 1, nape(panel(silver, back=[("line", ds, 0, 0.8, 8, 0.8), ("line", ds, 0, 1.6, 8, 1.6)])), rot=(8, 0, 0)),
            *boss("head", "right", -1.6, -4.4, -5.5, 1.5, [(0.45, gold), (0.7, ds), (1.1, silver), (1.5, gold)]),
            *boss("head", "left", -1.6, -4.4, 5.5, 1.5, [(0.45, gold), (0.7, ds), (1.1, silver), (1.5, gold)])]
    for side in (-1, 1):
        head += fan(-5.3, -4.6, -1.6, side, ((6, 7.5), (20, 7), (34, 6), (48, 5)), 2, quill)

    torso = sewn(l, front_m=[("line", steel, 0.5, 0, 0.9, 12, 0.12)], sides=[("line", steel, 1, 0, 1, 12, 0.1), ("line", steel, 3, 0, 3, 12, 0.1), *(("line", steel, 1, y, 3, y, 0.08) for y in (3, 5, 7, 9))],
                 back_m=[("line", steel, 4, 0, 4, 12, 0.2), ("line", steel, 1.4, 0, 2.4, 12, 0.1)])
    vest = sewn(k, front=[("line", steel, 0.2, 0, 0.6, 9.5, 0.12), ("line", steel, 3.3, 0, 3.3, 9.5, 0.12), ("line", steel, 0.2, 3.2, 3.4, 3.2, 0.1), ("line", steel, 0.3, 6.2, 3.4, 6.2, 0.1)])
    round_ = [(0.35, steel), (0.8, bright), (1, steel), (1.5, silver)]
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.36),
             *pair("body", -4.2, 0.2, -2.8, 3.5, 9.5, 0.5, vest), Box("body", -0.5, 0, -2.6, 1, 10, 0.5, panel(steel, front=[("line", silver, 0.5, 0, 0.5, 10, 0.12)])),
             *pair("body", -4.4, -0.8, -2.6, 3, 1.5, 5, panel(silver, top=[("line", ds, 1, 0, 1, 5)], front=[("line", ds, 0, 1, 3, 1)]), rot=(0, 0, -8)),
             *pair("body", -4.7, 5, -1.8, 0.5, 4.5, 3.5, sewn(k, sides=[("line", steel, 0, y, 3.5, y, 0.1) for y in (1, 2.2, 3.4)])),
             Box("body", -3, -0.8, 1.4, 6, 1.5, 1, k)]
    for side in (-1, 1):
        for i in range(3):
            chest += boss("body", "front", side * (2 - 0.1 * i), 1.9 + 3.05 * i, -3.25, 1.5, round_)
        chest += boss("body", "front", side * 4.1, 0.7, -3.5, 1, [(0.35, dg), (0.7, gold), (1, bright)], cut=0.5, depth=1)

    def drape(face, x, y):
        c = shade(cape, 1 + 0.17 * math.sin(x * 2.2 + 0.05 * y) + 0.05 * noise(int(x * 2), int(y * 2), 84))
        return shade(c, 0.62) if face == "front" else shade(c, 0.7) if y > 21.6 or not 0.3 < x < 9.7 and face == "back" else c
    red = cloth(cape, 84, 0.1)
    chest += hanging(-5, 0.1, 2.5, 2, 5, 22, drape, 6, 1.4)
    chest += [*pair("body", -5, -1.4, -1.6, 3.5, 1, 5, red, rot=(-6, 0, -10)), Box("body", -3.5, -0.9, 2.4, 7, 1.5, 1, red),
              *pair("body", -5.2, -0.8, -2.3, 1, 2, 3, red, rot=(0, 0, 8))]

    @fine
    def scales(face, x, y, w, h):
        """Rows of small round scales."""
        row = y // 4
        u, v = (x + 2 * (row % 2)) % 4, y % 4
        return shade(mail, 0.5) if v == 3 or v == 2 and u in (0, 3) else shade(mail, 1.3 if v == 0 and u in (1, 2) else 0.95)
    vambrace = panel(silver, around=[("line", ds, 2.5, 0.2, 2.5, 3.8, 0.12), ("line", ds, 1.4, 1, 2.5, 2, 0.12), ("line", ds, 3.6, 1, 2.5, 2, 0.12), ("line", ds, 1.4, 2.4, 2.5, 3.4, 0.12), ("line", ds, 3.6, 2.4, 2.5, 3.4, 0.12)])
    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sewn(scales, around=[rect(shade(leather, 1.5), 0, 9.6, 4, 12), ("line", leather, 0, 10.7, 4, 10.7, 0.12)], bottom=[rect(leather, 0, 0, 4, 4)]), grow=0.36),
            Box("arm", -4, -3, -2.7, 4.5, 1.5, 5.5, panel(silver, around=[("line", ds, 0, 1.1, 5.5, 1.1)], top=[("line", ds, 2.2, 0, 2.2, 5.5)]), rot=(0, 0, -8)),
            Box("arm", -4, -1.6, -2.6, 2.5, 1.5, 5, sewn(k, around=[("line", silver, 0, 1.25, 5, 1.25, 0.14)]), rot=(0, 0, -6)),
            Box("arm", -3.8, -0.3, -2.4, 2, 1.5, 5, sewn(k, around=[("line", silver, 0, 1.25, 5, 1.25, 0.14)]), rot=(0, 0, -3)),
            Box("arm", -3.6, 4.4, -2.6, 5, 4, 5, vambrace, grow=0.05), Box("arm", -3.6, 3.9, -2.6, 5, 0.5, 5, g, grow=0.22), Box("arm", -3.6, 8.2, -2.6, 5, 0.5, 5, g, grow=0.22),
            Box("arm", -4, 4.9, -1.5, 0.5, 3, 3, panel(silver, right=[("disc", ds, 1.5, 1.5, 1.2), ("disc", gold, 1.5, 1.5, 0.95), ("disc", dg, 1.5, 1.5, 0.35)])),
            Box("arm", -3.65, 9, -1.5, 0.5, 1, 3, k)]

    tasset = sewn(k, front=[("line", steel, 0.15, 0, 0.15, 4, 0.14), ("line", silver, 0, 3.7, 2, 3.7, 0.16), ("line", steel, 1, 0.4, 1, 3.2, 0.1)])
    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(l, 9), grow=0.32),
            Box("body", -4.5, 9.4, -2.5, 9, 1.5, 5, sewn(k, around=[("line", silver, 0, 0.2, 9, 0.2, 0.12), ("line", silver, 0, 1.3, 9, 1.3, 0.12)])),
            Box("body", -1.5, 9.1, -3.25, 3, 2, 1, panel(silver, front=[("disc", ds, 1.5, 1, 0.85), ("disc", gold, 1.5, 1, 0.6)])), Box("body", -1, 11, -3, 2, 1, 0.5, s),
            Box("leg", -2, 0, -2, 4, 12, 4, sewn(l, around=[("line", steel, 0.7, 0, 0.7, 7, 0.1), ("line", steel, 3.3, 0, 3.3, 7, 0.1)]), grow=0.3),
            Box("leg", -2.4, 0.1, -2.8, 2, 4, 0.5, tasset, rot=(-3, 0, 4)), Box("leg", -0.3, 0.1, -2.75, 2, 4, 0.5, tasset, rot=(-3, 0, 0)),
            Box("leg", -2.9, 0.1, -2, 0.5, 4, 4, sewn(k, right=[("line", steel, 2, 0, 2, 3.5, 0.1), ("line", silver, 0, 3.7, 4, 3.7, 0.16)]), rot=(0, 0, 3)),
            Box("leg", -1.5, 4.7, -2.95, 3, 2, 1, panel(silver, front=[("line", ds, 0, 0.7, 1.5, 1.3), ("line", ds, 3, 0.7, 1.5, 1.3)]))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(k, 6.4, leather), grow=(0.42, 0.02, 0.42)),
             Box("leg", -2.5, 6, -2.6, 5, 1, 5, g, grow=0.1),
             Box("leg", -1.5, 6.7, -3.05, 3, 3.5, 1, panel(silver, front=[("poly", gold, [(1.1, 0), (1.9, 0), (1.5, 2.4)]), ("line", ds, 0.5, 0, 1.2, 3.5, 0.12), ("line", ds, 2.5, 0, 1.8, 3.5, 0.12)])),
             Box("leg", -2.9, 7.2, -1.5, 0.5, 3, 3, panel(silver, right=[("line", ds, 1.5, 0, 1.5, 3, 0.12), ("line", ds, 0, 1.5, 3, 1.5, 0.12)])),
             Box("leg", -1.5, 7.2, 2.1, 3, 3, 0.5, panel(silver, back=[("line", ds, 1.5, 0, 1.5, 3, 0.12)])),
             Box("leg", -2, 10.2, -3.5, 4, 1.5, 1.5, panel(silver, front=[("line", ds, 0, 0.7, 4, 0.7)], top=[("line", ds, 0, 0.6, 4, 0.6)]), grow=(0.32, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def mystic_robes():
    """Doctor Strange: a quilted yoke over crossed tunics, belts wound around the waist, bound forearms, and a long skirt slit in
    front over strapped boots."""
    blue, inner, leather, wrap = colours("mystic_robes", "cloth", "inner", "leather", "wrap")
    b, i_, l, w_ = cloth(blue, 91, 0.05), cloth(inner, 92, 0.05), cloth(leather, 93, 0.05), cloth(shade(leather, 0.7), 94, 0.05)
    d, hem, dl, brass = seam(blue), shade(blue, 1.55), seam(leather), hexc("#B9964F")

    @fine
    def torso(face, x, y, w, h):
        """32 x 48: open at the neck, the inner tunics showing in the V."""
        if face == "front" and y < 30:
            m = abs(x + 0.5 - 16)
            if y < 7 and m < 8 - y:
                return None
            open_ = 10.5 - (y - 2) * 0.36
            if m < open_ + 0.2:
                return shade(inner, 0.6) if abs(m - open_ * 0.62) < 0.7 else coarse(i_, face, x, y, w, h)
        return coarse(b, face, x, y, w, h)

    quilt = [("line", d, x, 0, x + 6, 6, 0.09) for x in range(-6, 8, 2)] + [("line", d, x, 0, x - 6, 6, 0.09) for x in range(0, 14, 2)]
    lapel = sewn(b, front=[("line", hem, 1.35, 0, 1.35, 8, 0.14), ("line", d, 0.9, 0, 0.9, 8, 0.1)])
    belt_ = sewn(l, around=[("line", dl, 0, 0.12, 9, 0.12, 0.08), ("line", dl, 0, 0.88, 9, 0.88, 0.08)])
    clasp = panel(brass, front=[rect(dl, 0.35, 0.35, 1.15, 0.65)], back=[rect(dl, 0.35, 0.35, 1.15, 0.65)])
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.36),
             *pair("body", -3.7, -0.1, -2.95, 1.5, 7.5, 0.5, lapel, rot=(0, 0, -17)),
             *pair("body", -4.5, 0.3, -2.75, 1.5, 6.5, 0.5, sewn(b, front=[("line", d, 0.7, 0, 0.7, 6.5, 0.1)])),
             *pair("body", -4.4, -0.9, -2.5, 2.5, 1.5, 5, sewn(b, top=quilt, front=quilt, back=quilt), rot=(0, 0, -14)),
             Box("body", -2.5, -1.1, 1.8, 5, 1.5, 1, sewn(b, back=[("line", hem, 0, 0.2, 5, 0.2, 0.14)], front=[rect(inner, 0, 0, 5, 1.5)])),
             *pair("body", -2.7, -0.9, -0.6, 0.5, 1, 3, b, rot=(0, 0, -10)),
             Box("body", -4, 0.4, 1.95, 8, 5.5, 0.5, sewn(b, back=[*quilt, ("line", hem, 0, 5.3, 8, 5.3, 0.14)])),
             Box("body", -0.5, 5.8, 2, 1, 1, 0.5, b),
             Box("body", -4.5, 6.6, -2.5, 9, 1, 5, belt_, grow=0.05), Box("body", -4.5, 7.8, -2.5, 9, 1, 5, sewn(w_, around=[("line", dl, 0, 0.5, 9, 0.5, 0.08)]), rot=(0, 0, 3)),
             Box("body", -4.5, 8.8, -2.5, 9, 1, 5, belt_, grow=0.08, rot=(0, 0, -2)),
             Box("body", -2.2, 6.4, -3.3, 1.5, 1.5, 0.5, clasp), Box("body", 1.1, 7.6, -3.3, 1.5, 1.5, 0.5, clasp), Box("body", -0.9, 8.5, -3.35, 1.5, 1.5, 0.5, clasp)]

    binding = [("line", shade(wrap, 0.5), 0, y, 4, y + 0.8, 0.12) for y in (5.3, 6.4, 7.5, 8.6, 9.7)] + [("line", shade(wrap, 0.7), 0, y + 1.0, 4, y, 0.08) for y in (5.4, 7.6)]
    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sewn(b, around=[rect(wrap, 0, 5, 4, 10.4), *binding, ("line", d, 0, 1.4, 4, 2, 0.1), ("line", d, 0, 3, 4, 2.6, 0.1)]), grow=0.36),
            Box("arm", -3.8, -2.7, -2.5, 4.5, 2, 5, sewn(b, top=quilt, around=[*quilt, ("line", hem, 0, 1.8, 5, 1.8, 0.14)]), rot=(0, 0, -5)),
            Box("arm", -3.6, 2.2, -2.6, 5, 1.5, 5, sewn(b, around=[("line", hem, 0, 1.3, 5, 1.3, 0.14), ("line", d, 0, 0.4, 5, 0.4, 0.1)]), grow=0.12),
            Box("arm", -3.5, 3.9, -2.5, 5, 0.5, 5, l, grow=0.06), Box("arm", -3.5, 7.8, -2.5, 5, 1, 5, belt_, grow=0.03), Box("arm", -3.85, 7.6, -0.7, 0.5, 1.5, 1.5, panel(brass, right=[rect(dl, 0.35, 0.35, 1.15, 0.65)])),
            Box("arm", -3.75, 4.5, -1.5, 0.5, 3, 3, sewn(l, right=[("line", dl, 0, 1, 3, 1, 0.1), ("line", dl, 0, 2, 3, 2, 0.1)]))]
    original = arms[0].paint

    @fine
    def bare(face, x, y, w, h):                                             # the hand
        return None if face == "bottom" or face != "top" and y >= 41 else original(face, x, y, w, h)
    arms[0].paint = bare

    def skirt(w, h, main=blue):
        c, dd = cloth(main, 95, 0.09), seam(main)
        return sewn(c, around=[("line", hem, 0, h - 0.4, w, h - 0.4, 0.16), ("line", dd, 0, h - 0.9, w, h - 0.9, 0.09), ("line", hem, 0.12, 0, 0.12, h, 0.12), ("line", hem, w - 0.12, 0, w - 0.12, h, 0.12),
                               ("line", dd, w / 2 - 0.3, 0.5, w / 2, h - 1.5, 0.09)])
    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(b, 9), grow=0.32),
            Box("body", -4.5, 9.8, -2.5, 9, 1.5, 5, sewn(w_, around=[("line", leather, 0, 0.2, 9, 0.2, 0.12), ("line", leather, 0, 1.3, 9, 1.3, 0.12)])),
            *boss("body", "front", 0, 10.5, -3.2, 1, [(0.4, dl), (1, brass)], cut=0.5), *pair("body", -3.6, 11, -2.95, 1, 3.5, 0.5, belt_, rot=(-4, 0, 6)),
            Box("leg", -2, 0, -2, 4, 12, 4, i_, grow=0.3),
            Box("leg", -2.4, 0, -2.75, 3.5, 7.5, 0.5, skirt(3.5, 7.5, inner), rot=(-3, 0, 0)), Box("leg", -2.5, 0, -3, 2.5, 8.5, 0.5, skirt(2.5, 8.5), rot=(-5, 0, 3)),
            Box("leg", -2.4, 0, 2.4, 4, 9, 0.5, skirt(4, 9), rot=(5, 0, 0)), Box("leg", -2.9, 0, -2.5, 0.5, 8.5, 5, skirt(5, 8.5), rot=(0, 0, 4))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(sewn(l, around=[("line", dl, 0, 10.2, 4, 10.2, 0.12)]), 5.6, shade(leather, 0.45)), grow=(0.42, 0.02, 0.42)),
             Box("leg", -2.5, 5.3, -2.55, 5, 1, 5, l, grow=0.08),
             *(Box("leg", -2.5, y, -2.55, 5, 0.5, 5, w_, grow=0.08) for y in (7, 8.3, 9.6)), *(Box("leg", -2.9, y - 0.2, -0.5, 0.5, 1, 1, panel(brass)) for y in (7, 8.3, 9.6)),
             Box("leg", -1, 6.4, -2.85, 2, 3.5, 0.5, sewn(l, front=[("line", dl, 1, 0, 1, 3.5, 0.1)])),
             Box("leg", -2, 10.3, -3.3, 4, 1.5, 1.5, sewn(l, front=[("line", dl, 0, 0.7, 4, 0.7, 0.12)]), grow=(0.32, 0, 0))]
    return {"chest": chest + arms, "legs": legs, "feet": boots}


def eagle(face, ink, back=BLACK):
    """The badge of S.H.I.E.L.D. on that face of a box: a ring, the eagle with its wings spread."""
    @fine
    def paint(at, x, y, w, h):
        if at != face:
            return back
        u, v = abs((x + 0.5) / w - 0.5) * 2, ((y + 0.5) / h - 0.5) * 2
        r = math.hypot(u, v)
        if r > 1:
            return None
        wing = within([(0, -0.1), (0.3, -0.35), (0.78, -0.42), (0.7, -0.05), (0.5, 0.05), (0.48, 0.25), (0.25, 0.25), (0.16, 0.62), (0, 0.72)], u, v)
        return ink if r > 0.82 or wing or u < 0.14 and -0.62 < v < 0.1 else back
    return paint


def shield_suit():
    """Field agent: a dark fitted suit in panels, zip, shoulder rig with holsters, the eagle on the shoulders and the back,
    charged bracelets."""
    fabric, lighter, line, emblem = colours("shield_suit", "fabric", "panel", "seam", "emblem")
    f, n = cloth(fabric, 101, 0.04), cloth(lighter, 102, 0.04)
    web, edge, steel = shade(lighter, 0.62), shade(line, 0.85), shade(line, 1.3)
    k = sewn(cloth(web, 103, 0.03), around=[("line", edge, 0, 0.12, 12, 0.12, 0.06)])

    @fine
    def torso(face, x, y, w, h):
        return None if face == "front" and y < 7 and abs(x + 0.5 - 16) < 7 - y else run(suit, face, x, y, w, h)     # collar undone
    suit = sewn(f, front_m=[("poly", lighter, [(1.4, 0), (4, 0), (4, 12), (2, 12), (1.6, 7)]), ("line", edge, 1.4, 0, 1.6, 7, 0.1), ("line", edge, 1.6, 7, 2, 12, 0.1), ("line", web, 4, 0, 4, 12, 0.32), ("line", steel, 4, 1.4, 4, 12, 0.12)],
                back_m=[("line", edge, 1.4, 0, 1.8, 12, 0.1), ("line", edge, 4, 6, 4, 12, 0.1), ("line", edge, 1.6, 8, 4, 9, 0.1)],
                sides=[rect(lighter, 1, 0, 3, 12), ("line", edge, 1, 0, 1, 12, 0.1), ("line", edge, 3, 0, 3, 12, 0.1)])
    buckle, mag = panel(steel), sewn(cloth(web, 104, 0.03), front=[("line", edge, 0, 0.7, 1.5, 0.7, 0.1), ("disc", steel, 0.75, 0.7, 0.2)])
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.36),
             *pair("body", -4.4, 0.7, -2.7, 3.5, 4.5, 0.5, sewn(n, front=[("line", edge, 0, 1.6, 3.4, 2.2, 0.1), ("line", edge, 0.6, 4.2, 3.2, 3.8, 0.1)]), rot=(0, 0, 2)),
             *pair("body", -3.3, 6.2, -2.65, 2.5, 3, 0.5, sewn(n, front=[("line", edge, 0, 1, 2.5, 1.4, 0.1), ("line", edge, 0, 2, 2.5, 2.4, 0.1)])),
             Box("body", -3, -0.8, 1.5, 6, 1.5, 1, n), *pair("body", -3.2, -0.8, -2.4, 1, 1.5, 4.5, n, rot=(0, 0, -10)),
             *pair("body", -4.4, -0.7, -2.4, 1.5, 1, 5, sewn(n, top=[("line", edge, 0.7, 0, 0.7, 5, 0.1)])),
             *pair("body", -3.9, 0, -3.05, 1, 7.5, 0.5, k, rot=(0, 0, -4)), *pair("body", -3.95, 1.8, -3.25, 1, 0.5, 0.5, buckle), *pair("body", -4.6, 6.4, -2.4, 0.5, 1, 5, k),
             *pair("body", -5, 3.8, -1.2, 1, 3.5, 2, sewn(cloth(web, 105, 0.03), sides=[("line", edge, 0, 0.9, 2, 0.9, 0.1)])),
             *pair("body", -4.95, 2.8, -0.3, 0.5, 1.5, 1, panel(shade(line, 0.7))),                          # grips in their holsters
             *pair("body", -3.8, 0.2, 2.25, 1, 7, 0.5, k, rot=(0, 0, -20)), Box("body", -4, 6.4, 2.25, 8, 1, 0.5, k),
             Box("body", -2.5, 1.2, 2.55, 5, 5, 0.5, eagle("back", emblem))]

    glove = [rect(web, 0, 8.6, 4, 12), ("line", edge, 0, 8.6, 4, 8.6, 0.1), ("line", edge, 0, 10.4, 4, 10.4, 0.1)]
    cartridge = panel(TI_DARK, right=[("line", CYAN, 0.5, 0.5, 0.5, 2, 0.24), ("line", steel, 0, 0.1, 1, 0.1, 0.12), ("line", steel, 0, 2.4, 1, 2.4, 0.12)])
    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sewn(f, around=[*glove, ("line", edge, 0, 3.4, 4, 3.4, 0.1)], front=[("line", edge, 1, -1, 1.4, 6, 0.1)], back=[("line", edge, 2, 0, 2, 8, 0.1)], bottom=[rect(web, 0, 0, 4, 4)]), grow=0.36),
            Box("arm", -3.7, -2.6, -2.5, 4.5, 1.5, 5, sewn(n, around=[("line", edge, 0, 1.2, 5, 1.2, 0.1)]), rot=(0, 0, -5)),
            Box("arm", -3.8, -1.2, -2, 0.5, 3.5, 4, sewn(n, right=[("line", edge, 0, 0.12, 4, 0.12, 0.08)])), Box("arm", -4, -1.1, -1.5, 0.5, 3, 3, eagle("right", emblem)),
            Box("arm", -2.5, 2.3, 2, 3, 1.5, 0.5, n),                                                       # elbow
            Box("arm", -3.5, 4.3, -2.5, 5, 3, 5, sewn(cloth(web, 106, 0.03), around=[("line", edge, 0, 0.3, 5, 0.3, 0.1), ("line", edge, 0, 2.7, 5, 2.7, 0.1), ("line", edge, 2.5, 0.3, 2.5, 2.7, 0.08)])),
            Box("arm", -3.6, 4, -2.6, 5, 0.5, 5, panel(shade(line, 0.7)), grow=0.06), Box("arm", -3.6, 7.2, -2.6, 5, 0.5, 5, panel(shade(line, 0.7)), grow=0.06),
            *(Box("arm", -3.95, 4.6, z, 0.5, 2.5, 1, cartridge) for z in (-1.75, -0.5, 0.75)), Box("arm", -3.6, 8.4, -1.5, 0.5, 1, 3, n)]

    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(f, 9), grow=0.32),
            Box("body", -4.5, 9.8, -2.5, 9, 1.5, 5, k), *boss("body", "front", 0, 10.5, -3.15, 1, [(0.4, BLACK), (1, emblem)], cut=0.5),
            *(Box("body", x, 10, -3.05, 1.5, 1.5, 0.5, mag) for x in (-4.1, -2.5, 1, 2.6)), *pair("body", -3.6, 10, 2.3, 2, 1.5, 0.5, k),
            Box("leg", -2, 0, -2, 4, 12, 4, sewn(f, right=[rect(lighter, 1.2, 0, 2.8, 7), ("line", edge, 1.2, 0, 1.2, 7, 0.1), ("line", edge, 2.8, 0, 2.8, 7, 0.1)], front=[("line", edge, 0, 3, 4, 3.8, 0.1)], back=[("line", edge, 0, 4.6, 4, 4.6, 0.1)]), grow=0.3),
            Box("leg", -2.5, 1.1, -2.5, 5, 0.5, 5, k), Box("leg", -2.5, 3.4, -2.5, 5, 0.5, 5, k),
            Box("leg", -3.3, 0.9, -1.4, 1, 3.5, 2.5, sewn(cloth(web, 107, 0.03), right=[("line", edge, 0, 1, 2.5, 1, 0.1), ("line", edge, 1.6, 1, 1.6, 3.5, 0.08)])),
            Box("leg", -3.2, 0, -0.4, 0.5, 1.5, 1, panel(shade(line, 0.7))),                                  # pistol
            Box("leg", -1.5, 4.5, -2.85, 3, 2, 0.5, sewn(n, front=[("line", edge, 0, 0.6, 3, 0.6, 0.1), ("line", edge, 0, 1.4, 3, 1.4, 0.1)]))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(cloth(web, 108, 0.03), 6.4, BLACK), grow=(0.42, 0.02, 0.42)),
             Box("leg", -2.5, 6.1, -2.55, 5, 1, 5, n, grow=0.06),
             Box("leg", -1, 7, -2.85, 2, 3.5, 0.5, sewn(n, front=[("line", edge, 0.2, y, 1.8, y + 0.4, 0.1) for y in (0.4, 1.2, 2, 2.8)])),       # laces
             Box("leg", -2.5, 8.4, -2.55, 5, 0.5, 5, k, grow=0.08), Box("leg", -2.9, 8.2, -0.5, 0.5, 1, 1, buckle),
             Box("leg", -2, 10.2, -3.3, 4, 1.5, 1.5, sewn(n, front=[("line", edge, 0, 0.7, 4, 0.7, 0.1)]), grow=(0.32, 0, 0)), Box("leg", -2, 10.2, 2.1, 4, 1.5, 0.5, n, grow=(0.3, 0, 0))]
    return {"chest": chest + arms, "legs": legs, "feet": boots}


def black_panther():
    """2018: woven vibranium in close plates, silver lines that light up with the energy kept (VEIN, that exact colour), a collar of
    silver fangs, claws at the fingers."""
    weave, dark, silver = colours("black_panther", "weave", "panel", "silver")
    ds, glint = seam(silver), shade(dark, 2.3)

    @fine
    def w_(face, x, y, w, h):
        """Tiny hexagons."""
        row = y // 3
        c = shade(weave, 1.75) if y % 3 == 0 and (x + 2 * (row % 2)) % 4 == 0 else shade(weave, 1.05 + 0.08 * noise(x // 2, y // 2, 122))
        return shade(c, 0.7) if face == "bottom" else c

    @fine
    def p_(face, x, y, w, h):
        """Smooth plate, a glint along its upper edge."""
        return shade(dark, 0.6) if face == "bottom" else glint if y == 0 and face != "top" else shade(dark, (1.35 if face == "top" else 1.12) + 0.05 * noise(x // 2, y // 2, 123))

    def v(*points, half=0.13):
        """Vein through these points."""
        return [("line", VEIN, *a, *b, half) for a, b in zip(points, points[1:])]

    lines = sewn(w_, front_m=[*v((3.7, 0), (3.7, 2.4), (3, 3.2)), *v((2.7, 0), (2.4, 1.8), (0.4, 2.9)), *v((1.5, 0), (1.2, 1), (0, 1.7)), *v((0, 4.6), (1.2, 5.6), (1.6, 8))],
                 right=[*v((8, 1.7), (5, 1), (2, 1.6), (0, 1.2)), *v((8, 4.6), (6, 3.8), (3.4, 4.4), (1.6, 7)), *v((8, 6.8), (6.4, 6))],
                 left=[*v((0, 1.7), (3, 1), (6, 1.6), (8, 1.2)), *v((0, 4.6), (2, 3.8), (4.6, 4.4), (6.4, 7)), *v((0, 6.8), (1.6, 6))],
                 top_m=[*v((3.7, 0), (3.7, 8)), *v((2.7, 8), (2.2, 4), (2.6, 0)), *v((1.5, 8), (1, 4), (1.4, 0))],
                 back_m=[*v((3.7, 0), (3.7, 3), (2.6, 5), (2.6, 8)), *v((2.6, 0), (1.8, 2.4), (0, 3.6)), *v((0, 1.2), (1.2, 0.6), (1.4, 0))])

    @fine
    def mask(face, x, y, w, h):
        if face == "front":
            far = inside([(2.5, 13), (6.5, 14.4), (12.6, 18.6), (11, 20), (6, 19), (3, 16.5)], min(x, w - 1 - x) + 0.5, y + 0.5)
            if far < 1.6:
                return shade(silver, 1.35) if far < 0 else shade(weave, 0.4)        # slanted eyes
        return lines(face, x, y, w, h)
    ear = sewn(p_, front=[rect(shade(weave, 0.7), 0.4, 0.5, 1.1, 1.5)])
    head = [Box("head", -4, -8, -4, 8, 8, 8, mask, grow=0.5),
            *pair("head", -3.9, -9.4, -1.7, 1.5, 1.5, 1, ear, rot=(-10, 0, -12)),
            *pair("head", -4, -5.6, -4.95, 3.5, 0.5, 0.5, p_, rot=(0, 0, 15)),                                 # frown
            Box("head", -0.5, -5.2, -5, 1, 2.5, 0.5, p_), Box("head", -1, -2.9, -5.2, 2, 1, 1, sewn(p_, front=[rect(shade(weave, 0.5), 0.3, 0, 1.7, 0.4)])),
            Box("head", -2, -2, -4.95, 4, 1.5, 0.5, sewn(p_, front=[("line", glint, 0.4, 0.8, 3.6, 0.8, 0.1), ("line", glint, 2, 0, 2, 0.8, 0.1)])),
            *pair("head", -4.3, -3, -4.9, 2, 2.5, 0.5, sewn(p_, front=v((0, 0.5), (1, 1.1), (1.6, 2.5))), rot=(0, 0, 0)),
            Box("head", -3, -0.45, -4.75, 6, 1, 2, p_), *pair("head", -4.75, -3.4, -2.5, 0.5, 3, 4, p_)]

    torso = sewn(w_, front_m=[*v((0, 6.6), (1.6, 7.6), (4, 9.4)), *v((0, 9), (1.6, 9.8), (3.2, 11.4)), *v((3, 6.6), (4, 7.2))],
                 sides=[*v((0, 3), (2, 4), (4, 3)), *v((0, 6), (2, 7), (4, 6)), *v((0, 9), (2, 10), (4, 9))],
                 back_m=[*v((4, 0), (4, 5)), *v((0, 7.4), (2, 8.2), (4, 10)), *v((0, 9.8), (2, 10.4), (3.4, 12))])
    breast = sewn(p_, front=[*v((0, 1.6), (1.6, 2.4), (2.4, 4), (2.4, 5)), *v((0, 3.4), (0.9, 3.9), (1.1, 5)), *v((3.5, 1.4), (2.6, 1.8), (1.4, 0.2))])
    fang = panel(silver, front=[("line", ds, 0.05, 0, 0.05, 2, 0.1)])
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.3),
             *pair("body", -4.3, 0.9, -2.75, 4, 5, 0.5, breast, rot=(0, 3, 0)),
             *pair("body", -3, 6.1, -2.6, 2.5, 1.5, 0.5, sewn(p_, front=v((0, 0.4), (2.5, 1.1)))), *pair("body", -2.6, 7.9, -2.55, 2, 1.5, 0.5, sewn(p_, front=v((0, 0.4), (2, 1)))),
             Box("body", -3.5, -0.6, -2.7, 7, 1, 5.5, sewn(p_, around=[("line", silver, 0, 0.75, 7, 0.75, 0.12)])),
             *pair("body", -4.3, -0.6, -2.4, 2, 1, 5, p_, rot=(0, 0, -10)), *pair("body", -4.55, 6, -1.8, 0.5, 3.5, 3.5, sewn(p_, sides=v((0, 1), (1.75, 1.9), (3.5, 1)))),
             *pair("body", -3.9, 0.9, 2, 3.5, 5, 0.5, sewn(p_, back=[*v((0, 1.2), (1.8, 2), (3.5, 4)), *v((0, 3.2), (1.2, 3.6), (2, 5))]), rot=(3, 0, 2)),
             Box("body", -0.5, 0.6, 2.35, 1, 9, 0.5, sewn(p_, back=[("line", glint, 0.1, y, 0.9, y, 0.09) for y in (1.5, 3, 4.5, 6, 7.5)]))]
    for x, y, long_ in ((0.3, 2.1, 2), (1.5, 1.8, 2), (2.7, 1.3, 1.5)):               # collar of fangs
        chest += pair("body", -x - 0.5, y - 0.9, -3.1, 0.5, long_, 0.5, fang, rot=(0, 0, -4 - 6 * x))

    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sewn(w_, around=[*v((0, 3.2), (2, 4.6), (4, 3.2)), *v((0, 10.6), (2, 11.2), (4, 10.6))]), grow=0.3),
            Box("arm", -3.8, -2.7, -2.5, 4.5, 1.5, 5, sewn(p_, around=v((0, 1), (2.5, 0.6), (5, 1))), rot=(0, 0, -7)),
            Box("arm", -3.75, -1.4, -2.4, 2.5, 1.5, 5, sewn(p_, around=v((0, 0.9), (2.5, 1.2), (5, 0.9))), rot=(0, 0, -4)),
            Box("arm", -3.5, 4.3, -2.5, 5, 4, 5, sewn(p_, front=v((0.6, 0.6), (2.5, 2), (4.4, 0.6)), back=v((0.6, 0.6), (2.5, 2), (4.4, 0.6)))),
            Box("arm", -3.9, 4.8, -1, 0.5, 3, 2, sewn(p_, right=v((1, 0.3), (1, 3)))), Box("arm", -3.5, 8.2, -2.5, 5, 0.5, 5, panel(shade(silver, 0.7)), grow=0.06),
            Box("arm", -3.55, 8.9, -1.5, 0.5, 1, 3, p_),
            *(Box("arm", -3.1, 9.9, z, 0.5, 2, 0.5, panel(silver, sides=[("line", ds, 0.45, 0, 0.45, 2, 0.1)]), rot=(0, 0, 8)) for z in (-1.7, -0.6, 0.5, 1.4))]

    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(w_, 9), grow=0.26),
            Box("body", -4.5, 9.8, -2.5, 9, 1, 5, sewn(p_, around=[("line", silver, 0, 0.8, 9, 0.8, 0.12)])),
            Box("body", -1.5, 9.6, -2.9, 3, 2, 0.5, sewn(p_, front=v((0, 0.4), (1.5, 1.5), (3, 0.4)))),
            Box("leg", -2, 0, -2, 4, 12, 4, sewn(w_, around=[*v((0, 1.8), (2, 3.2), (4, 1.8))], sides=v((2, 3.2), (2, 7)), back=v((0, 5), (2, 5.8), (4, 5))), grow=0.24),
            Box("leg", -1.8, 0.4, -2.65, 3, 3.5, 0.5, sewn(p_, front=v((0, 0.8), (1.5, 2.2), (3, 0.8)))),
            Box("leg", -2.65, 0.5, -1.5, 0.5, 5, 3, sewn(p_, right=v((0, 1), (1.5, 2.2), (1.5, 5)))),
            Box("leg", -1.5, 4.5, -2.8, 3, 2, 0.5, p_)]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(sewn(w_, around=v((0, 8.4), (2, 9.4), (4, 8.4))), 6.5, shade(silver, 0.5)), grow=(0.36, 0.02, 0.36)),
             Box("leg", -2.5, 6.4, -2.5, 5, 0.5, 5, panel(shade(silver, 0.7)), grow=0.04),
             Box("leg", -1.5, 6.9, -2.85, 3, 3.5, 0.5, sewn(p_, front=[*v((0, 0.3), (1.5, 1.2), (3, 0.3)), *v((1.5, 1.2), (1.5, 3.5))])),
             Box("leg", -1.5, 7.2, 2, 3, 2.5, 0.5, sewn(p_, back=v((0, 0.4), (1.5, 1.4), (3, 0.4)))),
             Box("leg", -2, 10.3, -3.2, 4, 1.5, 1.5, sewn(p_, front=v((0, 0.9), (2, 0.5), (4, 0.9))), grow=(0.26, 0, 0)),
             *(Box("leg", x, 11, -3.6, 0.5, 1, 0.5, panel(silver)) for x in (-1.6, -0.25, 1.1))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def spider_man():
    """The suit Stark made in 2016: red panels with fine webs edged in black, blue flanks and legs, shuttered eyes standing out of
    the mask, web-shooters at the wrists, a small spider on the chest and a wide one on the back."""
    red, blue, line, eye = colours("spider_man", "red", "blue", "line", "eye")
    b_, black, d = cloth(blue, 141, 0.04), hexc("#15151A"), seam(blue)
    thread, grip = shade(line, 1.5), hexc("#3A3D45")

    def web(cx=None, cy=None, ox=0, oy=0):
        """Red cloth with fine threads: around a centre, or straight down a limb. Units; (ox, oy) is where the box starts, so that the
        threads run on from one panel to the next."""
        @fine
        def paint(face, x, y, w, h):
            if face in ("right", "left", "top", "bottom") and min(w, h) <= 2:
                return shade(red, 0.55)                                     # edge of a panel
            x, y = x + int(ox * 4), y + int(oy * 4)
            c = shade(red, (0.72 if face == "bottom" else 1) + 0.03 * noise(x // 2, y // 2, 142))
            if cx is None:
                sag = abs((x + 0.5) % 8 - 4) / 4                            # threads hang between two uprights
                return thread if x % 8 == 0 or (y + round(2.2 * sag)) % 7 == 0 else c
            dx, dy = x + 0.5 - cx * 4, y + 0.5 - cy * 4
            r, sector = math.hypot(dx, dy), 2 * math.pi / 12
            off = (math.atan2(dy, dx) + sector / 4) % sector - sector / 2   # from the nearest thread
            ring = r * (1 + 0.16 * (1 - abs(off) / (sector / 2))) % 7.5
            return thread if r > 3 and (r * abs(math.sin(off)) < 0.5 or ring < 1) else c
        return paint

    face_, around_ = web(4, 4.2), web(4, 4)

    @fine
    def mask(face, x, y, w, h):
        return {"front": face_, "right": web(11, 4.2), "left": web(-3, 4.2)}.get(face, around_)(face, x, y, w, h)

    def lens(grow, colour, lid=None):
        """One eye as a thin sheet, its outline widened by `grow` pixels."""
        @fine
        def paint(face, x, y, w, h):
            far = inside([(1.6, 3.4), (6.4, 3), (12.6, 9), (11.6, 12), (5, 12.4), (1.8, 9)], x + 0.5, y + 0.5)
            return None if face != "front" or far > grow else lid if lid and y < 6 else colour
        return paint
    head = [Box("head", -4, -8, -4, 8, 8, 8, mask, grow=0.4),
            *pair("head", -3.6, -5.8, -4.65, 3.5, 3.5, 0.5, lens(1.5, black)), *pair("head", -3.6, -5.8, -4.85, 3.5, 3.5, 0.5, lens(0, eye, shade(eye, 0.82)))]

    spider_legs = (((1, -1), (4.5, -3), (5, -8)), ((1, 0), (7, -1.5), (8, -5)), ((1, 1), (7, 2.5), (8, 6)), ((1, 2), (4.5, 5), (5, 10)))

    def spider(base, face_on, cx, cy, size):
        @fine
        def paint(face, x, y, w, h):
            if face == face_on:
                u, v = abs(x + 0.5 - cx * 4) / size, (y + 0.5 - cy * 4) / size
                if (u / 1.7) ** 2 + ((v - 2) / 4) ** 2 < 1 or (u / 1.5) ** 2 + ((v + 2.6) / 1.7) ** 2 < 1 \
                        or any(near(u, v, *a, *b) < 0.62 for leg_ in spider_legs for a, b in zip(leg_, leg_[1:])):
                    return black
            return base(face, x, y, w, h)
        return paint

    pipe = 0.13
    base = sewn(b_, front=[rect(red, 0, 0, 8, 1.5)], back=[rect(red, 0, 0, 8, 1.5)], top=[rect(red, 0, 0, 8, 4)],
                sides=[rect(red, 0, 0, 4, 1.5), ("line", black, 0, 1.5, 4, 1.5, pipe), ("line", d, 0, 5, 4, 4.4, 0.1), ("line", d, 0, 8, 4, 7.4, 0.1)],
                front_m=[("line", d, 0, 5, 1.5, 4.6, 0.1), ("line", d, 0, 8, 2, 7.6, 0.1)], back_m=[("line", d, 0, 5, 1.5, 4.6, 0.1), ("line", d, 0, 8, 2, 7.6, 0.1)])
    # Front and back: a yoke, a middle that narrows to the waist, all on the same web.
    chest = [Box("body", -4, 0, -2, 8, 12, 4, base, grow=0.27),
             Box("body", -4, 0.2, -2.55, 8, 4.5, 0.5, sewn(spider(web(4, 3.4, 0, 0.2), "front", 4, 2.3, 0.82), front_m=[("line", black, 0, 4.4, 1.2, 4.4, pipe)]), grow=(0.2, 0, 0)),
             Box("body", -3, 4.2, -2.5, 6, 3, 0.5, sewn(web(3, -0.6), front=[("line", black, 0, 0, 0, 3, pipe), ("line", black, 6, 0, 6, 3, pipe), ("line", black, 0, 2.9, 1.8, 2.2, 0.09), ("line", black, 6, 2.9, 4.2, 2.2, 0.09)])),
             Box("body", -2.5, 7.2, -2.45, 5, 3, 0.5, sewn(web(2.5, -3.6), front=[("line", black, 0, 0, 0, 3, pipe), ("line", black, 5, 0, 5, 3, pipe)])),
             Box("body", -4, 0.2, 2.05, 8, 5, 0.5, sewn(spider(web(4, 3.4, 0, 0.2), "back", 4, 2.4, 1.1), back=[("line", black, 0, 4.9, 8, 4.9, pipe)]), grow=(0.2, 0, 0)),
             Box("body", -2.5, 5.2, 1.93, 5, 5, 0.5, sewn(web(2.5, -1.6), back=[("line", black, 0, 0, 0, 5, pipe), ("line", black, 5, 0, 5, 5, pipe)])),
             Box("body", -3.5, -0.45, -2.4, 7, 0.5, 4.5, web(), grow=(0, 0.1, 0.1))]

    sleeve = sewn(b_, around=[rect(red, 0, 0, 4, 3.6), rect(red, 0, 6.4, 4, 12), ("line", black, 0, 6.4, 4, 6.4, pipe)], top=[rect(red, 0, 0, 4, 4)], bottom=[rect(red, 0, 0, 4, 4)],
                  back=[("line", d, 2, 3.6, 2, 6.4, 0.1)])
    shooter = panel(grip, around=[("line", shade(grip, 1.8), 0, 0.2, 5, 0.2, 0.1), ("line", BLACK, 0, 0.8, 5, 0.8, 0.1)])
    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.27),
            Box("arm", -3.45, -2.4, -2.5, 4, 3.5, 5, sewn(web(), around=[("line", black, 0, 3.4, 5, 3.4, pipe)]), rot=(0, 0, -3)),
            Box("arm", -2, 1.2, -2.45, 2, 3.5, 0.5, sewn(web(), front=[("line", black, 0, 0, 0, 3.5, pipe), ("line", black, 2, 0, 2, 3.5, pipe)])),        # the red runs down in front
            Box("arm", -3.5, 4.4, -2.5, 5, 3, 5, sewn(web(), around=[rect(black, 0, 0, 5, 0.5)])),
            Box("arm", -3.5, 7.4, -2.5, 5, 1, 5, shooter, grow=0.06), Box("arm", -2.2, 7.2, -3, 2.5, 1.5, 0.5, panel(grip, front=[("disc", BLACK, 1.25, 0.75, 0.5), ("disc", shade(grip, 1.8), 1.25, 0.75, 0.22)])),
            Box("arm", -3.9, 7.2, -1, 0.5, 1.5, 2, panel(grip, right=[("line", shade(grip, 1.8), 0.6, 0.2, 0.6, 1.3, 0.12), ("line", shade(grip, 1.8), 1.4, 0.2, 1.4, 1.3, 0.12)])),
            Box("arm", -3.45, 8.7, -1.5, 0.5, 1, 3, web())]

    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(b_, 9.6), grow=0.23),
            Box("body", -4.5, 9.8, -2.5, 9, 1, 5, sewn(web(), around=[("line", black, 0, 0.1, 9, 0.1, pipe), ("line", black, 0, 0.9, 9, 0.9, pipe)]), grow=(-0.05, 0, 0)),
            Box("leg", -2, 0, -2, 4, 12, 4, sewn(b_, right=[("line", d, 2, 0, 2, 6, 0.12)], front=[("line", d, 0, 1.4, 4, 2.6, 0.1)], back=[("line", d, 0, 2.4, 4, 2.4, 0.1), ("line", d, 0, 5, 4, 5, 0.1)]), grow=0.21),
            Box("leg", -1.5, 0.8, -2.5, 3, 2.5, 0.5, sewn(b_, front=[("line", d, 0.5, 0, 0.8, 2.5, 0.1)])),
            Box("leg", -2.55, 0.6, -1.5, 0.5, 4.5, 3, sewn(b_, right=[("line", d, 0, 1.2, 3, 1.8, 0.1), ("line", d, 0, 3, 3, 3.4, 0.1)])),
            Box("leg", -1.5, 3.8, -2.7, 3, 1.5, 0.5, sewn(b_, front=[("line", d, 0, 0.7, 3, 0.7, 0.12)]))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(web(), 5.4, black), grow=(0.36, 0.02, 0.36)),
             Box("leg", -2.5, 5.3, -2.5, 5, 0.5, 5, cloth(black, 143, 0.03)),
             Box("leg", -1.5, 5.2, -2.85, 3, 4.5, 0.5, sewn(web(1.5, -0.5), front=[("line", black, 0, 0, 0, 4.5, pipe), ("line", black, 3, 0, 3, 4.5, pipe)])),
             Box("leg", -1.5, 6.4, 1.95, 3, 3, 0.5, sewn(web(), back=[("line", black, 0, 0, 0, 3, pipe), ("line", black, 3, 0, 3, 3, pipe)])),
             Box("leg", -2, 10, -3, 4, 1.5, 1.5, sewn(web(), front=[("line", black, 0, 1.4, 4, 1.4, pipe)]), grow=(0.28, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def ant_man():
    """Scott Lang's suit: worn red leather on black, a harness of silver tubes to the regulator, a bare metal helmet with wide red
    lenses, a respirator and two feelers, the Pym particles in a pack on the back."""
    red, black, silver, glass, tube = colours("ant_man", "red", "black", "silver", "lens", "tube")
    r_, k_ = cloth(red, 151, 0.05), cloth(black, 152, 0.05)
    dr, ds, grey, dark = seam(red), seam(silver), shade(silver, 0.72), shade(black, 1.9)
    s_, k = panel(silver), sewn(cloth(shade(black, 1.35), 154, 0.05), around=[("line", dark, 0, 0.12, 9, 0.12, 0.06)])

    shell = panel(silver, top=[rect(black, 2.9, 0, 5.1, 8), rect(red, 3.3, 0, 4.7, 8), ("line", ds, 1.6, 0, 1.6, 8, 0.12), ("line", ds, 6.4, 0, 6.4, 8, 0.12)],
                  back=[rect(black, 2.9, 0, 5.1, 6), rect(red, 3.3, 0, 4.7, 5.6), ("line", ds, 0, 6, 8, 6)], sides=[("line", ds, 0, 1.6, 8, 1.6, 0.12), ("line", ds, 0, 6.2, 8, 6.2)],
                  front_m=[("line", ds, 2.8, 0, 3.4, 3, 0.12), ("line", ds, 0.4, 5.4, 2, 7.6, 0.12), rect(black, 2.4, 5.4, 4, 8)])

    def lens(grow, colour, shine=None):
        @fine
        def paint(face, x, y, w, h):
            far = inside([(1.6, 2.2), (7, 2.8), (13, 7.4), (12.2, 11), (6, 12), (1.8, 9)], x + 0.5, y + 0.5)
            return None if face != "front" or far > grow else shine if shine and (x + y in (9, 10) or y < 5) else colour
        return paint
    grille = panel(grey, front=[("line", BLACK, x, 0.3, x, 1.7, 0.13) for x in (0.7, 1.35, 2, 2.65, 3.3)])
    can = [(0.35, grey), (0.6, ds), (1, silver)]
    head = [Box("head", -4, -8, -4, 8, 8, 8, shell, grow=0.5),
            *pair("head", -3.9, -6.1, -4.75, 3.5, 3.5, 0.5, lens(1.7, BLACK)), *pair("head", -3.9, -6.1, -4.95, 3.5, 3.5, 0.5, lens(0, glass, shade(glass, 1.45))),
            *pair("head", -4.2, -6.6, -5, 3.5, 0.5, 1, s_, rot=(0, 0, 12)), Box("head", -0.5, -8, -5, 1, 4, 0.5, panel(silver, front=[("line", ds, 0.5, 0, 0.5, 4, 0.08)])),
            Box("head", -2, -2.6, -5.4, 4, 2, 1, grille), Box("head", -1.5, -0.8, -5.2, 3, 1, 1, panel(grey, front=[("line", ds, 0, 0.5, 3, 0.5, 0.1)])),
            *pair("head", -4.7, -2.7, -4.9, 2, 3, 1.5, panel(silver, front=[("line", ds, 1.4, 0, 1.4, 3, 0.1)], right=[("line", ds, 0, 1.4, 1.5, 1.4, 0.1)])),
            *boss("head", "front", -2.3, -1.4, -5.7, 1, can, cut=0.5), *boss("head", "front", 2.3, -1.4, -5.7, 1, can, cut=0.5),
            *boss("head", "right", -0.2, -4.2, -5.15, 1.5, [(0.5, red), (0.8, BLACK), (1.5, silver)]), *boss("head", "left", -0.2, -4.2, 5.15, 1.5, [(0.5, red), (0.8, BLACK), (1.5, silver)]),
            *pair("head", -4.9, -9.6, -0.5, 0.5, 4.5, 0.5, s_, rot=(-14, 0, -8)), *pair("head", -5.35, -10.3, 0.3, 0.5, 1, 0.5, panel(red), rot=(-14, 0, -8)),
            Box("head", -3, -1.6, 4.2, 6, 1.5, 0.5, panel(grey, back=[("line", ds, 0, 0.7, 6, 0.7, 0.1)]))]

    torso = sewn(k_, front_m=[("line", dark, 1.8, 6.4, 4, 7, 0.09), ("line", dark, 1.8, 7.8, 4, 8.4, 0.09), ("line", dark, 1.8, 9.2, 4, 9.8, 0.09)],
                 sides=[("line", dark, 0, y, 4, y + 0.6, 0.09) for y in (2, 4, 6, 8, 10)], back_m=[("line", dark, 0.6, 8, 4, 8.8, 0.09), ("line", dark, 0.6, 9.6, 4, 10.4, 0.09)])
    pipes = panel(tube, around=[("line", grey, 0, y, 1, y, 0.1) for y in (0.5, 1.5, 2.5, 3.5, 4.5, 5.5)])
    core = [(0.55, glass), (0.75, BLACK), (1.1, tube), (1.5, silver)]
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.32),
             *pair("body", -4.5, 0.4, -2.75, 3, 4.5, 0.5, sewn(r_, front=[("line", dr, 0, 1.4, 3, 2.2, 0.12), ("line", dr, 0.8, 4.5, 1.2, 2, 0.1)]), rot=(0, 0, 0)),
             *pair("body", -4.4, 5.1, -2.7, 2, 4.5, 0.5, sewn(r_, front=[("line", dr, 0, 1.5, 2, 1.9, 0.1), ("line", dr, 0, 3, 2, 3.4, 0.1)]), rot=(0, 0, -5)),
             Box("body", -1.5, 0.2, -2.6, 3, 1.5, 0.5, k), Box("body", -3, -0.7, -2.5, 6, 1, 5, k),
             *pair("body", -4.4, -0.9, -2.5, 2.5, 1.5, 5, sewn(r_, top=[("line", dr, 1.2, 0, 1.2, 5, 0.12)]), rot=(0, 0, -12)),
             *pair("body", -2.8, 0.1, -3.05, 1, 4, 0.5, pipes, rot=(0, 0, -22)), *pair("body", -1.7, 4.6, -3, 1, 5, 0.5, pipes, rot=(0, 0, 8)),
             *boss("body", "front", 0, 4, -3.45, 1.5, core), *pair("body", -4, 0, -3.25, 1.5, 1, 0.5, s_, rot=(0, 0, -22)),
             *pair("body", -4.7, 5.4, -1.8, 0.5, 3.5, 3.5, sewn(r_, sides=[("line", dr, 0, 1.6, 3.5, 1.6, 0.12)])),
             Box("body", -3, 0.6, 2.2, 6, 6.5, 1, panel(grey, back=[("line", ds, 3, 0, 3, 6.5), ("line", ds, 0, 5, 6, 5)])),
             *pair("body", -2.6, 1.1, 2.9, 1.5, 4, 1, panel(silver, back=[rect(BLACK, 0.3, 0.4, 1.2, 3.6), rect(glass, 0.5, 1.2, 1, 3.4)])),       # vials
             Box("body", -1, 5.3, 2.9, 2, 1.5, 0.5, panel(silver, back=[("disc", BLACK, 1, 0.75, 0.55), ("disc", glass, 1, 0.75, 0.32)])),
             *pair("body", -4, 1, 2.1, 1, 7.5, 0.5, pipes, rot=(0, 0, 4)), *pair("body", -3.9, 7.4, 2.05, 3, 2, 0.5, r_)]

    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sewn(k_, around=[("line", dark, 0, y, 4, y, 0.09) for y in (3.6, 4.6, 5.6)] + [("line", dark, 0, 10.6, 4, 10.6, 0.09)]), grow=0.32),
            Box("arm", -3.8, -2.7, -2.6, 4.5, 2.5, 5, sewn(r_, around=[("line", dr, 0, 1.7, 5, 1.7, 0.12)], top=[("line", dr, 2.2, 0, 2.2, 5, 0.12)]), rot=(0, 0, -6)),
            Box("arm", -3.6, -0.2, -1.5, 0.5, 3, 3, sewn(r_, right=[("line", dr, 0, 1, 3, 1, 0.1), ("line", dr, 0, 2, 3, 2, 0.1)])), Box("arm", -2.2, 0, -2.6, 2.5, 2.5, 0.5, sewn(r_, front=[("line", dr, 0, 1.2, 2.5, 1.2, 0.1)])),
            Box("arm", -3.5, 1.7 + 1, -2.5, 5, 0.5, 5, panel(grey)),
            Box("arm", -3.5, 4.2, -2.5, 5, 3.5, 5, sewn(r_, around=[("line", dr, 1.3, 0, 1.3, 3.5, 0.12), ("line", dr, 3.7, 0, 3.7, 3.5, 0.12), rect(black, 1.5, 0, 3.5, 3.5)]), grow=0.02),
            Box("arm", -3.55, 7.6, -2.55, 5, 1, 5, panel(silver, around=[("line", ds, 0, 0.5, 5, 0.5, 0.1)]), grow=0.05),
            *boss("arm", "right", 0, 6, -4, 1, [(0.45, glass), (0.65, BLACK), (1, silver)], cut=0.5), Box("arm", -3.5, 8.8, -1.5, 0.5, 1, 3, r_)]

    belt_ = panel(silver, around=[("line", ds, x, 0.2, x, 1.3, 0.12) for x in (1, 2, 3, 4, 5, 6, 7, 8)])
    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(k_, 9.4), grow=0.28),
            Box("body", -4.5, 9.8, -2.5, 9, 1.5, 5, belt_), *boss("body", "front", 0, 10.5, -3.4, 1.5, core, depth=1),
            *pair("body", -3.8, 9.7, -2.95, 1.5, 1.5, 0.5, panel(grey, front=[rect(glass, 0.5, 0.3, 1, 1.2)])),
            Box("leg", -2, 0, -2, 4, 12, 4, sewn(k_, front=[("line", dark, 0, y, 4, y + 0.5, 0.09) for y in (1.4, 2.8)], back=[("line", dark, 0, y, 4, y, 0.09) for y in (3, 5)]), grow=0.26),
            Box("leg", -2.7, 0.2, -1.5, 0.5, 6, 3.5, sewn(r_, right=[("line", dr, 0, 2, 3.5, 2.6, 0.12), ("line", dr, 0, 4.2, 3.5, 4.6, 0.12)])),
            Box("leg", -2.2, 0.6, -2.65, 1.5, 3.5, 0.5, sewn(r_, front=[("line", dr, 0, 2, 1.5, 2.4, 0.1)])),
            Box("leg", -1.5, 4.4, -2.9, 3, 2, 1, sewn(r_, front=[("line", dr, 0, 1, 3, 1, 0.12), ("line", dr, 1.5, 1, 1.5, 2, 0.1)]))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(r_, 6.5, shade(black, 0.8)), grow=(0.4, 0.02, 0.4)),
             Box("leg", -2.5, 6.4, -2.55, 5, 0.5, 5, panel(grey), grow=0.06),
             Box("leg", -1.5, 6.9, -2.9, 3, 3.5, 0.5, sewn(k_, front_m=[("line", dark, 0, y, 1.5, y + 0.4, 0.09) for y in (0.6, 1.6, 2.6)])),
             Box("leg", -2.5, 9, -2.55, 5, 0.5, 5, k, grow=0.06), Box("leg", -2.85, 7.2, -1, 0.5, 1.5, 2, sewn(k_, right=[("line", dark, 0, 0.7, 2, 0.7, 0.09)])),
             Box("leg", -2, 10.2, -3.3, 4, 1.5, 1.5, sewn(r_, front=[("line", dr, 0, 0.7, 4, 0.7, 0.12)]), grow=(0.3, 0, 0)), Box("leg", -2, 10.2, 2.1, 4, 1.5, 0.5, k_, grow=(0.3, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


# ------------------------------------------------------------------------------------------------ Out in space
def mark39():
    """Starboost, made to leave the atmosphere. No close photograph of it is known: white shell, black joints and silver lines are,
    the rest is made up here. Two long boosters on the back, small jets on the calves, a black collar that seals the helmet."""
    white, black, silver = colours("mark39", "white", "black", "silver")
    d, dk, ds = shade(white, 0.55), shade(black, 1.7), seam(silver)
    w, k, s = panel(white), panel(black), panel(silver)

    def nozzle(face, x, y, w, h):
        return CYAN if face == "bottom" else TI_DARK

    suit = classic(Colours(white, silver), head=helmet(Colours(white, silver), chin=black, notch=black, ridge=False),
        belly=panel(white, front_m=[rect(black, 0, 6.4, 4, 12), ("poly", white, [(2.4, 6.4), (4, 6.4), (4, 10.6), (3, 10.6)]), ("line", dk, 0, 8, 2.6, 7.6, 0.1), ("line", dk, 0, 9.6, 2.8, 9.2, 0.1), ("line", dk, 0, 11.2, 4, 11.2, 0.1)],
            sides=[rect(black, 0, 5.8, 4, 12), ("line", dk, 0, 7.6, 4, 7.6, 0.1), ("line", dk, 0, 9.4, 4, 9.4, 0.1)], back_m=[rect(black, 0, 7, 4, 12), ("line", dk, 0, 8.6, 4, 8.6, 0.1), ("line", dk, 0, 10.2, 4, 10.2, 0.1)]),
        middle=ringed(white, black, front=[("line", d, 2.5, 5, 2.5, 5.5), ("line", black, 0.9, 0, 1.6, 1, 0.35), ("line", black, 4.1, 0, 3.4, 1, 0.35)]),
        breast=panel(white, front=[("line", d, 0.2, 1.6, 2.5, 2.2, 0.12), ("poly", black, [(0, 3.7), (2.5, 4.9), (2.5, 5.5), (0, 5.5)])]),
        under=k, neck=k, clip=s, flank=k, pivot=None, blade=None, loin=k, spine=None,
        shoulder=panel(white, around=[("line", black, 0, 2.4, 5.5, 2.4, 0.5)], right=[("disc", black, 2.75, 1.1, 0.7), ("disc", silver, 2.75, 1.1, 0.35)]), cap=panel(white, top=[("line", black, 0, 2, 3.5, 2, 0.4)]),
        sleeve=palm(black, rect(white, 0.7, 2, 3.3, 4.6), ("line", dk, 0, 5.4, 4, 5.4, 0.1), ("line", dk, 0, 6.2, 4, 6.2, 0.1), ("line", dk, 0, 10.6, 4, 10.6)), elbow=k,
        forearm=panel(white, around=[("line", d, 1.2, 0.4, 1.7, 3.8, 0.1), rect(black, 0, 3.4, 5, 4)]), flare=panel(silver, right=[("line", ds, 1.5, 0.5, 1.5, 3.5)]), hand=k,
        waist=waist(black), belt=panel(white, front=[("line", d, 0, 0.9, 3, 0.9, 0.1)]), hip=w,
        thigh=panel(black, around=[rect(white, 0.7, 1, 3.3, 5.2), ("line", dk, 0, 6, 4, 6, 0.1)]), thigh_plate=panel(white, front=[("line", silver, 1.5, 0.4, 1.5, 3, 0.3)]), thigh_side=panel(silver, right=[("line", ds, 0, 2.6, 3, 2.6)]),
        knee=panel(black, front_m=[("line", dk, 0.6, 0, 1, 1.5)]),
        boot=sole(white, 6.5, ("line", black, 0, 9.9, 4, 9.9, 0.4)), cuff=k, shin=panel(white, front=[("poly", black, [(1.2, 0), (1.8, 0), (1.5, 2.6)])]), calf=None, ankle=k, toe=panel(white, front_m=[("line", d, 0, 0.9, 2, 0.9)], top=[rect(black, 0, 1.2, 4, 2)]))
    booster = panel(white, back=[rect(black, 0.5, 1, 1.5, 2.2), ("line", d, 0, 7.4, 2, 7.4)], sides=[("line", d, 1, 0.6, 1, 8, 0.1)])
    suit["chest"] += [Box("body", -1.5, 0.4, 2.3, 3, 8, 1.5, panel(black, back=[("line", silver, 1.5, 0.6, 1.5, 7.4, 0.35)]))]
    suit["chest"] += pair("body", -3.8, -0.6, 2.5, 2, 9, 2, booster, rot=(4, 0, 5)) + pair("body", -3.7, -1.5, 2.6, 1.5, 1, 1.5, s, rot=(4, 0, 5)) + pair("body", -4.0, 8.4, 3.1, 1.5, 1, 1.5, nozzle, rot=(4, 0, 5))
    suit["head"] += [Box("head", -4, -1.2, -4, 8, 1.5, 8, k, grow=(0.7, 0, 0.7))]
    suit["feet"] += [Box("leg", -1, 6.6, 2.1, 2, 3, 1.5, panel(black, back=[("line", silver, 1, 0.4, 1, 2.4, 0.3)])), Box("leg", -0.5, 9.4, 2.4, 1, 0.5, 1, nozzle)]
    return suit


def space_suit():
    """For those who have no armour: after the bright suits the Guardians put on, all of them the same. A padded orange suit, dark
    joints, a round helmet with a wide visor, the two bottles on the back and their pipe to the chest."""
    p = PAL["space_suit"]
    orange, dark, steel, glass, bottle_ = (hexc(p[c]) for c in ("orange", "dark", "metal", "glass", "bottle"))
    o_, k_, s_ = cloth(orange, 171, 0.05), cloth(dark, 172, 0.05), plate(steel, 173)

    @fine
    def helmet_(face, x, y, w, h):
        """32 x 32 a side: glass over the whole face and round to the temples."""
        m = min(x, w - 1 - x)
        if face == "front" and 6 <= y <= 25:
            edge = m if y > 9 and y < 22 else m - 1
            if edge < 0:
                return dark
            shine = (x + y) % 40
            return shade(glass, 2.4) if 20 <= shine < 23 and y < 20 else shade(glass, 1.7) if 25 <= shine < 26 and y < 20 else shade(glass, 1.25 - y * 0.02)
        if face in ("right", "left"):
            near_ = w - 1 - x if face == "right" else x
            if near_ < 9 and 8 <= y <= 23:
                return dark if near_ >= 8 or y in (8, 23) else shade(glass, 1.15 - y * 0.02)
        if y in (28, 29) and face not in ("top", "bottom"):
            return shade(steel, 0.8)
        if face == "top" and 14 <= x <= 17 or face == "back" and 14 <= x <= 17 and y < 26:
            return shade(orange, 0.72)
        return shade(orange, 0.94 + 0.07 * noise(x // 3, y // 3, 174)) if face != "bottom" else dark

    head = [Box("head", -4, -8, -4, 8, 8, 8, helmet_, grow=0.85),
            Box("head", -4, -0.4, -4, 8, 1, 8, s_, grow=(0.55, 0.1, 0.55)),
            Box("head", -5.4, -5.4, -0.5, 0.5, 2.5, 2.5, s_), Box("head", 4.9, -5.4, -0.5, 0.5, 2.5, 2.5, s_),
            Box("head", 4.9, -7.6, 0.2, 0.5, 2, 1, lambda f, x, y, w, h: CYAN if y < 2 else dark)]

    def torso(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face in ("front", "back"):
            if m in (3, 4) and y < 18:
                return shade(dark, 1.15)                                    # harness
            return k_(face, x, y, w, h) if 14 <= y <= 17 or m == 0 and y > 4 else o_(face, x, y, w, h)
        return k_(face, x, y, w, h) if face in ("right", "left") and 5 < y < 18 else o_(face, x, y, w, h)

    def sleeve(face, x, y, w, h):
        if y >= 19 or face == "bottom":
            return k_(face, x, y, w, h)
        if y in (17, 18):
            return shade(steel, 0.85)
        return k_(face, x, y, w, h) if 9 <= y <= 11 else o_(face, x, y, w, h)

    def hips(face, x, y, w, h):
        return None if y < 19 or face == "top" else k_(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return k_(face, x, y, w, h) if 10 <= y <= 13 or face == "left" else o_(face, x, y, w, h)

    def boot(face, x, y, w, h):
        if face == "top" or y < 14 and face != "bottom":
            return None
        return shade(steel, 0.85) if y == 14 and face != "bottom" else shade(dark, 0.7) if face == "bottom" or y >= 22 else k_(face, x, y, w, h)

    @fine
    def control(face, x, y, w, h):
        if face != "front":
            return shade(steel, 0.8)
        if y in (0, h - 1) or x in (0, w - 1):
            return shade(steel, 0.6)
        if 2 <= y <= 5 and 2 <= x <= w - 3:
            return CYAN if x < w * 0.7 else shade(CYAN, 0.35)               # what is left
        return hexc("#E8412E") if 7 <= y <= 9 and x % 5 in (2, 3) else steel

    def cylinder(face, x, y, w, h):
        if face in ("top", "bottom"):
            return shade(steel, 0.7)
        c = bottle_ if y not in (3, 4) else orange
        return shade(c, 1.1 if x == w // 2 else 0.95 if x else 0.8)

    def valve(face, x, y, w, h):
        return shade(steel, 0.7)

    chest, arms, legs, boots = full_body(torso, sleeve, leg, boot, hips, 0.5)
    chest += [Box("body", -2, 2.5, -3.1, 4, 3, 0.5, control), Box("body", -3.5, 0.5, 2.5, 7, 9, 1, k_),
              Box("body", -3.2, 1, 3.4, 2.5, 8, 2.5, cylinder), Box("body", 0.7, 1, 3.4, 2.5, 8, 2.5, cylinder),
              Box("body", -2.5, 0, 4, 1, 1, 1, valve), Box("body", 1.5, 0, 4, 1, 1, 1, valve), Box("body", -2, 0.1, 4.2, 4, 0.5, 0.5, valve),
              Box("body", -3.4, 5, -3, 0.5, 4, 0.5, valve, rot=(0, 0, 24)), Box("body", -5, 7.2, -1.2, 0.5, 1, 4.5, valve)]
    arms += [Box("arm", -3.9, -2.2, -1.5, 0.5, 3, 3, lambda f, x, y, w, h: shade(dark, 1.2) if f in ("right", "left") and 1 <= y <= 4 and 1 <= x <= 4 else o_(f, x, y, w, h)),
             Box("arm", -3.5, 5.2, -2.7, 3, 1.5, 0.5, lambda f, x, y, w, h: CYAN if f == "front" and y == 1 and 1 <= x <= 3 else shade(dark, 1.2))]
    legs += [Box("body", -4.5, 9.6, -2.5, 9, 1.5, 5, lambda f, x, y, w, h: shade(steel, 0.9 if x % 5 else 0.6), grow=0.1), Box("leg", -1.5, 4.8, -2.9, 3, 2.5, 0.5, s_)]
    boots += [Box("leg", -2, 9.9, -3.2, 4, 2, 1.5, k_, grow=(0.3, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def space_mask():
    """What closes over the face of Star-Lord: red leather and dark metal, two round red eyes, a breathing piece with one bottle."""
    p = PAL["space_mask"]
    red, steel, dark = (hexc(p[c]) for c in ("red", "metal", "dark"))
    lens = EYE_RED

    @fine
    def face_(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face != "front":
            return shade(steel, 0.8)
        far = math.hypot(m - 7.5, y - 12.5)
        if far < 4.6:
            return lens if far < 3.1 else shade(dark, 1.3 if far > 3.9 else 0.8)
        if m > 11 and y > 9:
            return shade(steel, 1.1 if m == 13 else 0.8)
        if y < 3 or y > 27 or m == 0:
            return shade(steel, 0.75)
        if abs(m - 3 - (y - 16) * 0.3) < 0.8 and y > 16:
            return shade(dark, 1.2)
        return shade(red, 0.92 + 0.1 * noise(x // 2, y // 2, 181))

    def strap(face, x, y, w, h):
        return shade(dark, 1.3) if y % 3 else shade(steel, 0.7)

    def grille(face, x, y, w, h):
        return shade(dark, 0.9) if face == "front" and x % 2 else shade(steel, 0.95)
    return {"head": [Box("head", -4, -7.2, -5, 8, 7, 1, face_, grow=(0.15, 0.1, 0)), Box("head", -1.5, -2.7, -5.9, 3, 2.5, 1, grille), Box("head", -3.6, -2.2, -5.6, 1.5, 1.5, 1, grille), Box("head", 2.1, -2.2, -5.6, 1.5, 1.5, 1, grille),
                     Box("head", -4.7, -5.2, -4.2, 0.5, 2, 8.5, strap), Box("head", 4.2, -5.2, -4.2, 0.5, 2, 8.5, strap), Box("head", -4.5, -5.2, 4.2, 9, 2, 0.5, strap),
                     Box("head", -5.3, -5.6, -2, 0.5, 3, 3, lambda f, x, y, w, h: shade(steel, 1.05 if 1 <= x <= 4 and 1 <= y <= 4 else 0.7)), Box("head", 4.8, -5.6, -2, 0.5, 3, 3, lambda f, x, y, w, h: shade(steel, 1.05 if 1 <= x <= 4 and 1 <= y <= 4 else 0.7))]}


def smart_glasses():
    """Those that Tony left to the boy: thin dark frame, amber lenses clearer towards the bottom, a hinge at each temple."""
    p = PAL["smart_glasses"]
    frame, metal, lens, light = (hexc(p[c]) for c in ("frame", "metal", "lens", "light"))

    @fine
    def glass(face, x, y, w, h):
        if face != "front":
            return shade(frame, 0.9)
        if min(x, w - 1 - x, y, h - 1 - y) < 1:
            return shade(frame, 1.25 if y == 0 else 1.0)
        c = shade(lens, 0.75 + 0.55 * y / h)
        return shade(light, 1.0) if x - y in (1, 2) and y < h - 3 else c

    def arm(face, x, y, w, h):
        return shade(metal, 1.0) if face in ("left", "right") and (x < 2 or x > w - 2) else shade(frame, 1.1)
    return {"head": [Box("head", -3.5, -5.1, -4.6, 3, 2, 0.5, glass), Box("head", 0.5, -5.1, -4.6, 3, 2, 0.5, glass),
                     Box("head", -0.5, -4.8, -4.65, 1, 0.5, 0.5, lambda f, x, y, w, h: shade(metal, 0.95)),
                     Box("head", -4.4, -4.9, -4.4, 0.5, 0.5, 6.5, arm), Box("head", 3.9, -4.9, -4.4, 0.5, 0.5, 6.5, arm),
                     Box("head", -4.4, -4.9, -4.6, 1, 0.5, 0.5, arm), Box("head", 3.4, -4.9, -4.6, 1, 0.5, 0.5, arm)]}


def scarlet_witch():
    """Wanda since 2016: a long crimson coat open on a dark bodice laced in front, its tails down to the calves, fingerless gloves, high
    boots; and the tiara, two points over the brow and one between the eyes."""
    coat, lining, suit, leather, edge = colours("scarlet_witch", "coat", "lining", "suit", "leather", "edge")
    c, k, l, inner = cloth(coat, 131, 0.07), cloth(suit, 132, 0.05), cloth(leather, 133, 0.05), cloth(lining, 134, 0.05)
    dc, dk, dl, buckle = seam(coat), shade(suit, 1.7), seam(leather), hexc("#8D8790")

    @fine
    def tiara(face, x, y, w, h):
        a, b = x / (PX * SCALE), y / (PX * SCALE)
        wide = w / (PX * SCALE)
        m = abs(a - wide / 2)
        if face == "front":
            low = 3.1 - 0.9 * m if m < 1.5 else 1.4 + 0.24 * m              # a point between the eyes, then down to the temples
            high = 1.5 - 0.42 * m if m < 1 else 0.9
            if m > 3.3:
                return edge if b < 6.4 and m < 3.55 else coat if b < 6.4 else CLEAR
            if b < high - 0.35 or b > low:
                return CLEAR
            return edge if b > low - 0.28 or b < high - 0.05 else coat
        if face in ("right", "left"):
            front = wide - a if face == "right" else a
            return CLEAR if front > 2.4 - 0.25 * b or b > 6.4 - 1.2 * front else edge if front > 2.1 - 0.25 * b else coat
        return CLEAR
    tiara.metal = True
    spike = panel(coat, front=[("line", edge, 0.5, 0, 0.5, 4, 0.16)], sides=[("line", edge, 0.5, 0, 0.5, 4, 0.14)])
    head = [Box("head", -4, -8, -4, 8, 8, 8, tiara, grow=0.5), Box("head", -0.5, -6.6, -4.9, 1, 1.5, 0.5, panel(edge)),
            *pair("head", -3.9, -10.2, -4.5, 1, 3.5, 1, spike, rot=(-12, 0, -16)), *pair("head", -4.5, -11.7, -4.05, 0.5, 2, 0.5, panel(edge), rot=(-20, 0, -24))]

    lacing = [("line", buckle, 2.6, y, 5.4, y + 0.9, 0.12) for y in (4, 5.4, 6.8, 8.2)] + [("line", buckle, 5.4, y, 2.6, y + 0.9, 0.12) for y in (4, 5.4, 6.8, 8.2)]
    drawn = sewn(k, front=[("line", dk, 2.6, 2.6, 2.6, 12, 0.12), ("line", dk, 5.4, 2.6, 5.4, 12, 0.12), *lacing])

    @fine
    def torso(face, x, y, w, h):
        if face == "front" and y < 11 and abs(x + 0.5 - w / 2) < 9 - 0.45 * y:
            return None                                                     # the neck
        return run(drawn if face == "front" else c, face, x, y, w, h)
    front = sewn(c, front=[("line", edge, 1.8, 0, 1.3, 11, 0.16), ("line", dc, 0.5, 0, 0.7, 11, 0.1)])
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.34),
             *pair("body", -4.35, 0, -2.85, 2, 11.5, 0.5, front, rot=(0, 0, -3)), *pair("body", -3.1, -0.3, -3.05, 1.5, 5.5, 0.5, sewn(c, front=[("line", edge, 1.3, 0, 1.3, 5.5, 0.16)]), rot=(0, 0, -14)),
             *pair("body", -4.3, -0.7, -2.4, 3, 1, 5, c, rot=(0, 0, -7)), Box("body", -3, -1.5, 1.7, 6, 2, 1, sewn(c, back=[("line", edge, 0, 0.3, 6, 0.3, 0.16)])), *pair("body", -3.5, -1.3, -0.9, 0.5, 1.5, 3, c, rot=(0, 0, 8)),
             Box("body", -4, 0.5, 2, 8, 11, 0.5, sewn(c, back=[("line", dc, 4, 0, 4, 11, 0.14), ("line", dc, 1.4, 0, 2.4, 11, 0.1), ("line", dc, 6.6, 0, 5.6, 11, 0.1)])),
             Box("body", -4.5, 9, -2.5, 9, 1, 5, sewn(l, around=[("line", dl, 0, 0.15, 9, 0.15, 0.1), ("line", dl, 0, 0.85, 9, 0.85, 0.1)]), grow=0.05), Box("body", -0.9, 8.75, -3.2, 2, 1.5, 0.5, panel(buckle, front=[rect(dl, 0.5, 0.45, 1.5, 1.05)]))]
    sleeve = sewn(c, around=[("line", dc, 0, 4.6, 4, 4.9, 0.1), ("line", edge, 0, 8, 4, 8, 0.18), rect(leather, 0, 8.2, 4, 11), ("line", dl, 0, 9.4, 4, 9.4, 0.1)])

    @fine
    def arm(face, x, y, w, h):                                              # the fingers are bare
        return None if face == "bottom" or face != "top" and y >= 11 * PX * SCALE else run(sleeve, face, x, y, w, h)
    arms = [Box("arm", -3, -2, -2, 4, 12, 4, arm, grow=0.33), Box("arm", -3.5, 5.6, -2.5, 5, 1, 5, sewn(c, around=[("line", edge, 0, 0.8, 5, 0.8, 0.14)]), grow=0.05)]

    def tail(w, h):
        return sewn(c, around=[("line", edge, 0, h - 0.3, w, h - 0.3, 0.18), ("line", dc, w / 2, 0.5, w / 2 - 0.3, h - 1, 0.1)], front=[("line", edge, 0.15, 0, 0.15, h, 0.14)])
    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(k, 9), grow=0.3), Box("leg", -2, 0, -2, 4, 12, 4, sewn(k, around=[("line", dk, 2, 0, 2, 12, 0.08)]), grow=0.28),
            Box("leg", -2.6, 0, 2.35, 4.5, 10, 0.5, tail(4.5, 10), rot=(6, 0, 0)), Box("leg", -2.95, 0, -2.3, 0.5, 9.5, 5, tail(5, 9.5), rot=(0, 0, 5)), Box("leg", -2.9, 0, -2.85, 1.5, 9, 0.5, tail(1.5, 9), rot=(-3, 0, 5))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(sewn(l, around=[("line", dl, 0, y, 4, y, 0.1) for y in (6.4, 8.4, 10.4)]), 5, shade(leather, 0.45)), grow=(0.4, 0.02, 0.4)),
             Box("leg", -2.5, 4.7, -2.5, 5, 1, 5, sewn(l, around=[("line", edge, 0, 0.3, 5, 0.3, 0.14)]), grow=0.06), *(Box("leg", -2.5, y, -2.5, 5, 0.5, 5, l, grow=0.06) for y in (7.2, 9.2)),
             *(Box("leg", -2.95, y - 0.2, -0.5, 0.5, 1, 1, panel(buckle)) for y in (7.2, 9.2)), Box("leg", -2, 10.5, -3.1, 4, 1.5, 1.5, l, grow=(0.28, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def cosmic():
    """The star in the body: indigo cloth, darker flanks, and a burst of amber light that starts on the left shoulder and runs over the whole chest
    and back; a light cuff at each wrist; and a diadem open on the hair, with a fin swept back on each side."""
    indigo, night, ivory, metal_, amber = colours("cosmic", "indigo", "night", "ivory", "metal", "amber")
    glow = EYE_STAR
    c, n, v = cloth(indigo, 141, 0.05), cloth(night, 142, 0.05), cloth(ivory, 143, 0.04)
    dc, dn = shade(indigo, 0.6), shade(night, 1.9)

    @fine
    def band(face, x, y, w, h):
        a, b = x / (PX * SCALE), y / (PX * SCALE)
        wide = w / (PX * SCALE)
        if face == "front":
            m = abs(a - wide / 2)
            low, high = 2.3 + 0.2 * m - (0.5 if m < 0.5 else 0), 1.1 - 0.35 * max(0, 1.4 - m)
            if b < high or b > low + 0.5:
                return CLEAR
            return metal_ if b < high + 0.25 or b > low + 0.25 else glow if m < 0.55 else indigo
        if face in ("right", "left"):
            front = wide - a if face == "right" else a
            top, low = 1.1 - 0.06 * front, 3.3 + 0.1 * front
            if front > 5.4 or b < top or b > low:
                return CLEAR
            return metal_ if b < top + 0.25 or b > low - 0.25 or front > 5.1 else indigo
        return CLEAR
    band.metal = True
    fin = panel(metal_, sides=[("line", glow, 0.4, 0.5, 3.6, 0.5, 0.14)])
    tip = panel(metal_, sides=[("line", glow, 0, 0.5, 2.5, 0.5, 0.12)])
    head = [Box("head", -4, -8, -4, 8, 8, 8, band, grow=0.5), Box("head", -0.5, -7.3, -4.95, 1, 1.5, 0.5, panel(metal_, front=[("disc", glow, 0.5, 0.75, 0.34)])),
            *pair("head", -4.95, -6.6, -2.6, 0.5, 1, 4, fin, rot=(14, 0, 0)), *pair("head", -5.05, -7.5, 0.9, 0.5, 1, 2.5, tip, rot=(24, 0, 0))]

    # Rays from the left shoulder of the wearer, on the right of the picture in front and on the left behind.
    def rays(x, side):
        out = []
        for i, (turn, far) in enumerate(((8, 9.5), (24, 6.2), (40, 10.4), (57, 6.6), (74, 11.5), (90, 7.0))):
            a = math.radians(turn)
            out.append(("line", glow if i % 2 == 0 else amber, x + side * 1.5 * math.cos(a), 1.3 + 1.5 * math.sin(a), x + side * far * math.cos(a), 1.3 + far * math.sin(a), 0.17 if i % 2 == 0 else 0.11))
        return out
    flanks = [("poly", night, [(0, 2.5), (1.6, 4.5), (1.2, 8.5), (1.9, 12), (0, 12)])]
    seams = [("line", metal_, 1.6, 4.5, 1.2, 8.5, 0.09), ("line", metal_, 1.2, 8.5, 1.9, 12, 0.09)]
    drawn = sewn(c, front_m=flanks + seams, back_m=flanks + seams, sides=[rect(night, 0, 3, 4, 12)], front=rays(6.4, -1), back=rays(1.6, 1))

    @fine
    def torso(face, x, y, w, h):
        if face == "front" and y < 4 and abs(x + 0.5 - w / 2) < 6 - y:
            return None                                                     # the neck
        return run(drawn, face, x, y, w, h)
    star = panel(metal_, front=[("disc", glow, 1, 1, 0.62)], back=[("disc", glow, 1, 1, 0.62)])
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.3), Box("body", 1.9, 0.3, -2.95, 2, 2, 0.5, star, rot=(0, 0, 45)), Box("body", 1.9, 0.3, 2.45, 2, 2, 0.5, star, rot=(0, 0, 45)),
             *pair("body", -3.6, -0.75, -2.35, 1.5, 1, 4.5, sewn(c, around=[("line", metal_, 0, 0.2, 5, 0.2, 0.12)]), rot=(0, 0, -6)), Box("body", -2.5, -0.9, 1.8, 5, 1, 0.5, sewn(c, back=[("line", metal_, 0, 0.2, 5, 0.2, 0.12)])),
             Box("body", -4.5, 9.3, -2.5, 9, 1, 5, panel(night, around=[("line", metal_, 0, 0.12, 9, 0.12, 0.1), ("line", metal_, 0, 0.88, 9, 0.88, 0.1)]), grow=0.04),
             Box("body", -0.75, 9.05, -3.15, 1.5, 1.5, 0.5, panel(metal_, front=[("poly", glow, [(0.75, 0.2), (1.3, 0.75), (0.75, 1.3), (0.2, 0.75)])]))]
    sleeve = sewn(c, around=[rect(night, 0, 0, 4, 1.4), ("line", metal_, 0, 1.5, 4, 1.5, 0.1), ("line", dc, 2, 1.7, 2, 7.4, 0.08), rect(night, 0, 8.4, 4, 12)], sides=[("poly", amber, [(1.1, 4), (2, 2.2), (2.9, 4), (2, 7)])])
    cuff = panel(metal_, around=[("line", glow, 0, 0.75, 5, 0.75, 0.2)])
    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.3), Box("arm", -3.5, 6, -2.5, 5, 1.5, 5, cuff, grow=0.02),
            Box("arm", -3.9, -2.6, -2.5, 3.5, 1.5, 5, panel(metal_, around=[("line", amber, 0, 1.1, 5, 1.1, 0.1)], top=[("line", amber, 0.4, 2.5, 3.5, 2.5, 0.12)]), rot=(0, 0, -9))]
    thigh = sewn(c, sides=[("poly", night, [(1, 0), (3, 0), (2.6, 7), (1.4, 7)]), ("line", metal_, 1, 0, 1.4, 7, 0.08), ("line", metal_, 3, 0, 2.6, 7, 0.08)], front=[("line", dc, 2, 0, 2, 6, 0.08)])
    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(c, 9), grow=0.27), Box("leg", -2, 0, -2, 4, 12, 4, thigh, grow=0.25),
            Box("leg", -1.5, 4.2, -2.7, 3, 2, 0.5, sewn(n, front=[("line", dn, 0.2, 0.3, 2.8, 0.3, 0.1), ("line", dn, 0.2, 1.7, 2.8, 1.7, 0.1)]))]
    shaft = sewn(n, front=[("poly", amber, [(2, 6.1), (2.9, 7.6), (2, 11), (1.1, 7.6)])], around=[("line", dn, 0, 9.6, 4, 9.6, 0.08)])
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(shaft, 5.6, shade(night, 0.5)), grow=(0.4, 0.02, 0.4)),
             Box("leg", -2.5, 5, -2.5, 5, 1, 5, panel(metal_, around=[("line", glow, 0, 0.5, 5, 0.5, 0.14)]), grow=0.05),
             Box("leg", -2, 10.5, -3, 4, 1.5, 1.5, n, grow=(0.28, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def loki():
    """His helmet alone: a band of gold that leaves the face open, comes down over the cheeks, and the two horns."""
    gold, dark, lining = (hexc(PAL["loki"][c]) for c in ("gold", "dark", "lining"))
    line = seam(gold)

    @fine
    def shell(face, x, y, w, h):
        a, b = x / (PX * SCALE), y / (PX * SCALE)
        wide = w / (PX * SCALE)
        u = min(a, wide - a)
        if face == "bottom":
            return CLEAR
        if face == "front":
            # Open from the brows down, a point between the eyes, two plates along the cheeks.
            if b > 2.6 + 1.6 * max(0, 1 - abs(a - wide / 2) / 0.9) and u > (1.5 if b > 4.5 else 1.05):
                return CLEAR
            if b > 7:
                return CLEAR
        elif face in ("right", "left"):
            front = wide - a if face == "right" else a
            if b > 7.2 - 0.9 * front and front > 2.2:
                return CLEAR
            if near(front, b, 1.2, 1, 5.5, 2.2) < 0.18 or near(front, b, 1.4, 3, 1.4, 6.5) < 0.18:
                return line
        elif face == "back" and b > 4.6:
            return CLEAR
        if face in ("front", "back") and abs(b - 1.5) < 0.16:
            return line
        if face == "top" and abs(a - wide / 2) < 0.25:
            return dark
        return gold
    shell.metal = True

    def horn(light):
        def paint(face, x, y, w, h):
            return shade(metal(gold, x, y, 5, 0.05), light * (0.8 if y % 4 == 3 else 1.08))
        paint.metal = True
        return paint
    boxes = [Box("head", -4, -8, -4, 8, 8, 8, shell, grow=0.75), Box("head", -1.5, -8.6, -5.3, 3, 2, 0.5, plate(gold, 3))]
    for side in (-1, 1):
        # Forward from the temples, then up, then back.
        for x, y, z, w, h, d, tilt, light in ((2.6, -9.6, -5.6, 2, 3, 2, 45, 0.9), (2.9, -13.4, -6.8, 1.5, 4.5, 1.5, 10, 1.0), (3.1, -17, -6.4, 1, 4.5, 1, -25, 1.1), (3.2, -19.6, -4.4, 0.5, 3.5, 0.5, -50, 1.2)):
            boxes.append(Box("head", x if side > 0 else -x - w, y, z, w, h, d, horn(light), rot=(tilt, 0, side * 5)))
    return {"head": boxes}


def horn_line(part, points, wide, deep, paint, side=1, steps=3, bend=True):
    """A horn or a blade: a line through these points, rounded, one box per step and each thinner than the last. `side` -1 mirrors it."""
    p = [np.array(q, float) for q in points]
    p = [2 * p[0] - p[1], *p, 2 * p[-1] - p[-2]]
    path = [points[0]]
    for a, b, c, d in zip(p, p[1:], p[2:], p[3:]):
        for t in (np.arange(steps) + 1) / steps:
            path.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3) if bend else b + (c - b) * t)
    out = []
    for i, (u, v) in enumerate(zip(path, path[1:])):
        (dx, dy, dz), t = np.array(v, float) - u, i / max(1, len(path) - 2)
        dx, length = dx * side, math.sqrt(dx * dx + dy * dy + dz * dz)
        w, d = (max(0.12, lo + (hi - lo) * t) for lo, hi in (wide, deep))
        size = [max(0.5, round(n * PX) / PX) for n in (w, length, d)]
        middle = (np.array(u, float) + v) / 2 * (side, 1, 1)
        rot = (math.degrees(math.asin(max(-1, min(1, -dz / length)))), 0, math.degrees(math.atan2(dx, -dy)))
        out.append(Box(part, *(float(m - n / 2) for m, n in zip(middle, size)), *size, paint, tuple((n - m) / 2 for n, m in zip((w, length + 0.3 * w, d), size)), rot))
    return out


# Hela's antlers, on the wearer's right: broken lines from the band to the point, and their tines.
ANTLERS = {
    "front": [[(-2.6, -7.4, -3.2), (-4.8, -8.9, -3.0), (-7.4, -9.6, -2.0), (-9.4, -11.8, -0.8), (-10.2, -14.8, 0.2), (-9.8, -17.6, 0.8)], [(-7.4, -9.6, -2.0), (-7.7, -12.2, -3.0), (-7.0, -14.6, -3.6)]],
    "side": [[(-3.6, -5.6, -1.0), (-6.4, -6.2, 0.0), (-9.6, -6.4, 1.0), (-12.4, -8.2, 1.6), (-13.8, -11.4, 1.8), (-13.6, -14.0, 1.6)], [(-9.6, -6.4, 1.0), (-11.8, -4.9, 0.2), (-14.4, -4.6, -0.6)]],
    "low": [[(-3.6, -3.6, 1.4), (-6.0, -2.4, 2.8), (-8.8, -1.8, 3.4), (-11.4, -3.0, 3.6), (-13.0, -5.0, 3.4)]],
    "top": [[(-1.2, -8.0, -2.4), (-2.0, -10.2, -2.2), (-2.0, -12.6, -1.4), (-1.4, -14.6, -0.4)]],
    "back": [[(-2.4, -7.6, 2.2), (-4.4, -10.0, 4.2), (-5.6, -13.2, 5.6), (-5.2, -16.6, 6.2)]],
}


def hela(wide=8):
    """The headdress of Hela: a black cowl with a point on the brow, and the antlers. Boxes of an antler carry its name (tools/hela_bodies.py moves them)."""
    black, edge, green = (hexc(PAL["hela"][c]) for c in ("crown", "edge", "line"))

    @fine
    def cowl(face, x, y, w, h):
        a, b = x / (PX * SCALE), y / (PX * SCALE)
        across = w / (PX * SCALE)
        u = min(a, across - a)
        if face == "bottom":
            return CLEAR
        if face == "front":
            middle = across / 2 - u                                  # distance to the line of the nose
            brow = max(1.5 + 0.55 * middle, 3.5 - 2.6 * middle)      # a long point between the eyes, and arches over them
            cheek = 1.15 if b < 5 else 1.15 - (b - 5) * 0.55
            if b > brow and u > cheek:
                return CLEAR
            if brow - 0.3 < b <= brow or b > brow and u > cheek - 0.25:
                return green
            if abs(middle - 1.1 - (2.2 - b) * 0.35) < 0.14 or abs(middle - 2.3 - (2.2 - b) * 0.25) < 0.12:
                return edge
        elif face in ("right", "left"):
            front = across - a if face == "right" else a
            if b > 7.6 - 0.45 * front:
                return CLEAR
            if near(front, b, 0.3, 3.2, 7.6, 1.6) < 0.14 or near(front, b, 0.8, 5.0, 7.6, 3.4) < 0.12:
                return edge
        elif face == "top":
            if abs(u - across / 2 + 0.9) < 0.14 or abs(u - 1.4) < 0.12:
                return edge
        elif b > 4.4 + 0.5 * (across / 2 - abs(a - across / 2)):
            return CLEAR
        return black
    cowl.metal = True

    @fine
    def horn(face, x, y, w, h):
        """Glossy: a light along one edge. No bevel, for the lengths to run into one another."""
        if face in ("top", "bottom"):
            return black
        light = 1.0 + 0.5 * (1 - (x + 0.5) / w) if face in ("front", "left") else 0.75
        return edge if face == "front" and x == 0 else shade(black, light + 0.12 * noise(x, 0, 7))
    horn.raw = True

    half = wide / 2
    boxes = [Box("head", -half, -8, -half, wide, 8, wide, cowl, grow=0.55),
             Box("head", -1, -8.9, -half - 0.9, 2, 2.5, 0.5, panel(black, front=[("line", edge, 1, 0, 1, 2.5), ("line", green, 0.2, 0.3, 0.9, 2.4, 0.1), ("line", green, 1.8, 0.3, 1.1, 2.4, 0.1)]), rot=(-14, 0, 0)),
             Box("head", -0.5, -8.9, -half, 1, 0.5, wide, panel(black, top=[("line", edge, 0.5, 0, 0.5, wide)]))]
    boxes += pair("head", -half - 0.75, -6.9, -half - 0.1, 0.5, 3, 3.5, panel(black, sides=[("line", edge, 0.4, 0.8, 3.2, 2.2), ("line", green, 0.4, 1.6, 2.8, 2.7, 0.1)]), rot=(0, 0, 6))
    for b in boxes:
        b.horn = None
    for name, stretches in ANTLERS.items():
        for i, points in enumerate(stretches):
            # They leave from the band, whatever the width of the head.
            points = [(x + (4 - half) * (1 if j < 2 else 0.5), y, z) for j, (x, y, z) in enumerate(points)]
            wide = (1.5, 0.25) if i == 0 and name in ("front", "side") else (1.2, 0.2) if i == 0 else (0.8, 0.15)
            for side in (1, -1):
                for b in horn_line("head", points, wide, (wide[0] * 0.75, 0.2), horn, side):
                    b.horn = (name, side)
                    boxes.append(b)
    return {"head": boxes}


def hulk():
    """Not a suit: the muscles drawn over the Hulk's skin. They swell from inside the body when he transforms (HulkLayer)."""
    skin, trousers = shade(hexc(PAL["hulk"]["olive"]), 1.25), shade(hexc(PAL["hulk"]["indigo"]), 1.25)
    hair = hexc("#1A1D17")

    def flesh(seed, light=1.0, lines=()):
        """Rounded muscle: lit from above, dark in the hollows, a few veins."""
        def paint(face, x, y, w, h):
            edge = min(x, w - 1 - x, y, h - 1 - y)
            c = shade(skin, light * (1.14 - 0.26 * y / max(1, h - 1)) * (1 + 0.05 * noise(x // 2, y // 2, seed)))
            if face == "top":
                return shade(skin, light * 1.15)
            if face == "bottom":
                return shade(skin, light * 0.62)
            if y in lines:
                return shade(c, 0.78)
            return shade(c, 0.9) if edge == 0 and min(w, h) > 5 else shade(c, 1.05) if edge > 2 and y < h // 2 else c
        return paint

    def belly(face, x, y, w, h):
        c = flesh(202, 0.97)(face, x, y, w, h)
        if y >= h - 5 and face != "top":
            return shade(trousers, 0.75 if y == h - 5 else 1 + 0.1 * noise(x // 2, y, 203))
        return shade(c, 0.74) if face == "front" and (y % 4 == 3 or x in (w // 2 - 1, w // 2) or min(x, w - 1 - x) == 3) else c

    def jeans(face, x, y, w, h):
        return shade(trousers, 0.6 if face == "bottom" else 1 + 0.14 * noise(x // 2, y // 2, 204) - (0.2 if min(x, w - 1 - x) == 0 else 0))

    def torn(face, x, y, w, h):
        if face not in ("top", "bottom") and y >= h - 1 - (x * 5 + 3) % 4:
            return None
        return jeans(face, x, y, w, h)

    def fist(face, x, y, w, h):
        c = flesh(205, 1.0)(face, x, y, w, h)
        return shade(c, 0.7) if face in ("front", "back", "right") and y >= 3 and x % 3 == 2 else c

    def black(face, x, y, w, h):
        return shade(hair, 1.3 + 0.4 * noise(x, y // 2, 206))

    f = flesh
    head = [Box("head", -3.5, -5.6, -4.8, 7, 1, 1, f(210, 0.8)), Box("head", -3.5, -2.1, -4.5, 7, 2.5, 1.5, f(211, 1.0, (1,))),      # brow, jaw
            Box("head", -4.2, -8.4, -4.3, 8.5, 1.5, 8.5, black), Box("head", -3.4, -6.9, -4.7, 2.5, 1, 0.5, black), Box("head", 1.4, -6.9, -4.7, 2, 1, 0.5, black)]
    body = [
        Box("body", -5.5, -0.4, -3, 11, 7, 6, f(212)),
        Box("body", -5.2, 0.5, -4, 5, 4.5, 2, f(213, 1.08), rot=(0, 7, -3)), Box("body", 0.2, 0.5, -4, 5, 4.5, 2, f(214, 1.08), rot=(0, -7, 3)),   # pectorals
        Box("body", -4.7, 6, -2.8, 9.5, 6.5, 5.5, belly),
        Box("body", -5, -1.9, -1.5, 4.5, 2.5, 4, f(215), rot=(0, 0, -20)), Box("body", 0.5, -1.9, -1.5, 4.5, 2.5, 4, f(216), rot=(0, 0, 20)),       # trapezius
        Box("body", -5.3, 0.3, 2, 5, 6.5, 1.5, f(217), rot=(0, -5, 0)), Box("body", 0.3, 0.3, 2, 5, 6.5, 1.5, f(218), rot=(0, 5, 0)),       # back
    ]
    arm = [
        Box("arm", -5.6, -3.4, -3.4, 6.5, 5.5, 7, f(219, 1.05), rot=(0, 0, -8)),        # shoulder
        Box("arm", -4.7, 0.5, -2.9, 5.5, 4.5, 6, f(220)),
        Box("arm", -4.2, 1, -3.7, 4, 3.5, 1.5, f(221, 1.08)),                           # biceps
        Box("arm", -5.2, 4.2, -3.2, 6, 5, 6.5, f(222, 1.03)),                           # forearm
        Box("arm", -4.8, 8.7, -3, 5.5, 3.5, 6, fist),
    ]
    leg = [
        Box("leg", -3.2, 0, -2.8, 5, 6.5, 5.5, jeans), Box("leg", -3.4, 5.4, -3, 5.5, 2.5, 6, torn),
        Box("leg", -2.7, 7, -2.5, 4.5, 4, 5, f(223)), Box("leg", -3, 10.2, -4, 5, 1.8 + 0.2, 6.5, f(224)),
    ]
    return {"chest": head + body + arm + leg}


# ------------------------------------------------------------------------------------------------ Closer to the films (1.7.1)
def mark45():
    """Age of Ultron, the last one: the Mark 43 without its corners. Domed shoulders, a breast drawn in arcs that all start from the
    six-sided reactor, gold kept to thin bands and to the thighs."""
    red, gold, silver = colours("mark45", "red", "gold", "silver")
    d, dg, ds = seam(red), seam(gold), seam(silver)
    r, thin = panel(red), 0.14

    def arc(c, cx, cy, rad, a0, a1, half=thin, n=8):
        """Part of a circle, angles in degrees from the right, going down."""
        at = [(cx + rad * math.cos(math.radians(a0 + (a1 - a0) * i / n)), cy + rad * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]
        return [("line", c, *a, *b, half) for a, b in zip(at, at[1:])]

    suit = classic(Colours(red, gold), head=helmet(Colours(red, gold), notch=red, ridge=False),
        belly=panel(red, front_m=[*arc(gold, 4, 5, 3.2, 100, 180, 0.24), *arc(d, 4, 5, 4.6, 95, 175), *arc(d, 4, 5, 6.1, 92, 160), ("poly", gold, [(3.2, 9.4), (4, 9), (4, 11), (3.4, 10.6)])],
            sides=[*arc(d, 2, 3.4, 1.6, 0, 360, 0.12, 14), ("line", gold, 0, 7.2, 4, 7.2, 0.2), ("line", d, 0, 8.8, 4, 8.8, 0.1), ("line", d, 0, 10.2, 4, 10.2, 0.1)],
            back_m=[("line", d, 4, 0, 4, 12, 0.25), *arc(d, 4, 2, 5, 90, 160), *arc(gold, 4, 3, 6, 90, 150, 0.18), *arc(d, 4, 4, 7, 90, 140)]),
        middle=hexagon(red, shade(gold, 1.12)), under=panel(red, front_m=[*arc(gold, 3.5, -2.4, 3, 90, 150, 0.2)]),
        breast=panel(red, front=[*arc(d, 3.2, 2.4, 2.9, 95, 265), *arc(gold, 3.6, 2.4, 2.2, 110, 250, 0.12)]),
        neck=panel(red, top=[("line", gold, 0, 1.1, 2.5, 1.1, 0.12)]), clip=None, flank=None, pivot=None, spine=panel(shade(red, 0.7), back=[("disc", gold, 0.5, y, 0.28) for y in (1, 2.6, 4.2, 5.8, 7.4)]),
        blade=panel(red, back=[*arc(d, 1.75, 2.5, 1.5, 0, 360, 0.12, 14), ("disc", dg, 1.75, 2.5, 0.75), ("disc", gold, 1.75, 2.5, 0.55)]),
        shoulder=None, cap=None,
        sleeve=palm(red, rect(gold, 0, 3, 4, 4.6), ("line", dg, 0, 3.8, 4, 3.8, 0.1), ("line", d, 0, 2.8, 4, 2.8), rect(ds, 0, 4.7, 4, 5.8), ("line", silver, 0, 5.2, 4, 5.2, 0.12), ("line", d, 0, 10.6, 4, 10.6)), elbow=None,
        forearm=panel(red, around=[*arc(gold, 2.5, -0.6, 2.4, 20, 160, 0.16), *arc(d, 2.5, 5.4, 2.6, 200, 340)], right=[("disc", d, 2.5, 2.2, 1.1), ("disc", red, 2.5, 2.2, 0.85)]),
        flare=None, belt=panel(red, front_m=[*arc(gold, 1.5, -0.4, 1.6, 90, 180, 0.14)]), hip=panel(red, front=[("line", gold, 0, 0.3, 2, 0.3, 0.12)]),
        thigh=panel(red, around=[rect(gold, 0, 3.2, 4, 5.6), ("line", dg, 0, 4.4, 4, 4.4, 0.1), *arc(d, 2, -0.4, 2.2, 20, 160)]),
        thigh_plate=panel(red, front=[*arc(gold, 1.5, -0.6, 2.4, 30, 150, 0.14), *arc(d, 1.5, -0.6, 3.4, 60, 120), rect(gold, 1, 3, 2, 3.5)]),
        thigh_side=panel(red, right=[("disc", dg, 1.5, 2.2, 1.2), ("disc", gold, 1.5, 2.2, 0.95), ("disc", red, 1.5, 2.2, 0.55)]), knee=panel(gold, front=[*arc(dg, 1.5, -0.4, 1.4, 20, 160, 0.1)]),
        shin=panel(red, front=[*arc(d, 1.5, 3.6, 2.6, 200, 340), ("line", gold, 1.5, 0.4, 1.5, 2.4, 0.16)]), calf=panel(red, back=[*arc(d, 1.5, 0, 2, 20, 160)]),
        ankle=panel(red, right=[("disc", dg, 1, 1, 0.8), ("disc", gold, 1, 1, 0.6), ("disc", dg, 1, 1, 0.22)]), toe=panel(red, top=[("line", gold, 0, 1.7, 4, 1.7, 0.25)], front_m=[("line", d, 0, 0.9, 2, 0.9)]))
    # Round shoulders: each layer a little smaller than the one below, and a disc on the outside.
    dome = panel(red, around=[("line", gold, 0, 2.2, 5.5, 2.2, 0.16)])
    suit["chest"] += [Box("arm", -3.9, -2.2, -2.75, 4.5, 2.5, 5.5, dome, rot=(0, 0, -5)), Box("arm", -3.6, -2.95, -2.4, 4, 1, 4.8 + 0.2, r, rot=(0, 0, -5)),
                      Box("arm", -3, -3.45, -1.8, 3, 1, 3.5, r, rot=(0, 0, -5)), Box("arm", -3.6, 0.2, -2.2, 4, 1.5, 4.5, r, rot=(0, 0, -3)),
                      *boss("arm", "right", 0, -0.6, -4.45, 1.5, [(0.5, silver), (0.65, dg), (1, red), (1.15, d), (1.5, gold)])]
    # The sides of the breast are rounded off too.
    suit["chest"] += pair("body", -4.75, 1.2, -2.4, 0.5, 4, 4.5, panel(red, sides=[*arc(d, 2.25, 2, 1.7, 0, 360, 0.12, 14)]))
    return suit


def war_machine():
    """Rhodes: the frame of the Mark 2 under twice as much steel. Square everywhere, dark plates on grey, its gun and its
    missiles are limbs of their own."""
    dark, grey, silver = colours("war_machine", "dark", "grey", "silver")
    d, dg, ds = seam(dark), seam(grey), seam(silver)
    red = hexc("#C22A2A")
    bolts = lambda *at: [("disc", dg, x, y, 0.22) for x, y in at]
    slab = panel(dark, around=[("line", d, 0, 0.5, 6, 0.5, 0.1)])

    suit = classic(Colours(dark, grey), head=helmet(Colours(dark, grey), notch=dark, ridge=False),
        belly=panel(grey, front_m=[rect(dg, 0, 5.8, 4, 6.3), ("line", dg, 0, 7.6, 4, 7.6), ("line", dg, 0, 8.9, 4, 8.9), ("line", dg, 0, 10.2, 4, 10.2), rect(dark, 0, 6.3, 1.1, 12), ("line", d, 1.1, 6.3, 1.1, 12, 0.12)],
            sides=[rect(dark, 0, 0, 4, 6.4), ("line", dg, 0, 7.6, 4, 7.6), ("line", dg, 0, 8.9, 4, 8.9), ("line", dg, 0, 10.2, 4, 10.2)],
            back_m=[rect(dark, 0, 0, 4, 7), ("line", dg, 0, 8.4, 4, 8.4), ("line", dg, 0, 9.8, 4, 9.8)]),
        middle=ringed(dark, silver, front=[("line", dg, 0.2, 0, 0.2, 5.5, 0.14), ("line", dg, 4.8, 0, 4.8, 5.5, 0.14)]),
        under=panel(grey, front_m=[("line", dg, 0.8, 0, 0.8, 1.5), ("line", dg, 2, 0, 2, 1.5)]),
        breast=panel(dark, front=[("line", grey, 0.2, 0.9, 2.5, 0.9, 0.16), ("line", d, 0.3, 3.4, 2.3, 3.4), ("line", d, 0.3, 4.4, 2.3, 4.4), *bolts((0.6, 2.2), (0.6, 5))]),
        neck=panel(grey, top=[("line", dg, 0, 1.1, 2.5, 1.1, 0.12)]), clip=None, flank=panel(dark, around=[("line", dg, 0, 1.7, 3, 1.7, 0.14)]),
        blade=panel(dark, back=[("line", dg, 0.4, 0.8, 3.1, 0.8, 0.14), ("line", d, 0.4, 2.6, 3.1, 2.6), *bolts((0.7, 4.2), (2.8, 4.2))]),
        shoulder=None, cap=None, pivot=None,
        sleeve=palm(grey, rect(dark, 0, 0, 4, 3), ("line", dg, 0, 3.8, 4, 3.8), ("line", dg, 0, 4.6, 4, 4.6), ("line", dg, 0, 10.6, 4, 10.6)), elbow=None,
        forearm=panel(dark, around=[("line", grey, 0, 0.5, 5, 0.5, 0.2), ("line", d, 0, 2.6, 5, 2.6)], right=[rect(grey, 1, 1.2, 4, 3.4), ("line", dg, 1, 2.3, 4, 2.3, 0.1)]),
        flare=None, hand=slab, belt=panel(silver, front=[("line", ds, 0, 1.2, 3, 1.2)]), hip=panel(dark, front=[("line", dg, 0, 0.3, 2, 0.3, 0.12)]),
        thigh=panel(grey, around=[rect(dark, 0, 0, 4, 1.8), ("line", dg, 0, 3.2, 4, 3.2), ("line", dg, 0, 4.4, 4, 4.4), rect(d, 0, 5.6, 4, 6.2)]),
        thigh_plate=panel(dark, front=[("line", grey, 0, 0.4, 3, 0.4, 0.18), ("line", d, 1.5, 0.8, 1.5, 3.5), *bolts((0.5, 2.9), (2.5, 2.9))]),
        thigh_side=panel(dark, right=[("line", dg, 0, 1.6, 3, 1.6), ("line", dg, 0, 3.6, 3, 3.6)]), knee=panel(silver, front=[("line", ds, 0, 0.8, 3, 0.8, 0.12)]),
        shin=panel(dark, front=[("line", grey, 0.4, 0, 0.4, 3, 0.16), ("line", grey, 2.6, 0, 2.6, 3, 0.16), ("line", d, 0.6, 1.5, 2.4, 1.5)]),
        calf=panel(grey, back=[("line", dg, 0.4, 0.8, 2.6, 0.8), ("line", dg, 0.4, 1.8, 2.6, 1.8)]), ankle=panel(silver, right=[("disc", ds, 1, 1, 0.7), ("disc", dark, 1, 1, 0.4)]),
        toe=panel(dark, top=[("line", grey, 0, 1.7, 4, 1.7, 0.25)], front_m=[("line", d, 0, 0.9, 2, 0.9)]))
    # Square shoulders, one slab over the other, a stripe of red paint and the number on the left one.
    stripe = panel(dark, right=[("line", grey, 0, 2.4, 6, 2.4, 0.2), rect(silver, 1, 0.8, 1.5, 1.9), rect(silver, 2, 0.8, 2.5, 1.9), rect(silver, 3, 0.8, 3.5, 1.9)],
                   front=[("line", grey, 0, 2.4, 5, 2.4, 0.2)], back=[("line", grey, 0, 2.4, 5, 2.4, 0.2)])
    # On each forearm the housing of a cannon and its two barrels, over the back of the hand.
    housing = panel(dark, right=[("line", dg, 0, 0.6, 3, 0.6), ("line", red, 0.4, 4.1, 2.6, 4.1, 0.12)], front=[("line", dg, 0, 2, 2, 2)], back=[("line", dg, 0, 2, 2, 2)])
    barrel = panel(shade(silver, 0.7), around=[("line", d, 0, 0.6, 1, 0.6, 0.14)], bottom=[("disc", BLACK, 0.5, 0.5, 0.3)])
    suit["chest"] += [Box("arm", -4.3, -3.1, -2.75, 5, 3, 5.5, stripe, rot=(0, 0, -4)), Box("arm", -3.8, -3.7, -2.5, 4, 1, 5, panel(grey, top=[("line", dg, 0, 2.5, 4, 2.5)]), rot=(0, 0, -4)),
                      Box("arm", -3.9, 0.2, -2.6, 1, 2, 5, slab, rot=(0, 0, -4)),
                      Box("arm", -5.2, 4.2, -1.5, 2, 4.5, 3, housing), *(Box("arm", -4.9, 8.4, z, 1, 2.5, 1, barrel) for z in (-1.2, 0.2))]
    # A collar, and a back like a safe.
    suit["chest"] += [*pair("body", -4.2, -0.6, 2.2, 3.5, 1.5, 1.5, slab), Box("body", -2, 1.5, 2.8, 4, 6, 1, panel(grey, back=[("line", dg, 0, y, 4, y, 0.12) for y in (1, 2.2, 3.4, 4.6)]))]
    suit["feet"] += [*(Box("leg", x, 7, -1.5, 0.5, 3, 3, slab) for x in (-2.8,)), Box("leg", -2, 10.6, 1.9, 4, 1.5, 1, slab)]
    return suit


def war_machine_gun():
    """The gun, its barrels to the front (-z) and the pin it turns on at the origin; the pod of missiles stays on the other shoulder."""
    dark, grey, silver = colours("war_machine", "dark", "grey", "silver")
    d, dg, ds = seam(dark), seam(grey), seam(silver)
    body = panel(dark, sides=[("line", grey, 0, 1.5, 5, 1.5, 0.2), ("line", d, 2.5, 0, 2.5, 3)], back=[("disc", dg, 1.5, 1.5, 1), ("disc", grey, 1.5, 1.5, 0.6)], top=[("line", d, 0, 2, 3, 2)])
    drum = panel(grey, sides=[("disc", dg, 1.5, 1.5, 1.3), ("disc", grey, 1.5, 1.5, 0.95), ("disc", dg, 1.5, 1.5, 0.3)], around=[("line", dg, 0, 1.5, 3, 1.5, 0.12)])
    steel = panel(shade(silver, 0.75), around=[("line", shade(silver, 0.5), 0, 0.3, 8, 0.3, 0.08)], front=[("disc", BLACK, 0.5, 0.5, 0.26)])
    ring = panel(dark, front=[("disc", d, 1.5, 1.5, 1.2)], back=[("disc", d, 1.5, 1.5, 1.2)])
    barrels = [Box("barrels", math.cos(math.radians(60 * i)) * 1.05 - 0.5, math.sin(math.radians(60 * i)) * 1.05 - 0.5, -9.5, 1, 1, 8, steel) for i in range(6)]
    tubes = [("disc", d, x, y, 0.56) for x in (0.8, 2.2) for y in (0.8, 2.2)] + [("disc", hexc("#C22A2A"), x, y, 0.34) for x in (0.8, 2.2) for y in (0.8, 2.2)]
    return {"chest": [Box("breech", -1.5, -1.5, -2, 3, 3, 5, body), Box("breech", 1.3, -1.2, -0.6, 1.5, 3, 3, drum), Box("breech", -0.5, 1.4, -0.5, 1, 2, 1.5, panel(silver)),
                      *barrels, Box("pod", 4.6, -6.6, -2.2, 3, 3, 5, panel(dark, front=tubes, back=tubes, sides=[("line", grey, 0, 1.5, 5, 1.5, 0.18), ("line", d, 1.6, 0, 1.6, 3)], top=[("line", d, 0, 2.5, 3, 2.5)])),
                      Box("pod", 5.1, -3.8, 0, 2, 2, 2, panel(silver, around=[("line", ds, 0, 1, 2, 1)])),
                      Box("barrels", -1.5, -1.5, -5.5, 3, 3, 0.5, ring), Box("barrels", -1.5, -1.5, -9, 3, 3, 0.5, ring)]}


def pentagon(k):
    """Housing of the last reactor, in units of a middle plate: wide above, round corners, narrow below."""
    return [(2.5 + (x - 2.5) * k, 2.8 + (y - 2.8) * k) for x, y in ((1.3, 0.9), (3.7, 0.9), (4.3, 1.4), (4.25, 2.2), (3.2, 4.5), (2.8, 4.75), (2.2, 4.75), (1.8, 4.5), (0.75, 2.2), (0.7, 1.4))]


def mark85():
    """Endgame, the last one: a glossy deep red body carved like muscle, plate over plate, with gold all over the upper arms, the outside
    of the thighs and the edge of the ribs, dark silver in the creases. The reactor sits in the breastplate, under a pentagon with round
    corners, and its light runs up to the shoulders. The four segments of the back are mark85_fins."""
    red, gold, silver = colours("mark85", "red", "gold", "silver")
    d, dg, ds, deep = seam(red), seam(gold), seam(silver), shade(red, 0.72)
    r, g, s = panel(red), panel(gold), panel(silver)
    thin = 0.13

    def way(c, half, *points):
        return [("line", c, *a, *b, half) for a, b in zip(points, points[1:])]

    middle = panel(red, front=[*way(CYAN, 0.12, (0, 0.2), (1.2, 1.2)), *way(CYAN, 0.12, (5, 0.2), (3.8, 1.2)), ("poly", d, pentagon(1.2)), ("poly", gold, pentagon(1.1)), ("poly", ds, pentagon(0.92)), ("poly", REACTOR_OFF, pentagon(0.82))])
    suit = classic(Colours(red, gold), head=[],
        belly=panel(silver, front_m=[rect(red, 0, 0, 4, 5.6), ("poly", red, [(0, 5), (1.5, 6), (1, 9), (1.7, 12), (0, 12)]), *way(gold, 0.2, (0.2, 5.4), (1.6, 6.4), (1.15, 9), (1.8, 11.2)), *(("line", ds, 1.6, y, 4, y, 0.1) for y in (7.6, 9.3))],
            sides=[rect(red, 0, 0, 4, 5.4), *way(gold, 0.2, (0, 5.4), (4, 4.6)), *(("line", ds, 0, y, 4, y - 0.6, 0.12) for y in (7.2, 8.6, 10)), rect(red, 0, 10.6, 4, 12)],
            back_m=[rect(red, 0, 0, 4, 12), ("line", silver, 4, 0, 4, 12, 0.5), *way(gold, thin, (0.2, 6), (1.8, 7.4), (2.6, 11.6)), ("poly", silver, [(0, 6.8), (1.4, 8), (2, 11), (0, 11)]), *way(ds, 0.1, (0, 9), (1.6, 9.6))]),
        middle=middle, under=None, breast=None, neck=None, clip=None, flank=None, blade=None, loin=None, spine=panel(silver, back=[("line", ds, 0, y, 1, y, 0.12) for y in (1, 2.2, 3.4, 4.6, 5.8, 7, 8.2)]),
        shoulder=None, cap=None, pivot=None, elbow=None, forearm=None, flare=None, hand=panel(red, right=way(gold, thin, (0, 0.3), (5, 0.3))),
        # Gold from the shoulder down to the elbow, drawn like a biceps.
        sleeve=palm(red, rect(gold, 0, 1.4, 4, 5.9), *way(dg, 0.1, (0.5, 1.4), (0.9, 4), (2, 5.2), (3.1, 4), (3.5, 1.4)), rect(silver, 0, 5.9, 4, 6.6), ("line", ds, 0, 6.2, 4, 6.2, 0.1), ("line", d, 0, 10.6, 4, 10.6), ("line", gold, 0, 11.4, 4, 11.4, thin)),
        belt=panel(red, front_m=[*way(gold, thin, (0.2, 0), (1.1, 2.4)), ("line", d, 0, 0.9, 0.6, 0.9, 0.1)]), hip=None, waist=waist(red, ds),
        thigh=panel(red, around=[("line", d, 0, 1, 4, 1, 0.1)], front=[*way(ds, 0.12, (0.4, 1.2), (1, 6.4)), *way(ds, 0.12, (3.6, 1.2), (3, 6.4))], right=[rect(gold, 0, 1.2, 4, 7)], back=[("poly", silver, [(1.3, 1.6), (2.7, 1.6), (2.4, 6.8), (1.6, 6.8)]), *way(gold, thin, (0.5, 1.2), (1.1, 6.8)), *way(gold, thin, (3.5, 1.2), (2.9, 6.8))]),
        thigh_plate=None, thigh_side=None, knee=None,
        boot=sole(red, 6.5, ("line", d, 0, 10, 4, 10)), cuff=None, shin=None, calf=None, ankle=None,
        toe=panel(red, front_m=[("line", gold, 0, 0.9, 2, 0.9, thin)], top=[*way(gold, thin, (0, 1.6), (2, 1), (4, 1.6))]))

    # A narrower face than the older suits: longer cheeks, silver at the jaw, gold on the crown.
    head = helmet(Colours(red, gold), notch=gold, chin=red, ridge=False)
    head += pair("head", -4.85, -3.4, -3.4, 0.5, 2.5, 3.5, panel(red, right=[*way(gold, thin, (0, 2), (2.2, 1.7), (3.5, 0.4))]))
    suit["head"] = head

    # Chest: two pectorals over the plate, the light of the reactor runs through their upper edge.
    pec = panel(red, front=[*way(CYAN, 0.14, (3, 1.6), (1.9, 0.75), (0, 0.55)), *way(d, 0.12, (0, 1.5), (1.7, 1.75), (2.7, 2.9)), *way(d, 0.1, (0.4, 3.2), (1.8, 4)), ("poly", dg, [(0, 3.75), (1.2, 4.5), (3, 4.5), (3, 5), (0, 5)]), ("poly", gold, [(0, 4), (1.1, 4.7), (3, 4.7), (3, 5), (0, 5)])], bottom=[rect(gold, 0, 0, 3, 1)], sides=[*way(gold, 0.2, (0, 4.8), (2, 4.8))])
    body = [*pair("body", -4.65, 0.6, -3.35, 3, 5, 1.5, pec, rot=(3, 9, 3)),
            Box("body", -1.5, 5.4, -3, 3, 1, 1, panel(silver, front=[*way(ds, 0.1, (0.6, 0), (1, 1)), *way(ds, 0.1, (2.4, 0), (2, 1))])),
            # The belly, two by two, dark silver showing between them.
            *(b for y, w, h, z in ((6.15, 2, 1.5, -3.05), (7.8, 2, 1.5, -3), (9.45, 1.5, 1, -2.9)) for b in pair("body", -w - 0.12, y, z, w, h, 0.5, panel(red, front=[*way(d, 0.1, (0.3, h - 0.3), (w - 0.2, h - 0.2))]))),
            # Ribs: they lean towards the hips, with a gold edge.
            *pair("body", -4.4, 6.2, -2.75, 1.5, 4.5, 1, panel(red, front=[*way(gold, 0.18, (0, 0.2), (1.35, 0.9), (1.35, 4.5)), *way(d, 0.12, (0, 1.9), (1.1, 2.4)), *way(d, 0.12, (0, 3.3), (1.1, 3.8))], right=[*way(gold, 0.18, (0, 0.2), (1, 0.2))]), rot=(0, 10, -8)),
            *pair("body", -4.75, 1, -1.9, 0.5, 4.5, 4, panel(red, right=[*way(d, 0.12, (0.4, 0.4), (1.4, 4.2)), *way(gold, 0.15, (0, 4), (4, 3.2))])),
            *pair("body", -4.7, 6.2, -1.4, 0.5, 3.5, 3, panel(gold, right=[*way(dg, 0.12, (0, 1.1), (3, 0.7)), *way(dg, 0.12, (0, 2.3), (3, 1.9))])),
            # Collar and the muscles of the neck.
            *pair("body", -4.3, -1.1, -2.2, 2.5, 1.5, 4.5, panel(red, top=[*way(gold, thin, (0.6, 0.2), (0.6, 4.3))], front=[*way(gold, thin, (0, 0.5), (2.5, 0.2))]), rot=(0, 0, -17)),
            *pair("body", -2.2, -0.4, -2.95, 1.5, 1, 1, s, rot=(0, 0, 28)),
            # Back: shoulder blades, the seat of the four segments, the small of the back.
            *pair("body", -4.3, 0.6, 2, 3, 4.5, 1, panel(red, back_m=[*way(d, 0.12, (0.4, 1), (1.2, 4))], back=[*way(gold, thin, (0, 4.1), (3, 3.3))], bottom=[rect(gold, 0, 0, 3, 1)]), rot=(6, -8, 4)),
            *pair("body", -3.2, 5.4, 1.95, 2.5, 3, 0.5, panel(red, back=[*way(d, 0.12, (0, 1.2), (2.5, 0.6)), *way(gold, thin, (0, 2.7), (2.5, 2.1))]), rot=(0, 0, 6)),
            Box("body", -1.5, 1, 2.7, 3, 4, 0.5, panel(silver, back=[("disc", ds, 1.5, 1.3, 1), ("disc", gold, 1.5, 1.3, 0.8), ("disc", CYAN, 1.5, 1.3, 0.42), *way(ds, 0.1, (0.4, 2.8), (2.6, 2.8)), *way(ds, 0.1, (0.6, 3.4), (2.4, 3.4))])),
            Box("body", -3.5, 9.3, 1.9, 7, 1.5, 0.5, panel(red, back_m=[*way(gold, thin, (0, 0.2), (2.6, 0.5), (3.5, 1.2))]))]
    suit["chest"] = suit["chest"][:3] + body + suit["chest"][3:]
    # Shoulders: a rounded cap in three layers, gold underneath; then the biceps, and a forearm that thins out at the wrist.
    suit["chest"] += [
        Box("arm", -4.1, -2.35, -2.75, 4.5, 2.5, 5.5, panel(red, around=[("line", gold, 0, 2.25, 5.5, 2.25, 0.2), ("line", d, 0, 1.2, 5.5, 1.2, 0.1)]), rot=(0, 0, -9)),
        Box("arm", -3.8, -3.1, -2.4, 4, 1, 5, panel(red, top=[*way(d, 0.12, (1.4, 0), (1.4, 5))]), rot=(0, 0, -9)), Box("arm", -3.1, -3.6, -1.75, 3, 1, 3.5, r, rot=(0, 0, -9)),
        Box("arm", -4.45, -1.4, -1.5, 0.5, 2, 3, panel(gold, right=[("poly", red, [(0.5, 0.4), (2.5, 0.4), (1.5, 1.6)])]), rot=(0, 0, -5)),
        Box("arm", -2.6, 0.7, -2.75, 3, 3.5, 0.5, panel(gold, front=[*way(dg, 0.12, (0.2, 0.2), (0.7, 2.6), (1.5, 3.2), (2.3, 2.6), (2.8, 0.2))])),
        Box("arm", -2.6, 0.7, 2.3, 3, 4, 0.5, panel(gold, back=[*way(dg, 0.12, (1.5, 0.2), (1.5, 2.4), (0.5, 3.6)), *way(dg, 0.12, (1.5, 2.4), (2.5, 3.6))])),
        Box("arm", -3.65, 1.2, -1.5, 0.5, 3.5, 3, panel(gold, right=[*way(dg, 0.12, (0.4, 0.3), (1.5, 3), (2.6, 0.3))])),
        Box("arm", -3.6, 5, -2.5, 5, 2.5, 5, panel(red, front=[*way(gold, 0.15, (0.3, 0.2), (2.5, 1.6), (4.7, 0.2)), *way(d, 0.1, (2.5, 1.7), (2.5, 2.5))], back=[*way(gold, 0.15, (0.3, 0.2), (2.5, 1.6), (4.7, 0.2))], sides=[*way(d, 0.1, (0, 1.2), (5, 1.2))], top=[rect(silver, 0, 0, 5, 5)])),
        Box("arm", -3.4, 7.4, -2.5, 4.5, 1.5, 5, panel(red, around=[*way(gold, thin, (0, 1.2), (5, 1.2))])),
        Box("arm", -4, 4.6, -1.5, 0.5, 4.5, 3, panel(gold, right=[("poly", red, [(0.4, 1), (2.6, 1), (1.9, 4), (1.1, 4)]), *way(dg, 0.1, (0.3, 0.9), (1.1, 4.2), (1.9, 4.2), (2.7, 0.9))])),
        Box("arm", -2.5, 3.9, -2.75, 3, 1, 0.5, panel(silver, front=[("line", ds, 0, 0.5, 3, 0.5, 0.1)])),
    ]
    # Thighs: red in front in two bands of muscle, gold outside down to the knee.
    suit["legs"] += [
        *pair("body", -4.4, 9.6, -2.75, 2.5, 1.5, 0.5, panel(red, front=[*way(gold, thin, (0, 0.2), (2.5, 1.2))]), rot=(0, 0, 14)),
        Box("body", -4.6, 9.7, -1.5, 0.5, 1.5, 3, g), Box("body", 4.1, 9.7, -1.5, 0.5, 1.5, 3, g),
        Box("leg", -1.8, 0.9, -2.75, 3.5, 4, 0.5, panel(red, front=[*way(d, 0.12, (1.9, 0), (1.6, 2.4), (2.1, 4)), *way(ds, 0.12, (0.5, 0.3), (0.5, 2.6), (1, 4)), *way(ds, 0.12, (3.1, 0.3), (3, 2.6), (2.6, 4)), *way(gold, thin, (0, 0.2), (3.5, 0.2))])),
        Box("leg", -2.75, 0.4, -1.7, 0.5, 5.5, 3.5, panel(gold, right=[*way(dg, 0.12, (0.3, 0.8), (1.75, 1.8), (3.2, 0.8)), *way(dg, 0.12, (0.5, 5.2), (1.2, 2.2)), *way(dg, 0.12, (3, 5.2), (2.3, 2.2))])),
        Box("leg", -2.35, 0.8, -2.55, 0.5, 5, 0.5, panel(gold)), Box("leg", -2.3, 0.8, 2.05, 0.5, 5, 0.5, panel(gold)),
        Box("leg", -1.5, 5, -2.9, 3, 1.5, 1, panel(gold, front=[*way(dg, 0.12, (0, 0.3), (1.5, 1), (3, 0.3)), ("poly", red, [(0.9, 0), (2.1, 0), (1.5, 0.6)])])),
    ]
    suit["feet"] += [
        Box("leg", -2, 6.6, -2.7, 4, 1, 5, panel(red, around=[("line", gold, 0, 0.15, 5, 0.15, thin)]), grow=(0.25, 0, 0)),
        Box("leg", -1.5, 7, -3, 3, 3, 1, panel(red, front=[("poly", gold, [(0.9, 0), (2.1, 0), (1.7, 1.8), (1.5, 2.6), (1.3, 1.8)]), *way(dg, 0.08, (0.9, 0), (1.5, 2.7), (2.1, 0)), *way(ds, 0.1, (0.3, 0), (0.7, 3)), *way(ds, 0.1, (2.7, 0), (2.3, 3))])),
        Box("leg", -1.5, 6.9, 1.8, 3, 3, 1, panel(red, back=[*way(d, 0.12, (1.5, 0), (1.5, 2)), *way(gold, thin, (0.2, 2.2), (1.5, 2.8), (2.8, 2.2))]), rot=(-7, 0, 0)),
        Box("leg", -2.9, 7, -1.2, 0.5, 3, 2.5, panel(gold, right=[("poly", red, [(0.4, 0.3), (2.1, 0.3), (1.6, 2.4), (0.9, 2.4)])])),
        Box("leg", 2.35, 8, -0.75, 0.5, 1.5, 1.5, s),
    ]
    return suit


def mark85_fins():
    """One of the four segments of the back, along +y from its joint: they lie flat along the spine, and open into a fan."""
    red, gold, silver = colours("mark85", "red", "gold", "silver")
    d, dg, ds = seam(red), seam(gold), seam(silver)
    return {"chest": [
        Box("fin", -0.75, 0, -0.25, 1.5, 6, 0.5, panel(red, front=[("line", gold, 0.1, 0, 0.1, 6, 0.12), ("line", gold, 1.4, 0, 1.4, 6, 0.12), ("line", CYAN, 0.75, 1, 0.75, 6, 0.15)], back=[("line", gold, 0.1, 0, 0.1, 6, 0.12), ("line", gold, 1.4, 0, 1.4, 6, 0.12), ("line", CYAN, 0.75, 1, 0.75, 6, 0.15)], sides=[("line", dg, 0.25, 0, 0.25, 6, 0.1)])),
        Box("fin", -0.5, 5.8, -0.25, 1, 2, 0.5, panel(gold, front=[("line", CYAN, 0.5, 0, 0.5, 1.6, 0.15)], back=[("line", CYAN, 0.5, 0, 0.5, 1.6, 0.15)]), grow=-0.02),
        Box("fin", -0.25, 7.7, -0.25, 0.5, 1, 0.5, panel(shade(gold, 1.2)), grow=-0.05),
        Box("fin", -0.5, -0.5, -0.5, 1, 1, 1, panel(silver, around=[("disc", ds, 0.5, 0.5, 0.3)]))]}


def mark85_blade():
    """The blade of light of the right arm, along +y from the elbow: what makes it, on the forearm, and the light itself in two shells."""
    red, gold, silver = colours("mark85", "red", "gold", "silver")
    halo, core = (95, 214, 255, 105), (214, 248, 255, 235)

    def light_of(colour):
        return lambda face, x, y, w, h: colour
    return {"chest": [
        Box("emitter", -4.6, 5, -1, 1, 4, 2, panel(gold, right=[("line", seam(gold), 1, 0.4, 1, 3.6, 0.14)])), Box("emitter", -4.75, 8.4, -1.5, 1, 1, 3, panel(silver, bottom=[rect(CYAN, 0.2, 0.4, 0.8, 2.6)])),
        Box("halo", -4.75, 9, -1.5, 1, 10, 3, light_of(halo)), Box("halo", -4.75, 19, -1.25, 1, 3, 2.5, light_of(halo), grow=(0, 0, -0.1)), Box("halo", -4.75, 22, -0.75, 1, 2, 1.5, light_of(halo), grow=(-0.1, 0, -0.1)), Box("halo", -4.75, 24, -0.25, 1, 1.5, 0.5, light_of(halo), grow=(-0.2, 0, 0)),
        Box("core", -4.5, 9, -1, 0.5, 11, 2, light_of(core)), Box("core", -4.5, 20, -0.5, 0.5, 3, 1, light_of(core))]}


def iron_spider():
    """Nanites after the 2018 suit: smooth metal, red over midnight blue, thin gold edges everywhere, a gold spider whose legs run over
    the shoulders and round the flanks. The four mechanical legs are iron_spider_legs."""
    red, blue, gold, eye = colours("iron_spider", "red", "blue", "gold", "eye")
    d, db, dg, black = seam(red), shade(blue, 1.75), seam(gold), hexc("#101117")
    thin, edge = 0.13, 0.2
    r_, b_ = panel(red), panel(blue)
    weave = [("line", db, 0, y, 8, y, 0.06) for y in np.arange(0.75, 12, 1.5)]

    def way(c, half, *points):
        return [("line", c, *a, *b, half) for a, b in zip(points, points[1:])]

    def lens(grow, colour, lid=None):
        @fine
        def paint(face, x, y, w, h):
            far = inside([(1.4, 3.6), (6.4, 3), (12.8, 9), (11.8, 12.2), (5, 12.6), (1.6, 9)], x + 0.5, y + 0.5)
            return None if face != "front" or far > grow else lid if lid and y < 6 else colour
        return paint
    mask = panel(red, front_m=[*way(d, 0.09, (4, 4.4), (2.6, 1.8), (2.4, 0)), *way(d, 0.09, (4, 4.4), (0, 2)), *way(d, 0.09, (4, 6), (1.4, 8)), *way(d, 0.09, (0, 6.4), (2.4, 6.9), (4, 6.6)), *way(gold, thin, (4, 0), (4, 1.6))],
                 sides=[*way(d, 0.09, (0, 2), (4, 2.6), (8, 2)), *way(d, 0.09, (0, 5.2), (4, 4.6), (8, 5.4)), *way(d, 0.09, (4, 0), (4, 8))],
                 top_m=[*way(gold, thin, (4, 0), (4, 8)), *way(d, 0.09, (2.4, 0), (2, 4), (2.4, 8))], back_m=[*way(gold, thin, (4, 0), (4, 5)), *way(d, 0.09, (4, 5), (0, 3)), *way(d, 0.09, (4, 5), (1, 8)), *way(d, 0.09, (4, 2), (0, 0.4))])
    head = [Box("head", -4, -8, -4, 8, 8, 8, mask, grow=0.4),
            *pair("head", -3.6, -5.8, -4.6, 3.5, 3.5, 0.5, lens(2.1, gold)), *pair("head", -3.6, -5.8, -4.75, 3.5, 3.5, 0.5, lens(1.2, black)), *pair("head", -3.6, -5.8, -4.95, 3.5, 3.5, 0.5, lens(0, eye, shade(eye, 0.82))),
            *pair("head", -4.75, -2.6, -3.6, 0.5, 2, 4, panel(red, sides=way(gold, thin, (0, 1.6), (4, 0.6)))), Box("head", -2, -1.1, -4.8, 4, 1, 0.5, panel(red, front=way(d, 0.1, (0, 0.2), (2, 0.6), (4, 0.2))))]

    base = panel(blue, front=weave, back=weave, sides=weave)
    # The spider: a body on the breastbone, and legs that go on over the edge of the plate.
    legs_ = [*way(gold, edge, (3.6, 2), (2.4, 0.5), (0, 0)), *way(gold, edge, (3.5, 2.5), (1.6, 1.9), (0, 2.2)), *way(gold, edge, (3.5, 3), (1.8, 3.4), (0, 4.9)), *way(gold, edge, (3.6, 3.5), (2.8, 5.2), (2.2, 6))]
    body_ = ("poly", gold, [(3.5, 1.4), (4, 0.9), (4, 6), (3.4, 4.2), (3.1, 3), (3.4, 2.2)])
    chest = [Box("body", -4, 0, -2, 8, 12, 4, base, grow=0.3),
             Box("body", -4, 0.2, -2.8, 8, 6, 1, panel(red, front_m=[*way(d, 0.1, (0, 3.4), (4, 5.6)), *legs_, body_]), grow=(0.25, 0, 0)),
             Box("body", -2.5, 6.1, -2.6, 5, 2, 0.5, panel(red, front=[*way(gold, thin, (0, 0), (0.7, 2)), *way(gold, thin, (5, 0), (4.3, 2)), ("poly", gold, [(2.1, 0), (2.9, 0), (2.5, 1.7)])])),
             Box("body", -1.5, 8, -2.55, 3, 2, 0.5, panel(red, front=[*way(gold, thin, (0, 0), (0.6, 2)), *way(gold, thin, (3, 0), (2.4, 2))])),
             *pair("body", -4.65, 6.4, -1.6, 0.5, 3, 3, panel(red, sides=[*way(gold, thin, (0, 0.2), (1.5, 1), (3, 0.2)), *way(gold, thin, (0, 1.8), (1.5, 2.6), (3, 1.8))])),
             Box("body", -4, 0.2, 2.1, 8, 5.5, 0.5, panel(red, back_m=[*legs_, body_]), grow=(0.25, 0, 0)), Box("body", -2, 5.6, 2, 4, 4.5, 0.5, panel(red, back=[*way(gold, thin, (0, 0), (0.8, 4.5)), *way(gold, thin, (4, 0), (3.2, 4.5)), *way(gold, thin, (2, 0), (2, 4))])),
             # Where the legs come from.
             *pair("body", -2.4, 1.2, 2.5, 1.5, 1.5, 0.5, panel(dg, back=[("disc", gold, 0.75, 0.75, 0.6), ("disc", black, 0.75, 0.75, 0.3)])), *pair("body", -2.2, 4, 2.5, 1.5, 1.5, 0.5, panel(dg, back=[("disc", gold, 0.75, 0.75, 0.6), ("disc", black, 0.75, 0.75, 0.3)])),
             Box("body", -3.5, -0.5, -2.5, 7, 0.5, 5, panel(red, around=way(gold, thin, (0, 0.3), (7, 0.3))))]

    arms = [Box("arm", -3, -2, -2, 4, 12, 4, panel(blue, around=[*weave, rect(red, 0, 6.6, 4, 12), ("line", gold, 0, 6.5, 4, 6.5, thin)], bottom=[rect(red, 0, 0, 4, 4)], top=[rect(red, 0, 0, 4, 4)]), grow=0.29),
            Box("arm", -3.6, -2.55, -2.5, 4.5, 2.5, 5, panel(red, around=way(gold, thin, (0, 2.1), (5, 2.1)), top=[*way(gold, edge, (0, 1), (4.5, 1.6)), *way(gold, edge, (0, 4), (4.5, 3.4))]), rot=(0, 0, -5)),
            Box("arm", -3.55, -0.2, -2, 1, 3, 4, panel(red, right=[*way(gold, thin, (0, 0.6), (2, 2.4), (4, 0.6)), *way(d, 0.1, (2, 0), (2, 2.2))], around=way(gold, thin, (0, 2.8), (4, 2.8)))),
            Box("arm", -3.5, 4.4, -2.5, 5, 4, 5, panel(red, front=[*way(gold, thin, (0.4, 0), (2.5, 2.4), (4.6, 0)), *way(d, 0.1, (2.5, 2.4), (2.5, 4))], back=[*way(gold, thin, (0.4, 0), (2.5, 2.4), (4.6, 0))], sides=[*way(gold, thin, (0, 3.6), (5, 3.6)), *way(d, 0.1, (0, 1.4), (5, 1.4))])),
            Box("arm", -2.2, 7.4, -2.9, 2.5, 1.5, 0.5, panel(gold, front=[("disc", black, 1.25, 0.75, 0.5), ("disc", dg, 1.25, 0.75, 0.22)])),
            Box("arm", -3.85, 5, -1, 0.5, 3, 2, panel(gold, right=way(dg, 0.12, (1, 0.3), (1, 2.7)))), Box("arm", -3.5, 8.7, -1.5, 0.5, 1, 3, r_)]

    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(base, 9.4), grow=0.26),
            Box("body", -4.5, 9.7, -2.5, 9, 1, 5, panel(red, around=[*way(gold, thin, (0, 0.15), (9, 0.15)), *way(gold, thin, (0, 0.85), (9, 0.85))])), Box("body", -1.5, 9.8, -2.9, 3, 2, 0.5, panel(red, front=way(gold, thin, (0, 0.2), (1.5, 1.7), (3, 0.2)))),
            Box("leg", -2, 0, -2, 4, 12, 4, panel(blue, around=weave), grow=0.24),
            Box("leg", -2.6, 0.4, -1.5, 0.5, 5.5, 3, panel(red, right=[*way(gold, thin, (0, 0.8), (1.5, 2.4), (3, 0.8)), *way(gold, thin, (1.5, 2.4), (1.5, 5.5))])),
            Box("leg", -1.8, 0.6, -2.6, 2.5, 3, 0.5, panel(red, front=[*way(gold, thin, (0, 1.6), (1.2, 2.8), (2.5, 1.2))])),
            Box("leg", -1.5, 4.2, -2.75, 3, 2, 0.5, panel(red, front=[*way(gold, thin, (0.2, 0), (1.5, 1.3), (2.8, 0))]))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(panel(red, sides=way(gold, thin, (0, 9.6), (2, 8.4), (4, 9.6)), back=way(gold, thin, (0, 9), (2, 7.8), (4, 9))), 6, black), grow=(0.36, 0.02, 0.36)),
             Box("leg", -2.5, 5.9, -2.5, 5, 0.5, 5, panel(gold), grow=0.02),
             Box("leg", -1.5, 6.4, -2.85, 3, 3.5, 0.5, panel(red, front=[*way(gold, thin, (0, 0.4), (1.5, 2), (3, 0.4)), *way(gold, thin, (1.5, 2), (1.5, 3.5))])),
             Box("leg", -2, 10.2, -3.1, 4, 1.5, 1.5, panel(red, front=way(gold, thin, (0, 0.9), (2, 0.4), (4, 0.9)), top=way(gold, thin, (0, 1), (4, 1))), grow=(0.28, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def wasp():
    """The Wasp of 2018: midnight blue leather, golden plates that sweep down from the shoulders to the waist, dark red between them, a
    dark helmet framed in gold with amber lenses. The wings are wasp_wings; folded, only their cases show on the back."""
    navy, gold, red, silver, glass = colours("wasp", "navy", "gold", "red", "silver", "lens")
    k_, r_ = cloth(navy, 161, 0.05), cloth(red, 162, 0.05)
    dk, dr, dg, ds, line, black = shade(navy, 0.5), seam(red), seam(gold), seam(silver), shade(navy, 1.9), hexc("#0E1016")
    g, thin = panel(gold), 0.12

    def way(c, half, *points):
        return [("line", c, *a, *b, half) for a, b in zip(points, points[1:])]

    shell = panel(shade(navy, 1.15), top=[rect(gold, 3.3, 0, 4.7, 8), *way(dg, 0.1, (4, 0), (4, 8)), *way(line, 0.1, (1.4, 0), (1.4, 8)), *way(line, 0.1, (6.6, 0), (6.6, 8))],
                  back=[("poly", gold, [(3.3, 0), (4.7, 0), (4.4, 5.4), (3.6, 5.4)]), *way(line, 0.1, (0.6, 0), (2.4, 6), (5.6, 6), (7.4, 0))],
                  sides=[*way(line, 0.1, (0, 6.4), (8, 6.4))], front_m=[("poly", gold, [(3.2, 0), (4, 0), (4, 3), (3.6, 2.6)])])

    def lens(grow, colour, shine=None):
        @fine
        def paint(face, x, y, w, h):
            far = inside([(0.8, 1.8), (6, 3), (13, 8.4), (12.4, 11.6), (6.4, 12.6), (1.4, 9)], x + 0.5, y + 0.5)
            return None if face != "front" or far > grow else shine if shine and (x + y in (9, 10) or y < 5) else colour
        return paint
    head = [Box("head", -4, -8, -4, 8, 8, 8, shell, grow=0.45),
            *pair("head", -3.9, -6, -4.7, 3.5, 3.5, 0.5, lens(1.8, black)), *pair("head", -3.9, -6, -4.9, 3.5, 3.5, 0.5, lens(0, glass, shade(glass, 1.4))),
            *pair("head", -4.3, -6.7, -4.95, 4, 0.5, 1, g, rot=(0, 0, 17)),                                                                       # brow
            *pair("head", -4.7, -6.2, -4.6, 0.5, 5, 1.5, g, rot=(0, 0, -4)), *pair("head", -4.2, -2.2, -4.95, 1.5, 2, 0.5, g, rot=(0, 0, -28)),     # frame of the face
            Box("head", -1.5, -2.4, -5.1, 3, 2, 1, panel(silver, front=[("line", ds, x, 0.4, x, 1.6, 0.12) for x in (0.8, 1.5, 2.2)])), Box("head", -2.5, -0.7, -4.9, 5, 1, 1, panel(shade(navy, 1.5), front=way(gold, 0.1, (0, 0.5), (5, 0.5)))),
            *boss("head", "right", 0.2, -4, -5.05, 1.5, [(0.45, glass), (0.75, black), (1.1, gold), (1.5, shade(navy, 1.6))]), *boss("head", "left", 0.2, -4, 5.05, 1.5, [(0.45, glass), (0.75, black), (1.1, gold), (1.5, shade(navy, 1.6))]),
            *pair("head", -4.7, -9.2, -0.6, 0.5, 4, 0.5, g, rot=(-26, 0, -6))]

    torso = sewn(k_, front_m=[*way(line, 0.08, (1.4, 6.6), (4, 7.4)), *way(line, 0.08, (1.4, 8), (4, 8.8)), *way(line, 0.08, (1.4, 9.4), (4, 10.2))],
                 sides=[("poly", red, [(0.8, 1.5), (3.2, 1.5), (2.6, 11), (1.4, 11)]), *way(dr, 0.1, (0.8, 1.5), (1.4, 11)), *way(dr, 0.1, (3.2, 1.5), (2.6, 11))], back_m=[*way(line, 0.08, (0.6, 7.6), (4, 8.4)), *way(line, 0.08, (0.6, 9.2), (4, 10))])
    core = [(0.5, glass), (0.7, black), (1, gold)]
    chest = [Box("body", -4, 0, -2, 8, 12, 4, torso, grow=0.3),
             *pair("body", -4.3, 0.6, -2.75, 2.5, 4, 0.5, panel(gold, front=[*way(dg, 0.1, (0.7, 0), (1.9, 4)), ("poly", shade(navy, 1.1), [(0, 2.4), (0.9, 4), (0, 4)])]), rot=(0, 0, -12)),
             *pair("body", -3, 4.3, -2.7, 1.5, 5, 0.5, panel(gold, front=way(dg, 0.1, (0.75, 0), (0.75, 5))), rot=(0, 0, -11)),
             *pair("body", -1.9, 0.9, -2.65, 1.5, 4, 0.5, sewn(r_, front=way(dr, 0.1, (0.2, 1.2), (1.5, 1.8)))),
             *boss("body", "front", 0, 3.4, -3.15, 1, core, cut=0.5), Box("body", -0.5, 5, -2.6, 1, 4.5, 0.5, sewn(r_, front=way(dr, 0.1, (0.5, 0), (0.5, 4.5)))),
             Box("body", -3, -0.6, -2.5, 6, 1, 5, sewn(k_, around=[("line", gold, 0, 0.2, 6, 0.2, 0.1)])),
             # The cases of the wings, and the regulator between them.
             *pair("body", -3.4, 0.8, 2.15, 2, 6.5, 1, panel(gold, back=[*way(dg, 0.1, (0.6, 0.4), (0.9, 6)), *way(dg, 0.1, (1.4, 0.4), (1.2, 6))]), rot=(4, 0, 9)),
             Box("body", -1, 0.8, 2.2, 2, 4.5, 1, panel(silver, back=[("disc", black, 1, 1.2, 0.7), ("disc", glass, 1, 1.2, 0.42), ("line", ds, 0.3, 2.6, 1.7, 2.6, 0.1), ("line", ds, 0.3, 3.5, 1.7, 3.5, 0.1)]))]

    arms = [Box("arm", -3, -2, -2, 4, 12, 4, sewn(k_, around=[*way(line, 0.08, (0, 3.4), (4, 3.4)), *way(line, 0.08, (0, 4.6), (4, 4.6)), *way(line, 0.08, (0, 10.6), (4, 10.6))]), grow=0.3),
            Box("arm", -3.6, -2.5, -2.4, 4, 2, 5, panel(gold, around=way(dg, 0.1, (0, 1.5), (5, 1.5)), top=way(dg, 0.1, (2, 0), (2, 5))), rot=(0, 0, -8)),
            Box("arm", -3.6, -0.6, -1.5, 0.5, 3.5, 3, sewn(r_, right=[*way(dr, 0.1, (0, 1.2), (3, 1.2)), *way(dr, 0.1, (0, 2.4), (3, 2.4))])),
            Box("arm", -3.5, 4.4, -2.5, 5, 3.5, 5, sewn(k_, around=[rect(gold, 0, 0, 5, 0.4), rect(gold, 0, 3.1, 5, 3.5)], front=[("poly", red, [(1.4, 0.4), (3.6, 0.4), (2.5, 3)])])),
            # The stingers: a barrel along each forearm.
            Box("arm", -3.2, 4.2, -3.1, 1.5, 4.5, 1, panel(silver, front=way(ds, 0.1, (0.75, 0.4), (0.75, 4)))), Box("arm", -3.1, 8.6, -3, 1, 0.5, 0.5, panel(glass)),
            Box("arm", -3.55, 8.4, -2.5, 5, 0.5, 5, g, grow=(0, 0, 0.02))]

    legs = [Box("body", -4, 0, -2, 8, 12, 4, below(k_, 9.4), grow=0.27),
            Box("body", -4.5, 9.8, -2.5, 9, 1, 5, panel(gold, around=[("line", dg, x, 0.1, x, 0.9, 0.1) for x in (1.5, 3, 6, 7.5)])), *boss("body", "front", 0, 10.3, -3.2, 1, core, cut=0.5),
            Box("leg", -2, 0, -2, 4, 12, 4, sewn(k_, front=[*way(line, 0.08, (0, 3), (4, 3.6)), *way(line, 0.08, (0, 5), (4, 5.6))], back=[*way(line, 0.08, (0, 3), (4, 3)), *way(line, 0.08, (0, 5), (4, 5))], left=[("poly", red, [(1, 0), (3, 0), (2.4, 7), (1.6, 7)])]), grow=0.25),
            Box("leg", -2.65, 0.2, -1.5, 0.5, 5.5, 3, panel(gold, right=[*way(dg, 0.1, (0.8, 0), (1.5, 5.5)), *way(dg, 0.1, (2.2, 0), (1.5, 5.5)), ("poly", navy, [(0, 2.6), (0.9, 5.5), (0, 5.5)]), ("poly", navy, [(3, 2.6), (2.1, 5.5), (3, 5.5)])])),
            Box("leg", -1.5, 4.4, -2.8, 3, 2, 0.5, panel(gold, front=way(dg, 0.1, (0, 0.8), (1.5, 1.5), (3, 0.8))))]
    boots = [Box("leg", -2, 0, -2, 4, 12, 4, below(sewn(k_, back=way(gold, thin, (0, 8), (2, 9), (4, 8))), 6.4, black), grow=(0.36, 0.02, 0.36)),
             Box("leg", -2.5, 6.3, -2.5, 5, 0.5, 5, g, grow=0.02), Box("leg", -1.5, 6.8, -2.85, 3, 3.5, 0.5, panel(gold, front=[("poly", red, [(0.9, 0.4), (2.1, 0.4), (1.5, 2.8)]), *way(dg, 0.1, (0.7, 0.2), (1.5, 3), (2.3, 0.2))])),
             Box("leg", -2, 10.2, -3.1, 4, 1.5, 1.5, sewn(k_, front=[("line", gold, 0, 0.5, 4, 0.5, 0.14)]), grow=(0.28, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


# ---- What moves by itself, drawn by layers of the client: each group turns around its own origin.
def web_wings():
    """Between the arm and the flank, when they open. Along the arm (+y), from its inner side (+x) towards the body."""
    (line,) = colours("spider_man", "line")
    web = (206, 212, 220, 255)

    @fine
    def skin(face, x, y, w, h):
        """A sail of pale webbing: from the hip to the wrist, its edge barely hollow, dark threads fanning out from the shoulder."""
        if face not in ("front", "back"):
            return None
        a, b = (x + 0.5) / w if face == "front" else 1 - (x + 0.5) / w, (y + 0.5) / h
        reach = a ** 1.05 + b ** 1.05
        if reach > 1:
            return None
        rib = abs((math.atan2(b, a + 0.001) * 10 / math.pi) % 1 - 0.5) > 0.42
        ring = (math.hypot(a, b) * 4.2) % 1 < 0.16
        return line if reach > 0.94 or rib or ring else shade(web, 0.9 + 0.1 * b)
    return {"chest": [Box("wing", 0, 0, -0.25, 11, 10, 0.5, skin)]}


def iron_spider_legs():
    """One mechanical leg in two lengths, along +y from its joint; the second one ends in a point."""
    gold, red = colours("iron_spider", "gold", "red")
    dg, black = seam(gold), hexc("#17181E")
    joint = panel(shade(gold, 0.8), around=[("disc", dg, 1, 1, 0.7), ("disc", gold, 1, 1, 0.42)])
    upper = [Box("thigh", -0.75, 0, -0.75, 1.5, 12, 1.5, panel(gold, around=[("line", dg, 0.75, 0.6, 0.75, 11.4, 0.13)])), Box("thigh", -1, -1, -1, 2, 2, 2, joint),
             Box("thigh", -0.5, 2, -1.2, 1, 7, 0.5, panel(red, front=[("line", seam(red), 0.5, 0, 0.5, 7, 0.1)]))]
    lower = [Box("blade", -1, -1, -1, 2, 2, 2, joint), Box("blade", -0.5, 0, -0.75, 1, 8, 1.5, panel(gold, sides=[("line", dg, 0.75, 0.8, 0.75, 7.6, 0.13)])),
             Box("blade", -0.5, 8, -0.5, 1, 4, 1, panel(shade(gold, 1.1), around=[("line", black, 0, 0.1, 1, 0.1, 0.14)])), Box("blade", -0.25, 12, -0.25, 0.5, 3, 0.5, panel(shade(gold, 1.3)))]
    return {"chest": upper + lower}


def wasp_wings():
    """Thin and clear like an insect's, with golden veins. Root at the origin, out along +x."""
    wing_, gold = colours("wasp", "wing", "gold")

    def clear(tip, long_, wide):
        @fine
        def paint(face, x, y, w, h):
            if face not in ("front", "back"):
                return None
            a, b = (x + 0.5) / w if face == "front" else 1 - (x + 0.5) / w, (y + 0.5) / h
            top, low = 0.42 - 0.42 * math.sin(math.pi * min(1, a * 0.62)) , 0.5 + tip * math.sin(math.pi * a ** 1.3) * (1 - 0.15 * a)
            if a > 0.94 and abs(b - 0.25) > 0.18 or not top <= b <= low:
                return None
            if b - top < 0.06 or low - b < 0.045:
                return (*gold[:3], 235)
            vein = min(abs(b - (top + (low - top) * k)) for k in (0.34, 0.64)) < 0.025 or abs((a * long_ + b * wide * 0.8) % 4 - 2) < 0.12
            return (*shade(gold, 1.1)[:3], 170) if vein else (*wing_[:3], 70)
        return paint
    return {"chest": [Box("fore", 0, -4, -0.25, 17, 8, 0.5, clear(0.46, 17, 8)), Box("hind", 0, -2, -0.25, 11, 6, 0.5, clear(0.42, 11, 6))]}


def scout_drone():
    """The little spider that leaves the emblem: a flat body, two eyes, four rotors on its legs."""
    red, blue, line = colours("spider_man", "red", "blue", "line")
    black, grey = hexc("#17181E"), hexc("#565B66")
    shell = panel(red, top=[("poly", black, [(1.5, 0.8), (2.5, 0.8), (2.9, 3), (2, 4.4), (1.1, 3)])], front=[("disc", CYAN, 1, 0.75, 0.42), ("disc", CYAN, 3, 0.75, 0.42)], sides=[("line", line, 0, 0.8, 5, 0.8, 0.12)])

    @fine
    def rotor(face, x, y, w, h):
        if face not in ("top", "bottom"):
            return None
        r = math.hypot(x + 0.5 - w / 2, y + 0.5 - h / 2) / (w / 2)
        return black if 0.82 < r <= 1 or r < 0.2 else (*grey[:3], 90) if r <= 1 else None
    return {"chest": [Box("body", -2, -0.75, -2.5, 4, 1.5, 5, shell), Box("body", -1.5, -1.25, -1.5, 3, 0.5, 3, panel(black)),
                      *pair("body", -4.4, -0.4, -2.6, 3, 0.5, 0.5, panel(grey), rot=(0, -28, 0)), *pair("body", -4.4, -0.4, 2.1, 3, 0.5, 0.5, panel(grey), rot=(0, 28, 0)),
                      *(Box("body", x, -0.95, z, 3, 0.5, 3, rotor) for x in (-6.2, 3.2) for z in (-4.8, 1.8))]}


LIMBS = {"web_wings": web_wings, "iron_spider_legs": iron_spider_legs, "wasp_wings": wasp_wings, "scout_drone": scout_drone, "mark85_fins": mark85_fins, "mark85_blade": mark85_blade, "war_machine_gun": war_machine_gun}


SUITS = {"prototype_rig": prototype_rig, "mark1": mark1, "mark2": mark2, "mark3": mark3,
         "mark4": mark4, "mark5": mark5, "mark6": mark6, "mark7": mark7,
         "mark8": mark8, "mark9": mark9, "mark10": mark10,
         "mark42": mark42, "mark43": mark43, "mark46": mark46, "mark47": mark47, "mark50": mark50, "mark44": mark44, "cloak_of_levitation": cloak,
         "captain_america": captain_america, "asgardian": asgardian, "mystic_robes": mystic_robes, "shield_suit": shield_suit,
         "black_panther": black_panther, "spider_man": spider_man, "ant_man": ant_man,
         "mark39": mark39, "space_suit": space_suit, "space_mask": space_mask, "smart_glasses": smart_glasses, "loki": loki, "scarlet_witch": scarlet_witch, "cosmic": cosmic,
         "hulk": hulk}
TOOLS = {**nano_tools(), **nano_thrusters("mark50"), **nano_thrusters("mark85")}
SUITS.update({name: (lambda boxes=boxes: {"chest": boxes}) for name, boxes in TOOLS.items()})
BODIES = {"hulk", "hela", *TOOLS, *LIMBS}   # no item for these; gen_hela.py draws the icon of the headdress
SUITS.update(LIMBS, hela=hela, mark45=mark45, mark85=mark85, iron_spider=iron_spider, wasp=wasp, war_machine=war_machine)
PIECES = {"head": "helmet", "chest": "chestplate", "legs": "leggings", "feet": "boots"}
PIVOTS = {"head": [(0, 0, 1)], "body": [(0, 0, 1)], "arm": [(-5, 2, 1), (5, 2, -1)], "leg": [(-1.9, 12, 1), (1.9, 12, -1)]}
# Limbs that move by themselves; only the previews place them.
PIVOTS.update(wing=[(-5, 2, 1), (5, 2, -1)], thigh=[(-6, 0, 1)], blade=[(0, 0, 1)], fore=[(1, 2, 1), (-1, 2, -1)], hind=[(1, 6, 1), (-1, 6, -1)], fin=[(-2, 1.5, 1), (2, 1.5, -1)], emitter=[(-5, 2, 1)], halo=[(-5, 2, 1)], breech=[(-5.6, -5.2, 1)], barrels=[(-5.6, -5.2, 1)], pod=[(0, 0, 1)], core=[(-5, 2, 1)])


def item_icon(boxes, size=32, keep=lambda side, y: True):
    """Inventory icon: the piece itself seen from the front (orthographic, nearest face wins), with a dark outline."""
    spots = []              # x, y, depth, colours: one per box and side
    step = 1 / (PX * SCALE)
    for b in boxes:
        x, y, z = b.pos
        front = b.tex["front"]
        for px, py, side in PIVOTS[b.part]:
            rows = np.array([keep(side, y + j * step) for j in range(front.shape[0])])
            art = np.where(rows[:, None, None], front, 0)
            art[(art == REACTOR_OFF).all(-1)] = ARC
            if side < 0:
                art = art[:, ::-1]
            if art[..., 3].any():
                spots.append((px + (x if side > 0 else -(x + b.size[0])), py + y, z - b.grow[2], art))
    lit = [(x + np.flatnonzero(a[..., 3].any(0)) * step, y + np.flatnonzero(a[..., 3].any(1)) * step) for x, y, _, a in spots]
    x0, x1 = min(c.min() for c, _ in lit), max(c.max() for c, _ in lit) + step
    y0, y1 = min(r.min() for _, r in lit), max(r.max() for _, r in lit) + step
    big = size * 8
    scale = (size - 2) * 8 / max(x1 - x0, y1 - y0)
    ox, oy = (big - (x1 - x0) * scale) / 2, (big - (y1 - y0) * scale) / 2
    img, depth = np.zeros((big, big, 4)), np.full((big, big), 1e9)
    at_x, at_y = (np.arange(big) + 0.5 - ox) / scale + x0, (np.arange(big) + 0.5 - oy) / scale + y0
    for x, y, z, art in spots:
        i, j = np.floor((at_x - x) / step).astype(int), np.floor((at_y - y) / step).astype(int)
        us, vs = np.flatnonzero((i >= 0) & (i < art.shape[1])), np.flatnonzero((j >= 0) & (j < art.shape[0]))
        if not len(us) or not len(vs):
            continue
        here = np.ix_(vs, us)
        c = art[np.ix_(j[vs], i[us])]
        take = (c[..., 3] > 0) & (z < depth[here])
        img[here] = np.where(take[..., None], c, img[here])
        depth[here] = np.where(take, z, depth[here])
    small = np.asarray(Image.fromarray(img.astype("uint8")).resize((size, size), Image.Resampling.BOX)).astype(int)
    solid = small[..., 3] > 127

    def pixel(x, y):
        if solid[y, x]:
            return (*(int(v) for v in small[y, x, :3]), 255)
        near_ = any(0 <= x + i < size and 0 <= y + j < size and solid[y + j, x + i] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        return (20, 20, 24, 255) if near_ else CLEAR
    return pixel


def turned(boxes):
    """The same boxes seen from behind, for the icon of what is worn on the back."""
    out = []
    for b in boxes:
        (x, y, z), (w, h, d) = b.pos, b.size
        other = Box(b.part, -x - w, y, -z - d, w, h, d, b.paint, b.grow)
        other.tex = {"front": b.tex["back"]}
        out.append(other)
    return out


def pack(boxes):
    """Shelf packing at whole units (vanilla texOffs takes ints)."""
    x = y = shelf = 0
    for b in sorted(boxes, key=lambda b: -(b.size[1] + b.size[2])):
        w, h, d = b.size
        bw, bh = math.ceil(2 * (w + d)), math.ceil(h + d)
        if x + bw > ATLAS_W:
            x, y, shelf = 0, y + shelf, 0
        b.uv = (x, y)
        x, shelf = x + bw, max(shelf, bh)
    height = 1
    while height < y + shelf:
        height *= 2
    return height


def nanites(name, boxes, height, tex):
    """Mask of the dissolve (opacity = when a pixel is reached) and the swarm that runs ahead of the metal."""
    origin = (0, 3.5, -3) if name in ("mark50", "mark85", "iron_spider") else (-6, 7, 0)
    spots, far = {}, 0
    for b in boxes:
        (px0, py0, side), (x0, y0, z0), (w, h, d) = PIVOTS[b.part][0], b.pos, b.size
        for face, rect in b.faces().items():
            u, v, fw, fh = (int(c * PX) for c in rect)
            for j in range(fh):
                for i in range(fw):
                    a, c = (i + 0.5) / PX, (j + 0.5) / PX
                    x, y, z = {"front": (x0 + a, y0 + c, z0), "back": (x0 + w - a, y0 + c, z0 + d), "right": (x0, y0 + c, z0 + d - a),
                               "left": (x0 + w, y0 + c, z0 + a), "top": (x0 + a, y0, z0 + d - c), "bottom": (x0 + a, y0 + h, z0 + c)}[face]
                    # Feet are further than the head: both are reached last.
                    down = y + py0 - origin[1]
                    dist = math.sqrt((x + px0 - origin[0]) ** 2 + (down * (1.0 if down > 0 else 1.55)) ** 2 + (0.6 * (z - origin[2])) ** 2)
                    spots[u + b.uv[0] * PX + i, v + b.uv[1] * PX + j] = dist
                    far = max(far, dist)

    def mask(x, y):
        t = spots.get((x, y))
        if t is None:
            return CLEAR
        cell = noise(x // 2, (y + x // 2 % 2) // 2, 98)
        return (255, 255, 255, max(2, min(250, round(18 + 218 * t / far + 14 * cell))))

    def swarm(x, y):
        if (x, y) not in spots:
            return CLEAR
        n = noise(x // 2, (y + x // 2 % 2) // 2, 99)
        return (190, 248, 255, 255) if n > 0.55 else (225, 160, 60, 255) if n > 0.2 else (70, 14, 20, 255) if n > -0.4 else (36, 38, 44, 255)

    write_png(tex / f"{name}_mask.png", ATLAS_W * PX, height * PX, mask)
    write_png(tex / f"{name}_swarm.png", ATLAS_W * PX, height * PX, swarm)


def patches(a, b, cell, seed):
    """Noise in [-1, 1] without edges: spots about that many units wide."""
    x, y = np.asarray(a) / cell, np.asarray(b) / cell
    x0, y0 = np.floor(x).astype(int), np.floor(y).astype(int)
    u, v = (t * t * (3 - 2 * t) for t in (x - x0, y - y0))
    corner = lambda i, j: np.vectorize(lambda x, y: noise(int(x), int(y), seed))(x0 + i, y0 + j)
    return (corner(0, 0) * (1 - u) + corner(1, 0) * u) * (1 - v) + (corner(0, 1) * (1 - u) + corner(1, 1) * u) * v


# Where the holes of the nanites open, on the surface of each limb, and how big that one is next to the others. A left limb has its own,
# given as if it were the right one: it is that one mirrored.
OPENS = {
    "head": [(2.2, -8, 1.4, 1.1), (-4, -4.4, 1.6, 1.2), (1.2, -3.6, 4, 1.3), (4, -5.6, 1.8, 0.8), (3.6, -1.2, -4, 0.7), (-2.6, -7.6, -1.6, 0.6)],
    "body": [(-2.4, 8.9, -2, 1.2), (3.9, 2, -1.4, 0.8), (2.9, 7.6, -2, 0.9), (1.6, 3.2, 2, 1.3), (-2.3, 8.4, 2, 1.1), (-4, 2.6, 1.2, 0.7)],
    "arm": [(-3, 0.6, -1.2, 1.1), (-0.6, 2.4, 2, 1), (-3, 6.4, 0.8, 1.2), (0.2, 5.2, -2, 0.8), (-1.6, 9, -2, 0.6)],
    "left arm": [(-1.2, 2.2, -2, 1.1), (-3, 1.4, 1.4, 0.8), (-0.8, 6, 2, 1.1), (-3, 7.6, -1.2, 1.1), (0.6, 8.6, -1.6, 0.6)],
    "leg": [(-0.9, 2.4, -2, 1.2), (-2, 5, 1.4, 0.8), (0.6, 2.6, 2, 1), (-0.5, 8.7, -2, 1), (-1.2, 9.4, 2, 0.9)],
    "left leg": [(-2, 2.2, 0.4, 1.1), (0.1, 4.8, -2, 1), (0.4, 4.2, 2, 0.9), (-1.5, 9.3, -1.6, 0.9), (0.4, 8.6, 2, 0.8)],
}
LIMBS = {"head": ((-4, -8, -4), (8, 8, 8)), "body": ((-4, 0, -2), (8, 12, 4)), "arm": ((-3, -2, -2), (4, 12, 4)), "leg": ((-2, 0, -2), (4, 12, 4))}
SIDED = ("arm", "leg")


def is_limb(b):
    """The limb itself, not a plate over it."""
    return (tuple(b.pos), tuple(b.size)) == LIMBS[b.part]


def both_sides(slots):
    """Every box, then those of the left limbs."""
    all_ = [(slot, b) for slot, boxes in slots.items() for b in boxes]
    return [(slot, b, False) for slot, b in all_] + [(slot, b, True) for slot, b in all_ if b.part in SIDED]


def texels(b):
    """Face -> where the middle of each of its texels is on the limb, 4 per unit."""
    size, res, out = np.array(b.size, float), PX * SCALE, {}
    for face, (_, _, fw, fh) in b.faces().items():
        rows, cols = int(fh * res), int(fw * res)
        v, u = np.meshgrid((np.arange(rows) + 0.5) / max(rows, 1), (np.arange(cols) + 0.5) / max(cols, 1), indexing="ij")
        zero, one = np.zeros_like(u), np.ones_like(u)
        at = {"front": (u, v, zero), "back": (1 - u, v, one), "right": (zero, v, 1 - u), "left": (one, v, u), "top": (u, zero, 1 - v), "bottom": (u, one, 1 - v)}[face]
        p = (np.stack(at, -1) - 0.5) * (size + 2 * np.array(b.grow))
        for angle, (i, j) in zip(b.rot or (), ((1, 2), (2, 0), (0, 1))):    # around x, then y, then z, as the game does
            c, d = math.cos(math.radians(angle)), math.sin(math.radians(angle))
            p[..., i], p[..., j] = p[..., i] * c - p[..., j] * d, p[..., i] * d + p[..., j] * c
        out[face] = p + np.array(b.pos) + size / 2
    return out


def opens(part, slot, points, left=False):
    """How late a hole gets there, 0 in the middle of one: that of the limb itself under a plate, which goes with what it stands on. Also
    how far out it is: the further, the sooner it goes, and nothing is left hanging over the edge of a hole."""
    low, size = (np.array(v, float) for v in LIMBS[part])
    on = np.clip(points, low, low + size)
    depth = np.stack([on - low, low + size - on], -1).reshape(*on.shape[:-1], 6)    # x, x', y, y', z, z'
    inner = depth.min(-1) > 0
    side = depth.argmin(-1)
    for i in range(6):
        on[..., i // 2] = np.where(inner & (side == i), (low + size * (i % 2))[i // 2], on[..., i // 2])
    # Between the nearest two: rounded, and there is always some metal left between them.
    far = np.sort([np.linalg.norm(on - np.array(c[:3]), axis=-1) / c[3] for c in OPENS["left " * (left and part in SIDED) + part]], axis=0)
    out = np.clip(np.linalg.norm(points - on, axis=-1) - 0.5, 0, 1.6)   # what covers the limb itself is about that thick
    key = far[0] / far[1] * (1 - 0.4 * out) + 0.07 * patches(on[..., 0] + on[..., 2], on[..., 1] - on[..., 2] * 0.5, 1.5, 7)
    if part == "body" and slot == "chest":
        key += 1.4 * np.clip(1.25 - np.linalg.norm((on - (0, 3.5, -2)) * (1, 1, 1.6), axis=-1) / 3.2, 0, 1)
    if part == "head":
        key += 0.7 * np.clip(1.2 - np.linalg.norm((on - (0, -3.8, -4)) * (0.8, 1, 1), axis=-1) / 4.6, 0, 1)
    return key, out


def late(boxes, slot, left=False):
    """For each of those boxes, face -> how late a hole gets to each of its texels. A plate that stands out is only cut at first: once almost
    half of what it stands on is gone, so is the rest of it. Those of a limb that rest on each other, like a shoulder, go together."""
    keys, ends = [], []
    for b in boxes:
        faces = {face: opens(b.part, slot, at, left) for face, at in texels(b).items()}
        keys.append({face: key for face, (key, _) in faces.items()})
        stands = not is_limb(b) and max(far.max() for _, far in faces.values() if far.size) > 0.25
        ends.append(np.quantile(np.concatenate([key.ravel() for key in keys[-1].values()]), 0.45) if stands else 9)

    def touch(b, c):
        return b.part == c.part and b.part in SIDED and all(p < q + e and q < p + d for p, d, q, e in zip(b.pos, b.size, c.pos, c.size))
    for _ in boxes:
        ends = [end if end == 9 else min(other for c, other in zip(boxes, ends) if c is b or touch(b, c)) for b, end in zip(boxes, ends)]
    return [{face: np.where(key > end, end + 0.1 * (key - end), key) for face, key in faces.items()} for faces, end in zip(keys, ends)]


def holes(slots, height, path):
    """Second mask of the nanites: opacity = share of the limb that has to be covered for this pixel to be, so that one covered at 40 %
    shows 40 % of its surface. A few round holes, that always open at the same places and close the way they came. The same picture
    says where what is under the metal ends. In _rim the metal goes one pixel further: that pixel is the dark edge of the holes.
    Both are twice as high as the suit: the lower half is for the left limbs."""
    of, kept = {}, {}
    for left in (False, True):
        for slot, boxes in slots.items():
            of.update({(id(b), left): keys for b, keys in zip(boxes, late(boxes, slot, left))})
    for slot, b, left in both_sides(slots):
        keys = of[id(b), left]
        if is_limb(b):      # as much of it as can be seen
            kept.setdefault((b.part, slot == "chest", left), []).extend(keys[f][b.tex[f][..., 3] > 0] for f in ("front", "back", "right", "left"))
    shares = {limb: np.sort(np.concatenate(keys)) for limb, keys in kept.items()}
    mask = np.zeros((2 * height * PX * SCALE, ATLAS_W * PX * SCALE), int)
    rim = mask.copy()
    for slot, b, left in both_sides(slots):
        sample = shares[b.part, slot == "chest", left]
        for face, area in b.faces().items():
            key = of[id(b), left][face]
            rank = 1 - np.searchsorted(sample, key) / len(sample)
            rank = np.where(b.tex[face][..., 3] > 0, 2 + np.round(248 * rank).astype(int), 255)
            if not rank.size:
                continue
            around = np.pad(rank, 1, mode="edge")
            edge = np.min([around[1:-1, 1:-1], around[:-2, 1:-1], around[2:, 1:-1], around[1:-1, :-2], around[1:-1, 2:]], 0)
            u, v = (int((area[k] + b.uv[k] + k * left * height) * PX * SCALE) for k in (0, 1))
            mask[v:v + rank.shape[0], u:u + rank.shape[1]] = rank
            rim[v:v + rank.shape[0], u:u + rank.shape[1]] = np.where(rank == 255, 255, edge)
    for picture, to in ((mask, path), (rim, path.with_name(path.name.replace("_holes", "_rim")))):
        rows = picture.tolist()
        write_png(to, mask.shape[1], mask.shape[0], lambda x, y: (255, 255, 255, rows[y][x]) if rows[y][x] else CLEAR)


GRAPHITE, CHIP = hexc("#1E2229"), hexc("#0D0F13")
# Tracks that carry nothing, their pads, and what runs in the others.
CIRCUITS = {"mark50": (hexc("#4C5B69"), hexc("#93A4B3"), [CYAN]), "mark85": (hexc("#6E5836"), hexc("#B79A62"), [hexc("#FFC861"), hexc("#FFC861"), CYAN])}


def board(name, w, h, seed):
    """Fine tracks at right angles between chips and pads, one texel wide and two apart. Returns the colours, and which of them are lit."""
    track, pad, lit = CIRCUITS[name]
    rng = np.random.RandomState(seed)
    art, shines = np.full((h, w, 4), GRAPHITE, float), np.zeros((h, w), bool)
    cols, rows = (w - 1) // 3, (h - 1) // 3
    if cols < 1 or rows < 1:
        return art, shines
    at = lambda n: 1 + 3 * n
    used, starts = np.zeros((rows, cols), bool), []
    for _ in range(max(1, cols * rows // 45)):
        cw, ch = rng.randint(2, 4), rng.randint(2, 4)
        if cw + 2 > cols or ch + 2 > rows:
            continue
        c, r = rng.randint(1, cols - cw), rng.randint(1, rows - ch)
        if used[r - 1:r + ch + 1, c - 1:c + cw + 1].any():
            continue
        used[r:r + ch, c:c + cw] = True
        x0, y0, x1, y1 = at(c) - 1, at(r) - 1, at(c + cw - 1) + 2, at(r + ch - 1) + 2
        art[y0:y1, x0:x1] = CHIP
        art[y0 + 1, x0 + 1] = pad
        starts += [(r + k, c + s, 0, d) for k in range(ch) for s, d in ((-1, -1), (cw, 1))] + [(r + s, c + k, d, 0) for k in range(cw) for s, d in ((-1, -1), (ch, 1))]
    order = [(r, c, 0, 0) for r in range(rows) for c in range(cols)]
    rng.shuffle(order)
    rng.shuffle(starts)
    count = 0
    for r, c, dr, dc in [*starts, *order]:
        if used[r, c]:
            continue
        leg = bool(dr or dc)
        way = [(r, c)]
        used[r, c] = True
        if not leg:
            dr, dc = [(1, 0), (-1, 0), (1, 0), (-1, 0), (0, 1), (0, -1)][rng.randint(6)]
        length, straight = rng.randint(4, 14), 0
        while len(way) < length:
            ahead = [(dr, dc)] if straight < 2 or rng.rand() < 0.72 else []
            turns = [(dc, dr), (-dc, -dr)]
            rng.shuffle(turns)
            for a, b in [*ahead, *turns]:
                r2, c2 = way[-1][0] + a, way[-1][1] + b
                if 0 <= r2 < rows and 0 <= c2 < cols and not used[r2, c2]:
                    straight = straight + 1 if (a, b) == (dr, dc) else 0
                    (dr, dc) = a, b
                    used[r2, c2] = True
                    way.append((r2, c2))
                    break
            else:
                break
        if len(way) < 3:
            art[at(r), at(c)] = track
            continue
        count += 1
        glows = count % 3 == 1
        colour = lit[count // 3 % len(lit)] if glows else track
        for (r1, c1), (r2, c2) in zip(way, way[1:]):
            y0, y1, x0, x1 = at(min(r1, r2)), at(max(r1, r2)) + 1, at(min(c1, c2)), at(max(c1, c2)) + 1
            art[y0:y1, x0:x1] = colour
            shines[y0:y1, x0:x1] |= glows
        for r1, c1 in way[-1:] if leg else (way[0], way[-1]):
            art[at(r1):at(r1) + 2, at(c1):at(c1) + 2] = colour if glows else pad
            shines[at(r1):at(r1) + 2, at(c1):at(c1) + 2] |= glows
    return art, shines


def circuits(name, slots, height, path):
    """What is under the nanites, seen through their holes before the body is: on the limbs only, flat, where their metal is."""
    res = PX * SCALE
    art, lit = np.zeros((2 * height * res, ATLAS_W * res, 4)), np.zeros((2 * height * res, ATLAS_W * res), bool)
    for slot, b, left in both_sides(slots):
        for i, (face, area) in enumerate(b.faces().items() if is_limb(b) else ()):
            w, h, u, v = int(area[2] * res), int(area[3] * res), int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1] + left * height) * res)
            drawn, shines = board(name, w, h, 1000 * list(CIRCUITS).index(name) + 500 * left + 100 * list(slots).index(slot) + 10 * list(LIMBS).index(b.part) + i)
            there = b.tex[face][..., 3] > 0
            art[v:v + h, u:u + w] = np.where(there[..., None], drawn, 0)
            lit[v:v + h, u:u + w] = there & shines
    rows, shine = art.astype(int).tolist(), lit.tolist()
    write_png(path, art.shape[1], art.shape[0], lambda x, y: tuple(rows[y][x]))
    write_png(path.with_name(path.name.replace("_circuits", "_circuits_lit")), art.shape[1], art.shape[0], lambda x, y: tuple(rows[y][x]) if shine[y][x] else CLEAR)


def paint_boxes(name, boxes):
    """Fills b.tex: face -> pixels, 4 per unit."""
    for b in boxes:
        b.tex = {}
        hd = getattr(b.paint, "fine", False)
        shiny = name.startswith(METAL) or getattr(b.paint, "metal", False)
        for face, area in b.faces().items():
            w, h = (int(c * (PX * SCALE if hd else PX)) for c in area[2:])
            art = np.array([[b.paint(face, x, y, w, h) or CLEAR for x in range(w)] for y in range(h)], float).reshape(h, w, 4)
            b.tex[face] = np.round(art) if getattr(b.paint, "raw", False) else finish(art, face, shiny, [*GLOWING, *GLOWS_AS, REACTOR_OFF], hd)


def hexagon_light(x, y):
    """The light of the Mark 45: six sides, flat above and below."""
    u, v = abs(x - 15.5), abs(y - 15.5)
    d = 13.5 - max(v, u * 0.866 + v * 0.5)
    if d < 0:
        return CLEAR
    return (200, 240, 255, 210) if d < 2 else (120, 200, 230, 130) if d < 4 else (255, 255, 255, 255)


def pentagon_light(x, y):
    """The light of the Mark 85: 4.2 units of its breastplate."""
    u, v = (x + 0.5) / 32 * 4.2 + 0.4, (y + 0.5) / 32 * 4.2 + 0.8
    if not within(pentagon(0.86), u, v):
        return CLEAR
    return (200, 240, 255, 210) if not within(pentagon(0.74), u, v) else (120, 200, 230, 130) if not within(pentagon(0.6), u, v) else (255, 255, 255, 255)


def main():
    for name, build in SUITS.items():
        if len(sys.argv) > 1 and name not in sys.argv[1:]:
            continue
        slots = build()
        boxes = [b for bs in slots.values() for b in bs]
        height = pack(boxes)
        res = PX * SCALE
        width, tall = ATLAS_W * res, height * res
        px = [[CLEAR] * width for _ in range(tall)]
        paint_boxes(name, boxes)
        for b in boxes:
            for face, area in b.faces().items():
                u, v = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res)
                for y, row in enumerate(b.tex[face].astype(int).tolist()):
                    px[v + y][u:u + len(row)] = [tuple(c) for c in row]
        tex = ASSETS / "textures" / "entity" / "suit"
        write_png(tex / f"{name}.png", width, tall, lambda x, y: px[y][x])
        write_png(tex / f"{name}_emissive.png", width, tall,
                  lambda x, y: px[y][x] if px[y][x] in GLOWING else GLOWS_AS.get(px[y][x], CLEAR))
        if name in ("mark50", "mark85", "iron_spider") or name in TOOLS:
            nanites(name, boxes, height, tex)
        if name in ("mark50", "mark85"):
            holes(slots, height, tex / f"{name}_holes.png")
            circuits(name, slots, height, tex / f"{name}_circuits.png")
        model = {"texture_size": [ATLAS_W, height], "slots": {}}
        for slot, bs in slots.items():
            parts = model["slots"].setdefault(slot, {})
            for b in bs:
                parts.setdefault(b.part, []).append(b.to_json())
        for slot, bs in ({} if name in BODIES else slots).items():
            write_png(ASSETS / "textures" / "item" / f"{name}_{PIECES[slot]}.png", 32, 32, item_icon(turned(bs) if name == "cloak_of_levitation" else bs))
        if name in ("mark42", "mark50", "mark85"):    # come apart, see SuitParts: the wrist is 4 units below the shoulder
            arms = [b for b in slots["chest"] if b.part == "arm"]
            icons = {"torso": ([b for b in slots["chest"] if b.part == "body"], lambda side, y: True)}
            for which, side in (("right", 1), ("left", -1)):
                icons[which + "_arm"] = (arms, lambda s, y, side=side: s == side and y < 4)
                icons[which + "_glove"] = (arms, lambda s, y, side=side: s == side and y >= 4)
            for part, (bs, keep) in icons.items():
                write_png(ASSETS / "textures" / "item" / f"{name}_{part}.png", 32, 32, item_icon(bs, keep=keep))
        path = ASSETS / "suit_models" / f"{name}.json"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(model, indent=1) + "\n", encoding="utf-8", newline="\n")
        if name == "mark45":
            write_png(ASSETS / "textures" / "entity" / "p1_arc_reactor_hexagon_emissive.png", 32, 32, hexagon_light)
        if name == "mark85":
            write_png(ASSETS / "textures" / "entity" / "p1_arc_reactor_pentagon_emissive.png", 32, 32, pentagon_light)
        print(name, len(boxes), "boxes, atlas", width, "x", tall)


if __name__ == "__main__":
    main()
