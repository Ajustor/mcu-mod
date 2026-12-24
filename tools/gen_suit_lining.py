"""Inside of the suits that open: padding, ribs and a few lights. Boxes for SuitModelLoader.loadLining and their texture.
Usage: python tools/gen_suit_lining.py
"""
import json

from gen_placeholder_textures import CLEAR, ROOT, write_png
from gen_suit_textures import noise, shade

ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu"
PAD, RIB, LIGHT = (38, 40, 48, 255), (78, 82, 94, 255), (120, 225, 255, 255)
T = 0.5
# part -> [x, y, z, w, h]: a back, then what goes with the front.
PANELS = {
    "head": [(-3.5, -7.5, 3.1, 7, 7), (-3, -6.5, -3.9, 6, 6)],
    "body": [(-4, 0, 1.3, 8, 12), (-4, 0, -1.9, 8, 12)],
    "arm": [(-3, -2, 1.3, 4, 12), (-3, -2, -1.9, 4, 12)],
    "leg": [(-2, 0, 1.3, 4, 12), (-2, 0, -1.9, 4, 12)],
}


def main():
    size, k = 64, 2
    px = [[CLEAR] * (size * k) for _ in range(size * k)]
    parts, x, y, shelf = {}, 0, 0, 0
    for part, panels in PANELS.items():
        for bx, by, bz, w, h in panels:
            if x + 2 * w + 2 > size:
                x, y, shelf = 0, y + shelf, 0
            for v in range(int((h + 1) * k)):
                for u in range(int((2 * w + 2) * k)):
                    row = v - 1
                    colour = shade(RIB if row % 6 == 0 else PAD, 1 + 0.12 * noise(u, v, 91))
                    if row % 6 == 3 and u % (w * k) in (3, w * k - 2) and w > 4:
                        colour = LIGHT
                    px[y * k + v][x * k + u] = colour
            parts.setdefault(part, []).append({"uv": [x, y], "from": [bx, by, bz], "size": [w, h, T]})
            x, shelf = x + 2 * w + 2, max(shelf, h + 1)
    (ASSETS / "suit_models" / "lining.json").write_text(json.dumps({"parts": parts}) + "\n", encoding="utf-8")
    write_png(ASSETS / "textures" / "entity" / "suit_lining.png", size * k, size * k, lambda i, j: px[j][i])


main()
