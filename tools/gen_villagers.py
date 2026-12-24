"""The villagers of the mod: clothes, job blocks, and what they buy and sell.

Trades are data packs since 26.3: data/mcu/villager_trade, their tags and trade_set, one per level.
Usage: python tools/gen_villagers.py
"""
import json
import math

from gen_hero_assets import ASSETS, TEX, Icon, dump
from gen_placeholder_textures import CLEAR, ROOT, rgba, write_png
from gen_shield_model import box
from gen_suit_textures import noise, shade

DATA = ROOT / "src" / "main" / "resources" / "data"
GEM = "minecraft:emerald"

# (wanted, count, given, count, uses, experience[, second thing wanted])
TRADES = {
    "mystic_master": [
        [(GEM, 24, "mcu:mystic_tome", 1, 3, 2, "minecraft:book"), ("minecraft:amethyst_shard", 8, GEM, 1, 16, 2)],
        [("minecraft:lapis_lazuli", 12, GEM, 1, 12, 10), (GEM, 3, "minecraft:experience_bottle", 1, 12, 5)],
        [(GEM, 36, "mcu:sling_ring", 1, 2, 20), ("minecraft:ender_pearl", 2, GEM, 1, 12, 15)],
        [(GEM, 5, "minecraft:ender_pearl", 1, 12, 15), (GEM, 22, "mcu:mystic_robes_boots", 1, 3, 15)],
        [(GEM, 34, "mcu:mystic_robes_chestplate", 1, 3, 30), (GEM, 28, "mcu:mystic_robes_leggings", 1, 3, 30)],
    ],
    "stark_engineer": [
        [("minecraft:iron_ingot", 6, GEM, 1, 12, 2), (GEM, 6, "mcu:raw_palladium", 1, 8, 2)],
        [("minecraft:redstone", 16, GEM, 1, 12, 10), (GEM, 5, "mcu:raw_titanium", 1, 8, 5)],
        [("minecraft:copper_ingot", 16, GEM, 1, 12, 15), (GEM, 14, "mcu:gold_titanium_ingot", 1, 6, 12)],
        [("minecraft:diamond", 1, GEM, 1, 12, 20), (GEM, 24, "mcu:repulsor_emitter", 1, 4, 18)],
        [("minecraft:quartz", 12, GEM, 1, 12, 30), (GEM, 48, "mcu:arc_reactor", 1, 2, 30)],
    ],
    "wakandan_trader": [
        [("minecraft:leather", 8, GEM, 1, 12, 2), (GEM, 3, "minecraft:golden_carrot", 3, 12, 2)],
        [("minecraft:gold_ingot", 3, GEM, 1, 12, 10), (GEM, 3, "minecraft:spectral_arrow", 8, 12, 5)],
        [("minecraft:obsidian", 6, GEM, 1, 12, 15), (GEM, 26, "mcu:raw_vibranium", 1, 2, 18)],
        [("minecraft:netherite_scrap", 1, GEM, 9, 6, 20), (GEM, 32, "mcu:heart_shaped_herb", 1, 1, 20)],
        [(GEM, 48, "mcu:vibranium_ingot", 1, 1, 30), (GEM, 12, "minecraft:golden_apple", 1, 4, 30)],
    ],
}


def stack(name, count):
    return {"id": name} if count == 1 else {"count": count, "id": name}


def trades():
    for job, levels in TRADES.items():
        for level, offers in enumerate(levels, 1):
            names = []
            for wanted, n, given, m, uses, xp, *more in offers:
                name = f"{job}/{level}/{wanted.split(':')[1]}_{given.split(':')[1]}"
                names.append(f"mcu:{name}")
                trade = {"gives": stack(given, m), "max_uses": uses, "reputation_discount": 0.05, "wants": stack(wanted, n), "xp": xp}
                if more:
                    trade["additional_wants"] = {"id": more[0]}
                dump(DATA / "mcu" / "villager_trade" / f"{name}.json", trade)
            dump(DATA / "mcu" / "tags" / "villager_trade" / job / f"level_{level}.json", {"values": names})
            dump(DATA / "mcu" / "trade_set" / job / f"level_{level}.json", {
                "amount": 2, "random_sequence": f"mcu:trade_set/{job}/level_{level}", "trades": f"#mcu:{job}/level_{level}"})
    dump(DATA / "minecraft" / "tags" / "point_of_interest_type" / "acquirable_job_site.json", {"values": [f"mcu:{job}" for job in TRADES]})


# ------------------------------------------------------------------------------------------------ clothes
# Villager layout, 64x64: head 8x10x8 at (0,0), hat the same at (32,0), body 8x12x6 at (16,20), sleeves 4x8x4 at (44,22),
# folded arms 8x4x4 at (40,38), robe 8x20x6 at (0,38).
def unfold(u, v, w, h, d):
    """Pixel -> (face, x, y) for a box of the model at that place of the texture."""
    def at(x, y):
        x, y = x - u, y - v
        if y < 0 or x < 0 or y >= d + h or x >= 2 * (w + d):
            return None
        if y < d:
            return ("top" if x < d + w else "bottom", (x - d) % w, y) if d <= x < d + 2 * w else None
        y -= d
        for name, start, wide in (("right", 0, d), ("front", d, w), ("left", d + w, d), ("back", 2 * d + w, w)):
            if start <= x < start + wide:
                return name, x - start, y
    return at


HAT, BODY, SLEEVE, ARMS, ROBE = unfold(32, 0, 8, 10, 8), unfold(16, 20, 8, 12, 6), unfold(44, 22, 4, 8, 4), unfold(40, 38, 8, 4, 4), unfold(0, 38, 8, 20, 6)


def cloth(colour, x, y, seed):
    return shade(rgba(colour), 0.92 + 0.1 * noise(x, y, seed) + (0.08 if x % 3 == 0 else 0))


def mystic(x, y):
    """Ochre robe crossed on the chest, dark red sash, gold hems."""
    for part in (ROBE, BODY):
        hit = part(x, y)
        if not hit:
            continue
        face, i, j = hit
        if face in ("top", "bottom"):
            return cloth("#B5641E", x, y, 3)
        if 9 <= j <= 11:
            return shade(rgba("#7A1E1E" if j != 10 else "#93302A"), 1 - 0.1 * (i % 2))
        if j >= 18:
            return rgba("#D9A83A" if j == 18 else "#8C5A1C")
        if face == "front":
            if j < 9 and abs(i - (1 + j * 0.72)) < 0.8:
                return rgba("#E0B24A")
            if j < 9 and i > 1 + j * 0.72:
                return cloth("#C97A2A", x, y, 3)
            if j > 11 and i in (3, 4):
                return cloth("#7A1E1E", x, y, 5)
        return cloth("#A9551A", x, y, 3)
    for part in (SLEEVE, ARMS):
        hit = part(x, y)
        if hit:
            return rgba("#D9A83A") if part is SLEEVE and hit[0] not in ("top", "bottom") and hit[2] == 7 else cloth("#A9551A", x, y, 4)
    hit = HAT(x, y)
    if hit and hit[0] not in ("top", "bottom") and hit[2] in (2, 3):
        return rgba("#E0B24A") if hit[0] == "front" and hit[1] in (3, 4) else rgba("#7A1E1E")
    return CLEAR


def stark(x, y):
    """Graphite overall with red shoulders, a reactor on the chest, goggles on the forehead."""
    hit = ROBE(x, y)
    if hit:
        face, i, j = hit
        if face in ("top", "bottom"):
            return cloth("#8E1D22", x, y, 7)
        if face == "front" and 3 <= j <= 6:
            r = math.hypot(i - 3.5, j - 4.5)
            if r < 0.9:
                return rgba("#F2FDFF")
            if r < 1.8:
                return rgba("#6FD8F5")
        if j < 3:
            return cloth("#A3242A", x, y, 7)
        if j == 10:
            return rgba("#D9A83A") if face == "front" and i in (3, 4) else rgba("#1B1D22")
        if face in ("front", "back") and i in (1, 6) and j < 10:
            return cloth("#1F2229", x, y, 7)
        if j > 10 and face in ("right", "left") and 12 <= j <= 15 and 1 <= i <= 4:
            return rgba("#4A505C") if j > 12 else rgba("#C4C9D3")
        return cloth("#343944", x, y, 7)
    for part in (SLEEVE, ARMS):
        hit = part(x, y)
        if hit:
            return cloth("#A3242A" if part is SLEEVE and hit[0] == "top" or hit[2] < 2 and part is SLEEVE else "#343944", x, y, 8)
    hit = HAT(x, y)
    if hit and hit[0] not in ("top", "bottom") and hit[2] in (1, 2, 3):
        if hit[0] == "front" and hit[1] not in (0, 7):
            return rgba("#6FD8F5") if hit[1] not in (3, 4) and hit[2] > 1 else rgba("#C98A2A")
        return rgba("#1B1D22") if hit[2] == 2 else CLEAR
    return CLEAR


def wakanda(x, y):
    """Black robe, violet woven bands, a silver collar of rings."""
    hit = ROBE(x, y)
    if hit:
        face, i, j = hit
        if face == "top":
            return rgba("#C4C9D3") if (i + hit[2]) % 2 else rgba("#8D94A3")
        if face == "bottom":
            return rgba("#17131F")
        if j < 4:
            return rgba("#D7DBE4" if j % 2 == 0 else "#7F8696")
        if j in (9, 16):
            return rgba("#A66BFF")
        if 10 <= j <= 12 or j in (17, 18):
            return rgba("#E3D2FF") if (i + j) % 4 == 0 else rgba("#5A2FA0")
        if face == "front" and i in (3, 4) and j > 4:
            return cloth("#2E2540", x, y, 9)
        return cloth("#1E1A2B", x, y, 9)
    for part in (SLEEVE, ARMS):
        hit = part(x, y)
        if hit:
            return rgba("#A66BFF") if part is SLEEVE and hit[0] not in ("top", "bottom") and hit[2] in (5, 7) else cloth("#1E1A2B", x, y, 9)
    hit = HAT(x, y)
    if hit:
        face, i, j = hit
        if face == "top" or face != "bottom" and j < 3:
            return rgba("#A66BFF") if face != "top" and j == 2 else cloth("#2A2140", x, y, 9)
    return CLEAR


# ------------------------------------------------------------------------------------------------ job blocks
def surface(name, paint):
    write_png(TEX / "block" / f"{name}.png", 16, 16, paint)


def faces(tex, uv=(0, 0, 16, 16), **other):
    return {f: (other.get(f, (uv, tex)) if isinstance(other.get(f), tuple) else (uv, tex)) for f in ("north", "south", "east", "west", "up", "down")}


def block(name, textures, elements, rotate=(30, 225, 0)):
    model = {"parent": "minecraft:block/block", "textures": {k: (v if ":" in v else f"mcu:block/{v}") for k, v in textures.items()}, "elements": elements}
    dump(ASSETS / "models" / "block" / f"{name}.json", model)


def glowing(element, light=12):
    element["light_emission"] = light
    return element


def blocks():
    wood = lambda x, y: shade(rgba("#4A2A18"), 0.85 + 0.25 * noise(x // 4, y, 21) + (0 if x % 4 else -0.22))
    surface("mystic_lectern_wood", wood)

    def mandala(x, y):
        r, a = math.hypot(x - 7.5, y - 7.5), math.atan2(y - 7.5, x - 7.5)
        if abs(r - 7) < 0.6 or abs(r - 4.6) < 0.5 or r < 1.2 or r < 7 and abs(math.sin(a * 4)) < 0.16:
            return rgba("#FFB347")
        return shade(rgba("#5C1F1B"), 0.9 + 0.2 * noise(x, y, 5))
    surface("mystic_lectern_top", mandala)

    def pages(x, y):
        if x in (7, 8):
            return rgba("#B79A6A")
        if 2 <= y <= 13 and y % 2 == 0 and x not in (0, 1, 6, 9, 14, 15) and noise(x, y, 8) > 0.25:
            return rgba("#C2691F")
        return shade(rgba("#EFDDB0"), 0.95 + 0.08 * noise(x, y, 4))
    surface("mystic_lectern_book", pages)
    w = lambda *b: box(*b, faces("#wood"))
    block("mystic_lectern", {"particle": "mystic_lectern_wood", "wood": "mystic_lectern_wood", "top": "mystic_lectern_top", "book": "mystic_lectern_book"}, [
        w(1, 0, 1, 15, 2, 15), w(5, 2, 5, 11, 10, 11), w(3, 2, 7, 5, 8, 9), w(11, 2, 7, 13, 8, 9),
        box(0, 10, 0, 16, 13, 16, {**faces("#wood", (0, 0, 16, 3)), "up": ((0, 0, 16, 16), "#top"), "down": ((0, 0, 16, 16), "#wood")}),
        glowing(box(3, 13, 4, 13, 14.2, 12, {**faces("#book", (0, 0, 16, 2)), "up": ((0, 0, 16, 16), "#book")}), 9)])

    def steel(x, y):
        if x in (0, 15) or y in (0, 15):
            return rgba("#23262D")
        if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
            return rgba("#C4C9D3")
        return shade(rgba("#4A505C"), 0.95 + 0.12 * noise(x // 5, y, 13))
    surface("stark_workbench_steel", steel)

    def bench(x, y):
        if x in (0, 15) or y in (0, 15):
            return rgba("#8E1D22")
        if x % 5 == 0 or y % 5 == 0:
            return rgba("#2F6F86")
        r = math.hypot(x - 7.5, y - 7.5)
        return rgba("#8FEBFF") if abs(r - 4) < 0.6 or r < 1.2 else rgba("#12313D")
    surface("stark_workbench_top", bench)

    def screen(x, y):
        if x in (0, 15) or y in (0, 15):
            return rgba("#1B1D22")
        # The outline of a suit, and figures beside it.
        suit = abs(x - 5) < 1.6 and 2 <= y <= 4 or abs(x - 5) < 3 and 5 <= y <= 6 or abs(x - 5) < 2 and 7 <= y <= 9 or 0.6 < abs(x - 5) < 2.1 and 10 <= y <= 13
        if suit:
            return rgba("#8FEBFF")
        if x >= 10 and x <= 13 and y % 2 == 0 and 3 <= y <= 12 and x - 10 <= (y * 7) % 4:
            return rgba("#D9A83A")
        return rgba("#0E2A35")
    surface("stark_workbench_screen", screen)
    s = lambda *b: box(*b, faces("#steel"))
    block("stark_workbench", {"particle": "stark_workbench_steel", "steel": "stark_workbench_steel", "top": "stark_workbench_top", "screen": "stark_workbench_screen"}, [
        s(1, 0, 1, 4, 10, 15), s(12, 0, 1, 15, 10, 15), s(4, 3, 9, 12, 9, 14),
        box(0, 10, 0, 16, 12, 16, {**faces("#steel", (0, 0, 16, 2)), "up": ((0, 0, 16, 16), "#top"), "down": ((0, 0, 16, 16), "#steel")}),
        s(7, 12, 13, 9, 13, 15),
        glowing(box(2, 13, 13.5, 14, 16, 14.5, {**faces("#steel"), "north": ((0, 0, 16, 16), "#screen"), "south": ((0, 0, 16, 16), "#screen")}))])

    def ebony(x, y):
        if x in (0, 15) or y in (0, 15):
            return rgba("#8D94A3")
        k = (x + y) % 8, (x - y) % 8
        if 0 in k:
            return rgba("#A66BFF")
        return shade(rgba("#1E1A2B"), 0.95 + 0.2 * noise(x, y, 17))
    surface("wakandan_stall_side", ebony)

    def weave(x, y):
        if y % 5 == 0:
            return rgba("#C4C9D3")
        return rgba("#E3D2FF") if (x + (y % 5) * 2) % 6 == 0 else rgba("#5A2FA0") if y // 5 % 2 else rgba("#2A2140")
    surface("wakandan_stall_top", weave)
    surface("wakandan_stall_metal", lambda x, y: shade(rgba("#9B7BE0"), 0.8 + 0.4 * noise(x // 2, y // 2, 2)))
    e = lambda *b: box(*b, faces("#side"))
    block("wakandan_stall", {"particle": "wakandan_stall_side", "side": "wakandan_stall_side", "top": "wakandan_stall_top", "metal": "wakandan_stall_metal"}, [
        e(1, 0, 1, 15, 11, 15),
        box(0, 11, 0, 16, 13, 16, {**faces("#top", (0, 0, 16, 2)), "up": ((0, 0, 16, 16), "#top"), "down": ((0, 0, 16, 16), "#side")}),
        glowing(box(3, 13, 4, 7, 14, 8, faces("#metal", (0, 0, 4, 4))), 8), glowing(box(4, 14, 5, 6, 15.4, 7, faces("#metal", (0, 0, 4, 4))), 8),
        glowing(box(9, 13, 8, 13, 14.2, 11, faces("#metal", (4, 4, 8, 8))), 8), box(9, 13, 3, 12, 13.6, 6, faces("#side", (4, 4, 8, 8)))])


def tome():
    """A thick red book closed by a mandala."""
    ops = Icon("#000000")
    ops.poly([(6, 5), (24, 3), (28, 6), (28, 27), (10, 30), (6, 27)], "#3A1210")
    ops.poly([(9, 27), (27, 25), (27, 27.5), (10, 29.4)], "#EFDDB0")
    ops.poly([(7, 5.6), (24.4, 3.8), (26.6, 24.6), (8.6, 26.8)], "#8C2A22")
    ops.disc(16.6, 15.2, 7.4, "#FFB347", 6.2).disc(16.6, 15.2, 4.4, "#FFB347", 3.5).disc(16.6, 15.2, 1.6, "#FFF0C2")
    for i in range(4):
        a = i * math.pi / 4
        ops.line(16.6 - 6.4 * math.cos(a), 15.2 - 6.4 * math.sin(a), 16.6 + 6.4 * math.cos(a), 15.2 + 6.4 * math.sin(a), 0.7, "#E0862E")
    for x, y in ((8.6, 7), (24, 5.2), (10, 25), (25.4, 23)):
        ops.disc(x, y, 1.6, "#D9A83A")

    def px(x, y):
        for inside, colour in reversed(ops.ops):
            if inside(x + 0.5, y + 0.5):
                return shade(colour, 1.1 - 0.25 * (y / 32) + 0.05 * noise(x, y, 6))
        return CLEAR
    write_png(TEX / "item" / "mystic_tome.png", 32, 32, px)


if __name__ == "__main__":
    trades()
    for job, paint in (("mystic_master", mystic), ("stark_engineer", stark), ("wakandan_trader", wakanda)):
        write_png(TEX / "entity" / "villager" / "profession" / f"{job}.png", 64, 64, paint)
        # The undead ones wear the same clothes, faded.
        write_png(TEX / "entity" / "zombie_villager" / "profession" / f"{job}.png", 64, 64,
                  lambda x, y, p=paint: (lambda c: c if len(c) > 3 and c[3] == 0 else shade(c, 0.72))(p(x, y)))
    blocks()
    tome()
    print("villagers:", ", ".join(TRADES))
