"""What the Dreamland buildings (dream_*_70.py) are laid from: one cell of an SR2 scene, measured in the 70% mod frame.

  <name>_parts.json   every drawn object: name, group, material, its box, where its foot stands, which way its own z axis looks
  <name>_rocks.npz    the hills and cliffs, column by column: solid from y0 to y1, and what lies on top (0 rock, 1 green, 2 purple, 3 it is masonry)

Frame: x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059); s = SR2's own read-out.
Run from the root of the repo: python -I scripts/sr2/dream_measure.py <SceneHierarchyObject> <scene> <cell[,cell]> <name> [pattern of more rocks]
"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building as B

HERE = os.path.dirname(os.path.abspath(__file__))
B.H = B.V = .7
B.SCENE_FRAME['zoneLabyrinthDreamland'] = B.SCENE_FRAME['zoneLabyrinthHub']
BAD = re.compile(r'(?i)LOD0?[1-9]|Collider|Proxy|\bFX|SpawnJoint|Prune|Weather_Rain|Billboard|WobbleSphere')
ROCK = re.compile(r'(?i)^(areaFieldsHill|areaCrag|cliff|rockLayered|rockFields0[1-6]|labyBlock_Arch_A_02_cut)')
CAP = .62                                    # how far up a face looks to have grass on it


def cells(scenes, scene, cell):
    """(path of names, mesh name, material, triangles, frame) of all that is drawn"""
    g, blob = B.load(f'{scenes}/{scene}.glb')
    todo = [(r, B.SCENE_FRAME.get(scene, B.TB), None) for r in g['scenes'][0]['nodes']]
    while todo:
        i, W, path = todo.pop()
        n = g['nodes'][i]
        name = n.get('name', '')
        W = W @ B.local(n)
        path = path + [name] if path is not None else [] if name in cell.split(",") else None
        if path and BAD.search(name):
            continue
        todo += [(c, W, path) for c in n.get('children', [])]
        if path is None or 'mesh' not in n:
            continue
        for p in g['meshes'][n['mesh']]['primitives']:
            if p.get('mode', 4) == 4:
                v = B.accessor(g, blob, p['attributes']['POSITION']).astype(float)
                k = (B.accessor(g, blob, p['indices']).reshape(-1) if 'indices' in p else np.arange(len(v))).astype(int).reshape(-1, 3)
                at = B.to_mod(np.array([W[:3, 3], W[:3, 3] + W[:3, 2]]))
                yield path, name, g['materials'][p['material']]['name'] if 'material' in p else '', B.to_mod(v @ W[:3, :3].T + W[:3, 3])[k], at


def columns(T):
    """{(x, z): sorted [(y, how far up the face looks)]} where a line up through the middle of the column meets the triangles"""
    out = {}
    n = np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0])
    size = np.linalg.norm(n, axis=1)
    for t, up in zip(T[size > 1e-9], np.abs(n[size > 1e-9, 1]) / size[size > 1e-9]):
        x, z = np.meshgrid(np.arange(np.floor(t[:, 0].min()), np.ceil(t[:, 0].max())), np.arange(np.floor(t[:, 2].min()), np.ceil(t[:, 2].max())), indexing='ij')
        px, pz = x + .50013, z + .50017
        a, b, c = t
        d = (b[0] - a[0]) * (c[2] - a[2]) - (c[0] - a[0]) * (b[2] - a[2])
        if abs(d) < 1e-9:
            continue
        u = ((px - a[0]) * (c[2] - a[2]) - (c[0] - a[0]) * (pz - a[2])) / d
        v = ((b[0] - a[0]) * (pz - a[2]) - (px - a[0]) * (b[2] - a[2])) / d
        on = (u >= 0) & (v >= 0) & (u + v <= 1)
        for i, j, y in zip(x[on].astype(int).tolist(), z[on].astype(int).tolist(), (a[1] + u * (b[1] - a[1]) + v * (c[1] - a[1]))[on].tolist()):
            out.setdefault((i, j), []).append((y, float(up)))
    return {k: sorted(v) for k, v in out.items()}


def rim(T):
    """the plane y = ax + bz + c through the edges that only one triangle has: where an open mesh ends below"""
    ids = np.unique(T.reshape(-1, 3).round(2), axis=0, return_inverse=True)[1].reshape(-1, 3)
    e = np.sort(np.concatenate([ids[:, (0, 1)], ids[:, (1, 2)], ids[:, (2, 0)]]), 1)
    pair, count = np.unique(e, axis=0, return_counts=True)
    lone = np.unique(T.reshape(-1, 3).round(2), axis=0)[np.unique(pair[count == 1])]
    low = T[:, :, 1].min()
    lone = lone[lone[:, 1] < low + .5 * np.ptp(T[:, :, 1])]
    if len(lone) < 6:
        return np.array((0, 0, low))
    return np.linalg.lstsq(np.c_[lone[:, 0], lone[:, 2], np.ones(len(lone))], lone[:, 1], rcond=None)[0]


def main():
    scenes, scene, cell, name = sys.argv[1:5]
    rock = re.compile(ROCK.pattern + ''.join(f'|(?i:{p})' for p in sys.argv[5:]))
    parts, rocks = [], []
    for path, mesh, material, T, at in cells(scenes, scene, cell):
        P = T.reshape(-1, 3)
        lo, hi = P.min(0), P.max(0)
        foot = P[P[:, 1] < lo[1] + .1 * (hi[1] - lo[1]) + .05].mean(0)
        look = at[1] - at[0]
        parts.append(dict(path='/'.join(path), mesh=mesh, material=material, lo=lo.round(2).tolist(), hi=hi.round(2).tolist(), foot=foot.round(2).tolist(),
                          at=at[0].round(2).tolist(), look=(look / np.linalg.norm(look)).round(2).tolist()))
        if rock.match(mesh) and 'trim' not in mesh and max(hi[0] - lo[0], hi[2] - lo[2]) > 4:
            top = 3 if 'Block' in mesh else 1 if 'Green' in material or 'green' in material else 2 if 'Purple' in material else 0
            edge = rim(T)
            for (x, z), ys in columns(T).items():
                if len(ys) % 2:                      # the hills have no underside
                    under = float(edge @ (x + .5, z + .5, 1))
                    ys = [(under, 0), *ys] if under < ys[0][0] else [ys[0], ys[-1]]
                for (a, _), (b, up) in zip(ys[::2], ys[1::2]):
                    y0, y1 = int(np.ceil(a - .5)), int(np.ceil(b - .5))
                    if y1 > y0:
                        rocks.append((x, z, y0, y1, top if up > CAP or top == 3 else 0, len(parts) - 1))
    with open(f'{HERE}/{name}_parts.json', 'w', encoding='utf-8', newline='\n') as f:
        f.write('[\n' + ',\n'.join(json.dumps(p, ensure_ascii=False) for p in parts) + '\n]\n')
    np.savez_compressed(f'{HERE}/{name}_rocks.npz', spans=np.array(rocks, np.int16))
    print(len(parts), 'parts', len(rocks), 'spans of rock')


if __name__ == '__main__':
    main()
