"""Starlight Strand reshape (spec 三.3, SR2 art language): textures for the mod blocks that replace the last vanilla
blocks on the strand (dyed terracotta rocks, vanilla sands, cherry wood, froglight, vanilla flowers).

材質設定卡（Material Brief）
- ss_pink_rock／ss_magenta_rock／ss_blue_rock／ss_cyan_rock／ss_white_rock：星光海濱的岩石（取代原版染色陶土，原本是
  一片死平的單色）。物理：SR2 星光海濱的粉筆白軟岩，被兩側的顏色染成粉／洋紅（東）與藍／青（西）；啞光、細顆粒、
  有水蝕的圓坑。借 end_stone 的圓坑簇骨架（被水蝕出的圓坑），窄明度跨度。現實參照：石灰華（travertine）與粉色白雲岩。
  原版基準：block/end_stone（只借圓坑簇）。
- ss_pink_sand／ss_blue_sand：兩側水邊的細沙（取代原版紅沙與黏土）。物理：極細的珊瑚沙，帶各自一側的顏色。
  借 sand 骨架，跨度極窄（0.10~0.20）。現實參照：百慕達粉紅沙灘。原版基準：block/sand。
- ss_mangrove_wood：紅樹林的樹幹、氣根與巨樹（取代 stripped_cherry_wood）。物理：淡紫灰、光滑、帶縱向細纖維的
  紅樹皮。借 stripped_cherry_log 的縱紋骨架。現實參照：紅樹（Rhizophora）的氣根。
- ss_puffball_log（側／頂）：泡芙樹的樹幹（取代 cherry_log）。物理：深莓紫的縱裂樹皮。借 cherry_log／_top。
- ss_star_glow：灰色迷宮巨牆裂口附近的發光石（取代 pearlescent_froglight）。物理：嵌在古磚裡的淡粉藍晶石，團塊發光。
  借 shroomlight 的團塊骨架。現實參照：螢石（fluorite）。
- ss_spiral_shroom：海蝕洞與岩腳的紫羅蘭螺旋菇（取代原版花）。十字模型；細長淡紫莖、螺旋狀層疊的紫羅蘭菌傘，
  菌褶邊緣有一圈淡粉亮點。現實參照：鬼筆菇與螺旋狀的多孔菌。原版基準：block/red_mushroom（只借高度）。

寫入前若檔案已存在先備份到 .texture_backups/2026-12-09_starlight_reshape/。預覽：build/previews/starlight_reshape.png。
加 --dry 只出預覽。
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
BACKUP = Path('.texture_backups/2026-12-09_starlight_reshape')
DRY = '--dry' in sys.argv


def hx(h: str):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def rock(base: str, roll, cold_target: float) -> Image.Image:
    im, _ = rf.surface('end_stone', base, 0.62, 0.93, roll, n=6, warm=8.0, cold=16.0, cold_target=cold_target)
    return im


def spiral_shroom() -> Image.Image:
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    cap = rf.ramp('#8a4fc4', 5, 0.38, 0.9, warm=10.0, cold=18.0, cold_target=260.0)
    stem = [hx('#b9a6d6'), hx('#d8cbe8'), hx('#efe6f6')]
    for y in range(8, 16):   # a slender stem, lit on its left edge
        im.putpixel((7, y), stem[2] + (255,))
        im.putpixel((8, y), stem[1] + (255,))
        if y % 3 == 0:
            im.putpixel((8, y), stem[0] + (255,))
    # three stacked, twisting cap tiers (widest at the bottom), each shifted a pixel the other way
    tiers = [(8, 3, 12, 0), (5, 4, 11, 1), (2, 5, 10, -1)]   # (y, x0, x1, shift)
    for ty, x0, x1, sh in tiers:
        for x in range(x0 + sh, x1 + sh + 1):
            edge = x in (x0 + sh, x1 + sh)
            im.putpixel((x, ty), cap[3 if x < (x0 + x1) // 2 + sh else 2] + (255,))
            im.putpixel((x, ty + 1), cap[1 if not edge else 0] + (255,))
        im.putpixel((x0 + sh + 1, ty), cap[4] + (255,))
        im.putpixel((x1 + sh, ty + 1), hx('#f2b6dc') + (255,))   # pale pink gill tip
    im.putpixel((7, 1), cap[4] + (255,))
    im.putpixel((8, 1), cap[3] + (255,))
    return im


def build() -> dict[str, Image.Image]:
    out = {}
    out['ss_pink_rock'] = rock('#f2a0c4', (5, 3), 320.0)
    out['ss_magenta_rock'] = rock('#cf5fa6', (9, 11), 300.0)
    out['ss_blue_rock'] = rock('#86c2ef', (2, 7), 235.0)
    out['ss_cyan_rock'] = rock('#4f8fdc', (12, 4), 245.0)
    out['ss_white_rock'], _ = rf.surface('end_stone', '#f3ecf4', 0.78, 0.95, (7, 9), n=6, warm=6.0, cold=12.0, cold_target=280.0)
    out['ss_pink_sand'], _ = rf.surface('sand', '#f7bcd0', 0.8, 0.95, (3, 3), n=5, warm=8.0, cold=12.0, cold_target=320.0)
    out['ss_blue_sand'], _ = rf.surface('sand', '#b0d8f2', 0.8, 0.95, (6, 1), n=5, warm=6.0, cold=12.0, cold_target=230.0)
    out['ss_mangrove_wood'], _ = rf.surface('stripped_cherry_log', '#b7a2c8', 0.5, 0.82, (0, 0), n=6, warm=8.0, cold=18.0, cold_target=270.0)
    out['ss_puffball_log'], _ = rf.surface('cherry_log', '#7a4f78', 0.22, 0.55, (0, 0), n=6, warm=8.0, cold=18.0, cold_target=300.0)
    out['ss_puffball_log_top'], _ = rf.surface('cherry_log_top', '#b98aa6', 0.35, 0.78, (0, 0), n=6, warm=8.0, cold=18.0, cold_target=300.0)
    out['ss_star_glow'], _ = rf.surface('shroomlight', '#f3c8f2', 0.7, 0.98, (4, 6), n=6, warm=4.0, cold=24.0, cold_target=220.0)
    out['ss_spiral_shroom'] = spiral_shroom()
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
        if dst.exists() and not (BACKUP / dst.name).exists():
            BACKUP.mkdir(parents=True, exist_ok=True)
            shutil.copy2(dst, BACKUP / dst.name)
        im.save(dst)
        print('wrote', dst)
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save('build/previews/starlight_reshape.png')
    print('preview build/previews/starlight_reshape.png')


if __name__ == '__main__':
    main()
