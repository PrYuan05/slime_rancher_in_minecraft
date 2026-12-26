"""SR2's bronze and steel trims (labyTrim_arch, _box, _ring, _archCurved) of one cell, as curves in the 70% mod frame, for copper_trim.py.

  <name>_trims.json   [{path, kind, steel, at, m}]: a point p of the mesh lies at `at` + m p; what the meshes look like is in KINDS there

Run from the root of the repo: python -I scripts/sr2/trim_measure.py <SceneHierarchyObject> <scene> <cell> <name>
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


def main():
    scenes, scene, cell, name = sys.argv[1:5]
    g, _ = B.load(f'{scenes}/{scene}.glb')
    out, todo = [], [(r, B.SCENE_FRAME.get(scene, B.TB), None) for r in g['scenes'][0]['nodes']]
    while todo:
        i, W, path = todo.pop()
        n = g['nodes'][i]
        nm = n.get('name', '')
        W = W @ B.local(n)
        path = path + [nm] if path is not None else [] if nm == cell else None
        if path and dream_measure.BAD.search(nm):
            continue
        todo += [(c, W, path) for c in n.get('children', [])]
        k = re.match(r'labyTrim_(arch0\d_[ab]|box0\d_[ab]|ring0\d_a|archCurved01_[ab])', nm)
        if path is None or 'mesh' not in n or not k:
            continue
        p = g['meshes'][n['mesh']]['primitives'][0]
        o = B.to_mod(np.vstack([np.zeros(3), np.eye(3)]) @ W[:3, :3].T + W[:3, 3])
        out.append({'path': '/'.join(path), 'kind': k[1], 'steel': 'Steel' in g['materials'][p['material']]['name'],
                    'at': o[0].round(4).tolist(), 'm': (o[1:] - o[0]).T.round(5).tolist()})
    out.sort(key=lambda t: t['path'])
    with open(os.path.join(dream_measure.HERE, name + '_trims.json'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('[\n' + ',\n'.join(json.dumps(t) for t in out) + '\n]\n')
    print(name, len(out), 'trims')


if __name__ == '__main__':
    main()
