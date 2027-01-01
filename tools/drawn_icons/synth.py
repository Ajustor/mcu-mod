"""The icons of what is learnt in a synthetic body: light and weight for the one, steel for the other."""
from stones import arc, arrow, body, gem, MIND

LIGHT, PALE, STEEL, DARK, RED = "#FFD23F", "#FFF3B0", "#9AA3B2", "#4A5160", "#FF4A3D"


def nut(d, x, y, r, colour=STEEL, heart=RED):
    d.poly([(x, y - r), (x + r * .87, y - r * .5), (x + r * .87, y + r * .5), (x, y + r), (x - r * .87, y + r * .5), (x - r * .87, y - r * .5)], colour, round_=1)
    d.oval(x, y, r * .42, r * .42, heart, flat=True, outline=.4)


def icons(new):
    d = new("vision_focus")
    for x in (7, 25):
        arrow(d, (x, 27), (16 + (x - 16) * .35, 19), LIGHT)
    gem(d, 16, 11, 8.4, MIND)

    d = new("vision_soothe")
    for r in (13.4, 9):
        arc(d, 16, 20, r, 200, 340, LIGHT)
    body(d, 16, 29, 1.1, PALE)

    d = new("vision_reach")
    for x in (10, 17):
        d.poly([(x, 4), (x + 3.4, 4), (x + 3.4, 28), (x, 28)], STEEL, round_=.6)
    arrow(d, (2, 16), (30, 16), LIGHT, 3, 5)

    d = new("vision_hand")
    d.oval(20, 16, 9, 12, DARK)
    d.path([(3, 16), (17, 16)], 5, PALE)
    for y in (11.6, 16, 20.4):
        d.path([(17, 16), (26, y)], 2, PALE)

    d = new("vision_fall")
    arrow(d, (16, 2), (16, 22), LIGHT, 4.4, 7)
    d.path([(3, 27), (11, 24.6), (16, 28.6), (21, 24.6), (29, 27)], 2.6, STEEL)

    d = new("vision_glide")
    body(d, 20, 24, 1.3, LIGHT)
    for y in (9, 15, 21):
        d.path([(3, y), (12, y)], 2, PALE)

    d = new("vision_light")
    d.rays(16, 16, 9.6, 14.6, 8, 2.4, LIGHT)
    d.oval(16, 16, 7, 7, PALE)

    d = new("vision_mends")
    d.oval(16, 16, 12, 12, DARK)
    d.path([(16, 8.6), (16, 23.4)], 4.4, LIGHT)
    d.path([(8.6, 16), (23.4, 16)], 4.4, LIGHT, outline=0)

    d = new("ultron_power")
    for r in (12.6, 8):
        arc(d, 16, 16, r, 0, 360, RED)
    nut(d, 16, 16, 5.6)

    d = new("ultron_piercing")
    for x in (11, 20):
        d.oval(x, 16, 3, 9, STEEL)
    arrow(d, (2, 16), (30, 16), RED, 3, 5)

    d = new("ultron_fists")
    d.fist(16, 16, 1.0, STEEL, DARK)

    d = new("ultron_swarm")
    for x, y in ((16, 7), (7, 14), (25, 14), (11, 25), (21, 25)):
        nut(d, x, y, 5)

    d = new("ultron_detonate")
    d.star(16, 16, 14, RED)
    nut(d, 16, 16, 6)

    d = new("ultron_leap")
    nut(d, 7.4, 23, 6, DARK, DARK)
    nut(d, 24.6, 9, 6.4)
    arrow(d, (11, 18), (20, 12), RED)

    d = new("ultron_grip")
    arc(d, 16, 13, 9, 180, 360, RED, 5)
    for x in (7, 25):
        d.path([(x, 13), (x, 20)], 5, RED)
        d.path([(x, 22), (x, 26)], 5, STEEL)

    d = new("ultron_debris_shield")
    for x, y, r in ((16, 4.4, 3.6), (26.4, 11, 3), (25, 23, 3.8), (14, 28, 3), (5.6, 21, 3.6), (5.6, 9.6, 3)):
        d.poly([(x - r, y - r * .4), (x + r * .3, y - r), (x + r, y + r * .5), (x - r * .4, y + r)], STEEL, round_=.5)
    body(d, 16, 24, 1.1, RED)

    d = new("ultron_mends")
    d.poly([(5, 21), (9, 12), (23, 12), (27, 21)], STEEL, round_=1)
    d.path([(16, 3), (16, 9)], 2.4, RED)
    d.path([(13, 6), (19, 6)], 2.4, RED, outline=0)
    d.path([(5, 26), (27, 26)], 2.4, DARK)
