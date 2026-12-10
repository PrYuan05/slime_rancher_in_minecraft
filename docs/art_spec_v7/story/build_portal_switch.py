"""開關台（portal_switch）：SR2 去程傳送門的啟動開關，工法 H（零重疊 UV＋世界座標著色），2026-12-11。

使用者：「那開關台也要做喔 記得找SR的參考與實際動畫 也記得要用minecraft texture crafter」。
參考：docs/collab/reference_sr2_switch/（Ember 與 Starlight 兩段實機連續畫面）。

材質設定卡（Material Brief）
1. 這是什麼：古代文明留下的傳送門開關——立在圓形石台上的一面圓鏡，按下去，遠方的傳送台升起。
   和地圖資料節點（#73 的風化古石）同一個文明：底座用同一種中性古石，放在各區的岩石遺跡上都不突兀。
   用在去程（Rainbow Fields 到 Ember、到 Starlight）。
2. 物理與視覺特性：
   - 底座：風化的古石（啞光、窄明度跨度、3D Worley 石縫、低處地衣）。
   - 圓環：打磨過的淺色石框（比底座亮一階），正面一圈 1 px 凹槽——啟動後凹槽亮起黃→橘→粉→紫的彩虹光帶。
   - 鏡面：霧面粉白石（SR2 未啟動時的平石面），啟動後轉成發白光的鏡面。
   - 頸圈：深色金屬帶上的小窗，啟動後亮起粉黃光。
   - 80/20：石與霧面佔絕大部分，只有凹槽、頸圈小窗、鏡心發光。
3. 現實參照：古代日晷與石製銅鏡架（圓盤立在柱上）；拋光大理石圓框＋霧面玫瑰石英鏡面。
4. 原版基準：block/lodestone（古石＋金屬帶）、block/chiseled_stone_bricks（打磨石框的斜邊）；
   鏡面借 block/end_portal_frame 頂面「平石面中嵌一圈光」的做法。

幾何（鏡面朝 +Z＝south；blockstate 依 facing 轉）：八角石台（十字＋方塊疊出階梯角）、小台階、
柱腳、柱身、頸圈、托架，上面一面立著的八角圓鏡：外接 14 px、框寬 2 px、厚 3 px，鏡面內凹 1 px。
總高 29 px（約 1.8 格）。斜邊零件（45° 轉的框條、鏡面十字）和重疊的方塊把正面錯開 0.02～0.15 px，避免同平面閃爍。

輸出：models/block/portal_switch_{off,on}.json、textures/block/portal_switch_{off,on}.png（64×64 圖集）。
預覽：build/previews/portal_switch_h/。用法（worktree 根目錄）：python -I docs/art_spec_v7/story/build_portal_switch.py [--dry-run]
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
PREVIEW = ROOT / 'build/previews/portal_switch_h'
BACKUP = ROOT / '.texture_backups/2026-12-11_portal_switch'
DRY = '--dry-run' in sys.argv

RAINBOW = ['#ffd45c', '#ffad5e', '#ff8f86', '#ff8dc9', '#c99bff', '#ffd45c']   # top, clockwise, back to yellow

MATS = {
    'stone': vp.Mat('#86817f', 0.075, rim=False, up=0.3, down=0.3),          # 同 #73 節點的風化古石
    'joint': vp.Mat('#5a5662', 0.05, rim=False, up=0.0, down=0.0),
    'lichen': vp.Mat('#6f7562', 0.06, rim=False, up=0.2, down=0.2),
    'rimstone': vp.Mat('#a8a1a2', 0.07, rim=False, up=0.2, down=0.2),        # 打磨石框，比底座亮一階
    'groove': vp.Mat('#6e6672', 0.05, rim=False, up=0.0, down=0.0, ground=False),
    'band': vp.Mat('#45404f', 0.06, rim=False, up=0.1, down=0.1),            # 頸圈深色金屬帶
    'seg_off': vp.Mat('#7b6c80', 0.05, rim=False, up=0.0, down=0.0, ground=False),
    'seg_on': vp.Mat('#ffb6d8', 0.08, rim=False, up=0.0, down=0.0, ground=False, extra=['#fff0c4']),
    'mirror_off': vp.Mat('#dcc8d0', 0.05, rim=False, up=0.0, down=0.0, ground=False),   # 霧面粉白石
    'mirror_on': vp.Mat('#f1e6ee', 0.05, rim=False, up=0.0, down=0.0, ground=False, extra=['#fffaf5']),
}
for i, c in enumerate(RAINBOW[:-1]):
    MATS[f'rb{i}'] = vp.Mat(c, 0.08, rim=False, up=0.0, down=0.0, ground=False)

CX, CY = 8.0, 22.0       # the mirror's centre (x, y); it stands in the plane z = 6..9
R_OUT, R_IN = 7.0, 5.0   # the frame's outer and inner apothem


def _bar_45(cx: float, cy: float, half_len: float, half_w: float, z0: float, z1: float, angle: float):
    """A bar centred on (cx, cy), long along x before turning `angle` degrees about z around its own centre."""
    return ((cx - half_len, cy - half_w, z0, cx + half_len, cy + half_w, z1),
            {'axis': 'z', 'angle': angle, 'origin': [cx, cy, (z0 + z1) / 2]})


def elements():
    els = [
        # octagonal plinth: a square with a cross over it, the cross's tops a hair lower so nothing shares a plane
        ((2, 0, 2, 14, 2, 14), 'stone', None),
        ((1, 0, 4, 15, 1.95, 12), 'stone', None),
        ((4, 0, 1, 12, 1.9, 15), 'stone', None),
        # the step
        ((4, 2, 4, 12, 3, 12), 'stone', None),
        ((3, 2, 5, 13, 2.95, 11), 'stone', None),
        ((5, 2, 3, 11, 2.9, 13), 'stone', None),
        # the column: a flared foot, the shaft, the dark collar, the bracket under the mirror
        ((5, 3, 5, 11, 5, 11), 'stone', None),
        ((6, 5, 6, 10, 11, 10), 'stone', None),
        ((5, 11, 5, 11, 13, 11), 'band', None),
        ((6, 13, 6, 10, 16, 10), 'stone', None),   # its top sits inside the frame's bottom bar
    ]
    # the frame: four straight bars and four 45-degree bars of an octagon, the slanted ones a little proud
    side = 2 * R_OUT * math.tan(math.radians(22.5))          # the octagon's side, about 5.8
    hl, hw = side / 2 + 0.35, (R_OUT - R_IN) / 2
    mid = (R_OUT + R_IN) / 2
    for ang in (0, 90, 180, 270):
        c, s = math.cos(math.radians(ang + 90)), math.sin(math.radians(ang + 90))
        bx, by = CX + c * mid, CY + s * mid
        if ang in (0, 180):    # top and bottom bars run along x
            els.append(((bx - hl, by - hw, 6, bx + hl, by + hw, 9), 'rimstone', None))
        else:                  # left and right bars run along y
            els.append(((bx - hw, by - hl, 6, bx + hw, by + hl, 9), 'rimstone', None))
    for k, ang in enumerate((45, 135, 225, 315)):
        c, s = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        box, rot = _bar_45(CX + c * mid, CY + s * mid, hl, hw, 5.9 - 0.02 * k, 9.1 + 0.02 * k, -45 if ang in (45, 225) else 45)   # the bar lies along the tangent
        els.append((box, 'rimstone', rot))
    # the mirror: four 10 x 6 slabs at 0, 45, 90 and 135 degrees fill a disc of radius 5 (their corners hide behind the frame)
    for k, ang in enumerate((0, 90, 45, -45)):
        z1 = 8.0 + 0.03 * k
        if ang == 0:
            els.append(((CX - 5, CY - 3, 7, CX + 5, CY + 3, z1), 'mirror', None))
        elif ang == 90:
            els.append(((CX - 3, CY - 5, 7.02, CX + 3, CY + 5, z1), 'mirror', None))
        else:
            box, rot = _bar_45(CX, CY, 5, 3, 7.04 + 0.01 * k, z1, ang)
            els.append((box, 'mirror', rot))
    return els


ELEMENTS = elements()


def white() -> dict:
    out = []
    for b, k, rot in ELEMENTS:
        el = {'from': [round(v, 4) for v in b[:3]], 'to': [round(v, 4) for v in b[3:]],
              'faces': {f: {'texture': '#' + k} for f in sb.FACES}}
        if rot:
            el['rotation'] = {'angle': rot['angle'], 'axis': rot['axis'], 'origin': [round(v, 4) for v in rot['origin']]}
        out.append(el)
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'elements': out}


def _hash3(q: np.ndarray, s: int) -> np.ndarray:
    v = (q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791) ^ (s * 2654435761)
    return ((v >> 3) & 0xFFFF) / 65535.0


def worley_gap(pos: np.ndarray, cell: np.ndarray, seed: int) -> np.ndarray:
    q = np.floor(pos / cell).astype(np.int64)
    f1 = np.full(pos.shape[:-1], 1e9)
    f2 = np.full(pos.shape[:-1], 1e9)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                c = q + np.array([dx, dy, dz])
                jit = np.stack([_hash3(c, seed + k) for k in range(3)], -1) * 0.8 + 0.1
                d = np.linalg.norm(pos - (c + jit) * cell, axis=-1)
                f2 = np.where(d < f1, f1, np.minimum(f2, d))
                f1 = np.minimum(f1, d)
    return f2 - f1


def design(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, on: bool, seed: int):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    steps = np.zeros(keymap.shape, np.int32)
    side = np.abs(n[..., 1]) < 0.5
    # the base: big ancient blocks with level-ish joints, rain grime and lichen low down
    stone = cv.mask & (keymap == 'stone')
    gap = worley_gap(p, np.array([5.5, 3.6, 5.5]), seed)
    keymap[stone & (gap < 0.28)] = 'joint'
    steps[stone & (gap >= 0.28) & (gap < 0.7)] -= 1
    grime = stone & side & (y < 3.0) & (_hash3(np.floor(p / 2.0).astype(np.int64), seed + 7) < 0.5 - 0.1 * y)
    steps[grime] -= 1
    lh = _hash3(np.floor(p / 2.0).astype(np.int64), seed + 11)
    lichen = (stone | (keymap == 'joint')) & ((side & (y < 1.6) & (lh < 0.45)) | ((n[..., 1] > 0.5) & (y < 2.1) & (lh < 0.18)))
    keymap[cv.mask & lichen] = 'lichen'
    # the frame: polished, a soft bevel (the outer and inner edge a step lighter on the front), the groove round the middle
    rim = cv.mask & (keymap == 'rimstone')
    r = np.hypot(x - CX, y - CY)
    front = n[..., 2] > 0.5
    ang = (np.degrees(np.arctan2(x - CX, y - CY)) + 360.0) % 360.0      # 0 at the top, clockwise seen from the front
    steps[rim & front & ((r > R_OUT - 0.75) | (r < R_IN + 0.6))] += 1
    groove = rim & front & (np.abs(r - (R_OUT + R_IN) / 2) < 0.55)
    if on:
        band = np.clip((ang / 360.0 * 5).astype(int), 0, 4)
        for i in range(5):
            keymap[groove & (band == i)] = f'rb{i}'
    else:
        keymap[groove] = 'groove'
    # the mirror: matte rose-white stone, a touch lighter toward the middle; lit and whiter once switched on
    mir = cv.mask & (keymap == 'mirror')
    keymap[mir & ~front] = 'rimstone'                     # its back is plain polished stone
    keymap[mir & front] = 'mirror_on' if on else 'mirror_off'
    mfront = mir & front
    steps[mfront & (r < 2.6)] += 1
    if on:
        steps[mfront & (r < 1.3)] += 1
    # the collar: a dark band with small windows all round, lit pink-gold when on
    bandm = cv.mask & (keymap == 'band') & side
    win = bandm & (y > 12) & (y < 13) & ((np.floor(x) + np.floor(z)) % 3 == 0)
    keymap[win] = 'seg_on' if on else 'seg_off'
    extra = {'stone': steps, 'rimstone': steps, 'mirror_on': steps, 'mirror_off': steps, 'seg_on': np.full(keymap.shape, 1)}
    return keymap, extra


def mirror_face(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, on: bool, seed: int):
    """The mirror's four slabs overlap, so its front is coloured from the world pixel alone: every slab agrees."""
    key = 'mirror_on' if on else 'mirror_off'
    m = cv.mask & (keymap == key)
    ramp = MATS[key].ramp()
    mid = len(ramp) // 2
    px, py = np.floor(cv.pos[..., 0]), np.floor(cv.pos[..., 1])
    r = np.hypot(px + 0.5 - CX, py + 0.5 - CY)
    h = _hash3(np.stack([np.floor(px / 2), np.floor(py / 2), np.zeros_like(px)], -1).astype(np.int64), seed + 17)
    # off: flat matte rose-white with a few soft 2 px mottles and a shade just inside the frame; on: a bright round middle
    lvl = np.full(r.shape, mid) - (r > 4.3) + np.where((h < 0.16) & (r <= 4.3), -1, 0)
    if on:
        lvl = lvl + (r < 3.3) + (r < 1.9)
    lvl = np.clip(lvl, 0, len(ramp) - 1)
    for i, c in enumerate(ramp):
        cv.fill(c, m & (lvl == i))
    if on:
        cv.fill(vp.rgb(MATS[key].extra[0]), m & (r < 0.8))


def bake(on: bool, seed: int = 523):
    model = white()
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda rr: ELEMENTS[rr.cube.idx][1])
    keymap, extra = design(cv, keymap, on, seed)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=extra)
    vp.finish(cv, keymap, seed, mats=MATS)
    mirror_face(cv, keymap, on, seed)
    name = 'portal_switch_' + ('on' if on else 'off')
    out = sb.write_uvs_back_to_model(model, rects, W, H, 'mcslime:block/' + name, removed)
    out['textures'] = {'0': 'mcslime:block/' + name, 'particle': 'mcslime:block/' + name}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#0'
    sb.render_preview(cv, PREVIEW / f'{name}.png', f'{name} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(8, 14, 8), span=32, px_per_unit=9)
    return name, out, cv.to_image()


def write(path: Path, data):
    if DRY:
        print('dry', path)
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
    print('wrote', path)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    for on in (False, True):
        name, model, img = bake(on)
        write(RES / f'models/block/{name}.json', model)
        write(RES / f'textures/block/{name}.png', img)


if __name__ == '__main__':
    main()
