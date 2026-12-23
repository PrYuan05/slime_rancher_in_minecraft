"""Takes down the raised rims the converter leaves round flat stone tops, to the height SR2's model has there.

Why they are there: a top at, say, y + 0.1 rounds down to y in the middle of a stone, but the stone's upright sides also
pass through the next cell, and the watertight walls (sr2_voxel.conservative) fill every cell a side passes through. So the
middle is right and the rim stands a block too high, which reads as a small square hole in the stone.

A dip is up to 8 cells of open top with higher blocks all round. For each one SR2's own tops decide:
  faulty   the rim's top in SR2 is the same flat top (less than half a block over the dip's floor) or lower: the rim comes down,
           and so does every other raised cell of that same mesh, or part of a stone or of a floor relief would stay up
  real     SR2 is low there and high round it: left alone
  shaft    a hollow inside a wall or pillar, two and more deep: not seen, left alone
The top block moves down with its cell (paving stays on top, a relief's copper band lies level with the floor). A cell that
carries a bridge arch, a slab or stairs, or has nothing under it, is left.

Run: python scripts/sr2/level_tops.py <SceneHierarchyObject dir> <scene> <cell> <building or .nbt> [--origin=x,y,z] [--write]
     without --write it only lists. It is the last step of a building: after sr2_building.py and bridge_arch_model.py.
"""
import collections
import os
import re
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_building as cb          # noqa: E402
import sr2_building as sb            # noqa: E402

SOFT = ('vine', 'leaves', 'tuft', 'grass_', 'short', 'lantern', 'pot', 'flower')
THIN = SOFT + ('bridge_arch', 'geyser', 'round_pillar', 'slab', 'stairs', 'water')
SKIP = re.compile(r'(?i)LOD0?[1-9]|proxy|vine|flower|grass|FX|cloud|light|shadow|decal|slimes?$|nodeSlime')
SIDES = ((1, 0), (-1, 0), (0, 1), (0, -1))
ROUND = [(i, j) for i in (-1, 0, 1) for j in (-1, 0, 1) if i or j]
FACE = {'east': (1, 0), 'west': (-1, 0), 'south': (0, 1), 'north': (0, -1)}


class Tops:
    """SR2's surfaces of one cell of a scene, asked for column by column."""

    def __init__(self, src, scene, cell):
        g, data = sb.load(os.path.join(src, scene + '.glb'))
        todo = [(r, sb.SCENE_FRAME.get(scene, sb.TB), False, -1) for r in g['scenes'][0]['nodes']]
        tris, mesh, names = [], [], {}
        while todo:
            i, up, inside, parent = todo.pop()
            node = g['nodes'][i]
            name, w = node.get('name', ''), up @ sb.local(node)
            inside = inside or name == cell
            todo += [(c, w, inside, i) for c in node.get('children', [])]
            if not inside or 'mesh' not in node or SKIP.search(name):
                continue
            key = parent if '_trim' in name else i      # a stone's painted edge belongs to the stone
            names.setdefault(key, name)
            for p in g['meshes'][node['mesh']]['primitives']:
                if 'indices' in p:
                    v = sb.to_mod(sb.accessor(g, data, p['attributes']['POSITION']).astype(float) @ w[:3, :3].T + w[:3, 3])
                    t = v[sb.accessor(g, data, p['indices']).ravel().astype(int)].reshape(-1, 3, 3)
                    tris.append(t)
                    mesh += [key] * len(t)
        t, self.mesh, self.names, self.seen = np.concatenate(tris), np.array(mesh), names, {}
        a, b, c = t[:, 0], t[:, 1], t[:, 2]
        d = (b[:, 2] - c[:, 2]) * (a[:, 0] - c[:, 0]) + (c[:, 0] - b[:, 0]) * (a[:, 2] - c[:, 2])
        up = abs(d) > 1e-9
        self.a, self.b, self.c, self.d, self.mesh = a[up], b[up], c[up], d[up], self.mesh[up]

    def at(self, x, y, z):
        """(top over y: the middle one of 9 samples, which mesh it is on); (None, None) where SR2 has nothing near."""
        if (x, y, z) in self.seen:
            return self.seen[x, y, z]
        a, b, c, got, best = self.a, self.b, self.c, [], (-99, None)
        for ox in (x + .17, x + .5, x + .83):
            for oz in (z + .17, z + .5, z + .83):
                u = ((b[:, 2] - c[:, 2]) * (ox - c[:, 0]) + (c[:, 0] - b[:, 0]) * (oz - c[:, 2])) / self.d
                v = ((c[:, 2] - a[:, 2]) * (ox - c[:, 0]) + (a[:, 0] - c[:, 0]) * (oz - c[:, 2])) / self.d
                m = np.flatnonzero((u >= 0) & (v >= 0) & (u + v <= 1))
                h = u[m] * a[m, 1] + v[m] * b[m, 1] + (1 - u[m] - v[m]) * c[m, 1]
                near = (h > y - 2.6) & (h < y + 1.9)
                if near.any():
                    k = h[near].argmax()
                    got.append(h[near][k])
                    best = max(best, (h[near][k], self.mesh[m[near][k]]), key=lambda q: q[0])
        self.seen[x, y, z] = r = (float(np.median(got)) - y, best[1]) if got else (None, None)
        return r


def solid(blocks, q):
    b = blocks.get(q)
    return b is not None and not any(w in b for w in THIN)


def dips(blocks, big=8):
    """Open tops of up to `big` cells with higher full blocks all round and nothing over them."""
    seen, out = set(), []
    for x, y, z in list(blocks):
        q = (x, y + 1, z)
        if q in seen or not solid(blocks, (x, y, z)) or solid(blocks, q) or 'bridge_arch' in blocks.get(q, ''):
            continue
        comp, todo, ok = {q}, [q], True
        while todo and ok:
            a = todo.pop()
            for i, j in SIDES:
                n = (a[0] + i, a[1], a[2] + j)
                if n in comp or solid(blocks, n) or 'bridge_arch' in blocks.get(n, ''):    # a stone may run into a gate
                    continue
                if len(comp) >= big or not solid(blocks, (n[0], n[1] - 1, n[2])):
                    ok = False
                    break
                comp.add(n)
                todo.append(n)
        seen |= comp
        if ok and not any(solid(blocks, (a[0], h, a[2])) for a in comp for h in range(a[1] + 1, a[1] + 6)):
            out.append(sorted(comp))
    return sorted(out)


def sort_out(blocks, sr2):
    """{'faulty': [(dip, SR2's top, mesh)], 'real': [...], 'shaft': [...]} and the cells to take down."""
    kinds, down = collections.defaultdict(list), set()
    for d in dips(blocks):
        y = d[0][1]
        rim = {(a + i, y, c + j) for a, _, c in d for i, j in ROUND} - set(d)
        rim = {q for q in rim if solid(blocks, q)}
        if sum(solid(blocks, (q[0], y + 1, q[2])) and solid(blocks, (q[0], y + 2, q[2])) for q in rim) >= .6 * len(rim):
            kinds['shaft'].append((d, None, None))
            continue
        tops = [sr2.at(*q) for q in d]
        known = [t for t, _ in tops if t is not None]
        if not known:
            kinds['real'].append((d, None, None))
            continue
        h = float(np.median(known))
        meshes = {m for t, m in tops if t is not None}

        def raised(q, near, under):
            t, m = sr2.at(*q)
            return (t is not None and t < .5 and h - under < t < h + near and solid(blocks, q) and (q[0], y + 1, q[2]) not in feet
                    and not solid(blocks, (q[0], y + 1, q[2])) and solid(blocks, (q[0], y - 1, q[2])))
        feet = {p for p, b in blocks.items() if 'bridge_arch' in b or 'slab' in b or 'stairs' in b}
        low = {q for q in rim if raised(q, .3, 9)}        # as flat as the dip, or lower still: the stone's side again
        name = sr2.names.get(next(iter(meshes)), '?')
        if not low:
            kinds['real'].append((d, h, name))
            continue
        kinds['faulty'].append((d, h, name))
        todo = list(low)
        while todo:                         # the rest of the same stone's rim, or of the same relief
            a = todo.pop()
            for i in (-2, -1, 0, 1, 2):
                for j in (-2, -1, 0, 1, 2):
                    n = (a[0] + i, y, a[2] + j)
                    if n not in low and solid(blocks, n) and sr2.at(*n)[1] in meshes and raised(n, .5, .5):
                        low.add(n)
                        todo.append(n)
        down |= low
    return kinds, down


def take_down(blocks, down):
    """Lowers the cells by one: the top block goes on the cell below, plants on it follow, vines that hung on it go."""
    for x, y, z in sorted(down):
        top = blocks.pop((x, y, z))
        blocks[x, y - 1, z] = top
        h = y + 1
        while (x, h, z) in blocks and any(w in blocks[x, h, z] for w in SOFT) and 'vine' not in blocks[x, h, z]:
            blocks[x, h - 1, z] = blocks.pop((x, h, z))
            h += 1
    gone = 0
    for q in sorted((p for p, b in blocks.items() if 'minecraft:vine' in b), key=lambda p: -p[1]):
        b, over = blocks[q], blocks.get((q[0], q[1] + 1, q[2]), '')
        keep = []
        for f in re.findall(r'(\w+)=true', b):
            if f == 'up':
                ok = solid(blocks, (q[0], q[1] + 1, q[2]))
            else:
                n = (q[0] + FACE[f][0], q[1], q[2] + FACE[f][1])
                lost = n in down and n not in blocks
                ok = not lost or f + '=true' in over
            if ok:
                keep.append(f)
        if not keep:
            del blocks[q]
            gone += 1
        elif len(keep) < b.count('=true'):
            blocks[q] = re.sub(r'(\w+)=true', lambda m: m[0] if m[1] in keep else m[1] + '=false', b)
    return gone


def load(path):
    size, P, C, pal, _ = cb.load(path)
    return size, {tuple(p): pal[c] for p, c in zip(P.tolist(), C.tolist())}


def main():
    sb.H = sb.V = 1.0                       # 1:1, a block a metre
    a = [v for v in sys.argv[1:] if not v.startswith('--')]
    given = next((v[9:] for v in sys.argv if v.startswith('--origin=')), None)
    path = a[3] if a[3].endswith('.nbt') else os.path.join(cb.BLD, a[3] + '.nbt')
    size, blocks = load(path)
    org = cb.origin_of(path, given)
    blocks = {(x + org[0], y + org[1], z + org[2]): b for (x, y, z), b in blocks.items()}
    sr2 = Tops(*a[:3])
    total = 0
    for turn in range(6):
        kinds, down = sort_out(blocks, sr2)
        print(f'{os.path.basename(path)} pass {turn + 1}: ' + ', '.join(f'{k} {len(v)}' for k, v in sorted(kinds.items())) + f'; {len(down)} cells to take down')
        for k in ('faulty', 'real'):
            for d, h, name in kinds[k]:
                print(f'   {k:6s} {len(d)} cells at {d[0]}  SR2 top {"-" if h is None else format(h, "+.2f")}  {name}')
        if '--write' not in sys.argv or not down:
            break
        print('   blocks taken down:', dict(collections.Counter(blocks[q].split(':')[1].split('[')[0] for q in down)), 'vines gone:', take_down(blocks, down))
        total += len(down)
    if total:
        sb.write_structure(np.zeros(size, np.int64), path, extra={(x - org[0], y - org[1], z - org[2]): b for (x, y, z), b in blocks.items()})
        print(f'{total} cells taken down, written')


if __name__ == '__main__':
    main()
