"""地圖資料節點（map_data_node）：SR2 的小型地面裝置＋浮空全息圖示（2026-12-11 第二版）。

2026-12-25 起模型和貼圖改由 docs/art_spec_v7/facilities/build_field_devices.py 產生。這支留著當紀錄，不要再執行，會蓋掉新的模型。

使用者給了三張 SR2 實機截圖（海邊岩石上、草地裡、雪地裡的資料節點）：「你把它改成這種形是可以嗎?」
SR2 的資料節點不是石柱，是一台貼地的小裝置（藍色外殼、米白前面板、頂上一顆發光鏡頭），上方浮著一個面向玩家的
全息圖示：粗亮的圓環、圓裡一張史萊姆笑臉、四周四個三角箭頭；啟動後圖示消失。
  - 裝置：這支腳本，工法 H（每一面獨立 UV、世界座標著色），所以每一面都不一樣。
  - 圖示：paint_map_node_hologram.py 畫的 32×32 貼圖，由 MapDataNodeRenderer 以面向鏡頭的方形畫在裝置上方。

材質設定卡（Material Brief，第二版）
1. 這是什麼：遺落在各區野外的古代資料裝置，按下去解開該區地圖；要在遠處就看得到（靠浮空圖示），本體小而低調。
2. 物理與視覺特性：上漆的硬殼（SR2 卡通金屬：啞光、窄跨度、大面積平滑色塊＋少量 2 px 簇），藍殼、深藍底座、米白面板；
   頂上鏡頭自發光（80/20：殼色中低彩度，鏡頭高彩度小面積）。
3. 現實參照：戶外氣象站／測量基準點的小型儀器箱（低矮、圓角、前面一塊銘板）。
4. 原版基準：block/lodestone、block/target 的「小型功能方塊」比例；鏡頭借 block/beacon 中央亮核的做法。

以下是第一版（風化石柱）的說明，留作紀錄：
地圖資料節點（map_data_node）石座：工法 H 重做（2026-12-11）。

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
寫入前備份到 .texture_backups/2026-12-11_map_node_sr2/map_data_node/（第一版的備份在 2026-12-11_portal_sea/）。預覽：build/previews/map_node_h/。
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
BACKUP = ROOT / '.texture_backups/2026-12-11_map_node_sr2/map_data_node'
DRY = '--dry-run' in sys.argv

MATS = {
    'navy': vp.Mat('#2b4566', 0.07, rim=False, up=0.15, down=0.15),               # 底座
    'blue': vp.Mat('#3f86c8', 0.07, rim=True, up=0.15, down=0.15),                # 外殼（SR2 藍）
    'bluelt': vp.Mat('#62a6dc', 0.07, rim=True, up=0.15, down=0.15),              # 頂蓋
    'cream': vp.Mat('#e6dcc2', 0.05, rim=False, up=0.12, down=0.12),               # 前面板
    'slot': vp.Mat('#33506e', 0.05, rim=False, up=0.0, down=0.0, ground=False),   # 面板上的刻痕、頂蓋接縫
    'lens_off': vp.Mat('#46c9d2', 0.09, rim=False, up=0.0, down=0.0, ground=False, extra=['#c8fbff']),
    'lens_on': vp.Mat('#7ed37a', 0.09, rim=False, up=0.0, down=0.0, ground=False, extra=['#e2ffd8']),
}

# (from+to, material): a low rounded console, 10x10 at the foot, 6 high with the lens
ELEMENTS = [
    ((3, 0, 3, 13, 1, 13), 'navy'),      # 0 foot plate
    ((4, 1, 4, 12, 4, 12), 'blue'),      # 1 body
    ((5, 1, 3, 11, 3, 4), 'blue'),       # 2 north bevel
    ((5, 1, 12, 11, 3, 13), 'cream'),    # 3 front panel (south)
    ((3, 1, 5, 4, 3, 11), 'blue'),       # 4 west bevel
    ((12, 1, 5, 13, 3, 11), 'blue'),     # 5 east bevel
    ((5, 4, 5, 11, 5, 11), 'bluelt'),    # 6 lid
    ((7, 5, 7, 9, 6, 9), 'lens_off'),    # 7 lens
]


def white() -> dict:
    return {'parent': 'minecraft:block/block', 'ambientocclusion': True,
            'elements': [{'from': list(b[:3]), 'to': list(b[3:]),
                          'faces': {f: {'texture': '#' + k} for f in sb.FACES}} for b, k in ELEMENTS]}


def design(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, unlocked: bool, seed: int):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    # front panel: one dark bar across the middle (SR2's white plate with its dark window)
    front = cv.mask & (keymap == 'cream') & (n[..., 2] > 0.5)
    keymap[front & (np.abs(y - 2.5) < 0.5) & (x > 6.0) & (x < 10.0)] = 'slot'
    # the lid's top: a dark seam ring around the lens
    lid_top = cv.mask & (keymap == 'bluelt') & (n[..., 1] > 0.5)
    ring = np.maximum(np.abs(x - 8), np.abs(z - 8))
    keymap[lid_top & (ring > 1.0) & (ring < 2.0)] = 'slot'
    if unlocked:
        keymap[cv.mask & (keymap == 'lens_off')] = 'lens_on'
    lens = cv.mask & np.isin(keymap, ['lens_off', 'lens_on'])
    glow = np.where(lens & (n[..., 1] > 0.5), 2, np.where(lens, 0, 0))
    return keymap, {'lens_off': glow, 'lens_on': glow}


def _hash(p: np.ndarray, s: int) -> np.ndarray:
    q = np.floor(p).astype(np.int64)
    v = (q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791) ^ (s * 2654435761)
    return ((v >> 3) & 0xFFFF) / 65535.0


def bake(unlocked: bool, seed: int = 317):
    model = white()
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda r: ELEMENTS[r.cube.idx][1])
    keymap, extra = design(cv, keymap, unlocked, seed)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=extra)
    vp.finish(cv, keymap, seed, mats=MATS)
    name = 'map_data_node_shell_' + ('unlocked' if unlocked else 'locked')
    out = sb.write_uvs_back_to_model(model, rects, W, H, 'mcslime:block/' + name, removed)
    out['textures'] = {'0': 'mcslime:block/' + name, 'particle': 'mcslime:block/' + name}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#0'
    sb.render_preview(cv, PREVIEW / f'{name}.png',
                      f'{name} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(8, 3, 8), span=14, px_per_unit=16)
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
