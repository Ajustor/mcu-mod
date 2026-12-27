"""Everything drawn for Thanos but his body (thanos_bodies.py): his armour, to be worn; his double blade as an item; what he leaves.

Usage: python tools/gen_thanos.py     -> build/thanos_items.png, the armour from four sides and the icons
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_outriders as out_  # noqa: E402
import gen_suit_models as g  # noqa: E402
import hela_bodies as h  # noqa: E402
import outrider_bodies as o  # noqa: E402
import thanos_bodies as b  # noqa: E402
from gen_hero_assets import ASSETS, TEX, dump, t  # noqa: E402
from gen_hydra import body, item  # noqa: E402
from gen_suit_models import Box, pair, shade  # noqa: E402
from suit_finish import fine  # noqa: E402
from thanos_bodies import GOLD, NAVY, PALE, gold, mail, navy  # noqa: E402
from ultron_bodies import lines  # noqa: E402


def armour():
    """The same plates cut for a man: navy and gold over mail, the face free."""
    dark = shade(GOLD, 0.48)
    ln = lambda *p, w=0.14: lines(PALE, *p, width=w)
    under = mail(200)

    @fine
    def hood(face, x, y, w, hh):
        if face == "bottom" or face == "front" and 3 < x < w - 4 and y > 11:
            return None
        return under(face, x, y, w, hh)
    head = [
        Box("head", -4, -8, -4, 8, 8, 8, hood, grow=0.45), Box("head", -4.5, -9, -3.5, 9, 3.5, 8.5, navy(201, sides=ln((0.4, 2.6), (8.0, 1.8)), back=ln((0.4, 2.7), (8.6, 2.7)))), Box("head", -3.5, -9.6, -3, 7, 1, 7, navy(202)),
        Box("head", -4.5, -5.6, 1.2, 9, 5, 3.5, navy(203, back=ln((0.8, 0.5), (4.5, 3.8), (8.2, 0.5)), sides=ln((0.4, 0.3), (0.4, 4.7)))),
        *pair("head", -4.85, -8.0, -5.0, 5, 2, 1, gold(204, front=lines(dark, (0.2, 1.4), (4.9, 1.4), width=0.18)), rot=(0, 7, 12)),
        Box("head", -1, -10.8, -5.2, 2, 5, 1, gold(206, front=[("poly", dark, [(1, 0.6), (1.5, 2.6), (1, 4.3), (0.5, 2.6)])])), Box("head", -0.5, -10.8, -4.4, 1, 1.5, 8.5, gold(207), rot=(4, 0, 0)),
        *pair("head", -5.1, -6.6, -4.6, 1, 5, 3, gold(208, right=[("poly", NAVY, [(0.5, 0.6), (2.5, 0.6), (2.0, 3.9), (1.0, 3.9)])])), *pair("head", -4.95, -2.6, -4.9, 1, 2.5, 1.5, gold(210, right=lines(dark, (0.75, 0.2), (0.75, 1.9), width=0.16)), rot=(-14, 0, -8)),
        *pair("head", -5.05, -4.4, -1.6, 1, 4, 3, navy(212, right=ln((0.4, 0.4), (1.5, 3.2), (2.6, 0.4)))),
    ]
    for side in (1, -1):
        head += o.curve("head", [(-4.6, -7.8, -2.6), (-5.6, -9.2, -1.2), (-5.7, -10.8, 1.0)], (1.6, 0.4), gold(214), steps=2, side=side)
    chest = [
        Box("body", -4, 0, -2, 8, 12, 4, under, grow=0.36), *pair("body", -4.5, 0.6, -3.2, 4.5, 5, 1.5, gold(220, front=lines(dark, (0.6, 0.8), (3.9, 0.6), (4.1, 3.2), (2.4, 4.3), (0.8, 3.5), (0.6, 0.8), width=0.16) + [("poly", NAVY, [(1.0, 1.2), (3.4, 1.0), (3.6, 3.0), (2.4, 3.8), (1.2, 3.2)])] + lines(shade(NAVY, 1.7), (1.3, 1.5), (3.2, 1.3), width=0.12)), rot=(4, 8, -3)),
        Box("body", -1, 0.8, -3.7, 2, 5, 1, gold(222, front=[("poly", dark, [(0.4, 0.3), (1.6, 0.3), (1.0, 4.5)])] + lines(PALE, (1, 0.6), (1, 3.6), width=0.1))),
        *pair("body", -4.4, -1.3, -2.6, 1, 2, 5, gold(224, sides=lines(dark, (0.3, 1.4), (4.7, 1.4), width=0.16)), rot=(0, 0, -20)), Box("body", -3.5, -1.2, 1.9, 7, 2.5, 1, gold(225, back=lines(dark, (0.4, 1.6), (6.6, 1.6), width=0.16)), rot=(-12, 0, 0)),
        *pair("body", -4.3, 0.8, 1.9, 4, 5.5, 1, navy(226, back=ln((0.5, 0.6), (3.6, 1.0), (3.2, 4.6), (1.2, 5.0), (0.5, 0.6))), rot=(3, -5, 3)), *[Box("body", -1, 0.8 + 2.5 * k, 2.3, 2, 2, 1.5, gold(228 + k, back=[("poly", dark, [(0.4, 0.4), (1.6, 0.4), (1.0, 1.6)])]), rot=(8, 0, 0)) for k in range(4)],
    ]
    for k, y in enumerate((6.0, 7.7, 9.3)):
        chest += pair("body", -4.0 + 0.1 * k, y, -2.95 + 0.1 * k, 4, 1.5, 1, (navy if k % 2 == 0 else gold)(232 + k, front=lines(GOLD if k % 2 == 0 else dark, (0.1, 1.15), (3.9, 1.15), width=0.16)), rot=(0, 6, 8 - 2 * k))
        chest += pair("body", -4.9 + 0.1 * k, y - 0.3, -2, 1, 2, 4, (gold if k % 2 == 0 else navy)(236 + k, right=lines(dark if k % 2 == 0 else GOLD, (0.2, 1.5), (3.8, 1.5), width=0.16)), rot=(0, 0, -5))
    arms = [
        Box("arm", -3, -2, -2, 4, 12, 4, under, grow=0.36), Box("arm", -4.4, -3.4, -2.9, 5.5, 3, 6, gold(240, right=lines(dark, (0.4, 2.3), (5.6, 2.3), width=0.18) + [("poly", NAVY, [(1.4, 0.4), (4.6, 0.4), (3.9, 1.8), (2.1, 1.8)])], front=lines(dark, (0, 2.3), (5.5, 2.3), width=0.18), back=lines(dark, (0, 2.3), (5.5, 2.3), width=0.18)), rot=(0, 0, -9)),
        Box("arm", -4.4, -0.9, -2.75, 3, 2.5, 5.5, navy(241, right=ln((0.3, 1.9), (5.2, 1.9)), front=ln((0, 1.9), (3, 1.9)), back=ln((0, 1.9), (3, 1.9))), rot=(0, 0, -4)), Box("arm", -4.2, 1.1, -2.25, 1.5, 2, 4.5, gold(242, right=lines(dark, (0.3, 1.4), (4.2, 1.4), width=0.16)), rot=(0, 0, 3)),
        Box("arm", -5.0, -4.2, -2, 1.5, 1.5, 4, gold(243), rot=(0, 0, -24)), Box("arm", -3.5, 3.4, -2.5, 5, 1, 5, gold(244, around=lines(dark, (0, 0.5), (5, 0.5), width=0.16))),
        Box("arm", -3.5, 5.0, -2.5, 5, 4, 5, navy(245, around=ln((0, 0.5), (5, 0.5)) + ln((0, 3.5), (5, 3.5)))), Box("arm", -4.0, 4.7, -1.75, 1, 4.5, 3.5, gold(246, right=[("poly", dark, [(0.6, 0.5), (2.9, 0.5), (2.2, 3.8), (1.3, 3.8)]), ("poly", NAVY, [(1.0, 0.8), (2.5, 0.8), (2.0, 3.0), (1.5, 3.0)])])),
        Box("arm", -2.5, 5.4, -3.0, 3, 3, 1, gold(247, front=lines(dark, (0.4, 0.4), (1.5, 2.4), (2.6, 0.4), width=0.16))), Box("arm", -2, 3.2, 1.9, 2, 3, 1.5, gold(248), rot=(-12, 0, 0)),
    ]
    legs = [
        Box("body", -4, 0, -2, 8, 12, 4, fine(lambda face, x, y, w, hh: None if y < 36 and face not in ("bottom",) or face == "top" else under(face, x, y, w, hh)), grow=0.32), Box("body", -4.5, 9.6, -2.5, 9, 1.5, 5, gold(250, around=lines(dark, (0, 0.75), (9, 0.75), width=0.18))),
        Box("body", -1.75, 9.2, -3.3, 3.5, 2.5, 1, gold(251, front=[("poly", dark, [(0.5, 0.5), (3.0, 0.5), (1.75, 2.2)]), ("poly", NAVY, [(0.9, 0.7), (2.6, 0.7), (1.75, 1.8)])])), Box("leg", -2, 0, -2, 4, 12, 4, under, grow=0.3),
        Box("leg", -2.0, 0.5, -2.95, 3.5, 4.5, 1, navy(252, front=ln((0.4, 0), (1.0, 4.1), (2.5, 4.1), (3.1, 0)) + [("poly", GOLD, [(1.75, 0.8), (2.3, 2.0), (1.75, 3.2), (1.2, 2.0)])]), rot=(-3, 0, 0)), Box("leg", -1.75, 0.6, 2.0, 3.5, 4.5, 0.5, navy(253, back=ln((0.4, 0.6), (1.75, 2.0), (3.1, 0.6)) + ln((0.4, 2.6), (1.75, 4.0), (3.1, 2.6)))),
    ]
    for k in range(3):
        legs.append(Box("leg", -3.1 - 0.15 * k, -0.6 + 1.7 * k, -2.5, 1, 2.5, 5, (navy if k % 2 else gold)(254 + k, right=lines(dark if k % 2 == 0 else GOLD, (0.2, 2.0), (4.8, 2.0), width=0.16) + o.rivets(GOLD, (0.8, 1.0), (4.2, 1.0), r=0.2)), rot=(0, 0, 6 + 2 * k)))
    feet = [
        Box("leg", -2, 0, -2, 4, 12, 4, g.below(under, 6.5, shade(NAVY, 0.4)), grow=(0.42, 0.02, 0.42)), Box("leg", -1.9, 4.3, -3.2, 3.5, 3, 1.5, gold(260, front=[("poly", dark, [(1.75, 0.3), (3.0, 1.4), (1.75, 2.7), (0.5, 1.4)]), ("poly", NAVY, [(1.75, 0.8), (2.4, 1.4), (1.75, 2.1), (1.1, 1.4)])]), rot=(-6, 0, 0)),
        Box("leg", -2, 6.9, -2.9, 4, 4, 1, gold(261, front=lines(dark, (0.5, 0.2), (1.2, 3.8), width=0.16) + lines(dark, (3.5, 0.2), (2.8, 3.8), width=0.16) + lines(PALE, (2, 0.3), (2, 3.6), width=0.12))), Box("leg", -2.9, 6.8, -1.75, 1, 4, 3.5, navy(262, right=ln((0.4, 0.4), (1.75, 1.8), (3.1, 0.4)) + ln((0.4, 3.4), (3.1, 3.4)))),
        Box("leg", -1.75, 6.6, 1.9, 3.5, 4, 1, navy(263, back=ln((0.4, 0.6), (1.75, 2.4), (3.1, 0.6)))), Box("leg", -2.5, 10.2, -2.5, 5, 1, 5, gold(264, around=lines(dark, (0, 0.5), (5, 0.5), width=0.16)), grow=0.05),
        Box("leg", -2, 10.4, -3.7, 4, 1.5, 1.5, navy(265, front=ln((0, 1.0), (4, 1.0)), top=ln((0.4, 0.9), (3.6, 0.9))), grow=(0.2, 0, 0)), Box("leg", -1.5, 10.6, -4.2, 3, 1, 1, gold(266)),
    ]
    return {"head": head, "chest": chest + arms, "legs": legs, "feet": feet}


SIZE = 0.85     # of the blade as an item: a block model may not reach farther than a block and a half from its middle


def blade():
    """The very blade of his hand, upright, the hand in the middle of it."""
    boxes, before = b.blade(), g.ATLAS_W
    g.ATLAS_W = 64
    height = g.pack(boxes)
    g.paint_boxes("thanos_blade", boxes)
    art = np.zeros((height * h.UNIT, g.ATLAS_W * h.UNIT, 4), np.uint8)
    for x in boxes:
        for side, (u, v, *_) in x.faces().items():
            tex, i, j = x.tex[side], int((u + x.uv[0]) * h.UNIT), int((v + x.uv[1]) * h.UNIT)
            art[j:j + tex.shape[0], i:i + tex.shape[1]] = tex
    wide = g.ATLAS_W * h.UNIT
    g.ATLAS_W = before
    Image.fromarray(art).save(TEX / "item" / "thanos_blade.png", optimize=True)
    elements = []
    for x in boxes:
        size = np.array(x.size, float)
        mx, my, mz = (np.array(x.pos, float) + size / 2) * SIZE
        half = (size / 2 + np.array(x.grow)) * SIZE
        at, half = np.array([8 + my, 8 - mz, 8 - mx]), half[[1, 2, 0]]        # what was ahead is up, what was down is to the right
        faces = {}
        for where, name, turn in (("north", "left", 90), ("south", "right", 270), ("west", "top", 0), ("east", "bottom", 0), ("up", "front", 0), ("down", "back", 0)):
            u, v, w, d = x.faces()[name]
            u, v = u + x.uv[0], v + x.uv[1]
            faces[where] = {"uv": [round(n, 4) for n in (u * 16 * h.UNIT / wide, v * 16 / height, (u + w) * 16 * h.UNIT / wide, (v + d) * 16 / height)], "texture": "#blade", **({"rotation": turn} if turn else {})}
        e = {"from": [round(n, 3) for n in at - half], "to": [round(n, 3) for n in at + half], "faces": faces}
        if x.rot and x.rot[0]:
            e["rotation"] = {"origin": [round(n, 3) for n in at], "x": 0, "y": 0, "z": -round(x.rot[0], 3)}
        elements.append(e)
    low, high = min(min(e["from"]) for e in elements), max(max(e["to"]) for e in elements)
    assert low >= -16 and high <= 32, (low, high)
    dump(ASSETS / "models" / "item" / "thanos_blade.json", {
        "textures": {"particle": "mcu:item/thanos_blade", "blade": "mcu:item/thanos_blade"}, "elements": elements,
        "display": {"thirdperson_righthand": t([0, -90, 12], [0, 3, 1], 0.95), "thirdperson_lefthand": t([0, 90, -12], [0, 3, 1], 0.95),
                    "firstperson_righthand": t([0, -90, 38], [1.1, 2.2, 0.2], 0.62), "firstperson_lefthand": t([0, 90, -38], [1.1, 2.2, 0.2], 0.62),
                    "gui": t([8, -14, -45], [0, 0, 0], 0.42), "ground": t([0, 0, 0], [0, 2, 0], 0.45), "fixed": t([0, 180, 45], [0, 0, 0], 0.5)}})
    flat = b.blade()
    g.pack(flat)
    g.paint_boxes("thanos_blade_icon", flat)
    out_.icon([h.Joint("a", None, (0, 0, 0), flat)], h.matrix((0, 0, 45)).dot(h.matrix((0, 90, 0))), "thanos_blade_icon", bright=1.25)


def hole(size=256):
    """The way he comes by: arms of blue smoke around a dark middle, lighter at the rim, ragged at its edge."""
    y, x = np.mgrid[0:size, 0:size] / (size - 1) * 2 - 1
    r, a = np.hypot(x, y), np.arctan2(y, x)
    lump = lambda k, turns, seed: 0.5 + 0.5 * np.sin(k * a + turns * r * 6 + seed + 1.3 * np.sin(2 * a + 5 * r + seed))
    smoke = 0.5 * lump(3, 1.6, 0.3) + 0.3 * lump(7, -1.1, 2.1) + 0.2 * lump(13, 2.3, 4.0)
    edge = 0.80 + 0.15 * smoke
    rim = np.clip(1 - np.abs(r - edge + 0.12) / 0.2, 0, 1)
    dark, blue, pale = (np.array(c, float) for c in ((8, 14, 40), (52, 132, 240), (196, 232, 255)))
    t = np.clip(0.25 * smoke * r + rim * (0.35 + 0.75 * smoke), 0, 1)[..., None]
    rgb = np.where(t < 0.5, dark + (blue - dark) * t * 2, blue + (pale - blue) * (t * 2 - 1))
    alpha = np.clip((edge - r) / 0.10, 0, 1) * (0.80 + 0.20 * rim)
    alpha = np.round(alpha * 6) / 6
    small = np.dstack([rgb, alpha * 255]).astype(np.uint8)
    Image.fromarray(small).resize((size // 2, size // 2), Image.Resampling.NEAREST).save(TEX / "entity" / "thanos" / "space_hole.png", optimize=True)


def loot():
    # His blade and his armour are given to each of those who fought him: nobody misses them because a friend struck last. Never a stone.
    body("thanos", [item("minecraft:netherite_ingot", 1, 1, 3), item("mcu:vibranium_ingot", 1, 6, 10), item("minecraft:gold_block", 1, 2, 4), item("minecraft:diamond", 1, 6, 12)])


def main():
    before = dict(g.SUITS)
    g.SUITS.clear()
    g.SUITS["thanos"] = armour
    sys.argv = sys.argv[:1]
    g.main()
    blade()
    hole()
    loot()
    import preview_suits as view
    g.SUITS["thanos"] = armour
    boxes = [x for part in armour().values() for x in part] + view.wearer()
    g.paint_boxes("thanos", boxes)
    points, colours = view.cloud(boxes)
    row = np.concatenate([h.shot(points, colours, yaw, pitch) for yaw, pitch in ((0, 0), (40, 12), (90, 0), (180, 0))], 1)
    icons = np.full((330, row.shape[1], 3), 122, np.uint8)
    for k, name in enumerate(("thanos_helmet", "thanos_chestplate", "thanos_leggings", "thanos_boots", "thanos_blade_icon")):
        art = np.array(Image.open(TEX / "item" / f"{name}.png").convert("RGBA").resize((224, 224), Image.Resampling.NEAREST))
        spot = icons[50:274, 20 + 250 * k:244 + 250 * k]
        spot[art[..., 3] > 0] = art[..., :3][art[..., 3] > 0]
    Image.fromarray(np.concatenate([row, icons])).save(g.ROOT / "build" / "thanos_items.png")
    g.SUITS.update(before)


if __name__ == "__main__":
    main()
