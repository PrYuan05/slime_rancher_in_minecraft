"""Turn a straight glass tube in an sr2_bld structure into a round stone tube (2026-12-21, user: 「改成圓石管：照錄影改回
圓斷面、實心石牆加圓窗」 + 「趁重拍前直接把圓窗開大、水道縮窄再一起拍」).

Integrates both geometry reshaping and sky_material_table §0 material rules in one reproducible step:
- All `labyrinth_sky_coursing` walls across the structure become `labyrinth_sky_smooth` (no plank-like coursing).
- Along `z0..z1` around the axis `(ax, ay)`: the ring `r_in < r <= r_out` becomes `wall` (copper/steel rings kept),
  glass anywhere in the section is removed, and large symmetric round windows (`exposed_copper_grate`, default 5x5
  rounded circle `r <= 2.4`) open on both sides at axis height, avoiding structural rings and punching cleanly through
  thick stone collars so daylight passes through unobstructed.
- Along the tube floor (`z0..channel_z1`), narrows the central water channel (default 3 blocks wide, symmetric around
  the tube axis) with `labyrinth_steel` curbs on both sides and `labyrinth_sky_paving` walkways outside them, keeping
  structural steel/copper rings and the south entry collar as dry thresholds (matching SR2 play4/seg_002 4:30).

Run (standard v3 command for strand_hub_connection.nbt on raw sr2_building.py output):
  python -I scripts/sr2/sr2_round_tube.py <raw.nbt> <out.nbt> 44.5 12.5 14 76 5.3 6.8
"""
import argparse, gzip, math, struct, sys


def read_nbt(path):
    b = gzip.decompress(open(path, 'rb').read())
    i = [0]

    def u(f):
        v = struct.unpack_from('>' + f, b, i[0])
        i[0] += struct.calcsize('>' + f)
        return v[0]

    def s():
        n = u('H')
        v = b[i[0]:i[0] + n].decode('utf8')
        i[0] += n
        return v

    def pl(t):
        if t == 1: return ('b', u('b'))
        if t == 2: return ('h', u('h'))
        if t == 3: return ('i', u('i'))
        if t == 4: return ('q', u('q'))
        if t == 5: return ('f', u('f'))
        if t == 6: return ('d', u('d'))
        if t == 8: return ('s', s())
        if t == 9:
            et = u('b')
            n = u('i')
            return ('l', et, [pl(et) for _ in range(n)])
        if t == 10:
            d = {}
            while True:
                tt = u('b')
                if tt == 0:
                    return ('c', d)
                k = s()
                d[k] = pl(tt)
        raise ValueError('tag %d' % t)

    t = u('b')
    s()
    return pl(t)


def write_nbt(tag, path):
    out = bytearray()
    TID = {'b': 1, 'h': 2, 'i': 3, 'q': 4, 'f': 5, 'd': 6, 's': 8, 'l': 9, 'c': 10}

    def s(v):
        e = v.encode('utf8')
        out.extend(struct.pack('>H', len(e)))
        out.extend(e)

    def pl(t):
        k = t[0]
        if k in 'bhiqfd':
            out.extend(struct.pack('>' + k, t[1]))
        elif k == 's':
            s(t[1])
        elif k == 'l':
            out.extend(struct.pack('>b', t[1] if t[2] or t[1] else 0))
            out.extend(struct.pack('>i', len(t[2])))
            for e in t[2]:
                pl(e)
        elif k == 'c':
            for name, v in t[1].items():
                out.extend(struct.pack('>b', TID[v[0]]))
                s(name)
                pl(v)
            out.extend(b'\x00')

    out.extend(b'\x0a')
    s('')
    pl(tag)
    open(path, 'wb').write(gzip.compress(bytes(out)))


def detect_ring_zs(blocks, names, ax, ay, z0, z1, r_in, r_out, sx, sy):
    """Return Z slices in [z0, z1] that contain a full copper/steel ring across the upper/side arch."""
    rings = set()
    for z in range(z0, z1 + 1):
        hits = 0
        for x in range(max(0, int(ax - r_out - 1)), min(sx, int(ax + r_out + 2))):
            for y in range(max(0, int(ay - 2)), min(sy, int(ay + r_out + 2))):
                r = math.hypot(x + 0.5 - ax, y + 0.5 - ay)
                if r_in - 0.5 <= r <= r_out + 1.0:
                    st = blocks.get((x, y, z))
                    if st is not None:
                        n = names[st]
                        if 'copper' in n or 'steel' in n:
                            hits += 1
        if hits >= 22:
            rings.add(z)
    return rings


def auto_window_centers(z0, z1, ring_zs, win_radius, step):
    """Place window centers inside ring-free bays so no window collides with a copper/steel ring."""
    half = int(math.floor(win_radius))
    # Build contiguous clear spans
    spans = []
    cur = None
    for z in range(z0 + 1, z1):
        if z not in ring_zs:
            if cur is None:
                cur = [z, z]
            else:
                cur[1] = z
        else:
            if cur is not None:
                spans.append(tuple(cur))
                cur = None
    if cur is not None:
        spans.append(tuple(cur))

    centers = []
    min_span = 2 * half + 3  # require at least 1 block buffer inside bay when possible
    for a, b in spans:
        length = b - a + 1
        if length < 2 * half + 1:
            continue
        if length >= 2 * step - 2:
            # Long bay (e.g. 14 blocks): split evenly into multiple windows
            n_win = max(2, round(length / step))
            usable_a = a + half + (1 if length >= min_span else 0)
            usable_b = b - half - (1 if length >= min_span else 0)
            if n_win == 1 or usable_b <= usable_a:
                centers.append((a + b) // 2)
            else:
                for k in range(n_win):
                    zc = round(usable_a + k * (usable_b - usable_a) / (n_win - 1))
                    centers.append(int(zc))
        else:
            centers.append((a + b) // 2)
    return sorted(set(centers))


def parse_ranges(spec):
    out = []
    for part in spec.split(','):
        part = part.strip()
        if not part:
            continue
        a, b = part.split('-')
        out.append((int(a), int(b)))
    return out


def main():
    ap = argparse.ArgumentParser(description='Reshape a glass tube into a round stone tube with round windows and narrow water channel.')
    ap.add_argument('src', help='Input .nbt structure')
    ap.add_argument('dst', help='Output .nbt structure')
    ap.add_argument('ax', type=float, help='Tube axis X (block coords, e.g. 44.5)')
    ap.add_argument('ay', type=float, help='Tube axis Y (block coords, e.g. 12.5)')
    ap.add_argument('z0', type=int, help='Tube start Z (inclusive)')
    ap.add_argument('z1', type=int, help='Tube end Z (inclusive)')
    ap.add_argument('r_in', type=float, help='Tube inner radius (e.g. 5.3)')
    ap.add_argument('r_out', type=float, help='Tube outer radius (e.g. 6.8)')
    ap.add_argument('step', nargs='?', type=int, default=8, help='Target window spacing along Z (default 8)')
    ap.add_argument('wall', nargs='?', default='mcslime:labyrinth_sky_smooth', help='Wall block ID')

    ap.add_argument('--window-block', default='minecraft:exposed_copper_grate', help='Round window block ID')
    ap.add_argument('--window-radius', type=float, default=2.4, help='Round window radius in blocks (default 2.4 -> 5x5 rounded circle)')
    ap.add_argument('--window-centers', default='', help='Optional comma-separated window center Z coordinates')
    ap.add_argument('--no-punch-windows', action='store_true', help='Do not clear inner/outer stone collar skins at window circles')
    ap.add_argument('--keep-coursing', action='store_true', help='Keep labyrinth_sky_coursing instead of converting all walls to smooth')
    ap.add_argument('--no-clean-bevel', action='store_true', help='Keep stray interior paving bevels on upper tube walls')

    ap.add_argument('--channel-width', type=int, default=3, help='Central water channel width in blocks (0 disables floor/channel reshape)')
    ap.add_argument('--channel-z1', type=int, default=None, help='End Z for floor/channel reshape (default z1 + 5)')
    ap.add_argument('--floor-y', type=int, default=7, help='Floor / water surface Y (default 7)')
    ap.add_argument('--floor-half', type=int, default=3, help='Walkable interior half-width from center X (default 3 -> 7 blocks wide)')
    ap.add_argument('--curb-block', default='mcslime:labyrinth_steel', help='Water channel border curb block ID')
    ap.add_argument('--floor-block', default='mcslime:labyrinth_sky_paving', help='Walkway floor block ID')
    ap.add_argument('--water-block', default='minecraft:water', help='Water block ID')
    ap.add_argument('--water-ranges', default='', help='Optional comma-separated Z ranges for water pools (e.g. 33-49,62-71,74-78)')
    args = ap.parse_args()

    root = read_nbt(args.src)[1]
    pal = root['palette'][2]
    names = [p[1].get('Name', p[1].get('id', ('s', '')))[1] for p in pal]
    key = 'Name' if 'Name' in pal[0][1] else 'id'

    def idx(n):
        if n not in names:
            names.append(n)
            pal.append(('c', {key: ('s', n)}))
        return names.index(n)

    blocks = {}
    for e in root['blocks'][2]:
        d = e[1]
        p = tuple(v[1] for v in d['pos'][2])
        blocks[p] = d['state'][1]

    sx, sy, sz = (v[1] for v in root['size'][2])
    STONE = idx(args.wall)
    WINDOW = idx(args.window_block)
    CURB = idx(args.curb_block)
    FLOOR = idx(args.floor_block)
    WATER = idx(args.water_block)

    # Snapshot original interior water & ring positions BEFORE modifying blocks
    z0 = max(0, args.z0)
    z1 = min(sz - 1, args.z1)
    ch_z1 = min(sz - 1, args.channel_z1 if args.channel_z1 is not None else z1 + 5)
    ring_zs = detect_ring_zs(blocks, names, args.ax, args.ay, z0, ch_z1, args.r_in, args.r_out, sx, sy)

    cx = int(math.floor(args.ax))
    orig_water_zs = set()
    for z in range(z0, ch_z1 + 1):
        for x in range(cx - args.floor_half, cx + args.floor_half + 1):
            st = blocks.get((x, args.floor_y, z))
            if st is not None and names[st] == args.water_block:
                orig_water_zs.add(z)
                break

    changed = 0

    # 1. Global coursing -> smooth (sky_material_table §0: no plank-like coursing on walls)
    if not args.keep_coursing:
        coursing_ids = {i for i, n in enumerate(names) if n == 'mcslime:labyrinth_sky_coursing'}
        for p, st in list(blocks.items()):
            if st in coursing_ids and st != STONE:
                blocks[p] = STONE
                changed += 1

    # 2. Compute window centers avoiding structural rings
    if args.window_centers.strip():
        win_centers = [int(v.strip()) for v in args.window_centers.split(',') if v.strip()]
    else:
        win_centers = auto_window_centers(z0, z1, ring_zs, args.window_radius, args.step)

    keep = {i for i, n in enumerate(names) if ('copper' in n and n != args.window_block) or 'steel' in n}
    glass = {i for i, n in enumerate(names) if 'glass' in n}
    paving = {i for i, n in enumerate(names) if n == args.floor_block}

    yc = int(math.floor(args.ay))
    r_win_sq = args.window_radius ** 2
    punch = not args.no_punch_windows

    # 3. Round stone shell + large symmetric round windows
    for z in range(z0, z1 + 1):
        zc = min(win_centers, key=lambda c: abs(z - c)) if win_centers else -9999
        for x in range(sx):
            for y in range(sy):
                r = math.hypot(x + 0.5 - args.ax, y + 0.5 - args.ay)
                p = (x, y, z)
                cur = blocks.get(p)
                in_win = ((z - zc) ** 2 + (y - yc) ** 2 <= r_win_sq)
                side_band = abs(x + 0.5 - args.ax) > args.r_in * 0.65

                if r <= args.r_in:
                    if cur in glass:
                        del blocks[p]
                        changed += 1
                    elif punch and in_win and side_band and r > args.r_in - 1.5:
                        # Recess inner stone collar skin so the round window is unobstructed inside
                        if cur is not None and cur not in keep:
                            del blocks[p]
                            changed += 1
                    elif not args.no_clean_bevel and cur in paving and y >= args.floor_y + 3:
                        # Clean stray paving bevels on upper interior collar walls
                        blocks[p] = STONE
                        changed += 1
                    continue

                if r > args.r_out:
                    if cur in glass:
                        del blocks[p]
                        changed += 1
                    elif punch and in_win and side_band and r <= args.r_out + 1.5:
                        # Clear outer stone collar skin so daylight shines cleanly through the grate
                        if cur is not None and cur not in keep:
                            del blocks[p]
                            changed += 1
                    continue

                if cur in keep:
                    continue

                new = WINDOW if (side_band and in_win) else STONE
                if cur != new:
                    blocks[p] = new
                    changed += 1

    # 4. Narrow central water channel + symmetric side walkways along z0..ch_z1
    if args.channel_width > 0:
        half_w = args.channel_width // 2
        if args.channel_width % 2 == 1:
            water_xs = set(range(cx - half_w, cx + half_w + 1))
        else:
            water_xs = set(range(cx - half_w, cx + half_w))
        curb_xs = {min(water_xs) - 1, max(water_xs) + 1}
        floor_xs = set(range(cx - args.floor_half, cx + args.floor_half + 1))
        walk_xs = floor_xs - water_xs - curb_xs

        if args.water_ranges.strip():
            w_ranges = parse_ranges(args.water_ranges)
            water_zs = {z for a, b in w_ranges for z in range(a, b + 1)}
        else:
            # Keep water in original water bays, excluding full structural rings and the south entry collar (z >= z1+3)
            # Also bridge short 1-5 block patchy paving interruptions inside a continuous water bay (e.g. z=37..41)
            water_zs = set()
            for z in range(z0, ch_z1 + 1):
                if z in ring_zs or z >= z1 + 3:
                    continue
                if z in orig_water_zs:
                    water_zs.add(z)
                else:
                    # Bridge patchy floor lumps only if water exists both just north and just south inside the same non-ring span
                    has_n = any(zz in orig_water_zs for zz in range(max(z0, z - 5), z) if zz not in ring_zs)
                    has_s = any(zz in orig_water_zs for zz in range(z + 1, min(ch_z1 + 1, z + 6)) if zz not in ring_zs)
                    # Do not bridge across the thick dry stone collar (z=52..59 where raw had no water for 8 blocks)
                    if has_n and has_s:
                        # Ensure no ring separates z from the nearby water
                        n_ok = any(zz in orig_water_zs and not any(rr in ring_zs for rr in range(zz, z + 1))
                                   for zz in range(max(z0, z - 5), z))
                        s_ok = any(zz in orig_water_zs and not any(rr in ring_zs for rr in range(z, zz + 1))
                                   for zz in range(z + 1, min(ch_z1 + 1, z + 6)))
                        if n_ok and s_ok:
                            water_zs.add(z)

        fy = args.floor_y
        for z in range(z0, ch_z1 + 1):
            is_ring = z in ring_zs
            has_water = (z in water_zs) and not is_ring
            for x in sorted(floor_xs):
                p_top = (x, fy, z)
                p_sub = (x, fy - 1, z)
                if p_sub not in blocks:
                    blocks[p_sub] = STONE
                    changed += 1

                if is_ring:
                    # Keep dry flush threshold across structural steel/copper rings
                    cur = blocks.get(p_top)
                    if cur is None or cur == WATER:
                        blocks[p_top] = CURB
                        changed += 1
                    continue

                if x in water_xs:
                    new = WATER if has_water else FLOOR
                elif x in curb_xs:
                    new = CURB
                else:
                    new = FLOOR

                if blocks.get(p_top) != new:
                    blocks[p_top] = new
                    changed += 1

    root['blocks'] = ('l', 10, [
        ('c', {
            'pos': ('l', 3, [('i', p[0]), ('i', p[1]), ('i', p[2])]),
            'state': ('i', st),
        })
        for p, st in sorted(blocks.items())
    ])
    write_nbt(('c', root), args.dst)
    print(f'{changed} blocks changed; palette {len(names)}; ring_zs={sorted(ring_zs)}; win_centers={win_centers}')


if __name__ == '__main__':
    main()
