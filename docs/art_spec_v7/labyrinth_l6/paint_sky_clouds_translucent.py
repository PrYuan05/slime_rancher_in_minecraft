#!/usr/bin/env python3
"""雲海三種色調改成半透明（2026-12-13，使用者：「雲朵半透明且可以直接穿過」）。

只重寫 labyrinth_cloud_white／_mist／_shade 的貼圖與模型；排列、色盤沿用 paint_sky_cream_clouds.py 的 cloud()。
- 透明度約 77%（使用者 2026-12-13：「全部到75%80%」。第一版 60% 在真的天空區看下去，雲海會透出底下天空的淡色，
  變得又白又平，三種色調看不出層次）：亮的厚雲團約 83%，暗的薄處約 71%，雲團的起伏和三層深淺都還在，又看得到一點雲後面。
- 每個連接材質模型、方塊模型都加 "render_type": "minecraft:translucent"（PositionTiledBlockModel 用各格模型自己的渲染層，
  和連接玻璃 ctm/glass4_* 一樣）。
- 可以穿過：方塊本來就是 noCollision（不改）。相鄰的雲之間不畫內面（LabyrinthCloudBlock.skipRendering），
  所以整團雲只有外殼一層半透明，不會越疊越白、也不會出現內部的格線。

不跑 paint_sky_cream_clouds.py 的 main()：那支也會寫磚。
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_sky_cream_clouds as C  # noqa: E402

DRY = '--dry-run' in sys.argv
PREVIEW = Path('build/previews/sky_clouds_translucent')
BACKUP = Path('.texture_backups/2026-12-13_sky_clouds_translucent')
ALPHA = [180, 188, 196, 204, 212]     # 雲的 5 個明度階（暗→亮）各自的不透明度


def translucent(img: Image.Image, rgb) -> Image.Image:
    a = np.asarray(img.convert('RGBA')).copy()
    pal = C.cloud_ramp(rgb)
    for k, c in enumerate(pal):
        m = np.all(a[..., :3] == c, axis=2)
        a[m, 3] = ALPHA[k]
    return Image.fromarray(a, 'RGBA')


def main():
    out, files = {}, {}
    for i, (name, rgb) in enumerate(C.CLOUDS.items()):
        big = translucent(C.cloud(name, rgb, 970 + i * 10), rgb)
        out[f'labyrinth_cloud_{name}_ctm'] = big
        out[f'labyrinth_cloud_{name}'] = big.crop((0, 0, 16, 16))
        for p, d in C.cloud_files(name).items():
            if p.startswith('models/'):
                d = {**d, 'render_type': 'minecraft:translucent'}
            files[p] = d
        al = np.asarray(big)[..., 3]
        print(f'labyrinth_cloud_{name}: alpha {al.min()}~{al.max()}，平均 {al.mean() / 255:.0%}')
    PREVIEW.mkdir(parents=True, exist_ok=True)
    bg = Image.new('RGBA', (3 * 128 + 16, 128), (110, 150, 205, 255))       # 天空藍底＋一條深色帶，看得出透明
    for x in range(0, bg.width, 32):
        bg.paste((60, 70, 90, 255), (x, 48, x + 16, 80))
    for k, name in enumerate(C.CLOUDS):
        big = out[f'labyrinth_cloud_{name}_ctm']
        for dy in (0, 64):
            bg.alpha_composite(big, (k * 136, dy)); bg.alpha_composite(big, (k * 136 + 64, dy))
    bg.resize((bg.width * 3, bg.height * 3), Image.NEAREST).save(PREVIEW / 'clouds_translucent.png')
    if DRY:
        print(f'（dry-run）預覽 {PREVIEW}')
        return
    BACKUP.mkdir(parents=True, exist_ok=True)
    for n in out:
        src = C.TEX / f'{n}.png'
        if src.exists() and not (BACKUP / f'{n}.png').exists():
            (BACKUP / f'{n}.png').write_bytes(src.read_bytes())
    for n, im in out.items():
        im.save(C.TEX / f'{n}.png')
    for p, d in files.items():
        (C.RES / p).write_text(json.dumps(d, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print(f'寫入 貼圖 {len(out)} 張、JSON {len(files)} 個；備份 {BACKUP}')


if __name__ == '__main__':
    main()
