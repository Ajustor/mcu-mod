"""The mechanical arms worn on the back: harness, links, claw. Geometry and texture from one description, like the suits.

Outputs:
    assets/mcu/suit_models/octopus_arms.json              boxes by part, read by client ArmsMesh
    assets/mcu/textures/entity/suit/octopus_arms.png, _emissive.png    the second one is white: the game gives the light its colour
    assets/mcu/models/item/octopus_arms_held.json          only how it is held
Then, from what tools/preview_octopus.py draws of them:
    assets/mcu/textures/item/octopus_arms.png, mechanical_arm.png, arm_harness.png    with --icons

Units are model pixels. Parts of an arm are along +y from their joint, those of the harness around the neck like a chestplate: spine, belt_back and
strap_back from the back of what is worn (z 0), belt_front and strap_front from its front, belt_side from its side, strap_top from its top.
Lengths shared with the game: ArmChain (PITCH, SOCKET_X, SOCKET_Y) and ArmClaw.
Usage: python tools/gen_octopus.py [--icons]
"""
import json
import sys

from gen_placeholder_textures import CLEAR, write_png
from gen_suit_models import ASSETS, ATLAS_W, PX, Box, pack, paint_boxes, panel, seam
from gen_suit_textures import hexc, shade
from suit_finish import SCALE

NAME = "octopus_arms"
TITANIUM, STEEL, JOINT, BRASS = hexc("#4A5058"), hexc("#949CA6"), hexc("#30343A"), hexc("#BE8C3C")
STRAP, STITCH, OFF = hexc("#33302E"), hexc("#5A524A"), hexc("#3A2E1E")
LIT = (255, 255, 255, 255)
PITCH, SOCKET_X, SOCKET_Y = 4.4, 2.75, (2.3, 9.7)


def lines(colour, *ys, half=0.13, long=9):
    return [("line", colour, 0, y, long, y, half) for y in ys]


def round_(part, x, y, z, wide, h, paint, cut=0.5, grow=0.0):
    """A thick round bar along y, out of two prisms: its corners are cut. The second one a hair longer, for the ends of both not to be the same plane.

    paint: the same for both, or what makes it out of the middle of their ends."""
    narrow = wide - 2 * cut
    look = paint if callable(paint) and getattr(paint, "ends", False) else None
    one, two = (look(wide / 2, narrow / 2), look(narrow / 2, wide / 2)) if look else (paint, paint)
    return [Box(part, x - wide / 2, y, z - narrow / 2, wide, h, narrow, one, grow), Box(part, x - narrow / 2, y, z - wide / 2, narrow, h, wide, two, (grow, grow + 0.03, grow))]


def ends(make):
    make.ends = True
    return make


def arm():
    ds, dj = seam(STEEL), shade(JOINT, 0.6)
    ribs = ends(lambda x, z: panel(STEEL, around=[*lines(ds, 0.95, 2.05, half=0.16), *lines(shade(STEEL, 1.25), 0.68, 1.78, half=0.08)], top=[("disc", dj, x, z, 1)], bottom=[("disc", dj, x, z, 1)]))
    bellows = panel(JOINT, around=lines(dj, 0.5, 1.5, 2.5, 3.5, half=0.2))
    brass = panel(BRASS, around=lines(shade(BRASS, 1.3), 0.1, half=0.1))
    link = [Box("link", -1, -0.4, -1, 2, 5, 2, bellows), *round_("link", 0, 0.75, 0, 3, 3, ribs)]
    ring = round_("ring", 0, 3.6, 0, 3.5, 0.5, brass)
    dark = ends(lambda x, z: panel(shade(STEEL, 0.72), around=[*lines(ds, 1.5, half=0.12), ("disc", JOINT, 1.25, 0.8, 0.4)], bottom=[("disc", JOINT, x, z, 1.3)]))
    collar = ends(lambda x, z: panel(BRASS, around=lines(shade(BRASS, 1.3), 0.1, half=0.1), top=[("disc", JOINT, x, z, 1.6)], bottom=[("disc", JOINT, x, z, 1.6)]))
    wrist = [*round_("wrist", 0, -1.4, 0, 3.5, 2.5, dark), *round_("wrist", 0, -1.7, 0, 4, 0.5, collar), Box("wrist", -1, 1, -1, 2, 0.5, 2, panel(JOINT, bottom=[("disc", BRASS, 1, 1, 0.98), ("disc", OFF, 1, 1, 0.75)]))]
    palm = [Box("light", -1, 1.12, -1, 2, 0.5, 2, panel(CLEAR_, bottom=[("disc", LIT, 1, 1, 0.75)]))]
    # Three times the same finger, its joint at the origin; +z is the outside.
    hinge = panel(JOINT, sides=[("disc", STEEL, 0.5, 0.5, 0.32)])
    first = [Box("finger", -0.5, -0.5, -0.5, 1, 1, 1, hinge, grow=0.12), Box("finger", -0.5, 0.3, -0.25, 1, 2.5, 0.5, panel(JOINT)),
             Box("finger", -0.75, 0.4, 0, 1.5, 2, 1, panel(STEEL, back=[("line", ds, 0.75, 0.3, 0.75, 1.7, 0.12)]), grow=-0.05)]
    second = [Box("nail", -0.5, -0.5, -0.5, 1, 1, 1, hinge, grow=0.05), Box("nail", -0.5, 0.2, -0.25, 1, 2, 1, panel(shade(STEEL, 1.08), back=[("line", ds, 0.5, 0.3, 0.5, 2, 0.1)]), grow=-0.05),
              Box("nail", -0.25, 1.9, -0.25, 0.5, 1.5, 0.5, panel(shade(STEEL, 1.2)))]
    return link + ring + wrist + palm + first + second


CLEAR_ = (0, 0, 0, 1)       # none of it is seen, but a hole has no edge to shade


def harness():
    dt, edge, ds = seam(TITANIUM), shade(TITANIUM, 1.35), seam(STEEL)
    boxes = [Box("spine", -1.5, 0.25, 0, 3, 11.5, 1, panel(TITANIUM, back=[("line", dt, 0.25, 0, 0.25, 11.5, 0.12), ("line", dt, 2.75, 0, 2.75, 11.5, 0.12)])),
             # Shoulder blades, then the waist.
             Box("spine", -5, 0.5, 0.03, 10, 3.5, 0.5, panel(TITANIUM, back_m=[("poly", dt, [(0, 2.2), (1.5, 3.5), (0, 3.5)]), ("line", edge, 0.2, 2, 1.7, 3.4, 0.1), ("disc", ds, 0.6, 0.7, 0.28)])),
             Box("spine", -4.5, 7.9, 0.03, 9, 3.5, 0.5, panel(TITANIUM, back_m=[("poly", dt, [(0, 0), (1.3, 0), (0, 1.2)]), ("line", edge, 0.1, 1.2, 1.4, 0.1, 0.1), ("disc", ds, 0.6, 2.8, 0.28)]))]
    # Vertebrae, wider towards the middle.
    for i, wide in enumerate((2, 2.5, 2.5, 2.5, 2)):
        boxes.append(Box("spine", -wide / 2, 4.1 + 0.02 * i - (3.4 if i == 0 else 0) + (i - 1) * 1.25 * (i > 0), 0.5, wide, 1, 1, panel(shade(STEEL, 0.8), back=[("line", ds, 0.3, 0.75, wide - 0.3, 0.75, 0.12), ("disc", BRASS, wide / 2, 0.4, 0.2)])))
    for y in SOCKET_Y:
        for side in (-1, 1):
            x = side * SOCKET_X
            # A round housing that looks backwards: the same two prisms, along z.
            face = [("disc", ds, 2, 1.5, 1.42), ("disc", BRASS, 2, 1.5, 1.3), ("disc", JOINT, 2, 1.5, 1.0)]
            tall = [("disc", ds, 1.5, 2, 1.42), ("disc", BRASS, 1.5, 2, 1.3), ("disc", JOINT, 1.5, 2, 1.0)]
            boxes += [Box("spine", x - 2, y - 1.5, 0.4, 4, 3, 1.5, panel(shade(STEEL, 0.86), back=face)), Box("spine", x - 1.5, y - 2, 0.42, 3, 4, 1.5, panel(shade(STEEL, 0.86), back=tall)),
                      Box("spine", x - 1, y - 1, 1.2, 2, 2, 1.5, panel(JOINT), grow=-0.1)]
    plate = lambda w: panel(TITANIUM, front=[("line", dt, 0.15, 0, 0.15, 3, 0.12), ("line", dt, w - 0.15, 0, w - 0.15, 3, 0.12), ("line", edge, 0.5, 0.45, w - 0.5, 0.45, 0.1), ("disc", ds, w / 2, 1.6, 0.3)], back=[("disc", ds, w / 2, 1.6, 0.3)])
    boxes += [Box("belt_front", -1.5, 8.6, -1, 3, 3, 1, panel(shade(STEEL, 0.86), front=[("disc", ds, 1.5, 1.5, 1.3), ("disc", BRASS, 1.5, 1.5, 1.12), ("disc", TITANIUM, 1.5, 1.5, 0.82), ("line", ds, 0.9, 1.5, 2.1, 1.5, 0.14)])),
              *(Box("belt_front", x, 8.85, -0.5, 2.5, 2.5, 0.5, plate(2.5)) for x in (-4.1, 1.6)), Box("belt_front", -4.6, 9.1, -0.3, 9, 2, 0.5, panel(JOINT)),
              Box("belt_back", -4.6, 9.1, -0.2, 9, 2, 0.5, panel(JOINT))]
    side = panel(TITANIUM, right=[("line", dt, 0.15, 0, 0.15, 3, 0.12), ("line", dt, 1.85, 0, 1.85, 3, 0.12), ("line", edge, 0.5, 0.45, 1.5, 0.45, 0.1)], left=[("line", dt, 0.15, 0, 0.15, 3, 0.12), ("line", dt, 1.85, 0, 1.85, 3, 0.12)])
    boxes += [Box("belt_side", 0, 8.85, -2.15, 0.5, 2.5, 2, side), Box("belt_side", 0, 8.85, 0.15, 0.5, 2.5, 2, side), Box("belt_side", -0.2, 9.1, -2.5, 0.5, 2, 5, panel(JOINT))]
    band = [("line", STITCH, 0.2, 0, 0.2, 9, 0.07), ("line", STITCH, 1.3, 0, 1.3, 9, 0.07)]
    boxes += [Box("strap_front", 1.8, 0, -0.5, 1.5, 9, 0.5, panel(STRAP, front=band)), Box("strap_front", 1.55, 4.4, -0.75, 2, 1.5, 0.5, panel(BRASS, front=[rect_(JOINT, 0.4, 0.35, 1.6, 1.15)])),
              Box("strap_top", 1.8, -0.5, -2.5, 1.5, 0.5, 5, panel(STRAP, top=band)), Box("strap_back", 1.8, -0.2, 0, 1.5, 1.5, 0.5, panel(STRAP, back=band))]
    return boxes


def rect_(colour, x0, y0, x1, y1):
    return "poly", colour, [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]


def main():
    boxes = arm() + harness()
    height, res = pack(boxes), PX * SCALE
    paint_boxes(NAME, boxes)
    width, tall = ATLAS_W * res, height * res
    px = [[CLEAR] * width for _ in range(tall)]
    for b in boxes:
        for face, area in b.faces().items():
            u, v = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res)
            for y, row in enumerate(b.tex[face].astype(int).tolist()):
                px[v + y][u:u + len(row)] = [tuple(c) for c in row]
    # What glows is all in one part, whose place on the picture nothing else has.
    lit = set()
    for b in (b for b in boxes if b.part == "light"):
        u, v, w, h = (int(c * res) for c in b.faces()["bottom"])
        lit |= {(b.uv[0] * res + u + x, b.uv[1] * res + v + y) for x in range(w) for y in range(h) if b.tex["bottom"][y, x][:3].min() > 200}
        for face, area in b.faces().items():
            u, v, w, h = (int(c * res) for c in area)
            for y in range(h):
                for x in range(w):
                    px[b.uv[1] * res + v + y][b.uv[0] * res + u + x] = CLEAR
    tex = ASSETS / "textures" / "entity" / "suit"
    write_png(tex / f"{NAME}.png", width, tall, lambda x, y: px[y][x])
    write_png(tex / f"{NAME}_emissive.png", width, tall, lambda x, y: LIT if (x, y) in lit else CLEAR)
    parts = {}
    for b in boxes:
        parts.setdefault(b.part, []).append(b.to_json())
    model = {"texture_size": [ATLAS_W, height], "slots": {"chest": parts}}
    (ASSETS / "suit_models" / f"{NAME}.json").write_text(json.dumps(model, indent=1) + "\n", encoding="utf-8", newline="\n")
    print(NAME, len(boxes), "boxes, atlas", width, "x", tall, {k: len(v) for k, v in parts.items()})


def held():
    """Where the thing is held: what is in the hand is drawn by the client, ArmsItem."""
    def way(rotation, translation, scale):
        return {"rotation": rotation, "translation": translation, "scale": [scale] * 3}
    display = {"thirdperson_righthand": way([0, 90, 0], [0, 1, 2], 0.9), "thirdperson_lefthand": way([0, 90, 0], [0, 1, 2], 0.9),
               "firstperson_righthand": way([0, 145, 8], [1.5, 2.5, -1], 0.58), "firstperson_lefthand": way([0, 145, 8], [1.5, 2.5, -1], 0.58),
               "gui": way([0, 180, 0], [0, 0, 0], 1), "ground": way([0, 0, 0], [0, 3, 0], 0.7), "fixed": way([0, 0, 0], [0, 0, 0], 1), "head": way([0, 0, 0], [0, 12, 0], 1)}
    out = {"textures": {"particle": "mcu:item/arm_harness"}, "display": display}
    (ASSETS / "models" / "item" / f"{NAME}_held.json").write_text(json.dumps(out, indent=1) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
    held()
    if "--icons" in sys.argv:
        import preview_octopus
        preview_octopus.icons()
