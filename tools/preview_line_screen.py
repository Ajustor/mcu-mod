"""What the screen of the production line could be, in the smallest window of the game (320 by 240): choosing a suit, then making it.

Usage: python tools/preview_line.py --screen     -> build/line/screen.png

In the look of the screens of the mod (Sheet), at the size of that of the JARVIS server. What a suit takes is read from the recipes, the letters
and the objects of the game from its own file, wherever Gradle put it; how much of it the chests hold is made up.
"""
import json
import math
import zipfile
from collections import Counter
from io import BytesIO
from pathlib import Path

import numpy as np
from PIL import Image

import preview_line as line

ROOT, OUT = line.ROOT, line.OUT
GENERATED = ROOT / "src" / "main" / "generated"
SCALE, W, H = 3, 320, 240
WIDTH, HEIGHT = 304, 232
# Sheet
PAPER, WELL, HOVER, EDGE, FAINT, INK, SOFT, WHITE = ((17, 27, 38), (11, 18, 25), (26, 39, 51), (51, 73, 92), (42, 59, 74), (201, 211, 220), (123, 140, 155), (255, 255, 255))
STAND = -1.68
CYAN, AMBER, GREEN, DARK = (76, 203, 255), (255, 160, 46), (127, 201, 138), (16, 22, 28)
SUITS = [2, 3, 4, 5, 6, 7, 8, 9, 10, 39, 42, 43, 44, 45, 46, 47]
PIECES = (("boots", "Bottes"), ("leggings", "Jambes"), ("chestplate", "Torse"), ("helmet", "Casque"))
VANILLA = {"red_dye": "Teinture rouge", "diamond": "Diamant", "diamond_boots": "Bottes en diamant", "diamond_leggings": "Jambières en diamant", "diamond_chestplate": "Plastron en diamant",
           "diamond_helmet": "Casque en diamant", "glass_pane": "Vitre"}
# Made up, for the picture.
CHESTS = {"gold_titanium_ingot": 9, "red_dye": 31, "diamond": 6, "repulsor_emitter": 4, "advanced_circuit": 4, "diamond_boots": 1, "diamond_leggings": 1, "diamond_chestplate": 0, "diamond_helmet": 1}


class Game:
    """What is taken from the file of the game: its letters and its objects."""

    def __init__(self):
        jars = sorted((Path.home() / ".gradle" / "caches" / "fabric-loom").glob("*/minecraft-client.jar"))
        self.jar, self.letters, self.sheets = zipfile.ZipFile(jars[-1]), {}, {}
        for one in json.loads(self.jar.read("assets/minecraft/font/include/default.json"))["providers"]:
            if one["type"] != "bitmap":
                continue
            art = np.asarray(self.picture("textures/" + one["file"].split(":")[1]))[..., 3] > 0
            tall, wide = art.shape[0] // len(one["chars"]), art.shape[1] // len(one["chars"][0])
            for row, chars in enumerate(one["chars"]):
                for column, char in enumerate(chars):
                    if char != "\0" and char not in self.letters:
                        cell = art[row * tall:(row + 1) * tall, column * wide:(column + 1) * wide]
                        used = np.where(cell.any(0))[0]
                        self.letters[char] = (cell[:, :used[-1] + 1 if len(used) else 0], one["ascent"])
        self.words = json.loads((GENERATED / "assets/mcu/lang/fr_fr.json").read_text(encoding="utf-8"))

    def picture(self, path):
        return Image.open(BytesIO(self.jar.read("assets/minecraft/" + path))).convert("RGBA")

    def item(self, name):
        own = line.ASSETS / "textures" / "item" / f"{name}.png"
        return Image.open(own).convert("RGBA") if own.exists() else self.picture(f"textures/item/{name}.png")

    def name(self, item):
        return VANILLA.get(item) or self.words["item.mcu." + item]

    def width(self, text):
        return sum(4 if c == " " else self.letters[c][0].shape[1] + 1 for c in text) - 1

    def cut(self, text, width):
        if self.width(text) <= width:
            return text
        while text and self.width(text.rstrip() + "…") > width:
            text = text[:-1]
        return text.rstrip() + "…"


class Page:
    """One window, a pixel of it for one of the game; pictures finer than that are laid on it at the end."""

    def __init__(self, game, behind):
        self.game, self.a, self.over = game, behind, []

    def fill(self, x1, y1, x2, y2, colour, alpha=1.0):
        part = self.a[max(0, y1):y2, max(0, x1):x2]
        part[:] = part * (1 - alpha) + np.array(colour, float) * alpha

    def plate(self, x, y, w, h, colour, right, left, alpha=1.0):
        for i in range(right):
            self.fill(x, y + i, x + w - right + i, y + i + 1, colour, alpha)
        self.fill(x, y + right, x + w, y + h - left, colour, alpha)
        for i in range(left):
            self.fill(x + i + 1, y + h - left + i, x + w, y + h - left + i + 1, colour, alpha)

    def frame(self, x, y, w, h, colour, right, left):
        self.fill(x, y, x + w - right, y + 1, colour)
        self.fill(x + left, y + h - 1, x + w, y + h, colour)
        self.fill(x, y + 1, x + 1, y + h - left, colour)
        self.fill(x + w - 1, y + right, x + w, y + h - 1, colour)
        for i in range(right):
            self.fill(x + w - right + i, y + i, x + w - right + i + 1, y + i + 1, colour)
        for i in range(left):
            self.fill(x + i, y + h - left + i, x + i + 1, y + h - left + i + 1, colour)

    def text(self, text, x, y, colour, scale=1):
        for char in text:
            if char == " ":
                x += 4 * scale
                continue
            cell, ascent = self.game.letters[char]
            for row, column in zip(*np.where(cell)):
                top = y + (7 - ascent + row) * scale
                self.fill(x + column * scale, top, x + (column + 1) * scale, top + scale, colour)
            x += (cell.shape[1] + 1) * scale

    def right(self, text, x, y, colour):
        self.text(text, x - self.game.width(text), y, colour)

    def middle(self, text, x, y, colour):
        self.text(text, x - self.game.width(text) // 2, y, colour)

    def item(self, name, x, y, size=16):
        self.over.append((self.game.item(name).resize((size * SCALE, size * SCALE), Image.NEAREST), x, y))

    def disc(self, x, y, radius, colour):
        for row in range(-radius, radius):
            half = round(math.sqrt(radius * radius - (row + 0.5) ** 2))
            self.fill(x - half, y + row, x + half, y + row + 1, colour)

    def done(self):
        img = Image.fromarray(np.clip(self.a, 0, 255).astype(np.uint8)).resize((W * SCALE, H * SCALE), Image.NEAREST)
        for one, x, y in self.over:
            img.paste(one, (x * SCALE, y * SCALE), one)
        return img


def needs(suit, pieces=PIECES):
    """What those pieces take, the most of it first."""
    all_ = Counter()
    for piece, _ in pieces:
        recipe = json.loads((GENERATED / f"data/mcu/recipe/mark{suit}_{piece}.json").read_text(encoding="utf-8"))
        for sign in "".join(recipe["pattern"]).replace(" ", ""):
            all_[recipe["key"][sign].split(":")[1]] += 1
    return all_.most_common()


def statue(suit, size, made=4, making=False):
    """The suit alone, as the screen would turn it slowly; what is not made yet is only in bare metal."""
    things, _, own = line.load(f"mark{suit}")
    canvas = line.Canvas((-24, 6, 7.0, (STAND, 1.13, 0)), (size[0] * SCALE * 2, size[1] * SCALE * 2), 6.0)
    canvas.img[:], canvas.depth[:] = WELL, 1e9
    for i, piece in enumerate(line.PIECES):
        finish = line.Finish()
        if i >= made:
            finish.painted, finish.lamps = 9.0, 0
        canvas.draw(own.at(piece, line.PLACED, finish), things)
    img = canvas.img.copy()
    if making:                                                  # not there yet: as a drawing on the paper
        far = canvas.depth < 1e9
        tone = img @ (0.3, 0.59, 0.11) / 150
        level = np.array([canvas.on((STAND, 0.1 + 12 * 0.0586, 0))[1]])
        rows = np.arange(img.shape[0])[:, None] < level
        img = np.where((far & rows)[..., None], np.array(WELL) + tone[..., None] * (np.array(CYAN) - WELL) * 0.45, img)
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((size[0] * SCALE, size[1] * SCALE), Image.BOX).convert("RGBA")


def window(game, behind, suit, at=None):
    """@param at the piece it is at and how far, or None while one chooses"""
    page = Page(game, behind)
    x, y, making = (W - WIDTH) // 2, max(2, (H - HEIGHT) // 2), at is not None
    page.plate(x, y, WIDTH, HEIGHT, PAPER, 12, 12, 0.965)
    page.frame(x, y, WIDTH, HEIGHT, EDGE, 12, 12)
    page.disc(x + 17, y + 13, 7, CYAN)
    page.disc(x + 17, y + 13, 5, WELL)
    page.disc(x + 17, y + 13, 2, WHITE if making else CYAN)
    state = "En marche" if making else "Prête"
    chip = game.width(state) + 14
    page.plate(x + WIDTH - 10 - chip, y + 6, chip, 14, WELL, 4, 0)
    page.frame(x + WIDTH - 10 - chip, y + 6, chip, 14, CYAN, 4, 0)
    page.text(state, x + WIDTH - 3 - chip, y + 9, CYAN)
    page.text("PRODUCTION", x + 30, y + 5, CYAN, 2)
    page.fill(x + 1, y + 26, x + WIDTH - 1, y + 27, CYAN)

    left, top, tall = x + 8, y + 32, 158
    # The suits.
    first = 9
    for i, mark in enumerate(SUITS[first - 3:first + 7]):
        row, on = top + i * 16 - 1, mark == suit
        if row + 16 > top + tall:
            break
        if on:
            page.fill(left, row, left + 74, row + 15, HOVER)
            page.fill(left, row, left + 2, row + 15, CYAN)
        page.fill(left, row + 15, left + 74, row + 16, FAINT)
        page.item(f"mark{mark}_helmet", left + 4, row + 1, 14)
        name = game.words[f"suit.mcu.mark{mark}"]
        page.text(game.cut(name, 50), left + 21, row + 4, WHITE if on else SOFT if making else INK)
    page.fill(left + 75, top + 46, left + 77, top + 46 + 90, SOFT)

    # The one that is chosen.
    middle, wide = left + 82, 90
    page.plate(middle, top, wide, tall, WELL, 4, 4)
    page.frame(middle, top, wide, tall, EDGE, 4, 4)
    page.over.append((statue(suit, (wide - 2, tall - 20), at[0] if making else 4, making), middle + 1, top + 4))
    page.middle(game.words[f"suit.mcu.mark{suit}"], middle + wide // 2, top + tall - 12, WHITE)

    # What it takes.
    right, room = middle + wide + 6, WIDTH - 16 - 82 - 90 - 6
    rest = PIECES[at[0] + 1:] if making else PIECES
    page.text("Reste à prendre" if making else "Il faut", right, top, SOFT)
    lacking = 0
    for i, (item, count) in enumerate(needs(suit, rest)):
        row, there = top + 10 + i * 16, 99 if making else CHESTS[item]
        enough = there >= count
        lacking += not enough
        page.fill(right, row + 16, right + room, row + 17, FAINT)
        page.item(item, right, row)
        number = f"×{count}" if making else f"{min(there, 99)}/{count}"
        page.right(number, right + room, row + 5, INK if enough else AMBER)
        page.text(game.cut(game.name(item), room - 24 - game.width(number)), right + 19, row + 5, INK if enough else AMBER)

    # Where it is at, and the one thing to press.
    foot, key = top + tall + 6, 78
    gap, one = 4, (WIDTH - 16 - key - 6 - 3 * 4) // 4
    for i, (_, name) in enumerate(PIECES):
        cell = left + i * (one + gap)
        part = 0 if not making else 1 if i < at[0] else at[1] if i == at[0] else 0
        page.text(name, cell, foot, WHITE if making and i == at[0] else INK if part else SOFT)
        page.fill(cell, foot + 11, cell + one, foot + 15, WELL)
        page.fill(cell, foot + 14, cell + one, foot + 15, EDGE)
        page.fill(cell, foot + 11, cell + round(one * part), foot + 15, CYAN)
    words = "Encore 28 s" if making else f"Il manque {lacking} ingrédients" if lacking > 1 else "Il manque 1 ingrédient" if lacking else "4 pièces, 1 min 20 s"
    page.text(words, left, foot + 19, SOFT if making or not lacking else AMBER)
    button = x + WIDTH - 8 - key
    if making or lacking:
        page.plate(button, foot + 3, key, 18, WELL, 4, 0)
        page.frame(button, foot + 3, key, 18, EDGE, 4, 0)
        page.middle("Arrêter" if making else "Fabriquer", button + key // 2, foot + 8, INK if making else SOFT)
    else:
        page.plate(button, foot + 3, key, 18, CYAN, 4, 0)
        page.middle("Fabriquer", button + key // 2, foot + 8, DARK)
    return page.done()


def main():
    game = Game()
    behind = Image.open(OUT / "4.png").resize((W * 5 // 4, W * 5 // 4 * 440 // 520), Image.BOX).crop((40, 40, 40 + W, 40 + H)).convert("RGB")
    dim = lambda: np.asarray(behind).astype(float) * 0.35
    both = [window(game, dim(), 43), window(game, dim(), 43, (2, 0.62))]
    out = Image.new("RGB", (2 * W * SCALE + 20, H * SCALE), (230, 230, 230))
    for i, one in enumerate(both):
        out.paste(one, (i * (W * SCALE + 20), 0))
    out.save(OUT / "screen.png")
    print(OUT / "screen.png")


if __name__ == "__main__":
    main()
