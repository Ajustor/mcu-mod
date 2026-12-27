"""Light on the visor of a helmet: the ring of the compass and the curved edges. White, tinted by the game.
usage: python tools/gen_helmet.py"""
import json, os
import numpy as np
from PIL import Image

OUT = 'src/main/resources/assets/mcu/textures/gui/helmet/'
S = 1024


def save(name, alpha):
    h, w = alpha.shape
    a = np.zeros((h, w, 4), np.uint8)
    a[..., :3] = 255
    a[..., 3] = np.clip(alpha, 0, 1) * 255
    Image.fromarray(a).save(OUT + name + '.png')
    with open(OUT + name + '.png.mcmeta', 'w', newline='\n') as f:
        json.dump({'texture': {'blur': True, 'clamp': True}}, f)


def line(d, half):  # soft on one pixel, with a little light around it
    return np.clip(half + 0.7 - abs(d), 0, 1) + 0.16 * np.exp(-(d / 7) ** 2)


def ring():
    y, x = np.mgrid[0:S, 0:S] - S / 2 + 0.5
    r, b = np.hypot(x, y), abs(np.degrees(np.arctan2(x, -y)))
    R = S / 2.56  # the radius the game asks for
    fade = np.clip((125 - b) / 25, 0, 1)
    a = line(r - R, 1.3) * fade
    # Heavier on both sides, where the gauges stand on it, and a broken line inside.
    a += np.clip(1.6 - abs(r - R + 0.0), 0, 1) * ((b > 58) & (b < 122))
    a += 0.55 * line(r - R * 0.965, 0.8) * ((b > 66) & (b < 84) | (b > 96) & (b < 114))
    # The foot of the ring: two short strokes that close it without a line through the words.
    a += 0.8 * line(r - R * 1.19, 1.0) * ((b > 58) & (b < 74) | (b > 108) & (b < 122))
    return a


def visor():
    w, h = 820, 2048
    y, x = np.mgrid[0:h, 0:w].astype(float)
    v = (y - h / 2) / (h / 2)
    edge = 14 + 300 * abs(v) ** 3.2  # near the side of the screen, turning in above and below
    slope = np.hypot(1, 300 * 3.2 * abs(v) ** 2.2 / (h / 2))
    d = (x - edge) / slope
    ends = np.clip((0.985 - abs(v)) / 0.05, 0, 1)
    a = line(d, 1.6) * ends * np.clip((abs(v) - 0.30) / 0.08, 0, 1)
    a += 0.6 * line(d - 16, 1.0) * ((abs(v) > 0.46) & (abs(v) < 0.80))
    a += 0.8 * line(d - 9, 4) * ((abs(v) > 0.60) & (abs(v) < 0.66))
    return a


os.makedirs(OUT, exist_ok=True)
save('ring', ring())
save('visor_left', visor())
save('visor_right', visor()[:, ::-1])
