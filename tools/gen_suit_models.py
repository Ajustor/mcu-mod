"""3D suit models: geometry AND texture of the worn armour, from one description.

Each suit is a list of boxes attached to the vanilla humanoid parts (right limbs only: left ones are mirrored).
Outputs, per suit:
    assets/mcu/suit_models/<suit>.json                 boxes by slot and part, read by client SuitModelLoader
    assets/mcu/textures/entity/suit/<suit>.png         packed texture, 4 texels per model unit (see suit_finish.py)
    assets/mcu/textures/entity/suit/<suit>_emissive.png  what glows in the dark (eyes, repulsors)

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
GLOWING = {EYE, ARC, CYAN, EYE_RED}  # exact colours copied to the emissive texture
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
    marks = {}
    for name, shapes in faces.items():
        for face in SIDES.get(name.removesuffix("_m"), (name.removesuffix("_m"),)):
            marks.setdefault(face, []).extend((name.endswith("_m"), s) for s in shapes)
    under = shade(colour, 0.6)

    @fine
    def paint(face, x, y, w, h):
        if face == "bottom" and face not in marks:
            return under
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
        return colour
    paint.metal = True
    return paint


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
    }


def cloak():
    """Cloak of Levitation: high collar, two clasps, long flared back with a gold woven hem."""
    p = PAL["cloak_of_levitation"]
    cloth, lining, trim = (hexc(p[k]) for k in ("cloth", "lining", "trim"))

    def panel(face, x, y, w, h):
        if face == "front":
            return shade(lining, 1.0 + 0.08 * noise(x, y, 31))
        fold = 1 + 0.12 * math.sin(x * 1.1) + 0.05 * noise(x, y, 32)
        if w > 4 and h > 8 and (y >= h - 3 or x in (0, w - 1)):
            return shade(trim, 1.1 if (x + y) % 3 else 0.7)
        if w > 4 and h > 30 and y > h - 14 and abs(x - w / 2 + 0.5) + abs(y - h + 8) in (3.5, 4.5):
            return trim
        return shade(cloth, fold)

    def collar(face, x, y, w, h):
        return trim if y == 0 or face == "top" else shade(cloth, 1.05 + 0.08 * noise(x, y, 33))

    def clasp(face, x, y, w, h):
        return shade(trim, 1.25 if x + y < 2 else 0.9)

    return {"chest": [
        Box("body", -5, 0.2, 3.4, 10, 21, 0.5, panel, rot=(9, 0, 0)),
        Box("body", -5.4, -0.6, -2.6, 3.5, 1, 6, collar), Box("body", 1.9, -0.6, -2.6, 3.5, 1, 6, collar),
        Box("body", -5.2, -3.6, -0.5, 1, 4, 4, collar, rot=(0, 0, -14)), Box("body", 4.2, -3.6, -0.5, 1, 4, 4, collar, rot=(0, 0, 14)),
        Box("body", -4.5, -3.2, 2.9, 9, 4, 1, collar, rot=(-10, 0, 0)),
        Box("body", -4.6, 0.2, -3.0, 2, 6, 0.5, collar, rot=(0, 0, 6)), Box("body", 2.6, 0.2, -3.0, 2, 6, 0.5, collar, rot=(0, 0, -6)),
        Box("body", -3.6, 0.6, -3.4, 1.5, 1.5, 0.5, clasp), Box("body", 2.1, 0.6, -3.4, 1.5, 1.5, 0.5, clasp),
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


def captain_america():
    """Cowl with the A and the wings, star on the chest, striped waist, red gloves and boots, pouches on the belt."""
    p = PAL["captain_suit"]
    blue, red, white, leather = (hexc(p[k]) for k in ("blue", "red", "white", "leather"))
    b, r, w_, l = cloth(blue, 71), cloth(red, 72), cloth(white, 73, 0.04), cloth(leather, 74)
    dark = shade(blue, 0.62)

    def scales(face, x, y, w, h):
        return shade(b(face, x, y, w, h), 0.8 if y % 3 == 2 or (x + (y // 3) * 2) % 4 == 0 else 1.05)

    def cowl(face, x, y, w, h):
        if face == "bottom":
            return None
        if face == "front":
            m = min(x, w - 1 - x)
            if y >= 11 and m >= 2 or 8 <= y <= 9 and 2 <= m <= 5:
                return None                                                 # jaw, eyes
            if 7 <= y <= 10 and 1 <= m <= 6:
                return dark
            if 1 <= y <= 6 and (7 - m == (0, 1, 1, 2, 2, 3)[y - 1] or y == 4 and m >= 5):
                return white                                                # the A
        if face in ("right", "left"):
            ahead = w - 1 - x if face == "right" else x                     # distance to the front edge
            if y >= 13 and ahead > 6 or y >= 11 and ahead <= 1:
                return dark
        return b(face, x, y, w, h)

    def wing(face, x, y, w, h):
        return shade(white, 0.7) if face in ("right", "left") and y % 2 else white

    head = [
        Box("head", -4, -8, -4, 8, 8, 8, cowl, grow=0.6),
        Box("head", -5.0, -6.4, -2.5, 0.5, 1, 4.5, wing, rot=(14, 0, 0)), Box("head", 4.5, -6.4, -2.5, 0.5, 1, 4.5, wing, rot=(14, 0, 0)),
        Box("head", -5.0, -5.2, -2.5, 0.5, 1, 3, wing, rot=(14, 0, 0)), Box("head", 4.5, -5.2, -2.5, 0.5, 1, 3, wing, rot=(14, 0, 0)),
    ]

    def torso(face, x, y, w, h):
        if face == "bottom":
            return dark
        if y >= 14 and face != "top":
            return r(face, x, y, w, h) if (x // 2) % 2 else w_(face, x, y, w, h)
        return scales(face, x, y, w, h)

    @fine
    def starred(face, x, y, w, h):
        if face in ("front", "back"):
            if in_star(x - 15.5, y - 14.5, 11.6):
                return white
            if in_star(x - 15.5, y - 14.5, 14.2):
                return dark
        return coarse(torso, face, x, y, w, h)

    def sleeve(face, x, y, w, h):
        if face == "bottom" or y >= 14 and face != "top":
            return r(face, x, y, w, h)
        if face != "top" and 9 <= y <= 13:
            return white if y in (10, 12) else red if y == 11 else dark
        return scales(face, x, y, w, h)

    def hips(face, x, y, w, h):
        return None if y < 20 or face == "top" else b(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return dark if face in ("top", "bottom") or y == 12 else b(face, x, y, w, h)

    def boot(face, x, y, w, h):
        return None if face == "top" or y < 13 and face != "bottom" else shade(leather, 0.4) if face == "bottom" or y >= 23 else r(face, x, y, w, h)

    chest, arms, legs, boots = full_body(starred, sleeve, leg, boot, hips)
    chest += [
        Box("body", -4.4, -0.3, -2.7, 2, 1, 5.5, b), Box("body", 2.4, -0.3, -2.7, 2, 1, 5.5, b),
        Box("body", -4.2, 0.6, -2.8, 1, 6.5, 0.5, l, rot=(0, 0, -7)), Box("body", 3.2, 0.6, -2.8, 1, 6.5, 0.5, l, rot=(0, 0, 7)),   # shield harness
        Box("body", -4.2, 0.6, 2.4, 1, 6.5, 0.5, l, rot=(0, 0, -24)), Box("body", 3.2, 0.6, 2.4, 1, 6.5, 0.5, l, rot=(0, 0, 24)),
    ]
    arms += [Box("arm", -3.9, -2.9, -2.5, 4.5, 2.5, 5, scales, rot=(0, 0, -6)),
             Box("arm", -3.5, 4.7, -2.5, 5, 1.5, 5, r, grow=0.15), Box("arm", -3.3, 7.4, -2.5, 4.5, 0.5, 5, l, grow=0.1)]
    legs += [Box("body", -4.5, 9.8, -2.5, 9, 1.5, 5, l), Box("body", -1, 9.6, -3, 2, 2, 0.5, plate(hexc(p["white"]), 75))]
    legs += [Box("body", x, 10, -3.1, 1.5, 2, 1, l) for x in (-4.2, -2.6, 1.1, 2.7)]
    legs += [Box("leg", -1.5, 4.9, -2.8, 3, 2, 1, b)]
    boots += [Box("leg", -2.5, 6, -2.5, 5, 1.5, 5, r, grow=0.2), Box("leg", -2.4, 8.6, -2.6, 5, 0.5, 5, l, grow=0.1), Box("leg", -2, 10.2, -3.3, 4, 2, 1.5, r, grow=(0.3, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def asgardian():
    """Thor in 2011: winged helmet, six discs on black leather, mail sleeves, vambraces, and the long red cape."""
    p = PAL["asgardian"]
    leather, silver, mail, cape, gold = (hexc(p[k]) for k in ("leather", "silver", "mail", "cape", "gold"))
    l, s, g, c = cloth(leather, 81), plate(silver, 82), plate(gold, 83), cloth(cape, 84, 0.14)

    def helm(face, x, y, w, h):
        if face == "bottom":
            return None
        if face == "front":
            m = min(x, w - 1 - x)
            return s(face, x, y, w, h) if y <= 4 or m <= 1 or y <= 6 and m >= 7 else None
        if y == 6 and face != "top":
            return shade(gold, 0.95)
        return s(face, x, y, w, h)

    def feather(face, x, y, w, h):
        return shade(silver, 1.2 - 0.03 * y - (0.35 if x % 2 else 0)) if face in ("right", "left") else shade(silver, 0.8)

    head = [Box("head", -4, -8, -4, 8, 8, 8, helm, grow=0.62),
            Box("head", -1, -8.9, -5, 2, 3, 1, s), Box("head", -0.5, -9.2, -4.4, 1, 1, 8, g),
            Box("head", -4.9, -5, -4.9, 1.5, 5, 1.5, s), Box("head", 3.4, -5, -4.9, 1.5, 5, 1.5, s)]
    for side in (-1, 1):
        for i, (height, z) in enumerate(((6, -2.5), (5, -0.5), (3.5, 1.5))):
            x = -5.4 if side < 0 else 4.9
            head.append(Box("head", x, -5 - height, z, 0.5, height, 2, feather, rot=(-16 - 8 * i, 0, side * 7)))

    def torso(face, x, y, w, h):
        if face in ("top", "bottom"):
            return shade(leather, 0.9)
        m = min(x, w - 1 - x)
        base_ = l(face, x, y, w, h)
        if face == "front" and (m == 7 or m == 1 or y in (9, 17)):
            return shade(silver, 0.55)                                      # seams between the leather panels
        return shade(base_, 1.35) if (x + y) % 6 == 0 else base_

    def disc(face, x, y, w, h):
        if face != "front":
            return shade(silver, 0.6)
        d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return None if d > 3.2 else shade(silver, 1.25) if d > 2.4 or d < 1 else shade(silver, 0.62)

    def sleeve(face, x, y, w, h):
        if face == "bottom" or y >= 20 and face != "top":
            return shade(leather, 1.2)
        return shade(mail, (1.2 if (x + y) % 2 else 0.75) + 0.08 * noise(x, y, 85))

    def hips(face, x, y, w, h):
        return None if y < 18 or face == "top" else l(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return shade(l(face, x, y, w, h), 1.25 if x in (1, 6) else 1)

    def boot(face, x, y, w, h):
        return None if face == "top" or y < 12 and face != "bottom" else BLACK if face == "bottom" or y >= 23 else shade(l(face, x, y, w, h), 1.4)

    def drape(face, x, y, w, h):
        return shade(c(face, x, y, w, h), 0.7 if face == "front" else 1 + 0.16 * math.sin(x * 0.8))

    chest, arms, legs, boots = full_body(torso, sleeve, leg, boot, hips)
    chest += [Box("body", x, y, -2.9, 3, 3, 0.5, disc) for x in (-3.7, 0.7) for y in (0.5, 3.5, 6.5)]
    chest += [
        Box("body", -4.6, -0.7, -2.7, 3, 1.5, 5.5, s), Box("body", 1.6, -0.7, -2.7, 3, 1.5, 5.5, s),
        Box("body", -4.8, 0.2, 2.9, 9.5, 21.5, 0.5, drape, rot=(8, 0, 0)),
        Box("body", -5.2, -1, -1.5, 3, 1, 5, c), Box("body", 2.2, -1, -1.5, 3, 1, 5, c),
        Box("body", -4.4, 0, -3.2, 1.5, 1.5, 0.5, g), Box("body", 2.9, 0, -3.2, 1.5, 1.5, 0.5, g),
    ]
    arms += [Box("arm", -4, -3, -2.6, 4.5, 2, 5, s, rot=(0, 0, -7)), Box("arm", -3.9, -1.2, -2.4, 1, 2, 5, l, rot=(0, 0, -4)),
             Box("arm", -3.5, 4, -2.5, 5, 4.5, 5, l, grow=0.1), Box("arm", -3.9, 4.4, -1.5, 0.5, 3.5, 3, s),
             Box("arm", -3.5, 3.8, -2.5, 5, 0.5, 5, g, grow=0.2), Box("arm", -3.5, 8.3, -2.5, 5, 0.5, 5, g, grow=0.2)]
    legs += [Box("body", -4.5, 9.3, -2.5, 9, 1.5, 5, l), Box("body", -1.5, 9, -3.2, 3, 2.5, 1, s),
             Box("leg", -2.7, 0.6, -2.7, 4, 4, 1, l, rot=(-4, 0, 0)), Box("leg", -1.5, 4.8, -2.9, 3, 2, 1, s)]
    boots += [Box("leg", -2.5, 6, -2.5, 5, 1, 5, g, grow=0.15), Box("leg", -1.5, 7, -2.9, 3, 4, 1, s), Box("leg", -2, 10.4, -3.4, 4, 1.5, 1.5, l, grow=(0.3, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def mystic_robes():
    """Doctor Strange: crossed blue tunic, leather straps around the waist, wrapped forearms, split skirt over tall boots."""
    p = PAL["mystic_robes"]
    blue, inner, leather, wrap = (hexc(p[k]) for k in ("cloth", "inner", "leather", "wrap"))
    b, i_, l = cloth(blue, 91), cloth(inner, 92), cloth(leather, 93)

    def torso(face, x, y, w, h):
        if face == "front" and y < 15:
            edge = 7.5 - (y - 3) * 0.62
            if y <= 3 and abs(x - 7.5) < 4 - y * 0.6:
                return None                                                 # open neck
            if abs(x - (15 - edge)) < 0.9 or x < 8 and abs(x - edge) < 0.9:
                return shade(blue, 1.55)                                    # hems crossing over the chest
            if y > 3 and edge < x < 15 - edge:
                return i_(face, x, y, w, h)
        return b(face, x, y, w, h)

    def sleeve(face, x, y, w, h):
        if face == "bottom":
            return None
        if y >= 13 and face != "top":
            return None if y >= 21 else shade(wrap, 0.72 if (x + y * 2) % 5 == 0 else 1.0 + 0.06 * noise(x, y, 94))
        return b(face, x, y, w, h)

    def hips(face, x, y, w, h):
        return None if y < 17 or face == "top" else b(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return i_(face, x, y, w, h)

    def boot(face, x, y, w, h):
        if face == "top" or y < 11 and face != "bottom":
            return None
        return shade(leather, 0.45) if face == "bottom" or y >= 23 else shade(l(face, x, y, w, h), 0.62 if y % 4 == 0 else 1.05)

    def skirt(face, x, y, w, h):
        c = b(face, x, y, w, h)
        return shade(blue, 1.55) if h > 4 and (y >= h - 2 or x in (0, w - 1) and w > 4) else c

    chest, arms, legs, boots = full_body(torso, sleeve, leg, boot, hips)
    chest += [Box("body", -4.4, -0.5, -0.4, 9, 1.5, 3, b), Box("body", -4.4, 7.4, -2.5, 9, 0.5, 5, l), Box("body", -4.4, 8.6, -2.5, 9, 0.5, 5, l)]
    arms += [Box("arm", -3.5, 3.6, -2.5, 5, 1, 5, b, grow=0.1), Box("arm", -3.5, 8.2, -2.5, 5, 0.5, 5, l)]
    legs += [Box("body", -4.5, 9.8, -2.5, 9, 1.5, 5, l), Box("body", -1, 9.6, -3, 2, 2, 0.5, plate(hexc("#B9964F"), 95)),
             Box("leg", -2.4, 0, -2.9, 4, 8, 0.5, skirt, rot=(-5, 0, 0)), Box("leg", -2.4, 0, 2.4, 4, 9, 0.5, skirt, rot=(5, 0, 0)),
             Box("leg", -2.9, 0, -2.5, 0.5, 8.5, 5, skirt, rot=(0, 0, 4))]
    boots += [Box("leg", -2.5, 5.6, -2.5, 5, 1, 5, l, grow=0.15), Box("leg", -2, 10.4, -3.2, 4, 1.5, 1.5, l, grow=(0.3, 0, 0))]
    return {"chest": chest + arms, "legs": legs, "feet": boots}


def shield_suit():
    """Field agent: dark fitted suit, zip, eagle patches, holsters, charged bracelets."""
    p = PAL["shield_suit"]
    fabric, panel, seam, emblem = (hexc(p[k]) for k in ("fabric", "panel", "seam", "emblem"))
    f, n, k = cloth(fabric, 101, 0.05), cloth(panel, 102, 0.05), plate(BLACK, 103)

    def torso(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face == "front":
            if y <= 2 and m >= 8 - 2 * (3 - y) // 2:
                return None
            if m == 7:
                return seam if y % 2 else shade(seam, 0.6)                  # zip
        if face in ("front", "back"):
            if m == 2 + y // 6:
                return shade(seam, 0.8)
            return (n if m > 2 + y // 6 else f)(face, x, y, w, h)
        return n(face, x, y, w, h)

    def eagle(face, x, y, w, h):
        """S.H.I.E.L.D. patch: a ring, an eagle with spread wings."""
        if face not in ("right", "front"):
            return BLACK
        cx, cy = abs(x - (w - 1) / 2), y - (h - 1) / 2
        d = math.hypot(cx, cy)
        if d > 3.4:
            return None
        return emblem if d > 2.5 or cx < 0.6 and cy > -2 or abs(cy + 0.8 - cx * 0.5) < 0.7 else BLACK

    def sleeve(face, x, y, w, h):
        if face == "bottom" or y >= 19 and face != "top":
            return shade(fabric, 0.7)
        return shade(seam, 0.7) if y in (10, 11) and face != "top" else f(face, x, y, w, h)

    def cartridge(face, x, y, w, h):
        return CYAN if y % 3 == 1 else TI_DARK

    def hips(face, x, y, w, h):
        return None if y < 19 or face == "top" else f(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return shade(seam, 0.7) if face in ("right", "left") and x == w // 2 else f(face, x, y, w, h)

    def boot(face, x, y, w, h):
        return None if face == "top" or y < 13 and face != "bottom" else BLACK if face == "bottom" or y >= 22 else shade(fabric, 0.75 + 0.05 * noise(x, y, 104))

    chest, arms, legs, boots = full_body(torso, sleeve, leg, boot, hips)
    chest += [Box("body", -3, -0.4, 1.6, 6, 1, 1, f), Box("body", -3.7, 0, -2.75, 1, 7.5, 0.5, k, rot=(0, 0, -5)), Box("body", 2.7, 0, -2.75, 1, 7.5, 0.5, k, rot=(0, 0, 5)),
              Box("body", -3.9, 1, 2.3, 8, 1, 0.5, k), Box("body", -1.9, 2.5, 2.4, 4, 4, 0.5, lambda face, x, y, w, h: eagle("front" if face == "back" else face, x, y, w, h))]
    arms += [Box("arm", -3.75, -0.8, -2, 0.5, 4, 4, eagle), Box("arm", -3.4, 4.9, -2.4, 5, 3, 5, k)]
    arms += [Box("arm", -3.9, 5.2, z, 0.5, 2.5, 1, cartridge) for z in (-1.8, -0.4, 1.0)]
    legs += [Box("body", -4.5, 9.8, -2.5, 9, 1.5, 5, k), Box("body", -1, 9.6, -3, 2, 2, 0.5, plate(emblem, 105)),
             Box("leg", -2.4, 2.6, -2.4, 5, 0.5, 5, k), Box("leg", -3.3, 1.2, -1.5, 1, 4, 3, k), Box("leg", -3.5, 0.4, -0.8, 1, 1.5, 1.5, plate(TI_DARK, 106)),
             Box("leg", -1.5, 5, -2.7, 3, 2, 0.5, n)]
    boots += [Box("leg", -2.4, 6.2, -2.4, 5, 0.5, 5, k, grow=0.1), Box("leg", -2.4, 8.4, -2.4, 5, 0.5, 5, k, grow=0.1), Box("leg", -2, 10.4, -3.1, 4, 1.5, 1.5, k, grow=(0.3, 0, 0))]
    return {"chest": chest + arms, "legs": legs, "feet": boots}


def black_panther():
    """Woven vibranium of 2018: panther mask with silver eyes, necklace of claws, veins that light up with the energy kept."""
    p = PAL["black_panther"]
    weave, panel, silver = (hexc(p[k]) for k in ("weave", "panel", "silver"))
    s = plate(silver, 121)

    def w_(face, x, y, w, h, light=1.0):
        """Tiny hexagons of the weave."""
        c = shade(weave, light * (1.0 + 0.10 * noise(x, y, 122)))
        c = shade(c, 1.45) if (x + (y // 2) * 2) % 4 == 0 and y % 2 == 0 else c
        return shade(c, 1.25) if face == "top" else shade(c, 0.7) if face == "bottom" else c

    def pan(face, x, y, w, h):
        c = shade(panel, 1.0 + 0.08 * noise(x, y, 123))
        return shade(c, 1.4) if face == "top" or y == 0 else shade(c, 0.75) if y == h - 1 else c

    def mask(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face == "front":
            if m == 7 and y < 7 or y < 6 and m == 3 + y // 2:
                return VEIN                                                 # lines of the brow
            if y >= 12 and m == 4 or y == 13 and m > 4:
                return shade(panel, 1.7)                                    # muzzle
        if face in ("right", "left"):
            ahead = w - 1 - x if face == "right" else x
            if y == 5 + ahead // 3 and ahead < 13 or y == 11 - ahead // 4 and 2 < ahead < 12:
                return VEIN
        if face == "top" and m in (4, 7):
            return VEIN
        return w_(face, x, y, w, h)

    @fine
    def eyed(face, x, y, w, h):
        if face == "front":
            far = inside([(2, 12.5), (6, 14), (12, 19), (7.5, 19.5)], min(x, w - 1 - x) + 0.5, y + 0.5)
            if far < 0:
                return shade(silver, 1.35)                                  # slanted eyes
            if far < 1.7:
                return shade(weave, 0.4)
        return coarse(mask, face, x, y, w, h)

    def ear(face, x, y, w, h):
        return shade(panel, 1.6 if face == "top" else 0.8) if face != "front" else shade(weave, 0.7) if 0 < x < w - 1 and y else shade(panel, 1.5)

    head = [Box("head", -4, -8, -4, 8, 8, 8, eyed, grow=0.5),
            Box("head", -3.9, -9.6, -1.6, 2, 1.5, 1, ear, rot=(-8, 0, -10)), Box("head", 1.9, -9.6, -1.6, 2, 1.5, 1, ear, rot=(-8, 0, 10)),
            Box("head", -1, -3, -4.9, 2, 1.5, 0.5, pan), Box("head", -2, -1.6, -4.7, 4, 1.5, 0.5, pan)]

    def torso(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face in ("front", "back"):
            if y == 6 + (7 - m) // 2 and m > 0 or m == 6 and y > 10 or y == 13 + m // 2 and m < 6 or y == 18 + m // 2 and m < 6:
                return VEIN                                                 # chevrons down to the belt
            if y == 7 + (7 - m) // 2 and m > 0:
                return shade(weave, 0.5)
        elif face in ("right", "left") and y % 6 == 3:
            return VEIN
        return w_(face, x, y, w, h)

    def sleeve(face, x, y, w, h):
        if face not in ("top", "bottom"):
            if y in (5, 13) or y == 9 + abs(x - w // 2) // 2:
                return VEIN
            if y >= 19:
                return shade(weave, 0.75)
        return w_(face, x, y, w, h)

    def hips(face, x, y, w, h):
        return None if y < 18 or face == "top" else w_(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return VEIN if face not in ("top", "bottom") and (y == 6 + abs(x - w // 2) or face in ("right", "left") and x == w // 2 and y > 9) else w_(face, x, y, w, h)

    def boot(face, x, y, w, h):
        if face == "top" or y < 13 and face != "bottom":
            return None
        return VEIN if y == 15 and face != "bottom" else shade(silver, 0.55) if face != "bottom" and y >= 23 else w_(face, x, y, w, h, 0.85)

    def claw(face, x, y, w, h):
        return shade(silver, 1.25 - 0.14 * y)

    chest, arms, legs, boots = full_body(torso, sleeve, leg, boot, hips, 0.3)
    chest += [Box("body", -4.4, -0.5, -2.6, 9, 1, 5, pan)]
    for i, (x, y) in enumerate(((-3.6, 0.5), (-2.4, 1.2), (-1.2, 1.7), (0.6, 1.7), (1.8, 1.2), (3.0, 0.5))):
        chest.append(Box("body", x, y, -2.9, 0.5, 1.5, 0.5, claw, rot=(0, 0, 6 * (2.5 - i))))
    arms += [Box("arm", -3.7, -2.6, -2.5, 4.5, 1.5, 5, pan, rot=(0, 0, -5)), Box("arm", -3.4, 5.4, -2.4, 5, 3.5, 5, pan)]
    arms += [Box("arm", -3.2 + 0.1, 9.9, z, 0.5, 2, 0.5, claw, rot=(0, 0, 8)) for z in (-1.7, -0.6, 0.5, 1.4)]   # claws out
    legs += [Box("body", -4.4, 9.9, -2.4, 9, 1, 5, pan), Box("leg", -1.5, 4.8, -2.7, 3, 2, 0.5, pan)]
    boots += [Box("leg", -2.4, 6.6, -2.4, 5, 0.5, 5, s), Box("leg", -2, 10.4, -3, 4, 1.5, 1.5, pan, grow=(0.2, 0, 0))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def spider_man():
    """The suit Stark made in 2016: red with fine webs, blue flanks and legs, white shuttered eyes, small black spider."""
    p = PAL["spider_man"]
    red, blue, line, eye = (hexc(p[k]) for k in ("red", "blue", "line", "eye"))
    b_ = cloth(blue, 141, 0.05)
    black = hexc("#15151A")

    @fine
    def web(face, x, y, w, h, cx=None, cy=None):
        """Red cloth with fine threads: around a centre, or straight down a limb."""
        c = shade(red, (0.72 if face == "bottom" else 1) + 0.04 * noise(x // 2, y // 2, 142))
        if cx is None:
            sag = abs((x + 0.5) % 8 - 4) / 4                                # threads hang between two uprights
            return shade(line, 1.5) if x % 8 == 0 or (y + round(2.2 * sag)) % 7 == 0 else c
        dx, dy = x + 0.5 - cx, y + 0.5 - cy
        r, sector = math.hypot(dx, dy), 2 * math.pi / 12
        off = (math.atan2(dy, dx) + sector / 4) % sector - sector / 2       # from the nearest thread
        ring = r * (1 + 0.16 * (1 - abs(off) / (sector / 2))) % 7.5
        return shade(line, 1.5) if r > 3 and (r * abs(math.sin(off)) < 0.5 or ring < 1) else c

    def r_(face, x, y, w, h):
        return red

    def webbed(plain):
        """A usual painter whose plain red carries the web."""
        @fine
        def paint(face, x, y, w, h):
            c = coarse(plain, face, x, y, w, h)
            return web(face, x, y, w, h) if c == red else c
        return paint

    @fine
    def mask(face, x, y, w, h):
        if face == "front":
            # Big slanted eyes, a black rim around the white.
            far = inside([(2.6, 11.5), (7.5, 13), (13, 18.6), (11.5, 21), (5.5, 21), (2.4, 17)], min(x, w - 1 - x) + 0.5, y + 0.5)
            if far < 1.8:
                return black if far > 0 else eye if far > -1 or y > 13 else shade(eye, 1.1)
            return web(face, x, y, w, h, 16, 17)
        return web(face, x, y, w, h, *((16, 16) if face in ("top", "back") else (None, None)))

    head = [Box("head", -4, -8, -4, 8, 8, 8, mask, grow=0.4)]

    def flanks(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face in ("front", "back"):
            edge = 0 if y < 7 else 3 if y < 17 else 1
            return b_(face, x, y, w, h) if m < edge else shade(line, 0.7) if m == edge and y >= 7 else red
        return b_(face, x, y, w, h) if face in ("right", "left") and y > 6 else red

    @fine
    def torso(face, x, y, w, h):
        if face in ("front", "back"):
            u, v = abs(x + 0.5 - 16), y + 0.5 - 14
            if face == "back":
                u, v = u / 1.5, v / 1.5
            legs_ = (((1, -1), (4.5, -3), (5, -8)), ((1, 0), (7, -1.5), (8, -5)), ((1, 1), (7, 2.5), (8, 6)), ((1, 2), (4.5, 5), (5, 10)))
            if (u / 1.7) ** 2 + ((v - 2) / 4) ** 2 < 1 or (u / 1.5) ** 2 + ((v + 2.6) / 1.7) ** 2 < 1 \
                    or any(near(u, v, *a, *b) < 0.62 for leg_ in legs_ for a, b in zip(leg_, leg_[1:])):
                return black                                                # the spider
        c = coarse(flanks, face, x, y, w, h)
        return c if c != red else web(face, x, y, w, h, *((16, 12) if face in ("front", "back") else (None, None)))

    def sleeve(face, x, y, w, h):
        if face == "bottom" or face == "top" or y <= 6 or y >= 13 or face == "front" and 2 < x < 5:
            return r_(face, x, y, w, h)
        return shade(line, 0.7) if y in (7, 12) else b_(face, x, y, w, h)

    def hips(face, x, y, w, h):
        return None if y < 20 or face == "top" else r_(face, x, y, w, h) if y < 22 else b_(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return b_(face, x, y, w, h)

    def boot(face, x, y, w, h):
        if face == "top" or y < 11 and face != "bottom":
            return None
        return shade(line, 0.7) if y == 11 and face != "bottom" else shade(black, 1.5) if face == "bottom" or y >= 23 else r_(face, x, y, w, h)

    def shooter(face, x, y, w, h):
        return shade(hexc("#3A3D45"), 1.3 if y == 0 else 0.9)

    chest, arms, legs, boots = full_body(torso, webbed(sleeve), leg, webbed(boot), webbed(hips), 0.27)
    arms += [Box("arm", -3.3, 7.4, -2.5, 4.5, 1, 5, shooter), Box("arm", -2, 7, -2.8, 2, 1.5, 0.5, shooter)]
    legs += [Box("body", -4.3, 10, -2.4, 8.5, 0.5, 5, lambda f, x, y, w, h: shade(line, 0.8))]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


def ant_man():
    """Scott Lang's suit: red leather crossed by black bands, silver tubes and regulator belt, a silver helmet with red
    lenses, a breathing grille and two short feelers."""
    p = PAL["ant_man"]
    red, black, silver, lens, tube = (hexc(p[k]) for k in ("red", "black", "silver", "lens", "tube"))
    r_, k_, s_ = cloth(red, 151, 0.06), cloth(black, 152, 0.06), plate(silver, 153)

    def helmet(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face == "front":
            if y >= 11:
                return shade(black, 1.2) if x % 2 and 3 <= m else shade(silver, 0.7)      # breathing grille
            return shade(silver, 1.1 if m == 7 else 0.95)
        if face == "bottom":
            return shade(black, 0.7)
        if face in ("right", "left") and 4 <= x <= 11 and 5 <= y <= 11:
            return shade(red, 0.9) if 6 <= y <= 10 and 5 <= x <= 10 else shade(black, 0.9)
        if face in ("top", "back") and m >= 6:
            return shade(red, 1.0)
        return s_(face, x, y, w, h)

    @fine
    def lensed(face, x, y, w, h):
        if face == "front":
            far = inside([(3, 10), (8, 10.5), (13, 14), (12, 18.5), (6, 18.5), (3, 15)], min(x, w - 1 - x) + 0.5, y + 0.5)
            if far < 1.6:
                return shade(black, 0.8) if far > 0 else shade(lens, 1.35 - 0.06 * (y - 10))
        return coarse(helmet, face, x, y, w, h)

    def jaw(face, x, y, w, h):
        return shade(silver, 0.75 if y % 2 else 1.0)

    head = [Box("head", -4, -8, -4, 8, 8, 8, lensed, grow=0.55),
            Box("head", -2, -2, -5.2, 4, 2, 1, jaw),
            Box("head", -5.1, -5.5, -1.5, 0.5, 3, 3, s_), Box("head", 4.6, -5.5, -1.5, 0.5, 3, 3, s_),
            Box("head", -4.2, -11, -1.5, 0.5, 3.5, 0.5, s_, rot=(-12, 0, -14)), Box("head", 3.7, -11, -1.5, 0.5, 3.5, 0.5, s_, rot=(-12, 0, 14))]

    def torso(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face in ("front", "back"):
            if y < 3 and m < 5:
                return k_(face, x, y, w, h)
            if abs((7 - m) - y * 0.55 + 1) < 1.1 and y < 14:
                return shade(tube, 0.95 if y % 2 else 0.75)                 # tubes running down from the shoulders
            if m < 2 + (y > 12) or 14 <= y <= 16:
                return k_(face, x, y, w, h)
            return r_(face, x, y, w, h)
        return k_(face, x, y, w, h) if face in ("right", "left") else shade(red, 0.9)

    def sleeve(face, x, y, w, h):
        if y >= 18 or face == "bottom":
            return k_(face, x, y, w, h)
        if y in (7, 13):
            return shade(silver, 0.8)
        return k_(face, x, y, w, h) if 8 <= y <= 12 and face != "front" else r_(face, x, y, w, h)

    def hips(face, x, y, w, h):
        return None if y < 20 or face == "top" else k_(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return r_(face, x, y, w, h) if face in ("right", "left") and y < 14 or 9 <= y <= 12 and face == "front" else k_(face, x, y, w, h)

    def boot(face, x, y, w, h):
        if face == "top" or y < 13 and face != "bottom":
            return None
        return shade(silver, 0.8) if y == 13 and face != "bottom" else shade(black, 0.7) if face == "bottom" or y >= 22 else r_(face, x, y, w, h)

    @fine
    def regulator(face, x, y, w, h):
        if face == "front":
            d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
            if d < 3.9:
                return lens if d < 2.9 else shade(black, 0.9)
        return shade(silver, 0.95)

    def vial(face, x, y, w, h):
        return shade(lens if x % 2 else tube, 0.95)

    chest, arms, legs, boots = full_body(torso, sleeve, leg, boot, hips, 0.3)
    chest += [Box("body", -1.5, 2, -2.9, 3, 3, 0.5, regulator),
              Box("body", -3, 1, 2.2, 6, 6, 1.5, s_), Box("body", -2, 2, 3.6, 1, 4, 0.5, vial), Box("body", 1, 2, 3.6, 1, 4, 0.5, vial)]
    arms += [Box("arm", -3.4, 7, -1, 0.5, 2, 2, regulator)]
    legs += [Box("body", -4.5, 10, -2.5, 9, 1.5, 5, lambda f, x, y, w, h: shade(silver, 0.9 if x % 4 else 0.6)),
             Box("body", -1.5, 9.5, -3, 3, 2.5, 0.5, regulator)]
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


SUITS = {"prototype_rig": prototype_rig, "mark1": mark1, "mark2": mark2, "mark3": mark3,
         "mark4": mark4, "mark5": mark5, "mark6": mark6, "mark7": mark7,
         "mark8": mark8, "mark9": mark9, "mark10": mark10,
         "mark42": mark42, "mark43": mark43, "mark46": mark46, "mark47": mark47, "mark50": mark50, "mark44": mark44, "cloak_of_levitation": cloak,
         "captain_america": captain_america, "asgardian": asgardian, "mystic_robes": mystic_robes, "shield_suit": shield_suit,
         "black_panther": black_panther, "spider_man": spider_man, "ant_man": ant_man,
         "mark39": mark39, "space_suit": space_suit, "space_mask": space_mask,
         "hulk": hulk}
TOOLS = nano_tools()
SUITS.update({name: (lambda boxes=boxes: {"chest": boxes}) for name, boxes in TOOLS.items()})
BODIES = {"hulk", *TOOLS}   # no item for these
PIECES = {"head": "helmet", "chest": "chestplate", "legs": "leggings", "feet": "boots"}
PIVOTS = {"head": [(0, 0, 1)], "body": [(0, 0, 1)], "arm": [(-5, 2, 1), (5, 2, -1)], "leg": [(-1.9, 12, 1), (1.9, 12, -1)]}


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
    origin = (0, 3.5, -3) if name == "mark50" else (-6, 7, 0)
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


def paint_boxes(name, boxes):
    """Fills b.tex: face -> pixels, 4 per unit."""
    for b in boxes:
        b.tex = {}
        hd = getattr(b.paint, "fine", False)
        shiny = name.startswith(METAL) or getattr(b.paint, "metal", False)
        for face, area in b.faces().items():
            w, h = (int(c * (PX * SCALE if hd else PX)) for c in area[2:])
            art = np.array([[b.paint(face, x, y, w, h) or CLEAR for x in range(w)] for y in range(h)], float).reshape(h, w, 4)
            b.tex[face] = finish(art, face, shiny, [*GLOWING, *GLOWS_AS, REACTOR_OFF], hd)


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
        if name == "mark50" or name in TOOLS:
            nanites(name, boxes, height, tex)
        model = {"texture_size": [ATLAS_W, height], "slots": {}}
        for slot, bs in slots.items():
            parts = model["slots"].setdefault(slot, {})
            for b in bs:
                parts.setdefault(b.part, []).append(b.to_json())
        for slot, bs in ({} if name in BODIES else slots).items():
            write_png(ASSETS / "textures" / "item" / f"{name}_{PIECES[slot]}.png", 32, 32, item_icon(bs))
        if name in ("mark42", "mark50"):    # come apart, see SuitParts: the wrist is 4 units below the shoulder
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
        print(name, len(boxes), "boxes, atlas", width, "x", tall)


if __name__ == "__main__":
    main()
