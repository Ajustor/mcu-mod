"""Film-inspired worn-armour textures for the Phase 1 suits (Iron Man, 2008), 32x (128x64) vanilla humanoid layout.

Hand-authored procedurally, face by face, from docs/palette.json. These are ORIGINAL textures (no third-party asset is
copied); the Satsu addon previews were only used as a colour/shape reference.

Outputs, per suit:
    assets/mcu/textures/entity/equipment/humanoid/<suit>.png           helmet + chestplate (+arms) + boots
    assets/mcu/textures/entity/equipment/humanoid_leggings/<suit>.png  leggings (waist + legs)
    build/previews/<suit>_front.png                                    flat front-view mock-up for quick review

Usage: python tools/gen_suit_textures.py
"""
import json
import math
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "mcu" / "textures" / "entity" / "equipment"
PREVIEW = ROOT / "build" / "previews"
PAL = json.loads((ROOT / "docs" / "palette.json").read_text(encoding="utf-8"))

S = 2                      # texels per vanilla texel (64x32 -> 128x64)
W, H = 64 * S, 32 * S


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(c, f):
    return (max(0, min(255, int(c[0] * f))), max(0, min(255, int(c[1] * f))), max(0, min(255, int(c[2] * f))), c[3])


def noise(x, y, seed=0):
    """Deterministic value in [-1, 1] for brushed-metal grain."""
    n = (x * 374761393 + y * 668265263 + seed * 2246822519) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFF) / 127.5 - 1.0


def metal(c, x, y, seed=0, grain=0.05):
    """Brushed metal: subtle horizontal grain + per-texel noise."""
    f = 1.0 + grain * noise(x // 3, y, seed) + grain * 0.6 * noise(x, y, seed + 7)
    return shade(c, f)


# ---------------------------------------------------------------------------------------------------------------
# Vanilla humanoid layout (64x32 texels): part -> face -> (u, v, w, h). Left limbs mirror the right ones.
LAYOUT = {
    "head": {"top": (8, 0, 8, 8), "bottom": (16, 0, 8, 8), "right": (0, 8, 8, 8), "front": (8, 8, 8, 8),
             "left": (16, 8, 8, 8), "back": (24, 8, 8, 8)},
    "body": {"top": (20, 16, 8, 4), "bottom": (28, 16, 8, 4), "right": (16, 20, 4, 12), "front": (20, 20, 8, 12),
             "left": (28, 20, 4, 12), "back": (32, 20, 8, 12)},
    "arm": {"top": (44, 16, 4, 4), "bottom": (48, 16, 4, 4), "right": (40, 20, 4, 12), "front": (44, 20, 4, 12),
            "left": (48, 20, 4, 12), "back": (52, 20, 4, 12)},
    "leg": {"top": (4, 16, 4, 4), "bottom": (8, 16, 4, 4), "right": (0, 20, 4, 12), "front": (4, 20, 4, 12),
            "left": (8, 20, 4, 12), "back": (12, 20, 4, 12)},
}
SIDES = ("right", "front", "left", "back")


class Canvas:
    def __init__(self):
        self.px = [[(0, 0, 0, 0)] * W for _ in range(H)]

    def face(self, part, face, fn):
        """fn(x, y, w, h) -> colour or None, in hi-res face-local coords (origin top-left)."""
        u, v, w, h = (c * S for c in LAYOUT[part][face])
        for y in range(h):
            for x in range(w):
                c = fn(x, y, w, h)
                if c is not None:
                    self.px[v + y][u + x] = c

    def save(self, path):
        write_png(path, W, H, lambda x, y: self.px[y][x])


def write_png(path, w, h, pixel):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(pixel(x, y))

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def dist(x, y, cx, cy):
    return math.hypot(x + 0.5 - cx, y + 0.5 - cy)


IM = PAL["iron_man"]
TI = hexc(IM["titanium"])
TI_DARK = shade(TI, 0.6)
EYE = hexc("#E8FCFF")
CYAN = hexc(IM["arc_emissive"])
ARC = hexc(IM["arc_core"])
BLACK = hexc("#141618")


def reactor(x, y, cx, cy, ring=TI, r_core=1.6, r_glow=2.4, r_ring=3.4):
    d = dist(x, y, cx, cy)
    if d < r_core:
        return ARC
    if d < r_glow:
        return CYAN
    if d < r_ring:
        return ring
    return None


def palm(x, y, w, h, base):
    """Bottom face of a gauntlet/boot: repulsor disc."""
    c = reactor(x, y, w / 2, h / 2, ring=TI_DARK, r_core=1.2, r_glow=2.2, r_ring=3.0)
    return c if c else base


# ======================================================================== suit designs
class Suit:
    """Base design: subclasses override colours and per-face painters. Coordinates are hi-res face-local."""
    main = TI
    trim = TI
    grain = 0.05

    def m(self, x, y, seed=0):
        return metal(self.main, x, y, seed, self.grain)

    def t(self, x, y, seed=0):
        return metal(self.trim, x, y, seed + 3, self.grain)

    # helmet ----------------------------------------------------------------------------------------------------
    def head(self, face):
        return lambda x, y, w, h: self.m(x, y, 1)

    # chestplate: torso + arms ----------------------------------------------------------------------------------
    def body(self, face):
        return lambda x, y, w, h: self.m(x, y, 2)

    def arm(self, face):
        return lambda x, y, w, h: self.m(x, y, 3)

    # boots (humanoid layer, leg region, lower part only) -------------------------------------------------------
    def boot(self, face):
        return lambda x, y, w, h: self.m(x, y, 4) if y >= 14 else None

    # leggings layer ----------------------------------------------------------------------------------------------
    def waist(self, face):
        return lambda x, y, w, h: self.m(x, y, 5) if y >= 16 else None

    def leg(self, face):
        return lambda x, y, w, h: self.m(x, y, 6)

    has_helmet = has_chest = has_legs = has_boots = True

    def paint(self):
        hum, legs = Canvas(), Canvas()
        for f in LAYOUT["head"]:
            if self.has_helmet:
                hum.face("head", f, self.head(f))
        for f in LAYOUT["body"]:
            if self.has_chest:
                hum.face("body", f, self.body(f))
            if self.has_legs:
                legs.face("body", f, self.waist(f))
        for f in LAYOUT["arm"]:
            if self.has_chest:
                hum.face("arm", f, self.arm(f))
        for f in LAYOUT["leg"]:
            if self.has_boots:
                hum.face("leg", f, self.boot(f))
            if self.has_legs:
                legs.face("leg", f, self.leg(f))
        return hum, legs


# ---------------------------------------------------------------------------------------------------- Mark III
class Mark3(Suit):
    main = hexc(IM["crimson"])
    trim = hexc(IM["gold"])
    grain = 0.06

    def gold(self, x, y):
        return self.t(x, y)

    def head(self, face):
        red_dark, gold_dark = shade(self.main, 0.75), shade(self.trim, 0.78)

        def front(x, y, w, h):
            plate = 3 <= x <= 12 and 4 <= y <= 15 and not (y >= 13 and (x < 5 or x > 10)) and not (y >= 15 and (x < 6 or x > 9))
            if plate:
                edge = x in (3, 12) or y == 4 or (y >= 13 and x in (5, 10)) or (y == 15)
                if (y == 7 and (5 <= x <= 6 or 9 <= x <= 10)) or (y == 8 and (4 <= x <= 6 or 9 <= x <= 11)):
                    return EYE
                if y == 12 and 6 <= x <= 9:
                    return gold_dark                       # mouth line
                if y in (10, 11) and x in (4, 11):
                    return gold_dark                       # cheek seams
                return gold_dark if edge else self.gold(x, y)
            if y <= 2 and 7 <= x <= 8:
                return shade(self.main, 1.15)              # forehead ridge
            return self.m(x, y, 1)

        def side(front_edge_right):
            def fn(x, y, w, h):
                fx = x if not front_edge_right else w - 1 - x
                if fx <= 2 and 4 <= y <= 14:
                    return self.gold(x, y) if fx < 2 else gold_dark   # faceplate wraps around
                d = dist(x, y, 8, 8)
                if d < 2.6:
                    return shade(TI, 0.9) if d < 1.6 else TI_DARK      # ear disc
                return self.m(x, y, 11)
            return fn

        def back(x, y, w, h):
            if 7 <= x <= 8:
                return red_dark
            return shade(self.m(x, y, 12), 0.9) if y >= 12 else self.m(x, y, 12)

        def top(x, y, w, h):
            return shade(self.main, 1.12) if 7 <= x <= 8 else self.m(x, y, 13)

        return {"front": front, "right": side(True), "left": side(False), "back": back, "top": top,
                "bottom": lambda x, y, w, h: TI_DARK}[face]

    def body(self, face):
        red_dark = shade(self.main, 0.72)

        def front(x, y, w, h):
            c = reactor(x, y, 8, 7)
            if c:
                return c
            if y == 11 and 2 <= x <= 13:
                return red_dark                            # under-pec line
            if y >= 12 and x in (7, 8):
                return red_dark                            # sternum seam
            if 14 <= y <= 18 and (3 <= x <= 5 or 10 <= x <= 12):
                return self.gold(x, y) if y not in (16,) else shade(self.trim, 0.8)   # gold ab plates
            if 21 <= y:
                return TI                                  # waist joint
            if (x <= 1 or x >= 14) and 3 <= y <= 10:
                return shade(self.trim, 0.9)               # gold side trims at the ribs
            return self.m(x, y, 2)

        def side(x, y, w, h):
            if 10 <= y <= 18 and 2 <= x <= 5:
                return self.gold(x, y)
            return TI if y >= 21 else self.m(x, y, 21)

        def back(x, y, w, h):
            if 7 <= x <= 8:
                return red_dark
            if 3 <= y <= 10 and (3 <= x <= 5 or 10 <= x <= 12):
                return TI_DARK if (x + y) % 2 else TI      # back flaps / flight stabilisers
            return TI if y >= 21 else self.m(x, y, 22)

        return {"front": front, "right": side, "left": side, "back": back,
                "top": lambda x, y, w, h: self.m(x, y, 23), "bottom": lambda x, y, w, h: TI_DARK}[face]

    def arm(self, face):
        def sides(x, y, w, h):
            if y <= 1:
                return shade(self.main, 1.1)
            if face == "right" and 3 <= y <= 9 and 1 <= x <= 6:
                return self.gold(x, y)                     # outer gold bicep plate
            if 10 <= y <= 11:
                return TI                                  # elbow
            if 16 <= y <= 17:
                return self.gold(x, y)                     # gold forearm band
            if y >= 22:
                return TI_DARK                             # glove
            return self.m(x, y, 31)

        if face == "bottom":
            return lambda x, y, w, h: palm(x, y, w, h, TI_DARK)
        if face == "top":
            return lambda x, y, w, h: self.m(x, y, 32)
        return sides

    def boot(self, face):
        if face == "bottom":
            return lambda x, y, w, h: palm(x, y, w, h, BLACK)
        if face == "top":
            return lambda x, y, w, h: None

        def fn(x, y, w, h):
            if y < 13:
                return None
            if y in (13, 14):
                return self.gold(x, y)                     # gold ankle ring
            if y >= 22:
                return BLACK                               # sole
            if face == "front" and y >= 18 and 2 <= x <= 5:
                return shade(self.main, 1.15)              # toe cap highlight
            return self.m(x, y, 41)
        return fn

    def waist(self, face):
        def fn(x, y, w, h):
            if y < 16:
                return None
            if face == "front" and 6 <= x <= 9 and 17 <= y <= 20:
                return self.gold(x, y)                     # codpiece plate
            return TI if y in (16, 17) else self.m(x, y, 51)
        if face in ("top", "bottom"):
            return lambda x, y, w, h: None
        return fn

    def leg(self, face):
        if face in ("top", "bottom"):
            return lambda x, y, w, h: None

        def fn(x, y, w, h):
            if face == "front" and 2 <= y <= 9 and 1 <= x <= 6:
                return self.gold(x, y) if not (y == 9 or x in (1, 6)) else shade(self.trim, 0.8)   # gold thigh plate
            if face == "right" and 3 <= y <= 8 and 2 <= x <= 5:
                return shade(self.trim, 0.9)
            if 11 <= y <= 12:
                return TI                                  # knee
            return self.m(x, y, 61)
        return fn


# ---------------------------------------------------------------------------------------------------- Mark II
class Mark2(Suit):
    main = hexc(PAL["mark2"]["silver"])
    trim = hexc(PAL["mark2"]["seam"])
    grain = 0.07

    def seam(self):
        return shade(self.main, 0.7)

    def head(self, face):
        def front(x, y, w, h):
            if (y == 7 and (5 <= x <= 6 or 9 <= x <= 10)) or (y == 8 and (4 <= x <= 6 or 9 <= x <= 11)):
                return EYE
            outline = (x in (3, 12) and 4 <= y <= 13) or (y == 4 and 3 <= x <= 12) or (y == 14 and 5 <= x <= 10) \
                or (y == 13 and x in (4, 11))
            if outline or (y == 12 and 6 <= x <= 9):
                return self.seam()                         # faceplate outline + mouth
            if 4 < y < 14 and 3 < x < 12:
                return shade(self.m(x, y, 1), 1.08)        # faceplate slightly brighter
            return self.m(x, y, 1)

        def side(x, y, w, h):
            d = dist(x, y, 8, 8)
            if d < 2.6:
                return self.seam() if d >= 1.6 else shade(self.main, 0.85)
            if y == 13:
                return self.seam()
            return self.m(x, y, 11)

        return {"front": front, "right": side, "left": side,
                "back": lambda x, y, w, h: self.seam() if x in (7, 8) else self.m(x, y, 12),
                "top": lambda x, y, w, h: self.seam() if x in (7, 8) else self.m(x, y, 13),
                "bottom": lambda x, y, w, h: TI_DARK}[face]

    def body(self, face):
        def front(x, y, w, h):
            c = reactor(x, y, 8, 7, ring=shade(self.main, 0.6))
            if c:
                return c
            if y == 11 or (y >= 12 and x in (7, 8)) or (y == 16 and 3 <= x <= 12):
                return self.seam()
            if (x in (1, 14)) and 2 <= y <= 19:
                return self.seam()
            return TI if y >= 21 else self.m(x, y, 2)

        def other(x, y, w, h):
            if (face == "back" and x in (7, 8)) or y in (6, 14):
                return self.seam()
            return TI if y >= 21 else self.m(x, y, 22)

        if face in ("top", "bottom"):
            return lambda x, y, w, h: self.m(x, y, 23) if face == "top" else TI_DARK
        return front if face == "front" else other

    def arm(self, face):
        if face == "bottom":
            return lambda x, y, w, h: palm(x, y, w, h, TI_DARK)

        def fn(x, y, w, h):
            if y in (5, 15) or 10 <= y <= 11:
                return self.seam()
            return TI_DARK if y >= 22 else self.m(x, y, 31)
        return fn

    def boot(self, face):
        if face == "bottom":
            return lambda x, y, w, h: palm(x, y, w, h, BLACK)
        if face == "top":
            return lambda x, y, w, h: None
        return lambda x, y, w, h: None if y < 13 else (self.seam() if y in (13, 18) else BLACK if y >= 22 else self.m(x, y, 41))

    def waist(self, face):
        if face in ("top", "bottom"):
            return lambda x, y, w, h: None
        return lambda x, y, w, h: None if y < 16 else (TI if y in (16, 17) else self.m(x, y, 51))

    def leg(self, face):
        if face in ("top", "bottom"):
            return lambda x, y, w, h: None
        return lambda x, y, w, h: self.seam() if y in (6, 11, 12) or (face == "front" and x == 4 and y < 11) else self.m(x, y, 61)


# ---------------------------------------------------------------------------------------------------- Mark I
class Mark1(Suit):
    main = hexc(PAL["mark1"]["scrap_iron"])
    trim = hexc(PAL["mark1"]["rust"])          # leather straps
    grain = 0.12

    def plate(self, x, y, seed):
        """Scrap plates of slightly different tones, riveted at the corners."""
        px, py = x // 6, y // 5
        tone = 0.85 + 0.25 * (noise(px, py, seed) * 0.5 + 0.5)
        c = shade(metal(self.main, x, y, seed, self.grain), tone)
        if x % 6 == 0 or y % 5 == 0:
            return shade(c, 0.7)                           # plate seams
        if x % 6 == 1 and y % 5 == 1:
            return hexc(PAL["mark1"]["rivet"])             # rivet
        return c

    def strap(self, x, y):
        return metal(self.trim, x, y, 9, 0.15)

    def head(self, face):
        def front(x, y, w, h):
            if y in (6, 7) and (2 <= x <= 6 or 9 <= x <= 13):
                return BLACK                               # narrow eye slit
            if 10 <= y <= 13 and x in (5, 7, 8, 10):
                return BLACK                               # breathing slits
            return self.plate(x, y, 1)

        return {"front": front}.get(face, lambda x, y, w, h: TI_DARK if face == "bottom" else self.plate(x, y, 10 + len(face)))

    def body(self, face):
        def front(x, y, w, h):
            if 4 <= x <= 11 and 3 <= y <= 10:
                d = dist(x, y, 8, 7)
                if d < 2.2:
                    return hexc(PAL["mark1"]["chest_light"])   # chest light
                if d < 3.0:
                    return shade(CYAN, 0.7)
                return TI_DARK if x in (4, 11) or y in (3, 10) else shade(self.main, 0.8)   # square frame
            if 17 <= y <= 19:
                return self.strap(x, y)                    # belly strap
            return self.plate(x, y, 2)

        def other(x, y, w, h):
            if 17 <= y <= 19:
                return self.strap(x, y)
            return self.plate(x, y, 20)

        if face == "bottom":
            return lambda x, y, w, h: TI_DARK
        return front if face == "front" else other

    def arm(self, face):
        if face == "bottom":
            return lambda x, y, w, h: shade(self.main, 0.6)    # no repulsors on the Mark I
        return lambda x, y, w, h: self.strap(x, y) if y in (6, 7, 16, 17) else self.plate(x, y, 31)

    def boot(self, face):
        if face == "top":
            return lambda x, y, w, h: None
        if face == "bottom":
            return lambda x, y, w, h: BLACK
        return lambda x, y, w, h: None if y < 12 else (self.strap(x, y) if y in (12, 13) else BLACK if y >= 22 else self.plate(x, y, 41))

    def waist(self, face):
        if face in ("top", "bottom"):
            return lambda x, y, w, h: None
        return lambda x, y, w, h: None if y < 16 else (self.strap(x, y) if y in (16, 17, 18) else self.plate(x, y, 51))

    def leg(self, face):
        if face in ("top", "bottom"):
            return lambda x, y, w, h: None
        return lambda x, y, w, h: self.strap(x, y) if y in (4, 5) else self.plate(x, y, 61)


# ---------------------------------------------------------------------------------------------- Prototype rig
class PrototypeRig(Suit):
    """Bare repulsor frame for flight tests: harness on the torso, gauntlets on the forearms, mechanical boots."""
    main = hexc(PAL["prototype_rig"]["frame"])
    trim = hexc(PAL["prototype_rig"]["copper"])
    grain = 0.08
    has_helmet = False
    has_legs = False

    def frame(self, x, y, seed):
        return metal(self.main, x, y, seed, self.grain)

    def wire(self, x, y):
        return metal(self.trim, x, y, 5, 0.1)

    def body(self, face):
        def front(x, y, w, h):
            c = reactor(x, y, 8, 7, ring=hexc(PAL["prototype_rig"]["frame_shade"]))
            if c:
                return c
            if x in (3, 4, 11, 12):
                return self.frame(x, y, 2)                 # shoulder straps
            if y in (12, 13) or y >= 21:
                return self.frame(x, y, 3)                 # chest band + belt
            if (x == 6 or x == 9) and 10 <= y <= 20:
                return self.wire(x, y)                     # copper wiring to the reactor
            return None

        def back(x, y, w, h):
            if x in (3, 4, 11, 12) or y in (12, 13) or y >= 21:
                return self.frame(x, y, 4)
            if 4 <= y <= 10 and 6 <= x <= 9:
                return shade(self.main, 0.7)               # battery pack
            return None

        def side(x, y, w, h):
            return self.frame(x, y, 5) if y in (12, 13) or y >= 21 else None

        return {"front": front, "back": back, "right": side, "left": side,
                "top": lambda x, y, w, h: self.frame(x, y, 6) if x in (3, 4, 11, 12) else None,
                "bottom": lambda x, y, w, h: None}[face]

    def arm(self, face):
        if face == "bottom":
            return lambda x, y, w, h: palm(x, y, w, h, shade(self.main, 0.6))
        if face == "top":
            return lambda x, y, w, h: None

        def fn(x, y, w, h):
            if y in (3, 4):
                return self.frame(x, y, 7)                 # bicep strap
            if y < 12:
                return None
            if y in (12, 13):
                return shade(self.main, 0.7)               # gauntlet cuff
            if face == "front" and x in (2, 5) and y < 21:
                return self.wire(x, y)
            return self.frame(x, y, 8)
        return fn

    def boot(self, face):
        if face == "bottom":
            return lambda x, y, w, h: palm(x, y, w, h, BLACK)
        if face == "top":
            return lambda x, y, w, h: None

        def fn(x, y, w, h):
            if y < 12:
                return None
            if y in (12, 13):
                return shade(self.main, 0.7)
            if face in ("right", "left") and 15 <= y <= 19 and x in (2, 5):
                return self.wire(x, y)                     # exposed actuators
            return BLACK if y >= 22 else self.frame(x, y, 9)
        return fn


SUITS = {"mark3": Mark3(), "mark2": Mark2(), "mark1": Mark1(), "prototype_rig": PrototypeRig()}


def front_preview(name, hum, legs):
    """Flat front-view mock-up (helmet, torso, arms, legs+boots), 6x upscale, for quick review without the game."""
    def face_px(canvas, part, face):
        u, v, w, h = (c * S for c in LAYOUT[part][face])
        return [[canvas.px[v + y][u + x] for x in range(w)] for y in range(h)]

    def over(a, b):
        return b if b[3] > 0 else a

    head, body, arm = face_px(hum, "head", "front"), face_px(hum, "body", "front"), face_px(hum, "arm", "front")
    leg_l, boot = face_px(legs, "leg", "front"), face_px(hum, "leg", "front")
    waist = face_px(legs, "body", "front")
    cw, ch = 16 * S, 32 * S
    img = [[(40, 44, 52, 255)] * cw for _ in range(ch)]

    def blit(src, ox, oy, mirror=False):
        for y, row in enumerate(src):
            for x, c in enumerate(row):
                xx = ox + (len(row) - 1 - x if mirror else x)
                img[oy + y][xx] = over(img[oy + y][xx], c)

    blit(head, 4 * S, 0)
    blit(waist, 4 * S, 8 * S)
    blit(body, 4 * S, 8 * S)
    blit(arm, 0, 8 * S)
    blit(arm, 12 * S, 8 * S, mirror=True)
    for ox, m in ((4 * S, False), (8 * S, True)):
        blit(leg_l, ox, 20 * S, m)
        blit(boot, ox, 20 * S, m)
    k = 6
    write_png(PREVIEW / f"{name}_front.png", cw * k, ch * k, lambda x, y: img[y // k][x // k])


def main():
    for name, suit in SUITS.items():
        hum, legs = suit.paint()
        hum.save(TEX / "humanoid" / f"{name}.png")
        legs.save(TEX / "humanoid_leggings" / f"{name}.png")
        front_preview(name, hum, legs)
    print("suit textures written to", TEX)


if __name__ == "__main__":
    main()
