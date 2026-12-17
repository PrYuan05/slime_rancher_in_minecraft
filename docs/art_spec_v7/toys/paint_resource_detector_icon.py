"""Resource Detector inventory icon (16 px), hand-shape method (see memory pixel-icon-hand-shape-method).

Reference: sr2_resource/_UI_Export/08_Icons_Toys/Textures/iconToys/iconToyResourceDetector.png
  yellow rounded body seen from the front, a dark slate band showing on its right side and bottom (the device's
  side band, resourceDetector.glb uv group (1,0)), big blue screen with a pale-blue "X in a circle", a pill of two
  orange buttons and five speaker holes on the right, an orange collar on top holding a lime ball.
Style matches the other toy icons (trash_can, power_cell, night_light): flat colour fields, a dark outline in each
part's own darkest colour, then a 1 px white ring (#f4f2f8).

Run from the repo root: python -I docs/art_spec_v7/toys/paint_resource_detector_icon.py [--write]
"""
import datetime
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path('.')
OUT = ROOT / 'src/main/resources/assets/mcslime/textures/item/resource_detector.png'
PREVIEW = ROOT / 'build/previews/toys/resource_detector_icon.png'
SR2 = next(p for p in (ROOT.resolve(), *ROOT.resolve().parents) if (p / 'sr2_resource').exists()) \
    / 'sr2_resource/_UI_Export/08_Icons_Toys/Textures/iconToys/iconToyResourceDetector.png'

# content only; the dark outline (each part's own dark) and the white ring are added around it
SHAPE = [
    '................',
    '................',
    '.......HG.......',
    '......HGGg......',
    '......GGgg......',
    '..LLLLoOOoLL....',
    '..YBbbbbBYOOYK..',
    '..YbbBBbbYooYK..',
    '..YbBbbBbYOOYK..',
    '..YbBbbBbYooYK..',
    '..YbbBBbbYkYYK..',
    '..YBbbbbBYYkYK..',
    '..yyyyyyyykyyK..',
    '...KKKKKKKKKK...',
    '................',
    '................',
]
# rows 6-11: the screen, 6 x 6, a pale ring with an X inside (b on B), as on the SR2 icon
COL = {
    'L': '#fff08a',   # lit top/left edge of the yellow face
    'Y': '#fcd94e',   # body yellow (SR2 icon #fcdf52)
    'y': '#e0a93a',   # yellow in shade (bottom row, warmer and darker)
    'B': '#3864ec',   # screen blue (SR2 #396afc)
    'b': '#9cd2ff',   # screen ring / X (SR2 #91cfff)
    'P': '#7a4a24',   # top of the button pill
    'O': '#f39a32',   # orange buttons
    'o': '#c0661e',   # button shade
    'k': '#4a4c5e',   # speaker hole
    'K': '#454759',   # side band, dark slate (SR2 #42434f)
    'G': '#c8f03c',   # lime ball (SR2 #d6ff26, kept under S 100 %)
    'H': '#f0fcc0',   # ball highlight
    'g': '#8fbf22',   # ball shade
}
# dark outline per part: yellow -> brown, slate -> near-black navy, lime -> deep green, orange -> rust
DARK = {'L': '#5e3d1c', 'Y': '#5e3d1c', 'y': '#5e3d1c', 'B': '#1c2a6e', 'b': '#1c2a6e', 'P': '#4a2a12',
        'O': '#5a2a10', 'o': '#5a2a10', 'k': '#1d1e2a', 'K': '#1d1e2a', 'G': '#34500e', 'H': '#34500e',
        'g': '#34500e'}
WHITE = '#f4f2f8'


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def build():
    grid = [list(r) for r in SHAPE]
    n = 16
    inside = {(x, y) for y in range(n) for x in range(n) if grid[y][x] != '.'}
    nb4 = ((1, 0), (-1, 0), (0, 1), (0, -1))

    def ring(cells):
        out = {}
        for (x, y) in cells:
            for dx, dy in nb4:
                p = (x + dx, y + dy)
                if 0 <= p[0] < n and 0 <= p[1] < n and p not in cells and p not in out:
                    out[p] = (x, y)
        return out

    dark = ring(inside)
    white = ring(inside | set(dark))
    im = Image.new('RGBA', (n, n), (0, 0, 0, 0))
    for (x, y) in inside:
        im.putpixel((x, y), rgb(COL[grid[y][x]]))
    for p, src in dark.items():
        im.putpixel(p, rgb(DARK[grid[src[1]][src[0]]]))
    for p in white:
        im.putpixel(p, rgb(WHITE))
    return im


def preview(im):
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet = Image.new('RGBA', (3 * 160 + 120, 176), (52, 54, 64, 255))
    d = ImageDraw.Draw(sheet)
    ref = Image.open(SR2).convert('RGBA')
    ref.thumbnail((150, 150))
    sheet.alpha_composite(ref, (5, 20))
    sheet.alpha_composite(im.resize((150, 150), Image.NEAREST), (165, 20))
    toys = ROOT / 'src/main/resources/assets/mcslime/textures/item'
    for i, name in enumerate(('trash_can', 'power_cell', 'night_light')):
        sheet.alpha_composite(Image.open(toys / (name + '.png')).convert('RGBA').resize((48, 48), Image.NEAREST),
                              (330 + (i % 2) * 52, 20 + (i // 2) * 52))
    sheet.alpha_composite(im.resize((48, 48), Image.NEAREST), (330 + 52, 20 + 52))
    sheet.alpha_composite(im.resize((32, 32), Image.NEAREST), (450, 20))
    sheet.alpha_composite(im, (500, 20))
    d.text((5, 4), 'SR2 icon', fill='white')
    d.text((165, 4), 'ours x10', fill='white')
    d.text((330, 4), 'beside other toys x3 / x2 / x1', fill='white')
    sheet.save(PREVIEW)


def main():
    im = build()
    preview(im)
    print('preview', PREVIEW)
    if '--write' in sys.argv:
        if OUT.exists():
            bk = ROOT / '.texture_backups' / (datetime.date.today().isoformat() + '_resource_detector') / OUT.name
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(OUT, bk)
        im.save(OUT)
        print('wrote', OUT)


if __name__ == '__main__':
    main()
