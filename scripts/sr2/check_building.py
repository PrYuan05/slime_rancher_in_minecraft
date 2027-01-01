"""Checks one SR2 building's structure file: blocks shared with the other buildings, open water, loose pieces.

A building's place in the Sky's frame (mod, y100, 1 block a metre) is `origin_mod_y100` in its <name>_mechs.json next
to the structure file; --origin gives it for a file that has none.

  overlap     blocks where another building has a block too (they are taken out of one of them before the map)
  water       bot_air: water over air; side_exp: water with air beside it - both must be 0, or it floods in game
  pools       <name>_mechs.json's `pools` lists the only cells that may hold water (cells_mod); water anywhere else, a
              listed cell without water, a rim that is not a full block, a rim no higher than the water, water over a
              pool or level with a geyser's cells: each is a fault. A file without `pools` gets the water check alone
  duplicates  a position written twice in the file (the game keeps the last one)
  6-conn      pieces that touch by faces; more than one = something floats (small ones are listed with their blocks)

Run: python -I check_building.py <name or .nbt> [--dir=<sr2_bld dir>] [--origin=x,y,z] [--against=a,b,...]
     [--allow-overlap] [--max-pieces=1] [--all-pieces]      (without it only the 20 largest loose pieces are listed)
Exit code 1 when something needs a look: water open, duplicates, too many pieces, or an overlap without --allow-overlap.
"""
import sys, os, json, gzip, struct, collections
import numpy as np

BLD = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'data', 'mcslime',
                   'structure', 'sr2_bld')


def read_nbt(path):
    with gzip.open(path, 'rb') as f:
        data = f.read()
    pos = 0

    def take(fmt):
        nonlocal pos
        v = struct.unpack_from(fmt, data, pos)[0]
        pos += struct.calcsize(fmt)
        return v

    def text():
        nonlocal pos
        n = take('>H')
        s = data[pos:pos + n].decode('utf-8', 'replace')
        pos += n
        return s

    def block_list(n):
        """The 'blocks' list in one go: every record has the same bytes but for its pos and state (else None)."""
        nonlocal pos
        start = pos
        payload(10)
        size = pos - start
        first = data[start:pos]
        ip, st = first.find(b'\x00\x03pos') + 10, first.find(b'\x00\x05state') + 7
        if ip < 10 or st < 7 or start + n * size > len(data):
            pos = start
            return None
        rec = np.frombuffer(data, np.uint8, n * size, start).reshape(n, size)
        fixed = np.ones(size, bool)
        fixed[ip:ip + 12] = fixed[st:st + 4] = False
        if not (rec[:, fixed] == rec[0, fixed]).all():
            pos = start
            return None
        pos = start + n * size
        return (rec[:, ip:ip + 12].copy().view('>i4').astype(np.int64), rec[:, st:st + 4].copy().view('>i4')[:, 0].astype(np.int64))

    def payload(t, key=None):
        nonlocal pos
        if t in (1, 2, 3, 4, 5, 6):
            return take({1: '>b', 2: '>h', 3: '>i', 4: '>q', 5: '>f', 6: '>d'}[t])
        if t == 7:
            n = take('>i')
            pos += n
            return data[pos - n:pos]
        if t == 8:
            return text()
        if t == 9:
            et, n = take('>B'), take('>i')
            if key == 'blocks' and et == 10 and n:
                fast = block_list(n)
                if fast is not None:
                    return fast
            return [payload(et) for _ in range(n)]
        if t == 10:
            d = {}
            while (ct := take('>B')) != 0:
                k = text()
                d[k] = payload(ct, k)
            return d
        if t in (11, 12):
            return [take('>i' if t == 11 else '>q') for _ in range(take('>i'))]
        raise ValueError(f'bad tag {t} at {pos}')

    t = take('>B')
    text()
    return payload(t)


def load(path):
    """size, positions (n x 3), palette index of each, palette ['id' or 'id[k=v,...]'], positions written twice"""
    root = read_nbt(path)
    pal = []
    for p in root['palette']:
        props = p.get('Properties') or {}
        pal.append(p['Name'] + ('[' + ','.join(f'{k}={v}' for k, v in sorted(props.items())) + ']' if props else ''))
    b = root['blocks']
    if isinstance(b, tuple):
        P, C = b
    else:
        P = np.array([q['pos'] for q in b], np.int64).reshape(-1, 3)
        C = np.array([q['state'] for q in b], np.int64)
    dup = len(P) - len(np.unique(keys(P)))
    solid = np.array([not n.startswith(('minecraft:air', 'minecraft:structure_void')) for n in pal])[C]
    return root['size'], P[solid], C[solid], pal, dup


def keys(P):
    """one number for each position (any frame within +-10,000)"""
    Q = np.asarray(P, np.int64) + 10000
    return (Q[:, 0] * 40000 + Q[:, 1]) * 40000 + Q[:, 2]


def origin_of(path, given=None):
    if given:
        return tuple(int(v) for v in given.split(','))
    side = path[:-4] + '_mechs.json'
    if os.path.exists(side):
        with open(side, encoding='utf-8') as f:
            o = json.load(f).get('origin_mod_y100')
        if o:
            return tuple(o)
    return None


def box(P):
    return ' '.join(f'{n}={lo}..{hi}' for n, lo, hi in zip('xyz', P.min(0), P.max(0)))


THIN = ('slab', 'stairs', 'wall', 'fence', 'pane', 'vine', 'tuft', 'pot', 'carpet', 'lantern', 'torch', 'chain', 'bars',
        'trapdoor', 'door', 'flower', 'geyser', 'bridge_arch', 'round_pillar', 'plate', 'button', 'leaves')


def pool_faults(mechs, at, water):
    """What is wrong with the basins' water (see `pools` above); at: block of each cell, water: the cells that hold water."""
    bad, allowed = [], set()
    for pool in mechs['pools']:
        cells = set(map(tuple, pool['cells_mod']))
        allowed |= cells
        dry = cells - water
        if dry:
            bad.append(f"{pool['name']}: {len(dry)} cells without water")
        rim = {(x + dx, y, z + dz) for x, y, z in cells for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))} - cells
        floor = {(x, y - 1, z) for x, y, z in cells} - cells
        # a pipe is no full block, but water does not wash it away and does not run into a dry one (LabyrinthPipeWaterBlock): neither the pipe nor its hollow is a gap
        rim -= {(x, y, z) for x, y, z in rim if (x, y, z) not in at and all('labyrinth_pipe_' in at.get(q, '') for q in ((x + 1, y, z), (x - 1, y, z), (x, y, z + 1), (x, y, z - 1)))}
        weak = [q for q in rim | floor if q not in at or (any(w in at[q].split(':')[1] for w in THIN) and 'labyrinth_pipe_' not in at[q])]
        if weak:
            bad.append(f"{pool['name']}: rim or floor not a full block at {sorted(weak)[:4]}")
        top = {(x + dx, y, z + dz) for x, y, z in cells if (x, y + 1, z) not in cells for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))}   # round the surface, not round deeper layers
        lip = min((y + (2 if (x, y + 1, z) in at else 1) for x, y, z in rim & top), default=0)   # as built, not as written down
        if any(abs(y + 0.89 - pool['surface_y']) > 0.01 for x, y, z in cells if (x, y + 1, z) not in cells) or lip != pool['rim_top_y'] or lip <= pool['surface_y']:
            bad.append(f"{pool['name']}: water {pool['surface_y']}, lowest rim {lip}, written down {pool['rim_top_y']}")
        print(f"pool {pool['name']}: {len(cells)} water, surface {pool['surface_y']}, lowest rim {lip}, {len(rim)} rim blocks")
    out = water - allowed
    print(f'water outside the pools: {len(out)}')
    if out:
        bad.append(f'{len(out)} water outside the pools, first {sorted(out)[:4]}')
    for e in mechs.get('mechs', ()):
        if 'labyrinth_geyser' in e.get('block', ''):
            x, y, z = e['mod']
            r = 2 if 'geyser_small' in e['block'] else 3
            wet = [q for q in water if abs(q[0] - x) <= r and abs(q[2] - z) <= r and y <= q[1] <= y + 1]
            if wet:
                bad.append(f'geyser at {e["mod"]} flooded')
    return bad


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--') and '=' in a)
    flags = {a[2:] for a in sys.argv[1:] if a.startswith('--') and '=' not in a}
    if len(args) != 1:
        sys.exit(__doc__)
    bld = opt.get('dir', BLD)
    path = args[0] if args[0].endswith('.nbt') else os.path.join(bld, args[0] + '.nbt')
    name = os.path.basename(path)[:-4]
    size, P, C, pal, dup = load(path)
    org = origin_of(path, opt.get('origin'))
    M = P + np.array(org or (0, 0, 0))   # what is printed is in the mod frame
    ids = [n.split('[')[0] for n in pal]
    bad = []
    print(f'== {name}  size {size}  origin {org}  {len(P)} blocks')
    count = collections.Counter()
    for c, k in zip(*np.unique(C, return_counts=True)):
        count[ids[c]] += int(k)
    for n, k in count.most_common(14):
        print(f'   {k:7d} {n}')
    print(f'duplicates: {dup}')
    if dup:
        bad.append(f'{dup} positions written twice')

    if org is None:
        print('overlap: no origin (no _mechs.json, no --origin), not checked')
    else:
        names = opt['against'].split(',') if 'against' in opt else sorted(
            f[:-4] for f in os.listdir(bld) if f.endswith('.nbt') and f[:-4] != name and not f.startswith('preview_'))
        here = keys(M)
        for other in names:
            op = os.path.join(bld, other + '.nbt')
            oo = origin_of(op)
            if oo is None:
                print(f'overlap {other}: no origin, not checked')
                continue
            both = M[np.isin(here, keys(load(op)[1] + np.array(oo)))]
            print(f'overlap {other}: {len(both)}' + (f'  mod {box(both)}' if len(both) else ''))
            if len(both) and 'allow-overlap' not in flags:
                bad.append(f'{len(both)} blocks shared with {other}')

    solid = np.zeros(np.array(size) + 2, bool)   # a rim of air around it
    I = P + 1
    solid[I[:, 0], I[:, 1], I[:, 2]] = True
    wet = np.array([n.startswith(('minecraft:water', 'minecraft:kelp', 'minecraft:seagrass', 'minecraft:tall_seagrass')) or 'waterlogged=true' in n for n in pal])[C]
    W = I[wet]
    under = int((~solid[W[:, 0], W[:, 1] - 1, W[:, 2]]).sum())
    pipe = np.zeros_like(solid)                  # a pipe's hollow, pipe on all four sides: water does not run into it
    pipe[I[:, 0], I[:, 1], I[:, 2]] = np.array(['labyrinth_pipe_' in n for n in pal])[C]
    shut = solid | np.roll(pipe, 1, 0) & np.roll(pipe, -1, 0) & np.roll(pipe, 1, 2) & np.roll(pipe, -1, 2)
    side = sum(int((~shut[W[:, 0] + dx, W[:, 1], W[:, 2] + dz]).sum()) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
    print(f'water: {len(W)}  bot_air={under}  side_exp={side}' + (f'  mod {box(M[wet])}' if len(W) else ''))
    if under or side:
        bad.append(f'open water (bot_air {under}, side_exp {side})')
    mech = path[:-4] + '_mechs.json'
    mechs = json.load(open(mech, encoding='utf-8')) if os.path.exists(mech) else {}
    if org is not None and 'pools' in mechs:
        bad += pool_faults(mechs, {tuple(p): pal[c] for p, c in zip(M.tolist(), C.tolist())}, set(map(tuple, M[wet].tolist())))

    from scipy import ndimage
    lab, n = ndimage.label(solid)   # the default structure is the 6 face neighbours
    of = lab[I[:, 0], I[:, 1], I[:, 2]]
    sizes = np.bincount(of, minlength=n + 1)
    print(f'6-conn pieces: {n}')
    whole = 'all-pieces' in flags
    order = np.argsort(of, kind='stable')
    first = np.searchsorted(of[order], np.arange(n + 2))
    for k in np.argsort(-sizes, kind='stable')[1:None if whole else 21]:
        if sizes[k]:
            at = order[first[k]:first[k + 1]]
            kinds = collections.Counter(ids[c].split(':')[1] for c in C[at].tolist()).most_common(None if whole else 3)
            print(f'   {sizes[k]:6d}  mod {box(M[at])}  {kinds}')
    if n > int(opt.get('max-pieces', 1)):
        bad.append(f'{n} separate pieces')
    print('RESULT: ' + ('; '.join(bad) if bad else 'OK'))
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
