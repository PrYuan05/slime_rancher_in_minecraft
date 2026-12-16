"""輻射投射器、光源、光球照 SR2 的模型資料重做（2026-12-12；使用者：「把它正確修改這兩個的物品」、「光球 也要改」、
「投射器 光源 光球 請再次對模型與貼圖資料」）。

依據：sr2_resource/Assets/Mesh 的 energyBeam_* 網格（顏色：投射器用頂點色，迷宮機關用 PrismaGadgetsGradient）、
Fabricator 的投射器圖示、遊戲內截圖。對照圖：docs/collab/models_review/prisma_beam/sr2_reference.png
（算繪腳本 docs/art_spec_v7/models/render_sr2_beam_devices.py）。

- 輻射投射器 energyBeam_gadget（1.68×2.44×2.33 m）：深色圓底座、灰柱、白色 U 形支架，支架夾住一根橫軸；
  軸的一端是玻璃球（裡面一顆發光的燈泡＝光射出去的那端），另一端是大碟子，碟背是深色＋橘色的同心圓靶。
  正面（北＝FACING）是玻璃球，碟子在南。SR2 前後 2.3 m；模型前後 22 px（約 1.38 格），碟子伸出方塊南面。
- 光源 energyBeam_emitter（2.35×2.55×2.26 m）：深紫色八角台座，上面一個青色的三角形頭（尖朝上），
  正面、背面各一片深藍色的圓鏡片（正面發光、光束從這裡射出），鏡片外圈是金框；台座頂一圈金邊。
- 光球 energyBeam_receiver（1.43×2.32×1.41 m）：深紫色往上收的台座、青色頸環、上面一顆大玻璃球（直徑約 1.2 m）；
  台座側面是青色框裡的金色三角形（wiki：光要射到「發光的三角形按鈕」）。光球沒有朝向，四面都有三角形。
  沒照到光：淡藍玻璃、三角形暗金；照到光（activated）：玻璃球發黃光、三角形亮金。

都是兩格高的 Prisma 機關（TallPrismaDevice），光束在上半格 y≈8（模型 y≈24），所以玻璃球、鏡片、光球的中心都在 y=24。
比例約 13 px／m（兩格＝2.4 m 左右），水平方向壓進一格。
工法 H（tools/ssbrush_baker.py）：白模 → 剔除被貼死的面 → 零重疊 UV（16 texel／格）→ 世界座標著色＋虛擬相機筆刷。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/build_sr2_projector_source.py [--dry-run]
預覽：build/previews/sr2_projector_source/。覆寫前備份到 .texture_backups/2026-12-12_sr2_projector_source/。
光球兩個狀態（light_orb_off／light_orb_on）幾何相同、各一張貼圖；舊的 light_orb.png（＋動畫靶心）不再使用。
光源的鏡片不再用動畫貼圖 prisma_lens（一起打包）。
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
import build_tall_prisma as tp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/sr2_projector_source'
BACKUP = ROOT / '.texture_backups/2026-12-12_sr2_projector_source'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

# 材質（同一種材質在三個模型上用同一條色階）
vp.MATS.update({
    'shell': vp.Mat('#e3e6ee', 0.055, up=0.12, down=0.12, n=7),                 # 投射器支架的白
    'metal': vp.Mat('#8b91a3', 0.07, up=0.15, down=0.15),                        # 投射器的灰柱、軸套
    'base': vp.Mat('#3c3f4d', 0.07, up=0.15, down=0.15),                         # 投射器的深色底座
    'lens': vp.Mat('#262a66', 0.07, rim=False, up=0.0, down=0.0, ground=False, n=7, extra=['#8f86f2', '#fff1c8', '#ffc86a']),
    'target': vp.Mat('#202436', 0.05, rim=False, up=0.0, down=0.0, ground=False, extra=['#f0a040', '#ffd08a']),
    'pdark': vp.Mat('#3b3466', 0.075, up=0.15, down=0.15),                       # 迷宮機關的深紫台座
    'cyan': vp.Mat('#25c4cf', 0.07, rim=False, up=0.12, down=0.12, extra=['#8af4f7']),   # 迷宮機關的青色框（不畫箱形邊框，疊起來的三角形才不會一層層）
})
# 光球兩個狀態的玻璃與三角形（on＝照到光）
ORB_MATS = {
    'off': {'glass': vp.Mat('#a3cbe4', 0.06, rim=False, up=0.0, down=0.0, ground=False, n=7, extra=['#f2fbff']),
            'tri': vp.Mat('#a8803a', 0.06, rim=False, up=0.0, down=0.0, ground=False, extra=['#c99b48'])},
    'on': {'glass': vp.Mat('#f7cf4a', 0.06, rim=False, up=0.0, down=0.0, ground=False, n=7, extra=['#fff7cf', '#ffe98a']),
           'tri': vp.Mat('#ffc23a', 0.06, rim=False, up=0.0, down=0.0, ground=False, extra=['#fff0a8'])},
}

oct_ = tp.octagon_xz
DISC14 = [(4, 17, 12, 31), (2, 19, 14, 29), (1, 21, 15, 27), (3, 18, 13, 30)]   # 直徑 14 的圓（中心 8, 24）


def ys_xs(cv):
    return cv.pos[..., 0], cv.pos[..., 1], cv.pos[..., 2]


# ------------------------------------------------------------------ 投射器（像素座標；北＝玻璃球＝光射出去的方向）
PROJECTOR = [
    (3, 0, 1, 13, 3, 15, 'base'), (1, 0, 3, 15, 3, 13, 'base'), (2, 0, 2, 14, 3, 14, 'base'),   # 圓底座
    (4, 3, 4, 12, 4, 12, 'base'),
    (6, 4, 6, 10, 12, 10, 'metal'), (5, 11, 5, 11, 13, 11, 'metal'),                         # 灰柱＋柱頂環
    (4, 13, 6, 12, 15, 11, 'shell'),                                                         # U 形支架：底
    (3, 15, 6, 5, 28, 11, 'shell'), (11, 15, 6, 13, 28, 11, 'shell'),                         # U 形支架：兩側
    (2, 22, 7, 3, 26, 10, 'metal'), (13, 22, 7, 14, 26, 10, 'metal'),                         # 軸心蓋
    (5, 20, 5, 11, 28, 17, 'shell'), (6, 19, 5, 10, 29, 17, 'shell'),                         # 橫軸的筒身（往後拉長）
    # 玻璃球（中心 8, 24, 2.5），裡面一顆發光的燈泡（畫在玻璃上）
    (5, 21, 0, 11, 27, 5, 'lens'), (4, 22, 1, 12, 26, 4, 'lens'), (6, 20, 1, 10, 28, 4, 'lens'),
    # 碟子：細頸＋直徑 14 的碟盤，碟背（南）是靶。使用者：「後端有一點太短了，大概會寬超過 1.35 格」→
    # 筒身拉到 z=17、細頸 17~20、碟盤 20~22，前後共 22 px（約 1.38 格），碟子伸出方塊南面 6 px。
    (6, 22, 17, 10, 26, 20, 'metal'),
    *[(x1, y1, 20, x2, y2, 22, 'shell', {'south': 'target'}) for x1, y1, x2, y2 in DISC14],
]


def projector_steps(cv, keymap):
    x, y, z = ys_xs(cv)
    ball = vp.form_steps(cv, vp.sphere_normals(cv, (8.0, 24.0, 2.5)), levels=2, face_weight=0.1)
    hub = cv.pos - np.array([8.0, 24.0, 0.0])
    hub[..., 2] = 0.0                                     # 橫軸沿 z：圓柱
    col = cv.pos - np.array([8.0, 0.0, 8.0])
    col[..., 1] = 0.0                                     # 灰柱沿 y
    disc = cv.pos - np.array([8.0, 24.0, 21.0])
    disc[..., 2] *= 0.4
    shell = np.where((z[..., None] >= 19.5), disc, hub)
    return {'lens': ball, 'shell': vp.form_steps(cv, shell, levels=2, face_weight=0.4),
            'metal': vp.form_steps(cv, np.where((y[..., None] < 14), col, hub), levels=1, face_weight=0.4),
            'base': vp.form_steps(cv, cv.pos - np.array([8.0, -6.0, 8.0]), levels=1, face_weight=0.5)}


def projector_extra(cv, keymap):
    x, y, z = ys_xs(cv)
    lens = cv.mask & (keymap == 'lens')
    # 玻璃球裡的燈泡：從正面與兩側看都在球心，橘白色；左上一點反光
    for eye in ((0, 0, -1), (-1, 0, 0), (1, 0, 0), (0, 1, 0)):
        cv.screen_space_brush(eye, (8, 24, 2.5), (0, 0), (0, 0), 2.6, vp.rgb('#ffc86a'), opacity=0.9, hardness=0.4, where=lens)
        cv.screen_space_brush(eye, (8, 24, 2.5), (0, 0), (0, 0), 1.3, vp.rgb('#fff1c8'), opacity=0.95, hardness=0.6, where=lens)
    cv.screen_space_brush((-1, 1, -1), (8, 24, 2.5), (-1.8, 1.8), (-1.8, 1.8), 0.8, vp.rgb('#8f86f2'), opacity=0.9,
                          hardness=0.9, where=lens)
    # 碟背的靶：深色與橘色的同心圓（中心 8, 24）
    tgt = cv.mask & (keymap == 'target')
    r = np.hypot(np.floor(x) + 0.5 - 8.0, np.floor(y) + 0.5 - 24.0)
    cv.fill(vp.rgb('#202436'), where=tgt)
    cv.fill(vp.rgb('#f0a040'), where=tgt & (((r >= 1.6) & (r < 2.8)) | ((r >= 4.2) & (r < 5.4))))
    cv.fill(vp.rgb('#ffd08a'), where=tgt & (r < 1.0))
    # 白色支架正面從左上 45° 一道柔和的高光
    cv.screen_space_brush((-1, 0.4, -1), (8, 22, 8), (-1.5, -8), (-1.5, 8), 0.9, (1.0, 1.0, 1.0), opacity=0.3,
                          hardness=0.5, where=keymap == 'shell')


# ------------------------------------------------------------------ 光源（北＝正面鏡片＝光射出去的方向）
TRI_ROWS = [(13, 16, 1, 15), (16, 19, 2, 14), (19, 22, 3, 13), (22, 25, 4, 12), (25, 28, 5, 11), (28, 30, 6, 10), (30, 32, 7, 9)]
LIGHT_SOURCE = [
    *oct_(1, 15, 1, 15, 0, 11, 'pdark', cut=3),                                  # 深紫八角台座
    *oct_(2, 14, 2, 14, 11, 13, 'brass', cut=3),                                 # 台座頂的金邊
    *[(x1, y1, 3, x2, y2, 13, 'cyan') for y1, y2, x1, x2 in TRI_ROWS],           # 青色三角形頭（尖朝上）
    (5, 20, 2, 11, 26, 3, 'cyan', {'north': 'lens'}), (5, 20, 13, 11, 26, 14, 'cyan', {'south': 'lens'}),   # 前後鏡片
]
LIGHT_SOURCE_LENS_C = (8.0, 23.0)


def tri_half(y):
    """三角形頭在高度 y 的半寬（y=13 → 7，y=32 → 1）。"""
    return 7.0 - (y - 13.0) * (6.0 / 19.0)


def source_pre(cv, keymap):
    keymap = keymap.copy()
    x, y, z = ys_xs(cv)
    fx, fy = np.floor(x) + 0.5, np.floor(y) + 0.5
    # 鏡片：6×6 的面只留圓（角改回青色框）
    lens = cv.mask & (keymap == 'lens')
    keymap[lens & (np.hypot(fx - LIGHT_SOURCE_LENS_C[0], fy - LIGHT_SOURCE_LENS_C[1]) > 2.4)] = 'brass'   # 鏡片的金框
    return keymap


def source_steps(cv, keymap):
    lens = cv.pos - np.array([8.0, 23.0, 8.0])
    lens[..., 2] = np.sign(lens[..., 2]) * 5.0
    return {'lens': vp.form_steps(cv, lens, levels=2, face_weight=0.0),
            'pdark': vp.form_steps(cv, cv.pos - np.array([8.0, -4.0, 8.0]), levels=1, face_weight=0.5)}


def source_extra(cv, keymap):
    lens = cv.mask & (keymap == 'lens')
    for eye in ((0, 0, -1), (0, 0, 1)):
        cv.screen_space_brush(eye, (8, 23, 8), (0, 0), (0, 0), 1.8, vp.rgb('#ffc86a'), opacity=0.9, hardness=0.4, where=lens)
        cv.screen_space_brush(eye, (8, 23, 8), (0, 0), (0, 0), 0.9, vp.rgb('#fff1c8'), opacity=0.95, hardness=0.6, where=lens)
        cv.screen_space_brush(eye, (8, 23, 8), (-1.6, 1.6), (-1.6, 1.6), 0.7, vp.rgb('#8f86f2'), opacity=0.9,
                              hardness=0.9, where=lens)


# ------------------------------------------------------------------ 光球（沒有朝向，四面都有三角形）
LIGHT_ORB = [
    *oct_(2, 14, 2, 14, 0, 4, 'pdark', cut=3),                                   # 往上收的深紫台座
    *oct_(3, 13, 3, 13, 4, 9, 'pdark', cut=2),
    *oct_(4, 12, 4, 12, 9, 13, 'pdark', cut=2),
    # 四面的三角形面板（青框＋金三角）
    (4, 3, 2, 12, 10, 3, 'pdark', {'north': 'tri'}), (4, 3, 13, 12, 10, 14, 'pdark', {'south': 'tri'}),
    (2, 3, 4, 3, 10, 12, 'pdark', {'west': 'tri'}), (13, 3, 4, 14, 10, 12, 'pdark', {'east': 'tri'}),
    *oct_(3, 13, 3, 13, 13, 16, 'cyan', cut=2),                                  # 青色頸環
    # 大玻璃球：中心 (8, 24, 8)，直徑 14
    (2, 19, 3, 14, 29, 13, 'glass'), (3, 18, 2, 13, 30, 14, 'glass'),
    (1, 21, 5, 15, 27, 11, 'glass'), (5, 20, 1, 11, 28, 15, 'glass'),
    (5, 16, 5, 11, 32, 11, 'glass'), (4, 17, 4, 12, 31, 12, 'glass'),
]


def _across(cv):
    """面板上的橫向座標：南北面用 x，東西面用 z。"""
    return np.where(np.abs(cv.nrm[..., 2]) > 0.5, cv.pos[..., 0], cv.pos[..., 2])


def _tri_d(cv):
    """離三角形（底 y=3.5 寬 8、頂 y=9.5）邊緣的距離；> 0 在裡面。"""
    h, y = np.floor(_across(cv)) + 0.5, np.floor(cv.pos[..., 1]) + 0.5
    return np.minimum((9.6 - y) * 0.66 - np.abs(h - 8.0), y - 3.0)


def orb_pre(cv, keymap):
    keymap = keymap.copy()
    m = cv.mask & (keymap == 'tri')
    d = _tri_d(cv)
    keymap[m & (d <= 0)] = 'pdark'
    keymap[m & (d > 0) & (d <= 1.0)] = 'cyan'       # 青色三角框
    return keymap


def orb_steps(cv, keymap):
    return {'glass': vp.form_steps(cv, vp.sphere_normals(cv, (8.0, 24.0, 8.0)), levels=2, face_weight=0.1),
            'pdark': vp.form_steps(cv, cv.pos - np.array([8.0, -4.0, 8.0]), levels=1, face_weight=0.5)}


def orb_extra(state):
    mats = ORB_MATS[state]

    def extra(cv, keymap):
        glass = cv.mask & (keymap == 'glass')
        hi = mats['glass'].extra
        if state == 'on':          # 發光：從各方向看，中心一團亮黃
            for eye in ((0, 0, -1), (-1, 0, 0), (1, 0, 0), (0, 0, 1), (0, 1, 0)):
                cv.screen_space_brush(eye, (8, 24, 8), (0, 0), (0, 0), 5.0, vp.rgb(hi[1]), opacity=0.7, hardness=0.2, where=glass)
                cv.screen_space_brush(eye, (8, 24, 8), (0, 0), (0, 0), 2.6, vp.rgb(hi[0]), opacity=0.8, hardness=0.3, where=glass)
        cv.screen_space_brush((-1, 1, -1), (8, 24, 8), (-2.5, 3.0), (-2.5, 3.0), 1.1, vp.rgb(hi[0]), opacity=0.9,
                              hardness=0.9, where=glass)
        tri = cv.mask & (keymap == 'tri')
        d = _tri_d(cv)
        cv.fill(vp.rgb(mats['tri'].base), where=tri)
        cv.fill(vp.rgb(mats['tri'].extra[0]), where=tri & (d > 2.0))     # 三角形的芯亮一階
    return extra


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


def build(name, specs, seed, pre, steps_fn, extra):
    model, cubes, removed, rects, W, H, cv = tp.bake(name, specs, seed, extra=extra, pre=pre, steps_fn=steps_fn)
    m = tp.finish(cv, None, model, rects, W, H, name, removed, {})
    m['display'] = tp.DISPLAY_TALL
    sb.render_preview(cv, PREVIEW / f'{name}.png', f'{name} {W}x{H} faces={len(rects)} culled={len(removed)}',
                      center=(8, 16, 8), span=40, px_per_unit=6)
    return m, cv.to_image()


def main():
    PREVIEW.mkdir(parents=True, exist_ok=True)
    out = {}
    m, img = build('radiant_projector', PROJECTOR, 11, None, projector_steps, projector_extra)
    out['models/block/radiant_projector.json'] = m
    out['textures/block/radiant_projector.png'] = img
    m, img = build('light_source', LIGHT_SOURCE, 29, source_pre, source_steps, source_extra)
    out['models/block/light_source.json'] = m
    out['textures/block/light_source.png'] = img
    for state in ('off', 'on'):
        vp.MATS.update(ORB_MATS[state])
        m, img = build(f'light_orb_{state}', LIGHT_ORB, 23, orb_pre, orb_steps, orb_extra(state))
        out[f'models/block/light_orb_{state}.json'] = m
        out[f'textures/block/light_orb_{state}.png'] = img
    for rel, data in out.items():
        write(RES / rel, data)
        print('寫入' if not DRY else '（試跑）', rel)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
