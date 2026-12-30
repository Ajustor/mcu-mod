"""The production line of the workshop: its block models, and the texture of hot metal. LineParts says where each one goes.

In the metals and the light of the suit-up platform, whose tools its arms hold. Models are around their own origin, in pixels, 16 to a block. What
never moves is drawn whole, from the middle of the machine, then cut into five columns of blocks. Only writes its own files.
Usage: python tools/gen_line.py
"""
import math

from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import rgba, write_png
from gen_platform import M_BAND, M_BOLTS, M_DARK, M_GOLD, M_RED, M_RIBS, M_SLATE, M_STEEL, SIDES, bone, box, disc
from gen_suit_textures import noise, shade

NAME = "line"
HOT = ([0.5, 0.5, 15.5, 15.5], "#hot")
# LineRig has the same, in blocks
BELT, PRESS, STAND, END, BEAM, RAIL_Y, RAIL_Z = 12.8, 25.6, -26.88, -12.8, 40, 18.45, 11.37
PITCH, GATE_HALF, GATE_TOP, ARM = 1.6 / 10 * 16, 8.96, 33.44, 0.682 * 16
HALF, BACK = 40, 15.5


def hot(x, y):
    """Metal out of the furnace: yellow in the middle, scale on it."""
    edge = max(abs(x - 7.5), abs(y - 7.5)) / 7.5
    c = shade(rgba("#FF9A2E"), 1.12 - 0.32 * edge ** 2 + 0.12 * noise(x, y, 840))
    return shade(rgba("#B8431A"), 1) if noise(x // 2, y, 841) > 0.86 else c


def apart(elements):
    """No two faces in one plane: the smaller of the two comes out a little, or they would flicker."""
    at = {"west": (0, "from"), "east": (0, "to"), "down": (1, "from"), "up": (1, "to"), "north": (2, "from"), "south": (2, "to")}
    size = lambda one, axis: math.prod(one["to"][i] - one["from"][i] for i in range(3) if i != axis)
    for i, a in enumerate(elements):
        for b in elements[i + 1:]:
            for side in a["faces"].keys() & b["faces"].keys():
                axis, end = at[side]
                if abs(a[end][axis] - b[end][axis]) < 0.015 and all(min(a["to"][k], b["to"][k]) - max(a["from"][k], b["from"][k]) > 0.05 for k in range(3) if k != axis):
                    small = min(a, b, key=lambda one: size(one, axis))
                    small[end] = [v + (0.04 if end == "to" else -0.04) * (k == axis) for k, v in enumerate(small[end])]
    return elements


def model(name, elements, dx=0, dy=0, **more):
    for one in elements:
        for end in ("from", "to"):
            one[end] = [round(one[end][0] + dx, 3), round(one[end][1] + dy, 3), round(one[end][2], 3)]
            assert all(-16 <= v <= 32 for v in one[end]), (name, one[end])
    elements = [one for one in elements if one["faces"]]
    metal = "mcu:block/platform_metal"
    dump(ASSETS / "models" / "block" / NAME / f"{name}.json",
         {**more, "ambientocclusion": False, "textures": {"particle": metal, "metal": metal, "light": "mcu:block/platform_light", "hot": f"mcu:block/{NAME}_hot"}, "elements": elements})


# ---------------------------------------------------------------------------------------------------- what never moves

def cuts(low, high, most):
    count = max(1, math.ceil((high - low) / most - 0.01))
    return [low + (high - low) * i / count for i in range(count + 1)]


def plates(x1, y1, z1, x2, y2, z2, skin, only=SIDES, most=16):
    """A large box as if made of plates: none is wider than that, and only the outer sides are there."""
    xs, ys, zs, out = cuts(x1, x2, most), cuts(y1, y2, most), cuts(z1, z2, most), []
    for a, b in zip(xs, xs[1:]):
        for c, d in zip(ys, ys[1:]):
            for e, f in zip(zs, zs[1:]):
                outer = {"west": a == x1, "east": b == x2, "down": c == y1, "up": d == y2, "north": e == z1, "south": f == z2}
                sides = [side for side in only if outer[side]]
                if sides:
                    out.append(box(a, c, e, b, d, f, skin, sides))
    return out


def belt():
    """The body under it, open at the top between two rails: two bands of slats run there, on both sides of a channel."""
    out = plates(END + 1.6, 1.6, -9.6, HALF - 0.4, 11.2, 9.6, M_SLATE, ("north", "south", "east", "west"), 9.7)
    out += plates(END + 1.6, 11.2, -7, HALF - 0.4, 12.0, 7, M_DARK, ("up", "west"))
    out += [one for side in (-1, 1) for one in plates(END, 11.2, min(side * 7, side * 9.7), HALF - 0.3, 12.4, max(side * 7, side * 9.7), M_STEEL)]
    out += plates(END + 1.6, 12.0, -2.7, HALF - 0.4, 12.5, 2.7, M_RIBS, ("up", "north", "south", "west"), 8)
    out += plates(PRESS - 8.5, 12.4, -2.6, PRESS + 8.5, 12.76, 2.6, M_STEEL, ("up", "north", "south", "east", "west"), 8.5)       # the anvil
    out += plates(END + 2, 9.6, -9.75, HALF - 1, 10.0, -9.6, M_DARK, ("north", "up", "down")) + plates(END + 2, 9.65, -9.8, HALF - 1, 9.95, -9.75, "cyan", ("north",))
    # Vents, and the plates between them.
    for i in range(4):
        x = END + 4.2 + i * 9.7
        if x < PRESS - 12:
            out += [box(x, 3.4, -9.85, x + 5.6, 8, -9.6, M_RIBS, ("north", "up", "down", "east", "west")), box(x - 0.4, 3, -9.75, x + 6, 3.4, -9.6, M_GOLD, ("north", "up", "down"))]
    # The drum at the end, between two cheeks.
    out += [box(END, 9.2, side * 8.35 - 1.25, END + 3, 12.4, side * 8.35 + 1.25, M_STEEL) for side in (-1, 1)]
    out += [box(END + 0.5, 10.2, -6.9, END + 2.4, 12.1, 6.9, M_DARK), box(END - 0.1, 10.6, -9.7, END + 1, 11.6, -9.2, M_GOLD), box(END - 0.1, 10.6, 9.2, END + 1, 11.6, 9.7, M_GOLD)]
    return out


def press():
    """Two columns behind the belt, for one to see what is under it; between them the furnace the metal is pushed out of."""
    out, wide = [], 6.1
    for x in (PRESS - wide, PRESS + wide):
        out += plates(x - 1.8, 1.6, 10.9, x + 1.8, 38, 15.2, M_SLATE, ("north", "south", "east", "west"), 12.2)
        out += [box(x - 0.35, y, 10.75, x + 0.35, y + 10.6, 10.9, "cyan", ("north",)) for y in (14.4, 26)]
        out += [box(x - 2, y, 10.7, x + 2, y + 1.2, 15.4, M_GOLD) for y in (12.4, 25, 36.8)]
    a, b = PRESS - wide + 1.8, PRESS + wide - 1.8
    out += plates(a, 19.4, 13.2, b, 38, 13.8, M_RIBS, ("north", "south"), 9.4)
    out += [box(a, 12, 9.8, a + 0.7, 19.4, 15.4, M_RED), box(b - 0.7, 12, 9.8, b, 19.4, 15.4, M_RED), box(a, 18.2, 9.7, b, 19.5, 15.5, M_RED), box(a, 11.8, 9.6, b, 12.7, 15.5, M_STEEL),
            box(a + 0.7, 12.7, 15, b - 0.7, 18.2, 15.4, M_DARK), box(a + 0.7, 17.8, 9.8, b - 0.7, 18.2, 10.3, "warm", ("north", "down")), box(a + 0.7, 12.7, 14.9, b - 0.7, 14, 15, "warm", ("north",))]
    out += plates(PRESS - 9, 38, 9.4, PRESS + 9, 41.6, 15.5, M_DARK, SIDES, 9)
    out += [box(PRESS - 5.4, 39.4, 9.25, PRESS + 5.4, 39.9, 9.4, "cyan", ("north", "up", "down")), *(box(x - 0.6, 38.6, 9.2, x + 0.6, 40.8, 9.4, M_GOLD) for x in (PRESS - 6.6, PRESS + 6.6))]
    # The desk of whoever is at it.
    out += plates(PRESS - 5, 1.6, -13.6, PRESS + 5, 11, -9.6, M_SLATE, ("north", "east", "west", "up"), 10) + [box(PRESS - 5.3, 11, -14, PRESS + 5.3, 12, -9.6, M_DARK),
            box(PRESS - 4.4, 12, -13.4, PRESS + 1.2, 12.1, -10.2, "cyan", ("up",)), box(PRESS - 4, 12.1, -13, PRESS + 0.8, 12.15, -10.6, M_DARK, ("up",)),
            box(PRESS - 3.4, 12.15, -12.4, PRESS - 0.6, 12.2, -12.1, "cyan", ("up",)), box(PRESS - 3.4, 12.15, -11.6, PRESS + 0.2, 12.2, -11.3, "cyan", ("up",)),
            box(PRESS + 2.2, 12, -12.8, PRESS + 3, 12.3, -12, "warm"), box(PRESS + 2.2, 12, -11.6, PRESS + 3, 12.3, -10.8, M_GOLD), box(PRESS - 3, 5, -13.7, PRESS + 3, 8, -13.6, M_RIBS, ("north",))]
    # The drum of this end of the belt.
    return out + [box(HALF - 0.6, 9.8, -7, HALF - 0.1, 12, 7, M_RIBS), *(box(HALF - 1.6, 10.6, side * 9.4 - 0.35, HALF - 0.4, 11.6, side * 9.4 + 0.35, M_GOLD) for side in (-1, 1))]


def arms():
    """The ledge they stand on, behind the belt and higher than it, and their rail."""
    low, a, b = RAIL_Y - 1.9, END - 1, PRESS - 8
    out = plates(a, 1.6, 10, b, low, BACK, M_SLATE, ("north", "south", "up", "west"), 13)
    out += [box(a - 0.2, low - 0.8, 9.9, b, low, BACK + 0.1, M_STEEL, ("north", "south", "up", "west")), *plates(a + 0.6, low, RAIL_Z - 0.7, b, low + 0.35, RAIL_Z + 0.7, M_RIBS, ("up", "north", "south", "west"))]
    out += plates(a + 1.4, 14.6, 9.88, b, 15, 10, "cyan", ("north",))
    # What feeds them, behind.
    return out + [box(x - 1.6, low, RAIL_Z + 1.6, x + 1.6, low + 0.35, BACK - 0.4, M_DARK) for x in (-9.8, 9.8)] + plates(a + 1, low, BACK - 1.6, b, low + 0.3, BACK - 0.7, M_DARK, ("up", "north", "south", "west"))


def stand():
    """Round, with the two soles of the platform, before a wall of dark plates."""
    out = []
    for one in disc():
        out.append({**one, "from": [one["from"][0] + STAND, max(0, one["from"][1] + 1.6), one["from"][2]], "to": [one["to"][0] + STAND, one["to"][1] + 1.6, one["to"][2]]})
    a, b = -39.4, -18.6
    out += plates(a, 1.6, 13.4, b, 31, 15.2, M_SLATE, ("north", "south", "east", "west", "up"), 12.5)
    out += plates(STAND - 4.6, 3, 13.1, STAND + 4.6, 29.6, 13.4, M_RIBS, ("north", "up", "east", "west"), 13.4)
    out += plates(a, 31, 12.8, b, 32.2, 15.4, M_GOLD, SIDES, 12.5)
    for x in (STAND - 6.4, STAND + 6.4):
        out += [box(x - 0.35, 3.4, 13.15, x + 0.35, 16, 13.4, "cyan", ("north", "east", "west")), box(x - 0.35, 16.6, 13.15, x + 0.35, 29.2, 13.4, "cyan", ("north", "east", "west"))]
    return out


def beam():
    """What the hoist runs under, from the press to a post behind the stand."""
    top, out = 41.6, []
    out += plates(-38.4, BEAM + 0.4, -1.2, PRESS - 8, top, 1.2, M_DARK) + plates(-38.6, BEAM, -1.7, PRESS - 7.8, BEAM + 0.4, 1.7, M_STEEL)
    out += plates(-37.6, BEAM + 0.8, -1.3, PRESS - 9, BEAM + 1.15, -1.2, "cyan", ("north",))
    out += [box(PRESS - 9, BEAM, 1.2, PRESS - 6.6, top, 9.4, M_SLATE), box(-38.8, BEAM, 1.2, -35.4, top, 15.2, M_SLATE), box(-39, BEAM - 0.4, 11.4, -35.2, top, 13, M_GOLD)]
    return out + plates(-38.8, 32.2, 13, -35.4, BEAM, 15.2, M_SLATE)


def bench():
    out = plates(-HALF, 0, -15, HALF, 1.6, BACK, M_DARK, SIDES, 16)
    out += [box(x, 0.7, -15.1, x + 11, 1.0, -15, "cyan", ("north",)) for x in (-38, -25.4, -12.8, 1.8, 14.4, 27)]
    return out + belt() + press() + arms() + stand() + beam()


def columns(elements):
    """Cut where one block ends and the next begins; no side is made there, one could not see it."""
    for i in range(5):
        low, own = -HALF + 16 * i, []
        for one in elements:
            x1, x2 = one["from"][0], one["to"][0]
            a, b = max(x1, low), min(x2, low + 16)
            if b - a < 1e-6 and not (x1 == x2 and low <= x1 < low + 16):
                continue
            gone = {side for side, cut in (("west", a > x1), ("east", b < x2)) if cut}
            own.append({**one, "from": [a, *one["from"][1:]], "to": [b, *one["to"][1:]], "faces": {k: v for k, v in one["faces"].items() if k not in gone}})
        model(f"bench_{i}", own, -low, -16)


# ---------------------------------------------------------------------------------------------------- what moves

def hot_box(*ends):
    out = box(*ends, M_DARK)
    return {**out, "light_emission": 15, "faces": {side: {"uv": HOT[0], "texture": HOT[1]} for side in out["faces"]}}


def head():
    out = [box(-8.6, 0, -7.6, 8.6, 0.7, 7.6, M_STEEL), box(-8.9, 0.7, -8, 0, 2.2, 9.6, M_RED), box(0, 0.7, -8, 8.9, 2.2, 9.6, M_RED), box(-8.2, 1.2, -8.15, 8.2, 1.6, -8, "cyan", ("north", "up", "down"))]
    return out + [box(x - 0.6, 2.2, -7, x + 0.6, 2.56, 9.6, M_GOLD) for x in (-6, 0, 6)] + [box(x - 1.4, -0.4, 9.6, x + 1.4, 2.9, 10.6, M_GOLD) for x in (-6.1, 6.1)]


def in_hand():
    """All of it at rest, a fifth of its size, its arms simply held up."""
    out = bench() + [{**one, "from": [one["from"][0] + PRESS, one["from"][1] + 33.92, one["from"][2]], "to": [one["to"][0] + PRESS, one["to"][1] + 33.92, one["to"][2]]} for one in head()]
    out.append(box(END + 1.6, 12.1, -6.9, HALF - 1.4, 12.8, 6.9, M_DARK, ("up", "north", "south", "west")))                       # its slats
    for x in (-8.8, 8.8):
        out += [box(x - 2.2, RAIL_Y - 1.5, RAIL_Z - 0.9, x + 2.2, RAIL_Y + 0.8, RAIL_Z + 0.9, M_RED), box(x - 1, RAIL_Y + 0.8, RAIL_Z - 0.9, x + 1, RAIL_Y + 11, RAIL_Z + 0.9, M_RED),
                box(x - 0.9, RAIL_Y + 9.4, RAIL_Z - 9, x + 0.9, RAIL_Y + 11, RAIL_Z - 0.9, M_BAND), box(x - 0.6, RAIL_Y + 4, RAIL_Z - 8.8, x + 0.6, RAIL_Y + 9.4, RAIL_Z - 7.6, M_GOLD)]
    out += [box(STAND - 3.2, 38.4, -1.9, STAND + 3.2, 40, 1.9, M_RED), box(STAND - 2.6, 37, -2.1, STAND + 2.6, 38, 2.1, M_STEEL)]
    return [{**one, "from": [v / 5 for v in one["from"]], "to": [v / 5 for v in one["to"]]} for one in out]


def moving():
    model("slat", [one for side in (-1, 1) for z1, z2 in [sorted((side * 2.85, side * 6.9))]
                   for one in (box(-PITCH / 2 + 0.2, -0.6, z1, PITCH / 2 - 0.2, 0, z2, M_DARK), box(-0.35, -0.3, z1 + 0.4, 0.35, 0.02, z2 - 0.4, M_BOLTS, ("up",)))])
    round_ = []
    for z in range(-5, 5):
        half = math.sqrt(2.6 ** 2 - (z / 2 + 0.25) ** 2)
        round_.append(box(-half, -0.7, z / 2, half, 0, z / 2 + 0.5, M_STEEL))
    model("disc", round_ + [box(-1, -0.2, -1, 1, 0.04, 1, "cyan", ("up",))])
    model("head", head())
    model("metal", [hot_box(-16, 0, -16, 16, 16, 16)])
    top, tall = GATE_TOP - BELT, 1.28
    gate = [box(-0.6, -0.4, side * (GATE_HALF + 0.4) - 0.4, 0.6, top + tall, side * (GATE_HALF + 0.4) + 0.4, M_SLATE) for side in (-1, 1)] + [box(-0.6, top, -GATE_HALF, 0.6, top + tall, GATE_HALF, M_SLATE)]
    gate += [box(-1.1, -0.4, side * (GATE_HALF + 0.4) - 0.45, 1.1, 1.6, side * (GATE_HALF + 0.4) + 0.45, M_GOLD) for side in (-1, 1)]
    gate += [box(-0.25, 1.8, GATE_HALF - 0.12, 0.25, top, GATE_HALF, "cyan"), box(-0.25, 1.8, -GATE_HALF, 0.25, top, -GATE_HALF + 0.12, "cyan"), box(-0.25, top - 0.12, -GATE_HALF, 0.25, top, GATE_HALF, "cyan")]
    gate += [box(-0.8, top + 0.2, z - 0.5, 0.8, top + tall + 0.25, z + 0.5, M_GOLD) for z in (-6, 0, 6)]
    model("gate", apart(gate))
    model("trolley", [box(-3.2, -1.6, -1.9, 3.2, -0.05, 1.9, M_RED), *(box(x - 0.8, -0.6, z - 0.2, x + 0.8, 1.6, z + 0.2, M_GOLD) for x in (-2, 2) for z in (-2, 2)), box(-2.4, -1.1, -2, 2.4, -0.75, -1.9, "cyan", ("north",))])
    model("magnet", [box(-2.8, 0.45, -2.3, 2.8, 0.96, 2.3, M_DARK), box(-2.4, 0.2, -1.9, 2.4, 0.45, 1.9, "cyan"), box(-2.6, 0, -2.1, 2.6, 0.2, 2.1, M_STEEL), box(-2, 0.96, -0.7, 2, 1.1, 0.7, M_GOLD)])
    model("cable", [box(x - 0.14, 0, -0.5, x + 0.14, 16, 0.5, M_STEEL) for x in (-1.5, 1.5)])
    model("post", [box(-0.7, 0, -0.7, 0.7, 16, 0.7, M_STEEL)])
    model("carriage", [box(-2.2, -1.55, -0.9, 2.2, -0.5, 0.9, M_DARK), box(-1.5, -0.5, -0.8, 1.5, 0.6, 0.8, M_RED), box(-1.3, -1.2, -0.95, 1.3, -0.85, -0.9, "cyan", ("north",))])
    model("arm_upper", bone(ARM, 1.8, 1.7, M_RED))
    model("arm_fore", bone(ARM, 1.4, 1.3, M_BAND))


def main():
    write_png(TEX / "block" / f"{NAME}_hot.png", 16, 16, hot)
    columns(apart(bench()))
    model("cell", [])                                                       # all of it is drawn by five of its blocks
    model("item", [{**one, "from": [one["from"][0], one["from"][1], one["from"][2] + 8], "to": [one["to"][0], one["to"][1], one["to"][2] + 8]} for one in in_hand()], 8, 4, parent="minecraft:block/block",
          display={"gui": {"rotation": [24, 205, 0], "scale": [0.98, 0.98, 0.98]}, "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
                   "firstperson_righthand": {"rotation": [0, 205, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]}, "firstperson_lefthand": {"rotation": [0, 155, 0], "translation": [0, 2.5, 0], "scale": [0.4, 0.4, 0.4]}})
    moving()


if __name__ == "__main__":
    main()
