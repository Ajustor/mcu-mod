"""Knowhere: the bones of the dead god, the metal of the city, the board of bounties and the world itself.

Usage: python tools/gen_knowhere.py
"""
import math

from gen_asgard_world import cube
from gen_hero_assets import TEX, dump
from gen_nidavellir import part
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade
from gen_villagers import DATA


def blocks():
    def bone(x, y, tone="#948675", seed=71):        # porous, in long grains
        c = shade(rgba(tone), 0.86 + 0.16 * noise(x // 2, y // 5, seed) + 0.1 * noise(x, y // 2, seed + 1))
        pore = noise(x // 2 + 31, y // 2 + 7, seed + 2)
        return shade(c, 0.72) if pore > 0.86 else shade(c, 1.1) if pore < 0.1 else c

    def worn(x, y):
        return bone(x, y, "#6A5D56", 75)

    def marrow(x, y):                               # old gold that still glows, in the cracks of the bone
        k = math.sin(x * 0.8 + 2.2 * noise(y // 3, 3, 79)) + math.cos(y * 0.7 + 2.0 * noise(x // 3, 4, 80))
        if abs(k) < 0.55:
            return shade(rgba("#FFC24A"), 0.85 + 0.3 * (1 - abs(k) / 0.55))
        return shade(rgba("#B8741E"), 0.8 + 0.3 * noise(x, y, 81)) if abs(k) < 0.95 else worn(x, y)

    def deck(x, y):                                 # large dark plates with treads
        if x == 15 or y == 15:
            return rgba("#22252B")
        if x == 0 or y == 0:
            return rgba("#555A64")
        tread = (x + y) % 6 == 0 and (x // 3 + y // 3) % 2 == 0 or (x - y) % 6 == 0 and (x // 3 + y // 3) % 2 == 1
        return shade(rgba("#565C67" if tread else "#3C4048"), 0.93 + 0.12 * noise(x // 2, y // 2, 82))

    def sheet(x, y, rust=0.0):                      # patched from the hulls of ships: seams, rivets, stains
        seam = y in (7, 15) or x == (10 if y < 7 else 4)
        rivet = (y % 8 in (1, 5)) and x in ((9, 11) if y < 7 else (3, 5))
        c = shade(rgba("#747B86"), 0.86 + 0.14 * noise(x // 3, y // 8, 83) + 0.08 * noise(x, y, 84))
        if noise(x // 2 + 9, y // 4 + 3, 85) + 0.2 * noise(x, y, 86) < rust:
            c = shade(rgba("#9C5A36"), 0.78 + 0.34 * noise(x, y // 2, 87))
        return shade(c, 0.6) if seam else shade(c, 1.3) if rivet else c
    for name, paint in (("celestial_bone", bone), ("worn_celestial_bone", worn), ("celestial_marrow", marrow), ("dock_plate", deck),
                        ("salvaged_plate", lambda x, y: sheet(x, y, -1)), ("rusty_salvaged_plate", lambda x, y: sheet(x, y, 0.72))):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
        cube(name)

    def board(x, y):                                # wood, and the notices pinned to it
        if x in (0, 31) or y in (0, 31):
            return rgba("#3E2C1E")
        for px, py, w, h, seed in ((2, 3, 8, 12, 1), (12, 2, 8, 13, 2), (22, 4, 8, 11, 3), (4, 18, 9, 11, 4), (16, 18, 11, 10, 5)):
            u, v = x - px, y - py
            if 0 <= u < w and 0 <= v < h:
                if v == 0 and u == w // 2:
                    return rgba("#C23A2E")
                if v in (2, h - 2) and 1 <= u < w - 1:
                    return rgba("#5A4632")
                head, body = math.hypot(u - w / 2 + 0.5, v - h * 0.42) < 1.9, v > h * 0.55 and v < h - 3 and abs(u - w / 2 + 0.5) < 2.6
                return rgba("#6E4A3A") if head or body else shade(rgba("#DCC79A"), 0.9 + 0.12 * noise(x, y, 90 + seed))
        return shade(rgba("#6B4A30"), 0.85 + 0.2 * noise(x // 6, y, 89))
    write_png(TEX / "block" / "bounty_board.png", 32, 32, board)
    write_png(TEX / "block" / "bounty_board_back.png", 16, 16, lambda x, y: shade(rgba("#4A3322"), 0.85 + 0.2 * noise(x // 5, y, 88)))
    part("bounty_board", [((0, 0, 0), (16, 16, 2), "back"), ((0, 0, 2), (16, 16, 2.02), "front")],
         {"back": "mcu:block/bounty_board_back", "front": "mcu:block/bounty_board"})


def world():
    mcu = DATA / "mcu"
    dump(mcu / "dimension" / "knowhere.json", {"type": "mcu:knowhere", "generator": {"type": "mcu:knowhere", "settings": {
        "biome": "mcu:knowhere", "features": False, "lakes": False, "layers": [{"block": "minecraft:air", "height": 1}], "structure_overrides": []}}})
    dump(mcu / "dimension_type" / "knowhere.json", {
        "ambient_light": 0.24,
        "attributes": {
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "always", "can_sleep": "never", "error_message": {"translate": "block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#3a3038", "minecraft:visual/fog_color": "#120e16", "minecraft:visual/sky_color": "#08080e",
            "minecraft:visual/sky_light_color": "#c8c4e0", "minecraft:visual/sky_light_factor": 0.5},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True,
        "has_skylight": True, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "end"})
    dump(mcu / "worldgen" / "biome" / "knowhere.json", {
        "attributes": {"minecraft:gameplay/natural_mob_spawns": {"argument": {"spawn_costs": {}, "spawns_by_category": {}}, "modifier": "overlay"}},
        "carvers": [], "downfall": 0.0, "effects": {"water_color": "#4a6a7a", "grass_color": "#6a705a", "foliage_color": "#6a705a"},
        "features": [], "has_precipitation": False, "temperature": 0.5})


if __name__ == "__main__":
    blocks()
    world()
