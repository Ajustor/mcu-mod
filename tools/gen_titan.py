"""Titan: its dusty sky, the world itself, and what is left in the wreck. The land is made of the game's own blocks.

Usage: python tools/gen_titan.py
"""
import math

import numpy as np
from PIL import Image

from gen_asgard_world import clouds, smooth
from gen_hero_assets import TEX, dump
from gen_villagers import DATA


def towards(x, y, z):
    d = np.array([x, y, z], float)
    return d / np.linalg.norm(d)


def sky(size=384):
    """Orange dust for ever; through it, a huge pale world within its ring, and a moon in pieces."""
    turns = [np.eye(3)]
    for axis, angle in ((0, 90), (0, -90), (0, 180), (2, 90), (2, -90)):
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        turns.append(np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == 0 else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
    t = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(t, t)
    picture = np.zeros((size * 2, size * 3, 3), np.uint8)
    sun, giant, moon = towards(0.75, 0.42, 0.5), towards(0.62, 0.40, -1.0), towards(-0.72, 0.62, -0.75)
    tilt = towards(0.35, 0.9, 0.42)                 # the axis of the ring
    # Pieces of the moon: where, seen from its middle, and how big.
    rng = np.random.default_rng(7)
    side = np.cross(moon, [0, 1, 0]); side /= np.linalg.norm(side)
    above = np.cross(side, moon)
    bits = [(0.10 + 0.34 * k ** 1.4, rng.normal(0, 0.012 + 0.05 * k), 0.004 + 0.013 * rng.random() ** 2) for k in np.linspace(0, 1, 60)]
    for face, turn in enumerate(turns):
        d = np.stack([u, -np.ones_like(u), v], -1) @ turn.T
        d /= np.linalg.norm(d, axis=-1, keepdims=True)
        up = d[..., 1]
        flat = d / np.maximum(0.16, np.abs(up))[..., None] * np.array([1, 0.1, 1])
        warp = np.stack([clouds(flat * 0.6 + k * 11, 403 + k, 3) for k in range(3)], -1) - 0.5
        n, m = clouds(flat * 0.7 + warp * 1.6, 420), clouds(flat * 1.8 + warp + 5, 440)
        low = np.exp(-np.maximum(0, up) / 0.30)
        clear = smooth(0.14, 0.30, up)                # lower down the clouds would be drawn out into streaks
        high = np.array([142, 74, 44.0])
        rgb = high + (np.array([222, 152, 88.0]) - high) * (low ** 0.8)[..., None]

        # The giant, a third of its disc in shadow, and its ring in front and behind.
        near = np.arccos(np.clip(d @ giant, -1, 1))
        radius = 0.30
        inside = smooth(radius + 0.004, radius - 0.004, near)
        on = (d - giant * (d @ giant)[..., None]) / math.sin(radius)
        depth = np.sqrt(np.clip(1 - (on ** 2).sum(-1), 0, 1))
        normal = on - giant * depth[..., None]
        light = smooth(-0.25, 0.7, normal @ towards(0.9, 0.35, 0.3))
        band = 0.5 + 0.5 * np.sin((normal @ tilt) * 19 + 1.6 * clouds(normal * 2.2, 460, 3))
        disc = (np.array([238, 196, 140.0]) * band[..., None] + np.array([206, 146, 92.0]) * (1 - band[..., None])) * (0.62 + 0.42 * light[..., None])
        rgb = rgb + (disc - rgb) * (inside * 0.72)[..., None]
        along = d @ tilt
        far = np.where(np.abs(along) > 1e-4, (giant @ tilt) / np.where(np.abs(along) > 1e-4, along, 1), -1)
        hit = d * far[..., None] - giant            # where one's look meets the plane of the ring
        wide = np.linalg.norm(hit, axis=-1) / math.sin(radius)
        ring = smooth(1.35, 1.42, wide) * smooth(2.25, 2.15, wide) * (0.55 + 0.45 * np.sin(wide * 34) * np.sin(wide * 13 + 1)) * (far > 0) * smooth(1.72, 1.75, np.abs(wide - 0.0) + 2 * (np.abs(wide - 1.8) > 0.05))
        hidden = inside * (far > 1)
        rgb = rgb + (np.array([246, 208, 156.0]) - rgb) * (np.clip(ring, 0, 1) * (1 - hidden) * 0.6)[..., None]

        # The moon: a bowl with a bite out of it, and the trail of what came off.
        a, b = d @ side, d @ above
        ahead = d @ moon > 0
        r = np.hypot(a, b)
        edge = 0.105 + 0.012 * (clouds(np.stack([a * 22, b * 22, np.zeros_like(a)], -1), 470, 3) - 0.5)
        bite = np.hypot(a - 0.088, b + 0.03) - 0.070 - 0.03 * (clouds(np.stack([a * 40, b * 40, np.ones_like(a)], -1), 480, 3) - 0.5)
        whole = smooth(edge + 0.002, edge - 0.002, r) * smooth(-0.002, 0.002, bite) * ahead
        pits = clouds(np.stack([a * 45, b * 45, np.full_like(a, 4.0)], -1), 490, 4)
        pale = np.array([206, 178, 150.0]) * (0.62 + 0.5 * pits + 1.6 * np.clip(a + b, -0.1, 0.1))[..., None]
        glow = np.exp(-np.maximum(0, bite) / 0.012) * whole
        pale = pale + (np.array([120, 58, 34.0]) - pale) * (glow * 0.6)[..., None]
        rgb = rgb + (pale - rgb) * (whole * 0.8)[..., None]
        for x, y, bit in bits:
            shape = np.maximum(np.abs(a - x + 0.4 * (b + 0.03 + x * 0.35 - y)), np.abs(b + 0.03 + x * 0.35 - y) * 1.3)
            rgb = rgb + (np.array([176, 138, 108.0]) - rgb) * (smooth(bit + 0.0015, bit - 0.0015, shape) * ahead * 0.75)[..., None]

        # The sun behind the dust, then the dust itself over everything.
        glare = np.arccos(np.clip(d @ sun, -1, 1))
        rgb = rgb + np.array([255, 214, 150.0]) * (np.exp(-glare / 0.20) * 0.42 + smooth(0.052, 0.044, glare) * 0.5)[..., None]
        rgb = rgb + (np.array([232, 164, 98.0]) - rgb) * (smooth(0.45, 0.78, n) * clear * 0.55)[..., None]
        rgb = rgb + (np.array([120, 62, 40.0]) - rgb) * (smooth(0.54, 0.82, m) * clear * 0.42)[..., None]
        rgb = rgb + (np.array([214, 146, 86.0]) - rgb) * (np.exp(-np.maximum(0, up) / 0.09) * 0.9)[..., None]
        rgb = np.where((up < 0)[..., None], np.array([214, 146, 86.0]) * 0.96, rgb)
        fx, fy = face % 3 * size, face // 3 * size
        picture[fy:fy + size, fx:fx + size] = np.clip(rgb, 0, 255)
    out = TEX / "environment" / "titan_sky.png"
    Image.fromarray(picture // 4 * 4).save(out, optimize=True)
    print("sky:", out.stat().st_size // 1024, "KB")


def world():
    mcu = DATA / "mcu"
    dump(mcu / "dimension" / "titan.json", {"type": "mcu:titan", "generator": {"type": "mcu:titan", "settings": {
        "biome": "mcu:titan", "features": False, "lakes": False, "layers": [{"block": "minecraft:air", "height": 1}], "structure_overrides": []}}})
    dump(mcu / "dimension_type" / "titan.json", {
        "ambient_light": 0.2,
        "attributes": {
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "always", "can_sleep": "never", "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#54402f", "minecraft:visual/fog_color": "#d69256", "minecraft:visual/sky_color": "#a8623a",
            "minecraft:visual/sky_light_color": "#ffd9a8", "minecraft:visual/sky_light_factor": 0.85},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True,
        "has_skylight": True, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "end"})
    dump(mcu / "worldgen" / "biome" / "titan.json", {
        "attributes": {"minecraft:gameplay/natural_mob_spawns": {"argument": {"spawn_costs": {}, "spawns_by_category": {}}, "modifier": "overlay"},
                       "minecraft:visual/ambient_particles": {"argument": [{"particle": {"type": "minecraft:white_ash"}, "probability": 0.006}], "modifier": "append"}},
        "carvers": [], "downfall": 0.0, "effects": {"water_color": "#8a6a4a", "grass_color": "#8a6a3a", "foliage_color": "#8a6a3a"},
        "features": [], "has_precipitation": False, "temperature": 0.8})

    def item(name, weight, low=1, high=1, **components):
        entry, more = {"type": "minecraft:item", "name": name, "weight": weight}, []
        if high > 1:
            more.append({"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}})
        if components:
            more.append({"type": "minecraft:set_components", "components": {f"mcu:{key}": value for key, value in components.items()}})
        if more:
            entry["modifier"] = more[0] if len(more) == 1 else more
        return entry
    dump(mcu / "loot_table" / "chests" / "titan_wreck.json", {"type": "minecraft:chest", "pools": [
        {"rolls": 1, "entries": [item("mcu:oxygen_tank", 3, oxygen=6000), item("mcu:oxygen_tank", 2, oxygen=3000)]},
        {"rolls": {"type": "minecraft:uniform", "min": 4, "max": 6}, "entries": [
            item("mcu:raw_palladium", 5, 2, 5), item("mcu:raw_titanium", 5, 2, 6), item("mcu:raw_vibranium", 2, 1, 2), item("minecraft:iron_ingot", 6, 3, 8),
            item("minecraft:redstone", 5, 4, 10), item("minecraft:packed_ice", 3, 2, 6), item("minecraft:golden_carrot", 3, 2, 5), item("minecraft:diamond", 1)]}]})


if __name__ == "__main__":
    sky()
    world()
