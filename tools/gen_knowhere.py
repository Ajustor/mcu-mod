"""Knowhere: the bones of the dead god, the metal of the city, the board of bounties and the world itself.

Usage: python tools/gen_knowhere.py
"""
import math

from gen_asgard_world import cube, person
from gen_hero_assets import ASSETS, TEX, dump
from gen_hydra import model
from gen_nidavellir import part
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade
from gen_villagers import DATA, stack, unfold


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


# ------------------------------------------------------------------------------------------------ those who live there
# What grows on a face, or is worn on it: (u, v, w, h, d) of its boxes in the picture, see FolkRenderer.
PARTS = {"horns": [(64, 0, 2, 5, 2), (64, 8, 1, 5, 1)], "antennae": [(72, 0, 1, 6, 1), (72, 8, 2, 2, 2)], "ears": [(80, 0, 1, 7, 3)], "crest": [(88, 0, 1, 6, 8)],
         "tentacles": [(108, 0, 2, 4, 2), (116, 0, 1, 4, 1)], "cap": [(64, 16, 12, 3, 12), (28, 48, 8, 3, 8)], "snout": [(112, 16, 4, 3, 2)],
         "goggles": [(64, 50, 9, 2, 1), (64, 54, 9, 1, 8)], "coat": [(64, 32, 8, 9, 4)], "pack": [(92, 32, 6, 8, 3)],
         "leaves": [(100, 46, 5, 7, 1), (100, 55, 3, 5, 1), (114, 46, 3, 3, 3)]}

#   name: (skin, marks on it, clothes, second colour, apron, eyes, what has a colour of its own)
FOLK = {
    "mechanic": ("#7C9A5C", "#5C7844", "#8A5A2C", "#C98A3C", "#3E3A36", "#F0C040", {"pack": "#6B5138"}),
    "gunsmith": ("#A8442F", "#7E2C20", "#2E3036", "#8A8F98", "#4A3A2C", "#FFD24A", {"horns": "#D8C8A4"}),
    "victualler": ("#DCCBAE", "#B89F7C", "#3F6B52", "#E0C070", "#D8D0BE", "#4A3A6A", {"cap": "#8A3E6E"}),
    "antiquary": ("#6A90CC", "#4A6CA8", "#4A2340", "#D8B25A", None, "#F4F0D0", {"coat": "#4A2340", "antennae": "#8FB4E4"}),
    "barkeep": ("#8660A8", "#664488", "#5A3A2A", "#C0A070", "#C8BCA4", "#9AF0C0", {}),
    "drifter_0": ("#D8803C", "#A85A22", "#39485C", "#7E96B0", None, "#2A2A30", {"crest": "#E8C04A"}),
    "drifter_1": ("#4E9A94", "#347670", "#6A5140", "#A88860", None, "#F8E070", {"coat": "#6A5140"}),
    "drifter_2": ("#D88CA8", "#B0607E", "#3A3450", "#9C84D0", None, "#3060C0", {}),
    "drifter_3": ("#8C8F98", "#686B74", "#5E2F2A", "#B8683C", None, "#FF8040", {"horns": "#4A4642", "pack": "#4E5A48"}),
    "drifter_4": ("#9CB860", "#748E40", "#5A4A70", "#C8A0E0", None, "#302818", {"cap": "#C8702C"}),
    "drifter_5": ("#5A78B8", "#3E5890", "#3C4A3C", "#90A878", None, "#F0A0F0", {"coat": "#3C4A3C"}),
    "outlaw_0": ("#5C4A58", "#3E303C", "#1E1E24", "#8E2A24", None, "#FF3A2A", {"horns": "#1A181C", "coat": "#1E1E24"}),
    "outlaw_1": ("#C8B04A", "#8E7A28", "#3A2A22", "#9A5A2A", None, "#201810", {"crest": "#B03428", "pack": "#3E3630"}),
    "outlaw_2": ("#4C7A5E", "#305642", "#2C2434", "#7A4AA0", None, "#FFE060", {"coat": "#2C2434"}),
    "crew_pilot": ("#3FA7B8", "#24748A", "#7A2E3A", "#E6B450", None, "#FFF2C0", {"crest": "#F0683C", "coat": "#7A2E3A"}),
    "crew_mechanic": ("#D9A066", "#A8703C", "#3A5A78", "#F0A030", "#4A4038", "#40F0D0", {"pack": "#B8862C"}),
    "crew_bruiser": ("#8A93A6", "#5C6478", "#3A2C28", "#C04A2C", None, "#FFC23A", {"horns": "#E8DCC0"}),
    "crew_healer": ("#8FAF6A", "#5F7F44", "#4E3A5C", "#E8C8F0", None, "#F8F0FF", {"leaves": "#5FA04A", "coat": "#4E3A5C"}),
}


def folk():
    for index, (name, (skin, marks, clothes, second, apron, eyes, own)) in enumerate(FOLK.items()):
        body = person(skin, skin, clothes, second, "#000000", eyes=eyes, apron=apron)
        boxes = [(part, unfold(*one)) for part, all_ in PARTS.items() for one in all_]

        def px(x, y):
            for part, at in boxes:
                hit = at(x, y)
                if not hit:
                    continue
                face, i, j = hit
                if part == "goggles":
                    if y < 53:
                        return rgba("#FFB84A") if face == "front" and i not in (0, 4, 8) else rgba("#3A3632")
                    return rgba("#5A4030")
                colour = own.get(part, marks if part in ("snout", "crest") else skin)
                c = shade(rgba(colour), 0.86 + 0.2 * noise(x, y, 100 + index))
                if part == "cap" and noise(x // 2, y // 2, 120 + index) > 0.72:
                    return shade(rgba("#F0E4C8"), 0.95)            # spots
                if part == "antennae" and y >= 8:
                    return rgba("#FFF0B0")
                if part == "snout" and face == "front" and j == 1 and i in (0, 3):
                    return rgba("#1A1214")
                if part == "crest" and i % 2:
                    return shade(c, 0.75)
                if part == "leaves":
                    if x >= 114:
                        return shade(rgba("#F08AC0"), 0.9 + 0.2 * noise(x, y, 160))
                    return shade(c, 1.25 if i == (2 if y < 55 else 1) and face in ("front", "back") else 0.9)
                if part == "horns" and j % 2:
                    return shade(c, 0.82)
                if part == "coat" and j == 8:
                    return rgba(second)
                if part == "pack" and (j in (0, 4) or i in (0, 5) and face == "front"):
                    return shade(c, 0.6)
                return c
            c = body(x, y)
            # Spots and stripes on the skin of the head, never over the eyes.
            if y < 16 and x < 32 and c[3] and not (y == 12 and 8 <= x < 16) and noise(x // 2 + 5 * index, y // 2, 140 + index) > 0.74:
                return shade(rgba(marks), 1.0)
            return c
        write_png(TEX / "entity" / "knowhere" / f"{name}.png", 128, 64, px)


# ------------------------------------------------------------------------------------------------ goods
def drawn(name, rows, tones):
    """One letter a pixel, 16 by 16."""
    rows = [row.ljust(16, ".") for row in rows.strip("\n").split("\n")]
    write_png(TEX / "item" / f"{name}.png", 16, 16, lambda x, y: rgba(tones[rows[y][x]]) if y < len(rows) and rows[y][x] != "." else (0, 0, 0, 0))


def items():
    metal = {"#": "#1E2026", "d": "#4A4F59", "m": "#7C838F", "l": "#B8C0CC", "o": "#E07A2C", "y": "#FFC65A", "b": "#58C8F0", "w": "#E8FAFF"}
    drawn("units", """
................
................
.....######.....
...##yyyyyy##...
..#yylllllloo#..
.#yyl#bbbb#loo#.
.#yl#bwwbbb#lo#.
.#yl#bwbbbb#lo#.
.#yl#bbbbbb#lo#.
.#yol#bbbb#loo#.
..#oollllllo o#.
...##oooooo##...
.#yy######ooo#..
..##yyyyyoo##...
....#######.....
""".replace("o o", "ooo"), metal)
    drawn("ship_plating", """
................
..###########...
.#lllllllllmm#..
.#l#mmmmmmm#m#..
.#lmmmmmmmmmd#..
.#lmoooooommd#..
.#lmoyyyyommd#..
.#lmoooooommd##.
.#lmmmmmmmmmd#d#
.#l#mmmmmmm#d#d#
.#mmmddddddddd#.
..############..
..#dddddddddd#..
...##########...
""", metal)
    drawn("ship_engine", """
................
.....######.....
....#llmmmd#....
...#lmmmmmdd#...
..#oooooooooo#..
..#lmm#bb#mdd#..
..#lm#bwwb#dd#..
..#lm#bwwb#dd#..
..#lmm#bb#mdd#..
..#oooooooooo#..
...#mmmddddd#...
..#mm######dd#..
..#m#bwwwwb#d#..
...##bwwwwb##...
.....#bwwb#.....
......#bb#......
""", metal)
    drawn("ship_hold", """
................
..############..
.#llllllllllmm#.
.#lmmmmmmmmmmd#.
.#ooooo##ooooo#.
.#lmmm#yy#mmmd#.
.#lmmm#yy#mmmd#.
.#lmmmm##mmmmd#.
.#lmdmmmmmmdmd#.
.#lmdmmmmmmdmd#.
.#ooooooooooood#
.#lmdmmmmmmdmd#.
.#mmddddddddddd#
..############..
""".replace("ood#\n", "oo#.\n").replace("ddddd#\n", "ddd#.\n"), metal)
    food = {"#": "#2A1810", "s": "#C89858", "m": "#8E4A2C", "l": "#C4723E", "g": "#6E9A3C", "r": "#C23A2E", "c": "#6A5A8A", "v": "#B47CF0", "p": "#F0B8FF", "h": "#E8E0F0", "w": "#9AA4B4"}
    drawn("orloni_skewer", """
..............#.
.............#s#
............#s#.
.........##.s#..
........#ll#....
.......#lmml#...
......#g#mm#....
.....#gg##......
....##r#........
...#ll##........
..#lmml#........
..#mmm#.........
..###s..........
.#s#............
#s#.............
.#..............
""", food)
    drawn("nebula_brew", """
................
...#########....
..#hhhhhhhhh#...
..#phhphhhph#...
..#wvvvvvvvw###.
..#wvpvvvvvw#w#.
..#wvvvvpvvw#.#.
..#wvvvvvvvw#.#.
..#wccvvvccw#.#.
..#wcccvcccw#w#.
..#wccccccc w##.
..#wccpccccw#...
..#wcccccccw#...
..#wwwwwwwww#...
...#########....
""".replace("c w", "ccw"), food)
    drawn("cassette_player", """
................
.##............#
.#f#..........#f
.#ff##########ff
..#f#bbbbbbbb#f#
....#baaaaaab#..
....#balwwlab#..
....#ba#ww#ab#..
....#balwwlab#..
....#baaaaaab#..
....#bccccccb#..
....#boobbbbb#..
....#byybllbb#..
....#bbbbbbbb#..
....##########..
................
""", {"#": "#141A2A", "f": "#E8742C", "b": "#3A62B4", "a": "#C8D0DC", "l": "#8A94A4", "w": "#F4F0E4", "c": "#27468A", "o": "#E8742C", "y": "#FFC65A"})
    blaster = [(7, 3.8, 9, 9, 8, 11, "grip"), (6, 8, 3, 10, 11.5, 11.5, "silver"), (6.2, 8.1, -2, 7.7, 9.4, 3, "dark"), (8.3, 8.1, -2, 9.8, 9.4, 3, "dark"),
               (6.2, 10, -2, 7.7, 11.3, 3, "dark"), (8.3, 10, -2, 9.8, 11.3, 3, "dark"), (5.8, 9.2, 4, 10.2, 10.2, 9, "glow"), (5.8, 7.8, -1, 10, 11.6, 0, "steel"), (7.5, 6.5, 7, 8.5, 7, 9, "dark")]
    dump(ASSETS / "models" / "item" / "quad_blaster.json", model(blaster, 0.66, [0, 0, 0], [1, 4.2, 1]))


UNIT = "mcu:units"
#   what is sold: (units, thing, how many, how often a day)
SELLS = {
    "mechanic": [(60, "mcu:ship_plating", 1, 2), (90, "mcu:ship_engine", 1, 2), (45, "mcu:ship_hold", 1, 2), (10, "mcu:advanced_circuit", 1, 8), (3, "mcu:salvaged_plate", 16, 12), (3, "mcu:dock_plate", 16, 12)],
    "gunsmith": [(72, "mcu:quad_blaster", 1, 2), (48, "mcu:chitauri_rifle", 1, 2), (64, "mcu:hydra_cannon", 1, 1), (9, "mcu:tesseract_cell", 1, 8), (6, "minecraft:arrow", 32, 6)],
    "victualler": [(7, "mcu:oxygen_tank", 1, 8), (30, "mcu:space_mask_helmet", 1, 2), (3, "mcu:orloni_skewer", 2, 12), (2, "minecraft:bread", 4, 12), (16, "minecraft:golden_apple", 1, 4)],
    "barkeep": [(3, "mcu:nebula_brew", 1, 12), (2, "mcu:orloni_skewer", 1, 12)],
}
#   what is bought: (thing, how many, units, how often a day)
BUYS = {
    "mechanic": [("mcu:titanium_ingot", 4, 3, 16), ("mcu:palladium_ingot", 2, 3, 12), ("minecraft:iron_ingot", 12, 1, 16)],
    "gunsmith": [("mcu:vibranium_ingot", 1, 12, 6), ("mcu:raw_uru", 1, 9, 6), ("mcu:chitauri_metal", 2, 3, 12), ("minecraft:gunpowder", 8, 2, 12)],
    "victualler": [("minecraft:cooked_beef", 8, 2, 12), ("minecraft:wheat", 24, 1, 16), ("minecraft:cocoa_beans", 16, 2, 8)],
    "antiquary": [("minecraft:diamond", 1, 3, 12), ("minecraft:ender_pearl", 4, 2, 12), ("minecraft:echo_shard", 1, 6, 6)],
    "barkeep": [("minecraft:honey_bottle", 3, 2, 12), ("minecraft:sugar", 24, 1, 12)],
}
#   what the antiquary may have: six of them each day. Never an Infinity Stone.
RARITIES = [(28, "mcu:cassette_player", 1, 1), (18, "mcu:dancing_sapling", 1, 1), (99, "minecraft:enchanted_golden_apple", 1, 1), (70, "minecraft:totem_of_undying", 1, 1), (40, "minecraft:heart_of_the_sea", 1, 1),
            (99, "minecraft:elytra", 1, 1), (24, "mcu:vibranium_ingot", 1, 3), (20, "mcu:raw_uru", 1, 3), (16, "mcu:pym_particles", 2, 2), (36, "minecraft:sniffer_egg", 1, 1), (60, "minecraft:netherite_scrap", 2, 2),
            (24, "minecraft:name_tag", 1, 2), (30, "minecraft:saddle", 1, 1), (50, "minecraft:trident", 1, 1)]


def goods():
    def offers(table, rows, amount=None):
        names = []
        for wanted, n, given, m, uses in rows:
            name = f"knowhere/{table}/{wanted.split(':')[1]}_{given.split(':')[1]}"
            names.append(f"mcu:{name}")
            dump(DATA / "mcu" / "villager_trade" / f"{name}.json", {"gives": stack(given, m), "max_uses": uses, "reputation_discount": 0.0, "wants": stack(wanted, n), "xp": 0})
        dump(DATA / "mcu" / "tags" / "villager_trade" / "knowhere" / f"{table}.json", {"values": names})
        dump(DATA / "mcu" / "trade_set" / "knowhere" / f"{table}.json", {"amount": amount or len(rows), "random_sequence": f"mcu:trade_set/knowhere/{table}", "trades": f"#mcu:knowhere/{table}"})
    for who, rows in SELLS.items():
        offers(f"{who}_sells", [(UNIT, price, thing, count, uses) for price, thing, count, uses in rows])
    for who, rows in BUYS.items():
        offers(f"{who}_buys", [(thing, count, UNIT, price, uses) for thing, count, price, uses in rows])
    offers("antiquary_rarities", [(UNIT, price, thing, count, uses) for price, thing, count, uses in RARITIES], 6)


def sapling():
    """A pot, a trunk with a face, two arms and a tuft; then the same in four steps of a dance."""
    bark = lambda x, y: shade(rgba("#9A7448"), 0.78 + 0.3 * noise(x, y // 3, 151) + (0.1 if x % 4 == 1 else 0))
    write_png(TEX / "block" / "sapling_bark.png", 16, 16, bark)

    def face(x, y):
        if y in (6, 7, 8) and x in (4, 5, 10, 11):
            return rgba("#F4F0E8") if y == 6 and x in (4, 10) else rgba("#1E140E")
        if y == 11 and 6 <= x <= 9 or y == 10 and x in (5, 10):
            return rgba("#4A2E1A")
        return bark(x, y)
    write_png(TEX / "block" / "sapling_face.png", 16, 16, face)
    write_png(TEX / "block" / "sapling_leaf.png", 16, 16, lambda x, y: shade(rgba("#6FB544"), 0.75 + 0.45 * noise(x // 2, y // 2, 152)))
    write_png(TEX / "block" / "sapling_pot.png", 16, 16, lambda x, y: shade(rgba("#F2F0EA" if y > 3 else "#D8D4CA"), 0.94 + 0.08 * noise(x, y, 153)) if y != 9 else rgba("#C83A32"))
    textures = {"pot": "mcu:block/sapling_pot", "bark": "mcu:block/sapling_bark", "face": "mcu:block/sapling_face", "leaf": "mcu:block/sapling_leaf", "soil": "minecraft:block/dirt"}
    faces = ("north", "south", "east", "west", "up", "down")

    def element(low, high, texture, turn=None, front=None):
        e = {"from": list(low), "to": list(high), "faces": {f: {"uv": [0, 0, 16, 16], "texture": f"#{front if front and f in ('north', 'south') else texture}"} for f in faces}}
        if turn:
            angle, axis, origin = turn
            e["rotation"] = {"origin": list(origin), "axis": axis, "angle": angle}
        return e
    #   lean of the whole, of the head, and of each arm
    for step, (lean, nod, right, left) in enumerate(((0, 0, 0, 0), (-12, 10, 45, -22.5), (0, -8, 22.5, 22.5), (12, -10, -22.5, 45), (0, 8, 22.5, 22.5))):
        foot, s = (8, 5, 8), math.sin(math.radians(-lean))
        top = 8 + 5 * s
        dump(ASSETS / "models" / "block" / f"dancing_sapling_{step}.json", {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": textures | {"particle": "mcu:block/sapling_bark"}, "elements": [
            element((5.5, 0, 5.5), (10.5, 5, 10.5), "pot"), element((6, 4.6, 6), (10, 5.05, 10), "soil"),
            element((7, 5, 7), (9, 9.5, 9), "bark", (lean, "z", foot)),
            element((top - 1.75, 9, 6.25), (top + 1.75, 12.5, 9.75), "bark", (nod, "z", (top, 9, 8)), "face"),
            element((top - 1.25, 12.4, 6.75), (top + 1.25, 13.6, 9.25), "leaf", (nod, "z", (top, 9, 8))),
            element((top - 0.4, 13.4, 7.6), (top + 0.6, 15, 8.4), "leaf", (nod, "z", (top, 9, 8))),
            element((top - 4, 7.4, 7.5), (top - 0.8, 8.3, 8.5), "bark", (-right, "z", (top - 1, 8, 8))),
            element((top + 0.8, 7.4, 7.5), (top + 4, 8.3, 8.5), "bark", (left, "z", (top + 1, 8, 8))),
            element((top - 4.6, 7.2, 7.3), (top - 3.6, 8.5, 8.7), "leaf", (-right, "z", (top - 1, 8, 8))),
            element((top + 3.6, 7.2, 7.3), (top + 4.6, 8.5, 8.7), "leaf", (left, "z", (top + 1, 8, 8)))]})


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
    sapling()
    folk()
    items()
    goods()
    world()
