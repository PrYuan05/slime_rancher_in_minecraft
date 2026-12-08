"""Route A M2: lays the vault room's floor decor into the generated story template.

Mirrors StoryStructureBuilder.decorateEvWaterfallVault (keep the two in step) so the .nbt can be updated without a
full runData, which would also rewrite every other generated file. Idempotent: running it twice gives the same file.

Run from the repo root:  python docs/art_spec_v7/terrain/patch_vault_template.py
"""
import gzip, io, struct

PATH = 'src/generated/resources/data/mcslime/structure/story/ev_waterfall_vault.nbt'


# ---------------------------------------------------------------- minimal NBT reader / writer (keeps every tag type)
def _rs(f):
    n = struct.unpack('>H', f.read(2))[0]
    return f.read(n).decode('utf-8')


def _r(f, t):
    if t == 1: return struct.unpack('>b', f.read(1))[0]
    if t == 2: return struct.unpack('>h', f.read(2))[0]
    if t == 3: return struct.unpack('>i', f.read(4))[0]
    if t == 4: return struct.unpack('>q', f.read(8))[0]
    if t == 5: return struct.unpack('>f', f.read(4))[0]
    if t == 6: return struct.unpack('>d', f.read(8))[0]
    if t == 7: return f.read(struct.unpack('>i', f.read(4))[0])
    if t == 8: return _rs(f)
    if t == 9:
        it = f.read(1)[0]
        n = struct.unpack('>i', f.read(4))[0]
        return (it, [_r(f, it) for _ in range(n)])
    if t == 10:
        d = {}
        while True:
            tt = f.read(1)[0]
            if tt == 0: return d
            k = _rs(f)
            d[k] = (tt, _r(f, tt))
    if t == 11:
        n = struct.unpack('>i', f.read(4))[0]
        return list(struct.unpack('>%di' % n, f.read(4 * n)))
    if t == 12:
        n = struct.unpack('>i', f.read(4))[0]
        return list(struct.unpack('>%dq' % n, f.read(8 * n)))
    raise ValueError('tag %d' % t)


def _ws(b, v):
    e = v.encode('utf-8')
    b.write(struct.pack('>H', len(e)) + e)


def _w(b, t, v):
    if t == 1: b.write(struct.pack('>b', v))
    elif t == 2: b.write(struct.pack('>h', v))
    elif t == 3: b.write(struct.pack('>i', v))
    elif t == 4: b.write(struct.pack('>q', v))
    elif t == 5: b.write(struct.pack('>f', v))
    elif t == 6: b.write(struct.pack('>d', v))
    elif t == 7: b.write(struct.pack('>i', len(v)) + v)
    elif t == 8: _ws(b, v)
    elif t == 9:
        it, items = v
        b.write(bytes([it]) + struct.pack('>i', len(items)))
        for x in items: _w(b, it, x)
    elif t == 10:
        for k, (tt, vv) in v.items():
            b.write(bytes([tt])); _ws(b, k); _w(b, tt, vv)
        b.write(b'\x00')
    elif t == 11: b.write(struct.pack('>i', len(v)) + struct.pack('>%di' % len(v), *v))
    elif t == 12: b.write(struct.pack('>i', len(v)) + struct.pack('>%dq' % len(v), *v))


def read(path):
    f = io.BytesIO(gzip.decompress(open(path, 'rb').read()))
    assert f.read(1)[0] == 10
    name = _rs(f)
    return name, _r(f, 10)


def write(path, name, root):
    b = io.BytesIO()
    b.write(b'\x0a'); _ws(b, name); _w(b, 10, root)
    open(path, 'wb').write(gzip.compress(b.getvalue(), mtime=0))


# ---------------------------------------------------------------- the decor (same order as the Java builder)
def decor():
    out = []
    def put(x, y, z, block): out.append((x, y, z, block))
    def fill(x0, y0, z0, x1, y1, z1, block):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                for x in range(x0, x1 + 1):
                    put(x, y, z, block)
    fill(4, 0, 6, 14, 0, 8, 'minecraft:cut_red_sandstone')
    for x in (5, 9, 13): put(x, 0, 7, 'minecraft:chiseled_red_sandstone')
    for x in (7, 11): put(x, 1, 7, 'minecraft:lantern')
    fill(8, 0, 9, 10, 0, 14, 'minecraft:smooth_red_sandstone')
    for x in (7, 11):
        put(x, 0, 13, 'minecraft:chiseled_red_sandstone')
        put(x, 1, 13, 'minecraft:lantern')
    sides = [(-3, 0), (3, 0), (0, -3), (0, 3)]
    corners = [(-2, -2), (2, -2), (-2, 2), (2, 2)]
    for dx, dz in sides: put(4 + dx, 0, 3 + dz, 'minecraft:pearlescent_froglight')
    for dx, dz in corners:
        put(4 + dx, 0, 3 + dz, 'minecraft:amethyst_block')
        put(4 + dx, 1, 3 + dz, 'minecraft:amethyst_cluster')
    for dx, dz in sides: put(13 + dx, 0, 3 + dz, 'minecraft:ochre_froglight')
    for dx, dz in corners:
        put(13 + dx, 0, 3 + dz, 'minecraft:chiseled_red_sandstone')
        put(13 + dx, 1, 3 + dz, 'minecraft:lantern')
    return out


def main():
    name, root = read(PATH)
    pal_t, palette = root['palette'][1]
    blocks_t, blocks = root['blocks'][1]
    key = 'id' if 'id' in palette[0] else 'Name'
    index = {p[key][1]: i for i, p in enumerate(palette) if 'Properties' not in p}
    def state(block):
        if block not in index:
            index[block] = len(palette)
            palette.append({key: (8, block)})
        return index[block]
    at = {}
    for i, b in enumerate(blocks):
        at[tuple(b['pos'][1][1])] = i
    changed = 0
    for x, y, z, block in decor():
        s = state(block)
        i = at.get((x, y, z))
        if i is None:
            at[(x, y, z)] = len(blocks)
            blocks.append({'pos': (9, (3, [x, y, z])), 'state': (3, s)})
            changed += 1
        else:
            b = blocks[i]
            assert 'nbt' not in b, 'decor would replace a block entity at %s' % ((x, y, z),)
            if b['state'][1] != s:
                b['state'] = (3, s)
                changed += 1
    write(PATH, name, root)
    print('%s: %d cells changed, palette %d' % (PATH, changed, len(palette)))


if __name__ == '__main__':
    main()
