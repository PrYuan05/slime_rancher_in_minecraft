"""Boom 史萊姆身體：直接把 SR2 原始裂紋 cubemap 投影到我們的身體上（使用者：「他一般花紋不會這麼亮，只有要爆炸時才會特別亮
（感覺花紋也不太對）」；外觀審核：SR2 是 boomslime_cracks.png 256×1536 cubemap，連成一格一格的多邊形網，細線帶柔和光暈）。

材質卡（Step 0）
1. 是什麼：Boom Slime 身體（Ember Valley），紅色果凍、表面一張熔岩裂紋網；平常裂紋是暗橘、不發光，快爆炸時才亮。
2. 特性：平滑果凍＋細裂紋（線心較亮、兩側柔和淡出）；打光交給遊戲，只做很淡的上下漸層。
3. 現實參照：冷卻中的熔岩殼（pahoehoe）——黑紅殼面裂成多邊形，裂縫底下透出暗橘。
4. 原版參照：無（史萊姆身體是平滑材質，256×256、每格 4 texel）。

做法：每個 256 像素換回身體表面位置（paint_boom_ssbrush.BodyCanvas），從身體中心看的方向查 cubemap（Unity 面序 +X −X +Y −Y +Z −Z，
每面 256×256 由上往下排），得到裂紋強度 c（0..1）：
  - 身體貼圖 boom_slime.png：紅色身體往暗橘 CRACK_REST 混 c（平常的樣子，不發光）。
  - 發光層 boom_slime_cracks_glow.png：只有裂紋（亮橘 #FF8200 系，RGB 已乘上 c、α=c），快爆炸時用加法疊上去。
Run: python -I paint_boom_cubemap.py <SR2 boomslime_cracks.png> <out body 256.png> <out glow 256.png> [preview.png]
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
RED_LO, RED_HI = pb.RED_LO, pb.RED_HI
CRACK_REST = np.array([196, 84, 30]) / 255.0     # 平常的裂紋：暗橘（SR2 _CrackColor FF8200 調暗、不發光）
GLOW = np.array([255, 150, 40]) / 255.0          # 發光層：亮橘
A_BODY = 210
C = np.array([0.0, 6.0, 0.0])


def cube_sample(cm, d):
    """d: (...,3) 方向 → cubemap 灰階 0..1（雙線性）。cm: (1536,256) float。"""
    x, y, z = d[..., 0], d[..., 1], -d[..., 2]          # 我們臉朝 -z；換成 Unity 左手座標（+z 朝前）
    ax, ay, az = np.abs(x), np.abs(y), np.abs(z)
    face = np.where((ax >= ay) & (ax >= az), np.where(x > 0, 0, 1),
           np.where(ay >= az, np.where(y > 0, 2, 3), np.where(z > 0, 4, 5)))
    ma = np.maximum(np.maximum(ax, ay), az) + 1e-9
    sc = np.select([face == 0, face == 1, face == 2, face == 3, face == 4, face == 5], [-z, z, x, x, x, -x])
    tc = np.select([face == 0, face == 1, face == 2, face == 3, face == 4, face == 5], [-y, -y, z, -z, -y, -y])
    u = (sc / ma + 1) * 0.5 * 255
    v = (tc / ma + 1) * 0.5 * 255
    u0 = np.clip(np.floor(u).astype(int), 0, 254); v0 = np.clip(np.floor(v).astype(int), 0, 254)
    fu = u - u0; fv = v - v0
    row = face * 256
    g = lambda vv, uu: cm[row + vv, uu]
    return (g(v0, u0) * (1 - fu) * (1 - fv) + g(v0, u0 + 1) * fu * (1 - fv)
            + g(v0 + 1, u0) * (1 - fu) * fv + g(v0 + 1, u0 + 1) * fu * fv)


def paint(cube_png, dst, dst_glow, preview=None):
    cm = np.asarray(Image.open(cube_png).convert("L")).astype(np.float64) / 255.0
    cv = pb.BodyCanvas()
    m = cv.mask
    d = cv.pos - C
    d = d / (np.linalg.norm(d, axis=-1, keepdims=True) + 1e-9)
    c = np.clip((cube_sample(cm, d) - 0.06) / 0.40, 0, 1)   # 拉對比：SR2 線心約 0.4～0.9，背景 <0.06
    t = np.clip(cv.pos[..., 1] / 12.0, 0, 1)[..., None]
    base = RED_LO * (1 - t) + RED_HI * t
    k = (c * 0.92)[..., None]
    col = base * (1 - k) + CRACK_REST * k
    out = np.zeros((N, N, 4), np.uint8)
    out[m, :3] = (col[m] * 255).astype(np.uint8)
    out[m, 3] = A_BODY
    Image.fromarray(out, "RGBA").save(dst)
    glow = np.zeros((N, N, 4), np.uint8)
    gc = (c ** 1.3)[..., None]
    glow[m, :3] = (GLOW * gc)[m] * 255
    glow[m, 3] = (gc[m, 0] * 255).astype(np.uint8)
    Image.fromarray(glow, "RGBA").save(dst_glow)
    print("crack texels (c>0.35)", int((m & (c > 0.35)).sum()), "of", int(m.sum()))
    if preview:
        sb.TRIS_SHELL = [(p, n, uv * K) for p, n, uv in sb.TRIS_SHELL]
        sb.TRIS_CORE = [(p, n, uv * K) for p, n, uv in sb.TRIS_CORE]
        shots = []
        for src_img in (dst, dst_glow):
            img = Image.open(src_img)
            shots += [sb.render(img, yaw, pitch, px=260) for yaw, pitch in ((0, 10), (45, 18), (90, 8), (180, 10), (20, 70))]
        sheet = Image.new("RGB", (260 * 5, 520))
        for i, s in enumerate(shots):
            sheet.paste(s, (260 * (i % 5), 260 * (i // 5)))
        sheet.save(preview)


if __name__ == "__main__":
    paint(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4] if len(sys.argv) > 4 else None)
