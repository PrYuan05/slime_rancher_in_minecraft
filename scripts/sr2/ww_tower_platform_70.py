"""The Waterworks' exit platform at 70%, to sr2_bld/ww_tower_platform.nbt: SR2's EntryPlatform, which slides out of the main tower hall's east
wall under the round door 16, as it stands when it is out.

  disc    middle (-0.5, 283.5), three rounds one under the other: radius 5.5 (109..111), 5 (108), 4 (107)
  behind  13 wide to the wall (109..111), 7 wide below (107..109)
  steps   half a block and a block before the door, whose tube begins 2 blocks over the platform; SR2 has none, there one jumps

The wall's face is at x 5: what lies behind it when the platform is out is not in the file. ww_tower_70.py keeps PLATFORM clear.
Run from the root of the repo, after ww_tower_70.py: python -I scripts/sr2/ww_tower_platform_70.py
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building
import ww_stones as stones
import ww_lining as lin
from ww_lining import Round
from ww_tower_70 import PLATFORM, SBLD, ZM, step_of

OUT = SBLD + 'ww_tower_platform.nbt'
WALL_X, SLIDES = PLATFORM[1], 11
ROUNDS = [(5.5, 109, 111), (5, 108, 109), (4, 107, 108)]
BEHIND = [(0, WALL_X, 109, 111, 277, 290), (0, WALL_X, 107, 109, 280, 287)]
BRICK, SLAB = 'mcslime:labyrinth_pale_brick', 'mcslime:labyrinth_pale_brick_slab[type=bottom,waterlogged=false]'
LO, HI = np.array((-8, 105, 275)), np.array((WALL_X, 114, 292))


def flat(p):
    a = np.ones(p.shape[:-1], bool)
    for x0, x1, y0, y1, z0, z1 in BEHIND:                      # no end at the wall: it goes on in there
        a &= ~((p[..., 0] > x0) & (p[..., 1] > y0) & (p[..., 1] < y1) & (p[..., 2] > z0) & (p[..., 2] < z1))
    return a


SHAPES = [Round('disc', (-.5, y0, ZM), (0, 1, 0), 'y', r, y, y + 1, step_of(r), 'pale', half=False, solid='in', long=1) for r, y0, y1 in ROUNDS for y in range(y0, y1)]


def open_(p):
    a = flat(p)
    for o in SHAPES:
        a &= ~o.within(p)
    return a


def seen(o):
    """as in ww_lower_c_70.py: where a round's own surface is what one meets: [from, to, bits], bit i at 3.75 + 7.5 i degrees"""
    t = np.arange(o.t0 + .125, o.t1, .25)
    a = np.radians(3.75 + 7.5 * np.arange(48))
    way = np.cos(a)[:, None] * o.side + np.sin(a)[:, None] * o.up
    ok = np.ones((len(t), len(a)), bool)
    for d in (-.25, .25):
        p = np.repeat((o.at + way * (o.r + d))[None], len(t), 0)
        p[..., 1] = t[:, None]
        for q in [(0, 0, 0)] + [(x, y, z) for x in (-.125, .125) for y in (-.12, .12) for z in (-.125, .125)]:      # .12: the point next to a top stays under it
            ok &= (open_(p + q) == (d > 0)) & ((p + q)[..., 0] < WALL_X)
    rows = []
    for x, line in zip(t, ok):
        bits = f'{sum(1 << int(i) for i in np.flatnonzero(line)):x}'
        if rows and rows[-1][1] == x - .125 and rows[-1][2] == bits:
            rows[-1][1] = float(x + .125)
        elif bits != '0':
            rows.append([float(x - .125), float(x + .125), bits])
    return rows


def build():
    lin.open_parts()
    cut, air = lin.sort_cells(SHAPES, flat, LO, HI)
    cells = {(x, y, z): BRICK for x in range(LO[0], HI[0]) for y in range(LO[1], HI[1]) for z in range(LO[2], HI[2]) if (x, y, z) not in cut and (x, y, z) not in air}
    L_ = lin.Lining(cut)
    L_.loose = .3
    hid = lambda o, q: q[0] > 0 and any(y0 < (o.t0 + o.t1) / 2 < y1 and z0 < q[2] < z1 for _, _, y0, y1, z0, z1 in BEHIND)
    for o in SHAPES:
        L_.pieces(o, hid)
    L_.lids(open_, lambda c, way: 'labyrinth_pale_brick')
    bits = lin.solid_bits(sorted(cut), open_)
    for c in sorted(cut):
        cells[c] = lin.part(L_.els[c], bits[c])
    for z in (-1, 0, 1):
        cells[WALL_X - 1, 111, 283 + z] = BRICK
        cells[WALL_X - 2, 111, 283 + z] = SLAB
    print('no cell:', sorted(set(L_.lost)))
    return cells


def main():
    cells = build()
    assert all(PLATFORM[2 * i] <= p[i] < PLATFORM[2 * i + 1] for p in cells for i in range(3)), 'more than the tower keeps clear'
    lo, hi = np.min(list(cells), 0), np.max(list(cells), 0) + 1
    print('linings:', lin.write())
    sr2_building.write_structure(np.zeros(hi - lo, np.int8), OUT, {tuple(int(v) for v in np.array(p) - lo): b for p, b in sorted(stones.ours(cells).items())}, True)
    doc = {'building': 'ww_tower_platform', 'sr2_cell': 'zoneLabStrandEntranceMain_B/cellWaterworksTowerMain/Sector/Constructs/EntryPlatform', 'origin_mod_y100': lo.tolist(), 'size': (hi - lo).tolist(), 'scale': .7,
           'build_steps': ['python -I scripts/sr2/ww_tower_70.py', 'python -I scripts/sr2/ww_tower_platform_70.py'],
           'note': f'出口平台伸出後的樣子。平常收在牆裡，按東側吊盤的按鈕後往西滑 {SLIDES} 格（SR2 是 10.6 格）。牆面在 x {WALL_X}：只有 x 小於 {WALL_X} 的格子看得見，牆裡的部分不在檔案裡。這個範圍在 ww_tower.nbt 裡是空的。',
           'slides_west': SLIDES, 'wall_x': WALL_X,
           'round_note': '和 ww_lower_c_mechs.json 一樣：seen 是圓面露出來的地方 [從, 到, 位元]，單元測試照這份核對圓弧零件。',
           'rounds': [{'name': f'{o.name} y{o.t0}', 'at': [float(v) for v in o.at], 'along': [float(v) for v in o.u], 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [],
                       'seen': seen(o)} for o in SHAPES]}
    with open(OUT[:-4] + '_mechs.json', 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')
    print('origin', lo.tolist(), 'size', (hi - lo).tolist(), len(cells), 'blocks')


if __name__ == '__main__':
    main()
