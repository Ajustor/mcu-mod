"""The arrival of the Mark VII drawn without starting the game, from the very faces the game would draw.

First, the faces:  MCU_POD_PICTURES=1 ./gradlew test --tests '*PodPlatesTest'   -> build/mark7/frames.json
Usage: python tools/preview_pod.py                 -> build/mark7/sheet.png, and each picture by itself
       python tools/preview_pod.py --strip 0 60 2  -> build/mark7/strip.png, moments that frames.json has, small
       python tools/preview_pod.py --film [chute|sol] [tick...]  -> build/mark7/mark7-chute.gif and mark7-sol.gif, at the pace of the game;
                                                    with ticks, a sheet of those instead (all from 0 to 80 have to be in frames.json)
"""
import json
import sys
from concurrent.futures import ProcessPoolExecutor
import unicodedata
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build" / "mark7"
ENTITY = ROOT / "src" / "main" / "resources" / "assets" / "mcu" / "textures" / "entity"
SKINS = [ENTITY / "suit" / "mark7.png", ENTITY / "suit_lining.png", ENTITY / "mark7_pod.png"]
UNLIT = (33, 80, 89)           # the light of the chest, which the game draws by itself
SKY, GROUND = (126, 142, 164), (104, 112, 108)
LIGHT = np.array([-0.35, -0.85, -0.4]) / np.linalg.norm([-0.35, -0.85, -0.4])
# moment, prone, yaw, pitch, pixels per unit, middle of the picture in the space of the body, title
FILM, STILL, FINER = (480, 540), 20, 2          # its size, ticks on the shut suit at the end, pixels drawn for one
MATCH, THERE, SHUTS, LEAVES, EYES, THRUST, GONE = 9.0, 14.0, 55.5, 59.5, 59.0, 60.0, 80.0          # see PodSequence
# tick, yaw, pitch, pixels per unit, middle of the picture in the space of the body; the camera glides from one to the next
SHOTS = {
    "chute": (True, [(0, 112, -16, 1.6, (0, -20, 102)), (7, 108, -16, 2.4, (0, -8, 64)), (14, 92, -32, 4.4, (0, 3, 24)), (20, 88, -34, 4.9, (0, 4, 22)), (28, 86, -12, 5.3, (0, 5, 19)),
                     (36, 80, 4, 5.4, (0, 6, 17)), (44, 66, 12, 5.4, (0, 6, 16)), (52, 50, -6, 5.2, (0, 4, 17)), (60, 36, -30, 5.2, (0, 2, 18)), (70, 28, -42, 8.4, (0, 5, 3))]),
    "sol": (False, [(0, 98, 6, 1.2, (0, -26, 126)), (7, 94, 8, 2.3, (0, -12, 62)), (14, 70, 8, 5.0, (0, 3, 21)), (19, 68, 9, 5.4, (0, 2, 20)), (27, 82, 9, 5.8, (0, 3, 17)),
                    (36, 78, 9, 5.8, (0, 3, 16)), (48, 52, 8, 6.2, (0, 3, 12)), (58, 32, 5, 6.6, (0, 0, 9)), (70, 20, 4, 8.4, (0, 4, 2))]),
}
SHEET = [
    (8.0, True, 118, 14, 4.4, (0, -4, 34), "1. le pod plonge"),
    (14.0, False, 105, 8, 7.6, (0, 5, 18), "2. à sa place, fermé"),
    (17.0, False, 38, 8, 7.6, (0, 3, 24), "3. ouvert, l'armure debout dedans"),
    (22.0, False, 60, 10, 7.0, (0, 3, 20), "4. les bras la sortent"),
    (30.0, False, 0, 0, 7.6, (0, 2, 10), "5. sortie, de face"),
    (30.0, False, 90, 0, 7.0, (0, 4, 20), "6. sortie, de côté"),
    (46.0, True, 112, 12, 7.0, (0, 5, 18), "7. elle se referme, en chute"),
    (62.0, False, 45, 8, 7.0, (0, 0, 14), "8. fermée, le pod s'en va"),
]


def turn_x(a):
    a = np.radians(a)
    return np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])


def turn_y(a):
    a = np.radians(a)
    return np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])


def textures(lit=True):
    all_ = [np.asarray(Image.open(path).convert("RGBA")).astype(float) for path in SKINS]
    for art in all_ if lit else ():
        art[(np.abs(art[..., :3] - UNLIT).max(-1) < 6)] = (190, 240, 255, 255)
    return all_


def body(limbs):
    """A plain player: x, y, z and size of each box, in the space of its limb, and its colours."""
    skin, shirt, trousers, shoe, hair = (196, 150, 120), (84, 90, 100), (52, 58, 78), (40, 40, 44), (66, 46, 32)
    boxes = [("head", (-4, -8, -4), (8, 8, 8), skin), ("head", (-4.2, -8.2, -4.2), (8.4, 2.6, 8.4), hair), ("head", (-4.2, -8.2, -1), (8.4, 6, 5.2), hair), ("body", (-4, 0, -2), (8, 12, 4), shirt)]
    for side, x in (("right", -3), ("left", -1)):
        boxes += [(side + "_arm", (x, -2, -2), (4, 6, 4), shirt), (side + "_arm", (x, 4, -2), (4, 6, 4), skin),
                  (side + "_leg", (-2, 0, -2), (4, 9, 4), trousers), (side + "_leg", (-2, 9, -2), (4, 3, 4), shoe)]
    faces = []
    for limb, low, size, colour in boxes:
        m = np.array(limbs[limb]).reshape(4, 4).T
        for axis in range(3):
            for way in (0, 1):
                a, b = [i for i in range(3) if i != axis]
                corners = []
                for u, v in ((0, 0), (1, 0), (1, 1), (0, 1)):
                    p = np.array(low, float)
                    p[axis] += way * size[axis]
                    p[a] += u * size[a]
                    p[b] += v * size[b]
                    corners.append(m[:3, :3] @ p + m[:3, 3])
                n = np.zeros(3)
                n[axis] = 1 if way else -1
                faces.append((colour, m[:3, :3] @ n, np.array(corners), None))
        if limb == "head" and colour == skin:
            for x in (-3, 1):
                corners = [m[:3, :3] @ np.array(p) + m[:3, 3] for p in ((x, -4.5, -4.02), (x + 2, -4.5, -4.02), (x + 2, -3.5, -4.02), (x, -3.5, -4.02))]
                faces.append(((60, 70, 110), m[:3, :3] @ np.array([0, 0, -1.]), np.array(corners), None))
    return faces


def draw(frame, arts, view, middle, scale, size, wearer=True, only=None, back=None, eye=0):
    """Nearest wins, as in the game. Returns the picture, the depth, and how close the two nearest different colours are.
    eye: how far the middle of the picture is from who looks, 0 for no perspective."""
    w, h = size
    img = np.empty((h, w, 3))
    img[:] = np.linspace(SKY, GROUND, h)[:, None] if back is None else back
    depth, close = np.full((h, w), 1e9), np.full((h, w), 1e9)
    faces = body(frame["limbs"]) if wearer else []
    for skin, normal, flat in frame["faces"]:
        if only is None or skin in only:
            at = np.array(flat).reshape(-1, 5)
            faces.append((skin, np.array(normal), at[:, :3], at[:, 3:]))
    for skin, normal, at, uv in faces:
        p = (view @ (at - middle).T).T
        n = view @ normal
        if eye and p[:, 2].min() < 10 - eye:
            continue
        near = eye / (eye + p[:, 2]) if eye else 1
        x, y, z = p[:, 0] * scale * near + w / 2, p[:, 1] * scale * near + h / 2, p[:, 2]
        light = 0.62 + 0.38 * abs(float(n @ LIGHT)) + (0.12 if n @ LIGHT > 0 else 0)
        for i in range(1, len(at) - 1):
            k = [0, i, i + 1]
            ax, ay = x[k], y[k]
            area = (ax[1] - ax[0]) * (ay[2] - ay[0]) - (ax[2] - ax[0]) * (ay[1] - ay[0])
            if abs(area) < 1e-6:
                continue
            x0, x1, y0, y1 = max(0, int(ax.min())), min(w, int(ax.max()) + 2), max(0, int(ay.min())), min(h, int(ay.max()) + 2)
            if x0 >= x1 or y0 >= y1:
                continue
            gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
            b = ((gx - ax[0]) * (ay[2] - ay[0]) - (ax[2] - ax[0]) * (gy - ay[0])) / area
            c = ((ax[1] - ax[0]) * (gy - ay[0]) - (gx - ax[0]) * (ay[1] - ay[0])) / area
            a = 1 - b - c
            hit = (a >= -1e-9) & (b >= -1e-9) & (c >= -1e-9)
            if not hit.any():
                continue
            d = a * z[k[0]] + b * z[k[1]] + c * z[k[2]]
            if uv is None:
                colour = np.broadcast_to(np.array(skin, float), (*d.shape, 3))
            else:
                art = arts[skin]
                u = np.clip(((a * uv[k[0], 0] + b * uv[k[1], 0] + c * uv[k[2], 0]) * art.shape[1]).astype(int), 0, art.shape[1] - 1)
                v = np.clip(((a * uv[k[0], 1] + b * uv[k[1], 1] + c * uv[k[2], 1]) * art.shape[0]).astype(int), 0, art.shape[0] - 1)
                texel = art[v, u]
                hit &= texel[..., 3] > 25
                colour = texel[..., :3]
            glows = colour.min(-1) > 175 if uv is not None else np.zeros(d.shape, bool)
            shown = np.where(glows[..., None], colour, np.minimum(255, colour * light))
            here, near = depth[y0:y1, x0:x1], close[y0:y1, x0:x1]
            differs = np.abs(shown - img[y0:y1, x0:x1]).max(-1) > 24
            wins = hit & (d <= here + 1e-6)
            gap = np.abs(d - here)
            near[wins] = np.where(differs, gap, np.minimum(near + gap, 1e9))[wins]
            behind = hit & ~wins & differs
            near[behind] = np.minimum(near, gap)[behind]
            here[wins] = d[wins]
            img[y0:y1, x0:x1][wins] = shown[wins]
    return np.clip(img, 0, 255).astype(np.uint8), depth, close


def camera(prone, yaw, pitch):
    return turn_x(pitch) @ turn_y(yaw) @ (turn_x(90) if prone else np.eye(3))


def titled(img, title):
    out = Image.fromarray(img)
    try:
        font = ImageFont.truetype("arialbd.ttf", 20)
    except OSError:                                                 # the one that comes along has no accents
        font, title = ImageFont.load_default(20), unicodedata.normalize("NFD", title).encode("ascii", "ignore").decode()
    ImageDraw.Draw(out).text((8, 6), title, fill=(255, 255, 255), stroke_width=2, stroke_fill=(20, 20, 24), font=font)
    return out


# ------------------------------------------------------------------------------------------------ the films

def ease(t, a, b):
    k = min(max((t - a) / (b - a), 0), 1)
    return k * k * (3 - 2 * k)


def flicker(t):
    """As the lamps of the suit come on, see PodSequence."""
    return 0 if t < 0 or 1 <= t < 1.8 or 2.8 <= t < 3.4 else 0.55 if t < 1 else 0.8 if t < 2.8 else 1


def shot(keys, t):
    """The camera at that tick: straight from one place to the next, then smoothed over a third of a second on each side."""
    around = np.linspace(-9, 9, 37)
    weight = np.exp(-(around / 3.6) ** 2)
    table = np.array([(yaw, pitch, np.log(scale), *middle) for _, yaw, pitch, scale, middle in keys], float)
    yaw, pitch, scale, *middle = (np.interp(t + around, [key[0] for key in keys], column) @ weight / weight.sum() for column in table.T)
    return yaw, pitch, np.exp(scale), np.array(middle)


def noise(x, z, seed):
    """0 to 1, the same for the same block."""
    n = np.sin(x * 127.1 + z * 311.7 + seed * 74.7) * 43758.5453
    return n - np.floor(n)


def fallen(t):
    """How far they have fallen, in pixels: faster and faster, until the thrusters catch them."""
    end = THRUST + 1
    if t <= end:
        return 16 * (0.75 * t + 0.0085 * t * t)
    speed, over = 16 * (0.75 + 0.017 * end), min(t - end, 14)
    return fallen(end) + speed * (over - over * over / 28)


def scenery(look, eye, scale, size, at, t, prone):
    """The sky, the clouds they come from and the land below, for each pixel. @param at where the camera is"""
    w, h = size
    gx, gy = np.meshgrid((np.arange(w) + 0.5 - w / 2) / scale, (np.arange(h) + 0.5 - h / 2) / scale)
    ray = np.stack([gx, gy, np.full_like(gx, eye)], -1) @ look
    ray /= np.linalg.norm(ray, axis=-1, keepdims=True)
    up = np.clip(-ray[..., 1], 0, 1)[..., None] ** 0.6
    haze = np.array([184, 204, 222.])
    img = haze + (np.array([84, 132, 190.]) - haze) * up
    down = np.where(np.abs(ray[..., 1]) < 1e-4, 1e-4, ray[..., 1])

    def plane(y):
        far = (y - at[1]) / down
        return far, (at[0] + ray[..., 0] * far) / 16, (at[2] + ray[..., 2] * far) / 16

    if prone:
        far, x, z = plane(-16 * 13 - fallen(t))
        cloud = (far > 0) & (noise(x // 9, z // 9, 1) * 0.6 + noise(x // 4, z // 4, 2) * 0.4 > 0.52)
        img[cloud] += ((np.array([246, 249, 252.]) - img) * (0.85 * np.exp(-np.clip(far, 0, 1e6) / 2600))[..., None])[cloud]
        far, x, z = plane(16 * 116 - fallen(t))
        wood, water = noise(x // 7, z // 7, 3) * 0.55 + noise(x // 3, z // 3, 4) * 0.45 > 0.56, noise((x + 5) // 18, (z + 3) // 18, 5) > 0.8
        land = np.where(wood[..., None], (62, 96, 58), (112, 146, 82.))
        land = np.where(water[..., None], (78, 122, 170.), land)
        fade = 4200
    else:
        far, x, z = plane(24)
        land = np.array([104, 138, 78.]) * (0.9 + 0.16 * np.floor(noise(x // 1, z // 1, 6) * 4) / 4)[..., None]
        land = land * (1 - 0.4 * np.exp(-((x * 16) ** 2 + (z * 16) ** 2) / 130))[..., None]
        fade = 1500
    ground = (far > 0) & (ray[..., 1] > 1e-4)
    img[ground] = (haze + (land - haze) * np.exp(-np.clip(far, 0, 1e6) / fade)[..., None])[ground]
    return img


def blob(img, depth, x, y, z, radius, light):
    """Light around a point, unless something is in front of it."""
    h, w = depth.shape
    x0, x1, y0, y1 = max(0, int(x - 2 * radius)), min(w, int(x + 2 * radius) + 1), max(0, int(y - 2 * radius)), min(h, int(y + 2 * radius) + 1)
    if x0 >= x1 or y0 >= y1:
        return
    gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
    glow = np.exp(-2.2 * ((gx - x) ** 2 + (gy - y) ** 2) / radius ** 2) * (depth[y0:y1, x0:x1] > z - 1.5)
    img[y0:y1, x0:x1] += (255 - img[y0:y1, x0:x1]) * np.clip(glow[..., None] * light, 0, 1)


def film_picture(what):
    """One picture of a film, and which pixels are not the scenery."""
    name, tick, frame = what
    prone, keys = SHOTS[name]
    yaw, pitch, scale, middle = shot(keys, tick)
    size, scale, eye, t = (FILM[0] * FINER, FILM[1] * FINER), scale * FINER, 230, tick
    look, lie = camera(False, yaw, pitch), camera(prone, 0, 0)
    view = look @ lie
    arts = textures(flicker(tick - EYES) > 0.5)
    back = scenery(look, eye, scale, size, lie @ middle + look.T @ np.array([0, 0, -eye]), tick, prone)
    img, depth, _ = draw(frame, arts, view, middle, scale, size, back=back, eye=eye)
    img = img.astype(float)

    def seen(p):
        p = view @ (np.asarray(p, float) - middle)
        near = eye / max(eye + p[2], 10)
        return p[0] * scale * near + size[0] / 2, p[1] * scale * near + size[1] / 2, p[2], scale * near

    def flame(p, way, long, wide, light):
        """A white core and its halo, thinner and thinner."""
        long *= 0.9 + 0.2 * noise(min(tick, 74), p[0] // 1, 9)
        steps = max(14, int(long * 1.3))
        light = light * 14 / steps
        for k in np.linspace(0, 1, steps):
            x, y, z, one = seen(np.asarray(p) + np.asarray(way) * (0.4 + long * k))
            blob(img, depth, x, y, z, wide * 2.4 * (1 - 0.6 * k) * one, np.array([0.14, 0.42, 0.62]) * light * (1 - k))
            blob(img, depth, x, y, z, wide * (1 - 0.7 * k) * one, np.array([0.7, 0.9, 1.0]) * light * (1 - 0.8 * k))

    glow = np.asarray(Image.open(ENTITY / "mark7_pod_emissive.png").convert("RGBA"))[..., 3] > 0
    push = 1 - 0.5 * ease(t, MATCH, THERE + 2) * (1 - ease(t, SHUTS + 1, LEAVES + 1))
    for skin, normal, flat in frame["faces"]:
        at = np.array(flat).reshape(-1, 5)
        (u0, v0), (u1, v1) = np.round(at[:, 3:].min(0) * glow.shape[::-1]).astype(int), np.round(at[:, 3:].max(0) * glow.shape[::-1]).astype(int)
        if skin == 2 and u1 > u0 and v1 > v0 and glow[v0:v1, u0:u1].mean() > 0.3:
            flame(at[:, :3].mean(0), normal, 34 * push - 14, 1.9, 0.9 * push)
    light = flicker(t - THRUST)
    for limb, x, y in (("right_arm", -1, 10.4), ("left_arm", 1, 10.4), ("right_leg", 0, 12.2), ("left_leg", 0, 12.2)) if light else ():
        m = np.array(frame["limbs"][limb]).reshape(4, 4).T
        flame(m[:3, :3] @ np.array([x, y, 0]) + m[:3, 3], m[:3, 1], 9 if prone else 3, 1.3, light * 0.85)
    if prone:                                                                         # the air that goes by, slower as the thrusters catch them
        rush = 1 - ease(tick, THRUST + 1, THRUST + 13)
        for i in range(46):
            a, far = noise(i, 0, 11) * 2 * np.pi, 45 + 95 * noise(i, 1, 12)
            y = 170 - (340 * noise(i, 2, 13) + 1.6 * fallen(tick)) % 340
            for k in np.linspace(0, 1, 120):
                px, py, z, _ = seen(lie.T @ np.array([np.cos(a) * far, y + 34 * rush * k, np.sin(a) * far]))
                px, py = int(px), int(py)
                if 0 <= px < size[0] - 3 and 0 <= py < size[1] and depth[py, px] > z:
                    img[py, px:px + 3] += (255 - img[py, px:px + 3]) * 0.6 * rush * np.sin(np.pi * k)
    return np.asarray(Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize(FILM, Image.BOX)), depth[::FINER, ::FINER] < 1e9


def few(pixels, count):
    return Image.fromarray(pixels[None]).quantize(count, Image.Quantize.MEDIANCUT).getpalette()[:3 * count]


def reduced(picture, mask, theirs):
    """As a GIF has it: the same colours for them all along, however small they are, then its own for what is around."""
    some = Image.new("P", (1, 1))
    some.putpalette(theirs + few(picture[~mask], 110))
    return Image.fromarray(picture).quantize(palette=some, dither=Image.Dither.NONE)


def film(frames, args):
    names, ticks = [a for a in args if a in SHOTS] or list(SHOTS), [float(a) for a in args if a not in SHOTS]
    with ProcessPoolExecutor(4) as pool:
        for name in names:
            times = ticks or [float(t) for t in range(60 + STILL + 4)]
            pictures, shown = zip(*pool.map(film_picture, [(name, t, frames[min(t, GONE)]) for t in times]))
            if ticks:
                cells = [np.asarray(titled(picture, f"{t:g}")) for t, picture in zip(times, pictures)]
                cells += [np.zeros_like(cells[0])] * (-len(cells) % 6)
                out = OUT / f"film-{name}.png"
                Image.fromarray(np.concatenate([np.concatenate(cells[i:i + 6], 1) for i in range(0, len(cells), 6)])).resize((1800, 1800 * FILM[1] * (len(cells) // 6) // (6 * FILM[0]))).save(out)
            else:
                out = OUT / f"mark7-{name}.gif"
                theirs = few(np.concatenate([picture[mask][::5] for picture, mask in zip(pictures, shown)]), 116)
                images = [reduced(picture, mask, theirs) for picture, mask in zip(pictures, shown)]
                images[0].save(out, save_all=True, append_images=images[1:], duration=50, loop=0)
            print(out, out.stat().st_size // 1024, "KB")


def main():
    frames = {float(t): frame for t, frame in json.loads((OUT / "frames.json").read_text(encoding="utf-8")).items()}
    if "--film" in sys.argv:
        film(frames, sys.argv[sys.argv.index("--film") + 1:])
        return
    arts = textures()
    if "--strip" in sys.argv:
        first, last, step = (float(v) for v in sys.argv[sys.argv.index("--strip") + 1:][:3])
        views = [(False, 60, 10, (0, 4, 18)), (True, 105, 0, (0, 5, 18))]
        times = [t for t in np.arange(first, last + 1e-3, step) if t in frames]
        rows = []
        for prone, yaw, pitch, middle in views:
            cells = [np.asarray(titled(draw(frames[t], arts, camera(prone, yaw, pitch), middle, 3.7, (250, 230))[0], f"{t:g}")) for t in times]
            blank = np.zeros_like(cells[0])
            cells += [blank] * (-len(cells) % 8)
            rows += [np.concatenate(cells[i:i + 8], 1) for i in range(0, len(cells), 8)]
        Image.fromarray(np.concatenate(rows)).save(OUT / "strip.png")
        print(OUT / "strip.png")
        return
    size, cells = (520, 440), []
    for t, prone, yaw, pitch, scale, middle, title in SHEET:
        img, _, close = draw(frames[t], arts, camera(prone, yaw, pitch), middle, scale, size, wearer="de face" not in title)
        picture = titled(img, title)
        picture.save(OUT / f"{title.split('.')[0]}.png")
        cells.append(np.asarray(picture))
        print(title, "- pixels where two surfaces fight:", int((close < 0.004).sum()))
    Image.fromarray(np.concatenate([np.concatenate(cells[i:i + 4], 1) for i in (0, 4)])).save(OUT / "sheet.png")
    print(OUT / "sheet.png")


if __name__ == "__main__":
    main()
