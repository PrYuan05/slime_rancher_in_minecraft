#!/usr/bin/env python3
"""地形草、葉、石、原木貼圖（Starlight Strand、Ember Valley、Powderfall、Rainbow Fields）。

工法 C：原版同類貼圖當結構骨架，依明度排名重映射到新色階；色階照 Step 2 的色相偏移公式產生
（亮部往黃 +10~20°、降飽和；暗部往冷 15~30°、依材質調飽和）。骨架一律翻轉／環面位移，不和原版逐像素相同，
再疊上各區的特徵簇（星光亮點、焦土、霜紋、極光光點）。

材質設定卡（Step 0）寫在 docs/art_spec_v7/terrain/MATERIAL_BRIEF.md。
原版骨架從本專案的 Minecraft 26.3 client jar 讀（build/moddev/artifacts/minecraft-patched-26.3*.jar 或 MC_CLIENT_JAR）。
寫入前備份到 .texture_backups/2026-12-08_terrain_paint/；預覽圖輸出到 build/previews/terrain_paint.png。
用法（專案根目錄）：python -I docs/art_spec_v7/terrain/paint_terrain.py [--dry-run] [名稱 ...]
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
BACKUP = Path('.texture_backups/2026-12-08_terrain_paint')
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


# ---------- 色階 ----------
def hexrgb(h: str):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))


def toward(h: float, target: float, deg: float) -> float:
    """色相往 target 走 deg 度（走最短方向，不超過 target）。"""
    d = ((target - h + 180) % 360) - 180
    step = max(-abs(deg), min(abs(deg), d))
    return (h + step) % 360


def ramp(base: str, n: int, v_lo: float, v_hi: float, *, warm=15.0, cold=22.0, cold_target=250.0,
         s_dark=1.25, s_light=0.62, s_cap=0.88, gray=False) -> list[tuple[int, int, int]]:
    """n 階（0 最暗 → n-1 最亮）。base 是固有色，落在中間偏亮的位置。"""
    r, g, b = hexrgb(base)
    h, s, _ = colorsys.rgb_to_hsv(r, g, b)
    h *= 360
    mid = 0.55
    out = []
    for i in range(n):
        t = i / (n - 1)
        v = v_lo + (v_hi - v_lo) * (t ** 0.92)
        if gray:
            out.append(tuple(round(v * 255) for _ in range(3)))
            continue
        if t >= mid:
            k = (t - mid) / (1 - mid)
            hh = toward(h, 55.0, warm * k)
            ss = s * (1 - (1 - s_light) * k)
        else:
            k = (mid - t) / mid
            hh = toward(h, cold_target, cold * k)
            ss = s * (1 + (s_dark - 1) * k)
        ss = min(ss, s_cap)
        rr, gg, bb = colorsys.hsv_to_rgb(hh / 360, ss, v)
        out.append((round(rr * 255), round(gg * 255), round(bb * 255)))
    return out


# ---------- 骨架處理 ----------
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


def remap(src: Image.Image, colors, mask=None) -> Image.Image:
    """依明度排名把 src 的每個不透明像素對到 colors（0 最暗）。mask(x, y) 為 False 的像素保留原樣。"""
    w, h = src.size
    pts = [(x, y) for y in range(h) for x in range(w)
           if src.getpixel((x, y))[3] > 0 and (mask is None or mask(x, y))]
    vals = sorted({round(lum(src.getpixel(p)), 1) for p in pts})
    out = src.copy()
    n = len(colors)
    for x, y in pts:
        p = src.getpixel((x, y))
        r = vals.index(round(lum(p), 1))
        idx = round(r / max(1, len(vals) - 1) * (n - 1)) if len(vals) <= n else min(n - 1, int(r * n / len(vals)))
        out.putpixel((x, y), colors[idx] + (255,))
    return out


def paint(im: Image.Image, pts, color):
    for x, y in pts:
        if im.getpixel((x % 16, y % 16))[3] > 0:
            im.putpixel((x % 16, y % 16), tuple(color) + (255,))


# ---------- 各材質 ----------
def grass_top(base, v_lo, v_hi, roll, accents=None, n=7, **kw):
    pal = ramp(base, n, v_lo, v_hi, **kw)
    im = remap(transform(vanilla('grass_block_top'), True, *roll), pal)
    for pts, idx in (accents or []):
        paint(im, pts, pal[idx])
    return im, pal


def dirt(base, v_lo, v_hi, roll, skeleton='dirt', n=6, **kw):
    pal = ramp(base, n, v_lo, v_hi, **kw)
    return remap(transform(vanilla(skeleton), True, *roll), pal), pal


def grass_side(dirt_img, grass_pal):
    """原版 grass_block_side 的結構：下面是泥土（不位移，才能和下面那格泥土無縫接上），上緣垂下的草邊用 overlay 遮罩。"""
    ov = transform(vanilla('grass_block_side_overlay'), True)
    fringe = remap(ov, grass_pal[2:])                 # 草邊用頂面的中～亮階，最暗那階留給泥土交界的陰影
    out = dirt_img.copy()
    for y in range(16):
        for x in range(16):
            if ov.getpixel((x, y))[3] > 0:
                out.putpixel((x, y), fringe.getpixel((x, y)))
            elif y > 0 and ov.getpixel((x, y - 1))[3] > 0:
                out.putpixel((x, y), grass_pal[0] + (255,))   # 草邊正下方 1 px 接觸陰影
    return out


def same_palette(skeleton, roll):
    """和原版方塊同一組顏色、不同排列：給生成時貼著原版方塊的底面用。"""
    return transform(vanilla(skeleton), True, *roll)


def leaves(skeleton, base, v_lo, v_hi, roll, accents=None, n=6, **kw):
    pal = ramp(base, n, v_lo, v_hi, **kw)
    im = remap(transform(vanilla(skeleton), True, *roll), pal)
    for pts, col in (accents or []):
        paint(im, pts, col)
    return im, pal


def log_side(skeleton, base, v_lo, v_hi, roll_x, n=6, **kw):
    pal = ramp(base, n, v_lo, v_hi, **kw)
    return remap(transform(vanilla(skeleton), True, roll_x, 0), pal), pal


def log_top(skeleton, bark_pal, wood_base, v_lo, v_hi, n=6, **kw):
    """外圈 1 px 是樹皮（用樹皮色階），裡面是年輪（木材色階）。"""
    src = transform(vanilla(skeleton), True)
    edge = lambda x, y: x in (0, 15) or y in (0, 15)
    wood = ramp(wood_base, n, v_lo, v_hi, **kw)
    return _merge(src, bark_pal, wood, edge)


def _merge(src, bark_pal, wood, edge):
    a = remap(src, bark_pal, mask=edge)
    b = remap(src, wood, mask=lambda x, y: not edge(x, y))
    for y in range(16):
        for x in range(16):
            if not edge(x, y):
                a.putpixel((x, y), b.getpixel((x, y)))
    return a


def stone(skeleton, base, v_lo, v_hi, roll, n=6, frost=None, **kw):
    pal = ramp(base, n, v_lo, v_hi, **kw)
    im = remap(transform(vanilla(skeleton), True, *roll), pal)
    for pts, col in (frost or []):
        paint(im, pts, col)
    return im, pal


def gray_remap(skeleton, v_lo, v_hi, roll=(0, 0), n=None, flip=True):
    src = transform(vanilla(skeleton), flip, *roll)
    vals = {round(lum(src.getpixel((x, y))), 1) for y in range(16) for x in range(16) if src.getpixel((x, y))[3] > 0}
    n = n or min(8, max(4, len(vals)))
    return remap(src, ramp('#808080', n, v_lo, v_hi, gray=True))


# ---------- 特徵簇（座標都會 %16，可跨邊界） ----------
STAR_SPARKS = [[(3, 4), (4, 4)], [(11, 9), (11, 10)], [(7, 13), (8, 13)]]
SCORCH = [[(2, 2), (3, 2), (2, 3)], [(10, 7), (11, 7), (11, 8), (12, 8)], [(5, 12), (6, 12), (6, 13)]]
FROST = [[(1, 1), (2, 1), (1, 2)], [(9, 4), (10, 4)], [(13, 11), (14, 11), (13, 12)], [(4, 9), (5, 9)]]
AURORA_DOTS = [[(4, 3), (5, 3)], [(12, 6), (12, 7)], [(7, 11), (8, 11)], [(1, 14), (2, 14)]]


def build() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    # Starlight Strand：粉／藍草。生成時下面是原版 dirt（RainbowIslandSurfaceRules、TerrainKits.StarlightStrand），
    # 所以側面泥土帶直接沿用原版 dirt 的排列（和下面那格無縫接上），底面 starlight_dirt 用原版 dirt 的色盤。
    vd = vanilla('dirt')
    out['starlight_dirt'] = same_palette('dirt', (5, 3))
    for col, base, ct in (('pink', '#f06aa8', 285), ('blue', '#4fb8f0', 245)):
        top, pal = grass_top(base, 0.64, 0.95, (3 if col == 'pink' else 9, 6), n=7, cold_target=ct, warm=14,
                             accents=[(c, 6) for c in STAR_SPARKS])
        out[f'starlight_{col}_grass_top'] = top
        out[f'starlight_{col}_grass_side'] = grass_side(vd, pal)
        lv, _ = leaves('cherry_leaves', base, 0.40, 0.96, (2 if col == 'pink' else 8, 5), n=6, cold_target=ct,
                       accents=[(c, pal[6]) for c in STAR_SPARKS[:2]])
        out[f'starlight_{col}_leaves'] = lv
    # Ember Valley：焦橘草、深青綠草。新地形套件裡下面 1~2 格是原版 coarse_dirt，周圍是 tuff／basalt／blackstone，
    # 所以側面泥土帶沿用原版 coarse_dirt，底面 ember_soil 用 coarse_dirt 的色盤；草色壓暗一點，才不會比旁邊的黑石搶眼。
    vcd = vanilla('coarse_dirt')
    out['ember_soil'] = same_palette('coarse_dirt', (7, 2))
    for name, base, ct, roll in (('ember_grass', '#a85a28', 330, (6, 11)), ('ember_teal_grass', '#27928b', 235, (12, 3))):
        top, pal = grass_top(base, 0.44, 0.82, roll, n=7, cold_target=ct, warm=16,
                             accents=[(c, 0) for c in SCORCH])
        out[f'{name}_top'] = top
        out[f'{name}_side'] = grass_side(vcd, pal)
    out['ember_cypress_leaves'], _ = leaves('azalea_leaves', '#f2ac30', 0.42, 0.98, (6, 9), n=6, cold_target=10,
                                            cold=26, warm=12)
    # Powderfall Bluffs：藍灰凍石、淡青冰河石、凍石磚；左上霜簇
    # 凍石：層狀（deepslate 骨架的水平層理），和旁邊浮冰／藍冰的斜向冰紋分開；冰河石偏青白，和浮冰的藍拉開
    fs, fs_pal = stone('deepslate', '#6882a2', 0.40, 0.80, (4, 7), n=6, cold_target=255, warm=8,
                       frost=[(c, None) for c in []])
    frost_col = ramp('#bae2ff', 3, 0.86, 0.96, warm=6)[2]
    for pts in FROST:
        paint(fs, pts, frost_col)
    out['frozen_stone'] = fs
    out['icy_glacier_stone'], _ = stone('calcite', '#9fdcea', 0.66, 0.98, (6, 2), n=6, cold_target=225, warm=6,
                                        s_light=0.45)
    out['frozen_stone_bricks'], _ = stone('stone_bricks', '#7692b2', 0.34, 0.80, (0, 0), n=7, cold_target=255, warm=8)
    # 紅木：紅褐樹皮、淺鮭色木心、深青針葉
    rb_img, rb_pal = log_side('spruce_log', '#723024', 0.22, 0.58, 5, n=6, cold_target=320, warm=14, s_dark=1.1)
    out['redwood_log'] = rb_img
    out['redwood_log_top'] = log_top('spruce_log_top', rb_pal, '#b27656', 0.42, 0.82, n=6, cold_target=340, warm=14)
    out['redwood_leaves'], _ = leaves('spruce_leaves', '#1c7076', 0.24, 0.66, (3, 8), n=6, cold_target=230, warm=14,
                                      s_dark=1.15)
    # 極光松：藍灰樹皮、淡青木心、青綠針葉 ＋ 極光粉紅光點（80/20）
    ab_img, ab_pal = log_side('dark_oak_log', '#4490b6', 0.30, 0.74, 7, n=6, cold_target=255, warm=10)
    out['aurora_pine_log'] = ab_img
    out['aurora_pine_log_top'] = log_top('dark_oak_log_top', ab_pal, '#a4e4f3', 0.56, 0.96, n=6, cold_target=230,
                                         warm=8)
    pink = ramp('#ff6ad5', 3, 0.80, 0.98, warm=8)
    out['aurora_pine_leaves'], _ = leaves('spruce_leaves', '#3ac8da', 0.40, 0.90, (10, 4), n=6, cold_target=235,
                                          warm=12, accents=[(c, pink[1 + i % 2]) for i, c in enumerate(AURORA_DOTS)])
    # Rainbow Fields：tintindex 灰階（顏色由 RainbowGrassColor 依位置算），維持目前的高明度好讓染色鮮豔
    out['rainbow_grass_top'] = gray_remap('grass_block_top', 0.70, 0.97, (7, 5), n=7)
    out['rainbow_grass_side_overlay'] = gray_remap('grass_block_side_overlay', 0.72, 0.97, (6, 0), n=6)
    out['rainbow_short_grass'] = gray_remap('short_grass', 0.62, 0.98, n=6)
    out['rainbow_tall_grass_bottom'] = gray_remap('tall_grass_bottom', 0.62, 0.96, n=6)
    out['rainbow_tall_grass_top'] = gray_remap('tall_grass_top', 0.66, 0.98, n=6)
    return out


def main():
    names = [a for a in sys.argv[1:] if not a.startswith('--')]
    imgs = build()
    if names:
        imgs = {k: v for k, v in imgs.items() if k in names}
    prev = Path('build/previews')
    prev.mkdir(parents=True, exist_ok=True)
    sheet = Image.new('RGBA', (len(imgs) * 136, 136), (60, 60, 66, 255))
    for i, (k, im) in enumerate(sorted(imgs.items())):
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (i * 136 + 4, 4))
        dst = OUT / f'{k}.png'
        if dst.exists() and not (BACKUP / dst).exists() and not DRY:
            (BACKUP / dst).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(dst, BACKUP / dst)
        if not DRY:
            im.save(dst)
    sheet.save(prev / 'terrain_paint.png')
    print(f'{"（dry-run）" if DRY else ""}寫入 {len(imgs)} 張：' + '、'.join(sorted(imgs)))


if __name__ == '__main__':
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding='utf-8')
        except (AttributeError, ValueError):
            pass
    main()
