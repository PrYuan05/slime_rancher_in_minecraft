"""The wall of SR2's leaning tower (zoneLabyrinthHub/cellHub_BrokenTower), read off its own meshes: where round it and how high there is stone.

SR2's tower leans 26 degrees. Here it stays level: every row of blocks is a flat round disc, and the discs move sideways as they go up. So a
point at height h along the tower's own axis goes to y = 100 + (h - 100) cos 26, its bearing round the axis and its distance from it stay.

Writes scripts/sr2/sky_broken_tower_shell.json: for each y the bearings (0 east, 90 south, steps of 7.5) with a wall.
Run from the root of the repo: python -I scripts/sr2/leaning_shell.py "<sr2_resource/Assets/SceneHierarchyObject>"
"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np

import sr2_building as B

B.H = B.V = .7
SCENE, CELL = 'zoneLabyrinthHub', 'cellHub_BrokenTower'
UP, AT = np.array([.344, .898, .273]), np.array([-13.77, 100, 51.38])      # the axis, from the side faces of the three lowest drums; where it passes y 100
WALL = re.compile(r'labyBuildingCylinder_(Broken|Half)|labyBlock_CurvedBlockTall01')
STEP = 7.5
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'sky_broken_tower_shell.json')


def centre(y):
    """the middle of the level tower's row at height y. Above the break the upper half has slid: 1.3 west, 3.4 south"""
    k = np.clip((y - 102) / 14, 0, 1)
    return AT[0] + UP[0] / UP[1] * (y - 100) - 1.3 * k, AT[2] + UP[2] / UP[1] * (y - 100) + 3.4 * k


def level(q):
    """a point of SR2 (mod coordinates) in the level tower: bearing, distance from the middle of its row, y"""
    u = UP / np.linalg.norm(UP)
    w = np.atleast_2d(q) - AT
    h = w @ u
    out = w - np.outer(h, u)
    turn = np.cross(u, [0, 1, 0])
    turn /= np.linalg.norm(turn)
    lean = np.cross(turn, u)                                      # across the axis, up the slope; lying down it points the way the tower leans
    flat = np.cross(turn, [0, 1, 0])
    a, b = out @ turn, out @ lean
    p = np.outer(a, turn) + np.outer(b, flat)
    y = 100 + h * u[1]
    mid = centre(y)
    x, z = (p[:, i] + AT[i] + UP[i] / UP[1] * (y - 100) - c for i, c in zip((0, 2), mid))
    return np.degrees(np.arctan2(z, x)) % 360, np.hypot(x, z), y


def main(root):
    g, b = B.load(f'{root}/{SCENE}.glb')
    N, todo, seen = g['nodes'], [(r, B.SCENE_FRAME[SCENE], False) for r in g['scenes'][0]['nodes']], np.zeros((60, int(360 / STEP)), int)
    while todo:
        i, W, on = todo.pop()
        n = N[i]
        W, on = W @ B.local(n), on or n.get('name') == CELL
        todo += [(c, W, on) for c in n.get('children', [])]
        if not on or 'mesh' not in n or not WALL.match(n.get('name', '')) or re.search('trim|LOD0?[1-9]|Collider', n['name']):
            continue
        for p in g['meshes'][n['mesh']]['primitives']:
            v = B.accessor(g, b, p['attributes']['POSITION']).astype(float)
            t = B.to_mod(v @ W[:3, :3].T + W[:3, 3])[B.accessor(g, b, p['indices']).reshape(-1).astype(int).reshape(-1, 3)]
            size = np.linalg.norm(np.cross(t[:, 1] - t[:, 0], t[:, 2] - t[:, 0]), axis=1) / 2
            for tri, a in zip(t, size):
                k = max(3, int(a * 40))
                s = np.random.default_rng(k).random((k, 2))
                s[s.sum(1) > 1] = 1 - s[s.sum(1) > 1]
                turn, far, y = level(tri[0] + s[:, :1] * (tri[1] - tri[0]) + s[:, 1:] * (tri[2] - tri[0]))
                ok = (far > 4.2) & (far < 8.8) & (y >= 95) & (y < 155)
                np.add.at(seen, ((y[ok] - 95).astype(int), (turn[ok] / STEP).astype(int)), 1)
    grid = seen > 24                                              # about a third of a block's face
    json.dump({'step': STEP,
               'rows': {str(95 + y): ''.join('#' if c else '.' for c in row) for y, row in enumerate(grid) if row.any()}}, open(OUT, 'w', encoding='utf-8'), indent=1)
    for y in range(59, -1, -1):
        if grid[y].any():
            print(95 + y, ''.join('#' if c else '.' for c in grid[y]))


if __name__ == '__main__':
    main(sys.argv[1])
