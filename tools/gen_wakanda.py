"""Everything drawn for Wakanda: what the city is built of, its generator and Shuri's bench, the spear of the guards, those who live
there, and what its chests hold.

Entity textures are 128 x 64: the body of a player on the left (one arm and one leg, mirrored), the parts of WakandanRenderer on the right.
Usage: python tools/gen_wakanda.py
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_hero_assets import ASSETS, TEX, box, dump, six, t  # noqa: E402
from gen_hydra import body, chest, cloth, item, metal, soldier  # noqa: E402
from gen_phase2_assets import DATA  # noqa: E402
from gen_placeholder_textures import CLEAR, rgba, write_png  # noqa: E402
from gen_suit_textures import noise, shade  # noqa: E402
from gen_villagers import unfold  # noqa: E402

CLAY, DARK, METAL, LIGHT, PALE, SAND, GOLD, SILVER = "#B4774A", "#5E3827", "#2B2A35", "#9A84FF", "#D9CFFF", "#B9A78C", "#D6A23E", "#C9CED8"
FACES = ("north", "south", "east", "west", "up", "down")


# ------------------------------------------------------------------------------------------------ blocks
def grain(colour, x, y, seed, amount=0.07):
    return shade(rgba(colour), 1 + amount * noise(x, y, seed) + amount * 0.7 * noise(x // 3, y // 2, seed + 5))


def clay(x, y):
    """Earth smoothed by hand: long, faint strokes."""
    stroke = 0.05 * math.sin((x + 3 * math.sin(y * 0.8)) * 0.7 + y * 1.6)
    return shade(grain(CLAY, x, y, 1, 0.05), 1 + stroke)


def dark_clay(x, y):
    c = grain(DARK, x, y, 2, 0.08)
    return shade(c, 0.78) if y % 8 == 7 else shade(c, 1.12) if y % 8 == 0 else c


def carving(x, y):
    """A band of triangles between two lines: it goes on from one block to the next."""
    if y in (0, 15):
        return grain(DARK, x, y, 3)
    if y in (1, 14):
        return grain(GOLD, x, y, 3, 0.1)
    if y in (2, 13):
        return grain(DARK, x, y, 3)
    along, up = abs((x % 8) - 3.5), y - 3
    if along < (up + 1) * 0.42:
        return grain("#E3C08A" if along < (up - 2.6) * 0.42 else DARK, x, y, 4)
    return clay(x, y)


def plate(x, y):
    """Dark metal in hexagons, as the energy they draw from it."""
    row = y // 4
    sx = (x + (4 if row % 2 else 0)) % 8
    edge = y % 4 == 0 and 1 <= sx <= 6 or sx in (0, 7) and y % 4 != 0
    c = grain(METAL, x, y, 5, 0.09)
    return shade(c, 0.66) if edge else shade(c, 1.32) if y % 4 == 1 and 1 <= sx <= 6 else c


def vein_light(x, y):
    """Light running through the metal: one line up, one across, a knot where they meet."""
    d = abs(x - 7.5) + abs(y - 7.5)
    if d < 2:
        return rgba("#F4EFFF")
    if abs(d - 4) < 0.6:
        return rgba(LIGHT)
    return rgba(PALE if x in (7, 8) and d > 5 else LIGHT) if x in (7, 8) and d > 4 else CLEAR


def paving(x, y):
    """Large slabs, a joint every eight."""
    row = y // 8
    if y % 8 == 0 or (x + row * 8) % 16 == 0:
        return grain("#8B7B66", x, y, 6)
    return shade(grain(SAND, x, y, 7, 0.05), 1.06 if y % 8 == 1 else 1)


def paving_light(x, y):
    a, b = abs(x - 7.5), abs(y - 7.5)
    if a + b < 2.1:
        return rgba("#F4EFFF")
    return rgba(LIGHT) if abs(a + b - 5) < 0.6 else CLEAR


def thatch(x, y):
    lock = (x * 5 + (y // 5) * 3) % 16
    c = shade(grain("#B48E4C", x, y // 5 * 3 + lock, 8, 0.16), 1.12 - 0.09 * (y % 5))
    return shade(c, 0.68) if y % 5 == 4 and lock % 3 != 0 else c


def window_frame(x, y):
    return shade(grain(METAL, x, y, 9), 1.25 if x in (0, 15) or y in (0, 15) else 0.95)


def window_light(x, y):
    """Panes behind a lattice of triangles, a lamp somewhere behind."""
    if x in (0, 15) or y in (0, 15) or (x + y) % 8 == 0 or (x - y) % 8 == 0:
        return CLEAR
    glow = 1.08 - 0.02 * math.hypot(x - 7.5, y - 9)
    return shade(rgba("#FFC873"), glow)


def lamp_cage(x, y):
    return grain(GOLD if y not in (0, 15) else DARK, x, y, 10, 0.1)


def lamp_light(x, y):
    """Woven: the light comes through."""
    if y in (0, 15) or x in (0, 15) or (x // 2 + y // 2) % 3 == 0:
        return CLEAR
    return shade(rgba("#FFE3A6"), 1.05 - 0.012 * ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5)


def screen_frame(x, y):
    return shade(grain("#1B1A26", x, y, 11), 1.5 if x in (0, 15) or y in (0, 15) else 1)


def screen_light(x, y):
    """The outline of a panther's head, figures beside it."""
    if x in (0, 15) or y in (0, 15):
        return CLEAR
    head = ["#...#", "##.##", "#####", "#o#o#", ".###.", ".#.#.", "..#.."]
    if 2 <= x <= 6 and 3 <= y <= 9:
        c = head[y - 3][x - 2]
        return rgba(LIGHT) if c == "#" else rgba("#F4EFFF") if c == "o" else CLEAR
    if 9 <= x <= 13 and y % 2 == 1 and 2 <= y <= 12 and x - 9 <= (y * 5) % 6:
        return rgba("#6FD0FF")
    return rgba("#5B4BB0") if y == 13 and x % 2 else CLEAR


def cube(name, base, light=None, glow=15):
    write_png(TEX / "block" / f"{name}.png", 16, 16, base)
    layers = [("#base", None)]
    textures = {"particle": f"mcu:block/{name}", "base": f"mcu:block/{name}"}
    if light:
        write_png(TEX / "block" / f"{name}_light.png", 16, 16, light)
        textures["light"] = f"mcu:block/{name}_light"
        layers.append(("#light", glow))
    elements = []
    for tex, lit in layers:
        element = {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"uv": [0, 0, 16, 16], "texture": tex, "cullface": f} for f in FACES}}
        if lit:
            element["light_emission"] = lit
        elements.append(element)
    dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": textures, "elements": elements})


def blocks():
    cube("wakandan_clay", clay)
    cube("wakandan_dark_clay", dark_clay)
    cube("wakandan_carving", carving)
    cube("wakandan_metal", plate)
    cube("wakandan_vein", plate, vein_light)
    cube("wakandan_paving", paving)
    cube("wakandan_lit_paving", paving, paving_light, 12)
    cube("wakandan_thatch", thatch)
    cube("wakandan_window", window_frame, window_light, 12)
    cube("wakandan_lamp", lamp_cage, lamp_light)
    cube("wakandan_screen", screen_frame, screen_light)


def crystal(lit):
    def px(x, y):
        facet = (x // 4 + (y + x) // 6) % 3
        c = rgba((LIGHT, "#7C63F0", PALE)[facet]) if lit else rgba(("#4A4660", "#3C384E", "#5A5672")[facet])
        return shade(c, 1.08 if (x + y) % 6 == 0 else 1)
    return px


def generator():
    """A crystal of vibranium held between two crowns of metal."""
    whole = (0, 0, 16, 16)
    write_png(TEX / "block" / "dome_generator_band.png", 16, 16, lambda x, y: rgba("#F4EFFF") if y % 4 == 1 else rgba(LIGHT))
    write_png(TEX / "block" / "dome_generator_band_off.png", 16, 16, lambda x, y: rgba("#4A4660") if y % 4 == 1 else rgba("#2F2C3E"))
    for name, lit in (("", True), ("_off", False)):
        write_png(TEX / "block" / f"dome_generator_core{name}.png", 16, 16, crystal(lit))

        def glow(element):
            return {**element, "light_emission": 15} if lit else element

        def turned(element, angle):
            return {**element, "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": angle}}
        m = lambda *b: box(*b, six(whole, "#metal"))
        g = lambda *b: glow(box(*b, six(whole, "#band")))
        c = lambda *b: glow(box(*b, six(whole, "#core")))
        elements = [m(1, 0, 1, 15, 2, 15), g(1.6, 2, 1.6, 14.4, 2.6, 14.4), m(3, 2.6, 3, 13, 3.6, 13), m(3, 13, 3, 13, 14, 13), g(2.4, 14, 2.4, 13.6, 14.6, 13.6), m(2, 14.6, 2, 14, 16, 14)]
        elements += [m(x, 2, z, x + 1.4, 14.6, z + 1.4) for x in (1.6, 13) for z in (1.6, 13)]
        elements += [turned(c(5.6, 5, 5.6, 10.4, 11.6, 10.4), 45), turned(c(6.6, 3.6, 6.6, 9.4, 13, 9.4), 22.5), turned(c(4.9, 7, 6.9, 11.1, 9.6, 9.1), 0)]
        dump(ASSETS / "models" / "block" / f"dome_generator{name}.json", {"parent": "minecraft:block/block", "textures": {
            "particle": "mcu:block/wakandan_metal", "metal": "mcu:block/wakandan_metal", "band": f"mcu:block/dome_generator_band{name}", "core": f"mcu:block/dome_generator_core{name}"}, "elements": elements})


def base_generator():
    """The one somebody owns: lower, with an arc reactor lying in its crown instead of a hill of vibranium under it."""
    whole = (0, 0, 16, 16)

    def reactor(x, y):
        """Seen from above: ten coils around a bright heart."""
        r, angle = math.hypot(x - 7.5, y - 7.5), math.atan2(y - 7.5, x - 7.5)
        if r < 2.4:
            return rgba("#F2FDFF")
        if r < 3.6:
            return rgba("#8FE3F7")
        if r < 6.4:
            return shade(rgba("#C08A4A"), 0.9) if (angle * 5 / math.pi) % 1 < 0.42 else rgba("#5CC4E6")
        return shade(rgba(SILVER), 1.05 if x + y < 15 else 0.8)

    def socket(x, y):
        r = math.hypot(x - 7.5, y - 7.5)
        return shade(rgba(SILVER), 0.62) if 5 < r < 6.4 else shade(rgba(METAL), 0.55) if r <= 5 else plate(x, y)
    write_png(TEX / "block" / "base_dome_reactor.png", 16, 16, reactor)
    write_png(TEX / "block" / "base_dome_socket.png", 16, 16, socket)
    for name, fed, lit in (("", False, False), ("_ready", True, False), ("_on", True, True)):
        glow = lambda e: {**e, "light_emission": 15}
        some = (lambda e: glow(e)) if lit else (lambda e: e)
        turned = lambda e, angle: {**e, "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": angle}}
        m = lambda *b: box(*b, six(whole, "#metal"))
        g = lambda *b: some(box(*b, six(whole, "#band")))
        c = lambda *b: some(box(*b, six(whole, "#core")))
        elements = [m(1, 0, 1, 15, 2, 15), g(1.6, 2, 1.6, 14.4, 2.6, 14.4), m(3, 2.6, 3, 13, 3.4, 13), g(2.6, 8.8, 2.6, 13.4, 9.4, 13.4),
                    box(2, 9.4, 2, 14, 11, 14, {**six(whole, "#metal"), "up": (whole, "#socket")})]
        elements += [m(x, 2, z, x + 1.4, 9.4, z + 1.4) for x in (2, 12.6) for z in (2, 12.6)]
        elements += [turned(c(5.6, 3.4, 5.6, 10.4, 8.8, 10.4), 45), turned(c(5.2, 4.8, 5.2, 10.8, 7.4, 10.8), 0)]
        if fed:  # an octagon, out of two plates
            face = {**six(whole, "#rim"), "up": ((3, 3, 13, 13), "#reactor")}
            elements += [glow(box(4.9, 11, 4.9, 11.1, 11.8, 11.1, face)), turned(glow(box(4.9, 11, 4.9, 11.1, 11.79, 11.1, face)), 45)]
        off = "" if lit else "_off"
        dump(ASSETS / "models" / "block" / f"base_dome_generator{name}.json", {"parent": "minecraft:block/block", "textures": {
            "particle": "mcu:block/wakandan_metal", "metal": "mcu:block/wakandan_metal", "band": f"mcu:block/dome_generator_band{off}", "core": f"mcu:block/dome_generator_core{off}",
            "socket": "mcu:block/base_dome_socket", "reactor": "mcu:block/base_dome_reactor", "rim": "mcu:block/reactor_silver"}, "elements": elements})


def bench():
    """A table of dark metal; over it, drawn in light, the chest of a suit."""
    def top(x, y):
        if x in (0, 15) or y in (0, 15):
            return shade(grain(METAL, x, y, 12), 1.5)
        r = max(abs(x - 7.5), abs(y - 7.5) * 1.15) + min(abs(x - 7.5), abs(y - 7.5)) * 0.5
        return rgba(LIGHT) if abs(r - 5.4) < 0.6 or r < 1.2 else rgba("#4C3FA0") if abs(r - 3.2) < 0.5 else grain("#1D1B28", x, y, 12)

    def hologram(x, y):
        """Broad shoulders, a narrow waist, the fangs around the neck."""
        half = 6.5 if 2 <= y <= 4 else 4.8 if 5 <= y <= 8 else 3.8 if 9 <= y <= 13 else 0
        d = abs(x - 7.5)
        if d > half or y == 2 and d < 2:
            return CLEAR
        if d > half - 1 or y in (13,) or y == 3 and d < 3 and x % 2:
            return rgba(PALE)
        return rgba("#7C63F0", 255) if (x + y) % 3 == 0 or y == 6 else CLEAR
    write_png(TEX / "block" / "shuri_bench_top.png", 16, 16, top)
    write_png(TEX / "block" / "shuri_bench_hologram.png", 16, 16, hologram)
    whole = (0, 0, 16, 16)
    m = lambda *b: box(*b, six(whole, "#metal"))
    faces = {**six((0, 0, 16, 2), "#metal"), "up": (whole, "#top"), "down": (whole, "#metal")}
    lit = lambda e: {**e, "light_emission": 15}
    dump(ASSETS / "models" / "block" / "shuri_bench.json", {"parent": "minecraft:block/block", "textures": {
        "particle": "mcu:block/wakandan_metal", "metal": "mcu:block/wakandan_metal", "top": "mcu:block/shuri_bench_top", "holo": "mcu:block/shuri_bench_hologram", "band": "mcu:block/dome_generator_band"}, "elements": [
        m(2, 0, 2, 14, 1.5, 14), m(5, 1.5, 5, 11, 8, 11), lit(box(4.8, 4, 4.8, 11.2, 5, 11.2, six(whole, "#band"))), box(0, 8, 0, 16, 10, 16, faces),
        lit(box(3, 10, 8, 13, 20, 8.02, {f: (whole, "#holo") for f in ("north", "south")}))]})


# ------------------------------------------------------------------------------------------------ the spear
def spear():
    def tex(name, paint):
        write_png(TEX / "item" / f"wakandan_spear_{name}.png", 16, 16, paint)
    tex("shaft", lambda x, y: shade(grain("#3A2B2A", x, y, 1), 1.25 if x < 3 else 1) if y % 8 > 1 else grain(SILVER, x, y, 2))
    tex("metal", lambda x, y: shade(metal(SILVER, x, y, 1 + y % 3), 1.12 if x < 6 else 0.86))
    tex("glow", lambda x, y: shade(rgba(LIGHT), 1.18 if 4 < y < 11 else 1))
    tex("grip", lambda x, y: shade(rgba("#7A2230" if (x + y) % 4 else "#4C1420"), 1 + 0.1 * noise(x, y, 3)))
    # The blade towards the north, the hand at z 8. The game takes nothing beyond -16: drawn smaller, held bigger.
    parts = [(7.3, 7.3, -6, 8.7, 8.7, 28, "shaft"), (7.05, 7.05, 5, 8.95, 8.95, 11, "grip"), (6.7, 6.7, -8, 9.3, 9.3, -6, "metal"), (6.9, 6.9, 28, 9.1, 9.1, 30, "metal"), (7.5, 7.5, 30, 8.5, 8.5, 33, "metal"),
             (7.6, 5.4, -14, 8.4, 10.6, -8, "metal"), (7.65, 6, -19, 8.35, 10, -14, "metal"), (7.7, 6.7, -23, 8.3, 9.3, -19, "metal"), (7.75, 7.4, -26, 8.25, 8.6, -23, "metal"),
             (7.5, 7.5, -20, 8.5, 8.5, -8, "glow"), (7.6, 9.8, -9, 8.4, 11.6, -6.5, "metal"), (7.6, 4.4, -9, 8.4, 6.2, -6.5, "metal")]
    small = lambda v: 8 + (v - 8) * 0.7
    elements = []
    for *b, name in parts:
        e = box(*map(small, b), six((0, 0, 16, 16), f"#{name}"))
        if name == "glow":
            e["light_emission"] = 15
        elements.append(e)
    hand = t([78, 0, 0], [0, 3, 0.5], 1.2)
    dump(ASSETS / "models" / "item" / "wakandan_spear.json", {
        "textures": {"particle": "mcu:item/wakandan_spear_metal", **{k: f"mcu:item/wakandan_spear_{k}" for k in ("shaft", "metal", "glow", "grip")}}, "elements": elements,
        "display": {"thirdperson_righthand": hand, "thirdperson_lefthand": hand, "firstperson_righthand": t([12, 4, 0], [2, 3.4, -2], 1), "firstperson_lefthand": t([12, 4, 0], [2, 3.4, -2], 1),
                    "gui": t([35, 135, 0], [0.4, 0.4, 0], 0.62), "ground": t([0, 0, 0], [0, 2, 0], 0.7), "fixed": t([0, 90, 45], [0, 0, 0], 0.8)}})


# ------------------------------------------------------------------------------------------------ people
CAPE, BUN, PAD, COLLAR, SHAFT, BLADE = unfold(0, 32, 10, 18, 1), unfold(24, 32, 4, 4, 4), unfold(92, 34, 5, 4, 5), unfold(64, 16, 9, 2, 5), unfold(120, 0, 1, 34, 1), unfold(112, 0, 1, 6, 3)


def beard(face, i, j, colour):
    if face == "front" and (j == 7 and 1 <= i <= 6 or j == 6 and i in (1, 2, 5, 6)):
        return colour
    return colour if face in ("left", "right") and j == 7 and (i if face == "left" else 7 - i) < 3 else None


def dressed(look):
    """What {@code soldier} draws, and the parts of the people of Wakanda."""
    under = soldier(look)

    def px(x, y):
        hit = CAPE(x, y)
        if hit:
            return look["cape"](*hit, x, y) if "cape" in look else CLEAR
        hit = BUN(x, y)
        if hit:
            return shade(cloth(look.get("hair") or "#17120F", x, y, 2), 1.15 if hit[2] == 1 and hit[0] not in ("top", "bottom") else 0.95)
        hit = PAD(x, y)
        if hit:
            return look["pad"](*hit, x, y) if "pad" in look else CLEAR
        hit = COLLAR(x, y)
        if hit:
            return shade(rgba(look.get("rings", GOLD)), (1.12 if hit[2] == 0 else 0.82) + 0.06 * noise(x, y, 3))
        if SHAFT(x, y):
            return rgba("#3A2B2A") if y % 9 > 1 else rgba(SILVER)
        hit = BLADE(x, y)
        if hit:
            return rgba(LIGHT) if hit[0] in ("left", "right") and hit[1] == 1 else metal(SILVER, x, y, hit[2])
        if 64 <= x < 92 and 16 <= y < 32 or 64 <= x < 82 and 34 <= y < 60:
            return CLEAR
        return under(x, y)
    return px


def woven(colours, step=3):
    """Bands of cloth, triangles on every other one."""
    def cape(face, i, j, x, y):
        band = j // step
        c = colours[band % len(colours)]
        if band % 2 and (i + j) % 4 == 0:
            c = SILVER
        return shade(cloth(c, x, y, 12), 1.1 if i % 5 == 0 else 1)
    return cape


def fur(colour):
    return lambda face, i, j, x, y: shade(rgba(colour), 0.86 + 0.22 * noise(x, y, 13) - (0.2 if j == 3 and i % 2 else 0))


def royal(face, i, j):
    """Black, silver thread down the front, fangs around the neck."""
    if face == "front":
        if j == 1 and i in (1, 6) or j == 2 and i in (2, 5) or j == 3 and i in (3, 4):
            return SILVER
        if i in (3, 4) and j > 3 and j != 9:
            return "#5A4C9E" if j % 2 else "#2A2738"
        if i in (0, 7) and j % 3 == 1:
            return "#5A4C9E"
    return "#5A4C9E" if face == "back" and j in (1, 7) else None


def laboratory(face, i, j):
    if face == "front":
        if j < 2 and 2 <= i <= 5:
            return "#E98B2E"
        if (i + j) % 5 == 0 and j < 9:
            return "#E98B2E"
        if i in (0, 7):
            return "#2B2A35"
    return "#E98B2E" if face in ("left", "right") and j % 4 == 1 else None


def mountain(face, i, j):
    """Hide and wood, beads across the chest."""
    if face == "front":
        if i + j == 8 and j < 8:
            return "#E6DCC4"
        if j < 5 and i in (1, 2, 5, 6):
            return "#6E5238" if j % 2 else "#54402C"
    return "#3E3024" if j % 4 == 3 else None


def royal_guard(face, i, j):
    """Red, a harness of silver, a line of light over the heart."""
    if face == "front":
        if j < 7 and i in (1, 6) or j == 6 and 1 <= i <= 6:
            return SILVER
        if i in (3, 4) and j in (2, 3, 4):
            return LIGHT if j == 3 else "#6B1520"
        if j == 8:
            return GOLD
    if face == "back" and abs(i - 3.5) < 1:
        return SILVER
    return None


def border_guard(face, i, j):
    if face == "front":
        if abs(i - 3.5) + abs(j - 4) < 2.2:
            return SILVER if abs(i - 3.5) + abs(j - 4) > 1.2 else LIGHT
        if j in (0, 8):
            return SILVER
    return "#2F4E86" if face in ("left", "right") else None


def paint_on_face(colour, dots):
    return lambda face, i, j: colour if face == "front" and (i, j) in dots else None


def stole(a, b):
    """A band of woven cloth over one shoulder."""
    def chest_of(face, i, j):
        if face in ("front", "back"):
            k = i - j * 0.6 if face == "front" else 7 - i - j * 0.6
            if -0.5 < k < 2.6 and j < 11:
                return a if (i + j) % 3 else b
        return b if j == 11 else None
    return chest_of


def people():
    skins = ("#5B3A28", "#7A4F36", "#4A2E20", "#8A5B3E")
    looks = {
        "tchalla": dict(skin="#5F3D2A", eyes="#2A1A10", hair="#17120F", face=lambda f, i, j: beard(f, i, j, "#1C1512"), suit="#17161D", boots="#0F0E13", gloves="#5F3D2A", sleeve="#17161D",
                        chest=royal, coat="#17161D", belt="#5A4C9E", buckle=SILVER, rings=SILVER),
        "shuri": dict(skin="#6B4530", eyes="#2A1A10", hair="#1A1310", suit="#ECE6DA", boots="#2B2A35", gloves="#6B4530", sleeve="#ECE6DA", trousers="#2B2A35",
                      chest=laboratory, belt="#2B2A35", buckle="#E98B2E", rings="#E98B2E"),
        "mbaku": dict(skin="#4E3122", eyes="#2A1A10", hair="#14100D", face=lambda f, i, j: beard(f, i, j, "#14100D"), suit="#4A382A", boots="#2C2119", gloves="#4E3122", sleeve="#4E3122",
                      chest=mountain, coat="#3E3024", belt="#8A6A44", buckle="#E6DCC4", rings="#8A6A44", pad=fur("#B8AFA2"), cape=fur("#8D857A")),
        "spear_guard": dict(skin="#543524", eyes="#2A1A10", face=paint_on_face(GOLD, ((3, 1), (4, 1), (3, 2), (4, 2))), suit="#9C1F2B", boots="#3A1218", gloves="#2B2A35", sleeve="#6B1520", trousers="#3A1218",
                            chest=royal_guard, coat="#8A1A26", belt=GOLD, buckle=LIGHT, rings=GOLD, pad=lambda f, i, j, x, y: metal(SILVER, x, y, j)),
        "shield_guard": dict(skin="#6A4530", eyes="#2A1A10", hair="#14100D", suit="#1F2A44", boots="#14192A", gloves="#2B2A35", sleeve="#1F2A44", chest=border_guard, coat="#1F2A44", belt=SILVER, buckle=LIGHT,
                             rings=SILVER, pad=lambda f, i, j, x, y: shade(cloth("#2F4E86", x, y, 5), 1.1 if j == 0 else 1), cape=woven(["#2F4E86", "#1F2A44", "#7C63F0", "#1F2A44"])),
    }
    cloths = (("#C8662B", "#E9C04A", "#6B2F1A"), ("#2E7D6B", "#E9C04A", "#17443B"), ("#7A3FA0", "#F0E0B8", "#3F2058"), ("#C9A24A", "#A3282E", "#6A4A1E"))
    for n, (a, b, c) in enumerate(cloths):
        looks[f"citizen_{n}"] = dict(skin=skins[n], eyes="#2A1A10", hair="#17120F", suit=a, boots="#4A3324", gloves=skins[n], sleeve=a if n % 2 else skins[n], trousers=c, chest=stole(b, c), coat=a, belt=c, buckle=b,
                                     rings=b)
    for name, look in looks.items():
        write_png(TEX / "entity" / "wakandan" / f"{name}.png", 128, 64, dressed(look))


# ------------------------------------------------------------------------------------------------ what one finds
def loot():
    chest("wakanda_treasury", [[item("mcu:wakandan_spear")], [item("mcu:heart_shaped_herb", 1), item("mcu:vibranium_ingot", 3, 2, 4)]],
          [item("mcu:raw_vibranium", 5, 1, 4), item("minecraft:gold_ingot", 5, 4, 12), item("minecraft:emerald", 5, 4, 10), item("minecraft:diamond", 3, 1, 4), item("minecraft:amethyst_shard", 4, 4, 10)], (5, 8))
    chest("wakanda_laboratory", [[item("mcu:vibranium_ingot", 1, 1, 3)]],
          [item("mcu:raw_vibranium", 4, 1, 3), item("minecraft:redstone", 5, 6, 16), item("minecraft:quartz", 4, 4, 12), item("mcu:raw_titanium", 4, 2, 6), item("minecraft:amethyst_shard", 5, 4, 10)], (4, 7))
    for name in ("wakandan_spear_guard", "wakandan_shield_guard"):
        body(name, [item("minecraft:emerald", 1, 0, 2)], "mcu:wakandan_spear", 0.1)
    dump(DATA / "loot_table" / "gameplay" / "wakanda_challenge.json", {"type": "minecraft:gift", "pools": [
        {"rolls": 1, "entries": [item("mcu:heart_shaped_herb")]}, {"rolls": 1, "entries": [item("mcu:wakandan_spear", 1), item("mcu:vibranium_ingot", 2, 2, 3)]}]})


if __name__ == "__main__":
    blocks()
    generator()
    base_generator()
    bench()
    spear()
    people()
    loot()
    print("wakanda written")
