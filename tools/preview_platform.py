"""The suit-up platform at work, drawn without starting the game from its own models and from where the rig puts them.

First:  MCU_PLATFORM_PICTURES=1 ./gradlew test --tests '*Platform*Test'   -> build/platform/frames.json, mark1.json and mark3.json
Usage: python tools/preview_platform.py              -> build/platform/sheet.png, rough.png and each picture by itself
       python tools/preview_platform.py --film       -> build/platform/film.gif, at the pace of the game
       python tools/preview_platform.py --at 60 40 20 7   -> build/platform/at.png: a beat, then yaw, pitch and distance

The suits are the very faces that PlatformPlates draws in the game.
"""
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build" / "platform"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu"
PIXEL = 0.9375 / 16
FILM, FINER = (480, 540), 2
BEATS, STILL = 160, 24
COLOURS, KEEPS = 72, 11                             # of the film: how many, and what change is not worth a pixel
SUN = np.array([0.35, 0.85, -0.4]) / np.linalg.norm([0.35, 0.85, -0.4])
CORNERS = {"north": ((1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)), "south": ((0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)),
           "west": ((0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)), "east": ((1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)),
           "up": ((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)), "down": ((0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0))}
WAY = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
INK = (38, 44, 44)
# beat, yaw (0 from the entrance), pitch, distance, height looked at, title, somebody on it
SHEET = [(0, 0, 66, 5.6, 0.0, "1. au repos, d'en haut", False), (0, 28, 20, 4.6, 0.25, "2. au repos, à hauteur de joueur", False),
         (17, 24, 22, 5.0, 0.75, "3. réveil", True), (41, 20, 15, 4.2, 0.8, "4. bottes et jambes", True),
         (62, 22, 13, 4.2, 1.0, "5. torse", True), (84, 14, 13, 4.2, 1.0, "6. bras", True),
         (124, 20, 11, 4.0, 1.15, "7. casque", True), (160, 24, 10, 4.0, 0.95, "8. terminé", True)]


# ------------------------------------------------------------------------------------------------ what is drawn

class Things:
    """Models as lists of faces: corners, normal, skin, texture corners, whether it is lit."""

    def __init__(self):
        self.models, self.arts = {}, {}

    def model(self, name):
        if name in self.models:
            return self.models[name]
        data, faces = json.loads((ASSETS / "models" / "block" / "platform" / f"{name}.json").read_text(encoding="utf-8")), []
        for one in data["elements"]:
            lo, hi = np.array(one["from"]) / 16, np.array(one["to"]) / 16
            for side, face in one["faces"].items():
                skin = data["textures"][face["texture"][1:]].split("/")[-1]
                if skin not in self.arts:
                    self.arts[skin] = np.asarray(Image.open(ASSETS / "textures" / "block" / f"{skin}.png").convert("RGBA")).astype(float)
                u1, v1, u2, v2 = np.array(face["uv"]) / 16
                faces.append((lo + (hi - lo) * np.array(CORNERS[side]), np.array(WAY[side], float), skin,
                              np.array([(u1, v1), (u2, v1), (u2, v2), (u1, v2)]), "light_emission" in one))
        self.models[name] = faces
        return faces


class Suit:
    """Its boxes, and where each of them is at each half beat."""

    def __init__(self, name, things):
        data = json.loads((OUT / f"{name}.json").read_text())
        self.beats, self.parts = data["beats"], []
        entity = ASSETS / "textures" / "entity"
        art = Image.open(entity / "suit" / f"{name}.png").convert("RGBA")
        lights = Image.open(entity / "suit" / f"{name}_emissive.png").convert("RGBA").resize(art.size, Image.NEAREST)
        things.arts[f"suit_{name}"] = np.asarray(Image.alpha_composite(art, lights)).astype(float)
        things.arts["suit_lining"] = np.asarray(Image.open(entity / "suit_lining.png").convert("RGBA")).astype(float)
        for part in data["parts"]:
            skin = "suit_lining" if part["lining"] else f"suit_{name}"
            self.parts.append([(np.array(at)[:, :3], np.array(normal), skin, np.array(at)[:, 3:], False) for normal, *at in part["faces"]])

    def at(self, beat):
        return [face for i, *m in self.beats[int(round(beat * 2))] for face in moved(self.parts[i], matrix(m))]


def matrix(flat):
    return np.array(flat).reshape(3, 4)


def moved(faces, m):
    return [(at @ m[:, :3].T + m[:, 3], m[:, :3] @ normal, skin, uv, lit) for at, normal, skin, uv, lit in faces]


def block(lo, hi, colour):
    """A box of a body, in its pixels."""
    lo, hi = np.array(lo, float), np.array(hi, float)
    return [((lo + (hi - lo) * np.array(corners)) * PIXEL, np.array(WAY[side], float), colour, None, False) for side, corners in CORNERS.items()]


def body(arms):
    """Somebody in overalls."""
    skin, cloth, dark, hair, shoe = (198, 152, 122), (74, 82, 98), (56, 62, 76), (62, 44, 32), (40, 40, 44)
    out = block((-3.9, 24, -4), (3.9, 31.9, 4), skin) + block((-4, 29.8, -4.1), (4, 32, 4.1), hair) + block((-4, 25, 0.5), (4, 29.8, 4.1), hair)
    for x in (-2.6, 1.2):
        out += block((x, 27.6, -4.08), (x + 1.4, 28.5, -4), INK)
    out += block((-4, 12, -2), (4, 24, 2), cloth)
    for x in (-3.9, 0.3):
        out += block((x, 2.6, -2), (x + 3.6, 12, 2), dark) + block((x, 0.15, -2), (x + 3.6, 2.6, 2), shoe)
    for s, m in ((1, arms[0]), (-1, arms[1])):
        x0, x1 = sorted((s * 4.5, s * 8))
        out += moved(block((x0, 18, -2), (x1, 24, 2), cloth) + block((x0, 12, -2), (x1, 18, 2), skin), matrix(m))
    return out


def scene(data, things, suit, beat, wearer, rough_=False):
    frame, faces = data["beats"][int(round(beat * 2))], []
    for name, m in data["floor"] + frame["models"]:
        own = f"rough_{name}"                                       # as PlatformParts chooses them
        faces += moved(things.model(own if rough_ and (ASSETS / "models" / "block" / "platform" / f"{own}.json").exists() else name), matrix(m))
    if wearer:
        faces += body(frame["arms"])
    faces += suit.at(beat)
    return faces, frame


# ------------------------------------------------------------------------------------------------ how it is drawn

def camera(yaw, pitch, distance, height):
    """Where the eye is, and its axes: right, down, ahead."""
    a, b = math.radians(yaw), math.radians(pitch)
    ahead = np.array([math.sin(a) * math.cos(b), -math.sin(b), math.cos(a) * math.cos(b)])
    right = np.cross(ahead, (0, 1, 0))
    right /= np.linalg.norm(right)
    return np.array([0, height, 0]) - ahead * distance, np.array([right, np.cross(ahead, right), ahead])


def room(eye, axes, size, scale, plain):
    """A bare floor of large slabs in a dim room; plain for the film, whose every picture would weigh too much."""
    w, h = size
    gx, gy = np.meshgrid((np.arange(w) + 0.5 - w / 2) / scale, (np.arange(h) + 0.5 - h / 2) / scale)
    ray = np.stack([gx, gy, np.ones_like(gx)], -1) @ axes
    img = np.empty((h, w, 3))
    img[:] = (62, 70, 78)
    ground = ray[..., 1] < -1e-3
    far = (-0.125 - eye[1]) / np.where(ground, ray[..., 1], -1e-3)
    x, z = eye[0] + ray[..., 0] * far, eye[2] + ray[..., 2] * far
    edge = np.minimum(np.abs(x - np.round(x)), np.abs(z - np.round(z))) < 0.02
    slab = np.array([98, 104, 108.]) * np.where(edge, 0.82, 1.0)[..., None]
    fade = np.exp(-np.clip(np.hypot(x, z) - 3, 0, 60) / 5)[..., None]
    img[ground] = (img * (1 - fade) + slab * fade)[ground]
    if plain:
        img[:] = (70, 77, 84)
    return img, np.where(ground & (np.maximum(np.abs(x), np.abs(z)) > 2.5), far, 1e9)


def is_glass(face):
    return isinstance(face[2], str) and face[2].endswith("glass")


def draw(faces, things, view, size, zoom=1.7, plain=False):
    """The nearest wins, glass goes over what is behind it. Also how close two surfaces of other colours are, to find what would flicker."""
    eye, axes = camera(*view)
    w, h = size
    scale = zoom * h / 2
    img, depth = room(eye, axes, size, scale, plain)
    close = np.full((h, w), 1e9)
    for at, normal, skin, uv, lit in sorted(faces, key=is_glass):
        cut = isinstance(skin, str) and skin.startswith("suit_")     # seen from both sides, and with holes
        if normal @ (at[0] - eye) >= 0:
            if not cut:
                continue
            normal = -normal
        p = (at - eye) @ axes.T
        if p[:, 2].min() < 0.05:
            continue
        x, y, inv = p[:, 0] / p[:, 2] * scale + w / 2, p[:, 1] / p[:, 2] * scale + h / 2, 1 / p[:, 2]
        if x.max() < 0 or x.min() > w or y.max() < 0 or y.min() > h:
            continue
        glass = isinstance(skin, str) and skin.endswith("glass")
        light = 1.0 if lit or glass else 0.6 + 0.42 * max(0.0, float(normal @ SUN)) + 0.1 * abs(float(normal[0]))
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
            if uv is None:
                colour = np.broadcast_to(np.array(skin, float), (*d.shape, 3))
            else:
                pic, t = things.arts[skin], uv[k]
                u, v = ((a * ai[0] * t[0, n] + b * ai[1] * t[1, n] + c * ai[2] * t[2, n]) * d for n in (0, 1))
                texel = pic[np.clip((v * pic.shape[0]).astype(int), 0, pic.shape[0] - 1), np.clip((u * pic.shape[1]).astype(int), 0, pic.shape[1] - 1)]
                colour = texel[..., :3]
                if cut:
                    hit = hit & (texel[..., 3] > 25)
            here, there, near = img[y0:y1, x0:x1], depth[y0:y1, x0:x1], close[y0:y1, x0:x1]
            wins = hit & (d < there)
            if glass:
                alpha = texel[..., 3:] / 255
                here[wins] = (here * (1 - alpha) + colour * alpha)[wins]
                continue
            shown = np.minimum(255, colour * light)
            other, gap = hit & (np.abs(shown - here).max(-1) > 20), np.abs(d - there)
            near[wins] = np.where(other, gap, 1e9)[wins]
            behind = other & ~wins
            near[behind] = np.minimum(near, gap)[behind]
            here[wins], there[wins] = shown[wins], d[wins]
    return img, depth, close, (eye, axes, scale)


def noise(*n):
    v = math.sin(sum(x * k for x, k in zip(n, (127.1, 311.7, 74.7)))) * 43758.5453
    return v - math.floor(v)


def sparks(img, depth, seen, frame, tick, count):
    """Where a tool is at work: a small light, and bright grains that fall."""
    eye, axes, scale = seen
    h, w = depth.shape

    def on(p):
        p = axes @ (np.array(p) - eye)
        return p[0] / p[2] * scale + w / 2, p[1] / p[2] * scale + h / 2, p[2]

    for pair, (*tip, hold) in enumerate(frame["tools"]):
        if hold < 0.5:
            continue
        x, y, z = on(tip)
        r = 9 * FINER
        x0, x1, y0, y1 = max(0, int(x) - 2 * r), min(w, int(x) + 2 * r), max(0, int(y) - 2 * r), min(h, int(y) + 2 * r)
        if x0 < x1 and y0 < y1:
            gx, gy = np.meshgrid(np.arange(x0, x1), np.arange(y0, y1))
            glow = np.exp(-3 * ((gx - x) ** 2 + (gy - y) ** 2) / r ** 2) * (depth[y0:y1, x0:x1] > z - 0.15)
            img[y0:y1, x0:x1] += (np.array([255, 232, 180.]) - img[y0:y1, x0:x1]) * (0.8 * glow[..., None])
        for i in range(count):
            way = np.array([noise(i, tick, pair) - 0.5, noise(i, tick, pair + 3) * 0.6, -0.25 - 0.5 * noise(i, tick, pair + 5)])
            for k in np.linspace(0.1, 1, 14):
                px, py, pz = on(np.array(tip) + way * 0.42 * k - np.array([0, 0.22 * k * k, 0]))
                px, py = int(px), int(py)
                if 0 <= px < w - FINER and 0 <= py < h - FINER and depth[py, px] > pz - 0.05:
                    img[py:py + FINER, px:px + FINER] = (255, 226, 150)


DATA = {}


def picture(what):
    beat, view, size, wearer, tick, *rough_ = what
    if not DATA:
        things = Things()
        DATA.update(frames=json.loads((OUT / "frames.json").read_text()), things=things, fine=Suit("mark3", things), rude=Suit("mark1", things))
    faces, frame = scene(DATA["frames"], DATA["things"], DATA["rude" if rough_ else "fine"], beat, wearer, bool(rough_))
    img, depth, close, seen = draw(faces, DATA["things"], view, (size[0] * FINER, size[1] * FINER), plain=size == FILM)
    if wearer:
        sparks(img, depth, seen, frame, tick, 22 if rough_ else 9)
    return np.asarray(Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize(size, Image.BOX)), int((close < 0.0008).sum())


def titled(img, title):
    out = Image.fromarray(img)
    try:
        font = ImageFont.truetype("arialbd.ttf", 18)
    except OSError:
        font = ImageFont.load_default(18)
    ImageDraw.Draw(out).text((8, 6), title, fill=(255, 255, 255), stroke_width=2, stroke_fill=(20, 24, 26), font=font)
    return out


def rough(time):
    """PlatformSequence.Manner.ROUGH."""
    return time * 160 / 240 - math.sin(2 * math.pi * time / 12)


def view(tick):
    """The camera of the film: slowly round, a little closer in the middle."""
    k = tick / (BEATS + STILL)
    return 34 - 30 * k, 15, 5.6, 0.85


def film(pool):
    ticks = range(BEATS + STILL)
    pictures = [p for p, _ in pool.map(picture, [(min(t, BEATS), view(t), FILM, True, t) for t in ticks], chunksize=4)]
    some = Image.fromarray(np.concatenate([p[::4, ::4] for p in pictures[::8]])).quantize(COLOURS, Image.Quantize.MEDIANCUT)
    colours = np.array(some.getpalette()[:3 * COLOURS]).reshape(-1, 3).astype(int)
    images, shown = [], None
    for p in pictures:
        now = np.asarray(Image.fromarray(p).quantize(palette=some, dither=Image.Dither.NONE)).copy()
        if shown is not None:                                       # what hardly changes stays as it was: that weighs nothing
            same = np.abs(colours[shown] - p.astype(int)).max(-1) < KEEPS
            now[same] = shown[same]
        shown = now
        images.append(Image.fromarray(now, "P"))
        images[-1].putpalette(some.getpalette())
    out = OUT / "film.gif"
    images[0].save(out, save_all=True, append_images=images[1:], duration=50, loop=0)
    print(out, out.stat().st_size // 1024, "KB")
    strip = [np.asarray(titled(pictures[t], str(t)).resize((240, 270))) for t in range(4, BEATS + STILL, 9)][:20]
    Image.fromarray(np.concatenate([np.concatenate(strip[i:i + 5], 1) for i in range(0, 20, 5)])).save(OUT / "film-strip.png")


def main():
    args = sys.argv[1:]
    with ProcessPoolExecutor(5) as pool:
        if args[:1] == ["--film"]:
            film(pool)
            return
        if args[:1] == ["--at"]:
            beat, yaw, pitch, far = map(float, args[1:5])
            Image.fromarray(picture((beat, (yaw, pitch, far, 0.8), (900, 760), True, 1))[0]).save(OUT / "at.png")
            return
        cells = []
        jobs = [(beat, (yaw, pitch, far, high), (480, 420), wearer, 1) for beat, yaw, pitch, far, high, _, wearer in SHEET]
        for i, (img, close) in enumerate(pool.map(picture, jobs)):
            print(SHEET[i][5], "| pixels that could flicker:", close)
            cells.append(np.asarray(titled(img, SHEET[i][5])))
            Image.fromarray(img).save(OUT / f"{i + 1}.png")
        Image.fromarray(np.concatenate([np.concatenate(cells[i:i + 4], 1) for i in (0, 4)])).save(OUT / "sheet.png")
        times = (30, 62, 94, 188)
        jobs = [(round(rough(t) * 2) / 2, (24, 13, 4.4, 0.95), (480, 420), True, t, True) for t in times]
        Image.fromarray(np.concatenate([np.asarray(titled(img, f"Mark I, {t} tics")) for (img, _), t in zip(pool.map(picture, jobs), times)], 1)).save(OUT / "rough.png")


if __name__ == "__main__":
    main()
