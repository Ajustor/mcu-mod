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


def spider():
    """Spider-Man: jar, web-shooters, the webs that wrap a body, icons."""
    red, web, sky = "#C4222E", "#EEF3F7", "#1B2440"

    def spin(i, cx, cy, r, colour=web, w=1.0, n=8):
        """A web seen from the front."""
        i.rays(cx, cy, 0, r, n, w, colour, math.pi / n)
        for k in (0.35, 0.65, 0.95):
            pts = [(cx + r * k * math.cos(math.pi / n + a * 2 * math.pi / n), cy + r * k * math.sin(math.pi / n + a * 2 * math.pi / n)) for a in range(n + 1)]
            for (x1, y1), (x2, y2) in zip(pts, pts[1:]):
                mx, my = (x1 + x2) / 2 * 0.9 + cx * 0.1, (y1 + y2) / 2 * 0.9 + cy * 0.1
                i.line(x1, y1, mx, my, w, colour).line(mx, my, x2, y2, w, colour)
        return i

    def bug(i, cx, cy, s, colour):
        for d in (-1, 1):
            for a, b, c in ((-5, -9, -4), (-3, -4, -1), (3, 4, 1), (5, 9, 4)):
                i.line(cx, cy + c * 0.3 * s, cx + d * 5 * s, cy + a * s * 0.8, 1.3 * s, colour).line(cx + d * 5 * s, cy + a * s * 0.8, cx + d * 7 * s, cy + b * s, 1.1 * s, colour)
        return i.disc(cx, cy - 2.4 * s, 2 * s, colour).disc(cx, cy + 2 * s, 3 * s, colour)

    spin(Icon(sky), 20, 12, 11).line(2, 30, 20, 12, 1.6, web).save("web_shot")
    spin(Icon(sky), 26, 6, 7).line(5, 27, 26, 6, 1.6, web).poly([(3, 29), (4, 18), (8, 22), (14, 16), (17, 19), (11, 25), (14, 29)], red).save("web_pull")
    # A little man at the end of a long line.
    Icon(sky).line(29, 1, 12, 17, 1.3, web).line(2, 27, 9, 30, 1, "#41507C").line(9, 30, 18, 31, 1, "#41507C") \
        .line(12, 17, 11, 21, 2.2, red).disc(10, 18, 2.6, red).line(11, 21, 9, 26, 3.4, red).line(9, 26, 14, 29, 2.2, "#2F5CB0").line(9, 26, 5, 29, 2.2, "#2F5CB0").line(10, 21, 5, 22, 1.8, red).save("web_swing")
    s = Icon("#2A0E16").disc(16, 20, 7, red).disc(16, 20, 6, "#8E1822")
    for d in (-1, 1):
        s.poly([(16 + d * 1, 21), (16 + d * 5.5, 17.5), (16 + d * 5, 22.5)], "#FFFFFF")
    for k in range(5):
        a = math.radians(-155 + k * 32.5)
        for t in range(8):
            r1, r2 = 9.5 + t, 10.5 + t
            o1, o2 = math.sin(t * 1.3) * 1.3, math.sin((t + 1) * 1.3) * 1.3
            s.line(16 + math.cos(a) * r1 - math.sin(a) * o1, 20 + math.sin(a) * r1 + math.cos(a) * o1, 16 + math.cos(a) * r2 - math.sin(a) * o2, 20 + math.sin(a) * r2 + math.cos(a) * o2, 1.2, "#FF6470")
    s.save("spider_sense")
    Icon(sky).poly([(10, 9), (22, 9), (22, 28), (10, 28)], "#5E6A80").poly([(12, 14), (20, 14), (20, 26), (12, 26)], web).poly([(13, 4), (19, 4), (19, 9), (13, 9)], "#9AA5B8").line(14, 17, 18, 17, 1, "#B9C6D6").line(14, 21, 18, 21, 1, "#B9C6D6").save("web_fluid")
    bug(Icon(red), 16, 16, 1.5, "#141418").save("spider_strength")
    bug(Icon(sky).line(3, 8, 11, 8, 1.2, web).line(1, 14, 8, 14, 1.2, web).line(3, 20, 10, 20, 1.2, web), 19, 16, 1.25, red).save("spider_agility")

    def small(draw):
        """An Icon shrunk to an item on a transparent ground."""
        i = draw(Icon("#000000"))

        def px(x, y):
            for inside, colour in reversed(i.ops):
                if inside(x + 0.5, y + 0.5):
                    return shade(colour, 1.1 - 0.25 * y / 32)
            return CLEAR
        return px
    jar = lambda i: bug(i.poly([(7, 8), (25, 8), (27, 12), (27, 28), (24, 31), (8, 31), (5, 28), (5, 12)], "#B8D4DC").poly([(8, 11), (24, 11), (25, 14), (25, 27), (23, 29), (9, 29), (7, 27), (7, 14)], "#56707C")
                        .poly([(7, 2), (25, 2), (25, 8), (7, 8)], "#7A828E").line(8, 4, 24, 4, 1, "#AEB6C2"), 16, 20, 0.95, "#C4222E").line(9, 14, 9, 25, 1.2, "#E6F6FA")
    write_png(TEX / "item" / "spider_jar.png", 32, 32, small(jar))

    def cuffs(i):
        for x, y in ((3, 14), (14, 5)):
            i.poly([(x, y + 3), (x + 13, y), (x + 15, y + 9), (x + 2, y + 12)], "#3A3D45").poly([(x + 1, y + 4), (x + 13, y + 1), (x + 13.5, y + 3), (x + 1.5, y + 6)], "#6E747F")
            i.poly([(x + 5, y + 3.5), (x + 10, y + 2.4), (x + 11, y + 8), (x + 6, y + 9)], red).disc(x + 8, y + 5.7, 1.7, web)
        return i
    write_png(TEX / "item" / "web_shooters.png", 32, 32, small(cuffs))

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
    """Ant-Man: vial, discs, the ant's coat, icons."""
    red, blue, dark, silver, sky = "#E0402E", "#3FA9FF", "#141418", "#B9C0CA", "#2A1416"

    def small(i):
        def px(x, y):
            for inside, colour in reversed(i.ops):
                if inside(x + 0.5, y + 0.5):
                    return shade(colour, 1.1 - 0.25 * y / 32)
            return CLEAR
        return px

    def man(i, x, y, s, colour):
        """Standing, feet at y."""
        return i.disc(x, y - 9 * s, 1.9 * s, colour).line(x, y - 7 * s, x, y - 3.5 * s, 3 * s, colour) \
            .line(x - 1 * s, y - 4 * s, x - 1.6 * s, y, 1.6 * s, colour).line(x + 1 * s, y - 4 * s, x + 1.6 * s, y, 1.6 * s, colour) \
            .line(x - 2 * s, y - 6.6 * s, x - 3 * s, y - 3 * s, 1.3 * s, colour).line(x + 2 * s, y - 6.6 * s, x + 3 * s, y - 3 * s, 1.3 * s, colour)

    def insect(i, x, y, s, colour):
        """From the side, head to the right."""
        for d in (-3, 0, 3):
            i.line(x + d * 0.5 * s, y, x + d * 1.1 * s, y - 2.2 * s, 0.9 * s, colour).line(x + d * 1.1 * s, y - 2.2 * s, x + d * 1.7 * s, y + 3.6 * s, 0.9 * s, colour)
        return i.disc(x - 5 * s, y - 0.4 * s, 3.1 * s, colour).disc(x, y, 1.9 * s, colour).disc(x + 4 * s, y - 1 * s, 2.2 * s, colour) \
            .line(x + 5 * s, y - 2.5 * s, x + 7.5 * s, y - 5 * s, 0.8 * s, colour)

    man(man(Icon(sky), 10, 28, 2.2, "#6B2A28"), 25, 28, 0.75, red).line(16, 10, 23, 17, 1.4, blue).line(23, 17, 23, 13, 1.4, blue).line(23, 17, 19, 17, 1.4, blue).save("shrink")
    man(man(Icon(sky), 18, 31, 2.8, red), 5, 30, 0.7, silver).save("giant")
    Icon(sky).disc(13, 14, 9, silver).disc(13, 14, 7, "#20405E").disc(13, 14, 4, blue).disc(23, 23, 6.5, silver).disc(23, 23, 4.8, "#5E2020").disc(23, 23, 2.6, red).save("pym_disc")
    insect(insect(insect(Icon("#D99A4E"), 10, 9, 0.9, dark), 22, 16, 0.9, dark), 11, 25, 0.9, dark).save("ant_swarm")
    man(Icon(sky), 13, 30, 2.4, red).disc(25, 8, 5.5, silver).disc(25, 8, 4.2, dark).line(25, 8, 25, 5, 1, "#FFFFFF").line(25, 8, 27, 9, 1, "#FFFFFF").save("giant_endurance")
    i = insect(Icon("#D99A4E"), 13, 20, 1.4, dark)
    i.line(25, 4, 25, 12, 2, "#9BE06A").line(21, 8, 29, 8, 2, "#9BE06A").save("ant_colony")
    Icon(red).poly([(8, 12), (20, 9), (25, 14), (24, 22), (12, 25), (7, 20)], dark).line(11, 13, 12, 18, 1, red).line(15, 12, 16, 17, 1, red).line(19, 11, 20, 16, 1, red).save("ant_strength")
    Icon(sky).disc(16, 16, 11, silver).disc(16, 16, 8.5, dark).disc(16, 16, 3, red).line(16, 16, 22, 10, 1.6, "#FFFFFF").save("pym_regulator")

    vial = Icon("#000000").poly([(10, 7), (22, 7), (22, 28), (19, 31), (13, 31), (10, 28)], silver).poly([(12, 9), (20, 9), (20, 27), (18, 29), (14, 29), (12, 27)], "#7A1410") \
        .poly([(12, 14), (20, 14), (20, 27), (18, 29), (14, 29), (12, 27)], red).line(14, 16, 14, 26, 1.3, "#FFC2B0").poly([(9, 2), (23, 2), (23, 7), (9, 7)], "#5A616C").line(10, 4, 22, 4, 1, silver)
    write_png(TEX / "item" / "pym_particles.png", 32, 32, small(vial))
    for name, colour, deep in (("blue", blue, "#1B4468"), ("red", red, "#6A1B14")):
        d = Icon("#000000").disc(16, 16, 12, silver).disc(16, 16, 9.5, deep).disc(16, 16, 6, colour).disc(14.5, 14.5, 2, "#FFFFFF")
        write_png(TEX / "item" / f"pym_disc_{name}.png", 32, 32, small(d))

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
    write_png(TEX / "item" / "heart_shaped_elixir.png", 16, 16, bottle("#8A45E0", "#F0DCFF"))
    icons()
    print("phase 3 assets written to", ASSETS)
