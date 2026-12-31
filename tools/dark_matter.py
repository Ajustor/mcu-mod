"""What Malekith comes in and what he throws: his long ship, a hull like the blade of a sword like those that lie in the ash (DarkShip), the lances that come
out of the ground, the balls of dark matter and the marks that announce them.

Outputs: mob_models/dark_cruiser.json and dark_lance.json (read by client JointedModel), textures/entity/svartalf/*.png.
Usage: python tools/dark_matter.py [preview]     -> build/dark_matter.png
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_suit_models as g  # noqa: E402
import hela_bodies as h  # noqa: E402
from gen_suit_models import Box, hexc, noise, rect, seam, shade  # noqa: E402
from hela_bodies import Joint  # noqa: E402
from outrider_bodies import forged  # noqa: E402
from ultron_bodies import lines  # noqa: E402

LAMP, RED = hexc("#CFE4F0"), hexc("#FF3040")
OUT = g.ASSETS / "textures" / "entity" / "svartalf"
h.OUT, h.LINE, h.GREEN = OUT, LAMP, RED
HULL, RIM = hexc("#17191F"), hexc("#565B66")
# One unit is one block. Its nose is at -z.
LONG, WIDE, HIGH, STEP = 52, 5.0, 4.0, 4


def full(t):
    """How much of its width it has there: as DarkShip."""
    return max(0.05, 0 if t < 0 or t > 1 else (t / 0.52) ** 0.72 if t < 0.52 else 1 if t < 0.86 else 1 - (t - 0.86) * 1.6)


def ship():
    hull = lambda seed, **k: forged(HULL, seed, RIM, **k)
    dark, out, parts = seam(HULL), [], []
    for k in range(LONG // STEP):
        a, b = full(k * STEP / LONG), full((k + 1) * STEP / LONG)
        z, wide, high = -LONG / 2 + (k + 0.5) * STEP, WIDE * (a + b) / 2, HIGH * (a + b) / 2
        slope = math.degrees(math.atan2(high, wide))
        across = max(0.5, round(math.hypot(wide, high) * 2) / 2)
        for side in range(4):                       # four plates to a ring, sharp on both sides
            sx, sy = (1, -1) if side == 0 else (-1, -1) if side == 1 else (1, 1) if side == 2 else (-1, 1)
            detail = lines(dark, (0, 0.2), (across, 0.2), width=0.16) + lines(dark, (across * 0.5, 0.2), (across * 0.5, STEP), width=0.1)
            if k % 3 == 1 and k > 2:
                detail += [rect(LAMP, across * 0.30, 1.4, across * 0.30 + 0.25, 3.0)]
            j = Joint(f"plate_{k}_{side}", "ship", (sx * wide / 2, sy * high / 2, z), [Box("hull", -across / 2, -0.5, -STEP / 2, across, 1, STEP + 0.5, hull(900 + 4 * k + side, top=detail, bottom=detail))])
            # Each leans in towards the nose with the one before it.
            j.turn = (-sy * math.degrees(math.atan2(HIGH * (b - a), STEP)) * 0.7, 0, sx * -sy * slope)
            out.append(j)
        for sx in (1, -1):                          # the edge of the blade
            parts.append(Box("hull", sx * wide - 0.5, -0.25, z - STEP / 2, 1, 0.5, STEP, hull(960 + k, around=lines(RIM, (0, 0.25), (STEP, 0.25), width=0.3)), rot=(0, sx * math.degrees(math.atan2(WIDE * (b - a), STEP)), 0)))
        parts.append(Box("hull", -wide * 0.55, -high * 0.4, z - STEP / 2, max(0.5, int(wide * 2.2) / 2), max(0.5, int(high * 1.6) / 2), STEP, lambda *a: shade(HULL, 0.4)))
    # A fin along its back, higher and higher; two more blades beside its stern, longer than it is, and what holds them.
    half = lambda v: max(0.5, round(v * 2) / 2)
    for k in range(int(LONG * 0.70 / 2)):
        z, t = LONG * 0.44 + 2 * k, (LONG * 0.44 + 2 * k + 1) / LONG
        if 0.5 < t < 0.97:
            high = half((t - 0.5) * HIGH * 2.2 + 1)
            parts.append(Box("hull", -0.25, -HIGH * full(t) - high + 0.8, z - LONG / 2, 0.5, high, 2, hull(980 + k, sides=lines(RIM, (0, 0.2), (2, 0.2), width=0.3))))
        if t > 1.12:
            continue
        tall = half(HIGH * 0.95 * max(0.06, 1 - abs(t - 0.8) / 0.34) ** 0.7)
        for sx in (1, -1):
            parts.append(Box("hull", sx * 9 - 0.25, -tall, z - LONG / 2, 0.5, tall * 2, 2, hull(1020 + k, sides=lines(RIM, (0, 0.2), (2, 0.2), width=0.3) + lines(RIM, (0, tall * 2 - 0.2), (2, tall * 2 - 0.2), width=0.3) + (lines(dark, (0.2, 0), (0.2, tall * 2), width=0.14) if k % 4 == 0 else []))))
    for sx in (1, -1):
        for z in (4, 12, 20):
            parts.append(Box("hull", 4.0 if sx > 0 else -9.0, -0.5, z, 5, 1, 1.5, hull(988 + z)))
    # Under it, what they come down from.
    parts += [Box("hull", -2.5, HIGH - 0.8, -3, 5, 1.5, 6, hull(995, bottom=[rect(shade(HULL, 0.4), 0.6, 0.6, 4.4, 5.4), rect(LAMP, 1.2, 1.2, 3.8, 4.8)])),
              *[Box("hull", x, HIGH - 0.2, -3.5, 0.5, 1.5, 7, hull(997)) for x in (-3, 2.5)]]
    # The slits it looks through.
    parts += [Box("hull", x, -0.9, -17, 0.5, 0.5, 5, lambda *a: LAMP) for x in (-2.75, 2.25)]
    return [Joint("ship", None, (0, 0, 0), parts)] + out


def lance():
    """Black glass, broken into edges, red where it broke. 40 units from the ground to its point."""
    @g_fine
    def glass(face, x, y, w, hh):
        run = abs(x / max(1, w) - 0.5 - 0.34 * math.sin(y * 0.21) * math.cos(y * 0.07))
        if run * w < 0.8 and noise(0, y // 4, 7) > -0.35 and face != "top":
            return RED
        return shade(hexc("#2A1B33"), 0.7 + 0.5 * (x / max(1, w)) + 0.25 * noise(x // 2, y // 5, 8))
    boxes = [Box("lance", -w / 2, -top, -w / 2, w, high, w, glass, rot=(0, turn, 0)) for w, high, top, turn in ((5, 16, 14, 0), (4, 14, 25, 28), (3, 9, 32, 50), (2, 6, 36.5, 12), (1, 5, 40, 40))]
    for turn, lean, high, w in ((20, 16, 17, 2.5), (110, 22, 12, 2), (200, 14, 20, 2.5), (290, 25, 10, 2)):
        a = math.radians(turn)
        boxes.append(Box("lance", math.sin(a) * 3.4 - w / 2, -high, math.cos(a) * 3.4 - w / 2, w, high + 3, w, glass, rot=(-lean * math.cos(a), 0, lean * math.sin(a))))
    return [Joint("lance", None, (0, 0, 0), boxes)]


g_fine = h.fine


# ---------------------------------------------------------------------------------------------------------------- light and marks
def disc(size):
    t = (np.arange(size) + 0.5) / size * 2 - 1
    x, y = np.meshgrid(t, t)
    return np.hypot(x, y), np.arctan2(y, x)


def save(name, rgb, alpha):
    art = np.dstack([np.broadcast_to(np.asarray(rgb, float), alpha.shape + (3,)), np.clip(alpha, 0, 1) * 255])
    Image.fromarray(np.clip(art, 0, 255).astype(np.uint8)).save(OUT / f"{name}.png", optimize=True)


def pictures():
    save("beam", (255, 255, 255), np.ones((4, 4)))
    r, a = disc(64)
    # A black heart, a rim that is thinner on one side.
    rim = np.exp(-((r - 0.74) / (0.05 + 0.02 * np.cos(a))) ** 2)
    pale = np.array([206, 178, 255.0])
    save("dark_ball", (np.array([7, 3, 12.0]) + (pale - 7) * (rim * (0.75 + 0.25 * np.cos(a - 1)))[..., None]), np.where(r < 0.74, 1, np.exp(-(r - 0.74) / 0.07)) * (r < 0.99))
    r, a = disc(128)
    arms = 0.5 + 0.5 * np.cos(3 * a - 9 * np.log(r + 0.08))
    save("dark_swirl", np.array([58, 32, 96.0]) + np.array([120, 110, 130.0]) * (arms ** 4 * (1 - r))[..., None], (arms ** 1.6) * np.clip((1 - r) * 1.6, 0, 1) * np.clip(r * 4, 0, 1))
    # What pulls: a rim one can read on black ash, and arrows that all point inwards.
    r, a = disc(192)
    edge = np.exp(-((r - 0.95) / 0.018) ** 2)
    teeth = np.abs(((a / (2 * np.pi) * 16) % 1) - 0.5) * 2
    arrows = ((r > 0.72) & (r < 0.88) & (teeth < (r - 0.72) / 0.16 * 0.55)).astype(float)
    save("pull_mark", np.broadcast_to(np.array([178, 140, 255.0]), r.shape + (3,)), np.maximum(edge, arrows * 0.75) + 0.16 * np.clip((r - 0.2), 0, 1) * (r < 0.95))
    # Drawn as light: black is nothing.
    r, a = disc(64)
    cracks = np.zeros_like(r)
    for i in range(7):
        way = i * 2 * np.pi / 7 + 0.4 * math.sin(i * 5)
        off = np.abs(np.sin((a - way - 0.35 * np.sin(r * 9 + i)) / 2)) * 2 * r
        cracks = np.maximum(cracks, np.exp(-(off / 0.045) ** 2) * (np.cos(a - way) > 0) * (r < 0.8))
    ring = np.exp(-((r - 0.88) / 0.05) ** 2)
    light = np.maximum(ring, cracks * 0.8) + 0.14 * (r < 0.88)
    save("lance_mark", np.array([255, 48, 64.0]) * np.clip(light, 0, 1)[..., None], (light > 0.02).astype(float))


def main():
    g.GLOWING.update((LAMP, RED))
    rows = []
    for name, joints, scale in (("dark_cruiser", ship(), 9), ("dark_lance", lance(), 9)):
        h.write(name, joints)
        points, colours = h.cloud(joints, {})
        if name == "dark_cruiser":
            rows.append(np.concatenate([h.shot(points, colours, yaw, pitch, scale=scale, w=74, h=34, top=-17) for yaw, pitch in ((90, 0), (50, -25))], 1))
            rows.append(np.concatenate([h.shot(points, colours, yaw, pitch, scale=scale, w=74, h=34, top=-17) for yaw, pitch in ((0, 0), (90, -90))], 1))
        else:
            rows.append(np.pad(np.concatenate([h.shot(points, colours, yaw, 0, scale=scale, w=30, h=46, top=-42) for yaw in (0, 45)], 1), ((0, 0), (0, 148 * 9 - 60 * 9), (0, 0)), constant_values=122))
    pictures()
    Image.fromarray(np.concatenate(rows)).save(g.ROOT / "build" / "dark_matter.png")


if __name__ == "__main__":
    main()
