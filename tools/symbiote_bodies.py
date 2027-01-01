"""The bodies of the symbiotes: Venom, over whoever he lives on; Carnage; and what waits in the black rock. Made like the suits, of a skin that lies over the whole body,
flesh that swells out of it ("bulk_..."), and a jaw, a tongue, claws and blades that move by themselves.

Outputs: suit_models/symbiote_<who>.json, textures/entity/symbiote/symbiote_<who>.png, and symbiote_<who>_wave.png: when each pixel is reached as it runs out of the chest.
Usage: python tools/symbiote_bodies.py            -> build/symbiotes.png too: each of them from all sides, calm and striking
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
from gen_suit_models import Box, CLEAR, hexc, horn_line, noise, pair, shade, within  # noqa: E402
from hydra_bodies import save  # noqa: E402
from moving_bodies import Moving, ROOTS, flatten, publish, sheet, shown, stood  # noqa: E402
from preview_suits import turn  # noqa: E402
from shield_bodies import mix  # noqa: E402
from suit_finish import fine, near  # noqa: E402

FOLDER, UNIT = "symbiote", 4                       # painted pixels to a unit
WHITE, BONE, MOUTH, TONGUE = hexc("#F2F5FA"), hexc("#E9E2CC"), hexc("#3A0710"), hexc("#B5283C")


class Flesh:
    """What one of them is made of. wild: how much it stirs; veins: a darker net all over it."""

    def __init__(self, base, shine, wild=1.0, veins=None):
        self.base, self.shine, self.wild, self.veins = hexc(base), hexc(shine), wild, veins and hexc(veins)

    def __call__(self, seed=0, light=1.0, only=None):
        @fine
        def paint(face, x, y, w, h):
            u, v, a, b = x / UNIT, y / UNIT, (x + 0.5) / w * 2 - 1, (y + 0.5) / h
            s = seed * 1.7
            strand = math.sin((u + 0.55 * self.wild * math.sin(v * 0.9 + s)) * 2.4 + s + 0.7 * math.sin(v * 0.4 + 2 * s))
            wet = max(0, strand - 0.80) * 3.2
            form = 0.34 * (1 - a * a) * (1 - 0.65 * b)                       # round, lit from above
            gleam = 0.75 * math.exp(-(((a + 0.35) / 0.22) ** 2 + ((b - 0.24) / 0.15) ** 2)) if face != "bottom" and min(w, h) > 9 else 0
            if face == "top":
                form, wet = 0.30, wet * 0.8
            if face == "bottom":
                form, wet = 0.02, 0
            c = mix(self.base, self.shine, min(1, light * (form + wet * 0.5 + gleam) + 0.05 * noise(x, y, seed)))
            if self.veins:
                net = min(abs(math.sin(u * 1.1 + 1.5 * math.sin(v * 0.8 + s) + s)), abs(math.sin(v * 0.75 + 1.4 * math.sin(u * 0.9 - s) + 2 * s)) * 1.3)
                c = mix(c, self.veins, 0.9 if net < 0.13 else 0.4 if net < 0.26 else 0)
            return c if not only or face in only else CLEAR
        paint.raw = True
        return paint


def flat(colour, dark=0.7):
    @fine
    def paint(face, x, y, w, h):
        return shade(colour, dark if face == "bottom" else 1.0 - (1 - dark) * (y + 0.5) / h * 0.8)
    paint.raw = True
    return paint


def claw(flesh, tip=BONE):
    """Flesh at its root, bone at its end."""
    @fine
    def paint(face, x, y, w, h):
        t = 0 if face == "top" else 1 if face == "bottom" else (y + 0.5) / h
        return mix(flesh.shine, tip, min(1, 0.25 + t))
    paint.raw = True
    return paint


def edge(flesh, sharp):
    """A blade: dark in its middle, bright along where it cuts."""
    @fine
    def paint(face, x, y, w, h):
        a = abs((x + 0.5) / w * 2 - 1)
        if face in ("right", "left"):
            return mix(flesh.base, sharp, 0.95 if a > 0.72 else 0.28 + 0.25 * math.sin(y * 0.5 + x * 0.3))
        return mix(flesh.base, sharp, 0.85)
    paint.raw = True
    return paint


def drawn(shape, colour, face_="front", rim=None):
    """Nothing but what is drawn on that face: shape(x, y) -> how deep inside it one is, in units; negative outside."""
    @fine
    def paint(face, x, y, w, h):
        if face != face_:
            return CLEAR
        deep = shape((x + 0.5) / UNIT, (y + 0.5) / UNIT)
        return CLEAR if deep < 0 else rim if rim and deep < 0.22 else colour
    paint.raw = True
    return paint


def teeth(count, length, down=True, seed=0, gap=0.0):
    """A row of them: long, uneven, pointed."""
    @fine
    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return CLEAR
        n = count if face in ("front", "back") else max(2, round(count * w / 34))
        at = (x + 0.5) / w * n
        i, t = int(at), abs(at - int(at) - 0.5) * 2
        long = length * (0.62 + 0.38 * abs(math.sin(i * 2.3 + seed + len(face))))
        v = (y + 0.5) / UNIT if down else (h - y - 0.5) / UNIT
        if t > 1 - gap or v > long * (1 - t):
            return CLEAR
        return shade(BONE, 1.05 - 0.30 * t - 0.12 * v / length)
    paint.raw = True
    return paint


def spider(width, height, up, face):
    """The mark on his chest and back: a body of two drops and eight long legs, one drawing over boxes one below the other."""
    legs = [((0.5, 2.6), (2.7, 1.0), (5.5, 0.5)), ((0.6, 3.1), (3.2, 2.6), (5.8, 4.4)), ((0.6, 3.7), (2.9, 4.6), (4.7, 8.6)), ((0.5, 4.3), (1.7, 6.2), (2.3, 10.5))]

    def shape(x, y):
        u, v = abs(x - width / 2), y + up
        inside = [0.95 * (1 - math.hypot(u / 0.95, (v - 2.7) / 1.5)), 1.1 * (1 - math.hypot(u / 1.05, (v - 5.9) / 2.3))]
        for a, b, c in legs:
            inside += [0.42 - near(u, v, *a, *b), 0.42 - 0.30 * min(1, max(0, (math.hypot(u - b[0], v - b[1])) / math.hypot(c[0] - b[0], c[1] - b[1]))) - near(u, v, *b, *c)]
        return max(inside)
    return drawn(shape, WHITE, face)


def eye(points, side=False):
    """White, with the light of a wet thing in it. points: drawn for the right eye, on a box 4.5 wide and 4 high."""
    def shape(x, y):
        if not within(points, x, y):
            return -1
        return min(near(x, y, *a, *b) for a, b in zip(points, points[1:] + points[:1]))
    return shape


def skin(flesh, grow, mouth):
    """All over the body, close to it."""
    def face(side, x, y, w, h):
        c = plain(side, x, y, w, h)
        u, v = abs((x + 0.5) / UNIT - 4), (y + 0.5) / UNIT
        return mix(MOUTH, flesh.base, max(0, (v - 7) / 1.5)) if mouth and side == "front" and 4.3 < v and u < 3.7 else c
    plain = flesh(1)
    face.fine = face.raw = True
    return [Box("head", -4, -8, -4, 8, 8, 8, face, grow=grow), Box("body", -4, 0, -2, 8, 12, 4, flesh(2), grow=grow),
            Box("arm", -3, -2, -2, 4, 12, 4, flesh(3), grow=grow), Box("leg", -2, 0, -2, 4, 12, 4, flesh(4), grow=grow)]


def sides(name, on, at, boxes):
    """name has a {} for the side."""
    return [Moving(name.format("right"), on.format("right"), at, boxes), Moving(name.format("left"), on.format("left"), (-at[0], at[1], at[2]), boxes, True)]


def tongue(jaw_z, colour=TONGUE):
    out, on, at = [], "jaw", (0, -0.2, jaw_z)
    for i, (w, l) in enumerate(((2.5, 3), (2, 3), (1.5, 3), (1, 2.5))):
        out.append(Moving(f"tongue_{i}", on, at, [Box("head", -w / 2, -0.25, -l, w, 0.5, l, flat(shade(colour, 1 + 0.08 * i), 0.55))]))
        on, at = f"tongue_{i}", (0, 0, -l + 0.2)
    return out


# ---------------------------------------------------------------------------------------------------------------- Venom
def venom():
    f = Flesh("#0A0B10", "#56607A")
    nails, blade = claw(f), edge(f, hexc("#AEB8D0"))
    body = skin(f, 1.1, True)
    body += [
        Box("head", -5, -9.8, -4.4, 10, 5, 10, f(10)), Box("head", -4.5, -10.4, -2.6, 9, 1, 7.5, f(11)),                     # skull
        Box("head", -5, -7.9, -5.9, 10, 1.5, 2, f(12, 1.2), rot=(10, 0, 0)),                                                  # brow
        *pair("head", -5.7, -6.6, -3.6, 1, 6, 6.5, f(13), rot=(0, 0, -4)),                                                    # cheeks
        Box("head", -5, -4.6, -6.3, 10, 1, 3, f(14, 1.25)), Box("head", -4.5, -3.7, -6.25, 9, 2.5, 2.5, teeth(11, 2.3, True, 1)),
        Box("head", -4, -3.0, 3.6, 8, 4, 2.5, f(15)),                                                                         # nape
    ]
    lens = [(0.1, 0.2), (1.4, 1.3), (4.1, 2.2), (4.35, 3.3), (2.9, 3.7), (1.2, 2.9), (0.2, 1.6)]
    moving = [
        Moving("right_eye", "head", (-2.5, -6.2, -5.75), [Box("head", -2.5, -2, -0.25, 4.5, 4, 0.5, drawn(eye(lens), WHITE, rim=hexc("#B9C4D8")))]),
        Moving("left_eye", "head", (2.5, -6.2, -5.75), [Box("head", -2.5, -2, -0.25, 4.5, 4, 0.5, drawn(eye(lens), WHITE, rim=hexc("#B9C4D8")))], True),
        Moving("jaw", "head", (0, -1.4, 0.4), [
            Box("head", -4.5, 0.6, -6.5, 9, 1.5, 7, f(16, 1.2)), Box("head", -3, 1.6, -6.9, 6, 1.5, 3, f(17, 1.2)),
            Box("head", -4, -1.2, -6.35, 8, 2, 2, teeth(9, 1.9, False, 4)), *pair("head", -5, -0.8, -3.4, 1, 2.5, 4, f(18)), Box("head", -3.5, 0.2, -5.9, 7, 0.5, 5.5, flat(MOUTH))]),
        *tongue(-3.2),
        Moving("bulk_body", "body", (0, 0, 0), [
            Box("body", -7, -1, -3.4, 14, 7, 7.5, f(20)), *pair("body", -6.6, 0, -4.6, 6.5, 5, 2, f(21, 1.25)),                # chest
            Box("body", -5.5, 5.5, -3.4, 11, 4, 7, f(22)), Box("body", -5, 9, -3.1, 10, 4, 6.2 + 0.3, f(23)),
            *[x for n in range(3) for x in pair("body", -3.4, 5.4 + 2.2 * n, -4.0 + 0.1 * n, 3, 2, 1, f(24 + n, 1.3))],         # belly
            *pair("body", -7, -3.4, -2.6, 6, 4, 6, f(28, 1.1), rot=(0, 0, -22)), Box("body", -5, -2.6, 0.4, 10, 5, 4.5, f(29)),  # neck and hump
            *pair("body", -6.8, 0.2, 3.2, 6.5, 7, 2, f(30, 1.1)), Box("body", -5, 7, 3.2, 10, 5, 2, f(31)),
            Box("body", -6.5, 0, -4.7, 13, 5, 0.5, spider(13, 5, 0.3, "front")), Box("body", -6.5, 5, -4.2, 13, 6, 0.5, spider(13, 6, 5.3, "front")),
            Box("body", -6.5, 1.0, 4.9, 13, 10.5, 0.5, spider(13, 10.5, 0, "back")),
            *[Box("body", -0.5, -2.4 + 2.2 * n, 4.4 + 0.3 * (n == 0) - 0.25 * (n > 3), 1, 1.5, 1, f(33, 1.6), rot=(24, 0, 0)) for n in range(1)]]),
    ]
    # Their own boxes on each side: what stands out on one arm is the same seen in a mirror.
    moving += sides("bulk_{}_arm", "{}_arm", (0, 0, 0), [
        Box("arm", -7, -4.4, -4.1, 7.5, 6.5, 8, f(40, 1.1), rot=(0, 0, -8)), Box("arm", -5.6, 1, -3.3, 6.5, 4.5, 6.5, f(41)), Box("arm", -5, 1, -4.1, 4.5, 3.5, 1.5, f(42, 1.25)),
        Box("arm", -6.1, 4.6, -3.9, 7, 5.5, 7.5, f(43, 1.1)), Box("arm", -6.6, 5.4, -1.5, 1, 4, 3.5, f(44, 1.3), rot=(0, 0, 5)), Box("arm", -5.6, 9.6, -3.4, 6, 3, 6.5, f(45))])
    moving += sides("{}_claws", "{}_arm", (-2.5, 12.2, 0), [b for i in range(4) for b in horn_line("arm", [(-2.3 + 0.2 * i, 0, -2.6 + 1.6 * i), (-2.7, 1.9, -3.0 + 1.8 * i), (-1.7, 4.0, -3.0 + 1.75 * i)], (1.1, 0.35), (1.1, 0.35), nails, steps=2)]
                    + horn_line("arm", [(2.4, -1.2, -2.2), (3.1, 0.8, -3.0), (2.4, 2.6, -3.2)], (1.1, 0.35), (1.1, 0.35), nails, steps=1))
    moving += sides("{}_blade", "{}_arm", (-2.5, 9.5, 0), [Box("arm", -0.5, 0, -2.5, 1, 6, 5, blade), Box("arm", -0.5, 5.5, -2.1, 1, 5, 4, blade), Box("arm", -0.25, 10, -1.8, 0.5, 4, 2.5, blade), Box("arm", -0.25, 13.5, -1.6, 0.5, 2.5, 1, blade)])
    moving += sides("bulk_{}_leg", "{}_leg", (0, 0, 0), [
        Box("leg", -4, -1, -3.5, 6, 7, 7, f(50, 1.1)), Box("leg", -3.5, 5, -3.1, 5.5, 2.5, 6, f(51, 1.25)), Box("leg", -3.4, 6.8, -2.9, 5.5, 4, 6.5, f(52)), Box("leg", -3.6, 10, -5, 5.5, 2, 8, f(53, 1.15)),
        *[b for i in range(3) for b in horn_line("leg", [(-2.9 + 1.9 * i, 11.2, -4.8), (-3.0 + 2.0 * i, 11.5, -6.6)], (1, 0.4), (1, 0.4), nails, steps=1)]])
    return body, moving


# ---------------------------------------------------------------------------------------------------------------- Carnage
def carnage():
    f = Flesh("#7A0A12", "#F0483A", 2.2, "#1A0206")
    nails, blade = claw(f, hexc("#1A0206")), edge(Flesh("#3A0408", "#E23A30"), hexc("#FF6A52"))

    def thorns(part, *ways):
        return [b for way in ways for b in horn_line(part, way, (1.0, 0.25), (1.0, 0.25), f(7, 1.3), steps=2)]
    body = skin(f, 0.25, True)
    body += [
        Box("head", -4, -8.8, -3.6, 8, 4, 8, f(10)), Box("head", -4, -6.9, -4.9, 8, 1, 1.5, f(12, 1.2), rot=(12, 0, 0)), Box("head", -4, -4.0, -5.1, 8, 1, 2, f(14, 1.1)),
        Box("head", -4, -3.2, -5.05, 8, 2.5, 2, teeth(13, 2.2, True, 2)),
        *thorns("head", [(-2.4, -8.6, -1), (-3.2, -10.2, 0.6), (-2.8, -11.4, 3)], [(1.6, -8.7, 0), (2.1, -10.6, 1.4), (3.2, -11.2, 3.6)], [(0, -8.6, 2), (-0.4, -9.9, 4.2), (0.3, -9.9, 6.4)], [(-3.8, -5, 1), (-5, -5.8, 2.6), (-5.3, -5.6, 4.6)], [(3.9, -4.4, 1.4), (4.9, -4.9, 3), (5.4, -6, 4.6)]),
    ]
    lens = [(0.0, 0.9), (1.0, 1.9), (2.5, 1.6), (4.2, 2.5), (4.3, 3.2), (3.4, 3.0), (2.9, 3.9), (2.2, 3.1), (0.9, 3.0)]
    moving = [
        Moving("right_eye", "head", (-2, -5.6, -4.75), [Box("head", -2.5, -2, -0.25, 4.5, 4, 0.5, drawn(eye(lens), WHITE, rim=hexc("#F3C9B4")))]),
        Moving("left_eye", "head", (2, -5.6, -4.75), [Box("head", -2.5, -2, -0.25, 4.5, 4, 0.5, drawn(eye(lens), WHITE, rim=hexc("#F3C9B4")))], True),
        Moving("jaw", "head", (0, -1.2, 0.2), [
            Box("head", -3.5, 0.5, -5.1, 7, 1, 5.5, f(16, 1.1)), Box("head", -2, 1.2, -5.4, 4, 1.5, 2, f(17, 1.1)), Box("head", -3.5, -1.2, -5.0, 7, 2, 2, teeth(11, 1.9, False, 5)), Box("head", -3, 0.1, -4.6, 6, 0.5, 4.5, flat(MOUTH))]),
        *tongue(-2.4, hexc("#3A0710")),
        Moving("bulk_body", "body", (0, 0, 0), [
            Box("body", -4.8, -0.4, -2.6, 9.5, 5, 5.5, f(20)), *pair("body", -4.4, 0.4, -3.2, 4, 3.5, 1, f(21, 1.2), rot=(0, 5, -6)),
            *[x for n in range(3) for x in pair("body", -3.9 + 0.3 * n, 5 + 1.7 * n, -2.7, 3, 1, 1, f(24 + n, 1.3), rot=(0, 0, 14))],            # ribs
            *pair("body", -4.6, -1.9, -1.4, 4, 2.5, 3.5, f(28, 1.1), rot=(0, 0, -20)),
            *thorns("body", [(-2, 1, 2.6), (-2.8, 0.2, 4.4), (-2.2, -1, 6)], [(1.4, 3, 2.6), (2.4, 2.6, 4.2), (2.2, 1.2, 5.6)], [(-0.6, 6, 2), (-1, 6, 3.8), (-0.4, 5, 5.2)], [(3.8, 7, 0), (5, 7.6, 0.8), (5.4, 9.2, 1)])]),
        *[Moving(f"back_{i}", "body", at, []) for i, at in enumerate(((-2.6, 1.6, 2.4), (2.6, 1.2, 2.4), (-2.0, 5.2, 2.2), (2.2, 5.6, 2.2)))],
    ]
    moving += sides("bulk_{}_arm", "{}_arm", (0, 0, 0), [
        Box("arm", -4, -2.8, -2.6, 5, 4, 5, f(40, 1.1), rot=(0, 0, -10)), Box("arm", -3.6, 3.6, -2.5, 4.5, 4, 5, f(43)), Box("arm", -3.5, 8.6, -2.5, 5, 2, 5, f(45)),
        *thorns("arm", [(-3.4, -2, 0), (-5.2, -3.6, 0.4), (-5.6, -5.6, 1.4)], [(-3, 4, 1), (-4.6, 3.2, 2.2), (-5, 1.6, 3)], [(-3, 6.6, -0.6), (-4.6, 6.4, 0), (-5.4, 5.2, 0.4)])])
    moving += sides("{}_claws", "{}_arm", (-1, 10, 0), [b for i in range(4) for b in horn_line("arm", [(-1.5, 0, -1.8 + 1.2 * i), (-2.1, 2, -2.4 + 1.5 * i), (-1.2, 4.6, -2.4 + 1.5 * i)], (0.8, 0.25), (0.8, 0.25), nails, steps=2)])
    moving += sides("{}_blade", "{}_arm", (-1, 9, 0), [Box("arm", -0.5, 0, -2, 1, 5, 4, blade), Box("arm", -0.25, 4.5, -2.6, 0.5, 6, 4, blade, rot=(-6, 0, 0)), Box("arm", -0.25, 10, -2.6, 0.5, 5, 2.5, blade, rot=(-8, 0, 0)), Box("arm", -0.25, 14.4, -2.4, 0.5, 3, 1, blade, rot=(-10, 0, 0))])
    moving += sides("bulk_{}_leg", "{}_leg", (0, 0, 0), [
        Box("leg", -2.6, -0.4, -2.6, 4.5, 5, 5, f(50, 1.1)), Box("leg", -2.3, 6, -2.3, 4.5, 4, 5, f(52)), Box("leg", -2.4, 10.2, -4, 4.5, 2, 6.5, f(53, 1.1)),
        *thorns("leg", [(-2.2, 5.4, -1), (-3.4, 4.6, -1.2), (-3.8, 3, -0.8)], [(-1, 8, 2.4), (-1.4, 7.4, 3.8), (-1.2, 6, 4.8)]),
        *[b for i in range(3) for b in horn_line("leg", [(-1.6 + 1.5 * i, 11.4, -3.8), (-1.7 + 1.6 * i, 11.6, -5.4)], (0.8, 0.3), (0.8, 0.3), nails, steps=1)]])
    return body, moving


# ---------------------------------------------------------------------------------------------------------------- what waits in the rock
def mass():
    f = Flesh("#0A0B10", "#56607A", 1.6)
    lumps = [(0, 0, 12, 1, 11), (0.3, 0.2, 9, 2.5, 8.5), (-0.6, 0.4, 6, 4, 6), (4, -2, 4.5, 1.5, 5), (-4, 2.6, 5, 1.5, 4.5), (1.6, -1.6, 4, 3.5, 3.5)]
    moving = [Moving(f"lump_{i}", "root", (x, 24, z), [Box("body", -w / 2, -h, -d / 2, w, h, d, f(60 + i, 1.15))]) for i, (x, z, w, h, d) in enumerate(lumps)]
    return [], moving + [Moving(f"tendril_{i}", "root", at, []) for i, at in enumerate(((-3.6, 22.6, -2.6), (3.4, 22.4, -3), (-2.4, 21.4, 2.6), (2, 20.8, 0.6)))]


# ---------------------------------------------------------------------------------------------------------------- how it runs over them
CHEST = np.array([0, 4.5, -3.0])


def wave(body, moving, height):
    """Opacity: when each pixel is reached, from the chest to the ends of the body, in tongues that run ahead. Left and right share theirs."""
    at = {m.name: m for m in moving}

    def root(name):
        if name in ROOTS:
            return np.array(ROOTS[name], float)
        return root({"arm": "right_arm", "leg": "right_leg"}[name]) if name in ("arm", "leg") else root(at[name].on) + np.array(at[name].at, float)
    res, kept = g.PX * g.SCALE, []
    for b in [*body, *flatten(moving)]:
        size, grow = np.array(b.size, float), np.array(b.grow, float)
        origin = root(b.part if b in body else next(m.name for m in moving if b in m.boxes))
        for face, area in b.faces().items():
            w, h = int(area[2] * res), int(area[3] * res)
            if not w or not h:
                continue
            v, u = np.meshgrid((np.arange(h) + .5) / h, (np.arange(w) + .5) / w, indexing="ij")
            zero, one = np.zeros_like(u), np.ones_like(u)
            p = np.stack({"front": (u, v, zero), "back": (1 - u, v, one), "right": (zero, v, 1 - u), "left": (one, v, u), "top": (u, zero, 1 - v), "bottom": (u, one, 1 - v)}[face], -1).reshape(-1, 3)
            p = turn((p - .5) * (size + 2 * grow), b.rot or (0, 0, 0)) + b.pos + size / 2 + origin
            far = np.linalg.norm((p - CHEST) * (1, 1, 0.8), axis=1)
            x, y, z = p.T
            far += 1.5 * np.sin(1.5 * x + 1.1 * z) + 0.9 * np.sin(3.1 * x - 2.3 * z + 0.4 * y)
            kept.append((int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), far.reshape(h, w)))
    low, high = min(k[2].min() for k in kept), max(k[2].max() for k in kept)
    art = np.full((height * res, g.ATLAS_W * res, 4), 255, np.uint8)
    for u, v, far in kept:
        art[v:v + far.shape[0], u:u + far.shape[1], 3] = np.clip(2 + 248 * (far - low) / (high - low), 2, 250)
    return art


def flesh(f):
    """A piece of it, the same on its left and right edges, for what grows out of the body."""
    art, paint = np.full((32, 32, 4), 255, np.uint8), f(5, 1.15)
    for y in range(32):
        for x in range(32):
            a, b = paint("right", x, y, 32, 32), paint("right", (x + 16) % 32, y, 32, 32)
            art[y, x, :3] = mix(a, b, abs(x - 15.5) / 15.5)[:3]
    return art


def main():
    turns, rows = (0, 40, 90, 180), []
    rest = {"right_arm": (-0.1, 0, 0.16), "left_arm": (0.1, 0, -0.16), "jaw": (0.05, 0, 0)}
    strikes = {"right_arm": (-1.9, -0.2, 0.3), "left_arm": (-0.5, 0, -0.6), "jaw": (0.62, 0, 0), "tongue_0": (-0.2, 0.2, 0), "tongue_1": (0.5, 0.2, 0), "tongue_2": (0.5, -0.3, 0), "tongue_3": (-0.5, -0.3, 0), "head": (0.1, 0.25, 0)}
    calm = ("right_blade", "left_blade", *(f"tongue_{i}" for i in range(4)))
    for who, build in (("venom", venom), ("carnage", carnage), ("mass", mass)):
        body, moving = build()
        publish(FOLDER, f"symbiote_{who}", {"": (body, moving)}, ())
        if who != "mass":
            height = g.pack(body + flatten(moving))
            save(wave(body, moving, height), g.ASSETS / "textures" / "entity" / FOLDER / f"symbiote_{who}_wave.png")
            rows += [shown(stood(body, moving, rest, calm), turns), shown(stood(body, moving, strikes, ("left_blade",)), turns)]
            save(flesh(Flesh("#0A0B10", "#56607A") if who == "venom" else Flesh("#7A0A12", "#F0483A", 2.2, "#1A0206")), g.ASSETS / "textures" / "entity" / FOLDER / f"symbiote_{who}_flesh.png")
        else:
            rows.append(shown(stood(body, moving), turns))
    sheet(g.ROOT / "build" / "symbiotes.png", *rows)


if __name__ == "__main__":
    main()
