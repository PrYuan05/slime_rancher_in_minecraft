"""地圖資料節點（map_data_node）：古代石座＋浮空全息晶體，2026-12-10。

2026-12-11：模型與貼圖改由 build_map_node.py（工法 H，每一面獨立 UV）產生；這支腳本留作 16×16 版本的紀錄，不再被模型使用。

使用者：「地圖資料節點(可以參考遊戲內開啟地圖或者是故事線的漂浮信標)」「請先參考在做 然後有需要都可以做大一點」。
原本：一格灰藍金屬方塊、側面青色條紋，放在草叢裡像一塊地磚，看不出可以互動。

材質設定卡（Material Brief）
1. 這是什麼：SR2 的地圖資料節點，立在每區的古代遺跡旁，按下去解開那一區的地圖。互動物件，要一眼看出「可以按」，但要像
   遺跡的一部分而不是機器。環境：戶外草地、洞口、遺跡，白天日光。
2. 物理與視覺特性：石座是風化的古代石磚（啞光、柔和窄對比、邊角磨圓，底部長青苔），中段一圈金色鑲嵌（金屬，高對比亮邊），
   頂面一個刻出來的圓環，環裡發光（自發光：80% 低飽和石色＋20% 高飽和青光焦點）。上方浮著全息晶體與地圖圓盤
   （MapDataNodeRenderer，和故事線的漂浮信標同一套語言：半透明八面體＋亮核＋掃描環），未啟動暗、慢；啟動後亮、加一道短光柱。
3. 現實參照：古希臘的石造祭壇／日晷座（圓柱身＋方座＋金屬鑲嵌）；全息部分參照天象儀的投影球。
4. 原版基準：block/lectern（只借「方座＋柱身＋頂板」的比例）與 block/chiseled_stone_bricks（石磚的 1 px 斜面外框與磚縫）；
   鑲嵌借 block/gold_block 的高對比亮邊。顏色與磚形重畫成 SR2 遺跡的淡暖灰石。

模型：models/block/map_data_node_locked|unlocked.json（元素：14×3×14 方座、12×2×12 台階、8×7×8 柱身、10×1×10 金環、
12×3×12 柱頭、8×1×8 頂板；全部 16 texel／格、UV 自動）。貼圖都是 16×16。
用法（worktree 根目錄）：python -I docs/art_spec_v7/story/paint_map_node.py [--dry]
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

DRY = '--dry' in sys.argv
OUT = Path('src/main/resources/assets/mcslime/textures/block')


def hexes(*h):
    return [tuple(int(x[i:i + 2], 16) for i in (1, 3, 5)) for x in h]


# ancient stone: warm pale grey lit, cool lavender-grey in the joints (hue shift: light warm, shadow cool)
STONE = hexes('#55525f', '#6f6b72', '#857f7b', '#99938a', '#aaa496', '#bcb6a5')
MOSS = hexes('#56703f', '#6d8b4b', '#86a55a')
GOLD = hexes('#5e4120', '#8c6428', '#bb8d33', '#e0b851', '#f3da8b')
GLOW_OFF = hexes('#38505c', '#466673', '#57808c')
GLOW_ON = hexes('#1f7d86', '#3fbcbc', '#86ece0', '#d8fff4')


def img(px, pal):
    a = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            v = px[y][x]
            if v is None:
                continue
            p = v if isinstance(v, tuple) else pal[v]
            a[y, x] = (*p, 255)
    return Image.fromarray(a, 'RGBA')


def hashf(x, y, s):
    h = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xFFFFFFFF
    h = (h ^ (h >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def stone(seed, moss_rows=0):
    """Ancient stone bricks: 4 px courses, staggered half bricks, each brick lit top-left, joint dark, a cushion tone
    inside the joint, 2-3 micro tones in the brick face; moss clusters on the lowest courses when asked."""
    px = [[3] * 16 for _ in range(16)]
    for c in range(4):
        y0 = c * 4
        off = (c % 2) * 4 + int(hashf(c, 1, seed) * 2)
        for y in range(y0, y0 + 4):
            for x in range(16):
                xx = (x - off) % 8
                if y == y0 + 3 or xx == 7:
                    px[y][x] = 0 if (y == y0 + 3 and xx != 7) or hashf(x, y, seed) < 0.85 else 1
                elif y == y0 or xx == 0:
                    px[y][x] = 4 if not (y == y0 and xx == 0) else 5
                elif y == y0 + 2 or xx == 6:
                    px[y][x] = 2   # 1 px cushion between the face and the joint
                else:
                    r = hashf(x // 2, y, seed + c)   # 2 px wide clusters of the micro tones
                    px[y][x] = 3 if r < 0.55 else (4 if r < 0.8 else 2)
    if moss_rows:
        for y in range(16 - moss_rows, 16):
            for x in range(16):
                r = hashf(x // 2, y // 2, seed + 7)
                if r < 0.35 + 0.15 * (y - (16 - moss_rows)):
                    px[y][x] = MOSS[1] if r > 0.15 else MOSS[0]
                elif r < 0.45 and px[y][x] in (3, 4):
                    px[y][x] = MOSS[2]
    return img(px, STONE)


def gold_band():
    """The gold inlay ring: a bright top edge, a mid band with a recessed groove every 4 px, a dark lower lip."""
    px = [[3] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            row = y % 4
            if row == 0:
                px[y][x] = 4 if x % 4 else 3
            elif row == 3:
                px[y][x] = 1
            else:
                px[y][x] = 2 if x % 4 == 3 else (3 if row == 1 else 2 if x % 2 else 3)
    return img(px, GOLD)


def top(on):
    """The capital's top: stone with a carved ring (r 4.5..6.5) and a glowing disc inside it (r < 3.5)."""
    base = np.asarray(stone(41).convert('RGB'))
    px = [[tuple(int(c) for c in base[y, x]) for x in range(16)] for y in range(16)]
    g = GLOW_ON if on else GLOW_OFF
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 4.6 <= d < 5.6:
                px[y][x] = GOLD[3] if (x + y) % 3 else GOLD[2]   # the gold rim of the carved ring
            elif 3.6 <= d < 4.6:
                px[y][x] = STONE[0]                             # the carved groove
            elif d < 3.6:
                k = 0 if d > 2.6 else (1 if d > 1.4 else 2)
                if on and d < 0.8:
                    k = 3
                px[y][x] = g[min(k, len(g) - 1)]
            elif d < 6.6:
                px[y][x] = STONE[4] if (x < 8 and y < 8) else STONE[2]   # bevel: lit top-left, shaded bottom-right
    return img(px, STONE)


def main():
    tex = {
        'map_data_node_stone': stone(5),
        'map_data_node_stone_base': stone(9, moss_rows=4),
        'map_data_node_gold': gold_band(),
        'map_data_node_top_locked': top(False),
        'map_data_node_top_unlocked': top(True),
    }
    sheet = Image.new('RGBA', (len(tex) * 136, 136), (30, 30, 36, 255))
    for i, (n, im) in enumerate(tex.items()):
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (4 + i * 136, 4))
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.save('build/previews/map_data_node.png')
    for n, im in tex.items():
        cols = len(set(im.getdata()))
        print(f'{n:28s} colours {cols}')
        if not DRY:
            im.save(OUT / f'{n}.png')
    print('preview build/previews/map_data_node.png')


if __name__ == '__main__':
    main()
