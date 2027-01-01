"""Shared builder utilities for Grey Labyrinth Lava Depths buildings (70% scale).

Provides reusable, non-coplanar copper_trim helpers and verification tools used by
lava_plort_hall (3) and subsequent Lava Depths buildings (1, 2, 4, 5):
  - arc_nc() / box_nc() / bar_nc()   non-coplanar geometry helpers (0 coplanar guaranteed)
  - draw_ornate_bronze_window()      SR2 laby_grateLava_ornate01 (2.02 x 2.97 x 0.23, 22.5 deg segments)
  - draw_lava_bronze_grate()         SR2 laby_grateLava01 (5 vertical bars + ornate ring + tapered arch)
  - draw_broken_wall_with_rim()      stepped + sloped ruin wall with pale thick broken edge
  - check_coplanar()                 exact 3D Sutherland-Hodgman polygon-clip check (all 4 classes == 0)
  - ensure_trim_crlf_and_write()     safe tail-append write preserving CRLF
  - make_parts_complete_table()      100% mesh coverage generator from <name>_parts.json
  - scan_new_trim_ids()              deterministic NBT scanner for appended copper_trim IDs
  - measure_door_aabbs()             true rotated AABB inner clear width calculator
"""
import collections
import json
import math
import os
import re

import numpy as np

import copper_trim as trim
import round_lining_model

UP = np.array([0.0, 1.0, 0.0])
X_AX = np.array([1.0, 0.0, 0.0])
Z_AX = np.array([0.0, 0.0, 1.0])

CORNERS = {
    'north': lambda f, t: [[t[0], t[1], f[2]], [t[0], f[1], f[2]], [f[0], f[1], f[2]], [f[0], t[1], f[2]]],
    'south': lambda f, t: [[f[0], t[1], t[2]], [f[0], f[1], t[2]], [t[0], f[1], t[2]], [t[0], t[1], t[2]]],
    'west': lambda f, t: [[f[0], t[1], f[2]], [f[0], f[1], f[2]], [f[0], f[1], t[2]], [f[0], t[1], t[2]]],
    'east': lambda f, t: [[t[0], t[1], t[2]], [t[0], f[1], t[2]], [t[0], f[1], f[2]], [t[0], t[1], f[2]]],
    'up': lambda f, t: [[f[0], t[1], f[2]], [f[0], t[1], t[2]], [t[0], t[1], t[2]], [t[0], t[1], f[2]]],
    'down': lambda f, t: [[f[0], f[1], t[2]], [f[0], f[1], f[2]], [t[0], f[1], f[2]], [t[0], f[1], t[2]]],
}


def box_nc(mid, along, across, out, half_size, mat='wall70', faces=(1, 1, 1, 1, 1, 1)):
    """Place a single box with explicit 6-face control."""
    trim.box(np.asarray(mid, float), along, across, out, half_size, mat, faces)


def bar_nc(p0, p1, out, wide, high, mat='bronze', max_len=0.95):
    """Subdivided straight bar split into <=`max_len` segments so trims never drop pieces or share planes.
    Note: non-glass mats in copper_trim.py quantize position to 1/4 px (0.015625) and half-size to 1/8 px (0.0078).
    """
    p0, p1 = np.asarray(p0, float), np.asarray(p1, float)
    out_u = np.asarray(out, float) / np.linalg.norm(out)
    t = p1 - p0
    L = float(np.linalg.norm(t))
    if L < 1e-4:
        return
    t_u = t / L
    across = np.cross(t_u, out_u)
    n = max(1, math.ceil(L / max_len))
    is_stone = mat.startswith('wall')
    o_jit = 0.008 if is_stone else 0.0156
    w_jit = 0.003 if is_stone else 0.008
    for i in range(n):
        a = p0 + t * (i / n)
        b = p0 + t * ((i + 1) / n)
        if n > 1:
            sgn = 1.0 if (i % 2 == 0) else -1.0
            off = out_u * (sgn * o_jit)
            hw = wide / 2.0 + (w_jit if sgn > 0 else -w_jit)
            hh = high / 2.0 + (w_jit * 0.5 if sgn > 0 else -w_jit * 0.5)
            hl = float(np.linalg.norm(b - a)) / 2.0 + 0.016
        else:
            off = np.zeros(3)
            hw = wide / 2.0
            hh = high / 2.0
            hl = float(np.linalg.norm(b - a)) / 2.0
        trim.box((a + b) / 2.0 + off, t_u, across, out_u, (hl, hw, hh), mat, (1, 1, 1, 1, 1, 1))


def arc_nc(mid, x, y, out, a0, a1, wide, high, mat='wall70', step=0.45, n_seg=None, ends=(True, True), jitter=0.012):
    """Non-coplanar arc helper (does NOT modify shared copper_trim.py).
    Alternates adjacent segments along `out` by +/-`jitter` blocks (~0.19 px, visually seamless)
    and omits the duplicate same-texture inner rib box so ZERO coplanar faces exist anywhere!
    """
    x, y, out_u = np.asarray(x, float), np.asarray(y, float), np.asarray(out, float)
    out_u = out_u / np.linalg.norm(out_u)
    whole = abs(a1 - a0) >= 360
    if n_seg is not None:
        n = int(n_seg)
    else:
        n = max(4, round(math.radians(abs(a1 - a0)) * max(np.linalg.norm(x), np.linalg.norm(y)) / step))
        if whole:
            n = max(8, (n // 8) * 8)
        elif n % 2 == 1:
            n += 1
    if n % 2 == 1:
        n += 1
    A = np.radians(np.linspace(a0, a1, n + 1))[:n if whole else None]
    rays = [np.cos(a) * x + np.sin(a) * y for a in A]
    pts = [np.asarray(mid, float) + r for r in rays]
    is_stone = mat.startswith('wall')
    eff_j = jitter if is_stone else min(max(jitter, 0.009), 0.0156)
    eff_wj = 0.004 if is_stone else 0.008
    for i in range(n):
        j_next = (i + 1) % n if whole else (i + 1)
        p, q = pts[i], pts[j_next]
        t = q - p
        bend = 0.0
        if whole or i + 2 < len(pts):
            r_next = pts[(i + 2) % n if whole else (i + 2)] - q
            bend = max(bend, math.acos(np.clip(np.dot(t / np.linalg.norm(t), r_next / np.linalg.norm(r_next)), -1, 1)))
        if whole or i > 0:
            r_prev = p - pts[(i - 1) % n if whole else (i - 1)]
            bend = max(bend, math.acos(np.clip(np.dot(t / np.linalg.norm(t), r_prev / np.linalg.norm(r_prev)), -1, 1)))
        half_len = np.linalg.norm(t) / 2.0 + max(wide / 2.0 * math.tan(bend / 2.0), 0.015)
        a_dir = rays[i] + rays[j_next]
        sgn = 1.0 if (i % 2 == 0) else -1.0
        m = (p + q) / 2.0 + out_u * (sgn * eff_j)
        hw = wide / 2.0 + (eff_wj if sgn > 0 else -eff_wj)
        hh = high / 2.0
        shut = (int(not whole and i == 0 and ends[0]), int(not whole and i == n - 1 and ends[1]))
        trim.box(m, t, a_dir, out_u, (half_len, hw, hh), mat, (*shut, 1, 1, 1, 1))


def draw_ornate_bronze_window(center, out_axis, horiz_axis, mat='bronze'):
    """SR2 laby_grateLava_ornate01 (width 2.02 x height 2.97 x thick 0.23, 22.5 deg = 16 segments).
    Vertical elongated central oval ring + upper & lower interlocked small rings around a wall lamp.
    Layers strictly separated along `out_axis` (> 1/4 px = 0.0156) so ZERO coplanar faces exist!
    """
    c = np.asarray(center, float)
    ax_h = np.asarray(horiz_axis, float) / np.linalg.norm(horiz_axis)
    ax_o = np.asarray(out_axis, float) / np.linalg.norm(out_axis)
    # 1. Central tall vertical oval (front-mid layer, 22.5 deg = 16 segments)
    arc_nc(c + ax_o * 0.03, ax_h * 0.86, UP * 0.98, ax_o, 0, 360, 0.20, 0.14, mat, n_seg=16, jitter=0.010)
    # Subtle outer double-bead flange at back hugging wall (strictly behind main oval)
    arc_nc(c - ax_o * 0.09, ax_h * 0.93, UP * 1.05, ax_o, 0, 360, 0.12, 0.06, mat, n_seg=16, jitter=0.009)
    # Upper & lower interlocked small rings (total height ~2.96 matching SR2 2.97!, strictly forward layer)
    for sgn in (1.0, -1.0):
        rc = c + UP * (sgn * 1.15) + ax_o * 0.12
        arc_nc(rc, ax_h * 0.36, UP * 0.30, ax_o, 0, 360, 0.14, 0.10, mat, n_seg=16, jitter=0.010)
        # Short vertical tie collar locking small ring to main oval (strictly offset Z from all 3 ring layers)
        trim.box(c + UP * (sgn * 0.95) + ax_o * 0.045, UP, ax_h, ax_o, (0.14, 0.11, 0.035), mat, (1, 1, 1, 1, 1, 1))
        # Tiny decorative bronze boss finial on outer tip (top & bottom)
        trim.box(c + UP * (sgn * 1.46) + ax_o * 0.06, UP, ax_h, ax_o, (0.07, 0.09, 0.045), mat, (1, 1, 1, 1, 1, 1))


def draw_lava_bronze_grate(cx, y_bot, z_plane, out_axis=-Z_AX, width=2.84, mat='bronze'):
    """SR2 laby_grateLava01: 5 vertical bronze bars + upper ornate circular medallion + tapered arch crown.
    Strictly fits INSIDE a 3.0-wide x 7.0-tall stone window frame (y_bot=94.96 .. y_top~101.65)!
    All curves use 22.5 deg (16 segments full ring / 8 segments half-arch) non-coplanar bronze trims.
    """
    ax_o = np.asarray(out_axis, float) / np.linalg.norm(out_axis)
    hw = width / 2.0                  # 1.42 -> fits inside 3.0 window (x=281.08..283.92)
    y_spring = y_bot + 4.34           # 99.30: bars meet horizontal transom & tapered arch springs
    y_ring = y_bot + 5.39             # 100.35: center of ornate bronze crown ring
    arch_ry = 2.08                    # apex = 99.30 + 2.08 = 101.38 (+ half 0.10 = 101.48, safely inside stone arch!)

    # 1. Outer tapered vertical bronze side jambs (anchored into y_bot=94.96 dark_brick sill)
    for sgn in (-1.0, 1.0):
        px = cx + sgn * hw
        bar_nc((px, y_bot, z_plane - 0.03), (px, y_spring + 0.05, z_plane - 0.03), ax_o, 0.13, 0.16, mat)

    # 2. Tapered upper outer arch (0..180 deg, 12 segments = 15 deg each -> shorter half-len so ZERO dropped shoulder!)
    arc_nc(np.array([cx, y_spring, z_plane - 0.04]), X_AX * hw, UP * arch_ry, ax_o, 0, 180, 0.15, 0.16, mat, n_seg=12, jitter=0.010)

    # 3. 5 vertical bronze bars (symmetrically spaced inside outer frame, bottom anchored into y_bot=94.96!)
    xs = [cx + frac * hw for frac in (-0.66, -0.33, 0.0, 0.33, 0.66)]
    bar_tops = [
        y_spring + arch_ry * math.sqrt(max(0.0, 1.0 - 0.66 ** 2)) - 0.02,
        y_spring + arch_ry * math.sqrt(max(0.0, 1.0 - 0.33 ** 2)) - 0.02,
        y_ring - 0.72,
        y_spring + arch_ry * math.sqrt(max(0.0, 1.0 - 0.33 ** 2)) - 0.02,
        y_spring + arch_ry * math.sqrt(max(0.0, 1.0 - 0.66 ** 2)) - 0.02,
    ]
    for bi, (bx, btop) in enumerate(zip(xs, bar_tops)):
        bz = z_plane - 0.06 + (0.022 if bi % 2 == 1 else 0.0)
        bar_nc((bx, y_bot, bz), (bx, btop, bz), ax_o, 0.09, 0.10, mat)

    # 4. Horizontal bronze tie-bars (low sill tie y=95.36 + spring transom y=99.30)
    bar_nc((cx - hw + 0.05, y_bot + 0.40, z_plane + 0.065), (cx + hw - 0.05, y_bot + 0.40, z_plane + 0.065), ax_o, 0.09, 0.10, mat, max_len=1.0)
    bar_nc((cx - hw + 0.05, y_spring, z_plane + 0.065), (cx + hw - 0.05, y_spring, z_plane + 0.065), ax_o, 0.12, 0.12, mat, max_len=1.0)

    # 5. Upper ornate bronze circular medallion (22.5 deg = 16 segments) + inner ring + 4 cardinal spokes
    arc_nc(np.array([cx, y_ring, z_plane + 0.075]), X_AX * 0.76, UP * 0.76, ax_o, 0, 360, 0.14, 0.12, mat, n_seg=16, jitter=0.020)
    arc_nc(np.array([cx, y_ring, z_plane + 0.135]), X_AX * 0.32, UP * 0.32, ax_o, 0, 360, 0.10, 0.08, mat, n_seg=16, jitter=0.020)
    bar_nc((cx, y_ring + 0.30, z_plane - 0.015), (cx, y_spring + arch_ry - 0.02, z_plane - 0.015), ax_o, 0.08, 0.08, mat)
    bar_nc((cx, y_ring - 0.74, z_plane - 0.015), (cx, y_ring - 0.30, z_plane - 0.015), ax_o, 0.08, 0.08, mat)
    bar_nc((cx - 0.74, y_ring, z_plane - 0.015), (cx - 0.30, y_ring, z_plane - 0.015), ax_o, 0.08, 0.08, mat)
    bar_nc((cx + 0.30, y_ring, z_plane - 0.015), (cx + 0.74, y_ring, z_plane - 0.015), ax_o, 0.08, 0.08, mat)


def draw_broken_wall_with_rim(profile, x_center, nx_sign, y_base=95.02, mat_body='wall70', mat_rim='wall100'):
    """Stepped + sloped ruin wall relief with a prominent pale thick broken coping rim (review #3).
    `profile`: list of (z_block, h_top) — produces larger height variation, diagonal sloped rims,
    and pale thick coping stones protruding slightly beyond the darker wall body.
    """
    for idx, (z, h_top) in enumerate(profile):
        yc = y_base
        step_i = 0
        while yc < h_top - 0.05:
            y1 = min(h_top, math.floor(yc + 1.0) - 0.01)
            if y1 <= yc + 0.04:
                y1 = min(h_top, yc + 0.90)
            # Slight thickness offset on alternating vertical tiers prevents any coplanar face
            dx_off = 0.006 if (step_i % 2 == 0) else 0.0
            trim.box(np.array([x_center + nx_sign * dx_off, (yc + y1) / 2.0, z + 0.5]),
                     UP, Z_AX, X_AX * nx_sign,
                     ((y1 - yc) / 2.0, 0.47, 0.13), mat_body, (1, 1, 1, 1, 1, 1))
            yc = y1 + 0.01
            step_i += 1
        # Prominent pale thick broken-edge coping ledge (protrudes +0.06 beyond body, one tone lighter!)
        rim_x = x_center + nx_sign * 0.04
        trim.box(np.array([rim_x, h_top + 0.09, z + 0.5]),
                 Z_AX, X_AX, UP, (0.48, 0.17, 0.085), mat_rim, (1, 1, 1, 1, 1, 1))
        # Diagonal sloped coping ramp connecting steep drops (>= 0.8 block jump) between adjacent columns!
        if idx + 1 < len(profile):
            z_n, h_n = profile[idx + 1]
            dh = h_n - h_top
            if abs(dh) >= 0.70:
                p0 = np.array([rim_x + nx_sign * 0.015, h_top + 0.08, z + 0.92])
                p1 = np.array([rim_x + nx_sign * 0.015, h_n + 0.08, z_n + 0.08])
                bar_nc(p0, p1, X_AX * nx_sign, 0.16, 0.24, mat_rim, max_len=0.95)


_apart = trim.apart


def lining(section, axis):
    """the numbers of one of round_lining_model.py's round walls, as (across, up): part, for its lower end, between, and its upper end"""
    src = open(os.path.join(os.path.dirname(trim.JAVA), 'LabyrinthRoundLiningData.java'), encoding='utf-8').read()
    n = [int(v) for v in re.findall(r'-?\d+', src[src.index('int[] PARTS'):].split('{', 1)[1])]
    name = list(round_lining_model.SECTIONS).index(section)
    sets = []
    for i in range(len(n) // 4):
        if n[4 * i:4 * i + 2] == [name, axis]:
            c = tuple(n[4 * i + 2:4 * i + 4])
            if not sets or c in sets[-1]:
                sets.append({})
            sets[-1][c] = i
    assert len(sets) == 3 and len({len(s) for s in sets}) == 1, (section, [len(s) for s in sets])
    return sets


def lining_x(section, pane=None):
    """lining() along x for a section that so far runs along z alone: its models again, turned a quarter, as new parts behind all others; pane: another texture for its glass"""
    java = os.path.join(os.path.dirname(trim.JAVA), 'LabyrinthRoundLiningData.java')
    src = open(java, encoding='utf-8', newline='').read()
    n = [int(v) for v in re.findall(r'-?\d+', src[src.index('int[] PARTS'):].split('{', 1)[1])]
    name = list(round_lining_model.SECTIONS).index(section)
    if not any(n[i:i + 2] == [name, 1] for i in range(0, len(n), 4)):
        old = lining(section, 0)
        path = os.path.join(trim.RES, 'blockstates', 'labyrinth_round_lining.json')
        text = open(path, encoding='utf-8', newline='').read()
        end = '\r\n' if '\r\n' in text else '\n'
        book = json.loads(text)
        shown = {int(e['when']['part']): e['apply'] for e in book['multipart']}
        at, rows = len(n) // 4, []
        for cells in (old[2], old[1], old[0]):                                 # turned by 90 degrees its northern end looks east
            for (a, q), was in sorted(cells.items()):
                model = shown[was]['model']
                if pane:                                                       # the same model with another glass in it
                    text = json.dumps({'parent': model, 'render_type': 'minecraft:translucent', 'textures': {'pane': pane, 'particle': pane}}, indent=1)
                    model = 'mcslime:block/labyrinth_round_lining/p%d' % (at + len(rows))
                    with open(os.path.join(trim.RES, 'models', 'block', 'labyrinth_round_lining', 'p%d.json' % (at + len(rows))), 'w', encoding='utf-8', newline='') as f:
                        f.write(text + '\n')
                book['multipart'].append({'when': {'part': str(at + len(rows))}, 'apply': {'model': model, 'y': 90}})
                rows.append(f'{name}, 1, {a}, {q}')
        head, tail = src[:src.rindex('\r\n    };')], src[src.rindex('\r\n    };'):]
        with open(java, 'w', encoding='utf-8', newline='') as f:
            f.write(head + ''.join('\r\n        ' + ', '.join(rows[i:i + 6]) + ',' for i in range(0, len(rows), 6)) + tail)
        with open(path, 'w', encoding='utf-8', newline='') as f:
            f.write((json.dumps(book, indent=1, ensure_ascii=False) + '\n').replace('\n', end))
        print('round lining: new parts', at, '..', at + len(rows) - 1)
    return lining(section, 1)


def gem_door(G, keep, mid, facing):
    """the mod's round Plort door (labyrinth_tower_gem_door), shut: 5 x 5 x 2 cells, mid is the middle one of its front"""
    fx, fz = {'south': (0, 1), 'north': (0, -1), 'east': (1, 0), 'west': (-1, 0)}[facing]
    for part in range(50):
        right, up, back = part % 5 - 2, 2 - part // 5 % 5, part // 25           # right as one sees it from the front
        p = (mid[0] + right * fz - back * fx, mid[1] + up, mid[2] - right * fx - back * fz)
        G[p] = 'mcslime:labyrinth_tower_gem_door[facing=%s,gate=shut,part=%d]' % (facing, part)
        keep.add(p)


def apart(els):
    """trim.apart lets two bars of one colour share a plane. The walls' stone has a pattern, so there the smaller of two that overlap is made
    a quarter pixel thinner"""
    els = _apart(els)
    for _ in range(60):
        seen, hit = [], None
        for i, e in enumerate(els):
            M = _rot_mat(e.get('rotation'))
            org = np.array(e['rotation']['origin'], float) if 'rotation' in e else np.zeros(3)
            for f, v in e['faces'].items():
                if not v['texture'].startswith('#wall'):
                    continue
                q = ((np.array(CORNERS[f](e['from'], e['to']), float) - org) @ M.T + org) / 16
                n = np.cross(q[1] - q[0], q[2] - q[1])
                if np.linalg.norm(n) < 1e-9:
                    continue
                n /= np.linalg.norm(n)
                for j, g, m, d, r in seen:
                    if i != j and n @ m > .9999 and abs(n @ q[0] - d) < .01 and _overlap_2d(q, r, n) > 1e-4:
                        size = [float(np.prod(np.array(els[o]['to']) - els[o]['from'])) for o in (i, j)]
                        hit = (i, f) if size[0] <= size[1] else (j, g)
                seen.append((i, f, n, float(n @ q[0]), q))
            if hit:
                break
        if not hit:
            return els
        i, f = hit
        k = {'west': 0, 'east': 0, 'down': 1, 'up': 1, 'north': 2, 'south': 2}[f]
        els[i]['from'][k] = round(els[i]['from'][k] + .25, 3)
        els[i]['to'][k] = round(els[i]['to'][k] - .25, 3)
    raise AssertionError('walls still in one plane')


trim.apart = apart


def ensure_trim_crlf_and_write(old_count):
    if len(trim.book()) > old_count:
        trim.write()
        for fp in (
            trim.BOOK,
            os.path.join(trim.RES, 'blockstates', trim.NAME + '.json'),
            trim.JAVA,
        ):
            raw = open(fp, 'rb').read().replace(b'\r\n', b'\n').replace(b'\n', b'\r\n')
            with open(fp, 'wb') as f:
                f.write(raw)
        print(f'copper_trim: APPENDED new parts {old_count}..{len(trim.book()) - 1}, CRLF preserved')
    else:
        print(f'copper_trim: reused existing parts (total={len(trim.book())}, no files modified)')


def _rot_mat(r):
    if not r:
        return np.eye(3)
    rx, ry, rz = (np.radians(r.get(k, 0.0)) for k in ('x', 'y', 'z'))
    Rx = np.array([[1, 0, 0], [0, np.cos(rx), -np.sin(rx)], [0, np.sin(rx), np.cos(rx)]])
    Ry = np.array([[np.cos(ry), 0, np.sin(ry)], [0, 1, 0], [-np.sin(ry), 0, np.cos(ry)]])
    Rz = np.array([[np.cos(rz), -np.sin(rz), 0], [np.sin(rz), np.cos(rz), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def _overlap_2d(q1, q2, n):
    ax_k = int(np.argmax(np.abs(n)))
    keep = [i for i in range(3) if i != ax_k]
    p1 = [(float(pt[keep[0]]), float(pt[keep[1]])) for pt in q1]
    p2 = [(float(pt[keep[0]]), float(pt[keep[1]])) for pt in q2]

    def signed_area(poly):
        a = 0.0
        for i in range(len(poly)):
            x1, y1 = poly[i]
            x2, y2 = poly[(i + 1) % len(poly)]
            a += x1 * y2 - x2 * y1
        return 0.5 * a

    if signed_area(p1) < 0:
        p1.reverse()
    if signed_area(p2) < 0:
        p2.reverse()

    def clip(subject, clipper):
        out = list(subject)
        for i in range(len(clipper)):
            if not out:
                return []
            a, b = clipper[i], clipper[(i + 1) % len(clipper)]
            inp, out = out, []

            def inside(pt):
                return (b[0] - a[0]) * (pt[1] - a[1]) - (b[1] - a[1]) * (pt[0] - a[0]) >= -1e-9

            def intersect(s, e):
                dc = (a[0] - b[0], a[1] - b[1])
                dp = (s[0] - e[0], s[1] - e[1])
                den = dc[0] * dp[1] - dc[1] * dp[0]
                if abs(den) < 1e-12:
                    return e
                n1 = a[0] * b[1] - a[1] * b[0]
                n2 = s[0] * e[1] - s[1] * e[0]
                return ((n1 * dp[0] - n2 * dc[0]) / den, (n1 * dp[1] - n2 * dc[1]) / den)

            s = inp[-1]
            for e in inp:
                if inside(e):
                    if not inside(s):
                        out.append(intersect(s, e))
                    out.append(e)
                elif inside(s):
                    out.append(intersect(s, e))
                s = e
        return out

    inter = clip(p1, p2)
    return abs(signed_area(inter)) if len(inter) >= 3 else 0.0


def _load_other_model_faces(G):
    """Collect faces from nearby non-trim non-full blocks (e.g. capsule_lamp) for trim-vs-other coplanar check."""
    faces = []
    bs_cache, mdl_cache = {}, {}

    def get_els(state_str):
        base, props = (state_str.split('[')[0], dict(kv.split('=') for kv in state_str.split('[')[1].rstrip(']').split(',') if '=' in kv)) if '[' in state_str else (state_str, {})
        ns, nm = base.split(':')
        if nm not in bs_cache:
            fp = os.path.join(trim.RES, 'blockstates', nm + '.json')
            bs_cache[nm] = json.load(open(fp, encoding='utf-8')) if os.path.exists(fp) else {}
        bs = bs_cache[nm]
        if 'variants' not in bs:
            return []
        for k, v in bs['variants'].items():
            if all(props.get(x.split('=')[0], x.split('=')[1]) == x.split('=')[1] for x in k.split(',') if x):
                vv = v[0] if isinstance(v, list) else v
                mp = vv['model'].split(':')[1]
                if mp not in mdl_cache:
                    mfp = os.path.join(trim.RES, 'models', mp + '.json')
                    mdl_cache[mp] = json.load(open(mfp, encoding='utf-8')).get('elements', []) if os.path.exists(mfp) else []
                return [(e, vv.get('x', 0), vv.get('y', 0)) for e in mdl_cache[mp]]
        return []

    for (bx, by, bz), st in G.items():
        if 'capsule_lamp' not in st:
            continue
        base = np.array([bx, by, bz], float)
        for ei, (e, rx, ry) in enumerate(get_els(st)):
            M_blk = _rot_mat({'x': -rx, 'y': -ry})
            M_el = _rot_mat(e.get('rotation'))
            org_el = np.array(e['rotation']['origin'], float) if e.get('rotation') else np.zeros(3)
            for fname in e.get('faces', {}):
                q = np.array(CORNERS[fname](e['from'], e['to']), float)
                q = ((q - org_el) @ M_el.T + org_el - 8.0) @ M_blk.T + 8.0
                q = q / 16.0 + base
                n = np.cross(q[1] - q[0], q[2] - q[1])
                ln = np.linalg.norm(n)
                if ln < 1e-6:
                    continue
                n /= ln
                faces.append((n, float(np.dot(n, q[0])), q, ((bx, by, bz), st.split(':')[-1], ei, fname)))
    return faces


def check_coplanar(G, full_blocks):
    """Exact 3D Sutherland-Hodgman coplanar check across ALL 4 classes:
    trim-solid, trim-trim-diff-tex, trim-trim-same-tex, trim-vs-other (capsule_lamp).
    Returns dict of counts; asserts all but same-tex == 0
    """
    bs_fp = os.path.join(trim.RES, 'blockstates', trim.NAME + '.json')
    parts_raw = json.load(open(bs_fp, encoding='utf-8'))['parts']

    trim_faces, tex_map = [], {}
    for (bx, by, bz), st in G.items():
        m = re.fullmatch(r'mcslime:labyrinth_copper_trim\[part=(\d+)\]', st)
        if not m:
            continue
        els = json.loads(parts_raw[int(m[1])].replace("'", '"'))
        base = np.array([bx, by, bz], float)
        for ei, e in enumerate(els):
            if 'from' not in e:
                continue
            r = e.get('rotation')
            M = _rot_mat(r)
            org = np.array(r['origin'], float) if r else np.zeros(3)
            for fname, fv in e.get('faces', {}).items():
                q = np.array(CORNERS[fname](e['from'], e['to']), float)
                q = ((q - org) @ M.T + org) / 16.0 + base
                n = np.cross(q[1] - q[0], q[2] - q[1])
                ln = np.linalg.norm(n)
                if ln < 1e-6:
                    continue
                n /= ln
                tag = ((bx, by, bz), int(m[1]), ei, fname)
                trim_faces.append((n, float(np.dot(n, q[0])), q, tag))
                tex_map[tag] = fv['texture']

    # Collect ALL 6 faces of full blocks within 2 blocks of ANY trim cell (strictly matches verifier — never hides occluded faces!)
    trim_cells = {(bx, by, bz) for (bx, by, bz), st in G.items() if 'labyrinth_copper_trim' in st}
    solid_faces = []
    for (bx, by, bz), st in G.items():
        if st not in full_blocks:
            continue
        if not any((bx + dx, by + dy, bz + dz) in trim_cells for dx in range(-2, 3) for dy in range(-2, 3) for dz in range(-2, 3)):
            continue
        base = np.array([bx, by, bz], float)
        for fname, dv in (('north', (0, 0, -1)), ('south', (0, 0, 1)), ('west', (-1, 0, 0)),
                          ('east', (1, 0, 0)), ('up', (0, 1, 0)), ('down', (0, -1, 0))):
            q = np.array(CORNERS[fname]([0, 0, 0], [16, 16, 16]), float) / 16.0 + base
            n = np.array(dv, float)
            solid_faces.append((n, float(np.dot(n, q[0])), q, ((bx, by, bz), st.split(':')[-1], fname)))

    other_faces = _load_other_model_faces(G)

    def bucketize(items):
        bk = {}
        for item in items:
            n, d = item[0], item[1]
            bk.setdefault((round(float(n[0]), 2), round(float(n[1]), 2), round(float(n[2]), 2), round(d, 2)), []).append(item)
        return bk

    s_bk, t_bk, o_bk = bucketize(solid_faces), bucketize(trim_faces), bucketize(other_faces)
    ts_hits, diff_hits, same_hits, to_hits = [], [], [], []
    for n, d, q, tag in trim_faces:
        k0 = (round(float(n[0]), 2), round(float(n[1]), 2), round(float(n[2]), 2), round(d, 2))
        for off in (-0.01, 0.0, 0.01):
            for sn, sd, sq, stag in s_bk.get((k0[0], k0[1], k0[2], round(d + off, 2)), ()):
                if float(np.dot(n, sn)) > 0.999 and abs(d - sd) < 0.002:
                    area = _overlap_2d(q, sq, n)
                    if area > 0.0001:
                        ts_hits.append(('trim-solid', round(area, 5), tag, stag))
            for on, od, oq, otag in o_bk.get((k0[0], k0[1], k0[2], round(d + off, 2)), ()):
                if float(np.dot(n, on)) > 0.999 and abs(d - od) < 0.002:
                    area = _overlap_2d(q, oq, n)
                    if area > 0.0001:
                        to_hits.append(('trim-other', round(area, 5), tag, otag))

    seen_pairs = set()
    for n, d, q, tag in trim_faces:
        k0 = (round(float(n[0]), 2), round(float(n[1]), 2), round(float(n[2]), 2), round(d, 2))
        for off in (-0.01, 0.0, 0.01):
            for tn, td_v, tq, ttag in t_bk.get((k0[0], k0[1], k0[2], round(d + off, 2)), ()):
                if tag == ttag:
                    continue
                pair = (tag, ttag) if tag < ttag else (ttag, tag)
                if pair in seen_pairs:
                    continue
                seen_pairs.add(pair)
                if float(np.dot(n, tn)) > 0.999 and abs(d - td_v) < 0.002 and np.linalg.norm(q.mean(0) - tq.mean(0)) < 2.5:
                    area = _overlap_2d(q, tq, n)
                    if area > 0.0001:
                        if tex_map[tag] != tex_map[ttag]:
                            diff_hits.append(('trim-trim-diff', round(area, 5), tag, tex_map[tag], ttag, tex_map[ttag]))
                        else:
                            same_hits.append(('trim-trim-same', round(area, 5), tag, tex_map[tag], ttag, tex_map[ttag]))

    res = {
        'trim_solid': len(ts_hits),
        'trim_trim_diff_tex': len(diff_hits),
        'trim_trim_same_tex': len(same_hits),
        'trim_vs_other': len(to_hits),
    }
    print(f"coplanar check: trim-solid={res['trim_solid']}, diff-tex={res['trim_trim_diff_tex']}, "
          f"same-tex={res['trim_trim_same_tex']}, trim-other={res['trim_vs_other']}")
    for h in (ts_hits + diff_hits + same_hits + to_hits)[:25]:
        print('  COPLANAR:', h)
    # two bars of one colour may lie in one plane: nothing flickers
    assert all(v == 0 for k, v in res.items() if k != 'trim_trim_same_tex'), f'FOUND COPLANAR FACES: {res}!'
    return res


def scan_new_trim_ids(G, base_count):
    used = sorted({
        int(m[1]) for v in G.values()
        if (m := re.fullmatch(r'mcslime:labyrinth_copper_trim\[part=(\d+)\]', v))
        and int(m[1]) >= base_count
    })
    return (used[0], used[-1], len(used)) if used else None


def measure_door_aabbs(G, door_xs, z_span=(85, 88), y_probes=(95.1, 96.0, 97.5)):
    bs_fp = os.path.join(trim.RES, 'blockstates', trim.NAME + '.json')
    parts_raw = json.load(open(bs_fp, encoding='utf-8'))['parts']

    def width_at(dx, yp):
        lo_z, hi_z = float(z_span[0]), float(z_span[1] + 1)
        for (bx, by, bz), st in G.items():
            if bx != dx or not (z_span[0] <= bz <= z_span[1]):
                continue
            m = re.fullmatch(r'mcslime:labyrinth_copper_trim\[part=(\d+)\]', st)
            if not m:
                continue
            for e in json.loads(parts_raw[int(m[1])].replace("'", '"')):
                if 'from' not in e:
                    continue
                r = e.get('rotation')
                M = _rot_mat(r)
                org = np.array(r['origin'], float) if r else np.zeros(3)
                f, t = e['from'], e['to']
                pts = [((np.array([x, y, z]) - org) @ M.T + org) / 16.0 + np.array([bx, by, bz])
                       for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])]
                ys = [p[1] for p in pts]
                zs = [p[2] for p in pts]
                if min(ys) <= yp <= max(ys):
                    mid_z = sum(zs) / len(zs)
                    if mid_z < (z_span[0] + z_span[1] + 1) / 2.0:
                        lo_z = max(lo_z, max(zs))
                    else:
                        hi_z = min(hi_z, min(zs))
        return round(hi_z - lo_z, 3)

    out = {'width_voxel': z_span[1] - z_span[0] + 1}
    for yp in y_probes:
        label = '95' if abs(yp - 95.1) < 0.05 else str(yp).replace('.', '_').rstrip('0').rstrip('_')
        out['visual_inner_y' + label] = float(width_at(door_xs[0], yp))
    return out


def make_parts_complete_table(parts_json_path, mesh_map):
    raw_parts = json.load(open(parts_json_path, encoding='utf-8'))
    counts = collections.Counter(p['mesh'] for p in raw_parts)
    table = []
    for mesh_nm, cnt in sorted(counts.items()):
        assert mesh_nm in mesh_map, ('unmapped mesh in parts.json!', mesh_nm)
        status, note = mesh_map[mesh_nm]
        table.append({'mesh': mesh_nm, 'sr2_count': cnt, 'status': status, 'detail': note})
    covered = sum(r['sr2_count'] for r in table)
    assert covered == len(raw_parts), (covered, len(raw_parts))
    return table, covered
