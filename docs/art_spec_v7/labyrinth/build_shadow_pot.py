"""Shadow 陶罐（shadow_pot）：工法 H 新做（2026-12-11，迷宮 L2）。

GREY_LABYRINTH_SPEC 4.7／5.3：迷宮暗角落的灰紫色陶罐，打破後跑出 5~8 隻 Shadow 史萊姆。

材質設定卡（Material Brief）
1. 這是什麼：迷宮各區暗角落的易碎陶罐（SR2 wiki 的 Shadow 頁：Shadow 史萊姆從罐子裡跑出來）。放在走廊盡頭、
   光線 ≤ 7 的角落，所以要在暗處還看得出輪廓：罐身中低明度、罐口內部最暗、肩部和口緣稍亮。
2. 物理與視覺特性：燒過的陶土外面一層啞光、帶灰的紫灰釉（SR2 迷宮的灰紫石色調），窄明度跨度、無金屬高光；
   釉面有樂燒（raku）式的細碎裂紋（冰裂紋，煙燻進裂縫變深）；腰間一條深色釉帶；四面各畫一對淡紫白的
   「眼睛」（Shadow 史萊姆的白眼），暗示裡面有東西在看；邊角幾處崩釉露出暖灰陶胎。
3. 現實參照：日本樂燒（Raku）陶罐的煙燻冰裂紋；古希臘雙耳甕／pithos 的肩部與腰帶分段。
4. 原版基準：entity/decorated_pot/decorated_pot_base.png ＋ decorated_pot_side.png —— 借它的骨架（罐身 14×16×14、
   收口 6×1×6、口緣 8×3×8、總高超過 1 格）與窄色階（8 色、ΔLum≈0.24、像素簇 2~4 px）。改造：
   罐身加肩部收窄與圈足，比例更像甕；顏色改灰紫釉；平塗陶土改成冰裂紋＋腰帶＋眼睛紋樣，不是只換色。

工法 H：tools/ssbrush_baker.py 剔除被蓋住的面、每面獨立 UV（零重疊、1 px 間距、16 texel／格），世界座標著色
（冰裂紋是 3D Worley，跨轉角接得上），色階照 vanilla_paint（每種材質一條色相偏移色階、±1 階 2 px 像素簇）。

輸出：models/block/shadow_pot.json、textures/block/shadow_pot.png。預覽：build/previews/shadow_pot_h/。
用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth/build_shadow_pot.py [--dry-run]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/story'))
import ssbrush_baker as sb  # noqa: E402
import vanilla_paint as vp  # noqa: E402
from build_map_node import worley_gap, _hash3  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/shadow_pot_h'
DRY = '--dry-run' in sys.argv

MATS = {
    'glaze': vp.Mat('#6d6580', 0.07, rim=False, up=0.14, down=0.14),                 # 灰紫啞光釉
    'band': vp.Mat('#4a4159', 0.07, rim=False, up=0.15, down=0.15, ground=False),      # 腰間深色釉帶
    'crack': vp.Mat('#3a3346', 0.05, rim=False, up=0.0, down=0.2, ground=False),       # 煙燻冰裂紋
    'eye': vp.Mat('#bfb2dc', 0.06, rim=False, up=0.0, down=0.0, ground=False),         # 淡紫白「眼睛」
    'clay': vp.Mat('#8b7a72', 0.07, rim=False, up=0.2, down=0.2, ground=False),        # 崩釉露出的陶胎
    'inside': vp.Mat('#2a2433', 0.05, rim=False, up=0.0, down=0.1, ground=False),      # 罐口裡面
}

# (from+to, material): vanilla decorated pot proportions, plus a foot ring and a narrower shoulder
ELEMENTS = [
    ((3, 0, 3, 13, 1, 13), 'glaze'),     # 0 foot ring
    ((1, 1, 1, 15, 13, 15), 'glaze'),    # 1 belly
    ((2, 13, 2, 14, 15, 14), 'glaze'),   # 2 shoulder
    ((5, 15, 5, 11, 16, 11), 'glaze'),   # 3 neck
    ((4, 16, 4, 12, 18, 12), 'glaze'),   # 4 lip
]


def white() -> dict:
    return {'parent': 'minecraft:block/block', 'ambientocclusion': True,
            'elements': [{'from': list(b[:3]), 'to': list(b[3:]),
                          'faces': {f: {'texture': '#' + k} for f in sb.FACES}} for b, k in ELEMENTS]}


def design(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, seed: int):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    glaze = cv.mask & (keymap == 'glaze')
    side = np.abs(n[..., 1]) < 0.5
    belly = glaze & (cv.owner == 1) & side
    steps = np.zeros(keymap.shape, np.int32)
    # raku crackle: thin smoky lines along 3D Worley borders, finer than stone joints
    gap = worley_gap(p, np.array([5.0, 4.2, 5.0]), seed)
    keymap[glaze & side & (gap < 0.16)] = 'crack'
    steps[glaze & side & (gap >= 0.16) & (gap < 0.32)] -= 1        # glaze dips into each crack
    # the dark waist band (two rows) and a lighter ridge above it
    keymap[belly & (y >= 3) & (y < 5)] = 'band'
    steps[belly & (y >= 5) & (y < 6)] += 1
    keymap[cv.mask & (cv.owner == 2) & side & (y < 14)] = 'band'   # shoulder's lower course is banded too
    # a pair of pale "eyes" on each of the four sides: 2x3 px ovals, 2 px apart, centred on the face
    row, col, fh, fw = cv.face_rc()
    eyes = belly & (y >= 7) & (y < 10)
    c0 = (fw // 2) - 3
    in_eye = ((col == c0) | (col == c0 + 1) | (col == c0 + 4) | (col == c0 + 5))
    keymap[eyes & in_eye] = 'eye'
    eye_steps = np.where(y >= 9, 1, 0)                              # top row of each eye catches a little light
    # the shoulder and the lip's outer face are a step brighter (the glaze pools thinner on the curve)
    steps[glaze & (cv.owner == 2) & ~side] += 1
    steps[glaze & (cv.owner == 4) & side] += 1
    # chipped glaze: a few warm clay notches along element edges
    edge = (row == 0) | (row == fh - 1) | (col == 0) | (col == fw - 1)
    chip = cv.mask & side & edge & np.isin(cv.owner, [1, 4]) & (_hash3(np.floor(p).astype(np.int64), seed + 5) < 0.06)
    keymap[chip & (keymap != 'eye')] = 'clay'
    # the opening: dark inside the lip
    top = cv.mask & (n[..., 1] > 0.5) & (np.abs(y - 18) < 1e-3)
    keymap[top & (np.abs(x - 8) < 2.6) & (np.abs(z - 8) < 2.6)] = 'inside'
    return keymap, {'glaze': steps, 'eye': eye_steps}


def bake(seed: int = 727):
    model = white()
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda r: ELEMENTS[r.cube.idx][1])
    keymap, extra = design(cv, keymap, seed)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=extra)
    vp.finish(cv, keymap, seed, mats=MATS)
    out = sb.write_uvs_back_to_model(model, rects, W, H, 'mcslime:block/shadow_pot', removed)
    out['textures'] = {'0': 'mcslime:block/shadow_pot', 'particle': 'mcslime:block/shadow_pot'}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#0'
    sb.render_preview(cv, PREVIEW / 'shadow_pot.png',
                      f'shadow_pot {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(8, 9, 8), span=22, px_per_unit=12)
    return out, cv.to_image()


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    model, img = bake()
    if DRY:
        print('dry run')
        return
    (RES / 'models/block').mkdir(parents=True, exist_ok=True)
    (RES / 'models/block/shadow_pot.json').write_text(json.dumps(model, indent=2) + '\n', encoding='utf-8')
    img.save(RES / 'textures/block/shadow_pot.png')
    print('wrote shadow_pot model + texture', img.size)


if __name__ == '__main__':
    main()
