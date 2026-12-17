#!/usr/bin/env python3
"""迷宮各區的植物與地表（2026-12-13，審查者轉達、使用者看過 SR2 影片後核准）。

繪製前設定卡（minecraft-texture-crafter Step 0）
--------------------------------------------------
1. labyrinth_terrarium_moss（＋地毯）：溫室與核心區取代原版苔蘚。
   - 冷的藍綠底，幾簇被陽光照到的亮翡翠綠。SR2：草 #369798、葉 #256258。
   - 和天空區的 labyrinth_teal_moss（H177 S.54 V.52，平的一片青）要明顯不同：色相偏綠（約 H165）、底比較暗，再加亮翡翠簇。
   - 現實參照：泥炭蘚的墊狀苔，向陽的嫩芽尖。原版基準：block/moss_block.png，依明度排名換色（工法 C），再疊亮簇。
2. labyrinth_lilac_moss（重畫）：水道區的苔。
   - 飽和度約 −25%，色相往藍約 10°，變成灰藍紫，不再像第二個夢境區。排法不動。
3. labyrinth_cobalt_grass（草方塊）＋ labyrinth_cobalt_leaves（樹葉）：
   - 頂面是鈷藍草，SR2 #479BE6 一族（#3C8BDE~#52ABEF）。側面是泥土，上緣有藍草垂邊；底面是泥土。
   - 現實參照：藍羊茅（Festuca glauca）的藍草叢、藍雲杉的針葉。原版基準：block/grass_block_top、grass_block_side(_overlay)、dirt、oak_leaves。
   - 葉子比草暗、比較偏靛，樹冠底才分得出層次。
4. labyrinth_ruby_grass（十字模型植物）：熔岩區裂縫裡的深紅尖刺草，SR2 ruby grass #D54B4D 一族。
   - 熔岩區的岩石是暖淡桃（白陶土、粉陶土、磨製花崗岩），草要偏冷、偏深（往洋紅），才看得出來。
   - 現實參照：血草（Imperata cylindrica 'Red Baron'）的紅色尖葉。原版基準：block/short_grass 的大小；尖刺形狀用多邊形表畫（手繪形狀法）。

第二輪（2026-12-13，使用者：「鈷藍草降彩度然後花紋在溫潤一點」「紅寶草與地獄的紅草取一個中間值去畫」「同理做 GPU 板的紅蕈菇」）
- 鈷藍草：飽和度約 −20%、稍暗，明度跨度收窄；花紋改成 4~7 px 的大軟簇，最暗、最亮只在簇的邊上各墊 1~2 px，不再撒小點。
  鈷藍樹葉跟著降飽和（×0.85），維持比草暗、偏靛。
- 紅寶石草：原本的紅寶石尖刺草和原版緋紅菌索（crimson_roots）的中間值。顏色比原本深、比較飽和（緋紅菌索 S≈.93），
  形狀改成細的捲鬚：下半 2 px、上半 1 px，往外彎，尖端像牧羊杖一樣往外勾下來。熔岩區的 EMBER_SHRUB 也改用它。
- 新方塊 labyrinth_ember_fungus（餘燼蕈菇）：原版緋紅菌（crimson_fungus）和熔岩區色盤的中間值。
  手繪形狀：2 px 菌柄（粉褐色，介於緋紅菌的米褐柄和餘燼軟岩的覆盆子粉之間）、12 格寬的圓蓋（紅寶石色階），
  三顆暖橘斑點（比原版 #FF6500 偏紅一點，帶一格淡橘高光）。

用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_zone_plants/paint_zone_plants.py [--dry-run]
寫入前備份到 .texture_backups/2026-12-13_zone_plants/。
"""
from __future__ import annotations

import colorsys
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / 'labyrinth_l3'))
import paint_round3 as R3  # noqa: E402

ROOT = HERE.parents[2]
RES = ROOT / 'src/main/resources/assets/mcslime'
TEX = RES / 'textures/block'
BACKUP = ROOT / '.texture_backups/2026-12-13_zone_plants'
PREVIEW = ROOT / 'build/previews/zone_plants'
DRY = '--dry-run' in sys.argv


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, s, v)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


def h2(x, y, s=0):
    n = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return (n ^ (n >> 16)) / 0xffffffff


def rank_recolor(src, cols, mask=None):
    """原版圖依明度排名對到色盤（工法 C）；mask 給的話只換 mask 不透明的像素。"""
    px = [p for i, p in enumerate(src.getdata()) if p[3] and (mask is None or mask.getdata()[i][3])]
    lum = sorted({sum(p[:3]) for p in px})
    out = src.copy()
    for y in range(src.height):
        for x in range(src.width):
            p = src.getpixel((x, y))
            if not p[3] or (mask is not None and not mask.getpixel((x, y))[3]):
                continue
            t = lum.index(sum(p[:3])) / max(1, len(lum) - 1)
            out.putpixel((x, y), cols[min(len(cols) - 1, int(t * len(cols)))][:3] + (p[3],))
    return out


# ------------------------------------------------------------------ 1. terrarium moss
TERRA = [hsv(178, .70, .25), hsv(172, .66, .32), hsv(167, .62, .39), hsv(163, .58, .46), hsv(160, .55, .53),
         hsv(156, .52, .59)]
EMERALD = [hsv(153, .58, .58), hsv(149, .55, .66), hsv(145, .50, .74)]   # 向陽嫩芽：比底色最亮階只高一兩階
SHEET = 64          # 苔蘚大圖 64 px = 4×4 格（mcslime:block/ctm/cube4），嫩芽不會每格重複


def blob(rnd, n):
    """從 (0,0) 長出 n 格的不規則像素簇（4 向相連），偏斜長。"""
    cells = {(0, 0)}
    while len(cells) < n:
        x, y = rnd.choice(sorted(cells))
        dx, dy = rnd.choice([(1, 0), (1, 0), (0, 1), (-1, 0), (0, -1), (1, 1)])
        if (dx, dy) == (1, 1):
            dx, dy = (1, 0) if rnd.random() < .5 else (0, 1)
        cells.add((x + dx, y + dy))
    return cells


def terrarium_moss(seed):
    import random
    rnd = random.Random(seed)
    base = rank_recolor(R3.vanilla('block/moss_block.png'), TERRA)
    out = Image.new('RGBA', (SHEET, SHEET))
    for i in range(0, SHEET, 16):
        for j in range(0, SHEET, 16):
            out.alpha_composite(base, (i, j))
    taken = set()
    for gx in range(0, SHEET, 16):           # 每 16 px 一區：1 簇中型（3~5 px）＋0~2 簇小的（2 px），位置隨機、環面無縫
        for gy in range(0, SHEET, 16):
            sizes = [rnd.choice((3, 4, 5))] + [2] * rnd.choice((0, 1, 1, 2))
            for n in sizes:
                for _ in range(20):
                    cx, cy = gx + rnd.randrange(16), gy + rnd.randrange(16)
                    cells = blob(rnd, n)
                    pts = {((cx + dx) % SHEET, (cy + dy) % SHEET) for dx, dy in cells}
                    ring = {((x + ox) % SHEET, (y + oy) % SHEET) for x, y in pts for ox in (-2, -1, 0, 1, 2) for oy in (-2, -1, 0, 1, 2)}
                    if ring & taken:
                        continue
                    taken |= pts
                    lead = min(cells, key=lambda c: c[0] + c[1])
                    for dx, dy in cells:
                        lit = (dx, dy) == lead and n >= 3
                        out.putpixel(((cx + dx) % SHEET, (cy + dy) % SHEET), EMERALD[2] if lit else EMERALD[1])
                    for dx, dy in cells:             # 右下緩衝一階
                        for ox, oy in ((1, 0), (0, 1)):
                            if (dx + ox, dy + oy) not in cells and rnd.random() < .7:
                                out.putpixel(((cx + dx + ox) % SHEET, (cy + dy + oy) % SHEET), EMERALD[0])
                    break
    return out


# ------------------------------------------------------------------ 2. lilac moss (grey-blue-violet)
def lilac_moss():
    """舊色盤的明度不動；飽和度約 ×0.75、平均色相往藍 10°，並把色相拉開：暗部往藍（236°）、亮部往粉紫（256°）。"""
    cols = []
    n = len(R3.LILAC_MOSS)
    for i, c in enumerate(R3.LILAC_MOSS):
        h, s, v = colorsys.rgb_to_hsv(*(x / 255 for x in c[:3]))
        t = i / (n - 1)
        cols.append(hsv(236 + 20 * t, s * 0.75 * (1.08 - 0.16 * t), v))
    return rank_recolor(R3.vanilla('block/moss_block.png'), cols), cols


# ------------------------------------------------------------------ 3. cobalt grass + leaves
# 第二輪：S 約 ×0.8、V 稍降、跨度收窄（第一輪 S .78~.64、V .64~.95）
COBALT = [hsv(221, .62, .62), hsv(216, .60, .70), hsv(212, .58, .77), hsv(209, .55, .82), hsv(206, .51, .86)]


def cobalt_top(seed=4711, cols=None):
    """溫潤的草頂：中間階鋪底，放 4~7 px 的暗、亮大軟簇（環面無縫、同階不相黏）；
    最暗階只墊在暗簇的右下緣、最亮階只墊在亮簇的左上緣，各 1~2 px，所以沒有孤立的小點，對比也收在簇的邊上。"""
    import random
    rnd = random.Random(seed)
    lvl = {(x, y): 2 for x in range(16) for y in range(16)}
    owner = {}
    groups = {1: [], 3: []}
    for li, share in ((1, .24), (3, .22)):
        want, got, tries = round(share * 256), 0, 0
        while got < want and tries < 6000:
            tries += 1
            cells = blob(rnd, rnd.choice((4, 5, 6, 7)))
            cx, cy = rnd.randrange(16), rnd.randrange(16)
            pts = {((cx + dx) % 16, (cy + dy) % 16) for dx, dy in cells}
            near = {((x + ox) % 16, (y + oy) % 16) for x, y in pts for ox in (-1, 0, 1) for oy in (-1, 0, 1)}
            if any(owner.get(q) == li or (q in pts and q in owner) for q in near):
                continue
            for q in pts:
                lvl[q], owner[q] = li, li
            groups[li].append(pts)
            got += len(pts)
    for li, deep, key in ((1, 0, lambda q: -(q[0] + q[1])), (3, 4, lambda q: q[0] + q[1])):
        for pts in groups[li]:
            if len(pts) < 5:
                continue
            for q in sorted(pts, key=key)[:2 if len(pts) >= 6 else 1]:
                lvl[q] = deep
    img = Image.new('RGBA', (16, 16))
    for (x, y), l in lvl.items():
        img.putpixel((x, y), (cols or COBALT)[l])
    return img


# 第二輪（審查者：葉子 3×3 還是深藍底上亮青點的格子）：明度跨度從 .30~.72 收到 .31~.55，比草（.62~.86）暗、偏靛
LEAF = [hsv(234, .62, .31), hsv(228, .60, .38), hsv(222, .58, .44), hsv(216, .55, .50), hsv(210, .52, .55)]


def cobalt_grass():
    top = cobalt_top()
    side = R3.vanilla('block/grass_block_side.png')
    over = R3.vanilla('block/grass_block_side_overlay.png')
    fringe = rank_recolor(over, COBALT[:4])
    side.alpha_composite(fringe)
    return top, side, R3.vanilla('block/dirt.png')


def cobalt_leaves():
    """和草頂同樣的大軟簇（cobalt_top 的排法、另一個種子），只借原版橡木葉的透明孔洞，顏色不再依橡木葉明度排名。"""
    img = cobalt_top(seed=5203, cols=LEAF)
    holes = R3.vanilla('block/oak_leaves.png').convert('RGBA')
    for y in range(16):
        for x in range(16):
            if not holes.getpixel((x, y))[3]:
                img.putpixel((x, y), (0, 0, 0, 0))
    return img


# ------------------------------------------------------------------ 4. ruby grass (hand-shape spikes)
# 第二輪：紅寶石草（S .84→.62、V .24→.88）和緋紅菌索（H331~355、S .91~.96、V .31~.68）的中間值
RUBY = [hsv(335, .90, .27), hsv(340, .89, .37), hsv(345, .87, .49), hsv(350, .83, .61), hsv(355, .77, .72),
        hsv(359, .68, .82)]
# 捲鬚：(底部 x, 尖端 y, 往外彎的量 px, 尖端勾的方向)；彎曲 x = 底 x + 彎量 × s^1.6（s：0 底 → 1 尖），每列最多偏 1 px
TENDRILS = [(3, 7, -2.0, -1), (5, 3, -2.0, -1), (12, 6, 2.0, 1), (10, 2, 2.0, 1), (6, 9, -1.0, 1), (8, 1, 0.6, 1),
            (11, 9, 1.0, -1)]
TENDRILS_SHORT = [(4, 9, -2.0, -1), (7, 6, -1.0, -1), (9, 5, 1.0, 1), (11, 8, 2.0, 1), (8, 10, 0.4, -1)]


def ruby_grass(tendrils=None):
    """細捲鬚：下段（s < .35）2 px 寬、上段 1 px；尖端往外勾一格再往下一格（牧羊杖），像緋紅菌索的捲鬚但比較直立。
    顏色依高度：底最暗、尖最亮；2 px 段左亮右暗。後畫的蓋前面（中間的長鬚最後畫）。"""
    tendrils = tendrils or TENDRILS
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for bx, ty, bend, d in tendrils:
        h = 15 - ty
        prev = bx
        pts = []
        for y in range(15, ty - 1, -1):
            t = (15 - y) / max(1, h)
            x = bx + bend * t ** 1.6
            x = max(prev - 1, min(prev + 1, round(x)))  # 每列最多偏 1 px：斜線是 1:1 階梯，不會斷
            prev = x
            pts.append((x, y, t))
        for x, y, t in pts:
            lv = 0.2 + t * 4.4
            if t < .35:
                img.putpixel((x, y), RUBY[max(0, min(5, round(lv + .5)))])
                if 0 <= x + 1 < 16:
                    img.putpixel((x + 1, y), RUBY[max(0, min(5, round(lv - .6)))])
            else:
                img.putpixel((x, y), RUBY[max(0, min(5, round(lv)))])
        x, y, _ = pts[-1]
        for hx, hy, c in ((x + d, y, 5), (x + 2 * d, y + 1, 4)):
            if 0 <= hx < 16:
                img.putpixel((hx, hy), RUBY[c])
    return img


# ------------------------------------------------------------------ 5. ember fungus (hand-drawn pixel map)
FUNGUS_CAP = [hsv(340, .90, .22), hsv(343, .88, .32), hsv(347, .84, .46), hsv(352, .78, .60), hsv(356, .70, .72)]
FUNGUS_SPOT = [hsv(14, .86, .97), hsv(24, .52, 1.0)]       # 暖橘斑、淡橘高光（原版 #FF6500 H24 → 往紅寶石偏一點）
FUNGUS_STALK = [hsv(4, .38, .40), hsv(6, .33, .53), hsv(10, .28, .64)]   # 緋紅菌米褐柄 H22 S.35 和餘燼軟岩 H358 S.35 的中間
FUNGUS_MAP = [
    '................',
    '................',
    '................',
    '......3443......',
    '.....34PO432....',
    '....344OO4332...',
    '...3P4434PO32...',
    '..23OO4433OO32..',
    '..2333443333221.',
    '...1001111001...',
    '.......cb.......',
    '.......cb.......',
    '......cba.......',
    '.......cb.......',
    '.......bc.......',
    '......cbba......',
]
# 3/4：蓋的亮部（左上受光）、2/1：暗部、0：蓋底下的影子；O/P：斑點；c/b/a：菌柄亮、中、暗


def ember_fungus():
    key = {'0': FUNGUS_CAP[0], '1': FUNGUS_CAP[1], '2': FUNGUS_CAP[2], '3': FUNGUS_CAP[3], '4': FUNGUS_CAP[4],
           'O': FUNGUS_SPOT[0], 'P': FUNGUS_SPOT[1], 'a': FUNGUS_STALK[0], 'b': FUNGUS_STALK[1], 'c': FUNGUS_STALK[2]}
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(FUNGUS_MAP):
        assert len(row) == 16, (y, row)
        for x, ch in enumerate(row):
            if ch != '.':
                img.putpixel((x, y), key[ch])
    return img


# ------------------------------------------------------------------ JSON
B = 'mcslime:block/'


def carpet4(i):
    """地毯版的 ctm/cube4：同一張 64 px 大圖的第 i 格（i = 列×4＋行），側面只取 1 px 高。"""
    c, r = i % 4, i // 4
    u0, v0 = c * 4, r * 4
    full = [u0, v0, u0 + 4, v0 + 4]
    strip = [u0, v0, u0 + 4, v0 + 0.25]
    faces = {'down': {'uv': full, 'texture': '#bottom', 'cullface': 'down'}, 'up': {'uv': full, 'texture': '#top'}}
    for d in ('north', 'south', 'west', 'east'):
        faces[d] = {'uv': strip, 'texture': '#side', 'cullface': d}
    return {'parent': 'minecraft:block/thin_block', 'textures': {'particle': '#top'},
            'elements': [{'from': [0, 0, 0], 'to': [16, 1, 16], 'faces': faces}]}


def item(model):
    return {'model': {'type': 'minecraft:model', 'model': model}}


def json_files():
    f = {}
    for i in range(16):
        f[f'models/block/ctm/carpet4_{i}.json'] = carpet4(i)
    m = 'labyrinth_terrarium_moss'
    maps = [{k: B + m + '_ctm' + ('' if j == 0 else f'_v{j}') for k in ('side', 'top', 'bottom')} for j in range(4)]
    f[f'blockstates/{m}.json'] = {'variants': {'': {'type': 'mcslime:position_tiled', 'size': 4,
                                                    'template': 'mcslime:block/ctm/cube4', 'maps': maps}}}
    f[f'blockstates/{m}_carpet.json'] = {'variants': {'': {'type': 'mcslime:position_tiled', 'size': 4,
                                                           'template': 'mcslime:block/ctm/carpet4', 'maps': maps}}}
    f[f'models/block/{m}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': B + m}}
    f[f'models/block/{m}_carpet.json'] = {'parent': 'minecraft:block/carpet', 'textures': {'wool': B + m}}
    f[f'items/{m}.json'] = item(B + m)
    f[f'items/{m}_carpet.json'] = item(B + m + '_carpet')
    g = 'labyrinth_cobalt_grass'
    f[f'models/block/{g}.json'] = {'parent': 'minecraft:block/cube_bottom_top',
                                   'textures': {'top': B + g + '_top', 'side': B + g + '_side', 'bottom': 'minecraft:block/dirt',
                                                'particle': 'minecraft:block/dirt'}}
    f[f'blockstates/{g}.json'] = {'variants': {'': [{'model': B + g}] + [{'model': B + g, 'y': y} for y in (90, 180, 270)]}}
    f[f'items/{g}.json'] = item(B + g)
    lv = 'labyrinth_cobalt_leaves'
    f[f'models/block/{lv}.json'] = {'parent': 'minecraft:block/cube_all', 'render_type': 'minecraft:cutout_mipped',
                                    'textures': {'all': B + lv}}
    f[f'blockstates/{lv}.json'] = {'variants': {'': {'model': B + lv}}}
    f[f'items/{lv}.json'] = item(B + lv)
    rg = 'labyrinth_ruby_grass'
    for n in (rg, rg + '_short'):
        f[f'models/block/{n}.json'] = {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout',
                                       'textures': {'cross': B + n}}
    f[f'blockstates/{rg}.json'] = {'variants': {'': [{'model': B + rg, 'weight': 3}, {'model': B + rg + '_short', 'weight': 2}]}}
    f[f'models/item/{rg}.json'] = {'parent': 'minecraft:item/generated', 'textures': {'layer0': B + rg}}
    f[f'items/{rg}.json'] = item('mcslime:item/' + rg)
    ef = 'labyrinth_ember_fungus'
    f[f'models/block/{ef}.json'] = {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout', 'textures': {'cross': B + ef}}
    f[f'blockstates/{ef}.json'] = {'variants': {'': {'model': B + ef}}}
    f[f'models/item/{ef}.json'] = {'parent': 'minecraft:item/generated', 'textures': {'layer0': B + ef}}
    f[f'items/{ef}.json'] = item('mcslime:item/' + ef)
    return f


def loot_files():
    """兩種植物都直接掉自己（和原版緋紅菌索、緋紅菌一樣，不用剪刀）。"""
    # 26.3 格式：條件寫 "condition": {"type": ...}（舊的 "conditions" 清單會被默默忽略）
    return {f'loot_table/blocks/{n}.json': {'type': 'minecraft:block', 'pools': [{'condition': {'type': 'minecraft:survives_explosion'},
        'entries': [{'type': 'minecraft:item', 'name': 'mcslime:' + n}], 'rolls': 1}], 'random_sequence': 'mcslime:blocks/' + n}
        for n in ('labyrinth_ruby_grass', 'labyrinth_ember_fungus')}


# ------------------------------------------------------------------ preview
R3_OLD_COBALT = [hsv(222, .78, .64), hsv(216, .75, .76), hsv(211, .73, .87), hsv(208, .69, .91), hsv(205, .64, .95)]


def hcat(ims, gap=8):
    out = Image.new('RGBA', (sum(i.width for i in ims) + gap * (len(ims) - 1), max(i.height for i in ims)), (60, 60, 66, 255))
    x = 0
    for i in ims:
        out.alpha_composite(i, (x, 0))
        x += i.width + gap
    return out


def tile3(im, s=6):
    t = Image.new('RGBA', (im.width * 3, im.height * 3))
    for i in range(3):
        for j in range(3):
            t.alpha_composite(im, (i * im.width, j * im.height))
    return t.resize((t.width * s, t.height * s), Image.NEAREST)


def swatches(cols, w=24):
    im = Image.new('RGBA', (w * len(cols), w), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for i, c in enumerate(cols):
        d.rectangle([i * w, 0, i * w + w - 1, w - 1], fill=tuple(c[:3]) + (255,))
    return im


def stat(im):
    px = [p for p in im.getdata() if p[3]]
    m = [sum(p[i] for p in px) / len(px) for i in range(3)]
    h, s, v = colorsys.rgb_to_hsv(*(x / 255 for x in m))
    return 'avg #%02x%02x%02x H%.0f S%.2f V%.2f' % (*[int(x) for x in m], h * 360, s, v)


def panel(title, rows, bg=(34, 34, 40, 255)):
    w = max(r.width for _, r in rows) + 16
    h = 22 + sum(r.height + 20 for _, r in rows)
    im = Image.new('RGBA', (w, h), bg)
    d = ImageDraw.Draw(im)
    d.text((8, 4), title, fill=(255, 240, 120))
    y = 22
    for label, r in rows:
        d.text((8, y), label, fill=(225, 225, 225))
        im.alpha_composite(r, (8, y + 14))
        y += r.height + 20
    return im


def sheet4(im):
    t = Image.new('RGBA', (64, 64))
    for i in range(4):
        for j in range(4):
            t.alpha_composite(im, (i * 16, j * 16))
    return t


def on_floor(plant, floor_name, s=6, plant2=None):
    floor = R3.vanilla(f'block/{floor_name}.png')
    t = Image.new('RGBA', (48, 48))
    for i in range(3):
        for j in range(3):
            t.alpha_composite(floor, (i * 16, j * 16))
    t.alpha_composite(plant, (16, 16))
    t.alpha_composite(plant2 or plant, (0, 0))
    t.alpha_composite(plant, (32, 32))
    t.alpha_composite(plant2 or plant, (32, 0))
    return t.resize((t.width * s, t.height * s), Image.NEAREST)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    PREVIEW.mkdir(parents=True, exist_ok=True)
    teal = Image.open(TEX / 'labyrinth_teal_moss.png').convert('RGBA')
    old_lilac = Image.open(TEX / 'labyrinth_lilac_moss.png').convert('RGBA')
    tms = [terrarium_moss(9100 + k) for k in range(4)]
    tm = tms[0].crop((0, 0, 16, 16))
    lm, lcols = lilac_moss()
    top, side, dirt = cobalt_grass()
    leaves = cobalt_leaves()
    ruby = ruby_grass()
    ruby2 = ruby_grass(TENDRILS_SHORT)
    fungus = ember_fungus()
    tex = {'labyrinth_terrarium_moss': tm, 'labyrinth_lilac_moss': lm, 'labyrinth_cobalt_grass_top': top,
           'labyrinth_cobalt_grass_side': side, 'labyrinth_cobalt_leaves': leaves, 'labyrinth_ruby_grass': ruby,
           'labyrinth_ruby_grass_short': ruby2, 'labyrinth_ember_fungus': fungus}
    for k, im in enumerate(tms):
        tex['labyrinth_terrarium_moss_ctm' + ('' if k == 0 else f'_v{k}')] = im
    for n, im in tex.items():
        print(f'{n:30s} {stat(im)}')
    print(f'{"(Sky teal_moss)":30s} {stat(teal)}\n{"(old lilac_moss)":30s} {stat(old_lilac)}')
    grass_row = Image.new('RGBA', (48, 32))
    for i in range(3):
        grass_row.alpha_composite(side, (i * 16, 16))
        grass_row.alpha_composite(top, (i * 16, 0))
    grass_row = grass_row.resize((288, 192), Image.NEAREST)
    old = {n: Image.open(TEX / f'{n}.png').convert('RGBA') for n in
           ('labyrinth_cobalt_grass_top', 'labyrinth_cobalt_grass_side', 'labyrinth_cobalt_leaves', 'labyrinth_ruby_grass',
            'labyrinth_ruby_grass_short') if (TEX / f'{n}.png').exists()}
    def grass_row_of(t, sd):
        g = Image.new('RGBA', (48, 32))
        for i in range(3):
            g.alpha_composite(sd, (i * 16, 16))
            g.alpha_composite(t, (i * 16, 0))
        return g.resize((288, 192), Image.NEAREST)
    roots = R3.vanilla('block/crimson_roots.png').convert('RGBA')
    vfun = R3.vanilla('block/crimson_fungus.png').convert('RGBA')
    big = lambda im: im.resize((192, 192), Image.NEAREST)
    trio = lambda ims: hcat([big(i) for i in ims])
    sheets = [
        panel('A cobalt grass round 2 (S -20%, softer clusters)',
              [('old palette', swatches(R3_OLD_COBALT)), ('new palette', swatches(COBALT)),
               ('old top 3x3', tile3(old['labyrinth_cobalt_grass_top'])) if old else ('', Image.new('RGBA', (1, 1))),
               ('new top 3x3', tile3(top)), ('new top over side', grass_row_of(top, side)),
               ('leaves new palette / 3x3', swatches(LEAF)), ('', tile3(leaves))]),
        panel('B ruby grass round 2: midpoint of ruby grass and crimson_roots',
              [('crimson_roots | old ruby | old short', trio([roots, old.get('labyrinth_ruby_grass', ruby), old.get('labyrinth_ruby_grass_short', ruby2)])),
               ('new palette', swatches(RUBY)), ('new tall | new short', trio([ruby, ruby2])),
               ('on pink terracotta', on_floor(ruby, plant2=ruby2, floor_name='pink_terracotta')),
               ('on white terracotta', on_floor(ruby, plant2=ruby2, floor_name='white_terracotta'))]),
        panel('C labyrinth_ember_fungus: midpoint of crimson_fungus and the ember palette',
              [('crimson_fungus | new ember fungus', trio([vfun, fungus])),
               ('cap / spots / stalk', swatches(FUNGUS_CAP + FUNGUS_SPOT + FUNGUS_STALK)),
               ('on pink terracotta (with ruby grass)', on_floor(fungus, plant2=ruby, floor_name='pink_terracotta')),
               ('on white terracotta', on_floor(fungus, plant2=ruby2, floor_name='white_terracotta'))]),
    ]
    W = sum(s.width for s in sheets) + 8 * (len(sheets) - 1)
    out = Image.new('RGBA', (W, max(s.height for s in sheets)), (20, 20, 24, 255))
    x = 0
    for s in sheets:
        out.alpha_composite(s, (x, 0))
        x += s.width + 8
    out.save(PREVIEW / 'zone_plants_palettes.png')
    for n, im in tex.items():
        im.save(PREVIEW / f'{n}.png')
    if DRY:
        print(f'（試跑）預覽 {PREVIEW / "zone_plants_palettes.png"}')
        return
    for n, im in tex.items():
        p = TEX / f'{n}.png'
        if p.exists():
            dst = BACKUP / p.relative_to(RES)
            dst.parent.mkdir(parents=True, exist_ok=True)
            if not dst.exists():
                shutil.copy2(p, dst)
        im.save(p)
    import json
    files = json_files()
    for rel, data in files.items():
        q = RES / rel
        q.parent.mkdir(parents=True, exist_ok=True)
        q.write_text(json.dumps(data, indent=2, ensure_ascii=False) + chr(10), encoding='utf-8')
    data = ROOT / 'src/main/resources/data/mcslime'
    for rel, d in loot_files().items():
        q = data / rel
        q.parent.mkdir(parents=True, exist_ok=True)
        q.write_text(json.dumps(d, indent=2, ensure_ascii=False) + chr(10), encoding='utf-8')
    print(f'寫入 貼圖 {len(tex)} 張、JSON {len(files)} 個、掉落表 {len(loot_files())} 個')


if __name__ == '__main__':
    main()
