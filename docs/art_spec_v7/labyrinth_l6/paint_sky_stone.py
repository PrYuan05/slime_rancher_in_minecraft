"""灰色迷宮天空區（L6）的奶油粉石材家族（2026-12-13；審查 session 轉達使用者：「SR2 的磚比較平滑，
層次靠分層和大小變化，不靠雜點。需要幾種就做幾種，重點是模仿得像」）。

【繪製前設定卡（Material Brief）】
1. 是什麼：天空區圍牆、塔、遠方拱廊的加工建材（方整石砌），在雲海上方、帶紫色環境光的晴空下。
2. 物理特性：細粒、緻密、切得很平的石灰岩，啞光；表面幾乎沒有顆粒，層次全靠「石塊大小不同、
   有的凸一點（亮一階）有的退一點（暗一階）、上緣受光、下緣陰影、水平灰縫比直縫深」。窄明度跨度、低對比。
3. 現實參照：耶路撒冷石（奶油帶粉的石灰岩方整石）、帶玫瑰色的侏羅紀石灰岩；銅帶是淡玫瑰銅、邊上有一點銅綠。
4. 原版骨架：大方石＝stone_bricks（2 層 × 8 px、16 px 長石、錯縫），但用 quartz_bricks 的淡灰縫與平滑；
   細層＝nether_bricks 的 4 層 × 4 px，石長改成 5~11 px 不等；平滑面＝smooth_basalt 式無框柔和大斑；
   簷口＝chiseled_tuff 的橫帶分割（線腳＋齒飾＋珠線）；壁柱＝quartz_pillar（側面直紋、頂面同心框）；
   拱石＝stone_bricks 的灰縫拿來做放射狀接縫；銅帶＝cut_copper 的面板縫。

色相：SR2 #7（傍晚的天空區圍牆）量到 H≈321°、S≈0.26；這裡固有色 H 333°、S 0.14（Minecraft 白天光較白），
亮部往暖（H 350~0°，奶油），暗部往紫（H 305~315°）。

方塊（全部 mcslime:labyrinth_sky_*）：
- ashlar（大方石）、coursing（細層）、smooth（平滑大石板）＋ 各自的 slab / stairs / wall
- cornice（簷口，側面線腳，頂底是平滑面）、pilaster（壁柱，可轉向）、voussoir（拱石，可轉向：柱軸＝拱圈走的方向）、
  keystone（拱心石）、copper_band（淡銅帶）、arch（弧形拱肩，見 paint_sky_stone_arch.py）
- 整塊的 ashlar／coursing／smooth／copper_band 是「連接＋隨機」：128 px 大圖 8×8 格、4 組，見 paint_sky_stone_ctm.py；
  這裡的 16 px 單張給物品圖示、粒子與半磚／階梯／牆。擺法見 SKY_STONE_PLACEMENT.md。

用法（在專案根目錄）：python -I docs/art_spec_v7/labyrinth_l6/paint_sky_stone.py [--dry-run]
覆寫前備份到 .texture_backups/2026-12-13_sky_stone/；預覽在 build/previews/sky_stone/。
"""
from __future__ import annotations

import colorsys
import json
import math
import random
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path('.')
RES = ROOT / 'src/main/resources/assets/mcslime'
TEX = RES / 'textures/block'
PREVIEW = ROOT / 'build/previews/sky_stone'
BACKUP = ROOT / '.texture_backups/2026-12-13_sky_stone'
DRY = '--dry-run' in sys.argv
P = 'labyrinth_sky_'


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360.0, s, v)
    return (round(r * 255), round(g * 255), round(b * 255))


# 石材色階（0 最暗）：0 水平灰縫、1 直縫／陰影、2 緩衝、3~5 石面三個微差、6 受光上緣、7 最亮
STONE = [hsv(305, 0.20, 0.57), hsv(313, 0.175, 0.655), hsv(325, 0.155, 0.75), hsv(331, 0.145, 0.80),
         hsv(335, 0.14, 0.835), hsv(341, 0.135, 0.87), hsv(350, 0.128, 0.905), hsv(0, 0.122, 0.94)]
# 淡玫瑰銅（0 最暗）＋ 銅綠兩階
COPPER = [hsv(345, 0.30, 0.58), hsv(355, 0.30, 0.67), hsv(5, 0.28, 0.75), hsv(12, 0.25, 0.81),
          hsv(18, 0.21, 0.87), hsv(26, 0.15, 0.92)]
VERDI = [hsv(172, 0.26, 0.66), hsv(166, 0.20, 0.76)]


class Canvas:
    """16×16 色階索引畫布，座標自動環繞（無縫）。"""

    def __init__(self, ramp, fill=4):
        self.ramp = ramp
        self.a = [[fill] * 16 for _ in range(16)]

    def set(self, x, y, v):
        self.a[y % 16][x % 16] = v

    def get(self, x, y):
        return self.a[y % 16][x % 16]

    def image(self):
        im = Image.new('RGBA', (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), self.ramp[self.a[y][x]] + (255,))
        return im


def wave(seed, cell=4):
    """可平鋪的柔和值雜訊：每 cell px 一個隨機格點（16 px 一個週期），餘弦內插 → 不規則的大塊斑，沒有條紋。"""
    rnd = random.Random(seed)
    n = 16 // cell
    g = [[rnd.random() for _ in range(n)] for _ in range(n)]

    def s_(t):
        return (1 - math.cos(math.pi * t)) / 2

    def f(x, y):
        fx, fy = (x / cell) % n, (y / cell) % n
        i, j = int(fx), int(fy)
        tx, ty = s_(fx - i), s_(fy - j)
        i1, j1 = (i + 1) % n, (j + 1) % n
        a = g[j][i] * (1 - tx) + g[j][i1] * tx
        b = g[j1][i] * (1 - tx) + g[j1][i1] * tx
        return a * (1 - ty) + b * ty
    return f


def face(cv, cells, seed, levels=(3, 4, 5), split=(0.22, 0.78), stretch=(1.0, 1.0), micro=0.55):
    """把 cells 填成平滑石面：低頻起伏量化成 3 個微差色（大塊、沒有雜點）。"""
    broad, fine = wave(seed, 8), wave(seed + 500, 2)

    def f(x, y):        # 大片柔和層次（看得到）＋ 很淡的細微差（ΔLum≈0.03，原版石英磚那種平滑）
        return 0.42 * broad(x, y) + 0.58 * fine(x, y)
    vals = sorted(f(x * stretch[0], y * stretch[1]) for x, y in cells)
    if not vals:
        return
    t1, t2 = vals[int(len(vals) * split[0])], vals[min(len(vals) - 1, int(len(vals) * split[1]))]
    for x, y in cells:
        v = f(x * stretch[0], y * stretch[1])
        cv.set(x, y, levels[0] if v < t1 else levels[1] if v < t2 else levels[2])
    # 很淡的 2 px 橫向小簇（同一個面裡相鄰兩格一起升或降一階）：原版石英磚那種細微差，不是雜點
    cs = set((x % 16, y % 16) for x, y in cells)
    rnd = random.Random(seed * 31 + 7)
    for y in range(16):
        x = rnd.randint(0, 3)
        while x < 16:
            a, b = (x, y), ((x + 1) % 16, y)
            if a in cs and b in cs and cv.get(*a) == cv.get(*b) and rnd.random() < micro:
                lv = list(levels)
                i = lv.index(cv.get(*a)) if cv.get(*a) in lv else 1
                j = i + rnd.choice((-1, 1))
                if 0 <= j < len(lv):
                    cv.set(*a, lv[j])
                    cv.set(*b, lv[j])
            x += rnd.randint(3, 5)


def clamp(v, lo=1, hi=7):
    return max(lo, min(hi, v))


def stone(cv, x0, y0, w, h, seed, off=0, vjoint=2, hjoint=1):
    """一塊方整石：右邊一列直縫、底下一列水平縫（比較深），上緣受光、下緣與右緣一階緩衝。
    off：整塊凸出（+1，亮一階）或退後（-1）。"""
    cells = [(x0 + i, y0 + j) for i in range(w - 1) for j in range(h - 1)]
    lv = (clamp(3 + off, 2, 5), clamp(4 + off, 3, 6), clamp(5 + off, 3, 6))
    face(cv, cells, seed, lv)
    for i in range(w - 1):
        cv.set(x0 + i, y0, clamp(6 + off, 5, 7))                       # 上緣受光
        if h > 3:
            cv.set(x0 + i, y0 + h - 2, clamp(lv[0] - 1, 2, 4))          # 下緣緩衝
    for j in range(1, h - 1):
        cv.set(x0, y0 + j, max(cv.get(x0, y0 + j), clamp(5 + off, 4, 6)))  # 左緣微亮（圓角）
    cv.set(x0, y0, clamp(7 + off, 6, 7) if off >= 0 else 6)             # 左上角最亮
    for j in range(h):
        cv.set(x0 + w - 1, y0 + j, vjoint)                              # 直縫
    for i in range(w):
        cv.set(x0 + i, y0 + h - 1, hjoint)                              # 水平縫（深）


# ------------------------------------------------------------------ 各張貼圖
def ashlar(variant):
    cv = Canvas(STONE)
    if variant == 0:      # 跑縫：上層一塊 16，下層錯開 8
        stone(cv, 0, 0, 16, 8, 11, 0)
        stone(cv, 8, 8, 16, 8, 12, 1)
    elif variant == 1:    # 短石：上層 16，下層 6＋10
        stone(cv, 0, 0, 16, 8, 21, 1)
        stone(cv, 5, 8, 6, 8, 22, -1)
        stone(cv, 11, 8, 10, 8, 23, 0)
    elif variant == 2:    # 一整塊大石（跨兩層）
        stone(cv, 0, 0, 16, 16, 31, 0)
    else:                 # 上層 10＋6，下層錯開
        stone(cv, 0, 0, 10, 8, 41, 0)
        stone(cv, 10, 0, 6, 8, 42, -1)
        stone(cv, 4, 8, 16, 8, 43, 1)
    return cv


def coursing(variant):
    """細層：4 層 × 4 px，石長 5~11 px；不畫上緣受光，只留下緣陰影與深水平縫（薄層疊起來的感覺）。"""
    cv = Canvas(STONE)
    rnd = random.Random(70 + variant)
    for row in range(4):
        y0 = row * 4
        x = rnd.randint(0, 15)
        start = x
        off_cycle = [0, 1, 0, -1] if variant == 0 else [1, 0, -1, 0]
        k = row
        while x < start + 16:
            w = min(rnd.choice([5, 6, 7, 8, 9, 10, 11]), start + 16 - x)
            if start + 16 - x - w < 4:
                w = start + 16 - x
            off = off_cycle[k % 4]
            k += 1
            lv = (clamp(3 + off, 2, 5), clamp(4 + off, 3, 6), clamp(5 + off, 3, 6))
            face(cv, [(x + i, y0 + j) for i in range(w - 1) for j in range(2)], 80 + row * 7 + x, lv, stretch=(0.5, 1))
            for i in range(w - 1):
                cv.set(x + i, y0 + 2, clamp(lv[0] - 1, 2, 4))
            for j in range(3):
                cv.set(x + w - 1, y0 + j, 2)
            for i in range(w):
                cv.set(x + i, y0 + 3, 1)
            x += w
    return cv


def smooth(variant):
    """平滑面：smooth_stone 式的一整塊平石板，只有很淡的 1 px 斜面框（上左亮、下右暗），裡面是大片柔和的微差。"""
    cv = Canvas(STONE)
    cells = [(x, y) for x in range(1, 15) for y in range(1, 15)]
    face(cv, cells, 90 + variant, (3, 4, 5), split=(0.28, 0.72), micro=0.75)
    f = wave(95 + variant, 8)
    for x, y in cells:                       # 大片的明暗起伏再多一階（不加雜點）
        v = f(x, y)
        if v > 0.70 and cv.get(x, y) == 5:
            cv.set(x, y, 6)
        if v < 0.28 and cv.get(x, y) == 3:
            cv.set(x, y, 2)
    for i in range(16):
        cv.set(i, 0, 7)
        cv.set(0, i, 6)
        cv.set(i, 15, 1)
        cv.set(15, i, 2)
    cv.set(0, 15, 3)
    cv.set(15, 0, 5)
    return cv


def cornice():
    """簷口側面（上 → 下）：頂線、反曲線腳、滴水下的陰影、齒飾、珠線、楣帶。"""
    cv = Canvas(STONE)
    rows = {0: 7, 1: 6, 2: 5, 3: 4, 4: 0, 5: 1, 9: 2, 10: 6, 11: 3, 15: 2}
    for y, v in rows.items():
        for x in range(16):
            cv.set(x, y, v)
    for x in range(16):                     # 齒飾：3 寬 1 縫
        gap = x % 4 == 3
        cv.set(x, 6, 1 if gap else 5)
        cv.set(x, 7, 1 if gap else 4)
        cv.set(x, 8, 1 if gap else 3)
    face(cv, [(x, y) for x in range(16) for y in range(12, 15)], 101, (3, 4, 5), stretch=(0.5, 1))
    for x in range(16):                     # 反曲線腳上一點起伏（不要一條條死平）
        if wave(102)(x, 2) > 0.65:
            cv.set(x, 2, 6)
        if wave(103)(x, 3) > 0.7:
            cv.set(x, 3, 3)
    return cv


def pilaster_side():
    """壁柱側面（柱軸直向）：兩側稜線、兩道淺溝槽、直向柔和斑。"""
    cv = Canvas(STONE)
    face(cv, [(x, y) for x in range(2, 14) for y in range(16)], 111, (3, 4, 5), stretch=(1, 0.35))
    for y in range(16):
        cv.set(0, y, 2)
        cv.set(1, y, 6)
        cv.set(14, y, 2)
        cv.set(15, y, 1)
        cv.set(5, y, 2)
        cv.set(6, y, 5)
        cv.set(9, y, 2)
        cv.set(10, y, 5)
    return cv


def pilaster_top():
    cv = Canvas(STONE)
    face(cv, [(x, y) for x in range(16) for y in range(16)], 121, (3, 4, 5))
    for y in range(16):                      # 柱頂左右對稱（磨平的柱頭）
        for x in range(8, 16):
            cv.set(x, y, cv.get(15 - x, y))
    for i in range(16):
        for (x, y) in ((i, 0), (0, i)):
            cv.set(x, y, 6)
        for (x, y) in ((i, 15), (15, i)):
            cv.set(x, y, 1)
    for i in range(3, 13):
        for (x, y) in ((i, 3), (3, i)):
            cv.set(x, y, 2)
        for (x, y) in ((i, 12), (12, i)):
            cv.set(x, y, 5)
    for i in range(6, 10):
        for (x, y) in ((i, 6), (6, i)):
            cv.set(x, y, 6)
        for (x, y) in ((i, 9), (9, i)):
            cv.set(x, y, 2)
    return cv


def voussoir():
    """拱石側面（柱軸直向＝拱圈走的方向）：左右是拱圈的內外緣，兩塊楔形石之間的接縫左右錯一格（扇形）。"""
    cv = Canvas(STONE)
    for k, (y0, seed) in enumerate(((0, 131), (8, 132))):
        off = 1 if k == 0 else 0
        lv = (clamp(3 + off, 2, 5), clamp(4 + off, 3, 6), clamp(5 + off, 3, 6))
        face(cv, [(x, y0 + j) for x in range(2, 14) for j in range(8)], seed, lv, stretch=(1, 0.6))
    for half, dy in ((range(2, 8), 0), (range(8, 14), 1)):
        for x in half:
            for jy in (7, 15):
                y = jy + dy
                cv.set(x, y, 0)                                    # 楔形接縫（左右錯一格）
                cv.set(x, y + 1, clamp(cv.get(x, y + 1) + 2, 5, 7))  # 接縫下方的石塊上緣受光
                cv.set(x, y - 1, 2)                                # 接縫上方緩衝
    for y in range(16):
        cv.set(0, y, 1)                                            # 拱圈外緣（凸出來的拱圈邊）
        cv.set(1, y, 6)
        cv.set(14, y, 2)
        cv.set(15, y, 1)
    return cv


def keystone():
    """拱心石（拱圈橫向）：上下是拱圈內外緣，中間一塊上寬下窄的梯形石，比兩旁的拱石凸出（亮一階）。"""
    cv = Canvas(STONE)
    face(cv, [(x, y) for x in range(16) for y in range(2, 14)], 141, (3, 4, 5), stretch=(0.6, 1))
    for x in range(16):
        cv.set(x, 0, 1)
        cv.set(x, 1, 6)
        cv.set(x, 14, 2)
        cv.set(x, 15, 1)
    body = []
    for y in range(1, 15):
        t = (y - 1) / 13.0
        body += [(x, y) for x in range(round(2 + 2.5 * t), round(13 - 2.5 * t) + 1)]
    face(cv, body, 142, (4, 5, 6), split=(0.3, 0.7), micro=0.8)
    for y in range(1, 15):
        t = (y - 1) / 13.0
        left = round(2 + 2.5 * t)
        right = round(13 - 2.5 * t)
        cv.set(left - 1, y, 0)                                    # 梯形兩側的接縫
        cv.set(right + 1, y, 0)
        cv.set(left, y, 7 if y < 8 else 6)                        # 左側受光
        cv.set(right, y, 3)                                       # 右側背光
    for x in range(3, 13):
        cv.set(x, 1, 7)
    return cv


# 淡銅帶（2026-12-13 審查：原本像橘粉雜點，改成 SR2 那種平滑金屬帶）：本體只用 3 個很近的中間調（ΔV≈0.025）
# 做橫向拉絲，上緣一道亮線、下緣一道陰影線；不再有斑點、鉚釘、銅綠。
BAND = [hsv(350, .32, .55), hsv(356, .30, .63), hsv(4, .27, .715), hsv(7, .26, .74), hsv(10, .25, .765),
        hsv(16, .21, .85), hsv(24, .15, .92)]


def band_rows(rnd, width, seams=(), shift=0):
    """銅帶一條（16 列）的色階索引：rows[y][x]。拉絲：相鄰兩列交替 3／4，偶爾一段 4~12 px 的 2 或 4。"""
    rows = [[3] * width for _ in range(16)]
    for x in range(width):
        rows[0][x], rows[1][x], rows[2][x] = 6, 5, 4          # 上緣亮線
        rows[13][x], rows[14][x], rows[15][x] = 2, 1, 0       # 下緣陰影線
    for y in range(3, 13):
        base_v = 3 if (y + shift) % 2 else 4
        x = 0
        row = rows[y]
        for i in range(width):
            row[i] = base_v
        while x < width:
            run = rnd.randint(4, 12)
            if rnd.random() < 0.35:
                v = 2 if base_v == 3 else 3 if rnd.random() < 0.5 else 2
                for i in range(x, min(width, x + run)):
                    row[i] = v
            x += run + rnd.randint(3, 10)
    for sx in seams:                                            # 銅板接縫：一道暗線＋右邊一道受光
        for y in range(3, 13):
            rows[y][sx % width] = 1
            rows[y][(sx + 1) % width] = 5
    return rows


def copper_band():
    cv = Canvas(BAND, fill=3)
    rows = band_rows(random.Random(151), 16, seams=(7,))
    for y in range(16):
        for x in range(16):
            cv.set(x, y, rows[y][x])
    return cv


def copper_top():
    """銅帶頂面：cut_copper 式四片 8×8 銅板，每片上左亮、下右暗。"""
    cv = Canvas(COPPER + VERDI, fill=3)
    for px in (0, 8):
        for py in (0, 8):
            cells = [(px + x, py + y) for x in range(1, 7) for y in range(1, 7)]
            face(cv, cells, 161 + px + py, (2, 3, 4), split=(0.3, 0.7))
            for i in range(8):
                cv.set(px + i, py, 4)
                cv.set(px, py + i, 4)
                cv.set(px + i, py + 7, 1)
                cv.set(px + 7, py + i, 1)
            cv.set(px, py, 5)
            cv.set(px + 7, py, 3)
            cv.set(px, py + 7, 2)
    return cv


TEXTURES = {
    'ashlar': ashlar(0), 'coursing': coursing(0), 'smooth': smooth(7),
    'cornice': cornice(),
    'pilaster': pilaster_side(), 'pilaster_top': pilaster_top(),
    'voussoir': voussoir(),
    'keystone': keystone(),
    'copper_band': copper_band(), 'copper_band_top': copper_top(),
}

# ------------------------------------------------------------------ 方塊 JSON
FAMILIES = {'ashlar': [''], 'coursing': [''], 'smooth': ['']}   # 整塊方塊的 blockstate 由 paint_sky_stone_ctm.py 改成連接＋隨機
B = 'mcslime:block/'


def family_files(name, variants):
    n, t = P + name, B + P + name
    out = {}
    for v in variants:
        out[f'models/block/{n}{v}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': t + v}}
    out[f'blockstates/{n}.json'] = {'variants': {'': {'model': B + n}}}
    tex3 = {'bottom': t, 'top': t, 'side': t}
    out[f'models/block/{n}_slab.json'] = {'parent': 'minecraft:block/slab', 'textures': tex3}
    out[f'models/block/{n}_slab_top.json'] = {'parent': 'minecraft:block/slab_top', 'textures': tex3}
    for s in ('', '_inner', '_outer'):
        out[f'models/block/{n}_stairs{s}.json'] = {'parent': f'minecraft:block/{"stairs" if not s else s[1:] + "_stairs"}',
                                                   'textures': tex3}
    for s, parent in (('_post', 'template_wall_post'), ('_side', 'template_wall_side'),
                      ('_side_tall', 'template_wall_side_tall'), ('_inventory', 'wall_inventory')):
        out[f'models/block/{n}_wall{s}.json'] = {'parent': f'minecraft:block/{parent}', 'textures': {'wall': t}}
    # 階梯、半磚、牆的 blockstate 照原版產生
    out[f'blockstates/{n}_slab.json'] = {'variants': {'type=bottom': {'model': B + n + '_slab'},
                                                      'type=top': {'model': B + n + '_slab_top'},
                                                      'type=double': {'model': B + n}}}
    out[f'blockstates/{n}_stairs.json'] = stairs_state(B + n + '_stairs')
    out[f'blockstates/{n}_wall.json'] = wall_state(B + n + '_wall')
    for suffix, model in (('', n), ('_slab', n + '_slab'), ('_stairs', n + '_stairs'), ('_wall', n + '_wall_inventory')):
        out[f'items/{n}{suffix}.json'] = {'model': {'type': 'minecraft:model', 'model': B + model}}
    return out


def stairs_state(m):
    """原版 stairs blockstate（facing × half × shape）。"""
    yrot = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
    v = {}
    for facing, fy in yrot.items():
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                model = m + ('' if shape == 'straight' else '_' + shape.split('_')[0])
                y = fy
                if half == 'bottom' and shape.endswith('left'):
                    y = (fy + 270) % 360
                if half == 'top' and shape.endswith('right'):
                    y = (fy + 90) % 360
                e = {'model': model}
                if half == 'top':
                    e['x'] = 180
                if y:
                    e['y'] = y
                if half == 'top' or y:
                    e['uvlock'] = True
                v[f'facing={facing},half={half},shape={shape}'] = e
    return {'variants': v}


def wall_state(m):
    parts = [{'when': {'up': 'true'}, 'apply': {'model': m + '_post'}}]
    for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for h, suffix in (('low', '_side'), ('tall', '_side_tall')):
            a = {'model': m + suffix, 'uvlock': True}
            if y:
                a['y'] = y
            else:
                a.pop('uvlock')
            parts.append({'when': {d: h}, 'apply': a})
    return {'multipart': parts}


def column_files(name, side, end):
    n = P + name
    return {f'models/block/{n}.json': {'parent': 'minecraft:block/cube_column', 'textures': {'side': B + P + side, 'end': B + P + end}},
            f'blockstates/{n}.json': {'variants': {'': {'model': B + n}}},
            f'items/{n}.json': {'model': {'type': 'minecraft:model', 'model': B + n}}}


def pillar_files(name, side, end):
    n = P + name
    tex = {'side': B + P + side, 'end': B + P + end}
    return {f'models/block/{n}.json': {'parent': 'minecraft:block/cube_column', 'textures': tex},
            f'models/block/{n}_horizontal.json': {'parent': 'minecraft:block/cube_column_horizontal', 'textures': tex},
            f'blockstates/{n}.json': {'variants': {
                'axis=x': {'model': B + n + '_horizontal', 'x': 90, 'y': 90},
                'axis=y': {'model': B + n},
                'axis=z': {'model': B + n + '_horizontal', 'x': 90}}},
            f'items/{n}.json': {'model': {'type': 'minecraft:model', 'model': B + n}}}


def json_files():
    out = {}
    for name, variants in FAMILIES.items():
        out.update(family_files(name, variants))
    out.update(column_files('cornice', 'cornice', 'smooth'))
    out.update(column_files('keystone', 'keystone', 'smooth'))
    out.update(column_files('copper_band', 'copper_band', 'copper_band_top'))
    out.update(pillar_files('pilaster', 'pilaster', 'pilaster_top'))
    out.update(pillar_files('voussoir', 'voussoir', 'smooth'))
    return out


# ------------------------------------------------------------------ 預覽
def tile3(im, scale=8):
    t = Image.new('RGBA', (48, 48))
    for i in range(3):
        for j in range(3):
            t.paste(im, (i * 16, j * 16))
    return t.resize((48 * scale, 48 * scale), Image.NEAREST)


def test_wall(ctm, imgs, cols=21, rows=12, x0=-10):
    """遊戲裡 review_sky_stone 那面測試牆的正面（南面），用和遊戲相同的取塊與雜湊。"""
    big = {k: v for k, v in ctm.items()}
    g = 64
    grid = {}
    for x in range(x0, x0 + cols):
        for r in range(rows):
            grid[x, r] = 'coursing' if r < 2 else 'copper_band' if r == 7 else 'cornice' if r == 10 else 'smooth' if r == 11 else 'ashlar'
    for px in (-10, 0, 10):
        for r in range(2, 10):
            if r != 7:
                grid[px, r] = 'pilaster'
    recess = set()
    for cx in (-5, 5):
        cy = 5
        for dx in range(-3, 4):
            for r in range(2, 9):
                dy = r - cy
                if dy < 0:
                    ring, inside = abs(dx) == 3, abs(dx) < 3
                else:
                    d = math.hypot(dx, dy)
                    ring, inside = abs(d - 3) < 0.5, d < 2.5
                if ring:
                    grid[cx + dx, r] = 'keystone' if dx == 0 else ('voussoir' if abs(dx) > dy else 'voussoir_x')
                elif inside:
                    grid[cx + dx, r] = 'smooth'
                    recess.add((cx + dx, r))

    def at(x, y):
        k = grid.get((x, y - g))
        if k is None:
            return None
        if k in big:
            return big[k]
        if k == 'voussoir_x':
            return rot90(imgs['voussoir'])
        return imgs[k]
    from paint_sky_stone_ctm import wall
    im = wall(at, cols, rows, x0=x0, y_top=g + rows - 1)
    for (x, r) in recess:                    # 盲拱內退一格：暗一點
        c, rr = x - x0, rows - 1 - r
        box = (c * 16, rr * 16, c * 16 + 16, rr * 16 + 16)
        im.paste(Image.eval(im.crop(box).convert('RGB'), lambda v: int(v * 0.86)).convert('RGBA'), box)
    return im


def rot90(im):
    return im.transpose(Image.Transpose.ROTATE_90)


def preview(imgs, ctm):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    names = list(imgs)
    cols = 5
    cell = 48 * 4 + 24
    sheet = Image.new('RGB', (cols * cell, ((len(names) + cols - 1) // cols) * cell), (30, 30, 36))
    d = ImageDraw.Draw(sheet)
    for k, n in enumerate(names):
        x, y = (k % cols) * cell, (k // cols) * cell
        sheet.paste(tile3(imgs[n], 4).convert('RGB'), (x + 4, y + 20))
        d.text((x + 4, y + 4), P + n, fill=(230, 230, 230))
    sheet.save(PREVIEW / 'sky_stone_tiles.png')
    test_wall(ctm, imgs).resize((21 * 16 * 3, 12 * 16 * 3), Image.NEAREST).save(PREVIEW / 'sky_stone_wall.png')


def write_png(path, im):
    if path.name.startswith('labyrinth_sky_copper_band'):      # 2026-12-25 起由 labyrinth/build_sky_bronze.py 畫，這裡不再寫
        return
    if DRY:
        return
    if path.exists():
        dst = BACKUP / path.relative_to(RES)
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)
    im.save(path)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    import paint_sky_stone_ctm as ctm_mod
    imgs = {n: cv.image() for n, cv in TEXTURES.items()}
    ctm_sets, ctm_tex, ctm_files = ctm_mod.build()
    import paint_sky_stone_arch as arch_mod
    arch_tex, arch_files = arch_mod.build()
    ctm_tex.update({k: v.image() for k, v in arch_tex.items()})
    ctm_files.update(arch_files)
    preview(imgs, ctm_sets)
    for n, im in {**imgs, **ctm_tex}.items():
        write_png(TEX / f'{P}{n}.png', im)
    files = json_files()
    files.update(ctm_files)
    for rel, data in files.items():
        p = RES / rel
        if not DRY:
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(json.dumps(data, indent=2, ensure_ascii=False) + chr(10), encoding='utf-8')
    print(f'{"（試跑）" if DRY else "寫入"} 貼圖 {len(imgs) + len(ctm_tex)} 張、JSON {len(files)} 個；預覽 {PREVIEW}')


if __name__ == '__main__':
    main()
