"""Phase 2 assets: badge, runes and portal textures, Mirror Dimension, loot chests.

Usage: python tools/gen_phase2_assets.py
"""
import math

import numpy as np
from PIL import Image

from gen_asgard_world import clouds, smooth
from gen_hero_assets import ASSETS, TEX, Icon, dump
from gen_placeholder_textures import CLEAR, PAL, ROOT, rgba, write_png
from gen_suit_textures import noise, shade

DATA = ROOT / "src" / "main" / "resources" / "data" / "mcu"
STONES, MYSTIC = PAL["infinity_stones"], PAL["mystic_arts"]


class Sprite(Icon):
    """Same primitives as Icon, on a transparent background and with a dark outline."""

    def __init__(self):
        super().__init__("#000000")

    def save(self, name):
        def at(x, y):
            for inside, colour in reversed(self.ops):
                if inside(x + 0.5, y + 0.5):
                    return colour
            return None

        def px(x, y):
            c = at(x, y)
            if c:
                return shade(c, 1.12 - 0.3 * (y / 32) + 0.04 * noise(x, y, 3))
            near = any(at(x + i, y + j) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            return (24, 20, 26, 255) if near else CLEAR
        write_png(TEX / "item" / f"{name}.png", 32, 32, px)


def badge():
    """S.H.I.E.L.D. badge: leather wallet with a round eagle."""
    black = "#2A2D33"
    Sprite().poly([(4, 4), (28, 4), (28, 28), (4, 28)], black).poly([(6, 6), (26, 6), (26, 26), (6, 26)], "#3A3F48") \
        .disc(16, 16, 8.5, "#C9CED4").disc(16, 16, 7, black).poly([(16, 11), (22, 12), (18, 16), (17, 21), (15, 21), (14, 16), (10, 12)], "#C9CED4").save("shield_badge")


# ------------------------------------------------------------------------------------------------ runes and portals
def soft(d, width):
    return max(0.0, 1 - abs(d) / width)


def mandala():
    """White on transparent, tinted in game: rings, two crossed squares, a star of small discs, rune ticks."""
    n = 256

    def px(x, y):
        dx, dy = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
        r, a = math.hypot(dx, dy), math.atan2(dy, dx)
        if r > 1:
            return CLEAR
        v = max(soft(r - 0.95, 0.022), soft(r - 0.83, 0.014), soft(r - 0.5, 0.016), soft(r - 0.2, 0.014))
        for k in range(2):                                              # crossed squares
            b = (a + k * math.pi / 4) % (math.pi / 2) - math.pi / 4
            v = max(v, soft(r * math.cos(b) - 0.585, 0.014))
        for k in range(8):                                              # small discs on the middle ring
            t = k * math.pi / 4 + math.pi / 8
            v = max(v, soft(math.hypot(dx - 0.665 * math.cos(t), dy - 0.665 * math.sin(t)) - 0.075, 0.014))
        b = (a % (math.pi / 3)) - math.pi / 6                             # inner star
        v = max(v, soft(r * math.cos(b) - 0.36, 0.014))
        if 0.86 < r < 0.92:                                             # runes between the outer rings
            i = int((a + math.pi) / (2 * math.pi) * 96)
            v = max(v, 0.9 if (i * 7 + i // 3) % 5 < 2 else 0)
        glow = 0.10 * (1 - r)
        return (255, 255, 255, int(255 * min(1, v ** 0.8 + glow))) if v + glow > 0.02 else CLEAR
    write_png(TEX / "entity" / "mandala.png", n, n, px)


def portal_textures():
    n = 256

    def ring(x, y):
        """Circle at 78 % of the half side, sparks thrown off tangentially in the margin."""
        dx, dy = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
        r, a = math.hypot(dx, dy), math.atan2(dy, dx)
        core = soft(r - 0.78, 0.035)
        halo = 0.35 * soft(r - 0.78, 0.11)
        spark = 0.0
        if r > 0.78:
            swept = a - (r - 0.78) * 3.2                                # curved like a grinding wheel
            i = int((swept + 4 * math.pi) / (2 * math.pi) * 150)
            length = 0.05 + 0.17 * (((i * 7919) % 101) / 100) ** 2
            if (i * 31) % 3 and r - 0.78 < length:
                spark = 1 - (r - 0.78) / length
        v = min(1, max(core, halo, spark))
        return (255, 255, 255, int(255 * v)) if v > 0.02 else CLEAR
    write_png(TEX / "entity" / "portal_ring.png", n, n, ring)

    # Smoke of the Space Stone: a thick torn ring, clear in the middle.
    size = np.arange(n) / n * 2 - 1
    u, v = np.meshgrid(size, size)
    r, a = np.hypot(u, v), np.arctan2(v, u)
    d = np.stack([np.cos(a) * 1.4, np.sin(a) * 1.4, r * 2.6], -1)
    puffs, wisps = clouds(d * 1.7, 71), clouds(d * 4.2 + 9, 83)
    edge = 0.7 + 0.30 * (puffs - 0.5) + 0.12 * (wisps - 0.5)
    body = smooth(0.62, 0.72, r) * (1 - smooth(edge + 0.02, edge + 0.2, r)) * (1 - smooth(0.86, 0.98, r))
    alpha = np.clip(body * (0.55 + 0.9 * wisps), 0, 1)
    light = 0.62 + 0.38 * puffs + 0.25 * (1 - smooth(0.68, 0.8, r))
    Image.fromarray(np.dstack([np.clip(light * 255, 0, 255)] * 3 + [alpha * 255]).astype(np.uint8)).save(TEX / "entity" / "portal_smoke.png", optimize=True)

    def swirl(x, y):
        dx, dy = (x + 0.5) / 64 - 1, (y + 0.5) / 64 - 1
        r, a = math.hypot(dx, dy), math.atan2(dy, dx)
        arms = 0.5 + 0.5 * math.sin(a * 3 + r * 9)
        k = 0.25 + 0.55 * arms * r + 0.5 * max(0, 1 - r * 2.2)
        return (min(255, int(255 * k)), int(150 * k * k + 20 * k), int(40 * k * k), 255)
    write_png(TEX / "entity" / "portal_swirl.png", 128, 128, swirl)

    def frame(x, y):
        return shade(rgba("#1C1E22"), 1 + 0.2 * noise(x, y, 12) + (0.5 if (x + y) % 8 == 0 else 0))
    # The inner layer only: the hat overlay stays empty.
    write_png(TEX / "entity" / "suit_sentry.png", 64, 64, lambda x, y: CLEAR if x >= 32 and y < 16 else frame(x, y))


# ------------------------------------------------------------------------------------------------ data
def mirror_dimension():
    """Same height as the overworld (chunks are copied 1:1), empty, cold fog, nothing spawns."""
    no_sleep = {"translate": "block.minecraft.bed.no_sleep"}
    dump(DATA / "dimension_type" / "mirror.json", {
        "ambient_light": 0.15,
        "attributes": {
            "minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never", "error_message": no_sleep},
            "minecraft:gameplay/respawn_anchor_works": False,
            "minecraft:visual/ambient_light_color": "#1a2430",
            "minecraft:visual/cloud_color": "#668fa3b8",
            "minecraft:visual/cloud_height": 192.33,
            "minecraft:visual/fog_color": MYSTIC["mirror_dimension"].lower(),
            "minecraft:visual/fog_start_distance": 32.0,
            "minecraft:visual/fog_end_distance": 192.0,
            "minecraft:visual/sky_color": "#5e7388"},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False,
        "has_skylight": True, "height": 384, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 384, "min_y": -64,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0})


def loot():
    def item(name, weight=1, low=None, high=None):
        e = {"type": "minecraft:item", "name": name, "weight": weight}
        if low:
            e["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}
        return e

    def chest(name, treasures, filler, rolls):
        pools = [{"rolls": 1, "entries": entries} for entries in treasures]
        pools.append({"rolls": {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]}, "entries": filler})
        dump(DATA / "loot_table" / "chests" / f"{name}.json", {"type": "minecraft:chest", "pools": pools})
    # The ring always; one relic out of two, so that a second sanctum is worth finding.
    chest("sanctum", [[item("mcu:sling_ring")], [item("mcu:eye_of_agamotto"), item("mcu:cloak_of_levitation_chestplate")]],
          [item("minecraft:book", 6, 1, 4), item("minecraft:ender_pearl", 4, 1, 3), item("minecraft:amethyst_shard", 5, 2, 6), item("minecraft:gold_ingot", 4, 1, 4)], (3, 6))
    chest("morag_vault", [[item("mcu:power_orb")], [{**item("mcu:groot_branch"), "modifier": {"type": "minecraft:set_count", "count": 2}}]],
          [item("minecraft:prismarine_crystals", 5, 2, 6), item("minecraft:diamond", 2, 1, 2), item("mcu:raw_palladium", 4, 2, 5), item("mcu:raw_vibranium", 1)], (3, 5))
    chest("dark_monolith", [[item("mcu:reality_stone")]],
          [item("minecraft:redstone", 5, 4, 12), item("minecraft:obsidian", 4, 2, 5), item("mcu:raw_titanium", 4, 2, 6), item("minecraft:netherite_scrap", 1)], (3, 5))

    chest("hydra_base", [[item("mcu:loki_scepter")]],
          [item("minecraft:iron_ingot", 6, 3, 8), item("minecraft:redstone", 5, 4, 12), item("minecraft:arrow", 4, 4, 16), item("mcu:raw_titanium", 4, 2, 6),
           item("minecraft:emerald", 3, 1, 4), item("mcu:raw_vibranium", 1, 1, 2)], (4, 7))


if __name__ == "__main__":
    badge()
    mandala()
    portal_textures()
    mirror_dimension()
    loot()
    print("phase 2 assets written to", ASSETS)
