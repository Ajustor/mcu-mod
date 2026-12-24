"""Phase 1 hero assets: Mjolnir, Tesseract, ores, materials, serums, Hulk skin, beam, ability icons.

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


# A cast bar lying across the slot: bright top, its long side in shadow, the short end between the two.
INGOT = ("................",
         "................",
         "................",
         "..........oo....",
         "........oohhoo..",
         "......oohhllhloo",
         "....oohhllllllso",
         "..oohhllllllssdo",
         ".ohhllllllssdddo",
         "oehllllllssdddo.",
         "oeeellllssddoo..",
         "oeeeelssdddo....",
         "oeeeeesddoo.....",
         ".ooeeesdo.......",
         "...oooo.........",
         "................")


def ingot(light, dark):
    tones = {".": CLEAR, "o": shade(rgba(dark), 0.5), "h": shade(rgba(light), 1.3), "l": shade(rgba(light), 1.05),
             "s": shade(rgba(dark), 1.3), "d": shade(rgba(dark), 0.95), "e": shade(rgba(dark), 1.12)}

    def px(x, y):
        return tones[INGOT[y][x]]
    return px


def raw(light, dark, seed):
    def px(x, y):
        d = math.hypot(x - 7.5, (y - 8.5) * 1.15) + 1.3 * noise(x // 2, y // 2, seed)
        if d > 6.2:
            return CLEAR
        if d > 5.2:
            return shade(rgba(dark), 0.55)
        n = noise(x // 2, y // 2, seed + 5)
        return shade(rgba(light if n > -0.1 else dark), 1.1 if x + y < 14 else 0.85)
    return px


def bottle(liquid, glow):
    def px(x, y):
        if 6 <= x <= 9 and 1 <= y <= 2:
            return rgba("#9A7B55")
        if y == 3 and 5 <= x <= 10 or y == 4 and x in (5, 10):
            return rgba("#C8D4DC")
        inside = 4 <= x <= 11 and 5 <= y <= 14
        if not inside or (x in (4, 11) and y in (5, 14)):
            return (200, 214, 222, 200) if 6 <= x <= 9 and y == 4 else CLEAR
        if x in (4, 11) or y in (5, 14):
            return (200, 214, 222, 230)
        if y < 7:
            return (214, 226, 232, 90)
        if (x, y) in ((6, 9), (8, 11), (9, 8), (7, 12)):
            return rgba(glow)
        return shade(rgba(liquid), 1.15 if x == 5 else 1.0 if y < 11 else 0.85)
    return px


def emitter(x, y):
    d = math.hypot(x - 7.5, y - 7.5)
    if d > 7.2:
        return CLEAR
    if d < 2.2:
        return rgba(PAL["iron_man"]["arc_core"])
    if d < 3.6:
        return rgba(PAL["iron_man"]["arc_emissive"])
    if d < 5.4:
        return shade(rgba("#B0643A"), 1.2 if (x + y) % 3 else 0.75)
    return shade(rgba(PAL["iron_man"]["titanium"]), 1.2 if x + y < 14 else 0.8)


def materials():
    item = TEX / "item"
    for i, (name, (light, dark)) in enumerate(METALS.items()):
        write_png(item / f"{name}_ingot.png", 16, 16, ingot(light, dark))
        write_png(item / f"raw_{name}.png", 16, 16, raw(light, dark, 11 + i))
    write_png(item / "gold_titanium_ingot.png", 16, 16, ingot("#E4C078", "#9A7A4A"))
    write_png(item / "repulsor_emitter.png", 16, 16, emitter)
    write_png(item / "super_soldier_serum.png", 16, 16, bottle("#3E7FD0", "#CFE8FF"))
    write_png(item / "gamma_serum.png", 16, 16, bottle(HULK["gamma_emissive"], "#E8FFD8"))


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


# ------------------------------------------------------------------------------------------------ ability icons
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

    def save(self, name):
        def px(x, y):
            total = [0.0, 0.0, 0.0]
            for sy in (0.25, 0.75):
                for sx in (0.25, 0.75):
                    c = self.bg
                    k = 1.12 - 0.35 * (y / 32)
                    c = tuple(v * k for v in c[:3])
                    for inside, colour in self.ops:
                        if inside(x + sx, y + sy):
                            c = colour[:3]
                    total = [a + b / 4 for a, b in zip(total, c)]
            return tuple(max(0, min(255, int(v))) for v in total) + (255,)
        write_png(TEX / "gui" / "ability" / f"{name}.png", 32, 32, px)


def icons():
    iron, cap, thor, hulk_bg = "#4A1015", "#1B2C4C", "#2A3444", "#26361C"
    cyan, white, gold, silver = "#5FE6FF", "#FFFFFF", "#E4C078", "#D9D9D6"
    red, blue, green, orange, spark = "#A8322D", "#3A64A8", "#7CC25A", "#FF9A3D", "#BFD8FF"

    # Iron Man
    Icon(iron).disc(10, 22, 8, "#6E7479").disc(10, 22, 5.5, cyan).disc(10, 22, 3, white).line(13, 19, 29, 3, 3.5, cyan).line(13, 19, 29, 3, 1.4, white).save("repulsor_shot")
    Icon(iron).poly([(10, 4), (16, 4), (16, 17), (23, 20), (23, 24), (10, 24)], gold).poly([(11, 25), (22, 25), (16, 31)], cyan).poly([(14, 25), (19, 25), (16.5, 29)], white).save("hover_assist")
    Icon(iron).poly([(2, 14), (10, 12), (10, 20), (2, 18)], "#8A8F94").poly([(10, 16), (18, 6), (22, 11), (30, 8), (26, 16), (30, 24), (21, 21), (18, 27)], "#E2571E").poly([(10, 16), (18, 11), (24, 16), (18, 21)], "#FFD35A").save("flamethrower")
    Icon(iron).poly([(16, 2), (21, 9), (21, 19), (11, 19), (11, 9)], "#8A8F94").poly([(11, 14), (6, 21), (11, 20)], "#5A6066").poly([(21, 14), (26, 21), (21, 20)], "#5A6066").poly([(12, 20), (20, 20), (16, 31)], orange).disc(16, 10, 2.5, "#242424").save("rocket_jump")
    m = Icon(iron)
    for dx, dy in ((0, 0), (8, 5), (-7, 7)):
        m.line(8 + dx, 24 + dy - 4, 13 + dx, 18 + dy - 4, 2.2, orange).line(13 + dx, 18 + dy - 4, 21 + dx, 8 + dy - 4, 4, silver).poly([(19 + dx, 6 + dy - 4), (24 + dx, 3 + dy - 4), (23 + dx, 10 + dy - 4)], red)
    m.save("micro_missiles")
    Icon(iron).poly([(16, 9), (32, 3), (32, 29), (16, 23)], cyan).poly([(16, 12), (32, 9), (32, 23), (16, 20)], white).disc(11, 16, 9, "#6E7479").disc(11, 16, 6.5, cyan).disc(11, 16, 4, white).save("unibeam")
    k = Icon(iron).rays(23, 16, 6, 9, 9, 1.8, gold).line(1, 11, 10, 11, 2.4, "#8A8F94").line(1, 21, 10, 21, 2.4, "#8A8F94")
    k.poly([(8, 7), (22, 7), (24, 12), (24, 22), (20, 25), (8, 25)], "#8E1620")
    for y in (10, 14, 18, 22):
        k.disc(21.5, y, 2.1, "#C4303A")
    k.line(9, 16, 16, 16, 1.6, gold).save("jackhammer")

    # Equipment of each suit
    steel, dark, laser = "#8A8F94", "#5A6066", "#FF4040"
    def missile(i, x1, y1, x2, y2, w, head):
        ux, uy = (x2 - x1) / math.hypot(x2 - x1, y2 - y1), (y2 - y1) / math.hypot(x2 - x1, y2 - y1)
        i.line(x1 - ux * 6, y1 - uy * 6, x1, y1, w * 0.7, orange).line(x1, y1, x2, y2, w, silver)
        tip = [(x2 - uy * w / 2, y2 + ux * w / 2), (x2 + uy * w / 2, y2 - ux * w / 2), (x2 + ux * w, y2 + uy * w)]
        return i.poly(tip, head)
    missile(Icon(iron), 9, 23, 20, 12, 7, steel).line(6, 17, 15, 26, 2.4, dark).line(11, 17, 15, 21, 1.4, dark).save("scrap_rocket")
    missile(Icon(iron).line(1, 24, 16, 24, 8, red).line(1, 28, 16, 28, 2, gold), 8, 14, 23, 14, 5, red).save("wrist_missile")
    g = Icon(iron).poly([(3, 31), (8, 20), (24, 20), (29, 31)], red)
    for x in (9, 23):
        g.line(x, 21, x, 11, 5, steel).disc(x, 9, 3.5, orange).disc(x, 9, 1.7, white)
    g.save("shoulder_guns")
    f = Icon(iron).poly([(12, 2), (20, 2), (18, 12), (14, 12)], steel)
    for x, y in ((5, 20), (11, 26), (21, 26), (27, 20), (16, 19)):
        f.line(16, 11, x, y, 1.2, gold).disc(x, y, 3, orange).disc(x, y, 1.5, white)
    f.save("flares")
    Icon(iron).poly([(7, 8), (12, 3), (20, 3), (25, 8), (24, 21), (19, 28), (13, 28), (8, 21)], red).poly([(10, 11), (22, 11), (21, 21), (18, 25), (14, 25), (11, 21)], gold).line(12, 15, 15, 16, 1.8, cyan).line(17, 16, 20, 15, 1.8, cyan).save("open_helmet")
    for name, n, w in (("wrist_lasers", 7, 1.9), ("hand_lasers", 4, 1.4)):
        i = Icon(iron)
        for k2 in range(n):
            a = math.radians(-65 + 130 * k2 / (n - 1))
            i.line(6, 16, 6 + 25 * math.cos(a), 16 + 25 * math.sin(a), w, laser)
        i.disc(6, 16, 5, steel).disc(6, 16, 2.6, white).save(name)
    n = Icon(iron)
    for x, y in ((8, 21), (16, 12), (24, 21)):
        n.disc(x, y, 5, "#4E5A3A").line(x - 4, y, x + 4, y, 1.4, gold).line(x, y - 5, x + 3, y - 7, 2, steel)
    n.save("grenades")
    Icon(iron).line(16, 5, 16, 27, 8, red).disc(16, 12, 3, cyan).poly([(11, 13), (3, 16), (11, 19)], cyan).poly([(21, 13), (29, 16), (21, 19)], cyan).save("side_thrusters")
    Icon(iron).disc(16, 16, 14, cyan, 12).rays(16, 16, 6, 12, 8, 2.2, cyan).line(16, 10, 16, 22, 6, red).disc(16, 14, 2, white).save("flank_repulsors")
    t = Icon(iron).line(4, 27, 12, 27, 6, steel)
    for x, y in ((9, 5), (19, 5), (28, 9), (28, 19)):
        t.line(8, 25, x, y, 1.2, gold).disc(x, y, 3.2, orange, 2)
    t.save("shoulder_munitions")
    b = Icon(iron)
    for y in (1, 9, 17, 25):
        b.poly([(17, y), (25, y), (25, y + 6), (17, y + 6)], dark)
    missile(b, 8, 16, 25, 16, 6, red).save("bunker_buster")
    Icon(iron).disc(16, 16, 13, "#2B3E8A").disc(16, 9, 4, orange).line(16, 14, 16, 22, 7, orange).disc(16, 17, 2.4, "#FFE36B").line(2, 16, 7, 16, 1.6, white).line(25, 16, 30, 16, 1.6, white).save("infrared_scan")
    Icon(iron).poly([(5, 13), (9, 9), (15, 9), (19, 13), (18, 24), (13, 29), (11, 29), (6, 24)], gold).line(8, 18, 11, 19, 1.8, cyan).line(13, 19, 16, 18, 1.8, cyan).disc(20, 8, 6, cyan, 4.6).disc(20, 8, 10.5, cyan, 9).disc(20, 8, 2, white).save("remote_suit")
    Icon(iron).line(16, 1, 16, 11, 3, orange).poly([(9, 11), (23, 11), (25, 27), (7, 27)], red).line(16, 14, 16, 24, 3, white).line(11, 19, 21, 19, 3, white).save("spare_module")
    Icon(iron).disc(9, 20, 6, "#B9C7B0").disc(17, 16, 8, "#CFDCC6").disc(24, 21, 6, "#B9C7B0").line(13, 11, 20, 11, 1.8, dark).line(20, 11, 13, 19, 1.8, dark).line(13, 19, 20, 19, 1.8, dark).save("sleeping_gas")
    Icon(iron).disc(16, 11, 4, orange).line(16, 16, 16, 24, 8, orange).disc(16, 16, 13, cyan, 11.8).line(16, 1, 16, 7, 1.6, white).line(16, 25, 16, 31, 1.6, white).line(1, 16, 7, 16, 1.6, white).line(25, 16, 31, 16, 1.6, white).save("combat_analysis")
    Icon(iron).poly([(4, 28), (9, 23), (12, 26), (7, 31)], gold).poly([(10, 20), (28, 3), (29, 9), (14, 24)], white).line(13, 21, 28, 6, 1.4, cyan).save("nano_blade")
    Icon(iron).poly([(16, 2), (27, 7), (27, 18), (16, 30), (5, 18), (5, 7)], gold).poly([(16, 5), (24, 9), (24, 17), (16, 26), (8, 17), (8, 9)], red).disc(16, 14, 4, cyan).save("nano_shield")
    Icon(iron).line(3, 16, 17, 16, 13, red).line(17, 16, 24, 16, 9, steel).disc(26, 16, 5, cyan).disc(26, 16, 2.6, white).save("nano_cannon")
    Icon(iron).line(6, 28, 17, 15, 3.4, steel).poly([(9, 9), (17, 2), (28, 14), (20, 21)], red).line(12, 7, 24, 18, 1.8, cyan).save("nano_hammer")
    n = Icon(iron).disc(16, 16, 13, gold, 11.4)
    for a in range(4):
        n.disc(16 + 7 * math.cos(a * math.pi / 2), 16 + 7 * math.sin(a * math.pi / 2), 3.2, (red, cyan, white, gold)[a])
    n.save("nano_switch")
    Icon(iron).disc(16, 16, 13, cyan, 11.6).line(16, 8, 16, 24, 5, white).line(8, 16, 24, 16, 5, white).save("nano_repair")
    Icon(iron).disc(16, 7, 3.6, orange).line(16, 11, 16, 19, 6, orange).line(6, 20, 6, 29, 3, cyan).line(16, 23, 16, 31, 3, cyan).line(26, 20, 26, 29, 3, cyan).poly([(6, 14), (10, 20), (2, 20)], white).poly([(26, 14), (30, 20), (22, 20)], white).save("rescue_thrusters")
    Icon(iron).disc(16, 16, 9, cyan).disc(16, 16, 5, white).rays(16, 16, 10, 15, 8, 2, gold).save("repulsor_power")
    Icon(iron).rays(16, 16, 0, 13, 6, 2.4, "#BFF6FF", math.pi / 6).disc(16, 16, 4, white).disc(16, 16, 9, "#8FD8EA", 7.6).save("suit_cooling")
    Icon(iron).disc(16, 16, 13, "#6E7479").disc(16, 16, 10, iron).disc(16, 16, 8, cyan).bolt(11.5, 7, 1.35, white).save("arc_efficiency")
    Icon(iron).disc(16, 16, 13, gold, 11).line(16, 1, 16, 9, 2, gold).line(16, 23, 16, 31, 2, gold).line(1, 16, 9, 16, 2, gold).line(23, 16, 31, 16, 2, gold).disc(16, 16, 2.5, cyan).save("combat_systems")

    # Captain America
    def shield(i, cx, cy, r):
        return i.disc(cx, cy, r, red).disc(cx, cy, r * 0.8, silver).disc(cx, cy, r * 0.6, red).disc(cx, cy, r * 0.42, blue).star(cx, cy, r * 0.4, white)
    shield(Icon(cap).line(2, 26, 12, 20, 1.6, "#9FB4D8").line(4, 30, 15, 24, 1.6, "#9FB4D8"), 19, 13, 11.5).save("shield_throw_basic")
    shield(Icon(cap).line(2, 29, 12, 5, 1.8, "#9FB4D8").line(12, 5, 24, 26, 1.8, "#9FB4D8"), 23, 22, 8.5).save("shield_ricochet")
    shield(Icon(cap).poly([(2, 27), (30, 27), (25, 31), (7, 31)], "#9FB4D8").line(4, 25, 1, 18, 1.8, white).line(28, 25, 31, 18, 1.8, white), 16, 15, 12).save("shield_slam")
    Icon(cap).poly([(12, 5), (28, 16), (12, 27), (15, 16)], white).line(2, 9, 10, 9, 2, "#9FB4D8").line(1, 16, 11, 16, 2, "#9FB4D8").line(2, 23, 10, 23, 2, "#9FB4D8").save("soldier_charge")
    Icon(cap).disc(11, 12, 7, red).disc(21, 12, 7, red).poly([(4.6, 14.5), (27.4, 14.5), (16, 28)], red).line(5, 16, 12, 16, 2, white).line(12, 16, 15, 10, 2, white).line(15, 10, 18, 21, 2, white).line(18, 21, 20, 16, 2, white).line(20, 16, 27, 16, 2, white).save("soldier_endurance")
    Icon(cap).star(16, 17, 14, white).star(16, 17, 9, red).save("soldier_strength")

    # Thor
    def mjol(i, cx, cy, s=1.0):
        return i.poly([(cx - 9 * s, cy - 9 * s), (cx + 9 * s, cy - 9 * s), (cx + 9 * s, cy), (cx - 9 * s, cy)], "#8D949C") \
            .poly([(cx - 7 * s, cy - 7 * s), (cx + 7 * s, cy - 7 * s), (cx + 7 * s, cy - 2 * s), (cx - 7 * s, cy - 2 * s)], "#5E656D") \
            .line(cx, cy + 1 * s, cx, cy + 11 * s, 3 * s, "#7A5738")
    mjol(Icon(thor).line(2, 28, 9, 22, 1.6, spark).line(1, 21, 7, 17, 1.6, spark), 18, 15).save("mjolnir_throw")
    Icon(thor).poly([(4, 9), (9, 4), (16, 3), (24, 4), (29, 9), (24, 12), (8, 12)], "#8FA3B8").bolt(9, 10, 1.65, "#FFF3B0").save("lightning_strike")
    mjol(Icon(thor).poly([(16, 21), (25, 31), (7, 31)], spark), 16, 13, 0.95).save("hammer_flight")
    Icon(thor).disc(16, 6, 6, "#6F8296").disc(9, 8, 5, "#6F8296").disc(23, 8, 5, "#6F8296").bolt(3, 12, 1.1, spark).bolt(12, 13, 1.35, white).bolt(22, 12, 1.1, spark).save("thunderstorm")
    c = Icon(thor)
    for a, b in (((5, 6), (13, 13)), ((13, 13), (9, 22)), ((13, 13), (25, 11)), ((25, 11), (28, 23))):
        c.line(*a, *b, 2, spark)
    for x, y in ((5, 6), (13, 13), (9, 22), (25, 11), (28, 23)):
        c.disc(x, y, 3, white)
    c.save("chain_lightning")
    Icon(thor).poly([(16, 2), (28, 7), (26, 21), (16, 30), (6, 21), (4, 7)], "#8D949C").poly([(16, 6), (24, 10), (23, 19), (16, 26), (9, 19), (8, 10)], "#A8322D").save("asgardian_might")
    Icon(thor).disc(16, 16, 13, spark, 11.4).rays(16, 16, 13, 16, 12, 1.6, spark).bolt(9.5, 6, 1.6, white).save("storm_lord")

    # Hulk
    def fist(i, cx, cy, s=1.0):
        i.poly([(cx - 8 * s, cy - 5 * s), (cx + 8 * s, cy - 5 * s), (cx + 8 * s, cy + 6 * s), (cx + 5 * s, cy + 9 * s), (cx - 6 * s, cy + 9 * s), (cx - 8 * s, cy + 5 * s)], green)
        for k in range(4):
            i.disc(cx - 6 * s + k * 4 * s, cy - 5 * s, 2.3 * s, "#93D66E")
        return i.line(cx - 7 * s, cy + 2 * s, cx + 3 * s, cy + 2 * s, 1.4 * s, "#4F6B3A")
    Icon(hulk_bg).poly([(6, 8), (26, 8), (27, 20), (21, 29), (11, 29), (5, 20)], green).poly([(5, 10), (7, 3), (25, 3), (27, 10), (22, 7), (10, 7)], "#1A1D17").line(8, 13, 14, 16, 2.4, "#33491F").line(24, 13, 18, 16, 2.4, "#33491F").disc(12, 18, 1.6, white).disc(20, 18, 1.6, white).line(12, 25, 20, 25, 2, "#33491F").save("hulk_transform")
    fist(fist(Icon(hulk_bg).rays(16, 16, 9, 16, 12, 1.6, "#D8F5C8"), 9, 16, 0.75), 23, 16, 0.75).save("thunderclap")
    Icon(hulk_bg).poly([(16, 2), (27, 14), (20, 14), (20, 22), (12, 22), (12, 14), (5, 14)], green).line(4, 27, 28, 27, 2.4, "#D8F5C8").line(9, 31, 23, 31, 1.8, "#D8F5C8").save("hulk_leap")
    fist(Icon(hulk_bg).poly([(1, 27), (10, 23), (14, 28), (18, 23), (22, 28), (31, 25), (31, 32), (1, 32)], "#8A7A5A"), 16, 13, 1.0).save("ground_smash")
    Icon(hulk_bg).disc(16, 16, 12, green, 9.5).poly([(14, 16), (18, 16), (24, 7)], "#FF6A3D").disc(16, 16, 3, white).save("rage_control")
    fist(Icon(hulk_bg).rays(16, 15, 12, 16, 10, 1.8, "#7CFF4F"), 16, 15, 1.05).save("hulk_might")
    Icon("#10244A").poly([(16, 4), (27, 10), (27, 22), (16, 28), (5, 22), (5, 10)], "#4D8BFF").poly([(16, 9), (22, 13), (22, 20), (16, 23), (10, 20), (10, 13)], white).save("tesseract_blink")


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
    materials()
    hulk()
    icons()
    beam()
    print("hero assets written to", ASSETS)
