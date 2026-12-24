"""Asgard: its gold, the crystal of the bridge, the falling sea, the faces of its people, its sky, trades and treasure.

Usage: python tools/gen_asgard_world.py
"""
import colorsys
import math
import struct
import zlib

import numpy as np

from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade
from gen_villagers import DATA, GEM, stack, unfold

GOLD = "#D9A441"


# ------------------------------------------------------------------------------------------------ blocks
def cube(name, textures=None, parent="minecraft:block/cube_all"):
    dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": parent, "textures": textures or {"all": f"mcu:block/{name}"}})


def blocks():
    def gold(x, y):                                 # large plates, softly brushed
        c = shade(rgba(GOLD), 0.94 + 0.1 * noise(x // 5, y, 31) + 0.05 * noise(x, y, 7))
        if y == 0 or x == 0:
            return shade(c, 1.2)
        return shade(c, 0.74) if y == 15 or x == 15 else c

    def trim(x, y):                                 # interlace between two fillets
        if y in (0, 15):
            return shade(rgba("#F6DC94"), 1.05)
        if y in (1, 14):
            return rgba("#9A6A22")
        a, b = 7.5 + 4.2 * math.sin(x * math.pi / 8), 7.5 - 4.2 * math.sin(x * math.pi / 8)
        if abs(y - a) < 1 or abs(y - b) < 1:
            return shade(rgba("#FBE7AE"), 0.95 + 0.1 * noise(x, y, 3))
        if min(abs(y - a), abs(y - b)) < 1.9:
            return rgba("#A87428")
        return shade(rgba("#C88F34"), 0.95 + 0.1 * noise(x, y, 5))

    def pillar(x, y):                               # flutes
        return shade(rgba("#C9923A"), (1.25, 1.08, 0.88, 0.66)[x % 4] + 0.06 * noise(x, y, 9))

    def leaves(x, y):
        n = noise(x, y, 41)
        if n < -0.45:
            return CLEAR
        return shade(rgba("#E2B13A" if (x * 3 + y * 5) % 7 else "#F6DC7A"), 0.72 + 0.5 * noise(x // 2, y // 2, 42))
    for name, paint in (("asgard_gold", gold), ("asgard_trim", trim), ("asgard_pillar", pillar), ("golden_leaves", leaves)):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
        cube(name)
    for i, h in enumerate((0.0, 0.075, 0.15, 0.36, 0.5, 0.62, 0.78)):
        def crystal(x, y, h=h):
            facet = (x + 2 * y) // 7 + (2 * x - y) // 9
            v = 0.86 + 0.14 * noise(facet, 3, 51)
            s = 0.62 - (0.3 if (x + 2 * y) % 7 == 0 or (2 * x - y) % 9 == 0 else 0)
            r, g, b = colorsys.hsv_to_rgb(h, s, v)
            return int(r * 255), int(g * 255), int(b * 255), 255
        write_png(TEX / "block" / f"rainbow_bridge_{i}.png", 16, 16, crystal)
        faces = {f: {"texture": "#all", "cullface": f} for f in ("north", "south", "east", "west", "up", "down")}
        dump(ASSETS / "models" / "block" / f"rainbow_bridge_{i}.json", {
            "parent": "minecraft:block/block", "textures": {"all": f"mcu:block/rainbow_bridge_{i}", "particle": "#all"},
            "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces, "light_emission": 11}]})

    frames = 16

    def fall(x, y):                                 # long threads that slide down, looping
        f, v = y // 16, (y % 16 - y // 16) % 16
        k = 0.5 + 0.5 * math.sin(v * math.pi / 8 + 5 * noise(x, 0, 61)) * noise(x, 1, 62)
        r, g, b, _ = shade(rgba("#6FB4E8"), 0.8 + 0.5 * k)
        return min(255, r + int(60 * k * k)), min(255, g + int(40 * k * k)), b, 150 + int(80 * k)
    write_png(TEX / "block" / "sea_fall.png", 16, 16 * frames, fall)
    dump(TEX / "block" / "sea_fall.png.mcmeta", {"animation": {"frametime": 2}})
    cube("sea_fall", {"all": {"force_translucent": True, "sprite": "mcu:block/sea_fall"}})


# ------------------------------------------------------------------------------------------------ people
HEAD, HAT, BODY, ARM, LEG = unfold(0, 0, 8, 8, 8), unfold(32, 0, 8, 8, 8), unfold(16, 16, 8, 12, 4), unfold(40, 16, 4, 12, 4), unfold(0, 16, 4, 12, 4)
CAPE, ROBE, WING, HORN, TIP = unfold(64, 0, 10, 20, 1), unfold(64, 32, 8, 10, 4), unfold(100, 0, 1, 5, 2), unfold(100, 8, 2, 5, 2), unfold(100, 16, 1, 6, 1)


def person(skin, hair, cloth, second, cape, long_hair=False, beard=False, armour=None, eyes="#3E6FA8", helmet=False, apron=None, bare=False):
    def fabric(colour, x, y, seed):
        return shade(rgba(colour), 0.9 + 0.14 * noise(x, y, seed) + (0.06 if x % 3 == 0 else 0))

    def plate(x, y, j, colour=None):
        c = shade(rgba(colour or armour), 0.92 + 0.16 * noise(x, y, 5))
        return shade(c, 0.7) if j % 4 == 3 else shade(c, 1.18) if j % 4 == 0 else c

    def px(x, y):
        hit = HEAD(x, y)
        if hit:
            face, i, j = hit
            if face == "front":
                if j == 4 and i in (1, 2, 5, 6):
                    return rgba("#F4F4F0") if i in (1, 6) else rgba(eyes)
                if j == 3 and i in (1, 2, 5, 6):
                    return shade(rgba(hair), 0.8)
                if j < 2 or j == 2 and i in (0, 7) or long_hair and i in (0, 7):
                    return fabric(hair, x, y, 2)
                if beard and (j >= 6 or j == 5 and i in (0, 1, 6, 7)) and not (j == 6 and i in (3, 4)):
                    return fabric(hair, x, y, 3)
                if j == 6 and i in (3, 4):
                    return shade(rgba(skin), 0.72)
                if j == 5 and i in (3, 4):
                    return shade(rgba(skin), 0.88)
                return shade(rgba(skin), 0.97 + 0.05 * noise(x, y, 4))
            if face == "bottom":
                return shade(rgba(skin), 0.8)
            back = face == "back" or face == "top" or j < (8 if long_hair else 4) or face == "right" and i < 3 or face == "left" and i > 4
            if face == "back" and j > (7 if long_hair else 5):
                back = False
            return fabric(hair, x, y, 2) if back else shade(rgba(skin), 0.92)
        hit = HAT(x, y)
        if hit:
            if not helmet:
                return CLEAR
            face, i, j = hit
            if face == "bottom" or face == "front" and (j in (3, 4, 5) and 1 <= i <= 6 or j > 5 and 2 <= i <= 5):
                return CLEAR
            if face == "front" and i in (3, 4) and j < 3 or face == "top" and i in (3, 4):
                return shade(rgba("#FBE7AE"), 1.0)
            return plate(x, y, j + 1)
        hit = BODY(x, y)
        if hit:
            face, i, j = hit
            if apron and face == "front" and 1 <= i <= 6 and j > 1:
                return fabric(apron, x, y, 8)
            if armour and face not in ("top", "bottom") and j < 9:
                if face == "front" and abs(i - 3.5) + abs(j - 4) < 2.2:
                    return rgba("#FBE7AE")
                return plate(x, y, j)
            if j in (9, 10):
                return rgba("#7A5226" if j == 9 else "#5E3E1C") if not (face == "front" and i in (3, 4)) else rgba("#F6DC94")
            if face == "front" and i in (3, 4) and not armour:
                return rgba("#E8C46A") if j % 2 else fabric(second, x, y, 6)
            return fabric(cloth, x, y, 6)
        hit = ARM(x, y)
        if hit:
            face, i, j = hit
            if j >= 10 or face == "bottom" or bare and j > 2 and j < 7:
                return shade(rgba(skin), 0.95)
            if armour and (j < 4 or j >= 7):
                return plate(x, y, j)
            if j in (7, 8, 9):
                return fabric("#6B4526", x, y, 9)
            return fabric(second, x, y, 7)
        hit = LEG(x, y)
        if hit:
            face, i, j = hit
            if j >= 7:
                return plate(x, y, j) if armour else fabric("#5E3E1C", x, y, 9)
            return fabric(second if armour else "#4A4038", x, y, 7)
        hit = CAPE(x, y)
        if hit:
            face, i, j = hit
            if j == 0 or face == "back" and (j == 18 or i in (0, 9)):
                return rgba("#D9A441")
            return fabric(cape, x, y, 11)
        hit = ROBE(x, y)
        if hit:
            face, i, j = hit
            if j >= 8:
                return rgba("#E8C46A" if j == 8 else "#A87428")
            return fabric(second if face == "front" and i in (3, 4) else cloth, x, y, 6)
        for part in (WING, HORN, TIP):
            hit = part(x, y)
            if hit:
                return shade(rgba("#F3E3B8" if part is TIP or hit[2] < 2 else "#D9A441"), 0.9 + 0.2 * noise(x, y, 12))
        return CLEAR
    return px


def people():
    folk = {
        "citizen_0": person("#E9BE98", "#C99A4A", "#2F5C8A", "#E3DCC8", "#1F3F63", beard=True),
        "citizen_1": person("#F0CBAA", "#8A3F22", "#7A2E48", "#E8D7BE", "#54203A", long_hair=True, eyes="#4C8A4A"),
        "citizen_2": person("#8A5A3C", "#1E1815", "#3E7A5C", "#E9E1C8", "#28543F", beard=True, eyes="#5A3A20"),
        "citizen_3": person("#DDB08C", "#E9DFC4", "#5B4A8C", "#E3DCC8", "#3D3166", long_hair=True),
        "guard": person("#E0B28E", "#6A4A2C", "#8C6A2A", "#7A4A24", "#A8762A", armour="#D9A441", helmet=True),
        "heimdall": person("#6E4630", "#17120F", "#3A2A14", "#4A3214", "#7A2A1A", beard=True, armour="#E0A93A", helmet=True, eyes="#FFA51E"),
        "smith": person("#D9A27A", "#B0461E", "#5A4630", "#8A6A44", "#000000", beard=True, apron="#4A3222", bare=True),
    }
    for name, paint in folk.items():
        write_png(TEX / "entity" / "asgardian" / f"{name}.png", 128, 64, paint)


# ------------------------------------------------------------------------------------------------ the sky
def lattice(p, seed):
    """Smooth noise in space, so that the six faces join without a seam."""
    i = np.floor(p).astype(np.int64)
    f = p - i
    f = f * f * (3 - 2 * f)
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                h = ((i[..., 0] + dx) * 374761393 + (i[..., 1] + dy) * 668265263 + (i[..., 2] + dz) * 2147483647 + seed * 974634777) & 0xFFFFFFFF
                h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
                w = np.where(dx, f[..., 0], 1 - f[..., 0]) * np.where(dy, f[..., 1], 1 - f[..., 1]) * np.where(dz, f[..., 2], 1 - f[..., 2])
                out = out + w * (((h ^ (h >> 16)) & 0xFFFF) / 65535.0)
    return out


def clouds(p, seed, octaves=5):
    total, weight = 0, 0
    for o in range(octaves):
        total = total + lattice(p * 2 ** o + 31.7 * o, seed + o) / 2 ** o
        weight += 1 / 2 ** o
    return total / weight


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def sky(size=384):
    turns = [np.eye(3)]
    for axis, angle in ((0, 90), (0, -90), (0, 180), (2, 90), (2, -90)):
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        turns.append(np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == 0 else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
    t = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(t, t)                         # u along x, v along z, as in PlanetSky
    picture = np.zeros((size * 2, size * 3, 3), np.uint8)
    rng = np.random.RandomState(7)
    stars = rng.normal(size=(1500, 3))
    stars /= np.linalg.norm(stars, axis=1, keepdims=True)
    lights = rng.uniform(0.35, 1, 1500) ** 2
    warm = rng.uniform(0, 1, 1500)
    worlds = [(np.array(c) / np.linalg.norm(c), r, colour, seed) for c, r, colour, seed in (
        ((-0.62, 0.42, -0.66), 0.13, (214, 150, 104), 80), ((0.8, 0.3, 0.1), 0.05, (130, 190, 214), 90))]
    for c, r, _, _ in worlds:                        # none in front of them
        lights = np.where(stars @ c > math.sqrt(1 - r * r), 0, lights)
    band = np.array([0.35, 0.72, -0.6])
    band /= np.linalg.norm(band)
    for face, turn in enumerate(turns):
        d = np.stack([u, -np.ones_like(u), v], -1) @ turn.T
        d /= np.linalg.norm(d, axis=-1, keepdims=True)
        warp = np.stack([clouds(d * 2 + k * 17, 3 + k, 4) for k in range(3)], -1) - 0.5
        n = clouds(d * 2.4 + warp * 1.7, 20)
        m = clouds(d * 3.1 + warp * 2.2 + 9, 40)
        river = np.exp(-((d @ band + 0.28 * (n - 0.5)) / 0.27) ** 2)
        rgb = np.array([14, 11, 34]) + np.array([26, 16, 44]) * smooth(-0.5, 0.6, 0.3 - np.abs(d[..., 1:2]))
        for colour, amount in (((120, 48, 150), smooth(0.4, 0.75, n) * (0.35 + river)), ((40, 120, 190), smooth(0.48, 0.8, m) * (0.25 + river)),
                               ((250, 150, 90), smooth(0.56, 0.78, n) * river ** 2), ((255, 220, 190), smooth(0.62, 0.85, m) * river ** 3)):
            rgb = rgb + np.array(colour) * amount[..., None] * 0.8
        rgb = rgb * (1 - 0.65 * (smooth(0.52, 0.7, clouds(d * 4 + 40, 60)) * river)[..., None])   # lanes of dust
        # Two sister worlds.
        for c, radius, colour, seed in worlds:
            off = d - (d @ c)[..., None] * c
            dist = np.linalg.norm(off, axis=-1)
            inside = (dist < radius) & (d @ c > 0)
            lit = np.clip((off @ np.array([0.5, 0.7, 0.4])) / radius * 0.8 + 0.45, 0.05, 1.1)
            ground = 0.75 + 0.5 * (clouds(d * 14 + np.array([0, 30, 0]) * d, seed) - 0.5)
            halo = np.exp(-np.clip(dist - radius, 0, 9) / 0.02) * (d @ c > 0) * 0.35
            rgb = np.where(inside[..., None], np.array(colour) * (lit * ground)[..., None], rgb + np.array(colour) * halo[..., None])
        local = stars @ turn                         # back into the frame of the face
        for (x, y, z), light, w in zip(local, lights, warm):
            if y > -0.5:
                continue
            i, j = int((x / -y + 1) / 2 * size), int((z / -y + 1) / 2 * size)
            if not (0 <= i < size and 0 <= j < size):
                continue
            tint = np.array([255, 225, 190]) if w < 0.3 else np.array([200, 220, 255]) if w > 0.7 else np.array([255, 255, 255])
            rgb[j, i] = np.maximum(rgb[j, i], tint * light)
            if light > 0.85:
                for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if 0 <= i + a < size and 0 <= j + b < size:
                        rgb[j + b, i + a] = np.maximum(rgb[j + b, i + a], tint * light * 0.45)
        fx, fy = face % 3 * size, face // 3 * size
        picture[fy:fy + size, fx:fx + size] = np.clip(rgb, 0, 255)
    out = TEX / "environment" / "asgard_sky.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    raw = b"".join(b"\0" + row.tobytes() for row in (picture // 4 * 4))
    chunk = lambda kind, data: struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    out.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size * 3, size * 2, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    print("sky:", out.stat().st_size // 1024, "KB")


# ------------------------------------------------------------------------------------------------ trades and treasure
def goods():
    offers = [("minecraft:gold_ingot", 4, GEM, 1, 16), ("minecraft:netherite_scrap", 1, GEM, 10, 6), (GEM, 26, "mcu:raw_uru", 1, 3),
              (GEM, 5, "mcu:asgard_gold", 16, 16), (GEM, 8, "mcu:rainbow_bridge", 8, 8), (GEM, 10, "minecraft:golden_apple", 1, 4)]
    names = []
    for wanted, n, given, m, uses in offers:
        name = f"asgard_smith/{wanted.split(':')[1]}_{given.split(':')[1]}"
        names.append(f"mcu:{name}")
        dump(DATA / "mcu" / "villager_trade" / f"{name}.json", {"gives": stack(given, m), "max_uses": uses, "reputation_discount": 0.0, "wants": stack(wanted, n), "xp": 0})
    dump(DATA / "mcu" / "tags" / "villager_trade" / "asgard_smith.json", {"values": names})
    dump(DATA / "mcu" / "trade_set" / "asgard_smith.json", {"amount": len(offers), "random_sequence": "mcu:trade_set/asgard_smith", "trades": "#mcu:asgard_smith"})

    def item(name, weight, low=1, high=1):
        entry = {"type": "minecraft:item", "name": name, "weight": weight}
        if high > 1:
            entry["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}
        return entry
    dump(DATA / "mcu" / "loot_table" / "chests" / "asgard_temple.json", {"type": "minecraft:chest", "pools": [
        {"rolls": 1, "entries": [item("mcu:raw_uru", 3, 1, 2), item("mcu:uru_ingot", 1)]},
        {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
            item("minecraft:gold_ingot", 6, 2, 6), item("minecraft:golden_apple", 2), item("minecraft:emerald", 5, 2, 7),
            item("minecraft:experience_bottle", 4, 2, 5), item("mcu:asgard_trim", 4, 4, 10), item("minecraft:diamond", 2, 1, 2)]}]})


if __name__ == "__main__":
    blocks()
    people()
    sky()
    goods()
