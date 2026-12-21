"""Turn a straight glass tube in an sr2_bld structure into a round stone tube (2026-12-21, user: 「改成圓石管：照錄影改回
圓斷面、實心石牆加圓窗」 - the Waterworks connection's tube is a solid round stone pipe with round windows in the
user's play video, though SR2's mesh there is labyCurvedGlassFull).

Along z0..z1 (structure blocks) round the axis (ax, ay): the ring r_in < r <= r_out becomes the wall block (copper bands kept),
glass anywhere in the section goes, and every `step` blocks a round window (a plus of glass) opens on both sides at
the axis' height. Nothing inside r_in is touched (the floor, the water channel, the seaweed stay).

Run: python -I sr2_round_tube.py <in.nbt> <out.nbt> ax ay z0 z1 r_in r_out [step] [wall block, default sky smooth]
"""
import gzip, struct, sys, math

def read(path):
    b = gzip.decompress(open(path, 'rb').read()); i = [0]
    def u(f):
        v = struct.unpack_from('>' + f, b, i[0]); i[0] += struct.calcsize('>' + f); return v[0]
    def s():
        n = u('H'); v = b[i[0]:i[0] + n].decode('utf8'); i[0] += n; return v
    def pl(t):
        if t == 1: return ('b', u('b'))
        if t == 2: return ('h', u('h'))
        if t == 3: return ('i', u('i'))
        if t == 4: return ('q', u('q'))
        if t == 5: return ('f', u('f'))
        if t == 6: return ('d', u('d'))
        if t == 8: return ('s', s())
        if t == 9:
            et = u('b'); n = u('i'); return ('l', et, [pl(et) for _ in range(n)])
        if t == 10:
            d = {}
            while True:
                tt = u('b')
                if tt == 0: return ('c', d)
                k = s(); d[k] = pl(tt)
        raise ValueError('tag %d' % t)
    t = u('b'); s(); return pl(t)

def write(tag, path):
    out = bytearray()
    def s(v): e = v.encode('utf8'); out.extend(struct.pack('>H', len(e))); out.extend(e)
    TID = {'b': 1, 'h': 2, 'i': 3, 'q': 4, 'f': 5, 'd': 6, 's': 8, 'l': 9, 'c': 10}
    def pl(t):
        k = t[0]
        if k in 'bhiqfd': out.extend(struct.pack('>' + k, t[1]))
        elif k == 's': s(t[1])
        elif k == 'l':
            out.extend(struct.pack('>b', t[1] if t[2] or t[1] else 0)); out.extend(struct.pack('>i', len(t[2])))
            for e in t[2]: pl(e)
        elif k == 'c':
            for name, v in t[1].items():
                out.extend(struct.pack('>b', TID[v[0]])); s(name); pl(v)
            out.extend(b'\x00')
    out.extend(b'\x0a'); s(''); pl(tag)
    open(path, 'wb').write(gzip.compress(bytes(out)))

def main():
    src, dst = sys.argv[1], sys.argv[2]
    ax, ay = float(sys.argv[3]), float(sys.argv[4])
    z0, z1, r_in, r_out = int(sys.argv[5]), int(sys.argv[6]), float(sys.argv[7]), float(sys.argv[8])
    step = int(sys.argv[9]) if len(sys.argv) > 9 else 8
    wall = sys.argv[10] if len(sys.argv) > 10 else 'mcslime:labyrinth_sky_smooth'   # user 12-21: 「換成smooth石」 (coursing looked like wood)
    root = read(src)[1]
    pal = root['palette'][2]
    names = [p[1].get('Name', p[1].get('id', ('s', '')))[1] for p in pal]
    key = 'Name' if 'Name' in pal[0][1] else 'id'
    def idx(n):
        if n not in names:
            names.append(n); pal.append(('c', {key: ('s', n)}))
        return names.index(n)
    blocks = {}
    for e in root['blocks'][2]:
        d = e[1]; p = tuple(v[1] for v in d['pos'][2]); blocks[p] = d['state'][1]
    sx, sy, sz = (v[1] for v in root['size'][2])
    STONE, GLASS = idx(wall), idx('minecraft:light_blue_stained_glass')
    keep = {i for i, n in enumerate(names) if 'copper' in n or 'steel' in n}
    glass = {i for i, n in enumerate(names) if 'glass' in n}
    changed = 0
    for z in range(max(0, z0), min(sz, z1 + 1)):
        zc = z0 + (z - z0) // step * step + step // 2          # the nearest window's centre along the tube
        for x in range(sx):
            for y in range(sy):
                r = math.hypot(x + 0.5 - ax, y + 0.5 - ay)
                p = (x, y, z); cur = blocks.get(p)
                if r <= r_in:
                    if cur in glass: del blocks[p]; changed += 1
                    continue
                if r > r_out:
                    if cur in glass: del blocks[p]; changed += 1
                    continue
                if cur in keep: continue
                # a round window (a 3 x 3 plus) on each side, at the axis' height
                side = abs(x + 0.5 - ax) > r_in * 0.7 and (z - zc) ** 2 + (y + 0.5 - ay) ** 2 <= 2.0
                new = GLASS if side else STONE
                if cur != new: blocks[p] = new; changed += 1
    root['blocks'] = ('l', 10, [('c', {'pos': ('l', 3, [('i', p[0]), ('i', p[1]), ('i', p[2])]), 'state': ('i', st)})
                                 for p, st in sorted(blocks.items())])
    write(('c', root), dst)
    print(f'{changed} blocks changed; palette {len(names)}')

if __name__ == '__main__':
    main()
