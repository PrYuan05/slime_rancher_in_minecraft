"""兩格高的 Prisma 機關（2026-12-09，使用者：「照資源點做兩格」；大小依據見 docs/art_spec_v7/audit/size_table.md）。

工法 H（tools/ssbrush_baker.py）：白模 → 剔除被貼死的面 → 零重疊 UV 打包（16 texel／格）→ 用世界座標著色＋虛擬相機筆刷 → 6 視角預覽。
SR2 尺寸（×0.9 換成格）：投射器 1.7×2.4 m → 2 格；光球 1.75×2.0 m → 2 格；和諧鐘 2.0×3.3 m → 2 格（上限）。

- 輻射投射器：八角底座＋發光環、石柱、後方的鏡筒、14 px 圓鏡盤（中心 y=24，對準光束高度：上半格 +0.55）。
- 光球：底座、細柱、靶心球在上半格（中心 y=25）。靶心面沿用動畫貼圖 prisma_bullseye_off/on（不打包）。
- 和諧鐘：照 SR2 的 gadgetHarmonizer——三腳底座、短柱；C 形環＋發光球＋兩根尖角由 HarmonizerRenderer 畫（會轉）。
  物品模型把環和球也放進去（用 16×16 零件貼圖 prisma_brass、prisma_orb_<色>_on）。

投射器、光球、光源從 2026-12-24 起改由 docs/art_spec_v7/labyrinth/build_beam_devices.py 產生；這裡的三段只是舊紀錄，
重跑會寫出已經沒人用的舊檔。現在只有和諧鐘還靠這支。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/build_tall_prisma.py [--dry-run]
輸出：模型、blockstate、貼圖寫進 src/main/resources/assets/mcslime（覆寫前備份），預覽圖在 build/previews/tall_prisma/。
"""
from __future__ import annotations

import colorsys
import copy
import json
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
import ssbrush_baker as sb  # noqa: E402
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
TEX = RES / 'textures/block'
PREVIEW = ROOT / 'build/previews/tall_prisma'
BACKUP = ROOT / '.texture_backups/2026-12-09_tall_prisma'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

HARMONIZER_COLORS = {'gold': '#f5c22e', 'blue': '#3f8cff', 'red': '#f04a3e', 'violet': '#b060f0', 'emerald': '#2fd483'}
SYMBOLS = {   # 和諧鐘球上的符號：翠綠＝葉、藍＝水滴、紅＝火、紫＝月、金＝雙子（同第三批）
    'emerald': ['...##...', '..####..', '.##.###.', '..##.#..', '...#....'],
    'blue': ['...#....', '..###...', '.#####..', '.##.##..', '..###...'],
    'red': ['..#..#..', '..##.##.', '.######.', '.##..##.', '..####..'],
    'violet': ['..###...', '.##.....', '.##.....', '.##.....', '..###...'],
    'gold': ['.##..##.', '#..##..#', '#..##..#', '#..##..#', '.##..##.'],
}


def rgb(hx):
    hx = hx.lstrip('#')
    return tuple(int(hx[i:i + 2], 16) / 255 for i in (0, 2, 4))


# 材質色階在 vanilla_paint.MATS（同一種材質在每個模型上用同一條色階）


def octagon_xz(x1, x2, z1, z2, y1, y2, key, cut=2):
    return [(x1 + cut, y1, z1, x2 - cut, y2, z2, key), (x1, y1, z1 + cut, x2, y2, z2 - cut, key)]


# ------------------------------------------------------------------ 白模（像素座標，朝北）
_DISC = [(4, 17, 12, 31), (2, 19, 14, 29), (1, 21, 15, 27), (3, 18, 13, 30)]   # 直徑 14 的圓
PROJECTOR = [
    *octagon_xz(2, 14, 2, 14, 0, 2, 'dark'),
    (3, 0, 3, 13, 2, 13, 'dark'),
    *octagon_xz(3, 13, 3, 13, 2, 3, 'glow'),
    (6, 3, 6, 10, 13, 10, 'stone'),
    (5, 12, 5, 11, 14, 11, 'brass'),
    (5, 14, 7, 11, 20, 14, 'stone'),          # 鏡筒（在鏡盤後方）
    (6, 15, 14, 10, 19, 15, 'brass'),         # 鏡筒後蓋
    (4, 16, 9, 5, 18, 12, 'brass'), (11, 16, 9, 12, 18, 12, 'brass'),
    # 鏡盤：正面（北）是鏡面，其餘是金框；中心 (8, 24)
    *[(x1, y1, 5, x2, y2, 6, 'brass', {'north': 'mirror'}) for x1, y1, x2, y2 in _DISC],
    *[(x1, y1, 6, x2, y2, 7, 'brass') for x1, y1, x2, y2 in _DISC],
]

_EYE_SIDES = {f: 'eye' for f in ('north', 'south', 'east', 'west')}
ORB = [
    *octagon_xz(3, 13, 3, 13, 0, 2, 'stone'),
    *octagon_xz(4, 12, 4, 12, 2, 3, 'brass'),
    (7, 3, 7, 9, 18, 9, 'brass'),
    (6, 17, 6, 10, 19, 10, 'dark'),
    # 靶心球：中心 (8, 25, 8)；四個側面是動畫靶心
    (4, 20, 3, 12, 30, 13, 'ball', _EYE_SIDES),
    (3, 21, 4, 13, 29, 12, 'ball', _EYE_SIDES),
    (4, 19, 4, 12, 31, 12, 'ball'),
]
# 靶心貼圖的中心在 (7.5, 5.5)：各尺寸的側面用整數 UV 對準
EYE_UV = {(8, 10): [4, 1, 12, 11], (10, 10): [3, 1, 13, 11], (10, 8): [3, 2, 13, 10], (8, 8): [4, 2, 12, 10]}

# 光源（立式發射器，SR2 energyBeamEmitter；使用者 2026-12-09：「光源改站立」）：
# 八角底座＋發光環、石柱、上半格的鏡箱；鏡片朝北（=FACING），中心 y=24 對準光束。鏡片用動畫貼圖 prisma_lens（不打包）。
LIGHT_SOURCE = [
    *octagon_xz(1, 15, 1, 15, 0, 3, 'dark'),
    *octagon_xz(2, 14, 2, 14, 3, 4, 'glow'),
    (4, 4, 4, 12, 14, 12, 'stone'),
    (3, 8, 3, 13, 10, 13, 'brass'),
    (3, 14, 4, 13, 16, 14, 'brass'),
    (3, 16, 5, 13, 28, 14, 'stone'),          # 鏡箱
    (3, 19, 3, 5, 29, 5, 'brass'), (11, 19, 3, 13, 29, 5, 'brass'),   # 鏡框
    (5, 19, 3, 11, 21, 5, 'brass'), (5, 27, 3, 11, 29, 5, 'brass'),
    (5, 21, 4, 11, 27, 5, 'dark', {'north': 'lens'}),                  # 鏡片
    (2, 17, 7, 3, 27, 12, 'brass'), (13, 17, 7, 14, 27, 12, 'brass'),  # 兩側散熱鰭
    (5, 18, 14, 11, 26, 15, 'dark'),          # 背後的通風口
    (5, 28, 5, 11, 30, 12, 'dark'),
    (7, 30, 7, 9, 32, 10, 'glow'),            # 頂上的小晶體
]

HARMONIZER_BASE = [
    *octagon_xz(3, 13, 3, 13, 1, 3, 'dark'),
    (3, 0, 7, 5, 1, 9, 'brass'), (11, 0, 7, 13, 1, 9, 'brass'),
    (7, 0, 3, 9, 1, 5, 'brass'), (7, 0, 11, 9, 1, 13, 'brass'),
    (5, 3, 5, 11, 5, 11, 'stone'),
    (7, 5, 7, 9, 12, 9, 'brass'),
    (6, 11, 6, 10, 13, 10, 'dark'),
]
# 會轉的部分（HarmonizerRenderer 畫，Java 端的常數要和這裡一致）
HARMONIZER_RING = [
    (3, 13, 7, 13, 15, 9), (2, 14, 7, 3, 16, 9), (13, 14, 7, 14, 16, 9),
    (1, 15, 7, 3, 27, 9), (13, 15, 7, 15, 27, 9),
    (2, 27, 7, 4, 29, 9), (12, 27, 7, 14, 29, 9),
    (3, 29, 7, 5, 32, 9), (11, 29, 7, 13, 32, 9),
]
HARMONIZER_SPHERE = [(4, 17, 5, 12, 25, 11), (3, 18, 6, 13, 24, 10), (5, 18, 4, 11, 24, 12), (5, 16, 6, 11, 26, 10)]

DISPLAY_TALL = {
    'gui': {'rotation': [30, 225, 0], 'translation': [0, -3.5, 0], 'scale': [0.4, 0.4, 0.4]},
    'ground': {'translation': [0, 2, 0], 'scale': [0.2, 0.2, 0.2]},
    'fixed': {'translation': [0, -4, 0], 'scale': [0.4, 0.4, 0.4]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 1.5, 1.5], 'scale': [0.3, 0.3, 0.3]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, -1, 0], 'scale': [0.3, 0.3, 0.3]},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, -1, 0], 'scale': [0.3, 0.3, 0.3]},
}


def element(spec):
    x1, y1, z1, x2, y2, z2, key = spec[:7]
    over = spec[7] if len(spec) > 7 else {}
    faces = {f: {'texture': '#' + over.get(f, key)} for f in sb.FACES}
    return {'from': [x1, y1, z1], 'to': [x2, y2, z2], 'faces': faces}


def white_model(specs):
    return {'parent': 'minecraft:block/block', 'elements': [element(s) for s in specs]}


# ------------------------------------------------------------------ 著色
def paint(cv: sb.ScreenSpaceCanvas, specs, seed: int, pre=None, steps_fn=None):
    key_of = {}
    for i, s in enumerate(specs):
        over = s[7] if len(s) > 7 else {}
        key_of[i] = (s[6], over)
    fid_key = np.full(len(cv.rects), '', dtype=object)
    for rid, r in enumerate(cv.rects):
        base, over = key_of[r.cube.idx]
        fid_key[rid] = over.get(r.face, base)
    keymap = np.where(cv.face_id >= 0, fid_key[np.maximum(cv.face_id, 0)], '')
    if pre:
        keymap = pre(cv, keymap)
    vp.paint(cv, keymap, seed, extra_steps=steps_fn(cv, keymap) if steps_fn else None)
    return keymap


def brass_sheen(cv, keymap):
    """黃銅：沿長軸的異向性亮帶（從 45° 兩側各刷一道）。"""
    m = keymap == 'brass'
    for eye, x in (((1, 0.35, -1), 2.5), ((-1, 0.35, -1), -2.5)):
        cv.screen_space_brush(eye, (8, 16, 8), (x, -16), (x, 16), 1.1, (1.0, 0.92, 0.62), opacity=0.45, hardness=0.6, where=m)


def finish(cv, path_png, model, rects, W, H, name, removed, skipped_tex: dict):
    out = sb.write_uvs_back_to_model(model, rects, W, H, B + name, removed)
    out['textures'].update(skipped_tex)
    out['textures']['particle'] = B + name
    return out


def bake(name, specs, seed, extra=None, skip=frozenset(), pre=None, steps_fn=None):
    model = white_model(specs)
    cubes = sb.parse_mc_model(model, skip_textures={'#' + s for s in skip})
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = paint(cv, specs, seed, pre, steps_fn)
    brass_sheen(cv, keymap)
    if extra:
        extra(cv, keymap)
    vp.finish(cv, keymap, seed)
    return model, cubes, removed, rects, W, H, cv


def _in_disc(x, y):
    out = np.zeros(np.shape(x), bool)
    for x1, y1, x2, y2 in _DISC:
        out |= (x >= x1) & (x < x2) & (y >= y1) & (y < y2)
    return out


def _mirror_rings(cv, keymap):
    """鏡面最外一圈、往內第二圈（照鏡盤的形狀算）。"""
    m = cv.mask & (keymap == 'mirror')
    tx, ty = np.floor(cv.pos[..., 0]), np.floor(cv.pos[..., 1])
    near = lambda d: np.any([~_in_disc(tx + dx, ty + dy) for dx, dy in d], axis=0)
    ring1 = m & near([(1, 0), (-1, 0), (0, 1), (0, -1)])
    ring2 = m & ~ring1 & near([(2, 0), (-2, 0), (0, 2), (0, -2), (1, 1), (1, -1), (-1, 1), (-1, -1)])
    return ring1, ring2


def mirror_bezel(cv, keymap):
    """使用者 2026-12-09：「鏡面與後面的金色的連接過於僵硬，應該要有過渡」。
    鏡面最外一圈改成金框（鏡框包住鏡面），第二圈是框投在鏡面上的陰影（見 projector_steps）。"""
    ring1, _ = _mirror_rings(cv, keymap)
    keymap = keymap.copy()
    keymap[ring1] = 'bezel'
    return keymap


def projector_steps(cv, keymap):
    _, ring2 = _mirror_rings(cv, keymap)
    # 鏡面：像微凸的鏡片，左上亮、右下暗；貼著金框的一圈暗一階
    dome = cv.pos - np.array([8.0, 24.0, 5.0])
    dome[..., 2] = -6.0
    mirror = vp.form_steps(cv, dome, levels=1, face_weight=0.0) - ring2.astype(np.int32)
    # 鏡盤的金色：當成圓盤的邊（徑向）＋框面 +1
    disc = cv.pos - np.array([8.0, 24.0, 6.0])
    disc[..., 2] *= 0.5
    brass = vp.form_steps(cv, disc, levels=2, face_weight=0.5)
    return {'mirror': mirror, 'brass': brass, 'bezel': vp.form_steps(cv, disc, levels=1, face_weight=0.5) + 1}


def mirror_streaks(cv, keymap):
    m = keymap == 'mirror'
    for off in (-3.0, 1.5):   # SR2 鏡盤上的兩道斜白條紋（從正面刷）
        cv.screen_space_brush((0, 0, -1), (8, 24, 6), (off - 4, -4 + off), (off + 4, 4 + off), 0.9,
                              (0.96, 1.0, 1.0), opacity=0.8, hardness=0.7, where=m)
    cv.screen_space_brush((0, 0, -1), (8, 24, 6), (0, 0), (0, 0), 6.5, (0.55, 0.82, 0.9), opacity=0.25, hardness=0.1, where=m)


def glow_ring(cv, keymap):
    m = keymap == 'glow'
    cv.fill((0.62, 0.95, 1.0), where=m & ((np.floor(cv.pos[..., 0]) + np.floor(cv.pos[..., 2])) % 3 == 0))


# ------------------------------------------------------------------ 和諧鐘會轉的環＋球（BER 零件，工法 H）
def symbol_image(color: str, on: bool) -> Image.Image:
    h, s, v = colorsys.rgb_to_hsv(*rgb(HARMONIZER_COLORS[color]))
    hi = colorsys.hsv_to_rgb((h + 0.04) % 1, 0.25, 0.98 if on else 0.8)
    rows = SYMBOLS[color]
    im = Image.new('RGBA', (len(rows[0]), len(rows)))
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch == '#':
                im.putpixel((i, j), tuple(round(c * 255) for c in hi) + (255,))
    return im


def bake_spin(color: str, state: str):
    """環（黃銅）＋球（該色）打包成一張貼圖；5 色 × on／off 的幾何相同，UV 排法也相同。"""
    on = state == 'on'
    specs = [(*b, 'brass') for b in HARMONIZER_RING] + [(*b, 'orb') for b in HARMONIZER_SPHERE]
    model = white_model(specs)
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = paint(cv, specs, 51)
    orb = cv.mask & (keymap == 'orb')
    h, s, v = colorsys.rgb_to_hsv(*rgb(HARMONIZER_COLORS[color]))
    base = colorsys.hsv_to_rgb(h, s * (0.85 if on else 0.6), 0.9 if on else 0.5)
    sym_rgb = colorsys.hsv_to_rgb((h + 0.04) % 1, 0.25, 0.98 if on else 0.78)
    shine = (0.97, 0.98, 1.0) if on else (0.78, 0.8, 0.84)
    orb_mat = vp.Mat('#%02x%02x%02x' % tuple(round(c * 255) for c in base), 0.07, rim=False, ground=False,
                     up=0.06, down=0.06, n=7, extra=['#%02x%02x%02x' % tuple(round(c * 255) for c in sym_rgb),
                                                      '#%02x%02x%02x' % tuple(round(c * 255) for c in shine)])
    mats = {'orb': orb_mat, 'brass': vp.MATS['brass']}
    # 使用者 2026-12-09：「太平坦」→ 球用球面假法線、環用圓管假法線做立體明暗（7 階色階裡的階數）
    orb_steps = vp.form_steps(cv, vp.sphere_normals(cv, (8.0, 21.0, 8.0)), levels=3, face_weight=0.15)
    rxy = cv.pos[..., :2] - np.array([8.0, 22.0])
    centerline = np.concatenate([np.array([8.0, 22.0]) + 6.0 * rxy / np.maximum(np.linalg.norm(rxy, axis=-1, keepdims=True), 1e-6),
                                 np.full(rxy.shape[:-1] + (1,), 8.0)], axis=-1)
    ring_steps = vp.form_steps(cv, cv.pos - centerline, levels=2, face_weight=0.3)
    vp.paint(cv, keymap, 53, mats=mats, extra_steps={'orb': orb_steps, 'brass': ring_steps})
    brass_sheen(cv, keymap)
    sym = symbol_image(color, on)
    for eye in ((0, 0, -1), (0, 0, 1)):           # 正面、背面各投一次符號
        cv.project_image(sym, eye, (8, 21, 8), sym.width / 2, sym.height / 2, where=orb)
    cv.screen_space_brush((-1, 1, -1), (8, 21, 8), (-1.5, 1.5), (-1.5, 1.5), 1.2, shine, opacity=0.9, hardness=0.8, where=orb)
    vp.finish(cv, keymap, len(color), mats={**vp.MATS, **mats})
    m = sb.write_uvs_back_to_model(model, rects, W, H, f'{B}harmonizer_spin_{color}_{state}', removed)
    return m, cv


# ------------------------------------------------------------------ 輸出
def write(path: Path, data):
    if DRY:
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists():
        dst = BACKUP / path.relative_to(RES)
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)
    if hasattr(data, 'save'):
        data.save(path)
    else:
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def fix_eye_uvs(model):
    for el in model['elements']:
        dx, dy, dz = (el['to'][i] - el['from'][i] for i in range(3))
        for f, d in el['faces'].items():
            if d.get('texture') == '#eye':
                w = dx if f in ('north', 'south') else dz
                d['uv'] = EYE_UV[(int(w), int(dy))]


def mod16_uv(frm, to, face):
    """PixelBoxes 的對應（u=x、−x、z、−z mod 16，v=−y mod 16）：物品模型裡的環和球照它給 UV。"""
    x1, y1, z1 = frm
    x2, y2, z2 = to
    if face in ('east', 'west'):
        u0, w = z1 % 16, z2 - z1
    else:
        u0, w = x1 % 16, x2 - x1
    if face in ('up', 'down'):
        v0, h = z1 % 16, z2 - z1
    else:
        v0, h = (-y2) % 16, y2 - y1
    u0, v0 = min(u0, 16 - w), min(v0, 16 - h)   # 物品模型的一面不能跨過貼圖邊界：超出就往回收
    return [u0, v0, u0 + w, v0 + h]


def main():
    PREVIEW.mkdir(parents=True, exist_ok=True)
    out = {}

    # 投射器
    model, cubes, removed, rects, W, H, cv = bake('radiant_projector', PROJECTOR, 11,
                                                  extra=lambda c, k: (mirror_streaks(c, k), glow_ring(c, k)),
                                                  pre=mirror_bezel, steps_fn=projector_steps)
    m = finish(cv, None, model, rects, W, H, 'radiant_projector', removed, {})
    m['display'] = DISPLAY_TALL
    out['models/block/radiant_projector.json'] = m
    out['textures/block/radiant_projector.png'] = cv.to_image()
    sb.render_preview(cv, PREVIEW / 'radiant_projector.png', f'radiant_projector {W}x{H} faces={len(rects)} culled={len(removed)}', center=(8, 16, 8), span=40, px_per_unit=6)

    # 光球（off／on 共用同一張打包貼圖，只換靶心）
    model, cubes, removed, rects, W, H, cv = bake('light_orb', ORB, 23, skip={'eye'})
    base = finish(cv, None, model, rects, W, H, 'light_orb', removed, {})
    fix_eye_uvs(base)
    for st in ('off', 'on'):
        mm = copy.deepcopy(base)
        mm['textures']['eye'] = f'{B}prisma_bullseye_{st}'
        mm['display'] = DISPLAY_TALL
        out[f'models/block/light_orb_{st}.json'] = mm
    out['textures/block/light_orb.png'] = cv.to_image()
    sb.render_preview(cv, PREVIEW / 'light_orb.png', f'light_orb {W}x{H} faces={len(rects)} culled={len(removed)}', center=(8, 16, 8), span=40, px_per_unit=6)

    # 光源
    model, cubes, removed, rects, W, H, cv = bake('light_source', LIGHT_SOURCE, 29, extra=glow_ring, skip={'lens'})
    ls = finish(cv, None, model, rects, W, H, 'light_source', removed, {'lens': f'{B}prisma_lens'})
    for el in ls['elements']:
        for f, d in el['faces'].items():
            if d.get('texture') == '#lens':
                d['uv'] = [5, 5, 11, 11]
    ls['display'] = DISPLAY_TALL
    out['models/block/light_source.json'] = ls
    out['textures/block/light_source.png'] = cv.to_image()
    sb.render_preview(cv, PREVIEW / 'light_source.png', f'light_source {W}x{H} faces={len(rects)} culled={len(removed)}', center=(8, 16, 8), span=40, px_per_unit=6)

    # 和諧鐘：方塊模型只有底座（打包），環＋球給 BER
    model, cubes, removed, rects, W, H, cv = bake('harmonizer_base', HARMONIZER_BASE, 37)
    hb = finish(cv, None, model, rects, W, H, 'harmonizer_base', removed, {})
    out['models/block/harmonizer_base.json'] = hb
    out['textures/block/harmonizer_base.png'] = cv.to_image()
    sb.render_preview(cv, PREVIEW / 'harmonizer_base.png', f'harmonizer_base {W}x{H} faces={len(rects)} culled={len(removed)}', center=(8, 16, 8), span=40, px_per_unit=6)
    for c in HARMONIZER_COLORS:
        out[f'blockstates/harmonizer_{c}.json'] = {'variants': {
            f'active={a},facing={d}': {'model': f'{B}harmonizer_base', **({'y': y} if y else {})}
            for a in ('false', 'true') for d, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270))}}
        spin = None
        for st in ('off', 'on'):
            spin, scv = bake_spin(c, st)
            out[f'textures/block/harmonizer_spin_{c}_{st}.png'] = scv.to_image()
            out[f'textures/block/prisma_orb_{c}_{st}.png'] = None      # 舊的 16×16 球貼圖不再使用
            if c == 'gold' and st == 'on':
                sb.render_preview(scv, PREVIEW / 'harmonizer_spin.png', 'harmonizer_spin (gold on)',
                                  center=(8, 22, 8), span=24, px_per_unit=10)
        n_ring = len(HARMONIZER_RING)
        for part, els in (('harmonizer_ring', spin['elements'][:n_ring]), ('harmonizer_sphere', spin['elements'][n_ring:])):
            out[f'models/part/{part}.json'] = {'textures': {'0': f'{B}harmonizer_spin_gold_on', 'particle': f'{B}harmonizer_spin_gold_on'},
                                               'elements': els}
        item = copy.deepcopy(hb)
        item['textures']['spin'] = f'{B}harmonizer_spin_{c}_on'
        for el in copy.deepcopy(spin['elements']):
            for f in el['faces'].values():
                f['texture'] = '#spin'
            item['elements'].append(el)
        item['display'] = DISPLAY_TALL
        out[f'models/block/harmonizer_{c}_item.json'] = item
    for c in HARMONIZER_COLORS:            # 舊的 off／on 模型不再使用
        for st in ('off', 'on'):
            out[f'models/block/harmonizer_{c}_{st}.json'] = None

    # 上半格（隱形，只有碎屑粒子）
    out['models/block/prisma_upper.json'] = {'textures': {'particle': f'{B}prisma_stone'}}
    out['blockstates/prisma_upper.json'] = {'variants': {'': {'model': f'{B}prisma_upper'}}}

    for rel, data in out.items():
        p = RES / rel
        if data is None:
            if p.exists() and not DRY:
                dst = BACKUP / rel
                dst.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(p, dst)
                p.unlink()
            print('刪除', rel)
            continue
        write(p, data)
        print('寫入' if not DRY else '（試跑）', rel)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
