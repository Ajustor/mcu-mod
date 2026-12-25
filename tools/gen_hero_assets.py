"""Phase 1 hero assets: Mjolnir, Tesseract, ores, Hulk skin, beam.

Everything is drawn here from docs/palette.json (original art). Ores are overlays on the vanilla stone textures,
referenced by the models, never copied.
Usage: python tools/gen_hero_assets.py
"""
import json
import math

from gen_placeholder_textures import CLEAR, PAL, ROOT, rgba, write_png
from gen_shield_model import box, t
from gen_suit_textures import metal, noise, shade

ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu"
TEX = ASSETS / "textures"
THOR, HULK, STONES = PAL["thor"], PAL["hulk"], PAL["infinity_stones"]


def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


# ------------------------------------------------------------------------------------------------ Mjolnir
def six(uv, tex, glow=False):
    return {f: (uv, tex) for f in ("north", "south", "east", "west", "up", "down")}


def hammer(ox=0.0, oy=0.0, oz=0.0):
    """Uru head (10 x 6 x 6, bevelled ends), leather grip, pommel ring and strap. Head on top."""
    def b(x1, y1, z1, x2, y2, z2, faces):
        return box(x1 + ox, y1 + oy, z1 + oz, x2 + ox, y2 + oy, z2 + oz, faces)

    side, end = ((0, 0, 16, 9.6), "#head"), ((0, 9.6, 8, 16), "#head")
    body = {"north": side, "south": side, "up": side, "down": side, "east": end, "west": end}
    out = [
        b(4, 10, 5, 12, 16, 11, body),
        b(3.4, 10.4, 5.4, 4, 15.6, 10.6, six((0, 9.6, 8, 16), "#head")), b(12, 10.4, 5.4, 12.6, 15.6, 10.6, six((0, 9.6, 8, 16), "#head")),
        b(2.9, 11, 6, 3.4, 15, 10, six((8, 9.6, 16, 16), "#head")), b(12.6, 11, 6, 13.1, 15, 10, six((8, 9.6, 16, 16), "#head")),
        b(7, 9.2, 7, 9, 10, 9, six((8, 9.6, 16, 16), "#head")),
        b(7.2, 1.2, 7.2, 8.8, 9.2, 8.8, {f: ((0, 0, 4, 16), "#grip") for f in ("north", "south", "east", "west")}),
        b(6.9, 0.4, 6.9, 9.1, 1.4, 9.1, six((8, 9.6, 16, 16), "#head")),
        b(7.7, -2.4, 7.9, 8.3, 0.4, 8.1, six((4, 0, 6, 8), "#grip")),
    ]
    return out


def mjolnir_textures():
    iron = shade(rgba(THOR["cast_iron"]), 1.35)
    leather = rgba(THOR["leather"])

    def head(x, y):                         # 32x32: long side (top 19 rows), end face, plain metal
        if y < 19:
            c = metal(iron, x, y, 3, 0.09)
            m = min(x, 31 - x)
            if y in (0, 18) or x in (0, 31):
                return shade(c, 0.6)
            if y in (2, 16) and 3 <= m or m == 3 and 2 <= y <= 16:
                return shade(c, 0.72)       # engraved frame
            d = math.hypot(x - 15.5, y - 9)
            knot = abs(d - 4.6) < 0.7 or abs(d - 2.2) < 0.6 or (abs(abs(x - 15.5) - abs(y - 9)) < 0.8 and d < 6)
            return shade(c, 0.62) if knot else shade(c, 1.12) if y == 3 else c
        c = metal(iron, x, y, 5, 0.09)
        if x < 16:
            return shade(c, 0.65) if x in (0, 15) or y in (19, 31) else shade(c, 1.1)
        return shade(c, 0.85)

    def grip(x, y):
        if x < 8:
            wrap = (x + y) % 5
            return shade(leather, 1.35 if wrap in (0, 1) else 1.0 if wrap < 4 else 0.6)
        return shade(leather, 1.1 + 0.15 * noise(x, y, 2))

    for atlas in ("item", "block"):         # a block model may only use the block atlas
        write_png(TEX / atlas / "mjolnir_head.png", 32, 32, head)
        write_png(TEX / atlas / "mjolnir_grip.png", 16, 16, grip)


def mjolnir_models():
    textures = {"particle": "mcu:item/mjolnir_head", "head": "mcu:item/mjolnir_head", "grip": "mcu:item/mjolnir_grip"}
    display = {
        "thirdperson_righthand": t([0, 90, 0], [0, 5.5, 1], 0.85),
        "firstperson_righthand": t([0, 90, 8], [1, 3.5, 1], 0.68),
        "gui": t([20, 35, -38], [-0.6, -0.8, 0], 0.88),
        "ground": t([0, 0, 0], [0, 3, 0], 0.55),
        "fixed": t([0, 180, 45], [0, 0, 0], 0.9),
        "head": t([0, 0, 0], [0, 14, 0], 1),
    }
    dump(ASSETS / "models" / "item" / "mjolnir.json",
         {"textures": textures, "elements": hammer(), "display": display})
    # In the rock: head down, handle up, leaning a little.
    upside = []
    for e in hammer():
        (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
        upside.append({"from": [x1, 21 - y2, z1], "to": [x2, 21 - y1, z2], "faces": e["faces"],
                       "rotation": {"origin": [8, 7, 8], "axis": "z", "angle": 22.5}})
    rock = [
        box(0, 0, 0, 16, 5, 16, {**six((0, 0, 16, 5), "#rock"), "up": ((0, 0, 16, 16), "#rock"), "down": ((0, 0, 16, 16), "#rock")}),
        box(2, 5, 1, 14, 7, 15, {**six((2, 0, 14, 2), "#rock"), "up": ((2, 1, 14, 15), "#rock")}),
        box(9, 7, 9, 14, 9, 14, six((0, 0, 5, 5), "#rock")), box(2, 7, 2, 6, 8.5, 5, six((0, 0, 4, 3), "#rock")),
    ]
    dump(ASSETS / "models" / "block" / "mjolnir_rock.json",
         {"parent": "minecraft:block/block", "textures": {**{k: v.replace("item/", "block/") for k, v in textures.items()}, "particle": "minecraft:block/blackstone", "rock": "minecraft:block/blackstone"},
          "elements": rock + upside})


# ------------------------------------------------------------------------------------------------ Tesseract
def tesseract():
    blue = rgba(STONES["space"])

    def shell(x, y):                        # translucent glass, bright edges, electric veins
        edge = min(x, y, 31 - x, 31 - y)
        if edge == 0:
            return (190, 225, 255, 235)
        if edge == 1:
            return (110, 170, 255, 190)
        vein = abs(noise(x // 3, y // 3, 9)) < 0.13
        return (150, 205, 255, 170) if vein else (blue[0] + 20, blue[1] + 40, 255, 95 + int(25 * noise(x // 4, y // 4, 4)))

    def core(x, y):
        d = math.hypot(x - 7.5, y - 7.5) / 10
        return (int(235 - 120 * d), int(248 - 70 * d), 255, 255)

    write_png(TEX / "block" / "tesseract_shell.png", 32, 32, shell)
    write_png(TEX / "block" / "tesseract_core.png", 16, 16, core)

    def cube(a, b, tex):
        e = box(a, a - 4, a, b, b - 4, b, six((0, 0, 16, 16), tex))
        e["light_emission"] = 15
        e["shade"] = False
        return e
    dump(ASSETS / "models" / "block" / "tesseract.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": "mcu:block/tesseract_core", "shell": "mcu:block/tesseract_shell", "core": "mcu:block/tesseract_core"},
        "elements": [cube(6, 10, "#core"), cube(4, 12, "#shell")],
        "display": {"gui": t([30, 225, 0], [0, 3, 0], 1.1), "ground": t([0, 0, 0], [0, 3, 0], 0.5),
                    "fixed": t([0, 0, 0], [0, 4, 0], 1), "thirdperson_righthand": t([75, 45, 0], [0, 3.5, 2], 0.6),
                    "firstperson_righthand": t([0, 45, 0], [0, 4, 0], 0.7)}})


# ------------------------------------------------------------------------------------------------ ores & materials
METALS = {"palladium": ("#C9CDD3", "#8E9BB0"), "titanium": ("#8E9AA6", "#5A6672"), "vibranium": ("#8F7BFF", "#3E2F8F")}


def ores(metals=None):
    """Vibranium and Uru only lie in deepslate, and shine."""
    for name, (light, dark) in (metals or METALS).items():
        deep = name in ("vibranium", "uru")
        seed = sum(map(ord, name))

        def overlay(x, y):
            # a handful of angular nuggets
            for i in range(6):
                cx, cy = 3 + (seed * (i + 3) * 7) % 11, 2 + (seed * (i + 5) * 13) % 12
                r = 1.4 + (i % 3) * 0.5
                d = abs(x - cx) * 0.9 + abs(y - cy)
                if d <= r:
                    return shade(rgba(light), 1.15) if x + y < cx + cy else rgba(light) if d < r - 0.8 else rgba(dark)
                if d <= r + 1 and x + y > cx + cy:
                    return rgba(dark, 170)
            return CLEAR
        write_png(TEX / "block" / f"{name}_ore_overlay.png", 16, 16, overlay)
        variants = [(f"{name}_ore", "deepslate")] if deep else [(f"{name}_ore", "stone"), (f"deepslate_{name}_ore", "deepslate")]
        for block, rock in variants:
            def layer(tex, glow):
                faces = {}
                for f in ("north", "south", "east", "west", "up", "down"):
                    faces[f] = {"uv": [0, 0, 16, 16], "texture": tex, "cullface": f}
                e = {"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}
                if glow:
                    e["light_emission"] = 7
                return e
            top = "minecraft:block/deepslate_top" if rock == "deepslate" else "minecraft:block/stone"
            base = layer("#rock", False)
            base["faces"]["up"]["texture"] = base["faces"]["down"]["texture"] = "#top"
            dump(ASSETS / "models" / "block" / f"{block}.json", {
                "parent": "minecraft:block/block",
                "textures": {"particle": f"minecraft:block/{rock}", "rock": f"minecraft:block/{rock}", "top": top,
                             "ore": f"mcu:block/{name}_ore_overlay"},
                "elements": [base, layer("#ore", deep)]})


# ------------------------------------------------------------------------------------------------ Hulk skin
def hulk():
    """64x64 player skin (inner layer only): olive skin, heavy brow, black hair, torn purple trousers."""
    skin, trousers = shade(rgba(HULK["olive"]), 1.25), shade(rgba(HULK["indigo"]), 1.25)
    hair = rgba("#1A1D17")
    px = [[CLEAR] * 64 for _ in range(64)]

    def face(u, v, w, h, fn):
        for y in range(h):
            for x in range(w):
                px[v + y][u + x] = fn(x, y)

    def flesh(seed, light=1.0):
        return lambda x, y: shade(skin, light * (1 + 0.07 * noise(x // 2, y // 2, seed)))

    def front_head(x, y):
        m = min(x, 7 - x)
        if y <= 1 or y == 2 and m == 0:
            return hair
        if y == 3 and m in (1, 2):
            return shade(skin, 0.55)            # brow
        if y == 4 and m == 2:
            return rgba("#C6FF9E")
        if y == 4 and m == 1:
            return rgba("#F0F4E8")
        if y == 6 and m >= 2:
            return shade(skin, 0.5)
        return shade(skin, 1.08 if y == 5 else 0.95)

    def side_head(x, y):
        return hair if y <= 2 or y == 3 and x % 3 == 0 else flesh(3)(x, y)
    face(8, 8, 8, 8, front_head)
    face(0, 8, 8, 8, side_head)
    face(16, 8, 8, 8, side_head)
    face(24, 8, 8, 8, lambda x, y: hair if y <= 4 else flesh(4)(x, y))
    face(8, 0, 8, 8, lambda x, y: shade(hair, 1.2 + 0.3 * noise(x, y, 1)))
    face(16, 0, 8, 8, flesh(5, 0.7))

    def chest(x, y):
        m = min(x, 7 - x)
        if y >= 10:
            return shade(trousers, 0.8 if y == 10 else 1.0)
        if y == 4 or m == 3 and y > 4 or y in (6, 8) and m >= 1:
            return shade(skin, 0.72)            # pectorals, abdominals
        return shade(skin, 1.12 if y < 3 and m in (1, 2) else 1.0)
    face(20, 20, 8, 12, chest)
    back = lambda x, y: shade(trousers, 1.0) if y >= 10 else shade(skin, 0.78 if x in (3, 4) else 1.0)
    face(32, 20, 8, 12, back)
    for u in (16, 28):
        face(u, 20, 4, 12, lambda x, y: trousers if y >= 10 else flesh(6, 0.9)(x, y))
    face(20, 16, 8, 4, flesh(7, 1.1))
    face(28, 16, 8, 4, lambda x, y: trousers)

    def arm(x, y):
        return shade(skin, 0.72 if y in (4, 9) else 1.1 if y < 3 else 0.95 + 0.06 * noise(x, y, 8))

    def leg(x, y):
        torn = 7 + (x * 5 + 3) % 3
        return shade(trousers, 1 + 0.12 * noise(x // 2, y // 2, 9)) if y < torn else flesh(10, 0.95)(x, y)
    for u0, v0, fn in ((40, 16, arm), (32, 48, arm), (0, 16, leg), (16, 48, leg)):
        for i in range(4):
            face(u0 + i * 4, v0 + 4, 4, 12, fn)
        cap = flesh(11, 0.9) if fn is arm else (lambda x, y: trousers)
        face(u0 + 4, v0, 4, 4, cap)
        face(u0 + 8, v0, 4, 4, flesh(12, 0.7))
    write_png(TEX / "entity" / "hulk.png", 64, 64, lambda x, y: px[y][x])


# ------------------------------------------------------------------------------------------------ drawing
class Icon:
    """32x32 drawing surface with a few antialiased primitives, coordinates in 0..32."""

    def __init__(self, background):
        self.bg = rgba(background)
        self.ops = []

    def add(self, inside, colour):
        self.ops.append((inside, rgba(colour) if isinstance(colour, str) else colour))
        return self

    def disc(self, cx, cy, r, colour, hole=0.0):
        return self.add(lambda x, y: hole <= math.hypot(x - cx, y - cy) <= r, colour)

    def poly(self, points, colour):
        def inside(x, y):
            odd = False
            for (x1, y1), (x2, y2) in zip(points, points[1:] + points[:1]):
                if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
                    odd = not odd
            return odd
        return self.add(inside, colour)

    def line(self, x1, y1, x2, y2, w, colour):
        def inside(x, y):
            dx, dy = x2 - x1, y2 - y1
            s = max(0, min(1, ((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy)))
            return math.hypot(x - x1 - s * dx, y - y1 - s * dy) <= w / 2
        return self.add(inside, colour)

    def rays(self, cx, cy, r0, r1, n, w, colour, phase=0.0):
        for i in range(n):
            a = phase + i * 2 * math.pi / n
            self.line(cx + r0 * math.cos(a), cy + r0 * math.sin(a), cx + r1 * math.cos(a), cy + r1 * math.sin(a), w, colour)
        return self

    def star(self, cx, cy, r, colour, n=5):
        pts = []
        for i in range(2 * n):
            a = -math.pi / 2 + i * math.pi / n
            q = r if i % 2 == 0 else r * 0.42
            pts.append((cx + q * math.cos(a), cy + q * math.sin(a)))
        return self.poly(pts, colour)

    def bolt(self, x, y, s, colour):
        return self.poly([(x + s * a, y + s * b) for a, b in ((4, 0), (0, 7), (3, 7), (1, 13), (8, 5), (4.6, 5), (7, 0))], colour)


def beam():
    """Soft across its width (v), constant along it (u)."""
    def px(x, y):
        d = abs(y - 7.5) / 8
        return (255, 255, 255, int(255 * max(0, 1 - d * d) ** 1.5))
    write_png(TEX / "entity" / "beam.png", 16, 16, px)

    def round_glow(x, y):
        d = math.hypot(x - 15.5, y - 15.5) / 16
        return (255, 255, 255, int(255 * max(0, 1 - d) ** 1.8))
    write_png(TEX / "entity" / "glow.png", 32, 32, round_glow)


if __name__ == "__main__":
    mjolnir_textures()
    mjolnir_models()
    tesseract()
    ores()
    hulk()
    beam()
    print("hero assets written to", ASSETS)
