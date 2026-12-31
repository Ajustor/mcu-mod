"""The world of the Dark Elves: the altar of the Aether, a sky without a sun but for the ring around it, what is left in the wrecks, and
the world itself. Its wind is in tools/gen_sounds.py.

Usage: python tools/gen_svartalfheim.py
"""
import math

import numpy as np
from PIL import Image

from gen_asgard_world import clouds, smooth
from gen_hero_assets import TEX, dump
from gen_nidavellir import part
from gen_villagers import DATA


def altar():
    """A black basin on a foot, four claws around it; what is in it glows, or not any more."""
    for name, light in (("aether_altar", 13), ("aether_altar_empty", 0)):
        boxes = [((2, 0, 2), (14, 2, 14), "stone"), ((5, 2, 5), (11, 8, 11), "sign"), ((3, 8, 3), (13, 10, 13), "stone")]
        boxes += [((x, 8, z), (x + 3, 14, z + 3), "stone") for x in (1, 12) for z in (1, 12)]
        boxes += [((4, 10, 1.5), (12, 12, 3.5), "stone"), ((4, 10, 12.5), (12, 12, 14.5), "stone"), ((1.5, 10, 4), (3.5, 12, 12), "stone"), ((12.5, 10, 4), (14.5, 12, 12), "stone")]
        boxes += [((3.5, 10, 3.5), (12.5, 11.5 if light else 10.2, 12.5), "aether")]
        part(name, boxes, {"stone": "minecraft:block/polished_blackstone", "sign": "minecraft:block/chiseled_polished_blackstone",
                           "aether": "mcu:block/red_vein" if light else "minecraft:block/obsidian"}, light, only="aether")


def sky(size=384):
    """Ash up to where one sees, darker and darker; to the north, over the stone, a black sun with a pale thread of light around it."""
    turns = [np.eye(3)]
    for axis, angle in ((0, 90), (0, -90), (0, 180), (2, 90), (2, -90)):
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        turns.append(np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == 0 else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
    t = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(t, t)
    picture = np.zeros((size * 2, size * 3, 3), np.uint8)
    sun = np.array([0.0, math.tan(math.radians(27)), -1.0])
    sun /= np.linalg.norm(sun)
    for face, turn in enumerate(turns):
        d = np.stack([u, -np.ones_like(u), v], -1) @ turn.T
        d /= np.linalg.norm(d, axis=-1, keepdims=True)
        up = d[..., 1]
        flat = d / np.maximum(0.13, np.abs(up))[..., None] * np.array([0.6, 0.1, 1])    # long veils, all the same way
        warp = np.stack([clouds(flat * 0.6 + k * 11, 703 + k, 3) for k in range(3)], -1) - 0.5
        n, m = clouds(flat * 0.7 + warp * 1.5, 720), clouds(flat * 1.8 + warp + 7, 740)
        high = smooth(0.12, 0.3, up)    # below, the veils would hang down like curtains
        low = np.exp(-np.maximum(0, up) / 0.26)
        rgb = np.array([17, 18, 23.0]) + np.array([72, 74, 80.0]) * (low ** 1.2)[..., None]
        rgb = rgb + (np.array([66, 68, 76.0]) - rgb) * (smooth(0.45, 0.8, n) * 0.55 * high)[..., None]
        rgb = rgb + (np.array([11, 11, 15.0]) - rgb) * (smooth(0.5, 0.8, m) * 0.6 * high)[..., None]
        near = np.arccos(np.clip(d @ sun, -1, 1))
        round_ = np.arctan2(d[..., 0], up - sun[1])
        ray = 0.35 + 0.9 * clouds(np.stack([np.cos(round_) * 2.2, np.sin(round_) * 2.2, near * 1.5], -1), 760, 3)
        rgb = rgb + np.array([150, 160, 178.0]) * (np.exp(-np.maximum(0, near - 0.135) / 0.10) * 0.55 * ray)[..., None]
        # Thicker where the light is about to come through, and never does.
        thick = 0.0075 + 0.006 * (0.5 + 0.5 * np.cos(round_ - 2.3)) ** 3
        rgb = rgb + (np.array([240, 244, 255.0]) - rgb) * np.exp(-((near - 0.137) / thick) ** 2)[..., None]
        rgb = np.where((near < 0.131)[..., None], np.array([6, 6, 9.0]), rgb)
        rgb = np.where((up < -0.02)[..., None], np.array([89, 92, 103.0]), rgb)
        fx, fy = face % 3 * size, face // 3 * size
        picture[fy:fy + size, fx:fx + size] = np.clip(rgb, 0, 255)
    out = TEX / "environment" / "svartalfheim_sky.png"
    Image.fromarray(picture // 3 * 3).save(out, optimize=True)
    print("sky:", out.stat().st_size // 1024, "KB")


def world():
    mcu = DATA / "mcu"
    dump(mcu / "dimension" / "svartalfheim.json", {"type": "mcu:svartalfheim", "generator": {"type": "mcu:svartalfheim", "settings": {
        "biome": "mcu:svartalfheim", "features": False, "lakes": False, "layers": [{"block": "minecraft:air", "height": 1}], "structure_overrides": []}}})
    dump(mcu / "dimension_type" / "svartalfheim.json", {
        "ambient_light": 0.2,
        "attributes": {
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "always", "can_sleep": "never", "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#3a3c44", "minecraft:visual/fog_color": "#585b66", "minecraft:visual/sky_color": "#26272d",
            "minecraft:visual/sky_light_color": "#c8d2e6", "minecraft:visual/sky_light_factor": 0.5},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True,
        "has_skylight": True, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "end"})
    dump(mcu / "worldgen" / "biome" / "svartalfheim.json", {
        "attributes": {"minecraft:audio/ambient_sounds": {"loop": "mcu:svartalf_wind"},
                       "minecraft:gameplay/natural_mob_spawns": {"argument": {"spawn_costs": {}, "spawns_by_category": {}}, "modifier": "overlay"},
                       "minecraft:visual/ambient_particles": {"argument": [{"particle": {"type": "minecraft:white_ash"}, "probability": 0.03}, {"particle": {"type": "minecraft:ash"}, "probability": 0.012}],
                                                              "modifier": "append"}},
        "carvers": [], "downfall": 0.0, "effects": {"water_color": "#30323a", "grass_color": "#3c3e42", "foliage_color": "#3c3e42"},
        "features": [], "has_precipitation": False, "temperature": 0.5})


def loot():
    def item(name, weight, low=1, high=1):
        entry = {"type": "minecraft:item", "name": name, "weight": weight}
        return entry if high == 1 else entry | {"modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}}
    dump(DATA / "mcu" / "loot_table" / "chests" / "svartalf_wreck.json", {"type": "minecraft:chest", "pools": [
        # In one of the chests or another, what the Aether is to be kept in.
        {"rolls": 1, "entries": [item("mcu:containment_orb", 2), item("minecraft:ender_pearl", 3, 1, 3), item("minecraft:golden_apple", 1), item("minecraft:obsidian", 3, 3, 6)]},
        {"rolls": {"type": "minecraft:uniform", "min": 4, "max": 6}, "entries": [
            item("mcu:raw_titanium", 5, 2, 6), item("mcu:raw_palladium", 4, 2, 4), item("minecraft:iron_ingot", 6, 3, 8), item("minecraft:gold_ingot", 4, 2, 5), item("minecraft:coal", 5, 4, 10),
            item("minecraft:redstone", 5, 4, 10), item("minecraft:golden_carrot", 3, 2, 5), item("minecraft:amethyst_shard", 3, 2, 6), item("minecraft:diamond", 1)]}]})
    # What the Aether is carried in goes to each of those who fought him, see AetherWatch: nobody misses it because a friend struck last.
    for name, each in (("malekith", [item("minecraft:netherite_scrap", 1, 2, 4), item("minecraft:diamond", 1, 3, 6), item("minecraft:gold_ingot", 1, 6, 12)]), ("dark_elf", [item("minecraft:iron_nugget", 1, 2, 5)])):
        dump(DATA / "mcu" / "loot_table" / "entities" / f"{name}.json", {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": [one]} for one in each]})


if __name__ == "__main__":
    altar()
    sky()
    world()
    loot()
