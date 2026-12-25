"""The walkway that rises in the Waterworks' lower tunnel B, to sr2_bld/ww_lower_b_walkway.nbt and its _mechs.json: the cells that ww_lower_b's
mechs file lists under `risen`, and the walkway's round parts as ww_lower_b_70.py --risen has them (LabyrinthWaterworksLiningTest looks at those).
Its low corner and the button are in RisingRoute.WATERWORKS_PIT. Run it again after ww_lower_b_70.py has changed the walkway.

Run from the root of the repo: python -X utf8 -I scripts/sr2/ww_lower_b_walkway.py
"""
import os, sys, json, subprocess, tempfile
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import numpy as np
import sr2_building

D = 'src/main/resources/data/mcslime/structure/sr2_bld/ww_lower_b'
doc = json.load(open(D + '_mechs.json', encoding='utf8'))
risen = next(m['risen'] for m in doc['mechs'] if 'risen' in m)
cells = {tuple(c[:3]): risen['palette'][c[3]] for c in risen['cells_mod']}
lo, hi = np.min(list(cells), 0), np.max(list(cells), 0) + 1
sr2_building.write_structure(np.zeros(hi - lo, 'u1'), D + '_walkway.nbt', {tuple(int(v) for v in np.array(p) - lo): b for p, b in sorted(cells.items())}, True)

with tempfile.TemporaryDirectory() as t:
    f = os.path.join(t, 'risen.nbt')
    subprocess.run([sys.executable, '-X', 'utf8', '-I', os.path.join(HERE, 'ww_lower_b_70.py'), '--risen', '--out=' + f], check=True, stdout=subprocess.DEVNULL)
    rounds = [r for r in json.load(open(f[:-4] + '_mechs.json', encoding='utf8'))['rounds'] if r['name'].startswith('walkway')]
assert rounds
out = {'building': 'ww_lower_b_walkway', 'sr2_cell': doc['sr2_cell'], 'origin_mod_y100': lo.tolist(), 'size': (hi - lo).tolist(), 'scale': 0.7, 'scale_note': doc['scale_note'],
       'build_steps': ['python -X utf8 -I scripts/sr2/ww_lower_b_walkway.py（ww_lower_b_70.py 改了步道之後要重跑）'],
       'note': '坑裡的升降步道：打中天花板的按鈕才從坑底升起來（RisingRoute.WATERWORKS_PIT）。還沒放進地圖。', 'round_note': doc['round_note'], 'rounds': rounds}
with open(D + '_walkway_mechs.json', 'w', encoding='utf8', newline='\n') as f:
    json.dump(out, f, ensure_ascii=False, indent=1)
    f.write('\n')
print(len(cells), 'cells, low corner', lo.tolist(), 'size', (hi - lo).tolist(), 'rounds', [r['name'] for r in rounds])
