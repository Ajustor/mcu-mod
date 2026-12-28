"""The Arc Motor for Create: block models and textures, block states, and the recipe and loot that only load along with Create.

Usage: python tools/gen_arc_motor.py     (the reactors in it: tools/gen_reactors.py)
"""
import gen_reactors
from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade

DATA = ASSETS.parent.parent / "data" / "mcu"
SIDES = ("north", "south", "east", "west", "up", "down")


def steel(x, y):                                    # plates of the housing, bolted
    c = shade(rgba("#6F7680"), 0.92 + 0.1 * noise(x, y // 3, 311))
    if x in (0, 15) or y in (0, 15):
        return shade(c, 1.25 if y == 0 or x == 0 else 0.62)
    if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        return shade(c, 0.45)
    return shade(c, 0.7) if x in (1, 14) else c


def dark(x, y):
    c = shade(rgba("#33383F"), 0.88 + 0.18 * noise(x, y, 312))
    return shade(c, 1.35) if y == 0 or x == 0 else shade(c, 0.6) if y == 15 or x == 15 else c


def coil(x, y):                                     # copper wound tight
    return shade(rgba("#C8743C"), (1.18, 0.96, 0.62)[(x + y // 6) % 3] * (0.95 + 0.08 * noise(x, y, 313)))


def socket(x, y):                                   # nothing in it: contacts around a hole
    d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5
    if d > 15.4:
        return CLEAR
    if d > 12.4:
        return shade(rgba("#565D66"), 1.25 if x + y < 26 else 0.7 if x + y > 36 else 1.0)
    if d > 9 and (abs(x - 15.5) < 2 or abs(y - 15.5) < 2):
        return shade(rgba("#C8743C"), 1.15 if x + y < 30 else 0.8)
    return shade(rgba("#15171B"), 0.8 + 0.4 * noise(x, y, 314))


def model(name, reactor, lit):
    """Facing north: the shaft comes out there, the reactor is at the back."""
    def box(low, high, texture):
        return {"from": list(low), "to": list(high), "faces": {f: {"texture": f"#{texture}"} for f in SIDES}}
    elements = [box((3, 3, 2), (13, 13, 4), "frame"), box((4.4, 4.4, 4), (11.6, 11.6, 6), "coil"), box((3.6, 3.6, 6), (12.4, 12.4, 12), "plate"),
                box((3, 3, 12.6), (13, 13, 14.4), "frame"), box((6, 6, 1.2), (10, 10, 2), "plate")]
    # Its light gets out between the plates, on every side.
    glow = [box((4, 4, 12), (12, 12, 12.6), "glow")]
    for x, y, w, h in ((5.4, 3.5, 1, 9), (9.6, 3.5, 1, 9), (3.5, 5.4, 9, 1), (3.5, 9.6, 9, 1)):
        glow.append(box((x, y, 7.6), (x + w, y + h, 11), "glow"))
    if not reactor:
        elements.append({"from": [2.4, 2.4, 14.45], "to": [13.6, 13.6, 14.45], "faces": {"south": {"texture": "#socket", "uv": [0, 0, 16, 16]}}})
    for element in glow:
        if lit:
            element["light_emission"] = 15
        elements.append(element)
    if reactor:                                     # plugged in, it sticks out
        elements += gen_reactors.elements(reactor - 1, lit, 0.74, 13.9, 0.48)
    dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": {
        "plate": "mcu:block/arc_motor", "frame": "mcu:block/arc_motor_dark", "coil": "mcu:block/arc_motor_coil", "socket": "mcu:block/arc_motor_socket", "glow": "mcu:block/arc_motor_glow" + ("_on" if lit else "")} | (gen_reactors.textures(reactor - 1, lit) if reactor else {}) | {"particle": "mcu:block/arc_motor"},
        "elements": elements, "display": {"gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]}}})


def box(low, high, texture, sides=SIDES):
    return {"from": list(low), "to": list(high), "faces": {f: {"texture": f"#{texture}"} for f in sides}}


def generator(name, reactor, lit):
    """The Arc Generator, a placeholder: the reactor faces south."""
    elements = [box((0, 0, 0), (16, 4, 16), "frame"), box((1, 4, 1), (15, 15, 13), "plate"), box((2, 4, 13), (14, 14, 14.4), "frame"), box((3, 15, 3), (13, 16, 11), "coil")]
    if reactor:
        elements += gen_reactors.elements(reactor - 1, lit, 0.74, 13.9, 0.48)
    else:
        elements.append({"from": [2.4, 2.4, 14.45], "to": [13.6, 13.6, 14.45], "faces": {"south": {"texture": "#socket", "uv": [0, 0, 16, 16]}}})
    dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": {
        "plate": "mcu:block/arc_motor", "frame": "mcu:block/arc_motor_dark", "coil": "mcu:block/arc_motor_coil", "socket": "mcu:block/arc_motor_socket"}
        | (gen_reactors.textures(reactor - 1, lit) if reactor else {}) | {"particle": "mcu:block/arc_motor"},
        "elements": elements, "display": {"gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}}})


def cable():
    """A placeholder too: a middle, an arm to the north, and three pieces in a row for the item."""
    middle, arm = box((6, 6, 6), (10, 10, 10), "frame"), box((6.5, 6.5, 0), (9.5, 9.5, 6), "coil")
    for name, elements in (("core", [middle]), ("arm", [arm]), ("item", [middle, arm, box((6.5, 6.5, 10), (9.5, 9.5, 16), "coil")])):
        dump(ASSETS / "models" / "block" / f"stark_cable_{name}.json", {"parent": "minecraft:block/block", "textures": {
            "frame": "mcu:block/arc_motor_dark", "coil": "mcu:block/arc_motor_coil", "particle": "mcu:block/arc_motor_coil"}, "elements": elements})


def main():
    for name, paint in (("arc_motor", steel), ("arc_motor_dark", dark), ("arc_motor_coil", coil),
                        ("arc_motor_glow", lambda x, y: shade(rgba("#20343A"), 0.9 + 0.2 * noise(x, y, 315))),
                        ("arc_motor_glow_on", lambda x, y: shade(rgba("#7DF3FF"), 0.94 + 0.12 * noise(x, y, 315)))):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
    write_png(TEX / "block" / "arc_motor_socket.png", 32, 32, socket)
    model("arc_motor_0", 0, False)
    for i in range(1, 5):
        model(f"arc_motor_{i}", i, False)
        model(f"arc_motor_{i}_on", i, True)
    generator("arc_generator_0", 0, False)          # their block states come from McuModelProvider
    for i in range(1, 5):
        generator(f"arc_generator_{i}", i, False)
        generator(f"arc_generator_{i}_on", i, True)
    cable()
    turns = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
    dump(ASSETS / "blockstates" / "arc_motor.json", {"variants": {
        f"facing={facing},lit={str(lit).lower()},reactor={i}": {"model": f"mcu:block/arc_motor_{i}" + ("_on" if lit and i else "")} | turn
        for facing, turn in turns.items() for i in range(5) for lit in (False, True)}})
    dump(ASSETS / "items" / "arc_motor.json", {"model": {"type": "minecraft:model", "model": "mcu:block/arc_motor_1_on"}})
    only = {"fabric:load_conditions": [{"condition": "fabric:all_mods_loaded", "values": ["create"]}]}
    dump(DATA / "recipe" / "arc_motor.json", only | {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["ICI", "CBC", "ISI"],
         "key": {"I": "create:iron_sheet", "C": "create:copper_sheet", "B": "create:brass_casing", "S": "create:shaft"}, "result": {"id": "mcu:arc_motor", "count": 1}})
    dump(DATA / "loot_table" / "blocks" / "arc_motor.json", only | {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "mcu:arc_motor"}],
         "condition": {"type": "minecraft:survives_explosion"}}]})


if __name__ == "__main__":
    main()
