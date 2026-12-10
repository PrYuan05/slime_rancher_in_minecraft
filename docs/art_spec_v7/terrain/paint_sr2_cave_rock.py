"""SR2 洞穴岩石：所有模組洞穴共用的洞壁、洞底、洞頂，加上熔岩谷與雪崖各自的洞岩（2026-12-10）。

使用者 2026-12-10：「先做洞岩貼圖與配色 請概括到所有模組內的洞穴」。模組原本各島的洞各用自己的岩石（星光海岸是黃砂岩、
熔岩谷是紫褐雜點岩與黑岩、彩虹原野是灰石），和 SR2 差很多。SR2 每一區的洞都用同一組洞穴材質（從場景檔量的，
見 docs/collab/models_review/caves_reference/4_sr2_cave_textures.png）：
  envCavesWalls01        洞壁  #9796b3  淡紫灰，柔和的波浪狀水平層理（洞壁面積 45~75%）
  envCavesWalls01_Grass  洞底  #5c5d90  深紫藍，斑駁，散著小卵石
  envCavesCeiling01      洞頂  #56628d  藍灰，一塊塊龜裂的板
  envMagma_DarkRock      熔岩谷洞岩 #595173  紫色板岩，板緣隆起（Batty 熔岩洞 51%）
  envIceArea_Rock01      雪崖洞岩 #5295cf  亮藍色、龜裂的冰岩，裂縫是亮線

材質設定卡（Material Brief）
- sr2_cave_wall：洞壁。物理：沉積岩的層理，一層層微微起伏，啞光、軟對比。現實參照：羚羊峽谷（Antelope Canyon）
  被水磨過的波浪層理砂岩，換成 SR2 的淡紫灰。原版基準：smooth_sandstone／calcite 的低對比（只借窄明度），
  結構用 island_gens.strata 的水平層。
- sr2_cave_floor：洞底。物理：被踩實的細碎土石，表面散著小卵石，啞光。現實參照：石灰岩洞穴地上的洞穴泥與碎石
  （cave fill）。原版基準：mud／packed_mud 的斑駁（只借斑塊大小），換成深紫藍。
- sr2_cave_roof：洞頂。物理：乾裂收縮成多邊形的板，板縫暗。現實參照：洞頂的龜裂泥板、乾涸湖床的多邊形裂紋。
  原版基準：cracked_deepslate_tiles（只借板塊大小與暗縫）。
- ev_cave_plate_rock：熔岩谷洞岩。物理：冷卻熔岩的板塊，板緣微隆而亮，縫深。現實參照：夏威夷繩狀熔岩冷卻後的板狀表面
  （slabby pahoehoe）。原版基準：basalt 頂面（只借密度），結構用 plates。
- pb_cave_ice_rock：雪崖洞岩。物理：結冰的岩面，裂紋裡的冰反光成亮線。現實參照：冰川冰洞壁上的冰裂紋（冰川藍）。
  原版基準：packed_ice（只借明度跨度），結構用 plates 的亮縫（edge='light'）。
- pb_cave_ice_floor：雪崖洞底（2026-12-10 第二輪：審查說冰洞「藍綠牆配灰綠地不太搭」，原本洞底是雪方塊，在青色霧裡
  變成灰綠）。物理：被踩實的冰屑與薄雪，散著小冰塊，啞光。現實參照：冰洞地上踩實的粒雪（firn）與碎冰。原版基準：
  snow_block／powder_snow 的柔和窄跨度（只借跨度），結構和洞底一樣用 sandy；色相同冰岩，平均亮度比冰岩高 ≤ 0.08。

用法（worktree 根目錄）：python -I docs/art_spec_v7/terrain/paint_sr2_cave_rock.py [--dry]
2026-12-10 審查後（review peer 轉述使用者：「洞穴的選用的材質變化太多…看起來很突兀」）：一個洞的主岩要佔約 80%，
變體之間 ΔLum ≤ 0.08。所以洞底、洞頂改成和洞壁同明度（洞壁 0.60、洞頂 0.57、洞底 0.53），只靠紋理（層理／龜裂板／卵石）
區分；不再照 SR2 原值把洞頂、洞底壓到 0.37（在 Minecraft 一格一格交錯時像棋盤）。
- ev_cave_lava_seam：熔岩谷洞岩裡的一條暗紅岩漿縫（點綴＋光源，light 9）。是 ev_cave_plate_rock 的 16 px 圖中間畫一條
  左右相接的波浪縫，世界裡沿岩層連成一條線（不是散點）。現實參照：冷卻熔岩殼裂開露出的暗紅熔岩縫。
寫入前先備份到 .texture_backups/2026-12-10_sr2_cave_rock/。預覽：build/previews/sr2_cave_rock.png。
"""
from __future__ import annotations

import importlib.util
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import ctm_core as C  # noqa: E402
import island_gens as G  # noqa: E402

_argv, sys.argv = sys.argv, [sys.argv[0], 'starlight', '--dry']   # the shared painter reads argv at import
_spec = importlib.util.spec_from_file_location('pic', HERE / 'paint_island_connected.py')
pic = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(pic)
sys.argv = _argv

DRY = '--dry' in sys.argv
W = C.Writer(Path('.texture_backups/2026-12-10_sr2_cave_rock'), DRY)
P = C.hs

SPECS = {
    'sr2_cave_wall': pic.rock(701, ['#6c6a8a', '#7b7998', '#8987a5', '#9796b3', '#a5a4bf', '#b6b5cc'], 255,
                              lines=7, amp=3.0, ks=(1, 2), tones=(2, 3, 3, 4, 3), seam_dark=.3, lip=.6, pockets=0, joints=0,
                              wiggle=1.4, grains=((1, 160), (-1, 160))),
    'sr2_cave_floor': dict(kind='cube', seed=702, pal=P(['#5b5c88', '#666794', '#7475a0', '#8384ad', '#9192b8', '#a1a2c4'], 245),
                           gen=G.sandy(base=3, patch=1.1, pebbles=12, pebble_tones=(1, 5), pits=5, grains=((1, 460), (-1, 460)))),
    'sr2_cave_roof': dict(kind='cube', seed=703, pal=P(['#5f6890', '#6b7499', '#7880a5', '#8590b0', '#939db9', '#a3abc4'], 230),
                          gen=G.plates(count=18, aspect=1.15, tones=(2, 3, 3, 4), edge='dark', cracks=8, grains=((1, 320), (-1, 320)))),
    'ev_cave_plate_rock': dict(kind='cube', seed=704, pal=P(['#38304a', '#433a57', '#4e4665', '#595173', '#685f81', '#7b7192'], 265),
                               gen=G.plates(count=13, aspect=1.25, tones=(2, 3, 3), edge='dark', cracks=6, lit=0.95, grains=((1, 340), (-1, 340)))),
    'pb_cave_ice_rock': dict(kind='cube', seed=705, pal=P(['#2f5f99', '#3a70ab', '#4682bd', '#5295cf', '#66a8da', '#86c0e6'], 215),
                             gen=G.plates(count=16, aspect=1.1, tones=(2, 3, 3, 2), edge='light', cracks=7, grains=((1, 280), (-1, 280)))),
    'pb_cave_ice_floor': dict(kind='cube', seed=706, pal=P(['#3f74aa', '#4c84b8', '#5a94c6', '#6ca5d3', '#7fb5dc', '#97c6e5'], 215),
                              gen=G.sandy(base=3, patch=1.1, pebbles=10, pebble_tones=(2, 5), pits=4, grains=((1, 420), (-1, 420)))),
}


SEAM = [(58, 30, 50, 255), (122, 44, 44, 255), (176, 72, 46, 255), (206, 106, 58, 255)]   # rim, glow, core, hot


def _seam_path(px, along, wobble_seed):
    """One seam across the tile: for each step t along it (0..15) the cross position c(t), entering and leaving at 7/8."""
    import math
    rim, glow, core, hot = SEAM
    for t in range(16):
        c = 7 + round(1.3 * math.sin(2 * math.pi * t / 16 + wobble_seed) - 1.3 * math.sin(wobble_seed)
                      + 0.6 * math.sin(4 * math.pi * t / 16 + 1.1 + wobble_seed) - 0.6 * math.sin(1.1 + wobble_seed))
        for d, col in ((-2, rim), (-1, glow), (0, core if t % 5 else hot), (1, core if (t * 7) % 3 else glow), (2, glow if t % 4 else rim), (3, rim)):
            u = (c + d) % 16
            x, y = (t, u) if along == 'h' else (u, t)
            if col == rim and px[x, y] in SEAM[1:]:
                continue   # a crossing seam's rim never cuts the other's glow
            px[x, y] = col


def lava_seam(base: Image.Image, kind: str) -> Image.Image:
    """Dark-red lava seams over the plate rock: 'h' crosses left to right, 'v' top to bottom, 'x' both (a junction).
    Every seam enters and leaves its edges at the same place (7/8), so neighbours join up across and up/down."""
    im = base.convert('RGBA').copy()
    px = im.load()
    if kind in ('h', 'x'):
        _seam_path(px, 'h', 0.0)
    if kind in ('v', 'x'):
        _seam_path(px, 'v', 1.7)
    return im


def main():
    results = {n: pic.build(n, s) for n, s in SPECS.items()}
    lines = []
    for n, r in results.items():
        lines += r['lines']
        if not DRY:
            pic.W = W
            pic.write(n, r)
            W.json(C.MODELS / f'{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'mcslime:block/{n}'}})
    plate = results['ev_cave_plate_rock']['small']['ev_cave_plate_rock']
    seams = {}
    for kind, n in (('h', 'ev_cave_lava_seam'), ('v', 'ev_cave_lava_seam_vertical'), ('x', 'ev_cave_lava_seam_cross')):
        seams[n] = im = lava_seam(plate, kind)
        if not DRY:
            W.image(C.OUT / f'{n}.png', im)
            if kind == 'v':   # top and bottom show the seam's end-on cut: the cross
                W.json(C.MODELS / f'{n}.json', {'parent': 'minecraft:block/cube_column', 'textures': {
                    'side': f'mcslime:block/{n}', 'end': 'mcslime:block/ev_cave_lava_seam_cross'}})
            else:
                W.json(C.MODELS / f'{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'mcslime:block/{n}'}})
            W.json(C.STATES / f'{n}.json', {'variants': {'': {'model': f'mcslime:block/{n}'}}})
    rows = [[im for ims in r['maps'].values() for im in ims] + [r['small'][n].resize((64, 64), Image.NEAREST)] for n, r in results.items()]
    import numpy as np
    h, v, x = seams['ev_cave_lava_seam'], seams['ev_cave_lava_seam_vertical'], seams['ev_cave_lava_seam_cross']
    demo = Image.new('RGBA', (64, 64))
    layout = ['pppp', 'hhxh', 'ppvp', 'ppvp']   # a stratum seam with a vein hanging from it, as the caves lay them
    for j, row in enumerate(layout):
        for i, ch in enumerate(row):
            demo.paste({'p': plate, 'h': h, 'v': v, 'x': x}[ch].convert('RGBA'), (i * 16, j * 16))
    rows.append([demo, h.resize((64, 64), Image.NEAREST), v.resize((64, 64), Image.NEAREST), x.resize((64, 64), Image.NEAREST)])
    sheet = Image.new('RGBA', (5 * 68 + 4, len(rows) * 68 + 4), (30, 30, 36, 255))
    for j, row in enumerate(rows):
        for i, im in enumerate(row):
            sheet.alpha_composite(im, (4 + i * 68, 4 + j * 68))
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save('build/previews/sr2_cave_rock.png')
    print('\n'.join(lines))
    print('preview build/previews/sr2_cave_rock.png')


if __name__ == '__main__':
    main()
