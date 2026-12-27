#!/usr/bin/env python3
"""The four pieces of Dreamland that come down once their puzzle is solved, for RisingRoute (the user, 2026-12-25: as in SR2), and the column in
the Sky's puzzle tower.

SR2: DreamlandEntryBooster (building 1, 9.7 down), DreamlandEntryEmitter (building 2, the pillar with the light, 9.2), CenterTower_Geyser
(building 10, the curved bridge with the geyser, 7.2) and Platform_A of the lighthouse gate (building 20, 6.1); laby_stackPlatformColumn01 in the puzzle tower (from the recording: down to the hall). `_UP` is where such a thing stands
before, `_DOWN` where it stands after. The buildings' own nbt have them raised, without the geyser and the light, which the game puts there.

A piece moves as one: every row it comes down is the raised one moved down by a block, and what gets below `bottom` is gone. `bottom` is also the
lowest row of the files, so the low corner of a file is Sink.low as it is.
Writes sr2_bld/<building>_lift_raised.nbt and _lift_lowered.nbt (the same box, air where the other one has a block, the geyser or the light in both)
and scripts/sr2/dream_lifts.json.   python -X utf8 -I scripts/sr2/dream_lifts_70.py
"""
import glob
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import dream_central_tower_70 as tower
import dream_gate_70 as entry
import dream_kit as kit
import dream_lighthouse_gate_70 as gate
import dream_pathway_70 as pathway
import sky_puzzle_tower_70 as puzzle
import sr2_building

AIR = 'minecraft:air'
LIFTS = {
    'dream_pathway': dict(cells=pathway.platform_cells, middle=pathway.LIFT, up=pathway.LIFT_UP, down=pathway.LIFT_DOWN, bottom=pathway.FEET, lift=0,
                          sr2='DreamlandEntryBooster', flag='gate:dream_pathway_platform', trigger={'kind': 'light_orb', 'mod': [-100, 113, -29], 'sure': '錄影 play5 seg_002 4:04：光束射進這顆受光球，圓台之後降下來'},
                          lift_note='0 = 一般小噴泉，推 21.7 格：從 118 到得了大門前的地板（腳高 134），再用噴射背包往北飛約 15 格。'),
    'dream_lighthouse_gate': dict(cells=gate.geyser, middle=gate.GEYSER, up=gate.UP, down=gate.DOWN, bottom=149, lift=0,
                                  sr2='Platform_A', flag='switch:dream_lighthouse_platform', trigger={'kind': 'labyrinth_floor_button', 'building': 'dream_switch_hut', 'mod': [-200, 150, -134], 'corner': [-202, 150, -136], 'sure': '推論：SR2 把這顆按鈕算在燈塔大門那一格裡；也可能它開的是柵門'},
                                  lift_note='0 = 一般小噴泉，推 21.7 格：從 150 到得了旁邊兩根柱子（159、160）和牆頂（171）。SR2 要送人去哪裡，沒有確認。'),
    'dream_gate': dict(cells=entry.pillar, middle=entry.PILLAR, up=entry.UP, down=entry.DOWN, bottom=entry.LOW + 1, light='mcslime:light_source[facing=east]',
                       sr2='DreamlandEntryEmitter', flag='gate:dream_pathway_platform', trigger={'kind': 'light_orb', 'building': 'dream_pathway', 'mod': [-100, 113, -29], 'sure': '推測：SR2 的檔案沒寫。錄影 play5 seg_002：第 1 棟的受光球 12:44 點亮，柱子大約 12:53 開始降，13:01 停，大門的受光球 13:05 之後才點亮。中間沒有別的機關'},
                       light_note='光源（下半格）和它的上半格 mcslime:prisma_upper 都在兩個 nbt 裡，跟柱子一起動；上半格不一起搬的話，會在原來的高度留下一格看不見的方塊。大門建築的 nbt 沒有光源，放進地圖時照 mechs 放。'),
    'dream_central_tower': dict(cells=tower.bridge_cells, middle=tuple(int(np.floor(v)) for v in tower.JET), up=tower.UP, down=tower.DOWN, bottom=tower.DOWN - 3, lift=0,
                                sr2='CenterTower_Geyser', flag='switch:dream_central_tower_bridge', trigger={'kind': 'labyrinth_floor_button', 'mod': [tower.BUTTON[0] + 2, tower.BUTTON[1], tower.BUTTON[2] + 2], 'corner': list(tower.BUTTON), 'sure': '推測：SR2 的檔案沒寫按鈕開什麼，錄影裡也沒有拍到；同一個場景間裡只有這一組會動'},
                                lift_note='0 = 一般小噴泉，推 21.7 格：從 162 到得了花園（176），14 格以上就夠。'),
    'sky_puzzle_tower': dict(cells=puzzle.column, middle=(puzzle.SOURCE[0], puzzle.SOURCE[2]), up=puzzle.TOP, down=puzzle.TOP - puzzle.SINK, bottom=puzzle.HALL, light='mcslime:light_source[facing=north]',
                             sr2='laby_stackPlatformColumn01', flag='gate:sky_puzzle_tower', trigger={'kind': 'light_orb', 'mod': list(puzzle.ORB), 'sure': '錄影 play4 seg_006：三座投影器把光轉進受光球之後，發射台降到大廳，1:36 看得到它站在一階高的石台上'},
                             light_note='光源（下半格）和它的上半格 mcslime:prisma_upper 都在兩個 nbt 裡，跟圓柱一起動。降到底之後光要射向 (131, 116, -78)，見 sky_puzzle_tower_mechs.json 的 long_beam；方向和長度現在的光束做不到，要另外支援。'),
}
OTHERS = {}                                                      # {building: its cells}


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
    for path in glob.glob(f'{kit.BLD}/dream_*_mechs.json'):
        name = os.path.basename(path)[:-len('_mechs.json')]
        if not name.endswith('_platform'):                       # those are cut out of a building by sinking_platforms.py
            OTHERS[name] = built(name)
    for name in LIFTS:
        if name not in OTHERS:                                   # one that is not in Dreamland
            OTHERS[name] = built(name)
    for name, d in LIFTS.items():
        G, (x0, z0) = OTHERS[name], d['middle']
        up, down = d['cells'](d['up'], {}), d['cells'](d['down'], {})
        for feet, cells in ((d['up'], up), (d['down'], down)):                       # pebbles on it
            cells.update({(x, feet, z): G[x, d['up'], z] for x, y, z in list(cells) if y == feet - 1 and 'pebbles' in G.get((x, d['up'], z), '')})
        drop = d['up'] - d['down']
        moved = {(x, y - drop, z): v for (x, y, z), v in up.items() if y - drop >= d['bottom']}
        assert moved == down, (name, 'is not the same piece moved down', len(moved), len(down), sorted(set(moved) ^ set(down))[:6])
        wrong = [(p, v, G.get(p)) for p, v in up.items() if p not in G or not same(G[p], v)]
        assert not wrong, (name, 'does not stand there', wrong[:5])
        way = {(x, y - k, z) for x, y, z in up for k in range(1, drop + 1) if y - k >= d['bottom']} - set(up)
        assert not [p for p in way if p in G], (name, 'something in its way', [(p, G[p]) for p in way if p in G][:8])
        for other, H in OTHERS.items():
            assert other == name or not (set(up) | set(down) | way) & set(H), (name, 'stands in', other)
        rider = {(x0, z0, 0): d['light'], (x0, z0, 1): 'mcslime:prisma_upper'} if 'light' in d else {(x0 + a, z0 + b, 0): f'mcslime:labyrinth_geyser_small[cell={(b + 1) * 3 + a + 1},patina=false]' for a in (-1, 0, 1) for b in (-1, 0, 1)}
        pillar = set(up)
        for feet, cells in ((d['up'], up), (d['down'], down)):
            assert all(((x, feet + h, z) not in G or (x, feet + h, z) in pillar) and (x, feet - 1, z) in cells for x, z, h in rider), (name, 'no room for the geyser or the light', feet)
            cells.update({(x, feet + h, z): v for (x, z, h), v in rider.items()})
        shut = [(x, y, z) for x, z, _ in rider for y in range(d['down'] + 1, d['up'] + (3 if 'light' in d else 24)) if any((x, y, z) in H for H in OTHERS.values()) and (x, y, z) not in pillar]
        assert not shut, (name, 'something over it', shut[:6])
        every = np.array(sorted({*up, *down}))
        lo, size = every.min(0).tolist(), (np.ptp(every, 0) + 1).tolist()
        assert lo[1] == d['bottom'], (name, lo, d['bottom'])
        for state, cells in (('raised', up), ('lowered', down)):
            box = {**{p: AIR for p in map(tuple, every.tolist())}, **cells}
            sr2_building.write_structure(np.zeros(size, np.int64), f'{kit.BLD}/{name}_lift_{state}.nbt', extra={tuple(p[i] - lo[i] for i in range(3)): v for p, v in box.items()})
        geyser = 'light' not in d
        carried = {'geyser_middle': {'before': [x0, d['up'], z0], 'after': [x0, d['down'], z0]}, 'geyser_lift': d['lift'], 'geyser_lift_note': d['lift_note']} if geyser else \
            {'light': {'block': d['light'], 'before': [x0, d['up'], z0], 'after': [x0, d['down'], z0], 'note': d['light_note']}}
        out[name] = {'sr2_node': d['sr2'], 'origin_mod_y100': lo, 'size': size, 'middle': [x0, z0], 'feet_before': d['up'], 'feet_after': d['down'], 'rows_down': drop, 'bottom': d['bottom'],
                     'blocks': {'raised': len(up), 'lowered': len(down)}, **carried, 'trigger': d['trigger'],
                     'sink': {'structure': f'sr2_bld/{name}_lift_raised', 'low': lo, 'drop': drop, 'geyser': [x0, d['up'], z0] if geyser else None, 'flag': d['flag'],
                              'switch': d['trigger']['mod'] if 'button' in d['trigger']['kind'] else None}}
        print(name, out[name])
    note = {'note': '座標是 mod 座標（y100、比例 0.7）。先放建築本身，再放 _lift_raised（建築的 nbt 裡已經有升起的那一塊，只缺噴泉或光源）。往下動：每一排都是同一組方塊整組往下移一格，低於 bottom 的就消失。兩個 nbt 的範圍一樣，另一個狀態才有的格子寫成空氣，直接蓋上去就換好。sink 是 RisingRoute.Sink 要的值，_lift_raised.nbt 可以直接當它的 structure（空氣不算）。'}
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'dream_lifts.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        f.write(json.dumps({**note, 'lifts': out}, ensure_ascii=False, indent=1) + '\n')


if __name__ == '__main__':
    main()
