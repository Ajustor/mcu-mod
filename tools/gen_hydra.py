"""Everything drawn for the first act of the story: HYDRA's soldiers and their guns, the Red Skull, S.H.I.E.L.D., Nick Fury, the transmitter.

Entity textures are 128 x 64: the body of a player on the left (one arm and one leg, mirrored), the parts of TrooperRenderer on the right.
Usage: python tools/gen_hydra.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_hero_assets import ASSETS, TEX, box, dump, six, t  # noqa: E402
from gen_phase2_assets import DATA  # noqa: E402
from gen_placeholder_textures import CLEAR, rgba, write_png  # noqa: E402
from gen_suit_textures import noise, shade  # noqa: E402
from gen_villagers import unfold  # noqa: E402

HEAD, HAT, BODY = unfold(0, 0, 8, 8, 8), unfold(32, 0, 8, 8, 8), unfold(16, 16, 8, 12, 4)
ARM, LEG = unfold(40, 16, 4, 12, 4), unfold(0, 16, 4, 12, 4)
COAT, CAP, VISOR = unfold(64, 0, 8, 10, 4), unfold(64, 16, 9, 3, 9), unfold(64, 28, 8, 1, 3)
PACK, TANK, PAD = unfold(64, 34, 6, 8, 3), unfold(64, 48, 2, 7, 2), unfold(92, 34, 5, 4, 5)
GLOW, RED, STEEL = "#7FD4FF", "#B3202A", "#5A6068"


def cloth(colour, x, y, seed, fold=3):
    return shade(rgba(colour), 0.94 + 0.09 * noise(x, y, seed) + (0.07 if x % fold == 0 else 0))


def metal(colour, x, y, j):
    c = shade(rgba(colour), 0.94 + 0.1 * noise(x, y, 5))
    return shade(c, 1.25) if j == 0 else shade(c, 0.72) if j % 4 == 3 else c


def soldier(look):
    """look: skin, eyes, hair, face(i, j) for what is special, suit, trim, boots, gloves, chest(face, i, j), hat(face, i, j)."""
    def px(x, y):
        hit = HEAD(x, y)
        if hit:
            face, i, j = hit
            special = look["face"](face, i, j) if "face" in look else None
            if special:
                return shade(rgba(special), 0.97 + 0.05 * noise(x, y, 4))
            skin, hair = look["skin"], look.get("hair")
            if face == "front":
                if j == 4 and i in (1, 2, 5, 6):
                    return rgba("#EFEFEA") if i in (1, 6) else rgba(look["eyes"])
                if j == 3 and i in (1, 2, 5, 6):
                    return shade(rgba(hair or skin), 0.72)
                if hair and (j < 2 or j == 2 and i in (0, 7)):
                    return cloth(hair, x, y, 2)
                if j == 6 and i in (3, 4):
                    return shade(rgba(skin), 0.68)
                if j == 5 and i in (3, 4):
                    return shade(rgba(skin), 0.86)
            elif hair and (face in ("back", "top") and j < 6 or face == "right" and i < 4 and j < 4 or face == "left" and i > 3 and j < 4):
                return cloth(hair, x, y, 2)
            return shade(rgba(skin), (0.8 if face == "bottom" else 0.97) + 0.05 * noise(x, y, 4))
        hit = HAT(x, y)
        if hit:
            return look["hat"](*hit, x, y) if "hat" in look else CLEAR
        hit = BODY(x, y)
        if hit:
            face, i, j = hit
            special = look["chest"](face, i, j) if "chest" in look else None
            if special:
                return cloth(special, x, y, 6, 99)
            if j == 9:
                return rgba(look.get("buckle", "#C9CED4")) if face == "front" and i in (3, 4) else cloth(look.get("belt", "#1A1A1C"), x, y, 6)
            return cloth(look["suit"], x, y, 6)
        hit = ARM(x, y)
        if hit:
            face, i, j = hit
            if j >= 8 or face == "bottom":
                return shade(cloth(look["gloves"], x, y, 7), 1.2 if j == 8 else 1)
            if look.get("badge") and face == "right" and 2 <= j <= 4:
                return rgba(look["badge"] if (i, j) != (1, 3) else "#101114")
            return cloth(look.get("sleeve", look["suit"]), x, y, 7)
        hit = LEG(x, y)
        if hit:
            face, i, j = hit
            return shade(cloth(look["boots"], x, y, 9), 1.25 if j == 6 else 1) if j >= 6 else cloth(look.get("trousers", look["suit"]), x, y, 8)
        hit = COAT(x, y)
        if hit:
            face, i, j = hit
            if face == "front" and i in (3, 4):
                return CLEAR if j > 0 else shade(rgba(look["suit"]), 0.6)
            return shade(cloth(look.get("coat", look["suit"]), x, y, 10), 1.15 if j == 9 else 1)
        hit = CAP(x, y)
        if hit:
            face, i, j = hit
            if face == "front" and i in (4,) and j in (0, 1):
                return rgba("#D8DCE0")
            return rgba(RED) if j == 2 and face not in ("top", "bottom") else cloth(look.get("cap", look["suit"]), x, y, 11)
        if VISOR(x, y):
            return shade(rgba("#17181B"), 1 + 0.3 * noise(x, y, 3))
        hit = PACK(x, y)
        if hit:
            face, i, j = hit
            return rgba(GLOW) if face == "back" and i in (2, 3) and 1 <= j <= 6 else metal(STEEL, x, y, j)
        hit = TANK(x, y)
        if hit:
            return rgba(GLOW if 1 <= hit[2] <= 5 and hit[0] not in ("top", "bottom") else "#3A3F46")
        hit = PAD(x, y)
        if hit:
            return rgba(RED) if hit[0] in ("left", "right") and hit[1] == 2 and hit[2] in (1, 2) else metal(look.get("plate", STEEL), x, y, hit[2])
        return CLEAR
    return px


def helmet(colour, goggles):
    """A steel helmet and a mask, slits of light for the eyes."""
    def hat(face, i, j, x, y):
        if face == "bottom":
            return CLEAR
        if face == "front" and j == 4 and i in (1, 2, 5, 6):
            return rgba(goggles)
        if face == "front" and j in (3, 5) and 1 <= i <= 6:
            return rgba("#121316")
        if j > 5 and face == "front":
            return rgba("#2B2E33") if i % 2 else rgba("#1D1F23")
        if j > 5:
            return CLEAR
        if face == "front" and i in (3, 4) and j == 1:
            return rgba(RED)
        return metal(colour, x, y, j)
    return hat


def harness(face, i, j):
    """Straps over the chest, the red mark in the middle."""
    if face == "front":
        if (i, j) in ((3, 3), (4, 3), (3, 4), (4, 4)):
            return RED
        if i in (1, 6) and j < 9:
            return "#3E434A"
    return "#3E434A" if face == "back" and i in (1, 6) and j < 9 else None


def armour(face, i, j):
    if face in ("front", "back") and j < 8:
        if face == "front" and abs(i - 3.5) + abs(j - 3.5) < 2.1:
            return RED if abs(i - 3.5) + abs(j - 3.5) > 1.1 else GLOW
        return "#666D76" if j % 4 != 3 else "#3C4148"
    return None


def tunic(face, i, j):
    if face != "front":
        return None
    if i == 3 + (j < 2) and j < 9:
        return "#C9CED4" if j % 2 else None
    return RED if j < 2 and i in (2, 5) else "#D8B65A" if (i, j) in ((6, 3), (6, 4)) else None


def skull(face, i, j):
    """Red skin drawn over bone: sunken eyes, no nose, the teeth almost showing."""
    red, dark, deep = "#B8232B", "#7E141B", "#2A070A"
    if face == "front":
        if j in (3, 4) and i in (1, 2, 5, 6):
            return "#F3E6C8" if j == 4 and i in (2, 5) else deep
        if j == 5 and i in (3, 4):
            return deep
        if j == 5 and i in (0, 7) or j == 6 and i in (1, 6):
            return dark
        if j == 7 and 2 <= i <= 5:
            return "#D98A86" if i % 2 else dark
        return "#C93A40" if j == 2 and 1 <= i <= 6 else red
    if face in ("left", "right") and j in (5, 6) and 2 <= i <= 5:
        return dark
    return red


def lapels(face, i, j):
    if face == "front":
        if (i, j) in ((3, 9), (4, 9)):
            return "#C9CED4"
        if i in (3, 4):
            return "#3A3D44" if j % 3 else "#8B9098"
        if (i, j) in ((1, 2), (6, 2)):
            return RED
    return None


def fury(face, i, j):
    skin, beard = "#6B4530", "#2B2725"
    if face == "front":
        if j == 4 and i in (5, 6) or j == 3 and i in (4, 5, 6, 7) or j == 5 and i in (5, 6):
            return "#0F0F11"                       # the patch, on his left eye
        if j == 2 and i in (3, 4) or j == 1 and i == 2:
            return "#0F0F11"                       # its strap
        if j == 6 and i in (2, 5) or j == 7 and 2 <= i <= 5 or j == 5 and i in (2, 5):
            return beard
    if face == "right" and j == 0 or face == "left" and j == 4 or face == "back" and j == 3:
        return "#0F0F11"
    return skin if not (face == "front" and j in (3, 4, 5, 6)) else None


def roll_neck(face, i, j):
    return ("#25272C" if j > 1 else "#30333A") if face == "front" and 2 <= i <= 5 and j != 9 else None


def vest(face, i, j):
    if face in ("front", "back") and 1 <= i <= 6 and j < 8:
        if face == "front" and (i, j) in ((5, 2), (6, 2), (5, 3)):
            return "#E6EAEE"
        return "#2A3140" if j % 4 != 3 else "#1D222D"
    return None


def entities():
    looks = {
        "hydra_rifleman": dict(skin="#C99B7C", eyes="#3B4A56", suit="#26292E", boots="#17181B", gloves="#1B1C20", chest=harness, badge=RED, hat=helmet("#3B4047", GLOW)),
        "hydra_heavy": dict(skin="#B98C70", eyes="#3B4A56", suit="#2B2E33", boots="#3C4148", gloves="#3C4148", chest=armour, badge=RED, hat=helmet("#666D76", "#FF6A4A"), plate="#666D76"),
        "hydra_officer": dict(skin="#D8AE8E", eyes="#6E8CA0", hair="#B99A5E", suit="#3A3F38", boots="#141416", gloves="#141416", chest=tunic, badge=RED, coat="#2C302B", cap="#2C302B"),
        "red_skull": dict(skin="#B8232B", eyes="#F3E6C8", face=skull, suit="#17181C", boots="#0F1012", gloves="#101114", chest=lapels, coat="#141519", badge=RED),
        "shield_agent": dict(skin="#D2A283", eyes="#4A3524", hair="#3B2A20", suit="#1E2736", boots="#14161A", gloves="#14161A", chest=vest, badge="#DDE3EA"),
        "nick_fury": dict(skin="#6B4530", eyes="#2A1A10", face=fury, suit="#1A1A1D", boots="#101012", gloves="#17171A", chest=roll_neck, coat="#1A1A1D"),
    }
    for name, look in looks.items():
        write_png(TEX / "entity" / "trooper" / f"{name}.png", 128, 64, soldier(look))


# ------------------------------------------------------------------------------------------------ guns
def flat(colour, seed=0, rim=True):
    def px(x, y):
        c = shade(rgba(colour), 0.95 + 0.08 * noise(x, y, seed))
        if rim and (y == 0 or x == 0):
            return shade(c, 1.3)
        return shade(c, 0.72) if rim and (y == 15 or x == 15) else shade(c, 0.85) if y % 5 == 4 else c
    return px


def gun_textures():
    write_png(TEX / "item" / "gun_steel.png", 16, 16, flat("#4B5159", 1))
    write_png(TEX / "item" / "gun_dark.png", 16, 16, flat("#23262B", 2))
    write_png(TEX / "item" / "gun_grip.png", 16, 16, flat("#4A3324", 3))
    write_png(TEX / "item" / "gun_silver.png", 16, 16, flat("#A9B0B8", 4))
    write_png(TEX / "item" / "gun_glow.png", 16, 16, lambda x, y: shade(rgba(GLOW), 1.15 if 4 < y < 11 else 0.95))


def model(boxes, scale, hold):
    """Barrel towards the north. boxes: (x1, y1, z1, x2, y2, z2, texture)."""
    elements = []
    for *b, tex in boxes:
        e = box(*b, six((0, 0, 16, 16), f"#{tex}"))
        if tex == "glow":
            e["light_emission"] = 15
        elements.append(e)
    x, y, z = hold
    return {"textures": {"particle": "mcu:item/gun_steel", **{k: f"mcu:item/gun_{k}" for k in ("steel", "dark", "grip", "silver", "glow")}},
            "elements": elements,
            "display": {"thirdperson_righthand": t([0, 0, 0], [x, y, z], scale), "thirdperson_lefthand": t([0, 0, 0], [x, y, z], scale),
                        "firstperson_righthand": t([0, 0, 0], [x + 1, y + 2, z], scale), "firstperson_lefthand": t([0, 0, 0], [x + 1, y + 2, z], scale),
                        "gui": t([20, 130, 0], [0, 0, 0], scale * 0.95 if len(boxes) > 7 else scale * 1.3), "ground": t([0, 0, 0], [0, 2, 0], scale * 0.6),
                        "fixed": t([0, 90, 0], [0, 0, 0], scale)}}


def guns():
    # A grip at z 9..11, where the hand is.
    pistol = [(7, 4, 9, 9, 8, 11, "grip"), (6.75, 8, 4, 9.25, 10, 11.5, "steel"), (7.25, 8.25, 1, 8.75, 9.75, 4, "dark"), (7.25, 10, 6, 8.75, 11, 9, "glow"), (7.5, 6.5, 7, 8.5, 7, 9, "dark")]
    skull_gun = [(7, 3.5, 9, 9, 8, 11.5, "grip"), (6.5, 8, 4, 9.5, 11, 12, "silver"), (7, 8.5, -1, 9, 10.5, 4, "dark"), (6.4, 9, 5, 9.6, 10, 9, "glow"), (7, 11, 7, 9, 12, 11, "silver"),
                 (6.75, 8.25, -1.5, 9.25, 10.75, -0.5, "silver"), (7.5, 6.5, 7, 8.5, 7, 9, "dark")]
    shield = [(7, 4, 9, 9, 8, 11, "dark"), (6.9, 8, 3, 9.1, 10, 11.5, "dark"), (7.4, 8.4, 2, 8.6, 9.6, 3, "steel"), (7.5, 10, 10, 8.5, 10.5, 11, "steel"), (7.5, 6.5, 7, 8.5, 7, 9, "dark")]
    rifle = [(7, 4, 9, 9, 8, 11, "grip"), (6.75, 7.5, 2, 9.25, 10.5, 12, "steel"), (7, 6, 12, 9, 10, 19, "grip"), (7.25, 8, -8, 8.75, 9.5, 2, "dark"), (6.5, 8.25, 3, 9.5, 9.75, 8, "glow"),
             (7, 5.5, -1, 9, 8, 2, "steel"), (7.5, 10.5, 4, 8.5, 12, 9, "dark"), (6.9, 7.6, -9, 9.1, 9.9, -7, "steel")]
    cannon = [(7, 3, 9, 9, 7, 11, "grip"), (5, 7, 0, 11, 12, 14, "steel"), (5.5, 7.5, -9, 10.5, 11.5, 0, "dark"), (4.8, 8.5, 2, 11.2, 10.5, 11, "glow"), (4.9, 6.9, -11, 11.1, 12.1, -8, "steel"),
              (6, 8, -11.2, 10, 11, -10.9, "glow"), (6, 7, 14, 10, 11, 18, "dark"), (7, 4, -4, 9, 7.5, -2, "grip"), (6, 12, 3, 10, 13.5, 9, "dark")]
    for name, boxes, scale, hold in (("hydra_pistol", pistol, 0.62, (0, 2.2, 1)), ("red_skull_pistol", skull_gun, 0.66, (0, 2.2, 1)), ("shield_pistol", shield, 0.6, (0, 2.2, 1)),
                                     ("hydra_rifle", rifle, 0.72, (0, 2.6, 1)), ("hydra_cannon", cannon, 0.78, (0, 2.8, 1))):
        dump(ASSETS / "models" / "item" / f"{name}.json", model(boxes, scale, hold))


def icons():
    def cell(x, y):
        dx, dy = abs(x - 7.5), abs(y - 7.5)
        if dx > 3 or dy > 6.5:
            return CLEAR
        if dy > 4.5:
            return rgba("#C2C8CF" if dx < 2.6 and dy < 6 else "#6A7078")
        return rgba("#3F5D78") if dx > 2.4 else rgba("#EAF8FF") if dx < 1 and noise(x, y, 3) > -0.3 else rgba(GLOW)

    def pager(x, y):
        if not (3 <= x <= 12 and 2 <= y <= 13) or x in (3, 12) and y in (2, 13):
            return rgba("#5A6068") if x == 11 and y < 2 else CLEAR
        if x in (3, 12) or y in (2, 13):
            return rgba("#4A4F57")
        if 4 <= y <= 7 and 4 < x < 11:
            return rgba("#A8E07A") if y in (5, 6) and x in (6, 7, 9) else rgba("#35502B")
        return rgba("#C23A35") if y in (10, 11) and x in (5, 6) else rgba("#D8DDE2") if y in (10, 11) and x in (9, 10) else rgba("#24272C")
    write_png(TEX / "item" / "tesseract_cell.png", 16, 16, cell)
    write_png(TEX / "item" / "fury_pager.png", 16, 16, pager)


# ------------------------------------------------------------------------------------------------ the transmitter
def transmitter():
    def screen(colour):
        def px(x, y):
            if x in (0, 15) or y in (0, 15):
                return rgba("#2A2D32")
            if colour is None:
                return shade(rgba("#14181C"), 1 + 0.2 * noise(x, y, 1))
            wave = 7.5 + 3.5 * __import__("math").sin(x * 0.9) * (1 if x % 5 else 0.3)
            return rgba(colour) if abs(y - wave) < 1 else shade(rgba(colour), 0.16 + (0.08 if x % 4 == 0 or y % 4 == 0 else 0))
        return px

    def panel(x, y):
        if x in (0, 15) or y in (0, 15):
            return rgba("#6A7078")
        if y in (4, 5) and x % 3 == 1:
            return rgba("#D8B65A" if x < 8 else "#C23A35")
        if 8 <= y <= 12 and x % 2 == 0:
            return rgba("#23262B")
        return shade(rgba("#474D55"), 1 + 0.06 * noise(x, y, 2))
    write_png(TEX / "block" / "transmitter_panel.png", 16, 16, panel)
    write_png(TEX / "block" / "transmitter_steel.png", 16, 16, flat("#4B5159", 1))
    for name, colour in (("shield", "#9FD0FF"), ("hydra", "#FF6A55"), ("off", None)):
        write_png(TEX / "block" / f"transmitter_{name}.png", 16, 16, screen(colour))
        glow = {} if colour is None else {"light_emission": 12}
        dump(ASSETS / "models" / "block" / f"transmitter_{name}.json", {
            "textures": {"particle": "mcu:block/transmitter_panel", "panel": "mcu:block/transmitter_panel", "screen": f"mcu:block/transmitter_{name}", "steel": "mcu:block/transmitter_steel"},
            "elements": [box(1, 0, 1, 15, 9, 15, six((0, 0, 16, 16), "#panel")), box(0.5, 9, 0.5, 15.5, 10, 15.5, six((0, 0, 16, 16), "#steel")),
                         box(2, 10, 4, 14, 16, 12, {**six((0, 0, 16, 16), "#steel")}),
                         {**box(3, 10.8, 3.9, 13, 15.4, 12.1, {f: ((0, 0, 16, 16), "#screen") for f in ("north", "south")}), **glow},
                         box(12.5, 16, 7.5, 13.5, 25, 8.5, six((0, 0, 2, 16), "#steel")), box(11.5, 22, 7.6, 14.5, 22.8, 8.4, six((0, 0, 16, 2), "#steel"))]})


# ------------------------------------------------------------------------------------------------ what they leave
def loot():
    def item(name, weight=1, low=None, high=None, damaged=False):
        e = {"type": "minecraft:item", "name": name, "weight": weight}
        if low is not None:
            e["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}
        if damaged:
            e["modifier"] = {"type": "minecraft:set_damage", "damage": {"type": "minecraft:uniform", "min": 0.15, "max": 0.6}}
        return e

    def chest(name, treasures, filler, rolls):
        dump(DATA / "loot_table" / "chests" / f"{name}.json", {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": entries} for entries in treasures]
             + [{"rolls": {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]}, "entries": filler}]})

    def body(name, always, gun=None, chance=0.0):
        pools = [{"rolls": 1, "entries": [e]} for e in always]
        if gun:
            pools.append({"rolls": 1, "entries": [item(gun, damaged=True)], "condition": {"type": "minecraft:all_of", "terms": [
                {"type": "minecraft:killed_by_player"}, {"type": "minecraft:random_chance", "chance": chance}]}})
        dump(DATA / "loot_table" / "entities" / f"{name}.json", {"type": "minecraft:entity", "pools": pools})

    ammunition = [item("mcu:tesseract_cell", 5, 1, 3), item("minecraft:iron_ingot", 6, 3, 8), item("minecraft:bread", 5, 2, 5), item("minecraft:redstone", 4, 4, 10),
                  item("minecraft:gunpowder", 3, 2, 6), item("mcu:raw_titanium", 3, 1, 4)]
    chest("shield_outpost", [[item("mcu:shield_pistol")]], [item("minecraft:bread", 6, 2, 6), item("minecraft:iron_ingot", 5, 2, 6), item("minecraft:torch", 4, 4, 12),
          item("minecraft:map", 2), item("minecraft:golden_carrot", 3, 1, 4)], (3, 5))
    chest("hydra_outpost", [[item("mcu:hydra_pistol", 2), item("mcu:hydra_rifle", 1)]], ammunition, (3, 6))
    chest("hydra_laboratory", [[item("mcu:tesseract_cell", 1, 2, 4)]], ammunition + [item("minecraft:diamond", 2, 1, 2), item("mcu:raw_palladium", 4, 2, 5), item("minecraft:glowstone_dust", 4, 4, 10)], (4, 7))
    chest("hydra_fortress", [[item("mcu:hydra_cannon"), item("mcu:hydra_rifle", 2)]], ammunition + [item("minecraft:diamond", 3, 1, 3), item("minecraft:golden_apple", 2, 1, 2),
          item("mcu:raw_vibranium", 1, 1, 2)], (5, 8))
    body("hydra_rifleman", [item("mcu:tesseract_cell", 1, 0, 1), item("minecraft:iron_nugget", 1, 0, 4)], "mcu:hydra_rifle", 0.08)
    body("hydra_heavy", [item("mcu:tesseract_cell", 1, 1, 2), item("minecraft:iron_ingot", 1, 0, 3)], "mcu:hydra_cannon", 0.15)
    body("hydra_officer", [item("mcu:tesseract_cell", 1, 0, 2), item("minecraft:emerald", 1, 0, 2)], "mcu:hydra_pistol", 0.25)
    body("red_skull", [item("mcu:red_skull_pistol"), item("mcu:tesseract"), item("mcu:tesseract_cell", 1, 4, 8), item("minecraft:diamond", 1, 3, 6)])


if __name__ == "__main__":
    entities()
    gun_textures()
    guns()
    icons()
    transmitter()
    loot()
    print("hydra written")
