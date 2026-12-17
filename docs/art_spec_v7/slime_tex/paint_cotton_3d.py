"""Cotton 史萊姆身體貼圖：照 3D 高度上色，4 階奶油金，取代舊的 243 色平滑漸層。

材質卡（Step 0）
1. 是什麼：Cotton Slime，兔型史萊姆；整隻是暖奶油金的果凍，沒有花紋。
2. 特性：啞光柔軟，窄明度跨度；上面受光偏亮偏黃，下面偏深偏橘（色相往暖橘移，不變灰）。
3. 現實參照：奶油色垂耳兔的短毛、焦糖布丁（上淺下深的柔和分層）。
4. 原版參照：entity/rabbit/gold.png（大塊底色、3~4 階、色塊邊緣交錯不平滑）。
SR2 參照：cotton_slime_sr2.png 圖示（身體 #ECC473、耳朵和鬍鬚 #FFDB94），SR2 模型身體沒有花紋。

每個貼圖像素先換回身體表面的 3D 位置，再依高度分階；階和階的交界用 3D 雜訊錯開 1 格，跨面接得上。
Run: python -I paint_cotton_3d.py <cotton_slime.png>（就地覆寫，透明度沿用原檔）
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import slime_body_preview as sb   # noqa: E402

RAMP = [(0xF7, 0xD6, 0x8A), (0xEE, 0xC8, 0x7A), (0xE7, 0xBD, 0x6E), (0xDE, 0xB1, 0x64)]   # 上→下（陰影只深一點）
CORE = [(0xEA, 0xC0, 0x72), (0xE2, 0xB4, 0x66)]


def h(ix, iy, iz, s=0):
    n = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (s * 2654435761)
    n = (n ^ (n >> 13)) * 1274126177
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def cell(p, size, s):
    return h(int(math.floor(p[0] / size)), int(math.floor(p[1] / size)), int(math.floor(p[2] / size)), s)


def colour(p):
    y = p[1] + (cell(p, 1.6, 3) - 0.5) * 1.3          # 交界錯開
    if y > 9.6:
        return RAMP[0]
    if y > 4.4:
        return RAMP[1]
    if y > 1.6:
        return RAMP[2]
    return RAMP[3]


def paint(out):
    old = np.array(Image.open(out).convert("RGBA"))
    tex = old.copy()
    for shell in (True, False):
        for (u, v), (p, n) in sb.texel_positions(shell).items():
            if 0 <= u < 64 and 0 <= v < 64 and old[v, u, 3] > 0:
                if shell:
                    tex[v, u, :3] = colour(p)
                else:
                    q = (p[0] * 1.5, (p[1] - 1) * 1.5, p[2] * 1.5)
                    tex[v, u, :3] = CORE[0 if q[1] > 5 else 1]
    Image.fromarray(tex, "RGBA").save(out)


if __name__ == "__main__":
    paint(sys.argv[1])
