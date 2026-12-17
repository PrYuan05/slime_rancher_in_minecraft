"""野生耕地（wild_tilled_soil）貼圖：16 px，方塊工法 B（2026-12-18，雞窩＋耕地）。

材質設定卡（Material Brief，已給使用者看：build/nest_soil_material_brief.jpg）
1. 這是什麼：野生菜田的鬆土（主世界約一半的菜田、迷宮 3×3 菜田），不是原版耕地：不會乾、不會被踩壞，屬 dirt 標籤。
2. 物理與明度：鬆軟濕潤的土，啞光細顆粒 → 柔和窄跨度（ΔLum 約 0.22～0.30）、2～4 px 圓土塊簇；
   一條條隆起土壟＋壟間淺溝（照 SR2 patchCarrot01 的平行土壟），溝紋沿 x 軸（blockstate 轉 90° 換方向）。
3. 現實參照：剛翻過的菜園土壟（壟頂較乾較亮、溝底較濕較暗）。
4. 原版基準：block/farmland（溝紋方向、4 色層級）、block/dirt（土塊簇大小）→ farmland 的細直溝改成
   寬壟（5 px）＋窄溝（2 px）＋1 px 背光坡，加土塊簇；顏色偏 SR2 envSoil01 的暖紅棕，暗部往紫褐。

connected：方塊本身 16 格高；田的外緣多一圈 1 px 高的土唇（模型 wild_tilled_soil_lip，依 north/east/south/west 屬性
加上），田只做矩形，所以沒有內角。

輸出：textures/block/wild_tilled_soil_top.png、_side.png、_lip.png。預覽：build/previews/wild_tilled_soil.png（3×3 平鋪）。
用法（worktree 根目錄）：python -I docs/art_spec_v7/nest_soil/paint_wild_tilled_soil.py
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
import ssbrush_baker as sb  # noqa: E402

TEX = ROOT / 'src/main/resources/assets/mcslime/textures/block'
RAMP = [np.array(c) for c in sb.hue_ramp(tuple(v / 255 for v in (0x7c, 0x50, 0x34)), 7, 0.072, warm=14, cool=22)]


def h(x, y, s):
    v = ((x * 73856093) ^ (y * 19349663) ^ (s * 83492791)) & 0xFFFFFFFF
    v = (v * 2654435761) & 0xFFFFFFFF
    return (v >> 12 & 0xFFFF) / 65535.0


def clusters(step, seed, up=0.2, down=0.2, cell=2):
    """±1 階的 2×2 土塊簇，座標環繞（16 px 無縫）。"""
    out = np.zeros((16, 16), int)
    for y in range(16):
        for x in range(16):
            cx, cy = (x // cell) % (16 // cell), (y // cell) % (16 // cell)
            ox = 1 if h(cx, cy, seed + 7) < 0.5 else 0   # 錯開一半，不排成格子
            a = h((x + ox) // cell, (y + ox) // cell, seed)
            out[y, x] = 1 if a < up else (-1 if a > 1 - down else 0)
    return out


def img(levels):
    a = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            c = RAMP[int(np.clip(levels[y, x], 0, len(RAMP) - 1))]
            a[y, x, :3] = np.round(c * 255)
            a[y, x, 3] = 255
    return Image.fromarray(a, 'RGBA')


def top():
    lv = np.zeros((16, 16), int)
    for y in range(16):
        r = y % 8
        base = {0: 1, 1: 1, 2: 4, 3: 4, 4: 3, 5: 3, 6: 3, 7: 2}[r]   # 0-1 溝、2 受光坡、3-6 壟頂、7 背光坡
        lv[y, :] = base
    cl = clusters(1, 11, 0.22, 0.2)
    ridge = np.array([[(y % 8) in (3, 4, 5, 6)] * 16 for y in range(16)])
    lv = lv + np.where(ridge, cl, 0)
    # the furrow is not ruler-straight: a clod rolls into it here and there, the ridge's lit edge breaks
    for x in range(16):
        for band in (0, 8):
            if h(x // 2, band, 21) < 0.28:
                lv[band, x] = 2
            if h(x // 3, band, 23) < 0.25:
                lv[band + 2, x] = 3
    return img(lv)


def side():
    lv = np.full((16, 16), 2, int) + clusters(1, 31, 0.24, 0.24)
    lv[0, :] = 3                                   # 頂緣：壟頂的乾土
    for x in range(16):
        if h(x // 2, 0, 33) < 0.35:
            lv[1, x] = 3
    lv[15, :] = np.minimum(lv[15, :], 1)           # 最下一列暗一階
    return img(lv)


def lip():
    lv = np.full((16, 16), 3, int) + clusters(1, 41, 0.26, 0.18)
    return img(lv)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    out = {'top': top(), 'side': side(), 'lip': lip()}
    for k, im in out.items():
        im.save(TEX / f'wild_tilled_soil_{k}.png')
    prev = Image.new('RGBA', (48 * 8 * 2 + 16, 48 * 8), (30, 30, 34, 255))
    for i, k in enumerate(['top', 'side']):
        tile = Image.new('RGBA', (48, 48))
        for a in range(3):
            for b in range(3):
                tile.paste(out[k], (a * 16, b * 16))
        prev.paste(tile.resize((48 * 8, 48 * 8), Image.NEAREST), (i * (48 * 8 + 16), 0))
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    prev.save('build/previews/wild_tilled_soil.png')
    print('ramp', [tuple(int(round(v * 255)) for v in c) for c in RAMP])


if __name__ == '__main__':
    main()
