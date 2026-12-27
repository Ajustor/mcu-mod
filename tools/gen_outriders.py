"""Everything drawn for the assault on Wakanda but the bodies (outrider_bodies.py): Proxima's spear as an item, the icon of the amplifier,
what the Outriders and their lieutenants leave, the names they go by.

Usage: python tools/gen_outriders.py
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import hela_bodies as h  # noqa: E402
import outrider_bodies as o  # noqa: E402
from gen_hero_assets import ASSETS, TEX, dump, t  # noqa: E402
from gen_hydra import DATA, body, item  # noqa: E402

VIOLET, BRIGHT = o.hexc("#7E6BFF"), o.hexc("#C9BEFF")


def spear():
    """The very spear of her hand, points up, the hand where she holds it."""
    boxes, before = o.trident(), g.ATLAS_W
    g.ATLAS_W = 64
    height = g.pack(boxes)
    g.paint_boxes("proxima_spear", boxes)
    art = np.zeros((height * h.UNIT, g.ATLAS_W * h.UNIT, 4), np.uint8)
    for b in boxes:
        for side, (u, v, *_) in b.faces().items():
            tex = b.tex[side]
            x, y = int((u + b.uv[0]) * h.UNIT), int((v + b.uv[1]) * h.UNIT)
            art[y:y + tex.shape[0], x:x + tex.shape[1]] = tex
    wide = g.ATLAS_W * h.UNIT
    g.ATLAS_W = before
    Image.fromarray(art).save(TEX / "item" / "proxima_spear.png", optimize=True)
    elements = []
    for b in boxes:
        size = np.array(b.size, float)
        mx, my, mz = np.array(b.pos, float) + size / 2
        half = size / 2 + np.array(b.grow)
        # What was ahead is up, what was down is to the right.
        at, half = np.array([8 + my, 5.5 - mz, 8 - mx]), half[[1, 2, 0]]
        faces = {}
        for where, name, turn in (("north", "left", 90), ("south", "right", 270), ("west", "top", 0), ("east", "bottom", 0), ("up", "front", 0), ("down", "back", 0)):
            u, v, w, d = b.faces()[name]
            u, v = u + b.uv[0], v + b.uv[1]
            faces[where] = {"uv": [round(n, 4) for n in (u * 16 * h.UNIT / wide, v * 16 / height, (u + w) * 16 * h.UNIT / wide, (v + d) * 16 / height)], "texture": "#spear", **({"rotation": turn} if turn else {})}
        e = {"from": [round(n, 3) for n in at - half], "to": [round(n, 3) for n in at + half], "faces": faces}
        if b.rot:
            e["rotation"] = {"origin": [round(n, 3) for n in at], "x": 0, "y": 0, "z": -b.rot[0]}
        # Where it is alight it stays so in the dark.
        if all((b.tex[side][..., :3] == np.array(o.BLUE[:3])).all() for side in b.faces()):
            e["light_emission"] = 14
            e["shade"] = False
        elements.append(e)
    dump(ASSETS / "models" / "item" / "proxima_spear.json", {
        "textures": {"particle": "mcu:item/proxima_spear", "spear": "mcu:item/proxima_spear"}, "elements": elements,
        "display": {"thirdperson_righthand": t([0, -90, 20], [0, 4, 1], 0.95), "thirdperson_lefthand": t([0, 90, -20], [0, 4, 1], 0.95),
                    "firstperson_righthand": t([0, -90, 25], [1.1, 3.4, 0.8], 0.72), "firstperson_lefthand": t([0, 90, -25], [1.1, 3.4, 0.8], 0.72),
                    "gui": t([8, -14, -45], [-0.8, -0.8, 0], 0.6), "ground": t([0, 0, 0], [0, 2, 0], 0.5), "fixed": t([0, 180, 45], [0.8, -0.8, 0], 0.62)}})


def icon(joints, turn, name, size=32, bright=1.2):
    """A picture of it for the inventory, from the same boxes: outlined, each pixel the mean of what falls in it."""
    points, colours = h.cloud(joints)
    points = points @ turn.T
    fine = size * 6
    x0, x1, y0, y1 = points[:, 0].min(), points[:, 0].max(), points[:, 1].min(), points[:, 1].max()
    scale = (size - 2) * 6 / max(x1 - x0, y1 - y0)
    x = ((points[:, 0] - (x0 + x1) / 2) * scale + fine / 2).astype(int).clip(0, fine - 1)
    y = ((points[:, 1] - (y0 + y1) / 2) * scale + fine / 2).astype(int).clip(0, fine - 1)
    order = np.argsort(-points[:, 2], kind="stable")
    big = np.zeros((fine, fine, 4))
    big[y[order], x[order], :3] = colours[order][:, :3]
    big[y[order], x[order], 3] = 255
    small = big.reshape(size, 6, size, 6, 4)
    amount = (small[..., 3] > 0).sum((1, 3))
    rgb = small[..., :3].sum((1, 3)) / np.maximum(amount, 1)[..., None]
    out = np.zeros((size, size, 4), np.uint8)
    solid = amount >= 9
    out[solid] = np.concatenate([np.clip(rgb * bright + 8, 0, 255), np.full((size, size, 1), 255)], -1)[solid]
    edge = np.zeros_like(solid)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        edge |= np.roll(solid, (dy, dx), (0, 1))
    out[edge & ~solid] = (12, 11, 20, 255)
    Image.fromarray(out).save(TEX / "item" / f"{name}.png", optimize=True)


def points_of_the_spear():
    """In a bag, its three points and the beginning of its shaft: the whole of it would be a thread."""
    out = [b for b in o.trident() if b.pos[2] < -2]
    for b in out:
        if b.pos[2] + b.size[2] > 0:
            b.size = (b.size[0], b.size[1], -b.pos[2] - 1)
    g.pack(out)
    g.paint_boxes("proxima_spear_icon", out)
    # The plane of its points towards the eye, its tip up and to the right.
    icon([o.Joint("a", None, (0, 0, 0), out)], h.matrix((0, 0, 225)).dot(h.matrix((90, 0, 0))).dot(h.matrix((0, 0, 90))), "proxima_spear_icon", bright=1.25)


def amplifier(size=32):
    """A violet crystal between three claws of vibranium, on a ring that fits on a generator."""
    metal = lambda seed: o.forged(o.hexc("#565D6B"), seed, o.hexc("#C4CCD8"))
    dark = o.forged(o.hexc("#2A2D36"), 40, o.hexc("#6C7484"))
    facet = lambda side, x, y, w, hh: BRIGHT if side in ("top",) or (x < w * 0.35 and side == "front") else VIOLET if side != "right" else o.shade(VIOLET, 0.7)
    out = [o.Box("a", -5, 4, -5, 10, 1.5, 10, dark), o.Box("a", -5.5, 4.5, -2.5, 11, 1, 5, metal(41)), o.Box("a", -2.5, 4.5, -5.5, 5, 1, 11, metal(42)), o.Box("a", -3.5, 3, -3.5, 7, 1.5, 7, metal(43)), o.Box("a", -2, 2.5, -2, 4, 1, 4, lambda *a: BRIGHT)]
    out += [o.Box("a", -1.5, -5, -1.5, 3, 7.5, 3, facet, rot=(0, 45, 0)), o.Box("a", -1, -7, -1, 2, 2.5, 2, facet, rot=(0, 45, 0)), o.Box("a", -1, 1.5, -1, 2, 1.5, 2, facet, rot=(0, 45, 0))]
    for a in range(4):
        c, s = np.cos(np.pi / 2 * a + np.pi / 4), np.sin(np.pi / 2 * a + np.pi / 4)
        for k, (r, y, tall) in enumerate(((4.4, 0.2, 4), (4.6, -3.0, 3.5), (3.4, -5.6, 3))):
            out.append(o.Box("a", round(c * r * 2) / 2 - 0.5, y, round(s * r * 2) / 2 - 0.5, 1, tall, 1, metal(44 + a) if k < 2 else dark))
    joints = [o.Joint("a", None, (0, 0, 0), out)]
    g.GLOWING.update((BRIGHT, VIOLET))
    g.pack(out)
    g.paint_boxes("amplifier", out)
    icon(joints, h.matrix((26, 0, 0)).dot(h.matrix((0, 28, 0))), "dome_amplifier", size)


def loot():
    dump(DATA / "loot_table" / "entities" / "outrider.json", {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": [item("minecraft:bone", 3, 1, 2), item("minecraft:leather", 2, 1, 2), item("minecraft:rotten_flesh", 2, 1, 2)]}]})
    # What each of those who held the city wins is given to them: nobody misses it because a friend struck last.
    body("cull_obsidian", [item("minecraft:netherite_scrap", 1, 2, 3), item("minecraft:obsidian", 1, 4, 8), item("minecraft:iron_ingot", 1, 6, 12)])
    body("proxima", [item("mcu:vibranium_ingot", 1, 3, 5), item("minecraft:diamond", 1, 3, 6), item("minecraft:amethyst_shard", 1, 4, 8)])


def tags():
    for name, who in (("outriders", "mcu:outrider"), ("cull_obsidian", "mcu:cull_obsidian"), ("proxima", "mcu:proxima")):
        dump(DATA / "tags" / "entity_type" / f"{name}.json", {"values": [who]})


if __name__ == "__main__":
    g.GLOWING.update((o.EMBER, o.BLUE))
    spear()
    points_of_the_spear()
    amplifier()
    loot()
    tags()
    print("outriders written")
