"""World generation data of the mod: where ores and structures appear (data/mcu/worldgen).

Ore targets copy the vanilla 26.3 convention: stone and deepslate variants, tuff decided by height.
Usage: python tools/gen_worldgen.py
"""
import json
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "data" / "mcu" / "worldgen"


def write(kind, name, data):
    path = OUT / kind / f"{name}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def tag(name):
    return {"predicate_type": "minecraft:tag_match", "tag": f"minecraft:{name}"}


def target(block, replaceable, low, high):
    by_height = tag("height_specific_ore_replaceables")
    return {"state": block, "target": {"predicate_type": "minecraft:any_of", "rules": [
        {"predicate_type": "minecraft:all_of", "rules": [by_height, {
            "predicate_type": "minecraft:height_match", "min_inclusive": low, "max_inclusive": high}]},
        {"predicate_type": "minecraft:all_of", "rules": [
            {"predicate_type": "minecraft:not", "rule": by_height}, tag(replaceable)]}]}}


def ore(name, stone, deepslate, size, count, low, high, exposed_loss=0.0, rarity=None):
    write("feature", name, {
        "type": "minecraft:ore", "size": size, "discard_chance_on_air_exposure": exposed_loss,
        "targets": [target(stone, "stone_ore_replaceables", 0, 2031), target(deepslate, "deepslate_ore_replaceables", -2032, 8)]})
    chance = {"type": "minecraft:rarity_filter", "chance": rarity} if rarity else {"type": "minecraft:count", "count": count}
    write("placed_feature", name, {"feature": f"mcu:{name}", "placement": [
        chance, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {
            "type": "minecraft:trapezoid", "min_inclusive": {"absolute": low}, "max_inclusive": {"absolute": high}}},
        {"type": "minecraft:biome"}]})


def structure(name, spacing, biomes, laid=False, in_water=False, away_from="villages", apart_from=(), alone=True, headroom=0, around=None, found=True):
    """A ruin: the feature draws it, the structure tells the game where, so that /locate finds it. Those of the game that
    share its biomes would be built over it: it keeps six chunks away from them, and four away from those of apart_from.
    Not alone: it shares the squares of a set written by set_of. Headroom: blocks there must be above the ground.
    Laid: one of the wide places (Place, LaidStructure), that measures the land before it is announced and is drawn after what grows.
    Not found: known to the game, since worlds have some already, but no world makes another."""
    write("feature", name, {"type": f"mcu:{name}"})
    tags = OUT.parent / "tags" / "worldgen" / "biome" / "has_structure" / f"{name}.json"
    tags.parent.mkdir(parents=True, exist_ok=True)
    tags.write_text(json.dumps({"values": [b.replace("#", "#minecraft:") if b[0] == "#" else f"minecraft:{b}" for b in biomes]}, indent=2) + "\n", encoding="utf-8")
    data = {"type": "mcu:ruin", "biomes": f"#mcu:has_structure/{name}", "feature": f"mcu:{name}", "spawn_overrides": {}, "step": "surface_structures"}
    if laid:
        data.update(type="mcu:laid", step="top_layer_modification", spacing=spacing, separation=spacing // 3)   # as in its set: two of them never touch
    if in_water:
        data["in_water"] = True
    if apart_from:
        data["apart_from"] = list(apart_from)
    if headroom:
        data["headroom"] = headroom
    if around:                                                                              # houses of a town
        write("feature", around, {"type": f"mcu:{around}"})
        data["around"] = f"mcu:{around}"
    write("structure", name, data)
    if alone and found:
        set_of(name, spacing, {name: 1}, away_from)


def set_of(name, spacing, weights, away_from="villages"):
    write("structure_set", name, {"placement": {"type": "minecraft:random_spread", "salt": zlib.crc32(name.encode()) % 2 ** 31,
                                                "separation": spacing // 3, "spacing": spacing,
                                                "exclusion_zone": {"other_set": f"minecraft:{away_from}", "chunk_count": 6}},
                                  "structures": [{"structure": f"mcu:{one}", "weight": weight} for one, weight in weights.items()]})


# palladium: a rarer gold; titanium: a deeper, scarcer iron, plentiful under mountains; vibranium: next to nothing
ore("ore_palladium", "mcu:palladium_ore", "mcu:deepslate_palladium_ore", 5, 4, -64, 32, 0.2)
ore("ore_titanium", "mcu:titanium_ore", "mcu:deepslate_titanium_ore", 7, 5, -32, 64)
ore("ore_titanium_mountain", "mcu:titanium_ore", "mcu:deepslate_titanium_ore", 8, 10, 40, 200)
ore("ore_vibranium", "mcu:vibranium_ore", "mcu:vibranium_ore", 3, 1, -64, -20, 0.8)
# Uru: fallen from Nidavellir and sunk to the very bottom, a couple of blocks every third chunk
ore("ore_uru", "mcu:uru_ore", "mcu:uru_ore", 3, 1, -64, -36, 0.5, rarity=3)
# Spacing in chunks: one try per square of that size, kept if the biome is right.
structure("mjolnir_crater", 24, ["#is_badlands", "desert", "plains"], laid=True)          # New Mexico
structure("tesseract_shrine", 26, ["#is_taiga", "snowy_plains"], laid=True)               # Norway
structure("vibranium_meteorite", 15, ["#is_savanna", "#is_jungle"], laid=True)             # Wakanda
structure("sanctum", 16, ["#is_mountain", "cherry_grove", "bamboo_jungle"], laid=True)      # Himalaya
structure("morag_vault", 18, ["#is_beach", "swamp", "mangrove_swamp"], laid=True, found=False)   # another planet: it waits for its own world
structure("dark_monolith", 19, ["dark_forest", "pale_garden", "old_growth_spruce_taiga"], laid=True, found=False)   # that of the Dark Elves: the same
structure("hydra_base", 22, ["forest", "birch_forest", "old_growth_birch_forest", "windswept_hills", "windswept_forest"], laid=True, away_from="pillager_outposts")  # Sokovia
structure("benatar_wreck", 28, ["plains", "sunflower_plains", "savanna", "snowy_plains", "flower_forest"])   # wherever a jump ended badly
# The story. HYDRA's bases share one set, so that none is ever built over another; both keep clear of whatever else may stand there.
OTHERS = ["mcu:mjolnir_crater", "mcu:tesseract_shrine", "mcu:vibranium_meteorite", "mcu:sanctum", "mcu:hydra_base", "mcu:benatar_wreck",
          "minecraft:pillager_outposts", "minecraft:desert_pyramids", "minecraft:igloos", "minecraft:woodland_mansions", "minecraft:trail_ruins", "minecraft:abandoned_camp"]
OPEN = ["plains", "sunflower_plains", "meadow", "#is_savanna", "snowy_plains", "desert"]
WOODS = ["forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "#is_taiga"]
structure("shield_outpost", 14, OPEN + WOODS, apart_from=OTHERS)
structure("hydra_outpost", 0, OPEN + WOODS + ["#is_badlands"], apart_from=OTHERS + ["mcu:shield_outpost"], alone=False)
structure("hydra_laboratory", 0, OPEN + WOODS + ["#is_badlands", "swamp"], apart_from=OTHERS + ["mcu:shield_outpost"], alone=False)
structure("hydra_fortress", 0, OPEN + WOODS + ["snowy_slopes", "grove"], apart_from=OTHERS + ["mcu:shield_outpost"], alone=False)
set_of("hydra_bases", 14, {"hydra_outpost": 3, "hydra_laboratory": 2, "hydra_fortress": 2})
# Loki's. Added later: they keep clear of all the others, never the other way round, or the places known to a journal would move.
BEFORE = OTHERS + ["mcu:shield_outpost", "mcu:hydra_bases"]
structure("pegasus", 0, OPEN + WOODS + ["#is_badlands"], apart_from=BEFORE, alone=False)
structure("glass_tower", 0, OPEN + WOODS, apart_from=BEFORE, alone=False, headroom=110)
set_of("loki_places", 13, {"pegasus": 1, "glass_tower": 1})
# Ultron's, later still.
LATER = BEFORE + ["mcu:loki_places"]
structure("drone_factory", 0, OPEN + WOODS + ["#is_badlands"], apart_from=LATER, alone=False)
structure("sokovia", 0, ["plains", "sunflower_plains", "meadow", "snowy_plains", "forest", "birch_forest", "taiga", "snowy_taiga"], apart_from=LATER, alone=False, around="sokovia_house")
set_of("ultron_places", 15, {"drone_factory": 1, "sokovia": 1})
# Wakanda: one piece as wide as ten chunks, that looks for itself at the ground and at what really stands around (WakandaStructure).
tag = OUT.parent / "tags" / "worldgen" / "biome" / "has_structure" / "wakanda.json"
tag.write_text(json.dumps({"values": ["#minecraft:is_savanna"]}, indent=2) + "\n", encoding="utf-8")
write("structure", "wakanda", {"type": "mcu:wakanda", "biomes": "#mcu:has_structure/wakanda", "spawn_overrides": {"monster": {"bounding_box": "full", "spawns": []}}, "step": "surface_structures"})
write("structure_set", "wakanda", {"placement": {"type": "minecraft:random_spread", "salt": zlib.crc32(b"wakanda") % 2 ** 31, "separation": 12, "spacing": 20}, "structures": [{"structure": "mcu:wakanda", "weight": 1}]})
# The symbiotes: no other place of this mod stands in those woods.
structure("black_meteorite", 12, ["dark_forest", "pale_garden"], laid=True, away_from="woodland_mansions")
print("worldgen written to", OUT)
