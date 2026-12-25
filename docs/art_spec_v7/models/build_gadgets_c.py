"""水砲台、史萊姆誘餌重做（工法 H，2026-12-09）。

2026-12-25 起這些模型和貼圖改由 docs/art_spec_v7/facilities/build_small_gadgets.py 產生。這支留著當紀錄，不要再執行，會蓋掉新的模型。

來源：地形 session 的「C 類」清單（使用者：「你先做完C」）。舊模型是 McSlimeGadgetData 用半格座標
（1.5、2.5、0.6…）加共用色塊貼圖（sr2_part_*）拼的，貼圖密度和格線都對不上。

SR2 依據：sr2_resource/Assets/UI/Textures/iconGadget/
- iconGadgetHydroTurret.png：米色底座（前面一條深色槽）、灰色球形關節、藍色圓頭、
  正面灰色鏡框＋深色鏡片＋綠色弧線、頭側灰色耳蓋、另一側一管灰色水砲、頭頂白色反光。
- iconGadgetBait{Pogo,Carrot,Chicken}.png：米色圓底座、萊姆綠環、褐色土堆、灰色彈簧，上面插食物。
  使用者：「誘餌 三種可以都做嗎?」→ 同一個方塊用 food 狀態換外觀（SlimeBaitBlock.FOOD，跟著放進去的食物）：
  - fruit＝波果果（一圈米色虛線、橘色亮斑、果梗＋葉）；veggie＝斜插的胡蘿蔔（中線虛線、三片葉）；
  - meat＝母雞（白身、紅冠、橘嘴、肉垂）；none＝還沒放食物，彈簧上一個空托盤。

全部整數座標、16 texel／格、零重疊 UV（tools/ssbrush_baker.py）；著色照 vanilla_paint（曲面用 form_steps）。
輸出手做模型 `<id>_shell.json` 和貼圖 `<id>.png`（覆寫前備份；舊的 16×16 平面圖示沒有模型在用）。
McSlimeGadgetData 產生的 `<id>.json` 只剩 parent 指到 `<id>_shell`。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/build_gadgets_c.py [--dry-run]
預覽：build/previews/gadgets_c/。
"""
from __future__ import annotations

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
PREVIEW = ROOT / 'build/previews/gadgets_c'
BACKUP = ROOT / '.texture_backups/2026-12-09_gadgets_c'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

MATS = {
    'cream': vp.Mat('#e3d39c', 0.08),
    'metal': vp.Mat('#9a9cad', 0.09, up=0.12, down=0.12, n=7),
    'dark': vp.Mat('#33384e', 0.07, rim=False, ground=False),
    'blue': vp.Mat('#2a8fe0', 0.08, rim=False, ground=False, up=0.1, down=0.1, n=7, extra=['#d9f2ff']),
    'lens': vp.Mat('#3a3e56', 0.07, rim=False, ground=False, up=0.0, down=0.0),
    'green': vp.Mat('#4fdc45', 0.08, rim=False, ground=False, up=0.0, down=0.0),
    'water': vp.Mat('#5fc6f2', 0.08, rim=False, ground=False, up=0.0, down=0.0),
    'lime': vp.Mat('#8ad43f', 0.08, rim=False, ground=False, up=0.2, down=0.0),
    'dirt': vp.Mat('#a07a4c', 0.09, rim=False, ground=False),
    'fruit': vp.Mat('#e5452c', 0.08, rim=False, ground=False, up=0.1, down=0.1, n=7),
    'stitch': vp.Mat('#f1e3c4', 0.06, rim=False, ground=False, up=0.0, down=0.0),
    'spot': vp.Mat('#f6834a', 0.06, rim=False, ground=False, up=0.0, down=0.0),
    'wood': vp.Mat('#7a4a2c', 0.09, rim=False, ground=False),
    'carrot': vp.Mat('#f27b1c', 0.08, rim=False, ground=False, up=0.1, down=0.1, n=7),
    'feather': vp.Mat('#fbf6ec', 0.05, rim=False, ground=False, up=0.1, down=0.1),
    'comb': vp.Mat('#d9302c', 0.08, rim=False, ground=False, up=0.0, down=0.0),
    'beak': vp.Mat('#f3a13a', 0.08, rim=False, ground=False, up=0.0, down=0.0),
    'eye': vp.Mat('#2a2838', 0.05, rim=False, ground=False, up=0.0, down=0.0),
    'leaf': vp.Mat('#36c39a', 0.08, rim=False, ground=False, up=0.2, down=0.0),
}


# ------------------------------------------------------------------ 幾何（整數座標，互不重疊）
def turret():
    return [
        ((2, 0, 2, 14, 2, 14), 'cream'),        # 底座
        ((6, 2, 6, 10, 3, 10), 'metal'),        # 關節底
        ((5, 3, 5, 11, 5, 11), 'metal'),        # 球形關節
        ((4, 5, 4, 12, 6, 12), 'blue'),         # 頭：下蓋
        ((3, 6, 3, 13, 13, 13), 'blue'),        # 頭：中段
        ((4, 13, 4, 12, 14, 12), 'blue'),       # 頭：上蓋
        ((4, 7, 2, 12, 12, 3), 'metal'),        # 正面鏡框（北）
        ((2, 8, 6, 3, 11, 10), 'metal'),        # 西側耳蓋
        ((13, 8, 6, 14, 11, 10), 'dark'),       # 東側砲座
        ((14, 8, 2, 16, 11, 11), 'metal'),      # 水砲管（往北）
        ((14, 8, 1, 16, 11, 2), 'dark'),        # 砲口
    ]


BAIT_BASE = [
    ((3, 0, 1, 13, 1, 15), 'cream'), ((1, 0, 3, 3, 1, 13), 'cream'), ((13, 0, 3, 15, 1, 13), 'cream'),   # 圓底座
    ((4, 1, 4, 12, 2, 12), 'lime'),         # 綠環
    ((5, 2, 5, 11, 3, 11), 'dirt'),         # 土堆
    ((6, 3, 6, 10, 4, 10), 'metal'),        # 彈簧：圈
    ((7, 4, 7, 9, 5, 9), 'dark'),           #       芯
    ((6, 5, 6, 10, 6, 10), 'metal'),
    ((7, 6, 7, 9, 7, 9), 'dark'),
    ((6, 7, 6, 10, 8, 10), 'metal'),
]
TILT = {'angle': 22.5, 'axis': 'z', 'origin': [8, 8, 8]}   # 胡蘿蔔斜插（SR2 圖示是斜的）


def bait_fruit():     # 波果果（水果）
    return BAIT_BASE + [
        ((5, 8, 5, 11, 9, 11), 'fruit'),        # 下蓋
        ((4, 9, 4, 12, 15, 12), 'fruit'),       # 中段
        ((5, 15, 5, 11, 16, 11), 'fruit'),      # 上蓋
        ((7, 16, 7, 8, 18, 8), 'wood'),         # 果梗
        ((8, 16, 7, 12, 17, 9), 'leaf'),        # 葉子
    ]


def bait_veggie():    # 胡蘿蔔（蔬菜）：尖端插在彈簧上，往上變粗，頂上三片葉子
    return BAIT_BASE + [
        ((7, 8, 7, 9, 9, 9), 'carrot', TILT),
        ((6, 9, 6, 10, 11, 10), 'carrot', TILT),
        ((5, 11, 5, 11, 13, 11), 'carrot', TILT),
        ((4, 13, 4, 12, 16, 12), 'carrot', TILT),
        ((5, 16, 7, 7, 19, 9), 'leaf', TILT),
        ((7, 16, 7, 9, 20, 9), 'leaf', TILT),
        ((9, 16, 7, 11, 18, 9), 'leaf', TILT),
    ]


def bait_meat():      # 母雞（肉）：朝北，白身、紅冠、橘嘴
    return BAIT_BASE + [
        ((4, 8, 5, 12, 14, 13), 'feather'),     # 身體
        ((5, 11, 13, 11, 16, 15), 'feather'),   # 尾巴
        ((6, 12, 2, 10, 17, 5), 'feather'),     # 頭
        ((7, 17, 2, 9, 19, 5), 'comb'),         # 雞冠
        ((7, 14, 1, 9, 15, 2), 'beak'),         # 嘴
        ((7, 12, 1, 9, 14, 2), 'comb'),         # 肉垂
    ]


def bait_none():      # 還沒放食物：彈簧上一個空的米色托盤
    return BAIT_BASE + [
        ((5, 8, 5, 11, 10, 11), 'cream'),
    ]


def local_pos(cv):
    """每個 texel 在自己元素的局部座標（沒轉的元素就是世界座標）。"""
    out = cv.pos.copy()
    for rid, r in enumerate(cv.rects):
        m = cv.face_id == rid
        out[m] = r.cube.to_local(cv.pos[m])
    return out


# ------------------------------------------------------------------ 面上的圖案
def turret_design(cv, keymap):
    p = cv.pos
    n = cv.nrm
    north = n[..., 2] < -0.5
    # 鏡框正面：灰框、深色鏡片、下半一條綠色弧線（像 SR2 圖示的「眼睛」）
    on_bezel = cv.mask & north & (np.abs(p[..., 2] - 2) < 1e-3)
    cx, cy = 8.0, 9.5
    d = np.hypot((p[..., 0] - cx) / 1.25, p[..., 1] - cy)
    keymap[on_bezel & (d < 2.6)] = 'lens'
    arc = on_bezel & (d >= 1.2) & (d < 2.2) & (p[..., 1] < cy - 0.4)
    keymap[arc] = 'green'
    # 底座正面的深色槽
    slot = cv.mask & north & (np.abs(p[..., 2] - 2) < 1e-3) & (np.abs(p[..., 1] - 0.5) < 0.1) & (np.abs(p[..., 0] - 8) < 2.1)   # 下面那一列、4 px 寬
    keymap[slot] = 'dark'
    # 砲口一點水光
    keymap[cv.mask & north & (np.abs(p[..., 2] - 1) < 1e-3) & (np.abs(p[..., 0] - 15) < 0.6) & (np.abs(p[..., 1] - 9.5) < 0.6)] = 'water'
    return keymap


def turret_steps(cv, keymap):
    steps = {}
    head = vp.form_steps(cv, vp.sphere_normals(cv, (8, 9.5, 8)), levels=2, face_weight=0.25)
    steps['blue'] = head
    steps['metal'] = vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)
    return steps


def bait_design(cv, keymap):
    p = cv.pos
    n = cv.nrm
    lp = local_pos(cv)
    side = np.abs(n[..., 1]) < 0.5
    fruit = cv.mask & (keymap == 'fruit')
    # 波果果：腰上一圈米色虛線（2 px 一段，沿周長交錯）、正面（北）左下一塊橘色亮斑
    belt = fruit & side & (np.abs(p[..., 1] - 12.5) < 0.6)
    along = np.floor(p[..., 0] + p[..., 2] + 1e-4)
    keymap[belt & (along % 3 != 2)] = 'stitch'
    spot = fruit & (n[..., 2] < -0.5) & (p[..., 0] > 4) & (p[..., 0] < 7) & (p[..., 1] > 9) & (p[..., 1] < 11)
    keymap[spot] = 'spot'
    # 胡蘿蔔：側面中線一排米色虛線（沿長軸，2 px 一段）＋幾道橫紋
    carrot = cv.mask & (keymap == 'carrot') & side
    on_mid = carrot & np.where(np.abs(n[..., 2]) > np.abs(n[..., 0]), np.floor(lp[..., 0]) == 7, np.floor(lp[..., 2]) == 7)
    keymap[on_mid & (np.floor(lp[..., 1]) % 3 != 1)] = 'stitch'
    # 母雞：頭正面兩隻眼睛
    head_front = cv.mask & (keymap == 'feather') & (n[..., 2] < -0.5) & (np.abs(p[..., 2] - 2) < 1e-3)
    keymap[head_front & (np.abs(p[..., 1] - 15.5) < 0.1) & ((np.abs(p[..., 0] - 6.5) < 0.1) | (np.abs(p[..., 0] - 9.5) < 0.1))] = 'eye'
    # 空托盤：頂面中間 4×4 凹下去（深色）
    tray_top = cv.mask & (keymap == 'cream') & (n[..., 1] > 0.5) & (np.abs(p[..., 1] - 10) < 1e-3)
    keymap[tray_top & (np.abs(p[..., 0] - 8) < 2) & (np.abs(p[..., 2] - 8) < 2)] = 'dirt'
    return keymap


def bait_steps(cv, keymap):
    lp = local_pos(cv)
    # 胡蘿蔔：圓錐，假法線＝離中心軸（局部 x=8、z=8）的方向，再轉回世界
    radial = np.zeros(cv.pos.shape)
    for rid, r in enumerate(cv.rects):
        m = cv.face_id == rid
        axis_pt = lp[m].copy()
        axis_pt[:, 0] = 8
        axis_pt[:, 2] = 8
        radial[m] = cv.pos[m] - r.cube.to_world(axis_pt)
    return {'fruit': vp.form_steps(cv, vp.sphere_normals(cv, (8, 12, 8)), levels=2, face_weight=0.25),
            'carrot': vp.form_steps(cv, radial, levels=2, face_weight=0.3),
            'feather': vp.form_steps(cv, vp.sphere_normals(cv, (8, 12, 8)), levels=1, face_weight=0.4),
            'metal': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)}


GADGETS = {
    'hydro_turret': (turret, turret_design, turret_steps, 211),
    'slime_bait_fruit': (bait_fruit, bait_design, bait_steps, 223),
    'slime_bait_veggie': (bait_veggie, bait_design, bait_steps, 223),
    'slime_bait_meat': (bait_meat, bait_design, bait_steps, 223),
    'slime_bait_none': (bait_none, bait_design, bait_steps, 223),
}


# 貼圖檔名：水果版沿用 slime_bait.png（M2UpgradesAndGadgetsTest 檢查 textures/block/<id>.png 存在，也是物品圖示那一版）
TEX = {'slime_bait_fruit': 'slime_bait'}


def white(els):
    return {'parent': 'minecraft:block/block',
            'elements': [dict({'from': list(e[0][:3]), 'to': list(e[0][3:]),
                               'faces': {f: {'texture': '#' + e[1]} for f in sb.FACES}},
                              **({'rotation': e[2]} if len(e) > 2 else {}))
                         for e in els]}


def bake(gid):
    geo, design, steps_fn, seed = GADGETS[gid]
    els = geo()
    model = white(els)
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keys = np.array([els[r.cube.idx][1] for r in cv.rects], dtype=object)
    keymap = np.where(cv.face_id >= 0, keys[np.maximum(cv.face_id, 0)], '')
    keymap = design(cv, keymap)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=steps_fn(cv, keymap))
    vp.finish(cv, keymap, seed, mats=MATS)
    if gid == 'hydro_turret':   # 頭頂左上一點白色反光（SR2 圖示上的亮點）
        hi = cv.mask & (keymap == 'blue') & (cv.nrm[..., 1] > 0.5) & (np.abs(cv.pos[..., 0] - 5.5) < 0.6) & (np.abs(cv.pos[..., 2] - 5.5) < 0.6)
        cv.rgba[hi, :3] = vp.rgb('#d9f2ff')
    out = sb.write_uvs_back_to_model(model, rects, W, H, B + TEX.get(gid, gid), removed)
    sb.render_preview(cv, PREVIEW / f'{gid}.png', f'{gid} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(8, 8, 8), span=24, px_per_unit=10)
    return out, cv.to_image()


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
    for gid in GADGETS:
        model, img = bake(gid)
        write(RES / f'models/block/{gid}_shell.json', model)
        write(RES / f'textures/block/{TEX.get(gid, gid)}.png', img)


if __name__ == '__main__':
    main()
