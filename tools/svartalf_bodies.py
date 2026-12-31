"""The Dark Elves: Malekith, white hair on black armour, one half of his face burnt; the same once the Aether is in him; and the soldiers who wear a white mask.
Made like the suits, with a cloak, braids and red matter that move by themselves.

Outputs: suit_models/<body>.json and textures/entity/svartalf/<body>.png with <body>_glow.png; "malekith_aether" is another picture of the same body.
Usage: python tools/svartalf_bodies.py            -> build/svartalf.png too: each of them from all sides, striking and aiming, next to Loki
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
from gen_suit_models import Box, cloth, hexc, horn_line, noise, pair, panel, rect, run, seam, sewn, shade  # noqa: E402
from hydra_bodies import BLACK, Kit, line  # noqa: E402
from loki_body import himself  # noqa: E402
from moving_bodies import Moving, both, fist, flatten, hand, plated, publish, sheet, shown, stood, veined  # noqa: E402
from morag_bodies import AIMS, GRIP, READY  # noqa: E402
from shield_bodies import mix  # noqa: E402
from suit_finish import fine  # noqa: E402

RED, EMBER = hexc("#FF3040"), hexc("#FF7A52")       # what shines: the Aether; the light of the soldiers' rifles
GLOWS = (RED, EMBER)
FOLDER = "svartalf"
PALE, CHAR, WHITE, SILVER, NIGHT = hexc("#BDC1CC"), hexc("#352C2C"), hexc("#D9DCE2"), hexc("#8B94A3"), hexc("#23252D")


# ---------------------------------------------------------------------------------------------------------------- Malekith
def plait(colour, seed=0):
    """One knot of a braid: round, dark where the next one covers it."""
    @fine
    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return shade(colour, 0.6)
        u, v = abs((x + 0.5) / w - 0.5) * 2, (y + 0.5) / h
        c = 1.08 - 0.30 * u * u - 0.50 * max(0, v - 0.6) - (0.22 if y == h - 1 else 0)
        return shade(colour, c * (0.90 if (x + y + seed) % 3 == 0 else 1))
    paint.raw = True
    return paint


def hair(colour, seed=0):
    """Combed back and flat, in locks, each of a few strands."""
    @fine
    def paint(face, x, y, w, h):
        s = x + int(1.3 * math.sin(y * 0.13 + seed) + 0.5) + seed
        lock, strand = s // 4, s % 4
        tone = (0.94, 1.04, 0.86, 1.0, 0.90)[(lock * 3 + seed) % 5] * (0.62, 0.98, 1.06, 0.92)[strand]
        return shade(colour, tone * (0.6 if face == "bottom" else 1.06 - 0.16 * y / max(1, h)))
    return paint


def braided(part, x, y, z, w, count, colour, seed=0):
    """A braid that hangs: two strands that cross, knot over knot; a ring of silver at the end."""
    k, out = max(0.5, round(w * 1.2) / 2), []
    for i in range(count):
        for side in (-1, 1):
            deep = 0.05 * ((i + (side > 0)) % 2)                          # never two of them in the same plane
            out.append(Box(part, x + side * w * 0.26 - k / 2, y + 1.1 * i + (0.3 if side > 0 else 0), z - 0.5 + deep, k, 1.5, 1, plait(shade(colour, 1.0 if side > 0 else 0.93), seed + i), rot=(0, 0, side * 34)))
    end = y + 1.1 * count + 0.3
    return out + [Box(part, x - w / 2, end, z - 0.5, w, 1, 1, panel(SILVER, around=line(seam(SILVER), (0, 0.5), (w, 0.5), w=0.1)), grow=0.06), Box(part, x - 0.5, end + 0.9, z - 0.5, 1, 1.5, 1, hair(colour, seed), grow=(0, 0, -0.1))]


def sovereign(aether):
    """28 x 32: long, pale, without a line that smiles; his right side burnt down to something like coal."""
    iris = RED if aether else hexc("#9FC4DC")
    veins = [((-8.5, 18.6), (-10.5, 22), (-9, 26), (-10, 31)), ((-5.5, 11), (-7, 7.4), (-5, 3)), ((-7, 7.4), (-10, 5)), ((6.5, 18.6), (8.4, 22.6), (7.2, 27)), ((8.4, 22.6), (11, 25)), ((8.6, 11.6), (10.4, 8), (9.6, 4))]

    @fine
    def paint(side, x, y, w, h):
        if side == "bottom":
            return shade(PALE, 0.62)
        if side in ("top", "back"):
            return shade(WHITE, 0.8)
        if side != "front":
            f = x if side == "left" else w - 1 - x                       # from the face backwards
            if f > 11 or y < 9:
                return shade(WHITE, 0.72)
            burnt = side == "right" and f < 8 + 2 * noise(y // 3, 1, 5)
            if burnt:
                return shade(CHAR, 1.05 + 0.30 * math.sin(f * 0.8 + 1.5 * math.sin(y * 0.33)))
            return shade(PALE, 0.80 if abs(y - 21 - f * 0.4) < 1.2 else 0.93)
        a, m = x - 13.5, abs(x - 13.5)
        edge = -1.2 + 1.5 * math.sin(y * 0.55) + 1.2 * noise(0, y // 2, 11) + max(0, y - 22) * 0.35 + max(0, 6 - y) * 0.5
        burnt = a < edge
        skin = CHAR if burnt else PALE
        if y < 2:
            return shade(WHITE, 0.8)
        lid = 15.0 - 0.12 * (m - 5)
        if 3.4 < m < 9.0 and abs(y - lid) < 1.25 - (0.6 if m < 4.2 or m > 8.2 else 0):
            return hexc("#0E1318") if 5.8 < m < 6.8 and not aether else iris if 4.2 < m < (8.6 if aether else 7.7) else hexc("#2A0A10") if aether else hexc("#E9ECEF") if not burnt else hexc("#B9B4B0")
        if aether:
            d = min(g.near(a, y, *p, *q) for v in veins for p, q in zip(v, v[1:]))
            if d < 0.45:
                return RED
            if d < 1.2:
                return mix(skin, hexc("#7A1420"), 0.55)
        if 3 < m < 9.8 and -2.6 < y - lid < 0:
            return shade(skin, 0.5) if y - lid < -1.6 else shade(skin, 0.66)
        if not burnt and 2.2 < m < 10.2 and abs(y - 10.6 + (m - 2.2) * 0.30) < 0.7:
            return hexc("#8F959E")
        if ((m - 6.2) / 4.7) ** 2 + ((y - 15.9) / 3.5) ** 2 < 1:
            return mix(skin, hexc("#4A3F55"), 0.45) if not burnt else shade(CHAR, 0.62)
        if burnt:
            # Cracked: what is left of the skin between furrows that never closed.
            furrow = math.sin(a * 0.75 + 1.7 * math.sin(y * 0.31 + 0.6)) + 0.35 * noise(x, y // 2, 6)
            if a > edge - 1.2:
                return hexc("#80504C")
            if abs(y - 25.4) < 0.6 and m < 5 or 21 < y < 22.2 and 0.9 < m < 2.4:
                return hexc("#171011")
            return hexc("#1D1617") if furrow < -0.75 else hexc("#5C3D3B") if furrow > 0.92 else shade(CHAR, 1.05 + 0.28 * furrow)
        if abs(y - 21.6) < 0.7 and 0.9 < m < 2.6:
            return shade(skin, 0.56)
        if 0.8 < m < 1.9 and 12 < y < 21.4:
            return shade(skin, 0.80 if a > 0 else 1.05)
        if abs(y - 25.4) < 0.6 and m < 5:
            return hexc("#6A5260")
        if 25.9 < y < 27.2 and m < 2.8:
            return hexc("#AFA5B0")
        if 21 < y < 26 and abs(m - 3.8 - (y - 21) * 0.30) < 0.5:
            return shade(skin, 0.80)
        if m > 7 and abs(y - 19.2 + (m - 7) * 0.45) < 0.9:
            return shade(skin, 1.10)
        if m > 6.2 and 20 < y < 29 and m > 6.6 + abs(y - 23.4) * 0.5 or m > 12.4 - max(0, y - 23) * 0.9:
            return shade(skin, 0.75)
        return shade(skin, 1.05 if y < 9 or m < 1 else 0.98)
    return paint


def matter(seed=0):
    """What the Aether is made of: neither smoke nor blood. Black at the heart, red where it is thin, alight in places."""
    deep, mid = hexc("#1C0509"), hexc("#7A101D")

    @fine
    def paint(face, x, y, w, h):
        if face in ("top", "bottom"):
            return shade(mid, 0.7)
        flow = math.sin(y * 0.55 + x * 0.9 + seed * 1.7 + 1.1 * math.sin(y * 0.21 + seed)) + 0.45 * noise(x, y // 2, seed)
        if flow > 1.02 and face != "left":
            return RED
        return mix(deep, mid, max(0, min(1, 0.45 + 0.45 * flow)))
    paint.raw = True
    return paint


def coil(part, turns, top, low, wide, centre=-1.0, begin=0.0):
    """Around an arm, from the shoulder to the hand."""
    steps, points = int(turns * 7), []
    for i in range(steps + 1):
        t = i / steps
        a, r = begin + t * turns * 2 * math.pi, 3.45 - 0.35 * t + 0.25 * math.sin(i * 1.9)
        points.append((centre + r * math.cos(a), top + (low - top) * t, r * math.sin(a)))
    return horn_line(part, points, wide, (wide[0] * 0.8, wide[1] * 0.8), matter(3), steps=1)


def wisps(part):
    """What rises from behind a shoulder, thick as a wrist, and comes apart as it goes: no two alike."""
    out = []
    for i, (points, wide) in enumerate((([(1.6, 2.4, -0.2), (-0.4, -0.6, 1.2), (-2.6, -2.4, 0.6), (-3.4, -4.8, -0.8), (-2.4, -6.8, -1.2)], 2.4), ([(-0.6, 3.6, 0.2), (-3.2, 2.2, 1.6), (-5.4, 0.2, 1.8), (-6.4, -2.4, 0.8), (-5.8, -4.6, 0.2)], 2.2),
                                        ([(0.6, 1.4, 0.6), (0.0, -1.8, 1.6), (0.4, -4.2, 1.4), (-0.6, -6.4, 0.6)], 1.7), ([(-2.6, -2.4, 0.6), (-4.6, -3.6, 1.6), (-5.2, -5.6, 2.4)], 1.1), ([(-5.4, 0.2, 1.8), (-7.4, 0.0, 2.6), (-8.6, -1.4, 3.0)], 1.0))):
        out += horn_line(part, points, (wide, 0.35), (wide * 0.7, 0.35), matter(20 + i), steps=2)
    return out


def calves(p, q):
    """Over a boot: three plates behind, one on each side with its rib."""
    return [*[Box("leg", -2 + 0.25 * n, 6.8 + 1.3 * n, 2.35 - 0.08 * n, 4 - 0.5 * n, 1.5, 0.5, p(1.1 - 0.08 * n, ((0.4, 0.2), (2 - 0.25 * n, 1.0), (3.6 - 0.5 * n, 0.2))), rot=(5, 0, 0)) for n in range(3)],
            *pair("leg", -2.8, 6.9, -1.75, 0.5, 2, 3.5, p(1.1, sides=line(BLACK, (0.4, 0.3), (1.75, 1.3), (3.1, 0.3))), rot=(0, 0, 3)), *pair("leg", -2.75, 8.8, -1.5, 0.5, 2, 3, q(1.0, sides=[t for x in (1, 2) for t in line(BLACK, (x, 0.2), (x, 1.6), w=0.1)]), rot=(0, 0, 2))]


def malekith(aether=False):
    burn = lambda paint, seed, many=2, **k: veined(paint, RED, seed, many, hexc("#5A0A14"), **k) if aether else paint  # noqa: E731
    k = Kit("#1B1C22", "#141418", "#24222A", "#A3ACB9", 411)
    e, d, dim = SILVER, seam(NIGHT), shade(NIGHT, 2.1)
    p = lambda light=1.0, *cuts, **f: plated(shade(NIGHT, light), e, *cuts, **f)  # noqa: E731
    q = lambda light=1.0, *cuts, **f: plated(shade(NIGHT, light), dim, *cuts, topped=False, **f)  # noqa: E731
    silver, ds = lambda light=1.0, **f: panel(shade(SILVER, light), **f), seam(SILVER)  # noqa: E731
    blade = panel(shade(SILVER, 0.9), around=line(ds, (0.3, 0), (0.3, 4), w=0.1))
    skin, burnt = (cloth(c, 5, 0.03) for c in (shade(PALE, 1.02), shade(CHAR, 1.2)))
    h = lambda seed=0, light=1.0: hair(shade(WHITE, light), seed)  # noqa: E731
    head = [
        Box("head", -3.5, -8, -3.7, 7, 8, 7, sovereign(aether)), Box("head", -0.5, -5.4, -4.25, 1, 2.5, 1, skin, rot=(-9, 0, 0)), Box("head", -1.5, -0.8, -3.95, 2, 1, 1, burnt), Box("head", 0.5, -0.8, -3.95, 1, 1, 1, skin),
        # Hair: a peak on the brow, pulled back flat over the ears, thick behind.
        Box("head", -3.5, -8.7, -3.4, 7, 1, 7, h(1), grow=(0.25, 0, 0.25)), Box("head", -3, -9.2, -2.7, 6, 1, 6, h(2, 1.05)), *pair("head", -3.7, -8.75, -4.15, 3.5, 1.5, 1, h(3, 1.03), rot=(0, 0, -16)),
        *pair("head", -4.0, -8.5, -3.2, 0.5, 3, 6.5, h(4, 0.95)), *pair("head", -4.0, -5.7, 0.6, 0.5, 4.5, 3, h(5, 0.9)), Box("head", -4, -8.5, 3.2, 8, 7.5, 1, h(6, 0.95)), Box("head", -3.5, -8.9, 2.6, 7, 2, 1.5, h(7), rot=(-28, 0, 0)),
        # Two braids along each side of the skull; one more falls before each ear.
        *[x for y, z in ((-7.9, 0.5), (-6.7, 0.7)) for x in pair("head", -4.5, y, -3.3 + z, 0.5, 1, 6.5, plait(shade(WHITE, 1.02), 8), rot=(-9, 0, 0))],
        *[x for i in range(4) for x in pair("head", -4.35, -5.9 + 1.1 * i, -3.6 + 0.12 * (i % 2), 1, 1.5, 1, plait(WHITE, 30 + i), rot=(0, 0, 22 if i % 2 else -22))], *pair("head", -4.35, -1.6, -3.6, 1, 1, 1, silver(1.0, around=line(ds, (0, 0.5), (1, 0.5), w=0.1)), grow=0.05),
    ]
    for side, coat in ((1, burnt), (-1, skin)):                              # the ears
        head += [Box("head", -4.2 if side > 0 else 3.2, -5.4, -1.5, 1, 2.5, 1.5, coat), *horn_line("head", [(-3.8, -4.4, -0.8), (-4.5, -5.6, 0.2), (-5.2, -6.6, 1.6), (-5.6, -7.2, 2.9)], (0.6, 0.4), (1.7, 0.4), coat, side, steps=1)]
    scale_ = [t for y in range(0, 12) for x in (0.5, 1.5, 2.5, 3.5) for t in line(shade(k.suit, 0.5), (x - 0.5, y + 0.1), (x, y + 0.7), (x + 0.5, y + 0.1), w=0.08)]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(k.s, sides=scale_, back=line(k.ds, (4, 0), (4, 12))), grow=0.28),
        # A collar like the petals of something black.
        Box("body", -3, -1.2, -2.9, 6, 1.5, 5.5, burn(q(1.3, ((3, 0), (3, 1.2))), 41)), *pair("body", -4.3, -2.6, -3.0, 0.5, 3.5, 3, p(1.2), rot=(0, -10, -16)), *pair("body", -4.4, -2.1, -0.6, 0.5, 3, 3.5, p(1.05), rot=(0, 6, -18)), Box("body", -3.5, -1.3, 2.4, 7, 2, 0.5, p(1.0), rot=(-8, 0, 0)),
        # The breast, cut in long facets that all run to the same point; over it four blades of silver.
        *pair("body", -4.5, 0.6, -3.5, 4.5, 5, 1.5, burn(p(1.15, ((0.4, 0.8), (3.9, 3.8)), ((0.4, 2.2), (3.6, 4.8)), ((2.4, 0.2), (4.2, 2.2))), 42, 2), rot=(5, 9, 0)),
        *pair("body", -4.5, 0.5, -4.0, 4.5, 1, 0.5, silver(1.0, front=line(ds, (0.2, 0.7), (4.4, 0.7), w=0.1)), rot=(0, 8, 26)), *pair("body", -3.9, 2.6, -3.9, 3.5, 0.5, 0.5, silver(0.8), rot=(0, 8, 30)),
        Box("body", -0.5, 1.0, -4.35, 1, 6.5, 0.5, silver(1.05, front=line(ds, (0.5, 0.6), (0.5, 6.2), w=0.09))), Box("body", -1, 1.7, -4.75, 2, 2, 0.5, silver(1.15, front=[rect(BLACK, 0.4, 0.4, 1.6, 1.6), rect(RED if aether else shade(SILVER, 0.45), 0.7, 0.7, 1.3, 1.3)]), rot=(0, 0, 45)),
        *[Box("body", -3.5 + n * 0.25, 5.2 + n * 1.1, -3.2 + n * 0.14, 7 - n * 0.5, 1.5, 1, burn(q(1.25 - 0.08 * n, ((2.4 - n * 0.2, 0.1), (3.5 - n * 0.25, 1.0), (4.6 - n * 0.3, 0.1))), 43 + n, 1)) for n in range(4)],
        *[x for n in range(4) for x in pair("body", -4.7, 1.8 + n * 1.8, -1.9, 0.5, 2, 4, q(1.15 - 0.06 * n), rot=(0, 0, 6))],
        Box("body", -4.5, 9.3, -2.5, 9, 1.5, 5, sewn(k.k, around=line(e, (0, 0.12), (9, 0.12), w=0.09) + line(e, (0, 1.38), (9, 1.38), w=0.09)), grow=0.05), Box("body", -1.5, 8.8, -3.2, 3, 2.5, 0.5, silver(1.05, front=line(ds, (0.3, 0.4), (1.5, 2.1), (2.7, 0.4)) + line(ds, (0.9, 0.4), (1.5, 1.2), (2.1, 0.4), w=0.1))),
        *pair("body", -4.0, 9.1, -3.0, 2, 1.5, 0.5, p(1.2, ((0.3, 0.2), (1.7, 1.0)))),
        # What the cloak is fastened by, and the back it hides.
        *pair("body", -4.6, -0.9, -2.4, 2.5, 1, 2.5, silver(1.0, top=[("disc", ds, 1.25, 1.25, 0.8), ("disc", BLACK, 1.25, 1.25, 0.5)], around=line(ds, (0, 0.5), (2.5, 0.5), w=0.09))),
        *pair("body", -3.9, 0.8, 2.0, 3.5, 6, 0.5, q(1.0, ((0.4, 0.5), (3.0, 5.0)))),
    ]
    sleeve = sewn(cloth(k.suit, 412, 0.05), **fist(k.hide, scale_))
    wing = [t for x in (1.3, 2.6, 3.9) for t in line(d, (x, 0), (x + 0.6, 6), w=0.11)]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sleeve, grow=0.28),
        # The shoulder: three blades one over the other, the highest drawn out to a point.
        Box("arm", -4.8, -3.9, -3, 6, 1.5, 6, burn(p(1.3, right=line(d, (0.4, 0.9), (3, 0.3), (5.6, 0.9)), top=wing), 51, 1), rot=(0, 0, 9)), Box("arm", -4.7, -2.6, -2.75, 4, 1.5, 5.5, burn(p(1.12), 52, 1), rot=(0, 0, 0)), Box("arm", -4.3, -1.2, -2.5, 3, 1.5, 5, p(0.98), rot=(0, 0, -7)),
        *horn_line("arm", [(-3.4, -3.4, 0), (-5.4, -4.3, 0.2), (-7.0, -5.6, 0.6), (-8.0, -7.2, 1.1)], (0.9, 0.3), (2.6, 0.4), blade, steps=1), *horn_line("arm", [(-3.6, -2.0, 0), (-5.6, -2.6, 0.2), (-7.0, -3.8, 0.5)], (0.8, 0.3), (2.0, 0.4), blade, steps=1),
        Box("arm", -3.45, 1.0, -2.45, 5, 1.5, 5, sewn(k.k, around=line(e, (0, 0.15), (5, 0.15), w=0.09) + line(e, (0, 1.35), (5, 1.35), w=0.09))), Box("arm", -2.5, 2.6, 1.9, 3, 2, 1, q(1.2)),
        # The forearm: a long guard, a fin of silver that goes back past the elbow.
        Box("arm", -3.6, 4.2, -2.6, 5, 3, 5, burn(p(1.2, ((0.4, 0.4), (2.5, 2.2), (4.6, 0.4)), sides=line(d, (0.4, 0.4), (2.5, 2.2), (4.6, 0.4))), 53, 1), grow=(0.06, 0, 0.06)), Box("arm", -3.5, 7.0, -2.5, 5, 1.5, 5, burn(q(1.05), 54, 1)),
        *horn_line("arm", [(-3.5, 8.0, -0.4), (-3.9, 5.6, 1.0), (-4.2, 3.4, 2.6), (-4.3, 1.8, 4.2)], (0.5, 0.4), (1.5, 0.4), blade, steps=1), Box("arm", -2.5, 8.6, -2.7, 3, 1.5, 0.5, q(1.2, ((1, 0), (1, 1.2)), ((2, 0), (2, 1.2)))), Box("arm", -3.7, 8.7, -1.5, 0.5, 1.5, 3, silver(0.7, right=line(ds, (1, 0), (1, 1.5)) + line(ds, (2, 0), (2, 1.5)))),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(k.s, around=scale_), grow=0.2),
        # A skirt of plates, longer in front of each leg; behind there is the cloak.
        Box("leg", -2.65, -0.9, -3.0, 4, 3.5, 0.5, burn(p(1.2, ((0.3, 0.4), (3.0, 2.6)), ((1.6, 0.2), (3.7, 1.9))), 61, 1), rot=(-6, 0, 3)), Box("leg", -2.5, 2.2, -2.95, 3.5, 3, 0.5, p(1.05, ((0.3, 0.4), (2.6, 2.2))), rot=(-5, 0, 3)), Box("leg", -2.3, 4.8, -2.85, 3, 2.5, 0.5, p(0.92, ((0.3, 0.3), (2.2, 1.8))), rot=(-4, 0, 3)),
        Box("leg", -3.0, -0.9, -2.4, 0.5, 4.5, 5, p(1.1, sides=line(d, (0.4, 0.5), (4.6, 3.2))), rot=(0, 0, 5)), Box("leg", -3.1, 3.3, -2.2, 0.5, 3.5, 4.5, p(0.95, sides=line(d, (0.4, 0.4), (4.1, 2.4))), rot=(0, 0, 3)), Box("leg", -2.4, -0.6, 2.2, 4, 7, 0.5, sewn(cloth(k.suit, 413, 0.1), back=line(dim, (0, 6.7), (4, 6.7), w=0.1)), rot=(4, 0, 0)),
        *k.boots(7, 0.1)[:2], *k.boots(7, 0.1)[3:5], *calves(p, q),
        Box("leg", -1.5, 5.9, -3.0, 3, 5, 0.5, burn(p(1.2, ((1.5, 0), (1.5, 4.4)), ((0.3, 0.4), (1.2, 3.8)), ((2.7, 0.4), (1.8, 3.8))), 62, 1)), *horn_line("leg", [(0, 6.8, -2.9), (0, 5.2, -3.4), (0, 3.4, -3.6)], (1.8, 0.4), (0.8, 0.4), blade, steps=1),
        Box("leg", -1.5, 10.4, -4.2, 3, 1.5, 2, p(1.05, top=line(d, (1.5, 0), (1.5, 2)))), Box("leg", -0.5, 10.9, -5.2, 1, 1, 1.5, silver(0.9)),
    ]
    # Behind: his hair to the middle of the back, three braids over it. It hangs from the body, not from a head that would turn it into the cloak.
    mane = [Box("mane", -3.5, -1.5, -0.7, 7, 7, 1, h(11, 0.92)), Box("mane", -3, 5, -0.6, 6, 4.5, 1, h(12, 0.86)), *[Box("mane", x, 9, -0.6, 2, 2 + n, 1, h(16 + x, 0.8), rot=(0, 0, r)) for x, n, r in ((-3, 0, 3), (-1, 1, 0), (1, 0.5, -3))],
            *braided("mane", 0, 0.2, 0.6, 1.5, 11, WHITE, 50), *braided("mane", -2.3, 0.2, 0.55, 1, 8, shade(WHITE, 0.96), 70), *braided("mane", 2.3, 0.2, 0.55, 1, 8, shade(WHITE, 0.96), 90)]
    # The cloak: strips that turn one way and the other, as heavy cloth falls.
    cloth_, lining, trim = hexc("#17171D"), hexc("#3A1219"), shade(SILVER, 0.62)
    cape = []
    for i in range(5):
        edges = (line(trim, (0.15, 0), (0.15, 20.5), w=0.14) if i == 4 else []) + (line(trim, (2.35, 0), (2.35, 20.5), w=0.14) if i == 0 else [])
        hem = [*line(trim, (0, 20.1), (2.5, 20.1), w=0.2), *line(trim, (0, 19.4), (2.5, 19.4), w=0.08)]
        hem += [*line(trim, (0, 18.6 - (i % 2) * 1.6), (1.25, 17.4), (2.5, 18.6 - (1 - i % 2) * 1.6), w=0.09)] if i in (0, 4) else [*line(trim, (0, 18.8), (1.25, 16.6), (2.5, 18.8), w=0.09), ("disc", trim, 1.25, 18.4, 0.28)]
        folds = line(shade(cloth_, 0.45), (0.9, 0), (1.1, 19), w=0.13) + line(shade(cloth_, 1.9), (1.7, 0), (1.6, 19), w=0.10)
        mirrored = [(kind, c, 2.5 - a, b, 2.5 - x, y, t) for kind, c, a, b, x, y, t in edges]
        cape.append(Box("cape", -6.25 + 2.5 * i, 0, 0.35 * (i % 2), 2.5, 20.5, 0.5, sewn(cloth(cloth_, 420 + i, 0.10), back=folds + hem + edges, front=[rect(lining, 0, 0, 2.5, 20.5), *line(shade(lining, 0.55), (1.2, 0), (1.3, 19), w=0.16), *hem, *mirrored], sides=line(trim, (0.25, 0), (0.25, 20.5), w=0.3)),
                        grow=(0.2, 0, 0), rot=(0, 9 if i % 2 else -9, -2.2 * (i - 2))))
    cape += [Box("cape", -5.5, -0.5, -0.4, 11, 2.5, 1, sewn(cloth(shade(cloth_, 1.25), 426, 0.1), back=line(trim, (0, 2.3), (11, 2.3), w=0.12) + [t for x in (1.6, 3.4, 5.5, 7.6, 9.4) for t in line(shade(cloth_, 0.5), (x, 0), (x, 2.1), w=0.11)]))]
    moving = [Moving("cape", "body", (0, 0.2, 3.1), cape), Moving("mane", "body", (0, -2.4, 4.5), mane),
              *both("aether", "arm", (0, 0, 0), [*coil("aether", 2.3, -1.6, 9.8, (1.5, 0.9)), *coil("aether", 1.2, 3.4, 11.2, (1.0, 0.4), begin=2.6)]), *both("wisps", "body", (-4.6, 0.6, 2.2), wisps("wisps"))]
    return head + torso + arms + legs, moving


# ---------------------------------------------------------------------------------------------------------------- their soldiers
IVORY, PLUM = hexc("#DDDAD0"), hexc("#241E2B")


@fine
def mask(side, x, y, w, h):
    """24 x 32: a white face that says nothing: two holes, the ridge of a nose, no mouth."""
    if side != "front":
        return shade(IVORY, 0.55 if side == "bottom" else 0.8)
    a, m = x - 11.5, abs(x - 11.5)
    if m > 12 - max(0, y - 20) * 0.62 or m > 9 + y * 0.8:
        return hexc("#15151A")
    lid = 13.4 + 0.10 * (m - 5.5)
    hole = ((m - 5.7) / 3.3) ** 2 + ((y - lid) / 1.7) ** 2
    if hole < 1:
        return hexc("#07070A") if y > lid - 1.0 else hexc("#1E1C22")
    if hole < 1.7:
        return shade(IVORY, 0.66 if y < lid else 0.82)
    if 1.0 < m < 1.9 and 12 < y < 21:
        return shade(IVORY, 0.80 if a > 0 else 1.04)
    if abs(y - 21.6) < 0.7 and m < 2.2:
        return shade(IVORY, 0.72)
    if y > 23 and m < 0.7:
        return shade(IVORY, 0.80)                                        # where a mouth would be there is only a seam
    if m > 6 and abs(y - 18.8 + (m - 6) * 0.5) < 0.8:
        return shade(IVORY, 1.06)
    if m > 5.4 and 19.5 < y < 28 and m > 6.0 + abs(y - 23) * 0.45:
        return shade(IVORY, 0.80)
    if abs(y - 5 - m * 0.22) < 0.45 and m < 9:
        return shade(IVORY, 0.78)
    if noise(x // 2, y // 2, 9) > 0.93:
        return shade(IVORY, 0.86)
    return shade(IVORY, 1.02 if y < 11 or m < 1 else 0.96)


def sabre():
    """Long, and curved more towards the point. Along -z from the hand, its edge below."""
    dark, bright = hexc("#3B3F49"), hexc("#C9D0DA")

    @fine
    def steel(face, x, y, w, h):
        if face in ("right", "left"):
            u = x if face == "left" else w - 1 - x                       # from its edge to its back
            return bright if u < 2 else hexc("#8B94A1") if u == 2 else shade(dark, 1.5) if u == w - 2 else dark
        return bright if face == "front" else dark
    steel.raw = True                                                     # one blade, not as many as it has pieces
    wrap = sewn(cloth(PLUM, 5, 0.05), around=[t for z in (0.7, 1.4, 2.1, 2.8, 3.5, 4.2) for t in line(shade(PLUM, 2.2), (z, 0), (z + 0.4, 1.5), w=0.09)])
    b = "sabre"
    return [Box(b, -0.5, -0.75, -2, 1, 1.5, 5.5, wrap), Box(b, -0.5, -1, 3.4, 1, 2, 1, panel(shade(SILVER, 0.8))), Box(b, -1, -1.5, -2.6, 2, 3, 0.5, panel(SILVER, front=line(seam(SILVER), (1, 0), (1, 3)))),
            *horn_line(b, [(0, 1.4, -2.4), (0, 2.6, -3.2), (0, 3.2, -4.6)], (0.6, 0.4), (0.9, 0.4), panel(shade(SILVER, 0.85)), steps=1),
            *horn_line(b, [(0, 0, -2.4), (0, 0.7, -7), (0, 0.4, -12), (0, -1.6, -16.6), (0, -5.0, -20)], (0.5, 0.4), (2.3, 0.7), steel, steps=2)]


def long_gun():
    """All in one curve, black and silver, a line of embers along it."""
    dark = hexc("#2A2C35")
    k, d = lambda light=1.0, **f: panel(shade(dark, light), **f), seam(dark)  # noqa: E731
    s, r = lambda light=1.0, **f: panel(shade(SILVER, light), **f), "rifle"  # noqa: E731
    return [
        Box(r, -0.5, -1.7, -0.7, 1, 3, 1.5, sewn(cloth(PLUM, 6, 0.05), around=[t for y in (0.8, 1.5, 2.2) for t in line(shade(PLUM, 2.2), (0, y), (1.5, y + 0.3), w=0.09)]), rot=(14, 0, 0)),
        Box(r, -1, -4.2, -5, 2, 2.5, 7, k(1.3, sides=line(d, (0, 1.9), (3, 1.9), (4.4, 0.7), (7, 0.7)) + line(SILVER, (0, 2.3), (7, 2.3), w=0.1) + [rect(BLACK, 0.8, 0.6, 3.4, 1.3), rect(EMBER, 1.1, 0.8, 3.1, 1.1)])),
        Box(r, -0.5, -4.9, -6, 1, 1, 8, s(0.9, sides=line(seam(SILVER), (0, 0.6), (8, 0.6), w=0.1)), rot=(3, 0, 0)), Box(r, -0.5, -3.8, -13.5, 1, 1.5, 9, k(1.2, sides=[rect(EMBER, z, 0.6, z + 0.8, 0.9) for z in (1, 2.8, 4.6, 6.4)])),
        *horn_line(r, [(0, -4.6, -5.5), (0, -5.2, -9), (0, -5.0, -12.6), (0, -4.2, -15.6)], (0.8, 0.4), (1.2, 0.4), s(1.0), steps=1), *horn_line(r, [(0, -1.9, -5), (0, -1.5, -8.6), (0, -2.0, -12), (0, -3.2, -14.4)], (0.8, 0.4), (1.2, 0.4), s(0.8), steps=1),
        Box(r, -1, -4.2, -14.4, 2, 2, 1.5, k(1.1, front=[("disc", BLACK, 1, 1, 0.8), ("disc", EMBER, 1, 1, 0.42)], around=line(SILVER, (0, 0.15), (2, 0.15), w=0.1))), Box(r, -0.5, -2.7, -8.6, 1, 1.5, 3, sewn(cloth(PLUM, 7, 0.05))),
        *horn_line(r, [(0, -3.2, 1.6), (0, -3.0, 4.0), (0, -1.6, 6.6)], (1.2, 1.0), (1.8, 2.4), k(1.2, sides=line(SILVER, (0.2, 0), (0.2, 3), w=0.1)), steps=1), Box(r, -0.5, -3.1, 6.2, 1, 3.5, 1, s(0.9), rot=(-24, 0, 0)),
    ]


def dark_elf():
    k = Kit("#1D1B22", "#16151A", "#292530", "#A3ACB9", 431)
    ink, e = hexc("#25262E"), hexc("#7D8593")
    d = seam(ink)
    p = lambda light=1.0, *cuts, **f: plated(shade(ink, light), e, *cuts, **f)  # noqa: E731
    q = lambda light=1.0, *cuts, **f: plated(shade(ink, light), shade(ink, 1.9), *cuts, topped=False, **f)  # noqa: E731
    silver = lambda light=1.0, **f: panel(shade(SILVER, light), **f)  # noqa: E731
    ivory = cloth(IVORY, 4, 0.02)
    head = [
        Box("head", -3, -7.5, -3, 6, 7.5, 6, cloth(BLACK, 3, 0.05)), Box("head", -3, -7.8, -4.4, 6, 8, 1.5, mask), Box("head", -0.5, -5.1, -4.75, 1, 2.5, 1, ivory, rot=(-8, 0, 0)), Box("head", -1, -0.9, -4.7, 2, 1, 1, ivory),
        # The hood: plates one over the other from the brow to the neck, which part before the mask.
        *[Box("head", -4 - 0.12 * n, -9.3 + 0.12 * n * n, -5.0 + 2.2 * n, 8 + 0 * n, 1.5, 3, p(1.25 - 0.06 * n, top=line(d, (4, 0), (4, 3)), around=line(d, (4, 0), (4, 1.2))), grow=(0.12 * n, 0, 0), rot=(-3 - 5 * n, 0, 0)) for n in range(4)],
        *[x for n in range(3) for x in pair("head", -4.6 - 0.12 * n, -8.0 + 0.3 * n, -4.9 + 2.3 * n, 1, 8 + 0.5 * n, 3, p(1.18 - 0.07 * n, sides=line(d, (0.6, 0.6), (1.5, 6.5))), rot=(-4 * n, -8 + 5 * n, 2))],
        *pair("head", -4.1, -1.6, -5.0, 1.5, 2.5, 1.5, p(1.1), rot=(0, 0, -30)),
        Box("head", -1.5, -9.6, -5.5, 3, 3, 0.5, p(1.35, ((0.3, 0.2), (1.5, 2.4), (2.7, 0.2))), rot=(-6, 0, 45)), Box("head", -0.5, -9.2, -5.9, 1, 2.5, 0.5, silver(1.0), rot=(-6, 0, 0)),
        *horn_line("head", [(0, -9.0, -5.0), (0, -9.9, -2.4), (0, -9.5, 1.0), (0, -8.2, 3.6), (0, -6.2, 5.6)], (0.6, 0.4), (1.9, 0.6), silver(0.75), steps=2),
        *[Box("head", -4 + 0.25 * n, -7.4 + 2.1 * n, 3.0 + 0.22 * n, 8 - 0.5 * n, 2.5, 1, p(1.1 - 0.07 * n, ((0.4, 0.4), (4 - 0.25 * n, 1.6), (7.6 - 0.5 * n, 0.4))), rot=(7, 0, 0)) for n in range(4)],
    ]
    weave = [t for y in range(0, 12) for t in line(shade(k.suit, 0.5), (0, y), (4, y + 0.5), w=0.08)]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(k.s, around=weave), grow=0.24), Box("body", -3, -1.1, -2.8, 6, 1.5, 5.5, q(1.2)),
        # Five chevrons, down from the collar to the waist.
        *[x for n in range(5) for x in pair("body", -4.45 + 0.16 * n, 0.3 + 1.35 * n, -3.55 + 0.14 * n, 4.5 - (0.5 if n > 2 else 0), 2, 1, p(1.28 - 0.07 * n) if n % 2 == 0 else q(1.2 - 0.07 * n), rot=(6, 7, 17))],
        Box("body", -0.5, 0.6, -4.1, 1, 7, 0.5, silver(0.95, front=[t for y in (1.6, 3.2, 4.8) for t in line(seam(SILVER), (0, y), (0.5, y + 0.5), (1, y), w=0.1)])),
        *[x for n in range(4) for x in pair("body", -4.65, 2.0 + n * 1.8, -1.9, 0.5, 2, 4, q(1.1 - 0.05 * n), rot=(0, 0, 6))],
        Box("body", -4.5, 9.2, -2.5, 9, 1.5, 5, sewn(k.k, around=line(shade(k.strap, 2), (0, 0.15), (9, 0.15), w=0.08) + line(shade(k.strap, 2), (0, 1.35), (9, 1.35), w=0.08)), grow=0.04), Box("body", -1, 8.9, -3.0, 2, 2, 0.5, silver(1.0, front=[rect(BLACK, 0.6, 0.6, 1.4, 1.4)]), rot=(0, 0, 45)),
        *pair("body", -4.0, 9.0, -3.0, 1.5, 2, 0.5, k.pouch(1.5, 2)), Box("body", -1.5, 10.6, -2.9, 3, 6, 0.5, sewn(cloth(PLUM, 432, 0.10), front=line(e, (0.15, 0), (0.15, 6), w=0.1) + line(e, (2.85, 0), (2.85, 6), w=0.1) + line(e, (0, 5.8), (3, 5.8), w=0.14) + line(shade(PLUM, 0.5), (1.5, 0), (1.5, 5.4), w=0.12)), rot=(-4, 0, 0)),
        *pair("body", -4.3, 0.3, 2.0, 4.5, 3.5, 1, p(1.15, ((0.4, 0.5), (3.6, 2.6))), rot=(-5, -5, 0)), *[Box("body", -3.5 + 0.25 * n, 3.6 + 1.7 * n, 2.1 - 0.06 * n, 7 - 0.5 * n, 2, 0.5, q(1.1 - 0.06 * n, ((3.0 - 0.25 * n, 0.2), (3.5 - 0.25 * n, 1.2), (4.0 - 0.25 * n, 0.2)))) for n in range(3)],
        Box("body", -0.5, 0.2, 2.9, 1, 8, 0.5, silver(0.75, back=[t for y in (1.5, 3, 4.5, 6) for t in line(seam(SILVER), (0, y), (1, y), w=0.1)])),
    ]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(k.s, **fist(k.hide, weave)), grow=0.26),
        Box("arm", -4.5, -3.7, -2.75, 5.5, 1.5, 5.5, p(1.3, right=line(d, (0.4, 0.9), (2.75, 0.3), (5.1, 0.9)), top=line(d, (1.6, 0), (1.6, 5.5)) + line(d, (3.2, 0), (3.2, 5.5))), rot=(0, 0, 0)), Box("arm", -4.5, -2.4, -2.6, 3.5, 1.5, 5, q(1.15), rot=(0, 0, -5)), Box("arm", -4.2, -1.1, -2.4, 2.5, 1.5, 5, p(1.05), rot=(0, 0, -8)), Box("arm", -3.8, 0.2, -2.2, 1.5, 1.5, 4.5, q(0.95), rot=(0, 0, -6)),
        *horn_line("arm", [(-3.8, -3.1, -0.2), (-5.4, -3.7, 0), (-6.6, -5.0, 0.6)], (1.1, 0.3), (2.2, 0.4), silver(0.85), steps=1),
        Box("arm", -3.45, 2.6, -2.45, 5, 1, 5, k.k), Box("arm", -3.6, 4.4, -2.6, 5, 2.5, 5, p(1.2, ((0.4, 0.4), (2.5, 1.7), (4.6, 0.4))), grow=(0.05, 0, 0.05)), Box("arm", -3.5, 6.7, -2.5, 5, 2, 5, q(1.05, ((0.4, 0.3), (2.5, 1.3), (4.6, 0.3)))),
        Box("arm", -3.95, 4.0, -0.75, 0.5, 5, 1.5, silver(0.8, right=line(seam(SILVER), (0.75, 0.4), (0.75, 4.6), w=0.1))), Box("arm", -2.5, 8.6, -2.65, 3, 1.5, 0.5, q(1.2, ((1, 0), (1, 1.2)), ((2, 0), (2, 1.2)))), Box("arm", -3.65, 8.8, -1.5, 0.5, 1, 3, q(1.2)),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(k.s, around=weave), grow=0.2),
        Box("leg", -2.7, -0.8, -2.85, 3.5, 3, 0.5, p(1.2, ((0.3, 0.4), (2.8, 2.2))), rot=(-5, 0, 4)), Box("leg", -2.55, 1.9, -2.8, 3, 2.5, 0.5, q(1.05, ((0.3, 0.3), (2.4, 1.8))), rot=(-4, 0, 3)), Box("leg", -2.95, -0.8, -2.3, 0.5, 3.5, 4.5, p(1.1), rot=(0, 0, 6)), Box("leg", -2.9, 2.5, -2.1, 0.5, 2.5, 4, q(1.0), rot=(0, 0, 4)),
        Box("leg", -2.5, -0.6, 2.1, 4.5, 6, 0.5, sewn(cloth(PLUM, 433, 0.10), back=line(e, (0, 5.75), (4.5, 5.75), w=0.12) + line(shade(PLUM, 0.5), (1.5, 0), (1.6, 5.4), w=0.12) + line(shade(PLUM, 0.5), (3.1, 0), (3.0, 5.4), w=0.12)), rot=(5, 0, 0)),
        Box("leg", -1.5, 4.4, -2.95, 3, 2, 1, p(1.3, ((0.4, 0.3), (1.5, 1.2), (2.6, 0.3)))), *k.boots(7, 0.06)[:2], *k.boots(7, 0.06)[3:5], *calves(p, q),
        Box("leg", -1.5, 6.4, -2.95, 3, 4.5, 0.5, p(1.15, ((1.5, 0), (1.5, 4)), ((0.3, 0.5), (1.1, 3.4)), ((2.7, 0.5), (1.9, 3.4)))), Box("leg", -1.5, 10.5, -4.1, 3, 1.5, 2, q(1.1, top=line(d, (1.5, 0), (1.5, 2)))),
    ]
    return head + torso + arms + legs, [Moving("sabre", "right_arm", GRIP, sabre()), Moving("rifle", "root", hand((0, 0, 0), GRIP), long_gun())]


# ---------------------------------------------------------------------------------------------------------------- what this tool shows
def main():
    g.GLOWING.update(GLOWS)
    publish(FOLDER, "malekith", {"": malekith(), "_aether": malekith(True)}, GLOWS, dull=("",))
    publish(FOLDER, "dark_elf", {"": dark_elf()}, GLOWS)
    turns, rows = (0, 40, -40, 90, 180), []
    calm, burning, elf, (loki, cape) = malekith(), malekith(True), dark_elf(), himself()
    red = ("right_aether", "left_aether", "right_wisps", "left_wisps")
    rest = {"cape": (0.10, 0, 0), "mane": (0.10, 0, 0), "right_arm": (0, 0, 0.05), "left_arm": (0, 0, -0.05)}
    casts = {**rest, "right_arm": (-1.5, -0.25, 0.1), "left_arm": (-0.5, 0, -0.7), "cape": (0.5, 0, 0), "mane": (0.5, 0, 0)}
    if not {"elf", "faces"} & set(sys.argv):
        for (body, moving), pose, gone in ((calm, rest, red), (burning, rest, ()), (burning, casts, ())):
            g.paint_boxes("malekith", body + flatten(moving))
            rows.append(shown(stood(body, moving, pose, gone), turns))
    if not {"malekith", "faces"} & set(sys.argv):
        g.paint_boxes("dark_elf", elf[0] + flatten(elf[1]))
        low = {"right_arm": (-0.15, 0, 0.12), "sabre": (0.55, 0, 0)}
        rows += [shown(stood(*elf, low, ("rifle",)), turns), shown(stood(*elf, {"right_arm": (-2.5, 0.1, 0.35), "left_arm": (-1.2, -0.5, 0)}, ("rifle",)), turns), shown(stood(*elf, READY, ("sabre",)), turns), shown(stood(*elf, AIMS, ("sabre",)), turns)]
    for b in cape:
        b.part = "body"
    g.paint_boxes("loki", loki + cape)
    if "faces" in sys.argv:
        for body, moving in (calm, burning):
            g.paint_boxes("malekith", body + flatten(moving))
            rows.append(shown(stood(body, moving, rest, red), (0, 35, 180, 90), 19, 13, 20, -10, zoom=2))
        g.paint_boxes("dark_elf", elf[0] + flatten(elf[1]))
        rows.append(shown(stood(*elf, {}, ("rifle",)), (0, 35, 90, 180), 19, 14, 15, -12, zoom=2))
    sheet(g.ROOT / "build" / "svartalf.png", *rows, shown(stood(loki + cape, []), turns))


if __name__ == "__main__":
    main()
