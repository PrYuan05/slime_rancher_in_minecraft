"""Route A M3: paints the moondew flower's three cross textures (closed bud, open with nectar, open and picked).

Material brief (minecraft-texture-crafter Step 0):
  1. Identity: a night-blooming Starlight Strand flower; SR2's only source of Moondew Nectar (the Flutter Gordo's food).
     It sits on cliff rock and tree crowns in the pink half, under a dark violet night sky.
  2. Surface: soft waxy petals (organic, gentle ramps) around a glowing liquid drop (emissive focus, 80/20 rule:
     cool desaturated petals, one small near-white cyan drop). Closed by day: an indigo bud, no glow.
  3. Real-world analogues: moonflower (Ipomoea alba), whose white trumpets unfurl at dusk, and night-blooming cereus;
     the closed bud follows a furled bellflower bud.
  4. Vanilla anchor: block/lily_of_the_valley.png and block/oxeye_daisy.png (1 px stem, 2-3 px leaves off the stem,
     flower head in the upper half). Structure changed: one large cupped head with five outward-curling petals
     instead of a row of small bells.

Run from the repo root:  python docs/art_spec_v7/terrain/paint_moondew_flower.py
"""
import colorsys
import os

from PIL import Image

OUT = 'src/main/resources/assets/mcslime/textures/block/'


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb(h / 360.0, s / 100.0, v / 100.0)
    return round(r * 255), round(g * 255), round(b * 255), 255


STEM = {
    'G': hsv(118, 42, 74),   # leaf light (warmer)
    'g': hsv(138, 54, 60),   # leaf mid
    'S': hsv(146, 60, 50),   # stem
    't': hsv(160, 66, 39),   # leaf / sepal dark (cooler)
    'T': hsv(166, 70, 30),   # stem base
}
BUD = {'W': hsv(222, 18, 90), 'L': hsv(234, 34, 77), 'M': hsv(246, 44, 63), 'D': hsv(262, 54, 47)}
OPEN = {'W': hsv(204, 10, 97), 'L': hsv(212, 30, 87), 'M': hsv(222, 46, 75), 'D': hsv(238, 54, 58),
        'C': hsv(176, 12, 99), 'c': hsv(184, 38, 92)}
SPENT = {'W': hsv(214, 12, 82), 'L': hsv(222, 24, 71), 'M': hsv(232, 34, 59), 'D': hsv(248, 42, 45),
         'C': hsv(240, 30, 50), 'c': hsv(240, 34, 44)}

STALK = [
    "......gSt.gG....",
    ".......Stg......",
    "...Gg..S........",
    "....ggtS........",
    ".......S........",
    ".......T........",
    "......tTt.......",
]
BUD_HEAD = [
    "................",
    "................",
    ".......W........",
    "......WLM.......",
    "......LLM.......",
    ".....WLLMD......",
    ".....LLMMD......",
    ".....LMMDD......",
    "......MDD.......",
]
OPEN_HEAD = [
    "................",
    ".W...........W..",
    ".LW....W....WL..",
    "..LW..WLW..WL...",
    "..MLW.LcL.WLM...",
    "...MLWcCcWLM....",
    "...DMLLcLLMD....",
    "....DMMLMMD.....",
    ".....DDMDD......",
]


def paint(name, head, colors):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    pal = dict(STEM)
    pal.update(colors)
    for y, row in enumerate(head + STALK):
        assert len(row) == 16, (name, y, row)
        for x, ch in enumerate(row):
            if ch != '.':
                img.putpixel((x, y), pal[ch])
    path = os.path.join(OUT, name + '.png')
    img.save(path)
    print('wrote', path)


if __name__ == '__main__':
    paint('moondew_flower', BUD_HEAD, BUD)
    paint('moondew_flower_open', OPEN_HEAD, OPEN)
    paint('moondew_flower_spent', OPEN_HEAD, SPENT)
