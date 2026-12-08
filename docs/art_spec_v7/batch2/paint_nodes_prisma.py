"""第二批：資源節點與 Grey Labyrinth 的 Prisma 機關貼圖。

設定卡見同目錄 MATERIAL_BRIEF.md。色階、骨架重映射共用 docs/art_spec_v7/terrain/paint_terrain.py。
- 資源節點（工法 C）：原版同類方塊當骨架，依明度排名重映射到各資源的色相偏移色階。
  色階的固有色取自原本貼圖的中位色，保住每種資源原來的顏色辨識。
- Prisma 機關（工法 B-2 雕紋／金屬方塊規則）：灰藍古石底＋1 px 斜面外框＋金色飾條，
  中央圖樣左右對稱；發光的部分（鏡片、音叉晶體、導管、螢幕）用高飽和焦點色，面積控制在 20% 左右。

用法：python -I docs/art_spec_v7/batch2/paint_nodes_prisma.py [--dry-run] [名稱 ...]
寫入前備份到 .texture_backups/2026-12-08_batch2_nodes_prisma/。預覽圖：build/previews/batch2_paint.png
"""
from __future__ import annotations

import colorsys
import math
import shutil
import statistics
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'terrain'))
import paint_terrain as pt  # noqa: E402

OUT = Path('src/main/resources/assets/mcslime/textures/block')
BACKUP = Path('.texture_backups/2026-12-08_batch2_nodes_prisma')
DRY = '--dry-run' in sys.argv
ORIG: dict[str, Image.Image] = {}


def orig(name):
    """原本的貼圖（優先讀備份，重跑時才不會拿自己的輸出當來源）。"""
    if name not in ORIG:
        b = BACKUP / OUT / f'{name}.png'
        ORIG[name] = Image.open(b if b.exists() else OUT / f'{name}.png').convert('RGBA')
    return ORIG[name]


def van(name):
    """原版貼圖的第一格（sculk、magma 是動畫長條）。"""
    return pt.vanilla(name).crop((0, 0, 16, 16))


def hexs(rgb):
    return '#%02x%02x%02x' % tuple(rgb[:3])


def ramp(base, n, lo, hi, **kw):
    return pt.ramp(base, n, lo, hi, **kw)


def scale_sv(rgb, s_mul=1.0, v_mul=1.0):
    h, s, v = colorsys.rgb_to_hsv(*(c / 255 for c in rgb[:3]))
    r, g, b = colorsys.hsv_to_rgb(h, min(0.9, s * s_mul), min(0.97, v * v_mul))
    return round(r * 255), round(g * 255), round(b * 255)


def new(color=(0, 0, 0, 0)):
    return Image.new('RGBA', (16, 16), color)


def put(im, x, y, c, a=255):
    im.putpixel((x % 16, y % 16), tuple(c[:3]) + (a,))


# ---------------------------------------------------------------- 資源節點
CRYSTAL = ('aqua_glass', 'black_indigonium', 'drift_crystal', 'jellystone', 'radiant_ore',
           'strange_diamond', 'tin_petal')
SKELETON = {**{k: ('amethyst_block', True, 0, 0) for k in CRYSTAL},
            'perfect_snowflake': ('packed_ice', True, 0, 0),
            'slime_fossil': ('calcite', True, 5, 3),
            'deep_brine': ('honey_block_side', False, 0, 0),
            'primordy_oil': ('honey_block_side', True, 7, 0),
            'dream_bubble': ('honey_block_top', False, 3, 5),
            'silky_sand': ('sand', True, 0, 0),
            'lava_dust': ('magma', True, 4, 4),
            'wild_honey': ('honey_block_side', True, 0, 8),
            'sun_sap': ('honey_block_top', True, 0, 0),
            'royal_jelly': ('honey_block_top', False, 8, 0),
            'buzz_wax': ('honeycomb_block', False, 0, 0),
            'magma_comb': ('honeycomb_block', True, 4, 0)}


def node_res(res):
    src = orig(f'node_res_{res}')
    px = sorted((p for p in src.get_flattened_data() if p[3] > 0), key=pt.lum)
    base = px[len(px) * 3 // 5]
    vs = [max(p[:3]) / 255 for p in px]
    hi = min(0.96, max(vs))
    lo = max(0.10, min(vs) * 0.95, hi - 0.55)          # 總跨度 ≤ 0.55：深縫不要直接貼著最亮點
    skel, flip, dx, dy = SKELETON[res]
    n = 6 if skel != 'calcite' else 5
    return pt.remap(pt.transform(van(skel), flip, dx, dy), ramp(hexs(base), n, lo, hi, warm=10, cold=28))


def nodes():
    out = {f'node_res_{r}': node_res(r) for r in SKELETON}
    # 礦堆岩石：tuff 骨架，偏暖的淺灰褐（SR2 節點岩石比周圍石頭亮、帶一點沙色）
    out['sr2_part_rock'] = pt.remap(pt.transform(van('tuff'), True, 3, 0), ramp('#9c917f', 6, 0.30, 0.74))
    # 蜂巢外殼：bee_nest_side 的水平紙層，米褐色，和橘色的蜜分開
    out['sr2_part_hive'] = pt.remap(pt.transform(van('bee_nest_side'), False, 0, 2), ramp('#b39466', 6, 0.40, 0.80, warm=10, cold=28))
    # 樹樁：oak_log 樹皮，深褐
    out['sr2_part_wood'] = pt.remap(pt.transform(van('oak_log'), True, 5, 0), ramp('#6e4c2f', 6, 0.18, 0.56))
    # 礦物節點的預設晶體（還沒決定資源時）：琥珀色 amethyst 骨架
    out['sr2_part_amber_crystal'] = pt.remap(van('amethyst_block'), ramp('#eea53a', 6, 0.50, 0.96, warm=10, cold=28))
    return out


# ---------------------------------------------------------------- Prisma 機關
STONE = ramp('#6e7684', 6, 0.20, 0.62, cold_target=235)      # 0 最暗 → 5 最亮
GOLD = ramp('#c99a32', 6, 0.30, 0.93)
VIOLET_STONE = ramp('#3d3550', 6, 0.10, 0.42, cold_target=265)


def stone_base(skel='polished_deepslate', pal=STONE, flip=True, dx=0, dy=0):
    return pt.remap(pt.transform(van(skel), flip, dx, dy), pal[1:5])


def bevel(im, pal, inset=0):
    """1 px 斜面外框：上、左亮，下、右暗（工法 B-2）。"""
    a, b = inset, 15 - inset
    for i in range(a, b + 1):
        put(im, i, a, pal[-1]); put(im, a, i, pal[-2])
        put(im, i, b, pal[0]); put(im, b, i, pal[1])
    put(im, a, a, pal[-1]); put(im, b, b, pal[0]); put(im, b, a, pal[2]); put(im, a, b, pal[2])


def gold_trim(im, inset=1):
    bevel(im, GOLD[1:], inset)
    put(im, inset, inset, GOLD[5])


def disc(cx, cy, r):
    return [(x, y) for y in range(16) for x in range(16) if (x - cx) ** 2 + (y - cy) ** 2 <= r * r]


def sphere(im, cx, cy, r, pal, rim=None):
    """球／鏡片：左上受光，依到亮點的距離分階；rim 是 1 px 外圈。"""
    pts = disc(cx, cy, r)
    hx, hy = cx - r * 0.35, cy - r * 0.35
    for x, y in pts:
        d = math.hypot(x - hx, y - hy) / (r * 1.45)
        idx = max(0, min(len(pal) - 1, round((1 - d) * (len(pal) - 1))))
        put(im, x, y, pal[idx])
    if rim:
        for x, y in pts:
            if any((x + ox, y + oy) not in pts for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                put(im, x, y, rim[0] if x + y > cx + cy else rim[1])
    return pts


def framed_panel(skel='polished_deepslate'):
    im = stone_base(skel)
    bevel(im, STONE)
    gold_trim(im, 1)
    return im


def light_source():
    front = framed_panel()
    glow = ramp('#ffd25a', 6, 0.62, 0.98)
    sphere(front, 7.5, 7.5, 4.6, glow, rim=(GOLD[1], GOLD[3]))
    put(front, 6, 5, (255, 250, 222)); put(front, 5, 6, (255, 246, 210))
    side = framed_panel()
    for y in (5, 9):                                   # 兩道散熱槽
        for x in range(4, 12):
            put(side, x, y, STONE[0]); put(side, x, y + 1, STONE[4])
    top = stone_base('lodestone_top', flip=False)
    bevel(top, STONE)
    for x, y in disc(7.5, 7.5, 2.6):
        put(top, x, y, GOLD[2] if x + y > 15 else GOLD[4])
    return {'light_source': front, 'light_source_side': side, 'light_source_top': top}


def radiant_projector():
    front = framed_panel()
    cyan = ramp('#4fdcf0', 6, 0.42, 0.98)
    for y in range(3, 13):                              # 菱形稜鏡，左上兩個刻面亮、右下暗
        w = 5 - abs(y - 7.5) + 0.5
        for x in range(16):
            dx = x - 7.5
            if abs(dx) <= w:
                upper, left = y < 7.5, dx < 0
                idx = 5 if (upper and left) else 4 if upper else 2 if left else 1
                if abs(dx) > w - 1:
                    idx = 0 if not upper or not left else 3
                put(front, x, y, cyan[idx])
    put(front, 6, 5, (240, 255, 255)); put(front, 5, 6, (225, 252, 255))
    side = framed_panel()
    for x, y in [(7, 5), (8, 5), (6, 6), (9, 6), (5, 7), (10, 7), (7, 6), (8, 6), (7, 7), (8, 7), (7, 8), (8, 8), (7, 9), (8, 9), (7, 10), (8, 10)]:
        put(side, x, y, GOLD[4] if y < 8 else GOLD[2])  # 指向箭頭（光束轉向）
    top = framed_panel()
    sphere(top, 7.5, 7.5, 3.2, GOLD[1:], rim=(GOLD[0], GOLD[2]))
    return {'radiant_projector': front, 'radiant_projector_side': side, 'radiant_projector_top': top}


def light_orb():
    out = {}
    for state, pal in (('off', ramp('#56677f', 6, 0.22, 0.62, cold_target=240)),
                       ('on', ramp('#ffe07a', 6, 0.66, 0.98))):
        im = framed_panel()
        sphere(im, 7.5, 7.5, 5.2, pal, rim=(GOLD[1], GOLD[3]))
        out[f'light_orb_{state}'] = im
    return out


def harmonizers():
    colors = {'gold': '#f5c22e', 'blue': '#3f8cff', 'red': '#f04a3e', 'violet': '#b060f0', 'emerald': '#2fd483'}
    out = {}
    for name, hx in colors.items():
        for state in ('off', 'on'):
            im = framed_panel()
            pal = ramp(hx, 6, 0.40, 0.98)
            if state == 'off':
                pal = [scale_sv(c, 0.45, 0.55) for c in pal]
            pts = []
            for y in range(3, 13):                      # 音叉晶體：上下尖、中段 4 px 寬
                w = 2 if 5 <= y <= 10 else 1
                for x in range(8 - w, 8 + w):
                    pts.append((x, y))
            for x, y in pts:
                idx = 4 if x < 7 else 3 if x == 7 else 2 if x == 8 else 1
                if y in (3, 12):
                    idx = 2
                put(im, x, y, pal[idx])
            put(im, 6, 5, pal[5]); put(im, 6, 6, pal[5]); put(im, 7, 4, pal[5])
            for y in (5, 10):                           # 兩道金色調音夾
                for x in (4, 5, 10, 11):
                    put(im, x, y, GOLD[4] if x < 8 else GOLD[2])
            if state == 'on':                           # 晶體外 1 px 光暈（染色的石面）
                halo = scale_sv(pal[3], 0.55, 0.85)
                for x, y in pts:
                    for ox in (-1, 1):
                        q = (x + ox, y)
                        if q not in pts and 2 <= q[0] <= 13 and im.getpixel(q)[:3] not in (GOLD[4], GOLD[2]):
                            put(im, *q, halo)
            out[f'harmonizer_{name}_{state}'] = im
    return out


def energy_conduit():
    out = {}
    for state in ('off', 'on'):
        im = stone_base('polished_deepslate', dx=4)
        pal = ramp('#6ff0ff', 6, 0.50, 0.98) if state == 'on' else ramp('#3c4656', 6, 0.12, 0.34, cold_target=240)
        for i in range(16):                             # 十字導管貫穿整格，相鄰方塊接得上
            for j in range(6, 10):
                for x, y in ((i, j), (j, i)):
                    edge = j in (6, 9)
                    put(im, x, y, STONE[0] if edge else pal[4 if j == 7 else 3])
        for i in range(16):
            for x, y in ((i, 7), (7, i)):
                put(im, x, y, pal[5] if state == 'on' else pal[4])
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):   # 四角金鉚釘
            put(im, x, y, GOLD[4]); put(im, x + 1, y + 1, GOLD[1]); put(im, x + 1, y, GOLD[3]); put(im, x, y + 1, GOLD[2])
        out[f'energy_conduit_{state}'] = im
    return out


def stabilizing_gate():
    im = new()
    field = ramp('#58d8e8', 6, 0.45, 0.95)
    for y in range(16):
        for x in range(16):
            a = 150 if y % 4 else 205                   # 掃描線
            put(im, x, y, field[3] if y % 4 else field[5], a)
    for x, y in ((4, 6), (11, 10), (8, 2), (2, 13)):
        put(im, x, y, field[5], 230)
    for i in range(16):                                 # 2 px 金框（不透明）
        for x, y in ((i, 0), (0, i), (i, 15), (15, i)):
            put(im, x, y, GOLD[4] if x == 0 or y == 0 else GOLD[1])
        for x, y in ((i, 1), (1, i), (i, 14), (14, i)):
            if 1 <= i <= 14:
                put(im, x, y, STONE[2])
    return {'stabilizing_gate': im}


def unstable_wall():
    skel = pt.transform(van('amethyst_block'), True, 0, 0)
    vals = sorted({round(pt.lum(skel.getpixel((x, y)))) for y in range(16) for x in range(16)})
    im = new()
    for y in range(16):
        for x in range(16):
            band = ((x + y) % 16) / 16                   # 對角彩虹帶，週期 16 → 平鋪無縫
            h = (300 + 140 * math.sin(band * 2 * math.pi) * 0.5) % 360
            r = vals.index(round(pt.lum(skel.getpixel((x, y))))) / max(1, len(vals) - 1)
            v = 0.55 + 0.4 * r
            s = 0.55 - 0.25 * r
            c = colorsys.hsv_to_rgb(h / 360, s, v)
            put(im, x, y, tuple(round(k * 255) for k in c), 170 + round(60 * r))
    for x, y in [(3, 2), (4, 3), (4, 4), (5, 5), (11, 8), (12, 9), (12, 10), (13, 11), (7, 12), (8, 13)]:
        put(im, x, y, (255, 228, 250), 235)             # 裂紋亮線
    return {'unstable_wall': im}


def tarr_growth():
    skel = van('sculk')
    pal = ramp('#33204a', 6, 0.08, 0.44, cold_target=280)
    im = pt.remap(skel, pal)
    lum = sorted(((pt.lum(skel.getpixel((x, y))), x, y) for y in range(16) for x in range(16)), reverse=True)
    rainbow = [(255, 92, 186), (92, 226, 255), (255, 222, 92), (160, 110, 255)]
    picked = []
    for _, x, y in lum:                               # 原版 sculk 最亮的斑點 → 2 px 彩虹油膜光簇
        if all(min(abs(x - a), 16 - abs(x - a)) + min(abs(y - b), 16 - abs(y - b)) > 4 for a, b in picked):
            picked.append((x, y))
        if len(picked) == 7:
            break
    for i, (x, y) in enumerate(picked):
        c = rainbow[i % 4]
        put(im, x, y, c)
        put(im, x + 1, y, scale_sv(c, 1.05, 0.62))
        put(im, x, y + 1, scale_sv(c, 1.1, 0.45))
    return {'tarr_growth': im}


def prisma_core_console():
    im = framed_panel()
    screen = ramp('#1c2140', 5, 0.10, 0.30, cold_target=250)
    for y in range(3, 11):
        for x in range(3, 13):
            put(im, x, y, screen[1] if (x + y) % 5 else screen[2])
    for x in range(3, 13):
        put(im, x, 3, screen[0]); put(im, x, 10, GOLD[4])
    for y in range(3, 11):
        put(im, 3, y, screen[0]); put(im, 12, y, GOLD[3])
    bars = [(255, 110, 190), (255, 214, 96), (96, 232, 255)]
    for i, (row, length) in enumerate(((5, 7), (7, 5), (9, 6))):
        for x in range(4, 4 + length):
            put(im, x, row - 0 if row < 10 else 9, bars[i])
    put(im, 11, 5, (236, 244, 255))                     # 游標
    for x, c in ((5, bars[0]), (8, bars[1]), (11, bars[2])):  # 三顆按鈕
        put(im, x - 1, 12, scale_sv(c, 1, 0.75)); put(im, x, 12, c); put(im, x, 13, scale_sv(c, 1, 0.6)); put(im, x - 1, 13, scale_sv(c, 1, 0.5))
    return {'prisma_core_console': im}


def prisma_core_trophy():
    im = pt.remap(van('gold_block'), GOLD[1:])
    bevel(im, GOLD)
    facets = {(True, True): (255, 170, 222), (True, False): (150, 232, 255),
              (False, True): (186, 132, 255), (False, False): (110, 120, 230)}
    for y in range(2, 14):
        w = 6 - abs(y - 7.5) + 0.5
        for x in range(16):
            dx = x - 7.5
            if abs(dx) <= w:
                c = facets[(y < 7.5, dx < 0)]
                if abs(dx) > w - 1:
                    c = scale_sv(c, 1.1, 0.72)
                put(im, x, y, c)
    for x, y in ((6, 4), (5, 5), (6, 5), (5, 6)):
        put(im, x, y, (255, 246, 252))
    return {'prisma_core_trophy': im}


def shadow_sundial_door():
    out = {}
    for state in ('off', 'on'):
        im = stone_base('polished_blackstone', VIOLET_STONE)
        bevel(im, VIOLET_STONE)
        g = GOLD if state == 'on' else [scale_sv(c, 0.6, 0.62) for c in GOLD]
        ring = [(x, y) for x, y in disc(7.5, 7.5, 5.6) if (x - 7.5) ** 2 + (y - 7.5) ** 2 > 4.4 ** 2]
        for x, y in ring:
            put(im, x, y, g[4] if x + y < 15 else g[2])
        for x, y in ((7, 2), (8, 2), (2, 7), (2, 8), (13, 7), (13, 8), (7, 13), (8, 13)):   # 四個時刻記號
            put(im, x, y, g[3])
        core = ramp('#b9a0ff', 5, 0.55, 0.97) if state == 'on' else ramp('#4a3f66', 5, 0.14, 0.32)
        sphere(im, 7.5, 7.5, 3.4, core)
        for i in range(4):                              # 晷針：中心往左上
            put(im, 7 - i, 7 - i, g[5] if state == 'on' else g[3])
        out[f'shadow_sundial_door_{state}'] = im
    return out


def build():
    out = nodes()
    for f in (light_source, radiant_projector, light_orb, harmonizers, energy_conduit, stabilizing_gate,
              unstable_wall, tarr_growth, prisma_core_console, prisma_core_trophy, shadow_sundial_door):
        out.update(f())
    return out


def main():
    names = [a for a in sys.argv[1:] if not a.startswith('--')]
    imgs = build()
    if names:
        imgs = {k: v for k, v in imgs.items() if k in names}
    prev = Path('build/previews')
    prev.mkdir(parents=True, exist_ok=True)
    cols = 8
    rows = (len(imgs) + cols - 1) // cols
    sheet = Image.new('RGBA', (cols * 272, rows * 148), (60, 60, 66, 255))
    for i, (k, im) in enumerate(sorted(imgs.items())):
        x0, y0 = (i % cols) * 272, (i // cols) * 148
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (x0 + 4, y0 + 16))
        tile = Image.new('RGBA', (48, 48))
        for tx in range(3):
            for ty in range(3):
                tile.paste(im, (tx * 16, ty * 16))
        sheet.alpha_composite(tile.resize((128, 128), Image.NEAREST), (x0 + 136, y0 + 16))
        from PIL import ImageDraw
        ImageDraw.Draw(sheet).text((x0 + 4, y0 + 2), k, fill=(230, 230, 230, 255))
        dst = OUT / f'{k}.png'
        if not DRY:
            if dst.exists() and not (BACKUP / dst).exists():
                (BACKUP / dst).parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(dst, BACKUP / dst)
            im.save(dst)
    sheet.save(prev / 'batch2_paint.png')
    print(f'{"（dry-run）" if DRY else ""}{len(imgs)} 張：' + '、'.join(sorted(imgs)))


if __name__ == '__main__':
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding='utf-8')
        except (AttributeError, ValueError):
            pass
    main()
