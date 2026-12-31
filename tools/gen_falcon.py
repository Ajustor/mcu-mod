"""The wings of the Falcon, worn on the back: the pack, its straps, and on each side three segments that fold over one another.

Outputs:
    assets/mcu/suit_models/falcon_wings.json           boxes by part
    assets/mcu/textures/entity/suit/falcon_wings.png, _emissive.png
    the same for redwing: the drone, "body", and "pistol", in a closed right hand
Units are model pixels. The pack is around the neck, like a chestplate. A segment starts at its joint and goes towards -x, the right of whoever wears
it; the left ones are the same in a mirror. INNER and MIDDLE are how long the first two are: the next joint is at their end.
Usage: python tools/gen_falcon.py      -> build/falcon.png too: open, half open and folded
"""
import json

import numpy as np
from PIL import Image

import gen_suit_models as g
from gen_suit_models import ASSETS, ATLAS_W, Box, CYAN, hexc, pack, pair, panel, rect, seam, shade
from suit_finish import SCALE

NAME = "falcon_wings"
GREY, DARK, STEEL, RED, STRAP = hexc("#5C636E"), hexc("#2B2F36"), hexc("#A3ABB6"), hexc("#A3262B"), hexc("#25272C")
INNER, MIDDLE, OUTER = 9, 11, 13
JOINT = (-2.5, 2.5, 4.2)


def line(colour, a, b, w=0.1):
    return ("line", colour, *a, *b, w)


def feather(part, x, wide, top, long, z, tip=False):
    """One blade of the wing, hanging from the spar, a hair in front of the next one."""
    d, light = seam(GREY), shade(GREY, 1.4)
    marks = [line(light, (0.15, 0), (0.15, long), 0.09), line(d, (wide - 0.12, 0), (wide - 0.12, long), 0.1), line(d, (wide * 0.5, 0.6), (wide * 0.5, long - 0.8), 0.07)]
    end = [rect(RED, 0, long - (2.4 if tip else 1.1), wide, long), line(shade(RED, 0.6), (0, long - (2.4 if tip else 1.1)), (wide, long - (2.4 if tip else 1.1)), 0.1)]
    both = marks + end
    return Box(part, x, top, z, wide, long, 0.5, panel(shade(GREY, 0.94 + 0.06 * (round(x) % 2)), front=both, back=both), grow=(-0.02, 0, -0.1))


def segment(part, length, height, lengths, thick):
    """The spar in front, a plate that covers the root of the blades, and the blades."""
    ds, dd = seam(STEEL), seam(DARK)
    spar = panel(STEEL, around=[line(ds, (0, 0.75), (length, 0.75), 0.09), *(t for x in range(2, int(length), 3) for t in [("disc", ds, x, 0.4, 0.2)])], top=[line(ds, (0, thick / 2), (length, thick / 2), 0.08)])
    cover = [line(shade(DARK, 1.7), (0, 0.15), (length, 0.15), 0.09), *(line(dd, (x, 0.3), (x, height), 0.08) for x in range(3, int(length), 3)), line(RED, (0.4, height - 0.5), (length - 0.4, height - 0.5), 0.2)]
    boxes = [Box(part, -length, -1, -thick / 2, length, 1.5, thick, spar), Box(part, -length + 0.25, 0.4, -0.5, length - 0.5, height, 1, panel(DARK, front=cover, back=cover))]
    wide = (length - 0.4) / len(lengths)
    size = np.ceil(wide * 2) / 2
    for i, long in enumerate(lengths):
        boxes.append(feather(part + "_blades", -0.2 - (i + 1) * wide, size, height, long, -0.32 if i % 2 else 0.0, part == "outer"))
    hinge = panel(DARK, front=[("disc", STEEL, 1, 1, 0.8), ("disc", dd, 1, 1, 0.35)], back=[("disc", STEEL, 1, 1, 0.8), ("disc", dd, 1, 1, 0.35)])
    return boxes + [Box(part, -1, -1.2, -1, 2, 2, 2, hinge, grow=(0, 0, 0.05 * thick))]


def wings():
    return segment("inner", INNER, 2, (6, 6.5, 7), 1.5) + segment("middle", MIDDLE, 2, (7, 7.5, 7.5, 7), 1.5) + segment("outer", OUTER, 1.5, (7, 6.5, 5.5, 4.5, 3), 1)


def worn():
    dg, dd, ds = seam(GREY), seam(DARK), seam(STEEL)
    shell = panel(GREY, back=[line(dg, (0, 2.5), (5, 2.5)), line(dg, (0, 6.4), (5, 6.4)), line(RED, (0.6, 0.6), (0.6, 2), 0.2), line(RED, (4.4, 0.6), (4.4, 2), 0.2), rect(DARK, 1.4, 3.2, 3.6, 5.6), line(shade(DARK, 1.8), (1.4, 3.2), (3.6, 3.2), 0.08),
                              *(line(shade(DARK, 1.6), (1.7, y), (3.3, y), 0.09) for y in (3.8, 4.4, 5.0))], sides=[line(dg, (1, 0), (1, 9))])
    engine = panel(DARK, around=[line(STEEL, (0, 0.4), (2.5, 0.4), 0.16), line(dd, (0, 3), (2.5, 3))])
    nozzle = panel(STEEL, around=[line(ds, (0, 0.8), (2.5, 0.8), 0.1)], bottom=[("disc", DARK, 1.25, 1.25, 1.1), ("disc", CYAN, 1.25, 1.25, 0.7)])
    strap = panel(STRAP, front=[line(shade(STRAP, 1.8), (0.15, 0), (0.15, 9), 0.07), line(shade(STRAP, 1.8), (1.35, 0), (1.35, 9), 0.07)], top=[line(shade(STRAP, 1.8), (0.15, 0), (0.15, 5), 0.07), line(shade(STRAP, 1.8), (1.35, 0), (1.35, 5), 0.07)])
    buckle = panel(STEEL, front=[rect(DARK, 0.45, 0.35, 1.55, 0.65)])
    return [
        Box("pack", -3.5, 0.3, 2.1, 7, 9.5, 1, panel(DARK, back=[line(shade(DARK, 1.6), (0.2, 0.2), (6.8, 0.2), 0.08)])), Box("pack", -2.5, 0.6, 2.9, 5, 9, 2, shell), Box("pack", -1.5, 1.6, 4.8, 3, 1.5, 0.5, panel(RED, back=[line(shade(RED, 1.5), (0.2, 0.2), (2.8, 0.2), 0.09)])),
        *pair("pack", -3.6, 1.1, 3, 1.5, 3, 2.5, panel(STEEL, around=[line(ds, (0, 1.5), (2.5, 1.5), 0.1)], back=[("disc", DARK, 0.75, 1.5, 0.55)])),
        *pair("pack", -4, 5, 2.9, 2.5, 4.5, 2.5, engine), *pair("pack", -4, 9.4, 2.9, 2.5, 1.5, 2.5, nozzle, grow=-0.12),
        *pair("pack", -3.3, -0.55, -2.6, 1.5, 0.5, 5.5, strap), *pair("pack", -3.3, -0.3, -2.95, 1.5, 7, 0.5, strap), *pair("pack", -3.55, 3.4, -3.2, 2, 1, 0.5, buckle),
        Box("pack", -4.4, 6.6, -2.95, 9, 1.5, 0.5, panel(STRAP, front=[line(shade(STRAP, 1.8), (0, 0.15), (9, 0.15), 0.07), line(shade(STRAP, 1.8), (0, 1.35), (9, 1.35), 0.07)])),
        Box("pack", -1.5, 6.1, -3.35, 3, 2.5, 1, panel(DARK, front=[("disc", STEEL, 1.5, 1.25, 1.0), ("disc", RED, 1.5, 1.25, 0.72), line(STEEL, (0.95, 1.25), (2.05, 1.25), 0.12)])), *pair("pack", -4.75, 6.6, -2.6, 0.5, 1.5, 5, panel(STRAP)),
    ]


def redwing():
    """The drone: a fuselage with an eye, swept wings, two fins, and a jet; its nose towards -z."""
    dg, dr = seam(GREY), seam(RED)
    hull = panel(GREY, top=[line(dg, (0, 2.5), (2, 2.5)), line(RED, (1, 3), (1, 7.5), 0.28), rect(DARK, 0.5, 0.5, 1.5, 2)], sides=[line(dg, (0, 0.8), (8, 0.8))], front=[("disc", DARK, 1, 0.75, 0.6), ("disc", CYAN, 1, 0.75, 0.32)], back=[("disc", DARK, 1, 0.75, 0.65), ("disc", CYAN, 1, 0.75, 0.42)])
    wing = panel(RED, top=[line(dr, (0, 1), (5, 1)), rect(GREY, 0, 2, 5, 3), line(dr, (2.5, 0), (2.5, 2))], bottom=[line(dr, (0, 1), (5, 1))])
    tip = panel(GREY, top=[rect(RED, 0, 0, 2.5, 0.7)])
    return [Box("body", -1, -0.75, -4, 2, 1.5, 8, hull), Box("body", -0.5, -1.1, -1, 1, 0.5, 4, panel(DARK)), Box("body", -0.5, -0.4, -5, 1, 1, 1, panel(DARK, front=[("disc", CYAN, 0.5, 0.5, 0.3)])),
            *pair("body", -5.8, -0.3, -1.4, 5, 0.5, 3, wing, rot=(0, 24, 0)), *pair("body", -8.0, -0.3, 0.8, 2.5, 0.5, 2, tip, rot=(0, 24, 0)),
            *pair("body", -1.6, -2.2, 2.2, 0.5, 2, 1.5, panel(RED, sides=[line(dr, (0, 0.6), (1.5, 0.6))]), rot=(0, 0, -16))]


def pistol():
    """Short, square, its barrel along the arm and its magazine in front of the fist."""
    dd = seam(DARK)
    body = panel(DARK, around=[line(shade(DARK, 1.7), (0, 1), (1.5, 1), 0.08), line(dd, (0, 3), (1.5, 3)), line(dd, (0, 4.4), (1.5, 4.4))])
    return [Box("pistol", -1.75, 8, -3.6, 1.5, 6, 1.5, body), Box("pistol", -1.5, 14, -3.35, 1, 1.5, 1, panel(STEEL, bottom=[("disc", DARK, 0.5, 0.5, 0.32)])),
            Box("pistol", -1.5, 11.6, -2.2, 1, 1.5, 3, panel(STEEL, around=[line(seam(STEEL), (0, 0.7), (3, 0.7))])), Box("pistol", -1.5, 9, -2.2, 1, 1.5, 2, panel(DARK))]


# Degrees around z of each segment from the one before; how far behind their joint they are, and one behind the other; how much of the blades is out.
POSES = {"open": ((14, -6, -8), 0.0, 0.0, 1.0), "half": ((-28, 52, -40), 0.6, 0.5, 0.6), "folded": ((-86, 175, -177), 1.7, 1.15, 0.0)}
ROOT = {"inner": 2.4, "middle": 2.4, "outer": 1.9}         # where the blades come out from under their cover


def turn(points, degrees):
    a = np.radians(degrees)
    return points @ np.array([[np.cos(a), -np.sin(a), 0], [np.sin(a), np.cos(a), 0], [0, 0, 1]]).T


def placed(view, boxes, pose):
    """Every point of the wings in that pose, both sides."""
    angles, behind, apart, out = POSES[pose]
    points, colours = [], []
    for side in (1, -1):
        at, angle = np.array(JOINT), 0
        for i, (part, long) in enumerate((("inner", INNER), ("middle", MIDDLE), ("outer", OUTER))):
            angle += angles[i]
            for name in (part, part + "_blades"):
                p, c = view.cloud([b for b in boxes if b.part == name])
                if name != part:                            # they slide in, and shorten
                    p = np.where([False, True, False], ROOT[part] - 1.5 * (1 - out) + (p - ROOT[part]) * (0.08 + 0.92 * out), p)
                points.append((turn(p, angle) + at + (0, 0, behind + i * apart)) * (side, 1, 1))
                colours.append(c)
            at = at + turn(np.array([[-long, 0, 0]]), angle)[0]
    return np.concatenate(points), np.concatenate(colours)


def preview(boxes):
    import preview_suits as view
    import shield_bodies
    body, head = shield_bodies.agent()
    wearer = [b for b in body + head[2]]
    g.paint_boxes("shield_agent", wearer)
    view.W, view.H, view.SCALE = 70, 38, 8
    bare, tint = view.cloud(wearer)
    pack_, dye = view.cloud([b for b in boxes if b.part == "pack"])
    rows = []
    for pose in POSES:
        p, c = placed(view, boxes, pose)
        every, all_ = np.concatenate([bare, pack_, p]), np.concatenate([tint, dye, c])
        rows.append(np.concatenate([view.view(every, all_, yaw) for yaw in (20, 90, 180)], 1))
    (g.ROOT / "build").mkdir(exist_ok=True)
    Image.fromarray(np.concatenate(rows)).save(g.ROOT / "build" / "falcon.png")


def write(name, boxes):
    height, res = pack(boxes), g.PX * SCALE
    g.paint_boxes(name, boxes)
    art = np.zeros((height * res, ATLAS_W * res, 4), np.uint8)
    for b in boxes:
        for face, area in b.faces().items():
            u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[face]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    folder = ASSETS / "textures" / "entity" / "suit"
    Image.fromarray(art).save(folder / f"{name}.png", optimize=True)
    Image.fromarray(np.where((art == CYAN).all(-1)[..., None], art, 0).astype(np.uint8)).save(folder / f"{name}_emissive.png", optimize=True)
    parts = {}
    for b in boxes:
        parts.setdefault(b.part, []).append(b.to_json())
    (ASSETS / "suit_models" / f"{name}.json").write_text(json.dumps({"texture_size": [ATLAS_W, height], "slots": {"chest": parts}}, indent=1) + "\n", encoding="utf-8", newline="\n")
    print(name, len(boxes), "boxes, atlas", ATLAS_W, "x", height)


def main():
    g.PIVOTS.update({part: [(0, 0, 1)] for part in ("pack", "body", "pistol", *ROOT, *(f"{name}_blades" for name in ROOT))})
    boxes = worn() + wings()
    write(NAME, boxes)
    write("redwing", redwing() + pistol())
    preview(boxes)


if __name__ == "__main__":
    main()
