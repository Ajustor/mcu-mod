"""The Mark VII pod and its mechanical arms. What it carries is the suit itself, whole: see gen_suit_models.py and PodRig.

All of it is in the space of the torso of the suit standing in the hold, the middle of the pod at z = 0: a hull (back, sides, floor, jets),
two doors that make its front, each around its hinge, and a cap. An arm is two bones, their joints and a claw, all along y.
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

WIDE, BACK, FRONT = 11.0, 9.5, 10.0          # half its width, how deep it is on either side
HINGE = 1.5                  # how far in front of the middle the doors turn, at the full width: PodRig.HINGE
TOP, FLOOR = -9.0, 25.0      # of the hold: PodRig.TOP
LONG = 14                    # one bone: PodRig.BONE


def lined(outside, *seen, light=False):
    """Painted outside; inside, dark padding with ribs, and a line of light up the middle. `seen`: the faces that look out."""
    @fine
    def paint(face, x, y, w, h):
        if face in seen:
            return outside(face, x, y, w, h)
        if face in ("front", "back", "right", "left") and h > 12 and w > 6:
            if light and abs(x - (w - 1) / 2) < 1.1 and 6 < y < h - 7 and y % 34 > 5:
                return LAMP
            return RIB if y % 17 == 8 and 1 < x < w - 2 or x in (1, w - 2) else DARK
        return shade(DARK, 0.8)
    paint.metal = True
    return paint


def padded(outside, inside):
    """An end of the hold: dark padding on that face."""
    @fine
    def paint(face, x, y, w, h):
        return outside(face, x, y, w, h) if face != inside else RIB if y % 12 == 6 or x in (1, w - 2) else DARK
    paint.metal = True
    return paint


def nozzle(plain):
    @fine
    def paint(face, x, y, w, h):
        if face != "bottom":
            return shade(plain, 0.62) if y % 4 == 3 else plain
        r = math.hypot(x - (w - 1) / 2, y - (h - 1) / 2) * 10 / w
        return ARC if r < 2.2 else CYAN if r < 3.8 else shade(TI_DARK, 0.6)
    paint.metal = True
    return paint


TALL = FLOOR - TOP
BANDS = (4.0, 6.0), (24.0, 26.0)      # of gold, from the top


def bands(*more, wide=12):
    """Gold bands around a wall, a seam between them and lines at the height of each other."""
    out = list(more)
    for a, b in BANDS:
        out += [rect(GOLD, 0, a, wide, b), ("line", DG, 0, a, wide, a, 0.14), ("line", DG, 0, b, wide, b, 0.14)]
    return out + [("line", D, 0, y, wide, y, 0.14) for y in (2.0, 9.5, 20.5, 29.5)]


def shutters(x0, x1):
    """What lets the heat out, between the bands."""
    out = []
    for y in (12.0, 15.0, 18.0):
        out += [rect(shade(TI_DARK, 0.7), x0, y - 0.8, x1, y + 0.8), rect(shade(TI, 0.8), x0, y - 0.25, x1, y + 0.1)]
    return out


def half(deep):
    """The right half of the wall, behind (1) or in front (-1): a side, a bevel and half of the flat of it."""
    out, far = ("back", BACK) if deep > 0 else ("front", FRONT)
    boxes, low = [], 0 if deep > 0 else 0.06

    def put(x0, x1, z0, z1, paint):
        # Each a hair lower than the last: their edges are over one another at the corners.
        boxes.append(Box("body", x0, TOP, min(z0, z1), x1 - x0, TALL, abs(z1 - z0), paint, grow=(0, -0.02 * len(boxes) - low, 0)))

    turn, flat = far - 4.0, 7.0                 # where the bevel begins, on the side and on the flat
    side = panel(RED, sides=bands(*shutters(1.0, 2.5) if deep < 0 else shutters(3.0, 4.5)))
    wall = panel(RED, **{out: bands(("line", D, 1.0, 0, 1.0, TALL, 0.14), *shutters(2.4, 5.4), ("line", D, 6.6, 0, 6.6, TALL, 0.12))})
    corner = panel(GOLD, **{out: [rect(RED, 1.1, 0, 4.4, TALL), ("line", D, 1.1, 0, 1.1, TALL, 0.12), ("line", D, 4.4, 0, 4.4, TALL, 0.12)]
                                 + [("line", D, 1.1, y, 4.4, y, 0.14) for y in (5.0, 25.0, 15.0)]})
    start = -HINGE if deep > 0 else HINGE       # the back goes on as far as the hinge of the doors
    put(-WIDE, -WIDE + 0.5, start * deep if deep < 0 else start, turn * deep, lined(side, "right"))
    put(-flat, 0, (far - 0.5) * deep, far * deep, lined(wall if deep > 0 else flip(wall), out, light=deep > 0))
    ax, az, bx, bz = -WIDE + 0.25, turn, -flat, far - 0.25
    angle, long = math.degrees(math.atan2(bz - az, bx - ax)), round((math.hypot(bx - ax, bz - az) + 0.3) * 2) / 2
    boxes.append(Box("body", (ax + bx) / 2 - long / 2, TOP, deep * (az + bz) / 2 - 0.25, long, TALL, 0.5, lined(corner, out, light=True), grow=(0, -0.04 - low, 0), rot=(0, -angle * deep, 0)))
    return boxes


def disc(y0, y1, wide, back, front, paint):
    """A step of an end: an octagon out of three boxes, which do not share a face."""
    out = []
    for i, (w, d) in enumerate(((1.0, 0.55), (0.82, 0.82), (0.6, 1.0))):
        w, near, far = (round(v * 2) / 2 for v in (wide * w, front * d, back * d))
        out.append(Box("body", -w, y0, -near, 2 * w, y1 - y0, near + far, paint, grow=(-0.05 * i, -0.05 * i, -0.05 * i)))
    return out


def relief():
    """What one sees under the cap once it is up: a plate, and lines of light like those of the hold."""
    plate = panel(TI_DARK, bottom=[("line", shade(TI_DARK, 0.5), 0, 0.5, 24, 0.5, 0.2)])

    @fine
    def light(face, x, y, w, h):
        return LAMP if face == "bottom" and 1 < y < h - 2 else RIB
    light.metal = True
    rib = panel(TI)
    out = [Box("body", -6, TOP - 0.4, -5.5, 12, 0.5, 9.5, plate)]
    out += [Box("body", -0.5, TOP - 0.35, -4, 1, 0.5, 7, light)] + [Box("body", x, TOP - 0.35, -3, 1, 0.5, 5, light) for x in (-4.5, 3.5)]
    return out + [Box("body", x, TOP - 0.3, -4.5, 0.5, 0.5, 8, rib) for x in (-2.75, 2.25)]


def ends():
    red = panel(RED, around=[("line", D, 0, 0.2, 24, 0.2, 0.16)])
    trim = panel(GOLD, around=[("line", DG, 0, 0.14, 24, 0.14, 0.14), ("line", DG, 0, 0.86, 24, 0.86, 0.14)])
    dark = panel(TI_DARK, around=[("line", shade(TI_DARK, 0.5), 0, 0.5, 24, 0.5, 0.14)])
    cap = disc(TOP - 1, TOP, 10.5, 9.0, 9.5, padded(trim, "bottom")) + disc(TOP - 2.5, TOP - 1, 9.0, 7.5, 8.0, red) + disc(TOP - 3.5, TOP - 2.5, 6.5, 5.5, 5.5, red) + disc(TOP - 4, TOP - 3.5, 4.0, 3.5, 3.5, trim)
    floor = disc(FLOOR, FLOOR + 1, 10.5, 9.0, 9.5, padded(trim, "top")) + disc(FLOOR + 1, FLOOR + 2.5, 9.0, 7.5, 8.0, red) + disc(FLOOR + 2.5, FLOOR + 3, 7.5, 6.5, 6.5, dark)
    floor += [Box("body", x, FLOOR + 3, z, 4, 1.5, 4, nozzle(TI)) for x in (-5.5, 1.5) for z in (-5, 1)]
    return cap + relief(), floor


def mirrored(boxes):
    out = []
    for b in boxes:
        (x, y, z), (w, h, d) = b.pos, b.size
        out.append(Box(b.part, -x - w, y, z, w, h, d, flip(b.paint), b.grow, (b.rot[0], -b.rot[1], -b.rot[2]) if b.rot else None))
    return out


def arm():
    """Along y, from the joint it turns on; the outside of the elbow is behind, towards +z."""
    def cuffs(colour, *at):
        return [("line", shade(colour, 0.5), 0, y, 2, y, 0.14) for y in at]
    rod, thin, steel = panel(STEEL, around=cuffs(STEEL, 1.6, 2.2, 12)), panel(IRON, around=cuffs(IRON, 2, 11.4, 12)), panel(shade(STEEL, 1.2))
    joint = panel(IRON, sides=[("disc", shade(IRON, 0.45), 1.25, 1.25, 1.05), ("disc", GOLD, 1.25, 1.25, 0.75), ("disc", shade(IRON, 0.45), 1.25, 1.25, 0.25)],
                  front=[("line", shade(IRON, 0.5), 0, 1.25, 3, 1.25)], back=[("line", shade(IRON, 0.5), 0, 1.25, 3, 1.25)])
    return {
        "bone": [Box("body", -1, 0, -1, 2, LONG, 2, rod), Box("body", -0.5, 2.5, 1, 1, 8.5, 0.5, steel)],
        "fore": [Box("body", -0.75, 0, -0.75, 1.5, LONG, 1.5, thin), Box("body", -0.25, 1.5, 0.75, 0.5, 7, 0.5, steel)],
        "joint": [Box("body", -1.25, -1.25, -1.25, 2.5, 2.5, 2.5, joint)],
        # What holds the cap up: a tube from the back of the hold, a rod from the cap, one in the other.
        "tube": [Box("body", -0.5, 0, -0.5, 1, 5, 1, rod)],
        "rod": [Box("body", -0.25, 0, -0.25, 0.5, 5.5, 0.5, steel)],
        "rail": [Box("body", x, 0, -0.5, 1, 11, 1, thin) for x in (-2.2, 1.2)] + [Box("body", -2.5, -1.3, -0.7, 5, 1, 1.5, panel(IRON)), Box("body", -1.25, 4.5, -0.25, 2.5, 0.5, 0.5, steel)],
        "claw": [Box("body", -1.5, -0.5, -0.5, 3, 1, 1, panel(IRON)), Box("body", -1.75, -0.25, -1.6, 0.5, 0.5, 1.5, steel), Box("body", 1.25, -0.25, -1.6, 0.5, 0.5, 1.5, steel)],
    }


def around(boxes, x, z):
    """The same boxes, from their hinge."""
    for b in boxes:
        b.pos = (b.pos[0] - x, b.pos[1], b.pos[2] - z)
    return boxes


def groups():
    cap, floor = ends()
    back, door = half(1), half(-1)
    return {"hull": back + mirrored(back) + floor, "right_door": around(door, -WIDE, -HINGE), "left_door": around(mirrored(half(-1)), WIDE, -HINGE), "cap": cap, **arm()}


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
