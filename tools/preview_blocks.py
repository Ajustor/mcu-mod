"""Blocks drawn from what the game reads (block states, models, textures), without starting it.

Usage: python tools/preview_blocks.py jarvis_server[facing=south,half=lower,state=on] arc_generator[...]   -> build/blocks.png, side by side
       python tools/preview_blocks.py --jarvis    -> build/jarvis_states.png and build/jarvis_base.png
"""
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
PLACES = [ROOT / "src" / "main" / d / "assets" / "mcu" for d in ("resources", "generated")]
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}
NORMAL = {"up": (0, 1, 0), "down": (0, -1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0)}
SMOOTH = 3                      # each pixel of the picture is that many, both ways


# ------------------------------------------------------------------------------------------------ what the game reads
def read(kind, name):
    for place in PLACES:
        file = place / kind / (name.split(":")[-1] + ".json")
        if file.exists():
            return json.loads(file.read_text(encoding="utf-8"))
    raise FileNotFoundError(f"{kind}/{name}")


def model(name):
    """With what it takes from its parents."""
    if name.startswith("minecraft:"):
        return {}
    data = read("models", name)
    above = model(data["parent"]) if "parent" in data else {}
    return {**above, **data, "textures": {**above.get("textures", {}), **data.get("textures", {})}, "display": {**above.get("display", {}), **data.get("display", {})}}


PICTURES = {}


def picture(name):
    """The first frame, if it moves."""
    if name not in PICTURES:
        file = PLACES[0] / "textures" / (name.split(":")[-1] + ".png")
        image = np.asarray(Image.open(file).convert("RGBA"), float) / 255
        PICTURES[name] = image[:image.shape[1]] if file.with_name(file.name + ".mcmeta").exists() else image
    return PICTURES[name]


def around(axis, degrees):
    c, s = np.cos(np.radians(degrees)), np.sin(np.radians(degrees))
    return np.array({"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


def corners(face, a, b):
    """Top left, top right and bottom left of a face, as its picture is laid on it."""
    (x0, y0, z0), (x1, y1, z1) = a, b
    return np.array({"south": [(x0, y1, z1), (x1, y1, z1), (x0, y0, z1)], "north": [(x1, y1, z0), (x0, y1, z0), (x1, y0, z0)],
                     "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z1)], "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z0)],
                     "up": [(x0, y1, z0), (x1, y1, z0), (x0, y1, z1)], "down": [(x0, y0, z1), (x1, y0, z1), (x0, y0, z0)]}[face], float)


def quads(data, x=0, y=0, at=(0, 0, 0)):
    """Every face of a model, in blocks: three corners, its piece of picture, how bright it is by itself and by its side."""
    turn, out = around("y", -y) @ around("x", -x), []
    for e in data.get("elements", ()):
        spin = e.get("rotation")
        own = around(spin["axis"], spin["angle"]) if spin else np.eye(3)
        origin = np.array(spin["origin"] if spin else (8, 8, 8), float)
        for face, f in e["faces"].items():
            texture = f["texture"]
            while texture.startswith("#"):
                texture = data["textures"][texture[1:]]
            points = (corners(face, e["from"], e["to"]) - origin) @ own.T + origin
            points = ((points - 8) @ turn.T + 8) / 16 + at
            normal = turn @ own @ NORMAL[face]
            side = e.get("shade_direction_override") or max(NORMAL, key=lambda n: normal @ NORMAL[n])
            out.append((points, normal, picture(texture), f["uv"], e.get("light_emission", 0) / 15, SHADE[side]))
    return out


def holds(when, state):
    if "OR" in when:
        return any(holds(w, state) for w in when["OR"])
    if "AND" in when:
        return all(holds(w, state) for w in when["AND"])
    return all(state.get(k) in str(v).split("|") for k, v in when.items())


def block(text, at=(0, 0, 0)):
    """name[property=value,...], as in the game's commands."""
    name, properties = re.fullmatch(r"(\w+)(?:\[(.*)])?", text).groups()
    state = dict(p.split("=") for p in properties.split(",")) if properties else {}
    data = read("blockstates", name)
    if "multipart" in data:
        used = [part["apply"] for part in data["multipart"] if holds(part.get("when", {}), state)]
    else:
        used = [v for k, v in data["variants"].items() if not k or all(state.get(p.split("=")[0]) == p.split("=")[1] for p in k.split(","))]
        if len(used) != 1:
            raise ValueError(f"{text}: {len(used)} models")
    return [q for v in used for q in quads(model(v["model"]), v.get("x", 0), v.get("y", 0), at)]


def cable(at, *sides):
    return block("stark_cable[" + ",".join(f"{s}={str(s in sides).lower()}" for s in NORMAL) + "]", at)


# ------------------------------------------------------------------------------------------------ drawing
def draw(faces, eye, target, width, height, field=40.0, light=0.95, ground=(0.13, 0.145, 0.17), flat=None):
    """As the game lights it: by the side a face looks to, and by itself. flat: blocks across the picture, without perspective."""
    w, h = width * SMOOTH, height * SMOOTH
    eye, target = np.array(eye, float), np.array(target, float)
    ahead = (target - eye) / np.linalg.norm(target - eye)
    right = np.cross(ahead, (0, 1, 0) if abs(ahead[1]) < 0.999 else (0, 0, -1))
    right /= np.linalg.norm(right)
    view, zoom = np.array([right, np.cross(right, ahead), ahead]), h / 2 / np.tan(np.radians(field / 2))
    image, depth, later = np.ones((h, w, 3)) * ground, np.full((h, w), np.inf), []

    def paint(points, pixels, uv, shine, side, solid):
        nonlocal image
        p = (points - eye) @ view.T
        o, du, dv = p[0], p[1] - p[0], p[2] - p[0]
        ends = np.array([o, o + du, o + dv, o + du + dv])
        if flat is None and ends[:, 2].min() < 0.05:
            return
        k = w / flat if flat else zoom / ends[:, 2]
        sx, sy = w / 2 + ends[:, 0] * k, h / 2 - ends[:, 1] * k
        x0, x1 = max(0, int(sx.min())), min(w, int(sx.max()) + 2)
        y0, y1 = max(0, int(sy.min())), min(h, int(sy.max()) + 2)
        if x0 >= x1 or y0 >= y1:
            return
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5 - w / 2, h / 2 - np.arange(y0, y1) - 0.5)
        # Where the line of sight of each pixel meets the face: start + t * way = o + a * du + b * dv.
        n = np.cross(du, dv)
        if flat:
            start, way = np.stack([gx * flat / w, gy * flat / w, np.zeros_like(gx)], -1), np.array([0.0, 0, 1])
        else:
            start, way = np.zeros(3), np.stack([gx / zoom, gy / zoom, np.ones_like(gx)], -1)
        slope = way @ n
        with np.errstate(divide="ignore", invalid="ignore"):
            t = ((o - start) @ n) / slope
            hit = start + t[..., None] * way - o
        a, b = hit @ du / (du @ du), hit @ dv / (dv @ dv)
        seen = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (t < depth[y0:y1, x0:x1])
        if not seen.any():
            return
        size_y, size_x = pixels.shape[:2]
        tx = np.clip(((uv[0] + (uv[2] - uv[0]) * a[seen]) / 16 * size_x).astype(int), 0, size_x - 1)
        ty = np.clip(((uv[1] + (uv[3] - uv[1]) * b[seen]) / 16 * size_y).astype(int), 0, size_y - 1)
        texel = pixels[ty, tx]
        alpha = texel[:, 3]
        rows, columns = np.nonzero(seen)
        rows, columns = rows + y0, columns + x0
        colour = texel[:, :3] * side * max(shine, light)
        if solid:
            kept = alpha > 0.1
            image[rows[kept], columns[kept]] = colour[kept]
            depth[rows[kept], columns[kept]] = t[seen][kept]
        else:
            image[rows, columns] = image[rows, columns] * (1 - alpha[:, None]) + colour * alpha[:, None]

    for points, normal, pixels, uv, shine, side in faces:
        away = ahead if flat else points.mean(0) - eye
        if normal @ away >= 0:                      # its back
            continue
        glass = ((pixels[..., 3] > 0.02) & (pixels[..., 3] < 0.98)).any()
        (later.append((np.linalg.norm(points.mean(0) - eye), points, pixels, uv, shine, side)) if glass else paint(points, pixels, uv, shine, side, True))
    for _, *face in sorted(later, key=lambda f: -f[0]):
        paint(*face, False)
    big = Image.fromarray((np.clip(image, 0, 1) * 255).astype(np.uint8))
    return big.resize((width, height), Image.LANCZOS)


def slot(name, size=64):
    """The item in the inventory, on the grey of a slot."""
    data = model(read("items", name)["model"]["model"])
    pose = data["display"]["gui"]
    turn, scale = around("x", pose["rotation"][0]) @ around("y", pose["rotation"][1]) @ around("z", pose["rotation"][2]), pose["scale"][0]
    faces = [(((p - 0.5) @ turn.T) * scale + np.array(pose["translation"]) / 16, turn @ n, *rest) for p, n, *rest in quads(data)]
    return draw(faces, (0, 0, 5), (0, 0, 0), size, size, light=1, ground=(0.545, 0.545, 0.545), flat=1.0)


def box(low, high, colour):
    """A plain wall, in blocks, with a faint line around each block."""
    out = []
    for face in NORMAL:
        axis = {"up": 1, "down": 1, "north": 2, "south": 2}.get(face, 0)
        for x in range(low[0], high[0]):
            for y in range(low[1], high[1]):
                for z in range(low[2], high[2]):
                    here, outer = (x, y, z)[axis], NORMAL[face][axis] > 0
                    if here != (high[axis] - 1 if outer else low[axis]):
                        continue
                    tile = np.ones((16, 16, 4)) * (*colour, 1)
                    tile[..., :3] *= (0.97 + 0.05 * np.random.RandomState(x * 31 + y * 17 + z * 7 & 1023).rand(16, 16))[..., None]
                    tile[0, :, :3] *= 0.9
                    tile[:, 0, :3] *= 0.9
                    out.append((corners(face, (x, y, z), (x + 1, y + 1, z + 1)), np.array(NORMAL[face], float), tile, (0, 0, 16, 16), 0, SHADE[face]))
    return out


# ------------------------------------------------------------------------------------------------ the sheets
def font(size):
    return ImageFont.truetype("arial.ttf", size) if sys.platform == "win32" else ImageFont.load_default()


def label(sheet, at, text, size=20, colour="#D5DBE3"):
    ImageDraw.Draw(sheet).text(at, text, colour, font(size), anchor="mm")


FLOOR, WALL, WALL_DARK = (0.50, 0.50, 0.49), (0.80, 0.80, 0.78), (0.62, 0.64, 0.66)


def server(state, at=(0, 0, 0), facing="south"):
    x, y, z = at
    return [q for half, up in (("lower", 0), ("upper", 1)) for q in block(f"jarvis_server[facing={facing},half={half},state={state}]", (x, y + up, z))]


def states_sheet():
    """The four blocks in all their states; then as they are six blocks away, and in the inventory."""
    sheet = Image.new("RGB", (1640, 1890), "#1B1F25")
    floor = box((-3, -1, -3), (4, 0, 3), FLOOR)
    generator = block("arc_generator[facing=south,lit=true,reactor=2]") + cable((1, 0, 0), "west", "east")
    for i, (text, faces, middle) in enumerate((("jarvis_server[state=off]", server("off"), 0.95), ("jarvis_server[state=on]", server("on"), 0.95), ("jarvis_server[state=reserve]", server("reserve"), 0.95),
                                               ("from behind", server("on", facing="north"), 0.95), ("arc_generator, stark_cable, same scale", generator, 0.95))):
        sheet.paste(draw(faces + floor, (2.75, 2.2, 4.75), (0.5, middle, 0.5), 320, 640, 33), (10 + 326 * i, 10))
        label(sheet, (170 + 326 * i, 666), text, 17)
    for row, (name, states) in enumerate((("jarvis_speaker", ("state=off", "state=on", "state=speaking")), ("jarvis_relay", ("powered=false", "powered=true")), ("jarvis_sensor", ("state=off", "state=ok", "state=warning")))):
        top = 690 + 340 * row
        shown = [(f"{name}[{state}]", block(f"{name}[facing=south,{state}]") + box((-1, -1, -1), (2, 2, 0), WALL_DARK), (1.35, 1.05, 1.75), (0.5, 0.48, 0.1), 27) for state in states]
        shown.append(("from behind", block(f"{name}[facing=south,{states[1]}]"), (-0.55, 1.15, -1.5), (0.5, 0.5, 0.15), 27))
        # Between a floor and a ceiling, close to each other.
        both = block(f"{name}[facing=up,{states[1]}]") + block(f"{name}[facing=down,{states[1]}]", (0, 0.25, 0)) + box((0, -1, 0), (1, 0, 1), WALL_DARK)
        both += [(p + (0, 1.25, 0), *rest) for p, *rest in box((0, 0, 0), (1, 1, 1), WALL_DARK)]
        shown.append(("facing=up, facing=down", both, (1.7, 0.625, 2.9), (0.5, 0.625, 0.5), 30))
        if len(states) == 2:                        # room for one more: at 1080 pixels high and the usual field of view, a block six blocks away is 128 wide
            far = box((-1, -1, -1), (4, 2, 0), WALL_DARK)
            for x, text in enumerate(("jarvis_speaker[facing=south,state=on]", "jarvis_relay[facing=south,powered=true]", "jarvis_sensor[facing=south,state=ok]")):
                far += block(text, (x * 0.85, 0.35, 0))
            shown.insert(2, ("as they are from six blocks away", far, (1.35, 0.95, 6), (1.35, 0.85, 0), 2 * float(np.degrees(np.arctan(150 / 128 / 6)))))
        for i, (text, faces, eye, target, field) in enumerate(shown):
            sheet.paste(draw(faces, eye, target, 320, 300, field), (10 + 326 * i, top))
            label(sheet, (170 + 326 * i, top + 316), text, 17)
    x = 10
    for size in (128, 64, 48):
        for name in ("jarvis_server", "jarvis_speaker", "jarvis_relay", "jarvis_sensor", *(("suit_station", "stark_cable") if size < 128 else ())):
            sheet.paste(slot(name, size), (x, 1730))
            x += size + 4
        x += 24
    label(sheet, (x + 110, 1790), "inventory, at three sizes", 17)
    return sheet


def base_scene():
    """The server between two walls. Its cables go through them: to the generator, which the sensor watches, and to what is behind the wall, where
    those of the speaker and of the relay come from."""
    faces = box((-3, -1, -3), (10, 0, 6), FLOOR) + box((-3, 0, -3), (10, 3, -2), (0.3, 0.31, 0.33))
    holes = {(0, 1, -1), (6, 1, -1), (6, 0, -1), (2, 0, 0), (4, 0, 0)}
    for x, y, z in [(x, y, -1) for x in range(-3, 10) for y in range(3)] + [(x, y, 0) for x in (2, 4) for y in range(3)]:
        if (x, y, z) not in holes:
            faces += box((x, y, z), (x + 1, y + 1, z + 1), WALL if z < 0 else WALL_DARK)
    faces += server("on", (3, 0, 0))
    faces += block("arc_generator[facing=south,lit=true,reactor=2]", (-1, 0, 0)) + block("jarvis_sensor[facing=up,state=ok]", (-1, 1, 0))
    faces += cable((0, 0, 0), "west", "east") + cable((1, 0, 0), "west", "east") + cable((2, 0, 0), "west", "east") + cable((4, 0, 0), "west", "east") + cable((5, 0, 0), "west", "east") + cable((6, 0, 0), "west", "north")
    faces += cable((6, 0, -1), "south", "north") + cable((6, 1, -1), "north", "south") + block("jarvis_relay[facing=south,powered=true]", (6, 1, 0))
    faces += cable((0, 1, -1), "north", "south") + block("jarvis_speaker[facing=south,state=speaking]", (0, 1, 0))
    return faces


def main():
    out = ROOT / "build"
    out.mkdir(exist_ok=True)
    if "--jarvis" in sys.argv:
        states_sheet().save(out / "jarvis_states.png")
        draw(base_scene(), (3.9, 1.8, 6.4), (3.1, 1.05, 0), 1600, 900, 45, 0.75).save(out / "jarvis_base.png")
        return
    shown = [draw(block(text), (2.1, 1.9, 2.9), (0.5, 0.6, 0.5), 420, 520, 34) for text in sys.argv[1:]]
    sheet = Image.new("RGB", (420 * len(shown), 520))
    for i, one in enumerate(shown):
        sheet.paste(one, (420 * i, 0))
    sheet.save(out / "blocks.png")


if __name__ == "__main__":
    main()
