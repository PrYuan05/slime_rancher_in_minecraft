"""Fruit that hangs from the fruit-tree leaves must be joined to them (user 2026-12-18 via the coordinator:
「那個薄荷果實沒有連到樹葉」). Each <species>_leaves_stage*_*.json carries its fruit as elements next to the leaf cube:
one hanging under the block, one hanging off a side. Two faults:
  * under the block: the stem (a 1x1 bar) ends 1 px into the cube, where the leaves hide it; the leaf texture is holed,
    so the fruit seems to float. The stem now runs 4 px up into the cube (seen through the holes), and a fruit whose top
    lay flat on the cube's underside (sharing its plane) is lifted 0.5 px into it.
  * off a side: stem and calyx floated above the fruit, outside the cube, joined to nothing. They are set down onto the
    fruit (the stem sunk 0.5 px into it) and a 1x1 twig runs from the stem 2 px into the leaf cube.
Stems and twigs sample one texel of the stem colour (their uv is a single texel), so lengthening them stretches nothing.
Idempotent: a model already fixed (it has a twig, or its stems reach y 4) is left alone. Run once after paint_foods.py."""
import glob, json, os

R = os.path.join(os.path.dirname(__file__), '..', '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime', 'models', 'block')
E = 1e-3


def box(e):
    return e['from'], e['to']


def is_cube(e):
    return e['from'] == [0, 0, 0] and e['to'] == [16, 16, 16]


def is_stem(e):
    f, t = box(e)
    return t[0] - f[0] <= 1 + E and t[2] - f[2] <= 1 + E and t[1] - f[1] <= 2.1


def touches(a, b, pad=0.7):
    (af, at), (bf, bt) = box(a), box(b)
    return all(af[i] <= bt[i] + pad and bf[i] <= at[i] + pad for i in range(3))


def clusters(els):
    left, out = list(els), []
    while left:
        c = [left.pop()]
        grew = True
        while grew:
            grew = False
            for e in list(left):
                if any(touches(e, x) for x in c):
                    c.append(e); left.remove(e); grew = True
        out.append(c)
    return out


def one_texel(e):
    return next(iter(e['faces'].values()))


def single_texel(e, tex=32):
    """Every face samples at most one texel (uv units are 16 / tex wide), so the element can be lengthened freely."""
    k = 16 / tex
    return all(abs(f['uv'][2] - f['uv'][0]) <= k + E and abs(f['uv'][3] - f['uv'][1]) <= k + E for f in e['faces'].values())


def overlap_xz(a, b, pad=0.0):
    return (a['from'][0] < b['to'][0] + pad - E and b['from'][0] < a['to'][0] + pad - E
            and a['from'][2] < b['to'][2] + pad - E and b['from'][2] < a['to'][2] + pad - E)


def vol(e):
    return (e['to'][0] - e['from'][0]) * (e['to'][1] - e['from'][1]) * (e['to'][2] - e['from'][2])


def depth(c):
    """How far the cluster reaches into the leaf cube (px; 0 = only touching a face)."""
    return max(min(min(e['to'][i], 16) - max(e['from'][i], 0) for i in range(3)) for e in c)


def shares_plane(a, others):
    """a face of a lies in the plane of an overlapping face of an unrotated other element (z-fighting)."""
    for b in others:
        if b is a or 'rotation' in b:
            continue
        for ax in range(3):
            o = [i for i in range(3) if i != ax]
            for va in (a['from'][ax], a['to'][ax]):
                for vb in (b['from'][ax], b['to'][ax]):
                    if abs(va - vb) < 0.01 and all(min(a['to'][i], b['to'][i]) - max(a['from'][i], b['from'][i]) > 0.01 for i in o):
                        return True
    return False


TEX = 32   # fruit3d texture size (set per model in fix)


def bar(frm, to, like, name):
    f = dict(one_texel(like))   # one texel of the stem's colour, so the bar's length stretches nothing
    k = 16 / TEX
    u, v = min(f['uv'][0], f['uv'][2]), min(f['uv'][1], f['uv'][3])
    f['uv'] = [u, v, u + k, v + k]
    return {'name': name, 'from': [round(v, 4) for v in frm], 'to': [round(v, 4) for v in to],
            'faces': {d: dict(f) for d in ('north', 'east', 'south', 'west', 'up', 'down')}}


def fix(m):
    global TEX
    TEX = 64 if 'pomegranite' in m['textures'].get('fruit3d', '') else 32
    els = m['elements']
    if any(e.get('name') in ('twig', 'neck') for e in els) or not any(is_cube(e) for e in els):
        return False
    changed = False
    for c in clusters([e for e in els if not is_cube(e)]):
        if all(min(e['to'][i] - e['from'][i] for i in range(3)) < 0.1 for e in c):
            continue   # blossoms: flat decals, no fruit
        lo = [min(e['from'][i] for e in c) for i in range(3)]
        hi = [max(e['to'][i] for e in c) for i in range(3)]
        inside_xz = lo[0] >= -E and hi[0] <= 16 + E and lo[2] >= -E and hi[2] <= 16 + E
        main = max(c, key=vol)
        stems = [e for e in c if is_stem(e) and single_texel(e)]
        small = [e for e in c if is_stem(e)]
        like = min(stems or small or [main], key=vol)
        if inside_xz and lo[1] < 0:
            # hanging under the block: a stem runs from the fruit 4 px up into the cube (seen through the leaf holes)
            if abs(main['to'][1]) < E and 'rotation' not in main:
                for e in c:   # the fruit's top lay flat on the cube's underside: lift the hanging part 0.5 px in
                    e['from'][1] += 0.5; e['to'][1] += 0.5
                    if 'rotation' in e: e['rotation']['origin'][1] += 0.5
                changed = True
            necks = [e for e in stems if e['from'][1] <= 0.5 + E and e['to'][1] >= 0.9]
            if necks:
                stem = max(necks, key=lambda e: e['to'][1])
                stem['from'][1] = min(stem['from'][1], main['to'][1] - 1.0)
                if stem['to'][1] < 4:
                    stem['to'][1] = 4.0
                    changed = True
            elif depth(c) < 1:
                cx = round((main['from'][0] + main['to'][0]) / 2 - 0.25, 2)
                cz = round((main['from'][2] + main['to'][2]) / 2 - 0.25, 2)
                t = bar([cx, main['to'][1] - 1.25, cz], [cx + 1, 4.0, cz + 1], like, 'neck')
                while shares_plane(t, els):
                    t['from'][0] += 0.25; t['to'][0] += 0.25
                els.append(t)
                changed = True
        elif not inside_xz:
            # hanging off a side: a stalk floating over the fruit is set down onto it (with its calyx), and a fruit
            # that only touches the leaves gets a twig from its stalk 2 px into the cube
            over = [e for e in stems if overlap_xz(e, main, 0.5)]
            stalk = max(over, key=lambda e: e['to'][1]) if over else None
            if stalk is not None and stalk['from'][1] - main['to'][1] >= 0.2:
                dy = (main['to'][1] - 0.5) - stalk['from'][1]
                for e in c:
                    if e['from'][1] >= stalk['from'][1] - E:
                        e['from'][1] += dy; e['to'][1] += dy
                        if 'rotation' in e: e['rotation']['origin'][1] += dy
                stalk['to'][1] = max(stalk['to'][1], main['to'][1] + 1.0)
                changed = True
            if depth(c) < 1 or changed and stalk is not None and stalk in c and any(
                    k['from'][1] >= main['to'][1] - 0.5 - E for k in [stalk]):
                if stalk is not None:
                    sx, sz, y0 = stalk['from'][0] + 0.25, stalk['from'][2] + 0.25, stalk['to'][1] - 1.25
                else:
                    sx = (main['from'][0] + main['to'][0]) / 2 - 0.25
                    sz = (main['from'][2] + main['to'][2]) / 2 - 0.25
                    y0 = main['to'][1] - 1.25
                if lo[0] < -E:       frm, to = [sx, y0, sz], [2.0, y0 + 1, sz + 1]
                elif hi[0] > 16 + E: frm, to = [14.0, y0, sz], [sx + 1, y0 + 1, sz + 1]
                elif lo[2] < -E:     frm, to = [sx, y0, sz], [sx + 1, y0 + 1, 2.0]
                else:                frm, to = [sx, y0, 14.0], [sx + 1, y0 + 1, sz + 1]
                t = bar(frm, to, like, 'twig')
                while shares_plane(t, els):   # step off any plane it would share (no flicker)
                    t['from'][1] += 0.25; t['to'][1] += 0.25
                els.append(t)
                changed = True
    for e in els:
        for k in ('from', 'to'): e[k] = [round(v, 4) for v in e[k]]
        if 'rotation' in e: e['rotation']['origin'] = [round(v, 4) for v in e['rotation']['origin']]
    return changed


def main():
    n = 0
    for p in sorted(glob.glob(os.path.join(R, '*_leaves_stage[23]_*.json'))):
        m = json.load(open(p, encoding='utf-8'))
        if fix(m):
            with open(p, 'w', encoding='utf-8', newline='') as fh:
                fh.write((json.dumps(m, indent=2) + '\n').replace('\n', '\r\n'))
            n += 1
            print('fixed', os.path.basename(p))
    print(n, 'models')


if __name__ == '__main__':
    main()
