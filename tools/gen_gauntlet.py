"""The Infinity Gauntlet: its six gems on the flat icon, and the glove one sees on the hand.

Usage: python tools/gen_gauntlet.py
"""
import math

from gen_hero_assets import ASSETS, TEX, box, dump, six, t
from gen_placeholder_textures import CLEAR, rgba, write_png
from gen_suit_textures import noise, shade

# name: colour, place on the 32 x 32 icon, half size there, place on the glove (middle x, middle z), half size there.
# Four on the knuckles, one on the thumb, the great one on the back of the hand.
GEMS = {
    "space": ("#3A86FF", (10.5, 14.5), 1.5, (7.3, 7.7), 0.55), "mind": ("#FFD23F", (15, 20.5), 2.5, (8, 10.6), 1.15), "reality": ("#E0243C", (15, 13.5), 1.5, (8.7, 7.7), 0.55),
    "power": ("#A64DFF", (19.5, 14.5), 1.5, (10.1, 7.7), 0.55), "time": ("#2FE07A", (24.5, 17), 1.5, None, 0.5), "soul": ("#FF8A1F", (6.5, 15.5), 1.5, (5.9, 7.7), 0.55)}


def main():
    def gold(x, y):                                 # plates over plates, engraved
        c = shade(rgba("#D49A2E"), 0.9 + 0.16 * noise(x, y, 51) + 0.1 * math.cos((x - y) * 0.6))
        return shade(c, 0.62) if y % 5 == 4 else shade(c, 1.22) if y % 5 == 0 else shade(c, 0.85) if (x + y // 5 * 3) % 7 == 0 else c

    def dark(x, y):
        return shade(rgba("#7A5118"), 0.85 + 0.3 * noise(x, y, 52))
    for name, draw in (("gold", gold), ("dark", dark)):
        write_png(TEX / "item" / f"infinity_gauntlet_{name}.png", 16, 16, draw)
    display = {"thirdperson_righthand": t([0, 0, 0], [0, 0, 0], 1.06), "thirdperson_lefthand": t([0, 0, 0], [0, 0, 0], 1.06),
               "firstperson_righthand": t([22, 12, 0], [-1.5, 3.4, -1.5], 0.9), "firstperson_lefthand": t([22, -12, 0], [-1.5, 3.4, -1.5], 0.9)}
    g, d = six((0, 0, 16, 16), "#gold"), six((0, 0, 16, 16), "#dark")
    glove = [box(5.3, 3.3, 7, 10.7, 8.7, 13, g), box(4.8, 2.8, 12.4, 11.2, 9.2, 14, d), box(4.9, 2.9, 14, 11.1, 9.1, 18.4, g), box(4.5, 2.5, 18, 11.5, 9.5, 19, g)]
    glove += [box(5.4 + i * 1.32, 4.2, 5.6, 6.6 + i * 1.32, 8.5, 7, g if i % 2 else d) for i in range(4)]   # the closed fingers
    glove += [box(3.9, 5, 7.6, 5.3, 7.4, 11, d)]                                                          # the thumb
    paths = {"particle": "mcu:item/infinity_gauntlet_gold", "gold": "mcu:item/infinity_gauntlet_gold", "dark": "mcu:item/infinity_gauntlet_dark"}
    dump(ASSETS / "models" / "item" / "infinity_gauntlet_worn.json", {"textures": paths, "elements": glove, "display": display})
    for name, (colour, (cx, cy), r, place, half) in GEMS.items():
        def facet(x, y, colour=colour):
            k = 1.35 - 0.09 * (x + y) / 2 + 0.12 * noise(x, y, 53)
            return shade(rgba(colour), k)

        def flat(x, y, cx=cx, cy=cy, r=r, colour=colour):
            dx, dy = abs(x + 0.5 - cx), abs(y + 0.5 - cy)
            if dx + dy > r + 1.1 or max(dx, dy) > r + 0.5:
                return CLEAR
            if dx + dy > r + 0.2 and r > 2:
                return shade(rgba(colour), 0.6)
            return (255, 255, 255, 255) if x + 0.5 < cx and y + 0.5 < cy and dx + dy < r else shade(rgba(colour), 1.15 - 0.12 * (x - cx + y - cy))
        write_png(TEX / "item" / f"infinity_gem_{name}.png", 16, 16, facet)
        write_png(TEX / "item" / f"infinity_gauntlet_{name}.png", 32, 32, flat)
        dump(ASSETS / "models" / "item" / f"infinity_gauntlet_{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"mcu:item/infinity_gauntlet_{name}"}})
        face = six((0, 0, 16, 16), "#gem")
        gem = box(3.5, 5.7, 8.6, 4, 6.7, 9.6, face) if place is None else box(place[0] - half, 8.6, place[1] - half, place[0] + half, 9.1 + half * 0.3, place[1] + half, face)
        gem["light_emission"] = 15
        dump(ASSETS / "models" / "item" / f"infinity_gauntlet_worn_{name}.json",
             {"textures": {"particle": f"mcu:item/infinity_gem_{name}", "gem": f"mcu:item/infinity_gem_{name}"}, "elements": [gem], "display": display})

    # On the hand of the Mark 85 (SuitLimbsLayer): a stone, tinted by the game, and its socket.
    def stone(x, y):
        edge = min(x, y, 7 - x, 7 - y)
        k = 255 if edge > 1 or x + y < 7 else 205 if edge else 170
        return (k, k, k, 255)

    def socket(x, y):
        return shade(rgba("#4B3A36"), 1.15 if x + y < 7 else 0.8)
    write_png(TEX / "entity" / "suit" / "mark85_gem.png", 8, 8, stone)
    write_png(TEX / "entity" / "suit" / "mark85_socket.png", 8, 8, socket)


if __name__ == "__main__":
    main()
    print("gauntlet written to", ASSETS)
