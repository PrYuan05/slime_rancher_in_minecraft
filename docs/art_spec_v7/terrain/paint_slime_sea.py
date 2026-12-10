"""史萊姆海水面（still／flow 動畫貼圖），2026-12-10。

使用者：「順便改一下slime sea的材質」。原本的水面是均勻的亮青藍色（平均 RGB 95,215,225、標準差 34）加上規則的格子波紋，
平鋪之後格子感很重，又亮又平。

材質設定卡（Material Brief）
1. 這是什麼：SR2 的 Slime Sea，圍住每座島的發光海。純背景（掉進去會沉），所以不能搶畫面，要柔和。
   環境：島嶼外圍的開放海面，白天受天光；色溫依深度變化，近岸淺而亮（青綠），遠處深（粉紫）。
2. 物理與視覺特性：液體，表面光滑，SR2 只用很柔的焦散光網與雲狀明暗表現水面（envSeaTop03_purple：平均 RGB 93,80,115，
   標準差只有 5~6）。所以這裡是「柔和窄明度跨度」：ΔLum 約 0.10，沒有尖銳高光，沒有直線。
3. 現實參照：熱帶淺灘水底的焦散光網（caustics，陽光透過波面在沙上聚成的網狀亮線），以及夜光浮游生物的海。
4. 原版基準：block/water_still.png（16×512，32 幀，灰階貼圖由生物群系上色）。借它的做法：貼圖畫成接近灰階的明暗，顏色交給
   著色（這裡是依深度的 FluidTintSource，見 client/color/SlimeSeaTint.java）；借幀數與低對比。結構改掉：原版是斜向條紋，
   這裡是無方向的焦散網（Worley 距離場 F2−F1 的細亮線），在 16×16 環面上無縫，動畫的特徵點沿小圓週期移動，所以最後一幀
   接回第一幀。

格子感：流體每格都畫整張 16 px 圖，必然逐格重複；用兩層不同週期的網（一層 1 格、一層在 1 格裡畫兩個週期）讓單格內沒有
「一個主圖案」，並把對比壓在 ΔLum ≈ 0.10，3×3 平鋪檢查見 build/previews/slime_sea_tiles.png。

用法（worktree 根目錄）：python -I docs/art_spec_v7/terrain/paint_slime_sea.py [--dry]
寫入前把舊貼圖備份到 .texture_backups/2026-12-10_slime_sea/。
"""
import math
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

DRY = '--dry' in sys.argv
OUT = Path('src/main/resources/assets/mcslime/textures/block')
BACKUP = Path('.texture_backups/2026-12-10_slime_sea')
FRAMES = 32


def worley_lines(n, pts, period):
    """F2 - F1 of a tileable Worley field on an n x n torus, for feature points in [0, period)^2 (in pixels of period)."""
    ys, xs = np.mgrid[0:n, 0:n] + 0.5
    d = []
    for px, py in pts:
        dx = np.abs(xs % period - px)
        dx = np.minimum(dx, period - dx)
        dy = np.abs(ys % period - py)
        dy = np.minimum(dy, period - dy)
        d.append(np.hypot(dx, dy))
    d = np.sort(np.stack(d), axis=0)
    return d[1] - d[0]


def caustic(n, t, seed, count, period, wobble):
    """A caustic net at loop phase t in [0, 1): bright (1) on the cell edges, 0 inside the cells."""
    rng = np.random.default_rng(seed)
    base = rng.uniform(0, period, (count, 2))
    ph = rng.uniform(0, 2 * math.pi, count)
    k = rng.integers(1, 3, count)   # 1 or 2 loops per animation cycle: all points return to their start at t = 1
    pts = [((bx + wobble * math.cos(2 * math.pi * kk * t + p)) % period, (by + wobble * math.sin(2 * math.pi * kk * t + p)) % period)
           for (bx, by), p, kk in zip(base, ph, k)]
    f = worley_lines(n, pts, period)
    return np.clip(1.0 - f / 1.6, 0, 1) ** 1.5


def frame(n, t, flow=False):
    # two nets: one with a period of the whole tile, a finer one with two periods across it (no single motif per block)
    a = caustic(n, t, 11, 5, n, 1.1)
    b = caustic(n, (t * 2) % 1.0, 23, 4, n / 2, 0.8)
    soft = caustic(n, t, 37, 3, n, 2.0)   # a broad cloudy layer under the lines (SR2's soft blotches)
    v = 0.55 * a + 0.30 * b + 0.15 * soft
    if flow:
        v = 0.65 * v + 0.35 * np.roll(v, n // 4, axis=0)   # smear along the flow so it reads as moving water
    # value ramp: deep 0.80 .. highlight 0.92 (a narrow span: the colour comes from the depth tint)
    lum = 0.80 + 0.12 * v
    # quantise to a small palette (pixel art): 6 steps, with the brightest step a touch warm, the darkest a touch cool
    steps = np.array([0.80, 0.825, 0.85, 0.875, 0.90, 0.92])
    idx = np.clip(np.round((lum - 0.80) / 0.12 * 5), 0, 5).astype(int)
    g = steps[idx]
    rgb = np.stack([g, g, g], -1)
    rgb[idx == 5] *= [1.01, 1.0, 0.985]
    rgb[idx == 0] *= [0.985, 0.99, 1.01]
    return (np.clip(rgb, 0, 1) * 255).round().astype(np.uint8)


def strip(n, flow):
    frames = []
    for i in range(FRAMES):
        t = i / FRAMES
        f = frame(n, t, flow)
        if flow:   # flowing water also scrolls down a whole tile over the loop
            f = np.roll(f, int(round(i * n / FRAMES)), axis=0)
        frames.append(f)
    return np.concatenate(frames, axis=0)


def main():
    still = Image.fromarray(strip(16, False), 'RGB').convert('RGBA')
    flow = Image.fromarray(strip(32, True), 'RGB').convert('RGBA')
    assert still.height % still.width == 0 and flow.height % flow.width == 0
    # 3 x 3 tiling of the first still frame and of frame 16, at 8x, for the grid check
    prev = Image.new('RGB', (2 * 48 * 8 + 8, 48 * 8), (20, 20, 24))
    for k, fi in enumerate((0, 16)):
        tile = still.crop((0, fi * 16, 16, fi * 16 + 16)).convert('RGB')
        three = Image.new('RGB', (48, 48))
        for j in range(3):
            for i in range(3):
                three.paste(tile, (i * 16, j * 16))
        prev.paste(three.resize((384, 384), Image.NEAREST), (k * (384 + 8), 0))
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    prev.save('build/previews/slime_sea_tiles.png')
    arr = np.asarray(still.convert('L'), float) / 255
    print('still', still.size, 'lum mean %.3f span %.3f' % (arr.mean(), arr.max() - arr.min()), 'colours', len(set(still.getdata())))
    print('flow ', flow.size)
    if DRY:
        return
    BACKUP.mkdir(parents=True, exist_ok=True)
    for n in ('slime_sea_still', 'slime_sea_flow'):
        for ext in ('.png', '.png.mcmeta'):
            if (OUT / (n + ext)).exists() and not (BACKUP / (n + ext)).exists():
                shutil.copy2(OUT / (n + ext), BACKUP / (n + ext))
    still.save(OUT / 'slime_sea_still.png')
    flow.save(OUT / 'slime_sea_flow.png')
    meta = '{\n  "animation": {\n    "interpolate": true,\n    "frametime": 3\n  }\n}\n'
    for n in ('slime_sea_still', 'slime_sea_flow'):
        (OUT / (n + '.png.mcmeta')).write_text(meta, encoding='utf-8', newline='\n')
    print('wrote', OUT / 'slime_sea_still.png', OUT / 'slime_sea_flow.png')


if __name__ == '__main__':
    main()
