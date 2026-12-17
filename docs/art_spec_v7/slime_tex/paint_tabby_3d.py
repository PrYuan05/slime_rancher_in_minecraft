"""Tabby 史萊姆貼圖：照 3D 位置畫（虎斑條紋從背後繞到兩頰），加上耳朵和尾巴的手繪貼圖。

材質卡（Step 0）
1. 是什麼：Tabby Slime，貓型史萊姆；灰色短毛，兩側各三條虎斑條紋，尖貓耳（內耳深灰），粗胖的條紋尾巴。
2. 特性：啞光短毛，柔和窄明度；條紋是比身體深一階的灰，兩頭尖、中間寬，邊緣是毛邊不是直線。
3. 現實參照：灰色虎斑貓（mackerel tabby）身側的魚骨條紋和尾巴的環紋。
4. 原版參照：entity/cat/tabby.png（大塊底色＋深一階的條紋，條紋 1~2 px 寬、邊緣交錯）。
SR2 參照：tabby_slime_sr2.png／tabby_gordo_sr2.png 圖示（身體 #979E9F、條紋 #868D91、內耳和尾巴 #6D747B~#787F80），
Steam 截圖 06（耳朵內側有細條紋、身體後半有深色帶）。

每個貼圖像素先換回身體表面的 3D 位置（slime_body_preview.texel_positions），再依高度和繞身角度上色，
所以條紋跨面自然接上。舊貼圖只有頂面、背面幾條 1 px 細線，從正面和側面看不到條紋。
Run: python -I paint_tabby_3d.py <tabby_slime.png> <tabby_parts.png>（身體就地覆寫，透明度沿用原檔）
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import slime_body_preview as sb   # noqa: E402

MAIN = [(0xA6, 0xAD, 0xAE), (0x9C, 0xA3, 0xA4), (0x94, 0x9B, 0x9D)]     # 上→下（陰影只深一點：使用者說陰影太深）
STRIPE = [(0x86, 0x8D, 0x91), (0x80, 0x87, 0x8C)]                        # 條紋＝SR2 圖示的 #868D91
CORE = [(0x9C, 0xA3, 0xA4), (0x94, 0x9B, 0x9D)]
TAIL = [(0x94, 0x9B, 0x9D), (0x8E, 0x95, 0x98)]
TAIL_STRIPE = [(0x7C, 0x83, 0x88), (0x77, 0x7E, 0x83)]
EAR_INNER = [(0x80, 0x87, 0x8C), (0x7A, 0x81, 0x87)]
EAR_STREAK = (0x8E, 0x95, 0x99)

# 身體四個直立面在貼圖上各 10×10 格（v 13..22＝上→下）：
#   正面 u 1..10、背面 u 13..22、+x 側 u 25..34（u 25＝靠背後）、-x 側 u 37..46（u 46＝靠背後）；
#   背後兩個轉角是 u 23、24（+x）和 u 12、47（-x），用 v 1..10。
# 用 3D 位置算的條紋在 10 格裡會糊成色塊（每格的位置是整片面的平均），所以直接畫在格子上：
# 三條條紋橫過背面，繞到兩側，中段寬 2 格，往臉頰收成 1 格的尖。
SIDE = [  # 側面 10×10，第 0 欄＝靠背後、第 9 欄＝靠臉；# ＝條紋
    "..........",
    ".####.....",
    "#######...",
    "..........",
    ".#####....",
    "#########.",
    "..........",
    ".####.....",
    "#######...",
    "..........",
]
BACK_ROWS = (2, 5, 8)


def h(ix, iy, iz, s=0):
    n = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (s * 2654435761)
    n = (n ^ (n >> 13)) * 1274126177
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def cell_noise(p, size, s):
    return h(int(math.floor(p[0] / size)), int(math.floor(p[1] / size)), int(math.floor(p[2] / size)), s)


def smooth(e0, e1, x):
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3 - 2 * t)


def colour(p):
    grain = cell_noise(p, 1.3, 3)
    t = max(0.0, min(1.0, p[1] / 12.0))
    k = 2 - min(2, int(t * 2.6 + (grain - 0.5) * 0.5 + 0.2))
    return MAIN[k]


def paint_stripes(tex):
    def put(u, v, r, c):
        if tex[v, u, 3]:
            tex[v, u, :3] = STRIPE[0]
    for r in range(10):
        for c in range(10):
            if SIDE[r][c] == "#":
                put(25 + c, 13 + r, r, c)        # +x 側
                put(46 - c, 13 + r, r, c)        # -x 側（左右鏡射）
        if r in BACK_ROWS:
            for c in range(10):
                put(13 + c, 13 + r, r, c)        # 背面
            for u in (23, 24, 12, 47):           # 背後兩個轉角
                put(u, 1 + r, r, u)


def paint_body(out):
    old = np.array(Image.open(out).convert("RGBA"))
    tex = old.copy()
    for shell in (True, False):
        for (u, v), (p, n) in sb.texel_positions(shell).items():
            if 0 <= u < 64 and 0 <= v < 64 and old[v, u, 3] > 0:
                if shell:
                    tex[v, u, :3] = colour(p)
                else:
                    q = np.array([p[0] * 1.5, (p[1] - 1) * 1.5, p[2] * 1.5])
                    tex[v, u, :3] = CORE[0 if cell_noise(q, 1.4, 5) > 0.5 else 1]
    paint_stripes(tex)
    Image.fromarray(tex, "RGBA").save(out)


# ---- 耳朵和尾巴：64×32。尾巴在左半 32×32（u＝繞一圈、v＝尾根→尾尖），
#      耳朵正面在 (32..48, 0..16)、背面在 (48..64, 0..16)。座標和 SlimeTraitMeshes 的 tabEarU/tabEarV 一致。
EAR_X0, EAR_W, EAR_Y1, EAR_H = -2.4, 5.0, 4.9, 7.4      # 局部 x∈[-2.4,2.6]、y∈[-2.5,4.9]
EAR_PTS = [(-1.9, -2.2), (-2.1, -0.4), (-1.8, 1.4), (-1.2, 3.0), (-0.5, 4.3), (0.3, 3.6),
           (1.1, 2.3), (1.8, 0.9), (2.2, -0.6), (2.0, -2.2)]
EAR_C = (0.1, 0.9)                                        # 內耳往這個中心縮
TAIL_BANDS = [(0.16, 0.25), (0.36, 0.45), (0.56, 0.65), (0.76, 0.84)]


def inside(poly, x, y):
    c = False
    for i in range(len(poly)):
        (x1, y1), (x2, y2) = poly[i], poly[(i + 1) % len(poly)]
        if (y1 > y) != (y2 > y) and x < x1 + (y - y1) * (x2 - x1) / (y2 - y1):
            c = not c
    return c


def paint_parts(out):
    tex = np.zeros((32, 64, 4), np.uint8)
    # 尾巴
    for v in range(32):
        for u in range(32):
            s = (v + 0.5) / 32.0
            wave = 0.03 * math.sin(u / 32.0 * 2 * math.pi * 2)
            band = any(b0 <= s + wave < b1 for b0, b1 in TAIL_BANDS) or s > 0.93
            g = h(u // 2, v // 2, 9)
            rgb = TAIL_STRIPE[1 if g > 0.7 else 0] if band else TAIL[1 if g > 0.6 else 0]
            tex[v, u] = (*rgb, 255)
    # 耳朵
    inner_poly = [(EAR_C[0] + (x - EAR_C[0]) * 0.66, EAR_C[1] + (y - EAR_C[1]) * 0.66 - 0.2) for x, y in EAR_PTS]
    for v in range(16):
        for u in range(16):
            x = EAR_X0 + (u + 0.5) / 16.0 * EAR_W
            y = EAR_Y1 - (v + 0.5) / 16.0 * EAR_H
            g = h(u, v, 11)
            rim = MAIN[1]
            if inside(inner_poly, x, y):
                # 內耳：深灰，幾條從耳根往耳尖散開的淺色細毛
                ang = math.atan2(x - EAR_C[0], y + 2.6)
                streak = abs(math.sin(ang * 9.0)) > 0.90 and y > -0.6
                front = EAR_STREAK if streak else EAR_INNER[1 if (g > 0.7 or y < -0.8) else 0]
            else:
                front = rim
            tex[v, 32 + u] = (*front, 255)
            back = MAIN[2] if (y > 3.2 or g > 0.86) else MAIN[1]      # 背面：身體色，耳尖深一點
            tex[v, 48 + u] = (*back, 255)
    Image.fromarray(tex, "RGBA").save(out)


if __name__ == "__main__":
    paint_body(sys.argv[1])
    if len(sys.argv) > 2:
        paint_parts(sys.argv[2])
