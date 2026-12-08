#!/usr/bin/env python3
"""路線 A（M1）Rainbow Fields 地表方塊貼圖：軟灰紫岩（淺／中／深）、暖棕土、米黃沙岩、米黃沙，Gordo 噴水柱頂面，嚮導晶標底座。

工法 B＋C：原版同類貼圖當結構骨架（翻轉＋環面位移），依明度線性對應到 Step 2 色相偏移色階（見 linmap）。
路線 A 的要求是「低噪點、高明度、柔色階」：岩石用 calcite 骨架（大塊圓潤像素簇、噪點少），色階跨度壓在 ΔLum 0.22~0.30。

材質設定卡（Step 0）
- sr2_soft_rock 系列：Rainbow Fields 的圓潤巨岩與懸崖。現實參照：風化流紋岩凝灰岩、淡紫灰石灰岩（表面被雨水磨圓、啞光、細粒）。
  啞光岩石 → 柔和窄明度跨度、2~6 px 圓潤像素簇、不畫刺眼高光。主色取 SR2 迷宮磚 #837B87 往亮推（frame 色票：遠景岩壁偏藍紫）。
  原版基準：block/calcite（圓潤大簇、低噪）——只借簇的密度與圓度，色階全部重畫。淺／中／深三階用不同位移，避免並排時同紋。
- sr2_soil：草下 1~2 格的暖棕土，只在懸崖斷面與草方塊側面露出。現實參照：濕潤的壤土。原版基準：block/dirt。
  草方塊側面直接用同一張貼圖，所以和下面的土方塊無縫接上。
- sr2_sandstone：海岸米黃沙岩。現實參照：細粒石英砂岩。原版基準：block/sandstone_top（柔和砂粒簇）。
- sr2_sand：海岸米黃沙。現實參照：珊瑚碎屑白沙。原版基準：block/sand。
- gordo_geyser_top：軟灰紫岩上一個圓形熱泉噴口（深青水面、淺青內緣、亮白泡沫點）。側面沿用 sr2_soft_rock。
- guide_beacon_top / _side：淺灰紫岩底座，頂面嵌一圈青色導引環，側面一條青色光帶；發光由方塊亮度與 BER 處理。

原版骨架從 Minecraft 26.3 client jar 讀（build/moddev/artifacts/minecraft-patched-26.3*.jar 或 MC_CLIENT_JAR）。
這些都是新檔；寫入前若檔案已存在會先備份到 .texture_backups/2026-12-08_route_a_rf/。預覽：build/previews/route_a_rf.png。
用法（專案根目錄）：python -I docs/art_spec_v7/terrain/paint_route_a_rf.py [--dry-run]
"""
from __future__ import annotations

import colorsys
import io
import os
import shutil
import sys
import zipfile
from pathlib import Path

from PIL import Image

OUT = Path('src/main/resources/assets/mcslime/textures/block')
BACKUP = Path('.texture_backups/2026-12-08_route_a_rf')
DRY = '--dry-run' in sys.argv


def vanilla_jar() -> Path:
    if os.environ.get('MC_CLIENT_JAR'):
        return Path(os.environ['MC_CLIENT_JAR'])
    for j in sorted(Path('build/moddev/artifacts').glob('minecraft-patched-26.3*.jar')):
        if not j.name.endswith('-sources.jar'):
            return j
    raise SystemExit('找不到 Minecraft 26.3 client jar，請設 MC_CLIENT_JAR')


_ZIP = zipfile.ZipFile(vanilla_jar())


def vanilla(name: str) -> Image.Image:
    return Image.open(io.BytesIO(_ZIP.read(f'assets/minecraft/textures/block/{name}.png'))).convert('RGBA')


def hexrgb(h: str):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))


def toward(h: float, target: float, deg: float) -> float:
    d = ((target - h + 180) % 360) - 180
    step = max(-abs(deg), min(abs(deg), d))
    return (h + step) % 360


def ramp(base: str, n: int, v_lo: float, v_hi: float, *, warm=14.0, cold=20.0, cold_target=250.0,
         s_dark=1.15, s_light=0.7, s_cap=0.85):
    """n 階（0 最暗 → n-1 最亮）；亮部往黃、降飽和，暗部往冷（藍紫）、飽和度微升（啞光岩石）。"""
    r, g, b = hexrgb(base)
    h, s, _ = colorsys.rgb_to_hsv(r, g, b)
    h *= 360
    mid = 0.55
    out = []
    for i in range(n):
        t = i / (n - 1)
        v = v_lo + (v_hi - v_lo) * (t ** 0.92)
        if t >= mid:
            k = (t - mid) / (1 - mid)
            hh, ss = toward(h, 55.0, warm * k), s * (1 - (1 - s_light) * k)
        else:
            k = (mid - t) / mid
            hh, ss = toward(h, cold_target, cold * k), s * (1 + (s_dark - 1) * k)
        rr, gg, bb = colorsys.hsv_to_rgb(hh / 360, min(ss, s_cap), v)
        out.append((round(rr * 255), round(gg * 255), round(bb * 255)))
    return out


def lum(p) -> float:
    return 0.2126 * p[0] + 0.7152 * p[1] + 0.0722 * p[2]


def transform(im: Image.Image, flip=True, dx=0, dy=0) -> Image.Image:
    if flip:
        im = im.transpose(Image.FLIP_LEFT_RIGHT)
    if dx or dy:
        w, h = im.size
        out = Image.new('RGBA', im.size)
        for y in range(h):
            for x in range(w):
                out.putpixel(((x + dx) % w, (y + dy) % h), im.getpixel((x, y)))
        im = out
    return im


def remap(src: Image.Image, colors) -> Image.Image:
    w, h = src.size
    pts = [(x, y) for y in range(h) for x in range(w) if src.getpixel((x, y))[3] > 0]
    vals = sorted({round(lum(src.getpixel(p)), 1) for p in pts})
    out = src.copy()
    n = len(colors)
    for x, y in pts:
        r = vals.index(round(lum(src.getpixel((x, y))), 1))
        idx = round(r / max(1, len(vals) - 1) * (n - 1)) if len(vals) <= n else min(n - 1, int(r * n / len(vals)))
        out.putpixel((x, y), colors[idx] + (255,))
    return out


def linmap(src: Image.Image, colors) -> Image.Image:
    """依明度「線性」對應色階（2%~98% 分位裁切）：保留原版骨架以中間調為主的分布。
    排名均分（remap）會把每一階拉成等面積，calcite／dirt 這類低噪骨架反而被放大成斜紋，路線 A 改用這個。"""
    w, h = src.size
    lums = sorted(lum(src.getpixel((x, y))) for y in range(h) for x in range(w))
    lo, hi = lums[4], lums[-5]
    out = src.copy()
    n = len(colors)
    for y in range(h):
        for x in range(w):
            t = min(1.0, max(0.0, (lum(src.getpixel((x, y))) - lo) / max(1e-6, hi - lo)))
            out.putpixel((x, y), colors[min(n - 1, int(t * n))] + (255,))
    return out


def surface(skeleton, base, v_lo, v_hi, roll, n=6, **kw):
    pal = ramp(base, n, v_lo, v_hi, **kw)
    return linmap(transform(vanilla(skeleton), True, *roll), pal), pal


def vent(rock: Image.Image) -> Image.Image:
    """軟灰紫岩中央的圓形熱泉噴口：外緣 1 px 次暗岩（接觸陰影）、深青水、淺青內緣、左上泡沫亮點。"""
    out = rock.copy()
    water_dark, water, water_light, foam = (31, 98, 110), (42, 139, 146), (88, 189, 186), (196, 232, 226)
    rim = ramp('#8f84a0', 6, 0.40, 0.62)[1]
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d < 4.6:
                c = water_dark if d < 1.9 else water if d < 3.4 else water_light
                if x + y < 13 and 2.0 < d < 3.4:
                    c = water_light   # 左上受光的水面
                out.putpixel((x, y), c + (255,))
            elif d < 5.5:
                out.putpixel((x, y), rim + (255,))
    for p in [(5, 5), (6, 5), (5, 6), (9, 4), (10, 4)]:
        out.putpixel(p, foam + (255,))
    return out


def beacon_top(rock: Image.Image) -> Image.Image:
    """淺灰紫岩頂面，外圈 1 px 斜面邊框，中央一圈青色導引環（2 px 寬），環內保留岩面。"""
    out = rock.copy()
    ring, ring_dark, ring_light = (72, 190, 178), (44, 132, 140), (150, 226, 214)
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 4.2 < d < 6.2:
                out.putpixel((x, y), (ring_light if x + y < 14 else ring if x + y < 17 else ring_dark) + (255,))
    pal = ramp('#bdb2c9', 6, 0.56, 0.84)
    for i in range(16):
        out.putpixel((i, 0), pal[5] + (255,))
        out.putpixel((0, i), pal[5] + (255,))
        out.putpixel((i, 15), pal[1] + (255,))
        out.putpixel((15, i), pal[1] + (255,))
    return out


def beacon_side(rock: Image.Image) -> Image.Image:
    """淺灰紫岩側面（底座高 10 px，用 y 6..15），y=9..10 一條青色光帶，上下各 1 px 次暗接縫。"""
    out = rock.copy()
    band, band_light = (72, 190, 178), (150, 226, 214)
    seam = ramp('#bdb2c9', 6, 0.56, 0.84)[1]
    for x in range(16):
        out.putpixel((x, 8), seam + (255,))
        out.putpixel((x, 9), (band_light if x % 4 != 3 else band) + (255,))
        out.putpixel((x, 10), band + (255,))
        out.putpixel((x, 11), seam + (255,))
        out.putpixel((x, 6), ramp('#bdb2c9', 6, 0.56, 0.84)[5] + (255,))   # 頂緣受光斜面
    return out


def build() -> dict[str, Image.Image]:
    out = {}
    out['sr2_soft_rock_light'], _ = surface('calcite', '#c3b9cf', 0.62, 0.86, (3, 5), n=6)
    out['sr2_soft_rock'], _ = surface('calcite', '#a596b4', 0.50, 0.76, (9, 2), n=6)
    out['sr2_soft_rock_dark'], _ = surface('calcite', '#7d7092', 0.38, 0.63, (13, 10), n=6)
    out['sr2_soil'], _ = surface('dirt', '#8f6b52', 0.38, 0.62, (5, 7), n=6, cold_target=330, cold=18)
    out['sr2_sandstone'], _ = surface('sandstone_top', '#dcc79c', 0.66, 0.90, (4, 3), n=6, cold_target=20, cold=12)
    out['sr2_sand'], _ = surface('sand', '#e6d5ae', 0.72, 0.94, (7, 9), n=6, cold_target=25, cold=10)
    out['gordo_geyser_top'] = vent(out['sr2_soft_rock'])
    light = surface('calcite', '#c3b9cf', 0.60, 0.84, (11, 7), n=6)[0]
    out['guide_beacon_top'] = beacon_top(light)
    out['guide_beacon_side'] = beacon_side(light)
    return out


def main():
    imgs = build()
    names = [a for a in sys.argv[1:] if not a.startswith('--')] or list(imgs)
    sheet = Image.new('RGBA', (len(names) * 52, 52), (40, 40, 48, 255))
    for i, n in enumerate(names):
        tile = Image.new('RGBA', (48, 48))
        for ty in range(3):
            for tx in range(3):
                tile.paste(imgs[n], (tx * 16, ty * 16))
        sheet.paste(tile, (i * 52 + 2, 2))
        if DRY:
            continue
        dst = OUT / f'{n}.png'
        if dst.exists():
            BACKUP.mkdir(parents=True, exist_ok=True)
            shutil.copy2(dst, BACKUP / dst.name)
        imgs[n].save(dst)
        print('wrote', dst)
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save('build/previews/route_a_rf.png')
    print('preview build/previews/route_a_rf.png')


if __name__ == '__main__':
    main()
