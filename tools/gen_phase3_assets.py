"""Phase 3 assets: heart-shaped herb, light of the arc reactors, webs, ant.

Usage: python tools/gen_phase3_assets.py
"""
import math

from gen_hero_assets import ASSETS, TEX, Icon, dump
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


def reactors():
    """Each arc reactor as what shines in the chest."""
    core = (255, 255, 255, 255)

    def polar(x, y, c):
        return math.hypot(x - c, y - c), math.degrees(math.atan2(y - c, x - c)) % 360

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


def spider():
    """Spider-Man: the webs that wrap a body."""
    def threads(x, y):
        """Bands wound around a body, crossed, with gaps. Reads on any model whatever its layout."""
        a, b = (x + y * 0.45 + 2 * math.sin(y * 0.3)) % 10, (x * 0.35 - y + 2 * math.sin(x * 0.25)) % 8
        if a < 2 or b < 2:
            v = 0.97 + 0.05 * noise(x, y, 151)
            return tuple(min(255, int(c * v)) for c in (250, 252, 255)) + (255,)
        if a < 3.1 or b < 3.1:
            return (74, 80, 92, 255)  # a shadow along the threads, or they are lost on anything pale
        return CLEAR
    write_png(TEX / "entity" / "webbed.png", 128, 128, threads)


def ant():
    """Ant-Man: the ant's coat."""
    def coat(x, y):
        c = shade((43, 23, 18, 255), 0.9 + 0.35 * noise(x, y, 161))
        if x >= 16 and y < 10:
            c = shade(c, 1.35 if y % 3 == 0 else 0.95)                      # rings of the abdomen
        if y >= 20:
            c = shade(c, 0.8)
        if 12 <= y < 19 and 4 <= x < 8 and y in (17, 18) and x in (4, 7) or 12 <= y < 19 and (x, y) in ((3, 17), (8, 17)):
            return (10, 8, 10, 255)                                         # eyes
        return c
    write_png(TEX / "entity" / "pym_ant.png", 64, 32, coat)


if __name__ == "__main__":
    ant()
    spider()
    reactors()
    herb()
    shock_ring()
    print("phase 3 assets written to", ASSETS)
