"""One layer of stone in hollow towers and in gaps between roofs that are deeper than the jetpack's 12 blocks, so that whoever falls in gets out.

The two panes missing from the greenhouse hall's roof too. lids.json holds the cells by building, in the mod's coordinates, with the block where it
is not smooth stone. dream_kit.write puts them in when a building is built anew; this puts them into
finished files and leaves everything else in them as it is (terr_museum and terr_tower no longer come out of their scripts the same).
Run from the root of the repo: python -I scripts/sr2/lids.py
"""
import gzip
import json
import os
import re
import struct

HERE = os.path.dirname(os.path.abspath(__file__))
BLD = os.path.join(HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
SMOOTH = 'mcslime:labyrinth_sky_smooth'


def named(tag, name, body):
    return bytes([tag]) + struct.pack('>H', len(name)) + name + body


def add(name, cells):
    path = f'{BLD}/{name}.nbt'
    raw = gzip.open(path).read()
    origin = json.load(open(f'{BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']
    pal = raw.index(named(9, b'palette', b'\n'))
    names = re.findall(rb'\x08\x00\x04Name\x00.([a-z_:0-9/]+)', raw[pal:], re.S)
    count = struct.unpack('>i', raw[pal + 11:pal + 15])[0]
    assert len(names) == count, (name, len(names), count)
    head = raw.index(named(9, b'blocks', b'\n')) + 10
    n = struct.unpack('>i', raw[head:head + 4])[0]
    at = lambda p: named(9, b'pos', b'\x03' + struct.pack('>i3i', 3, *(a - b for a, b in zip(p[:3], origin))))
    new = [p for p in cells if at(p) not in raw]
    state = lambda p: named(3, b'state', struct.pack('>i', names.index((*p, SMOOTH)[3].encode())))
    raw = raw[:head] + struct.pack('>i', n + len(new)) + b''.join(state(p) + at(p) + b'\0' for p in new) + raw[head + 4:]
    if new:
        open(path, 'wb').write(gzip.compress(raw, 9, mtime=0))
    print(name, len(new), 'of', len(cells))


if __name__ == '__main__':
    for name, cells in json.load(open(f'{HERE}/lids.json', encoding='utf-8')).items():
        add(name, cells)
