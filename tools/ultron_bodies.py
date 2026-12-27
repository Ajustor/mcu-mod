"""The bodies of Ultron, made like the suits (gen_suit_models.py): plates over a dark frame full of cables, red light in the gaps.

One description, four looks: his first body, the one of vibranium (same boxes, other metal), the sentinels and the strikers.
Outputs: suit_models/ultron_<shape>.json (slot "all") and textures/entity/ultron/<look>.png with <look>_glow.png.
Usage: python tools/ultron_bodies.py            -> build/ultron.png too, all of them from four sides
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
from gen_suit_models import Box, hexc, pair, panel, rect, seam, shade  # noqa: E402
from suit_finish import fine  # noqa: E402

RED = hexc("#FF3A2C")
OUT = g.ASSETS / "textures" / "entity" / "ultron"
#            plates    lower plates  frame     cables
LOOKS = {
    "ultron": ("master", "#858F9A", "#4E565F", "#181B20", "#414852"),
    "ultron_vibranium": ("master", "#B4BFD2", "#6A7092", "#1C1B29", "#50547A"),
    "ultron_sentinel": ("sentinel", "#6F777B", "#454B4F", "#1A1D20", "#43484B"),
    "ultron_striker": ("striker", "#565D68", "#3C424C", "#17191D", "#6B4A3C"),
}


def lines(colour, *points, width=0.12):
    """A broken line."""
    return [("line", colour, *a, *b, width) for a, b in zip(points, points[1:])]


def cables(dark, wire, *lamps, step=1.0):
    """The frame: upright cables, some of them lit; `lamps` are drawn on the front, in units, mirrored."""
    spots = g.drawings({"front_m": list(lamps)})
    pale = shade(wire, 1.35)

    @fine
    def paint(face, x, y, w, h):
        c = spots(face, x, y, w, h)
        if c is not g.BARE:
            return c
        if face in ("top", "bottom"):
            return dark
        at = int(min(x, w - 1 - x) % (4 * step))
        if y % 10 == 9:
            return dark
        return dark if at == 0 else wire if at in (1, 3) else pale
    paint.metal = True
    return paint


def face(metal, low, dark, master, striker):
    """28 x 30: a smooth brow coming down in a point between slanted eyes, hollow cheeks, a square muzzle."""
    line = seam(metal)

    @fine
    def paint(side, x, y, w, h):
        if side != "front":
            return shade(metal, 0.8)
        m, eye = abs(x - 13.5), 0
        lid = 11.8 + (8.5 - m) * 0.30                      # higher outside: he frowns
        if 2.2 < m < 10.5 and lid <= y < lid + (2.5 if master else 2.0) - max(0, m - 8) * 0.6:
            return RED
        if 1.6 < m < 11.5 and lid - 1.2 <= y < lid + 3.6:
            return dark
        if y < lid:                                        # brow, with the lines that run back over the skull
            if abs(m - 1.6 - (12 - y) * 0.22) < 0.55 or abs(m - 6.5 - (12 - y) * 0.30) < 0.5 and y < 9:
                return line
            return shade(metal, 1.16 if y > lid - 3.2 else 1.0)
        if m < 5 - max(0, 19 - y) * 0.42:                  # nose, then the muzzle
            return line if abs(m - (4.6 - max(0, 19 - y) * 0.42)) < 0.55 else shade(metal, 1.08)
        if y > 17 and m > 6 + max(0, 21 - y) * 0.8 and m < 12 - max(0, y - 22) * 0.5:
            return shade(low, 0.8) if (y + int(m) // 3) % 4 else dark      # the hollow of the cheek
        if m > 13.2 - max(0, y - 19) * 0.45:
            return dark
        return metal
    paint.metal = True
    return paint


def body(shape, metal, low, dark, wire):
    metal, low, dark, wire = (hexc(c) for c in (metal, low, dark, wire))
    master, striker = shape == "master", shape == "striker"
    d, dl = seam(metal), seam(low)
    p, q = panel(metal), panel(low)
    frame = cables(dark, wire)

    # ---------------------------------------------------------------- head
    skull = panel(metal, top=[s for x in (1.4, 2.6, 4.9, 6.1) for s in lines(d, (x, 0), (x, 7), width=0.13)],
                  sides=lines(d, (0, 2.2), (3.4, 1.7), (7, 3)) + [("poly", dark, [(1.6, 3.2), (5, 3.2), (5.6, 5.4), (4, 7.2), (2, 7.2)]), ("disc", low, 3.6, 4.6, 1.2), ("disc", dark, 3.6, 4.6, 0.75), ("disc", low, 3.6, 4.6, 0.35)],
                  back_m=lines(d, (1.4, 0), (1.9, 4.2), (3.5, 5)) + [rect(dark, 1.7, 5, 3.5, 8)] + [("line", wire, x, 5, x, 8, 0.18) for x in (2.2, 3)])
    head = [
        Box("head", -3.5, -7.5, -3.5, 7, 7.5, 7, skull, grow=(0.1, 0.1, 0.15)),
        Box("head", -3.5, -7.9, -4.2, 7, 7.5, 1, face(metal, low, dark, master, striker)),
        Box("head", -3, -8.3, -3.3, 6, 1, 6.5, panel(metal, top=[s for x in (0.9, 2.1, 3.9, 5.1) for s in lines(d, (x, 0), (x, 6.5), width=0.13)], front_m=lines(d, (0.9, 0), (0.9, 1)) + lines(d, (2.1, 0), (2.1, 1)))),
        # Muzzle: a block with a slot for a mouth, a screw on the chin.
        Box("head", -1, -3.6, -4.8, 2, 2, 1, panel(metal)),
        Box("head", -1.5, -1.5, -5.0, 3, 2, 1.5, panel(shade(metal, 1.05), front=[rect(dark, 0, 0, 3, 0.35), ("disc", d, 1.5, 1.25, 0.4), ("disc", low, 1.5, 1.25, 0.22)], front_m=lines(d, (0.6, 0.3), (0.6, 2)))),
        Box("head", -2.5, -1, -3.4, 5, 1.5, 4, q),
    ]
    head += pair("head", -3.8, -4.0, -4.4, 1, 3, 2, panel(metal, sides=lines(d, (0, 1.2), (2, 1.8))), rot=(0, 0, -8))      # cheekbones
    head += pair("head", -3.1, -1.6, -4.4, 1.5, 1.5, 2, q, rot=(0, 0, -22))
    # The loops at his temples.
    if not striker:
        loop = panel(metal, around=lines(d, (0, 0.5), (4, 0.5), width=0.08))
        head += pair("head", -4.5, -3.0, -1.4, 1, 1, 2.5, loop, rot=(-20, 0, 0)) + pair("head", -4.8, -5.6, 0.7, 0.5, 3, 1, loop, rot=(-12, 0, 0))
        if master:
            head += pair("head", -4.5, -6.3, -0.6, 0.5, 1, 2.5, loop, rot=(-30, 6, 0))
    else:
        fin = panel(low, around=lines(dl, (0, 0.5), (6, 0.5), width=0.08))
        head += pair("head", -4.4, -5.6, -1, 0.5, 1.5, 6, fin, rot=(24, -8, 0)) + pair("head", -4.2, -3.4, -0.5, 0.5, 1, 4.5, fin, rot=(10, -10, 0))

    # ---------------------------------------------------------------- torso
    torso = [
        Box("body", -3.5, 0, -1.75, 7, 6.5, 3.5, cables(dark, wire, rect(RED, 0.2, 3.4, 0.7, 5), rect(RED, 0.9, 0.2, 1.6, 0.5))),
        Box("body", -2.5, 6, -1.5, 5, 5, 3, cables(dark, wire, rect(RED, 0.9, 0.6, 1.2, 2), step=0.75)),
        # The column that goes down the middle.
        Box("body", -1, 0.9, -3.05, 2, 4.5, 1, panel(low, front=[rect(dark, 0.8, 0, 1.2, 4.5), rect(RED, 0.85, 1.2, 1.15, 2.6)] + [s for y in (0.9, 3, 3.8) for s in lines(dl, (0, y), (2, y))])),
        Box("body", -1.5, 5.2, -2.6, 3, 1.5, 1, panel(low, front=[rect(dark, 0.6, 0.5, 2.4, 0.9)])),
        Box("body", -1, 6.5, -2.3, 2, 3, 1, panel(low, front=[s for y in (0.7, 1.5, 2.3) for s in lines(dl, (0, y), (2, y))] + [rect(dark, 0.8, 0, 1.2, 3)])),
        Box("body", -0.5, 0.2, 1.9, 1, 10, 0.5, panel(low, back=[("line", dl, 0, y + 0.5, 1, y + 0.5, 0.12) for y in range(10)])),
        # Belt.
        Box("body", -3.5, 9.6, -2.1, 7, 1.5, 4, panel(metal, around=lines(d, (0, 0.4), (7, 0.4), width=0.09), front_m=lines(d, (1.5, 0), (1.9, 1.5)))),
        Box("body", -1.5, 9.3, -2.7, 3, 2, 1, panel(low, front=[("poly", dark, [(0.6, 0.4), (2.4, 0.4), (2, 1.2), (1, 1.2)])] + lines(dl, (0, 1.6), (3, 1.6)))),
        Box("body", -1, 10.9, -2.2, 2, 2, 4, q), Box("body", -3, 10.8, -1.25, 6, 1.5, 2.5, frame),
    ]
    breast = panel(metal, front=[("poly", low, [(0, 0), (1.3, 0), (0.5, 1.6), (0, 1.8)])] + lines(d, (2.5, 0), (1.5, 2.6), (2.6, 4.9)) + lines(d, (1.5, 2.6), (0, 3.4))
                   + [("poly", dark, [(3.0, 2.8), (4, 2.5), (4, 4.6), (3.4, 4.2)])], sides=lines(d, (0, 2.4), (2, 2.4)))
    torso += pair("body", -4.4, 0.6, -3.3, 4, 5, 2, breast, rot=(5, 9, 5))
    torso += pair("body", -3.9, 4.8, -2.7, 2.5, 1, 1.5, panel(low, front=lines(dl, (0, 0.5), (2.5, 0.5))), rot=(0, 8, 24))
    torso += pair("body", -4.1, -0.5, -2.3, 3, 1, 4.5, panel(metal, top=lines(d, (1.5, 0), (1.5, 4.5)), front=lines(d, (0, 0.5), (3, 0.5))), rot=(0, 0, -13))
    torso += pair("body", -1.9, -1.4, -2.6, 0.5, 2.5, 0.5, p, rot=(-18, 0, 12))                         # rods of the neck
    torso += pair("body", -4.4, 4.2, -1.6, 1, 4, 3.5, panel(metal, right=[("poly", dark, [(0.8, 0.8), (2.7, 0.8), (2.3, 3), (1.2, 3)]), rect(RED, 1.6, 1.2, 1.9, 2.4)], front=lines(d, (0.5, 0), (0.5, 4))), rot=(0, 0, -15))
    torso += pair("body", -3.0, 7.2, -2.0, 1, 3, 4, panel(low, sides=lines(dl, (1.3, 0), (1.3, 3)) + lines(dl, (2.7, 0), (2.7, 3))), rot=(0, 0, -5))
    torso += pair("body", -4.2, 0.4, 1.3, 3.5, 5, 1.5, panel(metal, back=lines(d, (0.8, 0), (1.4, 2.6), (0.6, 5)) + lines(d, (1.4, 2.6), (3.5, 3.4)) + [("poly", dark, [(2, 0.5), (3, 0.5), (3, 2.3), (2.3, 2)]), rect(RED, 2.5, 0.8, 2.75, 1.7)]), rot=(4, 0, 4))
    torso += pair("body", -3.4, 5.2, 1.2, 2.5, 3, 1, panel(low, back=lines(dl, (0, 1), (2.5, 1.5)) + lines(dl, (0, 2), (2.5, 2.4))), rot=(-6, 0, -8))

    # ---------------------------------------------------------------- arms
    arcs = lambda c: lines(c, (0, 1.1), (5, 1.1)) + lines(c, (0, 1.9), (5, 1.9))
    if shape == "sentinel":
        arms = [Box("arm", -3.4, -2.3, -2.25, 4, 3, 4.5, panel(metal, around=arcs(d)[1:]), rot=(0, 0, -9))]
    else:
        arms = [Box("arm", -4, -2.6, -2.5, 4.5, 3, 5, panel(metal, around=arcs(d)), rot=(0, 0, -10)),
                Box("arm", -3.6, -3.4, -2, 3.5, 1.5, 4, panel(metal, top=lines(d, (0, 1.3), (3.5, 1.3)) + lines(d, (0, 2.7), (3.5, 2.7)), around=lines(d, (0, 0.8), (5, 0.8))), rot=(0, 0, -10)),
                Box("arm", -4.4, 0, -1.75, 1, 1.5, 3.5, panel(low, right=lines(dl, (0, 0.7), (3.5, 0.7))), rot=(0, 0, -6))]
    arms += [
        Box("arm", -2.5, -1, -1.5, 3, 12, 3, frame),
        Box("arm", -0.9, -1, -2.6, 1.5, 1.5, 1, panel(low, front=[("disc", dark, 0.75, 0.75, 0.6), ("disc", RED, 0.75, 0.75, 0.3)])),
        # Upper arm: a loop of metal around a hole.
        Box("arm", -3.3, 0.9, -1.75, 1, 3.5, 3.5, panel(metal, right=[("poly", dark, [(1, 0.7), (2.5, 0.7), (2.8, 2), (2.2, 3), (1.3, 3), (0.7, 2)]), ("line", wire, 1.4, 1, 1.4, 2.8, 0.15), ("line", wire, 2.1, 1, 2.1, 2.8, 0.15)])),
        Box("arm", -2.3, 1.2, -2, 2.5, 2.5, 1, panel(low, front=lines(dl, (0.7, 0), (0.7, 2.5)) + lines(dl, (1.8, 0), (1.8, 2.5)))),
        Box("arm", -2.3, 1.2, 1, 2.5, 2.5, 1, panel(low, back=lines(dl, (1.2, 0), (1.2, 2.5)))),
        # Forearm, wider at the elbow.
        Box("arm", -3, 4.5, -2, 4, 1.5, 4, panel(metal, right=[("disc", dark, 2, 0.75, 0.65), ("disc", low, 2, 0.75, 0.38)], front=[rect(dark, 1.2, 0.4, 2.8, 1)])),
        Box("arm", -2.75, 6, -1.75, 3.5, 2.5, 3.5, panel(metal, front=[("poly", dark, [(1.1, 0), (2.4, 0), (2, 2.1), (1.5, 2.1)]), rect(RED, 1.6, 0.2, 1.9, 1.3)], right=lines(d, (0.8, 0), (1.1, 2.5)) + lines(d, (2.7, 0), (2.4, 2.5)), back=lines(d, (1.75, 0), (1.75, 2.5)))),
        Box("arm", -3.4, 5.4, -1, 0.5, 3.5, 2, panel(low, right=lines(dl, (1, 0.4), (1, 3.1)))),
        # Hand: the lamp in the palm, and fingers.
        Box("arm", -2.5, 8.3, -1.5, 3, 1.5, 3, panel(low, bottom=[("disc", dark, 1.5, 1.5, 1.2), ("disc", RED, 1.5, 1.5, 0.8)], around=lines(dl, (0, 0.5), (3, 0.5)))),
    ]
    claw = panel(shade(metal, 1.25) if striker else metal, around=lines(d, (0, 1), (1, 1)))
    long = 3.5 if striker else 2
    for i in range(4 if not striker else 3):
        z = -1.65 + i * (0.93 if not striker else 1.4)
        arms.append(Box("arm", -2.4, 9.6, z, 0.5, long, 0.5, claw, rot=((1 - i) * (7 if striker else 3), 0, -10)))
    arms.append(Box("arm", 0.0, 9.0, -1.6, 0.5, long - 0.5, 0.5, claw, rot=(-10, 0, 14)))
    if striker:
        blade = panel(shade(metal, 1.25), sides=lines(d, (0, 0.8), (1, 4)))
        arms += [Box("arm", -3.7, 1.6, 1.2, 0.5, 4.5, 1, blade, rot=(-28, 0, 0))]

    # ---------------------------------------------------------------- legs
    slit = [("poly", dark, [(1.2, 0.5), (2.3, 0.5), (2.1, 4.2), (1.5, 4.2)]), ("line", wire, 1.75, 0.6, 1.75, 3, 0.16), rect(RED, 1.6, 3.2, 1.95, 3.8)]
    legs = [
        Box("leg", -1.5, 0, -1.5, 3, 11, 3, frame),
        Box("leg", -1.75, 0.6, -2.3, 3.5, 4.5, 1.5, panel(metal, front=slit + lines(d, (0.6, 0), (0.9, 4.5)) + lines(d, (2.9, 0), (2.6, 4.5)), sides=lines(d, (0, 2), (1.5, 2.4)))),
        Box("leg", -2.4, 0.2, -1.5, 1, 4.5, 3, panel(metal, right=[("poly", low, [(0.6, 0.8), (2.4, 0.8), (2, 3.6), (1, 3.6)])] + lines(d, (0.6, 0.8), (1, 3.6), (2, 3.6), (2.4, 0.8), (0.6, 0.8)))),
        Box("leg", -1.5, 0.8, 1, 3, 4, 1, panel(low, back=lines(dl, (1.5, 0), (1.5, 4)) + lines(dl, (0, 2), (3, 2)))),
        Box("leg", -1.25, 5, -2.5, 2.5, 1.5, 1.5, panel(low, front=[("disc", dark, 1.25, 0.75, 0.6), ("disc", metal, 1.25, 0.75, 0.35)])),
        Box("leg", -2, 6.4, -2.4, 4, 4, 2, panel(metal, front=[("poly", low, [(1.3, 0), (2.7, 0), (2.4, 3.4), (1.6, 3.4)])] + lines(d, (1.3, 0), (1.6, 3.4), (2.4, 3.4), (2.7, 0)), sides=lines(d, (0, 1.4), (2, 0.8)) + lines(d, (0, 2.8), (2, 2.2))), grow=(0.05, 0, 0)),
        Box("leg", -1.75, 6, 0.4, 3.5, 3.5, 1.5, panel(metal, back=[("poly", dark, [(1, 0.7), (2.5, 0.7), (2.1, 2.7), (1.4, 2.7)]), rect(RED, 1.62, 1, 1.88, 2)]), rot=(6, 0, 0)),
        Box("leg", -2.3, 9.4, -0.8, 0.5, 1.5, 1.5, panel(low, right=[("disc", dark, 0.75, 0.75, 0.5)])),
        Box("leg", -1.75, 10.5, -1.4, 3.5, 1.5, 3.5, panel(low, bottom=[("disc", dark, 1.75, 1.75, 1.2), ("disc", RED, 1.75, 1.75, 0.8)], around=lines(dl, (0, 0.9), (3.5, 0.9)))),
        Box("leg", -1.9, 10.4, -3.5, 1.5, 1.5, 2.5, panel(metal, top=lines(d, (0, 1.2), (1.5, 1.2))), rot=(6, 4, 0)),
        Box("leg", 0.4, 10.4, -3.5, 1.5, 1.5, 2.5, panel(metal, top=lines(d, (0, 1.2), (1.5, 1.2))), rot=(6, -4, 0)),
    ]
    if striker:
        spike = panel(shade(metal, 1.15), sides=lines(d, (0, 0.8), (1, 4)))
        torso += pair("body", -2.6, -1.2, 2.6, 0.5, 4.5, 1, spike, rot=(-48, 0, -12)) + pair("body", -3, 2.2, 2.6, 0.5, 3.5, 1, spike, rot=(-56, 0, -16))
    return {"all": head + torso + arms + legs}


def shell(boxes, height, art):
    """A sentinel on its hook, as a block: the very same boxes, its lamps out. Seen from the north it looks at us."""
    tall, small = art.shape[0], 0.94
    out = art.copy()
    out[(art == RED).all(-1)] = hexc("#3A1C1A")
    Image.fromarray(out).save(g.ASSETS / "textures" / "block" / "drone_shell.png", optimize=True)
    elements = []
    for b in boxes:
        size, (uu, vv) = np.array(b.size, float), b.uv
        for px, py, side in g.PIVOTS[b.part]:
            middle = np.array(b.pos, float) + size / 2
            at = np.array([8 - (px + side * middle[0]) * small, 1.6 + (24 - py - middle[1]) * small, 8 + middle[2] * small])
            half = (size / 2 + np.array(b.grow)) * small
            uv = lambda n: [round(v, 4) for v in ((uu + b.faces()[n][0]) * 16 / g.ATLAS_W, (vv + b.faces()[n][1]) * 16 / height,
                                                  (uu + b.faces()[n][0] + b.faces()[n][2]) * 16 / g.ATLAS_W, (vv + b.faces()[n][1] + b.faces()[n][3]) * 16 / height)]
            near, far = ("right", "left") if side > 0 else ("left", "right")
            faces = {}
            for where, name, mx, my in (("north", "front", False, False), ("south", "back", False, False), ("east", near, False, False), ("west", far, False, False), ("up", "top", True, True), ("down", "bottom", True, False)):
                u0, v0, u1, v1 = uv(name)
                if mx != (side < 0):
                    u0, u1 = u1, u0
                if my:
                    v0, v1 = v1, v0
                faces[where] = {"uv": [u0, v0, u1, v1], "texture": "#body"}
            e = {"from": [round(v, 3) for v in at - half], "to": [round(v, 3) for v in at + half], "faces": faces}
            if b.rot:
                rx, ry, rz = b.rot
                e["rotation"] = {"origin": [round(v, 3) for v in at], "x": -rx, "y": -ry * side, "z": rz * side}
            elements.append(e)
    dark = {"uv": [0, 0, 2, 2], "texture": "#hook"}
    elements.append({"from": [7, 31, 7], "to": [9, 32, 9], "faces": {f: dark for f in ("north", "south", "east", "west", "up", "down")}})
    path = g.ASSETS / "models" / "block" / "drone_shell.json"
    path.write_text(json.dumps({"parent": "minecraft:block/block", "textures": {"particle": "mcu:block/ultron_plate", "body": "mcu:block/drone_shell", "hook": "mcu:block/ultron_rust"}, "elements": elements}) + "\n", encoding="utf-8", newline="\n")


def main():
    import preview_suits as view
    g.GLOWING.add(RED)
    OUT.mkdir(parents=True, exist_ok=True)
    rows = []
    for name, (shape, *colours) in LOOKS.items():
        boxes = body(shape, *colours)["all"]
        height = g.pack(boxes)
        g.paint_boxes(name, boxes)
        res = g.PX * g.SCALE
        art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
        for b in boxes:
            for side, area in b.faces().items():
                u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[side]
                art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
        Image.fromarray(art).save(OUT / f"{name}.png", optimize=True)
        Image.fromarray(np.where((art == RED).all(-1)[..., None], art, 0).astype(np.uint8)).save(OUT / f"{name}_glow.png", optimize=True)
        parts = {}
        for b in boxes:
            parts.setdefault(b.part, []).append(b.to_json())
        (g.ASSETS / "suit_models" / f"ultron_{shape}.json").write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "slots": {"all": parts}}, indent=1) + "\n", encoding="utf-8", newline="\n")
        if shape == "sentinel":
            shell(boxes, height, art)
        points, shades = view.cloud(boxes)
        rows.append(np.concatenate([view.view(points, shades, yaw) for yaw in (0, 40, 90, 180)], 1))
        print(name, len(boxes), "boxes, atlas", g.ATLAS_W, "x", height)
    Image.new("RGBA", (64, 64)).save(g.ASSETS / "textures" / "entity" / "synth" / "empty.png")
    out = g.ROOT / "build" / "ultron.png"
    Image.fromarray(np.concatenate([np.concatenate(rows[:2]), np.concatenate(rows[2:])], 1)).save(out)


if __name__ == "__main__":
    main()
