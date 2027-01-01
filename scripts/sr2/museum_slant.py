"""The round piece of stone between the Terrarium museum's balcony and the block over it becomes one straight slant of 45 degrees (the user, 2027-01-01: a slant will do there).
It goes into the finished file, since terr_museum_70.py no longer makes the same file again:  python scripts/sr2/museum_slant.py"""
import collections
import json
import os
import pickle
import tempfile

import numpy as np

import copper_trim as trim
import trim_mend

NAME = 'terr_museum'
OLD = np.array([(399.4, 172.0, -161.6), (402.6, 175.5, -158.1)])        # the middles of the round one's pieces
MID, X = np.array([401.0, 174.5, -160.5]), (399.03, 402.97)            # from the balcony's end (y 172..174, z -162) to the block's foot (y 176, z -160..-158)
LONG, HIGH, FINE = 5.63, 2 ** .5, (4, 6, 2)                              # 4 up and 4 over, less a hair: then a cell beside can still draw the ends
ALONG, OUT = np.array([0, 1, 1]) / 2 ** .5, np.array([0, 1, -1]) / 2 ** .5


def middle(cell, e):
    lo, hi = np.array(e['from'], float), np.array(e['to'], float)
    o = np.array((e.get('rotation') or {'origin': (lo + hi) / 2})['origin'], float)
    return (o + trim.spin(e) @ ((lo + hi) / 2 - o)) / 16 + cell


def piece(cell, mid, half, seen):
    """a box along the slant; x: across, y: the way the slab looks up, z: along it"""
    at, h = (mid - cell) * 16, half * 16
    look = {'up': 'wall90', 'down': 'wall60', 'east': 'wall70', 'west': 'wall70'}
    size = {'up': (h[0], h[2]), 'down': (h[0], h[2]), 'east': (h[2], h[1]), 'west': (h[2], h[1])}
    return {'from': (at - h).round(3).tolist(), 'to': (at + h).round(3).tolist(), 'rotation': {'origin': at.round(3).tolist(), 'x': -45.0, 'y': 0.0, 'z': 0.0}, 'shade_direction_override': 'up',
            'faces': {f: {'uv': [0, 0, round(2 * size[f][0], 2), round(2 * size[f][1], 2)], 'texture': '#' + look[f]} for f in seen}}


def main():
    book = trim.book()
    at, size, P, C, pal = trim_mend.building(NAME)
    full = {tuple(p): pal[c] for p, c in zip(P.tolist(), C.tolist()) if not pal[c].endswith(':air')}
    part = {c: int(s.split('part=')[1].split(',')[0].rstrip(']')) for c, s in full.items() if s.startswith(trim.TRIM if hasattr(trim, 'TRIM') else 'mcslime:labyrinth_copper_trim')}
    els, touched, out = {}, set(), 0
    for c, k in part.items():
        if not all(a - 2 <= v <= b + 2 for a, v, b in zip(OLD[0], c, OLD[1])):
            continue
        els[c] = json.loads(book[k])
        keep = [e for e in els[c] if 'from' not in e or not next(iter(e['faces'].values()), {'texture': ''})['texture'].startswith('#stone') or not ((middle(c, e) >= OLD[0]) & (middle(c, e) <= OLD[1])).all()]
        if len(keep) < len(els[c]):
            out += len(els[c]) - len(keep)
            els[c] = keep
            touched.add(c)
    assert out == 24, out
    new, n = collections.defaultdict(list), FINE
    half = np.array([(X[1] - X[0]) / 2 / n[0], HIGH / 2 / n[2], LONG / 2 / n[1]])
    free = lambda c: c in part or c not in full
    for i in range(n[0]):
        for j in range(n[1]):
            for k in range(n[2]):
                m = MID + np.array([1, 0, 0]) * half[0] * (2 * i + 1 - n[0]) + ALONG * half[2] * (2 * j + 1 - n[1]) + OUT * half[1] * (2 * k + 1 - n[2])
                home = np.floor(m).astype(int)
                seen = [f for f, on in (('up', k == n[2] - 1), ('down', k == 0), ('west', i == 0), ('east', i == n[0] - 1)) if on]
                near = sorted((tuple((home + np.array(d) - 1).tolist()) for d in np.ndindex(3, 3, 3)), key=lambda c: np.linalg.norm(np.array(c) + .5 - m))
                who = [c for c in near if free(c) and ((m - c - .59) >= -1).all() and ((m - c + .59) <= 2).all()]
                corners = [m + np.array([a * half[0], 0, 0]) + OUT * b * half[1] + ALONG * d * half[2] for a in (-.9, .9) for b in (-.9, .9) for d in (-.9, .9)]
                if all(trim_mend.solid(full.get(tuple(np.floor(q).astype(int).tolist()), 'minecraft:air')) for q in corners):
                    continue                                           # its ends lie inside the stone
                if not who:
                    print('no cell for', np.round(m, 2).tolist(), seen, full.get(tuple(home.tolist())))
                    continue
                new[who[0]].append(piece(who[0], m, half, seen))
                if who[0] != tuple(home.tolist()) and free(tuple(home.tolist())):
                    new[tuple(home.tolist())].append(dict(piece(tuple(home.tolist()), m, half, ()), faces={}))
    was, now = {}, {}
    for c in touched | set(new):
        e = els.get(c, []) + new.get(c, [])
        was[c] = part.get(c, -1)
        now[c] = '[' + ','.join(sorted(json.dumps(f, separators=(',', ':')) for f in e)) + ']' if e else None
    print(NAME, 'round pieces out', out, 'slant', sum(map(len, new.values())), 'cells', len(now))
    f = os.path.join(tempfile.mkdtemp(), NAME + '.pkl')
    pickle.dump((NAME, was, now), open(f, 'wb'))
    trim_mend.put([f])


if __name__ == '__main__':
    main()
