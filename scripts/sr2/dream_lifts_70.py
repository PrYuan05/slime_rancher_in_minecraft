#!/usr/bin/env python3
"""The two geyser platforms of Dreamland that come down once their puzzle is solved, for RisingRoute (the user, 2026-12-25: as in SR2).

SR2: DreamlandEntryBooster (building 1, 9.7 down) and Platform_A of the lighthouse gate (building 20, 6.1 down). `_UP` is where such a
thing stands before, `_DOWN` where it stands after. The buildings' own nbt have them raised, without the geyser.

A platform moves as one piece: every row it comes down is the raised one moved down by a block, and what gets below `bottom` is gone.
Writes sr2_bld/<building>_lift_raised.nbt and _lift_lowered.nbt (the same box, air where the other one has a block, the geyser in both)
and scripts/sr2/dream_lifts.json.   python -X utf8 -I scripts/sr2/dream_lifts_70.py
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import dream_kit as kit
import dream_lighthouse_gate_70 as gate
import dream_pathway_70 as pathway
import sr2_building

AIR = 'minecraft:air'
LIFTS = {
    'dream_pathway': dict(cells=pathway.platform_cells, middle=pathway.LIFT, up=pathway.LIFT_UP, down=pathway.LIFT_DOWN, bottom=pathway.FEET, lift=0,
                          sr2='DreamlandEntryBooster', trigger={'kind': 'light_orb', 'mod': [-100, 113, -29], 'sure': '錄影 play5 seg_002 4:04：光束射進這顆受光球，圓台之後降下來'},
                          lift_note='0 = 一般小噴泉，推 21.7 格：從 118 到得了大門前的地板（腳高 134），再用噴射背包往北飛約 15 格。'),
    'dream_lighthouse_gate': dict(cells=gate.geyser, middle=gate.GEYSER, up=gate.UP, down=gate.DOWN, bottom=149, lift=0,
                                  sr2='Platform_A', trigger={'kind': 'labyrinth_floor_button', 'building': 'dream_switch_hut', 'mod': [-200, 150, -134], 'corner': [-202, 150, -136], 'sure': '推論：SR2 把這顆按鈕算在燈塔大門那一格裡；也可能它開的是柵門'},
                                  lift_note='0 = 一般小噴泉，推 21.7 格：從 150 到得了旁邊兩根柱子（159、160）和牆頂（171）。SR2 要送人去哪裡，沒有確認。'),
}


def built(name):
    """{cell in mod coordinates: state} of a building's nbt"""
    lo = json.load(open(f'{kit.BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']
    _, P, C, pal, _ = check_building.load(f'{kit.BLD}/{name}.nbt')
    return {tuple(int(a) + b for a, b in zip(p, lo)): pal[c] for p, c in zip(P, C)}


def same(a, b):
    """the same block whatever the order of its properties"""
    cut = lambda s: (s.split('[')[0], frozenset(s.partition('[')[2].rstrip(']').split(',')))
    return cut(a) == cut(b)


def main():
    out = {}
    for name, d in LIFTS.items():
        G, (x0, z0) = built(name), d['middle']
        up, down = d['cells'](d['up'], {}), d['cells'](d['down'], {})
        drop = d['up'] - d['down']
        moved = {(x, y - drop, z): v for (x, y, z), v in up.items() if y - drop >= d['bottom']}
        assert moved == down, (name, 'is not the same piece moved down', len(moved), len(down), sorted(set(moved) ^ set(down))[:6])
        wrong = [(p, v, G.get(p)) for p, v in up.items() if p not in G or not same(G[p], v)]
        assert not wrong, (name, 'does not stand there', wrong[:5])
        way = {(x, y - k, z) for x, y, z in up for k in range(1, drop + 1) if y - k >= d['bottom']} - set(up)
        assert not [p for p in way if p in G], (name, 'something in its way', [(p, G[p]) for p in way if p in G][:8])
        jet = {(x0 + a, z0 + b): f'mcslime:labyrinth_geyser_small[cell={(b + 1) * 3 + a + 1},patina=false]' for a in (-1, 0, 1) for b in (-1, 0, 1)}
        pillar = set(up)
        for feet, cells in ((d['up'], up), (d['down'], down)):
            assert all(((x, feet, z) not in G or (x, feet, z) in pillar) and (x, feet - 1, z) in cells for x, z in jet), (name, 'no room for the geyser', feet)
            cells.update({(x, feet, z): v for (x, z), v in jet.items()})
        shut = [(x, y, z) for x, z in jet for y in range(d['down'] + 1, d['up'] + 24) if (x, y, z) in G and (x, y, z) not in pillar]
        assert not shut, (name, 'something over the geyser', shut[:6])
        every = np.array(sorted({*up, *down}))
        lo, size = every.min(0).tolist(), (np.ptp(every, 0) + 1).tolist()
        for state, cells in (('raised', up), ('lowered', down)):
            box = {**{p: AIR for p in map(tuple, every.tolist())}, **cells}
            sr2_building.write_structure(np.zeros(size, np.int64), f'{kit.BLD}/{name}_lift_{state}.nbt', extra={tuple(p[i] - lo[i] for i in range(3)): v for p, v in box.items()})
        out[name] = {'sr2_node': d['sr2'], 'origin_mod_y100': lo, 'size': size, 'middle': [x0, z0], 'feet_before': d['up'], 'feet_after': d['down'], 'rows_down': drop, 'bottom': d['bottom'],
                     'blocks': {'raised': len(up), 'lowered': len(down)}, 'geyser_middle': {'before': [x0, d['up'], z0], 'after': [x0, d['down'], z0]}, 'geyser_lift': d['lift'], 'geyser_lift_note': d['lift_note'],
                     'trigger': d['trigger']}
        print(name, out[name])
    note = {'note': '座標是 mod 座標（y100、比例 0.7）。先放建築本身，再放 _lift_raised（建築的 nbt 裡已經有升起的圓台，只缺噴泉）。往下動：每一排都是同一組方塊整組往下移一格，低於 bottom 的就消失。兩個 nbt 的範圍一樣，另一個狀態才有的格子寫成空氣，直接蓋上去就換好。'}
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'dream_lifts.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        f.write(json.dumps({**note, 'lifts': out}, ensure_ascii=False, indent=1) + '\n')


if __name__ == '__main__':
    main()
