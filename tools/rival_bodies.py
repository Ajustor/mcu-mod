"""The five rivals, made like the people of S.H.I.E.L.D. (shield_bodies.py), and what each leaves to whoever beat him: something to wear on the face.

Outputs: suit_models/<rival>.json with textures/entity/rival/<rival>.png, and, as gen_suit_models.py does it, a suit of one piece: trophy_<rival>
Usage: python tools/rival_bodies.py            -> build/rivals.png too: all of them from five sides
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import shield_bodies as s  # noqa: E402
import winter_soldier as ws  # noqa: E402
from gen_suit_models import Box, cloth, hexc, pair, panel, rect, seam, sewn, shade  # noqa: E402
from hydra_bodies import BLACK, Kit, line, ring  # noqa: E402
from suit_finish import fine  # noqa: E402

BONE, BLUE, CORE, EYES = hexc("#D9D5CB"), hexc("#7FE3FF"), hexc("#F2FDFF"), hexc("#E0762A")
LIGHTS = [BLUE, CORE, EYES]


# ---------------------------------------------------------------------------------------------------------------- Crossbones
@fine
def painted_skull(face, x, y, w, h):
    """28 x 32: a black mask, and a skull somebody painted on it by hand."""
    black = hexc("#17181B")
    if face != "front":
        return shade(black, 0.9 + 0.12 * ((x // 3 + y // 5) % 2))
    m = abs(x - 13.5)
    if ((m - 6.2) / 3.9) ** 2 + ((y - 14.2) / 3.4) ** 2 < 1:
        if ((m - 6.2) / 1.7) ** 2 + ((y - 14.4) / 1.0) ** 2 < 1:
            return hexc("#1A1012") if abs(m - 6.2) < 0.6 else hexc("#ECE5D8")
        return hexc("#0B0B0D")
    if m < 1.7 and 18 < y < 21.4 and m > (21.4 - y) * 0.25:
        return hexc("#0B0B0D")
    if m < 8 and 23.2 < y < 28.2:
        return hexc("#0B0B0D") if int(m + 0.5) % 3 == 0 or abs(y - 25.6) < 0.5 else shade(BONE, 0.86)
    worn = (x * 7 + y * 13) % 17 == 0
    if m < 12.4 - max(0, y - 19) * 0.55 and y > 3.5 and not worn:
        return shade(BONE, 1.02 - 0.018 * m - (0.12 if y < 6 else 0))
    return black


def wide(face_of_seven):
    """The same drawing on a head of eight."""
    @fine
    def paint(face, x, y, w, h):
        return face_of_seven(face, x * 27 / 31, y, w, h)
    return paint


def crossbones():
    k = Kit("#1E2024", "#131417", "#26282D", "#7D848D", 411)
    st, steel, ds, d = k.k, k.steel, seam(k.suit), seam(k.steel)
    glint = shade(k.suit, 1.8)
    cross = [t for a, b in (((1.2, 1.2), (6.8, 6.6)), ((6.8, 1.2), (1.2, 6.6))) for t in line(BONE, a, b, w=0.42)]
    knobs = [("disc", BONE, x + i * 0.35, y + j * 0.35, 0.55) for x, y in ((1.2, 1.2), (6.8, 6.6), (6.8, 1.2), (1.2, 6.6)) for i, j in ((-1, 0.6), (0.6, -1))]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(k.s, sides=line(ds, (2, 0), (2, 12)), back=line(ds, (4, 0), (4, 12))), grow=0.34),
        Box("body", -4, 0.4, -3.05, 8, 8, 1, panel(shade(k.suit, 1.15), front=cross + knobs + line(ds, (0, 7.4), (8, 7.4))), grow=(0.1, 0, 0)),
        Box("body", -4, 0.4, 2.1, 8, 8, 1, panel(shade(k.suit, 1.1), back=line(ds, (0, 2.6), (8, 2.6)) + line(ds, (0, 5.2), (8, 5.2)))),
        *pair("body", -4.5, 1.6, -2.5, 0.5, 5, 5, sewn(st, right=line(glint, (0, 1.6), (5, 1.6), w=0.08) + line(glint, (0, 3.4), (5, 3.4), w=0.08))),
        *pair("body", -3.4, -1, -3, 2, 1.5, 6, sewn(st, top=line(glint, (0.3, 0), (0.3, 6), w=0.08))),
        *(Box("body", x, 6.2, -3.7, 1.5, 2.5, 1, k.pouch(1.5, 2.5)) for x in (-3.4, -1.7, 0.2, 1.9)), *k.belt(9.4),
    ]
    piston = panel(shade(steel, 1.2), around=line(d, (0, 0.7), (6, 0.7)) + line(d, (0, 2.2), (6, 2.2)))
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(k.s, around=[*k.glove(), *line(ds, (0, 2.4), (4, 2.8))], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.32),
        Box("arm", -3.9, -2.9, -2.6, 5, 2.5, 5, panel(shade(k.suit, 1.3), right=line(BONE, (0.6, 0.5), (4.4, 2), w=0.24) + line(BONE, (4.4, 0.5), (0.6, 2), w=0.24)), rot=(0, 0, -8)),
        # The gauntlets: a block of steel as long as the forearm, its two pistons, and the plate that strikes.
        Box("arm", -3.9, 3.8, -3, 6, 5.5, 6, panel(shade(steel, 0.72), around=line(d, (0, 0.5), (6, 0.5)) + line(d, (0, 4.8), (6, 4.8)) + [("disc", d, x, y, 0.22) for x in (0.8, 5.2) for y in (1.2, 4.2)], right=[rect(hexc("#B3262C"), 2.4, 1.2, 3.6, 4.2)])),
        Box("arm", -4.7, 4.4, -2.2, 1, 5, 1.5, piston), Box("arm", -4.7, 4.4, 0.7, 1, 5, 1.5, piston),
        Box("arm", -3.6, 9.2, -2.7, 5.5, 1.5, 5.5, panel(shade(steel, 0.95), bottom=[rect(shade(steel, 0.5), 0.8, 0.8, 4.7, 4.7)], around=line(d, (0, 0.8), (6, 0.8)))),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(cloth(hexc("#282A2F"), 418, 0.08), front=line(ds, (0, 2), (4, 2.4)), sides=line(ds, (2, 0), (2, 8))), grow=0.26),
        Box("leg", -1.75, 3.9, -3, 3.5, 2.5, 1, panel(shade(k.hide, 2), front=line(BLACK, (0.4, 0.8), (3.1, 0.8)) + line(BLACK, (0.4, 1.7), (3.1, 1.7)))), Box("leg", -2.5, 4.6, -2.5, 5, 0.5, 5, st),
        Box("right_leg", -3.2, 0.8, -1.5, 1, 3.5, 2.5, sewn(k.l, right=line(k.edge, (0, 1), (2.5, 1), w=0.08))), Box("right_leg", -2.5, 2, -2.5, 5, 0.5, 5, st),
    ]
    mask = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, painted_skull, grow=0.3), Box("head", -3.5, -8.7, -3.5, 7, 0.5, 7, cloth(hexc("#17181B"), 419, 0.05)),
        *pair("head", -4.4, -5.6, -1.2, 0.5, 2, 2.5, panel(shade(k.hide, 1.6))), Box("head", -0.5, -8.9, -3.4, 1, 0.5, 7, st),
    ]
    # A head of flesh is one unit wider than theirs.
    worn = [Box("head", -4, -8, -4, 8, 8, 8, wide(painted_skull), grow=0.55), *pair("head", -5, -5.6, -1.2, 0.5, 2, 2.5, panel(shade(k.hide, 1.6)))]
    return torso + arms + legs + k.boots(6.2, 0.08), mask, worn


# ---------------------------------------------------------------------------------------------------------------- Whiplash
VANKO = s.Face("#C79C7E", "#4C4643", "#6A7C86", "bob", temples="#8F8A84")
VANKO.old = False


def whiplash():
    k = Kit("#C9662B", "#26221F", "#1F1D1C", "#8C949C", 431)
    skin, steel, d, st = VANKO.skin, k.steel, seam(k.steel), k.k
    ink = s.mix(skin, hexc("#27303A"), 0.72)
    chest = line(shade(skin, 0.72), (1, 3.7), (3.6, 4.2), (4.4, 4.2), (7, 3.7), w=0.1) + line(shade(skin, 0.78), (4, 4.2), (4, 9), w=0.09) + [t for y in (6, 7.6) for t in line(shade(skin, 0.8), (2.4, y), (5.6, y), w=0.08)]
    marks = [("disc", ink, 1.5, 1.8, 0.7), ("disc", skin, 1.5, 1.8, 0.4), *line(ink, (5.6, 6.6), (6.9, 9), w=0.16), *line(ink, (6.9, 6.6), (5.6, 9), w=0.16), *line(ink, (0.9, 6.4), (2, 8.6), w=0.12)]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(cloth(skin, 432, 0.04), front=chest + marks, back=line(shade(skin, 0.75), (4, 0), (4, 9), w=0.1) + [t for y in (2, 4, 6) for t in line(ink, (1.6, y), (6.4, y + 0.3), w=0.16)]), grow=0.16),
        # The harness, and in the middle of it a reactor like only one other man could make.
        *(Box("body", -0.5, -0.7, z, 1, 9, 0.5, panel(shade(steel, 0.8), around=line(d, (0, 2), (1, 2)) + line(d, (0, 5), (1, 5))), rot=(0, 0, t)) for z in (-2.75, 2.3) for t in (33, -33)),
        Box("body", -1.75, 2.2, -3.3, 3.5, 3.5, 1, panel(shade(steel, 0.75), front=[("disc", d, 1.75, 1.75, 1.6), ("disc", shade(BLUE, 0.55), 1.75, 1.75, 1.35), ("disc", BLUE, 1.75, 1.75, 1.05), ("disc", CORE, 1.75, 1.75, 0.5)])),
        Box("body", -4.4, 6.9, -2.4, 9, 1, 5, panel(shade(steel, 0.85), around=line(d, (0, 0.5), (9, 0.5)))),
        # The overalls, down to the waist, their sleeves tied there.
        Box("body", -4, 8.6, -2, 8, 3.5, 4, sewn(k.s, around=line(shade(k.suit, 1.4), (0, 0.3), (8, 0.3), w=0.12)), grow=0.42),
        Box("body", -2, 8.4, -3, 4, 1.5, 1, sewn(k.s, front=line(seam(k.suit), (1.4, 0), (2.2, 1.5)))), Box("body", -1.8, 9.6, -3, 1.5, 3.5, 0.5, k.s, rot=(0, 0, 8)), Box("body", 0.4, 9.6, -3, 1.5, 3, 0.5, k.s, rot=(0, 0, -10)),
    ]
    whip = [Box("arm", -1.5 - (i % 2) * 0.5, 11 + i * 1.5, -0.75 - i * 0.9, 1, 2, 1, panel(shade(steel, 0.55), around=line(BLUE, (0, 1), (1, 1), w=0.32)), rot=(-34, 0, 0)) for i in range(7)]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(cloth(skin, 433, 0.04), right=[("disc", ink, 2, 3.2, 1), ("disc", skin, 2, 3.2, 0.55), *line(ink, (0.8, 5), (3.2, 5), w=0.16)], around=[rect(k.hide, 0, 8.6, 4, 12)], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.12),
        Box("arm", -3.8, -2.6, -2.5, 4.5, 2, 5, panel(shade(steel, 0.9), right=line(d, (0, 1), (5, 1)), top=line(d, (2, 0), (2, 5))), rot=(0, 0, -7)),
        Box("arm", -3.7, -0.6, -0.5, 0.5, 6, 1, panel(shade(steel, 0.75), right=line(d, (0.5, 0), (0.5, 6)))), Box("arm", -3.5, 1.4, -2.5, 5, 0.5, 5, panel(shade(steel, 0.8))),
        Box("arm", -3.5, 5, -2.5, 5, 3.5, 5, panel(shade(steel, 0.82), around=line(d, (0, 0.6), (5, 0.6)) + line(d, (0, 2.9), (5, 2.9)), right=line(BLUE, (0.8, 1.75), (4.2, 1.75), w=0.22))),
        Box("arm", -4, 5.6, -1, 0.5, 2.5, 2, panel(shade(steel, 1.1), right=[("disc", BLUE, 1, 1.25, 0.5)])), *whip,
    ]
    legs = [Box("leg", -2, 0, -2, 4, 12, 4, sewn(k.s, front=line(seam(k.suit), (0, 4.4), (4, 4.8)), sides=[rect(shade(k.suit, 0.5), 1.4, 0, 2.6, 8)]), grow=0.3),
            Box("leg", -2.95, -0.4, -0.5, 0.5, 6, 1, panel(shade(steel, 0.75), right=line(d, (0.5, 0), (0.5, 6))))]
    h = s.locks(VANKO.hair, 5)
    head = [*s.head_of(VANKO, wired=False), *pair("head", -4.4, -2, -3, 1, 3, 6, h, rot=(0, 0, 6)), Box("head", -4, -1, 2.9, 8, 3, 1, h, rot=(9, 0, 0)),
            Box("head", -2.5, -1.4, -3.9, 5, 1.5, 1, cloth(VANKO.temples, 436, 0.1)), Box("head", -2, -2.65, -3.8, 4, 0.5, 0.5, cloth(VANKO.temples, 437, 0.1))]
    # What he welds with.
    glass = panel(shade(steel, 0.7), front=[("disc", d, 1.5, 1.5, 1.45), ("disc", hexc("#163A44"), 1.5, 1.5, 1.15), ("disc", BLUE, 1.1, 1.1, 0.4)])
    trophy = [*pair("head", -3.4, -5.6, -4.9, 3, 3, 1, glass), Box("head", -0.5, -4.6, -4.7, 1, 1, 0.5, panel(steel)), Box("head", -4, -5, -4, 8, 1.5, 8, sewn(k.l, around=line(k.edge, (0, 0.2), (8, 0.2), w=0.08)), grow=0.55),
              *pair("head", -4.95, -5.3, -1, 0.5, 2, 2, panel(shade(steel, 1.1), right=[("disc", BLUE, 1, 1, 0.45)]))]
    return torso + arms + legs + k.boots(6.8, 0.08), head, trophy


# ---------------------------------------------------------------------------------------------------------------- Mordo
KARL = s.Face("#7A4E36", "#19130F", "#3A2414", "crop")


def mordo():
    k = Kit("#2C5B40", "#3A2A1E", "#4E3724", "#B08D4A", 451)
    green, dark, gold, ds = k.suit, hexc("#1C3A29"), k.steel, seam(k.suit)
    pale = shade(green, 1.5)
    weave = cloth(dark, 452, 0.08)
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(weave, front=line(pale, (4, 0), (4, 9), w=0.08)), grow=0.26),
        # The robe crosses over the chest.
        Box("body", -4.3, -0.2, -2.9, 5, 10, 0.5, sewn(k.s, front=line(gold, (4.7, 0), (1.2, 10), w=0.18)), rot=(0, 0, -6)), Box("body", -0.6, -0.2, -2.7, 5, 10, 0.5, sewn(k.s, front=line(gold, (0.3, 0), (3.6, 10), w=0.18)), rot=(0, 0, 6)),
        Box("body", -4, 0, 2.05, 8, 11, 0.5, sewn(k.s, back=line(ds, (4, 0), (4, 11)) + line(gold, (0, 0.4), (8, 0.4), w=0.14)), grow=(0.35, 0, 0)), *pair("body", -4.65, 0.4, -2.4, 0.5, 9, 5, k.s),
        *pair("body", -3.3, -1.2, -2.8, 0.5, 2, 5.5, sewn(k.s, right=line(gold, (0, 0.2), (5.5, 0.2), w=0.14)), rot=(0, 0, -8)), Box("body", -3, -1.2, 2.5, 6, 2, 0.5, k.s, rot=(-6, 0, 0)),
        Box("body", -4.5, 7.6, -2.5, 9, 3, 5, sewn(k.k, around=line(shade(k.strap, 1.7), (0, 0.4), (9, 0.4), w=0.09) + line(shade(k.strap, 1.7), (0, 1.5), (9, 1.5), w=0.09) + line(shade(k.strap, 1.7), (0, 2.6), (9, 2.6), w=0.09)), grow=0.1),
        *(Box("body", x, 7.8, -3.1, 1, 2.5, 0.5, panel(gold, front=[rect(seam(gold), 0.3, 0.5, 0.7, 2)])) for x in (-2.6, 1.6)),
        Box("body", -1, 10.4, -3, 2, 5, 0.5, sewn(k.s, front=line(gold, (0.2, 0), (0.2, 5), w=0.1) + line(gold, (1.8, 0), (1.8, 5), w=0.1))),
        # The Staff of the Living Tribunal, across the back.
        Box("body", -0.5, -5, 3, 1, 17, 1, panel(shade(k.strap, 1.4), around=[t for y in range(1, 17, 2) for t in line(gold, (0, y), (1, y + 0.4), w=0.12)]), rot=(0, 0, 38)),
    ]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(weave, around=[rect(KARL.skin, 0, 9.4, 4, 12)], bottom=[rect(KARL.skin, 0, 0, 4, 4)]), grow=0.18),
        Box("arm", -3.6, -2.5, -2.5, 4.5, 6.5, 5, sewn(k.s, around=line(gold, (0, 6.1), (5, 6.1), w=0.16) + line(ds, (0, 2), (5, 2.4)))),
        Box("arm", -3.5, 5, -2.5, 5, 4, 5, sewn(k.k, around=[t for y in (0.6, 1.4, 2.2, 3, 3.7) for t in line(shade(k.strap, 1.75), (0, y), (5, y + 0.3), w=0.1)])),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, cloth(hexc("#231E1A"), 456, 0.08), grow=0.2),
        Box("leg", -2.4, -1, -2.6, 4.5, 8, 0.5, sewn(k.s, front=line(gold, (0, 7.6), (4.5, 7.6), w=0.16) + line(ds, (1.6, 0), (1.8, 8)))), Box("leg", -2.4, -1, 2.15, 4.5, 8.5, 0.5, sewn(k.s, back=line(gold, (0, 8.1), (4.5, 8.1), w=0.16) + line(ds, (2.4, 0), (2.2, 8)))),
        Box("leg", -2.6, -1, -2.4, 0.5, 8, 5, sewn(k.s, right=line(gold, (0, 7.6), (5, 7.6), w=0.16))),
    ]
    # The Vaulting Boots of Valtorr.
    boots = [*k.boots(7, 0), Box("leg", -2.5, 10.8, -3.6, 5, 0.5, 6, panel(gold)), *pair("leg", -2.9, 9.8, 0.4, 0.5, 1.5, 2, panel(gold), rot=(20, 0, 0))]
    head = s.head_of(KARL, wired=False)
    brim = sewn(cloth(shade(green, 1.1), 457, 0.08), around=line(gold, (0, 0.4), (9, 0.4), w=0.2))
    trophy = [Box("head", -4, -8, -4, 8, 1, 8, k.s, grow=0.6), *pair("head", -4.9, -8.4, -4.4, 1, 9, 9, k.s, rot=(0, 0, 3)), Box("head", -4.5, -8.4, 4, 9, 9, 1, k.s), Box("head", -4.5, -9.2, -5, 9, 2, 1.5, brim, rot=(-12, 0, 0)),
              *pair("head", -5, -7.8, -5, 1, 7, 1, sewn(k.s, front=line(gold, (0.8, 0), (0.8, 7), w=0.16))), Box("head", -3.5, -7.6, 4.8, 7, 5, 1.5, k.s, rot=(16, 0, 0))]
    return torso + arms + legs + boots, head, trophy


# ---------------------------------------------------------------------------------------------------------------- Abomination
HIDE = hexc("#8C8A5C")


def hide(seed, tint=1.0):
    """Skin like bark, with bone coming through."""
    c0, crack = shade(HIDE, tint), shade(HIDE, 0.62)

    def paint(face, x, y, w, h):
        n = math.sin(x * 1.7 + seed) + math.sin(y * 1.3 + x * 0.6 + seed * 2) + math.sin((x + y) * 0.9 - seed)
        c = crack if n > 1.9 else shade(c0, 1 + 0.07 * n)
        return shade(c, 1.1) if face == "top" else shade(c, 0.68) if face == "bottom" else c
    return paint


@fine
def monster(face, x, y, w, h):
    m = abs(x - 13.5)
    c = shade(HIDE, 0.98 + 0.05 * math.sin(x * 0.8 + y * 0.5) + 0.05 * math.sin(y * 1.1))
    if face != "front":
        return shade(c, 0.9)
    if ((m - 6.4) / 2.0) ** 2 + ((y - 15.0) / 1.1) ** 2 < 1:
        return hexc("#2A0D06") if abs(m - 6.4) < 0.6 else EYES
    if ((m - 6.4) / 4.2) ** 2 + ((y - 14.6) / 3.0) ** 2 < 1:
        return shade(HIDE, 0.42)
    if m < 2.4 and 18.6 < y < 20.6:
        return shade(HIDE, 0.4) if m > 0.7 else c
    if m < 8.4 and 23 < y < 28.4:
        tooth = int(x) % 4 < 2
        return hexc("#1E0E0A") if 25 < y < 26.4 or not tooth else BONE
    if m < 9.2 and 22 < y < 29.2:
        return shade(HIDE, 0.6)
    if abs(y - 11.2 - abs(m - 6) * 0.2) < 1.3 and m > 1.5:
        return shade(HIDE, 1.28)
    return c


def abomination():
    bone = cloth(BONE, 471, 0.08)
    light = shade(HIDE, 1.22)
    abdomen = line(shade(HIDE, 0.6), (4.5, 1), (4.5, 7), w=0.12) + [t for y in (2.4, 4.2, 6) for t in line(shade(HIDE, 0.62), (1.6, y), (7.4, y), w=0.12)]
    torso = [
        Box("body", -5, -1, -2.5, 10, 7, 5.5, hide(1), grow=0.3), Box("body", -4.5, 5.6, -2, 9, 6.5, 4.5, sewn(hide(2, 0.94), front=abdomen)),
        *pair("body", -5, 0, -3.6, 4.5, 4.5, 1.5, hide(3, 1.08), rot=(0, 0, 4)), Box("body", -4, -2.4, -1, 8, 2, 4, hide(4, 0.9)),
        *(Box("body", -0.75, y, 3 + 0.25 * i, 1.5, 1.5, 2, bone, rot=(28, 0, 0)) for i, y in enumerate((6.6, 4.2, 1.8, -0.6))),
        *pair("body", -3.4, 0.4, 2.8, 2, 5, 1, hide(5, 1.1), rot=(0, 0, -10)),
        Box("body", -4.5, 9.8, -2.3, 9, 3, 5, cloth(hexc("#2C2733"), 472, 0.12), grow=0.15),
    ]
    arms = [
        Box("arm", -4.6, -2.8, -2.8, 6, 5, 5.5, hide(6, 1.05), grow=0.2), Box("arm", -4, 1.6, -2.4, 5, 4, 5, hide(7, 0.96)), Box("arm", -4.6, 5, -2.9, 6, 5, 6, hide(8, 1.02)),
        Box("arm", -4.4, 9.6, -2.7, 5.5, 3.5, 5.5, sewn(hide(9, 0.92), around=line(shade(HIDE, 0.5), (0, 0.8), (5.5, 0.8), w=0.12))),
        *(Box("arm", -4.4 + i * 1.9, 12.6, -2.9, 1.5, 1.5, 1.5, bone, rot=(-16, 0, 0)) for i in range(3)),
        Box("arm", -5.4, -2.4, -1, 1.5, 3, 2, bone, rot=(0, 0, 24)), Box("arm", -2.6, 5.4, 2.6, 2, 3, 2, bone, rot=(26, 0, 0)), Box("arm", -5.2, 6, -1, 1, 3, 2, bone, rot=(0, 0, 14)),
    ]
    legs = [
        Box("leg", -2.6, -0.4, -2.4, 5, 5.5, 5, cloth(hexc("#2C2733"), 473, 0.14), grow=0.12), Box("leg", -2.3, 4.6, -2.2, 4.5, 4.5, 4.5, hide(10, 0.98)), Box("leg", -1.5, 4.2, -3, 3, 2, 1, bone, rot=(-8, 0, 0)),
        *(Box("leg", x, 4.9, -2.5, 1.5, 1.5, 0.5, cloth(hexc("#2C2733"), 474, 0.1), rot=(0, 0, r)) for x, r in ((-2.6, 8), (0.8, -8))),
        Box("leg", -2.6, 8.8, -2.9, 5, 3, 5.5, hide(11, 0.94)), *(Box("leg", -2.5 + i * 1.7, 10.9, -4.1, 1.5, 1, 1.5, bone) for i in range(3)),
    ]
    crest = [*pair("head", -5.4, -7.4, -0.6, 2, 3.5, 1, hide(12, 1.15), rot=(0, 24, 18)), *(Box("head", -0.75, -9.4 + 0.5 * i, -2.8 + 2 * i, 1.5, 2, 1.5, bone, rot=(24, 0, 0)) for i in range(4)),
             Box("head", -4, -6.9, -4.5, 8, 1.5, 1, hide(13, 1.2), rot=(-10, 0, 0))]
    head = [Box("head", -3.5, -8, -3.7, 7, 8, 7, monster), Box("head", -3, -2.4, -4.4, 6, 2.5, 1.5, sewn(hide(14, 1.05), front=[rect(hexc("#1E0E0A"), 0.7, 0.7, 5.3, 1.3), *(rect(BONE, x, 0.4, x + 0.5, 1) for x in (1, 2.1, 3.3, 4.4))])),
            *crest, Box("head", -3, -1, -2.5, 6, 2, 5, hide(15, 0.85))]
    band = Box("head", -4, -7.6, -4, 8, 1.5, 8, cloth(hexc("#3B3226"), 475, 0.1), grow=0.5)
    return torso + arms + legs, head, [band, *(b for b in crest)]


# ---------------------------------------------------------------------------------------------------------------- Killmonger
def killmonger():
    """The suit of the Panther, in gold."""
    kept = dict(g.PAL["black_panther"])
    g.PAL["black_panther"].update(silver="#D9A531", panel="#2A2118", weave="#17140F")
    try:
        slots = g.black_panther()
    finally:
        g.PAL["black_panther"].clear()
        g.PAL["black_panther"].update(kept)
    gold, spot = hexc("#D9A531"), hexc("#8A6419")
    # The spots of a leopard, where the other one has none.
    spots = [Box("body", x, y, -2.95, 1, 1, 0.5, panel(spot, front=[("disc", BLACK, 0.5, 0.5, 0.22)])) for x, y in ((-3.4, 6), (2.4, 6), (-2.2, 7.8), (1.2, 7.8), (-3.4, 9.4), (2.4, 9.4))]
    teeth = [Box("body", -3.9 + i * 1.1, 1.2 + 1.5 * math.sin(math.pi * (i + 0.5) / 7), -3.25, 0.5, 1.5, 0.5, panel(gold), rot=(0, 0, (3 - i) * 7)) for i in range(7)]
    body = [b for slot in ("chest", "legs", "feet") for b in slots[slot]] + spots + teeth
    mask = slots["head"]
    return body, mask, mask


MAKERS = {"crossbones": crossbones, "whiplash": whiplash, "mordo": mordo, "abomination": abomination, "killmonger": killmonger}


def lit(name):
    """What shines by itself of a body that was just drawn: textures/entity/rival/<name>_glow.png."""
    path = g.ASSETS / "textures" / "entity" / "rival" / f"{name}.png"
    art = np.array(Image.open(path).convert("RGBA"))
    shines = np.zeros(art.shape[:2], bool)
    for colour in LIGHTS:
        shines |= (art[..., :3] == np.array(colour[:3])).all(-1)
    # The veins of a suit that holds blows shine a little, all the time.
    veins = (art[..., :3] == np.array(g.VEIN[:3])).all(-1)
    gold = name == "killmonger"
    art[veins] = shade(g.GLOWS_AS[g.VEIN], 0.7) if gold else 0
    if gold:
        shines |= veins | (art[..., 0] > 235) & (art[..., 1] > 200) & (art[..., 2] < 90)
    art[~shines] = 0
    if not shines.any():
        return
    Image.fromarray(art).save(path.with_name(f"{name}_glow.png"), optimize=True)


def main():
    g.GLOWING.update({c: c for c in LIGHTS} if isinstance(g.GLOWING, dict) else LIGHTS)
    (g.ASSETS / "textures" / "entity" / "rival").mkdir(parents=True, exist_ok=True)
    rows = []
    for name, make in MAKERS.items():
        body, head, trophy = make()
        ws.write(name, body + head, lambda boxes: {"all": s.parts_of(boxes)}, "rival")
        lit(name)
        rows.append(s.turned(body + head))
        g.SUITS["trophy_" + name] = lambda make=make: {"head": make()[2]}  # a suit of one piece, with its icon
        sys.argv = [sys.argv[0], "trophy_" + name]
        g.main()
        g.pack(trophy)
        g.paint_boxes("trophy_" + name, trophy)
        rows[-1] = np.concatenate([rows[-1], s.turned(trophy)[:, :rows[-1].shape[1] // 5 * 2]], 1)
    wide = max(r.shape[1] for r in rows)
    Path("build").mkdir(exist_ok=True)
    Image.fromarray(np.concatenate([np.pad(r, ((0, 0), (0, wide - r.shape[1]), (0, 0))) for r in rows])).save("build/rivals.png")


if __name__ == "__main__":
    main()
