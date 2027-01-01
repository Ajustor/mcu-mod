"""The quiver of Hawkeye, worn on the back, and his arrows.

Outputs:
    assets/mcu/suit_models/hawkeye_quiver.json              boxes, all in "quiver"
    assets/mcu/textures/entity/suit/hawkeye_quiver.png
    assets/mcu/textures/entity/hawk_arrow.png               laid out like the game's own arrow
Units are model pixels; the quiver is around the neck, like a chestplate. tools/shield_bodies.py puts it on the man himself too.
Usage: python tools/gen_hawkeye.py      -> build/hawkeye.png too
"""
import json

import numpy as np
from PIL import Image

import gen_suit_models as g
from gen_suit_models import ASSETS, ATLAS_W, Box, hexc, pack, pair, panel, rect, seam, shade
from suit_finish import SCALE

NAME = "hawkeye_quiver"
BLACK, STEEL, PURPLE, STRAP, SHAFT = hexc("#23232B"), hexc("#9AA3B2"), hexc("#7A3FB5"), hexc("#2C2530"), hexc("#3A3D47")
LEANS = (0, 0, 24)


def line(colour, a, b, w=0.1):
    return ("line", colour, *a, *b, w)


def quiver(part="quiver"):
    """A flat case across the back, its mouth over the right shoulder, five arrows in it, and the strap it hangs from."""
    db, light = seam(BLACK), shade(BLACK, 1.9)
    case = panel(BLACK, around=[line(light, (0, 0.2), (4, 0.2), 0.12), line(db, (0, 8.5), (4, 8.5), 0.12)],
                 back=[line(light, (0, 0.2), (4, 0.2), 0.12), rect(PURPLE, 1.5, 1.2, 2.5, 8.2), line(shade(PURPLE, 1.5), (1.5, 1.2), (1.5, 8.2), 0.1), line(db, (0.5, 0.8), (0.5, 9)), line(db, (3.5, 0.8), (3.5, 9)),
                       ("disc", STEEL, 2, 9.1, 0.4)], top=[rect(hexc("#0C0C10"), 0.3, 0.3, 3.7, 1.7)])
    rim = panel(STEEL, around=[line(seam(STEEL), (0, 0.25), (4.5, 0.25), 0.1)], top=[rect(hexc("#0C0C10"), 0.4, 0.4, 4.1, 2.1)])
    strap = panel(STRAP, front=[line(shade(STRAP, 1.9), (0.15, 0), (0.15, 13), 0.08), line(shade(STRAP, 1.9), (1.35, 0), (1.35, 13), 0.08)])
    out = [Box(part, -2, 0.2, 2.45, 4, 10, 2, case, rot=LEANS), Box(part, -0.1, 0.0, 2.2, 4.5, 0.5, 2.5, rim, rot=LEANS)]
    # The rim belongs at the mouth, which the lean carries towards the right shoulder.
    a = np.radians(LEANS[2])
    middle = np.array([0.0, 5.2])

    def along(u, v):
        """From the middle of the case: u across, v up along it."""
        return middle + (u * np.cos(a) + v * np.sin(a), u * np.sin(a) - v * np.cos(a))
    x, y = along(0, 4.9)
    out[1] = Box(part, x - 2.25, y - 0.25, 2.2, 4.5, 0.5, 2.5, rim, rot=LEANS)
    for i, (u, z, v) in enumerate(((-1.3, 2.7, 6.1), (-0.4, 3.4, 6.5), (0.5, 2.7, 6.3), (1.3, 3.4, 5.9))):
        x, y = along(u, v)
        out.append(Box(part, x - 0.25, y - 1.25, z, 0.5, 2.5, 0.5, panel(SHAFT), rot=LEANS))
        x, y = along(u, v + 0.9)
        feather = panel(PURPLE if i % 2 else shade(PURPLE, 1.35), around=[line(shade(PURPLE, 0.6), (0, 0.75), (1, 0.75), 0.1)])
        out.append(Box(part, x - 0.5, y - 0.75, z - 0.25, 1, 1.5, 1, feather, rot=LEANS))
    # Over the right shoulder, across the chest, and under the left arm.
    out += [Box(part, -0.75, -0.9, -2.85, 1.5, 13, 0.5, strap, rot=(0, 0, -36)), Box(part, -4.0, -0.45, -2.6, 1.5, 0.5, 5.5, panel(STRAP)),
            Box(part, 3.9, 9.2, -2.6, 0.5, 1.5, 5.5, panel(STRAP)), Box(part, -0.9, 4.9, -3.2, 2, 1, 0.5, panel(STEEL, front=[rect(STRAP, 0.5, 0.35, 1.5, 0.65)]), rot=(0, 0, -36))]
    return out


def arrow():
    """The game lays its arrow out on 32 x 32: the side on 16 x 5 at the top, the feathers on 5 x 5 under it."""
    art = np.zeros((32, 32, 4), np.uint8)
    art[2, 1:13] = SHAFT
    art[2, 2:12:3] = shade(SHAFT, 1.5)
    for y, x in ((1, 12), (3, 12), (2, 13), (2, 14), (2, 15), (1, 13), (3, 13)):
        art[y, x] = STEEL
    for x in range(1, 5):
        art[0 if x < 3 else 1, x] = art[4 if x < 3 else 3, x] = PURPLE
        art[1, x] = art[3, x] = shade(PURPLE, 1.35)
    for i in range(5):
        art[5 + i, i] = art[5 + i, 4 - i] = PURPLE
    art[7, 2] = SHAFT
    return Image.fromarray(art)


def write(name, boxes):
    height, res = pack(boxes), g.PX * SCALE
    g.paint_boxes(name, boxes)
    art = np.zeros((height * res, ATLAS_W * res, 4), np.uint8)
    for b in boxes:
        for face, area in b.faces().items():
            u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[face]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    Image.fromarray(art).save(ASSETS / "textures" / "entity" / "suit" / f"{name}.png", optimize=True)
    (ASSETS / "suit_models" / f"{name}.json").write_text(json.dumps({"texture_size": [ATLAS_W, height], "slots": {"chest": {"quiver": [b.to_json() for b in boxes]}}}, indent=1) + "\n", encoding="utf-8", newline="\n")
    print(name, len(boxes), "boxes, atlas", ATLAS_W, "x", height)


def main():
    g.PIVOTS["quiver"] = [(0, 0, 1)]
    write(NAME, quiver())
    arrow().save(ASSETS / "textures" / "entity" / "hawk_arrow.png", optimize=True)
    import preview_suits as view
    import shield_bodies
    body, head = shield_bodies.barton()
    g.paint_boxes("clint_barton", body + head)
    points, tint = view.cloud(body + head)
    (g.ROOT / "build").mkdir(exist_ok=True)
    Image.fromarray(np.concatenate([view.view(points, tint, yaw) for yaw in (0, 40, -40, 90, 180, 220)], 1)).save(g.ROOT / "build" / "hawkeye.png")


if __name__ == "__main__":
    main()
