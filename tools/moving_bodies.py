"""What the bodies of Morag (morag_bodies.py) and of the Dark Elves (svartalf_bodies.py) are written with: like the suits, and pieces that turn by themselves or
are not always there. In the file each of these says what it hangs from and where; client SuitModelLoader.loadMoving gives it that name under that part.
"""
import json

import numpy as np
from PIL import Image

import gen_suit_models as g
from gen_suit_models import noise, rect, run, shade
from hydra_bodies import line, save
from shield_bodies import mix, parts_of
from suit_finish import fine

ROOTS = {"root": (0, 0, 0), "head": (0, 0, 0), "body": (0, 0, 0), "right_arm": (-5, 2, 0), "left_arm": (5, 2, 0), "right_leg": (-1.9, 12, 0), "left_leg": (1.9, 12, 0)}


class Moving:
    """Boxes counted from `at`, itself counted from the pivot of `on`: a part of the body, "root", or another of these. Mirrored: written for the right side."""

    def __init__(self, name, on, at, boxes, mirror=False):
        self.name, self.on, self.at, self.boxes, self.mirror = name, on, at, boxes, mirror
        for b in boxes:
            b.part = name

    def to_json(self):
        return {"name": self.name, "on": self.on, "at": list(self.at), **({"mirror": True} if self.mirror else {}), "boxes": [b.to_json() for b in self.boxes]}


def both(name, limb, at, boxes):
    """The same on each side; `limb` is "arm", "leg", or what they both hang from."""
    sided = limb in ("arm", "leg")
    return [Moving(f"right_{name}", f"right_{limb}" if sided else limb, at, boxes), Moving(f"left_{name}", f"left_{limb}" if sided else limb, (-at[0], at[1], at[2]), boxes, True)]


def flatten(moving):
    """Each box once, though a mirror image shows it twice."""
    seen = {}
    for m in moving:
        for b in m.boxes:
            seen[id(b)] = b
    return list(seen.values())


# ---------------------------------------------------------------------------------------------------------------- painters
def plated(colour, edge, *cuts, topped=True, w=0.13, **faces):
    """A plate whose lower edge is of another metal, all around, and that of its top with `topped`; `cuts` are lines on its front and back."""
    g_ = g.seam(colour)

    @fine
    def rim(face, x, y, wide, high):
        if face not in ("top", "bottom") and high > 3 and y >= high - 2:
            return edge if y < high - 1 or high < 6 else shade(edge, 0.62)
        if topped and face == "top" and min(wide, high) > 5 and y >= high - 1:
            return shade(edge, 0.9)
        return run(body, face, x, y, wide, high)
    body = g.panel(colour, **{**faces, "front": [*[t for c in cuts for t in line(g_, *c, w=w)], *faces.get("front", ())], "back": [*[t for c in cuts for t in line(g_, *c, w=w)], *faces.get("back", ())]})
    rim.metal = True
    return rim


def veined(paint, colour, seed, many=2, dark=None, only=None):
    """The same painter, with veins of light that branch across each face; `dark` is what they burn around them."""
    dark = dark or shade(colour, 0.30)
    kept = {}

    def network(face, w, h):
        """Broken lines from one edge to another, worn into the face once and kept."""
        key = (face, w, h)
        if key not in kept:
            field = np.full((h, w), 9.0)
            for k in range(many):
                n = lambda i: 0.5 + 0.5 * noise(i, k * 13 + len(face), seed)  # noqa: E731
                tall = h >= w
                along, across = (h, w) if tall else (w, h)
                at, way = n(1) * across, 1
                for step in range(along):
                    if step % 5 == 0:
                        way = (n(step + 2) - 0.5) * 2.2
                    at = min(across - 1, max(0, at + way * 0.5))
                    trace(field, tall, step, at)
                    if step % 11 == 5 and n(step + 40) > 0.35:           # a branch that dies
                        side, b = (1 if n(step + 60) > 0.5 else -1), at
                        for j in range(1, 3 + int(5 * n(step + 80))):
                            b += side * 0.9
                            if 0 <= b < across and step + j < along:
                                trace(field, tall, step + j, b, 0.2)
            kept[key] = field
        return kept[key]

    def trace(field, tall, along, across, more=0.0):
        h, w = field.shape
        for j in range(-2, 3):
            i = int(round(across)) + j
            y, x = (along, i) if tall else (i, along)
            if 0 <= y < h and 0 <= x < w:
                field[y, x] = min(field[y, x], abs(i - across) + more)

    @fine
    def art(face, x, y, w, h):
        c = run(paint, face, x, y, w, h)
        if not c or c[3] == 0 or face == "bottom" or min(w, h) < 3 or only and face not in only:
            return c
        d = network(face, w, h)[y, x]
        return colour if d <= 0.55 else mix(c, dark, 0.75) if d <= 1.4 else c
    art.metal = getattr(paint, "metal", False)
    return art


def fist(hide, sleeve=(), top=8.4):
    """Where an arm ends: a glove, the fingers told apart, and on what one sees of it when it is raised the four of them closed, the thumb across."""
    dark, lit = shade(hide, 0.45), shade(hide, 2.0)
    cuff = [rect(hide, 0, top, 4, 12), *line(lit, (0, top + 0.1), (4, top + 0.1), w=0.09), *line(dark, (0, top + 0.4), (4, top + 0.4), w=0.09), *line(dark, (0, 10.2), (4, 10.2), w=0.09)]
    fingers = [t for x in (1, 2, 3) for t in line(dark, (x, 10.6), (x, 12), w=0.1)] + [t for x in (0.5, 1.5, 2.5, 3.5) for t in line(lit, (x - 0.2, 10.5), (x + 0.2, 10.5), w=0.1)]
    end = [rect(hide, 0, 0, 4, 4), *[t for x in (1, 2, 3) for t in line(dark, (x, 0), (x, 2.7), w=0.1)], *[t for x in (0.5, 1.5, 2.5, 3.5) for t in line(shade(hide, 1.5), (x, 0.4), (x, 2.2), w=0.14)], *line(dark, (0, 2.8), (4, 2.8)),
           *line(shade(hide, 1.5), (0.5, 3.3), (2.8, 3.3), w=0.2)]
    return {"front": [*sleeve, *cuff, *fingers], "back": [*sleeve, *cuff, *fingers], "sides": [*sleeve, *cuff, *fingers], "bottom": end}


# ---------------------------------------------------------------------------------------------------------------- what comes out
def painted(name, boxes, height):
    g.paint_boxes(name, boxes)
    res = g.PX * g.SCALE
    art = np.zeros((height * res, g.ATLAS_W * res, 4), np.uint8)
    for b in boxes:
        for side, area in b.faces().items():
            u, v, tex = int((area[0] + b.uv[0]) * res), int((area[1] + b.uv[1]) * res), b.tex[side]
            art[v:v + tex.shape[0], u:u + tex.shape[1]] = tex
    return art


def publish(folder, name, states, glows, dull=()):
    """states: what each picture is called after the name of the body -> (boxes, moving), the same boxes in the same order, only painted otherwise. Nothing one sees
    shines in those of `dull`."""
    out = g.ASSETS / "textures" / "entity" / folder
    out.mkdir(parents=True, exist_ok=True)
    first, height = None, 0
    for suffix, (body, moving) in states.items():
        boxes = body + flatten(moving)
        if first is None:
            first, height = boxes, g.pack(boxes)
            (g.ASSETS / "suit_models" / f"{name}.json").write_text(json.dumps({"texture_size": [g.ATLAS_W, height], "slots": {"all": parts_of(body)}, "moving": [m.to_json() for m in moving]}, indent=1) + "\n",
                                                                   encoding="utf-8", newline="\n")
        for a, b in zip(first, boxes, strict=True):
            assert (a.size, a.pos, a.rot) == (b.size, b.pos, b.rot), f"{name}{suffix}: not the same body"
            b.uv = a.uv
        art = painted(name, boxes, height)
        save(art, out / f"{name}{suffix}.png")
        glow = np.where(np.any([(art == c).all(-1) for c in glows], 0)[..., None], art, 0).astype(np.uint8)
        if glow.any() and suffix not in dull:
            save(glow, out / f"{name}{suffix}_glow.png")
    print(name, len(first), "boxes, atlas", g.ATLAS_W, "x", height)


# ---------------------------------------------------------------------------------------------------------------- seen without the game
def matrix(x, y, z):
    (sx, cx), (sy, cy), (sz, cz) = ((np.sin(a), np.cos(a)) for a in (x, y, z))
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])


def stood(body, moving, pose=None, hidden=()):
    """Every pixel of it in that pose, as points. pose: part -> angles in radians, or (angles, where it is moved to)."""
    import preview_suits as view
    pose, world, points, colours = pose or {}, {}, [], []

    def place(name, up, at):
        turn, moved = pose.get(name, (0, 0, 0)), None
        if len(turn) == 2:
            turn, moved = turn
        m, o = up
        world[name] = m @ matrix(*turn), o + m @ np.array(at if moved is None else moved, float)

    def add(name, boxes, mirror):
        if not boxes:
            return
        parts = [b.part for b in boxes]
        for b in boxes:
            b.part = "_"
        p, c = view.cloud(boxes)
        for b, part in zip(boxes, parts):
            b.part = part
        m, o = world[name]
        points.append(p * ((-1, 1, 1) if mirror else (1, 1, 1)) @ m.T + o)
        colours.append(c)
    g.PIVOTS["_"] = [(0, 0, 1)]
    for name, at in ROOTS.items():
        place(name, (np.eye(3), np.zeros(3)), at)
        limb = name.split("_")[-1]
        add(name, [b for b in body if b.part in (name, limb)], name.startswith("left_"))
    gone = set(hidden)
    for m in moving:
        place(m.name, world[m.on], m.at)
        if m.on in gone or m.name in gone:
            gone.add(m.name)
        else:
            add(m.name, m.boxes, m.mirror)
    return np.concatenate(points), np.concatenate(colours)


def hand(turn, at=(-1, 9, 0), shoulder=(-5, 2, 0)):
    """Where that point of the arm is once it has turned."""
    return tuple(np.array(shoulder) + matrix(*turn) @ np.array(at, float))


def reach(point, shoulder=(5, 2, 0)):
    """How an arm turns for its hand to go towards that point. As in client Holding."""
    d = np.array(point, float) - shoulder
    d /= np.linalg.norm(d)
    return -np.arccos(d[1]), np.arctan2(-d[0], -d[2]), 0


def shown(cloud, yaws, scale=11, wide=30, high=38, top=-13, tilt=0.0, zoom=1):
    """No more than 19 pixels to a unit: the points are 20 apart; beyond that, `zoom`."""
    points, colours = cloud
    out = []
    for yaw in yaws:
        p = points @ (matrix(np.radians(tilt), 0, 0) @ matrix(0, np.radians(yaw), 0)).T
        x, y = ((p[:, 0] + wide / 2) * scale).astype(int), ((p[:, 1] - top) * scale).astype(int)
        ok = (x >= 0) & (x < wide * scale) & (y >= 0) & (y < high * scale)
        order = np.argsort(-p[ok, 2], kind="stable")
        img = np.full((int(high * scale), int(wide * scale), 3), 122, np.uint8)
        img[y[ok][order], x[ok][order]] = np.clip(colours[ok][order], 0, 255)
        out.append(img.repeat(zoom, 0).repeat(zoom, 1))
    return np.concatenate(out, 1)


def sheet(path, *rows):
    wide = max(r.shape[1] for r in rows)
    rows = [np.pad(r, ((0, 0), (0, wide - r.shape[1]), (0, 0)), constant_values=122) for r in rows]
    path.parent.mkdir(exist_ok=True)
    Image.fromarray(np.concatenate(rows)).save(path)
