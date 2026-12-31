"""The mechanical arms on somebody, drawn without starting the game from their own model and from where the game's own code puts them.

First:  MCU_OCTOPUS_PICTURES=1 ./gradlew test --tests '*ArmMotionTest'   -> build/octopus/frames.json, see OctopusPictures
Usage: python tools/preview_octopus.py                          -> build/octopus/<picture>.png and sheet.png
       python tools/preview_octopus.py --film rest walk wall    -> build/octopus/<film>.gif, at the pace of the game
       python tools/preview_octopus.py --icon                   -> build/octopus/icon.png
       python tools/preview_octopus.py --at walk 60 40 15 6     -> build/octopus/at.png: a film, its tick, then yaw, pitch and distance
"""
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build" / "octopus"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu"
PIXEL, NECK = 0.9375 / 16, 24.016
SUN = np.array([0.35, 0.85, -0.4]) / np.linalg.norm([0.35, 0.85, -0.4])
LINKS, KNUCKLE, SPREAD, FIRST, TAPER = 12, 1.0, 1.25, 3.0, 0.3         # ArmChain at rest, ArmClaw, ArmsMesh
AMBER, RED = np.array([255, 178, 66.]), np.array([255, 58, 34.])
BACK, FRONT, SIDE, TOP = 2.3, -2.3, 4.3, -0.3                            # HarnessFit, of a bare body
# picture, film, tick, yaw (0 from the front), pitch, distance, height looked at, suit
STILLS = [("rest_front", "rest", 60, 0, 8, 4.5, 1.35, None), ("rest_three_quarter", "rest", 60, 34, 12, 4.4, 1.35, None), ("rest_back", "rest", 130, 180, 10, 4.5, 1.35, None),
          ("rest_back_quarter", "rest", 130, 212, 16, 4.5, 1.35, None), ("over_a_suit", "rest", 130, 212, 16, 4.5, 1.35, "captain_america"), ("walk", "walk", 80, 66, 12, 4.8, 1.25, None),
          ("run", "run", 60, 84, 12, 6.0, 1.15, None), ("folded", "crouch", 80, 200, 16, 3.3, 0.85, None), ("wall", "wall", 84, 212, 14, 4.9, 1.2, None), ("wall_side", "wall", 100, 258, 8, 5.4, 1.2, None),
          ("fall", "fall", 45, 35, 6, 6.6, 1.9, None), ("carry", "carry", 100, 40, 12, 5.8, 0.9, None), ("strike", "strike", 24, 55, 12, 5.4, 1.2, None), ("reach", "reach", 60, 40, 12, 5.6, 1.1, None),
          ("limp", "limp", 48, 145, 20, 5.4, 0.8, None), ("rest_side", "rest", 60, 90, 8, 5.2, 1.35, None)]
# The higher they are carried, the further away; looked at under the feet, half way down.
STILLS += [("carry_4", "carry_4", 75, 38, 6, 8.2, -0.9, None), ("carry_8", "carry_8", 88, 38, 5, 13, -3.2, None), ("carry_12", "carry_12", 102, 38, 4, 16.5, -5.0, None), ("carry_16", "carry_16", 116, 38, 4, 22.5, -7.6, None)]
GROUNDED = ("rest", "walk", "run", "crouch", "limp", "strike", "reach", "stow")
FILMS = {"rest": (range(0, 200), 32, 12, 4.4, 1.4), "walk": (range(10, 140), 60, 12, 5.0, 1.25), "wall": (range(4, 156), 214, 12, 5.2, 1.25), "crouch": (range(6, 118), 150, 14, 5.0, 1.1), "strike": (range(8, 86), 50, 12, 5.8, 1.2),
         "carry": (range(4, 138), 40, 12, 6.2, 1.0), "reach": (range(8, 88), 40, 14, 5.8, 1.1), "limp": (range(4, 138), 140, 18, 5.8, 1.0), "fall": (range(2, 58), 40, 6, 7, 1.8), "run": (range(4, 78), 75, 10, 6.6, 1.25),
         "stow": (range(4, 146), 206, 14, 4.8, 1.35), "carry_16": (range(118, 262), 62, 4, 22, -7.1), "carry_4": (range(4, 222), 50, 8, 10, -1.0)}


# ------------------------------------------------------------------------------------------------ models

class Skin:
    def __init__(self, name, lit=None):
        folder = ASSETS / "textures" / "entity" / "suit"
        art = Image.open(folder / f"{name}.png").convert("RGBA")
        lights = Image.open(folder / f"{name}_emissive.png").convert("RGBA")
        self.art = np.asarray(art if lit else Image.alpha_composite(art, lights.resize(art.size, Image.NEAREST))).astype(float)
        self.light = np.asarray(lights).astype(float)


def euler(rot):
    """Around x, then y, then z, as the game does."""
    a, b, c = np.radians(rot)
    rx = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
    ry = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
    rz = np.array([[np.cos(c), -np.sin(c), 0], [np.sin(c), np.cos(c), 0], [0, 0, 1]])
    return rz @ ry @ rx


FACES = {"front": (lambda u, v: (u, v, 0), (0, 0, -1)), "back": (lambda u, v: (1 - u, v, 1), (0, 0, 1)), "right": (lambda u, v: (0, v, 1 - u), (-1, 0, 0)), "left": (lambda u, v: (1, v, u), (1, 0, 0)),
         "top": (lambda u, v: (u, 0, 1 - v), (0, -1, 0)), "bottom": (lambda u, v: (u, 1, 1 - v), (0, 1, 0))}


def rects(w, h, d):
    return {"top": (d, 0, w, d), "bottom": (d + w, 0, w, d), "right": (0, d, d, h), "front": (d, d, w, h), "left": (d + w, d, d, h), "back": (2 * d + w, d, w, h)}


def quads(boxes, size, mirror=False):
    """Corners (n, 4, 3), normals (n, 3) and places on the picture (n, 4, 2), 0 to 1, of the boxes of a part."""
    at, way, uv = [], [], []
    for b in boxes:
        dims, grow, m = np.array(b["size"], float), np.array(b.get("grow", (0, 0, 0)), float), euler(b.get("rotation", (0, 0, 0)))
        middle = np.array(b["from"], float) + dims / 2
        for face, (u, v, w, h) in rects(*dims).items():
            where, normal = FACES[face]
            corners = np.array([where(a, c) for a, c in ((0, 0), (1, 0), (1, 1), (0, 1))], float)
            at.append((corners - 0.5) * (dims + 2 * grow) @ m.T + middle)
            way.append(m @ np.array(normal, float))
            u, v = u + b["uv"][0], v + b["uv"][1]
            uv.append(np.array([(u, v), (u + w, v), (u + w, v + h), (u, v + h)]) / size)
    at, way = np.array(at), np.array(way)
    if mirror:
        at, way = at * (-1, 1, 1), way * (-1, 1, 1)
    return at, way, np.array(uv)


class Model:
    def __init__(self, name):
        data = json.loads((ASSETS / "suit_models" / f"{name}.json").read_text(encoding="utf-8"))
        size = np.array(data["texture_size"], float)
        self.parts = {}
        for slot, parts in data["slots"].items():
            for part, boxes in parts.items():
                self.parts.setdefault(part, []).append(quads(boxes, size))
                self.parts.setdefault(part + "'", []).append(quads(boxes, size, True))


def turned(q):
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)], [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def spin(axis, a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == "x" else np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


class Drawn:
    """Triangles in the pixels of a body, each with its picture or its colour."""

    def __init__(self):
        self.all = []

    def add(self, part, skin, m=np.eye(3), at=(0, 0, 0), light=None, cut=0, hole=None):
        """@param cut: nothing of it shows under that, along itself @param hole: where it goes through, and which way is out: what is behind that is drawn to it"""
        for p, n, uv in part:
            if cut:
                p = np.stack([p[..., 0], np.maximum(p[..., 1], cut), p[..., 2]], -1)
            p = p @ m.T + np.array(at, float)
            if hole is not None:
                p = np.where(((p - hole[0]) @ hole[1] < 0)[..., None], hole[0], p)
            self.all.append((p, n @ np.linalg.inv(m), uv, skin, light))

    def box(self, lo, hi, colour, m=np.eye(3), at=(0, 0, 0)):
        lo, hi = np.array(lo, float), np.array(hi, float)
        corners = np.array([[where(a, c) for a, c in ((0, 0), (1, 0), (1, 1), (0, 1))] for where, _ in FACES.values()], float)
        normals = np.array([n for _, n in FACES.values()], float)
        self.all.append(((lo + corners * (hi - lo)) @ m.T + np.array(at, float), normals @ m.T, None, colour, None))


def arm(out, model, skin, one, m=np.eye(3), at=np.zeros(3)):
    """@param m, at: how the body itself is turned, and where its neck is"""
    joints = np.array(one["joints"]).reshape(-1, 3)
    links = len(joints) - 1
    drawn = one.get("exit")
    hole = None if not drawn or not drawn[7] else (m @ np.array(drawn[:3]) + at, m @ np.array(drawn[3:6]))
    if drawn and drawn[6] >= 1:                                     # all in the harness
        return
    for i in range(links if links > 1 or one["hidden"][0] < 4.4 else 0):                                          # numbered from the claw: more of them come out of the harness
        k = links - 1 - i
        thin = 1 - TAPER * max(0, LINKS - 1 - k) / (LINKS - 1)
        cut = one["hidden"] if i == 0 else 0
        t = m @ turned(one["turns"][4 * i:4 * i + 4]) @ np.diag((thin, 1, thin))
        out.add(model.parts["link"], skin, t, m @ joints[i] + at, cut=cut)
        if k % 3 == 0:
            out.add(model.parts["ring"], skin, t, m @ joints[i] + at, cut=cut)
    hand, end = m @ turned(one["hand"]), m @ joints[-1] + at
    out.add(model.parts["wrist"], skin, hand, end, hole=hole)
    glow, anger = one["light"]
    out.add(model.parts["light"], skin, hand, end, (AMBER + (RED - AMBER) * anger) * glow, hole=hole)
    for k in range(3):
        turn = hand @ spin("y", k * 2 * math.pi / 3)
        first = turn @ spin("x", one["fingers"][0])
        knuckle = end + turn @ np.array([0, KNUCKLE, SPREAD])
        out.add(model.parts["finger"], skin, first, knuckle, hole=hole)
        out.add(model.parts["nail"], skin, first @ spin("x", one["fingers"][1]), knuckle + first @ np.array([0, FIRST, 0]), hole=hole)


def harness(out, model, skin, m=np.eye(3), at=np.zeros(3)):
    p = model.parts
    for part, where in (("spine", (0, 0, BACK)), ("belt_back", (0, 0, BACK)), ("belt_front", (0, 0, FRONT)), ("belt_side", (SIDE, 0, 0)), ("belt_side'", (-SIDE, 0, 0)), ("strap_front", (0, 0, FRONT)),
                        ("strap_front'", (0, 0, FRONT)), ("strap_top", (0, TOP, 0)), ("strap_top'", (0, TOP, 0)), ("strap_back", (0, 0, BACK)), ("strap_back'", (0, 0, BACK))):
        out.add(p[part], skin, m, m @ np.array(where, float) + at)


def body(out, frame, before, suit):
    """Somebody in overalls, or in a suit. @return how the trunk is turned, and where the neck is"""
    skin, cloth, dark, hair, shoe, ink = (198, 152, 122), (74, 82, 98), (56, 62, 76), (62, 44, 32), (40, 40, 44), (38, 44, 44)
    speed = min(1.0, 4 * math.dist(frame["body"][:3:2], before["body"][:3:2])) if before else 0
    swing = math.cos(frame["stride"] * 0.6662) * 1.4 * speed
    crouch = frame["crouch"]
    trunk, neck = spin("x", 0.5 if crouch else 0), np.array([0, 3.2 if crouch else 0, 0])
    heads, hips = np.array([0, 4.2 if crouch else 0, 0]), np.array([0, 12.2 if crouch else 12, 4 if crouch else 0])
    limbs = [("arm", s, spin("x", (0.4 if crouch else 0) - s * swing * 0.7), np.array([s * 5, 5.2 if crouch else 2, 0])) for s in (-1, 1)] + [("leg", s, spin("x", s * swing), hips + (s * 1.95, 0, 0)) for s in (-1, 1)]
    out.box((-4, -8, -4), (4, 0, 4), skin, at=heads)
    if not suit:
        out.box((-4.2, -8.2, -4.2), (4.2, -6, 4.2), hair, at=heads)
        out.box((-4.2, -6, 0.5), (4.2, -1.5, 4.2), hair, at=heads)
        for x in (-2.6, 1.2):
            out.box((x, -4.5, -4.06), (x + 1.4, -3.6, -3.9), ink, at=heads)
    out.box((-4, 0, -2), (4, 12, 2), cloth, trunk, neck)
    for limb, s, m, at in limbs:
        if limb == "arm":
            x0, x1 = (-3, 1) if s < 0 else (-1, 3)
            out.box((x0, -2, -2), (x1, 4, 2), cloth, m, at)
            out.box((x0, 4, -2), (x1, 10, 2), skin, m, at)
        else:
            out.box((-2, 0, -2), (2, 9.4, 2), dark, m, at)
            out.box((-2, 9.4, -2), (2, 12, 2), shoe, m, at)
    if suit:
        model, art = MODELS[suit]
        for part, m, at in (("head", np.eye(3), heads), ("body", trunk, neck)):
            out.add(model.parts[part], art, m, at)
        for limb, s, m, at in limbs:
            out.add(model.parts[limb + ("'" if s > 0 else "")], art, m, at)
    return trunk, neck


# ------------------------------------------------------------------------------------------------ pictures

MODELS, FRAMES = {}, {}


def load(*suits):
    for name in ("octopus_arms", *suits):
        if name and name not in MODELS:
            MODELS[name] = Model(name), Skin(name, name == "octopus_arms")
    if not FRAMES:
        FRAMES.update(json.loads((OUT / "frames.json").read_text()))


def camera(yaw, pitch, distance, target):
    a, b = math.radians(yaw), math.radians(pitch)
    ahead = np.array([math.sin(a) * math.cos(b), -math.sin(b), math.cos(a) * math.cos(b)])
    right = np.cross(ahead, (0, 1, 0))
    right /= np.linalg.norm(right)
    return np.array(target, float) - ahead * distance, np.array([right, np.cross(ahead, right), ahead])


def room(eye, axes, size, scale, wall, clear=9):
    """Slabs on the ground that stay where they are, and the wall that is held on to."""
    w, h = size
    gx, gy = np.meshgrid((np.arange(w) + 0.5 - w / 2) / scale, (np.arange(h) + 0.5 - h / 2) / scale)
    ray = np.stack([gx, gy, np.ones_like(gx)], -1) @ axes
    img, depth = np.empty((h, w, 3)), np.full((h, w), 1e9)
    img[:] = (58, 66, 75)

    def plane(axis, at, one, two, colour, keep, dim):
        down = ray[..., axis]
        far = np.where(np.abs(down) > 1e-4, (at - eye[axis]) / np.where(np.abs(down) > 1e-4, down, 1), -1)
        p, q = eye[one] + ray[..., one] * far, eye[two] + ray[..., two] * far
        seen = (far > 0.1) & keep(p, q) & (far < depth)
        edge = (np.abs(p - np.round(p)) < 0.022) | (np.abs(q - np.round(q)) < 0.022)
        slab = np.array(colour, float) * np.where(edge, 0.8, 1.0)[..., None] * np.where((np.floor(p) + np.floor(q)) % 2 == 0, 1.0, 0.95)[..., None]
        fade = np.exp(-np.clip(far - dim, 0, 60) / 9)[..., None]
        img[seen] = (img * (1 - fade) + slab * fade)[seen]
        depth[seen] = far[seen]
    plane(1, 0, 0, 2, (104, 110, 114), lambda p, q: np.ones_like(p, bool), clear)
    if wall is not None:
        plane(2, wall, 0, 1, (128, 116, 104), lambda p, q: (np.abs(p) < 3) & (q > 0), 12)
    return img, depth


def raster(img, depth, eye, axes, scale, points, normals, uv, skin, light):
    h, w = depth.shape
    facing = np.einsum("ij,ij->i", normals, points[:, 0] - eye) < 0
    p = (points - eye) @ axes.T
    ok = facing & (p[..., 2].min(1) > 0.05)
    for i in np.flatnonzero(ok):
        z = p[i, :, 2]
        x, y, inv = p[i, :, 0] / z * scale + w / 2, p[i, :, 1] / z * scale + h / 2, 1 / z
        if x.max() < 0 or x.min() > w or y.max() < 0 or y.min() > h:
            continue
        n = normals[i] / np.linalg.norm(normals[i])
        shine = 0.56 + 0.5 * max(0.0, float(n @ SUN)) + 0.12 * abs(float(n[0]))
        for k in ([0, 1, 2], [0, 2, 3]):
            ax, ay, ai = x[k], y[k], inv[k]
            area = (ax[1] - ax[0]) * (ay[2] - ay[0]) - (ax[2] - ax[0]) * (ay[1] - ay[0])
            x0, x1, y0, y1 = max(0, int(ax.min())), min(w, int(ax.max()) + 2), max(0, int(ay.min())), min(h, int(ay.max()) + 2)
            if abs(area) < 1e-6 or x0 >= x1 or y0 >= y1:
                continue
            gx, gy = np.arange(x0, x1)[None] + 0.5, np.arange(y0, y1)[:, None] + 0.5
            b = ((gx - ax[0]) * (ay[2] - ay[0]) - (ax[2] - ax[0]) * (gy - ay[0])) / area
            c = ((ax[1] - ax[0]) * (gy - ay[0]) - (gx - ax[0]) * (ay[1] - ay[0])) / area
            a = 1 - b - c
            hit = (a >= -1e-9) & (b >= -1e-9) & (c >= -1e-9)
            if not hit.any():
                continue
            d = 1 / np.where(hit, a * ai[0] + b * ai[1] + c * ai[2], 1)
            here, there = img[y0:y1, x0:x1], depth[y0:y1, x0:x1]
            wins = hit & (d < there + (0.004 if light is not None else 0))
            if uv is None:
                here[wins] = np.minimum(255, np.array(skin, float) * shine)
                there[wins] = d[wins]
                continue
            pic, t = skin.light if light is not None else skin.art, uv[i][k]
            u, v = ((a * ai[0] * t[0, m] + b * ai[1] * t[1, m] + c * ai[2] * t[2, m]) * d for m in (0, 1))
            texel = pic[np.clip((v * pic.shape[0]).astype(int), 0, pic.shape[0] - 1), np.clip((u * pic.shape[1]).astype(int), 0, pic.shape[1] - 1)]
            wins &= texel[..., 3] > 25
            here[wins] = np.minimum(255, texel[wins][:, :3] / 255 * light if light is not None else texel[wins][:, :3] * shine)
            there[wins] = d[wins]


def bloom(img, depth, eye, axes, scale, at, light):
    """The halo of the palm lights: ArmsMesh draws it with the glow of the reactors."""
    p = axes @ (at - eye)
    x, y, r = p[0] / p[2] * scale + img.shape[1] / 2, p[1] / p[2] * scale + img.shape[0] / 2, 0.13 / p[2] * scale
    x0, x1, y0, y1 = max(0, int(x - 3 * r)), min(img.shape[1], int(x + 3 * r)), max(0, int(y - 3 * r)), min(img.shape[0], int(y + 3 * r))
    if x0 >= x1 or y0 >= y1:
        return
    gx, gy = np.meshgrid(np.arange(x0, x1), np.arange(y0, y1))
    glow = 0.22 * np.exp(-((gx - x) ** 2 + (gy - y) ** 2) / r ** 2) * (depth[y0:y1, x0:x1] > p[2] - 0.35)
    img[y0:y1, x0:x1] = np.minimum(255, img[y0:y1, x0:x1] + light * glow[..., None])


def show(film, tick, yaw, pitch, distance, height, suit, size, finer=2, wall=None):
    load(suit)
    frames = FRAMES[film]
    frame = frames[tick]
    out = Drawn()
    trunk, neck = body(out, frame, frames[tick - 1] if tick else None, suit)
    model, skin = MODELS["octopus_arms"]
    harness(out, model, skin, trunk, neck)
    for one in frame["arms"]:
        arm(out, model, skin, one, trunk, neck)
    x, y, z, turn = frame["body"]
    low = 2 / 0.9375 if frame["crouch"] else 0
    c, s = math.cos(math.radians(turn)), math.sin(math.radians(turn))
    m = np.array([[c, 0, s], [0, -1, 0], [s, 0, -c]])
    lifted = 0 if film in GROUNDED else y
    eye, axes = camera(yaw, pitch, distance, (x, height + lifted, z))
    w, h = size[0] * finer, size[1] * finer
    scale = 1.7 * h / 2
    img, depth = room(eye, axes, (w, h), scale, wall, max(9, distance))
    for p, n, uv, art, light in sorted(out.all, key=lambda one: one[4] is not None):
        raster(img, depth, eye, axes, scale, p @ m.T * PIXEL + (x, y + (NECK - low) * PIXEL, z), n @ m.T, uv, art, light)
    for one in frame["arms"]:
        end = m @ (trunk @ (np.array(one["joints"][-3:]) + turned(one["hand"]) @ np.array([0, 1.8, 0])) + neck) * PIXEL + (x, y + (NECK - low) * PIXEL, z)
        bloom(img, depth, eye, axes, scale, end, (AMBER + (RED - AMBER) * one["light"][1]) * one["light"][0])
    return np.asarray(Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize(size, Image.BOX))


def alone(out, yaw, pitch, size, margin=0.03):
    """Nothing but that, filling a square: with what is empty around it."""
    m = np.diag((1.0, -1.0, -1.0))
    eye, axes = camera(yaw, pitch, 60, (0, 0, 0))
    faces = [(p @ m.T * PIXEL, n @ m.T, uv, art, light) for p, n, uv, art, light in out.all]
    seen = np.concatenate([(p.reshape(-1, 3) - eye) @ axes.T for p, *_ in faces])
    flat = seen[:, :2] / seen[:, 2:]
    low, high = flat.min(0), flat.max(0)
    scale = size * (1 - 2 * margin) / (high - low).max()
    axes = np.array([axes[0] - axes[2] * (low + high)[0] / 2, axes[1] - axes[2] * (low + high)[1] / 2, axes[2]])   # its middle in the middle
    img, depth = np.zeros((size, size, 3)), np.full((size, size), 1e9)
    for p, n, uv, art, light in sorted(faces, key=lambda one: one[4] is not None):
        raster(img, depth, eye, axes, scale, p, n, uv, art, light)
    return np.dstack([np.clip(img * 1.12, 0, 255), np.where(depth < 1e8, 255.0, 0)])


def folded():
    out = Drawn()
    harness(out, *MODELS["octopus_arms"])
    for one in FRAMES["crouch"][80]["arms"]:
        arm(out, *MODELS["octopus_arms"], {**one, "light": [1, 0]})
    return out


def curled():
    """One arm on a workbench, bent like a question mark."""
    joints, turns, at, way = [0.0, 0.0, 0.0], [], np.zeros(3), math.radians(-150)
    for i in range(LINKS):
        turns += [0, 0, math.sin(way / 2), math.cos(way / 2)]
        at = at + 4.4 * np.array([-math.sin(way), math.cos(way), 0])
        joints += list(at)
        way += math.radians(-8 if i < 4 else 31)
    out = Drawn()
    arm(out, *MODELS["octopus_arms"], {"joints": joints, "turns": turns, "hand": [0, 0, math.sin(way / 2), math.cos(way / 2)], "fingers": [math.radians(42), math.radians(-50)], "light": [1, 0]})
    return out


def icons(size=32):
    load()
    straps = Drawn()
    harness(straps, *MODELS["octopus_arms"])
    for name, what, yaw, pitch in (("octopus_arms", folded(), 0, 6), ("mechanical_arm", curled(), 200, 6), ("arm_harness", straps, 24, 14)):
        big = alone(what, yaw, pitch, (size - 2) * 12)
        big = np.pad(big, ((12, 12), (12, 12), (0, 0)))
        cells = big.reshape(size, 12, size, 12, 4)
        cover = (cells[..., 3] > 0).sum((1, 3))
        colour = (cells[..., :3] * (cells[..., 3:] > 0)).sum((1, 3)) / np.maximum(cover, 1)[..., None]
        # Two neighbours in three are as good as one: less of a grain.
        colour = colour * 0.7 + 0.3 * np.where(cover[..., None] > 0, np.mean([np.roll(colour, 1, 0), np.roll(colour, -1, 0)], 0), colour)
        body = cover > 52
        colour = np.clip((colour - 96) * 1.25 + 104, 0, 255)          # small things need more contrast
        around = np.zeros_like(body)
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            around |= np.roll(body, (dy, dx), (0, 1))
        img = np.zeros((size, size, 4), np.uint8)
        img[around & ~body] = (24, 26, 30, 255)
        img[body] = np.dstack([colour, np.full((size, size), 255)])[body].astype(np.uint8)
        Image.fromarray(img).save(ASSETS / "textures" / "item" / f"{name}.png")


def titled(img, title):
    out = Image.fromarray(img)
    try:
        font = ImageFont.truetype("arialbd.ttf", 18)
    except OSError:
        font = ImageFont.load_default(18)
    ImageDraw.Draw(out).text((8, 6), title, fill=(255, 255, 255), stroke_width=2, stroke_fill=(20, 24, 26), font=font)
    return out


def eyes(tick, size, finer=2):
    """What its wearer sees of them, in front of the slabs."""
    load()
    w, h = size[0] * finer, size[1] * finer
    scale = h / 2 / math.tan(math.radians(35))
    eye, axes = camera(180, 0, 0, (0, 1.62, 0))
    img, _ = room(eye, axes, (w, h), scale, None)
    depth, out, m = np.full((h, w), 1e9), Drawn(), np.diag((-1.0, -1.0, 1.0))
    for one in FRAMES["eyes"][tick]["arms"]:
        arm(out, *MODELS["octopus_arms"], one)
    for p, n, uv, art, light in sorted(out.all, key=lambda one: one[4] is not None):
        raster(img, depth, eye, axes, scale, p @ m.T * PIXEL + eye - np.array([0, 3.65 * PIXEL, 0]), n @ m.T, uv, art, light)
    x, y = w // 2, h // 2
    img[y - 1:y + 1, x - 9:x + 9] = img[y - 9:y + 9, x - 1:x + 1] = 235
    return np.asarray(Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize(size, Image.BOX))


def wall_of(film):
    return -0.35 if film == "wall" else None


def still(one):
    name, film, tick, yaw, pitch, far, high, suit = one
    img = show(film, tick, yaw, pitch, far, high, suit, (640, 640), 2, wall_of(film))
    titled(img, "aperçu hors du jeu").save(OUT / f"{name}.png")
    return name, img


def moment(job):
    film, tick, size = job
    _, yaw, pitch, far, high = FILMS[film]
    return show(film, tick, yaw, pitch, far, high, None, size, 2, wall_of(film))


def film(name, pool, size=(420, 420), colours=96, keeps=9):
    if name == "carry_16":                                          # small in the middle of it
        size = (600, 600)
    ticks = FILMS[name][0]
    pictures = [np.asarray(titled(p, "aperçu hors du jeu")) for p in pool.map(moment, [(name, t, size) for t in ticks], chunksize=4)]
    some = Image.fromarray(np.concatenate([p[::3, ::3] for p in pictures[::10]])).quantize(colours, Image.Quantize.MEDIANCUT)
    shades = np.array(some.getpalette()[:3 * colours]).reshape(-1, 3).astype(int)
    images, shown = [], None
    for p in pictures:
        now = np.asarray(Image.fromarray(p).quantize(palette=some, dither=Image.Dither.NONE)).copy()
        if shown is not None:                                       # what hardly changes stays as it was: that weighs nothing
            same = np.abs(shades[shown] - p.astype(int)).max(-1) < keeps
            now[same] = shown[same]
        shown = now
        images.append(Image.fromarray(now, "P"))
        images[-1].putpalette(some.getpalette())
    out = OUT / f"{name}.gif"
    images[0].save(out, save_all=True, append_images=images[1:], duration=50, loop=0)
    strip = [np.asarray(Image.fromarray(p).resize((280, 280))) for p in pictures[::max(1, len(pictures) // 12)]][:12]
    Image.fromarray(np.concatenate([np.concatenate(strip[i:i + 4], 1) for i in range(0, len(strip) // 4 * 4, 4)])).save(OUT / f"{name}-strip.png")
    print(out, len(pictures), "pictures", out.stat().st_size // 1024, "KB")


def main():
    args = sys.argv[1:]
    if args[:1] == ["--icon"]:                                      # the three of them, large, on the grey of a slot
        cells = [np.asarray(Image.open(ASSETS / "textures" / "item" / f"{n}.png").resize((384, 384), Image.NEAREST)) for n in ("octopus_arms", "mechanical_arm", "arm_harness")]
        slot = [np.where(c[..., 3:] > 0, c[..., :3], 139).astype(np.uint8) for c in cells]
        titled(np.concatenate(slot, 1), "aperçu hors du jeu").save(OUT / "icon.png")
        return
    if args[:1] == ["--at"]:
        name, tick, yaw, pitch, far = args[1], int(args[2]), *map(float, args[3:6])
        Image.fromarray(show(name, tick, yaw, pitch, far, 1.3, args[6] if len(args) > 6 else None, (900, 900), 2, wall_of(name))).save(OUT / "at.png")
        return
    if not args or args == ["first_person"]:
        load()
        titled(eyes(60, (960, 540)), "aperçu hors du jeu").save(OUT / "first_person.png")
        if args:
            return
    with ProcessPoolExecutor(6) as pool:
        if args[:1] == ["--film"]:
            for name in args[1:]:
                film(name, pool)
            return
        chosen = [one for one in STILLS if not args or one[0] in args]
        cells = [np.asarray(titled(np.asarray(Image.fromarray(img).resize((400, 400), Image.BOX)), name)) for name, img in pool.map(still, chosen)]
        while len(cells) % 4:
            cells.append(np.zeros_like(cells[0]))
        Image.fromarray(np.concatenate([np.concatenate(cells[i:i + 4], 1) for i in range(0, len(cells), 4)])).save(OUT / "sheet.png")


if __name__ == "__main__":
    main()
