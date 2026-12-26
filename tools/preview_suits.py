"""Worn suits seen from the front, three quarters, side and back, without starting the game.

Usage: python tools/preview_suits.py mark3 mark7 [...]   -> build/suits.png, one row per suit
"""
import sys

import numpy as np
from PIL import Image

import gen_suit_models as suits

SCALE, W, H = 11, 24, 36        # pixels per unit; units of one view
LIGHT = {"front": 1.0, "right": 0.82, "left": 0.82, "back": 1.0, "top": 1.1, "bottom": 0.6}


def turn(points, degrees):
    """Same order as the game: around x, then y, then z."""
    a, b, c = np.radians(degrees)
    rx = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
    ry = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
    rz = np.array([[np.cos(c), -np.sin(c), 0], [np.sin(c), np.cos(c), 0], [0, 0, 1]])
    return points @ (rz @ ry @ rx).T


def cloud(boxes):
    """Every pixel of every face as a few points in space, with its colour."""
    points, colours = [], []
    for b in boxes:
        size, pos, grow = (np.array(v, float) for v in (b.size, b.pos, b.grow))
        w, h, d = size
        for face, art in b.tex.items():
            fine = np.repeat(np.repeat(art, 5, 0), 5, 1)
            rows, cols = fine.shape[:2]
            if not rows or not cols:
                continue
            v, u = np.meshgrid((np.arange(rows) + .5) / rows, (np.arange(cols) + .5) / cols, indexing="ij")
            zero, one = np.zeros_like(u), np.ones_like(u)
            x, y, z = {"front": (u, v, zero), "back": (1 - u, v, one), "right": (zero, v, 1 - u), "left": (one, v, u),
                       "top": (u, zero, 1 - v), "bottom": (u, one, 1 - v)}[face]
            p = (np.stack([x, y, z], -1).reshape(-1, 3) - .5) * (size + 2 * grow)
            p = turn(p, b.rot or (0, 0, 0)) + pos + size / 2
            c = fine.reshape(-1, 4).copy()
            c[(c == suits.REACTOR_OFF).all(-1)] = suits.ARC
            c[:, :3] *= LIGHT[face]
            keep = c[:, 3] > 0
            for px, py, side in suits.PIVOTS[b.part]:
                points.append(p[keep] * (side, 1, 1) + (px, py, 0))
                colours.append(c[keep, :3])
    return np.concatenate(points), np.concatenate(colours)


def wearer():
    """A bare body under the costumes that leave some of it to see."""
    skin, shirt, hair = (190, 145, 115, 255), (92, 96, 104, 255), (70, 48, 34, 255)

    def head(face, x, y, w, h):
        if face == "top" or y < (4 if face == "front" else 10):
            return hair
        return (245, 245, 245, 255) if face == "front" and y in (8, 9) and x in (2, 3, 12, 13) else (50, 60, 90, 255) if face == "front" and y in (8, 9) and x in (4, 5, 10, 11) else skin
    plain = lambda colour: lambda face, x, y, w, h: colour
    return [suits.Box("head", -4, -8, -4, 8, 8, 8, head), suits.Box("body", -4, 0, -2, 8, 12, 4, plain(shirt)),
            suits.Box("arm", -3, -2, -2, 4, 12, 4, plain(skin)), suits.Box("leg", -2, 0, -2, 4, 12, 4, plain(shirt))]


def view(points, colours, yaw):
    p = turn(points, (0, yaw, 0))
    x, y = ((p[:, 0] + W / 2) * SCALE).astype(int), ((p[:, 1] + 10) * SCALE).astype(int)
    ok = (x >= 0) & (x < W * SCALE) & (y >= 0) & (y < H * SCALE)
    order = np.argsort(-p[ok, 2], kind="stable")                # the nearest last
    img = np.full((H * SCALE, W * SCALE, 3), 122, np.uint8)
    img[y[ok][order], x[ok][order]] = np.clip(colours[ok][order], 0, 255)
    return img


if __name__ == "__main__":
    rows = []
    for name in sys.argv[1:]:
        boxes = [b for bs in suits.SUITS[name]().values() for b in bs] + wearer()
        suits.paint_boxes(name, boxes)
        points, colours = cloud(boxes)
        rows.append(np.concatenate([view(points, colours, yaw) for yaw in (0, 40, 90, 180)], 1))
    out = suits.ROOT / "build" / "suits.png"
    Image.fromarray(np.concatenate(rows)).save(out)
    print(out)
