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


def reactors():
    """Each arc reactor as an item, and as what shines in the chest."""
    steel, dark, gold, core, glow = (176, 184, 194, 255), (58, 64, 74, 255), (222, 176, 84, 255), (255, 255, 255, 255), (126, 222, 255, 255)

    def polar(x, y, c):
        return math.hypot(x - c, y - c), math.degrees(math.atan2(y - c, x - c)) % 360

    def refined(x, y):
        """Ten coils around a bright ring."""
        d, a = polar(x, y, 7.5)
        if d > 7.6:
            return CLEAR
        if d > 6.4:
            return shade(steel, 1.15 - 0.035 * y)
        if d > 4.3:
            return dark if a % 45 < 13 else gold
        return glow if d > 3 else steel if d > 1.9 else core

    def element(x, y):
        """The triangle, in a round frame."""
        d, _ = polar(x, y, 7.5)
        u, v = abs(x - 7.5), y - 3
        inside = min((9.5 - v) * 0.6 - u, v) if 0 <= v <= 9.5 else -1
        if inside >= 0:
            return core if inside > 1.1 else glow
        return CLEAR if d > 7.6 else shade(steel, 1.2 - 0.04 * y) if d > 6.3 else dark

    def nano(x, y):
        """A shield-shaped housing of the Mark 50, with a round heart and lines of light running out of it."""
        u, v = abs(x - 7.5), y
        edge = min(7.6 - u, (15.5 - v) * 0.95 - u + 1.2, v + 0.5)
        if edge < 0:
            return CLEAR
        d, _ = polar(x, y, 7)
        if d < 1.9:
            return core
        if d < 3.2:
            return glow
        if edge < 1.1:
            return gold
        return glow if d > 4 and (abs(u - (v - 7)) < 0.6 or y == 7) else shade((150, 24, 30, 255), 1.15 - 0.03 * y)

    for name, px in (("mark2", refined), ("new_element", element), ("nanotech", nano)):
        write_png(TEX / "item" / f"arc_reactor_{name}.png", 16, 16, px)

    def light_refined(x, y):
        d, a = polar(x, y, 15.5)
        if d < 6:
            return core
        if d < 8:
            return (90, 170, 210, 150)
        return (190, 238, 255, 235) if d < 14.5 and a % 36 > 9 else (90, 170, 210, 110) if d < 15.5 else CLEAR

    def light_nano(x, y):
        d, a = polar(x, y, 15.5)
        if d < 5.5:
            return core
        if d < 7:
            return (90, 170, 210, 140)
        if d < 9:
            return (200, 242, 255, 240)
        return (150, 225, 255, max(0, int(230 - 12 * (d - 9)))) if d < 15.5 and (a + 30) % 60 < 14 else CLEAR
    write_png(TEX / "entity" / "arc_reactor_mark2_emissive.png", 32, 32, light_refined)
    write_png(TEX / "entity" / "arc_reactor_nanotech_emissive.png", 32, 32, light_nano)


if __name__ == "__main__":
    reactors()
    herb()
    shock_ring()
    write_png(TEX / "item" / "heart_shaped_elixir.png", 16, 16, bottle("#8A45E0", "#F0DCFF"))
    icons()
    print("phase 3 assets written to", ASSETS)
