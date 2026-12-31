"""Drawn for the second act of the story: the daggers of Loki, and what his places keep.

His body is in loki_body.py, the helmet players wear with the suits (gen_suit_models.py), his scepter in gen_scepter.py, the agents he holds in shield_bodies.py.
Usage: python tools/gen_loki.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_hero_assets import ASSETS, TEX, box, dump, six, t  # noqa: E402
from gen_hydra import body, chest, flat, item  # noqa: E402
from gen_placeholder_textures import rgba, write_png  # noqa: E402
from gen_suit_textures import noise, shade  # noqa: E402

GOLD = "#D9A93A"


def dagger():
    write_png(TEX / "item" / "loki_dagger_blade.png", 16, 16, lambda x, y: shade(rgba("#C7D0D6"), (1.25 if x < 2 else 0.6 if x in (7, 8) else 0.95) + 0.06 * noise(x, y, 3)))
    write_png(TEX / "item" / "loki_dagger_gold.png", 16, 16, flat(GOLD, 2))
    write_png(TEX / "item" / "loki_dagger_grip.png", 16, 16, lambda x, y: shade(rgba("#1F5A38" if (x + y) % 4 else "#0F2E1D"), 1 + 0.1 * noise(x, y, 4)))
    blade, gold, grip = six((0, 0, 16, 16), "#blade"), six((0, 0, 16, 16), "#gold"), six((0, 0, 8, 16), "#grip")
    # Blade up. The hand is at the middle of the grip.
    parts = [box(7.2, 3, 7.2, 8.8, 7.5, 8.8, grip), box(6.8, 1.8, 6.8, 9.2, 3.1, 9.2, gold), box(7, 5, 7, 9, 5.6, 9, gold),
             box(5, 7.4, 7, 11, 8.5, 9, gold), box(4.2, 8, 7.2, 5.6, 9.8, 8.8, gold), box(10.4, 8, 7.2, 11.8, 9.8, 8.8, gold),
             box(6.4, 8.5, 7.5, 9.6, 13, 8.5, blade), box(6.8, 13, 7.55, 9.3, 16.5, 8.45, blade), box(7.3, 16.5, 7.6, 8.9, 19, 8.4, blade), box(7.8, 19, 7.7, 8.5, 20.6, 8.3, blade)]
    dump(ASSETS / "models" / "item" / "loki_dagger.json", {
        "textures": {"particle": "mcu:item/loki_dagger_gold", **{k: f"mcu:item/loki_dagger_{k}" for k in ("blade", "gold", "grip")}}, "elements": parts,
        "display": {"thirdperson_righthand": t([0, -90, 20], [0, 3.6, 1], 0.72), "thirdperson_lefthand": t([0, 90, -20], [0, 3.6, 1], 0.72),
                    "firstperson_righthand": t([0, -90, 28], [1.2, 4.6, 0.6], 0.62), "firstperson_lefthand": t([0, 90, -28], [1.2, 4.6, 0.6], 0.62),
                    "gui": t([15, -35, -45], [-1.6, -1.6, 0], 0.86), "ground": t([0, 0, 0], [0, 2, 0], 0.5), "fixed": t([0, 180, 45], [1.6, -1.6, 0], 0.86)}})


def loot():
    supplies = [item("mcu:tesseract_cell", 5, 1, 4), item("minecraft:iron_ingot", 5, 4, 10), item("minecraft:golden_carrot", 5, 2, 6), item("minecraft:redstone", 4, 4, 12),
                item("mcu:raw_titanium", 4, 2, 5), item("mcu:raw_palladium", 3, 2, 5)]
    arms, kept = [item("mcu:shield_pistol", 2), item("minecraft:spyglass", 1)], supplies + [item("minecraft:diamond", 2, 1, 3), item("minecraft:ender_pearl", 3, 1, 4)]
    chest("pegasus", [arms], kept, (4, 7))
    # The branches Stormbreaker is made with, as long as Morag cannot be reached.
    chest("pegasus_vault", [arms, [{**item("mcu:groot_branch"), "modifier": {"type": "minecraft:set_count", "count": 2}}]], kept, (4, 7))
    chest("glass_tower", [[item("minecraft:golden_apple", 1, 1, 3)]], supplies + [item("minecraft:diamond", 4, 2, 4), item("minecraft:gold_ingot", 5, 4, 12), item("minecraft:emerald", 4, 2, 8),
          item("mcu:raw_vibranium", 2, 1, 3)], (5, 8))
    # The helmet and the daggers are what the mission gives: nobody misses them because a friend struck last.
    body("loki", [item("mcu:loki_scepter"), item("minecraft:gold_ingot", 1, 6, 14), item("minecraft:diamond", 1, 3, 6)])


if __name__ == "__main__":
    dagger()
    loot()
    print("loki written")
