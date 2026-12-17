"""Blueprint item icon (16 px), after SR2's iconPediaHomeBlueprint.png: a blue sheet with its top-right corner folded,
a white gear with a light-blue hub. Sticker style like the other gadget icons: dark-blue outline, white outer ring.

Material brief: 1. a rolled-out engineering blueprint the rancher learns a gadget from; 2. matte paper, flat colour,
one lighter band at the top; 3. real-world: cyanotype blueprint paper; 4. vanilla anchor item/paper.png (a sheet with
a folded edge), item/map.png (flat paper with a printed mark).

Run from the repo root: python -I docs/art_spec_v7/grey_labyrinth_portal/paint_blueprint_icon.py [--write]
"""
import datetime
import math
import shutil
import sys
from pathlib import Path

from PIL import Image

ROOT = Path('.')
OUT = ROOT / 'src/main/resources/assets/mcslime/textures/item/grey_labyrinth_portal_blueprint.png'
PREVIEW = ROOT / 'build/previews/grey_labyrinth_portal/blueprint_icon.png'
C = {'W': '#f4f2f8', 'D': '#1c4a98', 'B': '#2f78d8', 'L': '#4a94ec', 'b': '#2563c0', 'F': '#a9d4ff', 'f': '#7fb6f2',
     'G': '#f2f6fd', 'g': '#c8dcf6', 'K': '#8cc4ff'}


GEAR = ['...GG...',
        '.G.GG.G.',
        '.GGGGGG.',
        'GGGKKGGG',
        'GGGKKGGG',
        '.GGGGGG.',
        '.G.GG.G.',
        '...GG...']


def shape():
    g = [['.'] * 16 for _ in range(16)]
    # the sheet: x 2..13, y 2..13, its top-right corner cut on the diagonal x - y = 8
    for y in range(16):
        for x in range(16):
            if 2 <= x <= 13 and 2 <= y <= 13 and x - y <= 8:
                g[y][x] = 'L' if y <= 3 else ('b' if y == 13 else 'B')
    # the fold: a light triangle under the cut
    for (x, y) in [(10, 2), (11, 3), (12, 4), (13, 5), (10, 3), (10, 4), (11, 4)]:
        g[y][x] = 'F'
    for (x, y) in [(10, 5), (11, 5), (12, 5)]:
        g[y][x] = 'f'
    # the gear (hand-drawn, 8 teeth), its hub light blue; the lower teeth a shade darker
    for r, row in enumerate(GEAR):
        for c, ch in enumerate(row):
            if ch != '.':
                g[5 + r][3 + c] = 'g' if ch == 'G' and r >= 6 else ch
    return g


def outline(g):
    out = [row[:] for row in g]
    for y in range(16):
        for x in range(16):
            if g[y][x] != '.':
                continue
            n = [g[y + dy][x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if 0 <= x + dx < 16 and 0 <= y + dy < 16]
            if any(c != '.' for c in n):
                out[y][x] = 'D'
    ring = [row[:] for row in out]
    for y in range(16):
        for x in range(16):
            if out[y][x] != '.':
                continue
            n = [out[y + dy][x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if 0 <= x + dx < 16 and 0 <= y + dy < 16]
            if 'D' in n:
                ring[y][x] = 'W'
    return ring


def main():
    g = outline(shape())
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            if g[y][x] != '.':
                h = C[g[y][x]].lstrip('#')
                im.putpixel((x, y), tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    print('\n'.join(''.join(r) for r in g))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    im.resize((256, 256), Image.NEAREST).save(PREVIEW)
    if '--write' in sys.argv:
        if OUT.exists():
            bk = ROOT / '.texture_backups' / (datetime.date.today().isoformat() + '_grey_labyrinth_portal') / OUT.name
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(OUT, bk)
        im.save(OUT)
        print('wrote', OUT)


if __name__ == '__main__':
    main()
