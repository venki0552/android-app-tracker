#!/usr/bin/env python3
"""Builds the Google Play listing pictures.

  screenshots/*.png     1080 x 1920, stitched from the tiles StoreScreenshots renders
  feature-graphic.png   1024 x 500

Run from the repository root after:
  STORE_ASSETS=1 ./gradlew recordPaparazziDebug --tests '*StoreScreenshots'
Needs Pillow (pip install pillow). Play wants PNGs without transparency, so everything is saved as RGB.
"""
import glob, os, re, sys
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TILES = os.path.join(ROOT, "app/src/test/snapshots/images")
OUT = os.path.join(ROOT, "store/play")
TILE_W, TILE_H = 540, 960


def screenshots():
    tiles = glob.glob(os.path.join(TILES, "*StoreScreenshots_*_r?c?.png"))
    names = sorted({re.search(r"StoreScreenshots_[A-Za-z]+_(.+)_r\dc\d\.png$", t).group(1) for t in tiles})
    if not names:
        print("no tiles found; render them first (see the top of this file)")
        return
    os.makedirs(os.path.join(OUT, "screenshots"), exist_ok=True)
    for name in names:
        full = Image.new("RGB", (2 * TILE_W, 2 * TILE_H), "white")
        for row in range(2):
            for col in range(2):
                (path,) = [t for t in tiles if t.endswith(f"_{name}_r{row}c{col}.png")]
                tile = Image.open(path).convert("RGB")
                assert tile.size == (TILE_W, TILE_H), (path, tile.size)
                full.paste(tile, (col * TILE_W, row * TILE_H))
        full.save(os.path.join(OUT, "screenshots", name + ".png"))
        print("screenshots/" + name + ".png", full.size)
    for t in tiles:  # the tiles are only an intermediate step
        os.remove(t)


def font(bold, size):
    for path in (
        "/System/Library/Fonts/Supplemental/Arial Bold.ttf" if bold else "/System/Library/Fonts/Supplemental/Arial.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
    ):
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    sys.exit("no font found; edit font() in make_assets.py")


def feature_graphic():
    w, h = 1024, 500
    top, bottom = (0x1E, 0x3A, 0x5F), (0x12, 0x25, 0x3F)
    img = Image.new("RGB", (w, h))
    px = img.load()
    for y in range(h):
        t = y / (h - 1)
        c = tuple(round(a + (b - a) * t) for a, b in zip(top, bottom))
        for x in range(w):
            px[x, y] = c
    icon = Image.open(os.path.join(ROOT, "store/icon_512.png")).convert("RGB").resize((300, 300), Image.LANCZOS)
    mask = Image.new("L", (300, 300), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, 299, 299), radius=66, fill=255)
    img.paste(icon, (70, 100), mask)
    d = ImageDraw.Draw(img)
    d.text((420, 132), "App Tracker", font=font(True, 82), fill="white")
    d.text((422, 238), "See what your apps can see", font=font(True, 38), fill=(0x3D, 0xDC, 0x97))
    d.text((422, 300), "Trackers, app checks and permissions.", font=font(False, 27), fill=(0xC3, 0xD2, 0xE4))
    d.text((422, 338), "Checked on your phone. No internet access.", font=font(False, 27), fill=(0xC3, 0xD2, 0xE4))
    img.save(os.path.join(OUT, "feature-graphic.png"))
    print("feature-graphic.png", img.size)


if __name__ == "__main__":
    screenshots()
    feature_graphic()
