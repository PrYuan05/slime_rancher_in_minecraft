"""The great stones of SR2's Ember Valley labyrinth entrance (zoneGorgeGateTransfer) -> datagen/EmberGateStones.java.

SR2 builds that cave out of about 300 cubes and ruined walls, most of them askew. This reads each one's place, size and turn from the
scene, at 70 % (1 m = 0.7 block) and in EmberGate's own axes: u past the wall's face, w to the right, h over the floor; EmberGate
fills the blocks whose middle lies in one. The scene is no part of the repository: give its path.

    python -I docs/art_spec_v7/ember_gate/build_gate_stones.py <zoneGorgeGateTransfer.glb>
"""
import json
import re
import struct
import sys
from pathlib import Path

import numpy as np

OUT = Path(__file__).resolve().parents[3] / 'src/main/java/com/pryuan/mcslime/datagen/EmberGateStones.java'
MID, SCALE = np.array([1610.0, 23.0, 371.0]), 0.7                # SR2's x, y, z at u = h = w = 0
STONE = re.compile(r'(?i)^(ruinCube|ruinBlock|labyBlock_Cube|labyBlock_debris)')
WALL = re.compile(r'(?i)^ruinWall')
SKIP = re.compile(r'(?i)LOD0?[1-9]|ollider|proxy|shadow|trim|decal')


def local(n):
    if 'matrix' in n:
        return np.array(n['matrix'], float).reshape(4, 4).T
    m = np.eye(4)
    x, y, z, w = n.get('rotation', (0, 0, 0, 1))
    m[:3, :3] = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                          [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                          [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]) * np.array(n.get('scale', (1, 1, 1)))
    m[:3, 3] = n.get('translation', (0, 0, 0))
    return m


def stones(path):
    raw = np.memmap(path, np.uint8, 'r')
    size = struct.unpack('<I', bytes(raw[12:16]))[0]
    j = json.loads(bytes(raw[20:20 + size]))
    out, todo = [], [(i, np.eye(4)) for i in j['scenes'][0]['nodes']]
    while todo:
        i, above = todo.pop()
        n = j['nodes'][i]
        m, name = above @ local(n), n.get('name', '')
        todo += [(k, m) for k in n.get('children', [])]
        kind = 1 if STONE.match(name) else 2 if WALL.match(name) else 0
        if not kind or 'mesh' not in n or SKIP.search(name):
            continue
        box = [j['accessors'][p['attributes']['POSITION']] for p in j['meshes'][n['mesh']]['primitives']]
        lo, hi = np.min([b['min'] for b in box], 0), np.max([b['max'] for b in box], 0)
        c = ((m @ np.r_[(lo + hi) / 2, 1])[:3] - MID) * SCALE
        half = m[:3, :3] * (hi - lo) / 2 * SCALE                 # its three half edges, one to a column
        if 10 < c[0] < 116 and abs(c[2]) < 27 and -8 < c[1] < 20 and np.linalg.norm(half, axis=0).min() > 0.4:
            out.append((kind, c, half))
    out.sort(key=lambda s: tuple(np.round(s[1], 1)))
    keep = []
    for s in out:                                                # SR2 has some twice, one in the other
        if not any(np.linalg.norm(s[1] - k[1]) < 0.15 and np.linalg.norm(s[2] - k[2]) < 0.4 for k in keep):
            keep.append(s)
    return keep


def java(rows):
    axes = lambda v: [int(round(10 * v[0])), int(round(10 * v[2])), int(round(10 * v[1]))]      # u, w, h in tenths of a block
    lines = [', '.join(str(v) for v in [k, *axes(c), *(q for a in range(3) for q in axes(h[:, a]))]) for k, c, h in rows]
    body = ',\n'.join('            {' + s + '}' for s in lines)
    return f'''package com.pryuan.mcslime.datagen;

/** The great stones of SR2's Ember gate, written by docs/art_spec_v7/ember_gate/build_gate_stones.py from its scene: change them there. */
final class EmberGateStones {{
    /** {{1 a stone or 2 a thin wall, its middle u w h, its three half edges u w h each}}, in tenths of a block, h over the floor. */
    static final int[][] ALL = {{
{body}}};

    private EmberGateStones() {{}}
}}
'''


if __name__ == '__main__':
    found = stones(sys.argv[1])
    OUT.write_bytes(java(found).replace('\n', '\r\n').encode('utf-8'))
    print(len(found), 'stones ->', OUT.name)
