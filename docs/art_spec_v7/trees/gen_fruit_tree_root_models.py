"""Fruit-tree root models (user 2026-12-18: 「根加長加粗」「也可以不用這麼十字」).

A root lies in the cell beside the trunk and points away from it, south in the model; blockstate y turns it to the other
three sides, and each model is yawed -22.5 / 0 / 22.5 / 45 degrees round the trunk's centre, so a tree's roots point
16 ways. Three parts, each thinner: a thick foot from inside the trunk, a part along the ground, then a tip sloping down
22.5 degrees into the soil (skill G-2, no rescale). Styles: normal, slender (Phase Lemon, Mint Mango), wide (Prickle Pear,
Pomegranite). Lengths: short (about 1.3 blocks from the trunk) and long (about 2). Light and shade are baked into the
texture by row (paint_fruit_tree_roots.py: rows 0-7 tops, 8-12 thick sides, 13-15 thin sides).
"""
import json, math, os

OUT = os.path.join(os.path.dirname(__file__), '..', '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime')
M = os.path.join(OUT, 'models', 'block')
B = os.path.join(OUT, 'blockstates')
C = (8.0, 0.0, -8.0)       # the trunk's centre, seen from the cell south of it
PITCH = 22.5
SPECIES = {'pogofruit': 'normal', 'mint_mango': 'slender', 'cuberry': 'normal', 'phase_lemon': 'slender',
           'pomegranite': 'wide', 'prickle_pear': 'wide', 'polaricherry': 'normal', 'kookadoba': 'normal'}
# per style and length: (x0, x1, height, z0, z1) of foot, ground part, tip (tip is then pitched down at its near top edge)
PARTS = {
    'normal':  {'long':  [(4, 12, 5, -7, 4), (5, 11, 3, 3, 14), (6, 10, 3, 13, 27)],
                'short': [(4, 12, 5, -7, 3), (5, 11, 3, 2, 10), (6, 10, 3, 9, 20)]},
    'slender': {'long':  [(5, 11, 4, -7, 6), (6, 10, 3, 5, 17), (7, 10, 2, 16, 30)],
                'short': [(5, 11, 4, -7, 4), (6, 10, 3, 3, 12), (7, 10, 2, 11, 23)]},
    'wide':    {'long':  [(4, 12, 4, -7, 6), (5, 11, 3, 5, 17), (6, 10, 3, 16, 30)],
                'short': [(4, 12, 4, -7, 4), (5, 11, 3, 3, 12), (6, 10, 3, 11, 24)]},
}
YAWS = [-22.5, 0.0, 22.5, 45.0]


def rot_x(v, deg):
    a = math.radians(deg); x, y, z = v
    return (x, y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a))


def side_rows(h):
    return {5: (8, 13), 4: (8, 12), 3: (13, 16), 2: (13, 15)}[h]


def top_rows(w):
    s = (8 - w) // 2
    return (s, s + w)


def element(part, yaw, tip):
    x0, x1, h, z0, z1 = part
    w, L = x1 - x0, z1 - z0
    frm, to = [x0, 0, z0], [x1, h, z1]
    if tip:   # pitched about its near top edge, written as a pitch about the trunk's centre plus a shift
        a = (8.0, float(h), float(z0))
        d = tuple(C[i] - a[i] for i in range(3))
        back = rot_x(d, -PITCH)
        t = [round(d[i] - back[i], 2) for i in range(3)]
        frm = [frm[i] + t[i] for i in range(3)]
        to = [to[i] + t[i] for i in range(3)]
    tr0, tr1 = top_rows(w)
    sr0, sr1 = side_rows(h)
    faces = {
        'up': {'texture': '#root', 'uv': [0, tr0, L, tr1], 'rotation': 90},
        'east': {'texture': '#root', 'uv': [16 - L, sr0, 16, sr1]},
        'west': {'texture': '#root', 'uv': [0, sr0, L, sr1]},
    }
    if tip: faces['south'] = {'texture': '#end', 'uv': [6, 6, 6 + w, 6 + h]}
    # the 'up' face's uv with rotation 90 is length x width
    faces['up']['uv'] = [0, tr0, L, tr1]
    e = {'from': frm, 'to': to, 'faces': faces}
    pitch = PITCH if tip else 0.0
    if yaw or pitch:
        e['rotation'] = {'x': pitch, 'y': yaw, 'z': 0, 'origin': list(C)}
    return e


def main():
    for f in os.listdir(M):   # the first try's single root model
        if f == 'fruit_tree_root.json' or f.endswith('_log_root.json'): os.remove(os.path.join(M, f))
    for style, lens in PARTS.items():
        for length, parts in lens.items():
            for b, yaw in enumerate(YAWS):
                m = {'parent': 'minecraft:block/block', 'textures': {'particle': '#root'},
                     'elements': [element(p, yaw, i == 2) for i, p in enumerate(parts)]}
                with open(os.path.join(M, f'fruit_tree_root_{style}_{length}_{b}.json'), 'w', encoding='utf-8', newline='\n') as fh:
                    fh.write(json.dumps(m, indent=2) + '\n')
    for sp, style in SPECIES.items():
        log = json.load(open(os.path.join(M, f'{sp}_log.json'), encoding='utf-8'))['textures']
        bs = json.load(open(os.path.join(B, f'{sp}_log.json'), encoding='utf-8'))['variants']
        plain = {ax: bs.get(f'axis={ax},root=none') or bs.get(f'axis={ax},long=false,root=none') or bs[f'axis={ax}'] for ax in 'xyz'}
        for length in ('long', 'short'):
            for b in range(4):
                child = {'parent': f'mcslime:block/fruit_tree_root_{style}_{length}_{b}',
                         'textures': {'particle': log.get('particle', log['side']), 'root': f'mcslime:block/{sp}_log_root', 'end': log['end']}}
                with open(os.path.join(M, f'{sp}_log_root_{length}_{b}.json'), 'w', encoding='utf-8', newline='\n') as fh:
                    fh.write(json.dumps(child, indent=2) + '\n')
        var = {}
        for ax in 'xyz':
            for lg in ('false', 'true'):
                var[f'axis={ax},long={lg},root=none'] = plain[ax]
                for k in range(16):   # heading k: side k // 4 (south, west, north, east), yaw k % 4
                    v = {'model': f'mcslime:block/{sp}_log_root_{"long" if lg == "true" else "short"}_{k % 4}'}
                    if k // 4: v['y'] = 90 * (k // 4)
                    var[f'axis={ax},long={lg},root=h{k}'] = v
        with open(os.path.join(B, f'{sp}_log.json'), 'w', encoding='utf-8', newline='\n') as fh:
            fh.write(json.dumps({'variants': var}, indent=2) + '\n')


if __name__ == '__main__':
    main()
