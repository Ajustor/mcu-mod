"""The zealots and Kaecilius, made like the suits (gen_suit_models.py): layers of cloth over cloth, a deep hood, a smooth plate where a face would be.

One description, two looks for the zealots: those who fight with blades, and the adepts who throw, in longer cloth and with a
collar of rods. Kaecilius is bare-headed, in ochre over black, the skin split around his eyes, a blade of folded space in each hand.
Outputs: suit_models/<shape>.json (slot "all") and textures/entity/dormammu/<shape>.png with <shape>_glow.png.
Usage: python tools/dormammu_bodies.py            -> build/dormammu.png too, all of them from four sides
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
from gen_suit_models import Box, cloth, hanging, hexc, pair, panel, rect, seam, sewn, shade  # noqa: E402
from suit_finish import fine  # noqa: E402

LAMP = hexc("#FFB347")
SPLIT, FOLD = hexc("#C46BFF"), hexc("#A9F1FF")          # what shines on Kaecilius: the cracks, and the edge of his blades
OUT = g.ASSETS / "textures" / "entity" / "dormammu"
#            hood       mantle     tunic      wraps      metal
LOOKS = {
    "zealot": ("#232C45", "#5C6673", "#39415A", "#8A8172", "#8C6A3C"),
    "zealot_adept": ("#3A2140", "#7C6A74", "#4B3352", "#A39A88", "#A67C3E"),
}


def plate(bone, adept):
    """28 x 32: no face, a smooth plate with one lit slit, and marks like those of a dial."""
    line = shade(bone, 0.55)

    @fine
    def paint(side, x, y, w, h):
        if side != "front":
            return shade(bone, 0.7)
        m = abs(x + 0.5 - w / 2)
        if m < 1.4 and 7 <= y < h - 9:
            return LAMP
        if m < 2.6 and 5.5 <= y < h - 7.5:
            return shade(bone, 0.3)
        if adept and 5.4 < m < 6.4 and 11 <= y < 15:
            return LAMP
        if y in (4, h - 5) and m > 4 or m > 8 and y % 6 == 2:
            return line
        return shade(bone, 1.12 - 0.022 * m - 0.006 * y)
    return paint


def body(hood, mantle, tunic, wrap, metal, adept):
    hood, mantle, tunic, wrap, metal = (hexc(c) for c in (hood, mantle, tunic, wrap, metal))
    k, m, t, w = cloth(hood, 11, 0.08), cloth(mantle, 12, 0.07), cloth(tunic, 13, 0.08), cloth(wrap, 14, 0.05)
    dk, dm, dt, dw, dz = seam(hood), seam(mantle), seam(tunic), seam(wrap), seam(metal)
    hem = shade(mantle, 1.4)
    brass = panel(metal, around=[("line", dz, 0, 0.5, 9, 0.5, 0.1)])
    weight = panel(metal, around=[("line", dz, 0, 0.4, 2, 0.4, 0.1), ("line", dz, 0, 1.2, 2, 1.2, 0.1)])

    # ---------------------------------------------------------------- head: a plate, deep in a hood of overlapping folds
    head = [
        Box("head", -3.5, -7.5, -3.2, 7, 7.5, 6.5, cloth(shade(hood, 0.45), 15)),
        Box("head", -3.5, -7.4, -3.9, 7, 8, 1, plate(hexc("#D8D0BE"), adept)),
        Box("head", -4.5, -9, -4.4, 9, 1.5, 9, sewn(k, top=[("line", dk, 4.5, 0, 4.5, 9, 0.12)], front=[("line", hem, 0, 1.3, 9, 1.3, 0.14)]), rot=(5, 0, 0)),
        Box("head", -4, -8.6, 3.4, 8, 9, 1.5, sewn(k, back=[("line", dk, 4, 0, 4, 9, 0.12), ("line", dk, 1.5, 2, 2.4, 9, 0.1), ("line", dk, 6.5, 2, 5.6, 9, 0.1)]), rot=(-6, 0, 0)),
        Box("head", -2.5, -7.8, 4.6, 5, 5.5, 1.5, k, rot=(-16, 0, 0)),
        Box("head", -1.5, -9.9, -3.6, 3, 1.5, 7, k, rot=(9, 0, 0)),
    ]
    head += pair("head", -5, -8.3, -4.4, 1.5, 9, 8.5, sewn(k, sides=[("line", dk, 2.5, 0, 3.2, 9, 0.12), ("line", dk, 5.5, 0, 5.2, 9, 0.12)], front=[("line", hem, 1.35, 0, 1.35, 9, 0.16)]), rot=(0, 0, 3))
    head += pair("head", -4.6, -9.1, -4.7, 2, 2, 1.5, k, rot=(0, 0, -24))
    if adept:
        head += pair("head", -4.6, -6.5, -4.9, 0.5, 6, 0.5, brass, rot=(0, 0, 6))

    # ---------------------------------------------------------------- torso: tunic, crossed wraps, a mantle longer on one side
    cross = [("line", dt, 0.5, 0, 6.5, 8, 0.12), ("line", dt, 7.5, 0, 1.5, 8, 0.12), ("line", dt, 1.7, 0, 7.6, 8, 0.12)]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(t, front=cross, back=[("line", dt, 4, 0, 4, 12, 0.12)]), grow=0.34),
        Box("body", -4, 0.2, -2.9, 5.5, 6.5, 0.5, sewn(m, front=[("line", hem, 0, 6.2, 5.5, 6.2, 0.16), ("line", dm, 1.6, 0, 2.2, 6, 0.1), ("line", dm, 3.4, 0, 3.6, 6, 0.1)]), rot=(-3, 0, -8)),
        Box("body", -1, 0.4, -2.75, 5, 5, 0.5, sewn(t, front=[("line", dt, 1, 0, 0.4, 5, 0.12), ("line", hem, 4.7, 0, 4.7, 5, 0.1)]), rot=(-2, 0, 7)),
        Box("body", -4.5, 6.8, -2.5, 9, 1, 5, sewn(w, around=[("line", dw, 0, 0.5, 9, 0.5, 0.08)]), rot=(0, 0, 3)),
        Box("body", -4.5, 7.9, -2.5, 9, 1, 5, sewn(w, around=[("line", dw, 0, 0.5, 9, 0.5, 0.08)]), grow=0.06, rot=(0, 0, -2)),
        Box("body", -4.5, 9, -2.5, 9, 1, 5, brass, grow=0.04),
        Box("body", 1.2, 6.2, -3.3, 1.5, 2.5, 0.5, brass),
        # Weights on cords: plumb lines, one longer than the other.
        Box("body", 2.3, 9.6, -3.1, 0.5, 3.5, 0.5, w), Box("body", 2.05, 12.8, -3.35, 1, 2, 1, weight),
        Box("body", 0.6, 9.6, -3.1, 0.5, 2, 0.5, w), Box("body", 0.35, 11.4, -3.35, 1, 1.5, 1, weight),
    ]
    # The mantle: over one shoulder it hangs to the elbow, over the other it stops short.
    torso += [
        Box("body", -5.6, -1, -3, 6, 1.5, 6, sewn(m, top=[("line", dm, x, 0, x, 6, 0.1) for x in (1.5, 3, 4.5)], around=[("line", hem, 0, 1.3, 6, 1.3, 0.14)]), rot=(0, 0, -10)),
        Box("body", 0.4, -0.9, -2.7, 4.5, 1, 5.5, sewn(m, top=[("line", dm, x, 0, x, 5.5, 0.1) for x in (1.5, 3)], around=[("line", hem, 0, 0.8, 5.5, 0.8, 0.12)]), rot=(0, 0, 9)),
        Box("body", -3, -1.4, -2.6, 6, 1.5, 5.5, k),
    ]

    def back(face, x, y):
        if face not in ("front", "back"):
            return shade(mantle, 0.7)
        if y > (15.2 if adept else 9.2):
            return hem
        return shade(mantle, 0.86 + 0.1 * ((int(x * 2) + int(y)) % 3 == 0)) if abs(x % 2 - 1) > 0.12 else dm
    torso += hanging(-4.5, 0.4, 2.3, 1.5, 6, 16 if adept else 10, back, 6, 1.6)

    # ---------------------------------------------------------------- arms: wide sleeve above, bound below, bare hand in wraps
    binding = [("line", dw, 0, y, 4, y + 0.7, 0.12) for y in (5.6, 6.7, 7.8, 8.9, 10)]
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(t, around=[rect(wrap, 0, 5.2, 4, 12), *binding, ("line", dt, 0, 2.2, 4, 1.8, 0.1)]), grow=0.32),
        Box("arm", -3.8, -2.6, -2.5, 4.5, 3, 5, sewn(m, around=[("line", hem, 0, 2.7, 5, 2.7, 0.14), ("line", dm, 2, 0, 2.4, 3, 0.1)]), rot=(0, 0, -7)),
        Box("arm", -3.7, 0.6, -2.6, 5, 4, 5, sewn(t, around=[("line", hem, 0, 3.7, 5, 3.7, 0.16), ("line", dt, 1.5, 0, 1.2, 4, 0.1), ("line", dt, 3.6, 0, 3.9, 4, 0.1)]), grow=(0.1, 0, 0.1), rot=(0, 0, -3)),
        Box("arm", -3.5, 5, -2.5, 5, 0.5, 5, brass), Box("arm", -3.5, 9.2, -2.5, 5, 0.5, 5, brass),
        Box("arm", -3.8, 5.6, -1, 0.5, 3.5, 2, panel(metal, right=[("line", dz, 1, 0.4, 1, 3.1, 0.12)])),
    ]

    # ---------------------------------------------------------------- legs: a skirt of panels, wrapped shins, soft boots
    def panel_of(main, wide, tall):
        c, d = cloth(main, 16, 0.09), seam(main)
        return sewn(c, around=[("line", hem, 0, tall - 0.35, wide, tall - 0.35, 0.16), ("line", d, wide / 2, 0, wide / 2 + 0.3, tall - 0.6, 0.1)])
    long = 10.5 if adept else 7.5
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(cloth(shade(tunic, 0.7), 17), around=[rect(wrap, 0, 6.5, 4, 10), *[("line", dw, 0, y, 4, y + 0.6, 0.12) for y in (7, 8, 9)]]), grow=0.26),
        Box("leg", -2.5, -0.4, -2.95, 4, long, 0.5, panel_of(tunic, 4, long), rot=(-5, 0, 2)),
        Box("leg", -2.4, -0.4, 2.45, 4, long + 0.5, 0.5, panel_of(tunic, 4, long + 0.5), rot=(5, 0, 0)),
        Box("leg", -2.95, -0.4, -2.5, 0.5, long, 5, panel_of(hood, 5, long), rot=(0, 0, 4)),
        Box("leg", -1.6, -0.3, -3.4, 2, long - 2, 0.5, panel_of(mantle, 2, long - 2), rot=(-7, 0, 3)),
        Box("leg", -2, 9.8, -2, 4, 2, 4, cloth(shade(hood, 0.6), 18), grow=(0.4, 0.02, 0.4)),
        Box("leg", -2, 10.6, -3.4, 4, 1.5, 1.5, cloth(shade(hood, 0.7), 19), grow=(0.25, 0, 0)),
        Box("leg", -2.5, 9.6, -2.5, 5, 0.5, 5, brass),
    ]
    if adept:
        for i, turn in enumerate((-34, -12, 12, 34)):                  # a collar of rods, like the hours of a dial
            torso.append(Box("body", -0.25 + (i - 1.5) * 1.7, -5.4 - (1 if i in (1, 2) else 0), 3, 0.5, 6, 0.5, brass, rot=(-10, 0, turn)))
    return {"all": head + torso + arms + legs}


def features(side, x, y, w, h):
    """28 x 32: a lean face, light eyes, cracks full of violet that spread from them."""
    skin, dark, hair = hexc("#D9B79C"), hexc("#3A1F45"), hexc("#8C7B62")
    if side != "front":
        return shade(skin, 0.88) if side != "back" else hair
    a, m = x - 13.5, abs(x - 13.5)
    if y < 4 - (1 if m < 4 else 0) + (2 if m > 11.5 else 0):
        return hair
    eye = 14.5 - 0.10 * (m - 6)
    if 3.4 < m < 9 and abs(y - eye) < 1.3 - (0.5 if m < 4.4 or m > 8 else 0):
        return hexc("#1B1220") if 5.6 < m < 6.8 and abs(y - eye) < 0.8 else SPLIT if 4.8 < m < 7.6 else hexc("#E9E2E4")
    # Cracks: each leaves the socket and forks once.
    for x0, y0, x1, y1 in ((9, 14.5, 13.4, 11.5), (9, 15.5, 12.6, 18.5), (7, 16.5, 8.4, 21.5), (8.4, 21.5, 11.6, 24.5), (4.6, 16.5, 3.6, 20), (6.4, 12.6, 7.4, 8), (7.4, 8, 10.4, 5.5)):
        t = max(0, min(1, ((m - x0) * (x1 - x0) + (y - y0) * (y1 - y0)) / ((x1 - x0) ** 2 + (y1 - y0) ** 2)))
        d = abs(m - x0 - t * (x1 - x0)) + abs(y - y0 - t * (y1 - y0))
        if d < 0.75 * (1.2 - 0.5 * t):
            return SPLIT if a > 0 or t < 0.7 else dark
        if d < 1.7 * (1.1 - 0.5 * t):
            return dark
    if ((m - 6.3) / 4.8) ** 2 + ((y - 15.0) / 3.4) ** 2 < 1:
        return hexc("#7B5468")
    if 2.8 < m < 9.8 and abs(y - 10.6 + (m - 3) * 0.12 - max(0, m - 7.5) * 0.5) < 0.9:
        return shade(hair, 0.7)
    if abs(y - 20.6) < 0.7 and 1.0 < m < 2.6:
        return shade(skin, 0.62)
    if 1.0 < m < 2.0 and 12 < y < 20.6:
        return shade(skin, 0.82 if a > 0 else 1.05)
    if abs(y - 24.6 - 0.05 * m * m * 0.5) < 0.6 and m < 4.4:
        return shade(skin, 0.5)
    if abs(y - 26.2) < 0.8 and m < 2.8:
        return shade(skin, 0.86)
    if 6.4 < m and y > 18 and abs(m - 13 + (y - 18) * 0.55) < 1.4 or m > 13.2 - max(0, y - 25) * 0.9:
        return shade(skin, 0.76)
    if y > 22 + 0.25 * max(0, 7 - m) and (x * 3 + y * 5) % 4 == 0:
        return shade(skin, 0.80)                                         # unshaven
    return shade(skin, 1.03 if y < 10 or m < 1 else 0.97)


features.fine = True


def locks(colour, seed=0):
    """Hair combed back, in strands."""
    @fine
    def paint(face, x, y, w, h):
        lock = (x + int(1.3 * np.sin(y * 0.2 + seed) + 0.5) + seed) // 2
        tone = (0.72, 1.0, 1.16, 0.92, 1.06)[(lock * 7 + seed) % 5]
        return shade(colour, tone * (0.62 if face == "bottom" else 1 - 0.12 * ((y + lock * 5) % 13 < 2)))
    return paint


def folded(face, x, y, w, h):
    """A blade of space folded on itself: facets that do not agree, between two bright edges."""
    a, b = (x, w) if w < h else (y, h)
    along = y if w < h else x
    if b <= 2 or a in (0, b - 1):
        return FOLD
    facet = (along + (a * 2 if (along // 9) % 2 else -a * 2)) // 7
    return shade(hexc("#4E7F9E"), (0.7, 1.35, 0.95, 1.7)[facet % 4])


folded.fine = True


def kaecilius():
    ochre, under, leather, metal = hexc("#93703A"), hexc("#2B2430"), hexc("#4A2F20"), hexc("#A8823F")
    o, u, le = cloth(ochre, 31, 0.08), cloth(under, 32, 0.07), cloth(leather, 33, 0.05)
    do, du, dl, dz = seam(ochre), seam(under), seam(leather), seam(metal)
    hem, hair = shade(ochre, 1.45), hexc("#8C7B62")
    brass = panel(metal, around=[("line", dz, 0, 0.5, 9, 0.5, 0.1)])

    head = [
        Box("head", -3.5, -8, -3.5, 7, 8, 7, features),
        Box("head", -3.75, -8.9, -3.4, 7.5, 1.5, 7.5, locks(hair, 1), rot=(4, 0, 0)),
        Box("head", -3, -9.3, -2.6, 6, 1, 6, locks(hair, 2), rot=(7, 0, 0)),
        Box("head", -3.75, -8.2, 2.9, 7.5, 6.5, 1.5, locks(hair, 3), rot=(-4, 0, 0)),
        Box("head", -1.25, -6.6, 4, 2.5, 2.5, 1.5, locks(hair, 4)), Box("head", -1.25, -5.9, 4.9, 2.5, 0.5, 1, brass),
        Box("head", -1, -5.2, 4.7, 2, 5.5, 1, locks(hair, 5), rot=(10, 0, 0)),
        Box("head", -0.6, -4.8, -4.1, 1, 2, 1, features_nose(), rot=(-10, 0, 0)),
    ]
    head += pair("head", -4, -8.2, -2.4, 1, 4.5, 5.5, locks(hair, 6), rot=(0, 0, 3))
    head += pair("head", -4, -4.8, -0.6, 0.5, 2, 1.5, cloth(hexc("#D9B79C"), 34, 0.03))

    # ---- body: black tunic, an ochre coat that crosses over it, a stiff collar, a wide belt
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(u, front=[("line", du, 4, 0, 4, 12, 0.12)]), grow=0.3),
        Box("body", -4.3, 0.1, -2.85, 5.5, 8, 0.5, sewn(o, front=[("line", hem, 5.2, 0, 1.0, 8, 0.18), ("line", do, 1.4, 0, 0.8, 8, 0.1), ("line", do, 3.1, 0, 2.0, 5, 0.1)]), rot=(-2, 0, -7)),
        Box("body", -0.9, 0.1, -2.7, 5, 8, 0.5, sewn(o, front=[("line", hem, 0.3, 0, 3.6, 8, 0.18), ("line", do, 3.4, 0, 4.2, 8, 0.1)]), rot=(-2, 0, 6)),
        Box("body", -4.4, 0, 2.05, 9, 9, 0.5, sewn(o, back=[("line", do, 4.5, 0, 4.5, 9, 0.12), ("line", do, 2, 0, 2.6, 9, 0.1), ("line", do, 7, 0, 6.4, 9, 0.1), ("line", hem, 0, 0.3, 9, 0.3, 0.14)])),
        Box("body", -4.5, 7.6, -2.6, 9, 2.5, 5, sewn(le, around=[("line", dl, 0, 0.4, 9, 0.4, 0.1), ("line", dl, 0, 2.1, 9, 2.1, 0.1)]), grow=0.05),
        Box("body", -4.6, 8.4, -2.8, 9, 0.5, 5.5, brass), Box("body", -1.25, 7.5, -3.3, 2.5, 2.5, 0.5, panel(metal, front=[("line", dz, 0.4, 1.25, 2.1, 1.25, 0.14), ("line", dz, 1.25, 0.4, 1.25, 2.1, 0.14)])),
        Box("body", -3, -1.7, 1.4, 6, 2.5, 1, sewn(o, back=[("line", hem, 0, 0.3, 6, 0.3, 0.16)]), rot=(-12, 0, 0)),
    ]
    torso += pair("body", -3.3, -1.6, -2.2, 1, 2.5, 4.5, sewn(o, around=[("line", hem, 0, 0.3, 5, 0.3, 0.16)]), rot=(0, 0, -14))
    torso += pair("body", -4.9, -0.7, -2.7, 4, 1, 5.5, sewn(o, top=[("line", do, 1.4, 0, 1.4, 5.5, 0.1), ("line", do, 2.7, 0, 2.7, 5.5, 0.1)], around=[("line", hem, 0, 0.7, 5.5, 0.7, 0.14)]), rot=(0, 0, -9))

    def back(face, x, y):
        if face not in ("front", "back"):
            return shade(ochre, 0.6)
        return hem if y > 11.4 else shade(ochre if face == "back" else under, 0.84 + 0.12 * ((int(x * 2) + int(y)) % 3 == 0)) if abs(x % 2.2 - 1.1) > 0.12 else do
    torso += hanging(-4.4, 9.6, 2.3, 1.5, 6, 12, back, 6, 1.6)

    # ---- arms: a loose half sleeve, leather bound with brass, and a blade out of each fist
    bound = [("line", dl, 0, y, 4, y + 0.6, 0.12) for y in (5.4, 6.5, 7.6, 8.7)]
    hand = hexc("#D9B79C")
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(u, around=[rect(leather, 0, 4.8, 4, 9.6), *bound, rect(hand, 0, 9.9, 4, 12)], bottom=[rect(hand, 0, 0, 4, 4)]), grow=0.28),
        Box("arm", -3.7, -2.6, -2.6, 4.5, 2.5, 5, sewn(o, around=[("line", hem, 0, 2.2, 5, 2.2, 0.16), ("line", do, 2.2, 0, 2.5, 2, 0.1)]), rot=(0, 0, -7)),
        Box("arm", -3.7, -0.3, -2.6, 5, 4.5, 5, sewn(o, around=[("line", hem, 0, 4.2, 5, 4.2, 0.18), ("line", do, 1.4, 0, 1.0, 4, 0.1), ("line", do, 3.7, 0, 4.0, 4, 0.1)]), grow=(0.06, 0, 0.06), rot=(0, 0, -3)),
        Box("arm", -3.5, 4.8, -2.5, 5, 0.5, 5, brass), Box("arm", -3.5, 9, -2.5, 5, 0.5, 5, brass),
        Box("arm", -3.75, 5.6, -1, 0.5, 3, 2, panel(metal, right=[("line", dz, 1, 0.4, 1, 2.6, 0.12)])),
        Box("arm", -1.25, 9.2, -9.5, 0.5, 2, 7.5, folded), Box("arm", -1.25, 8.6, -7, 0.5, 1, 4, folded, rot=(8, 0, 0)),
        Box("arm", -1.25, 9.5, -13.4, 0.5, 1.5, 4, folded), Box("arm", -1.25, 9.9, -15.8, 0.5, 0.5, 2.5, folded),
        Box("arm", -1.25, 10.8, -11.5, 0.5, 1, 3, folded, rot=(-12, 0, 0)),
    ]

    def panel_of(main, wide, tall):
        return sewn(cloth(main, 35, 0.09), around=[("line", hem, 0, tall - 0.4, wide, tall - 0.4, 0.18), ("line", seam(main), wide / 2, 0, wide / 2 + 0.3, tall - 0.7, 0.1)])
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(u, around=[("line", du, 0, 6, 4, 6, 0.12)]), grow=0.24),
        Box("leg", -2.6, -0.6, -2.95, 3.5, 9.5, 0.5, panel_of(ochre, 3.5, 9.5), rot=(-5, 0, 3)),
        Box("leg", -2.95, -0.6, -2.5, 0.5, 10, 5, panel_of(ochre, 5, 10), rot=(0, 0, 5)),
        Box("leg", -2.4, -0.4, 2.45, 4, 9, 0.5, panel_of(under, 4, 9), rot=(5, 0, 0)),
        Box("leg", -2, 7.6, -2, 4, 4.5, 4, sewn(le, around=[("line", dl, 0, 1.2, 4, 1.2, 0.12), ("line", dl, 0, 2.6, 4, 2.6, 0.12)]), grow=(0.42, 0, 0.42)),
        Box("leg", -2, 10.6, -3.4, 4, 1.5, 1.5, le, grow=(0.25, 0, 0)), Box("leg", -2.5, 7.4, -2.5, 5, 0.5, 5, brass),
    ]
    return {"all": head + torso + arms + legs}


def features_nose():
    return cloth(shade(hexc("#D9B79C"), 1.02), 36, 0.02)


def main():
    import preview_suits as view
    g.GLOWING.update((LAMP, SPLIT, FOLD))
    OUT.mkdir(parents=True, exist_ok=True)
    rows = []
    bodies = {name: body(*colours, adept=name.endswith("adept")) for name, colours in LOOKS.items()}
    bodies["kaecilius"] = kaecilius()
    for name, parts in bodies.items():
        boxes = parts["all"]
        height = g.pack(boxes)
        g.paint_boxes(name, boxes)
        res = g.PX * g.SCALE
        art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
        for b in boxes:
            for side, area in b.faces().items():
                u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[side]
                art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
        Image.fromarray(art).save(OUT / f"{name}.png", optimize=True)
        Image.fromarray(np.where(np.any([(art == c).all(-1) for c in (LAMP, SPLIT, FOLD)], 0)[..., None], art, 0).astype(np.uint8)).save(OUT / f"{name}_glow.png", optimize=True)
        parts = {}
        for b in boxes:
            parts.setdefault(b.part, []).append(b.to_json())
        (g.ASSETS / "suit_models" / f"{name}.json").write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "slots": {"all": parts}}, indent=1) + "\n", encoding="utf-8", newline="\n")
        points, shades = view.cloud(boxes)
        rows.append(np.concatenate([view.view(points, shades, yaw) for yaw in (0, 40, 90, 180)], 1))
        print(name, len(boxes), "boxes, atlas", g.ATLAS_W, "x", height)
    (g.ROOT / "build").mkdir(exist_ok=True)
    Image.fromarray(np.concatenate(rows)).save(g.ROOT / "build" / "dormammu.png")


if __name__ == "__main__":
    main()
