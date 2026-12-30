"""What contracts are about: the crate to bring back, the transmitter of a position to hold, and the cuffs of a captive.

Outputs: item models drawn by an entity only, one for each side, their textures and item definitions; the texture of the cuffs.
Usage: python tools/gen_contracts.py
"""
from gen_hero_assets import ASSETS, TEX, dump, six
from gen_placeholder_textures import write_png
from gen_shield_model import box
from gen_suit_textures import metal, noise, shade

STEEL, LEATHER, BRASS = (92, 97, 106, 255), (84, 58, 38, 255), (176, 138, 62, 255)
EAGLE = """
#...........#
##....#....##
###..###..###
.####.##.###.
.###########.
..#########..
...#######...
....#####....
..#..###..#..
.....###.....
......#......"""
SKULL = """
....#####....
...#######...
...#..#..#...
...#..#..#...
....#####....
.#...#.#...#.
#..#.....#..#
#.#..###..#.#
.#..#.#.#..#.
...#..#..#...
..#...#...#.."""
# Painted plate, cloth and panel under the mark, the mark, the lamp.
SIDES = {
    "shield": ((62, 78, 98, 255), (226, 230, 235, 255), (38, 58, 104, 255), (125, 205, 255, 255), EAGLE),
    "hydra": ((58, 62, 58, 255), (26, 26, 28, 255), (190, 36, 32, 255), (255, 92, 64, 255), SKULL),
}


def sheet(side):
    """64 x 64, in quarters: plate, steel, the mark, and four small ones: leather, brass, lamp, dark."""
    plate, ground, mark, lamp, art = SIDES[side]
    rows = art.strip("\n").split("\n")

    def pixel(x, y):
        u, v = x % 32, y % 32
        edge = u in (0, 31) or v in (0, 31)
        if y < 32 and x < 32:
            if edge or v in (15, 16) and u % 8 == 0:
                return shade(plate, 0.62)
            return metal(shade(plate, 1.2 if v < 3 or u < 2 else 1), x, y, 3, 0.07)
        if y < 32:
            return shade(STEEL, 0.65) if edge else shade(STEEL, 1.3) if u in (4, 27) and v in (4, 27) else metal(STEEL, x, y, 4, 0.08)
        if x < 32:
            if edge or u in (1, 30) or v in (1, 30):
                return shade(mark, 0.85)
            row, column = (v - 5) // 2, (u - 3) // 2
            if 0 <= row < len(rows) and 0 <= column < 13 and v >= 5 and u >= 3 and rows[row][column] == "#":
                return shade(mark, 1 + 0.06 * noise(x, y, 9))
            return shade(ground, 1 + 0.04 * noise(x, y, 5))
        s, t = u % 16, v % 16
        rim = s in (0, 15) or t in (0, 15)
        if v < 16:
            base = LEATHER if u < 16 else BRASS
            return shade(base, 0.7) if rim or u < 16 and s in (3, 12) and t % 3 == 0 else metal(base, x, y, 6, 0.08)
        if u < 16:
            return shade(lamp, 0.7) if rim else lamp
        return metal((34, 36, 40, 255), x, y, 8, 0.1)
    return pixel


def mats():
    uvs = ((0, 0, 8, 8), (8, 0, 16, 8), (0, 8, 8, 16), (8, 8, 12, 12), (12, 8, 16, 12), (8, 12, 12, 16), (12, 12, 16, 16))
    return [six(uv, "#it") for uv in uvs]


def crate():
    """A steel case, thirteen sixteenths wide: capped corners, a lid, two straps with their buckles, the mark in front and on top."""
    plate, steel, mark, leather, brass, lamp, dark = mats()
    out = [box(2, 3.8, 4, 14, 12.2, 12, plate), box(1.8, 9, 3.8, 14.2, 9.6, 12.2, dark)]
    for x in (1.5, 12.7):
        for y in (3.5, 11):
            for z in (3.5, 11):
                out.append(box(x, y, z, x + 1.8, y + 1.5, z + 1.5, steel))
    for x in (3.7, 11.1):
        out += [box(x, 3.6, 3.6, x + 1.2, 12.5, 12.4, leather), box(x - 0.2, 8.4, 12.3, x + 1.4, 10.2, 12.8, brass), box(x + 0.35, 8.9, 12.7, x + 0.85, 9.7, 12.95, dark)]
    out += [box(5.4, 4.6, 11.9, 10.6, 8.8, 12.2, mark), box(5.4, 12.1, 5.6, 10.6, 12.4, 10.4, mark), box(5.4, 4.6, 3.8, 10.6, 8.8, 4.1, mark)]
    # A handle at each end.
    for x in (0.9, 14.6):
        out += [box(x, 7.4, 6, x + 0.5, 8.2, 10, dark), box(min(x, x + 0.1), 7.4, 6, x + 1.1 if x < 8 else x + 0.4, 8.2, 6.6, steel)]
    out += [box(7.5, 9.8, 12, 8.5, 10.5, 12.3, lamp)]
    return out


def turned(element, origin, **angles):
    element["rotation"] = {"origin": list(origin), "x": angles.get("x", 0), "y": angles.get("y", 0), "z": angles.get("z", 0)}
    return element


def beacon():
    """Three legs, the set on top of them, and a mast with the colours of whoever holds the place. Nearly two blocks."""
    plate, steel, mark, leather, brass, lamp, dark = mats()
    out = []
    for turn in (0, 120, 240):
        out += [turned(box(7.4, -1, 7.4, 8.6, 13, 8.6, steel), (8, 13, 8), x=-23, y=turn), turned(box(7, -1.2, 7, 9, 0.2, 9, dark), (8, 13, 8), x=-23, y=turn),
                turned(box(7.2, 5.4, 7.2, 8.8, 6.6, 8.8, brass), (8, 13, 8), x=-23, y=turn)]
    out += [box(6.2, 12.4, 6.2, 9.8, 13.6, 9.8, dark), box(3.6, 13.6, 5, 12.4, 19.8, 11, plate), box(3.3, 13.3, 4.7, 12.7, 14, 11.3, steel), box(3.3, 19.4, 4.7, 12.7, 20.1, 11.3, steel)]
    # Its face: a screen, three knobs, a grille; behind, a pack with its strap.
    out += [box(4.4, 15.8, 10.9, 8.4, 18.8, 11.3, lamp), box(4.1, 15.5, 10.8, 8.7, 19.1, 11.1, dark)]
    out += [box(9.4 + i * 0.95, 17.8, 10.9, 10 + i * 0.95, 18.4, 11.5, brass) for i in range(3)]
    out += [box(9.3, 14.8 + i * 0.8, 10.9, 12, 15.2 + i * 0.8, 11.2, dark) for i in range(3)]
    out += [box(4.6, 14.4, 3.9, 11.4, 18.6, 5, leather), box(7.4, 14.2, 3.7, 8.6, 18.8, 4, brass)]
    # A dish on one side, the mast, the colours.
    out += [box(12.5, 16, 7.4, 14, 16.8, 8.6, steel), turned(box(13.6, 14.2, 5.6, 14.2, 18.6, 10.4, plate), (14, 16.4, 8), z=-22.5), turned(box(14.2, 16, 7.6, 15.4, 16.8, 8.4, lamp), (14, 16.4, 8), z=-22.5)]
    out += [box(7.5, 20, 7.5, 8.5, 30, 8.5, steel), box(3.4, 29, 7.4, 12.6, 29.7, 8.6, dark), box(3.9, 21.4, 7.1, 12.1, 29.1, 7.4, mark), box(3.9, 21.4, 8.6, 12.1, 29.1, 8.9, mark), box(7.2, 30, 7.2, 8.8, 31.2, 8.8, lamp)]
    return out


def cuffs(x, y):
    """16 x 16: rope."""
    return shade((158, 128, 84, 255), 0.75 if (x + y) % 4 == 0 else 1 + 0.1 * noise(x, y, 2))


if __name__ == "__main__":
    for side in SIDES:
        write_png(TEX / "item" / f"contract_{side}.png", 64, 64, sheet(side))
        texture = f"mcu:item/contract_{side}"
        for name, elements in (("contract_crate", crate()), ("field_beacon", beacon())):
            dump(ASSETS / "models" / "item" / f"{name}_{side}.json", {"textures": {"particle": texture, "it": texture}, "elements": elements})
            dump(ASSETS / "items" / f"{name}_{side}.json", {"model": {"type": "minecraft:model", "model": f"mcu:item/{name}_{side}"}})
    write_png(TEX / "entity" / "cuffs.png", 16, 16, cuffs)
    print("contracts written to", ASSETS)
