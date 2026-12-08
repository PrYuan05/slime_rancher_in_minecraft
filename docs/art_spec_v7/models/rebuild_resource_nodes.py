"""資源節點（resource_node_mineral／geyser／hive）兩格高模型：工法 G，16 texel／格、整數格線。

第三批（2026-12-08）照 SR2 遊戲模型重做（參考圖 docs/collab/models_review/sr2_nodes_reference.png）：
- 礦物：圓石（約 14 px 高）＋長到 y≈30 的晶叢；依資源分 5 種造型（晶體、花瓣、化石、粉堆、雪花）。
- 間歇泉：帶口緣的岩盆＋水灘（烘焙模型）；液柱與傘狀水花由 ResourceNodeRenderer 畫（會起伏）。
- 蜂巢：彎鉤木架（烘焙模型）；吊著的條紋蜂巢與蜜由 ResourceNodeRenderer 畫（會擺動、滴蜜）。
  物品欄用的完整模型（resource_node_<kind>.json）把這些會動的部分以靜態方塊一起放進去。

方塊本身是上下兩格（HALF=lower/upper），模型都掛在下格、畫到 y=32；上格只有碰撞與外框。

幾何的唯一來源是本檔；`McSlimeM3Data.java` 的對應方法要和這裡一致（`--java` 印出可貼上的 Java）。
本機不跑 runData（會重產整個 src/generated，可能蓋到其他 session 的產出），所以直接寫
src/generated 底下的 resource_node_* 模型與 blockstate。

用法：
  python -I docs/art_spec_v7/models/rebuild_resource_nodes.py [--dry-run] [--java]
"""
from __future__ import annotations

import json
import shutil
import sys
from pathlib import Path

GEN = Path('src/generated/resources/assets/mcslime')
BACKUP = Path('.texture_backups/2026-12-08_batch3_nodes_prisma_eggs')

# (x1, y1, z1, x2, y2, z2, 貼圖鍵[, 軸, 角度, ox, oy, oz])
BASE = {
    # 圓石：寬底、往上收，頂上一塊小蓋，左側一顆小石
    'resource_node_mineral': [
        (1, 0, 2, 15, 6, 14, 'rock'),
        (2, 0, 1, 14, 6, 2, 'rock'),
        (2, 0, 14, 14, 6, 15, 'rock'),
        (2, 6, 2, 14, 10, 14, 'rock'),
        (3, 10, 3, 13, 13, 13, 'rock'),
        (5, 13, 4, 11, 14, 12, 'rock'),
        (13, 0, 13, 16, 2, 16, 'rock'),
        (0, 0, 4, 1, 2, 8, 'rock'),
    ],
    # 十字土丘＋四面口壁＋口緣小凸起，口底暗色
    'resource_node_geyser': [
        (1, 0, 3, 15, 3, 13, 'rock'),
        (3, 0, 1, 13, 3, 3, 'rock'),
        (3, 0, 13, 13, 3, 15, 'rock'),
        (2, 3, 3, 4, 6, 13, 'rock'),
        (12, 3, 3, 14, 6, 13, 'rock'),
        (4, 3, 2, 12, 6, 4, 'rock'),
        (4, 3, 12, 12, 6, 14, 'rock'),
        (2, 6, 5, 3, 7, 8, 'rock'),
        (13, 6, 9, 14, 7, 11, 'rock'),
        (6, 6, 2, 9, 7, 3, 'rock'),
        (8, 6, 13, 11, 7, 14, 'rock'),
        (4, 3, 4, 12, 4, 12, 'dark'),
    ],
    # 彎鉤木架（立在東側，蜂巢在旁邊吊著）：根、立柱、往西伸的橫臂、吊柄
    'resource_node_hive': [
        (11, 0, 5, 16, 2, 12, 'wood'),
        (12, 0, 3, 14, 1, 5, 'wood'),
        (13, 0, 12, 15, 1, 14, 'wood'),
        (13, 0, 7, 16, 28, 10, 'wood'),
        (5, 25, 7, 13, 28, 10, 'wood'),
        (7, 22, 7, 9, 25, 9, 'wood'),
    ],
}

# 礦物節點的內容物造型
MINERAL_SHAPES = {
    'crystal': [
        (6, 13, 6, 10, 27, 10, 'res'),
        (7, 27, 7, 9, 30, 9, 'res'),
        (2, 12, 7, 5, 22, 10, 'res', 'z', 22.5, 3.5, 12, 8.5),
        (11, 12, 5, 14, 21, 8, 'res', 'z', -22.5, 12.5, 12, 6.5),
        (6, 12, 10, 9, 20, 13, 'res', 'x', 22.5, 7.5, 12, 11.5),
        (8, 12, 2, 10, 18, 4, 'res', 'x', -22.5, 9, 12, 3),
        (0, 5, 6, 2, 9, 8, 'res', 'z', 22.5, 1, 5, 7),
        (13, 7, 11, 15, 11, 13, 'res'),
    ],
    'petal': [
        (7, 13, 7, 9, 21, 9, 'res'),
        (3, 12, 10, 4, 17, 11, 'res'),
        (12, 12, 3, 13, 16, 4, 'res'),
        (6, 21, 6, 10, 23, 10, 'res'),
        (1, 21, 7, 6, 22, 9, 'res', 'z', -22.5, 6, 21.5, 8),
        (10, 21, 7, 15, 22, 9, 'res', 'z', 22.5, 10, 21.5, 8),
        (7, 21, 1, 9, 22, 6, 'res', 'x', 22.5, 8, 21.5, 6),
        (7, 21, 10, 9, 22, 15, 'res', 'x', -22.5, 8, 21.5, 10),
        (2, 17, 9, 5, 19, 12, 'res'),
        (11, 16, 2, 14, 18, 5, 'res'),
    ],
    'fossil': [
        (4, 13, 5, 11, 18, 11, 'res'),
        (5, 18, 6, 10, 19, 10, 'res'),
        (12, 13, 4, 13, 19, 5, 'res'),
        (12, 13, 6, 13, 19, 7, 'res'),
        (12, 13, 8, 13, 19, 9, 'res'),
        (12, 13, 10, 13, 19, 11, 'res'),
        (11, 19, 3, 14, 20, 12, 'res'),
        (2, 13, 3, 9, 15, 5, 'res', 'y', -22.5, 5.5, 14, 4),
    ],
    'powder': [
        (3, 13, 3, 13, 16, 13, 'res'),
        (4, 16, 4, 12, 19, 12, 'res'),
        (6, 19, 6, 10, 21, 10, 'res'),
        (7, 21, 7, 9, 22, 9, 'res'),
    ],
    'flake': [
        (7, 13, 7, 9, 15, 9, 'res'),
        (7, 15, 7, 9, 25, 9, 'res'),
        (3, 19, 7, 7, 21, 9, 'res'),
        (9, 19, 7, 13, 21, 9, 'res'),
        (3, 19, 7, 7, 21, 9, 'res', 'z', 45, 8, 20, 8),
        (9, 19, 7, 13, 21, 9, 'res', 'z', 45, 8, 20, 8),
        (3, 19, 7, 7, 21, 9, 'res', 'z', -45, 8, 20, 8),
        (9, 19, 7, 13, 21, 9, 'res', 'z', -45, 8, 20, 8),
    ],
}
MINERAL_SHAPE_OF = {
    'tin_petal': 'petal', 'slime_fossil': 'fossil', 'silky_sand': 'powder', 'lava_dust': 'powder',
    'perfect_snowflake': 'flake',
}

# 間歇泉烘焙在方塊模型裡的部分：口內水灘
GEYSER_POOL = [(4, 4, 4, 12, 5, 12, 'res')]

# 以下由 ResourceNodeRenderer 畫（會動）；物品模型用它們的靜態版本
GEYSER_COLUMN_STATIC = [
    (6, 5, 6, 10, 26, 10, 'res'),
    (4, 26, 4, 12, 28, 12, 'res'),
    (3, 22, 3, 4, 26, 13, 'res'),
    (12, 22, 3, 13, 26, 13, 'res'),
    (4, 22, 3, 12, 26, 4, 'res'),
    (4, 22, 12, 12, 26, 13, 'res'),
]
HIVE_BODY = [
    (6, 20, 6, 10, 22, 10, 'hive'),
    (4, 17, 4, 12, 20, 12, 'hive'),
    (3, 12, 3, 13, 17, 13, 'hive'),
    (4, 9, 4, 12, 12, 12, 'hive'),
    (5, 7, 5, 11, 9, 11, 'hive'),
    (7, 6, 7, 9, 7, 9, 'hive'),
    (7, 13, 13, 9, 15, 14, 'dark'),
]
HIVE_HONEY = [
    (3, 8, 3, 13, 11, 13, 'res'),
    (4, 6, 6, 5, 8, 7, 'res'),
    (11, 5, 9, 12, 8, 10, 'res'),
    (7, 3, 7, 9, 6, 9, 'res'),
    (2, 9, 8, 3, 14, 10, 'res'),
]

NODE_CONTENTS = {
    'resource_node_mineral': ['jellystone', 'radiant_ore', 'strange_diamond', 'black_indigonium', 'aqua_glass',
                              'tin_petal', 'lava_dust', 'slime_fossil', 'perfect_snowflake', 'drift_crystal',
                              'silky_sand'],
    'resource_node_geyser': ['dream_bubble', 'aqua_glass', 'primordy_oil', 'lava_dust', 'perfect_snowflake',
                             'deep_brine', 'silky_sand'],
    'resource_node_hive': ['tin_petal', 'dream_bubble', 'magma_comb', 'buzz_wax', 'sun_sap', 'royal_jelly',
                           'wild_honey'],
}
BASE_TEX = {
    'resource_node_mineral': {'rock': 'sr2_part_rock', 'dark': 'sr2_part_dark'},
    'resource_node_geyser': {'rock': 'sr2_part_rock', 'dark': 'sr2_part_dark'},
    'resource_node_hive': {'wood': 'sr2_part_wood', 'hive': 'sr2_part_hive', 'dark': 'sr2_part_dark'},
}
DEFAULT_RES = {'resource_node_mineral': 'sr2_part_amber_crystal', 'resource_node_geyser': 'sr2_part_cyan_glow',
               'resource_node_hive': 'node_res_wild_honey'}
PARTICLE = {'resource_node_mineral': 'sr2_part_rock', 'resource_node_geyser': 'sr2_part_rock',
            'resource_node_hive': 'sr2_part_wood'}

FACES = ('down', 'east', 'north', 'south', 'up', 'west')


def contents(nid, res):
    """方塊模型裡的內容物（烘焙、不會動的部分）。"""
    if nid == 'resource_node_mineral':
        return MINERAL_SHAPES[MINERAL_SHAPE_OF.get(res, 'crystal')]
    if nid == 'resource_node_geyser':
        return GEYSER_POOL
    return []  # 蜂巢的蜜全部由 renderer 畫


def item_elements(nid):
    if nid == 'resource_node_mineral':
        return BASE[nid] + MINERAL_SHAPES['crystal']
    if nid == 'resource_node_geyser':
        return BASE[nid] + GEYSER_POOL + GEYSER_COLUMN_STATIC
    return BASE[nid] + HIVE_BODY + HIVE_HONEY


def element(spec):
    x1, y1, z1, x2, y2, z2, key = spec[:7]
    el = {'faces': {f: {'texture': '#' + key} for f in FACES},
          'from': [float(x1), float(y1), float(z1)]}
    if len(spec) > 7:
        axis, angle, ox, oy, oz = spec[7:]
        el['rotation'] = {'angle': float(angle), 'axis': axis, 'origin': [float(ox), float(oy), float(oz)]}
    el['to'] = [float(x2), float(y2), float(z2)]
    return el


def model(particle, textures, specs):
    tex = {'particle': 'mcslime:block/' + particle}
    for k, v in textures.items():
        tex[k] = 'mcslime:block/' + v
    d = {'parent': 'minecraft:block/block', 'textures': dict(sorted(tex.items()))}
    d['elements'] = [element(s) for s in specs]
    return d


def blockstate(nid):
    parts = [{'apply': {'model': f'mcslime:block/{nid}_base'}, 'when': {'half': 'lower'}},
             {'apply': {'model': f'mcslime:block/{nid}_upper'}, 'when': {'half': 'upper'}}]
    if nid != 'resource_node_hive':
        for r in ['unset'] + NODE_CONTENTS[nid]:
            parts.append({'apply': {'model': f'mcslime:block/{nid}_contents_{r}'},
                          'when': {'charged': 'true', 'half': 'lower', 'resource': r}})
    return {'multipart': parts}


def outputs():
    out = {}
    for nid in BASE:
        out[f'models/block/{nid}_base.json'] = model(PARTICLE[nid], BASE_TEX[nid], BASE[nid])
        out[f'models/block/{nid}_upper.json'] = model(PARTICLE[nid], {}, [])
        if nid != 'resource_node_hive':
            for r in ['unset'] + NODE_CONTENTS[nid]:
                t = DEFAULT_RES[nid] if r == 'unset' else 'node_res_' + r
                out[f'models/block/{nid}_contents_{r}.json'] = model(t, {'res': t}, contents(nid, r))
        tex = dict(BASE_TEX[nid])
        tex['res'] = DEFAULT_RES[nid]
        out[f'models/block/{nid}.json'] = model(PARTICLE[nid], tex, item_elements(nid))
        out[f'blockstates/{nid}.json'] = blockstate(nid)
    return out


def java(specs):
    out = []
    nums = lambda v: ', '.join(f'{n:g}' for n in v)
    for s in specs:
        if len(s) > 7:
            out.append(f'rotBox({nums(s[:6])}, "{s[6]}", "{s[7]}", {s[8]:g}, {nums(s[9:])})')
        else:
            out.append(f'box({nums(s[:6])}, "{s[6]}")')
    return out


def check():
    groups = list(BASE.values()) + list(MINERAL_SHAPES.values()) + [GEYSER_POOL, GEYSER_COLUMN_STATIC,
                                                                    HIVE_BODY, HIVE_HONEY]
    for specs in groups:
        for s in specs:
            for i, v in enumerate(s[:6]):
                lim = 32 if i in (1, 4) else 16
                assert float(v).is_integer() and 0 <= v <= lim, s
            assert s[3] > s[0] and s[4] > s[1] and s[5] > s[2], s
            if len(s) > 7:
                assert s[8] in (-45, -22.5, 22.5, 45), s


def main():
    check()
    if '--java' in sys.argv:
        named = {'MINERAL_BASE': BASE['resource_node_mineral'], 'GEYSER_BASE': BASE['resource_node_geyser'],
                 'HIVE_BASE': BASE['resource_node_hive'], 'GEYSER_POOL': GEYSER_POOL,
                 'GEYSER_COLUMN_STATIC': GEYSER_COLUMN_STATIC, 'HIVE_BODY': HIVE_BODY, 'HIVE_HONEY': HIVE_HONEY}
        named.update({f'MINERAL_{k.upper()}': v for k, v in MINERAL_SHAPES.items()})
        for name, specs in named.items():
            print(f'    private static final List<JsonObject> {name} = List.of(')
            print(',\n'.join('            ' + j for j in java(specs)))
            print('    );')
        return
    dry = '--dry-run' in sys.argv
    stale = [p for p in (GEN / 'models/block').glob('resource_node_hive_contents_*.json')]
    files = outputs()
    for rel, d in files.items():
        f = GEN / rel
        if not dry:
            if f.exists():
                b = BACKUP / 'gen' / rel
                if not b.exists():
                    b.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copy2(f, b)
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_bytes(json.dumps(d, indent=2).encode('utf-8'))
    if not dry:
        for f in stale:  # 蜂巢的內容物改由 renderer 畫，舊的 contents 模型不再使用
            b = BACKUP / 'gen/models/block' / f.name
            if not b.exists():
                b.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(f, b)
            f.unlink()
    print(f'{"（dry-run）" if dry else ""}寫入 {len(files)} 個檔案，移除 {len(stale)} 個舊的蜂巢 contents 模型')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
