"""Gordo 陷阱 ×3 重做：外觀加寬、凸出到鄰格，貼圖用工法 H（2026-12-09）。

2026-12-25 起這些模型和貼圖改由 docs/art_spec_v7/facilities/build_small_gadgets.py 產生。這支留著當紀錄，不要再執行，會蓋掉新的模型。

使用者：
- 「礦物節點、間歇泉、Gordo 陷阱的外觀可以凸出到旁邊的格子」（碰撞仍是 1 格，GordoSnareBlock.SHAPE 不動）。
- 「你的材質請用新工具 tools/ssbrush_baker.py」；著色照 docs/art_spec_v7/audit/vanilla_3d_painting.md（vanilla_paint）。

SR2 依據（sr2_resource/Assets/PrefabHierarchyObject/gadgetGordoSnare{Novice,Advanced,Master}.glb 的 model_snare，
以及 UI/Textures/iconGadget/iconGadgetGordoSnare*.png）：
- 本體寬 2.1／2.4／2.5 m、高 0.45 m（size_table 寫的 1.16 m 含了 model_light 光暈，不是實體）。
  → 外觀寬 28／30／32 px，四角斜紋柱 6／7 px 見方、高 5 px（遊戲裡太大會蓋過圓座；SR2 的柱子也比圓座矮小）。
- 中間米色圓座，深藍環＋萊姆綠內環與餌盤；四條褐色斜臂連到四角的警示斜紋柱。
- 斜紋柱的顏色分等級：新手綠、進階藍、大師粉紅；進階多 4 個齒和 2 條灰藍管線，大師 4 條管線。
- 餌（#bait）照舊用 gordo_snare_bait，不打包。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/build_gordo_snares.py [--dry-run]
預覽：build/previews/gordo_snares/。
"""
from __future__ import annotations

import copy
import json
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
PREVIEW = ROOT / 'build/previews/gordo_snares'
BACKUP = ROOT / '.texture_backups/2026-12-10_snares_sr2'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

# 等級 → (外觀半寬, 柱寬, 斜紋色, 齒, 管線轉角數)
TIERS = {
    'novice': (14, 6, '#2bbf4c', False, 0),
    'advanced': (15, 7, '#1ea3d8', True, 2),
    'master': (16, 7, '#e8489a', True, 4),
}

MATS = {
    'shell': vp.Mat('#e2d29b', 0.08),
    'tan': vp.Mat('#bf955a', 0.09),
    'navy': vp.Mat('#2f3552', 0.08, ground=False),
    'lime': vp.Mat('#8ad43f', 0.08, rim=False, ground=False, up=0.25, down=0.0),
    'hzd': vp.Mat('#2b3048', 0.07, rim=False, up=0.1, down=0.0),
    'cable': vp.Mat('#5a6482', 0.08, rim=False, ground=False),
}

DISPLAY_WIDE = {
    'gui': {'rotation': [30, 225, 0], 'translation': [0, 1, 0], 'scale': [0.36, 0.36, 0.36]},
    'ground': {'translation': [0, 3, 0], 'scale': [0.18, 0.18, 0.18]},
    'fixed': {'translation': [0, 0, 0], 'scale': [0.42, 0.42, 0.42]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.25, 0.25, 0.25]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 1, 0], 'scale': [0.28, 0.28, 0.28]},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 1, 0], 'scale': [0.28, 0.28, 0.28]},
}


def rot90(box, k):
    """把 (x1,y1,z1,x2,y2,z2) 繞方塊中心 (8,8) 轉 k×90°（俯視順時針）。"""
    x1, y1, z1, x2, y2, z2 = box
    for _ in range(k % 4):
        x1, z1, x2, z2 = 16 - z2, x1, 16 - z1, x2
    return (min(x1, x2), y1, min(z1, z2), max(x1, x2), y2, max(z1, z2))


def geometry(tier):
    hw, s, _, teeth, cables = TIERS[tier]
    el = []   # (box, key, rotation)
    # 米色圓座（三塊不重疊，近似圓形）
    el += [((3, 0, 1, 13, 3, 15), 'shell', None), ((1, 0, 3, 3, 3, 13), 'shell', None), ((13, 0, 3, 15, 3, 13), 'shell', None)]
    # 深藍盤做成八角（SR2 圖示是圓的；2026-12-10 G3）：中間一塊加左右兩條，切掉四角
    el += [((4, 3, 3, 12, 4, 13), 'navy', None), ((3, 3, 4, 4, 4, 12), 'navy', None), ((12, 3, 4, 13, 4, 12), 'navy', None),
           ((6, 4, 6, 10, 5, 10), 'lime', None)]
    # 四條斜臂：圓座外到柱子（繞中心轉 45°）
    r45 = {'angle': 45, 'axis': 'y', 'origin': [8, 1.5, 8]}
    for k in range(4):
        el.append((rot90((7, 0.5, 15, 9, 2.5, 20), k), 'tan', r45))
    # 四角斜紋柱（SR2 是往外升高的楔形，16 texel 下做成一整塊比較乾淨，像圖示裡的方塊）
    for k in range(4):
        el.append((rot90((8 - hw, 0, 8 - hw, 8 - hw + s, 5, 8 - hw + s), k), 'hz', None))
    if teeth:
        for k in range(4):
            el.append((rot90((6, 0, -1, 10, 2, 1), k), 'tan', None))
    for k in (range(0, 4, 4 // cables) if cables else []):
        el.append((rot90((7, 0, 8 - hw, 9, 2, -1), k), 'cable', None))          # 從齒往外
        el.append((rot90((8 - hw + s, 0, 8 - hw, 7, 2, 8 - hw + 2), k), 'cable', None))   # 轉向柱子
    return el


def white(els, baited):
    elements = []
    for box, key, rot in els:
        d = {'from': list(box[:3]), 'to': list(box[3:]), 'faces': {f: {'texture': '#' + key} for f in sb.FACES}}
        if rot:
            d['rotation'] = rot
        elements.append(d)
    if baited:
        elements.append({'from': [6, 5, 6], 'to': [10, 8, 10],
                         'faces': {f: {'texture': '#bait'} for f in sb.FACES if f != 'down'}})
    return {'parent': 'minecraft:block/block', 'elements': elements}


def bake(tier, seed):
    hw, s, hz, teeth, cables = TIERS[tier]
    els = geometry(tier)
    model = white(els, baited=False)         # 餌不參與剔除（不然沒餌時餌盤頂面會被剔掉）
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keys = np.array([els[r.cube.idx][1] for r in cv.rects], dtype=object)
    keymap = np.where(cv.face_id >= 0, keys[np.maximum(cv.face_id, 0)], '')
    # 斜紋：3 px 寬，沿 x+y+z 方向（俯視是斜線，側面也是斜線，跨面接得上）
    p = np.floor(cv.pos + 1e-4)
    stripe = (np.floor((p[..., 0] + p[..., 1] + p[..., 2]) / 3) % 2) == 1
    keymap = np.where((keymap == 'hz') & stripe, 'hzd', keymap)
    # 深藍盤頂面：外圈深藍、一圈萊姆綠細環（切掉四角，看起來是圓的）、再深藍，中間是凸起的餌盤
    ax, az = np.abs(p[..., 0] + 0.5 - 8), np.abs(p[..., 2] + 0.5 - 8)
    up = cv.nrm[..., 1] > 0.5
    rr = np.sqrt(ax * ax + az * az)
    ring = (rr >= 3.0) & (rr < 4.0)                     # 圓環（以 texel 中心到盤心的距離），不是方框
    keymap = np.where((keymap == 'navy') & up & ring, 'lime', keymap)
    mats = {**MATS, 'hz': vp.Mat(hz, 0.09, rim=False, up=0.12, down=0.08)}
    vp.paint(cv, keymap, seed, mats=mats)
    vp.finish(cv, keymap, seed, mats=mats)
    out = sb.write_uvs_back_to_model(model, rects, W, H, B + f'gordo_snare_{tier}', removed)
    out['textures']['bait'] = B + 'gordo_snare_bait'
    out['textures']['particle'] = B + f'gordo_snare_{tier}'
    out['display'] = DISPLAY_WIDE
    plain = copy.deepcopy(out)
    plain['textures'].pop('bait')
    out['elements'].append(white([], baited=True)['elements'][-1])
    sb.render_preview(cv, PREVIEW / f'{tier}.png', f'gordo_snare_{tier} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(8, 4, 8), span=40, px_per_unit=6)
    return plain, out, cv.to_image()


def write(path: Path, data):
    if DRY:
        print('（試跑）', path)
        return
    if path.exists():
        dst = BACKUP / path.relative_to(RES)
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)
    path.parent.mkdir(parents=True, exist_ok=True)
    if hasattr(data, 'save'):
        data.save(path)
    else:
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print('寫入', path)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    PREVIEW.mkdir(parents=True, exist_ok=True)
    for i, tier in enumerate(TIERS):
        plain, baited, img = bake(tier, 71 + 9 * i)
        write(RES / f'models/block/{tier}_gordo_snare.json', plain)
        write(RES / f'models/block/{tier}_gordo_snare_baited.json', baited)
        write(RES / f'textures/block/gordo_snare_{tier}.png', img)


if __name__ == '__main__':
    main()
