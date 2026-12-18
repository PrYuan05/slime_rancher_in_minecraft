"""升級藍圖的物品圖示（16 px）：和灰色迷宮傳送門藍圖同一張藍紙（右上角摺起、深藍外框、白外圈），
中間的齒輪換成該升級的白色圖案（真空槍擴容＝儲槽罐、心臟模組＝愛心、再生器＝十字），右邊一排淺藍小點數階數。

設定卡：1. 從迷宮 Shadow 收集器拿到、右鍵學會某一階升級的藍圖；2. 啞光紙、平塗，頂端一條較亮的帶；
3. 現實參照：曬圖紙（cyanotype）；4. 原版錨點 item/paper.png（摺邊的紙）、item/map.png（印著記號的平面紙）。

在 repo 根目錄跑：python -I docs/art_spec_v7/labyrinth/paint_upgrade_blueprints.py [--write]
"""
import datetime
import shutil
import sys
from pathlib import Path

from PIL import Image

ROOT = Path('.')
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/item'
PREVIEW = ROOT / 'build/previews/upgrade_blueprints.png'
C = {'W': '#f4f2f8', 'D': '#1c4a98', 'B': '#2f78d8', 'L': '#4a94ec', 'b': '#2563c0', 'F': '#a9d4ff', 'f': '#7fb6f2',
     'G': '#f2f6fd', 'g': '#c8dcf6', 'K': '#8cc4ff', 'R': '#ff8fb0'}

GLYPHS = {
    'tank_booster': ['..GGGG..',
                     '.GKKKKG.',
                     '.GGGGGG.',
                     '.GKGGKG.',
                     '.GKGGKG.',
                     '.GKGGKG.',
                     '.GGGGGG.',
                     '..G..G..'],
    'heart_module': ['.GG..GG.',
                     'GGGGGGGG',
                     'GKGGGGGG',
                     'GGGGGGGG',
                     '.GGGGGG.',
                     '..GGGG..',
                     '...GG...',
                     '........'],
    'regenerator': ['...GG...',
                    '...GG...',
                    '.GGKKGG.',
                    'GGKKKKGG',
                    'GGKKKKGG',
                    '.GGKKGG.',
                    '...GG...',
                    '...GG...'],
}
ITEMS = [('tank_booster', 2), ('tank_booster', 3), ('heart_module', 4), ('regenerator', 1)]


def shape(glyph, tier):
    g = [['.'] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if 2 <= x <= 13 and 2 <= y <= 13 and x - y <= 8:
                g[y][x] = 'L' if y <= 3 else ('b' if y == 13 else 'B')
    for (x, y) in [(10, 2), (11, 3), (12, 4), (13, 5), (10, 3), (10, 4), (11, 4)]:
        g[y][x] = 'F'
    for (x, y) in [(10, 5), (11, 5), (12, 5)]:
        g[y][x] = 'f'
    for r, row in enumerate(GLYPHS[glyph]):
        for c, ch in enumerate(row):
            if ch != '.':
                g[5 + r][2 + c] = 'g' if ch == 'G' and r >= 6 else ch
    # the tier: light dots down the right edge, from the bottom
    for i in range(tier):
        g[12 - 2 * i][12] = 'F'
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
    sheet = Image.new('RGBA', (len(ITEMS) * 272, 256), (40, 40, 48, 255))
    for i, (glyph, tier) in enumerate(ITEMS):
        g = outline(shape(glyph, tier))
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        for y in range(16):
            for x in range(16):
                if g[y][x] != '.':
                    h = C[g[y][x]].lstrip('#')
                    im.putpixel((x, y), tuple(int(h[k:k + 2], 16) for k in (0, 2, 4)) + (255,))
        sheet.alpha_composite(im.resize((256, 256), Image.NEAREST), (i * 272, 0))
        if '--write' in sys.argv:
            out = TEX / ('%s_%d_blueprint.png' % (glyph, tier))
            if out.exists():
                bk = ROOT / '.texture_backups' / (datetime.date.today().isoformat() + '_upgrade_blueprints') / out.name
                bk.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(out, bk)
            im.save(out)
            print('wrote', out)
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)
    print('preview', PREVIEW)


if __name__ == '__main__':
    main()
