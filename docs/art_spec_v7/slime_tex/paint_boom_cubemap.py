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
CRACK_REST = np.array([128, 70, 34]) / 255.0   # 使用者「熄掉才會變棕色花紋」：貼圖上的裂紋是棕色，平常由發光層蓋成亮黃    # 平常的裂紋線心：橘（SR2 _CrackColor FF8200 稍暗、不發光）
CRACK_EDGE = np.array([92, 44, 26]) / 255.0     # 裂紋兩側：暗紅褐（像冷掉的熔岩殼縫）
GLOW = np.array([255, 212, 28]) / 255.0           # 發光層：飽和亮黃（使用者「花紋不夠黃」；第 18 輪 255,238,150 偏米白）
A_BODY = 210
A_SHELL = 118    # 第 19 輪：外殼更透，黃色燃料中心更明顯（邊緣紅由 emitShellFresnel 補）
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
    c = np.clip((cube_sample(cm, d) - 0.05) / 0.34, 0, 1) * m   # 拉對比：SR2 線心約 0.4～0.9，背景 <0.04
    c_line = c.copy()   # 發光層用沒膨脹的細線（第 18 輪膨脹後的發光是一塊塊）
    # 第 15 輪太細（多半 1～2 texel，遠看整顆紅球）：在貼圖上做一次 3×3 膨脹，線心保留、兩側柔和變寬到 3～4 texel
    for _ in range(1):
        pad = np.pad(c, 1)
        mx = np.max([pad[1 + dy:1 + dy + N, 1 + dx:1 + dx + N] for dy in (-1, 0, 1) for dx in (-1, 0, 1)], axis=0)
        c = np.maximum(c, 0.62 * mx) * m
    t = np.clip(cv.pos[..., 1] / 12.0, 0, 1)[..., None]
    base = RED_LO * (1 - t) + RED_HI * t
    # 第 15 輪暗橘和紅色亮度幾乎一樣、看不到：改成「暗紅褐的邊＋橘色線心」，明暗、色相都和身體分開，但不發光
    kd = (np.clip(c * 2.5, 0, 1) * (1 - np.clip((c - 0.45) * 3, 0, 1)) * 0.60)[..., None]
    ko = (np.clip((c - 0.45) / 0.50, 0, 1) * 0.75)[..., None]
    col = base * (1 - kd) + CRACK_EDGE * kd
    col = col * (1 - ko) + CRACK_REST * ko
    out = np.zeros((N, N, 4), np.uint8)
    out[m, :3] = (col[m] * 255).astype(np.uint8)
    # 使用者「Boom 中心有燃料會以黃底」（平常就是）：外殼變透，讓全亮的黃色內核從正面透出來；邊緣只有外殼＝紅橘。裂紋處外殼較不透明，平常看得到暗裂紋
    out[m, 3] = (A_SHELL + (A_BODY - A_SHELL + 30) * np.maximum(kd, ko)[..., 0])[m].clip(0, 255).astype(np.uint8)
    Image.fromarray(out, "RGBA").save(dst)
    # 第 21 輪（使用者「再修一修」：第 20 輪裂紋斷斷續續、像素感重）：發光層改 GN=1024，
    # 把每個 256 texel 的身體位置往外補進沒用到的格子後雙線性放大 4 倍，在 1024 上直接取樣 SR2 cubemap → 細線連續
    GN = N * 4
    pos = cv.pos.astype(np.float64).copy()
    filled = m.copy()
    for _ in range(4):   # 島邊緣外補值，放大時邊緣不會被 0 拉歪
        pad = np.pad(pos, ((1, 1), (1, 1), (0, 0))); pf = np.pad(filled, 1).astype(np.float64)
        acc = np.zeros_like(pos); cnt = np.zeros(pos.shape[:2])
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                w = pf[1 + dy:1 + dy + N, 1 + dx:1 + dx + N]
                acc += pad[1 + dy:1 + dy + N, 1 + dx:1 + dx + N] * w[..., None]; cnt += w
        new = ~filled & (cnt > 0)
        pos[new] = acc[new] / cnt[new][:, None]; filled = filled | new
    up = np.stack([np.asarray(Image.fromarray(pos[..., k].astype(np.float32), "F").resize((GN, GN), Image.BILINEAR)) for k in range(3)], -1)
    mg = np.asarray(Image.fromarray(m.astype(np.uint8) * 255).resize((GN, GN), Image.NEAREST)) > 0
    dg = up - C
    dg = dg / (np.linalg.norm(dg, axis=-1, keepdims=True) + 1e-9)
    cg = np.clip((cube_sample(cm, dg) - 0.05) / 0.34, 0, 1) * mg
    # 使用者「裂紋先把它 opaque 後就可以比較明顯，要再鮮艷一點」：線心整條不透明，邊緣柔 1～2 texel，外加一圈淡光暈
    pad = np.pad(cg, 3)
    halo = np.max([pad[3 + dy:3 + dy + GN, 3 + dx:3 + dx + GN] for dy in range(-3, 4, 3) for dx in range(-3, 4, 3)], axis=0)
    gc = np.maximum(np.clip((cg - 0.20) / 0.16, 0, 1), 0.25 * halo) * mg
    glow = np.zeros((GN, GN, 4), np.uint8)
    glow[mg, :3] = (GLOW * 255).astype(np.uint8)   # 半透明自發光層：顏色固定亮黃、強度放在 α
    glow[..., 3] = (gc * 255).astype(np.uint8)
    Image.fromarray(glow, "RGBA").save(dst_glow)
    print("glow", GN, "opaque", int((gc > 0.98).sum()))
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
