"""Everything drawn for the second act of the story: Loki, the agents he holds, his daggers, and what his places keep.

His helmet is with the suits (gen_suit_models.py), his scepter in gen_scepter.py.
Usage: python tools/gen_loki.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_hero_assets import ASSETS, TEX, box, dump, six, t  # noqa: E402
from gen_hydra import body, chest, cloth, flat, item, metal, soldier, vest  # noqa: E402
from gen_placeholder_textures import CLEAR, rgba, write_png  # noqa: E402
from gen_suit_textures import noise, shade  # noqa: E402
from gen_villagers import unfold  # noqa: E402

GOLD, LEATHER, GREEN, SKIN, HAIR = "#D9A93A", "#1B1D1F", "#1F5A38", "#E3C3AC", "#15120F"
CAPE = unfold(0, 32, 10, 18, 1)
HORNS = (unfold(32, 32, 2, 4, 2), unfold(40, 32, 2, 5, 2), unfold(48, 32, 1, 5, 1))


def face(side, i, j):
    """Long and pale, green eyes, black hair down to the shoulders."""
    if side == "front":
        if j == 6 and i in (3, 4) or j == 6 and i == 5:
            return "#B98279"                       # half a smile
        if j == 5 and i in (1, 6):
            return "#C9A48E"
        if i in (0, 7):
            return HAIR
    if side in ("left", "right", "back", "top"):
        front = i if side == "left" else 7 - i
        return HAIR if side in ("back", "top") or front > 1 or j < 5 else None
    return None


def chest_of_loki(side, i, j):
    """Leather in layers, gold on the collar and in a chevron, green underneath."""
    if side == "front":
        if j == 0 and i in (0, 1, 6, 7) or j == 1 and i in (1, 6) or j == 2 and i in (2, 5) or j == 3 and i in (3, 4):
            return GOLD
        if j < 3 and 2 <= i <= 5:
            return GREEN
        if j in (5, 7) and i in (2, 5):
            return "#8C6A20"
        if i in (3, 4) and j > 3 and j != 9:
            return "#2C3A32"
    if side == "back" and j == 0:
        return GOLD
    return None


def helmet(side, i, j, x, y):
    """Gold over the skull and down the cheeks; the face stays bare."""
    if side == "bottom":
        return CLEAR
    if side == "front":
        if j < 2 or j == 2 and i in (0, 1, 3, 4, 6, 7) or i in (0, 7) and j < 7 or i in (1, 6) and j == 6:
            return shade(metal(GOLD, x, y, j), 1.15 if j == 2 else 1)
        return CLEAR
    front = i if side == "left" else 7 - i
    if side in ("left", "right") and (j < 3 or front < 2 and j < 7 or front < 4 and j < 5):
        return metal(GOLD, x, y, j)
    return metal(GOLD, x, y, j) if side == "top" or side == "back" and j < 5 else CLEAR


def loki():
    under = soldier(dict(skin=SKIN, eyes="#3FA765", hair=HAIR, face=face, suit=LEATHER, boots="#121314", gloves="#141516", sleeve="#222826", chest=chest_of_loki, hat=helmet,
                         belt="#8C6A20", buckle=GOLD, coat="#1C2A22"))

    def px(x, y):
        hit = CAPE(x, y)
        if hit:
            side, i, j = hit
            c = shade(rgba(GREEN), 0.86 + 0.1 * noise(x, y, 12) + (0.16 if i % 4 == 1 else -0.1 if i % 4 == 3 else 0))
            return rgba(GOLD) if j == 17 or side in ("back", "front") and i in (0, 9) else c
        for n, horn in enumerate(HORNS):
            hit = horn(x, y)
            if hit:
                return shade(metal(GOLD, x, y, 1), 0.9 + 0.12 * n + (-0.18 if hit[2] % 3 == 2 else 0))
        # A bracer of gold on each arm, and gold down the front of the legs.
        if 40 <= x < 56 and 26 <= y <= 27:
            return metal(GOLD, x, y, y - 26)
        if x == 5 and 22 <= y < 30:
            return rgba("#8C6A20")
        return under(x, y)
    return px


def entities():
    write_png(TEX / "entity" / "trooper" / "loki.png", 128, 64, loki())
    under = soldier(dict(skin="#C4A493", eyes="#59C9FF", hair="#3B2A20", suit="#1E2736", boots="#14161A", gloves="#14161A", chest=vest, badge="#DDE3EA"))

    def enthralled(x, y):
        # No white left in the eyes, and shadows under them.
        if 8 <= x < 16 and y == 12 and x - 8 in (1, 2, 5, 6):
            return rgba("#8FE0FF" if x - 8 in (2, 5) else "#3FB4F5")
        if 8 <= x < 16 and y == 13 and x - 8 in (1, 2, 5, 6):
            return rgba("#7C6A72")
        return under(x, y)
    write_png(TEX / "entity" / "trooper" / "enthralled_agent.png", 128, 64, enthralled)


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
    entities()
    dagger()
    loot()
    print("loki written")
