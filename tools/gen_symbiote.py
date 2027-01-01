"""The skin of a symbiote, in the layout of a player's (128x128, two pixels for one), and the mask of how it spreads from the chest.

    cd tools && python gen_symbiote.py
"""
import math
import os
import random

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "../src/main/resources/assets/mcu/textures/entity/symbiote")
# Where each box is unfolded: left, top, then wide, high, deep; and how far its top is from the chest, in pixels of the body.
BOXES = {"head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "right_arm": (40, 16, 4, 12, 4), "left_arm": (32, 48, 4, 12, 4),
         "right_leg": (0, 16, 4, 12, 4), "left_leg": (16, 48, 4, 12, 4)}
FACES = ("top", "bottom", "right", "front", "left", "back")


def faces(box):
    u, v, w, h, d = BOXES[box]
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h)}


def skin(black, shine, eye, tooth, seed):
    rnd = random.Random(seed)
    image = Image.new("RGBA", (128, 128))
    for box in BOXES:
        for face, (x, y, w, h) in faces(box).items():
            phase = rnd.random() * 6
            for j in range(h * 2):
                for i in range(w * 2):
                    # Strands that run down, wet on one side.
                    wave = math.sin((i + 1.6 * math.sin(j * 0.45 + phase)) * 1.25 + phase)
                    t = max(0, wave - 0.55) * 1.6 + rnd.random() * 0.10 + (0.16 if j < 2 and face != "bottom" else 0)
                    image.putpixel((x * 2 + i, y * 2 + j), tuple(round(a + (b - a) * min(1, t)) for a, b in zip(black, shine)) + (255,))
    fx, fy, _, _ = faces("head")["front"]
    eyes = ["..........", "#.........", "###.......", ".####.....", ".#####....", "..#####...", "...####..."]
    for j, row in enumerate(eyes):
        for i, c in enumerate(row[:8]):
            if c == "#":
                for px in (i, 15 - i):
                    image.putpixel((fx * 2 + px, fy * 2 + 1 + j), eye + (255,))
    for i in range(1, 15):  # a mouth from ear to ear
        bend = round(1.6 * abs(i - 7.5) / 7.5)
        for j in range(5):
            at = (fx * 2 + i, fy * 2 + 10 + j - bend)
            inside = (70, 8, 18)
            sharp = (i % 2 == 0 and j in (0, 1)) or (i % 2 == 1 and j in (3, 4)) or j in (0, 4)
            image.putpixel(at, (tooth if sharp else inside) + (255,))
    bx, by, _, _ = faces("body")["front"]
    spider = ["#......##......#", ".#.....##.....#.", "..##..####..##..", "....########....", "..##.######.##..", ".#...######...#.", "#...########...#", "...#..####..#...", "..#...####...#..", ".#.....##.....#.", ".#.....##.....#."]
    for j, row in enumerate(spider):
        for i, c in enumerate(row):
            if c == "#":
                image.putpixel((bx * 2 + i, by * 2 + 4 + j), eye + (255,))
    return image


def wave():
    """Opacity: when each pixel is reached, from the chest outwards, in tongues."""
    image = Image.new("RGBA", (128, 128), (255, 255, 255, 255))
    start = {"body": 0, "head": 95, "right_arm": 45, "left_arm": 45, "right_leg": 110, "left_leg": 110}
    for box in BOXES:
        h = BOXES[box][3] * 2
        for face, (x, y, w, fh) in faces(box).items():
            for j in range(fh * 2):
                for i in range(w * 2):
                    down = 0 if face == "top" else h if face == "bottom" else j
                    far = abs(down - 8) if box == "body" else h - down if box == "head" else down
                    tongue = 16 * math.sin(i * 1.1 + len(face)) + 9 * math.sin(i * 2.7 + 1)
                    image.putpixel((x * 2 + i, y * 2 + j), (255, 255, 255, max(2, min(250, round(start[box] + far * 5 + tongue)))))
    return image


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    skin((10, 11, 16), (74, 82, 104), (236, 240, 246), (232, 228, 214), 7).save(f"{OUT}/venom.png")
    skin((96, 8, 14), (214, 44, 40), (250, 236, 220), (236, 226, 206), 11).save(f"{OUT}/carnage.png")
    wave().save(f"{OUT}/wave.png")
