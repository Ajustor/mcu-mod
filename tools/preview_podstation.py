"""The launch ramp of the Mark VII pod, drawn without starting the game: its own models, the very faces of the pod, and where the rig puts them.

First:  MCU_PODSTATION_PICTURES=1 ./gradlew test --tests '*PodRampTest'     -> build/podstation/frames.json
Usage: python tools/preview_podstation.py             -> build/podstation/sheet.png, each picture by itself, and back.png
       python tools/preview_podstation.py --film      -> build/podstation/film.gif, at the pace of the game: it leaves, then comes home
       python tools/preview_podstation.py --at 10 40 20 7 1.5   -> build/podstation/at.png: a tick, then yaw, pitch, distance, height looked at
"""
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image

import preview_platform as platform
from preview_platform import ASSETS, CORNERS, FINER, ROOT, WAY, matrix, noise, titled
from preview_pod import body

OUT = ROOT / "build" / "podstation"
ENTITY = ASSETS / "textures" / "entity"
SIZE, FILM = (560, 560), (400, 440)
STILL = 14                                          # ticks at rest at both ends of the film
LIMIT = 4_000_000
COLOURS, KEEPS = 88, 12
# title, tick (None: no pod, less than 0: landing), yaw, pitch, distance, height looked at, somebody beside it
SHEET = [("1. vide", None, 24, 14, 4.7, 1.42, False), ("2. au repos, de face", 0, 0, 7, 4.8, 1.42, True), ("3. au repos, à hauteur de joueur", 0, 32, 2, 3.9, 1.5, False),
         ("4. les pinces s'ouvrent", 7, 18, 22, 4.4, 1.5, False), ("5. décollage", 30, 28, 4, 6.2, 2.4, False), ("6. atterrissage", -24, -38, 9, 4.9, 1.6, False)]
DATA = {}


# ------------------------------------------------------------------------------------------------ what is drawn

def art(path):
    return Image.open(path).convert("RGBA")


def load():
    if DATA:
        return
    DATA.update(json.loads((OUT / "frames.json").read_text(encoding="utf-8")))
    things = platform.Things()
    for name in ("metal", "deck"):
        things.arts[f"podstation_{name}"] = np.asarray(art(ASSETS / "textures" / "block" / f"podstation_{name}.png")).astype(float)
    for skin, path in (("suit_mark7", ENTITY / "suit" / "mark7"), ("suit_pod", ENTITY / "mark7_pod"), ("suit_lining", ENTITY / "suit_lining")):
        plain, lamps = art(f"{path}.png"), path.with_name(f"{path.name}_emissive.png")
        if lamps.exists():
            plain = Image.alpha_composite(plain, art(lamps).resize(plain.size, Image.NEAREST))
        things.arts[skin] = np.asarray(plain).astype(float)
    skins = ("suit_mark7", "suit_lining", "suit_pod")
    parts = [[(np.array(at)[:, :3], np.array(normal), skins[part["skin"]], np.array(at)[:, 3:], False) for normal, *at in part["faces"]] for part in DATA["parts"]]
    DATA.update(things=things, faces=parts, models={})


def model(name):
    """The faces of a block model, turned as the game turns them."""
    if name not in DATA["models"]:
        data, faces = json.loads((ASSETS / "models" / "block" / "podstation" / f"{name}.json").read_text(encoding="utf-8")), []
        for one in data["elements"]:
            lo, hi, turn, around = np.array(one["from"]) / 16, np.array(one["to"]) / 16, np.eye(3), np.zeros(3)
            if "rotation" in one:
                a, around = math.radians(one["rotation"]["angle"]), np.array(one["rotation"]["origin"]) / 16
                turn = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
            for side, face in one["faces"].items():
                u1, v1, u2, v2 = np.array(face["uv"]) / 16
                at = (lo + (hi - lo) * np.array(CORNERS[side]) - around) @ turn.T + around
                faces.append((at, turn @ np.array(WAY[side], float), data["textures"][face["texture"][1:]].split("/")[-1], np.array([(u1, v1), (u2, v1), (u2, v2), (u1, v2)]), "light_emission" in one))
        DATA["models"][name] = faces
    return DATA["models"][name]


def moved(faces, m):
    """Those of the pod get smaller on the way: their normals must not."""
    turn = m[:, :3] / np.cbrt(np.linalg.det(m[:, :3]))
    return [(at @ m[:, :3].T + m[:, 3], turn @ normal, skin, uv, lit) for at, normal, skin, uv, lit in faces]


def person(limbs):
    """Drawn limb by limb by preview_pod, then put where they are."""
    square = {name: np.vstack([matrix(m), [0, 0, 0, 1]]).T.ravel() for name, m in limbs.items()}
    out = []
    for colour, normal, corners, _ in body(square):
        length = np.linalg.norm(normal)
        out.append((corners, normal / length, colour, None, False))
    return out


def beside(x, z, yaw):
    """Somebody who stands there and looks on."""
    p, a = 0.9375 / 16, math.radians(yaw)
    turn = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]]) @ np.diag([-p, -p, p])
    limbs = {}
    for name, px, py in (("head", 0, 0), ("body", 0, 0), ("right_arm", -5, 2), ("left_arm", 5, 2), ("right_leg", -1.9, 12), ("left_leg", 1.9, 12)):
        limbs[name] = np.hstack([turn, (turn @ np.array([px, py, 0.]) + np.array([x, 24 * p, z]))[:, None]]).ravel()
    return person(limbs)


def scene(tick, empty, wearer):
    frame, faces = DATA["ticks"][tick], []
    ramp = DATA["ticks"][DATA["lift"]]["ramp"] if empty else frame["ramp"]
    lights = [one for one in DATA["ticks"][0]["lights"] if not one[0].startswith("lamp")] if empty else frame["lights"]
    for name, *m in DATA["fixed"] + ramp + lights:
        faces += moved(model(name), matrix(m))
    if not empty:
        for part, *m in frame["pod"]:
            faces += moved(DATA["faces"][part], matrix(m))
    if wearer:
        faces += person(frame["body"])
    return faces, frame


# ------------------------------------------------------------------------------------------------ how it is drawn

def room(centre):
    """The ground of a workshop, large slabs, seen from around that place."""
    def paint(eye, axes, size, scale, plain):
        w, h = size
        gx, gy = np.meshgrid((np.arange(w) + 0.5 - w / 2) / scale, (np.arange(h) + 0.5 - h / 2) / scale)
        ray = np.stack([gx, gy, np.ones_like(gx)], -1) @ axes
        img = np.empty((h, w, 3))
        img[:] = (70, 77, 84) if plain else (62, 70, 78)
        ground = ray[..., 1] < -1e-3
        far = (-centre[1] - eye[1]) / np.where(ground, ray[..., 1], -1e-3)
        x, z = eye[0] + centre[0] + ray[..., 0] * far, eye[2] + centre[2] + ray[..., 2] * far
        away = np.hypot(x - centre[0], z - centre[2])
        size = 4 if plain else 1
        edge = np.minimum(np.abs(x / size - np.round(x / size)), np.abs(z / size - np.round(z / size))) * size < (0.05 if plain else 0.02)
        slab = np.array([98, 104, 108.]) * np.where(edge, 0.82, 1.0)[..., None]
        fade = np.exp(-np.clip(away - 3, 0, 60) / (9 if plain else 5))[..., None]
        if plain:                                   # few colours: a film has to be light
            fade = np.ceil(fade * 5) / 5
        img[ground] = (img * (1 - fade) + slab * fade)[ground]
        return img, np.where(ground, far, 1e9)
    return paint


def flames(img, depth, on, frame, tick):
    """A white core and its halo under each jet, thinner and thinner."""
    push, hull = frame["jets"], matrix(frame["hull"])
    if push <= 0:
        return
    long = (5 + 21 * max(0, 2 * push - 1)) if push > 0.5 else 5 * push * 2
    for x in (-3.5, 3.5):
        for z in (-3, 3):
            reach = long * (0.88 + 0.24 * noise(tick, x, z))
            for k in np.linspace(0, 1, 26):
                p = hull[:, :3] @ np.array([x, 29.5 + reach * k, z]) + hull[:, 3]
                if p[1] < 0.06:
                    break
                blob(img, depth, on(p), 0.16 * (1 - 0.6 * k), np.array([0.14, 0.42, 0.62]) * 0.5 * (1 - k))
                blob(img, depth, on(p), 0.07 * (1 - 0.7 * k), np.array([0.7, 0.9, 1.0]) * 0.55 * (1 - 0.8 * k))


def blob(img, depth, seen, radius, light, colour=255.0):
    x, y, z, scale = seen
    if z < 0.1:
        return
    h, w = depth.shape
    r = radius * scale / z
    x0, x1, y0, y1 = max(0, int(x - 2 * r)), min(w, int(x + 2 * r) + 1), max(0, int(y - 2 * r)), min(h, int(y + 2 * r) + 1)
    if x0 >= x1 or y0 >= y1 or r < 0.3:
        return
    gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
    glow = np.exp(-2.2 * ((gx - x) ** 2 + (gy - y) ** 2) / r ** 2) * (depth[y0:y1, x0:x1] > z - 0.08)
    img[y0:y1, x0:x1] += (colour - img[y0:y1, x0:x1]) * np.clip(glow[..., None] * light, 0, 1)


def smoke(img, depth, on, raised, now):
    """Puffs that leave the grid and roll away over the ground. @param raised: how much there was at each picture before this one"""
    puffs = []
    for born in range(max(0, now - 26), now + 1):
        for i in range(int(round(9 * raised[born]))):
            age, a = now - born, 2 * math.pi * noise(i, born, 1)
            far = 0.45 + 1.9 * (1 - math.exp(-age / 11)) * (0.6 + 0.6 * noise(i, born, 2))
            puffs.append((on(np.array([math.cos(a) * far, 0.35 + 0.035 * age * noise(i, born, 3) + 0.1, math.sin(a) * far])), 0.2 + 0.022 * age, 0.36 * (1 - age / 27)))
    for seen, radius, strength in sorted(puffs, key=lambda one: -one[0][2]):
        blob(img, depth, seen, radius, np.full(3, strength), np.array([196, 202, 208.]))


def picture(what):
    """tick, view (yaw, pitch, distance), the middle of the picture, its size, no pod, who is there, and what smoke there was before."""
    tick, (yaw, pitch, far), centre, size, empty, watcher, raised, now = what
    load()
    centre = np.array(centre, float)
    faces, frame = scene(tick, empty, size == FILM)
    if watcher:
        faces += beside(1.75, -0.35, 60)
    faces = [(at - centre, *rest) for at, *rest in faces if np.abs(at - centre).max() < 40]
    platform.room = room(centre)
    img, depth, close, (eye, axes, scale) = platform.draw(faces, DATA["things"], (yaw, pitch, far, 0.0), (size[0] * FINER, size[1] * FINER), plain=size == FILM)

    def on(p):
        x, y, z = axes @ (np.asarray(p) - centre - eye)
        z = max(z, 0.01)
        return x / z * scale + img.shape[1] / 2, y / z * scale + img.shape[0] / 2, z, scale

    if not empty:
        flames(img, depth, on, frame, now)
        smoke(img, depth, on, raised, now)
    return np.asarray(Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize(size, Image.BOX)), int((close < 0.0008).sum())


# ------------------------------------------------------------------------------------------------ the film

def shot(keys, t):
    """From one place to the next, smoothed over a third of a second on each side."""
    around = np.linspace(-9, 9, 37)
    weight = np.exp(-(around / 3.6) ** 2)
    table = np.array([key[1:] for key in keys], float)
    return [np.interp(t + around, [key[0] for key in keys], column) @ weight / weight.sum() for column in table.T]


def view(tick):
    """Beside the ramp, then along with the pod, then beside its owner. yaw, pitch, distance, and what is looked at."""
    begins, hull = DATA["begins"], [matrix(DATA["ticks"][min(max(t, 0), len(DATA["ticks"]) - 1)]["hull"]) for t in range(tick - 6, tick + 7)]
    pod = np.mean([m[:, :3] @ np.array([0, 8, 0]) + m[:, 3] for m in hull], 0)
    yaw, pitch, far, follows, x, y, z = shot([(0, 30, 9, 4.9, 0, 0, 1.45, 0), (DATA["lift"], 34, 6, 5.4, 0, 0, 1.55, 0), (DATA["clear"] - 6, 46, 0, 8.5, 1, 0, 1.6, 0),
                                              (begins - 2, 66, 6, 10.5, 1, 0, 1.6, -30), (begins + 12, 62, 8, 6.2, 0, 0, 1.4, -29), (begins + 40, 44, 7, 5.4, 0, 0, 1.35, -29.4), (begins + 80, 24, 5, 4.6, 0, 0, 1.2, -30)], tick)
    return (yaw, pitch, far), pod * follows + np.array([x, y, z]) * (1 - follows)


def film(pool):
    load()
    last = DATA["begins"] + 66                      # the suit is on them, the pod is gone
    goes = [0] * STILL + list(range(last + 1))
    comes = list(range(last, -1, -1)) + [0] * STILL
    jobs = []
    for way in (goes, comes):
        raised = [DATA["ticks"][t]["smoke"] for t in way]
        for i, t in enumerate(way):
            angle, centre = view(t)
            jobs.append((t, angle, tuple(centre), FILM, False, False, raised, i))
    pictures = [p for p, _ in pool.map(picture, jobs, chunksize=4)]
    some = Image.fromarray(np.concatenate([p[::4, ::4] for p in pictures[::8]])).quantize(COLOURS, Image.Quantize.MEDIANCUT)
    colours = np.array(some.getpalette()[:3 * COLOURS]).reshape(-1, 3).astype(int)
    images, shown = [], None
    for p in pictures:
        now = np.asarray(Image.fromarray(p).quantize(palette=some, dither=Image.Dither.NONE)).copy()
        if shown is not None:                       # what hardly changes stays as it was: that weighs nothing
            same = np.abs(colours[shown] - p.astype(int)).max(-1) < KEEPS
            now[same] = shown[same]
        shown = now
        images.append(Image.fromarray(now, "P"))
        images[-1].putpalette(some.getpalette())
    out = OUT / "film.gif"
    images[0].save(out, save_all=True, append_images=images[1:], duration=50, loop=0)
    size = out.stat().st_size
    print(out, size // 1024, "KB,", len(images), "pictures", "" if size < LIMIT else "- TOO BIG")
    picks = np.linspace(0, len(jobs) - 1, 32).astype(int)
    strip = [np.asarray(titled(pictures[i], f"{'part' if i < len(goes) else 'revient'} {jobs[i][0]}").resize((240, 264))) for i in picks]
    Image.fromarray(np.concatenate([np.concatenate(strip[i:i + 8], 1) for i in range(0, 32, 8)])).save(OUT / "film-strip.png")


def main():
    args = sys.argv[1:]
    load()
    with ProcessPoolExecutor(4) as pool:
        if args[:1] == ["--film"]:
            film(pool)
            return
        if args[:1] == ["--at"]:
            tick, yaw, pitch, far, high = map(float, args[1:6])
            Image.fromarray(picture((int(tick), (yaw, pitch, far), (0, high, 0), (900, 900), False, False, [DATA["ticks"][t]["smoke"] for t in range(int(tick) + 1)], int(tick)))[0]).save(OUT / "at.png")
            return
        jobs = []
        for title, tick, yaw, pitch, far, high, watcher in SHEET + [("de dos", 0, 205, 14, 4.7, 1.42, False)]:
            lands, tick = tick is not None and tick < 0, abs(tick or 0)
            before = range(DATA["clear"] + 6, tick - 1, -1) if lands else range(tick + 1)
            raised = [DATA["ticks"][t]["smoke"] for t in before]
            jobs.append((tick, (yaw, pitch, far), (0, high, 0), SIZE, title == "1. vide", watcher, raised, len(raised) - 1))
        cells = []
        for i, (img, close) in enumerate(pool.map(picture, jobs)):
            title = (SHEET + [("de dos",)])[i][0]
            print(title, "| pixels that could flicker:", close)
            Image.fromarray(img).save(OUT / (f"{i + 1}.png" if i < len(SHEET) else "back.png"))
            cells.append(np.asarray(titled(img, title)))
        Image.fromarray(np.concatenate([np.concatenate(cells[i:i + 3], 1) for i in (0, 3)])).save(OUT / "sheet.png")
        print(OUT / "sheet.png")


if __name__ == "__main__":
    main()
