"""Labyrinth entry-route blocks (SR2 footage RPOdy1XP2WI; frames in docs/art_spec_v7/references/labyrinth_entry/).

Capsule wall lamp (labyrinth_capsule_lamp)
  Reference: 9:17:48 close-up (lamp_91748.jpg) and 7:40:03 (lamp_74003.jpg).
  - A dark charcoal bracket with a beveled, slightly lighter rim, a chunky base cup and an arched hood.
  - A long hexagonal salmon-orange crystal with pointed facets, brightest in the middle.
  Block texture: 16x16 atlas, every face 1:1 (16 texels per block), regions listed in LAMP_UV.
  Item: a 16x16 front-view sprite.

Run: python -I docs/art_spec_v7/labyrinth_entry/paint_entry_blocks.py [lamp] [--write]
  Without --write it only renders previews into build/previews/labyrinth_entry/.
  With --write it first backs up any existing target to .texture_backups/<date>_labyrinth_entry/.
"""
import colorsys
import datetime
import os
import shutil
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "mcslime", "textures")
PREV = os.path.join(ROOT, "build", "previews", "labyrinth_entry")


def hsv(h, s, v, a=255):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360.0, s, v)
    return (round(r * 255), round(g * 255), round(b * 255), a)


CLEAR = (0, 0, 0, 0)

# ---- capsule lamp palette -------------------------------------------------------------------------------------
# Crystal: base hue ~8 (salmon); shadow facet shifts to magenta-red (352), light to orange (20-28), core paler.
CRYSTAL = [hsv(350, .62, .66), hsv(358, .58, .82), hsv(6, .52, .92), hsv(16, .42, .98), hsv(26, .28, 1.0)]
# Bracket: matte dark charcoal with a violet cast (the Labyrinth's shared dark), lighter bevel rim.
BRACKET = [hsv(262, .22, .17), hsv(264, .20, .22), hsv(266, .18, .27), hsv(268, .16, .32), hsv(272, .13, .40),
           hsv(278, .10, .48)]

LAMP_UV = {
    "crystal_side": (0, 0, 4, 10),
    "crystal_top": (0, 10, 4, 14),
    "spine_front": (4, 0, 8, 11),
    "hood_tb": (4, 11, 8, 16),
    "base_side": (8, 0, 14, 3),
    "base_top": (8, 3, 14, 9),
    "hood_front": (8, 9, 12, 11),
    "hood_side": (8, 11, 13, 13),
    "spine_side": (15, 0, 16, 11),
}


def paint_map(img, x0, y0, rows, pal):
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch == ".":
                img.putpixel((x0 + dx, y0 + dy), CLEAR)
            else:
                img.putpixel((x0 + dx, y0 + dy), pal[int(ch)])


def lamp_block():
    C, B = CRYSTAL, BRACKET
    img = Image.new("RGBA", (16, 16), CLEAR)
    # crystal side, 4 wide x 10 tall: facet columns dark | base | light | mid, pointed top, hot core in the middle
    paint_map(img, 0, 0, [
        ".23.",
        "1342",
        "1342",
        "1442",
        "1443",
        "1442",
        "1342",
        "1332",
        "0232",
        "0121",
    ], C)
    # crystal top 4x4 (the tip uses its middle 2x1)
    paint_map(img, 0, 10, [
        "1232",
        "2443",
        "2343",
        "1232",
    ], C)
    # spine front 4x11 (shows only as a strip above the crystal, behind the tip)
    paint_map(img, 4, 0, [
        "2332",
        "1221",
        "1211",
        "1121",
        "1211",
        "1121",
        "1211",
        "1121",
        "0110",
        "0110",
        "0000",
    ], B)
    # hood top/bottom 4x5: lit front row, worn middle
    paint_map(img, 4, 11, [
        "4554",
        "3443",
        "3343",
        "2332",
        "2222",
    ], B)
    # base cup side 6x3: beveled lighter rim on top, darkest at the floor
    paint_map(img, 8, 0, [
        "445554",
        "232332",
        "011110",
    ], B)
    # base cup top 6x6: rim ring, dark well where the crystal stands
    paint_map(img, 8, 3, [
        "344443",
        "432234",
        "421124",
        "421124",
        "432234",
        "333333",
    ], B)
    # hood front 4x2 and side 5x2
    paint_map(img, 8, 9, ["4554", "1221"], B)
    paint_map(img, 8, 11, ["44544", "12221"], B)
    # spine side 1x11
    paint_map(img, 15, 0, ["4", "3", "2", "2", "1", "2", "1", "1", "1", "0", "0"], B)
    return img


def lamp_item():
    C, B = CRYSTAL, BRACKET
    img = Image.new("RGBA", (16, 16), CLEAR)
    # front view: arched hood, rails either side of the crystal, chunky base cup
    rows = [
        "................",
        "......bbbb......",
        ".....baaaab.....",
        "....bbxcdxbb....",
        "....bxcefdxb....",
        "....bxcefgxb....",
        "....bxcffgxb....",
        "....bxcefgxb....",
        "....bxceegxb....",
        "....bxcdegxb....",
        "....bbxcdxbb....",
        "...bbaaaaaabb...",
        "...baaaaaaaab...",
        "...bxxxxxxxxb...",
        "....bbbbbbbb....",
        "................",
    ]
    # item steps kept >= 8% apart in value: bracket .17/.27/.40/.48, crystal .66/.82/.92/1.0
    pal = {
        "b": B[0], "x": B[2], "a": B[4],
        "c": C[0], "d": C[1], "e": C[2], "f": C[4], "g": C[1],
    }
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            col = pal[ch]
            if ch == "a" and y == 11:
                col = B[5] if x < 9 else B[4]
            if ch == "a" and y == 12:
                col = B[2]
            if ch == "a" and y == 2:
                col = B[5] if x < 8 else B[4]
            img.putpixel((x, y), col)
    # bracket rims either side of the crystal: lit left, shaded right
    for y in range(3, 11):
        img.putpixel((5, y), B[4])
        img.putpixel((10, y), B[2])
    return img


def preview(img, name, scale=16):
    os.makedirs(PREV, exist_ok=True)
    img.resize((img.width * scale, img.height * scale), Image.NEAREST).save(os.path.join(PREV, name))


def write(img, rel):
    path = os.path.join(TEX, rel)
    if os.path.exists(path):
        bk = os.path.join(ROOT, ".texture_backups", datetime.date.today().isoformat() + "_labyrinth_entry", rel)
        os.makedirs(os.path.dirname(bk), exist_ok=True)
        shutil.copy2(path, bk)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    print("wrote", rel)


def main(argv):
    do_write = "--write" in argv
    jobs = [a for a in argv if not a.startswith("--")] or ["lamp"]
    if "lamp" in jobs:
        if do_write:
            sys.exit("the capsule lamp is baked by build_capsule_lamp.py now (v2, U-bracket model); this v1 painter only previews")
        blk, item = lamp_block(), lamp_item()
        preview(blk, "capsule_lamp_block_x16.png")
        preview(item, "capsule_lamp_item_x16.png")
        if do_write:
            write(blk, "block/labyrinth_capsule_lamp.png")
            write(item, "item/labyrinth_capsule_lamp.png")


if __name__ == "__main__":
    main(sys.argv[1:])
