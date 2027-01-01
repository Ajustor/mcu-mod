"""The icons of Hawkeye: dark shafts, purple feathers, and a head of its own for each arrow."""
import math

SHAFT, DARK, STEEL, PURPLE, PALE = "#6A7080", "#2E2E3A", "#CBD3DF", "#9B55E0", "#C79BFF"
FIRE, SPARK, NET, ROPE, WOOD = "#FFA23C", "#7FE6FF", "#E8ECF2", "#E0C48A", "#3B3846"
PARASITE = "#7CFF6B"


def placed(x, y, angle, s, points):
    """u towards the point of the arrow, v across."""
    a = math.radians(angle)
    return [(x + s * (u * math.cos(a) - v * math.sin(a)), y + s * (u * math.sin(a) + v * math.cos(a))) for u, v in points]


def shaft(d, x, y, angle, s=1.0, long=12):
    d.path(placed(x, y, angle, s, [(-long, 0), (long - 3, 0)]), 2.1 * s, SHAFT, round_=.6)
    for m in (-1, 1):
        d.poly(placed(x, y, angle, s, [(-long - 1, m * .6), (-long - 2.6, m * 4), (-long + 3.4, m * 4), (-long + 6, m * .6)]), PURPLE if m < 0 else PALE, round_=.6)
    return d


def head(d, kind, x, y, angle, s=1.0, long=12):
    """What is at the end of the shaft."""
    def at(points):
        return placed(x, y, angle, s, points)
    if kind == "plain":
        return d.poly(at([(long + 3.4, 0), (long - 4, -3.8), (long - 2.4, 0), (long - 4, 3.8)]), STEEL, round_=.7)
    if kind == "explosive":
        d.path(at([(long - 4.6, 0), (long - .6, 0)]), 6.6 * s, "#D8402C", round_=1)
        d.path(at([(long - 2.6, -3), (long - 2.6, 3)]), 1.7 * s, "#FFE08A", flat=True, outline=0)
        return d.poly(at([(long + 4.4, 0), (long + .6, -2.6), (long + .6, 2.6)]), STEEL, round_=.5)
    if kind == "shock":
        for v in (-2.7, 2.7):
            d.path(at([(long - 5, v * .5), (long - 2, v), (long + 2.8, v)]), 1.6 * s, STEEL, round_=.5)
        c = at([(long + .4, 0)])[0]
        return d.oval(*c, 2.7 * s, 2.7 * s, SPARK, flat=True, outline=.5).oval(*c, 1.2 * s, 1.2 * s, "#FFFFFF", flat=True, outline=0)
    if kind == "net":
        c = at([(long - .6, 0)])[0]
        d.oval(*c, 4.4 * s, 4.4 * s, NET, round_=1)
        for v in (-1.5, 1.5):
            d.path(at([(long - 4.2, v), (long + 3, v)]), .8 * s, "#7C8698", flat=True, outline=0).path(at([(long - .6 + v, -3.8), (long - .6 + v, 3.8)]), .8 * s, "#7C8698", flat=True, outline=0)
        return d
    if kind == "parasite":                                                          # a seed of light, held by three claws
        for v in (-3.4, 0, 3.4):
            d.path(at([(long - 4.6, v * .4), (long - 1, v), (long + 3.4, v * .5)]), 1.4 * s, STEEL, round_=.5)
        c = at([(long - .2, 0)])[0]
        return d.oval(*c, 2.5 * s, 2.5 * s, PARASITE, flat=True, outline=.5).oval(*c, 1.1 * s, 1.1 * s, "#FFFFFF", flat=True, outline=0)
    for m in (-1, 1):                                                               # the hooks of a grapple
        d.path(at([(long - 1, 0), (long + 2.4, m * 2), (long + .6, m * 4.8), (long - 3, m * 5)]), 1.9 * s, STEEL, round_=.6)
    return d.oval(*at([(long - .4, 0)])[0], 1.9 * s, 1.9 * s, PURPLE, flat=True, outline=.4)


def arrow(d, kind, x, y, angle, s=1.0, long=12):
    return head(shaft(d, x, y, angle, s, long), kind, x, y, angle, s, long)


def icons(new):
    d = new("hawk_arrow")
    d.arc(21.5, 10.5, 7.4, 0, 360, 1.5, PALE)
    for a in range(0, 360, 90):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        d.path([(21.5 + c * 5.6, 10.5 + s * 5.6), (21.5 + c * 10, 10.5 + s * 10)], 1.5, PALE, flat=True, outline=0)
    arrow(d, "plain", 11.6, 20.4, -45, 1.0)

    d = new("explosive_arrow")
    d.rays(23, 9, 2, 10, 10, 2.6, FIRE)
    arrow(d, "explosive", 13.4, 18.6, -45)

    d = new("shock_arrow")
    arrow(d, "shock", 13.4, 18.6, -45)
    for p in (((24, 3), (28, 6), (25.4, 8), (30, 11)), ((14, 5), (17.4, 7.4), (15.6, 10), (19, 11))):
        d.path(p, 1.5, SPARK, flat=True, outline=0)

    d = new("net_arrow")
    for r in (7, 11.6):
        d.arc(22.6, 9.4, r, 0, 360, 1, NET)
    for a in range(0, 180, 45):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        d.path([(22.6 - c * 11.6, 9.4 - s * 11.6), (22.6 + c * 11.6, 9.4 + s * 11.6)], 1, NET, flat=True, outline=0)
    arrow(d, "net", 12.8, 19.2, -45)

    d = new("grapple_arrow")
    d.path([(4.4, 27.6), (10, 29.4), (16, 26), (21, 28.6), (27, 25.4), (29, 27)], 1.7, ROPE, round_=.5)
    arrow(d, "grapple", 14, 17, -45)

    d = new("parasite_arrow")
    for r in (7, 10.4):
        d.arc(22.6, 9.4, r, 20, 340, 1.1, PARASITE)
    arrow(d, "parasite", 12.8, 19.2, -45)

    d = new("arrow_switch")
    for kind, y in (("explosive", 7), ("shock", 16), ("net", 25)):
        arrow(d, kind, 12.6, y, 0, .82, 10)
    d.path([(28, 9), (28, 21)], 2, PALE, flat=True, outline=0).poly([(28, 27), (24.4, 20.6), (31.6, 20.6)], PALE, round_=.6)

    d = new("arrow_volley")
    for a in (-72, -45, -18):
        arrow(d, "plain", 5 + 13 * math.cos(math.radians(a)), 27 + 13 * math.sin(math.radians(a)), a, .9, 12)


def things(new):
    # Drawn like the game's own, for its way of holding it: the string towards the lower right.
    d = new("hawkeye_bow")
    d.path([(4.6, 28.2), (28.2, 4.6)], .9, "#D8DCE6", flat=True, outline=.3)
    d.path([(4.6, 28.2), (3.4, 22), (5.6, 15), (9.6, 9.6), (15, 5.6), (22, 3.4), (28.2, 4.6)], 3.3, WOOD, round_=1)
    d.path([(4.6, 21.4), (6.8, 15.4)], 1.2, PURPLE, flat=True, outline=0).path([(21.4, 4.6), (15.4, 6.8)], 1.2, PURPLE, flat=True, outline=0)
    d.path([(7.2, 12.8), (12.8, 7.2)], 4.9, "#55516A", round_=1)
    d.path([(8.2, 12.6), (12.6, 8.2)], 1.3, PALE, flat=True, outline=0)
    for p in ((4.6, 28.2), (28.2, 4.6)):
        d.oval(*p, 1.9, 1.9, STEEL, round_=.5)

    d = new("hawkeye_quiver")
    for i, u in enumerate((-4, 0, 4)):
        x, y = 20 + u * .8, 8.6 + u * .55
        d.path([(x - 3, y + 6), (x + 2, y - 4)], 1.7, SHAFT, round_=.5)
        d.poly([(x - .6, y - .4), (x + 1.2, y - 6.4), (x + 5, y - 5), (x + 2.8, y + 1)], PURPLE if i % 2 else PALE, round_=.6)
    d.poly([(13.4, 8.4), (25.4, 14.6), (17.4, 29), (12, 30), (7.4, 27.4), (7, 22.4)], DARK, round_=1.4)
    d.path([(13.4, 8.6), (25.2, 14.8)], 2.8, STEEL, round_=.7)
    d.path([(18.4, 14.6), (12, 26.4)], 2.4, PURPLE, flat=True, outline=.3)

    for name in ("explosive", "shock", "net", "grapple", "parasite"):
        arrow(new(f"{name}_arrow"), name, 14.6, 17.4, -45, 1.02)

    d = new("parasite_core")
    for a in range(0, 360, 60):
        c, t = math.cos(math.radians(a)), math.sin(math.radians(a))
        d.path([(16 + c * 6, 16 + t * 6), (16 + c * 10.4 - t * 2.4, 16 + t * 10.4 + c * 2.4), (16 + c * 13, 16 + t * 13)], 2, STEEL, round_=.6)
    d.oval(16, 16, 7, 7, "#16331A", round_=1).oval(16, 16, 4, 4, PARASITE, flat=True, outline=0).oval(16, 16, 1.6, 1.6, "#FFFFFF", flat=True, outline=0)
