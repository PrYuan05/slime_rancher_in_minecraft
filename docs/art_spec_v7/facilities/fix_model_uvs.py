"""Gives facility block models Blockbench-style UVs: 16 texels per block on every face, nothing stretched.

For each element face:
  * an explicit UV that already matches the face size 1:1 (screens, decals, crops) is kept;
  * a deliberate single-texel colour sample (UV area <= 1 texel) is kept;
  * anything else (no UV, or a squeezed / stretched UV) gets the vanilla world-aligned auto UV.
Elements that cross a 16-unit boundary are cut there first (the pieces keep the element's rotation and origin), so
every auto UV stays inside one 0..16 tile instead of running off the texture into neighbouring atlas sprites.
Run from the repo root: python3 docs/art_spec_v7/facilities/fix_model_uvs.py <model names...>
"""
import json, math, sys, copy

ROOT = 'src/main/resources/assets/mcslime/models/block/'
AX = {'x': 0, 'y': 1, 'z': 2}
# which axes span each face (u axis, v axis)
SPAN = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}
CUT_FACES = {0: ('west', 'east'), 1: ('down', 'up'), 2: ('north', 'south')}   # (low side, high side) per axis


def face_dims(f, t, face):
    a, b = SPAN[face]
    return abs(t[a] - f[a]), abs(t[b] - f[b])


def auto_uv(f, t, face):
    fx, fy, fz = f; tx, ty, tz = t
    return {'north': [16 - tx, 16 - ty, 16 - fx, 16 - fy], 'south': [fx, 16 - ty, tx, 16 - fy],
            'west': [fz, 16 - ty, tz, 16 - fy], 'east': [16 - tz, 16 - ty, 16 - fz, 16 - fy],
            'up': [fx, fz, tx, tz], 'down': [fx, 16 - tz, tx, 16 - fz]}[face]


def wrap(uv):
    """Shift u and v by whole tiles so the span sits inside 0..16 (the element was cut to fit one tile)."""
    out = list(uv)
    for i in (0, 1):
        lo = min(out[i], out[i + 2])
        k = math.floor(lo / 16 + 1e-6) * 16
        out[i] -= k; out[i + 2] -= k
    return [round(v, 4) for v in out]


def ok_explicit(fc, w, h):
    uv = fc['uv']; uw, uh = abs(uv[2] - uv[0]), abs(uv[3] - uv[1])
    if fc.get('rotation', 0) in (90, 270): uw, uh = uh, uw
    if uw * uh <= 1.01: return True                      # single-texel colour sample
    return abs(uw - w) < 0.6 and abs(uh - h) < 0.6 and max(uv) <= 16.001 and min(uv) >= -0.001


def needs_cut(el):
    for a in range(3):
        lo, hi = el['from'][a], el['to'][a]
        if math.floor(lo / 16 + 1e-6) != math.floor(hi / 16 - 1e-6): return a
    return None


def cut(el, a):
    lo, hi = el['from'][a], el['to'][a]
    edge = (math.floor(lo / 16 + 1e-6) + 1) * 16
    p1, p2 = copy.deepcopy(el), copy.deepcopy(el)
    p1['to'][a] = edge; p2['from'][a] = edge
    lowf, highf = CUT_FACES[a]
    p1['faces'].pop(highf, None); p2['faces'].pop(lowf, None)
    return [p1, p2]


def fix(name):
    p = ROOT + name + '.json'
    m = json.load(open(p))
    els = m.get('elements', [])
    out, changed, cuts = [], 0, 0
    queue = list(els)
    while queue:
        el = queue.pop(0)
        movable = [fn for fn, fc in el['faces'].items() if 'uv' not in fc or not ok_explicit(fc, *face_dims(el['from'], el['to'], fn))]
        a = needs_cut(el)
        if a is not None and movable:
            queue[0:0] = cut(el, a); cuts += 1; continue
        for fn in movable:
            el['faces'][fn]['uv'] = wrap(auto_uv(el['from'], el['to'], fn))
            el['faces'][fn].pop('rotation', None)
            changed += 1
        out.append(el)
    m['elements'] = out
    json.dump(m, open(p, 'w'), indent=2)
    print(f'{name}: {changed} faces remapped, {cuts} cuts, {len(els)} -> {len(out)} elements')


if __name__ == '__main__':
    for n in sys.argv[1:]: fix(n)
