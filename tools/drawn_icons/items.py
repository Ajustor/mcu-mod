"""What each sheet of items shows: 4 x 4 cells, read row by row, on a plain colour that is cut out. Same rules as sheets.py."""

STYLE = """A sprite sheet of 16 separate game inventory items in an exact 4 by 4 grid of equal square cells. The entire background is one flat uniform pure {colour} colour everywhere, also seen through holes in objects: no frames, no borders, no cell backgrounds, no gradients, no shadows on the ground, no text, no letters, no numbers. No {name} reflections on the objects. Retro 16-bit pixel art with big chunky pixels, like 32x32 pixel sprites enlarged, each object with a dark outline. Each cell holds ONE single object, centered, filling 80% of its cell, never touching the neighbouring cells. Bold simple silhouettes, thick shapes, light from the top left, 4 or 5 shades per material, crisp highlights, readable at tiny size.
The 16 objects, left to right, top to bottom:
"""
GREEN, MAGENTA = ("green #00FF00", "green"), ("magenta #FF00FF", "magenta")

SHEETS = [
    (GREEN, [
        ("power_stone", "faceted vivid purple gemstone, oval cut, white glint"),
        ("reality_stone", "faceted vivid red gemstone, oval cut, white glint"),
        ("power_orb", "engraved dark steel sphere opened by a slit showing a bright purple glow"),
        ("containment_orb", "closed engraved dark steel sphere with four curved plates"),
        ("raw_vibranium", "rough chunk of dark rock ore with bright violet-blue metal crystals"),
        ("raw_palladium", "rough chunk of pale silver white metal ore"),
        ("raw_titanium", "rough chunk of dark blue-grey metal ore"),
        ("raw_uru", "rough chunk of dark rock ore with glowing orange ember veins"),
        ("vibranium_ingot", "one metal ingot bar lying diagonally, violet-blue metal"),
        ("palladium_ingot", "one metal ingot bar lying diagonally, very pale silver white metal"),
        ("titanium_ingot", "one metal ingot bar lying diagonally, dark blue-grey metal"),
        ("uru_ingot", "one metal ingot bar lying diagonally, warm beige-grey metal with a faint orange edge"),
        ("super_soldier_serum", "corked glass bottle filled with glowing blue liquid"),
        ("heart_shaped_elixir", "corked glass bottle filled with glowing violet liquid"),
        (None, "corked glass bottle filled with glowing orange liquid"),
        ("aether_vessel", "tall steel and glass cylinder containing swirling dark red liquid"),
    ]),
    (MAGENTA, [
        ("arc_reactor", "round steel lamp disc with a glowing cyan-white centre"),
        ("arc_reactor_mark2", "round steel disc with ten copper coils around a glowing cyan-white centre"),
        ("arc_reactor_new_element", "round steel disc with a glowing cyan-white triangle in its centre"),
        ("arc_reactor_nanotech", "small dark red and gold shield-shaped badge with a round glowing cyan-white centre"),
        ("repulsor_emitter", "round steel and copper lens with a glowing cyan centre, seen at an angle"),
        ("nano_housing", "hexagonal red and gold metal box with a glowing cyan-white triangle on its lid"),
        ("eye_of_agamotto", "antique bronze round amulet shaped like an eye with a glowing green gem in its centre, on a cord"),
        ("gamma_serum", "corked glass bottle filled with glowing green liquid"),
        ("groot_branch", "short brown tree twig, diagonal, with three small green leaves"),
        ("sling_ring", "brass double finger ring: two rings side by side joined by a flat engraved bar"),
        ("grapple_gun", "compact dark grey pistol with a silver three-pronged hook at its muzzle"),
        ("pym_disc_blue", "small round silver throwing disc with a glowing blue centre"),
        ("pym_disc_red", "small round silver throwing disc with a glowing red centre"),
        ("pym_particles", "glass vial with silver caps filled with glowing red liquid"),
        ("spider_jar", "glass jar with a metal lid and a small red spider inside"),
        ("mystic_tome", "thick old leather book, dark red, with a golden round geometric symbol on the cover and a clasp"),
    ]),
    (MAGENTA, [
        ("gold_titanium_ingot", "one metal ingot bar lying diagonally, bright gold metal"),
        ("mark7_bracelets", "pair of thick steel wrist bracelets with small red panels, overlapping"),
        ("veronica_beacon", "small red metal remote control box with an antenna, a cyan screen and one gold button"),
        ("web_shooters", "pair of dark grey wrist straps, each with a small red metal box and a silver nozzle"),
        ("widow_bite", "black and steel wrist bracelet studded with glowing electric blue capsules"),
        ("gamma_serum", "corked glass bottle with a wide straight rectangular body and rounded shoulders, filled with glowing green liquid"),
        ("arc_reactor_nanotech", "large dark red and gold shield-shaped badge, front view, with a big round glowing cyan-white centre"),
        ("sling_ring", "thick brass double finger ring seen from the front: two large round holes side by side under one flat engraved bar"),
        ("eye_of_agamotto", "antique gold round amulet seen from the front, eye-shaped opening in its middle holding a large glowing green gem"),
        ("groot_branch", "thick short brown tree branch, diagonal, with two big bright green leaves"),
        ("grapple_gun", "thick chunky dark grey pistol seen from the side, a big silver three-pronged hook at its muzzle"),
        ("repulsor_emitter", "round steel and copper lens seen from the front with a big glowing cyan-white centre"),
        ("mark7_bracelets", "single thick open steel wrist cuff with red panels and a gold edge"),
        ("web_shooters", "single wrist gadget: grey strap, red metal plate, silver nozzle"),
        ("veronica_beacon", "chunky red metal cube beacon with a glowing cyan lamp on top"),
        ("arc_reactor_mark2", "round silver steel disc with a ring of ten golden rectangular blocks around a big glowing cyan-white centre"),
    ]),
    (MAGENTA, [
        ("space_stone", "faceted vivid blue gemstone, oval cut, white glint"),
        ("mind_stone", "faceted vivid golden yellow gemstone, oval cut, white glint"),
        ("time_stone", "faceted vivid emerald green gemstone, oval cut, white glint"),
        ("soul_stone", "faceted vivid orange gemstone, oval cut, white glint"),
        ("space_vessel", "engraved dark steel sphere opened by a slit showing a bright blue glow"),
        ("soul_vessel", "engraved dark steel sphere opened by a slit showing a bright orange glow"),
        ("eye_of_agamotto_empty", "antique gold round amulet seen from the front, eye-shaped opening in its middle, empty and black inside"),
        ("neural_link", "sleek silver headband with two round glowing cyan discs for the temples"),
        ("vibranium_body", "dark red and silver metal humanoid torso with head, featureless face, arms cut at the shoulders, an empty round socket on the forehead"),
        ("ultron_body", "grey steel robot torso with head, angular metal face plates, two dim red eyes, arms cut at the shoulders"),
        ("infinity_gauntlet", "large golden armored left glove, open palm, six empty round sockets on the knuckles and back"),
        ("infinity_gauntlet_full", "large golden armored left glove closed into a fist, six glowing gems of six colours on the knuckles and back"),
        ("ultron_head", "grey steel robot head, angular metal face, two glowing red eyes, front view"),
        (None, "golden armored glove fist seen from the side with coloured gems"),
        (None, "faceted vivid orange gemstone in a teardrop cut"),
        (None, "round silver metal disc with a glowing cyan centre and thin wires"),
    ]),
]


def prompt(sheet):
    (colour, name), cells = sheet
    return STYLE.format(colour=colour, name=name) + "\n".join(f"({n}) {what};" for n, (_, what) in enumerate(cells, 1))
