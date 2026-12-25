"""找出地圖建築裡「圓框的弧端接到別的東西」的地方，印出 build_sky_bronze.py 的 MEETS 表。

弧的盡頭如果接著同一個圓框的下一格、或接著直段，就不用管；接到別的圓框、銅邊、圓飾或牆的，弧要往裡面再長一小段，
不然會在格線上斷掉，留下一道縫。弧幾乎正對著牆的（斜口不到 0.35 px）看不出來，不列。建築改過之後重跑一次，把印出來的表貼回 MEETS。

    python -X utf8 docs/art_spec_v7/labyrinth/ring_ends.py [其他的 .nbt ...]      # 不給檔名就讀 data/mcslime/structure 底下全部
"""
import gzip
import re
import struct
import sys
from collections import defaultdict
from math import cos, sin
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_sky_bronze import WIDTH, ring_cells, ring_runs  # noqa: E402
from sky_kit import ASSETS  # noqa: E402

RIGHT = {'south': (1, 0, 0), 'north': (-1, 0, 0), 'east': (0, 0, -1), 'west': (0, 0, 1), 'up': (-1, 0, 0), 'down': (-1, 0, 0)}
UP = {'up': (0, 0, 1), 'down': (0, 0, -1)}
SOFT = re.compile('air|water|void|leaves|grass|vine|ivy|flower|slime_sea')                # what does not hide the end of an arc
SIZE = {1: 'b', 2: 'h', 3: 'i', 4: 'q', 5: 'f', 6: 'd'}


def tag(b, o, t):
    if t in SIZE:
        return struct.unpack_from('>' + SIZE[t], b, o)[0], o + struct.calcsize(SIZE[t])
    if t == 8:
        n = struct.unpack_from('>H', b, o)[0]
        return b[o + 2:o + 2 + n].decode('utf8', 'replace'), o + 2 + n
    if t == 9:
        k, n = b[o], struct.unpack_from('>i', b, o + 1)[0]
        o, out = o + 5, []
        for _ in range(n):
            v, o = tag(b, o, k)
            out.append(v)
        return out, o
    if t == 10:
        out = {}
        while b[o]:
            k, (name, o) = b[o], tag(b, o + 1, 8)
            out[name], o = tag(b, o, k)
        return out, o + 1
    n, wide = struct.unpack_from('>i', b, o)[0], {7: 1, 11: 4, 12: 8}[t]
    return None, o + 4 + n * wide


def blocks(path):
    """{place: 'name[state=value,...]'}"""
    b = path.read_bytes()
    b = gzip.decompress(b) if b[:2] == b'\x1f\x8b' else b
    root = tag(b, 3 + struct.unpack_from('>H', b, 1)[0], 10)[0]
    look = [p.get('Name', p.get('id')) + '[' + ','.join(f'{k}={v}' for k, v in sorted((p.get('Properties') or p.get('properties') or {}).items())) + ']' for p in root.get('palette') or root['palettes'][0]]
    return {tuple(e['pos']): look[e['state']] for e in root['blocks']}


def ends(b, say):
    """(size, cell, 'w' or 'e') of every arc's end that meets something else."""
    for p, state in b.items():
        m = re.match(r'mcslime:labyrinth_brass_ring_d(\d+)\[cell=(\d+),facing=(\w+)', state)
        if not m:
            continue
        d, f = int(m[1]), m[3]
        cells, runs = CELLS[d], RUNS[d]
        c, over, up = cells[int(m[2])], RIGHT[f], UP.get(f, (0, 1, 0))
        at = lambda dx, dy: b.get(tuple(p[i] + over[i] * dx + up[i] * dy for i in range(3)), 'air')
        for k, (start, stop, here) in enumerate(runs):
            for end, g, n in (('w', start, runs[k - 1][2]), ('e', stop, runs[(k + 1) % len(runs)][2])) if here == c else ():
                dx, dy = n[0] - c[0], n[1] - c[1]
                near = [at(dx, dy)] + ([at(dx, 0), at(0, dy)] if dx and dy else [])
                if near[0].startswith(f'mcslime:labyrinth_brass_ring_d{d}[cell={cells.index(n)},facing={f}') or near[0].startswith('mcslime:labyrinth_brass_band['):
                    continue
                met = [t for t in near if not SOFT.search(t.split('[')[0])]
                gap = WIDTH[d] / 2 * (abs(cos(g) / sin(g)) if not dy else abs(sin(g) / cos(g)) if not dx else 1)
                if met and (gap > 0.35 or 'brass_ring' in met[0]):
                    say(f'  d{d} {c} {end} at {p} facing {f}: {met[0]}')
                    yield d, c, end


if __name__ == '__main__':
    CELLS, RUNS = {d: ring_cells(d) for d in WIDTH}, {d: ring_runs(d) for d in WIDTH}
    found, uses = defaultdict(lambda: defaultdict(set)), 0
    for path in [Path(a) for a in sys.argv[1:]] or sorted((ASSETS.parents[1] / 'data/mcslime/structure').rglob('*.nbt')):
        told = []
        for d, (x, y), end in ends(blocks(path), told.append):
            found[d][x, y].add(end)
            found[d][d - 1 - x, y].add('e' if end == 'w' else 'w')                         # a mirrored building has it the other way round
            uses += 1
        if told:
            print(path.stem, *told, sep='\n', file=sys.stderr)
    print(f'# {uses} ends in the buildings, {sum(len(e) for v in found.values() for e in v.values())} different ones')
    print('MEETS = {')
    for d in sorted(found):
        print(f"    {d}: {{{', '.join(f'{c}: {chr(39)}' + ''.join(sorted(found[d][c])) + chr(39) for c in sorted(found[d]))}}},")
    print('}')
