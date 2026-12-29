"""The arrival of the Mark VII drawn without starting the game, from the very faces the game would draw.

First, the faces:  MCU_POD_PICTURES=1 ./gradlew test --tests '*PodPlatesTest'   -> build/mark7/frames.json
Usage: python tools/preview_pod.py                 -> build/mark7/sheet.png, and each picture by itself
       python tools/preview_pod.py --strip 0 60 2  -> build/mark7/strip.png, moments that frames.json has, small
"""
import json
import sys
import unicodedata
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build" / "mark7"
ENTITY = ROOT / "src" / "main" / "resources" / "assets" / "mcu" / "textures" / "entity"
SKINS = [ENTITY / "suit" / "mark7.png", ENTITY / "suit_lining.png", ENTITY / "mark7_pod.png"]
UNLIT = (91, 122, 128)          # the light of the chest, which the game draws by itself
SKY, GROUND = (126, 142, 164), (104, 112, 108)
LIGHT = np.array([-0.35, -0.85, -0.4]) / np.linalg.norm([-0.35, -0.85, -0.4])
# moment, prone, yaw, pitch, pixels per unit, middle of the picture in the space of the body, title
SHEET = [
    (10.0, True, 118, 14, 7, (0, 5, 18), "1. le pod plonge"),
    (16.0, False, 142, 14, 11.5, (0, 7, 9), "2. plié, dans le dos"),
    (21.5, False, 150, 16, 9, (0, 3, 12), "3. il se déplie"),
    (26.5, False, 0, 0, 8.2, (0, -0.5, 10), "4. déplié, de face"),
    (26.5, False, 180, 0, 8.2, (0, -0.5, 10), "5. déplié, de dos"),
    (26.5, False, 90, 0, 8.2, (0, -0.5, 8), "6. déplié, de côté"),
    (38.0, True, 128, 28, 9.5, (0, 5, 2), "7. à moitié refermé, en chute"),
    (60.0, False, 35, 10, 11.5, (0, 8, 0), "8. fermé : l'armure portée"),
]


def turn_x(a):
    a = np.radians(a)
    return np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])


def turn_y(a):
    a = np.radians(a)
    return np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])


def textures():
    all_ = [np.asarray(Image.open(path).convert("RGBA")).astype(float) for path in SKINS]
    for art in all_:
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


def draw(frame, arts, view, middle, scale, size, wearer=True, only=None):
    """Nearest wins, as in the game. Returns the picture, the depth, and how close the two nearest different colours are."""
    w, h = size
    img = np.empty((h, w, 3))
    img[:] = np.linspace(SKY, GROUND, h)[:, None]
    depth, close = np.full((h, w), 1e9), np.full((h, w), 1e9)
    faces = body(frame["limbs"]) if wearer else []
    for skin, normal, flat in frame["faces"]:
        if only is None or skin in only:
            at = np.array(flat).reshape(-1, 5)
            faces.append((skin, np.array(normal), at[:, :3], at[:, 3:]))
    for skin, normal, at, uv in faces:
        p = (view @ (at - middle).T).T
        n = view @ normal
        x, y, z = p[:, 0] * scale + w / 2, p[:, 1] * scale + h / 2, p[:, 2]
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


def main():
    frames = {float(t): frame for t, frame in json.loads((OUT / "frames.json").read_text(encoding="utf-8")).items()}
    arts = textures()
    if "--strip" in sys.argv:
        first, last, step = (float(v) for v in sys.argv[sys.argv.index("--strip") + 1:][:3])
        views = [(False, 140, 15, (0, 9, 8)), (True, 120, 20, (0, 9, 8))]
        times = [t for t in np.arange(first, last + 1e-3, step) if t in frames]
        rows = []
        for prone, yaw, pitch, middle in views:
            cells = [np.asarray(titled(draw(frames[t], arts, camera(prone, yaw, pitch), middle, 5, (250, 230))[0], f"{t:g}")) for t in times]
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
