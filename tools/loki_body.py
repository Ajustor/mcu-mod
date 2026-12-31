"""Loki as he is met in the second act, made like the suits (gen_suit_models.py): leather over leather, green under black, plates of gold; the helmet is the one
players may wear, with horns that curve. His doubles are the same in everything.

Outputs: suit_models/loki_himself.json (slot "all", and slot "cape", counted from where it hangs) and textures/entity/loki/loki_himself.png.
Usage: python tools/loki_body.py            -> build/loki.png too, from five sides, next to an officer of HYDRA
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
from dormammu_bodies import locks  # noqa: E402
from gen_suit_models import PAL, Box, cloth, hexc, horn_line, pair, panel, rect, run, seam, sewn, shade  # noqa: E402
from hydra_bodies import BLACK, Kit, line, officer, save  # noqa: E402
from shield_bodies import mix, turned  # noqa: E402
from suit_finish import fine  # noqa: E402

NAME, OUT = "loki_himself", g.ASSETS / "textures" / "entity" / "loki"
GOLD, GREEN, SKIN, HAIR, IRIS = hexc(PAL["loki"]["gold"]), hexc("#1F5A38"), hexc("#E6CBB8"), hexc("#17130F"), hexc("#3FA765")
HANGS = (0, 0.2, 2.6)           # the cape, from the neck; also in client TrooperRenderer
g.PIVOTS["cape"] = [(0, 0, 1)]


@fine
def face(side, x, y, w, h):
    """28 x 32: long and pale, the cheekbones high, one corner of the mouth a little up."""
    dark = cloth(HAIR, 3, 0.08)
    if side in ("top", "back"):
        return run(dark, side, x, y, w, h)
    if side == "bottom":
        return shade(SKIN, 0.7)
    if side != "front":
        f = x if side == "left" else w - 1 - x                           # from the face backwards
        return run(dark, side, x, y, w, h) if f > 9 or y < 12 or f > 5 and y < 20 else shade(SKIN, 0.84 if abs(y - 21 - f * 0.4) < 1.2 else 0.93)
    a, m = x - 13.5, abs(x - 13.5)
    if m > 12.4 and y < 26 or y < 6:
        return run(dark, side, x, y, w, h)
    lid = 15.2 - 0.14 * (m - 5)                                          # the eyes rise towards the temples
    if 3.4 < m < 9.2 and abs(y - lid) < 1.4 - (0.6 if m < 4.2 or m > 8.2 else 0):
        return hexc("#10130F") if 5.7 < m < 6.8 and abs(y - lid) < 0.9 else IRIS if 4.8 < m < 7.7 else hexc("#EFEAE4")
    if 3 < m < 9.6 and -2.4 < y - lid < 0:
        return shade(HAIR, 1.4) if y - lid > -1.9 and m > 3.6 else shade(SKIN, 0.72)
    if 2.4 < m < 10.4 and abs(y - 11.2 + (m - 2.4) * 0.34 - max(0, m - 8) * 0.9) < 0.8:
        return HAIR
    if ((m - 6.3) / 4.6) ** 2 + ((y - 15.8) / 3.3) ** 2 < 1:
        return mix(SKIN, hexc("#7A5E6E"), 0.42)
    if abs(y - 21.3) < 0.6 and 0.9 < m < 2.4:
        return shade(SKIN, 0.6)
    if 0.9 < m < 1.8 and 12.5 < y < 21:
        return shade(SKIN, 0.78 if a > 0 else 1.05)
    smile = 25 - max(0, a) * 0.22
    if abs(y - smile) < 0.6 and -3.8 < a < 4.8:
        return hexc("#8E5450")
    if 0.6 < y - smile < 1.6 and m < 2.8:
        return hexc("#C79488")
    if 4.4 < a < 5.6 and smile - 2.2 < y < smile + 0.4:
        return shade(SKIN, 0.76)
    if m > 7 and abs(y - 19.0 + (m - 7) * 0.45) < 0.8:
        return shade(SKIN, 1.10)                                         # the cheekbones, and the hollows under them
    if m > 6.2 and 20 < y < 28 and m > 6.6 + abs(y - 23) * 0.55:
        return shade(SKIN, 0.76)
    if m > 12 - max(0, y - 23) * 0.9:
        return shade(SKIN, 0.74)
    return shade(SKIN, 1.04 if y < 11 or m < 1 else 0.98)


def gold(light=1.0, **faces):
    return panel(shade(GOLD, light), **faces)


def helmet():
    """The shell of the one players wear (gen_suit_models.loki), what stands out from it, and the horns in one curve."""
    d = seam(GOLD)
    shell = g.loki()["head"][0]
    ringed = gold(around=[t for y in (0.7, 1.5) for t in line(shade(GOLD, 0.5), (0, y), (3, y), w=0.12)])
    out = [
        shell, Box("head", -1.5, -8.9, -5.4, 3, 2.5, 0.5, gold(1.1, front=line(d, (0.3, 0.3), (1.5, 1.9), (2.7, 0.3)))), Box("head", -0.5, -6.6, -5.35, 1, 1.5, 0.5, gold(1.15)),
        *pair("head", -4.6, -6.9, -5.15, 3.5, 1, 0.5, gold(1.05, front=line(d, (0, 0.8), (3.5, 0.8))), rot=(0, 0, 9)),                 # the brow
        *pair("head", -5.05, -5.4, -5.0, 1, 4.5, 2.5, gold(0.95, sides=line(d, (0.5, 0.4), (0.5, 4)) + line(d, (0.5, 2.4), (2.5, 1.4)), front=line(d, (0.5, 0.3), (0.5, 4.2), w=0.1)), rot=(0, 0, -4)),    # the cheeks
        *pair("head", -5.1, -7.8, -4.4, 1, 2.5, 2.5, gold(1.0, sides=[("disc", d, 1.25, 1.25, 0.95), ("disc", shade(GOLD, 1.15), 1.25, 1.25, 0.6)])),
        Box("head", -0.5, -9.2, -4.4, 1, 0.5, 8.5, gold(0.9)), Box("head", -3.5, -5, 4.3, 7, 1.5, 0.5, gold(0.85, back=line(d, (0, 0.8), (7, 0.8)))),
    ]
    for side in (1, -1):
        out += horn_line("head", [(-3.4, -7.0, -4.2), (-3.7, -9.0, -6.4), (-4.1, -12.4, -7.3), (-4.4, -16.0, -5.9), (-4.4, -19.0, -3.0), (-4.2, -20.4, 0.4)], (2.1, 0.45), (2.1, 0.45), ringed, side, steps=2)
    return out


def himself():
    k = Kit("#1B1E1F", "#141517", "#2A2318", "#C99B3A", 211)
    moss, fern, d = cloth(GREEN, 212, 0.09), shade(GREEN, 1.5), k.ds
    trim, dg = shade(GOLD, 0.85), seam(GOLD)
    leather = lambda seed, light=1.0: cloth(shade(k.suit, light), seed, 0.08)  # noqa: E731
    rim, h = hexc("#4A5250"), locks(HAIR, 4)
    head = [
        Box("head", -3.5, -8, -3.9, 7, 8, 7.5, face), Box("head", -0.5, -5.1, -4.45, 1, 2.5, 1, cloth(shade(SKIN, 1.03), 5, 0.02), rot=(-9, 0, 0)),
        *helmet(),
        # What the helmet lets out: down to the shoulders, turned up at the ends.
        Box("head", -4, -4, 3.3, 8, 4, 1, h), Box("head", -4, -0.4, 3.4, 8, 2, 1, h, rot=(14, 0, 0)), *pair("head", -4.35, -3.6, 0.2, 0.5, 3.5, 3.5, h), *pair("head", -4.6, -0.4, 1, 1, 1.5, 3, h, rot=(0, 0, 10)),
        *pair("head", -3.9, -1.6, 4, 2, 3.5, 0.5, h, rot=(16, 0, 6)),
    ]
    quilt = [t for y in (1.5, 3.5, 5.5) for t in line(d, (0, y), (2, y + 1), (4, y), w=0.09)]
    torso = [
        Box("body", -4, 0, -2, 8, 12, 4, sewn(leather(213), front=[rect(GREEN, 2.6, 0, 5.4, 12), *line(shade(GREEN, 0.5), (4, 0), (4, 12)), *line(trim, (2.6, 0), (2.6, 12), w=0.09), *line(trim, (5.4, 0), (5.4, 12), w=0.09)],
                                              back=line(d, (4, 0), (4, 12)) + line(d, (1.6, 0), (2, 12)) + line(d, (6.4, 0), (6, 12)), sides=[t for y in (2, 4.5, 7) for t in line(rim, (0, y), (4, y + 0.6), w=0.08)]), grow=0.3),
        # Leather over the breast, crossed; then the gold: a gorget, a chevron, a clasp.
        *pair("body", -4.1, 0.6, -2.85, 3.5, 6, 0.5, sewn(leather(214, 1.35), front=line(rim, (3.35, 0), (2.2, 6), w=0.1) + line(d, (0, 2.3), (3, 3.1), w=0.12) + line(d, (0, 4), (2.6, 4.8), w=0.12) + line(rim, (0, 2.55), (3, 3.35), w=0.06)), rot=(0, 4, -4)),
        Box("body", -3, -1.1, -2.95, 6, 1.5, 6, sewn(moss, around=line(trim, (0, 0.2), (6, 0.2), w=0.12))),
        Box("body", -2.5, 0.2, -3.25, 5, 1, 0.5, gold(front=line(dg, (0, 0.8), (5, 0.8)))),
        *pair("body", -4.3, 0.5, -3.4, 4, 1.5, 0.5, gold(1.05, front=line(dg, (0.3, 1.1), (3.8, 1.1), w=0.1) + [("disc", dg, 0.6, 0.6, 0.25)]), rot=(0, 0, 24)),
        *pair("body", -3.6, 2.4, -3.3, 3.5, 1, 0.5, gold(0.85, front=line(dg, (0.2, 0.7), (3.4, 0.7), w=0.1)), rot=(0, 0, 24)),
        Box("body", -1, 2.6, -3.65, 2, 2, 0.5, gold(1.1, front=[("disc", dg, 1, 1, 0.85), ("disc", shade(GREEN, 1.35), 1, 1, 0.6), ("disc", fern, 0.8, 0.8, 0.2)]), rot=(0, 0, 45)),
        # A corset of straps down to the belt.
        *[Box("body", -3.5 + n * 0.25, y, -2.95, 7 - n * 0.5, 1, 0.5, sewn(leather(215 + n, 1.5), front=line(rim, (0, 0.15), (7, 0.15), w=0.08) + [("disc", trim, x, 0.55, 0.2) for x in (0.5, 6.5 - n * 0.5)])) for n, y in enumerate((5.3, 6.5, 7.7))],
        Box("body", -4.5, 9, -2.5, 9, 1.5, 5, sewn(k.k, around=line(trim, (0, 0.15), (9, 0.15), w=0.1) + line(trim, (0, 1.35), (9, 1.35), w=0.1)), grow=0.04),
        Box("body", -1.5, 8.7, -3.05, 3, 2, 0.5, gold(1.1, front=line(dg, (0.3, 0.4), (1.5, 1.6), (2.7, 0.4)))), *pair("body", -4.2, 9.2, -2.95, 1.5, 1, 0.5, gold(0.9)),
        # The clasps, and the cloth gathered under them, that the cape hangs from.
        *pair("body", -4.4, -0.7, -2.7, 2, 1, 2, gold(1.05, front=[("disc", dg, 1, 0.5, 0.35)], top=[("disc", dg, 1, 1, 0.6)])), *pair("body", -4.3, -0.75, -1, 2.5, 1, 4, sewn(moss, top=line(shade(GREEN, 0.5), (0.8, 0), (0.8, 4)) + line(shade(GREEN, 0.5), (1.7, 0), (1.7, 4)))),
        Box("body", -4.5, -0.9, 2, 9, 1.5, 1, sewn(moss, back=line(trim, (0, 0.2), (9, 0.2), w=0.1))),
        Box("body", -3.5, 2, 2.1, 7, 6, 0.5, sewn(leather(219, 1.3), back=line(rim, (0.3, 0.2), (3.5, 5), (6.7, 0.2), w=0.09))),
    ]
    engraved = line(dg, (0, 0.5), (5, 0.5)) + line(dg, (0, 3), (5, 3)) + line(dg, (0.8, 0.9), (2.5, 2.6), (4.2, 0.9), w=0.11)
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, sewn(cloth(hexc("#1D4730"), 221, 0.09), around=[*k.glove(), *line(shade(GREEN, 0.4), (0, 3), (4, 3.3)), *line(shade(GREEN, 0.4), (0, 4.3), (4, 4.5))], bottom=[rect(k.hide, 0, 0, 4, 4)]), grow=0.3),
        # The shoulder: three blades of gold, each under the one before.
        Box("arm", -4, -3.1, -2.75, 5, 1.5, 5.5, gold(1.08, around=line(dg, (0, 1.1), (5.5, 1.1)), top=line(dg, (1.4, 0), (1.4, 5.5))), rot=(0, 0, -12)),
        Box("arm", -4.1, -1.7, -2.6, 3, 1.5, 5, gold(0.92, around=line(dg, (0, 1.1), (5, 1.1))), rot=(0, 0, -7)), Box("arm", -3.9, -0.3, -2.25, 1.5, 1.5, 4.5, gold(0.8, around=line(dg, (0, 1.1), (4.5, 1.1)))),
        Box("arm", -3.45, 1.4, -2.45, 5, 1, 5, sewn(leather(222, 1.4), around=line(rim, (0, 0.15), (5, 0.15), w=0.08) + line(rim, (0, 0.85), (5, 0.85), w=0.08))),
        # The vambrace, longer over the back of the hand.
        Box("arm", -3.5, 5, -2.5, 5, 3.5, 5, gold(1.0, around=engraved)), Box("arm", -3.9, 5.4, -1, 0.5, 4, 2, gold(1.12, right=line(dg, (1, 0.3), (1, 3.7)))),
        Box("arm", -3.45, 4.4, -2.45, 5, 0.5, 5, k.k, grow=0.05),
    ]

    @fine
    def tail(side, x, y, w, h):
        inside = side == "back" and w < h and w < 16
        return run(moss if inside else skirt, side, x, y, w, h)
    skirt = sewn(leather(223, 1.15), front=line(trim, (2.85, 0), (2.85, 7), w=0.11) + line(trim, (0, 6.7), (3, 6.7), w=0.11) + line(d, (1.3, 0), (1.5, 6.4)), right=line(trim, (0, 6.7), (5, 6.7), w=0.11) + line(d, (2.5, 0), (2.5, 6.4)), back=line(trim, (0, 6.7), (5, 6.7), w=0.11) + line(d, (0.12, 0), (0.12, 7)))
    legs = [
        Box("leg", -2, 0, -2, 4, 12, 4, sewn(leather(224, 0.95), around=quilt), grow=0.24),
        Box("leg", -2.75, -0.8, -2.95, 3, 7, 0.5, tail, rot=(-4, 0, 5)), Box("leg", -2.95, -0.8, -2.5, 0.5, 7, 5, skirt, rot=(0, 0, 5)), Box("leg", -2.65, -0.8, 2.3, 4.5, 7, 0.5, skirt, rot=(4, 0, 0)),
        # High boots, a blade of gold down the shin.
        *k.boots(5, 0.08)[:2], k.boots(5, 0.08)[3], k.boots(5, 0.08)[4], Box("leg", -1, 6.5, -2.95, 2, 3.5, 0.5, gold(0.95, front=line(dg, (1, 0.4), (1, 3.3)))),
        Box("leg", -2.5, 8.6, -2.5, 5, 0.5, 5, k.k, grow=0.06), Box("leg", -2, 10.2, -3.55, 4, 0.5, 1.5, gold(0.85), grow=(0.32, 0, 0)),
    ]
    folds = [t for x in (1.2, 3.1, 5.2, 7.1, 8.8) for t in line(shade(GREEN, 0.55), (x, 0), (x + (0.5 if x < 5 else -0.4), 17.4), w=0.12)] + [t for x in (2.1, 4.2, 6.2, 8.0) for t in line(fern, (x, 0.6), (x + (0.4 if x < 5 else -0.3), 17.4), w=0.1)]
    hem = line(trim, (0, 17.6), (10, 17.6), w=0.22)
    sides = line(trim, (0.12, 0), (0.12, 18), w=0.14) + line(trim, (9.88, 0), (9.88, 18), w=0.14)
    cape = [Box("cape", -5, 0.2, 2.6, 10, 18, 0.5, sewn(moss, back=folds + hem + sides, front=[rect(shade(GREEN, 0.5), 0, 0, 10, 18), *hem, *sides], sides=line(trim, (0.25, 0), (0.25, 18), w=0.3))),
            Box("cape", -4.5, 0.1, 2.95, 9, 4, 0.5, sewn(cloth(shade(GREEN, 1.12), 226, 0.09), back=line(trim, (0, 3.8), (9, 3.8), w=0.12) + [t for x in (1.8, 4.5, 7.2) for t in line(shade(GREEN, 0.55), (x, 0), (x, 3.6))]))]
    return head + torso + arms + legs, cape


def main():
    boxes, cape = himself()
    whole = boxes + cape
    height = g.pack(whole)
    g.paint_boxes(NAME, whole)
    res = g.PX * g.SCALE
    art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
    for b in whole:
        for side, area in b.faces().items():
            u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[side]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    OUT.mkdir(parents=True, exist_ok=True)
    save(art, OUT / f"{NAME}.png")
    parts = {}
    for b in boxes:
        parts.setdefault(b.part, []).append(b.to_json())
    hung = [{**b.to_json(), "from": [round(a - c, 3) for a, c in zip(b.pos, HANGS)]} for b in cape]
    (g.ASSETS / "suit_models" / f"{NAME}.json").write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "slots": {"all": parts, "cape": {"cape": hung}}}, indent=1) + "\n", encoding="utf-8", newline="\n")
    hydra = officer()["all"]
    g.paint_boxes("hydra_officer", hydra)
    Image.fromarray(np.concatenate([turned(whole), turned(hydra)])).save(g.ROOT / "build" / "loki.png")
    print(NAME, len(whole), "boxes, atlas", g.ATLAS_W, "x", height)


if __name__ == "__main__":
    main()
