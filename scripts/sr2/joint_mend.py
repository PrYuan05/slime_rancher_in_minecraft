"""Mends the places where two rebuilt buildings meet: single cells put in, changed or taken away in the finished files.

What check_joins.py finds there (a slit of one block, a hole in a floor, a hollow pillar one falls into, a step too high, a block left in the air) has
nothing to do with how a building is made from SR2's model, and terr_museum and terr_tower no longer come out of their scripts the same. So only the
cells in question are changed and everything else in a file stays as it is, byte for byte.

joint_mends.json keeps them: building -> [x, y, z in its file, block before, block now]; null is an empty cell.
sr2_building.write_structure puts them in when a building is built anew (again()).

Run from the root of the repo:
  python -I scripts/sr2/joint_mend.py put <cells.json>     new cells into the files and the book. cells.json: building -> [x, y, z (mod y100), block or null]
  python -I scripts/sr2/joint_mend.py check [<commit>]     every cell of the book is in its file; with a commit: and nothing else differs from the file there
"""
import gzip
import json
import os
import struct
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
REL = 'src/main/resources/data/mcslime/structure/sr2_bld'
BLD = os.path.join(HERE, '../..', REL)
MENDS = os.path.join(HERE, 'joint_mends.json')
AIR = 'minecraft:air'


def tidy(state):
    """one spelling for a block: its properties in order of the alphabet"""
    if not state:
        return None
    name, _, more = state.partition('[')
    return f'{name}[{",".join(sorted(more.rstrip("]").split(",")))}]' if more else name


def text(raw, i):
    n = struct.unpack_from('>H', raw, i)[0]
    return raw[i + 2:i + 2 + n].decode(), i + 2 + n


def named(tag, name, body=b''):
    return bytes([tag]) + struct.pack('>H', len(name)) + name.encode() + body


def packed(s):
    return struct.pack('>H', len(s)) + s.encode()


class File:
    """A building's file, unpacked: its palette, and its blocks as they stand in it"""

    def __init__(self, raw):
        self.raw = raw
        key = named(9, 'palette', b'\n')
        self.pal = raw.index(key) + len(key)
        n, i = struct.unpack_from('>i', raw, self.pal)[0], self.pal + 4
        self.states = []
        for _ in range(n):
            name, more = '', []
            while raw[i]:
                tag, (k, i) = raw[i], text(raw, i + 1)
                if tag == 8:
                    name, i = text(raw, i)
                    continue
                assert tag == 10 and k == 'Properties', (tag, k)
                while raw[i]:
                    assert raw[i] == 8, raw[i]
                    k, i = text(raw, i + 1)
                    v, i = text(raw, i)
                    more.append(f'{k}={v}')
                i += 1
            i += 1
            self.states.append(tidy(name + (f'[{",".join(more)}]' if more else '')))
        self.end = i
        key = named(9, 'blocks', b'\n')
        self.head = raw.index(key) + len(key)
        self.count = struct.unpack_from('>i', raw, self.head)[0]
        key = named(9, 'size', b'\3' + struct.pack('>i', 3))
        self.size = struct.unpack_from('>3i', raw, raw.index(key) + len(key))

    def records(self):
        """{cell: (block, where its record begins, where it ends, whether it has data of its own)}"""
        raw, i, out = self.raw, self.head + 4, {}
        for _ in range(self.count):
            a, pos, state, data = i, None, None, False
            while raw[i]:
                tag, k = raw[i], raw[i + 3]                            # pos, state or nbt
                if k == 112:
                    pos, i = struct.unpack_from('>3i', raw, i + 11), i + 23
                elif k == 115:
                    state, i = struct.unpack_from('>i', raw, i + 8)[0], i + 12
                else:
                    assert tag == 10, tag
                    data, i = True, skip(raw, i + 6)
            i += 1
            out[pos] = self.states[state], a, i, data
        self.tail = i
        return out

    def change(self, cells):
        """cells: {cell: block or None}. The file with them, and {cell: block before}"""
        has = self.records()
        was = {c: (has[c][0] if c in has else None) for c in cells}
        more, code, cut, new = b'', {s: i for i, s in enumerate(self.states)}, [], b''
        last = len(self.states)                                             # a palette may name a block twice: count the entries, not the names
        for c, now in cells.items():
            assert all(0 <= v < s for v, s in zip(c, self.size)), (c, 'lies outside', self.size)
            assert c not in has or not has[c][3], (c, 'has data of its own', has[c][0])
            if now is not None and now not in code:
                code[now], last = last, last + 1
                name, _, rest = now.partition('[')
                more += named(8, 'Name', packed(name))
                if rest:
                    more += named(10, 'Properties') + b''.join(named(8, k, packed(v)) for k, v in (p.split('=') for p in rest[:-1].split(','))) + b'\0'
                more += b'\0'
            one = b'' if now is None else named(3, 'state', struct.pack('>i', code[now])) + named(9, 'pos', b'\3' + struct.pack('>4i', 3, *c)) + b'\0'
            if c in has:
                cut.append((*has[c][1:3], one))
            else:
                new += one
        raw, body, at = self.raw, [], self.head + 4
        for a, b, one in sorted(cut):
            body += [raw[at:a], one]
            at = b
        body += [raw[at:self.tail], new]
        n = self.count + sum(was[c] is None and v is not None for c, v in cells.items()) - sum(was[c] is not None and v is None for c, v in cells.items())
        return b''.join([raw[:self.pal], struct.pack('>i', last), raw[self.pal + 4:self.end], more, raw[self.end:self.head], struct.pack('>i', n), *body, raw[self.tail:]]), was


def skip(raw, i):
    """past what a compound holds"""
    while raw[i]:
        tag, (_, i) = raw[i], text(raw, i + 1)
        i = skip(raw, i) if tag == 10 else text(raw, i)[1] if tag == 8 else i + {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}[tag]
    return i + 1


def book():
    return json.load(open(MENDS, encoding='utf-8')) if os.path.exists(MENDS) else {}


def origin(name):
    return json.load(open(f'{BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']


def put(file):
    kept, done = book(), {}                                            # nothing is written before all of it is right
    for name, rows in json.load(open(file, encoding='utf-8')).items():
        at, path = origin(name), f'{BLD}/{name}.nbt'
        cells = {tuple(a - b for a, b in zip(r[:3], at)): tidy(r[3]) for r in rows}
        if not cells:
            continue
        raw, was = File(gzip.open(path).read()).change(cells)
        old = {tuple(r[:3]): r[3:] for r in kept.get(name, ())}         # mended a second time: from what the script makes to what it is now
        for c, now in cells.items():
            old[c] = [old[c][0] if c in old else was[c], now]
        rows = [[*c, *v] for c, v in sorted(old.items()) if v[0] != v[1]]
        kept[name] = rows
        if not rows:
            del kept[name]
        done[path] = gzip.compress(raw, 9, mtime=0)
        print(name, len(cells), 'cells changed, in the book now', len(rows))
    for path, data in done.items():
        open(path, 'wb').write(data)
    with open(MENDS, 'w', encoding='utf-8', newline='\n') as f:
        f.write('{\n' + ',\n'.join(f'{json.dumps(k)}: {json.dumps(v)}' for k, v in sorted(kept.items())) + '\n}\n')


def again(name, palette, blocks):
    """a building built anew: its blocks [(x, y, z, which of the palette, data)] with the mends of its joints. One whose cell holds something else by now
    is left out, and counted"""
    mends = book().get(name, ())
    if not mends:
        return blocks
    want = {tuple(r[:3]): r[3:] for r in mends}
    here = {b[:3]: tidy(palette[b[3]]) for b in blocks if b[:3] in want}
    good = {c: now for c, (was, now) in want.items() if (here.get(c) or AIR) == (was or AIR)}
    blocks = [b for b in blocks if b[:3] not in good]
    code = {tidy(p): i for i, p in enumerate(palette)}
    for c, now in good.items():
        if now is not None:
            if now not in code:
                code[now] = len(palette)
                palette.append(now)
            blocks.append((*c, code[now], ''))
    print('joints mended again:', len(good), 'of', len(mends))
    return blocks


def check(commit=''):
    bad, kept = 0, book()
    names = set(kept)
    if commit:
        git = lambda *a: subprocess.run(['git', '-C', os.path.join(HERE, '../..'), *a], capture_output=True, check=True).stdout
        names |= {os.path.basename(p)[:-4] for p in git('diff', '--name-only', commit, '--', REL).decode().split() if p.endswith('.nbt')}
    for name in sorted(names):
        want = {tuple(r[:3]): r[3:] for r in kept.get(name, ())}
        now = {c: r[0] for c, r in File(gzip.open(f'{BLD}/{name}.nbt').read()).records().items()}
        off = [c for c, (_, v) in want.items() if now.get(c) != v]
        line = f'{name}: {len(want)} cells'
        if off:
            line += f', NOT as in the book: {len(off)} {off[:4]}'
        if commit:
            was = {c: r[0] for c, r in File(gzip.decompress(git('show', f'{commit}:{REL}/{name}.nbt'))).records().items()}
            other = [c for c in was.keys() | now.keys() if was.get(c) != now.get(c) and c not in want]
            line += f', {len(was)} blocks before, {len(now)} now, others changed: {len(other)} {other[:4] if other else ""}'
            off += other
        bad += len(off)
        print(line)
    print('wrong:', bad)
    sys.exit(bad > 0)


if __name__ == '__main__':
    {'put': put, 'check': check}[sys.argv[1]](*sys.argv[2:])
