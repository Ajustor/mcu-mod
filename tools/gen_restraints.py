"""What holds somebody still: the cage Veronica drops, the pincers of the Mark 50.

Outputs: item models worn by an entity only, their textures and item definitions.
Usage: python tools/gen_restraints.py
"""
from gen_hero_assets import ASSETS, TEX, dump, six
from gen_placeholder_textures import PAL, rgba, write_png
from gen_shield_model import box
from gen_suit_textures import metal, shade

RED, GOLD = rgba(PAL["mark44"]["red"]), rgba(PAL["mark44"]["gold"])
NANO_RED, NANO_GOLD = rgba(PAL["mark50"]["red"]), rgba(PAL["mark50"]["gold"])
DARK, LAMP = (52, 55, 62, 255), rgba(PAL["iron_man"]["arc_core"])


def sheet(red, gold):
    """Four quarters: painted plate, dark steel, gold trim with a groove, lamp."""
    def pixel(x, y):
        left, top = x < 16, y < 16
        u, v = x % 16, y % 16
        edge = u in (0, 15) or v in (0, 15)
        if left and top:
            return shade(red, 0.6) if edge else metal(shade(red, 1.15 if v < 3 else 1), x, y, 3, 0.06)
        if top:
            return shade(DARK, 0.7) if edge else shade(DARK, 1.35) if u in (2, 13) and v in (2, 13) else metal(DARK, x, y, 4, 0.08)
        if left:
            return shade(gold, 0.6) if v in (7, 8) else metal(gold, x, y, 5, 0.06)
        return shade(LAMP, 0.6) if edge else LAMP
    return pixel


def mats(name):
    return [six(uv, f"#{name}") for uv in ((0, 0, 8, 8), (8, 0, 16, 8), (0, 8, 8, 16), (8, 8, 16, 16))]


def around(boxes):
    """The same on the four sides."""
    out = []
    for x1, y1, z1, x2, y2, z2, m in boxes:
        out += [box(x1, y1, z1, x2, y2, z2, m), box(16 - z2, y1, x1, 16 - z1, y2, x2, m),
                box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1, m), box(z1, y1, 16 - x2, z2, y2, 16 - x1, m)]
    return out


def cage():
    """One block standing for three: a heavy foot, bars with a gold collar, a roof with four thrusters."""
    plate, steel, gold, lamp = mats("cage")
    parts = [(1.2, 0, 1.2, 3.4, 15, 3.4, plate), (1, 0, 1, 3.8, 1.8, 3.8, steel), (1, 13.6, 1, 3.8, 15.4, 3.8, gold)]    # corners
    parts += [(3.4, 0, 1.4, 12.6, 1.1, 2.6, plate), (3.4, 13.9, 1.4, 12.6, 15, 2.6, plate), (3.4, 7, 1.7, 12.6, 7.7, 2.4, gold)]
    parts += [(x, 1.1, 1.75, x + 0.7, 13.9, 2.35, steel) for x in (4.7, 6.5, 8.8, 10.6)]
    parts += [(7.4, 14.1, 1.2, 8.6, 14.8, 1.5, lamp), (2, 15.4, 2, 3, 16, 3, steel)]
    roof = [box(2.4, 14.6, 2.4, 13.6, 15.2, 13.6, steel), box(5, 15.2, 5, 11, 15.9, 11, plate), box(6.8, 15.8, 6.8, 9.2, 16.1, 9.2, lamp)]
    return around(parts) + roof


def pincers():
    """Two jaws biting around the feet, on a plate that has sunk in the ground."""
    plate, steel, gold, lamp = mats("cage")
    jaw = [(1, 0, 6, 3.6, 5.6, 10, plate), (3.4, 4.2, 6.4, 6.2, 5.8, 9.6, plate), (0.7, 1.4, 5.7, 2.4, 2.4, 10.3, gold),
           (5.8, 3.4, 6.8, 6.6, 5.4, 7.6, steel), (5.8, 3.4, 8.4, 6.6, 5.4, 9.2, steel), (0.8, 3.2, 7.4, 1.2, 4.6, 8.6, lamp)]
    base = [box(2.4, -0.4, 2.4, 13.6, 0.5, 13.6, steel), box(4.6, 0.3, 4.6, 11.4, 0.8, 11.4, gold)]
    return around(jaw) + base


if __name__ == "__main__":
    for name, red, gold, elements in (("veronica_cage", RED, GOLD, cage()), ("nano_pincers", NANO_RED, NANO_GOLD, pincers())):
        write_png(TEX / "item" / f"{name}.png", 32, 32, sheet(red, gold))
        texture = f"mcu:item/{name}"
        dump(ASSETS / "models" / "item" / f"{name}.json", {"textures": {"particle": texture, "cage": texture}, "elements": elements})
        dump(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": texture}})
    print("restraints written to", ASSETS)
