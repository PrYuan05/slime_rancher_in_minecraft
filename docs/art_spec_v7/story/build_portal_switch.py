"""開關台（portal_switch）：SR2 去程傳送門的啟動開關，第二版（球體），工法 H（零重疊 UV＋世界座標著色），2026-12-12。

使用者：「開關台 請找SR遊戲內的模型去建上方櫻唯一顆球體開關」（第一版是八角鏡面，改成球）。
參考：docs/collab/reference_sr2_switch/sr2_switch_ember_sequence.jpg 第 2 格（Press E）、
      sr2_switch_starlight_sequence.jpg 第 3 格（啟動中的近照）。
SR2 的造型：寬而矮的圓形粉石座（一圈深色邊）→ 圓柱 → 銅色頸圈（正面一顆深色圓鈕）→ 一圈厚銅環立在頸圈上，
環裡托著一顆粉色圓球（球比環厚，前後都凸出來），環的左右各有一個小凸耳。整體是圓的，沒有八角也沒有彩虹框；
啟動時環的內緣亮成黃→彩虹、球發白光（光暈與光柱由 PortalSwitchRenderer 畫）。

材質設定卡（Material Brief）
1. 這是什麼：古代文明留下的傳送門開關，按下去，遠方的傳送門升起。用在去程（Rainbow Fields 到 Ember、到 Starlight）。
2. 物理與視覺特性：
   - 石座、圓柱：柔和的粉紫色古石（啞光、窄明度、細小斑駁），石座側面與頂上一圈是深梅紫色的嵌邊。
   - 頸圈與銅環：上過色的舊銅（紅褐），邊緣亮一階；頸圈正面的圓鈕是深紫黑。
   - 球：粉色霧面石球，柔和的上方高光（假法線 lambert，7 階）；啟動後轉成發白光的淡粉。
   - 80/20：石與銅占大部分，只有啟動後的環內緣與球發亮。
3. 現實參照：玫瑰石英球（霧面粉、柔和的高光）、黃銅渾天儀（立著的環托住球）。
4. 原版基準：block/lodestone（石座＋金屬帶的組合）、block/copper_block（舊銅的紅褐與亮邊）。

幾何（環面朝 +Z＝south；blockstate 依 facing 轉）：全部 16 texel／格（ppm=1），尺寸都是整數像素。
石座 y 0–2（半徑約 7）、圓柱腳 2–4、圓柱 4–9、頸圈 9–11（正面圓鈕）、銅環中心 (8, 18)、外半徑 7、內半徑 ≥5.5、
厚 4 px（z 6–10）、球心 (8, 18, 8)、半徑 5（10 層 1 px 的八角片）。總高 25 px（約 1.56 格）。
同一層的兩個八角片錯開 0.03 px，避免同平面閃爍；環的每一列都避開球的同一層，不會共面。

輸出：models/block/portal_switch_{off,on}.json、textures/block/portal_switch_{off,on}.png。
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
BACKUP = ROOT / '.texture_backups/2026-12-12_portal_switch_sphere'
DRY = '--dry-run' in sys.argv

RAINBOW = ['#ffe07a', '#ffb066', '#ff8f9a', '#e58ff0', '#a9a6ff']   # the ring's inner edge when on, from the top clockwise

MATS = {
    'stone': vp.Mat('#c99aa8', 0.065, rim=False, up=0.25, down=0.25),        # 粉紫古石
    'trim': vp.Mat('#6d4655', 0.06, rim=False, up=0.1, down=0.1),            # 石座的深色嵌邊
    'copper': vp.Mat('#8e5446', 0.075, rim=False, up=0.15, down=0.15, n=7),  # 舊銅：頸圈與環
    'knob': vp.Mat('#3e2c3a', 0.06, rim=False, up=0.0, down=0.0, ground=False),
    'ball_off': vp.Mat('#e2a6b7', 0.07, rim=False, up=0.0, down=0.0, ground=False, n=7, extra=['#fbe3ea']),
    'ball_on': vp.Mat('#fbd3e0', 0.05, rim=False, up=0.0, down=0.0, ground=False, n=7, extra=['#fff6f8']),
    'inner_off': vp.Mat('#5e3735', 0.05, rim=False, up=0.0, down=0.0, ground=False),
}
for i, c in enumerate(RAINBOW):
    MATS[f'rb{i}'] = vp.Mat(c, 0.06, rim=False, up=0.0, down=0.0, ground=False)

CX, CY, CZ = 8.0, 18.0, 8.0     # the ball's centre; the ring stands round it in the plane z = 6..10
R_BALL = 5.0
R_OUT, R_IN = 7.0, 5.5
RING_Z = (6.0, 10.0)
BALL_W = [4, 6, 8, 10, 10, 10, 10, 8, 6, 4]   # each 1 px layer's width, following the circle at the layer's middle
BALL_CUT = [1, 1, 2, 2, 2, 2, 2, 2, 1, 1]     # how much each layer's octagon cuts off its corners
LIGHT = np.array([-0.45, 1.0, 0.55]) / np.linalg.norm([-0.45, 1.0, 0.55])   # above, a little left and toward the front (+z)


def ball_layers():
    out = []
    y0 = CY - R_BALL
    for k, (w, c) in enumerate(zip(BALL_W, BALL_CUT)):
        h = w / 2
        out.append(((CX - h, y0 + k, CZ - (h - c), CX + h, y0 + k + 1, CZ + (h - c)), 'ball', None))
        out.append(((CX - (h - c), y0 + k + 0.03, CZ - h, CX + (h - c), y0 + k + 0.97, CZ + h), 'ball', None))
    return out


def ball_half_width(y_mid: float) -> float:
    k = int(math.floor(y_mid - (CY - R_BALL)))
    return BALL_W[k] / 2 if 0 <= k < len(BALL_W) else 0.0


def ring_rows():
    """The ring as 1 px rows of boxes (a pixel circle), rows with the same span merged; it never overlaps the ball's layers."""
    rows = []
    for y in range(int(CY - R_OUT), int(CY + R_OUT)):
        yc = y + 0.5 - CY
        xo = round(math.sqrt(max(R_OUT * R_OUT - yc * yc, 0.0)))
        if abs(yc) < R_IN:
            xi = max(round(math.sqrt(R_IN * R_IN - yc * yc)), math.ceil(ball_half_width(y + 0.5)))
            spans = [(CX - xo, CX - xi), (CX + xi, CX + xo)] if xi < xo else []
        else:
            spans = [(CX - xo, CX + xo)]
        rows.append((y, tuple(spans)))
    out = []
    i = 0
    while i < len(rows):
        j = i
        while j + 1 < len(rows) and rows[j + 1][1] == rows[i][1]:
            j += 1
        for x0, x1 in rows[i][1]:
            out.append(((x0, rows[i][0], RING_Z[0], x1, rows[j][0] + 1, RING_Z[1]), 'ring', None))
        i = j + 1
    return out


def elements():
    els = []
    # round dais: a square with a cross over it, the cross's tops a hair lower so nothing shares a plane
    els += [((2, 0, 2, 14, 2, 14), 'dais', None),
            ((1, 0, 4, 15, 1.95, 12), 'dais', None),
            ((4, 0, 1, 12, 1.9, 15), 'dais', None)]
    # the flared foot, the column, the copper collar with its knob
    els += [((5, 2, 5, 11, 4, 11), 'stone', None),
            ((4, 2, 6, 12, 3.95, 10), 'stone', None),
            ((6, 2, 4, 10, 3.9, 12), 'stone', None),
            ((6, 4, 6, 10, 9, 10), 'stone', None),
            ((5, 4, 7, 11, 8.95, 9), 'stone', None),
            ((7, 4, 5, 9, 8.9, 11), 'stone', None),
            ((5, 9, 5, 11, 11, 11), 'copper', None),
            ((4, 9, 6, 12, 10.95, 10), 'copper', None),
            ((6, 9, 4, 10, 10.9, 12), 'copper', None),
            ((7, 9, 12, 9, 11, 13), 'knob', None)]
    els += ring_rows()
    # the lugs on the ring's sides
    els += [((0, CY - 1, 7, 1, CY + 1, 9), 'ring', None), ((15, CY - 1, 7, 16, CY + 1, 9), 'ring', None)]
    els += ball_layers()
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


def design(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, on: bool, seed: int):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    up = n[..., 1] > 0.5
    side = np.abs(n[..., 1]) < 0.5
    steps = np.zeros(keymap.shape, np.int32)
    rd = np.hypot(x - CX, z - CZ)                      # distance from the column's axis
    # the dais: pink stone on top with a dark inlaid ring, its sides the dark trim
    dais = cv.mask & (keymap == 'dais')
    inlay = (rd > 5.2) & (rd < 6.2)
    keymap[dais & (side | inlay)] = 'trim'
    keymap[dais & ~side & ~inlay] = 'stone'
    # stone and copper: rounded shading round the column's axis, a soft lighter top
    axis_n = np.stack([x - CX, np.zeros_like(x), z - CZ], -1)
    stone = cv.mask & (keymap == 'stone')
    steps[stone & side] += vp.form_steps(cv, axis_n, levels=1, face_weight=0.4, light=LIGHT)[stone & side]
    steps[stone & up & (rd < 3.5)] += 1
    grime = stone & side & (y < 3.0) & (_hash3(np.floor(p / 2.0).astype(np.int64), seed + 7) < 0.4)
    steps[grime] -= 1
    # the ring: copper, the outer edge a step lighter on the front and back, the inner edge dark off and rainbow on
    ring = cv.mask & (keymap == 'ring')
    r = np.hypot(x - CX, y - CY)
    faceon = np.abs(n[..., 2]) > 0.5
    inner = ring & faceon & (r < R_IN + 0.95)   # the innermost pixel all round
    lining = ring & ~faceon & (r < R_IN + 0.9) & (np.abs(z - CZ) < 2.5)
    keymap[ring] = 'copper'
    steps[ring & faceon & (r > R_OUT - 0.8)] += 1
    steps[ring & ~faceon & (n[..., 1] > 0.5)] += 1
    steps[ring & ~faceon & (n[..., 1] < -0.5)] -= 1
    cop = cv.mask & (keymap == 'copper') & ~ring
    steps[cop & side] += vp.form_steps(cv, axis_n, levels=2, face_weight=0.4, light=LIGHT)[cop & side]
    steps[cop & up] += 1
    if on:
        ang = (np.degrees(np.arctan2(x - CX, y - CY)) + 360.0) % 360.0
        band = np.clip((ang / 360.0 * len(RAINBOW)).astype(int), 0, len(RAINBOW) - 1)
        for i in range(len(RAINBOW)):
            keymap[inner & (band == i)] = f'rb{i}'
        keymap[lining] = 'rb0'   # the hole's lining glows too
    else:
        keymap[inner] = 'inner_off'
    # the ball: one smooth sphere whatever face a texel sits on
    ball = cv.mask & (keymap == 'ball')
    keymap[ball] = 'ball_on' if on else 'ball_off'
    sph = vp.sphere_normals(cv, (CX, CY, CZ))
    steps[ball] += vp.form_steps(cv, sph, levels=3, face_weight=0.15, light=LIGHT)[ball]
    if on:
        steps[ball] += 1
    extra = {k: steps for k in ('stone', 'trim', 'copper', 'ball_on', 'ball_off')}
    return keymap, extra


def highlight(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, on: bool):
    """A soft highlight up and to the left on the ball, toward the light."""
    key = 'ball_on' if on else 'ball_off'
    m = cv.mask & (keymap == key)
    d = cv.pos - np.array([CX, CY, CZ])
    d = d / np.maximum(np.linalg.norm(d, axis=-1, keepdims=True), 1e-6)
    cv.fill(vp.rgb(MATS[key].extra[0]), m & ((d @ LIGHT) > 0.9))


def bake(on: bool, seed: int = 611):
    model = white()
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda rr: ELEMENTS[rr.cube.idx][1])
    keymap, extra = design(cv, keymap, on, seed)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=extra)
    vp.finish(cv, keymap, seed, mats=MATS)
    highlight(cv, keymap, on)
    name = 'portal_switch_' + ('on' if on else 'off')
    out = sb.write_uvs_back_to_model(model, rects, W, H, 'mcslime:block/' + name, removed)
    out['textures'] = {'0': 'mcslime:block/' + name, 'particle': 'mcslime:block/' + name}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#0'
    sb.render_preview(cv, PREVIEW / f'{name}.png', f'{name} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(8, 12, 8), span=28, px_per_unit=10)
    print(name, 'elements', len(ELEMENTS), 'faces', len(rects), 'atlas', W, H, 'culled', removed)
    return name, out, cv.to_image()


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
    for on in (False, True):
        name, model, img = bake(on)
        write(RES / f'models/block/{name}.json', model)
        write(RES / f'textures/block/{name}.png', img)


if __name__ == '__main__':
    main()
