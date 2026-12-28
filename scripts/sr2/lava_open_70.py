"""Opens the ends that the first eleven rooms of the Lava Depths had shut for the time being, where the deep rooms join them.

Each entry works on a finished structure and gives the same result when it runs again. Origin and size of the structures stay as they are.
Run from the root of the repo, after the scripts of those rooms and before lava_lower_70.py: python -I -X utf8 scripts/sr2/lava_open_70.py
"""
import gzip
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import sr2_building
import lava_deep as deep
from lava_deep import span, SMOOTH, COURSING, STEEL, RED

PIPE = (252, 93), 2.3, (62, 80)                                                # the steel pipe into the main room: middle (x, y), radius, from z to z


def change(name, act):
    size, _, _, _, _ = check_building.load(os.path.join(deep.FOLDER, name + '.nbt'))
    W, lo = deep.load_building(name), deep.ORIGIN[name]
    data = block_data(name, lo)                                                # a statue's size and tilt stand beside its state
    for p, d in data.items():
        W[p] += d
    before = dict(W)
    act(W)
    for p in W:
        assert all(0 <= p[i] - lo[i] < size[i] for i in range(3)), ('outside', name, p)
    sr2_building.write_structure(np.zeros(size, np.int64), os.path.join(deep.FOLDER, name + '.nbt'), extra={tuple(p[i] - lo[i] for i in range(3)): s for p, s in W.items()})
    after = block_data(name, lo)
    assert set(after) == {p for p, s in W.items() if '{' in s} and all(after[p] == d for p, d in data.items() if W.get(p) == before[p]), ('lost the data of a block', name)
    print(name, 'taken out', len(set(before) - set(W)), 'put in', len(set(W) - set(before)), 'changed', sum(before[p] != W[p] for p in set(W) & set(before)))


def block_data(name, lo):
    blocks = check_building.read_nbt(os.path.join(deep.FOLDER, name + '.nbt'))['blocks']
    if isinstance(blocks, tuple):
        assert b'\x03nbt' not in gzip.open(os.path.join(deep.FOLDER, name + '.nbt')).read(), name
        return {}
    return {tuple(int(v + a) for v, a in zip(b['pos'], lo)): '{' + ','.join(f'{k}:{v}' for k, v in b['nbt'].items()) + '}' for b in blocks if b.get('nbt')}


def clear(W, x, y, z, but=()):
    for p in [p for p in W if x[0] <= p[0] <= x[1] and y[0] <= p[1] <= y[1] and z[0] <= p[2] <= z[1] and not any(b in W[p] for b in but)]:
        del W[p]


def main_room(W):
    """the pipe one crawls out of, over the lava"""
    (x0, y0), r, (z0, z1) = PIPE
    for z in span(z0, z1):
        for x in span(x0 - 4, x0 + 3):
            for y in span(y0 - 4, y0 + 3):
                far = np.hypot(x + .5 - x0, y + .5 - y0)
                if far < r:
                    W.pop((x, y, z), None)
                elif far < r + 1.05:
                    W[x, y, z] = STEEL


def floor_switch(W):
    clear(W, (296, 303), (101, 108), (50, 60), ('portal_switch',))


def river(W):
    """the solid bronze door to the hidden hallway"""
    clear(W, (307, 311), (82, 86), (22, 26))
    for z in span(22, 26):
        for x in (310, 311):
            W[x, 81, z] = COURSING


def falls(W):
    """the natural arch low in the west, to the twisted hallway"""
    clear(W, (298, 301), (90, 93), (-14, -12))


def entrance(W):
    """the rock that stood behind the north Plort door, to the gold tunnel"""
    clear(W, (377, 381), (93, 97), (52, 55))


if __name__ == '__main__':
    change('lava_main_room', main_room)
    change('lava_floor_switch', floor_switch)
    change('lava_river', river)
    change('lava_falls', falls)
    change('lava_entrance', entrance)
