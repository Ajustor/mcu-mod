"""Synthetic bodies: skins of Vision, Ultron and his drones, Vision's cape, and the regeneration cradle with what lies in it.

Usage: python tools/gen_synth.py
"""
import math

from gen_asgard_world import unfold
from gen_hero_assets import ASSETS, TEX, box, dump, six, t
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade

PARTS = [("head", unfold(0, 0, 8, 8, 8)), ("body", unfold(16, 16, 8, 12, 4)), ("arm", unfold(40, 16, 4, 12, 4)), ("leg", unfold(0, 16, 4, 12, 4)),
         ("arm", unfold(32, 48, 4, 12, 4)), ("leg", unfold(16, 48, 4, 12, 4))]
CRIMSON, SUIT, GOLD, STONE = "#9C2436", "#24594F", "#D8A93F", "#FFD84A"
STEEL, SEAM, GLOW = "#8F969F", "#34383E", "#FF3A2C"


def skin(paint):
    def px(x, y):
        for name, at in PARTS:
            hit = at(x, y)
            if hit:
                return paint(name, *hit, x, y)
        return CLEAR
    return px


def vision(part, face, i, j, x, y):
    def flesh(k=1.0):                                   # fine plates under the skin
        return shade(rgba(CRIMSON), k * (0.94 + 0.12 * noise(x, y, 4)))

    def cloth(k=1.0):
        return shade(rgba(SUIT), k * (0.9 + 0.16 * noise(x, y, 7) + (0.08 if (x + y) % 4 == 0 else 0)))
    if part == "head":
        if face == "front":
            if j in (1, 2) and i in (3, 4):
                return shade(rgba(STONE), 1.12 if j == 1 else 0.95)
            if j == 4 and i in (1, 2, 5, 6):
                return rgba("#EAF6FF") if i in (1, 6) else rgba("#6FB4E8")
            if j == 3 and i in (1, 2, 5, 6) or j == 6 and i in (3, 4):
                return flesh(0.68)
            if i in (0, 7) and j > 1 or j in (0, 3) and i in (3, 4):
                return shade(rgba("#A9B3BC"), 0.9 + 0.1 * noise(x, y, 2))   # silver lines
            return flesh(1.06 if j in (5, 7) else 1.0)
        if face in ("left", "right") and (j == 3 or i == 3 and j > 3):
            return shade(rgba("#A9B3BC"), 0.88)
        return flesh(0.92 if face != "top" else 1.02)
    if part == "body":
        if face == "front" and (abs(i - 3.5) + abs(j - 3) in (2.5, 3) or j < 7 and abs(abs(i - 3.5) - (3.5 - j * 0.5)) < 0.3):
            return shade(rgba(GOLD), 1.0 + 0.1 * noise(x, y, 3))
        if j in (9, 10):
            return shade(rgba(GOLD), 0.95 if j == 9 else 0.7)
        if j == 0:
            return shade(rgba(GOLD), 0.85)
        return cloth(0.8 if face in ("left", "right") else 1.0)
    if part == "arm":
        if j >= 9 or face == "bottom":
            return flesh()
        if j in (3, 8):
            return shade(rgba(GOLD), 0.95)
        return flesh(0.9) if 4 <= j <= 7 and i in (1, 2) else cloth()
    if j == 7 or face == "front" and i in (1, 2) and j < 3:
        return shade(rgba(GOLD), 0.9)
    return shade(rgba(CRIMSON), 0.8 + 0.12 * noise(x, y, 5)) if j > 7 else cloth(0.92)


def robot(metal, seam, glow, core):
    def paint(part, face, i, j, x, y):
        def plate(k=1.0):
            return shade(rgba(metal), k * (0.92 + 0.14 * noise(x, y, 5) + 0.1 * math.cos((x + y * 0.5) * 0.7)))

        def line(k=1.0):
            return shade(rgba(seam), k * (0.9 + 0.2 * noise(x, y, 6)))
        if part == "head":
            if face == "front":
                if j == 3 and i in (1, 2, 5, 6) or j == 4 and i in (2, 5):
                    return shade(rgba(glow), 1.25 if j == 3 else 0.85)
                if j == 6 and 2 <= i <= 5:
                    return shade(rgba(glow), 0.55) if i in (3, 4) else line()
                if j == 2 and i not in (3, 4) or i in (0, 7) and j > 3 or j == 5 and i in (1, 6) or j == 7 and i in (2, 5):
                    return line()
                return plate(1.12 if j < 2 else 1.0)
            if face == "top" and i in (3, 4) or face in ("left", "right") and (j in (2, 5) or i == 4):
                return line()
            return plate()
        if part == "body":
            if face == "front" and abs(i - 3.5) + abs(j - 3.5) < 1.6:
                return shade(rgba(core), 1.2)
            if face == "front" and (abs(i - 3.5) + abs(j - 3.5) < 2.8 or j in (6, 9) or j > 6 and i in (3, 4)):
                return line()
            if face == "back" and i in (3, 4) or j == 11:
                return line()
            return plate(1.08 if j < 6 else 0.82)
        if j in (0, 5, 9) or face in ("left", "right") and i == 1 and j % 3 == 1:
            return line()
        if part == "arm" and (j == 11 and i in (1, 2) or face == "bottom" and i in (1, 2)):
            return shade(rgba(glow), 0.7)
        return plate(0.95 if part == "leg" else 1.05)
    return paint


def cape(x, y):
    hit = unfold(0, 0, 12, 21, 1)(x, y)
    if not hit:
        return CLEAR
    face, i, j = hit
    fold = 0.86 + 0.14 * math.cos(i * 1.3 + 0.4 * math.sin(j * 0.4))
    return shade(rgba("#E2B94C"), fold * (0.92 + 0.12 * noise(x, y, 9)) * (0.78 if j > 19 or i in (0, 11) else 1.0) * (0.8 if face == "front" else 1.0))


# ------------------------------------------------------------------------------------------------ the cradle
def cradle():
    def shell(x, y):                                    # white panels, thin dark joints
        c = shade(rgba("#D9DEE4"), 0.95 + 0.06 * noise(x, y, 3))
        return shade(c, 0.62) if x in (0, 15) or y in (0, 15) else shade(c, 0.8) if y == 8 or x == 5 else c

    def dark(x, y):
        c = shade(rgba("#3A424C"), 0.9 + 0.2 * noise(x, y, 5))
        return shade(rgba("#5CD8FF"), 1.0) if y in (3, 12) and x % 5 == 2 else shade(c, 0.7) if x % 8 == 0 else c

    def glass(x, y):
        return (150, 220, 245, 120) if x in (0, 15) or y in (0, 15) or (x - y) % 11 == 0 else (120, 200, 235, 46)

    def gel(x, y):
        return shade(rgba("#4FC3DC"), 0.85 + 0.25 * noise(x // 2, y // 2, 8))
    for name, draw in (("shell", shell), ("dark", dark), ("glass", glass), ("gel", gel)):
        write_png(TEX / "block" / f"cradle_{name}.png", 16, 16, draw)
    # Pieces of the skins, for whoever lies there.
    for who, paint in (("vision", vision), ("ultron", robot(STEEL, SEAM, GLOW, GLOW))):
        for name, w, h in (("head", 8, 8), ("body", 8, 12), ("arm", 4, 12), ("leg", 4, 12)):
            def px(x, y, name=name, w=w, h=h, paint=paint, who=who):
                i, j = x * w // 16, y * h // 16
                dead = who == "vision" and name == "head" and j in (1, 2) and i in (3, 4)
                return shade(paint(name, "front", i, j, i + 3, j + 5), 0.35 if dead else 1.0)
            write_png(TEX / "block" / f"cradle_{who}_{name}.png", 16, 16, px)
    write_png(TEX / "block" / "cradle_stone.png", 16, 16, lambda x, y: shade(rgba(STONE), 1.35 - 0.05 * math.hypot(x - 7.5, y - 7.5)))

    s, d, g, q = six((0, 0, 16, 16), "#shell"), six((0, 0, 16, 16), "#dark"), six((0, 0, 16, 16), "#glass"), six((0, 0, 16, 16), "#gel")
    # Facing north: the feet at z 0..16, the head on the block to the north (z of its own 0..16, open towards the south).
    foot = [box(1, 0, 0, 15, 3, 14, d), box(0, 3, 0, 16, 5, 16, s), box(0, 5, 0, 1.5, 9, 16, s), box(14.5, 5, 0, 16, 9, 16, s), box(1.5, 5, 14.5, 14.5, 9, 16, s),
            box(1.5, 5, 0, 14.5, 5.6, 14.5, q)]
    head = [box(1, 0, 2, 15, 3, 16, d), box(0, 3, 0, 16, 5, 16, s), box(0, 5, 0, 1.5, 9, 16, s), box(14.5, 5, 0, 16, 9, 16, s), box(1.5, 5, 0, 14.5, 10, 2, s),
            box(1.5, 5, 2, 14.5, 5.6, 16, q), box(5, 10, 0, 11, 12.5, 1.6, d)]

    def lid(z1, z2):
        faces = {side: ((0, 0, 16, 16), "#glass") for side in ("up", "east", "west")}
        return {"from": [1, 9, z1], "to": [15, 12.6, z2], "faces": {k: {"uv": list(v[0]), "texture": v[1]} for k, v in faces.items()}}

    def limb(x1, y1, z1, x2, y2, z2, name):             # its front seen from above, the head to the north
        side = {f: {"uv": [0, 0, 16, 16], "texture": f"#{name}"} for f in ("east", "west", "north", "south")}
        return {"from": [x1, y1, z1], "to": [x2, y2, z2], "faces": {"up": {"uv": [0, 0, 16, 16], "texture": f"#{name}"}, **side}}
    # 24 units from head to toe.
    lying = {"foot": [limb(4.4, 5.6, 1, 7.9, 8.2, 12, "leg"), limb(8.1, 5.6, 1, 11.6, 8.2, 12, "leg")],
             "head": [limb(4.4, 5.6, 9, 11.6, 8.6, 16, "body"), limb(1.8, 5.6, 9.2, 4.3, 8.2, 16, "arm"), limb(11.7, 5.6, 9.2, 14.2, 8.2, 16, "arm"),
                      limb(5, 5.6, 2.8, 11, 9, 8.8, "head")]}
    base = {k: f"mcu:block/cradle_{k}" for k in ("shell", "dark", "glass", "gel")}
    for part, frame in (("foot", foot), ("head", head)):
        for content in range(4):
            who = None if content == 0 else "ultron" if content == 3 else "vision"
            parts, textures = list(frame), {"particle": base["shell"], **base}
            if who:
                parts += lying[part]
                textures.update({n: f"mcu:block/cradle_{who}_{n}" for n in ("head", "body", "arm", "leg")})
            if content == 2 and part == "head":
                stone = box(7.3, 8.9, 3.9, 8.7, 9.5, 5.3, six((0, 0, 16, 16), "#stone"))
                stone["light_emission"] = 15
                parts.append(stone)
                textures["stone"] = "mcu:block/cradle_stone"
            parts.append(lid(0, 14.5) if part == "foot" else lid(2, 16))
            dump(ASSETS / "models" / "block" / f"regeneration_cradle_{part}_{content}.json", {"parent": "minecraft:block/block", "ambientocclusion": False,
                                                                                              "textures": textures, "elements": parts})
    # In the hand: both halves, smaller.
    both = [{**e, "from": [e["from"][0] / 2 + 4, e["from"][1] / 2 + 4, e["from"][2] / 2 + shift], "to": [e["to"][0] / 2 + 4, e["to"][1] / 2 + 4, e["to"][2] / 2 + shift]}
            for shift, half in ((8, foot + [lid(0, 14.5)]), (0, head + [lid(2, 16)])) for e in half]
    dump(ASSETS / "models" / "item" / "regeneration_cradle.json", {"textures": {"particle": base["shell"], **base}, "elements": both, "gui_light": "side", "display": {
        "gui": t([30, 225, 0], [0, 1.5, 0], 0.95), "ground": t([0, 0, 0], [0, 3, 0], 0.5), "fixed": t([0, 90, 0], [0, 0, 0], 0.9),
        "thirdperson_righthand": t([75, 45, 0], [0, 2.5, 0], 0.55), "firstperson_righthand": t([0, 45, 0], [0, 2, 0], 0.6)}})


if __name__ == "__main__":
    for file, paint in (("vision", vision), ("ultron", robot(STEEL, SEAM, GLOW, GLOW)), ("drone", robot("#5E6670", "#22262C", GLOW, "#FF7A3A"))):
        write_png(TEX / "entity" / "synth" / f"{file}.png", 64, 64, skin(paint))
    write_png(TEX / "entity" / "synth" / "cape.png", 32, 32, cape)
    cradle()
    print("synthetic bodies written to", ASSETS)
