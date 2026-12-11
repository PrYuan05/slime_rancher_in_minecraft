#!/usr/bin/env python3
"""灰色迷宮 L3：新方塊的平面貼圖（材質 session，2026-12-12）。

規格：GREY_LABYRINTH_SPEC.md 4.7 節（迷宮設計 session）；參考 zones_ref.jpg（各區影片截圖，右上是影片時間）。
共用 docs/art_spec_v7/terrain/repaint_terrain_30.py 的管線（環面雜訊、左上光、分位數量化、色相偏移色階、去孤兒、橫向共色）。
3D 模型（管子、展示櫃）另見 build_l3_models.py（工法 H）。

材質設定卡（Step 0；每張一段：1 是什麼／2 物理特性／3 現實參照／4 原版骨架）
- labyrinth_wine_brick：熔岩深處的牆（9:12、9:16）。1 地下城承重牆，岩漿光下。2 堅硬緻密、啞光，窄明度。
  3 酒紅色斑岩（porphyry：暗紅基質裡散著淡色長石斑晶）。4 stone_bricks（骨架 A：2 層 × 8 px、16 px 長磚錯 8）；
  斑晶畫成 2~3 px 的淡粉簇。深色分流 3（低明度下維持 S≈40%，保住酒紅）。
- labyrinth_indigo_brick：水道的牆（7:42、7:48）。1 長年泡水的砌石。2 較軟、被水磨圓的邊，表面有水平水痕。
  3 靛紫色砂岩、被水磨的石灰岩。色改副色（暗一階紫灰，略偏藍保留「靛」）。4 tuff_bricks（骨架 B：2 層、16 px 錯 8、2 px 直縫加斜面陰影）。
- labyrinth_cream_brick：不可能天空的廢墟（8:17、10:06）。1 陽光下的白色古城牆。2 淺色、細緻、有小孔。
  3 白堊、多孔石灰華（travertine）。4 end_stone_bricks（骨架 C：2 層 × 8 px（7＋1）、8 px 磚錯 4、1 px 暗縫），小孔畫成 1~2 px 暗點簇。
- labyrinth_lilac_brick：夢境的廢墟（9:35）。1 夢境柱廊的淡紫石。2 平整、細緻、幾乎無紋理，淡淡的雲狀紋。
  3 淡紫色大理石（lavender marble），飽和度降到主色。4 quartz_bricks（上層 16 px 一塊、下層兩塊 8 px 錯 4、1 px 淡縫）。
- dream_grass_block（_top／_side／dream_soil）：夢境地面（9:32、9:47 的紫草）。1 草地。2 頂面是一叢叢短草，側面草邊往下垂。
  3 紫色的沿階草（black mondo grass 的紫色品種）、紫羅蘭色苔。4 grass_block（頂面草簇、側面 3~4 px 草緣滴落）＋ dirt（土）。
- dream_tuft：夢境的短草叢（交叉植物）。4 short_grass；用 teal_tuft 的手排葉片骨架換成洋紅紫。
- dream_canopy：紫色毛球樹冠（9:47）。2 一團團圓滾的絨毛。3 煙樹（smoke tree，Cotinus 的紫色絨毛花序）。4 oak_leaves（葉片簇＋透孔）。
- dream_wisteria（＋_top）：垂掛的紫藤（9:33）。3 紫藤花序。4 weeping_vines（垂掛交叉植物）；_top 是接樹冠的葉簇。
- labyrinth_coral_block、labyrinth_coral、labyrinth_coral_fan、labyrinth_anemone：水道的海底元素（7:48）。
  3 粉紅軟珊瑚、扇珊瑚、青綠海葵。4 原版 tube_coral_block／brain_coral／fire_coral_fan 的結構換色重畫。
- lava_plant、lava_plant_pot、lava_plant_soil：盆栽岩漿植物（11:23 的圖鑑）。1 會噴火的盆栽。
  2 葉片是發光的橘紅肉質葉，盆是紫灰玄武岩加一圈暖橘箍（岩漿區強調色）。3 蘆薈（肉質葉）、火鶴花的紅。4 potted cactus／flower_pot。
- terrarium_glass：溫室的框玻璃（11:14）。1 溫室牆面。2 框（SR2 是銅，依用色規則改成主色紫灰）、玻璃半透明。3 維多利亞式溫室（Kew 的 Palm House）。
  4 glass（1 px 邊框＋斜向反光）；框改成 2 px 銅條。
- giant_lily_pad：水道的 3×3 大蓮葉平台（7:54）。3 亞馬遜王蓮（Victoria amazonica：圓、邊緣翹起、放射狀葉脈）。
  4 lily_pad（葉脈放射＋缺口），一張 64×64 圖集（用 48×48），9 個方塊各取 16×16。

用色規則（審查者轉使用者，2026-12-11：「建築用色一樣問題 選一種主色不要過度跳色」）：
- 主色＝淺紫灰石材（同 labyrinth_pale_brick／stone_brick）：lilac 磚、溫室玻璃框、展示櫃柱、管線環。
- 副色＝同色相暗一階的紫灰：indigo 磚、管線本體、展示櫃底座、岩漿盆盆身。
- 強調色每區一種、只用在發光或液體旁：岩漿區暖橘（盆的箍、岩漿植物）、水區青綠（蓮葉、海葵）、夢境區粉。
- 跳色但使用者決定保留（#84，「不用改回紫灰色」）：wine 磚（酒紅）、cream 磚（米白）、水區的粉紅珊瑚、夢境植物的飽和紫。

全部 16 texel／格。寫入前備份到 .texture_backups/2026-12-12_labyrinth_l3/（新檔不用備份）。
預覽：build/previews/labyrinth_l3/。用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_l3/paint_l3_textures.py [--dry-run]
"""
from __future__ import annotations

import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / 'terrain'))
from repaint_terrain_30 import (N, XX, YY, ramp, to_img, tnoise, quant, deorphan, share_h, tdist, worley, lit,  # noqa: E402
                                teal_tuft)

ROOT = HERE.parents[2]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/block'
BACKUP = ROOT / '.texture_backups/2026-12-12_labyrinth_l3'
PREVIEW = ROOT / 'build/previews/labyrinth_l3'
DRY = '--dry-run' in sys.argv


# ---------------------------------------------------------------- 磚

def bricks(seed, base, courses, span=0.30, steps=6, seam_level=0, seam_w=1, bevel=False, warm=20, cool=22,
           sat_lo=1.15, sat_hi=0.78, grain_k=(5, 5), micro=((2, 0.45), (3, 0.5))):
    """一般化的砌磚：courses＝[(層高, 磚寬, 這層的錯縫), ...]，由上往下，總高 16。
    階：0 灰縫、1 縫旁暗緣、2..3 磚面、4 亮緣、5 角上亮點。bevel：磚的下兩列與右兩欄逐階變暗（tuff 的斜面）。"""
    rng = np.random.default_rng(seed)
    pal = ramp(base, steps, span, warm, cool, sat_lo, sat_hi)
    grain = 0.5 * tnoise(rng, *grain_k) + 0.5 * tnoise(rng, 8, 8)
    idx = np.full((N, N), 3)
    seam = np.zeros((N, N), bool)
    y0 = 0
    for ch, bw, off in courses:
        tilt = rng.uniform(-0.12, 0.12, N // bw + 1)
        for ly in range(ch):
            y = y0 + ly
            for x in range(N):
                lx = (x - off) % bw
                b = ((x - off) // bw) % (N // bw)
                if ly == ch - 1 or lx >= bw - seam_w:
                    seam[y, x] = True
                    continue
                g = grain[y, x] + tilt[b]
                v = 2 if g < 0.40 else 3 if g < 0.74 else 4
                if ly == 0 or lx == 0:
                    v = 4 if rng.random() > 0.18 else 3
                    if ly == 0 and lx == 0:
                        v = 5
                if bevel:
                    if ly == ch - 2 or lx == bw - seam_w - 1:
                        v = 1
                    elif ly == ch - 3 or lx == bw - seam_w - 2:
                        v = min(v, 2)
                elif ly == ch - 2 or lx == bw - seam_w - 1:
                    v = 1 if rng.random() > 0.25 else 2
                idx[y, x] = v
        y0 += ch
    assert y0 == N
    idx[seam] = seam_level
    face = ~seam
    idx = np.where(face, deorphan(np.where(face, idx, 3), face), idx)
    idx = np.where(face, share_h(idx, rng, 0.1), idx)
    # 微差副色（固有色兩階之間的半階，ΔLum≈0.03~0.05）：磚面中間調裡 2 px 一組的橫向小簇，打散單色死區
    for lo, thr in micro:
        micro = len(pal)
        pal = pal + [(pal[lo] + pal[lo + 1]) / 2]
        src = face & (idx == lo + 1)
        m = src & (tnoise(rng, 8, 8) > thr) & np.roll(src, -1, 1)
        idx = np.where((m | np.roll(m, 1, 1)) & src, micro, idx)
    return idx, pal, seam


def specks(idx, seam, rng, n, level, size=(2, 3), avoid_edge=True):
    """磚面上散幾個 2~3 px 的小簇（斑晶、小孔）。"""
    out = idx.copy()
    placed = 0
    for _ in range(400):
        if placed >= n:
            break
        x, y = rng.integers(0, N, 2)
        k = rng.integers(size[0], size[1] + 1)
        cells = [(x, y)]
        while len(cells) < k:
            cx, cy = cells[-1]
            d = [(1, 0), (0, 1), (-1, 0), (0, -1)][rng.integers(0, 4)]
            cells.append(((cx + d[0]) % N, (cy + d[1]) % N))
        if any(seam[cy, cx] or (avoid_edge and (seam[(cy + 1) % N, cx] or seam[(cy - 1) % N, cx]
                                                 or seam[cy, (cx + 1) % N] or seam[cy, (cx - 1) % N])) for cx, cy in cells):
            continue
        for cx, cy in cells:
            out[cy, cx] = level
        placed += 1
    return out


def wine_brick(seed=311):
    idx, pal, seam = bricks(seed, '#73304A', [(8, 16, 0), (8, 16, 8)], span=0.28, sat_lo=1.08, sat_hi=0.9)
    rng = np.random.default_rng(seed + 1)
    pal = pal + [ramp('#A2566E', 3, 0.1)[1]]          # 斑晶：淡粉長石（只比磚面亮一點，平鋪才不會像一排記號）
    idx = specks(idx, seam, rng, 2, len(pal) - 1, (2, 2))
    return to_img(idx, pal)


def indigo_brick(seed=312):
    idx, pal, seam = bricks(seed, '#706B8C', [(8, 16, 0), (8, 16, 8)], span=0.38, seam_w=2, bevel=True, cool=28,
                            grain_k=(6, 3))     # 水平拉長的水痕
    rng = np.random.default_rng(seed + 1)
    wet = tnoise(rng, 2, 7) > 0.7                       # 幾道淡淡的水平水痕（暗一階）
    idx = np.where(~seam & wet & (idx >= 3), idx - 1, idx)
    return to_img(deorphan(idx, ~seam), pal)


def cream_brick(seed=313):
    idx, pal, seam = bricks(seed, '#E2D6BE', [(8, 8, 0), (8, 8, 4)], span=0.24, warm=18, cool=16,
                            micro=((2, 0.45),))
    rng = np.random.default_rng(seed + 1)
    idx = specks(idx, seam, rng, 7, 1, (1, 2))         # 石灰華的小孔
    return to_img(idx, pal)


def lilac_brick(seed=314):
    idx, pal, seam = bricks(seed, '#BAB0D0', [(8, 16, 0), (8, 8, 4)], span=0.32, seam_level=1, warm=18, cool=22,
                            grain_k=(8, 8), micro=((2, 0.35), (3, 0.4)))
    rng = np.random.default_rng(seed + 1)
    vein = np.abs(tnoise(rng, 3, 3) - 0.5) < 0.035     # 大理石的細紋（亮一階）
    idx = np.where(~seam & vein & (idx <= 3), idx + 1, idx)
    return to_img(deorphan(idx, ~seam), pal)


# ---------------------------------------------------------------- 夢境地面與植物

DREAM_GRASS = '#A04FC0'
DREAM_SOIL = '#6E5478'


def dream_soil(seed=321):
    rng = np.random.default_rng(seed)
    f = lit(0.6 * tnoise(rng, 5, 5) + 0.4 * tnoise(rng, 8, 8), 1.6)
    idx = quant(f, [0.12, 0.24, 0.3, 0.22, 0.12])
    idx = share_h(deorphan(idx), rng, 0.25)
    return to_img(idx, ramp(DREAM_SOIL, 5, 0.26, 10, 20)), idx


def dream_grass_top(seed=322):
    """一叢叢短草：每叢 3~4 px 的亮簇、中間暗縫。"""
    rng = np.random.default_rng(seed)
    f1, f2, _, _ = worley(rng, 9, warp=1.2)
    f = lit(0.55 * (f2 - f1) / max(1e-6, (f2 - f1).max()) + 0.45 * tnoise(rng, 6, 6), 1.8)
    idx = quant(f, [0.1, 0.2, 0.3, 0.25, 0.15])
    idx = share_h(deorphan(idx), rng, 0.25)
    return to_img(idx, ramp(DREAM_GRASS, 5, 0.34, 12, 24, 1.1, 0.82))


def dream_grass_side(seed=323):
    """土的側面＋上緣 3~4 px 的紫草，往下垂幾根。"""
    soil_img, soil_idx = dream_soil(seed + 5)
    rng = np.random.default_rng(seed)
    pal_g = ramp(DREAM_GRASS, 5, 0.34, 12, 24, 1.1, 0.82)
    arr = np.array(soil_img)
    depth = 3 + (tnoise(rng, 4, 1)[0] > 0.5).astype(int)        # 每欄草緣的深度 3 或 4
    drip = rng.random(N) < 0.22
    for x in range(N):
        d = depth[x] + (2 if drip[x] else 0)
        for y in range(d):
            lv = 4 if y == 0 else 3 if y == 1 else 2 if y < depth[x] else 1
            if (x + y) % 5 == 0 and lv > 1:
                lv -= 1
            arr[y, x, :3] = np.round(pal_g[lv] * 255)
        # 草緣下面一格土暗一階（陰影）
        if d < N:
            arr[d, x, :3] = (arr[d, x, :3] * 0.85).astype(np.uint8)
    return Image.fromarray(arr, 'RGBA')


def dream_tuft(seed=324):
    return teal_tuft(seed, '#B054C8')


def dream_canopy(seed=325):
    """紫色絨毛樹冠：圓滾的毛球簇，簇間透孔（cutout）。"""
    rng = np.random.default_rng(seed)
    idx = np.full((N, N), -1)
    pal = ramp('#8E52CC', 6, 0.42, 16, 24, 1.05, 0.8)
    for _ in range(16):
        cx, cy = rng.uniform(0, N, 2)
        r = rng.uniform(1.6, 2.6)
        d = tdist(cx, cy)
        dx = (XX + 0.5 - cx + N / 2) % N - N / 2
        dy = (YY + 0.5 - cy + N / 2) % N - N / 2
        t = -(dx + dy) / r
        lv = np.where(t > 0.6, 5, np.where(t > 0.0, 4, np.where(t > -0.7, 3, 2)))
        idx = np.where(d <= r, lv, idx)
    under = (idx < 0) & (tnoise(rng, 5, 5) > 0.45)           # 毛球之間的深色底，留一些透孔
    idx = np.where(under, 1, idx)
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    idx = deorphan(np.maximum(idx, 0))
    return to_img(idx, pal, alpha)


def wisteria(seed=326, top=False):
    """垂掛的紫藤：三串密的花序（3 px 寬往下收成 1 px），小花一列列左亮右暗、交錯一格，越往下越淡（尖端最淡）；
    花序之間透空。_top 上面 3 列是接樹冠的暗紫葉簇，花序從葉簇下面長出來。"""
    rng = np.random.default_rng(seed)
    pal = ramp('#B07CE0', 6, 0.44, 14, 22, 1.05, 0.8)
    leaf = ramp('#6E48A8', 4, 0.22)                  # 葉簇用樹冠的暗紫，接在樹冠下面不會像一條灰棍
    idx = np.full((N, N), -1)
    is_leaf = np.zeros((N, N), bool)
    for j, sx in enumerate((2, 7, 12)):
        y0 = 3 if top else rng.integers(0, 2)
        y1 = N - 1 - (0 if j == 1 else rng.integers(1, 4))
        for y in range(y0, y1 + 1):
            t = (y - y0) / max(1, y1 - y0)
            half = 1 if t < 0.7 else 0
            x = sx + (1 if (y // 3) % 2 and t > 0.3 else 0)
            for dx in range(-half, half + 2 if t < 0.45 else half + 1):
                xx = x + dx
                if not 0 <= xx < N:
                    continue
                lv = 1 + int(t * 3.2) + (1 if dx <= 0 else 0)
                if (y + dx) % 3 == 0:
                    lv -= 1
                idx[y, xx] = int(np.clip(lv, 0, 5))
        idx[y1, sx] = 5
    if top:
        for x in range(N):
            for y in range(3 if (x * 7) % 5 < 3 else 2):
                idx[y, x], is_leaf[y, x] = (2 if (x + y) % 3 else 3), True
    arr = np.zeros((N, N, 4), np.uint8)
    for y in range(N):
        for x in range(N):
            v = idx[y, x]
            if v < 0:
                continue
            c = leaf[min(v, 3)] if is_leaf[y, x] else pal[v]
            arr[y, x, :3] = np.round(c * 255)
            arr[y, x, 3] = 255
    return Image.fromarray(arr, 'RGBA')


# ---------------------------------------------------------------- 珊瑚

def coral_block(seed=331):
    """tube_coral_block 式：滿版小孔的軟珊瑚塊，洋紅粉。"""
    rng = np.random.default_rng(seed)
    f1, f2, _, _ = worley(rng, 14, warp=0.8)
    f = lit(0.6 * norm01(f1) + 0.4 * tnoise(rng, 7, 7), 1.4)
    idx = quant(f, [0.1, 0.22, 0.32, 0.24, 0.12])
    idx = deorphan(idx)
    return to_img(share_h(idx, rng, 0.2), ramp('#D9579B', 5, 0.32, 10, 22))


def norm01(f):
    f = f - f.min()
    return f / max(1e-9, f.max())


def _branches(seed, base, tips, spread=1.0):
    """從底部中間往上分叉的枝條（brain_coral／fire_coral 植物式），尖端亮一階。"""
    rng = np.random.default_rng(seed)
    pal = ramp(base, 6, 0.4, 14, 22)
    idx = np.full((N, N), -1)

    def grow(x, y, dx, n, w):
        for i in range(n):
            for k in range(w):
                xx = int(round(x)) + k
                if 0 <= xx < N and 0 <= int(y) < N:
                    idx[int(y), xx] = 4 if k == 0 else 3
            x += dx * spread
            y -= 1
            if rng.random() < 0.25:
                dx = -dx * 0.6
        if 0 <= int(y) + 1 < N and 0 <= int(round(x)) < N:
            idx[int(y) + 1, int(round(x))] = 5
        return x, y
    x0 = 7.5
    xm, ym = grow(x0, 15, 0.0, 5, 2)
    for t in range(tips):
        a = -1 + 2 * t / max(1, tips - 1)
        grow(xm + a * 1.5, ym, a * 0.6, rng.integers(5, 9), 1 + int(rng.random() < 0.4))
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    return to_img(np.maximum(idx, 0), pal, alpha)


def coral_plant(seed=332):
    """粉紅軟珊瑚（brain_coral 植物式）：2 px 粗的主幹往上分成 5 根枝，枝尖圓、亮一階。"""
    pal = ramp('#EE7AB8', 6, 0.4, 14, 22)
    idx = np.full((N, N), -1)
    # (x, 起點 y, 終點 y, 每列的水平偏移)：手排，枝不互碰
    branches = [(7, 15, 9, 0), (5, 10, 4, -0.4), (9, 10, 3, 0.3), (3, 12, 6, -0.3), (11, 12, 6, 0.45), (7, 9, 1, 0.0)]
    for i, (x0, y0, y1, slope) in enumerate(branches):
        for k, y in enumerate(range(y0, y1 - 1, -1)):
            x = int(round(x0 + slope * k))
            w = 2 if i == 0 or k < 2 else 1 if y > y1 + 1 else 2
            for j in range(w):
                if 0 <= x + j < N:
                    idx[y, x + j] = 4 if j == 0 else 2
        xt = int(round(x0 + slope * (y0 - y1)))
        for j in range(2):
            if 0 <= xt + j < N and y1 >= 1:
                idx[y1 - 1, xt + j] = 5 if j == 0 else 4
    for x in range(5, 11):                                     # 底下一點根部
        idx[15, x] = 1 if idx[15, x] < 0 else idx[15, x]
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    return to_img(np.maximum(idx, 0), pal, alpha)


def coral_fan(seed=333):
    """fire_coral_fan 式的扇：從底部中心張開的半圓，放射肋＋兩道弧形肋，肋之間是半透的網（cutout 只留肋）。"""
    pal = ramp('#E66BA8', 6, 0.4, 12, 22)
    idx = np.full((N, N), -1)
    for y in range(N):
        for x in range(N):
            dx, dy = x + 0.5 - 8, 15.5 - y
            r = np.hypot(dx, dy)
            a = np.degrees(np.arctan2(dx, dy))
            if r > 9.6 or abs(a) > 75 or dy <= 0:
                continue
            rib = (abs(((a + 75) % 25) - 12.5) > 9.5) or abs(r - 5.5) < 0.6 or r > 8.6 or r < 2.2
            net = (x + y) % 2 == 0 and r > 2.2
            if rib:
                idx[y, x] = 4 if (r > 8.6 and a < 0) else 3 if a < 10 else 2
            elif net:
                idx[y, x] = 1
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    return to_img(np.maximum(idx, 0), pal, alpha)


def anemone(seed=334):
    """青綠海葵：底部一團，上面一圈觸手，觸手尖粉色。"""
    rng = np.random.default_rng(seed)
    pal = ramp('#3DBFB0', 5, 0.36, 10, 20) + [ramp('#F28BC4', 3, 0.1)[2]]
    idx = np.full((N, N), -1)
    for y in range(11, 16):
        for x in range(4, 12):
            if abs(x + 0.5 - 8) <= 4 - (15 - y) * 0.3:
                idx[y, x] = 1 if x > 8 else 2
    for t in range(7):
        x = 3 + 2 * t + rng.integers(0, 2)
        h = rng.integers(5, 9)
        for k in range(h):
            yy = 11 - k
            xx = x + (1 if k > h * 0.6 and x > 8 else -1 if k > h * 0.6 and x < 7 else 0)
            if 0 <= xx < N:
                idx[yy, xx] = 5 if k == h - 1 else 3 if k < h - 2 else 4
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    return to_img(np.maximum(idx, 0), pal, alpha)


# ---------------------------------------------------------------- 盆栽岩漿植物

def lava_plant(seed=341):
    """肉質葉（蘆薈式），橘紅，葉心發黃光（交叉植物）。"""
    pal = ramp('#E04A2A', 6, 0.42, 18, 20, 1.0, 0.85)
    glow = [ramp('#FFC24A', 3, 0.12)[2]]
    idx = np.full((N, N), -1)
    leaves = [(-5, 10), (-3, 13), (-1, 15), (1, 15), (3, 13), (5, 10)]
    for dx_top, h in leaves:
        for k in range(h):
            y = 15 - k
            t = k / h
            x = 8 + dx_top * t
            w = 2 if t < 0.7 else 1
            for j in range(w):
                xx = int(round(x - 0.5)) + j
                if 0 <= xx < N:
                    idx[y, xx] = (4 if j == 0 else 3) if t > 0.3 else 2
            if k == h - 1:
                idx[y, int(round(x - 0.5))] = 5
    for y in range(10, 16):
        idx[y, 7:9] = np.where(idx[y, 7:9] >= 0, 6, idx[y, 7:9])    # 葉心的黃光
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    return to_img(np.maximum(idx, 0), pal + glow, alpha)


def lava_plant_pot(seed=342):
    """flower_pot 的版面（原版的盆用貼圖的 5..11 那幾欄）：玄武岩盆身＋一圈銅箍。"""
    rng = np.random.default_rng(seed)
    f = lit(tnoise(rng, 6, 6), 1.4)
    idx = quant(f, [0.15, 0.3, 0.35, 0.2])
    idx = deorphan(idx)
    pal = ramp('#48445A', 4, 0.2, 8, 18)
    cop = ramp('#D9772F', 3, 0.22)          # 岩漿區的強調色：暖橘
    arr = np.array(to_img(idx, pal))
    for x in range(N):
        arr[10, x, :3] = np.round(cop[2] * 255)
        arr[11, x, :3] = np.round(cop[1] * 255)
    return Image.fromarray(arr, 'RGBA')


def lava_plant_soil(seed=343):
    """盆裡的土：黑灰燼裡透出岩漿的橘光。"""
    rng = np.random.default_rng(seed)
    f = tnoise(rng, 6, 6)
    idx = quant(f, [0.35, 0.3, 0.2, 0.1, 0.05])
    pal = ramp('#36323F', 3, 0.14) + [np.array([0.93, 0.42, 0.16]), np.array([1.0, 0.72, 0.28])]
    return to_img(deorphan(idx), pal)


# ---------------------------------------------------------------- 溫室玻璃

def terrarium_glass(seed=351):
    """2 px 銅框＋半透明薄荷色玻璃＋一道斜向反光。框的上、左亮，下、右暗（銅的高反光，對比較大）。"""
    rng = np.random.default_rng(seed)
    cop = ramp('#A29BB6', 5, 0.42, 16, 22, 1.1, 0.75)   # 框用主色（淺紫灰），不跳色
    arr = np.zeros((N, N, 4), np.uint8)
    glass = np.array([0.86, 0.87, 0.93])
    for y in range(N):
        for x in range(N):
            edge = min(x, y, N - 1 - x, N - 1 - y)
            if edge < 2:
                outer = edge == 0
                lit_side = (y <= 1 and x < N - 1 - y) or (x <= 1 and y < N - 1 - x)
                lv = (4 if outer else 3) if lit_side else (1 if outer else 2)
                if (x + y) % 7 == 0 and lv > 1:
                    lv -= 1
                arr[y, x, :3] = np.round(cop[lv] * 255)
                arr[y, x, 3] = 255
            else:
                streak = 3 <= (x + y) - 14 <= 4 or (x + y) - 14 == -6
                c = glass + (0.12 if streak else 0.0)
                arr[y, x, :3] = np.round(np.clip(c, 0, 1) * 255)
                arr[y, x, 3] = 150 if streak else 72
    return Image.fromarray(arr, 'RGBA')


def terrarium_display_glass(seed=352):
    """展示櫃的玻璃板（沒有框：框是模型裡的銅柱）。淡薄荷色、很透明，兩道斜向反光。"""
    arr = np.zeros((N, N, 4), np.uint8)
    glass = np.array([0.86, 0.87, 0.93])
    for y in range(N):
        for x in range(N):
            d = x + y - 15
            streak = d in (-3, -2) or d == 4
            c = glass + (0.12 if streak else 0.0)
            arr[y, x, :3] = np.round(np.clip(c, 0, 1) * 255)
            arr[y, x, 3] = 140 if streak else 56
    return Image.fromarray(arr, 'RGBA')


# ---------------------------------------------------------------- 3×3 大蓮葉

def giant_lily_pad(seed=361):
    """48×48 的圓葉（放在 64×64 圖集左上）：邊緣一圈翹起的唇（亮、再一圈暗陰影），放射葉脈，一道缺口。"""
    rng = np.random.default_rng(seed)
    S = 48
    pal = ramp('#3E9C80', 6, 0.36, 14, 22, 1.08, 0.82)   # 水區強調色：青綠
    yy, xx = np.mgrid[0:S, 0:S]
    dx, dy = xx + 0.5 - S / 2, yy + 0.5 - S / 2
    r = np.hypot(dx, dy)
    ang = np.degrees(np.arctan2(dy, dx))
    R = S / 2 - 0.6
    pad = r <= R
    notch = (np.abs(((ang - 60 + 180) % 360) - 180) < 4) & (r > 3)          # 王蓮葉的一道缺口
    pad &= ~notch
    n = np.zeros((S, S))
    for a in range(1, 6):
        for b in range(0, 6):
            n += rng.normal() / np.hypot(a, b) * np.cos(2 * np.pi * (a * xx + b * yy) / S + rng.uniform(0, 6.3))
    n = (n - n.min()) / (n.max() - n.min())
    idx = np.where(n > 0.62, 3, 2)
    vein = (np.abs(((ang + 180) % 22.5) - 11.25) > 10.4) & (r > 3) & (r < R - 2.5)
    idx = np.where(vein, 4, idx)
    ring_dark = (r > R - 3.2) & (r <= R - 1.8)
    rim = r > R - 1.8
    lit_rim = rim & ((dx + dy) < 0)
    idx = np.where(ring_dark, 1, idx)
    idx = np.where(rim, np.where(lit_rim, 5, 3), idx)
    idx = np.where(r < 2.2, 1, idx)                                         # 葉柄接點
    img = np.zeros((64, 64, 4), np.uint8)
    p = np.array([np.round(c * 255) for c in pal], np.uint8)
    img[:S, :S, :3] = p[idx]
    img[:S, :S, 3] = np.where(pad, 255, 0)
    return Image.fromarray(img, 'RGBA')


# ---------------------------------------------------------------- 輸出

def textures() -> dict:
    t = {
        'labyrinth_wine_brick': wine_brick(),
        'labyrinth_indigo_brick': indigo_brick(),
        'labyrinth_cream_brick': cream_brick(),
        'labyrinth_lilac_brick': lilac_brick(),
        'dream_soil': dream_soil()[0],
        'dream_grass_block_top': dream_grass_top(),
        'dream_grass_block_side': dream_grass_side(),
        'dream_tuft': dream_tuft(),
        'dream_canopy': dream_canopy(),
        'dream_wisteria': wisteria(),
        'dream_wisteria_top': wisteria(top=True),
        'labyrinth_coral_block': coral_block(),
        'labyrinth_coral': coral_plant(),
        'labyrinth_coral_fan': coral_fan(),
        'labyrinth_anemone': anemone(),
        'lava_plant': lava_plant(),
        'lava_plant_pot': lava_plant_pot(),
        'lava_plant_soil': lava_plant_soil(),
        'terrarium_glass': terrarium_glass(),
        'terrarium_display_glass': terrarium_display_glass(),
        'giant_lily_pad': giant_lily_pad(),
    }
    return t


def save(name: str, img: Image.Image):
    path = TEX / f'{name}.png'
    if DRY:
        print('dry', path)
        return
    if path.exists():
        BACKUP.mkdir(parents=True, exist_ok=True)
        dst = BACKUP / path.name
        if not dst.exists():
            shutil.copy2(path, dst)
    img.save(path)
    print('wrote', path.name)


def preview(t: dict):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    names = list(t)
    cell = 16 * 8
    sheet = Image.new('RGBA', (cell * 6, cell * ((len(names) + 5) // 6) * 2), (40, 40, 48, 255))
    for i, n in enumerate(names):
        im = t[n]
        if im.width == 16:
            tile = Image.new('RGBA', (48, 48))
            for a in range(3):
                for b in range(3):
                    tile.paste(im, (a * 16, b * 16))
            big = tile.resize((cell, cell), Image.NEAREST)
        else:
            big = im.resize((cell, cell), Image.NEAREST)
        x, y = (i % 6) * cell, (i // 6) * cell * 2
        sheet.alpha_composite(big, (x, y))
        sheet.alpha_composite(im.resize((cell, cell), Image.NEAREST), (x, y + cell))
    sheet.save(PREVIEW / 'textures.png')


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    t = textures()
    for n, im in t.items():
        save(n, im)
    preview(t)


if __name__ == '__main__':
    main()
