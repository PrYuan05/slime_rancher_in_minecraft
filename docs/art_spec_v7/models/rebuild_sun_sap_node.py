"""陽光樹液資源點（SR2 resourceNodeOreSunSap）：貼在樹幹側面的琥珀團。

使用者 2026-12-10：補上陽光樹液（SR2 長在雪崖區紅樹、棕櫚樹和灰色迷宮溫室棕櫚樹的「樹幹側面」）。
SR2 模型的 +y 是「離開樹幹」的方向：底下一圈琥珀團（sunSapBase，大半埋在樹幹裡），上面一顆蛋形的樹液（sunSapOre）。
這裡照同一個比例（1 m ≈ 18.3 px，和其他資源點一樣）把兩個零件轉成斜板殼，模型建在「朝上」的座標，
blockstate 用 x=90 + y 轉到四個方向（像原版牆上的按鈕）。

輸出（手寫資源，src/main/resources）：
  models/block/resource_node_sun_sap_shell.json ＋ textures/block/resource_node_sun_sap_shell.png   底座琥珀團
  models/block/resource_node_sun_sap_cnt.json   ＋ textures/block/resource_node_sun_sap_cnt.png     充能時的樹液蛋
  models/block/resource_node_sun_sap_full.json                                                       物品用（兩個合在一起）
產生資源（src/generated）由 McSlimeM3Data 寫：blockstate、_base、_contents、物品模型、client item、loot table；
gen_outputs() 留著當對照（datagen 的內容應該和它一樣）。

python -I docs/art_spec_v7/models/rebuild_sun_sap_node.py [--dry-run]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, 'tools')
sys.path.insert(0, 'docs/art_spec_v7/models')
import rebuild_resource_nodes as rr  # noqa: E402
import sr2_node_reference as nr  # noqa: E402

GLB = nr.NODES / 'Ore_Assets/resourceNodeOreSunSap.glb'
# 底座大半埋在樹幹裡（SR2 只露出 1.6 px）；往外推 BASE_LIFT px，讓樹幹表面看得到一圈琥珀團。z 往回移讓樹液蛋在方塊正中
# （先把三角形往外推再轉換：rock_cluster 會丟掉頂端在樹幹裡的零件，推之前丟會只剩一邊）
BASE_LIFT = 5.0
SHIFT = np.array([0.0, 0.0, -4.5])
ID = 'resource_node_sun_sap'
B = 'mcslime:block/'
# SR2 的顏色：底座較深的琥珀（0.60, 0.23, 0.04）、樹液蛋亮橘金（0.77, 0.31, 0.03）。另各加一個偏黃的副色，打散單一色
BASE_HUES = ('#97420f', '#b5611a')
EGG_HUES = ('#d9861c', '#f0b53a')
FACING_Y = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def geometry():
    p = nr.pieces(GLB)
    tri = p['resourceNode_sunSapBase'][0].copy()
    tri[..., 1] += BASE_LIFT / nr.k()
    base = nr.rock_cluster(tri, SHIFT, key='amber')
    egg = nr.rock_cluster(p['resourceNode_sunSapOre'][0], SHIFT, key='sap')
    return base, egg


def paint_amber(cv, hexes, seed, streak=False):
    """琥珀：兩個固有色（2~3 px 像素簇）各展開 5 階，朝上那面外圈亮一階；樹液蛋加一道斜向高光（硬化樹脂的光澤）。"""
    ramps = [rr._ramp(rr.rgb(h)) for h in hexes]
    pick = (rr.cell_hash(cv.pos, 3.0, seed + 7) < 0.3).astype(int)
    rim = cv.rim_steps(min_side=4)
    rim = np.where((rim > 0) & (cv.nrm[..., 1] > 0.7), 1, 0)
    steps = cv.cluster_steps(2.0, 0.22, 0.22, seed) + rim
    st = np.clip(2 + steps, 0, 4)
    m = cv.mask
    col = np.array([ramps[l][s] for l, s in zip(pick[m], st[m])])
    cv.rgba[m, :3] = col
    cv.rgba[m, 3] = 1.0
    if streak:
        hi = rr._ramp(rr.rgb(hexes[1]))[4]
        for eye in ((1, 0.5, 1), (-1, 0.5, -1), (1, 0.5, -1), (-1, 0.5, 1)):
            cv.screen_space_brush(eye, (8, 10, 8), (-2, 4), (1, -2), 0.6, hi, opacity=0.85, hardness=0.9)
    cv.share_horizontal(0.35, 0.1, seed)


def bake(specs, seed, name, hexes, streak=False):
    return rr.bake(specs, seed, name, B + name, painter=lambda cv: paint_amber(cv, hexes, seed, streak))


def hand_outputs(base, egg):
    out = {}
    shell, shell_img = bake(base, 71, f'{ID}_shell', BASE_HUES)
    cnt, cnt_img = bake(egg, 72, f'{ID}_cnt', EGG_HUES, streak=True)
    out[f'models/block/{ID}_shell.json'] = shell
    out[f'textures/block/{ID}_shell.png'] = shell_img
    out[f'models/block/{ID}_cnt.json'] = cnt
    out[f'textures/block/{ID}_cnt.png'] = cnt_img
    full = json.loads(json.dumps(shell))
    full['textures']['cnt'] = B + f'{ID}_cnt'
    for el in cnt['elements']:
        el = json.loads(json.dumps(el))
        for f in el['faces'].values():
            f['texture'] = '#cnt'
        full['elements'].append(el)
    out[f'models/block/{ID}_full.json'] = full
    return out


def blockstate():
    parts = []
    for f, y in FACING_Y.items():
        parts.append({'apply': {'model': B + f'{ID}_base', 'x': 90, 'y': y}, 'when': {'facing': f}})
    for f, y in FACING_Y.items():
        parts.append({'apply': {'model': B + f'{ID}_contents', 'x': 90, 'y': y}, 'when': {'charged': 'true', 'facing': f}})
    return {'multipart': parts}


def gen_outputs():
    return {
        f'blockstates/{ID}.json': blockstate(),
        f'models/block/{ID}_base.json': {'parent': B + f'{ID}_shell'},
        f'models/block/{ID}_contents.json': {'parent': B + f'{ID}_cnt'},
        f'models/block/{ID}.json': {'parent': B + f'{ID}_full'},
        f'models/item/{ID}.json': {'parent': B + ID},
        f'items/{ID}.json': {'model': {'model': f'mcslime:item/{ID}', 'type': 'minecraft:model'}},
    }


def check(specs):
    for s in specs:
        assert all(-16 <= v <= 32 for v in s[:6]), s


def main():
    base, egg = geometry()
    check(base + egg)
    ys = [v for s in base + egg for v in (s[1], s[4])]
    print(f'底座 {len(base)} 個元素、樹液蛋 {len(egg)} 個；離樹幹最遠 {max(ys):.1f} px')
    dry = '--dry-run' in sys.argv
    rr.PREVIEW.mkdir(parents=True, exist_ok=True)
    hand = hand_outputs(base, egg)
    if not dry:
        rr.write_hand(hand, False)   # blockstate、_base、_contents、物品模型、loot table 由 datagen（McSlimeM3Data）產生
    print(('（試跑）' if dry else '') + f'寫入 {len(hand)} 個檔案（產生資源請跑 ./gradlew runData）')


if __name__ == '__main__':
    main()
