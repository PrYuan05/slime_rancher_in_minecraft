"""Dervish 史萊姆身體：補上 SR2 的灰色波浪花紋（使用者：「dervish 還缺灰色的花紋」）。

材質卡（Step 0）
1. 是什麼：Dervish Slime 身體，Powderfall／風之區的旋風史萊姆；SR2 圖示與 body_stripes_dervish 遮罩：紫色上半、
   身體中下段一條細的淡灰紫「波浪帶」，帶下面隔一段紫，再往下是灰藍紫的底部（風的層次）。
2. 特性：平滑果凍，花紋是柔和的波浪色帶（不是硬邊方塊），沿身體繞一圈連續；打光交給遊戲，只做很淡的上下漸層。
3. 現實參照：旋風／沙塵暴的水平層雲帶、土星環上下的雲帶。
4. 原版參照：無直接對應（史萊姆身體是平滑材質，不受 16 texel／格限制），256×256（每格 4 texel）。

做法（工法 H 第 3 點「用世界座標著色」）：每個 256 像素換回身體表面位置（paint_boom_ssbrush.BodyCanvas），
依「高度 y 和方位角」算波浪帶，跨面、跨轉角天然連續。
Run: python -I paint_dervish_bands.py <原 64×64 dervish_slime.png> <out 256×256.png> [preview.png]
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_boom_ssbrush as pb   # noqa: E402

sb, N, K = pb.sb, pb.N, pb.K
BAND = np.array([172, 168, 218]) / 255.0     # SR2 圖示波浪帶 淡灰紫
BOTTOM = np.array([140, 142, 198]) / 255.0   # SR2 圖示底部 灰藍紫
WAVE_K, WAVE_A = 3, 0.42                     # 繞一圈 3 個波、振幅 0.42 px
BAND_Y, BAND_HW = 4.3, 0.48                  # 波浪帶中心高度（臉的嘴巴下面、環的上面）、半寬
BOTTOM_Y = 2.6                               # 底部灰區從這裡往下漸入


def sstep(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def paint(src, dst, preview=None):
    cv = pb.BodyCanvas()
    m = cv.mask
    y = cv.pos[..., 1]
    az = np.arctan2(cv.pos[..., 0], -cv.pos[..., 2])
    wave = WAVE_A * np.sin(WAVE_K * az + 0.6)
    d = np.abs(y - (BAND_Y + wave))
    band_a = 0.92 * (1 - sstep(BAND_HW - 0.12, BAND_HW + 0.12, d))
    bot_a = 0.85 * (1 - sstep(BOTTOM_Y - 0.9, BOTTOM_Y + 0.3, y - 0.8 * wave))
    old = Image.open(src).convert("RGBA")
    rgb = np.asarray(old.convert("RGB").resize((N, N), Image.NEAREST)).astype(np.float64) / 255.0   # 不能 BILINEAR：圖集各區之間會滲進深色接縫
    alpha = np.asarray(old.resize((N, N), Image.NEAREST))[..., 3].copy()
    col = rgb * (1 - bot_a[..., None]) + BOTTOM * bot_a[..., None]
    col = col * (1 - band_a[..., None]) + BAND * band_a[..., None]
    out = np.asarray(old.resize((N, N), Image.NEAREST)).copy()
    out[m, :3] = (col[m] * 255).astype(np.uint8)
    out[m, 3] = alpha[m]
    Image.fromarray(out, "RGBA").save(dst)
    print("band texels", int((m & (band_a > 0.4)).sum()), "bottom texels", int((m & (bot_a > 0.4)).sum()))
    if preview:
        sb.TRIS_SHELL = [(p, n, uv * K) for p, n, uv in sb.TRIS_SHELL]
        sb.TRIS_CORE = [(p, n, uv * K) for p, n, uv in sb.TRIS_CORE]
        img = Image.open(dst)
        shots = [sb.render(img, yaw, pitch, px=300) for yaw, pitch in ((0, 10), (40, 18), (90, 8), (180, 10), (20, 62))]
        sheet = Image.new("RGB", (300 * len(shots), 300))
        for i, s in enumerate(shots):
            sheet.paste(s, (300 * i, 0))
        sheet.save(preview)


if __name__ == "__main__":
    paint(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else None)
