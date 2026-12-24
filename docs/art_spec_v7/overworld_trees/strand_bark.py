"""星光海岸中央大樹、紅樹林、傘樹的樹皮 ss_mangrove_wood（16×16，兩張）。

繪製前設定卡
1. 這是什麼：巨大老樹的樹皮，整棵樹幹十幾格寬，貼圖會連續鋪很多次。
2. 特性：直的粗稜，稜和稜之間是深溝；稜面有短短的橫向裂紋。上下左右都接得起來，不能看出一格一格的框。
3. 參照：SR2 overgrownTree 的淡紫樹皮；舊貼圖的淡紫色保留，但舊的四邊偏暗、中間糊成一片，鋪起來一格一格的，沒有樹皮的紋路。
4. 原版基準：深色橡木原木的側面：稜寬 3 到 4 px，溝 1 px，溝會斷開、錯開。
色階：五階，由深溝的灰紫到稜面的淡紫，暗的偏藍、亮的偏粉。

    python docs/art_spec_v7/overworld_trees/strand_bark.py
"""
from pathlib import Path

import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime/textures/block'
RAMP = [(98, 86, 132), (117, 102, 150), (148, 131, 176), (176, 158, 199), (203, 187, 219)]
# 每條溝在第幾欄、哪幾列往旁邊歪一格（上下兩端不歪，兩張可以互相接）
GROOVES = {'': ((0, (5, 9), 1), (4, (9, 13), -1), (7, (3, 7), 1), (12, (7, 12), 1)),
           '_v1': ((0, (8, 13), -1), (4, (3, 8), 1), (7, (9, 12), -1), (12, (4, 9), -1))}
# 溝斷開的地方（稜和稜連起來）、稜面上的短橫紋：列、起點、長度、深淺
BREAKS = {'': ((2, 4), (3, 4), (10, 0), (13, 7), (14, 7), (5, 12)), '_v1': ((6, 0), (11, 4), (12, 4), (4, 7), (12, 12), (13, 12))}
CRACKS = {'': ((1, 9, 2, 4), (4, 1, 3, 2), (6, 13, 2, 4), (8, 9, 3, 2), (11, 1, 2, 4), (12, 13, 3, 2), (14, 9, 3, 4), (9, 5, 2, 2), (3, 14, 2, 2)),
          '_v1': ((2, 13, 3, 4), (3, 1, 2, 2), (6, 9, 3, 4), (8, 1, 2, 4), (9, 13, 2, 2), (11, 9, 2, 2), (13, 1, 3, 2), (5, 5, 2, 2), (14, 9, 3, 2))}


def tile(kind):
    t = np.full((16, 16), 3)
    for y in range(16):
        at = sorted((g + (off if a <= y < b else 0)) % 16 for g, (a, b), off in GROOVES[kind])
        for k, g in enumerate(at):
            wide = (at[(k + 1) % len(at)] - g) % 16
            t[y, (g + 1) % 16] = 4                                  # 光從左邊來：溝的右邊是稜的亮邊，左邊是暗邊
            if wide > 3:
                t[y, (g + wide - 1) % 16] = 2
        for g in at:
            t[y, g] = 0 if (y + g) % 5 else 1
    for y, g in BREAKS[kind]:
        t[y, g] = 2
    for y, x, n, tone in CRACKS[kind]:
        for q in range(x, x + n):
            if t[y, q % 16] >= 2:
                t[y, q % 16] = tone
    return np.array(RAMP, np.uint8)[t]


if __name__ == '__main__':
    for kind in GROOVES:
        Image.fromarray(tile(kind)).save(OUT / f'ss_mangrove_wood{kind}.png')
