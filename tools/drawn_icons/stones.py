"""The icons of what the Mind, the Power and the Space do: a cut gem, and what comes out of it."""
import math

MIND, POWER, SPACE = ("#FFD23F", "#FFF3B0", "#A8741A"), ("#A64DFF", "#E2C2FF", "#57208F"), ("#3A86FF", "#BFE0FF", "#1B4192")
REALITY, TIME, SOUL = ("#E0313F", "#FFB3B0", "#7D1220"), ("#35C46A", "#BFF5D0", "#15693A"), ("#FF8A1F", "#FFD9A8", "#99460A")


def gem(d, x, y, r, tint):
    plain, light, dark = tint
    d.poly([(x, y - r), (x + r * .8, y - r * .3), (x + r * .8, y + r * .4), (x, y + r), (x - r * .8, y + r * .4), (x - r * .8, y - r * .3)], plain, round_=.8)
    d.poly([(x, y - r * .7), (x + r * .4, y - r * .1), (x, y + r * .2), (x - r * .4, y - r * .1)], light, flat=True, outline=0)


def arc(d, x, y, r, start, end, colour, w=2.2):
    steps = 14
    d.path([(x + r * math.cos(math.radians(start + (end - start) * i / steps)), y + r * math.sin(math.radians(start + (end - start) * i / steps))) for i in range(steps + 1)], w, colour, round_=.6)


def arrow(d, tail, tip, colour, w=2.6, head=3.4):
    (x0, y0), (x1, y1) = tail, tip
    long = math.hypot(x1 - x0, y1 - y0)
    ux, uy = (x1 - x0) / long, (y1 - y0) / long
    bx, by = x1 - ux * head, y1 - uy * head
    d.path([tail, (bx, by)], w, colour)
    d.poly([(x1, y1), (bx - uy * head * .8, by + ux * head * .8), (bx + uy * head * .8, by - ux * head * .8)], colour, round_=.5)


def body(d, x, foot, s, colour):
    d.path([(x, foot - 8 * s), (x, foot - 4 * s)], 4 * s, colour)
    d.path([(x - 1.2 * s, foot - 3.4 * s), (x - 1.8 * s, foot)], 1.8 * s, colour)
    d.path([(x + 1.2 * s, foot - 3.4 * s), (x + 1.8 * s, foot)], 1.8 * s, colour)
    d.oval(x, foot - 11.4 * s, 2 * s, 2.1 * s, colour)


def icons(new):
    d = new("mind_ray")
    d.path([(9, 23), (29.6, 2.4)], 6, MIND[2])
    d.path([(9, 23), (29.6, 2.4)], 2.6, MIND[1], flat=True, outline=0)
    gem(d, 9.4, 22.6, 7.6, MIND)

    d = new("mind_legion")
    for x, y in ((16, 7), (6.6, 23), (25.4, 23)):
        d.path([(16, 17), (x, y)], 1.8, MIND[0])
    for x, y in ((16, 7), (6.6, 23), (25.4, 23)):
        d.oval(x, y, 5, 5, "#8D95A6", round_=1.2)
        d.oval(x, y, 2, 2, MIND[0], flat=True, outline=.4)
    gem(d, 16, 17, 4.4, MIND)

    d = new("mind_wave")
    for r, colour in ((14, MIND[2]), (9.6, MIND[0])):
        for start in (-60, 120):
            arc(d, 16, 16, r, start, start + 120, colour)
    gem(d, 16, 16, 6, MIND)

    d = new("power_lance")
    d.path([(4, 28), (22, 10)], 3, POWER[2])
    d.poly([(30, 2), (26.4, 13.4), (21.4, 10.6), (18.6, 5.6)], POWER[0], round_=1)
    d.path([(22.6, 9.4), (27.4, 4.6)], 1.3, POWER[1], flat=True, outline=0)
    gem(d, 13, 19, 4.4, POWER)

    d = new("power_impact")
    d.oval(16, 25, 14.6, 4.8, POWER[2])
    d.oval(16, 25, 9.4, 2.8, POWER[0], flat=True, outline=.4)
    for x, top in ((4, 13), (28, 13), (9, 8.6), (23, 8.6)):
        d.path([(16 + (x - 16) * .7, 20), (x, top)], 2, POWER[1])
    gem(d, 16, 15, 7, POWER)

    d = new("power_giant")
    body(d, 19.6, 30.4, 2.05, POWER[0])
    body(d, 6, 30.4, .8, "#AEB6C4")
    gem(d, 19.6, 16.6, 3.2, (POWER[1], "#FFFFFF", POWER[2]))

    d = new("space_pull")
    for a in range(45, 405, 90):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        arrow(d, (16 + 18 * c, 16 + 18 * s), (16 + 7.4 * c, 16 + 7.4 * s), SPACE[1])
    gem(d, 16, 16, 5.6, SPACE)

    d = new("space_exile")
    arc(d, 12, 20, 9, 0, 360, SPACE[0], 3)
    d.oval(12, 20, 5.6, 5.6, SPACE[2], flat=True, outline=0)
    arrow(d, (12, 20), (29.6, 2.4), SPACE[1], 3, 6)

    d = new("brow_beam")
    d.path([(7, 25), (29, 3)], 2.6, MIND[1])
    d.oval(8, 24, 6.4, 6.4, "#8D95A6", round_=1.2)
    d.oval(8, 24, 2.6, 2.6, "#2A2F3C", flat=True, outline=0)

    d = new("vision_wheel")
    arc(d, 16, 16, 13, 200, 340, SPACE[1], 2.6)
    arc(d, 16, 16, 13, 20, 160, MIND[0], 2.6)
    d.oval(16, 10.4, 3.6, 3.6, "#AEB6C4")
    gem(d, 16, 21.6, 4.6, MIND)

    d = new("vision_stone")
    d.oval(16, 20, 12.6, 9.6, "#8D95A6", round_=1.2)
    d.oval(16, 20, 6, 4.6, "#2A2F3C", flat=True, outline=0)
    gem(d, 16, 10, 7.4, MIND)

    d = new("mind_transfer")
    d.oval(8, 23, 6, 6, "#8D95A6", round_=1.2)
    d.oval(24, 9, 6, 6, "#AEB6C4", round_=1.2)
    arrow(d, (11.6, 19.6), (20.4, 12), MIND[1], 2.6, 6)

    d = new("reality_shards")
    for x, y, r in ((9, 23, 6.4), (18, 14, 5.4), (26, 6, 4.4)):
        d.poly([(x + r, y - r), (x + r * .5, y + r * .7), (x - r, y + r), (x - r * .6, y - r * .4)], REALITY[0], round_=.6)
        d.path([(x - r * .4, y + r * .4), (x + r * .5, y - r * .5)], 1.2, REALITY[1], flat=True, outline=0)

    d = new("reality_wall")
    for row, y in enumerate((7, 15, 23)):
        for x in ((6, 16, 26) if row % 2 else (11, 21)):
            d.poly([(x - 4.4, y - 3.4), (x + 4.4, y - 3.4), (x + 4.4, y + 3.4), (x - 4.4, y + 3.4)], REALITY[row % 2 * 2], round_=.8)
    gem(d, 16, 15, 5, REALITY)

    d = new("reality_doubles")
    for x, colour in ((8, REALITY[2]), (24, REALITY[2]), (16, REALITY[0])):
        d.path([(x, 17), (x, 25)], 6, colour)
        d.oval(x, 9.6, 4, 4, colour)

    d = new("time_slow")
    d.poly([(7, 4), (25, 4), (17.4, 16), (25, 28), (7, 28), (14.6, 16)], "#8D95A6", round_=1)
    d.poly([(10.6, 26), (21.4, 26), (16, 19.6)], TIME[0], flat=True, outline=0)
    d.poly([(12.4, 9), (19.6, 9), (16, 14.4)], TIME[1], flat=True, outline=0)

    d = new("time_undo")
    arc(d, 16, 16, 11, -60, 200, TIME[0], 3)
    d.poly([(3, 9.4), (11.4, 12), (4.4, 18)], TIME[0], round_=.5)
    gem(d, 16, 16, 5, TIME)

    d = new("soul_bond")
    d.path([(8, 23), (12, 14), (20, 18), (24, 9)], 2.4, SOUL[1])
    d.oval(7.6, 23.6, 5, 5, SOUL[0], round_=1.2)
    d.oval(24.4, 8.4, 5, 5, SOUL[2], round_=1.2)

    d = new("soul_harvest")
    for a in (200, 270, 340):
        c, t = math.cos(math.radians(a)), math.sin(math.radians(a))
        arrow(d, (16 + 15 * c, 20 + 15 * t), (16 + 7 * c, 20 + 7 * t), SOUL[1])
    gem(d, 16, 22, 7.4, SOUL)
