"""The light that runs in the stone of two places: violet around the meteorite, breathing slowly; red under the monolith, beating like a
heart; and the Aether between its pillars. The pictures do it by themselves, nothing in the game has to. The chest of the miner as well,
in the gallery that goes to the meteorite.

Usage: python tools/gen_veins.py
"""
import math
import random

import numpy as np
from PIL import Image

from gen_hero_assets import ASSETS, dump
from gen_phase2_assets import DATA

TEX, MODELS = ASSETS / "textures" / "block", ASSETS / "models" / "block"
N = 16


def cracks(seed, points):
    """How near the border between two stones each pixel is, from 0 to 1. Goes round on every side."""
    rng = random.Random(seed)
    seeds = [(rng.random() * N, rng.random() * N) for _ in range(points)]
    out = np.zeros((N, N))
    for y in range(N):
        for x in range(N):
            near = sorted(math.hypot(min(abs(x + 0.5 - a), N - abs(x + 0.5 - a)), min(abs(y + 0.5 - b), N - abs(y + 0.5 - b))) for a, b in seeds)
            out[y, x] = max(0, 1 - (near[1] - near[0]) / 2.6)
    return out


def ramp(t, colours):
    t = min(max(t, 0), 1) * (len(colours) - 1)
    i = min(int(t), len(colours) - 2)
    return np.array(colours[i]) * (1 - (t - i)) + np.array(colours[i + 1]) * (t - i)


def rgb(text):
    return [int(text[i:i + 2], 16) for i in (0, 2, 4)]


def vein(name, seed, points, stone, light, beats, ticks):
    rng, edge = random.Random(seed + 1), cracks(seed, points)
    grain = np.array([[rng.choice(stone) for _ in range(N)] for _ in range(N)], float)
    along = np.array([[rng.random() for _ in range(N)] for _ in range(N)])
    frames = []
    for beat in beats:
        frame = np.zeros((N, N, 3))
        for y in range(N):
            for x in range(N):
                e = edge[y, x] * (0.8 + 0.3 * along[y, x])
                lit = max(0, e - 0.22) / 0.78 * beat
                frame[y, x] = grain[y, x] if lit <= 0.02 else ramp(0.18 + 0.82 * lit, light)
        frames.append(frame)
    save(name, frames, ticks)
    model(name, {"all": f"mcu:block/{name}"}, [{"from": [0, 0, 0], "to": [16, 16, 16], "shade": False, "light_emission": 15,
                                                "faces": {way: {"texture": "#all", "cullface": way} for way in ("north", "south", "east", "west", "up", "down")}}])


def save(name, frames, ticks):
    TEX.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(np.concatenate(frames), 0, 255).astype("uint8")).save(TEX / f"{name}.png", optimize=True)
    dump(TEX / f"{name}.png.mcmeta", {"animation": {"frametime": ticks, "interpolate": True}})


def model(name, textures, elements):
    dump(MODELS / f"{name}.json", {"parent": "block/block", "textures": {"particle": f"mcu:block/{name}", **textures}, "elements": elements})


def aether():
    """A red thing that pours upwards and is never the same: slow clouds of it, brighter where they meet, clear in between."""
    count, frames = 16, []
    rng = random.Random(8)
    waves = [(rng.choice((-1, 0, 1)), rng.choice((1, 1, 2)), rng.choice((1, 1, 2)), rng.random() * 6.3, 0.6 + rng.random() * 0.8) for _ in range(6)]
    for f in range(count):
        turn, frame = f / count * 2 * math.pi, np.zeros((N, N, 4))
        for y in range(N):
            for x in range(N):
                u, v = x / N * 2 * math.pi, y / N * 2 * math.pi
                bent = u + 0.9 * math.sin(v + turn)
                cloud = sum(big * math.sin(wide * bent + tall * v + fast * turn + phase) for wide, tall, fast, phase, big in waves) / sum(w[4] for w in waves)
                t = 0.5 + 0.9 * cloud
                frame[y, x, :3] = ramp(t, [rgb("3C0006"), rgb("7E000C"), rgb("C40A10"), rgb("F2281A"), rgb("FF7A4A")])
                frame[y, x, 3] = 110 + 130 * min(max(t, 0), 1)
        frames.append(frame)
    save("aether_light", frames, 4)
    faces = {way: {"texture": "#all", "uv": [2, 0, 14, 16]} for way in ("north", "south", "east", "west")}
    model("aether_light", {"all": "mcu:block/aether_light"}, [{"from": [2, 0, 2], "to": [14, 16, 14], "shade": False, "light_emission": 15,
                                                               "faces": {**faces, **{way: {"texture": "#all", "cullface": way} for way in ("up", "down")}}}])


# Slow: ten seconds from one breath to the next.
vein("violet_vein", 14, 6, [rgb("231F2E"), rgb("2B2638"), rgb("1C1926"), rgb("322C40")], [rgb("2A1650"), rgb("5B2FC4"), rgb("9A5CFF"), rgb("E2C8FF")],
     [0.95, 0.88, 0.74, 0.6, 0.5, 0.46, 0.5, 0.6, 0.74, 0.88], 20)
# Two beats, then a rest.
vein("red_vein", 23, 5, [rgb("1A1417"), rgb("221B1F"), rgb("150F12"), rgb("2A2226")], [rgb("3A0407"), rgb("9A0A10"), rgb("F02418"), rgb("FFA070")],
     [1, 0.72, 0.5, 0.86, 0.66, 0.5, 0.42, 0.38, 0.35, 0.34, 0.34, 0.5], 5)
aether()


def loot(name, low, high, weight=1):
    return {"type": "minecraft:item", "name": name, "weight": weight, "modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}}


# What a man on his own had with him, and none of the metal: he never got a piece of it.
dump(DATA / "loot_table" / "chests" / "miner_gallery.json", {"type": "minecraft:chest", "pools": [{"rolls": {"type": "minecraft:uniform", "min": 4, "max": 6}, "entries": [
    loot("minecraft:bread", 1, 4, 6), loot("minecraft:torch", 3, 10, 6), loot("minecraft:coal", 2, 7, 5), loot("minecraft:rail", 3, 8, 4), loot("minecraft:amethyst_shard", 1, 4, 4),
    loot("minecraft:raw_iron", 1, 3, 3), loot("minecraft:lantern", 1, 1, 2), {"type": "minecraft:item", "name": "minecraft:iron_pickaxe", "weight": 1}]}]})
print("veins written to", ASSETS)
