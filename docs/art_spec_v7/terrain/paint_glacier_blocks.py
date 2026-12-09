#!/usr/bin/env python3
"""Powderfall 冰川重塑（雙重冰川幾何）的四種低噪方塊貼圖。共用 paint_route_a_rf.py 的 ramp／vanilla 工具（不執行它的 main）。

材質設定卡（Step 0）
- glacier_snow_cap（頂／側）：巨型冰浪、冰巨石頂上 2~3 格厚的圓潤雪冠。物理：鬆軟壓實的粉雪，啞光、窄明度跨度
  （V 0.86~0.97），只有大而淡的風吹圓簇。現實參照：冰川頂的雪簷（cornice）、被風磨圓的雪丘。原版基準：block/calcite
  （柔和大圓簇）；側面上 4~7 px 是雪冠、下緣做成圓弧下垂的雪簷（1 px 次暗接觸陰影），下面露出冰芯色，接在冰芯上。
  比 sr2_snow（#9CD4DE）更白，讓雪冠在冰浪上讀得出來。
- glacier_deep_ice：冰浪、冰牙、肋拱的不透光冰心（外面包 2 格半透明冰殼）。物理：深處受壓的冰川冰，氣泡少、顏色更深藍。
  深冰藍 6 色、柔和的斜向壓力帶、2~3 px 淺色氣泡簇；不透光，不自發光，靠冰殼透出層次。現實參照：冰川藍冰、冰洞深處。
  原版基準：block/blue_ice.png（借密度，紋理改成壓力帶＋氣泡）。
- glacier_icicle：冰浪拱門與冰牙下垂的冰柱。物理：近白、半透明的冰柱（冰柱由融水逐層凍結，表面帶縱向滴流紋）。
  淺冰藍白 5 色、縱向 1 px 亮紋＋兩側緩衝，alpha 168~224；模型 light_emission 15 自發光，不放真光源。
  現實參照：屋簷冰柱、冰川冰瀑。原版基準：block/ice.png（只借半透明，紋理改成縱向）。
- glacier_ice_core：冰浪、冰牙與冰柱的本體。物理：半透明、微發光的冰藍冰（模型 light_emission 15：低光度會被原版光照圖染成暖黃，15 才是中性白；不放真光源）。
  高反光但 SR2 是光滑手繪 → 低噪：斜向大色帶＋2 條斜向高光條，透明度 204~232。現實參照：冰川藍冰、冰洞的透光冰壁。
  原版基準：block/ice（斜向高光條的比例），結構重畫成平滑色帶。
- chiseled_monolith_ice（側／頂）：內圈層層錯落的切角冰巨石。物理：堅硬緻密的鈷藍冰，乳白裂紋。V 0.50~0.92，
  縱向大切面色帶（3~5 px 寬，微差 2 階）＋一條跨邊界的乳白裂紋（下側 1 px 次暗陰影）。現實參照：冰山斷面的藍冰、
  南極的藍冰原（blue ice）。原版基準：block/blue_ice（明度跨度）；巨石是整片同方塊，所以不畫外框，避免平鋪成網格。
- cracked_ground_ice：低平台的青色龜裂硬冰。物理：硬、亮、龜裂。以環面 Voronoi 做 3~4 px 大小不等的冰片，
  裂縫亮白（乳白冰晶）＋右下 1 px 深青（裂縫深度），每片冰左上提亮 1 階。現實參照：貝加爾湖的龜裂冰面。
  原版基準：block/packed_ice（明度與色相），結構換成龜裂多邊形。

- aurora_crack：冰巨石縫隙裡的極光冰縫（平貼地面、可穿過、模型自發光）。物理：冰裂縫中透出的極光，80/20：
  縫心 1 px 高飽和亮色、兩側 1 px 低透明暈光，其餘透明。動畫 4 幀（青綠 → 青 → 紫 → 洋紅，來回、插值），
  frametime 40。現實參照：冰川裂隙（crevasse）透出的藍光。原版基準：無（自訂發光層，照工法 E 只畫發光像素）。

寫入前若檔案已存在先備份到 .texture_backups/2026-12-09_glacier_blocks/。預覽：build/previews/glacier_blocks.png。
用法（專案根目錄或 worktree，設 MC_CLIENT_JAR 指向 26.3 client jar）：
  python -I docs/art_spec_v7/terrain/paint_glacier_blocks.py [--dry-run]
"""
from __future__ import annotations

import importlib.util
import json
import math
import shutil
import sys
from pathlib import Path

from PIL import Image

_spec = importlib.util.spec_from_file_location('rf', Path(__file__).with_name('paint_route_a_rf.py'))
rf = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rf)

OUT = rf.OUT
BACKUP = Path('.texture_backups/2026-12-09_glacier_blocks')
DRY = '--dry-run' in sys.argv
TAU = math.tau


def quant(field, pal, alpha=None):
    """field[y][x] in 0..1 → palette index (clamped)."""
    im = Image.new('RGBA', (16, 16))
    n = len(pal)
    for y in range(16):
        for x in range(16):
            i = max(0, min(n - 1, int(field[y][x] * n)))
            a = 255 if alpha is None else alpha(x, y, i)
            im.putpixel((x, y), pal[i] + (a,))
    return im


def snow_top():
    img, _ = rf.surface('calcite', '#d0eaf1', 0.86, 0.97, (5, 3), n=5, cold_target=230, cold=12, warm=8)
    return img


def ice_pal():
    return rf.ramp('#5eb0da', 5, 0.66, 0.92, warm=8, cold=14, cold_target=225, s_light=0.55)


def ice_field():
    f = [[0.0] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            v = 0.50 + 0.12 * math.sin(TAU * (x + 2 * y) / 16) + 0.06 * math.sin(TAU * (3 * x - y) / 16 + 1.3)
            f[y][x] = v
    # two diagonal highlight streaks (up-right, 1 px wide), like vanilla ice's sheen but smooth
    for sx, sy, ln in ((2, 13, 6), (10, 6, 3)):
        for k in range(ln):
            x, y = (sx + k) % 16, (sy - k) % 16
            f[y][x] = 0.99
            f[(y + 1) % 16][x] = max(f[(y + 1) % 16][x], 0.78)   # cushion under the streak
    return f


def ice_core():
    pal = ice_pal()
    return quant(ice_field(), pal, alpha=lambda x, y, i: (150, 158, 168, 182, 204)[i])


def deep_ice():
    """Opaque deep glacier ice seen through the shell: darker blue, soft vertical pressure bands, a few
    pale air-bubble clusters."""
    pal = rf.ramp('#3d7fc2', 6, 0.42, 0.74, warm=8, cold=16, cold_target=235, s_light=0.6, s_cap=0.75)
    f = [[0.0] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            f[y][x] = (0.45 + 0.13 * math.sin(TAU * (x + 0.3 * y) / 16 * 2 + 0.8) + 0.07 * math.sin(TAU * (2 * x - 3 * y) / 16)
                       + 0.05 * math.sin(TAU * (5 * x + y) / 16 + 1.7))
    for cx, cy in ((3, 4), (11, 10), (8, 1), (14, 6)):   # bubble clusters, 2-3 px
        for dx, dy in ((0, 0), (1, 0), (0, 1)):
            f[(cy + dy) % 16][(cx + dx) % 16] = 0.86 if (dx, dy) == (0, 0) else 0.72
    return quant(f, pal)


def icicle():
    """Pale, see-through icicle ice: vertical drip streaks, more opaque where the streaks are bright."""
    pal = rf.ramp('#cdeefa', 5, 0.80, 0.99, warm=6, cold=10, cold_target=215, s_light=0.35, s_cap=0.30)
    f = [[0.0] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            f[y][x] = (0.40 + 0.20 * math.sin(TAU * 2 * x / 16 + 0.4) + 0.09 * math.sin(TAU * (x + y) / 16)
                       + 0.07 * math.sin(TAU * (3 * x - 2 * y) / 16 + 2.1))
    # drip streaks: 1 px wide, 4-9 px long, a softer px each side (torus-wrapped)
    for sx, sy, ln in ((2, 1, 8), (6, 9, 5), (11, 4, 9), (14, 12, 4)):
        for k in range(ln):
            y = (sy + k) % 16
            f[y][sx] = 0.99
            for dx in (-1, 1):
                q = (sx + dx) % 16
                f[y][q] = max(f[y][q], 0.70)
    return quant(f, pal, alpha=lambda x, y, i: (168, 180, 192, 206, 224)[i])


def snow_side():
    top = snow_top()
    ice = quant(ice_field(), ice_pal())
    out = ice.copy()
    snow_pal = sorted({top.getpixel((x, y))[:3] for y in range(16) for x in range(16)}, key=rf.lum)
    shade = snow_pal[0]
    for x in range(16):
        # a rounded cornice: 4-7 px deep, two lobes per tile
        edge = 5 + round(1.4 * math.cos(TAU * 2 * x / 16) + 0.6 * math.sin(TAU * x / 16 + 0.7))
        for y in range(edge):
            out.putpixel((x, y), top.getpixel((x, (y + 6) % 16)))
        out.putpixel((x, edge), shade + (255,))   # contact shadow under the lip
    return out


def monolith_pal():
    return rf.ramp('#5a80da', 6, 0.50, 0.92, warm=10, cold=16, cold_target=255, s_light=0.6, s_cap=0.72)


def crack_path(seed_pts):
    pts = set()
    for (x0, y0), (x1, y1) in zip(seed_pts, seed_pts[1:]):
        steps = max(abs(x1 - x0), abs(y1 - y0))
        for k in range(steps + 1):
            t = k / max(1, steps)
            pts.add((round(x0 + (x1 - x0) * t) % 16, round(y0 + (y1 - y0) * t) % 16))
    return pts


def monolith(top=False, cracked=True):
    pal = monolith_pal()
    f = [[0.0] * 16 for _ in range(16)]
    # vertical facets: bands 3-5 px wide with a slight value step; lighter toward the top of the face
    bands = [0, 4, 7, 12]
    lv = [0.52, 0.40, 0.60, 0.46]
    for y in range(16):
        for x in range(16):
            b = max(i for i, s in enumerate(bands) if s <= x)
            v = lv[b] + 0.08 * math.sin(TAU * (y + 2 * x) / 16)
            if top:
                v = 0.55 + 0.12 * math.sin(TAU * (x + y) / 16) + 0.06 * math.sin(TAU * (2 * x - y) / 16)
            f[y][x] = v
        if not top:
            for s in bands:   # each facet's left edge catches light
                f[y][s] = max(f[y][s], 0.70)
    im = quant(f, pal)
    if not cracked:
        return im
    milky = (206, 222, 248)
    cushion = pal[4]
    path = [(2, 3), (5, 6), (6, 9), (9, 12)] if not top else [(3, 5), (7, 7), (11, 6)]
    crack = crack_path(path)
    branch = crack_path([(5, 6), (8, 5)] if not top else [(7, 7), (8, 10)])
    for (x, y) in crack | branch:
        im.putpixel((x, y), milky + (255,))
    for (x, y) in crack | branch:   # depth: 1 px cushion right/below, never the darkest step
        for dx, dy in ((1, 0), (0, 1)):
            q = ((x + dx) % 16, (y + dy) % 16)
            if q not in crack and q not in branch:
                im.putpixel(q, pal[1] + (255,))
        q = ((x - 1) % 16, y)
        if q not in crack and q not in branch:
            im.putpixel(q, cushion + (255,))
    return im


def cracked_ground():
    pal = rf.ramp('#84d0de', 6, 0.60, 0.94, warm=8, cold=14, cold_target=220, s_light=0.6)
    seeds = [(3, 3), (11, 2), (7, 9), (14, 11), (2, 13)]
    shades = [0.52, 0.62, 0.46, 0.58, 0.66]

    def d(a, b):
        dx = min(abs(a[0] - b[0]), 16 - abs(a[0] - b[0]))
        dy = min(abs(a[1] - b[1]), 16 - abs(a[1] - b[1]))
        return math.hypot(dx, dy)

    f = [[0.0] * 16 for _ in range(16)]
    owner = [[0] * 16 for _ in range(16)]
    edge = set()
    for y in range(16):
        for x in range(16):
            ds = sorted((d((x + 0.5, y + 0.5), (sx + 0.5, sy + 0.5)), i) for i, (sx, sy) in enumerate(seeds))
            owner[y][x] = ds[0][1]
            f[y][x] = shades[ds[0][1]]
            if ds[1][0] - ds[0][0] < 0.62:
                edge.add((x, y))
    im = quant(f, pal)
    for y in range(16):   # each plate's top-left rim one step lighter
        for x in range(16):
            if (x, y) in edge:
                continue
            o = owner[y][x]
            if owner[(y - 1) % 16][x] != o or owner[y][(x - 1) % 16] != o or ((x, (y - 1) % 16) in edge) or (((x - 1) % 16, y) in edge):
                c = im.getpixel((x, y))[:3]
                i = pal.index(c) if c in pal else 3
                im.putpixel((x, y), pal[min(5, i + 1)] + (255,))
    for (x, y) in edge:
        im.putpixel((x, y), pal[5] + (255,))
    for (x, y) in edge:   # crack depth on the lower-right side
        for q in (((x + 1) % 16, y), (x, (y + 1) % 16)):
            if q not in edge:
                im.putpixel(q, pal[1] + (255,))
    return im


AURORA = [(70, 226, 206), (92, 200, 236), (168, 130, 236), (226, 96, 204)]


def aurora_crack():
    """16x64 animation strip: a jagged seam across the tile (wrapping), core + halo, recoloured per frame."""
    core = crack_path([(-1, 9), (3, 7), (6, 8), (9, 5), (12, 6), (16, 9)]) | crack_path([(6, 8), (8, 12), (7, 15)])
    core = core | {(x, (y + 1) % 16) for (x, y) in core}   # 2 px wide so it reads from a distance
    halo = set()
    for (x, y) in core:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (0, 2), (0, -2)):
            q = ((x + dx) % 16, (y + dy) % 16)
            if q not in core:
                halo.add(q)
    strip = Image.new('RGBA', (16, 16 * len(AURORA)))
    for f, c in enumerate(AURORA):
        light = tuple(min(255, v + 40) for v in c)
        for (x, y) in halo:
            strip.putpixel((x, y + 16 * f), c + (150,))
        for (x, y) in core:
            strip.putpixel((x, y + 16 * f), light + (236,))
    return strip


def build():
    return {
        'glacier_snow_cap': snow_top(),
        'glacier_snow_cap_side': snow_side(),
        'glacier_ice_core': ice_core(),
        'glacier_icicle': icicle(),
        'glacier_deep_ice': deep_ice(),
        'chiseled_monolith_ice': monolith(cracked=False),
        'chiseled_monolith_ice_cracked': monolith(),
        'chiseled_monolith_ice_top': monolith(top=True, cracked=False),
        'cracked_ground_ice': cracked_ground(),
        'aurora_crack': aurora_crack(),
    }


def main():
    imgs = build()
    names = list(imgs)
    sheet = Image.new('RGBA', (len(names) * 52, 52), (40, 40, 48, 255))
    for i, n in enumerate(names):
        tile = Image.new('RGBA', (48, 48))
        for ty in range(3):
            for tx in range(3):
                tile.paste(imgs[n].crop((0, 0, 16, 16)), (tx * 16, ty * 16))
        bg = Image.new('RGBA', (48, 48), (40, 40, 48, 255))
        sheet.paste(Image.alpha_composite(bg, tile), (i * 52 + 2, 2))
        if DRY:
            continue
        dst = OUT / f'{n}.png'
        if dst.exists():
            BACKUP.mkdir(parents=True, exist_ok=True)
            shutil.copy2(dst, BACKUP / dst.name)
        imgs[n].save(dst)
        if imgs[n].height > 16:   # animation strip
            meta = {'animation': {'interpolate': True, 'frametime': 40, 'frames': [0, 1, 2, 3, 2, 1]}}
            dst.with_name(dst.name + '.mcmeta').write_text(json.dumps(meta, indent=2) + chr(10), encoding='utf-8')
        print('wrote', dst)
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save('build/previews/glacier_blocks.png')
    print('preview build/previews/glacier_blocks.png')


if __name__ == '__main__':
    main()
