"""傳送器、市場連結、精煉廠連結重做（GOAL G4，工法 H，2026-12-10）。

2026-12-25 起傳送器改由 docs/art_spec_v7/facilities/build_small_gadgets.py 產生，兩個連結器改由同一個資料夾的 build_ranch_machines.py 產生。
這支留著當紀錄，不要再執行，會蓋掉新的模型。

舊模型是 McSlimeGadgetData 用半格座標（1.5、3.5、5.5…）加共用色塊貼圖（sr2_part_*）拼的，
違反工法 G（半像素、密度對不上）。改成整數座標的手做模型＋零重疊 UV（tools/ssbrush_baker.py），
著色照 vanilla_paint；McSlimeGadgetData 的 `<id>.json` 只剩 parent 指到 `<id>_shell`（同 build_gadgets_c.py 的水砲台）。

SR2 依據（sr2_resource/Assets/UI/Textures/iconGadget/）：
- iconGadgetTeleportPink.png：扁平的深藍三瓣底座（灰色邊）、中間灰色圓環、粉紅圓心＋淺粉循環箭頭、
  左右兩條粉紅弧臂，末端各一顆圓節點。
- iconGadgetMarketLink.png：米色直立面板（上方深色槽＋兩顆螺絲）、前面米色圓盤上深色環＋萊姆綠環＋深藍心、
  下面一條藍帶、較寬的米色底座。
- iconGadgetRefineryLink.png：米色膠囊身（前面深色圓環＋萊姆綠內環＋深藍心）、頭上兩支萊姆綠耳朵、
  藍帶、萊姆綠半圓底、米色底座。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/build_gadgets_g4.py [--dry-run]
預覽：build/previews/gadgets_g4/。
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
PREVIEW = ROOT / 'build/previews/gadgets_g4'
BACKUP = ROOT / '.texture_backups/2026-12-10_gadgets_g4'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

MATS = {
    'navy': vp.Mat('#2c3050', 0.07, rim=False, ground=False),
    'grey': vp.Mat('#7d8296', 0.08, up=0.1, down=0.1),
    'pink': vp.Mat('#ea4cc4', 0.07, rim=False, ground=False, up=0.1, down=0.0),
    'pinklt': vp.Mat('#ffb6ec', 0.05, rim=False, ground=False, up=0.0, down=0.0),
    'cream': vp.Mat('#e8dbba', 0.04),
    'blue': vp.Mat('#2f80d2', 0.08, rim=False, ground=False, up=0.1, down=0.1),
    'dark': vp.Mat('#2a2e45', 0.06, rim=False, ground=False, up=0.0, down=0.0),
    'lime': vp.Mat('#8ad43f', 0.08, rim=False, ground=False, up=0.2, down=0.0),
}


# ------------------------------------------------------------------ 幾何（整數座標，互不重疊）
def teleporter():
    # 2026-12-10 改版（使用者：「雙向傳送門…修改的正確」「有需要都可以做大一點」）：照 SR2 telepadTwoWay 網格
    # （sr2_resource/Assets/Mesh）改成鋪滿整格的三翼踏板底座＋中央圓頂＋浮在上方的八角光環。
    R45 = {'axis': 'y', 'angle': 45, 'origin': [8, 7.5, 8]}
    halo = [((6, 7, 2, 10, 8, 3), 'pinklt'), ((6, 7, 13, 10, 8, 14), 'pinklt'),     # 八角形的 8 個邊（邊心距 5.5、邊長 4）
            ((2, 7, 6, 3, 8, 10), 'pinklt'), ((13, 7, 6, 14, 8, 10), 'pinklt')]
    return [
        ((3, 0, 0, 13, 2, 16), 'navy'), ((0, 0, 3, 3, 2, 13), 'navy'), ((13, 0, 3, 16, 2, 13), 'navy'),   # 底座（切角，鋪滿整格）
        ((4, 2, 3, 12, 3, 13), 'grey'), ((3, 2, 4, 4, 3, 12), 'grey'), ((12, 2, 4, 13, 3, 12), 'grey'),   # 圓環盤
        ((6, 3, 6, 10, 5, 10), 'pink'), ((7, 5, 7, 9, 6, 9), 'pinklt'),                                     # 中央圓頂
        ((1, 2, 7, 3, 4, 9), 'pink'), ((13, 2, 7, 15, 4, 9), 'pink'),                                       # 弧臂末端節點
    ] + halo + [(b, k, R45) for b, k in halo]                                                             # 八角浮環（正＋45°）


def market_link():
    return [
        ((1, 0, 2, 15, 1, 14), 'cream'),        # 底座
        ((2, 1, 3, 14, 3, 13), 'blue'),         # 藍帶
        ((3, 3, 5, 13, 15, 11), 'cream'),       # 面板
        ((4, 15, 5, 12, 16, 11), 'cream'),      # 面板圓頂
        ((4, 4, 4, 12, 12, 5), 'dark'),         # 前面圓盤（北），8 px
    ]


def refinery_link():
    return [
        ((2, 0, 2, 14, 1, 14), 'cream'),        # 底座
        ((3, 1, 3, 13, 3, 13), 'lime'),         # 萊姆綠底
        ((3, 3, 3, 13, 4, 13), 'blue'),         # 藍帶
        ((3, 4, 4, 13, 13, 12), 'cream'),       # 膠囊身
        ((4, 4, 3, 12, 12, 4), 'cream'),        # 前凸（北）
        ((4, 13, 5, 12, 14, 11), 'cream'),      # 頂蓋
        ((3, 13, 7, 5, 16, 9), 'lime'), ((11, 13, 7, 13, 16, 9), 'lime'),   # 耳朵
    ]


# ------------------------------------------------------------------ 面上的圖案
def ring_lens(keymap, face, d, k=1.0):
    """SR2 鏡頭：深藍心、萊姆綠環、深色外環，外角塗回米色（看起來是圓的）；k＝半徑倍率。"""
    keymap[face & (d < 1.3 * k)] = 'navy'
    keymap[face & (d >= 1.3 * k) & (d < 2.3 * k)] = 'lime'
    keymap[face & (d >= 2.3 * k) & (d < 3.1 * k)] = 'dark'
    keymap[face & (d >= 3.1 * k)] = 'cream'
    return keymap


def teleporter_design(cv, keymap):
    p, n = cv.pos, cv.nrm
    up = cv.mask & (n[..., 1] > 0.5)
    x, z = p[..., 0] - 8, p[..., 2] - 8
    d = np.hypot(x, z)
    ang = (np.degrees(np.arctan2(z, x)) + 360) % 360
    # 底座頂面外緣一圈灰邊（SR2 圖示的淺灰描邊）
    base_top = up & (np.abs(p[..., 1] - 2) < 1e-3) & (keymap == 'navy')
    keymap[base_top & ((np.maximum(np.abs(x), np.abs(z)) > 7.0) | (np.abs(x) + np.abs(z) > 10.4))] = 'grey'
    # 三翼踏板（SR2 telepad）：每 120° 一片深藍翼，翼與翼之間一條灰色溝，翼上兩道深色橫紋（踏板）
    rel = (ang - 90 + 60) % 120 - 60
    inner = base_top & (keymap == 'navy')
    keymap[inner & (np.abs(rel) > 48)] = 'grey'
    keymap[inner & (np.abs(rel) <= 40) & ((np.abs(d - 6.3) < 0.5) | (np.abs(d - 7.8) < 0.5))] = 'dark'
    # 圓環盤頂面：灰環，四角塗回深藍（圓的），左右兩條粉紅弧臂
    ring_top = up & (np.abs(p[..., 1] - 3) < 1e-3) & (keymap == 'grey')
    keymap[ring_top & (d >= 5.1)] = 'navy'
    arm = ring_top & (d >= 3.9) & (d < 5.1) & (((ang > 130) & (ang < 230)) | (ang > 310) | (ang < 50))
    keymap[arm] = 'pink'
    keymap[ring_top & (d < 3.9) & (d >= 2.0)] = 'navy'
    # 圓心頂面：淺粉循環箭頭（兩段弧，留兩個缺口）
    core_top = up & (np.abs(p[..., 1] - 4) < 1e-3)
    keymap[core_top & (d >= 0.9) & (d < 1.9) & ~(((ang > 30) & (ang < 75)) | ((ang > 210) & (ang < 255)))] = 'pinklt'
    return keymap


def market_design(cv, keymap):
    p, n = cv.pos, cv.nrm
    north = cv.mask & (n[..., 2] < -0.5)
    lens = north & (np.abs(p[..., 2] - 4) < 1e-3)
    keymap = ring_lens(keymap, lens, np.hypot(p[..., 0] - 8, p[..., 1] - 8), 1.3)
    panel = north & (np.abs(p[..., 2] - 5) < 1e-3)
    slot = panel & (np.abs(p[..., 0] - 8) < 2.1) & (p[..., 1] > 12) & (p[..., 1] < 14.5)
    keymap[slot] = 'dark'
    screws = panel & (np.abs(p[..., 1] - 14.5) < 0.1) & ((np.abs(p[..., 0] - 4.5) < 0.1) | (np.abs(p[..., 0] - 11.5) < 0.1))
    keymap[screws] = 'dark'
    return keymap


def refinery_design(cv, keymap):
    p, n = cv.pos, cv.nrm
    north = cv.mask & (n[..., 2] < -0.5)
    lens = north & (np.abs(p[..., 2] - 3) < 1e-3)
    keymap = ring_lens(keymap, lens, np.hypot(p[..., 0] - 8, p[..., 1] - 8.2), 1.25)
    keymap[lens & (p[..., 1] < 5)] = 'cream'
    return keymap


def cream_steps(cv, keymap):
    return {'cream': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4),
            'grey': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)}


GADGETS = {
    'teleporter': (teleporter, teleporter_design, cream_steps, 241),
    'market_link': (market_link, market_design, cream_steps, 251),
    'refinery_link': (refinery_link, refinery_design, cream_steps, 263),
}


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
    out = sb.write_uvs_back_to_model(model, rects, W, H, B + gid, removed)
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
        write(RES / f'textures/block/{gid}.png', img)


if __name__ == '__main__':
    main()
