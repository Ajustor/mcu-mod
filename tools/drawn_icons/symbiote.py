"""The icons of a symbiote: black flesh, wet where light catches it, and what it is so fond of showing, teeth."""
import math

FLESH, SHINE, DARK, BONE, TONGUE, MOUTH, EDGE = "#2B3040", "#7C89AC", "#12141C", "#F2EBD6", "#D8344C", "#5A0A18", "#C3CDE4"


def claw(d, root, tip, w=4.0, bend=3.0):
    """Curved, from flesh to bone."""
    (x0, y0), (x1, y1) = root, tip
    nx, ny = y0 - y1, x1 - x0
    long = math.hypot(nx, ny)
    nx, ny = nx / long, ny / long
    middle = ((x0 + x1) / 2 + nx * bend, (y0 + y1) / 2 + ny * bend)
    return d.poly([(x0 - nx * w / 2, y0 - ny * w / 2), (middle[0] - nx * w * .36, middle[1] - ny * w * .36), (x1, y1), (middle[0] + nx * w * .36, middle[1] + ny * w * .36),
                   (x0 + nx * w / 2, y0 + ny * w / 2)], BONE, round_=.9)


def drop(d, x, y, rx, ry):
    d.oval(x, y, rx, ry, FLESH, round_=1.2)
    return d.oval(x - rx * .34, y - ry * .4, rx * .26, ry * .2, SHINE, flat=True, outline=0)


def icons(new):
    d = new("symbiote_claws")
    d.path([(27, 2), (23, 8)], 9, FLESH, round_=1.2)
    for root, tip, bend in (((10.5, 12), (2.6, 21), 2.6), ((15, 15), (8.6, 29), 2.6), ((20, 16), (17, 30.4), 2), ((25, 14), (26.4, 28), -1)):
        claw(d, root, tip, 4.6, bend)
    d.oval(18, 11.4, 9.6, 6.2, FLESH, round_=1.2)
    d.path([(11.6, 9.8), (16, 7.6), (22, 7.8)], 1.5, SHINE, flat=True, outline=0)

    d = new("symbiote_lash")
    arm = [(3, 28), (8, 24), (9, 17), (15, 15), (20, 18), (24, 13)]
    d.path(arm, 5.6, FLESH, round_=1)
    d.path([(4.6, 25.6), (7, 22.4), (8, 17), (14.4, 13.8), (19.6, 16.4)], 1.1, SHINE, flat=True, outline=0)
    for tip in ((29.6, 9.6), (24.6, 2.8), (17.6, 7.4)):
        claw(d, (23.4, 12.4), tip, 3.6, 2.2)

    d = new("symbiote_shield")
    d.poly([(5, 5), (10.4, 6.6), (16, 2.6), (21.6, 6.6), (27, 5), (28, 15), (23.6, 24), (19.6, 24.8), (16, 30.4), (12.4, 24.8), (8.4, 24), (4, 15)], FLESH, round_=1.4)
    for x, top, low in ((10, 9, 21), (16, 7, 26), (22, 9, 21)):
        d.path([(x, top), (x - 1.2, (top + low) / 2), (x + .4, low)], 1.5, SHINE, flat=True, outline=0)

    d = new("symbiote_spikes")
    for i in range(11):
        a = math.radians(i * 360 / 11 - 90)
        long = 15 if i % 2 == 0 else 11.6
        d.poly([(16 + 5 * math.cos(a - .42), 16 + 5 * math.sin(a - .42)), (16 + long * math.cos(a), 16 + long * math.sin(a)), (16 + 5 * math.cos(a + .42), 16 + 5 * math.sin(a + .42))], SHINE if i % 2 else FLESH, round_=.8)
    drop(d, 16, 16, 6.6, 6.6)

    d = new("symbiote_devour")
    d.oval(16, 15.4, 13.6, 13, FLESH, round_=1.2)
    d.poly([(4.6, 9.4), (16, 12.6), (27.4, 9.4), (25, 21), (16, 27), (7, 21)], MOUTH, flat=True, outline=.5)
    d.path([(16, 20), (17.6, 24.6), (14.6, 28), (17, 30.8)], 3.4, TONGUE, round_=.7)
    for i in range(6):
        x = 6.4 + 3.84 * i
        y = 10 + 2.2 * (1 - abs(x - 16) / 11)
        d.poly([(x - 1.9, y - .6), (x + 1.9, y - .6), (x, y + 6)], BONE, flat=True, outline=.4)
    for i in range(4):
        x = 9.4 + 4.4 * i
        y = 23.6 - 1.6 * abs(x - 16) / 8 + 1.4
        if abs(x - 16) > 3:
            d.poly([(x - 1.7, y), (x + 1.7, y), (x, y - 5)], BONE, flat=True, outline=.4)
