"""Terrarium 17, the glacier hallway (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GlacierHallway) at 70%: from the bronze ring in the ice down the snow,
between mauve cliffs, to a small stone hall under a glass dome with the Angler door; behind that the gazebo's south arcade.

The cave comes from terr_ice_hall_cave.npz (cave_measure.py), what hangs from its roof from terr_ice_hall_spikes.json, SR2's stones one by one from
terr_ice_hall_stones.json. The door stands on the gazebo's doorway: x 534..539, feet 157.

Run from the root of the repo, after building 16: python -I scripts/sr2/terr_ice_hall_70.py
"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import terr_hall_70 as hall
import terr_iceage_70 as ice
import terr_play_70 as play
from dream_kit import G, LOG_ as log, MOSS, SMOOTH, parts
from terr_hall_70 import TUFT, X, Z
from terr_iceage_70 import BLUE, DEEP, SNOW, air
from terr_wall_70 import UP

NAME = 'terr_ice_hall'
MAUVE, SLATE = 'mcslime:ember_boulder_rock', 'mcslime:ember_boulder_rock_dark'
KIND = (SNOW, BLUE, DEEP, SLATE, MAUVE, MAUVE, SMOOTH, DEEP)                                 # heaps, arches of ice, iced cliffs, the roof, the cliffs, the ground, stone, the rest
kit.FULL |= {MAUVE, SLATE, SNOW, DEEP, BLUE}
HARD = kit.FULL
ice.NAME = NAME
cave = np.load(f'{kit.HERE}/{NAME}_cave.npz')
ice.FREE, ice.LO = cave['free'], cave['lo'].astype(int)
START, DOOR = (521, 168, -79), np.array([537., 160, -122])
DOME, R = np.array([535.45, 166.9, -115.5]), 3.8
STATUE = np.array([536.6, 165.6])                                                           # the Angler's head over the door, a mechanism
load = ice.load


def is_door(x, y):
    return y >= 157 and np.hypot(x + .5 - DOOR[0], y + .5 - DOOR[1]) < 3


def rocks(built):
    for x, y, z, k, flat in cave['cells'].tolist():
        if (x, y, z) in built or z > -77:
            continue
        top = flat and air((x, y + 1, z))
        G[x, y, z] = (SNOW if z > -100 else MOSS) if top else KIND[k]
    for _ in range(2):                                                                       # one colour alone in another takes that one
        for p, v in list(G.items()):
            near = [G[q] for q in (kit.add(p, d) for d in kit.SIX) if q in G]
            if near and near.count(v) < 1:
                G[p] = max(sorted(set(near)), key=near.count)
    log['cells of the cave'] = len(G)


def end_wall(built):
    """the stone wall with the round door, two deep, up to the gazebo's own"""
    for x in range(529, 545):
        for y in range(155, 168):
            for z in (-122, -121):
                p = (x, y, z)
                if p in built:
                    continue
                if is_door(x, y) or z == -121 and y >= 157 and min(np.hypot(x + .5 - DOOR[0], y + .5 - DOOR[1]) - 4.2, np.hypot(x + .5 - STATUE[0], y + .5 - STATUE[1]) - 2.2) < 0:
                    G.pop(p, None)
                elif z == -122 or not air(p):
                    G[p] = SMOOTH
    for x in range(534, 540):                                                                # the way to it
        for z in range(-122, -116):
            for y in range(157, 160):
                if G.get((x, y, z)) and (z < -120 or y > 157):
                    G.pop((x, y, z))
            if z < -118:
                G[x, 156, z] = SMOOTH
    ring = DOOR + Z * 1.2
    trim.arc(ring, X * 3.1, UP * 3.1, Z, 0, 360, .8, .36, 'stone', step=1.0)
    trim.arc(DOOR + Z * .5, X * 3.1, UP * 3.1, Z, 0, 360, .5, .9, 'stone', step=1.0)
    trim.arc(np.array([*STATUE, -120.8]), X * 1.75, UP * 1.75, Z, 0, 360, .45, .36, 'stone', step=1.1)


def leaf():
    """the round door, shut, by itself: a disc of stone with a stone lozenge on it"""
    taken = set(G) | hall.built('terr_gazebo')
    G.clear()
    m = DOOR + Z * .5
    for r, wide in ((.5, 1.0), (1.9, 1.9)):
        trim.arc(m, X * r, UP * r, Z, 0, 360, wide, .5, 'stone', step=1.1)
    for f in (1, -1):
        for a, b in (((1, 0), (0, 1)), ((0, 1), (-1, 0)), ((-1, 0), (0, -1)), ((0, -1), (1, 0))):
            p, q = (m + Z * .3 * f + X * u * 1.3 + UP * v * 1.3 for u, v in (a, b))
            trim.bar(p, q, Z * f, .3, .24, 'stone')
        trim.plate(m + Z * .28 * f, X + UP, UP - X, Z * f, 1.55, 1.55, .12, 'wall60')
    G.update(trim.place(G, solid=taken))
    kit.write('terr_angler_door', {'sr2_cell': 'objLabyrinthPlortDoor_door_mesh', 'build_note': 'scripts/sr2/terr_ice_hall_70.py 的 leaf()。', 'note': 'Angler 圓門關著時的門板，放在第 17 棟和第 7 棟之間的圓洞裡；餵滿後拿掉。'})


def dome(first):
    """the round hole in the roof, its stone rim and the glass"""
    if first:
        for x in range(528, 543):
            for z in range(-121, -108):
                q = np.hypot(x + .5 - DOME[0], z + .5 - DOME[2])
                for y in range(166, 176):
                    if q < R + .2:
                        G.pop((x, y, z), None)
                    elif z == -121 and np.hypot(x + .5 - STATUE[0], y + .5 - STATUE[1]) < 2.2:
                        G.pop((x, y, z), None)
                    elif q < R + 2 and y in (166, 167):
                        G[x, y, z] = SMOOTH
                    elif y > 167 and q < R + 4:
                        G.pop((x, y, z), None)
        return
    trim.hood(DOME, X, Z, R, 0, 2.6)
    trim.arc(DOME - UP * .45, X * (R - .15), Z * (R - .15), UP, 0, 360, .3, .7, 'stone', step=1.4)


PILLARS = ((531.4, -110.2), (537.8, -111.0))


def niches():
    """the rock steps back round the pillars, or they would be buried in it; holes() closes it behind"""
    for x, z in PILLARS:
        for a in range(int(x) - 3, int(x) + 4):
            for b in range(int(z) - 4, int(z) + 4):
                if np.hypot(a + .5 - x, b + .5 - z) < 2.05:
                    for y in range(158, 166):
                        if G.get((a, y, b)) in (None, MAUVE, SLATE) and all(0 <= i < n for i, n in zip(np.array([a, y, b]) - ice.LO, ice.FREE.shape)):
                            log['rock taken away round the pillars'] += G.pop((a, y, b), None) is not None
                            ice.FREE[tuple(np.array([a, y, b]) - ice.LO)] = True


def pillars():
    for x, z in PILLARS:
        p = np.array([x, 0, z])
        for r, y0, y1 in ((1.3, 156.6, 158.2), (1.0, 158.2, 158.9), (.85, 158.9, 163.4), (1.0, 163.4, 164.5), (1.3, 164.5, 166.0)):
            play.drum(p, r, y0, y1)
        log['pillars'] += 1


def build():
    kit.measured(NAME)
    kit.KEEP.clear()
    built = set().union(*(hall.built(n) for n in ('terr_iceage', 'terr_gazebo')))
    rocks(built)
    for _ in range(4):
        b = [p for p in kit.bumps(HARD) if p in G]
        if not b:
            break
        for p in b:
            del G[p]
    niches()
    ice.PLUGS.update(holes(built))
    for q in ice.PLUGS:
        G[q] = MAUVE if q[2] < -100 else DEEP
    end_wall(built)
    dome(True)
    ice.spikes(lambda t: (BLUE, 'reef') if t['at'][1] > -97 else (SLATE, 'mauve'))
    play.stones([t for t in load('stones') if t['at'][2] > -119 and t['at'][1] < 166.5], lambda t: False)
    pillars()
    dome(False)
    ice.anemones()
    ice.growth()
    for _ in range(3):
        for p in [p for p in kit.bumps(HARD) if p in G and p not in ice.PLUGS]:
            del G[p]
    held = trim.place(G, solid=built, quarter=True)
    G.update(held)
    log['cells of trims'] = len(held)
    ice.LAMPS += [(536, 163, -119), (535, 163, -112), (533, 162, -103)]
    ice.light()
    for p in [p for p in G if p in built]:
        del G[p]


def holes(built):
    inside = [tuple(p) for p in (np.argwhere(ice.FREE) + ice.LO).tolist()]
    out = {q for p in inside if p not in G for q in (kit.add(p, d) for d in kit.SIX) if q not in G and q not in built and not air(q)}
    return sorted(q for q in out if q[2] < -76)


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GlacierHallway',
        'build_note': 'scripts/sr2/terr_ice_hall_70.py。岩壁照 SR2 模型檔從裡面看得到的面做；顏色照使用者的錄影（play4/seg_010，115–128 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'南': '第 16 棟的銅環圓拱，x 519..524、腳高 169、z −77/−78。',
                   '北': 'Angler 圓門，中心 (537,160,−122)、半徑 3，腳高 157。後面 z −123 是第 7 棟涼亭先封住的牆，放地圖時把 x 534..539、y 157..162、z −123 拿掉。'},
        'mechs': [
            {'kind': 'angler_door（Angler 圓門的門板）', 'sr2_node': 'objLabyrinthPlortDoor01Small', 'at': (537, 157, -122), 'structure': 'terr_angler_door', 'note': '門板另存成一個建築檔：關著時放上，餵滿後拿掉。origin 看 terr_angler_door_mechs.json。',
             'placed_by': 'RisingRoute.TERRARIUM_ANGLER_DOOR 會自己把關著的門板放進洞裡，餵了雕像以後讓它沉下去；放地圖的時候不用另外放。', 'flag': 'gate:terr_angler_door'},
            {'kind': 'plort_statue（Angler 雕像，在門上面）', 'sr2_node': 'PlortSwitch_angler/Statue', 'at': (536, 165, -121), 'note': 'SR2 中心 (536.6, 166.4, -120.7)，面向南。', 'gate_id': 'gate:terr_angler_door', 'species': 'angler'}]}


def check():
    b = [p for p in kit.bumps(HARD) if p not in ice.PLUGS]
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|copper_trim|fan|anemone', G[p]) and p not in ice.PLUGS]
    print('loose pieces', len(loose), loose[:12], 'single blocks that stick out', len(b), b[:12], 'cracks filled', len(ice.PLUGS))
    keep = dict(G)
    for p, v in keep.items():
        if re.search(r'light\[|fan\[|anemone\[', v) or 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    x, y, z = START
    while (x, y - 1, z) not in G:
        y -= 1
    seen, lost = kit.reach((x, y, z), lambda x, z: -123 < z < -76)
    seen, lost = {p for p in seen if air(tuple(int(np.floor(v)) for v in p))}, {p for p in lost if air(tuple(int(np.floor(v)) for v in p))}
    print('inside one can walk to', len(seen), 'not back from', len(lost), sorted(lost)[:24], 'lowest z', min(p[2] for p in seen))
    print('  the door', any(p[2] < -119 and 534 <= p[0] < 540 for p in seen))
    G.clear()
    G.update(keep)


def main():
    build()
    print(dict(log))
    check()
    kit.write(NAME, lists())
    leaf()
    trim.write()


if __name__ == '__main__':
    main()
