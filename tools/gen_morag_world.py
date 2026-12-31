"""Morag, the planet: its stormy sky, the world itself, what the sea and the looters have left there, and the stand the Orb waits on. The land is
made of the game's own blocks, and of those of tools/gen_morag.py.

Usage: python tools/gen_morag_world.py
"""
import math

import numpy as np
from PIL import Image

from gen_asgard_world import clouds, smooth
from gen_hero_assets import ASSETS, TEX, dump
from gen_villagers import DATA

FOG = np.array([88, 116, 126.0])


def towards(x, y, z):
    d = np.array([x, y, z], float)
    return d / np.linalg.norm(d)


def sky(size=384):
    """A lid of clouds, teal below and violet above, torn open in front of a moon so near that it drags the sea with it."""
    turns = [np.eye(3)]
    for axis, angle in ((0, 90), (0, -90), (0, 180), (2, 90), (2, -90)):
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        turns.append(np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == 0 else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
    t = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(t, t)
    picture = np.zeros((size * 2, size * 3, 3), np.uint8)
    moon, second = towards(0.52, 0.62, -0.86), towards(-0.80, 0.55, 0.30)
    for face, turn in enumerate(turns):
        d = np.stack([u, -np.ones_like(u), v], -1) @ turn.T
        d /= np.linalg.norm(d, axis=-1, keepdims=True)
        up = d[..., 1]
        flat = d / np.maximum(0.20, np.abs(up))[..., None] * np.array([1, 0.1, 1])
        warp = np.stack([clouds(flat * 0.5 + k * 11, 603 + k, 3) for k in range(3)], -1) - 0.5
        clear = smooth(0.04, 0.30, up)
        low, high = np.array([96, 134, 142.0]), np.array([38, 44, 70.0])
        rgb = low + (high - low) * smooth(0.0, 0.75, up)[..., None]

        # Two moons behind it all, the first one huge.
        gap = np.zeros_like(up)
        for where, radius, pale, seed, light in ((moon, 0.27, np.array([176, 206, 204.0]), 660, towards(-0.6, 0.5, 0.5)), (second, 0.085, np.array([178, 160, 206.0]), 670, towards(0.7, 0.4, 0.2))):
            near = np.arccos(np.clip(d @ where, -1, 1))
            on = (d - where * (d @ where)[..., None]) / math.sin(radius)
            normal = on - where * np.sqrt(np.clip(1 - (on ** 2).sum(-1), 0, 1))[..., None]
            seas = clouds(normal * 1.7 + 3, seed, 5)
            disc = pale * (0.50 + 0.62 * smooth(0.34, 0.66, seas))[..., None] * (0.30 + 0.85 * smooth(-0.35, 0.8, normal @ light))[..., None]
            inside = smooth(radius + 0.004, radius - 0.004, near)
            rgb = rgb + (disc - rgb) * (inside * 0.68)[..., None]
            rgb = rgb + pale * (np.exp(-np.maximum(0, near - radius) / 0.10) * (1 - inside) * 0.22)[..., None]
            gap = np.maximum(gap, smooth(radius * 1.5, radius * 0.6, near))

        # The clouds: two decks, each lit from where the moon is and dark underneath, thinner in front of it.
        flank = np.array([0.42, 0, -0.70]) * 0.16
        for seed, scale, dark, lit, much in ((620, 0.55, np.array([58, 66, 98.0]), np.array([104, 124, 146.0]), 0.75), (640, 1.05, np.array([34, 46, 62.0]), np.array([116, 146, 154.0]), 0.96)):
            at = flat * scale + warp * 1.5
            body, beside = clouds(at, seed, 6), clouds(at + flank, seed, 6)
            much_here = smooth(0.36, 0.60, body - 0.16 * gap) * much * clear
            light = np.clip(0.42 + (body - beside) * 3.4 + 0.45 * gap, 0, 1)
            shade = dark + (lit - dark) * light[..., None]
            shade = shade + (np.array([88, 68, 126.0]) - shade) * (smooth(0.46, 0.74, clouds(flat * 0.4 + 40 + scale, 680, 3)) * 0.42)[..., None]
            rgb = rgb + (shade - rgb) * much_here[..., None]

        # Rain that falls far away, then the mist over the sea.
        around = np.arctan2(d[..., 2], d[..., 0])
        curtain = clouds(np.stack([np.cos(around) * 5 + up * 1.2, np.sin(around) * 5, np.zeros_like(up)], -1), 690, 4)
        rgb = rgb * (1 - 0.24 * smooth(0.40, 0.70, curtain) * smooth(0.46, 0.05, up) * (up > 0))[..., None]
        rgb = rgb + (FOG - rgb) * (np.exp(-np.maximum(0, up) / 0.11) * 0.95)[..., None]
        rgb = np.where((up < 0)[..., None], FOG * 0.97, rgb)
        fx, fy = face % 3 * size, face // 3 * size
        picture[fy:fy + size, fx:fx + size] = np.clip(rgb, 0, 255)
    out = TEX / "environment" / "morag_sky.png"
    Image.fromarray(picture // 4 * 4).save(out, optimize=True)
    print("sky:", out.stat().st_size // 1024, "KB")


def world():
    mcu = DATA / "mcu"
    dump(mcu / "dimension" / "morag.json", {"type": "mcu:morag", "generator": {"type": "mcu:morag", "settings": {
        "biome": "mcu:morag", "features": False, "lakes": False, "layers": [{"block": "minecraft:air", "height": 1}], "structure_overrides": []}}})
    # Rain halves the red and the green of its fog, leaves six tenths of the blue, and brings it nearer, its beginning by 160 blocks and its end by 256:
    # this is the mist of the sky before that.
    dump(mcu / "dimension_type" / "morag.json", {
        "ambient_light": 0.26,
        "attributes": {
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "always", "can_sleep": "never", "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#4c6468", "minecraft:visual/fog_color": "#b0e8d2", "minecraft:visual/sky_color": "#3a4c62",
            "minecraft:visual/fog_start_distance": 200.0, "minecraft:visual/fog_end_distance": 620.0,
            "minecraft:visual/water_fog_color": "#0d3540",
            "minecraft:visual/sky_light_color": "#e4fff6", "minecraft:visual/sky_light_factor": 1.0},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True,
        "has_skylight": True, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "end"})
    dump(mcu / "worldgen" / "biome" / "morag.json", {
        "attributes": {"minecraft:audio/ambient_sounds": {"loop": "minecraft:ambient.soul_sand_valley.loop", "additions": {"sound": "minecraft:entity.lightning_bolt.thunder", "tick_chance": 0.0011}},
                       "minecraft:gameplay/natural_mob_spawns": {"argument": {"spawn_costs": {}, "spawns_by_category": {}}, "modifier": "overlay"}},
        "carvers": [], "downfall": 1.0, "effects": {"water_color": "#2c6472", "grass_color": "#4a6a58", "foliage_color": "#4a6a58"},
        "features": [], "has_precipitation": True, "temperature": 0.5})

    def item(name, weight, low=1, high=1):
        entry = {"type": "minecraft:item", "name": name, "weight": weight}
        if high > 1:
            entry["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}
        return entry

    def chest(name, low, high, entries):
        dump(mcu / "loot_table" / "chests" / f"{name}.json", {"type": "minecraft:chest", "pools": [{"rolls": {"type": "minecraft:uniform", "min": low, "max": high}, "entries": entries}]})
    chest("morag_crypt", 4, 6, [item("minecraft:prismarine_crystals", 5, 2, 6), item("minecraft:gold_ingot", 4, 1, 4), item("mcu:raw_palladium", 4, 2, 5), item("mcu:raw_vibranium", 1),
                                item("minecraft:diamond", 2, 1, 2), item("minecraft:nautilus_shell", 2), item("minecraft:emerald", 2, 1, 3)])
    chest("morag_ruin", 2, 4, [item("minecraft:prismarine_shard", 5, 2, 6), item("minecraft:prismarine_crystals", 4, 1, 4), item("minecraft:nautilus_shell", 2), item("minecraft:gold_nugget", 4, 3, 9),
                               item("mcu:raw_palladium", 2, 1, 3), item("minecraft:bone", 4, 1, 4)])

    def body(name, *all):
        pools = [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": what, "modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}}]} for what, low, high in all]
        dump(mcu / "loot_table" / "entities" / f"{name}.json", {"type": "minecraft:entity", "pools": pools})
    body("korath", ("minecraft:diamond", 2, 5), ("mcu:vibranium_ingot", 1, 3), ("minecraft:prismarine_crystals", 4, 10))
    body("sakaaran", ("minecraft:iron_nugget", 0, 4), ("minecraft:redstone", 0, 2))


def stand():
    """A dish of dark prismarine; in it the Orb, two shells of carved metal, and what they hide shining between them."""
    rng = np.random.default_rng(616)
    y, x = np.mgrid[0:16, 0:16]
    base = np.array([66, 58, 82.0]) * (0.72 + 0.30 * np.kron(rng.random((8, 8)), np.ones((2, 2))) + 0.22 * rng.random((16, 16)))[..., None]
    base *= (1.28 - 0.045 * y)[..., None]
    rings = (np.hypot(x - 7.5, y - 7.5) % 4 < 1) | ((x + y) % 8 == 0)
    base[rings] *= 0.58
    base[np.roll(rings, 1, 0) & ~rings] *= 1.35
    Image.fromarray(np.clip(base, 0, 255).astype(np.uint8)).save(TEX / "block" / "orb_shell.png", optimize=True)
    glow = np.array([176, 24, 224.0]) + (np.array([255, 176, 255.0]) - np.array([176, 24, 224.0])) * (0.5 + 0.5 * np.sin(x * 0.785 + 1.5 * np.sin(y * 0.785)))[..., None] ** 2
    Image.fromarray(np.clip(glow, 0, 255).astype(np.uint8)).save(TEX / "block" / "orb_light.png", optimize=True)

    def box(half, middle, texture, light=False):
        low, high = [m - h for m, h in zip(middle, half)], [m + h for m, h in zip(middle, half)]
        faces = {}
        for way, a, b in (("north", 0, 1), ("south", 0, 1), ("east", 2, 1), ("west", 2, 1), ("up", 0, 2), ("down", 0, 2)):
            faces[way] = {"uv": [round(8 - half[a], 2), round(8 - half[b], 2), round(8 + half[a], 2), round(8 + half[b], 2)], "texture": texture}
        return {"from": [round(k, 2) for k in low], "to": [round(k, 2) for k in high], "faces": faces, **({"shade": False, "light_emission": 15} if light else {})}
    dish = [box((6, 1, 6), (8, 1, 8), "#stone"), box((3, 1.5, 3), (8, 3.5, 8), "#brick"), box((5, 1, 5), (8, 6, 8), "#stone")]
    dish += [box((0.5, 0.75, 0.5), (8 + a, 7.75, 8 + b), "#stone") for a in (-4, 4) for b in (-4, 4)]
    orb = [box(half, (8, 11.5, 8), "#shell") for half in ((4.4, 2.3, 2.3), (2.3, 4.4, 2.3), (2.3, 2.3, 4.4), (3.9, 2.9, 2.9), (2.9, 3.9, 2.9), (2.9, 2.9, 3.9), (3.5, 3.4, 3.5))]
    orb += [box(half, (8, 11.7, 8), "#light", True) for half in ((4.5, 0.4, 2.4), (2.4, 0.4, 4.5), (3.98, 0.4, 3.0), (3.0, 0.4, 3.98), (3.6, 0.4, 3.6))]
    textures = {"particle": "minecraft:block/dark_prismarine", "stone": "minecraft:block/dark_prismarine", "brick": "minecraft:block/prismarine_bricks"}
    dump(ASSETS / "models" / "block" / "orb_stand_empty.json", {"parent": "minecraft:block/block", "textures": textures, "elements": dish})
    dump(ASSETS / "models" / "block" / "orb_stand.json", {"parent": "minecraft:block/block", "textures": {**textures, "shell": "mcu:block/orb_shell", "light": "mcu:block/orb_light"}, "elements": dish + orb})


if __name__ == "__main__":
    sky()
    world()
    stand()
