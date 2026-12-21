"""Tower B's wall copper gear rings (SR2 labyPillar_Center01 + labyWater_platformMoon_01 (1)), as 7 block parts
(straight + 45-degree diagonal variants) + item model + 64px texture.

Measured from zoneLabyrinthHub.glb (cellHub_Tower_B / Main Nav, mod y = 147.0, 7 blocks above the room floor y=140):
  - 4 wall rings mounted on the curved interior wall, facing inward:
      normals near (0.11, 0, 0.99), (0.10, 0, 0.99), (0.78, 0, -0.63), (0.80, 0, -0.60)
  - Inner protruding warm copper/bronze stepped ring (labyPillar_Center01):
      outer r 1.60 m (25.5 px), inner r 0.65 m (10.5 px), thick ~1.09 m (17.5 px)
      built as 3 concentric stepped tiers: outer rim, recessed shadow groove, inner hub rib
  - Outer cool light-grey stone backing ring (labyWater_platformMoon_01 (1)):
      outer r ~2.06 m (33.0 px, diameter 4.125 m), inner r 0.94 m (15.0 px), thick ~0.43 m
      extends into the wall block behind (z back = 22.0) so it embeds cleanly into Tower B's curved wall.

Blocks (facing north; +x = clockwise side of facing):
  part 0: ( 0,  0, 0) center
  part 1: (-1,  1, 0) upper-left
  part 2: ( 1,  1, 0) upper-right
  part 3: (-1, -1, 0) lower-left
  part 4: ( 1, -1, 0) lower-right

Straight (diagonal=false) uses single-axis z rotation around the ring center (8, 8, 8).
Diagonal (diagonal=true) builds the ring in the YZ plane (normal -X) with Euler rotation
{"x": theta, "y": 45, "z": 0, "origin": ...} (R = Rz(0)*Ry(45)*Rx(theta), matching CoplanarFacesTest).
Every element lies strictly within [-16, 32] of its owning part.
Adjacent segments differ in depth by 0.5 px so no two overlapping faces share a plane.

Usage: python -I docs/art_spec_v7/labyrinth/build_wall_gear_ring.py
"""
import json
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mcslime')
NAME = 'labyrinth_wall_gear_ring'
TEX = 'mcslime:block/' + NAME

# (right, up, back) in blocks relative to center part 0 (facing=north: +x=east, +y=up, +z=south/into wall)
PARTS_STRAIGHT = [(0, 0, 0), (-1, 1, 0), (1, 1, 0), (-1, -1, 0), (1, -1, 0), (0, 1, 0), (0, -1, 0)]
PARTS_DIAG     = [(0, 0, 0), (-1, 1, -1), (1, 1, 1), (-1, -1, -1), (1, -1, 1), (0, 1, 0), (0, -1, 0)]

# Ring center in part-0 local coordinates (px; 16 px = 1 block).
# For facing=north: front faces -Z, wall surface sits at z=16, ring back embeds 6 px inside wall (to z=22).
CX, CY, CZ = 8.0, 8.0, 8.0

# Concentric ring specs: (name, mat, r_out, r_in, z0_base, z1_base)
# Adjacent segments step by 0.5 px using (k % 4) so even wide k vs k+2 never share a plane.
RINGS = [
    # Slimmed to match SR2 Tower B proportion (outer stone 3.0 blocks, copper 2.3 blocks, ~0.6 blocks proud of wall)
    ('stone_outer',  'stone',       24.0, 17.6, 12.0, 20.0),
    ('stone_inner',  'stone',       17.4, 11.2, 12.25, 19.75),
    # Warm copper/bronze protruding outer rim (sticks out to z=6.0..7.5, ~0.6 blocks from wall surface z=16)
    ('copper_outer', 'copper_hi',   18.5, 14.8,  6.0, 18.0),
    # Recessed middle shadow groove / channel (3 px behind outer rim)
    ('copper_mid',   'copper_dark', 15.2, 10.8,  9.25, 17.25),
    # Inner copper hub rib (steps forward again, 1.5 px proud of groove)
    ('copper_inner', 'copper_mid',  11.0,  7.5,  7.5, 18.25),
]

FACE_AXES = {
    'north': (0, 1, 2, 0), 'south': (0, 1, 2, 1),
    'west':  (2, 1, 0, 0), 'east':  (2, 1, 0, 1),
    'up':    (0, 2, 1, 1), 'down':  (0, 2, 1, 0),
}


def r2(v):
    return round(v, 4)


class Box:
    def __init__(self, frm, to, mat, rot=None, origin=None, skip=()):
        self.frm = list(frm)
        self.to = list(to)
        self.mat = mat
        self.rot = rot  # None, ('axis', ax, ang), or ('euler', rx, ry, rz)
        self.origin = list(origin) if origin is not None else [(a + b) / 2.0 for a, b in zip(frm, to)]
        self.skip = set(skip)


def build_straight_boxes():
    """Vertical concentric rings in the XY plane, facing -Z (north)."""
    out = []
    for rname, mat, r_out, r_in, z0b, z1b in RINGS:
        rm = (r_out + r_in) / 2.0
        band = r_out - r_in
        seg_l = 2.0 * r_out * math.tan(math.radians(11.25))
        for k in range(16):
            th = 22.5 * k  # from +Y (top) clockwise toward +X
            cx = CX + rm * math.sin(math.radians(th))
            cy = CY + rm * math.cos(math.radians(th))
            st = (k % 4) * 0.5
            z0, z1 = z0b + st, z1b - st
            a = ((-th + 90.0) % 180.0) - 90.0
            if abs(a) <= 45.0:
                frm = [cx - seg_l / 2.0, cy - band / 2.0, z0]
                to  = [cx + seg_l / 2.0, cy + band / 2.0, z1]
                b = a
            else:
                frm = [cx - band / 2.0, cy - seg_l / 2.0, z0]
                to  = [cx + band / 2.0, cy + seg_l / 2.0, z1]
                b = a - 90.0 if a > 0.0 else a + 90.0
            rot = ('axis', 'z', b) if abs(b) > 1e-6 else None
            out.append(Box(frm, to, mat, rot, [cx, cy, CZ]))
    return out


def rot_x(v, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [v[0], v[1] * c - v[2] * s, v[1] * s + v[2] * c]


def rot_y(v, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [v[0] * c + v[2] * s, v[1], -v[0] * s + v[2] * c]


def rot_z(v, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [v[0] * c - v[1] * s, v[0] * s + v[1] * c, v[2]]


def build_diagonal_boxes():
    """Vertical concentric rings turned 45 degrees clockwise around Y (facing north-east).

    Built in the YZ plane (local ring normal along -X, wall along +X) rotated around X by b,
    then turned around world Y by 45 degrees using Euler rotation {"x": b, "y": 45, "z": 0}
    so R = Rz(0) * Ry(45) * Rx(b).
    Because the element center sits in the 45-degree plane, its origin is rotated around (CX, CY, CZ)
    by Ry(45) and the unrotated box is shifted to sit centered on that rotated origin.
    """
    out = []
    # Shift the wall offset slightly so diagonal corners stay strictly inside [-16, 32]
    for rname, mat, r_out, r_in, z0b, z1b in RINGS:
        rm = (r_out + r_in) / 2.0
        band = r_out - r_in
        seg_l = 2.0 * r_out * math.tan(math.radians(11.25))
        for k in range(16):
            th = 22.5 * k
            # Depth offset relative to center CZ=8 (in straight model front is -Z, back is +Z).
            # In YZ plane, front faces -X, back faces +X; use same sign (dx0 = z0 - 8).
            st = (k % 4) * 0.5
            z0, z1 = z0b + st, z1b - st
            depth = z1 - z0
            d_mid = (z0 + z1) / 2.0 - CZ
            # Position in unrotated YZ plane relative to (CX, CY, CZ)
            rel_y = rm * math.cos(math.radians(th))
            rel_z = rm * math.sin(math.radians(th))
            # Rotate that center point by Ry(45) around (CX, CY, CZ)
            p_rot = rot_y([d_mid, rel_y, rel_z], 45.0)
            ox, oy, oz = CX + p_rot[0], CY + p_rot[1], CZ + p_rot[2]

            # Angle in YZ plane (around X axis)
            a = ((-th + 90.0) % 180.0) - 90.0
            if abs(a) <= 45.0:
                hy, hz = band / 2.0, seg_l / 2.0
                b = -a
            else:
                hy, hz = seg_l / 2.0, band / 2.0
                b = -(a - 90.0 if a > 0.0 else a + 90.0)
            hx = depth / 2.0
            frm = [ox - hx, oy - hy, oz - hz]
            to  = [ox + hx, oy + hy, oz + hz]
            rot = ('euler', b, 45.0, 0.0)
            out.append(Box(frm, to, mat, rot, [ox, oy, oz]))
    return out


def uv(box, face, seed):
    """64x64 2x2 quadrant atlas (1 uv = 4 texels; exact 1:1 texel density = 16 texel/block).
      stone:       u 0..8,  v 0..8   (x 0..31,  y 0..31)
      copper_hi:   u 8..16, v 0..8   (x 32..63, y 0..31)
      copper_mid:  u 0..8,  v 8..16  (x 0..31,  y 32..63)
      copper_dark: u 8..16, v 8..16  (x 32..63, y 32..63)
    Every coordinate is snapped to an exact texel boundary (multiple of 0.25 UV).
    """
    u_ax, v_ax, _, _ = FACE_AXES[face]
    fw = abs(box.to[u_ax] - box.frm[u_ax])
    fh = abs(box.to[v_ax] - box.frm[v_ax])
    w_tx = max(1, min(32, int(round(fw))))
    h_tx = max(1, min(32, int(round(fh))))
    rng = random.Random(seed)
    qx, qy = {
        'stone':       (0,  0),
        'copper_hi':   (32, 0),
        'copper_mid':  (0,  32),
        'copper_dark': (32, 32),
    }[box.mat]
    tx0 = qx + rng.randint(0, 32 - w_tx)
    ty0 = qy + rng.randint(0, 32 - h_tx)
    return [tx0 / 4.0, ty0 / 4.0, (tx0 + w_tx) / 4.0, (ty0 + h_tx) / 4.0]


def element(box, dx, dy, dz, seed):
    ox, oy, oz = 16.0 * dx, 16.0 * dy, 16.0 * dz
    e = {
        'from': [r2(box.frm[0] - ox), r2(box.frm[1] - oy), r2(box.frm[2] - oz)],
        'to':   [r2(box.to[0] - ox),  r2(box.to[1] - oy),  r2(box.to[2] - oz)],
    }
    if box.rot is not None:
        if box.rot[0] == 'axis':
            _, ax, ang = box.rot
            e['rotation'] = {
                'angle': r2(ang),
                'axis': ax,
                'origin': [r2(box.origin[0] - ox), r2(box.origin[1] - oy), r2(box.origin[2] - oz)],
            }
        else:
            _, rx, ry, rz = box.rot
            e['rotation'] = {
                'x': r2(rx),
                'y': r2(ry),
                'z': r2(rz),
                'origin': [r2(box.origin[0] - ox), r2(box.origin[1] - oy), r2(box.origin[2] - oz)],
            }
    e['faces'] = {
        f: {'uv': uv(box, f, seed * 7 + i), 'texture': '#ring'}
        for i, f in enumerate(('north', 'east', 'south', 'west', 'up', 'down'))
        if f not in box.skip
    }
    return e


def fits(box, dx, dy, dz):
    ox, oy, oz = 16.0 * dx, 16.0 * dy, 16.0 * dz
    lo = [box.frm[0] - ox, box.frm[1] - oy, box.frm[2] - oz]
    hi = [box.to[0] - ox,  box.to[1] - oy,  box.to[2] - oz]
    return all(-16.0 <= v <= 32.0 for v in lo + hi)


def assign(boxes, part_offsets):
    parts = [[] for _ in part_offsets]
    for b in boxes:
        for p, (dx, dy, dz) in enumerate(part_offsets):
            if fits(b, dx, dy, dz):
                parts[p].append(b)
                break
        else:
            raise SystemExit('no part holds %s..%s (rot=%s)' % (b.frm, b.to, b.rot))
    return parts


def model(elements):
    return {
        'ambientocclusion': False,
        'textures': {'particle': TEX, 'ring': TEX},
        'elements': elements,
    }


def uv_1px(box, seed):
    """Single-texel sample from the box's material quadrant (for the 0.22x scaled item preview)."""
    rng = random.Random(seed)
    qx, qy = {
        'stone':       (0,  0),
        'copper_hi':   (32, 0),
        'copper_mid':  (0,  32),
        'copper_dark': (32, 32),
    }[box.mat]
    tx0 = qx + rng.randint(0, 31)
    ty0 = qy + rng.randint(0, 31)
    return [tx0 / 4.0, ty0 / 4.0, (tx0 + 1) / 4.0, (ty0 + 1) / 4.0]


def item_model(boxes):
    """Scaled-down centered preview of the straight wall gear ring for inventory / hand."""
    s = 0.22
    els = []
    for i, b in enumerate(boxes):
        sb = Box(
            [CX + (b.frm[0] - CX) * s, CY + (b.frm[1] - CY) * s, CZ + (b.frm[2] - CZ) * s],
            [CX + (b.to[0] - CX) * s,  CY + (b.to[1] - CY) * s,  CZ + (b.to[2] - CZ) * s],
            b.mat,
            b.rot,
            [CX + (b.origin[0] - CX) * s, CY + (b.origin[1] - CY) * s, CZ + (b.origin[2] - CZ) * s],
            b.skip,
        )
        e = element(sb, 0, 0, 0, 900 + i)
        for fi, (f, fc) in enumerate(e['faces'].items()):
            fc['uv'] = uv_1px(b, 9000 + i * 7 + fi)
        els.append(e)
    m = model(els)
    m['parent'] = 'minecraft:block/block'
    m['display'] = {
        'gui':    {'rotation': [18, 210, 0], 'translation': [0, 0, 0], 'scale': [0.95, 0.95, 0.95]},
        'ground': {'rotation': [0, 0, 0],    'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
        'fixed':  {'rotation': [0, 180, 0],  'scale': [0.95, 0.95, 0.95]},
    }
    return m


def texture():
    """64x64 2x2 quadrant atlas:
      TL (0..31,  0..31):  light cool-grey stone (matches labyrinth_moon_ring.png)
      TR (32..63, 0..31):  warm copper highlight (outer rim)
      BL (0..31,  32..63): warm copper midtone (inner hub rib)
      BR (32..63, 32..63): warm copper shadow (recessed groove)
    """
    stone = [(226, 224, 229), (218, 215, 221), (209, 206, 213), (200, 198, 205)]
    # Compact, clean 6-color hue-shifted copper ramp (highlights ochre-copper -> shadows plum-brown)
    c_hi   = (196, 134, 92)
    c_m1   = (176, 114, 78)
    c_mid  = (156, 94, 66)
    c_m2   = (134, 78, 56)
    c_sh   = (112, 64, 48)
    c_deep = (88, 50, 42)

    rng = random.Random(17)
    lat = [[rng.random() for _ in range(16)] for _ in range(16)]
    img = Image.new('RGB', (64, 64))
    px = img.load()

    def noise(x, y):
        gx, gy = (x % 32) / 2.0, (y % 32) / 2.0
        x0, y0 = int(gx) % 16, int(gy) % 16
        fx, fy = gx - int(gx), gy - int(gy)
        a = lat[y0][x0] + (lat[y0][(x0 + 1) % 16] - lat[y0][x0]) * fx
        b = lat[(y0 + 1) % 16][x0] + (lat[(y0 + 1) % 16][(x0 + 1) % 16] - lat[(y0 + 1) % 16][x0]) * fx
        return a + (b - a) * fy

    for y in range(64):
        for x in range(64):
            n = noise(x, y)
            if x < 32 and y < 32:
                # Light cool-grey stone with soft organic clusters
                px[x, y] = stone[1] if n < 0.42 else (stone[2] if n < 0.72 else (stone[0] if n > 0.88 else stone[3]))
            elif x >= 32 and y < 32:
                # Copper highlight / outer rim
                px[x, y] = c_hi if n > 0.72 else (c_m1 if n > 0.36 else c_mid)
            elif x < 32 and y >= 32:
                # Copper midtone / inner hub rib
                px[x, y] = c_m1 if n > 0.78 else (c_mid if n > 0.38 else c_m2)
            else:
                # Copper shadow / recessed groove
                px[x, y] = c_m2 if n > 0.78 else (c_sh if n > 0.34 else c_deep)

    # Short brushed horizontal copper streaks inside each copper quadrant (no crossing boundaries)
    quads = [(32, 0, (c_hi, c_m1, c_mid)), (0, 32, (c_m1, c_mid, c_m2)), (32, 32, (c_m2, c_sh, c_deep))]
    for qx, qy, pal in quads:
        for _ in range(36):
            sx = rng.randrange(28)
            sy = rng.randrange(32)
            ln = rng.randint(3, 5)
            col = pal[0] if rng.random() < 0.35 else pal[1]
            for d in range(ln):
                px[qx + ((sx + d) % 32), qy + sy] = col
    return img


# ---- Coplanar overlap verification across ALL parts combined ----
def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def face_corners(d, f, t):
    return {
        'north': [[f[0], f[1], f[2]], [t[0], f[1], f[2]], [t[0], t[1], f[2]], [f[0], t[1], f[2]]],
        'south': [[f[0], f[1], t[2]], [t[0], f[1], t[2]], [t[0], t[1], t[2]], [f[0], t[1], t[2]]],
        'west':  [[f[0], f[1], f[2]], [f[0], f[1], t[2]], [f[0], t[1], t[2]], [f[0], t[1], f[2]]],
        'east':  [[t[0], f[1], f[2]], [t[0], f[1], t[2]], [t[0], t[1], t[2]], [t[0], t[1], f[2]]],
        'down':  [[f[0], f[1], f[2]], [t[0], f[1], f[2]], [t[0], f[1], t[2]], [f[0], f[1], t[2]]],
        'up':    [[f[0], t[1], f[2]], [t[0], t[1], f[2]], [t[0], t[1], t[2]], [f[0], t[1], t[2]]],
    }[d]


def face_normal(d):
    return {
        'north': [0, 0, -1], 'south': [0, 0, 1],
        'west': [-1, 0, 0],  'east': [1, 0, 0],
        'down': [0, -1, 0],  'up': [0, 1, 0],
    }[d]


def apply_box_rot(p, box):
    v = [p[0] - box.origin[0], p[1] - box.origin[1], p[2] - box.origin[2]]
    if box.rot is not None:
        if box.rot[0] == 'axis':
            _, ax, ang = box.rot
            if ax == 'x':
                v = rot_x(v, ang)
            elif ax == 'y':
                v = rot_y(v, ang)
            else:
                v = rot_z(v, ang)
        else:
            _, rx, ry, rz = box.rot
            # R = Rz * Ry * Rx
            v = rot_z(rot_y(rot_x(v, rx), ry), rz)
    return [v[0] + box.origin[0], v[1] + box.origin[1], v[2] + box.origin[2]]


def apply_vec_rot(v, box):
    if box.rot is None:
        return list(v)
    if box.rot[0] == 'axis':
        _, ax, ang = box.rot
        if ax == 'x':
            return rot_x(v, ang)
        elif ax == 'y':
            return rot_y(v, ang)
        else:
            return rot_z(v, ang)
    _, rx, ry, rz = box.rot
    return rot_z(rot_y(rot_x(v, rx), ry), rz)


def overlap_2d(pa, pb, eps=1e-4):
    for poly in (pa, pb):
        for i in range(len(poly)):
            p, q = poly[i], poly[(i + 1) % len(poly)]
            ax, ay = -(q[1] - p[1]), q[0] - p[0]
            l = math.hypot(ax, ay)
            if l < 1e-9:
                continue
            ax /= l
            ay /= l
            ra = [u * ax + v * ay for u, v in pa]
            rb = [u * ax + v * ay for u, v in pb]
            if min(max(ra), max(rb)) - max(min(ra), min(rb)) < eps:
                return False
    return True


def check_coplanar(boxes, label):
    faces = []
    for idx, b in enumerate(boxes):
        for d in ('north', 'south', 'west', 'east', 'up', 'down'):
            if d in b.skip:
                continue
            pts = [apply_box_rot(c, b) for c in face_corners(d, b.frm, b.to)]
            n = apply_vec_rot(face_normal(d), b)
            off = dot(n, pts[0])
            faces.append((idx, d, pts, n, off))
    bad = []
    plane_eps = 0.01  # px (matches CoplanarFacesTest 0.01 / 16 block)
    for i in range(len(faces)):
        i0, d0, p0, n0, o0 = faces[i]
        for j in range(i + 1, len(faces)):
            i1, d1, p1, n1, o1 = faces[j]
            if i0 == i1:
                continue
            dn = dot(n0, n1)
            if dn < 0.9999:  # opposite facing (culled back-to-back) or different plane
                continue
            if abs(o0 - o1) > plane_eps:
                continue
            # Project onto plane
            u = [0, -n0[2], n0[1]] if abs(n0[0]) < 0.9 else [n0[2], 0, -n0[0]]
            ul = math.sqrt(dot(u, u))
            u = [c / ul for c in u]
            v = [n0[1] * u[2] - n0[2] * u[1], n0[2] * u[0] - n0[0] * u[2], n0[0] * u[1] - n0[1] * u[0]]
            pa = [[dot(c, u), dot(c, v)] for c in p0]
            pb = [[dot(c, u), dot(c, v)] for c in p1]
            if overlap_2d(pa, pb, eps=0.01):
                bad.append(f'#{i0} {d0} / #{i1} {d1} (off={o0:.2f} vs {o1:.2f})')
    print(f'coplanar[{label}]: {len(bad)} overlaps' + (f' (e.g. {bad[:3]})' if bad else ''))
    return len(bad)


def main():
    straight = build_straight_boxes()
    diagonal = build_diagonal_boxes()
    bad_s = check_coplanar(straight, 'straight')
    bad_d = check_coplanar(diagonal, 'diagonal')
    if bad_s or bad_d:
        raise SystemExit('COPLANAR OVERLAP FOUND!')

    parts_s = assign(straight, PARTS_STRAIGHT)
    parts_d = assign(diagonal, PARTS_DIAG)

    mdir = os.path.join(ASSETS, 'models', 'block')
    for p, (dx, dy, dz) in enumerate(PARTS_STRAIGHT):
        els = [element(b, dx, dy, dz, 100 * p + i) for i, b in enumerate(parts_s[p])]
        with open(os.path.join(mdir, '%s_part%d.json' % (NAME, p)), 'w', encoding='utf-8', newline='\r\n') as f:
            json.dump(model(els), f, indent=2)
            f.write('\n')
        print('straight part %d (%+d,%+d,%+d): %d elements' % (p, dx, dy, dz, len(els)))

    for p, (dx, dy, dz) in enumerate(PARTS_DIAG):
        els_d = [element(b, dx, dy, dz, 500 + 100 * p + i) for i, b in enumerate(parts_d[p])]
        with open(os.path.join(mdir, '%s_diag_part%d.json' % (NAME, p)), 'w', encoding='utf-8', newline='\r\n') as f:
            json.dump(model(els_d), f, indent=2)
            f.write('\n')
        print('diagonal part %d (%+d,%+d,%+d): %d elements' % (p, dx, dy, dz, len(els_d)))

    with open(os.path.join(ASSETS, 'models', 'item', NAME + '.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump(item_model(straight), f, indent=2)
        f.write('\n')

    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    variants = {}
    for facing, y in rot.items():
        for diag in (False, True):
            for p in range(len(PARTS_STRAIGHT)):
                suffix = '_diag_part%d' % p if diag else '_part%d' % p
                v = {'model': 'mcslime:block/%s%s' % (NAME, suffix)}
                if y:
                    v['y'] = y
                variants['diagonal=%s,facing=%s,part=%d' % (str(diag).lower(), facing, p)] = v

    with open(os.path.join(ASSETS, 'blockstates', NAME + '.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump({'variants': variants}, f, indent=2)
        f.write('\n')

    with open(os.path.join(ASSETS, 'items', NAME + '.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump({'model': {'type': 'minecraft:model', 'model': 'mcslime:item/' + NAME}}, f, indent=2)
        f.write('\n')

    texture().save(os.path.join(ASSETS, 'textures', 'block', NAME + '.png'))
    print('texture saved: %s.png' % NAME)


if __name__ == '__main__':
    sys.exit(main())
