"""Nidavellir: the metal of the dwarves, the star, the forge, Eitri, the sky, the treasure and the world itself.

Usage: python tools/gen_nidavellir.py
"""
import math

import numpy as np
from PIL import Image

from gen_asgard_world import clouds, cube, person, smooth
from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade
from gen_villagers import DATA


# ------------------------------------------------------------------------------------------------ blocks
def blocks():
    def steel(x, y):                                # broad brushed plates, a rivet in each corner
        if (x in (2, 13)) and (y in (2, 13)):
            return rgba("#C9CDD4")
        c = shade(rgba("#868C96"), 0.92 + 0.14 * noise(x // 4, y, 21) + 0.05 * noise(x, y, 5))
        return shade(c, 1.18) if x == 0 or y == 0 else shade(c, 0.7) if x == 15 or y == 15 else c

    def plate(x, y):                                # dark, scorched
        c = shade(rgba("#3E434C"), 0.85 + 0.3 * noise(x // 3, y // 3, 22) + 0.08 * noise(x, y, 6))
        return shade(c, 1.25) if y == 0 else shade(c, 0.65) if y == 15 or x == 15 else c

    def rib(x, y):                                  # old bronze, with angular interlace
        if y in (0, 15):
            return rgba("#D8AC62") if y == 0 else rgba("#5A3E1C")
        d = min(abs((x + y) % 8 - 3.5), abs((x - y) % 8 - 3.5))
        if y in (1, 14):
            return rgba("#7A5628")
        return shade(rgba("#C6964C") if d < 1 else rgba("#94692F") if d < 2 else rgba("#6E4C22"), 0.93 + 0.12 * noise(x, y, 7))

    def brick(x, y):
        row = y // 5
        joint = y % 5 == 4 or (x + row * 5) % 10 == 0
        if joint:
            return rgba("#2A282E")
        return shade(rgba("#5C5860"), 0.86 + 0.26 * noise((x + row * 5) // 10 + 7 * row, row, 23) + 0.08 * noise(x, y, 8))

    def crust(x, y):                                # cooling slag; embers in the cracks
        k = noise(x / 2.2, y / 2.2, 24) if False else noise(x // 2 + y // 3, y // 2, 24)
        vein = abs(math.sin(x * 0.9 + 1.7 * noise(y // 2, 1, 25)) + math.cos(y * 0.8 + 1.4 * noise(x // 2, 2, 26))) < 0.22
        return shade(rgba("#FF8A2A"), 0.8 + 0.3 * abs(noise(x, y, 9))) if vein else shade(rgba("#4A2C1E"), 0.8 + 0.35 * abs(k))
    for name, paint in (("dwarven_steel", steel), ("dwarven_plate", plate), ("dwarven_rib", rib), ("dwarven_brick", brick), ("star_crust", crust)):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
        cube(name)

    frames = 16

    def heart(x, y):                                # slow boiling light, looping
        f, v = y // 16, y % 16
        a = 2 * math.pi * f / frames
        k = 0.5 + 0.25 * math.sin(x * math.pi / 8 + a) * math.cos(v * math.pi / 8) + 0.25 * math.cos((x + v) * math.pi / 8 - a)
        return 255, int(196 + 56 * k), int(96 + 140 * k * k), 255
    write_png(TEX / "block" / "star_heart.png", 16, 16 * frames, heart)
    dump(TEX / "block" / "star_heart.png.mcmeta", {"animation": {"frametime": 5, "interpolate": True}})
    glowing("star_heart", [((0, 0, 0), (16, 16, 16), "all")], {"all": "mcu:block/star_heart"}, 15)

    def petal(x, y):                                # the scales of the iris
        d = (x + y * 0.5) % 8
        c = shade(rgba("#A4814A") if d < 1 else rgba("#6C6F78"), 0.9 + 0.15 * noise(x, y, 27))
        return shade(c, 1.15 - d * 0.05)
    write_png(TEX / "block" / "forge_iris.png", 16, 16, petal)
    part("forge_iris", [((0, 0, 5), (16, 16, 11), "all")], {"all": "mcu:block/forge_iris"})

    textures = {"metal": "mcu:block/dwarven_plate", "rib": "mcu:block/dwarven_rib"}
    part("iris_handle", [((4, 0, 4), (12, 3, 12), "metal"), ((7, 3, 7), (9, 13, 9), "metal"), ((5, 13, 6), (11, 16, 10), "rib")], textures)
    pot = [((1, 0, 1), (15, 3, 15), "metal"), ((0, 3, 0), (16, 14, 2), "rib"), ((0, 3, 14), (16, 14, 16), "rib"), ((0, 3, 2), (2, 14, 14), "rib"), ((14, 3, 2), (16, 14, 14), "rib")]
    uru = lambda x, y: shade(rgba("#7E93A8") if (x // 4 + y // 3) % 2 else rgba("#5E7288"), 0.9 + 0.2 * noise(x, y, 28))
    write_png(TEX / "block" / "crucible_uru.png", 16, 16, uru)
    part("star_crucible", pot, textures)
    part("star_crucible_filled", pot + [((2, 3, 2), (14, 10, 14), "in")], textures | {"in": "mcu:block/crucible_uru"})
    glowing("star_crucible_molten", pot + [((2, 3, 2), (14, 12, 14), "in")], textures | {"in": "mcu:block/star_heart"}, 15, only="in")


def part(name, boxes, textures, light=0, only=None):
    elements = []
    for low, high, texture in boxes:
        element = {"from": list(low), "to": list(high), "faces": {f: {"texture": f"#{texture}"} for f in ("north", "south", "east", "west", "up", "down")}}
        if light and only in (None, texture):
            element["light_emission"] = light
        elements.append(element)
    first = next(iter(textures.values()))
    dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": textures | {"particle": first}, "elements": elements})


def glowing(name, boxes, textures, light, only=None):
    part(name, boxes, textures, light, only)


def icon():
    """Calling Heimdall: his horned helmet, in the light of the Bifrost."""
    folder = TEX / "gui" / "ability"
    picture = Image.open(folder / "bifrost.png").convert("RGBA")
    px = picture.load()
    tones = {"#": (22, 16, 20), "l": (255, 232, 150), "g": (240, 190, 66), "d": (176, 118, 30), "e": (255, 170, 60), "s": (24, 18, 26)}
    helmet = """
#l#..............#g#
#lg#............#gd#
#lg#............#gd#
#lgg#..........#ggd#
.#lg#...####...#gd#.
.#lgg##llgggd##ggd#.
..#llgllllggggdgd#..
...##lllllggggdd#...
....#llllglgggd#....
....#lggglgdddd#....
....#g###lg###d#....
....#g#e#lg#e#d#....
....#lg##lg##gd#....
....#lgs#lg#sgd#....
....#lgs#lg#sgd#....
....#lgss##ssgd#....
....#lgsssssgdd#....
.....#gg#ss#gd#.....
......##....##......""".split()
    for y, row in enumerate(helmet):
        for x, c in enumerate(row):
            if c != ".":
                px[6 + x, 10 + y] = tones[c] + (255,)
    picture.save(folder / "heimdall_call.png", optimize=True)


# ------------------------------------------------------------------------------------------------ Eitri
def eitri():
    paint = person("#D8A684", "#5A3A26", "#4A3A2C", "#6E5238", "#000000", long_hair=True, beard=True, apron="#33261C", eyes="#5A7A8A")
    path = TEX / "entity" / "asgardian" / "eitri.png"
    write_png(path, 128, 64, paint)
    # His hands, that Thanos took: cast in metal.
    picture = Image.open(path).convert("RGBA")
    px = picture.load()
    for x in range(40, 56):
        for y in range(16, 32):
            inside = y >= 26 or y < 20 and 48 <= x < 52
            if inside and px[x, y][3]:
                k = 0.85 + 0.25 * noise(x, y, 29) + (0.2 if y == 26 else 0)
                px[x, y] = tuple(min(255, int(c * k)) for c in (150, 156, 166)) + (255,)
    picture.save(path, optimize=True)


# ------------------------------------------------------------------------------------------------ the sky
def sky(size=384):
    """Colder and emptier than Asgard's: the smoke of a dead star, and few others left."""
    turns = [np.eye(3)]
    for axis, angle in ((0, 90), (0, -90), (0, 180), (2, 90), (2, -90)):
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        turns.append(np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == 0 else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
    t = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(t, t)
    picture = np.zeros((size * 2, size * 3, 3), np.uint8)
    rng = np.random.RandomState(19)
    stars = rng.normal(size=(1100, 3))
    stars /= np.linalg.norm(stars, axis=1, keepdims=True)
    lights, warm = rng.uniform(0.3, 1, 1100) ** 2.2, rng.uniform(0, 1, 1100)
    band = np.array([0.2, 0.9, 0.35])
    band /= np.linalg.norm(band)
    for face, turn in enumerate(turns):
        d = np.stack([u, -np.ones_like(u), v], -1) @ turn.T
        d /= np.linalg.norm(d, axis=-1, keepdims=True)
        warp = np.stack([clouds(d * 1.8 + k * 13, 103 + k, 4) for k in range(3)], -1) - 0.5
        n, m = clouds(d * 2.1 + warp * 2.0, 120), clouds(d * 3.4 + warp * 1.6 + 5, 140)
        river = np.exp(-((d @ band + 0.35 * (n - 0.5)) / 0.36) ** 2)
        rgb = np.array([7, 8, 18.0]) + np.zeros(d.shape)
        for colour, amount in (((34, 74, 118), smooth(0.42, 0.78, n) * (0.25 + river)), ((150, 74, 30), smooth(0.5, 0.8, m) * river),
                               ((240, 160, 80), smooth(0.62, 0.85, m) * river ** 2), ((60, 40, 90), smooth(0.5, 0.8, 1 - n) * 0.5)):
            rgb = rgb + np.array(colour) * amount[..., None] * 0.75
        rgb = rgb * (1 - 0.7 * (smooth(0.5, 0.72, clouds(d * 4.5 + 70, 160)) * river)[..., None])
        for (x, y, z), light, w in zip(stars @ turn, lights, warm):
            if y > -0.5:
                continue
            i, j = int((x / -y + 1) / 2 * size), int((z / -y + 1) / 2 * size)
            if 0 <= i < size and 0 <= j < size:
                tint = np.array([255, 214, 170]) if w < 0.25 else np.array([190, 214, 255]) if w > 0.6 else np.array([240, 240, 250])
                rgb[j, i] = np.maximum(rgb[j, i], tint * light)
        fx, fy = face % 3 * size, face // 3 * size
        picture[fy:fy + size, fx:fx + size] = np.clip(rgb, 0, 255)
    out = TEX / "environment" / "nidavellir_sky.png"
    Image.fromarray(picture // 4 * 4).save(out, optimize=True)
    print("sky:", out.stat().st_size // 1024, "KB")


def star(width=512, height=256):
    """Wrapped around the ball: boiling light, and the crust that is slowly winning."""
    lon, lat = np.meshgrid((np.arange(width) + 0.5) / width * 2 * math.pi, (np.arange(height) + 0.5) / height * math.pi)
    d = np.stack([np.sin(lat) * np.cos(lon), np.cos(lat), np.sin(lat) * np.sin(lon)], -1)
    warp = np.stack([clouds(d * 3 + k * 11, 203 + k, 3) for k in range(3)], -1) - 0.5
    boil, crust, vein = clouds(d * 7 + warp * 2.5, 220), clouds(d * 2.6 + warp * 1.8 + 4, 240), clouds(d * 9 + warp * 3, 260)
    rgb = np.array([255, 176, 70.0]) + (np.array([255, 246, 206.0]) - np.array([255, 176, 70.0])) * smooth(0.35, 0.68, boil)[..., None]
    cold = smooth(0.52, 0.62, crust) * (1 - 0.85 * smooth(0.0, 1.0, 1 - np.abs(vein - 0.5) / 0.05))
    rgb = rgb + (np.array([92, 38, 20.0]) * (0.7 + 0.6 * boil[..., None]) - rgb) * (0.9 * cold)[..., None]
    out = TEX / "environment" / "dying_star.png"
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8) // 4 * 4).save(out, optimize=True)


# ------------------------------------------------------------------------------------------------ data
def world():
    mcu = DATA / "mcu"
    dump(mcu / "dimension" / "nidavellir.json", {"type": "mcu:nidavellir", "generator": {"type": "mcu:nidavellir", "settings": {
        "biome": "mcu:nidavellir", "features": False, "lakes": False, "layers": [{"block": "minecraft:air", "height": 1}], "structure_overrides": []}}})
    dump(mcu / "dimension_type" / "nidavellir.json", {
        "ambient_light": 0.16,
        "attributes": {
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "always", "can_sleep": "never", "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#33303a", "minecraft:visual/fog_color": "#1a1822", "minecraft:visual/sky_color": "#0c0c16",
            "minecraft:visual/sky_light_color": "#ffcf96", "minecraft:visual/sky_light_factor": 0.55},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True,
        "has_skylight": True, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "end"})
    dump(mcu / "worldgen" / "biome" / "nidavellir.json", {
        "attributes": {"minecraft:gameplay/natural_mob_spawns": {"argument": {"spawn_costs": {}, "spawns_by_category": {}}, "modifier": "overlay"}},
        "carvers": [], "downfall": 0.0, "effects": {"water_color": "#3f6f96", "grass_color": "#6a705a", "foliage_color": "#6a705a"},
        "features": [], "has_precipitation": False, "temperature": 0.2})

    def item(name, weight, low=1, high=1):
        entry = {"type": "minecraft:item", "name": name, "weight": weight}
        if high > 1:
            entry["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}
        return entry
    dump(mcu / "loot_table" / "chests" / "nidavellir_forge.json", {"type": "minecraft:chest", "pools": [
        {"rolls": 1, "entries": [item("mcu:uru_ingot", 1, 2, 3)]},
        {"rolls": {"type": "minecraft:uniform", "min": 4, "max": 6}, "entries": [
            item("mcu:raw_uru", 4, 1, 2), item("minecraft:leather", 5, 1, 3), item("minecraft:iron_ingot", 6, 4, 10), item("minecraft:gold_ingot", 5, 3, 8),
            item("minecraft:diamond", 3, 1, 3), item("mcu:dwarven_rib", 4, 6, 14), item("minecraft:netherite_scrap", 1)]}]})


if __name__ == "__main__":
    blocks()
    icon()
    eitri()
    sky()
    star()
    world()
