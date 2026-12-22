"""Phase 2 assets: relics, gadgets and stones, runes and portal textures, ability icons, Mirror Dimension, loot chests.

Usage: python tools/gen_phase2_assets.py
"""
import math

from gen_hero_assets import ASSETS, TEX, Icon, dump
from gen_placeholder_textures import CLEAR, PAL, ROOT, rgba, write_png
from gen_suit_textures import noise, shade

DATA = ROOT / "src" / "main" / "resources" / "data" / "mcu"
STONES, MYSTIC = PAL["infinity_stones"], PAL["mystic_arts"]


class Sprite(Icon):
    """Same primitives as an ability icon, on a transparent background and with a dark outline."""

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


def items():
    brass, dark, steel, black = "#C99A3F", "#7A5820", "#8E969E", "#2A2D33"
    # Two-finger ring: two loops under a bar engraved with runes
    s = Sprite().disc(11, 21, 6.5, brass, 4).disc(21, 21, 6.5, brass, 4).poly([(4, 8), (28, 8), (28, 15), (4, 15)], brass)
    for x in (8, 13, 18, 23):
        s.line(x, 10, x + 1.5, 13, 1.2, dark)
    s.save("sling_ring")
    # Eye of Agamotto: open brass eye, green stone
    Sprite().line(4, 2, 12, 10, 1.6, dark).line(28, 2, 20, 10, 1.6, dark).disc(16, 19, 11.5, brass).disc(16, 19, 9.5, dark) \
        .poly([(6, 19), (16, 11), (26, 19), (16, 27)], brass).disc(16, 19, 5, "#0F5A38").disc(16, 19, 4, STONES["time"]) \
        .disc(15, 18, 1.8, "#C8FFE4").save("eye_of_agamotto")
    # S.H.I.E.L.D. badge: leather wallet with a round eagle
    Sprite().poly([(4, 4), (28, 4), (28, 28), (4, 28)], black).poly([(6, 6), (26, 6), (26, 26), (6, 26)], "#3A3F48") \
        .disc(16, 16, 8.5, "#C9CED4").disc(16, 16, 7, black).poly([(16, 11), (22, 12), (18, 16), (17, 21), (15, 21), (14, 16), (10, 12)], "#C9CED4").save("shield_badge")
    # Widow's Bite: bracelet with charged cartridges
    s = Sprite().disc(16, 16, 12.5, black, 8)
    for i in range(10):
        a = i * math.pi / 5
        s.line(16 + 9 * math.cos(a), 16 + 9 * math.sin(a), 16 + 12 * math.cos(a), 16 + 12 * math.sin(a), 2, "#6FC4FF" if i % 2 else steel)
    s.poly([(11, 1), (21, 1), (21, 8), (11, 8)], steel).poly([(13, 3), (19, 3), (19, 6), (13, 6)], "#BFE8FF").save("widow_bite")
    # Grapple gun
    Sprite().poly([(3, 11), (21, 9), (21, 15), (12, 16), (11, 26), (5, 26), (7, 16), (3, 16)], black).poly([(6, 12), (18, 10.5), (18, 13), (6, 14)], steel) \
        .line(21, 12, 25, 12, 1.6, steel).line(25, 12, 29, 7, 1.8, "#C9CED4").line(25, 12, 30, 12, 1.8, "#C9CED4").line(25, 12, 29, 17, 1.8, "#C9CED4").save("grapple_gun")

    def orb(core, glow):
        s = Sprite().disc(16, 16, 12.5, "#6A6F78").disc(16, 16, 11, "#8E969E")
        s.poly([(4, 14), (28, 14), (28, 18), (4, 18)], black)
        for x in (8, 16, 24):
            s.line(x, 5 if x == 16 else 8, x, 13, 1.2, black).line(x, 19, x, 27 if x == 16 else 24, 1.2, black)
        s.disc(16, 16, 6, black).disc(16, 16, 4.5, core)
        return s.disc(15, 15, 1.8, glow)
    orb("#3A3F48", "#5A6068").save("containment_orb")
    orb(STONES["power"], "#E7C6FF").save("power_orb")
    # Aether vessel: glass flask holding a red fluid that never rests
    red = STONES["reality"]
    Sprite().poly([(9, 3), (23, 3), (23, 6), (9, 6)], steel).poly([(9, 26), (23, 26), (23, 29), (9, 29)], steel) \
        .poly([(10, 6), (22, 6), (22, 26), (10, 26)], "#4A0A14").disc(14, 12, 3.6, red).disc(18, 17, 4, red).disc(14, 22, 3.2, red) \
        .line(14, 12, 18, 17, 3, red).line(18, 17, 14, 22, 3, red).disc(17, 16, 1.4, "#FF8A96").disc(13, 11, 1.2, "#FF8A96").save("aether_vessel")

    def stone(colour, light, name):
        c = rgba(colour)
        Sprite().poly([(16, 4), (25, 11), (24, 23), (16, 28), (8, 23), (7, 11)], c).poly([(16, 4), (25, 11), (16, 13), (7, 11)], shade(c, 1.45)) \
            .poly([(7, 11), (16, 13), (16, 28), (8, 23)], shade(c, 0.75)).poly([(12, 13), (16, 10), (20, 13), (16, 18)], light).save(name)
    stone(STONES["power"], "#F0DCFF", "power_stone")
    stone(red, "#FFC2C8", "reality_stone")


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


# ------------------------------------------------------------------------------------------------ ability icons
def icons():
    myst, agent, iron = "#3A2410", "#20262E", "#4A1015"
    amber, pale, white, red, steel = "#FFB12E", "#FFE3A0", "#FFFFFF", "#E0243C", "#8E969E"

    def rune(i, cx, cy, r, colour=amber):
        i.disc(cx, cy, r, colour, r - 1.3).disc(cx, cy, r * 0.62, colour, r * 0.62 - 1)
        for k in range(4):
            a, b = k * math.pi / 2, (k + 1) * math.pi / 2
            i.line(cx + r * math.cos(a), cy + r * math.sin(a), cx + r * math.cos(b), cy + r * math.sin(b), 1.1, colour)
        return i
    rune(Icon(myst), 9, 23, 7).line(11, 21, 29, 4, 4, amber).line(11, 21, 29, 4, 1.6, white).save("eldritch_bolt")
    w = Icon(myst)
    pts = [(4 + 24 * t / 14, 16 + 10 * math.sin(t / 14 * 6.6) * (1 - t / 28)) for t in range(15)]
    for a, b in zip(pts, pts[1:]):
        w.line(*a, *b, 3, amber).line(*a, *b, 1.1, pale)
    w.save("eldritch_whip")
    rune(rune(Icon(myst), 16, 16, 14), 16, 16, 6, pale).save("mandala_shield")
    Icon(myst).disc(16, 16, 11, "#6FB7E8").poly([(5, 20), (12, 13), (17, 19), (21, 15), (27, 20), (23, 26), (10, 26)], "#4E8A4A") \
        .disc(16, 16, 13.5, amber, 10.5).rays(16, 16, 13, 16, 14, 1.4, pale, 0.2).save("sling_portal")
    Icon(myst).poly([(16, 29), (8, 16), (24, 16)], amber).disc(16, 12, 9, amber).disc(16, 12, 4.5, myst).save("sling_mark")
    Icon(myst).disc(16, 16, 12, amber, 10.6).line(2, 16, 30, 16, 1.6, pale).line(16, 2, 16, 30, 1.6, pale).disc(16, 16, 4.5, amber).disc(16, 16, 2, white).save("portal_coordinates")
    Icon("#26313E").poly([(16, 2), (28, 12), (22, 29), (8, 27), (4, 11)], "#8FA3B8").poly([(16, 2), (18, 16), (4, 11)], "#C6D6E6") \
        .poly([(28, 12), (18, 16), (22, 29)], "#5E7388").line(16, 2, 18, 16, 1, white).line(18, 16, 4, 11, 1, white).line(18, 16, 22, 29, 1, white).line(18, 16, 28, 12, 1, white).line(18, 16, 8, 27, 1, white).save("mirror_dimension")
    Icon("#0E3526").disc(16, 16, 13, "#38E8B0", 11).line(16, 16, 16, 7, 2, white).line(16, 16, 22, 19, 2, white).disc(16, 16, 2.2, white) \
        .rays(16, 16, 9, 11, 12, 1.2, "#38E8B0").save("time_stop")
    rune(Icon(myst).rays(16, 16, 9, 16, 16, 2, pale), 16, 16, 9).save("rune_nova")
    Icon(myst).disc(16, 8, 4, steel).poly([(11, 13), (21, 13), (19, 29), (13, 29)], steel).line(5, 14, 27, 19, 2.4, red).line(5, 20, 27, 24, 2.4, red).line(27, 13, 5, 25, 2.4, red).save("crimson_bands")
    rune(Icon(myst).line(3, 16, 29, 16, 2, pale), 16, 16, 9).disc(3, 16, 3, white).disc(29, 16, 3, white).save("spell_weaving")
    Icon(myst).disc(16, 10, 5, pale).poly([(6, 28), (9, 17), (23, 17), (26, 28)], pale).disc(16, 21, 3, amber).disc(16, 16, 15, amber, 13.6).save("inner_focus")
    Icon(myst).poly([(12, 28), (10, 15), (13, 14), (14, 5), (17, 5), (17, 13), (20, 6), (23, 7), (21, 17), (22, 28)], pale).line(3, 8, 8, 12, 1.6, amber).line(2, 16, 7, 17, 1.6, amber).line(25, 14, 30, 11, 1.6, amber).save("quick_gestures")
    rune(Icon(myst), 16, 16, 14).star(16, 16, 9, white).save("eldritch_mastery")

    Icon(agent).disc(16, 9, 5, "#4A5562").poly([(6, 29), (9, 16), (23, 16), (26, 29)], "#4A5562").line(3, 29, 29, 3, 2.4, "#9AD8FF").save("stealth")
    Icon(agent).disc(11, 20, 8, steel, 5).bolt(14, 3, 1.75, "#6FC4FF").bolt(15.4, 6, 1.2, white).save("widow_bite")
    Icon(agent).line(4, 28, 21, 11, 1.8, steel).line(21, 11, 21, 3, 2.4, white).line(21, 11, 29, 11, 2.4, white).line(21, 11, 28, 4, 2.4, white).save("grapple")
    Icon(agent).poly([(16, 2), (20, 20), (16, 24), (12, 20)], "#C9CED4").poly([(9, 21), (23, 21), (23, 24), (9, 24)], steel).line(16, 24, 16, 30, 3, "#5A4632").save("ambush")
    Icon(agent).disc(16, 16, 13, steel, 11).disc(16, 16, 8, steel, 6).disc(16, 16, 3, red).save("field_training")
    Icon(agent).poly([(8, 11), (24, 11), (24, 20), (20, 25), (10, 25), (8, 20)], steel).line(12, 11, 12, 17, 1, agent).line(16, 11, 16, 17, 1, agent).line(20, 11, 20, 17, 1, agent).rays(16, 17, 13, 16, 9, 1.6, white).save("combat_training")
    Icon("#2A1240").disc(12, 20, 7, STONES["power"]).disc(12, 20, 3.5, "#F0DCFF").poly([(16, 14), (31, 2), (31, 20), (18, 21)], "#A64DFF").poly([(17, 16), (31, 7), (31, 14)], "#F0DCFF").save("power_blast")
    Icon("#3A0810").disc(16, 16, 12, red, 10).line(6, 20, 13, 12, 2.6, red).line(13, 12, 19, 21, 2.6, red).line(19, 21, 26, 11, 2.6, red).disc(16, 16, 2.5, "#FFC2C8").save("reality_warp")
    Icon(iron).poly([(16, 3), (22, 8), (21, 13), (11, 13), (10, 8)], "#D8B46C").poly([(9, 16), (23, 16), (21, 27), (11, 27)], "#A01620").disc(16, 20, 2.4, "#BFF6FF") \
        .line(2, 9, 7, 12, 1.8, "#5FE6FF").line(30, 9, 25, 12, 1.8, "#5FE6FF").line(2, 24, 7, 22, 1.8, "#5FE6FF").line(30, 24, 25, 22, 1.8, "#5FE6FF").save("suit_call")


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
            "minecraft:visual/fog_start_distance": 12.0,
            "minecraft:visual/fog_end_distance": 72.0,
            "minecraft:visual/sky_color": "#5e7388"},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False,
        "has_skylight": True, "height": 384, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 384, "min_y": -64,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0})
    dump(DATA / "dimension" / "mirror.json", {"type": "mcu:mirror", "generator": {"type": "minecraft:flat", "settings": {
        "biome": "minecraft:the_void", "features": False, "lakes": False,
        "layers": [{"block": "minecraft:air", "height": 1}], "structure_overrides": []}}})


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
    chest("morag_vault", [[item("mcu:power_orb")]],
          [item("minecraft:prismarine_crystals", 5, 2, 6), item("minecraft:diamond", 2, 1, 2), item("mcu:raw_palladium", 4, 2, 5), item("mcu:raw_vibranium", 1)], (3, 5))
    chest("dark_monolith", [[item("mcu:reality_stone")]],
          [item("minecraft:redstone", 5, 4, 12), item("minecraft:obsidian", 4, 2, 5), item("mcu:raw_titanium", 4, 2, 6), item("minecraft:netherite_scrap", 1)], (3, 5))


if __name__ == "__main__":
    items()
    mandala()
    portal_textures()
    icons()
    mirror_dimension()
    loot()
    for name in ("mark42", "mark43", "cloak_of_levitation"):           # required by the armour material, never drawn
        dump(ASSETS / "equipment" / f"{name}.json", {"layers": {}})
    print("phase 2 assets written to", ASSETS)
