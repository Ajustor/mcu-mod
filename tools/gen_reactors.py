"""The four arc reactors in three dimensions: in the hand, on the chest and plugged into the Arc Motor (gen_arc_motor.py).

Usage: python tools/gen_reactors.py [--preview picture.png]     with --preview, only the picture is written
"""
import math
import sys

from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade

NAMES = ("arc_reactor", "arc_reactor_mark2", "arc_reactor_new_element", "arc_reactor_nanotech")
SIDES = ("north", "south", "east", "west", "up", "down")


# ------------------------------------------------------------------------------------------------ textures
def metal(colour, seed, brushed=0.12):
    def px(x, y):
        c = shade(rgba(colour), 0.94 - brushed / 2 + brushed * noise(x, y // 4, seed))
        return shade(c, 1.22) if y % 8 == 0 else shade(c, 0.72) if y % 8 == 7 else c
    return px


def wound(x, y):                                    # copper wire, turn upon turn
    return shade(rgba("#C8743C"), (1.25, 0.98, 0.58)[y % 3] * (0.95 + 0.1 * noise(x, y, 402)))


def light(on):
    colour = "#A6F6FF" if on else "#2C4A52"
    return lambda x, y: shade(rgba(colour), 0.96 + 0.1 * noise(x, y, 403))


def edges(x, y, side, corner):
    """Within a triangle, point down, whose corners are cut: how far its sides and its corners are from the middle."""
    far = [x * math.cos(math.radians(a)) + y * math.sin(math.radians(a)) for a in (90, 210, 330, 30, 150, 270)]
    return max(far[:3]) < side and max(far[3:]) < corner


def heart(kind, on):
    """What shines in the middle, 32 x 32."""
    white, cyan, deep = ("#FFFFFF", "#8DF1FF", "#2FC4E8") if on else ("#5E7C84", "#36555D", "#223840")

    def px(x, y):
        dx, dy = x - 15.5, y - 15.5
        d = math.hypot(dx, dy)
        if kind == 2:                               # triangle, point down
            edge = min((29.5 - y) * 0.56 - abs(dx), y - 2)
            return CLEAR if edge < 0 else rgba(deep) if edge < 1.5 else rgba(cyan) if edge < 4 else rgba(white)
        if kind == 3:                               # the pane behind the grille
            return rgba(white) if d < 3.5 else rgba("#C4F8FF" if on else "#4C6A72") if d < 6.5 else rgba(cyan) if edges(dx * 0.45, -dy * 0.45, 5.4, 7) else CLEAR
        if d > 15.6:
            return CLEAR
        if kind == 0:                               # behind a grille
            if d > 12 or x % 6 == 0 or y % 6 == 0:
                return shade(rgba(deep), 0.85)
            return rgba(white) if d < 7 else rgba(cyan)
        return rgba(white) if d < 8 else rgba(cyan) if d < 11 else rgba(deep) if d < 12.5 else rgba(cyan)
    return px


# ------------------------------------------------------------------------------------------------ shapes
class Shape:
    """Around (8, 8), its face to the south; metal and light apart, so that the light can be put out."""

    def __init__(self):
        self.parts = []

    def block(self, x0, y0, z0, x1, y1, z1, texture, angle=0.0, glow=False, around=(8, 8)):
        self.parts.append(((x0, y0, z0), (x1, y1, z1), texture, angle, glow, around))
        return self

    def ring(self, n, inner, outer, z0, z1, texture, phase=0.0, fill=1.0, glow=False, half=None, around=(8, 8)):
        """n blocks in a circle, side by side; fill < 1 leaves room between them."""
        half = outer * math.tan(math.pi / n) * fill if half is None else half
        (cx, cy) = around
        for i in range(n):
            lift = 0.012 * (i % 2)                  # neighbours overlap a little: never in the same plane
            self.block(cx - half, cy + inner, z0 - lift, cx + half, cy + outer, z1 + lift, texture, phase + 360 * i / n, glow, around)
        return self

    def disc(self, n, radius, z0, z1, texture, glow=False):
        half = radius * math.tan(math.pi / n)
        for i in range(n // 2):
            self.block(8 - half, 8 - radius, z0 - 0.012 * i, 8 + half, 8 + radius, z1 + 0.012 * i, texture, 360 * i / n, glow)
        return self

    def picture(self, radius, z, texture, dy=0.0):
        self.parts.append(((8 - radius, 8 - radius + dy, z), (8 + radius, 8 + radius + dy, z), texture, 0.0, True, (8, 8)))
        return self


def plug(s, body, core, contact, pins):
    """What goes into the chest, or into a suit: a barrel in two steps, lugs that lock it with a quarter turn, contacts."""
    s.disc(12, 5.4, 4.2, 6, body).ring(3, 5.3, 6.4, 4.5, 5.3, contact, phase=30, half=0.9)
    s.disc(12, 3.9, 2.4, 4.2, core).ring(12, 3.9, 4.3, 3, 3.5, contact)
    s.ring(12, 2.7, 3.4, 1.9, 2.4, body)
    if pins == 1:
        return s.disc(8, 1.1, 0.8, 2.4, contact)
    return s.ring(pins, 1, 1.9, 1.1, 2.4, contact, half=0.45)


def cave():
    """Made in a cave: copper wound by hand around a tube of light, a grille, wires soldered across."""
    s = Shape().disc(12, 7, 6, 6.8, "iron").ring(16, 7, 7.9, 6, 8.8, "iron")
    s.ring(16, 4.5, 6.7, 6.8, 8.2, "light", glow=True)
    s.ring(10, 4.2, 7.1, 6.8, 9.3, "copper", fill=0.5)
    s.ring(12, 3.1, 4.1, 6.8, 9, "iron").picture(3.2, 8.7, "heart")
    for angle in (18, 162, 270):                    # wires, from the core over the coils
        s.block(7.75, 11.2, 9.3, 8.25, 15.6, 9.7, "wire", angle)
        s.block(7.5, 11, 8.8, 8.5, 11.8, 9.9, "solder", angle)
    s.ring(4, 7.2, 8.0, 8.8, 9.2, "solder", phase=45, fill=0.09)
    s.ring(2, 3.4, 5.6, 3.4, 4, "wire", phase=75, half=0.3).ring(2, 5, 5.9, 3.2, 4.2, "solder", phase=75, half=0.5)
    return plug(s, "iron", "dark", "copper", 1)


def refined():
    """The same thing, made again at home: polished rings, ten windows of light between thin coils."""
    s = Shape().disc(12, 6.9, 6, 6.8, "dark").ring(20, 7.2, 8, 6, 9.2, "silver").ring(20, 6.6, 7.2, 6.6, 8.6, "dark")
    s.ring(10, 4.5, 6.4, 6.8, 8.5, "light", fill=0.66, glow=True)
    s.ring(10, 4.3, 6.8, 6.8, 9, "silver", phase=18, fill=0.24)
    s.ring(10, 5, 6, 6.8, 9.25, "copper", phase=18, fill=0.3)
    s.ring(16, 3.5, 4.3, 6.8, 9.5, "silver").picture(3.6, 8.8, "heart")
    return plug(s.ring(12, 1.9, 2.3, 8.8, 9.2, "silver"), "silver", "dark", "gold", 1)


def new_element():
    """The triangle, point down, held in a round frame by three clamps."""
    s = Shape().disc(12, 7, 6, 6.8, "dark").ring(20, 7.1, 8, 6, 9.2, "silver").ring(20, 6.6, 7.0, 6.8, 7.8, "light", glow=True)
    s.ring(3, 3.05, 3.65, 6.8, 9.4, "silver", fill=0.97)
    s.ring(3, 4.1, 6.5, 6.8, 8.4, "copper", fill=0.2)
    s.ring(3, 3.65, 7.2, 6.8, 8.9, "steel", fill=0.07)
    s.ring(3, 6.2, 7.3, 6.8, 9, "steel", phase=60, fill=0.13)
    return plug(s.picture(5.6, 8.9, "heart", dy=-1.6), "silver", "steel", "gold", 3)


def nanotech():
    """The casing the suit comes out of: a triangle with cut corners, point down, of pale metal; a pane of light behind a black
    grille, whose bars follow the sides; two gold catches on top."""
    s = Shape().ring(3, 0, 5.9, 6.15, 7, "dark", half=5.3).ring(3, 0, 7.5, 6.2, 6.95, "dark", phase=60, half=2.2)
    s.ring(3, 5, 6, 6, 9, "silver", half=5.3).ring(3, 6.6, 7.8, 6, 8.9, "silver", phase=60, half=2.45)
    s.ring(3, 4.7, 5.05, 7, 8.75, "dark", half=5).ring(3, 6.3, 6.65, 7, 8.7, "dark", phase=60, half=2)
    s.picture(7.2, 8.3, "heart")
    s.ring(3, 2.4, 2.8, 8, 8.65, "dark", half=5).ring(3, 3.7, 4, 8, 8.6, "dark", half=5.2)     # along the sides
    s.ring(3, 2.7, 4.8, 8, 8.7, "dark", half=0.45).ring(3, 4.7, 6.4, 8, 8.55, "dark", phase=60, half=0.35)
    for x in (5.95, 10.05):
        s.block(x - 0.75, 13.3, 6.6, x + 0.75, 14.6, 8.6, "steel").block(x - 0.3, 13.1, 8.6, x + 0.3, 14.9, 9.1, "gold")
    for angle in (120, 240):                        # ribs down the flanks
        for x in (-1.6, 0.2, 2.0):
            s.block(8 + x - 0.6, 13.9, 6.3, 8 + x + 0.6, 14.7, 8.3, "steel", angle)
    return s


SHAPES = (cave, refined, new_element, nanotech)
METALS = {"iron": metal("#5B5A5C", 404, 0.3), "steel": metal("#59616C", 405), "dark": metal("#2A2E35", 406), "silver": metal("#C3CAD3", 407),
          "gold": metal("#D9A441", 408), "copper": wound, "wire": lambda x, y: shade(rgba("#A33A2E"), 0.8 + 0.35 * noise(x, y, 409)), "solder": metal("#B9B6A8", 410)}


def textures(index, on):
    paths = {name: f"mcu:block/reactor_{name}" for name in METALS}
    end = "_on" if on else ""
    return paths | {"light": f"mcu:block/reactor_light{end}", "heart": f"mcu:block/reactor_heart_{index}{end}", "particle": "mcu:block/reactor_steel"}


def elements(index, on, scale=1.0, back=None, depth=1.0, plugged=False):
    """For a model; back: where its back goes, if it is plugged into something (its own is at 6); plugged: without the plug behind it."""
    out = []

    def at(p):
        return [round(8 + (p[0] - 8) * scale, 4), round(8 + (p[1] - 8) * scale, 4), round(p[2] if back is None else back + (p[2] - 6) * depth, 4)]
    for low, high, texture, angle, glow, around in SHAPES[index]().parts:
        if plugged and high[2] <= 6:
            continue
        element = {"from": at(low), "to": at(high)}
        if angle % 360:
            element["rotation"] = {"origin": [*at((*around, 6))[:2], 8], "axis": "z", "angle": round((angle + 180) % 360 - 180, 3)}
        w, h, d = (high[i] - low[i] for i in range(3))
        if d == 0:
            element["faces"] = {"south": {"texture": "#heart", "uv": [0, 0, 16, 16]}, "north": {"texture": "#heart", "uv": [16, 0, 0, 16]}}
        else:                                       # two pixels a unit, as on the icons
            size = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
            element["faces"] = {f: {"texture": f"#{texture}", "uv": [0, 0, round(min(16, u * 2), 3), round(min(16, v * 2), 3)]} for f, (u, v) in size.items()}
        if glow and on:
            element["light_emission"] = 15
            if plugged:                             # as bright on a side of a block as on its top
                element["shade_direction_override"] = "up"
        out.append(element)
    return out


def pose(rotation, translation, scale):
    return {"rotation": rotation, "translation": translation, "scale": [scale] * 3}


DISPLAY = {"gui": pose([12, -24, 0], [0, 0, 0], 0.98), "ground": pose([0, 0, 0], [0, 2, 0], 0.5), "fixed": pose([0, 180, 0], [0, 0, 0], 0.9),
           "thirdperson_righthand": pose([0, 0, 0], [0, 3, 1], 0.45), "thirdperson_lefthand": pose([0, 0, 0], [0, 3, 1], 0.45),
           "firstperson_righthand": pose([0, 14, 0], [1, 3.4, 0], 0.38), "firstperson_lefthand": pose([0, -14, 0], [1, 3.4, 0], 0.38)}


def main():
    for name, paint in METALS.items():
        write_png(TEX / "block" / f"reactor_{name}.png", 16, 16, paint)
    for on in (False, True):
        end = "_on" if on else ""
        write_png(TEX / "block" / f"reactor_light{end}.png", 16, 16, light(on))
        for i, name in enumerate(NAMES):
            write_png(TEX / "block" / f"reactor_heart_{i}{end}.png", 32, 32, heart(i, on))
            # On the chest it is put out: the light over it is ArcReactorLayer, which follows the charge.
            dump(ASSETS / "models" / "item" / f"{name}{'' if on else '_off'}.json",
                 {"gui_light": "front", "textures": textures(i, on), "elements": elements(i, on), "display": DISPLAY})
            if not on:
                dump(ASSETS / "items" / f"{name}_off.json", {"model": {"type": "minecraft:model", "model": f"mcu:item/{name}_off"}})
    for i in range(len(NAMES)):
        image, shines = draw(i, 0, 0, True, 64, 16)
        write_png(TEX / "entity" / f"reactor_light_{i}.png", 64, 64, lambda x, y: (*map(int, image[y, x]), 255) if shines[y, x] else CLEAR)


# ------------------------------------------------------------------------------------------------ preview
def draw(row, yaw, pitch, on, size, across=19):
    """The reactor as the game draws it, and where one sees its light. across: units in the width of the picture."""
    import numpy as np

    def paint(fn, n):
        return np.array([[fn(x, y) for x in range(n)] for y in range(n)], dtype=np.uint8)
    art = {name: paint(fn, 16) for name, fn in METALS.items()} | {"light": paint(light(on), 16), "heart": paint(heart(row, on), 32)}
    image, depth, shines = np.full((size, size, 3), (118, 124, 132), np.float64), np.full((size, size), -1e9), np.zeros((size, size), bool)
    a, b, k = math.radians(yaw), math.radians(pitch), size / across
    turn = np.array([[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]]) @ np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    for (x0, y0, z0), (x1, y1, z1), texture, angle, glow, around in SHAPES[row]().parts:
        middle, c, s = np.array([*around, 8.0]), math.cos(math.radians(angle)), math.sin(math.radians(angle))
        spin = np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
        faces = {"south": ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1), 1.0), "east": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1), 0.7), "west": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0), 0.7),
                 "up": ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1), 0.95), "down": ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0), 0.55), "north": ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0), 0.85)}
        for name, (o, u, v, lit) in faces.items():
            if z0 == z1 and name != "south":
                continue
            o, u, v = (turn @ (spin @ (np.array(p) - middle) + middle - 8) for p in (o, u, v))
            u, v = u - o, v - o
            det = u[0] * v[1] - u[1] * v[0]
            if det >= -1e-9:                        # seen from behind
                continue
            ends = [(p[0] * k + size / 2, size / 2 - p[1] * k) for p in (o, o + u, o + v, o + u + v)]
            l, r = max(0, int(min(p[0] for p in ends))), min(size - 1, int(max(p[0] for p in ends)) + 1)
            t, d = max(0, int(min(p[1] for p in ends))), min(size - 1, int(max(p[1] for p in ends)) + 1)
            gx, gy = np.meshgrid(np.arange(l, r + 1), np.arange(t, d + 1))
            px, py = (gx + 0.5 - size / 2) / k - o[0], (size / 2 - gy - 0.5) / k - o[1]
            s1, s2 = (px * v[1] - py * v[0]) / det, (py * u[0] - px * u[1]) / det
            z = o[2] + s1 * u[2] + s2 * v[2]
            tex, n = art[texture], art[texture].shape[0]
            span = (n, n) if texture == "heart" else (min(16, np.linalg.norm(u) * 2), min(16, np.linalg.norm(v) * 2))
            colour = tex[np.clip((s2 * span[1]).astype(int), 0, n - 1), np.clip((s1 * span[0]).astype(int), 0, n - 1)]
            here = np.s_[t:d + 1, l:r + 1]
            keep = (s1 >= 0) & (s1 < 1) & (s2 >= 0) & (s2 < 1) & (z > depth[here]) & (colour[..., 3] > 127)
            depth[here][keep], shines[here][keep] = z[keep], glow
            image[here][keep] = colour[..., :3][keep] * (1 if glow and on else lit)
    return image.clip(0, 255).astype(np.uint8), shines


def preview(path, size=300):
    """Without the game: from the front, put out, from the side and from behind."""
    from PIL import Image
    views = ((0, 0, True), (-24, 12, True), (-24, 12, False), (-80, 12, True), (-142, 14, True))
    sheet = Image.new("RGB", (size * len(views), size * 4))
    for row in range(4):
        for col, view in enumerate(views):
            sheet.paste(Image.fromarray(draw(row, *view, size)[0]), (col * size, row * size))
    sheet.save(path)


if __name__ == "__main__":
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1])
    else:
        main()
