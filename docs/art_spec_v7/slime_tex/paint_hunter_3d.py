"""Hunter 史萊姆貼圖：照 3D 位置畫（眼罩帶繞全身一圈）。

材質卡（Step 0）
1. 是什麼：Hunter Slime，Powderfall 的貓型史萊姆；身體像短毛皮，頭頂一塊淡紫粉的「兜帽」，眼睛那圈是深藍黑眼罩帶。
2. 特性：啞光短毛，柔和窄明度；眼罩帶邊緣是毛邊（不規則小鋸齒），不是直線。
3. 現實參照：浣熊／黑足貓臉上的深色眼罩毛色；短毛貓毛皮的分區毛色。
4. 原版參照：entity/cat/black.png、ocelot.png 的分區毛色（大塊色區＋邊緣 1~2 px 交錯）。
SR2 參照：wiki 的 Hunter 表情圖（兜帽 #9B6D71~#BC8E92、眼罩 #281D33、下半身 #452527~#592C1E），
SR2 原檔 body_stripes_hunter.png（一條繞全身的水平帶）。

每個貼圖像素先換回身體表面的 3D 位置（slime_body_preview.texel_positions），再依高度和繞身角度上色，
所以花紋跨面自然接上，沒有每面 1 px 的外框。
Run: python -I paint_hunter_3d.py <out.png>
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import slime_body_preview as sb   # noqa: E402

HOOD = [(0xAB, 0x78, 0x7C), (0x9C, 0x6A, 0x6E), (0x8C, 0x5C, 0x5F)]
RIM = [(0x80, 0x48, 0x3A), (0x72, 0x3E, 0x33)]
BAND = [(0x31, 0x23, 0x3B), (0x29, 0x1D, 0x33), (0x22, 0x18, 0x2B)]
LOW = [(0x5C, 0x2F, 0x27), (0x4F, 0x28, 0x23), (0x44, 0x22, 0x20)]

BAND_LO, BAND_HI = 5.95, 8.35     # 眼睛在 y≈6.8 附近（臉貼在 z=-6，y＝6＋fy）；嘴在 5.4 以下，留在帶子外
RIM_W = 0.55


def h(ix, iy, iz, s=0):
    """穩定的整數雜湊 → 0..1"""
    n = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (s * 2654435761)
    n = (n ^ (n >> 13)) * 1274126177
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def cell_noise(p, size, s):
    return h(int(math.floor(p[0] / size)), int(math.floor(p[1] / size)), int(math.floor(p[2] / size)), s)


def jag(theta, s, amp):
    """沿身體一圈的毛邊：每 ~0.9 格一個小齒，高度不一"""
    per = 2 * math.pi * 6 / 0.9
    k = theta / (2 * math.pi) * per
    i = int(math.floor(k))
    f = k - i
    a, b = h(i, s, 7), h(i + 1, s, 7)
    tooth = 1 - abs(2 * f - 1)          # 三角齒
    return amp * ((a + (b - a) * f) - 0.5) * 1.2 + amp * 0.6 * (tooth - 0.5) * (0.6 + a)


def colour(p, n):
    x, y, z = p
    theta = math.atan2(x, -z)          # 0 = 正面（臉）
    lo = BAND_LO + jag(theta, 1, 0.42)
    hi = BAND_HI + jag(theta, 2, 0.42)
    grain = cell_noise(p, 1.25, 3)
    if lo <= y <= hi:
        t = (y - lo) / max(hi - lo, 1e-3)
        k = 2 if t < 0.25 else (0 if t > 0.8 and grain > 0.45 else 1)
        return BAND[k]
    if y > hi:
        if y < hi + RIM_W + 0.25 * (grain - 0.5):
            return RIM[0 if grain > 0.4 else 1]
        # 兜帽：越往上越亮，像素簇交錯
        t = min(1.0, (y - hi) / (12.0 - hi))
        idx = 2 - min(2, int(t * 2.6 + (grain - 0.5) * 0.45 + 0.35))   # 兜帽：只在色階交界處交錯，不要滿面方塊
        return HOOD[idx]
    # 下半身：越往下越暗
    t = max(0.0, min(1.0, y / lo))
    idx = 2 - min(2, int(t * 2.4 + (grain - 0.5) * 0.9 + 0.3))
    return LOW[idx]


def sphere(p):
    """遊戲裡 Hunter 的殼會被推成以 (0,6,0) 為中心、半徑 6 的球（SlimeBodyMesh.spherize），照球面位置上色。"""
    d = np.array([p[0], p[1] - 6.0, p[2]])
    l = float(np.linalg.norm(d))
    return d * (6.0 / l) + np.array([0, 6.0, 0]) if l > 1e-4 else np.array(p)


def paint(out):
    tex = np.zeros((64, 64, 4), np.uint8)
    for shell in (True, False):
        for (u, v), (p, n) in sb.texel_positions(shell).items():
            if 0 <= u < 64 and 0 <= v < 64:
                q = sphere(p) if shell else np.array([p[0] * 1.5, (p[1] - 1) * 1.5, p[2] * 1.5])   # 核心換算到殼的比例
                tex[v, u, :3] = colour(q, n)
                tex[v, u, 3] = 255
    Image.fromarray(tex, "RGBA").save(out)


if __name__ == "__main__":
    paint(sys.argv[1])
