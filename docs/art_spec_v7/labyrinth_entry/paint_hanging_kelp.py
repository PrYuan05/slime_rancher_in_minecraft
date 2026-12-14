"""Labyrinth hanging kelp (labyrinth_hanging_kelp): cross-model block textures + item sprite.

Material brief
  1. Identity: sea-grass / kelp trailing from ledges and arch tops in the Grey Labyrinth waterworks (SR2 footage
     RPOdy1XP2WI 7:41:09 above the waterfalls, 7:48:13 over the barred arch door), out of the water.
  2. Surface: long, soft, tapering ribbon blades (2 px wide), matte-waxy; each blade has a lit edge and a shaded edge,
     the strands sway a little side to side. Tips taper to a point at uneven lengths.
  3. Real-world analogue: eelgrass (Zostera) and sugar kelp fronds hanging out of water: flat ribbons, a pale midrib.
  4. Vanilla anchors: block/weeping_vines_plant.png + weeping_vines.png (2-3 strands per texture, body tiles
     vertically, tip texture ends the strands) and block/kelp_plant.png (leafy ribbons off a stem). Structure borrowed
     from weeping vines (vertical tiling strands), colours and ribbon shading from kelp, recoloured to the SR2 teal-green.

Palette: teal-green, hue-shifted (shadow toward blue-teal, light toward yellow-green), S kept below 70%.
Run from the repo root: python -I docs/art_spec_v7/labyrinth_entry/paint_hanging_kelp.py [--write]
"""
import colorsys
import datetime
import math
import shutil
import sys
from pathlib import Path

from PIL import Image

ROOT = Path('.')
RES = ROOT / 'src/main/resources/assets/mcslime/textures'
PREVIEW = ROOT / 'build/previews/labyrinth_entry'
WRITE = '--write' in sys.argv


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb(h / 360.0, s, v)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


# 0 darkest .. 4 lightest
KELP = [hsv(168, .66, .30), hsv(158, .60, .42), hsv(148, .55, .55), hsv(138, .46, .67), hsv(124, .34, .79)]

# strands: (x at y=0, sway amplitude, phase, lit side: +1 = right edge lit, -1 = left edge lit, base shade)
STRANDS = [(1.0, 0.6, 0.0, -1, 2), (5.0, 0.7, 0.7, 1, 1), (9.0, 0.6, 1.3, -1, 2), (12.6, 0.7, 0.4, 1, 1)]   # sway together, 2 px gaps
TIP_END = [11, 14, 8, 12]          # where each strand ends in the tip texture


def x_at(s, y):
    x0, amp, ph, _, _ = s
    return x0 + amp * math.sin(2 * math.pi * y / 16 + ph) - amp * math.sin(ph)   # period 16: body tiles vertically


def draw_strand(img, s, y_end=16, taper=3):
    _, _, _, lit, base = s
    for y in range(y_end):
        x = int(round(x_at(s, y)))
        width = 2 if y < y_end - taper + 1 or y_end == 16 else 1
        cols = [x, x + 1] if width == 2 else [x]
        for i, cx in enumerate(cols):
            if not 0 <= cx < 16:
                continue
            if width == 1:
                shade = base + 1 if y < y_end - 1 else base
            else:
                shade = base + (1 if (i == 1) == (lit > 0) else -1)
            # a pale midrib flash every few rows on the lit edge
            if width == 2 and (i == 1) == (lit > 0) and (y + int(s[0] * 3)) % 7 == 0:
                shade = min(4, shade + 1)
            img.putpixel((cx, y), KELP[max(0, min(4, shade))])


def body():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for s in STRANDS:
        draw_strand(img, s)
    return img


def tip():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for s, end in zip(STRANDS, TIP_END):
        draw_strand(img, s, end)
    return img


def item():
    """Item sprite: a knot of kelp hanging from a short ledge stub, blades of three lengths, 1-2 px margin."""
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    rows = [
        "..1223333221..",
        ".12.32.23.321.",
        ".12.32.23..21.",
        ".23.32.23..32.",
        ".23.23..32.32.",
        ".32.23..32.23.",
        "..32.32.23.23.",
        "..32.32.23..32",
        "..23..2.32..32",
        "..23....23..2.",
        "..32....32....",
        "...2....23....",
        "........2.....",
    ]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                img.putpixel((x + 1, y + 1), KELP[int(ch)])
    # light edge toward the top-left on the knot
    img.putpixel((4, 1), KELP[4])
    img.putpixel((5, 1), KELP[4])
    return img


def save(img, rel):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    img.resize((128, 128), Image.NEAREST).save(PREVIEW / ('kelp_' + rel.replace('/', '_')))
    if not WRITE:
        return
    path = RES / rel
    if path.exists():
        bk = ROOT / '.texture_backups' / (datetime.date.today().isoformat() + '_labyrinth_entry') / rel
        bk.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, bk)
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
    print('wrote', rel)


def main():
    b, t = body(), tip()
    save(b, 'block/labyrinth_hanging_kelp_plant.png')
    save(t, 'block/labyrinth_hanging_kelp.png')
    save(item(), 'item/labyrinth_hanging_kelp.png')
    strip = Image.new('RGBA', (16, 64), (70, 60, 100, 255))   # three bodies and a tip stacked, to check the tiling
    for i in range(3):
        strip.alpha_composite(b, (0, 16 * i))
    strip.alpha_composite(t, (0, 48))
    strip.resize((128, 512), Image.NEAREST).save(PREVIEW / 'kelp_strip.png')


if __name__ == '__main__':
    main()
