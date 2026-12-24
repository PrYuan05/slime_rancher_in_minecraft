"""把同一種樹的樹皮貼圖重新排緊，一種樹一張圖。

build_trees.py 每個樹形各畫一張 2 的次方大小的圖，有一半左右沒用到。大樹的圖這樣擺，遊戲的方塊圖集會從 4096x4096 變成
8192x4096。這裡只搬位置：每個面看到的畫素不變（tighten 最後會逐面比對）。
棕櫚的葉子是鏤空的：每塊之間留寬一點，空白處透明，遠看時葉緣才不會沾到旁邊的顏色。
"""
import re

import numpy as np

TEX, MODEL = 'textures/block/tree/', 'models/block/tree/'


def skyline(sizes, W):
    """Places boxes on a sheet W wide, the tallest first, each as low as it goes: (their corners, the height used)."""
    sky, at = [(0, 0, W)], [None] * len(sizes)                      # the outline from above: (x, y, length)
    for i in sorted(range(len(sizes)), key=lambda i: (-sizes[i][1], -sizes[i][0], i)):
        w, h = sizes[i]
        best = None
        for a, (x, _, _) in enumerate(sky):
            if x + w > W:
                break
            under = [s for s in sky[a:] if s[0] < x + w]
            top = max(s[1] for s in under)
            waste = sum((top - s[1]) * (min(x + w, s[0] + s[2]) - s[0]) for s in under)
            if best is None or (top + h, waste, x) < best:
                best = (top + h, waste, x)
        end, _, x = best
        at[i] = (x, end - h)
        new = [(x, end, w)]
        for sx, sy, n in sky:
            if sx < x:
                new.append((sx, sy, min(n, x - sx)))
            if sx + n > x + w:
                new.append((max(sx, x + w), sy, sx + n - max(sx, x + w)))
        sky = []
        for s in sorted(new):
            if sky and sky[-1][1] == s[1]:
                sky[-1] = (sky[-1][0], s[1], sky[-1][2] + s[2])
            else:
                sky.append(s)
    return at, max(s[1] for s in sky)


def sheet(sizes):
    """The smallest sheet that holds them, not much longer than wide; its sides are multiples of 64 (of 128 from 1024 on), for the mipmaps."""
    best = None
    for W in (128, 256, 512, 768, 1024, 1280, 1536, 2048):
        if W < max(w for w, _ in sizes):
            continue
        at, h = skyline(sizes, W)
        step = 64 if W < 1024 else 128
        H = -(-h // step) * step
        if H <= min(2048, 2 * W) and W <= 2 * H and (best is None or W * H < best[0]):
            best = W * H, W, H, at
    if best is None:
        raise SystemExit('too many faces for a 2048 x 2048 sheet')
    return best[1:]


def tighten(files):
    """build_trees.py's files with one tight sheet for each kind of tree."""
    out = dict(files)
    for kind in sorted({re.sub(r'_\d+\.png$', '', n[len(TEX):]) for n in files if n.startswith(TEX)}):
        old = {n[len(TEX):-4]: a for n, a in files.items() if re.fullmatch(re.escape(TEX + kind) + r'_\d+\.png', n)}
        use, boxes = [], {}
        for n, d in sorted(files.items(), key=lambda q: q[0]):       # always in the same order: places go by it
            if not n.startswith(f'{MODEL}{kind}/') or 'elements' not in d:
                continue
            d = {**d, 'elements': [{**e, 'faces': {f: dict(q) for f, q in e['faces'].items()}} for e in d['elements']]}
            name = d['textures']['0'].split('/')[-1]
            d['textures'] = {**d['textures'], '0': f'mcslime:block/tree/{kind}_0'}
            out[n] = d
            H, W = old[name].shape[:2]
            for e in d['elements']:
                for q in e['faces'].values():
                    uv = [round(v * s / 16) for v, s in zip(q['uv'], (W, H, W, H))]
                    box = (name, min(uv[0], uv[2]), min(uv[1], uv[3]), max(uv[0], uv[2]), max(uv[1], uv[3]))
                    boxes[box] = None
                    use.append((q, uv, box))
        leafy = any((a[..., 3] == 0).any() for a in old.values())
        gap = 4 if leafy else 1                                     # the frame round each face repeats its edge
        cut = {b: np.pad(old[b[0]][b[2]:b[4], b[1]:b[3]], ((gap, gap), (gap, gap), (0, 0)), 'edge') for b in boxes}
        W, H, at = sheet([(c.shape[1], c.shape[0]) for c in cut.values()])
        new, free = np.zeros((H, W, 4), np.uint8), np.ones((H, W), bool)
        for (b, c), (x, y) in zip(cut.items(), at):
            s = np.s_[y:y + c.shape[0], x:x + c.shape[1]]
            if not free[s].all():
                raise SystemExit(f'{kind}: two faces in one place')
            new[s], free[s], boxes[b] = c, False, (x + gap, y + gap)
        if not leafy:
            new[free] = [*np.median(new[~free][:, :3], axis=0).astype(np.uint8), 255]
        for q, uv, b in use:
            x, y = boxes[b][0] - b[1], boxes[b][1] - b[2]
            q['uv'] = [round(v * 16 / s, 5) for v, s in zip((uv[0] + x, uv[1] + y, uv[2] + x, uv[3] + y), (W, H, W, H))]
            u = [round(v * s / 16) for v, s in zip(q['uv'], (W, H, W, H))]
            if not np.array_equal(old[b[0]][b[2]:b[4], b[1]:b[3]], new[min(u[1], u[3]):max(u[1], u[3]), min(u[0], u[2]):max(u[0], u[2])]):
                raise SystemExit(f'{kind}: a face shows something else')
        for name in old:
            del out[f'{TEX}{name}.png']
        out[f'{TEX}{kind}_0.png'] = new
        print(f'{kind}: {len(use)} faces, {sum(a.shape[0] * a.shape[1] for a in old.values())} px -> {W}x{H} = {W * H} px')
    return out
