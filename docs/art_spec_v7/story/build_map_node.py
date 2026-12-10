"""地圖資料節點（map_data_node）石座：工法 H 重做（2026-12-11）。

使用者看了 batch_d_story：「我覺得你的左右兩個的材質…都可以改一下」；審查員：太乾淨、太像現代器物，照 SR2 資料節點改成
古老風化石，金屬改暗金或銅綠，頂端晶體和光柱保持醒目；遺跡會跟著區域換材料，節點本體用中性古石。
使用者補充：「要每一面都不一樣」「要用技能畫」。

上一版（paint_map_node.py）是 5 張 16×16 貼圖貼在每一面，所以每一面都一樣。這一版照材質 skill 工法 H：
  - 幾何不變（MapDataNodeBlock.SHAPE 和 MapDataNodeRenderer 都對得上）：方座、台階、柱身、鑲嵌環、柱頭。
  - tools/ssbrush_baker.py：剔除被蓋住的面，每個看得到的面一塊獨立 UV（零重疊、1 px 間距、16 texel／格）。
  - 用世界座標著色：石塊縫是 3D Worley（F2−F1）切出來的不規則石塊，跨過轉角接得上，每一面的切法都不一樣；
    裂紋用虛擬相機筆刷從不同方向刷（只塗看得到的面）；地衣、污漬、銅綠用世界座標雜湊。
  - 著色照 vanilla_paint：每種材質一條色相偏移色階，±1 階的 2 px 像素簇，不畫物品式左上光（遊戲依面向打光），
    最後吸回色盤並左右共用顏色。

材質設定卡（Material Brief）
1. 這是什麼：遺跡裡的古代資料節點石座（SR2 Map Data Node）；按下去解開該區地圖。頂面刻一圈環、環裡發光，上方浮著
   全息晶體（MapDataNodeRenderer）。
2. 物理與視覺特性：啞光風化古石（SR2 envRuinBlocks：灰石、冷紫灰的縫、大小不一的石塊、磨圓的邊、髮絲裂紋），窄明度跨度；
   底部雨水污漬＋灰綠地衣（不用綠青苔，Ember 這類區域放青苔會突兀）。鑲嵌環是出土青銅（暗金，亮部收斂），凹處積銅綠。
   發光只留頂面圓盤（80/20：其餘都是低彩度石與銅）。
3. 現實參照：風化的古希臘大理石柱座（邊角磨圓、裂紋、底部污漬與地衣）；出土青銅器的銅綠。
4. 原版基準：block/cracked_stone_bricks（1 px 裂紋＋次暗緩衝）、block/mossy_cobblestone（附著物的簇大小）、
   block/oxidized_copper（銅綠色相）；比例借 block/lectern 的「方座＋柱身＋頂板」。

輸出：models/block/map_data_node_{locked,unlocked}.json（UV 寫回、貼圖 #0）、
     textures/block/map_data_node_shell_{locked,unlocked}.png（兩張只差頂面發光）。
寫入前備份到 .texture_backups/2026-12-11_portal_sea/map_data_node/。預覽：build/previews/map_node_h/。
用法（worktree 根目錄）：python -I docs/art_spec_v7/story/build_map_node.py [--dry-run]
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
PREVIEW = ROOT / 'build/previews/map_node_h'
BACKUP = ROOT / '.texture_backups/2026-12-11_portal_sea/map_data_node'
DRY = '--dry-run' in sys.argv

MATS = {
    'stone': vp.Mat('#86817f', 0.075, rim=False, up=0.3, down=0.3),          # 中性古石（暖灰亮、冷紫灰暗）
    'joint': vp.Mat('#5a5662', 0.06, rim=False, up=0.0, down=0.25, ground=False),   # 石塊縫與缺口
    'lichen': vp.Mat('#6f7562', 0.06, rim=False, up=0.25, down=0.2, ground=False),  # 灰綠地衣
    'bronze': vp.Mat('#8a6f3e', 0.075, rim=False, up=0.2, down=0.2, ground=False),  # 出土青銅（暗金）
    'verd': vp.Mat('#5b8a78', 0.06, rim=False, up=0.2, down=0.1, ground=False),     # 銅綠
    'groove': vp.Mat('#4c4955', 0.05, rim=False, up=0.0, down=0.0, ground=False),   # 頂面刻環的凹槽
    'glow_off': vp.Mat('#466673', 0.07, rim=False, up=0.0, down=0.0, ground=False),
    'glow_on': vp.Mat('#3fbcbc', 0.10, rim=False, up=0.0, down=0.0, ground=False, extra=['#d8fff4']),
}

# (from+to, material) — the same boxes as MapDataNodeBlock.SHAPE plus the 1 px inlay ring
ELEMENTS = [
    ((1, 0, 1, 15, 3, 15), 'stone'),     # 0 foot
    ((2, 3, 2, 14, 5, 14), 'stone'),     # 1 step
    ((4, 5, 4, 12, 12, 12), 'stone'),    # 2 column
    ((3, 8, 3, 13, 9, 13), 'bronze'),    # 3 inlay ring
    ((2, 12, 2, 14, 15, 14), 'stone'),   # 4 capital
]


def white() -> dict:
    return {'parent': 'minecraft:block/block', 'ambientocclusion': True,
            'elements': [{'from': list(b[:3]), 'to': list(b[3:]),
                          'faces': {f: {'texture': '#' + k} for f in sb.FACES}} for b, k in ELEMENTS]}


def _hash3(q: np.ndarray, s: int) -> np.ndarray:
    v = (q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791) ^ (s * 2654435761)
    return ((v >> 3) & 0xFFFF) / 65535.0


def worley_gap(pos: np.ndarray, cell: np.ndarray, seed: int) -> np.ndarray:
    """F2 − F1 of jittered feature points on a 3D grid (cell size per axis): small near the border between two stones."""
    q = np.floor(pos / cell).astype(np.int64)
    f1 = np.full(pos.shape[:-1], 1e9)
    f2 = np.full(pos.shape[:-1], 1e9)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                c = q + np.array([dx, dy, dz])
                jit = np.stack([_hash3(c, seed + k) for k in range(3)], -1) * 0.8 + 0.1
                fp = (c + jit) * cell
                d = np.linalg.norm(pos - fp, axis=-1)
                f2 = np.where(d < f1, f1, np.minimum(f2, d))
                f1 = np.minimum(f1, d)
    return f2 - f1


def design(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, unlocked: bool, seed: int):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    stone = cv.mask & (keymap == 'stone')
    steps = np.zeros(keymap.shape, np.int32)
    # stone blocks: courses a little wider than tall, so the joints run more level than upright; each face cut differently
    gap = worley_gap(p, np.array([6.0, 4.2, 6.0]), seed)
    keymap[stone & (gap < 0.3)] = 'joint'
    cushion = stone & (gap >= 0.3) & (gap < 0.75)
    steps[cushion] -= 1                                    # the stone rounds off into the joint
    # chips: a few dark notches where a joint meets an element edge
    row, col, fh, fw = cv.face_rc()
    edge = (row == 0) | (col == 0) | (col == fw - 1)
    chip = stone & edge & (_hash3(np.floor(p * 1.0).astype(np.int64), seed + 5) < 0.07)
    keymap[chip] = 'joint'
    # grime: rain staining darkens the lower part of each block of the foot and the step
    side = np.abs(n[..., 1]) < 0.5
    grime = stone & side & (y < 4.5) & (_hash3(np.floor(p / 2.0).astype(np.int64), seed + 7) < 0.45 - 0.08 * y)
    steps[grime] -= 1
    # lichen: grey-green patches low on the foot, under the capital's overhang and in a few joints higher up
    lh = _hash3(np.floor(p / 2.0).astype(np.int64), seed + 11)
    lichen = (stone | (keymap == 'joint')) & side & (((y < 2.2) & (lh < 0.42)) | ((y > 10.5) & (y < 12) & (lh < 0.3))
                                                      | ((gap < 0.9) & (lh < 0.08)))
    keymap[cv.mask & lichen] = 'lichen'
    # the capital's top: worn stone, a carved ring (bronze rim with verdigris, a groove) around the glowing disc
    top = cv.mask & (n[..., 1] > 0.5) & (np.abs(y - 15) < 1e-3)
    d = np.hypot(x - 8, z - 8)
    keymap[top & (d >= 4.6) & (d < 5.6)] = 'bronze'
    keymap[top & (d >= 3.6) & (d < 4.6)] = 'groove'
    keymap[top & (d < 3.6)] = 'glow_on' if unlocked else 'glow_off'
    glow_steps = np.where(d < 1.4, 2, np.where(d < 2.6, 1, 0)) if unlocked else np.where(d < 2.0, 1, 0)
    # verdigris gathers on the ring's underside edge and in its pits
    bronze = cv.mask & (keymap == 'bronze')
    vh = _hash3(np.floor(p * 1.0).astype(np.int64), seed + 13)
    keymap[bronze & (vh < 0.22)] = 'verd'
    extra = {'stone': steps, 'glow_on': glow_steps, 'glow_off': glow_steps,
             'bronze': np.where(n[..., 1] > 0.5, 1, 0)}       # the ring's top catches the light
    return keymap, extra


def cracks(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, seed: int):
    """Hairline cracks brushed from a virtual camera on each side: one stroke per view, each face different."""
    rng = np.random.default_rng(seed)
    dark = MATS['stone'].ramp()[0]
    for to_eye in ((0, 0.15, -1), (1, 0.1, 0), (0, 0.2, 1), (-1, 0.1, 0), (1, 0.3, 1), (-1, 0.3, -1)):
        cx, cy = rng.uniform(-3.5, 3.5), rng.uniform(-4.0, 5.0)   # screen coords around the centre (8, 8, 8)
        a = (cx, cy)
        b = (cx + rng.uniform(-1.5, 1.5), cy - rng.uniform(2.0, 3.5))
        where = keymap == 'stone'
        cv.screen_space_brush(to_eye, (8, 8, 8), a, b, 0.35, dark, opacity=1.0, hardness=0.9, where=where)


def bake(unlocked: bool, seed: int = 311):
    model = white()
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda r: ELEMENTS[r.cube.idx][1])
    keymap, extra = design(cv, keymap, unlocked, seed)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=extra)
    cracks(cv, keymap, seed)
    vp.finish(cv, keymap, seed, mats=MATS)
    name = 'map_data_node_shell_' + ('unlocked' if unlocked else 'locked')
    out = sb.write_uvs_back_to_model(model, rects, W, H, 'mcslime:block/' + name, removed)
    out['textures'] = {'0': 'mcslime:block/' + name, 'particle': 'mcslime:block/' + name}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#0'
    sb.render_preview(cv, PREVIEW / f'{name}.png',
                      f'{name} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(8, 8, 8), span=20, px_per_unit=12)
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
    for unlocked in (False, True):
        name, model, img = bake(unlocked)
        state = 'unlocked' if unlocked else 'locked'
        write(RES / f'models/block/map_data_node_{state}.json', model)
        write(RES / f'textures/block/{name}.png', img)


if __name__ == '__main__':
    main()
