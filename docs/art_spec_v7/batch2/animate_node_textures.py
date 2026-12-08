"""資源節點內容物的材質動畫（.mcmeta 動畫條）。第三批，2026-12-08。

把 node_res_*.png（16×16，第二批畫好的）做成直的動畫條，讓節點「是活的」：
- flow   液體與蜜：每格往下捲 1 px（16 格），間歇泉液柱在 ResourceNodeRenderer 裡反向播放＝往上噴。
- shimmer 晶體：一道斜向亮帶掃過，之後停一陣子（32 格，interpolate）。
- pulse  熔岩蜂巢：亮度緩慢起伏（16 格，interpolate）。
- twinkle 粉末：幾顆亮點輪流閃（8 格）。
原檔（單格）備份在 .texture_backups/2026-12-08_batch3_nodes_prisma_eggs/，重跑時一律從備份的單格出發。

用法：python -I docs/art_spec_v7/batch2/animate_node_textures.py
"""
from __future__ import annotations

import colorsys
import json
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

TEX = Path('src/main/resources/assets/mcslime/textures/block')
BACKUP = Path('.texture_backups/2026-12-08_batch3_nodes_prisma_eggs/textures/block')

KIND = {
    'flow': ['deep_brine', 'primordy_oil', 'wild_honey', 'royal_jelly', 'sun_sap', 'dream_bubble', 'buzz_wax'],
    'shimmer': ['jellystone', 'radiant_ore', 'strange_diamond', 'black_indigonium', 'aqua_glass', 'drift_crystal',
                'perfect_snowflake', 'tin_petal'],
    'pulse': ['magma_comb'],
    'twinkle': ['silky_sand', 'lava_dust'],
}


def source(name):
    f = TEX / f'node_res_{name}.png'
    b = BACKUP / f.name
    if not b.exists():
        b.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(f, b)
        m = f.with_suffix('.png.mcmeta')
        if m.exists():
            shutil.copy2(m, b.with_suffix('.png.mcmeta'))
    im = np.asarray(Image.open(b).convert('RGBA')).astype(np.float32)
    return im[:16, :16]


def lighten(px, amt):
    """往暖白提亮（色相偏移：亮部略往黃），amt 0..1。"""
    rgb = px[..., :3] / 255.0
    warm = np.array([1.0, 0.97, 0.86])
    return np.concatenate([np.clip(rgb + (warm - rgb) * amt, 0, 1) * 255.0, px[..., 3:]], -1)


def scale_v(px, f):
    out = px.copy()
    for y in range(16):
        for x in range(16):
            r, g, b = out[y, x, :3] / 255.0
            h, s, v = colorsys.rgb_to_hsv(r, g, b)
            out[y, x, :3] = np.array(colorsys.hsv_to_rgb(h, s, min(1.0, v * f))) * 255.0
    return out


def flow(im):
    return [np.roll(im, k, axis=0) for k in range(16)], {'frametime': 2}


def shimmer(im):
    yy, xx = np.mgrid[0:16, 0:16]
    diag = (xx + yy) / 2.0
    frames = []
    for k in range(32):
        c = -3 + k * 1.2          # 亮帶在前 ~20 格掃過，之後停在畫面外
        d = np.abs(diag - c)
        amt = np.where(d < 0.75, 0.38, np.where(d < 1.75, 0.16, 0.0))[..., None]
        lit = lighten(im, 1.0)
        frames.append(im * (1 - amt) + lit * amt)
    return frames, {'frametime': 2, 'interpolate': True}


def pulse(im):
    return [scale_v(im, 1.0 + 0.16 * np.sin(2 * np.pi * k / 16)) for k in range(16)], {'frametime': 3, 'interpolate': True}


def twinkle(im):
    rng = np.random.default_rng(7)
    lum = im[..., :3].mean(-1)
    cand = np.argwhere(lum >= np.percentile(lum, 70))
    pick = cand[rng.choice(len(cand), size=min(16, len(cand)), replace=False)]
    frames = []
    for k in range(8):
        f = im.copy()
        for y, x in pick[k * 2:(k + 1) * 2]:
            f[y, x] = lighten(im[y:y + 1, x:x + 1], 0.55)[0, 0]
        frames.append(f)
    return frames, {'frametime': 4}


def main():
    n = 0
    for kind, names in KIND.items():
        for name in names:
            im = source(name)
            frames, meta = globals()[kind](im)
            strip = np.concatenate(frames, 0)
            out = TEX / f'node_res_{name}.png'
            Image.fromarray(np.clip(np.rint(strip), 0, 255).astype(np.uint8), 'RGBA').save(out)
            out.with_suffix('.png.mcmeta').write_text(json.dumps({'animation': meta}, indent=2) + '\n', encoding='utf-8')
            n += 1
    print(f'寫入 {n} 張動畫條')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
