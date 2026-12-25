#!/usr/bin/env python3
"""灰色迷宮 L3：新方塊的平面貼圖（材質 session，2026-12-12）。

2026-12-25 起，大蓮葉 giant_lily_pad 的貼圖改由 docs/art_spec_v7/labyrinth/build_ornaments.py 產生；再跑這支會蓋回舊的樣子。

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
- dream_wisteria（＋_top）：垂掛的紫藤（9:33）。3 紫藤花序。4 weeping_vines（垂掛交叉植物）；兩格一串：_top 接樹冠（上緣不齊的葉簇），
  dream_wisteria 是花序的尾巴，花序從 _top 一路接下去（同一張 16×32 畫布切成兩張），不會每格各自收尖、像一張張掛旗。
- labyrinth_coral_block、labyrinth_coral、labyrinth_coral_fan、labyrinth_anemone：水道的海底元素（7:48）。
  3 池底珊瑚塊照舊（使用者喜歡）。三種植物照 SR2 水道（影片 7:48 附近，39090 那格）重畫（使用者：「更像SR2」）：
    labyrinth_coral＝桃色鹿角珊瑚（Acropora），一叢很多根短指、指尖奶油色、根部往紫紅；
    labyrinth_coral_fan＝藍色圓瓣珊瑚（像萵苣珊瑚 Agaricia），一片片圓胖的瓣從底部放射；
    labyrinth_anemone＝藍色管狀海綿（tube sponge），三根高低不同的圓管、頂端開口是深色。
  4 原版 tube_coral_block（塊）；植物的剪影手排，不再套 brain_coral／fire_coral_fan 的骨架。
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

材質變化（#84，使用者：「加一點材質變化」）：
- 磚面、草地頂面、土、珊瑚塊、大蓮葉的中間調插半階（ΔLum≈0.03~0.05），織成 2~4 px 的小簇（bricks 的 FINE 細色階、weave()）。
- 四種磚各兩張變體（_v1、_v2：裂紋、缺角、水痕／煙燻、細紋），只改整塊在貼圖內的磚（whole_bricks），和主款隨便相鄰都接得上；
  草地頂面兩張變體＋blockstate 隨機旋轉。blockstate 的加權在 gen_l3_assets.py（磚主款 4:1:1、草 3:1:1）。

全部 16 texel／格。寫入前備份到 BACKUP（新檔不用備份；「加一點材質變化」那一輪是 2026-12-12_l3_texture_variation/）。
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
BACKUP = ROOT / '.texture_backups/2026-12-12_dream_wisteria'   # 之前：2026-12-12_l3_texture_variation、2026-12-12_labyrinth_l3
PREVIEW = ROOT / 'build/previews/labyrinth_l3'
DRY = '--dry-run' in sys.argv


# ---------------------------------------------------------------- 微差副色（共用）

def weave(idx, pal, rng, mids, amt=0.5, k=(8, 8)):
    """在結構色階 m 與 m+1 之間（m 屬於 mids）插一個半階（ΔLum≈0.03~0.05），用細雜訊把它織進兩側：
    m 階裡細雜訊高的一部分升半階、m+1 階裡低的一部分降半階，成 2~4 px 的小簇（去孤兒）。回傳 (新 idx, 新色盤)。"""
    new, mp = [], {}
    for i, c in enumerate(pal):
        mp[i] = len(new)
        new.append(c)
        if i in mids:
            new.append((pal[i] + pal[i + 1]) / 2)
    out = np.vectorize(mp.get)(idx)
    f = tnoise(rng, *k, power=0.6)
    for m in mids:
        up = (idx == m) & (f > 1 - amt / 2)
        dn = (idx == m + 1) & (f < amt / 2)
        out = np.where(up | dn, mp[m] + 1, out)
    return deorphan(out), new


# ---------------------------------------------------------------- 磚

# 磚的「細色階」：結構 6 階（0 灰縫、1 縫旁暗緣、2..3 磚面、4 亮緣、5 角上亮點）之間，在磚面的 2..4 階插兩個半階
# （ΔLum≈0.03~0.05 的微差副色），排成由暗到亮的 8 色：F0 F1 F2 [F2½] F3 [F3½] F4 F5。
# 磚面中間調用 F2..F4 這 5 個近鄰色交織（2~4 px 的小簇），不再是兩三種顏色的大塊。
FINE = {0: 0, 1: 1, 2: 2, 3: 4, 4: 6, 5: 7}


def bricks(seed, base, courses, span=0.30, steps=6, seam_level=0, seam_w=1, bevel=False, warm=20, cool=22,
           sat_lo=1.15, sat_hi=0.78, grain_k=(5, 5), shares=(0.13, 0.24, 0.28, 0.23, 0.12), share_p=0.12, dark_p=0.75, grain_seed=None, hblur=0.4, seam_var=0.0, coarse=0.45, fpow=0.6):
    """一般化的砌磚：courses＝[(層高, 磚寬, 這層的錯縫), ...]，由上往下，總高 16。回傳的 idx 是細色階（見 FINE）。
    bevel：磚的下兩列與右兩欄逐階變暗（tuff 的斜面）。shares：磚面 F2..F4 五個近鄰色的佔比。"""
    rng = np.random.default_rng(seed)
    gr = np.random.default_rng(seed + 7 if grain_seed is None else grain_seed)   # 磚面紋理（變體換這個）
    p = ramp(base, steps, span, warm, cool, sat_lo, sat_hi)
    pal = [p[0], p[1], p[2], (p[2] + p[3]) / 2, p[3], (p[3] + p[4]) / 2, p[4], p[5]]
    # 粗紋（整塊磚的明暗起伏）＋細紋（2~3 px 的砂粒）；細紋橫向平均一次，簇偏橫長
    # coarse 小、fpow 小 → 細紋為主，簇是一塊塊的斑；coarse 大 → 平滑的起伏，切 5 階會變成一圈圈等高線（像「回」字）
    fine = tnoise(gr, 8, 8, power=fpow)
    fine = (1 - hblur) * fine + hblur * np.roll(fine, 1, 1)
    grain = coarse * tnoise(gr, *grain_k) + (1 - coarse) * fine
    idx = np.full((N, N), 4)
    seam = np.zeros((N, N), bool)
    inner = np.zeros((N, N), bool)            # 磚面內部（不是亮緣、暗緣）：之後用 5 個近鄰色交織
    tiltmap = np.zeros((N, N))
    y0 = 0
    for ch, bw, off in courses:
        tilt = rng.uniform(-0.10, 0.10, N // bw + 1)
        for ly in range(ch):
            y = y0 + ly
            for x in range(N):
                lx = (x - off) % bw
                b = ((x - off) // bw) % (N // bw)
                if ly == ch - 1 or lx >= bw - seam_w:
                    seam[y, x] = True
                    continue
                tiltmap[y, x] = tilt[b]
                v = None
                if ly == 0 or lx == 0:
                    v = 6 if rng.random() > 0.2 else 5
                    if ly == 0 and lx == 0:
                        v = 7
                if bevel:
                    if ly == ch - 2 or lx == bw - seam_w - 1:
                        v = 1
                    elif ly == ch - 3 or lx == bw - seam_w - 2:
                        v = 2 if rng.random() > 0.3 else 3
                elif ly == ch - 2 or lx == bw - seam_w - 1:
                    v = 1 if rng.random() < dark_p else 2
                if v is None:
                    inner[y, x] = True
                else:
                    idx[y, x] = v
        y0 += ch
    assert y0 == N
    g = grain + tiltmap
    cuts = np.quantile(g[inner], np.cumsum(shares)[:-1])
    idx = np.where(inner, 2 + np.searchsorted(cuts, g, side='right'), idx)
    idx[seam] = FINE[seam_level]
    if seam_var:                               # 灰縫裡的砂粒：一部分縫亮一個細色階（2~3 px 的小段，每個變體都一樣）
        sv = seam & (tnoise(rng, 8, 8) > 1 - seam_var)
        idx = np.where(sv, FINE[seam_level] + 1, idx)
        idx = np.where(seam, deorphan(idx, seam), idx)
    face = ~seam
    idx = np.where(face, deorphan(np.where(face, idx, 4), face), idx)
    idx = np.where(inner, share_h(idx, gr, share_p), idx)
    return idx, pal, seam


# ---------------------------------------------------------------- 變體用的小破損（只畫在磚面內，磚縫和四邊不動，和主款平鋪接得上）

def _faces(seam):
    """每塊磚面的像素（環面上連通的非縫區）。"""
    lab = -np.ones((N, N), int)
    k = 0
    for y in range(N):
        for x in range(N):
            if seam[y, x] or lab[y, x] >= 0:
                continue
            st = [(y, x)]
            lab[y, x] = k
            while st:
                cy, cx = st.pop()
                for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    ny, nx = (cy + dy) % N, (cx + dx) % N
                    if not seam[ny, nx] and lab[ny, nx] < 0:
                        lab[ny, nx] = k
                        st.append((ny, nx))
            k += 1
    return lab


def near_seam(seam):
    """縫本身＋緊貼縫的一圈（磚的亮緣、暗緣）。"""
    m = seam.copy()
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        m |= np.roll(seam, (dy, dx), (0, 1))
    return m


def whole_bricks(seam):
    """整塊都在這張貼圖裡的磚（沒有跨過左右或上下邊界）。變體只改這些磚，跨邊界的磚和主款一模一樣，
    所以主款與變體隨便相鄰，接縫兩側都對得上。"""
    lab = _faces(seam)
    out = np.zeros((N, N), bool)
    for k in range(lab.max() + 1):
        ys, xs = np.nonzero(lab == k)
        if not ((xs.min() == 0 and xs.max() == N - 1) or (ys.min() == 0 and ys.max() == N - 1)):
            out |= lab == k
    return out


def brick_family(seed, kw, post, feats):
    """主款＋變體。post(idx, seam, rng, allow)：每張都做的加工（斑晶、水痕、細紋）；feats：每個變體的破損
    feat(idx, seam, rng, whole)。變體＝整塊在貼圖內的磚換一份磚面紋理（grain_seed）再加破損，其餘照主款。"""
    idx, pal, seam = bricks(seed, **kw)
    whole = whole_bricks(seam)
    main = post(idx, seam, np.random.default_rng(seed + 1), None)
    out = [main]
    for i, feat in enumerate(feats, 1):
        alt = bricks(seed, grain_seed=seed + 100 * i, **kw)[0]
        r = np.random.default_rng(seed + 50 * i)
        v = np.where(whole, post(alt, seam, r, whole), main)
        out.append(feat(v, seam, r, whole))
    return pal, out


def _inside(x, y, border=1):
    return border <= x < N - border and border <= y < N - border


def crack(idx, seam, rng, length=(5, 7), dark=1, rim=6, avoid=None):
    """一道 1 px 的髮絲裂紋：從某塊磚的上緣附近往下斜走，裂紋左上側亮一格（受光的破口邊），不越過磚縫、不碰貼圖四邊。"""
    lab = _faces(seam)
    for _ in range(200):
        x, y = int(rng.integers(2, N - 2)), int(rng.integers(1, N - 3))
        if seam[y, x]:
            continue
        if avoid is not None and avoid[y, x]:
            continue
        k = lab[y, x]
        path = [(x, y)]
        n = int(rng.integers(length[0], length[1] + 1))
        dx = 1 if rng.random() < 0.5 else -1
        ok = True
        for _ in range(n - 1):
            cx, cy = path[-1]
            r = rng.random()
            nx, ny = (cx + dx, cy) if r < 0.35 else (cx, cy + 1) if r < 0.75 else (cx + dx, cy + 1)
            if not _inside(nx, ny, 1) or seam[ny, nx] or lab[ny, nx] != k:
                ok = len(path) >= length[0] - 1
                break
            path.append((nx, ny))
        if not ok or len(path) < 4:
            continue
        out = idx.copy()
        for cx, cy in path:
            out[cy, cx] = dark
        for cx, cy in path:                       # 左上側的亮邊（只在磚面中間調上）
            lx, ly = cx - 1, cy - 1 if dx > 0 else cy
            if _inside(lx, ly, 0) and not seam[ly, lx] and out[ly, lx] not in (dark,) and (lx, ly) not in path:
                out[ly, lx] = max(out[ly, lx], rim)
        return out
    return idx


def chip(idx, seam, rng, dark=1, mid=2, where=None):
    """缺角：某塊磚右上角少一個 3 px 的三角，缺口填暗色（凹進去），缺口斜邊旁補一格次暗緩衝。"""
    cands = [(x, y) for y in range(1, N - 3) for x in range(3, N - 1)
             if not seam[y, x] and seam[y - 1, x] and seam[y, x + 1] and (where is None or where(x, y))]
    if not cands:
        return idx
    x, y = cands[int(rng.integers(0, len(cands)))]
    out = idx.copy()
    for cx, cy in ((x, y), (x - 1, y), (x, y + 1)):
        out[cy, cx] = dark
    for cx, cy in ((x - 2, y), (x - 1, y + 1), (x, y + 2)):
        if not seam[cy, cx]:
            out[cy, cx] = min(out[cy, cx], mid)
    return out


def stains(idx, seam, rng, amount, step=2, k=(3, 7), lo=2, allow=None):
    """水痕、煙燻：磚面內一片橫向拉長的區域暗 step 個細色階（不低於 lo）。allow：只畫在整塊在貼圖內的磚上。"""
    m = (tnoise(rng, *k) > 1 - amount) & ~near_seam(seam)    # 磚的亮緣、暗緣不動（免得緣上出現暗點，像破洞）
    if allow is not None:
        m &= allow
    return np.where(m & (idx >= lo + step), idx - step, idx)


def specks(idx, seam, rng, n, level, size=(2, 3), avoid_edge=True, allow=None):
    """磚面上散幾個 2~3 px 的小簇（斑晶、小孔）。allow：只放在這些像素上（變體只改整塊在貼圖內的磚）。"""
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
        if any(seam[cy, cx] or (allow is not None and not allow[cy, cx]) or (avoid_edge and (seam[(cy + 1) % N, cx] or seam[(cy - 1) % N, cx]
                                                 or seam[cy, (cx + 1) % N] or seam[cy, (cx - 1) % N])) for cx, cy in cells):
            continue
        for cx, cy in cells:
            out[cy, cx] = level
        placed += 1
    return out


def wine_brick(seed=311):
    """回傳 [主款, 變體 1, 變體 2]。變體 1：一道裂紋；變體 2：缺角＋下半煙燻。"""
    kw = dict(base='#73304A', courses=[(8, 16, 0), (8, 16, 8)], span=0.28, sat_lo=1.08, sat_hi=0.9)
    speck = 8                                           # 斑晶：淡粉長石（只比磚面亮一點，平鋪才不會像一排記號）
    post = lambda i, seam, r, allow: specks(i, seam, r, 2 if allow is None else 1, speck, (2, 2), allow=allow)
    pal, out = brick_family(seed, kw, post, [
        lambda i, seam, r, w: crack(i, seam, r, length=(6, 8), avoid=~w),
        lambda i, seam, r, w: stains(chip(i, seam, r, where=lambda x, y: w[y, x]), seam, r, 0.3, k=(4, 6), allow=w)])
    pal = pal + [ramp('#A2566E', 3, 0.1)[1]]
    return [to_img(i, pal) for i in out]


def indigo_brick(seed=312):
    """變體 1：水痕多一點（橫向的暗帶）；變體 2：裂紋＋缺角。"""
    kw = dict(base='#706B8C', courses=[(8, 16, 0), (8, 16, 8)], span=0.38, seam_w=2, bevel=True, cool=28,
              grain_k=(6, 3), share_p=0.04, hblur=0.2, seam_var=0.3, coarse=0.25, fpow=0.3)             # 水平拉長的水痕

    def post(i, seam, r, allow):
        wet = (tnoise(r, 2, 7) > 0.7) & ~near_seam(seam)   # 幾道淡淡的水平水痕（暗一階；亮緣、暗緣不動）
        if allow is not None:
            wet &= allow
        return deorphan(np.where(wet & (i >= 4), i - 2, i), ~seam)
    pal, out = brick_family(seed, kw, post, [
        lambda i, seam, r, w: deorphan(stains(i, seam, r, 0.34, step=2, k=(2, 7), allow=w), ~seam),
        lambda i, seam, r, w: chip(crack(i, seam, r, length=(6, 8), avoid=~w), seam, r, where=lambda x, y: w[y, x])])
    return [to_img(i, pal) for i in out]


def cream_brick(seed=313):
    """變體 1：裂紋；變體 2：缺角＋多幾個小孔。"""
    kw = dict(base='#E2D6BE', courses=[(8, 8, 0), (8, 8, 4)], span=0.28, warm=18, cool=16)
    post = lambda i, seam, r, allow: specks(i, seam, r, 7 if allow is None else 4, 2, (1, 2), allow=allow)   # 石灰華的小孔（F2：淡，免得像一排記號）
    pal, out = brick_family(seed, kw, post, [
        lambda i, seam, r, w: crack(i, seam, r, length=(5, 6), dark=2, avoid=~w),
        lambda i, seam, r, w: specks(chip(i, seam, r, where=lambda x, y: w[y, x]), seam, r, 4, 2, (1, 2), allow=w)])
    return [to_img(i, pal) for i in out]


def lilac_brick(seed=314):
    """變體 1：裂紋；變體 2：缺角＋多一道大理石細紋。"""
    kw = dict(base='#BAB0D0', courses=[(8, 16, 0), (8, 8, 4)], span=0.32, seam_level=1, warm=18, cool=22,
              grain_k=(8, 8), dark_p=0.45, share_p=0.04, hblur=0.15, seam_var=0.25, coarse=0.2, fpow=0.3)   # 淡縫本身就是 F1：縫旁暗緣多用 F2，免得 F1 一色太多

    def post(i, seam, r, allow, width=0.035):
        vein = (np.abs(tnoise(r, 3, 3) - 0.5) < width) & ~seam   # 大理石的細紋（亮一個細色階，淡淡的）
        if allow is not None:
            vein &= allow
        return deorphan(np.where(vein & (i <= 5), i + 1, i), ~seam)
    pal, out = brick_family(seed, kw, post, [
        lambda i, seam, r, w: crack(i, seam, r, length=(6, 8), dark=2, avoid=~w),
        lambda i, seam, r, w: chip(post(i, seam, r, w, 0.05), seam, r, dark=2, mid=3, where=lambda x, y: w[y, x])])
    return [to_img(i, pal) for i in out]


# ---------------------------------------------------------------- 夢境地面與植物

DREAM_GRASS = '#A04FC0'
DREAM_SOIL = '#6E5478'


def dream_soil(seed=321, woven=True):
    """woven：中間兩階各夾一個半階（土粒的微差）。草方塊側面用不夾的 5 階版，側面加上草就不會超過 8~10 色。"""
    rng = np.random.default_rng(seed)
    f = lit(0.6 * tnoise(rng, 5, 5) + 0.4 * tnoise(rng, 8, 8), 1.6)
    idx = quant(f, [0.12, 0.24, 0.3, 0.22, 0.12])
    pal = ramp(DREAM_SOIL, 5, 0.26, 10, 20)
    if not woven:
        idx = share_h(deorphan(idx), rng, 0.25)
        return to_img(idx, pal), idx, pal
    idx = share_h(deorphan(idx), rng, 0.05)
    idx, pal = weave(idx, pal, rng, (1, 2), 0.75)
    return to_img(idx, pal), idx, pal


def dream_grass_top(seed=322):
    """一叢叢短草：每叢 3~4 px 的亮簇、中間暗縫；中間調夾兩個半階（草葉的微差）。
    變體換 seed（blockstate 另外隨機旋轉，和原版草方塊一樣），回傳 [主款, 變體 1, 變體 2]。"""
    out = []
    for sd in (seed, seed + 30, seed + 31):
        rng = np.random.default_rng(sd)
        f1, f2, _, _ = worley(rng, 9, warp=1.2)
        f = lit(0.55 * (f2 - f1) / max(1e-6, (f2 - f1).max()) + 0.45 * tnoise(rng, 6, 6), 1.8)
        idx = quant(f, [0.1, 0.2, 0.3, 0.25, 0.15])
        idx = share_h(deorphan(idx), rng, 0.15)
        idx, pal = weave(idx, ramp(DREAM_GRASS, 5, 0.34, 12, 24, 1.1, 0.82), rng, (1, 2), 0.5)
        out.append(to_img(idx, pal))
    return out


def dream_grass_side(seed=323):
    """土的側面＋上緣 3~4 px 的紫草，往下垂幾根。"""
    soil_img, soil_idx, soil_pal = dream_soil(seed + 5, woven=False)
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
        # 草緣下面一格土暗一階（陰影；用土的色盤，不另外調色）
        if d < N:
            arr[d, x, :3] = np.round(soil_pal[max(0, soil_idx[d, x] - 1)] * 255)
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


def wisteria_pair(seed=326):
    """垂掛的紫藤，兩格一串（16×32 一張畫布切成兩張）：_top 接樹冠（上緣不齊的暗紫葉簇），dream_wisteria 是尾巴。
    分枝：三串，每串從葉簇下長出一條 3 px 寬的短主花序，往下 Y 形分叉成 2 條 2 px 的支序，支序再冒出 1 px 的小枝，
    斜著岔開（每 4~5 列橫移 1 格，碰到邊折回）、長度各不相同；有的支序在 _top 裡就收尖，其餘一路接進下一格（接縫兩側同 x、同寬）。
    小花一簇簇左亮右暗，由上往下從暗紫漸亮成淡粉紫，尖端最亮；偶爾往外冒一朵，輪廓不會像一條條布條。"""
    rng = np.random.default_rng(seed)
    pal = ramp('#B07CE0', 6, 0.44, 14, 22, 1.05, 0.8)
    leaf = ramp('#6E48A8', 4, 0.22)
    H = 2 * N
    idx = np.full((H, N), -1)
    is_leaf = np.zeros((H, N), bool)
    lh = np.clip(np.round(1.6 + 1.2 * np.sin(np.arange(N) * 1.7 + 0.6) + rng.uniform(-0.8, 0.8, N)), 0, 3).astype(int)

    def put(y, x, v):
        if 0 <= y < H and 0 <= x < N and (idx[y, x] < 0 or v > idx[y, x]):
            idx[y, x] = int(np.clip(round(v), 0, 5))

    def branch(x, y0, y1, w, drift, every, ytop, depth):
        """一段花序：從 (x, y0) 往下到 y1，寬 w（3/2/1），每 every 列往 drift 方向橫移 1 格；ytop 是整串的起點（算明暗用）。"""
        phase = int(rng.integers(0, 3))
        fx = float(x)
        for y in range(y0, y1 + 1):
            t = (y - y0) / max(1, y1 - y0)
            ww = w if t < 0.6 else max(1, w - 1)
            if w == 1:
                ww = 1
            if y > y0 and (y - y0) % every == 0:
                if not 0 <= fx + drift <= N - ww:
                    drift = -drift                            # 碰到邊就折回來，不會被切掉
                fx += drift
            xi = int(round(min(max(fx, 0), N - ww)))
            g = min(1.0, (y - ytop) / 26.0)               # 整串的明暗：上暗下亮
            lv = 1.1 + g * 3.0 + t * 0.9
            cyc = (y + phase) % 3
            for dx in range(ww):
                if ww == 3 and cyc == 2 and dx != 1 and rng.random() < 0.6:
                    continue
                off = {3: (0.7, 0.0, -0.7), 2: (0.5, -0.4), 1: (0.2,)}[ww][dx]
                if cyc == 2 and dx == ww - 1 and ww > 1:
                    off -= 0.6
                put(y, xi + dx, lv + off)
            if depth > 0 and ww >= 2 and 0.15 < t < 0.85 and cyc == 0 and rng.random() < 0.45:
                side = xi - 1 if rng.random() < 0.5 else xi + ww
                put(y, side, lv + 0.5)
        put(y1, int(round(fx)), 5)
        return int(round(fx))

    roots = [1, 6, 11]
    roots = [r + int(rng.integers(0, 2)) for r in roots]
    for j, sx in enumerate(roots):
        for k in range(3):
            lh[min(N - 1, sx + k)] = max(lh[min(N - 1, sx + k)], 2)
        y0 = max(1, lh[min(N - 1, sx + 1)] - 1) + (j % 2)
        fork = y0 + int(rng.integers(3, 6))
        branch(sx, y0, fork, 3, 0, 99, y0, 0)                 # 主花序
        # 支序：左右各一條斜著岔開，偶爾中間再一條直的；長度各不相同（短的在 _top 裡收尖）
        kids = [(-1, max(0, sx - 1)), (1, min(N - 2, sx + 2))]                    # Y 形分叉：兩條支序一開始就隔開 1 格
        for n_, (d, kx) in enumerate(kids):
            short = (j + n_) % 3 == 1
            y1 = fork + (int(rng.integers(4, 8)) if short else int(rng.integers(15, 22)))
            y1 = min(H - 2, y1)
            every = int(rng.integers(4, 6))
            ex = branch(kx, fork + 1, y1, 2 if d != 0 else 1, d, every, y0, 1)
            # 小枝：支序中段往外再岔一條 1 px 的
            if not short and rng.random() < 0.85:
                yb = fork + 1 + int((y1 - fork) * rng.uniform(0.35, 0.55))
                bx = kx + d * (yb - fork - 1) // every
                branch(bx + (1 if d >= 0 else -1), yb, min(H - 2, yb + int(rng.integers(3, 7))), 1,
                       d if d != 0 else (1 if rng.random() < 0.5 else -1), 2, y0, 0)
    for x in range(N):
        for y in range(lh[x]):
            idx[y, x], is_leaf[y, x] = (1 if y == lh[x] - 1 else (2 if (x + y) % 3 else 3)), True
    arr = np.zeros((H, N, 4), np.uint8)
    for y in range(H):
        for x in range(N):
            v = idx[y, x]
            if v < 0:
                continue
            c = leaf[min(v, 3)] if is_leaf[y, x] else pal[v]
            arr[y, x, :3] = np.round(np.asarray(c) * 255)
            arr[y, x, 3] = 255
    im = Image.fromarray(arr, 'RGBA')
    return im.crop((0, 0, N, N)), im.crop((0, N, N, H))


# ---------------------------------------------------------------- 珊瑚

def coral_block(seed=331):
    """tube_coral_block 式：滿版小孔的軟珊瑚塊，洋紅粉。"""
    rng = np.random.default_rng(seed)
    f1, f2, _, _ = worley(rng, 14, warp=0.8)
    f = lit(0.6 * norm01(f1) + 0.4 * tnoise(rng, 7, 7), 1.4)
    idx = quant(f, [0.1, 0.22, 0.32, 0.24, 0.12])
    idx = deorphan(idx)
    idx, pal = weave(share_h(idx, rng, 0.05), ramp('#D9579B', 5, 0.32, 10, 22), rng, (2,), 0.8)   # 中間調夾一個半階、織密一點
    return to_img(idx, pal)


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


def _hex_pal(*hexes):
    return [np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float) / 255 for h in hexes]


def _rows_img(rows, pal):
    """手排剪影：'.' 透明，0~5 是色階（暗→亮）。"""
    idx = np.array([[-1 if c == '.' else int(c) for c in r] for r in rows])
    assert idx.shape == (N, N), idx.shape
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    return to_img(np.maximum(idx, 0), pal, alpha)


# 桃色鹿角珊瑚：亮部往奶油黃、暗部往紫紅（hue shift），左上受光、每根指的右側暗一階。
CORAL_PAL = _hex_pal('#7C3F66', '#A95A6E', '#D27F7A', '#EFA585', '#FFC9A2', '#FFE6C6')
CORAL_ROWS = [
    '................',
    '....5..5.5..5...',
    '.5..4.54.4.54.5.',
    '.4.54.4..4.4..4.',
    '5.4.4.4.44.4.45.',
    '4.4.3.43.4.3.4..',
    '.43.3.3..3.34..5',
    '5.3..33.33.3..4.',
    '43.3..3.3..3.43.',
    '.33.3.3.3.3.33..',
    '..3.2323.323.2..',
    '...22.2322.22...',
    '....2221212.....',
    '.....11211......',
    '......1101......',
    '.....000000.....',
]

# 藍色圓瓣珊瑚與管狀海綿：同一個藍紫色相，海綿暗一階（和靛紫池壁、青綠水都接得上）。
FAN_PAL = _hex_pal('#35287C', '#3E43A8', '#4F74D2', '#6E9DE8', '#98CAF2', '#C8EBF7')
SPONGE_PAL = _hex_pal('#25195C', '#30308F', '#3B50BE', '#5277DC', '#74A8EC', '#A2D4F6')
SPONGE_ROWS = [
    '.....5444.......',
    '.....4004.......',
    '.....4113.......',
    '.....4323.......',
    '.....4322..544..',
    '.5444.432..400..',
    '.4004.432..413..',
    '.4113.432..432..',
    '.4322.432..432..',
    '.4322.432..432..',
    '.4321.432..421..',
    '.4321.321..321..',
    '.3321.321.3321..',
    '..321.3211321...',
    '..2211221121....',
    '...111111100....',
]


def coral_plant(seed=332):
    """SR2 水道的桃色鹿角珊瑚：一叢短指從根部放射，指尖奶油色。"""
    return _rows_img(CORAL_ROWS, CORAL_PAL)


def _seg(px, py, ax, ay, bx, by):
    vx, vy = bx - ax, by - ay
    t = np.clip(((px - ax) * vx + (py - ay) * vy) / (vx * vx + vy * vy), 0, 1)
    return np.hypot(px - (ax + t * vx), py - (ay + t * vy)), t


def coral_fan(seed=333):
    """SR2 水道的藍色圓瓣珊瑚：9 片圓胖的瓣從底部中間放射，後面的先畫；瓣的左側與瓣尖亮、右緣一條暗邊分開前後瓣。"""
    X, Y = np.meshgrid(np.arange(N) + 0.5, np.arange(N) + 0.5)
    idx = np.full((N, N), -1)
    ax, ay = 8.0, 15.0
    petals = [((1.6, 6.0), 1.7), ((14.4, 6.0), 1.7), ((4.2, 2.8), 1.8), ((11.8, 2.8), 1.8),
              ((2.4, 10.4), 1.6), ((13.6, 10.4), 1.6), ((8.0, 2.0), 1.9), ((5.6, 6.6), 1.7), ((10.4, 6.6), 1.7)]
    for (tx, ty), r in petals:
        vx, vy = tx - ax, ty - ay
        d, t = _seg(X, Y, ax, ay, tx, ty)
        rr = r * (0.55 + 0.45 * t)
        inside = d <= rr
        side = ((X - ax) * vy - (Y - ay) * vx) / np.hypot(vx, vy)
        lv = 1.1 + 2.6 * t - np.clip(side, -1.5, 1.5) * 0.7
        lv = np.where(np.hypot(X - tx, Y - ty) < r * 0.75, lv + 0.9, lv)
        lv = np.clip(np.round(lv), 1, 5).astype(int)
        lv = np.where(inside & (d > rr - 0.8) & (side > 0.2), np.minimum(lv, 1), lv)
        idx = np.where(inside, lv, idx)
    idx[15, :] = np.where(idx[15, :] >= 0, 0, -1)
    alpha = np.where(idx >= 0, 255, 0).astype(np.uint8)
    return to_img(np.maximum(idx, 0), FAN_PAL, alpha)


def anemone(seed=334):
    """SR2 水道的藍色管狀海綿（id 沿用 labyrinth_anemone）：三根高低不同的圓管，左亮右暗，頂端深色開口。"""
    return _rows_img(SPONGE_ROWS, SPONGE_PAL)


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
    # 葉面微差：2、3 階之間的半階（第 6 色），用 48 px 的細雜訊織成 2~4 px 的小簇
    m = np.zeros((S, S))
    for a in range(-12, 13):
        for b in range(0, 13):
            if (b == 0 and a <= 0) or np.hypot(a, b) < 5:
                continue
            m += rng.normal() / np.hypot(a, b) ** 0.6 * np.cos(2 * np.pi * (a * xx + b * yy) / S + rng.uniform(0, 6.3))
    m = (m - m.min()) / (m.max() - m.min())
    idx = np.where(((idx == 2) & (m > 0.62)) | ((idx == 3) & (m < 0.4)), 6, idx)
    vein = (np.abs(((ang + 180) % 22.5) - 11.25) > 10.4) & (r > 3) & (r < R - 2.5)
    idx = np.where(vein, 4, idx)
    ring_dark = (r > R - 3.2) & (r <= R - 1.8)
    rim = r > R - 1.8
    lit_rim = rim & ((dx + dy) < 0)
    idx = np.where(ring_dark, 1, idx)
    idx = np.where(rim, np.where(lit_rim, 5, 3), idx)
    idx = np.where(r < 2.2, 1, idx)                                         # 葉柄接點
    img = np.zeros((64, 64, 4), np.uint8)
    pal = pal + [(pal[2] + pal[3]) / 2]
    p = np.array([np.round(c * 255) for c in pal], np.uint8)
    img[:S, :S, :3] = p[idx]
    img[:S, :S, 3] = np.where(pad, 255, 0)
    return Image.fromarray(img, 'RGBA')


# ---------------------------------------------------------------- 輸出

def textures() -> dict:
    wis = wisteria_pair()
    t = {
        'dream_soil': dream_soil()[0],
        'dream_grass_block_side': dream_grass_side(),
        'dream_tuft': dream_tuft(),
        'dream_canopy': dream_canopy(),
        'dream_wisteria': wis[1],
        'dream_wisteria_top': wis[0],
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
    # 主款＋變體（blockstate 加權隨機，主款權重高；半磚／階梯／牆只用主款）
    for name, imgs in (('labyrinth_wine_brick', wine_brick()), ('labyrinth_indigo_brick', indigo_brick()),
                       ('labyrinth_cream_brick', cream_brick()), ('labyrinth_lilac_brick', lilac_brick()),
                       ('dream_grass_block_top', dream_grass_top())):
        for i, im in enumerate(imgs):
            t[name + ('' if i == 0 else f'_v{i}')] = im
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
    # 指定名稱就只寫那幾張（例：paint_l3_textures.py dream_wisteria dream_wisteria_top）。
    # dream_soil、dream_grass_block_side、giant_lily_pad 之後在別的 PR 另外改過，整批重跑會蓋掉它們。
    only = [a for a in sys.argv[1:] if not a.startswith('--')]
    for n, im in t.items():
        if not only or n in only:
            save(n, im)
    preview(t)


if __name__ == '__main__':
    main()
