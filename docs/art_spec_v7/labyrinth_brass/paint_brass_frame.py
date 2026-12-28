#!/usr/bin/env python3
"""Labyrinth 共用銅框方塊（2026-12-14）：貼圖、模型、blockstate、物品定義一次產生。

用法（在 worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_brass/paint_brass_frame.py

====================================================================== 繪製前設定卡（Step 0 Material Brief）
1. 這是什麼：Grey Labyrinth / Strand 外庭的建築金屬件——神殿圓門的銅框（SR2 ALl5YeG1MZw t=2037）、
   高塔與廣場石柱的銅箍（t=2040、2062）、風車葉片的銅邊（t=2159）。加工建材，不是礦物。
   環境：Strand 外庭白天強光、粉紫灰石牆；銅件是石頭上唯一暖色的金屬線條，要和石牆拉開色相。
2. 物理特性：鑄造後打磨的黃銅＋古銅，硬、光滑、高反光。明度策略＝金屬：高對比、亮暗緊鄰；
   光澤條沿零件長軸（箍沿圓周、框沿弧線、方塊做橫向拉絲）。凹處和下緣積一點綠鏽（銅綠），面積很小。
3. 現實參照：(a) 船用黃銅舷窗框（porthole）——圓框外緣厚、中間一道亮脊、內緣一道陰影溝，再一圈較細的內環；
   (b) 古銅建築包邊（bronze cladding）——暖金黃亮面、紅褐暗部，接縫與下緣有藍綠銅鏽。
   SR2 量到的顏色（只取暖色像素）：暗部 #66462d–#76514b（H 8–26 S 36–56 V 40–46）、
   中間 #885f4d–#ab9176（H 18–31 V 53–67）、亮部 #c58d6a–#f6d4a6（H 23–41 S 33–46 V 77–96）、
   最亮 #ffe3a7（H 41 S 35）。石柱的箍偏紅銅（H 6–22），塔箍與穹頂肋偏黃銅（H 26–41）。→ 色相 8°（暗）～43°（最亮），不是純金黃。
4. 原版基準：block/gold_block.png（1 px 斜面外框：上左亮、下右暗；9 色、ΔLum 0.39 的金屬對比）＋
   block/exposed_cut_copper.png（氧化的綠灰點只佔幾格，嵌在暗縫旁）。
   結構改造：gold_block 的 45° 斜光條改成沿長軸的橫向拉絲；圓框不畫方塊外框，改畫徑向輪廓（外緣、亮脊、溝、內環）。

組成（全部 16 texel／格，元素整數座標，一律「背面貼牆」：零件貼在格子的背面，深 4 px）：
- labyrinth_brass_block（整格）＋ _slab / _stairs / _wall
- labyrinth_brass_band：4 px 深的帶，寬度 width 4～14 px（v2）：放置時量出它包住的塔／柱的直徑，取同直徑紋章框的框寬
  （BrassRingMath.RING_WIDTH，和圓框同一張表），正面剖面也和圓框同一套（< 7 px 用一般框的剖面，≥ 7 px 用紋章框的分層）。，facing（6 向，正面朝向）× turn（0 下緣、1 左緣、2 上緣、3 右緣，沿哪一邊貼齊）
  × shape（straight / inner_left / inner_right / outer_left / outer_right，和樓梯同名，給圓塔箍的內外轉角）
- labyrinth_brass_ring_d2…d5：直徑 2～5 格的圓框，每格一個 cell（只列有銅的格子），facing 6 向。
  圓用 1 px 格的整數判斷（和 Java 的 BrassRingMath.inRing 同一個公式），所以圓框在遊戲裡就是像素圓。
  d2 的四格剛好是半徑 1 格的 1/4 圓角（4 px 寬）。
- labyrinth_brass_edge：所有零件側面／頂面共用的橫向拉絲（v2 從 band 貼圖拆出來，band 正面要 8 列）。

v2（2026-12-15，使用者看過 #136 對照圖後「三項都改」）：
- 銅箍加粗，寬度跟著包住的塔／柱直徑走，和同直徑的紋章框一樣寬、一樣的剖面（使用者：「銅箍的寬度與紋章框的寬度要同步，
  會自己偵測直徑變化」）。照 SR2 t=2062 柱箍：塔越粗箍越寬。
- 銅方塊拿掉 gold_block 的 45° 斜光條和四邊斜面框：改成橫向拉絲＋上 1/3 一道橫亮帶，左右無框，
  橫向拼接成連續的銅板（SR2 銅件的亮面沿長軸走，不是斜的；原本拼起來像木箱）。
- 紋章框（d ≥ 6）拿掉珠串：中間的凹槽改成平滑的同心溝，溝中一道細亮圈（SR2 t=2037 神殿門框是 2～3 道平滑圈），
  鉚釘減半。厚度表不變（BrassRingMath.depth 不用改）。
"""
from __future__ import annotations

import colorsys
import json
import random
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.stdout.reconfigure(encoding="utf-8")

A = Path('src/main/resources/assets/mcslime')
TEX = A / 'textures/block'
ITEX = A / 'textures/item'
MODELS = A / 'models/block'
STATES = A / 'blockstates'
ITEMS = A / 'items'
BACKUP = Path('.texture_backups/2026-12-15_labyrinth_brass_v2')
PREVIEW = Path('build/previews')
NS = 'mcslime'


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, s / 100, v / 100)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


# ---------------------------------------------------------------- palette（暗→亮，色相 8°→43°，暗部往紅、亮部往黃，不到純金黃）
B0 = hsv(6, 70, 25)     # 最深：古銅縫
B1 = hsv(12, 66, 37)    # 暗部（紅銅褐）
B2 = hsv(19, 62, 50)    # 次暗
B3 = hsv(26, 60, 64)    # 固有色
B3b = hsv(28, 58, 68)   # 固有色微差（拉絲）
B4 = hsv(32, 55, 78)    # 亮部
B4b = hsv(34, 52, 82)   # 亮部微差
B5 = hsv(38, 44, 90)    # 亮脊
B6 = hsv(45, 28, 97)    # 高光（淡金白）
P0 = hsv(168, 36, 46)   # 銅綠（暗）
P1 = hsv(162, 28, 62)   # 銅綠（亮）
RAMP = [B0, B1, B2, B3, B4, B5, B6]


def step(c, k):
    """沿主色階移動 k 階（微差色先歸回所屬主色）。"""
    base = {B3b: B3, B4b: B4}.get(c, c)
    if base not in RAMP:
        return c
    i = max(0, min(len(RAMP) - 1, RAMP.index(base) + k))
    return RAMP[i]


# ---------------------------------------------------------------- 小工具
written: list[Path] = []


def backup_then(path: Path):
    if path.exists():
        dst = BACKUP / path
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)


WRITE = '--write' in sys.argv     # 預設只出預覽到 build/previews；加 --write 才寫入資源


def moved(path: Path) -> bool:
    """圓框和直段的貼圖、模型、圖示從 2026-12-25 起由 labyrinth/build_sky_bronze.py 產生（真的圓、淡青銅），這裡不再寫。
    整塊、半磚、樓梯、牆從 2026-12-29 起由 labyrinth/bronze_set/build_bronze_blocks.py 產生（通用淡青銅），這裡也不再寫。"""
    if path.name.startswith(('labyrinth_brass_block', 'labyrinth_brass_slab', 'labyrinth_brass_stairs', 'labyrinth_brass_wall')) and path.parent.name in ('block', 'blockstates'):
        return True
    return path.name.startswith(('labyrinth_brass_ring_d', 'labyrinth_brass_band_w')) and (path.suffix == '.png' or path.parent.name in ('brass_ring', 'brass_band'))


def save_png(im: Image.Image, path: Path):
    if not WRITE or moved(path):
        return
    backup_then(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    im.save(path)
    written.append(path)


def save_json(obj, path: Path):
    if not WRITE or moved(path):
        return
    backup_then(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(obj, dict) and len(obj.get('elements', ())) > 8:
        # 圓框格子模型元素多：每個元素一行（d17 的斜角格有上百個元素，indent=2 會變成數千行）
        head = {k: v for k, v in obj.items() if k != 'elements'}
        text = json.dumps(head, indent=2, ensure_ascii=False)[:-1].rstrip() + ',\n  "elements": [\n'
        text += ',\n'.join('    ' + json.dumps(e, ensure_ascii=False, separators=(',', ':')) for e in obj['elements'])
        text += '\n  ]\n}\n'
        json.loads(text)
    else:
        text = json.dumps(obj, indent=2, ensure_ascii=False) + '\n'
    path.write_text(text, encoding='utf-8')
    written.append(path)


def canvas(w, h, fill=B3):
    return Image.new('RGBA', (w, h), fill)


def streaks(px, rng, x0, x1, y0, y1, colors, n, lmin=2, lmax=6):
    """橫向拉絲：長 lmin..lmax 的 1 px 橫條（金屬沿長軸的異向光澤）。"""
    for _ in range(n):
        y = rng.randrange(y0, y1)
        ln = rng.randint(lmin, lmax)
        x = rng.randrange(x0, x1)
        c = rng.choice(colors)
        for i in range(ln):
            xx = x + i
            if x0 <= xx < x1:
                px[xx, y] = c


# ================================================================= textures
def paint_block() -> Image.Image:
    """整格銅板（v2）：平滑的縱向明暗（上亮下暗，金屬面），上 1/3 一道橫向亮脊（高光短條），
    拉絲只用同階微差（B3/B3b、B4/B4b），不放深色條紋，免得變成木紋；左右不畫框，橫向拼接成連續的銅板。
    上緣 1 px 亮邊、下緣 1 px 暗邊，下緣兩點銅綠。"""
    rng = random.Random(9101)
    rows = [B4b, B4, B5, B5, B4, B4b, B3b, B3, B3, B3b, B3, B3, B3b, B3, B2, B2]
    im = canvas(16, 16, B3)
    px = im.load()
    for y, c in enumerate(rows):
        for x in range(16):
            px[x, y] = c
    micro = {B4: B4b, B4b: B4, B3: B3b, B3b: B3, B2: B3, B5: B4b}   # 同階微差，不放深色條
    for y in (1, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14):
        for _ in range(2 if y in (4, 7, 8, 11, 13) else 1):
            x = rng.randrange(16)
            for i in range(rng.randint(3, 6)):
                px[(x + i) % 16, y] = micro[rows[y]]
    # 打散長條：1~2 px 的同階微差點（拉絲的斷點）
    for _ in range(48):
        x, y = rng.randrange(16), rng.randrange(1, 15)
        c = micro[rows[y]]
        for i in range(rng.randint(1, 2)):
            px[(x + i) % 16, y] = c
    for (x, ln) in [(3, 3), (11, 2)]:
        for i in range(ln):
            px[x + i, 2] = B6
    for (x, y) in [(5, 15), (6, 15), (12, 15)]:
        px[x, y] = P0
    px[6, 14] = P1
    return im


def band_profile(w: int) -> list:
    """銅箍正面由上（外）往下（內）的剖面，和同寬的圓框一致：< 7 px 用一般框的 PROFILE（補到 w 列），
    ≥ 7 px 用紋章框的分層（外階、凸脊、平滑溝＋細亮圈、內唇、內階），即 paint_crest 在正上方（亮面）的那一條。"""
    if w < 7:
        return list(PROFILE[max(4, min(6, w))])[:w]
    R, L, h = crest_rows(w)
    out = []
    for k in range(w):
        if k == 0:
            c = B2
        elif k <= R - 1:
            c = B5
        elif k == R:
            c = B4b
        elif k == w - 1:
            c = B1
        elif k >= w - 1 - L:
            c = B4 if k == w - 1 - L else B3
        else:
            j = k - (R + 1)
            mid = h // 2
            if j == 0:
                c = B1 if h >= 5 else B2
            elif j == mid:
                c = B5
            elif j == mid + 1 and h >= 6:
                c = B4
            else:
                c = B3 if j < mid else B3b
        out.append(c)
    return out


def paint_band(w: int = 8) -> Image.Image:
    """band 貼圖（v2）：第 0~w-1 列＝帶子正面的剖面（band_profile），亮脊上幾段高光、固有色列上同階微差拉絲，
    溝底幾點銅綠；其餘列填固有色（mipmap 安全）。"""
    rng = random.Random(9102 + w)
    prof = band_profile(w)
    im = canvas(16, 16, B3)
    px = im.load()
    for y, c in enumerate(prof):
        for x in range(16):
            px[x, y] = c
    hi = [y for y, c in enumerate(prof) if c is B5]
    for y in hi[:1]:
        for x in (2, 3, 4, 10, 11):
            px[x, y] = B6
    micro = {B4: B4b, B4b: B4, B3: B3b, B3b: B3}
    for y, c in enumerate(prof):
        if c in micro:
            x = rng.randrange(16)
            for i in range(rng.randint(4, 7)):
                px[(x + i) % 16, y] = micro[c]
    low = max((y for y, c in enumerate(prof) if c in (B3, B3b)), default=w - 2)
    for x in (13, 14):
        px[x, low] = P0
    return im


def paint_edge() -> Image.Image:
    """側面／頂面共用的銅（16×16）：上亮下暗的平滑漸層（每 8 列一組），同階微差拉絲與一段亮條，不放深色條紋。"""
    rng = random.Random(9103)
    im = canvas(16, 16, B3)
    px = im.load()
    grp = [B4, B4b, B3b, B3, B3, B3b, B3, B2]
    micro = {B4: B4b, B4b: B4, B3: B3b, B3b: B3, B2: B3}
    for g in range(2):
        for dy, c in enumerate(grp):
            y = g * 8 + dy
            for x in range(16):
                px[x, y] = c
            if dy in (1, 3, 4, 6):
                x0 = rng.randrange(16)
                for i in range(rng.randint(4, 7)):
                    px[(x0 + i) % 16, y] = micro[c]
        x0 = rng.randrange(16)
        for i in range(5):
            px[(x0 + i) % 16, g * 8] = B5
        px[(x0 + 2) % 16, g * 8] = B6
    return im


# ---------------------------------------------------------------- 圓框（Java BrassRingMath.inRing 同一個公式）
RING_W = {2: 4, 3: 4, 4: 5, 5: 6, 6: 7, 7: 8, 8: 8, 9: 9, 11: 10, 13: 11, 15: 12, 17: 14}
SIZES = tuple(RING_W)   # 要更大的框：在這裡加一個直徑：框寬（Java BrassRingMath.RING_WIDTH 同步），其餘自動
CREST = 6          # 直徑 ≥ 6：紋章框（三層浮雕＋卷草溝＋鉚釘），配漩渦紋章（labyrinth_swirl_medallion）的層疊浮雕


def crest_rows(w):
    """紋章框的分層（由外往內的列數）：外階 1、凸脊 R、珠串帶 h、內唇 L、內階 1。框寬 ≥ 12 時凸脊 3 列、內唇 2 列。"""
    R, L = (3, 2) if w >= 12 else (2, 1)
    return R, L, w - R - L - 2


def relief(d, gx, gy):
    """像素的厚度（px，離牆）。d2～d5 一律 4；紋章框：外階 3、外緣凸脊 5、珠串帶 4、內唇 5、內階 3。
    Java BrassRingMath.depth 同一張表。"""
    if d < CREST:
        return 4
    w = RING_W[d]
    R, L, h = crest_rows(w)
    k = ring_depth(d, gx, gy)
    if k == 0 or k == w - 1:
        return 3
    if 1 <= k <= R or w - 1 - L <= k <= w - 2:
        return 5
    return 4


def in_ring(d: int, gx: int, gy: int) -> bool:
    """d 格直徑的圓框，像素 (gx, gy)（0..16d-1，原點左下）是否有銅。整數運算：像素中心到圓心的距離平方（單位 1/2 px）。"""
    r = 8 * d
    w = RING_W[d]
    dx = 2 * gx + 1 - 2 * r
    dy = 2 * gy + 1 - 2 * r
    q = dx * dx + dy * dy
    return (2 * (r - w)) ** 2 <= q < (2 * r) ** 2


def ring_depth(d, gx, gy):
    """像素在框寬方向的位置：0＝最外圈 … w-1＝最內圈。"""
    r = 8 * d
    w = RING_W[d]
    dx = gx + 0.5 - r
    dy = gy + 0.5 - r
    dist = (dx * dx + dy * dy) ** 0.5
    return max(0, min(w - 1, int(r - dist)))


PROFILE = {
    4: [B2, B5, B3, B1],
    5: [B2, B5, B4, B1, B4],
    6: [B2, B5, B4, B3, B1, B4],
}


def tex_size(d):
    n = 16 * d
    p = 16
    while p < n:
        p *= 2
    return p


def paint_ring(d: int) -> Image.Image:
    """徑向輪廓（外緣次暗、亮脊、中間、溝、內環），再依角度做左上亮右下暗的 ±1 階，亮脊上加沿圓周的高光條，下方內緣幾點銅綠。"""
    import math
    rng = random.Random(9200 + d)
    n = 16 * d
    size = tex_size(d)
    w = RING_W[d]
    prof = PROFILE[w]
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    px = im.load()
    r = 8 * d
    for gy in range(n):
        for gx in range(n):
            if not in_ring(d, gx, gy):
                continue
            k = ring_depth(d, gx, gy)
            c = prof[k]
            ang = math.degrees(math.atan2(gy + 0.5 - r, gx + 0.5 - r)) % 360   # 0=右，90=上
            lit = math.cos(math.radians(ang - 135))                          # 左上 +1，右下 -1
            if c is not B5 and c is not B1:
                if lit > 0.55:
                    c = step(c, 1)
                elif lit < -0.55:
                    c = step(c, -1)
            elif c is B5:
                if lit < -0.6:
                    c = B4b
                elif 105 <= ang <= 165 or 290 <= ang <= 310:
                    c = B6
            # 微差：固有色帶沿圓周交替（像拉絲）
            if c is B3 and int(ang / 9) % 3 == 0:
                c = B3b
            if c is B4 and int(ang / 11) % 3 == 1:
                c = B4b
            px[gx, n - 1 - gy] = c
    # 銅綠：下方（角度 235~305）最內圈與溝旁，幾個 2 px 小簇
    for _ in range(3 + d):
        a = math.radians(rng.uniform(235, 305))
        rr = r - w + 0.7
        gx = int(r + rr * math.cos(a))
        gy = int(r + rr * math.sin(a))
        for (ox, oy) in [(0, 0), (1, 0)]:
            xx, yy = gx + ox, gy + oy
            if 0 <= xx < n and 0 <= yy < n and in_ring(d, xx, yy):
                px[xx, n - 1 - yy] = P0 if ox == 0 else P1
    # mipmap 安全：框外的透明像素填成最近的框色（不讓遠處邊緣變黑）
    fill_outside(im, n)
    return im


def paint_crest(d: int) -> Image.Image:
    """紋章框（d ≥ 6）：像漩渦紋章那樣的層疊浮雕。外階（次暗）→ 外緣凸脊（亮脊＋鉚釘）→ 下凹的珠串帶
    （沿圓周的珠子，下半圈刻痕裡積銅綠，接紋章的綠）→ 內唇凸脊 → 內階（暗）。左上亮、右下暗 ±1 階。
    分層、珠距、鉚釘數與大小都跟著框寬和圓周放大（d6～d9 與第一版逐像素相同）。"""
    import math
    n = 16 * d
    size = tex_size(d)
    w = RING_W[d]
    R, L, h = crest_rows(w)
    r = 8 * d
    rmid = r - (R + 1) - h / 2
    P = 5 if h <= 4 else 7                                     # 珠距（含 1 px 刻痕）
    beads = [B4, B3b, B3, B2] if P == 5 else [B4, B4, B3b, B3, B3, B2]
    wide = h >= 6                                              # 寬帶：珠子上下各一列收邊，看起來是圓珠不是梯級
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    px = im.load()
    for gy in range(n):
        for gx in range(n):
            if not in_ring(d, gx, gy):
                continue
            k = ring_depth(d, gx, gy)
            ang_r = math.atan2(gy + 0.5 - r, gx + 0.5 - r)
            ang = math.degrees(ang_r) % 360
            lit = math.cos(math.radians(ang - 135))
            shade = 1 if lit > 0.55 else (-1 if lit < -0.55 else 0)
            if k == 0:
                c = step(B2, shade)
            elif k == 1:
                c = B5 if lit > -0.6 else B4b
                if 105 <= ang <= 165:
                    c = B6
            elif k < R:
                c = B5 if lit > -0.6 else B4b
            elif k == R:
                c = step(B4, shade) if shade < 1 else B4b
            elif k == w - 1:
                c = B1 if lit > -0.3 else B0
            elif k >= w - 1 - L:
                c = step(B4, shade) if k == w - 1 - L else step(B3, shade)
            else:
                # v2 平滑同心溝（取代珠串）：最外一列是凸脊下的陰影，中間一道細亮圈，其餘是沿圓周拉絲的固有色
                j = k - (R + 1)
                mid = h // 2
                if j == 0:
                    c = step(B1 if h >= 5 else B2, shade)
                elif j == mid:
                    c = B5 if lit > -0.6 else B4b
                    if 110 <= ang <= 160:
                        c = B6
                elif j == mid + 1 and h >= 6:
                    c = step(B4, shade)
                else:
                    c = step(B3 if j < mid else B3b, shade)
                    if int(ang / 7) % 4 == 0 and c is B3:
                        c = B3b
                    if j == h - 1 and 215 <= ang <= 325 and int(ang / 5) % 5 == 0:
                        c = P0          # 下半圈溝底幾點銅綠
            px[gx, n - 1 - gy] = c
    # 鉚釘：外緣凸脊上，數量照圓周（d ≤ 9 固定 16 顆 2×2；更大的每 4 顆一組按直徑加，凸脊 3 列時 3×3）
    count = 8 if d <= 9 else 4 * round(8 * d / 7 / 4)     # v2 減半（使用者：紋章框偏花）
    rr = r - 1 - R / 2
    if R == 2:
        cols = {(0, 1): B6, (1, 1): B4, (0, 0): B2, (1, 0): B1}      # (dx, dy)，dy=1 在上
        off = 0.5
    else:
        cols = {(0, 2): B4, (1, 2): B6, (2, 2): B4, (0, 1): B6, (1, 1): B4, (2, 1): B1,
                (0, 0): B2, (1, 0): B1, (2, 0): B0}
        off = 1.0
    for i in range(count):
        a = math.radians(360 / count * (i + 0.5))
        cx = r + rr * math.cos(a)
        cy = r + rr * math.sin(a)
        x0, y0 = int(math.floor(cx - off)), int(math.floor(cy - off))
        for (ox, oy), c in cols.items():
            xx, yy = x0 + ox, y0 + oy
            if in_ring(d, xx, yy) and 1 <= ring_depth(d, xx, yy) <= R:
                px[xx, n - 1 - yy] = c
    fill_outside(im, n)
    return im


def fill_outside(im: Image.Image, n: int):
    px = im.load()
    W, H = im.size
    for _ in range(4):
        updates = {}
        for y in range(H):
            for x in range(W):
                if px[x, y][3]:
                    continue
                for (ox, oy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = x + ox, y + oy
                    if 0 <= xx < W and 0 <= yy < H and px[xx, yy][3]:
                        updates[(x, y)] = px[xx, yy]
                        break
        for k, v in updates.items():
            px[k] = v
    for y in range(H):
        for x in range(W):
            if not px[x, y][3]:
                px[x, y] = B2


def ring_icon(d: int) -> Image.Image:
    """物品欄圖示：16×16 的小圓框（外框深色、左上亮）。"""
    import math
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = im.load()
    ro = 7.6
    ri = ro - (2.4 + 0.35 * d)
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - 8, 8 - (y + 0.5)
            q = (dx * dx + dy * dy) ** 0.5
            if ri <= q < ro:
                ang = math.degrees(math.atan2(dy, dx)) % 360
                lit = math.cos(math.radians(ang - 135))
                t = (ro - q) / (ro - ri)
                if t < 0.22 or t > 0.82:
                    c = B1 if lit > -0.3 else B0
                elif t < 0.5:
                    c = B5 if lit > 0.3 else (B4 if lit > -0.4 else B3)
                else:
                    c = B4 if lit > 0.3 else (B3 if lit > -0.4 else B2)
                if c is B5 and 110 <= ang <= 160:
                    c = B6
                px[x, y] = c
    # 底部一點銅綠
    px[9, 14] = P0
    return im


# ================================================================= geometry（模型座標：facing=north 的基準模型，背面在 z=16，前面 z=12）
DEPTH = 4


def uvd_box(u0, u1, v0, v1, d0, d1):
    """(u 觀看者右, v 上, d 離牆) → 模型 from/to。觀看者在北邊往南看，右手邊是 -x。"""
    return [16 - u1, v0, 16 - d1], [16 - u0, v1, 16 - d0]


def edge_uv(a, b, s=0):
    """側面／背面用的拉絲（labyrinth_brass_edge，16×16）：a×b 的面，1:1 取樣；比寬還高就轉 90° 讓拉絲沿長軸。"""
    if b <= a:
        s = min(s % 16, 16 - a)
        return {"uv": [s, 0, s + a, b]}
    s = min(s % 16, 16 - b)
    return {"uv": [s, 0, s + b, a], "rotation": 90}


def box_faces(f, t, front, start=0, skip=()):
    """一個元素的六面：north＝front（已給好的 dict），其他面用 edge_uv。f/t 是模型座標。"""
    dx, dy, dz = t[0] - f[0], t[1] - f[1], t[2] - f[2]
    faces = {"north": front,
             "south": dict(edge_uv(dx, dy, start), texture="#edge"),
             "up": dict(edge_uv(dx, dz, start + 3), texture="#edge"),
             "down": dict(edge_uv(dx, dz, start + 7), texture="#edge"),
             "east": dict(edge_uv(dz, dy, start + 5), texture="#edge"),
             "west": dict(edge_uv(dz, dy, start + 9), texture="#edge")}
    if t[2] == 16:
        faces["south"]["cullface"] = "south"
    for k in skip:
        faces.pop(k, None)
    return faces


def rects_from_mask(mask):
    """把 16×16 的布林遮罩（mask[v][u]，v=0 在下）拆成矩形（橫向連續段，再往上合併同寬的段）。"""
    used = [[False] * 16 for _ in range(16)]
    out = []
    for v in range(16):
        u = 0
        while u < 16:
            if mask[v][u] and not used[v][u]:
                u1 = u
                while u1 < 16 and mask[v][u1] and not used[v][u1]:
                    u1 += 1
                v1 = v + 1
                while v1 < 16 and all(mask[v1][k] and not used[v1][k] for k in range(u, u1)) \
                        and (u == 0 or not mask[v1][u - 1] or used[v1][u - 1]) and (u1 == 16 or not mask[v1][u1]):
                    v1 += 1
                for vv in range(v, v1):
                    for uu in range(u, u1):
                        used[vv][uu] = True
                out.append((u, u1, v, v1))
                u = u1
            else:
                u += 1
    return out


def ring_cells(d):
    cells = []
    for cy in range(d):
        for cx in range(d):
            if any(in_ring(d, cx * 16 + u, cy * 16 + v) for v in range(16) for u in range(16)):
                cells.append((cx, cy))
    return cells


def ring_cell_model(d, cx, cy):
    size = tex_size(d)
    sc = 16 / size
    n = 16 * d
    def depth_at(gu, gv):
        return relief(d, gu, gv) if 0 <= gu < n and 0 <= gv < n and in_ring(d, gu, gv) else 0

    els = []
    layers = sorted({depth_at(cx * 16 + u, cy * 16 + v) for u in range(16) for v in range(16)} - {0})
    rects = []
    for dep in layers:
        mask = [[depth_at(cx * 16 + u, cy * 16 + v) == dep for u in range(16)] for v in range(16)]
        rects += [(r_, dep) for r_ in rects_from_mask(mask)]
    for ((u0, u1, v0, v1), dep) in rects:
        def filled(gu, gv, dep=dep):
            return depth_at(gu, gv) >= dep
        f, t = uvd_box(u0, u1, v0, v1, 0, dep)
        gu0, gu1 = cx * 16 + u0, cx * 16 + u1
        gv0, gv1 = cy * 16 + v0, cy * 16 + v1
        # 正面 UV：在大貼圖裡的位置（貼圖第 0 列在上）
        front = {"uv": [gu0 * sc, (n - gv1) * sc, gu1 * sc, (n - gv0) * sc], "texture": "#ring"}
        skip = []
        # 側面只留露出來的（外側那一排不全是銅）。觀看者左（u 小）＝ +x＝east；右＝west
        if all(filled(gu0 + k, gv1) for k in range(u1 - u0)):
            skip.append("up")
        if all(filled(gu0 + k, gv0 - 1) for k in range(u1 - u0)):
            skip.append("down")
        if all(filled(gu0 - 1, gv0 + k) for k in range(v1 - v0)):
            skip.append("east")
        if all(filled(gu1, gv0 + k) for k in range(v1 - v0)):
            skip.append("west")
        els.append({"from": f, "to": t, "faces": box_faces(f, t, front, gu0 + gv0, skip)})
    return {"parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}:block/labyrinth_brass_block",
                         "ring": f"{NS}:block/labyrinth_brass_ring_d{d}",
                         "edge": f"{NS}:block/labyrinth_brass_edge"},
            "elements": els}


# ---------------------------------------------------------------- band
BAND_WIDTHS = tuple(range(4, 15))    # Java LabyrinthBrassBandBlock.WIDTH 的範圍（框寬表的最小～最大）


def band_boxes(turn, shape, H):
    """回傳 (u0,u1,v0,v1,d0,d1, front_dir) 的清單。turn 0：沿下緣橫放；1 左緣直放；2 上緣；3 右緣。
    shape：straight／inner_*（同格另一面牆上也貼一條，轉角內側）／outer_*（轉角外側那一格的 4×4 小柱）。"""
    D = DEPTH
    boxes = []
    if shape == 'straight':
        boxes.append(('main', 0, 16, 0, H, 0, D))
    elif shape in ('inner_left', 'inner_right'):
        boxes.append(('main', 0, 16, 0, H, 0, D))
        if shape == 'inner_left':
            boxes.append(('side_l', 0, D, 0, H, D, 16))
        else:
            boxes.append(('side_r', 16 - D, 16, 0, H, D, 16))
    elif shape == 'outer_left':
        boxes.append(('post', 0, D, 0, H, 0, D))
    elif shape == 'outer_right':
        boxes.append(('post', 16 - D, 16, 0, H, 0, D))
    # 依 turn 在 (u,v) 平面上轉：turn k＝逆時針轉 90°×k（觀看者看正面）
    out = []
    for (kind, u0, u1, v0, v1, d0, d1) in boxes:
        a, b, c, e = u0, u1, v0, v1
        for _ in range(turn):
            # (u,v) → (16-v, u)：逆時針 90°（下緣 → 右緣）。turn 1 要「左緣」，所以用順時針：(u,v) → (v, 16-u)
            a, b, c, e = c, e, 16 - b, 16 - a
        out.append((kind, a, b, c, e, d0, d1))
    return out


def band_model(turn, shape, w):
    els = []
    for i, (kind, u0, u1, v0, v1, d0, d1) in enumerate(band_boxes(turn, shape, w)):
        f, t = uvd_box(u0, u1, v0, v1, d0, d1)
        lu, lv = u1 - u0, v1 - v0
        if turn % 2 == 0:                  # 橫條（含轉角小柱）：剖面第 0 列（亮緣）在上
            front = {"uv": [16 - u1, 0, 16 - u1 + lu, lv]}
        else:                              # 直條：轉 90°，拉絲沿長軸
            front = {"uv": [v0, 0, v0 + lv, lu], "rotation": 90}
        faces = box_faces(f, t, dict(front, texture="#band"), 4 * i + u0)
        if turn % 2 == 0:
            # 橫向的箍：轉角小柱、內角第二條、端面這些直立面也畫正面剖面（第 0 列在上），
            # 轉角接起來是同一條銅箍，不會冒出一塊只有拉絲的方塊（使用者：連接不要有突然突出的方塊）
            dx, dy, dz = t[0] - f[0], t[1] - f[1], t[2] - f[2]
            for k, ln in (("east", dz), ("west", dz), ("south", dx)):
                if k in faces:
                    sx = (4 * i + u0) % (17 - ln) if ln < 16 else 0
                    face = {"uv": [sx, 0, sx + ln, dy], "texture": "#band"}
                    if "cullface" in faces[k]:
                        face["cullface"] = faces[k]["cullface"]
                    faces[k] = face
        els.append({"from": f, "to": t, "faces": faces})
    return {"parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}:block/labyrinth_brass_block",
                         "band": f"{NS}:block/labyrinth_brass_band_w{w}",
                         "edge": f"{NS}:block/labyrinth_brass_edge"},
            "elements": els}


# ---------------------------------------------------------------- blockstate 轉向（基準模型朝北）
FACING_ROT = {'north': {}, 'east': {"y": 90}, 'south': {"y": 180}, 'west': {"y": 270},
              'up': {"x": 270}, 'down': {"x": 90}}
SHAPES = ['straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right']


def write_all():
    # ---- textures
    blk = paint_block()
    band = paint_band(8)
    edge = paint_edge()
    save_png(blk, TEX / 'labyrinth_brass_block.png')
    for w in BAND_WIDTHS:
        save_png(paint_band(w), TEX / f'labyrinth_brass_band_w{w}.png')
    save_png(edge, TEX / 'labyrinth_brass_edge.png')
    rings = {}
    for d in SIZES:
        rings[d] = paint_ring(d) if d < CREST else paint_crest(d)
        save_png(rings[d], TEX / f'labyrinth_brass_ring_d{d}.png')
        save_png(ring_icon(d), ITEX / f'labyrinth_brass_ring_d{d}.png')

    # ---- full block family
    B = f'{NS}:block/labyrinth_brass_block'
    save_json({"parent": "minecraft:block/cube_all", "textures": {"all": B}}, MODELS / 'labyrinth_brass_block.json')
    save_json({"variants": {"": {"model": B}}}, STATES / 'labyrinth_brass_block.json')
    save_json({"model": {"type": "minecraft:model", "model": B}}, ITEMS / 'labyrinth_brass_block.json')
    for suf, parent in [('slab', 'slab'), ('slab_top', 'slab_top')]:
        save_json({"parent": f"minecraft:block/{parent}", "textures": {"bottom": B, "top": B, "side": B}},
                  MODELS / f'labyrinth_brass_{suf}.json')
    save_json({"variants": {"type=bottom": {"model": f"{NS}:block/labyrinth_brass_slab"},
                            "type=top": {"model": f"{NS}:block/labyrinth_brass_slab_top"},
                            "type=double": {"model": B}}}, STATES / 'labyrinth_brass_slab.json')
    save_json({"model": {"type": "minecraft:model", "model": f"{NS}:block/labyrinth_brass_slab"}}, ITEMS / 'labyrinth_brass_slab.json')
    for suf, parent in [('stairs', 'stairs'), ('stairs_inner', 'inner_stairs'), ('stairs_outer', 'outer_stairs')]:
        save_json({"parent": f"minecraft:block/{parent}", "textures": {"bottom": B, "top": B, "side": B}},
                  MODELS / f'labyrinth_brass_{suf}.json')
    wine = json.loads((STATES / 'labyrinth_wine_brick_stairs.json').read_text(encoding='utf-8'))
    save_json(json.loads(json.dumps(wine).replace('labyrinth_wine_brick', 'labyrinth_brass')), STATES / 'labyrinth_brass_stairs.json')
    save_json({"model": {"type": "minecraft:model", "model": f"{NS}:block/labyrinth_brass_stairs"}}, ITEMS / 'labyrinth_brass_stairs.json')
    for suf, parent in [('wall_post', 'template_wall_post'), ('wall_side', 'template_wall_side'),
                        ('wall_side_tall', 'template_wall_side_tall'), ('wall_inventory', 'wall_inventory')]:
        save_json({"parent": f"minecraft:block/{parent}", "textures": {"wall": B}}, MODELS / f'labyrinth_brass_{suf}.json')
    wall = json.loads((STATES / 'labyrinth_wine_brick_wall.json').read_text(encoding='utf-8'))
    save_json(json.loads(json.dumps(wall).replace('labyrinth_wine_brick', 'labyrinth_brass')), STATES / 'labyrinth_brass_wall.json')
    save_json({"model": {"type": "minecraft:model", "model": f"{NS}:block/labyrinth_brass_wall_inventory"}}, ITEMS / 'labyrinth_brass_wall.json')

    # ---- band
    variants = {}
    for w in BAND_WIDTHS:
        for turn in range(4):
            for shape in SHAPES:
                name = f'labyrinth_brass_band_w{w}_t{turn}_{shape}'
                save_json(band_model(turn, shape, w), MODELS / 'brass_band' / f'{name}.json')
                for facing, rot in FACING_ROT.items():
                    variants[f'facing={facing},shape={shape},turn={turn},width={w}'] = dict({"model": f"{NS}:block/brass_band/{name}"}, **rot)
    save_json({"variants": variants}, STATES / 'labyrinth_brass_band.json')
    save_json({"model": {"type": "minecraft:model", "model": f"{NS}:block/brass_band/labyrinth_brass_band_w8_t0_straight"}}, ITEMS / 'labyrinth_brass_band.json')

    # ---- rings
    for d in SIZES:
        cells = ring_cells(d)
        variants = {}
        for i, (cx, cy) in enumerate(cells):
            name = f'labyrinth_brass_ring_d{d}_c{cx}_{cy}'
            save_json(ring_cell_model(d, cx, cy), MODELS / 'brass_ring' / f'{name}.json')
            for facing, rot in FACING_ROT.items():
                variants[f'cell={i},facing={facing}'] = dict({"model": f"{NS}:block/brass_ring/{name}"}, **rot)
        save_json({"variants": variants}, STATES / f'labyrinth_brass_ring_d{d}.json')
        save_json({"model": {"type": "minecraft:model", "model": f"{NS}:item/labyrinth_brass_ring_d{d}"}}, ITEMS / f'labyrinth_brass_ring_d{d}.json')
        save_json({"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/labyrinth_brass_ring_d{d}"}},
                  A / 'models/item' / f'labyrinth_brass_ring_d{d}.json')
        print(f'ring d{d}: {len(cells)} cells {cells}')
    return blk, band, rings, edge


# ================================================================= preview
def preview(blk, band, rings, edge):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sc = 6
    panels = []
    for im in (blk, band, edge):
        panels.append(im.resize((16 * sc, 16 * sc), Image.NEAREST))
    tile = Image.new('RGBA', (48, 48))
    for i in range(3):
        for j in range(3):
            tile.paste(blk, (i * 16, j * 16))
    panels.append(tile.resize((48 * 4, 48 * 4), Image.NEAREST))
    for d in SIZES:
        n = 16 * d
        im = rings[d].crop((0, 0, n, n))
        # 框外改成石頭灰，看圓的輪廓
        bg = Image.new('RGBA', (n, n), (122, 112, 138, 255))
        mask = Image.new('L', (n, n), 0)
        mp = mask.load()
        for y in range(n):
            for x in range(n):
                if in_ring(d, x, n - 1 - y):
                    mp[x, y] = 255
        bg.paste(im, (0, 0), mask)
        k = max(2, 300 // n)
        panels.append(bg.resize((n * k, n * k), Image.NEAREST))
    W = sum(p.width for p in panels) + 10 * (len(panels) + 1)
    H = max(p.height for p in panels) + 20
    out = Image.new('RGBA', (W, H), (36, 34, 40, 255))
    x = 10
    for p in panels:
        out.paste(p, (x, 10), p)
        x += p.width + 10
    out.save(PREVIEW / 'labyrinth_brass.png')
    print('preview →', PREVIEW / 'labyrinth_brass.png')


if __name__ == '__main__':
    blk, band, rings, edge = write_all()
    preview(blk, band, rings, edge)
    print(f'wrote {len(written)} files' if WRITE else 'preview only (add --write to write assets)')
