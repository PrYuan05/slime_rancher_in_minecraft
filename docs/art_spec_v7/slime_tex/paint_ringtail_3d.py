"""Ringtail 史萊姆貼圖：照 3D 位置畫（浣熊眼罩、淺色口鼻與肚子）＋石像版。

材質卡（Step 0）
1. 是什麼：Ringtail Slime，晚上活動的浣熊型史萊姆；白天曬到太陽會變成石像。
   身體上半是棕色毛皮，眼睛那圈是一條深棕眼罩，正面眼罩下方到肚子是淺棕色口鼻／肚子。
2. 特性：啞光短毛，柔和窄明度；眼罩下緣在兩眼下方往下垂、在鼻樑處往上收（浣熊臉），邊緣是小毛邊。
   石像版：沒有毛，是啞光、帶淡紫灰的砂岩雕刻；眼罩是刻進去的淺凹槽（顏色稍深、邊緣一圈刻線）。
3. 現實參照：浣熊（Procyon lotor）臉上的黑色眼罩與白色口鼻；石像參照淺色砂岩／石灰岩雕像（風化的淡紫灰）。
4. 原版參照：entity/fox/fox.png 的分區毛色（大塊色區＋1~2 px 交錯邊）；石像參照 block/calcite.png、
   block/smooth_stone 的柔和石面（窄明度、少量深色小孔）。
SR2 參照：ringtail_slime_sr2.png 圖示（身體 #734C37、眼罩 #4A3123、口鼻 #BD8F6B），
mask_ringtail_multicolor.png（眼罩形狀），alb_ringtail_statue.png（石像色 #A89DA7、刻線 #6C6F88）。

每個貼圖像素先換回身體表面的 3D 位置（slime_body_preview.texel_positions），再依高度和繞身角度上色。
Run: python -I paint_ringtail_3d.py <ringtail_slime.png> <ringtail_statue.png> <ringtail_parts.png> <ringtail_parts_stone.png>
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import slime_body_preview as sb   # noqa: E402

MAIN = [(0x80, 0x57, 0x40), (0x75, 0x4D, 0x38), (0x69, 0x44, 0x31)]
MASK = [(0x52, 0x37, 0x28), (0x4A, 0x31, 0x23), (0x41, 0x2B, 0x1F)]
TAN = [(0xC9, 0x9C, 0x77), (0xBD, 0x8F, 0x6B), (0xAF, 0x82, 0x60)]
LOWB = [(0x66, 0x42, 0x30), (0x5C, 0x3B, 0x2B)]          # 背面下半：比頭頂暗一點

STONE = [(0xC0, 0xB4, 0xBB), (0xB4, 0xA9, 0xB1), (0xA8, 0x9D, 0xA7), (0x9C, 0x92, 0x9C)]
STONE_GROOVE = [(0x7E, 0x7C, 0x93), (0x70, 0x70, 0x88)]
STONE_MASK = [(0x96, 0x8D, 0x9A), (0x8C, 0x84, 0x93)]

EYE_X, EYE_Y = 2.8, 6.8
MASK_SHIFT = 0.0   # Gordo 的臉比小史萊姆低（眼睛落在 y≈6.0），Gordo 版眼罩整條往下移


def h(ix, iy, iz, s=0):
    n = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (s * 2654435761)
    n = (n ^ (n >> 13)) * 1274126177
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def cell_noise(p, size, s):
    return h(int(math.floor(p[0] / size)), int(math.floor(p[1] / size)), int(math.floor(p[2] / size)), s)


def jag(theta, s, amp):
    per = 2 * math.pi * 6 / 0.9
    k = theta / (2 * math.pi) * per
    i = int(math.floor(k)); f = k - i
    a, b = h(i, s, 7), h(i + 1, s, 7)
    return amp * ((a + (b - a) * f) - 0.5)


def mask_edges(x, y, z, theta):
    """眼罩上下緣（y）。正面：下緣在兩眼下方往下垂、鼻樑處往上收；背面是一條平的帶子。"""
    front = max(0.0, math.cos(theta)) ** 1.5
    eye = math.exp(-((abs(x) - EYE_X) ** 2) / (2 * 1.1 ** 2))
    bridge = math.exp(-(x ** 2) / (2 * 0.8 ** 2))
    lo = 6.0 - MASK_SHIFT - front * (0.9 * eye - 0.7 * bridge) + jag(theta, 1, 0.18)
    hi = 8.7 - MASK_SHIFT + front * 0.2 * eye - front * 0.2 * bridge + jag(theta, 2, 0.30)
    return lo, hi


def colour(p):
    x, y, z = p
    theta = math.atan2(x, -z)          # 0 = 正面（臉）
    grain = cell_noise(p, 1.25, 3)
    lo, hi = mask_edges(x, y, z, theta)
    if lo <= y <= hi:
        t = (y - lo) / max(hi - lo, 1e-3)
        return MASK[2 if t < 0.2 else (0 if t > 0.85 and grain > 0.5 else 1)]
    if y > hi:
        t = min(1.0, (y - hi) / (12.0 - hi))
        return MAIN[2 - min(2, int(t * 2.4 + (grain - 0.5) * 0.45 + 0.4))]
    # 眼罩下方：正面是淺棕口鼻＋肚子，往兩側漸漸回到棕色
    front = math.cos(theta)
    belly = front - 0.45 + 0.06 * (grain - 0.5) + 0.03 * (lo - y)
    if belly > 0:
        t = max(0.0, min(1.0, y / lo))
        return TAN[2 - min(2, int(t * 2.2 + (grain - 0.5) * 0.6 + 0.4))]
    return LOWB[0 if grain > 0.45 else 1]


def stone_colour(p):
    x, y, z = p
    theta = math.atan2(x, -z)
    grain = cell_noise(p, 1.1, 5)
    pore = cell_noise(p, 0.6, 9)
    lo, hi = mask_edges(x, y, z, theta)
    if lo - 0.7 <= y < lo or hi < y <= hi + 0.7:
        return STONE_GROOVE[0 if grain > 0.4 else 1]                    # 眼罩外緣一圈刻線
    if lo <= y <= hi:
        return STONE_MASK[0 if grain > 0.5 else 1]                      # 眼罩：淺凹，稍深
    t = max(0.0, min(1.0, y / 12.0))
    k = 3 - min(3, int(t * 3.0 + (grain - 0.5) * 0.9 + 0.5))
    if pore > 0.93:
        k = min(3, k + 1)                                              # 少量小孔
    return STONE[k]


def paint(out, fn):
    tex = np.zeros((64, 64, 4), np.uint8)
    for shell in (True, False):
        for (u, v), (p, n) in sb.texel_positions(shell).items():
            if 0 <= u < 64 and 0 <= v < 64:
                q = p if shell else np.array([p[0] * 1.5, (p[1] - 1) * 1.5, p[2] * 1.5])
                tex[v, u, :3] = fn(q)
                tex[v, u, 3] = 255
    Image.fromarray(tex, "RGBA").save(out)


# ---- 耳朵和尾巴（ringtail_parts.png 64×32）----------------------------------------------
# 左半 32×32 是尾巴：u＝繞尾巴一圈、v＝從尾根（上）到尾尖（下）；SlimeTraitMeshes.RT_TAIL_BANDS 的三條環紋。
# 右上 (32..48, 0..16) 耳朵正面、(48..64, 0..16) 耳朵背面；局部 x∈[-2.2,2.4]、y∈[-2.6,3.8]（和 rtEarU/rtEarV 一樣）。
TAIL_BANDS = [(0.20, 0.29), (0.42, 0.51), (0.63, 0.72)]
EAR_CTRL = [(-1.6, -2.4), (-1.8, -0.2), (-1.6, 1.5), (-0.9, 2.8), (0.1, 3.5),
            (1.1, 3.2), (1.8, 2.2), (2.1, 0.6), (2.0, -0.8), (1.8, -2.4)]


def ear_outline(n=60):
    c = EAR_CTRL; segs = len(c) - 1; out = []
    for k in range(n + 1):
        g = k * segs / n; i = min(int(g), segs - 1); t = g - i
        p0, p1, p2, p3 = c[max(i - 1, 0)], c[i], c[i + 1], c[min(i + 2, segs)]
        out.append(tuple(0.5 * (2 * p1[a] + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t * t
                                + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t ** 3) for a in range(2)))
    return out


def inside(poly, x, y):
    r = False
    for (x1, y1), (x2, y2) in zip(poly, poly[1:] + poly[:1]):
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            r = not r
    return r


def edge_dist(poly, x, y):
    best = 1e9
    for (x1, y1), (x2, y2) in zip(poly, poly[1:] + poly[:1]):
        dx, dy = x2 - x1, y2 - y1; L = dx * dx + dy * dy
        t = 0 if L == 0 else max(0, min(1, ((x - x1) * dx + (y - y1) * dy) / L))
        best = min(best, math.hypot(x - x1 - t * dx, y - y1 - t * dy))
    return best


def paint_parts(out, stone):
    tex = np.zeros((32, 64, 4), np.uint8)
    tex[..., 3] = 255
    # 尾巴：毛沿長軸方向（縱向 1×2~1×4 的像素簇），環紋邊緣是毛邊（每欄上下差 0~1 格）
    for u in range(32):
        for v in range(32):
            s = (v + 0.5) / 32
            fur = h(u, v // 3 + (u * 7) % 3, 11)          # 縱向一簇一簇
            col_off = int(h(u, 0, 13) * 2.2) - 1             # 環紋邊緣每欄錯開
            sv = (v + col_off * 0.7 + 0.5) / 32
            band = any(a <= sv < b for a, b in TAIL_BANDS)
            edge = any(abs(sv - a) < 0.022 or abs(sv - b) < 0.022 for a, b in TAIL_BANDS)
            if stone:
                if edge:
                    c = STONE_GROOVE[0 if fur > 0.5 else 1]          # 環紋刻線
                elif band:
                    c = STONE_MASK[0 if fur > 0.45 else 1]
                else:
                    k = 1 if fur > 0.62 else (2 if fur > 0.2 else 3)
                    if s > 0.8: k = max(0, k - 1)                     # 尾尖朝上，亮一點
                    c = STONE[k]
            else:
                if band:
                    c = MASK[0 if fur > 0.7 else (1 if fur > 0.25 else 2)]
                else:
                    k = 0 if fur > 0.72 else (1 if fur > 0.25 else 2)
                    if s < 0.12: k = min(2, k + 1)                    # 尾根暗一點
                    c = MAIN[k]
            tex[v, u, :3] = c
    # 耳朵
    poly = ear_outline()
    for back in (False, True):
        for px in range(16):
            for py in range(16):
                x = -2.2 + (px + 0.5) / 16 * 4.6
                y = 3.8 - (py + 0.5) / 16 * 6.4
                u = (48 if back else 32) + px
                inn = inside(poly, x, y)
                d = edge_dist(poly, x, y) if inn else 0
                fur = h(px, py // 2, 17 + back)
                cx, cy = 0.2, 1.3
                if stone:
                    if not back and inn and 0.55 < d < 0.85:
                        c = STONE_GROOVE[0 if fur > 0.5 else 1]          # 內耳外圍刻線
                    elif not back and inn and d >= 0.85:
                        c = STONE_MASK[0 if fur > 0.5 else 1]
                    else:
                        c = STONE[1 if fur > 0.6 else 2]
                elif back or not inn or d < 0.6:
                    c = MAIN[0 if fur > 0.7 else (1 if fur > 0.25 else 2)]   # 背面、正面外框：身體色毛皮
                else:
                    r = math.hypot((x - cx) / 1.2, (y - cy) / 1.7)
                    if d < 0.95 and fur > 0.45:
                        c = TAN[0]                                       # 內耳邊緣一圈淺色絨毛
                    elif r < 0.55:
                        c = TAN[2]                                       # 內耳最深處
                    else:
                        c = TAN[1] if fur > 0.3 else TAN[2]
                tex[py, u, :3] = c
    Image.fromarray(tex, "RGBA").save(out)


if __name__ == "__main__":
    paint(sys.argv[1], colour)
    paint(sys.argv[2], stone_colour)
    if len(sys.argv) > 4:
        paint_parts(sys.argv[3], False)
        paint_parts(sys.argv[4], True)
    if len(sys.argv) > 6:          # Ringtail Gordo：眼罩往下移 0.8
        MASK_SHIFT = 0.8
        paint(sys.argv[5], colour)
        paint(sys.argv[6], stone_colour)
