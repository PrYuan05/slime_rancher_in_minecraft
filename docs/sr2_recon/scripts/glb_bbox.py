"""Bounding boxes (metres) of SR2 glb meshes, with node transforms applied. Usage: glb_bbox.py <assets dir> <out json> name..."""
import json, struct, sys, os, math
import numpy as np

def quat_mat(q):
    x, y, z, w = q
    return np.array([[1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)],
                     [2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)],
                     [2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)]])

def node_m(n):
    if 'matrix' in n: return np.array(n['matrix']).reshape(4, 4).T
    m = np.eye(4)
    r = quat_mat(n.get('rotation', [0, 0, 0, 1])) * np.array(n.get('scale', [1, 1, 1]))
    m[:3, :3] = r; m[:3, 3] = n.get('translation', [0, 0, 0])
    return m

def bbox(path):
    b = open(path, 'rb').read()
    if b[:4] != b'glTF': return None
    ln = struct.unpack_from('<I', b, 12)[0]
    g = json.loads(b[20:20+ln])
    lo, hi = np.full(3, np.inf), np.full(3, -np.inf)
    def walk(i, pm):
        n = g['nodes'][i]; m = pm @ node_m(n)
        nonlocal lo, hi
        if 'mesh' in n:
            for p in g['meshes'][n['mesh']]['primitives']:
                a = g['accessors'][p['attributes']['POSITION']]
                mn, mx = a.get('min'), a.get('max')
                if mn is None: continue
                for c in range(8):
                    v = np.array([mx[k] if c >> k & 1 else mn[k] for k in range(3)] + [1.0])
                    w = (m @ v)[:3]; lo = np.minimum(lo, w); hi = np.maximum(hi, w)
        for c in n.get('children', []): walk(c, m)
    scene = g['scenes'][g.get('scene', 0)]
    for r in scene['nodes']: walk(r, np.eye(4))
    if not np.isfinite(lo).all(): return None
    s = hi - lo
    return {'w_x': round(float(s[0]), 2), 'h_y': round(float(s[1]), 2), 'd_z': round(float(s[2]), 2)}

root, out, names = sys.argv[1], sys.argv[2], set(sys.argv[3:])
found = {}
for dp, _, fs in os.walk(root):
    for f in fs:
        if f.endswith('.glb') and f[:-4] in names and f[:-4] not in found:
            try: found[f[:-4]] = bbox(os.path.join(dp, f))
            except Exception as e: found[f[:-4]] = str(e)
json.dump(found, open(out, 'w'), indent=1)
for k in sorted(found): print(k, found[k])
print('missing:', sorted(names - set(found)))
