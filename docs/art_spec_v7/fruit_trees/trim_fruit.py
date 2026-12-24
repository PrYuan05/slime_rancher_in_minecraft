"""把果樹葉塊 stage 1~3 模型裡「整面埋在別的元素裡、永遠看不到」的面刪掉。外形和貼圖都不變，只是少畫。

只看沒有旋轉的元素；葉子方塊本身（0~16 的整格）不算，因為它的位置現在由程式長出來的葉子代替。可以重複執行。

    python -I docs/art_spec_v7/fruit_trees/trim_fruit.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

MODELS = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime/models/block'
SPECIES = 'pogofruit mint_mango cuberry phase_lemon pomegranite prickle_pear polaricherry'.split()
WAY = {'north': (2, 0), 'south': (2, 1), 'west': (0, 0), 'east': (0, 1), 'up': (1, 1), 'down': (1, 0)}


def cube(e):
    return e['from'] == [0, 0, 0] and e['to'] == [16, 16, 16]


def see_through(e, m):
    for f in e['faces'].values():
        t = f['texture']
        while t.startswith('#'):
            t = m['textures'][t[1:]]
        a = np.asarray(Image.open(MODELS.parents[1] / 'textures' / (t.split(':')[-1] + '.png')).convert('RGBA'))
        u0, v0, u1, v1 = f.get('uv', [0, 0, 16, 16])
        k = a.shape[1] / 16
        q = a[int(min(v0, v1) * k):max(int(np.ceil(max(v0, v1) * k)), int(min(v0, v1) * k) + 1), int(min(u0, u1) * k):max(int(np.ceil(max(u0, u1) * k)), int(min(u0, u1) * k) + 1)]
        if q.size and (q[..., 3] < 255).any():
            return True
    return False


def hidden(boxes, i, face):
    axis, far = WAY[face]
    a, b = boxes[i][:2]
    o = [k for k in range(3) if k != axis]
    for s in np.linspace(.03, .97, 9):
        for t in np.linspace(.03, .97, 9):
            p = np.zeros(3)
            p[axis] = (b if far else a)[axis] + (.02 if far else -.02)
            p[o[0]] = a[o[0]] + (b - a)[o[0]] * s
            p[o[1]] = a[o[1]] + (b - a)[o[1]] * t
            if not any(j != i and solid and (p > c).all() and (p < d).all() for j, (c, d, solid) in enumerate(boxes)):
                return False
    return True


if __name__ == '__main__':
    was = now = 0
    for sp in SPECIES:
        for p in sorted(MODELS.glob(f'{sp}_leaves_stage[123]_*.json')):
            raw = p.read_bytes().decode('utf-8')
            m = json.loads(raw)
            E = m.get('elements', [])
            boxes = [(np.array(e['from'], float), np.array(e['to'], float), not e.get('rotation') and not cube(e) and not see_through(e, m)) for e in E]
            drop = [(i, f) for i, e in enumerate(E) if not e.get('rotation') and not cube(e) for f in e['faces'] if hidden(boxes, i, f)]
            was += sum(len(e['faces']) for e in E)
            for i, f in drop:
                del E[i]['faces'][f]
            now += sum(len(e['faces']) for e in E)
            if drop:
                m['elements'] = [e for e in E if e['faces']]
                nl = '\r\n' if '\r\n' in raw else '\n'
                p.write_bytes((json.dumps(m, indent=2 if '\n  "' in raw.replace('\r', '') else None).replace('\n', nl) + (nl if raw.endswith('\n') else '')).encode('utf-8'))
    print('faces', was, '->', now)
