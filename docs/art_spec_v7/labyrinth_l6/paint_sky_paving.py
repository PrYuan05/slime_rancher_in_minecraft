#!/usr/bin/env python3
"""天空區的灰藍鋪石（步道與廣場地面）＋青綠苔（2026-12-13，地形 #94 L6 的需求）。

使用者決定天空區的步道從奶油色改成偏青的灰藍石。地形會把 Sky 的 PALE／PSLAB／PALE 階梯換成這一組。

繪製前設定卡：
1. 是什麼：天空遺跡的步道甲板與廣場地面。是走路的面，頂面最重要。
2. 特性：切割過的大石板（2~3 格大），啞光；每塊石板 2~3 個很近的色調，石板之間有看得到的接縫，不是磚的密集紋路。
3. 現實參照：灰藍的石灰岩鋪石（Pietra Serena、比利時藍石 Belgian bluestone），雨後的廣場石板。
4. 原版基準：block/smooth_stone（大平面＋淡框）、block/polished_deepslate（切割石板的接縫）；排石沿用天空石
   paint_sky_stone_ctm 的 courses／make_sets（128 px＝8×8 格，4 組隨機，格邊 1 px 四組相同）。

顏色：平均約 #8fa3ae（H200 S18 V68）。比牆的 labyrinth_stone_brick（#9891aa H255）明顯偏藍、略亮，不能偏紫；
SR2 92 的石頭 H220~225，但比較暗，所以只把暗部推到 H220，亮部往青（H186）走。

方塊：
- labyrinth_sky_paving：連接＋隨機（cube8 模板）。
- labyrinth_sky_paving_slab：下半／上半也用連接＋隨機（新的 slab8／slab8top 模板，側面取那一格的下半／上半），
  所以半磚鋪的甲板和整格鋪的甲板接得起來；雙層＝整格。
- labyrinth_sky_paving_stairs：16 px 單張（階梯的旋轉模型沒辦法用位置取塊）。
- labyrinth_teal_moss／_carpet：和水道的 labyrinth_lilac_moss 同一套做法（原版 moss_block 依明度排名換色）。

用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_l6/paint_sky_paving.py [--dry-run]
"""
from __future__ import annotations

import colorsys
import json
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent / 'labyrinth_l3'))
sys.path.insert(0, str(HERE.parent / 'terrain'))
import paint_sky_stone_ctm as K  # noqa: E402
import paint_round3 as R3  # noqa: E402

RES = Path('src/main/resources/assets/mcslime')
TEX = RES / 'textures/block'
PREVIEW = Path('build/previews/sky_paving')
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'
NAME = 'labyrinth_sky_paving'


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, s, v)
    return (round(r * 255), round(g * 255), round(b * 255))


# 0 最深的縫（藍，H222）→ 7 最亮的邊（往青，H186）。石板本體在 3~5。
PAVE = [hsv(222, .30, .38), hsv(216, .27, .48), hsv(210, .24, .58), hsv(204, .21, .655),
        hsv(200, .19, .69), hsv(196, .17, .725), hsv(191, .15, .80), hsv(186, .13, .86)]   # 3~5 石板本體：三個很近的色調（ΔV 約 3.5%）
TEAL = [hsv(192, .62, .34), hsv(186, .60, .42), hsv(180, .57, .50), hsv(175, .55, .57),
        hsv(169, .50, .65), hsv(162, .44, .74)]


def levels(off):
    """石板本體只用 3~5 三個很近的色調；off 只改哪一個佔多數（暗一點／亮一點的石板），不會跳到更遠的色階而變成斑點。"""
    return {-1: (3, 3, 4), 0: (3, 4, 5), 1: (4, 5, 5)}[max(-1, min(1, off))]


def paving_sets():
    """大塊平滑石板（審查第 2 輪重畫，使用者：「走道的方塊也改成其他的大塊石塊的樣子」）：
    每列 16／24／32 px 高，石長 16~48 px（中型為主，夾幾塊大石板）；每塊石板只有 2~3 個很近的色調（大片柔和色塊，
    沒有細碎斑點），左上緣受光、右下的縫是陰影。和漸層磚 paint_sky_gradient.py 同一種畫法。"""
    for seed in range(951, 1100):                        # 16／24／32 的列高要剛好排滿 128 px：換種子直到排得下
        rnd = random.Random(seed)
        try:
            st = K.courses(rnd, (16, 24, 32), (3, 4, 2), 16, 48, gap=8)
            break
        except IndexError:
            continue
    for s in st:
        s.off = rnd.choice((0, 0, 0, 0, 1, -1))
    sets = K.make_sets(st, 95, levels, vjoint=2, hjoint=1, split_p=0.3, fine_w=0.72, micro=1.0)
    for k, idx in enumerate(sets):
        grain(idx, 960 + k, 0.2, keep=K.RING if k else None)
    return [K.to_img(i, PAVE) for i in sets]


def grain(idx, seed, p, keep=None):
    """石板本體裡加很淡的 2 px 橫向小簇：只在 3~5 三個近色調之間差一階（不會變成斑點），讓平面不死平。
    keep：四組共用的格邊（RING）不動，連接材質的格邊才會四組相同。"""
    rnd = random.Random(seed)
    n = idx.shape[0]
    for y in range(n):
        for x in range(n - 1):
            a, b = idx[y, x], idx[y, x + 1]
            if a == b and 3 <= a <= 5 and rnd.random() < p and (keep is None or not (keep[y, x] or keep[y, x + 1])):
                c = a + rnd.choice((-1, 1))
                if 3 <= c <= 5:
                    idx[y, x] = idx[y, x + 1] = c
    K.undither(idx, keep)


def single16():
    """16 px 單張（階梯、半磚物品、粒子）：兩層 8 px，每層一條直縫、上下錯開，遠看和大圖同一個尺度。"""
    saved = (K.N, K.RING, K.vnoise)
    orig = K.vnoise
    try:
        K.N = 16
        K.RING = K.ring()
        K.vnoise = lambda s, cell: orig(s, min(cell, 8))
        rnd = random.Random(956)
        st = K.courses(rnd, (8,), (1,), 16, 16, gap=6)
        for s in st:
            s.off = rnd.choice((0, 0, 1, -1))
        idx = K.paint(st, 957, levels, vjoint=2, hjoint=1, fine_w=0.6, micro=0.74)
        K.undither(idx)
        return K.to_img(idx, PAVE)
    finally:
        K.N, K.RING, K.vnoise = saved


def teal_moss():
    src = R3.vanilla('block/moss_block.png')
    lum = sorted({sum(p[:3]) for p in src.getdata()})
    out = Image.new('RGBA', src.size)
    cols = ['#%02x%02x%02x' % c for c in TEAL]
    for y in range(src.height):
        for x in range(src.width):
            p = src.getpixel((x, y))
            out.putpixel((x, y), R3.ramp([R3.hx(int(c[1:], 16)) for c in cols], lum.index(sum(p[:3])) / max(1, len(lum) - 1)))
    return out


# ---------------------------------------------------------------- 模型
def slab_templates():
    """ctm/slab8_<i>（下半）與 ctm/slab8top_<i>（上半）：頂底面開整格窗口，側面只取那一格的下半／上半。
    半磚內側那一面（下半的頂、上半的底）沒有 cullface；PositionTiledBlockModel 會依面的方向取對應那一格。"""
    out = {}
    T = K.T
    for i in range(T * T):
        r, c = divmod(i, T)
        win = [c * 2, r * 2, c * 2 + 2, r * 2 + 2]
        lower = [c * 2, r * 2 + 1, c * 2 + 2, r * 2 + 2]
        upper = [c * 2, r * 2, c * 2 + 2, r * 2 + 1]
        for kind, y0, y1, side_uv in (('slab8', 0, 8, lower), ('slab8top', 8, 16, upper)):
            faces = {}
            for f in ('down', 'up', 'north', 'south', 'west', 'east'):
                vertical = f in ('up', 'down')
                face = {'uv': win if vertical else side_uv, 'texture': '#' + ('top' if f == 'up' else 'bottom' if f == 'down' else 'side')}
                inner = (kind == 'slab8' and f == 'up') or (kind == 'slab8top' and f == 'down')
                if not inner:
                    face['cullface'] = f
                faces[f] = face
            out[f'models/block/ctm/{kind}_{i}.json'] = {
                'parent': 'minecraft:block/block', 'textures': {'particle': '#side'},
                'elements': [{'from': [0, y0, 0], 'to': [16, y1, 16], 'faces': faces}]}
    return out


def maps():
    out = []
    for k in range(K.SETS):
        t = B + f'{NAME}_ctm' + ('' if k == 0 else f'_v{k}')
        out.append({'side': t, 'top': t, 'bottom': t})
    return out


def tiled(template):
    return {'type': 'mcslime:position_tiled', 'size': K.T, 'template': B + 'ctm/' + template, 'maps': maps()}


def stairs_state(name):
    """原版階梯 blockstate（和 labyrinth_cream_brick_stairs 同一份對照表），換模型名稱。"""
    st = json.loads((RES / 'blockstates/labyrinth_cream_brick_stairs.json').read_text(encoding='utf-8'))
    return json.loads(json.dumps(st).replace('labyrinth_cream_brick_stairs', name))


def json_files():
    S = NAME + '_stairs'
    single = B + NAME
    f = slab_templates()
    f[f'blockstates/{NAME}.json'] = {'variants': {'': tiled('cube8')}}
    f[f'blockstates/{NAME}_slab.json'] = {'variants': {'type=bottom': tiled('slab8'), 'type=top': tiled('slab8top'),
                                                       'type=double': tiled('cube8')}}
    f[f'blockstates/{S}.json'] = stairs_state(S)
    f[f'models/block/{NAME}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': single}}
    f[f'models/block/{NAME}_slab.json'] = {'parent': 'minecraft:block/slab', 'textures': {'bottom': single, 'top': single, 'side': single}}
    f[f'models/block/{NAME}_slab_top.json'] = {'parent': 'minecraft:block/slab_top', 'textures': {'bottom': single, 'top': single, 'side': single}}
    for suf, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
        f[f'models/block/{S}{suf}.json'] = {'parent': f'minecraft:block/{parent}', 'textures': {'bottom': single, 'top': single, 'side': single}}
    for n in (NAME, NAME + '_slab', S):
        f[f'items/{n}.json'] = {'model': {'type': 'minecraft:model', 'model': B + n}}
    m = 'labyrinth_teal_moss'
    f[f'blockstates/{m}.json'] = {'variants': {'': [{'model': B + m}] + [{'model': B + m, 'y': y} for y in (90, 180, 270)]}}
    f[f'blockstates/{m}_carpet.json'] = {'variants': {'': {'model': B + m + '_carpet'}}}
    f[f'models/block/{m}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': B + m}}
    f[f'models/block/{m}_carpet.json'] = {'parent': 'minecraft:block/carpet', 'textures': {'wool': B + m}}
    for n in (m, m + '_carpet'):
        f[f'items/{n}.json'] = {'model': {'type': 'minecraft:model', 'model': B + n}}
    return f


# ---------------------------------------------------------------- 預覽：和遊戲同一個取塊（頂面 u=x, v=z）
def deck(sets, w=16, d=12):
    im = Image.new('RGBA', (w * 16, d * 16))
    for z in range(d):
        for x in range(w):
            k = 0
            if len(sets) > 1:
                h = x * 0x2F0F3A1B ^ 80 * 0x6C8E9CF5 ^ z * 0x5BD1E995 ^ 2 * 0x9E3779B9
                h &= (1 << 64) - 1
                h ^= h >> 29; h = (h * 0xBF58476D1CE4E5B9) & ((1 << 64) - 1); h ^= h >> 32
                k = h % len(sets)
            u, v = x % K.T, z % K.T
            im.alpha_composite(sets[k].crop((u * 16, v * 16, u * 16 + 16, v * 16 + 16)), (x * 16, z * 16))
    return im


def main():
    sets = paving_sets()
    one = single16()
    moss = teal_moss()
    files = json_files()
    PREVIEW.mkdir(parents=True, exist_ok=True)
    wall = Image.open(TEX / 'labyrinth_stone_brick.png').convert('RGBA')
    sheet = Image.new('RGBA', (16 * 16 + 8 + 4 * 16, 12 * 16), (30, 30, 36, 255))
    sheet.alpha_composite(deck(sets), (0, 0))
    for j in range(12):                                      # 右邊：牆的石磚（顏色對照）、單張、苔
        for i in range(2):
            sheet.alpha_composite(wall, (16 * 16 + 8 + i * 16, j * 16))
    for j in range(4):
        sheet.alpha_composite(one, (16 * 16 + 8 + 32, j * 16))
        sheet.alpha_composite(moss, (16 * 16 + 8 + 48, j * 16))
    sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save(PREVIEW / 'sky_paving_deck.png')
    avg = np.asarray(sets[0])[..., :3].reshape(-1, 3).mean(0)
    print('平均色 #%02x%02x%02x' % tuple(int(v) for v in avg))
    if DRY:
        print(f'（dry-run）貼圖 {len(sets) + 2} 張、JSON {len(files)} 個；預覽 {PREVIEW}')
        for k, im in enumerate(sets):
            im.save(PREVIEW / (f'{NAME}_ctm' + ('' if k == 0 else f'_v{k}') + '.png'))
        one.save(PREVIEW / f'{NAME}.png'); moss.save(PREVIEW / 'labyrinth_teal_moss.png')
        return
    for k, im in enumerate(sets):
        im.save(TEX / (f'{NAME}_ctm' + ('' if k == 0 else f'_v{k}') + '.png'))
    one.save(TEX / f'{NAME}.png')
    moss.save(TEX / 'labyrinth_teal_moss.png')
    for p, d in files.items():
        out = RES / p
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(d, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print(f'寫入 貼圖 {len(sets) + 2} 張、JSON {len(files)} 個；預覽 {PREVIEW}')


if __name__ == '__main__':
    main()
