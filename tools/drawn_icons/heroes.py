"""The ability icons the image service refuses to draw (star shield, Thor's hammer, Hulk, Spider-Man), drawn in code.

Same look as the sheets: shaded shapes with a dark outline, on black. Coordinates go from 0 to 32.
"""
import math

import numpy as np
import cosmic
import falcon
import hawkeye
import octopus
import symbiote
import stones
import synth
import wanda
from PIL import Image, ImageDraw, ImageFilter

K = 8                       # canvas pixels per unit
N = 32 * K
SKIN, SKIN_DARK, HAIR, SHORTS = "#5FC23C", "#3F9A2C", "#2C6A30", "#8A4BD0"
RED, BLUE, WHITE, STEEL, WOOD = "#E02A2A", "#2E62D8", "#F4F6FA", "#A9B4C2", "#A8683A"
YELLOW, LIME, SPARK, WEB, ROCK = "#FFD83A", "#D8FF5A", "#8FD6FF", "#F2F6FC", "#A9794C"


def rgb(colour):
    return np.array([int(colour[i:i + 2], 16) for i in (1, 3, 5)], float)


class Drawing:
    def __init__(self, back="#000000"):
        self.art = np.zeros((N, N, 3)) + rgb(back)

    # ---- masks
    def _mask(self, paint):
        im = Image.new("L", (N, N))
        paint(ImageDraw.Draw(im))
        return im

    def _put(self, mask, colour, outline=.7, round_=1.6, flat=False):
        """Lays a shape down: a dark rim, then the colour in a few shades, lit from the top left."""
        if outline:
            rim = np.asarray(mask.filter(ImageFilter.GaussianBlur(outline * K * .6)), float) > 40
            self.art[rim] = 0
        inside = np.asarray(mask) > 127
        c = np.broadcast_to(rgb(colour), (N, N, 3))
        if not flat:
            h = np.asarray(mask.filter(ImageFilter.GaussianBlur(round_ * K)), float) / 255
            gy, gx = np.gradient(h)
            light = (gx * .6 + gy * .8) * K * round_ * 1.5
            light = np.round(np.clip(light, -1, 1) * 3) / 3          # few shades, as in pixel art
            up, down = np.clip(light, 0, 1)[..., None], np.clip(-light, 0, 1)[..., None]
            c = c * (1 - .55 * down) + (255 - c) * .45 * up
        self.art[inside] = c[inside]
        return self

    # ---- shapes
    def poly(self, points, colour, **kw):
        return self._put(self._mask(lambda d: d.polygon([(x * K, y * K) for x, y in points], fill=255)), colour, **kw)

    def oval(self, cx, cy, rx, ry, colour, **kw):
        return self._put(self._mask(lambda d: d.ellipse([(cx - rx) * K, (cy - ry) * K, (cx + rx) * K, (cy + ry) * K], fill=255)), colour, **kw)

    def path(self, points, w, colour, **kw):
        """A thick line with round ends and joints: limbs, fingers, ropes."""
        def paint(d):
            p = [(x * K, y * K) for x, y in points]
            d.line(p, fill=255, width=round(w * K))
            for x, y in p:
                d.ellipse([x - w * K / 2, y - w * K / 2, x + w * K / 2, y + w * K / 2], fill=255)
        return self._put(self._mask(paint), colour, **kw)

    def arc(self, cx, cy, r, a1, a2, w, colour, **kw):
        n = 24
        pts = [(cx + r * math.cos(math.radians(a1 + (a2 - a1) * i / n)), cy + r * math.sin(math.radians(a1 + (a2 - a1) * i / n))) for i in range(n + 1)]
        return self.path(pts, w, colour, **{"flat": True, "outline": 0, **kw})

    def rays(self, cx, cy, r0, r1, n, w, colour, start=0.0, turn=360.0):
        """Spikes, thick at the root."""
        for i in range(n):
            a = math.radians(start + turn * i / n)
            c, s = math.cos(a), math.sin(a)
            r = r1 if i % 2 == 0 else r0 + (r1 - r0) * .7
            self.poly([(cx + c * r0 - s * w / 2, cy + s * r0 + c * w / 2), (cx + c * r, cy + s * r), (cx + c * r0 + s * w / 2, cy + s * r0 - c * w / 2)],
                      colour, flat=True, outline=0)
        return self

    def star(self, cx, cy, r, colour):
        pts = [(cx + (r if i % 2 == 0 else r * .42) * math.cos(-math.pi / 2 + i * math.pi / 5),
                cy + (r if i % 2 == 0 else r * .42) * math.sin(-math.pi / 2 + i * math.pi / 5)) for i in range(10)]
        return self.poly(pts, colour, flat=True, outline=0)

    # ---- things
    def shield(self, cx, cy, r):
        for k, colour in ((1, RED), (.78, WHITE), (.56, RED), (.38, BLUE)):
            self.oval(cx, cy, r * k, r * k, colour, outline=.7 if k == 1 else 0, round_=1.2 if k == 1 else .5)
        self.star(cx, cy, r * .37, WHITE)
        return self.arc(cx, cy, r * .88, 195, 250, r * .1, "#FFB0A8")

    def hammer(self, cx, cy, angle, s=1.0):
        """Head at (cx, cy), handle towards the angle, in degrees (90 is down)."""
        a = math.radians(angle)
        ux, uy, vx, vy = math.cos(a), math.sin(a), -math.sin(a), math.cos(a)

        def at(u, v):
            return cx + s * (u * ux + v * vx), cy + s * (u * uy + v * vy)
        self.path([at(4, 0), at(15, 0)], 2.8 * s, WOOD, round_=.8)
        for u in (7, 10, 13):
            self.path([at(u, -1), at(u + 1, 1)], .8 * s, "#6A3C1E", flat=True, outline=0)
        self.path([at(16, 0), at(16.4, 0)], 3.2 * s, STEEL, round_=.8)
        self.poly([at(-5, -7), at(-3.5, -9), at(3.5, -9), at(5, -7), at(5, 7), at(3.5, 9), at(-3.5, 9), at(-5, 7)], STEEL, round_=1.5)
        for v in (-6.2, 6.2):
            self.path([at(-4.4, v), at(4.4, v)], .7 * s, "#5E6A7A", flat=True, outline=0)
        return self.path([at(-2, -3), at(-2, 3)], .9 * s, "#E4ECF4", flat=True, outline=0)

    def fist(self, cx, cy, s, colour, dark, flip=1):
        """From the front: four folded fingers, the thumb across. flip = -1: pointing down."""
        def at(x, y):
            return cx + x * s, cy + y * s * flip
        self.path([at(0, 6), at(0, 13)], 11 * s, colour)
        self.poly([at(-9, -5), at(-7, -8), at(7, -8), at(9, -5), at(9, 5), at(6, 9), at(-6, 9), at(-9, 5)], dark)
        for i, x in enumerate((-6.6, -2.2, 2.2, 6.6)):
            self.path([at(x, -5.6 + .7 * abs(i - 1.3)), at(x, 1.4)], 4.3 * s, colour, round_=.9, outline=.5)
        return self.path([at(-7.5, 4.6), at(-3, 6), at(3.4, 4.6)], 4.2 * s, colour, round_=.9)

    def mask(self, cx, cy, s):
        """Spider-Man, from the front."""
        self.poly([(cx + s * x, cy + s * y) for x, y in ((-5, -9.4), (0, -10.6), (5, -9.4), (8, -5), (8.2, 0), (6.4, 5.4), (3, 9.6), (0, 10.6), (-3, 9.6), (-6.4, 5.4), (-8.2, 0), (-8, -5))], RED)
        for a in range(0, 360, 45):
            x, y = math.cos(math.radians(a + 22.5)), math.sin(math.radians(a + 22.5))
            self.path([(cx, cy + s), (cx + s * 7 * x, cy + s + s * 8 * y)], .5 * s, "#8E1218", flat=True, outline=0)
        for d in (-1, 1):
            self.poly([(cx + d * s * x, cy + s * y) for x, y in ((1.2, 1.6), (6.9, -3.6), (7, .8), (4.8, 4), (2.4, 4))], WHITE, round_=.6, outline=.9)
        return self

    def limbs(self, *parts):
        """Each part: (width, colour, points)."""
        for w, colour, points in parts:
            self.path(points, w, colour, round_=.8, outline=.5)
        return self

    def wave(self, x, y, angle, length, colour, w=1.4):
        a = math.radians(angle)
        pts = []
        for i in range(17):
            t = i / 16 * length
            o = math.sin(i / 16 * 2.2 * math.pi) * 1.3
            pts.append((x + math.cos(a) * t - math.sin(a) * o, y + math.sin(a) * t + math.cos(a) * o))
        return self.path(pts, w, colour, flat=True, outline=0)

    def image(self):
        return Image.fromarray(np.clip(self.art, 0, 255).astype("uint8"))


def spidey(d, head, chest, hips, arms, legs, s=1.0):
    """A small Spider-Man: red above, blue legs with red boots."""
    for hip, knee, foot in legs:
        mid = ((knee[0] + foot[0]) / 2, (knee[1] + foot[1]) / 2)
        d.limbs((3 * s, BLUE, [hip, knee, mid]), (3 * s, RED, [mid, foot]))
    d.limbs((5 * s, BLUE, [chest, hips]), (4.6 * s, RED, [chest, ((chest[0] + hips[0]) / 2, (chest[1] + hips[1]) / 2)]))
    for points in arms:
        d.limbs((2.6 * s, RED, points))
    return d.oval(*head, 3.4 * s, 3.8 * s, RED, round_=.8)


def draw():
    out = {}

    def new(name):
        out[name] = Drawing()
        return out[name]

    # ---- Hulk
    new("hulk_might").rays(16, 14, 9, 17, 16, 3.6, LIME, 11).fist(16, 14, 1.12, SKIN, SKIN_DARK)

    d = new("ground_smash")
    d.rays(16, 26, 4, 17, 9, 4, YELLOW, 190, 180)
    d.fist(16, 11, 1.05, SKIN, SKIN_DARK, -1)
    for pts in ([(0, 32), (1, 25), (6, 22), (11, 26), (12, 32)], [(20, 32), (21, 26), (26, 22), (31, 25), (32, 32)], [(9, 32), (12, 26), (16, 28), (20, 26), (23, 32)]):
        d.poly(pts, ROCK, round_=1)
    for x, y, r in ((3, 15, 1.7), (29, 14, 1.9), (6, 9, 1.1), (27, 7, 1.2)):
        d.oval(x, y, r, r, ROCK, round_=.6, outline=.4)

    d = new("thunderclap")
    d.rays(16, 14, 3, 16, 14, 4, "#FFFFFF", 0)
    for k in (-1, 1):
        def at(x, y, k=k):
            return 16 + k * x, y
        d.path([at(15, 28), at(9, 20)], 7.4, SKIN)
        for i, y in enumerate((6, 9, 12.2, 15.4)):
            d.path([at(9.5, 17 - i * .4), at(3 + i * .5, y)], 3.6, SKIN, round_=.8, outline=.5)
        d.oval(*at(8, 18), 5, 5.2, SKIN)
        d.path([at(8, 19), at(3, 20.5)], 3.4, SKIN, round_=.8, outline=.5)

    d = new("hulk_transform")
    d.poly([(6, 7), (10, 2), (16, .8), (22, 2), (26, 7), (27, 14), (26, 23), (21, 30), (11, 30), (6, 23), (5, 14)], SKIN, round_=2.4)
    for k in (-1, 1):
        d.oval(16 + k * 11.6, 16.5, 2, 3.2, SKIN, round_=.8)
    d.poly([(5, 13), (5, 6), (9, 1.4), (16, 0), (23, 1.4), (27, 6), (27, 13), (24.6, 9), (22, 10.4), (19, 7.4), (16, 10), (13, 7.4), (10, 10.4), (7.4, 9)], HAIR, round_=1.2)
    for k in (-1, 1):
        d.poly([(16 + k * x, y) for x, y in ((1.4, 17.4), (8.8, 14), (8, 18.2), (3, 19))], "#FFFFFF", flat=True, outline=.8)
        d.oval(16 + k * 4.6, 17.2, 1.1, 1.3, "#1F7A2A", flat=True, outline=0)
        d.path([(16 + k * 1.4, 15.6), (16 + k * 9.4, 12)], 2.6, SKIN_DARK, round_=.7, outline=.4)
    d.path([(16, 18), (16, 21)], 3.2, SKIN, round_=.9, outline=.3)
    d.poly([(10, 24), (22, 24), (21, 27.6), (11, 27.6)], "#FFFFFF", flat=True, outline=.8)
    for x in (13, 16, 19):
        d.path([(x, 24), (x, 27.6)], .5, "#1E4A1C", flat=True, outline=0)

    d = new("hulk_leap")
    for x, y, r in ((5, 29, 3), (11, 30, 3.4), (18, 30, 3.2), (25, 29, 3), (29, 30, 2)):
        d.oval(x, y, r, r * .8, "#D8C8A8", round_=1, outline=.4)
    d.limbs((4.8, SKIN, [(12, 17), (8, 20), (10, 25)]), (4.8, SKIN, [(18, 17), (23, 18), (21, 24)]), (5.6, SHORTS, [(13, 16), (10, 19)]), (5.6, SHORTS, [(17, 16), (21, 17.6)]))
    d.limbs((5, SKIN, [(10, 9), (4, 9), (3, 3)]), (5, SKIN, [(20, 9), (26, 7), (28, 2.6)]))
    d.poly([(8, 7), (15, 5.4), (22, 7), (20.4, 15), (10.4, 15)], SKIN, round_=1.6)
    d.oval(15, 4.6, 3.2, 3.6, SKIN, round_=.8).poly([(11.8, 4), (12.4, .8), (17.6, .8), (18.2, 4), (15, 2.6)], HAIR, round_=.6, outline=0)

    d = new("rock_throw")
    for x, y, w in ((2, 21, 1.6), (5, 26.6, 2.2), (11, 30, 1.6)):
        d.path([(x, y), (x + 8, y - 8)], w, "#D8C8A8", flat=True, outline=0)
    d.poly([(11, 9), (16, 3), (24, 2.4), (30, 8), (29.4, 17), (23, 22), (14, 20), (10, 15)], ROCK, round_=2.2)
    d.path([(17, 7), (20, 11), (18, 15)], .9, "#5A3E24", flat=True, outline=0).path([(20, 11), (25.4, 12.4)], .9, "#5A3E24", flat=True, outline=0)

    def face(d, x, y, s, hair=HAIR):
        """The Hulk's head, seen from the front."""
        def at(*points):
            return [(x + u * s, y + v * s) for u, v in points]
        d.poly(at((-9, -7), (-5, -12), (5, -12), (9, -7), (9.4, 2), (7, 10), (3, 13), (-3, 13), (-7, 10), (-9.4, 2)), SKIN, round_=2)
        d.poly(at((-10, 0), (-10, -8), (-6, -13), (0, -14.4), (6, -13), (10, -8), (10, 0), (7.6, -5), (4, -6.6), (0, -5), (-4, -6.6), (-7.6, -5)), hair, round_=1)
        return at

    d = new("hulk_roar")
    at = face(d, 12, 16, .98)
    for k in (-1, 1):
        d.poly(at((k * 1.4, -1), (k * 7.4, -4), (k * 6.6, 0), (k * 2.4, .4)), "#FFFFFF", flat=True, outline=.7)
        d.path(at((k * 1, -2.4), (k * 8, -5)), 2.2, SKIN_DARK, round_=.6, outline=.4)
    d.oval(12, 22, 4.8, 5.2, "#5A1420", flat=True, outline=.8)
    d.poly(at((-3.6, 2.4), (3.6, 2.4), (2.8, 4.4), (-2.8, 4.4)), "#FFFFFF", flat=True, outline=0)
    for r in (13, 17):
        d.arc(12, 20, r, -42, 32, 2, LIME)

    new("ravager").rays(16, 15, 8, 17.6, 14, 4.6, "#E8402A", 8).fist(16, 14.4, 1.06, SKIN, SKIN_DARK)

    d = new("rampage")
    for x, y in ((2, 7), (1, 14), (3, 27)):
        d.path([(x, y), (x + 9, y)], 1.7, LIME, flat=True, outline=0)
    d.fist(11, 20, .62, SKIN_DARK, "#2C6A22")
    d.fist(21, 12, .84, SKIN, SKIN_DARK, -1)

    d = new("endless_fury")
    d.arc(16, 16, 12.6, 20, 160, 2.8, "#E8402A").arc(16, 16, 12.6, 200, 340, 2.8, "#E8402A")
    d.poly([(1, 17), (8.4, 17), (4.2, 23.4)], "#E8402A", flat=True, outline=0).poly([(31, 15), (23.6, 15), (27.8, 8.6)], "#E8402A", flat=True, outline=0)
    d.fist(16, 15.4, .66, SKIN, SKIN_DARK)

    d = new("aftershock")
    d.arc(16, 27, 14.6, 190, 350, 2.4, YELLOW).arc(16, 27, 9.4, 195, 345, 2.8, "#FFFFFF")
    d.fist(16, 9.4, .7, SKIN, SKIN_DARK, -1)
    for pts in ([(0, 32), (2, 28), (9, 26), (12, 32)], [(20, 32), (23, 26), (30, 28), (32, 32)], [(10, 32), (13, 27.4), (19, 27.4), (22, 32)]):
        d.poly(pts, ROCK, round_=.9)

    def glasses(d, at, w=1.2):
        for k in (-1, 1):
            d.poly(at((k * 1, -2.6), (k * 7.4, -2.6), (k * 7, 2.4), (k * 1.6, 2.4)), "#D8F0FF", round_=.6, outline=.9)
            d.oval(*at((k * 4.2, 0))[0], .9, 1.1, "#1F5A2A", flat=True, outline=0)
            d.path(at((k * 1, -2.8), (k * 8.8, -2.8)), w, "#20242C", flat=True, outline=0)
        return d

    d = new("professor")
    at = face(d, 16, 17, 1.08)
    glasses(d, at)
    d.path(at((-3.4, 8), (0, 9.2), (3.4, 8)), 1.1, "#1E4A1C", flat=True, outline=0)

    d = new("gamma_wave")
    d.arc(16, 16, 14.4, 0, 360, 1.8, "#4FBF3A").arc(16, 16, 10.4, 0, 360, 2.4, LIME)
    d.poly([(13.4, 9), (18.6, 9), (18.6, 13.4), (23, 13.4), (23, 18.6), (18.6, 18.6), (18.6, 23), (13.4, 23), (13.4, 18.6), (9, 18.6), (9, 13.4), (13.4, 13.4)], "#FFFFFF", round_=.8)

    d = new("clear_mind")
    at = face(d, 13, 18.6, .86)
    for k in (-1, 1):
        d.arc(13 + k * 3.8, 18, 2.2, 20, 160, 1.2, "#1E4A1C")
    d.path(at((-2.6, 8), (2.6, 8)), 1, "#1E4A1C", flat=True, outline=0)
    d.oval(25, 8, 6, 6, "#F4F6FA", round_=1).path([(25, 4.6), (25, 8), (27.8, 9.4)], 1.3, "#20242C", flat=True, outline=0)

    d = new("self_control")
    d.arc(16, 18, 13, 180, 360, 4.4, "#4C5054", outline=.6).arc(16, 18, 13, 180, 244, 4.4, LIME, outline=0)
    d.path([(16, 19), (9, 10.6)], 2, "#FFFFFF", flat=True).oval(16, 19, 2.8, 2.8, "#FFFFFF", round_=.7)
    d.fist(16, 27, .4, SKIN, SKIN_DARK)

    # ---- Captain America
    new("shield_ricochet").path([(3, 27), (9, 4), (17, 14)], 2.6, YELLOW, flat=True).shield(21, 20, 10.4).poly([(.6, 21), (7.4, 22.6), (2, 30.6)], YELLOW, flat=True)

    d = new("shield_slam")
    d.rays(16, 25, 7, 18, 15, 4, SPARK, 180, 190)
    d.shield(16, 14, 12.4)
    d.path([(1, 29), (8, 27.4), (16, 27), (24, 27.4), (31, 29)], 2.6, "#FFFFFF", flat=True)
    d.path([(12, 31), (15, 28), (18, 31.4)], 1, YELLOW, flat=True, outline=0)

    d = new("shield_throw_basic")
    for x, y, w in ((1, 8, 1.6), (0, 15, 2.4), (1, 22, 1.6), (4, 27.4, 1.2)):
        d.path([(x, y), (17, y)], w, "#CFE2FF", flat=True, outline=0)
    d.shield(20, 16, 11.6)

    d = new("soldier_charge")
    for x, y in ((0, 9), (0, 15), (0, 21)):
        d.path([(x + .8, y), (9, y)], 1.6, "#CFE2FF", flat=True, outline=0)
    d.limbs((4, BLUE, [(12, 19), (8, 24), (3, 25)]), (4, BLUE, [(13, 19), (18, 23), (16, 28)]), (4, RED, [(5, 24.8), (2.6, 26)]), (4, RED, [(16.4, 27), (17.6, 29.4)]))
    d.limbs((7, BLUE, [(15, 11), (12.4, 18)]), (2, WHITE, [(10.4, 17.6), (14.6, 18.6)]))
    d.oval(17, 5.4, 4, 4.2, BLUE, round_=.9).oval(18.8, 7.4, 2.2, 1.6, "#F0B890", round_=.5, outline=0)
    d.shield(23, 15, 8.6)

    d = new("perfect_parry")
    d.rays(9, 10, 3, 13, 12, 3.4, "#FFFFFF", 12)
    d.shield(20, 19, 10.6)
    d.path([(1, 2), (9.4, 10), (4, 17)], 2, YELLOW, flat=True)

    d = new("rally")
    for r in (11, 15):
        d.arc(16, 14, r, 205, 335, 1.8, YELLOW)
    d.path([(16, 31), (16, 11)], 2.2, WOOD)
    d.poly([(17, 6), (29, 9), (25, 13.4), (29, 18), (17, 17)], BLUE, round_=1.2)
    d.star(21.4, 11.8, 3.2, "#FFFFFF")
    for x, c in ((7, BLUE), (25, RED)):
        d.oval(x, 22, 2.8, 2.8, c, round_=.7).path([(x, 27), (x, 32)], 6, c, round_=1)

    d = new("rampart")
    for y in (21, 26, 31):
        for x in range(-2, 34, 9):
            o = 4.5 if y == 26 else 0
            d.poly([(x + o, y - 4.4), (x + o + 8.4, y - 4.4), (x + o + 8.4, y), (x + o, y)], STEEL, round_=.7, outline=.4)
    d.shield(16, 13, 11)

    d = new("hold_the_line")
    d.poly([(2, 5), (30, 5), (30, 28), (2, 28)], "#2E7FD8", round_=1.4)
    for x in (9, 16, 23):
        d.path([(x, 6), (x, 27)], .9, "#8FD6FF", flat=True, outline=0)
    for y in (12, 21):
        d.path([(3, y), (29, y)], .9, "#8FD6FF", flat=True, outline=0)
    d.star(16, 16.6, 8, "#FFFFFF")

    d = new("rampart_vigour")
    d.oval(10.6, 11.6, 7.4, 7.4, RED, outline=.7).oval(21.4, 11.6, 7.4, 7.4, RED, outline=.7).poly([(3.6, 14), (28.4, 14), (16, 29)], RED)
    d.poly([(8, 9), (24, 9), (24, 17), (16, 23)], RED, round_=1.4, outline=0)
    d.star(16, 14.6, 6.2, "#FFFFFF")

    d = new("rally_courage")
    d.rays(16, 16, 9, 16.6, 16, 3.6, YELLOW, 0)
    d.oval(16, 16, 9, 9, BLUE).star(16, 16, 8, "#FFFFFF")

    d = new("shield_master")
    d.arc(16, 16, 14, 190, 260, 2.4, YELLOW).arc(16, 16, 14, 10, 80, 2.4, YELLOW)
    d.arc(16, 16, 14, 280, 350, 2.4, "#FFFFFF").arc(16, 16, 14, 100, 170, 2.4, "#FFFFFF")
    d.shield(16, 16, 10.4)

    d = new("shield_recall")
    d.arc(12, 17, 11, 80, 300, 2.8, YELLOW)
    d.poly([(9.6, 32.4), (10.6, 23.4), (17.6, 28.6)], YELLOW, flat=True, outline=.4)
    d.shield(21, 11, 9.6)

    d = new("more_bounces").path([(2, 6), (8, 28), (14, 8), (20, 28), (25, 13)], 2.2, YELLOW, flat=True)
    d.shield(25, 9, 6.8)

    d = new("slam_volley")
    for x, y in ((3, 6), (16, 2), (29, 6)):
        d.path([(16, 22), (x, y)], 2, YELLOW, flat=True).oval(x, y + .6, 2.4, 2.4, RED, round_=.6)
    d.shield(16, 19, 9.4)
    d.path([(3, 31), (10, 28.6), (16, 29), (22, 28.6), (29, 31)], 2.2, "#FFFFFF", flat=True)

    # ---- S.H.I.E.L.D.
    grey, night, ice, amber = "#8E9BA8", "#2B323C", "#9FE8FF", "#FFD27A"

    def spy(d, x, y, s, hair, coat=night):
        """Head and shoulders."""
        d.poly([(x - 9 * s, y + 13 * s), (x - 7 * s, y + 6 * s), (x + 7 * s, y + 6 * s), (x + 9 * s, y + 13 * s)], coat, round_=1.2)
        d.oval(x, y, 6.4 * s, 7 * s, hair).oval(x, y + 1.6 * s, 4.2 * s, 5 * s, "#F0C09A", round_=.9, outline=.3)
        for k in (-1, 1):
            d.oval(x + k * 1.7 * s, y + 1.2 * s, .6 * s, .8 * s, "#20242C", flat=True, outline=0)

    def gun(d, x, y, s, light):
        d.poly([(x - 3 * s, y), (x + 2 * s, y), (x + s, y + 9 * s), (x - 5 * s, y + 9 * s)], night, round_=.9)
        d.poly([(x - 5 * s, y - 4 * s), (x + 13 * s, y - 4 * s), (x + 13 * s, y + s), (x - 5 * s, y + s)], grey, round_=1)
        d.path([(x - 2 * s, y - 1.5 * s), (x + 8 * s, y - 1.5 * s)], 1.7 * s, light, flat=True, outline=0)

    d = new("smoke_screen")
    for x, y, r in ((8, 21, 7), (24, 21, 7.4), (16, 13, 8.4), (12, 25, 6), (21, 26, 6)):
        d.oval(x, y, r, r * .9, "#A8B0BA", round_=2.2, outline=.5)
    d.path([(16, 24), (16, 28)], 5, night).path([(13.6, 22), (18.4, 22)], 1.8, amber, flat=True, outline=.3)

    d = new("icer_shot")
    gun(d, 9, 20, 1, ice)
    d.rays(26, 9, 1.6, 6.6, 6, 1.8, "#FFFFFF", 30).rays(26, 9, 1, 4, 6, 1.4, ice, 0)

    d = new("black_widow")
    d.poly([(5, 5), (27, 5), (16, 16)], RED, round_=1.4).poly([(5, 27), (27, 27), (16, 16)], RED, round_=1.4)
    d.oval(16, 16, 2.4, 2.4, RED, round_=.6, outline=.3)

    d = new("execution")
    d.arc(15, 17, 12.4, 200, 330, 1.8, grey)
    d.path([(5, 28), (10, 23)], 4, night).path([(7, 20), (13, 26)], 2.6, grey, round_=.8)
    d.poly([(10, 21), (27, 3), (29, 5), (12, 24)], "#F2F6FC", round_=.9)
    d.oval(25, 24, 3.6, 3.6, RED, flat=True).oval(25, 24, 1.4, 1.4, "#FFFFFF", flat=True, outline=0)

    d = new("widow_chain")
    d.path([(3, 27), (9, 16), (13, 20), (19, 9)], 2.6, "#6FC4FF", flat=True).path([(13, 20), (21, 21), (28, 26)], 2.6, "#6FC4FF", flat=True)
    d.path([(3, 27), (9, 16), (13, 20), (19, 9)], 1, "#FFFFFF", flat=True, outline=0)
    for x, y in ((20, 7), (28.4, 26.4), (28, 15)):
        d.rays(x, y, 1, 4.6, 8, 1.6, "#FFFFFF", 10)
    d.path([(13, 20), (28, 15)], 1.8, "#6FC4FF", flat=True, outline=0)

    d = new("back_to_shadow")
    d.oval(16, 16, 14, 14, "#4C5868", round_=2.2)
    spy(d, 16, 13, .92, "#A83A22", "#161A20")
    d.arc(16, 16, 14, 20, 160, 3, "#C6CED8")

    d = new("tactician")
    d.arc(16, 16, 11.4, 0, 360, 2.4, amber)
    for a, b in (((16, 0), (16, 9)), ((16, 23), (16, 32)), ((0, 16), (9, 16)), ((23, 16), (32, 16))):
        d.path([a, b], 2.4, amber, flat=True, outline=.4)
    d.oval(16, 16, 3.4, 3.4, RED, round_=.8)

    d = new("turret")
    for a in ((6, 31), (16, 31), (26, 31)):
        d.path([(16, 19), a], 2.4, grey, round_=.7)
    d.path([(13, 14), (29, 10)], 4, night).path([(26, 10.8), (29.4, 10)], 2, amber, flat=True, outline=0)
    d.poly([(5, 9), (17, 7), (19, 18), (7, 20)], grey, round_=1.2).oval(11, 13.4, 2.4, 2.4, RED, flat=True, outline=.4)

    d = new("long_mark")
    d.arc(14, 18, 10, 0, 360, 2.2, amber).oval(14, 18, 3, 3, RED, round_=.8)
    d.oval(24.6, 8, 6.4, 6.4, "#F4F6FA", round_=1).path([(24.6, 4.4), (24.6, 8), (27.6, 9.4)], 1.3, "#20242C", flat=True, outline=0)

    d = new("shield_support")
    for x, y, r in ((5, 27, 5), (27, 27, 5), (16, 29, 5)):
        d.oval(x, y, r, r * .8, "#A8B0BA", round_=1.6, outline=.4)
    spy(d, 16, 10, 1.05, "#4A3324", "#2E4A78")
    d.oval(16, 22.4, 2, 2, "#FFFFFF", flat=True, outline=.3)

    # ---- Thor
    d = new("hammer_flight")
    for x, y, l, w in ((2, 17, 9, 2), (7, 23, 9, 2.6), (15, 29, 9, 2)):
        d.path([(x, y + 3), (x + l, y + 3 - l)], w, SPARK, flat=True, outline=0)
    d.hammer(21, 10, 135, 1.02)

    d = new("mjolnir_throw")
    d.arc(16, 16, 14, 150, 285, 2.4, "#FFFFFF").arc(16, 16, 14, -30, 105, 2.4, SPARK)
    d.hammer(13.4, 12.4, 45, .92)
    for pts in ([(25, 3), (22, 8), (26, 8), (23, 13)], [(4, 22), (8, 23), (6, 27), (10, 28)]):
        d.path(pts, 1.3, YELLOW, flat=True)
    out["mjolnir_call"] = d                         # one skill, two gestures

    # ---- Spider-Man
    d = new("spider_sense")
    for a, x, y in ((-160, 7, 14), (-125, 10, 9), (-90, 16, 7), (-55, 22, 9), (-20, 25, 14)):
        d.wave(x, y, a, 8, YELLOW, 1.8)
    d.mask(16, 20.6, .98)

    d = new("spider_agility")                       # leaping, one leg stretched behind, the other folded
    for x, y in ((1, 17), (4, 22), (13, 29)):
        d.path([(x, y + 4), (x + 5, y - 1)], 1.6, "#CFE2FF", flat=True, outline=0)
    spidey(d, (23, 8.4), (18.6, 12.6), (13, 17.6), [[(18, 11.6), (13, 7), (16, 2.4)], [(19.6, 13.6), (25.4, 16), (30, 12.4)]],
           [((12.4, 17), (7, 20), (2.6, 28)), ((13.6, 18.4), (20.6, 20.6), (18, 28))], 1.3)
    d.poly([(23.4, 9), (27, 6.8), (26.8, 10.2)], WHITE, flat=True, outline=.4)

    d = new("web_swing")
    d.path([(30, 1), (13, 13)], 1.6, WEB, flat=True)
    spidey(d, (8, 14), (10.6, 18), (15, 22.4), [[(10.6, 17), (15.6, 16.6), (17, 10.4)], [(10.4, 18.6), (6, 21.4), (2.6, 19)]],
           [((15, 22.4), (21, 21), (25, 26)), ((14.6, 23), (17, 28), (24, 30))], 1.25)
    d.poly([(5, 14.4), (8.4, 12.8), (8, 16)], WHITE, flat=True, outline=.4)

    d = new("web_pull")
    d.path([(31, 1), (1, 31)], 2.6, WEB, round_=.6)
    for i in range(7):
        x = 28.6 - i * 4.2
        d.path([(x - 1, 32 - x - 1), (x + 1, 32 - x + 1)], .6, "#8FA2BC", flat=True, outline=0)
    d.path([(31, 29), (20, 20)], 8, RED, round_=1.4)
    d.path([(27.8, 21.6), (22.6, 27)], 1, "#8E1218", flat=True, outline=0)
    d.oval(17.4, 17.4, 6.4, 6.4, RED, round_=1.6)
    for i in range(4):
        x, y = 10.4 + i * 3.2, 16.4 - i * 3.2
        d.path([(x, y), (x + 4, y + 4)], 3.4, RED, round_=.8, outline=.5)
    d.path([(14, 23), (19, 21.6), (21, 17.4)], 3.4, RED, round_=.8, outline=.5)
    # ---- Arts mystiques: the mind rises, golden, out of the sleeping body
    d = new("astral_form")
    d.rays(16, 11, 10, 17, 14, 3, "#FF9A3D", 90)
    d.oval(4.6, 27.6, 3, 2.8, "#8FA2BC")
    d.path([(9, 28), (19, 28)], 5, "#5B7196")
    d.path([(20, 28), (30, 28.4)], 3.6, "#435674")
    d.path([(16, 12), (13.6, 20), (10, 24.6)], 5, "#FFC45A")
    d.path([(15.4, 12), (8.6, 14), (5, 9)], 3, "#FFD98A")
    d.path([(16.6, 12), (23.4, 14), (27, 9)], 3, "#FFD98A")
    d.path([(16, 10.6), (15.4, 16.6)], 7, "#FFD98A")
    d.oval(16.4, 5, 3.8, 4.2, "#FFF0C2")
    # ---- Loki: the helmet with its horns, and the one that is not there behind it
    d = new("illusion")

    def helmet(x, y, s, gold, dark):
        def at(*points):
            return [(x + a * s, y + b * s) for a, b in points]
        for m in (-1, 1):
            d.path(at((m * 4.4, -3), (m * 7.4, -8), (m * 7, -13), (m * 4, -17)), 2.5 * s, gold, round_=.8)
        d.poly(at((-7, -2), (-4, -6), (4, -6), (7, -2), (6.6, 6), (3.6, 10), (2.6, 3), (0, 5.4), (-2.6, 3), (-3.6, 10), (-6.6, 6)), gold, round_=1.2)
        d.path(at((-5, 0), (0, -2.4), (5, 0)), .8 * s, dark, flat=True, outline=0)
    helmet(21.6, 19, .82, "#1F7A45", "#0F3D24")
    helmet(12, 20.4, 1, "#F0C24A", "#7A5716")
    # ---- Vision: the face of anybody, held before a head of metal
    d = new("disguise")
    d.poly([(9, 30), (12, 26), (18, 24), (24, 24), (29, 26), (31, 30)], "#2F5A54", round_=1)
    d.path([(20.6, 20), (20.6, 25)], 6, "#7A2430")
    d.oval(20.4, 13, 8.4, 10.4, "#A3303C", round_=2)
    d.oval(23.4, 6.6, 1.8, 1.8, "#FFD23F", flat=True)
    d.poly([(4, 7), (11.4, 5), (18.8, 7), (18.8, 16), (15.6, 23), (11.4, 26), (7.2, 23), (4, 16)], "#E9B58E", round_=1.8)
    d.poly([(4, 10.6), (4, 6), (7, 3.4), (15.8, 3.4), (18.8, 6), (18.8, 10.6), (15.4, 8.4), (7.4, 8.4)], "#5A3820", round_=1)
    for m in (-1, 1):
        d.oval(11.4 + m * 3.4, 13.6, 1.7, 1.3, "#2A1810", flat=True, outline=0)
    d.path([(8.8, 20), (11.4, 21), (14, 20)], 1.2, "#9A5A40", flat=True, outline=0)
    # ---- Mark 45: darts bursting out in every direction; two beams that meet
    d = new("swarm_darts")
    for a in (-160, -125, -90, -55, -20):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        d.path([(16 + c * 5, 25 + s * 5), (16 + c * 13, 25 + s * 13)], 1.6, "#FF9A3D", flat=True, outline=0)
        x, y = 16 + c * 20, 25 + s * 20
        d.poly([(x + c * 4, y + s * 4), (x - c * 4 - s * 2.4, y - s * 4 + c * 2.4), (x - c * 2, y - s * 2), (x - c * 4 + s * 2.4, y - s * 4 - c * 2.4)], "#E8EDF4", outline=.6)
    d.path([(10, 28), (22, 28)], 6, RED, round_=1.4)

    d = new("converging_beam")
    for m in (-1, 1):
        d.path([(16 + m * 11, 26), (16, 9)], 4, "#5FD8FF", flat=True, outline=0)
        d.path([(16 + m * 11, 26), (16, 9)], 1.8, "#FFFFFF", flat=True, outline=0)
        d.oval(16 + m * 11, 26, 4.4, 4.4, RED).oval(16 + m * 11, 26, 2, 2, "#DFF8FF", flat=True, outline=0)
    d.rays(16, 9, 3.4, 8.6, 12, 2, "#9FEBFF", 90).oval(16, 9, 3.6, 3.6, "#FFFFFF", flat=True, outline=0)
    # ---- War Machine: two barrels on a forearm, six of them seen from the front, a fat missile
    d = new("forearm_cannons")
    d.path([(4, 28), (14, 18)], 10, "#3A3F48", round_=1.6).path([(5, 22.6), (9.4, 27)], 2, "#6C727B", flat=True, outline=.3)
    for m in (0, 6):
        d.path([(13 + m, 13 + m), (20 + m * .9, 6 + m * .9)], 3.6, "#A6ACB4", round_=1.2)
    d.rays(25, 5, 2, 6, 8, 1.6, "#FFB03A", 20).oval(25, 5, 2.4, 2.4, "#FFF1B8", flat=True, outline=0)
    d = new("shoulder_minigun")
    d.oval(16, 16, 13, 13, "#3A3F48", round_=1.6).oval(16, 16, 10.6, 10.6, "#1B1E23", flat=True, outline=0)
    for i in range(6):
        x, y = 16 + 6.6 * math.cos(math.radians(60 * i)), 16 + 6.6 * math.sin(math.radians(60 * i))
        d.oval(x, y, 3, 3, "#A6ACB4").oval(x, y, 1.5, 1.5, "#FF9A3D" if i == 5 else "#0C0D10", flat=True, outline=0)
    d.oval(16, 16, 2.2, 2.2, "#6C727B")
    d = new("ex_wife")
    d.poly([(5, 21), (11, 27), (7, 30), (2, 25)], "#C22A2A", round_=.9)
    d.path([(9, 23), (21, 11)], 9, "#6C727B", round_=1.6)
    d.poly([(17.4, 8.4), (23.6, 14.6), (29, 3)], "#3A3F48", round_=1.2)
    d.path([(13, 13), (19, 19)], 1.8, "#FFCB4D", flat=True, outline=.3)
    # ---- Mark 85: a pane before the forearm, a blade of light, two bolts, four segments and what they gather
    d = new("forearm_shield")
    d.path([(4, 29), (13, 18)], 7, RED, round_=1.6).path([(5.4, 23), (9.4, 27)], 2, "#E8B040", flat=True, outline=.3)
    d.poly([(15, 2), (27, 5), (30, 15), (25, 26), (14, 29), (10, 16)], "#1E7FA8", round_=2.2)
    d.poly([(16, 5), (25.4, 7.4), (27.4, 15), (23.6, 23.6), (15.4, 26), (12.6, 16)], "#5FD8FF", round_=3, outline=0)
    for p in ([(12.6, 16), (27.4, 15)], [(19.5, 15.6), (16, 5)], [(19.5, 15.6), (15.4, 26)]):
        d.path(p, .9, "#E8FBFF", flat=True, outline=0)
    d = new("nano_gauntlet")
    for i, colour in enumerate(("#A64DFF", "#3A86FF", "#E0243C", "#FF8A1F")):
        d.path([(8.6 + i * 4.9, 15), (8.6 + i * 4.9, 5 + abs(i - 1.4) * 1.3)], 4.4, RED, round_=1.8)
    d.poly([(6, 12), (26, 12), (25, 23), (22, 30), (10, 30), (7, 23)], RED, round_=1.8)
    d.path([(27, 21), (30, 14)], 4.4, RED, round_=1.8)
    d.path([(9.6, 26.6), (22.4, 26.6)], 2.6, "#E8B040", flat=True, outline=.3)
    for i, colour in enumerate(("#A64DFF", "#3A86FF", "#E0243C", "#FF8A1F")):
        d.oval(8.6 + i * 4.9, 13.4, 1.9, 1.9, colour, flat=True, outline=.5)
    d.oval(16, 20.4, 3.4, 3.4, "#FFD23F", flat=True, outline=.6).oval(29.2, 15.6, 1.7, 1.7, "#38E8B0", flat=True, outline=.5)
    d = new("energy_blade")
    d.path([(9, 23), (28, 4)], 5.4, "#2FA8D8", flat=True, outline=0).path([(9, 23), (28, 4)], 3.6, "#7FE8FF", flat=True, outline=0).path([(9, 23), (27.4, 4.6)], 1.6, "#FFFFFF", flat=True, outline=0)
    d.path([(4, 28), (11, 21)], 8, RED, round_=1.8).path([(7.4, 19), (13, 24.6)], 2.6, "#E8B040", round_=.7)
    d = new("energy_bolts")
    for x, y in ((9, 25), (21, 27)):
        d.path([(x, y), (x + 8, y - 17)], 5, "#2FA8D8", flat=True, outline=0).path([(x + 2, y - 4), (x + 8, y - 17)], 2.6, "#FFFFFF", flat=True, outline=0)
        d.rays(x + 8, y - 18, 1.6, 5, 8, 1.6, "#9FEBFF", 22).oval(x, y, 4.4, 4.4, RED).oval(x, y, 2, 2, "#DFF8FF", flat=True, outline=0)
    d = new("lightning_collector")
    for a in (-158, -118, -62, -22):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        d.poly([(16 + c * 5 - s * 2.4, 20 + s * 5 + c * 2.4), (16 + c * 13.4, 20 + s * 13.4), (16 + c * 5 + s * 2.4, 20 + s * 5 - c * 2.4)], RED, round_=1)
        d.path([(16 + c * 14, 20 + s * 14), (16 + c * 16, 20 + s * 16)], 1.8, "#9FEBFF", flat=True, outline=0)
    d.poly([(17.4, 1), (9.6, 13), (14.6, 13), (12.4, 21), (21.6, 9.4), (16.4, 9.4), (19.6, 1)], YELLOW, round_=.8)
    d.poly([(10, 21), (22, 21), (21, 29), (16, 31), (11, 29)], RED, round_=1.6)
    d.poly([(13, 22.6), (19, 22.6), (18, 27), (16, 28.6), (14, 27)], "#DFF8FF", flat=True, outline=.5)
    # ---- Gadgets of Spider-Man

    def web(cx, cy, r, w=.9):
        for a in range(0, 360, 45):
            d.path([(cx, cy), (cx + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a)))], w, WEB, flat=True, outline=0)
        for k in (.42, .78):
            pts = [(cx + r * k * math.cos(math.radians(a)), cy + r * k * math.sin(math.radians(a))) for a in range(0, 361, 45)]
            d.path(pts, w, WEB, flat=True, outline=0)
    d = new("electric_web")
    web(16, 16, 14.6)
    d.poly([(19.6, 1.6), (9.4, 17.4), (15, 17.4), (11.8, 30.4), (23, 13), (17, 13)], YELLOW, outline=1)

    d = new("web_grenade")
    web(20.6, 11.4, 11, .8)
    d.oval(13, 19, 8.4, 8.4, "#59657A")
    d.path([(5.6, 19), (20.4, 19)], 2.2, RED, flat=True, outline=.3).oval(13, 19, 2.6, 2.6, "#BFE4FF", flat=True)
    d.path([(7.6, 11.4), (5, 8)], 2.6, STEEL)

    d = new("scout_drone")
    for x, y in ((6.6, 8.6), (25.4, 8.6), (6.6, 23.4), (25.4, 23.4)):
        d.path([(16, 16), (x, y)], 1.8, STEEL, round_=.6)
        d.oval(x, y, 5, 5, "#8FA2BC", round_=1).oval(x, y, 3, 3, "#2A3550", flat=True, outline=0).oval(x, y, 1.1, 1.1, WHITE, flat=True, outline=0)
    d.oval(16, 16, 5.2, 7, RED).oval(16, 12.6, 2.2, 2, "#BFF0FF", flat=True, outline=.3)

    d = new("gadget_switch")
    d.arc(16, 16, 12, 200, 330, 2.6, WHITE).arc(16, 16, 12, 20, 150, 2.6, WHITE)
    d.poly([(30.6, 12.4), (22.4, 11.4), (28.2, 5.2)], WHITE, flat=True, outline=0).poly([(1.4, 19.6), (9.6, 20.6), (3.8, 26.8)], WHITE, flat=True, outline=0)
    web(16, 16, 7.4, .8)

    d = new("spider_legs")
    for m in (-1, 1):
        for knee, tip in (((9, 3), (13.4, 15)), ((12.6, 14), (11, 28.6))):
            d.path([(16 + m * 2, 14), (16 + m * knee[0], knee[1])], 2.6, "#F0BE4A", round_=.7)
            x, y = 16 + m * knee[0], knee[1]
            d.poly([(x - 1.5, y), (x + 1.5, y), (16 + m * tip[0], tip[1])], "#FFDE8A", outline=.6)
    d.oval(16, 15, 4.6, 6.6, RED).oval(16, 14.4, 1.7, 2.6, "#F0BE4A", flat=True, outline=.3)
    # ---- The Wasp
    d = new("wasp_sting")
    d.path([(4, 28), (12.6, 19.4)], 7, "#2B3A63", round_=1.4)
    d.path([(10, 17), (15, 22)], 3.4, "#E9B93C", round_=.8)
    d.path([(14.6, 17.4), (29, 3)], 3.6, "#FFC92E", flat=True, outline=0).path([(14.6, 17.4), (29, 3)], 1.5, "#FFFBE0", flat=True, outline=0)
    d.rays(15, 17, 2.4, 7.4, 10, 2, "#FFE27A", 20).oval(15, 17, 2.8, 2.8, "#FFFFFF", flat=True, outline=0)

    d = new("wasp_dive")
    for x, y in ((2, 10), (6, 4), (13, 2.4)):
        d.path([(x, y), (x + 6, y + 6)], 1.3, "#FFE27A", flat=True, outline=0)
    for pts in ([(16, 14), (27, 1.6), (30, 6.4), (18.4, 16)], [(14, 16), (1.6, 27), (6.4, 30), (16, 18.4)]):
        d.poly(pts, "#CFE9FF", round_=.8, outline=.6)
    d.path([(11.6, 11.6), (19.6, 19.6)], 6, "#2B3A63").path([(14.4, 12.4), (12.4, 14.4)], 1.8, "#E9B93C", flat=True, outline=0).path([(18.2, 16.2), (16.2, 18.2)], 1.8, "#E9B93C", flat=True, outline=0)
    d.oval(23.6, 23.6, 4.6, 4.6, "#D9A62E").path([(23.4, 27), (27, 23.4)], 2, "#FF5A4A", flat=True, outline=.3)
    # ---- Suits: jaws, four small cannons, two engines, a fist, a cage
    gold, dark, light = "#E8B040", "#4A5260", "#7FEFFF"
    d = new("nano_clamps")
    for m in (-1, 1):
        d.path([(16 + m * 3, 6), (16 + m * 11, 11), (16 + m * 11, 20), (16 + m * 4, 26)], 5, RED, round_=1.4)
        d.path([(16 + m * 10.6, 20), (16 + m * 3.4, 27)], 2.4, STEEL)
    d.oval(16, 6.5, 5, 4, gold)
    d.oval(16, 17, 2.6, 2.6, light, flat=True)
    d = new("nano_sentries")
    for x, y in ((8, 8), (24, 8), (8, 23), (24, 23)):
        d.rays(x, y - 2, 3, 6, 6, 1.4, light, 0)
        d.path([(x, y - 3), (x, y + 4)], 6.4, RED, round_=1.4)
        d.path([(x, y - 5), (x, y - 3)], 4, dark)
        d.oval(x, y - 5.6, 1.6, 1.2, light, flat=True)
    d = new("nano_boost")
    for m in (-1, 1):
        d.poly([(16 + m * 7 - 4, 21), (16 + m * 7 + 4, 21), (16 + m * 7, 31)], "#FF9A2E", round_=1)
        d.path([(16 + m * 7, 7), (16 + m * 7, 18)], 8, RED, round_=1.8)
        d.path([(16 + m * 7 - 3, 21), (16 + m * 7 + 3, 21)], 3, dark)
        d.poly([(16 + m * 11, 10), (16 + m * 15, 20), (16 + m * 11, 18)], STEEL)
    d.path([(16, 8), (16, 16)], 4, gold)
    d = new("iron_grip")                # a hand of metal from the side, closing on somebody
    d.path([(2, 16), (9, 16)], 13, RED, round_=2)
    d.path([(5, 9.6), (5, 22.4)], 2.4, gold)
    d.oval(12.6, 16, 5.6, 7, RED, round_=2)
    d.oval(12.6, 16, 2.2, 2.2, light, flat=True)
    d.path([(14, 10), (22, 5), (28.4, 9.6), (27.4, 13.4)], 4.6, RED, round_=1.2)
    d.path([(14, 22), (22, 27), (28.4, 22.4), (27.4, 18.6)], 4.6, RED, round_=1.2)
    for x, y in ((22, 5), (22, 27), (28.2, 9.8), (28.2, 22.2)):
        d.oval(x, y, 2.2, 2.2, gold, round_=.8)
    d.oval(22.4, 16, 3.4, 4.4, "#5FA05A", round_=1.2)
    d = new("veronica_cage")
    d.poly([(3, 9), (8, 3), (24, 3), (29, 9)], RED, round_=1.4)
    for x in (6, 12.6, 19.4, 26):
        d.path([(x, 10), (x, 26)], 2.6, STEEL)
    d.path([(5, 17), (27, 17)], 2, gold)
    d.path([(4, 27.6), (28, 27.6)], 4, RED)
    d.oval(16, 6, 2.4, 1.6, light, flat=True)
    branches_of_the_sky(new)
    branches_of_the_runes(new)
    branches_of_the_reactor(new)
    octopus.arms(new)
    falcon.icons(new)
    wanda.icons(new)
    cosmic.icons(new)
    symbiote.icons(new)
    stones.icons(new)
    synth.icons(new)
    hawkeye.icons(new)
    green_magic(new)
    branches_of_the_panther(new)
    branches_of_the_spider(new)
    branches_of_the_ant(new)
    return {name: d.image() for name, d in out.items()}


def bolt(d, x, y, s=1.0, colour=YELLOW):
    """A flash of lightning, its point at the bottom."""
    d.poly([(x + a * s, y + b * s) for a, b in ((2, -9), (-4, 1), (-.6, 1), (-2.4, 9), (4.4, -2), (.8, -2), (4, -9))], colour, round_=.8)


def ring(d, x, y, r, colour, w=1.8, rx=None):
    d.path([(x + (rx or r) * math.cos(a * math.pi / 16), y + r * math.sin(a * math.pi / 16)) for a in range(33)], w, colour, round_=.6)


def cloud(d, x, y, colour="#8794A6"):
    for a, b, r in ((-7, 1, 4.4), (7, 1, 4.4), (-2.4, -2, 5.4), (3.4, -1, 4.6)):
        d.oval(x + a, y + b, r, r * .85, colour)
    d.oval(x, y + 2, 8, 3, colour, outline=0)


def someone(d, x, y, s, colour):
    d.poly([(x - 5 * s, y + 10 * s), (x - 4 * s, y), (x + 4 * s, y), (x + 5 * s, y + 10 * s)], colour)
    d.oval(x, y - 4 * s, 3.2 * s, 3.4 * s, colour)


def branches_of_the_sky(new):
    d = new("thunder_god")
    d.rays(16, 16, 10, 15, 10, 1.4, SPARK)
    d.oval(16, 16, 9, 9, "#2E4A86")
    bolt(d, 16, 16, 1.05)
    d = new("storm_call")
    cloud(d, 16, 7.6)
    for x, y, s in ((7.6, 21, .8), (24.4, 21, .8), (16, 22.4, 1)):
        bolt(d, x, y, s)
    d = new("thunder_fury")
    bolt(d, 12.6, 17, 1.35)
    d.poly([(24.6, 4), (30, 11), (26.6, 11), (26.6, 19), (22.6, 19), (22.6, 11), (19.2, 11)], SPARK, round_=.9)
    d = new("instant_storm")
    cloud(d, 16, 9)
    bolt(d, 21, 22, 1)
    for y, x in ((18, 4), (22.4, 2.4), (26.8, 5)):
        d.path([(x, y), (x + 8, y)], 1.7, SPARK, round_=.6)
    d = new("asgard_warrior")
    for x, y, r, c in ((6.4, 24, 3, "#7C8799"), (13, 18.4, 4, STEEL), (22.4, 10.4, 6, YELLOW)):
        d.rays(x, y, r * .7, r * 1.4, 8, r * .45, c)
        d.oval(x, y, r * .8, r * .8, c)
    d = new("hammer_whirl")
    for turn in (0, math.pi):
        arc = [(16 + 11 * math.cos(turn + a * .16), 16 + 11 * math.sin(turn + a * .16)) for a in range(15)]
        d.path(arc, 3, SPARK, round_=.8)
        x, y = arc[-1]
        t = turn + 14 * .16
        ux, uy = -math.sin(t), math.cos(t)
        d.poly([(x + ux * 5, y + uy * 5), (x + uy * 4.4, y - ux * 4.4), (x - uy * 4.4, y + ux * 4.4)], SPARK, round_=.8)
    d.oval(16, 16, 4, 4, STEEL)
    d = new("warrior_vigour")
    d.poly([(16, 29), (4, 16), (4, 9), (9.6, 5), (16, 10), (22.4, 5), (28, 9), (28, 16)], RED, round_=2)
    bolt(d, 16, 16.4, .78)
    d = new("cutting_return")
    d.path([(27, 25), (14, 25), (7, 21), (6, 14), (11, 9), (20, 8.4)], 3.6, SPARK, round_=1)
    d.poly([(18.6, 2.6), (28.6, 8.6), (18.6, 14.6)], SPARK, round_=1)
    d.rays(16, 25, 2, 6, 8, 1.4, YELLOW)
    d.oval(16, 25, 2.6, 2.6, YELLOW)


def branches_of_the_runes(new):
    amber, pale, violet = "#FFA62E", "#FFE3A0", "#8E7BD8"
    d = new("kamar_taj_master")
    ring(d, 16, 16, 12.4, amber)
    for turn in (0, 45):
        c = [(16 + 10 * math.cos(math.radians(turn + 90 * i)), 16 + 10 * math.sin(math.radians(turn + 90 * i))) for i in range(5)]
        d.path(c, 1.4, amber, round_=.5, outline=.4)
    d.oval(16, 16, 3.4, 3.4, pale)
    d = new("mirror_images")
    for x, s, c in ((7, .85, "#A86A20"), (25, .85, "#A86A20"), (16, 1.25, amber)):
        someone(d, x, 15.4, s, c)
    d = new("flowing_gestures")
    ring(d, 18, 17, 10.4, amber, 2)
    d.path([(18, 10.6), (18, 17), (22.6, 19.6)], 2, pale, round_=.6)
    for y in (11, 17, 23):
        d.path([(2, y), (6, y)], 1.7, amber, round_=.6)
    d = new("strike_behind")
    ring(d, 25, 15, 11, amber, 2, rx=4.6)
    someone(d, 8, 15.4, 1.1, violet)
    d.path([(25, 15), (18, 15)], 2.8, pale, round_=.8)
    d.poly([(12.4, 15), (19, 10.6), (19, 19.4)], pale, round_=.8)
    d = new("sanctum_guardian")
    d.poly([(16, 2), (28, 6), (27, 17), (16, 30), (5, 17), (4, 6)], amber, round_=2)
    for x in (11, 21):
        someone(d, x, 14.6, .72, "#5A3208")
    d = new("return_portal")
    ring(d, 9, 16, 12.4, amber, 2.4, rx=5)
    d.path([(29, 9.6), (13, 9.6), (13, 20.6), (22, 20.6)], 2.4, pale, round_=.8)
    d.poly([(29, 20.6), (21.6, 16), (21.6, 25.2)], pale, round_=.8)
    d = new("steady_runes")
    ring(d, 16, 16, 12.4, amber)
    d.poly([(16, 6.4), (24.4, 11.2), (24.4, 20.8), (16, 25.6), (7.6, 20.8), (7.6, 11.2)], "#B8701C", round_=1.2)
    d.path([(11.4, 16), (15, 19.6), (21, 12.6)], 2.6, pale, round_=.8)
    d = new("mirror_prison")
    for a, b, c, col in (((3, 4), (14, 2), (8, 15), "#C9BFFF"), ((29, 4), (18, 2), (24, 15), violet), ((3, 28), (14, 30), (8, 17), violet), ((29, 28), (18, 30), (24, 17), "#C9BFFF")):
        d.poly([a, b, c], col, round_=1)
    someone(d, 16, 14.6, 1, RED)


def branches_of_the_reactor(new):
    red, gold, arc, pale, hot = "#C42030", "#F0B63C", "#5FD8FF", "#D8F8FF", "#FF7A2A"

    def rocket(d, x, y, s, turn=0):
        t = math.radians(turn)

        def at(u, v):
            return x + s * (u * math.cos(t) - v * math.sin(t)), y + s * (u * math.sin(t) + v * math.cos(t))
        d.poly([at(-2, 5), at(2, 5), at(0, 11)], YELLOW, round_=.7)
        d.poly([at(-4.4, 5.4), at(-2, 0), at(2, 0), at(4.4, 5.4)], gold, round_=.7)
        d.poly([at(-2.2, 5), at(-2.2, -4), at(0, -8.4), at(2.2, -4), at(2.2, 5)], red, round_=1)
    d = new("artillery")
    d.rays(16, 16, 9, 15, 12, 3, hot)
    ring(d, 16, 16, 9.4, gold, 3)
    d.oval(16, 16, 6, 6, arc)
    d.oval(16, 16, 2.8, 2.8, WHITE, outline=0, flat=True)
    d = new("barrage")
    for x, y, turn in ((7, 18, -20), (25, 18, 20), (16, 13, 0)):
        rocket(d, x, y, 1.12, turn)
    d = new("fast_cooling")
    for i in range(3):
        a = math.radians(60 * i + 30)
        ux, uy = math.cos(a), math.sin(a)
        d.path([(16 - 13 * ux, 16 - 13 * uy), (16 + 13 * ux, 16 + 13 * uy)], 2.4, pale, round_=.7)
        for m in (-1, 1):
            for n in (-1, 1):
                b = a + n * .75
                x, y = 16 + m * 8 * ux, 16 + m * 8 * uy
                d.path([(x, y), (x + m * 4.4 * math.cos(b), y + m * 4.4 * math.sin(b))], 2, arc, round_=.6)
    d.oval(16, 16, 4.4, 4.4, arc)
    d.oval(16, 16, 2, 2, WHITE, outline=0, flat=True)
    d = new("piercing_unibeam")
    for y, xs in ((2, (12, 18)), (9, (13, 19)), (20, (13, 19)), (27, (12, 18))):
        d.poly([(xs[0] - 1, y), (xs[1] + 3, y), (xs[1] + 3, y + 5), (xs[0] - 1, y + 5)], ROCK, round_=.9)
    d.path([(5, 16.5), (24, 16.5)], 5.4, arc, round_=1.2)
    d.poly([(23, 9.6), (31, 16.5), (23, 23.4)], arc, round_=1)
    d.path([(5, 16.5), (25, 16.5)], 2, WHITE, flat=True, outline=0)
    d.oval(5.4, 16.5, 4.4, 4.4, gold)
    d.oval(5.4, 16.5, 2.2, 2.2, WHITE, outline=0, flat=True)
    d = new("full_salvo")
    d.rays(16, 18, 5, 15, 9, 2.4, arc, 180, 180)
    for m in (-1, 1):
        rocket(d, 16 + m * 10, 11, .86, m * 28)
        d.path([(16 + m * 4, 24), (16 + m * 13, 26)], 3.4, red, round_=1)
        d.oval(16 + m * 13, 26, 3, 3, pale)
    d.poly([(9, 15), (23, 15), (21.6, 26), (16, 31), (10.4, 26)], red, round_=1.8)
    d.oval(16, 20, 4, 4, arc)
    d.oval(16, 20, 1.9, 1.9, WHITE, outline=0, flat=True)

    def mask(x, y, s, col=red):
        """The face of a suit: its helmet, the plate over it, two lit eyes."""
        d.poly([(x + s * u, y + s * v) for u, v in ((-6, -5), (-3, -8), (3, -8), (6, -5), (6, 3), (3, 8), (-3, 8), (-6, 3))], col, round_=1)
        d.poly([(x + s * u, y + s * v) for u, v in ((-4, -4), (4, -4), (4.2, 2), (2.2, 6.4), (-2.2, 6.4), (-4.2, 2))], gold, round_=.7, outline=.4)
        for m in (-1, 1):
            d.poly([(x + s * m * 1, y - s * .2), (x + s * m * 3.4, y - s * 1), (x + s * m * 3.4, y + s * .6), (x + s * m * 1, y + s * 1)], WHITE, flat=True, outline=0)

    def flame(x, y, s):
        d.poly([(x - 2.6 * s, y), (x + 2.6 * s, y), (x, y + 8 * s)], arc, round_=.7)
        d.poly([(x - 1.2 * s, y), (x + 1.2 * s, y), (x, y + 4.4 * s)], WHITE, flat=True, outline=0)
    d = new("legion_protocol")
    mask(8, 13, .92, "#8E9BA8")
    mask(24, 13, .92, "#8E9BA8")
    mask(16, 18, 1.44)
    d = new("suit_reinforcements")
    for x in (9, 23):
        mask(x, 13, 1.22)
        flame(x, 23.4, .92)
    d = new("guard_plating")
    d.poly([(16, 2), (28, 6), (27, 17), (16, 30), (5, 17), (4, 6)], red, round_=2)
    d.poly([(16, 6), (24.4, 8.8), (23.6, 16), (16, 25.4), (8.4, 16), (7.6, 8.8)], gold, round_=1.2, outline=.5)
    d.poly([(18.6, 7.6), (11, 17), (15.4, 17), (13.4, 24), (21, 14.4), (16.6, 14.4)], arc, round_=.6)
    d = new("twin_suits")
    for x, y in ((9, 8.4), (23, 8.4), (9, 23.4), (23, 23.4)):
        mask(x, y, .88)
    d = new("iron_legion")
    d.rays(16, 16, 9, 15.4, 8, 3, arc)
    for i in range(8):
        a = math.radians(45 * i + 22.5)
        d.oval(16 + 11.4 * math.cos(a), 16 + 11.4 * math.sin(a), 2.8, 2.8, red)
    mask(16, 16, 1.16)


def branches_of_the_panther(new):
    suit, violet, pale, silver, gold, blood = "#5A5484", "#A66BFF", "#E2D0FF", "#C9D2E0", "#F0B63C", "#D8283C"

    def cat(d, x, y, s, colour=suit):
        """The mask, from the front."""
        d.poly([(x + a * s, y + b * s) for a, b in ((-8, -10), (-3.4, -7), (3.4, -7), (8, -10), (8.6, 1), (5, 8), (0, 10.6), (-5, 8), (-8.6, 1))], colour, round_=1.4)
        for k in (-1, 1):
            d.poly([(x + k * a * s, y + b * s) for a, b in ((1.6, 1.6), (6.6, -2.4), (5.6, 2.4))], WHITE, flat=True, outline=.4)

    def claws(d, x, y, s, colour, w=2.6):
        for i in (-1, 0, 1):
            top, low = (x + (i * 6 + 3.6) * s, y - 10 * s), (x + (i * 6 - 3.6) * s, y + 10 * s)
            d.poly([top, (low[0] + (3.6 + w / 2) * s, y), low, (low[0] + (3.6 - w / 2) * s, y)], colour, round_=.7)
    d = new("protector_king")
    d.poly([(5, 10), (2.6, .8), (10, 5.6), (16, 0), (22, 5.6), (29.4, .8), (27, 10)], gold, round_=1)
    cat(d, 16, 20.6, 1.02)
    d = new("royal_guard")
    for x in (7.6, 24.4):
        d.path([(x + (3.6 if x > 16 else -3.6), 3), (x + (3.6 if x > 16 else -3.6), 30)], 1.6, silver, round_=.5)
        someone(d, x, 15.6, 1.05, blood)
    d.poly([(4, 0), (1.6, 5.6), (6.4, 5.6)], silver, round_=.6).poly([(28, 0), (25.6, 5.6), (30.4, 5.6)], silver, round_=.6)
    cat(d, 16, 21, .7)
    d = new("royal_weave")
    for i in range(3):
        for k in range(3):
            x, y = 7.4 + 8.6 * k, 7.4 + 8.6 * i
            d.poly([(x, y - 5), (x + 4.6, y), (x, y + 5), (x - 4.6, y)], violet if (i + k) % 2 == 0 else suit, round_=.9)
    d = new("sheltering_burst")
    ring(d, 16, 16, 13.6, violet, 2.4)
    d.rays(16, 16, 8.6, 12.6, 16, 2, pale)
    for x in (11.4, 20.6):
        someone(d, x, 15.4, .72, gold)
    d = new("panther_hunter")
    cat(d, 16, 13, 1.12)
    for k in (-1, 0, 1):
        d.poly([(16 + k * 6 - 1.6, 24), (16 + k * 6 + 1.6, 24), (16 + k * 6, 31.6)], silver, round_=.6)
    d = new("panther_hunt")
    ring(d, 16, 16, 11, violet, 2.2)
    for a, b in (((16, 0), (16, 8)), ((16, 24), (16, 32)), ((0, 16), (8, 16)), ((24, 16), (32, 16))):
        d.path([a, b], 2.2, violet, round_=.6)
    someone(d, 16, 14.4, .92, blood)
    d = new("deep_claws")
    claws(d, 15, 14, 1.2, silver, 3)
    for x, y, r in ((8, 26.6, 2.6), (17, 28.4, 2), (24.6, 24.4, 2.3)):
        d.oval(x, y, r, r, blood, round_=.7).poly([(x - r * .7, y - r * .5), (x, y - r * 2.4), (x + r * .7, y - r * .5)], blood, flat=True, outline=0)
    d = new("second_leap")
    d.arc(8, 27, 10, 190, 320, 2.4, suit, outline=.5)
    d.arc(20, 17, 9, 190, 300, 2.8, violet, outline=.5)
    d.poly([(29.6, 13), (20.6, 9.6), (28, 3.6)], violet, round_=.8)
    ring(d, 14, 22, 1.6, pale, 1.6, rx=6)


def branches_of_the_spider(new):
    def web(d, cx, cy, r, w=.9, colour=WEB):
        for a in range(0, 360, 45):
            d.path([(cx, cy), (cx + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a)))], w, colour, flat=True, outline=0)
        for k in (.42, .78):
            d.path([(cx + r * k * math.cos(math.radians(a)), cy + r * k * math.sin(math.radians(a))) for a in range(0, 361, 45)], w, colour, flat=True, outline=0)
    foe = "#6FA84E"
    d = new("spider_acrobat")
    for y, x in ((9, 1), (15, 0), (21, 3)):
        d.path([(x, y), (x + 8, y)], 1.7, SPARK, round_=.6)
    spidey(d, (24.6, 8.4), (21, 12.6), (14.6, 17.6), [[(21, 12.6), (28.6, 15.4)], [(21, 12.6), (15, 7.4), (18, 3)]],
           [[(14.6, 17.6), (19, 22.4), (14.6, 28)], [(14.6, 17.6), (9, 21), (4.6, 27)]])
    d = new("swing_kick")
    d.path([(5, 0), (9, 8.6)], 1.3, WEB, flat=True, outline=0)
    spidey(d, (7.4, 13), (10.6, 16), (16, 18.6), [[(10.6, 16), (9.6, 8.6)], [(10.6, 16), (7, 21.4)]],
           [[(16, 18.6), (20, 18), (26, 17)], [(16, 18.6), (17, 24), (12.6, 26.6)]])
    d.rays(28, 16.6, 1.6, 6.4, 10, 1.8, YELLOW, 12)
    d = new("nimble_dodge")
    d.oval(9, 9.6, 3.4, 3.8, "#7E2A3C").limbs((5, "#4A3A6A", [(9, 14.4), (9, 21)]), (3, "#4A3A6A", [(9, 21), (6.6, 29)]), (3, "#4A3A6A", [(9, 21), (11.6, 29)]))
    spidey(d, (23.6, 8.6), (21.6, 13.4), (19.4, 20), [[(21.6, 13.4), (28, 17)], [(21.6, 13.4), (16, 16.6)]],
           [[(19.4, 20), (24, 24), (22.6, 30)], [(19.4, 20), (16, 24.6), (15, 30)]])
    d.path([(0, 13.4), (16, 13.4)], 1.7, YELLOW, flat=True, outline=.4)
    d = new("keen_sense")
    d.mask(20.6, 17.6, 1.02)
    for x, y in ((4, 9), (2, 17), (5, 25)):
        d.path([(x, y), (x + 5, y)], 2, STEEL, round_=.6).poly([(x + 10, y), (x + 5, y - 2.4), (x + 5, y + 2.4)], YELLOW, round_=.6)
    for a in (-120, -90, -60):
        d.wave(20.6 + 11.4 * math.cos(math.radians(a)), 17.6 + 11.4 * math.sin(math.radians(a)), a, 5, WHITE, 1.3)
    d = new("spider_weaver")
    web(d, 16, 16, 15.6, 1)
    d.oval(16, 19, 4.4, 5.4, RED).oval(16, 11.6, 3, 2.8, RED)
    for k in (-1, 1):
        for a, b in (((8, 7), (10.4, 2.4)), ((9.4, 13), (13, 11)), ((9.4, 19), (13, 22)), ((8, 24), (10, 29))):
            d.path([(16 + k * 3, 16), (16 + k * a[0], a[1]), (16 + k * b[0], b[1])], 1.4, RED, round_=.5, outline=.4)
    d = new("web_trap")
    for x in (3, 29):
        d.poly([(x - 3, 0), (x + 3, 0), (x + 3, 32), (x - 3, 32)], ROCK, round_=1.2)
    for a, b in (((6, 4), (26, 8)), ((6, 12), (26, 13)), ((6, 20), (26, 19)), ((6, 28), (26, 25))):
        d.path([a, (16, (a[1] + b[1]) / 2 + 1), b], 1.2, WEB, flat=True, outline=0)
    for x in (11, 16, 21):
        d.path([(x, 5), (x + 1, 12.6), (x - 1, 20), (x, 27)], 1, WEB, flat=True, outline=0)
    someone(d, 16, 14.8, .95, foe)
    d = new("more_webs")
    for x, y, s in ((25.6, 6, .62), (27, 17, .62), (22, 27.2, .5)):
        d.path([(4, 16), (x, y)], 1.3, WEB, flat=True, outline=0)
        someone(d, x, y - 1, s, foe)
    d.path([(0, 16), (5, 16)], 5, RED, round_=1)
    d = new("dragged_along")
    for x, y in ((9, 7.4), (9, 21.6)):
        d.path([(x, y), (19, 15)], 1.3, WEB, flat=True, outline=0)
        someone(d, x - 2, y, .62, "#8A93A2")
    someone(d, 18.4, 14.6, .95, foe)
    d.path([(22, 15.6), (28, 15.6)], 2.6, WEB, round_=.6)
    d.poly([(31.6, 15.6), (25.6, 11.4), (25.6, 19.8)], WEB, round_=.8)


def branches_of_the_ant(new):
    suit, metal, blue, red = "#C4352B", "#C9D2E0", "#4FA8FF", "#FF5A3C"

    def helmet(d, x, y, s):
        d.poly([(x + a * s, y + b * s) for a, b in ((-7, -7), (0, -10), (7, -7), (8, 1), (5, 9), (-5, 9), (-8, 1))], metal, round_=1.4)
        for k in (-1, 1):
            d.oval(x + k * 3.6 * s, y - .6 * s, 2.7 * s, 2.9 * s, suit, round_=.7)
            d.path([(x + k * 3 * s, y - 8 * s), (x + k * 6 * s, y - 13 * s)], 1.3 * s, metal, round_=.5)
        d.path([(x - 2.4 * s, y + 5.4 * s), (x + 2.4 * s, y + 5.4 * s)], 1.8 * s, "#5E6A7A", flat=True, outline=0)

    def arrows(d, colour, out):
        for m in (-1, 1):
            a, b = (9.6, 15) if out else (15, 9.6)
            d.path([(16 + m * a, 16), (16 + m * (a + (b - a) * .5), 16)], 2.4, colour, round_=.6)
            d.poly([(16 + m * b, 16), (16 + m * (a + (b - a) * .3), 11.6), (16 + m * (a + (b - a) * .3), 20.4)], colour, round_=.7)
    d = new("colossus")
    for x, h in ((3.6, 9), (28.4, 12)):
        d.poly([(x - 3.6, 32), (x - 3.6, 32 - h), (x + 3.6, 32 - h), (x + 3.6, 32)], "#7C8799", round_=1)
    d.limbs((5.4, suit, [(13, 21), (11, 30)]), (5.4, suit, [(19, 21), (21, 30)]), (10, suit, [(16, 13), (16, 19)]), (4.4, suit, [(10, 11.4), (5.4, 18)]), (4.4, suit, [(22, 11.4), (26.6, 18)]))
    helmet(d, 16, 6, .52)
    d = new("pym_projection")
    d.poly([(13, 1), (24, 0), (30.4, 7), (28, 16.4), (18, 18.6), (11, 12)], ROCK, round_=2)
    for x, y in ((8, 5), (6, 11), (10, 17.4)):
        d.path([(x, y), (x - 4, y - 3.4)], 1.5, red, flat=True, outline=0)
    d.oval(23.4, 25.6, 5.6, 5.6, red).oval(23.4, 25.6, 3, 3, "#FFD0B8", flat=True, outline=.3)
    someone(d, 9, 25.4, .6, "#6FA84E")
    d = new("heavy_blows")
    d.fist(11, 15.6, .92, suit, "#7A1E1A")
    for x, w in ((21, 5), (25.4, 8), (29.8, 11)):
        d.arc(x - 8, 15.6, 8, -w * 5, w * 5, 2.2, YELLOW, outline=.4)
    d = new("sudden_growth")
    d.rays(16, 16, 9.6, 16, 14, 3, red)
    d.oval(16, 16, 9.6, 9.6, "#7A1E1A")
    helmet(d, 16, 17.6, .72)
    d = new("infinitesimal")
    ring(d, 16, 16, 13.6, blue, 2)
    ring(d, 16, 16, 8.6, blue, 1.6)
    helmet(d, 16, 17, .42)
    d = new("pass_through")
    someone(d, 16, 13.6, 1.35, "#6FA84E")
    d.path([(0, 16), (9, 16)], 2.4, blue, round_=.6).oval(16, 16, 3, 3, "#0E1A2E", flat=True, outline=.5)
    d.path([(21, 16), (25, 16)], 2.4, blue, round_=.6).poly([(31.6, 16), (24.6, 11.4), (24.6, 20.6)], blue, round_=.8)
    d = new("quick_steps")
    helmet(d, 21, 17, .78)
    for y, x in ((10, 3), (16, 0), (22, 3)):
        d.path([(x, y), (x + 9, y)], 2, blue, round_=.6)
    d = new("free_resize")
    d.fist(16, 15, .62, suit, "#7A1E1A")
    arrows(d, blue, True)
    d.poly([(16, .6), (11.6, 6), (20.4, 6)], red, round_=.7)
    d.poly([(16, 31.4), (11.6, 26.4), (20.4, 26.4)], red, round_=.7)


def things():
    """Items drawn here too, on the magenta that is cut out."""
    out, gold = {}, "#E8B040"

    def new(name):
        out[name] = Drawing("#FF00FF")
        return out[name]
    # The housing of the Mark 85: the five sides of its reactor.
    d = new("mark85_housing")
    d.poly([(5, 8), (10, 3), (22, 3), (27, 8), (27, 20), (16, 30), (5, 20)], "#A3101E", round_=1.8)
    for m in (-1, 1):
        d.poly([(16 + m * 11, 8), (16 + m * 6, 3), (16 + m * 6, 8), (16 + m * 8, 11), (16 + m * 8, 18), (16 + m * 11, 20)], gold, round_=.8, outline=.4)
    d.poly([(10, 9), (22, 9), (23, 16), (16, 23.6), (9, 16)], "#3A414C", round_=.8, outline=.5)
    d.poly([(11.6, 10.6), (20.4, 10.6), (21, 15.6), (16, 21), (11, 15.6)], "#5FD8FF", flat=True, outline=0)
    d.poly([(13.6, 12), (18.4, 12), (18.8, 15), (16, 18), (13.2, 15)], "#FFFFFF", flat=True, outline=0)
    # What Loki wrote down: a green book held by horns of gold.
    d = new("loki_grimoire")
    d.poly([(8, 5), (25, 4), (28, 27), (11, 29)], "#E9DDB8", round_=.8)
    d.poly([(4, 5.6), (22, 4), (25.6, 27), (7.6, 29)], "#12613C", round_=1.4)
    d.path([(4.6, 6), (8.2, 28.6)], 2.6, gold, round_=.7)
    for m in (-1, 1):
        d.path([(15.4 + m * 1.6, 18), (15.2 + m * 5.2, 15.6), (14.6 + m * 5.6, 11), (14.4 + m * 3.4, 8)], 1.9, gold, round_=.6, outline=.4)
    d.oval(15.6, 19.6, 2.6, 3, "#2FE08C", round_=.8, outline=.5)
    d.path([(22, 14), (25.8, 13.6)], 2.6, gold, round_=.6)
    # The Icer: a pistol with a cold light in it.
    d = new("icer")
    d.poly([(6, 14), (13, 14), (11.4, 28), (3.4, 28)], "#2B323C", round_=1.2)
    d.poly([(3, 7), (29, 7), (29, 14.4), (3, 14.4)], "#8E9BA8", round_=1.3)
    d.path([(7.6, 10.8), (22, 10.8)], 2.8, "#9FE8FF", flat=True, outline=.4).path([(8.4, 10.4), (21, 10.4)], 1, "#FFFFFF", flat=True, outline=0)
    d.path([(13.4, 16), (17.4, 19.4), (13, 20.4)], 1.6, "#5A6470", round_=.5, outline=.4)
    # The condenser: light between two caps of vibranium.
    d = new("energy_condenser")
    d.path([(10, 22), (22, 10)], 9, "#2FA8D8", round_=2)
    d.path([(11, 21), (21, 11)], 5, "#8FEFFF", flat=True, outline=0).path([(11.6, 20.4), (20.4, 11.6)], 2.2, "#FFFFFF", flat=True, outline=0)
    for x, y in ((8, 24), (24, 8)):
        d.path([(x - 3.4, y - 3.4), (x + 3.4, y + 3.4)], 6.6, "#7C8799", round_=1.3)
        d.path([(x - 3, y - 3), (x + 3, y + 3)], 1.6, "#B9A2FF", flat=True, outline=0)
    for x, y in ((13.4, 12.6), (19.4, 18.6)):
        d.path([(x - 1, y - 1), (x + 1, y + 1)], 1.6, gold, flat=True, outline=.4)
    circuits(new)
    falcon.things(new)
    hawkeye.things(new)
    return {name: d.image() for name, d in out.items()}


def green_magic(new):
    """The path of Loki: green light, edged with gold."""
    green, dark, pale, gold, bronze = "#1FD080", "#0E7A4A", "#D6FFE8", "#F0C24A", "#8A6420"

    def turned(x, y, angle, s, points):
        a = math.radians(angle)
        return [(x + s * (u * math.cos(a) - v * math.sin(a)), y + s * (u * math.sin(a) + v * math.cos(a))) for u, v in points]

    def dagger(d, x, y, angle, s, blade=pale, hilt=gold):
        """Point towards the angle, 0 to the right; the guard at (x, y)."""
        d.poly(turned(x, y, angle, s, ((0, -2), (9, -1.8), (14, 0), (9, 1.8), (0, 2))), blade, round_=.8)
        d.path(turned(x, y, angle, s, ((1, 0), (11, 0))), .7 * s, green, flat=True, outline=0)
        d.path(turned(x, y, angle, s, ((-6, 0), (-1, 0))), 2.2 * s, dark, round_=.7)
        return d.path(turned(x, y, angle, s, ((.4, -3.8), (-.6, 0), (.4, 3.8))), 2 * s, hilt, round_=.7)

    def horns(d, x, y, s, colour):
        for m in (-1, 1):
            d.path([(x + m * 3.6 * s, y), (x + m * 7.6 * s, y - 3.6 * s), (x + m * 8 * s, y - 9 * s), (x + m * 4.6 * s, y - 13 * s)], 2.5 * s, colour, round_=.8)
        return d

    def helmet(d, x, y, s, colour=gold, line=bronze):
        horns(d, x, y - 3 * s, s, colour)
        d.poly([(x + a * s, y + b * s) for a, b in ((-7, -2), (-4, -6), (4, -6), (7, -2), (6.6, 6), (3.6, 10), (2.6, 3), (0, 5.4), (-2.6, 3), (-3.6, 10), (-6.6, 6))], colour, round_=1.2)
        return d.path([(x - 5 * s, y), (x, y - 2.4 * s), (x + 5 * s, y)], .8 * s, line, flat=True, outline=0)

    d = new("green_bolt")
    d.path([(4, 27), (13, 19), (11.6, 16.4), (21, 10)], 6.6, gold, round_=1).path([(4, 27), (13, 19), (11.6, 16.4), (21, 10)], 4, green, round_=1)
    d.rays(23.4, 8.6, 3, 8.4, 10, 2.6, gold, 10).oval(23.4, 8.6, 4.6, 4.6, green, round_=1).oval(23.4, 8.6, 2.2, 2.2, pale, flat=True, outline=0)
    d = new("twin_daggers")
    dagger(dagger(d, 10, 23, -52, 1.25) and d, 22, 23, -128, 1.25)
    d = new("emerald_power")
    d.rays(16, 16, 9, 15.6, 16, 3, gold, 11)
    d.poly([(16, 4.6), (24.6, 11), (24.6, 20), (16, 27.4), (7.4, 20), (7.4, 11)], green, round_=2)
    d.poly([(16, 9), (20.8, 12.8), (20.8, 18.6), (16, 22.6), (11.2, 18.6), (11.2, 12.8)], pale, round_=1, outline=0)
    d.poly([(16, 11.4), (19, 14), (19, 18), (16, 20.6), (13, 18), (13, 14)], green, flat=True, outline=0)
    d = new("walking_double")
    someone(d, 22, 13.6, 1.15, dark)
    for y in (12, 17, 22):
        d.path([(1.6, y), (5.4, y)], 1.4, green, flat=True, outline=0)
    someone(d, 11.4, 15, 1.25, gold)
    d = new("lasting_lies")
    for m in (-1, 1):
        d.poly([(16, 16), (16 + m * 8.6, 6), (16 + m * 8.6, 4), (16, 4)], green if m < 0 else dark, round_=1)
        d.poly([(16, 16), (16 + m * 8.6, 26), (16 + m * 8.6, 28), (16, 28)], green if m < 0 else dark, round_=1)
    d.poly([(9.6, 26.6), (16, 20), (22.4, 26.6)], pale, round_=.8, outline=0).path([(16, 13), (16, 22)], 1.3, pale, flat=True, outline=0)
    for y in (4, 28):
        d.path([(6, y), (26, y)], 3.4, gold, round_=.8)
    d = new("second_self")
    someone(d, 7.4, 15, .95, dark), someone(d, 24.6, 15, .95, dark)
    someone(d, 16, 14.6, 1.3, green)
    horns(d, 16, 6.4, .5, gold)
    d = new("vanish")
    someone(d, 12, 14, 1.5, green)
    d.poly([(14, 0), (32, 0), (32, 32), (17, 32)], "#000000", flat=True, outline=0)
    for x, y, r, c in ((17.6, 5, 1.5, pale), (18, 11, 1.2, green), (18.6, 16.6, 1.7, green), (19.4, 22, 1.5, pale), (19.6, 27.4, 1.7, green), (22.4, 7.6, 1.2, green), (22.8, 13.6, 1.3, pale), (23.6, 19.6, 1.3, green),
                       (24.2, 25, 1.2, green), (26.6, 10.6, 1, green), (27.4, 17, 1, green), (28.4, 23, .9, green)):
        d.poly([(x - r, y - r), (x + r, y - r), (x + r, y + r), (x - r, y + r)], c, flat=True, outline=0)
    d = new("easy_tricks")
    d.path([(5, 27), (19, 13)], 3.6, dark, round_=.8).path([(17, 15), (20, 12)], 3.8, gold, round_=.7)
    d.rays(23, 9, 2.4, 8.6, 8, 2.8, green, 0).oval(23, 9, 3, 3, pale, flat=True, outline=0)
    for x, y in ((8, 9), (26, 22), (15, 4.6)):
        d.star(x, y, 3, gold)

    d = new("trickster")
    d.poly([(3, 7), (16, 4), (29, 7), (27.6, 19), (22, 26.6), (16, 29), (10, 26.6), (4.4, 19)], green, round_=2)
    d.poly([(16, 4), (29, 7), (27.6, 19), (22, 26.6), (16, 29)], gold, round_=2, outline=0)
    for m in (-1, 1):
        d.poly([(16 + m * 3, 14), (16 + m * 9.4, 10.6), (16 + m * 10, 14), (16 + m * 6, 16)], "#0A2A1A", flat=True, outline=0)
    d.path([(9.4, 20), (13, 23.4), (19, 23.4), (24, 18.4)], 1.7, "#0A2A1A", flat=True, outline=0)
    d = new("trade_places")
    someone(d, 7.6, 15.4, .95, gold), someone(d, 24.4, 15.4, .95, green)
    for m, y in ((1, 5), (-1, 28)):
        d.path([(16 - m * 8, y), (16 + m * 5, y)], 2, pale, round_=.5)
        d.poly([(16 + m * 5, y - 3), (16 + m * 10.4, y), (16 + m * 5, y + 3)], pale, round_=.5)
    d = new("dazzling_doubles")
    d.rays(16, 15, 8, 16, 20, 3, gold, 9).rays(16, 15, 6, 12, 16, 3, pale)
    someone(d, 16, 14, 1.3, green)
    d = new("borrowed_face")
    d.path([(18, 20), (18, 28)], 7, dark, round_=1).oval(19, 12.6, 8.6, 10, dark, round_=2)
    d.poly([(4, 7), (11, 5), (18, 7), (18, 16), (15, 23), (11, 26), (7, 23), (4, 16)], "#7FA05A", round_=1.7)
    for x in (8, 14):
        d.oval(x, 13, 2, 1.7, "#141A10", flat=True, outline=0)
    d.path([(8.4, 20), (13.6, 20)], 1.7, "#141A10", flat=True, outline=0)
    d.path([(18, 9), (18, 16), (15.4, 22.6)], 1.2, gold, flat=True, outline=0)

    d = new("conqueror")
    helmet(d, 16, 19.4, 1.12)
    d.oval(16, 14.6, 1.8, 1.8, green, round_=.5, outline=.4)
    d = new("throne_blades")
    d.oval(16, 27, 14, 4, dark, round_=.8).oval(16, 27, 11, 2.7, green, flat=True, outline=0).oval(16, 27, 8.6, 1.8, "#0A2A1A", flat=True, outline=0)
    for x, y, s in ((7, 7, .95), (25, 7, .95), (16, 11, 1.15)):
        dagger(d, x, y, 90, s)
    d = new("sharpened_blades")
    d.poly([(2, 24), (24, 24), (28, 28), (6, 28)], "#8794A6", round_=1)
    dagger(d, 21, 10.4, 138, 1.3)
    for a, b in ((3, 14), (6.6, 10), (11, 26 - 19)):
        d.star(a, b, 2.4, gold)
    d = new("bent_will")
    d.poly([(4, 31), (6, 24), (12, 22), (20, 22), (26, 24), (28, 31)], dark, round_=1.4)
    d.oval(16, 16.6, 7.4, 7.6, dark, round_=2)
    for x in (12.8, 19.2):
        d.oval(x, 17, 2.4, 1.8, pale, flat=True, outline=0).oval(x, 17, 1.2, 1.4, green, flat=True, outline=0)
    d.poly([(7.4, 11.6), (5.6, 3), (11.4, 7), (16, 1), (20.6, 7), (26.4, 3), (24.6, 11.6)], gold, round_=1)
    for x in (11, 16, 21):
        d.oval(x, 9.2, 1.2, 1.2, green, flat=True, outline=0)
    for x in (9, 16, 23):
        d.path([(x - 1.4, 25.4), (x + 1.4, 29.4)], 1.5, gold, flat=True, outline=0)


def circuits(new):
    """Three boards seen flat, all turned the same way: green, dark blue, then the black hexagon of Stark."""
    tin = "#D5DCE6"

    def turned(x, y):
        a = math.radians(-14)
        return 16 + x * math.cos(a) - y * math.sin(a), 16 + x * math.sin(a) + y * math.cos(a)

    def box(d, x, y, rx, ry, colour, **kw):
        return d.poly([turned(x - rx, y - ry), turned(x + rx, y - ry), turned(x + rx, y + ry), turned(x - rx, y + ry)], colour, **kw)

    def track(d, colour, *points, w=1.5):
        return d.path([turned(*p) for p in points], w, colour, flat=True, outline=0)

    def chip(d, x, y, rx, ry, legs):
        """Black, on its tin legs."""
        for at in legs:
            box(d, x, y + at, rx + 2.2, .8, tin, flat=True, outline=0)
        box(d, x, y, rx, ry, "#22262E", round_=.7, outline=.3)
        return box(d, x - rx + 1.7, y - ry + 1.7, .7, .7, "#8A93A1", flat=True, outline=0)

    def board(d, colour, contacts, pins):
        for x in pins:
            box(d, x, 11.6, 1.05, 2.2, contacts, round_=.4, outline=.5)
        return box(d, 0, -1, 13, 11, colour, round_=.9)

    copper = "#E8914A"
    d = board(new("circuit"), "#2F9E4B", copper, (-8, -4, 0, 4, 8))
    for side in (-1, 1):
        track(d, copper, (side * 5, -3.8), (side * 8, -3.8), (side * 10.4, -7.4))
        track(d, copper, (side * 5, 1.8), (side * 8, 1.8), (side * 8, 9))
        d.oval(*turned(side * 10.4, -8), 1.3, 1.3, copper, flat=True, outline=0)
    track(d, copper, (0, 4), (0, 9))
    chip(d, 0, -1, 5, 5, (-2.8, 0, 2.8))

    gold = "#FFCB4D"
    d = board(new("advanced_circuit"), "#27468F", gold, (-9, -6, -3, 0, 3, 6, 9))
    track(d, gold, (-5.6, -4), (-5.6, 9))
    track(d, gold, (-10.8, -9), (-10.8, 9))
    track(d, gold, (-5, -8), (2, -8), (4.6, -4), (4.6, 9))
    chip(d, -5.6, -4.2, 4, 4, (-2, 1.4))
    chip(d, 5.6, 3, 4, 4, (-2, 1.4))
    d.oval(*turned(8.6, -7.6), 2.7, 2.7, "#FF7A10", flat=True, outline=.5).oval(*turned(8.4, -7.9), 1.2, 1.2, "#FFE08A", flat=True, outline=0)

    def six(r, start=0.0):
        return [turned(r * math.cos(math.radians(start + 60 * i)), r * math.sin(math.radians(start + 60 * i))) for i in range(6)]
    d = new("stark_circuit").poly(six(15), "#2A2F39", round_=.9)
    for x, y in six(12.4):
        d.path([(16, 16), (x, y)], 1.5, tin, flat=True, outline=0).oval(x, y, 1.4, 1.4, tin, flat=True, outline=0)
    d.oval(16, 16, 7.7, 7.7, "#9A82E0", flat=True, outline=.6)
    d.oval(16, 16, 6.3, 6.3, "#17303E", flat=True, outline=0)
    d.oval(16, 16, 5.6, 5.6, "#35D3FF", flat=True, outline=0).oval(16, 16, 3.2, 3.2, "#E9FDFF", flat=True, outline=0)
