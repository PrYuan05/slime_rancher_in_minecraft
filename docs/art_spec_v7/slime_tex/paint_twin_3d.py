"""Twin 史萊姆貼圖：照 3D 位置畫（主色身體＋兩側螺旋漩渦＋背後另一色的新月）。粉紅版和藍版各一張。

材質卡（Step 0）
1. 是什麼：Twin Slime，灰色迷宮的發光果凍史萊姆，會在粉紅和青藍之間切換（另一個自己在另一邊）。
   遊戲裡是半透明、會微微發光的果凍；每面一條鋸齒分界的舊畫法要換掉。
2. 特性：光滑半透明果凍，明度高、對比柔；花紋是大塊柔邊色帶：
   身體兩側各一個螺旋漩渦（主色的深一階），不畫另一色的色帶（使用者：不要直的跳色）。一次只顯示一種顏色：粉紅版、藍版兩張，遊戲裡整隻定時切換。
3. 現實參照：玻璃彈珠裡的彩色螺旋；太極圖的新月分界。
4. 原版參照：entity/slime/slime.png 的半透明果凍（大面積淺色＋少量深色塊，不畫外框）；
   block/glass 不適用（沒有框）。
SR2 參照：影片 oW4mXpYPn-U 19:00～19:02（青藍身體、側面深藍螺旋、背側粉紅色帶、紅色嘴）；
twin_slime_sr2.png 圖示（紅藍各半、紅色那半有淺色螺旋）。

每個貼圖像素先換回身體表面的 3D 位置（slime_body_preview.texel_positions），再依位置上色。
Run: python -I paint_twin_3d.py <twin_slime_pink.png> <twin_slime_blue.png>（就地覆寫；先從 .texture_backups/2026-12-15_twin_3d/ 複製原檔，透明度沿用原檔，漩渦處調實一點）
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import slime_body_preview as sb   # noqa: E402

PINK = {'main': [(0xFF, 0x9C, 0xC2), (0xF8, 0x8A, 0xB6), (0xEE, 0x7A, 0xAA)],
        'swirl': [(0xFF, 0xDE, 0xEC), (0xFF, 0xD0, 0xE4)],          # 粉紅版：淺粉漩渦（同色系淺一階，軟邊）
        'core': [(0xA4, 0x9E, 0xF0), (0x96, 0x92, 0xEA)]}           # 內核藍紫（透過粉紅外殼看得到，實機粉紅 Twin）
BLUE = {'main': [(0x9A, 0xEC, 0xFA), (0x82, 0xE0, 0xF6), (0x6C, 0xD0, 0xF0)],
        'swirl': [(0xE2, 0xFC, 0xFF), (0xD2, 0xFA, 0xFF)],          # 藍版：淺青漩渦（影片 19:02、實機）
        'core': [(0x7E, 0xD8, 0xF4), (0x6C, 0xCA, 0xEE)]}


def h(ix, iy, iz, s=0):
    n = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (s * 2654435761)
    n = (n ^ (n >> 13)) * 1274126177
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def cell_noise(p, size, s):
    return h(int(math.floor(p[0] / size)), int(math.floor(p[1] / size)), int(math.floor(p[2] / size)), s)


# 側面那一面在貼圖上只有 10×10 格（+x：u 25..34、v 13..22；-x：u 37..46、v 13..22；v 13＝上）。
# 用 3D 距離算出來的螺旋在 10 格裡會糊成斑塊，所以直接手畫一條像素螺旋：1 格線、1 格間隔，從外圈繞將近兩圈收進中心。
SPIRAL = [(6, 9), (5, 9), (4, 9), (3, 9), (2, 8), (1, 7), (0, 6), (0, 5), (0, 4), (0, 3), (1, 2), (2, 1), (3, 0), (4, 0),
          (5, 0), (6, 0), (7, 1), (8, 2), (9, 3), (9, 4), (9, 5), (8, 6), (7, 7), (6, 7), (5, 7), (4, 7), (3, 6), (2, 5),
          (2, 4), (3, 3), (4, 2), (5, 2), (6, 3), (7, 4), (6, 5), (5, 5), (4, 4)]   # (row, col)
SIDE_FACES = [(25, 13, 1), (46, 13, -1)]   # (左上角 u, v, 欄方向)：兩側左右鏡射


def paint_spiral(tex, pal):
    """兩個側面：線＝淺色（更實），其餘＝主色中間一階，對比清楚。"""
    line = set(SPIRAL)
    for u0, v0, du in SIDE_FACES:
        for r in range(10):
            for c in range(10):
                u, v = u0 + du * c, v0 + r
                if tex[v, u, 3] == 0:
                    continue
                if (r, c) in line:
                    tex[v, u, :3] = pal['swirl'][0]
                    tex[v, u, 3] = max(int(tex[v, u, 3]), 236)
                else:
                    tex[v, u, :3] = pal['main'][1]


def core_colour(p, n, pal, mirror):
    return pal['core'][0 if cell_noise(p, 1.4, 5) > 0.5 else 1]   # 內核：單色，不畫花紋（透過外殼看會亂）


def colour(p, n, pal, mirror):
    grain = cell_noise(p, 1.4, 3)
    t = max(0.0, min(1.0, p[1] / 12.0))
    k = 2 - min(2, int(t * 2.6 + (grain - 0.5) * 0.5 + 0.2))
    return pal['main'][k], None


def paint(out, pal, mirror):
    old = np.array(Image.open(out).convert("RGBA"))          # 保留原本的透明度（果凍外殼半透明）
    tex = old.copy()                                          # 身體網格沒用到的格子保持原樣
    for shell in (True, False):
        for (u, v), (p, n) in sb.texel_positions(shell).items():
            if 0 <= u < 64 and 0 <= v < 64:
                q = p if shell else np.array([p[0] * 1.5, (p[1] - 1) * 1.5, p[2] * 1.5])
                if shell:
                    rgb, a = colour(q, n, pal, mirror)
                else:
                    rgb, a = core_colour(q, n, pal, mirror), None
                tex[v, u, :3] = rgb
                tex[v, u, 3] = old[v, u, 3] if a is None or old[v, u, 3] == 0 else max(int(old[v, u, 3]), a)
    paint_spiral(tex, pal)
    Image.fromarray(tex, "RGBA").save(out)


if __name__ == "__main__":
    paint(sys.argv[1], PINK, -1)     # 粉紅版：青藍新月在背後左側
    paint(sys.argv[2], BLUE, 1)      # 藍版：粉紅新月在背後右側（兩個自己左右相反）
