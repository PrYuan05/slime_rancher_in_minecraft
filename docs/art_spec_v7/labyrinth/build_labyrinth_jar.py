"""迷宮陶罐（labyrinth_jar）：工法 H 新做（2027-01-03）。SR2 各區的 nodeCrate，也就是 containerLabyHub01 等五個，五個是同一個罐子。

材質設定卡（Material Brief）
1. 這是什麼：迷宮五個區到處都有的陶罐，打破會掉當區的東西，過一陣子又長回來。成群放在牆邊和平台角落，要遠遠就認得出來。
2. 物理與視覺特性：燒過的厚陶，外面一層半啞光的淺灰釉，肩部和蓋子上天藍色釉；灰釉上刻著一圈一圈的水波弧線，
   凹線比較暗。窄明度跨度，沒有金屬高光。藍釉沿著肩部往下流，邊緣呈波浪狀。
3. 現實參照：日本的呉須染付（灰白胎、藍釉）；青海波紋樣（同心弧線）。
4. 原版基準：entity/decorated_pot 的窄色階和像素簇。改造：罐身壓成寬扁、四角削掉 2 px，加圓蓋和圈足，
   灰白陶、藍釉、青海波弧線，和原版的紅陶罐一眼就分得開。

形狀量自 sr2_resource 的 container01_low.glb（寬 1、高 0.94；蓋寬 0.56；肩部在 0.74 高）。SR2 一個約 1.2 格寬，
70% 是 0.84 格，這裡做 14 px 寬、13 px 高。工法和 build_shadow_pot.py 相同。

輸出：models/block/labyrinth_jar.json（和浮在水上的 labyrinth_jar_afloat.json，低 3 px）、textures/block/labyrinth_jar.png。
用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth/build_labyrinth_jar.py [--dry-run]
"""
from __future__ import annotations

import copy
import json
import sys
from pathlib import Path

import numpy as np

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import ssbrush_baker as sb  # noqa: E402
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/labyrinth_jar_h'
NAME = 'mcslime:block/labyrinth_jar'

MATS = {
    'clay': vp.Mat('#a3a5af', 0.06, rim=False, up=0.07, down=0.05),                  # 淺灰釉
    'line': vp.Mat('#7b7c89', 0.05, rim=False, up=0.0, down=0.0, ground=False),      # 刻進去的水波弧線
    'blue': vp.Mat('#2f84b0', 0.07, rim=False, up=0.12, down=0.1),                    # 藍釉
    'rim': vp.Mat('#bcbdc6', 0.05, rim=False, up=0.0, down=0.12, ground=False),       # 蓋子下面露出來的白邊
}

# 削掉四角的一層：中間一塊、南北各一片，互不重疊
def layer(lo, hi, y0, y1, cut, mat):
    a, b = lo + cut, hi - cut
    return [((lo, y0, a, hi, y1, b), mat), ((a, y0, lo, b, y1, a), mat), ((a, y0, b, b, y1, hi), mat)]


ELEMENTS = [((4, 0, 4, 12, 1, 12), 'clay'), *layer(2, 14, 1, 2, 2, 'clay'), *layer(1, 15, 2, 8, 2, 'clay'), *layer(2, 14, 8, 10, 2, 'blue'),
            ((4, 10, 4, 12, 11, 12), 'rim'), *layer(4, 12, 11, 12, 1, 'blue'), ((5, 12, 5, 11, 13, 11), 'blue')]


def white() -> dict:
    return {'parent': 'minecraft:block/block', 'ambientocclusion': True,
            'elements': [{'from': list(b[:3]), 'to': list(b[3:]), 'faces': {f: {'texture': '#' + k} for f in sb.FACES}} for b, k in ELEMENTS]}


def design(cv, keymap):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    side = np.abs(n[..., 1]) < .5
    belly = cv.mask & side & (y > 2) & (y < 8)
    h = np.abs(np.where(np.abs(n[..., 2]) > .5, x, z) - 8)           # how far from the middle of its side
    r = np.hypot(h, y - 1)
    for ring in (2.9, 5.6):
        keymap[belly & (np.abs(r - ring) < .5)] = 'line'
    keymap[belly & (y > 7) & (h > 2)] = 'blue'                        # the blue glaze has run down in waves
    keymap[belly & (y > 6) & (h > 4) & (h < 7)] = 'blue'
    steps = np.zeros(keymap.shape, np.int32)
    steps[cv.mask & ~side & (keymap == 'blue') & (y > 12.5)] += 1     # the lid catches the light
    steps[cv.mask & side & (keymap == 'clay') & (y < 3)] -= 1         # the belly turns under
    return keymap, {'blue': np.maximum(steps, 0), 'clay': np.minimum(steps, 0)}


def bake(seed: int = 103):
    model = white()
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda r: ELEMENTS[r.cube.idx][1])
    keymap, extra = design(cv, keymap)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=extra)
    vp.finish(cv, keymap, seed, mats=MATS)
    out = sb.write_uvs_back_to_model(model, rects, W, H, NAME, removed)
    out['textures'] = {'0': NAME, 'particle': NAME}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#0'
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sb.render_preview(cv, PREVIEW / 'labyrinth_jar.png', f'labyrinth_jar {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(8, 6.5, 8), span=20, px_per_unit=12)
    return out, cv.to_image()


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    model, img = bake()
    if '--dry-run' in sys.argv:
        return
    low = copy.deepcopy(model)
    for e in low['elements']:
        e['from'][1] -= 3
        e['to'][1] -= 3
    for name, m in (('labyrinth_jar', model), ('labyrinth_jar_afloat', low)):
        (RES / f'models/block/{name}.json').write_text(json.dumps(m, indent=2) + '\n', encoding='utf-8')
    img.save(RES / 'textures/block/labyrinth_jar.png')
    print('wrote labyrinth_jar', img.size)


if __name__ == '__main__':
    main()
