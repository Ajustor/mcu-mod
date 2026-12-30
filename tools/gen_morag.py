"""What is only found in the ruins of Morag: the field of light that shuts the room of the Orb, the runes its light runs through, and the
orloni, the vermin that lives there.

Usage: python tools/gen_morag.py     -> build/morag.png, the beast from four sides
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import hela_bodies as bodies  # noqa: E402
from gen_hero_assets import ASSETS, dump  # noqa: E402
from gen_suit_models import Box, hexc, pair, panel  # noqa: E402
from hela_bodies import Joint, both, hide  # noqa: E402

BLOCKS = ASSETS / "textures" / "block"
FRAMES = 16


# ------------------------------------------------------------------------------------------------ the field
def field():
    """Sheets of light that slide upwards, and arcs that jump from one side to the other: the same at both ends, to go on in the next block."""
    rng = np.random.default_rng(2014)
    out = np.zeros((16 * FRAMES, 16, 4), np.uint8)
    y, x = np.mgrid[0:16, 0:16]
    for f in range(FRAMES):
        t = f / FRAMES
        wave = 0.5 + 0.5 * np.sin(2 * math.pi * (y / 16 + t) + 1.4 * np.sin(2 * math.pi * x / 16 + 2 * math.pi * t))
        fine = 0.5 + 0.5 * np.sin(2 * math.pi * (3 * x / 16 - t) + 2 * np.sin(2 * math.pi * (y / 16 - t)))
        light = 0.62 * wave + 0.38 * fine
        arc = np.zeros((16, 16))
        for k in range(2):
            at = rng.uniform(2, 14)
            start = at
            for i in range(16):
                at += rng.uniform(-1.6, 1.6) if i < 12 else (start - at) / (16 - i)
                arc[int(round(at)) % 16, i] = 1 if (f + k) % 3 else 0.35
        low, top = np.array([58, 84, 214]), np.array([116, 232, 250])
        colour = low + (top - low) * light[..., None]
        colour = colour + (np.array([240, 252, 255]) - colour) * arc[..., None]
        out[f * 16:f * 16 + 16, :, :3] = colour
        out[f * 16:f * 16 + 16, :, 3] = np.clip(96 + 84 * light + 90 * arc, 0, 235)
    Image.fromarray(out).save(BLOCKS / "morag_field.png", optimize=True)
    dump(BLOCKS / "morag_field.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})
    pane = {"uv": [0, 0, 16, 16], "texture": "#light"}
    textures = {"light": {"force_translucent": True, "sprite": "mcu:block/morag_field"}, "particle": "mcu:block/morag_field"}
    dump(ASSETS / "models" / "block" / "morag_field.json", {"ambientocclusion": False, "textures": textures, "elements": [
        {"from": [0, 0, 8], "to": [16, 16, 8], "shade": False, "light_emission": 15, "faces": {"north": pane, "south": pane}}]})
    dump(ASSETS / "models" / "block" / "morag_field_open.json", {"textures": {"particle": "mcu:block/morag_field"}})


# ------------------------------------------------------------------------------------------------ the runes
SIGNS = (  # what shines, on the sides
    ("................", "................", "......####......", ".....#....#.....", "....#..##..#....", "....#.#..#.#....", "....#.#....#....", "....#..####.....",
     "....#...........", ".....#....#.....", "......####......", "........#.......", "....####.####...", "........#.......", "................", "................"),
    ("................", "................", "....#......#....", "....##....##....", "....#.#..#.#....", "....#..##..#....", "....#..##..#....", "....#.#..#.#....",
     "....##....##....", "....#......#....", ".......##.......", "......#..#......", ".......##.......", "................", "................", "................"),
)
TOP = ("......#..#......", "......#..#......", "......#..#......", ".....##..##.....", "....#......#....", "...#...##...#...", "###...#..#...###", ".....#....#.....",
       ".....#....#.....", "###...#..#...###", "...#...##...#...", "....#......#....", ".....##..##.....", "......#..#......", "......#..#......", "......#..#......")


def runes():
    rng = np.random.default_rng(9)
    coarse = np.kron(rng.random((8, 8)), np.ones((2, 2)))
    stone = np.array([47, 84, 76])[None, None] * (0.78 + 0.3 * coarse + 0.12 * rng.random((16, 16)))[..., None]
    edge = np.zeros((16, 16), bool)
    edge[0], edge[:, 0], edge[-1], edge[:, -1] = True, True, True, True
    stone[edge] *= 0.72
    for name, sign in (("top", TOP), ("side_0", SIGNS[0]), ("side_1", SIGNS[1])):
        cut = np.array([[c == "#" for c in row] for row in sign])
        art = stone.copy()
        art[cut] = np.array([20, 40, 44]) + 10 * rng.random((cut.sum(), 1))
        below = np.roll(cut, 1, 0) & ~cut                       # the lower lip of the cut takes the light
        art[below] *= 1.3
        Image.fromarray(np.clip(art, 0, 255).astype(np.uint8)).save(BLOCKS / f"morag_rune_{name}.png", optimize=True)
        glow = np.zeros((16, 16, 4), np.uint8)
        glow[cut] = [126, 236, 246, 255]
        near = cut & (np.roll(cut, 1, 0) & np.roll(cut, -1, 0) | np.roll(cut, 1, 1) & np.roll(cut, -1, 1))
        glow[near] = [206, 252, 255, 255]
        Image.fromarray(glow).save(BLOCKS / f"morag_rune_{name}_glow.png", optimize=True)
    faces = {"up": "top", "down": "top", "north": "side_0", "south": "side_0", "east": "side_1", "west": "side_1"}
    textures = {"particle": "mcu:block/morag_rune_side_0", **{n: f"mcu:block/morag_rune_{n}" for n in ("top", "side_0", "side_1")}}
    cube = {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {way: {"uv": [0, 0, 16, 16], "texture": "#" + name, "cullface": way} for way, name in faces.items()}}
    dump(ASSETS / "models" / "block" / "morag_rune_open.json", {"parent": "minecraft:block/block", "textures": textures, "elements": [cube]})
    lit = {"from": [0, 0, 0], "to": [16, 16, 16], "shade": False, "light_emission": 15,
           "faces": {way: {"uv": [0, 0, 16, 16], "texture": "#" + name + "_glow", "cullface": way} for way, name in faces.items()}}
    dump(ASSETS / "models" / "block" / "morag_rune.json", {"parent": "minecraft:block/block", "textures": {**textures, **{n + "_glow": f"mcu:block/morag_rune_{n}_glow" for n in ("top", "side_0", "side_1")}},
                                                           "elements": [cube, lit]})


# ------------------------------------------------------------------------------------------------ the beast
SKIN, BELLY, SPINE, FRILL = hexc("#6E6A58"), hexc("#A79683"), hexc("#4A4A40"), hexc("#A2594C")


def orloni():
    """As long as a hand and a half: a lizard for whoever sees its back, a rat for whoever sees its teeth."""
    eye = bodies.GREEN
    body = [Box("body", -2, -2, -3.5, 4, 3.5, 7, hide(SKIN, 1)), Box("body", -1.5, 0.8, -3, 3, 1, 6, hide(BELLY, 2)), Box("body", -2.25, -1.6, 0.5, 4.5, 3, 3.5, hide(SKIN, 3))]
    body += [Box("body", -0.25, -2.9 + 0.12 * abs(k - 2), -3 + 1.5 * k, 0.5, 1.5, 1, hide(SPINE, 10 + k), rot=(-24, 0, 0)) for k in range(5)]
    head = [Box("head", -1.5, -1.6, -2.6, 3, 2.5, 3, hide(SKIN, 20)), Box("head", -1, -0.9, -5, 2, 1.5, 3, hide(SKIN, 21)), Box("head", -0.5, -1.1, -5.3, 1, 0.5, 0.5, panel(hexc("#2A2321")))]
    head += pair("head", -1.8, -1.3, -2.4, 0.5, 1, 1, panel(eye, front=[("rect", hexc("#141210"), 0, 0.3, 0.5, 0.4)])) + pair("head", -0.7, 0.5, -4.9, 0.5, 1, 0.5, panel(hexc("#E8E0C8")))
    jaw = [Box("jaw", -0.9, 0, -2.6, 2, 0.5, 3, hide(BELLY, 22))]
    frill = [Box("frill", -2.6, -1.4, -0.25, 2.5, 2.5, 0.5, hide(FRILL, 23)), Box("frill", -2.9, -1.9, -0.2, 1, 1.5, 0.5, hide(FRILL, 24), rot=(0, 0, 20))]
    arm = [Box("arm", -0.5, -0.4, -0.5, 1, 2, 1, hide(SKIN, 30)), Box("arm", -0.7, 1.6, -1.4, 1.5, 0.5, 2, hide(SPINE, 31))]
    leg = [Box("leg", -0.7, -0.8, -0.9, 1.5, 2.5, 2, hide(SKIN, 32)), Box("leg", -0.7, 1.6, -1.6, 1.5, 0.5, 2, hide(SPINE, 33))]
    tail = [Box("tail", -0.75, -0.75, 0, 1.5, 1.5, 4, hide(SKIN, 40))]
    end = [Box("tail_2", -0.5, -0.4, 0, 1, 1, 4, hide(SPINE, 41)), Box("tail_2", -0.25, -0.2, 3.8, 0.5, 0.5, 3, hide(FRILL, 42))]
    return [Joint("body", None, (0, 20.6, 0), body), Joint("head", "body", (0, -1, -3.4), head), Joint("jaw", "head", (0, 0.7, -2), jaw), *both("frill", "head", (-1.3, -0.4, -0.2), frill, other=False),
            *both("arm", "body", (-1.9, 1.3, -2.4), arm, other=False), *both("leg", "body", (-2.1, 1.3, 2.4), leg, other=False), Joint("tail", "body", (0, -0.6, 3.8), tail), Joint("tail_2", "tail", (0, 0, 3.8), end)]


def main():
    field()
    runes()
    bodies.OUT = ASSETS / "textures" / "entity" / "morag"
    bodies.GREEN = hexc("#FFC24A")
    g.GLOWING.add(bodies.GREEN)
    joints = orloni()
    bodies.write("orloni", joints)
    p, c = bodies.cloud(joints)
    out = g.ROOT / "build" / "morag.png"
    Image.fromarray(np.concatenate([bodies.shot(p, c, yaw, 15, scale=22, w=20, h=14, top=12) for yaw in (0, 40, 90, 180)], 1)).save(out)
    print(out)


if __name__ == "__main__":
    main()
