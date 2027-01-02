"""play_bay.py: the playroom's bay window (terr_play). Its one sheet of glass stood .7 of a block before the bars, in the room, so that one saw past its edge; it is laid again in the middle of
the bars, from the sill to the arch. Run once on the finished file: python -W ignore scripts/sr2/play_bay.py [--dry]"""
import collections
import json
import os
import pickle
import re
import sys
import tempfile
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import copper_trim as trim
import trim_mend
from glass_weld import crossed

NAME = 'terr_play'
OLD = np.array([(451.62, -69.52), (456.46, -59.85), (456.94, -58.84), (457.83, -57.53), (459.1, -56.59), (460.61, -56.09), (462.19, -56.08), (463.69, -56.59), (471.67, -60.61)])   # the sheet from above
OUT = .71                                                              # from there to the middle of the bars
#       along the sheet from its first corner: the heights of its corners, from the middle of the sill to the middle of the arch
LEFT = {-.28: (173.55, 175.4), -.05: (173.6, 175.2, 176.8), .42: (173.64, 175.6, 177.98), 1.05: (173.77, 175.8, 177.4, 178.95), 1.87: (173.95, 176, 178, 179.72), 2.99: (174.2, 176, 178, 180.44),
        4.1: (174.46, 176.5, 178.5, 180.84), 5.3: (174.72, 177, 179, 181.0)}


def moved():
    """the same line at the bars"""
    d = np.diff(OLD, axis=0)
    d /= np.linalg.norm(d, axis=1)[:, None]
    n = np.c_[-d[:, 1], d[:, 0]]
    out = [OLD[0] + OUT * n[0]]
    for i in range(1, len(OLD) - 1):
        m = n[i - 1] + n[i]
        out.append(OLD[i] + OUT * m * 2 / (m @ m))
    return np.array(out + [OLD[-1] + OUT * n[-1]])


def sheet():
    line = moved()
    run = np.r_[0, np.cumsum(np.linalg.norm(np.diff(line, axis=0), axis=1))]
    cols = dict(LEFT)
    for a, b in zip(run, run[1:]):
        k = max(1, int(np.ceil((b - a) / 1.5)))
        for s in np.linspace(a, b, k + 1):
            if s > 6:
                cols[round(float(s), 4)] = (174.7 + .3 * max(0, min(1, (s - 6) / 5.4)) * (s < 11.7), 177, 179, 181.03)

    def at(s, y):
        i = int(np.clip(np.searchsorted(run, s, 'right') - 1, 0, len(run) - 2))
        x, z = line[i] + (line[i + 1] - line[i]) * (s - run[i]) / (run[i + 1] - run[i])
        return np.round(np.array([x, y, z]) * 512) / 512
    keys, out = sorted(cols), []
    for s, t in zip(keys, keys[1:]):
        a, b = [at(s, y) for y in cols[s]], [at(t, y) for y in cols[t]]
        i = j = 0
        while i < len(a) - 1 or j < len(b) - 1:
            if j == len(b) - 1 or i < len(a) - 1 and a[i + 1][1] <= b[j + 1][1]:
                out.append(np.array([a[i], b[j], a[i + 1]]))
                i += 1
            else:
                out.append(np.array([a[i], b[j], b[j + 1]]))
                j += 1
    return out


def main():
    book = trim.book()
    at, size, P, C, pal = trim_mend.building(NAME)
    full = {tuple(p): pal[c] for p, c in zip(P.tolist(), C.tolist()) if not pal[c].endswith(':air')}
    cells = {c: int(re.search(r'part=(\d+)', s)[1]) for c, s in full.items() if 'copper_trim' in s}
    low, high = tuple(at.tolist()), tuple((at + size).tolist())
    free = lambda c: (c in cells or c not in full) and all(a <= x < b for a, x, b in zip(low, c, high))

    def away(q):
        """from the old sheet, seen from above"""
        best = 9
        for a, b in zip(OLD, OLD[1:]):
            t = np.clip((q - a) @ (b - a) / ((b - a) @ (b - a)), 0, 1)
            best = min(best, np.linalg.norm(a + t * (b - a) - q))
        return best
    keep, touched, n = {}, set(), collections.Counter()
    first, along = OLD[0], (OLD[1] - OLD[0]) / np.linalg.norm(OLD[1] - OLD[0])
    for c, k in cells.items():
        if not (449 < c[0] < 474 and 171 < c[1] < 183 and -72 < c[2] < -54):
            continue
        els = []
        for e in json.loads(book[k]):
            if 'corners' in e:
                q = np.array(e['corners']) / 16 + c
                pane = not e['faces'] or 'glass' in e['faces']['up']['texture']
                if pane and max(away(x[[0, 2]]) for x in q) < .09 and q[:, 1].min() > 174.8:
                    n['glass' if e['faces'] else 'body'] += 1
                    touched.add(c)
                    continue
            elif e['faces'] and next(iter(e['faces'].values()))['texture'].startswith('#wall'):
                m = (np.array(e['from']) + e['to']) / 32 + c                   # the stone laid under the old sheet, within the bars
                s = (m[[0, 2]] - first) @ along
                if .3 < s < 5.5 and 173.6 < m[1] < 175.2 and away(m[[0, 2]]) < .6:
                    n['wall'] += 1
                    touched.add(c)
                    continue
            els.append(e)
        keep[c] = els
    shown, body, sad = collections.defaultdict(list), collections.defaultdict(list), 0
    near = list(np.ndindex(5, 5, 5))
    T = sheet()
    for t in T:
        on = crossed(t)
        lo, hi = t.min(0), t.max(0)
        f = np.floor(t.mean(0)).astype(int) - 2
        who = [c for c in (tuple((f + d).tolist()) for d in near) if free(c) and (lo >= np.array(c) - 1).all() and (hi <= np.array(c) + 2).all()]
        bars = lambda c: any('from' in e for e in (keep.get(c) or (json.loads(book[cells[c]]) if c in cells else ())))
        who.sort(key=lambda c: (bars(c), -on.get(c, 0), np.linalg.norm(np.array(c) + .5 - t.mean(0))))
        if not who:
            sad += 1
            continue
        shown[who[0]].append(t)
        for c, k in on.items():
            if c != who[0] and k > 1 and free(c):
                body[c].append(t)
    was, new = {}, {}
    for c in touched | set(shown) | set(body):
        els = list(keep[c]) if c in keep else json.loads(book[cells[c]]) if c in cells else []
        px = lambda t: [[round(float(x), 5) for x in q] for q in (t - np.array(c)) * 16]
        for t in shown.get(c, ()):
            els += [{'corners': px(t), 'faces': {'up': {'texture': '#glass_plain'}}}, {'corners': px(t[::-1]), 'faces': {'up': {'texture': '#glass_plain'}}}]
        els += [{'corners': [[round(x, 1) for x in q] for q in px(t)], 'faces': {}} for t in body.get(c, ())]
        was[c] = cells.get(c, -1)
        new[c] = '[' + ','.join(sorted(json.dumps(e, separators=(',', ':')) for e in els)) + ']' if els else None
    print('taken out', dict(n), 'laid', len(T), 'nobody can draw', sad, 'cells', len(new), 'longest side', max(np.linalg.norm(t[i] - t[i - 1]) for t in T for i in range(3)).round(2))
    if '--dry' not in sys.argv:
        f = os.path.join(tempfile.mkdtemp(), NAME + '.pkl')
        pickle.dump((NAME, was, new), open(f, 'wb'))
        # a strip the last mend laid twice (it is not in any published file)
        k = 86099
        e = json.loads(book[k])
        if len(sys.argv) > 1 and sys.argv[1] == '--strip' and len(e) == 9:
            del e[8]
            del trim.book.at[book[k]]
            book[k] = json.dumps(e, separators=(',', ':'))
            trim.book.at[book[k]] = k
        trim_mend.put([f])


if __name__ == '__main__':
    main()
