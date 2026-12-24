"""Draws the icon of the mod: an arc reactor with the six Infinity Stones set around it. Colours from docs/palette.json."""
import json
import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
PALETTE = json.loads((ROOT / "docs/palette.json").read_text(encoding="utf-8"))
SIZE, SCALE = 64, 4
MIDDLE = (SIZE - 1) / 2


def rgb(value):
    return tuple(int(value[i:i + 2], 16) for i in (1, 3, 5))


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


iron, stones = PALETTE["iron_man"], PALETTE["infinity_stones"]
RED, RED_DARK, GOLD, GOLD_DARK = (rgb(iron[k]) for k in ("crimson", "crimson_shade", "gold", "gold_shade"))
STEEL, GLOW, CORE = rgb(iron["titanium"]), rgb(iron["arc_emissive"]), rgb(iron["arc_core"])
STONES = [rgb(stones[k]) for k in ("space", "mind", "reality", "power", "time", "soul")]
DARK, WHITE = (18, 22, 30), (255, 255, 255)


def pixel(x, y):
    dx, dy = x - MIDDLE, y - MIDDLE
    r = math.hypot(dx, dy)
    light = (-dx - dy) / 60  # from the top left
    # A plate with cut corners.
    edge = max(abs(dx), abs(dy), (abs(dx) + abs(dy)) * 0.76)
    if edge > 31.5:
        return (0, 0, 0, 0)
    if edge > 29.5:
        return (*mix(GOLD_DARK, GOLD, 0.5 + light), 255)
    if edge > 28.5:
        return (*mix(RED_DARK, DARK, 0.6), 255)
    for i, stone in enumerate(STONES):
        angle = math.radians(60 * i - 90)
        gx, gy = dx - 21.7 * math.cos(angle), dy - 21.7 * math.sin(angle)
        gem = abs(gx) + abs(gy)
        if gem <= 4.6:
            return (*mix(mix(stone, DARK, 0.25), WHITE, 0.55 if gx + gy < -2 else 0.3 if gx + gy < 0 else 0), 255)
        if gem <= 6.2:
            return (*mix(GOLD_DARK, GOLD, 0.5 - (gx + gy) / 8), 255)
    if r > 16.5:
        return (*mix(RED_DARK, RED, 0.75 + light), 255)
    if r > 14.5:
        return (*mix(STEEL, WHITE, 0.15 + light), 255)
    if r > 13.5:
        return (*DARK, 255)
    if r > 8.5:  # ten coils
        turn = (math.degrees(math.atan2(dy, dx)) + 18) % 36
        return (*(mix(STEEL, DARK, 0.45) if turn < 9 else mix(GLOW, WHITE, 0.45 - abs(r - 11) * 0.18)), 255)
    if r > 7.3:
        return (*mix(STEEL, DARK, 0.5), 255)
    return (*mix(WHITE, mix(CORE, GLOW, 0.6), r / 7), 255)


image = Image.new("RGBA", (SIZE, SIZE))
image.putdata([pixel(x, y) for y in range(SIZE) for x in range(SIZE)])
image.resize((SIZE * SCALE, SIZE * SCALE), Image.NEAREST).save(ROOT / "src/main/resources/assets/mcu/icon.png", optimize=True)
