"""Ability icons and items cut out of the drawn sheets of tools/drawn_icons, into 32x32 textures.

    python gen_drawn_icons.py                 # writes every icon and item
    python gen_drawn_icons.py --out DIR       # every candidate, elsewhere, to compare them

The sheets were drawn by an image model, from the descriptions in drawn_icons/sheets.py (abilities, on black) and
drawn_icons/items.py (items, on a colour that is cut out). It refuses protected characters: heroes.py draws those in code.
Each drawing is cropped, scaled to fill the icon and outlined; ability icons lie over the colour of their hero path.
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageEnhance, ImageFilter

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE / "drawn_icons"))
import heroes  # noqa: E402
import items  # noqa: E402
from sheets import SHEETS  # noqa: E402

TEX = HERE.parent / "src/main/resources/assets/mcu/textures"
PATHS = {"iron": "#430E13", "soldier": "#1B2C4C", "thor": "#2A3444", "hulk": "#22331A", "mystic": "#38230F",
         "agent": "#222932", "panther": "#231B3A", "ant": "#35161A", "spider": "#1A2244", "stone": "#241C2E", "vision": "#34141E", "ultron": "#262A30",
         "loki": "#1C3324", "octopus": "#333A1C", "falcon": "#3A181C", "wanda": "#2C0A1C", "cosmic": "#1B1640", "symbiote": "#4A1018"}
SIZE, ROOM = 32, 30
# Icons with several candidates: the one to keep, counted from 0 in sheet order. The first one by default.
PICK = {("gui/ability", "crimson_bands"): 1, ("gui/ability", "nano_switch"): 1,
        ("gui/ability", "quick_gestures"): 1, ("gui/ability", "suit_call"): 1, ("gui/ability", "wrist_missile"): 1,
        **{("item", name): 1 for name in ("eye_of_agamotto", "gamma_serum", "grapple_gun", "groot_branch",
                                          "repulsor_emitter", "sling_ring")}}
# The icons of heroes.py
HEROES = {"ground_smash": "hulk", "hulk_leap": "hulk", "hulk_might": "hulk", "hulk_transform": "hulk", "thunderclap": "hulk",
          **{name: "hulk" for name in ("rock_throw", "hulk_roar", "ravager", "rampage", "endless_fury", "aftershock",
                                       "professor", "gamma_wave", "clear_mind", "self_control")},
          **{name: "soldier" for name in ("perfect_parry", "rally", "rampart", "hold_the_line", "rampart_vigour", "rally_courage",
                                          "shield_master", "shield_recall", "more_bounces", "slam_volley")},
          **{name: "agent" for name in ("smoke_screen", "icer_shot", "black_widow", "execution", "widow_chain", "back_to_shadow",
                                        "tactician", "turret", "long_mark", "shield_support")},
          **{name: "thor" for name in ("thunder_god", "storm_call", "thunder_fury", "instant_storm",
                                       "asgard_warrior", "hammer_whirl", "warrior_vigour", "cutting_return")},
          **{name: "mystic" for name in ("kamar_taj_master", "mirror_images", "flowing_gestures", "strike_behind",
                                         "sanctum_guardian", "return_portal", "steady_runes", "mirror_prison")},
          **{name: "iron" for name in ("artillery", "barrage", "fast_cooling", "piercing_unibeam", "full_salvo",
                                       "legion_protocol", "suit_reinforcements", "guard_plating", "twin_suits", "iron_legion")},
          **{name: "octopus" for name in ("claw_strike", "claw_grab", "arms_lift", "arms_stow", "long_arms", "claw_ward", "arms_guard", "claw_dig",
                                          "octopus_might", "octopus_battery", "octopus_engineer", "free_arms", "arms_overtime", "mending_arms",
                                          "steel_grip", "steel_embrace", "steel_vice", "living_mace")},
          **{name: "agent" for name in ("hawk_arrow", "explosive_arrow", "shock_arrow", "net_arrow", "grapple_arrow", "parasite_arrow", "arrow_switch", "arrow_volley")},
          **{name: "falcon" for name in ("falcon_guns", "falcon_might", "falcon_flight", "falcon_engines", "redwing", "redwing_eyes", "wing_shield",
                                         "falcon_winger", "wing_ram", "hard_wings", "wing_catch", "drone_pilot", "redwing_jam", "wide_jam", "second_redwing")},
          **{name: "stone" for name in ("mind_ray", "mind_legion", "mind_wave", "power_lance", "power_impact", "power_giant", "space_pull", "space_exile", "brow_beam", "vision_wheel", "vision_stone", "mind_transfer",
                                       "reality_shards", "reality_wall", "reality_doubles", "time_slow", "time_undo", "soul_bond", "soul_harvest")},
          **{name: "symbiote" for name in ("symbiote_claws", "symbiote_lash", "symbiote_shield", "symbiote_spikes", "symbiote_devour")},
          **{name: "wanda" for name in ("chaos_bolt", "chaos_grasp", "scarlet_glide", "chaos_shield", "scarlet_power", "heavy_mind", "chaos_dread", "quiet_mind", "scarlet_witch",
                                        "hex_storm", "deeper_chaos", "unbound_chaos", "scarlet_guardian", "scarlet_aegis", "wide_aegis", "shared_shield")},
          **{name: "cosmic" for name in ("photon_blast", "cosmic_absorb", "cosmic_flight", "light_dash", "starlight", "deeper_well", "inner_star", "steady_light", "burning_star", "nova", "white_heat", "long_burn",
                                         "star_of_dawn", "daybreak", "far_light", "given_light")},
          **{name: "loki" for name in ("green_bolt", "twin_daggers", "emerald_power", "walking_double", "lasting_lies", "second_self", "vanish", "easy_tricks",
                                       "trickster", "trade_places", "dazzling_doubles", "borrowed_face", "conqueror", "throne_blades", "sharpened_blades", "bent_will")},
          **{name: "panther" for name in ("protector_king", "royal_guard", "royal_weave", "sheltering_burst",
                                          "panther_hunter", "panther_hunt", "deep_claws", "second_leap")},
          **{name: "spider" for name in ("spider_acrobat", "swing_kick", "nimble_dodge", "keen_sense",
                                         "spider_weaver", "web_trap", "more_webs", "dragged_along")},
          **{name: "ant" for name in ("colossus", "pym_projection", "heavy_blows", "sudden_growth",
                                      "infinitesimal", "pass_through", "quick_steps", "free_resize")},
          "shield_ricochet": "soldier", "shield_slam": "soldier", "shield_throw_basic": "soldier", "soldier_charge": "soldier",
          "hammer_flight": "thor", "mjolnir_throw": "thor", "mjolnir_call": "thor",
          "spider_agility": "spider", "spider_sense": "spider", "web_pull": "spider", "web_swing": "spider",
          "astral_form": "mystic", "illusion": "loki", "disguise": "vision",
          **{name: "vision" for name in ("vision_focus", "vision_soothe", "vision_reach", "vision_hand", "vision_fall", "vision_glide", "vision_light", "vision_mends")},
          **{name: "ultron" for name in ("ultron_power", "ultron_piercing", "ultron_fists", "ultron_swarm", "ultron_detonate", "ultron_leap", "ultron_grip", "ultron_debris_shield", "ultron_mends")},
          "swarm_darts": "iron", "forearm_cannons": "iron", "shoulder_minigun": "iron", "ex_wife": "iron", "converging_beam": "iron", "wasp_sting": "ant", "wasp_dive": "ant",
          "gadget_switch": "spider", "electric_web": "spider", "web_grenade": "spider", "scout_drone": "spider", "spider_legs": "spider",
          **{name: "iron" for name in ("nano_clamps", "nano_sentries", "nano_boost", "iron_grip", "veronica_cage",
                                    "nano_gauntlet", "energy_bolts", "energy_blade", "forearm_shield", "lightning_collector")}}


def span(lit):
    """From the first lit line to the last, without a thin strip alone against an edge: it belongs to the next drawing."""
    edges = np.flatnonzero(np.diff(np.pad(lit.astype(int), 1)))
    runs = list(zip(edges[::2], edges[1::2]))
    thin = len(lit) * .06
    if len(runs) > 1 and runs[0][0] == 0 and runs[0][1] < thin:
        runs.pop(0)
    if len(runs) > 1 and runs[-1][1] == len(lit) and runs[-1][1] - runs[-1][0] < thin:
        runs.pop()
    return runs[0][0], runs[-1][1]


def cell(sheet, index):
    """One cell of a sheet, without its very edge."""
    w, h = sheet.width / 4, sheet.height / 4
    x, y = index % 4 * w, index // 4 * h
    return sheet.crop((round(x + w * .015), round(y + h * .015), round(x + w * .985), round(y + h * .985)))


def crop(im, lit):
    """Cropped to what is lit."""
    cols, rows = span(lit.mean(axis=0) > .012), span(lit.mean(axis=1) > .012)
    return im.crop((cols[0], rows[0], cols[1], rows[1]))


def ability(drawing, path):
    return icon(crop(drawing, np.asarray(drawing).max(axis=2) > 60), path)


def item(drawing, magenta):
    """Cut out of its background, which is green or magenta, with a dark outline of its own colours."""
    c = np.asarray(drawing, float)
    r, g, b = c[..., 0], c[..., 1], c[..., 2]
    spill = np.clip(np.minimum(r, b) - g if magenta else g - np.maximum(r, b), 0, 255)
    alpha = 1 - np.clip((spill - 60) / 90, 0, 1)
    c = c - spill[..., None] * ((1, 0, 1) if magenta else (0, 1, 0)) * (spill > 25)[..., None]
    im = crop(Image.fromarray(np.dstack([np.clip(c, 0, 255), alpha * 255]).astype("uint8")), alpha > .5)
    k = ROOM / max(im.size)
    size = tuple(max(1, round(v * k)) for v in im.size)
    small = im.resize(size, Image.Resampling.BOX)                       # weighs colours by opacity
    solid = np.asarray(small)[..., 3] > 127
    rgb = ImageEnhance.Color(small.convert("RGB").filter(ImageFilter.UnsharpMask(1, 50, 0))).enhance(1.05)
    out = np.zeros((SIZE, SIZE, 4), "uint8")
    x, y = (SIZE - size[0]) // 2, (SIZE - size[1]) // 2
    flat = np.asarray(rgb.quantize(32, dither=Image.Dither.NONE).convert("RGB"))
    out[y:y + size[1], x:x + size[0]][solid] = np.dstack([flat, np.full(solid.shape, 255)])[solid]
    full = out.astype(float)
    for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        near = np.roll(full, (dy, dx), (0, 1))
        rim = (out[..., 3] == 0) & (near[..., 3] > 0)
        out[rim] = np.dstack([near[..., :3] * .22, near[..., 3]])[rim]
    return Image.fromarray(out)


def icon(drawing, path):
    k = ROOM / max(drawing.size)
    size = tuple(max(1, round(v * k)) for v in drawing.size)
    small = drawing.resize(size, Image.Resampling.BOX).filter(ImageFilter.UnsharpMask(1, 70, 0))
    small = ImageEnhance.Brightness(ImageEnhance.Color(small).enhance(1.05)).enhance(1.08)
    art = np.zeros((SIZE, SIZE, 3))
    x, y = (SIZE - size[0]) // 2, (SIZE - size[1]) // 2
    art[y:y + size[1], x:x + size[0]] = np.asarray(small, float)
    # On black, brightness is also opacity: glows fade into the background by themselves.
    alpha = np.clip((art.max(axis=2) - 14) / 60, 0, 1)
    solid = np.pad(alpha, 1)
    near = np.max([solid[1 + dy:33 + dy, 1 + dx:33 + dx] for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0))], axis=0)
    base = np.array([int(PATHS[path][i:i + 2], 16) for i in (1, 3, 5)], float)
    back = base * np.linspace(1.12, .77, SIZE)[:, None, None] * np.ones((SIZE, SIZE, 1))
    back *= (1 - .65 * near)[..., None]
    out = back * (1 - alpha[..., None]) + art * alpha[..., None]
    return Image.fromarray(np.clip(out, 0, 255).astype("uint8")).quantize(40, dither=Image.Dither.NONE).convert("RGBA")


def candidates():
    """Every drawing: folder, name, how many of that name came before, and the way to make its texture."""
    seen = {}
    for n, sheet in enumerate(SHEETS, 1):
        image = Image.open(HERE / "drawn_icons" / f"sheet{n}.png").convert("RGB")
        for i, (name, path, _) in enumerate(sheet):
            if name is None:
                continue
            seen[name] = seen.get(name, -1) + 1
            yield "gui/ability", name, seen[name], lambda d=cell(image, i), p=path: ability(d, p)
    for name, drawing in heroes.draw().items():
        yield "gui/ability", name, 0, lambda d=drawing, p=HEROES[name]: ability(d, p)
    for name, drawing in heroes.things().items():
        yield "item", name, 0, lambda d=drawing: item(d, True)
    seen = {}
    for n, (background, sheet) in enumerate(items.SHEETS, 1):
        image = Image.open(HERE / "drawn_icons" / f"items{n}.png").convert("RGB")
        for i, (name, _) in enumerate(sheet):
            if name is None:
                continue
            seen[name] = seen.get(name, -1) + 1
            yield "item", name, seen[name], lambda d=cell(image, i), m=background is items.MAGENTA: item(d, m)


def main():
    out = Path(sys.argv[sys.argv.index("--out") + 1]) if "--out" in sys.argv else None
    count = 0
    for folder, name, n, make in candidates():
        if out:
            (out / folder).mkdir(parents=True, exist_ok=True)
            make().save(out / folder / f"{name}.{n}.png")
        elif n == PICK.get((folder, name), 0):
            make().save(TEX / folder / f"{name}.png")
            count += 1
    print(f"{count} icons and items written to {TEX}" if not out else f"candidates written to {out}")


if __name__ == "__main__":
    main()
