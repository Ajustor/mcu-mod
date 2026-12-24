"""Generates flat placeholder textures from docs/palette.json (stdlib only).

Placeholders keep the mod runnable before the Blockbench/Aseprite art exists. Re-running overwrites ONLY files
that still carry the placeholder marker list below; delete a path from PLACEHOLDERS once real art replaces it.

Usage: python tools/gen_placeholder_textures.py
"""
import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu" / "textures"
PAL = json.loads((ROOT / "docs" / "palette.json").read_text(encoding="utf-8"))


def rgba(hex_color, a=255):
    h = hex_color.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


CLEAR = (0, 0, 0, 0)


def write_png(path, w, h, pixel):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(pixel(x, y))
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def shaded(base, shade):
    """Base colour with a 1px darker border: reads as a plate in vanilla style."""
    return lambda x, y, w, h: shade if x in (0, w - 1) or y in (0, h - 1) else base


IM = PAL["iron_man"]
# Suit icons are rendered from the 3D models by tools/gen_suit_models.py.


def ring(core, frame):
    def px(x, y):
        dx, dy = x - 7.5, y - 7.5
        d = (dx * dx + dy * dy) ** 0.5
        if d < 3.2:
            return core
        if d < 5.2:
            return (core[0], core[1], core[2], 160)
        if d < 7.4:
            return frame
        return CLEAR
    return px


def arm_plate(x, y):
    """Pale machined metal: a darker rim, a seam, rivets in the corners. The renderer tints it."""
    if x in (0, 15) or y in (0, 15):
        return rgba("#8E959E")
    if (x in (2, 13) and y in (2, 13)) or x == 7:
        return rgba("#A2A9B2")
    return rgba("#E3E8EE" if y < 5 else "#D2D8DF")


def main():
    cyan, frame = rgba(IM["arc_core"]), rgba(IM["titanium"])
    write_png(ASSETS / "item" / "arc_reactor.png", 16, 16, ring(cyan, frame))
    write_png(ASSETS / "entity" / "p1_arc_reactor_layer_emissive.png", 16, 16, ring((255, 255, 255, 255), (200, 240, 255, 200)))

    g = PAL["gantry"]
    write_png(ASSETS / "block" / "armor_gantry.png", 16, 16,
              lambda x, y: rgba(g["status_cyan"]) if (y == 7 and 3 <= x <= 12) else shaded(rgba(g["titanium"]), rgba(g["titanium_shade"]))(x, y, 16, 16))
    write_png(ASSETS / "block" / "p1_armor_gantry_arm.png", 16, 16, arm_plate)
    # emissive light texture is white: the renderer tints it (cyan idle / amber running)
    write_png(ASSETS / "block" / "p1_armor_gantry_emissive.png", 16, 16, lambda x, y: (255, 255, 255, 255))
    print("placeholder textures written to", ASSETS)


if __name__ == "__main__":
    main()
