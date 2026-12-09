#!/usr/bin/env python3
"""地形 30 張貼圖重繪（模型材質 session，2026-12-09）。取代 paint_route_a_rf.py／paint_route_a_m2.py／paint_moondew_flower.py 的輸出。

舊版問題：沙、土、砂岩、紅寶石草、雪是單點雜訊（沒有像素簇）；軟岩、巨岩、火山灰岩、雪、冰是把原版 calcite／packed_ice
旋轉後線性對應，平鋪後變成規律斜紋；導引信標、歸鄉傳送門、海霧燈、Gordo 間歇泉頂是 3×3 重複的圓環圖示。

這一版全部用程式重畫（工法 B），共用一條管線：
  高度場 h（環面無縫：整數頻率餘弦、環面 Worley 細胞）
  → 左上光源打光：亮度 = h + k·(∂h/∂x + ∂h/∂y)（坡面朝左上就亮）
  → 依比例（分位數）量化成色階索引（控制每色佔比 ≤ 40%）
  → 清掉孤兒像素（四鄰都不同色的單點）
  → 色階由 hue_ramp 產生：亮部往暖、暗部往冷。

材質設定卡（Step 0，每種一句，詳細見 docs/collab/models_textures.md「地形 30 張」）
- sr2_soft_rock（含 _light／_dark）：風化的淡紫灰流紋岩／石灰岩。現實：風化石灰岩的圓鈍岩塊。原版：calcite（大圓簇、左上亮）。
- ember_boulder_rock（含 _dark）：球狀風化安山岩，大圓塊上有洋蔥皮狀剝落環。原版：calcite，簇更大、加同心環。
- ember_ash_rock：深灰紫熔結凝灰岩，水平壓扁的深色火焰石（fiamme）夾淺色岩屑。原版：tuff。深色分流 1。
- sr2_soil：暖色壤土，小團粒加少數灰褐小石子。原版：dirt。
- sr2_sand：細砂，窄明度跨度小顆粒簇。原版：sand。
- sr2_sandstone（新增 _top／_bottom）：細石英砂岩。原版：sandstone 三件套（側面上方壓實頂蓋層，下方圓潤碎屑塊；頂面柔和砂粒；底面滿版碎屑）。
- ember_clay_*（新增 _top）：張掖丹霞的彩色砂泥岩層。側面是微波狀水平層理，每層一種顏色；頂面是近平的陶土（原版 terracotta）。
- ember_red_shrub：紅葉石楠的整塊葉叢（不透明）。原版：oak_leaves 的葉片簇，空隙填深紅。
- ember_teal_tuft：青綠短草叢（交叉）。原版：short_grass 的葉片剪影。
- ruby_grass_block：紅寶石草。頂面原版 grass_block_top 的小簇；側面是新的 sr2_soil 加上 grass_block_side_overlay 式的垂草邊。
- sr2_snow：帶青的雪（#9CD4DE 一帶），近平，大而淡的風吹面。原版：snow。
- sr2_glacier_ice：冰川冰，原版 packed_ice 的短斜向氣泡紋，但不規則分布。
- gordo_geyser_top：軟岩頂面中央一個噴氣口（側面是 sr2_soft_rock，所以外圈沿用同一張軟岩）。
- guide_beacon／home_portal／sea_fog_lamp：磨光軟岩（polished_* 式，1 px 斜面框）嵌發光件：青綠水晶、紫色傳送面、淡藍燈窗。
- moondew_flower（含 _open／_spent）、item/jetpack_booster：手繪像素圖，修形與明暗。

寫入前先備份到 .texture_backups/2026-12-09_terrain_repaint/（只備份第一次，重跑不會蓋掉原檔備份）。
預覽：build/previews/terrain_repaint_30.png（每張 3×3 平鋪）。
用法（專案根目錄）：python -I docs/art_spec_v7/terrain/repaint_terrain_30.py [--dry-run] [名稱 ...]
"""
from __future__ import annotations

import colorsys
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[3]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures'
BACKUP = ROOT / '.texture_backups/2026-12-09_terrain_repaint'
PREVIEW = ROOT / 'build/previews/terrain_repaint_30.png'
SWAY_OWNED = {'block/ember_teal_tuft'}   # 靜態圖由 paint_grass_sway.py 取用、做成動畫後才寫入
N = 16
YY, XX = np.mgrid[0:N, 0:N]


# ---------------------------------------------------------------- 顏色

def hx(s: str) -> np.ndarray:
    s = s.lstrip('#')
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], float) / 255


def ramp(base: str, steps: int = 6, span: float = 0.30, warm: float = 14, cool: float = 22,
         sat_lo: float = 1.15, sat_hi: float = 0.78) -> list[np.ndarray]:
    """色相偏移色階（暗→亮）。span = 最暗到最亮的 V 差；base 落在中間偏亮一格。
    亮部色相往黃 60° 轉 warm 度、S 乘 sat_hi；暗部往藍紫 250° 轉 cool 度、S 乘 sat_lo。灰系（S<0.12）只做冷暖灰。"""
    h, s, v = colorsys.rgb_to_hsv(*hx(base))
    mid = (steps - 1) * 0.55
    out = []
    for i in range(steps):
        t = (i - mid) / max(mid, steps - 1 - mid)   # -1..1
        k = abs(t)

        def toward(hh, target, deg):
            d = ((target - hh * 360 + 180) % 360) - 180
            return (hh * 360 + max(-deg, min(deg, d))) % 360 / 360

        if s >= 0.12:
            hh = toward(h, 60, warm * k) if t > 0 else toward(h, 250, cool * k)
            ss = s * (1 + (sat_hi - 1) * k) if t > 0 else min(0.9, s * (1 + (sat_lo - 1) * k))
        else:
            hh = toward(h, 50, warm * k) if t > 0 else toward(h, 255, cool * k)
            ss = s * (1 - 0.3 * k) if t > 0 else min(0.2, s + 0.06 * k)
        vv = float(np.clip(v + (i - mid) * span / (steps - 1), 0.05, 0.96))
        out.append(np.array(colorsys.hsv_to_rgb(hh, ss, vv)))
    return out


def to_img(idx: np.ndarray, pal: list[np.ndarray], alpha: np.ndarray | None = None) -> Image.Image:
    arr = np.zeros((N, N, 4), np.uint8)
    p = np.array([np.clip(np.round(c * 255), 0, 255) for c in pal], np.uint8)
    arr[..., :3] = p[np.clip(idx, 0, len(pal) - 1)]
    arr[..., 3] = 255 if alpha is None else alpha
    return Image.fromarray(arr, 'RGBA')


# ---------------------------------------------------------------- 環面無縫場

def norm(f: np.ndarray) -> np.ndarray:
    f = f - f.min()
    return f / max(1e-9, f.max())


def tnoise(rng, kx=4, ky=4, n=None, power=1.1) -> np.ndarray:
    """整數頻率餘弦和（頻譜合成），四邊自動接得上。半平面裡每個 (a, b) 都放一項、振幅高斯亂數，
    方向才會平均；只抽幾項的話會有一兩道低頻斜波特別強，平鋪就是整片斜紋。
    kx、ky 是 x、y 方向最高頻率：kx 小 ky 大 → 水平拉長的紋理。n 不用（保留舊呼叫）。"""
    f = np.zeros((N, N))
    for a in range(-kx, kx + 1):
        for b in range(0, ky + 1):
            if b == 0 and a <= 0:
                continue
            amp = rng.normal() / np.hypot(a, b) ** power
            f += amp * np.cos(2 * np.pi * (a * XX + b * YY) / N + rng.uniform(0, 2 * np.pi))
    return norm(f)


def tdist(px, py, sx=1.0, sy=1.0, wx=None, wy=None):
    X = XX if wx is None else XX + wx
    Y = YY if wy is None else YY + wy
    dx = np.abs(X - px) % N; dx = np.minimum(dx, N - dx)
    dy = np.abs(Y - py) % N; dy = np.minimum(dy, N - dy)
    return np.hypot(dx * sx, dy * sy)


def worley(rng, n: int, sx=1.0, sy=1.0, pts=None, warp=0.0):
    """環面 Worley：回傳 F1、F2、最近點編號。點距太近會重抽，讓岩塊大小平均。
    warp > 0 時先用環面雜訊扭曲座標，岩塊邊界才不會是直線（Voronoi 的直邊在像素裡很像鵝卵石磚）。"""
    if pts is None:
        pts = []
        tries = 0
        dmin = 0.62 * N / np.sqrt(n)
        while len(pts) < n and tries < 4000:
            tries += 1
            p = rng.uniform(0, N, 2)
            ok = True
            for q in pts:
                d = np.abs(p - q); d = np.minimum(d, N - d)
                if np.hypot(d[0] * sx, d[1] * sy) < dmin:
                    ok = False
                    break
            if ok:
                pts.append(p)
    wx = wy = None
    if warp:
        wx = warp * (tnoise(rng, 2, 2) - 0.5) * 2
        wy = warp * (tnoise(rng, 2, 2) - 0.5) * 2
    ds = np.stack([tdist(p[0], p[1], sx, sy, wx, wy) for p in pts])
    order = np.argsort(ds, axis=0)
    srt = np.take_along_axis(ds, order, 0)
    return srt[0], srt[1], order[0], pts


def blur(h: np.ndarray, r: int = 1) -> np.ndarray:
    out = np.zeros_like(h)
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            out += np.roll(np.roll(h, dy, 0), dx, 1)
    return out / (2 * r + 1) ** 2


def lit(h: np.ndarray, k: float) -> np.ndarray:
    """左上光源：坡面朝左上（往右下升高）就亮。梯度取自模糊過的 h（中央差分、環面），
    只讓大形體受光；細碎顆粒不打光，否則高頻顆粒會被放大成整片斜紋。"""
    b = blur(h)
    gx = (np.roll(b, -1, 1) - np.roll(b, 1, 1)) / 2
    gy = (np.roll(b, -1, 0) - np.roll(b, 1, 0)) / 2
    return h + k * (gx + gy)


def quant(f: np.ndarray, shares) -> np.ndarray:
    """依佔比分位數量化：shares 由暗到亮，加總 1。"""
    cuts = np.quantile(f, np.cumsum(shares)[:-1])
    return np.searchsorted(cuts, f, side='right')


def neighbors(idx: np.ndarray):
    return [np.roll(idx, 1, 0), np.roll(idx, -1, 0), np.roll(idx, 1, 1), np.roll(idx, -1, 1)]


def deorphan(idx: np.ndarray, mask: np.ndarray | None = None, passes: int = 3) -> np.ndarray:
    """四鄰都和自己不同色的單點 → 改成四鄰裡最接近自己的色階（環面）。"""
    idx = idx.copy()
    for _ in range(passes):
        nb = np.stack(neighbors(idx))
        same = (nb == idx).any(0)
        bad = ~same if mask is None else (~same & mask)
        if not bad.any():
            break
        d = np.abs(nb - idx[None])
        pick = np.take_along_axis(nb, np.argmin(d, 0)[None], 0)[0]
        idx[bad] = pick[bad]
    return idx


def cushion(idx: np.ndarray, crack: int = 0) -> np.ndarray:
    """最深縫（crack 階）旁邊若直接是亮階（≥ crack+3），把亮的那格降到 crack+2：裂縫和亮面之間留一階緩衝。"""
    idx = idx.copy()
    is_crack = idx == crack
    near = np.zeros_like(is_crack)
    for nb in neighbors(is_crack.astype(int)):
        near |= nb.astype(bool)
    hit = near & (idx >= crack + 3)
    idx[hit] = crack + 2
    return idx


def share_h(idx: np.ndarray, rng, p: float = 0.25) -> np.ndarray:
    """橫向共色：一部分像素改成左鄰的顏色（只在相差 1 階時），讓簇呈短橫條（原版石頭、泥土的手繪感）。"""
    out = idx.copy()
    left = np.roll(idx, 1, 1)
    m = (np.abs(left - idx) == 1) & (rng.random(idx.shape) < p)
    out[m] = left[m]
    return out


def stats(idx: np.ndarray, mask=None) -> str:
    v = idx[mask] if mask is not None else idx.ravel()
    c = np.bincount(v.ravel())
    return f'max share {c.max() / v.size:.0%}'


# ---------------------------------------------------------------- 自然方塊

def rock_blobs(seed: int, base: str, cells: int = 7, span=0.30, crack_frac=0.55, k_lit=2.4,
               rings=False, sy=1.0, steps=6, shares=None, warm=14, cool=22, warp=1.6):
    """calcite 式圓鈍岩塊：每塊是圓頂（1 − 2·F1/(F1+F2)，中央圓、邊緣才貼 Voronoi 邊），座標先扭曲；
    打光後依佔比量化。交界只有一部分畫成最深縫，網格半封閉。rings=True 加洋蔥皮剝落環（球狀風化）。"""
    rng = np.random.default_rng(seed)
    f1, f2, cid, _ = worley(rng, cells, 1.0, sy, warp=warp)
    dome = np.clip(1 - 2 * f1 / np.maximum(f1 + f2, 1e-6), 0, 1) ** 0.75
    tilt = rng.uniform(-0.18, 0.18, cells)[cid]   # 每塊岩石高低不同
    grain = tnoise(rng, 6, 6)
    h = dome + tilt
    v = lit(h, k_lit) + 0.18 * grain
    if rings:
        r = f1 / np.maximum(f1 + f2, 1e-6)
        band = np.abs(r - 0.27) < 0.04
        v = np.where(band, v - 0.22, v)
    shares = shares or [0.08, 0.18, 0.26, 0.24, 0.16, 0.08][:steps]
    shares = np.array(shares) / sum(shares)
    idx = quant(v, shares)
    edge = f2 - f1
    crack = (edge < 0.9) & (tnoise(rng, 2, 2) < crack_frac)
    idx = np.where(crack, 0, np.maximum(idx, 1))
    idx = cushion(idx, 0)
    idx = deorphan(idx)
    pal = ramp(base, steps, span, warm, cool)
    return idx, pal


def soft_rock(seed, base):
    idx, pal = rock_blobs(seed, base, cells=7, span=0.30)
    return to_img(idx, pal)


def boulder(seed, base):
    idx, pal = rock_blobs(seed, base, cells=4, span=0.34, rings=True, k_lit=3.0, crack_frac=0.7)
    return to_img(idx, pal)


def ash_rock(seed, base='#453D4A'):
    """熔結凝灰岩：水平壓扁的深色火焰石鏡片 + 淺色岩屑小團，底是細碎的暗灰紫。深色分流 1：亮部近無彩、暗部冷紫。"""
    rng = np.random.default_rng(seed)
    h = tnoise(rng, 2, 6, 16)                 # 水平拉長
    v = lit(h, 1.6) + 0.25 * tnoise(rng, 7, 7, 16)
    idx = quant(v, [0.12, 0.26, 0.30, 0.22, 0.10]) + 1   # 1..5
    # 火焰石：幾條 4~6 px 長、1 px 高的深色鏡片
    for _ in range(4):
        x0, y0, L = int(rng.integers(0, N)), int(rng.integers(0, N)), int(rng.integers(4, 7))
        for i in range(L):                      # 鏡片：中段 2 px 高、兩端 1 px，中心最暗
            idx[y0 % N, (x0 + i) % N] = 0 if 0 < i < L - 1 else 1
            if 0 < i < L - 1:
                idx[(y0 - 1) % N, (x0 + i) % N] = 1
    # 淺色岩屑：2×2 少缺角的小團，左上最亮
    for _ in range(4):
        x0, y0 = int(rng.integers(0, N)), int(rng.integers(0, N))
        for dx, dy, lv in [(0, 0, 6), (1, 0, 5), (1, 1, 4)]:
            idx[(y0 + dy) % N, (x0 + dx) % N] = lv
    idx = deorphan(idx)
    pal = ramp(base, 7, 0.27, 6, 28)
    return to_img(idx, pal)


SOIL_PAL = [np.round(c * 255).astype(np.uint8) for c in ramp('#80604C', 5, 0.26, 12, 18)]


def step_darker(c, pal):
    """把顏色換成色盤裡比它暗一階的顏色（找最接近的那階再 −1），不產生色盤外的新顏色。"""
    d = [np.abs(np.array(p, int) - np.array(c, int)).sum() for p in pal]
    i = int(np.argmin(d))
    return pal[max(0, i - 1)] if d[i] < 30 else c


def soil(seed, base='#80604C'):
    """壤土：dirt 式 2~4 px 小團粒，少數灰褐石子（下方 1 px 陰影）。"""
    rng = np.random.default_rng(seed)
    h = 0.6 * tnoise(rng, 7, 7, 22, 0.8) + 0.4 * tnoise(rng, 3, 3, 8)
    h = 0.3 * tnoise(rng, 3, 3) + 0.7 * tnoise(rng, 8, 8, power=0.6)
    v = lit(h, 0.6)
    idx = quant(v, [0.12, 0.22, 0.30, 0.24, 0.12])
    idx = share_h(idx, rng, 0.3)
    idx = deorphan(idx)
    pal = ramp(base, 5, 0.26, 12, 18)
    img = to_img(idx, pal)
    a = np.array(img)
    stone = ramp('#8A7E74', 3, 0.16)
    st = [np.clip(np.round(c * 255), 0, 255).astype(np.uint8) for c in stone]
    for _ in range(4):
        x0, y0 = int(rng.integers(0, N)), int(rng.integers(0, N))
        a[y0, x0, :3] = st[2]; a[y0, (x0 + 1) % N, :3] = st[1]
        a[(y0 + 1) % N, x0, :3] = np.round(np.array(pal[0]) * 255)
    return Image.fromarray(a, 'RGBA')


def sand(seed, base='#D0BD9C'):
    rng = np.random.default_rng(seed)
    h = 0.8 * tnoise(rng, 8, 8, power=0.5) + 0.2 * tnoise(rng, 2, 2)
    v = lit(h, 0.15)
    idx = quant(v, [0.10, 0.24, 0.34, 0.22, 0.10])
    idx = share_h(idx, rng, 0.35)
    idx = deorphan(idx)
    return to_img(idx, ramp(base, 5, 0.15, 10, 14))


def sandstone(seed, base='#D1C199'):
    """原版 sandstone 拓撲：y=0..2 壓實頂蓋層（亮、橫向砂粒），y=3 層縫，y=4..15 圓潤碎屑岩塊網格。"""
    rng = np.random.default_rng(seed)
    pal = ramp(base, 6, 0.24, 12, 18)
    # 碎屑塊
    f1, f2, cid, _ = worley(rng, 7, 1.0, 1.25)
    edge = f2 - f1
    h = np.clip(edge / 2.6, 0, 1) ** 0.6 + 0.2 * tnoise(rng, 6, 6, 14)
    v = lit(h, 2.0)
    idx = quant(v, [0.0001, 0.16, 0.30, 0.30, 0.16, 0.08])
    idx = np.where(edge < 0.8, 1, idx)
    # 頂蓋層
    cap = tnoise(rng, 6, 1, 12)
    for y in range(0, 3):
        idx[y] = np.where(cap[y] > 0.62, 5, np.where(cap[y] > 0.3, 4, 3))
    idx[3] = np.where(tnoise(rng, 5, 1, 8)[3] > 0.82, 2, 1)
    idx[2] = np.where(idx[2] == 5, 4, idx[2])          # 頂蓋層下緣壓暗一階
    idx = deorphan(idx)
    return to_img(idx, pal)


def sandstone_top(seed, base='#D1C199'):
    rng = np.random.default_rng(seed)
    h = 0.55 * tnoise(rng, 3, 3, 10) + 0.45 * tnoise(rng, 7, 7, 20, 0.8)
    v = lit(h, 0.4)
    idx = quant(v, [0.08, 0.22, 0.36, 0.24, 0.10]) + 1
    idx = share_h(idx, rng, 0.3)
    idx = deorphan(idx)
    return to_img(idx, ramp(base, 6, 0.24, 12, 18))


def sandstone_bottom(seed, base='#D1C199'):
    rng = np.random.default_rng(seed)
    f1, f2, cid, _ = worley(rng, 10, 1.0, 1.15)
    edge = f2 - f1
    h = np.clip(edge / 2.4, 0, 1) ** 0.7 + 0.25 * tnoise(rng, 6, 6, 14)
    v = lit(h, 0.9)
    idx = quant(v, [0.0001, 0.18, 0.34, 0.32, 0.16])
    idx = np.where(edge < 0.75, 1, idx)
    idx = deorphan(idx)
    return to_img(idx, ramp(base, 6, 0.24, 12, 18))


CLAY = {
    # 一條 8 階主色階（hue_ramp：亮往黃、暗往紅紫），每一層取其中連續 3 階當自己的色窗（由上到下），厚度加總 16。
    # 層和層的色相差由色階本身的偏移產生（淺層偏奶油黃、深層偏鏽紅），整張只有 8 色。
    'orange': dict(base='#B66F45', layers=[(4, 4), (5, 3), (2, 5), (3, 4)]),
    'red': dict(base='#9A483A', layers=[(4, 4), (5, 3), (2, 5), (3, 4)]),
    'yellow': dict(base='#C59E54', layers=[(4, 4), (5, 3), (2, 5), (3, 4)]),
}


def clay_side(seed, kind):
    """丹霞層理：4 條寬帶，每帶一個色窗，層界隨 x 微波（環面週期，兩個諧波 ±1 px）。帶內以色窗中階為主，
    夾 2~5 px 長的淡橫條（亮一階或暗一階）；兩條層界畫 1 px 層縫（主色階最暗階）。"""
    rng = np.random.default_rng(seed)
    spec = CLAY[kind]
    master = ramp(spec['base'], 8, 0.42, 16, 22)
    ph1, ph2 = rng.uniform(0, 6.3, 2)
    wave = np.round(0.85 * np.sin(2 * np.pi * XX[0] / N + ph1)
                    + 0.55 * np.sin(2 * np.pi * 3 * XX[0] / N + ph2)).astype(int)
    bounds = np.cumsum([0] + [t for _, t in spec['layers']])
    lv = np.full((N, N), 0)
    for _ in range(14):                      # 橫條：色窗內 +1／−1
        x0, y0, L = int(rng.integers(0, N)), int(rng.integers(0, N)), int(rng.integers(2, 6))
        v = 1 if rng.random() < 0.5 else -1
        for i in range(L):
            lv[y0, (x0 + i) % N] = v
    idx = np.zeros((N, N), int)
    seam_layers = {0, 2}
    for x in range(N):
        for y in range(N):
            yy = (y - wave[x]) % N
            li = int(np.searchsorted(bounds, yy, side='right') - 1)
            c = spec['layers'][li][0] + lv[y, x]
            if yy == bounds[li] and li in seam_layers:
                c = 0                          # 層縫：這層頂（上一層的底下）
            elif yy == bounds[li] + 1 and li in seam_layers:
                c = min(c, spec['layers'][li][0] - 1)   # 層縫下 1 px 緩衝
            idx[y, x] = c
    idx = deorphan(idx)
    return to_img(idx, master)


def _deorphan_rgb(arr):
    key = arr[..., 0].astype(int) * 65536 + arr[..., 1].astype(int) * 256 + arr[..., 2]
    for _ in range(2):
        nbk = np.stack(neighbors(key))
        lone = ~(nbk == key).any(0)
        ys, xs = np.nonzero(lone)
        for y, x in zip(ys, xs):
            # 換成左鄰或右鄰（橫向延伸）
            src = ((y, (x - 1) % N), (y, (x + 1) % N))[(x + y) % 2]
            arr[y, x] = arr[src]
            key[y, x] = key[src]
    return arr


def clay_top(seed, kind):
    """頂面：terracotta 式近平陶土，3~4 個微差色的圓團（ΔV ≈ 0.04），不畫層理。"""
    rng = np.random.default_rng(seed)
    base = CLAY[kind]['base']
    h = 0.6 * tnoise(rng, 3, 3, 10) + 0.4 * tnoise(rng, 6, 6, 16)
    v = lit(h, 0.4)
    idx = quant(v, [0.08, 0.30, 0.38, 0.18, 0.06])
    idx = share_h(idx, rng, 0.3)
    idx = deorphan(idx)
    return to_img(idx, ramp(base, 5, 0.13, 8, 12))


def shrub(seed, base='#93313A'):
    """紅葉石楠葉叢（oak_leaves 式）：先鋪深紅陰影底（0~1 階），再一片片蓋上橢圓葉（約 3×2／2×3），
    每片葉以自己的中心算明暗：左上亮、右下暗；少數新葉整片亮一階（石楠新芽是亮紅）。"""
    rng = np.random.default_rng(seed)
    idx = quant(tnoise(rng, 5, 5), [0.55, 0.45])          # 0..1 陰影底
    for i in range(22):
        cx, cy = rng.uniform(0, N, 2)
        horiz = rng.random() < 0.5
        sx, sy = (0.62, 1.0) if horiz else (1.0, 0.62)
        d = tdist(cx, cy, sx, sy)
        leaf = d <= 1.45
        dx = (XX + 0.5 - cx + N / 2) % N - N / 2
        dy = (YY + 0.5 - cy + N / 2) % N - N / 2
        t = -(dx + dy)                                   # 左上 > 0
        young = rng.random() < 0.2
        lv = np.where(t > 0.8, 4, np.where(t > -0.6, 3, 2)) + (1 if young else 0)
        idx = np.where(leaf, lv, idx)
    idx = deorphan(idx)
    return to_img(idx, ramp(base, 6, 0.42, 9, 26, 1.05, 0.85))


# 短草叢的 5 片葉片：(寬段左欄 x, 寬段最高列, 窄段 [(x, y), ...] 由下往上；最後一格是尖)
TUFT_BLADES = [
    (1, 9, [(1, 8), (1, 7), (1, 6)]),                      # 左：矮，直
    (4, 7, [(4, 6), (4, 5), (4, 4), (3, 3)]),              # 往左彎
    (7, 5, [(7, 4), (7, 3), (8, 2), (8, 1)]),              # 中：最高，尖端微往右
    (10, 8, [(11, 7), (11, 6), (12, 5), (12, 4)]),         # 往右彎，比左邊那片矮一點
    (13, 10, [(14, 9), (14, 8), (14, 7)]),                 # 右：矮，貼外側
]


def teal_tuft(seed, base='#42998C'):
    """短草叢（交叉植物，short_grass 式）：5 片各自分開的葉片，手排位置。
    第一版（「每根草都黏在一起，讓他一根一根」）改成 1 px 寬，使用者再回：「現在的草有點太細了」。
    這一版：每片下面 6~11 列是 2 px 寬（左欄受光亮一階、右欄暗），上面 3~4 列收成 1 px 尖；
    葉片之間至少隔 1 px（斜角相接也不行），中間最高、兩側矮，內側兩片往外彎；最底下 2~3 列連成一片根部。
    尖端不能被風吹動畫（paint_grass_sway.py）推出 0..15：最高處往右最多 2 px、往左 1 px，越低移得越少。
    seed 不用（保留參數，和其他函式一樣）。"""
    pal = ramp(base, 6, 0.40, 14, 18)
    idx = np.full((N, N), -1)
    owner = np.full((N, N), -1)
    for j, (bx, top, thin) in enumerate(TUFT_BLADES):
        wide_rows = list(range(N - 1, top - 1, -1))
        hgt = len(wide_rows) + len(thin)
        cells = []
        for k, y in enumerate(wide_rows):
            t = k / max(1, hgt - 1)
            dark = 0 if k == 0 else 1 if t < 0.3 else 2 if t < 0.6 else 3
            cells += [(bx, y, dark + 1), (bx + 1, y, dark)]
        for i, (x, y) in enumerate(thin):
            cells.append((x, y, 5 if i == len(thin) - 1 else 4))
        for x, y, lv in cells:
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    yy, xx = y + dy, x + dx
                    if 0 <= yy < N and 0 <= xx < N and owner[yy, xx] not in (-1, j):
                        raise ValueError(f'tuft blade {j} touches blade {owner[yy, xx]} at {(x, y)}')
            idx[y, x], owner[y, x] = lv, j
    # 根部連成一片（使用者：「底部再加一點這種連著的，但材質要換色」，參考 rainbow_short_grass 底下 3 列）：
    # 葉片之間的空隙由下往上填 2~3 列，頂緣高低不齊；顏色比葉片暗，兩種暗色交錯，葉片本身的顏色不動。
    base_h = [2, 3, 2, 2, 3, 3, 2, 3, 2, 2, 3, 2, 3, 3, 2, 1]
    for x in range(N):
        for k in range(base_h[x]):
            y = N - 1 - k
            if idx[y, x] < 0:
                idx[y, x] = (0 if (x + k) % 2 == 0 else 1) if k == 0 else (1 if (x + k) % 3 else 2)
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    return to_img(np.maximum(idx, 0), pal, alpha)


def ruby_top(seed, base='#BD5254'):
    rng = np.random.default_rng(seed)
    h = 0.6 * tnoise(rng, 7, 7, 22, 0.8) + 0.4 * tnoise(rng, 3, 3, 8)
    v = lit(h, 0.6)
    idx = quant(v, [0.10, 0.20, 0.30, 0.26, 0.14])
    idx = deorphan(idx)
    return to_img(idx, ramp(base, 5, 0.28, 16, 20, 1.05, 0.85))


def ruby_side(seed, soil_img: Image.Image, base='#BD5254'):
    """側面：新的 sr2_soil 上方垂下紅草邊（原版 grass_block_side_overlay：y=0..1 滿、往下 0~3 px 的垂鬚），垂鬚下 1 px 土色壓暗。"""
    rng = np.random.default_rng(seed)
    a = np.array(soil_img).copy()
    pal = ramp(base, 5, 0.28, 16, 20, 1.05, 0.85)
    P = [np.round(c * 255).astype(np.uint8) for c in pal]
    drip = [2, 3, 2, 4, 3, 2, 2, 5, 3, 2, 3, 4, 2, 3, 2, 4]
    off = int(rng.integers(0, N))
    drip = drip[off:] + drip[:off]
    top = tnoise(rng, 6, 2, 12)
    for x in range(N):
        d = drip[x]
        for y in range(d):
            lv = (4 if top[0, x] > 0.6 else 3) if y == 0 else (3 if top[1, x] > 0.55 else 2) if y == 1                 else 2 if y < d - 1 else 1
            a[y, x, :3] = P[lv]
        # 垂鬚下方 1 px 土色壓暗
        a[d, x, :3] = step_darker(a[d, x, :3], SOIL_PAL)
    return Image.fromarray(a, 'RGBA')


def snow(seed, base='#A4DAE1'):
    """雪：大而淡的風吹面（低頻），3~4 個近色，左上邊緣少數亮點（2 px 一組）。"""
    rng = np.random.default_rng(seed)
    h = 0.75 * tnoise(rng, 2, 2, 8) + 0.25 * tnoise(rng, 6, 6, 14)
    v = lit(h, 1.8)
    idx = quant(v, [0.10, 0.26, 0.36, 0.20, 0.08])
    idx = share_h(idx, rng, 0.3)
    idx = deorphan(idx)
    return to_img(idx, ramp(base, 5, 0.17, 10, 12, 1.15, 0.7))


def glacier_ice(seed, base='#6DA4B7'):
    """冰川冰：packed_ice 式的短斜向（\\ 方向）亮紋，不規則長度 2~5、不規則間距；幾處深色氣泡團。"""
    rng = np.random.default_rng(seed)
    h = 0.6 * tnoise(rng, 2, 2, 8) + 0.4 * tnoise(rng, 5, 5, 14)
    idx = quant(lit(h, 0.3), [0.12, 0.55, 0.33]) + 1           # 1..3，亮紋 4..5 才跳得出來
    for _ in range(8):
        x0, y0, L = int(rng.integers(0, N)), int(rng.integers(0, N)), int(rng.integers(2, 6))
        for i in range(L):
            x, y = (x0 + i) % N, (y0 + i) % N
            # 斜紋畫成錯開的 2 px 橫段（packed_ice 的做法），單 px 斜線會被當孤點清掉
            idx[y, x] = 5 if 0 < i < L - 1 else 4
            idx[y, (x + 1) % N] = 5 if 0 < i < L - 1 else 4
    for _ in range(2):
        x0, y0 = int(rng.integers(0, N)), int(rng.integers(0, N))
        idx[y0, x0] = 0; idx[y0, (x0 + 1) % N] = 0; idx[(y0 + 1) % N, (x0 + 1) % N] = 1
    idx = deorphan(idx, idx < 4)
    return to_img(idx, ramp(base, 6, 0.34, 10, 16, 1.1, 0.7))


# ---------------------------------------------------------------- 加工件（磨光石＋發光嵌件）

POLISH = '#BCB3C5'   # 磨光的淡色軟岩


def polished(seed, base=POLISH, frame=(0, 0, 15, 15)):
    """polished_* 式：細砂粒（窄跨度）＋ 1 px 斜面框（左上亮、右下暗）。frame=框的 x0,y0,x1,y1。"""
    rng = np.random.default_rng(seed)
    pal = ramp(base, 6, 0.30, 12, 20)
    h = 0.6 * tnoise(rng, 3, 3, 10) + 0.4 * tnoise(rng, 7, 7, 18)
    idx = quant(lit(h, 0.8), [0.20, 0.45, 0.35]) + 2      # 2..4
    idx = share_h(idx, rng, 0.3)
    idx = deorphan(idx)
    x0, y0, x1, y1 = frame
    idx[y0, x0:x1 + 1] = 5; idx[y0:y1 + 1, x0] = 5
    idx[y1, x0:x1 + 1] = 1; idx[y0:y1 + 1, x1] = 1
    idx[y0, x1] = 3; idx[y1, x0] = 3
    return idx, pal


def glow_ramp(c: str):
    return ramp(c, 5, 0.42, 18, 20, 1.1, 0.55)


def compose(idx, pal, layers):
    """layers: [(mask, glow_idx_array, glow_pal)]，回傳 RGBA。"""
    img = np.array(to_img(idx, pal))
    for m, gi, gp in layers:
        g = np.array(to_img(gi, gp))
        img[m] = g[m]
    return Image.fromarray(img, 'RGBA')


def disc(cx, cy, r):
    return np.hypot(XX + 0.5 - cx, YY + 0.5 - cy) <= r


def guide_beacon_top(seed):
    """信標頂面（模型 UV 1..15）：磨光框，中央內凹槽裡一顆青綠八角水晶（左上刻面亮、右下暗、中心最亮）。"""
    idx, pal = polished(seed, frame=(1, 1, 14, 14))
    # 內凹槽：3 px 斜面（陰影在左上內緣、亮在右下內緣，凹進去所以反過來）
    well = disc(8, 8, 5.2)
    rim = well & ~disc(8, 8, 4.2)
    idx[rim & ((XX + YY) < 16)] = 1
    idx[rim & ((XX + YY) >= 16)] = 5
    gem = disc(8, 8, 4.2) & ~((np.abs(XX + 0.5 - 8) + np.abs(YY + 0.5 - 8)) > 5.4)
    t = (XX + 0.5 - 8) + (YY + 0.5 - 8)
    gi = np.where(t < -2.5, 3, np.where(t < 0.5, 2, np.where(t < 3, 1, 0)))
    core = disc(8, 8, 1.6)
    gi = np.where(core, 4, gi)
    gi[(YY == 5) & (XX == 6)] = 4
    return compose(idx, pal, [(gem, gi, glow_ramp('#3FC3B2'))])


def guide_beacon_side(seed):
    """信標側面（模型 UV 列 6..15、行 1..14）：上緣斜面亮帶、中段一條青綠發光嵌條（上下各 1 px 暗槽）、下緣基座暗一階。"""
    idx, pal = polished(seed, frame=(1, 6, 14, 15))
    idx[7, 2:14] = 4
    idx[9, 2:14] = 1; idx[12, 2:14] = 4
    idx[14, 2:14] = np.minimum(idx[14, 2:14], 2)
    strip = (YY >= 10) & (YY <= 11) & (XX >= 2) & (XX <= 13)
    gi = np.where(YY == 10, 3, 1)
    gi = np.where(strip & ((XX == 5) | (XX == 10)), 4, gi)      # 兩顆亮點（水晶露頭）
    # 上方 0..5 列模型用不到，填同材質讓 mipmap 不滲色
    top = polished(seed + 1)[0]
    idx[:6] = top[:6]
    return compose(idx, pal, [(strip, gi, glow_ramp('#3FC3B2'))])


def home_portal_top(seed):
    """歸鄉傳送門頂面：磨光框＋內凹圓槽，槽裡紫色傳送面（同心漩渦：兩條螺旋亮紋，中心最亮）。"""
    idx, pal = polished(seed)
    well = disc(8, 8, 6.4)
    rim = well & ~disc(8, 8, 5.4)
    idx[rim & ((XX + YY) < 16)] = 1
    idx[rim & ((XX + YY) >= 16)] = 5
    face = disc(8, 8, 5.4)
    r = np.hypot(XX + 0.5 - 8, YY + 0.5 - 8)
    ang = np.arctan2(YY + 0.5 - 8, XX + 0.5 - 8)
    sw = np.cos(2 * ang + r * 1.25)
    gi = np.where(sw > 0.55, 3, np.where(sw > -0.2, 2, 1))
    gi = np.where(r > 4.6, np.minimum(gi, 1), gi)
    gi = np.where(r < 1.6, 4, gi)
    gi = deorphan(gi, face)
    return compose(idx, pal, [(face, gi, glow_ramp('#9A6FE0'))])


def home_portal_side(seed):
    """側面：上下兩層磨光石，中間（y=6..9）一條紫色發光帶，帶中央一個菱形符文，帶上下各 1 px 暗槽。"""
    idx, pal = polished(seed)
    idx[7, 1:15] = 1; idx[10, 1:15] = 4
    band = (YY >= 8) & (YY <= 9) & (XX >= 1) & (XX <= 14)
    rune = (np.abs(XX + 0.5 - 8) + np.abs(YY + 0.5 - 8.5)) <= 2.6
    rune &= (YY >= 6) & (YY <= 11)
    gi = np.where(YY == 8, 2, 1)
    gi = np.where(rune, np.where((np.abs(XX + 0.5 - 8) + np.abs(YY + 0.5 - 8.5)) <= 1.2, 4, 3), gi)
    idx[rune & ~band] = 1
    m = band | rune
    return compose(idx, pal, [(m, gi, glow_ramp('#9A6FE0'))])


def sea_fog_lamp_top(seed):
    """海霧燈頂面：磨光框＋中央圓形淡藍透鏡（左上高光、右下暗），透鏡外一圈暗槽。"""
    idx, pal = polished(seed)
    rim = disc(8, 8, 4.6) & ~disc(8, 8, 3.6)
    idx[rim] = 1
    lens = disc(8, 8, 3.6)
    t = (XX + 0.5 - 8) + (YY + 0.5 - 8)
    gi = np.where(t < -2, 4, np.where(t < 1, 3, np.where(t < 3, 2, 1)))
    gi[6, 6] = 4
    # 框內四角四個鉚釘
    for cx, cy in [(3, 3), (12, 3), (3, 12), (12, 12)]:
        idx[cy, cx] = 5; idx[cy + 1, cx + 1] = 1; idx[cy, cx + 1] = 3; idx[cy + 1, cx] = 3
    return compose(idx, pal, [(lens, gi, glow_ramp('#8FD0EE'))])


def sea_fog_lamp_side(seed):
    """側面：燈籠。上下 3 px 磨光石框，中間 y=4..11 是霧面玻璃燈窗（中央最亮、往邊緣暗），兩根直櫺把窗分成三格。"""
    idx, pal = polished(seed)
    win = (YY >= 4) & (YY <= 11) & (XX >= 2) & (XX <= 13)
    idx[3, 1:15] = 1; idx[12, 1:15] = 5
    idx[4:12, 1] = 1; idx[4:12, 14] = 5
    r = np.hypot((XX + 0.5 - 8) / 1.4, YY + 0.5 - 7.6)
    gi = np.where(r < 1.6, 4, np.where(r < 3.2, 3, np.where(r < 4.6, 2, 1)))
    mull = win & ((XX == 5) | (XX == 10))
    idx[mull] = 2
    idx[(YY == 4) & mull] = 1
    glass = win & ~mull
    return compose(idx, pal, [(glass, gi, glow_ramp('#8FD0EE'))])


def geyser_top(seed, rock_img: Image.Image):
    """Gordo 間歇泉頂面：外圈沿用 sr2_soft_rock（側面同一張），中央一個隆起的噴口：外緣左上亮、右下暗，
    口內深紫黑，內壁一圈青綠礦物沉積。"""
    a = np.array(rock_img).copy()
    pal = ramp('#9E91AA', 6, 0.30, 14, 22)
    P = [np.round(c * 255).astype(np.uint8) for c in pal]
    G = [np.round(c * 255).astype(np.uint8) for c in ramp('#38B3A6', 4, 0.36, 14, 18)]
    r = np.hypot(XX + 0.5 - 8, YY + 0.5 - 8)
    t = (XX + 0.5 - 8) + (YY + 0.5 - 8)
    cone = (r <= 5.8) & (r > 3.9)
    for y, x in zip(*np.nonzero(cone)):
        a[y, x, :3] = P[5] if t[y, x] < -3 else P[4] if t[y, x] < 0 else P[3] if t[y, x] < 3 else P[2]
    ring = (r <= 3.9) & (r > 2.9)
    for y, x in zip(*np.nonzero(ring)):
        a[y, x, :3] = G[1] if t[y, x] < 0 else G[3] if t[y, x] > 2 else G[2]   # 內壁：右下那側朝光
    hole = r <= 2.9
    for y, x in zip(*np.nonzero(hole)):
        a[y, x, :3] = (np.array([0.16, 0.13, 0.22]) * 255).astype(np.uint8) if t[y, x] > -1.5 else \
            (np.array([0.24, 0.20, 0.31]) * 255).astype(np.uint8)
    # 外緣下 1 px 陰影
    sh = (r > 5.8) & (r <= 6.7) & (t > 2)
    for y, x in zip(*np.nonzero(sh)):
        a[y, x, :3] = step_darker(a[y, x, :3], P)
    return Image.fromarray(a, 'RGBA')


# ---------------------------------------------------------------- 手繪像素圖（字元圖）

def sprite(rows: list[str], cmap: dict[str, str]) -> Image.Image:
    a = np.zeros((N, N, 4), np.uint8)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in cmap:
                a[y, x, :3] = hx(cmap[ch]) * 255
                a[y, x, 3] = 255
    return Image.fromarray(a, 'RGBA')


STEM = {'g': '#2E6E4A', 'G': '#3F8A57', 'l': '#5BA866', 'L': '#7CC27A', 'd': '#22513C'}

MOONDEW_BUD = [
    '................',
    '.......B........',
    '......bBA.......',
    '......bAAa......',
    '.....bAAPaa.....',
    '.....bAPPaa.....',
    '.....bPPpaa.....',
    '......bPpa......',
    '.......gG.......',
    '.......gG..LL...',
    '.......gG.lL....',
    '..LL...gGl......',
    '...lL..gG.......',
    '....ll.gG.......',
    '.......dg.......',
    '......d.g.......',
]
MOONDEW_BUD_C = dict(STEM, B='#E6DDF2', A='#A8A0DE', P='#7F76C8', p='#5B52A8', a='#6A62B8', b='#433C8C')

MOONDEW_OPEN = [
    '................',
    '..W..........W..',
    '..Ww...W....wW..',
    '...wW..W...Ww...',
    '...pwW.w..Wwp...',
    '....pwWCcWwp....',
    '....ppwCCwpp....',
    '.....ppwwpp.....',
    '......pPPp......',
    '.......gG..LL...',
    '.......gG.lL....',
    '..LL...gGl......',
    '...lL..gG.......',
    '....ll.gG.......',
    '.......dg.......',
    '......d.g.......',
]
MOONDEW_OPEN_C = dict(STEM, W='#F2F1FA', w='#B9C6EC', p='#6E7FCC', P='#4A4FA6', C='#C8F7EE', c='#78D9E4')

MOONDEW_SPENT = [
    '................',
    '................',
    '.......w........',
    '...w...W....w...',
    '...ww..w...ww...',
    '....pw.w..wp....',
    '....pwwCwwp.....',
    '.....ppcpp......',
    '......pPp.......',
    '.....p.gG.p.....',
    '.......gG..LL...',
    '..LL...gG.lL....',
    '...lL..gGl......',
    '....ll.gG.......',
    '.......dg.......',
    '......d.g.......',
]
MOONDEW_SPENT_C = dict(STEM, W='#CCCBD6', w='#A0A3BE', p='#6E6E94', P='#4E4C72', C='#8794A6', c='#5F6680')

JETPACK = [
    '................',
    '......oooo......',
    '.....oSsSSo.....',
    '.....oSsSso.....',
    '....oHhOOOro....',
    '....oHOOOOro....',
    '....ohOOOrro....',
    '....ohOOOrRo....',
    '....oOOOrrRo....',
    '....oOOrrRRo....',
    '.....oOrrRo.....',
    '.....osSSso.....',
    '......oSso......',
    '.....oCccCo.....',
    '......cCCc......',
    '.......cc.......',
]
JETPACK_C = {'o': '#3E2526', 'S': '#8C93A4', 's': '#C4CAD6', 'H': '#FFD39A', 'h': '#F4A964', 'O': '#D7763A',
             'r': '#B0532C', 'R': '#843A26', 'C': '#BFF6F2', 'c': '#6FD9D3'}


# ---------------------------------------------------------------- 清單

def build() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    out['block/sr2_soft_rock'] = soft_rock(11, '#9E91AA')
    out['block/sr2_soft_rock_light'] = soft_rock(12, '#BCB3C5')
    out['block/sr2_soft_rock_dark'] = soft_rock(13, '#7A6D8A')
    out['block/ember_boulder_rock'] = boulder(21, '#9B7D9F')
    out['block/ember_boulder_rock_dark'] = boulder(22, '#735E7E')
    out['block/ember_ash_rock'] = ash_rock(31)
    out['block/sr2_soil'] = soil(41)
    out['block/sr2_sand'] = sand(51)
    out['block/sr2_sandstone'] = sandstone(61)
    out['block/sr2_sandstone_top'] = sandstone_top(62)
    out['block/sr2_sandstone_bottom'] = sandstone_bottom(63)
    for i, k in enumerate(('orange', 'red', 'yellow')):
        out[f'block/ember_clay_{k}'] = clay_side(71 + i, k)
        out[f'block/ember_clay_{k}_top'] = clay_top(81 + i, k)
    out['block/ember_red_shrub'] = shrub(91)
    out['block/ember_teal_tuft'] = teal_tuft(103)
    out['block/ruby_grass_block_top'] = ruby_top(111)
    out['block/ruby_grass_block_side'] = ruby_side(112, out['block/sr2_soil'])
    out['block/sr2_snow'] = snow(121)
    out['block/sr2_glacier_ice'] = glacier_ice(131)
    out['block/gordo_geyser_top'] = geyser_top(141, out['block/sr2_soft_rock'])
    out['block/guide_beacon_top'] = guide_beacon_top(151)
    out['block/guide_beacon_side'] = guide_beacon_side(152)
    out['block/home_portal_top'] = home_portal_top(161)
    out['block/home_portal_side'] = home_portal_side(162)
    out['block/sea_fog_lamp_top'] = sea_fog_lamp_top(171)
    out['block/sea_fog_lamp_side'] = sea_fog_lamp_side(172)
    out['block/moondew_flower'] = sprite(MOONDEW_BUD, MOONDEW_BUD_C)
    out['block/moondew_flower_open'] = sprite(MOONDEW_OPEN, MOONDEW_OPEN_C)
    out['block/moondew_flower_spent'] = sprite(MOONDEW_SPENT, MOONDEW_SPENT_C)
    out['item/jetpack_booster'] = sprite(JETPACK, JETPACK_C)
    return out


def preview(imgs: dict[str, Image.Image], path: Path, tile=3, scale=5, cols=7):
    from PIL import ImageFont
    cell = N * tile * scale
    names = list(imgs)
    rows = (len(names) + cols - 1) // cols
    sheet = Image.new('RGBA', (cols * (cell + 8), rows * (cell + 18)), (34, 34, 40, 255))
    d = ImageDraw.Draw(sheet)
    for i, n in enumerate(names):
        im = imgs[n]
        t = Image.new('RGBA', (N * tile, N * tile), (60, 60, 70, 255))
        for ty in range(tile):
            for tx in range(tile):
                t.alpha_composite(im, (tx * N, ty * N))
        x, y = (i % cols) * (cell + 8), (i // cols) * (cell + 18)
        sheet.alpha_composite(t.resize((cell, cell), Image.NEAREST), (x, y + 14))
        d.text((x, y), n.split('/')[-1], fill=(230, 230, 230, 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)


def main():
    dry = '--dry-run' in sys.argv
    only = [a for a in sys.argv[1:] if not a.startswith('--')]
    imgs = build()
    if only:
        imgs = {k: v for k, v in imgs.items() if any(o in k for o in only)}
    preview(imgs, PREVIEW)
    print('preview', PREVIEW)
    if dry:
        return
    for name, im in imgs.items():
        if name in SWAY_OWNED:
            print('skip', name, '→ paint_grass_sway.py 會把它做成風吹動畫')
            continue
        dst = TEX / f'{name}.png'
        if dst.exists():
            bk = BACKUP / f'{name}.png'
            if not bk.exists():
                bk.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(dst, bk)
        im.save(dst)
        print('wrote', dst.relative_to(ROOT))


if __name__ == '__main__':
    main()
