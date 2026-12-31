"""The ring of the workshop: its walkway, 3 by 9 blocks level with a floor, the ring on its two rails, and its arms. RingParts says where each one goes.

With the textures of the platform (gen_platform.py, to be run before). In pixels, 16 to a block. Only writes its own files.
Usage: python tools/gen_ring.py
"""
import math

from gen_platform import M_BAND, M_BOLTS, M_DARK, M_GOLD, M_RED, M_RIBS, M_SLATE, M_STEEL, bone, box
from gen_hero_assets import ASSETS, dump

SLOT = (9.2, 14.0)                      # from the middle of the walkway: where the ring goes through the floor
HEIGHT, MIDDLE = 1.15 * 16, 1.36 * 16   # RingRig and RingParts have the same, in blocks
SEGMENTS = 24
TOP = ("up",)


def model(name, elements, **more):
    textures = {key: f"mcu:block/platform_{key}" for key in ("metal", "floor", "light")}
    dump(ASSETS / "models" / "block" / "ring" / f"{name}.json", {**more, "textures": {"particle": textures["metal"], **textures}, "elements": elements})


def plate(x1, z1, x2, z2, skin, y=16.0):
    return box(x1, 14, z1, x2, y, z2, skin, TOP)


def cell(x, kind):
    """One block of the walkway, seen from the entrance, which is towards -z. Its outside is that of a block."""
    out = [box(0, 0, 0, 16, 16, 16, M_DARK, ("north", "south", "east", "west", "down"))]
    for side, face in out[0]["faces"].items():
        face["cullface"] = side
    near, far = (0, 2.2) if kind == "in" else (13.8, 16)
    if x == 1:
        # Two soles' width of ribs between plates, and chevrons of light along the way.
        out += [plate(0, 0, 3, 16, M_SLATE), plate(13, 0, 16, 16, M_SLATE), plate(3, 0, 3.4, 16, M_GOLD), plate(12.6, 0, 13, 16, M_GOLD), plate(3.4, 0, 12.6, 16, M_RIBS)]
        if kind == "lit":
            out += [box(8 + side * (i + 0.5) - 0.5, 15, 6.6 + i * 0.7, 8 + side * (i + 0.5) + 0.5, 16.05, 7.5 + i * 0.7, "cyan", TOP) for i in range(4) for side in (-1, 1)]
    else:
        # The middle of the walkway is 8 pixels past the edge of the block: the slot, a rail in it, and a line of light along the outside.
        s1, s2 = SLOT[0] - 8, SLOT[1] - 8
        side = [(0, s1, M_SLATE, 16), (s2, 16, M_SLATE, 16), (s1, s2, M_DARK, 11.5), ((s1 + s2) / 2 - 0.5, (s1 + s2) / 2 + 0.5, M_STEEL, 12.4), (s1 - 0.3, s1, M_STEEL, 16.03), (s2, s2 + 0.3, M_STEEL, 16.03)]
        mirror = (lambda a, b: (a, b)) if x == 2 else (lambda a, b: (16 - b, 16 - a))
        for a, b, skin, y in side:
            a, b = mirror(a, b)
            out.append(box(a, y - 0.4, 0, b, y, 16, skin, TOP if y > 15.9 or skin == M_DARK else ("up", "east", "west")))
        a, b = mirror(s1 - 0.02, s1)
        out.append(box(a, 11.5, 0, b, 16, 16, M_DARK, ("east", "west")))
        a, b = mirror(s2, s2 + 0.02)
        out.append(box(a, 11.5, 0, b, 16, 16, M_DARK, ("east", "west")))
        a, b = mirror(12.6, 13.2)
        out.append(box(a, 15, 0, b, 16.05, 16, "cyan", TOP))
        if kind in ("in", "out"):
            a, b = mirror(s1, s2)
            z = (0, 1) if kind == "in" else (15, 16)
            out.append(box(a, 11.5, z[0], b, 16, z[1], M_BOLTS, ("up", "north", "south")))
    if kind in ("in", "out"):
        out.append(box(0, 15, near, 16, 16.04, far, M_STEEL, TOP))
        out.append(box(1, 15, (near + far) / 2 - 0.4, 15, 16.08, (near + far) / 2 + 0.4, "warm", TOP))
    return out


def segment(lit):
    """A twenty-fourth of the ring, outside towards +x: a shell, a lighter band around it, and the inside where the arms run."""
    half = 2.62
    out = [box(-1.0, -half, -2.2, 1.3, half, 2.2, M_SLATE), box(1.3, -half, -1.5, 1.6, half, 1.5, M_STEEL, ("east", "north", "south")),
           box(-1.5, -half, -1.4, -1.0, half, 1.4, M_DARK, ("west", "north", "south")), box(-1.62, -half, -0.35, -1.5, half, 0.35, M_GOLD, ("west", "north", "south")),
           box(0.75, -half, -2.35, 1.05, half, 2.35, M_RED, ("north", "south", "east", "west"))]
    if lit:
        out += [box(-0.5, -1.9, side * 2.25 - 0.12, 0.2, 1.9, side * 2.25 + 0.12, "cyan") for side in (-1, 1)]
        out += [box(1.55, -1.2, -0.5, 1.7, 1.2, 0.5, "warm", ("east",))]
    else:
        out += [box(-0.5, -0.35, side * 2.25 - 0.1, 0.2, 0.35, side * 2.25 + 0.1, M_BOLTS) for side in (-1, 1)]
    return out


def bogie():
    """What rolls in the slot, on both sides."""
    out = [box(-2, -3.4, -4.6, 2, 0.5, 4.6, M_DARK), box(-1.6, 0.5, -3.4, 1.6, 1.6, 3.4, M_RED), box(-1.9, 1.6, -2.6, 1.9, 2.2, 2.6, M_GOLD)]
    out += [box(-2.05, -0.2, side * 4.62 - 0.1, 2.05, 0.25, side * 4.62 + 0.1, "warm") for side in (-1, 1)]
    return out


def in_hand():
    """The walkway and the ring over its middle, a sixth of their size."""
    out = [box(-24, -4, -72, 24, -0.1, 72, M_DARK), box(-8, -4, -72, 8, 0, 72, M_RIBS, TOP)]
    out += [box(side * 16 - 7.5, -4, -72, side * 16 + 7.5, 0, 72, M_SLATE, TOP) for side in (-1, 1)]
    out += [box(side * 21 - 0.8, -4, -70, side * 21 + 0.8, 0.4, 70, "cyan", TOP) for side in (-1, 1)]
    out += [box(-22, -4, side * 69 - 1.2, 22, 0.5, side * 69 + 1.2, "warm", TOP) for side in (-1, 1)]
    r1, r2 = MIDDLE - 2.4, MIDDLE + 2.4
    for i in range(int(HEIGHT + r2) + 1):
        y = i + 0.5 - HEIGHT
        wide = math.sqrt(max(0, r2 * r2 - y * y))
        hole = math.sqrt(max(0, r1 * r1 - y * y))
        spans = [(-wide, wide)] if hole == 0 else [(-wide, -hole), (hole, wide)]
        for a, b in spans:
            if b - a > 0.2:
                out.append(box(a, i, -4, b, i + 1, 4, M_RED if i % 6 == 3 else M_STEEL))
    for one in out:
        for end in ("from", "to"):
            one[end] = [round(8 + one[end][0] / 6, 3), round(4 + one[end][1] / 6, 3), round(8 + one[end][2] / 6, 3)]
    return out


def main():
    for x in range(3):
        for kind in ("", "in", "out", "lit"):
            model(f"floor_{x}" + (f"_{kind}" if kind else ""), cell(x, kind), ambientocclusion=False)
    model("segment", segment(False))
    model("segment_lit", segment(True))
    model("bogie", bogie())
    model("mount", [box(-0.9, -1.5, -1.5, 0.6, 1.5, 1.5, M_BOLTS), box(-1.5, -1, -1, -0.9, 1, 1, M_GOLD)])
    model("long_upper", bone(0.55 * 16, 1.7, 1.5, M_RED))
    model("long_fore", bone(0.55 * 16, 1.3, 1.2, M_BAND))
    model("short_upper", bone(0.48 * 16, 1.5, 1.4, M_RED))
    model("short_fore", bone(0.48 * 16, 1.2, 1.1, M_BAND))
    model("clamp", [box(-0.8, -0.8, -0.8, 0.8, 0.8, 0.8, M_GOLD), box(-2.2, -0.5, 0.5, 2.2, 0.5, 1.2, M_STEEL), box(-0.3, 0.5, 0.6, 0.3, 0.7, 1.1, "cyan")])
    model("finger", [box(-0.35, -0.6, 0.2, 0.35, 0.6, 1.7, M_DARK), box(-0.5, -0.45, 1.3, 0.5, 0.45, 1.8, M_GOLD)])
    model("item", in_hand(), parent="minecraft:block/block", ambientocclusion=False, display={"gui": {"rotation": [30, 215, 0], "scale": [0.68, 0.68, 0.68]},
                                                                                             "fixed": {"rotation": [0, 90, 0], "scale": [0.8, 0.8, 0.8]}})


if __name__ == "__main__":
    main()
