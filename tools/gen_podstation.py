"""The launch ramp of the Mark VII pod: its block models and their texture. PodRamp says where each one goes.

In the colours of the suit-up platform and of the JARVIS server: dark brushed steel, cyan light, worn red, gold joints. Everything is measured in
pixels, 16 to a block, from the middle of the foot, y up, the front towards -z; the pod stands there at 0.9375 of its own pixels (PodRamp.pod).
Each face has its own patch of the texture, two texels to a pixel. Only writes its own files.
Usage: python tools/gen_podstation.py     (to see it without the game: tools/preview_podstation.py)
"""
import math

from gen_hero_assets import ASSETS, TEX, dump
from gen_placeholder_textures import rgba, write_png
from gen_platform import CYAN, DARK, GOLD, IRON, RED, SIDES, SLATE, STEEL, WARM
from gen_suit_textures import noise, shade

NAME = "podstation"
RUBBER, COPPER, DEAD = rgba("#1B1D21"), rgba("#C07239"), rgba("#1D3038")
ATLAS, GAP = 256, 2
GRIPS = (37.41, 18.66)                              # how high its two pairs of clamps are: PodRamp.grip
HINGE, ARM = (13.2, 1.4), 7.4                       # PodRamp has the same
DECK, RIM, WELL = 4.0, 15.6, 9.6                    # the top of the base, how wide it is, the hole under the pod
SLATS = {0: 47.6, 25: 46.6, 50: 44.0, 75: 40.6}     # of the frame: how far round from the back, how high
INSIDE = 13.9                                       # the frame, from the middle
LAMPS = [21.9 + 2.6 * i for i in range(5)]


# ---------------------------------------------------------------------------------------------------- what things are made of

def metal(colour, seed, brush=7, seams=True):
    """Brushed along its length; a lit edge, a dark one; a seam now and then, bolts where there is room."""
    def paint(x, y, w, h):
        along, across = (y, x) if h >= w else (x, y)
        c = shade(colour, 0.94 + 0.09 * noise(across, along // brush, seed) + 0.03 * noise(x, y, seed + 1))
        if min(w, h) < 4:
            return shade(c, 1.12 if across == 0 else 0.86)
        if x == 0 or y == 0:
            return shade(c, 1.3)
        if x == w - 1 or y == h - 1:
            return shade(c, 0.6)
        size = max(w, h)
        if seams and size > 30 and min(w, h) > 5:
            part = size / round(size / 22)
            at = along % part
            if at < 1 and along > 3:
                return shade(c, 0.52)
            if 1 <= at < 2 and along > 3:
                return shade(c, 1.18)
        if min(w, h) > 8 and min(x, w - 1 - x) == 2 and min(y, h - 1 - y) == 2:
            return shade(c, 0.45)
        return c
    return paint


def worn(x, y, w, h):
    """Red, gone where things rub: along its edges and in a few scratches."""
    c = metal(RED, 850, seams=False)(x, y, w, h)
    edge = min(x, y, w - 1 - x, h - 1 - y)
    gone = noise(x // 2, y // 2, 853) > (0.6 if edge < 2 else 0.86)
    return shade(IRON, 0.9 + 0.3 * noise(x, y, 854)) if gone and min(w, h) > 5 else c


def ribs(x, y, w, h):
    k = y if h >= w else x
    return shade(DARK, 1.55 if k % 4 == 0 else 0.7 if k % 4 == 3 else 1.0 + 0.1 * noise(x, y, 855))


def lining(x, y, w, h):
    """Inside the frame: dark, padded, as the hold of the pod is."""
    c = shade(DARK, 1.15 + 0.12 * noise(x, y, 856))
    if x in (0, w - 1) or y % 15 == 0:
        return shade(c, 0.6)
    return shade(c, 1.35) if y % 15 == 1 else c


def scorched(x, y, w, h):
    return shade(DARK, 0.8 + 0.5 * noise(x // 2, y // 2, 857))


def rubber(x, y, w, h):
    return shade(RUBBER, 1.5 if (x + y) % 4 == 0 else 0.9 + 0.1 * noise(x, y, 858))


def coil(x, y, w, h):
    c = shade(COPPER, 0.94 + 0.1 * noise(x, y, 859))
    return shade(c, 0.72) if (x + y) % 5 == 4 else shade(c, 1.22) if (x + y) % 5 == 0 else c


def light(colour, white=0.4):
    """Paler in the middle."""
    def paint(x, y, w, h):
        far = max(abs(2 * x + 1 - w) / w, abs(2 * y + 1 - h) / h) if min(w, h) > 2 else 0.4
        return tuple(round(a + (255 - a) * white * (1 - far)) for a in colour[:3]) + (255,)
    return paint


SKINS = {"slate": metal(SLATE, 840), "dark": metal(DARK, 842), "iron": metal(IRON, 844), "steel": metal(STEEL, 846, seams=False), "gold": metal(GOLD, 848, seams=False), "red": worn,
         "ribs": ribs, "lining": lining, "scorched": scorched, "rubber": rubber, "copper": coil, "dead": metal(DEAD, 852, seams=False), "cyan": light(CYAN), "warm": light(WARM), "blast": light(CYAN, 0.8)}
LIT = ("cyan", "warm", "blast")


# ---------------------------------------------------------------------------------------------------- the texture

class Sheet:
    """The patches, each once, in rows."""

    def __init__(self):
        self.at, self.x, self.y, self.high, self.deck = {}, GAP, GAP, 0, None

    def patch(self, skin, w, h):
        w, h = max(1, min(128, round(2 * w))), max(1, min(128, round(2 * h)))
        if (skin, w, h) not in self.at:
            self.at[skin, w, h] = None
        return skin, w, h

    def pack(self):
        for skin, w, h in sorted(self.at, key=lambda one: (-one[2], -one[1], one[0])):
            if self.x + w + 2 * GAP > ATLAS:
                self.x, self.y, self.high = GAP, self.y + self.high + 2 * GAP, 0
            self.at[skin, w, h] = (self.x, self.y)
            self.x, self.high = self.x + w + 2 * GAP, max(self.high, h)
        assert self.y + self.high + GAP <= ATLAS, "the sheet is full"
        art = [[(0, 0, 0, 255)] * ATLAS for _ in range(ATLAS)]
        for (skin, w, h), (left, top) in self.at.items():
            for y in range(-GAP, h + GAP):          # its edges go on a little around it, for what is seen from afar
                for x in range(-GAP, w + GAP):
                    art[top + y][left + x] = SKINS[skin](min(max(x, 0), w - 1), min(max(y, 0), h - 1), w, h)
        return art

    def uv(self, patch):
        (x, y), (_, w, h) = self.at[patch], patch
        k = 16 / ATLAS
        return [round((x + 0.02) * k, 5), round((y + 0.02) * k, 5), round((x + w - 0.02) * k, 5), round((y + h - 0.02) * k, 5)]


SHEET = Sheet()
WALLS = SIDES[:5]                                  # of what stands on the ground


def deck(x, y):
    """The base from above, two texels to a pixel, the middle at 32, 32: rings and rays, as the floor of the platform."""
    px, pz = (x - 31.5) / 2, (y - 31.5) / 2
    far, turn = math.hypot(px, pz), math.degrees(math.atan2(pz, px))
    c = shade(SLATE, 0.92 + 0.06 * noise(int(far * 2), int(turn / 4), 860) + 0.04 * noise(x, y, 861))
    if far < 11 or abs(far - 12.6) < 0.3:
        return shade(c, 0.6)
    ray = min(turn % 30, 30 - turn % 30) * math.pi / 180 * far
    return shade(c, 0.6) if ray < 0.3 else shade(c, 1.2) if ray < 0.75 else c


# ---------------------------------------------------------------------------------------------------- building

def box(x1, y1, z1, x2, y2, z2, skin, only=SIDES, turn=None, **faces):
    """turn: around the y of that place (x, z), by that many degrees."""
    sizes = {"north": (x2 - x1, y2 - y1), "south": (x2 - x1, y2 - y1), "east": (z2 - z1, y2 - y1), "west": (z2 - z1, y2 - y1), "up": (x2 - x1, z2 - z1), "down": (x2 - x1, z2 - z1)}
    out = {"from": [x1, y1, z1], "to": [x2, y2, z2], "faces": {side: SHEET.patch(faces.get(side, skin), *sizes[side]) for side in only}}
    if turn:
        (x, z), angle = turn
        out["rotation"] = {"origin": [x, (y1 + y2) / 2, z], "axis": "y", "angle": (angle + 180) % 360 - 180}
    if skin in LIT:
        out["light_emission"] = 15
    return out


def round_(angle, near, far, half, y1, y2, skin, only=SIDES, **faces):
    """A plate that faces the middle, `angle` degrees round from the back towards the right (+x). half: of its width."""
    return box(-half, y1, near, half, y2, far, skin, only, ((0, 0), angle), **faces)


def spans(z, inside):
    """Runs along x of that half pixel that are inside."""
    out, start = [], None
    for i in range(-32, 33):
        yes = i < 32 and inside(i / 2 + 0.25, z + 0.25)
        if yes and start is None:
            start = i / 2
        if not yes and start is not None:
            out.append((start, i / 2))
            start = None
    return out


def flat(inside, y, skin, paint=None):
    """What is seen from above of that shape, in few boxes: rows that are alike go together."""
    open_, done = {}, []
    for i in range(-32, 33):
        now = spans(i / 2, inside) if i < 32 else []
        for run in [r for r in open_ if r not in now]:
            done.append((run[0], open_.pop(run), run[1], i / 2))
        for run in now:
            open_.setdefault(run, i / 2)
    out = []
    for x1, z1, x2, z2 in done:
        one = box(x1, y - 0.4, z1, x2, y, z2, skin, ("up",))
        if paint:
            one["faces"]["up"] = ([(x1 + 16) / 2, (z1 + 16) / 2, (x2 + 16) / 2, (z2 + 16) / 2], paint)
        out.append(one)
    return out


def base():
    ring = lambda near, far: lambda x, z: near <= math.hypot(x, z) < far
    out = flat(ring(WELL + 0.4, 14.4), DECK, "slate", "#deck")
    # The rim: plates all around, red ones between them, every other one a hair lower for no two to share a face.
    for i in range(24):
        angle, low = 15 * i, 0.04 * (i % 2)
        skin = "red" if i % 6 == 3 else "iron"
        out.append(round_(angle, 13.5, RIM, 2.05, 0, 4.7 - low, skin, WALLS))
        out.append(round_(angle, RIM - 0.1, RIM + 0.12, 1.5, 1.6, 2.4, "gold" if skin == "red" else "dead", ("south", "up", "down", "east", "west")))
    # The well under the pod: its wall, its scorched floor, and the grid over it.
    for i in range(20):
        out.append(round_(18 * i, WELL, WELL + 1.0, 1.7, 0.4, 4.35 - 0.03 * (i % 2), "steel", ("north", "up", "south")))
    out += flat(ring(0, WELL + 0.4), 0.8, "scorched")
    for i in range(-4, 5):
        x = i * 2.1
        z = math.sqrt((WELL + 0.3) ** 2 - x * x)
        out.append(box(x - 0.4, 3.0, -z, x + 0.4, 3.9, z, "iron"))
    for z in (-5, 0, 5):
        x = math.sqrt((WELL + 0.3) ** 2 - z * z)
        out.append(box(-x, 2.3, z - 0.5, x, 3.1, z + 0.5, "dark"))
    return out + sockets()


def sockets():
    """Where cables go, on both corners at the back: towards the back and to the side, in the middle of the face of a block."""
    out = []
    for s in (-1, 1):
        def b(x1, y1, z1, x2, y2, z2, skin, only=SIDES):
            return box(*((x1, y1, z1, x2, y2, z2) if s > 0 else (-x2, y1, z1, -x1, y2, z2)), skin, only)
        # Around the frame, never inside it.
        for y1, y2, skin, more in ((0, 11, "slate", 0), (11, 11.6, "iron", 0.12)):
            out += [b(10.6, y1, 10.6, 15.4 + more, y2, 15.4 + more, skin, WALLS), b(4.6 - more, y1, 14.2, 10.6, y2, 15.38 + more, skin, ("south", "north", "up", "west" if s > 0 else "east")),
                    b(14.2, y1, 4.6 - more, 15.38 + more, y2, 10.6, skin, ("north", "up", "east", "west"))]
        out += [b(5.2, 5.2, 15.3, 10.8, 10.8, 15.6, "dark"), b(15.3, 5.2, 5.2, 15.6, 10.8, 10.8, "dark")]
        for lo, hi in (((5.5, 9.5), (10.5, 10.5)), ((5.5, 5.5), (10.5, 6.5)), ((5.5, 6.5), (6.5, 9.5)), ((9.5, 6.5), (10.5, 9.5))):
            out += [b(lo[0], lo[1], 15.5, hi[0], hi[1], 16, "copper"), b(15.5, lo[1], lo[0], 16, hi[1], hi[0], "copper")]
        out += [b(6.5, 6.5, 15.5, 9.5, 9.5, 15.75, "rubber"), b(15.5, 6.5, 6.5, 15.75, 9.5, 9.5, "rubber"), b(7.6, 7.6, 15.6, 8.4, 8.4, 15.95, "copper"), b(15.6, 7.6, 7.6, 15.95, 8.4, 8.4, "copper")]
    return out


def frame():
    """A shell around the back of the pod, of plates that go lower and lower towards its front, between two hoops that carry the clamps."""
    out = []
    for far, high in SLATS.items():
        for angle in {far, -far}:
            for y1, y2, end in ((3.6, 31.96, False), (31.96, high, True)):
                out.append(round_(angle, INSIDE, 14.9, 2.65, y1, y2, "slate", north="lining", south="slate"))
                if end:
                    out.append(round_(angle, INSIDE - 0.25, 15.1, 2.8, y2 - 0.1, y2 + 0.35, "gold" if far % 50 else "iron"))
            if far:                                 # painted plates between the hoops, and a small one over them
                out.append(round_(angle, 14.8, 15.35, 1.9, 21.6, 30.6, "red" if far % 50 else "iron", ("south", "up", "down", "east", "west")))
    # The gaps between the plates, where the light is; dark without current.
    out += tubes("dead", 0)
    for y in GRIPS:
        for i in range(-6, 7):
            out.append(round_(13.6 * i, 14.7, 15.6, 1.88, y - 1.5 + 0.03 * (i % 2), y + 1.5 - 0.03 * (i % 2), "steel"))
        for i in (-62.5, -37.5, -12.5, 12.5, 37.5, 62.5):
            out.append(round_(i, 15.0, 15.8, 0.75, y - 1.8, y + 1.8, "gold"))
        for s in (-1, 1):                           # what carries a clamp
            x1, x2 = sorted((s * 12.2, s * 15.5))
            out += [box(x1, y - 2.5, 0.9, x2, y - 1.95, 4.2, "iron"), box(x1, y + 1.95, 0.9, x2, y + 2.5, 4.2, "iron"), box(*sorted((s * 14.7, s * 15.5))[:1], y - 1.95, 0.9, max(s * 14.7, s * 15.5), y + 1.95, 4.2, "iron")]
    # Up the back: two pipes and what holds them.
    for x in (-1.7, 1.7):
        out.append(box(x - 0.45, 4, 14.95, x + 0.45, 31.9, 15.75, "rubber"))
        out.append(box(x - 0.45, 31.9, 14.95, x + 0.45, 43.5, 15.75, "rubber"))
    out += [box(-2.5, y, 14.9, 2.5, y + 1.1, 15.95, "copper") for y in (8.5, 14, 24, 29.5, 42.6)]
    # The lamps of its charge, on the front end of both sides.
    for s in (-1, 1):
        x1, x2 = sorted((s * 12.95, s * 15.45))
        out.append(box(x1, 21.0, 0.7, x2, 35.1, 2.2, "dark"))
        out += [box(s * 14.2 - 0.95, y - 0.15, 0.4, s * 14.2 + 0.95, y + 2.05, 0.75, "steel", ("north", "up", "down", "east", "west")) for y in LAMPS]
        out += [box(s * 14.2 - 0.7, y + 0.1, 0.25, s * 14.2 + 0.7, y + 1.8, 0.5, "dead", ("north", "up", "down", "east", "west")) for y in LAMPS]
    # On its top, what warns whoever is around.
    return out + [box(-1.3, 47.6, 13.6, 1.3, 47.75, 15.2, "dark")]


def tubes(skin, more):
    out = []
    for i, angle in enumerate((-62.5, -37.5, -12.5, 12.5, 37.5, 62.5)):
        high = (40.0, 43.4, 46.0)[2 - abs(i * 2 - 5) // 2]
        for y1, y2 in ((4.2, 31.96), (31.96, high)):
            out.append(round_(angle, 14.2 - more, 14.6 + more, 0.3 + more, y1, y2, skin, ("north", "south", "east", "west")))
    return out


def lamp(skin):
    return box(-0.75, 0.05, 0.2, 0.75, 1.85, 0.5, skin, ("north", "up", "down", "east", "west"))


def arm():
    """From its hinge along -z, the same both ways up: PodRamp turns it over for the other side. The outside is +x."""
    return [box(-1.25, -1.9, -1.25, 1.25, 1.9, 1.25, "gold"), box(-0.55, -2.2, -0.55, 0.55, 2.2, 0.55, "steel"), box(-0.95, -1.35, -ARM + 0.8, 0.95, 1.35, -1.1, "red"),
            box(-1.1, -1.5, -4.6, 1.1, 1.5, -3.6, "gold"), box(0.95, -0.45, -ARM + 1.2, 1.5, 0.45, -1.2, "steel"), box(-1.25, -0.3, -ARM + 1.6, -0.95, 0.3, -1.6, "iron")]


def finger():
    """From its knuckle to the bevel of the pod, that it presses with a pad, at that corner's own angle."""
    knuckle, pad = (HINGE[0], HINGE[1] - ARM), (8.5, -7.56)             # the outside of the bevel, from the middle of the ramp
    x, z = pad[0] - knuckle[0], pad[1] - knuckle[1]
    slant = math.sqrt(0.5)
    end = (x + slant * 1.7, z - slant * 1.7)
    long, angle = math.hypot(*end), math.degrees(math.atan2(end[1], -end[0]))
    out = [box(-1.1, -1.65, -1.1, 1.1, 1.65, 1.1, "gold"), box(-0.5, -1.95, -0.5, 0.5, 1.95, 0.5, "steel")]
    out.append(box(-long - 0.2, -1.15, -0.7, -0.9, 1.15, 0.7, "iron", turn=((0, 0), angle)))
    # The pad, along the bevel: its normal is the diagonal.
    out.append(box(x - 1.45, -1.5, z - 1.7, x + 1.45, 1.5, z - 0.85, "steel", turn=((x, z), -45)))
    out.append(box(x - 1.25, -1.3, z - 0.9, x + 1.25, 1.3, z - 0.02, "rubber", turn=((x, z), -45)))
    return out


def model(name, elements, dx=0, dy=0, dz=0, **more):
    """The game takes models from -16 to 32 only: those of a block are set aside by a block, and PodRamp sets them back."""
    out = []
    for one in elements:
        one = {**one}
        for end in ("from", "to"):
            one[end] = [round(v + d, 3) for v, d in zip(one[end], (dx, dy, dz))]
            assert all(-16 <= v <= 32 for v in one[end]), (name, one[end])
        if "rotation" in one:
            turn = one["rotation"]
            one["rotation"] = {**turn, "origin": [round(v + d, 3) for v, d in zip(turn["origin"], (dx, dy, dz))]}
        one["faces"] = {side: {"uv": [round(v, 4) for v in patch[0]], "texture": patch[1]} if isinstance(patch[0], list) else {"uv": SHEET.uv(patch), "texture": "#metal"} for side, patch in one["faces"].items()}
        out.append(one)
    dump(ASSETS / "models" / "block" / NAME / f"{name}.json", {**more, "ambientocclusion": False, "textures": {"particle": f"mcu:block/{NAME}_deck", "metal": f"mcu:block/{NAME}_metal", "deck": f"mcu:block/{NAME}_deck"}, "elements": out})
    return len(out)


def in_hand(elements):
    """All of it in one model, at half its size."""
    out = []
    for one in elements:
        one = {**one, "from": [v / 2 for v in one["from"]], "to": [v / 2 for v in one["to"]]}
        if "rotation" in one:
            one["rotation"] = {**one["rotation"], "origin": [v / 2 for v in one["rotation"]["origin"]]}
        out.append(one)
    return out


def main():
    shell = frame()
    low, high = [b for b in shell if b["to"][1] <= 32], [b for b in shell if b["to"][1] > 32]
    lit = tubes("cyan", 0.05) + [round_(15 * i, RIM, RIM + 0.2, 1.4, 1.7, 2.3, "cyan", ("south", "up", "down", "east", "west")) for i in range(24) if i % 6 != 3]
    veins = lambda top: [b for b in lit if (b["from"][1] > 31) == top]
    blast = flat(lambda x, z: math.hypot(x, z) < 8.6, 1.0, "blast")
    models = {"base": (base(), 16, 0, 16), "frame": (low, 16, 0, 16), "crown": (high, 16, -32, 16), "veins": (veins(False), 16, 0, 16), "veins_crown": (veins(True), 16, -32, 16),
              "beacon": ([box(-1.0, 47.65, 13.8, 1.0, 47.98, 15.0, "warm")], 16, -32, 16), "blast": (blast, 16, 0, 16), "lamp": ([lamp("cyan")],), "lamp_low": ([lamp("warm")],), "arm": (arm(),), "finger": (finger(),)}
    write_png(TEX / "block" / f"{NAME}_deck.png", 64, 64, deck)
    art = SHEET.pack()
    write_png(TEX / "block" / f"{NAME}_metal.png", ATLAS, ATLAS, lambda x, y: art[y][x])
    arms = [{**one, "from": [s * 13.2 + one["from"][0], y + one["from"][1], 1.4 + one["from"][2]], "to": [s * 13.2 + one["to"][0], y + one["to"][1], 1.4 + one["to"][2]]} for s in (-1, 1) for y in GRIPS for one in arm()]
    model("item", in_hand(base() + shell + arms + lit), 8, 0, 8, parent="minecraft:block/block",
          display={"gui": {"rotation": [30, 215, 0], "translation": [0, -2.2, 0], "scale": [0.5, 0.5, 0.5]}, "fixed": {"rotation": [0, 180, 0], "translation": [0, -2, 0], "scale": [0.6, 0.6, 0.6]}})
    dump(ASSETS / "models" / "block" / NAME / "empty.json", {"textures": {"particle": f"mcu:block/{NAME}_deck"}})
    counts = {name: model(name, *what) for name, what in models.items()}
    print(counts, "down to", SHEET.y + SHEET.high, "of", ATLAS)


if __name__ == "__main__":
    main()
