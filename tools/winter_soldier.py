"""The Winter Soldier, made like the people of S.H.I.E.L.D. (shield_bodies.py): long hair, a mask over the mouth, black leather crossed by straps, and an arm of metal.

The same arm on whoever has his serum: a part of its own, described for the right side and mirrored on the left one.
Outputs: suit_models/winter_soldier.json with textures/entity/hydra/winter_soldier.png, suit_models/winter_arm.json with textures/entity/suit/winter_arm.png
Usage: python tools/winter_soldier.py            -> build/winter.png too: both from five sides
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import shield_bodies as s  # noqa: E402
from gen_suit_models import Box, cloth, hexc, in_star, pair, panel, rect, seam, sewn, shade  # noqa: E402
from hydra_bodies import BLACK, Kit, line, save  # noqa: E402
from suit_finish import fine  # noqa: E402

METAL, STAR = hexc("#8E98A5"), hexc("#B3262C")
HIM = s.Face("#D9B498", "#33231B", "#7FA0B4", "bob")


def segment(tint=1.0, around=(), **faces):
    """A band of overlapping plates: a dark line where one goes under the next."""
    d = seam(METAL)
    return panel(shade(METAL, tint), around=[*line(d, (0, 0.12), (6, 0.12), w=0.12), *around], **faces)


@fine
def shoulder(face, x, y, w, h):
    if face == "right":
        u, v = x - (w - 1) / 2, y - (h - 1) / 2 - 0.4
        if in_star(u, v, 7.6):
            return shade(STAR, 1.15 if u * v > 0 and abs(u) > 1 else 1.0)
        if in_star(u, v, 9.0):
            return shade(STAR, 0.55)
    return PLAIN(face, x, y, w, h)


SMOOTH = panel(METAL, around=line(seam(METAL), (0, 3.4), (5, 3.4)))


def PLAIN(face, x, y, w, h):
    return g.run(SMOOTH, face, x, y, w, h)


def metal_arm(part, grow):
    d = seam(METAL)
    fingers = [t for z in (1, 2, 3) for t in line(d, (z, 9.6), (z, 12), w=0.12)]
    out = [
        Box(part, -3, -2, -2, 4, 12, 4, panel(shade(METAL, 0.72), around=[t for y in range(1, 12) for t in line(d, (0, y), (4, y + 0.25), w=0.13)] + fingers, bottom=[rect(shade(METAL, 0.5), 0, 0, 4, 4)]), grow=grow),
        Box(part, -3.8, -2.7, -2.6, 5, 4, 5, shoulder, rot=(0, 0, -4)),
        Box(part, -3.4, -3.1, -2, 4, 0.5, 4, panel(shade(METAL, 1.12))),
    ]
    # Bands, each a little narrower than the one above, down to the elbow; then the forearm, wider again.
    for i, (y, tint) in enumerate(((1.5, 1.05), (2.5, 0.94), (3.5, 1.05))):
        out.append(Box(part, -3.5, y, -2.5, 5, 1, 5, segment(tint, right=[("disc", d, 0.6, 0.6, 0.18), ("disc", d, 4.4, 0.6, 0.18)]), grow=0.06 - 0.05 * i, rot=(0, 0, 2 if i % 2 else -2)))
    out += [
        Box(part, -2.5, 4.4, 2.0, 3, 1.5, 1, panel(shade(METAL, 0.9), back=[("disc", d, 1.5, 0.75, 0.5)])),
        Box(part, -3.5, 5.2, -2.5, 5, 1.5, 5, segment(1.02), grow=0.12), Box(part, -3.5, 6.6, -2.5, 5, 1.5, 5, segment(0.94), grow=0.06), Box(part, -3.5, 8, -2.5, 5, 1, 5, segment(1.04)),
        Box(part, -3.95, 5.5, -1, 0.5, 3, 2, panel(shade(METAL, 1.15), right=line(d, (1, 0), (1, 3)))),
        Box(part, -3.7, 9.1, -1.5, 0.5, 1, 3, panel(shade(METAL, 1.12), right=[t for z in (0.75, 1.5, 2.25) for t in line(d, (z, 0), (z, 1))])),
    ]
    return out


def soldier(masked=True):
    """Without his mask and the black around his eyes: Bucky Barnes, who has his name back."""
    k = Kit("#24262C", "#15161A", "#2D2A2A", "#8A929C", 311)
    st, steel, ds = k.k, k.steel, seam(k.suit)
    glint = shade(k.suit, 1.9)
    strap = sewn(st, around=line(shade(k.strap, 1.9), (0.12, 0), (0.12, 12), w=0.07) + line(shade(k.strap, 1.9), (0.9, 0), (0.9, 12), w=0.07))
    quilt = [t for y in (1.6, 3.2, 4.8, 6.4, 8) for t in line(ds, (0, y), (8, y + 0.2), w=0.11) + line(glint, (0, y + 0.25), (8, y + 0.45), w=0.06)]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(k.s, front=quilt + [rect(BLACK, 5.1, 0, 5.4, 9.5), *line(steel, (5.25, 0), (5.25, 9.5), w=0.1)], back=quilt, sides=quilt), grow=0.34),
        Box("body", -3.5, 0.6, -2.85, 7, 5, 0.5, sewn(cloth(shade(k.suit, 1.25), 312, 0.05), front=line(ds, (0, 2.6), (7, 2.6)) + line(glint, (0, 0.2), (7, 0.2), w=0.08) + [rect(BLACK, 4.6, 0, 4.9, 5)])),
        *pair("body", -3.6, -1.3, -2.8, 0.5, 2, 5.5, sewn(cloth(shade(k.suit, 1.2), 313, 0.05)), rot=(0, 0, -6)), Box("body", -3.5, -1.3, 2.4, 7, 2, 0.5, cloth(shade(k.suit, 1.2), 314, 0.05), rot=(-6, 0, 0)),
        # Three straps over the chest, one across them, and what holds them.
        *(Box("body", -4.45, y, -3.25, 9, 1, 0.5, sewn(st, front=line(shade(k.strap, 1.9), (0, 0.12), (9, 0.12), w=0.07) + line(shade(k.strap, 1.9), (0, 0.88), (9, 0.88), w=0.07)), rot=(0, 0, t)) for y, t in ((2, 4), (4.4, -3), (6.8, 2))),
        *(Box("body", x, y, -3.6, 1.5, 1.5, 0.5, k.buckle()) for x, y in ((-2.6, 1.7), (1.2, 4.2), (-2.4, 6.5))),
        Box("body", 0.6, -0.5, -3.4, 1, 10, 0.5, strap, rot=(0, 0, 24)), Box("body", -0.5, -0.6, 2.5, 1, 11, 0.5, strap, rot=(0, 0, -36)), Box("body", -0.5, -0.6, 2.6, 1, 11, 0.5, strap, rot=(0, 0, 36)),
        Box("body", -1.5, 3.6, 2.9, 3, 3, 0.5, panel(shade(steel, 0.6), back=[("disc", STAR, 1.5, 1.5, 0.7), ("disc", BLACK, 1.5, 1.5, 0.4)])),
        Box("body", -4.5, 9.4, -2.5, 9, 1.5, 5, sewn(st, around=line(shade(k.strap, 1.9), (0, 0.15), (9, 0.15), w=0.08) + line(shade(k.strap, 1.9), (0, 1.35), (9, 1.35), w=0.08)), grow=0.05),
        Box("body", -1, 9.2, -3, 2, 2, 0.5, k.buckle()), *(Box("body", x, 9.6, -3.4, 1.5, 2, 1, k.pouch(1.5, 2)) for x in (-4.2, -2.6, 1.3, 2.9)), *pair("body", -5, 9.6, -1.2, 1, 2.5, 2.5, k.pouch(2.5, 2.5)),
        # A knife on the chest, its handle down.
        Box("body", 2.3, 0.9, -3.8, 1, 3, 0.5, panel(shade(k.hide, 1.6), front=line(k.edge, (0.5, 0), (0.5, 3)))), Box("body", 2.3, 3.9, -3.9, 1, 1.5, 0.5, panel(steel)),
    ]
    arms = [
        Box("right_arm", -3, -2, -2, 4, 12, 4, sewn(k.s, around=[*k.glove(), *line(ds, (0, 2.6), (4, 3)), *line(glint, (0, 2.9), (4, 3.3), w=0.07), *line(ds, (0, 4.4), (4, 4.2))], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.32),
        Box("right_arm", -3.7, -2.6, -2.5, 4.5, 2, 5, sewn(cloth(shade(k.suit, 1.3), 316, 0.05), around=line(glint, (0, 1.75), (5, 1.75), w=0.09)), rot=(0, 0, -7)),
        Box("right_arm", -3.5, 1.2, -2.5, 5, 0.5, 5, st), Box("right_arm", -3.5, 4.6, -2.5, 5, 1, 5, cloth(shade(k.suit, 1.35), 317, 0.04)),
        Box("right_arm", -3.5, 6.4, -2.5, 5, 0.5, 5, st), Box("right_arm", -3.5, 7.4, -2.5, 5, 0.5, 5, st), Box("right_arm", -3.8, 6, -1.2, 0.5, 2.5, 2.5, k.buckle()),
        *metal_arm("left_arm", 0.12),
    ]
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(cloth(hexc("#2C2D31"), 318, 0.08), front=line(ds, (0, 2), (4, 2.4)) + line(ds, (0, 4), (4, 3.8)), sides=line(ds, (2, 0), (2, 8))), grow=0.26),
        Box("leg", -1.75, 4, -2.9, 3.5, 2.5, 1, panel(shade(k.hide, 2.0), front=line(BLACK, (0.4, 0.8), (3.1, 0.8)) + line(BLACK, (0.4, 1.7), (3.1, 1.7)))), Box("leg", -2.5, 4.6, -2.5, 5, 0.5, 5, st),
        Box("right_leg", -3.3, 0.6, -1.5, 1, 4, 2.5, sewn(k.l, right=line(k.edge, (0, 1), (2.5, 1), w=0.08) + [("disc", steel, 1.25, 0.5, 0.2)])), Box("right_leg", -3.2, -0.9, -0.9, 0.5, 1.5, 1.5, panel(shade(k.hide, 1.7))),
        Box("right_leg", -2.5, 1.1, -2.5, 5, 0.5, 5, st), Box("right_leg", -2.5, 3, -2.5, 5, 0.5, 5, st),
        Box("left_leg", -2.95, 0.8, -1.6, 0.5, 3, 3, k.pouch(3, 3)), Box("left_leg", -2.5, 2, -2.5, 5, 0.5, 5, st),
    ]
    # Black paint around the eyes, and the mask from the nose down.
    grille = [t for y in (0.9, 1.5, 2.1) for t in line(shade(k.hide, 0.35), (2.1, y), (4.9, y), w=0.16)]
    muzzle = panel(shade(k.hide, 1.35), front=grille + line(k.edge, (0, 0.2), (3.5, 0), (7, 0.2), w=0.1) + line(k.edge, (1.4, 0.4), (1.9, 3), w=0.08) + line(k.edge, (5.6, 0.4), (5.1, 3), w=0.08))
    h = s.locks(HIM.hair, 5)
    gone = [
        Box("head", -3.5, -3.3, -4.15, 7, 3.5, 1, muzzle), Box("head", -1.5, -2.6, -4.65, 3, 2.5, 1, panel(shade(k.hide, 1.6), front=[t for y in (0.6, 1.2, 1.8) for t in line(BLACK, (0.4, y), (2.6, y), w=0.18)])),
        *pair("head", -3.85, -3.1, -3.5, 0.5, 2.5, 4, panel(shade(k.hide, 1.3))), Box("head", -2.5, -0.2, -3.9, 5, 0.5, 3, panel(shade(k.hide, 1.2))),
    ]
    head = [
        *s.head_of(HIM, wired=False), *gone,
        *pair("head", -4.35, -6.8, -4.55, 1, 5.5, 0.5, h, rot=(0, 0, 5)), *pair("head", -4.5, -1.6, -3.4, 1, 3, 6, h, rot=(0, 0, 5)), Box("head", -4, -1, 2.9, 8, 3, 1, h, rot=(9, 0, 0)),
    ]
    if not masked:
        return torso + arms + legs + k.boots(6.2, 0.08), [b for b in head if b not in gone]
    paint = head[0].paint

    @fine
    def smeared(face, x, y, w, h_):
        c = paint(face, x, y, w, h_)
        m = abs(x - 13.5)
        if face == "front" and c and 11.4 < y < 19.4 - 0.12 * m and 1.8 < m < 11 and c not in (HIM.iris, hexc("#EFEBE6"), hexc("#15171B")):
            return s.mix(c, hexc("#16161A"), 0.78)
        return c
    head[0].paint = smeared
    return torso + arms + legs + k.boots(6.2, 0.08), head


def write(name, boxes, slots, texture):
    height = g.pack(boxes)
    g.paint_boxes(name, boxes)
    res = g.PX * g.SCALE
    art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
    for b in boxes:
        for side, area in b.faces().items():
            u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[side]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    save(art, g.ASSETS / "textures" / "entity" / texture / f"{name}.png")
    (g.ASSETS / "suit_models" / f"{name}.json").write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "slots": slots(boxes)}, indent=1) + "\n", encoding="utf-8", newline="\n")
    print(name, len(boxes), "boxes, atlas", g.ATLAS_W, "x", height)


def main():
    body, head = soldier()
    write("winter_soldier", body + head, lambda boxes: {"all": s.parts_of(boxes)}, "hydra")
    face, bare = soldier(False)
    write("bucky_barnes", face + bare, lambda boxes: {"all": s.parts_of(boxes)}, "hydra")
    arm = metal_arm("arm", 0.3)
    write("winter_arm", arm, lambda boxes: {"chest": {"arm": [b.to_json() for b in boxes]}}, "suit")
    (g.ROOT / "build").mkdir(exist_ok=True)
    Image.fromarray(np.concatenate([s.turned(body + head), s.turned(face + bare)])).save(g.ROOT / "build" / "winter.png")


if __name__ == "__main__":
    main()
