"""Line drawings behind the screens: for each hero, the object that makes them one, as on a workshop plan.
White on nothing, one pixel thick, 96x80, tinted by the screen. Run from tools/: python gen_blueprints.py"""
import math
from pathlib import Path
from PIL import Image

W, H = 96, 80
OUT = Path(__file__).parent.parent / "src/main/resources/assets/mcu/textures/gui/blueprint"


class Plan:
    def __init__(self):
        self.im = Image.new("RGBA", (W, H))

    def dot(self, x, y):
        x, y = round(x), round(y)
        if 0 <= x < W and 0 <= y < H:
            self.im.putpixel((x, y), (255, 255, 255, 255))

    def line(self, *points):
        for (x0, y0), (x1, y1) in zip(points, points[1:]):
            n = max(1, math.ceil(max(abs(x1 - x0), abs(y1 - y0))))
            for i in range(n + 1):
                self.dot(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n)

    def arc(self, cx, cy, rx, a0=0, a1=360, ry=None):
        ry = rx if ry is None else ry
        n = max(8, int(max(rx, ry) * 8 * abs(a1 - a0) / 360))
        for i in range(n + 1):
            a = math.radians(a0 + (a1 - a0) * i / n)
            self.dot(cx + rx * math.cos(a), cy + ry * math.sin(a))

    def ray(self, cx, cy, r0, r1, angle):
        a = math.radians(angle)
        self.line((cx + r0 * math.cos(a), cy + r0 * math.sin(a)), (cx + r1 * math.cos(a), cy + r1 * math.sin(a)))

    def polygon(self, cx, cy, r, sides, turn=-90, inner=None):
        n = sides * (2 if inner else 1)
        points = []
        for i in range(n + 1):
            a = math.radians(turn + 360 * i / n)
            k = inner if inner and i % 2 else r
            points.append((cx + k * math.cos(a), cy + k * math.sin(a)))
        self.line(*points)

    def mirrored(self, *points):
        self.line(*points)
        self.line(*[(W - 1 - x, y) for x, y in points])


def iron_man(p):  # arc reactor
    for r in (8, 11, 21, 35, 38):
        p.arc(48, 40, r)
    for k in range(10):
        a = k * 36
        p.arc(48, 40, 24, a + 6, a + 30)
        p.arc(48, 40, 32, a + 6, a + 30)
        p.ray(48, 40, 24, 32, a + 6)
        p.ray(48, 40, 24, 32, a + 30)


def soldier(p):  # shield
    for r in (14, 22, 30, 38):
        p.arc(48, 40, r)
    p.polygon(48, 40, 13, 5, inner=5)


def thor(p):  # Mjolnir
    p.line((8, 14), (15, 7), (80, 7), (87, 14), (87, 36), (80, 43), (15, 43), (8, 36), (8, 14), (87, 14))
    p.line((8, 36), (87, 36))
    p.line((15, 7), (15, 43)), p.line((80, 7), (80, 43))
    p.arc(47.5, 25, 8)
    p.polygon(47.5, 25, 7, 3)
    p.line((42, 43), (42, 74)), p.line((53, 43), (53, 74))
    for y in range(46, 72, 6):
        p.line((42, y + 4), (53, y))
    p.line((40, 74), (55, 74), (55, 78), (40, 78), (40, 74))


def hulk(p):  # fist, from the front
    for i in range(4):
        x = 20 + i * 14
        p.line((x, 20), (x + 3, 14), (x + 11, 14), (x + 14, 20), (x + 14, 38), (x + 11, 42), (x + 3, 42), (x, 38), (x, 20))
        p.line((x + 4, 22), (x + 10, 22))
    p.line((20, 38), (12, 44), (14, 56), (24, 62), (52, 60), (58, 54), (56, 47), (50, 45), (30, 47))
    p.line((76, 38), (80, 48), (76, 62), (68, 69), (68, 79)), p.line((24, 62), (28, 70), (28, 79))


def mystic(p):  # shield of the mystic arts
    for r in (10, 25, 36, 39):
        p.arc(48, 40, r)
    p.polygon(48, 40, 35, 4), p.polygon(48, 40, 35, 4, turn=-45)
    p.polygon(48, 40, 10, 4)
    for k in range(24):
        p.ray(48, 40, 36, 39, k * 15)


def agent(p):  # badge: a spread eagle in a ring
    p.arc(47.5, 40, 38), p.arc(47.5, 40, 34)
    p.mirrored((47, 16), (43, 19), (43, 24), (39, 28), (17, 24), (19, 32), (24, 33), (22, 39), (28, 40), (27, 46), (34, 46), (34, 52), (41, 50), (42, 58), (38, 66), (47, 71))
    p.mirrored((47, 34), (41, 40), (43, 48), (47, 52))
    p.line((44, 20), (47, 23), (51, 20))


def panther(p):  # mask
    p.mirrored((47, 14), (36, 13), (29, 2), (22, 18), (20, 36), (24, 54), (34, 68), (47, 76))
    p.mirrored((26, 34), (41, 41), (39, 45), (29, 42), (26, 34))
    p.mirrored((47, 24), (38, 27), (28, 25))
    p.mirrored((47, 50), (43, 52), (45, 57), (47, 58))
    p.mirrored((47, 63), (41, 66), (36, 64)), p.mirrored((24, 54), (33, 57), (38, 76 - 6)), p.mirrored((47, 32), (44, 38), (44, 48))


def spider(p):  # web, hung from a corner
    for a in (0, 15, 30, 45, 60, 75, 90):
        p.ray(0, 0, 8, 98, a)
    for r in (18, 32, 47, 63, 80):
        for a in range(0, 90, 15):
            a0, a1, m = (math.radians(v) for v in (a, a + 15, a + 7.5))
            last = None
            for i in range(9):
                t = i / 8
                k = r - r * 0.09 * 4 * t * (1 - t)
                at = (k * math.cos(a0 + (a1 - a0) * t), k * math.sin(a0 + (a1 - a0) * t))
                if last:
                    p.line(last, at)
                last = at
    # the spider, let down on its thread
    for y in range(80):
        for x in range(66, 95):
            if 34 < y < 72:
                p.im.putpixel((x, y), (0, 0, 0, 0))
    p.line((80, 0), (80, 44)), p.arc(80, 48, 3, ry=4), p.arc(80, 58, 5, ry=6)
    for s in (-1, 1):
        p.line((80 + s * 3, 46), (80 + s * 8, 41), (80 + s * 9, 36)), p.line((80 + s * 3, 48), (80 + s * 11, 45), (80 + s * 13, 40))
        p.line((80 + s * 3, 50), (80 + s * 11, 54), (80 + s * 12, 62)), p.line((80 + s * 3, 51), (80 + s * 8, 57), (80 + s * 8, 68))


def ant_man(p):  # helmet and its antennae
    p.mirrored((47, 8), (34, 10), (26, 20), (24, 36), (27, 52), (34, 58), (36, 70), (47, 74))
    p.mirrored((29, 30), (42, 35), (43, 44), (36, 47), (29, 42), (29, 30))
    p.mirrored((40, 54), (47, 52)), p.mirrored((40, 54), (38, 62), (42, 68), (47, 68))
    p.mirrored((44, 54), (44, 67)), p.mirrored((42, 9), (42, 24), (47, 28))
    p.mirrored((30, 14), (18, 9), (10, 1)), p.mirrored((25, 38), (19, 40), (19, 48), (26, 50))


def octopus(p):  # the harness, its four arms and their claws
    p.line((40, 26), (55, 26), (58, 32), (58, 52), (55, 58), (40, 58), (37, 52), (37, 32), (40, 26))
    p.arc(47.5, 42, 7), p.arc(47.5, 42, 4)
    for y in (30, 54):
        p.line((41, y), (54, y))
    for (ax, ay), (bx, by), (cx, cy) in (((10, 33), (30, -14), (36, 20)), ((10, 51), (30, 47), (33, 60))):
        for m in (-1, 1):
            points = []
            for i in range(17):
                t = i / 16
                points.append((47.5 + m * ((1 - t) ** 2 * ax + 2 * t * (1 - t) * bx + t * t * cx), (1 - t) ** 2 * ay + 2 * t * (1 - t) * by + t * t * cy))
            for k in (-1.6, 1.6):
                p.line(*[(x + k * abs(y1 - y0) / (abs(y1 - y0) + abs(x1 - x0)), y - k * m * (1 if y1 < y0 else -1) * -abs(x1 - x0) / (abs(y1 - y0) + abs(x1 - x0)))
                         for (x, y), (x0, y0), (x1, y1) in zip(points, points[:1] + points, points[1:] + points[-1:])])
            for x, y in points[2:-1:2]:
                p.dot(x, y)
            x, y = 47.5 + m * cx, cy + 4
            p.arc(x, y, 4), p.arc(x, y, 2)
            for v in (-1, 1):
                p.line((x + v * 3, y + 3), (x + v * 7, y + 8), (x + v * 4, y + 14))
            p.line((x, y + 4), (x, y + 11))


def loki(p):  # helmet, from the front, and its horns
    p.mirrored((39, 25), (28, 22), (19, 15), (15, 7), (18, 0)), p.mirrored((36, 33), (23, 28), (13, 18), (10, 7), (18, 0))
    for (x0, y0), (x1, y1) in (((31, 23), (29, 31)), ((23, 18), (19, 24)), ((17, 11), (11, 13))):
        p.mirrored((x0, y0), (x1, y1))
    p.mirrored((47, 18), (39, 25), (36, 33), (34, 48), (36, 62), (42, 78), (44, 66), (42, 56), (43, 47))
    p.mirrored((47, 54), (44, 46), (36, 42)), p.mirrored((47, 41), (42, 38), (36, 37))
    p.mirrored((47, 22), (42, 30), (42, 38)), p.mirrored((38, 52), (40, 68))


def falcon(p):  # the wings, spread, and their pack
    p.mirrored((47, 26), (41, 26), (41, 56), (47, 60)), p.mirrored((47, 32), (43, 34), (43, 50), (47, 52))
    p.mirrored((41, 30), (28, 22), (14, 20), (2, 26)), p.mirrored((41, 36), (28, 29), (14, 27), (2, 26))
    for x0, y0, x1, y1 in ((38, 35, 35, 58), (32, 32, 28, 55), (26, 29, 21, 50), (20, 28, 14, 44), (14, 27, 8, 38), (8, 27, 4, 33)):
        p.mirrored((x0, y0), (x1, y1), (x1 + 4, y1 - 2))
    p.arc(48, 42, 3), p.mirrored((44, 60), (43, 70), (46, 70), (46, 61))


def chaos(p):  # her tiara, from the front, and the threads around it
    p.mirrored((47, 62), (40, 48), (30, 42), (20, 44), (14, 54), (10, 40), (8, 20), (12, 4), (20, 22), (30, 31), (40, 30), (47, 22))
    p.mirrored((47, 54), (42, 43), (31, 37), (20, 38), (15, 42), (13, 32), (13, 20), (18, 28), (30, 36)), p.arc(47.5, 38, 3, ry=5), p.arc(47.5, 38, 5.5, ry=8)
    for r, a, b in ((34, 200, 250), (34, 290, 340), (37, 25, 75), (37, 105, 155), (32, 60, 120)):
        p.arc(47.5, 40, r, a, b)
    p.mirrored((24, 52), (28, 60), (26, 68), (32, 76)), p.mirrored((34, 54), (36, 62), (34, 70), (38, 78))


def cosmic(p):  # the engine as it bursts
    for r in (6, 9, 15):
        p.arc(48, 40, r)
    p.polygon(48, 40, 33, 8, inner=17)
    for k in range(16):
        p.ray(48, 40, 24 if k % 2 else 35, 29 if k % 2 else 39, k * 22.5 + 11.25)
    p.arc(48, 40, 21, 20, 160), p.arc(48, 40, 21, 200, 340)


def winter_soldier(p):  # the arm, from the side, and its star
    p.line((6, 20), (14, 12), (28, 12), (34, 20), (32, 34), (10, 34), (6, 20)), p.polygon(20, 23, 8, 5, inner=3.4)
    p.line((32, 16), (52, 22), (52, 38), (32, 34))
    for x in (37, 42, 47):
        p.line((x, 18 + (x - 37) * .3), (x, 35 + (x - 37) * .2))
    p.arc(56, 31, 7), p.arc(56, 31, 3)
    p.line((59, 25), (82, 34), (78, 52), (56, 38)), p.line((66, 28), (62, 42)), p.line((74, 31), (70, 47))
    p.line((82, 36), (90, 42), (90, 54), (82, 60), (74, 56), (78, 50)), p.line((84, 44), (88, 47)), p.line((81, 49), (86, 53))
    p.line((8, 70), (60, 70)), p.line((8, 67), (8, 73)), p.line((60, 67), (60, 73))
    for x in range(14, 60, 6):
        p.line((x, 69), (x, 71))


def vision(p):  # a cut gem in its setting, and the light that leaves it
    p.polygon(48, 40, 24, 8), p.polygon(48, 40, 14, 8), p.polygon(48, 40, 6, 4)
    for k in range(8):
        p.ray(48, 40, 14, 24, -90 + 45 * k), p.ray(48, 40, 28, 33 if k % 2 else 37, -90 + 45 * k)
    p.mirrored((20, 10), (10, 20), (10, 60), (20, 70))


def ultron(p):  # one core, and all those it drives
    p.polygon(48, 40, 13, 6), p.arc(48, 40, 6), p.arc(48, 40, 9, 200, 340)
    for k in range(6):
        a = math.radians(30 + 60 * k)
        x, y = 48 + 30 * math.cos(a), 40 + 30 * math.sin(a)
        p.polygon(x, y, 6, 6), p.dot(x, y), p.ray(48, 40, 13, 24, 30 + 60 * k)
    for k in range(6):
        p.arc(48, 40, 30, 44 + 60 * k, 76 + 60 * k)


def human(p):  # nothing yet: a figure and its measures
    p.arc(48, 12, 7, ry=8)
    p.line((44, 20), (44, 23), (34, 26), (30, 50), (34, 50), (38, 34), (39, 50), (38, 78), (45, 78), (48, 54), (51, 78), (58, 78), (57, 50), (58, 34), (62, 50), (66, 50), (62, 26), (52, 23), (52, 20))
    p.line((16, 4), (16, 78)), p.line((13, 4), (19, 4)), p.line((13, 78), (19, 78))
    for y in range(12, 78, 9):
        p.line((16, y), (18, y))


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for draw in (iron_man, soldier, thor, hulk, mystic, agent, panther, spider, ant_man, octopus, loki, falcon, chaos, cosmic, winter_soldier, vision, ultron, human):
        plan = Plan()
        draw(plan)
        plan.im.save(OUT / f"{draw.__name__}.png", optimize=True)
