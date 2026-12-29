"""The suit-up platform of the workshop: its block models and their textures. PlatformParts says where each one goes.

In the colours of the other blocks of the base: dark steel, cyan light, arms in dark steel and worn red with gold joints. Models are around their own origin, in pixels, 16 to a block; the
floor is a quarter of 2.5 blocks, turned four times. Its height 0 is what one walks on. Only writes its own files.
Usage: python tools/gen_platform.py
"""
import math

from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade

NAME = "platform"
SLATE, DARK, IRON, RED, GOLD, STEEL, CYAN, WARM = (rgba(c) for c in ("#3E444C", "#1B1D21", "#59616B", "#7E2B26", "#B98A3C", "#8B939C", "#4CCBFF", "#FFA02E"))
SIDES = ("north", "south", "east", "west", "up", "down")
HALF, HATCH, HATCH_HALF = 40, 31.5, 6.5            # PlatformRig has the same, in blocks
GROOVE = (24, 30.4)                                 # the ring: from there to there
STRIP = (31, 39, 24)                                # of the glass and its three sisters: near, far, half its length
SLAB = 2


# ---------------------------------------------------------------------------------------------------- textures

def plate(c, x, y, x0, y0, x1, y1, seed):
    """Brushed, a lit edge on two sides and a dark one on the others."""
    c = shade(c, 0.95 + 0.07 * noise(x // 5, y, seed) + 0.03 * noise(x, y, seed + 1))
    if x == x0 or y == y0:
        return shade(c, 1.22)
    return shade(c, 0.66) if x == x1 or y == y1 else c


def floor(x, y):
    """A quarter from above, two texels to a pixel, the middle of the platform at 0, 0: plates cut by rays and rings, not by squares."""
    px, py = (x + 0.5) / 2, (y + 0.5) / 2
    far, turn = math.hypot(px, py), math.degrees(math.atan2(py, px))
    c = shade(SLATE, 0.94 + 0.05 * noise(int(far * 2), int(turn / 3), 810) + 0.03 * noise(x, y, 811))
    if far < GROOVE[0]:
        sector = min(turn % 30, 30 - turn % 30) * math.pi / 180 * far
        if abs(far - 13) < 0.3 or far > 13 and sector < 0.3:
            return shade(c, 0.55)
        if far > 13 and 0.3 <= sector < 0.75:
            return shade(c, 1.16)
        return shade(c, 1.12) if far < 13 else c
    if far < GROOVE[1] + 1.2:
        return shade(STEEL, 0.75 + 0.06 * noise(x, y, 812))
    if abs(px - py) < 0.3 or max(px, py) > HALF - 1:
        return shade(c, 0.6)
    if min(abs(px - 24.5), abs(py - 24.5)) < 0.3:
        return shade(c, 0.6)
    return shade(c, 0.88)


def metal(x, y):
    """Four squares of 16: slate, dark, steel, worn red; below: gold, dark steel with a red band, ribs, bolts."""
    u, v = x % 16, y % 16
    c = ((SLATE, DARK, STEEL, RED), (GOLD, IRON, DARK, STEEL))[y // 16][x // 16]
    c = plate(c, u, v, 0, 0, 15, 15, 820 + x // 16 + 4 * (y // 16))
    if (x // 16, y // 16) == (3, 0) and noise(x // 2, y, 830) > 0.62:       # the paint has gone there
        c = shade(IRON, 1.05)
    if y // 16 == 1:
        if x // 16 == 1 and 6 <= v <= 8:
            c = shade(RED, 1.1 if v == 6 else 0.9)
        if x // 16 == 2:
            c = shade(DARK, 1.5 if v % 3 == 0 else 0.8)
        if x // 16 == 3 and (u in (3, 12) and v in (3, 12)):
            c = shade(DARK, 0.9)
    return c


def light(x, y):
    return CYAN if x < 8 else WARM


def glass(x, y):
    if x in (0, 31) or y in (0, 15):
        return (150, 190, 185, 150)
    return (205, 240, 232, 92) if (x + y) % 22 in (3, 4, 5, 8) else (150, 205, 195, 38)


# ---------------------------------------------------------------------------------------------------- models

def uv(cell):
    """One of the squares of the metal."""
    x, y = cell % 4 * 4, cell // 4 * 8
    return [x + 0.02, y + 0.04, x + 3.98, y + 7.96], "#metal"


M_SLATE, M_DARK, M_STEEL, M_RED, M_GOLD, M_BAND, M_RIBS, M_BOLTS = range(8)
LIT = {"cyan": ([1, 1, 7, 15], "#light"), "warm": ([9, 1, 15, 15], "#light")}


def box(x1, y1, z1, x2, y2, z2, skin, only=SIDES, **faces):
    what = LIT[skin] if isinstance(skin, str) else uv(skin)
    out = {"from": [round(v, 3) for v in (x1, y1, z1)], "to": [round(v, 3) for v in (x2, y2, z2)],
           "faces": {side: {"uv": (faces.get(side) or what)[0], "texture": (faces.get(side) or what)[1]} for side in only}}
    if isinstance(skin, str):
        out["light_emission"] = 15
    return out


def model(name, elements, dx=0, dz=0, dy=0, **more):
    """May only reach from -16 to 32: what is wider is set aside by that much, and PlatformParts sets it back."""
    for one in elements:
        for end in ("from", "to"):
            one[end] = [round(one[end][0] + dx, 3), round(one[end][1] + dy, 3), round(one[end][2] + dz, 3)]
            assert all(-16 <= v <= 32 for v in one[end]), (name, one[end])
    dump(ASSETS / "models" / "block" / NAME / f"{name}.json",
         {**more, "textures": {"particle": f"mcu:block/{NAME}_metal", "metal": f"mcu:block/{NAME}_metal", "floor": f"mcu:block/{NAME}_floor", "light": f"mcu:block/{NAME}_light",
                       "glass": f"mcu:block/{NAME}_glass"}, "elements": elements})


def spans(z, inside):
    """Runs along x of that row that are inside, a pixel at a time."""
    out, start = [], None
    for x in range(HALF + 1):
        yes = x < HALF and inside(x + 0.5, z + 0.5)
        if yes and start is None:
            start = x
        if not yes and start is not None:
            out.append((start, x))
            start = None
    return out


def merged(inside):
    """The same area in few boxes: rows that are alike go together."""
    done, open_ = [], {}
    for z in range(HALF + 1):
        now = spans(z, inside) if z < HALF else []
        for run in list(open_):
            if run not in now:
                done.append((run[0], open_.pop(run), run[1], z))
        for run in now:
            open_.setdefault(run, z)
    return done


def hole(x, z):
    """What the quarter leaves to others: the hatch, and half a strip along each edge."""
    hatch = abs(x - HATCH) < HATCH_HALF and abs(z - HATCH) < HATCH_HALF
    return hatch or STRIP[0] < z < STRIP[1] and x < STRIP[2] or STRIP[0] < x < STRIP[1] and z < STRIP[2]


def top(x1, z1, x2, z2, y):
    return box(x1, y - SLAB, z1, x2, y, z2, M_DARK, ("up",), up=([x1 / 4, z1 / 4, x2 / 4, z2 / 4], "#floor"))


def quarter():
    ring = lambda x, z: GROOVE[0] <= math.hypot(x, z) < GROOVE[1]
    out = [top(*b, 0) for b in merged(lambda x, z: not ring(x, z) and not hole(x, z) and math.hypot(x, z) > 9)]
    # The groove is deep enough for the arms; its walls are the only sides that show.
    for x1, z1, x2, z2 in merged(ring):
        out.append(box(x1, -7, z1, x2, -6, z2, M_DARK, ("up",)))
    for z in range(HALF):
        for x1, x2 in spans(z, ring):
            out += [box(x1 - 0.02, -6, z, x1, 0, z + 1, M_DARK, ("east",)), box(x2, -6, z, x2 + 0.02, 0, z + 1, M_DARK, ("west",))]
            out += [box(z, -6, x1 - 0.02, z + 1, 0, x1, M_DARK, ("south",)), box(z, -6, x2, z + 1, 0, x2 + 0.02, M_DARK, ("north",))]
    # Fine light: a line round the ring, one out to each corner; warm lamps beside the hatches.
    for i in range(14):
        a = math.radians(90 / 14 * (i + 0.5))
        x, z = 31.2 * math.cos(a), 31.2 * math.sin(a)
        if not hole(x, z) and not any(hole(x + dx, z + dz) for dx in (-0.8, 0.8) for dz in (-0.8, 0.8)):
            out.append(box(x - 0.5, -1, z - 0.5, x + 0.5, 0.05, z + 0.5, "cyan", ("up",)))
    for x, z in ((25.6, 39.35), (39.35, 25.6)):
        wide, deep = (1.6, 0.3) if z > x else (0.3, 1.6)
        out.append(box(x - wide, -1, z - deep, x + wide, 0.06, z + deep, "warm", ("up",)))
    for side in ("south", "east"):
        a = (0, -SLAB, HALF, HALF, 0, HALF) if side == "south" else (HALF, -SLAB, 0, HALF, 0, HALF)
        out.append(box(*a, M_STEEL, (side,)))
    # The pit under the hatch, its walls dark.
    lo, hi = HATCH - HATCH_HALF, HATCH + HATCH_HALF
    out += [box(lo, -16, lo, hi, -15.6, hi, M_RIBS, ("up",)), box(lo - 0.1, -16, lo, lo, 0, hi, M_RIBS, ("east",)), box(hi, -16, lo, hi + 0.1, 0, hi, M_RIBS, ("west",)),
            box(lo, -16, lo - 0.1, hi, 0, lo, M_RIBS, ("south",)), box(lo, -16, hi, hi, 0, hi + 0.1, M_RIBS, ("north",))]
    return out


def strip(glazed):
    """Along the edge towards +z. With glass: a lit tray, a hand deep."""
    near, far, half = STRIP
    if not glazed:
        out = [box(-half + i * 12, -SLAB, near, -half + i * 12 + 12, 0, far, M_SLATE, ("up",)) for i in range(4)]
        return out + [box(-9, -1, far - 1.4, 9, 0.05, far - 0.9, "cyan", ("up",))]
    out = [box(-half, -11, near, half, -10.5, far, M_DARK, ("up",)), box(-half, -11, near - 0.1, half, 0, near, M_DARK, ("south",)), box(-half, -11, far, half, 0, far + 0.1, M_DARK, ("north",)),
           box(-half, -11, near, -half + 0.1, 0, far, M_DARK, ("east",)), box(half - 0.1, -11, near, half, 0, far, M_DARK, ("west",))]
    out += [box(-half, -1.6, near + 0.02, half, -1.2, near + 0.3, "cyan", ("south", "up", "down")), box(-half, -1.6, far - 0.3, half, -1.2, far - 0.02, "cyan", ("north", "up", "down"))]
    out += [box(x - 0.25, -0.7, near, x + 0.25, 0.04, far, M_STEEL, ("up", "east", "west")) for x in (-half + 0.25, -12, 0, 12, half - 0.25)]
    pane = ([0, 0, 16, 16], "#glass")
    return out + [box(-half + i * 12 + 0.5, -0.5, near, -half + i * 12 + 11.5, -0.1, far, M_DARK, ("up",), up=pane) for i in range(4)]


def disc():
    """Where one stands: two soles between gold lips, a thin round of light."""
    out = []
    for z in range(-9, 9):
        half = max((x for x in range(1, 11) if math.hypot(x - 0.5, z + 0.5) <= 9.6), default=0)
        if half:
            out.append(box(-half, -SLAB, z, half, 0.02, z + 1, M_SLATE, ("up",)))
    for i in range(32):
        a = math.pi * 2 * (i + 0.5) / 32
        x, z = 8.6 * math.cos(a), 8.6 * math.sin(a)
        out.append(box(x - 0.45, -1, z - 0.45, x + 0.45, 0.07, z + 0.45, "cyan", ("up",)))
    for side in (-1, 1):
        x = side * 2
        out += [box(x - 1.7, -1, -3.4, x + 1.7, 0.05, 3, M_GOLD, ("up",)), box(x - 1.3, -1, -3, x + 1.3, 0.08, 2.6, M_RIBS, ("up",))]
    return out


def arc(half, r1, r2, y1, y2, skin, only, row=1.0):
    """A piece of the ring around +x, by rows that touch and never overlap."""
    out, end = [], r2 * math.sin(math.radians(half))
    count = max(1, round(2 * end / row))
    for i in range(count):
        z1, z2 = (-end + 2 * end * (i + k) / count for k in (0, 1))
        z = (z1 + z2) / 2
        x1, x2 = max(math.sqrt(r1 * r1 - z * z), abs(z) / math.tan(math.radians(half))), math.sqrt(r2 * r2 - z * z)
        if x2 - x1 > 0.1:
            out.append(box(x1, y1, z1, x2, y2, z2, skin, only))
    return out


def skirts(half):
    """Shut both ends of a cover, along the radius it ends at, or one would see the foot of an arm under it."""
    out, a = [], math.radians(half)
    first, last = GROOVE[0] + 0.2, GROOVE[1] - 0.2
    for side in (-1, 1):
        for i in range(12):
            r1, r2 = (first + (last - first) * (i + k) / 12 for k in (0, 1))
            z1, z2 = sorted((side * (r1 * math.sin(a) - 0.7), side * (r1 * math.sin(a) - 0.1)))
            out.append(box(r1 * math.cos(a), -6, z1, r2 * math.cos(a) + 0.02, -0.6, z2, M_DARK, ("north", "south", "east", "west")))
    return out


def iron(long, wide, thick):
    """The same bone in bare iron: ribs, bolts, and a chain that hangs under it."""
    w, h = wide / 2, thick / 2
    out = [box(-w, -h, 1.2, w, h, long - 1, M_RIBS), box(-w - 0.4, -h - 0.4, -1.4, w + 0.4, h + 0.4, 1.4, M_BOLTS), box(-w - 0.8, -0.7, -0.7, w + 0.8, 0.7, 0.7, M_DARK)]
    out += [box(-w - 0.2, -h - 0.2, z, w + 0.2, h + 0.2, z + 1.6, M_BOLTS) for z in (long * 0.3, long * 0.68)]
    links = int((long - 4) / 1.3)
    for i in range(links):
        z, low = 2 + i * 1.3, -h - 0.5 - 1.5 * math.sin(math.pi * (i + 0.5) / links)
        a, b = (0.5, 0.16) if i % 2 else (0.16, 0.5)
        out.append(box(-a, low - b, z, a, low + b, z + 1.5, M_STEEL))
    return out


def bone(long, wide, thick, skin):
    """From one joint to the next, along +z: the bone, its band, the round of its joint, a piston and two cables on its back."""
    w, h = wide / 2, thick / 2
    out = [box(-w, -h, 1.2, w, h, long - 1, skin), box(-w - 0.15, -h - 0.15, long * 0.32, w + 0.15, h + 0.15, long * 0.32 + 1.2, M_GOLD),
           box(-w - 0.35, -h - 0.35, -1.25, w + 0.35, h + 0.35, 1.25, M_GOLD), box(-w - 0.6, -0.55, -0.55, w + 0.6, 0.55, 0.55, M_STEEL),
           box(-0.3, h + 0.15, 2, 0.3, h + 0.75, long * 0.6, M_STEEL), box(-0.18, h + 0.27, long * 0.6, 0.18, h + 0.63, long * 0.85, M_BOLTS)]
    for side in (-1, 1):
        out.append(box(side * w * 0.8 - 0.16, h, 1.5, side * w * 0.8 + 0.16, h + 0.34, long - 1.5, M_DARK, ("up", "east", "west", "north", "south")))
    return out


def moving():
    h = HATCH_HALF
    leaf = [box(0, -1, -h + 0.05, h, -0.02, h - 0.05, M_SLATE), box(0.02, -0.5, -h + 0.6, 0.4, 0.05, h - 0.6, "cyan", ("up",)), box(h - 1.6, -0.5, -h + 1, h - 0.8, 0.05, h - 1, M_GOLD, ("up",))]
    rack = [box(-4.6, -0.8, -4.6, 4.6, 0, 4.6, M_STEEL), box(-3.4, -0.4, -3.4, 3.4, 0.05, 3.4, M_RIBS, ("up",)), box(-1.1, -14, -1.1, 1.1, -0.8, 1.1, M_RED)]
    rack += [box(x - 0.3, -0.5, z - 0.3, x + 0.3, 0.12, z + 0.3, "warm") for x in (-4, 4) for z in (-4, 4)]
    model("leaf", leaf)
    model("rack", rack)
    model("cover", arc(28, GROOVE[0] + 0.2, GROOVE[1] - 0.2, -0.6, -0.12, M_STEEL, ("up", "north", "south", "east", "west"))
          + arc(26, 27, 27.4, -0.6, 0.0, "cyan", ("up",)) + skirts(28))
    model("runner", arc(13, 26.8, 27.6, -4.6, -4.3, "cyan", ("up", "east", "west")))
    model("carriage", [box(-2.2, -1.6, -2.4, 2.2, -0.4, 2.4, M_DARK), box(-1.7, -0.4, -1.7, 1.7, 0.9, 1.7, M_RED), box(-1.2, 0.9, -1.2, 1.2, 1.4, 1.2, M_GOLD),
                       box(2.2, -1.3, -0.9, 2.35, -0.8, 0.9, "cyan", ("east",)), box(-2.35, -1.3, -0.9, -2.2, -0.8, 0.9, "cyan", ("west",))])
    model("carrier_upper", bone(1.28 * 16, 2.3, 2.1, M_RED))
    model("carrier_fore", bone(1.28 * 16, 1.8, 1.6, M_BAND))
    model("tool_upper", bone(1.12 * 16, 1.6, 1.5, M_RED))
    model("tool_fore", bone(1.12 * 16, 1.2, 1.2, M_BAND))
    model("clamp", [box(-1.1, -1, -1.1, 1.1, 1, 1.1, M_GOLD), box(-3.2, -0.7, 0.9, 3.2, 0.7, 1.9, M_STEEL), box(-0.4, 0.7, 1, 0.4, 0.95, 1.6, "cyan")])
    model("finger", [box(-0.45, -0.8, 0.2, 0.45, 0.8, 3.2, M_DARK), box(-1.0, -0.6, 2.4, -0.45, 0.6, 3.2, M_GOLD)])
    long = 0.3 * 16
    model("driver", [box(-0.8, -0.8, -0.8, 0.8, 0.8, 0.8, M_GOLD), box(-0.6, -0.6, 0.8, 0.6, 0.6, 2.6, M_RED), box(-0.65, 0.1, 1.4, 0.65, 0.4, 1.7, "cyan")])
    model("bit", [box(-0.45, -0.45, 2.6, 0.45, 0.45, 3.2, M_GOLD), box(-0.7, -0.14, 2.8, 0.7, 0.14, 3.1, M_STEEL), box(-0.16, -0.16, 3.2, 0.16, 0.16, long, M_STEEL)])
    model("welder", [box(-0.8, -0.8, -0.8, 0.8, 0.8, 0.8, M_GOLD), box(-0.5, -0.5, 0.8, 0.5, 0.5, 3, M_DARK), box(-0.75, -0.75, 2.2, 0.75, 0.75, 2.6, M_STEEL),
                     box(-0.2, -0.2, 3, 0.2, 0.2, long - 0.3, M_GOLD), box(-0.12, -0.12, long - 0.3, 0.12, 0.12, long, "warm")])
    model("rough_carrier_upper", iron(1.28 * 16, 2.4, 2.2))
    model("rough_carrier_fore", iron(1.28 * 16, 1.9, 1.7))
    model("rough_tool_upper", iron(1.12 * 16, 1.8, 1.6))
    model("rough_tool_fore", iron(1.12 * 16, 1.4, 1.3))
    model("rough_clamp", [box(-1.3, -1.2, -1.3, 1.3, 1.2, 1.3, M_BOLTS), box(-3.3, -0.9, 0.9, 3.3, 0.9, 2, M_RIBS), box(-0.7, 0.9, 1, 0.7, 1.5, 1.9, M_GOLD)])
    # A long wrench across the hand, that goes round; a torch with its bottle.
    model("rough_driver", [box(-1, -1, -1, 1, 1, 1, M_BOLTS), box(-0.5, -0.5, 1, 0.5, 0.5, 3.2, M_RIBS)])
    model("rough_bit", [box(-0.8, -0.8, 3.2, 0.8, 0.8, long, M_STEEL), box(-3, -0.35, 3.5, 3, 0.35, 4.1, M_DARK), box(-3.4, -0.6, 3.3, -2.6, 0.6, 4.3, M_GOLD)])
    model("rough_welder", [box(-1, -1, -1, 1, 1, 1, M_BOLTS), box(-0.6, -0.6, 1, 0.6, 0.6, long - 0.8, M_DARK), box(-0.9, 0.7, -0.4, 0.9, 2.5, 3.4, M_GOLD),
                           box(-0.3, -0.3, long - 0.8, 0.3, 0.3, long, "warm")])


def casing():
    """One block of it, seen from under the floor or from beyond its edge."""
    out = box(0, 0, 0, 16, 16, 16, M_DARK, ("north", "south", "east", "west", "down"))
    for side, face in out["faces"].items():
        face["cullface"] = side
    return [out]


def in_hand():
    """All of the floor at rest, a fifth of its size: only what one sees from above."""
    out = [box(-HALF, -9, -HALF, HALF, -7, HALF, M_DARK), *(box(-HALF, -7, z1, HALF, -0.1, z2, M_STEEL, (side,)) for side, z1, z2 in (("north", -HALF, HALF), ("south", -HALF, HALF))),
           *(box(x1, -7, -HALF, x2, -0.1, HALF, M_STEEL, (side,)) for side, x1, x2 in (("west", -HALF, HALF), ("east", -HALF, HALF)))]
    for i in range(4):
        shut = [box(HATCH - HATCH_HALF, -1, HATCH - HATCH_HALF, HATCH + HATCH_HALF, -0.02, HATCH + HATCH_HALF, M_SLATE, ("up",))]
        for one in quarter() + strip(i == 2) + shut:
            if "up" not in one["faces"] or one["to"][1] < -11:
                continue
            (x1, y1, z1), (x2, y2, z2) = one["from"], one["to"]
            for _ in range(i):
                x1, z1, x2, z2 = -z2, x1, -z1, x2
            out.append({**one, "from": [x1, y1, z1], "to": [x2, y2, z2], "faces": {"up": {**one["faces"]["up"], **({"rotation": 90 * i} if i else {})}}})
    out += disc()
    for one in out:
        for end in ("from", "to"):
            one[end] = [round(8 + one[end][0] / 5, 3), round(8 + one[end][1] / 5, 3), round(8 + one[end][2] / 5, 3)]
    return out


def main():
    write_png(TEX / "block" / f"{NAME}_floor.png", 128, 128, floor)
    write_png(TEX / "block" / f"{NAME}_metal.png", 64, 32, metal)
    write_png(TEX / "block" / f"{NAME}_light.png", 16, 16, light)
    write_png(TEX / "block" / f"{NAME}_glass.png", 32, 16, glass)
    # These four are also what the blocks of the floor look like: a block up, for what one walks on to be the top of theirs.
    still = {"dy": 16, "ambientocclusion": False}
    model("floor", quarter(), -8, -8, **still)
    model("inlay", strip(False), 8, -8, **still)
    model("tray", strip(True), 8, -8, **still)
    model("disc", disc(), 8, 8, **still)
    model("casing", casing(), ambientocclusion=False)
    model("item", in_hand(), parent="minecraft:block/block", ambientocclusion=False, display={"gui": {"rotation": [48, 215, 0], "scale": [0.72, 0.72, 0.72]},
                                                                                             "fixed": {"rotation": [-90, 0, 0], "scale": [0.8, 0.8, 0.8]}})
    moving()


if __name__ == "__main__":
    main()
