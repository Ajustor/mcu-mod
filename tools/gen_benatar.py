"""The Benatar, ship of the Guardians: grey and orange, a bird of prey with its wings swept forward.

Same boxes, painters and light as the suits (gen_suit_models.py), but one unit is an eighth of a block.
The bow is -z, up is -y, the ground is y = 0; the origin is the middle of the entity.
Outputs: assets/mcu/ship_models/benatar.json, textures/entity/benatar.png and benatar_emissive.png.
Usage: python tools/gen_benatar.py            (add --preview for build/benatar.png, without writing the assets)
"""
import json
import sys

import numpy as np
from PIL import Image

import gen_suit_models as g
from gen_suit_models import ARC, ASSETS, CLEAR, CYAN, Box, fine, pair, panel, rect, seam, shade

g.ATLAS_W = 256
GREY, PALE, DARK, ORANGE = (150, 156, 164, 255), (190, 194, 198, 255), (62, 66, 74, 255), (192, 96, 40, 255)
SEAT, INSIDE, AMBER = (92, 62, 44, 255), (50, 53, 60, 255), (255, 186, 84, 255)
GLASS = (170, 215, 230, 34)
g.GLOWING.add(AMBER)
L, LD, LO = seam(GREY), seam(DARK), seam(ORANGE)


def rows(colour, length, step, first=None, width=0.12):
    """Joints of the plates, across a face of that length."""
    at, out = first or step, []
    while at < length:
        out.append(("line", colour, at, -1, at, 99, width))
        at += step
    return out


def across(colour, tall, step, width=0.12):
    return [("line", colour, -1, y * step, 199, y * step, width) for y in range(1, int(tall / step) + 1)]


def glass():
    """Nearly nothing: one looks through it all the time."""
    return fine(lambda face, x, y, w, h: GLASS)


def nozzle():
    base = panel(DARK, around=across(LD, 8, 1.5))

    @fine
    def paint(face, x, y, w, h):
        if face != "back":
            return base(face, x, y, w, h)
        u, v = abs(x - (w - 1) / 2) / (w / 2), abs(y - (h - 1) / 2) / (h / 2)
        d = max(u, v)
        return ARC if d < 0.45 else CYAN if d < 0.72 else DARK
    paint.metal = True
    return paint


def hull():
    skin = panel(GREY, sides=rows(L, 60, 7) + across(L, 20, 4.5), top=rows(L, 60, 5) + across(L, 60, 7), back=across(L, 30, 4))
    flank = panel(GREY, sides=[rect(ORANGE, 0, 2, 99, 4.2), ("line", LO, 0, 4.3, 99, 4.3)] + rows(L, 60, 6.5), top=across(L, 60, 6.5))
    dark = panel(DARK, sides=rows(LD, 60, 4), top=across(LD, 60, 4), front=across(LD, 20, 1.5), back=across(LD, 20, 1.5))
    beak = panel(ORANGE, top_m=[rect(PALE, 5, -1, 20, 99), ("line", LO, 5, -1, 5, 99, 0.2)] + across(LO, 40, 6), sides=[rect(GREY, -1, 3.4, 99, 99), ("line", L, -1, 3.4, 99, 3.4, 0.2)])
    tip = panel(ORANGE, top=[("line", LO, 4.5, -1, 4.5, 99, 0.2)], sides=[rect(DARK, -1, 3, 99, 99)], front=[rect(DARK, -1, 2.5, 99, 99)])
    lit = panel(INSIDE, back=[rect(CYAN, 1, 0.8, 5, 2.6), rect(AMBER, 6, 0.8, 7.5, 1.4), rect(AMBER, 8.5, 0.8, 10, 1.4), rect(CYAN, 6, 1.9, 10, 2.5), rect(CYAN, 11, 0.8, 15, 2.6)],
                top=[rect(AMBER, 2, 1, 2.6, 1.6), rect(CYAN, 4, 1, 4.6, 1.6), rect(AMBER, 13, 1, 13.6, 1.6)])
    floor = panel(GREY, top=[rect(INSIDE, 1, 0, 19, 27)] + rows(shade(INSIDE, 0.7), 20, 4), bottom=[rect(DARK, 0, 0, 99, 99)] + across(LD, 60, 6), sides=rows(L, 60, 6))
    wall = panel(GREY, left=[rect(INSIDE, -1, -1, 99, 99)] + rows(shade(INSIDE, 0.7), 40, 5), right=[rect(ORANGE, 0, 2, 99, 4.2), ("line", LO, 0, 4.3, 99, 4.3)] + rows(L, 60, 6.5))
    back = panel(GREY, front=[rect(INSIDE, -1, -1, 99, 99), rect(shade(INSIDE, 0.6), 8, 3, 14, 12), rect(AMBER, 10, 1.4, 12, 1.9)], sides=[rect(ORANGE, 0, 8, 99, 10.2), ("line", LO, 0, 10.3, 99, 10.3)] + rows(L, 60, 5.5) + across(L, 20, 5),
                 top=rows(L, 40, 5.5) + across(L, 40, 5.5), back=across(L, 30, 3))
    frame, seat = panel(DARK), panel(SEAT, front=[("line", shade(SEAT, 0.6), 0, y, 9, y) for y in (2, 4, 6)])
    out = [
        Box("body", -10, -5.5, -20, 20, 3.5, 48, floor),
        Box("body", -11, -19, 6, 22, 16, 24, back),
        Box("body", -5, -22.5, 7, 10, 4, 25, skin, rot=(-6, 0, 0)),
        Box("body", -2, -24, 9, 4, 3, 20, panel(ORANGE, top=across(LO, 40, 5), sides=rows(LO, 40, 5)), rot=(-7, 0, 0)),
        Box("body", -8.5, -12.5, -36, 17, 8, 17, beak, rot=(7, 0, 0)),
        Box("body", -5, -9.5, -47, 10, 5.5, 13, tip, rot=(13, 0, 0)),
        Box("body", -8, -12, -20, 16, 4, 4, lit, rot=(-12, 0, 0)),
        Box("body", -3.5, -17, 29, 7, 9, 4, nozzle()),
    ]
    out += pair("body", -11.5, -13, -20, 2, 9, 27, wall)
    for z in (-9.5, -0.5):
        out += pair("body", -7, -6.5, z - 2.5, 5, 1.5, 5, panel(SEAT)) + pair("body", -7, -14, z + 2, 5, 8.5, 1.5, seat, rot=(-6, 0, 0))
    # Shoulders: the engines on both sides, their intakes ahead.
    out += pair("body", -20, -16, -3, 9, 10, 32, flank) + pair("body", -19, -15, -7, 7, 8, 5, panel(DARK, front=across(ORANGE, 9, 2, 0.25)))
    out += pair("body", -19, -15, 29, 7, 8, 5, nozzle()) + pair("body", -17.5, -18, 2, 5, 3, 24, dark)
    # What holds the glass.
    out += pair("body", -10.5, -23.5, -13, 1, 1, 20, frame) + pair("body", -10.5, -23.6, -16.4, 1, 12, 1, frame, rot=(-28, 0, 0))
    out += pair("body", -10.4, -23, -2, 1, 11, 1, frame)
    out += [Box("body", -10, -23.6, -13.4, 20, 1, 1, frame), Box("body", -0.5, -23.7, -13, 1, 1, 20, frame), Box("body", -10, -23.6, 3, 20, 1.5, 4, frame)]
    # Wings: out, then forward, like the feathers of a hawk about to strike.
    plate = lambda *tops: panel(GREY, top=rows(L, 60, 6) + across(L, 60, 7) + list(tops), front=[rect(ORANGE, -1, -1, 99, 99)], sides=rows(L, 60, 6), bottom=[rect(shade(GREY, 0.7), -1, -1, 99, 99)] + rows(LD, 60, 6))
    out += pair("body", -42, -13, -2, 25, 3, 22, plate(rect(ORANGE, -1, 16, 99, 19), ("line", LO, -1, 16, 99, 16), ("line", LO, -1, 19, 99, 19)), rot=(0, 14, 5))
    out += pair("body", -54, -14.5, -18, 15, 2.5, 26, plate(rect(ORANGE, 0, -1, 3.5, 99), ("line", LO, 3.5, -1, 3.5, 99)), rot=(0, 4, 8))
    out += pair("body", -57, -15.5, -41, 8, 2, 27, panel(ORANGE, top=across(LO, 40, 6) + [rect(PALE, 5.5, -1, 99, 99), ("line", LO, 5.5, -1, 5.5, 99)]), rot=(0, -16, 8))
    out += pair("body", -50.5, -15.6, -60, 4, 1.5, 21, panel(DARK, top=across(LD, 40, 5)), rot=(0, -26, 8))
    out += pair("body", -34, -14.6, 10, 9, 1.5, 17, panel(ORANGE, top=rows(LO, 20, 3)), rot=(0, 24, 5))
    # Tail.
    out += pair("body", -16, -33, 18, 1.5, 17, 12, panel(GREY, sides=[rect(ORANGE, -1, -1, 99, 4), ("line", LO, -1, 4, 99, 4)] + rows(L, 20, 4)), rot=(-24, 0, -22))
    return out


def gear():
    leg = panel(DARK, around=across(LD, 9, 1))
    foot = panel(GREY)
    return [Box("body", -1, -6, -31, 2, 6, 2, leg), Box("body", -2, -1, -32.5, 4, 1, 5, foot)] + pair("body", -14, -7, 13, 2, 7, 2, leg, rot=(0, 0, 6)) + pair("body", -15.4, -1, 11.5, 4, 1, 5, foot)


def canopy():
    pane = glass()
    return pair("body", -10.2, -22.6, -13, 0.5, 10, 20, pane) + [
        Box("body", -10, -23.3, -13, 20, 0.5, 20, pane), Box("body", -10, -23.6, -16, 20, 12, 0.5, pane, rot=(-28, 0, 0))]


def view(points, colours, yaw, pitch, scale=6, size=(860, 520)):
    import preview_suits as p
    q = p.turn(p.turn(points, (0, yaw, 0)), (pitch, 0, 0))
    x, y = (q[:, 0] * scale + size[0] / 2).astype(int), (q[:, 1] * scale + size[1] * 0.62).astype(int)
    ok = (x >= 0) & (x < size[0]) & (y >= 0) & (y < size[1])
    order = np.argsort(-q[ok, 2], kind="stable")
    img = np.full((size[1], size[0], 3), 122, np.uint8)
    img[y[ok][order], x[ok][order]] = np.clip(colours[ok][order], 0, 255)
    return img


def main():
    groups = {"hull": hull(), "gear": gear(), "glass": canopy()}
    boxes = [b for bs in groups.values() for b in bs]
    height = g.pack(boxes)
    g.paint_boxes("mark", boxes)
    for b in groups["glass"]:
        for face in b.tex:
            b.tex[face][:] = GLASS
    if "--preview" in sys.argv:
        import preview_suits as p
        points, colours = p.cloud(groups["hull"] + groups["gear"])
        views = [view(points, colours, yaw, pitch) for yaw, pitch in ((0, 0), (35, 22), (90, 0), (0, 89), (215, 22), (320, -20))]
        Image.fromarray(np.concatenate([np.concatenate(views[:3], 1), np.concatenate(views[3:], 1)])).save(g.ROOT / "build" / "benatar.png")
        print(len(boxes), "boxes, atlas height", height)
        return
    res = g.PX * g.SCALE
    art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
    for b in boxes:
        for face, area in b.faces().items():
            u, v = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res)
            tex = b.tex[face]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    glow = np.where(np.any([(art == c).all(-1) for c in (ARC, CYAN, AMBER)], 0)[..., None], art, 0).astype(np.uint8)
    out = ASSETS / "textures" / "entity"
    Image.fromarray(art).save(out / "benatar.png", optimize=True)
    Image.fromarray(glow).save(out / "benatar_emissive.png", optimize=True)
    path = ASSETS / "ship_models" / "benatar.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "groups": {n: [b.to_json() for b in bs] for n, bs in groups.items()}}, indent=1) + "\n", encoding="utf-8", newline="\n")
    print("benatar:", len(boxes), "boxes, atlas", art.shape[1], "x", art.shape[0])


if __name__ == "__main__":
    main()
