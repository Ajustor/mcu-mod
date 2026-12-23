"""What brings a suit to its owner: the Mark V suitcase and the Mark VII pod with its bracelets.

Outputs: item models (closed, open), their textures, item definitions for the models no item owns, the bracelets'
icon and the triangular reactor of the Mark VI.
Usage: python tools/gen_carriers.py
"""
import math

from gen_hero_assets import ASSETS, TEX, dump, six
from gen_phase2_assets import Sprite
from gen_placeholder_textures import CLEAR, PAL, rgba, write_png
from gen_shield_model import box, t
from gen_suit_textures import metal, shade

GLOW = rgba(PAL["iron_man"]["arc_core"])
RED5, SILVER, GREY = (rgba(PAL["mark5"][k]) for k in ("red", "silver", "case"))
RED7, GOLD7, POD = (rgba(PAL["mark7"][k]) for k in ("red", "gold", "pod"))


def framed(colour, x, y, x0, y0, x1, y1, seed):
    """Metal panel with a lit top edge and dark borders."""
    c = metal(colour, x, y, seed, 0.06)
    if y == y0:
        return shade(c, 1.25)
    return shade(c, 0.62) if x in (x0, x1) or y == y1 else c


def textures():
    def case(x, y):
        """Top half: the big sides. Bottom left: edges. Bottom right: inside, red plates around a light."""
        if y < 20:
            if 11 <= x <= 20 and y < 20:                                    # red band down the middle
                return framed(RED5, x, y, 11, 0, 20, 19, 1)
            if x in (3, 28) and y in (3, 16):
                return shade(SILVER, 1.2)
            return framed(SILVER, x, y, 0 if x < 11 else 21, 0, 10 if x < 11 else 31, 19, 2)
        if x < 16:
            return shade(GREY, 0.7) if y in (20, 31) or x in (0, 15) else metal(GREY, x, y, 3, 0.08)
        d = math.hypot(x - 23.5, y - 25.5)
        if d < 2:
            return GLOW
        return framed(RED5 if (x // 4 + y // 4) % 2 else GREY, x, y, x // 4 * 4, y // 4 * 4, x // 4 * 4 + 3, y // 4 * 4 + 3, 4)

    def pod(x, y):
        """Left: hull with a red spine and gold seams. Top right: inside. Bottom right: nozzle."""
        if x < 16:
            if x in (7, 8):
                return metal(RED7, x, y, 5, 0.06)
            if y % 11 == 5:
                return shade(GOLD7, 0.95)
            return framed(POD if y % 11 < 5 else shade(POD, 0.86), x, y, 0, 0, 15, 31, 6)
        if y < 16:
            return GLOW if x in (23, 24) and 3 < y < 13 else metal((46, 50, 56, 255), x, y, 7, 0.1)
        d = math.hypot(x - 23.5, y - 23.5)
        return GLOW if d < 3 else shade(GLOW, 0.6) if d < 5 else (30, 32, 36, 255)

    write_png(TEX / "item" / "mark5_case.png", 32, 32, case)
    write_png(TEX / "item" / "mark7_pod.png", 32, 32, pod)
    red44, gold44 = rgba(PAL["mark44"]["red"]), rgba(PAL["mark44"]["gold"])

    def veronica(x, y):
        """The same shell in the colours of the Hulkbuster, with warning stripes."""
        if x >= 16:
            return pod(x, y)
        if 13 <= y <= 17:
            return gold44 if (x + y) // 3 % 2 else (34, 36, 40, 255)
        return framed(red44 if y % 11 < 6 else shade(red44, 0.8), x, y, 0, 0, 15, 31, 8)
    write_png(TEX / "item" / "mark44_pod.png", 32, 32, veronica)

    def triangle(x, y):
        """Point down, like the frame on the Mark VI's chest."""
        u, v = abs(x - 15.5), y - 4
        if v < 0 or v > 24:
            return CLEAR
        edge = min((24 - v) * 0.62 - u, v)
        if edge < 0:
            return CLEAR
        return (200, 240, 255, 200) if edge < 2.2 else (120, 200, 230, 130) if edge < 4 else (255, 255, 255, 255)
    write_png(TEX / "entity" / "p1_arc_reactor_triangle_emissive.png", 32, 32, triangle)


SIDE, EDGE, INSIDE = ((0, 0, 16, 10), "#case"), ((0, 10, 8, 16), "#case"), ((8, 10, 16, 16), "#case")
HULL, INNER, NOZZLE = ((0, 0, 8, 16), "#pod"), ((8, 0, 16, 8), "#pod"), ((8, 8, 16, 16), "#pod")


def case_models():
    tex = {"particle": "mcu:item/mark5_case", "case": "mcu:item/mark5_case"}
    edges = {f: EDGE for f in ("east", "west", "up", "down")}
    metal_box = six(*EDGE)
    shut = [
        box(1, 2, 6, 15, 12, 10, {**edges, "north": SIDE, "south": SIDE}),
        box(0.7, 6.8, 5.7, 15.3, 7.2, 10.3, metal_box),                         # seam
        box(5, 12, 7.4, 5.8, 13.6, 8.6, metal_box), box(10.2, 12, 7.4, 11, 13.6, 8.6, metal_box),
        box(5, 13.6, 7.4, 11, 14.4, 8.6, metal_box),                            # handle
        box(7.2, 10.6, 5.6, 8.8, 11.6, 10.4, six((11, 12, 12, 13), "#case")),   # lock, lit
    ]
    display = {
        "thirdperson_righthand": t([0, 90, 0], [0, -4.5, 1], 0.85),
        "firstperson_righthand": t([0, 80, 0], [1, 0.5, 0], 0.6),
        "gui": t([15, 25, 0], [0, 0.4, 0], 0.95),
        "ground": t([0, 0, 0], [0, 2, 0], 0.6),
        "fixed": t([0, 180, 0], [0, 0, 0], 0.9),
    }
    dump(ASSETS / "models" / "item" / "mark5_case.json", {"textures": tex, "elements": shut, "display": display})
    # Lying open like a book, hinge across the middle, what is left of the suit in both halves.
    half = {**{f: EDGE for f in ("north", "south", "east", "west")}, "down": SIDE, "up": INSIDE}
    spread = [box(1, 0, -2.2, 15, 2, 7.8, half), box(1, 0, 8.2, 15, 2, 18.2, half), box(2, 0.6, 7.6, 14, 1.4, 8.4, metal_box)]
    for z in (0, 10.4):
        spread += [box(2.5, 2, z, 6.5, 3, z + 5.6, six(*INSIDE)), box(9.5, 2, z, 13.5, 3, z + 5.6, six(*INSIDE))]
    dump(ASSETS / "models" / "item" / "mark5_case_open.json", {"textures": tex, "elements": spread})


def pod_models():
    """A capsule one block high, drawn about 2.4 times bigger, thrusters down."""
    tex = {"particle": "mcu:item/mark7_pod", "pod": "mcu:item/mark7_pod"}
    rings = [(0.8, 2.0, 2.6), (2.0, 4.0, 3.4), (4.0, 12.0, 4.0), (12.0, 14.0, 3.3), (14.0, 15.2, 2.2), (15.2, 15.8, 1.0)]

    def hull(y1, y2, faces=None):
        v1, v2 = 16 - y2, 16 - y1
        side = ((0, v1, 8, v2), "#pod")
        return {**{f: side for f in ("north", "south", "east", "west")}, "up": HULL, "down": HULL, **(faces or {})}

    shut = [box(8 - r, a, 8 - r, 8 + r, b, 8 + r, hull(a, b)) for a, b, r in rings]
    # Bevelled corners: a second, narrower but deeper prism.
    shut += [box(8 - r * 0.6, a + 0.1, 8 - r - 0.5, 8 + r * 0.6, b - 0.1, 8 + r + 0.5, hull(a, b)) for a, b, r in rings[1:4]]
    shut += [box(8 - r - 0.5, a + 0.1, 8 - r * 0.6, 8 + r + 0.5, b - 0.1, 8 + r * 0.6, hull(a, b)) for a, b, r in rings[1:4]]
    fins = [box(x - 0.6, 0.4, z - 0.6, x + 0.6, 3.4, z + 0.6, {**six(*HULL), "down": NOZZLE}) for x in (4.6, 11.4) for z in (4.6, 11.4)]
    base = [box(6, 0, 6, 10, 0.8, 10, {**six(*INNER), "down": NOZZLE})]
    dump(ASSETS / "models" / "item" / "mark7_pod.json", {"textures": tex, "elements": shut + fins + base})
    parted = list(fins) + base
    for sign in (-1, 1):
        for a, b, r in rings[:5]:
            x1, x2 = (8 - r - 3.4, 8 - 3.4) if sign < 0 else (8 + 3.4, 8 + r + 3.4)
            parted.append(box(x1, a, 8 - r, x2, b, 8 + r, hull(a, b, {"east" if sign < 0 else "west": INNER})))
    parted.append(box(4.4, 0.6, 6.5, 11.6, 1.2, 9.5, six(*INNER)))              # rail between both halves
    dump(ASSETS / "models" / "item" / "mark7_pod_open.json", {"textures": tex, "elements": parted})
    for state in ("", "_open"):
        dump(ASSETS / "models" / "item" / f"mark44_pod{state}.json", {"parent": f"mcu:item/mark7_pod{state}",
             "textures": {"particle": "mcu:item/mark44_pod", "pod": "mcu:item/mark44_pod"}})


def definitions():
    """Models worn by an entity only: no item of ours carries them, hence no datagen."""
    for name in ("mark5_case_open", "mark7_pod", "mark7_pod_open", "mark44_pod", "mark44_pod_open"):
        dump(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"mcu:item/{name}"}})


def bracelets():
    steel, dark, gold, red = "#9AA1A8", "#3A3F45", PAL["mark7"]["gold"], PAL["mark7"]["red"]
    s = Sprite()
    for cx, cy in ((21, 11), (11, 21)):
        s.disc(cx, cy, 9, steel, 5.6).disc(cx, cy, 7.6, dark, 6.8)
        s.poly([(cx - 4, cy - 10), (cx + 4, cy - 10), (cx + 4, cy - 4.5), (cx - 4, cy - 4.5)], red)
        s.poly([(cx - 3, cy - 9), (cx + 3, cy - 9), (cx + 3, cy - 8), (cx - 3, cy - 8)], gold).disc(cx, cy - 6.4, 1.5, PAL["iron_man"]["arc_core"])
    s.save("mark7_bracelets")


def beacon():
    s = Sprite()
    s.poly([(7, 11), (25, 11), (27, 29), (5, 29)], PAL["mark44"]["red"]).poly([(9, 14), (23, 14), (24, 20), (8, 20)], "#22262B")
    s.disc(16, 24.5, 3.2, PAL["mark44"]["gold"]).disc(16, 24.5, 1.9, PAL["iron_man"]["arc_core"])
    s.line(16, 11, 16, 4, 1.6, "#9AA1A8").disc(16, 3.5, 2, PAL["iron_man"]["arc_core"])
    s.line(10, 17, 13, 17, 1, "#5FE6FF").line(13, 17, 15, 15, 1, "#5FE6FF").line(15, 15, 17, 19, 1, "#5FE6FF").line(17, 19, 22, 17, 1, "#5FE6FF")
    s.save("veronica_beacon")


if __name__ == "__main__":
    textures()
    case_models()
    pod_models()
    definitions()
    bracelets()
    beacon()
    print("carriers written to", ASSETS)
