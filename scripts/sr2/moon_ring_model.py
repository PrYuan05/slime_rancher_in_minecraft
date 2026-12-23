"""Tower B's moon ring (SR2 cellHub_Tower_B / Main Nav / labyWater_platformMoon_01 on labyrinthPlatform01 and
labyTrim_ring03_a): the open stone ring on a round stone and bronze base in the middle of the tower's top room.
User (2026-12-21): 「塔B那個圓弧額外做模型」 - a model of its own, not voxels.

Five block models, one block each, drawn together: part 0 the base (on the floor), parts 1-4 the ring's lower left,
lower right, upper left, upper right quarters. Every element stays inside -16..32 of its own block; the ring is
22.5 degree bars (round parts are rotated elements), neighbours at two depths so no two faces share a plane.

Measured from SR2's mesh, in the ring's own plane (x along the ring, y up, metres): centre 3.27 above the base's foot,
band 1.75..2.15, 0.53 thick; the opening between two round knobs at 19 and 63 degrees; square tabs at 0 and 180
degrees out to 2.45; base a bronze ring r 1.2, 0.74 high, under a stone drum r 1.07 up to 1.02; a stone stem
0.75 x 0.96 x 0.59 up to the ring.

Run: python scripts/sr2/moon_ring_model.py  (writes the models and the blockstate, checks bounds and shared planes)
"""
import json
import math
import os
import sys

import numpy as np

ROOT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime')
NAME = 'labyrinth_moon_ring'
TEX = {'stone': 'mcslime:block/labyrinth_sky_smooth', 'bronze': 'mcslime:block/labyrinth_bronze'}
PX = 16.0
# each part's block, in blocks from the base block, model frame (facing north: the ring across x, seen from +z)
ANCHORS = {0: (0, 0, 0), 1: (-1, 2, 0), 2: (1, 2, 0), 3: (-1, 4, 0), 4: (1, 4, 0)}

CX, CY, CZ = 8.0, 3.27 * PX, 4.3          # the ring's centre, base block frame, px
R_IN, R_OUT = 1.75 * PX, 2.15 * PX
DEPTH = (8.4, 8.0)                        # neighbouring bars alternate, so their front faces are 0.2 px apart
BASE_X, BASE_Z = 9.9, 6.2                 # the base's centre (SR2's sits 0.12 m off the ring's)

elements = []   # (texture, from, to, rotation or None), base block frame


def box(tex, centre, size, axis=None, angle=0.0):
    c, s = np.array(centre, float), np.array(size, float)
    rot = None if not angle else {'origin': [round(v, 3) for v in c], 'axis': axis, 'angle': angle}
    elements.append((tex, c - s / 2, c + s / 2, rot))


def bar(theta, depth):
    """One 22.5 degree piece of the band, its middle at theta (degrees, counter-clockwise from +x seen from +z)."""
    rm, w = (R_IN + R_OUT) / 2, R_OUT - R_IN
    length = 2 * R_OUT * math.tan(math.radians(11.25)) + 0.2
    phi = (theta - 90) % 180
    if phi > 90:
        phi -= 180
    sx, sy = length, w                       # unrotated: lying across, as the piece at the top
    if abs(phi) > 45:                        # 67.5: the piece at -22.5 with its sides swapped
        phi -= math.copysign(90, phi)
        sx, sy = sy, sx
    t = math.radians(theta)
    box('stone', (CX + rm * math.cos(t), CY + rm * math.sin(t), CZ), (sx, sy, depth), 'z', phi)


def knob(theta, r):
    """A round knob at the band's end: a cross of two boxes and a 45 degree one, each its own depth."""
    t = math.radians(theta)
    c = (CX + r * math.cos(t), CY + r * math.sin(t), CZ)
    box('stone', c, (9.6, 6.4, 9.0))
    box('stone', c, (6.4, 9.6, 9.4))
    box('stone', c, (7.0, 7.0, 9.8), 'z', 45)


def drum(tex, apothem, y0, y1, step):
    """A 16-sided drum around y: eight strips through its middle, each as long as the drum is across and as wide as one
    side, turned in 22.5 degree steps (the 67.5 ones are the -22.5 ones with the sides swapped); together they are the
    16-gon exactly (four squares would be a star). Tops and feet a step apart, so no two share a plane."""
    long_, wide = 2 * apothem, 2 * apothem * math.tan(math.radians(11.25))
    for i, a in enumerate((0, 22.5, 45, 67.5, 90, 112.5, 135, 157.5)):
        sx, sz, turn = long_, wide, a
        if turn > 45:
            turn -= 90
            sx, sz = sz, sx
        if turn > 45:
            turn -= 90
            sx, sz = sz, sx
        lo, hi = y0 + i * step, y1 - i * step
        box(tex, (BASE_X, (lo + hi) / 2, BASE_Z), (sx, hi - lo, sz), 'y' if turn else None, turn)


def build():
    for k in range(14):                      # 67.5 .. 360: the band from the upper knob round to the right one
        bar(67.5 + 22.5 * k, DEPTH[k % 2])
    knob(63, 1.9 * PX)
    knob(19, 1.97 * PX)
    for theta in (0, 180):                   # the tabs, out past the band
        t = math.radians(theta)
        r = (2.0 * PX + 2.45 * PX) / 2
        box('stone', (CX + r * math.cos(t), CY, CZ), (0.45 * PX, 0.34 * PX, 9.2))
    drum('bronze', 1.2 * PX * math.cos(math.radians(11.25)), 0.0, 0.74 * PX, 0.06)
    drum('stone', 1.07 * PX * math.cos(math.radians(11.25)), 0.29 * PX, 1.02 * PX, 0.06)
    box('stone', (CX, (0.64 + 1.30) / 2 * PX + 0.0, CZ), (0.75 * PX, (1.30 - 0.64) * PX, 0.59 * PX))


def assign():
    """Each element to the first part whose block holds it whole (-16..32 there)."""
    parts = {p: [] for p in ANCHORS}
    for tex, lo, hi, rot in elements:
        c = (lo + hi) / 2
        order = sorted(ANCHORS, key=lambda p: np.linalg.norm(c - (np.array(ANCHORS[p]) * PX + 8)))
        for p in order:
            off = np.array(ANCHORS[p], float) * PX
            if (lo - off >= -16).all() and (hi - off <= 32).all():
                parts[p].append((tex, lo - off, hi - off, rot, off))
                break
        else:
            sys.exit(f'element {lo} {hi} fits no part')
    return parts


def face_quads(lo, hi, rot):
    """The six faces as (normal, 4 corners), rotated as the game does (right hand about +axis)."""
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    P = np.array([[x, y, z] for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)], float)
    faces = [((-1, 0, 0), [0, 1, 3, 2]), ((1, 0, 0), [4, 5, 7, 6]), ((0, -1, 0), [0, 1, 5, 4]),
             ((0, 1, 0), [2, 3, 7, 6]), ((0, 0, -1), [0, 2, 6, 4]), ((0, 0, 1), [1, 3, 7, 5])]
    R = np.eye(3)
    o = np.zeros(3)
    if rot:
        a = math.radians(rot['angle'])
        c, s = math.cos(a), math.sin(a)
        R = {'x': np.array([[1, 0, 0], [0, c, -s], [0, s, c]]), 'y': np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]]),
             'z': np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])}[rot['axis']]
        o = np.array(rot['origin'], float)
    Q = (P - o) @ R.T + o
    return [(R @ np.array(n, float), Q[idx]) for n, idx in faces]


def shared_planes(parts):
    """Faces of two elements in one plane, facing one way, overlapping (the flicker CoplanarFacesTest forbids)."""
    faces = []
    for p, els in parts.items():
        for i, (tex, lo, hi, rot, off) in enumerate(els):
            r2 = dict(rot, origin=list(np.array(rot['origin']) - off)) if rot else None
            for n, q in face_quads(lo, hi, r2):
                faces.append(((p, i), n, q + off))
    bad = []
    for a in range(len(faces)):
        ka, na, qa = faces[a]
        for b in range(a + 1, len(faces)):
            kb, nb, qb = faces[b]
            if ka == kb or na @ nb < 0.9999 or abs(na @ qa[0] - nb @ qb[0]) > 0.01:
                continue
            u = qa[1] - qa[0]
            u /= np.linalg.norm(u)
            v = np.cross(na, u)

            def poly(q):
                return np.c_[(q - qa[0]) @ u, (q - qa[0]) @ v]

            A, B = poly(qa), poly(qb)
            if inside_any(A, B) or inside_any(B, A):
                bad.append((ka, kb, np.round(na, 2).tolist()))
    return bad


def inside_any(A, B):
    """Any point of quad A's inside (not on the edge of) convex quad B."""
    s = np.linspace(0.02, 0.98, 7)
    pts = [A[0] + (A[1] - A[0]) * i + (A[3] - A[0]) * j for i in s for j in s]
    for p in pts:
        sgn = [(B[(k + 1) % 4][0] - B[k][0]) * (p[1] - B[k][1]) - (B[(k + 1) % 4][1] - B[k][1]) * (p[0] - B[k][0])
               for k in range(4)]
        if all(x > 1e-3 for x in sgn) or all(x < -1e-3 for x in sgn):
            return True
    return False


def write(parts):
    for p, els in parts.items():
        out = []
        for tex, lo, hi, rot, off in els:
            e = {'from': [round(v, 3) for v in lo], 'to': [round(v, 3) for v in hi]}
            if rot:
                e['rotation'] = dict(rot, origin=[round(v, 3) for v in np.array(rot['origin']) - off])
            e['faces'] = {f: {'texture': '#' + tex} for f in ('north', 'east', 'south', 'west', 'up', 'down')}
            out.append(e)
        model = {'textures': {'particle': TEX['stone'], **{k: v for k, v in TEX.items()}}, 'elements': out}
        with open(os.path.join(ROOT, 'models', 'block', f'{NAME}_{p}.json'), 'w', encoding='utf-8', newline='\r\n') as f:
            json.dump(model, f, indent=2)
            f.write('\n')
    turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    variants = {}
    for facing, y in turn.items():
        for p in parts:
            v = {'model': f'mcslime:block/{NAME}_{p}'}
            if y:
                v['y'] = y
            variants[f'facing={facing},part={p}'] = v
    with open(os.path.join(ROOT, 'blockstates', f'{NAME}.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump({'variants': variants}, f, indent=2)
        f.write('\n')


if __name__ == '__main__':
    build()
    parts = assign()
    bad = shared_planes(parts)
    print('elements per part', {p: len(e) for p, e in parts.items()}, 'shared planes', len(bad))
    for b in bad[:20]:
        print(' ', b)
    if bad:
        sys.exit(1)
    write(parts)
