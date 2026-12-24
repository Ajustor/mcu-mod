"""Contact sheets, twelve pictures each: sheet.py <folder of .png> <output prefix>."""
import glob
import os
import sys

from PIL import Image, ImageDraw

W, H = 640, 360
files = sorted(glob.glob(os.path.join(sys.argv[1], "*.png")))
for k in range(0, len(files), 12):
    group = files[k:k + 12]
    sheet = Image.new("RGB", (W * 3, H * ((len(group) + 2) // 3)))
    for i, f in enumerate(group):
        image = Image.open(f).convert("RGB").resize((W, H))
        ImageDraw.Draw(image).text((5, 5), os.path.basename(f), fill="white")
        sheet.paste(image, (i % 3 * W, i // 3 * H))
    sheet.save(f"{sys.argv[2]}_{k // 12}.png")
