"""World generation data of the mod: where ores and structures appear (data/mcu/worldgen).

Ore targets copy the vanilla 26.3 convention: stone and deepslate variants, tuff decided by height.
Usage: python tools/gen_worldgen.py
"""
import json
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


def structure(name, chance):
    write("feature", name, {"type": f"mcu:{name}"})
    write("placed_feature", name, {"feature": f"mcu:{name}", "placement": [
        {"type": "minecraft:rarity_filter", "chance": chance}, {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}, {"type": "minecraft:biome"}]})


# palladium: a rarer gold; titanium: a deeper, scarcer iron, plentiful under mountains; vibranium: next to nothing
ore("ore_palladium", "mcu:palladium_ore", "mcu:deepslate_palladium_ore", 5, 4, -64, 32, 0.2)
ore("ore_titanium", "mcu:titanium_ore", "mcu:deepslate_titanium_ore", 7, 5, -32, 64)
ore("ore_titanium_mountain", "mcu:titanium_ore", "mcu:deepslate_titanium_ore", 8, 10, 40, 200)
ore("ore_vibranium", "mcu:vibranium_ore", "mcu:vibranium_ore", 3, 1, -64, -20, 0.8)
structure("mjolnir_crater", 600)
structure("tesseract_shrine", 700)
structure("vibranium_meteorite", 220)
structure("sanctum", 260)
structure("morag_vault", 320)
structure("dark_monolith", 380)
print("worldgen written to", OUT)
