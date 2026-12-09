#!/usr/bin/env python3
"""Rainbow Fields 重塑（對齊 SR2 美術語言）的四種低噪方塊貼圖。共用 paint_route_a_rf.py 的 ramp／vanilla 工具（不執行它的 main）。

材質設定卡（Step 0）
- rf_coral_rock：海岸淺灘成群的粉紅珊瑚柱。物理：多孔、啞光的鈣質珊瑚石（被海水磨圓）。柔和窄明度跨度（V 0.60~0.86），
  以 calcite 的大圓簇做底，加 4 個 2 px 的孔洞簇（深一階、上緣亮一階的緩衝）。現實參照：粉紅色鈣藻礁、
  被海浪磨圓的珊瑚石柱。原版基準：block/calcite（低噪大圓簇密度）、block/tube_coral_block（只借孔洞的比例）。
- rf_coral_rock_light：珊瑚柱的淺粉色帶（每隔 2 格一條）。同上，V 0.74~0.94，無孔洞。
- rf_cypress_leaves：圓頂巨岩上修長水滴形的祖母綠柏樹，以及岩腳的圓灌木。物理：細密鱗葉，整團啞光、輕微透光。
  取 ember_cypress_leaves 的骨架（同一系列的柏樹葉，鏤空位置一樣），依明度重新對應到祖母綠 5 色（暗部往藍綠、
  亮部往黃綠）。取代原版 azalea_leaves（雜點多、髒）。現實參照：義大利絲柏（Cupressus sempervirens）。
  原版基準：block/azalea_leaves（只借鏤空密度）。
- rf_glow_vine：高崖粉紅盆景巨樹樹冠下垂掛的發光花藤（交叉模型、可穿過、方塊亮度 9、模型自發光）。
  80/20：80% 低飽和青綠細藤＋小葉，20% 奶油白／櫻花粉 2x2 小花（中心 1 px 最亮）。其餘透明。
  現實參照：紫藤花串、垂枝的鐵線蓮。原版基準：block/cave_vines（細藤寬度與花的比例），重畫成柔和繪本色。

- rainbow_grass_side_overlay（重畫）：彩虹草方塊側面的草皮覆蓋層（灰階，遊戲依位置染彩虹色）。原本只蓋側面上 3 列，
  每個 1 格台階都露出一條棕土帶，整片緩坡就變成一圈圈直切等高線。改成草皮沿側面垂下 9~13 列（SR2 草坡的圓潤草簷），
  下緣做成參差的滴垂邊（相鄰 2~3 欄共用長度，照「左右像素短段共色」），越往下暗一階，最下一列是 1 px 次暗緩衝；
  只在底部 3~7 列露出 sr2_soil。顆粒直接取 rainbow_grass_top 的灰階值，所以頂面與側面接得上。
  現實參照：被草根抓住、從土坡邊緣垂下的草皮。原版基準：block/grass_block_side_overlay（只借「上亮下暗、下緣參差」）。

寫入前若檔案已存在先備份到 .texture_backups/2026-12-09_rainbow_reshape/。預覽：build/previews/rainbow_reshape.png。
用法（worktree 根目錄，設 MC_CLIENT_JAR 指向 26.3 client jar）：
  python -I docs/art_spec_v7/terrain/paint_rainbow_reshape.py [--dry-run]
"""
from __future__ import annotations

import importlib.util
import shutil
import sys
from pathlib import Path

from PIL import Image

_spec = importlib.util.spec_from_file_location('rf', Path(__file__).with_name('paint_route_a_rf.py'))
rf = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rf)

OUT = rf.OUT
BACKUP = Path('.texture_backups/2026-12-09_rainbow_reshape')
DRY = '--dry-run' in sys.argv


def pores(im: Image.Image, pal) -> Image.Image:
    """Four 2 px pore clusters: one step darker, the pixel above them one step lighter (cushion)."""
    out = im.copy()
    idx = {c: i for i, c in enumerate(pal)}
    for (x, y, horiz) in ((3, 4, True), (11, 2, False), (8, 10, True), (1, 13, False)):
        cells = [(x, y), (x + 1, y)] if horiz else [(x, y), (x, y + 1)]
        for (px, py) in cells:
            c = out.getpixel((px % 16, py % 16))[:3]
            i = idx.get(c, 2)
            out.putpixel((px % 16, py % 16), pal[max(0, i - 2)] + (255,))
        tx, ty = cells[0][0], cells[0][1] - 1
        c = out.getpixel((tx % 16, ty % 16))[:3]
        out.putpixel((tx % 16, ty % 16), pal[min(len(pal) - 1, idx.get(c, 3) + 1)] + (255,))
    return out


def leaves() -> Image.Image:
    src = Image.open(OUT / 'ember_cypress_leaves.png').convert('RGBA')
    pal = rf.ramp('#2f9a6c', 5, 0.34, 0.76)
    return rf.remap(src, pal)


def hx(h: str):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def vine() -> Image.Image:
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    stem_d, stem, leaf = hx('#2f7f72'), hx('#46a08a'), hx('#6cc3a2')
    petal, petal_pink, heart = hx('#f6d9b4'), hx('#f4a9c8'), hx('#fff1dc')
    # two strands wander down; each pixel row has one stem pixel, side leaves every few rows
    for strand, xs in ((0, [6, 6, 6, 7, 7, 7, 7, 6, 6, 6, 5, 5, 5, 6, 6, 6]), (1, [10, 10, 10, 10, 9, 9, 9, 9, 10, 10, 10, 11, 11, 11, 10, 10])):
        for y, x in enumerate(xs):
            if strand == 1 and y > 12:
                break
            im.putpixel((x, y), (stem if y % 3 else stem_d) + (255,))
        for y in (2, 7, 11) if strand == 0 else (4, 9):
            x = xs[y] + (1 if (y + strand) % 2 else -1)
            im.putpixel((x, y), leaf + (255,))
    # blossoms (2 x 2, one bright heart pixel), cream and cherry pink in turn
    for (x, y, col) in ((4, 4, petal), (7, 12, petal_pink), (11, 6, petal_pink), (9, 14, petal)):
        for dx in (0, 1):
            for dy in (0, 1):
                im.putpixel((x + dx, y + dy), col + (255,))
        im.putpixel((x, y), heart + (255,))
    return im


def grass_side_overlay() -> Image.Image:
    top = Image.open(OUT / 'rainbow_grass_top.png').convert('RGBA')
    vals = sorted({top.getpixel((x, y))[0] for y in range(16) for x in range(16)})   # 178..247, 7 steps
    # drip length per column: runs of 2-3 columns share a length (9-13), two longer drips reach row 13-14
    runs = [(3, 11), (2, 9), (3, 12), (2, 10), (2, 13), (2, 10), (2, 11)]
    length = []
    for w, L in runs:
        length += [L] * w
    length[4], length[11] = 14, 14
    out = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for x in range(16):
        L = length[x]
        for y in range(L):
            v = top.getpixel((x, y))[0]
            i = vals.index(v)
            i = max(0, i - y // 5)          # one step darker every 5 rows down the side
            if y == L - 1:
                i = max(0, min(i, 1))       # the drip edge: second-darkest cushion
            out.putpixel((x, y), (vals[i],) * 3 + (255,))
    return out


def build() -> dict[str, Image.Image]:
    out = {}
    pal = rf.ramp('#f286b4', 6, 0.66, 0.92, warm=10.0, cold=14.0, cold_target=320.0)
    rock = rf.linmap(rf.transform(rf.vanilla('calcite'), True, 5, 7), pal)
    out['rf_coral_rock'] = pores(rock, pal)
    out['rf_coral_rock_light'], _ = rf.surface('calcite', '#f8bfd6', 0.78, 0.96, (11, 3), n=6, warm=8.0, cold=12.0, cold_target=320.0)
    out['rf_cypress_leaves'] = leaves()
    out['rf_glow_vine'] = vine()
    out['rainbow_grass_side_overlay'] = grass_side_overlay()
    return out


def main():
    imgs = build()
    sheet = Image.new('RGBA', (len(imgs) * 52, 52), (40, 40, 48, 255))
    for i, (n, im) in enumerate(imgs.items()):
        tile = Image.new('RGBA', (48, 48))
        for ty in range(3):
            for tx in range(3):
                tile.paste(im, (tx * 16, ty * 16))
        sheet.alpha_composite(tile, (i * 52 + 2, 2))
        if DRY:
            continue
        dst = OUT / f'{n}.png'
        if dst.exists():
            BACKUP.mkdir(parents=True, exist_ok=True)
            shutil.copy2(dst, BACKUP / dst.name)
        im.save(dst)
        print('wrote', dst)
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save('build/previews/rainbow_reshape.png')
    print('preview build/previews/rainbow_reshape.png')


if __name__ == '__main__':
    main()
