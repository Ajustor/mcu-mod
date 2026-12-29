"""Hull and mechanical arms of the Mark VII pod. What it holds is the suit itself: see gen_suit_models.py and PodRig.

The hull is eight shells around the back of the suit, in the space of its torso: right or left, upper or lower, front or back. Each is
small enough to end up inside the torso once the suit has closed. An arm is two bones, their joints and a claw, all along y.
Outputs: assets/mcu/ship_models/mark7_pod.json, textures/entity/mark7_pod.png and mark7_pod_emissive.png.
Usage: python tools/gen_pod.py
"""
import json
import math

import numpy as np
from PIL import Image

import gen_suit_models as g
from gen_suit_models import ARC, ASSETS, CYAN, PAL, TI, TI_DARK, Box, fine, flip, hexc, panel, rect, seam, shade

RED, GOLD, SILVER = (hexc(PAL["mark7"][c]) for c in ("red", "gold", "silver"))
STEEL, IRON, DARK, RIB, LAMP = (150, 156, 166, 255), (104, 110, 120, 255), (34, 36, 43, 255), (74, 78, 90, 255), CYAN
D, DG = seam(RED), seam(GOLD)

MIDDLE = 1.7                # depth its two halves meet at: PodRig.MIDDLE
WIDE, DEEP = 6.0, 4.9      # half its width, half its depth
LONG = 6.5                  # one bone: PodRig.BONE


def lined(outside, *seen):
    """Painted outside; inside, dark padding with ribs and a thin light. `seen`: the faces that look out."""
    @fine
    def paint(face, x, y, w, h):
        if face in seen:
            return outside(face, x, y, w, h)
        if face in ("front", "back", "right", "left") and h > 12 and w > 6:
            if y % 9 == 4 and 1 < x < w - 2:
                return LAMP if x in (w // 2 - 1, w // 2) else RIB
            return DARK
        return shade(DARK, 0.8)
    paint.metal = True
    return paint


def nozzle(plain):
    @fine
    def paint(face, x, y, w, h):
        if face != "bottom":
            return shade(plain, 0.62) if y % 4 == 3 else plain
        r = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2)
        return ARC if r < 2.2 else CYAN if r < 3.6 else shade(TI_DARK, 0.6)
    paint.metal = True
    return paint


def shell(upper, back):
    """That quarter of the right side."""
    out, boxes, deep = "back" if back else "front", [], 1 if back else -1

    def put(x0, x1, y0, y1, z0, z1, paint, rot=None):
        """z from the middle, outwards."""
        low = MIDDLE + min(z0 * deep, z1 * deep)
        boxes.append(Box("body", x0, y0, low, x1 - x0, y1 - y0, abs(z1 - z0), paint, rot=rot))

    y0, y1 = (0.5, 6.0) if upper else (6.0, 11.5)
    tall = y1 - y0
    # A gold band half way up each half of the hull, and a gold edge along the corners.
    band = (3.0, 4.2) if upper else (1.3, 2.5)
    side = panel(RED, sides=[rect(GOLD, 0, band[0], 9, band[1]), ("line", DG, 0, band[0], 9, band[0], 0.12), ("line", DG, 0, band[1], 9, band[1], 0.12),
                             ("line", D, 0, band[0] - 1.4 if upper else band[1] + 1.4, 9, band[0] - 1.4 if upper else band[1] + 1.4)])
    wall = panel(RED, **{out: [("line", D, 0.9, 0, 0.9, tall, 0.13), rect(shade(TI_DARK, 0.8), 1.3, band[0] + 0.1, 2.9, band[1] - 0.1), rect(shade(TI, 0.8), 1.3, band[0] + 0.45, 2.9, band[0] + 0.65)]})
    corner = panel(GOLD, **{out: [("line", DG, 0.1, 0, 0.1, tall, 0.12), ("line", DG, 3.4, 0, 3.4, tall, 0.12), rect(RED, 0.8, 0, 2.7, tall), ("line", D, 0.8, 0, 0.8, tall, 0.1), ("line", D, 2.7, 0, 2.7, tall, 0.1),
                                ("line", D, 0.8, tall / 2, 2.7, tall / 2)]})
    put(-WIDE, -WIDE + 0.5, y0, y1, 0, 2.5, lined(side, "right"))
    put(-3.5, 0, y0, y1, DEEP - 0.5, DEEP, lined(wall if back else flip(wall), out))
    # The bevel between them.
    ax, az, bx, bz = -WIDE + 0.3, 2.45, -3.45, DEEP - 0.35
    turn = math.degrees(math.atan2(bz - az, bx - ax))
    boxes.append(Box("body", (ax + bx) / 2 - 1.75, y0, MIDDLE + deep * (az + bz) / 2 - 0.25, 3.5, tall, 0.5, lined(corner, out), grow=(0, -0.03, 0), rot=(0, -turn * deep, 0)))
    # Both ends taper off in steps: a quarter of a disc each, out of two boxes.
    red = panel(RED, around=[("line", D, 0, 0.15, 9, 0.15, 0.15)])
    trim = panel(GOLD, around=[("line", DG, 0, 0.1, 9, 0.1, 0.12)])
    if upper:
        steps = [(-0.8, 0.5, 5.4, 4.4, trim), (-2.3, -0.8, 4.6, 3.8, red), (-3.4, -2.3, 3.4, 2.8, red), (-4.0, -3.4, 2.0, 1.7, trim)]
    else:
        steps = [(11.5, 12.8, 5.4, 4.4, trim), (12.8, 14.1, 4.7, 3.9, red), (14.1, 14.8, 3.8, 3.2, panel(TI_DARK))]
    for a, b, wide, far, paint in steps:
        a, b, wide, far = (round(v * 2) / 2 for v in (a, b, wide, far))
        put(-wide, 0, a, b, 0, far * 0.5 // 0.5 * 0.5, paint)
        put(-(wide * 0.6 // 0.5) * 0.5 - 0.5, 0, a, b, 0, far, paint)
        boxes[-1].grow = (-0.06,) * 3                                           # not to fight with the other one
    if not upper:
        put(-3.5, -1.0, 15.0, 16.5, 0.4, 2.9, nozzle(TI))
    return boxes


def mirrored(boxes):
    out = []
    for b in boxes:
        (x, y, z), (w, h, d) = b.pos, b.size
        out.append(Box(b.part, -x - w, y, z, w, h, d, flip(b.paint), b.grow, (b.rot[0], -b.rot[1], -b.rot[2]) if b.rot else None))
    return out


def arm():
    """Along y, from the joint it turns on; the outside of the elbow is behind, towards +z."""
    rod = panel(STEEL, around=[("line", shade(STEEL, 0.5), 0, 0.8, 2, 0.8, 0.12), ("line", shade(STEEL, 0.5), 0, 5.6, 2, 5.6, 0.12)])
    thin, steel = panel(IRON, around=[("line", shade(IRON, 0.5), 0, 1.2, 2, 1.2, 0.12), ("line", shade(IRON, 0.5), 0, 5, 2, 5, 0.12)]), panel(shade(STEEL, 1.2))
    joint = panel(IRON, sides=[("disc", shade(IRON, 0.45), 1, 1, 0.85), ("disc", GOLD, 1, 1, 0.6), ("disc", shade(IRON, 0.45), 1, 1, 0.2)],
                  front=[("line", shade(IRON, 0.5), 0, 1, 2, 1)], back=[("line", shade(IRON, 0.5), 0, 1, 2, 1)])
    return {
        "bone": [Box("body", -0.75, 0, -0.75, 1.5, LONG, 1.5, rod), Box("body", -0.25, 1, 0.8, 0.5, 4.5, 0.5, steel)],
        "fore": [Box("body", -0.5, 0, -0.5, 1, LONG, 1, thin), Box("body", -0.25, 0.8, 0.5, 0.5, 3, 0.5, steel)],
        "joint": [Box("body", -1, -1, -1, 2, 2, 2, joint)],
        "rail": [Box("body", x, 0, -0.5, 1, 11, 1, thin) for x in (-2.2, 1.2)] + [Box("body", -2.5, -1.3, -0.7, 5, 1, 1.5, panel(IRON)), Box("body", -1.25, 4.5, -0.25, 2.5, 0.5, 0.5, steel)],
        "claw": [Box("body", -1.5, -0.5, -0.5, 3, 1, 1, panel(IRON)), Box("body", -1.75, -0.25, -1.6, 0.5, 0.5, 1.5, steel), Box("body", 1.25, -0.25, -1.6, 0.5, 0.5, 1.5, steel)],
    }


def groups():
    all_ = {}
    for upper in (True, False):
        for back in (True, False):
            name, boxes = ("upper_" if upper else "lower_") + ("back" if back else "front"), shell(upper, back)
            all_["right_" + name], all_["left_" + name] = boxes, mirrored(boxes)
    return {**all_, **arm()}


def main():
    model = groups()
    boxes = [b for bs in model.values() for b in bs]
    height = g.pack(boxes)
    g.paint_boxes("mark", boxes)
    res = g.PX * g.SCALE
    art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
    for b in boxes:
        for face, area in b.faces().items():
            u, v = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res)
            tex = b.tex[face]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    glow = np.where(np.any([(art == c).all(-1) for c in (ARC, CYAN)], 0)[..., None], art, 0).astype(np.uint8)
    out = ASSETS / "textures" / "entity"
    Image.fromarray(art).save(out / "mark7_pod.png", optimize=True)
    Image.fromarray(glow).save(out / "mark7_pod_emissive.png", optimize=True)
    path = ASSETS / "ship_models" / "mark7_pod.json"
    path.write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "groups": {n: [b.to_json() for b in bs] for n, bs in model.items()}}, indent=1) + "\n", encoding="utf-8", newline="\n")
    print("pod:", len(boxes), "boxes, atlas", art.shape[1], "x", art.shape[0])


if __name__ == "__main__":
    main()
