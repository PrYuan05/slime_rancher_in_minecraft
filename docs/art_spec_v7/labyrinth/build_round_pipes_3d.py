"""Grey Labyrinth true 3D round pipes: mcslime:labyrinth_pipe_thin (1-block 16-gon) and
mcslime:labyrinth_pipe_large (4x4 hollow 16-gon shell, 12 outer blocks).

Conventions (matching build_moon_ring.py and CoplanarFacesTest.java):
  - Canonical model space: pipe axis runs along Z (x, y are cross-section axes).
    Blockstate rotations:
      axis=z -> no rotation          (dx, dy, dz) = (du, dv, 0)
      axis=x -> y = 90               (dx, dy, dz) = (0, dv, du)
      axis=y -> x = 270              (dx, dy, dz) = (du, 0, dv)
  - 16-gon segments are bars turned 0 / 22.5 / 45 / -22.5 degrees (valid MC block model rotations).
  - Adjacent faces never share a plane with an overlapping face (stagger >= 0.05 px > 0.01 px PLANE_EPS).
  - Shared 64x64 texture (1 UV unit = 4 texels = 4 model px -> exact 1:1 texel density, 16 texel/block).
    UVs snapped to 0.25 (1 texel) so inspect_model_uv.py reports 0 problems.

labyrinth_pipe_large part layout (4x4 cross-section in (du, dv)):
    dv=3:  [ 9] [ 8] [ 7] [ 6]
    dv=2:  [10]  .    .   [ 5]
    dv=1:  [11]  .    .   [ 4]
    dv=0:  [ 0] [ 1] [ 2] [ 3]
           du=0 du=1 du=2 du=3

Usage:
    python -I docs/art_spec_v7/labyrinth/build_round_pipes_3d.py
    python -I docs/art_spec_v7/labyrinth/build_round_pipes_3d.py --check
"""
import json
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mcslime')

TEX_NAME = 'labyrinth_round_pipe'
TEX_REF = 'mcslime:block/' + TEX_NAME

# 12 outer blocks of the 4x4 ring (du, dv), matching LabyrinthPipeLargeBlock.OFFSETS
LARGE_PARTS = [
    (0, 0), (1, 0), (2, 0), (3, 0),
    (3, 1), (3, 2),
    (3, 3), (2, 3), (1, 3), (0, 3),
    (0, 2), (0, 1),
]

# Thin pipe radii (model px, 16 px = 1 block)
THIN_R_BARREL = 7.0       # diameter 14 px (within 12..14 px)
THIN_R_RING = 8.0         # diameter 16 px (+1.0 px proud)

# Large 4x4 pipe radii (model px, slice center at (32, 32))
LARGE_CX, LARGE_CY = 32.0, 32.0
LARGE_R_OUT = 31.0        # outer diameter 62 px (~3.875 blocks)
LARGE_R_IN = 26.0         # inner diameter 52 px (~3.25 blocks), 5 px wall
LARGE_R_RING_OUT = 32.5   # flange outer diameter 65 px (+1.5 px proud)
LARGE_R_RING_IN = 29.5    # 3 px thick flange, overlaps barrel by 1.5 px

FACE_AXES = {
    'north': (0, 1, 2, 0),
    'south': (0, 1, 2, 1),
    'west': (2, 1, 0, 0),
    'east': (2, 1, 0, 1),
    'up': (0, 2, 1, 1),
    'down': (0, 2, 1, 0),
}


def r4(v):
    return round(v, 4)


def snap_uv(v):
    """Snap to 0.25 UV units (exact 1 texel on a 64x64 texture)."""
    return round(v * 4.0) / 4.0


class Box:
    def __init__(self, frm, to, mat, axis=None, angle=0.0, origin=None, skip=()):
        self.frm = [float(v) for v in frm]
        self.to = [float(v) for v in to]
        self.mat = mat
        self.axis = axis
        self.angle = float(angle)
        self.origin = [float(v) for v in (origin if origin is not None else [(a + b) / 2 for a, b in zip(frm, to)])]
        self.skip = set(skip)


def uv_for_face(box, face, seed):
    """Whole-texel UV on 64x64 texture (1 UV unit = 4 px), snapped to integer texels.
    Steel uses y=0..47 (v=0..12); bronze uses y=48..63 (v=12..16)."""
    u_ax, v_ax, _, _ = FACE_AXES[face]
    w_px = abs(box.to[u_ax] - box.frm[u_ax])
    h_px = abs(box.to[v_ax] - box.frm[v_ax])
    tw = max(1, round(w_px))
    th = max(1, round(h_px))
    rng = random.Random(seed)
    if box.mat == 'steel':
        max_w, v_min, v_max = 64, 0, 48
    else:
        max_w, v_min, v_max = 64, 48, 64
    max_h = v_max - v_min
    tw = min(tw, max_w)
    th = min(th, max_h)
    tx0 = rng.randint(0, max_w - tw) if tw < max_w else 0
    ty0 = rng.randint(v_min, v_max - th) if th < max_h else v_min
    return [tx0 / 4.0, ty0 / 4.0, (tx0 + tw) / 4.0, (ty0 + th) / 4.0]


def box_to_element(box, ox, oy, oz, seed):
    e = {
        'from': [r4(box.frm[0] - ox), r4(box.frm[1] - oy), r4(box.frm[2] - oz)],
        'to': [r4(box.to[0] - ox), r4(box.to[1] - oy), r4(box.to[2] - oz)],
    }
    if box.axis is not None and abs(box.angle) > 1e-6:
        e['rotation'] = {
            'angle': box.angle,
            'axis': box.axis,
            'origin': [r4(box.origin[0] - ox), r4(box.origin[1] - oy), r4(box.origin[2] - oz)],
        }
    e['faces'] = {
        f: {'uv': uv_for_face(box, f, seed * 13 + i), 'texture': '#pipe'}
        for i, f in enumerate(('north', 'east', 'south', 'west', 'up', 'down'))
        if f not in box.skip
    }
    return e


def thin_cylinder_bars(r, z0, z1, mat, stagger=0.05):
    """8 crossed bars rotated around Z at 22.5 deg steps; their union is a solid 16-gon cylinder."""
    w = r * math.tan(math.radians(11.25))
    out = []
    configs = [
        (True, 0.0), (True, 22.5), (True, 45.0), (False, -22.5),
        (False, 0.0), (False, 22.5), (False, 45.0), (True, -22.5),
    ]
    for i, (long_x, a) in enumerate(configs):
        hx, hy = (r, w) if long_x else (w, r)
        # Stagger end-cap planes slightly so no two bars share a north/south plane
        dz = stagger * i
        out.append(Box(
            [8.0 - hx, 8.0 - hy, z0 + dz],
            [8.0 + hx, 8.0 + hy, z1 - dz],
            mat,
            axis='z' if a else None,
            angle=a,
            origin=[8.0, 8.0, (z0 + z1) / 2.0],
        ))
    return out


def build_thin_boxes(ring=False):
    boxes = thin_cylinder_bars(THIN_R_BARREL, 0.0, 16.0, 'steel', stagger=0.05)
    if ring:
        boxes += thin_cylinder_bars(THIN_R_RING, 5.5, 10.5, 'bronze', stagger=0.05)
    return boxes


def large_ring_segments(r_in, r_out, z0, z1, stagger, mat, seg_l_override=None):
    """16 tangential arc segments around (LARGE_CX, LARGE_CY) along Z.
    Alternating Z offsets prevent adjacent segments from sharing north/south planes."""
    rm = (r_in + r_out) / 2.0
    thick = r_out - r_in
    seg_l = float(seg_l_override) if seg_l_override is not None else float(math.ceil(2.0 * r_out * math.tan(math.radians(11.25))))
    out = []
    for k in range(16):
        th = 22.5 * k  # degrees from top (+Y) clockwise toward +X
        cx = LARGE_CX + rm * math.sin(math.radians(th))
        cy = LARGE_CY + rm * math.cos(math.radians(th))
        dz = 0.0 if (k % 2 == 0) else stagger
        za, zb = z0 + dz, z1 - dz
        # Keep model rotation strictly within [-45, +45]
        a = ((-th + 90.0) % 180.0) - 90.0
        if abs(a) <= 45.0:
            frm = [cx - seg_l / 2.0, cy - thick / 2.0, za]
            to = [cx + seg_l / 2.0, cy + thick / 2.0, zb]
            ang = a
        else:
            frm = [cx - thick / 2.0, cy - seg_l / 2.0, za]
            to = [cx + thick / 2.0, cy + seg_l / 2.0, zb]
            ang = a - 90.0 if a > 0.0 else a + 90.0
        out.append((cx, cy, Box(frm, to, mat, axis='z' if abs(ang) > 1e-6 else None, angle=ang, origin=[cx, cy, (za + zb) / 2.0])))
    return out


def assign_large_part(cx, cy):
    """Assign a segment to the outer ring block (du, dv) containing its center."""
    du = max(0, min(3, int(cx // 16.0)))
    dv = max(0, min(3, int(cy // 16.0)))
    # If a segment center ever lands inside the 2x2 hollow, snap to nearest outer ring block
    if (du, dv) not in LARGE_PARTS:
        du, dv = min(LARGE_PARTS, key=lambda p: (cx - (p[0] * 16 + 8)) ** 2 + (cy - (p[1] * 16 + 8)) ** 2)
    return LARGE_PARTS.index((du, dv))


def build_large_parts(ring=False):
    parts = [[] for _ in LARGE_PARTS]
    segs = large_ring_segments(LARGE_R_IN, LARGE_R_OUT, 0.0, 16.0, 0.05, 'steel', seg_l_override=13.0)
    if ring:
        # Wider chord (14.0 vs 13.0) prevents bronze flange side faces from sharing planes with steel barrel sides
        segs += large_ring_segments(LARGE_R_RING_IN, LARGE_R_RING_OUT, 4.5, 11.5, 0.5, 'bronze', seg_l_override=14.0)
    for cx, cy, box in segs:
        p = assign_large_part(cx, cy)
        du, dv = LARGE_PARTS[p]
        ox, oy = 16.0 * du, 16.0 * dv
        # Check Minecraft [-16, 32] element bounds
        lo = [box.frm[0] - ox, box.frm[1] - oy, box.frm[2]]
        hi = [box.to[0] - ox, box.to[1] - oy, box.to[2]]
        if not all(-16.0 <= v <= 32.0 for v in lo + hi):
            raise SystemExit(f'Segment out of [-16, 32] bounds in part {p} {(du, dv)}: {lo}..{hi}')
        parts[p].append(box)
    return parts


def make_model(elements, extra=None):
    m = {
        'ambientocclusion': False,
        'textures': {
            'particle': TEX_REF,
            'pipe': TEX_REF,
        },
        'elements': elements,
    }
    if extra:
        m.update(extra)
    return m


def make_item_model_from_boxes(boxes, scale, cx, cy, cz, y_shift=0.0):
    els = []
    for i, b in enumerate(boxes):
        sb = Box(
            [cx + (b.frm[0] - cx) * scale, cy + (b.frm[1] - cy) * scale + y_shift, cz + (b.frm[2] - cz) * scale],
            [cx + (b.to[0] - cx) * scale, cy + (b.to[1] - cy) * scale + y_shift, cz + (b.to[2] - cz) * scale],
            b.mat, b.axis, b.angle,
            [cx + (b.origin[0] - cx) * scale, cy + (b.origin[1] - cy) * scale + y_shift, cz + (b.origin[2] - cz) * scale],
            b.skip,
        )
        e = box_to_element(sb, cx - 8.0, cy - 8.0, cz - 8.0, 900 + i)
        # Keep the item model UV at 1:1 relative to the scaled box so inspect_model_uv reports 0 problems
        els.append(e)
    return make_model(els, {
        'parent': 'minecraft:block/block',
        'display': {
            'gui': {'rotation': [25, 225, 0], 'translation': [0, 0, 0], 'scale': [0.8, 0.8, 0.8]},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
            'fixed': {'rotation': [0, 180, 0], 'scale': [0.8, 0.8, 0.8]},
        },
    })


def hexc(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def build_texture():
    """64x64 seamless-friendly brushed cold steel (y=0..47) + warm antique bronze strip (y=48..63).
    Colors match paint_labyrinth_steel_copper.py (steel & bronze palettes), low-frequency wear + soft horizontal brush."""
    steel_deep = hexc('#3c4a57')
    steel_low = hexc('#4a5b66')
    steel_mid_lo = hexc('#50636c')
    steel_base = hexc('#556a71')
    steel_mid = hexc('#5f767b')
    steel_edge = hexc('#6e878a')

    brz_hl = hexc('#a98762')
    brz_hi = hexc('#8e6c52')
    brz_b2 = hexc('#7c5c4a')
    brz_base = hexc('#705144')
    brz_lo = hexc('#5f423c')
    brz_seam = hexc('#4e3436')

    rng = random.Random(20261221)
    N = 64
    cells = 12
    lat = [[rng.random() for _ in range(cells)] for _ in range(cells)]
    fine = [[rng.random() for _ in range(24)] for _ in range(24)]

    img = Image.new('RGB', (N, N))
    px = img.load()

    def sample(grid, c_cnt, x, y):
        gx, gy = x * c_cnt / N, y * c_cnt / N
        x0, y0 = int(gx) % c_cnt, int(gy) % c_cnt
        fx, fy = gx - int(gx), gy - int(gy)
        fx = fx * fx * (3 - 2 * fx)
        fy = fy * fy * (3 - 2 * fy)
        a = grid[y0][x0] + (grid[y0][(x0 + 1) % c_cnt] - grid[y0][x0]) * fx
        b = grid[(y0 + 1) % c_cnt][x0] + (grid[(y0 + 1) % c_cnt][(x0 + 1) % c_cnt] - grid[(y0 + 1) % c_cnt][x0]) * fx
        return a + (b - a) * fy

    for y in range(N):
        for x in range(N):
            n = 0.6 * sample(lat, cells, x, y) + 0.4 * sample(fine, 24, x, y)

            if y < 48:
                if n < 0.24:
                    col = steel_low
                elif n < 0.44:
                    col = steel_mid_lo
                elif n < 0.64:
                    col = steel_base
                elif n < 0.84:
                    col = steel_mid
                else:
                    col = steel_edge
                # Subtle horizontal seam every 24 px
                ly = y % 24
                if ly == 0:
                    col = steel_edge
                elif ly == 23:
                    col = steel_deep
                px[x, y] = col
            else:
                ly = y - 48
                if ly == 0:
                    col = brz_hl
                elif ly == 1:
                    col = brz_hi
                elif ly == 15:
                    col = brz_seam
                elif ly == 14:
                    col = brz_lo
                else:
                    col = brz_b2 if n > 0.60 else (brz_lo if n < 0.30 else brz_base)
                px[x, y] = col

    # Horizontal brushed-metal streaks inside steel (short runs, shared tone)
    for _ in range(210):
        x, y, ln = rng.randrange(N), rng.randrange(1, 47), rng.randint(4, 12)
        if y % 24 in (0, 23):
            continue
        up = rng.random() < 0.5
        for d in range(ln):
            q = ((x + d) % N, y)
            c = px[q]
            if up:
                px[q] = {steel_low: steel_mid_lo, steel_mid_lo: steel_base, steel_base: steel_mid, steel_mid: steel_edge}.get(c, c)
            else:
                px[q] = {steel_edge: steel_mid, steel_mid: steel_base, steel_base: steel_mid_lo, steel_mid_lo: steel_low}.get(c, c)

    # Horizontal brushed streaks inside bronze
    for _ in range(65):
        x, y, ln = rng.randrange(N), rng.randrange(50, 62), rng.randint(4, 10)
        up = rng.random() < 0.5
        for d in range(ln):
            q = ((x + d) % N, y)
            c = px[q]
            if up:
                px[q] = {brz_lo: brz_base, brz_base: brz_b2}.get(c, c)
            else:
                px[q] = {brz_b2: brz_base, brz_base: brz_lo}.get(c, c)

    return img


# ---- Python port of CoplanarFacesTest.java for static verification ----
PLANE_EPS = 0.01 / 16.0
AREA_EPS = 1e-4


def _dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def _sub(a, b):
    return [a[0] - b[0], a[1] - b[1], a[2] - b[2]]


def _add(a, b):
    return [a[0] + b[0], a[1] + b[1], a[2] + b[2]]


def _mul_mv(m, v):
    return [_dot(m[0], v), _dot(m[1], v), _dot(m[2], v)]


def _axis_mat(ax, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    if ax == 'x':
        return [[1, 0, 0], [0, c, -s], [0, s, c]]
    if ax == 'y':
        return [[c, 0, s], [0, 1, 0], [-s, 0, c]]
    return [[c, -s, 0], [s, c, 0], [0, 0, 1]]


def _corners(d, f, t):
    if d == 'north':
        return [[f[0], f[1], f[2]], [t[0], f[1], f[2]], [t[0], t[1], f[2]], [f[0], t[1], f[2]]]
    if d == 'south':
        return [[f[0], f[1], t[2]], [t[0], f[1], t[2]], [t[0], t[1], t[2]], [f[0], t[1], t[2]]]
    if d == 'west':
        return [[f[0], f[1], f[2]], [f[0], f[1], t[2]], [f[0], t[1], t[2]], [f[0], t[1], f[2]]]
    if d == 'east':
        return [[t[0], f[1], f[2]], [t[0], f[1], t[2]], [t[0], t[1], t[2]], [t[0], t[1], f[2]]]
    if d == 'down':
        return [[f[0], f[1], f[2]], [t[0], f[1], f[2]], [t[0], f[1], t[2]], [f[0], f[1], t[2]]]
    return [[f[0], t[1], f[2]], [t[0], t[1], f[2]], [t[0], t[1], t[2]], [f[0], t[1], t[2]]]


_NORMALS = {
    'north': [0, 0, -1], 'south': [0, 0, 1],
    'east': [1, 0, 0], 'west': [-1, 0, 0],
    'up': [0, 1, 0], 'down': [0, -1, 0],
}


def _sgn(n):
    for c in n:
        if abs(c) > 1e-6:
            return 1.0 if c > 0 else -1.0
    return 1.0


def _key(n):
    s = _sgn(n)
    return (round(n[0] * s, 3), round(n[1] * s, 3), round(n[2] * s, 3))


def _overlap(a, b):
    n = a['n']
    u = [0, -n[2], n[1]] if abs(n[0]) < 0.9 else [n[2], 0, -n[0]]
    ul = math.sqrt(_dot(u, u))
    u = [c / ul for c in u]
    v = [n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0]]
    pa = [(_dot(p, u), _dot(p, v)) for p in a['pts']]
    pb = [(_dot(p, u), _dot(p, v)) for p in b['pts']]
    for poly in (pa, pb):
        for i in range(len(poly)):
            p, q = poly[i], poly[(i + 1) % len(poly)]
            ax, ay = -(q[1] - p[1]), q[0] - p[0]
            l = math.hypot(ax, ay)
            if l < 1e-9:
                continue
            ax /= l
            ay /= l
            ra = [c[0] * ax + c[1] * ay for c in pa]
            rb = [c[0] * ax + c[1] * ay for c in pb]
            if min(max(ra), max(rb)) - max(min(ra), min(rb)) < AREA_EPS:
                return False
    return True


def collect_faces(model_dict, label, offset_blocks=(0, 0, 0)):
    faces = []
    ox, oy, oz = offset_blocks
    for e_idx, el in enumerate(model_dict.get('elements', [])):
        f, t = el['from'], el['to']
        rot, org = None, None
        if 'rotation' in el:
            r = el['rotation']
            org = r['origin']
            rot = _axis_mat(r['axis'], r['angle'])
        for d in el['faces']:
            pts = _corners(d, f, t)
            n = list(_NORMALS[d])
            if rot is not None:
                pts = [_add(_mul_mv(rot, _sub(p, org)), org) for p in pts]
                n = _mul_mv(rot, n)
            pts = [[p[0] / 16.0 + ox, p[1] / 16.0 + oy, p[2] / 16.0 + oz] for p in pts]
            faces.append({'label': f'{label}#{e_idx} {d}', 'pts': pts, 'n': n, 'off': _dot(n, pts[0])})
    return faces


def find_coplanar(faces):
    faces = sorted(faces, key=lambda fc: (_key(fc['n']), _sgn(fc['n']) * fc['off']))
    bad = []
    for i in range(len(faces)):
        a = faces[i]
        ka = _key(a['n'])
        for j in range(i + 1, len(faces)):
            b = faces[j]
            if _key(b['n']) != ka:
                break
            if _sgn(b['n']) * b['off'] - _sgn(a['n']) * a['off'] > PLANE_EPS:
                break
            if _dot(a['n'], b['n']) <= 0:
                continue  # back-to-back culled
            if _overlap(a, b):
                bad.append((a['label'], b['label']))
    return bad


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump(data, f, indent=2)
        f.write('\n')


def verify_all(models_by_name, large_models_plain, large_models_ring):
    errors = 0
    for name, md in models_by_name.items():
        bad = find_coplanar(collect_faces(md, name))
        if bad:
            print(f'FAIL coplanar single {name}: {len(bad)} e.g. {bad[0]}')
            errors += 1
    for tag, grp in (('large_assembled_plain', large_models_plain), ('large_assembled_ring', large_models_ring)):
        all_faces = []
        for p, (du, dv) in enumerate(LARGE_PARTS):
            all_faces.extend(collect_faces(grp[p], f'{tag}_p{p}', (du, dv, 0)))
        bad = find_coplanar(all_faces)
        if bad:
            print(f'FAIL coplanar {tag}: {len(bad)} e.g. {bad[0]}')
            errors += 1
        else:
            print(f'OK coplanar {tag}: 0 overlaps across {len(all_faces)} faces (12 blocks)')
    return errors


def main():
    check_only = '--check' in sys.argv
    mdir_block = os.path.join(ASSETS, 'models', 'block')
    mdir_item = os.path.join(ASSETS, 'models', 'item')
    bs_dir = os.path.join(ASSETS, 'blockstates')
    items_dir = os.path.join(ASSETS, 'items')
    tex_path = os.path.join(ASSETS, 'textures', 'block', TEX_NAME + '.png')

    models_by_name = {}

    # --- 1) labyrinth_pipe_thin ---
    thin_plain_boxes = build_thin_boxes(ring=False)
    thin_ring_boxes = build_thin_boxes(ring=True)
    thin_plain = make_model([box_to_element(b, 0, 0, 0, 100 + i) for i, b in enumerate(thin_plain_boxes)])
    thin_ring = make_model([box_to_element(b, 0, 0, 0, 200 + i) for i, b in enumerate(thin_ring_boxes)])
    thin_item = make_item_model_from_boxes(thin_ring_boxes, 1.0, 8.0, 8.0, 8.0)

    models_by_name['block/labyrinth_pipe_thin'] = thin_plain
    models_by_name['block/labyrinth_pipe_thin_ring'] = thin_ring
    models_by_name['item/labyrinth_pipe_thin'] = thin_item

    # --- 2) labyrinth_pipe_large ---
    large_plain_boxes = build_large_parts(ring=False)
    large_ring_boxes = build_large_parts(ring=True)
    large_models_plain = []
    large_models_ring = []
    for p in range(len(LARGE_PARTS)):
        du, dv = LARGE_PARTS[p]
        mp = make_model([box_to_element(b, 16 * du, 16 * dv, 0, 1000 + p * 30 + i) for i, b in enumerate(large_plain_boxes[p])])
        mr = make_model([box_to_element(b, 16 * du, 16 * dv, 0, 2000 + p * 30 + i) for i, b in enumerate(large_ring_boxes[p])])
        large_models_plain.append(mp)
        large_models_ring.append(mr)
        models_by_name[f'block/labyrinth_pipe_large_p{p}'] = mp
        models_by_name[f'block/labyrinth_pipe_large_ring_p{p}'] = mr

    all_large_ring_boxes = [b for grp in large_ring_boxes for b in grp]
    large_item = make_item_model_from_boxes(all_large_ring_boxes, 0.65, LARGE_CX, LARGE_CY, 8.0)
    large_item['display'] = {
        'gui': {'rotation': [25, 225, 0], 'translation': [0, 0, 0], 'scale': [0.40, 0.40, 0.40]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.24, 0.24, 0.24]},
        'fixed': {'rotation': [0, 180, 0], 'scale': [0.40, 0.40, 0.40]},
    }
    models_by_name['item/labyrinth_pipe_large'] = large_item

    if not check_only:
        os.makedirs(os.path.dirname(tex_path), exist_ok=True)
        build_texture().save(tex_path)
        for name, md in models_by_name.items():
            sub, base = name.split('/', 1)
            out_dir = mdir_block if sub == 'block' else mdir_item
            write_json(os.path.join(out_dir, base + '.json'), md)

        # Blockstates
        thin_variants = {}
        for axis, rot in (('z', {}), ('x', {'y': 90}), ('y', {'x': 270})):
            for ring in (False, True):
                v = {'model': 'mcslime:block/labyrinth_pipe_thin_ring' if ring else 'mcslime:block/labyrinth_pipe_thin'}
                v.update(rot)
                thin_variants[f'axis={axis},ring={str(ring).lower()}'] = v
        write_json(os.path.join(bs_dir, 'labyrinth_pipe_thin.json'), {'variants': thin_variants})

        large_variants = {}
        for axis, rot in (('z', {}), ('x', {'y': 90}), ('y', {'x': 270})):
            for p in range(len(LARGE_PARTS)):
                for ring in (False, True):
                    mname = f'mcslime:block/labyrinth_pipe_large_ring_p{p}' if ring else f'mcslime:block/labyrinth_pipe_large_p{p}'
                    v = {'model': mname}
                    v.update(rot)
                    large_variants[f'axis={axis},part={p},ring={str(ring).lower()}'] = v
        write_json(os.path.join(bs_dir, 'labyrinth_pipe_large.json'), {'variants': large_variants})

        # Item definitions (26.3 items/*.json)
        for nm in ('labyrinth_pipe_thin', 'labyrinth_pipe_large'):
            write_json(os.path.join(items_dir, nm + '.json'), {'model': {'type': 'minecraft:model', 'model': 'mcslime:item/' + nm}})

        print(f'Wrote {len(models_by_name)} models, 2 blockstates, 2 item defs, and {os.path.relpath(tex_path, ROOT)}')

    errs = verify_all(models_by_name, large_models_plain, large_models_ring)
    if errs:
        print(f'Coplanar check FAILED with {errs} errors.')
        return 1
    print(f'ALL {len(models_by_name)} models passed coplanar check (0 overlaps)!')
    return 0


if __name__ == '__main__':
    sys.exit(main())
