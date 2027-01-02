"""The last narrow gaps beside the Terrarium's glass (the user, 2027-01-01: round glass may have no holes), found by looking along straight lines from inside to outside.
It goes into the finished files, after glass_weld.py and museum_slant.py:  python scripts/sr2/glass_gaps.py [building ...] [--dry]"""
import collections
import json
import os
import pickle
import tempfile

import numpy as np

import copper_trim as trim
import glass_weld as weld
import trim_mend

UP = np.array([0., 1, 0])
STONE = 'mcslime:labyrinth_sky_smooth'


def gazebo(full):
    """the slot behind the glass west wall is open at both ends, where the north and the south wall begin one block further in; and a niche over the arch of a bay"""
    free, blocks = lambda *c: c not in full, {}
    for z, inner in ((-196, -195), (-138, -139)):
        for y in range(150, 190):
            if free(478, y, z) and free(478, y, inner) and not free(479, y, z) and not free(477, y, inner):
                blocks[478, y, z] = ('block', STONE)
                if free(477, y, z):
                    blocks[477, y, z] = ('block', STONE)
    blocks.update({(x, y, -175): ('block', STONE) for x in (549, 550) for y in (188, 189)})
    return blocks, []


def museum(full):
    """a strip of the old wall of whole glass blocks right behind the dome's own glass: two layers, drawn in an order that changes from pane to pane"""
    blocks = {(450, y, z): None for y in range(168, 181) for z in (-185, -184, -183)}
    assert all(full[c] == 'mcslime:labyrinth_dome_glass' for c in blocks)
    return blocks, []


def tower(full):
    """round the copper frame of every tall window a collar of stone: the wall's own blocks end a hand's breadth beside it"""
    import terr_tower_70 as T
    for a, h in T.WINDOWS:
        d = T.ray(np.radians(a))
        t = np.cross(UP, d)
        m = T.C + d * (T.R + .16) + UP * h
        for s in (-1, 1):
            trim.arc(m + UP * s * 3.0, t * 1.66, UP * s * 1.66, d, 0, 180, .8, .26, 'stone', step=1.2)
            trim.bar(m + t * s * 1.66 - UP * 3.0, m + t * s * 1.66 + UP * 3.0, d, .8, .26, 'stone', step=1.5)
    return {}, []


def secrets(full):
    """the vault's glass ends a finger before the great stone arch: on into it"""
    A = np.radians(np.linspace(0, 180, 13))
    P = [np.array([384 - 6 * np.cos(a), 150 + 6 * np.sin(a), 0]) for a in A]
    back, front = np.array([0, 0, -57.5]), np.array([0, 0, -57.8])
    return {}, [[p + back, q + back, q + front, p + front] for p, q in zip(P, P[1:])]


def play(full):
    """one end of the second wavy window: its glass stops before the frame"""
    at = lambda s, y: np.array([451.96 + .447 * s, y, -68.85 + .894 * s])
    return {}, [[at(0, 175), at(0, 177), at(-.59, 178.01), at(-.75, 178.01), at(-.75, 175)], [at(-.59, 178.01), at(-.1, 180.01), at(-.3, 180.3), at(-.75, 179.2), at(-.75, 178.01)]]


def bells(full):
    """one stone missing in the wall behind the garden hall's round glass"""
    assert (-262, 167, -305) not in full
    return {(-262, 167, -305): ('block', STONE)}, []


def bell(full):
    """terr_bell: the piece of the round window that only the curled plant's own part had; curl_plants.py draws no glass any more, or there were two panes where the plant goes through"""
    y = 157.334, 159, 160.666, 162.334
    l, r = (506.5527, -235.0879), (507.2266, -235.8652)
    return {}, [[(l[0], a, l[1]), (r[0], a, r[1]), (r[0], b, r[1]), (l[0], b, l[1])] for a, b in zip(y, y[1:])]


def gate(full):
    """the round window over the gate's door: its pane was left out all the way up where the glass dome stands in it, so above the dome and beside it one saw through"""
    glass, blocks, panes = 'mcslime:labyrinth_dome_glass', {}, []
    for z in range(-153, -134):
        for y in range(167, 176):
            s, c = z + .5 + 143.5, (269, y, z)
            if (1.4 / 8.5) ** 2 + (s / 8.5) ** 2 + ((y - 166.5) / 7) ** 2 <= 1 or np.hypot(s, y - 165) >= 13.6:      # in the dome; in the wall
                continue
            old = full.get(c, '')
            if old.startswith(trim_mend.TRIM) and y < 175 or c[1:] in ((175, -147), (175, -141)):                    # a rib of the dome goes through: a pane in the middle of the cell
                panes.append([np.array([269.5, y + a, z + b]) for a, b in ((0, 0), (0, 1), (1, 1), (1, 0))])
            elif old != glass and not trim_mend.solid(old or 'minecraft:air'):
                blocks[c] = ('block', glass)
    return blocks, panes


def gate_thin(full):
    """the wall round that window is seven stones deep and stands four of them behind the glass (the user, 2027-01-02: seen from inside the window is too thick):
    one stone behind the glass is left, with a round copper frame over the steps of its edge. Where the hall's wall joins on it stays as deep as it was"""
    solid, blocks = lambda *c: trim_mend.solid(full.get(c, 'minecraft:air')), {}
    for z in range(-165, -122):
        for y in range(167, 187):
            r = np.hypot(z + .5 + 143.5, y + .5 - 165.5)
            if 13.6 < r < 20.6 and not (r > 15 and any(solid(274, y + b, z + a) for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)))):
                blocks.update({(x, y, z): None for x in (271, 272, 273) if solid(x, y, z)})
    trim.arc(np.array([271., 165.5, -143.5]), np.array([0, 0, 13.4]), UP * 13.4, np.array([1., 0, 0]), 6.5, 173.5, 1.2, .3)
    return blocks, []


def gate_clear(full):
    """that window from inside again (the user: what one sees through it is a jumble): a dome of whole glass blocks in front of one sees and another half behind, a second pane round it, twelve bars,
    half of them ending in the air. Now one layer of large panes, bulging out only in front, and five bars that all meet: the dome's edge, three over its front, one up to the frame"""
    book, blocks = trim.book(), {}
    for (x, y, z), s in full.items():
        r = np.hypot(z + .5 + 143.5, y + .5 - 165.5)
        if not (258 <= x <= 275 and 165 <= y <= 180 and r < 16):
            continue
        if s == 'mcslime:labyrinth_dome_glass' and y > 166 and x < 275 or 'cypress_leaves' in s and x > 272:
            blocks[x, y, z] = None
        elif s.startswith(trim_mend.TRIM):
            was = json.loads(book[int(s.split('part=')[1].split(',')[0].rstrip(']'))])
            els = [e for e in was if not loose(e, (x, y, z))]
            if len(els) < len(was):
                blocks[x, y, z] = '[' + ','.join(sorted(json.dumps(e, separators=(',', ':')) for e in els)) + ']' if els else None
    c, side = np.array([269.5, 167., -143.5]), np.array([0, 0, 1.])
    out = np.array([-1., 0, 0])
    edge = lambda a, r=8.7, h=7.3: c + side * r * np.cos(a) + UP * h * np.sin(a)
    rim = lambda a: np.array([269.5, 165.5, -143.5]) + side * 14.35 * np.cos(a) + UP * 14.35 * np.sin(a)
    panes, n = [], 30
    low = np.arcsin(1.5 / 14.35)
    for i in range(n):                                                                       # the flat pane between the dome and the frame
        a, b = np.pi * i / n, np.pi * (i + 1) / n
        A, B = (low + (np.pi - 2 * low) * k / n for k in (i, i + 1))
        for u, v in ((k / 5, (k + 1) / 5) for k in range(5)):
            panes.append([edge(a) * (1 - u) + rim(A) * u, edge(a) * (1 - v) + rim(A) * v, edge(b) * (1 - v) + rim(B) * v, edge(b) * (1 - u) + rim(B) * u])
    ball = lambda a, e: c + (side * np.cos(a) + out * np.sin(a)) * 8.7 * np.cos(e) + UP * 7.3 * np.sin(e)
    for i in range(12):                                                                      # and the dome's front
        for k in range(6):
            a, b, e, f = (np.radians(15 * q) for q in (i, i + 1, k, k + 1))
            panes.append([ball(a, e), ball(b, e), ball(b, f), ball(a, f)][:3 if k == 5 else 4])
    trim.arc(c, side * 8.84, UP * 7.44, out, 0, 180, .5, .5)                                 # its glass ends inside this bar
    a = np.linspace(0, 180, 46)                                                              # the frame: SR2's stood a little to one side and went into the stones there
    ray = [side * np.cos(np.radians(v)) + UP * np.sin(np.radians(v)) for v in a]
    trim.line([np.array([268.91, 165.5, -143.5]) + d * (13.46 - .36 * min(1, v / 13)) for v, d in zip(a, ray)], ray, [out] * len(ray), .52, .5)
    for a in (45, 90, 135):
        t = side * np.cos(np.radians(a)) + out * np.sin(np.radians(a))
        trim.arc(c, t * 9, UP * 7.6, np.cross(t, UP), 0, 79, .5, .5)
    trim.arc(c + UP * 7.46, side * 1.7, out * 1.7, UP, 0, 180, .5, .45)
    trim.bar(c + [-.2, 7.7, 0], c + [-.2, 12.0, 0], out, .5, .5)
    return blocks, panes


def loose(e, cell):
    """is this piece of a part one of the old bars and panes in the round window: all of them but the frame itself"""
    if 'corners' in e:
        m = np.mean(e['corners'], 0)
    else:
        m = (np.array(e['from'], float) + e['to']) / 2
        if 'rotation' in e:
            o = np.array(e['rotation']['origin'], float)
            m = trim.spin(e) @ (m - o) + o
    m = m / 16 + cell
    r = np.hypot(m[2] + 143.5, m[1] - 165.5)
    return 259 < m[0] < 275.05 and m[1] > 166.95 and r < 14.6 and not (r > 13 and m[0] > 270.9) or abs(m[0] - 268.91) < .05 and 13 < r < 14.6 and m[1] > 165.5


def bent(full):
    """terr_jungle: the bent window of the round room. The hole for it was cut a hair too shallow (terr_jungle_70.window), so of each of the twelve pieces of the outer face
    the corners stayed: behind the glass stood strips of wall, floor to top, one of them every 15 degrees"""
    book, blocks = trim.book(), {}
    for (x, y, z), s in full.items():
        if s.startswith(trim_mend.TRIM) and 7.5 < np.hypot(x + .5 - 431.5, z + .5 + 58.5) < 10.5 and 143 < y < 151:
            was = json.loads(book[int(s.split('part=')[1].split(',')[0].rstrip(']'))])
            els = [e for e in was if not strip(e, (x, y, z))]
            if len(els) < len(was):
                blocks[x, y, z] = '[' + ','.join(sorted(json.dumps(e, separators=(',', ':')) for e in els)) + ']' if els else None
    return blocks, []


def strip(e, cell):
    if 'corners' in e or '#wall70' not in json.dumps(e['faces']):
        return False
    m = (np.array(e['from'], float) + e['to']) / 32 + cell
    a = np.degrees(np.arctan2(m[2] + 58.5, m[0] - 431.5)) % 360
    return 8.5 < np.hypot(m[0] - 431.5, m[2] + 58.5) < 8.85 and 193.5 < a < 251.5 and 145.05 < m[1] < 149.05


def snap(q, glass, near=.02):
    """the corner of the glass that is there already, where one lies that near: a hair's breadth between two panes shows as a dark line (seen in the game)"""
    q = np.round(np.asarray(q, float) * 512) / 512
    d = np.linalg.norm(glass - q, axis=1) if len(glass) else np.array([near])
    return glass[d.argmin()] if d.min() < near else q


def made(name, plan):
    _, _, P, C, pal = trim_mend.building(name)
    full = {tuple(p): pal[c] for p, c in zip(P.tolist(), C.tolist()) if not pal[c].endswith(':air')}
    part = {c: int(s.split('part=')[1].split(',')[0].rstrip(']')) for c, s in full.items() if s.startswith(trim_mend.TRIM)}
    trim.WAITING.clear()
    blocks, panes = plan(full)
    bars = list(trim.WAITING)
    trim.WAITING.clear()
    book, els, lost = trim.book(), collections.defaultdict(list), 0
    free = lambda c: c in blocks and not isinstance(blocks[c], tuple) or c not in blocks and (c in part or c not in full)
    clear = lambda c: c in part and c not in blocks and 'glass' in book[part[c]]
    for piece in bars:
        mid, axes, half = piece[:3]
        reach = (np.abs(np.asarray(axes)) * np.asarray(half)[:, None]).sum(0) + .03
        ends = [mid + axes[0] * half[0] * i + axes[1] * half[1] * j + axes[2] * half[2] * k for i in (-.9, 0, .9) for j in (-.9, 0, .9) for k in (-.9, .9)]
        if all(trim_mend.solid(full.get(tuple(np.floor(q).astype(int).tolist()), 'minecraft:air')) for q in ends):
            continue
        home = np.floor(mid).astype(int)
        who = [c for c in (tuple((home + np.array(d) - 1).tolist()) for d in np.ndindex(3, 3, 3)) if free(c) and ((mid - c - reach) >= -1).all() and ((mid - c + reach) <= 2).all()]
        if not who:
            lost += 1
            print('  no cell for the bar at', np.round(mid, 2).tolist())
            continue
        c = min(who, key=lambda c: (clear(c), np.linalg.norm(np.array(c) + .5 - mid)))
        els[c].append(trim.element(np.array(c), piece))
    glass = np.array([np.array(q) / 16 + c for c, k in part.items() if panes and c not in blocks and 'glass' in book[k] for e in json.loads(book[k]) if 'corners' in e and e['faces'] for q in e['corners']])
    for p in panes:
        W = {i: snap(q, glass) for i, q in enumerate(p)}
        way = trim.unit(np.cross(W[1] - W[0], W[2] - W[0]))
        for t in weld.triangles(list(W), W, way):
            on = weld.crossed(t)
            who = [c for c, _ in on.most_common() if free(c) and (t.min(0) >= np.array(c) - 1).all() and (t.max(0) <= np.array(c) + 2).all()]
            if not who:
                lost += 1
                print('  no cell for the pane at', np.round(t.mean(0), 2).tolist())
                continue
            px = lambda c, q: [[round(float(v), 5) for v in x] for x in (q - np.array(c)) * 16]
            face = {'up': {'texture': '#glass_plain'}}
            els[who[0]] += [{'corners': px(who[0], t), 'faces': face}, {'corners': px(who[0], t[::-1]), 'faces': face}]
            for c, k in on.items():
                if c != who[0] and k > 1 and free(c):
                    els[c].append({'corners': px(c, t), 'faces': {}})
    was, now = {c: part.get(c, full.get(c, -1)) for c in blocks}, dict(blocks)
    for c, new in els.items():
        old = json.loads(blocks.get(c) or '[]') if c in blocks else json.loads(book[part[c]]) if c in part else []
        both = old + new
        e = trim_mend.abut([f for e in trim.apart([e for e in both if 'from' in e]) + [e for e in both if 'corners' in e] for f in trim_mend.fit(e)])
        was[c], now[c] = part.get(c, full.get(c, -1)), '[' + ','.join(sorted(json.dumps(f, separators=(',', ':')) for f in e)) + ']'
    print(f'{name:13} blocks {len(blocks)}, bars {len(bars)}, panes {len(panes)}, cells {len(els)}, without a cell {lost}')
    f = os.path.join(tempfile.mkdtemp(), name + '.pkl')
    pickle.dump((name, was, now), open(f, 'wb'))
    return f


if __name__ == '__main__':
    import sys
    only = [a for a in sys.argv[1:] if a[0] != '-']                                          # once for each building: a second time would lay the same again
    files = [made(n, p) for n, p in (('terr_gazebo', gazebo), ('terr_museum', museum), ('terr_tower', tower), ('terr_secrets', secrets), ('terr_play', play), ('dream_bells', bells), ('terr_gate', gate), ('terr_gate', gate_thin), ('terr_gate', gate_clear), ('terr_jungle', bent))
             if not only or n in only and p not in (gate_thin, gate_clear, bent) or p.__name__ in only]
    if '--dry' not in sys.argv:
        trim_mend.put(files)
