"""Generates the 3D vibranium shield: a domed disc made of stacked round layers, one per colour ring.

Outputs (all under src/main/resources/assets/mcu):
    textures/item/vibranium_shield_front.png / _back.png
    models/item/vibranium_shield.json            geometry + resting display transforms
    models/item/vibranium_shield_blocking.json   same geometry, raised-guard transforms

The front of the disc faces south (+z); vanilla Java models only allow boxes, hence the half-unit steps on the rim.
Usage: python tools/gen_shield_model.py
"""
import json
import math

from gen_placeholder_textures import CLEAR, PAL, ROOT, rgba, write_png

ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mcu"
CAP = PAL["captain_america"]
RED, SILVER, BLUE = rgba(CAP["brick_red"]), rgba(CAP["silver_white"]), rgba(CAP["cobalt"])
LEATHER = rgba(PAL["thor"]["leather"])
METAL = (112, 116, 122, 255)

PX = 4                     # texels per model unit
SIZE = 16 * PX
STEP = 0.5                 # model units per raster row
BACK_Z = 7.0
# (radius, front z, colour), outermost first: each ring sits a little further forward -> dome
LAYERS = [(8.0, 7.7, RED), (6.5, 8.3, SILVER), (5.1, 8.8, RED), (3.7, 9.2, BLUE)]
STAR_R = 3.3


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3],)


def in_star(dx, dy):
    """Five-pointed star, one point up (dy grows downwards)."""
    r = math.hypot(dx, dy)
    sector = 2 * math.pi / 5
    a = abs((math.atan2(dx, -dy) + sector / 2) % sector - sector / 2)
    # edge from the tip (angle 0, R) to the notch (angle 36 deg, 0.382 R)
    nx, ny = 0.382 * STAR_R * math.cos(sector / 2), 0.382 * STAR_R * math.sin(sector / 2)
    px, py = r * math.cos(a), r * math.sin(a)
    return (nx - STAR_R) * py - ny * (px - STAR_R) >= 0


def brushed(c, dx, dy, r):
    """Spun-metal look: light streaks turning around the centre plus thin concentric grooves."""
    streak = 0.10 * math.cos(2 * (math.atan2(dy, dx) + math.pi / 4))
    groove = 0.03 if int(r * PX) % 2 else -0.03
    return shade(c, 1.0 + streak + groove)


def front(x, y):
    dx, dy = (x + 0.5) / PX - 8, (y + 0.5) / PX - 8
    r = math.hypot(dx, dy)
    colour, edge = RED, 8.0
    for radius, _, c in LAYERS:
        if r <= radius:
            colour, edge = c, radius
    if colour == BLUE and in_star(dx, dy):
        return brushed(SILVER, dx, dy, r)
    return shade(brushed(colour, dx, dy, r), 0.82 if edge - r < 0.25 else 1.0)


def back(x, y):
    dx, dy = (x + 0.5) / PX - 8, (y + 0.5) / PX - 8
    r = math.hypot(dx, dy)
    return shade(brushed(METAL, dx, dy, r), 0.7 if r > 7.4 else 0.85 + 0.02 * r)


def disc_rows(radius):
    """The disc as non-overlapping boxes (x1, y1, x2, y2), merging neighbouring rows of equal width."""
    rows, y = [], 8 - radius
    n = round(2 * radius / STEP)
    for i in range(n):
        y1 = 8 - radius + i * 2 * radius / n
        y2 = y1 + 2 * radius / n
        mid = (y1 + y2) / 2 - 8
        half = max(STEP, round(math.sqrt(max(0, radius ** 2 - mid ** 2)) / STEP) * STEP)
        half = min(half, radius)
        if rows and rows[-1][2] == 8 + half:
            rows[-1][3] = y2
        else:
            rows.append([8 - half, y1, 8 + half, y2])
    return rows


def box(x1, y1, z1, x2, y2, z2, faces):
    r = lambda v: round(v, 4)
    return {"from": [r(x1), r(y1), r(z1)], "to": [r(x2), r(y2), r(z2)],
            "faces": {k: {"uv": [r(u) for u in uv], "texture": t} for k, (uv, t) in faces.items()}}


def elements():
    out, z = [], BACK_Z
    for i, (radius, front_z, _) in enumerate(LAYERS):
        for x1, y1, x2, y2 in disc_rows(radius):
            t, e = "#front", 0.25
            faces = {
                "south": ((x1, 16 - y2, x2, 16 - y1), t),
                # rim faces reuse the ring colour right at the edge
                "up": ((x1, 16 - y2, x2, 16 - y2 + e), t), "down": ((x1, 16 - y1 - e, x2, 16 - y1), t),
                "east": ((x2 - e, 16 - y2, x2, 16 - y1), t), "west": ((x1, 16 - y2, x1 + e, 16 - y1), t),
            }
            if i == 0:
                faces["north"] = ((16 - x2, 16 - y2, 16 - x1, 16 - y1), "#back")
            out.append(box(x1, y1, z, x2, y2, front_z, faces))
        z = front_z
    # two leather arm straps on the back
    for x in (4.75, 9.75):
        faces = {f: ((0, 0, 4, 4), "#strap") for f in ("north", "east", "west", "up", "down", "south")}
        out.append(box(x, 5, 6.0, x + 1.5, 11, 6.4, faces))
        out.append(box(x, 4.4, 6.0, x + 1.5, 5, BACK_Z, faces))
        out.append(box(x, 11, 6.0, x + 1.5, 11.6, BACK_Z, faces))
    return out


def display(third, first):
    d = {
        "thirdperson_righthand": third, "firstperson_righthand": first,      # left hand: mirrored by the game
        "gui": {"rotation": [12, -22, 0], "translation": [0, 0, 0], "scale": [0.98, 0.98, 0.98]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    }
    return d


def t(rotation, translation, scale):
    return {"rotation": rotation, "translation": translation, "scale": [scale] * 3}


RESTING = display(third=t([0, 90, 90], [2.5, 0.5, 3], 0.95), first=t([0, 150, 0], [2, 2, 0], 0.5))
BLOCKING = display(third=t([-144, 30, 180], [-2, 3.6, 0.2], 0.95), first=t([0, 172, 0], [-5, 1.8, -1], 0.7))


def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def main():
    tex = ASSETS / "textures" / "item"
    write_png(tex / "vibranium_shield_front.png", SIZE, SIZE, front)
    write_png(tex / "vibranium_shield_back.png", SIZE, SIZE, back)
    write_png(tex / "vibranium_shield_strap.png", 16, 16,
              lambda x, y: shade(LEATHER, 0.75 if x % 8 in (0, 7) else 1.0 + 0.06 * ((x * 7 + y * 3) % 3)))
    els = elements()
    dump(ASSETS / "models" / "item" / "vibranium_shield.json", {
        "gui_light": "front",
        "textures": {"particle": "mcu:item/vibranium_shield_front", "front": "mcu:item/vibranium_shield_front",
                     "back": "mcu:item/vibranium_shield_back", "strap": "mcu:item/vibranium_shield_strap"},
        "elements": els, "display": RESTING})
    dump(ASSETS / "models" / "item" / "vibranium_shield_blocking.json",
         {"parent": "mcu:item/vibranium_shield", "display": BLOCKING})
    print(len(els), "boxes")


if __name__ == "__main__":
    main()
