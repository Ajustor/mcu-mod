"""The icons of Doctor Octopus: arms of steel links and brass rings, claws of three fingers around a light."""
import math

STEEL, DARK, BRASS, GLOW, ANGRY = "#B4BEC9", "#4A525E", "#E0A33A", "#FFB04A", "#FF4A2A"
ROCK, WOOD, FOE, CURRENT, HEAL = "#8C8478", "#A8683A", "#6FA05A", "#7FE6FF", "#FF5F6E"


def curve(a, b, c, n=14):
    """From a to c, drawn towards b."""
    return [((1 - t) ** 2 * a[0] + 2 * t * (1 - t) * b[0] + t * t * c[0], (1 - t) ** 2 * a[1] + 2 * t * (1 - t) * b[1] + t * t * c[1]) for t in (i / n for i in range(n + 1))]


def arm(d, points, w=3.4, rings=(.5,)):
    """Links along a line, and rings of brass on it."""
    d.path(points, w, STEEL, round_=.8)
    n = len(points) - 1
    for i in range(1, n):
        (x0, y0), (x1, y1) = points[i - 1], points[i + 1]
        k = math.hypot(x1 - x0, y1 - y0) or 1
        nx, ny, (x, y) = -(y1 - y0) / k * w * .5, (x1 - x0) / k * w * .5, points[i]
        ring = any(abs(i - r * n) < .5 for r in rings)
        d.path([(x - nx, y - ny), (x + nx, y + ny)], 1.5 if ring else .6, BRASS if ring else DARK, flat=not ring, outline=.35 if ring else 0, round_=.4)


def claw(d, x, y, angle, s=1.0, light=GLOW, spread=1.0):
    """Its palm at (x, y), its fingers that way, in degrees (0 is to the right, 90 down)."""
    a = math.radians(angle)

    def at(u, v):
        return x + s * (u * math.cos(a) - v * math.sin(a)), y + s * (u * math.sin(a) + v * math.cos(a))
    for v in (-1, 1):
        d.path([at(1, v * 3), at(5, v * (3 + 2.4 * spread)), at(9.6, v * (1.2 + 1.8 * spread))], 2.5 * s, STEEL, round_=.7, outline=.6)
        d.path([at(4, v * (2.6 + 2 * spread)), at(5.4, v * (3 + 2.3 * spread))], 2.7 * s, DARK, round_=.5, outline=0)
    d.path([at(2, 0), at(8, 0)], 2.2 * s, STEEL, round_=.7, outline=.5)
    d.path([at(-1.6, -3.4), at(-1.6, 3.4)], 2.4 * s, BRASS, round_=.7)
    d.oval(*at(1, 0), 3.6 * s, 3.6 * s, DARK, round_=.8)
    d.oval(*at(1.4, 0), 2.2 * s, 2.2 * s, light, flat=True, outline=0)
    return d.oval(*at(1, -.4), 1 * s, 1 * s, "#FFF0C8", flat=True, outline=0)


def someone(d, x, y, s, coat="#5B6B4A", skin="#D8A27C"):
    d.limbs((2.6 * s, "#39424E", [(x - 1.6 * s, y + 8 * s), (x - 1.8 * s, y + 14 * s)]), (2.6 * s, "#39424E", [(x + 1.6 * s, y + 8 * s), (x + 1.8 * s, y + 14 * s)]))
    d.limbs((2.2 * s, coat, [(x - 2.6 * s, y + 3.6 * s), (x - 4.4 * s, y + 8 * s)]), (2.2 * s, coat, [(x + 2.6 * s, y + 3.6 * s), (x + 4.4 * s, y + 8 * s)]))
    d.path([(x, y + 4 * s), (x, y + 8 * s)], 5.4 * s, coat, round_=.9)
    return d.oval(x, y, 2.7 * s, 3 * s, skin, round_=.8)


def arms(new):
    d = new("claw_strike")
    for x, y in ((10, 6), (8, 10.4), (10, 25)):
        d.path([(x, y), (x + 7, y)], 1, ANGRY, flat=True, outline=0)
    arm(d, curve((3, 29), (4, 14), (16, 15)), 4.2, (.55,))
    claw(d, 18, 15, -8, 1.34, ANGRY, .8)

    d = new("claw_grab")
    arm(d, curve((16, 1), (16, 4), (16, 8), 6), 4, (.6,))
    claw(d, 16, 10, 90, 1.5, GLOW, 1.1)
    d.oval(16, 22.6, 4.4, 4.4, FOE, round_=1.2)
    for x in (14.3, 17.7):
        d.oval(x, 22, .9, 1.1, "#1E2A18", flat=True, outline=0)
    d.path([(14.2, 25), (17.8, 25)], .8, "#1E2A18", flat=True, outline=0)

    d = new("arms_lift")
    for m in (-1, 1):
        arm(d, curve((16 + m * 2, 12), (16 + m * 13, 6), (16 + m * 11.4, 28)), 2.8, (.35, .75))
        d.path([(16 + m * 8.6, 29.4), (16 + m * 14.2, 29.4)], 2.4, DARK, round_=.6)
    someone(d, 16, 7, .92)
    d.poly([(16, 21.6), (20.4, 26.4), (17.6, 26.4), (17.6, 31), (14.4, 31), (14.4, 26.4), (11.6, 26.4)], CURRENT, round_=.7)

    d = new("arms_stow")
    for m in (-1, 1):
        arm(d, curve((16 + m * 5, 21), (16 + m * 13, 20), (16 + m * 11.4, 11)), 3, (.4,))
        claw(d, 16 + m * 11.2, 9.6, 90 - m * 180, .8, GLOW, .1)
    d.poly([(10.4, 13), (21.6, 13), (21.6, 30), (10.4, 30)], DARK, round_=1.6)
    for y in (17.6, 25.4):
        d.oval(16, y, 3.4, 3.4, BRASS, round_=.8)
        d.oval(16, y, 1.9, 1.9, "#1C222A", flat=True, outline=0)
    d.poly([(16, 11.6), (11.6, 6.8), (14.4, 6.8), (14.4, 2), (17.6, 2), (17.6, 6.8), (20.4, 6.8)], CURRENT, round_=.7)

    d = new("long_arms")
    for m in (-1, 1):
        arm(d, [(16 + m * (2.4 + 9 * t), 6 + 23 * t) for t in (k / 12 for k in range(13))], 3, (.2, .55, .9))
        d.path([(16 + m * 8.8, 29.6), (16 + m * 14.4, 29.6)], 2.6, DARK, round_=.6)
    d.path([(12.6, 5.6), (19.4, 5.6)], 5, BRASS, round_=1)
    for y in (25, 18.6, 12.2):
        d.poly([(16, y - 3.4), (20, y + .6), (20, y + 3), (16, y - .8), (12, y + 3), (12, y + .6)], CURRENT, round_=.5, outline=.5)

    d = new("claw_ward")
    arm(d, curve((2, 30), (3, 15), (12, 14)), 3.8, (.5,))
    claw(d, 13.6, 14, 0, 1.2, GLOW, .7)
    d.path([(31, 14), (24, 14)], 1.5, WOOD, round_=.5, outline=.5)
    d.poly([(25.6, 11.4), (21, 14), (25.6, 16.6)], STEEL, round_=.6)
    for a in (-60, -30, 30, 60):
        d.rays(22, 14, 3.4, 8, 1, 2, "#FFFFFF", a)

    d = new("arms_guard")
    for m in (1, -1):
        arm(d, curve((16 - m * 13, 30), (16 - m * 11, 17), (16 + m * 3, 13)), 4, (.45, .8))
        claw(d, 16 + m * 4.4, 12, -62 if m > 0 else 242, 1.02, GLOW, .8)

    d = new("claw_dig")
    d.poly([(9, 32), (9, 17), (19, 12), (32, 15), (32, 32)], ROCK, round_=1.6)
    d.path([(19, 14), (21, 20), (18, 24), (21, 31)], 1.1, "#2C2822", flat=True, outline=0).path([(21, 20), (28, 21)], 1, "#2C2822", flat=True, outline=0)
    for x, y in ((25, 18), (14, 25), (27, 27)):
        d.oval(x, y, 1.5, 1.3, CURRENT, round_=.5, outline=.4)
    arm(d, curve((1, 27), (0, 6), (10, 6)), 3.6, (.5,))
    claw(d, 11.6, 6.8, 42, 1.12, ANGRY, .4)
    for x, y, r in ((23, 8, 1.3), (28, 10, 1), (26, 4, .9)):
        d.oval(x, y, r, r, ROCK, round_=.5, outline=.4)

    d = new("octopus_might")
    d.rays(16, 14, 9, 17, 16, 3.4, ANGRY, 11)
    arm(d, [(16, 31), (16, 27.6), (16, 24), (16, 21)], 5, (.5,))
    claw(d, 16, 18.6, -90, 1.62, ANGRY, 1.05)

    d = new("octopus_battery")
    d.path([(16, 3), (16, 5)], 6, BRASS, round_=.8)
    d.poly([(7, 6), (25, 6), (25, 30), (7, 30)], DARK, round_=1.4)
    for i, y in enumerate((25.6, 20.2, 14.8, 9.4)):
        d.path([(10.6, y), (21.4, y)], 3.6, "#8FE36A" if i < 3 else "#59636F", round_=.6, outline=.3)
    d.poly([(18.4, 6.6), (11.4, 18.6), (15.8, 18.6), (13.6, 29), (22, 15.4), (17.2, 15.4)], "#FFE066", round_=.6)

    d = new("octopus_engineer")
    for i in range(8):
        a = math.radians(45 * i + 22.5)
        d.path([(18 + 8 * math.cos(a), 18 + 8 * math.sin(a)), (18 + 11 * math.cos(a), 18 + 11 * math.sin(a))], 4.4, BRASS, round_=.7)
    d.oval(18, 18, 9, 9, BRASS, round_=1.4)
    d.oval(18, 18, 4.6, 4.6, DARK, round_=.8)
    arm(d, curve((1, 21), (1, 4), (10, 5)), 3.4, (.55,))
    claw(d, 11.4, 6, 44, 1.06, GLOW, .7)

    d = new("free_arms")
    for m in (-1, 1):
        arm(d, curve((16, 21), (16 + m * 3, 6), (16 + m * 8.4, 9)), 3, (.5,))
        claw(d, 16 + m * 9, 9.6, 90 - m * 74, .82, ANGRY, .9)
    d.oval(16, 23, 6, 6, DARK, round_=1.2)
    d.oval(16, 23, 4.4, 4.4, "#1C222A", flat=True, outline=0)
    d.path([(16, 23), (16, 19.8)], 1.1, CURRENT, flat=True, outline=0).path([(16, 23), (18.6, 24.4)], 1.1, CURRENT, flat=True, outline=0)

    d = new("arms_overtime")
    d.oval(16, 16, 13, 13, BRASS, round_=1.8)
    d.oval(16, 16, 10.2, 10.2, "#EDE6D2", round_=1, outline=.4)
    d.arc(16, 16, 7.6, -90, 60, 3, ANGRY)
    for a in range(0, 360, 90):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        d.path([(16 + 8.4 * c, 16 + 8.4 * s), (16 + 9.4 * c, 16 + 9.4 * s)], 1.3, DARK, flat=True, outline=0)
    arm(d, [(16, 16), (16, 13), (16, 10), (16, 7.6)], 2.2, ())
    arm(d, [(16, 16), (18.6, 17.4), (21.2, 18.8)], 2.2, ())
    d.oval(16, 16, 2, 2, DARK, round_=.6)

    d = new("mending_arms")
    d.poly([(16, 30), (4.4, 18.4), (4.4, 12.4), (8.4, 9), (12.6, 9), (16, 12.6), (19.4, 9), (23.6, 9), (27.6, 12.4), (27.6, 18.4)], HEAL, round_=2)
    d.path([(16, 15), (16, 24)], 3, "#FFFFFF", flat=True, outline=.4).path([(11.5, 19.5), (20.5, 19.5)], 3, "#FFFFFF", flat=True, outline=.4)
    for m in (-1, 1):
        arm(d, curve((16 + m * 15.4, 26), (16 + m * 15.4, 3), (16 + m * 9, 4.4)), 2.8, (.5,))
        claw(d, 16 + m * 8, 5.2, 90 + m * 26, .74, CURRENT, .8)

    d = new("steel_grip")
    for i in range(4):
        x, y = 9 + 4 * (i % 2), 4.6 + 7.6 * i
        arm(d, [(x - 9 + 3 * k, y) for k in range(4)], 2.6, (.7,))
        claw(d, x + 2, y, 0, .8, ANGRY, .5)

    d = new("steel_embrace")
    someone(d, 16, 8, 1.12, "#7A3A3A", FOE)
    for m in (-1, 1):
        arm(d, curve((16 + m * 15, 29), (16 + m * 17, 9), (16 + m * 7.4, 13)), 3.4, (.5,))
    d.arc(16, 15.4, 7.4, 20, 160, 3, STEEL, flat=False, outline=.6, round_=.7)
    d.arc(16, 20, 6.6, 20, 160, 3, STEEL, flat=False, outline=.6, round_=.7)
    for y in (22.6, 26.6):
        d.path([(14.6, y), (17.4, y)], 3, BRASS, round_=.6, outline=.4)

    d = new("steel_vice")
    for m in (-1, 1):
        d.poly([(16 + m * 14.6, 6), (16 + m * 6, 6), (16 + m * 4, 10), (16 + m * 4, 22), (16 + m * 6, 26), (16 + m * 14.6, 26)], STEEL, round_=1.5)
        for y in (10, 14, 18, 22):
            d.path([(16 + m * 4.4, y), (16 + m * 7, y)], 1.2, DARK, flat=True, outline=0)
        d.path([(16 + m * 12, 8), (16 + m * 12, 24)], 2, BRASS, round_=.6, outline=.4)
    d.path([(16, 9), (16, 23)], 4.6, ANGRY, round_=1)
    d.path([(15.6, 10), (15.6, 20)], 1.2, "#FFD9A0", flat=True, outline=0)

    d = new("living_mace")
    d.arc(17, 17, 13.6, 150, 300, 2.2, "#FFFFFF")
    d.arc(17, 17, 10.4, 160, 285, 1.4, ANGRY)
    arm(d, curve((4, 31), (6, 18), (13.4, 15.6)), 3.8, (.5,))
    claw(d, 14.6, 15, -24, 1, GLOW, 1)
    d.oval(23.6, 11.2, 4.4, 4.4, FOE, round_=1.1)
    d.limbs((2.6, "#7A3A3A", [(26, 14), (29.4, 18.4)]), (2.2, FOE, [(27, 12), (31, 13)]))
    for x in (22.2, 25):
        d.oval(x, 10.6, .8, 1, "#1E2A18", flat=True, outline=0)
