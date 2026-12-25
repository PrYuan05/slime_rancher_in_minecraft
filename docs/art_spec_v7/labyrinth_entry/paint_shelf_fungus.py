"""2026-12-24：層孔菌的模型和貼圖改由 docs/art_spec_v7/old_flowers/build_old_flowers.py 產生；這支只剩物品圖示有用。

Labyrinth shelf fungus (labyrinth_shelf_fungus), SR2 footage RPOdy1XP2WI 7:40:05-7:40:07
(docs/art_spec_v7/references/labyrinth_entry/fungus_7-40-06.jpg).

What the frames show: thick, flat blue-violet caps (a rounded slab with faint bands, lighter on the rim) on short
pale cream stems, growing out of rock ledges and their sides in a dark cave, with small cyan glows at their foot.
In the game: a wall-hung cluster of three shelf caps (big, small, tiny), stems into the wall, cyan specks on the
gills and stems. 16x16 atlas, every face 1:1 (16 texels per block); regions in UV below.

Run: python -I docs/art_spec_v7/labyrinth_entry/paint_shelf_fungus.py [--write]
"""
import colorsys
import datetime
import math
import os
import shutil
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "mcslime", "textures")
PREV = os.path.join(ROOT, "build", "previews", "labyrinth_entry")
CLEAR = (0, 0, 0, 0)


def hsv(h, s, v, a=255):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360.0, s, v)
    return (round(r * 255), round(g * 255), round(b * 255), a)


# Cap: base hue 266 (blue-violet); shadow toward indigo (252), light toward magenta-pink (280-288), S drops as it lightens.
CAP = [hsv(252, .66, .30), hsv(258, .62, .42), hsv(264, .56, .55), hsv(268, .50, .67), hsv(276, .42, .78),
       hsv(286, .30, .88)]
# Gills: muted, darker violet, with the cyan foot-glow as specks.
GILL = [hsv(250, .46, .26), hsv(254, .42, .34), hsv(258, .36, .43)]
GLOW = [hsv(192, .62, .86), hsv(186, .40, .98)]
# Stem: pale cream-tan (warm against the cold caps).
STEM = [hsv(32, .30, .56), hsv(38, .24, .72), hsv(42, .18, .84)]

UV = {
    "big_top": (0, 0, 8, 8), "big_bot": (8, 0, 16, 8), "big_side": (0, 8, 8, 11),
    "small_top": (8, 8, 14, 13), "small_side": (8, 13, 14, 15), "stem": (14, 8, 16, 10),
    "dome_top": (0, 11, 6, 16), "dome_side": (8, 15, 14, 16),
}


def paint_map(img, x0, y0, rows, pal):
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            img.putpixel((x0 + dx, y0 + dy), CLEAR if ch == "." else pal[int(ch)])


def block():
    img = Image.new("RGBA", (16, 16), CLEAR)
    # big cap top 8x8 (v0 = the outer rim, v7 = the wall): bands around the stem at the back, lighter rim
    paint_map(img, 0, 0, [
        "34455443",
        "44333344",
        "33322333",
        "32233223",
        "33222233",
        "23322332",
        "22333322",
        "12222221",
    ], CAP)
    # big cap gills 8x8: radiating dark lines, cyan specks round the stem
    paint_map(img, 8, 0, [
        "21212121",
        "12121212",
        "11212211",
        "21111112",
        "01200210",
        "00111100",
        "10011001",
        "00000000",
    ], GILL)
    # cyan specks in one uneven row near the stem (not paired, so the gills never read as a face)
    for p in ((9, 6), (11, 7), (12, 6), (14, 7)):
        img.putpixel(p, GLOW[0])
    img.putpixel((12, 7), GLOW[1])
    # big cap side 8x3: lit rim, body, curl under
    paint_map(img, 0, 8, ["45544554", "33433343", "11211121"], CAP)
    # small cap top 6x5 and side 6x2 (the tiny cap samples their middle)
    paint_map(img, 8, 8, ["344443", "433334", "332233", "323323", "222222"], CAP)
    paint_map(img, 8, 13, ["455445", "121121"], CAP)
    # dome top 6x5 (raised middle of the big cap) and its sides 6x1
    paint_map(img, 0, 11, ["455554", "544445", "443344", "434434", "333333"], CAP)
    paint_map(img, 8, 15, ["445544"], CAP)
    # stem 2x2, a cyan glow at its foot
    paint_map(img, 14, 8, ["21", "10"], STEM)
    img.putpixel((15, 9), GLOW[0])
    return img


def item():
    img = Image.new("RGBA", (16, 16), CLEAR)
    rows = [
        "................",
        "................",
        "....55554.......",
        "..4554444443....",
        "..3343343332....",
        "...11111111.....",
        "......ss........",
        "......ts........",
        ".........5544...",
        "........454443..",
        "..54...334332...",
        ".4544...1111....",
        ".3332....st.....",
        "..11.....ss.....",
        "...s............",
        "................",
    ]
    pal = {str(i): CAP[i] for i in range(6)}
    pal.update({"s": STEM[1], "t": GLOW[1]})
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), pal[ch])
    return img


def save(img, rel, do_write):
    os.makedirs(PREV, exist_ok=True)
    img.resize((img.width * 16, img.height * 16), Image.NEAREST).save(os.path.join(PREV, rel.replace("/", "_")))
    if not do_write:
        return
    path = os.path.join(TEX, rel)
    if os.path.exists(path):
        bk = os.path.join(ROOT, ".texture_backups", datetime.date.today().isoformat() + "_labyrinth_entry", rel)
        os.makedirs(os.path.dirname(bk), exist_ok=True)
        shutil.copy2(path, bk)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    print("wrote", rel)


if __name__ == "__main__":
    w = "--write" in sys.argv
    save(block(), "block/labyrinth_shelf_fungus.png", w)
    save(item(), "item/labyrinth_shelf_fungus.png", w)
