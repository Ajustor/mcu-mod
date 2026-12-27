"""Everything drawn for the third act: Ultron, his drones and the shells on their hooks, the machines, the town that rises, the loot.

The bodies that walk are in ultron_bodies.py.
Usage: python tools/gen_ultron.py
"""
import json
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_hero_assets import ASSETS, TEX, box, dump, six, t  # noqa: E402
from gen_hydra import chest, item  # noqa: E402
from gen_phase2_assets import DATA  # noqa: E402
from gen_placeholder_textures import CLEAR, rgba, write_png  # noqa: E402
from gen_suit_textures import noise, shade  # noqa: E402
import gen_suit_models as g  # noqa: E402
from gen_suit_models import Box, pair, panel, rect, seam  # noqa: E402

OUT = TEX / "entity" / "ultron"
RED, EMBER, COLD = "#FF3A2C", "#FF7A3C", "#8FE4FF"


# ------------------------------------------------------------------------------------------------ the one that flies
def carrier():
    """One unit is an eighth of a block, the bow is -z, up is -y, the ground 0."""
    col = g.hexc
    metal, dark, trim, lamp = col("#7F868F"), col("#2C3036"), col("#8A5A44"), col(RED)
    line, ink = seam(metal), seam(dark)

    def layers(colour, tall, step, width=0.14):
        return [("line", colour, -1, y * step, 199, y * step, width) for y in range(1, int(tall / step) + 1)]

    def ribs(colour, length, step, width=0.14):
        return [("line", colour, x * step, -1, x * step, 99, width) for x in range(1, int(length / step) + 1)]
    hull = panel(metal, around=layers(line, 9, 2), top=layers(line, 30, 4) + ribs(line, 12, 4))
    under = panel(dark, around=ribs(ink, 30, 1.5), bottom=layers(ink, 30, 2))
    face = panel(dark, front=[rect(lamp, 1, 1, 7, 1.7), ("disc", lamp, 4, 3, 0.7)], sides=layers(ink, 5, 1.5))
    pod = panel(metal, around=layers(line, 8, 2.5), bottom=[("disc", lamp, 2, 3.5, 1.5)], top=layers(line, 9, 2))
    arm, tip = panel(trim, around=layers(seam(trim), 9, 2)), panel(dark, around=ribs(ink, 9, 1))
    body = [Box("body", -4, -9, -7, 8, 4, 14, hull, rot=(4, 0, 0)), Box("body", -3, -5.5, -5, 6, 2, 11, under), Box("body", -4, -8, -10, 8, 4, 4, face, rot=(-8, 0, 0)),
            Box("body", -1, -11, -4, 2, 3, 10, arm, rot=(8, 0, 0)), Box("body", -2.5, -8.5, 6, 5, 3, 4, under)]
    body += pair("body", -10, -8, -3, 6, 1.5, 5, arm, rot=(0, 8, 6)) + pair("body", -14, -10, -4, 4, 5, 7, pod, rot=(0, 0, 4)) + pair("body", -13, -9.5, 3, 2, 2, 6, tip)
    # What it holds the others with.
    body += pair("body", -3.5, -4, -3, 1, 4, 1.5, tip, rot=(0, 0, 14)) + pair("body", -3.5, -4, 3, 1, 4, 1.5, tip, rot=(0, 0, 14))
    g.ATLAS_W = 128
    g.GLOWING.add(lamp)
    height = g.pack(body)
    g.paint_boxes("mark", body)
    res = g.PX * g.SCALE
    art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
    for b in body:
        for side, area in b.faces().items():
            u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[side]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    Image.fromarray(art).save(OUT / "ultron_carrier.png", optimize=True)
    Image.fromarray(np.where((art == lamp).all(-1)[..., None], art, 0).astype(np.uint8)).save(OUT / "ultron_carrier_glow.png", optimize=True)
    path = ASSETS / "ship_models" / "ultron_carrier.json"
    path.write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "groups": {"hull": [b.to_json() for b in body]}}, indent=1) + "\n", encoding="utf-8", newline="\n")


# ------------------------------------------------------------------------------------------------ the town that rises
def rubble():
    def px(x, y):
        c = shade(rgba("#8B8780"), 0.8 + 0.3 * noise(x // 2, y // 2, 3) + 0.12 * noise(x, y, 8))
        crack = abs(math.sin(x * 0.35 + 2.2 * noise(x // 6, y // 6, 5)) * 9 + 16 - y) < 0.8
        return shade(c, 0.5) if crack or x in (0, 31) or y in (0, 31) else shade(c, 1.25) if y < 3 else c
    write_png(OUT / "rubble.png", 32, 32, px)


def veil():
    """Dust that hangs around it, without seams from side to side nor from top to bottom."""
    size, layers = 256, []
    for octave, cells in enumerate((4, 8, 16, 32)):
        rnd = random.Random(70 + octave)
        layers.append(([[rnd.random() for _ in range(cells)] for _ in range(cells)], cells, 0.5 ** (octave + 1)))

    def at(grid, n, x, y):
        fx, fy = x * n / size, y * n / size
        ix, iy = int(fx), int(fy)
        a, b = fx - ix, fy - iy
        a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
        return (grid[iy % n][ix % n] * (1 - a) + grid[iy % n][(ix + 1) % n] * a) * (1 - b) + (grid[(iy + 1) % n][ix % n] * (1 - a) + grid[(iy + 1) % n][(ix + 1) % n] * a) * b

    def px(x, y):
        v = sum(at(grid, n, x, y) * k for grid, n, k in layers)
        alpha = max(0.0, min(1.0, (v - 0.33) * 3.2))
        light = int(196 + 50 * (v - 0.45))
        return light, light - 5, light - 14, int(alpha * 235)
    write_png(OUT / "veil.png", size, size, px)


# ------------------------------------------------------------------------------------------------ blocks
def element(coords, tex, lit=0, turn=None, uv=(0, 0, 16, 16)):
    e = box(*coords, six(uv, f"#{tex}"))
    if turn:
        axis, angle = turn
        e["rotation"] = {"origin": [(coords[0] + coords[3]) / 2, (coords[1] + coords[4]) / 2, (coords[2] + coords[5]) / 2], "axis": axis, "angle": angle}
    if lit:
        e["light_emission"] = lit
    return e


def model(name, particle, textures, elements, **more):
    dump(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": {"particle": f"mcu:block/{particle}", **{k: f"mcu:block/{v}" for k, v in textures.items()}}, "elements": elements, **more})


def blocks():
    def sheet(colour, seed, step=5):
        def px(x, y):
            c = shade(rgba(colour), 0.93 + 0.12 * noise(x, y, seed))
            return shade(c, 1.35) if y == 0 or x == 0 else shade(c, 0.62) if y == 15 or x == 15 else shade(c, 0.78) if y % step == step - 1 else c
        return px

    def light(colour, dim=1.0):
        return lambda x, y: shade(rgba(colour), dim * (1.12 - 0.04 * abs(x - 7.5)))

    def vent(colour, dim):
        return lambda x, y: shade(rgba(colour), dim) if y % 4 in (1, 2) and 2 <= x <= 13 else shade(rgba("#2B2F35"), 0.95 + 0.1 * noise(x, y, 2))
    for name, px in (("ultron_plate", sheet("#7D848D", 3)), ("ultron_dark", sheet("#33383F", 5, 4)), ("ultron_rust", sheet("#7A5442", 7)), ("ultron_red", light(RED)), ("ultron_red_off", light("#4A2320")),
                     ("ultron_vent", vent(RED, 1.0)), ("ultron_vent_off", vent("#3E2B2A", 1.0)), ("sokovia_core_glow", light(COLD)), ("sokovia_core_dim", light("#4C8FA8", 0.8)), ("vibranium_ring", sheet("#8F97B4", 9, 4))):
        write_png(TEX / "block" / f"{name}.png", 16, 16, px)

    # The engine: a spindle between two cups, held by four ribs, wider than its block.
    for name, core in (("lit", "sokovia_core_glow"), ("off", "sokovia_core_dim")):
        ribs = [element((x, -1, z, x + 2, 25, z + 2), "ring", turn=(axis, angle)) for x, z, axis, angle in ((-3, 7, "z", 0), (17, 7, "z", 0), (7, -3, "x", 0), (7, 17, "x", 0))]
        model(f"sokovia_core_{name}", "vibranium_ring", {"ring": "vibranium_ring", "dark": "ultron_dark", "core": core}, [
            element((1, 0, 1, 15, 3, 15), "dark"), element((3, 3, 3, 13, 5, 13), "ring"), element((6, 5, 6, 10, 19, 10), "core", 15), element((4.6, 8, 4.6, 11.4, 16, 11.4), "core", 15, ("y", 45)),
            element((3, 19, 3, 13, 21, 13), "ring"), element((1, 21, 1, 15, 24, 15), "dark"), *ribs,
            element((-3, 11, 7, 1, 13, 9), "dark"), element((15, 11, 7, 19, 13, 9), "dark"), element((7, 11, -3, 9, 13, 1), "dark"), element((7, 11, 15, 9, 13, 19), "dark"),
            element((-3.2, 11.4, 6.8, -2.8, 12.6, 9.2), "core", 15), element((18.8, 11.4, 6.8, 19.2, 12.6, 9.2), "core", 15)], ambientocclusion=False)
    # The desk of the assembler: a drum, two arms over it, a big handle in front.
    for name, red, vents in (("on", "ultron_red", "ultron_vent"), ("off", "ultron_red_off", "ultron_vent_off")):
        lit = 13 if name == "on" else 0
        model(f"drone_assembler_{name}", "ultron_dark", {"plate": "ultron_plate", "dark": "ultron_dark", "rust": "ultron_rust", "red": red, "vent": vents}, [
            element((0, 0, 0, 16, 9, 15), "plate"), element((-0.2, 2, 2, 16.2, 7, 13), "vent", lit), element((1, 9, 1, 15, 11, 14), "dark"), element((3, 11, 4, 13, 12, 12), "rust"),
            element((5.5, 12, 5.5, 10.5, 13.5, 10.5), "red", lit), element((0.5, 11, 1, 2.5, 22, 3), "plate"), element((13.5, 11, 1, 15.5, 22, 3), "plate"), element((0.5, 20, 1, 15.5, 22, 4), "dark"),
            element((6.5, 15.5, 6.5, 9.5, 20, 9.5), "plate"), element((6, 19.5, 2, 10, 21.5, 10), "rust"), element((2, 2.5, 15, 14, 7.5, 16), "dark"),
            element((7, 1.5, 15.5, 9, 8.5, 17.5), "rust", turn=("x", 22.5 if name == "on" else -22.5)), element((3, 5.6, 16, 5, 6.6, 16.2), "red", lit), element((11, 5.6, 16, 13, 6.6, 16.2), "red", lit)])
    def screen(x, y):
        if x in (0, 15) or y in (0, 15):
            return rgba("#2A2D32")
        words = {2: 9, 4: 12, 6: 7, 8: 11, 10: 5}
        if y in words and 2 <= x <= words[y] and (x * 7 + y * 3) % 5:
            return shade(rgba(RED), 1.1)
        return shade(rgba(RED), 1.2) if y == 13 and 2 <= x <= 4 else shade(rgba("#2A1210"), 1 + 0.1 * (y % 2))
    write_png(TEX / "block" / "transmitter_ultron.png", 16, 16, screen)
    desk = json.loads((ASSETS / "models" / "block" / "transmitter_hydra.json").read_text(encoding="utf-8"))
    desk["textures"]["screen"] = "mcu:block/transmitter_ultron"
    dump(ASSETS / "models" / "block" / "transmitter_ultron.json", desk)


def core_item():
    """What is left of him: a cage of bright metal, one side torn, and an ember in it that has gone out."""
    def px(x, y):
        dx, dy = x - 7.5, y - 7.5
        away, turn = math.hypot(dx, dy), math.atan2(dy, dx)
        if away < 2.2:
            return shade(rgba("#C9402F"), 1.25 - 0.16 * away)
        if away < 3.4:
            return shade(rgba("#4A1B18"), 1.0)
        if away > 7.3 or 5.2 < away and -1.0 < turn < -0.35:
            return CLEAR
        if away < 4.6:
            return shade(rgba("#2B2D3A"), 1.0 if int((turn + math.pi) * 4) % 2 else 1.5)
        c = shade(rgba("#A9B2C4"), 0.95 + 0.12 * noise(x, y, 4))
        if away > 6.5:
            return shade(c, 0.62)
        return shade(c, 0.6) if abs((turn + math.pi) % (math.pi / 3) - 0.5) < 0.13 else shade(c, 1.35 if dx + dy < -4 else 0.8 if dx + dy > 4 else 1.05)
    write_png(TEX / "item" / "ultron_core.png", 16, 16, px)


# ------------------------------------------------------------------------------------------------ what they leave
def loot():
    def body(name, pools):
        dump(DATA / "loot_table" / "entities" / f"{name}.json", {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": entries} for entries in pools]})
    body("ultron_sentinel", [[item("minecraft:iron_nugget", 3, 2, 6), item("minecraft:redstone", 2, 1, 3)]])
    body("ultron_striker", [[item("minecraft:iron_nugget", 3, 2, 6), item("minecraft:iron_ingot", 1, 1, 2)]])
    body("ultron_carrier", [[item("minecraft:iron_ingot", 1, 2, 5)], [item("mcu:titanium_ingot", 1, 0, 2)]])
    body("ultron", [[item("mcu:vibranium_ingot", 1, 4, 7)], [item("minecraft:netherite_scrap", 1, 2, 3)], [item("mcu:titanium_ingot", 1, 6, 10)]])
    dump(DATA / "loot_table" / "blocks" / "drone_shell.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [item("minecraft:iron_ingot", 1, 1, 2)]}]})
    parts = [item("minecraft:iron_ingot", 6, 4, 10), item("minecraft:redstone", 5, 6, 14), item("mcu:titanium_ingot", 4, 2, 5), item("minecraft:copper_ingot", 4, 6, 14), item("minecraft:quartz", 3, 4, 10)]
    chest("drone_factory", [[item("mcu:vibranium_ingot", 1, 1, 2)]], parts + [item("minecraft:diamond", 3, 1, 3), item("mcu:palladium_ingot", 3, 1, 3)], (4, 7))
    chest("sokovia", [[item("minecraft:golden_apple", 1, 1, 3)]], [item("minecraft:bread", 6, 3, 7), item("minecraft:golden_carrot", 4, 3, 7), item("minecraft:arrow", 5, 8, 20), item("minecraft:emerald", 4, 2, 6),
                                                                  item("minecraft:iron_ingot", 5, 3, 8), item("mcu:titanium_ingot", 2, 1, 3)], (4, 7))
    dump(DATA / "loot_table" / "events" / "uprising.json", {"type": "minecraft:chest", "pools": [
        {"rolls": 1, "entries": [item("mcu:vibranium_ingot", 1, 2, 4)]}, {"rolls": 3, "entries": parts}]})


def tags():
    def values(path, *names):
        path.parent.mkdir(parents=True, exist_ok=True)
        old = json.loads(path.read_text(encoding="utf-8"))["values"] if path.exists() else []
        path.write_text(json.dumps({"values": old + [n for n in names if n not in old]}, indent=2) + "\n", encoding="utf-8", newline="\n")
    kinds = DATA / "tags" / "entity_type"
    values(kinds / "ultron_drones.json", "mcu:ultron_sentinel", "mcu:ultron_striker", "mcu:ultron_carrier")
    values(kinds / "strong_minds.json", "#mcu:ultron_drones")
    values(DATA.parent / "c" / "tags" / "entity_type" / "bosses.json", "mcu:ultron")


if __name__ == "__main__":
    import ultron_bodies
    ultron_bodies.main()
    carrier()
    rubble()
    veil()
    blocks()
    core_item()
    loot()
    tags()
    print("ultron written")
