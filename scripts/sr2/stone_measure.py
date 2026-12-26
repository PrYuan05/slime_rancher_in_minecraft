"""SR2's stone arcs and blocks (labyBlock_Arch_*, _Cube*, _Block*, _Cylinder*) of one cell with their turns, in the 70% mod frame.

  <name>_stones.json   [{path, kind, green, at, m}]: a point p of the mesh lies at `at` + m p; what the meshes look like is in ARCS and BLOCKS

Run from the root of the repo: python -I scripts/sr2/stone_measure.py <SceneHierarchyObject> <scene> <cell> <name>
"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_measure
import sr2_building as B
import terr_measure  # noqa: F401  (the Terrarium's scenes stand in the hub's frame)

#       middle on the mesh's x axis, inner and outer radius, degrees from -x towards -z; all are 6 high along y
ARCS = {'A_01': (21, 18, 24, 90), 'A_02': (21, 18, 24, 37.5), 'A_03': (21, 18, 24, 90), 'B_01': (15, 12, 18, 90), 'B_02': (15, 12, 18, 41.3), 'B_03': (15, 12, 18, 90),
        'C_01': (9, 6, 12, 90), 'C_02': (9, 6, 12, 52.5), 'C_03': (9, 6, 12, 90)}
#       half its width, its height, half its depth
BLOCKS = {'CubeTall01': (3, 12, 3), 'Cube02': (3, 6, 3), 'Block01': (.5, 6, 3)}


def main():
    scenes, scene, cell, name = sys.argv[1:5]
    g, _ = B.load(f'{scenes}/{scene}.glb')
    out, todo, seen = [], [(r, B.SCENE_FRAME.get(scene, B.TB), None) for r in g['scenes'][0]['nodes']], set()
    while todo:
        i, W, path = todo.pop()
        n = g['nodes'][i]
        nm = n.get('name', '')
        W = W @ B.local(n)
        path = path + [nm] if path is not None else [] if nm == cell else None
        if path and dream_measure.BAD.search(nm):
            continue
        todo += [(c, W, path) for c in n.get('children', [])]
        k = re.match(r'labyBlock_(?:Arch_)?([ABC]_0\d|CubeTall01|Cube02|Block01)', nm)
        if path is None or 'mesh' not in n or not k or 'trim' in nm or re.search('LOD0?[12]|Miniature|Vista', '/'.join(path)):
            continue
        mat = g['materials'][g['meshes'][n['mesh']]['primitives'][0]['material']]['name']
        o = B.to_mod(np.vstack([np.zeros(3), np.eye(3)]) @ W[:3, :3].T + W[:3, 3])
        key = (k[1], *o.round(2).ravel())
        if key in seen:
            continue
        seen.add(key)
        out.append({'path': '/'.join(path[:-1]) or nm, 'kind': k[1], 'green': 'grass' in mat.lower(), 'at': o[0].round(4).tolist(), 'm': (o[1:] - o[0]).T.round(5).tolist()})
    out.sort(key=lambda t: (t['path'], t['at']))
    with open(os.path.join(dream_measure.HERE, name + '_stones.json'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('[\n' + ',\n'.join(json.dumps(t) for t in out) + '\n]\n')
    print(name, len(out), 'stones')


if __name__ == '__main__':
    main()
