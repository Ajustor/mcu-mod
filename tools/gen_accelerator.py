"""The particle accelerator and the new element that comes out of it: models and textures. Same metals as the arc reactors.

Usage: python tools/gen_accelerator.py [--preview picture.png]     with --preview, only the picture is written
"""
import math
import sys

import gen_reactors
from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_reactors import DISPLAY, METALS, Shape, light
from gen_suit_textures import noise, shade

EIGHTH = 22.5


# ------------------------------------------------------------------------------------------------ textures
def panel(x, y):                                    # a side of the base: a frame, screws, vents at the bottom; 9 x 13 of it shows
    c = shade(rgba("#717985"), 0.93 + 0.1 * noise(x, y // 3, 421))
    if y == 0 or x == 0:
        return shade(c, 1.28)
    if x in (8, 9) or y in (12, 13):
        return shade(c, 0.6)
    if (x, y) in ((2, 2), (6, 2)):
        return shade(c, 0.4)
    if 2 <= x <= 6 and y in (7, 9, 11):
        return shade(rgba("#1C1F24"), 0.9 + 0.2 * noise(x, y, 422))
    return shade(c, 1.15) if 2 <= x <= 6 and y in (8, 10) else c


def tread(x, y):                                    # the deck around the crucible
    c = shade(rgba("#4A515B"), 0.9 + 0.14 * noise(x, y, 423))
    return shade(c, 1.35) if (x + y) % 4 == 0 and (x - y) % 8 < 4 else c


# The new element: half of its halo; from the middle to the sides of the triangle; how wide they are; how far up its middle is.
HALO, SIDE, BAR, UP = 9, 3.6, 1.3, 1.8


def halo(x, y):
    """The light around the new element, a hollow triangle, point down: over its model, and brighter still in the accelerator."""
    dx, dy = (x - 15.5) * HALO / 16, (y - 15.5) * HALO / 16 + UP
    near = max(-dy, *(dy * 0.5 + side * dx * 0.866 for side in (1, -1)))
    off = max(0.0, abs(near - SIDE + BAR / 2) - BAR / 2, math.hypot(dx, dy) - 2 * SIDE)
    glow = max(0.0, 1 - off / 2.3) ** 2
    if glow < 0.02:
        return CLEAR
    r, g, b = (round(low + (high - low) * glow) for low, high in ((0x2F, 0xF4), (0xB8, 0xFE), (0xF4, 0xFF)))
    return r, g, b, round(215 * glow)


def core(x, y):
    return shade(rgba("#F6FEFF"), 0.98 + 0.03 * noise(x, y, 424))


OWN = {"panel": panel, "tread": tread}


# ------------------------------------------------------------------------------------------------ shapes
def accelerator():
    """Seen from above: what gen_reactors calls the front is the top here."""
    s = Shape()
    # The base has eight sides, and stands on a step.
    s.disc(8, 7.7, 0, 1.1, "dark").disc(8, 7.1, 1.1, 1.9, "steel").disc(8, 5.6, 1.9, 8.8, "panel")
    s.ring(8, 5.5, 6.3, 1.9, 8.6, "steel", phase=EIGHTH, half=0.55).ring(8, 6.3, 6.6, 2.4, 3.4, "gold", phase=EIGHTH, half=0.3)
    s.ring(8, 5.4, 5.75, 5.1, 5.7, "light", glow=True)
    s.disc(8, 6.3, 8.8, 9.5, "silver").disc(8, 5.7, 9.5, 9.7, "tread")
    # A socket on each side, where a cable comes in.
    for angle in (0, 90, 180, 270):
        s.block(6.2, 13.2, 6.2, 9.8, 15.1, 9.8, "copper", angle).block(6.7, 15, 6.7, 9.3, 15.3, 9.3, "dark", angle)
        s.block(5.2, 14.4, 5.2, 10.8, 16, 6.3, "steel", angle).block(5.2, 14.4, 9.7, 10.8, 16, 10.8, "steel", angle)
        s.block(5.2, 14.4, 6.3, 6.3, 16, 9.7, "steel", angle).block(9.7, 14.4, 6.3, 10.8, 16, 9.7, "steel", angle)
        for x in (6.3, 9.1):
            s.block(x, 14.8, 7.5, x + 0.6, 15.7, 8.5, "copper", angle)
        for x in (5.45, 9.95):                      # bolts
            for z in (5.45, 9.95):
                s.block(x, 15.6, z, x + 0.6, 16.02, z + 0.6, "gold", angle)
        s.block(6.9, 13.6, 1.9, 9.1, 15, 5.3, "dark", angle)
    # Four legs carry the ring.
    for angle in (45, 135, 225, 315):
        s.block(7.1, 13, 8.6, 8.9, 14.5, 11.2, "steel", angle).block(6.7, 12.8, 9.5, 9.3, 13.4, 10.1, "silver", angle)
    # The ring: a gutter the beam runs over, low enough to see it, and a magnet across it on each side.
    s.ring(8, 4.9, 7.2, 11, 11.6, "dark").ring(8, 6.6, 7.2, 11.6, 12, "steel").ring(8, 6.45, 7.35, 12, 12.3, "silver")
    s.ring(8, 4.8, 5.2, 11.6, 12.1, "silver").ring(8, 5.75, 6.05, 11.6, 11.7, "light", glow=True)
    s.ring(8, 4.6, 7.45, 13.5, 14.1, "dark", half=1.05).ring(8, 4.5, 5, 12.95, 13.9, "steel", half=0.8).ring(8, 7.2, 7.5, 10.9, 13.5, "dark", half=1.05)
    s.ring(8, 5.3, 6.7, 13.35, 14.35, "copper", half=1.3).ring(8, 7.15, 7.75, 11.6, 13.2, "copper", half=1.3)
    s.ring(8, 5.85, 6.15, 14.1, 14.45, "gold", half=0.35)
    s.ring(8, 6.85, 8, 10.8, 13.9, "steel", phase=EIGHTH, half=0.5).ring(8, 7.2, 7.7, 13.9, 14.1, "gold", phase=EIGHTH, half=0.25)
    # The crucible, and the nozzle that turns the beam on it.
    s.disc(8, 2.6, 9.7, 10.2, "steel").disc(8, 1.3, 10.2, 11, "dark").disc(8, 2.2, 11, 11.4, "copper")
    s.ring(12, 1.8, 2.3, 11.2, 12.5, "silver").picture(1.75, 11.75, "glare")
    s.ring(3, 2, 2.5, 12.4, 13.2, "gold", phase=30, half=0.3)
    s.ring(1, 3.5, 5, 12.2, 13, "silver", phase=EIGHTH, half=0.45).ring(1, 3.1, 3.5, 12.4, 12.8, "light", phase=EIGHTH, half=0.2, glow=True)
    return s


def new_element():
    """As it leaves the accelerator in the film: a hollow triangle of light, point down. The clamps that hold it there are the machine's."""
    s, at, cut = Shape(), (8, 8 + UP), BAR * 0.6    # cut: what each side leaves of the corner
    s.ring(3, SIDE - BAR, SIDE, 8 - BAR / 2, 8 + BAR / 2, "core", half=SIDE * math.sqrt(3) - cut, glow=True, around=at)
    s.ring(3, 2 * SIDE - 2 * BAR, 2 * SIDE - cut * 0.866, 8.03 - BAR / 2, 7.97 + BAR / 2, "core", phase=60, half=cut * 0.5, glow=True, around=at)
    return s.picture(HALO, 8, "halo")                # in the middle: in front, it would hide the light the game adds (NewElementGlow)


def holder():
    """What holds the new element up over the crucible: three grooved clamps in a dark ring, on a foot. Same scale as the element."""
    s, at = Shape(), (8, 8 + UP)
    s.ring(20, 8.0, 9.3, 7.1, 8.9, "dark", around=at).ring(20, 9.3, 9.8, 6.9, 9.1, "silver", around=at)
    s.ring(3, 8.2, 9.0, 6.8, 9.2, "silver", half=0.4, around=at)    # a screw over each clamp
    s.ring(3, 9.2, 10.1, 6.7, 9.3, "steel", phase=60, half=1, around=at)
    for angle in (0, 120, 240):
        s.block(7.5, at[1] + SIDE + 0.6, 7.7, 8.5, at[1] + 8.1, 8.3, "dark", angle, around=at)
        for x in (6.95, 8.5):
            s.block(x, at[1] + SIDE - 0.1, 7.45, x + 0.55, at[1] + 8.1, 8.55, "steel", angle, around=at)
    s.block(7.1, at[1] + 9.7, 7.1, 8.9, at[1] + 12.6, 8.9, "copper", 180, around=at)
    return s


# ------------------------------------------------------------------------------------------------ models
def glare(on):
    """At the bottom of the crucible."""
    def px(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 7.8:
            return CLEAR
        return shade(rgba("#C9F9FF" if on else "#39454B"), 1.0 if d < 3 else 0.86 if d < 5.5 else 0.68)
    return px


def elements(shape, on, upright):
    """upright: the front of the shape becomes the top of the model."""
    def at(p):
        return [round(c, 4) for c in ((p[0], p[2], 16 - p[1]) if upright else p)]
    names = {"south": "up", "north": "down", "up": "north", "down": "south"} if upright else {}
    out = []
    for low, high, texture, angle, glow, around in shape.parts:
        a, b = at(low), at(high)
        element = {"from": [min(p) for p in zip(a, b)], "to": [max(p) for p in zip(a, b)]}
        if angle % 360:
            element["rotation"] = {"origin": at((*around, 8)), "axis": "y" if upright else "z", "angle": round((angle + 180) % 360 - 180, 3)}
        w, h, d = (high[i] - low[i] for i in range(3))
        if d == 0:
            element["faces"] = {names.get(f, f): {"texture": f"#{texture}", "uv": uv} for f, uv in (("south", [0, 0, 16, 16]), ("north", [16, 0, 0, 16]))}
        else:                                       # two pixels a unit, lying with the longest side
            size = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
            if upright:
                size |= {"east": (h, d), "west": (h, d)}
            element["faces"] = {names.get(f, f): {"texture": f"#{texture}", "uv": [0, 0, round(min(16, u * 2), 3), round(min(16, v * 2), 3)]} for f, (u, v) in size.items()}
        if glow and on:
            element |= {"light_emission": 15, "shade_direction_override": "up"}
        out.append(element)
    return out


def main():
    metals = {name: f"mcu:block/reactor_{name}" for name in METALS}
    for name, paint in OWN.items():
        write_png(TEX / "block" / f"accelerator_{name}.png", 16, 16, paint)
    for on in (False, True):
        end = "_on" if on else ""
        write_png(TEX / "block" / f"accelerator_glare{end}.png", 16, 16, glare(on))
        used = metals | {name: f"mcu:block/accelerator_{name}" for name in OWN} | {"light": f"mcu:block/reactor_light{end}", "glare": f"mcu:block/accelerator_glare{end}", "particle": "mcu:block/reactor_steel"}
        dump(ASSETS / "models" / "block" / f"particle_accelerator{end}.json", {"parent": "minecraft:block/block", "textures": used, "elements": elements(accelerator(), on, True),
             "display": {"gui": gen_reactors.pose([30, 225, 0], [0, 0, 0], 0.72)}})
    write_png(TEX / "block" / "new_element_halo.png", 32, 32, halo)
    write_png(TEX / "block" / "new_element_core.png", 16, 16, core)
    dump(ASSETS / "models" / "item" / "new_element.json", {"gui_light": "front", "display": DISPLAY, "elements": elements(new_element(), True, False),
         "textures": metals | {"halo": "mcu:block/new_element_halo", "core": "mcu:block/new_element_core", "particle": "mcu:block/new_element_core"}})
    dump(ASSETS / "models" / "item" / "accelerator_holder.json", {"elements": elements(holder(), False, False), "textures": metals | {"particle": "mcu:block/reactor_steel"}})
    dump(ASSETS / "items" / "accelerator_holder.json", {"model": {"type": "minecraft:model", "model": "mcu:item/accelerator_holder"}})


def preview(path, size=520):
    """Without the game: the machine from three heights, the element from the front, from the side and small."""
    from PIL import Image

    def turned(shape, spin):
        shape.parts = [(low, high, texture, angle + spin, glow, around) for low, high, texture, angle, glow, around in shape.parts]
        return shape

    def held():
        shape = holder()
        shape.parts += new_element().parts
        return shape
    before = gen_reactors.METALS, gen_reactors.SHAPES
    machine = METALS | OWN | {"glare": glare(True)}
    gem = METALS | {"halo": lambda x, y: CLEAR, "core": core}      # its halo only shows in the game
    sheet = Image.new("RGB", (size * 3, size * 2))
    for i, (metals, shape, spin, yaw, pitch, across) in enumerate((
            (machine, accelerator, 22, 0, -62, 21), (machine, accelerator, 30, 0, -35, 21), (machine, accelerator, 0, 0, -80, 21),
            (gem, new_element, 0, 0, 0, 19), (gem, new_element, 0, -24, 12, 19), (gem, held, 0, -24, 12, 24))):
        gen_reactors.METALS, gen_reactors.SHAPES = metals, (lambda: turned(shape(), spin),)
        sheet.paste(Image.fromarray(gen_reactors.draw(0, yaw, pitch, True, size, across)[0]), (i % 3 * size, i // 3 * size))
    gen_reactors.METALS, gen_reactors.SHAPES = before
    sheet.save(path)


if __name__ == "__main__":
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1])
    else:
        main()
