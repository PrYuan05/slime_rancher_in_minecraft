"""The last two touches on labyrinth/base.bin, after outer_base.py, outer_dress.py and outer_base.py --again (twice).

  wells    a few narrow gaps between a mountain and a house are too deep to fly out of: filled from their floor up to where they open
  bands    short copper bands that stand alone on a pier, with no other band near them: turned back into the stone of that pier

  python -X utf8 -W ignore scripts/sr2/outer_base_finish.py wells|bands           only count
  python -X utf8 -W ignore scripts/sr2/outer_base_finish.py wells|bands write     write base.bin
"""
import os, sys, gzip, struct, collections
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import numpy as np
from scipy import ndimage as nd
import check_joins as J
import outer_base as OB

WELLS = [((498, 152, -195), (503, 152, -195)), ((-471, 133, -429), (-465, 136, -421)), ((448, 171, -84), (451, 171, -79)), ((60, 122, -31), (66, 122, -31))]
WIDEST = 70                                                         # cells of one layer: a gap wider than this is open


def wells(w):
    hidden, kind, new = J.base_cells(True)[0], w.kinds[w.sid], {}
    for a, b in WELLS:
        lo, hi = np.array(a) - [25, 3, 25], np.array(b) + [25, 75, 25]
        solid = np.zeros((hi - lo + 1)[[1, 2, 0]], bool); stone = {}
        m = ((w.pos >= lo) & (w.pos <= hi)).all(1) & (kind != J.AIR)
        for p, i in zip((w.pos[m] - lo).tolist(), np.flatnonzero(m).tolist()):
            solid[p[1], p[2], p[0]] = True
            if kind[i] == 1: stone[p[1], p[2], p[0]] = w.states[w.sid[i]].split('[')[0]
        q = hidden[((hidden >= lo) & (hidden <= hi)).all(1)] - lo; solid[q[:, 1], q[:, 2], q[:, 0]] = True
        floor, last, layers = a[1] - lo[1], b[1] - lo[1], []
        reach = np.zeros(solid.shape[1:], bool); reach[a[2] - lo[2]:b[2] - lo[2] + 1, a[0] - lo[0]:b[0] - lo[0] + 1] = True
        for y in range(floor, solid.shape[0] - 1):
            lab, _ = nd.label(~solid[y]); ids = np.unique(lab[reach & ~solid[y]])
            layer = np.isin(lab, ids[ids > 0])
            if y <= last: layer |= reach & ~solid[y]
            if not layer.any() and y < floor + 3: continue
            if layer.sum() > WIDEST or not layer.any(): break
            layers.append((y, layer)); reach = layer
        beside = collections.Counter(stone.get((y, z + dz, x + dx)) for y, l in layers for z, x in np.argwhere(l).tolist() for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        name = next((n for n, _ in beside.most_common() if n and 'copper' not in n and 'round' not in n), OB.SMOOTH)
        for y, l in layers:
            for z, x in np.argwhere(l).tolist(): new[x + int(lo[0]), y + int(lo[1]), z + int(lo[2])] = name
    return new


def bands(w):
    copper, ours = np.array(['copper_band' in v for v in w.states])[w.sid], w.own == list(w.names).index('base')
    P = w.pos[copper]; lo = P.min(0); q = P - lo
    G = np.zeros((P.max(0) - lo + 1)[[1, 2, 0]], np.uint8); G[q[:, 1], q[:, 2], q[:, 0]] = np.where(ours[copper], 1, 2)
    at = {tuple(p): w.states[s] for p, s in zip(w.pos[ours].tolist(), w.sid[ours].tolist())}; new = {}
    for y in range(G.shape[0]):
        lab, _ = nd.label(G[y] > 0, np.ones((3, 3)))
        for j, s in enumerate(nd.find_objects(lab), 1):
            m = lab[s] == j; v = G[y][s][m]
            if (v != 1).any() or max(m.shape) >= 26 or len(v) >= 60 or nd.binary_fill_holes(m).sum() > m.sum() * 1.3: continue
            near = tuple(slice(max(0, c.start - 2), c.stop + 2) for c in s)
            if (G[max(0, y - 2):y + 3][(slice(None),) + near] > 0).sum() > len(v): continue
            for z, x in np.argwhere(m).tolist():
                c = (x + s[1].start + int(lo[0]), y + int(lo[1]), z + s[0].start + int(lo[2]))
                under = next((n for h in (1, 2, 3) for n in (at.get((c[0], c[1] - h, c[2]), ''),) if n and 'copper' not in n), None)
                if not under: continue
                new[c] = under; above = (c[0], c[1] + 1, c[2])
                if 'wine' in at.get(above, ''): new[above] = under
    return new


if __name__ == '__main__':
    what = sys.argv[1] if len(sys.argv) > 1 else ''
    if what not in ('wells', 'bands'): sys.exit(__doc__)
    new = (wells if what == 'wells' else bands)(J.World())
    print(what, len(new), 'cells')
    if sys.argv[2:] == ['write'] and new: OB.add(new, over=what == 'bands')
