"""Last step of the suit textures: twice the pixels, smooth diagonals, bevelled plates, sheen on metal.

Painters draw flat colours at 2 pixels per unit; this turns each face into 4 pixels per unit, lit from the top left like the
icons. A painter marked @fine draws at 4 pixels per unit itself and only gets the light.
"""
import numpy as np

SCALE = 2


def fine(painter):
    painter.fine = True
    return painter


def coarse(painter, face, x, y, w, h):
    """A usual painter seen from a fine one."""
    return painter(face, x // SCALE, y // SCALE, w // SCALE, h // SCALE)


def inside(points, x, y):
    """How far (x, y) is out of a convex polygon given clockwise on screen: negative inside, in pixels."""
    far = -1e9
    for (x1, y1), (x2, y2) in zip(points, points[1:] + points[:1]):
        dx, dy = x2 - x1, y2 - y1
        far = max(far, ((x - x1) * dy - (y - y1) * dx) / (dx * dx + dy * dy) ** 0.5)
    return far


def near(x, y, x1, y1, x2, y2):
    """Distance to a segment."""
    dx, dy = x2 - x1, y2 - y1
    s = max(0, min(1, ((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy)))
    return ((x - x1 - s * dx) ** 2 + (y - y1 - s * dy) ** 2) ** 0.5


def same(a, b):
    """The same material, lit or shaded: close hue, and not black against white."""
    ma, mb = a[..., :3].max(-1), b[..., :3].max(-1)
    hue = np.abs(a[..., :3] / np.maximum(ma, 1)[..., None] - b[..., :3] / np.maximum(mb, 1)[..., None]).max(-1)
    ratio = np.maximum(ma, mb) / np.maximum(np.minimum(ma, mb), 1)
    return ((hue < .17) & (ratio < 1.9) | (np.maximum(ma, mb) < 34)) & ((a[..., 3] > 0) == (b[..., 3] > 0))


def shifted(a, dy, dx):
    """a moved so that [y, x] reads its neighbour at (y + dy, x + dx); edges repeat."""
    h, w = a.shape[:2]
    return a[np.clip(np.arange(h) + dy, 0, h - 1)][:, np.clip(np.arange(w) + dx, 0, w - 1)]


def double(g):
    """Scale2x: corners take the colour their two neighbours agree on, so that slanted lines stay thin and smooth."""
    up, down, left, right = shifted(g, -1, 0), shifted(g, 1, 0), shifted(g, 0, -1), shifted(g, 0, 1)
    out = np.repeat(np.repeat(g, 2, 0), 2, 1)
    clear = ~same(up, down) & ~same(left, right)
    for oy, ox, v, h in ((0, 0, up, left), (0, 1, up, right), (1, 0, down, left), (1, 1, down, right)):
        take = clear & same(v, h)
        out[oy::2, ox::2][take] = v[take]
    return out


def border(g, dy, dx):
    """Where the neighbour is another material, or the end of the face."""
    b = ~same(g, shifted(g, dy, dx))
    if dy:
        b[0 if dy < 0 else -1] = True
    else:
        b[:, 0 if dx < 0 else -1] = True
    return b


def finish(g, face, metal, glowing, is_fine):
    """g: (h, w, 4) floats as painted. Returns the face at 4 pixels per unit."""
    if not is_fine:
        g = double(g)
    h, w = g.shape[:2]
    keep = np.zeros((h, w), bool)
    for c in glowing:
        keep |= (g == c).all(-1)
    raw = g.copy()
    if metal and not is_fine:                       # the grain goes, the light below replaces it
        for _ in range(2):
            total, weight = g.copy(), np.ones((h, w, 1))
            for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
                n = shifted(g, dy, dx)
                ok = same(raw, shifted(raw, dy, dx))[..., None]
                total, weight = total + n * ok, weight + ok
            g = total / weight
    light = np.ones((h, w))
    up, down, left, right = border(raw, -1, 0), border(raw, 1, 0), border(raw, 0, -1), border(raw, 0, 1)
    tall = ~((up | shifted(up, -1, 0)) & (down | shifted(down, 1, 0)))      # too thin to have an edge of its own
    wide = ~((left | shifted(left, 0, -1)) & (right | shifted(right, 0, 1)))
    k = 1.0 if metal else .45
    if face != "bottom":
        light += k * (.34 * (up & tall) + .12 * (shifted(up, -1, 0) & ~up & tall))
        light -= k * (.36 * (down & tall) + .16 * (shifted(down, 1, 0) & ~down & tall))
        light += k * .12 * (left & wide & ~down)
        light -= k * .18 * (right & wide)
    if face not in ("top", "bottom"):
        t = (np.arange(h) + .5) / h
        if metal:
            sheen = .10 - .26 * t + (.16 * np.exp(-((t - .24) / .09) ** 2) if h >= 10 else 0)
        else:
            sheen = .06 - .14 * t
        light += np.broadcast_to(np.asarray(sheen)[:, None], (h, w))
    light = np.round(light / .07) * .07 if metal else light                 # steps, as in pixel art
    rgb = g[..., :3]
    grey = rgb.mean(-1, keepdims=True)
    rgb = np.clip(grey + (rgb - grey) * (1.14 if metal else 1.10), 0, 255) * 1.06
    f = light[..., None]
    lit = rgb + (255 - rgb) * np.clip(f - 1, 0, 1) * .8 + rgb * np.clip(f - 1, 0, 1) * .3
    dark = rgb * np.clip(f, 0, 1) * np.where(f < 1, np.array([1, .97, 1.03]), 1)
    out = np.dstack([np.clip(np.where(f > 1, lit, dark), 0, 255), g[..., 3]])
    out[keep] = raw[keep]
    out[raw[..., 3] == 0] = 0
    return np.round(out)
