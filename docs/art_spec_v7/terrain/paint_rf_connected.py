#!/usr/bin/env python3
"""彩虹原野方塊：連接材質（4×4 位置平鋪）與隨機材質（共用邊緣的變體）（2026-12-09）。

使用者回饋：16 px 的岩石一格一格重複太明顯、孔太多、要做連接材質與隨機材質，並且要做完整的連貫性檢查。

連接材質（客戶端模型 mcslime:position_tiled，PositionTiledBlockModel）：
- 一張 64×64 的無縫大圖切成 4×4 塊，每一面依方塊在那個平面上的世界座標取對應的一塊，所以 4 格寬的岩壁是一整片連續的岩層，
  不再是同一個 16 px 方格重複。
- sr2_soft_rock／_light（波浪水平層理，層界時斷時續）、sr2_soft_rock_dark（玄武岩式岩板）、rf_coral_rock／_light（珊瑚柱，孔少很多）。
- 原本 16 px 的貼圖保留，給物品圖示、粒子，以及借用它的方塊（gordo_geyser 側面、guide_beacon）。

隨機材質（原版 weighted variants，不旋轉）：
- sr2_sand、sr2_soil、sr2_sandstone（頂＋側）、rainbow_grass_block（草頂＋側面土）各 4 款。
- 每款的最外 1 px 和基本款完全一樣，內部用不同種子重畫，所以任兩款左右上下相鄰都無縫（連貫性檢查會逐對驗證）。
- rainbow_grass_block 原本的 4 向旋轉拿掉：旋轉後的邊緣和沒轉的鄰格接不起來。

連貫性檢查（輸出 build/previews/rf_continuity.png 與文字報告）：
- 每張貼圖自身平鋪的左右、上下接縫；每組變體兩兩相鄰的接縫；64×64 大圖的環繞接縫。
- 接縫處的平均明度差 ÷ 內部各列（行）相鄰明度差的第 90 百分位，> 1.15 判為接縫明顯（接縫比圖裡幾乎所有的線都強＝看得到格線）。
- 鄰接方塊並排圖：草方塊／土、土／沙、沙／砂岩、岩石／草、珊瑚／沙、樹幹側面／頂面。

用法（worktree 根目錄）：python -I docs/art_spec_v7/terrain/paint_rf_connected.py [--dry]
先跑 paint_rf_repaint.py（16 px 基本款），再跑本檔。
"""
from __future__ import annotations

import json
import math
import random
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
import paint_rf_repaint as P  # noqa: E402

OUT = P.OUT
MODELS = Path('src/main/resources/assets/mcslime/models/block')
STATES = Path('src/main/resources/assets/mcslime/blockstates')
BACKUP = Path('.texture_backups/2026-12-09_rf_connected')
PREVIEW = Path('build/previews/rf_connected.png')
CONT = Path('build/previews/rf_continuity.png')
DRY = '--dry' in sys.argv
try:
    FONT = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 13)
except OSError:
    FONT = ImageFont.load_default()
S = 64          # connected texture size (4 x 4 blocks)
T = 4


def wd(a: float, b: float, n: int) -> float:
    d = (a - b) % n
    return d - n if d > n / 2 else d


def grain(rng: random.Random, idx: np.ndarray, spots, size=(2, 5), rows=(1, 2), lo=1, hi=4):
    """One-step lighter / darker short horizontal runs (micro texture), wrapping."""
    h, w = idx.shape
    for d, count in spots:
        for _ in range(count):
            x0 = rng.randrange(w); y0 = rng.randrange(h); ln = rng.randint(*size); rr = rng.randint(*rows)
            for dy in range(rr):
                off = rng.choice((0, 0, 1)) if dy else 0
                for dx in range(ln - (1 if dy and ln > 2 else 0)):
                    y, x = (y0 + dy) % h, (x0 + dx + off) % w
                    if idx[y, x] not in (0, 5):
                        idx[y, x] = max(lo, min(hi, idx[y, x] + d))


# ---------------------------------------------------------------- 64x64 soft rock: wavy, broken strata
def strata64(seed: int, n_lines=9, amp=2.0, pockets=7) -> np.ndarray:
    rng = random.Random(seed)
    idx = np.zeros((S, S), int)
    gap = S / n_lines
    lines, shows = [], []
    for i in range(n_lines):
        base = gap * (i + .5) + rng.uniform(-.8, .8)
        k = rng.choice((1, 1, 2)); a = amp * rng.uniform(.55, 1.0); ph = rng.uniform(0, 6.28); ph2 = rng.uniform(0, 6.28)
        lines.append([int(base + a * math.sin(2 * math.pi * k * x / S + ph) + .5 * math.sin(2 * math.pi * 3 * x / S + ph2) + .7 * math.sin(2 * math.pi * 7 * x / S + ph)) for x in range(S)])
        k3 = rng.choice((1, 2)); ph3 = rng.uniform(0, 6.28); cut = rng.uniform(-.5, .1)
        shows.append([math.sin(2 * math.pi * k3 * x / S + ph3) > cut for x in range(S)])   # seams fade out and back in
    tones = [rng.choice((2, 3, 3)) for _ in range(n_lines)]
    for i in range(1, n_lines):
        if tones[i] == tones[i - 1] == 2:
            tones[i] = 3
    for x in range(S):
        for y in range(S):
            band = sum(1 for ln in lines if ln[x] <= y) % n_lines
            idx[y, x] = tones[band]
    grain(rng, idx, [(1, 300), (-1, 280)], size=(2, 4), rows=(1, 2))
    for ln, sh in zip(lines, shows):
        for x in range(S):
            if not sh[x]:
                continue
            y = ln[x] % S
            idx[y, x] = 1 if rng.random() < 0.88 else 0
            if rng.random() < 0.55:
                idx[(y + 1) % S, x] = 4                       # lit lip on top of the layer below
    # weathered pockets: a dark hollow with a lit lower lip (SR2 bread-rock dents)
    for _ in range(pockets):
        cx, cy = rng.uniform(0, S), rng.uniform(0, S); rx, ry = rng.uniform(1.6, 2.8), rng.uniform(.9, 1.4)
        for y in range(S):
            for x in range(S):
                dx, dy = wd(x + .5, cx, S) / rx, wd(y + .5, cy, S) / ry
                e = dx * dx + dy * dy
                if e <= 1:
                    idx[y, x] = 1 if dy < .2 else 2
                elif e <= 1.9 and dy > .5:
                    idx[y, x] = 4
    # a few short vertical joints with a lit left side
    for _ in range(5):
        x = rng.randrange(S); y = rng.randrange(S)
        for i in range(rng.randint(2, 3)):
            idx[(y + i) % S, x] = 0
            idx[(y + i) % S, (x - 1) % S] = max(idx[(y + i) % S, (x - 1) % S], 4)
    for y in range(S):
        for x in range(S):
            if idx[y, x] == 4 and rng.random() < 0.12:
                idx[y, x] = 5
    idx = P.hshare(idx, rng, 0.4, keep=(0,))
    return P.deorphan(idx, keep=(0,))


def plates64(seed: int, n=24) -> np.ndarray:
    rng = random.Random(seed)
    pts = [(rng.uniform(0, S), rng.uniform(0, S)) for _ in range(n)]
    tone = [rng.choice((2, 3, 3, 4)) for _ in pts]
    lab = np.zeros((S, S), int)
    for y in range(S):
        for x in range(S):
            d = [math.hypot(wd(x + .5, px, S), wd(y + .5, py, S) * 1.35) for px, py in pts]
            lab[y, x] = int(np.argmin(d))
    idx = np.zeros((S, S), int)
    for y in range(S):
        for x in range(S):
            l = lab[y, x]
            idx[y, x] = tone[l]
            r, dn = lab[y, (x + 1) % S], lab[(y + 1) % S, x]
            lf, up = lab[y, (x - 1) % S], lab[(y - 1) % S, x]
            if r != l or dn != l:
                idx[y, x] = 1 if rng.random() < 0.8 else 0
            elif lf != l or up != l:
                idx[y, x] = 4 if rng.random() < 0.85 else 5
            elif lab[(y + 1) % S, (x + 1) % S] != l:
                idx[y, x] = 1
    grain(rng, idx, [(1, 170), (-1, 170)], size=(2, 4), rows=(1, 2), lo=2, hi=4)
    idx = P.hshare(idx, rng, 0.3, keep=(0, 5))
    return P.deorphan(idx, keep=(0,))


def coral64(seed: int, n_pores=11, dimples=12) -> np.ndarray:
    rng = random.Random(seed)
    idx = np.full((S, S), 3, int)
    grain(rng, idx, [(-1, 430), (1, 400)], size=(2, 4), rows=(1, 2), lo=2, hi=4)
    pores = []
    while len(pores) < n_pores:
        c = (rng.uniform(0, S), rng.uniform(0, S), rng.choice((1.0, 1.3, 1.6, 2.0, 2.4)))
        if all(math.hypot(wd(c[0], p[0], S), wd(c[1], p[1], S)) > c[2] + p[2] + 5 for p in pores):
            pores.append(c)
    for cx, cy, r in pores:
        for y in range(S):
            for x in range(S):
                dx, dy = wd(x + .5, cx, S), wd(y + .5, cy, S)
                d = math.hypot(dx, dy)
                if d <= r:
                    idx[y, x] = 0 if (dx + dy) < 0.3 or r < 1.2 else 1
                elif d <= r + 1.0:
                    if dx + dy > 0.6:
                        idx[y, x] = 5
                    elif dx + dy < -0.6:
                        idx[y, x] = min(idx[y, x], 2)
    # shallow dimples: no hole, a darker dish with a lit lower-right rim
    for _ in range(dimples):
        cx, cy, r = rng.uniform(0, S), rng.uniform(0, S), rng.uniform(.9, 1.5)
        for y in range(S):
            for x in range(S):
                dx, dy = wd(x + .5, cx, S), wd(y + .5, cy, S)
                d = math.hypot(dx, dy)
                if idx[y, x] in (0, 1, 5):
                    continue
                if d <= r:
                    idx[y, x] = 2
                elif d <= r + .9 and dx + dy > .5:
                    idx[y, x] = 4
    idx = P.hshare(idx, rng, 0.35, keep=(0, 1, 5))
    return P.deorphan(idx, keep=(0, 5))


def connected() -> dict[str, Image.Image]:
    return {k: P.edge_roll(v) for k, v in {
        'sr2_soft_rock': P.render(strata64(111), P.ROCK),
        'sr2_soft_rock_light': P.render(strata64(112, n_lines=7, amp=1.6, pockets=5), P.ROCK_LIGHT),
        'sr2_soft_rock_dark': P.render(plates64(113), P.ROCK_DARK),
        'rf_coral_rock': P.render(coral64(121), P.CORAL),
        'rf_coral_rock_light': P.render(coral64(122, n_pores=9, dimples=10), P.CORAL_LIGHT),
    }.items()}


# ---------------------------------------------------------------- random variants with a shared 1 px border
def share_border(base: Image.Image, var: Image.Image) -> Image.Image:
    b = np.array(base.convert('RGBA')); v = np.array(var.convert('RGBA'))
    n = b.shape[0]
    out = v.copy()
    out[0, :] = b[0, :]; out[n - 1, :] = b[n - 1, :]; out[:, 0] = b[:, 0]; out[:, n - 1] = b[:, n - 1]
    # heal the ring just inside the border: a pixel unlike all 4 neighbours takes the most common neighbour
    for _ in range(2):
        cur = out.copy()
        for y in range(1, n - 1):
            for x in range(1, n - 1):
                if not (x in (1, n - 2) or y in (1, n - 2)):
                    continue
                me = tuple(cur[y, x])
                nb = [tuple(cur[y + dy, x + dx]) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
                if me not in nb:
                    out[y, x] = max(set(nb), key=nb.count)
    return Image.fromarray(out, 'RGBA')


def rolled(base: Image.Image, dx: int, dy: int) -> Image.Image:
    return Image.fromarray(np.roll(np.array(base.convert('RGBA')), (dy, dx), (0, 1)), 'RGBA')


def variants(base_tex: dict[str, Image.Image]) -> dict[str, list[Image.Image]]:
    v: dict[str, list[Image.Image]] = {}
    v['sr2_sand'] = [P.sand(s) for s in (301, 302, 303)]
    v['sr2_sandstone_top'] = [P.sandstone_top(s) for s in (311, 312, 313)]
    v['sr2_sandstone'] = [P.sandstone_side(s) for s in (321, 323, 325)]
    v['rainbow_grass_top'] = [P.grass_top(s) for s in (331, 333, 335)]   # interiors differ; border = base
    v['sr2_soil'] = [P.soil(s) for s in (341, 342, 343)]
    out = {k: [share_border(base_tex[k], im) for im in ims] for k, ims in v.items()}
    out['rainbow_grass_side_overlay'] = [P.grass_overlay(t) for t in out['rainbow_grass_top']]
    return out


# ---------------------------------------------------------------- models and blockstates
FACES = ('down', 'up', 'north', 'south', 'west', 'east')


def model_files(conn: dict, var: dict) -> dict[Path, dict]:
    files: dict[Path, dict] = {}
    for i in range(T * T):
        r, c = divmod(i, T)
        w = 16 // T
        files[MODELS / 'ctm' / f'tile{T}_{i}.json'] = {
            'parent': 'minecraft:block/block',
            'textures': {'particle': '#all'},
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16],
                          'faces': {f: {'uv': [c * w, r * w, c * w + w, r * w + w], 'texture': '#all', 'cullface': f} for f in FACES}}]}
    for name in conn:
        for i in range(T * T):
            files[MODELS / 'ctm' / f'{name}_{i}.json'] = {'parent': f'mcslime:block/ctm/tile{T}_{i}',
                                                         'textures': {'all': f'mcslime:block/{name}_ctm'}}
        files[STATES / f'{name}.json'] = {'variants': {'': {
            'type': 'mcslime:position_tiled', 'size': T,
            'tiles': [{'model': f'mcslime:block/ctm/{name}_{i}'} for i in range(T * T)]}}}
    for name in ('sr2_sand', 'sr2_soil'):
        for k in range(1, 4):
            files[MODELS / f'{name}_v{k}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'mcslime:block/{name}_v{k}'}}
        files[STATES / f'{name}.json'] = {'variants': {'': [{'model': f'mcslime:block/{name}'}] +
                                                       [{'model': f'mcslime:block/{name}_v{k}'} for k in range(1, 4)]}}
    for k in range(1, 4):
        files[MODELS / f'sr2_sandstone_v{k}.json'] = {
            'parent': 'minecraft:block/cube_bottom_top',
            'textures': {'top': f'mcslime:block/sr2_sandstone_top_v{k}', 'side': f'mcslime:block/sr2_sandstone_v{k}',
                         'bottom': 'mcslime:block/sr2_sandstone_bottom', 'particle': 'mcslime:block/sr2_sandstone'}}
    files[STATES / 'sr2_sandstone.json'] = {'variants': {'': [{'model': 'mcslime:block/sr2_sandstone'}] +
                                                         [{'model': f'mcslime:block/sr2_sandstone_v{k}'} for k in range(1, 4)]}}
    grass = json.loads((MODELS / 'rainbow_grass_block.json').read_text(encoding='utf-8'))
    for k in range(1, 4):
        g = json.loads(json.dumps(grass))
        g['textures'].update({'top': f'mcslime:block/rainbow_grass_top_v{k}', 'side': f'mcslime:block/sr2_soil_v{k}',
                              'overlay': f'mcslime:block/rainbow_grass_side_overlay_v{k}',
                              'bottom': f'mcslime:block/sr2_soil_v{k}'})
        files[MODELS / f'rainbow_grass_block_v{k}.json'] = g
    st = json.loads((STATES / 'rainbow_grass_block.json').read_text(encoding='utf-8'))
    st['variants']['snowy=false'] = [{'model': 'mcslime:block/rainbow_grass_block'}] + \
        [{'model': f'mcslime:block/rainbow_grass_block_v{k}'} for k in range(1, 4)]
    files[STATES / 'rainbow_grass_block.json'] = st
    return files


# ---------------------------------------------------------------- continuity checks
def lum(im: Image.Image) -> np.ndarray:
    a = np.array(im.convert('RGBA')).astype(float)
    return a[..., :3] @ [.2126, .7152, .0722]


def pair_steps(L: np.ndarray, horiz: bool) -> np.ndarray:
    """Mean luminance step of every interior column pair (horiz) or row pair."""
    return np.abs(np.diff(L, axis=1)).mean(axis=0) if horiz else np.abs(np.diff(L, axis=0)).mean(axis=1)


def seam(a: Image.Image, b: Image.Image, horiz=True) -> float:
    """b placed right of a (horiz) or below a. Score = seam step / the worst interior step of a and b:
    a texture painted on a torus has its seam behave like any other column, so > 1 means the seam is the
    strongest line in the picture (visible grid)."""
    La, Lb = lum(a), lum(b)
    s = np.abs(La[:, -1] - Lb[:, 0]).mean() if horiz else np.abs(La[-1, :] - Lb[0, :]).mean()
    inner = np.concatenate([pair_steps(La, horiz), pair_steps(Lb, horiz)])
    return s / (np.percentile(inner, 90) + 1e-6)


LIMIT = 1.15


def continuity(tex16: dict[str, Image.Image], conn: dict, var: dict) -> list[str]:
    lines, bad = [], 0
    for name, im in sorted(tex16.items()):
        if im.size != (16, 16) or np.array(im)[..., 3].min() < 128 or name in ('cuberry_log', 'pogofruit_log'):
            continue                       # thin trunks show only x 5..10: checked as 細樹幹 below
        h, v = seam(im, im, True), seam(im, im, False)
        flag = '⚠' if max(h, v) > LIMIT else 'ok'
        bad += flag != 'ok'
        lines.append(f'{flag:2} 自身平鋪  {name:24} 左右 {h:.2f}  上下 {v:.2f}')
    for name in ('cuberry_log', 'pogofruit_log'):      # thin 6 px trunks: all four faces show x 5..10 of the side
        w = tex16[name].crop((5, 0, 11, 16))
        h, v = seam(w, w, True), seam(w, w, False)
        flag = '⚠' if max(h, v) > LIMIT else 'ok'
        bad += flag != 'ok'
        lines.append(f'{flag:2} 細樹幹    {name:24} 轉角 {h:.2f}  上下疊 {v:.2f}')
    for name, im in conn.items():
        h, v = seam(im, im, True), seam(im, im, False)
        flag = '⚠' if max(h, v) > LIMIT else 'ok'
        bad += flag != 'ok'
        lines.append(f'{flag:2} 64 連接   {name:24} 左右 {h:.2f}  上下 {v:.2f}')
    for k, top in enumerate([tex16['rainbow_grass_top']] + var['rainbow_grass_top']):
        ov = np.array(([tex16['rainbow_grass_side_overlay']] + var['rainbow_grass_side_overlay'])[k])[0]
        t = np.array(top)
        faces = {'南': t[15], '北': t[0][::-1], '西': t[:, 0], '東': t[:, 15][::-1]}
        diff = {f: int(np.abs(e.astype(int) - ov.astype(int))[:, :3].max()) for f, e in faces.items()}
        flag = 'ok' if max(diff.values()) == 0 else '⚠'
        bad += flag != 'ok'
        lines.append(f'{flag:2} 草頂↔側面草皮 第 {k} 款  ' + '  '.join(f'{f}{d}' for f, d in diff.items()) + '（0＝完全接上）')
    for name, ims in var.items():
        if name == 'rainbow_grass_side_overlay':
            continue
        allv = [tex16[name]] + ims
        worst = max(max(seam(a, b, True), seam(a, b, False)) for a in allv for b in allv)
        flag = '⚠' if worst > LIMIT else 'ok'
        bad += flag != 'ok'
        lines.append(f'{flag:2} 變體兩兩  {name:24} 最差 {worst:.2f}（{len(allv)} 款 × {len(allv)}）')
    lines.append(f'== 接縫明顯：{bad} 項（門檻 {LIMIT}）')
    return lines


def tile_grid(ims, cols, rows, rng=None):
    ims = ims if isinstance(ims, list) else [ims]
    w = ims[0].width
    out = Image.new('RGBA', (cols * w, rows * w), (60, 60, 70, 255))
    rng = rng or random.Random(5)
    for y in range(rows):
        for x in range(cols):
            out.alpha_composite(rng.choice(ims), (x * w, y * w))
    return out


def neighbour_sheet(tex16, conn, var, cont_lines):
    soil_side = Image.open(OUT / 'rainbow_grass_side_overlay.png').convert('RGBA')
    tint = (120, 200, 170)

    def grass_side(soil, k=0):
        o = soil.copy()
        ov = np.array(([soil_side] + var['rainbow_grass_side_overlay'])[k]).astype(float)
        ov[..., :3] *= np.array(tint) / 255
        o.alpha_composite(Image.fromarray(ov.astype(np.uint8), 'RGBA'))
        return o

    def tinted(im):
        a = np.array(im.convert('RGBA')).astype(float)
        a[..., :3] *= np.array(tint) / 255
        return Image.fromarray(a.astype(np.uint8), 'RGBA')

    def ctm_wall(name, cols, rows):
        return tile_grid(conn[name], max(1, cols // 4), max(1, rows // 4)).crop((0, 0, cols * 16, rows * 16))

    soils = [tex16['sr2_soil']] + var['sr2_soil']
    sands = [tex16['sr2_sand']] + var['sr2_sand']
    panels = []
    # 1. grass block wall: grass sides on top row, soil below; 2. grass top field
    p = Image.new('RGBA', (96, 64))
    rng = random.Random(1)
    for x in range(6):
        p.alpha_composite(grass_side(rng.choice(soils), rng.randrange(4)), (x * 16, 0))
        for y in range(1, 4):
            p.alpha_composite(rng.choice(soils), (x * 16, y * 16))
    panels.append(('草方塊側面＋土（隨機）', p))
    tops = [tex16['rainbow_grass_top']] + var['rainbow_grass_top']
    p = Image.new('RGBA', (96, 64))
    for x in range(6):
        k = rng.randrange(4)
        for y in range(2):
            p.alpha_composite(tinted(tops[rng.randrange(4)] if y == 0 else tops[k]), (x * 16, y * 16))
        p.alpha_composite(grass_side(rng.choice(soils), k), (x * 16, 32))
        p.alpha_composite(rng.choice(soils), (x * 16, 48))
    panels.append(('草頂（上兩排）接側面草皮（南面展開）', p))
    panels.append(('草頂（隨機、已染色）', tile_grid([tinted(t) for t in [tex16['rainbow_grass_top']] + var['rainbow_grass_top']], 6, 4)))
    # 3. sand beach meeting sandstone
    p = Image.new('RGBA', (96, 64))
    for x in range(6):
        for y in range(4):
            if x < 3:
                p.alpha_composite(rng.choice(sands), (x * 16, y * 16))
            else:
                p.alpha_composite(rng.choice([tex16['sr2_sandstone']] + var['sr2_sandstone']), (x * 16, y * 16))
    panels.append(('沙｜砂岩側面', p))
    # 4. rock wall 8x4 + grass on top
    p = Image.new('RGBA', (128, 80))
    p.alpha_composite(ctm_wall('sr2_soft_rock', 8, 4), (0, 16))
    for x in range(8):
        p.alpha_composite(grass_side(rng.choice(soils)), (x * 16, 0))
    panels.append(('軟岩牆（4×4 連接）＋上方草方塊', p))
    p = Image.new('RGBA', (128, 64))
    p.alpha_composite(ctm_wall('sr2_soft_rock_light', 8, 4), (0, 0))
    panels.append(('淺色軟岩（連接）', p))
    panels.append(('暗色岩（連接）', ctm_wall('sr2_soft_rock_dark', 8, 4)))
    p = Image.new('RGBA', (96, 64))
    p.alpha_composite(ctm_wall('rf_coral_rock', 2, 4), (0, 0))
    p.alpha_composite(ctm_wall('rf_coral_rock_light', 2, 4), (32, 0))
    for x in range(2):
        for y in range(4):
            p.alpha_composite(rng.choice(sands), (64 + x * 16, y * 16))
    panels.append(('珊瑚柱｜淺珊瑚｜沙', p))
    # logs: side stacked 4 high next to the top
    logs = Image.new('RGBA', (128, 64), (60, 60, 70, 255))
    for i, n in enumerate(('rf_cypress_log', 'rf_bonsai_log', 'cuberry_log', 'pogofruit_log')):
        for y in range(4):
            logs.alpha_composite(tex16[n], (i * 32, y * 16))
        logs.alpha_composite(tex16[n + '_top'], (i * 32 + 16, 0))
    panels.append(('樹幹側面疊 4 格＋頂面', logs))
    sc = 3
    W = 2 * (128 * sc + 20)
    hgt = sum(max(panels[i][1].height, panels[i + 1][1].height if i + 1 < len(panels) else 0) * sc + 30 for i in range(0, len(panels), 2))
    sheet = Image.new('RGB', (W, hgt + 18 * len(cont_lines) + 20), (26, 26, 32))
    d = ImageDraw.Draw(sheet)
    d.font = FONT
    y = 0
    for i in range(0, len(panels), 2):
        row = panels[i:i + 2]
        for j, (title, im) in enumerate(row):
            x = j * (128 * sc + 20)
            d.text((x + 4, y + 4), title, fill=(255, 230, 120))
            sheet.paste(im.resize((im.width * sc, im.height * sc), Image.NEAREST), (x, y + 22))
        y += max(im.height for _, im in row) * sc + 30
    for k, ln in enumerate(cont_lines):
        d.text((6, y + 6 + 18 * k), ln, fill=(255, 140, 120) if ln.startswith('⚠') else (210, 210, 210))
    CONT.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(CONT)


def preview(conn, var):
    sc = 3
    rows = list(conn.items())
    sheet = Image.new('RGB', (len(rows) * (128 * 2 + 12), 128 * 2 + 28 + 16 * 4 * sc + 40), (26, 26, 32))
    d = ImageDraw.Draw(sheet)
    d.font = FONT
    for i, (n, im) in enumerate(rows):
        x = i * (128 * 2 + 12)
        d.text((x + 4, 4), f'{n}_ctm 64×64 ×2 平鋪', fill=(255, 230, 120))
        sheet.paste(tile_grid(im, 2, 2).resize((256, 256), Image.NEAREST), (x, 22))
    y = 22 + 256 + 12
    for i, (n, ims) in enumerate(var.items()):
        x = i * 260
        d.text((x + 4, y), f'{n} 4 款', fill=(255, 230, 120))
        strip = Image.new('RGBA', (64, 16))
        for k, im in enumerate([Image.open(OUT / f'{n}.png').convert('RGBA')] + ims):
            strip.alpha_composite(im, (k * 16, 0))
        sheet.paste(strip.resize((64 * 4, 16 * 4), Image.NEAREST), (x, y + 18))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)


def save(path: Path, im: Image.Image | None = None, data: dict | None = None):
    if DRY:
        return
    if path.exists():
        dst = BACKUP / path.relative_to('src/main/resources/assets/mcslime')
        if not dst.exists():
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(path, dst)
    path.parent.mkdir(parents=True, exist_ok=True)
    if im is not None:
        im.save(path)
    else:
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    names16 = ['rainbow_grass_side_overlay', 'sr2_soil', 'sr2_sand', 'sr2_sandstone', 'sr2_sandstone_top', 'sr2_sandstone_bottom', 'rainbow_grass_top',
               'sr2_soft_rock', 'sr2_soft_rock_light', 'sr2_soft_rock_dark', 'rf_coral_rock', 'rf_coral_rock_light',
               'rf_cypress_log', 'rf_cypress_log_top', 'rf_bonsai_log', 'rf_bonsai_log_top', 'cuberry_log', 'cuberry_log_top',
               'pogofruit_log', 'pogofruit_log_top']
    tex16 = {n: Image.open(OUT / f'{n}.png').convert('RGBA') for n in names16}
    conn = connected()
    var = variants(tex16)
    cont = continuity(tex16, conn, var)
    print('\n'.join(cont))
    neighbour_sheet(tex16, conn, var, cont)
    preview(conn, var)
    for n, im in conn.items():
        save(OUT / f'{n}_ctm.png', im)
    for n, ims in var.items():
        for k, im in enumerate(ims, 1):
            save(OUT / f'{n}_v{k}.png', im)
    for path, data in model_files(conn, var).items():
        save(path, data=data)
    print('preview:', PREVIEW, CONT, '(dry run)' if DRY else '')


if __name__ == '__main__':
    main()
