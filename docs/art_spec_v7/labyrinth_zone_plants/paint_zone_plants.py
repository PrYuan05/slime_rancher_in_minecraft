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
COBALT = [hsv(222, .78, .64), hsv(216, .75, .76), hsv(211, .73, .87), hsv(208, .69, .91), hsv(205, .64, .95)]
COBALT_SHARE = {0: .07, 1: .20, 3: .22, 4: .07}   # 中間階（#3C8BDE）當底，其餘用 2~4 px 小簇撒上；最暗、最亮各約 7%


def cobalt_top(seed=4711):
    """自己的草頂：中間階鋪底，依序撒 2~4 px 的不規則小簇（環面無縫，簇與簇不相黏），沒有單格雜點、也不會連成波紋。"""
    import random
    rnd = random.Random(seed)
    lvl = {(x, y): 2 for x in range(16) for y in range(16)}
    owner = {}
    for li in (1, 3, 0, 4):
        want, got, tries = round(COBALT_SHARE[li] * 256), 0, 0
        while got < want and tries < 4000:
            tries += 1
            cells = blob(rnd, rnd.choice((2, 3, 3, 4)) if li in (1, 3) else rnd.choice((2, 2, 3)))
            cx, cy = rnd.randrange(16), rnd.randrange(16)
            pts = {((cx + dx) % 16, (cy + dy) % 16) for dx, dy in cells}
            near = {((x + ox) % 16, (y + oy) % 16) for x, y in pts for ox in (-1, 0, 1) for oy in (-1, 0, 1)}
            if any(owner.get(q) == li or (q in pts and q in owner) for q in near):
                continue
            for q in pts:
                lvl[q], owner[q] = li, li
            got += len(pts)
    img = Image.new('RGBA', (16, 16))
    for (x, y), l in lvl.items():
        img.putpixel((x, y), COBALT[l])
    return img


LEAF = [hsv(236, .76, .30), hsv(229, .73, .40), hsv(221, .70, .51), hsv(213, .66, .62), hsv(203, .58, .74)]


def cobalt_grass():
    top = cobalt_top()
    side = R3.vanilla('block/grass_block_side.png')
    over = R3.vanilla('block/grass_block_side_overlay.png')
    fringe = rank_recolor(over, COBALT[:4])
    side.alpha_composite(fringe)
    return top, side, R3.vanilla('block/dirt.png')


def cobalt_leaves():
    return rank_recolor(R3.vanilla('block/oak_leaves.png'), LEAF)


# ------------------------------------------------------------------ 4. ruby grass (hand-shape spikes)
RUBY = [hsv(338, .84, .24), hsv(343, .82, .34), hsv(348, .80, .46), hsv(353, .76, .60), hsv(357, .70, .74),
        hsv(3, .62, .88)]
# 尖刺葉：(底部中心 x, 底寬, 尖端 x, 尖端 y)；細長、長短交錯、往外張開，像一叢血草
SPIKES = [(2.6, 2.2, 0.4, 4), (5.0, 2.4, 3.4, 0), (7.4, 2.6, 7.0, 2), (9.6, 2.4, 10.8, 0), (12.0, 2.4, 14.4, 3),
          (13.8, 2.0, 15.4, 8), (4.0, 2.0, 1.6, 9), (10.8, 2.0, 12.8, 7)]


SPIKES_SHORT = [(3.4, 2.4, 1.2, 6), (6.2, 2.6, 5.4, 3), (8.8, 2.6, 9.6, 2), (11.4, 2.4, 13.4, 5), (7.6, 2.0, 7.2, 8)]


def ruby_grass(spikes=None):
    spikes = spikes or SPIKES
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    owner = {}
    for k, (bx, w, tx, ty) in enumerate(spikes):  # 後畫的蓋前面：長葉在前
        for y in range(ty, 16):
            f = (y - ty) / max(1, 15 - ty)          # 0 尖端 → 1 底部
            cx = tx + (bx - tx) * f
            half = max(0.5, w / 2 * f ** 0.8)
            for x in range(16):
                d = x + 0.5 - cx
                if abs(d) <= half:
                    owner[(x, y)] = (k, f, d / half)
    for (x, y), (k, f, u) in owner.items():
        lvl = 5.2 - f * 4.4                           # 尖端亮、底部暗
        lvl += -1 if u > 0.3 else (0.6 if u < -0.3 else 0)   # 左緣受光、右緣陰影
        img.putpixel((x, y), RUBY[max(0, min(5, round(lvl)))])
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
    return f


# ------------------------------------------------------------------ preview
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
    ruby2 = ruby_grass(SPIKES_SHORT)
    tex = {'labyrinth_terrarium_moss': tm, 'labyrinth_lilac_moss': lm, 'labyrinth_cobalt_grass_top': top,
           'labyrinth_cobalt_grass_side': side, 'labyrinth_cobalt_leaves': leaves, 'labyrinth_ruby_grass': ruby,
           'labyrinth_ruby_grass_short': ruby2}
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
    sheets = [
        panel('1 labyrinth_terrarium_moss (+carpet)  vs  Sky labyrinth_teal_moss',
              [('palette: base 6 + emerald 3', swatches(TERRA + EMERALD)), ('terrarium 64 px sheet, 3x3 (= 12x12 blocks)', tile3(tms[0], 2)),
               ('Sky teal_moss, same 12x12 blocks', tile3(tile3(teal, 1).resize((48, 48)).resize((192, 192), Image.NEAREST) if False else Image.new('RGBA',(1,1)), 1) if False else tile3(sheet4(teal), 2))]),
        panel('2 labyrinth_lilac_moss repaint (S x0.75, H -10)',
              [('old palette', swatches(R3.LILAC_MOSS)), ('new palette', swatches(lcols)), ('old 3x3', tile3(old_lilac)),
               ('new 3x3', tile3(lm))]),
        panel('3 labyrinth_cobalt_grass + labyrinth_cobalt_leaves',
              [('grass palette', swatches(COBALT)), ('top 3x3', tile3(top)), ('top over side x3', grass_row),
               ('leaves palette', swatches(LEAF)), ('leaves 3x3', tile3(leaves))]),
        panel('4 labyrinth_ruby_grass (cross)',
              [('palette', swatches(RUBY)), ('on white terracotta', on_floor(ruby, plant2=ruby2, floor_name='white_terracotta')),
               ('on pink terracotta', on_floor(ruby, plant2=ruby2, floor_name='pink_terracotta')),
               ('on polished granite', on_floor(ruby, plant2=ruby2, floor_name='polished_granite'))]),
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
    print(f'寫入 貼圖 {len(tex)} 張、JSON {len(files)} 個')


if __name__ == '__main__':
    main()
