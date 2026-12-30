"""The production line at work, drawn without starting the game from its own models and from where the rig puts them.

First:  MCU_LINE_PICTURES=1 ./gradlew test --tests '*Line*Test'   -> build/line/frames_plain.json, frames_wide.json, mark3.json, mark43.json and mark44.json
Usage: python tools/preview_line.py              -> build/line/sheet.png and each picture by itself
       python tools/preview_line.py --film       -> build/line/film.gif, a torso from start to end at the pace of the game
       python tools/preview_line.py --at chest 230 20 14 5   -> build/line/at.png: a piece, a tick, then yaw, pitch and distance, and perhaps another suit
       python tools/preview_line.py --screen     -> build/line/screen.png, what its screen could be, in the smallest window; after the sheet, which is behind it

The suits are the very faces that LinePlates draws in the game.
"""
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image

import preview_platform as platform
from preview_platform import ASSETS, CORNERS, ROOT, SUN, WAY, body, camera, matrix, moved, noise, titled

OUT = ROOT / "build" / "line"
PIECES = ("boots", "legs", "chest", "helmet")
TICKS, DRAWN, PRESS_X, PLACED = 400, 59, 1.6, 377    # LineSequence and LineRig have the same
FINER = 2
FILM, STEP, STILL, COLOURS, KEEPS, MOST = (760, 440), 2, 12, 240, 7, 4_000_000
# piece, tick, suit, pieces on the stand, yaw (0 from the front), pitch, distance, point looked at, title, somebody before it
SHEET = [("boots", 0, "mark3", 0, 14, 17, 10.4, (0.25, 1.15, 0), "1. au repos", True), ("chest", 73, "mark3", 2, 26, 14, 6.4, (0.9, 1.35, 0), "2. presse : le torse", False),
         ("boots", 157, "mark3", 0, 8, 18, 4.6, (0, 1.25, 0), "3. bras : une botte", False), ("chest", 173, "mark3", 2, 8, 15, 5.2, (0, 1.35, 0), "4. bras : le torse", False),
         ("helmet", 217, "mark3", 3, -8, 15, 4.8, (0, 1.3, 0), "5. bras : le casque", False), ("chest", 291, "mark3", 2, 12, 14, 5.8, (0, 1.35, 0), "6. peinture", False),
         ("helmet", 400, "mark3", 4, -16, 12, 7.4, (-0.7, 1.25, 0), "7. Mark III terminée", False), ("helmet", 400, "mark43", 4, -16, 12, 7.4, (-0.7, 1.25, 0), "8. Mark 43 terminée", False)]
VIEW = (12, 14, 6.0, (0.05, 1.15, 0))


# ------------------------------------------------------------------------------------------------ what is drawn

class Things:
    """Models as lists of faces: corners, normal, skin, texture corners, whether it is lit."""

    def __init__(self):
        self.models, self.arts = {}, {}

    def art(self, name):
        if name not in self.arts:
            self.arts[name] = np.asarray(Image.open(ASSETS / "textures" / f"{name}.png").convert("RGBA")).astype(float)
        return self.arts[name]

    def model(self, name):
        if name in self.models:
            return self.models[name]
        data, faces = json.loads((ASSETS / "models" / "block" / f"{name}.json").read_text(encoding="utf-8")), []
        for one in data["elements"]:
            lo, hi = np.array(one["from"]) / 16, np.array(one["to"]) / 16
            for side, face in one["faces"].items():
                skin = data["textures"][face["texture"][1:]].split(":")[-1]
                self.art(skin)
                u1, v1, u2, v2 = np.array(face["uv"]) / 16
                faces.append((lo + (hi - lo) * np.array(CORNERS[side]), np.array(WAY[side], float), skin, np.array([(u1, v1), (u2, v1), (u2, v2), (u1, v2)]), "light_emission" in one))
        self.models[name] = faces
        return faces


def bare(art):
    """The same plates before they are painted: only how light they are is left, in the grey of steel."""
    light = art[..., :3] @ (0.3, 0.59, 0.11)
    out = art.copy()
    out[..., :3] = (62 + 0.62 * light)[..., None] * (0.96, 1.0, 1.05)
    return out


class Finish:
    """Of a piece: how hot, from where along x it is painted, how bright its lamps are."""

    def __init__(self, tick=PLACED):
        ease = platform_ease
        self.heat = 1 - ease(tick, 66, 132)
        self.painted = None if tick >= 304 else 9.0
        up = ease(tick, 304, 318)
        self.lamps = up if up in (0, 1) else up * (0.6 + 0.4 * math.sin(tick * 2.6))


def platform_ease(t, a, b):
    x = max(0.0, min(1.0, (t - a) / (b - a)))
    return x * x * (3 - 2 * x)


class Suit:
    def __init__(self, name):
        self.data = json.loads((OUT / f"{name}.json").read_text())
        self.art = np.asarray(Image.open(ASSETS / "textures" / "entity" / "suit" / f"{name}.png").convert("RGBA")).astype(float)
        self.bare = bare(self.art)
        lights = Image.open(ASSETS / "textures" / "entity" / "suit" / f"{name}_emissive.png").convert("RGBA")
        self.lights = np.asarray(lights.resize(self.art.shape[1::-1], Image.NEAREST)).astype(float)
        self.parts = [[(np.array(at)[:, :3], np.array(normal), np.array(at)[:, 3:]) for normal, *at in part] for part in self.data["parts"]]

    def at(self, piece, tick, finish):
        for i, *m in self.data[piece][tick]:
            m = matrix(m)
            for at, normal, uv in self.parts[i]:
                yield at @ m[:, :3].T + m[:, 3], m[:, :3] @ normal, (self, finish), uv, False


# ------------------------------------------------------------------------------------------------ how it is drawn

class Canvas:
    """A picture and how far all that is on it is."""

    def __init__(self, view, size, zoom=3.0):
        yaw, pitch, far, (x, y, z) = view
        eye, self.axes = camera(yaw, pitch, far, 0)
        self.eye, (self.w, self.h) = eye + np.array([x, y, z]), size
        self.scale = zoom * self.h / 2
        self.img, self.depth = self.room()

    def room(self):
        gx, gy = np.meshgrid((np.arange(self.w) + 0.5 - self.w / 2) / self.scale, (np.arange(self.h) + 0.5 - self.h / 2) / self.scale)
        ray = np.stack([gx, gy, np.ones_like(gx)], -1) @ self.axes
        img = np.empty((self.h, self.w, 3))
        img[:] = (62, 70, 78)
        ground = ray[..., 1] < -1e-3
        far = -self.eye[1] / np.where(ground, ray[..., 1], -1e-3)
        x, z = self.eye[0] + ray[..., 0] * far, self.eye[2] + ray[..., 2] * far
        edge = np.minimum(np.abs(x + 0.5 - np.round(x + 0.5)), np.abs(z - np.round(z))) < 0.015
        slab = np.array([98, 104, 108.]) * np.where(edge, 0.84, 1.0)[..., None]
        # Darker close to the machine, where it keeps the light away.
        out = np.hypot(np.maximum(np.abs(x) - 2.5, 0), np.maximum(np.abs(z) - 1, 0))
        slab = slab * (1 - 0.35 * np.exp(-out / 0.25))[..., None]
        fade = np.exp(-np.clip(np.hypot(x, z) - 3, 0, 60) / 5)[..., None]
        img[ground] = (img * (1 - fade) + slab * fade)[ground]
        return img, np.where(ground, far, 1e9)

    def copy(self):
        other = object.__new__(Canvas)
        other.__dict__.update(self.__dict__, img=self.img.copy(), depth=self.depth.copy())
        return other

    def on(self, p):
        p = self.axes @ (np.array(p) - self.eye)
        return p[0] / p[2] * self.scale + self.w / 2, p[1] / p[2] * self.scale + self.h / 2, p[2]

    def draw(self, faces, things):
        for at, normal, skin, uv, lit in faces:
            suit = isinstance(skin, tuple) and isinstance(skin[0], Suit)        # seen from both sides, and with holes
            if normal @ (at[0] - self.eye) >= 0:
                if not suit:
                    continue
                normal = -normal
            p = (at - self.eye) @ self.axes.T
            if p[:, 2].min() < 0.05:
                continue
            x, y, inv = p[:, 0] / p[:, 2] * self.scale + self.w / 2, p[:, 1] / p[:, 2] * self.scale + self.h / 2, 1 / p[:, 2]
            if x.max() < 0 or x.min() > self.w or y.max() < 0 or y.min() > self.h:
                continue
            size = np.linalg.norm(normal) or 1
            light = 1.0 if lit else 0.6 + 0.42 * max(0.0, float(normal @ SUN) / size) + 0.1 * abs(float(normal[0])) / size
            for k in ([0, 1, 2], [0, 2, 3]):
                self.triangle(x[k], y[k], inv[k], at[k], skin, None if uv is None else uv[k], light, things, suit)

    def triangle(self, ax, ay, ai, world, skin, t, light, things, suit):
        area = (ax[1] - ax[0]) * (ay[2] - ay[0]) - (ax[2] - ax[0]) * (ay[1] - ay[0])
        x0, x1, y0, y1 = max(0, int(ax.min())), min(self.w, int(ax.max()) + 2), max(0, int(ay.min())), min(self.h, int(ay.max()) + 2)
        if abs(area) < 1e-6 or x0 >= x1 or y0 >= y1:
            return
        gx, gy = np.arange(x0, x1)[None] + 0.5, np.arange(y0, y1)[:, None] + 0.5
        b = ((gx - ax[0]) * (ay[2] - ay[0]) - (ax[2] - ax[0]) * (gy - ay[0])) / area
        c = ((ax[1] - ax[0]) * (gy - ay[0]) - (gx - ax[0]) * (ay[1] - ay[0])) / area
        a = 1 - b - c
        hit = (a >= -1e-9) & (b >= -1e-9) & (c >= -1e-9)
        if not hit.any():
            return
        d = 1 / np.where(hit, a * ai[0] + b * ai[1] + c * ai[2], 1)
        between = lambda v: (a * ai[0] * v[0] + b * ai[1] * v[1] + c * ai[2] * v[2]) * d
        if t is None:
            colour = np.broadcast_to(np.array(skin, float), (*d.shape, 3)) * light
        else:
            pic = skin[0].art if suit else things.arts[skin]
            row = np.clip((between(t[:, 1]) * pic.shape[0]).astype(int), 0, pic.shape[0] - 1)
            column = np.clip((between(t[:, 0]) * pic.shape[1]).astype(int), 0, pic.shape[1] - 1)
            texel = pic[row, column]
            colour = texel[..., :3] * light
            if suit:
                hit = hit & (texel[..., 3] > 25)
                own, finish = skin
                if finish.painted is not None:
                    colour = np.where((between(world[:, 0]) > finish.painted)[..., None], colour, own.bare[row, column][..., :3] * light)
                if finish.lamps:
                    lamp = own.lights[row, column]
                    alpha = lamp[..., 3:] / 255 * finish.lamps
                    colour = colour * (1 - alpha) + lamp[..., :3] * alpha
                if finish.heat:
                    glow = np.array([255, 150, 52.]) * (0.62 + 0.38 * own.bare[row, column][..., :3] / 200)
                    colour = colour * (1 - 0.9 * finish.heat) + glow * 0.9 * finish.heat
        here, there = self.img[y0:y1, x0:x1], self.depth[y0:y1, x0:x1]
        wins = hit & (d < there)
        here[wins], there[wins] = np.minimum(255, colour)[wins], d[wins]

    def glow(self, p, radius, colour, strength):
        x, y, z = self.on(p)
        r = radius / z * self.scale
        x0, x1, y0, y1 = max(0, int(x - 2 * r)), min(self.w, int(x + 2 * r)), max(0, int(y - 2 * r)), min(self.h, int(y + 2 * r))
        if x0 < x1 and y0 < y1:
            gx, gy = np.meshgrid(np.arange(x0, x1), np.arange(y0, y1))
            part = strength * np.exp(-3 * ((gx - x) ** 2 + (gy - y) ** 2) / r ** 2) * (self.depth[y0:y1, x0:x1] > z - 0.15)
            self.img[y0:y1, x0:x1] += (np.array(colour, float) - self.img[y0:y1, x0:x1]) * part[..., None]

    def grain(self, p, colour, wide=1):
        x, y, z = self.on(p)
        x, y, wide = int(x), int(y), wide * FINER
        if 0 <= x < self.w - wide and 0 <= y < self.h - wide and self.depth[y, x] > z - 0.05:
            self.img[y:y + wide, x:x + wide] = colour


def sparks(canvas, frame, piece, tick, size):
    """Where a tool is at work, under the press as it strikes, and the mist of the gate."""
    for arm, (*tip, hold) in enumerate(frame["tools"]):
        if hold < 0.5:
            continue
        canvas.glow(tip, 0.09, (255, 236, 190) if arm == 0 else (214, 236, 255), 0.85)
        for i in range(12 if arm else 7):
            way = np.array([noise(i, tick, arm) - 0.5, noise(i, tick, arm + 3) * 0.7, -0.2 - 0.6 * noise(i, tick, arm + 5)])
            for k in np.linspace(0.1, 1, 12):
                canvas.grain(np.array(tip) + way * 0.45 * k - np.array([0, 0.25 * k * k, 0]), (255, 226, 150))
    for hit in (26, 41, 56):
        if 0 <= tick - hit < 5:
            for i in range(40):
                a, far = 2 * math.pi * noise(i, hit), (0.5 + 0.35 * noise(i, 7)) * (0.6 + 0.12 * (tick - hit))
                canvas.grain((PRESS_X + far * math.cos(a), 0.84 + 0.12 * noise(i, 3) * (tick - hit) / 4, 0.8 * far * math.sin(a)), (255, 206, 110))
    if 278 < tick < 304:
        for i in range(70):
            side, high = (1 if noise(i, tick) < 0.5 else -1), noise(i, tick, 2)
            deep = 0.5 - 0.3 * noise(i, tick, 4)
            canvas.grain((frame["gate"] + 0.05 * (noise(i, tick, 5) - 0.5), 0.86 + 1.05 * high, side * deep), (226, 236, 240) if i % 3 else (150, 222, 250))


# ------------------------------------------------------------------------------------------------ pictures

DATA = {}


def load(suit):
    if not DATA:
        DATA.update(things=Things(), frames={}, suits={}, still={})
    if suit not in DATA["suits"]:
        DATA["suits"][suit] = Suit(suit)
    size = "wide" if suit == "mark44" else "plain"
    if size not in DATA["frames"]:
        DATA["frames"][size] = json.loads((OUT / f"frames_{size}.json").read_text())
    return DATA["things"], DATA["frames"][size], DATA["suits"][suit]


def models(some, things):
    return [face for name, m in some for face in moved(things.model(name), matrix(m))]


def picture(what):
    piece, tick, name, ready, view, size, *person = what
    things, frames, suit = load(name)
    if (view, size) not in DATA["still"]:
        canvas = Canvas(view, (size[0] * FINER, size[1] * FINER))
        canvas.draw(models(frames["bench"], things), things)
        DATA["still"][view, size] = canvas
    canvas = DATA["still"][view, size].copy()
    frame = frames[piece][tick]
    canvas.draw(models(frame["models"], things), things)
    for i, one in enumerate(PIECES[:ready]):
        canvas.draw(suit.at(one, PLACED, Finish()), things)
    if ready < 4 and tick >= DRAWN:
        finish = Finish(tick)
        if 278 <= tick < 304:
            finish.painted = frame["gate"]
        canvas.draw(suit.at(piece, tick, finish), things)
    if person and person[0]:
        still = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0]
        turned = matrix([-1, 0, 0, 1.95, 0, 1, 0, 0, 0, 0, -1, -1.75])
        canvas.draw(moved(body([still, still]), turned), things)
    sparks(canvas, frame, piece, tick, size)
    return np.asarray(Image.fromarray(np.clip(canvas.img, 0, 255).astype(np.uint8)).resize(size, Image.BOX))


def film(pool):
    ticks = list(range(0, TICKS + 1, STEP)) + [TICKS] * STILL
    jobs = [("chest", t, "mark3", 2, VIEW, FILM) for t in ticks]
    pictures = list(pool.map(picture, jobs, chunksize=4))
    # Bright colours count for more than the grey of the ground, or hot metal and gold would end up the same.
    seen = np.concatenate([p[::3, ::3].reshape(-1, 3) for p in pictures[::4]])
    bright = seen[np.ptp(seen.astype(int), axis=1) > 60]
    seen = np.concatenate([seen[::12], *[bright] * max(1, len(seen) // 12 // max(1, len(bright)))])
    some = Image.fromarray(seen[:len(seen) // 256 * 256].reshape(-1, 256, 3)).quantize(COLOURS, Image.Quantize.MEDIANCUT)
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
    images[0].save(out, save_all=True, append_images=images[1:], duration=50 * STEP, loop=0)
    size = out.stat().st_size
    print(out, len(images), "pictures", size // 1024, "KB")
    strip = [np.asarray(titled(pictures[i], str(ticks[i])).resize((380, 220))) for i in np.linspace(3, len(ticks) - STILL - 1, 20).astype(int)]
    Image.fromarray(np.concatenate([np.concatenate(strip[i:i + 4], 1) for i in range(0, 20, 4)])).save(OUT / "film-strip.png")
    assert size < MOST, "too heavy to be shown"


def main():
    args = sys.argv[1:]
    if args[:1] == ["--screen"]:
        import preview_line_screen
        preview_line_screen.main()
        return
    if args[:1] == ["--at"]:
        piece, (tick, yaw, pitch, far), name = args[1], map(float, args[2:6]), (args[6:] or ["mark3"])[0]
        ready = 4 if tick >= PLACED and piece == "helmet" else PIECES.index(piece) + (tick >= PLACED)
        Image.fromarray(picture((piece, int(tick), name, ready, (yaw, pitch, far, (0, 1.15, 0)), (1100, 800)))).save(OUT / "at.png")
        return
    with ProcessPoolExecutor(5) as pool:
        if args[:1] == ["--film"]:
            film(pool)
            return
        size = (520, 440)
        jobs = [(piece, tick, suit, ready, (yaw, pitch, far, at), size, person) for piece, tick, suit, ready, yaw, pitch, far, at, _, person in SHEET]
        cells = []
        for i, img in enumerate(pool.map(picture, jobs)):
            cells.append(np.asarray(titled(img, SHEET[i][8])))
            Image.fromarray(img).save(OUT / f"{i + 1}.png")
        Image.fromarray(np.concatenate([np.concatenate(cells[i:i + 4], 1) for i in (0, 4)])).save(OUT / "sheet.png")


if __name__ == "__main__":
    main()
