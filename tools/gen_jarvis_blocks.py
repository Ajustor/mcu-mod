"""JARVIS in the base, five blocks: the server, the speaker, the relay, the sensor and the workshop. Same metals and sockets as the Arc Generator and the cables.
Their block states and items are not written here: they come from McuModelProvider.

Usage: python tools/gen_jarvis_blocks.py     (to see them without the game: tools/preview_blocks.py)
"""
import json
import math

import gen_arc_motor
from gen_arc_motor import MATERIALS, bevelled, plain
from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade

# What they shine with. The amber is the one of a generator that waits for its reactor.
CYAN, AMBER = "#4CCBFF", "#FFA02E"
DEAD = "#1D3038"
STATES = {"off": None, "on": CYAN, "reserve": AMBER}
LENS = {"x": 8, "y": 24.8}                          # at the height of the eyes
BAY = {"x": 2.3, "y": 4, "w": 11.4, "h": 14}        # behind the glass
ROWS, BLADES = 3, 6


# ------------------------------------------------------------------------------------------------ textures
def lamp(colour, lift=0.0, white=0.35):
    """A light from close by: paler in the middle."""
    def px(x, y, w, h):
        edge = max(abs(2 * x + 1 - w) / w, abs(2 * y + 1 - h) / h) if min(w, h) > 2 else 0.4
        return towards(rgba(colour), (255, 255, 255), max(0.0, lift + white * (1 - edge)))
    return px


def towards(c, other, part):
    return tuple(round(a + (b - a) * part) for a, b in zip(c[:3], other)) + (c[3],)


def brushed(x, y, w, h):
    """The steel of the edges, brushed along its length."""
    along, over = (y, x) if h > w else (x, y)
    c = shade(rgba("#8F97A2"), 1 + 0.05 * noise(over, along // 7, 531) + 0.02 * noise(x, y, 532))
    if min(w, h) < 3:
        return shade(c, 1.1 if over == 0 else 0.92)
    return shade(c, 1.2 if y == 0 or x == 0 else 0.68 if y == h - 1 else 0.8 if x == w - 1 else 1)


def ribbed(x, y, w, h):                             # of the neck
    k = max(w, h) == h and y or x
    return shade(rgba("#383E48"), 1.2 if k % 2 == 0 else 0.62)


def dome(x, y, w, h):                               # the glass of the probe: a glint at the top left
    c = shade(rgba("#1F5D84"), 1.25 - 0.6 * y / max(1, h - 1))
    return towards(c, (255, 255, 255), 0.75) if (x, y) == (1, 1) and min(w, h) > 2 else c


MATERIALS |= {
    "graphite": bevelled("#2C3037", 0.12, 11, 1.5, 0.6), "brushed": brushed, "blade": bevelled("#434A55", 0.1, 13, 1.35, 0.55),
    "screw": plain("#C3CAD3", 0.1, 14), "redstone": plain("#8E1B14", 0.4, 15), "ribbed": ribbed, "dome": dome,
    "ring_off": plain(DEAD, 0.12, 16), "ring_on": lamp(CYAN), "ring_reserve": lamp(AMBER),
    "red_off": plain("#43120F", 0.12, 17), "red_on": lamp("#FF2414", 0, 0.22),
    "window_off": plain("#1A211F", 0.12, 18), "window_ok": lamp("#35E06A", 0.05), "window_warning": lamp("#FF9A1F", 0.05)}


def lens(colour, beat):
    """The middle of the lens, 32 x 32: a core, a dark iris, four arcs around it. beat: how much it breathes, 0 to 1."""
    def px(x, y):
        dx, dy = x - 15.5, y - 15.5
        d = math.hypot(dx, dy)
        if d > 15.9:
            return CLEAR
        if colour is None:
            c = shade(rgba("#101A20"), 1.35 - 0.5 * d / 16)
            return towards(c, (150, 185, 200), 0.4) if 9 < d < 11.5 and dx < -4 and dy < -4 else c
        deep = shade(rgba(colour), 0.3)
        if d < 5.2:
            return towards(rgba(colour), (255, 255, 255), max(0.0, 0.95 + 0.1 * beat - 0.16 * d))
        if 11.4 < d < 13.4 and min(abs(dx), abs(dy)) < 6:
            return shade(rgba(colour), 0.6 + 0.15 * beat)
        glow = max(0.0, 1 - (d - 5.2) / 5.5) ** 1.5 * (0.62 + 0.25 * beat)
        return towards(deep, rgba(colour)[:3], glow)
    return px


def lit(row, blade, step):
    """Whether a blade is at work: most are, and few change at the same time."""
    return noise(row * 7 + blade, step // 2 if (row + blade) % 2 else (step + 1) // 2 % 4, 521) > -0.35


def lamps(colour, step):
    """The lights of all the blades, 32 x 32, two pixels a unit: one that comes and goes, and a short bar that stays."""
    def px(x, y):
        for row in range(ROWS):
            for blade in range(BLADES):
                left, top = round((blade_x(blade) - BAY["x"]) * 2), round((BAY["h"] - (blade_y(row) - BAY["y"]) - 4) * 2)
                dx, dy = x - left, y - top
                if dx == 1 and dy == 1:
                    return rgba(DEAD) if colour is None else towards(rgba(colour), (255, 255, 255), 0.45) if lit(row, blade, step) else shade(rgba(colour), 0.3)
                if dx == 1 and dy in (3, 4):
                    return rgba(DEAD) if colour is None else shade(rgba(colour), 0.8)
        return CLEAR
    return px


def blade_x(i):
    return BAY["x"] + 0.2 + 1.9 * i


def blade_y(row):
    return BAY["y"] + 0.3 + 4.6 * row


def pane(x, y):
    """The glass, hardly there: two slanting glints."""
    at = (x + y) % 40
    return (178, 214, 230, 74 if 11 <= at < 15 else 52 if 17 <= at < 19 else 20)


def mesh(behind):
    """The grille of the speaker, 16 x 16: round holes, a light behind them when it speaks."""
    def px(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 8:
            return CLEAR
        if y % 2 and (x + y // 2) % 2:
            return shade(rgba(behind), 1.15 - 0.6 * d / 8) if behind else rgba("#101216")
        return shade(rgba("#5A626D"), 1.12 - 0.22 * y / 15 + 0.05 * noise(x, y, 522))
    return px


def voice(beat):                                    # the ring while it speaks
    return lambda x, y: towards(rgba(CYAN), (255, 255, 255), 0.3 + 0.4 * beat + 0.03 * noise(x, y, 523))


def film(name, size, frames, ticks):
    """Frames one above the other; the game goes from one to the next little by little."""
    write_png(TEX / "block" / f"{name}.png", size, size * len(frames), lambda x, y: frames[y // size](x, y % size))
    if len(frames) > 1:
        (TEX / "block" / f"{name}.png.mcmeta").write_text(json.dumps({"animation": {"frametime": ticks, "interpolate": True}}, indent=1) + "\n", encoding="utf-8")


# ------------------------------------------------------------------------------------------------ shapes
class Sheet(gen_arc_motor.Sheet):
    def ask(self, material, w, h):
        """A name with a # is a picture of its own: it has no place here."""
        return (material, w, h) if material.startswith("#") else super().ask(material, w, h)


SHEET = Sheet()


class Shape(gen_arc_motor.Shape):
    """Drawn with the front to the south, and turned to the north once written: what the game expects of a block."""

    def __init__(self):
        super().__init__(SHEET)
        self.sprites = {}

    def box(self, low, high, material, but=(), angle=0.0, light=0, around=(8, 8, 8), axis="z", **faces):
        super().box(low, high, material, but, 0, light, **faces)
        if angle % 360:
            self.elements[-1]["rotation"] = {"origin": list(around), "axis": axis, "angle": round((angle + 180) % 360 - 180, 3)}
        return self

    def wheel(self, n, inner, outer, z0, z1, material, at, light=0, but=("north", "east", "west"), phase=0.0):
        """A ring around any point, in n pieces."""
        half = outer * math.tan(math.pi / n)
        for i in range(n):
            lift = 0.01 * (i % 2)                   # neighbours overlap a little: never in the same plane
            self.box((at[0] - half, at[1] + inner, z0), (at[0] + half, at[1] + outer, z1 + lift), material, but, phase + 360 * i / n, light, (*at, 8))
        return self

    def picture(self, low, high, z, name, uv=(0, 0, 16, 16), light=0):
        """A picture of its own, seen from the front."""
        element = {"from": [low[0], low[1], z], "to": [high[0], high[1], z]}
        if light:
            element |= {"light_emission": light, "shade_direction_override": "up"}
        self.elements.append(element | {"faces": {"south": {"uv": list(uv), "texture": "#" + name}}})
        return self

    def film(self, name, sprite):
        """What a part made of "ring_voice" and the like is painted with: a moving picture instead of the sheet."""
        self.sprites[name] = sprite
        return self

    def screws(self, low, high, z, size=0.6, inset=0.4, out=0.2):
        for x in (low[0] + inset, high[0] - inset - size):
            for y in (low[1] + inset, high[1] - inset - size):
                self.box((x, y, z), (x + size, y + size, z + out), "screw", ("north",))
        return self


def turned(element):
    """Half a turn around the vertical."""
    (x0, y0, z0), (x1, y1, z1) = element["from"], element["to"]
    out = element | {"from": [round(16 - x1, 4), y0, round(16 - z1, 4)], "to": [round(16 - x0, 4), y1, round(16 - z0, 4)]}
    if "rotation" in element:
        spin = element["rotation"]
        x, y, z = spin["origin"]
        out["rotation"] = {"origin": [round(16 - x, 4), y, round(16 - z, 4)], "axis": spin["axis"], "angle": spin["angle"] if spin["axis"] == "y" else -spin["angle"]}
    other = {"north": "south", "south": "north", "east": "west", "west": "east"}
    out["faces"] = {other.get(f, f): face | ({} if f in other else {"uv": [face["uv"][i] for i in (2, 3, 0, 1)]}) for f, face in element["faces"].items()}
    return out


def server(state):
    """A rack, all of it in the lower half: the blades behind their glass, and the lens over them."""
    s, colour = Shape(), STATES[state]
    light = 15 if colour else 0
    s.film("lens", f"jarvis_server_lens_{state}").film("lamps", f"jarvis_server_lamps_{state}").film("glass", "jarvis_server_glass")
    s.box((0.9, 0, 0.9), (15.1, 0.9, 15.1), "black").box((0, 0.9, 0), (16, 3, 16), "brushed", up="graphite")
    s.box((0, 30.2, 0), (16, 31.4, 16), "brushed").box((0.8, 31.4, 0.8), (15.2, 32, 15.2), "graphite", ("down",))
    for x in (0, 14.4):                             # posts
        for z in (0, 14.4):
            s.box((x, 3, z), (x + 1.6, 30.2, z + 1.6), "brushed", ("up", "down"))
    # The walls, a rail around them half way up, louvres over it, a socket under it.
    for x0, x1 in ((1.5, BAY["x"]), (16 - BAY["x"], 14.5)):
        for y0, y1 in ((3, 16), (17.2, 30.2)):
            s.box((x0, y0, 1.6), (x1, y1, 14.4), "graphite", ("up", "down", "north"))
        left = x0 < 8
        s.box((x0 - 0.8 * left, 16, 1.6), (x1 + 0.8 * (not left), 17.2, 14.4), "brushed", ("north",), south="graphite", **{"east" if left else "west": "graphite"})
        for i in range(5):
            x = 1.1 if left else 14.5
            s.box((x, 19.2 + 1.9 * i, 4), (x + 0.4, 20.2 + 1.9 * i, 12), "iron", ("east" if left else "west",))
    for y0, y1 in ((3, 16), (17.2, 30.2)):
        s.box((1.6, y0, 1.5), (14.4, y1, 2.3), "graphite", ("up", "down", "south", "east", "west"))
    s.box((1.6, 16, 0.7), (14.4, 17.2, 2.3), "brushed", ("east", "west", "south"))
    for i in range(5):
        s.box((4, 19.2 + 1.9 * i, 1.1), (12, 20.2 + 1.9 * i, 1.5), "iron", ("south",))
    for side in ("north", "west", "east"):
        gen_arc_motor.socket(s, side)
    # The blades.
    x0, x1 = BAY["x"], 16 - BAY["x"]
    s.box((x0, 3, 8), (x1, 18.4, 8.6), "black", ("north", "up", "down", "east", "west"))
    s.box((1.6, 3, 13.4), (14.4, 4, 15.4), "brushed", ("north", "down", "east", "west")).box((1.6, 18, 8.6), (14.4, 19.2, 15.4), "brushed", ("north", "east", "west"))
    for row in range(ROWS):
        y = blade_y(row)
        s.box((x0, y - 0.6, 8.6), (x1, y, 13.3), "iron", ("north", "east", "west", *(("down",) if row == 0 else ())))
        for i in range(BLADES):
            x = blade_x(i)
            s.box((x, y, 8.6), (x + 1.5, y + 4, 12.6 + 0.3 * (i % 2)), "blade", ("north", "down"))
            s.box((x + 0.35, y + 0.35, 12.6 + 0.3 * (i % 2)), (x + 1.15, y + 0.75, 13.2), "screw", ("north",))       # to pull it out
    s.picture((x0, BAY["y"]), (x1, BAY["y"] + BAY["h"]), 13, "lamps", (0, 0, BAY["w"], BAY["h"]), light)
    s.picture((1.6, 4), (14.4, 18), 14.6, "glass", (0, 0, 12.8, 14))
    # The lens.
    at, ring = (LENS["x"], LENS["y"]), f"ring_{state}"
    s.box((1.6, 19.2, 12.6), (14.4, 30.2, 14.2), "graphite", ("north", "east", "west", "up", "down")).screws((1.6, 19.2), (14.4, 30.2), 14.2, 0.8, 0.5, 0.3)
    s.wheel(16, 4.75, 5.3, 14.2, 15.7, "brushed", at, phase=11.25).wheel(16, 4.6, 4.85, 14.2, 15.4, "black", at, phase=11.25)
    s.picture((at[0] - 4.7, at[1] - 4.7), (at[0] + 4.7, at[1] + 4.7), 14.5, "lens", light=light)
    s.wheel(16, 4.2, 4.45, 14.55, 15.1, ring, at, light).wheel(16, 2.85, 3.05, 14.55, 15.4, ring, at, light)
    return s


def speaker(state):
    """A plate on its wall, ceiling or floor. The cable comes from behind."""
    s, light = Shape(), 0 if state == "off" else 15
    s.film("mesh", "jarvis_speaker_mesh" + "_speaking" * (state == "speaking"))
    # The back: a rim against the wall, and the socket within it.
    for low, high in (((3, 11.9), (13, 13)), ((3, 3), (13, 4.1)), ((3, 4.1), (4.1, 11.9)), ((11.9, 4.1), (13, 11.9))):
        s.box((*low, 0), (*high, 0.4), "iron", ("south",))
    for low, high in (((5.1, 5.1), (6, 10.9)), ((10, 5.1), (10.9, 10.9)), ((6, 5.1), (10, 6)), ((6, 10), (10, 10.9))):
        s.box((*low, 0), (*high, 0.4), "copper", ("south",))
    s.box((3, 3, 0.4), (13, 13, 1.2), "brushed", north="iron").box((6, 6, 0.3), (10, 10, 0.4), "black", ("south",))
    s.box((3.6, 3.6, 1.2), (12.4, 12.4, 1.45), "graphite", ("north",)).screws((3.6, 3.6), (12.4, 12.4), 1.45, 0.7, 0.35, 0.2)
    at = (8, 8)
    s.picture((4.6, 4.6), (11.4, 11.4), 1.6, "mesh", light=8 if state == "speaking" else 0)
    if state == "speaking":
        s.film("voice", "jarvis_speaker_voice")
        s.wheel(16, 3.1, 4.05, 1.45, 1.99, "#voice", at, 15).wheel(16, 4.05, 4.25, 1.45, 1.8, "iron", at)
    else:
        s.wheel(16, 3.3, 3.75, 1.45, 1.95, "ring_on" if light else "ring_off", at, light)
        s.wheel(16, 3.75, 4.25, 1.45, 1.8, "iron", at)
    return s


def relay(powered):
    """A knife switch in a small box, as it is drawn on a circuit diagram."""
    s = Shape()
    s.box((5, 4, 0), (11, 12, 2.2), "steel")
    s.box((5.6, 6, 2.2), (10.4, 10.5, 2.25), "black", ("north",))
    s.box((5, 10.4, 2.2), (11, 12, 3.1), "steel", ("north",)).box((5, 4, 2.2), (11, 6, 3.1), "steel", ("north",))
    s.box((5, 6, 2.2), (5.6, 10.4, 3.1), "steel", ("north", "up", "down")).box((10.4, 6, 2.2), (11, 10.4, 3.1), "steel", ("north", "up", "down"))
    # The arm turns around a pin at the bottom, and closes on a contact at the top.
    pin = (7.3, 6.7)
    s.box((pin[0] - 0.75, 6, 2.25), (pin[0] + 0.75, 7.3, 2.6), "iron", ("north",)).box((pin[0] - 0.8, 9.7, 2.25), (pin[0] + 0.8, 10.4, 3.3), "copper", ("north", "up"))
    s.box((pin[0] - 0.45, pin[1] - 0.45, 2.6), (pin[0] + 0.45, 10, 3.5), "contact", (), 0 if powered else -42, 0, (*pin, 3))
    s.box((pin[0] - 0.3, pin[1] - 0.3, 3.5), (pin[0] + 0.3, pin[1] + 0.3, 3.75), "screw", ("north",))
    # A light, and where the redstone goes.
    s.box((7.9, 10.6, 3.1), (10.5, 11.8, 3.3), "black", ("north",))
    s.box((8.1, 10.75, 3.3), (10.3, 11.65, 3.95), "red_on" if powered else "red_off", ("north",), light=15 if powered else 0)
    s.box((5.9, 4.3, 3.1), (10.1, 5.7, 3.5), "graphite", ("north",)).box((7.2, 4.1, 3.5), (8.8, 5.6, 4), "redstone", ("north",))
    for x in (6.1, 9.1):
        s.box((x, 4.6, 3.5), (x + 0.8, 5.4, 3.75), "screw", ("north",))
    return s


def sensor(state):
    """A probe bent over the block it stands on. The window is at the other end, towards whoever looks at it."""
    s = Shape()
    s.box((5, 5, 0), (11, 11, 0.9), "steel").box((5.7, 5.7, 0.9), (10.3, 10.3, 1.2), "graphite", ("north",)).screws((5, 5), (11, 11), 0.9, 0.7, 0.2, 0.35)
    s.box((6.7, 6.7, 1.2), (9.3, 9.3, 1.8), "copper", ("north",)).box((7.2, 7.2, 1.8), (8.8, 8.8, 4.4), "black", ("north", "south"), east="ribbed", west="ribbed", up="ribbed", down="ribbed")
    pivot, bent = (8, 8, 4.9), -42

    def part(across, up, z0, z1, material, but=(), light=0):
        s.box((8 - across, 8 - up, z0), (8 + across, 8 + up, z1), material, but, bent, light, pivot, "x")
    for across, up, lift in ((1.9, 1.15, 0), (1.15, 1.9, 0.01), (1.6, 1.6, 0.02)):       # nearly round
        part(across, up, 3.5 - lift, 6.5 + lift, "steel")
        part(across + 0.25, up + 0.25, 2.9 - lift, 3.5 + 2 * lift, "copper")
    for across, up, z in ((1.35, 0.85, 2.45), (0.85, 1.35, 2.44), (0.8, 0.8, 2.1)):      # the glass bulges
        part(across, up, z, 2.95, "dome", ("south",))
    part(1.7, 1.45, 6.5, 6.8, "graphite", ("north",))
    part(1.35, 1.1, 6.8, 6.95, f"window_{state}", ("north",), 0 if state == "off" else 15)
    return s


def workshop(on):
    """A bench with two arms over its plate. What is made floats between them: that part is drawn by the game."""
    s, glow, light = Shape(), "ring_on" if on else "ring_off", 15 if on else 0
    s.box((0.9, 0, 0.9), (15.1, 1, 15.1), "black").box((0, 1, 0), (16, 2.6, 16), "brushed", up="graphite")
    for x in (0, 14.4):                             # posts
        for z in (0, 14.4):
            s.box((x, 2.6, z), (x + 1.6, 9.4, z + 1.6), "brushed", ("up", "down"))
    s.box((0.8, 2.6, 0.8), (15.2, 9.4, 15.2), "graphite", ("up", "down"))
    s.box((0, 9.4, 0), (16, 11, 16), "brushed", up="graphite")
    for side in ("north", "west", "east"):
        gen_arc_motor.socket(s, side)
    # Drawers in front, a light under the edge.
    for x in (2.2, 8.3):
        for y in (3.1, 5.7):
            s.box((x, y, 15.2), (x + 5.5, y + 2.2, 15.7), "blade", ("north",)).box((x + 1.9, y + 0.9, 15.7), (x + 3.6, y + 1.35, 16), "screw", ("north",))
    s.box((1.8, 8.5, 15.2), (14.2, 8.95, 15.6), glow, ("north",), light=light)
    # The plate: three rings of steel and light lying on it, squares to the eye from above.
    s.box((3, 11, 3), (13, 11.35, 13), "black", ("down",))
    for inset, material, lift in ((3.4, "iron", 0.15), (4.3, glow, 0.25), (5.4, "iron", 0.15)):
        a, b = inset, 16 - inset
        for low, high in (((a, a), (b, a + 0.5)), ((a, b - 0.5), (b, b)), ((a, a + 0.5), (a + 0.5, b - 0.5)), ((b - 0.5, a + 0.5), (b, b - 0.5))):
            s.box((low[0], 11.35, low[1]), (high[0], 11.35 + lift, high[1]), material, ("down",), light=light if material == glow else 0)
    # An arm on each side: a foot, two bones that bend over the plate, a claw.
    for left in (True, False):
        def side(x0, x1):
            return (x0, x1) if left else (16 - x1, 16 - x0)
        turn = 1 if left else -1
        x0, x1 = side(0.5, 2.9)
        s.box((x0, 11, 6.6), (x1, 12.2, 9.4), "steel", ("down",))
        x0, x1 = side(1.1, 2.3)
        s.box((x0, 12, 7.3), (x1, 17, 8.7), "iron", ("down",), 14 * turn, 0, (*((1.7 if left else 14.3), 12), 8))
        elbow = (0.5 if left else 15.5, 16.9)
        s.box((elbow[0] - 0.9, elbow[1] - 0.9, 7), (elbow[0] + 0.9, elbow[1] + 0.9, 9), "copper")
        s.box((elbow[0] - 0.5, elbow[1], 7.5), (elbow[0] + 0.5, elbow[1] + 4.6, 8.5), "iron", ("down",), -72 * turn, 0, (*elbow, 8))
        hand = (elbow[0] + 4.5 * turn, elbow[1] + 1.45)
        s.box((hand[0] - 0.6, hand[1] - 0.7, 7.2), (hand[0] + 0.6, hand[1] + 0.7, 8.8), "steel")
        s.box((hand[0] - 0.35, hand[1] - 1.5, 7.6), (hand[0] + 0.35, hand[1] - 0.7, 8.4), glow, ("up",), light=light)
    return s


MATERIALS["contact"] = bevelled("#E08A4A", 0.1, 19, 1.3, 0.62)


# ------------------------------------------------------------------------------------------------ models
LATER = {}


def poses(shape, turn, size, hand):
    """For the item: the middle of the block in the middle of the slot. turn: how the slot shows it; size, hand: its scale there and elsewhere."""
    low = [min(e["from"][i] for e in shape) for i in range(3)]
    high = [max(e["to"][i] for e in shape) for i in range(3)]
    middle = [(a + b) / 2 - 8 for a, b in zip(low, high)]

    def pose(rotation, scale, dy=0.0, dz=0.0):
        a, b = (math.radians(v) for v in rotation[:2])
        x, y, z = middle
        x, z = x * math.cos(b) + z * math.sin(b), z * math.cos(b) - x * math.sin(b)
        y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
        return {"rotation": list(rotation), "translation": [round(-x * scale, 3), round(dy - y * scale, 3), round(dz - z * scale, 3)], "scale": [scale] * 3}
    return {"gui": pose(turn, size), "ground": pose((0, 0, 0), hand * 0.8, 1), "fixed": pose((0, 0, 0), hand * 1.6),
            "thirdperson_righthand": pose((75, 45, 0), hand, 1), "firstperson_righthand": pose((0, 225, 0), hand * 1.1, 2), "firstperson_lefthand": pose((0, 135, 0), hand * 1.1, 2)}


def write(name, shape):
    LATER[name] = shape


def flush():
    SHEET.pack()
    SHEET.write(TEX / "block" / "jarvis_blocks.png")
    for name, shape in LATER.items():
        for element in shape.elements:
            for face in element["faces"].values():
                if isinstance(face["uv"], tuple):
                    material, w, h = face["uv"]
                    if material.startswith("#"):    # a moving picture
                        face |= {"texture": material, "uv": [0, 0, min(16, w * 2), min(16, h * 2)]}
                    else:
                        face["uv"] = SHEET.uv(face["uv"])
        shape.elements = [turned(e) for e in shape.elements]
        dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "ambientocclusion": False,
             "textures": {"arc": "mcu:block/jarvis_blocks"} | {k: f"mcu:block/{v}" for k, v in shape.sprites.items()} | {"particle": "mcu:block/reactor_steel"}, "elements": shape.elements})


def main():
    for state in STATES:
        write(f"jarvis_server_{state}", server(state))
    for state in ("off", "on", "speaking"):
        write(f"jarvis_speaker_{state}", speaker(state))
    for powered in (False, True):
        write("jarvis_relay" + "_on" * powered, relay(powered))
    for state in ("off", "ok", "warning"):
        write(f"jarvis_sensor_{state}", sensor(state))
    for on in (False, True):
        write("jarvis_workshop" + "_on" * on, workshop(on))
    flush()
    dump(ASSETS / "models" / "block" / "jarvis_server_upper.json", {"textures": {"particle": "mcu:block/reactor_steel"}, "elements": []})
    for block, shown, turn, size, hand in (("server", "server_on", (18, 215, 0), 0.47, 0.26), ("speaker", "speaker_on", (14, 205, 0), 1.3, 0.6),
                                           ("relay", "relay_on", (18, 212, 0), 1.62, 0.8), ("sensor", "sensor_ok", (24, 232, 0), 1.6, 0.8), ("workshop", "workshop_on", (28, 215, 0), 0.62, 0.36)):
        dump(ASSETS / "models" / "block" / f"jarvis_{block}_item.json", {"parent": f"mcu:block/jarvis_{shown}", "display": poses(LATER[f"jarvis_{shown}"].elements, turn, size, hand)})
    for state, colour in STATES.items():
        film(f"jarvis_server_lens_{state}", 32, [lens(colour, b) for b in ((0, 0.6, 1, 0.6) if colour else (0,))], 16)
        film(f"jarvis_server_lamps_{state}", 32, [lamps(colour, i) for i in range(8 if colour else 1)], 14)
    film("jarvis_server_glass", 32, [pane], 0)
    film("jarvis_speaker_mesh", 16, [mesh(None)], 0)
    film("jarvis_speaker_mesh_speaking", 16, [mesh("#2F9CC9")], 0)
    film("jarvis_speaker_voice", 16, [voice(b) for b in (0, 0.7, 0.25, 1, 0.4, 0.8)], 5)


if __name__ == "__main__":
    main()
