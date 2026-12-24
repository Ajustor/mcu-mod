"""Phase 3 assets: heart-shaped herb, elixir, ability icons.

Usage: python tools/gen_phase3_assets.py
"""
import math

from gen_hero_assets import ASSETS, TEX, Icon, bottle, dump
from gen_placeholder_textures import CLEAR, write_png
from gen_suit_textures import noise, shade

VIOLET, PALE, NIGHT, SILVER, GREEN = "#A66BFF", "#E3D2FF", "#1E1A2B", "#C4C9D3", "#3F6B45"


def herb():
    """Dark stems, wide leaves, and two flowers shaped like a heart that shine in their middle."""
    ops = Icon("#000000")
    ops.line(16, 32, 16, 17, 1.8, "#2F5138").line(15, 30, 8, 20, 1.6, "#2F5138").line(17, 30, 25, 23, 1.6, "#2F5138")
    ops.poly([(16, 30), (4, 27), (1, 22), (9, 23)], GREEN).poly([(16, 30), (28, 29), (31, 24), (22, 25)], GREEN)

    def heart(cx, cy, r, colour):
        def inside(x, y):
            u, v = (x - cx) / r, -(y - cy) / r + 0.15
            return (u * u + v * v - 0.62) ** 3 - 1.3 * u * u * v ** 3 <= 0
        ops.add(inside, colour)
    for cx, cy, r in ((16, 9.5, 9), (7, 17.5, 5.2), (26, 20, 4.4)):
        heart(cx, cy, r, "#6A35C9")
        heart(cx, cy, r * 0.72, VIOLET)
        heart(cx, cy + r * 0.05, r * 0.38, "#F2E6FF")

    def px(x, y):
        for inside, colour in reversed(ops.ops):
            if inside(x + 0.5, y + 0.5):
                return shade(colour, 1.08 - 0.2 * (y / 32) + 0.06 * noise(x, y, 31))
        return CLEAR
    write_png(TEX / "block" / "heart_shaped_herb.png", 32, 32, px)
    models = ASSETS / "models"
    dump(models / "block" / "heart_shaped_herb.json", {"parent": "minecraft:block/cross", "textures": {"cross": "mcu:block/heart_shaped_herb"}})
    dump(models / "item" / "heart_shaped_herb.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "mcu:block/heart_shaped_herb"}})


def shock_ring():
    """White on transparent, tinted in game: a sharp front, a wake of streaks behind it."""
    n = 256

    def px(x, y):
        dx, dy = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
        r, a = math.hypot(dx, dy), math.atan2(dy, dx)
        if r > 1:
            return CLEAR
        front = max(0.0, 1 - abs(r - 0.93) / 0.045)
        i = int((a + math.pi) / (2 * math.pi) * 180)
        streak = (0.35 + 0.65 * (((i * 7919) % 101) / 100)) * max(0.0, (r - 0.45) / 0.48) ** 2 * 0.55 if r < 0.93 else 0
        v = max(front, streak)
        return (255, 255, 255, int(255 * v)) if v > 0.02 else CLEAR
    write_png(TEX / "entity" / "shock_ring.png", n, n, px)


def icons():
    c = Icon(NIGHT)
    for i in range(3):
        c.poly([(5 + 7 * i, 4), (9 + 7 * i, 4), (12 + 7 * i, 16), (9 + 7 * i, 29), (8.5 + 7 * i, 16)], SILVER)
        c.line(7 + 7 * i, 5, 10 + 7 * i, 16, 1, "#FFFFFF")
    c.save("panther_claws")
    b = Icon(NIGHT).disc(16, 16, 14, VIOLET, 12.4).disc(16, 16, 10, "#7A45D6", 8.8).rays(16, 16, 5, 13, 12, 1.6, PALE).disc(16, 16, 4.5, VIOLET).disc(16, 16, 2.4, "#FFFFFF")
    b.save("kinetic_burst")

    def panther(i, cx, cy, s, colour):
        """The mask from the front."""
        i.poly([(cx - 8 * s, cy - 10 * s), (cx - 4 * s, cy - 7 * s), (cx + 4 * s, cy - 7 * s), (cx + 8 * s, cy - 10 * s), (cx + 8 * s, cy + 1 * s),
                (cx + 4 * s, cy + 9 * s), (cx - 4 * s, cy + 9 * s), (cx - 8 * s, cy + 1 * s)], colour)
        for d in (-1, 1):
            i.poly([(cx + d * 7 * s, cy - 3 * s), (cx + d * 1.5 * s, cy + 1.5 * s), (cx + d * 5 * s, cy + 1.5 * s)], "#FFFFFF")
        return i
    Icon(NIGHT).line(2, 28, 13, 9, 1.4, VIOLET).line(6, 30, 17, 12, 1.4, VIOLET).line(2, 20, 8, 9, 1.4, VIOLET) \
        .poly([(10, 14), (19, 7), (25, 5), (30, 8), (27, 12), (22, 13), (26, 21), (23, 21), (18, 15), (13, 18), (12, 26), (9, 26)], SILVER).save("panther_pounce")
    panther(Icon("#0E1020").disc(24, 8, 5, "#E8E4C8").disc(26.5, 6.5, 4.4, "#0E1020"), 14, 18, 1.15, "#8F86B8").save("panther_sight")
    w = Icon("#2C2540")
    for row in range(5):
        for col in range(5):
            cx, cy = 3 + col * 7 + (row % 2) * 3.5, 3 + row * 6.4
            w.poly([(cx + 3.4 * math.cos(math.radians(60 * k + 30)), cy + 3.4 * math.sin(math.radians(60 * k + 30))) for k in range(6)], VIOLET if (row + col) % 3 == 0 else "#6E6890")
    w.save("vibranium_weave")
    panther(Icon(NIGHT).rays(16, 16, 11, 16, 12, 1.6, VIOLET), 16, 16, 1.1, SILVER).save("panther_strength")
    Icon(NIGHT).disc(16, 20, 5.5, VIOLET).disc(8, 14, 3, VIOLET).disc(13, 9, 3, VIOLET).disc(19, 9, 3, VIOLET).disc(24, 14, 3, VIOLET).line(4, 29, 28, 29, 1.4, PALE).save("panther_grace")


if __name__ == "__main__":
    herb()
    shock_ring()
    write_png(TEX / "item" / "heart_shaped_elixir.png", 16, 16, bottle("#8A45E0", "#F0DCFF"))
    icons()
    print("phase 3 assets written to", ASSETS)
