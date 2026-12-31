"""Everything drawn for the invasion of New York: the smoke of the hole in the sky, the Chitauri, their ships and weapons, the machine, the loot.

Usage: python tools/gen_invasion.py
"""
import math
import random
import struct
import sys
import zlib
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_hero_assets import ASSETS, TEX, box, dump, six, t  # noqa: E402
from gen_phase2_assets import DATA  # noqa: E402
from gen_placeholder_textures import CLEAR, rgba, write_png  # noqa: E402
from gen_suit_textures import noise, shade  # noqa: E402
from gen_villagers import unfold  # noqa: E402
import gen_suit_models as g  # noqa: E402
from gen_suit_models import Box, fine, pair, panel, rect, seam  # noqa: E402

# Dull steel edged with old gold over grey flesh, and a cold blue under it.
PLATE, BRONZE, HIDE, FLESH, BONE = "#5C5B66", "#94815A", "#33323A", "#6E6A72", "#B9B2A0"
DARK, GLOW = "#25242A", "#8FA8FF"


# ------------------------------------------------------------------------------------------------ the smoke of the hole
def smoke():
    """256 x 256, without seams: broad clouds in red, finer ones in green, thin veins in blue."""
    size = 256

    def field(cells, seed):
        rnd = random.Random(seed)
        return [[rnd.random() for _ in range(cells)] for _ in range(cells)], cells

    def at(grid, x, y):
        g, n = grid
        fx, fy = x * n / size, y * n / size
        ix, iy = int(fx), int(fy)
        a, b = fx - ix, fy - iy
        a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
        top = g[iy % n][ix % n] * (1 - a) + g[iy % n][(ix + 1) % n] * a
        low = g[(iy + 1) % n][ix % n] * (1 - a) + g[(iy + 1) % n][(ix + 1) % n] * a
        return top * (1 - b) + low * b

    def channel(first, seed, ridged=False):
        octaves = [(field(first << o, seed + o), 0.5 ** (o + 1)) for o in range(5) if first << o <= 128]
        rows = []
        for y in range(size):
            row = []
            for x in range(size):
                v = sum((1 - abs(2 * at(g, x, y) - 1) if ridged else at(g, x, y)) * k for g, k in octaves)
                row.append(v)
            rows.append(row)
        low, high = min(map(min, rows)), max(map(max, rows))
        return [[(v - low) / (high - low) for v in row] for row in rows]
    red, green, blue = channel(4, 11), channel(8, 57), channel(5, 93, True)
    write_png(TEX / "environment" / "sky_smoke.png", size, size, lambda x, y: (int(red[y][x] * 255), int(green[y][x] * 255), int(blue[y][x] * 255), 255))


# ------------------------------------------------------------------------------------------------ the foot soldiers
HEAD, HAT, BODY = unfold(0, 0, 8, 8, 8), unfold(32, 0, 8, 8, 8), unfold(16, 16, 8, 12, 4)
ARM, LEG = unfold(40, 16, 4, 12, 4), unfold(0, 16, 4, 12, 4)
# Besides the body of a player, in ChitauriRenderer: the crest behind the skull, the jaw, the shoulders, the spine, the skirt of plates.
CREST, JAW, PAD = unfold(64, 0, 7, 4, 7), unfold(92, 0, 6, 3, 3), unfold(64, 12, 6, 4, 6)
SPINE, SKIRT, SHIN = unfold(92, 8, 4, 11, 3), unfold(64, 24, 9, 5, 5), unfold(92, 24, 5, 6, 5)


def grain(colour, x, y, seed, low=0.9, more=0.16):
    return shade(rgba(colour), low + more * noise(x, y, seed))


def armour(colour, x, y, i, j, w, h, seed=5):
    """A plate: light on its upper edge, worn, darker below."""
    c = grain(colour, x, y, seed)
    return shade(c, 1.28) if j == 0 else shade(c, 0.66) if j == h - 1 or i in (0, w - 1) and w > 3 else c


def chitauri(lancer):
    plate, trim = (BRONZE, PLATE) if lancer else (PLATE, BRONZE)

    def px(x, y):
        hit = HEAD(x, y)
        if hit:
            face, i, j = hit
            if face == "front":
                if j in (3, 4) and i in (1, 2, 5, 6):          # deep sockets, a point of light in each
                    return rgba(GLOW) if j == 4 and i in (2, 5) else rgba("#0E0D11")
                if j == 5 and i in (3, 4):
                    return rgba("#17161B")
                if j >= 6:                                     # teeth, behind the jaw
                    return grain(BONE, x, y, 2) if i % 2 and 1 <= i <= 6 else rgba("#1B191E")
                if j < 3:
                    return armour(trim if i in (3, 4) else plate, x, y, i, j, 8, 3)
                return grain(FLESH, x, y, 3, 0.8)
            if face in ("left", "right") and j < 5 or face in ("top", "back"):
                return armour(plate, x, y, i, j, 8, 8) if j < 6 else grain(HIDE, x, y, 4)
            return grain(FLESH, x, y, 3, 0.7)
        if HAT(x, y):
            return CLEAR
        hit = BODY(x, y)
        if hit:
            face, i, j = hit
            if face == "front":
                if abs(i - 3.5) < 1 and 2 <= j <= 4:
                    return rgba(GLOW)
                if j < 7 and abs(i - 3.5) > j * 0.25 - 0.6:
                    return armour(plate, x, y, i, j % 4, 8, 4)
                if j >= 7:                                     # ribs
                    return grain(FLESH if j % 2 else HIDE, x, y, 6)
            if face == "back" and j < 8:
                return armour(plate, x, y, i, j % 4, 8, 4)
            return grain(HIDE, x, y, 6) if j != 9 else grain(trim, x, y, 7)
        hit = ARM(x, y)
        if hit:
            face, i, j = hit
            if j >= 10 or face == "bottom":
                return grain(FLESH, x, y, 8, 0.75)
            if 5 <= j <= 9:
                return armour(trim if j == 5 else plate, x, y, i, j - 5, 4, 5)
            return grain(FLESH if j > 3 else HIDE, x, y, 8)
        hit = LEG(x, y)
        if hit:
            face, i, j = hit
            if j < 5:
                return armour(plate, x, y, i, j, 4, 5) if face in ("front", "left", "right") and j < 4 else grain(HIDE, x, y, 9)
            return grain(HIDE if j < 10 else DARK, x, y, 9)
        hit = CREST(x, y)
        if hit:
            face, i, j = hit
            if face == "top" and i == 3:
                return grain(trim, x, y, 3, 1.1)
            return armour(plate, x, y, i, j % 4, 7, 4) if face != "bottom" else grain(DARK, x, y, 3)
        hit = JAW(x, y)
        if hit:
            face, i, j = hit
            return CLEAR if face == "top" or face == "front" and j == 0 and i % 2 == 0 else grain(BONE if face == "front" and j == 0 else trim, x, y, 4)
        for shape, size in ((PAD, (6, 4)), (SHIN, (5, 6))):
            hit = shape(x, y)
            if hit:
                face, i, j = hit
                if shape is PAD and face in ("left", "right") and j == 2 and 1 <= i <= 4:
                    return rgba(GLOW) if lancer else grain(DARK, x, y, 5)
                return armour(trim if shape is PAD else plate, x, y, i, j, *size) if face != "bottom" else rgba(DARK)
        hit = SPINE(x, y)
        if hit:
            face, i, j = hit
            return rgba(GLOW) if face == "back" and i in (1, 2) and j % 3 == 1 else armour(plate, x, y, i, j % 3, 4, 3)
        hit = SKIRT(x, y)
        if hit:
            face, i, j = hit
            return CLEAR if face in ("top", "bottom") or j > 2 and i % 3 == 2 else armour(plate, x, y, i % 3, j, 4, 5)
        return CLEAR
    return px


def soldiers():
    for name, lancer in (("chitauri_soldier", False), ("chitauri_lancer", True)):
        px = chitauri(lancer)
        write_png(TEX / "entity" / "chitauri" / f"{name}.png", 128, 64, px)
        write_png(TEX / "entity" / "chitauri" / f"{name}_glow.png", 128, 64, lambda x, y: rgba(GLOW) if px(x, y) == rgba(GLOW) else CLEAR)


# ------------------------------------------------------------------------------------------------ what flies
def col(colour):
    return g.hexc(colour)


CP, CB, CH, CF, CO, CD, CG = map(col, (PLATE, BRONZE, HIDE, FLESH, BONE, DARK, GLOW))
LP, LB, LH = seam(CP), seam(CB), seam(CH)
LIP = g.shade(CP, 1.45)


def bands(colour, length, step, width=0.16):
    return [("line", colour, x * step, -1, x * step, 99, width) for x in range(1, int(length / step) + 1)]


def layers(colour, tall, step, width=0.16):
    return [("line", colour, -1, y * step, 199, y * step, width) for y in range(1, int(tall / step) + 1)]


def scales(w, h, step, colour, dark):
    """Overlapping plates, pointed towards the tail, each with a lit lip."""
    out = []
    for n in range(-1, int(h / step) + 1):
        for k in range(-1, int(w / step / 2) + 2):
            x, y, tip = 2 * k * step, n * step, step * 0.45
            out.append(("line", dark, x, y, x, y + step, 0.14))
            for shift, c, width in ((0.45, dark, 0.34), (0, colour, 0.12)):
                out += [("line", c, x, y + shift, x + step, y + tip + shift, width), ("line", c, x + step, y + tip + shift, x + 2 * step, y + shift, width)]
    return out


def chariot():
    """One unit is an eighth of a block, the bow is -z, up is -y, the ground 0."""
    hull = panel(CP, around=layers(LP, 9, 2), top=bands(LP, 40, 3) + layers(LP, 40, 5))
    dark = panel(CH, around=layers(LH, 9, 1.5), top=layers(LH, 40, 2.5))
    horn = panel(CB, around=layers(LB, 30, 3), top=layers(LB, 30, 4))
    lamp = panel(CD, back=[rect(CG, 0.5, 0.5, 3.5, 2.5)], bottom=[rect(CG, 0.5, 1, 3.5, 99)])
    gun = panel(CD, front=[("disc", CG, 1, 1, 0.55)], sides=layers(LH, 3, 1))
    body = [
        Box("body", -3, -5, -10, 6, 3, 24, hull), Box("body", -2, -3, -8, 4, 2, 18, dark),
        Box("body", -2, -7, -18, 4, 3, 10, horn, rot=(14, 0, 0)), Box("body", -1, -10, -19, 2, 6, 3, horn, rot=(24, 0, 0)),
        Box("body", -5, -5.5, 2, 10, 1, 11, dark), Box("body", -1, -11, -9, 2, 7, 1, dark, rot=(-14, 0, 0)), Box("body", -4, -12, -10, 8, 1, 1, dark),
        Box("body", -2, -8, 12, 4, 4, 7, hull, rot=(-12, 0, 0)), Box("body", -1, -11, 16, 2, 6, 3, horn, rot=(-24, 0, 0)),
    ]
    body += pair("body", -9, -5, -6, 4, 3, 16, hull, rot=(0, 6, -10)) + pair("body", -9, -5, 10, 4, 3, 4, lamp, rot=(0, 6, -10))
    body += pair("body", -9, -6, -15, 2, 2, 12, horn, rot=(8, -14, 0)) + pair("body", -7, -4, -13, 2, 2, 8, gun) + pair("body", -14, -4, 2, 6, 1, 9, dark, rot=(0, 24, -16))
    skin, coat, helm = panel(CF, around=layers(CH, 9, 2)), panel(CP, around=layers(LP, 9, 2.5), back=[("line", CG, 2, 1, 2, 5, 0.3)]), panel(CB, front=[("disc", CG, 1, 2, 0.3), ("disc", CG, 3, 2, 0.3), rect(CO, 0.5, 3, 3.5, 3.5)], sides=layers(LB, 5, 2))
    crew = []
    for z, stand in ((-3, 0), (6, -0.5)):
        crew += pair("body", -2, -11 + stand, z, 1.5, 6, 2, skin) + [
            Box("body", -2, -17 + stand, z - 0.5, 4, 6, 2.5, coat, rot=(-12, 0, 0)), Box("body", -2, -21 + stand, z - 2.5, 4, 4, 4, helm), Box("body", -1.5, -21.5 + stand, z, 3, 2, 4, helm, rot=(18, 0, 0))]
        crew += pair("body", -3.5, -16.5 + stand, z - 5.5, 1.5, 1.5, 6, coat, rot=(24, -14, 0))
    # The gunner's own gun, over the shoulder of the pilot.
    crew += [Box("body", 2, -17.5, -1, 1.5, 1.5, 9, gun)]
    return {"hull": body, "crew": crew}


def leviathan():
    """One unit is a quarter of a block. Every group has its own origin: the middle of a ring of the body, or the joint it moves on."""
    back = panel(CP, top=scales(24, 24, 5, LIP, LP), around=layers(LP, 9, 2.5) + bands(LP, 40, 6), bottom=[rect(CD, -1, -1, 99, 99)])
    side = panel(CP, sides=scales(24, 14, 4, LIP, LP), front=layers(LP, 14, 3), back=layers(LP, 14, 3), top=bands(LP, 30, 5))
    hide = panel(CH, around=layers(LH, 20, 2.5), bottom=layers(CF, 30, 3, 0.3) + layers(CD, 30, 3, 0.12), front=[rect(CD, -1, -1, 99, 99)], back=[rect(CD, -1, -1, 99, 99)])
    ridge = panel(CP, sides=bands(LP, 20, 2.5) + [("line", CB, -1, 0.3, 99, 0.3, 0.35)], top=layers(LP, 30, 3) + [("line", CB, 1.5, -1, 1.5, 99, 0.3)])
    brow = panel(CP, top=scales(20, 20, 4, LIP, LP), sides=[("disc", CD, 5, 4.4, 1), ("line", CG, 4.4, 4.7, 5.7, 4.2, 0.3)] + layers(LP, 9, 6), front=layers(LP, 9, 2) + bands(LP, 20, 4))
    gum = panel(CF, around=layers(CD, 9, 1.5), top=[rect(CD, 1.5, 1.5, 99, 99)], bottom=layers(CD, 40, 4))
    tooth = panel(CO, around=layers(g.shade(CO, 0.7), 5, 1.5))
    lit = panel(CD, sides=[rect(CG, 0.5, 0.5, 99, 1)], top=[rect(CD, -1, -1, 99, 99)])
    head = [Box("body", -8, -8, -8, 16, 13, 12, hide), Box("body", -7, -6, -24, 14, 8, 17, gum, rot=(3, 0, 0)),
            Box("body", -9, -11, -12, 18, 5, 17, back, rot=(7, 0, 0)), Box("body", -8, -9, -26, 16, 6, 16, brow, rot=(10, 0, 0)),
            Box("body", -2, -13, -20, 4, 4, 24, ridge, rot=(6, 0, 0)), Box("body", -5, -5, -30, 10, 5, 6, ridge, rot=(16, 0, 0))]
    head += pair("body", -11, -9, -10, 4, 13, 14, side, rot=(0, -8, -8)) + pair("body", -13, -10, -2, 3, 6, 14, ridge, rot=(12, -20, -10)) + pair("body", -9.5, 0, -8, 1, 2, 10, lit)
    head += [b for k in range(5) for b in pair("body", -7, 1.5, -23 + k * 3.5, 1.5, 3.5 - (k % 2), 1.5, tooth, rot=(0, 0, 6))]
    head += [Box("body", x, 0.5, -27, 1.5, 4, 1.5, tooth) for x in (-4, -1, 2.5)]
    # Its joint is at the back, where it opens.
    jaw = [Box("body", -6.5, 0, -20, 13, 3, 21, gum), Box("body", -7.5, 1.5, -18, 15, 3, 18, back)]
    jaw += pair("body", -8, -1, -8, 2, 5, 9, side) + [b for k in range(4) for b in pair("body", -6, -2.5, -18 + k * 4, 1.5, 3, 1.5, tooth, rot=(0, 0, -6))]
    ring = [Box("body", -8, -6, -9, 16, 13, 18, hide), Box("body", -9, -9, -10, 18, 5, 18, back, rot=(5, 0, 0)), Box("body", -1.5, -13, -7, 3, 6, 14, ridge, rot=(16, 0, 0))]
    ring += pair("body", -11, -7, -9, 4, 11, 17, side, rot=(0, -4, -7)) + pair("body", -8.5, 4.5, -7, 1, 2, 14, lit)
    web = panel(CF, top=bands(CP, 40, 3.5, 0.5) + layers(LP, 40, 6), bottom=bands(CP, 40, 3.5, 0.4))
    right = [Box("body", -20, -1, -5, 20, 2, 5, ridge, rot=(0, 16, 0)), Box("body", -19, -0.5, -1, 19, 1, 11, web, rot=(0, 10, 0)), Box("body", -28, -0.5, 1, 11, 1, 8, web, rot=(0, 26, 0))]
    left = pair("body", -20, -1, -5, 20, 2, 5, ridge, rot=(0, 16, 0))[1:] + pair("body", -19, -0.5, -1, 19, 1, 11, web, rot=(0, 10, 0))[1:] + pair("body", -28, -0.5, 1, 11, 1, 8, web, rot=(0, 26, 0))[1:]
    tail = [Box("body", -4, -4, -8, 8, 8, 16, hide), Box("body", -5, -6, -9, 10, 4, 16, back, rot=(4, 0, 0)), Box("body", -1, -15, 2, 2, 12, 14, ridge, rot=(-30, 0, 0)), Box("body", -2, -2, 6, 4, 4, 14, ridge)]
    tail += pair("body", -15, -0.5, 6, 13, 1, 13, web, rot=(0, 28, 0))
    return {"head": head, "jaw": jaw, "ring": ring, "fin_right": right, "fin_left": left, "tail": tail}


def ship(name, groups):
    import json
    import numpy as np
    from PIL import Image
    g.ATLAS_W = 256
    g.GLOWING.add(CG)
    boxes = [b for bs in groups.values() for b in bs]
    height = g.pack(boxes)
    g.paint_boxes("mark", boxes)
    res = g.PX * g.SCALE
    art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
    for b in boxes:
        for face, area in b.faces().items():
            u, v = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res)
            tex = b.tex[face]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    glow = np.where((art == CG).all(-1)[..., None], art, 0).astype(np.uint8)
    out = ASSETS / "textures" / "entity" / "chitauri"
    Image.fromarray(art).save(out / f"{name}.png", optimize=True)
    Image.fromarray(glow).save(out / f"{name}_glow.png", optimize=True)
    path = ASSETS / "ship_models" / f"{name}.json"
    path.write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "groups": {n: [b.to_json() for b in bs] for n, bs in groups.items()}}, indent=1) + "\n", encoding="utf-8", newline="\n")
    print(name, len(boxes), "boxes, atlas", art.shape[1], "x", art.shape[0])


# ------------------------------------------------------------------------------------------------ what they leave
def flat(colour, seed=0):
    def px(x, y):
        c = grain(colour, x, y, seed)
        return shade(c, 1.3) if y == 0 or x == 0 else shade(c, 0.7) if y == 15 or x == 15 else shade(c, 0.84) if (y + x // 4) % 5 == 4 else c
    return px


def item_textures():
    for name, colour, seed in (("plate", PLATE, 1), ("bronze", BRONZE, 2), ("dark", HIDE, 3), ("bone", BONE, 4)):
        write_png(TEX / "item" / f"chitauri_{name}.png", 16, 16, flat(colour, seed))
    write_png(TEX / "item" / "chitauri_glow.png", 16, 16, lambda x, y: shade(rgba(GLOW), 1.15 if 4 < y < 11 else 0.95))

    def metal(x, y):
        """A torn scale of armour, still warm along the tear."""
        dx, dy = x - 7.5, y - 8
        if abs(dx) * 0.8 + abs(dy) * 0.7 + 1.1 * noise(x // 2, y // 2, 5) > 5.6 or dx + dy > 6:
            return CLEAR
        if 3.4 < dx + dy < 5.2:
            return rgba(GLOW)
        c = grain(BRONZE if dx - dy > 2 else PLATE, x, y, 6)
        return shade(c, 1.35) if dx + dy < -4 else shade(c, 0.6) if abs(dx - dy - 1.5) < 0.6 else c
    write_png(TEX / "item" / "chitauri_metal.png", 16, 16, metal)


def item_model(boxes, display):
    elements = []
    for b in boxes:                       # (x1, y1, z1, x2, y2, z2, texture[, (axis, angle)])
        tex = b[6]
        e = box(*b[:6], six((0, 0, 16, 16), f"#{tex}"))
        if len(b) > 7:
            axis, angle = b[7]
            e["rotation"] = {"origin": [(b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2], "axis": axis, "angle": angle}
        if tex == "glow":
            e["light_emission"] = 15
        elements.append(e)
    return {"textures": {"particle": "mcu:item/chitauri_plate", **{k: f"mcu:item/chitauri_{k}" for k in ("plate", "bronze", "dark", "bone", "glow")}}, "elements": elements, "display": display}


def held(scale, hold, gui, first=None):
    x, y, z = hold
    f = first or (x + 1, y + 2, z)
    return {"thirdperson_righthand": t([0, 0, 0], [x, y, z], scale), "thirdperson_lefthand": t([0, 0, 0], [x, y, z], scale), "firstperson_righthand": t([0, 0, 0], list(f), scale),
            "firstperson_lefthand": t([0, 0, 0], list(f), scale), "gui": t(*gui), "ground": t([0, 0, 0], [0, 2, 0], scale * 0.6), "fixed": t([0, 90, 0], [0, 0, 0], scale)}


def items():
    # Barrel towards the north, a grip at z 9..11: once in the hand, what is above it lies on the fist (see GunHold.FIST).
    rifle = [(7, 4, 9, 9, 8, 11, "dark"), (6.5, 7.5, 1, 9.5, 10.5, 13, "plate"), (7, 8, 13, 9, 11.5, 20, "bronze", ("x", 22.5)), (7.25, 8, -9, 8.75, 9.5, 1, "dark"), (6.25, 8.4, 2, 9.75, 9.4, 9, "glow"),
             (7.4, 10.5, -4, 8.6, 12.5, 11, "bronze"), (7.4, 5.5, -7, 8.6, 8, 1, "bronze", ("x", -22.5)), (6.8, 7.4, -11, 9.2, 10, -8, "bronze"), (7.4, 9.5, -14, 8.6, 10.5, -9, "bone"), (7.5, 8.2, -9.3, 8.5, 9.2, -8.9, "glow")]
    lance = [(7.3, 7.3, -6, 8.7, 8.7, 26, "dark"), (7, 7, 4, 9, 9, 7, "bronze"), (7, 7, 15, 9, 9, 18, "bronze"), (6.5, 6, -10, 9.5, 10, -5, "plate"), (7.5, 6.5, -20, 8.5, 9.5, -10, "bone"), (7.6, 7.2, -25, 8.4, 8.8, -20, "bone"),
             (7.4, 10, -15, 8.6, 11.5, -6, "bronze", ("x", 22.5)), (7.4, 4.5, -15, 8.6, 6, -6, "bronze", ("x", -22.5)), (6.3, 7.3, -9, 9.7, 8.7, -6.5, "glow"), (7, 7, 26, 9, 9, 28, "bronze"), (7.4, 7.4, 28, 8.6, 8.6, 31, "bone")]
    # The game takes nothing beyond -16: drawn smaller, held bigger.
    small = lambda v: 8 + (v - 8) * 0.72
    lance = [(*map(small, b[:6]), *b[6:]) for b in lance]
    trophy = [(2, 3, 13, 14, 15, 15, "dark"), (3, 6, 5, 13, 12, 13, "plate"), (4, 6.5, 0, 12, 10.5, 5, "plate"), (6.5, 11.5, 3, 9.5, 14, 13, "bronze", ("x", 22.5)), (4.5, 2.5, 1, 11.5, 5, 12, "dark"), (3.6, 8, 4.4, 4.6, 9.5, 5.9, "glow"), (11.4, 8, 4.4, 12.4, 9.5, 5.9, "glow"),
              (1.5, 7, 9, 3, 11, 14, "bronze"), (13, 7, 9, 14.5, 11, 14, "bronze")] + [(x, 4.6, z, x + 0.9, 6.6, z + 0.9, "bone") for z in (0.4, 2.6, 4.8, 7) for x in (4.2, 10.9)] + [(x, 4.6, 0.2, x + 0.9, 6.6, 1.1, "bone") for x in (6, 7.6, 9.2)]
    dump(ASSETS / "models" / "item" / "chitauri_rifle.json", item_model(rifle, held(0.72, (0, 0.35, 0), ([20, 130, 0], [0, 0, 0], 0.62), (1, 4.6, 1))))
    dump(ASSETS / "models" / "item" / "chitauri_lance.json", item_model(lance, held(1.25, (0, -0.6, 0), ([30, 130, 0], [0, 0, 0], 0.58), (1, 4.2, 0))))
    dump(ASSETS / "models" / "item" / "leviathan_trophy.json", item_model(trophy, held(0.55, (0, 3, 1), ([20, 200, 0], [0, 0, 0], 0.95)) | {"fixed": t([0, 180, 0], [0, 0, 0], 1.2)}))


def device():
    """An iridium ring over a base that hums, four claws, and in the middle whatever lies in it."""
    def panel_px(x, y):
        c = grain("#5B6068", x, y, 1)
        if x in (0, 15) or y in (0, 15):
            return shade(c, 1.35)
        if y in (5, 10):
            return shade(c, 0.55)
        return rgba("#D8B65A") if y == 8 and x % 4 == 2 else shade(c, 0.8) if x in (5, 10) else c

    def vent(lit):
        return lambda x, y: (rgba("#A8E4FF") if lit else rgba("#24333F")) if y % 4 in (1, 2) and 2 <= x <= 13 else grain("#33373E", x, y, 2)
    write_png(TEX / "block" / "portal_device_panel.png", 16, 16, panel_px)
    write_png(TEX / "block" / "portal_device_claw.png", 16, 16, lambda x, y: shade(grain("#A7ACB4", x, y, 3), 1.2 if x == 0 or y == 0 else 0.7 if x == 15 or y == 15 else 1))
    write_png(TEX / "block" / "portal_device_off.png", 16, 16, vent(False))
    write_png(TEX / "block" / "portal_device_lit.png", 16, 16, vent(True))
    for name, core, lit in (("empty", False, False), ("ready", True, False), ("active", True, True)):
        s = lambda tex: six((0, 0, 16, 16), f"#{tex}")
        parts = [box(1, 0, 1, 15, 3, 15, s("panel")), box(3, 3, 3, 13, 5, 13, s("panel")),
                 {**box(0.8, 0.8, 3, 15.2, 2.4, 13, s("vent")), **({"light_emission": 13} if core else {})}, {**box(3, 0.8, 0.8, 13, 2.4, 15.2, s("vent")), **({"light_emission": 13} if core else {})}]
        for a, b in ((2, 7), (12, 7), (7, 2), (7, 12)):
            parts.append(box(a, 3, b, a + 2, 12, b + 2, s("claw")))
        parts += [box(2, 12, 2, 14, 13, 4, s("claw")), box(2, 12, 12, 14, 13, 14, s("claw")), box(2, 12, 4, 4, 13, 12, s("claw")), box(12, 12, 4, 14, 13, 12, s("claw"))]
        if core:
            parts += [{**box(5.5, 5.5, 5.5, 10.5, 10.5, 10.5, s("core")), "light_emission": 15}]
        dump(ASSETS / "models" / "block" / f"portal_device_{name}.json", {"parent": "minecraft:block/block", "textures": {
            "particle": "mcu:block/portal_device_panel", "panel": "mcu:block/portal_device_panel", "claw": "mcu:block/portal_device_claw", "vent": f"mcu:block/portal_device_{'lit' if core else 'off'}",
            "core": "mcu:block/tesseract_core"}, "elements": parts})


def loot():
    def item(name, low=None, high=None, damaged=False):
        e = {"type": "minecraft:item", "name": name}
        if low is not None:
            e["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}
        if damaged:
            e["modifier"] = {"type": "minecraft:set_damage", "damage": {"type": "minecraft:uniform", "min": 0.15, "max": 0.6}}
        return e

    def body(name, always, gun=None, chance=0.0):
        pools = [{"rolls": 1, "entries": [e]} for e in always]
        if gun:
            pools.append({"rolls": 1, "entries": [item(gun, damaged=True)], "condition": {"type": "minecraft:all_of", "terms": [{"type": "minecraft:killed_by_player"}, {"type": "minecraft:random_chance", "chance": chance}]}})
        dump(DATA / "loot_table" / "entities" / f"{name}.json", {"type": "minecraft:entity", "pools": pools})
    # The machine, and the Tesseract if it is somebody's. Neither the one it was lent nor that of a machine fallen from the sky.
    dump(DATA / "loot_table" / "blocks" / "portal_device.json", {"type": "minecraft:block", "pools": [
        {"rolls": 1, "entries": [item("mcu:portal_device")]},
        {"rolls": 1, "entries": [item("mcu:tesseract")], "condition": {"type": "minecraft:match_block", "blocks": "mcu:portal_device", "state": {"content": "tesseract"}}}]})
    body("chitauri_soldier", [item("mcu:chitauri_metal", 0, 1)], "mcu:chitauri_rifle", 0.08)
    body("chitauri_lancer", [item("mcu:chitauri_metal", 0, 1)], "mcu:chitauri_lance", 0.06)
    body("chitauri_chariot", [item("mcu:chitauri_metal", 1, 3), item("mcu:tesseract_cell", 0, 1)])
    body("leviathan", [item("mcu:leviathan_trophy"), item("mcu:chitauri_metal", 8, 14), item("minecraft:bone", 6, 12)])


if __name__ == "__main__":
    if "--quick" not in sys.argv:
        smoke()
    soldiers()
    ship("chitauri_chariot", chariot())
    ship("leviathan", leviathan())
    item_textures()
    items()
    device()
    loot()
    print("invasion written")
