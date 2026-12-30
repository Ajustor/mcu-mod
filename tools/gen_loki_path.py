"""What the magic of Loki's path draws in the world, in white where the game gives the colour. Run from tools/: python gen_loki_path.py
    textures/entity/loki_sign.png     the sign on the ground before the blades: green, edged with gold
    textures/entity/loki_blade.png    one blade of light, point down
The icons are in drawn_icons/heroes.py (green_magic), the plan behind the screens in gen_blueprints.py."""
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/mcu/textures/entity"
GREEN, GOLD, PALE = (18, 183, 106), (232, 193, 90), (214, 255, 232)
K = 4


def glow(size, *layers):
    """Each layer: colour, then what draws it on a mask. A line of light, and the same blurred under it. On black: these are added to what is behind."""
    total = np.zeros((size[1], size[0], 3))
    for colour, soft, paint in layers:
        mask = Image.new("L", (size[0] * K, size[1] * K))
        paint(ImageDraw.Draw(mask))
        for blur, share in ((0, 1), (soft, .8)):
            m = mask.filter(ImageFilter.GaussianBlur(blur * K)) if blur else mask
            total = np.maximum(total, np.asarray(m.resize(size, Image.Resampling.BOX), float)[..., None] / 255 * share * np.array(colour))
    alpha = np.clip(total.max(axis=2) * 1.35, 0, 255)
    rgb = np.where(alpha[..., None] > 0, total / np.maximum(total.max(axis=2, keepdims=True), 1) * 255 * np.maximum(alpha[..., None] / 255, .55), 0)
    return Image.fromarray(np.dstack([np.clip(rgb, 0, 255), alpha]).astype("uint8"))


def sign():
    n, c = 256, 128 * K

    def at(r, a):
        return c + r * K * math.cos(math.radians(a)), c + r * K * math.sin(math.radians(a))

    def circle(r, w):
        return lambda d: d.ellipse([c - r * K, c - r * K, c + r * K, c + r * K], outline=255, width=round(w * K))

    def horns(d):
        """Three pairs of horns, points outwards, each growing out of the ring inside."""
        for k in range(3):
            for m in (-1, 1):
                pts = [at(46 + 58 * t, k * 120 - 90 + m * (8 + 30 * math.sin(math.pi * t ** .8))) for t in (i / 24 for i in range(25))]
                for i, (p, q) in enumerate(zip(pts, pts[1:])):
                    d.line([p, q], fill=255, width=round((6.4 - 4.8 * i / 24) * K))

    def blades(d):
        for k in range(3):
            a = k * 120 - 30
            d.polygon([at(104, a), at(70, a - 5), at(52, a), at(70, a + 5)], fill=255)

    def runes(d):
        for k in range(36):
            a = k * 10
            if k % 3 == 0:
                d.line([at(111, a), at(119, a)], fill=255, width=2 * K)
            elif k % 3 == 1:
                d.line([at(111, a - 2), at(119, a + 1.5), at(115, a + 4)], fill=255, width=round(1.6 * K))
            else:
                d.line([at(119, a - 2), at(112, a + 1), at(119, a + 3)], fill=255, width=round(1.6 * K))

    def knot(d):
        for k in range(3):
            pts = [at(20 + 14 * math.cos(math.radians(3 * a)), a + k * 40) for a in range(0, 361, 4)]
            d.line(pts, fill=255, width=2 * K)
    return glow((n, n), (GREEN, 4, circle(109, 2.6)), (GREEN, 3, runes), (GREEN, 4, horns), (GREEN, 3, circle(46, 2)), (PALE, 3, blades), (GREEN, 2, knot), (GOLD, 3, circle(124, 2.4)), (GOLD, 2, circle(42, 1.4)))


def blade():
    w, h = 32, 128

    def steel(d, grow=0.0, fill=255):
        x = 16 * K
        d.polygon([(x, (124 + grow * 2) * K), (x - (6 + grow) * K, 96 * K), (x - (5 + grow) * K, 34 * K), (x + (5 + grow) * K, 34 * K), (x + (6 + grow) * K, 96 * K)], fill=fill)

    def edge(d):
        steel(d, 1.6)
        steel(d, -.2, 0)

    def guard(d):
        d.polygon([(3 * K, 26 * K), (16 * K, 33 * K), (29 * K, 26 * K), (27 * K, 34 * K), (16 * K, 38 * K), (5 * K, 34 * K)], fill=255)

    def grip(d):
        d.rectangle([14 * K, 8 * K, 18 * K, 30 * K], fill=255)
        d.ellipse([12 * K, 2 * K, 20 * K, 10 * K], fill=255)

    def core(d):
        d.polygon([(16 * K, 116 * K), (13.6 * K, 94 * K), (14 * K, 40 * K), (18 * K, 40 * K), (18.4 * K, 94 * K)], fill=255)
    return glow((w, h), (GREEN, 1, steel), (GOLD, 1, edge), (GREEN, 2, grip), (GOLD, 1.6, guard), (PALE, 1, core))


if __name__ == "__main__":
    for name, image in (("loki_sign", sign()), ("loki_blade", blade())):
        image.save(OUT / f"{name}.png", optimize=True)
