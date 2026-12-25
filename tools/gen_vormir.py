"""Vormir: its rock, its sand, the altar, the keeper of the stone, the sky with its eclipse, and the world itself.

Usage: python tools/gen_vormir.py
"""
import math

import numpy as np
from PIL import Image

from gen_asgard_world import clouds, cube, person, smooth
from gen_hero_assets import TEX, dump
from gen_nidavellir import part
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade
from gen_villagers import DATA


def blocks():
    def rock(x, y):                                 # layered, tilted, a purple grey
        layer = (y * 2 + x + int(3 * noise(x // 4, y // 4, 41))) % 9
        c = shade(rgba("#5B4C63"), 0.86 + 0.22 * noise(x // 2, y // 2, 42) + 0.06 * noise(x, y, 5))
        return shade(c, 0.7) if layer == 0 else shade(c, 1.14) if layer == 1 else c

    def sand(x, y):                                 # wind ripples
        ripple = math.sin((y + 1.6 * math.sin(x * math.pi / 8)) * math.pi / 2.0)
        return shade(rgba("#A57F96"), 0.94 + 0.07 * ripple + 0.07 * noise(x, y, 43))

    def carved(x, y):                               # near black, thin orange veins in a square spiral
        c = shade(rgba("#2C2530"), 0.9 + 0.2 * noise(x, y, 44))
        d = max(abs(x - 7.5), abs(y - 7.5))
        if d in (5.5, 2.5) and not (x == 13 and 6 < y < 10 or x == 10 and y == 8):
            return shade(rgba("#8A5030"), 0.85 + 0.25 * noise(x, y, 45))
        return shade(c, 1.35) if y == 0 or x == 0 else shade(c, 0.65) if y == 15 or x == 15 else c

    def fire(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        return shade(rgba("#FF9A2E"), 1.35 - 0.07 * d + 0.12 * noise(x, y, 46))
    for name, paint in (("vormir_rock", rock), ("vormir_sand", sand), ("vormir_carved", carved)):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
        cube(name)
    write_png(TEX / "block" / "soul_altar_light.png", 16, 16, fire)
    part("soul_altar", [((1, 0, 1), (15, 3, 15), "stone"), ((4, 3, 4), (12, 10, 12), "stone"), ((2, 10, 2), (14, 13, 14), "stone"), ((5, 13, 5), (11, 13.6, 11), "light"),
                        ((3.8, 5, 7), (12.2, 8, 9), "light"), ((7, 5, 3.8), (9, 8, 12.2), "light")],
         {"stone": "mcu:block/vormir_carved", "light": "mcu:block/soul_altar_light"}, 12, only="light")


def keeper():
    """A red skull in a hood, wrapped in black rags."""
    path = TEX / "entity" / "asgardian" / "keeper.png"
    write_png(path, 128, 64, person("#9E2A2C", "#141216", "#1B181E", "#17141A", "#121014", long_hair=True, eyes="#F3D9A8", helmet=True, armour=None or "#19161C"))
    picture = Image.open(path).convert("RGBA")
    px = picture.load()
    bone, dark = (168, 46, 44), (52, 10, 14)
    for i in range(8):                              # the face, on the front of the head: 8..15, 8..15
        for j in range(8):
            x, y = 8 + i, 8 + j
            if j < 1 or i in (0, 7):
                px[x, y] = (18, 15, 20, 255)
                continue
            c = bone
            if j in (3, 4) and i in (1, 2, 5, 6):
                c = (246, 214, 150) if j == 4 and i in (2, 5) else dark
            elif j == 5 and i in (3, 4) or j == 7 and i in (1, 6):
                c = dark
            elif j == 6 and 2 <= i <= 5:
                c = (206, 180, 160) if i % 2 else (120, 60, 56)
            k = 0.92 + 0.14 * noise(x, y, 47)
            px[x, y] = tuple(min(255, int(v * k)) for v in c) + (255,)
    for x in range(32, 64):                         # the hood around it, open in front
        for y in range(0, 16):
            if y < 8 and not 40 <= x < 56:
                continue
            front = 40 <= x < 48 and y >= 8
            under = 48 <= x < 56 and y < 8
            if under or front and 41 <= x <= 46 and y >= 9:
                px[x, y] = (0, 0, 0, 0)
            else:
                k = 0.85 + 0.3 * noise(x, y, 48)
                px[x, y] = tuple(int(v * k) for v in (30, 26, 34)) + (255,)
    picture.save(path, optimize=True)


def sky(size=384):
    """Dusk for ever: violet and orange clouds, and a black sun behind which another one burns."""
    turns = [np.eye(3)]
    for axis, angle in ((0, 90), (0, -90), (0, 180), (2, 90), (2, -90)):
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        turns.append(np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == 0 else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
    t = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(t, t)
    picture = np.zeros((size * 2, size * 3, 3), np.uint8)
    sun = np.array([0.0, 0.52, -1.0])
    sun /= np.linalg.norm(sun)
    for face, turn in enumerate(turns):
        d = np.stack([u, -np.ones_like(u), v], -1) @ turn.T
        d /= np.linalg.norm(d, axis=-1, keepdims=True)
        up = d[..., 1]
        flat = d / np.maximum(0.16, np.abs(up))[..., None] * np.array([1, 0.1, 1])  # clouds stretched towards the horizon
        warp = np.stack([clouds(flat * 0.7 + k * 13, 303 + k, 3) for k in range(3)], -1) - 0.5
        n, m = clouds(flat * 0.8 + warp * 1.4, 320), clouds(flat * 1.7 + warp + 5, 340)
        low = np.exp(-np.maximum(0, up) / 0.22)
        rgb = np.array([38, 27, 62.0]) + (np.array([214, 118, 84.0]) - np.array([38, 27, 62.0])) * (low ** 1.3)[..., None] * 0.85
        rgb = rgb + (np.array([112, 66, 116.0]) - rgb) * (smooth(0.42, 0.75, n) * 0.6)[..., None]
        rgb = rgb + (np.array([30, 20, 44.0]) - rgb) * (smooth(0.52, 0.8, m) * 0.55)[..., None]
        near = np.arccos(np.clip(d @ sun, -1, 1))
        ray = 0.5 + 0.5 * clouds(np.stack([np.arctan2(d[..., 0], up - sun[1]) * 3, near * 2, np.zeros_like(near)], -1), 360, 3)
        rgb = rgb + np.array([255, 150, 70.0]) * (np.exp(-np.maximum(0, near - 0.12) / 0.16) * 0.75 * ray)[..., None]
        rgb = rgb + (np.array([255, 232, 190.0]) - rgb) * np.exp(-((near - 0.122) / 0.011) ** 2)[..., None]
        rgb = np.where((near < 0.117)[..., None], np.array([12, 8, 16.0]), rgb)
        rgb = np.where((up < -0.02)[..., None], np.array([86, 56, 80.0]) * (0.75 + 0.2 * low[..., None]), rgb)
        fx, fy = face % 3 * size, face // 3 * size
        picture[fy:fy + size, fx:fx + size] = np.clip(rgb, 0, 255)
    out = TEX / "environment" / "vormir_sky.png"
    Image.fromarray(picture // 4 * 4).save(out, optimize=True)
    print("sky:", out.stat().st_size // 1024, "KB")


def world():
    mcu = DATA / "mcu"
    dump(mcu / "dimension" / "vormir.json", {"type": "mcu:vormir", "generator": {"type": "mcu:vormir", "settings": {
        "biome": "mcu:vormir", "features": False, "lakes": False, "layers": [{"block": "minecraft:air", "height": 1}], "structure_overrides": []}}})
    dump(mcu / "dimension_type" / "vormir.json", {
        "ambient_light": 0.2,
        "attributes": {
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "always", "can_sleep": "never", "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#4a3448", "minecraft:visual/fog_color": "#7a5064", "minecraft:visual/sky_color": "#4a3458",
            "minecraft:visual/sky_light_color": "#ffb890", "minecraft:visual/sky_light_factor": 0.6},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True,
        "has_skylight": True, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "end"})
    dump(mcu / "worldgen" / "biome" / "vormir.json", {
        "attributes": {"minecraft:gameplay/natural_mob_spawns": {"argument": {"spawn_costs": {}, "spawns_by_category": {}}, "modifier": "overlay"},
                       "minecraft:visual/ambient_particles": {"argument": [{"particle": {"type": "minecraft:white_ash"}, "probability": 0.004}], "modifier": "append"}},
        "carvers": [], "downfall": 0.0, "effects": {"water_color": "#6b5a86", "grass_color": "#6a5a6a", "foliage_color": "#6a5a6a"},
        "features": [], "has_precipitation": False, "temperature": 0.5})


if __name__ == "__main__":
    blocks()
    keeper()
    sky()
    world()
