"""Round edges in a flat wall one block thick: the block labyrinth_round_pane.

SR2's windows are round and lie in walls; blocks alone draw them in steps (the user, twice: 「鋸齒」). A window is laid in whole blocks first. Then every
cell of its layer that a round edge runs through is cut here: glass on one side of the edge, on the other what the wall is there, or nothing. The cuts are
smooth_glass.py's, the same as the Waterworks': strips of 2 px. Along the edge lies a rim of turned pieces as deep as the wall, 4 px wide, so the strips'
ends show from nowhere: not from the front, not through the glass. In front of the rim runs the brass ring, on both sides; the edge lies in the middle
of its band.

  p = Panes('dream_garden_hall')                  the building the parts belong to
  p.cut(G, 'x', at, edges, what)                  one layer: axis and at as in dream_kit.bows
  p.mend(G, 'x', at, '-', arcs)                   what the brass rings before the layer leave out of these arcs: a cell holds one piece of a ring, so
                                                  where one runs into another it stopped at the border. Short pieces stand out from the wall there
  p.roof(G, centre, r, y, high, a, b, ribs)       a round roof of glass over a way that bends, with bronze ribs: see there
  p.write()                                       models, block states, LabyrinthRoundPaneData.java

edges: ring(d, middle, a, b)  behind the brass ring labyrinth_brass_ring_d<d>, from bearing a to b, degrees anticlockwise from +h, rim of bronze
       edge(r, middle, a, b)  a plain one, r in cells, rim of the wall's stone
       line(way, at, lo, hi, ring=d)  a straight one, level (way 'h') at height at, or upright ('y') at h = at. ring: behind a straight piece of that ring
free: nothing but air lies beyond: there the rim is as wide as the brass, or one would look into a groove between the two rings
what(h, y): the block at a point of the layer, a real number of cells; '' or None for nothing. h is z or x.
A cell where a brass ring lies already (in a niche of the wall) keeps it: its model is drawn with the part.

The stone's picture is the wall's own (its _ctm sheet, the tile of the cell), so a structure must stand where its script has it, to 8 blocks.
Which part belongs to which building is kept in round_pane_parts.json: a building that is built anew takes its own numbers again, the others keep theirs,
so any one of the scripts can be run alone. There is no item, and the structures cannot be turned.
"""
import json
import math
import os
import re

import numpy as np

import bridge_arch_model as arches
import copper_trim
import round_lining_model as lining
import smooth_glass
from dream_kit import FULL, RING_WIDTH, ring_cells

NAME = 'labyrinth_round_pane'
GLASS = 'mcslime:labyrinth_dome_glass'
HERE = os.path.dirname(os.path.abspath(__file__))
PARTS = os.path.join(HERE, 'round_pane_parts.json')
FOLDER = os.path.join(arches.ROOT, 'models', 'block', NAME)
HALF = 2                                                                # px of the rim to either side of the edge
OUT = .5                                                                # and before the wall; every second piece a quarter more, so no two faces share a plane
LONG = 10                                                               # px: a rim's piece along the curve, about


def ring(d, middle, a=0, b=360, free=False):
    return 'arc', 8 * d - RING_WIDTH[d] / 2, middle, a, b, 'bronze', RING_WIDTH[d] / 2 - .3 if free else HALF


def edge(r, middle, a=0, b=360):
    return 'arc', r * 16, middle, a, b, 'stone', HALF


def line(way, at, lo, hi, ring=None, side=1, free=False):
    """side: 1 if the ring's outer edge lies above (or beyond) the line `at`, which is that outer edge; -1 if below"""
    return 'line', way, at * 16 - (side * RING_WIDTH[ring] / 2 if ring else 0), lo * 16, hi * 16, 'bronze' if ring else 'stone', RING_WIDTH[ring] / 2 - .3 if free else HALF, side


def copper(n, more):
    """a rib's face that looks along n: light from above, painted in"""
    k = 2 + more * (abs(n[1]) < .5) + 2 * (n[1] > .5) - (n[1] < -.5)
    return {'uv': [0, 0, 16, 16], 'texture': '#b_' + lining.TONES[k]}


def overlap(p, q):
    out = [(max(a[0], b[0]), max(a[1], b[1]), min(a[2], b[2]), min(a[3], b[3])) for a in p for b in q]
    return [r for r in out if r[0] < r[2] and r[1] < r[3]]


def joined(rects):
    """strips side by side that are equally long, as one"""
    for u, v in ((0, 1), (1, 0)):
        done = []
        for r in sorted(rects, key=lambda r: (r[v], r[v + 2], r[u])):
            if done and done[-1][v] == r[v] and done[-1][v + 2] == r[v + 2] and done[-1][u + 2] == r[u]:
                done[-1][u + 2] = r[u + 2]
            else:
                done.append(list(r))
        rects = done
    return rects


class Panes:
    def __init__(self, of):
        self.of, self.cells = of, {}

    def cut(self, G, axis, at, edges, what, sides='-+', keep=lambda h, y: True):
        """Puts the block into every cell of the layer that an edge runs through. sides: which faces of the wall can be seen; keep(h, y): the cells it may take"""
        rims, runs = {}, {}
        for n, e in enumerate(edges):
            if e[0] == 'arc':
                _, r, (h, y), a, b, _, far = e
                spot = lambda t: (h * 16 + r * math.cos(math.radians(t)), y * 16 + r * math.sin(math.radians(t)))
                k = max(1, math.ceil(math.radians(b - a) * r / LONG))
                pieces = [(*spot(a + (i + .5) * (b - a) / k), a + (i + .5) * (b - a) / k, 2 * (r + far) * math.tan(math.radians((b - a) / k / 2)) + .1, i) for i in range(k)]
                fine = [spot(t) for t in np.linspace(a, b, max(2, int(math.radians(b - a) * r * 2)))]
            else:
                _, way, v, lo, hi, _, far, up = e
                k = max(1, round((hi - lo) / 16))
                on = lambda t: (t, v) if way == 'h' else (v, t)
                pieces = [(*on(lo + (i + .5) * (hi - lo) / k), (90 if way == 'h' else 0) + (0 if up > 0 else 180), (hi - lo) / k, 0) for i in range(k)]
                fine = [on(t) for t in np.arange(lo + .25, hi, .5)]
            for p in pieces:
                rims.setdefault((math.floor(p[0] / 16), math.floor(p[1] / 16)), []).append((n, p))
            for u, v in fine:
                c = math.floor(u / 16), math.floor(v / 16)
                runs.setdefault(c, {}).setdefault(n, 0)
                runs[c][n] += 1
        for c in sorted({c for c, by in runs.items() if max(by.values()) >= 6} | set(rims)):
            if not keep(*c):
                continue
            here = [n for n, k in runs.get(c, {}).items() if k >= 6]
            p = (at, c[1], c[0]) if axis == 'x' else (c[0], c[1], at)
            parts = [[(0, 0, 16, 16)]]
            for n in here:
                e = edges[n]
                if e[0] == 'arc':
                    m = e[2][0] * 16 - c[0] * 16, e[2][1] * 16 - c[1] * 16
                    halves = [smooth_glass.cut(1, 1, m, e[1], inside).get((0, 0), []) for inside in (True, False)]
                else:
                    t = min(16, max(0, round(e[2] - 16 * c[e[1] == 'h'])))
                    halves = [[(0, 0, 16, t)], [(0, t, 16, 16)]] if e[1] == 'h' else [[(0, 0, t, 16)], [(t, 0, 16, 16)]]
                parts = [q for part in parts for q in (overlap(part, half) for half in halves) if q]
            grid, by = np.zeros((16, 16), bool), {}
            for rects in parts:
                votes = {}
                for u0, v0, u1, v1 in rects:
                    for u in range(u0, u1):
                        for v in range(v0, v1):
                            s = what(c[0] + (u + .5) / 16, c[1] + (v + .5) / 16) or ''
                            votes[s] = votes.get(s, 0) + 1
                s = max(votes, key=votes.get)
                if s:
                    by.setdefault(s, []).extend(rects)
                    for u0, v0, u1, v1 in rects:
                        grid[u0:u1, v0:v1] = True
            U, V = np.indices((16, 16)) + .5
            if len(by) == 1 and GLASS not in by and grid.all() and not any('stone' in edges[n] for n in here):
                continue                                                # the ring lies on one and the same wall here
            for n, (u, v, t, w, _) in rims.get(c, []):
                x, y = U - u + 16 * c[0], V - v + 16 * c[1]
                t = math.radians(t)
                out = x * math.cos(t) + y * math.sin(t)
                grid |= (-HALF <= out) & (out <= edges[n][6]) & (abs(y * math.cos(t) - x * math.sin(t)) <= w / 2)
            stone, glass = [], []
            for s, rects in by.items():
                for r in joined(rects) if sides else ():                # inside a thicker wall only the rim is seen
                    (glass if s == GLASS else stone).append(self.flat(axis, p, r, s, sides))
            rim = [e for n, q in rims.get(c, []) for e in self.rim(axis, c, edges[n][5], q, sides, edges[n][6], n % 3 * .08 + (edges[n][5] == 'stone') * .04)]     # where two edges meet their rims do not end in one plane
            mask = sum(1 << (i + 4 * j) for i in range(4) for j in range(4) if grid[i * 4:i * 4 + 4, j * 4:j * 4 + 4].sum() >= 8)
            ring = G.get(p, '') if 'brass_ring' in G.get(p, '') else ''
            self.put(G, p, axis, mask, stone, glass, rim, ring)

    def put(self, G, p, axis, mask, stone, glass, rim, ring=''):
        G[p] = f'mcslime:{NAME}[part=~{len(self.cells)}]'                # its number is not known before write()
        self.cells[p] = G, G[p], (axis, mask, stone, glass, rim, ring)

    def marks(self):
        """the states of the cells cut so far"""
        return {mark for _, mark, _ in self.cells.values()}

    def mend(self, G, axis, at, side, arcs):
        before = at + (1 if side == '+' else -1)
        way = {'x+': 'east', 'x-': 'west', 'z+': 'south', 'z-': 'north'}[axis + side]
        turn = 1 if way in ('west', 'south') else -1
        pos = lambda i, j, k: (k, j, i) if axis == 'x' else (i, j, k)

        def shown(u, v):
            """is there copper of a ring, or something solid, before the wall at this point"""
            i, j = math.floor(u / 16), math.floor(v / 16)
            s = G.get(pos(i, j, before), '')
            m = re.match(r'mcslime:labyrinth_brass_ring_d(\d+)\[cell=(\d+),facing=(\w+)', s)
            if not m:
                return s in FULL or 'round_corner' in s
            d = int(m[1])
            cx, cy = ring_cells(d)[int(m[2])]
            cx = cx if turn > 0 else d - 1 - cx
            r = math.hypot(u - 16 * (i - cx) - 8 * d, v - 16 * (j - cy) - 8 * d)
            return m[3] == way and 8 * d - RING_WIDTH[d] <= r <= 8 * d

        for d, (h, y), a, b in arcs:
            r, w = 8 * d - RING_WIDTH[d] / 2, RING_WIDTH[d]
            spot = lambda t: (h * 16 + r * math.cos(math.radians(t)), y * 16 + r * math.sin(math.radians(t)))
            n = math.ceil(math.radians(b - a) * r)                       # a px each
            gone = [not shown(*spot(a + (i + .5) * (b - a) / n)) for i in range(n)]
            i = 0
            while i < n:
                k = i
                while k < n and gone[k]:
                    k += 1
                if k - i >= 2:
                    i0, i1 = i - 1.5, k + 1.5                             # in under what goes on there
                    many = math.ceil((i1 - i0) / 8)
                    for q in range(many):
                        t = a + (i0 + (q + .5) * (i1 - i0) / many) * (b - a) / n
                        self.stub(G, axis, at, side, spot(t), t, (i1 - i0) / many, r, w)
                    self.mended = getattr(self, 'mended', 0) + 1
                i = k + 1

    def stub(self, G, axis, at, side, spot, t, long, r, w):
        c = math.floor(spot[0] / 16), math.floor(spot[1] / 16)
        p = (at, c[1], c[0]) if axis == 'x' else (c[0], c[1], at)
        if p not in self.cells:
            if G.get(p) != GLASS:                                       # a plain block: the brass ring's own end has to do
                return
            self.put(G, p, axis, 0xffff, [], [self.flat(axis, p, (0, 0, 16, 16), GLASS, '-+')], [])
        u, v = spot[0] - 16 * c[0], spot[1] - 16 * c[1]
        # all of it lies inside the rings' own cross-section: where a ring grows in here by itself (BrassRingModels) it covers this
        for wide, high, face, tone in ((w - .6, 1.8, 'mid', 'dark'), (w * .66, 2.9, 'light', 'mid'), (w * .3, 3.6, 'mid', 'light')):
            q = 2 * (r + wide / 2) * math.tan(long / r / 2) + .1
            e = self.turned(axis, (u, v), t, q, wide / 2, *((-high, .5) if side == '-' else (15.5, 16 + high)))
            flat = lambda tone: {'uv': [0, 0, round(min(16, q), 2), round(min(16, wide), 2)], 'texture': '#b_' + tone}
            self.cells[p][2][4].append({**e, 'faces': {'up': flat(tone), 'down': flat(tone), self.names(axis, side)[0][1]: flat(face)}})

    def roof(self, G, centre, r, y, high, a, b, ribs, keep=lambda p: True, later=()):
        """Half a tube of glass (its middle line at height y, r from the point centre = (x, z), high: its own radius) from bearing a to b, 0 east and 90 north,
        ribs: the bearings where a bronze rib runs over it; keep(point): what is wanted; later: cells that
        something else needs. The glass is one skin of triangles that share their corners and are
        of one colour (copper_trim.triangle), or it looks like tiles (the user, 2027-01-01: 「玻璃盡量大片不要有一塊一塊的感覺」). The other cells the glass passes
        through hold a part that draws nothing, so that nobody falls through"""
        up = np.array((0, 1., 0))
        out = lambda t: np.array((math.cos(math.radians(t)), 0, -math.sin(math.radians(t))))
        spot = lambda t, phi, q: np.array((centre[0], y, centre[1])) + out(t) * (r + q * math.cos(phi)) + up * q * math.sin(phi)
        low = math.radians(8)                                           # its feet stand in the beams
        groups = {}

        def lay(kind, group, mid, axes, half, paint):
            if keep(mid):
                groups.setdefault((kind, *group), []).append((mid, axes, half, paint))

        for t in ribs:
            k = math.ceil((math.pi - 2 * low) * high / .9)
            along = np.cross(up, out(t))
            for i in range(k):
                phi, step = low + (i + .5) * (math.pi - 2 * low) / k, (math.pi - 2 * low) / k
                n = out(t) * math.cos(phi) + up * math.sin(phi)
                for lo, hi, deep, more in ((-.52, .46, .28, 0), (-.34, .3, .37, 1), (-.16, .13, .45, 0)):       # a flat band and two ridges on both its sides, as SR2 has it
                    grow = i % 2 * .008
                    lay('rib', (t, i // 2), spot(t, phi, high + (lo + hi) / 2), (np.cross(n, along), n, along),
                        ((high + hi) * math.tan(step / 2) + .004, (hi - lo) / 2 + grow, deep + grow), lambda k, n, more=more: None if k == 0 else copper(n, more))
        held, taken = {}, 0
        todo = [(kind == 'rib', pieces) for (kind, *_), pieces in sorted(groups.items(), key=lambda g: g[0][0])]
        for rib, pieces in todo:
            mid = np.mean([p[0] for p in pieces], 0)
            home = np.floor(mid).astype(int)
            near = sorted(((np.abs(mid - home - d - .5).max(), tuple((home + d).tolist())) for d in np.ndindex(3, 3, 3) for d in [np.array(d) - 1]))
            made = ((c, [self.piece(c, *p) for p in pieces]) for _, c in near if c not in G)
            c, made = next(((c, es) for c, es in made if min(min(e['from']) for e in es) >= -16 and max(max(e['to']) for e in es) <= 32), (None, None))      # as far as a model may reach
            if c:
                held.setdefault(c, ([], []))[rib].extend({**e, 'shade_direction_override': 'north'} if rib else e for e in made)       # in the light of a wall's face, as the brass rings
            elif len(pieces) > 1:
                todo += [(rib, [p]) for p in pieces]
            else:
                taken += 1                                              # inside the walls or the beams
        skin = self.skin({**G, **dict.fromkeys(later, 'later')}, held, spot, keep, low, (a, b), high, math.radians(b - a) * (r + high))
        through = {}
        for t in np.arange(a, b, .2):
            for phi in np.arange(low, math.pi - low, .025):
                p = spot(t, phi, high)
                if keep(p):
                    c = tuple(np.floor(p).astype(int).tolist())
                    through[c] = through.get(c, 0) + 1
        through = {c for c, n in through.items() if n >= 6 and c not in G and c not in skin}
        G.update(skin)
        for c in sorted(through | set(held)):
            self.put(G, c, 'z', 0xffff if c in through else 0, [], *held.get(c, ([], [])))
        return {'cells': len(through | set(held) | set(skin)), 'that draw': len(held) + len(skin), 'pieces inside the walls': taken}

    @staticmethod
    def skin(G, ribs, spot, keep, low, ends, high, long, size=1.3):
        """the bent glass of a roof: {cell: the trim that draws it}. Where keep() ends, the glass is cut off straight"""
        rows, cols = math.ceil((math.pi - 2 * low) * high / size), math.ceil(long / size)
        at = lambda j, i: spot(ends[0] + (ends[1] - ends[0]) * j / cols, low + (math.pi - 2 * low) * i / rows, high)

        def border(p, q):
            """the point between p, which is kept, and q, which is not"""
            lo, hi = 0., 1.
            for _ in range(40):
                lo, hi = ((lo + hi) / 2, hi) if keep(p + (q - p) * (lo + hi) / 2) else (lo, (lo + hi) / 2)
            return p + (q - p) * lo

        for j in range(cols):
            for i in range(rows):
                four = [at(j, i), at(j + 1, i), at(j + 1, i + 1), at(j, i + 1)]
                way, left = [keep(p) for p in four], []
                for k in range(4):
                    if way[k]:
                        left.append(four[k])
                    if way[k] != way[(k + 1) % 4]:
                        p, q = (four[k], four[(k + 1) % 4]) if way[k] else (four[(k + 1) % 4], four[k])
                        left.append(border(p, q))
                for k in range(1, len(left) - 1):
                    copper_trim.triangle([left[0], left[k], left[k + 1]], 'glass_plain')
                    copper_trim.triangle([left[0], left[k + 1], left[k]], 'glass_plain')
        return copper_trim.place({**G, **ribs})

    @staticmethod
    def piece(cell, mid, axes, half, paint):
        """a box in any direction, drawn by a cell. paint(which of its axes, the way the face looks): the face, or None"""
        p, s, R, turn = copper_trim.turned(axes)
        at, h = (mid - cell) * 16, np.array([half[p[k]] for k in range(3)]) * 16
        faces = {f: q for f, (k, w) in copper_trim.FACES.items() for q in [paint(p[k], R[:, k] * w)] if q}
        turn = [round(v, 3) + 0. for v in turn]
        return {'from': (at - h).round(3).tolist(), 'to': (at + h).round(3).tolist(),
                **({'rotation': {'origin': at.round(3).tolist(), **dict(zip('xyz', turn))}} if any(turn) else {}), 'shade_direction_override': 'up', 'faces': faces}

    # --- elements: (across, up, deep) -> the block's x, y, z ---

    @staticmethod
    def box(axis, lo, hi):
        put = lambda t: [round(float(v), 3) for v in ((t[2], t[1], t[0]) if axis == 'x' else t)]
        return {'from': put(lo), 'to': put(hi)}

    @staticmethod
    def names(axis, sides):
        return [('+-'.index(s), {'x+': 'east', 'x-': 'west', 'z+': 'south', 'z-': 'north'}[axis + s]) for s in sides]

    def flat(self, axis, p, r, block, sides):
        """a piece of the wall's own face, with the picture the whole block would have there"""
        u0, v0, u1, v1 = r
        e = self.box(axis, (u0, v0, 0), (u1, v1, 16))
        faces = {}
        for _, f in self.names(axis, sides):
            a, b = (u0, u1) if f in ('south', 'west') else (16 - u1, 16 - u0)
            if block == GLASS:
                faces[f] = {'uv': [a, 16 - v1, b, 16 - v0], 'texture': '#pane', 'cullface': f}
                continue
            sheet, n = sheets(block)
            col = {'south': p[0], 'north': -p[0], 'east': -p[2], 'west': p[2]}[f] % n
            row = -p[1] % n
            faces[f] = {'uv': [round(t / n, 4) for t in (col * 16 + a, row * 16 + 16 - v1, col * 16 + b, row * 16 + 16 - v0)], 'texture': '#' + sheet, 'cullface': f}
        if block == GLASS:
            e['shade_direction_override'] = 'up'
        return {**e, 'faces': faces}

    def turned(self, axis, at, t, wide, half, lo, hi):
        """a box about a point of the wall that looks along the bearing t: up is outward"""
        u, v = at
        e = self.box(axis, (u - wide / 2, v - half, lo), (u + wide / 2, v + half, hi))
        turn = (t - 90 + 180) % 360 - 180
        if abs(turn) > 1e-6:
            e['rotation'] = {'origin': [round(float(x), 3) for x in ((8, v, u) if axis == 'x' else (u, v, 8))], 'axis': axis, 'angle': round(-turn if axis == 'x' else turn, 3)}
        return e

    def rim(self, axis, c, kind, q, sides, far, more):
        u, v, t, w, i = q
        u, v = u - 16 * c[0], v - 16 * c[1]
        out = OUT + i % 2 / 4 + more
        lo, hi = -out if '-' in sides else 0, 16 + out if '+' in sides else 16
        n = math.cos(math.radians(t)), math.sin(math.radians(t))
        body = lambda lo, hi: self.turned(axis, (u + n[0] * (far - HALF) / 2, v + n[1] * (far - HALF) / 2), t, w, (far + HALF) / 2, lo, hi)
        a = i * 13 % (arches.SIDE - 20)
        if kind == 'stone':
            # what stands out before the wall is as light as the wall's own face on every side, or it draws a bright thin line round the hole (seen in the game)
            wall = lambda f, d: {'uv': [round(x / 4, 4) for x in (a, 40, a + w, 40 + d)], 'texture': lining.shade((0, 0, 1), axis)}
            out = [{**body(max(lo, 0), min(hi, 16)), 'faces': {f: {'uv': [round(x / 4, 4) for x in (a, 8, a + w, 24)], 'texture': lining.shade((s * n[0], s * n[1], 0), axis)} for f, s in (('up', 1), ('down', -1))}}]
            for k, f in self.names(axis, sides):
                out.append({**body(*((16, hi) if k == 0 else (lo, 0))), 'faces': {'up': wall('up', 1), 'down': wall('down', 1), f: wall(f, 4)}})
            return [{**e, 'shade_direction_override': 'up'} for e in out]
        e = body(lo, hi)
        faces = {}
        for f, s in (('up', 1), ('down', -1)):
            k = 2 + (s * n[1] > .36) - (s * n[1] < -.36)
            faces[f] = {'uv': [0, 0, min(16, round(w, 2)), 4], 'texture': '#b_' + lining.TONES[k]}
        for _, f in self.names(axis, sides):
            faces[f] = {'uv': [0, 4, min(16, round(w, 2)), 8], 'texture': '#b_mid'}
        return [{**e, 'faces': faces}]                                  # bronze takes the light as the brass rings do; the stone's own is in its tones already

    # --- the block ---

    def write(self):
        parts = json.load(open(PARTS, encoding='utf-8')) if os.path.exists(PARTS) else []
        for n, p in enumerate(parts):
            if p and p['of'] == self.of:
                for f in p['files']:
                    os.path.exists(path := os.path.join(FOLDER, f'{n}_{f}.json')) and os.remove(path)
                parts[n] = None
        known = {}
        for p, (G, mark, part) in self.cells.items():
            if G.get(p) != mark:                                        # something else was put there since
                continue
            key = json.dumps(part)
            if key not in known:
                n = parts.index(None) if None in parts else len(parts)
                axis, mask, *made, ring = part
                files = [f for f, e in zip(('stone', 'glass', 'rim'), made) if e] or ['none']
                parts[n:n + 1] = [{'of': self.of, 'axis': axis, 'mask': mask, 'files': files, **({'ring': ring} if ring else {})}]
                known[key] = n
                for f, e in zip(('stone', 'glass', 'rim', 'none'), (*made, [])):
                    if f in files:
                        arches.dump(f'models/block/{NAME}/{n}_{f}.json', model(f, e))
            G[p] = f'mcslime:{NAME}[part={known[key]}]'
        for f in os.listdir(FOLDER):
            if f.startswith('ring_'):
                os.remove(os.path.join(FOLDER, f))
        while parts and parts[-1] is None:
            parts.pop()
        with open(PARTS, 'w', encoding='utf-8', newline='\r\n') as f:
            f.write('[\n' + ',\n'.join(json.dumps(p) for p in parts) + '\n]\n')
        arches.dump(f'blockstates/{NAME}.json', {'multipart': [{'when': {'part': str(n)}, 'apply': a} for n, p in enumerate(parts) if p
                                                               for a in [{'model': f'mcslime:block/{NAME}/{n}_{f}'} for f in p['files']] + ([drawn(p['ring'])] if 'ring' in p else [])]})
        java(parts)
        return {'cells of round panes': len(self.cells), 'arcs mended': getattr(self, 'mended', 0), 'parts': len(known), 'parts of all buildings': len(parts), 'free': parts.count(None),
                'most elements': max(len(s) + len(g) + len(r) for *_, (_, _, s, g, r, _) in self.cells.values())}


def drawn(state):
    """what the block state file of a brass ring says for one of its states"""
    name, rest = state.split(':')[1][:-1].split('[')
    with open(os.path.join(arches.ROOT, 'blockstates', name + '.json'), encoding='utf-8') as f:
        v = json.load(f)['variants'][rest]
    path = v['model'].split(':')[1]
    with open(os.path.join(arches.ROOT, 'models', path + '.json'), encoding='utf-8') as f:
        m = json.load(f)
    if 'tintindex' not in json.dumps(m):
        return v
    # the rings' models hold more than a ring's cell draws: what BrassRingModels picks from by the neighbours is marked with a tint number. Here only the cell itself
    for e in m['elements']:
        e['faces'] = {side: face for side, face in e['faces'].items() if 'tintindex' not in face}
    m['elements'] = [e for e in m['elements'] if e['faces']]
    own = 'ring_' + path.split('/')[-1]
    arches.dump(f'models/block/{NAME}/{own}.json', m)
    return {**v, 'model': f'mcslime:block/{NAME}/{own}'}


SHEETS = {}


def sheets(block):
    """the texture a block's sides are cut from, and how many blocks wide it is"""
    if block not in SHEETS:
        with open(os.path.join(arches.ROOT, 'blockstates', block.split(':')[1] + '.json'), encoding='utf-8') as f:
            v = json.load(f)['variants']['']
        assert v.get('type') == 'mcslime:position_tiled' and len(v['maps']) == 1, block
        SHEETS[block] = v['maps'][0]['side'].split('/')[-1], v['size']
    return SHEETS[block]


def model(kind, elements):
    text = json.dumps(elements)
    tex = {}
    if kind in ('glass', 'none'):
        tex['pane'] = GLASS.replace(':', ':block/')
    for sheet, _ in SHEETS.values():
        if f'"#{sheet}"' in text:
            tex[sheet] = 'mcslime:block/' + sheet
    for v in arches.LEVELS + (100,):
        if f'"#s{v}"' in text:
            tex[f's{v}'] = arches.TEX + ('' if v == 100 else f'_shade{v}')
    for t in lining.TONES:
        if f'"#b_{t}"' in text:
            tex['b_' + t] = f'mcslime:block/labyrinth_bronze_flat_{t}'
    assert kind == 'none' or set(tex) == {f['texture'][1:] for e in elements for f in e['faces'].values()}
    return {**({'render_type': 'minecraft:translucent'} if kind == 'glass' else {'ambientocclusion': False} if kind == 'rim' else {}),
            'textures': {'particle': next(iter(tex.values())), **tex}, 'elements': elements}


def java(parts):
    rows = [str(p['mask'] | (p['axis'] == 'x') << 16) if p else '0' for p in parts]
    text = ['package com.pryuan.mcslime.block;', '',
            '/** Written by scripts/sr2/round_pane.py: what the parts of {@link LabyrinthRoundPaneBlock} fill. */',
            'final class LabyrinthRoundPaneData {',
            '    /** A bit for each 4 x 4 px of the wall\'s face that is not empty, row by row from the bottom; bit 16 is set where the wall runs along z. */',
            '    static final int[] PARTS = {'] + ['        ' + ', '.join(rows[i:i + 20]) + ',' for i in range(0, len(rows), 20)] + ['    };', '', '    private LabyrinthRoundPaneData() {}', '}', '']
    with open(os.path.join(lining.JAVA, 'LabyrinthRoundPaneData.java'), 'w', encoding='utf-8', newline='') as f:
        f.write('\r\n'.join(text))
