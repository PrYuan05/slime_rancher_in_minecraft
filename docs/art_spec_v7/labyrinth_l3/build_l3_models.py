#!/usr/bin/env python3
"""灰色迷宮 L3 的 3D 模型（工法 H：零重疊 UV＋世界座標著色），2026-12-12。

2026-12-25 起，展示櫃 terrarium_display 改由 docs/art_spec_v7/labyrinth/build_ornaments.py 產生；再跑這支會蓋回舊的樣子。

規格 4.7：labyrinth_pipe（直管、彎管、環形接頭，2×2 截面）、terrarium_display（展示櫃）。
平面貼圖（磚、植物、珊瑚、玻璃、大蓮葉）在 paint_l3_textures.py。

材質設定卡（Material Brief）
- labyrinth_pipe／_ring／_bend：水道與熔岩深處的大管線（9:16 的銅管環）。
  1 古文明的輸水管，直徑 2 格，四個方塊拼成一個圓截面（每個方塊是四分之一圓）。
  2 管身是上過漆的深靛灰金屬（半啞光，圓柱明暗 5 階），每隔一段一圈突出的銅環（高反光、亮邊），環上有銅鉚釘；
    管口是黑的（中空）。彎管是圓角的接頭箱（2×2×2，每個方塊是八分之一），中間繞一圈銅帶，也可以當 T 形、十字接頭。
  3 維多利亞時代的鑄鐵水管＋銅法蘭（倫敦的下水道 Crossness 泵站）。
  4 原版：block/copper_block（環的亮邊）、block/iron_block（金屬的窄明度面）。
  用色規則（2026-12-11）：管身用副色（暗紫灰），環、鉚釘、櫃柱用主色（淺紫灰），不用銅的紅褐（材質鍵仍叫 copper）。
- terrarium_display：溫室的展示櫃（11:14）。1 一格大的玻璃櫃，裡面種一株夢境草。
  2 深色石座（啞光），一圈銅邊；四根銅柱、銅頂框；玻璃半透明。3 維多利亞的華德箱（Wardian case）。
  4 原版：block/glass（玻璃）、block/copper_block（框）。

幾何（全部 16 texel／格，ppm=1，整數像素）：
- 直管（標準方向：沿 z，圓心在方塊的 (x=16, y=16) 邊上）：半徑 13.5 的四分之一圓，1 px 一列堆成。
  靠圓心的兩個面（x=16、y=16）在 2×2 裡被另外三塊擋住，不畫。
- 環形接頭：直管＋z 5–11 一圈半徑 16 的銅環（填滿方塊邊），環的兩面各一顆 2×2 的鉚釘。
- 彎管（接頭箱）：中心在方塊的 (16,16,16) 角，半邊長 16、圓角半徑 6 的圓角方塊，體素化後合併成長方體。
blockstate 的旋轉由 java 端的 CORNER／OCTANT 意義算出，見 l3_blockstates.py。

輸出：models/block/labyrinth_pipe{,_ring,_bend}.json、terrarium_display.json 與同名貼圖。
預覽：build/previews/labyrinth_l3/。用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_l3/build_l3_models.py [--dry-run]
"""
from __future__ import annotations

import json
import math
import shutil
import sys
from pathlib import Path

import numpy as np

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import ssbrush_baker as sb  # noqa: E402
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/labyrinth_l3'
BACKUP = ROOT / '.texture_backups/2026-12-12_labyrinth_l3'
DRY = '--dry-run' in sys.argv

MATS = {
    'pipe': vp.Mat('#615c78', 0.075, rim=False, up=0.12, down=0.12, ground=False, n=7),
    'pipe_in': vp.Mat('#2a2738', 0.05, rim=False, up=0.0, down=0.0, ground=False),
    'joint': vp.Mat('#575270', 0.075, rim=False, up=0.12, down=0.12, ground=False, n=7),
    'copper': vp.Mat('#9d96b0', 0.08, rim=False, up=0.1, down=0.1, ground=False, n=7),
    'bolt': vp.Mat('#6a6480', 0.07, rim=False, up=0.0, down=0.0, ground=False),
    'plinth': vp.Mat('#4c485c', 0.065, rim=False, up=0.2, down=0.2),
    'soil': vp.Mat('#5e5068', 0.06, rim=False, up=0.25, down=0.25, ground=False),
}
R_PIPE = 13.5
R_RING = 16.0
RING_Z = (5, 11)
JOINT_RR = 6.0


# ---------------------------------------------------------------- 幾何

def quarter_rows(r: float, z0: float, z1: float, key: str):
    """沿 z 的四分之一圓（圓心在 x=16, y=16），1 px 一列，同寬的列合併。回傳 (box, key, faces)。"""
    rows = []
    for j in range(int(math.ceil(r))):
        w = math.floor(math.sqrt(max(0.0, r * r - (j + 0.5) ** 2)) + 0.5)
        if w > 0:
            rows.append((j, w))
    out = []
    i = 0
    while i < len(rows):
        j0, w = rows[i]
        k = i
        while k + 1 < len(rows) and rows[k + 1][1] == w:
            k += 1
        j1 = rows[k][0] + 1
        box = (16 - w, 16 - j1, z0, 16, 16 - j0, z1)
        faces = ['west', 'down', 'north', 'south']
        if j0 > 0:
            faces.append('up')      # the part the row above doesn't cover is a visible tread
        out.append((box, key, faces))
        i = k + 1
    return out


def pipe_elements(ring: bool):
    if not ring:
        return quarter_rows(R_PIPE, 0, 16, 'pipe')
    els = quarter_rows(R_PIPE, 0, RING_Z[0], 'pipe') + quarter_rows(R_PIPE, RING_Z[1], 16, 'pipe')
    els += quarter_rows(R_RING, RING_Z[0], RING_Z[1], 'ring')
    # one rivet on each face of the ring, at 45° round the circle
    rb = 16 - 14.5 / math.sqrt(2)
    lo, hi = math.floor(rb - 1), math.floor(rb - 1) + 2
    els.append(((lo, lo, RING_Z[0] - 1, hi, hi, RING_Z[0]), 'bolt', ['west', 'down', 'north', 'east', 'up']))
    els.append(((lo, lo, RING_Z[1], hi, hi, RING_Z[1] + 1), 'bolt', ['west', 'down', 'south', 'east', 'up']))
    return els


def joint_voxels(rr=JOINT_RR):
    c = np.arange(16) + 0.5
    X, Y, Z = np.meshgrid(c, c, c, indexing='ij')
    q = np.stack([np.maximum((16 - X) - (16 - rr), 0), np.maximum((16 - Y) - (16 - rr), 0),
                  np.maximum((16 - Z) - (16 - rr), 0)], -1)
    return np.linalg.norm(q, axis=-1) <= rr + 0.05


def greedy_boxes(vox):
    vis = np.zeros_like(vox)
    out = []
    S = vox.shape[0]
    for z in range(S):
        for y in range(S):
            for x in range(S):
                if not vox[x, y, z] or vis[x, y, z]:
                    continue
                x1 = x
                while x1 + 1 < S and vox[x1 + 1, y, z] and not vis[x1 + 1, y, z]:
                    x1 += 1
                y1 = y
                while y1 + 1 < S and np.all(vox[x:x1 + 1, y1 + 1, z]) and not np.any(vis[x:x1 + 1, y1 + 1, z]):
                    y1 += 1
                z1 = z
                while z1 + 1 < S and np.all(vox[x:x1 + 1, y:y1 + 1, z1 + 1]) and not np.any(vis[x:x1 + 1, y:y1 + 1, z1 + 1]):
                    z1 += 1
                vis[x:x1 + 1, y:y1 + 1, z:z1 + 1] = True
                out.append((x, y, z, x1 + 1, y1 + 1, z1 + 1))
    return out


def joint_elements():
    vox = joint_voxels()
    els = []
    for b in greedy_boxes(vox):
        x0, y0, z0, x1, y1, z1 = b
        faces = []
        # keep a face only where some voxel just outside it is empty (and it isn't on the 2×2×2's inner planes)
        if x0 > 0 and not vox[x0 - 1, y0:y1, z0:z1].all() or x0 == 0:
            faces.append('west')
        if x1 < 16 and not vox[x1, y0:y1, z0:z1].all():
            faces.append('east')
        if y0 > 0 and not vox[x0:x1, y0 - 1, z0:z1].all() or y0 == 0:
            faces.append('down')
        if y1 < 16 and not vox[x0:x1, y1, z0:z1].all():
            faces.append('up')
        if z0 > 0 and not vox[x0:x1, y0:y1, z0 - 1].all() or z0 == 0:
            faces.append('north')
        if z1 < 16 and not vox[x0:x1, y0:y1, z1].all():
            faces.append('south')
        if faces:
            els.append((b, 'joint', faces))
    return els


def display_elements():
    c = 'copper'
    els = [((0, 0, 0, 16, 3, 16), 'plinth', ['north', 'south', 'east', 'west', 'up', 'down'])]
    for x0, z0 in ((1, 1), (13, 1), (1, 13), (13, 13)):
        els.append(((x0, 3, z0, x0 + 2, 14, z0 + 2), c, ['north', 'south', 'east', 'west']))
    els += [((1, 14, 1, 15, 16, 3), c, ['north', 'south', 'east', 'west', 'up', 'down']),
            ((1, 14, 13, 15, 16, 15), c, ['north', 'south', 'east', 'west', 'up', 'down']),
            ((1, 14, 3, 3, 16, 13), c, ['east', 'west', 'up', 'down']),
            ((13, 14, 3, 15, 16, 13), c, ['east', 'west', 'up', 'down'])]
    return els


# glass panes and the plant: drawn with their own sprites, not packed (uv 1:1 given here)
DISPLAY_EXTRA = [
    {'from': [3, 3, 2], 'to': [13, 14, 2], 'faces': {f: {'uv': [3, 2, 13, 13], 'texture': '#glass'} for f in ('north', 'south')}},
    {'from': [3, 3, 14], 'to': [13, 14, 14], 'faces': {f: {'uv': [3, 2, 13, 13], 'texture': '#glass'} for f in ('north', 'south')}},
    {'from': [2, 3, 3], 'to': [2, 14, 13], 'faces': {f: {'uv': [3, 2, 13, 13], 'texture': '#glass'} for f in ('east', 'west')}},
    {'from': [14, 3, 3], 'to': [14, 14, 13], 'faces': {f: {'uv': [3, 2, 13, 13], 'texture': '#glass'} for f in ('east', 'west')}},
    {'from': [3, 15, 3], 'to': [13, 15, 13], 'faces': {f: {'uv': [3, 3, 13, 13], 'texture': '#glass'} for f in ('up', 'down')}},
    {'from': [3, 3, 8], 'to': [13, 12, 8], 'shade': False,
     'rotation': {'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]},
     'faces': {f: {'uv': [3, 7, 13, 16], 'texture': '#plant'} for f in ('north', 'south')}},
    {'from': [8, 3, 3], 'to': [8, 12, 13], 'shade': False,
     'rotation': {'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]},
     'faces': {f: {'uv': [3, 7, 13, 16], 'texture': '#plant'} for f in ('east', 'west')}},
]


def white(els, extra=()) -> dict:
    out = []
    for b, k, faces in els:
        out.append({'from': [round(v, 4) for v in b[:3]], 'to': [round(v, 4) for v in b[3:]],
                    'faces': {f: {'texture': '#' + k} for f in faces}})
    out += [json.loads(json.dumps(e)) for e in extra]
    return {'parent': 'minecraft:block/block', 'elements': out}


# ---------------------------------------------------------------- 著色

def _hash3(q, s):
    v = (q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791) ^ (s * 2654435761)
    return ((v >> 3) & 0xFFFF) / 65535.0


def design_pipe(cv, keymap, ring: bool):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    steps = np.zeros(keymap.shape, np.int32)
    r = np.hypot(x - 16, y - 16)
    endf = np.abs(n[..., 2]) > 0.5
    cyl = np.stack([x - 16, y - 16, np.zeros_like(x)], -1)
    body = cv.mask & (keymap == 'pipe')
    keymap[body & endf & (r < R_PIPE - 2.4)] = 'pipe_in'           # the open end shows the dark inside
    steps[body & endf & (r >= R_PIPE - 2.4)] += 1
    side = body & ~endf
    steps[side] += vp.form_steps(cv, cyl, levels=2, face_weight=0.25)[side]
    # a faint seam every half block along the pipe (rolled plates)
    steps[side & (np.abs(z - 8) < 0.5) & (_hash3(np.floor(p).astype(np.int64), 3) < 0.7)] -= 1
    if ring:
        rg = cv.mask & (keymap == 'ring')
        keymap[rg] = 'copper'
        rside = rg & ~endf
        steps[rside] += vp.form_steps(cv, cyl, levels=2, face_weight=0.25)[rside]
        steps[rg & endf & (r > R_RING - 1.2)] += 1
        steps[rg & endf & (r < R_PIPE + 1.0)] -= 1
    extra = {k: steps for k in ('pipe', 'copper')}
    return keymap, extra


def design_joint(cv, keymap):
    p = cv.pos
    y = p[..., 1]
    steps = np.zeros(keymap.shape, np.int32)
    core = np.clip(p, JOINT_RR, 16)
    nrm = p - core
    m = cv.mask & (keymap == 'joint')
    steps[m] += vp.form_steps(cv, nrm, levels=2, face_weight=0.3)[m]
    band = m & (y > 12.5) & (np.abs(cv.nrm[..., 1]) < 0.5)
    keymap[band] = 'copper'
    steps[band & (y > 15.0)] += 1
    steps[band & (y < 13.5)] -= 1
    # rivets on the band, every 4 px round the box
    riv = band & (np.abs(y - 14.0) < 0.6) & ((np.floor(p[..., 0]) + np.floor(p[..., 2])) % 5 == 0)
    keymap[riv] = 'bolt'
    extra = {k: steps for k in ('joint', 'copper')}
    return keymap, extra


def design_display(cv, keymap):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    steps = np.zeros(keymap.shape, np.int32)
    pl = cv.mask & (keymap == 'plinth')
    up = n[..., 1] > 0.5
    inner = (x > 2.0) & (x < 14.0) & (z > 2.0) & (z < 14.0)
    keymap[pl & up & inner] = 'soil'
    keymap[pl & up & ~inner] = 'copper'
    side = pl & (np.abs(n[..., 1]) < 0.5)
    keymap[side & (y > 2.0)] = 'copper'                              # the copper lip round the plinth's top
    steps[side & (y < 1.0)] -= 1
    cu = cv.mask & (keymap == 'copper')
    steps[cu & up] += 1
    steps[cu & (n[..., 1] < -0.5)] -= 1
    post = cu & (y > 3.0) & (y < 14.0)
    steps[post & ((n[..., 0] < -0.5) | (n[..., 2] < -0.5))] += 1     # the posts' faces toward the light a step lighter
    extra = {k: steps for k in ('plinth', 'copper', 'soil')}
    return keymap, extra


# ---------------------------------------------------------------- 烘焙

def bake(name, els, design, seed, extra_els=(), skip=frozenset(), textures=None, preview_center=(8, 8, 8), span=22):
    model = white(els, extra_els)
    cubes = sb.parse_mc_model(model, skip_textures=set(skip))
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda rr: els[rr.cube.idx][1])
    keymap, extra = design(cv, keymap)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=extra)
    vp.finish(cv, keymap, seed, mats=MATS)
    out = sb.write_uvs_back_to_model(model, rects, W, H, 'mcslime:block/' + name, removed)
    out['textures'].update(textures or {})
    sb.render_preview(cv, PREVIEW / f'{name}.png', f'{name} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=preview_center, span=span, px_per_unit=10)
    print(name, 'elements', len(out['elements']), 'faces', len(rects), 'atlas', W, H, 'culled', len(removed))
    return out, cv.to_image()


def write(path: Path, data):
    if DRY:
        print('dry', path)
        return
    if path.exists():
        dst = BACKUP / path.name
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)
    path.parent.mkdir(parents=True, exist_ok=True)
    if hasattr(data, 'save'):
        data.save(path)
    else:
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print('wrote', path)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    jobs = [
        ('labyrinth_pipe', pipe_elements(False), lambda cv, k: design_pipe(cv, k, False), 711, {}),
        ('labyrinth_pipe_ring', pipe_elements(True), lambda cv, k: design_pipe(cv, k, True), 712, {}),
        ('labyrinth_pipe_bend', joint_elements(), design_joint, 713, {}),
    ]
    for name, els, design, seed, _ in jobs:
        model, img = bake(name, els, design, seed, preview_center=(10, 10, 8), span=20)
        write(RES / f'models/block/{name}.json', model)
        write(RES / f'textures/block/{name}.png', img)
    model, img = bake('terrarium_display', display_elements(), design_display, 714, extra_els=DISPLAY_EXTRA,
                      skip={'#glass', '#plant'},
                      textures={'glass': 'mcslime:block/terrarium_display_glass', 'plant': 'mcslime:block/dream_tuft'})
    model['render_type'] = 'minecraft:translucent'
    write(RES / 'models/block/terrarium_display.json', model)
    write(RES / 'textures/block/terrarium_display.png', img)


if __name__ == '__main__':
    main()
