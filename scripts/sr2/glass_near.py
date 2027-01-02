"""What stands beside the slanted glass of a building: walls, bars and whole blocks of glass, of it and of its neighbours (glass_weld)."""
import functools
import glob
import json
import os
import re

import numpy as np
from scipy.spatial import cKDTree

import copper_trim as trim
import trim_mend

WHOLE = re.compile('glass|slab|stairs|round|arch|pillar|brick|gate|door|bark|log')


@functools.lru_cache(None)
def boxes():
    out = {}
    for f in glob.glob(trim_mend.BLD + '/*_mechs.json'):
        if os.path.exists(f[:-11] + '.nbt'):
            at, size, *_ = trim_mend.building(os.path.basename(f)[:-11])
            out[os.path.basename(f)[:-11]] = at, at + size
    return out


def neighbours(name):
    (a, b), B = boxes()[name], boxes()
    return [m for m, (c, d) in B.items() if m != name and (a - 1 < d).all() and (c < b + 1).all()]


class Near:
    def __init__(self, name):
        book, self.full, mid, turn, half = trim.book(), set(), [], [], []
        for m in (name, *neighbours(name)):
            at, size, P, C, pal = trim_mend.building(m)
            hard = np.array([trim_mend.solid(p) or bool(WHOLE.search(p)) for p in pal])
            self.full.update(map(tuple, P[hard[C]].tolist()))
            part = {i: int(k[1]) for i, p in enumerate(pal) if (k := re.match(r'mcslime:labyrinth_copper_trim\[.*?part=(\d+)', p))}
            bars = {i: self.bars(book[k]) for i, k in part.items()}
            for p, c in zip(P.tolist(), C.tolist()):
                for a, R, h in bars.get(c, ()):
                    mid.append(a + p)
                    turn.append(R)
                    half.append(h)
        self.mid, self.turn, self.half = np.array(mid), np.array(turn), np.array(half)
        self.tree = cKDTree(self.mid)

    @staticmethod
    def bars(text):
        out = []
        for e in json.loads(text):
            if 'from' not in e or any(f['texture'].startswith('#glass') for f in e['faces'].values()):
                continue
            R, lo, hi = trim.spin(e), np.array(e['from'], float), np.array(e['to'], float)
            o = np.array((e.get('rotation') or {'origin': (lo + hi) / 2})['origin'], float)
            out.append(((o + R @ ((lo + hi) / 2 - o)) / 16, R, (hi - lo) / 32))
        return out

    def first(self, p, d, far, step=.03):
        """how far from p along d the next wall or bar is, None: further than far"""
        T = np.arange(0, far + step, step)
        X = p + d * T[:, None]
        hit = np.array([tuple(x) in self.full for x in np.floor(X + 1e-4 * d).astype(int).tolist()])
        c = np.array(self.tree.query_ball_point(p + d * far / 2, far / 2 + 2.4), int)
        if len(c):
            L = np.einsum('nji,mnj->mni', self.turn[c], X[:, None] - self.mid[c])
            hit |= (np.abs(L) <= self.half[c] + .004).all(2).any(1)
        return float(T[hit.argmax()]) if hit.any() else None
