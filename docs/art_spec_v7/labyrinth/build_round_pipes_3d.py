"""Grey Labyrinth true 3D round pipes:
  - mcslime:labyrinth_pipe_thin  (1x1 16-gon, 14px barrel / 16px ring; straight + horizontal/vertical 45-deg slopes)
  - mcslime:labyrinth_pipe_med   (3x3 hollow 16-gon shell, 8 outer blocks, 44px barrel / 47px ring)
  - mcslime:labyrinth_pipe_large (5x5 hollow 16-gon shell, 16 outer blocks, 76px barrel / 80px ring)

Texture palette strictly matches the mod's existing labyrinth pipes:
  - Body (labyrinth_pipe.png):                #2a2738 #3c3d52 #4e4c65 #615c78 #756d8b #897f9e
  - Flange (labyrinth_pipe_trough_side_collar.png): #7a3b27 #8f5233 #a36c41 #b78552 #cca066 #e0bc7b

Conventions (matching build_moon_ring.py and CoplanarFacesTest.java):
  - Canonical model space: pipe axis runs along Z (x, y are cross-section axes).
    Blockstate rotations for straight pipes:
      axis=z -> no rotation          (dx, dy, dz) = (du, dv, 0)
      axis=x -> y = 90               (dx, dy, dz) = (0, dv, du)
      axis=y -> x = 270              (dx, dy, dz) = (du, 0, dv)
  - 16-gon segments are bars turned 0 / 22.5 / 45 / -22.5 degrees (valid MC block model rotations).
  - Thin 45-degree diagonal/slope models use stacked horizontal slabs approximating a round cross-section,
    all sharing a single 45-degree rotation around Y (horiz diag) or X (vertical slope), so MC's single-axis
    element rotation constraint is satisfied while keeping a smooth round silhouette.
  - Adjacent faces never share a plane with an overlapping face (stagger >= 0.05 px > 0.01 px PLANE_EPS).
  - Shared 64x64 texture (1 UV unit = 4 texels = 4 model px -> exact 1:1 texel density, 16 texel/block).
    UVs snapped to 0.25 (1 texel) so inspect_model_uv.py reports 0 problems.

labyrinth_pipe_med part layout (3x3 cross-section in (du, dv)):
    dv=2:  [ 6] [ 5] [ 4]
    dv=1:  [ 7]  .   [ 3]
    dv=0:  [ 0] [ 1] [ 2]
           du=0 du=1 du=2

labyrinth_pipe_large part layout (5x5 cross-section in (du, dv)):
    dv=4:  [12] [11] [10] [ 9] [ 8]
    dv=3:  [13]  .    .    .   [ 7]
    dv=2:  [14]  .    .    .   [ 6]
    dv=1:  [15]  .    .    .   [ 5]
    dv=0:  [ 0] [ 1] [ 2] [ 3] [ 4]
           du=0 du=1 du=2 du=3 du=4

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

# 8 outer blocks of the 3x3 ring (du, dv), matching LabyrinthPipeMedBlock.OFFSETS
MED_PARTS = [
    (0, 0), (1, 0), (2, 0),
    (2, 1),
    (2, 2), (1, 2), (0, 2),
    (0, 1),
]

# 16 outer blocks of the 5x5 ring (du, dv), matching LabyrinthPipeLargeBlock.OFFSETS
LARGE_PARTS = [
    (0, 0), (1, 0), (2, 0), (3, 0), (4, 0),
    (4, 1), (4, 2), (4, 3),
    (4, 4), (3, 4), (2, 4), (1, 4), (0, 4),
    (0, 3), (0, 2), (0, 1),
]

# Thin 1x1 pipe radii (model px, 16 px = 1 block)
THIN_R_BARREL = 7.0       # diameter 14 px (0.875 blocks)
THIN_R_RING = 8.0         # diameter 16 px (1.0 block, +1.0 px proud)

# Med 3x3 pipe radii (model px, slice center at (24, 24))
MED_CX, MED_CY = 24.0, 24.0
MED_R_OUT = 22.0          # outer diameter 44 px (2.75 blocks)
MED_R_IN = 17.0           # inner diameter 34 px (2.125 blocks), 5 px wall, 1x1 hollow open
MED_R_RING_OUT = 23.5     # flange outer diameter 47 px (2.94 blocks, +1.5 px proud)
MED_R_RING_IN = 20.5      # 3 px thick flange, overlaps barrel by 1.5 px

# Large 5x5 pipe radii (model px, slice center at (40, 40))
LARGE_CX, LARGE_CY = 40.0, 40.0
LARGE_R_OUT = 38.0        # outer diameter 76 px (4.75 blocks)
LARGE_R_IN = 32.0         # inner diameter 64 px (4.0 blocks), 6 px wall, 3x3 hollow open
LARGE_R_RING_OUT = 40.0   # flange outer diameter 80 px (5.0 blocks, +2.0 px proud)
LARGE_R_RING_IN = 36.5    # 3.5 px thick flange, overlaps barrel by 1.5 px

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
    Indigo pipe body uses y=0..43 (v=0..11); warm brass flange uses y=44..63 (v=11..16)."""
    u_ax, v_ax, _, _ = FACE_AXES[face]
    w_px = abs(box.to[u_ax] - box.frm[u_ax])
    h_px = abs(box.to[v_ax] - box.frm[v_ax])
    tw = max(1, round(w_px))
    th = max(1, round(h_px))
    rng = random.Random(seed)
    if box.mat == 'body':
        max_w, v_min, v_max = 64, 0, 44
    else:
        max_w, v_min, v_max = 64, 44, 64
    max_h = v_max - v_min
    tw = min(tw, max_w)
    th = min(th, max_h)
    tx0 = rng.randint(0, max_w - tw) if tw < max_w else 0
    ty0 = rng.randint(v_min, v_max - th) if th < max_h else v_min
    return [tx0 / 4.0, ty0 / 4.0, (tx0 + tw) / 4.0, (ty0 + th) / 4.0]


def box_to_element(box, ox, oy, oz, seed):
    lo = [r4(box.frm[0] - ox), r4(box.frm[1] - oy), r4(box.frm[2] - oz)]
    hi = [r4(box.to[0] - ox), r4(box.to[1] - oy), r4(box.to[2] - oz)]
    if not all(-16.0 <= v <= 32.0 for v in lo + hi):
        raise SystemExit(f'Element out of [-16, 32] bounds: {lo}..{hi}')
    e = {'from': lo, 'to': hi}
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
    boxes = thin_cylinder_bars(THIN_R_BARREL, 0.0, 16.0, 'body', stagger=0.05)
    if ring:
        boxes += thin_cylinder_bars(THIN_R_RING, 5.5, 10.5, 'brass', stagger=0.05)
    return boxes


def thin_angled_slabs(r, z0, z1, mat, rot_axis, rot_angle, y_offset=0.0, stagger=0.05):
    """Round cross-section approximated by 7 stacked horizontal slabs (integer px heights for clean UVs),
    all tilted by a single 45-deg rotation around rot_axis ('y' for horiz diag, 'x' for vert slope)."""
    # Heights sum to 14 px (r=7) centered at y=8: [1..2, 2..4, 4..6, 6..10, 10..12, 12..14, 14..15]
    slices = [
        ( 1.0,  2.0, 4.0),
        ( 2.0,  4.0, 5.5),
        ( 4.0,  6.0, 6.6),
        ( 6.0, 10.0, 7.0),
        (10.0, 12.0, 6.6),
        (12.0, 14.0, 5.5),
        (14.0, 15.0, 4.0),
    ]
    out = []
    for i, (y0, y1, hw) in enumerate(slices):
        dz = stagger * (i % 2)
        out.append(Box(
            [8.0 - hw, y0, z0 + dz],
            [8.0 + hw, y1, z1 - dz],
            mat,
            axis=rot_axis,
            angle=rot_angle,
            origin=[8.0, 8.0, 8.0],
        ))
    return out


def build_thin_angled_boxes(rot_axis, rot_angle, ring=False):
    # Bridge corner-to-corner across 1 block: 16 * sqrt(2) = 22.63 px -> z in [-3.32, 19.32]
    half_len = 8.0 * math.sqrt(2.0) + 0.05
    z0, z1 = 8.0 - half_len, 8.0 + half_len
    boxes = thin_angled_slabs(THIN_R_BARREL, z0, z1, 'body', rot_axis, rot_angle, stagger=0.05)
    if ring:
        # Heights sum to 16 px (r=8), ALL integers, y boundaries {0,3,5,7,9,11,13,16} completely
        # disjoint from barrel boundaries {1,2,4,6,10,12,14,15} -> 0 coplanar & 0 UV rounding issues!
        ring_slices = [
            ( 0.0,  3.0, 5.8),
            ( 3.0,  5.0, 7.2),
            ( 5.0,  7.0, 7.9),
            ( 7.0,  9.0, 8.0),
            ( 9.0, 11.0, 7.9),
            (11.0, 13.0, 7.2),
            (13.0, 16.0, 5.8),
        ]
        for i, (y0, y1, hw) in enumerate(ring_slices):
            dz = 0.05 * (i % 2)
            boxes.append(Box(
                [8.0 - hw, y0, 5.5 + dz],
                [8.0 + hw, y1, 10.5 - dz],
                'brass',
                axis=rot_axis,
                angle=rot_angle,
                origin=[8.0, 8.0, 8.0],
            ))
    return boxes


def ring_segments(cx0, cy0, r_in, r_out, z0, z1, stagger, mat, seg_l_override=None):
    """16 tangential arc segments around (cx0, cy0) along Z.
    Alternating Z offsets prevent adjacent segments from sharing north/south planes."""
    rm = (r_in + r_out) / 2.0
    thick = r_out - r_in
    seg_l = float(seg_l_override) if seg_l_override is not None else float(math.ceil(2.0 * r_out * math.tan(math.radians(11.25))))
    out = []
    for k in range(16):
        th = 22.5 * k  # degrees from top (+Y) clockwise toward +X
        cx = cx0 + rm * math.sin(math.radians(th))
        cy = cy0 + rm * math.cos(math.radians(th))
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


def assign_part(cx, cy, grid_n, part_list):
    """Assign a segment to the outer ring block (du, dv) containing its center."""
    du = max(0, min(grid_n - 1, int(cx // 16.0)))
    dv = max(0, min(grid_n - 1, int(cy // 16.0)))
    if (du, dv) not in part_list:
        du, dv = min(part_list, key=lambda p: (cx - (p[0] * 16 + 8)) ** 2 + (cy - (p[1] * 16 + 8)) ** 2)
    return part_list.index((du, dv))


def build_shell_parts(grid_n, part_list, cx0, cy0, r_in, r_out, r_ring_in, r_ring_out, barrel_l, ring_l, ring=False):
    parts = [[] for _ in part_list]
    segs = ring_segments(cx0, cy0, r_in, r_out, 0.0, 16.0, 0.05, 'body', seg_l_override=barrel_l)
    if ring:
        # Wider chord prevents brass flange side faces from sharing planes with body barrel sides
        segs += ring_segments(cx0, cy0, r_ring_in, r_ring_out, 4.5, 11.5, 0.5, 'brass', seg_l_override=ring_l)
    for cx, cy, box in segs:
        p = assign_part(cx, cy, grid_n, part_list)
        du, dv = part_list[p]
        ox, oy = 16.0 * du, 16.0 * dv
        lo = [box.frm[0] - ox, box.frm[1] - oy, box.frm[2]]
        hi = [box.to[0] - ox, box.to[1] - oy, box.to[2]]
        if not all(-16.0 <= v <= 32.0 for v in lo + hi):
            raise SystemExit(f'Segment out of [-16, 32] bounds in {grid_n}x{grid_n} part {p} {(du, dv)}: {lo}..{hi}')
        parts[p].append(box)
    return parts


def build_med_parts(ring=False):
    return build_shell_parts(
        3, MED_PARTS, MED_CX, MED_CY,
        MED_R_IN, MED_R_OUT, MED_R_RING_IN, MED_R_RING_OUT,
        barrel_l=9.0, ring_l=10.0, ring=ring,
    )


def build_large_parts(ring=False):
    return build_shell_parts(
        5, LARGE_PARTS, LARGE_CX, LARGE_CY,
        LARGE_R_IN, LARGE_R_OUT, LARGE_R_RING_IN, LARGE_R_RING_OUT,
        barrel_l=16.0, ring_l=17.0, ring=ring,
    )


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
        els.append(box_to_element(sb, cx - 8.0, cy - 8.0, cz - 8.0, 900 + i))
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
    """64x64 seamless-friendly texture strictly matching existing Grey Labyrinth pipes:
      - y=0..47:  cool indigo-purple grey pipe body from labyrinth_pipe.png
      - y=48..63: warm antique brass flange from labyrinth_pipe_trough_side_collar.png
    """
    body_deep = hexc('#2a2738')
    body_low = hexc('#3c3d52')
    body_base = hexc('#4e4c65')
    body_mid = hexc('#615c78')
    body_hi = hexc('#756d8b')
    body_edge = hexc('#897f9e')

    brass_seam = hexc('#7a3b27')
    brass_low = hexc('#8f5233')
    brass_base = hexc('#a36c41')
    brass_mid = hexc('#b78552')
    brass_hi = hexc('#cca066')
    brass_hl = hexc('#e0bc7b')

    rng = random.Random(20261222)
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

            if y < 44:
                # Distribution matches labyrinth_pipe.png (#4e4c65 dominant, #615c78 mid, #3c3d52 low)
                if n < 0.14:
                    col = body_deep
                elif n < 0.30:
                    col = body_low
                elif n < 0.64:
                    col = body_base
                elif n < 0.86:
                    col = body_mid
                else:
                    col = body_hi
                # Subtle horizontal panel seam every 22 px
                ly = y % 22
                if ly == 0:
                    col = body_edge if n > 0.45 else body_hi
                elif ly == 21:
                    col = body_deep
                px[x, y] = col
            else:
                ly = y - 44
                if ly == 0:
                    col = brass_hl
                elif ly == 1:
                    col = brass_hi
                elif ly == 19:
                    col = brass_seam
                elif ly == 18:
                    col = brass_low
                else:
                    if n < 0.28:
                        col = brass_low
                    elif n < 0.66:
                        col = brass_base
                    elif n < 0.88:
                        col = brass_mid
                    else:
                        col = brass_hi
                px[x, y] = col

    # Horizontal brushed-metal streaks inside indigo pipe body
    for _ in range(210):
        x, y, ln = rng.randrange(N), rng.randrange(1, 43), rng.randint(4, 12)
        if y % 22 in (0, 21):
            continue
        up = rng.random() < 0.5
        for d in range(ln):
            q = ((x + d) % N, y)
            c = px[q]
            if up:
                px[q] = {body_deep: body_low, body_low: body_base, body_base: body_mid, body_mid: body_hi}.get(c, c)
            else:
                px[q] = {body_hi: body_mid, body_mid: body_base, body_base: body_low, body_low: body_deep}.get(c, c)

    # Horizontal brushed streaks inside warm brass flange
    for _ in range(70):
        x, y, ln = rng.randrange(N), rng.randrange(46, 62), rng.randint(4, 10)
        up = rng.random() < 0.5
        for d in range(ln):
            q = ((x + d) % N, y)
            c = px[q]
            if up:
                px[q] = {brass_low: brass_base, brass_base: brass_mid, brass_mid: brass_hi}.get(c, c)
            else:
                px[q] = {brass_hi: brass_mid, brass_mid: brass_base, brass_base: brass_low}.get(c, c)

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


def verify_all(models_by_name, med_plain, med_ring, large_plain, large_ring):
    errors = 0
    for name, md in models_by_name.items():
        bad = find_coplanar(collect_faces(md, name))
        if bad:
            print(f'FAIL coplanar single {name}: {len(bad)} e.g. {bad[0]}')
            errors += 1
    assemblies = (
        ('med_assembled_plain', med_plain, MED_PARTS),
        ('med_assembled_ring', med_ring, MED_PARTS),
        ('large_assembled_plain', large_plain, LARGE_PARTS),
        ('large_assembled_ring', large_ring, LARGE_PARTS),
    )
    for tag, grp, plist in assemblies:
        all_faces = []
        for p, (du, dv) in enumerate(plist):
            all_faces.extend(collect_faces(grp[p], f'{tag}_p{p}', (du, dv, 0)))
        bad = find_coplanar(all_faces)
        if bad:
            print(f'FAIL coplanar {tag}: {len(bad)} e.g. {bad[0]}')
            errors += 1
        else:
            print(f'OK coplanar {tag}: 0 overlaps across {len(all_faces)} faces ({len(plist)} blocks)')
    return errors


def main():
    check_only = '--check' in sys.argv
    mdir_block = os.path.join(ASSETS, 'models', 'block')
    mdir_item = os.path.join(ASSETS, 'models', 'item')
    bs_dir = os.path.join(ASSETS, 'blockstates')
    items_dir = os.path.join(ASSETS, 'items')
    tex_path = os.path.join(ASSETS, 'textures', 'block', TEX_NAME + '.png')

    models_by_name = {}

    # --- 1) labyrinth_pipe_thin (straight + horiz 45 deg diag + vert 45 deg slope) ---
    thin_plain_boxes = build_thin_boxes(ring=False)
    thin_ring_boxes = build_thin_boxes(ring=True)
    thin_diag_plain_boxes = build_thin_angled_boxes('y', 45.0, ring=False)
    thin_diag_ring_boxes = build_thin_angled_boxes('y', 45.0, ring=True)
    thin_slope_plain_boxes = build_thin_angled_boxes('x', 45.0, ring=False)
    thin_slope_ring_boxes = build_thin_angled_boxes('x', 45.0, ring=True)

    models_by_name['block/labyrinth_pipe_thin'] = make_model([box_to_element(b, 0, 0, 0, 100 + i) for i, b in enumerate(thin_plain_boxes)])
    models_by_name['block/labyrinth_pipe_thin_ring'] = make_model([box_to_element(b, 0, 0, 0, 200 + i) for i, b in enumerate(thin_ring_boxes)])
    models_by_name['block/labyrinth_pipe_thin_diag'] = make_model([box_to_element(b, 0, 0, 0, 300 + i) for i, b in enumerate(thin_diag_plain_boxes)])
    models_by_name['block/labyrinth_pipe_thin_diag_ring'] = make_model([box_to_element(b, 0, 0, 0, 400 + i) for i, b in enumerate(thin_diag_ring_boxes)])
    models_by_name['block/labyrinth_pipe_thin_slope'] = make_model([box_to_element(b, 0, 0, 0, 500 + i) for i, b in enumerate(thin_slope_plain_boxes)])
    models_by_name['block/labyrinth_pipe_thin_slope_ring'] = make_model([box_to_element(b, 0, 0, 0, 600 + i) for i, b in enumerate(thin_slope_ring_boxes)])
    models_by_name['item/labyrinth_pipe_thin'] = make_item_model_from_boxes(thin_ring_boxes, 1.0, 8.0, 8.0, 8.0)

    # --- 2) labyrinth_pipe_med (3x3 hollow 16-gon, 8 blocks) ---
    med_plain_boxes = build_med_parts(ring=False)
    med_ring_boxes = build_med_parts(ring=True)
    med_models_plain = []
    med_models_ring = []
    for p in range(len(MED_PARTS)):
        du, dv = MED_PARTS[p]
        mp = make_model([box_to_element(b, 16 * du, 16 * dv, 0, 1000 + p * 30 + i) for i, b in enumerate(med_plain_boxes[p])])
        mr = make_model([box_to_element(b, 16 * du, 16 * dv, 0, 2000 + p * 30 + i) for i, b in enumerate(med_ring_boxes[p])])
        med_models_plain.append(mp)
        med_models_ring.append(mr)
        models_by_name[f'block/labyrinth_pipe_med_p{p}'] = mp
        models_by_name[f'block/labyrinth_pipe_med_ring_p{p}'] = mr

    all_med_ring_boxes = [b for grp in med_ring_boxes for b in grp]
    med_item = make_item_model_from_boxes(all_med_ring_boxes, 0.60, MED_CX, MED_CY, 8.0)
    med_item['display'] = {
        'gui': {'rotation': [25, 225, 0], 'translation': [0, 0, 0], 'scale': [0.46, 0.46, 0.46]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.28, 0.28, 0.28]},
        'fixed': {'rotation': [0, 180, 0], 'scale': [0.46, 0.46, 0.46]},
    }
    models_by_name['item/labyrinth_pipe_med'] = med_item

    # --- 3) labyrinth_pipe_large (5x5 hollow 16-gon, 16 blocks) ---
    large_plain_boxes = build_large_parts(ring=False)
    large_ring_boxes = build_large_parts(ring=True)
    large_models_plain = []
    large_models_ring = []
    for p in range(len(LARGE_PARTS)):
        du, dv = LARGE_PARTS[p]
        mp = make_model([box_to_element(b, 16 * du, 16 * dv, 0, 3000 + p * 30 + i) for i, b in enumerate(large_plain_boxes[p])])
        mr = make_model([box_to_element(b, 16 * du, 16 * dv, 0, 4000 + p * 30 + i) for i, b in enumerate(large_ring_boxes[p])])
        large_models_plain.append(mp)
        large_models_ring.append(mr)
        models_by_name[f'block/labyrinth_pipe_large_p{p}'] = mp
        models_by_name[f'block/labyrinth_pipe_large_ring_p{p}'] = mr

    all_large_ring_boxes = [b for grp in large_ring_boxes for b in grp]
    large_item = make_item_model_from_boxes(all_large_ring_boxes, 0.38, LARGE_CX, LARGE_CY, 8.0)
    large_item['display'] = {
        'gui': {'rotation': [25, 225, 0], 'translation': [0, 0, 0], 'scale': [0.42, 0.42, 0.42]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.24, 0.24, 0.24]},
        'fixed': {'rotation': [0, 180, 0], 'scale': [0.42, 0.42, 0.42]},
    }
    models_by_name['item/labyrinth_pipe_large'] = large_item

    if not check_only:
        os.makedirs(os.path.dirname(tex_path), exist_ok=True)
        build_texture().save(tex_path)
        for name, md in models_by_name.items():
            sub, base = name.split('/', 1)
            out_dir = mdir_block if sub == 'block' else mdir_item
            write_json(os.path.join(out_dir, base + '.json'), md)

        # Thin blockstate: axis={x,y,z} x angle={straight,diag,slope_pos,slope_neg} x ring={false,true}
        thin_variants = {}
        for axis in ('z', 'x', 'y'):
            for angle in ('straight', 'diag', 'slope_pos', 'slope_neg'):
                for ring in (False, True):
                    suf = '_ring' if ring else ''
                    if angle == 'straight':
                        mname = f'mcslime:block/labyrinth_pipe_thin{suf}'
                        rot = {'z': {}, 'x': {'y': 90}, 'y': {'x': 270}}[axis]
                    elif angle == 'diag':
                        mname = f'mcslime:block/labyrinth_pipe_thin_diag{suf}'
                        rot = {'z': {}, 'x': {'y': 90}, 'y': {}}[axis]
                    elif angle == 'slope_pos':
                        mname = f'mcslime:block/labyrinth_pipe_thin_slope{suf}'
                        rot = {'z': {}, 'x': {'y': 90}, 'y': {}}[axis]
                    else:  # slope_neg
                        mname = f'mcslime:block/labyrinth_pipe_thin_slope{suf}'
                        rot = {'z': {'y': 180}, 'x': {'y': 270}, 'y': {'y': 180}}[axis]
                    v = {'model': mname}
                    v.update(rot)
                    thin_variants[f'angle={angle},axis={axis},ring={str(ring).lower()}'] = v
        write_json(os.path.join(bs_dir, 'labyrinth_pipe_thin.json'), {'variants': thin_variants})

        # Med blockstate (3x3, 8 parts)
        med_variants = {}
        for axis, rot in (('z', {}), ('x', {'y': 90}), ('y', {'x': 270})):
            for p in range(len(MED_PARTS)):
                for ring in (False, True):
                    mname = f'mcslime:block/labyrinth_pipe_med_ring_p{p}' if ring else f'mcslime:block/labyrinth_pipe_med_p{p}'
                    v = {'model': mname}
                    v.update(rot)
                    med_variants[f'axis={axis},part={p},ring={str(ring).lower()}'] = v
        write_json(os.path.join(bs_dir, 'labyrinth_pipe_med.json'), {'variants': med_variants})

        # Large blockstate (5x5, 16 parts)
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
        for nm in ('labyrinth_pipe_thin', 'labyrinth_pipe_med', 'labyrinth_pipe_large'):
            write_json(os.path.join(items_dir, nm + '.json'), {'model': {'type': 'minecraft:model', 'model': 'mcslime:item/' + nm}})

        print(f'Wrote {len(models_by_name)} models, 3 blockstates, 3 item defs, and {os.path.relpath(tex_path, ROOT)}')

    errs = verify_all(models_by_name, med_models_plain, med_models_ring, large_models_plain, large_models_ring)
    if errs:
        print(f'Coplanar check FAILED with {errs} errors.')
        return 1
    print(f'ALL {len(models_by_name)} models passed coplanar check (0 overlaps)!')
    return 0


if __name__ == '__main__':
    sys.exit(main())
