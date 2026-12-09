#!/usr/bin/env python3
"""短草的風吹擺動（模型材質 session，2026-12-09）。

使用者：「若有安裝 Grassier Grass，讓短草也加入他的風格」→ Grassier Grass 是閉源的 client shader 模組，
沒有讓別的模組加入的方式，使用者選了「(c) 我們自己幫短草做風吹擺動」。

做法：動畫貼圖（.png.mcmeta），不改 shader，所以和 Sodium／Iris／Grassier Grass 都不衝突。
- 每一幀把靜態圖逐列往右／往左平移：根部不動，越往上移得越多（位移 = s(t) ×（高度比例）^1.5，四捨五入）。
  相鄰兩列的位移最多差 1 px，所以葉片不會斷開；整列一起移，葉片之間的間隔不變。
- s(t) 是一個週期 20 幀的風：主波加一個兩倍頻的小陣風，偏向 +u（順風那邊擺得多、逆風那邊只回 1 px）。
  每幀 3 tick，一個週期 3 秒。不插值（interpolate: false），保持像素一格一格動。
- 同一種草有 4 個相位（第 0、5、11、15 幀開始），blockstate 用隨機變體挑一個，旁邊的草不會整齊劃一一起擺。
  高草的上下兩半：DoublePlantBlock.getSeed 讓上半用下半的座標當隨機種子，兩半的變體清單一樣長，
  所以一定挑到同一個相位，上下會接起來（兩半當成一根 32 px 高的草一起算位移）。
- 高草上半最右上角有 1 px 葉尖貼在 x=15，往右擺的那幾幀會被切掉（原圖就貼邊，沒有改原圖）。
- 交叉模型的兩片面都往貼圖的 +u 擺，兩片在世界裡的擺動方向互相垂直、有共同的分量，看起來是同一陣風。

靜態原圖：
- ember_teal_tuft：repaint_terrain_30.teal_tuft()（那支腳本不再直接寫這張圖）。
- rainbow_short_grass、rainbow_tall_grass_{bottom,top}：第一次執行時從現有的 16×16 貼圖複製到 grass_static/，之後都從那裡讀。
  要改這幾張草的樣子，改 grass_static/ 裡的圖再重跑。

輸出（寫入前備份到 .texture_backups/2026-12-09_grass_sway/，只備份第一次）：
- textures/block/<名稱>.png（相位 0）與 <名稱>_sway1..3.png，16×320，各附 .png.mcmeta。
- models/block/<名稱>_sway1..3.json（照原模型，只換 cross 貼圖）。
- blockstates/<方塊>.json 改成 4 個等權重變體。
- 預覽：build/previews/grass_sway.png（每種草的 20 幀）與 grass_sway.gif（放大動畫）。
用法（專案根目錄）：python -I docs/art_spec_v7/terrain/paint_grass_sway.py [--dry-run]
"""
from __future__ import annotations

import json
import math
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import repaint_terrain_30 as rt  # noqa: E402

ROOT = HERE.parents[2]
ASSETS = ROOT / 'src/main/resources/assets/mcslime'
STATIC = HERE / 'grass_static'
BACKUP = ROOT / '.texture_backups/2026-12-09_grass_sway'
PREVIEW = ROOT / 'build/previews/grass_sway.png'
GIF = ROOT / 'build/previews/grass_sway.gif'

FRAMES = 20
FRAMETIME = 3
PHASES = [0, 5, 11, 15]


def wind(t: int) -> float:
    a = 2 * math.pi * t / FRAMES
    return 0.5 + 1.4 * math.sin(a) + 0.3 * math.sin(2 * a + 1.0)


def sway_column(img: Image.Image, amp: float) -> list[Image.Image]:
    """img：一根草的完整高度（16 或 32 列），回傳 FRAMES 張同尺寸的幀。"""
    a = np.array(img.convert('RGBA'))
    hh, ww = a.shape[:2]
    frames = []
    for t in range(FRAMES):
        s = wind(t) * amp
        f = np.zeros_like(a)
        for y in range(hh):
            r = (hh - 1 - y) / (hh - 1)
            d = int(round(s * r ** 1.5))
            if d >= 0:
                f[y, d:] = a[y, :ww - d]
            else:
                f[y, :d] = a[y, -d:]
        lost = int((a[..., 3] > 0).sum() - (f[..., 3] > 0).sum())
        if lost:
            print(f'  ! 第 {t} 幀有 {lost} 個像素被推出邊界')
        frames.append(Image.fromarray(f, 'RGBA'))
    return frames


def strip(frames: list[Image.Image], start: int) -> Image.Image:
    w, h = frames[0].size
    out = Image.new('RGBA', (w, h * FRAMES), (0, 0, 0, 0))
    for i in range(FRAMES):
        out.paste(frames[(start + i) % FRAMES], (0, i * h))
    return out


def static(name: str) -> Image.Image:
    src = STATIC / f'{name}.png'
    if not src.exists():
        cur = ASSETS / f'textures/block/{name}.png'
        im = Image.open(cur)
        if im.size != (16, 16):
            raise SystemExit(f'{cur} 不是 16×16（已經是動畫？），grass_static/{name}.png 也不存在')
        src.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(cur, src)
        print('靜態原圖存到', src.relative_to(ROOT))
    return Image.open(src).convert('RGBA')


def backup(path: Path):
    if path.exists():
        bk = BACKUP / path.relative_to(ASSETS)
        if not bk.exists():
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(path, bk)


def suffix(p: int) -> str:
    return '' if p == 0 else f'_sway{p}'


def build() -> dict[str, list[Image.Image]]:
    """回傳 貼圖名稱 → 20 幀（16×16）。"""
    out: dict[str, list[Image.Image]] = {}
    print('ember_teal_tuft')
    out['ember_teal_tuft'] = sway_column(rt.teal_tuft(103), 1.0)
    print('rainbow_short_grass')
    out['rainbow_short_grass'] = sway_column(static('rainbow_short_grass'), 1.0)
    print('rainbow_tall_grass')
    tall = Image.new('RGBA', (16, 32), (0, 0, 0, 0))
    tall.paste(static('rainbow_tall_grass_top'), (0, 0))
    tall.paste(static('rainbow_tall_grass_bottom'), (0, 16))
    frames = sway_column(tall, 1.4)
    out['rainbow_tall_grass_top'] = [f.crop((0, 0, 16, 16)) for f in frames]
    out['rainbow_tall_grass_bottom'] = [f.crop((0, 16, 16, 32)) for f in frames]
    return out


def preview(frames: dict[str, list[Image.Image]]):
    rows = [('ember_teal_tuft', None), ('rainbow_short_grass', None),
            ('rainbow_tall_grass_top', 'rainbow_tall_grass_bottom')]
    sc = 6
    cell_h = 32
    sheet = Image.new('RGBA', (FRAMES * 18 * sc, len(rows) * (cell_h + 2) * sc), (70, 74, 92, 255))
    gif = []
    for t in range(FRAMES):
        g = Image.new('RGBA', (len(rows) * 20, 34), (70, 74, 92, 255))
        for r, (a, b) in enumerate(rows):
            col = Image.new('RGBA', (16, 32), (0, 0, 0, 0))
            if b:
                col.paste(frames[a][t], (0, 0))
                col.paste(frames[b][t], (0, 16))
            else:
                col.paste(frames[a][t], (0, 16))
            if a.startswith('rainbow'):
                tint = Image.new('RGBA', col.size, (110, 200, 120, 255))
                col = Image.composite(Image.fromarray(
                    (np.array(col).astype(float) * np.array(tint).astype(float) / 255).astype(np.uint8), 'RGBA'),
                    col, col)
            big = col.resize((16 * sc, 32 * sc), Image.NEAREST)
            sheet.alpha_composite(big, (t * 18 * sc, r * (cell_h + 2) * sc))
            g.alpha_composite(col, (r * 20 + 2, 1))
        gif.append(g.resize((g.width * 8, g.height * 8), Image.NEAREST).convert('RGB'))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)
    gif[0].save(GIF, save_all=True, append_images=gif[1:], duration=FRAMETIME * 50, loop=0)
    print('preview', PREVIEW.relative_to(ROOT), GIF.relative_to(ROOT))


def write(frames: dict[str, list[Image.Image]]):
    meta = json.dumps({'animation': {'frametime': FRAMETIME, 'interpolate': False}}, indent=2) + '\n'
    for name, fr in frames.items():
        for p, start in enumerate(PHASES):
            dst = ASSETS / f'textures/block/{name}{suffix(p)}.png'
            backup(dst)
            strip(fr, start).save(dst)
            (dst.parent / (dst.name + '.mcmeta')).write_text(meta, encoding='utf-8')
            if p:
                base_model = json.loads((ASSETS / f'models/block/{name}.json').read_text(encoding='utf-8'))
                base_model['textures']['cross'] = f'mcslime:block/{name}{suffix(p)}'
                mp = ASSETS / f'models/block/{name}{suffix(p)}.json'
                backup(mp)
                mp.write_text(json.dumps(base_model, indent=2) + '\n', encoding='utf-8')
        print('wrote', name, f'× {len(PHASES)} 相位')

    def variants(model: str):
        return [{'model': f'mcslime:block/{model}{suffix(p)}'} for p in range(len(PHASES))]

    states = {
        'ember_teal_tuft': {'': variants('ember_teal_tuft')},
        'rainbow_short_grass': {'': variants('rainbow_short_grass')},
        'rainbow_tall_grass': {'half=lower': variants('rainbow_tall_grass_bottom'),
                               'half=upper': variants('rainbow_tall_grass_top')},
    }
    for block, v in states.items():
        bp = ASSETS / f'blockstates/{block}.json'
        backup(bp)
        bp.write_text(json.dumps({'variants': v}, indent=2) + '\n', encoding='utf-8')
        print('wrote', bp.relative_to(ROOT))


def main():
    frames = build()
    preview(frames)
    if '--dry-run' not in sys.argv:
        write(frames)


if __name__ == '__main__':
    main()
