"""The two platforms of the Dreamland that sink when their puzzle is solved, as they stand before it: sr2_bld/<building>_platform.nbt and
its _mechs.json, cut out of the building's own file. RisingRoute.DREAM_PATHWAY and DREAM_LIGHTHOUSE_GATE let them down: what comes under the
platform's foot is gone in the ground, which gives the very blocks that dream_pathway_70.platform_cells(118) and dream_lighthouse_gate_70.geyser(150)
have. Run it again when a building has changed its platform.

A building that is not in this checkout yet is read from its branch.
Run from the root of the repo: python -X utf8 -I scripts/sr2/sinking_platforms.py
"""
import json
import os
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import sr2_building

BLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
#            branch, how far down, the boxes that hold the platform and nothing else (x, y, z; mod coordinates, both ends in)
PLATFORMS = {
    'dream_pathway': ('origin/claude/dream-main-70', 9, [((-98, -96), (113, 124), (-36, -34)), ((-101, -93), (125, 126), (-39, -31))]),
    'dream_lighthouse_gate': ('origin/claude/dream-70-20-22', 6, [((-224, -218), (149, 155), (-114, -108))]),
}


def read(name, branch):
    path = [BLD + name + e for e in ('.nbt', '_mechs.json')]
    if not os.path.exists(path[0]):
        away = tempfile.mkdtemp()
        for i, p in enumerate(path):
            path[i] = os.path.join(away, os.path.basename(p))
            with open(path[i], 'wb') as f:
                f.write(subprocess.run(['git', 'show', f'{branch}:{p}'], capture_output=True, check=True).stdout)
    with open(path[1], encoding='utf-8') as f:
        doc = json.load(f)
    _, P, K, names, _ = check_building.load(path[0])
    return doc, {tuple(p): names[k] for p, k in zip((P + np.array(doc['origin_mod_y100'])).tolist(), K.tolist())}


for name, (branch, drop, boxes) in PLATFORMS.items():
    doc, world = read(name, branch)
    cells = {p: v for p, v in world.items() if any(all(a <= p[i] <= b for i, (a, b) in enumerate(box)) for box in boxes)}
    lo, hi = np.min(list(cells), 0), np.max(list(cells), 0) + 1
    way = {(x, y - k, z) for x, y, z in cells for k in range(drop + 1) if y - k >= lo[1]} - set(cells)
    assert not way & set(world), ('something stands in its way', sorted(way & set(world))[:5])
    sr2_building.write_structure(np.zeros(hi - lo, 'u1'), BLD + name + '_platform.nbt', {tuple(int(v) for v in np.array(p) - lo): b for p, b in sorted(cells.items())}, True)
    out = {'building': name + '_platform', 'sr2_cell': doc['sr2_cell'], 'origin_mod_y100': lo.tolist(), 'size': (hi - lo).tolist(), 'scale': .7,
           'build_steps': [f'python -X utf8 -I scripts/sr2/sinking_platforms.py（{name}_70.py 改了圓台之後要重跑）'],
           'note': f'解謎後往下沉的圓台，現在是還沒解開的樣子，和 {name}.nbt 裡的一樣。解開後降 {drop} 格，底下縮進地裡（RisingRoute）。還沒放進地圖。', 'sinks': drop}
    with open(BLD + name + '_platform_mechs.json', 'w', encoding='utf-8', newline='\n') as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
        f.write('\n')
    print(name, len(cells), 'cells, low corner', lo.tolist(), 'size', (hi - lo).tolist())
