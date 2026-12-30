"""What only the base of HYDRA has: its lamps, its siren, the box that stops them, the searchlight, the thing in the jar, the flag, the man in the
cell, and what lies in the armoury.

Usage: python tools/gen_hydra_base.py
"""
import math
import random

import numpy as np
from PIL import Image

from gen_hero_assets import ASSETS, dump
from gen_hydra import chest, item, soldier
from gen_phase2_assets import DATA
from gen_placeholder_textures import write_png

TEX, MODELS = ASSETS / "textures" / "block", ASSETS / "models" / "block"
EMBLEM = [".#####.", ".#.#.#.", "..###..", "#.###.#", ".#.#.#."]


def rgb(text):
    return np.array([int(text[i:i + 2], 16) for i in (0, 2, 4)], float)


def grain(seed, w=16, h=16, much=10):
    rng = np.random.default_rng(seed)
    return rng.uniform(-much, much, (h, w, 1))


def save(name, pixels):
    Image.fromarray(np.clip(pixels, 0, 255).astype("uint8")).save(TEX / f"{name}.png", optimize=True)


def metal(seed, colour):
    """Painted steel: lighter edge above, darker below, scratches."""
    p = np.ones((16, 16, 3)) * rgb(colour) + grain(seed)
    p[0] += 22
    p[:, 0] += 10
    p[15] -= 26
    p[:, 15] -= 14
    rng = random.Random(seed)
    for _ in range(7):
        x, y = rng.randrange(1, 14), rng.randrange(1, 14)
        for i in range(rng.randrange(1, 4)):
            p[min(15, y + i // 2), min(15, x + i)] += rng.choice((-24, 26))
    return p


def glass(seed, dark, light, lit):
    """Ribs of red glass, with the lamp behind them when it is on."""
    p = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            rib = 0.5 + 0.5 * math.cos(x / 16 * 2 * math.pi * 4)
            near = max(0, 1 - math.hypot(x - 7.5, y - 7.5) / 9)
            t = 0.25 + 0.35 * rib + (0.75 * near if lit else 0)
            p[y, x] = rgb(dark) * (1 - min(1, t)) + rgb(light) * min(1, t)
    return p + grain(seed, much=5)


def face(texture, uv, **more):
    return {"texture": f"#{texture}", "uv": uv, **more}


def cube(a, b, texture, end=None, glow=0, uv=None):
    """An element with the piece of texture that lies under it."""
    (x0, y0, z0), (x1, y1, z1) = a, b
    spots = {"north": [x0, 16 - y1, x1, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0], "east": [z0, 16 - y1, z1, 16 - y0], "up": [x0, z0, x1, z1], "down": [x0, z0, x1, z1]}
    out = {"from": list(a), "to": list(b), "faces": {way: face(end if end and way == "north" else texture, uv or spot) for way, spot in spots.items()}}
    if glow:
        out.update(shade=False, light_emission=glow)
    return out


def model(name, textures, elements):
    dump(MODELS / f"{name}.json", {"parent": "block/block", "textures": {"particle": next(iter(textures.values())), **textures}, "elements": elements})


def blocks():
    steel, red = "mcu:block/hydra_steel", "mcu:block/hydra_red"
    save("hydra_steel", metal(3, "4A4F55"))
    save("hydra_red", metal(4, "8E1A20"))
    save("alarm_glass", glass(5, "2C0406", "9C1218", False))
    save("alarm_glass_on", glass(5, "8C0A0E", "FF5A3C", True))
    horn = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            away = math.hypot(x - 7.5, y - 7.5) / 7.5
            horn[y, x] = rgb("0C0D0F") * (1 - min(1, away)) + rgb("B8232B") * min(1, away) if away < 0.86 else rgb("5B1015")
    save("siren_mouth", horn + grain(6, much=6))
    # On a wall in the south, looking north.
    for on in (False, True):
        light = "mcu:block/alarm_glass" + ("_on" if on else "")
        glow = 15 if on else 0
        model("alarm_lamp" + ("_on" if on else ""), {"steel": steel, "glass": light}, [cube((4, 4, 14), (12, 12, 16), "steel"), cube((5.5, 5.5, 10), (10.5, 10.5, 14), "glass", glow=glow, uv=[2, 2, 14, 14]),
              cube((6.5, 6.5, 9), (9.5, 9.5, 10), "steel")])
        # The handle is up when all is quiet, and the little lamp out.
        handle = [cube((7, 4, 10), (9, 5.5, 12), "steel"), cube((7.4, 5, 10.4), (8.6, 8.5, 12), "steel")] if on else [cube((7, 10.5, 10), (9, 12, 12), "steel"), cube((7.4, 7.5, 10.4), (8.6, 11, 12), "steel")]
        model("alarm_switch" + ("_on" if on else ""), {"red": red, "steel": steel, "glass": light}, [cube((4, 3, 12), (12, 13, 16), "red"), cube((4.8, 3.8, 11.7), (5.8, 12.2, 12), "steel"),
              cube((10.2, 10.2, 11.4), (11.4, 11.4, 12), "glass", glow=glow, uv=[4, 4, 12, 12]), *handle])
    model("siren", {"red": red, "steel": steel, "mouth": "mcu:block/siren_mouth"}, [cube((5, 5, 14), (11, 11, 16), "steel"), cube((6.5, 6.5, 11), (9.5, 9.5, 14), "steel"),
          cube((5, 5, 9.5), (11, 11, 11), "red"), cube((3.5, 3.5, 7), (12.5, 12.5, 9.5), "red", end="mouth")])
    model("searchlight", {"steel": steel}, [cube((3, 0, 3), (13, 2, 13), "steel"), cube((6, 2, 6), (10, 9, 10), "steel"), cube((5, 9, 5), (11, 11, 11), "steel")])


def charge():
    """Blue that turns on itself, with white threads that never stay."""
    size, count, frames = 16, 12, []
    rng = random.Random(41)
    waves = [(rng.choice((-1, 1, 2)), rng.choice((-1, 1, 2)), rng.choice((1, 2)), rng.random() * 6.3) for _ in range(6)]
    for f in range(count):
        turn, p = f / count * 2 * math.pi, np.zeros((size, size, 3))
        for y in range(size):
            for x in range(size):
                u, v = x / size * 2 * math.pi, y / size * 2 * math.pi
                bent = sum(math.sin(a * u + b * v + c * turn + d) for a, b, c, d in waves) / len(waves)
                thread = max(0, 1 - abs(math.sin(u + 2.2 * bent + turn)) * 3.2)
                t = min(1, 0.35 + 0.5 * bent + 0.3)
                p[y, x] = rgb("0A2E6E") * (1 - t) + rgb("2E9BFF") * t + (rgb("E8FBFF") - rgb("2E9BFF")) * thread * 0.85
        frames.append(p)
    save("unstable_charge", np.concatenate(frames))
    dump(TEX / "unstable_charge.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})
    model("unstable_charge", {"all": "mcu:block/unstable_charge"}, [{"from": [0, 0, 0], "to": [16, 16, 16], "shade": False, "light_emission": 15,
          "faces": {way: {"texture": "#all"} for way in ("north", "south", "east", "west", "up", "down")}}])


def searchlight():
    """The lamp itself, which the game turns: SearchlightRenderer. 64 x 32: sides, back, glass out, glass lit, arms."""
    p = np.zeros((32, 64, 4))
    p[..., 3] = 255
    p[:16, :16, :3] = metal(9, "3E4348")
    p[:16, 16:32, :3] = metal(10, "3E4348")
    for y in range(16):
        for x in range(16):
            away = math.hypot(x - 7.5, y - 7.5) / 7.5
            ring = away > 0.9
            p[y, 32 + x, :3] = rgb("2B2F33") if ring else rgb("6E7D88") * (1 - 0.35 * away) + 14 * math.cos(away * 20)
            p[y, 48 + x, :3] = rgb("8A7F66") if ring else rgb("FFFFFF") * (1 - away * 0.35) + rgb("FFE9B0") * away * 0.35
    p[16:, :16, :3] = metal(11, "5A6068")
    for x in range(3, 13):
        p[4:12:2, 16 + x, :3] = rgb("16181A")
    Image.fromarray(np.clip(p, 0, 255).astype("uint8")).save(ASSETS / "textures" / "entity" / "searchlight.png", optimize=True)


def flag():
    """The many heads, as on the walls, for a banner and for a shield."""
    for place, cells, (wide, high) in (("banner", ((3, 12), (24, 12)), (2, 3)), ("shield", ((3, 7),), (1, 2))):
        p = np.zeros((64, 64, 4))
        for left, top in cells:
            for j, row in enumerate(EMBLEM):
                for i, c in enumerate(row):
                    if c == "#":
                        p[top + j * high:top + (j + 1) * high, left + i * wide + (1 if place == "banner" else 0):left + (i + 1) * wide + (1 if place == "banner" else 0)] = 255
        out = ASSETS / "textures" / "entity" / place / "hydra.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(p.astype("uint8")).save(out, optimize=True)
    dump(DATA / "banner_pattern" / "hydra.json", {"asset_id": "mcu:hydra", "translation_key": "block.mcu.banner.hydra"})


def rags(face_, i, j):
    """A shirt that was white, torn at the shoulder, and the vest of S.H.I.E.L.D. they did not bother to take."""
    if face_ == "front" and (i, j) in ((1, 1), (2, 1), (1, 2), (6, 6), (5, 7)):
        return "#C39274"
    if face_ in ("front", "back") and 2 <= j <= 8 and i in (0, 7) or face_ in ("left", "right") and j <= 8:
        return "#2B3647"
    return "#9C978B" if (i + j) % 5 else "#837E72"


def beard(face_, i, j):
    if face_ == "front" and j >= 5 and (i, j) not in ((3, 6), (4, 6), (3, 5), (4, 5)):
        return "#5A4632"
    if face_ == "front" and (i, j) == (2, 2):
        return "#8E3B34"
    return None


def prisoner():
    write_png(ASSETS / "textures" / "entity" / "trooper" / "hydra_prisoner.png", 128, 64, soldier(dict(skin="#C99A7C", eyes="#50606B", hair="#5A4632", face=beard, suit="#8F8A7E", sleeve="#9C978B",
              boots="#2B2521", gloves="#C39274", chest=rags, trousers="#39424F", belt="#3A3028", buckle="#3A3028")))


if __name__ == "__main__":
    blocks()
    charge()
    searchlight()
    flag()
    prisoner()
    # What was left there; the good guns are on their backs.
    chest("hydra_bunker", [], [item("mcu:tesseract_cell", 4, 1, 2), item("minecraft:iron_ingot", 5, 2, 5), item("minecraft:gunpowder", 5, 2, 6), item("minecraft:bread", 5, 1, 4), item("minecraft:arrow", 5, 4, 12),
                                item("minecraft:redstone", 3, 2, 6)], (3, 5))
    print("hydra base written to", ASSETS)
