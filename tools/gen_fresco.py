"""The wall of the crypt of Tønsberg: the tree of the world within the serpent, cut in stone, five blocks by four, 32 pixels a block.
What glows through its cracks, and the eye of the serpent, are pictures of their own, laid over it and always lit.

Usage: python tools/gen_fresco.py [<picture of the whole wall>]
"""
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from gen_hero_assets import ASSETS, dump

TEX = ASSETS / "textures" / "block"
WIDE, HIGH, B = 5, 4, 32
W, H, K = WIDE * B, HIGH * B, 4                      # drawn four times bigger
MID = (80, 62)
RING, BODY = 49, 7
HEAD = 0.80                                          # where the serpent bites its tail, in radians below the east
DOOR = (2 * B, B, 3 * B, 3 * B)                      # what opens: two blocks, one above the other
random.seed(1942)


class Relief:
    """Heights from 0 to 1, each shape rounded by its own blur and laid over the ones before."""

    def __init__(self):
        self.h = np.full((H * K, W * K), 0.30)

    def add(self, paint, height, soft=1.0, under=None):
        image = Image.new("L", (W * K, H * K), 0)
        paint(ImageDraw.Draw(image))
        mask = np.asarray(image.filter(ImageFilter.GaussianBlur(soft * K)), float) / 255
        sharp = np.asarray(image, float) / 255
        rise = height * (0.55 + 0.45 * np.clip(mask * 1.6 - 0.6, 0, 1))
        self.h = np.where(sharp > 0.5, np.maximum(self.h * 0.0 + rise, self.h * 0.35 + rise * 0.65), self.h)

    def cut(self, paint, depth, soft=0.4):
        image = Image.new("L", (W * K, H * K), 0)
        paint(ImageDraw.Draw(image))
        self.h -= depth * np.asarray(image.filter(ImageFilter.GaussianBlur(soft * K)), float) / 255


def stroke(d, points, w0, w1):
    """A line that gets thinner, as a chain of discs."""
    total = sum(math.dist(a, b) for a, b in zip(points, points[1:])) or 1
    gone = 0
    for a, b in zip(points, points[1:]):
        n = max(1, int(math.dist(a, b) * 2))
        for i in range(n + 1):
            t = i / n
            x, y = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
            r = (w0 + (w1 - w0) * (gone + math.dist(a, b) * t) / total) / 2 * K
            d.ellipse([x * K - r, y * K - r, x * K + r, y * K + r], fill=255)
        gone += math.dist(a, b)


def curve(p0, p1, p2, n=14):
    return [((1 - t) ** 2 * p0[0] + 2 * t * (1 - t) * p1[0] + t * t * p2[0], (1 - t) ** 2 * p0[1] + 2 * t * (1 - t) * p1[1] + t * t * p2[1]) for t in (i / n for i in range(n + 1))]


def around(a, r=RING):
    return MID[0] + math.cos(a) * r, MID[1] + math.sin(a) * r


LEAVES = []


def branches():
    """Two mirrored halves, as a carver would, each branch curling at its end."""
    out = []
    for side in (-1, 1):
        for start, reach, up, w in ((66, 25, 42, 4.6), (58, 35, 31, 4.2), (50, 24, 18, 3.6), (46, 11, 12, 3.2), (70, 36, 52, 3.4)):
            p0 = (80 + side * 2, start)
            p2 = (80 + side * reach, up)
            p1 = (80 + side * reach * 0.85, start - 2)
            out.append((curve(p0, p1, p2), w, 1.6))
            for t, turn in ((0.55, -1), (0.8, 1)):
                q = curve(p0, p1, p2)[int(14 * t)]
                end = (q[0] + side * 6 * (1 if turn < 0 else 0.2), q[1] - 6 * (1 if turn > 0 else 0.45))
                out.append((curve(q, (q[0] + side * 3, q[1]), end), 1.9, 1.2))
                LEAVES.append((*end, side))
            LEAVES.append((*p2, side))
    return out


def roots():
    out = []
    for side in (-1, 1):
        for reach, down, w in ((30, 101, 4.4), (19, 106, 3.8), (7, 109, 3.4)):
            out.append((curve((80 + side * 3, 86), (80 + side * reach * 0.35, down - 4), (80 + side * reach, down)), w, 1.8))
    return out


def rune(d, x, y, kind, s=1.0):
    marks = ([(0, 0, 0, 6), (0, 0, 3, 2), (0, 3, 3, 5)], [(0, 0, 0, 6), (0, 1, 3, 3)], [(1, 0, 1, 6), (0, 2, 3, 0)], [(0, 0, 0, 6), (3, 0, 3, 6), (0, 2, 3, 4)],
             [(0, 0, 3, 6), (3, 0, 0, 6)], [(1, 0, 1, 6), (1, 0, 3, 2), (1, 0, -1, 2)], [(0, 0, 0, 6), (0, 0, 3, 3), (3, 3, 0, 6)], [(0, 6, 0, 0), (0, 0, 3, 2), (3, 2, 3, 6)])[kind % 8]
    for a, b, c, e in marks:
        d.line([(x + a * s) * K, (y + b * s) * K, (x + c * s) * K, (y + e * s) * K], fill=255, width=int(1.1 * K))


def relief():
    r = Relief()
    # A frame, runes along it.
    r.add(lambda d: [d.rectangle([0, 0, W * K, 9 * K], fill=255), d.rectangle([0, (H - 9) * K, W * K, H * K], fill=255),
                     d.rectangle([0, 0, 9 * K, H * K], fill=255), d.rectangle([(W - 9) * K, 0, W * K, H * K], fill=255)], 0.62, 1.2)
    r.cut(lambda d: [d.rectangle([k * K, k * K, (W - k) * K, (H - k) * K], outline=255, width=int(0.9 * K)) for k in (1, 8)], 0.18)

    def runes(d):
        for i in range(24):
            rune(d, 11 + i * 5.9, 1.9, i * 5 + 3)
            rune(d, 11 + i * 5.9, H - 7.6, i * 3 + 1)
        for i in range(14):
            rune(d, 3, 13 + i * 7.4, i * 7 + 2)
            rune(d, W - 6, 13 + i * 7.4, i * 5 + 4)
    r.cut(runes, 0.32, 0.25)
    # A sun, a moon, and a knot in each corner below.
    r.add(lambda d: d.ellipse([15 * K, 14 * K, 31 * K, 30 * K], fill=255), 0.62, 1.6)
    r.add(lambda d: [stroke(d, [(23 + math.cos(a) * 9.5, 22 + math.sin(a) * 9.5), (23 + math.cos(a) * 12, 22 + math.sin(a) * 12)], 1.6, 1) for a in (i * math.pi / 5 for i in range(10))], 0.5, 0.6)
    r.cut(lambda d: d.ellipse([18.5 * K, 17.5 * K, 27.5 * K, 26.5 * K], outline=255, width=K), 0.2)

    def moon(d):
        d.ellipse([129 * K, 13 * K, 146 * K, 30 * K], fill=255)
        d.ellipse([125 * K, 11 * K, 140 * K, 26 * K], fill=0)
    r.add(moon, 0.62, 1.4)
    for x in (22, W - 22):
        for turn in range(3):
            a = turn * 2 * math.pi / 3 - math.pi / 2
            c = (x + math.cos(a) * 4.4, 106 + math.sin(a) * 4.4)
            r.add(lambda d, c=c: d.ellipse([(c[0] - 5.6) * K, (c[1] - 5.6) * K, (c[0] + 5.6) * K, (c[1] + 5.6) * K], outline=255, width=int(2 * K)), 0.52 + turn * 0.05, 0.6)
    # Under the roots, three wells.
    for x in (52, 80, 108):
        r.cut(lambda d, x=x: d.ellipse([(x - 4) * K, 107 * K, (x + 4) * K, 112 * K], fill=255), 0.16)
    # The tree.
    for points, w0, w1 in roots():
        r.add(lambda d: stroke(d, points, w0, w1), 0.66, 1.0)
    for points, w0, w1 in branches():
        r.add(lambda d: stroke(d, points, w0, w1), 0.7, 0.9)
    r.add(lambda d: stroke(d, [(80, 96), (79, 84), (81, 70), (80, 56), (80, 40)], 15, 5), 0.86, 2.4)
    r.cut(lambda d: [d.line([(80 + o + math.sin(y / 5 + o) * 0.8) * K if i % 2 == 0 else 0 for i in range(0)] or [(76 + o * 2.2) * K, 92 * K, (77.5 + o * 1.6 + (o % 2)) * K, 60 * K], fill=255, width=int(0.8 * K)) for o in range(4) for y in (0,)], 0.16, 0.3)
    for x, y, side in LEAVES:
        r.add(lambda d: d.polygon([((x + a) * K, (y + b) * K) for a, b in ((-side * 2.6, 1.4), (0, -2.8), (side * 3.4, -2.2), (side * 1.4, 2.4))], fill=255), 0.8, 0.7)
    # The serpent goes over all of it, and holds its own tail.
    body = [around(HEAD + 0.16 + (2 * math.pi - 0.2) * i / 120) for i in range(121)]
    r.add(lambda d: stroke(d, body, BODY + 0.6, BODY - 3), 0.84, 1.8)

    def scales(d):
        for i in range(120):
            a = HEAD + 0.3 + (2 * math.pi - 0.42) * i / 120
            x, y = around(a, RING + (1.6 if i % 2 else -1.6))
            d.arc([(x - 2.2) * K, (y - 2.2) * K, (x + 2.2) * K, (y + 2.2) * K], math.degrees(a) + 20, math.degrees(a) + 160, fill=255, width=int(0.8 * K))
    r.cut(scales, 0.2, 0.25)
    hx, hy = around(HEAD)
    way = HEAD - math.pi / 2                          # the way it looks
    fx, fy = math.cos(way), math.sin(way)
    sx, sy = -fy, fx

    def head(d):
        d.polygon([((hx + fx * a + sx * b) * K, (hy + fy * a + sy * b) * K) for a, b in ((-8, -3.4), (-3, -7), (4, -6.4), (12, -2.6), (13, 1), (9, 3.4), (2, 6.4), (-5, 5.4))], fill=255)
    r.add(head, 0.97, 1.8)
    r.cut(lambda d: d.line([((hx + fx * a + sx * b) * K, (hy + fy * a + sy * b) * K) for a, b in ((13, 0.2), (7, 1.6), (2, 3.4))], fill=255, width=int(1.1 * K)), 0.4, 0.3)
    eye = (hx + fx * 2.5 - sx * 2.4, hy + fy * 2.5 - sy * 2.4)
    r.cut(lambda d: d.ellipse([(eye[0] - 2) * K, (eye[1] - 2) * K, (eye[0] + 2) * K, (eye[1] + 2) * K], fill=255), 0.4, 0.3)
    return r.h, eye


def noise(shape, size, seed):
    rng = np.random.default_rng(seed)
    small = rng.random((shape[0] // size + 2, shape[1] // size + 2))
    big = Image.fromarray((small * 255).astype(np.uint8)).resize((shape[1], shape[0]), Image.BICUBIC)
    return np.asarray(big, float) / 255 - 0.5


def paint(h):
    small = np.asarray(Image.fromarray((np.clip(h, 0, 1) * 65535).astype(np.uint32).astype(np.int32), "I").resize((W, H), Image.BOX), float) / 65535
    dy, dx = np.gradient(small)
    light = 0.5 - (dx * 0.8 + dy * 1.0) * 5.5         # from the top left
    blurred = np.asarray(Image.fromarray((small * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(3)), float) / 255
    hollow = np.clip((small - blurred) * 1.8, -0.4, 0.25)
    grain = noise((H, W), 2, 3) * 0.10 + noise((H, W), 9, 4) * 0.14 + (np.random.default_rng(5).random((H, W)) - 0.5) * 0.07
    # The joints of the big stones it is cut in.
    joint = np.zeros((H, W))
    for y in range(HIGH):
        joint[y * B + B - 1, :] += 0.13
        for x in range(WIDE):
            joint[y * B:(y + 1) * B, (x * B + (B // 2 if y % 2 else 0)) % W] += 0.10
    v = np.clip(0.18 + (light - 0.5) * 0.9 + small * 0.42 + hollow + grain - joint, 0.02, 1)
    v = np.round(v * 13) / 13                         # as many greys as a painter would mix
    low, mid, high = np.array([30, 33, 42]), np.array([101, 104, 110]), np.array([186, 186, 178])
    t = v[..., None]
    c = np.where(t < 0.5, low + (mid - low) * t * 2, mid + (high - mid) * (t * 2 - 1))
    # What is left of the gold on the leaves, the sun and the moon.
    gold = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(gold)
    for x, y, _ in LEAVES:
        d.ellipse([x - 3.4, y - 3.4, x + 3.4, y + 3.4], fill=255)
    d.ellipse([13, 12, 33, 32], fill=200)
    d.ellipse([128, 12, 147, 31], fill=200)
    worn = np.clip(np.asarray(gold, float) / 255 * (0.55 + noise((H, W), 4, 8) * 1.5), 0, 0.8) * (small > 0.42)
    c = c * (1 - worn[..., None]) + (np.array([214, 160, 62]) * (0.35 + v[..., None] * 0.95)) * worn[..., None]
    return np.clip(c, 0, 255).astype(np.uint8)


def glow(eye):
    """Thin cracks: around what opens, then away from it."""
    out = np.zeros((H, W, 4), np.uint8)

    def dot(x, y, bright):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < W and 0 <= y < H:
            colour = (214, 246, 255) if bright > 0.8 else (104, 206, 255) if bright > 0.45 else (38, 118, 214)
            if out[y, x, 3] == 0 or sum(out[y, x, :3]) < sum(colour):
                out[y, x] = (*colour, 255)

    def crack(x, y, a, length, bright):
        for i in range(length):
            dot(x, y, bright * (1 - i / length) + 0.05)
            a += random.uniform(-0.7, 0.7) * 0.6
            x, y = x + math.cos(a), y + math.sin(a)
            if i > 4 and random.random() < 0.07:
                crack(x, y, a + random.choice((-0.9, 0.9)), length // 3, bright * 0.7)
    x0, y0, x1, y1 = DOOR
    for y in range(y0, y1):
        for x in (x0, x1 - 1):
            if random.random() < 0.9:
                dot(x + (1 if x == x0 else -1) * (random.random() < 0.25), y, 0.95 if random.random() < 0.6 else 0.5)
    for x in range(x0, x1):
        for y in (y0, y1 - 1):
            if random.random() < 0.85:
                dot(x, y, 0.9 if random.random() < 0.5 else 0.5)
    for x, y, a, n in ((x0, 44, 3.4, 26), (x0, 70, 2.9, 34), (x0, 92, 2.4, 24), (x1, 40, -0.6, 30), (x1, 62, 0.1, 24), (x1, 88, 0.7, 30), (72, y0, -1.9, 18), (90, y0, -1.2, 16), (74, y1, 1.9, 20), (88, y1, 1.3, 18)):
        crack(x, y, a, n, 0.85)
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            if math.hypot(dx, dy) < 2.1:
                dot(eye[0] + dx, eye[1] + dy, 1 if math.hypot(dx, dy) < 1.2 else 0.6)
    return out


def face(name, glows, frame=False):
    """A block of the wall, seen from the north side when it looks north."""
    stone = "minecraft:block/deepslate_tiles"
    faces = lambda front: {side: {"texture": "#front" if side == "north" and front else "#stone", "cullface": side} for side in ("north", "south", "east", "west", "up", "down")}
    data = {"parent": "block/block", "textures": {"particle": stone, "stone": stone, "front": f"mcu:block/{name}", "glow": f"mcu:block/{name}_glow"}}
    if not frame:
        data["elements"] = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces(True)}]
        if glows:
            data["elements"].append({"from": [0, 0, -0.01], "to": [16, 16, 0], "shade": False, "light_emission": 15, "faces": {"north": {"texture": "#glow"}}})
        return data
    # Open: only its edges are left, on both sides.
    data["elements"] = []
    for x0, x1 in ((0, 1.5), (14.5, 16)):
        data["elements"].append({"from": [x0, 0, 0], "to": [x1, 16, 16], "faces": {s: {"texture": "#front" if s == "north" else "#stone"} for s in ("north", "south", "east", "west", "up", "down")}})
        if glows:
            data["elements"].append({"from": [x0, 0, -0.01], "to": [x1, 16, 0], "shade": False, "light_emission": 15, "faces": {"north": {"texture": "#glow"}}})
    return data


def main():
    heights, eye = relief()
    whole, light = paint(heights), glow(eye)
    TEX.mkdir(parents=True, exist_ok=True)
    for row in range(HIGH):                           # from the ground up
        for col in range(WIDE):
            part = row * WIDE + col
            y, x = (HIGH - 1 - row) * B, col * B
            Image.fromarray(whole[y:y + B, x:x + B]).save(TEX / f"world_tree_{part}.png", optimize=True)
            bright = light[y:y + B, x:x + B]
            glows = bright[..., 3].any()
            if glows:
                Image.fromarray(bright, "RGBA").save(TEX / f"world_tree_{part}_glow.png", optimize=True)
            for name, frame in (("", False), ("_open", True)):
                if frame and part not in (WIDE + 2, 2 * WIDE + 2):
                    continue
                data = face(f"world_tree_{part}", glows, frame)
                if not glows:
                    del data["textures"]["glow"]
                dump(ASSETS / "models" / "block" / f"world_tree_{part}{name}.json", data)
    # What opens slides into the wall, half to each side: a little smaller than the stones it goes into.
    for part in (WIDE + 2, 2 * WIDE + 2):
        for name, x0, x1 in (("low", 0, 8), ("high", 8, 16)):
            data = face(f"world_tree_{part}", True)
            for element in data["elements"]:
                element["from"], element["to"] = [x0, element["from"][1], element["from"][2] + 0.3], [x1, 16, 0.3 if element["to"][2] == 0 else 15.7]
                for side in element["faces"].values():
                    side.pop("cullface", None)
            dump(ASSETS / "models" / "block" / f"world_tree_{part}_{name}.json", data)
    if len(sys.argv) > 1:
        image = Image.fromarray(whole).convert("RGBA")
        image.alpha_composite(Image.fromarray(light, "RGBA"))
        image.resize((W * 7, H * 7), Image.NEAREST).save(Path(sys.argv[1]))


if __name__ == "__main__":
    main()
