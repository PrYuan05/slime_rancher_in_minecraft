#!/usr/bin/env python3
"""Extract SR2 Grey Labyrinth "Dreamland" tower / dome / windmill / lighthouse placements.

Usage (paths are arguments, nothing is hard-coded):
  PYTHONUTF8=1 python -I dreamland_placements.py --scenes <SceneHierarchyObject dir> [--out <dir>] [--cmd frame|pieces|anchor|towers|all]

Frame (verified by the `frame` command):
  glTF node transforms in the scene GLBs are zone-local.  Zone placement comes from
  zoneLabyrinthAudio.glb:  zoneDreamland (A) = T(-444.86,0,-1425.22) * Ry(+90 deg),
  zoneDreamland_B / _C = T(-616,0,128), no rotation.
  game (x, y, z) = (-X, Y, Z) where (X, Y, Z) is the glTF world position.
  game +x = east, +z = north (believed, +z north is NOT proven by the files).
Mod frame (Minecraft: east +x, north -z):
  mod_x = game_x + DX ;  mod_z = -game_z + DZ ;  mod_y = game_y + DY
  DX/DZ/DY are derived from the anchors (east edge of cellSkyBridgesEntry -> (-165, 20),
  MainCourtyard walking floor -> y 92).
Only numpy is needed.
"""
import argparse
import json
import math
import os
import re
import struct
import sys

import numpy as np

BACKDROP_RE = re.compile(r'(?i)^(skybox|cliffs|OutsideCellObjects)$')
LOD_RE = re.compile(r'(?i)LOD0?[1-9]')


def load_glb(path):
    b = open(path, 'rb').read()
    ln = struct.unpack('<I', b[12:16])[0]
    g = json.loads(b[20:20 + ln])
    bin0 = 20 + ln
    if len(b) >= bin0 + 8:
        bl = struct.unpack('<I', b[bin0:bin0 + 4])[0]
        g['_bin'] = memoryview(b)[bin0 + 8:bin0 + 8 + bl]
    else:
        g['_bin'] = memoryview(b'')
    return g


def node_mat(n):
    """Same logic as the labyrinth exporter (export.py mat())."""
    if 'matrix' in n:
        return np.array(n['matrix']).reshape(4, 4).T
    t = n.get('translation', [0, 0, 0])
    x, y, z, w = n.get('rotation', [0, 0, 0, 1])
    s = n.get('scale', [1, 1, 1])
    R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                  [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                  [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
    M = np.eye(4)
    M[:3, :3] = R @ np.diag(s)
    M[:3, 3] = t
    return M


def accessor(g, i):
    a = g['accessors'][i]
    v = g['bufferViews'][a['bufferView']]
    n = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}[a['type']]
    dt = {5126: np.float32, 5123: np.uint16, 5125: np.uint32, 5121: np.uint8}[a['componentType']]
    off = v.get('byteOffset', 0) + a.get('byteOffset', 0)
    st = v.get('byteStride', 0)
    isz = np.dtype(dt).itemsize
    if st and st != n * isz:
        raw = np.frombuffer(g['_bin'], np.uint8, count=st * a['count'], offset=off).reshape(a['count'], st)
        return raw[:, :n * isz].copy().view(dt).reshape(a['count'], n)
    return np.frombuffer(g['_bin'], dt, count=a['count'] * n, offset=off).reshape(a['count'], n)


def audio_zone_transforms(audio_path):
    """Read zone placement (zoneDreamland / _B / _C) from zoneLabyrinthAudio.glb."""
    g = load_glb(audio_path)
    out = {}
    par = {}
    for i, n in enumerate(g['nodes']):
        for c in n.get('children', []):
            par[c] = i
    for i, n in enumerate(g['nodes']):
        nm = n.get('name', '')
        if nm in ('zoneDreamland', 'zoneDreamland_B', 'zoneDreamland_C') and 'translation' in n:
            p = g['nodes'][par[i]].get('name', '') if i in par else ''
            out[(nm, p)] = (node_mat(n), n.get('translation'), n.get('rotation'))
    return out, g


def collect(g, zone_M, tag):
    """Walk a Dreamland scene GLB; return mesh-instance records in glTF-world coordinates."""
    recs = []
    nodes = g['nodes']

    def walk(i, P, path, cell, backdrop):
        n = nodes[i]
        nm = n.get('name', '')
        W = P @ node_mat(n)
        path2 = path + [nm]
        if cell is None and nm.startswith('cell'):
            cell = nm
        bd = backdrop or bool(BACKDROP_RE.search(nm))
        if 'mesh' in n:
            m = g['meshes'][n['mesh']]
            mn = np.full(3, np.inf)
            mx = np.full(3, -np.inf)
            for p in m['primitives']:
                a = g['accessors'][p['attributes']['POSITION']]
                mn = np.minimum(mn, a['min'])
                mx = np.maximum(mx, a['max'])
            recs.append(dict(tag=tag, node=nm, mesh=m.get('name', ''), path=path2, cell=cell, backdrop=bd,
                             W=W, mn=mn, mx=mx, idx=i, meshidx=n['mesh']))
        for c in n.get('children', []):
            walk(c, W, path2, cell, bd)

    for r in g['scenes'][0]['nodes']:
        walk(r, zone_M, [], None, False)
    return recs


def world_box(r):
    mn, mx, W = r['mn'], r['mx'], r['W']
    cs = np.array([[x, y, z, 1] for x in (mn[0], mx[0]) for y in (mn[1], mx[1]) for z in (mn[2], mx[2])])
    Q = (W @ cs.T).T[:, :3]
    return Q.min(0), Q.max(0)


def to_game(p):
    return np.array([-p[0], p[1], p[2]])


def game_box(r):
    lo, hi = world_box(r)
    a, b = to_game(lo), to_game(hi)
    return np.minimum(a, b), np.maximum(a, b)


def col_scales(W):
    return np.linalg.norm(W[:3, :3], axis=0)


def tilt_deg(W):
    ax = W[:3, 1] / np.linalg.norm(W[:3, 1])
    return math.degrees(math.acos(max(-1.0, min(1.0, float(ax[1])))))


def load_scenes(scene_dir):
    audio, ag = audio_zone_transforms(os.path.join(scene_dir, 'zoneLabyrinthAudio.glb'))
    zones = {'A': audio[('zoneDreamland', 'zoneLabyrinthDreamland')],
             'B': audio[('zoneDreamland_B', 'zoneLabyrinthDreamland_B')],
             'C': audio[('zoneDreamland_C', 'zoneLabyrinthDreamland_C')]}
    files = {'A': 'zoneLabyrinthDreamland.glb', 'B': 'zoneLabyrinthDreamland_B.glb', 'C': 'zoneLabyrinthDreamland_C.glb'}
    gl, recs = {}, {}
    for k, f in files.items():
        gl[k] = load_glb(os.path.join(scene_dir, f))
        recs[k] = collect(gl[k], zones[k][0], k)
    return gl, recs, zones, ag


def cell_boxes(recs):
    """Game-frame AABB per cell from non-backdrop meshes (skip diag<5 m and >400 m wide pieces, like the exporter)."""
    acc = {}
    for k in 'ABC':
        for r in recs[k]:
            if r['backdrop'] or r['cell'] is None or LOD_RE.search(r['node']):
                continue
            lo, hi = game_box(r)
            if np.linalg.norm(hi - lo) < 5 or (hi - lo)[0] > 400 or (hi - lo)[2] > 400:
                continue
            if r['cell'] in acc:
                acc[r['cell']][0] = np.minimum(acc[r['cell']][0], lo)
                acc[r['cell']][1] = np.maximum(acc[r['cell']][1], hi)
            else:
                acc[r['cell']] = [lo, hi]
    return acc


def cmd_frame(scene_dir, out):
    gl, recs, zones, ag = load_scenes(scene_dir)
    P = print
    P('zone transforms from zoneLabyrinthAudio.glb (translation, rotation quat):')
    for k, z in zones.items():
        P(' ', k, z[1], z[2])
    cells = {}
    for k in 'ABC':
        g = gl[k]

        def walk(i, Pm):
            n = g['nodes'][i]
            W = Pm @ node_mat(n)
            if n.get('name', '').startswith('cell') and 'mesh' not in n:
                cells.setdefault(n['name'], []).append((k, to_game(W[:3, 3])))
            for c in n.get('children', []):
                walk(c, W)
        for r in g['scenes'][0]['nodes']:
            walk(r, zones[k][0])
    known = {'cellSkyBridges_TheRotunda': (961, 152, -950), 'cellSkybridges_TheMaze': (887, 162, -934),
             'cellGardenWing_WindFarm_Temple': (752, 203, -430), 'cellGardenWing_Entrance': (1097, None, -788),
             'cellSkyBridgesEntry': None, 'cellSkyBridges_MainCourtyard': None}
    P('cell origins -> game (x,y,z) vs in-game logged points:')
    for nm, kp in known.items():
        for k, p in cells.get(nm, []):
            P(' ', nm, k, np.round(p, 1).tolist(), 'logged', kp)
    boxes = cell_boxes(recs)
    P('A/B/C shared-frame check: AABB gap between neighbouring cells (0 = touching/overlapping):')
    for a, b in (('cellSkyBridges_LighthouseGate_SwitchRoom', 'cellSkyBridges_LighthouseGate'),
                 ('cellGardenWing_Entrance', 'cellGardenWing_Hallway'),
                 ('cellGardenWing_Entrance', 'cellGardenWing_PathA'),
                 ('cellSkyBridges_LighthouseGate', 'cellSkyBridges_LostLighthouse')):
        if a in boxes and b in boxes:
            A_, B_ = boxes[a], boxes[b]
            gap = np.maximum(0, np.maximum(A_[0] - B_[1], B_[0] - A_[1]))
            P(' ', a, 'vs', b, 'gap xyz', np.round(gap, 1).tolist())
    P('cell boxes (game frame, lo / hi):')
    for k, v in sorted(boxes.items()):
        P(' ', k, np.round(v[0], 1).tolist(), np.round(v[1], 1).tolist())
    json.dump({k: [np.round(v[0], 1).tolist(), np.round(v[1], 1).tolist()] for k, v in boxes.items()},
              open(os.path.join(out, 'dreamland_cell_boxes_game.json'), 'w'))
    return boxes


# ----------------------------------------------------------------------------- anchor
ANCHOR_MOD_X = -165.0   # east edge of cellSkyBridgesEntry
ANCHOR_MOD_Z = 20.0
FLOOR_MOD_Y = 92.0      # MainCourtyard walking floor


def mesh_tris(g, r):
    """Yield game-frame triangles (n,3,3) of a mesh record."""
    out = []
    for p in g['meshes'][r['meshidx']]['primitives']:
        if 'indices' not in p or p.get('mode', 4) != 4:
            continue
        V = accessor(g, p['attributes']['POSITION']).astype(np.float64)
        V = V @ r['W'][:3, :3].T + r['W'][:3, 3]
        V[:, 0] *= -1
        I = accessor(g, p['indices']).ravel().astype(np.int64)
        out.append(V[I].reshape(-1, 3, 3))
    return out


def courtyard_levels(gl, recs, origin_game):
    """Up-facing flat area per 0.5 m height level inside cellSkyBridges_MainCourtyard (non-backdrop)."""
    T = []
    for r in recs['A']:
        if r['cell'] != 'cellSkyBridges_MainCourtyard' or r['backdrop'] or LOD_RE.search(r['node']):
            continue
        if re.search(r'(?i)proxy|collider|decal|fx', r['node']):
            continue
        T += mesh_tris(gl['A'], r)
    T = np.vstack(T)
    n = np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0])
    ar = np.linalg.norm(n, axis=1) / 2
    ny = n[:, 1] / (2 * ar + 1e-9)
    c = T.mean(1)
    flat = np.abs(ny) > 0.97
    lv = {}
    for y, a in zip(np.round(c[flat, 1] * 2) / 2, ar[flat]):
        lv[float(y)] = lv.get(float(y), 0.0) + float(a)
    return lv


def compute_anchor(gl, recs, zones, boxes):
    e = boxes['cellSkyBridgesEntry']
    east_x = float(e[1][0])
    zc = float((e[0][2] + e[1][2]) / 2)
    origin = None
    # origin of MainCourtyard in game frame
    for r in recs['A']:
        if r['cell'] == 'cellSkyBridges_MainCourtyard':
            break
    g = gl['A']
    for i, n in enumerate(g['nodes']):
        if n.get('name') == 'cellSkyBridges_MainCourtyard':
            origin = to_game((zones['A'][0] @ node_mat(n))[:3, 3])
            break
    lv = courtyard_levels(gl, recs, origin)
    big = [(y, a) for y, a in lv.items() if a >= 2000]
    floor_y = min(big, key=lambda t: abs(t[0] - origin[1]))[0]
    DX = ANCHOR_MOD_X - east_x
    DZ = ANCHOR_MOD_Z + zc          # mod_z = -game_z + DZ  ->  20 = -zc + DZ
    DY = FLOOR_MOD_Y - floor_y
    return dict(east_x=east_x, z_centre=zc, z_lo=float(e[0][2]), z_hi=float(e[1][2]), floor_y=floor_y,
                origin=origin.tolist(), levels=sorted(((y, round(a)) for y, a in lv.items() if a >= 2000), key=lambda t: -t[1])[:10],
                DX=DX, DZ=DZ, DY=DY)


class Frame:
    def __init__(self, a):
        self.DX, self.DZ, self.DY = a['DX'], a['DZ'], a['DY']

    def x(self, gx):
        return gx + self.DX

    def z(self, gz):
        return -gz + self.DZ

    def y(self, gy):
        return gy + self.DY


# ----------------------------------------------------------------------------- towers
PIECE_RE = re.compile(r'^labyBuildingCylinder_(Base|Broken|Hollow)(_\d+)?( \(\d+\))?$')
PARTIAL_RE = re.compile(r'^labyBuildingCylinder_(BaseHalf|Half|HalfDoor|Quarter|QuarterDoor)(_\d+)?( \(\d+\))?$')
DOME_RE = re.compile(r'^labyCurvedGlassDomeHalf(_Opaque)?(_\d+)?( \(\d+\))?$')
WIND_RE = re.compile(r'^labyWindmill02(_trim|_foliage)?$')
WIND3_RE = re.compile(r'^labyWindmill03_(bottom|mid|top)$')
NATIVE_R = 15.3


def piece_info(r):
    W = r['W']
    s = col_scales(W)
    lo, hi = game_box(r)
    axis = to_game(W[:3, 3])
    return dict(tag=r['tag'], node=r['node'], cell=r['cell'] or '', bd=r['backdrop'], group='/'.join(r['path'][-4:-1]),
                ax=float(axis[0]), az=float(axis[2]), ylo=float(lo[1]), yhi=float(hi[1]),
                r=NATIVE_R * float((s[0] + s[2]) / 2), tilt=tilt_deg(W), box=(lo, hi),
                kind=re.match(r'^labyBuildingCylinder_([A-Za-z]+)', r['node']).group(1) if r['node'].startswith('labyBuildingCylinder_') else r['node'])


def gather(recs):
    P, partial, domes, wind, wind3 = [], [], [], [], []
    for k in 'ABC':
        for r in recs[k]:
            nm = r['node']
            if LOD_RE.search(nm):
                continue
            if PIECE_RE.match(nm):
                pi = piece_info(r)
                if 20 < pi['tilt'] < 160:
                    continue           # lying on its side (tilt 90): not a stack member
                P.append(pi)
            elif PARTIAL_RE.match(nm):
                partial.append(piece_info(r))
            elif DOME_RE.match(nm):
                domes.append(piece_info(r))
            elif WIND_RE.match(nm):
                wind.append(piece_info(r))
            elif WIND3_RE.match(nm):
                wind3.append(piece_info(r))
    return P, partial, domes, wind, wind3


def stacks_from(P, axis_tol=3.0, ygap=12.0):
    n = len(P)
    par = list(range(n))

    def find(i):
        while par[i] != i:
            par[i] = par[par[i]]
            i = par[i]
        return i
    for i in range(n):
        for j in range(i + 1, n):
            a, b = P[i], P[j]
            if math.hypot(a['ax'] - b['ax'], a['az'] - b['az']) <= axis_tol and \
                    max(a['ylo'], b['ylo']) - min(a['yhi'], b['yhi']) <= ygap:
                par[find(i)] = find(j)
    g = {}
    for i in range(n):
        g.setdefault(find(i), []).append(P[i])
    out = []
    for ps in g.values():
        ps.sort(key=lambda p: p['ylo'])
        bot = min(p['ylo'] for p in ps)
        top = max(p['yhi'] for p in ps)
        w = np.array([max(p['r'] * (p['yhi'] - p['ylo']), 1e-6) for p in ps])
        ax = float(np.average([p['ax'] for p in ps], weights=w))
        az = float(np.average([p['az'] for p in ps], weights=w))
        footp = max([p for p in ps if p['ylo'] - bot < 2.0], key=lambda p: p['r'])
        topp = max([p for p in ps if top - p['yhi'] < 2.0], key=lambda p: p['r'])
        # middle radius: the piece with the longest overlap with the middle third of the stack (ties: larger radius)
        b0, b1 = bot + (top - bot) / 3, top - (top - bot) / 3
        midp = max(ps, key=lambda p: (max(0.0, min(p['yhi'], b1) - max(p['ylo'], b0)), p['r']))
        topkind = max(ps, key=lambda p: p['yhi'])['kind']
        cell = max(set(p['cell'] for p in ps), key=lambda c: sum(1 for p in ps if p['cell'] == c))
        out.append(dict(ax=ax, az=az, bot=bot, top=top, foot=footp['r'], mid=midp['r'], topr=topp['r'], rmax=max(p['r'] for p in ps),
                        topkind=topkind, cell=cell, pieces=ps, bd=all(p['bd'] for p in ps), tag=ps[0]['tag'],
                        secondary=any(p['bd'] for p in ps) or 'vista' in cell.lower()))
    return out


def merge_duplicates(stacks):
    """Merge duplicates.  Same axis (<=3 m), similar radius, overlapping y -> one tower (keep non-backdrop, else taller).
    A backdrop / *_Vista copy of a real tower sits up to ~12 m off the real one (vista copies are re-posed);
    those are merged into the primary stack when radius is within 15 % and y overlaps >= 60 %."""
    keep = []
    for s in sorted(stacks, key=lambda s: (s['secondary'], s['bd'], -(s['top'] - s['bot']))):
        dup = None
        for k in keep:
            d = math.hypot(s['ax'] - k['ax'], s['az'] - k['az'])
            ov = min(s['top'], k['top']) - max(s['bot'], k['bot'])
            hs, hk = s['top'] - s['bot'], k['top'] - k['bot']
            rr = abs(s['rmax'] - k['rmax']) / max(s['rmax'], k['rmax'])
            if (d <= 3.0 and ov >= 0.5 * min(hs, hk) and rr <= 0.3) or \
                    (s['secondary'] and not k['secondary'] and d <= 12.0 and ov >= 0.6 * min(hs, hk) and rr <= 0.15):
                dup = k
                break
        if dup is None:
            s['merged'] = []
            keep.append(s)
        else:
            dup['merged'].append((s['tag'], s['cell'], round(math.hypot(s['ax'] - dup['ax'], s['az'] - dup['az']), 1), s['bd']))
    return keep


def cluster_boxes(items, xz_tol, ygap):
    n = len(items)
    par = list(range(n))

    def find(i):
        while par[i] != i:
            par[i] = par[par[i]]
            i = par[i]
        return i
    for i in range(n):
        for j in range(i + 1, n):
            a, b = items[i], items[j]
            if math.hypot(a['ax'] - b['ax'], a['az'] - b['az']) <= xz_tol and max(a['ylo'], b['ylo']) - min(a['yhi'], b['yhi']) <= ygap:
                par[find(i)] = find(j)
    g = {}
    for i in range(n):
        g.setdefault(find(i), []).append(items[i])
    res = []
    for it in g.values():
        lo = np.min([p['box'][0] for p in it], 0)
        hi = np.max([p['box'][1] for p in it], 0)
        res.append(dict(items=it, lo=lo, hi=hi, cx=float((lo[0] + hi[0]) / 2), cz=float((lo[2] + hi[2]) / 2),
                        r=float(max(hi[0] - lo[0], hi[2] - lo[2]) / 2), ylo=float(lo[1]), yhi=float(hi[1]),
                        cell=max(set(p['cell'] for p in it), key=lambda c: sum(1 for p in it if p['cell'] == c)),
                        bd=all(p['bd'] for p in it), tag=it[0]['tag']))
    return res


def run_all(scene_dir, out):
    gl, recs, zones, ag = load_scenes(scene_dir)
    boxes_all = cell_boxes(recs)
    boxes = {k: v for k, v in boxes_all.items() if 'vista' not in k.lower()}
    anchor = compute_anchor(gl, recs, zones, boxes_all)
    F = Frame(anchor)
    lo_u = np.min([v[0] for v in boxes.values()], 0)
    hi_u = np.max([v[1] for v in boxes.values()], 0)
    print('anchor', json.dumps(anchor, default=float))
    print('cells union box (game):', np.round(lo_u, 1).tolist(), np.round(hi_u, 1).tolist())

    def inside_union(x, z):
        return lo_u[0] <= x <= hi_u[0] and lo_u[2] <= z <= hi_u[2]

    # --- content bounding box (mod frame)
    m = 150.0
    elo = lo_u - np.array([m, 1e9, m])
    ehi = hi_u + np.array([m, 1e9, m])
    clo, chi = np.full(3, np.inf), np.full(3, -np.inf)
    alo, ahi = np.full(3, np.inf), np.full(3, -np.inf)
    for k in 'ABC':
        for r in recs[k]:
            if r['backdrop'] or r['cell'] is None or LOD_RE.search(r['node']):
                continue
            lo, hi = game_box(r)
            if np.linalg.norm(hi - lo) < 5 or (hi - lo)[0] > 400 or (hi - lo)[2] > 400:
                continue
            alo, ahi = np.minimum(alo, lo), np.maximum(ahi, hi)
            if np.all(hi >= elo) and np.all(lo <= ehi):
                clo, chi = np.minimum(clo, np.maximum(lo, elo)), np.maximum(chi, np.minimum(hi, ehi))

    def modbox(lo, hi):
        xs = sorted([F.x(lo[0]), F.x(hi[0])])
        zs = sorted([F.z(lo[2]), F.z(hi[2])])
        return dict(x=[round(xs[0], 1), round(xs[1], 1)], y=[round(F.y(lo[1]), 1), round(F.y(hi[1]), 1)], z=[round(zs[0], 1), round(zs[1], 1)])
    result = dict(anchor=anchor, cells_union_mod=modbox(lo_u, hi_u),
                  content_within_150m_mod=modbox(np.where(np.isfinite(clo), clo, 0), np.where(np.isfinite(chi), chi, 0)),
                  all_nonbackdrop_content_mod=modbox(alo, ahi))
    print('mod boxes:', json.dumps({k: v for k, v in result.items() if k != 'anchor'}))

    # --- towers
    P, partial, domes, wind, wind3 = gather(recs)
    stacks = merge_duplicates(stacks_from(P))
    dome_cl = cluster_boxes(domes, 8.0, 3.0)
    wind_main = [w for w in wind if w['node'] == 'labyWindmill02']
    wind_cl = cluster_boxes(wind_main, 3.0, 3.0)

    towers, pillars, dropped = [], [], []
    for s in stacks:
        h = s['top'] - s['bot']
        if h < 25.0:
            continue
        if s['bd'] and not inside_union(s['ax'], s['az']):
            dropped.append(s)
            continue
        # crown
        crown = 0
        crown_src = ''
        for d in dome_cl:
            if math.hypot(d['cx'] - s['ax'], d['cz'] - s['az']) <= 0.5 * max(s['topr'], d['r']) + 3 and -12 <= d['ylo'] - s['top'] <= 8:
                crown, crown_src = 2, 'dome:' + ','.join(sorted(set(i['node'] for i in d['items'])))[:60]
                s['dome'] = d
                break
        if crown == 0:
            for w in wind_cl:
                # a windmill's lower body overlaps the tower head: its base lies up to 60 m below the tower top
                if math.hypot(w['cx'] - s['ax'], w['cz'] - s['az']) <= 0.5 * max(s['topr'], w['r']) + 3 and -60 <= w['ylo'] - s['top'] <= 8:
                    crown, crown_src = 1, 'windmill'
                    s['wind'] = w
                    break
        if crown == 0 and s['topkind'] in ('Broken', 'Hollow'):
            crown = 3
        s['crown'], s['crown_src'] = crown, crown_src
        (towers if s['rmax'] >= 8.0 else pillars).append(s)

    def jrow(s):
        cl = lambda v: int(round(min(30.0, max(6.0, v))))
        names = sorted(set(re.sub(r'\s*\(\d+\)$', '', p['node']) for p in s['pieces']))
        return dict(x=round(F.x(s['ax'])), z=round(F.z(s['az'])), foot=cl(s['foot']), mid=cl(s['mid']), top=cl(s['topr']),
                    topY=round(F.y(s['top'])), botY=round(F.y(s['bot'])), crown=s['crown'], cell=s['cell'], names=names, bd=s['bd'],
                    n=len(s['pieces']), raw=(round(s['foot'], 1), round(s['mid'], 1), round(s['topr'], 1)), src=s['crown_src'],
                    merged=s.get('merged', []), tag=s['tag'])
    rows = sorted((jrow(s) for s in towers), key=lambda r: (r['x'], r['z']))
    prow = sorted((jrow(s) for s in pillars), key=lambda r: (r['x'], r['z']))
    result['towers'] = rows
    result['pillars_r_lt_8'] = prow
    result['dropped_backdrop_outside_union'] = len(dropped)

    # --- domes (standalone clusters) and windmills
    def drow(d):
        return dict(x=round(F.x(d['cx'])), z=round(F.z(d['cz'])), r=round(d['r'], 1), baseY=round(F.y(d['ylo']), 1),
                    topY=round(F.y(d['yhi']), 1), cell=d['cell'], bd=d['bd'], n=len(d['items']), tag=d['tag'],
                    inside_union=bool(inside_union(d['cx'], d['cz'])))
    result['domes'] = sorted((drow(d) for d in dome_cl), key=lambda r: (r['x'], r['z']))
    wl = []
    for w in wind_cl:
        wl.append(dict(drow(w), nodes=sorted(set(i['node'] for i in w['items']))))
    result['windmills02'] = sorted(wl, key=lambda r: (r['x'], r['z']))
    w3 = cluster_boxes(wind3, 20.0, 40.0)
    result['windmills03_broken'] = sorted((drow(w) for w in w3), key=lambda r: (r['x'], r['z']))

    # --- lighthouse: cellSkyBridges_LostLighthouse, 'bldg' subtree
    lh = [r for r in recs['B'] if r['cell'] == 'cellSkyBridges_LostLighthouse' and 'bldg' in r['path'] and not LOD_RE.search(r['node'])]
    lo = np.min([game_box(r)[0] for r in lh], 0)
    hi = np.max([game_box(r)[1] for r in lh], 0)
    pil = [r for r in lh if r['node'].startswith('labyrinthPillar01') and 'topTower' in r['path']]
    pc = np.mean([to_game(r['W'][:3, 3]) for r in pil], 0) if pil else np.array([np.nan] * 3)
    parts = {}
    for r in lh:
        nm = re.sub(r'(_\d+)?( \(\d+\))?$', '', r['node'])
        if nm.endswith('_trim'):
            continue
        l, h = game_box(r)
        parts.setdefault(nm, []).append((l, h))
    ph = {}
    for nm, v in parts.items():
        l = np.min([a for a, b in v], 0)
        h = np.max([b for a, b in v], 0)
        ph[nm] = dict(n=len(v), x=[round(F.x(l[0]), 1), round(F.x(h[0]), 1)], z=sorted([round(F.z(l[2]), 1), round(F.z(h[2]), 1)]),
                      y=[round(F.y(l[1]), 1), round(F.y(h[1]), 1)])
    result['lighthouse'] = dict(cell='cellSkyBridges_LostLighthouse', bldg_union_mod=modbox(lo, hi),
                                top_tower_axis_mod=[round(F.x(pc[0]), 1), round(F.z(pc[2]), 1)], topTower_pillar_n=len(pil), parts=ph)
    json.dump(result, open(os.path.join(out, 'dreamland_placements.json'), 'w'), indent=1, default=float)
    with open(os.path.join(out, 'dream_towers.java.txt'), 'w', encoding='utf-8') as f:
        for r in result['towers']:
            f.write('{%d, %d, %d, %d, %d, %d, %d}, // %s, %s\n' % (r['x'], r['z'], r['foot'], r['mid'], r['top'], r['topY'], r['crown'], r['cell'],
                                                                 ' + '.join(r['names'])))
    return result


def print_java(res):
    print('// {x, z, footR, midR, topR, topY, crown}  mod coords, crown 0 stone / 1 windmill / 2 glass dome / 3 broken-hollow')
    for r in res['towers']:
        nm = ' + '.join(r['names'])[:90]
        print('{%d, %d, %d, %d, %d, %d, %d}, // %s [%s], y %d..%d, %d pcs, raw r %s%s%s' % (
            r['x'], r['z'], r['foot'], r['mid'], r['top'], r['topY'], r['crown'], r['cell'], r['tag'], r['botY'], r['topY'], r['n'],
            r['raw'], ', BACKDROP-inside-union' if r['bd'] else '', ', ' + r['src'] if r['src'] else '') + ' ; ' + nm)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--scenes', required=True)
    ap.add_argument('--out', default='.')
    ap.add_argument('--cmd', default='all', choices=['frame', 'all'])
    a = ap.parse_args()
    os.makedirs(a.out, exist_ok=True)
    if a.cmd == 'frame':
        cmd_frame(a.scenes, a.out)
        return
    cmd_frame(a.scenes, a.out)
    res = run_all(a.scenes, a.out)
    print_java(res)
    fx = res['anchor']
    print('formulas: mod_x = game_x %+.3f ; mod_z = -game_z %+.3f ; mod_y = game_y %+.1f ; game = (-X, Y, Z) of the zone-placed glTF world' % (fx['DX'], fx['DZ'], fx['DY']))
    print('  B/C local (x,y,z): mod_x = -x %+.3f ; mod_z = -z %+.3f ; mod_y = y %+.1f' % (616 + fx['DX'], -128 + fx['DZ'], fx['DY']))
    print('  A local (x,y,z) (zone Ry90 + T(-444.859,0,-1425.219)): mod_x = -z %+.3f ; mod_z = x %+.3f ; mod_y = y %+.1f' % (444.859 + fx['DX'], 1425.219 + fx['DZ'], fx['DY']))
    print('pillars (rmax<8, >=25 m tall):', len(res['pillars_r_lt_8']))
    for k in ('domes', 'windmills02', 'windmills03_broken'):
        print(k)
        for r in res[k]:
            print('  ', json.dumps(r))
    print('lighthouse:', json.dumps(res['lighthouse']))


if __name__ == '__main__':
    main()
