"""灰色迷宮各區磚的「連接＋隨機」重畫（2026-12-13，L1 稽核 D：大牆面看得出 16 px 格線、熔岩磚太紅）。

和天空區石材（docs/art_spec_v7/labyrinth_l6/paint_sky_stone_ctm.py）同一套：
  - 128 px 大圖＝8×8 格，依世界座標取塊（mcslime:position_tiled，size 8，模板 ctm/cube8），8 格才重複；
  - 每個方塊 4 組，依座標雜湊選；4 組石塊排法相同，差在多切的接縫與表面細微差；每 16 px 塊邊 1 px 四組相同。
  - 方塊 id 不變，只換 blockstate 與貼圖；半磚、階梯、牆用重畫的 16 px 單張（不連接）。

| 方塊 | 區域（LabyrinthChunkGenerator.buildZoneBlocks） | SR2 幀 | 改法 |
| :-- | :-- | :-- | :-- |
| labyrinth_wine_brick | 熔岩深處（主＋副） | f_032/034/047/051/053 | 紅→偏紫的灰粉（mauve），層高 16/24/32 的大塊斜角石 |
| labyrinth_indigo_brick | 水道主牆、夢境飾條 | f_076/079/085/086 | 亮半階；4/8 px 長條石板，長短不一 |
| labyrinth_lilac_brick | 水道飾條、夢境主牆 | f_040/042/044 | 色相不變；8/16 px 平整方石，大小不一 |
| labyrinth_pale_brick | 稜晶核心與其他區的主色 | f_039 | 色相不變；8/16/24 px 大方石；頂面（地板）另做 32 px 大地磚 |
| labyrinth_stone_brick | 副色（飾條、拱圈、地板邊） | f_039 | 色相不變；8 px 規則層磚、長短不一 |
| terrarium_glass | 溫室 | f_054/092 | 每格都有框→兩格一框的大玻璃，反光斜紋位置隨機（size 4） |

色盤：每條 8 色，索引角色和天空石相同（0 最暗接縫、1 接縫、2 陰影、3~5 石面、6 斜角受光、7 高光）；
亮部往暖（色相往粉紅轉）、暗部往冷（往藍轉），淺色石的飽和度至少 12%（檢核 [12] 才不會被算成灰色）。

用法：python -I docs/art_spec_v7/labyrinth_l3/paint_lab_bricks_ctm.py [--dry-run]
"""
from __future__ import annotations

import json
import random
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
L6 = HERE.parent / 'labyrinth_l6'
sys.path.insert(0, str(L6))
sys.path.insert(0, str(HERE.parent / 'terrain'))
import paint_sky_stone as sky  # noqa: E402
import paint_sky_stone_ctm as C  # noqa: E402

hsv = sky.hsv
ROOT = sky.ROOT
RES = sky.RES
TEX = RES / 'textures/block'
PREVIEW = ROOT / 'build/previews/lab_bricks'
BACKUP = ROOT / '.texture_backups/2026-12-13_lab_bricks_ctm'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

RAMPS = {
    # 熔岩區的方塊光偏橘紅，遊戲裡會把石頭推向洋紅，所以底色再往紫、再灰一點（實機截圖校正過）
    'wine': [hsv(278, .28, .30), hsv(285, .27, .37), hsv(292, .25, .44), hsv(298, .23, .50), hsv(302, .22, .545),
             hsv(306, .21, .59), hsv(313, .19, .66), hsv(320, .17, .72)],
    'indigo': [hsv(244, .34, .28), hsv(250, .33, .35), hsv(256, .32, .42), hsv(261, .30, .48), hsv(265, .29, .525),
               hsv(270, .28, .57), hsv(277, .26, .64), hsv(285, .24, .70)],
    'lilac': [hsv(248, .22, .55), hsv(255, .21, .62), hsv(264, .19, .70), hsv(273, .175, .76), hsv(277, .165, .80),
              hsv(281, .155, .84), hsv(287, .145, .89), hsv(293, .13, .93)],
    'pale': [hsv(245, .17, .58), hsv(252, .16, .66), hsv(258, .145, .73), hsv(264, .135, .79), hsv(268, .13, .83),
             hsv(273, .128, .87), hsv(282, .125, .91), hsv(292, .122, .945)],
    'stone': [hsv(236, .18, .45), hsv(243, .17, .52), hsv(251, .16, .59), hsv(260, .145, .65), hsv(264, .14, .69),
              hsv(268, .135, .73), hsv(274, .13, .79), hsv(281, .125, .84)],
}

# name: (layout seed, heights, weights, wmin, wmax, gap, paint kwargs, split_p)
LAYOUTS = {
    'wine': (811, (16, 24, 32), (4, 3, 2), 20, 56, 6, dict(vjoint=1, hjoint=0, fine_w=0.68, micro=0.92), 0.5),
    'indigo': (821, (4, 8), (2, 3), 12, 40, 4, dict(fine_w=0.55, micro=0.75, hjoint=None), 0.4),
    'lilac': (831, (8, 16), (3, 2), 12, 32, 4, dict(fine_w=0.62, micro=0.75), 0.5),
    'pale': (841, (8, 16, 24), (3, 4, 2), 16, 44, 5, dict(fine_w=0.62, micro=0.75), 0.55),
    'stone': (851, (8,), (1,), 12, 26, 4, dict(fine_w=0.6, micro=0.75), 0.45),
    'pale_floor': (861, (32,), (1,), 32, 32, 8, dict(fine_w=0.68, micro=0.92), 0.0),
}


def levels(off):
    return C.stone_levels(off)


def big_sets(name, ramp_name=None):
    seed, hs, ws, wmin, wmax, gap, kw, sp = LAYOUTS[name]
    st = C.courses(random.Random(seed), hs, ws, wmin, wmax, gap=gap)
    sets = C.make_sets(st, seed // 10, levels, split_p=sp, **kw)
    return [C.to_img(i, RAMPS[ramp_name or name]) for i in sets]


def single16(name, ramp_name=None):
    """16 px 單張（半磚／階梯／牆、物品、粒子）：同一套排石法，週期 16。"""
    seed, hs, ws, wmin, wmax, gap, kw, sp = LAYOUTS[name]
    saved = (C.N, C.RING, C.vnoise)
    orig = C.vnoise
    try:
        C.N = 16
        C.RING = C.ring()
        C.vnoise = lambda s, cell: orig_small(orig, s, min(cell, 8))
        hs16 = tuple(h for h in hs if h <= 16) or (16,)
        ws16 = tuple(w for h, w in zip(hs, ws) if h <= 16) or (1,)
        st = C.courses(random.Random(seed + 5), hs16, ws16, min(wmin, 8), min(wmax, 16), gap=min(gap, 4))
        idx = C.paint(st, seed + 3, levels, **kw)
        C.undither(idx)
        return C.to_img(idx, RAMPS[ramp_name or name])
    finally:
        C.N, C.RING, C.vnoise = saved


def orig_small(orig, seed, cell):
    return orig(seed, cell)


# ---------------------------------------------------------------- 溫室玻璃
GLASS4 = 4
GN = 64


def glass_sets():
    """64 px＝4×4 格：每 2 格一道 2 px 淡紫石框（框在格邊上，四組相同），框內是淡綠玻璃；斜向反光條位置每組不同。"""
    frame_l, frame_m, frame_d = (236, 230, 248, 255), (196, 188, 218, 255), (122, 114, 148, 255)
    pane = (219, 222, 237, 72)            # 舊 terrarium_glass.png 最常見的玻璃色（固定下來，重跑才不會越畫越偏）
    glint = (min(255, pane[0] + 60), min(255, pane[1] + 60), min(255, pane[2] + 55), min(255, pane[3] + 60))
    glint2 = (min(255, pane[0] + 30), min(255, pane[1] + 30), min(255, pane[2] + 28), min(255, pane[3] + 30))
    ring = np.zeros((GN, GN), bool)
    k = np.arange(GN) % 16
    ring[(k == 0) | (k == 15), :] = True
    ring[:, (k == 0) | (k == 15)] = True
    sets = []
    for s in range(4):
        a = np.zeros((GN, GN, 4), np.uint8)
        a[:, :] = pane
        wv = C.vnoise(950 + s, 4)[:GN, :GN] if C.N >= GN else None
        for y in range(GN):                                   # 玻璃本身的微波紋：3 個很近的色調，成簇
            for x in range(GN):
                v = wv[y, x] if wv is not None else 0.5
                d = -8 if v < 0.33 else 8 if v > 0.67 else 0
                a[y, x] = (max(0, min(255, pane[0] + d)), max(0, min(255, pane[1] + d)), max(0, min(255, pane[2] + d)), pane[3])
        rnd = random.Random(900 + s)
        for _ in range(3):                                    # 斜向反光（左下→右上，2 條平行）
            x0, y0, ln = rnd.randrange(GN), rnd.randrange(GN), rnd.randint(8, 14)
            for i in range(ln):
                a[(y0 - i) % GN, (x0 + i) % GN] = glint
                a[(y0 - i + 1) % GN, (x0 + i) % GN] = glint2
                if i < ln - 4:
                    a[(y0 - i + 3) % GN, (x0 + i) % GN] = glint2
        for c in range(0, GN, 32):                            # 框：x=c-1、c（兩格交界）
            for t, col in ((c - 1, frame_m), (c, frame_l)):
                a[:, t % GN] = col
                a[t % GN, :] = col
            a[(c + 1) % GN, :] = frame_d if True else a[(c + 1) % GN, :]
            a[:, (c - 2) % GN] = frame_d
        if s:
            a[ring] = sets[0][ring]
        sets.append(a)
    return [Image.fromarray(x, 'RGBA') for x in sets], pane


def glass_single(pane):
    a = np.zeros((16, 16, 4), np.uint8)
    a[:, :] = pane
    for y in range(2, 14):                                    # 微波紋（同大圖）
        for x in range(2, 14):
            d = ((x // 2 + y // 3) % 3 - 1) * 8
            a[y, x] = (max(0, min(255, pane[0] + d)), max(0, min(255, pane[1] + d)), max(0, min(255, pane[2] + d)), pane[3])
    for i in range(3, 10):
        a[12 - i, i] = (min(255, pane[0] + 60), min(255, pane[1] + 60), min(255, pane[2] + 55), min(255, pane[3] + 60))
    a[0, :] = a[:, 0] = (236, 230, 248, 255)                  # 上左受光
    a[15, :] = a[:, 15] = (122, 114, 148, 255)                # 下右背光
    a[1, 1:15] = a[1:15, 1] = (196, 188, 218, 255)
    a[14, 1:15] = a[1:15, 14] = (160, 152, 184, 255)
    return Image.fromarray(a, 'RGBA')


def glass_templates():
    out = {}
    for i in range(GLASS4 * GLASS4):
        r, c = divmod(i, GLASS4)
        win = [c * 4, r * 4, c * 4 + 4, r * 4 + 4]
        faces = {f: {'uv': win, 'texture': '#' + C.C.SLOT.get(f, 'side'), 'cullface': f} for f in C.C.FACES}
        out[f'models/block/ctm/glass4_{i}.json'] = {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent',
                                                    'textures': {'particle': '#side'},
                                                    'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}
    return out


# ---------------------------------------------------------------- 輸出
BLOCKS = {   # 方塊 → (側面大圖名, 頂底大圖名)
    'labyrinth_wine_brick': ('wine', 'wine'),
    'labyrinth_indigo_brick': ('indigo', 'indigo'),
    'labyrinth_lilac_brick': ('lilac', 'lilac'),
    'labyrinth_pale_brick': ('pale', 'pale_floor'),
    'labyrinth_stone_brick': ('stone', 'stone'),
}


def tex_name(block, kind, k):
    return f'{block}_{kind}' + ('' if k == 0 else f'_v{k}')


def build():
    tex, files = {}, {}
    for block, (side, top) in BLOCKS.items():
        maps = []
        side_sets = big_sets(side)
        top_sets = side_sets if top == side else big_sets(top, 'pale')
        for k in range(4):
            tex[tex_name(block, 'ctm', k)] = side_sets[k]
            if top != side:
                tex[tex_name(block, 'floor_ctm', k)] = top_sets[k]
            t_side = B + tex_name(block, 'ctm', k)
            t_top = B + tex_name(block, 'floor_ctm' if top != side else 'ctm', k)
            maps.append({'side': t_side, 'top': t_top, 'bottom': t_top})
        files[f'blockstates/{block}.json'] = {'variants': {'': {'type': 'mcslime:position_tiled', 'size': 8,
                                                                'template': 'mcslime:block/ctm/cube8', 'maps': maps}}}
        tex[block] = single16(side)
    gsets, pane = glass_sets()
    maps = []
    for k, im in enumerate(gsets):
        n = tex_name('terrarium_glass', 'ctm', k)
        tex[n] = im
        maps.append({'side': B + n, 'top': B + n, 'bottom': B + n})
    tex['terrarium_glass'] = glass_single(pane)
    files['blockstates/terrarium_glass.json'] = {'variants': {'': {'type': 'mcslime:position_tiled', 'size': GLASS4,
                                                                   'template': 'mcslime:block/ctm/glass4', 'maps': maps}}}
    files.update(glass_templates())
    return tex, files


OLD_VARIANTS = [f'labyrinth_{b}_brick_v{i}' for b in ('wine', 'indigo', 'lilac') for i in (1, 2)]


def backup(path):
    if path.exists():
        dst = BACKUP / path.relative_to(RES)
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)


def wall_preview(sets, cols=6, rows=6, face=3, top=False):
    if not top:
        return C.wall(lambda x, y: sets, cols, rows, x0=3, y_top=70)
    im = Image.new('RGBA', (cols * 16, rows * 16))
    for r in range(rows):
        for c in range(cols):
            im.alpha_composite(C.face_tile(sets, 1, 3 + c, 64, 10 + r), (c * 16, r * 16))
    return im


def preview(tex):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    panels = []
    for block, (side, top) in BLOCKS.items():
        sets = [tex[tex_name(block, 'ctm', k)] for k in range(4)]
        panels.append((block + ' 6x6', wall_preview(sets)))
        if top != side:
            fs = [tex[tex_name(block, 'floor_ctm', k)] for k in range(4)]
            panels.append((block + ' floor 6x6', wall_preview(fs, top=True)))
    gs = [tex[tex_name('terrarium_glass', 'ctm', k)] for k in range(4)]
    g = Image.new('RGBA', (96, 96), (70, 110, 70, 255))
    for r in range(6):
        for c in range(6):
            x, y = c, 70 - r
            u, v = x % 4, (-y) % 4
            k = C.C.pick_set(x, y, 0, 3, 4)
            g.alpha_composite(gs[k].crop((u * 16, v * 16, u * 16 + 16, v * 16 + 16)), (c * 16, r * 16))
    panels.append(('terrarium_glass 6x6', g))
    sc = 3
    cell = 96 * sc + 30
    out = Image.new('RGB', (4 * (96 * sc + 20), 2 * cell + 10), (30, 30, 36))
    d = ImageDraw.Draw(out)
    for i, (n, im) in enumerate(panels):
        x, y = (i % 4) * (96 * sc + 20) + 10, (i // 4) * cell + 6
        d.text((x, y), n, fill=(235, 235, 235))
        out.paste(im.resize((96 * sc, 96 * sc), Image.NEAREST).convert('RGB'), (x, y + 16))
    out.save(PREVIEW / 'lab_bricks_6x6.png')
    singles = Image.new('RGB', (6 * 160, 180), (30, 30, 36))
    d = ImageDraw.Draw(singles)
    for i, n in enumerate(list(BLOCKS) + ['terrarium_glass']):
        t = Image.new('RGBA', (48, 48), (70, 110, 70, 255))
        for a in range(3):
            for b in range(3):
                t.alpha_composite(tex[n], (a * 16, b * 16))
        singles.paste(t.resize((144, 144), Image.NEAREST).convert('RGB'), (i * 160 + 8, 28))
        d.text((i * 160 + 8, 6), n.replace('labyrinth_', ''), fill=(235, 235, 235))
    singles.save(PREVIEW / 'lab_bricks_16px.png')


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    tex, files = build()
    preview(tex)
    if not DRY:
        for n, im in tex.items():
            p = TEX / f'{n}.png'
            backup(p)
            im.save(p)
        for rel, data in files.items():
            p = RES / rel
            backup(p)
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(json.dumps(data, indent=2, ensure_ascii=False) + chr(10), encoding='utf-8')
        for n in OLD_VARIANTS:                 # 舊的 16 px v1／v2 隨機變體（已改成連接大圖）
            for p in (TEX / f'{n}.png', RES / 'models/block' / f'{n}.json'):
                if p.exists():
                    backup(p)
                    p.unlink()
    print(f'{"（試跑）" if DRY else "寫入"} 貼圖 {len(tex)} 張、JSON {len(files)} 個；預覽 {PREVIEW}')


if __name__ == '__main__':
    main()
