#!/usr/bin/env python3
"""彩虹原野方塊重畫（2026-12-09）：照 rf_block_references.md 的 SR2 原始貼圖與原版結構重畫，降低雜點。

材質設定卡（Step 0），顏色都從 sr2_resource 的原始貼圖取主色，再依 Minecraft 打光拉開明度、加色相偏移：
- sr2_soft_rock／_light：灰紫麵包狀巨岩（SR2 envRockWall01／02）。啞光軟岩，**水平層理**：3~4 條波浪層界，
  層界上方 1 px 受光亮邊、下方 1 px 暗縫，層內是 3~6 px 的橫向色段（左右共色）。現實參照：風化的層狀凝灰岩、
  被雨水磨圓的砂頁岩露頭。原版基準：tuff（密度）、calcite（柔和亮面）。
- sr2_soft_rock_dark：巨岩深處（SR2 envRocky08、envQuarGround01）。偏藍紫的多邊形岩板加細裂縫，板的左上緣亮、
  右下緣暗。現實參照：板狀節理的玄武岩。原版基準：smooth_basalt、tuff。熔岩谷也借這張（Mat.TUFF）。
- sr2_soil：各島共用的土（彩虹原野草方塊底下、熔岩谷的 ruby 草方塊與 Mat.DIRT 也用）。改成 SR2 花園／原野土（envSoil01、
  envDirt01、dptDirtRocks；花園土實機 ~#a8704c）：曬乾的暖橘褐黏土，大片柔和色塊、兩道時有時無的乾裂隆起（上緣亮、線上暗），
  土面上散著 2~3 顆分散的灰褐小石子（左上亮、右下暗、右下方 1 px 土影）。現實參照：曬乾的花園壤土混碎礫。原版基準：coarse_dirt（土裡的小石）、dirt（密度）。
- sr2_sand：海岸沙（SR2 envSand01B）。色相不變（熔岩谷、其他島也用），稍往灰粉，跨度收窄；細小的橫向沙紋簇。原版基準：sand。
- sr2_sandstone 頂／側／底：同一組沙色。頂面柔和；側面上 3 列壓實頂蓋、下面兩道波浪岩層（SR2 strat_banding）；
  底面滿版粗顆粒、不加亮點。原版基準：sandstone 三面。
- rf_coral_rock／_light：海岸粉紅珊瑚柱（SR2 envCoralTiling01）。多孔鈣質珊瑚石，珊瑚紅粉底上大小不一的**圓孔**：
  孔內左上背光、右下受光，孔的右下緣 1 px 亮唇。現實參照：腦珊瑚死後的多孔骨骼、海蝕石灰岩。原版基準：tube_coral_block（孔洞）。
- rainbow_grass_top：灰階（遊戲依位置染色）。SR2 envFieldsGrass01 是柔和重疊的草葉筆觸：小葉片形狀、左上亮、右下暗，
  低對比、平均亮度不變（染色才鮮豔）。原版基準：grass_block_top。
- rainbow_grass_side_overlay：側面草皮＝草頂翻過邊緣（第 r 列＝草頂第 15−r 列），草頂四邊共用同一條邊線，所以四個側面的第一列
  都和草頂邊緣一模一樣；草皮下緣深度沿用舊圖，最下一格暗一階（壓在土上）。
- rainbow_short_grass／rainbow_tall_grass（改 grass_static/ 再跑 paint_grass_sway.py）：SR2 objFieldsGrass01 是寬葉、
  圓葉尖、羽毛或扇形彎曲的草片。用葉脈曲線＋寬度輪廓畫成 5~7 片寬葉，前片蓋後片、後片暗一階。原版基準：short_grass、tall_grass。
- rf_cypress_leaves：柏樹（SR2 objFieldsTree01 樹冠是青藍綠）。細密重疊的鱗片葉瓣，每片左上亮、下緣暗邊，下面的瓣蓋住
  上面的瓣（像魚鱗），透空約 5%。現實參照：義大利絲柏的鱗葉。原版基準：azalea_leaves（密、透空少）。
- rf_bonsai_leaves：盆景巨樹粉紅樹冠。大葉瓣（SR2 原野樹冠的瓣形）＋粉色，瓣與瓣之間約 16% 透空，3 朵奶油白小花。原版基準：cherry_leaves。
- rf_glow_vine／_top：SR2 objdecoFieldsFlowers03：紫褐藤、成簇紫紅葉、琥珀色發光球。_top 上 6 列是盆景樹冠的葉瓣，往下收成藤。
  原版基準：cave_vines_lit。
- gordo_geyser_top：SR2 objRockGeyser：一整塊圓形石板，外緣暗邊、5 道放射裂縫、中央青色噴口。四角是軟岩。
- rf_cypress_log／rf_bonsai_log：柏樹暖棕長直纖維夾橘色細條（SR2 objFieldsTree01 樹皮，原版 spruce_log）；
  盆景樹灰褐、紋理略斜像扭轉（SR2 objTreeBark03，原版 cherry_log），頂面是年輪。
- cuberry_log／pogofruit_log（果樹細樹幹，模型只用 x 5~10）：Cuberry 金棕扭轉木紋（SR2 objCuberryTree01，原版 jungle_log）；
  Pogofruit 淺褐平順木紋（SR2 objPogoTree01，原版 oak_log）。頂面年輪畫在中央 6×6。

共通規則：16×16、環面無縫、2~6 px 像素簇、單點孤兒像素清掉、左右相鄰的近色常常共用（短橫段）。
寫入前備份到 .texture_backups/2026-12-09_rf_repaint/。預覽：build/previews/rf_repaint.png。
用法（worktree 根目錄）：python -I docs/art_spec_v7/terrain/paint_rf_repaint.py [--dry]
"""
from __future__ import annotations

import math
import random
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

OUT = Path('src/main/resources/assets/mcslime/textures/block')
STATIC = Path('docs/art_spec_v7/terrain/grass_static')
BACKUP = Path('.texture_backups/2026-12-09_rf_repaint')
PREVIEW = Path('build/previews/rf_repaint.png')
DRY = '--dry' in sys.argv
N = 16


def hx(h: str):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def hs(ramp, cold_to: float, warm=13.0, cold=20.0):
    """Hue-shift a dark->light ramp (skill step 2.2): lights turn toward yellow (60 deg) with a little less
    saturation, darks turn toward `cold_to` (blue / purple / deep red-purple) with a little more."""
    import colorsys
    out = []
    n = len(ramp)
    for i, c in enumerate(ramp):
        r, g, b = [v / 255 for v in hx(c)]
        h, l, sat = colorsys.rgb_to_hls(r, g, b)
        h *= 360
        t = i / (n - 1)
        def toward(target, amount):
            d = (target - h + 540) % 360 - 180
            return h + max(-amount, min(amount, d))
        if t > 0.5:
            k = (t - 0.5) * 2
            h = toward(60, warm * k); sat *= 1 - 0.12 * k
        elif t < 0.5:
            k = (0.5 - t) * 2
            h = toward(cold_to, cold * k); sat = min(0.9, sat * (1 + 0.10 * k))
        r, g, b = colorsys.hls_to_rgb((h % 360) / 360, l, sat)
        out.append('#%02x%02x%02x' % (round(r * 255), round(g * 255), round(b * 255)))
    return out


def render(idx: np.ndarray, ramp, alpha: np.ndarray | None = None) -> Image.Image:
    cols = [hx(c) if isinstance(c, str) else c for c in ramp]
    h, w = idx.shape
    a = np.zeros((h, w, 4), np.uint8)
    for y in range(h):
        for x in range(w):
            if alpha is not None and not alpha[y, x]:
                continue
            a[y, x, :3] = cols[int(idx[y, x])]
            a[y, x, 3] = 255
    return Image.fromarray(a, 'RGBA')


def deorphan(idx: np.ndarray, mask: np.ndarray | None = None, wrap=True, keep=()) -> np.ndarray:
    """A pixel unlike all 4 neighbours takes the most common neighbour value (no lone speckles)."""
    h, w = idx.shape
    out = idx.copy()
    for y in range(h):
        for x in range(w):
            if mask is not None and not mask[y, x]:
                continue
            if idx[y, x] in keep:
                continue
            nb = []
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                xx, yy = x + dx, y + dy
                if wrap:
                    xx %= w; yy %= h
                elif not (0 <= xx < w and 0 <= yy < h):
                    continue
                if mask is not None and not mask[yy, xx]:
                    continue
                nb.append(int(idx[yy, xx]))
            if len(nb) >= 3 and idx[y, x] not in nb:
                out[y, x] = max(set(nb), key=nb.count)
    return out


def hshare(idx: np.ndarray, rng: random.Random, p=0.45, mask=None, keep=(), max_run=4) -> np.ndarray:
    """Left/right neighbours one step apart sometimes take the same value (short horizontal runs, at most max_run)."""
    out = idx.copy()
    h, w = idx.shape
    for y in range(h):
        for x in range(w):
            x2 = (x + 1) % w
            if mask is not None and not (mask[y, x] and mask[y, x2]):
                continue
            if out[y, x] in keep or out[y, x2] in keep:
                continue
            if abs(int(out[y, x]) - int(out[y, x2])) == 1 and rng.random() < p:
                run = 1
                while run <= max_run and out[y, (x - run) % w] == out[y, x]:
                    run += 1
                if run < max_run:
                    out[y, x2] = out[y, x]
    return out


def wrapd(a: float, b: float, n=None) -> float:
    n = n or N
    d = (a - b) % n
    return d - n if d > n / 2 else d


def edge_roll(im: Image.Image) -> Image.Image:
    """Shift a torus-painted texture so no strong feature sits on the tile edge (the edge must not be the strongest
    line in the picture, or the block grid shows). Shifting a seamless texture changes nothing else."""
    a = np.array(im.convert('RGBA'))
    best = None
    for dy in range(a.shape[0]):
        for dx in range(a.shape[1]):
            r = np.roll(a, (dy, dx), (0, 1))
            L = r[..., :3].astype(float) @ [.2126, .7152, .0722]
            sh = np.abs(L[:, -1] - L[:, 0]).mean() / (np.percentile(np.abs(np.diff(L, axis=1)).mean(axis=0), 90) + 1e-6)
            sv = np.abs(L[-1, :] - L[0, :]).mean() / (np.percentile(np.abs(np.diff(L, axis=0)).mean(axis=1), 90) + 1e-6)
            sc = max(sh, sv) + 0.001 * (abs(dx) + abs(dy))
            if best is None or sc < best[0]:
                best = (sc, r)
    return Image.fromarray(best[1], 'RGBA')


# ---------------------------------------------------------------- rocks
ROCK = hs(['#6b6589', '#7d7799', '#8d88a9', '#9893b4', '#a39ebe', '#b2accb'], 225, warm=20.0, cold=28.0)          # SR2 envRockWall01 #a3a1bd
ROCK_LIGHT = hs(['#8e89aa', '#9f9aba', '#aea9c7', '#b8b3cf', '#c3bed8', '#cfc9e1'], 225, warm=20.0, cold=28.0)    # envRockWall02 #acaac5
ROCK_DARK = hs(['#3f4165', '#4b4e72', '#55597d', '#5e6287', '#686c91', '#777ba0'], 225, warm=20.0, cold=28.0)     # envRocky08 / envQuarGround01


def strata(seed: int, bounds=(1, 5, 10, 13), amp=1.2, extra_runs=0) -> np.ndarray:
    rng = random.Random(seed)
    idx = np.zeros((N, N), int)
    ph = [rng.uniform(0, 6.28) for _ in bounds]
    k2 = [rng.choice((1, 2)) for _ in bounds]
    lines = [[(b + round(amp * math.sin(2 * math.pi * k * x / N + p))) % N for x in range(N)]
             for b, p, k in zip(bounds, ph, k2)]
    band_tone = [3, 2, 3, 2, 3]
    for x in range(N):
        for y in range(N):
            # which band: count boundaries above (cyclic)
            band = sum(1 for ln in lines if ln[x] <= y) % len(lines)
            idx[y, x] = band_tone[band % len(band_tone)]
    # in-band horizontal runs one step lighter / darker
    for _ in range(8 + extra_runs):
        y = rng.randrange(N); x0 = rng.randrange(N); ln = rng.randint(3, 6); d = rng.choice((1, -1, 1))
        for i in range(ln):
            x = (x0 + i) % N
            idx[y, x] = max(1, min(4, idx[y, x] + d))
    # boundaries: dark seam on the line, lit row just below it (top of the next layer), shadow just above
    for ln in lines:
        for x in range(N):
            y = ln[x]
            if rng.random() < 0.75:
                idx[y, x] = 1 if rng.random() < 0.85 else 0
                if rng.random() < 0.5:
                    idx[(y + 1) % N, x] = 4
    # two short vertical cracks with a lit left lip
    for _ in range(1):
        x = rng.randrange(N); y = rng.randrange(N)
        for i in range(2):
            idx[(y + i) % N, x] = 0
            idx[(y + i) % N, (x - 1) % N] = max(idx[(y + i) % N, (x - 1) % N], 4)
    idx = hshare(idx, rng, 0.4, keep=(0,))
    return deorphan(idx, keep=(0,))


def plates(seed: int) -> np.ndarray:
    rng = random.Random(seed)
    pts = [(rng.uniform(0, N), rng.uniform(0, N)) for _ in range(6)]
    tone = [rng.choice((2, 3, 3, 4)) for _ in pts]
    lab = np.zeros((N, N), int)
    for y in range(N):
        for x in range(N):
            d = [math.hypot(wrapd(x + .5, px) * 1.0, wrapd(y + .5, py) * 1.35) for px, py in pts]
            lab[y, x] = int(np.argmin(d))
    idx = np.zeros((N, N), int)
    for y in range(N):
        for x in range(N):
            l = lab[y, x]
            idx[y, x] = tone[l]
            r, d_ = lab[y, (x + 1) % N], lab[(y + 1) % N, x]
            lft, up = lab[y, (x - 1) % N], lab[(y - 1) % N, x]
            if r != l or d_ != l:
                idx[y, x] = 1 if rng.random() < 0.8 else 0   # crack on the plate's right / bottom edge
            elif lft != l or up != l:
                idx[y, x] = 4                      # lit top-left rim
            elif lab[(y + 1) % N, (x + 1) % N] != l:
                idx[y, x] = 1
    idx = hshare(idx, rng, 0.3, keep=(0, 5))
    return deorphan(idx, keep=(0,))


# ---------------------------------------------------------------- soil / sand / sandstone (palettes of the current art)
# SR2 garden / field soil (envSoil01, envDirt01, dptDirtRocks; in-game garden plots ~#a8704c): warm clay-tan,
# hue-shifted lights toward yellow, shadows toward red-purple; grey-tan pebbles lie on it.
SOIL = ['#5f3a30', '#7b4a37', '#8f5a40', '#a06a49', '#ae7a53', '#bf8e64']
PEBBLE = ['#6c625f', '#8c8079', '#a99d90', '#c6baa8']      # indices 6..9 in the soil render


def soil(seed=14) -> Image.Image:
    """Sun-dried clay loam: broad soft patches, two soft dried ridges (lit lip above a shadow line), a few pebbles."""
    rng = random.Random(seed)
    idx = np.full((N, N), 3, int)
    # broad soft patches one step lighter / darker (6-10 px), periodic sines so the tile wraps
    ph = [rng.uniform(0, 6.28) for _ in range(4)]
    for y in range(N):
        for x in range(N):
            f = (math.sin(2 * math.pi * x / N + ph[0]) * math.cos(2 * math.pi * y / N + ph[1])
                 + .6 * math.sin(2 * math.pi * (x + 2 * y) / N + ph[2]))
            if f > .75:
                idx[y, x] = 4
            elif f < -.8:
                idx[y, x] = 2
    for d, count in ((1, 10), (-1, 10)):                        # fine grain
        for _ in range(count):
            x0, y0, ln = rng.randrange(N), rng.randrange(N), rng.randint(2, 3)
            for i in range(ln):
                idx[y0, (x0 + i) % N] = max(2, min(4, idx[y0, (x0 + i) % N] + d))
    # dried ridges: a wavy line that fades in and out, shadow on the line, lit lip just above it
    for b, k, amp in ((rng.uniform(3, 6), 1, 1.4), (rng.uniform(10, 13), 2, 1.0)):
        p0, p1 = rng.uniform(0, 6.28), rng.uniform(0, 6.28)
        for x in range(N):
            if math.sin(2 * math.pi * x / N + p1) < -.35:
                continue
            y = int(b + amp * math.sin(2 * math.pi * k * x / N + p0)) % N
            idx[y, x] = 1 if rng.random() < .8 else 0
            idx[(y - 1) % N, x] = 5 if rng.random() < .6 else 4
            if idx[(y + 1) % N, x] == 3 and rng.random() < .5:
                idx[(y + 1) % N, x] = 2
    # pebbles: lit top-left, dark bottom-right, a soil shadow under the right side
    shapes = [[(0, 0), (1, 0), (0, 1), (1, 1)], [(0, 0), (1, 0), (2, 0), (0, 1), (1, 1), (2, 1)], [(0, 0), (1, 0)],
              [(1, 0), (0, 1), (1, 1), (2, 1)]]
    placed = []
    want = rng.choice((2, 3))
    while len(placed) < want:
        x0, y0 = rng.randrange(N), rng.randrange(N)
        if any(math.hypot(wrapd(x0, a), wrapd(y0, b)) < 7.5 for a, b in placed):
            continue
        placed.append((x0, y0))
        sh = shapes[len(placed) % len(shapes)] if len(placed) > 1 else shapes[1]
        w = max(dx for dx, _ in sh); h = max(dy for _, dy in sh)
        for dx, dy in sh:
            t = 9 if (dx, dy) == min(sh) else 6 if (dx == w and dy == h) else 7 if dy == h else 8
            idx[(y0 + dy) % N, (x0 + dx) % N] = t
        yy, xx = (y0 + h + 1) % N, (x0 + w) % N          # one px of shadow under the right end
        if idx[yy, xx] < 6:
            idx[yy, xx] = 2
    stones = (6, 7, 8, 9)
    idx = hshare(idx, rng, 0.5, keep=stones + (0,))
    idx = deorphan(idx, keep=stones + (0,))
    return render(idx, SOIL + PEBBLE)


def blobs(seed: int, base: int, spots, size=(2, 5), rows=(1, 2)) -> np.ndarray:
    rng = random.Random(seed)
    idx = np.full((N, N), base, int)
    for tone, count in spots:
        for _ in range(count):
            x0 = rng.randrange(N); y0 = rng.randrange(N); w = rng.randint(*size); h = rng.randint(*rows)
            for dy in range(h):
                off = rng.choice((0, 0, 1)) if dy else 0
                for dx in range(w - (1 if dy and w > 2 else 0)):
                    idx[(y0 + dy) % N, (x0 + dx + off) % N] = tone
    return idx


SAND = hs(['#a8927a', '#bba58c', '#c9b49b', '#d3c0a7', '#ddcbb3', '#e7d8c2'], 15, warm=12.0, cold=10.0)   # current hue, a touch greyer-pink (envSand01B)


def sand(seed=31) -> Image.Image:
    idx = blobs(seed, 3, [(2, 14), (4, 13), (1, 4), (5, 3)], size=(2, 4))
    # each dark grain sits under a lit one (ripple)
    return render(deorphan(idx), SAND)


def sandstone_top(seed=32) -> Image.Image:
    idx = blobs(seed, 3, [(2, 13), (4, 13), (5, 3), (1, 2)], size=(2, 4))
    return render(deorphan(idx), SAND)


def sandstone_side(seed=33) -> Image.Image:
    rng = random.Random(seed)
    idx = blobs(seed + 1, 3, [(2, 8), (4, 8)], size=(3, 6), rows=(1, 1))
    for x in range(N):                        # compacted cap: rows 0-2 light, seam at 3
        idx[0, x] = 5 if rng.random() < .6 else 4
        idx[1, x] = 4; idx[2, x] = 4 if rng.random() < .7 else 3
        idx[3, x] = 1 if rng.random() < .85 else 2
    for b, ph in ((8, 0.7), (12, 3.4)):       # two wavy strata lines
        for x in range(N):
            y = b + round(0.9 * math.sin(2 * math.pi * x / N + ph))
            idx[y, x] = 1 if rng.random() < .8 else 2
            idx[y + 1, x] = max(idx[y + 1, x], 4)
    idx = hshare(idx, rng, 0.4)
    return render(deorphan(idx, keep=(1,)), SAND)


def sandstone_bottom() -> Image.Image:
    idx = blobs(35, 2, [(1, 14), (3, 16), (4, 3)], size=(2, 4), rows=(1, 2))
    return render(deorphan(idx), SAND)


# ---------------------------------------------------------------- coral
CORAL = hs(['#7c2c48', '#9f3f58', '#bb5568', '#c96474', '#d77882', '#e79a99'], 320)        # envCoralTiling01 #c26071
CORAL_LIGHT = hs(['#a14a64', '#c36478', '#d47a88', '#de8b96', '#e9a1a7', '#f4c0bc'], 320)


def coral(seed: int, pores) -> np.ndarray:
    rng = random.Random(seed)
    idx = blobs(seed, 3, [(2, 9), (4, 8)], size=(2, 5))
    for cx, cy, r in pores:
        for y in range(N):
            for x in range(N):
                dx, dy = wrapd(x + .5, cx), wrapd(y + .5, cy)
                d = math.hypot(dx, dy)
                if d <= r:
                    idx[y, x] = 0 if (dx + dy) < 0.3 or r < 1.2 else 1       # back wall in shadow, far wall lit
                elif d <= r + 1.0:
                    if dx + dy > 0.6:
                        idx[y, x] = 5                                            # lit lip bottom-right
                    elif dx + dy < -0.6:
                        idx[y, x] = min(idx[y, x], 2)
    idx = hshare(idx, rng, 0.35, keep=(0, 1, 5))
    return deorphan(idx, keep=(0, 5))


PORES = [(3.5, 3.5, 1.5), (10.0, 10.0, 2.1), (13.5, 2.5, 0.9)]   # fewer pores (2026-12-09 feedback: too many holes)


# ---------------------------------------------------------------- tinted grass top (grey)
GRASS_TOP = [170, 188, 204, 218, 231, 243]


def blade_mask(spine, width, sub=8, size=(N, N), wrap=True):
    """Coverage of a tapered blade (spine points, half-width per point) on the pixel grid, 8x8 subsamples."""
    W, H = size
    cov = np.zeros((H, W))
    side = np.zeros((H, W))
    pts = np.array(spine)
    for y in range(H):
        for x in range(W):
            hit = 0; s = 0.0
            for sy in range(sub):
                for sx in range(sub):
                    px, py = x + (sx + .5) / sub, y + (sy + .5) / sub
                    best = None
                    for i in range(len(pts) - 1):
                        ax, ay = pts[i]; bx, by = pts[i + 1]
                        if wrap:
                            px2 = ax + wrapd(px, ax, W); py2 = ay + wrapd(py, ay, H)
                        else:
                            px2, py2 = px, py
                        vx, vy = bx - ax, by - ay
                        t = max(0, min(1, ((px2 - ax) * vx + (py2 - ay) * vy) / (vx * vx + vy * vy + 1e-9)))
                        qx, qy = ax + t * vx - px2, ay + t * vy - py2
                        d = math.hypot(qx, qy)
                        w = width[i] + t * (width[i + 1] - width[i])
                        if d <= w and (best is None or d < best[0]):
                            best = (d, -(vx * qy - vy * qx))
                    if best:
                        hit += 1; s += 1 if best[1] > 0 else -1
            cov[y, x] = hit / sub / sub
            side[y, x] = s
    return cov, side


def grass_top(seed=41) -> Image.Image:
    """SR2 envFieldsGrass01 seen from above (user request 2026-12-09): overlapping round-ended leaves lying every
    way. Each leaf: body one step above the ground, a lit rim along its top edge, one darker step along its
    bottom edge and a 1 px cast shadow on whatever lies just below-right. Grey; the game tints it."""
    rng = random.Random(seed)
    idx = blobs(seed + 1, 2, [(3, 12), (1, 6)], size=(2, 3))
    for _ in range(9):
        x, y = rng.uniform(0, N), rng.uniform(0, N)
        ang = rng.uniform(0, 2 * math.pi)
        ln = rng.uniform(3.4, 4.8)
        sp = [(x, y), (x + ln * math.cos(ang) * .5, y + ln * math.sin(ang) * .5), (x + ln * math.cos(ang), y + ln * math.sin(ang))]
        cov, _ = blade_mask(sp, [1.0, 1.55, 1.15], sub=4)
        leaf = cov > 0.45
        for yy in range(N):
            for xx in range(N):
                if not leaf[yy, xx]:
                    continue
                up = leaf[(yy - 1) % N, xx]
                dn = leaf[(yy + 1) % N, xx]
                idx[yy, xx] = 5 if not up else 3 if not dn else 4
                xr, yr = (xx + 1) % N, (yy + 1) % N
                if not leaf[yr, xr] and idx[yr, xr] >= 2:
                    idx[yr, xr] = 1
    idx = hshare(idx, rng, 0.3)
    return render(deorphan(idx), [(v, v, v) for v in GRASS_TOP])


# The side overlay continues the top: one edge line L is shared by all four top edges (north / east read it
# reversed, as the side faces see it), and the side overlay is the top folded over the edge (side row r = top row
# 15 - r), so the grass runs over every block edge without a break. Depth per column = the old overlay's fringe.
OVERLAY_DEPTH = [11, 11, 11, 9, 14, 12, 12, 12, 10, 10, 13, 14, 10, 10, 11, 11]


def _force_edges(a: np.ndarray, L: np.ndarray) -> np.ndarray:
    a = a.copy()
    L = L.copy()
    L[N - 1] = L[0]
    a[N - 1] = L; a[0] = L[::-1]; a[:, 0] = L; a[:, N - 1] = L[::-1]
    for _ in range(2):                       # heal the ring just inside the forced edge
        cur = a.copy()
        for y in range(1, N - 1):
            for x in range(1, N - 1):
                if not (x in (1, N - 2) or y in (1, N - 2)):
                    continue
                nb = [tuple(cur[y + dy, x + dx]) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
                if tuple(cur[y, x]) not in nb:
                    a[y, x] = max(set(nb), key=nb.count)
    return a


def _edge_score(a: np.ndarray) -> float:
    L = a[..., 0].astype(float)
    sh = np.abs(L[:, -1] - L[:, 0]).mean() / (np.percentile(np.abs(np.diff(L, axis=1)).mean(axis=0), 90) + 1e-6)
    sv = np.abs(L[-1, :] - L[0, :]).mean() / (np.percentile(np.abs(np.diff(L, axis=0)).mean(axis=1), 90) + 1e-6)
    return max(sh, sv)


def sync_grass_edges(top: Image.Image) -> Image.Image:
    """Force one edge line onto all four edges; try every row / column (both ways) as that line, keep the softest seam."""
    a = np.array(top.convert('RGBA'))
    cands = [a[i] for i in range(N)] + [a[:, i] for i in range(N)]
    cands += [c[::-1] for c in cands]
    best = min((_force_edges(a, c) for c in cands), key=_edge_score)
    return Image.fromarray(best, 'RGBA')


def grass_overlay(top: Image.Image) -> Image.Image:
    t = np.array(top.convert('RGBA'))
    out = np.zeros_like(t)
    greys = sorted(GRASS_TOP)
    for x in range(N):
        d = OVERLAY_DEPTH[x]
        for r in range(d):
            out[r, x] = t[N - 1 - r, x]
        v = int(out[d - 1, x, 0])                        # the turf's lower lip sits one step darker over the soil
        k = max(0, min(range(len(greys)), key=lambda i: abs(greys[i] - v)) - 1)
        out[d - 1, x, :3] = greys[k]
    return Image.fromarray(out, 'RGBA')


# ---------------------------------------------------------------- feather grass (grey, cross model)
GRASS_GREY = [112, 136, 158, 180, 200, 218]


def bezier(p0, p1, p2, n=7):
    return [((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0],
             (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1]) for t in [i / (n - 1) for i in range(n)]]


def feather(blades, H: int) -> Image.Image:
    """blades: back to front [(base_x, tip_x, tip_y, bend, max_halfwidth, depth)]."""
    idx = np.zeros((H, N), int)
    alpha = np.zeros((H, N), bool)
    for bx, tx, ty, bend, wmax, depth in blades:
        sp = bezier((bx, H - 0.2), (bx + bend, (H + ty) / 2), (tx, ty))
        n = len(sp)
        wid = [wmax * (0.45 + 0.55 * math.sin(math.pi * min(0.92, 0.25 + 0.75 * i / (n - 1)))) for i in range(n)]
        wid[-1] = wmax * 0.45                                       # rounded, not needle tip
        cov, side = blade_mask(sp, wid, sub=6, size=(N, H), wrap=False)
        for y in range(H):
            for x in range(N):
                if cov[y, x] >= 0.4:
                    if alpha[y, x]:
                        pass
                    t = 1 - y / H
                    base = 3 if side[y, x] > 0 else 2
                    if t > 0.55:
                        base += 1
                    if (H - y) <= 2:
                        base -= 1
                    idx[y, x] = max(0, min(5, base - depth))
                    alpha[y, x] = True
        # occlusion: pixels of earlier blades right next to this blade's edge go one darker
        for y in range(H):
            for x in range(N):
                if alpha[y, x] and cov[y, x] < 0.4:
                    for dx in (-1, 1):
                        xx = x + dx
                        if 0 <= xx < N and cov[y, xx] >= 0.6:
                            idx[y, x] = max(0, idx[y, x] - 1)
                            break
    alpha[:, 0] = False; alpha[:, N - 1] = False
    return render(idx, [(v, v, v) for v in GRASS_GREY], alpha)


def tapered(blades, H: int) -> Image.Image:
    """Tapered blades (user request 2026-12-09, after the "Tapered" grass style): each blade is a wedge, full width at the
    root narrowing to a sharp tip, shaded by height only: dark at the root, brightening smoothly to a pale tip
    (base about 0.75 of the tip), no side shading. Back blades one step darker; a pixel of an earlier blade right beside
    a front blade's edge goes one darker so the blades read apart."""
    idx = np.zeros((H, N), int)
    alpha = np.zeros((H, N), bool)
    for bx, tx, ty, bend, wmax, depth in blades:
        sp = bezier((bx, H - 0.2), (bx + bend, (H + ty) / 2), (tx, ty), n=9)
        n = len(sp)
        wid = [wmax * 1.55 * (1 - i / (n - 1)) ** 0.85 + 0.12 for i in range(n)]   # straight-sided wedge, sharp tip
        cov, side = blade_mask(sp, wid, sub=6, size=(N, H), wrap=False)
        length = (H - ty)
        for y in range(H):
            for x in range(N):
                if cov[y, x] >= 0.42:
                    t = max(0.0, min(1.0, (H - 0.5 - y) / max(1.0, length)))   # 0 root .. 1 tip of this blade
                    v = 1 + t ** 0.8 * 4.2 - depth
                    idx[y, x] = max(0, min(5, int(v + 0.5)))
                    alpha[y, x] = True
        for y in range(H):
            for x in range(N):
                if alpha[y, x] and cov[y, x] < 0.42:
                    for dx in (-1, 1):
                        xx = x + dx
                        if 0 <= xx < N and cov[y, xx] >= 0.6:
                            idx[y, x] = max(0, idx[y, x] - 1)
                            break
    alpha[:, 0] = False; alpha[:, N - 1] = False
    return render(idx, [(v, v, v) for v in GRASS_GREY], alpha)


LEAF_PROFILE = [(0.0, 0.80), (0.28, 1.0), (0.55, 0.96), (0.76, 0.78), (0.90, 0.48), (1.0, 0.34)]


def leaf_width(u: float) -> float:
    for (u0, w0), (u1, w1) in zip(LEAF_PROFILE, LEAF_PROFILE[1:]):
        if u <= u1:
            return w0 + (w1 - w0) * (u - u0) / (u1 - u0)
    return LEAF_PROFILE[-1][1]


def rounded(blades, H: int) -> Image.Image:
    """Round-headed tapered leaves, the same leaf as the GPU grass blades (user request 2026-12-10): widest a little
    above the root, narrowing to a round tip (the width profile follows the blade shader's levels). The look changes
    with length like the GPU blades: short leaves are plump and stand up, long ones are slim and bow over.
    Shaded by height only, dark root (about 0.72 of the tip) brightening to a pale tip; back leaves one step darker,
    and an earlier leaf goes one darker right beside a front leaf's edge so the leaves read apart.
    blades: back to front [(root_x, tip_x, tip_y, ctrl_x, ctrl_y, depth)], a quadratic curve root -> ctrl -> tip."""
    idx = np.zeros((H, N), int)
    alpha = np.zeros((H, N), bool)
    for bx, tx, ty, cx, cy, depth in blades:
        sp = bezier((bx, H - 0.2), (cx, cy), (tx, ty), n=11)
        n = len(sp)
        length = sum(math.dist(sp[i], sp[i + 1]) for i in range(n - 1))
        longness = max(0.0, min(1.0, (length - 6.0) / 18.0))
        wmax = max(0.75, min(1.45, length * (0.15 + (0.045 - 0.15) * longness)))
        wid = [wmax * leaf_width(i / (n - 1)) for i in range(n)]
        cov, side = blade_mask(sp, wid, sub=6, size=(N, H), wrap=False)
        for y in range(H):
            for x in range(N):
                if cov[y, x] >= 0.42:
                    k = min(range(n), key=lambda i: (sp[i][0] - x - .5) ** 2 + (sp[i][1] - y - .5) ** 2)
                    v = 2 + (k / (n - 1)) ** 0.9 * 3.2 - depth           # height along this leaf: dark root, pale tip
                    idx[y, x] = max(0, min(5, int(v + 0.5)))
                    alpha[y, x] = True
        for y in range(H):
            for x in range(N):
                if alpha[y, x] and cov[y, x] < 0.42:                     # earlier leaf right beside or above this one
                    for dx, dy in ((-1, 0), (1, 0), (0, 1)):
                        xx, yy = x + dx, y + dy
                        if 0 <= xx < N and yy < H and cov[yy, xx] >= 0.6:
                            idx[y, x] = max(0, idx[y, x] - 1)
                            break
    alpha[:, 0] = False; alpha[:, N - 1] = False
    return render(idx, [(v, v, v) for v in GRASS_GREY], alpha)


SHORT_BLADES = [  # back to front: (root x, tip x, tip y, curve x, curve y, depth) -- short, plump, upright
    (6.0, 4.0, 3.5, 5.4, 9.0, 1), (10.0, 12.2, 4.0, 10.6, 9.0, 1), (8.0, 8.6, 2.0, 8.0, 8.0, 1),
    (4.6, 1.8, 8.5, 2.8, 12.0, 0), (11.4, 14.0, 8.0, 13.2, 12.0, 0),
    (6.8, 5.6, 5.0, 6.4, 10.0, 0), (9.2, 10.6, 6.0, 9.6, 10.5, 0)]
TALL_BLADES = [  # long, slim; the longest bow over at the top
    (5.4, 2.2, 13.0, 3.6, 19.0, 1), (10.6, 13.8, 12.0, 12.4, 18.0, 1), (8.2, 9.4, 2.4, 8.6, 12.0, 1),
    (7.0, 2.0, 5.0, 5.4, 2.5, 1),
    (4.4, 1.6, 23.0, 2.4, 26.0, 0), (11.8, 14.0, 22.0, 13.4, 26.0, 0), (7.0, 5.0, 15.0, 6.2, 20.0, 0),
    (9.2, 11.6, 14.0, 10.0, 20.0, 0), (8.6, 13.2, 4.0, 10.6, 0.5, 0), (7.8, 7.0, 8.0, 7.6, 16.0, 0)]


# ---------------------------------------------------------------- leaves
CYPRESS = hs(['#123a46', '#1c5560', '#276e72', '#368a82', '#4fa592', '#7cc3a7'], 215)    # objFieldsTree01 teal #28686d
PINK = hs(['#842e6e', '#b0507c', '#d3708e', '#e48ea0', '#f0a9b2', '#f8c8c2'], 300)
CREAM = '#fff0d6'


def lobes(seed: int, centres, rx: float, ry: float, holes=0.0) -> tuple[np.ndarray, np.ndarray]:
    rng = random.Random(seed)
    idx = np.full((N, N), 1, int)
    covered = np.zeros((N, N), bool)
    for cx, cy in sorted(centres, key=lambda c: c[1]):             # lower lobes drawn last (scales)
        for y in range(N):
            for x in range(N):
                dx, dy = wrapd(x + .5, cx), wrapd(y + .5, cy)
                e = (dx / rx) ** 2 + (dy / ry) ** 2
                if e <= 1.0:
                    covered[y, x] = True
                    if e > 0.62 and dy > 0.3:
                        idx[y, x] = 1                              # under-rim in shadow
                    elif dx + dy < -0.9:
                        idx[y, x] = 4                              # lit top-left
                    elif dx + dy < 0.4:
                        idx[y, x] = 3
                    else:
                        idx[y, x] = 2
        cy0 = int(cy + ry) % N
        for x in range(int(cx - rx + 1), int(cx + rx)):
            if rng.random() < 0.5:
                idx[cy0 % N, x % N] = 0                            # crevice under the lobe
    for y in range(N):
        for x in range(N):
            if idx[y, x] == 4 and rng.random() < 0.25:
                idx[y, x] = 5
    alpha = covered.copy()
    if holes:
        cand = [(y, x) for y in range(N) for x in range(N) if idx[y, x] <= 1]
        rng.shuffle(cand)
        for y, x in cand[:int(holes * N * N)]:
            alpha[y, x] = False
    idx = hshare(idx, rng, 0.35, mask=alpha)
    return deorphan(idx, mask=alpha), alpha


def cypress_leaves() -> Image.Image:
    cs = [((c * 4 + (2 if r % 2 else 0) + .5) % N, r * 4 + 1.5) for r in range(4) for c in range(4)]
    rng = random.Random(51)
    cs = [(x + rng.uniform(-1.2, 1.2), y + rng.uniform(-.9, .9)) for x, y in cs]
    idx, alpha = lobes(52, cs, 2.5, 2.3, holes=0.012)
    return render(idx, CYPRESS, alpha)


def bonsai_leaves() -> Image.Image:
    rng = random.Random(61)
    cs = [(1.5, 2.5), (7.5, 1.0), (12.5, 3.5), (4.0, 7.5), (10.0, 8.0), (15.0, 9.5), (1.0, 13.0), (6.5, 13.5), (12.0, 14.0)]
    cs = [(x + rng.uniform(-.5, .5), y + rng.uniform(-.5, .5)) for x, y in cs]
    idx, alpha = lobes(62, cs, 3.0, 2.6)
    # gaps between lobes: ~16% see-through
    cand = [(y, x) for y in range(N) for x in range(N) if not alpha[y, x] or idx[y, x] == 0]
    for y in range(N):
        for x in range(N):
            if not alpha[y, x]:
                alpha[y, x] = rng.random() < 0.78
                idx[y, x] = 0
    im = render(idx, PINK, alpha)
    for x, y in ((3, 4), (11, 10), (7, 15)):
        im.putpixel((x, y), hx(CREAM) + (255,))
        im.putpixel(((x + 1) % N, y), hx(PINK[5]) + (255,))
    return im


# ---------------------------------------------------------------- glow vine
VINE = hs(['#3d2738', '#563447', '#6e4560', '#8a5876'], 290)          # objdecoFieldsFlowers03 #5f4551 / #6e4161
VLEAF = hs(['#6a3a66', '#8c4f84', '#ad6aa0', '#c98bb8'], 280)
BULB = ['#b8662c', '#e59a3e', '#fbcf74', '#fff2c4']


def vine(top=False) -> Image.Image:
    im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    px = im.load()
    xa = [6, 6, 6, 7, 7, 7, 7, 6, 6, 6, 5, 5, 5, 6, 6, 6]
    xb = [10, 10, 10, 10, 9, 9, 9, 9, 10, 10, 10, 11, 11, 11, 10, 10]
    y0 = 6 if top else 0
    for xs in (xa, xb):
        for y in range(y0, N):
            x = xs[y]
            px[x, y] = hx(VINE[2]) + (255,)
            if xs[(y + 1) % N] != x:
                px[xs[(y + 1) % N], y] = hx(VINE[1]) + (255,)
    # leaf clusters (2-3 px) on alternating sides, lit top-left
    for (x, y, s) in ((4, 3, -1), (8, 6, 1), (3, 10, -1), (12, 2, 1), (11, 9, 1), (8, 13, -1)):
        if y < y0 + 1:
            continue
        for dx, dy, t in ((0, 0, 2), (s, 0, 1), (0, 1, 1), (s, -1, 3)):
            xx, yy = x + dx, y + dy
            if 0 <= xx < N and 0 <= yy < N:
                px[xx, yy] = hx(VLEAF[t]) + (255,)
    # amber glow bulbs (2x2, brightest pixel top-left)
    for x, y in ((5, 6), (11, 12), (6, 15 - 1), (10, 4)):
        if y < y0:
            continue
        for dx, dy, t in ((0, 0, 3), (1, 0, 2), (0, 1, 2), (1, 1, 1)):
            if 0 <= x + dx < N and 0 <= y + dy < N:
                px[x + dx, y + dy] = hx(BULB[t]) + (255,)
    if top:
        canopy = bonsai_leaves()
        for y in range(7):
            for x in range(N):
                ragged = (5 + (x * 7 % 3)) if x not in (6, 7, 10, 11) else 6
                if y <= ragged and canopy.getpixel((x, y))[3]:
                    px[x, y] = canopy.getpixel((x, y))
    return im


# ---------------------------------------------------------------- geyser top
def geyser_top(rock: Image.Image) -> Image.Image:
    im = rock.copy()
    px = im.load()
    rc = ROCK
    for y in range(N):
        for x in range(N):
            dx, dy = x + .5 - 8, y + .5 - 8
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            if r > 7.6:
                continue
            if r > 6.7:
                t = 0 if dx + dy > -3 else 1                        # outer edge
            elif r > 5.9:
                t = 5 if dx + dy < -1 else 4                        # lit bevel top-left
            elif r > 3.0:
                t = 4 if (dx + dy) < 2 else 3
                for k in range(5):                                   # 5 radial cracks
                    ca = -1.9 + k * 2 * math.pi / 5
                    if abs(math.atan2(math.sin(a - ca), math.cos(a - ca))) < 0.16:
                        t = 0
                    elif 0.16 <= math.atan2(math.sin(a - ca), math.cos(a - ca)) < 0.32:
                        t = 4
            elif r > 2.2:
                t = 0
            else:
                t = -1
            if t >= 0:
                px[x, y] = hx(rc[t]) + (255,)
            else:
                px[x, y] = hx('#1b4652' if dx + dy < 0 else '#2f8b8f') + (255,)
    px[7, 7] = hx('#5fd3c9') + (255,)
    return im


# ---------------------------------------------------------------- trunks
def bark(seed: int, ramp, accent=None, slant=0.0, cols=range(N), twist=0.0) -> Image.Image:
    rng = random.Random(seed)
    idx = np.full((N, N), 2, int)
    strips = []
    x = 0
    while x < N:
        w = rng.choice((1, 2, 2, 3))
        strips.append((x, w, rng.choice((2, 3, 3, 4))))
        x += w
    for x0, w, tone in strips:
        y = 0
        while y < N:
            seg = rng.randint(3, 7)
            t = max(1, min(4, tone + rng.choice((0, 0, -1, 1))))
            for yy in range(y, min(N, y + seg)):
                for dx in range(w):
                    sx = round(slant * yy + twist * math.sin(2 * math.pi * yy / N))
                    idx[yy, (x0 + dx + sx) % N] = t
            y += seg
    # dark grooves between some strips, broken now and then
    for x0, w, _ in strips[::2]:
        for yy in range(N):
            if rng.random() < 0.85:
                sx = round(slant * yy + twist * math.sin(2 * math.pi * yy / N))
                idx[yy, (x0 + sx) % N] = 0
                xr = (x0 + 1 + sx) % N
                if idx[yy, xr] >= 3:
                    idx[yy, xr] = 4
    img = render(deorphan(idx, keep=(0,)), ramp)
    if accent:
        for _ in range(3):
            x = rng.choice(list(cols)); y = rng.randrange(N)
            for i in range(3):
                img.putpixel((x, (y + i) % N), hx(accent) + (255,))
    return img


def fiber_bark(seed: int, ramp, period=N, groove_every=(3, 4), twist=0.0, accent=None, lenticels=0) -> Image.Image:
    """Vanilla-style log side (oak / spruce / jungle / cherry_log): every column is a run of 1 px wide vertical
    dashes 2-6 px long in tones 1-4, so neighbouring columns break at different heights (fibres); every 3-4 columns
    a fissure column runs mostly tone 0-1 with a lit dash on its left lip. `period` < 16 builds a strip that repeats
    every `period` columns (the fruit trunks show only x 5..10 on all four faces, so that window must wrap on
    itself). twist = sideways wobble (periodic, so the log still stacks); accent = inner-bark colour showing in a few
    fissures; lenticels = number of short light horizontal dashes (cherry-like)."""
    rng = random.Random(seed)
    strip = np.zeros((N, period), int)
    grooves, x = [], rng.randrange(groove_every[1])
    while x < period:
        grooves.append(x)
        x += rng.randint(*groove_every)
    if period < N and grooves and (period - grooves[-1]) + grooves[0] < groove_every[0]:
        grooves.pop()
    for x in range(period):
        y = rng.randrange(N)
        filled = 0
        while filled < N:
            ln = rng.randint(2, 6)
            if x in grooves:
                t = rng.choice((0, 0, 1, 1, 2))
            else:
                t = rng.choice((1, 2, 2, 3, 3, 3, 4))
            for i in range(ln):
                strip[(y + i) % N, x] = t
            y += ln; filled += ln
    for g in grooves:                                    # lit lip left of each fissure, broken
        xl = (g - 1) % period
        for y in range(N):
            if rng.random() < 0.55 and strip[y, xl] >= 2:
                strip[y, xl] = 4
    for y in range(N):                                   # rare brightest flecks on the lip
        for x in range(period):
            if strip[y, x] == 4 and rng.random() < 0.18:
                strip[y, x] = 5 if len(ramp) > 5 else 4
    if period < N:                                       # the trunk corner (col 10 meets col 5) must not land on a fissure
        best = min(range(period), key=lambda r: np.abs(np.roll(strip, r, 1)[:, -1] - np.roll(strip, r, 1)[:, 0]).mean())
        strip = np.roll(strip, best, 1)
    idx = np.zeros((N, N), int)
    for y in range(N):
        sx = round(twist * math.sin(2 * math.pi * y / N))
        for x in range(N):
            idx[y, x] = strip[y, (x - 5 - sx) % period] if period < N else strip[y, (x - sx) % N]
    for _ in range(lenticels):                           # cherry-like light horizontal pores
        y, x0 = rng.randrange(N), rng.randrange(N)
        for i in range(2):
            idx[y, (x0 + i) % N] = 3
    idx = deorphan(idx, keep=(0,))
    img = render(idx, ramp)
    if accent:
        for g in grooves[: max(1, len(grooves) // 2)]:
            y0 = rng.randrange(N)
            for i in range(rng.randint(2, 4)):
                xx = (g + 5) % N if period < N else g
                img.putpixel((xx, (y0 + i) % N), hx(accent) + (255,))
    return img


def rings(bark_ramp, wood, centre=7.5, radius=7.5, border=True) -> Image.Image:
    im = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            r = max(abs(x + .5 - (centre + .5)), abs(y + .5 - (centre + .5))) * .6 + math.hypot(x - centre, y - centre) * .4
            if border and (x in (0, N - 1) or y in (0, N - 1)):
                c = bark_ramp[2 if ((x if y in (0, N - 1) else y) // 3) % 2 else 3]
            elif r > radius - 1.2:
                c = bark_ramp[1]
            else:
                ring = int(r * 1.15) % 3
                c = wood[0] if ring == 0 else wood[1] if ring == 1 else wood[2]
                if r < 0.9:
                    c = wood[2]
            im.putpixel((x, y), hx(c) + (255,))
    return im


VANILLA_JAR = Path(__file__).resolve().parents[3] / '../../../build/moddev/artifacts/minecraft-patched-26.3.0.118.jar'


def vanilla(name: str) -> Image.Image:
    """A vanilla block texture from the patched client jar (main checkout's build/, or $MC_CLIENT_JAR)."""
    import io, os, zipfile
    jar = Path(os.environ.get('MC_CLIENT_JAR') or VANILLA_JAR)
    if not jar.exists():
        jar = Path(__file__).resolve().parents[3] / 'build/moddev/artifacts/minecraft-patched-26.3.0.118.jar'
    with zipfile.ZipFile(jar) as z:
        return Image.open(io.BytesIO(z.read(f'assets/minecraft/textures/block/{name}.png'))).convert('RGBA')


def _ramp_at(ramp, t: float):
    cols = [hx(c) if isinstance(c, str) else c for c in ramp]
    f = t * (len(cols) - 1); i = min(int(f), len(cols) - 2); u = f - i
    return tuple(round(cols[i][k] + (cols[i + 1][k] - cols[i][k]) * u) for k in range(3))


def rank_recolour(src: Image.Image, ramp, mask=None) -> Image.Image:
    """Skill method C: keep the vanilla pixel structure; each distinct colour (by luminance rank) takes the colour at
    the same rank of our ramp (interpolated when vanilla has more steps). mask limits it to some pixels (log tops: the
    bark rim and the wood take different ramps)."""
    a = np.array(src.convert('RGBA'))
    sel = np.ones(a.shape[:2], bool) if mask is None else mask
    cols = sorted({tuple(a[y, x, :3]) for y, x in zip(*np.nonzero(sel))}, key=lambda c: .2126 * c[0] + .7152 * c[1] + .0722 * c[2])
    lut = {c: _ramp_at(ramp, i / max(1, len(cols) - 1)) for i, c in enumerate(cols)}
    out = a.copy()
    for y, x in zip(*np.nonzero(sel)):
        out[y, x, :3] = lut[tuple(a[y, x, :3])]
    return Image.fromarray(out, 'RGBA')


def vanilla_top(name: str, bark_ramp, wood) -> Image.Image:
    """Log end: the vanilla rim (outer ring + the bark-coloured pixels next to it) takes the bark ramp, the rest the wood."""
    src = vanilla(name)
    a = np.array(src)
    L = a[..., :3].astype(float) @ [.2126, .7152, .0722]
    rim = np.zeros((N, N), bool)
    rim[0, :] = rim[-1, :] = rim[:, 0] = rim[:, -1] = True
    rim_cols = {tuple(a[y, x, :3]) for y, x in zip(*np.nonzero(rim))}
    inner_bark = np.array([[tuple(a[y, x, :3]) in rim_cols and min(x, y, 15 - x, 15 - y) <= 1 for x in range(N)] for y in range(N)])
    rim |= inner_bark
    out = rank_recolour(src, bark_ramp[1:4], rim)
    return rank_recolour(out, list(reversed(wood)), ~rim)


def trunk_window(img: Image.Image) -> Image.Image:
    """Thin fruit trunks show x 5..10 on all four faces: shift the texture so the 6 px window whose right column best
    matches its left column (the trunk corner) lands on x 5..10."""
    a = np.array(img)
    L = a[..., :3].astype(float) @ [.2126, .7152, .0722]
    best = min(range(N), key=lambda c: np.abs(L[:, (c + 5) % N] - L[:, c]).mean())
    return Image.fromarray(np.roll(a, 5 - best, 1), 'RGBA')


def thin_vanilla_top(name: str, bark_ramp, wood) -> Image.Image:
    """Fruit trunk end (only x/y 5..10 is used): the recoloured vanilla top, with its bark rim pulled in onto the
    window's edge (window edge pixel = the vanilla rim pixel straight out from it), so the 6 px end has bark around it."""
    full = np.array(vanilla_top(name, bark_ramp, wood))
    out = full.copy()
    m = {5: 0, 10: 15}
    for y in range(5, 11):
        for x in range(5, 11):
            if x in m or y in m:
                out[y, x] = full[m.get(y, y), m.get(x, x)]
    return Image.fromarray(out, 'RGBA')


def vrings(bark_ramp, wood, seed: int, lo=0, hi=N) -> Image.Image:
    """Vanilla-style log end (oak_log_top): a 1 px bark rim with a few dents, then 2 px rings alternating light /
    mid wood out to a dark centre, square-ish like the vanilla rings, with a few breaks where a ring takes the next
    ring's tone. lo..hi limits it to a window (the fruit trunks use 5..11); outside it stays bark."""
    rng = random.Random(seed)
    im = Image.new('RGBA', (N, N), hx(bark_ramp[1]) + (255,))
    n = hi - lo
    c = (lo + hi - 1) / 2
    for y in range(N):
        for x in range(N):
            if not (lo <= x < hi and lo <= y < hi):
                continue
            edge = min(x - lo, y - lo, hi - 1 - x, hi - 1 - y)
            if edge == 0:
                col = bark_ramp[3 if rng.random() < 0.2 else 2]
            elif n <= 6:                                          # thin trunk end: rim, one light ring, centre
                col = wood[0] if edge == 1 else (wood[2] if (x + y) % 2 == 0 and rng.random() < 0.5 else wood[1])
            elif edge == 1 and rng.random() < 0.25:
                col = bark_ramp[2]                               # rim dent
            else:
                r = max(abs(x - c), abs(y - c)) * .7 + math.hypot(x - c, y - c) * .3
                ring = int(r / (1.0 if n <= 6 else 1.6))
                if rng.random() < 0.12:
                    ring += 1
                col = wood[2] if r < 0.9 else wood[ring % 2]
            im.putpixel((x, y), hx(col) + (255,))
    return im


CYP_BARK = hs(['#38200f', '#4e301b', '#614026', '#73502f', '#88623a'], 5, warm=5.0, cold=10.0)   # objFieldsTree01 bark #5f422a
CYP_WOOD = hs(['#b0814f', '#9b6e42', '#7d5532'], 5, warm=5.0, cold=10.0)
BON_BARK = hs(['#2c1f1c', '#412f2a', '#564037', '#6a5144', '#816552'], 345, warm=5.0, cold=10.0)   # objTreeBark03 #513b28, a touch rosier
BON_WOOD = hs(['#d0a593', '#b98a7a', '#97695f'], 345, warm=5.0, cold=10.0)
CUB_BARK = hs(['#432812', '#603c20', '#7a4f2b', '#916236', '#aa7944'], 5, warm=5.0, cold=10.0)   # objCuberryTree01 #7e512d
CUB_WOOD = hs(['#d2a868', '#b88d54', '#91683b'], 5, warm=5.0, cold=10.0)
POG_BARK = hs(['#5f4130', '#7d5945', '#987058', '#b08868', '#c6a27c'], 5, warm=5.0, cold=10.0)   # objPogoTree01 #a1775c
POG_WOOD = hs(['#e2c697', '#cdac7c', '#a9845d'], 5, warm=5.0, cold=10.0)


def thin_top(bark_ramp, wood) -> Image.Image:
    """Fruit trunk ends: only the centre 6x6 (UV 5..11) is used; the rest still carries rings."""
    im = rings(bark_ramp, wood)
    for y in range(5, 11):
        for x in range(5, 11):
            edge = x in (5, 10) or y in (5, 10)
            r = math.hypot(x - 7.5, y - 7.5)
            c = bark_ramp[2] if edge else wood[0] if r > 1.6 else wood[1] if r > 0.8 else wood[2]
            im.putpixel((x, y), hx(c) + (255,))
    return im


def build() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    rock = render(strata(11), ROCK)
    out['sr2_soft_rock'] = rock
    out['sr2_soft_rock_light'] = render(strata(12, bounds=(2, 7, 12), amp=1.0, extra_runs=12), ROCK_LIGHT)
    out['sr2_soft_rock_dark'] = render(plates(13), ROCK_DARK)
    out['sr2_soil'] = soil()
    out['sr2_sand'] = sand()
    out['sr2_sandstone_top'] = sandstone_top()
    out['sr2_sandstone'] = sandstone_side()
    out['sr2_sandstone_bottom'] = sandstone_bottom()
    out['rf_coral_rock'] = render(coral(21, PORES), CORAL)
    out['rf_coral_rock_light'] = render(coral(22, [((x + 4) % N, (y + 7) % N, r * .8) for x, y, r in PORES]), CORAL_LIGHT)
    out['rainbow_grass_top'] = grass_top()
    out['rf_cypress_leaves'] = cypress_leaves()
    out['rf_bonsai_leaves'] = bonsai_leaves()
    out['rf_glow_vine'] = vine()
    out['rf_glow_vine_top'] = vine(top=True)
    out['gordo_geyser_top'] = geyser_top(rock)
    for k in ('sr2_soft_rock', 'sr2_soft_rock_light', 'sr2_soft_rock_dark', 'sr2_sand', 'sr2_sandstone_top',
              'sr2_sandstone_bottom', 'rf_coral_rock', 'rf_coral_rock_light', 'rainbow_grass_top', 'sr2_soil'):
        out[k] = edge_roll(out[k])
    out['rainbow_grass_top'] = sync_grass_edges(out['rainbow_grass_top'])
    out['rainbow_grass_side_overlay'] = grass_overlay(out['rainbow_grass_top'])
    # logs: vanilla bark structure, recoloured by rank to the SR2 ramps (user request 2026-12-09; skill method C)
    out['rf_cypress_log'] = edge_roll(rank_recolour(vanilla('spruce_log'), CYP_BARK))
    out['rf_cypress_log_top'] = vanilla_top('spruce_log_top', CYP_BARK, CYP_WOOD)
    out['rf_bonsai_log'] = rank_recolour(vanilla('cherry_log'), BON_BARK)
    out['rf_bonsai_log_top'] = vanilla_top('cherry_log_top', BON_BARK, BON_WOOD)
    out['cuberry_log'] = trunk_window(rank_recolour(vanilla('acacia_log'), CUB_BARK))    # twisted plates; jungle bark runs sideways               # 6 px strip: x 5..10 wraps round the trunk
    out['cuberry_log_top'] = thin_vanilla_top('acacia_log_top', CUB_BARK, CUB_WOOD)
    out['pogofruit_log'] = trunk_window(rank_recolour(vanilla('oak_log'), POG_BARK))
    out['pogofruit_log_top'] = thin_vanilla_top('oak_log_top', POG_BARK, POG_WOOD)
    return out


def build_static() -> dict[str, Image.Image]:
    tall = rounded(TALL_BLADES, 32)
    return {'rainbow_short_grass': rounded(SHORT_BLADES, 16),
            'rainbow_tall_grass_bottom': tall.crop((0, 16, 16, 32)),
            'rainbow_tall_grass_top': tall.crop((0, 0, 16, 16))}


def noise(im: Image.Image) -> float:
    a = np.array(im.convert('RGBA'))[:16].astype(float)
    L = a[..., :3] @ [.2126, .7152, .0722]
    m = a[..., 3] > 128
    tot = n = 0
    for dy, dx in ((0, 1), (1, 0)):
        L2 = np.roll(L, (-dy, -dx), (0, 1)); m2 = np.roll(m, (-dy, -dx), (0, 1))
        k = m & m2
        tot += np.abs(L - L2)[k].sum(); n += k.sum()
    return tot / n / 2.55 if n else 0


def preview(new: dict[str, Image.Image], static: dict[str, Image.Image]):
    items = list(new.items()) + list(static.items())
    S = 144
    sheet = Image.new('RGB', (4 * (2 * S + 30), ((len(items) + 3) // 4) * (S + 26)), (26, 26, 32))
    d = ImageDraw.Draw(sheet)
    for i, (name, im) in enumerate(items):
        x = (i % 4) * (2 * S + 30); y = (i // 4) * (S + 26)
        src = STATIC / f'{name}.png' if name in static else OUT / f'{name}.png'
        for j, t in enumerate((Image.open(src).convert('RGBA').crop((0, 0, 16, 16)), im)):
            tile = Image.new('RGBA', (48, 48), (60, 60, 70, 255))
            for a in range(3):
                for b in range(3):
                    tile.alpha_composite(t, (a * 16, b * 16))
            sheet.paste(tile.resize((S, S), Image.NEAREST), (x + j * (S + 6), y + 20))
        d.text((x + 2, y + 3), f'{name}  {noise(Image.open(src).convert("RGBA").crop((0, 0, 16, 16))):.1f} -> {noise(im):.1f}', fill=(255, 230, 120))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)


def main():
    if '--grass-only' in sys.argv:                          # only the short/tall grass statics (grass_static/)
        for name, im in build_static().items():
            im.save(STATIC / f'{name}.png')
            print('wrote', STATIC / f'{name}.png')
        return
    new, static = build(), build_static()
    preview(new, static)
    if DRY:
        print('preview only:', PREVIEW)
        return
    BACKUP.mkdir(parents=True, exist_ok=True)
    for name, im in new.items():
        dst = OUT / f'{name}.png'
        if dst.exists() and not (BACKUP / dst.name).exists():
            shutil.copy2(dst, BACKUP / dst.name)
        im.save(dst)
        print('wrote', dst)
    for name, im in static.items():
        dst = STATIC / f'{name}.png'
        if not (BACKUP / f'static_{name}.png').exists():
            shutil.copy2(dst, BACKUP / f'static_{name}.png')
        im.save(dst)
        print('wrote', dst)


if __name__ == '__main__':
    main()
