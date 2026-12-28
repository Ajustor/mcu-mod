"""The Arc Motor for Create, the Arc Generator and the cables: block models and their texture. For the motor also its block states, and the
recipe and loot that only load along with Create; the block states of the others come from McuModelProvider.

Usage: python tools/gen_arc_motor.py     (the reactors in them: tools/gen_reactors.py)
"""
import math

import gen_reactors
from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade

DATA = ASSETS.parent.parent / "data" / "mcu"
SIDES = ("north", "south", "east", "west", "up", "down")


# ------------------------------------------------------------------------------------------------ texture
# Every face gets a patch of its own size, two pixels a unit, with its own bevels: nothing is ever stretched.
def bevelled(colour, brushed=0.1, seed=0, light=1.28, dark=0.66):
    """A plate: light from the top left. The large ones have a groove along the edge and a rivet in each corner."""
    def px(x, y, w, h):
        c = shade(rgba(colour), 1 - brushed / 2 + brushed * noise(x // 3, y, 320 + seed))
        c = shade(c, 1.07 - 0.14 * y / h)
        if min(w, h) < 3:
            return shade(c, 1.12 if y == 0 and h > 1 else 0.86 if y == h - 1 and h > 1 else 1)
        if y == 0 or x == 0:
            return shade(c, light if y == 0 else 1.14)
        if y == h - 1 or x == w - 1:
            return shade(c, dark if y == h - 1 else 0.8)
        if min(w, h) >= 10:
            a, b = min(x, w - 1 - x), min(y, h - 1 - y)
            if (a, b) == (2, 2):
                return shade(c, 1.4)
            if (a, b) in ((2, 3), (3, 2), (3, 3)):
                return shade(c, 0.6)
            if (a == 4 and b >= 4) or (b == 4 and a >= 4):
                return shade(c, 0.74)
            if (a == 5 and b >= 5) or (b == 5 and a >= 5):
                return shade(c, 1.12)
        return c
    return px


def plain(colour, brushed, seed):
    return lambda x, y, w, h: shade(rgba(colour), 1 - brushed / 2 + brushed * noise(x, y, 340 + seed))


def wound(across):                                  # copper wire, turn upon turn
    def px(x, y, w, h):
        k, n = (x, w) if across else (y, h)
        c = shade(rgba("#C8743C"), (1.3, 0.92, 0.5)[k % 3] * (0.92 + 0.14 * noise(y if across else x, k, 351)))
        return shade(c, 0.72) if k in (0, n - 1) else c
    return px


def sheath(across):
    """Of the cables: ribs every two units, the same both ways round."""
    def px(x, y, w, h):
        along, over = (x, y) if across else (y, x)
        return shade(rgba("#383E48"), (0.86, 1.08, 1.08, 0.86)[along % 4] * (0.82, 1.16, 0.96, 0.5, 0.5, 0.96, 1.16, 0.82)[over])
    return px


MATERIALS = {
    "steel": bevelled("#89919C", seed=1), "iron": bevelled("#5A626D", seed=2), "dark": bevelled("#363C45", seed=3, light=1.4), "copper": bevelled("#C8743C", 0.14, 4, 1.35, 0.6),
    "smooth": plain("#5A626D", 0.1, 1), "black": plain("#1B1E23", 0.35, 2), "pit": plain("#22262C", 0.16, 3),
    "turns": wound(False), "turns_across": wound(True), "sheath": sheath(False), "sheath_across": sheath(True), "thread": plain("#D98246", 0.1, 6),
    "glow_on": plain("#8DF4FF", 0.08, 5), "glow_off": plain("#27454E", 0.15, 5), "glow_empty": plain("#FFA02E", 0.08, 5)}


class Sheet:
    """All the patches in one picture, each in a margin of its own colours: none shows along the edge of another."""
    SIZE, MARGIN = 256, 2

    def __init__(self):
        self.places = {}

    def ask(self, material, w, h):                  # in units
        key = (material, max(1, round(w * 2)), max(1, round(h * 2)))
        self.places.setdefault(key, None)
        return key

    def pack(self):
        x = y = row = 0
        for key in sorted(self.places, key=lambda k: (-k[2], -k[1], k[0])):
            w, h = key[1] + 2 * self.MARGIN, key[2] + 2 * self.MARGIN
            if x + w > self.SIZE:
                x, y, row = 0, y + row, 0
            if y + h > self.SIZE:
                raise ValueError("the sheet is full")
            self.places[key], x, row = (x + self.MARGIN, y + self.MARGIN), x + w, max(row, h)

    def uv(self, key):
        (x, y), (_, w, h) = self.places[key], key
        return [round(v * 16 / self.SIZE, 4) for v in (x, y, x + w, y + h)]

    def write(self, path):
        pixels = {}
        for key, (x0, y0) in self.places.items():
            name, w, h = key
            for y in range(-self.MARGIN, h + self.MARGIN):
                for x in range(-self.MARGIN, w + self.MARGIN):
                    pixels[x0 + x, y0 + y] = MATERIALS[name](min(max(x, 0), w - 1), min(max(y, 0), h - 1), w, h)
        write_png(path, self.SIZE, self.SIZE, lambda x, y: pixels.get((x, y), CLEAR))


def quiet(colour):
    """For the pictures in the inventory, where a unit is a pixel or two: one colour, lighter above and darker below."""
    def px(x, y, w, h):
        return shade(rgba(colour), 1.16 if y < 2 and h > 4 else 0.82 if y >= h - 2 and h > 4 else 1)
    return px


MATERIALS |= {"q_" + k: quiet(c) for k, c in {"steel": "#969EA9", "iron": "#5A626D", "dark": "#363C45", "copper": "#C8743C", "wire": "#8A4B26", "black": "#1B1E23", "pit": "#15181C",
                                               "glow": "#FFA02E"}.items()}
SHEET, ITEM_SHEET = Sheet(), Sheet()                # the blocks, and what is only seen in the inventory


# ------------------------------------------------------------------------------------------------ shapes
class Shape:
    def __init__(self, sheet=SHEET):
        self.elements, self.sheet = [], sheet

    def box(self, low, high, material, but=(), angle=0.0, light=0, **faces):
        """but: the faces nobody sees; faces: those made of something else."""
        w, h, d = (high[i] - low[i] for i in range(3))
        size = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
        element = {"from": [round(v, 4) for v in low], "to": [round(v, 4) for v in high]}
        if angle % 360:
            element["rotation"] = {"origin": [8, 8, 8], "axis": "z", "angle": round((angle + 180) % 360 - 180, 3)}
        if light:
            element |= {"light_emission": light, "shade_direction_override": "up"}
        element["faces"] = {f: {"uv": self.sheet.ask(faces.get(f, material), *size[f]), "texture": "#arc"} for f in SIDES if f not in but}
        self.elements.append(element)
        return self

    def ring(self, n, inner, outer, z0, z1, material, phase=0.0, half=None, but=(), light=0, **faces):
        """n blocks around the axis from north to south, side by side unless half their width is given."""
        half = outer * math.tan(math.pi / n) if half is None else half
        for i in range(n):
            lift = 0.01 * (i % 2)                   # neighbours overlap a little: never in the same plane
            self.box((8 - half, 8 + inner, z0 - lift), (8 + half, 8 + outer, z1 + lift), material, but, phase + 360 * i / n, light, **faces)
        return self


def housing(s, reactor, lit):
    """Where the reactor goes, to the south, the same on every machine: a collar around a hole, a rim of light, four claws."""
    rim = "glow_on" if lit else "glow_off" if reactor else "glow_empty"
    s.ring(4, 0, 7.4, 11, 11.9, "iron", half=5.3, but=("down",)).ring(4, 0, 9.1, 11.02, 11.88, "iron", phase=45, half=1.8, but=("down",))
    s.ring(8, 0, 7.1, 11.9, 12.05, "pit", but=("north", "down", "up"))
    # The collar: thin at the sides, wide in the corners, round inside.
    s.ring(4, 7.3, 8, 11.6, 14.8, "steel", half=5.5).ring(4, 7.3, 9.5, 11.62, 14.74, "steel", phase=45, half=1.75)
    s.ring(8, 7.3, 8, 11.64, 14.68, "steel", phase=22.5, half=1.5, but=("east", "west"))
    s.ring(16, 6.85, 7.35, 12, 14.1, "iron", but=("up", "north", "east", "west"))
    s.ring(16, 6.8, 7.3, 14.1, 14.9, rim, but=("north", "east", "west"), light=15 if lit else 0 if reactor else 9)
    s.ring(4, 7.55, 9.3, 14.7, 15.6, "copper", phase=45, half=1.15, but=("north",)).ring(4, 6.1, 7.75, 15.3, 15.95, "copper", phase=45, half=0.8)
    s.ring(4, 8.1, 8.8, 15.6, 15.9, "dark", phase=45, half=0.35, but=("north",)).ring(4, 9.2, 9.8, 12.3, 15.3, "copper", phase=45, half=0.95)
    if reactor:
        s.elements += gen_reactors.elements(reactor - 1, lit, SCALE, 12.3, 0.93, plugged=True)
        return
    # The contacts, at the bottom.
    s.ring(12, 2.1, 2.7, 12.05, 12.7, "iron", but=("north",)).ring(8, 0, 1.4, 12.05, 13.2, "copper", but=("north", "down", "east", "west"))
    s.ring(4, 3.6, 6.1, 12.05, 12.6, "iron", half=1.3, but=("north",)).ring(4, 4, 5.7, 12.6, 13.5, "copper", half=0.8, but=("north",))


SCALE = 0.84


def write(name, shape, reactor=0, lit=False, display=None):
    """Later, once the sheet is known."""
    LATER.append((name, shape, gen_reactors.textures(reactor - 1, lit) if reactor else {}, display))


LATER = []


def flush():
    for sheet, file in ((SHEET, "arc_machines"), (ITEM_SHEET, "arc_machines_item")):
        sheet.pack()
        sheet.write(TEX / "block" / f"{file}.png")
    for name, shape, textures, display in LATER:
        for element in shape.elements:
            for face in element["faces"].values():
                if isinstance(face["uv"], tuple):
                    face["uv"] = shape.sheet.uv(face["uv"])
        dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": textures | {"arc": "mcu:block/arc_machines" + "_item" * (shape.sheet is ITEM_SHEET), "particle": "mcu:block/reactor_steel"},
             "elements": shape.elements} | ({"display": {"gui": display}} if display else {})
             | ({"gui_light": "front"} if shape.sheet is ITEM_SHEET else {}))       # or the housing, and its rim, stay in the dark


def pose(scale):
    return {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [scale] * 3}


# ------------------------------------------------------------------------------------------------ machines
def model(name, reactor, lit):
    """The Arc Motor, facing north: the shaft comes out there, the reactor is at the back. Create draws the shaft, 4 units thick."""
    s, glow = Shape(), "glow_on" if lit else "glow_off"
    light = 15 if lit else 0
    s.ring(8, 2.95, 3.7, 1.3, 2.3, "copper", but=("south", "east", "west"))                                  # bearing
    s.ring(8, 0, 4.4, 2.2, 3, "dark", but=("south", "down", "east", "west"), north="smooth").ring(8, 0, 5, 3, 4.6, "steel", but=("down", "east", "west"), north="smooth", south="smooth")
    s.ring(4, 3.85, 4.75, 2.6, 3.2, "iron", phase=45, half=0.45)
    # Copper wound in eight bundles, light between them.
    s.ring(8, 0, 3.7, 4.6, 10, "black", but=("north", "south", "down", "east", "west")).ring(8, 2.5, 4.4, 5, 9.7, "copper", half=1.25, but=("down",), up="turns", east="turns_across", west="turns_across")
    s.ring(8, 3.5, 4.1, 4.6, 10, glow, phase=22.5, half=0.28, but=("north", "south", "down"), light=light)
    s.ring(4, 5, 5.8, 4, 11, "steel", phase=45, half=0.4, but=("north", "south")).ring(4, 4.7, 6.1, 3.2, 4.3, "dark", phase=45, half=0.7)
    s.ring(8, 0, 4.35, 9.8, 11, "dark", but=("south", "north", "down", "east", "west"))               # no thicker: Create shows the speed over there
    s.ring(8, 4.2, 7.2, 10.1, 11, "steel", phase=22.5, half=0.4, but=("south", "down"))                       # ribs
    housing(s, reactor, lit)
    write(name, s, reactor, lit, pose(0.8))


def socket(s, side):
    """A cable plugs in there: copper around a hole as thick as the cable, up to the side of the block."""
    axis, out = {"west": (0, 0), "east": (0, 1), "down": (1, 0), "up": (1, 1), "north": (2, 0)}[side]
    a, b = [i for i in range(3) if i != axis]
    back = {"west": "east", "east": "west", "down": "up", "up": "down", "north": "south"}[side]

    def put(low, high, near, far, material, but=(), **faces):
        lo, hi = [0, 0, 0], [0, 0, 0]
        lo[a], lo[b], hi[a], hi[b] = *low, *high
        lo[axis], hi[axis] = (16 - far, 16 - near) if out else (near, far)
        s.box(lo, hi, material, (back, *but), **faces)
    deep = 0.4 if side == "down" else 2.2
    if side != "down":
        put((4.3, 4.3), (11.7, 11 if b == 2 else 11.7), 1.1, deep, "steel")
        for x in (4.7, 10.6):
            for y in (4.7, 10.6 if b != 2 else 10.2):
                put((x, y), (x + 0.7, y + 0.7), 0.8, 1.1, "dark")
    put((5.1, 5.1), (6, 10.9), 0, min(deep, 1.1), "copper")
    put((10, 5.1), (10.9, 10.9), 0, min(deep, 1.1), "copper")
    put((6, 5.1), (10, 6), 0, min(deep, 1.1), "copper")
    put((6, 10), (10, 10.9), 0, min(deep, 1.1), "copper")
    put((6, 6), (10, 10), 0.35 if side == "down" else 0.8, deep, "black")
    if side != "down":
        put((7.2, 7.2), (8.8, 8.8), 0.4, 0.8, "copper")


def generator(name, reactor, lit):
    """The Arc Generator, the reactor to the south: windings in a frame on a heavy foot, fins on top, a socket on every other side."""
    s, glow = Shape(), "glow_on" if lit else "glow_off"
    light = 15 if lit else 0
    s.box((0.3, 0.4, 0.3), (15.7, 2.4, 11), "iron", ("south",)).box((1, 2.4, 0.9), (15, 3.3, 11), "dark", ("south", "down"))
    for x in (0, 12.4):
        for z in (0, 7.9):
            s.box((x, 0, z), (x + 3.6, 1.5, z + 3.6), "steel")
    s.box((2.7, 3.3, 2.3), (13.3, 13, 11), "black", ("south", "up", "down"))
    for y in (3.7, 6.9, 10.1):                      # three coils, one over the other
        s.box((2, y, 1.6), (14, y + 2.6, 10.8), "turns", ("south",), up="copper", down="copper")
    for x in (1, 12.8):
        s.box((x, 3.3, 0.7), (x + 2.2, 13, 2.9), "steel", ("up", "down"))
    for x in (3.5, 12):                             # light along the posts
        s.box((x, 3.5, 1.2), (x + 0.5, 12.8, 1.7), glow, ("south", "up", "down"), light=light)
        s.box((1.5 if x < 8 else 14, 3.5, 3.3), (2 if x < 8 else 14.5, 12.8, 3.8), glow, ("east" if x < 8 else "west", "up", "down"), light=light)
    s.box((0.8, 12.9, 0.5), (15.2, 13.8, 11), "dark", ("south",))
    for i in range(7):                              # it cools down there
        z = 1.1 + 1.42 * i
        s.box((1.4, 13.8, z), (4.1, 15.5, z + 0.6), "steel", ("down",)).box((11.9, 13.8, z), (14.6, 15.5, z + 0.6), "steel", ("down",))
        if i < 2:
            s.box((4.6, 13.8, z), (11.4, 15.2, z + 0.6), "steel", ("down",))
    for side in ("west", "east", "north", "up", "down"):
        socket(s, side)
    housing(s, reactor, lit)
    write(name, s, reactor, lit, pose(0.66))


def item_housing(s):
    """The empty housing in broad strokes: the hole, the rim of light, the collar, the claws."""
    s.ring(4, 0, 7.4, 11, 11.9, "q_iron", half=5.3, but=("down",)).ring(4, 0, 9.1, 11.02, 11.88, "q_iron", phase=45, half=1.8, but=("down",))
    s.ring(8, 0, 6.4, 11.9, 12.05, "q_pit", but=("north", "down", "up"))
    s.ring(4, 7, 8, 11.6, 14.8, "q_steel", half=5.5).ring(4, 7, 9.5, 11.62, 14.74, "q_steel", phase=45, half=1.75)
    s.ring(8, 7, 8, 11.64, 14.68, "q_steel", phase=22.5, half=1.5, but=("east", "west"))
    s.ring(16, 6, 7.1, 12, 14.9, "q_glow", but=("north", "east", "west"), light=12)
    s.ring(4, 6.6, 9.5, 14.7, 15.7, "q_copper", phase=45, half=1.3, but=("north",))
    s.ring(8, 0, 2, 12.05, 13, "q_copper", but=("north", "down", "east", "west"))


def motor_item():
    s = Shape(ITEM_SHEET)
    s.ring(8, 0, 3.4, 1.3, 2.3, "q_copper", but=("south", "down", "east", "west"))
    s.ring(8, 0, 5.2, 2.3, 4.6, "q_steel", but=("down", "east", "west"))
    s.ring(8, 0, 4.4, 4.6, 11, "q_copper", but=("north", "south", "down", "east", "west"))
    s.ring(4, 4, 5.8, 4.6, 11, "q_steel", phase=45, half=0.7, but=("north", "south", "down"))
    item_housing(s)
    write("arc_motor_item", s, display=MOTOR_POSE)


def generator_item():
    s = Shape(ITEM_SHEET)
    s.box((0.2, 0, 0.2), (15.8, 3.3, 11), "q_iron", ("south",))
    s.box((2.7, 3.3, 2.3), (13.3, 13, 11), "q_black", ("south", "up", "down"))
    for y in (3.7, 6.9, 10.1):
        s.box((2, y, 1.6), (14, y + 2.4, 10.8), "q_copper", ("south",))
    for x in (1, 12.8):
        s.box((x, 3.3, 0.7), (x + 2.2, 13, 2.9), "q_steel", ("up", "down"))
    s.box((0.8, 12.9, 0.5), (15.2, 14, 11), "q_dark", ("south",))
    for z in (1.1, 4.5, 7.9):                       # fins
        s.box((1.4, 14, z), (4.6, 15.5, z + 1.7), "q_steel", ("down",)).box((11.4, 14, z), (14.6, 15.5, z + 1.7), "q_steel", ("down",))
    s.box((5.1, 14, 3), (10.9, 15, 9), "q_copper", ("down",)).box((6.5, 14.2, 4.5), (9.5, 15.2, 7.5), "q_black", ("down",))
    for x0, x1, side in ((0.4, 2, "east"), (14, 15.6, "west")):
        s.box((x0, 4.6, 4.6), (x1, 11.4, 10.6), "q_copper", (side,)).box((x0 - 0.2, 6, 5.9), (x1 + 0.2, 10, 9.6), "q_black", (side,))
    item_housing(s)
    write("arc_generator_item", s, display=GENERATOR_POSE)


def facing(turn, tilt, scale, right=0.0, up=0.0):
    """In a slot: the housing towards the viewer, turned a little to the right so that a side shows."""
    return {"rotation": [tilt, turn, 0], "translation": [right, up, 0], "scale": [scale] * 3}


MOTOR_POSE = facing(42, 22, 0.81, -1.3, 1.25)
GENERATOR_POSE = facing(35, 22, 0.71, 0.05, 0.05)


def cable():
    """An arm to the north, what joins two arms in a straight line, and the joint of all the others with a collar for each arm."""
    def length(s, z0, z1, ends=("north", "south")):
        s.box((6, 6, z0), (10, 10, z1), "sheath", tuple({"north", "south"} - set(ends)), east="sheath_across", west="sheath_across", north="black", south="black")
        for a, b in ((7.65, 5.88), (5.88, 7.65)):   # a thread of copper along every side
            s.box((a, b, z0), (16 - a, 16 - b, z1), "thread", ("north", "south") + (("east", "west") if a > b else ("up", "down")))
        return s

    def joint(s, low=5.6, high=10.4):
        s.box((low,) * 3, (high,) * 3, "dark")
        for x0, x1 in ((low - 0.2, low + 1.1), (high - 1.1, high + 0.2)):       # steel over the edges
            for y0, y1 in ((low - 0.2, low + 1.1), (high - 1.1, high + 0.2)):
                s.box((x0, y0, low - 0.2), (x1, y1, high + 0.2), "iron")
        for i in range(3):
            for half, out, material in ((1.3, 0.1, "iron"), (0.75, 0.3, "copper")):
                lo, hi = [8 - half] * 3, [8 + half] * 3
                lo[i], hi[i] = low - out, high + out
                s.box(lo, hi, material, [f for f in SIDES if f not in (("west", "east"), ("down", "up"), ("north", "south"))[i]] if out < 0.2 else ())
        return s

    def collar(s, z0, z1):
        return s.box((5.3, 5.3, z0), (10.7, 10.7, z1), "steel").box((5.65, 5.65, z0 - 0.4 if z0 < 8 else z1), (10.35, 10.35, z0 if z0 < 8 else z1 + 0.4), "copper")
    write("stark_cable_arm", length(Shape(), 0, 6, ("north",)))
    write("stark_cable_straight", length(Shape(), 6, 10, ()))
    write("stark_cable_core", joint(Shape()))
    write("stark_cable_collar", collar(Shape(), 4.4, 5.35))
    item = collar(collar(joint(length(length(Shape(), 0, 6), 10, 16)), 4.4, 5.35), 10.65, 11.6)
    write("stark_cable_item", item, display=pose(1.05))


def main():
    model("arc_motor_0", 0, False)
    generator("arc_generator_0", 0, False)
    for i in range(1, 5):
        for lit in (False, True):
            model(f"arc_motor_{i}" + "_on" * lit, i, lit)
            generator(f"arc_generator_{i}" + "_on" * lit, i, lit)
    motor_item()
    generator_item()
    cable()
    flush()
    turns = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
    dump(ASSETS / "blockstates" / "arc_motor.json", {"variants": {
        f"facing={facing},lit={str(lit).lower()},reactor={i}": {"model": f"mcu:block/arc_motor_{i}" + ("_on" if lit and i else "")} | turn
        for facing, turn in turns.items() for i in range(5) for lit in (False, True)}})
    dump(ASSETS / "items" / "arc_motor.json", {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
         "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": "mcu:block/arc_motor_item"}}], "fallback": {"type": "minecraft:model", "model": "mcu:block/arc_motor_0"}}})
    only = {"fabric:load_conditions": [{"condition": "fabric:all_mods_loaded", "values": ["create"]}]}
    dump(DATA / "recipe" / "arc_motor.json", only | {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["ICI", "CBC", "ISI"],
         "key": {"I": "create:iron_sheet", "C": "create:copper_sheet", "B": "create:brass_casing", "S": "create:shaft"}, "result": {"id": "mcu:arc_motor", "count": 1}})
    dump(DATA / "loot_table" / "blocks" / "arc_motor.json", only | {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "mcu:arc_motor"}],
         "condition": {"type": "minecraft:survives_explosion"}}]})


if __name__ == "__main__":
    main()
