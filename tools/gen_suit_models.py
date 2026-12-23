"""3D suit models: geometry AND texture of the worn armour, from one description.

Each suit is a list of boxes attached to the vanilla humanoid parts (right limbs only: left ones are mirrored).
Outputs, per suit:
    assets/mcu/suit_models/<suit>.json                 boxes by slot and part, read by client SuitModelLoader
    assets/mcu/textures/entity/suit/<suit>.png         packed texture, 2 texels per model unit
    assets/mcu/textures/entity/suit/<suit>_emissive.png  what glows in the dark (eyes, repulsors)

Units are model pixels (1/16 block), relative to the part's pivot: -y is up, -z is the front, -x the wearer's right.
Base boxes keep the vanilla limb sizes and reuse the painters of gen_suit_textures.py.
Usage: python tools/gen_suit_models.py
"""
import json
import math

from gen_placeholder_textures import CLEAR, ROOT, write_png
from gen_suit_textures import ARC, BLACK, CYAN, EYE, PAL, TI, TI_DARK, Mark3, hexc, metal, noise, shade

ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu"
PX = 2                      # texels per unit; box sizes must be multiples of 1/PX
ATLAS_W = 128               # units
GLOWING = {EYE, ARC, CYAN}  # exact colours copied to the emissive texture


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

    def mask(face, x, y, w, h):
        """Gold faceplate, 7 x 6 units = 14 x 12 texels: slanted glowing eyes, cheek and mouth lines."""
        if face != "front":
            return shade(gold, 0.8)
        m = min(x, w - 1 - x)                   # distance to the nearest side: symmetric drawing
        if (y == 4 and 2 <= m <= 5) or (y == 3 and m == 2):
            return EYE
        if (y == 3 and 3 <= m <= 5) or (y == 2 and m == 2) or (y == 5 and 3 <= m <= 5):
            return shade(gold, 0.55)            # eye sockets
        if y >= 7 and m == 2 + (y - 7) // 3:
            return shade(gold, 0.72)            # cheek seams
        c = metal(gold, x, y, 6, 0.04)
        return shade(c, 1.12) if y <= 1 else shade(c, 0.85) if m == 0 else c

    def chin(face, x, y, w, h):
        if face == "front" and y == 1 and 2 <= x < w - 2:
            return shade(gold, 0.5)             # mouth slit
        return plate(gold, 7)(face, x, y, w, h)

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
            return shade(CYAN, 0.35)                                        # reactor off (armour stands)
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
        return shade(CYAN, 0.35) if face == "front" else k(face, x, y, w, h)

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
            return shade(CYAN, 0.35)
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


SUITS = {"prototype_rig": prototype_rig, "mark1": mark1, "mark2": mark2, "mark3": mark3,
         "mark4": mark4, "mark5": mark5, "mark6": mark6, "mark7": mark7,
         "mark8": mark8, "mark9": mark9, "mark10": mark10,
         "mark42": mark42, "mark43": mark43, "mark44": mark44, "cloak_of_levitation": cloak}
PIECES = {"head": "helmet", "chest": "chestplate", "legs": "leggings", "feet": "boots"}
PIVOTS = {"head": [(0, 0, 1)], "body": [(0, 0, 1)], "arm": [(-5, 2, 1), (5, 2, -1)], "leg": [(-1.9, 12, 1), (1.9, 12, -1)]}


def item_icon(boxes, size=32, keep=lambda side, y: True):
    """Inventory icon: the piece itself seen from the front (orthographic, nearest face wins), with a dark outline."""
    texels = []             # x0, y0, x1, y1, depth, colour
    for b in boxes:
        x, y, z = b.pos
        w, h, _ = b.size
        for px, py, side in PIVOTS[b.part]:
            cols, rows = int(w * PX), int(h * PX)
            for j in range(rows):
                for i in range(cols):
                    c = b.paint("front", i, j, cols, rows)
                    if not c or c[3] == 0:
                        continue
                    if not keep(side, y + j / PX):
                        continue
                    left = side * (x + i / PX) if side > 0 else -(x + (i + 1) / PX)
                    texels.append((px + left, py + y + j / PX, z - b.grow[2], c))
    x0, x1 = min(t[0] for t in texels), max(t[0] for t in texels) + 1 / PX
    y0, y1 = min(t[1] for t in texels), max(t[1] for t in texels) + 1 / PX
    scale = (size - 3) / max(x1 - x0, y1 - y0)
    ox, oy = (size - (x1 - x0) * scale) / 2, (size - (y1 - y0) * scale) / 2
    img, depth = [[CLEAR] * size for _ in range(size)], [[1e9] * size for _ in range(size)]
    for tx, ty, tz, c in texels:
        u0, v0 = ox + (tx - x0) * scale, oy + (ty - y0) * scale
        for v in range(math.floor(v0), math.ceil(v0 + scale / PX)):
            for u in range(math.floor(u0), math.ceil(u0 + scale / PX)):
                if 0 <= u < size and 0 <= v < size and tz < depth[v][u]:
                    img[v][u], depth[v][u] = c, tz
    def pixel(x, y):
        if img[y][x][3]:
            return img[y][x]
        near = any(0 <= x + i < size and 0 <= y + j < size and img[y + j][x + i][3] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        return (20, 20, 24, 255) if near else CLEAR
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


def main():
    for name, build in SUITS.items():
        slots = build()
        boxes = [b for bs in slots.values() for b in bs]
        height = pack(boxes)
        px = [[CLEAR] * (ATLAS_W * PX) for _ in range(height * PX)]
        for b in boxes:
            for face, rect in b.faces().items():
                u, v, w, h = (int(c * PX) for c in rect)
                u, v = u + b.uv[0] * PX, v + b.uv[1] * PX
                for y in range(h):
                    for x in range(w):
                        px[v + y][u + x] = b.paint(face, x, y, w, h) or CLEAR
        tex = ASSETS / "textures" / "entity" / "suit"
        write_png(tex / f"{name}.png", ATLAS_W * PX, height * PX, lambda x, y: px[y][x])
        write_png(tex / f"{name}_emissive.png", ATLAS_W * PX, height * PX,
                  lambda x, y: px[y][x] if px[y][x] in GLOWING else CLEAR)
        model = {"texture_size": [ATLAS_W, height], "slots": {}}
        for slot, bs in slots.items():
            parts = model["slots"].setdefault(slot, {})
            for b in bs:
                parts.setdefault(b.part, []).append(b.to_json())
        for slot, bs in slots.items():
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
        print(name, len(boxes), "boxes, atlas", ATLAS_W * PX, "x", height * PX)


if __name__ == "__main__":
    main()
