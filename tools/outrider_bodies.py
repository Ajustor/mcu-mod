"""The bodies of the Outriders, of their two lieutenants and of the ship they fall in, with the painters of the suits and of Hela's army.

Outputs: mob_models/<body>.json (joints, read by client JointedModel) and textures/entity/outriders/<body>.png with <body>_glow.png.
Usage: python tools/outrider_bodies.py [body...]     -> build/outriders.png, each of them from four sides, next to Hela and Ultron
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import hela_bodies as h  # noqa: E402
from gen_suit_models import CLEAR, Box, hexc, noise, pair, panel, rect, seam, shade  # noqa: E402
from hela_bodies import Joint, bone, both, hide, rag  # noqa: E402
from suit_finish import fine, near  # noqa: E402
from ultron_bodies import lines  # noqa: E402

EMBER = hexc("#FF8A3D")         # what they are driven by: the plugs along the spine, the throat
BLUE = hexc("#8FE0FF")          # the light of the spear of Proxima
h.OUT = g.ASSETS / "textures" / "entity" / "outriders"
h.LINE, h.GREEN = EMBER, BLUE
UNIT = h.UNIT


def blend(a, b, t):
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a[:3], b[:3])) + (255,)


def sinew(colour, seed=0, pale=None, veins=0, light=1.0, **faces):
    """Wet skin drawn tight over muscle: fibres along the limb, a sheen down the middle, dark where two muscles meet."""
    drawn, pale = g.drawings(faces), pale or shade(colour, 1.7)

    @fine
    def paint(face, x, y, w, hh):
        c = drawn(face, x, y, w, hh)
        if c is not g.BARE:
            return c
        if face in ("top", "bottom"):
            return shade(colour, light * (1.18 if face == "top" else 0.55) + 0.08 * noise(x // 2, y // 2, seed))
        u, v = (x + 0.5) / w, (y + 0.5) / hh
        bow = x + 1.6 * math.sin(v * math.pi) * (1 if u > 0.5 else -1)                       # the fibres spread in the middle
        fibre = 0.5 + 0.5 * math.sin(bow * 1.9 + seed)
        c = shade(colour, light * (0.80 + 0.26 * fibre + 0.24 * math.sin(u * math.pi) - 0.16 * v + 0.05 * noise(x, y // 5, seed)))
        if abs(u - 0.36 - 0.05 * math.sin(v * 5 + seed)) < 0.045 and 0.10 < v < 0.72 and noise(x // 2, y // 3, seed + 4) > -0.5:
            return blend(c, pale, 0.45)                                                      # the wet light
        for k in range(veins):
            at = (0.25 + 0.5 * k / max(1, veins - 1 or 1)) * w + 1.6 * math.sin(y * 0.33 + seed + k * 2)
            if abs(x - at) < 0.7:
                return shade(c, 0.72)
        return c
    return paint


def chitin(colour, seed=0, rim=None, ridge=True, light=1.0, **faces):
    """A plate that grew: rings along its lower edge, a crest down the middle, chips."""
    drawn, rim = g.drawings(faces), rim or shade(colour, 1.75)

    @fine
    def paint(face, x, y, w, hh):
        c = drawn(face, x, y, w, hh)
        if c is not g.BARE:
            return c
        if face == "bottom":
            return shade(colour, 0.5)
        u, v = abs((x + 0.5) / w - 0.5) * 2, (y + 0.5) / hh
        if min(w, hh) > 5:
            edge = hh - 1 - y - 0.10 * w * (1 - u) ** 2 * 0
            if edge < 1.2 or x in (0, w - 1) and face != "top":
                return blend(colour, rim, 0.55 + 0.25 * noise(x // 2, y // 2, seed))
        ring = (y + int(2.6 * u * u * 2) + seed) % 5
        c = shade(colour, light * (1.16 - 0.30 * v + (0.14 if ring == 0 else -0.10 if ring == 4 else 0) + 0.07 * noise(x // 2, y // 2, seed)))
        if ridge and u < 0.12 + 1.0 / w:
            return shade(c, 1.38)
        return shade(c, 0.55) if noise(x // 2, y // 2, seed + 7) > 0.93 else c
    paint.metal = True
    return paint


def tooth(seed=0, colour=None):
    base = colour or hexc("#D9CFB2")

    @fine
    def paint(face, x, y, w, hh):
        return shade(base, 1.05 - 0.45 * (1 - (y + 0.5) / hh) * 0 + 0.06 * noise(x, y, seed) - (0.25 if face in ("back", "bottom") else 0) - (0.18 if y % 4 == 3 else 0))
    paint.raw = True
    return paint


# ---------------------------------------------------------------------------------------------------------------- the Outrider
FLESH, BELLY, SHELL, RIM = hexc("#4A474F"), hexc("#75655F"), hexc("#20232B"), hexc("#6A7080")
GUM, STEEL, CLAW, PIT = hexc("#6E2529"), hexc("#565B63"), hexc("#A79C84"), hexc("#0D0C10")


def round_limb(colour, seed=0, light=1.0, bands=True):
    """The same skin on something thin and round: lit along one side, creased across where it bends. Lengths run into one another."""
    @fine
    def paint(face, x, y, w, hh):
        if face in ("top", "bottom"):
            return shade(colour, 0.8 * light)
        side = {"front": 1.05, "left": 0.92, "right": 1.12, "back": 0.78}[face]
        u = (x + 0.5) / w
        c = shade(colour, light * side * (0.80 + 0.34 * math.sin(u * math.pi) + 0.10 * math.sin(x * 2.1 + seed) + 0.05 * noise(x, y // 4, seed)))
        if bands and noise(0, y // 2, seed) > 0.62:
            return shade(c, 0.78)
        return c
    paint.raw = True
    return paint


def talon(seed=0):
    """Dark at the root, pale at the point."""
    @fine
    def paint(face, x, y, w, hh):
        return shade(CLAW, (0.72 if face in ("back", "bottom", "left") else 1.0) + 0.08 * noise(x, y, seed))
    paint.raw = True
    return paint


def curve(part, points, wide, paint, steps=3, deep=None, side=1):
    """Something that gets thinner and thinner, through these points."""
    return g.horn_line(part, points, wide, deep or wide, paint, side, steps=steps)


def outrider():
    """Six limbs, no eyes: two long arms that carry it, two shorter ones that seize, the legs of something that jumps. Shoulders at 20 units."""
    f = lambda seed, light=1.0, **k: sinew(FLESH, seed, light=light, **k)
    c = lambda seed, light=1.0, **k: chitin(SHELL, seed, RIM, light=light, **k)
    dark, lit = shade(FLESH, 0.45), shade(FLESH, 1.5)
    r = lambda seed, light=1.0: round_limb(FLESH, seed, light)

    ribs = [("line", dark, 1.2 + 1.55 * k, 1.4 + 0.25 * k, 0.6 + 1.55 * k, 6.8 - 0.35 * k, 0.24) for k in range(5)] + [("line", lit, 1.6 + 1.55 * k, 1.8 + 0.25 * k, 1.05 + 1.55 * k, 5.8 - 0.35 * k, 0.12) for k in range(5)]
    # ---- chest: deep, narrow, higher than the hips
    chest = [
        Box("chest", -3.25, -3.5, -4.5, 6.5, 8, 8.5, f(1, right=ribs, left=[(k, c0, 8.5 - a, b, 8.5 - d, e, t) for k, c0, a, b, d, e, t in ribs])),
        Box("chest", -2.5, -4.2, -4.4, 5, 9.5, 8.5, f(2, 0.95)), Box("chest", -3.75, -2.2, -3.8, 7.5, 5, 7, f(3, 1.05, right=[(k, c0, a - 0.7, b - 1.3, d - 0.7, min(e - 1.3, 4.6), t) for k, c0, a, b, d, e, t in ribs], left=[(k, c0, 7.7 - a, b - 1.3, 7.7 - d, min(e - 1.3, 4.6), t) for k, c0, a, b, d, e, t in ribs])),
        Box("chest", -1.75, 4.4, -4.0, 3.5, 1.5, 7.5, sinew(BELLY, 4, light=0.9)),
        # The breast: two bundles that meet on a pale keel.
        *pair("chest", -3.3, -1.8, -6.2, 3, 5, 2.5, f(5, 1.12, front=lines(dark, (0.3, 3.6), (2.8, 4.6), width=0.15)), rot=(-14, 12, 8)), Box("chest", -0.75, -1.2, -6.8, 1.5, 6.5, 2, sinew(BELLY, 7, light=1.05, front=[("line", shade(BELLY, 0.5), 0, 1.1 + 1.2 * k, 1.5, 1.1 + 1.2 * k, 0.12) for k in range(5)]), rot=(-16, 0, 0)),
    ]
    # The bundles from the neck to the shoulder.
    chest += pair("chest", -4.9, -4.4, -5.0, 3, 4, 4.5, f(8, 1.15), rot=(4, 8, 28)) + pair("chest", -4.3, -1.4, 0.0, 1.5, 5, 4.5, f(10, 0.95), rot=(0, -6, 10))
    chest += pair("chest", -4.6, -5.3, -4.4, 2.5, 1, 4, c(12), rot=(6, 6, -14)) + pair("chest", -3.1, -5.0, -0.6, 2, 1, 4, c(14, 0.95), rot=(-6, 0, -30))
    # ---- the spine: plates one over the other, each ending in a hook, and what drives it, screwed in between
    plug = panel(STEEL, top=[("disc", seam(STEEL), 0.75, 0.75, 0.62), ("disc", EMBER, 0.75, 0.75, 0.40)], around=[rect(EMBER, 0.5, 0.3, 1.0, 0.6)])
    spine = []
    for k in range(6):
        y, z = -0.2 + 0.055 * k * k, -5.4 + 2.6 * k
        spine += [Box("spine", -1.25, y - 0.9, z, 2.5, 1, 3, c(20 + k, 1.15), rot=(16, 0, 0))]
        spine += curve("spine", [(0, y - 0.4, z + 0.8), (0, y - 2.0 + 0.1 * k, z + 1.8), (0, y - 3.0 + 0.2 * k, z + 3.6)], (1.1, 0.25), round_limb(SHELL, 26 + k, 1.6, False), steps=2)
        if k in (1, 2, 3):
            spine += pair("spine", -2.5, y - 0.35, z + 1.4, 1.5, 1, 1.5, plug, rot=(0, 0, -24))
    # ---- waist, thin, and hips
    rump = [
        Box("rump", -2.25, -3.2, -2.6, 4.5, 5.5, 7.5, f(31, 0.92, sides=lines(dark, (0.8, 0.4), (2.4, 5.2), width=0.16) + lines(dark, (2.8, 0.4), (4.4, 5.2), width=0.16) + lines(dark, (4.8, 0.4), (6.4, 5.2), width=0.16))),
        Box("rump", -1.5, 1.7, -2.6, 3, 1.5, 7, sinew(BELLY, 32, light=0.8)),
        Box("rump", -3.0, -3.6, 3.2, 6, 6, 4.5, f(33)), Box("rump", -2.25, -4.1, 4.0, 4.5, 5.5, 4.5, f(34, 0.95, back=lines(dark, (2.25, 0), (2.25, 5.5), width=0.2))),
        Box("rump", -1.75, -4.7, 3.2, 3.5, 1, 4, c(35), rot=(-14, 0, 0)), Box("rump", -1.25, -3.9, 6.8, 2.5, 1, 2.5, c(36, 1.1), rot=(-40, 0, 0)),
    ]
    rump += pair("rump", -3.6, -3.4, 3.6, 1.5, 4, 4, f(37, 1.1), rot=(-6, 0, 12)) + curve("rump", [(0, -2.6, 8.2), (0, -1.6, 9.8), (0, -1.9, 11.4)], (1.6, 0.3), round_limb(SHELL, 39, 1.5, False))

    # ---- neck and head: no eyes; a helmet of bone drawn back, and all the rest is mouth
    neck = [Box("neck", -1.75, -2.2, -4.8, 3.5, 4, 6.5, f(41, 1.05, sides=lines(dark, (0, 0.8), (6.5, 2.0), width=0.15) + lines(dark, (0, 2.4), (6.5, 3.2), width=0.15))), Box("neck", -1.0, 1.2, -4.6, 2, 1.5, 6, sinew(BELLY, 42, bottom=[("line", shade(BELLY, 0.5), 0, 1 + 1.2 * k, 2, 1 + 1.2 * k, 0.12) for k in range(5)]))]
    neck += pair("neck", -2.7, -1.6, -3.8, 1.5, 3.5, 5.5, f(44, 1.15), rot=(6, -8, 14)) + [Box("neck", -1.0, -2.9, -3.8 + 2.2 * k, 2, 1, 2.5, c(46 + k, 1.1), rot=(14, 0, 0)) for k in range(2)]

    @fine
    def mask(face, x, y, w, hh):
        """Smooth bone where eyes should be: only their hollows, grown over, and the pits it hears with."""
        a, b, m = (x + 0.5) / UNIT, (y + 0.5) / UNIT, abs((x + 0.5) / UNIT - w / UNIT / 2)
        if face == "front":
            hollow = ((m - 1.35) / 0.85) ** 2 + ((b - 1.35 + (m - 1.3) * 0.45) / 0.5) ** 2
            if hollow < 1:
                return shade(SHELL, 0.5 if hollow > 0.35 else 0.75)
            if hollow < 1.7:
                return shade(SHELL, 1.7)
            if m < 0.25:
                return shade(SHELL, 1.8 - 0.25 * b)
        if face in ("right", "left"):
            fwd = w / UNIT - a if face == "right" else a
            far = min(math.hypot(fwd - 1.5 - 1.2 * k, b - 1.7 + 0.22 * k) for k in range(3))
            if far < 0.36:
                return PIT
            if far < 0.56:
                return shade(SHELL, 1.8)
            if abs(b - 0.7 + 0.1 * fwd) < 0.12:
                return shade(SHELL, 0.55)
        if face == "top" and abs(m - 1.0) < 0.12:
            return shade(SHELL, 0.6)
        return shade(SHELL, 1.25 - 0.10 * b + 0.08 * noise(x // 2, y // 2, 50)) if face != "bottom" else PIT
    mask.metal = True
    gum = sinew(GUM, 52)
    head = [
        Box("head", -2.25, -3.0, -4.6, 4.5, 3, 5, mask), Box("head", -1.75, -3.6, -3.8, 3.5, 1, 5, c(53, 1.25), rot=(8, 0, 0)), Box("head", -1.25, -3.9, -0.6, 2.5, 1, 4, c(54, 1.15), rot=(12, 0, 0)),
        # The muzzle: skin drawn back over the gums, nostrils cut in the bone.
        Box("head", -1.75, -2.0, -6.8, 3.5, 1.5, 3, chitin(SHELL, 55, RIM, light=1.2, front=[("poly", PIT, [(0.6, 1.2), (1.3, 0.4), (1.4, 1.2)]), ("poly", PIT, [(2.9, 1.2), (2.2, 0.4), (2.1, 1.2)])]), rot=(16, 0, 0)),
        Box("head", -1.75, -0.6, -6.9, 3.5, 1, 6.5, gum), Box("head", -1.25, 0.2, -6.4, 2.5, 0.5, 6, panel(PIT)),
    ]
    head += pair("head", -2.4, -1.4, -6.2, 1, 1.5, 6, f(56, 1.2, right=lines(dark, (0.6, 0.2), (1.6, 1.4), width=0.12) + lines(dark, (2.0, 0.2), (3.0, 1.4), width=0.12)), rot=(5, 6, 0))
    # The horns of the helmet, back along the neck, and hooks at the corners of the mouth.
    for side in (1, -1):
        head += curve("head", [(-1.9, -2.4, -2.0), (-2.7, -2.8, 0.6), (-2.6, -3.2, 3.2), (-1.9, -4.0, 5.4)], (1.6, 0.3), round_limb(SHELL, 58, 1.7, False), side=side) + curve("head", [(-2.3, -1.2, -1.4), (-3.2, -0.2, 0.4), (-3.1, 0.6, 2.4)], (1.3, 0.25), round_limb(SHELL, 59, 1.5, False), side=side)
        head += curve("head", [(-2.3, 0.0, -4.0), (-3.0, 1.0, -5.4), (-2.4, 2.0, -7.0)], (0.9, 0.2), talon(60), steps=2, side=side)
        for k, (x, z, long) in enumerate(((-0.35, -6.9, 1.2), (-1.0, -6.8, 2.2), (-1.6, -6.4, 1.3), (-1.75, -5.2, 1.9), (-1.75, -4.1, 1.2), (-1.75, -3.1, 1.6), (-1.75, -2.2, 0.9))):
            head += g.horn_line("head", [(x, 0.1, z), (x * 1.04, 0.2 + long, z + 0.35)], (0.52, 0.12), (0.52, 0.12), tooth(62 + k), side, steps=2 if long > 1.7 else 1, bend=False)
    jaw = [
        Box("jaw", -1.5, 0.2, -5.6, 3, 1, 6, sinew(BELLY, 71, light=0.9, front=lines(shade(BELLY, 0.45), (1.5, 0), (1.5, 1), width=0.15))), Box("jaw", -1.25, -0.1, -5.4, 2.5, 0.5, 5.5, panel(PIT)), Box("jaw", -1.0, 0.9, -5.0, 2, 1, 3.5, c(73, 1.1)),
        Box("jaw", -0.75, -0.6, -4.6, 1.5, 0.5, 4, sinew(hexc("#8A3B40"), 72, top=[("line", hexc("#3F1518"), 0.75, 0, 0.75, 4, 0.12)]), rot=(6, 0, 0)), Box("jaw", -0.75, -1.2, -1.0, 1.5, 1.5, 0.5, lambda *a: EMBER),
        *pair("jaw", -1.9, -0.4, -5.3, 0.5, 1.5, 5, gum), *pair("jaw", -2.3, -0.9, -1.6, 1, 2, 2.5, c(74, 1.0), rot=(-16, 0, 6)),
    ]
    for side in (1, -1):
        for k, (x, z, long) in enumerate(((-0.35, -5.6, 1.0), (-0.95, -5.6, 1.9), (-1.45, -5.1, 1.1), (-1.6, -4.0, 1.6), (-1.6, -2.9, 1.0), (-1.6, -2.0, 1.2))):
            jaw += g.horn_line("jaw", [(x, 0.0, z), (x * 1.05, -long, z + 0.25)], (0.5, 0.12), (0.5, 0.12), tooth(80 + k), side, steps=2 if long > 1.7 else 1, bend=False)

    # ---- limbs: bundles of muscle at the top, bone at the end of them
    def hand(part, y, size, fingers, seed, reach, joints=1):
        """Long fingers that take hold of a wall, each with its hooked claw. Forwards along -z."""
        out = [Box(part, -size / 2, y - 0.2, -size / 2, size, 1.5, size, f(seed)), Box(part, -size / 2 + 0.25, y - 0.7, -size / 2, size - 0.5, 1, size - 0.5, c(seed + 1, 1.1), rot=(10, 0, 0))]
        for k in range(fingers):
            a = (k - (fingers - 1) / 2) * 27
            way = np.array((math.sin(math.radians(a)), 0, -math.cos(math.radians(a))))
            at = lambda far, up: tuple(way * (size * 0.35 + far) + (0, y + 0.6 - up, 0))
            out += curve(part, [at(0, 0), at(reach * 0.5, 0.7), at(reach, 0.0)], (1.05, 0.8), r(seed + 2 + k, 1.15), steps=joints) + curve(part, [at(reach * 0.95, 0.1), at(reach * 1.35, 0.1), at(reach * 1.7, -0.9)], (0.7, 0.12), talon(seed + k), steps=1)
        return out
    arm = [
        Box("arm", -1.5, -1.8, -1.75, 3, 5, 3.5, f(90, veins=1)), Box("arm", -2.1, -2.2, -2.0, 1.5, 4.5, 4, f(91, 1.2), rot=(0, 0, 8)), Box("arm", -1.0, 0.4, -2.4, 2, 4, 1.5, f(92, 1.25), rot=(8, 0, 0)), Box("arm", -1.0, 0.2, 1.0, 2, 4.5, 1.5, f(93, 1.0), rot=(-6, 0, 0)),
        *curve("arm", [(0, 2, 0), (0, 5, 0.1), (0, 8.4, 0)], (2.8, 1.9), r(96, 1.0), steps=2),
        Box("arm", -2.6, -2.9, -1.75, 1.5, 2.5, 3.5, c(94, 1.15), rot=(0, 0, 14)), Box("arm", -2.7, -0.9, -1.5, 1, 2, 3, c(95, 1.05), rot=(0, 0, 8)),
        *curve("arm", [(-0.2, 7.6, 0.8), (-0.2, 7.2, 2.2), (-0.2, 5.8, 3.4)], (1.3, 0.2), round_limb(SHELL, 97, 1.6, False)),
    ]
    fore = [
        *curve("fore", [(0, -0.4, 0), (0, 3, 0.2), (0, 7.4, 0)], (2.0, 1.5), r(100), steps=2), Box("fore", -1.4, -0.4, -1.25, 2.5, 3.5, 2.5, f(101, 1.2)), Box("fore", -1.7, 0.0, -1.0, 1, 4.5, 2, c(102, 1.1), rot=(0, 0, -4)),
        Box("fore", -1.0, 5.4, -1.0, 2, 1, 2, panel(STEEL, around=[rect(seam(STEEL), 0, 0.4, 2, 0.55), rect(EMBER, 0.75, 0.3, 1.25, 0.7)]), grow=0.15),
    ] + hand("fore", 7.0, 2.5, 3, 104, 2.4, 2)
    for k in range(3):                                           # blades of bone behind the forearm
        fore += curve("fore", [(0, 1.0 + 1.6 * k, 0.8), (0, 0.4 + 1.6 * k, 2.0 - 0.2 * k), (0, -0.9 + 1.7 * k, 3.0 - 0.3 * k)], (0.9, 0.12), talon(103 + k), steps=2)
    small = [*curve("small", [(0, -0.6, 0), (0, 2.6, 0), (0, 5.6, 0)], (2.1, 1.4), r(112), steps=1), Box("small", -1.1, -1.2, -1.25, 2, 3, 2.5, f(113, 1.2)), Box("small", -1.6, -1.6, -1.0, 1, 2.5, 2, c(114, 1.1), rot=(0, 0, 10)), *curve("small", [(0, 5.0, 0.6), (0, 4.6, 1.6), (0, 3.6, 2.4)], (0.9, 0.2), round_limb(SHELL, 115, 1.6, False), steps=2)]
    grip = [*curve("grip", [(0, -0.3, 0), (0, 2.4, 0.1), (0, 5.4, 0)], (1.5, 1.0), r(118), steps=1), Box("grip", -0.9, -0.2, -0.75, 1.5, 2.5, 1.5, f(119, 1.2)), Box("grip", -1.2, 0.3, -0.75, 0.5, 3, 1.5, c(120, 1.1))] + hand("grip", 5.0, 1.5, 3, 122, 1.9)
    leg = [
        Box("leg", -1.75, -2.2, -2.25, 3.5, 5.5, 4.5, f(130, 1.1), rot=(-14, 0, 0)), Box("leg", -2.3, -2.4, -1.75, 1.5, 5, 3.5, f(131, 1.25), rot=(-14, 0, 8)), Box("leg", -1.25, 0.2, -3.2, 2.5, 5, 2, f(132, 1.2), rot=(-22, 0, 0)), Box("leg", -1.0, 0.4, 0.6, 2, 4.5, 2, f(133, 0.95), rot=(-26, 0, 0)),
        *curve("leg", [(0, 2, -0.6), (0, 4.6, -1.8), (0, 6.4, -2.5)], (2.8, 2.1), r(134)), Box("leg", -2.8, -2.6, -1.25, 1, 3, 2.5, c(135, 1.1), rot=(-14, 0, 14)), Box("leg", -1.0, 4.6, -4.2, 2, 2.5, 1, c(136, 1.2), rot=(-18, 0, 0)),
    ]
    shin = [*curve("shin", [(0, -0.4, 0), (0, 3, 0.4), (0, 6.6, 0.4)], (2.2, 1.4), r(138), steps=2), Box("shin", -1.0, -0.2, 0.3, 2, 3.5, 1.5, f(139, 1.2), rot=(8, 0, 0)), Box("shin", -0.75, 0.2, -1.4, 1.5, 4, 1, c(140, 1.1), rot=(4, 0, 0)), *curve("shin", [(0, 6.2, 0.8), (0, 5.8, 2.0), (0, 4.6, 3.0)], (1.2, 0.2), round_limb(SHELL, 141, 1.6, False), steps=2)]
    foot = [*curve("foot", [(0, -0.4, 0), (0, 1.8, 0.1), (0, 4.0, 0)], (1.6, 1.3), r(144), steps=1), Box("foot", -0.75, 0.4, -1.1, 1.5, 2.5, 1, c(146, 1.1))] + hand("foot", 3.6, 2.0, 3, 147, 2.2)
    return [
        Joint("body", None, (0, 9.5, 0), []), Joint("chest", "body", (0, -1, -4), chest), Joint("spine", "body", (0, -5.0, -2.6), spine), Joint("rump", "body", (0, 0, 3), rump),
        Joint("neck", "chest", (0, -1.8, -4.6), neck), Joint("head", "neck", (0, -0.4, -4.4), head), Joint("jaw", "head", (0, 0.9, -0.8), jaw),
        *both("arm", "chest", (-4.4, -1.8, -2.6), arm, other=False), *both("fore", "arm", (0, 8.2, 0), fore),
        *both("small", "chest", (-3.6, 2.0, 2.6), small, other=False), *both("grip", "small", (0, 5.4, 0), grip),
        *both("leg", "rump", (-2.7, -0.4, 5.6), leg, other=False), *both("shin", "leg", (0, 6.2, -2.4), shin), *both("foot", "shin", (0, 6.4, 0.4), foot),
    ]


# ---------------------------------------------------------------------------------------------------------------- Cull Obsidian
HIDE, HORN, BRONZE, PLATE, STRAP, CLOTH = hexc("#6A5F56"), hexc("#9A8E72"), hexc("#6A5636"), hexc("#34373C"), hexc("#2C2420"), hexc("#3B2426")


def sleek(colour, edge):
    """Polished horn: a pale line along one side, and nothing where its lengths meet."""
    @fine
    def paint(face, x, y, w, hh):
        if face in ("top", "bottom"):
            return colour
        u = (x + 0.5) / w
        return edge if face in ("front", "left") and x == 0 else shade(colour, {"front": 1.5, "right": 1.2, "left": 1.35, "back": 0.9}[face] - 0.6 * abs(u - 0.4))
    paint.raw = True
    return paint


def scales(colour, seed=0, light=1.0, size=4, **faces):
    """Thick skin: round scales of uneven size over folds, swollen in the middle of the limb."""
    drawn = g.drawings(faces)

    @fine
    def paint(face, x, y, w, hh):
        c = drawn(face, x, y, w, hh)
        if c is not g.BARE:
            return c
        if face == "bottom":
            return shade(colour, 0.55 * light)
        u = (x + 0.5) / w
        tone = light * (0.88 + 0.26 * math.sin(u * math.pi) - 0.12 * (y / hh) + 0.10 * noise(x // 6, y // 5, seed + 1))
        fold = (y + 2.2 * math.sin(x * 0.32 + seed)) % 13
        if fold < 1:
            return shade(colour, tone * 0.70)
        row = (y + seed) // size
        a, b = (x + (row % 2) * size // 2) % size, (y + seed) % size
        own = noise((x + (row % 2) * size // 2) // size, row, seed)
        if own < -0.35:                                          # smooth between the scales
            return shade(colour, tone * (0.94 + 0.05 * noise(x, y, seed)))
        if b == size - 1 and a in (1, 2) or b == size - 2 and a in (0, size - 1):
            return shade(colour, tone * 0.78)
        return shade(colour, tone * (1.20 + 0.08 * own if b == 0 and a in (1, 2) else 1.05))
    return paint


def forged(colour, seed=0, rim=None, **faces):
    """Heavy plate, hammered: dents, scratches, a pale worn edge."""
    drawn, rim = g.drawings(faces), rim or shade(colour, 1.6)

    @fine
    def paint(face, x, y, w, hh):
        c = drawn(face, x, y, w, hh)
        if c is not g.BARE:
            return c
        if face == "bottom":
            return shade(colour, 0.55)
        if (y == 0 or x in (0, w - 1)) and min(w, hh) > 5:
            return blend(colour, rim, 0.45 + 0.35 * noise(x // 3, y // 3, seed))
        n = noise(x // 3, y // 3, seed + 1)
        if n > 0.72:
            return shade(colour, 0.78)
        if (x * 2 + y * 3 + seed * 5) % 23 == 0 and noise(x // 6, y // 6, seed + 2) > 0:
            return shade(colour, 1.35)
        return shade(colour, 1 + 0.08 * n)
    paint.metal = True
    return paint


def rivets(colour, *at, r=0.3):
    return [("disc", seam(colour), x, y, r + 0.12) for x, y in at] + [("disc", shade(colour, 1.9), x, y, r) for x, y in at]


def giant():
    """Cull Obsidian, drawn at the size of a man and doubled: a neck as wide as the head, a beard of horn, one shoulder bare."""
    s = lambda seed, light=1.0, **k: scales(HIDE, seed, light, **k)
    m = lambda seed, **k: forged(PLATE, seed, **k)
    b = lambda seed, **k: forged(BRONZE, seed, hexc("#C49A58"), **k)
    leather, ds, dm = hide(STRAP, 401), shade(HIDE, 0.45), seam(PLATE)
    old = bone(HORN, 402)
    hips = [
        Box("hips", -4, -2.5, -2.5, 8, 4, 5, leather), Box("hips", -4.5, -2.8, -3, 9, 1.5, 6, hide(shade(STRAP, 1.4), 403, around=lines(BRONZE, (0, 0.25), (9, 0.25), width=0.1) + lines(BRONZE, (0, 1.25), (9, 1.25), width=0.1))),
        Box("hips", -1.5, -3.3, -3.6, 3, 2.5, 1, b(404, front=[("disc", seam(BRONZE), 1.5, 1.25, 1.0), ("disc", hexc("#8E2C1E"), 1.5, 1.25, 0.66), ("disc", EMBER, 1.3, 1.05, 0.2)])),
    ]
    apron = [
        Box("apron", -1.75, 0, -0.4, 3.5, 8, 0.5, rag(CLOTH, 405, 1.4, front=lines(BRONZE, (0.4, 0), (0.4, 7), width=0.12) + lines(BRONZE, (3.1, 0), (3.1, 7), width=0.12) + [("poly", shade(BRONZE, 1.1), [(1.75, 1), (2.5, 2.4), (1.75, 3.8), (1.0, 2.4)])])),
        *[Box("apron", -1.25, 0.2 + 1.7 * k, -0.9, 2.5, 1.5, 0.5, m(406 + k, front=rivets(PLATE, (0.5, 0.75), (2.0, 0.75), r=0.2)), rot=(-8, 0, 0)) for k in range(3)],
    ]
    skirt = []
    for k in range(3):
        skirt += pair("skirt", -4.9 - 0.25 * k, -1.2 + 1.7 * k, -2.75, 1, 2.5, 5.5, m(410 + k, right=lines(shade(BRONZE, 1.2), (0.2, 2.2), (5.3, 2.2), width=0.14) + rivets(BRONZE, (0.8, 1.1), (4.7, 1.1), r=0.24)), rot=(0, 0, 10 + 3 * k))
        skirt += pair("skirt", -4.4, -1.2 + 1.7 * k, -3.2 - 0.2 * k, 2.5, 2.5, 1, b(414 + k, front=lines(seam(BRONZE), (0.2, 2.1), (2.3, 2.1), width=0.12)), rot=(-10 - 2 * k, 14, 8))
    skirt += [Box("skirt", -2.5, -1, 2.4, 5, 8, 0.5, rag(CLOTH, 418, 2.2, 0.06)), *pair("skirt", -4.6, -1, 2.2, 2.5, 7, 0.5, rag(shade(CLOTH, 0.8), 419, 2.0), rot=(0, -18, 6))]
    # ---- torso
    chest = [
        Box("chest", -4.5, 0.5, -2.75, 9, 7, 5.5, s(421)), Box("chest", -3.5, 6, -2.5, 7, 5, 5, s(422, 0.95, front=lines(ds, (3.5, 0), (3.5, 5), width=0.14) + lines(ds, (1.0, 1.4), (6.0, 1.4)) + lines(ds, (1.0, 3.0), (6.0, 3.0)))),
        *pair("chest", -4.6, 1.0, -4.0, 4.5, 4, 2.5, s(423, 1.12), rot=(6, 10, -4)), Box("chest", -4, -0.6, -1.5, 8, 2.5, 4.5, s(425, 1.05)),
        *pair("chest", -5.2, -0.9, -2.0, 4, 3, 4, s(426, 1.1), rot=(0, 0, -20)), *pair("chest", -4.6, 0.6, 1.4, 4, 6, 2.5, s(428, 0.98), rot=(4, -8, 4)),
        # The harness: a slab over the heart, and straps that hold it.
        Box("chest", 0.2, 0.4, -4.9, 5, 5.5, 1, m(430, front=[("poly", shade(PLATE, 0.6), [(0.8, 1.0), (4.0, 0.7), (4.2, 3.4), (2.4, 4.8), (0.9, 3.6)])] + lines(shade(BRONZE, 1.3), (0.8, 1.0), (4.0, 0.7), (4.2, 3.4), (2.4, 4.8), (0.9, 3.6), (0.8, 1.0), width=0.13) + rivets(BRONZE, (0.45, 0.45), (4.5, 0.45), (0.45, 5.0), (4.4, 4.8), r=0.2)), rot=(4, -8, -3)),
        Box("chest", 1.4, 1.8, -5.3, 2, 2, 0.5, b(431, front=[("disc", seam(BRONZE), 1, 1, 0.8), ("disc", EMBER, 1, 1, 0.34)]), rot=(4, -8, -3)),
        Box("chest", -5.0, 2.8, -4.3, 10.5, 1.5, 0.5, hide(shade(STRAP, 1.5), 432, front=rivets(BRONZE, *((1.0 + 1.6 * k, 0.75) for k in range(6)), r=0.2)), rot=(-2, 0, 32)), Box("chest", -5, 3.4, 3.4, 10, 1.5, 0.5, hide(shade(STRAP, 1.5), 433), rot=(0, 0, -30)),
        Box("chest", -2, 1.4, 3.5, 4, 5.5, 1, m(434, back=lines(shade(BRONZE, 1.3), (2, 0.4), (2, 5.1), width=0.15) + rivets(BRONZE, (0.7, 0.7), (3.3, 0.7), (0.7, 4.8), (3.3, 4.8), r=0.22))),
        *pair("chest", -4.0, 7.2, -3.0, 3, 1.5, 6, m(435, front=lines(shade(BRONZE, 1.2), (0, 1.1), (3, 1.1))), rot=(0, 0, 12)), *pair("chest", -3.8, 8.8, -2.9, 3, 1.5, 6, m(437, front=lines(shade(BRONZE, 1.2), (0, 1.1), (3, 1.1))), rot=(0, 0, 10)),
    ]
    for k in range(4):
        chest += [Box("chest", -0.75, 0.4 + 2.3 * k, 2.6 + (1.6 if k in (1, 2) else 0.4), 1.5, 2, 1, old, rot=(-24, 0, 0))]
    for side in (1, -1):
        for k, (x, y) in enumerate(((-2.4, 6.9), (-1.9, 8.3), (-1.4, 9.5))):                       # a paunch of plates of horn, under the ribs
            chest.append(Box("chest", x if side > 0 else -x - 2, y - 0.2, -3.0, 2, 1, 1, s(440 + k, 1.25), rot=(0, 8 * side, 14 * side)))
    # ---- head: small, sunk between the shoulders
    @fine
    def grim(face, x, y, w, hh):
        base = scales(HIDE, 450, 1.12)
        a, bb, mm = (x + 0.5) / UNIT, (y + 0.5) / UNIT, abs((x + 0.5) / UNIT - w / UNIT / 2)
        if face == "front":
            lid = 2.35 - (mm - 1.4) * 0.35
            if 0.85 < mm < 2.15 and abs(bb - lid) < 0.36:
                return hexc("#120E0C") if abs(mm - 1.45) < 0.16 else hexc("#E8B54A")
            if 0.6 < mm < 2.5 and -0.65 < bb - lid < 0.75:
                return shade(HIDE, 0.38)
            if mm < 0.75 and 3.3 < bb < 3.8 and mm > 0.25:
                return shade(HIDE, 0.3)
            if near(mm, bb, 0.9, 3.7, 1.7, 5.2) < 0.15:
                return shade(HIDE, 0.5)
            if abs(bb - 4.75) < 0.22 and mm < 1.5:
                return hexc("#1C1210") if int(x) % 4 else shade(HORN, 1.1)
            if mm < 0.3 and bb < 1.6:
                return shade(HIDE, 1.5)
        if face == "top" and mm < 0.4:
            return shade(HIDE, 1.45)
        return base(face, x, y, w, hh)
    head = [
        Box("head", -2.5, -5.5, -2.75, 5, 5.5, 5, grim), Box("head", -2.0, -6.1, -1.8, 4, 1, 4, s(451, 1.15)), *pair("head", -2.7, -4.0, -3.3, 2.5, 1, 1, s(452, 1.3), rot=(12, 10, 14)),
        Box("head", -0.5, -3.2, -3.2, 1, 1.5, 0.5, s(454, 1.35), rot=(-8, 0, 0)), Box("head", -2, -1.2, -3.2, 4, 1.5, 3, s(455, 1.2)), Box("head", -2.75, -2.5, 0.6, 5.5, 3, 2.5, s(456, 0.95)),
        Box("head", -0.75, -6.9, -2.4, 1.5, 1.5, 5, chitin(shade(HIDE, 0.7), 457, HORN), rot=(6, 0, 0)),
    ]
    for side in (1, -1):
        # Horn down his jaws, where a beard would be, and swept back over the ears.
        for k, (x, z, long) in enumerate(((-0.5, -3.1, 3.0), (-1.3, -3.0, 2.5), (-2.0, -2.5, 2.8), (-2.5, -1.5, 2.2), (-2.7, -0.4, 1.8))):
            head += curve("head", [(x, -0.4, z), (x * 1.2, 0.2 + long * 0.55, z - 0.7), (x * 1.15, long + 0.1, z - 0.3)], (0.95, 0.15), h.raw_horn(shade(HORN, 0.85 + 0.08 * (k % 2))), steps=2, side=side)
        head += curve("head", [(-2.3, -4.2, -1.0), (-3.6, -4.8, 0.4), (-3.9, -5.6, 2.2), (-3.2, -6.2, 3.8)], (1.4, 0.25), h.raw_horn(HORN), side=side) + curve("head", [(-2.4, -2.8, 0.2), (-3.4, -2.6, 1.4), (-3.4, -3.0, 2.8)], (1.0, 0.2), h.raw_horn(shade(HORN, 0.85)), steps=2, side=side)
    # ---- arms
    def upper(right):
        out = [Box("arm", -2.25, -2, -2.25, 4.5, 4.5, 4.5, s(461, 1.1), rot=(0, 0, 4)), Box("arm", -2, 1.2, -2, 4, 5, 4, s(462)), Box("arm", -1.75, 1.6, -2.9, 3, 3.5, 1.5, s(463, 1.2), rot=(6, 0, 0)), Box("arm", -2.75, 0.4, -1.5, 1.5, 4, 3, s(464, 1.1))]
        if right:                                                # the bare one: rings of bronze, scars
            return out + [Box("arm", -2.25, 3.9, -2.25, 4.5, 1, 4.5, b(465, around=lines(seam(BRONZE), (0, 0.5), (4.5, 0.5), width=0.12)), grow=0.1), Box("arm", -2.25, 5.3, -2.25, 4.5, 0.5, 4.5, b(466), grow=0.05), Box("arm", -1.5, -2.6, -1.0, 2.5, 1, 2, chitin(shade(HIDE, 0.75), 467, HORN), rot=(0, 0, -14))]
        for k in range(3):                                       # the other: three plates, spiked
            out += [Box("arm", -2.4 - 0.1 * k, -3.2 + 1.9 * k, -2.75, 5.5, 2.5, 5.5, m(468 + k, around=lines(shade(BRONZE, 1.3), (0, 2.1), (5.5, 2.1), width=0.16) + rivets(BRONZE, (0.9, 1.2), (4.6, 1.2), r=0.24)), rot=(0, 0, 16 - 6 * k))]
        return out + [c for z in (-1.4, 1.2) for c in curve("arm", [(1.4, -2.6, z), (2.6, -4.4, z * 1.2), (2.4, -6.0, z * 1.3)], (1.4, 0.2), h.raw_horn(HORN), steps=2)]
    fist = [Box("fore", -1.75, 5.0, -1.75, 3.5, 3, 3.5, s(474, 1.05))] + [Box("fore", -1.9, 6.2, -1.7 + 0.9 * k, 1.5, 2, 1, s(475 + k, 1.15), rot=(0, 0, -10)) for k in range(4)] + [Box("fore", 0.6, 5.4, -2.3, 1.5, 2.5, 1.5, s(479, 1.1), rot=(-18, 0, 14))]
    fore = [Box("fore", -1.75, -0.6, -1.75, 3.5, 6, 3.5, s(471)), Box("fore", -2.25, 0.2, -2.25, 4.5, 2, 4.5, leather)] + [Box("fore", -2.4 + 0.1 * k, 0.6 + 1.6 * k, -2.4 + 0.1 * k, 5 - 0.5 * (k > 1), 2, 5 - 0.5 * (k > 1), b(472 + k, around=lines(seam(BRONZE), (0, 1.5), (5, 1.5), width=0.12) + rivets(BRONZE, (0.8, 0.8), (4.1, 0.8), r=0.2)), rot=(0, 0, 0)) for k in range(3)] + fist
    fore += curve("fore", [(0, 0.8, 2.0), (0, 0.2, 3.4), (0, -1.2, 4.2)], (1.3, 0.2), h.raw_horn(HORN), steps=2)
    # ---- legs
    leg = [Box("leg", -2.25, -0.5, -2.25, 4.5, 7, 4.5, s(481)), Box("leg", -2, 0.6, -2.9, 3.5, 5, 1.5, s(482, 1.12)), Box("leg", -2.8, 1.0, -1.75, 1, 5, 3.5, m(483, right=lines(shade(BRONZE, 1.2), (0.3, 0.6), (3.2, 0.6)) + lines(shade(BRONZE, 1.2), (0.3, 4.4), (3.2, 4.4)))), Box("leg", -2.4, 4.6, -2.4, 5, 1, 5, leather)]
    shin = [
        Box("shin", -1.75, -0.4, -1.75, 3.5, 5.5, 3.5, s(485)), Box("shin", -2, -1.2, -2.8, 4, 2.5, 1.5, b(486, front=[("disc", seam(BRONZE), 2, 1.25, 0.95), ("disc", shade(BRONZE, 1.3), 2, 1.25, 0.62)])), *curve("shin", [(0, -0.4, -2.6), (0, -1.2, -3.8), (0, -2.4, -4.2)], (1.1, 0.2), h.raw_horn(HORN), steps=2),
        Box("shin", -2, 1.2, -2.4, 4, 3.5, 1.5, m(487, front=lines(shade(BRONZE, 1.3), (2, 0), (2, 3.5), width=0.16) + rivets(BRONZE, (0.7, 0.6), (3.3, 0.6), (0.7, 2.9), (3.3, 2.9), r=0.2))), Box("shin", -2.25, 1.6, -1.6, 0.5, 3, 3.5, m(488)), Box("shin", -1.25, 0.2, 1.2, 2.5, 3.5, 1.5, s(489, 1.1)),
        Box("shin", -2.25, 4.0, -2.0, 4.5, 2, 4.5, leather), *[Box("shin", -2.1 + 1.45 * k, 4.6, -3.8, 1.5, 1.5, 2.5, s(490 + k, 1.15)) for k in range(3)], *[c for k in range(3) for c in curve("shin", [(-1.4 + 1.45 * k, 5.2, -3.6), (-1.4 + 1.45 * k, 5.6, -4.8)], (0.9, 0.2), h.raw_horn(HORN), steps=1)],
    ]
    left_arm = [Box("arm", -c.pos[0] - c.size[0], c.pos[1], c.pos[2], *c.size, g.flip(c.paint), c.grow, c.rot and (c.rot[0], -c.rot[1], -c.rot[2])) for c in upper(False)] if False else upper(False)
    joints = [
        Joint("hips", None, (0, 12, 0), hips), Joint("chest", "hips", (0, -2.2, 0), chest, whole=(0, 10.4, 0)), Joint("head", "chest", (0, -10.6, -1.6), head), Joint("apron", "hips", (0, -1.2, -3.2), apron), Joint("skirt", "hips", (0, 0, 0), skirt),
        Joint("right_arm", "chest", (-6.4, -8.6, 0), upper(True)), Joint("left_arm", "chest", (6.4, -8.6, 0), left_arm),
        *both("fore", "arm", (-0.2, 5.8, 0), fore), *both("leg", "hips", (-2.6, 0, 0), leg, other=False), *both("shin", "leg", (0, 6.0, 0), shin),
        Joint("hammer", "right_fore", (-0.2, 6.6, -0.4), hammer()[:HAFT]), Joint("hammer_head", "hammer", (0, 0, 0), hammer()[HAFT:]),
    ]
    return joints


# How many of the pieces of the hammer stay in his hand when its head flies.
HAFT = 4


def chained():
    """The head of the hammer alone, its middle at the origin and its chain behind it (+z), and one link of that chain."""
    head = hammer()[HAFT:-4]
    for b in head:
        b.pos = (b.pos[0], b.pos[1], b.pos[2] + 11.5)
    iron = forged(hexc("#4A4E55"), 520, hexc("#A9B0B8"))
    link = [Box("link", x, -0.25, -1.25, 0.5, 0.5, 2.5, iron) for x in (-0.75, 0.25)] + [Box("link", -0.5, -0.25, z, 1, 0.5, 0.5, iron) for z in (-1.5, 1.0)]
    return [Joint("head", None, (0, 0, 0), head), Joint("link", None, (0, 0, 0), link)]


@fine
def anvil(face, x, y, w, hh):
    """What he strikes with: bronze around, a steel plate with a star of grooves cut in it, battered in the middle, a stud in each corner."""
    if face != "bottom":
        return forged(BRONZE, 507, hexc("#C49A58"))(face, x, y, w, hh)
    a, c = x - (w - 1) / 2, y - (hh - 1) / 2
    edge = min(x, y, w - 1 - x, hh - 1 - y)
    far, turn = np.hypot(a, c), np.arctan2(c, a)
    if edge < 2:
        return shade(BRONZE, 1.35 if edge == 0 else 0.7)
    if min(x, w - 1 - x) < 5 and min(y, hh - 1 - y) < 5:
        return hexc("#D9B06A") if min(x, w - 1 - x) in (3,) and min(y, hh - 1 - y) in (3,) else shade(BRONZE, 0.95)
    if 6.4 < far < 7.6:
        return shade(EMBER, 0.75 + 0.35 * noise(x // 2, y // 2, 88))
    if far < 3:
        return hexc("#C3CBD1") if noise(x, y, 87) > 0 else hexc("#8E969E")
    if abs(np.sin(turn * 4)) < 0.24 and far < 6:
        return hexc("#1C1E23")
    return shade(hexc("#6B727A"), 0.8 + 0.4 * noise(x // 2, y // 2, 89) + 0.12 * (c < 0))


def hammer():
    """Hammer on one side, axe on the other, on a long haft; the head flies off at the end of its chain. The hand at the origin, the head towards -z."""
    haft = hide(hexc("#3A2C22"), 500, around=lines(BRONZE, (0, 0.6), (1.5, 0.6), width=0.14))
    iron = lambda seed, **k: forged(hexc("#4A4E55"), seed, hexc("#A9B0B8"), **k)
    b = lambda seed, **k: forged(BRONZE, seed, hexc("#C49A58"), **k)
    out = [Box("hammer", -0.75, -0.75, -10, 1.5, 1.5, 15, haft), Box("hammer", -1, -1, 4.4, 2, 2, 1.5, b(501)), Box("hammer", -1, -1, -3, 2, 2, 1, b(502)), Box("hammer", -1, -1, 1.6, 2, 2, 1, b(503))]
    out += [Box("hammer", -1.75, -2, -14, 3.5, 4, 5, iron(504, sides=[("disc", seam(PLATE), 2.5, 2, 1.3), ("disc", EMBER, 2.5, 2, 0.75)])), Box("hammer", -1.25, -1.25, -15, 2.5, 2.5, 1.5, b(505))]
    # The face of the hammer, and behind it the axe: a crescent.
    out += [Box("hammer", -2.25, 1.8, -14.5, 4.5, 3, 6, iron(506, sides=lines(EMBER, (0.8, 0.8), (5.2, 0.8), width=0.14))), Box("hammer", -2.5, 4.4, -14.75, 5, 1, 6.5, anvil)]
    edge = forged(hexc("#6B727A"), 508, hexc("#D5DDE2"))
    out += [Box("hammer", -0.75, -4.6, -13.5, 1.5, 3, 4, iron(509)), Box("hammer", -0.5, -6.6, -14.5, 1, 2.5, 6, edge), Box("hammer", -0.25, -7.8, -15.0, 0.5, 1.5, 7, edge), Box("hammer", -0.25, -7.2, -17.0, 0.5, 3, 2.5, edge, rot=(28, 0, 0)), Box("hammer", -0.25, -7.2, -8.6, 0.5, 3, 2.5, edge, rot=(-28, 0, 0))]
    for k in range(4):
        out.append(Box("hammer", -1.5 + (k % 2) * 0.25, -0.75 + (k % 2) * 0.25, -8.6 + 1.3 * k, 3 - (k % 2) * 0.5, 1.5 - (k % 2) * 0.5, 0.5, iron(511 + k), rot=(0, 0, 45 * (k % 2))))        # the chain, wound on the haft
    return out


# ---------------------------------------------------------------------------------------------------------------- Proxima Midnight
PALE, NIGHT, INDIGO, SILVER, VEIL = hexc("#8792AE"), hexc("#1A1D27"), hexc("#2C3350"), hexc("#7C879C"), hexc("#20243A")
CREST = hexc("#14161E")


@fine
def stern(side, x, y, w, hh):
    """28 x 30: a long face the colour of slate, eyes without pupils, black drawn down from them."""
    if side == "top":
        return CREST
    if side != "front":
        return shade(PALE, 0.82) if side != "back" else CREST
    a, m = x - 13.5, abs(x - 13.5)
    eye = 14.6 - 0.26 * (m - 6)
    if 3.0 < m < 9.6 and abs(y - eye) < 1.5 - (0.7 if m < 4.0 or m > 8.4 else 0):
        return hexc("#F2FBFF") if 4.4 < m < 7.8 and abs(y - eye) < 0.9 else hexc("#A9DDF5")
    if 2.2 < m < 11.4 and -2.6 < y - eye < 2.7 - 0.12 * m:
        return hexc("#12131B")
    if abs(m - 5.6 - 0.05 * (y - 17)) < 1.5 - (y - 17) * 0.11 and 16 < y < 28:
        return hexc("#1B1D29")                                   # two black tears, down to the jaw
    if abs(y - 10.2 + (m - 3) * 0.42) < 0.7 and 2.4 < m < 10:
        return hexc("#1B1D29")
    if m < 0.9 and y < 9 + m * 3:
        return hexc("#4C5A86")                                   # a mark on the brow
    if 0.8 < m < 1.8 and 13 < y < 20:
        return shade(PALE, 0.80 if a > 0 else 1.12)
    if abs(y - 20.4) < 0.7 and 0.8 < m < 2.3:
        return shade(PALE, 0.55)
    if abs(y - 24.2) < 1.3 and m < 4.4 - abs(y - 24) * 1.1:
        return hexc("#23263A") if y > 23.6 and y < 24.6 else hexc("#4A5478")
    if 7.4 < m and 17.5 < y and abs(m - 13.6 + (y - 17.5) * 0.55) < 1.2:
        return shade(PALE, 0.74)
    if m > 13.0 - max(0, y - 23) * 0.9:
        return shade(PALE, 0.66)
    return shade(PALE, 1.06 if m < 1 or 8 < m < 11 and 15 < y < 18 else 0.98)


def trident(part="spear"):
    """The hand at the origin, the points towards -z: a long black shaft, one blade and two that curve around it, blue where they meet."""
    shaft = hide(hexc("#22242E"), 601, around=[("line", SILVER, 0, 0.5, 1, 0.5, 0.1)])
    steel = forged(hexc("#4C556A"), 602, hexc("#C6D3E6"))
    dark = panel(NIGHT, around=lines(SILVER, (0, 0.25), (3, 0.25), width=0.1))

    @fine
    def blade(face, x, y, w, hh):
        long, b, n = (y, x, w) if hh >= w else (x, y, hh)
        if face in ("front", "back") or min(w, hh) <= 2:
            return hexc("#C6D3E6")
        if abs(b - (n - 1) / 2) < 0.6:
            return BLUE
        return hexc("#D5E0F0") if b in (0, n - 1) else shade(hexc("#56617A"), 1.1 if b < n / 2 else 0.85)
    blade.metal = True
    light = lambda *a: BLUE
    out = [Box(part, -0.5, -0.5, -10, 1, 1, 24, shaft), Box(part, -0.75, -0.75, -2.2, 1.5, 1.5, 4.5, hide(hexc("#3A3344"), 603), grow=-0.05), Box(part, -0.75, -0.75, 8, 1.5, 1.5, 0.5, steel), Box(part, -0.75, -0.75, 5, 1.5, 1.5, 0.5, steel), Box(part, -0.75, -0.75, -6, 1.5, 1.5, 0.5, steel)]
    out += [Box(part, -0.75, -0.75, 13.4, 1.5, 1.5, 1, steel), Box(part, -0.25, -0.75, 14.2, 0.5, 1.5, 2, blade), Box(part, -0.25, -0.25, 16.0, 0.5, 0.5, 1.5, blade)]
    out += [Box(part, -1, -1.25, -12, 2, 2.5, 2.5, dark), Box(part, -1.25, -0.5, -11.4, 2.5, 1, 1, light), Box(part, -0.75, -1.75, -13, 1.5, 3.5, 1.5, steel), Box(part, -0.5, -0.5, -14.2, 1, 1, 1.5, light)]
    out += [Box(part, -0.25, -1.25, -18.5, 0.5, 2.5, 5, blade), Box(part, -0.25, -0.75, -22.5, 0.5, 1.5, 4.5, blade), Box(part, -0.25, -0.25, -24.5, 0.5, 0.5, 2.5, blade)]
    for up in (1, -1):                                           # the two others, bent like horns around the first
        for (y1, z1), (y2, z2), tall in (((1.4, -12.2), (3.2, -13.6), 1.5), ((3.0, -13.2), (3.9, -16.4), 1.5), ((3.8, -16.0), (3.2, -19.6), 1.0), ((3.2, -19.2), (2.2, -21.6), 0.5)):
            long = math.hypot(y2 - y1, z2 - z1)
            size = max(0.5, round(long * 2) / 2 + 0.5)
            tilt = math.degrees(math.atan2(up * (y2 - y1), -(z2 - z1)))
            out.append(Box(part, -0.25, up * (y1 + y2) / 2 - tall / 2, (z1 + z2) / 2 - size / 2, 0.5, tall, size, blade, rot=(tilt, 0, 0)))
        out.append(Box(part, -0.25, up * 2.1 - 0.25, -15.5, 0.5, 0.5, 2.5, light, grow=(-0.1, -0.1, 0)))
    return out


def proxima():
    """Proxima Midnight: tall, thin, black plates edged with silver over indigo, a crest of two blades curved back like horns."""
    ln, sv, di = BLUE, SILVER, shade(INDIGO, 0.55)
    skin = bone(PALE, 610)
    v = lambda c, *p, w=0.12: lines(c, *p, width=w)
    under = lambda seed, **k: hide(INDIGO, seed, **k)
    black = lambda **k: panel(NIGHT, **k)
    hips = [
        Box("hips", -2.75, -2.4, -1.75, 5.5, 3, 3.5, under(611)), Box("hips", -3.25, -2.9, -2.25, 6.5, 1.5, 4.5, black(around=v(sv, (0, 0.2), (7, 0.2), w=0.1) + v(sv, (0, 1.3), (7, 1.3), w=0.1) + v(ln, (0, 0.75), (7, 0.75), w=0.07))),
        Box("hips", -1.25, -2.6, -2.9, 2.5, 3.5, 1, black(front=[("poly", INDIGO, [(0.4, 0.3), (2.1, 0.3), (1.25, 2.8)])] + v(sv, (0.2, 0.1), (1.25, 3.3), (2.3, 0.1)) + [("disc", ln, 1.25, 1.0, 0.36)])), Box("hips", -1, 0.4, -1.25, 2, 1.5, 2.5, under(612)),
    ]
    # Long plates over the thighs, one over the other.
    for k in range(3):
        hips += pair("hips", -3.9 - 0.2 * k, -1.9 + 1.6 * k, -2.0, 1, 2.5, 4, black(right=[("poly", INDIGO, [(0.4, 0.4), (3.6, 0.4), (2.9, 1.9), (1.1, 1.9)])] + v(sv, (0.1, 2.2), (2, 2.45), (3.9, 2.2), w=0.13)), rot=(0, 0, 8 + 3 * k))
    chest = [
        Box("chest", -3.0, 0, -1.75, 6, 6, 3.5, under(613)), Box("chest", -2.25, 5.5, -1.5, 4.5, 4.5, 3, under(614, front=v(di, (0.4, 1.2), (4.1, 1.2)) + v(di, (0.4, 2.4), (4.1, 2.4)))),
        # The breastplate: two wings that meet on a line of light.
        *pair("chest", -3.3, 0.8, -2.9, 3, 3.5, 2, black(front=[("poly", INDIGO, [(0.5, 1.5), (2.6, 0.8), (2.6, 2.4), (1.2, 3.0)])] + v(sv, (0, 1.0), (2.9, 0.1)) + v(sv, (0.2, 2.6), (1.4, 3.35), (3, 2.7)), right=v(sv, (0.2, 1.2), (1.9, 1.6))), rot=(9, 14, 6)),
        Box("chest", -0.5, 0.2, -3.0, 1, 5, 1, black(front=v(ln, (0.5, 0.4), (0.5, 4.6), w=0.12))), Box("chest", -1.0, 4.4, -2.6, 2, 2.5, 1, black(front=[("poly", INDIGO, [(0.3, 0.2), (1.7, 0.2), (1, 2.0)])] + v(sv, (0.1, 0), (1, 2.4), (1.9, 0)))),
        Box("chest", -1.5, -1.9, -1.6, 3, 2.5, 3.5, under(615, around=v(sv, (0, 0.2), (3.5, 0.2), w=0.1))), *pair("chest", -2.9, -1.4, -1.9, 2, 2, 4, black(front=v(sv, (0.1, 0.1), (2, 1.6)), right=v(sv, (0, 0.2), (4, 0.2))), rot=(0, 0, -30)),
        *pair("chest", -3.4, 0.9, 0.9, 3, 4.5, 1, black(back=[("poly", INDIGO, [(0.5, 0.6), (2.5, 1.0), (2.3, 3.0), (1.4, 3.9)])] + v(sv, (0.2, 0.2), (2.8, 0.8), (2.6, 3.0), (1.4, 4.3))), rot=(4, 0, 4)), Box("chest", -0.5, 0.4, 1.7, 1, 9, 0.5, black(back=[("line", ln, 0.2, k + 0.6, 0.8, k + 0.6, 0.1) for k in range(9)])),
    ]
    for k, wide in enumerate((2.9, 2.6, 2.4)):
        chest += pair("chest", -wide - 0.1, 5.0 + 1.4 * k, -2.1, 2.5, 1.5, 1.5, black(front=v(sv, (0, 0.2), (2.5, 0.8), w=0.12)), rot=(0, 10, 18 - 5 * k))
    # ---- arms: black to the elbow, then long gauntlets with a fin
    upper = [Box("arm", -1.5, -1.2, -1.25, 2.5, 6.5, 2.5, under(620)), Box("arm", -1.6, 2.6, -1.5, 2.5, 1, 3, black(around=v(sv, (0, 0.5), (3, 0.5), w=0.1)))]
    for k in range(3):
        upper += [Box("arm", -2.75 + 0.15 * k, -2.0 + 1.3 * k, -1.9 + 0.1 * k, 3, 1.5, 4 - 0.5 * (k > 1), black(right=[("poly", INDIGO, [(0.4, 0.2), (3.6, 0.2), (3.0, 1.0), (1.0, 1.0)])] + v(sv, (0, 1.3), (4, 1.3), w=0.12), front=v(sv, (0, 1.3), (3, 1.3), w=0.12), back=v(sv, (0, 1.3), (3, 1.3), w=0.12), top=v(sv, (0.4, 0.2), (0.4, 3.8))), rot=(0, 0, -16 + 7 * k))]
    upper += curve("arm", [(-2.0, -1.6, 0), (-3.4, -2.8, 0.2), (-3.8, -4.4, 0.6)], (1.2, 0.2), sleek(hexc("#1D212E"), hexc("#7C879C")), steps=2)
    fore = [
        Box("fore", -1.25, -0.5, -1.25, 2.5, 5, 2.5, under(625)), Box("fore", -1.6, -0.4, -1.6, 3, 1, 3, black(around=v(sv, (0, 0.8), (3, 0.8), w=0.1))),
        Box("fore", -1.8, 0.4, -1.5, 1, 4, 3, black(right=[("poly", INDIGO, [(0.5, 0.3), (2.5, 0.3), (1.9, 3.2), (1.1, 3.2)])] + v(sv, (0.3, 0.1), (1.1, 3.5), (1.9, 3.5), (2.7, 0.1)) + v(ln, (1.5, 0.7), (1.5, 2.6), w=0.09))), Box("fore", -1.1, 0.5, -1.8, 2, 3.5, 1, black(front=v(sv, (0.2, 0), (1, 3.2), (1.8, 0)))),
        *curve("fore", [(-0.3, 3.4, 1.0), (-0.3, 1.4, 2.4), (-0.3, -1.2, 2.8)], (1.3, 0.2), sleek(hexc("#1D212E"), hexc("#7C879C")), steps=2), Box("fore", -1.1, 4.4, -1, 1.5, 1.5, 2, skin),
        *[Box("fore", -1.05, 5.6, -1.0 + 0.5 * k, 0.5, 1.5, 0.5, bone(PALE, 630 + k, around=[rect(CREST, 0, 1.0, 1, 1.5)]), rot=((1.5 - k) * 3, 0, -6)) for k in range(4)], Box("fore", 0.15, 4.8, -1.2, 0.5, 1.5, 0.5, bone(PALE, 636), rot=(-12, 0, 16)),
    ]
    leg = [
        Box("leg", -1.5, 0, -1.5, 3, 6, 3, under(640, back=v(di, (1.5, 0), (1.5, 6)))), Box("leg", -1.25, 1.2, -2.0, 2.5, 4, 1, black(front=[("poly", INDIGO, [(0.5, 0.4), (2.0, 0.4), (1.25, 3.0)])] + v(sv, (0.1, 0), (1.25, 3.6), (2.4, 0)) + v(ln, (1.25, 0.6), (1.25, 2.0), w=0.08)), rot=(-2, 0, 0)),
        Box("leg", -1.9, 2.2, -1.25, 1, 3.5, 2.5, black(right=v(sv, (0.2, 0), (1.25, 3.0), (2.3, 0)))), Box("leg", -1.6, 5.2, -1.6, 3, 1, 3, black(around=v(sv, (0, 0.5), (3, 0.5), w=0.1))),
    ]
    shin = [
        Box("shin", -1.25, -0.3, -1.25, 2.5, 6, 2.5, under(645)), Box("shin", -1, -1.4, -2.2, 2, 3, 1, black(front=[("poly", INDIGO, [(1, 0.3), (1.8, 1.4), (1, 2.7), (0.2, 1.4)])] + v(sv, (0.1, 1.2), (1, 2.8), (1.9, 1.2)))), *curve("shin", [(0, -0.8, -1.8), (0, -2.2, -2.5), (0, -3.6, -2.4)], (0.9, 0.15), sleek(hexc("#1D212E"), hexc("#7C879C")), steps=2),
        Box("shin", -1.25, 0.9, -1.8, 2.5, 4.5, 1, black(front=v(sv, (0.2, 0), (1.25, 4.0), (2.3, 0)) + v(ln, (1.25, 0), (1.25, 2.8), w=0.09), sides=v(sv, (0.5, 0.4), (0.5, 4.2), w=0.09))), Box("shin", -1.7, 0.8, -1.25, 1, 4, 2.5, black(right=[("poly", INDIGO, [(0.5, 0.4), (2.0, 0.4), (1.25, 2.6)])] + v(sv, (0.2, 0.1), (1.25, 3.2), (2.3, 0.1)))),
        Box("shin", -1.4, 4.6, -1.4, 2.5, 1, 3, black(around=v(sv, (0, 0.4), (3, 0.4), w=0.09))), Box("shin", -1.15, 5.0, -3.0, 2, 1, 3, black(top=v(sv, (0.2, 0), (1, 2.4), (1.8, 0)))), Box("shin", -0.5, 5.2, -3.8, 1, 0.5, 1, forged(SILVER, 646)), Box("shin", -0.5, 4.8, 0.6, 1, 1.5, 1, black()),
    ]
    # ---- a cape in two tails, from the belt
    @fine
    def veil(face, x, y, w, hh):
        if face in ("top", "bottom"):
            return CLEAR
        if y > hh - 1 - (x if face == "back" else w - 1 - x) * 0.7 - 1.5 * math.sin(x * 0.9):
            return CLEAR
        if (x if face == "back" else w - 1 - x) < 1.4:
            return shade(SILVER, 0.7)
        return shade(VEIL if face == "back" else INDIGO, 1 + 0.26 * math.sin(x * 0.75) + 0.05 * noise(x, y // 4, 650))
    tails = pair("cape", -3.6, 0, 0, 3.5, 9.5, 0.5, veil, rot=(6, -10, 5))
    # ---- head
    head = [Box("head", -3.5, -7.5, -3.5, 7, 7.5, 7, stern), Box("head", -0.5, -3.8, -4.0, 1, 1.5, 0.5, bone(shade(PALE, 1.08), 655)), Box("head", -1.25, -0.6, -3.75, 2.5, 0.5, 1, bone(shade(PALE, 0.95), 656))]

    @fine
    def cowl(face, x, y, w, hh):
        a, b, across = x / UNIT, y / UNIT, w / UNIT
        m = abs(a - across / 2)
        if face == "bottom":
            return CLEAR
        if face == "front":
            brow = 2.1 - 0.55 * m if m > 0.9 else 3.3 - 1.6 * m
            side = across / 2 - m
            if b > brow and side > 0.55 + max(0, 0.35 * (4.5 - b)):
                return CLEAR
            if b > brow - 0.32 and side > 0.4 or side > 0.35 + max(0, 0.35 * (4.5 - b)):
                return SILVER
            return BLUE if m < 0.2 and 0.6 < b < 2.2 else NIGHT
        if face in ("right", "left"):
            fwd = across - a if face == "right" else a
            if b > 8.2 - 0.35 * fwd:
                return CLEAR
            if abs(b - 1.6 - 0.28 * fwd) < 0.13 or abs(b - 4.4 - 0.10 * fwd) < 0.13:
                return SILVER
            return INDIGO if 1.6 + 0.28 * fwd < b < 4.4 + 0.1 * fwd else NIGHT
        if face == "top":
            return SILVER if abs(m - 1.2) < 0.13 else INDIGO if m < 1.2 else NIGHT
        return SILVER if abs(m - 1.2) < 0.13 else NIGHT
    cowl.metal = True
    horn = sleek(hexc("#1D212E"), hexc("#7C879C"))
    helm = [Box("helm", -3.5, -7.7, -3.5, 7, 8, 7, cowl, grow=0.5), Box("helm", -0.75, -8.9, -4.3, 1.5, 3, 1, black(front=[("poly", INDIGO, [(0.2, 0.2), (1.3, 0.2), (0.75, 2.6)])] + v(sv, (0.1, 0), (0.75, 2.9), (1.4, 0))), rot=(-12, 0, 0)), Box("helm", -0.5, -8.8, -3.4, 1, 1, 7, black(top=v(ln, (0.5, 0.3), (0.5, 6.6), w=0.1)))]
    for side in (1, -1):
        helm += curve("helm", [(-2.4, -7.4, -2.8), (-4.6, -9.6, -2.6), (-5.4, -12.8, -0.4), (-4.4, -15.6, 2.6), (-2.8, -17.0, 5.2)], (2.2, 0.3), horn, steps=4, deep=(1.5, 0.25), side=side)
        helm += curve("helm", [(-3.6, -5.4, -1.0), (-5.0, -6.0, 1.0), (-5.4, -7.6, 3.6), (-4.8, -9.4, 5.6)], (1.4, 0.2), horn, steps=2, side=side) + curve("helm", [(-3.8, -2.6, -2.4), (-4.4, -1.0, -3.0), (-4.0, 0.8, -3.6)], (1.1, 0.2), horn, steps=2, side=side)
    return [
        Joint("hips", None, (0, 12, 0), hips), Joint("chest", "hips", (0, -2, 0), chest, whole=(0, 10, 0)), Joint("head", "chest", (0, -10.4, 0), head), Joint("helm", "head", (0, 0, 0), helm),
        *both("arm", "chest", (-3.9, -8.4, 0), upper, other=False), *both("fore", "arm", (-0.3, 5.0, 0), fore), *both("leg", "hips", (-1.7, 0, 0), leg, other=False), *both("shin", "leg", (0, 6, 0), shin),
        Joint("cape", "hips", (0, -1.8, 2.2), tails), Joint("spear", "right_fore", (-0.4, 5.6, -0.2), trident()),
    ]


# ---------------------------------------------------------------------------------------------------------------- the ship
def ship():
    """A needle as high as a tower, drawn sixteen times smaller: ribs of black metal around a shaft of embers, its point in the ground at y 24."""
    hull = lambda seed, **k: forged(hexc("#23262E"), seed, hexc("#59606E"), **k)
    seams, core = seam(hexc("#23262E")), lambda *a: EMBER
    out, inner = [], []
    #        height of the ring, half its width, how far it leans in
    rings = ((0, 0.6), (4, 1.7), (9, 2.9), (15, 3.5), (22, 3.3), (30, 2.5), (38, 1.6), (47, 0.7), (55, 0.2))
    for k, ((y1, r1), (y2, r2)) in enumerate(zip(rings, rings[1:])):
        for side in range(6):                                    # six long plates to a ring, apart enough for the embers to show between them
            a = math.radians(60 * side + 30 * (k % 2))
            wide, long = max(0.5, round((r1 + r2) * 0.92) / 2), y2 - y1 + (1.0 if k > 5 else 0)
            long = round(long * 2) / 2
            lean = math.degrees(math.atan2(r2 - r1, y2 - y1))
            mid, up = (r1 + r2) / 2, -(y1 + y2) / 2
            detail = lines(seams, (0, long * 0.33), (wide, long * 0.33), width=0.1) + lines(seams, (0, long * 0.7), (wide, long * 0.62), width=0.1) + (lines(EMBER, (wide * 0.5, long * 0.36), (wide * 0.5, long * 0.58), width=0.09) if (side + k) % 3 == 0 else [])
            j = Joint(f"plate_{k}_{side}", "ship", (math.sin(a) * mid, up, -math.cos(a) * mid), [Box("hull", -wide / 2, -long / 2, -0.25, wide, long, 0.5 if k > 5 else 1, hull(700 + 7 * k + side, front=detail, back=[rect(shade(EMBER, 0.35), 0, 0, wide, long)]))])
            j.turn = (lean, math.degrees(-a), 0)
            out.append(j)
    inner = [Box("core", -0.5, -46, -0.5, 1, 22, 1, core), Box("core", -1, -27, -1, 2, 20, 2, core), Box("core", -2, -24, -2, 4, 12, 4, core), Box("core", -0.25, -54, -0.25, 0.5, 9, 0.5, hull(790)), Box("core", -0.5, -6, -0.5, 1, 8, 1, hull(791))]
    # Fins: three long blades that stand off the hull and hold the ground.
    for side in range(3):
        a = 120 * side + 15
        fin = curve("fin", [(0, -24, -3.0), (0, -17, -6.4), (0, -8, -7.2), (0, 1.0, -5.6)], (0.9, 0.4), hull(800 + side), steps=4, deep=(2.4, 0.6)) + curve("fin", [(0, -20, -5.0), (0, -27, -6.6), (0, -36, -5.4)], (0.7, 0.2), hull(806 + side), steps=3, deep=(1.6, 0.3)) + [Box("fin", -0.5, -17, -5.8, 1, 1.5, 3.5, hull(810)), Box("fin", -0.25, -12.2, -6.4, 0.5, 1, 4, core, grow=(-0.05, -0.2, 0))]
        j = Joint(f"fin_{side}", "ship", (0, 0, 0), fin)
        j.turn = (0, a, 0)
        out.append(j)
    return [Joint("ship", None, (0, 24, 0), inner)] + out


BODIES = {"outrider": outrider, "cull_obsidian": giant, "proxima": proxima, "needle_ship": ship, "chain_hammer": chained}
STAND = {"neck": (22, 0, 0), "head": (-4, 0, 0), "jaw": (34, 0, 0), "right_arm": (14, 0, 34), "left_arm": (-22, 0, -34), "right_fore": (-26, 0, -34), "left_fore": (-4, 0, 34),
         "right_small": (-44, 0, 40), "left_small": (-16, 0, -40), "right_grip": (-34, 0, -44), "left_grip": (-50, 0, 44),
         "right_leg": (-26, 0, 18), "left_leg": (-4, 0, -18), "right_shin": (58, 0, 0), "left_shin": (46, 0, 0), "right_foot": (-34, 0, -14), "left_foot": (-44, 0, 14)}
POSES = {"outrider": (STAND, []), "cull_obsidian": ({"right_arm": (-34, 0, 16), "right_fore": (-44, 0, 0), "left_arm": (10, 0, -16), "left_fore": (-24, 0, 0), "right_leg": (8, 0, 5), "left_leg": (-10, 0, -5), "left_shin": (8, 0, 0)}, []),
         "proxima": ({"right_arm": (-30, 0, 22), "right_fore": (-46, 0, 0), "left_arm": (14, 0, -14), "left_fore": (-24, 0, 0), "right_leg": (10, 0, 4), "left_leg": (-12, 0, -4), "left_shin": (8, 0, 0), "cape": (10, 0, 0), "spear": (-30, 0, 0)}, []), "needle_ship": ({}, []), "chain_hammer": ({}, [])}
FRAMES = {"outrider": dict(scale=14, w=40, h=30, top=-5), "cull_obsidian": dict(scale=15, w=36, h=38, top=-12), "proxima": dict(scale=15, w=36, h=44, top=-19), "needle_ship": dict(scale=9, w=26, h=64, top=-36), "chain_hammer": dict(scale=15, w=36, h=20, top=-10)}


def main():
    g.GLOWING.update((EMBER, BLUE))
    asked = [a for a in sys.argv[1:] if a in BODIES] or list(BODIES)
    rows = []
    for name in asked:
        joints = BODIES[name]()
        h.write(name, joints)
        for look, (pose, hidden) in POSES.items():
            if look == name or look.startswith(name + "_"):
                p, c = h.cloud(joints, pose, hidden)
                rows.append(np.concatenate([h.shot(p, c, yaw, pitch, **FRAMES[name]) for yaw, pitch in ((0, 0), (40, 12), (90, 0), (180, 0))], 1))
    wide = max(r.shape[1] for r in rows)
    rows = [np.pad(r, ((0, 0), (0, wide - r.shape[1]), (0, 0)), constant_values=122) for r in rows]
    out = g.ROOT / "build" / ("outriders.png" if len(asked) == len(BODIES) else f"outriders_{asked[0]}.png")
    Image.fromarray(np.concatenate(rows)).save(out)
    print(out)


if __name__ == "__main__":
    main()
