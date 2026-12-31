"""The icons of the Falcon: grey wings with red tips, engines with a blue light, and a red drone."""
import math

GREY, DARK, STEEL, RED, LIGHT, HOT, HEAL = "#8A93A0", "#3A404A", "#C2CAD4", "#D8343C", "#7FE6FF", "#FFB04A", "#5FE08A"


def turned(x, y, angle, s, points):
    a = math.radians(angle)
    return [(x + s * (u * math.cos(a) - v * math.sin(a)), y + s * (u * math.sin(a) + v * math.cos(a))) for u, v in points]


def wing(d, x, y, m, s=1.0, angle=0.0, tip=RED):
    """One wing from its joint, to the right for m = 1; its blades hang."""
    def at(points):
        return turned(x, y, angle * m, s, [(u * m, v) for u, v in points])
    for i, (u, long) in enumerate(((2.4, 8), (5.2, 8.6), (8, 8.2), (10.6, 6.6), (13, 4.4))):
        d.poly(at(((u - 1.6, 0), (u + 1.4, -.6), (u + 2.2, long), (u + .1, long + .8))), GREY if i % 2 else "#A3ACB8", round_=.6, outline=.5)
        d.poly(at(((u + .02, long - 1.8), (u + 2, long - 2.2), (u + 2.2, long), (u + .1, long + .8))), tip, flat=True, outline=0)
    d.path(at(((0, .6), (7, -1.8), (14.4, -.6))), 2.6 * s, STEEL, round_=.7)
    return d


def drone(d, x, y, s=1.0, angle=0.0):
    """From above, its nose up."""
    for m in (-1, 1):
        d.poly(turned(x, y, angle, s, ((m * 1, -2), (m * 9, 3.4), (m * 9, 6), (m * 1, 3.4))), RED, round_=.8)
        d.poly(turned(x, y, angle, s, ((m * 7.2, 2.4), (m * 9, 3.4), (m * 9, 6), (m * 7.2, 5.3))), GREY, flat=True, outline=0)
    d.poly(turned(x, y, angle, s, ((0, -8), (2.1, -4), (1.8, 6), (-1.8, 6), (-2.1, -4))), GREY, round_=1)
    a = turned(x, y, angle, s, ((0, -4.6), (0, 6.6)))
    d.oval(*a[0], 1.3 * s, 1.3 * s, LIGHT, flat=True, outline=.4)
    return d.oval(*a[1], 1.5 * s, 1.5 * s, LIGHT, flat=True, outline=.4)


def pistol(d, x, y, m=1, s=1.0):
    d.poly([(x + m * u * s, y + v * s) for u, v in ((-6, -2.4), (7, -2.4), (7, 1.6), (-1, 1.6), (-2, 8), (-6, 8), (-5, 1.6))], DARK, round_=.8)
    d.poly([(x + m * u * s, y + v * s) for u, v in ((1, 1.6), (3.6, 1.6), (3.4, 6.4), (1.2, 6.4))], GREY, round_=.5, outline=.5)
    return d.path([(x - m * 4 * s, y - 1 * s), (x + m * 5 * s, y - 1 * s)], 1 * s, STEEL, flat=True, outline=0)


def body(d, x, y, s=1.0):
    d.limbs((2.6 * s, "#39424E", [(x - 1.5 * s, y + 8 * s), (x - 1.7 * s, y + 14 * s)]), (2.6 * s, "#39424E", [(x + 1.5 * s, y + 8 * s), (x + 1.7 * s, y + 14 * s)]))
    d.path([(x, y + 4 * s), (x, y + 8 * s)], 5.2 * s, RED, round_=.9)
    d.oval(x, y, 2.6 * s, 2.9 * s, "#8A5A3C", round_=.8)
    return d.path([(x - 2 * s, y - .3 * s), (x + 2 * s, y - .3 * s)], 1.5 * s, HOT, flat=True, outline=.3)


def icons(new):
    d = new("falcon_guns")
    pistol(d, 11, 9, 1, 1.05)
    pistol(d, 14, 21, 1, 1.05)
    for y in (7.4, 19.4):
        d.rays(24, y, 1, 5.6, 8, 1.4, HOT).oval(24, y, 2, 2, "#FFF0C8", flat=True, outline=0)

    d = new("falcon_might")
    pistol(d, 14, 11, 1, 1.4)
    d.poly([(16, 17), (22, 23.4), (18.4, 23.4), (18.4, 30), (13.6, 30), (13.6, 23.4), (10, 23.4)], RED, round_=.8)

    d = new("falcon_flight")
    for m in (-1, 1):
        wing(d, 16 + m * 1.6, 12, m, .98, -10)
    body(d, 16, 8.6, 1.0)

    d = new("falcon_engines")
    for m in (-1, 1):
        d.poly([(16 + m * 2, 5), (16 + m * 9.6, 5), (16 + m * 10.6, 14), (16 + m * 9, 18), (16 + m * 2.6, 18), (16 + m * 1.2, 14)], GREY, round_=1.2)
        d.path([(16 + m * 1.8, 12), (16 + m * 10, 12)], 1.5, RED, flat=True, outline=0)
        d.poly([(16 + m * 3, 18.6), (16 + m * 8.8, 18.6), (16 + m * 6, 30.6)], LIGHT, flat=True, outline=.4).poly([(16 + m * 4.6, 18.6), (16 + m * 7.4, 18.6), (16 + m * 6, 25.4)], "#FFFFFF", flat=True, outline=0)

    drone(new("redwing"), 16, 16, 1.55, 28)

    d = new("redwing_eyes")
    d.poly([(1.4, 16), (9, 8), (16, 6), (23, 8), (30.6, 16), (23, 24), (16, 26), (9, 24)], STEEL, round_=1)
    d.oval(16, 16, 7.6, 7.6, RED, round_=1).oval(16, 16, 4, 4, DARK, flat=True, outline=0).oval(14.4, 14.4, 1.4, 1.4, "#FFFFFF", flat=True, outline=0)

    d = new("wing_shield")
    for m in (1, -1):
        d.poly([(16 - m * 1, 3), (16 + m * 11, 6), (16 + m * 12, 17), (16 + m * 6, 26), (16 - m * 2, 29)], GREY, round_=1.4)
        for i in range(4):
            d.path([(16 + m * (2 + i * 2.7), 7), (16 + m * (.6 + i * 2.2), 26 - i * 2.4)], .8, DARK, flat=True, outline=0)
        d.path([(16 - m * 1, 4), (16 + m * 11, 7)], 2.4, STEEL, round_=.6)
    d.star(24, 10, 5.4, HOT)

    d = new("falcon_winger")
    d.path([(5, 28), (5, 13), (9, 6.4), (16, 4.6), (23, 6.4), (27, 13), (27, 18)], 3.2, LIGHT, round_=.8)
    d.poly([(27, 27), (21, 18), (32, 18)], LIGHT, round_=.8)
    for m in (-1, 1):
        wing(d, 16 + m * .8, 15, m, .6, -6)

    d = new("wing_ram")
    for m in (-1, 1):
        d.poly([(16 + m * 1, 9), (16 + m * 12, 1), (16 + m * 7, 14), (16 + m * 2, 19)], GREY, round_=.9)
        d.poly([(16 + m * 12, 1), (16 + m * 9.6, 7), (16 + m * 8, 4)], RED, flat=True, outline=0)
    d.poly([(13, 7), (19, 7), (16, 24)], RED, round_=1)
    d.rays(16, 26, 2, 7, 9, 1.6, HOT).oval(16, 26, 2.6, 2.6, "#FFF0C8", flat=True, outline=0)

    d = new("hard_wings")
    wing(d, 3, 11, 1, 1.75, 4, LIGHT)

    d = new("wing_catch")
    for m in (-1, 1):
        wing(d, 16 + m * 1.4, 7, m, .95, -14)
    d.path([(16, 5), (16, 14)], 5, RED, round_=.9)
    d.path([(13, 13), (13, 18)], 2, "#8A5A3C", round_=.6).path([(19, 13), (19, 18)], 2, "#8A5A3C", round_=.6)
    d.oval(16, 20.4, 2.6, 2.8, "#D8A27C", round_=.8).path([(16, 24), (16, 28)], 5, "#3E6FB0", round_=.9)

    d = new("drone_pilot")
    drone(d, 12.4, 12.4, 1.2, 0)
    d.path([(24, 18), (24, 30)], 4.4, HEAL, round_=.7).path([(18, 24), (30, 24)], 4.4, HEAL, flat=True, outline=0)

    d = new("redwing_jam")
    drone(d, 16, 13, .95, 0)
    for r, w in ((10, 1.7), (14, 1.5)):
        d.arc(16, 14, r, 35, 145, w, LIGHT)
        d.arc(16, 14, r, 215, 325, w, LIGHT)

    d = new("wide_jam")
    for r in (5, 9.4, 13.8):
        d.arc(16, 22, r, 205, 335, 2.2, LIGHT)
    drone(d, 16, 24, .7, 0)

    d = new("second_redwing")
    drone(d, 21.4, 11, 1.02, 24)
    drone(d, 10.6, 20.6, 1.02, 24)


def things(new):
    d = new("falcon_wings")
    for m in (-1, 1):
        wing(d, 16 + m * 1.8, 11, m, .96, -8)
    d.poly([(12, 6), (20, 6), (20.8, 22), (18.6, 25), (13.4, 25), (11.2, 22)], DARK, round_=1.2)
    for m in (-1, 1):
        d.oval(16 + m * 2, 23.4, 1.5, 1.5, LIGHT, flat=True, outline=.4)
    d.path([(16, 9), (16, 18)], 2, RED, flat=True, outline=.3)

    d = new("falcon_plans")
    d.poly([(4, 6), (27, 4), (29, 25), (6, 28)], "#2A5C9A", round_=1)
    d.path([(4.4, 6.4), (6.4, 27.4)], 3, "#7FA8D8", round_=.8)
    for m in (-1, 1):
        d.path([(17 + m * 1, 12), (17 + m * 5, 10), (17 + m * 9, 11.4), (17 + m * 8.6, 17), (17 + m * 5, 18.6), (17 + m * 1, 19)], 1, "#E8F2FF", flat=True, outline=0)
        d.path([(17 + m * 5, 10), (17 + m * 5, 18.6)], .8, "#E8F2FF", flat=True, outline=0)
    d.path([(17, 10), (17, 22)], 1.6, "#FFFFFF", flat=True, outline=0)
