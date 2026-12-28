"""The Suit Charging Station: block models and textures. What moves or glows on it is drawn by SuitStationRenderer.

Usage: python tools/gen_station.py
"""
from math import atan2, cos, degrees, hypot, pi, sin

from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import rgba, write_png
from gen_suit_textures import noise, shade

SIDES = ("north", "south", "east", "west", "up", "down")
# The half ring of light, seen from above: SuitStationRenderer has the same numbers.
RING = {"x": 9.2, "z": 5.2, "middle": 7.6, "low": 19.2, "high": 21.2, "pieces": 14}
LAMPS = [3.5 + 1.9 * i for i in range(5)]


# ---------------------------------------------------------------------------------------------------- textures

def bevel(c, x, y, size, light=1.3, dark=0.6):
    return shade(c, light) if x == 0 or y == 0 else shade(c, dark) if x == size - 1 or y == size - 1 else c


def floor(x, y):
    """The platform from above, 32 texels wide: a rim, a sunken ring, and where the feet go."""
    dx, dy = x - 15.5, y - 15.5
    far = hypot(dx, dy)
    c = shade(rgba("#3E444C"), 0.92 + 0.09 * noise(x, y, 701))
    if 13.2 < far < 14.4:
        c = shade(rgba("#23272C"), 1.0)
    elif 14.4 <= far < 15.2:
        c = shade(rgba("#565E68"), 1.1 if dy < 0 else 0.9)
    elif far < 13.2 and (abs(dx) < 0.6 or abs(abs(dx) - abs(dy)) < 0.8 and far > 10.5):
        c = shade(c, 0.62)
    foot = min(abs(dx - side * 4.2) / 2.9 for side in (-1, 1)), abs(dy + 0.5) / 6.6
    if max(foot) < 1:
        c = shade(rgba("#2B3036"), 1.35 if (y + (x // 2) % 2) % 3 == 0 else 0.9)
    elif max(foot) < 1.32 and foot[1] < 1.16:
        c = shade(rgba("#8A6239"), 1.0 if (x + y) % 5 else 0.7)
    if far > 15.2 and (x in (3, 28) and y in (3, 28)):
        c = shade(rgba("#8B939C"), 1.1)
    return c


def steel(x, y):
    """Dark steel, brushed, with a seam and two bolts."""
    c = shade(rgba("#59616B"), 0.93 + 0.08 * noise(x, y // 4, 702) + 0.03 * noise(x, y, 703))
    if y == 9:
        return shade(c, 0.55)
    if y == 10:
        return shade(c, 1.2)
    if (x, y) in ((3, 4), (12, 4), (3, 13), (12, 13)):
        return shade(c, 0.45)
    return bevel(c, x, y, 16)


def dark(x, y):
    c = shade(rgba("#2A2F35"), 0.9 + 0.16 * noise(x, y, 704))
    return shade(c, 0.7) if y % 4 == 3 else shade(c, 1.35) if y % 4 == 0 else c


def rubber(x, y):
    return shade(rgba("#1B1D21"), 1.5 if (x + y) % 4 == 0 else 0.9 + 0.1 * noise(x, y, 705))


def copper(x, y):
    c = shade(rgba("#C07239"), 0.94 + 0.1 * noise(x, y, 706))
    return shade(c, 0.72) if (x + y) % 5 == 4 else shade(c, 1.22) if (x + y) % 5 == 0 else c


def glass(colour, seed):
    return lambda x, y: shade(rgba(colour), 1.12 - 0.05 * abs(y % 8 - 3.5) + 0.05 * noise(x, y, seed))


def light(x, y):
    """White, to be coloured: brighter along its middle."""
    edge = max(abs(x - 3.5), abs(y - 3.5)) / 3.5
    return shade((255, 255, 255, 255), 1.0 - 0.16 * edge * edge)


# ---------------------------------------------------------------------------------------------------- models

def span(low, high):
    """Where that stretch falls on the texture, whole texels away from its edges."""
    size = min(16, high - low)
    start = low % 16
    return (start, start + size) if start + size <= 16 else (16 - size, 16)


def box(low, high, texture, sides=SIDES):
    (x0, y0, z0), (x1, y1, z1) = low, high
    u, w = span(x0, x1), span(z0, z1)
    v = span(32 - y1, 32 - y0)
    uv = {"north": (u, v), "south": (u, v), "east": (w, v), "west": (w, v), "up": (u, w), "down": (u, w)}
    return {"from": [round(n, 3) for n in low], "to": [round(n, 3) for n in high],
            "faces": {f: {"texture": f"#{texture}", "uv": [round(n, 3) for n in (uv[f][0][0], uv[f][1][0], uv[f][0][1], uv[f][1][1])]} for f in sides}}


def mirrored(low, high, texture):
    """The same on both sides."""
    return [box(low, high, texture), box((16 - high[0], *low[1:]), (16 - low[0], *high[1:]), texture)]


def slab(inset, y0, y1, texture, top=None, radius=3.0, step=0.5):
    """A plate with rounded corners, in slices."""
    size, slices = 16 - 2 * inset, []
    count = round(radius / step)
    for i in range(count):
        d = radius - (i + 0.5) * step
        cut = radius - (radius * radius - d * d) ** 0.5
        slices += [(inset + i * step, inset + (i + 1) * step, cut), (16 - inset - (i + 1) * step, 16 - inset - i * step, cut)]
    slices.append((inset + radius, inset + size - radius, 0))
    made = []
    for z0, z1, cut in slices:
        made.append(box((inset + cut, y0, z0), (16 - inset - cut, y1, z1), texture, SIDES if top is None else SIDES[:4] + ("down",)))
        if top:
            made.append(box((inset + cut, y0, z0), (16 - inset - cut, y1, z1), top, ("up",)))
    return made


def ring(low, high, near, far, texture, glow=None):
    """The half ring, piece by piece. near, far: how much it is off its line, to the inside and to the outside."""
    made, count = [], RING["pieces"]
    at = lambda i: (8 + RING["x"] * sin(pi * (i / count - 0.5)), RING["middle"] + RING["z"] * cos(pi * (i / count - 0.5)))
    for i in range(count):
        (x0, z0), (x1, z1) = at(i), at(i + 1)
        x, z, half = (x0 + x1) / 2, (z0 + z1) / 2, hypot(x1 - x0, z1 - z0) / 2 + 0.12
        made.append(box((x - half, low, z - near), (x + half, high, z + far), texture) | {
            "rotation": {"origin": [round(x, 3), round((low + high) / 2, 3), round(z, 3)], "axis": "y", "angle": round(-degrees(atan2(z1 - z0, x1 - x0)), 3)}})
        if glow:
            made[-1]["light_emission"] = glow
    return made


def socket(turn):
    """Copper around the end of a cable. turn: from the back of the block to where it is."""
    made = [((5.3, 5.3, 14.8), (10.7, 10.7, 15.5), "dark")]
    for low, high in (((5.6, 9.5), (10.4, 10.4)), ((5.6, 5.6), (10.4, 6.5)), ((5.6, 6.5), (6.5, 9.5)), ((9.5, 6.5), (10.4, 9.5))):
        made.append(((*low, 15.3), (*high, 16), "copper"))
    made.append(((6.5, 6.5, 15.4), (9.5, 9.5, 15.6), "rubber"))
    made += [((7.7, 7.7, 15.5), (8.3, 8.3, 15.95), "copper")]
    return [box(*turn(low, high), texture) for low, high, texture in made]


def back(low, high):
    return low, high


def right(low, high):                               # x = 16
    return (low[2], low[1], low[0]), (high[2], high[1], high[0])


def left(low, high):                                # x = 0
    return (16 - high[2], low[1], low[0]), (16 - low[2], high[1], high[0])


def holder(side):
    """What takes the suit by a shoulder, its left one at 0. SuitStationRenderer turns it around the end of its arm."""
    made = [((1.2, 22.4, 12.1), (3.8, 25.6, 12.9), "steel"), ((1.5, 22.8, 11.6), (3.5, 25.2, 12.1), "rubber"),
            ((1.9, 25.6, 11.9), (3.1, 27.4, 12.9), "steel"), ((1.9, 27, 9.4), (3.1, 27.8, 11.9), "steel"), ((2.1, 26.6, 9.2), (2.9, 27, 10.8), "rubber")]
    return [mirrored(*one)[side] for one in made]


def elements(lit):
    glow = {"light_emission": 15} if lit else {}
    made = slab(0.5, 0, 0.9, "dark") + slab(0, 0.9, 2.5, "steel") + slab(0.7, 2.5, 3, "steel", "floor")
    # The lamps on the front edge.
    made.append(box((3, 0.7, -0.15), (13, 2.6, 0.3), "dark"))
    for x in LAMPS:
        made.append(box((x, 0.95, -0.3), (x + 1.4, 2.35, 0), "steel"))
        made.append(box((x + 0.2, 1.15, -0.42), (x + 1.2, 2.15, 0), "glass") | glow)
    # Foot of the column.
    made += [box((3.4, 3, 12), (12.6, 4.2, 15.9), "steel"), box((4.4, 4.2, 12.6), (11.6, 5.4, 15.9), "dark")]
    made += mirrored((3.9, 4.2, 12.4), (4.5, 4.6, 13), "copper")
    # The column: rails, plates between them with copper in the gaps, ribs behind.
    made += [box((6.2, 5.4, 14), (9.8, 28.4, 15.3), "copper")] + mirrored((5.5, 5.4, 13.3), (6.3, 28.4, 15.6), "dark")
    for i in range(5):
        y = 5.7 + i * 4.55
        made += [box((6.4, y, 13), (9.6, y + 4.1, 14.1), "steel"), box((7.4, y + 0.7, 12.85), (8.6, y + 3.4, 13), "dark")]
        if i:                                       # the socket is there at the bottom
            made += [box((6.6, y + 0.3, 15.2), (9.4, y + 3.7, 15.7), "steel"), box((7.5, y + 0.9, 15.6), (8.5, y + 3.1, 16), "dark")]
    # Its head.
    made += [box((4.9, 28.4, 12.7), (11.1, 29.3, 15.9), "steel"), box((5.7, 29.3, 13.2), (10.3, 30, 15.5), "dark"), box((6.8, 28.6, 12.5), (9.2, 29.1, 12.7), "glass") | glow]
    # Two arms, for the holders.
    made += mirrored((3, 23.3, 13.5), (5.6, 24.7, 14.9), "steel") + mirrored((3.4, 23.7, 13.3), (5.2, 24.3, 13.5), "copper")
    made += mirrored((1.4, 22.7, 12.9), (3.4, 25.3, 15.1), "dark") + mirrored((1.1, 23.5, 13.4), (1.4, 24.5, 14.6), "copper")
    # The half ring: light between two rails.
    low, high = RING["low"], RING["high"]
    made += ring(low, low + 0.6, 0.45, 0.45, "steel") + ring(high - 0.6, high, 0.45, 0.45, "steel") + ring(low + 0.6, high - 0.6, 0.25, 0.25, "glass", 15 if lit else None)
    made += [box((6.7, low - 0.3, 12.7), (9.3, high + 0.3, 13.3), "dark")]
    # Its ends, open to the front so that the light is seen from there.
    made += mirrored((-1.75, low - 0.1, 6.6), (-0.65, low + 0.6, 7.7), "dark") + mirrored((-1.75, high - 0.6, 6.6), (-0.65, high + 0.1, 7.7), "dark")
    for end in mirrored((-1.45, low + 0.6, 6.8), (-0.95, high - 0.6, 7.7), "glass"):
        made.append(end | glow)
    # Where cables go: behind, and on a post on either side, with their own way to the column.
    made += socket(back) + socket(left) + socket(right)
    made += mirrored((0.2, 3, 5), (2.6, 4.4, 11), "steel") + mirrored((0.5, 4.4, 6), (2.1, 5.4, 10), "dark") + mirrored((0.9, 10.7, 6.2), (1.8, 11.2, 9.8), "steel")
    made += mirrored((2.1, 5.8, 6.4), (2.4, 9.6, 7), "steel") + mirrored((2.1, 5.8, 9), (2.4, 9.6, 9.6), "steel") + mirrored((2.1, 7.3, 7), (2.3, 8.1, 9), "copper")
    made += mirrored((0.9, 3, 11), (1.7, 3.8, 13.6), "copper") + mirrored((1.7, 3, 12.8), (3.4, 3.8, 13.6), "copper")
    return made


def main():
    block = TEX / "block"
    write_png(block / "suit_station_floor.png", 32, 32, floor)
    for name, paint in (("steel", steel), ("dark", dark), ("rubber", rubber), ("copper", copper), ("glass", glass("#1D2C33", 707)), ("glass_on", glass("#74E9FF", 708))):
        write_png(block / f"suit_station_{name}.png", 16, 16, paint)
    write_png(block / "suit_station_light.png", 8, 8, light)
    for name, lit in (("suit_station", False), ("suit_station_item", True)):
        dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {
            t: f"mcu:block/suit_station_{t}" for t in ("floor", "steel", "dark", "rubber", "copper")} | {"glass": "mcu:block/suit_station_glass" + ("_on" if lit else ""), "particle": "mcu:block/suit_station_steel"},
            "elements": elements(lit) + (holder(0) + holder(1) if lit else []), "display": {
                "gui": {"rotation": [22, 215, 0], "translation": [0, -3.6, 0], "scale": [0.46, 0.46, 0.46]},
                "ground": {"translation": [0, 1, 0], "scale": [0.2, 0.2, 0.2]}, "fixed": {"translation": [0, -4, 0], "scale": [0.42, 0.42, 0.42]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1, 0], "scale": [0.26, 0.26, 0.26]},
                "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -1, 0], "scale": [0.28, 0.28, 0.28]}, "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -1, 0], "scale": [0.28, 0.28, 0.28]}}})
    for side, name in enumerate(("left", "right")):
        dump(ASSETS / "models" / "block" / f"suit_station_{name}_holder.json", {"ambientocclusion": False, "textures": {
            t: f"mcu:block/suit_station_{t}" for t in ("steel", "rubber")} | {"particle": "mcu:block/suit_station_steel"}, "elements": holder(side)})
    dump(ASSETS / "models" / "block" / "suit_station_upper.json", {"textures": {"particle": "mcu:block/suit_station_steel"}, "elements": []})


if __name__ == "__main__":
    main()
