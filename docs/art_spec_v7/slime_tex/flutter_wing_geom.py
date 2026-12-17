"""讀 SR2 glb（含 byteStride、UV、法線）。給 paint_flutter_wing.py 用。"""
import json, struct
import numpy as np


def load_glb(p):
    b = open(p, 'rb').read()
    jl = struct.unpack('<I', b[12:16])[0]
    j = json.loads(b[20:20 + jl]); bin_ = b[20 + jl + 8:]
    out = []
    for m in j['meshes']:
        for pr in m['primitives']:
            def acc(i, n, fmt, sz):
                a = j['accessors'][i]; bv = j['bufferViews'][a['bufferView']]
                st = bv.get('byteStride', sz); off = bv.get('byteOffset', 0) + a.get('byteOffset', 0)
                return np.array([struct.unpack_from('<' + fmt * n, bin_, off + k * st) for k in range(a['count'])])
            at = pr['attributes']
            P = acc(at['POSITION'], 3, 'f', 12)
            UV = acc(at['TEXCOORD_0'], 2, 'f', 8) if 'TEXCOORD_0' in at else None
            N = acc(at['NORMAL'], 3, 'f', 12) if 'NORMAL' in at else None
            ia = j['accessors'][pr['indices']]
            ct = ia['componentType']
            I = acc(pr['indices'], 1, {5123: 'H', 5125: 'I', 5121: 'B'}[ct], {5123: 2, 5125: 4, 5121: 1}[ct]).reshape(-1, 3)
            out.append((P, I, UV, N))
    return out
