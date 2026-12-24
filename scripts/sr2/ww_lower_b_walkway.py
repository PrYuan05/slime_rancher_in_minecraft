"""The walkway that rises in the Waterworks' lower tunnel B, to sr2_bld/ww_lower_b_walkway.nbt: the cells its mechs file lists under `risen`.
Its low corner and the button are in RisingRoute.WATERWORKS_PIT. Run it again after ww_lower_b_70.py has changed the walkway.

Run from the root of the repo: python -X utf8 -I scripts/sr2/ww_lower_b_walkway.py
"""
import os, sys, json
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building

D = 'src/main/resources/data/mcslime/structure/sr2_bld/ww_lower_b'
risen = next(m['risen'] for m in json.load(open(D + '_mechs.json', encoding='utf8'))['mechs'] if 'risen' in m)
cells = {tuple(c[:3]): risen['palette'][c[3]] for c in risen['cells_mod']}
lo, hi = np.min(list(cells), 0), np.max(list(cells), 0) + 1
sr2_building.write_structure(np.zeros(hi - lo, 'u1'), D + '_walkway.nbt', {tuple(int(v) for v in np.array(p) - lo): b for p, b in sorted(cells.items())}, True)
print(len(cells), 'cells, low corner', lo.tolist(), 'size', (hi - lo).tolist())
