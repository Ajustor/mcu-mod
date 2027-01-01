"""The icons of the path of the star: straight rays of amber light, on indigo."""
import math

AMBER, PALE, VIOLET, DEEP, WHITE, SKIN, SUIT, STEEL, HEAL = "#FFAE42", "#FFF1CC", "#7E63FF", "#B8641A", "#FFFBEE", "#E8B692", "#6A68E0", "#A9B4C2", "#5FE08A"


def rays(d, x, y, r0, r1, n, w=1.6, turn=0.0, colours=(AMBER, PALE)):
    for i in range(n):
        a = math.radians(turn + 360 * i / n)
        d.path([(x + r0 * math.cos(a), y + r0 * math.sin(a)), (x + r1 * math.cos(a), y + r1 * math.sin(a))], w, colours[i % len(colours)], flat=True, outline=.4)
    return d


def spark(d, x, y, r, colour=AMBER, inner=.34, points=4, turn=-90):
    """A star with long points."""
    out = []
    for i in range(points * 2):
        a, k = math.radians(turn + 180 * i / points), r * (inner if i % 2 else 1)
        out.append((x + k * math.cos(a), y + k * math.sin(a)))
    d.poly(out, colour, round_=.5)
    return d.oval(x, y, r * .24, r * .24, WHITE, flat=True, outline=0)


def fist(d, x, y, s=1.0):
    d.poly([(x - 4.6 * s, y - 3.4 * s), (x + 3.6 * s, y - 4 * s), (x + 4.8 * s, y), (x + 3.6 * s, y + 4 * s), (x - 4.6 * s, y + 3.6 * s)], SKIN, round_=1)
    for v in (-1.9, 0, 1.9):
        d.path([(x + .6 * s, y + v * s), (x + 4 * s, y + v * s)], .5 * s, "#A8744E", flat=True, outline=0)
    return d.poly([(x - 11 * s, y - 3.4 * s), (x - 4.4 * s, y - 4 * s), (x - 4.4 * s, y + 4 * s), (x - 11 * s, y + 3.4 * s)], SUIT, round_=.9)


def figure(d, x, y, s=1.0, colour=SUIT):
    d.limbs((2.4 * s, colour, [(x - 1.2 * s, y + 9 * s), (x - 2.4 * s, y + 15 * s)]), (2.4 * s, colour, [(x + 1.2 * s, y + 9 * s), (x + 2.4 * s, y + 15 * s)]),
            (2 * s, colour, [(x - 2 * s, y + 4.4 * s), (x - 5.4 * s, y + 7 * s)]), (2 * s, colour, [(x + 2 * s, y + 4.4 * s), (x + 5.4 * s, y + 7 * s)]))
    d.path([(x, y + 4.4 * s), (x, y + 8.6 * s)], 4.6 * s, colour, round_=.8)
    return d.oval(x, y, 2.6 * s, 2.8 * s, colour, round_=.8)


def flyer(d, x, y, s=1.0, colour=SUIT):
    """Somebody who flies, towards the top right."""
    d.limbs((2.4 * s, colour, [(x - 2 * s, y + 2 * s), (x - 7 * s, y + 7.4 * s)]), (2.4 * s, colour, [(x - 1 * s, y + 3 * s), (x - 4.6 * s, y + 9.4 * s)]),
            (2 * s, colour, [(x + 2 * s, y - 2 * s), (x + 8.4 * s, y - 7.6 * s)]), (2 * s, colour, [(x + 1 * s, y), (x - 1.6 * s, y + 4.4 * s)]))
    d.path([(x - 1.6 * s, y + 1.8 * s), (x + 1.8 * s, y - 1.6 * s)], 4.2 * s, colour, round_=.8)
    return d.oval(x + 3.4 * s, y - 4.6 * s, 2.3 * s, 2.4 * s, SKIN, round_=.7)


def icons(new):
    d = new("photon_blast")
    for w, c in ((7, DEEP), (4.8, AMBER), (2.2, WHITE)):
        d.path([(13, 16), (30, 16)], w, c, flat=True, outline=0)
    rays(d, 15, 16, 4.6, 9, 8, 1.3, 22.5)
    fist(d, 11.4, 16, .95)

    d = new("cosmic_absorb")
    for i in range(8):
        a = math.radians(45 * i + 10)
        c, s = math.cos(a), math.sin(a)
        d.path([(16 + 15 * c, 16 + 15 * s), (16 + 9 * c, 16 + 9 * s)], 1.7, AMBER if i % 2 else VIOLET, flat=True, outline=.4)
        d.poly([(16 + 6 * c, 16 + 6 * s), (16 + 10 * c - 2.2 * s, 16 + 10 * s + 2.2 * c), (16 + 10 * c + 2.2 * s, 16 + 10 * s - 2.2 * c)], AMBER if i % 2 else VIOLET, round_=.5)
    d.oval(16, 16, 5, 5, AMBER, round_=1).oval(16, 16, 2.6, 2.6, WHITE, flat=True, outline=0)

    d = new("cosmic_flight")
    for o, c in ((0, DEEP), (2.6, AMBER), (5, PALE)):
        d.path([(2 + o, 30 - o * .2), (12 + o * .4, 20.6 - o * .2)], 2.3, c, flat=True, outline=.3)
    flyer(d, 17, 14.6, 1.25)
    spark(d, 27, 4.6, 3.6, PALE)

    d = new("light_dash")
    for y, x0, c in ((8, 3, VIOLET), (13, 1, AMBER), (19, 1, AMBER), (24, 3, VIOLET)):
        d.path([(x0, y), (17, y + (16 - y) * .3)], 1.9, c, flat=True, outline=.4)
    d.poly([(30.6, 16), (18.6, 6.4), (21.6, 16), (18.6, 25.6)], AMBER, round_=1)
    d.poly([(28, 16), (21.4, 10.6), (23.4, 16), (21.4, 21.4)], WHITE, flat=True, outline=0)

    spark(rays(new("starlight"), 16, 16, 7, 14.6, 8, 1.5, 22.5, (VIOLET, AMBER)), 16, 16, 12.4)

    d = new("deeper_well")
    for i, c in enumerate((VIOLET, DEEP, AMBER)):
        d.oval(16, 10 + i * 5, 13 - i * 3.4, 5.4 - i * 1.2, c, round_=.8).oval(16, 10 + i * 5, 10.4 - i * 3.2, 3.6 - i * .9, "#140E2A", flat=True, outline=0)
    d.oval(16, 20.4, 2.6, 1.6, WHITE, flat=True, outline=.3)
    d.path([(16, 2), (16, 15)], 1.8, PALE, flat=True, outline=.4).poly([(16, 18.4), (12.6, 13.4), (19.4, 13.4)], PALE, round_=.5)

    d = new("inner_star")
    rays(d, 16, 14, 8, 15.4, 12, 1.5, 15)
    figure(d, 16, 6.6, 1.3, "#6A68E0")
    spark(d, 16, 15, 6.4, PALE)

    d = new("steady_light")
    d.oval(16, 16, 11, 11, DEEP, round_=1).oval(16, 16, 8.4, 8.4, AMBER, flat=True, outline=0).oval(16, 16, 4.4, 4.4, WHITE, flat=True, outline=0)
    for y in (5, 27):
        d.path([(4, y), (28, y)], 2, VIOLET, flat=True, outline=.4)

    d = new("burning_star")
    for i in range(9):
        a = math.radians(40 * i - 90)
        d.path([(16 + 8 * math.cos(a), 16 + 8 * math.sin(a)), (16 + 12 * math.cos(a + .2), 16 + 12 * math.sin(a + .2)), (16 + 15 * math.cos(a - .05), 16 + 15 * math.sin(a - .05))], 2.6, "#FF6A2A" if i % 2 else AMBER, flat=True, outline=.4)
    spark(d, 16, 16, 11.4, PALE, .42, 5)

    d = new("nova")
    rays(d, 16, 16, 9.6, 15.4, 16, 1.5, 0, (AMBER, VIOLET))
    d.arc(16, 16, 9.6, 0, 360, 2, PALE)
    spark(d, 16, 16, 7.4, AMBER)

    d = new("white_heat")
    d.poly([(16, 1.6), (23, 11), (25.6, 19), (21.6, 27.6), (16, 30), (10.4, 27.6), (6.4, 19), (11, 12.6), (12.6, 16)], AMBER, round_=1)
    d.poly([(16, 11), (20.6, 18.6), (19.4, 25.4), (16, 27.4), (12.4, 25.2), (11.6, 19.4)], WHITE, flat=True, outline=.4)

    d = new("long_burn")
    d.arc(16, 16, 12.6, -90, 200, 2.6, AMBER)
    d.poly([(4.2, 17.6), (1.2, 10.4), (8.6, 11.8)], AMBER, round_=.5)
    spark(d, 16, 16, 7.8, PALE)

    d = new("star_of_dawn")
    d.arc(16, 24, 9, 180, 360, 2.6, AMBER)
    d.path([(1.6, 25), (30.4, 25)], 2, VIOLET, flat=True, outline=.4)
    spark(d, 16, 11, 9.4, PALE)

    d = new("daybreak")
    for i in range(7):
        a = math.radians(180 + 30 * i)
        d.path([(16 + 11 * math.cos(a), 24 + 11 * math.sin(a)), (16 + 15.4 * math.cos(a), 24 + 15.4 * math.sin(a))], 1.8, PALE if i % 2 else AMBER, flat=True, outline=.4)
    d.poly([(16 + 9 * math.cos(math.radians(a)), 24 + 9 * math.sin(math.radians(a))) for a in range(180, 361, 15)], AMBER, round_=1)
    d.path([(16, 15.6), (16, 23.6)], 2.8, HEAL, round_=.5).path([(12, 19.6), (20, 19.6)], 2.8, HEAL, flat=True, outline=0)
    d.path([(1.6, 26.4), (30.4, 26.4)], 2, VIOLET, flat=True, outline=.4)

    d = new("far_light")
    spark(d, 16, 16, 7, PALE)
    for m in (-1, 1):
        d.path([(16 + m * 6, 16), (16 + m * 11, 16)], 2, AMBER, flat=True, outline=.4)
        d.poly([(16 + m * 15.4, 16), (16 + m * 10.2, 11.4), (16 + m * 10.2, 20.6)], AMBER, round_=.7)

    d = new("given_light")
    figure(d, 8, 9.6, .95)
    figure(d, 24, 9.6, .95, "#2E7A86")
    d.path([(10, 20), (16, 17), (22, 20)], 1.4, AMBER, flat=True, outline=.3)
    spark(d, 16, 10.6, 6.4, AMBER)
