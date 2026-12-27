"""The Dark Dimension and what comes out of it: its blocks, its sky, the veins of a breach, the rifts, the three objects, the two icons.

Usage: python tools/gen_dormammu.py            -> build/dormammu_art.png too, everything on one sheet
"""
import math

import numpy as np
from PIL import Image, ImageDraw

from gen_asgard_world import clouds, cube, smooth
from gen_hero_assets import ROOT, TEX
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade

ENTITY = TEX / "entity" / "dormammu"


def blocks():
    def stone(x, y):                                # slabs that slipped over one another
        slip = (x + 2 * y + int(2.4 * noise(x // 3, y // 5, 61))) % 11
        c = shade(rgba("#1F1C2E"), 0.95 + 0.2 * noise(x // 2, y // 2, 62) + 0.07 * noise(x, y, 63))
        return shade(c, 0.6) if slip == 0 else shade(c, 1.4) if slip == 1 else c

    def vein(x, y):
        a = abs(x - 7.5 - 4.5 * math.sin(y * math.pi / 8)), abs(y - 7.5 - 4.5 * math.sin(x * math.pi / 8 + 1.3))
        return min(a)

    def crust(x, y):
        d = vein(x, y)
        return rgba("#4FD6C4") if d < 0.55 else rgba("#1E6E78") if d < 1.3 else stone(x, y)

    def filament(x, y):                             # twisted strands
        k = math.sin((x + y) * math.pi / 4)
        return shade(rgba("#2E8E96"), 0.75 + 0.45 * k + 0.08 * noise(x, y, 64))

    def orb(x, y):                                  # pale, with rings like a cut stone
        r = math.hypot(x - 7.5, y - 7.5)
        return shade(rgba("#B9C7DA"), 0.86 + 0.12 * math.sin(r * 1.7) + 0.05 * noise(x, y, 65))

    def ember(x, y):
        crack = abs(((x * 3 + y * 5) % 16) - 7.5 + 2.5 * noise(x // 3, y // 3, 66))
        return shade(rgba("#FF8A3C"), 1.15) if crack < 1.4 else shade(rgba("#8E2F2A"), 0.9 + 0.2 * noise(x, y, 67))
    for name, paint in (("dark_stone", stone), ("dark_crust", crust), ("dark_filament", filament), ("dark_orb", orb), ("dark_ember", ember)):
        write_png(TEX / "block" / f"{name}.png", 16, 16, paint)
        cube(name)


def items():
    def outlined(paint):
        def px(x, y):
            c = paint(x, y)
            if c[3] or not any(0 <= x + i < 16 and 0 <= y + j < 16 and paint(x + i, y + j)[3] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                return c
            return rgba("#14121C")
        return px

    def seal(x, y):                                 # a disc of slate, an hour glass cut in it, one notch broken off
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 6.3 or x > 10 and y < 5 and x - y > 8:
            return CLEAR
        if abs(x - 7.5) <= abs(y - 7.5) * 0.8 + 0.6 and abs(y - 7.5) < 4:
            return rgba("#FFB347") if y > 8 and abs(x - 7.5) < 2 else rgba("#E6D7B4")
        return shade(rgba("#8C6A3C"), 1.1 + 0.1 * noise(x, y, 71)) if d > 5.2 else shade(rgba("#4A5566"), 1 + 0.12 * noise(x, y, 72))

    def pages(x, y):                                # three sheets, torn on the left
        for i, (left, top, tone) in enumerate(((5, 1, 1.08), (3, 3, 0.96), (4, 5, 0.84))):
            torn = left + (1 if noise(y, i, 73) > 0.1 else 0)
            if torn <= x <= left + 8 and top <= y <= top + 9:
                written = i == 0 and (y - top) % 2 == 1 and torn + 1 < x < left + 7 - (y % 3)
                return rgba("#3D7F86") if written else shade(rgba("#DDD0AE"), tone + 0.05 * noise(x, y, 74))
        return CLEAR

    def book(x, y):                                 # deep green boards, brass corners, a ring of hours on the cover
        if not (2 <= x <= 13 and 1 <= y <= 14):
            return CLEAR
        if x >= 12 and 2 <= y <= 13:
            return shade(rgba("#DDD0AE"), 0.9 if y % 2 else 1.05)
        if (x in (3, 11)) and y in (1, 2, 13, 14) or x in (4, 10) and y in (1, 14):
            return rgba("#C99A4B")
        d = math.hypot(x - 7.5, y - 7.5)
        if 2.6 < d < 3.7:
            return rgba("#C99A4B") if (int((math.atan2(y - 7.5, x - 7.5) + math.pi) * 6 / math.pi)) % 2 else rgba("#8A6630")
        if d < 1.2:
            return rgba("#7BE3A0")
        return shade(rgba("#1D4A42"), 0.62 if x == 2 else 1 + 0.1 * noise(x, y, 75))
    for name, paint in (("sanctum_seal", seal), ("stolen_pages", pages), ("cagliostro_book", book)):
        write_png(TEX / "item" / f"{name}.png", 16, 16, outlined(paint))


def icons():
    """As the others: 32 x 32, light on nothing."""
    for name in ("book_rewind", "book_loop"):
        big = Image.new("RGBA", (128, 128))
        d = ImageDraw.Draw(big)
        pale, green = (232, 238, 232, 255), (123, 227, 160, 255)
        if name == "book_rewind":
            d.arc((22, 22, 106, 106), -60, 210, pale, 11)
            d.polygon([(14, 62), (44, 88), (52, 50)], fill=pale)
            d.line((64, 64, 64, 38), green, 9)
            d.line((64, 64, 48, 74), green, 9)
        else:
            d.arc((8, 40, 64, 96), 40, 320, pale, 11)
            d.arc((64, 40, 120, 96), 220, 500, pale, 11)
            d.line((56, 58, 72, 78), pale, 11)
            d.ellipse((56, 20, 72, 36), fill=green)
        big.resize((32, 32), Image.LANCZOS).save(TEX / "gui" / "ability" / f"{name}.png", optimize=True)


def veins(cell=32):
    """Sixteen pictures, four by four: which of the four sides a vein runs on to (1 north, 2 east, 4 south, 8 west)."""
    sheet = np.zeros((cell * 4, cell * 4, 4), np.uint8)
    t = (np.arange(cell) + 0.5) / cell
    x, y = np.meshgrid(t, t)
    for mask in range(16):
        near = np.full((cell, cell), 9.0)
        for bit, (dx, dy) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
            if not mask >> bit & 1:
                continue
            along = np.clip((x - 0.5) * dx + (y - 0.5) * dy, 0, 0.5)
            bend = 0.09 * np.sin(along * 2 * math.pi) * (1 if bit % 2 else -1)     # nought at both ends: they always meet
            aside = (x - 0.5) * dy - (y - 0.5) * dx + bend
            near = np.minimum(near, np.hypot(aside, (x - 0.5) * dx + (y - 0.5) * dy - along))
        if mask in (0, 1, 2, 4, 8):
            near = np.minimum(near, np.maximum(0, np.hypot(x - 0.5, y - 0.5) - 0.05))
        core, halo = smooth(0.075, 0.03, near), smooth(0.24, 0.05, near)
        rgb = np.array([18, 14, 34.0]) + (np.array([79, 214, 196.0]) - np.array([18, 14, 34.0])) * core[..., None]
        fy, fx = mask // 4 * cell, mask % 4 * cell
        sheet[fy:fy + cell, fx:fx + cell, :3] = rgb
        sheet[fy:fy + cell, fx:fx + cell, 3] = np.clip(np.maximum(core * 255, halo * 190), 0, 255)
    Image.fromarray(sheet).save(ENTITY / "veins.png", optimize=True)


def rift(w=64, h=128):
    """A tear: grey, coloured by the renderer. The edge is ragged, the middle is drawn apart."""
    y, x = np.mgrid[0:h, 0:w]
    v, u = (y + 0.5) / h * 2 - 1, (x + 0.5) / w * 2 - 1
    half = 0.62 * np.maximum(0, 1 - np.abs(v) ** 1.7) * (1 + 0.16 * np.sin(v * 17) + 0.1 * np.sin(v * 41 + 2))
    away = np.abs(u) - half
    edge = np.exp(-(away / 0.055) ** 2) * (np.abs(v) < 0.99)
    glow = np.exp(-np.maximum(0, away) / 0.11) * (away > 0) * (np.abs(v) < 0.97) * 0.6
    light = np.clip(np.maximum(edge, glow), 0, 1)
    Image.fromarray(np.dstack([np.full((h, w, 3), 255, np.uint8), (light * 255).astype(np.uint8)])).save(ENTITY / "rift_edge.png", optimize=True)
    p = np.stack([u * 2, v * 4, np.zeros_like(u)], -1)
    swirl = clouds(p + 0.8 * clouds(p, 501, 3)[..., None], 502, 4)
    grey = 40 + 190 * smooth(0.35, 0.75, swirl)
    Image.fromarray(np.dstack([np.repeat(grey[..., None], 3, -1).astype(np.uint8), np.where(away < 0, 255, 0).astype(np.uint8)])).save(ENTITY / "rift.png", optimize=True)


def marks(size=128):
    """What the loop draws on the ground: a filled disc with a ring, a knot, a dial. White, coloured by the renderer."""
    y, x = np.mgrid[0:size, 0:size]
    u, v = (x + 0.5) / size * 2 - 1, (y + 0.5) / size * 2 - 1
    r, a = np.hypot(u, v), np.arctan2(v, u)

    def save(name, light):
        Image.fromarray(np.dstack([np.full((size, size, 3), 255, np.uint8), (np.clip(light, 0, 1) * 255).astype(np.uint8)])).save(ENTITY / f"{name}.png", optimize=True)
    ring = lambda at, wide: np.exp(-((r - at) / wide) ** 2)
    save("mark", np.maximum(ring(0.93, 0.03), (r < 0.93) * (0.28 + 0.22 * (np.sin(r * 26) > 0.6))))
    save("knot", np.maximum.reduce([np.exp(-((r - 0.55 - 0.22 * np.cos(a * 5 + k)) / 0.05) ** 2) for k in (0, math.pi)]))
    ticks = (np.abs(np.cos(a * 6)) > 0.985) * (r > 0.72) * (r < 0.9)
    Image.new("RGBA", (4, 4), (255, 255, 255, 255)).save(ENTITY / "plain.png")
    flow = clouds(np.stack([u * 2.2, v * 2.2, np.zeros_like(u)], -1), 520, 5)
    ink = np.dstack([np.full((size, size, 3), (16, 12, 30), np.uint8), (np.clip(smooth(1.0, 0.35, r + (flow - 0.5) * 1.1) * 1.1, 0, 1) * 235 * (r < 0.98)).astype(np.uint8)])
    Image.fromarray(ink).save(ENTITY / "stain.png", optimize=True)
    save("dial", np.maximum.reduce([ring(0.94, 0.02), ring(0.66, 0.012), ticks * 1.0]))


def sky(size=384):
    """Ink, and long folds of cold light in it, with embers far away. The north stays the darkest."""
    turns = [np.eye(3)]
    for axis, angle in ((0, 90), (0, -90), (0, 180), (2, 90), (2, -90)):
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        turns.append(np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if axis == 0 else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
    t = (np.arange(size) + 0.5) / size * 2 - 1
    u, v = np.meshgrid(t, t)
    picture = np.zeros((size * 2, size * 3, 3), np.uint8)
    rng = np.random.RandomState(17)
    sparks = rng.normal(size=(260, 3))
    sparks /= np.linalg.norm(sparks, axis=1, keepdims=True)
    for face, turn in enumerate(turns):
        d = np.stack([u, -np.ones_like(u), v], -1) @ turn.T
        d /= np.linalg.norm(d, axis=-1, keepdims=True)
        warp = np.stack([clouds(d * 1.5 + k * 9, 401 + k, 4) for k in range(3)], -1) - 0.5
        n, m = clouds(d * 1.8 + warp * 2.4, 420), clouds(d * 1.1 + warp * 1.2 + 4, 440)
        fold = np.exp(-(np.abs(n - 0.5) / 0.035) ** 1.2)
        rgb = np.array([7, 8, 18.0]) + np.array([12, 46, 62.0]) * smooth(0.45, 0.8, m)[..., None] + np.array([52, 26, 74.0]) * smooth(0.55, 0.85, 1 - m)[..., None]
        rgb = rgb + np.array([64, 190, 184.0]) * (fold * smooth(0.4, 0.7, m) * 0.7)[..., None] + np.array([240, 120, 70.0]) * (fold * smooth(0.55, 0.75, 1 - m) * 0.55)[..., None]
        for i, s in enumerate(sparks):
            near = (d @ s)
            if near.max() > 0.9995:
                rgb = rgb + np.array([255, 190, 130.0])[None, None] * (np.exp((near - 1) * 90000) * (0.4 + 0.6 * (i % 5) / 4))[..., None]
        north = smooth(0.35, 0.95, -d[..., 2])
        rgb = rgb * (1 - 0.6 * north)[..., None]
        fx, fy = face % 3 * size, face // 3 * size
        picture[fy:fy + size, fx:fx + size] = np.clip(rgb, 0, 255)
    out = TEX / "environment" / "dark_dimension_sky.png"
    Image.fromarray(picture // 4 * 4).save(out, optimize=True)
    print("sky:", out.stat().st_size // 1024, "KB")


def sheet():
    """Everything at a glance."""
    out = Image.new("RGB", (1180, 700), (96, 96, 104))
    x = 10
    for name in ("dark_stone", "dark_crust", "dark_filament", "dark_orb", "dark_ember"):
        tile = Image.open(TEX / "block" / f"{name}.png").convert("RGB")
        four = Image.new("RGB", (32, 32))
        for i in range(4):
            four.paste(tile, (i % 2 * 16, i // 2 * 16))
        out.paste(four.resize((128, 128), 0), (x, 10))
        x += 138
    for path, size in ((TEX / "item" / "sanctum_seal.png", 128), (TEX / "item" / "stolen_pages.png", 128), (TEX / "item" / "cagliostro_book.png", 128)):
        im = Image.open(path).convert("RGBA").resize((size, size), 0)
        out.paste(im, (x, 10), im)
        x += 138
    x = 10
    for path, size in ((ENTITY / "veins.png", (256, 256)), (ENTITY / "rift.png", (128, 256)), (ENTITY / "rift_edge.png", (128, 256)), (ENTITY / "mark.png", (128, 128)), (ENTITY / "knot.png", (128, 128)),
                       (ENTITY / "dial.png", (128, 128)), (TEX / "gui" / "ability" / "book_rewind.png", (96, 96)), (TEX / "gui" / "ability" / "book_loop.png", (96, 96))):
        im = Image.open(path).convert("RGBA").resize(size, 0)
        out.paste(im, (x, 150), im)
        x += size[0] + 10
    im = Image.open(TEX / "environment" / "dark_dimension_sky.png")
    out.paste(im.resize((400, 266)), (10, 420))
    (ROOT / "build").mkdir(exist_ok=True)
    out.save(ROOT / "build" / "dormammu_art.png")


if __name__ == "__main__":
    ENTITY.mkdir(parents=True, exist_ok=True)
    blocks()
    items()
    icons()
    veins()
    rift()
    marks()
    sky()
    sheet()
