"""Places in a building one can fall into, water too, and not walk out of again (the user in Tower A's basin, 12-23: 「你掉水裡了
我發現底部是兩格高這樣玩家沒有飛行背包上不去」). On foot: a step up is one block, a fall is any height. A place that ends at an
outer edge is left out: from there one falls off the building anyway.

Run: python -I scripts/sr2/check_pits.py <name or .nbt> ...      exit code 1 when there is one
"""
import sys, os, collections
import numpy as np
from scipy.sparse import csr_matrix
from scipy.sparse.csgraph import connected_components
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_building

SOFT = ('vine', 'tuft', 'short_grass', 'lantern', 'chain', 'pendant', 'wall_gear', 'carpet', 'ivy', 'petals', 'labyrinth_lava_plant', 'spike_flower', 'ruby_grass')
FLAT = ((1, 0), (-1, 0), (0, 1), (0, -1))


def pits(blocks, whole=False):
    """[(cells, the first, a place one falls in from, cells in water)]; with `whole` [every cell of the pit]"""
    hard = {v for v in set(blocks.values()) if ':water' not in v and not any(w in v for w in SOFT)}
    solid = {p for p, v in blocks.items() if v in hard}
    low = min(p[1] for p in blocks)
    stand = {(x, y + 1, z) for x, y, z in solid if (x, y + 1, z) not in solid and (x, y + 2, z) not in solid}
    steps, back, edge = {}, collections.defaultdict(list), set()
    for x, y, z in stand:
        steps[x, y, z] = to = []
        for a, b in FLAT:
            u, w = x + a, z + b
            if (u, y + 1, w) in stand and (x, y + 2, z) not in solid:
                to.append((u, y + 1, w))
            elif (u, y, w) not in solid and (u, y + 1, w) not in solid:
                h = next((h for h in range(y, low, -1) if (u, h - 1, w) in solid), None)
                if h is None:
                    edge.add((x, y, z))
                elif (u, h, w) in stand:
                    to.append((u, h, w))
        for q in to:
            back[q].append((x, y, z))
    cells = sorted(stand)                                                    # places one can walk between both ways are one group
    at = {p: i for i, p in enumerate(cells)}
    pairs = np.array([(at[p], at[q]) for p in cells for q in steps[p]], int).reshape(-1, 2)
    _, label = connected_components(csr_matrix((np.ones(len(pairs), bool), pairs.T), (len(cells),) * 2), connection='strong')
    group = {p: int(g) for p, g in zip(cells, label)}
    members = collections.defaultdict(list)
    for p, g in group.items():
        members[g].append(p)
    out = []
    for g, cells in members.items():
        come = [p for q in cells for p in back[q] if group[p] != g and len(members[group[p]]) > 100]
        if come and len(cells) <= 100 and not edge & set(cells) and all(group[r] == g for p in cells for r in steps[p]):
            out.append(sorted(cells) if whole else (len(cells), min(cells), come[0], sum(':water' in blocks.get(p, '') for p in cells)))
    return sorted(out, reverse=True)


if __name__ == '__main__':
    found = 0
    for name in sys.argv[1:]:
        path = name if name.endswith('.nbt') else os.path.join(check_building.BLD, name + '.nbt')
        _, P, k, pal, _ = check_building.load(path)
        got = pits({tuple(p): pal[i] for p, i in zip(P.tolist(), k.tolist())})
        found += len(got)
        print(f'{os.path.basename(path)}: {len(got)} pits')
        for n, cell, come, wet in got:
            print(f'  {n} cells ({wet} in water) at {cell} in the file, in from {come}')
    sys.exit(1 if found else 0)
