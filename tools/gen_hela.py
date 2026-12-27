"""Everything drawn for the first half of the fourth act but the bodies (hela_bodies.py) and the headdress one wears (gen_suit_models.py):
Hela's sword as an item, the icon of her antlers, the crack her blades come out of, the sky of Ragnarok, what the dead leave.

Usage: python tools/gen_hela.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import hela_bodies as h  # noqa: E402
from gen_asgard_world import clouds, smooth  # noqa: E402
from gen_hero_assets import ASSETS, TEX, dump, t  # noqa: E402
from gen_hydra import DATA, body, item  # noqa: E402


def sword():
    """The very sword of her hand, blade up, the hand at the middle of the grip."""
    boxes, before = h.necrosword((0, 0, 0)), g.ATLAS_W
    g.ATLAS_W = 32
    height = g.pack(boxes)
    g.paint_boxes("necrosword", boxes)
    art = np.zeros((height * h.UNIT, g.ATLAS_W * h.UNIT, 4), np.uint8)
    for b in boxes:
        for side, (u, v, *_) in b.faces().items():
            tex = b.tex[side]
            x, y = int((u + b.uv[0]) * h.UNIT), int((v + b.uv[1]) * h.UNIT)
            art[y:y + tex.shape[0], x:x + tex.shape[1]] = tex
    wide = g.ATLAS_W * h.UNIT
    g.ATLAS_W = before
    Image.fromarray(art).save(TEX / "item" / "necrosword.png", optimize=True)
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
            faces[where] = {"uv": [round(n, 4) for n in (u * 16 * h.UNIT / wide, v * 16 / height, (u + w) * 16 * h.UNIT / wide, (v + d) * 16 / height)], "texture": "#sword", **({"rotation": turn} if turn else {})}
        e = {"from": [round(n, 3) for n in at - half], "to": [round(n, 3) for n in at + half], "faces": faces}
        if b.rot:
            e["rotation"] = {"origin": [round(n, 3) for n in at], "x": 0, "y": 0, "z": -b.rot[0]}
        elements.append(e)
    dump(ASSETS / "models" / "item" / "necrosword.json", {
        "textures": {"particle": "mcu:item/necrosword", "sword": "mcu:item/necrosword"}, "elements": elements,
        "display": {"thirdperson_righthand": t([0, -90, 25], [0, 4, 1], 0.95), "thirdperson_lefthand": t([0, 90, -25], [0, 4, 1], 0.95),
                    "firstperson_righthand": t([0, -90, 25], [1.1, 4.2, 0.8], 0.72), "firstperson_lefthand": t([0, 90, -25], [1.1, 4.2, 0.8], 0.72),
                    "gui": t([8, -14, -45], [-4.4, -4.4, 0], 0.98), "ground": t([0, 0, 0], [0, 2, 0], 0.55), "fixed": t([0, 180, 45], [4.1, -4.1, 0], 0.9)}})


def headdress(size=32):
    """Her antlers from the front, every branch in its place, with a dark outline like the other pieces."""
    joints = h.hela()
    crown = {j.name for j in joints if j.name == "cowl" or j.parent == "cowl"}
    for j in joints:
        if j.name not in crown:
            j.boxes = []
    boxes = [b for j in joints for b in j.boxes]
    g.GLOWING.update((h.LINE, h.GREEN))
    g.pack(boxes)
    g.paint_boxes("body", boxes)
    points, colours = h.cloud(joints)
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
    out[solid] = np.concatenate([np.clip(rgb * 1.35 + 14, 0, 255), np.full((size, size, 1), 255)], -1)[solid]
    edge = np.zeros_like(solid)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        edge |= np.roll(solid, (dy, dx), (0, 1))
    out[edge & ~solid] = (9, 11, 13, 255)
    Image.fromarray(out).save(TEX / "item" / "hela_helmet.png", optimize=True)


def crack(size=64):
    """Seen from above: branches that run from the middle, bright at the root."""
    rng, light = np.random.RandomState(11), np.zeros((size * 4, size * 4))
    def branch(x, y, angle, width, left):
        while left > 0:
            step = min(left, 6 + rng.uniform(0, 8))
            for s in np.linspace(0, step, 20):
                i, j = int(x + np.cos(angle) * s), int(y + np.sin(angle) * s)
                w = max(1, int(width))
                light[max(0, j - w):j + w, max(0, i - w):i + w] = np.maximum(light[max(0, j - w):j + w, max(0, i - w):i + w], 1)
            x, y = x + np.cos(angle) * step, y + np.sin(angle) * step
            left -= step
            width *= 0.86
            if rng.uniform() < 0.42 and width > 1.2:
                branch(x, y, angle + rng.choice((-1, 1)) * rng.uniform(0.5, 1.0), width * 0.7, left * 0.6)
            angle += rng.uniform(-0.55, 0.55)
    middle = size * 2
    for k in range(7):
        branch(middle, middle, k * 2 * np.pi / 7 + rng.uniform(-0.25, 0.25), 6, size * rng.uniform(1.25, 1.8))
    small = light.reshape(size, 4, size, 4).mean((1, 3))
    blur = small.copy()
    for _ in range(3):
        blur = (blur + np.roll(blur, 1, 0) + np.roll(blur, -1, 0) + np.roll(blur, 1, 1) + np.roll(blur, -1, 1)) / 5
    j, i = np.mgrid[0:size, 0:size]
    fade = np.clip(1.15 - np.hypot(i - size / 2 + 0.5, j - size / 2 + 0.5) / (size / 2), 0, 1) ** 0.7
    core, halo = small * fade, blur * fade
    rgb = np.array([70, 235, 160]) * (halo * 0.65 + core * 0.6)[..., None] + np.array([185, 255, 225]) * (core ** 2 * 0.55)[..., None]
    alpha = np.clip(rgb.max(-1), 0, 255)
    Image.fromarray(np.concatenate([np.clip(rgb, 0, 255), alpha[..., None]], -1).astype(np.uint8)).save(TEX / "entity" / "hela" / "crack.png", optimize=True)


def sky(name, smoke, glow, core, seed, size=256):
    """Smoke over the whole sky, lit from under the horizon: laid over the sky of Asgard, it lets its stars through where it is thin."""
    turns = [np.eye(3)]
    for axis, angle in ((0, 90), (0, -90), (0, 180), (2, 90), (2, -90)):
        c, s = np.cos(np.radians(angle)).round(), np.sin(np.radians(angle)).round()
        turns.append(np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == 0 else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
    line = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(line, line)
    picture = np.zeros((size * 2, size * 3, 4), np.uint8)
    for face, turn in enumerate(turns):
        d = np.stack([u, -np.ones_like(u), v], -1) @ turn.T
        d /= np.linalg.norm(d, axis=-1, keepdims=True)
        warp = np.stack([clouds(d * 1.8 + k * 13, seed + k, 4) for k in range(3)], -1) - 0.5
        n, m = clouds(d * 2.2 + warp * 2.4, seed + 5), clouds(d * np.array([5, 9, 5]) + warp * 3.0 + 4, seed + 9, 5)
        up = d[..., 1]
        low = np.exp(-(np.clip(up + 0.05, 0, 1) / 0.3) ** 1.2)                # where it burns
        vein = np.exp(-(np.abs(n - 0.5) / 0.028) ** 1.1) * smooth(0.42, 0.62, m)  # cracks between the clouds
        body_ = 0.35 + 0.95 * smooth(0.3, 0.72, n) * (0.55 + 0.75 * m)
        rgb = np.array(smoke, float) * body_[..., None]
        rgb = rgb + np.array(glow, float) * (low * (0.25 + 0.75 * m) * (0.5 + 0.9 * smooth(0.35, 0.7, n)))[..., None]
        rgb = rgb + np.array(core, float) * (vein * (0.25 + 0.75 * low))[..., None] * 0.85
        alpha = np.clip(0.7 + 0.3 * smooth(0.32, 0.56, n) + 0.3 * low, 0, 0.985)
        fx, fy = face % 3 * size, face // 3 * size
        picture[fy:fy + size, fx:fx + size] = np.concatenate([np.clip(rgb, 0, 255), alpha[..., None] * 255], -1)
    Image.fromarray(picture // 3 * 3).save(TEX / "environment" / f"{name}.png", optimize=True)


def loot():
    for name, more in (("dead_warrior", item("minecraft:gold_nugget", 2, 2, 5)), ("dead_archer", item("minecraft:arrow", 2, 2, 5))):
        dump(DATA / "loot_table" / "entities" / f"{name}.json", {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": [item("minecraft:bone", 3, 1, 2), more]}]})
    body("fenris", [item("minecraft:netherite_scrap", 1, 1, 2), item("minecraft:diamond", 1, 2, 4), item("minecraft:leather", 1, 4, 8)])
    # Her sword and her antlers go to each of those who beat her: nobody misses them because a friend struck last.
    body("hela", [item("minecraft:netherite_ingot", 1, 1, 2), item("mcu:vibranium_ingot", 1, 4, 7), item("minecraft:diamond", 1, 4, 8), item("minecraft:gold_ingot", 1, 8, 16)])


def tags():
    values = lambda *names: {"values": list(names)}
    dump(DATA / "tags" / "entity_type" / "hela_dead.json", values("mcu:dead_warrior", "mcu:dead_archer"))
    # The story may ask for them by their names or by these.
    dump(DATA / "tags" / "entity_type" / "hela.json", values("mcu:hela"))
    dump(DATA / "tags" / "entity_type" / "fenris.json", values("mcu:fenris"))


if __name__ == "__main__":
    sword()
    headdress()
    crack()
    sky("embers_green", (22, 38, 33), (30, 118, 78), (90, 255, 175), 210)
    sky("embers_red", (44, 24, 22), (196, 62, 22), (255, 166, 74), 330)
    loot()
    tags()
    print("hela written")
