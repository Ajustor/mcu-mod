"""3D suit models: geometry AND texture of the worn armour, from one description.

Each suit is a list of boxes attached to the vanilla humanoid parts (right limbs only: left ones are mirrored).
Outputs, per suit:
    assets/mcu/suit_models/<suit>.json                 boxes by slot and part, read by client SuitModelLoader
    assets/mcu/textures/entity/suit/<suit>.png         packed texture, 4 texels per model unit (see suit_finish.py)
    assets/mcu/textures/entity/suit/<suit>_emissive.png  what glows in the dark (eyes, repulsors)

Units are model pixels (1/16 block), relative to the part's pivot: -y is up, -z is the front, -x the wearer's right.
Base boxes keep the vanilla limb sizes and reuse the painters of gen_suit_textures.py.
Usage: python tools/gen_suit_models.py
"""
import json
import math

import numpy as np
from PIL import Image

from gen_placeholder_textures import CLEAR, ROOT, write_png
from gen_suit_textures import ARC, BLACK, CYAN, EYE, PAL, TI, TI_DARK, Mark3, hexc, metal, noise, shade
from suit_finish import SCALE, coarse, fine, finish, inside, near

ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu"
PX = 2                      # painted texels per unit, doubled by suit_finish; box sizes must be multiples of 1/PX
ATLAS_W = 128               # units
METAL = ("mark", "prototype", "nano")     # suits of metal all over: sheen on every box
GLOWING = {EYE, ARC, CYAN}  # exact colours copied to the emissive texture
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


def base(painter_of_face):
    """Adapts a gen_suit_textures painter (closure per face)."""
    return lambda face, x, y, w, h: painter_of_face(face)(x, y, w, h)


class Colours:
    def __init__(self, main, trim):
        self.main, self.trim = main, trim


# ------------------------------------------------------------------------------------------------ Mark II, Mark III
def mark3():
    return sleek(Mark3())


def mark2():
    """Same silhouette as the Mark III it became, in bare brushed metal."""
    silver = hexc(PAL["mark2"]["silver"])
    return sleek(Colours(shade(silver, 0.92), shade(silver, 1.14)))


def sleek(s):
    """The Stark silhouette, painted with a main colour and a trim (faceplate, thighs, biceps)."""
    red, gold = s.main, s.trim
    dark_red = shade(red, 0.72)
    r, g, t, k = plate(red, 1), plate(gold, 2), plate(TI, 3), plate(shade(TI, 0.55), 4)

    def shell(face, x, y, w, h):
        """Helmet shell: plain red, the face itself is separate geometry."""
        if face == "bottom":
            return TI_DARK
        if face == "back" and x in (w // 2 - 1, w // 2):
            return dark_red
        c = metal(red, x, y, 5, 0.05)
        return shade(c, 1.1) if face == "top" else shade(c, 0.85) if y >= h - 2 else c

    @fine
    def mask(face, x, y, w, h):
        """Gold faceplate, 28 x 24: brow plate, narrow slanted eyes in dark sockets, cheek plates, jaw cut at an angle."""
        if face != "front":
            return shade(gold, 0.8)
        m = min(x, w - 1 - x)                   # distance to the nearest side: symmetric drawing
        if m < (y - 15) * 0.55 or m < 2 - y:
            return dark_red                     # the shell shows around the jaw
        slant = y - (7.6 + m * 0.26)            # 0 on the axis of the eyes, lower towards the nose
        if 3 <= m <= 10 and abs(slant) < 1.05:
            return EYE
        if 2 <= m <= 11 and abs(slant) < 2.1:
            return shade(gold, 0.30)
        if 2 <= m <= 12 and -3.3 < slant < 0:
            return shade(gold, 1.16)            # brow, catching the light
        if y >= 12 and abs(m - 4.5 - (y - 12) * 0.36) < 0.6:
            return shade(gold, 0.55)            # cheek plates
        if m >= 12 and 11 <= y <= 17:
            return shade(gold, 1.12)            # bridge of the nose
        return shade(gold, 0.92) if y >= 12 and m < 4.5 + (y - 12) * 0.36 else gold
    mask.metal = True

    @fine
    def chin(face, x, y, w, h):
        m = min(x, w - 1 - x)
        if face == "front" and y == 2 and m >= 3:
            return shade(gold, 0.34)            # mouth slit
        if face == "front" and y > 3 and m == 5:
            return shade(gold, 0.6)
        return shade(gold, 0.6) if face == "bottom" else gold
    chin.metal = True

    def ear(face, x, y, w, h):
        if face in ("right", "left"):
            return TI_DARK if 1 < math.hypot(x - (w - 1) / 2, y - (h - 1) / 2) < 2.4 else TI
        return TI_DARK

    head = [
        Box("head", -4, -8, -4, 8, 8, 8, shell, grow=(0.6, 0.5, 0.6)),
        Box("head", -3.5, -6.6, -5.3, 7, 6, 1, mask),
        Box("head", -2.5, -1.3, -5.6, 5, 2, 1, chin),
        Box("head", -4, -8.1, -5.35, 8, 1.5, 1, r),                         # brow, over the mask
        Box("head", -4.8, -5.5, -5.1, 1.5, 6, 2, r), Box("head", 3.3, -5.5, -5.1, 1.5, 6, 2, r),   # cheek guards
        Box("head", -1, -9, -4.5, 2, 1, 9, r),                            # crown ridge
        Box("head", -5.1, -5.5, -1.5, 1, 3, 3, ear), Box("head", 4.1, -5.5, -1.5, 1, 3, 3, ear),
        Box("head", -3, -2.4, 4.0, 6, 2.5, 1, k),                           # neck guard
    ]

    def torso(face, x, y, w, h):
        """Under-suit between the plates: red with titanium flanks and waist."""
        if y >= 20:
            return TI_DARK
        if face == "front" and 5 <= x <= 10 and 4 <= y <= 9:
            return REACTOR_OFF                                        # reactor off (armour stands)
        if face in ("right", "left"):
            return shade(gold, 0.9) if 9 <= y <= 17 and 1 < x < w - 2 else metal(red, x, y, 8, 0.05)
        return shade(metal(red, x, y, 8, 0.05), 0.8)

    chest = [
        Box("body", -4, 0, -2, 8, 12, 4, torso, grow=(0.5, 0.4, 0.55)),
        Box("body", -4.5, 0.6, -3.4, 2.5, 4.5, 1.5, r, rot=(0, 8, 0)),      # pectorals, turned outwards
        Box("body", 2, 0.6, -3.4, 2.5, 4.5, 1.5, r, rot=(0, -8, 0)),
        Box("body", -2.5, 0, -3.2, 5, 1.5, 1, r),                           # collar
        # reactor housing: a frame, the glow itself is ArcReactorLayer
        Box("body", -2, 1.5, -3.4, 4, 0.5, 1, t), Box("body", -2, 5, -3.4, 4, 0.5, 1, t),
        Box("body", -2, 2, -3.4, 0.5, 3, 1, t), Box("body", 1.5, 2, -3.4, 0.5, 3, 1, t),
        Box("body", -3.5, 5.6, -3.05, 7, 1, 1, r),                          # under the pectorals
        Box("body", -3, 6.9, -2.95, 2.5, 1.5, 1, g), Box("body", 0.5, 6.9, -2.95, 2.5, 1.5, 1, g),
        Box("body", -2.5, 8.7, -2.9, 2, 1.5, 1, r), Box("body", 0.5, 8.7, -2.9, 2, 1.5, 1, r),
        Box("body", -4.8, 6, -1.5, 1, 4, 3, g), Box("body", 3.8, 6, -1.5, 1, 4, 3, g),             # flanks
        Box("body", -0.5, 1, 2.1, 1, 9, 1, k),                              # spine
        Box("body", -3.9, 1.2, 2.2, 3, 5, 1, r, rot=(6, 0, 4)), Box("body", 0.9, 1.2, 2.2, 3, 5, 1, r, rot=(6, 0, -4)),
        Box("body", -3.2, 6.8, 2.0, 2.5, 2.5, 1, r), Box("body", 0.7, 6.8, 2.0, 2.5, 2.5, 1, r),
    ]

    def sleeve(face, x, y, w, h):
        if face == "bottom":
            d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
            return ARC if d < 1.3 else CYAN if d < 2.3 else TI if d < 3.4 else TI_DARK
        if y >= 20:
            return metal(shade(red, 0.9), x, y, 9, 0.05)                    # glove
        return TI_DARK if 9 <= y <= 11 else metal(red, x, y, 9, 0.05)       # elbow joint

    def repulsor_rim(face, x, y, w, h):
        return TI

    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.4),
        Box("arm", -4, -3, -2.75, 4.5, 3, 5.5, r, rot=(0, 0, -6)),          # pauldron, two tiers
        Box("arm", -3.4, -3.7, -2, 3.5, 1, 4, r, rot=(0, 0, -6)),
        Box("arm", -4.2, -0.4, -2.25, 1, 1, 4.5, g),                        # gold lip under the pauldron
        Box("arm", -3.75, 0.8, -1.5, 1, 2.5, 3, g),                         # bicep plate
        Box("arm", -3.5, 4, -2.5, 5, 4, 5, r, grow=0.1),                    # forearm gauntlet
        Box("arm", -4.2, 4.5, -1, 1, 3, 2, t),                              # flare housing
        Box("arm", -3.5, 7.9, -2.5, 5, 1, 5, g, grow=0.2),                  # gold cuff
        Box("arm", -2.5, 9.0, -2.75, 3, 1, 1, r), Box("arm", -2.5, 9.0, 1.75, 3, 1, 1, r),          # knuckles
    ]

    def hips(face, x, y, w, h):
        if y < 18 or face == "top":
            return None
        return TI_DARK if y == 18 else metal(red, x, y, 10, 0.05)

    def leg(face, x, y, w, h):
        if face in ("top", "bottom"):
            return TI_DARK
        return TI_DARK if 10 <= y <= 12 else metal(red, x, y, 11, 0.05)

    legs = [
        Box("body", -4, 0, -2, 8, 12, 4, hips, grow=0.32),
        Box("body", -1.5, 9.9, -2.9, 3, 2.5, 1, g),                         # belt plate
        Box("leg", -2, 0, -2, 4, 12, 4, leg, grow=0.3),
        Box("leg", -1.5, 0.6, -2.8, 3, 4, 1, g, rot=(-3, 0, 0)),            # thigh plate
        Box("leg", -2.8, 0.2, -1.5, 1, 4.5, 3, r),                          # hip plate
        Box("leg", -1.5, 1, 1.8, 3, 3.5, 1, r),
        Box("leg", -1.5, 4.9, -3.0, 3, 1.5, 1.5, r),                        # knee cap
    ]

    def boot(face, x, y, w, h):
        if face == "top" or y < 14 and face != "bottom":
            return None
        if face == "bottom":
            d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
            return ARC if d < 1.3 else CYAN if d < 2.3 else BLACK
        return BLACK if y >= 23 else metal(red, x, y, 12, 0.05)

    boots = [
        Box("leg", -2, 0, -2, 4, 12, 4, boot, grow=(0.45, 0.02, 0.45)),
        Box("leg", -2.5, 6.6, -2.5, 5, 1, 5, g, grow=0.1),                  # gold ring under the knee
        Box("leg", -1.5, 7.4, -2.95, 3, 2.5, 1, r),                         # shin
        Box("leg", -1.5, 7.4, 1.95, 3, 3, 1, r, rot=(-6, 0, 0)),            # calf thruster fairing
        Box("leg", -2.9, 8, -1, 1, 2, 2, t),                                # ankle stabiliser
        Box("leg", -2, 10, -3.6, 4, 2, 2, r, grow=(0.3, 0, 0)),             # toe cap
        Box("leg", -2, 9.6, -3, 4, 0.5, 1, g, grow=(0.35, 0, 0)),
    ]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": boots}


# ------------------------------------------------------------------------------------------------ Mark IV to VII
def of(name, main="red", trim="gold"):
    p = PAL[name]
    return sleek(Colours(hexc(p[main]), hexc(p[trim])))


def mark4():
    """The Mark III polished: closed collar, gold stripes on the forearms, thinner shoulders."""
    p = PAL["mark4"]
    r, g = plate(hexc(p["red"]), 31), plate(hexc(p["gold"]), 32)
    suit = of("mark4")
    suit["chest"] = [b for b in suit["chest"] if b.size != (3.5, 1, 4)] + [
        Box("body", -3, -0.6, -2.9, 6, 1, 1, r),
        Box("body", -4.6, 1.2, -3.0, 1, 3.5, 1, g, rot=(0, 0, 8)), Box("body", 3.6, 1.2, -3.0, 1, 3.5, 1, g, rot=(0, 0, -8)),
        Box("arm", -2, 3.8, -3.0, 2, 4, 0.5, g),
    ]
    suit["legs"] += [Box("leg", -2.9, 5, -1, 1, 3, 2, g)]
    return suit


def mark5():
    """The suitcase suit: thin plates folded out of a case. Red torso, silver limbs, no heavy shoulders."""
    p = PAL["mark5"]
    r, s, k = plate(hexc(p["red"]), 33), plate(hexc(p["silver"]), 34), plate(TI_DARK, 35)
    torso, limbs = of("mark5", "red", "silver"), of("mark5", "silver", "red")
    heavy = {(4.5, 3, 5.5), (3.5, 1, 4), (1, 1, 4.5)}
    arms = [b for b in limbs["chest"] if b.part == "arm" and b.size not in heavy]
    body = [b for b in torso["chest"] if b.part == "body"]
    return {
        "head": torso["head"],
        "chest": body + arms + [
            Box("arm", -3.6, -2.5, -2.25, 1, 3, 4.5, r), Box("arm", -3, -2.75, -2.25, 3.5, 0.5, 4.5, s),
            # hinges where the plates unfold
            Box("body", -4.4, 5, -2.9, 8.5, 0.5, 1, k), Box("body", -3.4, 1, 2.9, 0.5, 8, 0.5, k), Box("body", 2.9, 1, 2.9, 0.5, 8, 0.5, k),
            Box("arm", -3.7, 3.2, -2.25, 5, 0.5, 4.5, k),
        ],
        "legs": limbs["legs"] + [Box("leg", -2.4, 5.2, -2.4, 5, 0.5, 5, k)],
        "feet": limbs["feet"]}


def mark6():
    """New element, new reactor: a triangle, which the light layer follows (ArcReactorLayer)."""
    t = plate(TI, 36)
    p = PAL["mark6"]
    r, g = plate(hexc(p["red"]), 37), plate(hexc(p["gold"]), 38)
    suit = of("mark6")
    round_frame = {(4, 0.5, 1), (0.5, 3, 1)}
    suit["chest"] = [b for b in suit["chest"] if b.part != "body" or b.size not in round_frame] + [
        Box("body", -2.75, 1.3, -3.45, 5.5, 0.5, 1, t),
        Box("body", -1.75, 1.4, -3.45, 0.5, 4.5, 1, t, rot=(0, 0, -30)), Box("body", 1.25, 1.4, -3.45, 0.5, 4.5, 1, t, rot=(0, 0, 30)),
        Box("body", -4.6, 4.8, -3.1, 2, 1, 1, r, rot=(0, 0, 20)), Box("body", 2.6, 4.8, -3.1, 2, 1, 1, r, rot=(0, 0, -20)),
        Box("arm", -3.9, 5, -2.75, 1, 3, 0.5, g),
    ]
    return suit


def mark7():
    """Built to be delivered: thrusters on the back, missile racks on shoulders and thighs."""
    p = PAL["mark7"]
    r, g, t, k = plate(hexc(p["red"]), 39), plate(hexc(p["gold"]), 40), plate(TI, 41), plate(TI_DARK, 42)

    def rack(face, x, y, w, h):
        return (BLACK if x % 2 and y % 2 else TI) if face in ("front", "top") else t(face, x, y, w, h)

    def nozzle(face, x, y, w, h):
        return CYAN if face == "bottom" else k(face, x, y, w, h)

    suit = of("mark7")
    suit["chest"] += [
        Box("body", -4, 0.5, 2.9, 3, 6, 2, r, rot=(5, 0, 8)), Box("body", 1, 0.5, 2.9, 3, 6, 2, r, rot=(5, 0, -8)),
        Box("body", -3.6, 6.6, 3.0, 2, 1, 1.5, nozzle), Box("body", 1.6, 6.6, 3.0, 2, 1, 1.5, nozzle),
        Box("arm", -4.4, -4.3, -1.5, 3, 1, 3, rack, rot=(0, 0, -6)),
        Box("arm", -4.7, -2.4, -2, 1, 2.5, 4, t, rot=(0, 0, -6)),
        Box("body", -4.6, 3.8, -3.3, 2, 1, 1, g, rot=(0, 0, 14)), Box("body", 2.6, 3.8, -3.3, 2, 1, 1, g, rot=(0, 0, -14)),
    ]
    suit["legs"] += [Box("leg", -3.2, 1, -1.5, 1, 3, 3, rack)]
    suit["feet"] += [Box("leg", -2.9, 6.8, 1, 1, 3, 1.5, k)]
    return suit


def limbs(suit, part):
    return [b for b in suit["chest"] if b.part == part]


def mark8():
    """Slimmer Mark VII: silver arms under red shoulders, no backpack, two short fins."""
    p = PAL["mark8"]
    r, g, s = plate(hexc(p["red"]), 51), plate(hexc(p["gold"]), 52), plate(hexc(p["silver"]), 53)
    suit, silver = of("mark8"), of("mark8", "silver", "red")
    arms = [b for b in limbs(silver, "arm") if b.size not in {(4.5, 3, 5.5), (3.5, 1, 4)}]
    suit["chest"] = limbs(suit, "body") + arms + [
        Box("arm", -3.9, -2.9, -2.5, 4.5, 2.5, 5, r, rot=(0, 0, -10)), Box("arm", -4.3, -3.2, -1, 4, 0.5, 2, g, rot=(0, 0, -10)),
        Box("body", -3.4, 1, 2.9, 1, 5, 2, s, rot=(12, 0, 0)), Box("body", 2.4, 1, 2.9, 1, 5, 2, s, rot=(12, 0, 0)),
        Box("body", -2.5, 8.7, -3.1, 5, 1.5, 1, s),
    ]
    suit["legs"] += [Box("leg", -3, 0.4, -1, 1, 5, 2, s)]
    return suit


def mark9():
    """Gold from the waist down and across the chest."""
    p = PAL["mark9"]
    r, g, k = plate(hexc(p["red"]), 54), plate(hexc(p["gold"]), 55), plate(TI_DARK, 56)
    suit, golden = of("mark9"), of("mark9", "gold", "red")
    suit["legs"], suit["feet"] = golden["legs"], golden["feet"]
    suit["chest"] += [
        Box("body", -4.8, 0.4, -3.7, 2.5, 2, 1, g, rot=(0, 8, 12)), Box("body", 2.3, 0.4, -3.7, 2.5, 2, 1, g, rot=(0, -8, -12)),
        Box("body", -3.5, 6.7, -3.3, 7, 3.5, 1, g), Box("body", -0.5, 6.7, -3.5, 1, 3.5, 0.5, k),
        Box("arm", -4.6, -4.2, -1.5, 1.5, 4, 3, g, rot=(0, 0, -14)),
        Box("arm", -3.9, 4.2, -3, 5.5, 1.5, 6, g),
    ]
    return suit


def mark10():
    """Wine red and bright silver, all edges: blades on the shoulders, forearms and calves."""
    p = PAL["mark10"]
    r, g, s = plate(hexc(p["red"]), 57), plate(hexc(p["gold"]), 58), plate(hexc(p["silver"]), 59)
    suit, silver = of("mark10"), of("mark10", "red", "silver")
    suit["chest"], suit["legs"], suit["feet"] = silver["chest"], silver["legs"], silver["feet"]
    suit["chest"] += [
        Box("arm", -5.2, -5, -2, 1, 4.5, 4, s, rot=(0, 0, -24)), Box("arm", -4.4, 3, 1, 1, 6, 2.5, s, rot=(-10, 0, 0)),
        Box("body", -4.9, 0.2, -3.6, 1, 6.5, 1.5, s, rot=(0, 0, -16)), Box("body", 3.9, 0.2, -3.6, 1, 6.5, 1.5, s, rot=(0, 0, 16)),
        Box("body", -1, 6.4, -3.5, 2, 4.5, 1, s), Box("body", -1.5, 0.5, 2.6, 3, 7, 1.5, s, rot=(4, 0, 0)),
    ]
    suit["head"] += [Box("head", -0.5, -9.6, -4, 1, 1, 9, s)]
    suit["feet"] += [Box("leg", -0.5, 6.4, 2.2, 1, 4.5, 2, s, rot=(-8, 0, 0))]
    return suit


# ------------------------------------------------------------------------------------------------ Phase 2
def mark44():
    """Hulkbuster: a barrel of a chest, shoulders above the ears, fists down to the knees. Worn at a bigger scale."""
    p = PAL["mark44"]
    red, gold, steel = (hexc(p[c]) for c in ("red", "gold", "steel"))
    r, r2, g, t, k = plate(red, 61), plate(shade(red, 0.8), 62), plate(gold, 63), plate(steel, 64), plate(TI_DARK, 65)

    def bolted(face, x, y, w, h):
        """Heavy red plate: a seam all around, a rivet in each corner."""
        if face in ("front", "right", "left", "back") and w > 8 and h > 8:
            i, j = min(x, w - 1 - x), min(y, h - 1 - y)
            if i == 2 and j == 2:
                return shade(gold, 1.1)
            if (i == 1 and j >= 1) or (j == 1 and i >= 1):
                return shade(red, 0.6)
        return r(face, x, y, w, h)

    def disc(face, x, y, w, h):
        if face != "bottom":
            return k(face, x, y, w, h)
        d = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return ARC if d < 2 else CYAN if d < 3.6 else TI if d < 4.8 else TI_DARK

    def socket(face, x, y, w, h):
        return REACTOR_OFF if face == "front" else k(face, x, y, w, h)

    chest = [
        Box("body", -7, -1, -5, 14, 7.5, 9.5, bolted), Box("body", -5, 6, -4, 10, 4, 7.5, k),
        Box("body", -6.5, -0.6, -6, 4, 5.5, 1.5, r, rot=(0, 10, 0)), Box("body", 2.5, -0.6, -6, 4, 5.5, 1.5, r, rot=(0, -10, 0)),
        Box("body", -2.5, 1, -6, 5, 5, 1, socket),                          # reactor housing, lit by ArcReactorLayer
        Box("body", -3, 0.5, -6.8, 6, 0.5, 1.5, t), Box("body", -3, 6, -6.8, 6, 0.5, 1.5, t),
        Box("body", -3, 1, -6.8, 0.5, 5, 1.5, t), Box("body", 2.5, 1, -6.8, 0.5, 5, 1.5, t),
        Box("body", -5.5, -1.8, -5.4, 11, 1.5, 2, g),                       # collar
        Box("body", -4, 6.8, -4.6, 3.5, 1.5, 1, g), Box("body", 0.5, 6.8, -4.6, 3.5, 1.5, 1, g),
        Box("body", -3.5, 8.5, -4.5, 3, 1.5, 1, r), Box("body", 0.5, 8.5, -4.5, 3, 1.5, 1, r),
        Box("body", -6, -4.5, 4.3, 12, 9, 3, bolted), Box("body", -5, 4, 4.3, 3, 3, 3, disc), Box("body", 2, 4, 4.3, 3, 3, 3, disc),
    ]
    arms = [
        Box("arm", -8.5, -6, -4.5, 9, 6.5, 9, bolted, rot=(0, 0, -6)), Box("arm", -8.8, 0, -4, 8, 1, 8, g, rot=(0, 0, -6)),
        Box("arm", -7, -7, -3, 6, 1, 6, r2, rot=(0, 0, -6)),
        Box("arm", -6, 0.5, -3, 6, 4, 6, k), Box("arm", -6.6, 0.8, -1, 1, 3.5, 2, t),
        Box("arm", -8, 4, -4.5, 9, 6, 9, bolted), Box("arm", -8.2, 9.2, -4.7, 9.5, 1, 9.5, g),
        Box("arm", -9, 4.5, -2, 1, 5, 1.5, t), Box("arm", -9, 4.5, 0.5, 1, 5, 1.5, t),                # pistons
        Box("arm", -7, 10, -3.5, 7, 4, 7, disc), Box("arm", -7.2, 11.5, -4.2, 7.5, 2, 1.5, r2),       # fist, knuckles
    ]
    legs = [
        Box("body", -5, 9.5, -3.5, 10, 3, 7, k), Box("body", -2, 9.5, -4.4, 4, 3, 1.5, g),
        Box("leg", -4, 0.5, -3.2, 6, 5.5, 6.5, bolted), Box("leg", -3.6, 5, -4.2, 5, 2.5, 2, g), Box("leg", -4.9, 1, -1.5, 1, 4, 3, t),
    ]
    feet = [
        Box("leg", -4.6, 6.5, -3.8, 6.5, 4.5, 7.5, bolted),
        Box("leg", -4.8, 6.4, -4, 6.5, 1, 8, g), Box("leg", -4.4, 10.5, -5.5, 6, 1.5, 9, disc), Box("leg", -5.2, 7.6, -1, 1, 3, 2, t),
    ]
    return {"head": of("mark44")["head"], "chest": chest + arms, "legs": legs, "feet": feet}


def mark42():
    """The \"prodigal son\": gold all over, red only as accents."""
    gold, red = (hexc(PAL["mark42"][k]) for k in ("gold", "red"))
    suit = sleek(Colours(gold, red))
    suit["head"] = sleek(Colours(red, gold))["head"]                        # the mask stays gold, in a red shell
    return suit


def mark43():
    """The Mark 42 lines back in red, brighter than the Mark III, with squarer shoulders and a second chest line."""
    p = PAL["mark43"]
    red, gold = hexc(p["red"]), hexc(p["gold"])
    suit = sleek(Colours(red, gold))
    g, t = plate(gold, 21), plate(TI, 22)
    suit["chest"] += [
        Box("arm", -4.6, -2.6, -1.5, 1, 2.5, 3, t, rot=(0, 0, -6)),
        Box("body", -4.4, 5.2, -3.2, 1, 3.5, 1, g, rot=(0, 0, -14)), Box("body", 3.4, 5.2, -3.2, 1, 3.5, 1, g, rot=(0, 0, 14)),
    ]
    suit["legs"] += [Box("leg", -2.9, 5.2, -1, 1, 2.5, 2, t)]
    return suit


def lamp(back):
    """Small round light set in a plate."""
    def paint(face, x, y, w, h):
        return CYAN if face == "front" and 0 < x < w - 1 and 0 < y < h - 1 else back(face, x, y, w, h)
    return paint


def mark46():
    """Bleeding edge before its time: dark red and silver, gold kept for the face, small lights all over."""
    p = PAL["mark46"]
    r, s = plate(hexc(p["red"]), 81), plate(hexc(p["silver"]), 82)
    suit = of("mark46", "red", "silver")
    suit["head"] = of("mark46")["head"]
    suit["chest"] += [
        Box("body", -4.2, 1.2, -3.9, 1.5, 1.5, 0.5, lamp(s)), Box("body", 2.7, 1.2, -3.9, 1.5, 1.5, 0.5, lamp(s)),
        Box("body", -3.6, 9.2, -3.1, 1.5, 1.5, 0.5, lamp(r)), Box("body", 2.1, 9.2, -3.1, 1.5, 1.5, 0.5, lamp(r)),
        Box("body", -4.6, 0, -2.4, 9, 1, 1, s),
        Box("arm", -2.2, -1.2, -3.2, 1.5, 1.5, 0.5, lamp(r)), Box("arm", -4, 4.6, -1.5, 1, 4, 3, s),
    ]
    suit["legs"] += [Box("leg", -1, 2.2, -3.2, 1.5, 1.5, 0.5, lamp(s))]
    suit["feet"] += [Box("leg", -1, 7.2, -3.3, 1.5, 1.5, 0.5, lamp(r))]
    return suit


def mark47():
    """Red shoulders and chest over a gold body, silver at the joints."""
    p = PAL["mark47"]
    r, g, s = plate(hexc(p["red"]), 83), plate(hexc(p["gold"]), 84), plate(hexc(p["silver"]), 85)
    red, gold = of("mark47"), of("mark47", "gold", "silver")
    suit = {"head": red["head"], "legs": gold["legs"], "feet": red["feet"],
            "chest": [b for b in red["chest"] if b.part == "body"] + [b for b in gold["chest"] if b.part == "arm"]}
    suit["chest"] += [
        Box("arm", -4.7, -2.8, -2.5, 5, 2.5, 5, r, rot=(0, 0, -6)), Box("arm", -4, 1.4, -1.5, 1, 2, 3, s),
        Box("body", -4.3, 4.6, -3.2, 1, 4, 1, s, rot=(0, 0, -10)), Box("body", 3.3, 4.6, -3.2, 1, 4, 1, s, rot=(0, 0, 10)),
    ]
    suit["legs"] += [Box("leg", -2.9, 1, -1.5, 1, 4, 3, r)]
    return suit


def mark50():
    """Nanotech: one skin without joints, dark red with thin gold lines, a wide housing on the chest."""
    p = PAL["mark50"]
    red, gold, silver = (hexc(p[k]) for k in ("red", "gold", "silver"))
    r, g = plate(red, 91), plate(gold, 92)
    suit = of("mark50")
    suit["head"] = of("mark50")["head"]
    base = of("mark50", "red", "red")
    suit["legs"], suit["feet"] = base["legs"], base["feet"]
    suit["chest"] = [b for b in base["chest"] if b.part == "arm" or b.size not in ((2.5, 1.5, 1), (2, 1.5, 1))]
    suit["chest"] += [
        Box("body", -4.4, 0.4, -3.5, 0.5, 6.5, 1, g, rot=(0, 0, -16)), Box("body", 3.9, 0.4, -3.5, 0.5, 6.5, 1, g, rot=(0, 0, 16)),
        Box("body", -3, 6.8, -3, 0.5, 4.5, 1, g, rot=(0, 0, -12)), Box("body", 2.5, 6.8, -3, 0.5, 4.5, 1, g, rot=(0, 0, 12)),
        Box("body", -3, 1, -3.7, 6, 0.5, 0.5, g), Box("body", -2, 5.6, -3.7, 4, 0.5, 0.5, g),
        Box("arm", -3.9, -1, -0.5, 0.5, 9, 1, g), Box("arm", -1.5, 1, -2.9, 1, 6, 0.5, g),
    ]
    suit["legs"] += [Box("leg", -0.5, 0.6, -3, 1, 5, 0.5, g), Box("leg", -2.7, 0.6, -0.5, 0.5, 5.5, 1, g)]
    suit["feet"] += [Box("leg", -0.5, 6.4, -3, 1, 4, 0.5, g)]
    return suit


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
    """Cave-built scrap iron: slabs, rivets, weld seams, rust; no symmetry of plates, no elegance."""
    p = PAL["mark1"]
    iron, dark, rust, rivet = (hexc(p[k]) for k in ("scrap_iron", "scrap_shade", "rust", "rivet"))
    iron, rivet = shade(iron, 1.5), shade(rivet, 1.9)

    def slab(seed, tone=1.0):
        def paint(face, x, y, w, h):
            c = metal(shade(iron, tone), x, y, seed, 0.10)
            if noise(x // 2, y // 3, seed + 40) > 0.72:
                c = shade(rust, 1.0 + 0.2 * noise(x, y, seed))
            if face == "top":
                return shade(c, 1.15)
            if face == "bottom":
                return shade(c, 0.6)
            if w > 4 and h > 4 and x in (1, w - 2) and y in (1, h - 2):
                return rivet
            if x in (0, w - 1) or y in (0, h - 1):
                return shade(c, 0.66)
            return c
        return paint

    a, b, c, d = slab(1), slab(2, 0.86), slab(3, 1.12), slab(4, 0.62)

    def face_plate(face, x, y, w, h):
        """Welded mask: two rectangular eye slits and a breathing grille."""
        if face != "front":
            return shade(iron, 0.7)
        m = min(x, w - 1 - x)
        if y in (5, 6) and 2 <= m <= 5:
            return EYE if y == 5 else shade(EYE, 0.8)
        if y in (4, 7) and 1 <= m <= 5:
            return dark
        if y >= 11 and y % 2 == 1 and m >= 3:
            return dark
        return slab(5, 1.05)(face, x, y, w, h)

    def tube(face, x, y, w, h):
        return shade(hexc("#6B4A32"), 1.15 if (x + y) % 3 == 0 else 0.85)

    head = [
        Box("head", -4, -8, -4, 8, 8, 8, slab(6), grow=(0.8, 0.7, 0.8)),
        Box("head", -4, -7.4, -5.6, 8, 8, 1, face_plate),
        Box("head", -4.5, -8.9, -5.2, 9, 1.5, 2, b),
        Box("head", -5.4, -6, -2, 1, 4, 4, d), Box("head", 4.4, -6, -2, 1, 4, 4, d),
        Box("head", -1, -9.4, -3, 2, 1, 7, b),
        Box("head", -4.5, -1.2, -5, 9, 2, 1, d),
    ]

    def torso(face, x, y, w, h):
        if face == "front" and 6 <= x <= 9 and 5 <= y <= 8:
            return REACTOR_OFF
        return slab(7, 0.8)(face, x, y, w, h)

    chest = [
        Box("body", -4, 0, -2, 8, 12, 4, torso, grow=(0.8, 0.3, 0.8)),
        Box("body", -5, 0, -3.7, 3, 6, 1.5, a, rot=(0, 5, 0)), Box("body", 2, 0, -3.7, 3, 6, 1.5, c, rot=(0, -5, 0)),
        Box("body", -2, 0, -3.5, 4, 1.5, 1, b), Box("body", -2, 5, -3.5, 4, 1.5, 1, b),
        Box("body", -4.5, 6.3, -3.4, 9, 2.5, 1, c), Box("body", -4, 8.9, -3.2, 8, 2, 1, a),
        Box("body", -4, 1, 2.6, 8, 8, 2, b),                                # fuel pack
        Box("body", -3.5, 0, 3.2, 2, 9, 2, d), Box("body", 1.5, 0, 3.2, 2, 9, 2, d),
        Box("body", -5.2, 6, -2.5, 1, 4, 1, tube), Box("body", 4.2, 6, -2.5, 1, 4, 1, tube),
    ]

    def sleeve(face, x, y, w, h):
        if face == "bottom":
            return dark
        return dark if 9 <= y <= 11 or y >= 21 else slab(8)(face, x, y, w, h)

    def nozzle(face, x, y, w, h):
        return BLACK if face == "bottom" else shade(hexc("#6B4A32"), 0.9) if y % 3 == 0 else dark

    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.6),
        Box("arm", -4.8, -3.6, -3, 5.5, 4, 6, a, rot=(0, 0, -4)),
        Box("arm", -4.2, -4.4, -2, 4, 1, 4, b),
        Box("arm", -4.2, 4, -3, 6, 5, 6, c),                                # oversized forearm
        Box("arm", -4.8, 3.5, -1, 1, 6, 2, d),
        Box("arm", -2, 5, -4.2, 2, 6, 1.5, nozzle),                         # flamethrower barrel
        Box("arm", -3.2, 9.0, -2.5, 4.5, 1.5, 5, b),
    ]

    def hips(face, x, y, w, h):
        return None if y < 17 or face == "top" else slab(9, 0.7)(face, x, y, w, h)

    def leg(face, x, y, w, h):
        return dark if face in ("top", "bottom") or 10 <= y <= 12 else slab(10)(face, x, y, w, h)

    legs = [
        Box("body", -4, 0, -2, 8, 12, 4, hips, grow=0.5),
        Box("body", -2, 9.5, -3.2, 4, 3.5, 1, b),
        Box("leg", -2, 0, -2, 4, 12, 4, leg, grow=0.45),
        Box("leg", -2.2, 0.4, -3.1, 4, 4.5, 1, a),
        Box("leg", -3.2, 0, -2, 1, 5, 4, c),
        Box("leg", -2, 5, -3.3, 4, 2, 1.5, b),
    ]

    def boot(face, x, y, w, h):
        if face == "top" or y < 13 and face != "bottom":
            return None
        return BLACK if face == "bottom" else slab(11)(face, x, y, w, h)

    boots = [
        Box("leg", -2, 0, -2, 4, 12, 4, boot, grow=(0.6, 0.02, 0.6)),
        Box("leg", -2.4, 6.8, -3.2, 4.5, 3, 1, c),
        Box("leg", -2.8, 9.6, -3.9, 5.5, 2.5, 3, a),
        Box("leg", -3.4, 7, -1, 1, 4, 2, d),
        Box("leg", -1, 7, 2.2, 2, 4, 1.5, d),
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


def main():
    for name, build in SUITS.items():
        slots = build()
        boxes = [b for bs in slots.values() for b in bs]
        height = pack(boxes)
        res = PX * SCALE
        width, tall = ATLAS_W * res, height * res
        px = [[CLEAR] * width for _ in range(tall)]
        for b in boxes:
            b.tex = {}
            hd = getattr(b.paint, "fine", False)
            shiny = name.startswith(METAL) or getattr(b.paint, "metal", False)
            for face, rect in b.faces().items():
                w, h = (int(c * (res if hd else PX)) for c in rect[2:])
                art = np.array([[b.paint(face, x, y, w, h) or CLEAR for x in range(w)] for y in range(h)], float).reshape(h, w, 4)
                b.tex[face] = art = finish(art, face, shiny, [*GLOWING, *GLOWS_AS, REACTOR_OFF], hd)
                u, v = int((rect[0] + b.uv[0]) * res), int((rect[1] + b.uv[1]) * res)
                for y, row in enumerate(art.astype(int).tolist()):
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
        if name == "mark42":    # comes apart, see SuitParts: the wrist is 4 units below the shoulder
            arms = [b for b in slots["chest"] if b.part == "arm"]
            icons = {"torso": ([b for b in slots["chest"] if b.part == "body"], lambda side, y: True)}
            for which, side in (("right", 1), ("left", -1)):
                icons[which + "_arm"] = (arms, lambda s, y, side=side: s == side and y < 4)
                icons[which + "_glove"] = (arms, lambda s, y, side=side: s == side and y >= 4)
            for part, (bs, keep) in icons.items():
                write_png(ASSETS / "textures" / "item" / f"mark42_{part}.png", 32, 32, item_icon(bs, keep=keep))
        path = ASSETS / "suit_models" / f"{name}.json"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(model, indent=1) + "\n", encoding="utf-8")
        print(name, len(boxes), "boxes, atlas", width, "x", tall)


if __name__ == "__main__":
    main()
