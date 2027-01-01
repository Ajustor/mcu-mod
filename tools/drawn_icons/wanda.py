"""The icons of Wanda: hands, and threads of red light."""
import math

RED, PALE, DEEP, SKIN, COAT, WHITE, HEAL, STEEL = "#FF2E50", "#FFA9BC", "#A01034", "#E8B692", "#7A1626", "#FFF0F4", "#5FE08A", "#A9B4C2"


def hand(d, x, y, s=1.0, m=1, colour=SKIN):
    """Open, from its back, fingers up and spread; the thumb on the side of m."""
    def at(u, v):
        return x + m * u * s, y + v * s
    for u, v in ((-4.6, -6.4), (-1.7, -8.6), (1.4, -8.4), (4.2, -6)):
        d.path([at(u * .55, 0), at(u, v)], 2.3 * s, colour, round_=.6, outline=.5)
    d.path([at(2.4, 3), at(6.6, -.6)], 2.4 * s, colour, round_=.6, outline=.5)
    d.poly([at(-3.4, -1), at(3.2, -1), at(3, 5), at(-2.8, 5)], colour, round_=.9)
    return d.poly([at(-3.4, 4.6), at(3.6, 4.6), at(4.2, 10), at(-4, 10)], COAT, round_=.9)


def ball(d, x, y, r):
    d.oval(x, y, r, r, DEEP, round_=1.2).oval(x, y, r * .72, r * .72, RED, flat=True, outline=0)
    return d.oval(x, y, r * .34, r * .34, WHITE, flat=True, outline=0)


def swirl(d, x, y, r, start, sweep, w, colour, grow=0.0):
    points = [(x + (r + grow * i / 14) * math.cos(math.radians(start + sweep * i / 14)), y + (r + grow * i / 14) * math.sin(math.radians(start + sweep * i / 14))) for i in range(15)]
    return d.path(points, w, colour, flat=True, outline=.5)


def figure(d, x, y, s=1.0, colour="#8C96A6", lean=0.0):
    d.limbs((2.4 * s, colour, [(x - 1.2 * s, y + 9 * s), (x - 2.4 * s + lean, y + 15 * s)]), (2.4 * s, colour, [(x + 1.2 * s, y + 9 * s), (x + 2.4 * s + lean, y + 15 * s)]),
            (2 * s, colour, [(x - 2 * s, y + 4.4 * s), (x - 5.4 * s, y + 7 * s)]), (2 * s, colour, [(x + 2 * s, y + 4.4 * s), (x + 5.4 * s, y + 7 * s)]))
    d.path([(x, y + 4.4 * s), (x, y + 8.6 * s)], 4.6 * s, colour, round_=.8)
    return d.oval(x, y, 2.6 * s, 2.8 * s, colour, round_=.8)


def crown(d, x, y, s=1.0, colour=RED):
    """Her tiara: two points that rise over the brow, one that comes down between the eyes."""
    d.poly([(x + u * s, y + v * s) for u, v in ((-11, -9), (-6.6, -3), (0, -6), (6.6, -3), (11, -9), (9.6, 5), (5, 3), (0, 9), (-5, 3), (-9.6, 5))], colour, round_=1.1)
    return d.oval(x, y + .6 * s, 1.7 * s, 2.3 * s, PALE, flat=True, outline=.5)


def shield(d, x, y, r):
    d.oval(x, y, r, r, "#3C0A18", flat=True, outline=.4)
    d.arc(x, y, r, 0, 360, 2, RED)
    for a in (20, 140, 260):
        swirl(d, x, y, r * .55, a, 95, 1.3, PALE, r * .35)
    return d


def icons(new):
    d = new("chaos_bolt")
    for i, (w, c) in enumerate(((3, DEEP), (2, RED), (1, PALE))):
        d.path([(3 + i, 29 - i), (9, 21), (11, 24), (19, 13)], w + 1, c, flat=True, outline=.4)
    ball(d, 21.4, 10.6, 7.6)

    d = new("chaos_grasp")
    hand(d, 16, 21, 1.05)
    d.poly([(16, 1.4), (21.6, 4.6), (20, 10), (12.6, 10.4), (10.4, 5)], STEEL, round_=1)
    swirl(d, 16, 6.6, 8.4, 200, 150, 1.5, RED, 1)
    swirl(d, 16, 6.6, 8.4, 20, 150, 1.5, PALE, 1)

    d = new("scarlet_glide")
    figure(d, 16, 5, 1.05, COAT)
    for m in (-1, 1):
        d.oval(16 + m * 7, 13, 2.2, 2.2, RED, flat=True, outline=.4)
        d.path([(16 + m * 7, 14), (16 + m * 9, 20), (16 + m * 7.4, 24), (16 + m * 10.6, 30)], 1.9, RED, flat=True, outline=.4)
        d.path([(16 + m * 8, 15), (16 + m * 12, 20), (16 + m * 12, 25)], 1.3, PALE, flat=True, outline=.4)

    d = new("chaos_shield")
    shield(d, 16, 16, 13.4)
    figure(d, 16, 9, .9, COAT)

    d = new("scarlet_power")
    hand(d, 13, 22, .95)
    ball(d, 12.6, 7.4, 5)
    d.poly([(25, 5), (30, 11.4), (27, 11.4), (27, 19), (23, 19), (23, 11.4), (20, 11.4)], RED, round_=.7)

    d = new("heavy_mind")
    d.poly([(7, 29), (7, 22), (4, 19), (6, 15), (6, 9), (11, 4), (19, 3.4), (25, 8), (26, 15), (23, 21), (23, 29)], SKIN, round_=1.3)
    swirl(d, 16, 12, 1, 0, 620, 1.8, RED, 6.4)

    d = new("chaos_dread")
    for m in (-1, 1):
        d.poly([(16 + m * 2, 15), (16 + m * 13.6, 7.4), (16 + m * 12, 17), (16 + m * 6, 20)], RED, round_=1)
        d.oval(16 + m * 8, 14.6, 1.7, 2.6, WHITE, flat=True, outline=.4)
    d.poly([(5, 23), (27, 23), (24, 30), (20, 26.4), (16, 30.4), (12, 26.4), (8, 30)], DEEP, round_=.9)

    d = new("quiet_mind")
    figure(d, 16, 5, 1, COAT)
    d.path([(8, 27), (12, 22.4), (16, 25), (20, 22.4), (24, 27)], 3.2, COAT, round_=.8)
    d.arc(16, 15, 13.4, 150, 390, 1.6, PALE)
    d.oval(16, 9.6 + 4, 1.9, 1.9, RED, flat=True, outline=.4)

    crown(new("scarlet_witch"), 16, 15, 1.35)

    d = new("hex_storm")
    for r, w, c in ((13.6, 2.4, DEEP), (9.6, 2.2, RED), (5.4, 1.8, PALE)):
        swirl(d, 16, 16, r, 10 + r * 12, 150, w, c, 1.4)
        swirl(d, 16, 16, r, 190 + r * 12, 150, w, c, 1.4)
    ball(d, 16, 16, 3.4)

    d = new("deeper_chaos")
    for i, c in enumerate((PALE, RED, DEEP)):
        d.poly([(5, 4 + i * 8), (16, 10 + i * 8), (27, 4 + i * 8), (27, 9 + i * 8), (16, 15 + i * 8), (5, 9 + i * 8)], c, round_=.8)

    d = new("unbound_chaos")
    for a in range(0, 360, 45):
        r = math.radians(a + 10)
        d.path([(16 + 5 * math.cos(r), 16 + 5 * math.sin(r)), (16 + 10 * math.cos(r + .25), 16 + 10 * math.sin(r + .25)), (16 + 15 * math.cos(r), 16 + 15 * math.sin(r))], 2.2, PALE if a % 90 else RED, flat=True, outline=.5)
    crown(d, 16, 16, .72)

    d = new("scarlet_guardian")
    d.poly([(16, 2), (27, 6), (26, 18), (16, 30), (6, 18), (5, 6)], COAT, round_=1.4)
    crown(d, 16, 14, .78)

    d = new("scarlet_aegis")
    d.arc(16, 24, 14, 180, 360, 2.6, RED)
    d.arc(16, 24, 10.4, 180, 360, 1.3, PALE)
    d.path([(16, 14), (16, 27)], 4, HEAL, round_=.7).path([(9.6, 20.6), (22.4, 20.6)], 4, HEAL, flat=True, outline=0)
    d.path([(2, 28), (30, 28)], 2, RED, flat=True, outline=.4)

    d = new("wide_aegis")
    d.arc(16, 23, 9, 180, 360, 2.4, RED)
    for m in (-1, 1):
        d.path([(16 + m * 4, 17), (16 + m * 12, 17)], 2, PALE, flat=True, outline=.4)
        d.poly([(16 + m * 15.4, 17), (16 + m * 10, 12.6), (16 + m * 10, 21.4)], PALE, round_=.7)
    d.path([(3, 26), (29, 26)], 2, RED, flat=True, outline=.4)

    d = new("shared_shield")
    shield(d, 16, 17, 14)
    figure(d, 12, 9, .8, COAT)
    figure(d, 20.6, 11.6, .7, "#3E6FB0")
